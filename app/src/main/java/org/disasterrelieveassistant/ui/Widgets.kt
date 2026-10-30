package org.disasterrelieveassistant.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
    placeholder: String = "Kiezen",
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

/** Inklapbare sectie voor bijzaken onderaan een scherm. */
@Composable
fun Collapsible(title: String, open: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "Inklappen" else "Uitklappen")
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
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuleren") } },
    )
}
