package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import org.disasterrelieveassistant.core.event.PersonAddressSet
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonDetailsSet
import org.disasterrelieveassistant.core.event.PersonMerged
import org.disasterrelieveassistant.core.event.PersonRemoved
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Persoonsscherm (spec people): contact, gezondheid, verblijf en behoeften;
 * gegevens, woonadres, koppeling en tijdlijn daaronder.
 */
@Composable
fun PersonDetailScreen(repo: Repository, nav: Nav, personId: String) {
    val state by repo.state.collectAsState()
    val p = state.people[personId]
    val me = repo.me ?: return
    if (p == null) {
        val into = state.mergedPeople[personId]?.let { state.people[it] }
        Column(Modifier.padding(bottom = 16.dp)) {
            SubScreenBar(tr("Persoon"), nav::back)
            if (into == null) Hint(tr("Deze persoon staat niet (meer) in de app."), Modifier.padding(16.dp))
            else Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Notice(tr("Deze persoon was dubbel ingevoerd en is samengevoegd met %s. Status en hulpvragen staan daar.", into.name))
                OutlinedButton(onClick = { nav.replace(Screen.PersonDetail(into.id)) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Naar %s", into.name)) }
            }
        }
        return
    }
    val isAdmin = state.isAdmin(me)
    val feedback = LocalFeedback.current
    var dialog by remember { mutableStateOf<String?>(null) }
    var mergeWith by remember { mutableStateOf<Person?>(null) }
    var more by rememberSaveable { mutableStateOf<String?>(null) }
    fun toggle(k: String) { more = if (more == k) null else k }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(p.name, nav::back) {
            p.address?.let { LocationActions(nav, it.lat, it.lon, p.name) }
        }
        Column(Modifier.padding(horizontal = 16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = severityColor(p.severity).copy(alpha = 0.15f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SeverityLine(p.severity, p.openNeeds)
                    Text(p.name, style = MaterialTheme.typography.headlineSmall)
                    Text(p.groupLabel + (p.linkedMember?.let { tr(" · hulpverlener %s", state.memberName(it)) } ?: ""))
                    if (p.address != null) Text(
                        p.address!!.label, color = MaterialTheme.colorScheme.primary,
                        // Minstens 48dp hoog aantikbaar (spec app-usability "Aanraakdoelen").
                        modifier = Modifier.heightIn(min = 48.dp).clickable { nav.go(Screen.AddressDetail(p.address!!.key)) }
                            .wrapContentHeight(Alignment.CenterVertically),
                    ) else Hint(tr("Geen woonadres"))
                    Text(tr("Laatste contact: ") + contactText(state, p))
                }
            }
            // Bij jezelf geen "Contact gehad": je eigen statusmelding telt al als contact. De nummering schuift mee.
            val self = p.linkedMember == me
            var step = 0
            if (!self) {
                StepTitle(++step, tr("Contact"))
                // Eén knop: hoe het contact was (gezien of gebeld) maakt niet uit. Legt SEEN vast; het eventtype blijft.
                OutlinedButton(onClick = {
                    feedback.pending(tr("✓ Contact vastgelegd voor %s", p.givenName.ifBlank { p.name }), listOf(PersonContact(p.id, ContactKind.SEEN)))
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Contact gehad")) }
            }

            StepTitle(++step, tr("Gezondheid en verblijf"))
            PersonStatusEditor(repo, state, p)

            StepTitle(++step, tr("Hulpvragen"))
            NeedsList(repo, state, p, nav)
            OutlinedButton(onClick = { dialog = "need" }, modifier = Modifier.fillMaxWidth()) { Text(tr("Hulpvraag aanmaken")) }

            // Toelaten vanaf de persoon zelf; "Wie is dit?" staat dan al goed (spec community-identity).
            if (p.linkedMember == null) {
                VSpace(8.dp)
                OutlinedButton(onClick = { nav.go(Screen.Admit(p.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.PersonAdd, null); Text(tr("  Deze persoon helpt mee: toelaten tot de app"))
                }
            }

            VSpace(8.dp)
            HorizontalDivider()
            Collapsible(tr("Gegevens en woonadres"), more == "details", { toggle("details") }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { dialog = "details" }) { Text(tr("Naam en groep wijzigen")) }
                    OutlinedButton(onClick = { dialog = "address" }) { Text(if (p.address == null) tr("Woonadres kiezen") else tr("Woonadres wijzigen")) }
                    if (p.address != null) TextButton(onClick = { repo.emit(PersonAddressSet(p.id, null)) }) { Text(tr("Geen woonadres")) }
                    LinkSection(repo, state, p, me, isAdmin)
                    if (isAdmin) OutlinedButton(onClick = { dialog = "merge" }) { Text(tr("Dubbel? Samenvoegen met…")) }
                    if (isAdmin) TextButton(onClick = { dialog = "remove" }) { Text(tr("Persoon verwijderen"), color = MaterialTheme.colorScheme.error) }
                }
            }
            Collapsible(tr("Geschiedenis (%s)", p.history.size), more == "history", { toggle("history") }) {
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

    mergeWith?.let { other ->
        MergeDialog(p, other, onDismiss = { mergeWith = null }) { from, into ->
            mergeWith = null
            feedback.pending(tr("✓ %s samengevoegd met %s", from.name, into.name), listOf(PersonMerged(from.id, into.id)))
            if (from.id == p.id) nav.replace(Screen.PersonDetail(into.id))
        }
    }

    when (dialog) {
        "need" -> NeedDialog(repo, p) { dialog = null }
        "details" -> DetailsDialog(p, onDismiss = { dialog = null }) { given, family, group ->
            // Kwetsbaarheden zijn uit de app verdwenen maar blijven ongewijzigd in het event (design D2).
            repo.emit(PersonDetailsSet(p.id, given, family, group, p.vulnerabilities)); dialog = null
        }
        "address" -> AddressPickerDialog(repo, state, tr("Woonadres"), onDismiss = { dialog = null }) { ref, _ ->
            if (ref != null) repo.emit(PersonAddressSet(p.id, ref)); dialog = null
        }
        "merge" -> PersonPickerDialog(
            state, tr("%s samenvoegen met", p.name), exclude = p.id, likely = { similarPerson(p, it) },
            onDismiss = { dialog = null },
        ) { other -> mergeWith = other; dialog = null }
        "remove" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(tr("%s verwijderen?", p.name)) },
            text = {
                val open = p.openNeeds
                Text(
                    (if (open.isEmpty()) tr("Status en geschiedenis van deze persoon verdwijnen.")
                    else tr("Deze hulpvragen vervallen: ") + open.joinToString("; ") { "${Labels.need(it.category).lowercase()}: ${it.text}" } + ".") +
                        tr("\n\nDubbel ingevoerd? Gebruik dan \"Samenvoegen met…\": dan blijven status en hulpvragen bewaard."),
                )
            },
            confirmButton = { TextButton(onClick = { repo.emit(PersonRemoved(p.id)); dialog = null; nav.back() }) { Text(tr("Verwijderen")) } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(tr("Annuleren")) } },
        )
    }
}

/**
 * Bevestiging van samenvoegen: de coordinator kiest wie overblijft (standaard de persoon met woonadres) en ziet wat
 * er overgaat (spec people "Dubbele personen samenvoegen").
 */
@Composable
private fun MergeDialog(a: Person, b: Person, onDismiss: () -> Unit, onMerge: (from: Person, into: Person) -> Unit) {
    var keepA by remember { mutableStateOf(a.address != null || b.address == null) }
    val into = if (keepA) a else b
    val from = if (keepA) b else a
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Samenvoegen")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr("Wie blijft er over?"), fontWeight = FontWeight.Bold)
                listOf(a, b).forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { keepA = p === a },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = into === p, onClick = { keepA = p === a })
                        Column {
                            Text(p.name)
                            Hint(p.address?.label ?: tr("Geen woonadres"))
                        }
                    }
                }
                Text(
                    tr("Van %s gaan naar %s: de nieuwste status, ", from.name, into.name) +
                        (if (from.openNeeds.isEmpty()) "" else tr("%s hulpvraag/-vragen, ", from.openNeeds.size)) +
                        tr("de geschiedenis") + (if (from.linkedMember != null) tr(", de koppeling met de hulpverlener") else "") +
                        (if (into.address == null && from.address != null) tr(" en het woonadres") else "") +
                        tr(". Naam en adres van %s blijven. %s verdwijnt uit de lijst.", into.name, from.name),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onMerge(from, into) }) { Text(tr("Samenvoegen")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Annuleren")) } },
    )
}

