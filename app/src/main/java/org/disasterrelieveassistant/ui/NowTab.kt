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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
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
import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.data.Settings
import org.disasterrelieveassistant.sync.InternetSharing
import org.disasterrelieveassistant.sync.DeploymentService
import org.disasterrelieveassistant.core.i18n.tr
import org.disasterrelieveassistant.core.i18n.trn

/**
 * Startscherm "Nu" (spec app-usability "Startscherm Nu"): lokale weerswaarschuwingen, geldende mededelingen, wat de
 * coordinator moet beoordelen, een melding als de gebruiker de enige coordinator is, mijn lopende taken (tik om te openen),
 * mijn eigen status en onderaan de schakelaar voor delen met anderen.
 */
@Composable
fun NowTab(repo: Repository, nav: Nav, turnOn: () -> Unit) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val feedback = LocalFeedback.current
    val now = rememberNow()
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
                        Text(tr("Weerswaarschuwing %s", WeatherParsers.severityLabel(wa.severity).lowercase()), style = MaterialTheme.typography.titleMedium)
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
                feedback.show(tr("Mededeling verborgen. Terug te lezen onder Meer › Mededelingen."), undo = {
                    repo.settings.update { it.copy(hiddenAnnouncements = it.hiddenAnnouncements - a.id) }
                })
            }
        }
        if (isAdmin) OutlinedButton(onClick = { posting = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).tutorialTarget("now.post")) {
            Icon(Icons.Default.Campaign, null); Spacer(Modifier.width(8.dp)); Text(tr("Mededeling aan iedereen"))
        }

        if (isAdmin && state.admins.size == 1) {
            Notice(
                tr("Je bent de enige coordinator. Maak nog iemand coordinator."), NoticeKind.WARNING,
                Modifier.clickable { nav.go(Screen.Members) },
            )
        }

        if (isAdmin && requests > 0) {
            Card(Modifier.fillMaxWidth().tutorialTarget("now.review").clickable { nav.selectTab(Tab.TASKS) }) {
                Column(Modifier.padding(14.dp)) {
                    Text(trn(requests, "%d taak beoordelen", "%d taken beoordelen"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(tr("Kies een prioriteit, dan kunnen hulpverleners ze oppakken."), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Kopje en taken samen, zodat de uitleg ze samen aanwijst.
        Column(Modifier.tutorialTarget("now.tasks"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Mijn taken"), style = MaterialTheme.typography.titleLarge)
            if (mine.isEmpty()) {
                Card(Modifier.fillMaxWidth()) { Text(tr("Je hebt geen taak."), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(14.dp)) }
            }
            mine.forEach { t -> TaskRow(state, t, modifier = Modifier) { nav.go(Screen.TaskDetail(t.id)) } }
        }

        Text(tr("Mijn status"), style = MaterialTheme.typography.titleLarge)
        val person = state.personOf(me)
        if (person == null) SelfCheckCard(repo, null, nav, Modifier.tutorialTarget("now.status"))
        else {
            // De grote knoppen alleen als er om een melding gevraagd wordt (eigen melding verouderd) of als de
            // gebruiker zelf uitklapt; na antwoorden klapt het weer in.
            val due = person.selfStatusDue(Fixed.SELF_STATUS_HOURS, now)
            val open = due || selfOpen
            Card(Modifier.fillMaxWidth().tutorialTarget("now.status").clickable(enabled = !due) { selfOpen = !selfOpen }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SeverityLine(person.severity, person.openNeeds)
                            Text(tr("Laatste melding: ") + (person.lastContact?.let { ago(it.at.wall, now) } ?: tr("nog niet")), style = MaterialTheme.typography.bodyLarge)
                        }
                        if (!due) Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) tr("Inklappen") else tr("Status doorgeven"))
                    }
                    if (open) {
                        Button(onClick = {
                            selfOpen = false
                            feedback.pending(tr("✓ Doorgegeven: je bent in orde"), listOf(PersonHealthSet(person.id, Health.HEALTHY), PersonContact(person.id, ContactKind.SELF)))
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(tr("Ik ben in orde"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { selfOpen = false; nav.go(Screen.PersonDetail(person.id)) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Meer doorgeven")) }
                    }
                }
            }
        }
        SharingCard(repo, running, turnOn)
        VSpace(80.dp)
    }

    if (posting) PostAnnouncementDialog(repo) { posting = false }

}

/**
 * Delen met anderen, per kanaal aan of uit (zoals in Briar): Bluetooth, wifi in de buurt (LAN en Wi-Fi Aware) en
 * internet (mobiel of wifi). Alle drie uit stopt de dienst en daarmee ook het delen van de locatie; dat blijft zo tot
 * de gebruiker iets aanzet. Internet staat standaard uit en kan alleen aan als de gemeenschap het toestaat.
 */
@Composable
private fun SharingCard(repo: Repository, running: Boolean, turnOn: () -> Unit) {
    val context = LocalContext.current
    val settings by repo.settings.flow.collectAsState()
    val state by repo.state.collectAsState()
    val internet by InternetSharing.status.collectAsState()
    val issues = rememberPhoneIssues()
    val feedback = LocalFeedback.current
    val now = rememberNow()
    fun set(text: String, f: (Settings) -> Settings) {
        val before = repo.settings.value
        repo.settings.update(f)
        if (repo.settings.value.sharingOff) DeploymentService.Control(context).stop() else if (!running) turnOn()
        feedback.show(text, undo = {
            repo.settings.update { before }
            if (before.sharingOff) DeploymentService.Control(context).stop() else if (!DeploymentService.running.value) turnOn()
        })
    }
    fun fix(issue: RadioCheck.Issue) { runCatching { context.startActivity(RadioCheck.fixIntent(context, issue)) } }
    Card(Modifier.fillMaxWidth().tutorialTarget("now.sharing")) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Aan zolang er minstens één kanaal echt deelt (internet telt niet als de coordinator het uitzette).
            val sharing = running && (settings.shareBluetooth || settings.shareWifi || (settings.shareInternet && state.internet.enabled))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (sharing) Icons.Default.Sync else Icons.Default.SyncDisabled, null)
                Spacer(Modifier.width(12.dp))
                Text(if (sharing) tr("Delen met anderen staat aan") else tr("Delen met anderen staat uit"), style = MaterialTheme.typography.titleMedium)
            }
            ChannelSwitch(
                Icons.Default.Bluetooth, tr("Bluetooth"), settings.shareBluetooth,
                if (settings.shareBluetooth && RadioCheck.Issue.BLUETOOTH_OFF in issues) tr("Bluetooth staat uit op je telefoon. Tik om aan te zetten.") else null,
                warning = true, onStatusClick = { fix(RadioCheck.Issue.BLUETOOTH_OFF) },
            ) { on -> set(if (on) tr("Delen via Bluetooth staat aan") else tr("Delen via Bluetooth staat uit")) { it.copy(shareBluetooth = on) } }
            ChannelSwitch(
                Icons.Default.Wifi, tr("Wifi in de buurt"), settings.shareWifi,
                if (settings.shareWifi && RadioCheck.Issue.WIFI_OFF in issues) tr("Wifi staat uit op je telefoon. Tik om aan te zetten.") else null,
                warning = true, onStatusClick = { fix(RadioCheck.Issue.WIFI_OFF) },
            ) { on -> set(if (on) tr("Delen via wifi in de buurt staat aan") else tr("Delen via wifi in de buurt staat uit")) { it.copy(shareWifi = on) } }
            val me = repo.me
            val hasKey = me != null && state.internet.current?.keys?.containsKey(me) == true
            val failed = internet.last?.let { it.relaysOk.isEmpty() && it.relaysFailed.isNotEmpty() } == true
            val internetText = when {
                !state.internet.enabled -> tr("Delen via internet is uitgeschakeld door de coordinator.")
                !settings.shareInternet -> null
                !running -> null
                !internet.online -> tr("Geen internet. Delen gaat verder zodra er internet is.")
                !hasKey -> tr("Wacht op de sleutel van een coordinator.")
                internet.busy -> tr("Wisselt gegevens uit via internet…")
                failed -> tr("Lukt nu niet via internet.")
                internet.lastSuccessAt != null -> tr("Bijgewerkt via internet %s", ago(internet.lastSuccessAt!!, now))
                else -> null
            }
            ChannelSwitch(
                Icons.Default.Public, tr("Internet"), settings.shareInternet && state.internet.enabled, internetText,
                warning = failed || !state.internet.enabled, enabled = state.internet.enabled,
            ) { on -> set(if (on) tr("Delen via internet staat aan") else tr("Delen via internet staat uit")) { it.copy(shareInternet = on) } }
        }
    }
}

/** Eén kanaal met schakelaar en, als er iets te melden is, een korte statusregel eronder. */
@Composable
private fun ChannelSwitch(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, status: String?,
    warning: Boolean = false, enabled: Boolean = true, onStatusClick: (() -> Unit)? = null, onChange: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(on, onChange, enabled = enabled)
        }
        if (status != null) Row(
            Modifier.fillMaxWidth().padding(start = 36.dp, bottom = 4.dp).let { m -> onStatusClick?.let { m.clickable(onClick = it) } ?: m },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (warning) { Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(6.dp)) }
            Text(status, style = MaterialTheme.typography.bodyMedium, color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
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
            Icon(Icons.Default.Campaign, tr("Mededeling"), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 3,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(vertical = 12.dp),
            )
            IconButton(onClick = onHide) { Icon(Icons.Default.Close, tr("Mededeling verbergen")) }
        }
    }
}
