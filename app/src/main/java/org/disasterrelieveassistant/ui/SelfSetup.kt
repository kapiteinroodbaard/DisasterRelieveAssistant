package org.disasterrelieveassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr

/**
 * "Wie ben jij?" (spec people "Zelfregistratie"). Koos het toelatende lid een persoon, dan alleen de vraag
 * "Ben jij …?" (spec community-identity "Hulpverlener koppelen aan een persoon"); anders zoekt de gebruiker zijn naam
 * in grote rijen met adres en huisgenoten. Wie zich toch nieuw invoert terwijl er gelijkende namen zijn, bevestigt dat
 * eerst, zodat niemand dubbel in de app komt.
 */
@Composable
fun SelfSetupScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    var name by rememberSaveable { mutableStateOf(repo.profileName) }
    var hint by remember { mutableStateOf(repo.suggestedPerson) }
    var confirmNew by remember { mutableStateOf(false) }
    val feedback = LocalFeedback.current
    // Pas als gevraagd tellen als de gebruiker het scherm echt gezien en verlaten heeft.
    DisposableEffect(Unit) { onDispose { repo.settings.update { it.copy(selfSetupAsked = true) } } }

    // Na koppelen naar Nu, niet naar het persoonsscherm: daar vraagt de app meteen hoe het met je gaat.
    fun link(personId: String) {
        repo.linkSelf(personId)
        repo.suggestedPerson = null
        feedback.show(tr("✓ Je bent gekoppeld aan %s", state.people[personId]?.name ?: tr("jezelf")))
        nav.toTab(Tab.NOW)
    }

    state.personOf(me)?.let { mine ->
        Column(Modifier.fillMaxSize()) {
            SubScreenBar(tr("Wie ben jij?"), nav::back)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Je bent gekoppeld aan %s.", mine.name))
                Button(onClick = { nav.replace(Screen.PersonDetail(mine.id)) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Gegevens en status bekijken")) }
            }
        }
        return
    }

    // Voorstel van wie je toeliet: alleen bruikbaar als de persoon binnen is en nog niet aan een ander gekoppeld.
    val suggested = hint?.let { state.people[it.id] }?.takeIf { it.linkedMember == null }
    if (suggested != null) {
        Column(Modifier.fillMaxSize()) {
            SubScreenBar(tr("Wie ben jij?"), nav::back)
            Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(tr("Ben jij %s?", suggested.name), style = MaterialTheme.typography.headlineSmall)
                Notice(tr("Wie je toeliet, vond deze persoon in de lijst met mensen. Ben jij dit?"))
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(suggested.name, style = MaterialTheme.typography.titleLarge)
                        Text(suggested.address?.label ?: tr("Geen woonadres"), style = MaterialTheme.typography.bodyLarge)
                        housemates(state, suggested).takeIf { it.isNotEmpty() }?.let {
                            Text(tr("Woont met ") + it.joinToString(", "), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Button(onClick = { link(suggested.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(tr("Ja, dat ben ik"), style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(onClick = { repo.suggestedPerson = null; hint = null }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(tr("Nee"), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        return
    }

    val matches = state.people.values.filter { NameParser.matches(name, it.name) }.sortedBy { it.name }.take(10)
    // Zelfde familienaam maar niet de naam: misschien het eigen gezin, al door een ander ingevoerd.
    val family = NameParser.split(name).second
    val relatives = if (family.isBlank()) emptyList() else state.people.values
        // Niet het huis van een treffer: dan is "Ben jij dit?" de juiste keuze, niet "Ik hoor bij familie …".
        .filter { it.familyName.equals(family, ignoreCase = true) && it !in matches && it.address != null && matches.none { m -> m.address?.key == it.address!!.key } }
        .distinctBy { it.address!!.key }.take(5)

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Wie ben jij?"), nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (matches.isNotEmpty()) tr("Ben jij dit?") else tr("Zoek je naam"), style = MaterialTheme.typography.headlineSmall)
            Notice(
                when {
                    matches.size == 1 -> tr("We zochten \"%s\" in de lijst met mensen en vonden deze persoon. Ben jij dit? Tik dan op je naam.", name.trim())
                    matches.isNotEmpty() -> tr("We zochten \"%s\" in de lijst met mensen en vonden deze personen. Ben jij een van hen? Tik dan op je naam.", name.trim())
                    else -> tr("Zoek je naam in de lijst met mensen. Zo hoef je jezelf niet opnieuw in te voeren.")
                },
            )
            OutlinedTextField(name, { name = it }, label = { Text(tr("Zoeken in de lijst met mensen")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            matches.forEach { p -> PersonChoice(state, p) { link(p.id) } }
            if (matches.isEmpty() && name.isNotBlank()) {
                Hint(if (state.people.isEmpty()) tr("Er staat nog niemand in de app.") else tr("Niemand gevonden met deze naam."))
            }
            relatives.forEach { p ->
                OutlinedButton(onClick = { nav.replace(Screen.PersonNew(addressKey = p.address!!.key, self = true)) }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Ik hoor bij familie %s, %s", p.familyName, p.address!!.label))
                }
            }
            OutlinedButton(
                onClick = { if (matches.isNotEmpty() || relatives.isNotEmpty()) confirmNew = true else nav.replace(Screen.PersonNew(self = true)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("Ik sta er niet in: mezelf invoeren")) }
            TextButton(onClick = nav::back) { Text(tr("Later")) }
        }
    }
    if (confirmNew) {
        val similar = (matches.firstOrNull() ?: relatives.first()).name
        AlertDialog(
            onDismissRequest = { confirmNew = false },
            title = { Text(tr("Toch een nieuwe persoon?")) },
            text = { Text(tr("Er staat al een %s in de app. Ben jij dat niet? Dan maak je een nieuwe persoon.", similar)) },
            confirmButton = { TextButton(onClick = { confirmNew = false; nav.replace(Screen.PersonNew(self = true)) }) { Text(tr("Ja, nieuwe persoon")) } },
            dismissButton = { TextButton(onClick = { confirmNew = false }) { Text(tr("Terug")) } },
        )
    }
}
