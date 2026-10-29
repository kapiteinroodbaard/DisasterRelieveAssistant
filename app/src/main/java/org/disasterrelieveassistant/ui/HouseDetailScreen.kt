package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.HelpOfferAdded
import org.disasterrelieveassistant.core.event.HelpOfferRemoved
import org.disasterrelieveassistant.core.event.HelpRequestAdded
import org.disasterrelieveassistant.core.event.HouseContact
import org.disasterrelieveassistant.core.event.HouseGroupSet
import org.disasterrelieveassistant.core.event.HousePhotoAdded
import org.disasterrelieveassistant.core.event.HouseSafetySet
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonNotesSet
import org.disasterrelieveassistant.core.event.PersonRemoved
import org.disasterrelieveassistant.core.event.PersonRenamed
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.data.Repository

/** Huisdetail (spec households): statussen, bewoners, hulpvragen/-aanbod, foto's en tijdlijn. */
@Composable
fun HouseDetailScreen(repo: Repository, nav: Nav, houseId: String) {
    val state by repo.state.collectAsState()
    val h = state.houses[houseId]
    if (h == null) {
        Column { SubScreenBar("Huis", nav::back); Hint("Dit huis bestaat niet meer (mogelijk samengevoegd).", Modifier.padding(16.dp)) }
        return
    }
    var dialog by remember { mutableStateOf<String?>(null) }
    var editPerson by remember { mutableStateOf<Person?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val pickPhoto = rememberPhotoPicker(repo, onPhoto = { repo.emit(HousePhotoAdded(newId(), h.id, it)) }, onError = { error = it })
    fun emit(b: EventBody) = repo.emit(b)

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(h.address.ifBlank { "Huis" }, nav::back) {
            LocationActions(nav, h.lat, h.lon, h.address.ifBlank { h.familyName })
        }
        Column(Modifier.padding(horizontal = 16.dp).verticalScrollable()) {
            InfoRow("Groep", "${h.group}")
            InfoRow("Laatste contact", h.lastContact?.let { "${ago(it.at)} door ${state.memberName(it.by)}" } ?: "nog geen")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { emit(HouseContact(h.id)) }) { Text("Contact vastleggen") }
                OutlinedButton(onClick = { dialog = "group" }) { Text("Groep wijzigen") }
            }

            SectionTitle("Veiligheid")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Safety.entries.forEach { s ->
                    FilterChip(
                        h.safety == s, { if (h.safety != s) emit(HouseSafetySet(h.id, s)) }, { Text(Labels.safety(s)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = safetyColor(s).copy(alpha = 0.3f)),
                    )
                }
            }

            SectionTitle("Bewoners")
            h.persons.forEach { p ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(10.dp)) {
                        Row {
                            Text(p.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).clickable { editPerson = p })
                            Text(Labels.health(p.health), color = onBackground(healthColor(p.health)))
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Health.entries.forEach { hs ->
                                FilterChip(
                                    p.health == hs, { if (p.health != hs) emit(PersonHealthSet(p.id, hs)) }, { Text(Labels.health(hs)) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = healthColor(hs).copy(alpha = 0.3f)),
                                )
                            }
                        }
                        if (p.notes.isNotBlank()) Text("Bijzonderheden: ${p.notes}", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { editPerson = p }) { Text(if (p.notes.isBlank()) "Bijzonderheden toevoegen" else "Bewerken") }
                    }
                }
            }
            TextButton(onClick = { dialog = "person" }) { Text("+ Bewoner toevoegen") }

            SectionTitle("Hulpvragen")
            h.helpRequests.forEach { r ->
                val task = state.tasks[Projector.helpTaskId(r.id)]
                Text(
                    "• ${r.text}" + (task?.let { " — ${Labels.taskStatus(it.status)}" } ?: ""),
                    Modifier.fillMaxWidth().clickable { nav.go(Screen.TaskDetail(Projector.helpTaskId(r.id))) }.padding(vertical = 6.dp),
                )
            }
            TextButton(onClick = { dialog = "request" }) { Text("+ Hulpvraag toevoegen") }

            SectionTitle("Hulpaanbod")
            h.helpOffers.forEach { o ->
                Row {
                    Text("• ${o.text}", Modifier.weight(1f).padding(vertical = 6.dp))
                    IconButton(onClick = { emit(HelpOfferRemoved(o.id)) }) { Icon(Icons.Default.Close, "Verwijderen") }
                }
            }
            TextButton(onClick = { dialog = "offer" }) { Text("+ Hulpaanbod toevoegen") }

            SectionTitle("Foto's")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                h.photos.forEach { ph ->
                    BlobImage(repo, ph.ref.preview, Modifier.size(96.dp).clickable { nav.go(Screen.PhotoView(ph.ref, h.address)) })
                }
                AssistChip(onClick = pickPhoto, label = { Text("+ Foto") })
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            val statusTask = state.tasks[Projector.statusTaskId(h.id)]
            if (statusTask != null) {
                SectionTitle("Taak \"status opnemen\"")
                Text(
                    Labels.taskStatus(statusTask.status) + if (statusTask.helpers.isNotEmpty()) " · ${statusTask.helpers.joinToString { state.memberName(it) }}" else "",
                    Modifier.clickable { nav.go(Screen.TaskDetail(statusTask.id)) }.padding(vertical = 6.dp),
                )
            }

            SectionTitle("Tijdlijn")
            h.history.asReversed().forEach { e ->
                val revoked = state.members[e.author]?.isRevoked == true
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(e.text)
                    Hint("${timeText(e.at.wall)} · ${state.memberName(e.author)}" + if (revoked) " (ingetrokken lid)" else "")
                }
                HorizontalDivider()
            }
            VSpace(24.dp)
        }
    }

    when (dialog) {
        "person" -> PersonNameDialog("Bewoner toevoegen", "", NameParser.householdFamily(h.persons.map { it.name }), onDismiss = { dialog = null }) { name ->
            emit(PersonAdded(h.id, newId(), name)); dialog = null
        }
        "request" -> TextDialog("Hulpvraag", "Bijv. Water nodig voor 3 personen", multiline = true, onDismiss = { dialog = null }) { t -> emit(HelpRequestAdded(newId(), h.id, t)); dialog = null }
        "offer" -> TextDialog("Hulpaanbod", "Bijv. Onderdak voor 2 personen", multiline = true, onDismiss = { dialog = null }) { t -> emit(HelpOfferAdded(newId(), h.id, t)); dialog = null }
        "group" -> TextDialog("Groep", "Groepnummer", initial = h.group.toString(), onDismiss = { dialog = null }) { t ->
            t.trim().toIntOrNull()?.let { if (it != h.group) emit(HouseGroupSet(h.id, it)) }; dialog = null
        }
    }
    editPerson?.let { p ->
        val split = remember(p.id) { NameParser.split(p.name) }
        var given by remember(p.id) { mutableStateOf(split.first) }
        var family by remember(p.id) { mutableStateOf(split.second) }
        var notes by remember(p.id) { mutableStateOf(p.notes) }
        val name = NameParser.join(given, family)
        AlertDialog(
            onDismissRequest = { editPerson = null },
            title = { Text(p.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(given, { given = it }, label = { Text("Voornaam") }, singleLine = true)
                    OutlinedTextField(family, { family = it }, label = { Text("Familienaam") }, singleLine = true)
                    OutlinedTextField(notes, { notes = it }, label = { Text("Bijzonderheden (bijv. rolstoel, insuline)") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotEmpty() && name != p.name) emit(PersonRenamed(p.id, name))
                    if (notes != p.notes) emit(PersonNotesSet(p.id, notes.trim()))
                    editPerson = null
                }) { Text("Opslaan") }
            },
            dismissButton = { TextButton(onClick = { emit(PersonRemoved(p.id)); editPerson = null }) { Text("Bewoner verwijderen") } },
        )
    }
}

/** Naam van een bewoner in aparte velden; de familienaam is voorgevuld met die van het huishouden. */
@Composable
private fun PersonNameDialog(title: String, initialGiven: String, initialFamily: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var given by remember { mutableStateOf(initialGiven) }
    var family by remember { mutableStateOf(initialFamily) }
    val name = NameParser.join(given, family)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(given, { given = it }, label = { Text("Voornaam") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(family, { family = it }, label = { Text("Familienaam") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onOk(name) }, enabled = name.isNotEmpty()) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuleren") } },
    )
}

/** Dialoog met één tekstveld. */
@Composable
fun TextDialog(
    title: String,
    label: String,
    initial: String = "",
    multiline: Boolean = false,
    allowEmpty: Boolean = false,
    onDismiss: () -> Unit,
    onOk: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, label = { Text(label) }, singleLine = !multiline, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onOk(text.trim()) }, enabled = allowEmpty || text.isNotBlank()) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuleren") } },
    )
}
