package org.disasterrelieveassistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.composed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.DuplicateDetector
import org.disasterrelieveassistant.core.domain.House
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.HouseCreated
import org.disasterrelieveassistant.core.event.HousesMerged
import org.disasterrelieveassistant.core.event.PersonInit
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.data.Repository

/** Filters voor de coordinator (spec households "Filteren voor de coordinator"); gedeeld door kaart en lijst. */
data class HouseFilter(
    val group: Int? = null,
    val safety: Safety? = null,
    val health: Health? = null,
    val openRequests: Boolean = false,
) {
    fun matches(h: House) =
        (group == null || h.group == group) &&
            (safety == null || h.safety == safety) &&
            (health == null || h.persons.any { it.health == health }) &&
            (!openRequests || h.helpRequests.isNotEmpty())

    val active get() = this != HouseFilter()
}

object HouseFilterHolder {
    var filter by mutableStateOf(HouseFilter())
}

@Composable
fun HouseFilterBar(state: CommunityState) {
    var f by remember { mutableStateOf(HouseFilterHolder.filter) }
    fun set(n: HouseFilter) { f = n; HouseFilterHolder.filter = n }
    val groups = state.houses.values.map { it.group }.distinct().sorted()
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { g -> FilterChip(f.group == g, { set(f.copy(group = if (f.group == g) null else g)) }, { Text("Groep $g") }) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(f.openRequests, { set(f.copy(openRequests = !f.openRequests)) }, { Text("Open hulpvraag") })
            Safety.entries.forEach { s -> FilterChip(f.safety == s, { set(f.copy(safety = if (f.safety == s) null else s)) }, { Text(Labels.safety(s)) }) }
            Health.entries.forEach { h -> FilterChip(f.health == h, { set(f.copy(health = if (f.health == h) null else h)) }, { Text(Labels.health(h)) }) }
        }
    }
}

@Composable
fun HousesTab(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val isAdmin = state.isAdmin(me)
    val filter = HouseFilterHolder.filter
    val houses = state.houses.values.filter { filter.matches(it) }
        .sortedWith(compareByDescending<House> { it.severity.rank }.thenBy { it.group }.thenBy { it.address })
    val dups = if (isAdmin) DuplicateDetector.candidates(state) else emptyList()
    Column(Modifier.fillMaxSize()) {
        HouseFilterBar(state)
        LazyColumn(Modifier.fillMaxSize()) {
            if (dups.isNotEmpty()) {
                item { SectionTitle("Mogelijk dubbel (${dups.size})", Modifier.padding(horizontal = 16.dp)) }
                items(dups, key = { "dup-${it.first.id}-${it.second.id}" }) { (a, b) ->
                    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Groep ${a.group}: \"${a.address}\" en \"${b.address}\" liggen binnen enkele meters.")
                            Hint("${a.persons.joinToString { it.name }} / ${b.persons.joinToString { it.name }}")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { repo.emit(HousesMerged(a.id, b.id)) }) { Text("Samenvoegen") }
                                OutlinedButton(onClick = { nav.go(Screen.HouseDetail(a.id)) }) { Text("Bekijken") }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "${houses.size} van ${state.houses.size} huizen" + if (filter.active) " (gefilterd)" else "",
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(16.dp, 8.dp),
                )
            }
            items(houses, key = { it.id }) { h -> HouseRow(h) { nav.go(Screen.HouseDetail(h.id)) } }
            if (state.houses.isEmpty()) {
                item { Hint("Nog geen huizen. Houd de kaart lang ingedrukt op een woning om een huis toe te voegen.", Modifier.padding(16.dp)) }
            }
        }
    }
}

@Composable
fun HouseRow(h: House, onClick: () -> Unit) {
    ListItem(
        leadingContent = { Box(Modifier.size(18.dp).background(onBackground(severityColor(h.severity)), CircleShape)) },
        headlineContent = { Text(h.address.ifBlank { "Huis zonder adres" }) },
        supportingContent = {
            Text(
                "Groep ${h.group} · ${Labels.safety(h.safety)} · " +
                    h.persons.joinToString { "${it.name.substringBefore(' ')} (${Labels.health(it.health).lowercase()})" } +
                    (if (h.helpRequests.isNotEmpty()) " · ${h.helpRequests.size} hulpvraag" else ""),
                maxLines = 2,
            )
        },
        trailingContent = { Text(h.lastContact?.let { ago(it.at) } ?: "geen contact", style = MaterialTheme.typography.labelSmall) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Snel een huis invoeren (spec households "Huis toevoegen"). */
@Composable
fun HouseNewScreen(repo: Repository, nav: Nav, lat: Double, lon: Double, suggestedAddress: String?) {
    val settings by repo.settings.flow.collectAsState()
    var address by rememberSaveable { mutableStateOf(suggestedAddress ?: "") }
    var group by rememberSaveable { mutableStateOf(settings.lastGroup) }
    var family by rememberSaveable { mutableStateOf("") }
    // Eén veld per voornaam; er staat altijd een leeg veld onderaan voor de volgende bewoner.
    var given by rememberSaveable { mutableStateOf(listOf("")) }
    var customGroup by rememberSaveable { mutableStateOf("") }
    val parsed = given.filter { it.isNotBlank() }.map { NameParser.join(it, family) }
        .ifEmpty { listOfNotNull(family.trim().takeIf { it.isNotEmpty() }) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Huis toevoegen", nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(address, { address = it }, label = { Text("Adres") }, modifier = Modifier.fillMaxWidth())
            Text("Groep", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                (1..12).forEach { g ->
                    FilterChip(group == g, { group = g }, { Text("$g") })
                }
                OutlinedTextField(
                    customGroup, { customGroup = it.filter(Char::isDigit).take(3); customGroup.toIntOrNull()?.let { g -> group = g } },
                    label = { Text("Anders") }, singleLine = true, modifier = Modifier.size(width = 96.dp, height = 60.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Text("Bewoners", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                family, { family = it }, label = { Text("Familienaam") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Bijv. Jansen") },
            )
            given.forEachIndexed { i, name ->
                OutlinedTextField(
                    name,
                    { v ->
                        val next = given.toMutableList().also { it[i] = v }
                        // Lege velden opruimen, behalve één leeg veld onderaan.
                        given = next.filter { it.isNotEmpty() } + ""
                    },
                    label = { Text("Voornaam bewoner ${i + 1}") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
            Hint(if (parsed.isNotEmpty()) "Bewoners: " + parsed.joinToString() else "Vul de familienaam in en per gezinslid een voornaam.")
            Hint("Locatie: %.5f, %.5f".format(lat, lon))
            Button(
                onClick = {
                    val id = newId()
                    repo.emit(HouseCreated(id, lat, lon, address.trim(), group, parsed.map { PersonInit(newId(), it) }))
                    repo.settings.update { it.copy(lastGroup = group) }
                    nav.replace(Screen.HouseDetail(id))
                },
                enabled = address.isNotBlank() || parsed.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Opslaan") }
        }
    }
}

fun Modifier.verticalScrollable(): Modifier = composed { verticalScroll(rememberScrollState()) }
