package org.disasterrelieveassistant.ui

import org.disasterrelieveassistant.core.domain.Projector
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.DEFAULT_MAX_HELPERS
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.StatusRequest
import org.disasterrelieveassistant.core.domain.Task
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.AssignmentResolved
import org.disasterrelieveassistant.core.event.PhotoRef
import org.disasterrelieveassistant.core.event.StatusRequested
import org.disasterrelieveassistant.core.event.TaskAssigned
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.event.TaskCreated
import org.disasterrelieveassistant.core.event.TaskDescriptionSet
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.TaskLeft
import org.disasterrelieveassistant.core.event.TaskTriaged
import org.disasterrelieveassistant.core.event.TaskUpdatePosted
import org.disasterrelieveassistant.data.Repository

private val taskOrder = compareBy<Task> { it.priority ?: 9 }.thenBy { it.createdAt }

fun priorityColor(p: Int?): Color = when (p) {
    1 -> Color(0xFFB71C1C); 2 -> Color(0xFFE65100); 3 -> Color(0xFFF9A825); 4 -> Color(0xFF2E7D32); 5 -> Color(0xFF546E7A)
    else -> Color(0xFF7E57C2)
}

/** Takenoverzicht (spec task-coordination) met takenlimiet en coordinatorweergaven. */
@Composable
fun TasksTab(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val isAdmin = state.isAdmin(me)
    val mine = state.activeTasksOf(me).sortedWith(taskOrder)
    val pending = state.pendingAssignmentsOf(me)
    pending.firstOrNull()?.let { AssignmentDialog(repo, state, it, me) }

    if (!isAdmin) {
        RescuerTasks(state, mine, nav)
        return
    }
    val now = rememberNow()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val requests = state.tasks.values.filter { it.status == TaskStatus.NEW }.sortedBy { it.createdAt }
    // Open: niemand mee bezig, langst wachtend eerst binnen een prioriteit, zodat de coordinator ziet wat blijft liggen.
    val open = state.tasks.values.filter { it.status == TaskStatus.OPEN }
        .sortedWith(compareBy<Task> { it.priority ?: 9 }.thenBy { it.openSince ?: it.createdAt })
    val busy = state.tasks.values.filter { it.status == TaskStatus.IN_PROGRESS }.sortedWith(taskOrder)
    val done = state.tasks.values.filter { it.status == TaskStatus.DONE }.sortedByDescending { it.completedAt }
    val seen = repo.settings.flow.collectAsState().value.activitySeen
    val unseen = state.activity.count { it.at.wall > seen && it.author != me }
    Scaffold(floatingActionButton = {
        if (tab != 5) FloatingActionButton(onClick = { nav.go(Screen.TaskNew()) }) { Icon(Icons.Default.Add, "Gemeenschapstaak") }
    }) { pad ->
        Column(Modifier.padding(pad)) {
            ScrollableTabRow(tab, edgePadding = 0.dp) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Verzoeken (${requests.size})") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Open (${open.size})") })
                Tab(tab == 2, { tab = 2 }, text = { Text("Bezig (${busy.size})") })
                Tab(tab == 3, { tab = 3 }, text = { Text("Mijn (${mine.size})") })
                Tab(tab == 4, { tab = 4 }, text = { Text("Klaar") })
                Tab(tab == 5, { tab = 5 }, text = { Text(if (unseen > 0) "Logboek ($unseen nieuw)" else "Logboek") })
            }
            if (tab == 5) {
                ActivityLog(repo, nav, state, me)
                return@Column
            }
            LazyColumn(Modifier.fillMaxSize()) {
                when (tab) {
                    0 -> {
                        item {
                            Card(Modifier.padding(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                                Text(
                                    "Verzoeken zijn nog niet zichtbaar voor hulpverleners. Kies een prioriteit, dan kunnen ze worden opgepakt.",
                                    Modifier.padding(12.dp),
                                )
                            }
                        }
                        items(requests, key = { it.id }) { t ->
                            TaskRow(state, t, note = "wacht al ${duration(now - t.createdAt.wall)}") { nav.go(Screen.TaskDetail(t.id)) }
                        }
                    }
                    1 -> {
                        item { Hint("Taken met een prioriteit waar nog niemand aan werkt. Langer dan een uur open is rood.", Modifier.padding(16.dp)) }
                        items(open, key = { it.id }) { t ->
                            val since = now - (t.openSince ?: t.createdAt).wall
                            TaskRow(state, t, note = "open sinds ${duration(since)}", noteWarning = since > STALE_OPEN_MS) { nav.go(Screen.TaskDetail(t.id)) }
                        }
                    }
                    2 -> items(busy, key = { it.id }) { TaskRow(state, it, showHelpers = true) { nav.go(Screen.TaskDetail(it.id)) } }
                    3 -> items(mine, key = { it.id }) { TaskRow(state, it) { nav.go(Screen.TaskDetail(it.id)) } }
                    else -> items(done, key = { it.id }) { TaskRow(state, it) { nav.go(Screen.TaskDetail(it.id)) } }
                }
                val empty = when (tab) { 0 -> requests; 1 -> open; 2 -> busy; 3 -> mine; else -> done }.isEmpty()
                if (empty) item { Hint(if (tab == 0) "Geen verzoeken." else "Geen taken.", Modifier.padding(16.dp)) }
            }
        }
    }
}

