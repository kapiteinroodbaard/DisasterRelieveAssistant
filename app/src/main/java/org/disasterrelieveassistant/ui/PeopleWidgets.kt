package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.IndexAddress
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.Whereabouts
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.NeedAdded
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonWhereaboutsSet
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.map.AddressIndex
import org.disasterrelieveassistant.core.i18n.tr

/** Kaartpins die als verblijfplaats kunnen dienen (spec map-markers "Opvangplekken als verblijfplaats"). */
val SHELTER_KINDS = setOf("shelter", "assembly", "first_aid")

val HEALTH_ORDER = listOf(Health.HEALTHY, Health.LIGHTLY_INJURED, Health.SERIOUSLY_INJURED, Health.MISSING, Health.DECEASED, Health.UNKNOWN)
val WHEREABOUTS_ORDER = listOf(
    WhereaboutsKind.HOME, WhereaboutsKind.MARKER, WhereaboutsKind.WITH_PERSON,
    WhereaboutsKind.ADDRESS, WhereaboutsKind.AWAY_UNKNOWN, WhereaboutsKind.UNKNOWN,
)

/** Adres uit de offline adresindex als [AddressRef] (design D1). */
fun org.disasterrelieveassistant.map.Address.toRef() = toIndex().toRef()

fun org.disasterrelieveassistant.map.Address.toIndex() = IndexAddress(street, number, postcode, city, lat, lon)

/** Verblijf als korte tekst: "Thuis", "Sporthal", "bij Ria Jansen" … met toelichting. */
fun whereaboutsText(state: CommunityState, w: Whereabouts): String {
    val base = when (w.kind) {
        WhereaboutsKind.MARKER -> state.markers[w.markerId]?.let { it.name.ifBlank { Labels.whereabouts(w.kind) } } ?: Labels.whereabouts(w.kind)
        WhereaboutsKind.WITH_PERSON -> tr("Bij %s", state.personName(w.withPersonId))
        WhereaboutsKind.ADDRESS -> w.address?.label ?: Labels.whereabouts(w.kind)
        else -> Labels.whereabouts(w.kind)
    }
    return base + if (w.note.isNotBlank()) " (${w.note})" else ""
}

fun contactText(state: CommunityState, p: Person): String =
    p.lastContact?.let { "${ago(it.at.wall)} · ${Labels.contact(it.kind).lowercase()} (${state.memberName(it.by)})" } ?: tr("nog geen contact")

/**
 * Gezondheid en verblijf van één persoon, elk als dropdown. Verblijf op een opvangplek, bij iemand of op een ander adres
 * opent een kiezer.
 */
@Composable
fun PersonStatusEditor(repo: Repository, state: CommunityState, p: Person) {
    var picker by remember { mutableStateOf<WhereaboutsKind?>(null) }
    val feedback = LocalFeedback.current
    val who = p.givenName.ifBlank { p.name }
    val w = p.whereabouts
    val revertWhere = PersonWhereaboutsSet(p.id, w.kind, markerId = w.markerId, withPersonId = w.withPersonId, address = w.address, note = w.note)
    fun setWhere(e: PersonWhereaboutsSet) = feedback.revertible("✓ $who: ${whereaboutsText(state, Whereabouts(e.kind, e.markerId, e.withPersonId, e.address, e.note))}", e, revertWhere)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(tr("Gezondheid"), style = MaterialTheme.typography.labelLarge)
        StatusDropdown(HEALTH_ORDER, p.health, Labels::health, ::healthColor, Modifier.fillMaxWidth()) { h ->
            if (h != p.health) feedback.revertible("✓ $who: ${Labels.health(h).lowercase()}", PersonHealthSet(p.id, h), PersonHealthSet(p.id, p.health))
        }
        Text(tr("Waar is %s nu? ", p.givenName.ifBlank { p.name }) + whereaboutsText(state, p.whereabouts), style = MaterialTheme.typography.labelLarge)
        StatusDropdown(WHEREABOUTS_ORDER, p.whereabouts.kind, Labels::whereabouts, ::whereaboutsColor, Modifier.fillMaxWidth()) { k ->
            when (k) {
                WhereaboutsKind.MARKER, WhereaboutsKind.WITH_PERSON, WhereaboutsKind.ADDRESS -> picker = k
                else -> if (k != p.whereabouts.kind) setWhere(PersonWhereaboutsSet(p.id, k))
            }
        }
    }
    when (picker) {
        WhereaboutsKind.MARKER -> MarkerPickerDialog(state, onDismiss = { picker = null }) { id, note ->
            setWhere(PersonWhereaboutsSet(p.id, WhereaboutsKind.MARKER, markerId = id, note = note)); picker = null
        }
        WhereaboutsKind.WITH_PERSON -> PersonPickerDialog(state, tr("Verblijft bij"), exclude = p.id, onDismiss = { picker = null }) { other ->
            setWhere(PersonWhereaboutsSet(p.id, WhereaboutsKind.WITH_PERSON, withPersonId = other.id)); picker = null
        }
        WhereaboutsKind.ADDRESS -> AddressPickerDialog(repo, state, tr("Verblijft op adres"), allowFreeText = true, onDismiss = { picker = null }) { ref, note ->
            setWhere(PersonWhereaboutsSet(p.id, WhereaboutsKind.ADDRESS, address = ref, note = note)); picker = null
        }
        else -> Unit
    }
}

