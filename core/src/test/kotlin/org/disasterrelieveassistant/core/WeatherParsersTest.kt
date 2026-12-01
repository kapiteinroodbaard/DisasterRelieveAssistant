package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.weather.MeteoRegion
import org.disasterrelieveassistant.core.weather.MeteoRegions
import org.disasterrelieveassistant.core.weather.WarningArea
import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.disasterrelieveassistant.core.weather.Wind
import org.disasterrelieveassistant.core.weather.WindStrength
import org.disasterrelieveassistant.core.event.EventCodec
import org.disasterrelieveassistant.core.event.WeatherFetched
import org.junit.Assert.assertNull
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
        // Op naam als de code niet overeenkomt.
        assertEquals(all.filter { it.areaName == "Delfzijl" }, WeatherParsers.relevant(all, null, null, "XX999", "delfzijl"))
        // Na de vervaltijd blijft niets over.
        assertTrue(WeatherParsers.parseMeteoAlarm(resource("meteoalarm-nl.xml"), now = Long.MAX_VALUE).isEmpty())
    }

    @Test
    fun `belgische feed koppelt via EMMA_ID uit de link en houdt opkomende waarschuwingen`() {
        val all = WeatherParsers.parseMeteoAlarm(resource("meteoalarm-be.xml"), now = 0)
        val limburg = all.filter { it.areaName == "Limburg" }
        assertTrue(limburg.isNotEmpty())
        assertTrue(limburg.all { it.areaCode == "BE22" && it.emmaId == "BE007" })
        val area = WarningArea.of(regions, "belgium", "BE007", "Limburg")
        assertEquals(limburg, WeatherParsers.local(all, 50.9, 5.3, area))
        // Opkomend: begint na "nu" en vervalt later; blijft dus staan.
        val onset = limburg.first().onset!!
        assertTrue(WeatherParsers.parseMeteoAlarm(resource("meteoalarm-be.xml"), now = onset - 3_600_000).any { it.areaName == "Limburg" })
        // Zonder regio wordt niets als lokaal gekoppeld.
        assertTrue(WeatherParsers.local(all, 50.9, 5.3, WarningArea.of(regions, "belgium", null, null)).isEmpty())
    }

    private val regions by lazy { MeteoRegions.parse(java.io.File("../app/src/main/assets/weather/regions.json").readText()) }

    @Test
    fun `regiolijst bevat alle landen en regio's, ook zonder actuele waarschuwing`() {
        val nl = regions.country("netherlands")!!
        assertEquals("Nederland", nl.name)
        assertTrue(MeteoRegion("NL015", "Utrecht") in nl.regions)
        assertEquals(25, nl.regions.size)
        assertEquals("BE007", regions.byIso("be")!!.regions.first { it.name == "Limburg" }.code)
        assertTrue(regions.country("norway")!!.regions.isEmpty())
        assertTrue(regions.countries.size >= 38)
    }

    @Test
    fun `waarschuwingsgebied volgt land en regio`() {
        assertEquals(WarningArea.NoCountry, WarningArea.of(regions, null, null, null))
        assertEquals(WarningArea.NoCoverage, WarningArea.of(regions, MeteoRegions.NO_COVERAGE, null, null))
        assertTrue(WarningArea.of(regions, "netherlands", null, null) is WarningArea.NoRegion)
        assertTrue(WarningArea.of(regions, "norway", null, null) is WarningArea.Location)
        assertEquals("Utrecht", (WarningArea.of(regions, "netherlands", "NL015", "Utrecht") as WarningArea.Region).name)
        assertEquals(3, WeatherParsers.severityRank("Extreme"))
        assertEquals(0, WeatherParsers.severityRank("Minor"))
    }

    @Test
    fun `wind in drie standen met richting`() {
        assertEquals(WindStrength.CALM, WindStrength.of(11.9))
        assertEquals(WindStrength.MODERATE, WindStrength.of(12.0))
        assertEquals(WindStrength.MODERATE, WindStrength.of(38.9))
        assertEquals(WindStrength.STRONG, WindStrength.of(39.0))
        assertNull(WindStrength.of(null))
        assertEquals("uit het noorden", Wind.from(350))
        assertEquals("uit het zuidwesten", Wind.from(225))
        assertEquals("uit het noordwesten", Wind.from(-40))
        assertEquals("weinig wind", Wind.describe(5.0, 225))
        assertEquals("harde wind uit het westen", Wind.describe(50.0, 270))
        assertEquals("matige wind", Wind.describe(20.0, null))
    }

    @Test
    fun `weerbericht van voor de windrichting blijft leesbaar`() {
        val old = """{"type":"weather_fetched","lat":52.0,"lon":5.0,"fetchedAt":0,""" +
            """"hours":[{"time":0,"temperature":10.0,"precipitation":0.0,"windSpeed":20.0,"windGusts":30.0,"weatherCode":3}],""" +
            """"days":[{"date":"2026-12-01","tempMin":1.0,"tempMax":5.0,"precipitationSum":0.0,"windMax":20.0,"weatherCode":3,"sunrise":null,"sunset":null}],""" +
            """"warnings":[],"warningsFetched":true,"source":"x"}"""
        val w = EventCodec.decodeBody(old) as WeatherFetched
        assertNull(w.hours.single().windDirection)
        assertNull(w.days.single().windDirection)
    }
}
