package org.disasterrelieveassistant.core.weather

import java.util.Locale
import kotlinx.serialization.json.Json
import org.disasterrelieveassistant.core.i18n.I18n
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class MeteoRegion(val code: String, val name: String)

/**
 * Een MeteoAlarm-land: [feed] is de naam in de feed-URL; zonder [regions] koppelen de waarschuwingen op polygoon.
 * [name] is de Nederlandse naam uit de assets; [displayName] volgt de taal van de app.
 */
data class MeteoCountry(val iso: String, val feed: String, val name: String, val regions: List<MeteoRegion>) {
    val englishName: String get() = Locale("", iso).getDisplayCountry(Locale.ENGLISH)
    val displayName: String get() = if (I18n.english) englishName else name

    /** Hoort [label] (bijv. het laatste deel van een Nominatim-adres) bij dit land, in het Nederlands of Engels? */
    fun matches(label: String) = name.equals(label, ignoreCase = true) || englishName.equals(label, ignoreCase = true)
}

/**
 * Landen en waarschuwingsregio's van MeteoAlarm, offline meegeleverd (asset `weather/regions.json`, gegenereerd met
 * `scripts/gen_meteo_regions.py`; design D1 van task-requests-and-weather-alerts).
 */
class MeteoRegions(val countries: List<MeteoCountry>) {
    fun country(feed: String?): MeteoCountry? = countries.firstOrNull { it.feed == feed }
    fun byIso(iso: String?): MeteoCountry? = countries.firstOrNull { it.iso.equals(iso, ignoreCase = true) }

    companion object {
        /** Opgeslagen als land wanneer de gemeenschap buiten het gebied van MeteoAlarm ligt. */
        const val NO_COVERAGE = "none"

        fun parse(json: String): MeteoRegions {
            val root = Json.parseToJsonElement(json).jsonObject
            val countries = root["countries"]!!.jsonArray.map { c ->
                val o = c.jsonObject
                MeteoCountry(
                    iso = o["iso"]!!.jsonPrimitive.content,
                    feed = o["feed"]!!.jsonPrimitive.content,
                    name = o["name"]!!.jsonPrimitive.content,
                    regions = (o["regions"] as? JsonArray).orEmpty().map { r ->
                        val a = r.jsonArray
                        MeteoRegion(a[0].jsonPrimitive.content, a[1].jsonPrimitive.content)
                    },
                )
            }
            return MeteoRegions(countries)
        }
    }
}

/** Voor welk gebied de waarschuwingen gelden (spec weather-info "Waarschuwingsregio"). */
sealed interface WarningArea {
    /** Nog geen land gekozen: er wordt geen waarschuwingsfeed opgehaald. */
    data object NoCountry : WarningArea
    /** Land buiten MeteoAlarm: geen waarschuwingen beschikbaar. */
    data object NoCoverage : WarningArea
    /** Land met regio's, maar nog geen regio gekozen: alle waarschuwingen van het land zijn mogelijk van toepassing. */
    data class NoRegion(val country: MeteoCountry?) : WarningArea
    /** Gekozen regio (waarschuwingen met een polygoon gaan op de locatie). */
    data class Region(val country: MeteoCountry?, val code: String, val name: String) : WarningArea
    /** Land zonder regiolijst: koppelen op de locatie van de gemeenschap (polygonen). */
    data class Location(val country: MeteoCountry?) : WarningArea

    companion object {
        fun of(regions: MeteoRegions, countryFeed: String?, regionCode: String?, regionName: String?): WarningArea {
            val country = regions.country(countryFeed)
            return when {
                countryFeed.isNullOrBlank() -> NoCountry
                countryFeed == MeteoRegions.NO_COVERAGE -> NoCoverage
                !regionCode.isNullOrBlank() -> Region(country, regionCode, regionName ?: regionCode)
                country != null && country.regions.isEmpty() -> Location(country)
                else -> NoRegion(country)
            }
        }
    }
}
