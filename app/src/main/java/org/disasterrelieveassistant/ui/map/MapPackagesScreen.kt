package org.disasterrelieveassistant.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.disasterrelieveassistant.core.domain.CommunityLocation
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.map.MapPackages
import org.disasterrelieveassistant.ui.Hint
import org.disasterrelieveassistant.ui.InfoRow
import org.disasterrelieveassistant.ui.Nav
import org.disasterrelieveassistant.ui.SectionTitle
import org.disasterrelieveassistant.ui.SubScreenBar
import org.disasterrelieveassistant.ui.timeText
import org.disasterrelieveassistant.ui.verticalScrollable
import java.util.Locale

/**
 * Kaartpakketten (spec offline-map): een gebied downloaden (met internet) en de status van de pakketten die via
 * synchronisatie binnenkomen.
 */
@Composable
fun MapPackagesScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val dl by MapPackages.download.collectAsState()
    val version by repo.blobVersion.collectAsState()
    // blobVersion telt alleen bij een complete blob; zolang een actief pakket onvolledig is elke 2 s opnieuw tellen.
    var tick by remember { mutableIntStateOf(0) }
    val missing = remember(state.mapPackages, version, tick) {
        state.mapPackages.flatMap { it.blobs }.associate { it.hash to repo.blobs.missingChunks(it).size }
    }
    val receiving = state.mapPackages.any { p -> !p.superseded && p.blobs.any { (missing[it.hash] ?: 0) > 0 } }
    LaunchedEffect(receiving) {
        while (receiving) {
            delay(2_000)
            tick++
        }
    }
    val home = state.settings.location
    val isAdmin = repo.me?.let { state.isAdmin(it) } == true
    var name by rememberSaveable { mutableStateOf(home?.label?.substringBefore(',') ?: "") }
    var center by rememberSaveable { mutableStateOf(home?.let { "%.5f, %.5f".format(Locale.ROOT, it.lat, it.lon) } ?: "") }
    var radiusKm by rememberSaveable { mutableStateOf(home?.radiusKm?.let { "%.0f".format(Locale.ROOT, it) } ?: "3") }
    var editLocation by rememberSaveable { mutableStateOf(false) }
    var newLocation by remember { mutableStateOf<CommunityLocation?>(null) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Offline kaarten", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Op dit toestel")
            if (state.mapPackages.isEmpty()) Hint("Nog geen offline kaarten in de gemeenschap.")
            state.mapPackages.sortedByDescending { it.event.createdAt }.forEach { p ->
                val parts = listOfNotNull("overzicht" to p.event.overview, p.event.addresses?.let { "adressen" to it }, p.event.detail?.let { "details" to it })
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(p.event.name + if (p.superseded) " (vervangen door nieuwer pakket)" else "", style = MaterialTheme.typography.titleSmall)
                        Hint("${timeText(p.event.createdAt)} · ${p.event.source} · door ${state.memberName(p.publishedBy)}")
                        parts.forEach { (label, ref) ->
                            val left = missing[ref.hash] ?: 0
                            val pct = 100 * (ref.chunks.size - left) / maxOf(1, ref.chunks.size)
                            InfoRow(label.replaceFirstChar { it.uppercase() }, if (left == 0) "compleet (${ref.size / 1024} KB)" else "$pct% (${ref.size / 1024} KB)")
                        }
                    }
                }
            }

            SectionTitle("Locatie van de gemeenschap")
            Text(home?.let { "${it.label} (straal ${"%.0f".format(Locale.ROOT, it.radiusKm)} km)" } ?: "Nog niet ingesteld.")
            if (isAdmin) {
                if (!editLocation) OutlinedButton(onClick = { editLocation = true }) { Text("Locatie wijzigen") }
                else {
                    CommunityLocationPicker(repo, home) { newLocation = it }
                    Button(
                        onClick = { newLocation?.let { repo.setCommunityLocation(it) }; editLocation = false },
                        enabled = newLocation != null && !dl.running,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Opslaan en kaart + weer ophalen") }
                }
            }

            SectionTitle("Gebied downloaden (internet nodig)")
            Hint("Doe dit vóór een ramp. Het pakket wordt daarna via wifi of Bluetooth met alle leden gedeeld.")
            OutlinedTextField(name, { name = it }, label = { Text("Naam, bijv. Woerden") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(center, { center = it }, label = { Text("Middelpunt: breedte, lengte (leeg = mijn locatie)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(radiusKm, { radiusKm = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Straal in km") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val bbox = parseCoordinates(center) ?: repo.locations.all().firstOrNull { it.member == repo.me }?.let { it.lat to it.lon }
            val r = radiusKm.toDoubleOrNull()?.coerceIn(0.5, 30.0) ?: 3.0
            if (bbox == null) Hint("Geen locatie bekend: vul een middelpunt in (bijv. 52.0856, 4.8834).")
            Button(
                onClick = { bbox?.let { (lat, lon) -> MapPackages.startDownload(repo, name.ifBlank { "Gebied" }, MapPackages.square(lat, lon, r)) } },
                enabled = bbox != null && !dl.running,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Downloaden") }
            if (dl.running) {
                Text(dl.step)
                val frac = if (dl.tilesTotal > 0) (dl.tilesDone.toFloat() / dl.tilesTotal).coerceIn(0f, 1f) else 0f
                if (dl.tilesTotal > 0) LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
                Hint("${dl.bytes / 1024} KB opgehaald")
            }
            dl.error?.let { Text("Mislukt: $it", color = MaterialTheme.colorScheme.error) }
            dl.finished?.let { Text(it) }
            Hint("Kaartdata © OpenStreetMap-bijdragers (ODbL), via Protomaps. Adressen via de Overpass API.")
        }
    }
}
