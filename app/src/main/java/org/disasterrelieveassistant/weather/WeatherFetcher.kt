package org.disasterrelieveassistant.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.core.event.WeatherFetched
import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.disasterrelieveassistant.data.Repository
import java.net.HttpURLConnection
import java.net.URL

/**
 * Haalt weer op zodra een toestel internet heeft en deelt het als event (spec weather-info, design D10).
 * Open-Meteo levert de verwachting (KNMI-modellen), MeteoAlarm de waarschuwingen; beide zonder API-key.
 */
object WeatherFetcher {
    const val DEFAULT_COUNTRY = "netherlands"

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
        c.setRequestProperty("User-Agent", "DisasterRelieveAssistant")
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            return c.inputStream.use { it.readBytes().decodeToString() }
        } finally {
            c.disconnect()
        }
    }

    suspend fun fetch(repo: Repository): Result<WeatherFetched> = withContext(Dispatchers.IO) {
        runCatching {
            val (lat, lon) = communityPoint(repo) ?: error("Geen locatie bekend voor het weer")
            val settings = repo.settings.value
            val forecast = WeatherParsers.parseOpenMeteo(get(WeatherParsers.openMeteoUrl(settings.openMeteoUrl, lat, lon)))
            val country = repo.state.value.settings.meteoAlarmCountry ?: DEFAULT_COUNTRY
            val warnings = runCatching {
                WeatherParsers.parseMeteoAlarm(get(settings.meteoAlarmUrl + country).byteInputStream())
            }
            val event = WeatherFetched(
                lat = lat, lon = lon, fetchedAt = System.currentTimeMillis(),
                hours = forecast.hours.filter { it.time >= System.currentTimeMillis() - 3_600_000 }.take(48),
                days = forecast.days,
                warnings = warnings.getOrDefault(emptyList()),
                warningsFetched = warnings.isSuccess,
                source = "Open-Meteo (KNMI) · MeteoAlarm ($country)",
            )
            withContext(Dispatchers.Main) { repo.emit(event) }
            event
        }
    }

    /** Alle regio's in de feed van nu, voor de keuze van de beheerder. */
    suspend fun regions(repo: Repository): Result<List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        runCatching {
            val country = repo.state.value.settings.meteoAlarmCountry ?: DEFAULT_COUNTRY
            WeatherParsers.parseMeteoAlarm(get(repo.settings.value.meteoAlarmUrl + country).byteInputStream(), now = 0)
                .filter { it.areaCode.isNotBlank() }.map { it.areaCode to it.areaName }.distinct().sortedBy { it.second }
        }
    }
}
