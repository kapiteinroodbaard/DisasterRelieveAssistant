package org.disasterrelieveassistant.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.disasterrelieveassistant.data.Invites
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService
import org.disasterrelieveassistant.sync.engine.EngineState
import org.disasterrelieveassistant.sync.engine.SyncEngine
import org.disasterrelieveassistant.sync.net.SecureChannel
import org.disasterrelieveassistant.sync.net.StreamConnection
import org.disasterrelieveassistant.transport.LanTransport
import java.net.InetSocketAddress
import java.net.Socket

/** Synchronisatiestatus (spec peer-sync "Synchronisatiestatus zichtbaar") en handmatig verbinden via QR. */
@SuppressLint("BatteryLife")
@Composable
fun SyncScreen(repo: Repository, nav: Nav, requestPermissions: () -> Unit) {
    val context = LocalContext.current
    val engine by DeploymentService.engine.collectAsState()
    val running by DeploymentService.running.collectAsState()
    val lan by DeploymentService.lan.collectAsState()
    val es = engine?.state?.collectAsState()?.value ?: EngineState()
    val state by repo.state.collectAsState()
    val settings by repo.settings.flow.collectAsState()
    val scope = rememberCoroutineScope()
    var testResult by remember { mutableStateOf<String?>(null) }
    var showQr by remember { mutableStateOf(false) }
    val scan = rememberQrScanner("Scan de netwerk-QR van een ander toestel") { text ->
        val code = Invites.parseNetwork(text)
        if (code == null) { testResult = "Dit is geen netwerk-QR"; return@rememberQrScanner }
        lan?.addManualPeer(code.host, code.port)
        testResult = "Verbinding testen met ${code.host}…"
        scope.launch { testResult = testConnection(repo, code.host, code.port) }
    }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Synchronisatie", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (settings.syncPaused) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Synchronisatie is gepauzeerd. Je wijzigingen worden verstuurd zodra je hervat.", Modifier.weight(1f))
                        Button(onClick = { repo.settings.update { it.copy(syncPaused = false) } }) { Text("Hervatten") }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (running) "Inzet actief" else "Inzet gestopt", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (!settings.syncPaused && engine != null) OutlinedButton(onClick = { repo.settings.update { it.copy(syncPaused = true) } }) { Text("Pauzeren") }
                if (running) OutlinedButton(onClick = { DeploymentService.Control(context).stop() }) { Text("Stoppen") }
                else Button(onClick = requestPermissions) { Text("Starten") }
            }
            Hint("Tijdens een actieve inzet synchroniseert de app ook met vergrendeld scherm en deelt hij je locatie.")
            InfoRow("Laatste sync", es.lastSuccess?.let { "${ago(it.at)} met ${state.memberName(it.peerId)} (${it.kind.label})" } ?: "nog niet")
            InfoRow("Verbindingen", "${es.sessions.size} open · maximum ${es.maxConnections}" + when {
                settings.syncPaused -> " · gepauzeerd"
                es.discovering -> " · zoekt"
                else -> " · zoekt niet (maximum bereikt)"
            })
            InfoRow("Events", "${repo.events.count()} in het logboek")

            SectionTitle("Lopende overdrachten")
            if (es.sessions.isEmpty()) Hint("Geen.")
            es.sessions.forEach { s ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text("${state.memberName(s.peerId)} · ${s.kind.label} · ${if (s.outgoing) "uitgaand" else "inkomend"}")
                        val p = s.progress
                        Hint("Events: ${p.eventsReceived} ontvangen, ${p.eventsSent} verstuurd · delen: ${p.chunksReceived} ontvangen, ${p.chunksSent} verstuurd")
                        if (p.currentBlob != null && p.blobChunksMissing > 0) {
                            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                            Hint("Bestand: nog ${p.blobChunksMissing} delen")
                        }
                    }
                }
            }

            SectionTitle("Toestellen in de buurt")
            if (es.visiblePeers.isEmpty()) Hint("Geen gevonden.")
            es.visiblePeers.forEach { a ->
                val member = state.members.values.firstOrNull { SyncEngine.nodeTagOf(it.id) == a.nodeTag }
                Text("${member?.name ?: a.address} · ${a.kind.label}" + if (a.digest == engine?.digest()) " · gelijk" else " · verschilt")
            }

            SectionTitle("Geschiedenis")
            es.history.take(15).forEach { r ->
                Text(
                    "${timeText(r.at)} · ${state.memberName(r.peerId)} · ${r.kind.label}: " +
                        (r.error?.let { "mislukt ($it)" } ?: "${r.progress.eventsReceived} in / ${r.progress.eventsSent} uit"),
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Handmatig verbinden (wifi)")
            Hint("Vinden toestellen op hetzelfde wifi-netwerk elkaar niet? Toon je netwerk-QR en laat de ander die scannen.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showQr = !showQr }) { Text(if (showQr) "QR verbergen" else "Mijn netwerk-QR") }
                Button(onClick = scan) { Text("QR scannen") }
            }
            if (showQr) {
                val addr = LanTransport.localAddresses().firstOrNull()
                val port = lan?.port ?: 0
                if (addr == null || port == 0) Hint("Geen wifi-adres gevonden. Is de inzet gestart en ben je met een wifi-netwerk verbonden?")
                else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    QrCode(Invites.networkCode(addr, port))
                    Text("$addr:$port")
                }
            }
            testResult?.let { Text(it) }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            val pm = context.getSystemService(PowerManager::class.java)
            if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                Hint("Batterijbesparing kan synchronisatie op de achtergrond stoppen.")
                OutlinedButton(onClick = {
                    context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName)))
                }) { Text("Batterijbesparing uitzetten voor deze app") }
            }
            OutlinedButton(onClick = { nav.go(Screen.Help) }) { Text("Checklist router") }
        }
    }
}

/** "Test verbinding": TCP plus handshake met de opgegeven peer. */
private suspend fun testConnection(repo: Repository, host: String, port: Int): String = withContext(Dispatchers.IO) {
    val identity = repo.identity.value ?: return@withContext "Geen identiteit"
    val creds = repo.credentials.value ?: return@withContext "Geen community"
    runCatching {
        withTimeout(15_000) {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), 5_000)
            val conn = StreamConnection("test", s.getInputStream(), s.getOutputStream()) { s.close() }
            try {
                val secure = SecureChannel.initiate(conn, identity, creds)
                "Verbinding werkt: ${repo.state.value.memberName(secure.peerId)}. Synchronisatie volgt automatisch."
            } finally {
                conn.close()
            }
        }
    }.getOrElse { "Verbinding mislukt: ${it.message ?: it.javaClass.simpleName}" }
}
