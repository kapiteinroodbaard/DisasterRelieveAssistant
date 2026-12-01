package org.disasterrelieveassistant.core.weather

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.disasterrelieveassistant.core.event.WeatherDay
import org.disasterrelieveassistant.core.event.WeatherHour
import org.disasterrelieveassistant.core.event.WeatherWarning
import org.w3c.dom.Element
import java.io.InputStream
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import javax.xml.parsers.DocumentBuilderFactory
import org.disasterrelieveassistant.core.i18n.tr

/** Open-Meteo (KNMI-modellen) en MeteoAlarm, zonder API-key (design D10). */
object WeatherParsers {

    /** [model]: `knmi_seamless` voor Nederland, elders `best_match` (design D1 van task-requests-and-weather-alerts). */
    fun openMeteoUrl(base: String, lat: Double, lon: Double, model: String = "knmi_seamless") =
        "$base?latitude=%.4f&longitude=%.4f".format(java.util.Locale.ROOT, lat, lon) +
            "&hourly=temperature_2m,precipitation,wind_speed_10m,wind_gusts_10m,wind_direction_10m,weather_code" +
            "&daily=temperature_2m_min,temperature_2m_max,precipitation_sum,wind_speed_10m_max,wind_direction_10m_dominant,weather_code,sunrise,sunset" +
            "&models=$model&timezone=auto&forecast_days=4&timeformat=unixtime"

    data class Forecast(val hours: List<WeatherHour>, val days: List<WeatherDay>, val utcOffsetSeconds: Int)

    fun parseOpenMeteo(text: String): Forecast {
        val root = Json.parseToJsonElement(text).jsonObject
        val offset = root["utc_offset_seconds"]?.jsonPrimitive?.intOrNull ?: 0
        val hourly = root["hourly"]?.jsonObject
        val hours = hourly?.let { h ->
            val times = h.arr("time")
            times.indices.map { i ->
                WeatherHour(
                    time = times[i].jsonPrimitive.longOrNull?.times(1000) ?: 0,
                    temperature = h.num("temperature_2m", i),
                    precipitation = h.num("precipitation", i),
                    windSpeed = h.num("wind_speed_10m", i),
                    windGusts = h.num("wind_gusts_10m", i),
                    weatherCode = h.num("weather_code", i)?.toInt(),
                    windDirection = h.num("wind_direction_10m", i)?.toInt(),
                )
            }
        }.orEmpty()
        val daily = root["daily"]?.jsonObject
        val zone = ZoneOffset.ofTotalSeconds(offset)
        fun clock(v: Double?) = v?.let { Instant.ofEpochSecond(it.toLong()).atOffset(zone).toLocalTime().toString().take(5) }
        val days = daily?.let { d ->
            val times = d.arr("time")
            times.indices.map { i ->
                WeatherDay(
                    date = Instant.ofEpochSecond(times[i].jsonPrimitive.longOrNull ?: 0).atOffset(zone).toLocalDate().toString(),
                    tempMin = d.num("temperature_2m_min", i),
                    tempMax = d.num("temperature_2m_max", i),
                    precipitationSum = d.num("precipitation_sum", i),
                    windMax = d.num("wind_speed_10m_max", i),
                    weatherCode = d.num("weather_code", i)?.toInt(),
                    sunrise = clock(d.num("sunrise", i)),
                    sunset = clock(d.num("sunset", i)),
                    windDirection = d.num("wind_direction_10m_dominant", i)?.toInt(),
                )
            }
        }.orEmpty()
        return Forecast(hours, days, offset)
    }

    private fun JsonObject.arr(key: String): JsonArray = this[key]?.jsonArray ?: JsonArray(emptyList())
    private fun JsonObject.num(key: String, i: Int): Double? = this[key]?.jsonArray?.getOrNull(i)?.jsonPrimitive?.doubleOrNull

    /** Parseert een MeteoAlarm Atom-feed met CAP-velden; verlopen waarschuwingen worden weggelaten. */
    fun parseMeteoAlarm(input: InputStream, now: Long = System.currentTimeMillis()): List<WeatherWarning> {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = f.newDocumentBuilder().parse(input)
        val entries = doc.getElementsByTagNameNS("http://www.w3.org/2005/Atom", "entry")
        val cap = "urn:oasis:names:tc:emergency:cap:1.2"
        val out = ArrayList<WeatherWarning>()
        for (i in 0 until entries.length) {
            val e = entries.item(i) as Element
            fun capText(name: String) = e.getElementsByTagNameNS(cap, name).item(0)?.textContent?.trim().orEmpty()
            fun atom(name: String) = e.getElementsByTagNameNS("http://www.w3.org/2005/Atom", name).item(0)?.textContent?.trim().orEmpty()
            val geocode = e.getElementsByTagNameNS(cap, "geocode").item(0) as? Element
            val code = geocode?.getElementsByTagName("value")?.item(0)?.textContent?.trim().orEmpty()
            val links = e.getElementsByTagNameNS("http://www.w3.org/2005/Atom", "link")
            val emma = (0 until links.length).firstNotNullOfOrNull { j ->
                EMMA_LINK.find((links.item(j) as Element).getAttribute("href"))?.groupValues?.get(1)
            }.orEmpty()
            val expires = parseTime(capText("expires"))
            if (expires != null && expires < now) continue
            if (capText("status").isNotEmpty() && capText("status") != "Actual") continue
            out += WeatherWarning(
                id = capText("identifier").ifEmpty { atom("id") },
                event = capText("event"),
                severity = capText("severity"),
                areaName = capText("areaDesc"),
                areaCode = code,
                onset = parseTime(capText("onset")),
                expires = expires,
                title = atom("title"),
                polygon = capText("polygon"),
                emmaId = emma,
            )
        }
        return out
    }

