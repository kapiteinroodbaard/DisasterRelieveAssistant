package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.data.Repository

/**
 * "Wie ben jij?" (spec people "Zelfregistratie"): na het aanmaken van of toetreden tot een community zoekt de gebruiker
 * zichzelf op in de personenlijst. Staat hij er al in (door een ander ingevoerd), dan koppelt "Dit ben ik" en
 * controleert hij daarna zijn gegevens en status; anders voert hij zichzelf en zijn gezin in.
 */
@Composable
fun SelfSetupScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    var name by rememberSaveable { mutableStateOf(repo.profileName) }
    // Pas als gevraagd tellen als de gebruiker het scherm echt gezien en verlaten heeft.
    DisposableEffect(Unit) { onDispose { repo.settings.update { it.copy(selfSetupAsked = true) } } }
    val matches = state.people.values.filter { NameParser.matches(name, it.name) }.sortedBy { it.name }.take(10)
    // Zelfde familienaam maar niet de naam: misschien het eigen gezin, al door een ander ingevoerd.
    val family = NameParser.split(name).second
    val relatives = if (family.isBlank()) emptyList() else state.people.values
        .filter { it.familyName.equals(family, ignoreCase = true) && it !in matches && it.address != null }
        .distinctBy { it.address!!.key }.take(5)

    state.personOf(me)?.let { mine ->
        Column(Modifier.fillMaxSize()) {
            SubScreenBar("Wie ben jij?", nav::back)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Je bent gekoppeld aan ${mine.name}.")
                Button(onClick = { nav.replace(Screen.PersonDetail(mine.id)) }, modifier = Modifier.fillMaxWidth()) { Text("Gegevens en status bekijken") }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Wie ben jij?", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Zo weet de app wie je bent: je kunt zelf je status doorgeven en anderen zien dat je hulpverlener bent. " +
                    "Misschien heeft iemand jou en je gezin al ingevoerd; zoek daarom eerst op je naam.",
            )
            OutlinedTextField(name, { name = it }, label = { Text("Je naam") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (matches.isNotEmpty()) {
                SectionTitle("Ben jij dit?")
                matches.forEach { p ->
                    val other = p.linkedMember?.takeIf { it != me }
                    Card(Modifier.fillMaxWidth().clickable(enabled = other == null) {
                        repo.emit(MemberPersonLinked(me, p.id))
                        nav.replace(Screen.PersonDetail(p.id))
                    }) {
                        Column(Modifier.padding(12.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            Hint(
                                listOfNotNull(
                                    "Groep ${p.group}",
                                    p.address?.label ?: "geen woonadres",
                                    if (p.health != Health.UNKNOWN) Labels.health(p.health) else null,
                                ).joinToString(" · "),
                            )
                            if (other != null) Hint("Al gekoppeld aan hulpverlener ${state.memberName(other)}")
                            else Text("Dit ben ik", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Hint("Na \"Dit ben ik\" controleer je je gegevens, woonadres en status, en voeg je zo nodig gezinsleden toe op je adres.")
            } else if (name.isNotBlank()) {
                Hint(
                    if (state.people.isEmpty()) "Er staat nog niemand in de app. Voer jezelf en je gezin in."
                    else "Niemand gevonden met deze naam.",
                )
            }
            relatives.forEach { p ->
                OutlinedButton(onClick = { nav.replace(Screen.PersonNew(addressKey = p.address!!.key, self = true)) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Mezelf toevoegen bij familie ${p.familyName}, ${p.address!!.label}")
                }
            }
            Button(onClick = { nav.replace(Screen.PersonNew(self = true)) }, modifier = Modifier.fillMaxWidth()) {
                Text("Ik sta er niet in: mezelf en mijn gezin invoeren")
            }
            TextButton(onClick = nav::back) { Text("Later") }
            Hint("Je kunt dit later doen via Mensen.")
        }
    }
}
