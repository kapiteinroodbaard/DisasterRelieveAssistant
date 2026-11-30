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
import org.disasterrelieveassistant.core.i18n.tr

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
        SubScreenBar(tr("App delen"), nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tr("De ontvanger heeft geen internet of app-winkel nodig. Alleen het installatiebestand wordt gedeeld; communitydata pas na toelating."))
            Button(onClick = {
                runCatching { hotspotReservation?.close() }; hotspotReservation = null; hotspot = null
                mode = 1; error = null; port = server.start()
            }, modifier = Modifier.fillMaxWidth()) { Text(tr("Via het wifi-netwerk waarop ik zit")) }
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
            }, modifier = Modifier.fillMaxWidth()) { Text(tr("Eigen wifi-netwerk opzetten (geen router)")) }
            // Geen Bluetooth: Android weigert bij ontvangst elk .apk-bestand via Bluetooth (OBEX), ongeacht het type.

            if (mode == 2) {
                hotspot?.let { (ssid, pass) ->
                    Text(tr("Stap 1: verbind met dit wifi-netwerk"), fontWeight = FontWeight.Bold)
                    QrCode("WIFI:T:WPA;S:${ssid.replace(";", "\\;")};P:${pass.replace(";", "\\;")};;", size = 220.dp)
                    Text(tr("Netwerk: %s\nWachtwoord: %s", ssid, pass))
                } ?: run { if (error == null) Hint(tr("Wifi-netwerk wordt gestart…")) }
            }
            if (mode != 0 && port != 0 && error == null) {
                if (addr == null) {
                    Hint(if (mode == 1) tr("Geen wifi-adres gevonden. Verbind met een wifi-netwerk; de code verschijnt dan vanzelf.") else tr("Wachten op het wifi-netwerk…"))
                } else {
                    Text(if (mode == 2) tr("Stap 2: open deze link in de browser") else tr("Scan deze code met de camera van de ontvanger"), fontWeight = FontWeight.Bold)
                    QrCode("http://$addr:$port/", size = 220.dp)
                    Text("http://$addr:$port/")
                    Hint(tr("%s keer gedownload", downloads))
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            SectionTitle(tr("Installatie-instructie voor de ontvanger"))
            Notice(
                tr("Vertel de ontvanger vooraf: de telefoon toont onderweg een paar waarschuwingen. Dat is normaal, omdat de app ") +
                    tr("niet uit een app-winkel komt. Werkt op Android 10 of nieuwer, niet op een iPhone."),
            )
            InstallSteps.forEachIndexed { i, (step, warning) ->
                Column(Modifier.fillMaxWidth()) {
                    Text("${i + 1}. $step", fontWeight = FontWeight.Bold)
                    warning?.let { Text(it) }
                }
            }
        }
    }
}

/**
 * Installatiestappen met de waarschuwingen die de ontvanger onderweg ziet (stap, wat je ziet en wat je doet). Ook op
 * de downloadpagina van [ApkServer].
 */
val InstallSteps = listOf(
    tr("Open de link en download het bestand.") to
        tr("Meldt de browser \"Beveiligde website niet beschikbaar\" of \"Bestand kan schadelijk zijn\": tik op \"Doorgaan naar HTTP-website\" of \"Toch downloaden\"."),
    tr("Open het gedownloade bestand.") to
        tr("Android vraagt of je apps uit deze bron wilt installeren: kies Instellingen, zet \"Toestaan vanuit deze bron\" aan en ga terug."),
    tr("Tik op Installeren.") to
        tr("Meldt Play Protect dat de app onbekend is: tik op \"Meer details\" en \"Toch installeren\". Sommige telefoons (bijv. Xiaomi) ") +
        tr("doen eerst een eigen veiligheidscontrole met een aftelklok: wacht die af en kies doorgaan."),
    tr("Open Rampenhulp, vul je naam in en kies \"Lid worden\".") to null,
    tr("Laat een lid je QR-code scannen en scan daarna de uitnodiging.") to null,
    tr("Sta de vragen om toestemming toe.") to
        tr("Meldingen (taken en vragen), locatie (je plek op de kaart) en apparaten in de buurt (gegevens delen zonder internet)."),
    tr("Houd de telefoons bij elkaar tot de gegevens en de offline kaart binnen zijn.") to null,
)

/** Uitleg bij een mislukte LocalOnlyHotspot, met wat de gebruiker kan doen. */
private fun hotspotError(context: android.content.Context, reason: Int): String {
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
    val onWifi = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
    return when {
        // Verbonden op een kanaal waarop de telefoon niet ook zelf mag uitzenden (bijv. DFS-kanalen op 5 GHz).
        onWifi -> tr("Je telefoon kan geen eigen wifi-netwerk opzetten zolang hij met dit wifi-netwerk verbonden is. ") +
            tr("Gebruik \"Via het wifi-netwerk waarop ik zit\", of verbreek de wifi-verbinding (wifi uitzetten mag) en probeer opnieuw.")
        reason == WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE ->
            tr("Eigen wifi-netwerk kan niet starten: er staat al een hotspot of tethering aan. Zet die uit en probeer opnieuw.")
        reason == WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED ->
            tr("Eigen wifi-netwerk is op dit toestel niet toegestaan (beheerinstelling).")
        else -> tr("Eigen wifi-netwerk starten mislukt (code %s). Staat locatie aan? Probeer het opnieuw.", reason)
    }
}
