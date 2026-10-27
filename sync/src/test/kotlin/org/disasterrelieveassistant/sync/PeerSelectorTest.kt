package org.disasterrelieveassistant.sync

import org.disasterrelieveassistant.sync.engine.PeerAdvert
import org.disasterrelieveassistant.sync.engine.PeerSelector
import org.disasterrelieveassistant.sync.engine.TransportKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PeerSelectorTest {
    @Test
    fun `snelste route wint en terugval op bluetooth zonder wifi aware`() {
        val s = PeerSelector()
        s.seen(PeerAdvert("p", "d1", TransportKind.BLUETOOTH, "bt", 1000))
        s.seen(PeerAdvert("p", "d1", TransportKind.WIFI_AWARE, "aware", 1000))
        s.seen(PeerAdvert("p", "d1", TransportKind.LAN, "lan", 1000))
        assertEquals(TransportKind.LAN, s.next("me", "d0", 1000, emptySet())!!.kind)
        // Geen LAN meer gezien en dit toestel heeft geen Wi-Fi Aware: Bluetooth.
        val t = PeerSelector()
        t.seen(PeerAdvert("p", "d1", TransportKind.BLUETOOTH, "bt", 1000))
        t.seen(PeerAdvert("p", "d1", TransportKind.WIFI_AWARE, "aware", 1000))
        assertEquals(TransportKind.BLUETOOTH, t.next("me", "d0", 1000, emptySet()) { it != TransportKind.WIFI_AWARE }!!.kind)
    }

    @Test
    fun `gelijke digest alleen na verversingstermijn en rotatie op oudste sync`() {
        val s = PeerSelector(locationRefreshMs = 60_000)
        s.seen(PeerAdvert("a", "same", TransportKind.LAN, "a", 0))
        assertNull(s.next("me", "same", 1_000, emptySet()).also { s.synced("a", 1_000) })
        assertEquals("a", s.next("me", "same", 62_000, emptySet())?.nodeTag)
        s.seen(PeerAdvert("b", "x", TransportKind.LAN, "b", 62_000))
        s.seen(PeerAdvert("c", "y", TransportKind.LAN, "c", 62_000))
        s.synced("b", 61_000)
        assertEquals("c", s.next("me", "same", 62_000, emptySet())?.nodeTag)
        assertEquals("b", s.next("me", "same", 62_000, setOf("c"))?.nodeTag)
    }
}
