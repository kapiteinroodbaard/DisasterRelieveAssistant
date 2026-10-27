package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherParsersTest {
    private fun resource(name: String) = javaClass.classLoader.getResourceAsStream(name)!!

    @Test
    fun `open-meteo verwachting met uren, dagen en zonstanden`() {
        val f = WeatherParsers.parseOpenMeteo(resource("openmeteo.json").readBytes().decodeToString())
        assertEquals(72, f.hours.size)
        assertEquals(3, f.days.size)
        assertTrue(f.hours.all { it.time > 1_700_000_000_000L })
        assertTrue(f.hours.first().temperature != null)
        assertTrue(f.days.first().sunrise!!.matches(Regex("\\d\\d:\\d\\d")))
        assertEquals(3600, f.utcOffsetSeconds)
    }

    @Test
    fun `meteoalarm feed geeft waarschuwingen met regiocode`() {
        val all = WeatherParsers.parseMeteoAlarm(resource("meteoalarm-nl.xml"), now = 0)
        assertEquals(6, all.size)
        assertTrue(all.all { (it.areaCode.startsWith("NL") || it.polygon.isNotBlank()) && it.areaName.isNotBlank() && it.event.isNotBlank() })
        val texel = all.first { it.areaName == "Texel" && it.polygon.isNotBlank() }
        assertTrue(WeatherParsers.polygonContains(texel.polygon, 53.06, 4.80))
        assertTrue(!WeatherParsers.polygonContains(texel.polygon, 52.09, 5.12))
        val forTexel = WeatherParsers.relevant(all, 53.06, 4.80, null)
        assertTrue(forTexel.isNotEmpty() && forTexel.all { it.areaName == "Texel" })
        assertEquals(all.filter { it.areaCode == "NL808" }, WeatherParsers.relevant(all, null, null, "NL808"))
        // Na de vervaltijd blijft niets over.
        assertTrue(WeatherParsers.parseMeteoAlarm(resource("meteoalarm-nl.xml"), now = Long.MAX_VALUE).isEmpty())
    }
}
