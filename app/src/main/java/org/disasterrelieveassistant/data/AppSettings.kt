package org.disasterrelieveassistant.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Weergave: volgt het toestel, of vast licht/donker. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Instellingen per toestel (niet gesynchroniseerd). */
data class Settings(
    val locationIntervalSec: Int = 60,
    val locationPaused: Boolean = false,
    val staleMinutes: Int = 5,
    val maxConnections: Int = 4,
    val lastGroup: Int = 1,
    val weatherStaleHours: Int = 12,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** HLC-wandtijd van de nieuwste logboekregel die de coordinator gezien heeft. */
    val activitySeen: Long = 0,
    /** Al gevraagd wie de gebruiker is (zelfregistratie na aanmaken of toetreden). */
    val selfSetupAsked: Boolean = false,
    /** Na zoveel uur zonder eigen statusmelding volgt een notificatie "Hoe gaat het met jou?". */
    val selfStatusHours: Int = 6,
    val protomapsBuildsUrl: String = "https://build-metadata.protomaps.dev/builds.json",
    val protomapsBaseUrl: String = "https://build.protomaps.com/",
    val overpassUrl: String = "https://overpass-api.de/api/interpreter",
    val openMeteoUrl: String = "https://api.open-meteo.com/v1/forecast",
    val meteoAlarmUrl: String = "https://feeds.meteoalarm.org/feeds/meteoalarm-legacy-atom-",
    val nominatimUrl: String = "https://nominatim.openstreetmap.org/search",
)

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _flow = MutableStateFlow(read())
    val flow: StateFlow<Settings> = _flow
    val value: Settings get() = _flow.value

    private fun read(): Settings {
        val d = Settings()
        return Settings(
            locationIntervalSec = prefs.getInt("locationIntervalSec", d.locationIntervalSec),
            locationPaused = prefs.getBoolean("locationPaused", d.locationPaused),
            staleMinutes = prefs.getInt("staleMinutes", d.staleMinutes),
            maxConnections = prefs.getInt("maxConnections", d.maxConnections),
            lastGroup = prefs.getInt("lastGroup", d.lastGroup),
            weatherStaleHours = prefs.getInt("weatherStaleHours", d.weatherStaleHours),
            theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: d.theme,
            activitySeen = prefs.getLong("activitySeen", d.activitySeen),
            selfSetupAsked = prefs.getBoolean("selfSetupAsked", d.selfSetupAsked),
            selfStatusHours = prefs.getInt("selfStatusHours", d.selfStatusHours),
            protomapsBuildsUrl = prefs.getString("protomapsBuildsUrl", null) ?: d.protomapsBuildsUrl,
            protomapsBaseUrl = prefs.getString("protomapsBaseUrl", null) ?: d.protomapsBaseUrl,
            overpassUrl = prefs.getString("overpassUrl", null) ?: d.overpassUrl,
            openMeteoUrl = prefs.getString("openMeteoUrl", null) ?: d.openMeteoUrl,
            meteoAlarmUrl = prefs.getString("meteoAlarmUrl", null) ?: d.meteoAlarmUrl,
            nominatimUrl = prefs.getString("nominatimUrl", null) ?: d.nominatimUrl,
        )
    }

    fun update(f: (Settings) -> Settings) {
        val s = f(value)
        prefs.edit()
            .putInt("locationIntervalSec", s.locationIntervalSec.coerceIn(10, 3600))
            .putBoolean("locationPaused", s.locationPaused)
            .putInt("staleMinutes", s.staleMinutes.coerceIn(1, 240))
            .putInt("maxConnections", s.maxConnections.coerceIn(1, 16))
            .remove("appLock") // vervallen app-vergrendeling (tot 1.5)
            .putInt("lastGroup", s.lastGroup)
            .putInt("weatherStaleHours", s.weatherStaleHours.coerceIn(1, 72))
            .putString("theme", s.theme.name)
            .putLong("activitySeen", s.activitySeen)
            .putBoolean("selfSetupAsked", s.selfSetupAsked)
            .putInt("selfStatusHours", s.selfStatusHours.coerceIn(1, 72))
            .putString("protomapsBuildsUrl", s.protomapsBuildsUrl)
            .putString("protomapsBaseUrl", s.protomapsBaseUrl)
            .putString("overpassUrl", s.overpassUrl)
            .putString("openMeteoUrl", s.openMeteoUrl)
            .putString("meteoAlarmUrl", s.meteoAlarmUrl)
            .putString("nominatimUrl", s.nominatimUrl)
            .apply()
        _flow.value = read()
    }
}
