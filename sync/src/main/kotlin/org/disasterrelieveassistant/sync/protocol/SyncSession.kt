package org.disasterrelieveassistant.sync.protocol

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.sync.net.Connection
import org.disasterrelieveassistant.sync.net.ConnectionClosed

/** Voortgang van een lopende sessie, voor het synchronisatiescherm. */
data class SessionProgress(
    val eventsReceived: Int = 0,
    val eventsSent: Int = 0,
    /** Events die de peer heeft en wij niet, afgeleid uit zijn id-lijsten; groeit tot zijn [IdListsEnd]. */
    val eventsExpected: Int = 0,
    /** De peer heeft al zijn events gestuurd die wij misten (zijn [EventsEnd] is binnen). */
    val eventsComplete: Boolean = false,
    val chunksReceived: Int = 0,
    val chunksSent: Int = 0,
    val bytesReceived: Long = 0,
    val bytesSent: Long = 0,
    val currentBlob: String? = null,
    val blobChunksMissing: Int = 0,
)

/**
 * Eén sync-ronde met een peer (design D5). Beide kanten voeren hetzelfde symmetrische protocol uit:
 *
 * 1. Samenvatting per uurblok uitwisselen; voor afwijkende blokken de id-prefixen sturen.
 * 2. De peer stuurt alle events die wij in die blokken missen (lidmaatschapsevents eerst).
 * 3. Daarna vraagt elke kant ontbrekende blob-delen op, in prioriteitsvolgorde, in kleine batches.
 *    Tussen de delen door gaan nieuw ontstane events altijd vóór (spec peer-sync "Prioriteit van overdracht").
 * 4. Als beide kanten niets meer te vragen hebben wordt de verbinding gesloten.
 *
 * Een aparte lezer-coroutine leegt de verbinding continu, zodat twee kanten die tegelijk veel versturen elkaar
 * niet blokkeren.
 */