/** Een open taak die langer dan dit open staat valt op in het overzicht van de coordinator (design D6). */
private const val STALE_OPEN_MS = 60 * 60_000L

/** Duur als "45 min" of "1 u 30 min". */
private fun duration(ms: Long): String {
    val m = (ms.coerceAtLeast(0) / 60_000)
    return when {
        m < 60 -> "$m min"
        m < 24 * 60 -> "${m / 60} u ${m % 60} min"
        else -> "${m / (24 * 60)} d ${(m / 60) % 24} u"
    }
}

/**
 * Hulpverleners zien hun eigen taken, de taken die ze kunnen oppakken en (ter info) de taken die al vol zijn omdat
 * anderen eraan werken; zo zien ze waar anderen mee bezig zijn.
 */
@Composable
private fun RescuerTasks(state: CommunityState, mine: List<Task>, nav: Nav) {
    val limit = state.settings.taskLimit
    val others = state.tasks.values
        .filter { (it.status == TaskStatus.OPEN || it.status == TaskStatus.IN_PROGRESS) && it !in mine }
        .sortedWith(taskOrder)
    val (busy, open) = others.partition { it.isFull }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Mijn taken (${mine.size}/$limit)", Modifier.padding(horizontal = 16.dp)) }
        items(mine, key = { "m" + it.id }) { TaskRow(state, it) { nav.go(Screen.TaskDetail(it.id)) } }
        if (mine.isEmpty()) item { Hint("Je hebt geen lopende taken. Meld je hieronder aan voor een taak.", Modifier.padding(16.dp)) }
        if (mine.size >= limit) {
            item {
                Card(Modifier.padding(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Text(
                        "Je werkt aan ${mine.size} taken (de takenlimiet is $limit). Rond eerst een taak af of meld je af, dan kun je weer andere taken oppakken.",
                        Modifier.padding(12.dp),
                    )
                }
            }
        } else {
            item { SectionTitle("Kun je oppakken (${open.size})", Modifier.padding(horizontal = 16.dp)) }
            items(open, key = { it.id }) { TaskRow(state, it, showHelpers = true) { nav.go(Screen.TaskDetail(it.id)) } }
            if (open.isEmpty()) item { Hint("Er zijn nu geen taken waarvoor je je kunt aanmelden.", Modifier.padding(16.dp)) }
        }
        if (busy.isNotEmpty()) {
            item { SectionTitle("Anderen zijn bezig (${busy.size})", Modifier.padding(horizontal = 16.dp)) }
            item { Hint("Deze taken hebben al genoeg hulpverleners. Ter info: zo zie je waar anderen mee bezig zijn.", Modifier.padding(horizontal = 16.dp)) }
            items(busy, key = { "b" + it.id }) { TaskRow(state, it, showHelpers = true, dimmed = true) { nav.go(Screen.TaskDetail(it.id)) } }
        }
    }
}

