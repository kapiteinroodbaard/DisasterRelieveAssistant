package org.disasterrelieveassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.CommunityLocation
import org.disasterrelieveassistant.core.event.CommunitySettings
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.data.Invites
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.ui.map.CommunityLocationPicker
import org.disasterrelieveassistant.ui.map.HeadquartersPicker
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Eerste start (spec community-identity): naam invoeren → sleutelpaar; daarna een community aanmaken of lid worden
 * door de eigen identiteits-QR te laten scannen en vervolgens de uitnodiging van het lid te scannen.
 */
@Composable
fun OnboardingScreen(repo: Repository) {
    val identity by repo.identity.collectAsState()
    if (identity == null) NameStep(repo) else CommunityStep(repo)
}

@Composable
private fun NameStep(repo: Repository) {
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Rampenhulp", style = MaterialTheme.typography.headlineMedium)
        Text(tr("Samen een overzicht bijhouden tijdens een ramp, ook zonder internet."))
        Text(tr("Hoe heet je?"), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(name, { name = it }, label = { Text(tr("Je naam")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Hint(tr("Andere leden zien je naam."))
        Button(onClick = { repo.createIdentity(name) }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text(tr("Verder"))
        }
    }
}

@Composable
private fun CommunityStep(repo: Repository) {
    var mode by remember { mutableStateOf(0) } // 0 keuze, 1 aanmaken, 2 lid worden
    when (mode) {
        1 -> CreateCommunity(repo) { mode = 0 }
        2 -> JoinCommunity(repo) { mode = 0 }
        else -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(tr("Hallo %s", repo.profileName), style = MaterialTheme.typography.headlineSmall)
            Text(tr("Hoort je telefoon al bij een gemeenschap?"))
            Button(onClick = { mode = 2 }, modifier = Modifier.fillMaxWidth()) { Text(tr("Lid worden van een gemeenschap")) }
            Hint(tr("Iemand die al lid is laat je toe door jouw QR-code te scannen."))
            OutlinedButton(onClick = { mode = 1 }, modifier = Modifier.fillMaxWidth()) { Text(tr("Nieuwe gemeenschap aanmaken")) }
            Hint(tr("Je wordt dan coordinator."))
        }
    }
}

/**
 * Gemeenschap aanmaken als wizard met één vraag per stap (spec community-identity "Community aanmaken"):
 * naam, locatie, hoofdkwartier, weerswaarschuwingen, controle. Systeem-terug gaat één stap terug.
 */
@Composable
private fun CreateCommunity(repo: Repository, onBack: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(1) }
    var name by rememberSaveable { mutableStateOf("") }
    var location by remember { mutableStateOf<CommunityLocation?>(null) }
    var hasHq by remember { mutableStateOf<Boolean?>(null) }
    var hq by remember { mutableStateOf<HeadquartersRef?>(null) }
    var warnings by remember { mutableStateOf<CommunitySettings?>(null) }
    var picking by remember { mutableStateOf(false) }
    var missing by remember(step) { mutableStateOf<String?>(null) }
    BackHandler { if (step > 1) step-- else onBack() }

    fun next() {
        missing = when (step) {
            1 -> tr("Vul eerst een naam in.").takeIf { name.isBlank() }
            2 -> tr("Kies eerst waar de gemeenschap is.").takeIf { location == null }
            3 -> tr("Kies eerst de plek van het hoofdkwartier, of tik op Later.").takeIf { hasHq == true && hq == null }
            else -> null
        }
        if (missing == null) step++
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(tr("Stap %s van 5", step), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            when (step) {
                1 -> {
                    Text(tr("Hoe heet jullie gemeenschap?"), style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(name, { name = it }, label = { Text(tr("Naam, bijv. Gemeenschap Stadje")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                2 -> {
                    Text(tr("Waar is de gemeenschap?"), style = MaterialTheme.typography.headlineSmall)
                    CommunityLocationPicker(repo, location) { location = it }
                }
                3 -> {
                    Text(tr("Is er een hoofdkwartier?"), style = MaterialTheme.typography.headlineSmall)
                    Hint(tr("Een vaste plek waar de coordinatie zit, bijv. het kerkgebouw."))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(hasHq == true, { hasHq = true }, { Text(tr("Ja")) })
                        FilterChip(hasHq == false, { hasHq = false; hq = null }, { Text(tr("Nee, nog niet")) })
                    }
                    if (hasHq == true) HeadquartersPicker(repo, hq) { hq = it }
                }
                4 -> {
                    Text(tr("Weerswaarschuwingen"), style = MaterialTheme.typography.headlineSmall)
                    Hint(tr("Kies land en regio (bijv. provincie) waarvoor de app waarschuwt."))
                    warnings?.let { Text(repo.meteoRegions.describe(it), style = MaterialTheme.typography.bodyLarge) }
                    OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) { Text(if (warnings == null) tr("Land en regio kiezen") else tr("Wijzigen")) }
                }
                else -> {
                    Text(tr("Klopt dit?"), style = MaterialTheme.typography.headlineSmall)
                    Summary(tr("Naam"), name) { step = 1 }
                    Summary(tr("Locatie"), location?.label ?: "–") { step = 2 }
                    Summary(tr("Hoofdkwartier"), hq?.let { it.name.ifBlank { it.label } } ?: tr("Later")) { step = 3 }
                    Summary(tr("Weerswaarschuwingen"), warnings?.let { repo.meteoRegions.describe(it) } ?: tr("Later")) { step = 4 }
                    Hint(tr("Met internet haalt de app daarna de kaart en het weer op. Daarna vraagt hij wie jij en je gezin zijn."))
                }
            }
            missing?.let { Notice(it, NoticeKind.WARNING) }
        }
        BottomActionBar {
            if (step < 5) PrimaryAction(tr("Volgende")) { next() }
            else PrimaryAction(tr("Aanmaken")) { location?.let { repo.createCommunity(name, it, hq.takeIf { hasHq == true }, warnings) } }
            when (step) {
                3 -> if (hasHq != true) TextButton(onClick = { hasHq = false; hq = null; step++ }, modifier = Modifier.fillMaxWidth()) { Text(tr("Later")) }
                4 -> if (warnings == null) TextButton(onClick = { step++ }, modifier = Modifier.fillMaxWidth()) { Text(tr("Later")) }
                1 -> TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(tr("Terug")) }
                else -> Unit
            }
        }
    }
    if (picking) {
        WarningRegionDialog(
            repo.meteoRegions,
            warnings?.let { repo.meteoRegions.country(it.meteoAlarmCountry) } ?: repo.meteoRegions.guessCountry(location?.label),
            onDismiss = { picking = false },
        ) { warnings = it; picking = false }
    }
}

/** Regel in de controlestap met een knop om terug te gaan naar die stap. */
@Composable
private fun Summary(label: String, value: String, onChange: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
        TextButton(onClick = onChange) { Text(tr("Wijzigen")) }
    }
}

@Composable
private fun JoinCommunity(repo: Repository, onBack: () -> Unit) {
    val me = repo.identity.collectAsState().value ?: return
    var error by remember { mutableStateOf<String?>(null) }
    val scan = rememberQrScanner(tr("Scan de uitnodiging op het toestel van het lid")) { text ->
        val code = Invites.parseJoin(text)
        error = if (code == null) tr("Dit is geen uitnodigings-QR") else repo.join(code).exceptionOrNull()?.message
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(tr("Lid worden"), style = MaterialTheme.typography.headlineSmall)
        Text(tr("1. Laat iemand die al lid is deze code scannen (Mensen → Persoon → Iemand toelaten tot de app)."), textAlign = TextAlign.Center)
        QrCode(Invites.identityCode(me.id, repo.profileName))
        Text(repo.profileName, style = MaterialTheme.typography.titleMedium)
        Text(tr("2. Op die telefoon verschijnt een uitnodiging. Scan die:"), textAlign = TextAlign.Center)
        Button(onClick = scan, modifier = Modifier.fillMaxWidth()) { Text(tr("Uitnodiging scannen")) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = onBack) { Text(tr("Terug")) }
    }
}
