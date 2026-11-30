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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.core.domain.CommunityLocation
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.map.AddressIndex
import org.disasterrelieveassistant.map.PlaceSearch
import org.disasterrelieveassistant.ui.Hint
import org.disasterrelieveassistant.ui.toRef
import java.util.Locale
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Kiest de locatie van de gemeenschap (spec community-identity): een plek (zie [PlacePicker]) plus de straal van het
 * kaartgebied. [onChange] krijgt null zolang er geen geldige locatie is.
 */
@Composable
fun CommunityLocationPicker(repo: Repository, initial: CommunityLocation?, onChange: (CommunityLocation?) -> Unit) {
    var chosen by remember { mutableStateOf(initial?.let { PlaceSearch.Place(it.label, it.lat, it.lon) }) }
    var radius by remember { mutableStateOf(initial?.radiusKm?.let { "%.0f".format(Locale.ROOT, it) } ?: "3") }

    fun publish() {
        val r = radius.toDoubleOrNull()?.coerceIn(0.5, 30.0) ?: 3.0
        onChange(chosen?.let { CommunityLocation(it.lat, it.lon, it.label, r) })
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Hint(tr("Deze plek wordt gebruikt voor het kaartgebied dat wordt gedownload en voor het weerbericht."))
        PlacePicker(repo, chosen) { chosen = it; publish() }
        OutlinedTextField(
            radius, { radius = it.filter { c -> c.isDigit() || c == '.' }; publish() },
            label = { Text(tr("Straal kaartgebied in km")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Kiest een plek: zoeken met internet, adresindex van het kaartpakket (als die er is), de huidige locatie of
 * coördinaten. [onChange] krijgt de gekozen plek.
 */
@Composable
fun PlacePicker(repo: Repository, initial: PlaceSearch.Place?, label: String = tr("Plaats of adres"), onChange: (PlaceSearch.Place) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PlaceSearch.Place>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var chosen by remember { mutableStateOf(initial) }

    val focus = LocalFocusManager.current
    val resultView = remember { BringIntoViewRequester() }
    var reveal by remember { mutableIntStateOf(0) }

    fun choose(p: PlaceSearch.Place) { chosen = p; results = emptyList(); onChange(p); reveal++ }

    fun useCurrent() {
        status = tr("Locatie bepalen…"); reveal++
        scope.launch {
            val loc = PlaceSearch.currentLocation(context)
            if (loc == null) { status = tr("Geen locatie gevonden. Staat locatie aan? Zoek anders een plaats."); reveal++ }
            else { status = null; choose(PlaceSearch.Place(tr("Huidige locatie"), loc.latitude, loc.longitude)) }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) useCurrent() else status = tr("Zonder locatietoestemming: zoek een plaats of vul coördinaten in.")
    }

    fun search() {
        // Toetsenbord weg, anders valt het resultaat eronder en lijkt het alsof er niets gebeurt.
        focus.clearFocus()
        val coords = parseCoordinates(query)
        if (coords != null) { choose(PlaceSearch.Place("%.5f, %.5f".format(Locale.ROOT, coords.first, coords.second), coords.first, coords.second)); return }
        status = tr("Zoeken…"); reveal++
        scope.launch {
            // Eerst de offline adresindex; zonder treffers (of zonder kaartpakket) Nominatim.
            val offline = withContext(Dispatchers.IO) { runCatching { AddressIndex.search(repo, query.trim(), 8) }.getOrDefault(emptyList()) }
                .map { it.toRef() }.map { PlaceSearch.Place(it.label, it.lat, it.lon) }
            if (offline.isNotEmpty()) { results = offline; status = null; reveal++; return@launch }
            PlaceSearch.search(Fixed.NOMINATIM_URL, query).fold(
                { results = it; status = if (it.isEmpty()) tr("Niets gevonden.") else null },
                { status = tr("Zoeken mislukt (internet nodig): %s", it.message) },
            )
            reveal++
        }
    }
    // Resultaat in beeld schuiven zodra het toetsenbord weg is.
    LaunchedEffect(reveal) {
        if (reveal > 0) { delay(250); resultView.bringIntoView() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            query, { query = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) search() }),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = ::search, enabled = query.isNotBlank()) { Text(tr("Zoeken")) }
            OutlinedButton(onClick = {
                focus.clearFocus()
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) useCurrent()
                else permission.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }) { Text(tr("Mijn locatie")) }
        }
        Hint(tr("Je kunt ook coördinaten invullen, bijv. 52.0856, 4.8834."))
        Column(Modifier.bringIntoViewRequester(resultView), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            status?.let { Hint(it) }
            results.forEach { p ->
                Text(p.label, Modifier.fillMaxWidth().clickable { choose(p) }.padding(vertical = 8.dp))
            }
            if (results.isNotEmpty()) Hint(tr("Adressen © OpenStreetMap-bijdragers (ODbL)"))
            chosen?.let { p ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(tr("Gekozen: %s", p.label))
                        Hint("%.5f, %.5f".format(Locale.ROOT, p.lat, p.lon))
                    }
                }
        }
        }
    }
}

fun parseCoordinates(s: String): Pair<Double, Double>? {
    val p = s.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }
    if (p.size != 2) return null
    val lat = p[0].toDoubleOrNull() ?: return null
    val lon = p[1].toDoubleOrNull() ?: return null
    return if (lat in -85.0..85.0 && lon in -180.0..180.0) lat to lon else null
}

/**
 * Hoofdkwartier kiezen (spec community-identity "Hoofdkwartier"): naam en plek. [onChange] krijgt null zolang er
 * geen plek gekozen is.
 */
@Composable
fun HeadquartersPicker(repo: Repository, initial: HeadquartersRef?, onChange: (HeadquartersRef?) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var place by remember { mutableStateOf(initial?.let { PlaceSearch.Place(it.label, it.lat, it.lon) }) }
    fun publish() { onChange(place?.let { HeadquartersRef(name.trim(), it.label, it.lat, it.lon) }) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            name, { name = it; publish() }, label = { Text(tr("Naam, bijv. Kerkgebouw De Hoeksteen")) }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        PlacePicker(repo, place, tr("Adres van het hoofdkwartier")) { place = it; publish() }
    }
}
