package org.disasterrelieveassistant.sync

import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.AddressPhotoAdded
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PhotoRef
import org.disasterrelieveassistant.sync.blob.CHUNK_SIZE
import org.disasterrelieveassistant.sync.net.CommunityCredentials
import org.disasterrelieveassistant.sync.net.MemoryPipe
import org.disasterrelieveassistant.sync.net.SecureChannel
import org.disasterrelieveassistant.sync.protocol.SyncSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.disasterrelieveassistant.sync.protocol.WantedBlobs
import org.junit.Test
import kotlin.random.Random

class SyncSessionTest {

    private fun sync(a: TestNode, b: TestNode, onProgressA: (org.disasterrelieveassistant.sync.protocol.SessionProgress) -> Unit = {}) = runBlocking {
        val (ca, cb) = MemoryPipe.pair()
        val sa = async { SyncSession(SecureChannel.initiate(ca, a.identity, a.credentials), a, onProgressA).run() }
        val sb = async { SyncSession(SecureChannel.accept(cb, b.identity, b.credentials), b).run() }
        sa.await() to sb.await()
    }

    @Test
    fun `twee nodes verbinden via in-memory transport en wisselen uit`() {
        val (a, b) = community(2)
        a.emit(MarkerAdded("m1", "fire", "Brand", "", 52.0, 5.0))
        sync(a, b)
        assertTrue(b.state().markers.containsKey("m1"))
    }

    @Test
    fun `twee logs met elk unieke events zijn na een ronde gelijk`() {
        val (a, b) = community(2)
        repeat(300) { a.emit(MarkerAdded("a$it", "fire", "A$it", "", 52.0, 5.0)) }
        repeat(250) { b.emit(MarkerAdded("b$it", "fire", "B$it", "", 52.0, 5.0)) }
        sync(a, b)
        assertEquals(a.events.ids(), b.events.ids())
        assertEquals(a.state(), b.state())
    }

    @Test
    fun `voortgang kent het verwachte aantal events en meldt wanneer alles binnen is`() {
        val (a, b) = community(2)
        repeat(30) { a.emit(MarkerAdded("a$it", "fire", "A$it", "", 52.0, 5.0)) }
        repeat(450) { b.emit(MarkerAdded("b$it", "fire", "B$it", "", 52.0, 5.0)) }
        val seen = ArrayList<org.disasterrelieveassistant.sync.protocol.SessionProgress>()
        val (pa) = sync(a, b) { seen += it }
        assertEquals(450, pa.eventsExpected)
        assertEquals(450, pa.eventsReceived)
        assertTrue(pa.eventsComplete)
        // Het verwachte aantal is bekend voordat de events binnenkomen.
        assertEquals(450, seen.first { it.eventsReceived > 0 }.eventsExpected)
        assertTrue(seen.none { it.eventsComplete && it.eventsReceived < 450 })
    }

    @Test
    fun `niet-lid krijgt geen communitydata`() {
        val (a) = community(1)
        a.emit(MarkerAdded("m1", "fire", "Geheim", "", 52.0, 5.0))
        val stranger = TestNode(Identity.generate(), CommunityCredentials("c1", ByteArray(32) { 9 }))
        try {
            sync(stranger, a)
            fail("handshake had moeten falen")
        } catch (e: Exception) {
            // verwacht
        }
        assertEquals(0, stranger.events.count())
    }

    @Test
    fun `nieuw event gaat voor op lopende blob-overdracht`() {
        val (a, b) = community(2)
        val big = Random(1).nextBytes(CHUNK_SIZE * 12)
        val full = a.blobs.put(big)
        val preview = a.blobs.put(ByteArray(100) { 1 })
        a.emit(MarkerAdded("m1", "photo", "Foto", "", 52.0, 5.0, PhotoRef(full, preview)))
        var injected: String? = null
        sync(a, b) { p ->
            if (p.chunksSent == 3 && injected == null) injected = a.emit(MarkerAdded("urgent", "fire", "Brand!", "", 52.0, 5.0)).id
        }
        val order = b.received
        val eventIdx = order.indexOf("event:$injected")
        val lastChunk = order.indexOfLast { it == "chunk:${full.hash}" }
        assertTrue("event kwam binnen", eventIdx >= 0)
        assertTrue("event vóór het einde van de blob ($eventIdx < $lastChunk)", eventIdx < lastChunk)
        assertTrue(b.blobs.isComplete(full))
    }

    @Test
    fun `blob hervat via andere peer na onderbreking`() {
        val (a, b, c) = community(3)
        val data = Random(2).nextBytes(CHUNK_SIZE * 10 + 123)
        val full = a.blobs.put(data)
        val preview = a.blobs.put(ByteArray(10))
        a.emit(MarkerAdded("m1", "photo", "Foto", "", 52.0, 5.0, PhotoRef(full, preview)))
        sync(a, c) // c heeft alles
        // Verbinding a-b valt weg na 4 delen.
        var count = 0
        b.onChunk = { if (it.hash == full.hash && ++count == 4) throw RuntimeException("verbinding weg") }
        runCatching { sync(a, b) }
        val missingAfterBreak = b.blobs.missingChunks(full).size
        assertTrue("deels ontvangen ($missingAfterBreak)", missingAfterBreak in 1 until full.chunks.size)
        b.onChunk = {}
        sync(c, b)
        assertTrue(b.blobs.isComplete(full))
        assertTrue(b.blobs.file(full)!!.readBytes().contentEquals(data))
    }

    @Test
    fun `foto bij een adres wordt gewenst en overgedragen`() {
        val (a, b) = community(2)
        val full = a.blobs.put(Random(3).nextBytes(CHUNK_SIZE + 5))
        val preview = a.blobs.put(ByteArray(20) { 2 })
        val home = AddressRef("adr:test", "Kerkstraat 4", 52.0, 5.0)
        a.emit(PersonAdded("p", "Piet", "Jansen", 1, address = home))
        a.emit(AddressPhotoAdded("f1", home.key, PhotoRef(full, preview)))
        assertTrue(full in WantedBlobs.referenced(a.state()))
        sync(a, b)
        assertTrue(b.blobs.isComplete(full))
        assertTrue(b.blobs.isComplete(preview))
    }
}
