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
        Text("Deze app helpt jullie gemeenschap tijdens een ramp om zonder internet een gedeeld beeld op te bouwen.")
        Text("Hoe heet je?", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(name, { name = it }, label = { Text("Je naam") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Hint("Je naam is zichtbaar voor andere leden. De app maakt een unieke, versleutelde identiteit voor dit toestel.")
        Button(onClick = { repo.createIdentity(name) }, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
            Text("Verder")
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
            Text("Hallo ${repo.profileName}", style = MaterialTheme.typography.headlineSmall)
            Text("Hoort je toestel al bij een community?")
            Button(onClick = { mode = 2 }, modifier = Modifier.fillMaxWidth()) { Text("Lid worden van een community") }
            Hint("Een lid laat je toe door jouw QR-code te scannen.")
            OutlinedButton(onClick = { mode = 1 }, modifier = Modifier.fillMaxWidth()) { Text("Nieuwe community aanmaken") }
            Hint("Je wordt dan automatisch beheerder (coordinator).")
        }
    }
}

@Composable
private fun CreateCommunity(repo: Repository, onBack: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf<CommunityLocation?>(null) }
    var hasHq by remember { mutableStateOf<Boolean?>(null) }
    var hq by remember { mutableStateOf<HeadquartersRef?>(null) }
    var warnings by remember { mutableStateOf<CommunitySettings?>(null) }
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Community aanmaken", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(name, { name = it }, label = { Text("Naam, bijv. Gemeenschap Stadje") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Waar is de gemeenschap?", style = MaterialTheme.typography.titleMedium)
        CommunityLocationPicker(repo, null) { location = it }
        Text("Is er een hoofdkwartier?", style = MaterialTheme.typography.titleMedium)
        Hint("Een vaste plek waar de coordinatie zit en mensen zich kunnen melden, bijv. het kerkgebouw. Het krijgt een duidelijk icoon op de kaart.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(hasHq == true, { hasHq = true }, { Text("Ja") })
            FilterChip(hasHq == false, { hasHq = false; hq = null }, { Text("Nee, nog niet") })
        }
        if (hasHq == true) HeadquartersPicker(repo, null) { hq = it }
        Text("Weerswaarschuwingen", style = MaterialTheme.typography.titleMedium)
        Hint("Kies land en regio (bijv. provincie) waarvoor de app weerswaarschuwingen toont en meldt. Dit kan ook later op het weerscherm.")
        warnings?.let { Text(repo.meteoRegions.describe(it)) }
        OutlinedButton(onClick = { picking = true }) { Text(if (warnings == null) "Land en regio kiezen" else "Wijzigen") }
        Button(
            onClick = { location?.let { repo.createCommunity(name, it, hq.takeIf { hasHq == true }, warnings) } },
            enabled = name.isNotBlank() && location != null && hasHq != null && (hasHq == false || hq != null),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Aanmaken") }
        Hint("Met internet worden daarna meteen de kaart van het gebied en het weerbericht opgehaald. Daarna vraagt de app wie jij en je gezin zijn.")
        TextButton(onClick = onBack) { Text("Terug") }
    }
    if (picking) {
        WarningRegionDialog(
            repo.meteoRegions,
            warnings?.let { repo.meteoRegions.country(it.meteoAlarmCountry) } ?: repo.meteoRegions.guessCountry(location?.label),
            onDismiss = { picking = false },
        ) { warnings = it; picking = false }
    }
}

@Composable
private fun JoinCommunity(repo: Repository, onBack: () -> Unit) {
    val me = repo.identity.collectAsState().value ?: return
    var error by remember { mutableStateOf<String?>(null) }
    val scan = rememberQrScanner("Scan de uitnodiging op het toestel van het lid") { text ->
        val code = Invites.parseJoin(text)
        error = if (code == null) "Dit is geen uitnodigings-QR" else repo.join(code).exceptionOrNull()?.message
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Lid worden", style = MaterialTheme.typography.headlineSmall)
        Text("1. Laat een lid deze code scannen (Meer → Hulpverleners → Hulpverlener toelaten).", textAlign = TextAlign.Center)
        QrCode(Invites.identityCode(me.id, repo.profileName))
        Text(repo.profileName, style = MaterialTheme.typography.titleMedium)
        Text("2. Het lid toont daarna een uitnodiging. Scan die:", textAlign = TextAlign.Center)
        Button(onClick = scan, modifier = Modifier.fillMaxWidth()) { Text("Uitnodiging scannen") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = onBack) { Text("Terug") }
    }
}