class SyncSession(
    private val conn: Connection,
    private val node: SyncNode,
    private val onProgress: (SessionProgress) -> Unit = {},
    private val idleTimeoutMs: Long = 60_000,
) {
    private var progress = SessionProgress()
    private val peerKnown = HashSet<String>() // id-prefixen die de peer heeft
    private var lastEventCount = -1
    private val unavailable = HashSet<String>() // "hash:index" die de peer niet heeft
    private var outstandingWant = false
    private var weDone = false
    private var peerDone = false
    private var peerIdListsDone = false
    private var eventsPhaseDone = false
    private var ourBuckets: Map<Long, List<Event>> = emptyMap()

    suspend fun run(): SessionProgress = coroutineScope {
        val inbox = Channel<Msg>(Channel.UNLIMITED)
        val reader = launch {
            try {
                while (true) inbox.send(MsgCodec.decode(conn.receive()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                inbox.close(e)
            }
        }
        try {
            sendSummary()
            while (!(weDone && peerDone)) {
                val msg = withTimeout(idleTimeoutMs) { inbox.receive() }
                handle(msg)
            }
        } finally {
            reader.cancel()
            conn.close()
        }
        progress
    }

    private fun prefix(id: String) = id.take(16)

    private suspend fun send(m: Msg) {
        val bytes = MsgCodec.encode(m)
        conn.send(bytes)
        progress = progress.copy(bytesSent = progress.bytesSent + bytes.size)
    }

    private suspend fun sendSummary() {
        val all = node.events.all()
        lastEventCount = all.size
        ourBuckets = all.groupBy { bucketOf(it) }
        val buckets = ourBuckets.mapValues { (_, evs) -> bucketHash(evs) }
        val locs = node.locations.all().associate { it.member to it.time }
        send(Summary(buckets, locs))
    }

    private suspend fun handle(msg: Msg) {
        when (msg) {
            is Summary -> {
                val keys = ourBuckets.keys + msg.buckets.keys
                for (b in keys.sorted()) {
                    val ours = ourBuckets[b].orEmpty()
                    if (msg.buckets[b] == bucketHash(ours) && ours.isNotEmpty()) {
                        ours.forEach { peerKnown += prefix(it.id) }
                    } else {
                        ours.map { prefix(it.id) }.chunked(5000).ifEmpty { listOf(emptyList()) }
                            .forEach { send(IdList(b, it)) }
                    }
                }
                send(IdListsEnd())
                val newer = node.locations.all().filter { r -> (msg.locations[r.member] ?: Long.MIN_VALUE) < r.time }
                if (newer.isNotEmpty()) send(Locations(newer))
            }
            is IdList -> {
                peerKnown += msg.ids
                val ours = ourBuckets[msg.bucket].orEmpty().mapTo(HashSet()) { prefix(it.id) }
                val expected = msg.ids.count { it !in ours }
                if (expected > 0) {
                    progress = progress.copy(eventsExpected = progress.eventsExpected + expected)
                    onProgress(progress)
                }
                val missing = ourBuckets[msg.bucket].orEmpty().filter { prefix(it.id) !in peerKnown }
                pushEvents(missing)
            }
            is IdListsEnd -> {
                peerIdListsDone = true
                send(EventsEnd())
            }
            is Events -> {
                msg.events.forEach { peerKnown += prefix(it.id); node.clock.observe(it.hlc) }
                val added = node.events.addAll(msg.events)
                progress = progress.copy(eventsReceived = progress.eventsReceived + added.size)
                onProgress(progress)
                if (added.isNotEmpty()) node.onEventsReceived(added)
            }
            is EventsEnd -> {
                eventsPhaseDone = true
                lastEventCount = node.events.count()
                progress = progress.copy(eventsComplete = true)
                onProgress(progress)
                requestNextBlobs()
            }
            is Locations -> {
                var any = false
                msg.records.forEach { if (node.locations.offer(it)) any = true }
                if (any) node.onLocationsReceived()
            }
            is BlobWant -> {
                val missing = ArrayList<ChunkId>()
                for (w in msg.wants) {
                    pushNewLocalEvents()
                    val ref = node.resolveBlob(w.hash)
                    val data = ref?.let { node.blobs.readChunk(it, w.index) }
                    if (data == null) {
                        missing += w
                    } else {
                        send(Chunk(w.hash, w.index, data))
                        progress = progress.copy(chunksSent = progress.chunksSent + 1)
                        onProgress(progress)
                    }
                }
                send(WantDone(missing))
            }
            is Chunk -> {
                val ref = node.resolveBlob(msg.hash)
                if (ref != null && node.blobs.writeChunk(ref, msg.index, msg.data)) {
                    progress = progress.copy(
                        chunksReceived = progress.chunksReceived + 1,
                        bytesReceived = progress.bytesReceived + msg.data.size,
                    )
                    onProgress(progress)
                    node.onChunkReceived(ref)
                } else {
                    unavailable += "${msg.hash}:${msg.index}"
                }
            }
            is WantDone -> {
                msg.missing.forEach { unavailable += "${it.hash}:${it.index}" }
                outstandingWant = false
                pushNewLocalEvents()
                requestNextBlobs()
            }
            is Done -> peerDone = true
        }
    }

    /** Verstuurt events die de peer nog niet heeft, lidmaatschap eerst, in batches. */
    private suspend fun pushEvents(events: List<Event>) {
        if (events.isEmpty()) return
        val ordered = events.sortedWith(compareBy<Event> { if (it.type in MEMBERSHIP_TYPES) 0 else 1 }.then(Event.ORDER))
        ordered.chunked(200).forEach { batch ->
            send(Events(batch))
            batch.forEach { peerKnown += prefix(it.id) }
            progress = progress.copy(eventsSent = progress.eventsSent + batch.size)
            onProgress(progress)
        }
    }

    /** Nieuwe lokale events (ontstaan tijdens deze sessie) gaan voor op lopende blob-overdracht. */
    private suspend fun pushNewLocalEvents() {
        if (!peerIdListsDone) return
        val count = node.events.count()
        if (count == lastEventCount) return
        lastEventCount = count
        pushEvents(node.events.all().filter { prefix(it.id) !in peerKnown })
    }

    private suspend fun requestNextBlobs() {
        if (!eventsPhaseDone || outstandingWant || weDone) return
        val wants = ArrayList<ChunkId>()
        val wanted = node.wantedBlobs()
        var current: BlobRef? = null
        outer@ for (ref in wanted) {
            for (i in node.blobs.missingChunks(ref)) {
                if ("${ref.hash}:$i" in unavailable) continue
                if (current == null) current = ref
                wants += ChunkId(ref.hash, i)
                if (wants.size >= WANT_BATCH) break@outer
            }
        }
        if (wants.isEmpty()) {
            weDone = true
            send(Done())
        } else {
            progress = progress.copy(
                currentBlob = current?.hash,
                blobChunksMissing = current?.let { node.blobs.missingChunks(it).size } ?: 0,
            )
            onProgress(progress)
            outstandingWant = true
            send(BlobWant(wants))
        }
    }

    companion object {
        const val BUCKET_MS = 3_600_000L
        const val WANT_BATCH = 4
        val MEMBERSHIP_TYPES = setOf("community_created", "member_added", "member_revoked", "role_changed")

        fun bucketOf(e: Event) = e.hlc.wall / BUCKET_MS

        fun bucketHash(events: List<Event>): String =
            Crypto.sha256Hex(events.map { it.id }.sorted().joinToString("").toByteArray()).take(16)
    }
}

/** Fout tijdens een sessie; de verbinding is dan al gesloten. */
class SyncFailed(cause: Throwable) : Exception(cause.message ?: "sync mislukt", cause) {
    val wasClosed = cause is ConnectionClosed
}
