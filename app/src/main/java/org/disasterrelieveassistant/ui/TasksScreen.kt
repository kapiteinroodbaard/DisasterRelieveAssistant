package org.disasterrelieveassistant.ui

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
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.StatusRequest
import org.disasterrelieveassistant.core.domain.Task
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.domain.WIP_LIMIT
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

/** Takenoverzicht (spec task-coordination) met WIP-limiet en coordinatorweergaven. */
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
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val newTasks = state.tasks.values.filter { it.status == TaskStatus.NEW }.sortedBy { it.createdAt }
    val active = state.tasks.values.filter { it.status == TaskStatus.OPEN || it.status == TaskStatus.IN_PROGRESS }.sortedWith(taskOrder)
    val done = state.tasks.values.filter { it.status == TaskStatus.DONE }.sortedByDescending { it.completedAt }
    val seen = repo.settings.flow.collectAsState().value.activitySeen
    val unseen = state.activity.count { it.at.wall > seen && it.author != me }
    Scaffold(floatingActionButton = {
        if (tab != 4) FloatingActionButton(onClick = { nav.go(Screen.TaskNew()) }) { Icon(Icons.Default.Add, "Gemeenschapstaak") }
    }) { pad ->
        Column(Modifier.padding(pad)) {
            ScrollableTabRow(tab, edgePadding = 0.dp) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Nieuw (${newTasks.size})") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Lopend (${active.size})") })
                Tab(tab == 2, { tab = 2 }, text = { Text("Mijn (${mine.size})") })
                Tab(tab == 3, { tab = 3 }, text = { Text("Klaar") })
                Tab(tab == 4, { tab = 4 }, text = { Text(if (unseen > 0) "Logboek ($unseen nieuw)" else "Logboek") })
            }
            if (tab == 4) {
                ActivityLog(repo, nav, state, me)
                return@Column
            }
            val list = when (tab) { 0 -> newTasks; 1 -> active; 2 -> mine; else -> done }
            LazyColumn(Modifier.fillMaxSize()) {
                if (tab == 0 && list.isNotEmpty()) item { Hint("Geef nieuwe meldingen een prioriteit zodat hulpverleners ze zien.", Modifier.padding(16.dp)) }
                items(list, key = { it.id }) { TaskRow(state, it) { nav.go(Screen.TaskDetail(it.id)) } }
                if (list.isEmpty()) item { Hint("Geen taken.", Modifier.padding(16.dp)) }
            }
        }
    }
}

/**
 * Hulpverleners zien hun eigen taken, de taken die ze kunnen oppakken en (ter info) de taken die al vol zijn omdat
 * anderen eraan werken; zo zien ze waar anderen mee bezig zijn.
 */
