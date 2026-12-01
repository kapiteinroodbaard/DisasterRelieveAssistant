package org.disasterrelieveassistant.sync.relay

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventStore
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.sync.protocol.SyncSession

/** Internetsleutels die deze telefoon kent, oudste eerst. [current] is null als we de nieuwste (nog) niet hebben. */
data class RelayKeys(val epochs: List<Pair<String, ByteArray>>, val current: Pair<String, ByteArray>?) {
    val byId: Map<String, ByteArray> get() = epochs.toMap()
}

/** Wat de postbus over relays onthoudt: welke events er al staan en tot wanneer per relay opgehaald is. */
interface RelayLedger {
    fun seen(): Set<String>
    fun markSeen(ids: Collection<String>)
    fun cursor(relay: String): Long?
    fun setCursor(relay: String, epochSeconds: Long)
}

class InMemoryRelayLedger : RelayLedger {
    private val seen = HashSet<String>()
    private val cursors = HashMap<String, Long>()
    override fun seen() = synchronized(this) { seen.toSet() }
    override fun markSeen(ids: Collection<String>) { synchronized(this) { seen += ids } }
    override fun cursor(relay: String) = synchronized(this) { cursors[relay] }
    override fun setCursor(relay: String, epochSeconds: Long) { synchronized(this) { cursors[relay] = epochSeconds } }
}

data class RelayRound(
    val received: Int = 0,
    val sent: Int = 0,
    val relaysOk: List<String> = emptyList(),
    val relaysFailed: Map<String, String> = emptyMap(),
    val at: Long = 0,
)

/**
 * Nostr-relays als postbus: elke ronde eerst ophalen wat er nieuw is, dan alles versturen wat deze telefoon heeft en
 * nog niet op een relay zag, ook events van anderen. Zo wordt een telefoon met internet een brug tussen groepen die
 * elkaar nooit via Bluetooth of wifi tegenkomen.
 */
class RelayMailbox(
    private val events: EventStore,
    private val clock: HlcClock,
    private val ledger: RelayLedger,
    private val onReceived: (List<Event>) -> Unit,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = {},
) {
    /**
     * Eén ronde. [keys] wordt opnieuw gevraagd na het ophalen: er kan net een nieuwe internetsleutel binnengekomen zijn.
     */
    suspend fun round(relays: List<RelayClient>, keys: () -> RelayKeys): RelayRound = coroutineScope {
        val start = now() / 1000
        val failed = HashMap<String, String>()
        val before = keys()
        var received = 0
        val fetched = relays.map { r -> async { r to runCatching { fetch(r, before, start) } } }.awaitAll()
        for ((r, res) in fetched) {
            res.onSuccess { received += it }.onFailure { failed[r.url] = it.message ?: it.javaClass.simpleName }
        }
        val sent = runCatching { publish(relays.filter { it.url !in failed }, keys(), start, failed) }
            .onFailure { log("relay versturen: $it") }.getOrDefault(0)
        RelayRound(received, sent, relays.map { it.url }.filter { it !in failed }, failed, now())
    }

    private suspend fun fetch(relay: RelayClient, keys: RelayKeys, start: Long): Int {
        if (keys.epochs.isEmpty()) return 0
        val since = (relay.cursor() ?: (start - LOOKBACK_S)).coerceAtLeast(start - LOOKBACK_S) - OVERLAP_S
        val days = (RelayBatch.day(since)..RelayBatch.day(start) + 1).toList()
        val epochs = keys.epochs.takeLast(MAX_EPOCHS)
        val tagToKey = HashMap<String, ByteArray>()
        epochs.forEach { (_, k) -> days.forEach { d -> tagToKey[RelayBatch.dayTag(k, d)] = k } }
        var until: Long? = null
        var added = 0
        var batches = 0
        var decoded = 0
        repeat(MAX_PAGES) {
            val page = relay.query(NostrFilter(listOf(Nostr.KIND_APP_DATA), mapOf("t" to tagToKey.keys.toList()), since, until, PAGE))
            for (ne in page) {
                val key = ne.tag("t")?.let(tagToKey::get) ?: continue
                val batch = RelayBatch.decode(ne.content, key) ?: continue
                val authentic = batch.filter { it.isAuthentic() }
                batches++; decoded += authentic.size
                authentic.forEach { clock.observe(it.hlc) }
                val new = events.addAll(authentic)
                ledger.markSeen(authentic.map { it.id })
                if (new.isNotEmpty()) { added += new.size; onReceived(new) }
            }
            if (page.size < PAGE) {
                ledger.setCursor(relay.url, start)
                if (batches > 0) log("${relay.url}: $batches batches, $decoded events, $added nieuw")
                return added
            }
            until = page.minOf { it.created_at }
        }
        ledger.setCursor(relay.url, start)
        return added
    }

    private fun RelayClient.cursor() = ledger.cursor(url)

    private suspend fun publish(relays: List<RelayClient>, keys: RelayKeys, start: Long, failed: MutableMap<String, String>): Int {
        val current = keys.current ?: return 0
        if (relays.isEmpty()) return 0
        val seen = ledger.seen()
        val unseen = events.all().filter { it.id !in seen }
            .sortedWith(compareBy<Event> { if (it.type in KEY_TYPES || it.type in SyncSession.MEMBERSHIP_TYPES) 0 else 1 }.then(Event.ORDER))
            .take(MAX_PER_ROUND)
        if (unseen.isEmpty()) return 0
        val plan = ArrayList<Triple<String, ByteArray, List<Event>>>()
        plan += Triple(current.first, current.second, unseen)
        // Sleutel- en lidmaatschapsevents ook onder de vorige sleutel: wie de nieuwe nog mist, kan hem zo ophalen.
        val previous = keys.epochs.lastOrNull { it.first != current.first }
        val forPrevious = unseen.filter { it.type in KEY_TYPES || it.type in SyncSession.MEMBERSHIP_TYPES }
        if (previous != null && forPrevious.isNotEmpty()) plan += Triple(previous.first, previous.second, forPrevious)
        var sent = 0
        for ((epoch, key, list) in plan) {
            val tag = RelayBatch.dayTag(key, RelayBatch.day(start))
            for ((batch, content) in RelayBatch.split(epoch, key, list)) {
                val ne = Nostr.create(Schnorr.newPrivateKey(), start, Nostr.KIND_APP_DATA, listOf(listOf("t", tag)), content)
                val ok = coroutineScope {
                    relays.filter { it.url !in failed }.map { r ->
                        async {
                            runCatching { r.publish(ne) }.fold(
                                { res -> if (!res.accepted) synchronized(failed) { failed[r.url] = res.message }; res.accepted },
                                { e -> synchronized(failed) { failed[r.url] = e.message ?: e.javaClass.simpleName }; false },
                            )
                        }
                    }.awaitAll().any { it }
                }
                if (!ok) return sent
                if (epoch == current.first) { ledger.markSeen(batch.map { it.id }); sent += batch.size }
            }
        }
        return sent
    }

    companion object {
        val KEY_TYPES = setOf("internet_key", "member_box_key", "internet_sharing_set", "relays_set")
        /** Hoe ver terug een telefoon zonder eerdere ronde ophaalt. */
        const val LOOKBACK_S = 14 * 86_400L
        /** Marge voor klokverschillen tussen telefoons. */
        const val OVERLAP_S = 15 * 60L
        const val MAX_EPOCHS = 3
        const val PAGE = 200
        const val MAX_PAGES = 25
        const val MAX_PER_ROUND = 5000
    }
}