    /** Valt het punt binnen het CAP-polygoon (ray casting)? */
    fun polygonContains(polygon: String, lat: Double, lon: Double): Boolean {
        val pts = polygon.trim().split(Regex("\\s+")).mapNotNull { p ->
            val c = p.split(','); if (c.size != 2) null else c[0].toDoubleOrNull()?.let { a -> c[1].toDoubleOrNull()?.let { b -> a to b } }
        }
        if (pts.size < 3) return false
        var inside = false
        var j = pts.size - 1
        for (i in pts.indices) {
            val (yi, xi) = pts[i]; val (yj, xj) = pts[j]
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    private val EMMA_LINK = Regex("geocode=EMMA_ID:([A-Za-z0-9]+)")

    /**
     * Waarschuwingen voor de plek van de community: polygoon bevat het punt, anders komt de gekozen regio overeen op
     * code (geocode of EMMA_ID uit de link) of op naam (design D2).
     */
    fun relevant(
        warnings: List<WeatherWarning>, lat: Double?, lon: Double?, regionCode: String?, regionName: String? = null,
    ): List<WeatherWarning> {
        val name = regionName?.let(::normalize)?.takeIf { it.isNotEmpty() }
        return warnings.filter { w ->
            when {
                w.polygon.isNotBlank() && lat != null && lon != null -> polygonContains(w.polygon, lat, lon)
                !regionCode.isNullOrBlank() -> w.areaCode.equals(regionCode, true) || w.emmaId.equals(regionCode, true) ||
                    (name != null && normalize(w.areaName) == name)
                else -> false
            }
        }
    }

    /** Waarschuwingen voor het gebied van de gemeenschap; leeg als er geen regio of locatie is om op te koppelen. */
    fun local(warnings: List<WeatherWarning>, lat: Double?, lon: Double?, area: WarningArea): List<WeatherWarning> = when (area) {
        is WarningArea.Region -> relevant(warnings, lat, lon, area.code, area.name)
        is WarningArea.Location -> relevant(warnings, lat, lon, null)
        else -> emptyList()
    }

    private fun normalize(s: String) =
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().trim()

    /** Ernst als getal: 0 onbekend/groen, 1 geel, 2 oranje, 3 rood. */
    fun severityRank(severity: String) = when (severity) {
        "Moderate" -> 1
        "Severe" -> 2
        "Extreme" -> 3
        else -> 0
    }

    private fun parseTime(s: String): Long? = runCatching { OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()

    /** Kleur en Nederlandse naam bij een CAP-ernst (MeteoAlarm-codes geel/oranje/rood). */
    fun severityLabel(severity: String) = when (severity) {
        "Minor" -> tr("Groen/geel (minder ernstig)")
        "Moderate" -> tr("Code geel")
        "Severe" -> tr("Code oranje")
        "Extreme" -> tr("Code rood")
        else -> severity
    }

    /** WMO-weercode in het Nederlands. */
    fun weatherCode(code: Int?): String = when (code) {
        null -> "–"
        0 -> tr("Onbewolkt"); 1 -> tr("Licht bewolkt"); 2 -> tr("Half bewolkt"); 3 -> tr("Bewolkt")
        45, 48 -> tr("Mist")
        51, 53, 55 -> tr("Motregen"); 56, 57 -> tr("Ijzel (motregen)")
        61 -> tr("Lichte regen"); 63 -> tr("Regen"); 65 -> tr("Zware regen"); 66, 67 -> tr("Ijzel")
        71 -> tr("Lichte sneeuw"); 73 -> tr("Sneeuw"); 75 -> tr("Zware sneeuw"); 77 -> tr("Korrelsneeuw")
        80 -> tr("Lichte buien"); 81 -> tr("Buien"); 82 -> tr("Zware buien"); 85, 86 -> tr("Sneeuwbuien")
        95 -> tr("Onweer"); 96, 99 -> tr("Onweer met hagel")
        else -> tr("Code %s", code)
    }
}
