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
import org.disasterrelieveassistant.sync.InternetSharing
import org.disasterrelieveassistant.sync.engine.EngineState
import org.disasterrelieveassistant.sync.engine.SyncEngine
import org.disasterrelieveassistant.sync.net.SecureChannel
import org.disasterrelieveassistant.sync.net.StreamConnection
import org.disasterrelieveassistant.transport.LanTransport
import java.net.InetSocketAddress
import java.net.Socket
import org.disasterrelieveassistant.core.i18n.tr
import org.disasterrelieveassistant.core.i18n.trn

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
    val scan = rememberQrScanner(tr("Scan de netwerk-QR van een ander toestel")) { text ->
        val code = Invites.parseNetwork(text)
        if (code == null) { testResult = tr("Dit is geen netwerk-QR"); return@rememberQrScanner }
        lan?.addManualPeer(code.host, code.port)
        testResult = tr("Verbinding testen met %s…", code.host)
        scope.launch { testResult = testConnection(repo, code.host, code.port) }
    }

    var details by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Gegevens delen"), nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Status bovenaan; aan- en uitzetten gebeurt alleen op Nu.
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (running) tr("Delen met anderen staat aan") else tr("Offline"), style = MaterialTheme.typography.titleLarge)
                    Text(
                        es.lastSuccess?.let { tr("Bijgewerkt %s met %s", ago(it.at), state.memberName(it.peerId)) } ?: tr("Nog niet bijgewerkt"),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (running) Text(
                        if (es.sessions.isEmpty()) tr("Zoekt telefoons in de buurt…") else trn(es.sessions.size, "Wisselt gegevens uit met %d telefoon", "Wisselt gegevens uit met %d telefoons"),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    else Text(tr("Je deelt geen gegevens en geen locatie. Aanzetten doe je op Nu."), style = MaterialTheme.typography.bodyLarge)
                }
            }

            es.sessions.forEach { s ->
                val p = s.progress
                if (p.currentBlob != null && p.blobChunksMissing > 0) Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("Bestand van %s: nog %s delen", state.memberName(s.peerId), p.blobChunksMissing), style = MaterialTheme.typography.bodyLarge)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }

            InternetSection(repo, settings.shareInternet && running)

            Heading(tr("Telefoons in de buurt"))
            if (es.visiblePeers.isEmpty()) Text(if (running) tr("Nog geen gevonden.") else tr("Zet delen aan om telefoons te zoeken."), style = MaterialTheme.typography.bodyLarge)
            es.visiblePeers.forEach { a ->
                val member = state.members.values.firstOrNull { SyncEngine.nodeTagOf(it.id) == a.nodeTag }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(member?.name ?: a.address, style = MaterialTheme.typography.bodyLarge)
                        Text(a.kind.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(if (a.digest == engine?.digest()) tr("✓ gelijk") else tr("heeft andere gegevens"), style = MaterialTheme.typography.bodyMedium)
                }
            }

            HorizontalDivider()
            Collapsible(tr("Lukt het niet?"), help, { help = !help }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Vinden telefoons op hetzelfde wifi-netwerk elkaar niet? Toon je netwerk-QR en laat de ander die scannen."), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showQr = !showQr }) { Text(if (showQr) tr("QR verbergen") else tr("Mijn netwerk-QR")) }
                        Button(onClick = scan) { Text(tr("QR scannen")) }
                    }
                    if (showQr) {
                        val addr = LanTransport.localAddresses().firstOrNull()
                        val port = lan?.port ?: 0
                        if (addr == null || port == 0) Notice(tr("Geen wifi-adres gevonden. Staat delen aan en ben je met een wifi-netwerk verbonden?"), NoticeKind.WARNING)
                        else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            QrCode(Invites.networkCode(addr, port))
                            Text("$addr:$port")
                        }
                    }
                    testResult?.let { Notice(it) }
                    val pm = context.getSystemService(PowerManager::class.java)
                    if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                        Notice(tr("Batterijbesparing kan het delen op de achtergrond stoppen."), NoticeKind.WARNING)
                        OutlinedButton(onClick = {
                            context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName)))
                        }) { Text(tr("Batterijbesparing uitzetten voor deze app")) }
                    }
                    OutlinedButton(onClick = { nav.go(Screen.Help) }) { Text(tr("Checklist router")) }
                }
            }
            Collapsible(tr("Technische details"), details, { details = !details }) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    es.lastSuccess?.let { InfoRow(tr("Laatste"), tr("%s via %s", ago(it.at), it.kind.label)) }
                    InfoRow(tr("Verbindingen"), tr("%s open · maximum %s", es.sessions.size, es.maxConnections) + when {
                        engine == null -> ""
                        es.discovering -> tr(" · zoekt")
                        else -> tr(" · zoekt niet (maximum bereikt)")
                    })
                    InfoRow(tr("Events"), tr("%s in het logboek", repo.events.count()))
                    es.sessions.forEach { s ->
                        val p = s.progress
                        Text(
                            "${state.memberName(s.peerId)} · ${s.kind.label} · ${if (s.outgoing) tr("uitgaand") else tr("inkomend")}: " +
                                tr("events %s in / %s uit · delen %s in / %s uit", p.eventsReceived, p.eventsSent, p.chunksReceived, p.chunksSent),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    SectionTitle(tr("Geschiedenis"))
                    es.history.take(15).forEach { r ->
                        Text(
                            "${timeText(r.at)} · ${state.memberName(r.peerId)} · ${r.kind.label}: " +
                                (r.error?.let { tr("mislukt (%s)", it) } ?: tr("%s in / %s uit", r.progress.eventsReceived, r.progress.eventsSent)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Delen via internet: of het aan staat en wanneer bijgewerkt; de relays en (voor een coordinator) het opnieuw kiezen
 * ervan staan in de technische details.
 */
@Composable
private fun InternetSection(repo: Repository, on: Boolean) {
    val state by repo.state.collectAsState()
    val status by InternetSharing.status.collectAsState()
    val scope = rememberCoroutineScope()
    val isAdmin = repo.me?.let { state.isAdmin(it) } == true
    var open by remember { mutableStateOf(false) }
    Heading(tr("Via internet"))
    Text(
        when {
            !state.internet.enabled -> tr("Delen via internet is uitgeschakeld door de coordinator.")
            !on -> tr("Staat uit op deze telefoon. Aanzetten doe je op Nu.")
            !status.online -> tr("Geen internet.")
            status.lastSuccessAt != null -> tr("Bijgewerkt via internet %s", ago(status.lastSuccessAt!!))
            else -> tr("Nog niet bijgewerkt")
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    Collapsible(tr("Relays"), open, { open = !open }) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val relays = state.internet.relays
            if (relays.isEmpty()) Text(tr("Nog geen lijst van de coordinator; de ingebouwde relays worden gebruikt."), style = MaterialTheme.typography.bodyMedium)
            state.internet.relaysTestedAt?.let { InfoRow(tr("Gekozen"), timeText(it)) }
            val last = status.last
            relays.ifEmpty { org.disasterrelieveassistant.sync.relay.RelayChooser.BUILTIN.take(5) }.forEach { url ->
                val err = last?.relaysFailed?.get(url)
                Text(
                    url + when {
                        err != null -> " · " + tr("mislukt (%s)", err)
                        last != null && url in last.relaysOk -> " · ✓"
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            last?.let { InfoRow(tr("Laatste ronde"), tr("%s · %s in / %s uit", timeText(it.at), it.received, it.sent)) }
            InfoRow(tr("Sleutel"), state.internet.current?.let { tr("vernieuwd %s", timeText(it.createdAt.wall)) } ?: tr("nog geen"))
            if (isAdmin && state.internet.enabled) {
                status.probes.sortedBy { it.millis }.forEach { p ->
                    Text("${if (p.ok) "✓" else "✗"} ${p.url} · ${p.millis} ms" + (p.error?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(onClick = {
                    scope.launch(Dispatchers.IO) { runCatching { InternetSharing.chooseRelays(repo, force = true) } }
                }, enabled = status.online) { Text(tr("Relays opnieuw testen en kiezen")) }
            }
        }
    }
}

/** "Test verbinding": TCP plus handshake met de opgegeven peer. */
private suspend fun testConnection(repo: Repository, host: String, port: Int): String = withContext(Dispatchers.IO) {
    val identity = repo.identity.value ?: return@withContext tr("Geen identiteit")
    val creds = repo.credentials.value ?: return@withContext tr("Geen gemeenschap")
    runCatching {
        withTimeout(15_000) {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), 5_000)
            val conn = StreamConnection("test", s.getInputStream(), s.getOutputStream()) { s.close() }
            try {
                val secure = SecureChannel.initiate(conn, identity, creds)
                tr("Verbinding werkt: %s. Gegevens worden nu automatisch gedeeld.", repo.state.value.memberName(secure.peerId))
            } finally {
                conn.close()
            }
        }
    }.getOrElse { tr("Verbinding mislukt: %s", it.message ?: it.javaClass.simpleName) }
}
