package org.disasterrelieveassistant.ui

import android.annotation.SuppressLint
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
import org.disasterrelieveassistant.share.ApkServer
import org.disasterrelieveassistant.transport.LanTransport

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
    var interfacesBefore by remember { mutableStateOf(emptySet<String>()) }
    var error by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { server.stop(); runCatching { hotspotReservation?.close() } } }
    var downloads by remember { mutableStateOf(0) }
    var addr by remember { mutableStateOf<String?>(null) }
    // Elke seconde opnieuw: het adres verschijnt of verandert als je pas na het kiezen met wifi verbindt.
    LaunchedEffect(mode) {
        while (true) {
            downloads = server.downloads
            addr = when (mode) {
                1 -> LanTransport.localAddresses().firstOrNull()
                2 -> if (hotspot != null) LanTransport.hotspotAddress(interfacesBefore) else null
                else -> null
            }
            delay(1000)
        }
    }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar("App delen", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("De ontvanger heeft geen internet of app-winkel nodig. Alleen het installatiebestand wordt gedeeld; communitydata pas na toelating.")
            Button(onClick = {
                runCatching { hotspotReservation?.close() }; hotspotReservation = null; hotspot = null
                mode = 1; error = null; port = server.start()
            }, modifier = Modifier.fillMaxWidth()) { Text("Via het wifi-netwerk waarop ik zit") }
            Button(onClick = {
                runCatching { hotspotReservation?.close() }; hotspotReservation = null; hotspot = null
                mode = 2; error = null; port = server.start()
                // Om straks de nieuwe hotspot-interface te herkennen (de naam verschilt per toestel).
                interfacesBefore = LanTransport.interfaceNames()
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

                        override fun onFailed(reason: Int) { error = hotspotError(context, reason) }
                    }, Handler(Looper.getMainLooper()))
                }.onFailure { error = it.message }
            }, modifier = Modifier.fillMaxWidth()) { Text("Eigen wifi-netwerk opzetten (geen router)") }
            // Geen Bluetooth: Android weigert bij ontvangst elk .apk-bestand via Bluetooth (OBEX), ongeacht het type.

            if (mode == 2) {
                hotspot?.let { (ssid, pass) ->
                    Text("Stap 1: verbind met dit wifi-netwerk", fontWeight = FontWeight.Bold)
                    QrCode("WIFI:T:WPA;S:${ssid.replace(";", "\\;")};P:${pass.replace(";", "\\;")};;", size = 220.dp)
                    Text("Netwerk: $ssid\nWachtwoord: $pass")
                } ?: run { if (error == null) Hint("Wifi-netwerk wordt gestart…") }
            }
            if (mode != 0 && port != 0 && error == null) {
                if (addr == null) {
                    Hint(if (mode == 1) "Geen wifi-adres gevonden. Verbind met een wifi-netwerk; de code verschijnt dan vanzelf." else "Wachten op het wifi-netwerk…")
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
                "1. Open de link en download ${server.fileName}. Meldt de browser \"Beveiligde website niet beschikbaar\", tik dan op \"Doorgaan naar HTTP-website\".\n" +
                    "2. Android vraagt om toestemming om apps uit deze bron te installeren: kies Instellingen en zet \"Toestaan vanuit deze bron\" aan.\n" +
                    "3. Ga terug en tik op Installeren.\n" +
                    "4. Open Rampenhulp, vul je naam in en kies \"Lid worden\".\n" +
                    "5. Laat een lid je QR-code scannen en scan daarna de uitnodiging.",
            )
        }
    }
}

/** Uitleg bij een mislukte LocalOnlyHotspot, met wat de gebruiker kan doen. */
private fun hotspotError(context: android.content.Context, reason: Int): String {
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
    val onWifi = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
    return when {
        // Verbonden op een kanaal waarop de telefoon niet ook zelf mag uitzenden (bijv. DFS-kanalen op 5 GHz).
        onWifi -> "Je telefoon kan geen eigen wifi-netwerk opzetten zolang hij met dit wifi-netwerk verbonden is. " +
            "Gebruik \"Via het wifi-netwerk waarop ik zit\", of verbreek de wifi-verbinding (wifi uitzetten mag) en probeer opnieuw."
        reason == WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE ->
            "Eigen wifi-netwerk kan niet starten: er staat al een hotspot of tethering aan. Zet die uit en probeer opnieuw."
        reason == WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED ->
            "Eigen wifi-netwerk is op dit toestel niet toegestaan (beheerinstelling)."
        else -> "Eigen wifi-netwerk starten mislukt (code $reason). Staat locatie aan? Probeer het opnieuw."
    }
}
