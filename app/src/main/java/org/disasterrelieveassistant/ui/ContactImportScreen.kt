package org.disasterrelieveassistant.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.yield
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.core.domain.AddressKeys
import org.disasterrelieveassistant.core.domain.ContactImport
import org.disasterrelieveassistant.core.domain.ContactImport.Status
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.data.ContactMatcher
import org.disasterrelieveassistant.data.Contacts
import org.disasterrelieveassistant.data.ImportRow
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.map.AddressIndex
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Controlelijst van de contactimport; blijft bewaard zolang de app draait, zodat prikken op de kaart en terugkeren
 * het werk niet weggooit. De selectie hoort bij het contact (design D1), niet bij een zichtbare rij.
 */
object ContactImportHolder {
    /** Alle contacten met naam, alfabetisch; de adresindex wordt pas per zichtbaar contact doorzocht (design D3). */
    var entries by mutableStateOf<List<Contacts.Entry>?>(null)
    var rows by mutableStateOf<Map<Long, ImportRow>>(emptyMap())
    var selected by mutableStateOf(emptySet<Long>())

    /** Contact waarvoor de coordinator op de kaart een punt prikt (lange tik op de kaart). */
    var pinFor by mutableStateOf<ImportRow?>(null)

    /** Legt een met de hand gekozen adres vast en lost huisgenoten met hetzelfde contactadres mee op (design D5). */
    fun resolve(repo: Repository, row: ImportRow, ref: AddressRef) {
        val text = row.entry.homeAddress
        if (text != null) repo.importMemory.put(text, ref)
        val key = text?.let { ContactImport.addressTextKey(it) }
        rows = rows.mapValues { (_, r) ->
            val same = r.entry.contactId == row.entry.contactId ||
                (key != null && !r.ready && r.entry.homeAddress?.let { ContactImport.addressTextKey(it) } == key)
            if (same) r.copy(address = ref, resolved = true) else r
        }
    }

    /** Ververst de contacten en zoekresultaten; de selectie blijft staan. */
    fun reset() {
        entries = null; rows = emptyMap(); pinFor = null
    }
}

private enum class ImportFilter { WITH_ADDRESS, ALL, SELECTED }

