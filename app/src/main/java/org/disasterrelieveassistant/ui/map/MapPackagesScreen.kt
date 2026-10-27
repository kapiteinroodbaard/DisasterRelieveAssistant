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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.event.BBox
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.map.MapPackages
import org.disasterrelieveassistant.ui.Hint
import org.disasterrelieveassistant.ui.InfoRow
import org.disasterrelieveassistant.ui.Nav
import org.disasterrelieveassistant.ui.SectionTitle
import org.disasterrelieveassistant.ui.SubScreenBar
import org.disasterrelieveassistant.ui.timeText
import org.disasterrelieveassistant.ui.verticalScrollable
import kotlin.math.cos

/**
 * Kaartpakketten (spec offline-map): een gebied downloaden (met internet) en de status van de pakketten die via
 * synchronisatie binnenkomen.
 */
@Composable
fun MapPackagesScreen(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val dl by MapPackages.download.collectAsState()
    @Suppress("UNUSED_VARIABLE") val version by repo.blobVersion.collectAsState()
    var name by rememberSaveable { mutableStateOf("") }
    var center by rememberSaveable { mutableStateOf("") }
    var radiusKm by rememberSaveable { mutableStateOf("3") }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Kaartpakketten", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Op dit toestel")
            if (state.mapPackages.isEmpty()) Hint("Nog geen kaartpakketten in de community.")
            state.mapPackages.sortedByDescending { it.event.createdAt }.forEach { p ->
                val parts = listOfNotNull("overzicht" to p.event.overview, p.event.addresses?.let { "adressen" to it }, p.event.detail?.let { "details" to it })
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(p.event.name + if (p.superseded) " (vervangen door nieuwer pakket)" else "", style = MaterialTheme.typography.titleSmall)
                        Hint("${timeText(p.event.createdAt)} · ${p.event.source} · door ${state.memberName(p.publishedBy)}")
                        parts.forEach { (label, ref) ->
                            val missing = repo.blobs.missingChunks(ref).size
                            val pct = 100 * (ref.chunks.size - missing) / maxOf(1, ref.chunks.size)
                            InfoRow(label.replaceFirstChar { it.uppercase() }, if (missing == 0) "compleet (${ref.size / 1024} KB)" else "$pct% (${ref.size / 1024} KB)")
                        }
                    }
                }
            }

            SectionTitle("Gebied downloaden (internet nodig)")
            Hint("Doe dit vóór een ramp. Het pakket wordt daarna via wifi of Bluetooth met alle leden gedeeld.")
            OutlinedTextField(name, { name = it }, label = { Text("Naam, bijv. Woerden") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(center, { center = it }, label = { Text("Middelpunt: breedte, lengte (leeg = mijn locatie)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(radiusKm, { radiusKm = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Straal in km") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            val bbox = parseCenter(center) ?: repo.locations.all().firstOrNull { it.member == repo.me }?.let { it.lat to it.lon }
            val r = radiusKm.toDoubleOrNull()?.coerceIn(0.5, 30.0) ?: 3.0
            if (bbox == null) Hint("Geen locatie bekend: vul een middelpunt in (bijv. 52.0856, 4.8834).")
            Button(
                onClick = { bbox?.let { (lat, lon) -> MapPackages.startDownload(repo, name.ifBlank { "Gebied" }, square(lat, lon, r)) } },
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

private fun parseCenter(s: String): Pair<Double, Double>? {
    val p = s.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }
    if (p.size != 2) return null
    val lat = p[0].toDoubleOrNull() ?: return null
    val lon = p[1].toDoubleOrNull() ?: return null
    return if (lat in -85.0..85.0 && lon in -180.0..180.0) lat to lon else null
}

private fun square(lat: Double, lon: Double, km: Double): BBox {
    val dLat = km / 111.0
    val dLon = km / (111.0 * cos(Math.toRadians(lat)))
    return BBox(lat - dLat, lon - dLon, lat + dLat, lon + dLon)
}