/** Waarschijnlijk dezelfde persoon of hetzelfde huishouden: zelfde familienaam of zelfde woonadres. */
private fun similarPerson(a: Person, b: Person): Boolean {
    fun family(p: Person) = p.familyName.trim().lowercase().removePrefix("fam.").trim()
    return (family(a).isNotEmpty() && family(a) == family(b)) || (a.address != null && a.address?.key == b.address?.key)
}

/** Behoeften met de status van hun taak; aantikken opent de taak, het kruisje laat de behoefte vervallen. */
@Composable
fun NeedsList(repo: Repository, state: org.disasterrelieveassistant.core.domain.CommunityState, p: Person, nav: Nav) {
    var removing by remember { mutableStateOf<Need?>(null) }
    val feedback = LocalFeedback.current
    if (p.needs.isEmpty()) Hint(tr("Geen hulpvragen."))
    p.needs.sortedByDescending { it.open }.forEach { n ->
        val t = state.tasks[n.taskId]
        Card(Modifier.fillMaxWidth().clickable(enabled = t != null) { nav.go(Screen.TaskDetail(n.taskId)) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(10.dp)) {
                    Text("${Labels.need(n.category)}: ${n.text}", fontWeight = if (n.open) FontWeight.Bold else FontWeight.Normal)
                    Hint(
                        (t?.let { Labels.taskStatus(it.status) } ?: tr("Vervallen")) +
                            (t?.helpers?.takeIf { it.isNotEmpty() && t.status != TaskStatus.DONE }?.let { " · " + it.joinToString { m -> state.memberName(m) } } ?: ""),
                    )
                }
                IconButton(onClick = { removing = n }) { Icon(Icons.Default.Close, tr("Hulpvraag verwijderen")) }
            }
        }
    }
    removing?.let { n ->
        val t = state.tasks[n.taskId]
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(tr("Hulpvraag verwijderen?")) },
            text = {
                Text(
                    tr("\"%s: %s\" vervalt, bijvoorbeeld omdat de situatie veranderd is.", Labels.need(n.category), n.text) +
                        if (t != null && t.status != TaskStatus.DONE) tr(" De bijbehorende taak wordt ook verwijderd") +
                            (if (t.helpers.isNotEmpty()) tr(" (nu opgepakt door %s).", t.helpers.joinToString { state.memberName(it) }) else ".") else "",
                )
            },
            confirmButton = {
                TextButton(onClick = { feedback.pending(tr("✓ Hulpvraag verwijderd"), listOf(NeedRemoved(n.id))); removing = null }) { Text(tr("Verwijderen")) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("Annuleren")) } },
        )
    }
}

