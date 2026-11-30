package org.disasterrelieveassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Eerste synchronisatie na toetreden (spec people "Zelfregistratie"): een laadbalk tot de events van de community
 * binnen zijn. Pas daarna vraagt de app "Wie ben jij?", zodat de gebruiker zichzelf in een volledige lijst kan vinden.
 * Daarna wacht het scherm op overzicht en adreslijst van de offline kaart ([Repository.mapWaitPending]). Het scherm
 * verdwijnt vanzelf zodra beide rond zijn.
 */
@Composable
fun InitialSyncScreen(repo: Repository, onSkip: () -> Unit) {
    val initialSync by repo.initialSyncPending.collectAsState()
    if (initialSync) EventsPhase(repo, onSkip) else MapPhase(repo, onSkip)
}

@Composable
private fun EventsPhase(repo: Repository, onSkip: () -> Unit) {
    val engine by DeploymentService.engine.collectAsState()
    val engineState = engine?.state?.collectAsState()?.value
    // De sessie die het meest te sturen heeft bepaalt de balk.
    val progress = engineState?.sessions?.map { it.progress }?.maxByOrNull { it.eventsExpected }
    val lastError = engineState?.history?.firstOrNull()?.error

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(tr("Gegevens ophalen"), style = MaterialTheme.typography.headlineSmall)
        Text(
            tr("Je bent toegelaten tot %s. Houd je telefoon bij die van wie je toeliet.", repo.pendingCommunityName ?: tr("de gemeenschap")),
            textAlign = TextAlign.Center,
        )
        val status = when {
            engineState == null -> tr("Delen met anderen aanzetten…")
            progress == null -> if (engineState.visiblePeers.isEmpty()) tr("Zoekt telefoons in de buurt…")
            else tr("Verbinden met een andere telefoon…")
            progress.eventsComplete -> tr("Gegevens verwerken…")
            progress.eventsExpected == 0 -> tr("Verbonden, gegevens vergelijken…")
            else -> tr("%s van %s gegevens ontvangen", progress.eventsReceived.coerceAtMost(progress.eventsExpected), progress.eventsExpected)
        }
        if (progress != null && progress.eventsExpected > 0 && !progress.eventsComplete) {
            LinearProgressIndicator(
                progress = { (progress.eventsReceived.toFloat() / progress.eventsExpected).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        Text(status, style = MaterialTheme.typography.titleMedium)
        if (progress == null && lastError != null) Hint(tr("Vorige poging mislukt: %s. De app probeert het opnieuw.", lastError))
        Hint(tr("Daarna komt de offline kaart binnen. Foto's komen later."))
        TextButton(onClick = onSkip) { Text(tr("Nu overslaan")) }
    }
}

/**
 * Wachten op de offline kaart: overzicht en adreslijst van de actieve pakketten. Zonder adreslijst kan een nieuwe
 * hulpverlener onderweg geen adres kiezen; de details (inzoomen) komen daarna vanzelf.
 */
@Composable
private fun MapPhase(repo: Repository, onSkip: () -> Unit) {
    val state by repo.state.collectAsState()
    val version by repo.blobVersion.collectAsState()
    // blobVersion telt alleen bij een complete blob; tussendoor elke 2 s de voortgang opnieuw tellen.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(2_000); tick++ } }
    val refs = state.activeMapPackages.flatMap { listOfNotNull(it.event.overview, it.event.addresses) }
    val total = refs.sumOf { it.chunks.size }
    val missing = remember(refs, version, tick) { refs.sumOf { repo.blobs.missingChunks(it).size } }
    LaunchedEffect(refs.isEmpty(), missing) { if (refs.isEmpty() || missing == 0) repo.finishMapWait() }

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(tr("Offline kaart ophalen"), style = MaterialTheme.typography.headlineSmall)
        Text(tr("Houd je telefoon nog even bij die van de ander."), textAlign = TextAlign.Center)
        if (total > 0) {
            LinearProgressIndicator(progress = { (total - missing).toFloat() / total }, modifier = Modifier.fillMaxWidth())
            Text(tr("%s%% binnen", 100 * (total - missing) / total), style = MaterialTheme.typography.titleMedium)
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        Notice(tr("Zonder offline kaart kun je onderweg geen adressen kiezen. De details om in te zoomen komen daarna vanzelf."))
        TextButton(onClick = { repo.finishMapWait(); onSkip() }) { Text(tr("Zonder kaart verder")) }
    }
}
