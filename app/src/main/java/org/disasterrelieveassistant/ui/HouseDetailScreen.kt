package org.disasterrelieveassistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import org.disasterrelieveassistant.core.domain.TaskStatus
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

/**
 * Huisdetail (spec households), ingericht voor gebruik onder stress: een kop met wie/waar/ernst, daarna vier
 * genummerde stappen met grote knoppen (veiligheid, bewoners, hulpvragen, contact vastleggen). Foto's,
 * hulpaanbod, groep en tijdlijn staan ingeklapt onderaan.
 */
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

    val statusTask = state.tasks[Projector.statusTaskId(h.id)]
    var more by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(h.address.ifBlank { "Huis" }, nav::back) {
            LocationActions(nav, h.lat, h.lon, h.address.ifBlank { h.familyName })
        }
        Column(Modifier.padding(horizontal = 16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Kop: wie, waar en hoe staat het ervoor, in de ernstkleur van het huis.
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = severityColor(h.severity).copy(alpha = 0.15f)),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(h.familyName.ifBlank { "Onbekende bewoners" }.let { if (h.familyName.isBlank()) it else "Familie $it" }, style = MaterialTheme.typography.headlineSmall)
                    if (h.address.isNotBlank()) Text(h.address, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Groep ${h.group} · " + (h.lastContact?.let { "laatste contact ${ago(it.at)} (${state.memberName(it.by)})" } ?: "nog geen contact"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (statusTask != null && statusTask.status != TaskStatus.DONE) {
                OutlinedButton(onClick = { nav.go(Screen.TaskDetail(statusTask.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Taak status opnemen: ${Labels.taskStatus(statusTask.status).lowercase()}" +
                            if (statusTask.helpers.isNotEmpty()) " · ${statusTask.helpers.joinToString { state.memberName(it) }}" else "",
                    )
                }
            }

            StepTitle(1, "Is het huis veilig?")
            ChoiceGrid(
                listOf(Safety.SAFE, Safety.UNSAFE, Safety.EVACUATED, Safety.UNKNOWN), columns = 2, selected = h.safety,
                label = Labels::safety, color = ::safetyColor,
            ) { s -> if (h.safety != s) emit(HouseSafetySet(h.id, s)) }

            StepTitle(2, "Hoe gaat het met de bewoners?")
            if (h.persons.isEmpty()) Hint("Nog geen bewoners ingevoerd.")
            h.persons.forEach { p ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { editPerson = p }) { Icon(Icons.Default.Edit, "Naam of bijzonderheden wijzigen") }
                        }
                        if (p.notes.isNotBlank()) {
                            Text("Let op: ${p.notes}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        }
                        ChoiceGrid(
                            listOf(Health.HEALTHY, Health.LIGHTLY_INJURED, Health.SERIOUSLY_INJURED, Health.MISSING, Health.DECEASED, Health.UNKNOWN),
                            columns = 2, selected = p.health, label = Labels::health, color = ::healthColor,
                        ) { hs -> if (p.health != hs) emit(PersonHealthSet(p.id, hs)) }
                    }
                }
            }
            OutlinedButton(onClick = { dialog = "person" }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PersonAdd, null); Text("  Bewoner toevoegen")
            }

            StepTitle(3, "Is er hulp nodig?")
            h.helpRequests.forEach { r ->
                val task = state.tasks[Projector.helpTaskId(r.id)]
                Card(Modifier.fillMaxWidth().clickable { nav.go(Screen.TaskDetail(Projector.helpTaskId(r.id))) }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(r.text, style = MaterialTheme.typography.bodyLarge)
                        task?.let { Hint(Labels.taskStatus(it.status) + if (it.helpers.isNotEmpty()) " · ${it.helpers.joinToString { m -> state.memberName(m) }}" else "") }
                    }
                }
            }
            OutlinedButton(onClick = { dialog = "request" }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null); Text("  Hulpvraag melden")
            }

            StepTitle(4, "Klaar met dit huis?")
            Button(onClick = { emit(HouseContact(h.id)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Icon(Icons.Default.Check, null); Text("  Contact vastleggen", style = MaterialTheme.typography.titleMedium)
            }
            Hint("Leg contact vast als je de bewoners gesproken of gezien hebt; de kop toont dan wanneer en door wie.")

            VSpace(8.dp)
            HorizontalDivider()
            // Bijzaken ingeklapt, zodat de stappen hierboven het scherm niet hoeven te delen.
            Collapsible("Foto's (${h.photos.size})", more == "photos", { more = if (more == "photos") null else "photos" }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    h.photos.forEach { ph ->
                        BlobImage(repo, ph.ref.preview, Modifier.size(96.dp).clickable { nav.go(Screen.PhotoView(ph.ref, h.address)) })
                    }
                    AssistChip(onClick = pickPhoto, label = { Text("+ Foto") })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Collapsible("Hulpaanbod (${h.helpOffers.size})", more == "offers", { more = if (more == "offers") null else "offers" }) {
                h.helpOffers.forEach { o ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${o.text}", Modifier.weight(1f))
                        IconButton(onClick = { emit(HelpOfferRemoved(o.id)) }) { Icon(Icons.Default.Close, "Verwijderen") }
                    }
                }
                TextButton(onClick = { dialog = "offer" }) { Text("+ Hulpaanbod toevoegen") }
            }
            Collapsible("Groep ${h.group}", more == "group", { more = if (more == "group") null else "group" }) {
                OutlinedButton(onClick = { dialog = "group" }) { Text("Groep wijzigen") }
            }
            Collapsible("Tijdlijn (${h.history.size})", more == "history", { more = if (more == "history") null else "history" }) {
                h.history.asReversed().forEach { e ->
                    val revoked = state.members[e.author]?.isRevoked == true
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(e.text)
                        Hint("${timeText(e.at.wall)} · ${state.memberName(e.author)}" + if (revoked) " (ingetrokken lid)" else "")
                    }
                    HorizontalDivider()
                }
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

@Composable
private fun StepTitle(n: Int, text: String) {
    Text("$n. $text", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
}

/** Grote keuzeknoppen in een raster: alle opties tegelijk zichtbaar, de gekozen optie gevuld in zijn statuskleur. */
@Composable
private fun <T> ChoiceGrid(options: List<T>, columns: Int, selected: T, label: (T) -> String, color: (T) -> Color, onPick: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { o ->
                    val c = color(o)
                    val modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                    if (o == selected) {
                        Button(
                            onClick = { onPick(o) }, modifier = modifier,
                            colors = ButtonDefaults.buttonColors(containerColor = c, contentColor = Color.White),
                        ) { Icon(Icons.Default.Check, null, Modifier.size(18.dp)); Text(" " + label(o), maxLines = 1) }
                    } else {
                        OutlinedButton(onClick = { onPick(o) }, modifier = modifier, border = BorderStroke(1.dp, c.copy(alpha = 0.6f))) {
                            Text(label(o), color = onBackground(c), maxLines = 1)
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Collapsible(title: String, open: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "Inklappen" else "Uitklappen")
    }
    if (open) Column(Modifier.padding(bottom = 8.dp)) { content() }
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