/** "Dit ben ik" of koppeling door een beheerder (spec community-identity "Hulpverlener koppelen aan een persoon"). */
@Composable
private fun LinkSection(repo: Repository, state: org.disasterrelieveassistant.core.domain.CommunityState, p: Person, me: String, isAdmin: Boolean) {
    val linked = p.linkedMember
    when {
        linked == me -> TextButton(onClick = { repo.emit(MemberPersonLinked(me, null)) }) { Text(tr("Dit ben ik niet")) }
        linked != null -> {
            Hint(tr("Gekoppeld aan hulpverlener %s.", state.memberName(linked)))
            if (isAdmin) TextButton(onClick = { repo.emit(MemberPersonLinked(linked, null)) }) { Text(tr("Dit is iemand anders")) }
        }
        else -> OutlinedButton(onClick = { repo.emit(MemberPersonLinked(me, p.id)) }) { Text(tr("Dit ben ik")) }
    }
}

@Composable
private fun DetailsDialog(p: Person, onDismiss: () -> Unit, onOk: (String, String, Int) -> Unit) {
    var given by remember { mutableStateOf(p.givenName) }
    var family by remember { mutableStateOf(p.familyName) }
    var group by remember { mutableStateOf(if (p.group == Person.NO_GROUP) "" else p.group.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Gegevens")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(given, { given = it }, label = { Text(tr("Voornaam")) }, singleLine = true)
                OutlinedTextField(family, { family = it }, label = { Text(tr("Familienaam")) }, singleLine = true)
                OutlinedTextField(group, { group = it.filter(Char::isDigit).take(3) }, label = { Text(tr("Groep (leeg = geen groep)")) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onOk(given.trim(), family.trim(), group.toIntOrNull() ?: Person.NO_GROUP) },
                enabled = given.isNotBlank() || family.isNotBlank(),
            ) { Text(tr("Opslaan")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Annuleren")) } },
    )
}
