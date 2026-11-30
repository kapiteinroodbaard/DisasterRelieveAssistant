package org.disasterrelieveassistant.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import org.disasterrelieveassistant.core.domain.Severity
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalUriHandler
import org.disasterrelieveassistant.core.i18n.I18n
import org.disasterrelieveassistant.core.i18n.tr

fun qrBitmap(text: String, size: Int = 720): Bitmap {
    val matrix = QRCodeWriter().encode(
        text, BarcodeFormat.QR_CODE, size, size,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L, EncodeHintType.MARGIN to 2),
    )
    val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.RGB_565)
    for (x in 0 until matrix.width) for (y in 0 until matrix.height) {
        bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
    return bmp
}

@Composable
fun QrCode(text: String, modifier: Modifier = Modifier, size: Dp = 280.dp) {
    val bmp = remember(text) { qrBitmap(text) }
    Image(bmp.asImageBitmap(), contentDescription = tr("QR-code"), modifier = modifier.size(size), filterQuality = FilterQuality.None)
}

/** Start de camera-scanner; [onResult] krijgt de gescande tekst. */
@Composable
fun rememberQrScanner(prompt: String, onResult: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let(onResult) }
    return {
        launcher.launch(
            ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt(prompt).setBeepEnabled(false).setOrientationLocked(false),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreenBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Terug")) } },
        actions = { actions() },
    )
}

/** Knoppen voor een locatie: tonen op de eigen kaart en navigeren met een aparte (offline) navigatie-app via een geo:-link. */
@Composable
fun LocationActions(nav: Nav, lat: Double, lon: Double, label: String) {
    val context = LocalContext.current
    IconButton(onClick = { nav.showOnMap(lat, lon) }) { Icon(Icons.Default.Map, tr("Toon op kaart")) }
    IconButton(onClick = { openGeo(context, lat, lon, label) }) { Icon(Icons.Default.Directions, tr("Navigeren met andere app")) }
}

fun geoUri(lat: Double, lon: Double, label: String): Uri {
    val q = "$lat,$lon" + if (label.isNotBlank()) "(${Uri.encode(label)})" else ""
    return Uri.parse("geo:$lat,$lon?q=$q")
}

fun openGeo(context: Context, lat: Double, lon: Double, label: String) {
    val intent = Intent(Intent.ACTION_VIEW, geoUri(lat, lon, label)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, tr("Geen navigatie-app gevonden (bijv. OsmAnd of Organic Maps)"), Toast.LENGTH_LONG).show()
    }
}

/** Kopje van een sectie, in dezelfde stijl als op het scherm Gemeenschap; met [info] een "i" voor uitleg. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, info: String? = null, color: Color = MaterialTheme.colorScheme.primary) {
    Row(modifier.padding(top = if (info == null) 16.dp else 8.dp, bottom = if (info == null) 4.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = color)
        info?.let { InfoButton(text, it) }
    }
}

/** Kopje van een sectie, duidelijk groter dan de inhoud eronder. */
@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = modifier.padding(top = 8.dp))
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(130.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

/** Tekst als link die de browser opent (bronvermeldingen); werkt alleen met internet. */
@Composable
fun LinkText(text: String, url: String, modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Text(
        text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
        modifier = modifier.heightIn(min = 48.dp).clickable { runCatching { uri.openUri(url) } }.wrapContentHeight(Alignment.CenterVertically),
    )
}

@Composable
fun CenteredColumn(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        content()
    }
}

@Composable
fun VSpace(h: Dp = 8.dp) = Spacer(Modifier.padding(top = h))

/** "zojuist", "12 min geleden", "3 u geleden", of datum. */
fun ago(t: Long, now: Long = System.currentTimeMillis()): String {
    val d = (now - t).coerceAtLeast(0) / 1000
    return when {
        d < 60 -> tr("zojuist")
        d < 3600 -> tr("%s min geleden", d / 60)
        d < 86400 -> tr("%s u %s min geleden", d / 3600, (d % 3600) / 60)
        else -> timeText(t)
    }
}

/** De app is Nederlands: ook op een telefoon met een andere taal Nederlandse datums ("30-11-2026 20:46"). */

fun timeText(t: Long): String = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, I18n.locale).format(Date(t))

fun severityColor(s: Severity): Color = when (s) {
    Severity.CRITICAL -> Color(0xFFD32F2F)
    Severity.DECEASED -> Color(0xFF212121)
    Severity.WARNING -> Color(0xFFE65100)
    Severity.NEEDS -> Color(0xFFA15C00)
    Severity.UNKNOWN -> Color(0xFF7E57C2)
    Severity.OK -> Color(0xFF388E3C)
}

/** Icoon per ernst, zodat ernst niet alleen in kleur zichtbaar is (spec app-usability "Betekenis niet alleen in kleur"). */
fun severityIcon(s: Severity): ImageVector = when (s) {
    Severity.CRITICAL -> Icons.Default.Error
    Severity.DECEASED -> Icons.Default.RemoveCircle
    Severity.WARNING -> Icons.Default.Warning
    Severity.NEEDS -> Icons.Default.VolunteerActivism
    Severity.UNKNOWN -> Icons.AutoMirrored.Filled.Help
    Severity.OK -> Icons.Default.CheckCircle
}

/** Ernst in woorden, voor de legenda. */
fun severityLabel(s: Severity): String = when (s) {
    Severity.CRITICAL -> tr("Zorg nodig: zwaargewond of vermist")
    Severity.DECEASED -> tr("Overleden")
    Severity.WARNING -> tr("Let op: lichtgewond")
    Severity.NEEDS -> tr("Heeft hulp nodig")
    Severity.UNKNOWN -> tr("Nog onbekend")
    Severity.OK -> tr("In orde")
}

/**
 * Statuskleur op de achtergrond. In donkere modus wordt (bijna) zwart de gewone tekstkleur en worden andere kleuren
 * lichter gemaakt ([forDark]), zodat iconen minstens 3:1 contrast hebben (WCAG 1.4.11).
 */
@Composable
fun onBackground(c: Color): Color = when {
    !LocalDarkTheme.current -> c
    c.luminance() < 0.05f -> MaterialTheme.colorScheme.onSurface
    else -> forDark(c)
}

fun forDark(c: Color): Color = lerp(c, Color.White, 0.35f)

/** Contrastverhouding volgens WCAG. */
fun contrast(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
}

fun healthColor(h: Health): Color = when (h) {
    Health.SERIOUSLY_INJURED, Health.MISSING -> Color(0xFFD32F2F)
    Health.DECEASED -> Color(0xFF212121)
    Health.LIGHTLY_INJURED -> Color(0xFFE65100)
    Health.UNKNOWN -> Color(0xFF7E57C2)
    Health.HEALTHY -> Color(0xFF388E3C)
}

fun safetyColor(s: Safety): Color = when (s) {
    Safety.UNSAFE -> Color(0xFFD32F2F)
    Safety.UNKNOWN -> Color(0xFF7E57C2)
    Safety.SAFE -> Color(0xFF388E3C)
}

fun whereaboutsColor(w: WhereaboutsKind): Color = when (w) {
    WhereaboutsKind.HOME -> Color(0xFF388E3C)
    WhereaboutsKind.MARKER, WhereaboutsKind.WITH_PERSON, WhereaboutsKind.ADDRESS -> Color(0xFF1976D2)
    WhereaboutsKind.AWAY_UNKNOWN -> Color(0xFFE65100)
    WhereaboutsKind.UNKNOWN -> Color(0xFF7E57C2)
}

fun newId(): String = java.util.UUID.randomUUID().toString()
