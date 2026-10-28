package org.disasterrelieveassistant.ui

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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.disasterrelieveassistant.core.event.CommunitySettings
import org.disasterrelieveassistant.core.event.WeatherWarning
import org.disasterrelieveassistant.core.weather.Sun
import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.weather.WeatherFetcher
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

private fun warningColor(severity: String) = when (severity) {
    "Extreme" -> Color(0xFFD32F2F); "Severe" -> Color(0xFFF57C00); "Moderate" -> Color(0xFFFBC02D); else -> Color(0xFF9E9E9E)
}

/** Weer (spec weather-info): verwachting, waarschuwingen en zonstanden, met ophaaltijd en veroudering. */
@Composable
fun WeatherScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val settings by repo.settings.flow.collectAsState()
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var regions by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    val w = state.weather
    val point = w?.let { it.lat to it.lon } ?: WeatherFetcher.communityPoint(repo)
    val isAdmin = repo.me?.let { state.isAdmin(it) } == true

    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Weer", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Zonstanden: altijd beschikbaar, ook zonder internet.
            point?.let { (lat, lon) ->
                val zone = ZoneId.systemDefault()
                val t = Sun.times(LocalDate.now(zone), lat, lon, zone)
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Text("Zon op: ${t.sunrise?.toLocalTime()?.toString()?.take(5) ?: "–"}", fontWeight = FontWeight.Bold)
                        Text("Zon onder: ${t.sunset?.toLocalTime()?.toString()?.take(5) ?: "–"}", fontWeight = FontWeight.Bold)
                    }
                }
            } ?: Hint("Nog geen locatie bekend om zonstanden te berekenen.")

            if (w == null) {
                Hint("Nog geen weerbericht. Zodra een toestel even internet heeft, wordt het weer opgehaald en gedeeld.")
            } else {
                val stale = System.currentTimeMillis() - w.fetchedAt > settings.weatherStaleHours * 3_600_000L
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (stale) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(Modifier.padding(12.dp)) {
                        if (stale) Text("VEROUDERD", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        Text("Opgehaald ${ago(w.fetchedAt)} (${timeText(w.fetchedAt)}) door ${state.memberName(state.weatherFetchedBy)}")
                        Hint(w.source)
                    }
                }

                SectionTitle("Waarschuwingen")
                val local = WeatherParsers.relevant(w.warnings, w.lat, w.lon, state.settings.meteoAlarmRegion)
                val other = w.warnings - local.toSet()
                when {
                    !w.warningsFetched -> Hint("Waarschuwingen konden niet worden opgehaald.")
                    local.isEmpty() -> Text("Geen waarschuwingen voor dit gebied.")
                }
                local.forEach { WarningCard(it) }
                if (other.isNotEmpty()) {
                    Hint("Elders in het land: " + other.map { "${it.areaName} (${WeatherParsers.severityLabel(it.severity).lowercase()})" }.distinct().joinToString())
                }
                Hint("Bron waarschuwingen: MeteoAlarm (EUMETNET), CC BY 4.0.")

                SectionTitle("Komende uren")
                val hourFmt = SimpleDateFormat("EEE HH:mm", Locale("nl"))
                WeatherRow("Tijd", "Temp.", "Neerslag", "Wind", "Weer", header = true)
                w.hours.take(24).forEach { h ->
                    WeatherRow(
                        hourFmt.format(Date(h.time)),
                        h.temperature?.let { "%.0f °C".format(it) } ?: "–",
                        h.precipitation?.let { "%.1f mm".format(it) } ?: "–",
                        (h.windSpeed?.let { "%.0f".format(it) } ?: "–") + (h.windGusts?.let { " (%.0f)".format(it) } ?: ""),
                        WeatherParsers.weatherCode(h.weatherCode),
                    )
                }
                Hint("Neerslag in millimeter per uur. Wind in km/u: gemiddeld, met windstoten tussen haakjes.")

                SectionTitle("Komende dagen")
                val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale("nl"))
                WeatherRow("Dag", "Min–max", "Neerslag", "Wind max", "Weer", header = true)
                w.days.forEach { d ->
                    WeatherRow(
                        runCatching { LocalDate.parse(d.date).format(dayFmt) }.getOrDefault(d.date),
                        "${d.tempMin?.let { "%.0f".format(it) } ?: "–"}–${d.tempMax?.let { "%.0f °C".format(it) } ?: "–"}",
                        d.precipitationSum?.let { "%.1f mm".format(it) } ?: "–",
                        d.windMax?.let { "%.0f".format(it) } ?: "–",
                        WeatherParsers.weatherCode(d.weatherCode),
                    )
                }
                Hint("Neerslag: totaal per dag. Wind max: hoogste gemiddelde windsnelheid in km/u.")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                Button(onClick = {
                    status = "Ophalen…"
                    scope.launch { status = WeatherFetcher.fetch(repo).fold({ "Bijgewerkt" }, { "Mislukt: ${it.message}" }) }
                }) { Text("Nu ophalen (internet)") }
                if (isAdmin) OutlinedButton(onClick = {
                    scope.launch { regions = WeatherFetcher.regions(repo).getOrElse { status = "Regio's ophalen mislukt: ${it.message}"; null } }
                }) { Text("Regio kiezen") }
            }
            status?.let { Hint(it) }
            state.settings.meteoAlarmRegionName?.let { Hint("Gekozen waarschuwingsregio: $it") }
        }
    }

    regions?.let { list ->
        AlertDialog(
            onDismissRequest = { regions = null },
            title = { Text("Waarschuwingsregio") },
            text = {
                if (list.isEmpty()) Text("De feed bevat nu geen regio's met een code. Waarschuwingen met een gebied (polygoon) worden automatisch op de plek van de community gefilterd.")
                else LazyColumn {
                    items(list) { (code, name) ->
                        Text("$name ($code)", Modifier.fillMaxWidth().clickable {
                            repo.emit(CommunitySettings(state.settings.meteoAlarmCountry ?: WeatherFetcher.DEFAULT_COUNTRY, code, name))
                            regions = null
                        }.padding(vertical = 10.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { regions = null }) { Text("Sluiten") } },
        )
    }
}

/** Eén regel van de weertabel; vaste kolombreedtes zodat koppen en waarden onder elkaar staan. */
@Composable
private fun WeatherRow(time: String, temp: String, rain: String, wind: String, sky: String, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(time, Modifier.width(80.dp), style = style)
        Text(temp, Modifier.width(64.dp), style = style)
        Text(rain, Modifier.width(60.dp), style = style)
        Text(wind, Modifier.width(56.dp), style = style)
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
            Hint("Geldig " + (w.onset?.let { timeText(it) } ?: "nu") + " tot " + (w.expires?.let { timeText(it) } ?: "onbekend"))
        }
    }
}
