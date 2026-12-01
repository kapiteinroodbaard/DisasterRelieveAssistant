package org.disasterrelieveassistant.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.disasterrelieveassistant.core.i18n.AppLanguage

/** Weergave: volgt het toestel, of vast licht/donker. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Vaste waarden die de gebruiker niet hoeft te kiezen (spec app-settings "Vaste technische waarden"). */
object Fixed {
    const val LOCATION_INTERVAL_SEC = 60
    /** Locatie grijs op de kaart na zoveel minuten. */
    const val STALE_MINUTES = 5
    const val MAX_CONNECTIONS = 4
    const val WEATHER_STALE_HOURS = 12
    /** Na zoveel uur zonder eigen statusmelding volgt "Hoe gaat het met jou?". */
    const val SELF_STATUS_HOURS = 6
    const val PROTOMAPS_BUILDS_URL = "https://build-metadata.protomaps.dev/builds.json"
    const val PROTOMAPS_BASE_URL = "https://build.protomaps.com/"
    const val OVERPASS_URL = "https://overpass-api.de/api/interpreter"
    const val OPEN_METEO_URL = "https://api.open-meteo.com/v1/forecast"
    const val METEOALARM_URL = "https://feeds.meteoalarm.org/feeds/meteoalarm-legacy-atom-"
    const val NOMINATIM_URL = "https://nominatim.openstreetmap.org/search"
    /** Herkenbare User-Agent voor alle internetbronnen (gebruiksbeleid OSM/Overpass/Nominatim: uniek per app). */
    val USER_AGENT = "DisasterRelieveAssistant/${org.disasterrelieveassistant.BuildConfig.VERSION_NAME} (+https://github.com/kapiteinroodbaard/DisasterRelieveAssistant)"
    const val OSM_COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"
    const val OPEN_METEO_SITE_URL = "https://open-meteo.com/"
    const val METEOALARM_SITE_URL = "https://www.meteoalarm.org/"
}

/** Instellingen per toestel (niet gesynchroniseerd). */
data class Settings(
    val lastGroup: Int = 1,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** HLC-wandtijd van de nieuwste logboekregel die de coordinator gezien heeft. */
    val activitySeen: Long = 0,
    /** Al gevraagd wie de gebruiker is (zelfregistratie na aanmaken of toetreden). */
    val selfSetupAsked: Boolean = false,
    /** Delen met anderen via Bluetooth, wifi in de buurt (LAN en Wi-Fi Aware) en internet; per telefoon. */
    val shareBluetooth: Boolean = true,
    val shareWifi: Boolean = true,
    /** Standaard uit: pas aan als de gebruiker het zelf aanzet. */
    val shareInternet: Boolean = false,
    /** Mededelingen die de gebruiker op Nu met ✕ verborg; op het scherm Mededelingen blijven ze staan. */
    val hiddenAnnouncements: Set<String> = emptySet(),
    /** Uitleg bij het eerste bezoek aan een scherm tonen (Instellingen). */
    val tutorialsOn: Boolean = true,
    /** Uitleg die de gebruiker al zag of oversloeg ([org.disasterrelieveassistant.ui.Tutorials]). */
    val tutorialsSeen: Set<String> = emptySet(),
    /** Taal van de app; wisselen herstart de app ([org.disasterrelieveassistant.util.restartApp]). */
    val language: AppLanguage = AppLanguage.SYSTEM,
) {
    /** Bewust offline: alle drie uit; delen (en daarmee locatie) gaat niet vanzelf weer aan. */
    val sharingOff: Boolean get() = !shareBluetooth && !shareWifi && !shareInternet
}

class AppSettings(context: Context) {
    companion object {
        /** De gekozen taal, ook leesbaar vóór de rest van de app start ([org.disasterrelieveassistant.App]). */
        fun language(context: Context) = language(context.getSharedPreferences("settings", Context.MODE_PRIVATE))

        private fun language(prefs: android.content.SharedPreferences) =
            AppLanguage.entries.firstOrNull { it.name == prefs.getString("language", null) } ?: AppLanguage.SYSTEM
    }

    /** Instellingen die sinds 2.9 vaste waarden zijn ([Fixed]) of vervallen (locatie pauzeren: 2.14, nu via Nu); oude opgeslagen waarden worden opgeruimd. */
    private val obsoleteKeys = listOf(
        "locationIntervalSec", "staleMinutes", "maxConnections", "weatherStaleHours", "selfStatusHours",
        "locationPaused", "protomapsBuildsUrl", "protomapsBaseUrl", "overpassUrl", "openMeteoUrl", "meteoAlarmUrl", "nominatimUrl",
    )

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _flow = MutableStateFlow(read())
    val flow: StateFlow<Settings> = _flow
    val value: Settings get() = _flow.value

    private fun read(): Settings {
        val d = Settings()
        return Settings(
            lastGroup = prefs.getInt("lastGroup", d.lastGroup),
            theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: d.theme,
            activitySeen = prefs.getLong("activitySeen", d.activitySeen),
            selfSetupAsked = prefs.getBoolean("selfSetupAsked", d.selfSetupAsked),
            // Tot 2.26 was er één schakelaar ("sharingOff"); uit blijft uit, aan wordt Bluetooth en wifi.
            shareBluetooth = prefs.getBoolean("shareBluetooth", !prefs.getBoolean("sharingOff", false)),
            shareWifi = prefs.getBoolean("shareWifi", !prefs.getBoolean("sharingOff", false)),
            shareInternet = prefs.getBoolean("shareInternet", d.shareInternet),
            hiddenAnnouncements = prefs.getStringSet("hiddenAnnouncements", null)?.toSet() ?: d.hiddenAnnouncements,
            tutorialsOn = prefs.getBoolean("tutorialsOn", d.tutorialsOn),
            tutorialsSeen = prefs.getStringSet("tutorialsSeen", null)?.toSet() ?: d.tutorialsSeen,
            language = language(prefs),
        )
    }

    fun update(f: (Settings) -> Settings) {
        val s = f(value)
        prefs.edit()
            .remove("appLock") // vervallen app-vergrendeling (tot 1.5)
            .also { e -> obsoleteKeys.forEach { e.remove(it) } }
            .putInt("lastGroup", s.lastGroup)
            .putString("theme", s.theme.name)
            .putLong("activitySeen", s.activitySeen)
            .putBoolean("selfSetupAsked", s.selfSetupAsked)
            .remove("sharingOff")
            .putBoolean("shareBluetooth", s.shareBluetooth)
            .putBoolean("shareWifi", s.shareWifi)
            .putBoolean("shareInternet", s.shareInternet)
            .putStringSet("hiddenAnnouncements", s.hiddenAnnouncements)
            .putBoolean("tutorialsOn", s.tutorialsOn)
            .putStringSet("tutorialsSeen", s.tutorialsSeen)
            .putString("language", s.language.name)
            // Een taalwissel herstart direct het proces: dan synchroon wegschrijven, anders gaat hij verloren.
            .let { e -> if (s.language != value.language) e.commit() else e.apply() }
        _flow.value = read()
    }
}
