package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.event.CommunitySettings
import org.disasterrelieveassistant.core.weather.MeteoCountry
import org.disasterrelieveassistant.core.weather.MeteoRegions
import org.disasterrelieveassistant.core.i18n.tr

/** Het MeteoAlarm-land bij een plaatsnaam als "Woerden, Utrecht, Nederland" (Nominatim met accept-language=nl). */
fun MeteoRegions.guessCountry(label: String?): MeteoCountry? =
    label?.substringAfterLast(',')?.trim()?.let { last -> countries.firstOrNull { it.matches(last) } }

/**
 * Land en daarna waarschuwingsregio kiezen, uit de meegeleverde lijst (spec weather-info "Waarschuwingsregio"),
 * dus ook offline en als er nergens een waarschuwing geldt. [onPick] krijgt de instelling voor de hele gemeenschap.
 */
@Composable
fun WarningRegionDialog(regions: MeteoRegions, initialCountry: MeteoCountry?, onDismiss: () -> Unit, onPick: (CommunitySettings) -> Unit) {
    var country by remember { mutableStateOf(initialCountry) }
    var query by remember { mutableStateOf("") }
    val c = country
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (c == null) tr("Land voor weerswaarschuwingen") else tr("Waarschuwingsregio in %s", c.displayName)) },
        text = {
            Column {
                if (c != null && c.regions.isEmpty()) {
                    Text(tr("MeteoAlarm geeft in %s bij elke waarschuwing het gebied mee. De app koppelt waarschuwingen daarom op de locatie van de gemeenschap; een regio kiezen is niet nodig.", c.displayName))
                } else {
                    OutlinedTextField(query, { query = it }, label = { Text(tr("Zoeken")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val q = query.trim().lowercase()
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        if (c == null) {
                            items(regions.countries.filter { q.isEmpty() || it.displayName.lowercase().contains(q) }.sortedBy { it.displayName }, key = { it.iso }) { co ->
                                PickRow(co.displayName) { country = co; query = "" }
                            }
                            item {
                                HorizontalDivider()
                                PickRow(tr("Land buiten MeteoAlarm (Europa)")) { onPick(CommunitySettings(MeteoRegions.NO_COVERAGE, null, null)) }
                            }
                        } else {
                            items(c.regions.filter { q.isEmpty() || it.name.lowercase().contains(q) }, key = { it.code }) { r ->
                                PickRow(r.name) { onPick(CommunitySettings(c.feed, r.code, r.name)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (c != null && c.regions.isEmpty()) TextButton(onClick = { onPick(CommunitySettings(c.feed, null, null)) }) { Text(tr("Kiezen")) }
        },
        dismissButton = {
            if (c != null) TextButton(onClick = { country = null; query = "" }) { Text(tr("Ander land")) }
            else TextButton(onClick = onDismiss) { Text(tr("Annuleren")) }
        },
    )
}

@Composable
private fun PickRow(text: String, onClick: () -> Unit) {
    Text(text, Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp))
}

/** Korte omschrijving van een gekozen instelling, bijv. "Utrecht (Nederland)". */
fun MeteoRegions.describe(s: CommunitySettings): String = when (s.meteoAlarmCountry) {
    null -> tr("Niet gekozen")
    MeteoRegions.NO_COVERAGE -> tr("Buiten MeteoAlarm, geen waarschuwingen")
    else -> {
        val country = country(s.meteoAlarmCountry)?.displayName ?: s.meteoAlarmCountry!!
        s.meteoAlarmRegionName?.let { "$it ($country)" } ?: tr("%s, op de locatie van de gemeenschap", country)
    }
}
