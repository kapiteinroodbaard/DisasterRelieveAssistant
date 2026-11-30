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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.core.domain.PeopleFilter
import org.disasterrelieveassistant.core.domain.PeopleFilter.ContactFilter
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.map.AddressIndex
import org.disasterrelieveassistant.core.i18n.tr
import org.disasterrelieveassistant.core.i18n.trn

/** Filter van het overzicht Mensen; de kaart gebruikt hetzelfde filter (spec people "Filteren op mensen"). */
object PeopleFilterHolder {
    var filter by mutableStateOf(PeopleFilter())
}

/** Klok voor "geen contact sinds": ververst elke minuut. */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); now = System.currentTimeMillis() } }
    return now
}

/** Filterpaneel: contact, gezondheid, verblijf, behoefte, groep en hulpverlener. */
@Composable
fun PeopleFilterPanel(state: CommunityState) {
    val f = PeopleFilterHolder.filter
    fun set(n: PeopleFilter) { PeopleFilterHolder.filter = n }
    @Composable
    fun ChipRow(content: @Composable () -> Unit) =
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { content() }
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        ChipRow {
            Text(tr("Contact"), style = MaterialTheme.typography.labelMedium)
            FilterChip(f.contact == ContactFilter.NEVER, { set(f.copy(contact = if (f.contact == ContactFilter.NEVER) null else ContactFilter.NEVER)) }, { Text(tr("Nooit")) })
            listOf(6, 12, 24, 48).forEach { h ->
                val on = f.contact == ContactFilter.STALE && f.contactHours == h
                FilterChip(on, { set(f.copy(contact = if (on) null else ContactFilter.STALE, contactHours = h)) }, { Text(tr("> %s uur of nooit", h)) })
            }
        }
        ChipRow {
            Text(tr("Gezondheid"), style = MaterialTheme.typography.labelMedium)
            HEALTH_ORDER.forEach { h -> FilterChip(f.health == h, { set(f.copy(health = if (f.health == h) null else h)) }, { Text(Labels.health(h)) }) }
        }
        ChipRow {
            Text(tr("Waar"), style = MaterialTheme.typography.labelMedium)
            WHEREABOUTS_ORDER.filter { it != WhereaboutsKind.MARKER }.forEach { w ->
                FilterChip(f.whereabouts == w, { set(f.copy(whereabouts = if (f.whereabouts == w) null else w, markerId = null)) }, { Text(Labels.whereabouts(w)) })
            }
            state.markers.values.filter { it.kind in SHELTER_KINDS }.sortedBy { it.name }.forEach { m ->
                val on = f.markerId == m.id
                FilterChip(on, {
                    set(if (on) f.copy(whereabouts = null, markerId = null) else f.copy(whereabouts = WhereaboutsKind.MARKER, markerId = m.id))
                }, { Text("${m.name.ifBlank { Labels.whereabouts(WhereaboutsKind.MARKER) }} (${state.peopleAt(m.id).size})") })
            }
        }
        ChipRow {
            Text(tr("Hulpvraag"), style = MaterialTheme.typography.labelMedium)
            NeedCategory.entries.forEach { c -> FilterChip(f.need == c, { set(f.copy(need = if (f.need == c) null else c)) }, { Text(Labels.need(c)) }) }
        }
        ChipRow {
            Text(tr("Groep"), style = MaterialTheme.typography.labelMedium)
            state.people.values.map { it.group }.distinct().sorted().forEach { g ->
                FilterChip(f.group == g, { set(f.copy(group = if (f.group == g) null else g)) }, { Text(if (g == Person.NO_GROUP) tr("Zonder groep") else "$g") })
            }
            FilterChip(f.helper, { set(f.copy(helper = !f.helper)) }, { Text(tr("Hulpverlener")) })
        }
        if (f.active) TextButton(onClick = { set(PeopleFilter()) }) { Text(tr("Alle filters wissen")) }
    }
}

