package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.Member
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.MemberRevoked
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.RoleChanged
import org.disasterrelieveassistant.data.Invites
import org.disasterrelieveassistant.data.Repository

/** Ledenoverzicht (spec community-identity): nieuwe leden, uitnodigingstak, rollen en intrekken. */
@Composable
fun MembersScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val isAdmin = state.isAdmin(me)
    Scaffold(
        topBar = { SubScreenBar("Hulpverleners (${state.activeMembers.size})", nav::back) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.go(Screen.Admit) }, icon = { Icon(Icons.Default.PersonAdd, null) }, text = { Text("Hulpverlener toelaten") })
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            if (isAdmin && state.admins.size == 1) {
                item {
                    Card(Modifier.padding(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            "Je bent de enige beheerder. Wijs minstens één extra beheerder aan: zonder beheerder kan niemand taken prioriteren of leden intrekken.",
                            Modifier.padding(12.dp),
                        )
                    }
                }
            }
            if (isAdmin) {
                val recent = state.members.values.filter { it.invitedBy != null }.sortedByDescending { it.addedAt }.take(5)
                if (recent.isNotEmpty()) {
                    item { SectionTitle("Nieuwe hulpverleners", Modifier.padding(horizontal = 16.dp)) }
                    items(recent, key = { "new-" + it.id }) { m ->
                        ListItem(
                            headlineContent = { Text(m.name) },
                            supportingContent = { Text("${ago(m.addedAt.wall)} · uitgenodigd door ${state.memberName(m.invitedBy)}") },
                            modifier = Modifier.clickable { nav.go(Screen.MemberDetail(m.id)) },
                        )
                    }
                    item { HorizontalDivider() }
                }
            }
            item { SectionTitle("Alle hulpverleners", Modifier.padding(horizontal = 16.dp)) }
            items(state.members.values.sortedWith(compareBy<Member> { it.isRevoked }.thenBy { it.name.lowercase() }), key = { it.id }) { m ->
                ListItem(
                    headlineContent = { Text(m.name + if (m.id == me) " (jij)" else "") },
                    supportingContent = {
                        Text(if (m.isRevoked) "Ingetrokken" else Labels.role(m.role), color = if (m.isRevoked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    modifier = Modifier.clickable { nav.go(Screen.MemberDetail(m.id)) },
                )
            }
        }
    }
}

@Composable
fun MemberDetailScreen(repo: Repository, nav: Nav, memberId: String) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val m = state.members[memberId] ?: return
    val isAdmin = state.isAdmin(me)
    var confirmRevoke by remember { mutableStateOf(false) }
    var linking by remember { mutableStateOf(false) }
    if (linking) PersonPickerDialog(state, "Koppel ${m.name} aan", onDismiss = { linking = false }) { p ->
        repo.emit(MemberPersonLinked(m.id, p.id)); linking = false
    }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(m.name, nav::back)
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
            InfoRow("Rol", if (m.isRevoked) "Ingetrokken" else Labels.role(m.role))
            InfoRow("Toegelaten", timeText(m.addedAt.wall))
            InfoRow("Uitgenodigd door", if (m.invitedBy == null) "– (oprichter)" else state.memberName(m.invitedBy))
            m.revokedAt?.let { InfoRow("Ingetrokken", "${timeText(it.wall)} door ${state.memberName(m.revokedBy)}") }

            SectionTitle("Gemeenschapslid")
            val person = state.personOf(m.id)
            if (person != null) {
                Text(person.name, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { nav.go(Screen.PersonDetail(person.id)) })
                if (isAdmin || m.id == me) TextButton(onClick = { repo.emit(MemberPersonLinked(m.id, null)) }) { Text("Ontkoppelen") }
            } else {
                Hint("Niet gekoppeld aan een persoon (bijvoorbeeld een vrijwilliger van buiten de gemeenschap).")
                if (isAdmin && !m.isRevoked) OutlinedButton(onClick = { linking = true }) { Text("Koppelen aan een persoon") }
            }

            SectionTitle("Uitnodigingstak")
            InvitationTree(state, m.id, nav, 0)

            if (isAdmin && m.id != me && !m.isRevoked) {
                SectionTitle("Beheer")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (m.role == Role.ADMIN) {
                        OutlinedButton(onClick = { repo.emit(RoleChanged(m.id, Role.RESCUER)) }) { Text("Maak hulpverlener") }
                    } else {
                        Button(onClick = { repo.emit(RoleChanged(m.id, Role.ADMIN)) }) { Text("Maak beheerder") }
                    }
                    OutlinedButton(onClick = { confirmRevoke = true }) { Text("Intrekken") }
                }
                Hint("Na intrekken worden nieuwe wijzigingen van dit lid niet meer geaccepteerd. Eerdere wijzigingen blijven zichtbaar. Leden die dit lid uitnodigde blijven lid; je kunt hen hierboven per persoon bekijken.")
            }
        }
    }
    if (confirmRevoke) {
        AlertDialog(
            onDismissRequest = { confirmRevoke = false },
            title = { Text("${m.name} intrekken?") },
            text = { Text("Dit kan niet ongedaan worden gemaakt.") },
            confirmButton = { TextButton(onClick = { repo.emit(MemberRevoked(m.id)); confirmRevoke = false }) { Text("Intrekken") } },
            dismissButton = { TextButton(onClick = { confirmRevoke = false }) { Text("Annuleren") } },
        )
    }
}

