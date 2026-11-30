package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.Announcement
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.event.AnnouncementPosted
import org.disasterrelieveassistant.core.event.AnnouncementWithdrawn
import org.disasterrelieveassistant.data.Repository

/**
 * Mededelingen van de coordinator aan de hele gemeenschap (spec announcements): geldende bovenaan, daaronder
 * verlopen en ingetrokken. Een coordinator plaatst, trekt in en ziet wie de mededeling al heeft.
 */
@Composable
fun AnnouncementsScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val isAdmin = state.isAdmin(me)
    val now = rememberNow()
    var posting by remember { mutableStateOf(false) }
    val (active, past) = state.announcements.asReversed().partition { it.isActive(now) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Mededelingen", nav::back)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.announcements.isEmpty()) Hint("Nog geen mededelingen.", Modifier.padding(vertical = 8.dp))
            active.forEach { AnnouncementCard(repo, state, it, now, isAdmin) }
            if (past.isNotEmpty()) {
                SectionTitle("Eerder")
                past.forEach { AnnouncementCard(repo, state, it, now, isAdmin) }
            }
            VSpace(16.dp)
        }
        if (isAdmin) BottomActionBar { PrimaryAction("Mededeling aan iedereen", icon = Icons.Default.Campaign) { posting = true } }
    }
    if (posting) PostAnnouncementDialog(repo) { posting = false }
}

/** Een mededeling; voor een coordinator met ontvangst ("7 van 12 telefoons") en intrekken. */
@Composable
fun AnnouncementCard(
    repo: Repository, state: CommunityState, a: Announcement, now: Long, isAdmin: Boolean, onClick: (() -> Unit)? = null,
) {
    val feedback = LocalFeedback.current
    var dialog by remember { mutableStateOf<String?>(null) }
    val active = a.isActive(now)
    val members = state.activeMembers
    val have = members.filter { it.id in a.received }
    Card(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Campaign, null, tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text("Mededeling · ${state.memberName(a.by)} · ${ago(a.at.wall, now)}", style = MaterialTheme.typography.labelLarge)
            }
            Text(a.text, style = MaterialTheme.typography.bodyLarge, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            val validity = when {
                a.withdrawnAt != null -> "Ingetrokken door ${state.memberName(a.withdrawnBy)}"
                a.validUntil != null && !active -> "Verlopen om ${timeText(a.validUntil!!)}"
                a.validUntil != null -> "Geldig tot ${timeText(a.validUntil!!)}"
                else -> null
            }
            validity?.let { Hint(it) }
            if (isAdmin && onClick == null) {
                Text(
                    "Ontvangen door ${have.size} van ${members.size} telefoons",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.heightIn(min = 48.dp).clickable { dialog = "received" }.padding(vertical = 12.dp),
                )
                if (active) TextButton(onClick = { dialog = "withdraw" }) { Text("Intrekken") }
            }
        }
    }
    when (dialog) {
        "received" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Wie heeft de mededeling?") },
            text = {
                Column(Modifier.verticalScrollable(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Ontvangen (${have.size})", fontWeight = FontWeight.Bold)
                    have.forEach { Text(it.name) }
                    val missing = members.filter { it.id !in a.received }
                    VSpace(8.dp)
                    Text("Nog niet (${missing.size})", fontWeight = FontWeight.Bold)
                    if (missing.isEmpty()) Hint("Iedereen heeft hem.")
                    missing.forEach { Text(it.name) }
                    VSpace(8.dp)
                    Hint("Een telefoon krijgt de mededeling zodra hij gegevens uitwisselt met een telefoon die hem al heeft.")
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Sluiten") } },
        )
        "withdraw" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Mededeling intrekken?") },
            text = { Text("Hij verdwijnt bij iedereen van Nu, zodra hun telefoon gegevens uitwisselt. Hij blijft terug te lezen onder Eerder.") },
            confirmButton = {
                TextButton(onClick = {
                    feedback.pending("✓ Mededeling ingetrokken", listOf(AnnouncementWithdrawn(a.id))); dialog = null
                }) { Text("Intrekken") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Annuleren") } },
        )
    }
}

/** Keuzes voor "geldig": tot intrekken, of een aantal uur vanaf nu. */
private val VALIDITY_HOURS = listOf<Int?>(null, 1, 3, 6, 12, 24)

/** Mededeling plaatsen: tekst en hoe lang hij geldt. */
@Composable
fun PostAnnouncementDialog(repo: Repository, onDismiss: () -> Unit) {
    val feedback = LocalFeedback.current
    var text by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mededeling aan iedereen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Notice("Iedereen krijgt een melding, ook wie nu op pad is of later bijkomt. Gebruik het voor afspraken en veiligheid.")
                OutlinedTextField(text, { text = it }, label = { Text("Mededeling") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Text("Geldig", fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VALIDITY_HOURS.forEach { h ->
                        FilterChip(hours == h, { hours = h }, { Text(if (h == null) "Tot intrekken" else "$h uur") })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val until = hours?.let { System.currentTimeMillis() + it * 3_600_000L }
                    feedback.pending("✓ Mededeling geplaatst", listOf(AnnouncementPosted(newId(), text.trim(), until)))
                    onDismiss()
                },
                enabled = text.isNotBlank(),
            ) { Text("Plaatsen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuleren") } },
    )
}
