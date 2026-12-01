package org.disasterrelieveassistant.sync

import kotlinx.coroutines.runBlocking
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.hexToBytes
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.sync.relay.InMemoryRelayLedger
import org.disasterrelieveassistant.sync.relay.MemoryRelay
import org.disasterrelieveassistant.sync.relay.Nostr
import org.disasterrelieveassistant.sync.relay.RelayBatch
import org.disasterrelieveassistant.sync.relay.RelayChooser
import org.disasterrelieveassistant.sync.relay.RelayKeys
import org.disasterrelieveassistant.sync.relay.RelayMailbox
import org.disasterrelieveassistant.sync.relay.Schnorr
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayTest {

    @Test
    fun `BIP-340 testvectoren`() {
        val lines = javaClass.getResource("/bip340-test-vectors.csv")!!.readText().lines().drop(1).filter { it.isNotBlank() }
        for (line in lines) {
            val f = line.split(",")
            val (index, sk, pk, aux, msg, sig, result) = f
            val expected = result == "TRUE"
            if (sk.isNotEmpty()) {
                assertEquals("pubkey $index", pk.lowercase(), Schnorr.publicKey(sk.hexToBytes()).joinToString("") { "%02x".format(it) })
                assertArrayEquals("sig $index", sig.hexToBytes(), Schnorr.sign(sk.hexToBytes(), msg.hexToBytes(), aux.hexToBytes()))
            }
            assertEquals("verify $index", expected, Schnorr.verify(pk.hexToBytes(), msg.hexToBytes(), sig.hexToBytes()))
        }
    }

    private operator fun <T> List<T>.component6() = this[5]
    private operator fun <T> List<T>.component7() = this[6]

    @Test
    fun `nostr-event ondertekenen en controleren`() {
        val e = Nostr.create(Schnorr.newPrivateKey(), 1_700_000_000, Nostr.KIND_APP_DATA, listOf(listOf("t", "abc")), "hallo \"wereld\"\n")
        assertTrue(Nostr.isValid(e))
        assertFalse(Nostr.isValid(e.copy(content = "anders")))
        val parsed = Nostr.parse("""["EVENT","s1",${Nostr.json.encodeToString(org.disasterrelieveassistant.sync.relay.NostrEvent.serializer(), e)}]""")
        assertTrue(parsed is org.disasterrelieveassistant.sync.relay.RelayMessage.Event)
    }

    @Test
    fun `batch alleen leesbaar met de juiste sleutel en past in de grootte`() {
        val (a) = community(1)
        val evs = (0 until 1500).map { a.emit(MarkerAdded("m$it", "fire", "Brand $it", "beschrijving ".repeat(5), 52.0, 5.0)) }
        val key = Crypto.randomBytes(32)
        val parts = RelayBatch.split("ep1", key, evs)
        assertTrue(parts.size > 1)
        assertTrue(parts.all { it.second.length <= RelayBatch.MAX_CONTENT })
        assertEquals(evs.map { it.id }, parts.flatMap { it.first }.map { it.id })
        assertEquals("ep1", RelayBatch.epochOf(parts[0].second))
        assertEquals(parts[0].first, RelayBatch.decode(parts[0].second, key))
        assertNull(RelayBatch.decode(parts[0].second, Crypto.randomBytes(32)))
    }

    private fun mailbox(n: TestNode, ledger: InMemoryRelayLedger = InMemoryRelayLedger(), now: () -> Long = System::currentTimeMillis) =
        RelayMailbox(n.events, n.clock, ledger, onReceived = {}, now = now)

    @Test
    fun `twee groepen zonder radiocontact wisselen uit via relays`() = runBlocking {
        val nodes = community(4)
        val (a, b, c, d) = nodes
        val key = Crypto.randomBytes(32)
        val keys = { RelayKeys(listOf("e1" to key), "e1" to key) }
        val relays = listOf(MemoryRelay("wss://r1"), MemoryRelay("wss://r2"))
        val ma = a.emit(MarkerAdded("a", "fire", "x", "", 52.0, 5.0))
        val mc = c.emit(MarkerAdded("c", "fire", "y", "", 52.0, 5.0))
        // b heeft via Bluetooth al iets van a gekregen, maar a heeft zelf geen internet.
        b.events.addAll(a.events.all())
        val mb = mailbox(b)
        val md = mailbox(d)
        val r1 = mb.round(relays, keys)
        assertTrue(r1.sent > 0)
        relays[0].online = false // één relay plat: de andere volstaat
        md.round(relays, keys)
        c.events.addAll(d.events.all()) // d brengt het via Bluetooth naar c
        d.events.addAll(c.events.all())
        md.round(relays, keys)
        mb.round(relays, keys)
        assertTrue(ma.id in d.events.ids() && ma.id in c.events.ids())
        assertTrue(mc.id in b.events.ids())
        assertEquals("niemand zonder sleutel", 0, mailbox(TestNode(a.identity, a.credentials))
            .round(relays) { RelayKeys(listOf("e1" to Crypto.randomBytes(32)), null) }.received)
    }

    @Test
    fun `geen tweede keer versturen wat al op een relay staat`() = runBlocking {
        val (a, b) = community(2)
        val key = Crypto.randomBytes(32)
        val keys = { RelayKeys(listOf("e1" to key), "e1" to key) }
        val relay = MemoryRelay()
        b.events.addAll(a.events.all())
        mailbox(a).round(listOf(relay), keys)
        val batches = relay.stored.size
        // b heeft dezelfde events (via Bluetooth) en haalt eerst op: niets nieuws te versturen.
        assertEquals(0, mailbox(b).round(listOf(relay), keys).sent)
        assertEquals(batches, relay.stored.size)
    }

    @Test
    fun `sleutelevents gaan ook onder de vorige sleutel`() = runBlocking {
        val (a) = community(1)
        val old = Crypto.randomBytes(32)
        val new = Crypto.randomBytes(32)
        val relay = MemoryRelay()
        val round = mailbox(a).round(listOf(relay)) { RelayKeys(listOf("e1" to old, "e2" to new), "e2" to new) }
        assertTrue(round.sent > 0)
        assertEquals(setOf("e1", "e2"), relay.stored.mapNotNull { RelayBatch.epochOf(it.content) }.toSet())
    }

    @Test
    fun `relaykeuze slaat relays over die weigeren`() = runBlocking {
        val good = MemoryRelay("wss://good")
        val small = MemoryRelay("wss://small").apply { maxContent = 10_000 }
        val down = MemoryRelay("wss://down").apply { online = false }
        val byUrl = listOf(good, small, down).associateBy { it.url }
        val (chosen, probes) = RelayChooser.choose(byUrl.keys.toList()) { byUrl[it]!! }
        assertEquals(listOf("wss://good"), chosen)
        assertEquals(3, probes.size)
    }
}
