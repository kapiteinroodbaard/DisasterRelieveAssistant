package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncDisabled
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService

/**
 * Startscherm "Nu" (spec app-usability "Startscherm Nu"): lokale weerswaarschuwingen, geldende mededelingen, wat de
 * coordinator moet beoordelen, een melding als de gebruiker de enige coordinator is, mijn lopende taken met "Klaar",
 * mijn eigen status en onderaan de schakelaar voor delen met anderen.
 */
@Composable
fun NowTab(repo: Repository, nav: Nav, turnOn: () -> Unit) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val feedback = LocalFeedback.current
    val now = rememberNow()
    var completing by remember { mutableStateOf<String?>(null) }
    var selfOpen by remember { mutableStateOf(false) }
    var posting by remember { mutableStateOf(false) }
    val isAdmin = state.isAdmin(me)
    val mine = state.activeTasksOf(me).sortedWith(compareBy({ it.priority ?: 9 }, { it.createdAt }))
    val requests = state.tasks.values.count { it.status == TaskStatus.NEW }
    val warnings = state.weather?.let { w ->
        val loc = state.settings.location
        WeatherParsers.local(w.warnings, loc?.lat ?: w.lat, loc?.lon ?: w.lon, repo.warningArea(state))
            .filter { WeatherParsers.severityRank(it.severity) >= 1 && (it.expires ?: Long.MAX_VALUE) > now }
            .sortedByDescending { WeatherParsers.severityRank(it.severity) }
    }.orEmpty()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier)
        val running by DeploymentService.running.collectAsState()
        warnings.forEach { wa ->
            Card(
                Modifier.fillMaxWidth().clickable { nav.go(Screen.Weather) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Cloud, null)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Weerswaarschuwing ${WeatherParsers.severityLabel(wa.severity).lowercase()}", style = MaterialTheme.typography.titleMedium)
                        Text(wa.event, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        // Geldende mededelingen, nieuwste eerst (spec announcements); compact, met ✕ te verbergen op deze telefoon.
        val hidden = repo.settings.flow.collectAsState().value.hiddenAnnouncements
        state.announcements.filter { it.isActive(now) && it.id !in hidden }.asReversed().forEachIndexed { i, a ->
            CompactAnnouncement(a.text, if (i == 0) Modifier.tutorialTarget("now.announcement") else Modifier, onClick = { nav.go(Screen.Announcements) }) {
                repo.settings.update { it.copy(hiddenAnnouncements = it.hiddenAnnouncements + a.id) }
                feedback.show("Mededeling verborgen. Terug te lezen onder Meer › Mededelingen.", undo = {
                    repo.settings.update { it.copy(hiddenAnnouncements = it.hiddenAnnouncements - a.id) }
                })
            }
        }
        if (isAdmin) OutlinedButton(onClick = { posting = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).tutorialTarget("now.post")) {
            Icon(Icons.Default.Campaign, null); Spacer(Modifier.width(8.dp)); Text("Mededeling aan iedereen")
        }

        if (isAdmin && state.admins.size == 1) {
            Notice(
                "Je bent de enige coordinator. Maak nog iemand coordinator.", NoticeKind.WARNING,
                Modifier.clickable { nav.go(Screen.Members) },
            )
        }

        if (isAdmin && requests > 0) {
            Card(Modifier.fillMaxWidth().tutorialTarget("now.review").clickable { nav.selectTab(Tab.TASKS) }) {
                Column(Modifier.padding(14.dp)) {
                    Text("$requests ${if (requests == 1) "taak" else "taken"} beoordelen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Kies een prioriteit, dan kunnen hulpverleners ze oppakken.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Kopje en taken samen, zodat de uitleg ze samen aanwijst.
        Column(Modifier.tutorialTarget("now.tasks"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Mijn taken", style = MaterialTheme.typography.titleLarge)
            if (mine.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { Text("Je hebt geen taak.", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(14.dp)) }
            }
            mine.forEach { t ->
                Card(Modifier.fillMaxWidth().clickable { nav.go(Screen.TaskDetail(t.id)) }) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PriorityBadge(t.priority)
                            Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        }
                        Button(onClick = { completing = t.id }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Icon(Icons.Default.Check, null); Spacer(Modifier.width(8.dp)); Text("Klaar", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }

        Text("Mijn status", style = MaterialTheme.typography.titleLarge)
        val person = state.personOf(me)
        if (person == null) SelfCheckCard(repo, null, nav, Modifier.tutorialTarget("now.status"))
        else {
            // De grote knoppen alleen als er om een melding gevraagd wordt (eigen melding verouderd) of als de
            // gebruiker zelf uitklapt; na antwoorden klapt het weer in.
            // Ook open als je nog nooit iets doorgaf (net jezelf ingevoerd).
            val due = person.selfStatusStale(Fixed.SELF_STATUS_HOURS, now) || person.lastContact == null
            val open = due || selfOpen
            Card(Modifier.fillMaxWidth().tutorialTarget("now.status").clickable(enabled = !due) { selfOpen = !selfOpen }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SeverityLine(person.severity, person.openNeeds)
                            Text("Laatste melding: " + (person.lastContact?.let { ago(it.at.wall, now) } ?: "nog niet"), style = MaterialTheme.typography.bodyLarge)
                        }
                        if (!due) Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "Inklappen" else "Status doorgeven")
                    }
                    if (open) {
                        Button(onClick = {
                            selfOpen = false
                            feedback.pending("✓ Doorgegeven: je bent in orde", listOf(PersonHealthSet(person.id, Health.HEALTHY), PersonContact(person.id, ContactKind.SELF)))
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Ik ben in orde", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { selfOpen = false; nav.go(Screen.PersonDetail(person.id)) }, modifier = Modifier.fillMaxWidth()) { Text("Meer doorgeven") }
                    }
                }
            }
        }
        SharingCard(running, turnOn)
        VSpace(80.dp)
    }

    if (posting) PostAnnouncementDialog(repo) { posting = false }

    completing?.let { id ->
        state.tasks[id]?.let { t ->
            TextDialog("Klaar met \"${t.title}\"", "Opmerking (mag leeg)", allowEmpty = true, onDismiss = { completing = null }) {
                repo.emit(TaskCompleted(t.id, it.trim()))
                feedback.show("✓ Taak klaar: ${t.title}")
                completing = null
            }
        }
    }
}

/**
 * Online of offline: delen met anderen aan of uit. Uit stopt ook het delen van de locatie, want die loopt via
 * dezelfde dienst; het blijft uit tot de gebruiker het weer aanzet.
 */
@Composable
private fun SharingCard(running: Boolean, turnOn: () -> Unit) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth().tutorialTarget("now.sharing")) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (running) Icons.Default.Sync else Icons.Default.SyncDisabled, null)
            Spacer(Modifier.width(12.dp))
            Text(if (running) "Delen met anderen staat aan" else "Delen met anderen staat uit", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(running, { on -> if (on) turnOn() else DeploymentService.Control(context).stop() })
        }
    }
}

/**
 * Mededeling op Nu: alleen de tekst (hoogstens drie regels), zonder afzender en geldigheid; die staan op het scherm
 * Mededelingen. Het kruisje verbergt hem alleen op deze telefoon.
 */
@Composable
private fun CompactAnnouncement(text: String, modifier: Modifier, onClick: () -> Unit, onHide: () -> Unit) {
    Card(
        modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Campaign, "Mededeling", tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 3,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            )
            IconButton(onClick = onHide) { Icon(Icons.Default.Close, "Mededeling verbergen") }
        }
    }
}
