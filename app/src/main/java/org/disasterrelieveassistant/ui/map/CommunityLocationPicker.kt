package org.disasterrelieveassistant.ui.map

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import org.disasterrelieveassistant.core.domain.CommunityLocation
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.map.PlaceSearch
import org.disasterrelieveassistant.ui.Hint
import java.util.Locale

/**
 * Kiest de locatie van de gemeenschap (spec community-identity): plaats zoeken met internet, de huidige locatie
 * gebruiken of coördinaten invullen, plus de straal van het kaartgebied. [onChange] krijgt null zolang er geen
 * geldige locatie is.
 */
@Composable
fun CommunityLocationPicker(repo: Repository, initial: CommunityLocation?, onChange: (CommunityLocation?) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PlaceSearch.Place>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var chosen by remember { mutableStateOf(initial?.let { PlaceSearch.Place(it.label, it.lat, it.lon) }) }
    var radius by remember { mutableStateOf(initial?.radiusKm?.let { "%.0f".format(Locale.ROOT, it) } ?: "3") }

    fun publish() {
        val r = radius.toDoubleOrNull()?.coerceIn(0.5, 30.0) ?: 3.0
        onChange(chosen?.let { CommunityLocation(it.lat, it.lon, it.label, r) })
    }
    fun choose(p: PlaceSearch.Place) { chosen = p; results = emptyList(); publish() }

    fun useCurrent() {
        status = "Locatie bepalen…"
        scope.launch {
            val loc = PlaceSearch.currentLocation(context)
            if (loc == null) status = "Geen locatie gevonden. Staat locatie aan? Zoek anders een plaats."
            else { status = null; choose(PlaceSearch.Place("Huidige locatie", loc.latitude, loc.longitude)) }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) useCurrent() else status = "Zonder locatietoestemming: zoek een plaats of vul coördinaten in."
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Hint("Deze plek wordt gebruikt voor het kaartgebied dat wordt gedownload en voor het weerbericht.")
        OutlinedTextField(query, { query = it }, label = { Text("Plaats of adres") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val coords = parseCoordinates(query)
                if (coords != null) { choose(PlaceSearch.Place("%.5f, %.5f".format(Locale.ROOT, coords.first, coords.second), coords.first, coords.second)); return@Button }
                status = "Zoeken…"
                scope.launch {
                    PlaceSearch.search(repo.settings.value.nominatimUrl, query).fold(
                        { results = it; status = if (it.isEmpty()) "Niets gevonden." else null },
                        { status = "Zoeken mislukt (internet nodig): ${it.message}" },
                    )
                }
            }, enabled = query.isNotBlank()) { Text("Zoeken") }
            OutlinedButton(onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) useCurrent()
                else permission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }) { Text("Mijn locatie") }
        }
        Hint("Je kunt ook coördinaten invullen, bijv. 52.0856, 4.8834.")
        status?.let { Hint(it) }
        results.forEach { p ->
            Text(p.label, Modifier.fillMaxWidth().clickable { choose(p) }.padding(vertical = 8.dp))
        }
        chosen?.let { p ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Gekozen: ${p.label}")
                    Hint("%.5f, %.5f".format(Locale.ROOT, p.lat, p.lon))
                }
            }
        }
        OutlinedTextField(
            radius, { radius = it.filter { c -> c.isDigit() || c == '.' }; publish() },
            label = { Text("Straal kaartgebied in km") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
    }
}

fun parseCoordinates(s: String): Pair<Double, Double>? {
    val p = s.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }
    if (p.size != 2) return null
    val lat = p[0].toDoubleOrNull() ?: return null
    val lon = p[1].toDoubleOrNull() ?: return null
    return if (lat in -85.0..85.0 && lon in -180.0..180.0) lat to lon else null
}
