package org.disasterrelieveassistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.North
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.weather.Wind
import org.disasterrelieveassistant.core.weather.WindStrength

/**
 * Windvaandel (slap, half of recht uit) plus een pijltje dat wijst waar de wind heen waait. De stand zit in de vorm,
 * niet in kleur; bij weinig wind geen pijltje, want dan zegt de richting niets.
 */
@Composable
fun WindIcon(kmh: Double?, degrees: Int?, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val strength = WindStrength.of(kmh)
    Row(modifier.semantics { contentDescription = Wind.describe(kmh, degrees) }, verticalAlignment = Alignment.CenterVertically) {
        if (strength == null) return@Row
        Windsock(strength, Modifier.size(size))
        if (degrees != null && strength != WindStrength.CALM) {
            // Open-Meteo geeft waar de wind vandaan komt; het pijltje wijst de andere kant op.
            Icon(Icons.Default.North, null, Modifier.size(size * 0.7f).rotate(degrees + 180f))
        }
    }
}

@Composable
private fun Windsock(strength: WindStrength, modifier: Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier) {
        val u = size.minDimension / 24f
        drawLine(color, Offset(4 * u, 2 * u), Offset(4 * u, 23 * u), strokeWidth = 2 * u, cap = StrokeCap.Round)
        // Hoek van de vaandel t.o.v. horizontaal: hangt slap, half omhoog of staat recht uit. Draait om de onderhoek
        // van de opening, zodat hij bij weinig wind naast de paal hangt in plaats van eroverheen.
        val droop = when (strength) {
            WindStrength.CALM -> 80f
            WindStrength.MODERATE -> 35f
            WindStrength.STRONG -> 0f
        }
        rotate(droop, pivot = Offset(5 * u, 9 * u)) {
            // Taps toelopende koker: opening 7 hoog, uiteinde 3, lengte 15; drie banen, de middelste open.
            val mid = 5.5f * u
            fun band(x0: Float, x1: Float): Path {
                fun half(x: Float) = (3.5f - 2f * (x - 5f) / 15f) * u
                return Path().apply {
                    moveTo(x0 * u, mid - half(x0)); lineTo(x1 * u, mid - half(x1))
                    lineTo(x1 * u, mid + half(x1)); lineTo(x0 * u, mid + half(x0)); close()
                }
            }
            drawPath(band(5f, 10f), color)
            drawPath(band(10f, 15f), color, style = Stroke(width = 1.2f * u))
            drawPath(band(15f, 20f), color)
        }
    }
}
