package org.disasterrelieveassistant.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.app.ActivityManager
import android.location.LocationManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.PowerManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Controle bij het openen van de app: staan Bluetooth en wifi aan, zet het toestel Bluetooth of wifi niet
 * automatisch uit na een aantal minuten (zoals GrapheneOS/CalyxOS kunnen), en mag de app op de achtergrond blijven
 * draaien (batterijoptimalisatie en achtergrondbeperking), en staan locatie en de locatietoestemming aan? Anders stopt de sync zonder dat de gebruiker het merkt.
 */
object RadioCheck {
    enum class Issue(val text: String) {
        BLUETOOTH_OFF("Bluetooth staat uit. Zet het aan, anders kunnen telefoons in de buurt geen gegevens uitwisselen."),
        WIFI_OFF("Wifi staat uit. Zet het aan (een netwerk is niet nodig), anders werken wifi-sync en Wi-Fi Aware niet."),
        BLUETOOTH_TIMEOUT("Je toestel zet Bluetooth automatisch uit na een aantal minuten. Zet die optie uit (vaak onder Beveiliging of Bluetooth-instellingen), anders stopt de sync vanzelf."),
        WIFI_TIMEOUT("Je toestel zet wifi automatisch uit na een aantal minuten. Zet die optie uit, anders stopt de sync vanzelf."),
        BATTERY_OPTIMIZED("Batterijoptimalisatie staat aan voor deze app. Android kan de synchronisatie op de achtergrond dan stilleggen. Sta toe dat de app op de achtergrond blijft draaien."),
        LOCATION_OFF("Locatie staat uit. Zet het aan, anders kunnen anderen niet zien waar je bent en opent de kaart niet op jouw positie."),
        LOCATION_DENIED("De app mag je locatie niet gebruiken. Sta locatietoegang toe (\"Nauwkeurige locatie\"), anders wordt je positie niet gedeeld."),
        BACKGROUND_RESTRICTED("Achtergrondgebruik is beperkt voor deze app. Dan kan de inzet niet op de achtergrond draaien. Zet bij Batterij het achtergrondgebruik op \"Onbeperkt\"."),
    }

    fun issues(context: Context): List<Issue> {
        val out = ArrayList<Issue>()
        val bt = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (bt != null && !bt.isEnabled) out += Issue.BLUETOOTH_OFF
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        if (wifi != null && !wifi.isWifiEnabled) out += Issue.WIFI_OFF
        if (bt != null && timeout(context, "bluetooth_off_timeout") > 0) out += Issue.BLUETOOTH_TIMEOUT
        if (wifi != null && timeout(context, "wifi_off_timeout") > 0) out += Issue.WIFI_TIMEOUT
        val lm = context.getSystemService(LocationManager::class.java)
        if (lm != null && !LocationManagerCompat.isLocationEnabled(lm)) out += Issue.LOCATION_OFF
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) out += Issue.LOCATION_DENIED
        val pm = context.getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isIgnoringBatteryOptimizations(context.packageName)) out += Issue.BATTERY_OPTIMIZED
        if (context.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted == true) out += Issue.BACKGROUND_RESTRICTED
        return out
    }

    /**
     * Automatisch-uit-tijd in ms. Er is geen standaard-API; GrapheneOS en verwanten gebruiken deze sleutels.
     * Onbekende of afgeschermde sleutels geven 0.
     */
    private fun timeout(context: Context, key: String): Long {
        val cr = context.contentResolver
        return listOf(
            { Settings.Global.getLong(cr, key, 0L) },
            { Settings.Secure.getLong(cr, key, 0L) },
        ).maxOf { runCatching(it).getOrDefault(0L) }
    }

    fun fixIntent(context: Context, issue: Issue): Intent = when (issue) {
        Issue.BLUETOOTH_OFF ->
            if (Build.VERSION.SDK_INT < 31 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            ) Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            else Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        Issue.WIFI_OFF -> Intent(Settings.Panel.ACTION_WIFI)
        Issue.BLUETOOTH_TIMEOUT, Issue.WIFI_TIMEOUT -> Intent(Settings.ACTION_SETTINGS)
        Issue.BATTERY_OPTIMIZED -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName))
        Issue.LOCATION_OFF -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        Issue.LOCATION_DENIED, Issue.BACKGROUND_RESTRICTED -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
    }
}

/** Melding bij het openen van de app; verdwijnt vanzelf zodra alles in orde is. */
@Composable
fun RadioCheckDialog() {
    val context = LocalContext.current
    var issues by remember { mutableStateOf(emptyList<RadioCheck.Issue>()) }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        issues = RadioCheck.issues(context)
        onPauseOrDispose { }
    }
    // Ook bijwerken terwijl de melding openstaat (bijv. Bluetooth aangezet via het snelmenu).
    LaunchedEffect(issues.isNotEmpty() && !dismissed) {
        while (issues.isNotEmpty() && !dismissed) {
            delay(2_000)
            issues = RadioCheck.issues(context)
        }
    }
    if (dismissed || issues.isEmpty()) return
    AlertDialog(
        onDismissRequest = { dismissed = true },
        title = { Text("Controleer je telefoon") },
        text = {
            // Per probleem een eigen knop; opgeloste problemen verdwijnen bij terugkeer in de app.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                issues.forEach { issue ->
                    Text(issue.text)
                    TextButton(onClick = {
                        runCatching { context.startActivity(RadioCheck.fixIntent(context, issue)) }
                            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
                    }) {
                        Text(
                            when (issue) {
                                RadioCheck.Issue.BLUETOOTH_OFF -> "Bluetooth aanzetten"
                                RadioCheck.Issue.LOCATION_OFF -> "Locatie aanzetten"
                                else -> "Instellingen openen"
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } },
    )
}
