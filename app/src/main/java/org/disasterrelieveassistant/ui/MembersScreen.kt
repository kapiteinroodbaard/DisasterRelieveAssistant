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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.Member
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.MemberRevoked
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.RoleChanged
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr

/** Ledenoverzicht (spec community-identity): nieuwe leden, uitnodigingstak, rollen en intrekken. */
@Composable
fun MembersScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val isAdmin = state.isAdmin(me)
    Scaffold(
        topBar = { SubScreenBar(tr("Hulpverleners (%s)", state.activeMembers.size), nav::back) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.go(Screen.Admit()) }, icon = { Icon(Icons.Default.PersonAdd, null) }, text = { Text(tr("Iemand toelaten")) })
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            if (isAdmin && state.admins.size == 1) {
                item {
                    Card(Modifier.padding(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            tr("Je bent de enige coordinator. Maak nog iemand coordinator: zonder coordinator kan niemand taken prioriteren of toegang afnemen."),
                            Modifier.padding(12.dp),
                        )
                    }
                }
            }
            if (isAdmin) {
                val recent = state.members.values.filter { it.invitedBy != null }.sortedByDescending { it.addedAt }.take(5)
                if (recent.isNotEmpty()) {
                    item { SectionTitle(tr("Nieuwe hulpverleners"), Modifier.padding(horizontal = 16.dp)) }
                    items(recent, key = { "new-" + it.id }) { m ->
                        ListItem(
                            headlineContent = { Text(m.name) },
                            supportingContent = { Text(tr("%s · uitgenodigd door %s", ago(m.addedAt.wall), state.memberName(m.invitedBy))) },
                            modifier = Modifier.clickable { nav.go(Screen.MemberDetail(m.id)) },
                        )
                    }
                    item { HorizontalDivider() }
                }
            }
            item { SectionTitle(tr("Alle hulpverleners"), Modifier.padding(horizontal = 16.dp)) }
            items(state.members.values.sortedWith(compareBy<Member> { it.isRevoked }.thenBy { it.name.lowercase() }), key = { it.id }) { m ->
                ListItem(
                    headlineContent = { Text(m.name + if (m.id == me) " (jij)" else "") },
                    supportingContent = {
                        Text(if (m.isRevoked) tr("Ingetrokken") else Labels.role(m.role), color = if (m.isRevoked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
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
    if (linking) PersonPickerDialog(state, tr("Koppel %s aan", m.name), onDismiss = { linking = false }) { p ->
        repo.emit(MemberPersonLinked(m.id, p.id)); linking = false
    }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(m.name, nav::back)
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
            InfoRow(tr("Rol"), if (m.isRevoked) tr("Ingetrokken") else Labels.role(m.role))
            InfoRow(tr("Toegelaten"), timeText(m.addedAt.wall))
            InfoRow(tr("Uitgenodigd door"), if (m.invitedBy == null) tr("– (oprichter)") else state.memberName(m.invitedBy))
            m.revokedAt?.let { InfoRow(tr("Ingetrokken"), tr("%s door %s", timeText(it.wall), state.memberName(m.revokedBy))) }

            SectionTitle(tr("Gemeenschapslid"))
            val person = state.personOf(m.id)
            if (person != null) {
                Text(person.name, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { nav.go(Screen.PersonDetail(person.id)) })
                if (isAdmin || m.id == me) TextButton(onClick = { repo.emit(MemberPersonLinked(m.id, null)) }) { Text(tr("Dit is iemand anders")) }
            } else {
                Hint(tr("Niet gekoppeld aan een persoon (bijvoorbeeld een vrijwilliger van buiten de gemeenschap)."))
                if (isAdmin && !m.isRevoked) OutlinedButton(onClick = { linking = true }) { Text(tr("Koppelen aan een persoon")) }
            }

            SectionTitle(tr("Uitnodigingstak"))
            InvitationTree(state, m.id, nav, 0)

            if (isAdmin && m.id != me && !m.isRevoked) {
                SectionTitle(tr("Beheer"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (m.role == Role.ADMIN) {
                        OutlinedButton(onClick = { repo.emit(RoleChanged(m.id, Role.RESCUER)) }) { Text(tr("Maak hulpverlener")) }
                    } else {
                        Button(onClick = { repo.emit(RoleChanged(m.id, Role.ADMIN)) }) { Text(tr("Maak coordinator")) }
                    }
                    OutlinedButton(onClick = { confirmRevoke = true }) { Text(tr("Toegang afnemen")) }
                }
                Hint(tr("Na intrekken worden nieuwe wijzigingen van dit lid niet meer geaccepteerd. Eerdere wijzigingen blijven zichtbaar. Leden die dit lid uitnodigde blijven lid; je kunt hen hierboven per persoon bekijken."))
            }
        }
    }
    if (confirmRevoke) {
        AlertDialog(
            onDismissRequest = { confirmRevoke = false },
            title = { Text(tr("%s intrekken?", m.name)) },
            text = { Text(tr("Dit kan niet ongedaan worden gemaakt.")) },
            confirmButton = { TextButton(onClick = { repo.emit(MemberRevoked(m.id)); confirmRevoke = false }) { Text(tr("Toegang afnemen")) } },
            dismissButton = { TextButton(onClick = { confirmRevoke = false }) { Text(tr("Annuleren")) } },
        )
    }
}

@Composable
private fun InvitationTree(state: CommunityState, memberId: String, nav: Nav, depth: Int) {
    val children = state.members.values.filter { it.invitedBy == memberId }.sortedBy { it.addedAt }
    if (children.isEmpty() && depth == 0) Hint(tr("Dit lid heeft niemand uitgenodigd."))
    children.forEach { c ->
        Text(
            "  ".repeat(depth) + "└ " + c.name + if (c.isRevoked) " (ingetrokken)" else "",
            Modifier.fillMaxWidth().clickable { nav.go(Screen.MemberDetail(c.id)) }.padding(vertical = 6.dp, horizontal = (depth * 12).dp),
        )
        if (depth < 6) InvitationTree(state, c.id, nav, depth + 1)
    }
}
