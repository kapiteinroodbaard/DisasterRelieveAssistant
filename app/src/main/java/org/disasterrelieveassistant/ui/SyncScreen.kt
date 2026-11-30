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

/**
 * Synchronisatiestatus (spec peer-sync "Synchronisatiestatus zichtbaar"): bovenaan of delen aan staat en wanneer bijgewerkt,
 * daaronder de telefoons in de buurt; hulp (handmatig verbinden via QR) en technische details zijn ingeklapt.
 */
@SuppressLint("BatteryLife")
@Composable
fun SyncScreen(repo: Repository, nav: Nav) {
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

    var details by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Gegevens delen", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Status bovenaan; aan- en uitzetten gebeurt alleen op Nu.
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (running) "Delen met anderen staat aan" else "Offline", style = MaterialTheme.typography.titleLarge)
                    Text(
                        es.lastSuccess?.let { "Bijgewerkt ${ago(it.at)} met ${state.memberName(it.peerId)}" } ?: "Nog niet bijgewerkt",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (running) Text(
                        if (es.sessions.isEmpty()) "Zoekt telefoons in de buurt…" else "Wisselt gegevens uit met ${es.sessions.size} ${if (es.sessions.size == 1) "telefoon" else "telefoons"}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    else Text("Je deelt geen gegevens en geen locatie. Aanzetten doe je op Nu.", style = MaterialTheme.typography.bodyLarge)
                }
            }

            es.sessions.forEach { s ->
                val p = s.progress
                if (p.currentBlob != null && p.blobChunksMissing > 0) Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Bestand van ${state.memberName(s.peerId)}: nog ${p.blobChunksMissing} delen", style = MaterialTheme.typography.bodyLarge)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }

            Heading("Telefoons in de buurt")
            if (es.visiblePeers.isEmpty()) Text(if (running) "Nog geen gevonden." else "Zet delen aan om telefoons te zoeken.", style = MaterialTheme.typography.bodyLarge)
            es.visiblePeers.forEach { a ->
                val member = state.members.values.firstOrNull { SyncEngine.nodeTagOf(it.id) == a.nodeTag }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(member?.name ?: a.address, style = MaterialTheme.typography.bodyLarge)
                        Text(a.kind.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (a.digest == engine?.digest()) "✓ gelijk" else "heeft andere gegevens", style = MaterialTheme.typography.bodyMedium)
                }
            }

            HorizontalDivider()
            Collapsible("Lukt het niet?", help, { help = !help }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Vinden telefoons op hetzelfde wifi-netwerk elkaar niet? Toon je netwerk-QR en laat de ander die scannen.", style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showQr = !showQr }) { Text(if (showQr) "QR verbergen" else "Mijn netwerk-QR") }
                        Button(onClick = scan) { Text("QR scannen") }
                    }
                    if (showQr) {
                        val addr = LanTransport.localAddresses().firstOrNull()
                        val port = lan?.port ?: 0
                        if (addr == null || port == 0) Notice("Geen wifi-adres gevonden. Staat delen aan en ben je met een wifi-netwerk verbonden?", NoticeKind.WARNING)
                        else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            QrCode(Invites.networkCode(addr, port))
                            Text("$addr:$port")
                        }
                    }
                    testResult?.let { Notice(it) }
                    val pm = context.getSystemService(PowerManager::class.java)
                    if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                        Notice("Batterijbesparing kan het delen op de achtergrond stoppen.", NoticeKind.WARNING)
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName)))
                        }) { Text("Batterijbesparing uitzetten voor deze app") }
                    }
                    OutlinedButton(onClick = { nav.go(Screen.Help) }) { Text("Checklist router") }
                }
            }
            Collapsible("Technische details", details, { details = !details }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    es.lastSuccess?.let { InfoRow("Laatste", "${ago(it.at)} via ${it.kind.label}") }
                    InfoRow("Verbindingen", "${es.sessions.size} open · maximum ${es.maxConnections}" + when {
                        engine == null -> ""
                        es.discovering -> " · zoekt"
                        else -> " · zoekt niet (maximum bereikt)"
                    })
                    InfoRow("Events", "${repo.events.count()} in het logboek")
                    es.sessions.forEach { s ->
                        val p = s.progress
                        Text(
                            "${state.memberName(s.peerId)} · ${s.kind.label} · ${if (s.outgoing) "uitgaand" else "inkomend"}: " +
                                "events ${p.eventsReceived} in / ${p.eventsSent} uit · delen ${p.chunksReceived} in / ${p.chunksSent} uit",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    SectionTitle("Geschiedenis")
                    es.history.take(15).forEach { r ->
                        Text(
                            "${timeText(r.at)} · ${state.memberName(r.peerId)} · ${r.kind.label}: " +
                                (r.error?.let { "mislukt ($it)" } ?: "${r.progress.eventsReceived} in / ${r.progress.eventsSent} uit"),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

/** "Test verbinding": TCP plus handshake met de opgegeven peer. */
private suspend fun testConnection(repo: Repository, host: String, port: Int): String = withContext(Dispatchers.IO) {
    val identity = repo.identity.value ?: return@withContext "Geen identiteit"
    val creds = repo.credentials.value ?: return@withContext "Geen gemeenschap"
    runCatching {
        withTimeout(15_000) {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), 5_000)
            val conn = StreamConnection("test", s.getInputStream(), s.getOutputStream()) { s.close() }
            try {
                val secure = SecureChannel.initiate(conn, identity, creds)
                "Verbinding werkt: ${repo.state.value.memberName(secure.peerId)}. Gegevens worden nu automatisch gedeeld."
            } finally {
                conn.close()
            }
        }
    }.getOrElse { "Verbinding mislukt: ${it.message ?: it.javaClass.simpleName}" }
}
