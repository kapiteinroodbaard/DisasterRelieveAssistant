package org.disasterrelieveassistant.sync

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.EventStore
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.InMemoryEventStore
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.location.InMemoryLocationStore
import org.disasterrelieveassistant.core.location.LocationStore
import org.disasterrelieveassistant.sync.blob.BlobStore
import org.disasterrelieveassistant.sync.blob.FileBlobStore
import org.disasterrelieveassistant.sync.engine.PeerAdvert
import org.disasterrelieveassistant.sync.engine.SyncEngine
import org.disasterrelieveassistant.sync.engine.Transport
import org.disasterrelieveassistant.sync.engine.TransportKind
import org.disasterrelieveassistant.sync.engine.TransportListener
import org.disasterrelieveassistant.sync.net.CommunityCredentials
import org.disasterrelieveassistant.sync.net.Connection
import org.disasterrelieveassistant.sync.net.ConnectionClosed
import org.disasterrelieveassistant.sync.net.MemoryPipe
import org.disasterrelieveassistant.sync.protocol.SyncNode
import org.disasterrelieveassistant.sync.protocol.WantedBlobs
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap

class TestNode(
    override val identity: Identity,
    override val credentials: CommunityCredentials,
    override val events: EventStore = InMemoryEventStore(),
    override val blobs: BlobStore = FileBlobStore(Files.createTempDirectory("blobs").toFile()),
    override val locations: LocationStore = InMemoryLocationStore(),
    override val clock: HlcClock = HlcClock(),
) : SyncNode {
    val received = ArrayList<String>() // volgorde van binnenkomst: "event:<id>" of "chunk:<hash>"
    var onChunk: (BlobRef) -> Unit = {}

    fun state() = Projector.project(events.all())
    override fun wantedBlobs() = WantedBlobs.missing(state(), blobs)
    override fun resolveBlob(hash: String) = WantedBlobs.index(state())[hash]
    override fun acceptsPeer(peerId: String) = state().members[peerId]?.isRevoked != true
    override fun onEventsReceived(events: List<Event>) { synchronized(received) { events.forEach { received += "event:${it.id}" } } }
    override fun onChunkReceived(ref: BlobRef) { synchronized(received) { received += "chunk:${ref.hash}" }; onChunk(ref) }

    fun emit(body: EventBody): Event = Event.create(identity, clock.tick(), body).also { events.add(it) }
}

/** Een community met een beheerder en [n] leden, elk met eigen toestel; alle lidmaatschapsevents staan bij iedereen. */
fun community(n: Int, key: ByteArray = ByteArray(32) { 7 }): List<TestNode> {
    val creds = CommunityCredentials("c1", key)
    val nodes = List(n) { TestNode(Identity.generate(), creds) }
    val admin = nodes[0]
    val setup = ArrayList<Event>()
    setup += admin.emit(CommunityCreated("c1", "Test", "Beheerder"))
    nodes.drop(1).forEachIndexed { i, node -> setup += admin.emit(MemberAdded(node.identity.id, "Lid $i")) }
    nodes.forEach { it.events.addAll(setup) }
    return nodes
}

/** In-memory "radio": iedereen ziet iedereen zolang ontdekken aan staat. */
class MemoryNetwork {
    val transports = ConcurrentHashMap<String, MemoryTransport>()
    var blocked: (String, String) -> Boolean = { _, _ -> false }

    fun broadcast(now: Long) {
        val list = transports.values.toList()
        for (a in list) {
            if (!a.discovering) continue
            for (b in list) {
                if (a === b || b.tag == null || blocked(a.tag ?: "", b.tag!!)) continue
                a.listener?.onPeerSeen(PeerAdvert(b.tag!!, b.digest, TransportKind.MEMORY, b.tag!!, now))
            }
        }
    }
}

class MemoryTransport(private val net: MemoryNetwork) : Transport {
    override val kind = TransportKind.MEMORY
    /** Uit te zetten om een radio te simuleren die pas later aangaat. */
    @Volatile override var isAvailable = true
    @Volatile override var isRunning = false
    @Volatile var starts = 0
    var listener: TransportListener? = null
    @Volatile var discovering = false
    @Volatile var tag: String? = null
    @Volatile var digest: String = ""

    override fun start(listener: TransportListener) { this.listener = listener; isRunning = true; starts++ }
    override fun stop() { listener = null; isRunning = false; tag?.let { net.transports.remove(it) } }
    override fun setDiscovery(enabled: Boolean) { discovering = enabled }
    override fun updateAdvert(nodeTag: String, digest: String) {
        tag = nodeTag; this.digest = digest; net.transports[nodeTag] = this
    }

    override suspend fun connect(advert: PeerAdvert): Connection {
        val target = net.transports[advert.address]?.listener ?: throw ConnectionClosed("peer weg")
        val (mine, theirs) = MemoryPipe.pair("mem:${advert.address}", "mem:$tag")
        target.onIncoming(theirs, kind)
        return mine
    }
}

fun SyncEngine.tagOf(node: TestNode) = SyncEngine.nodeTagOf(node.identity.id)
