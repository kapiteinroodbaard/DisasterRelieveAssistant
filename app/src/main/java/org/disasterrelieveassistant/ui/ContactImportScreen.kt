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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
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

/**
 * Controlelijst van de contactimport; blijft bewaard zolang de app draait, zodat prikken op de kaart en terugkeren
 * het werk niet weggooit.
 */
object ContactImportHolder {
    var rows by mutableStateOf<List<ImportRow>?>(null)
    var unchecked by mutableStateOf(emptySet<Long>())

    /** Contact waarvoor de coordinator op de kaart een punt prikt (lange tik op de kaart). */
    var pinFor by mutableStateOf<ImportRow?>(null)

    /** Legt een met de hand gekozen adres vast en lost huisgenoten met hetzelfde contactadres mee op (design D5). */
    fun resolve(repo: Repository, row: ImportRow, ref: AddressRef) {
        val text = row.entry.homeAddress
        if (text != null) repo.importMemory.put(text, ref)
        val key = text?.let { ContactImport.addressTextKey(it) }
        rows = rows?.map { r ->
            val same = r.entry.contactId == row.entry.contactId ||
                (key != null && !r.ready && r.entry.homeAddress?.let { ContactImport.addressTextKey(it) } == key)
            if (same) r.copy(address = ref, resolved = true) else r
        }
    }

    fun reset() {
        rows = null; unchecked = emptySet(); pinFor = null
    }
}

