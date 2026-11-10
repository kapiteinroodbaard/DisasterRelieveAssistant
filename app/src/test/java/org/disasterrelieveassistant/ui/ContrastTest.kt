package org.disasterrelieveassistant.ui

import androidx.compose.ui.graphics.Color
import org.disasterrelieveassistant.core.domain.Severity
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Status- en prioriteitskleuren worden als icoon (en rand) getoond; tekst staat in de gewone tekstkleur. Iconen
 * moeten 3:1 contrast halen (WCAG 1.4.11), op wit en op de donkere achtergrond (spec app-usability).
 */
class ContrastTest {
    private val light = Color.White
    private val dark = DarkColors.background

    private fun check(name: String, c: Color) {
        assertTrue("$name op wit: ${contrast(c, light)}", contrast(c, light) >= 3f)
        // Zwart (overleden) wordt in donkere modus de tekstkleur; de rest lichter gemaakt.
        val onDark = if (c == Color(0xFF212121)) Color.White else forDark(c)
        assertTrue("$name donker: ${contrast(onDark, dark)}", contrast(onDark, dark) >= 3f)
    }

    @Test
    fun `statuskleuren halen 3 op 1`() {
        Severity.entries.forEach { check("ernst $it", severityColor(it)) }
        Health.entries.forEach { check("gezondheid $it", healthColor(it)) }
        Safety.entries.forEach { check("veiligheid $it", safetyColor(it)) }
        WhereaboutsKind.entries.forEach { check("verblijf $it", whereaboutsColor(it)) }
        (listOf<Int?>(null) + (1..5)).forEach { check("prioriteit $it", priorityColor(it)) }
    }

    /** Tekst op knoppen, kaarten en meldingen haalt 4,5:1 (WCAG AA), in licht en donker thema. */
    @Test
    fun `themakleuren halen 4,5 op 1`() {
        listOf("licht" to LightColors, "donker" to DarkColors).forEach { (mode, c) ->
            listOf(
                "knop" to (c.onPrimary to c.primary),
                "tekstknop" to (c.primary to c.background),
                "info" to (c.onSecondaryContainer to c.secondaryContainer),
                "waarschuwing" to (c.onTertiaryContainer to c.tertiaryContainer),
                "fout" to (c.onErrorContainer to c.errorContainer),
                "hint" to (c.onSurfaceVariant to c.background),
            ).forEach { (name, pair) ->
                val r = contrast(pair.first, pair.second)
                assertTrue("$name ($mode): $r", r >= 4.5f)
            }
        }
    }
}
