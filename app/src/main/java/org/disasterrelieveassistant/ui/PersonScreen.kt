package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.Need
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.NeedRemoved
import org.disasterrelieveassistant.core.event.OfferAdded
import org.disasterrelieveassistant.core.event.OfferRemoved
import org.disasterrelieveassistant.core.event.PersonAddressSet
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonDetailsSet
import org.disasterrelieveassistant.core.event.PersonRemoved
import org.disasterrelieveassistant.data.Repository

/**
 * Persoonsscherm (spec people): contact, gezondheid, verblijf en behoeften met grote knoppen, kwetsbaarheden opvallend;
 * gegevens, woonadres, koppeling en tijdlijn daaronder.
 */
@Composable
fun PersonDetailScreen(repo: Repository, nav: Nav, personId: String) {
    val state by repo.state.collectAsState()
    val p = state.people[personId]
    val me = repo.me ?: return
    if (p == null) {
        Column { SubScreenBar("Persoon", nav::back); Hint("Deze persoon staat niet (meer) in de app.", Modifier.padding(16.dp)) }
        return
    }
    val isAdmin = state.isAdmin(me)
    var via by rememberSaveable { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var more by rememberSaveable { mutableStateOf<String?>(null) }
    fun toggle(k: String) { more = if (more == k) null else k }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(p.name, nav::back) {
            p.address?.let { LocationActions(nav, it.lat, it.lon, p.name) }
        }
        Column(Modifier.padding(horizontal = 16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = severityColor(p.severity).copy(alpha = 0.15f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(p.name, style = MaterialTheme.typography.headlineSmall)
                    Text(p.groupLabel + (p.linkedMember?.let { " · hulpverlener ${state.memberName(it)}" } ?: ""))
                    if (p.address != null) Text(
                        p.address!!.label, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { nav.go(Screen.AddressDetail(p.address!!.key)) },
                    ) else Hint("Geen woonadres")
                    Text("Laatste contact: " + contactText(state, p))
                    if (p.vulnerabilities.isNotEmpty()) {
                        Text("Let op: ${p.vulnerabilities.joinToString()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Gehoord via een ander", Modifier.weight(1f))
                Switch(via, { via = it })
            }
            Hint(if (via) "Wijzigingen worden vastgelegd als contact via een ander." else "Wijzigingen tellen als contact: je hebt deze persoon gezien.")

            StepTitle(1, "Contact")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(ContactKind.SEEN, ContactKind.CALLED, ContactKind.VIA_OTHER).forEach { k ->
                    OutlinedButton(onClick = { repo.emit(PersonContact(p.id, k)) }, modifier = Modifier.weight(1f)) { Text(Labels.contact(k), maxLines = 1) }
                }
            }

            StepTitle(2, "Gezondheid en verblijf")
            PersonStatusEditor(repo, state, p, via)

            StepTitle(3, "Behoeften")
            NeedsList(repo, state, p, nav)
            OutlinedButton(onClick = { dialog = "need" }, modifier = Modifier.fillMaxWidth()) { Text("Behoefte melden") }

            VSpace(8.dp)
            HorizontalDivider()
            Collapsible("Hulpaanbod (${p.offers.size})", more == "offers", { toggle("offers") }) {
                p.offers.forEach { o ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${o.text}", Modifier.weight(1f))
                        IconButton(onClick = { repo.emit(OfferRemoved(o.id)) }) { Icon(Icons.Default.Close, "Verwijderen") }
                    }
                }
                TextButton(onClick = { dialog = "offer" }) { Text("+ Hulpaanbod toevoegen") }
            }
            Collapsible("Gegevens en woonadres", more == "details", { toggle("details") }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { dialog = "details" }) { Text("Naam, groep en kwetsbaarheden wijzigen") }
                    OutlinedButton(onClick = { dialog = "address" }) { Text(if (p.address == null) "Woonadres kiezen" else "Woonadres wijzigen") }
                    if (p.address != null) TextButton(onClick = { repo.emit(PersonAddressSet(p.id, null)) }) { Text("Geen woonadres") }
                    LinkSection(repo, state, p, me, isAdmin)
                    if (isAdmin) TextButton(onClick = { dialog = "remove" }) { Text("Persoon verwijderen", color = MaterialTheme.colorScheme.error) }
                }
            }
            Collapsible("Tijdlijn (${p.history.size})", more == "history", { toggle("history") }) {
                p.history.asReversed().forEach { e ->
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

    when (dialog) {
        "need" -> NeedDialog(repo, p) { dialog = null }
        "offer" -> TextDialog("Hulpaanbod", "Bijv. onderdak voor 2 personen", multiline = true, onDismiss = { dialog = null }) { t ->
            repo.emit(OfferAdded(newId(), p.id, t)); dialog = null
        }
        "details" -> DetailsDialog(p, onDismiss = { dialog = null }) { given, family, group, vulns ->
            repo.emit(PersonDetailsSet(p.id, given, family, group, vulns)); dialog = null
        }
        "address" -> AddressPickerDialog(repo, state, "Woonadres", onDismiss = { dialog = null }) { ref, _ ->
            if (ref != null) repo.emit(PersonAddressSet(p.id, ref)); dialog = null
        }
        "remove" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("${p.name} verwijderen?") },
            text = { Text("Bijvoorbeeld als iemand dubbel is ingevoerd. Open behoeften van deze persoon vervallen.") },
            confirmButton = { TextButton(onClick = { repo.emit(PersonRemoved(p.id)); dialog = null; nav.back() }) { Text("Verwijderen") } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Annuleren") } },
        )
    }
}

/** Behoeften met de status van hun taak; aantikken opent de taak, het kruisje laat de behoefte vervallen. */
@Composable
fun NeedsList(repo: Repository, state: org.disasterrelieveassistant.core.domain.CommunityState, p: Person, nav: Nav) {
    var removing by remember { mutableStateOf<Need?>(null) }
    if (p.needs.isEmpty()) Hint("Geen behoeften gemeld.")
    p.needs.sortedByDescending { it.open }.forEach { n ->
        val t = state.tasks[n.taskId]
        Card(Modifier.fillMaxWidth().clickable(enabled = t != null) { nav.go(Screen.TaskDetail(n.taskId)) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(10.dp)) {
                    Text("${Labels.need(n.category)}: ${n.text}", fontWeight = if (n.open) FontWeight.Bold else FontWeight.Normal)
                    Hint(
                        (t?.let { Labels.taskStatus(it.status) } ?: "Vervallen") +
                            (t?.helpers?.takeIf { it.isNotEmpty() && t.status != TaskStatus.DONE }?.let { " · " + it.joinToString { m -> state.memberName(m) } } ?: ""),
                    )
                }
                IconButton(onClick = { removing = n }) { Icon(Icons.Default.Close, "Behoefte verwijderen") }
            }
        }
    }
    removing?.let { n ->
        val t = state.tasks[n.taskId]
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Behoefte verwijderen?") },
            text = {
                Text(
                    "\"${Labels.need(n.category)}: ${n.text}\" vervalt, bijvoorbeeld omdat de situatie veranderd is." +
                        if (t != null && t.status != TaskStatus.DONE) " De bijbehorende taak wordt ook verwijderd" +
                            (if (t.helpers.isNotEmpty()) " (nu opgepakt door ${t.helpers.joinToString { state.memberName(it) }})." else ".") else "",
                )
            },
            confirmButton = { TextButton(onClick = { repo.emit(NeedRemoved(n.id)); removing = null }) { Text("Verwijderen") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Annuleren") } },
        )
    }
}

/** "Dit ben ik" of koppeling door een beheerder (spec community-identity "Hulpverlener koppelen aan een persoon"). */
@Composable
private fun LinkSection(repo: Repository, state: org.disasterrelieveassistant.core.domain.CommunityState, p: Person, me: String, isAdmin: Boolean) {
    val linked = p.linkedMember
    when {
        linked == me -> TextButton(onClick = { repo.emit(MemberPersonLinked(me, null)) }) { Text("Ik ben dit niet (ontkoppelen)") }
        linked != null -> {
            Hint("Gekoppeld aan hulpverlener ${state.memberName(linked)}.")
            if (isAdmin) TextButton(onClick = { repo.emit(MemberPersonLinked(linked, null)) }) { Text("Ontkoppelen") }
        }
        else -> OutlinedButton(onClick = { repo.emit(MemberPersonLinked(me, p.id)) }) { Text("Dit ben ik") }
    }
}

@Composable
private fun DetailsDialog(p: Person, onDismiss: () -> Unit, onOk: (String, String, Int, List<String>) -> Unit) {
    var given by remember { mutableStateOf(p.givenName) }
    var family by remember { mutableStateOf(p.familyName) }
    var group by remember { mutableStateOf(if (p.group == Person.NO_GROUP) "" else p.group.toString()) }
    var vulns by remember { mutableStateOf(p.vulnerabilities.joinToString(", ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gegevens") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(given, { given = it }, label = { Text("Voornaam") }, singleLine = true)
                OutlinedTextField(family, { family = it }, label = { Text("Familienaam") }, singleLine = true)
                OutlinedTextField(group, { group = it.filter(Char::isDigit).take(3) }, label = { Text("Groep (leeg = geen groep)") }, singleLine = true)
                OutlinedTextField(vulns, { vulns = it }, label = { Text("Kwetsbaarheden (met komma's)") })
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onOk(given.trim(), family.trim(), group.toIntOrNull() ?: Person.NO_GROUP, vulns.split(',').map { it.trim() }.filter { it.isNotEmpty() }) },
                enabled = given.isNotBlank() || family.isNotBlank(),
            ) { Text("Opslaan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuleren") } },
    )
}
