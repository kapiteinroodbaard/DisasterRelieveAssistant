package org.disasterrelieveassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.data.ThemeMode

/**
 * Instellingen per toestel (spec app-settings "Instellingen per toestel"): weergave en uitleg. "Gemeenschap verlaten"
 * staat op [CommunityScreen]. Delen met anderen en locatie gaan samen aan en uit op Nu. Technische waarden staan vast in [org.disasterrelieveassistant.data.Fixed];
 * gemeenschapsinstellingen op [CommunityScreen].
 */
@Composable
fun SettingsScreen(repo: Repository, nav: Nav) {
    val s by repo.settings.flow.collectAsState()
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Instellingen", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Weergave", info = "Donker spaart batterij op OLED-schermen en verblindt minder 's nachts. De kaart wisselt mee.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.SYSTEM to "Zoals toestel", ThemeMode.LIGHT to "Licht", ThemeMode.DARK to "Donker").forEach { (mode, label) ->
                    FilterChip(s.theme == mode, onClick = { repo.settings.update { it.copy(theme = mode) } }, label = { Text(label) })
                }
            }

            SectionTitle("Uitleg", info = "Bij het eerste bezoek aan Nu, Taken en Mensen legt de app kort uit wat je daar kunt. Aanzetten toont de uitleg opnieuw.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Uitleg bij schermen tonen", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                // Opnieuw aanzetten wist wat al gezien is, zodat alle uitleg terugkomt.
                Switch(s.tutorialsOn, { on -> repo.settings.update { it.copy(tutorialsOn = on, tutorialsSeen = if (on) emptySet() else it.tutorialsSeen) } })
            }
        }
    }
}
