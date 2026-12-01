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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import org.disasterrelieveassistant.core.i18n.tr
import org.disasterrelieveassistant.core.i18n.trn

/**
 * Controle bij het openen van de app: staan Bluetooth en wifi aan, zet het toestel Bluetooth of wifi niet
 * automatisch uit na een aantal minuten (zoals GrapheneOS/CalyxOS kunnen), en mag de app op de achtergrond blijven
 * draaien (batterijoptimalisatie en achtergrondbeperking), en staan locatie en de locatietoestemming aan? Anders stopt de sync zonder dat de gebruiker het merkt.
 */
object RadioCheck {
    enum class Issue(val title: String, val text: String, val action: String) {
        SHARING_OFF(tr("Delen met anderen staat uit"), tr("Je deelt geen gegevens en geen locatie met telefoons in de buurt."), tr("Aanzetten")),
        BLUETOOTH_OFF(tr("Bluetooth staat uit"), tr("Nodig om met telefoons in de buurt te delen."), tr("Bluetooth aanzetten")),
        WIFI_OFF(tr("Wifi staat uit"), tr("Zet wifi aan; een netwerk is niet nodig."), tr("Wifi aanzetten")),
        BLUETOOTH_TIMEOUT(tr("Bluetooth gaat vanzelf uit"), tr("Zet de optie uit die Bluetooth na een paar minuten uitzet (vaak bij Beveiliging of Bluetooth)."), tr("Instellingen openen")),
        WIFI_TIMEOUT(tr("Wifi gaat vanzelf uit"), tr("Zet de optie uit die wifi na een paar minuten uitzet."), tr("Instellingen openen")),
        BATTERY_OPTIMIZED(tr("Batterijbesparing staat aan"), tr("Android kan het delen dan op de achtergrond stilleggen."), tr("App vrijstellen")),
        LOCATION_OFF(tr("Locatie staat uit"), tr("Anderen zien dan niet waar je bent."), tr("Locatie aanzetten")),
        LOCATION_DENIED(tr("App mag je locatie niet gebruiken"), tr("Kies \"Nauwkeurige locatie\" bij Machtigingen."), tr("Instellingen openen")),
        BACKGROUND_RESTRICTED(tr("Achtergrondgebruik is beperkt"), tr("Zet bij Batterij het achtergrondgebruik op \"Onbeperkt\"."), tr("Instellingen openen")),
    }

    /** Volgorde van belang in de checklist. */
    val ORDER = listOf(
        Issue.SHARING_OFF, Issue.BLUETOOTH_OFF, Issue.WIFI_OFF, Issue.LOCATION_OFF, Issue.LOCATION_DENIED,
        Issue.BATTERY_OPTIMIZED, Issue.BACKGROUND_RESTRICTED, Issue.BLUETOOTH_TIMEOUT, Issue.WIFI_TIMEOUT,
    )

    /** Bluetooth en wifi tellen alleen als de gebruiker dat kanaal op Nu aan heeft staan. */
    fun issues(context: Context): List<Issue> {
        val out = ArrayList<Issue>()
        val settings = Repository.get(context).settings.value
        val bt = context.getSystemService(BluetoothManager::class.java)?.adapter?.takeIf { settings.shareBluetooth }
        if (bt != null && !bt.isEnabled) out += Issue.BLUETOOTH_OFF
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)?.takeIf { settings.shareWifi }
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
        Issue.SHARING_OFF -> error(tr("aanzetten gaat via de app zelf"))
    }
}

/**
 * Problemen in volgorde van belang; ververst bij terugkeer in de app en elke 2 s zolang er problemen zijn. Delen met
 * anderen uit telt mee: bewust uitgezet meteen, onverwacht gestopt pas na een paar seconden (bij het openen van de app
 * draait de dienst nog even niet).
 */
@Composable
fun rememberPhoneIssues(): List<RadioCheck.Issue> {
    val context = LocalContext.current
    val running by DeploymentService.running.collectAsState()
    val settings = Repository.get(context).settings.flow.collectAsState().value
    val sharingOff = settings.sharingOff
    var stoppedLong by remember { mutableStateOf(false) }
    LaunchedEffect(running) { stoppedLong = false; if (!running) { delay(4_000); stoppedLong = true } }
    val sharing = if (!running && (sharingOff || stoppedLong)) listOf(RadioCheck.Issue.SHARING_OFF) else emptyList()
    var issues by remember { mutableStateOf(emptyList<RadioCheck.Issue>()) }
    LifecycleResumeEffect(settings.shareBluetooth, settings.shareWifi) {
        issues = RadioCheck.issues(context).sortedBy { RadioCheck.ORDER.indexOf(it) }
        onPauseOrDispose { }
    }
    // Ook bijwerken terwijl de balk zichtbaar is (bijv. Bluetooth aangezet via het snelmenu).
    LaunchedEffect(issues.isNotEmpty()) {
        while (issues.isNotEmpty()) {
            delay(2_000)
            issues = RadioCheck.issues(context).sortedBy { RadioCheck.ORDER.indexOf(it) }
        }
    }
    return sharing + issues
}

/**
 * Statusbalk bovenaan zolang er iets met de telefoon mis is (spec peer-sync "Controle van Bluetooth, wifi, locatie en
 * achtergrondgebruik"): blokkeert niet en verdwijnt vanzelf. Een tik opent de checklist.
 */
@Composable
fun PhoneCheckBanner(issues: List<RadioCheck.Issue>, onOpen: () -> Unit) {
    if (issues.isEmpty()) return
    StatusBanner(
        if (issues == listOf(RadioCheck.Issue.SHARING_OFF)) tr("Delen met anderen staat uit")
        else trn(issues.size, "Delen met telefoons in de buurt werkt niet goed – %d ding oplossen", "Delen met telefoons in de buurt werkt niet goed – %d dingen oplossen"),
        MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError, onClick = onOpen,
    )
}

/** Opvallende balk over de volle breedte met icoon, tekst en optioneel een knop. */
@Composable
fun StatusBanner(text: String, bg: Color, fg: Color, action: String? = null, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clickable(onClick = onClick), color = bg, contentColor = fg) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, null)
            Spacer(Modifier.width(12.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            if (action != null) Button(onClick = onClick) { Text(action) } else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}

/** Checklist: per probleem één korte zin en één knop naar de juiste instelling, belangrijkste bovenaan. */
@Composable
fun PhoneCheckScreen(nav: Nav, turnOn: () -> Unit) {
    val context = LocalContext.current
    val issues = rememberPhoneIssues()
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Telefoon controleren"), nav::back)
        Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (issues.isEmpty()) {
                Notice(tr("Alles in orde. Je telefoon kan gegevens delen."))
                Button(onClick = nav::back, modifier = Modifier.fillMaxWidth()) { Text(tr("Terug")) }
            }
            issues.forEach { issue ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(issue.title, style = MaterialTheme.typography.titleMedium)
                        Text(issue.text, style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = {
                            if (issue == RadioCheck.Issue.SHARING_OFF) { turnOn(); return@Button }
                            runCatching { context.startActivity(RadioCheck.fixIntent(context, issue)) }
                                .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) } }
                        }, modifier = Modifier.fillMaxWidth()) { Text(issue.action) }
                    }
                }
            }
        }
    }
}