/** Hoofdscherm Mensen (spec people "Overzicht Mensen"). */
@Composable
fun PeopleTab(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val now = rememberNow()
    val f = PeopleFilterHolder.filter
    var query by rememberSaveable { mutableStateOf("") }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val all = state.people.values
    val list = all.filter { f.matches(it, now) && (query.isBlank() || it.name.contains(query.trim(), ignoreCase = true)) }
        .sortedWith(PeopleFilter.ORDER)
    val mine = state.personOf(me)
    var addChoice by rememberSaveable { mutableStateOf(false) }
    if (addChoice) {
        AlertDialog(
            onDismissRequest = { addChoice = false },
            title = { Text(tr("Persoon toevoegen")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { addChoice = false; nav.go(Screen.PersonNew()) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Handmatig invoeren")) }
                    if (repo.state.value.isAdmin(me)) {
                        OutlinedButton(onClick = { addChoice = false; nav.go(Screen.ContactImport) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Importeren uit contacten")) }
                    }
                    // Toelaten zoeken mensen hier (spec community-identity "Toetreden via uitnodiging in persoon"); onderaan.
                    OutlinedButton(onClick = { addChoice = false; nav.go(Screen.Admit()) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Iemand toelaten tot de app")) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { addChoice = false }) { Text(tr("Annuleren")) } },
        )
    }
    Scaffold(floatingActionButton = {
        ExtendedFloatingActionButton(onClick = { addChoice = true }, modifier = Modifier.tutorialTarget("people.add"), icon = { Icon(Icons.Default.PersonAdd, null) }, text = { Text(tr("Persoon")) })
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad)) {
            item { SelfCheckCard(repo, mine, nav) }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).tutorialTarget("people.search"), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(query, { query = it }, label = { Text(tr("Naam zoeken")) }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { showFilters = !showFilters }) { Icon(Icons.Default.FilterAlt, tr("Filters"), tint = if (f.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
                }
            }
            item {
                // Snelfilters met aantallen.
                val quick = listOf(
                    Triple(tr("Zorg nodig"), PeopleFilter(care = true), f.care),
                    Triple(tr("Onbekend"), PeopleFilter(unknown = true), f.unknown),
                    Triple(tr("Geen contact > 12 uur"), PeopleFilter(contact = ContactFilter.STALE, contactHours = 12), f.contact == ContactFilter.STALE && f.contactHours == 12),
                    Triple(tr("Hulpverleners"), PeopleFilter(helper = true), f.helper),
                )
                Row(Modifier.tutorialTarget("people.quick").horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quick.forEach { (label, qf, on) ->
                        val n = all.count { qf.matches(it, now) }
                        FilterChip(on, { PeopleFilterHolder.filter = if (on) PeopleFilter() else qf }, { Text("$label ($n)") })
                    }
                }
            }
            if (showFilters) item { PeopleFilterPanel(state) }
            item {
                Text(
                    tr("%s van %s mensen", list.size, all.size) + if (f.active || query.isNotBlank()) " (gefilterd)" else "",
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(16.dp, 8.dp),
                )
            }
            itemsIndexed(list, key = { _, p -> p.id }) { i, p ->
                PersonRow(state, p, if (i == 0) Modifier.tutorialTarget("people.first") else Modifier) { nav.go(Screen.PersonDetail(p.id)) }
            }
            if (all.isEmpty()) item {
                Hint(tr("Nog niemand ingevoerd. Voer de leden van de gemeenschap in met \"Persoon\", het liefst vóór een ramp."), Modifier.padding(16.dp))
            }
            item { VSpace(80.dp) }
        }
    }
}

/** "Wie ben jij?" bovenaan Mensen zolang de gebruiker niet aan een persoon gekoppeld is (spec people "Zelfregistratie"). */
@Composable
fun SelfCheckCard(repo: Repository, mine: Person?, nav: Nav, modifier: Modifier = Modifier.padding(12.dp)) {
    if (mine != null) return
    // Vóór de eerste synchronisatie is de lijst nog onvolledig: dan zou iemand zichzelf dubbel invoeren.
    val initialSync by repo.initialSyncPending.collectAsState()
    Card(modifier.fillMaxWidth().clickable(enabled = !initialSync) { nav.go(Screen.SelfSetup) }) {
        Column(Modifier.padding(14.dp)) {
            Text(tr("Wie ben jij?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Hint(
                if (initialSync) tr("Kan zodra de gegevens binnen zijn; houd je telefoon bij die van een ander lid.")
                else tr("Zoek jezelf op of voer jezelf en je gezin in; dan kun je je eigen status doorgeven."),
            )
        }
    }
}

/**
 * "Hoe gaat het met jou?" als blokkerende popup (spec people "Zelf status doorgeven", change usability-feedback D4):
 * zolang de eigen melding verouderd is. Niet op het eigen persoonsscherm (na "Meer doorgeven") en niet tijdens de
 * zelfregistratie of de eerste synchronisatie.
 */
@Composable
fun SelfStatusGate(repo: Repository, nav: Nav): Boolean {
    val state by repo.state.collectAsState()
    val feedback = LocalFeedback.current
    val initialSync by repo.initialSyncPending.collectAsState()
    val now = rememberNow()
    val mine = repo.me?.let { state.personOf(it) } ?: return false
    val screen = nav.current
    if (initialSync || screen == Screen.SelfSetup || screen == Screen.PersonDetail(mine.id)) return false
    if (!mine.selfStatusDue(Fixed.SELF_STATUS_HOURS, now)) return false
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Card {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Hoe gaat het met jou, %s?", mine.givenName.ifBlank { mine.name }), style = MaterialTheme.typography.titleLarge)
                Text(
                    tr("Jouw laatste melding: ") + (mine.lastContact?.let { ago(it.at.wall) } ?: tr("nog niet")) +
                        tr(". Geef door hoe het gaat, zodat de coordinator weet dat je in orde bent."),
                )
                Button(onClick = {
                    feedback.pending(tr("✓ Doorgegeven: je bent in orde"), listOf(PersonHealthSet(mine.id, Health.HEALTHY), PersonContact(mine.id, ContactKind.SELF)))
                }, modifier = Modifier.fillMaxWidth()) { Text(tr("Ik ben in orde")) }
                OutlinedButton(onClick = { nav.go(Screen.PersonDetail(mine.id)) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Meer doorgeven")) }
            }
        }
    }
    return true
}

@Composable
fun PersonRow(state: CommunityState, p: Person, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // Elke persoon als tegel met afgeronde hoeken, net als de taken; het icoon staat altijd verticaal in het midden.
    Card(onClick = onClick, modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(severityIcon(p.severity), null, Modifier.size(28.dp), tint = onBackground(severityColor(p.severity)))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    if (p.isHelper) HelperBadge()
                }
                val health = if (p.health == Health.UNKNOWN) tr("Gezondheid onbekend") else Labels.health(p.health)
                val where = if (p.whereabouts.kind == WhereaboutsKind.UNKNOWN) tr("verblijf onbekend") else whereaboutsText(state, p.whereabouts)
                Text("$health · $where · ${p.groupLabel}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                if (p.openNeeds.isNotEmpty()) Text(
                    tr("Nodig: ") + p.openNeeds.joinToString { Labels.need(it.category).lowercase() },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, maxLines = 1,
                )
            }
            Text(p.lastContact?.let { ago(it.at.wall) } ?: tr("geen contact"), style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** Label "Hulpverlener" voor personen die zelf de app gebruiken. */
@Composable
fun HelperBadge() {
    Row(
        Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Badge, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(tr(" Hulpverlener"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
    }
}

/**
 * Mensen invoeren (spec people "Snelle invoer van mensen"): adres, familienaam, een voornaam per persoon, groep;
 * "Opslaan en volgende" opent meteen een leeg formulier. Met [self] voert de gebruiker zichzelf (voornaam 1) en zijn
 * gezin in; de eerste persoon wordt aan de gebruiker gekoppeld (spec people "Zelfregistratie").
 */
@Composable
fun PersonNewScreen(repo: Repository, nav: Nav, lat: Double?, lon: Double?, addressKey: String?, self: Boolean = false) {
    val state by repo.state.collectAsState()
    val feedback = LocalFeedback.current
    val settings by repo.settings.flow.collectAsState()
    val initialAddress = remember {
        addressKey?.let { state.addresses[it]?.ref }
            ?: if (lat != null && lon != null) runCatching { AddressIndex.nearest(repo, lat, lon)?.toRef() }.getOrNull() else null
    }
    var address by remember { mutableStateOf(initialAddress) }
    // Geprikt punt zonder adres in de index: label zelf invullen.
    var pinLabel by rememberSaveable { mutableStateOf("") }
    val pinned = address == null && lat != null && lon != null
    val own = remember { NameParser.split(repo.profileName) }
    var family by rememberSaveable { mutableStateOf(if (self) own.second.ifBlank { familyOf(state, address) } else familyOf(state, address)) }
    var given by rememberSaveable { mutableStateOf(if (self && own.first.isNotBlank()) listOf(own.first, "") else listOf("")) }
    var group by rememberSaveable { mutableStateOf(settings.lastGroup) }
    var customGroup by rememberSaveable { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var saved by rememberSaveable { mutableStateOf(0) }
    val names = given.filter { it.isNotBlank() }.ifEmpty { if (family.isNotBlank()) listOf("") else emptyList() }

    /** Slaat op en geeft (adressleutel, eerste persoon) terug. */
    fun save(): Pair<String?, String?> {
        val ref = address ?: if (pinned && pinLabel.isNotBlank()) AddressRef(org.disasterrelieveassistant.core.domain.AddressKeys.pinned(), pinLabel.trim(), lat!!, lon!!) else null
        var first: String? = null
        given.forEachIndexed { i, g ->
            if (g.isBlank() && !(names == listOf("") && i == 0)) return@forEachIndexed
            val id = newId()
            repo.emit(PersonAdded(id, g.trim(), family.trim(), group, address = ref))
            if (first == null) first = id
        }
        if (self) first?.let { repo.linkSelf(it) }
        repo.settings.update { it.copy(lastGroup = group) }
        return ref?.key to first
    }

    val count = given.count { it.isNotBlank() }.coerceAtLeast(if (family.isNotBlank()) 1 else 0)
    val ok = count > 0 && !(pinned && pinLabel.isBlank())
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(if (self) tr("Jij en je gezin") else tr("Mensen invoeren"), nav::back)
        Column(Modifier.weight(1f).padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (self) Hint(tr("Voornaam 1 ben jij. Voeg daaronder de gezinsleden toe die bij jou wonen."))
            if (saved > 0) Hint(tr("%s opgeslagen. Vul de volgende in.", saved))
            Heading(tr("Woonadres"))
            when {
                address != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(address!!.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    TextButton(onClick = { picking = true }) { Text(tr("Wijzigen")) }
                }
                pinned -> OutlinedTextField(
                    pinLabel, { pinLabel = it }, label = { Text(tr("Adres of naam van de plek")) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), supportingText = { Text(tr("Niet in de adreslijst; het punt op de kaart wordt gebruikt.")) },
                )
                else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { picking = true }) { Text(tr("Adres zoeken")) }
                    Hint(tr("of zonder adres opslaan"), Modifier.align(Alignment.CenterVertically))
                }
            }
            OutlinedTextField(family, { family = it }, label = { Text(tr("Familienaam")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            given.forEachIndexed { i, name ->
                OutlinedTextField(
                    name,
                    { v ->
                        val g = given.toMutableList().also { it[i] = v }
                        // Altijd één leeg veld onderaan; lege tussenvelden verdwijnen.
                        given = g.filter { it.isNotEmpty() } + ""
                    },
                    label = { Text(tr("Voornaam %s", i + 1)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(tr("Groep"), style = MaterialTheme.typography.labelMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(group == Person.NO_GROUP, { group = Person.NO_GROUP; customGroup = "" }, { Text(tr("geen")) })
                (1..12).forEach { g -> FilterChip(group == g, { group = g }, { Text("$g") }) }
                OutlinedTextField(
                    customGroup, { customGroup = it.filter(Char::isDigit).take(3); customGroup.toIntOrNull()?.let { g -> group = g } },
                    label = { Text(tr("Anders")) }, singleLine = true, modifier = Modifier.width(120.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            val where = address?.label ?: pinLabel.trim().takeIf { pinned && it.isNotEmpty() }
            Hint(if (count > 0) (if (group == Person.NO_GROUP) trn(count, "%d persoon zonder groep", "%d personen zonder groep") else trn(count, "%d persoon in Groep %d", "%d personen in Groep %d", group)) + (where?.let { tr(" op %s", it) } ?: "") else tr("Vul een familienaam en per persoon een voornaam in."))
        }
        // "Opslaan" is de hoofdactie; reeksen invoeren met "+ Nog iemand invoeren" (spec people "Snelle invoer van mensen").
        BottomActionBar {
            PrimaryAction(tr("Opslaan"), enabled = ok) {
                val (key, first) = save()
                feedback.show(trn(count, "✓ %d persoon opgeslagen", "✓ %d personen opgeslagen"))
                when {
                    // Na zelfregistratie naar Nu; daar vraagt de app meteen hoe het met je gaat.
                    self && first != null -> nav.toTab(Tab.NOW)
                    key != null -> nav.replace(Screen.AddressDetail(key))
                    first != null -> nav.replace(Screen.PersonDetail(first))
                    else -> nav.back()
                }
            }
            if (!self) OutlinedButton(onClick = {
                save()
                saved += count
                feedback.show(trn(count, "✓ %d persoon opgeslagen", "✓ %d personen opgeslagen"))
                given = listOf(""); family = ""; pinLabel = ""; address = null
            }, enabled = ok, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("+ Nog iemand invoeren")) }
        }
    }
    if (picking) AddressPickerDialog(repo, state, tr("Woonadres"), onDismiss = { picking = false }) { ref, _ ->
        address = ref
        if (family.isBlank()) family = familyOf(state, ref)
        picking = false
    }
}

/** Familienaam van de bewoners van een bestaand adres, als voorinvulling. */
private fun familyOf(state: CommunityState, ref: AddressRef?): String =
    ref?.let { state.addresses[it.key] }?.residents?.mapNotNull { state.people[it]?.familyName?.takeIf(String::isNotBlank) }
        ?.groupingBy { it }?.eachCount()?.maxByOrNull { it.value }?.key ?: ""
