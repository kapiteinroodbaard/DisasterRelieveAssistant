package org.disasterrelieveassistant.ui

import androidx.compose.ui.text.TextStyle
import org.disasterrelieveassistant.core.weather.Wind

import androidx.compose.material.icons.filled.ExpandLess

import androidx.compose.material.icons.filled.ExpandMore

import androidx.compose.foundation.layout.heightIn

import androidx.compose.foundation.layout.widthIn

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.event.WeatherFetched
import org.disasterrelieveassistant.core.event.WeatherWarning
import org.disasterrelieveassistant.core.weather.Sun
import org.disasterrelieveassistant.core.weather.WarningArea
import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.weather.WeatherFetcher
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import org.disasterrelieveassistant.core.i18n.I18n
import org.disasterrelieveassistant.core.i18n.tr

private fun warningColor(severity: String) = when (severity) {
    "Extreme" -> Color(0xFFD32F2F); "Severe" -> Color(0xFFF57C00); "Moderate" -> Color(0xFFFBC02D); else -> Color(0xFF9E9E9E)
}

/** Weer (spec weather-info): verwachting, waarschuwingen en zonstanden, met ophaaltijd en veroudering. */
@Composable
fun WeatherScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    val w = state.weather
    val point = w?.let { it.lat to it.lon } ?: WeatherFetcher.communityPoint(repo)
    val isAdmin = repo.me?.let { state.isAdmin(it) } == true
    val area = repo.warningArea(state)

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Weer"), nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Zonstanden: altijd beschikbaar, ook zonder internet.
            point?.let { (lat, lon) ->
                val zone = ZoneId.systemDefault()
                val t = Sun.times(LocalDate.now(zone), lat, lon, zone)
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Text(tr("Zon op: %s", t.sunrise?.toLocalTime()?.toString()?.take(5) ?: "–"), fontWeight = FontWeight.Bold)
                        Text(tr("Zon onder: %s", t.sunset?.toLocalTime()?.toString()?.take(5) ?: "–"), fontWeight = FontWeight.Bold)
                    }
                }
            } ?: Hint(tr("Nog geen locatie bekend om zonstanden te berekenen."))

            // Herinnering voor de coordinator zolang er geen land of regio is (spec weather-info "Waarschuwingsregio").
            if (isAdmin && (area is WarningArea.NoCountry || area is WarningArea.NoRegion)) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(tr("Kies de waarschuwingsregio van de gemeenschap"), fontWeight = FontWeight.Bold)
                        Text(tr("Dan toont de app de weerswaarschuwingen voor jullie gebied en krijgt iedereen een melding als er een bijkomt. Dit geldt voor alle leden."))
                        Button(onClick = { picking = true }, modifier = Modifier.padding(top = 8.dp)) { Text(tr("Regio kiezen")) }
                    }
                }
            }

            if (w == null) {
                Hint(tr("Nog geen weerbericht. Zodra een toestel even internet heeft, wordt het weer opgehaald en gedeeld."))
            } else {
                val stale = System.currentTimeMillis() - w.fetchedAt > Fixed.WEATHER_STALE_HOURS * 3_600_000L
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (stale) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        if (stale) Text("VEROUDERD", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        Text(tr("Opgehaald %s (%s) door %s", ago(w.fetchedAt), timeText(w.fetchedAt), state.memberName(state.weatherFetchedBy)))
                        Hint(w.source)
                        LinkText(tr("Weerdata door Open-Meteo.com (CC BY 4.0)"), Fixed.OPEN_METEO_SITE_URL)
                    }
                }

                SectionTitle(tr("Waarschuwingen"))
                Warnings(w, area, state.settings.location?.let { it.lat to it.lon })
                LinkText(tr("Bron waarschuwingen: MeteoAlarm (EUMETNET-leden), CC BY 4.0"), Fixed.METEOALARM_SITE_URL)

                SectionTitle(tr("Komende uren"))
                val hourFmt = SimpleDateFormat("EEE HH:mm", I18n.locale)
                WeatherRow(tr("Tijd"), tr("Temp."), tr("Neerslag"), { Text(tr("Wind"), style = it) }, tr("Weer"), header = true)
                w.hours.take(24).forEach { h ->
                    WeatherRow(
                        hourFmt.format(Date(h.time)),
                        h.temperature?.let { "%.0f °C".format(it) } ?: "–",
                        h.precipitation?.let { tr("%.1f mm").format(it) } ?: "–",
                        { WindIcon(h.windSpeed, h.windDirection) },
                        WeatherParsers.weatherCode(h.weatherCode),
                    )
                }
                Hint(tr("Neerslag in millimeter per uur. Windvaandel: slap = weinig wind, half = matige wind, recht uit = harde wind. Het pijltje wijst waar de wind heen waait."))

                SectionTitle(tr("Komende dagen"))
                val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", I18n.locale)
                WeatherRow(tr("Dag"), tr("Min–max"), tr("Neerslag"), { Text(tr("Wind"), style = it) }, tr("Weer"), header = true)
                w.days.forEach { d ->
                    WeatherRow(
                        runCatching { LocalDate.parse(d.date).format(dayFmt) }.getOrDefault(d.date),
                        "${d.tempMin?.let { "%.0f".format(it) } ?: "–"}–${d.tempMax?.let { "%.0f °C".format(it) } ?: "–"}",
                        d.precipitationSum?.let { tr("%.1f mm").format(it) } ?: "–",
                        { WindIcon(d.windMax, d.windDirection) },
                        WeatherParsers.weatherCode(d.weatherCode),
                    )
                }
                Hint(tr("Neerslag: totaal per dag. Wind: de hardste wind van de dag."))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                Button(onClick = {
                    status = tr("Ophalen…")
                    scope.launch { status = WeatherFetcher.fetch(repo).fold({ tr("Bijgewerkt") }, { tr("Mislukt: %s", it.message) }) }
                }) { Text(tr("Nu ophalen (internet)")) }
                if (isAdmin) OutlinedButton(onClick = { picking = true }) { Text(tr("Regio kiezen")) }
            }
            status?.let { Hint(it) }
            Hint(tr("Waarschuwingsregio: ") + areaText(area))
        }
    }

    if (picking) {
        WarningRegionDialog(
            repo.meteoRegions,
            repo.meteoRegions.country(state.settings.meteoAlarmCountry) ?: repo.meteoRegions.guessCountry(state.settings.location?.label),
            onDismiss = { picking = false },
        ) {
            repo.emit(it)
            picking = false
            // Meteen de waarschuwingen van het (nieuwe) land ophalen als er internet is.
            scope.launch { WeatherFetcher.fetch(repo) }
        }
    }
}