/** Mensen importeren uit de contacten van de coordinator (spec people "Mensen importeren uit contacten", design D6). */
@Composable
fun ContactImportScreen(repo: Repository, nav: Nav) {
    val context = LocalContext.current
    val state by repo.state.collectAsState()
    val isAdmin = repo.me?.let { state.isAdmin(it) } == true
    fun granted() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    var permission by remember { mutableStateOf(granted()) }
    var asked by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> permission = ok; asked = true }
    val hasIndex = remember(state.activeMapPackages) { AddressIndex.available(repo) }
    var filter by remember { mutableStateOf(ImportFilter.WITH_ADDRESS) }
    var query by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf<ImportRow?>(null) }
    val entries = ContactImportHolder.entries
    val rows = ContactImportHolder.rows
    val selected = ContactImportHolder.selected
    val ready0 = isAdmin && hasIndex && permission

    LaunchedEffect(permission, hasIndex, entries == null) {
        if (!permission || !hasIndex || ContactImportHolder.entries != null) return@LaunchedEffect
        ContactImportHolder.entries = withContext(Dispatchers.IO) { Contacts.read(context) }
    }

    // Zonder zoekopdracht geldt het adresfilter; met een zoekopdracht worden alle contacten doorzocht (design D4).
    val searching = query.isNotBlank()
    val shown = remember(entries, filter, query, selected) {
        entries.orEmpty().filter { e ->
            val inFilter = when (filter) {
                ImportFilter.SELECTED -> e.contactId in selected
                ImportFilter.ALL -> true
                ImportFilter.WITH_ADDRESS -> searching || e.homeAddress != null
            }
            inFilter && ContactImport.matchesQuery(e.givenName, e.familyName, query)
        }
    }

    // Alleen wat in de lijst staat wordt in de adresindex opgezocht, in lijstvolgorde, in porties gepubliceerd.
    LaunchedEffect(shown, ready0) {
        if (!ready0) return@LaunchedEffect
        val todo = shown.filter { it.contactId !in ContactImportHolder.rows }
        if (todo.isEmpty()) return@LaunchedEffect
        val found = HashMap<Long, ImportRow>()
        for ((i, e) in todo.withIndex()) {
            found[e.contactId] = withContext(Dispatchers.IO) { ContactMatcher.match(repo, e) }
            if (found.size >= 25 || i == todo.lastIndex) {
                ContactImportHolder.rows = ContactImportHolder.rows + found.filterKeys { it !in ContactImportHolder.rows }
                found.clear()
            }
            yield()
        }
    }

    // "Staat al in Mensen": zelfde naam op zelfde adres in de gemeenschap of eerder in deze lijst (design D4).
    val existing = remember(state) { ContactImport.existingKeys(state) }
    val duplicates = remember(entries, rows, existing) {
        val seen = HashSet(existing)
        entries.orEmpty().mapNotNull { rows[it.contactId] }.filter { r ->
            val key = r.address?.let { ContactImport.personKey(r.entry.givenName, r.entry.familyName, it.key) } ?: return@filter false
            !seen.add(key)
        }.map { it.entry.contactId }.toSet()
    }
    val chosen = rows.values.filter { it.entry.contactId in selected && it.entry.contactId !in duplicates }
    val ready = chosen.filter { it.ready }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Mensen importeren"), nav::back) {
            if (entries != null) TextButton(onClick = { ContactImportHolder.reset() }) { Text(tr("Vernieuwen")) }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                !isAdmin -> Text(tr("Alleen een coordinator kan mensen importeren."))
                !hasIndex -> {
                    Text(tr("Importeren kan pas als er een offline kaart met adreslijst op deze telefoon staat."))
                    Hint(tr("De adressen van je contacten worden opgezocht in de offline adreslijst. Download een gebied via Offline kaarten, of houd je telefoon bij iemand die de kaart heeft."))
                    Button(onClick = { nav.go(Screen.MapPackages) }) { Text(tr("Naar Offline kaarten")) }
                }
                !permission -> {
                    Text(tr("De app leest per contact alleen voornaam, achternaam en het thuisadres. Telefoonnummers en andere gegevens worden niet gelezen."))
                    Hint(tr("Zet leden als losse personen in je contacten, met het thuisadres als \"Straat Huisnummer, Plaats\". Geïmporteerde mensen worden met alle leden gedeeld, net als met de hand ingevoerde."))
                    Button(onClick = { request.launch(Manifest.permission.READ_CONTACTS) }) { Text(tr("Toegang tot contacten geven")) }
                    if (asked) OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
                    }) { Text(tr("App-instellingen openen")) }
                }
                entries == null -> {
                    Text(tr("Contacten worden gelezen…"))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                else -> {
                    Text(tr("%s contacten · %s met adres · %s geselecteerd", entries.size, entries.count { it.homeAddress != null }, selected.size))
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        label = { Text(tr("Zoeken op naam")) }, modifier = Modifier.fillMaxWidth(),
                        trailingIcon = { if (searching) TextButton(onClick = { query = "" }) { Text(tr("Wis")) } },
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(filter == ImportFilter.WITH_ADDRESS, { filter = ImportFilter.WITH_ADDRESS }, { Text(tr("Met adres")) })
                        FilterChip(filter == ImportFilter.ALL, { filter = ImportFilter.ALL }, { Text(tr("Alle")) })
                        FilterChip(filter == ImportFilter.SELECTED, { filter = ImportFilter.SELECTED }, { Text(tr("Geselecteerd (%s)", selected.size)) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { ContactImportHolder.selected = selected + shown.filter { it.contactId !in duplicates }.map { it.contactId } },
                            enabled = shown.any { it.contactId !in selected && it.contactId !in duplicates },
                        ) { Text(tr("Selecteer alles")) }
                        OutlinedButton(onClick = { ContactImportHolder.selected = emptySet() }, enabled = selected.isNotEmpty()) { Text(tr("Wis selectie")) }
                    }
                    Button(
                        onClick = {
                            repo.emitAll(ready.map { r -> PersonAdded(newId(), r.entry.givenName, r.entry.familyName, Person.NO_GROUP, address = r.address) })
                        },
                        enabled = ready.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr("Importeer gereed (%s)", ready.size)) }
                }
            }
        }
        if (ready0 && entries != null) {
            if (shown.isEmpty()) Hint(if (entries.isEmpty()) tr("Geen contacten met een naam gevonden.") else tr("Geen contacten die hierbij passen."), Modifier.padding(16.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.contactId }) { e ->
                    val r = rows[e.contactId]
                    ImportRowItem(e, r, e.contactId in duplicates, e.contactId in selected,
                        onCheck = { on ->
                            ContactImportHolder.selected = if (on) selected + e.contactId else selected - e.contactId
                        },
                        onPick = { picking = r },
                        onPin = {
                            ContactImportHolder.pinFor = r
                            val loc = state.settings.location
                            nav.showOnMap(r?.address?.lat ?: loc?.lat ?: 52.1, r?.address?.lon ?: loc?.lon ?: 5.3)
                        },
                        onConfirm = { r?.address?.let { ContactImportHolder.resolve(repo, r, it) } },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    picking?.let { r ->
        AddressPickerDialog(repo, state, tr("Adres van %s", ContactImport.displayName(r.entry.givenName, r.entry.familyName)), onDismiss = { picking = null }) { ref, _ ->
            if (ref != null) ContactImportHolder.resolve(repo, r, ref)
            picking = null
        }
    }
}

@Composable
private fun ImportRowItem(
    e: Contacts.Entry,
    r: ImportRow?,
    duplicate: Boolean,
    checked: Boolean,
    onCheck: (Boolean) -> Unit,
    onPick: () -> Unit,
    onPin: () -> Unit,
    onConfirm: () -> Unit,
) {
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.Top) {
        Checkbox(checked && !duplicate, onCheck, enabled = !duplicate)
        Column(Modifier.weight(1f).padding(top = 12.dp, bottom = 8.dp)) {
            Text(
                ContactImport.displayName(e.givenName, e.familyName) + if (duplicate) tr(" (Al geïmporteerd)") else "",
                fontWeight = FontWeight.SemiBold, color = if (duplicate) dim else Color.Unspecified,
            )
            e.homeAddress?.let { Hint(it) }
            // Meldingen alleen bij een geselecteerd contact, om de regels compact te houden.
            if (checked && !duplicate) {
                val (text, error) = when {
                    r == null -> tr("Adres wordt opgezocht…") to false
                    r.resolved -> tr("Gekozen: %s", r.address?.label) to false
                    r.status == Status.FOUND -> tr("Gevonden: %s", r.address?.label) to false
                    r.status == Status.CHECK -> tr("Controleren: in de index staat %s", r.address?.label) to true
                    r.status == Status.NO_ADDRESS -> tr("Geen thuisadres: kies een adres of deselecteer") to true
                    else -> tr("Niet gevonden in de adreslijst: kies een adres, prik op de kaart of deselecteer") to true
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                if (r != null && !r.ready) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (r.status == Status.CHECK) TextButton(onClick = onConfirm) { Text(tr("Klopt")) }
                    TextButton(onClick = onPick) { Text(tr("Adres kiezen")) }
                    TextButton(onClick = onPin) { Text(tr("Op kaart prikken")) }
                }
            }
        }
    }
}

/** Geprikt adres voor de contactimport (lange tik op de kaart in prikmodus). */
fun pinnedImportAddress(row: ImportRow, label: String, lat: Double, lon: Double) =
    AddressRef(AddressKeys.pinned(), label.trim().ifEmpty { row.entry.homeAddress ?: "${row.entry.givenName} ${row.entry.familyName}" }, lat, lon)
