package org.disasterrelieveassistant.ui.map

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.Severity
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.ui.SectionTitle
import org.disasterrelieveassistant.ui.openGeo
import org.disasterrelieveassistant.ui.severityColor
import org.disasterrelieveassistant.ui.severityIcon
import org.disasterrelieveassistant.ui.severityLabel
import org.disasterrelieveassistant.core.i18n.tr

/** Legenda bij de kaart: huissymbolen, ernstkleuren, hulpverleners, taken en hoofdkwartier. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapLegendSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Legenda"), style = MaterialTheme.typography.titleLarge)
            SectionTitle(tr("Huizen"))
            val gray = MaterialTheme.colorScheme.onSurface
            LegendRow({ HouseMark(gray, fill = 1f) }, tr("Bewoond: er is iemand thuis"))
            LegendRow({ HouseMark(gray, fill = 0.5f) }, tr("Deels bekend"))
            LegendRow({ HouseMark(gray, fill = 0f) }, tr("Verlaten: niemand thuis"))
            LegendRow({ HouseMark(gray, fill = 1f, question = true) }, tr("Onbekend: nog niet bezocht"))
            LegendRow({ CountMark() }, tr("Getal: zoveel mensen zijn er nu"))
            SectionTitle(tr("Kleur van een huis of persoon"))
            listOf(Severity.CRITICAL, Severity.WARNING, Severity.NEEDS, Severity.UNKNOWN, Severity.OK, Severity.DECEASED).forEach { s ->
                LegendRow({ Icon(severityIcon(s), null, tint = severityColor(s)) }, severityLabel(s))
            }
            SectionTitle(tr("Mensen met de app"))
            LegendRow({ Dot(Color(0xFF1565C0)) }, tr("Jij"))
            LegendRow({ Dot(Color(0xFF2E7D32)) }, tr("Andere hulpverlener"))
            LegendRow({ Dot(Color(0xFF9E9E9E)) }, tr("Grijs: positie is oud of delen staat uit"))
            SectionTitle(tr("Overig"))
            LegendRow({ SquareMark(Color(0xFF6A1B9A), "T") }, tr("Taak op deze plek"))
            LegendRow({ SquareMark(Color(0xFF0D47A1), "HQ") }, tr("Hoofdkwartier"))
        }
    }
}

/** Paneel bij een tik op het hoofdkwartier; blijft staan tot de gebruiker het sluit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeadquartersSheet(hq: HeadquartersRef, onDismiss: () -> Unit) {
    val context: Context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(hq.name.ifBlank { tr("Hoofdkwartier") }, style = MaterialTheme.typography.titleLarge)
            Text(hq.label, style = MaterialTheme.typography.bodyLarge)
            Button(onClick = { openGeo(context, hq.lat, hq.lon, hq.name.ifBlank { tr("Hoofdkwartier") }) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Navigeren")) }
        }
    }
}

@Composable
private fun LegendRow(mark: @Composable () -> Unit, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { mark() }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun HouseMark(c: Color, fill: Float, question: Boolean = false) {
    Canvas(Modifier.size(28.dp)) {
        val r = size.minDimension / 2 - 2f
        when {
            fill >= 1f -> drawCircle(c, r)
            fill > 0f -> drawArc(c, 90f, 180f, true, topLeft = Offset(center.x - r, center.y - r), size = Size(2 * r, 2 * r))
        }
        drawCircle(c, r, style = Stroke(width = 4f))
    }
    if (question) Text("?", color = MaterialTheme.colorScheme.surface, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun CountMark() {
    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(22.dp)) { drawCircle(Color(0xFF212121)) }
        Text("3", color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Dot(c: Color) {
    Canvas(Modifier.size(16.dp)) { drawCircle(Color.White); drawCircle(c, size.minDimension / 2 - 3f) }
}

@Composable
private fun SquareMark(c: Color, label: String) {
    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(28.dp)) { drawRoundRect(c, cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)) }
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}
