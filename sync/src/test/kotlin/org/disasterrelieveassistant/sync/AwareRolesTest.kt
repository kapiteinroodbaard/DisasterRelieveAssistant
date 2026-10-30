package org.disasterrelieveassistant.sync

import org.disasterrelieveassistant.sync.engine.AwareRoles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AwareRolesTest {
    @Test
    fun `alleen de laagste node-tag start, nooit allebei`() {
        val a = "0123456789abcdef"
        val b = "fedcba9876543210"
        assertTrue(AwareRoles.initiates(a, b))
        assertFalse(AwareRoles.initiates(b, a))
        assertFalse(AwareRoles.initiates(a, a))
        // Precies één van beide start, voor willekeurige paren.
        val tags = List(50) { java.util.UUID.randomUUID().toString().replace("-", "").take(16) }
        for (x in tags) for (y in tags) if (x != y) assertTrue(AwareRoles.initiates(x, y) != AwareRoles.initiates(y, x))
    }
}
