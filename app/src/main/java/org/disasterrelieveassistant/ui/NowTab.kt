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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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

/**
 * Startscherm "Nu" (spec app-usability "Startscherm Nu"): lokale weerswaarschuwingen, wat de coordinator moet
 * beoordelen, een melding als de gebruiker de enige coordinator is, mijn lopende taken met "Klaar" en mijn eigen status.
 */
@Composable
fun NowTab(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val feedback = LocalFeedback.current
    val now = rememberNow()
    var completing by remember { mutableStateOf<String?>(null) }
    var selfOpen by remember { mutableStateOf(false) }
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
        WeatherSummaryCard(repo, state, now) { nav.go(Screen.Weather) }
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

        if (isAdmin && state.admins.size == 1) {
            Notice(
                "Je bent de enige coordinator. Maak nog iemand coordinator.", NoticeKind.WARNING,
                Modifier.clickable { nav.go(Screen.Members) },
            )
        }

        if (isAdmin && requests > 0) {
            Card(
                Modifier.fillMaxWidth().clickable { nav.selectTab(Tab.TASKS) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("$requests ${if (requests == 1) "taak" else "taken"} beoordelen", style = MaterialTheme.typography.titleMedium)
                    Text("Kies een prioriteit, dan kunnen hulpverleners ze oppakken.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Text("Mijn taken", style = MaterialTheme.typography.titleLarge)
        if (mine.isEmpty()) {
            Notice("Je hebt geen taak.")
        }
        mine.forEach { t ->
            Card(Modifier.fillMaxWidth().clickable { nav.go(Screen.TaskDetail(t.id)) }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PriorityBadge(t.priority)
                        Text(t.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    }
                    Button(onClick = { completing = t.id }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Icon(Icons.Default.Check, null); Spacer(Modifier.width(8.dp)); Text("Klaar", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        Text("Mijn status", style = MaterialTheme.typography.titleLarge)
        val person = state.personOf(me)
        if (person == null) SelfCheckCard(repo, null, nav)
        else {
            // De grote knoppen alleen als er om een melding gevraagd wordt (eigen melding verouderd) of als de
            // gebruiker zelf uitklapt; na antwoorden klapt het weer in.
            val due = person.selfStatusStale(Fixed.SELF_STATUS_HOURS, now)
            val open = due || selfOpen
            Card(Modifier.fillMaxWidth().clickable(enabled = !due) { selfOpen = !selfOpen }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SeverityLine(person.severity)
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
        VSpace(80.dp)
    }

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
