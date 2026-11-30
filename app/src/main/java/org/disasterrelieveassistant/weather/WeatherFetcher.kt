package org.disasterrelieveassistant.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.core.event.WeatherFetched
import org.disasterrelieveassistant.core.weather.MeteoRegions
import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import java.net.HttpURLConnection
import java.net.URL
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Haalt weer op zodra een toestel internet heeft en deelt het als event (spec weather-info, design D10).
 * Open-Meteo levert de verwachting (KNMI-modellen), MeteoAlarm de waarschuwingen; beide zonder API-key.
 */
object WeatherFetcher {
    /**
     * De plek waarvoor het weer geldt: de locatie van de gemeenschap, anders het midden van het nieuwste kaartpakket,
     * de eigen locatie of het eerste huis.
     */
    fun communityPoint(repo: Repository): Pair<Double, Double>? {
        val s = repo.state.value
        s.settings.location?.let { return it.lat to it.lon }
        s.activeMapPackages.maxByOrNull { it.event.createdAt }?.bbox?.let { return (it.south + it.north) / 2 to (it.west + it.east) / 2 }
        repo.locations.all().firstOrNull { it.member == repo.me }?.let { return it.lat to it.lon }
        s.addresses.values.firstOrNull()?.let { return it.lat to it.lon }
        return null
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.setRequestProperty("User-Agent", Fixed.USER_AGENT)
        try {
            if (c.responseCode != 200) error(tr("HTTP %s", c.responseCode))
            return c.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            c.disconnect()
        }
    }

    suspend fun fetch(repo: Repository): Result<WeatherFetched> = withContext(Dispatchers.IO) {
        runCatching {
            val (lat, lon) = communityPoint(repo) ?: error(tr("Geen locatie bekend voor het weer"))
            // Zonder gekozen land (of buiten MeteoAlarm) geen waarschuwingsfeed; het land kiest de coordinator (design D1).
            val chosen = repo.state.value.settings.meteoAlarmCountry?.takeIf { it.isNotBlank() }
            val country = chosen?.takeIf { it != MeteoRegions.NO_COVERAGE }
            // KNMI-modellen alleen voor Nederland (of zolang er nog geen land gekozen is); elders het beste lokale model.
            val model = if (chosen == null || chosen == "netherlands") "knmi_seamless" else "best_match"
            val forecast = WeatherParsers.parseOpenMeteo(get(WeatherParsers.openMeteoUrl(Fixed.OPEN_METEO_URL, lat, lon, model)))
            val warnings = country?.let { c ->
                runCatching { WeatherParsers.parseMeteoAlarm(get(Fixed.METEOALARM_URL + c).byteInputStream()) }
            }
            val event = WeatherFetched(
                lat = lat, lon = lon, fetchedAt = System.currentTimeMillis(),
                hours = forecast.hours.filter { it.time >= System.currentTimeMillis() - 3_600_000 }.take(48),
                days = forecast.days,
                warnings = warnings?.getOrNull().orEmpty(),
                warningsFetched = warnings?.isSuccess == true,
                source = (if (model == "knmi_seamless") tr("Open-Meteo (KNMI)") else tr("Open-Meteo")) + (country?.let { tr(" · MeteoAlarm (%s)", it) } ?: ""),
            )
            withContext(Dispatchers.Main) { repo.emit(event) }
            event
        }
    }
}