fun areaText(area: WarningArea) = when (area) {
    WarningArea.NoCountry -> tr("nog geen land gekozen")
    WarningArea.NoCoverage -> tr("buiten MeteoAlarm (geen waarschuwingen)")
    is WarningArea.NoRegion -> tr("%s, nog geen regio gekozen", area.country?.displayName ?: tr("land"))
    is WarningArea.Region -> area.name + (area.country?.let { " (${it.displayName})" } ?: "")
    is WarningArea.Location -> tr("op de locatie van de gemeenschap") + (area.country?.let { " (${it.displayName})" } ?: "")
}

/** Waarschuwingen voor het gebied, die van de rest van het land, of uitleg waarom er geen zijn (spec weather-info). */
@Composable
private fun Warnings(w: WeatherFetched, area: WarningArea, location: Pair<Double, Double>?) {
    val lat = location?.first ?: w.lat
    val lon = location?.second ?: w.lon
    when {
        area == WarningArea.NoCountry -> { Text(tr("Nog geen land gekozen voor weerswaarschuwingen.")); return }
        area == WarningArea.NoCoverage -> { Text(tr("Voor dit gebied zijn geen weerswaarschuwingen beschikbaar; MeteoAlarm dekt alleen Europa.")); return }
        !w.warningsFetched -> { Hint(tr("Waarschuwingen konden niet worden opgehaald.")); return }
    }
    if (area is WarningArea.NoRegion) {
        Text(tr("Nog geen waarschuwingsregio gekozen. Deze waarschuwingen gelden ergens in het land en zijn mogelijk van toepassing:"))
        if (w.warnings.isEmpty()) Text(tr("Geen waarschuwingen in het land."))
        w.warnings.sortedByDescending { WeatherParsers.severityRank(it.severity) }.forEach { WarningCard(it) }
        return
    }
    val local = WeatherParsers.local(w.warnings, lat, lon, area)
    val other = w.warnings - local.toSet()
    if (local.isEmpty()) Text(tr("Geen waarschuwingen voor dit gebied."))
    local.sortedByDescending { WeatherParsers.severityRank(it.severity) }.forEach { WarningCard(it) }
    if (other.isNotEmpty()) {
        Hint(tr("Elders in het land: ") + other.map { "${it.areaName} (${WeatherParsers.severityLabel(it.severity).lowercase()})" }.distinct().joinToString())
    }
}

