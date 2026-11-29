package org.disasterrelieveassistant.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.data.ThemeMode

/**
 * Instellingen per toestel (spec app-settings "Instellingen per toestel"): weergave, locatie delen en onderaan de
 * gevarenzone met "Gemeenschap verlaten". Technische waarden staan vast in [org.disasterrelieveassistant.data.Fixed];
 * gemeenschapsinstellingen op [CommunityScreen].
 */
@Composable
fun SettingsScreen(repo: Repository, nav: Nav) {
    val s by repo.settings.flow.collectAsState()
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Instellingen", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Weergave")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.SYSTEM to "Zoals toestel", ThemeMode.LIGHT to "Licht", ThemeMode.DARK to "Donker").forEach { (mode, label) ->
                    FilterChip(s.theme == mode, onClick = { repo.settings.update { it.copy(theme = mode) } }, label = { Text(label) })
                }
            }
            Hint("Donker spaart batterij op OLED-schermen en verblindt minder 's nachts. De kaart wisselt mee.")

            SectionTitle("Locatie")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Mijn locatie delen", Modifier.weight(1f))
                Switch(!s.locationPaused, { on -> repo.settings.update { it.copy(locationPaused = !on) } })
            }
            Hint(if (s.locationPaused) "Anderen zien je laatste positie grijs." else "Anderen zien op de kaart waar je bent.")

            LeaveZone(repo)
        }
    }
}

/** Gevarenzone voor elk lid: de gemeenschap verlaten en alles van dit toestel wissen (spec community-identity). */
@Composable
private fun LeaveZone(repo: Repository) {
    var confirm by remember { mutableStateOf(false) }
    val error = MaterialTheme.colorScheme.error
    SectionTitle("Gevarenzone")
    Card(
        Modifier.fillMaxWidth().border(1.dp, error, MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Gemeenschap verlaten", style = MaterialTheme.typography.titleMedium, color = error)
            Text(
                "Alles van de gemeenschap verdwijnt van deze telefoon: mensen, taken, foto's, offline kaarten en je sleutels. " +
                    "Wat anderen al hebben, blijft bij hen staan.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onClick = { confirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = error, contentColor = MaterialTheme.colorScheme.onError),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Gemeenschap verlaten") }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Gemeenschap verlaten?") },
        text = {
            Text(
                "Alles van de app op deze telefoon wordt gewist. Dit kan niet ongedaan worden gemaakt. De app sluit; open hem " +
                    "daarna opnieuw om een gemeenschap te maken of toe te treden.",
            )
        },
        confirmButton = { TextButton(onClick = { confirm = false; repo.leaveCommunity() }) { Text("Verlaten", color = error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annuleren") } },
    )
}