@Composable
private fun RescuerTasks(state: CommunityState, mine: List<Task>, nav: Nav) {
    val others = state.tasks.values
        .filter { (it.status == TaskStatus.OPEN || it.status == TaskStatus.IN_PROGRESS) && it !in mine }
        .sortedWith(taskOrder)
    val (busy, open) = others.partition { it.isFull }
    LazyColumn(Modifier.fillMaxSize()) {
        item { SectionTitle("Mijn taken (${mine.size}/$WIP_LIMIT)", Modifier.padding(horizontal = 16.dp)) }
        items(mine, key = { "m" + it.id }) { TaskRow(state, it) { nav.go(Screen.TaskDetail(it.id)) } }
        if (mine.isEmpty()) item { Hint("Je hebt geen lopende taken. Meld je hieronder aan voor een taak.", Modifier.padding(16.dp)) }
        if (mine.size >= WIP_LIMIT) {
            item {
                Card(Modifier.padding(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Text(
                        "Je werkt aan $WIP_LIMIT taken. Rond eerst een taak af of meld je af, dan kun je weer andere taken oppakken.",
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
fun TaskRow(state: CommunityState, t: Task, showHelpers: Boolean = false, dimmed: Boolean = false, onClick: () -> Unit) {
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
            }
        },
        modifier = Modifier.clickable(onClick = onClick).alpha(if (dimmed) 0.6f else 1f),
    )
}

/** Toewijzing boven de WIP-limiet: een taak teruggeven of de overschrijding accepteren. */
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
    val canJoin = joinable && !t.isFull && myLoad < WIP_LIMIT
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
            InfoRow("Status", Labels.taskStatus(t.status))
            InfoRow("Prioriteit", Labels.priority(t.priority))
            InfoRow("Hulpverleners", "${t.helpers.size}/${t.maxHelpers}")
            if (t.helpers.isNotEmpty()) Hint(t.helpers.joinToString { state.memberName(it) })
            address?.let { a ->
                InfoRow("Adres", a.label)
                TextButton(onClick = { nav.go(Screen.AddressDetail(a.key)) }) { Text("Adres openen") }
            }
            person?.let { p ->
                InfoRow("Voor", "${p.name} · ${whereaboutsText(state, p.whereabouts)}")
                TextButton(onClick = { nav.go(Screen.PersonDetail(p.id)) }) { Text("Persoon openen") }
            }
            InfoRow("Aangemaakt", "${timeText(t.createdAt.wall)} door ${state.memberName(t.createdBy)}")
            t.completedAt?.let { InfoRow("Afgerond", "${timeText(it.wall)} door ${state.memberName(t.completedBy)}") }
            if (t.completionNote.isNotBlank()) InfoRow("Opmerking", t.completionNote)

            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Bij WIP-limiet of volle taak grijs in plaats van verborgen, met uitleg eronder.
                if (joinable) Button(onClick = { repo.emit(TaskJoined(t.id)) }, enabled = canJoin) { Text("Aanmelden") }
                if (joined && t.status != TaskStatus.DONE) {
                    Button(onClick = { dialog = "complete" }) { Text("Afronden") }
                    OutlinedButton(onClick = { repo.emit(TaskLeft(t.id)) }) { Text("Afmelden") }
                }
                if (isAdmin && t.status != TaskStatus.DONE) {
                    OutlinedButton(onClick = { dialog = "triage" }) { Text("Prioriteren") }
                    OutlinedButton(onClick = { dialog = "assign" }) { Text("Toewijzen") }
                    if (t.helpers.isNotEmpty()) OutlinedButton(onClick = { repo.emit(StatusRequested(t.id, newId())) }) { Text("Statusupdate vragen") }
                    if (!joined) OutlinedButton(onClick = { dialog = "complete" }) { Text("Afronden") }
                }
            }
            if (!joined && !canJoin && t.status != TaskStatus.DONE && t.status != TaskStatus.NEW) {
                Hint(
                    when {
                        myLoad >= WIP_LIMIT -> "Aanmelden kan niet: je hebt al het maximum van $WIP_LIMIT taken toegewezen. Rond eerst een taak af of meld je af."
                        t.isFull -> "Deze taak is vol."
                        else -> ""
                    },
                )
            }
            if (t.status == TaskStatus.NEW) Hint("Wacht op prioriteit van de coordinator.")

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
        "triage" -> TriageDialog(t, onDismiss = { dialog = null }) { p, max -> repo.emit(TaskTriaged(t.id, p, max)); dialog = null }
        "assign" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Toewijzen aan") },
            text = {
                LazyColumn {
                    items(state.activeMembers.filter { it.id !in t.helpers }.sortedBy { it.name }) { m ->
                        val load = state.activeTasksOf(m.id).size
                        Text(
                            "${m.name} ($load/$WIP_LIMIT taken)",
                            Modifier.fillMaxWidth().clickable { repo.emit(TaskAssigned(t.id, m.id)); dialog = null }.padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Sluiten") } },
        )
    }
}

@Composable
fun TriageDialog(t: Task?, onDismiss: () -> Unit, onOk: (Int, Int) -> Unit) {
    var p by remember { mutableIntStateOf(t?.priority ?: 3) }
    var max by remember { mutableStateOf((t?.maxHelpers ?: 2).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Prioriteit en hulpverleners") },
        text = {
            Column {
                (1..5).forEach { i -> FilterChip(p == i, { p = i }, { Text(Labels.priority(i)) }) }
                OutlinedTextField(max, { max = it.filter(Char::isDigit).take(2) }, label = { Text("Maximaal aantal hulpverleners") })
            }
        },
        confirmButton = { TextButton(onClick = { onOk(p, max.toIntOrNull()?.coerceAtLeast(1) ?: 1) }) { Text("Opslaan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuleren") } },
    )
}

/** Gemeenschapstaak aanmaken door de coordinator (spec task-coordination "Taakbronnen"). */
@Composable
fun TaskNewScreen(repo: Repository, nav: Nav, lat: Double?, lon: Double?) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var triage by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("Gemeenschapstaak", nav::back)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Titel") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text("Omschrijving") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            if (lat != null && lon != null) Hint("Locatie: %.5f, %.5f".format(lat, lon))
            Button(onClick = { triage = true }, enabled = title.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Prioriteit kiezen en aanmaken") }
        }
    }
    if (triage) {
        TriageDialog(null, onDismiss = { triage = false }) { p, max ->
            val id = newId()
            repo.emitAll(listOf(TaskCreated(id, title.trim(), description.trim(), lat, lon), TaskTriaged(id, p, max)))
            triage = false
            nav.replace(Screen.TaskDetail(id))
        }
    }
}
