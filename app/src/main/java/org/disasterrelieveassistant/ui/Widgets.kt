package org.disasterrelieveassistant.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Info
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.i18n.tr

fun Modifier.verticalScrollable(): Modifier = composed { verticalScroll(rememberScrollState()) }

/** Genummerde stap op een scherm voor gebruik onder stress. */
@Composable
fun StepTitle(n: Int, text: String) {
    Text("$n. $text", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
}

/**
 * Statuskeuze als dropdown (change usability-feedback, design D1): het veld toont de gekozen waarde in zijn
 * statuskleur, het menu alle opties met hun kleur.
 */
@Composable
fun <T> StatusDropdown(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    color: (T) -> Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = tr("Kiezen"),
    onPick: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        val c = selected?.let(color) ?: MaterialTheme.colorScheme.outline
        OutlinedButton(
            onClick = { open = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            border = BorderStroke(1.5.dp, c),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Box(Modifier.size(14.dp).background(c, CircleShape))
            Text(
                "  " + (selected?.let(label) ?: placeholder), Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface,
            )
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(open, { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(label(o), fontWeight = if (o == selected) FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon = { Box(Modifier.size(14.dp).background(color(o), CircleShape)) },
                    trailingIcon = { if (o == selected) Icon(Icons.Default.Check, null) },
                    onClick = { open = false; onPick(o) },
                )
            }
        }
    }
}

/**
 * Grote keuzeknoppen in een raster: alle opties tegelijk zichtbaar, de gekozen optie gevuld in zijn statuskleur.
 * [compact] maakt de knoppen lager, voor meerdere personen op één scherm.
 */
@Composable
fun <T> ChoiceGrid(
    options: List<T>,
    columns: Int,
    selected: T?,
    label: (T) -> String,
    color: (T) -> Color,
    compact: Boolean = false,
    onPick: (T) -> Unit,
) {
    val height = if (compact) 40.dp else 52.dp
    val padding = PaddingValues(horizontal = if (compact) 6.dp else 10.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { o ->
                    val c = color(o)
                    val modifier = Modifier.weight(1f).heightIn(min = height)
                    if (o == selected) {
                        Button(
                            onClick = { onPick(o) }, modifier = modifier, contentPadding = padding,
                            colors = ButtonDefaults.buttonColors(containerColor = c, contentColor = Color.White),
                        ) {
                            Icon(Icons.Default.Check, null, Modifier.size(16.dp))
                            Text(" " + label(o), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onPick(o) }, modifier = modifier, contentPadding = padding,
                            border = BorderStroke(1.dp, c.copy(alpha = 0.6f)),
                        ) {
                            Text(label(o), color = onBackground(c), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** "i"-knop achter een kopje: uitleg die niet altijd in beeld hoeft, in een dialoog. */
@Composable
fun InfoButton(title: String, text: String) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(Icons.Outlined.Info, tr("Uitleg: %s", title), tint = MaterialTheme.colorScheme.primary) }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onClick = { open = false }) { Text(tr("Sluiten")) } },
    )
}

/**
 * Eén instelling in een vast patroon (zoals op het scherm Gemeenschap): kopje (groter dan de waarde), optioneel een
 * "i" met uitleg, de huidige waarde, eventuele extra inhoud en één knop om te wijzigen.
 */
@Composable
fun SettingRow(
    title: String,
    value: String,
    changeLabel: String = tr("Wijzigen"),
    info: String? = null,
    extra: @Composable () -> Unit = {},
    onChange: (() -> Unit)?,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            info?.let { InfoButton(title, it) }
        }
        if (value.isNotEmpty()) Text(value, style = MaterialTheme.typography.bodyLarge)
        extra()
        onChange?.let { OutlinedButton(onClick = it, modifier = Modifier.heightIn(min = 48.dp)) { Text(changeLabel) } }
    }
}

/** Inklapbare sectie voor bijzaken onderaan een scherm. */
@Composable
fun Collapsible(title: String, open: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) tr("Inklappen") else tr("Uitklappen"))
    }
    if (open) Column(Modifier.padding(bottom = 8.dp)) { content() }
}

/** Dialoog met één tekstveld. */
@Composable
fun TextDialog(
    title: String,
    label: String,
    initial: String = "",
    multiline: Boolean = false,
    allowEmpty: Boolean = false,
    onDismiss: () -> Unit,
    onOk: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, label = { Text(label) }, singleLine = !multiline, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onOk(text.trim()) }, enabled = allowEmpty || text.isNotBlank()) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Annuleren")) } },
    )
}

/**
 * Hoofdactie vast onderaan het scherm, over de volle breedte (spec app-usability "Hoofdactie altijd zichtbaar").
 * Zet hem als laatste kind in een kolom waarvan de inhoud erboven `Modifier.weight(1f)` heeft.
 */
@Composable
fun BottomActionBar(content: @Composable ColumnScope.() -> Unit) {
    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Grote knop voor de [BottomActionBar]. */
@Composable
fun PrimaryAction(text: String, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        icon?.let { Icon(it, null); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** Soort [Notice]: bepaalt kleur en icoon. */
enum class NoticeKind { INFO, WARNING, ERROR }

/**
 * Informatie die nodig is om verder te kunnen, als gekleurde kaart met icoon in plaats van kleine grijze tekst
 * (spec app-usability "Leesbare tekst").
 */
@Composable
fun Notice(text: String, kind: NoticeKind = NoticeKind.INFO, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = when (kind) {
        NoticeKind.INFO -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Default.Info)
        NoticeKind.WARNING -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Icons.Default.Warning)
        NoticeKind.ERROR -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, Icons.Default.Warning)
    }
    Surface(modifier.fillMaxWidth(), color = bg, contentColor = fg, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/**
 * Ernst als icoon met woorden in de ernstkleur, bovenaan persoon- en adreskaart. Met [needs] noemt "Heeft hulp nodig"
 * wat er nodig is, zodat niemand een hulpvraag voor een verwonding aanziet.
 */
@Composable
fun SeverityLine(s: org.disasterrelieveassistant.core.domain.Severity, needs: List<org.disasterrelieveassistant.core.domain.Need> = emptyList()) {
    val c = onBackground(severityColor(s))
    val label = if (s == org.disasterrelieveassistant.core.domain.Severity.NEEDS && needs.isNotEmpty()) {
        severityLabel(s) + ": " + needs.map { org.disasterrelieveassistant.core.domain.Labels.need(it.category).lowercase() }.distinct().joinToString(", ")
    } else severityLabel(s)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(severityIcon(s), null, Modifier.size(20.dp), tint = c)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

/**
 * Begrenst de lettervergroting voor balken met een vaste hoogte (bovenbalk, navigatiebalk, tabbladen), zodat tekst
 * daar niet wordt afgesneden; de inhoud van het scherm schaalt gewoon mee (spec app-usability "Leesbare tekst").
 */
@Composable
fun CappedFontScale(max: Float = 1.15f, content: @Composable () -> Unit) {
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, d.fontScale.coerceAtMost(max)),
        content = content,
    )
}

/** Tekst als link (onderstreept, in de accentkleur), minstens 48dp hoog aantikbaar (spec app-usability "Aanraakdoelen"). */
@Composable
fun LinkText(text: String, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary,
        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
        modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onClick).wrapContentHeight(Alignment.CenterVertically),
    )
}
