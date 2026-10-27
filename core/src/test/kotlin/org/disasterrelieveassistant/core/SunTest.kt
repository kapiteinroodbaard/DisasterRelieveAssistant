package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.weather.Sun
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class SunTest {
    private val ams = ZoneId.of("Europe/Amsterdam")

    private fun near(actual: LocalTime, expected: String, tolMin: Long = 3) {
        val diff = Duration.between(LocalTime.parse(expected), actual).abs()
        assertTrue("$actual vs $expected", diff.toMinutes() <= tolMin)
    }

    @Test
    fun `utrecht op de langste dag`() {
        // Referentie (timeanddate.com): 21 juni 2024 Utrecht op 05:18, onder 22:04.
        val t = Sun.times(LocalDate.of(2024, 6, 21), 52.0907, 5.1214, ams)
        near(t.sunrise!!.toLocalTime(), "05:18")
        near(t.sunset!!.toLocalTime(), "22:04")
    }

    @Test
    fun `utrecht in de winter`() {
        // 21 december 2024 Utrecht: op 08:47, onder 16:29.
        val t = Sun.times(LocalDate.of(2024, 12, 21), 52.0907, 5.1214, ams)
        near(t.sunrise!!.toLocalTime(), "08:47")
        near(t.sunset!!.toLocalTime(), "16:29")
    }

    @Test
    fun `poolnacht geeft geen tijden`() {
        val t = Sun.times(LocalDate.of(2024, 12, 21), 78.2, 15.6, ZoneId.of("Arctic/Longyearbyen"))
        assertTrue(t.sunrise == null && t.sunset == null)
    }
}