@Composable
fun TaskRow(
    state: CommunityState, t: Task, showHelpers: Boolean = false, dimmed: Boolean = false,
    note: String? = null, noteWarning: Boolean = false, onClick: () -> Unit,
) {
    val group = t.personId?.let { state.people[it]?.group }
        ?: t.addressKey?.let { state.addresses[it] }?.residents?.mapNotNull { state.people[it]?.group }?.distinct()?.singleOrNull()
    ListItem(
        leadingContent = {
            Box(Modifier.size(36.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text(t.priority?.let { "P$it" } ?: "–", color = priorityColor(t.priority), fontWeight = FontWeight.Bold)
            }
        },
        headlineContent = { Text(t.title, maxLines = 2) },
        supportingContent = {
            Column {
                Text(
                    listOfNotNull(
                        Labels.taskKind(t.kind),
                        group?.let { Person.groupLabel(it) },
                        Labels.taskStatus(t.status),
                        "${t.helpers.size}/${t.maxHelpers}" + when { t.isOverbooked -> " – overboekt"; dimmed && t.isFull -> " – vol"; else -> "" },
                    ).joinToString(" · "),
                    color = if (t.isOverbooked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (showHelpers && t.helpers.isNotEmpty()) {
                    Text("Bezig: " + t.helpers.joinToString(", ") { state.memberName(it) }, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
                note?.let {
                    Text(
                        it, fontWeight = if (noteWarning) FontWeight.Bold else FontWeight.Normal,
                        color = if (noteWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        modifier = Modifier.clickable(onClick = onClick).alpha(if (dimmed) 0.6f else 1f),
    )
}

/** Toewijzing boven de takenlimiet: een taak teruggeven of de overschrijding accepteren. */
@Composable
private fun AssignmentDialog(repo: Repository, state: CommunityState, task: Task, me: String) {
    val others = state.activeTasksOf(me).filter { it.id != task.id }
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Taak aan jou toegewezen") },
        text = {
            Column {
                Text("De coordinator wees je \"${task.title}\" toe. Je werkt al aan ${others.size} taken. Geef een taak terug of accepteer ${others.size + 1} taken.")
                others.forEach { o ->
                    TextButton(onClick = { repo.emitAll(listOf(TaskLeft(o.id), AssignmentResolved(task.id, o.id))) }) {
                        Text("Teruggeven: ${o.title}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { repo.emit(AssignmentResolved(task.id)) }) { Text("Accepteren (${others.size + 1} taken)") } },
    )
}

@Composable
fun TaskDetailScreen(repo: Repository, nav: Nav, taskId: String) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val t = state.tasks[taskId]
    if (t == null) {
        Column { SubScreenBar("Taak", nav::back); Hint("Deze taak bestaat niet (meer).", Modifier.padding(16.dp)) }
        return
    }
    val isAdmin = state.isAdmin(me)
    val joined = me in t.helpers
    val myLoad = state.activeTasksOf(me).size
    val joinable = !joined && (t.status == TaskStatus.OPEN || t.status == TaskStatus.IN_PROGRESS)
    val limit = state.settings.taskLimit
    val canJoin = joinable && !t.isFull && myLoad < limit
    var dialog by remember { mutableStateOf<String?>(null) }
    var updateText by rememberSaveable { mutableStateOf("") }
    var updatePhoto by rememberSaveablePhoto()
    val pick = rememberPhotoPicker(repo, onPhoto = { updatePhoto = it })
    val address = t.addressKey?.let { state.addresses[it] }
    val person = t.personId?.let { state.people[it] }
    val openRequest = t.statusRequests.lastOrNull { me in it.recipients && it.deliveryOf(me) != StatusRequest.Delivery.ANSWERED }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(Labels.taskKind(t.kind), nav::back) {
            // De projectie volgt het actuele adres of de verblijfplaats van de persoon.
            if (t.lat != null && t.lon != null) LocationActions(nav, t.lat!!, t.lon!!, address?.label ?: t.title)
        }
        Column(Modifier.padding(horizontal = 16.dp).verticalScrollable()) {
            Text(t.title, style = MaterialTheme.typography.titleLarge)
            if (t.description.isNotBlank() || isAdmin) {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Omschrijving", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (t.description.isNotBlank()) Text(t.description)
                        else Hint("Nog geen omschrijving. Leg uit wat er precies moet gebeuren.")
                        if (isAdmin) TextButton(onClick = { dialog = "description" }) { Text(if (t.description.isBlank()) "Omschrijving toevoegen" else "Omschrijving wijzigen") }
                    }
                }
            }
            if (t.isOverbooked) {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text("${t.helpers.size}/${t.maxHelpers} – overboekt. De coordinator beslist wie blijft.", Modifier.padding(12.dp))
                }
            }
            openRequest?.let {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Text("${state.memberName(it.by)} vraagt een statusupdate (${ago(it.at.wall)}). Plaats hieronder een update.", Modifier.padding(12.dp))
                }
            }
            if (t.status == TaskStatus.NEW) {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Verzoek – wacht op prioriteit van de coordinator", fontWeight = FontWeight.Bold)
                        Text("Hulpverleners zien deze taak pas als er een prioriteit is gekozen.")
                    }
                }
            }
            if (isAdmin && t.status != TaskStatus.DONE) {
                TaskProperties(repo, state, t, onComplete = { dialog = "complete" })
            } else {
                InfoRow("Status", Labels.taskStatus(t.status))
                InfoRow("Prioriteit", Labels.priority(t.priority))
                InfoRow("Hulpverleners", "${t.helpers.size}/${t.maxHelpers}")
            }
            if (t.helpers.isNotEmpty()) Hint("Aangemeld: " + t.helpers.joinToString { state.memberName(it) })
            address?.let { a ->
                InfoRow("Adres", a.label)
                // Bij "status opnemen" pas openen als de taak op jouw naam staat, zodat de taaklimiet niet omzeild wordt.
                val locked = t.id == Projector.statusTaskId(a.key) && !joined
                TextButton(onClick = { nav.go(Screen.AddressDetail(a.key)) }, enabled = !locked) { Text("Adres openen") }
                if (locked) Hint("Zet de taak eerst op je naam om het adres op te nemen.")
            }
            person?.let { p ->
                InfoRow("Voor", "${p.name} · ${whereaboutsText(state, p.whereabouts)}")
                TextButton(onClick = { nav.go(Screen.PersonDetail(p.id)) }) { Text("Persoon openen") }
            }
            InfoRow("Aangemaakt", "${timeText(t.createdAt.wall)} door ${state.memberName(t.createdBy)}")
            t.completedAt?.let { InfoRow("Afgerond", "${timeText(it.wall)} door ${state.memberName(t.completedBy)}") }
            if (t.completionNote.isNotBlank()) InfoRow("Opmerking", t.completionNote)

            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Bij takenlimiet of volle taak grijs in plaats van verborgen, met uitleg eronder.
                if (joinable) Button(onClick = { repo.emit(TaskJoined(t.id)) }, enabled = canJoin) { Text("Aanmelden") }
                if (joined && t.status != TaskStatus.DONE) {
                    Button(onClick = { dialog = "complete" }) { Text("Afronden") }
                    OutlinedButton(onClick = { repo.emit(TaskLeft(t.id)) }) { Text("Afmelden") }
                }
                if (isAdmin && t.status != TaskStatus.DONE && t.helpers.isNotEmpty()) {
                    OutlinedButton(onClick = { repo.emit(StatusRequested(t.id, newId())) }) { Text("Statusupdate vragen") }
                }
            }
            if (!joined && !canJoin && t.status != TaskStatus.DONE && t.status != TaskStatus.NEW) {
                Hint(
                    when {
                        myLoad >= limit -> "Aanmelden kan niet: je hebt al het maximum van $limit taken tegelijk (takenlimiet). Rond eerst een taak af of meld je af."
                        t.isFull -> "Deze taak is vol."
                        else -> ""
                    },
                )
            }

            if (t.statusRequests.isNotEmpty() && isAdmin) {
                SectionTitle("Statusupdate-verzoeken")
                t.statusRequests.asReversed().forEach { r ->
                    Text("${timeText(r.at.wall)} door ${state.memberName(r.by)}", style = MaterialTheme.typography.labelMedium)
                    r.recipients.forEach { m ->
                        val d = when (r.deliveryOf(m)) {
                            StatusRequest.Delivery.NOT_RECEIVED -> "nog niet ontvangen"
                            StatusRequest.Delivery.RECEIVED -> "ontvangen"
                            StatusRequest.Delivery.ANSWERED -> "beantwoord"
                        }
                        Text("  ${state.memberName(m)} — $d")
                    }
                }
            }

            if (joined || isAdmin) {
                SectionTitle("Update plaatsen")
                OutlinedTextField(updateText, { updateText = it }, label = { Text("Update") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = pick, label = { Text(if (updatePhoto == null) "+ Foto" else "Foto toegevoegd") })
                    Button(
                        onClick = {
                            repo.emit(TaskUpdatePosted(t.id, newId(), updateText.trim(), updatePhoto))
                            updateText = ""; updatePhoto = null
                        },
                        enabled = updateText.isNotBlank() || updatePhoto != null,
                    ) { Text("Plaatsen") }
                }
            }
            SectionTitle("Updates (${t.updates.size})")
            t.updates.asReversed().forEach { u ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text(u.text)
                    u.photo?.let { p -> BlobImage(repo, p.preview, Modifier.size(120.dp).clickable { nav.go(Screen.PhotoView(p, t.title)) }) }
                    Hint("${timeText(u.at.wall)} · ${state.memberName(u.by)}")
                }
                HorizontalDivider()
            }
            VSpace(24.dp)
        }
    }

    when (dialog) {
        "complete" -> TextDialog("Taak afronden", "Afsluitende opmerking (optioneel)", allowEmpty = true, onDismiss = { dialog = null }) {
            repo.emit(TaskCompleted(t.id, it.trim())); dialog = null
        }
        "description" -> TextDialog("Omschrijving", "Wat moet er precies gebeuren?", t.description, multiline = true, allowEmpty = true, onDismiss = { dialog = null }) {
            if (it != t.description) repo.emit(TaskDescriptionSet(t.id, it))
            dialog = null
        }
    }
}

private val STATUS_COLORS = mapOf(
    TaskStatus.NEW to Color(0xFF7E57C2), TaskStatus.OPEN to Color(0xFFE65100),
    TaskStatus.IN_PROGRESS to Color(0xFF1565C0), TaskStatus.DONE to Color(0xFF2E7D32),
)
private const val MAX_HELPERS_CHOICE = 10

/** Een eigenschap met een kop en een dropdown. */
@Composable
private fun <T> PropertyDropdown(
    title: String, options: List<T>, selected: T?, label: (T) -> String, color: (T) -> Color,
    enabled: Boolean = true, placeholder: String = "Kiezen", onPick: (T) -> Unit,
) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StatusDropdown(options, selected, label, color, Modifier.fillMaxWidth(), enabled, placeholder, onPick)
    }
}

/**
 * Status, prioriteit, aantal hulpverleners en toewijzing als dropdowns voor de coordinator (spec task-coordination
 * "Taakeigenschappen als dropdown", design D7). Elke keuze wordt direct vastgelegd.
 */
@Composable
private fun TaskProperties(repo: Repository, state: CommunityState, t: Task, onComplete: () -> Unit) {
    val statuses = listOf(t.status) + when (t.status) {
        TaskStatus.NEW -> listOf(TaskStatus.OPEN, TaskStatus.DONE)
        else -> listOf(TaskStatus.DONE)
    }
    PropertyDropdown(
        "Status", statuses, t.status,
        { if (t.status == TaskStatus.NEW && it == TaskStatus.OPEN) "Open (${Labels.priority(3)})" else Labels.taskStatus(it) },
        { STATUS_COLORS.getValue(it) },
    ) { s ->
        when {
            s == t.status -> Unit
            s == TaskStatus.OPEN -> repo.emit(TaskTriaged(t.id, 3, t.maxHelpers))
            s == TaskStatus.DONE -> onComplete()
        }
    }
    PropertyDropdown("Prioriteit", (1..5).toList(), t.priority, { Labels.priority(it) }, ::priorityColor, placeholder = "Kies een prioriteit") { p ->
        if (p != t.priority) repo.emit(TaskTriaged(t.id, p, t.maxHelpers))
    }
    val outline = MaterialTheme.colorScheme.outline
    PropertyDropdown(
        "Maximaal aantal hulpverleners (${t.helpers.size} aangemeld)",
        ((1..MAX_HELPERS_CHOICE) + t.maxHelpers).distinct().sorted(), t.maxHelpers.takeIf { t.priority != null },
        { "$it" }, { outline }, enabled = t.priority != null, placeholder = "Kies eerst een prioriteit",
    ) { n -> t.priority?.let { if (n != t.maxHelpers) repo.emit(TaskTriaged(t.id, it, n)) } }
    val limit = state.settings.taskLimit
    val candidates = state.activeMembers.filter { it.id !in t.helpers }.sortedBy { it.name }
    PropertyDropdown(
        "Toewijzen", candidates, null,
        { m -> "${m.name} (${state.activeTasksOf(m.id).size}/$limit taken)" },
        { m -> if (state.activeTasksOf(m.id).size >= limit) Color(0xFFE65100) else outline },
        enabled = candidates.isNotEmpty(), placeholder = if (candidates.isEmpty()) "Iedereen is al aangemeld" else "Kies een hulpverlener",
    ) { m -> repo.emit(TaskAssigned(t.id, m.id)) }
}

/** Gemeenschapstaak aanmaken door de coordinator (spec task-coordination "Taakbronnen"). */
@Composable
fun TaskNewScreen(repo: Repository, nav: Nav, lat: Double?, lon: Double?) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableIntStateOf(3) }
    var maxHelpers by rememberSaveable { mutableIntStateOf(DEFAULT_MAX_HELPERS) }
    val outline = MaterialTheme.colorScheme.outline
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Gemeenschapstaak", nav::back)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Titel") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text("Omschrijving") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            if (lat != null && lon != null) Hint("Locatie: %.5f, %.5f".format(lat, lon))
            PropertyDropdown("Prioriteit", (1..5).toList(), priority, { Labels.priority(it) }, ::priorityColor) { priority = it }
            PropertyDropdown("Maximaal aantal hulpverleners", (1..MAX_HELPERS_CHOICE).toList(), maxHelpers, { "$it" }, { outline }) { maxHelpers = it }
            Button(
                onClick = {
                    val id = newId()
                    repo.emitAll(listOf(TaskCreated(id, title.trim(), description.trim(), lat, lon), TaskTriaged(id, priority, maxHelpers)))
                    nav.replace(Screen.TaskDetail(id))
                },
                enabled = title.isNotBlank(), modifier = Modifier.fillMaxWidth(),
            ) { Text("Aanmaken") }
        }
    }
}