/** Eén regel van de weertabel; vaste kolombreedtes zodat koppen en waarden onder elkaar staan. */
@Composable
private fun WeatherRow(time: String, temp: String, rain: String, wind: @Composable (TextStyle) -> Unit, sky: String, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(time, Modifier.width(80.dp), style = style)
        Text(temp, Modifier.width(64.dp), style = style)
        Text(rain, Modifier.width(60.dp), style = style)
        Box(Modifier.width(56.dp)) { wind(style) }
        Text(sky, Modifier.weight(1f), style = if (header) style else MaterialTheme.typography.bodySmall)
    }
    if (header) HorizontalDivider()
}

@Composable
private fun WarningCard(w: WeatherWarning) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = warningColor(w.severity).copy(alpha = 0.35f))) {
        Column(Modifier.padding(12.dp)) {
            Text("${WeatherParsers.severityLabel(w.severity)}: ${w.event}", fontWeight = FontWeight.Bold)
            Text(w.areaName)
            val upcoming = w.onset?.let { it > System.currentTimeMillis() } == true
            Hint(
                (if (upcoming) tr("Vanaf %s", timeText(w.onset!!)) else tr("Geldig ") + (w.onset?.let { timeText(it) } ?: tr("nu"))) +
                    tr(" tot ") + (w.expires?.let { timeText(it) } ?: tr("onbekend")),
            )
        }
    }
}

private fun weatherIcon(code: Int?) = when (code) {
    null, 0, 1 -> Icons.Default.WbSunny
    2 -> Icons.Default.WbCloudy
    3, 45, 48 -> Icons.Default.Cloud
    in 71..77, 85, 86 -> Icons.Default.AcUnit
    95, 96, 99 -> Icons.Default.Thunderstorm
    else -> Icons.Default.Umbrella
}

/**
 * Klein weerkaartje bovenaan Nu (zodat gestreste gebruikers het weer niet onder Meer hoeven te zoeken): weer van nu,
 * neerslag, wind en zon op/onder. Aantikken opent het weerscherm.
 */
@Composable
fun WeatherSummaryCard(repo: Repository, state: CommunityState, now: Long, onOpen: () -> Unit) {
    val w = state.weather
    val point = w?.let { it.lat to it.lon } ?: WeatherFetcher.communityPoint(repo)
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Het uur dat nu loopt; de lijst begint soms een paar uur in het verleden.
            val h = w?.hours?.lastOrNull { it.time <= now } ?: w?.hours?.firstOrNull()
            if (w == null || h == null) Text(tr("Nog geen weerbericht. Het wordt opgehaald zodra een telefoon internet heeft."))
            else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(weatherIcon(h.weatherCode), null, Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        (h.temperature?.let { "%.0f °C · ".format(it) } ?: "") + WeatherParsers.weatherCode(h.weatherCode),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Weer openen"))
                }
                Text(
                    tr("Neerslag ") + (h.precipitation?.let { tr("%.1f mm").format(it) } ?: "–") +
                        " · " + Wind.describe(h.windSpeed, h.windDirection),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (now - w.fetchedAt > Fixed.WEATHER_STALE_HOURS * 3_600_000L) {
                    Text(tr("Verouderd: opgehaald %s", ago(w.fetchedAt, now)), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            }
            // Zon op/onder wordt berekend en is er dus ook zonder internet.
            point?.let { (lat, lon) ->
                val zone = ZoneId.systemDefault()
                val t = Sun.times(LocalDate.now(zone), lat, lon, zone)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WbTwilight, tr("Zon op"), Modifier.size(20.dp))
                    Icon(Icons.Default.ArrowUpward, null, Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t.sunrise?.toLocalTime()?.toString()?.take(5) ?: "–", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(24.dp))
                    Icon(Icons.Default.WbTwilight, tr("Zon onder"), Modifier.size(20.dp))
                    Icon(Icons.Default.ArrowDownward, null, Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t.sunset?.toLocalTime()?.toString()?.take(5) ?: "–", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Weer op de kaart: een ronde knop met het weericoon onder de andere kaartknoppen; uitgeklapt toont de kaart het
 * weerkaartje (tik daarop opent het weerscherm).
 */
@Composable
fun MapWeatherButton(state: CommunityState, now: Long, open: Boolean, onToggle: () -> Unit) {
    val h = state.weather?.let { w -> w.hours.lastOrNull { it.time <= now } ?: w.hours.firstOrNull() }
    androidx.compose.material3.SmallFloatingActionButton(
        onClick = onToggle, modifier = Modifier.size(48.dp),
        containerColor = if (open) MaterialTheme.colorScheme.primaryContainer else androidx.compose.material3.FloatingActionButtonDefaults.containerColor,
    ) {
        Icon(weatherIcon(h?.weatherCode), if (open) tr("Weer verbergen") else tr("Weer tonen"))
    }
}
