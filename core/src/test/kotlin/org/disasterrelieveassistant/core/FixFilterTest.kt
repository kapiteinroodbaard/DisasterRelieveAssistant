package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.domain.Geo
import org.disasterrelieveassistant.core.location.Fix
import org.disasterrelieveassistant.core.location.FixFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FixFilterTest {
    private val lat = 52.0907
    private val lon = 5.1214
    /** Ongeveer [m] meter naar het noorden. */
    private fun north(m: Double) = lat + m / 111_195.0

    @Test
    fun `netwerkmeting na GPS-meting wordt genegeerd`() {
        val f = FixFilter()
        assertTrue(f.offer(Fix(lat, lon, 5f, 0)))
        assertFalse(f.offer(Fix(north(400.0), lon, 600f, 20_000)))
        assertEquals(lat, f.current(20_000)!!.lat, 1e-9)
    }

    @Test
    fun `onnauwkeurige meting telt weer als de goede verouderd is`() {
        val f = FixFilter()
        f.offer(Fix(lat, lon, 5f, 0))
        assertTrue(f.offer(Fix(north(400.0), lon, 600f, 130_000)))
    }

    @Test
    fun `iets minder nauwkeurig wordt geaccepteerd`() {
        val f = FixFilter()
        f.offer(Fix(lat, lon, 5f, 0))
        assertTrue(f.offer(Fix(north(30.0), lon, 25f, 30_000)))
    }

    @Test
    fun `onmogelijke sprong wordt genegeerd`() {
        val f = FixFilter()
        f.offer(Fix(lat, lon, 8f, 0))
        // 3 km in 30 s = 360 km/u
        assertFalse(f.offer(Fix(north(3_000.0), lon, 10f, 30_000)))
        // 300 m in 30 s = 36 km/u: fietsen of auto, kan
        assertTrue(f.offer(Fix(north(300.0), lon, 10f, 30_000)))
    }

    @Test
    fun `bij stilstand wordt gewogen gemiddeld`() {
        val f = FixFilter()
        f.offer(Fix(north(6.0), lon, 5f, 0))
        f.offer(Fix(north(-6.0), lon, 5f, 10_000))
        f.offer(Fix(north(10.0), lon, 20f, 20_000))
        val c = f.current(20_000)!!
        assertTrue(Geo.distance(c.lat, c.lon, lat, lon) < 2)
    }

    @Test
    fun `bij bewegen de nieuwste meting`() {
        val f = FixFilter()
        f.offer(Fix(lat, lon, 5f, 0))
        f.offer(Fix(north(60.0), lon, 5f, 30_000))
        assertEquals(north(60.0), f.current(30_000)!!.lat, 1e-9)
    }

    @Test
    fun `oude meting wordt niet meer gedeeld`() {
        val f = FixFilter()
        f.offer(Fix(lat, lon, 5f, 0))
        assertEquals(null, f.current(200_000))
    }
}
