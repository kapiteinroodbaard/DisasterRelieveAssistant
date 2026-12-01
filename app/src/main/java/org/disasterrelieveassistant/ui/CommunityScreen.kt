package org.disasterrelieveassistant.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.disasterrelieveassistant.sync.InternetSharing
import org.disasterrelieveassistant.core.domain.MAX_TASK_LIMIT
import org.disasterrelieveassistant.core.event.CommunityRenamed
import org.disasterrelieveassistant.core.event.InternetSharingSet
import org.disasterrelieveassistant.core.event.DataCategory
import org.disasterrelieveassistant.core.event.DataCleared
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.core.event.HeadquartersSet
import org.disasterrelieveassistant.core.event.TaskLimitSet
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.ui.map.HeadquartersPicker
import org.disasterrelieveassistant.weather.WeatherFetcher
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Instellingen voor de hele gemeenschap (spec app-settings "Scherm Gemeenschap"): voor de coordinator naam, locatie,
 * hoofdkwartier, weerregio, takenlimiet en gevarenzone, elk als kopje, waarde en één knop "Wijzigen". Iedereen ziet
 * onderaan "Gemeenschap verlaten".
 */
@Composable
fun CommunityScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val isAdmin = repo.me?.let { state.isAdmin(it) } == true
    val scope = rememberCoroutineScope()
    var renaming by remember { mutableStateOf(false) }
    var pickingRegion by remember { mutableStateOf(false) }
    var pickingLimit by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Gemeenschap"), nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            // Hulpverleners zien hier alleen "Gemeenschap verlaten".
            if (!isAdmin) {
                DangerTitle()
                LeaveCard(repo)
                return@Column
            }
            SettingRow(tr("Naam"), state.name ?: "–") { renaming = true }
            SettingRow(tr("Locatie"), state.settings.location?.label ?: tr("Nog niet gekozen"), info = tr("Het gebied van de offline kaart en het weerbericht.")) {
                nav.go(Screen.MapPackages)
            }
            HeadquartersSection(repo, state.settings.headquarters, nav)
            SettingRow(tr("Weerswaarschuwingen"), areaText(repo.warningArea(state))) { pickingRegion = true }
            SettingRow(
                tr("Taken tegelijk per hulpverlener"), tr("%s taken tegelijk", state.settings.taskLimit),
                info = tr("Zoveel taken pakt een hulpverlener hoogstens tegelijk op. Bij een lagere limiet blijft iedereen aangemeld."),
            ) { pickingLimit = true }
            val feedback = LocalFeedback.current
            val internetOn = state.internet.enabled
            SettingRow(
                tr("Delen via internet"), if (internetOn) tr("Toegestaan") else tr("Uit voor iedereen"),
                changeLabel = if (internetOn) tr("Uitzetten") else tr("Aanzetten"),
                info = tr("Telefoons met internet wisselen versleuteld gegevens uit via openbare Nostr-relays, ook over grote afstand. Ieder zet het op de eigen telefoon zelf aan op Nu. Foto's en locaties gaan niet via internet."),
            ) {
                feedback.revertible(
                    if (internetOn) tr("Delen via internet staat uit voor iedereen") else tr("Delen via internet is toegestaan"),
                    InternetSharingSet(!internetOn), InternetSharingSet(internetOn),
                )
                // Meteen relays kiezen, zodat leden direct kunnen beginnen.
                if (!internetOn) repo.scope.launch(Dispatchers.IO) { runCatching { InternetSharing.chooseRelays(repo, force = true) } }
            }
            DangerTitle()
            ClearDataCard(repo)
            LeaveCard(repo)
        }
    }
    if (renaming) TextDialog(tr("Naam van de gemeenschap"), tr("Naam"), state.name.orEmpty(), onDismiss = { renaming = false }) { t ->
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
    if (pickingLimit) {
        val primary = MaterialTheme.colorScheme.primary
        AlertDialog(
            onDismissRequest = { pickingLimit = false },
            title = { Text(tr("Taken tegelijk per hulpverlener")) },
            text = {
                ChoiceGrid((1..MAX_TASK_LIMIT).toList(), 5, state.settings.taskLimit, { "$it" }, { primary }) { n ->
                    if (n != state.settings.taskLimit) repo.emit(TaskLimitSet(n))
                    pickingLimit = false
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickingLimit = false }) { Text(tr("Annuleren")) } },
        )
    }
}

