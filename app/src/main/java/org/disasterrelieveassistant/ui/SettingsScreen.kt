package org.disasterrelieveassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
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
 * Instellingen per toestel (spec app-settings "Instellingen per toestel"): alleen weergave en locatie delen.
 * Technische waarden staan vast in [org.disasterrelieveassistant.data.Fixed]; gemeenschapsinstellingen op [CommunityScreen].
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
        }
    }
}
