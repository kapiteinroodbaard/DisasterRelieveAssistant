package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.BuildConfig
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.core.i18n.tr

const val SOURCE_URL = "https://github.com/kapiteinroodbaard/DisasterRelieveAssistant"

/** Over de app: versie (om bij hulp of het delen van de app te kunnen vergelijken), licentie, broncode en databronnen. */
@Composable
fun AboutScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Over Rampenhulp"), nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Rampenhulp", style = MaterialTheme.typography.titleLarge)
                    Text(tr("Versie %s", BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium)
                    Hint(tr("Build %s", BuildConfig.VERSION_CODE) + if (BuildConfig.DEBUG) tr(" · debug") else "")
                }
            }
            Text(tr("Een gedeeld beeld bij een ramp, zonder internet, stroomnet of server: toestellen synchroniseren onderling via wifi, Wi-Fi Aware en Bluetooth."))
            Hint(tr("Werken twee toestellen niet goed samen? Vergelijk dan eerst de versies en deel zo nodig de nieuwste via Meer → App delen."))

            SectionTitle(tr("Dit toestel"))
            InfoRow(tr("Mijn naam"), repo.profileName.ifBlank { tr("nog niet ingesteld") })
            state.name?.let { InfoRow(tr("Gemeenschap"), it) }

            SectionTitle(tr("Licentie"))
            Text(tr("Vrije software onder de GNU General Public License, versie 3 of later (GPL-3.0-or-later). Zonder reclame, tracking of propriëtaire onderdelen."))
            SectionTitle(tr("Broncode en problemen melden"))
            val uri = LocalUriHandler.current
            listOf(SOURCE_URL, "$SOURCE_URL/issues").forEach { url ->
                Text(
                    url, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.heightIn(min = 48.dp).clickable { runCatching { uri.openUri(url) } }.wrapContentHeight(Alignment.CenterVertically),
                )
            }
            Hint(tr("Werkt alleen met internet."))

            SectionTitle(tr("Databronnen"))
            Text(tr("Kaart: © OpenStreetMap-bijdragers, via Protomaps. Adressen: OpenStreetMap via Overpass; plaatsen zoeken via Nominatim. Kaart en adreslijst vallen onder de Open Database License (ODbL)."))
            LinkText(tr("© OpenStreetMap-bijdragers – licentie"), Fixed.OSM_COPYRIGHT_URL)
            Text(tr("Weer: Open-Meteo, CC BY 4.0. Waarschuwingen en regio's: MeteoAlarm (EUMETNET-leden), CC BY 4.0."))
            LinkText(tr("Weerdata door Open-Meteo.com"), Fixed.OPEN_METEO_SITE_URL)
            LinkText(tr("MeteoAlarm"), Fixed.METEOALARM_SITE_URL)
            Text(tr("Lettertypen: Noto Sans (SIL OFL 1.1); kaarticonen en -stijl: Protomaps (MIT, BSD-3-Clause)."))
        }
    }
}
