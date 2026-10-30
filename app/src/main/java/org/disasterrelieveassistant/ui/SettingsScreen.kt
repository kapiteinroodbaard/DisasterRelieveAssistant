package org.disasterrelieveassistant.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.BuildConfig
import org.disasterrelieveassistant.core.event.DataCategory
import org.disasterrelieveassistant.core.event.DataCleared
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.core.event.HeadquartersSet
import org.disasterrelieveassistant.core.event.TaskLimitSet
import org.disasterrelieveassistant.core.domain.MAX_TASK_LIMIT
import org.disasterrelieveassistant.ui.map.HeadquartersPicker
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.data.ThemeMode

@Composable
fun SettingsScreen(repo: Repository, nav: Nav) {
    val s by repo.settings.flow.collectAsState()
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Instellingen", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Weergave")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.SYSTEM to "Zoals toestel", ThemeMode.LIGHT to "Licht", ThemeMode.DARK to "Donker").forEach { (mode, label) ->
                    FilterChip(s.theme == mode, onClick = { repo.settings.update { it.copy(theme = mode) } }, label = { Text(label) })
                }
            }
            Hint("Donker spaart batterij op OLED-schermen en verblindt minder 's nachts. De kaart wisselt mee.")

            SectionTitle("Locatie delen")
            SwitchRow("Locatie delen gepauzeerd", s.locationPaused) { v -> repo.settings.update { it.copy(locationPaused = v) } }
            NumberField("Interval (seconden)", s.locationIntervalSec) { v -> repo.settings.update { it.copy(locationIntervalSec = v) } }
            NumberField("Locatie grijs na (minuten)", s.staleMinutes) { v -> repo.settings.update { it.copy(staleMinutes = v) } }

            SectionTitle("Eigen status")
            NumberField("Herinnering \"Hoe gaat het met jou?\" na (uren)", s.selfStatusHours) { v -> repo.settings.update { it.copy(selfStatusHours = v) } }
            Hint("Zonder eigen melding binnen deze tijd volgt een notificatie, zodat de coordinator weet hoe het met je gaat.")

            SectionTitle("Synchronisatie")
            Hint("Wil je tijdelijk niets uitwisselen? Stop dan de inzet (Synchronisatie → Stoppen). Je wijzigingen blijven bewaard en worden verstuurd zodra je de inzet weer start.")
            NumberField("Maximum open verbindingen", s.maxConnections) { v -> repo.settings.update { it.copy(maxConnections = v) } }
            Hint("Bij dit aantal stopt het toestel met zoeken. Inkomende verbindingen worden altijd geaccepteerd.")

            SectionTitle("Weer")
            NumberField("Weerbericht verouderd na (uren)", s.weatherStaleHours) { v -> repo.settings.update { it.copy(weatherStaleHours = v) } }

            SectionTitle("Bronnen (alleen wijzigen als een adres verandert)")
            UrlField("Protomaps-builds (lijst)", s.protomapsBuildsUrl) { v -> repo.settings.update { it.copy(protomapsBuildsUrl = v) } }
            UrlField("Protomaps-builds (basis-URL)", s.protomapsBaseUrl) { v -> repo.settings.update { it.copy(protomapsBaseUrl = v) } }
            UrlField("Overpass API", s.overpassUrl) { v -> repo.settings.update { it.copy(overpassUrl = v) } }
            UrlField("Plaatsen zoeken (Nominatim)", s.nominatimUrl) { v -> repo.settings.update { it.copy(nominatimUrl = v) } }
            UrlField("Open-Meteo", s.openMeteoUrl) { v -> repo.settings.update { it.copy(openMeteoUrl = v) } }
            UrlField("MeteoAlarm (zonder land)", s.meteoAlarmUrl) { v -> repo.settings.update { it.copy(meteoAlarmUrl = v) } }

            val state by repo.state.collectAsState()
            val isAdmin = repo.me?.let { state.isAdmin(it) } == true
            HeadquartersSection(repo, state.settings.headquarters, isAdmin, nav)
            // Takenlimiet: gemeenschapsinstelling van de coordinator (spec task-coordination "Takenlimiet").
            SectionTitle("Takenlimiet")
            if (isAdmin) {
                val outline = androidx.compose.material3.MaterialTheme.colorScheme.outline
                StatusDropdown((1..MAX_TASK_LIMIT).toList(), state.settings.taskLimit, { "$it taken tegelijk" }, { outline }, Modifier.fillMaxWidth()) { n ->
                    if (n != state.settings.taskLimit) repo.emit(TaskLimitSet(n))
                }
                Hint("Maximaal aantal taken waaraan een hulpverlener tegelijk werkt. Geldt voor de hele gemeenschap. Bij een lagere limiet blijft iedereen aangemeld, maar pakt niemand een nieuwe taak op tot hij onder de limiet zit.")
            } else {
                Hint("Je werkt aan maximaal ${state.settings.taskLimit} taken tegelijk. De coordinator stelt dit in.")
            }
            if (isAdmin) DangerZone(repo)

            SectionTitle("Over")
            OutlinedButton(onClick = { nav.go(Screen.About) }, modifier = Modifier.fillMaxWidth()) { Text("Over Rampenhulp · versie ${BuildConfig.VERSION_NAME}") }
        }
    }
}

