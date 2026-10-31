package org.disasterrelieveassistant.sync

import org.disasterrelieveassistant.sync.engine.ReattachPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReattachPolicyTest {
    private val min = 60_000L

    @Test
    fun `drempel per peer en succes zet terug`() {
        val p = ReattachPolicy()
        assertFalse(p.connectFailed("a", 0, 0))
        assertFalse(p.connectFailed("b", 0, 0))
        assertFalse(p.connectFailed("a", 0, 0))
        p.connected("a")
        assertFalse(p.connectFailed("a", 0, 0)) // teller begon opnieuw
        assertFalse(p.connectFailed("b", 0, 0))
        assertTrue(p.connectFailed("b", 0, 0)) // derde voor b
    }

    @Test
    fun `slechte peer herkoppelt hooguit eens per rustperiode`() {
        val p = ReattachPolicy()
        var count = 0
        var t = 0L
        repeat(60) { // een uur lang elke minuut een mislukte poging
            if (p.connectFailed("kapot", t, 0)) count++
            t += min
        }
        assertTrue("herkoppelingen: $count", count in 10..12)
    }

    @Test
    fun `geen herkoppeling met open verbinding, wel daarna`() {
        val p = ReattachPolicy()
        repeat(2) { p.connectFailed("b", 0, 1) }
        assertFalse(p.connectFailed("b", 0, 1))
        assertTrue(p.connectFailed("b", 1, 0)) // teller bleef staan
    }

    @Test
    fun `responder herstelt na drie mislukte antwoorden`() {
        val p = ReattachPolicy()
        assertFalse(p.replyFailed(0, 0))
        assertFalse(p.replyFailed(0, 0))
        p.replyOk()
        assertFalse(p.replyFailed(0, 0))
        assertFalse(p.replyFailed(0, 0))
        assertTrue(p.replyFailed(0, 0))
        // Rustperiode geldt ook over beide soorten heen.
        repeat(2) { p.connectFailed("x", min, 0) }
        assertFalse(p.connectFailed("x", min, 0))
        assertTrue(p.connectFailed("x", 5 * min, 0))
    }
}
