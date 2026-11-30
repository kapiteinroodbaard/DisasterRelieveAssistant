package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.data.Invites
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Iemand toelaten (spec community-identity "Toetreden via uitnodiging in persoon"): diens QR scannen, kiezen wie het
 * is ("Wie is dit?") en de uitnodiging tonen. De gekozen persoon reist mee in de uitnodiging; de nieuwe gebruiker
 * bevestigt zelf "Ben jij …?".
 */
@Composable
fun AdmitScreen(repo: Repository, nav: Nav, personId: String?) {
    val state by repo.state.collectAsState()
    var candidate by remember { mutableStateOf<Invites.IdentityCode?>(null) }
    var joinCode by remember { mutableStateOf<String?>(null) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scan = rememberQrScanner(tr("Scan de QR-code van de nieuwe gebruiker")) { text ->
        val c = Invites.parseIdentity(text)
        if (c == null) error = tr("Dit is geen identiteits-QR van deze app") else { error = null; candidate = c }
    }
    fun admit(c: Invites.IdentityCode, p: Person?) {
        chosen = p?.name
        joinCode = repo.admit(c, p?.let { personHint(state, it) })
    }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Iemand toelaten"), nav::back)
        val c = candidate
        val code = joinCode
        when {
            code != null -> Column(
                Modifier.padding(24.dp).verticalScrollable(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(tr("Laat %s nu deze uitnodiging scannen:", c?.name), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                QrCode(code, size = 320.dp)
                chosen?.let { Text(tr("Daarna vraagt de app: \"Ben jij %s?\"", it), textAlign = TextAlign.Center) }
                Hint(tr("Houd de telefoons bij elkaar tot de gegevens binnen zijn."))
                Button(onClick = nav::back, modifier = Modifier.fillMaxWidth()) { Text(tr("Klaar")) }
            }
            c != null -> WhoIsThis(state, c, personId, onPick = { admit(c, it) })
            else -> Column(
                Modifier.padding(24.dp).verticalScrollable(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                personId?.let { state.people[it] }?.let { Text(tr("Toelaten: %s", it.name), style = MaterialTheme.typography.titleMedium) }
                Text(tr("Laat de nieuwe gebruiker de app openen en \"Lid worden\" kiezen. Scan dan de QR-code op diens scherm."), textAlign = TextAlign.Center)
                Button(onClick = scan, modifier = Modifier.fillMaxWidth()) { Text(tr("QR-code scannen")) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Hint(tr("Doe dit alleen in persoon: wie je toelaat ziet alle gegevens, ook adressen en gezondheid."))
            }
        }
    }
}

/**
 * "Wie is dit?": de persoon kiezen bij wie de nieuwe gebruiker hoort, of iemand van buiten. De app zocht de naam van
 * de QR al in de lijst met mensen; de uitleg zegt dat en dat je op de juiste persoon tikt. "Van buiten" is bewust
 * een kleine knop met bevestiging, want meestal staat de nieuwe gebruiker er wel in.
 */
@Composable
private fun WhoIsThis(state: CommunityState, c: Invites.IdentityCode, personId: String?, onPick: (Person?) -> Unit) {
    var query by remember { mutableStateOf(c.name) }
    var confirmOutside by remember { mutableStateOf(false) }
    val start = personId?.let { state.people[it] }
    val hits = state.people.values
        .filter { it != start && (query.isBlank() || NameParser.matches(query, it.name)) }
        .sortedBy { it.name.lowercase() }.take(20)
    val already = state.members[c.memberId]?.takeIf { !it.isRevoked }
    Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Wie is %s?", c.name), style = MaterialTheme.typography.headlineSmall)
        if (already != null) Notice(tr("%s is al lid; je toont de uitnodiging opnieuw.", c.name))
        Notice(
            when {
                start != null -> tr("Je koos %s. Klopt dat? Tik op de persoon hieronder.", start.name)
                hits.isNotEmpty() -> tr("We zochten \"%s\" in de lijst met mensen. Tik op de persoon die %s is.", query.trim(), c.name)
                else -> tr("Zoek %s in de lijst met mensen en tik op de juiste persoon.", c.name)
            },
        )
        start?.let { PersonChoice(state, it, highlighted = true) { onPick(it) } }
        OutlinedTextField(query, { query = it }, label = { Text(tr("Zoeken in de lijst met mensen")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        hits.forEach { p -> PersonChoice(state, p) { onPick(p) } }
        if (hits.isEmpty() && start == null) Hint(tr("Niemand gevonden met deze naam. Probeer een deel van de naam."))
        VSpace(8.dp)
        Hint(tr("Staat %s niet in de lijst, bijvoorbeeld een hulpverlener van buiten de gemeenschap?", c.name))
        TextButton(onClick = { if (hits.isNotEmpty() || start != null) confirmOutside = true else onPick(null) }) {
            Text(tr("Iemand van buiten de gemeenschap"))
        }
    }
    if (confirmOutside) AlertDialog(
        onDismissRequest = { confirmOutside = false },
        title = { Text(tr("Iemand van buiten?")) },
        text = { Text(tr("Er staan mensen in de lijst die op %s lijken. Hoort %s bij geen van hen? Dan wordt %s toegelaten zonder koppeling aan een persoon.", c.name, c.name, c.name)) },
        confirmButton = { TextButton(onClick = { confirmOutside = false; onPick(null) }) { Text(tr("Ja, van buiten")) } },
        dismissButton = { TextButton(onClick = { confirmOutside = false }) { Text(tr("Terug")) } },
    )
}

/** Grote, aantikbare rij met naam, adres en huisgenoten; al gekoppelde personen zijn niet te kiezen. */
@Composable
fun PersonChoice(state: CommunityState, p: Person, highlighted: Boolean = false, onClick: () -> Unit) {
    val taken = p.linkedMember
    Card(
        Modifier.fillMaxWidth().alpha(if (taken != null) 0.5f else 1f).clickable(enabled = taken == null, onClick = onClick),
        colors = if (highlighted) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium)
                Text(p.address?.label ?: tr("Geen woonadres"), style = MaterialTheme.typography.bodyMedium)
                housemates(state, p).takeIf { it.isNotEmpty() }?.let { Text(tr("Woont met ") + it.joinToString(", "), style = MaterialTheme.typography.bodyMedium) }
                if (taken != null) Hint(tr("Al gekoppeld aan %s", state.memberName(taken)))
            }
            // Pijltje: de tegel zelf is de keuze, niet een knop eronder.
            if (taken == null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Kiezen"), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Namen van de andere bewoners op het woonadres van [p]. */
fun housemates(state: CommunityState, p: Person): List<String> =
    p.address?.let { state.addresses[it.key] }?.residents.orEmpty().filter { it != p.id }.mapNotNull { state.people[it]?.name }

private fun personHint(state: CommunityState, p: Person) = Invites.PersonHint(p.id, p.name, p.address?.label, housemates(state, p))