private enum class ImportFilter(val label: String) { ALL("Alle"), TODO("Te doen"), READY("Gereed") }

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
    var progress by remember { mutableStateOf(0 to 0) }
    var filter by remember { mutableStateOf(ImportFilter.ALL) }
    var picking by remember { mutableStateOf<ImportRow?>(null) }
    val rows = ContactImportHolder.rows

    LaunchedEffect(permission, hasIndex, rows == null) {
        if (!permission || !hasIndex || ContactImportHolder.rows != null) return@LaunchedEffect
        ContactImportHolder.rows = withContext(Dispatchers.IO) {
            val entries = Contacts.read(context)
            entries.mapIndexed { i, e -> ContactMatcher.match(repo, e).also { progress = i + 1 to entries.size } }
        }
    }

    // "Staat al in Mensen": zelfde naam op zelfde adres in de gemeenschap of eerder in deze lijst (design D4).
    val existing = remember(state) { ContactImport.existingKeys(state) }
    val duplicates = remember(rows, existing) {
        val seen = HashSet(existing)
        rows.orEmpty().filter { r ->
            val key = r.address?.let { ContactImport.personKey(r.entry.givenName, r.entry.familyName, it.key) } ?: return@filter false
            !seen.add(key)
        }.map { it.entry.contactId }.toSet()
    }
    fun importable(r: ImportRow) = r.ready && r.entry.contactId !in duplicates && r.entry.contactId !in ContactImportHolder.unchecked
    val ready = rows.orEmpty().filter(::importable)

    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Mensen importeren", nav::back) {
            if (rows != null) TextButton(onClick = { ContactImportHolder.reset(); progress = 0 to 0 }) { Text("Vernieuwen") }
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                !isAdmin -> Text("Alleen een coordinator kan mensen importeren.")
                !hasIndex -> {
                    Text("Importeren kan pas als er een kaartpakket met adresindex op dit toestel staat.")
                    Hint("De adressen van je contacten worden opgezocht in de offline adresindex. Download een gebied via Kaartpakketten of synchroniseer met een lid dat de kaart heeft.")
                    Button(onClick = { nav.go(Screen.MapPackages) }) { Text("Naar Kaartpakketten") }
                }
                !permission -> {
                    Text("De app leest per contact alleen voornaam, achternaam en het thuisadres. Telefoonnummers en andere gegevens worden niet gelezen.")
                    Hint("Zet leden als losse personen in je contacten, met het thuisadres als \"Straat Huisnummer, Plaats\". Geïmporteerde mensen worden met alle leden gedeeld, net als met de hand ingevoerde.")
                    Button(onClick = { request.launch(Manifest.permission.READ_CONTACTS) }) { Text("Toegang tot contacten geven") }
                    if (asked) OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
                    }) { Text("App-instellingen openen") }
                }
                rows == null -> {
                    Text("Contacten worden opgezocht in de adresindex… ${progress.first} van ${progress.second}")
                    LinearProgressIndicator(progress = { if (progress.second == 0) 0f else progress.first / progress.second.toFloat() }, modifier = Modifier.fillMaxWidth())
                }
                else -> {
                    val todo = rows.count { !it.ready && it.entry.contactId !in duplicates && it.entry.contactId !in ContactImportHolder.unchecked }
                    Text("${rows.size} contacten · ${ready.size} gereed · $todo te doen · ${duplicates.size} staan al in Mensen")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ImportFilter.entries.forEach { f -> FilterChip(filter == f, { filter = f }, { Text(f.label) }) }
                    }
                    Button(
                        onClick = {
                            repo.emitAll(ready.map { r -> PersonAdded(newId(), r.entry.givenName, r.entry.familyName, Person.NO_GROUP, address = r.address) })
                        },
                        enabled = ready.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Importeer gereed (${ready.size})") }
                }
            }
        }
        if (isAdmin && hasIndex && permission && rows != null) {
            val shown = rows.filter { r ->
                when (filter) {
                    ImportFilter.ALL -> true
                    ImportFilter.TODO -> !r.ready && r.entry.contactId !in duplicates && r.entry.contactId !in ContactImportHolder.unchecked
                    ImportFilter.READY -> importable(r)
                }
            }
            if (rows.isEmpty()) Hint("Geen contacten met een naam gevonden.", Modifier.padding(16.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.entry.contactId }) { r ->
                    ImportRowItem(r, r.entry.contactId in duplicates, r.entry.contactId !in ContactImportHolder.unchecked,
                        onCheck = { on ->
                            val id = r.entry.contactId
                            ContactImportHolder.unchecked = if (on) ContactImportHolder.unchecked - id else ContactImportHolder.unchecked + id
                        },
                        onPick = { picking = r },
                        onPin = {
                            ContactImportHolder.pinFor = r
                            val loc = state.settings.location
                            nav.showOnMap(r.address?.lat ?: loc?.lat ?: 52.1, r.address?.lon ?: loc?.lon ?: 5.3)
                        },
                        onConfirm = { r.address?.let { ContactImportHolder.resolve(repo, r, it) } },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    picking?.let { r ->
        AddressPickerDialog(repo, state, "Adres van ${r.entry.givenName} ${r.entry.familyName}", onDismiss = { picking = null }) { ref, _ ->
            if (ref != null) ContactImportHolder.resolve(repo, r, ref)
            picking = null
        }
    }
}

@Composable
private fun ImportRowItem(
    r: ImportRow,
    duplicate: Boolean,
    checked: Boolean,
    onCheck: (Boolean) -> Unit,
    onPick: () -> Unit,
    onPin: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Checkbox(checked && !duplicate, onCheck, enabled = !duplicate)
        Column(Modifier.weight(1f).padding(top = 4.dp)) {
            Text("${r.entry.givenName} ${r.entry.familyName}".trim(), fontWeight = FontWeight.SemiBold)
            Hint(r.entry.homeAddress ?: "geen thuisadres in de contacten")
            val (text, error) = when {
                duplicate -> "Staat al in Mensen" to false
                r.resolved -> "Gekozen: ${r.address?.label}" to false
                r.status == Status.FOUND -> "Gevonden: ${r.address?.label}" to false
                r.status == Status.CHECK -> "Controleren: in de index staat ${r.address?.label}" to true
                r.status == Status.NO_ADDRESS -> "Geen thuisadres: kies een adres of vink uit" to true
                else -> "Niet gevonden in de adresindex: kies een adres, prik op de kaart of vink uit" to true
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = if (error && checked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            if (!duplicate && checked && !r.ready) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (r.status == Status.CHECK) TextButton(onClick = onConfirm) { Text("Klopt") }
                TextButton(onClick = onPick) { Text("Adres kiezen") }
                TextButton(onClick = onPin) { Text("Op kaart prikken") }
            }
        }
    }
}

/** Geprikt adres voor de contactimport (lange tik op de kaart in prikmodus). */
fun pinnedImportAddress(row: ImportRow, label: String, lat: Double, lon: Double) =
    AddressRef(AddressKeys.pinned(), label.trim().ifEmpty { row.entry.homeAddress ?: "${row.entry.givenName} ${row.entry.familyName}" }, lat, lon)
