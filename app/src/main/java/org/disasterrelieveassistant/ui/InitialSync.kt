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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService

/**
 * Eerste synchronisatie na toetreden (spec people "Zelfregistratie"): een laadbalk tot de events van de community
 * binnen zijn. Pas daarna vraagt de app "Wie ben jij?", zodat de gebruiker zichzelf in een volledige lijst kan vinden.
 * Het scherm verdwijnt vanzelf zodra [Repository.initialSyncPending] onwaar wordt.
 */
@Composable
fun InitialSyncScreen(repo: Repository, onSkip: () -> Unit) {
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
        Text("Gegevens ophalen", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Je bent toegelaten tot ${repo.pendingCommunityName ?: "de community"}. Je toestel haalt nu de personen, " +
                "adressen en taken op bij een ander toestel. Houd het toestel van wie je uitnodigde in de buurt.",
            textAlign = TextAlign.Center,
        )
        val status = when {
            engineState == null -> "Inzet starten…"
            progress == null -> if (engineState.visiblePeers.isEmpty()) "Zoekt naar andere toestellen…"
            else "Verbinden met een ander toestel…"
            progress.eventsComplete -> "Gegevens verwerken…"
            progress.eventsExpected == 0 -> "Verbonden, gegevens vergelijken…"
            else -> "${progress.eventsReceived.coerceAtMost(progress.eventsExpected)} van ${progress.eventsExpected} gegevens ontvangen"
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
        if (progress == null && lastError != null) Hint("Vorige poging mislukt: $lastError. De app probeert het opnieuw.")
        Hint("Daarna vraagt de app wie jij bent. Foto's en kaarten komen later op de achtergrond binnen.")
        TextButton(onClick = onSkip) { Text("Nu overslaan") }
        Hint("Sla je over, dan vraagt de app pas wie je bent zodra de synchronisatie gelukt is.")
    }
}