/** Hoofdkwartier van de gemeenschap; alleen een coordinator wijzigt het (spec community-identity "Hoofdkwartier"). */
@Composable
private fun HeadquartersSection(repo: Repository, hq: HeadquartersRef?, nav: Nav) {
    var editing by remember { mutableStateOf(false) }
    var chosen by remember { mutableStateOf<HeadquartersRef?>(null) }
    val value = hq?.let { listOf(it.name.ifBlank { tr("Hoofdkwartier") }, it.label).filter(String::isNotBlank).joinToString("\n") }
        ?: tr("Geen hoofdkwartier ingesteld")
    if (!editing) {
        SettingRow(tr("Hoofdkwartier"), value, if (hq == null) tr("Instellen") else tr("Wijzigen")) { chosen = null; editing = true }
        return
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(tr("Hoofdkwartier"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        if (hq != null) {
            Text(value, style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { nav.showOnMap(hq.lat, hq.lon) }) { Text(tr("Toon op kaart")) }
                TextButton(onClick = { repo.emit(HeadquartersSet(null)); editing = false }) { Text(tr("Weghalen"), color = MaterialTheme.colorScheme.error) }
            }
        }
        HeadquartersPicker(repo, hq) { chosen = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { chosen?.let { repo.emit(HeadquartersSet(it)) }; editing = false }, enabled = chosen != null) { Text(tr("Opslaan")) }
            TextButton(onClick = { editing = false }) { Text(tr("Annuleren")) }
        }
    }
}

private val clearable = listOf(
    DataCategory.PEOPLE to tr("Mensen en adressen (met koppelingen, hun taken en foto's)"),
    DataCategory.TASKS to tr("Taken (alle typen, met updates en hulpvragen)"),
    DataCategory.MARKERS to tr("Kaartpins (markeringen en gepinde foto's)"),
    DataCategory.MAP to tr("Offline kaarten (met adreslijst)"),
    DataCategory.WEATHER to tr("Weerdata (weerbericht en waarschuwingen)"),
    DataCategory.ACTIVITY to tr("Logboek"),
)

@Composable
private fun DangerTitle() {
    Text(tr("Gevarenzone"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
}

/** Alleen voor de coordinator: gekozen data wissen bij de hele gemeenschap. */
@Composable
private fun ClearDataCard(repo: Repository) {
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<String?>(null) }
    val error = MaterialTheme.colorScheme.error
    Card(
        Modifier.fillMaxWidth().border(1.dp, error, MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(tr("Data wissen"), style = MaterialTheme.typography.titleMedium, color = error)
            Text(tr("Vink aan wat weg moet. Het wissen geldt voor alle telefoons van de gemeenschap zodra ze gegevens uitwisselen en kan niet ongedaan worden gemaakt. Leden, de locatie van de gemeenschap en instellingen blijven bewaard."), style = MaterialTheme.typography.bodyLarge)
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
            ) { Text(tr("Geselecteerde data wissen")) }
            done?.let { Notice(it, modifier = Modifier.padding(top = 6.dp)) }
        }
    }
    if (confirm) {
        val labels = clearable.filter { it.first in chosen }.map { it.second.substringBefore(" (") }
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(tr("Definitief wissen?")) },
            text = { Text(tr("Je wist voor de hele gemeenschap: %s. Dit kan niet ongedaan worden gemaakt.", labels.joinToString(", ").lowercase())) },
            confirmButton = {
                TextButton(onClick = {
                    val cats = clearable.map { it.first }.filter { it in chosen }
                    repo.emit(DataCleared(cats))
                    confirm = false; chosen = emptySet()
                    done = tr("Gewist: %s.", labels.joinToString(", ").lowercase())
                }) { Text(tr("Wissen"), color = error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("Annuleren")) } },
        )
    }
}

/** Voor elk lid, ook hulpverleners: de gemeenschap verlaten en alles van dit toestel wissen (spec community-identity). */
@Composable
private fun LeaveCard(repo: Repository) {
    var confirm by remember { mutableStateOf(false) }
    val error = MaterialTheme.colorScheme.error
    Card(
        Modifier.fillMaxWidth().border(1.dp, error, MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Gemeenschap verlaten"), style = MaterialTheme.typography.titleMedium, color = error)
            Text(
                tr("Alles van de gemeenschap verdwijnt van deze telefoon: mensen, taken, foto's, offline kaarten en je sleutels. ") +
                    tr("Wat anderen al hebben, blijft bij hen staan."),
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onClick = { confirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = error, contentColor = MaterialTheme.colorScheme.onError),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(tr("Gemeenschap verlaten")) }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(tr("Gemeenschap verlaten?")) },
        text = {
            Text(
                tr("Alles van de app op deze telefoon wordt gewist. Dit kan niet ongedaan worden gemaakt. De app sluit; open hem ") +
                    tr("daarna opnieuw om een gemeenschap te maken of toe te treden."),
            )
        },
        confirmButton = { TextButton(onClick = { confirm = false; repo.leaveCommunity() }) { Text(tr("Verlaten"), color = error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("Annuleren")) } },
    )
}