@Composable
private fun InvitationTree(state: CommunityState, memberId: String, nav: Nav, depth: Int) {
    val children = state.members.values.filter { it.invitedBy == memberId }.sortedBy { it.addedAt }
    if (children.isEmpty() && depth == 0) Hint("Dit lid heeft niemand uitgenodigd.")
    children.forEach { c ->
        Text(
            "  ".repeat(depth) + "└ " + c.name + if (c.isRevoked) " (ingetrokken)" else "",
            Modifier.fillMaxWidth().clickable { nav.go(Screen.MemberDetail(c.id)) }.padding(vertical = 6.dp, horizontal = (depth * 12).dp),
        )
        if (depth < 6) InvitationTree(state, c.id, nav, depth + 1)
    }
}

/** Een lid laat een nieuwe gebruiker toe: diens QR scannen, bevestigen en de uitnodiging tonen. */
@Composable
fun AdmitScreen(repo: Repository, nav: Nav) {
    var candidate by remember { mutableStateOf<Invites.IdentityCode?>(null) }
    var joinCode by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val state by repo.state.collectAsState()
    val scan = rememberQrScanner("Scan de QR-code van de nieuwe gebruiker") { text ->
        val c = Invites.parseIdentity(text)
        if (c == null) error = "Dit is geen identiteits-QR van deze app" else { error = null; candidate = c }
    }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Hulpverlener toelaten", nav::back)
        Column(
            Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val code = joinCode
            if (code == null) {
                Text("Laat de nieuwe gebruiker de app openen en kiezen voor \"Lid worden\". Scan de QR-code op diens scherm. Doe dit alleen in persoon.", textAlign = TextAlign.Center)
                Button(onClick = scan, modifier = Modifier.fillMaxWidth()) { Text("QR-code scannen") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } else {
                Text("Laat ${candidate?.name} nu deze uitnodiging scannen:", textAlign = TextAlign.Center)
                QrCode(code, size = 320.dp)
                Hint("Daarna synchroniseren jullie toestellen automatisch als ze dicht bij elkaar zijn of op hetzelfde wifi-netwerk zitten.")
                Button(onClick = nav::back) { Text("Klaar") }
            }
        }
    }
    candidate?.takeIf { joinCode == null }?.let { c ->
        val already = state.members[c.memberId]
        AlertDialog(
            onDismissRequest = { candidate = null },
            title = { Text("${c.name} toelaten?") },
            text = {
                Text(
                    if (already != null && !already.isRevoked) "${c.name} is al lid. Je kunt de uitnodiging opnieuw tonen."
                    else "${c.name} wordt hulpverlener en krijgt toegang tot alle gegevens van de community, inclusief adressen en gezondheidsinformatie.",
                )
            },
            confirmButton = {
                TextButton(onClick = { joinCode = repo.admit(c) }) { Text("Toelaten") }
            },
            dismissButton = { TextButton(onClick = { candidate = null }) { Text("Annuleren") } },
        )
    }
}
