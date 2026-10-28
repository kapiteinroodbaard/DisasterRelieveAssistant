package org.disasterrelieveassistant.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import org.disasterrelieveassistant.share.ApkServer
import org.disasterrelieveassistant.share.ShareFileProvider
import org.disasterrelieveassistant.transport.LanTransport
import java.io.File

/** App delen met toestellen zonder internet (spec app-distribution). */
@SuppressLint("MissingPermission")
@Composable
fun ShareAppScreen(nav: Nav) {
    val context = LocalContext.current
    val server = remember { ApkServer(context) }
    var mode by remember { mutableStateOf(0) } // 0 keuze, 1 wifi, 2 hotspot
    var port by remember { mutableStateOf(0) }
    var hotspot by remember { mutableStateOf<Pair<String, String>?>(null) }
    var hotspotReservation by remember { mutableStateOf<WifiManager.LocalOnlyHotspotReservation?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { server.stop(); runCatching { hotspotReservation?.close() } } }
    var downloads by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { downloads = server.downloads; delay(1000) } }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar("App delen", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("De ontvanger heeft geen internet of app-winkel nodig. Alleen het installatiebestand wordt gedeeld; communitydata pas na toelating.")
            Button(onClick = { mode = 1; port = server.start() }, modifier = Modifier.fillMaxWidth()) { Text("Via het wifi-netwerk waarop ik zit") }
            Button(onClick = {
                mode = 2; error = null; port = server.start()
                runCatching {
                    context.getSystemService(WifiManager::class.java).startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                        override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                            hotspotReservation = reservation
                            hotspot = if (Build.VERSION.SDK_INT >= 30) {
                                val c = reservation.softApConfiguration
                                (c.wifiSsid?.toString()?.trim('"') ?: c.ssid ?: "") to (c.passphrase ?: "")
                            } else {
                                @Suppress("DEPRECATION") val c = reservation.wifiConfiguration
                                @Suppress("DEPRECATION")
                                (c?.SSID ?: "") to (c?.preSharedKey ?: "")
                            }
                        }

                        override fun onFailed(reason: Int) { error = "Eigen wifi-netwerk starten mislukt (code $reason). Staat locatie aan?" }
                    }, Handler(Looper.getMainLooper()))
                }.onFailure { error = it.message }
            }, modifier = Modifier.fillMaxWidth()) { Text("Eigen wifi-netwerk opzetten (geen router)") }
            OutlinedButton(onClick = { shareViaBluetooth(context, server.fileName) }, modifier = Modifier.fillMaxWidth()) {
                Text("Via Bluetooth versturen")
            }

            if (mode == 2) {
                hotspot?.let { (ssid, pass) ->
                    Text("Stap 1: verbind met dit wifi-netwerk", fontWeight = FontWeight.Bold)
                    QrCode("WIFI:T:WPA;S:${ssid.replace(";", "\\;")};P:${pass.replace(";", "\\;")};;", size = 220.dp)
                    Text("Netwerk: $ssid\nWachtwoord: $pass")
                } ?: Hint("Wifi-netwerk wordt gestart…")
            }
            if (mode != 0 && port != 0) {
                val addr = if (mode == 2) LanTransport.hotspotAddress() else LanTransport.localAddresses().firstOrNull()
                if (addr == null) {
                    Hint(if (mode == 1) "Geen wifi-adres gevonden. Ben je met een wifi-netwerk verbonden?" else "Wachten op het wifi-netwerk…")
                } else {
                    Text(if (mode == 2) "Stap 2: open deze link in de browser" else "Scan deze code met de camera van de ontvanger", fontWeight = FontWeight.Bold)
                    QrCode("http://$addr:$port/", size = 220.dp)
                    Text("http://$addr:$port/")
                    Hint("$downloads keer gedownload")
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            SectionTitle("Installatie-instructie voor de ontvanger")
            Text(
                "1. Open de link (of het ontvangen bestand) en download ${server.fileName}.\n" +
                    "2. Android vraagt om toestemming om apps uit deze bron te installeren: kies Instellingen en zet \"Toestaan vanuit deze bron\" aan.\n" +
                    "3. Ga terug en tik op Installeren.\n" +
                    "4. Open Rampenhulp, vul je naam in en kies \"Lid worden\".\n" +
                    "5. Laat een lid je QR-code scannen en scan daarna de uitnodiging.",
            )
        }
    }
}

private fun shareViaBluetooth(context: android.content.Context, fileName: String) {
    val dir = File(context.cacheDir, "share").apply { mkdirs() }
    val out = File(dir, fileName)
    File(context.applicationInfo.sourceDir).copyTo(out, overwrite = true)
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", out)
    // Als zip: Bluetooth staat niet tussen de deeldoelen voor het APK-type (zie ShareFileProvider).
    val send = Intent(Intent.ACTION_SEND).apply {
        type = ShareFileProvider.APK_AS_ZIP
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    // Meteen de Bluetooth-app openen (pakketnaam verschilt per toestel); anders de gewone keuzelijst.
    val bluetooth = context.packageManager.queryIntentActivities(send, 0)
        .firstOrNull { it.activityInfo.packageName.contains("bluetooth") }?.activityInfo
    if (bluetooth != null) {
        context.startActivity(Intent(send).setClassName(bluetooth.packageName, bluetooth.name))
    } else {
        context.startActivity(Intent.createChooser(send, "Rampenhulp delen via Bluetooth").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
