package org.disasterrelieveassistant.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.disasterrelieveassistant.core.domain.MAX_TASK_LIMIT
import org.disasterrelieveassistant.core.event.CommunityRenamed
import org.disasterrelieveassistant.core.event.DataCategory
import org.disasterrelieveassistant.core.event.DataCleared
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.core.event.HeadquartersSet
import org.disasterrelieveassistant.core.event.TaskLimitSet
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.ui.map.HeadquartersPicker
import org.disasterrelieveassistant.weather.WeatherFetcher

/**
 * Instellingen voor de hele gemeenschap, alleen voor de coordinator (spec app-settings "Scherm Gemeenschap"):
 * naam, locatie, hoofdkwartier, weerregio, takenlimiet en gevarenzone.
 */
@Composable
fun CommunityScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val isAdmin = repo.me?.let { state.isAdmin(it) } == true
    val scope = rememberCoroutineScope()
    var renaming by remember { mutableStateOf(false) }
    var pickingRegion by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Gemeenschap", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isAdmin) {
                Hint("Alleen een coordinator kan de instellingen van de gemeenschap wijzigen.")
                return@Column
            }
            SectionTitle("Naam")
            ValueRow(state.name ?: "–") { renaming = true }

            SectionTitle("Locatie")
            ValueRow(state.settings.location?.label ?: "Nog niet gekozen") { nav.go(Screen.MapPackages) }
            Hint("Het gebied van de offline kaart en het weerbericht.")

            HeadquartersSection(repo, state.settings.headquarters, isAdmin = true, nav)

            SectionTitle("Weerswaarschuwingen")
            ValueRow(areaText(repo.warningArea(state))) { pickingRegion = true }

            SectionTitle("Taken tegelijk per hulpverlener")
            val outline = MaterialTheme.colorScheme.outline
            StatusDropdown((1..MAX_TASK_LIMIT).toList(), state.settings.taskLimit, { "$it taken tegelijk" }, { outline }, Modifier.fillMaxWidth()) { n ->
                if (n != state.settings.taskLimit) repo.emit(TaskLimitSet(n))
            }
            Hint("Zoveel taken pakt een hulpverlener hoogstens tegelijk op. Bij een lagere limiet blijft iedereen aangemeld.")

            DangerZone(repo)
        }
    }
    if (renaming) TextDialog("Naam van de gemeenschap", "Naam", state.name.orEmpty(), onDismiss = { renaming = false }) { t ->
        if (t.isNotBlank() && t.trim() != state.name) repo.emit(CommunityRenamed(t.trim()))
        renaming = false
    }
    if (pickingRegion) {
        WarningRegionDialog(
            repo.meteoRegions,
            repo.meteoRegions.country(state.settings.meteoAlarmCountry) ?: repo.meteoRegions.guessCountry(state.settings.location?.label),
            onDismiss = { pickingRegion = false },
        ) {
            repo.emit(it)
            pickingRegion = false
            scope.launch { WeatherFetcher.fetch(repo) }
        }
    }
}

/** Huidige waarde met een knop "Wijzigen". */
@Composable
private fun ValueRow(value: String, onChange: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = onChange) { Text("Wijzigen") }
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
    DataCategory.MAP to "Offline kaarten (met adreslijst)",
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
            Hint("Vink aan wat weg moet. Het wissen geldt voor alle telefoons van de gemeenschap zodra ze gegevens uitwisselen en kan niet ongedaan worden gemaakt. Leden, de locatie van de gemeenschap en instellingen blijven bewaard.")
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