/** Hoofdkwartier van de gemeenschap; alleen een beheerder wijzigt het (spec community-identity "Hoofdkwartier"). */
@Composable
private fun HeadquartersSection(repo: Repository, hq: HeadquartersRef?, isAdmin: Boolean, nav: Nav) {
    var editing by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<HeadquartersRef?>(null) }
    SectionTitle("Hoofdkwartier")
    if (hq != null) {
        Text(hq.name.ifBlank { "Hoofdkwartier" }, style = MaterialTheme.typography.titleSmall)
        Hint(hq.label)
        TextButton(onClick = { nav.showOnMap(hq.lat, hq.lon) }) { Text("Toon op kaart") }
    } else Hint("Geen hoofdkwartier ingesteld.")
    if (!isAdmin) return
    if (editing) {
        HeadquartersPicker(repo, hq) { chosen = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { chosen?.let { repo.emit(HeadquartersSet(it)) }; editing = false }, enabled = chosen != null) { Text("Opslaan") }
            TextButton(onClick = { editing = false }) { Text("Annuleren") }
        }
    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { chosen = null; editing = true }) { Text(if (hq == null) "Hoofdkwartier instellen" else "Wijzigen") }
        if (hq != null) TextButton(onClick = { repo.emit(HeadquartersSet(null)) }) { Text("Weghalen", color = MaterialTheme.colorScheme.error) }
    }
}

private val clearable = listOf(
    DataCategory.PEOPLE to "Mensen en adressen (met koppelingen, hun taken en foto's)",
    DataCategory.TASKS to "Taken (alle typen, met updates en hulpvragen)",
    DataCategory.MARKERS to "Kaartpins (markeringen en gepinde foto's)",
    DataCategory.MAP to "Kaartpakketten (offline kaart en adresindex)",
    DataCategory.WEATHER to "Weerdata (weerbericht en waarschuwingen)",
    DataCategory.ACTIVITY to "Logboek",
)

/** Alleen voor de coordinator: gekozen data wissen bij de hele gemeenschap. */
@Composable
private fun DangerZone(repo: Repository) {
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }
    val error = MaterialTheme.colorScheme.error
    SectionTitle("Gevarenzone")
    Card(
        Modifier.fillMaxWidth().border(1.dp, error, MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text("Data wissen", style = MaterialTheme.typography.titleSmall, color = error)
            Hint("Vink aan wat weg moet. Het wissen geldt voor alle toestellen van de gemeenschap zodra ze synchroniseren en kan niet ongedaan worden gemaakt. Leden, de locatie van de gemeenschap en instellingen blijven bewaard.")
            clearable.forEach { (cat, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { chosen = if (cat in chosen) chosen - cat else chosen + cat },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(cat in chosen, { v -> chosen = if (v) chosen + cat else chosen - cat })
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(
                onClick = { confirm = true }, enabled = chosen.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = error, contentColor = MaterialTheme.colorScheme.onError),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Text("Geselecteerde data wissen") }
            done?.let { Hint(it, Modifier.padding(top = 6.dp)) }
        }
    }
    if (confirm) {
        val labels = clearable.filter { it.first in chosen }.map { it.second.substringBefore(" (") }
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Definitief wissen?") },
            text = { Text("Je wist voor de hele gemeenschap: ${labels.joinToString(", ").lowercase()}. Dit kan niet ongedaan worden gemaakt.") },
            confirmButton = {
                TextButton(onClick = {
                    val cats = clearable.map { it.first }.filter { it in chosen }
                    repo.emit(DataCleared(cats))
                    confirm = false; chosen = emptySet()
                    done = "Gewist: ${labels.joinToString(", ").lowercase()}."
                }) { Text("Wissen", color = error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annuleren") } },
        )
    }
}

@Composable
private fun SwitchRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(value, onChange)
    }
}

@Composable
private fun NumberField(label: String, value: Int, onChange: (Int) -> Unit) {
    // Eigen tekststatus, zodat het veld tijdelijk leeg mag zijn tijdens het typen.
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        text, { t -> text = t.filter(Char::isDigit).take(5); text.toIntOrNull()?.let { if (it > 0) onChange(it) } },
        label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun UrlField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(it.trim()) }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}
