package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.AddressCorrected
import org.disasterrelieveassistant.core.event.AddressPhotoAdded
import org.disasterrelieveassistant.core.event.AddressSafetySet
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.data.Repository

/**
 * Adresbezoek (spec households "Adresbezoek voor gebruik onder stress"): kop met adres, families, bewoondheid en
 * laatste contact; daarna (1) pand, (2) per bewoner gezondheid en verblijf, (3) behoeften, (4) bezoek afronden.
 * Foto's, positie en tijdlijn ingeklapt onderaan.
 */
@Composable
fun AddressDetailScreen(repo: Repository, nav: Nav, key: String) {
    val state by repo.state.collectAsState()
    val a = state.addresses[key]
    if (a == null) {
        Column { SubScreenBar("Adres", nav::back); Hint("Op dit adres woont niemand (meer).", Modifier.padding(16.dp)) }
        return
    }
    val residents = a.residents.mapNotNull { state.people[it] }
    val guests = a.present.filter { it !in a.residents }.mapNotNull { state.people[it] }
    val families = residents.map { it.familyName }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
    val lastContact = residents.mapNotNull { it.lastContact }.maxByOrNull { it.at }
    val statusTask = state.tasks[Projector.statusTaskId(key)]
    var via by rememberSaveable { mutableStateOf(false) }
    // Bewoners die bij dit bezoek niet zijn aangetroffen; zij krijgen bij afronden geen contact.
    var absent by rememberSaveable { mutableStateOf(setOf<String>()) }
    var needFor by remember { mutableStateOf<Person?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var more by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }
    val pickPhoto = rememberPhotoPicker(repo, onPhoto = { repo.emit(AddressPhotoAdded(newId(), key, it)) }, onError = { error = it })
    fun toggle(k: String) { more = if (more == k) null else k }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(a.label, nav::back) { LocationActions(nav, a.lat, a.lon, a.label) }
        Column(Modifier.padding(horizontal = 16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = severityColor(a.severity).copy(alpha = 0.15f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (families.isEmpty()) a.label else "Familie " + families.joinToString(" / "), style = MaterialTheme.typography.headlineSmall)
                    if (families.isNotEmpty()) Text(a.label, style = MaterialTheme.typography.bodyLarge)
                    Text("${Labels.occupancy(a.occupancy)} · ${a.present.size} aanwezig · ${residents.size} bewoner${if (residents.size == 1) "" else "s"}")
                    Text(lastContact?.let { "Laatste contact ${ago(it.at.wall)} (${state.memberName(it.by)})" } ?: "Nog met niemand contact")
                }
            }
            if (statusTask != null && statusTask.status != TaskStatus.DONE) {
                OutlinedButton(onClick = { nav.go(Screen.TaskDetail(statusTask.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Taak status opnemen: ${Labels.taskStatus(statusTask.status).lowercase()}" +
                        if (statusTask.helpers.isNotEmpty()) " · ${statusTask.helpers.joinToString { state.memberName(it) }}" else "")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Gehoord via een ander", Modifier.weight(1f))
                Switch(via, { via = it })
            }

            StepTitle(1, "Is het pand veilig?")
            ChoiceGrid(listOf(Safety.SAFE, Safety.UNSAFE, Safety.UNKNOWN), 3, a.safety, Labels::safety, ::safetyColor) { s ->
                if (a.safety != s) repo.emit(AddressSafetySet(key, s))
            }

            StepTitle(2, "Hoe gaat het met de bewoners?")
            residents.forEach { p ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).clickable { nav.go(Screen.PersonDetail(p.id)) }) {
                                Text(p.name, style = MaterialTheme.typography.titleLarge)
                                Hint("Contact: " + contactText(state, p))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Checkbox(p.id in absent, { absent = if (it) absent + p.id else absent - p.id })
                                Text("Niet\naangetroffen", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (p.vulnerabilities.isNotEmpty()) {
                            Text("Let op: ${p.vulnerabilities.joinToString()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        }
                        PersonStatusEditor(repo, state, p, via, compact = true)
                    }
                }
            }
            if (guests.isNotEmpty()) Hint("Ook aanwezig: " + guests.joinToString { it.name })
            OutlinedButton(onClick = { nav.go(Screen.PersonNew(addressKey = key)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PersonAdd, null); Text("  Bewoner toevoegen")
            }

            StepTitle(3, "Is er iets nodig?")
            residents.forEach { p ->
                if (p.needs.isNotEmpty()) {
                    Text(p.name, style = MaterialTheme.typography.labelLarge)
                    NeedsList(repo, state, p, nav)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                residents.forEach { p -> OutlinedButton(onClick = { needFor = p }) { Text("Behoefte ${p.givenName.ifBlank { p.name }}") } }
            }

            StepTitle(4, "Klaar met dit adres?")
            val seen = residents.filter { it.id !in absent }
            Button(
                onClick = {
                    val kind = if (via) ContactKind.VIA_OTHER else ContactKind.SEEN
                    repo.emitAll(seen.map { PersonContact(it.id, kind) })
                    finished = true
                },
                enabled = seen.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Icon(Icons.Default.Check, null); Text("  Bezoek afronden", style = MaterialTheme.typography.titleMedium) }
            Hint(
                if (finished) "Contact vastgelegd voor ${seen.joinToString { it.givenName.ifBlank { it.name } }}."
                else "Legt contact vast met ${seen.size} van ${residents.size} bewoners. Vink \"niet aangetroffen\" aan voor wie er niet was.",
            )

            VSpace(8.dp)
            HorizontalDivider()
            Collapsible("Foto's van het pand (${a.photos.size})", more == "photos", { toggle("photos") }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    a.photos.forEach { ph ->
                        BlobImage(repo, ph.ref.preview, Modifier.size(96.dp).clickable { nav.go(Screen.PhotoView(ph.ref, a.label)) })
                    }
                    AssistChip(onClick = pickPhoto, label = { Text("+ Foto") })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Collapsible("Adres of positie corrigeren", more == "fix", { toggle("fix") }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Hint("Geldt voor alle bewoners van dit adres.")
                    OutlinedButton(onClick = { dialog = "label" }) { Text("Adres (tekst) wijzigen") }
                    val mine = repo.locations.all().firstOrNull { it.member == repo.me }
                    OutlinedButton(onClick = { mine?.let { repo.emit(AddressCorrected(key, a.label, it.lat, it.lon)) } }, enabled = mine != null) {
                        Text("Op mijn huidige positie zetten")
                    }
                    if (mine == null) Hint("Je positie is niet bekend; start de inzet om je locatie te delen.")
                }
            }
            Collapsible("Tijdlijn (${a.history.size})", more == "history", { toggle("history") }) {
                a.history.asReversed().forEach { e ->
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(e.text)
                        Hint("${timeText(e.at.wall)} · ${state.memberName(e.author)}")
                    }
                    HorizontalDivider()
                }
            }
            VSpace(24.dp)
        }
    }
    needFor?.let { p -> NeedDialog(repo, p) { needFor = null } }
    if (dialog == "label") TextDialog("Adres", "Straat, huisnummer, plaats", a.label, onDismiss = { dialog = null }) { t ->
        repo.emit(AddressCorrected(key, t, a.lat, a.lon)); dialog = null
    }
}