/** Opvang-, verzamel- of EHBO-pin kiezen, met optionele toelichting. */
@Composable
fun MarkerPickerDialog(state: CommunityState, onDismiss: () -> Unit, onPick: (String, String) -> Unit) {
    val shelters = state.markers.values.filter { it.kind in SHELTER_KINDS }.sortedBy { it.name }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Opvangplek kiezen")) },
        text = {
            if (shelters.isEmpty()) {
                Text(tr("Er is nog geen opvangplek, verzamelpunt of EHBO-post op de kaart. Houd de kaart lang ingedrukt en kies \"Iets op de kaart zetten\"."))
            } else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(shelters, key = { it.id }) { m ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(m.id, "") }.padding(vertical = 10.dp)) {
                        Text(m.name.ifBlank { org.disasterrelieveassistant.core.domain.MarkerKinds.byId(m.kind).label })
                        Hint(tr("%s · %s aanwezig", org.disasterrelieveassistant.core.domain.MarkerKinds.byId(m.kind).label, state.peopleAt(m.id).size))
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Annuleren")) } },
    )
}

/** Persoon zoeken op naam; personen waarvoor [likely] waar is staan bovenaan. */
@Composable
fun PersonPickerDialog(
    state: CommunityState, title: String, exclude: String? = null, likely: (Person) -> Boolean = { false },
    onDismiss: () -> Unit, onPick: (Person) -> Unit,
) {
    var q by remember { mutableStateOf("") }
    val hits = state.people.values.filter { it.id != exclude && (q.isBlank() || it.name.contains(q.trim(), ignoreCase = true)) }
        .sortedWith(compareByDescending(likely).thenBy { it.name.lowercase() }).take(50)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, label = { Text(tr("Naam zoeken")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(hits, key = { it.id }) { p ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(p) }.padding(vertical = 10.dp)) {
                            Text(p.name)
                            p.address?.let { Hint(it.label) }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Annuleren")) } },
    )
}

/**
 * Adres kiezen: bestaande adressen in de gemeenschap ("zelfde adres als"), de offline adresindex, of (met
 * [allowFreeText]) alleen een tekst zonder positie. Geeft de verwijzing en een eventuele vrije tekst terug.
 */
@Composable
fun AddressPickerDialog(
    repo: Repository,
    state: CommunityState,
    title: String,
    allowFreeText: Boolean = false,
    onDismiss: () -> Unit,
    onPick: (AddressRef?, String) -> Unit,
) {
    var q by remember { mutableStateOf("") }
    val known = state.addresses.values.filter { q.isBlank() || it.label.contains(q.trim(), ignoreCase = true) ||
        it.residents.any { id -> state.personName(id).contains(q.trim(), ignoreCase = true) } }
        .sortedBy { it.label }.take(20)
    val index = remember(q) { if (q.trim().length >= 2) runCatching { AddressIndex.search(repo, q.trim(), 20) }.getOrDefault(emptyList()) else emptyList() }
        .map { it.toRef() }.filter { ref -> known.none { it.key == ref.key } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(q, { q = it }, label = { Text(tr("Straat en huisnummer, of naam")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    if (known.isNotEmpty()) item { SectionTitle(tr("In de gemeenschap")) }
                    items(known, key = { "k" + it.key }) { a ->
                        Column(Modifier.fillMaxWidth().clickable { onPick(a.ref, "") }.padding(vertical = 10.dp)) {
                            Text(a.label)
                            Hint(tr("Zelfde adres als ") + a.residents.joinToString { state.personName(it) })
                        }
                        HorizontalDivider()
                    }
                    if (index.isNotEmpty()) item { SectionTitle(tr("Adreslijst")) }
                    items(index, key = { "i" + it.key }) { ref ->
                        Text(ref.label, Modifier.fillMaxWidth().clickable { onPick(ref, "") }.padding(vertical = 12.dp))
                        HorizontalDivider()
                    }
                    if (q.trim().length >= 2 && index.isEmpty() && known.isEmpty()) item {
                        Hint(tr("Niet gevonden. Staat het adres niet in de adreslijst? Houd dan de kaart lang ingedrukt op de woning en kies \"Persoon toevoegen\"."))
                    }
                }
            }
        },
        confirmButton = {
            if (allowFreeText) TextButton(onClick = { onPick(null, q.trim()) }, enabled = q.isNotBlank()) { Text(tr("Alleen als tekst")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Annuleren")) } },
    )
}

/** Behoefte melden voor een persoon (spec people "Behoeften en hulpaanbod per persoon"). */
@Composable
fun NeedDialog(repo: Repository, p: Person, onDismiss: () -> Unit) {
    val feedback = LocalFeedback.current
    var category by remember { mutableStateOf<NeedCategory?>(null) }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Hulpvraag voor %s", p.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceGrid(NeedCategory.entries, 2, category, Labels::need, { Color(0xFFF57C00) }, compact = true) { category = it }
                OutlinedTextField(text, { text = it }, label = { Text(tr("Wat is er nodig?")) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                repo.emit(NeedAdded(newId(), p.id, category!!, text.trim().ifBlank { Labels.need(category!!) }))
                feedback.show(tr("✓ Hulpvraag gemeld voor %s", p.givenName.ifBlank { p.name }))
                onDismiss()
            }, enabled = category != null) {
                Text(tr("Hulp vragen"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Annuleren")) } },
    )
}
