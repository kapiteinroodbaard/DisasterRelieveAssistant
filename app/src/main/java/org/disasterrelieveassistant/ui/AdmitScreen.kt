package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
    val scan = rememberQrScanner("Scan de QR-code van de nieuwe gebruiker") { text ->
        val c = Invites.parseIdentity(text)
        if (c == null) error = "Dit is geen identiteits-QR van deze app" else { error = null; candidate = c }
    }
    fun admit(c: Invites.IdentityCode, p: Person?) {
        chosen = p?.name
        joinCode = repo.admit(c, p?.let { personHint(state, it) })
    }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Iemand toelaten", nav::back)
        val c = candidate
        val code = joinCode
        when {
            code != null -> Column(
                Modifier.padding(24.dp).verticalScrollable(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Laat ${c?.name} nu deze uitnodiging scannen:", textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                QrCode(code, size = 320.dp)
                chosen?.let { Text("Daarna vraagt de app: \"Ben jij $it?\"", textAlign = TextAlign.Center) }
                Hint("Houd de telefoons bij elkaar tot de gegevens binnen zijn.")
                Button(onClick = nav::back, modifier = Modifier.fillMaxWidth()) { Text("Klaar") }
            }
            c != null -> WhoIsThis(state, c, personId, onPick = { admit(c, it) })
            else -> Column(
                Modifier.padding(24.dp).verticalScrollable(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                personId?.let { state.people[it] }?.let { Text("Toelaten: ${it.name}", style = MaterialTheme.typography.titleMedium) }
                Text("Laat de nieuwe gebruiker de app openen en \"Lid worden\" kiezen. Scan dan de QR-code op diens scherm.", textAlign = TextAlign.Center)
                Button(onClick = scan, modifier = Modifier.fillMaxWidth()) { Text("QR-code scannen") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Hint("Doe dit alleen in persoon: wie je toelaat ziet alle gegevens, ook adressen en gezondheid.")
            }
        }
    }
}

/** "Wie is dit?": de persoon kiezen bij wie de nieuwe gebruiker hoort, of iemand van buiten. */
@Composable
private fun WhoIsThis(state: CommunityState, c: Invites.IdentityCode, personId: String?, onPick: (Person?) -> Unit) {
    var query by remember { mutableStateOf(c.name) }
    val start = personId?.let { state.people[it] }
    val hits = state.people.values
        .filter { it != start && (query.isBlank() || NameParser.matches(query, it.name)) }
        .sortedBy { it.name.lowercase() }.take(20)
    val already = state.members[c.memberId]?.takeIf { !it.isRevoked }
    Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Wie is ${c.name}?", style = MaterialTheme.typography.headlineSmall)
        if (already != null) Hint("${c.name} is al lid; je toont de uitnodiging opnieuw.")
        start?.let { PersonChoice(state, it, highlighted = true) { onPick(it) } }
        OutlinedTextField(query, { query = it }, label = { Text("Naam zoeken") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        hits.forEach { p -> PersonChoice(state, p) { onPick(p) } }
        if (hits.isEmpty() && start == null) Hint("Niemand gevonden met deze naam.")
        OutlinedButton(onClick = { onPick(null) }, modifier = Modifier.fillMaxWidth()) { Text("Iemand van buiten de gemeenschap") }
    }
}

/** Grote, aantikbare rij met naam, adres en huisgenoten; al gekoppelde personen zijn niet te kiezen. */
@Composable
fun PersonChoice(state: CommunityState, p: Person, highlighted: Boolean = false, onClick: () -> Unit) {
    val taken = p.linkedMember
    Card(
        Modifier.fillMaxWidth().alpha(if (taken != null) 0.5f else 1f).clickable(enabled = taken == null, onClick = onClick),
        colors = if (highlighted) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium)
            Text(p.address?.label ?: "Geen woonadres", style = MaterialTheme.typography.bodyMedium)
            housemates(state, p).takeIf { it.isNotEmpty() }?.let { Text("Woont met " + it.joinToString(", "), style = MaterialTheme.typography.bodyMedium) }
            if (taken != null) Hint("Al gekoppeld aan ${state.memberName(taken)}")
        }
    }
}

/** Namen van de andere bewoners op het woonadres van [p]. */
fun housemates(state: CommunityState, p: Person): List<String> =
    p.address?.let { state.addresses[it.key] }?.residents.orEmpty().filter { it != p.id }.mapNotNull { state.people[it]?.name }

private fun personHint(state: CommunityState, p: Person) = Invites.PersonHint(p.id, p.name, p.address?.label, housemates(state, p))
