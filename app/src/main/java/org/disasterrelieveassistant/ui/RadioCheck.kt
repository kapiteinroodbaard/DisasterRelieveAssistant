package org.disasterrelieveassistant.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Controle bij het openen van de app: staan Bluetooth en wifi aan, en zet het toestel Bluetooth of wifi niet
 * automatisch uit na een aantal minuten (zoals GrapheneOS/CalyxOS kunnen)? Zonder die radio's werkt sync niet.
 */
object RadioCheck {
    enum class Issue(val text: String) {
        BLUETOOTH_OFF("Bluetooth staat uit. Zet het aan, anders kunnen telefoons in de buurt geen gegevens uitwisselen."),
        WIFI_OFF("Wifi staat uit. Zet het aan (een netwerk is niet nodig), anders werken wifi-sync en Wi-Fi Aware niet."),
        BLUETOOTH_TIMEOUT("Je toestel zet Bluetooth automatisch uit na een aantal minuten. Zet die optie uit (vaak onder Beveiliging of Bluetooth-instellingen), anders stopt de sync vanzelf."),
        WIFI_TIMEOUT("Je toestel zet wifi automatisch uit na een aantal minuten. Zet die optie uit, anders stopt de sync vanzelf."),
    }

    fun issues(context: Context): List<Issue> {
        val out = ArrayList<Issue>()
        val bt = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (bt != null && !bt.isEnabled) out += Issue.BLUETOOTH_OFF
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        if (wifi != null && !wifi.isWifiEnabled) out += Issue.WIFI_OFF
        if (bt != null && timeout(context, "bluetooth_off_timeout") > 0) out += Issue.BLUETOOTH_TIMEOUT
        if (wifi != null && timeout(context, "wifi_off_timeout") > 0) out += Issue.WIFI_TIMEOUT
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
    if (dismissed || issues.isEmpty()) return
    AlertDialog(
        onDismissRequest = { dismissed = true },
        title = { Text("Controleer Bluetooth en wifi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                issues.forEach { Text("• " + it.text) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching { context.startActivity(RadioCheck.fixIntent(context, issues.first())) }
            }) { Text("Instellingen openen") }
        },
        dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } },
    )
}
