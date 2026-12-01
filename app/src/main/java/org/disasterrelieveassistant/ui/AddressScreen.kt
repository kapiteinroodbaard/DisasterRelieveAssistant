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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import org.disasterrelieveassistant.core.event.AddressPhotoAdded
import org.disasterrelieveassistant.core.event.AddressSafetySet
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr
import org.disasterrelieveassistant.core.i18n.trn

/**
 * Adresbezoek (spec households "Adresbezoek voor gebruik onder stress"): kop met adres, families, bewoondheid en
 * laatste contact; daarna (1) pand, (2) per bewoner gezondheid en verblijf, (3) behoeften, (4) bezoek afronden.
 * Foto's, positie en tijdlijn ingeklapt onderaan.
 */
@Composable
fun AddressDetailScreen(repo: Repository, nav: Nav, key: String) {
    val state by repo.state.collectAsState()
    val feedback = LocalFeedback.current
    val a = state.addresses[key]
    if (a == null) {
        Column { SubScreenBar(tr("Adres"), nav::back); Hint(tr("Op dit adres woont niemand (meer)."), Modifier.padding(16.dp)) }
        return
    }
    val residents = a.residents.mapNotNull { state.people[it] }
    val guests = a.present.filter { it !in a.residents }.mapNotNull { state.people[it] }
    val families = residents.map { it.familyName }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
    val lastContact = residents.mapNotNull { it.lastContact }.maxByOrNull { it.at }
    val statusTask = state.tasks[Projector.statusTaskId(key)]
    // Bewoners die bij dit bezoek niet zijn aangetroffen; zij krijgen bij afronden geen contact.
    var absent by rememberSaveable { mutableStateOf(setOf<String>()) }
    var needFor by remember { mutableStateOf<Person?>(null) }
    var more by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val pickPhoto = rememberPhotoPicker(repo, onPhoto = { repo.emit(AddressPhotoAdded(newId(), key, it)) }, onError = { error = it })
    fun toggle(k: String) { more = if (more == k) null else k }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(a.label, nav::back) { LocationActions(nav, a.lat, a.lon, a.label) }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = severityColor(a.severity).copy(alpha = 0.15f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SeverityLine(a.severity)
                    Text(if (families.isEmpty()) a.label else tr("Familie ") + families.joinToString(" / "), style = MaterialTheme.typography.headlineSmall)
                    if (families.isNotEmpty()) Text(a.label, style = MaterialTheme.typography.bodyLarge)
                    Text("${Labels.occupancy(a.occupancy)} · " + tr("%d aanwezig", a.present.size) + " · " + trn(residents.size, "%d bewoner", "%d bewoners"))
                    Text(lastContact?.let { tr("Laatste contact %s (%s)", ago(it.at.wall), state.memberName(it.by)) } ?: tr("Nog met niemand contact"))
                }
            }
            if (statusTask != null && statusTask.status != TaskStatus.DONE) {
                OutlinedButton(onClick = { nav.go(Screen.TaskDetail(statusTask.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Taak status opnemen: %s", Labels.taskStatus(statusTask.status).lowercase()) +
                        if (statusTask.helpers.isNotEmpty()) " · ${statusTask.helpers.joinToString { state.memberName(it) }}" else "")
                }
            }

            StepTitle(1, tr("Is het pand veilig?"))
            StatusDropdown(listOf(Safety.SAFE, Safety.UNSAFE, Safety.UNKNOWN), a.safety, Labels::safety, ::safetyColor, Modifier.fillMaxWidth()) { s ->
                if (a.safety != s) feedback.revertible(tr("✓ Pand: %s", Labels.safety(s).lowercase()), AddressSafetySet(key, s), AddressSafetySet(key, a.safety))
            }

            StepTitle(2, tr("Hoe gaat het met de bewoners?"))
            residents.forEach { p ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Column(Modifier.fillMaxWidth().clickable { nav.go(Screen.PersonDetail(p.id)) }) {
                            Text(p.name, style = MaterialTheme.typography.titleLarge)
                            Hint(tr("Contact: ") + contactText(state, p))
                        }
                        // Expliciete keuze in plaats van een omgekeerde checkbox (spec households).
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(p.id !in absent, { absent = absent - p.id }, { Text(tr("Aangetroffen")) }, leadingIcon = { if (p.id !in absent) Icon(Icons.Default.Check, null) })
                            FilterChip(p.id in absent, { absent = absent + p.id }, { Text(tr("Niet thuis")) }, leadingIcon = { if (p.id in absent) Icon(Icons.Default.Close, null) })
                        }
                        PersonStatusEditor(repo, state, p)
                    }
                }
            }
            if (guests.isNotEmpty()) Hint(tr("Ook aanwezig: ") + guests.joinToString { it.name })
            OutlinedButton(onClick = { nav.go(Screen.PersonNew(addressKey = key)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PersonAdd, null); Text(tr("  Bewoner toevoegen"))
            }

            StepTitle(3, tr("Is er iets nodig?"))
            residents.forEach { p ->
                if (p.needs.isNotEmpty()) {
                    Text(p.name, style = MaterialTheme.typography.labelLarge)
                    NeedsList(repo, state, p, nav)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                residents.forEach { p -> OutlinedButton(onClick = { needFor = p }) { Text(tr("Hulpvraag aanmaken: %s", p.givenName.ifBlank { p.name })) } }
            }

            VSpace(8.dp)
            HorizontalDivider()
            Collapsible(tr("Foto's van het pand (%s)", a.photos.size), more == "photos", { toggle("photos") }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    a.photos.forEach { ph ->
                        BlobImage(repo, ph.ref.preview, Modifier.size(96.dp).clickable { nav.go(Screen.PhotoView(ph.ref, a.label)) })
                    }
                    AssistChip(onClick = pickPhoto, label = { Text(tr("+ Foto")) })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Collapsible(tr("Geschiedenis (%s)", a.history.size), more == "history", { toggle("history") }) {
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
        // Vast onderaan (spec households "Adresbezoek voor gebruik onder stress").
        val seen = residents.filter { it.id !in absent }
        BottomActionBar {
            PrimaryAction(if (seen.isEmpty()) tr("Afronden: niemand thuis") else tr("Bezoek afronden"), icon = Icons.Default.Check) {
                if (seen.isNotEmpty()) feedback.pending(
                    if (residents.size == 1) tr("✓ Contact vastgelegd met %d van %d bewoner", seen.size, residents.size) else tr("✓ Contact vastgelegd met %d van %d bewoners", seen.size, residents.size),
                    seen.map { PersonContact(it.id, ContactKind.SEEN) },
                )
                nav.back()
            }
        }
    }
    needFor?.let { p -> NeedDialog(repo, p) { needFor = null } }
}
