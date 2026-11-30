package org.disasterrelieveassistant.ui

import org.disasterrelieveassistant.core.domain.Projector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.TabRow
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import org.disasterrelieveassistant.core.event.TaskAssigned
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.event.TaskCreated
import org.disasterrelieveassistant.core.event.TaskDescriptionSet
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.TaskLeft
import org.disasterrelieveassistant.core.event.TaskReopened
import org.disasterrelieveassistant.core.event.TaskTriaged
import org.disasterrelieveassistant.core.event.TaskUnassigned
import org.disasterrelieveassistant.core.event.TaskUpdatePosted
import org.disasterrelieveassistant.core.domain.PRIORITY_HIGH
import org.disasterrelieveassistant.core.domain.PRIORITY_LOW
import org.disasterrelieveassistant.core.domain.PRIORITY_MEDIUM
import org.disasterrelieveassistant.core.domain.TaskKind
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr

private val taskOrder = compareBy<Task> { it.priority ?: 9 }.thenBy { it.createdAt }

fun priorityColor(p: Int?): Color = when (p) {
    // Gemiddeld donker oker in plaats van geel, zodat tekst in deze kleur 4,5:1 contrast haalt op wit (WCAG AA).
    PRIORITY_HIGH -> Color(0xFFB71C1C); PRIORITY_MEDIUM -> Color(0xFF8D6E00); PRIORITY_LOW -> Color(0xFF2E7D32)
    else -> Color(0xFF6A3FB5)
}

/** Icoon per prioriteit, zodat prioriteit niet alleen in kleur zichtbaar is (spec app-usability). */
fun priorityIcon(p: Int?) = when (p) {
    PRIORITY_HIGH -> Icons.Default.KeyboardDoubleArrowUp; PRIORITY_MEDIUM -> Icons.Default.Remove; PRIORITY_LOW -> Icons.Default.KeyboardArrowDown
    else -> Icons.AutoMirrored.Filled.HelpOutline
}

/** De drie prioriteiten, hoog eerst. */
private val PRIORITIES = listOf(PRIORITY_HIGH, PRIORITY_MEDIUM, PRIORITY_LOW)

/** Prioriteit als icoon met kort woord in de prioriteitskleur. */
@Composable
fun PriorityBadge(p: Int?) {
    val c = onBackground(priorityColor(p))
    Column(Modifier.widthIn(min = 76.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        Icon(priorityIcon(p), null, tint = c)
        Text(if (p == null) tr("Beoordelen") else Labels.priority(p), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center)
    }
}

/** Takenoverzicht (spec task-coordination) met takenlimiet en coordinatorweergaven. */
@Composable
fun TasksTab(repo: Repository, nav: Nav) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val isAdmin = state.isAdmin(me)
    val mine = state.activeTasksOf(me).sortedWith(taskOrder)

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
    var onlyMine by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    fun mineOnly(list: List<Task>) = if (onlyMine) list.filter { me in it.helpers } else list
    Scaffold(floatingActionButton = {
        if (tab != LOG) ExtendedFloatingActionButton(onClick = { nav.go(Screen.TaskNew()) }, modifier = Modifier.tutorialTarget("tasks.new"), icon = { Icon(Icons.Default.Add, null) }, text = { Text(tr("Taak")) })
    }) { pad ->
        Column(Modifier.padding(pad)) {
            // Drie vaste tabbladen, de rest in het menu (spec task-coordination "Open en bezig voor de coordinator").
            Row(verticalAlignment = Alignment.CenterVertically) {
                CappedFontScale { TabRow(tab.coerceAtMost(2), Modifier.weight(1f).tutorialTarget("tasks.tabs")) {
                    // Aantal als badge, zodat de tabnaam ook op een smalle telefoon en met grote letters past.
                    @Composable
                    fun Label(text: String, n: Int) = BadgedBox(badge = { if (n > 0) Badge { Text("$n") } }) { Text(text, maxLines = 1) }
                    Tab(tab == 0, { tab = 0 }, text = { Label(tr("Beoordelen"), requests.size) })
                    Tab(tab == 1, { tab = 1 }, text = { Label(tr("Open"), open.size) })
                    Tab(tab == 2, { tab = 2 }, text = { Label(tr("Bezig"), busy.size) })
                } }
                Box(Modifier.tutorialTarget("tasks.menu")) {
                    IconButton(onClick = { menu = true }) {
                        BadgedBox(badge = { if (unseen > 0) Badge { Text("$unseen") } }) { Icon(Icons.Default.MoreVert, tr("Afgerond en logboek")) }
                    }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text(tr("Afgerond (%s)", done.size)) }, onClick = { menu = false; tab = DONE_TAB })
                        DropdownMenuItem(text = { Text(if (unseen > 0) tr("Logboek (%s nieuw)", unseen) else tr("Logboek")) }, onClick = { menu = false; tab = LOG })
                    }
                }
            }
            if (tab >= DONE_TAB) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (tab == LOG) tr("Logboek") else tr("Afgerond"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { tab = 0 }) { Icon(Icons.Default.Close, tr("Sluiten")) }
                }
            }
            if (tab == LOG) {
                ActivityLog(repo, nav, state, me)
                return@Column
            }
            if (tab == 1 || tab == 2) {
                FilterChip(onlyMine, { onlyMine = !onlyMine }, { Text(tr("Alleen mijn taken (%s)", mine.size)) }, Modifier.padding(horizontal = 16.dp))
            }
            val shown = when (tab) { 0 -> requests; 1 -> mineOnly(open); 2 -> mineOnly(busy); else -> done }
            LazyColumn(Modifier.fillMaxSize()) {
                when (tab) {
                    0 -> {
                        item { Notice(tr("Hulpverleners zien deze taken pas als je een prioriteit kiest."), modifier = Modifier.padding(12.dp)) }
                        items(requests, key = { it.id }) { t ->
                            TaskRow(state, t, note = tr("wacht al %s", duration(now - t.createdAt.wall))) { nav.go(Screen.TaskDetail(t.id)) }
                        }
                    }
                    1 -> items(shown, key = { it.id }) { t ->
                        val since = now - (t.openSince ?: t.createdAt).wall
                        TaskRow(state, t, note = tr("open sinds %s", duration(since)), noteWarning = since > STALE_OPEN_MS) { nav.go(Screen.TaskDetail(t.id)) }
                    }
                    2 -> items(shown, key = { it.id }) { TaskRow(state, it, showHelpers = true) { nav.go(Screen.TaskDetail(it.id)) } }
                    else -> items(shown, key = { it.id }) { TaskRow(state, it) { nav.go(Screen.TaskDetail(it.id)) } }
                }
                if (shown.isEmpty()) item { Hint(if (tab == 0) tr("Niets te beoordelen.") else tr("Geen taken."), Modifier.padding(16.dp)) }
                item { VSpace(80.dp) }
            }
        }
    }
}

private const val DONE_TAB = 3
private const val LOG = 4

/** Een open taak die langer dan dit open staat valt op in het overzicht van de coordinator (design D6). */
private const val STALE_OPEN_MS = 60 * 60_000L

/** Duur als "45 min" of "1 u 30 min". */
private fun duration(ms: Long): String {
    val m = (ms.coerceAtLeast(0) / 60_000)
    return when {
        m < 60 -> tr("%s min", m)
        m < 24 * 60 -> tr("%s u %s min", m / 60, m % 60)
        else -> tr("%d d %d u", m / (24 * 60), (m / 60) % 24)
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
        item { SectionTitle(tr("Mijn taken (%s/%s)", mine.size, limit), Modifier.padding(horizontal = 16.dp).tutorialTarget("tasks.mine")) }
        items(mine, key = { "m" + it.id }) { TaskRow(state, it) { nav.go(Screen.TaskDetail(it.id)) } }
        if (mine.isEmpty()) item { Hint(tr("Je hebt nu geen taak. Kies hieronder een taak."), Modifier.padding(16.dp)) }
        if (mine.size >= limit) {
            item { Notice(tr("Je hebt al %s taken. Rond eerst een taak af, dan kun je een nieuwe oppakken.", mine.size), NoticeKind.WARNING, Modifier.padding(12.dp)) }
        } else {
            item { SectionTitle(tr("Kun je oppakken (%s)", open.size), Modifier.padding(horizontal = 16.dp).tutorialTarget("tasks.open")) }
            items(open, key = { it.id }) { TaskRow(state, it, showHelpers = true) { nav.go(Screen.TaskDetail(it.id)) } }
            if (open.isEmpty()) item { Hint(tr("Er zijn nu geen taken waarvoor je je kunt aanmelden."), Modifier.padding(16.dp)) }
        }
        if (busy.isNotEmpty()) {
            item { SectionTitle(tr("Anderen zijn bezig (%s)", busy.size), Modifier.padding(horizontal = 16.dp)) }
            item { Hint(tr("Deze taken hebben al genoeg mensen."), Modifier.padding(horizontal = 16.dp)) }
            items(busy, key = { "b" + it.id }) { TaskRow(state, it, showHelpers = true, dimmed = true) { nav.go(Screen.TaskDetail(it.id)) } }
        }
    }
}

@Composable
fun TaskRow(
    state: CommunityState, t: Task, showHelpers: Boolean = false, dimmed: Boolean = false,
    note: String? = null, noteWarning: Boolean = false,
    modifier: Modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), onClick: () -> Unit,
) {
    val now = rememberNow()
    val group = t.personId?.let { state.people[it]?.group }
        ?: t.addressKey?.let { state.addresses[it] }?.residents?.mapNotNull { state.people[it]?.group }?.distinct()?.singleOrNull()
    // Elke taak als tegel met afgeronde hoeken; de prioriteit staat altijd verticaal in het midden, rechts een > om
    // te laten zien dat de taak open te tikken is.
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().alpha(if (dimmed) 0.6f else 1f),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            PriorityBadge(t.priority)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 2)
                Text(
                    listOfNotNull(
                        Labels.taskKind(t.kind),
                        group?.let { Person.groupLabel(it) },
                        Labels.taskStatus(t.status),
                        "${t.helpers.size}/${t.maxHelpers}" + when { t.isOverbooked -> tr(" – te veel mensen"); dimmed && t.isFull -> tr(" – vol"); else -> "" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (t.isOverbooked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (t.isQuiet(now)) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.width(4.dp))
                    Text(quietText(t, now), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showHelpers && t.helpers.isNotEmpty()) {
                    Text(tr("Bezig: ") + t.helpers.joinToString(", ") { state.memberName(it) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
                note?.let {
                    Text(
                        it, style = MaterialTheme.typography.bodyMedium, fontWeight = if (noteWarning) FontWeight.Bold else FontWeight.Normal,
                        color = if (noteWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Openen"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Al 3 uur geen nieuws" bij een bezige taak zonder teken van leven van de hulpverleners. */
fun quietText(t: Task, now: Long): String {
    val hours = (t.quietFor(now) ?: 0L) / 3_600_000L
    return if (hours < 1) tr("Geen nieuws") else tr("Al %s uur geen nieuws", hours)
}

/** Toewijzing boven de takenlimiet: een taak teruggeven of de overschrijding accepteren. */
@Composable
fun AssignmentDialog(repo: Repository, state: CommunityState, task: Task, me: String) {
    val others = state.activeTasksOf(me).filter { it.id != task.id }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(tr("Taak aan jou toegewezen")) },
        text = {
            Column {
                Text(tr("De coordinator wees je \"%s\" toe. Je werkt al aan %s taken. Geef een taak terug of accepteer %s taken.", task.title, others.size, others.size + 1))
                others.forEach { o ->
                    TextButton(onClick = { repo.emitAll(listOf(TaskLeft(o.id), AssignmentResolved(task.id, o.id))) }) {
                        Text(tr("Teruggeven: %s", o.title))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { repo.emit(AssignmentResolved(task.id)) }) { Text(tr("Accepteren (%s taken)", others.size + 1)) } },
    )
}

@Composable
fun TaskDetailScreen(repo: Repository, nav: Nav, taskId: String) {
    val state by repo.state.collectAsState()
    val me = repo.me ?: return
    val t = state.tasks[taskId]
    if (t == null) {
        Column { SubScreenBar(tr("Taak"), nav::back); Hint(tr("Deze taak bestaat niet (meer)."), Modifier.padding(16.dp)) }
        return
    }
    val isAdmin = state.isAdmin(me)
    val joined = me in t.helpers
    val myLoad = state.activeTasksOf(me).size
    val now = rememberNow()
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
    val feedback = LocalFeedback.current
    // Een getypt bericht is het enige dat niet meteen wordt opgeslagen: bij teruggaan vragen wat ermee moet.
    val draft = updateText.isNotBlank() || updatePhoto != null
    fun post() {
        repo.emit(TaskUpdatePosted(t.id, newId(), updateText.trim(), updatePhoto))
        updateText = ""; updatePhoto = null
        feedback.show(tr("✓ Bericht geplaatst"))
    }
    BackHandler(enabled = draft) { dialog = "unsent" }

    Column(Modifier.fillMaxSize()) {
        SubScreenBar(Labels.taskKind(t.kind), { if (draft) dialog = "unsent" else nav.back() }) {
            // De projectie volgt het actuele adres of de verblijfplaats van de persoon.
            if (t.lat != null && t.lon != null) LocationActions(nav, t.lat!!, t.lon!!, address?.label ?: t.title)
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp).verticalScrollable()) {
            Text(person?.let { t.title.removeSuffix(" — ${it.name}") } ?: t.title, style = MaterialTheme.typography.titleLarge)
            if (t.description.isNotBlank() || isAdmin) {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(tr("Omschrijving"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (t.description.isNotBlank()) Text(t.description)
                        else Hint(tr("Nog geen omschrijving. Leg uit wat er precies moet gebeuren."))
                        if (isAdmin) TextButton(onClick = { dialog = "description" }) { Text(if (t.description.isBlank()) tr("Omschrijving toevoegen") else tr("Omschrijving wijzigen")) }
                    }
                }
            }
            if (t.isQuiet(now)) Notice(
                quietText(t, now) + if (me in t.helpers) tr(". Plaats een bericht of tik op Klaar.") else tr(". Vraag hoe het gaat."),
                NoticeKind.WARNING, Modifier.padding(vertical = 8.dp),
            )
            if (t.isOverbooked) Notice(tr("%s/%s: te veel mensen. De coordinator beslist wie blijft.", t.helpers.size, t.maxHelpers), NoticeKind.ERROR, Modifier.padding(vertical = 8.dp))
            openRequest?.let {
                Card(Modifier.fillMaxWidth().padding(vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Text(tr("%s vraagt een statusupdate (%s). Plaats hieronder een update.", state.memberName(it.by), ago(it.at.wall)), Modifier.padding(12.dp))
                }
            }
            if (t.status == TaskStatus.NEW) Notice(
                if (isAdmin) tr("Nog beoordelen – kies een prioriteit. Hulpverleners zien deze taak pas daarna.")
                else tr("Nog beoordelen – de coordinator kiest eerst een prioriteit."),
                NoticeKind.WARNING, Modifier.padding(vertical = 8.dp),
            )
            // Vaste kopjes in vaste volgorde: status, voor wie of waar, wie het doet, bericht, geschiedenis.
            // De coordinator kan een taak altijd bewerken, ook als hij klaar is (heropenen via de status); de keuzelijsten
            // hebben elk een eigen kopje.
            if (isAdmin) {
                TaskProperties(repo, state, t, onComplete = { dialog = "complete" })
            } else {
                SectionTitle(tr("Status en prioriteit"))
                InfoRow(tr("Status"), Labels.taskStatus(t.status))
                InfoRow(tr("Prioriteit"), Labels.priority(t.priority))
            }
            person?.let { p ->
                // "Hulpvraag van", niet "Voor": anders lijkt het alsof de taak aan deze persoon is gegeven.
                SectionTitle(tr("Hulpvraag van"))
                LinkText(p.name) { nav.go(Screen.PersonDetail(p.id)) }
                Hint(tr("Waar is %s nu? %s", p.givenName.ifBlank { p.name }, whereaboutsText(state, p.whereabouts)))
            }
            address?.let { a ->
                SectionTitle(tr("Adres"))
                // Bij "status opnemen" pas openen als de taak op jouw naam staat, zodat de taaklimiet niet omzeild wordt.
                if (t.id == Projector.statusTaskId(a.key) && !joined) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.label, style = MaterialTheme.typography.bodyLarge)
                    InfoButton(tr("Adres opnemen"), tr("Tik eerst op \"Ik doe dit\"; daarna kun je het adres opnemen."))
                } else LinkText(a.label) { nav.go(Screen.AddressDetail(a.key)) }
            }

            SectionTitle(tr("Hulpverleners (%s/%s)", t.helpers.size, t.maxHelpers))
            if (t.helpers.isEmpty()) Hint(tr("Nog niemand."))
            t.helpers.forEach { Text(state.memberName(it) + if (it == me) " (jij)" else "", style = MaterialTheme.typography.bodyLarge) }
            if (isAdmin && t.status != TaskStatus.DONE) AssignHelpers(repo, state, t)
            if (!joined && !canJoin && t.status != TaskStatus.DONE && t.status != TaskStatus.NEW) {
                Notice(
                    if (myLoad >= limit) tr("Je hebt al %s taken. Rond eerst een taak af.", limit) else tr("Deze taak heeft al genoeg mensen."),
                    NoticeKind.WARNING, Modifier.padding(vertical = 8.dp),
                )
            }

            if (joined || isAdmin) {
                SectionTitle(tr("Bericht plaatsen"))
                OutlinedTextField(updateText, { updateText = it }, label = { Text(tr("Bericht")) }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = pick, label = { Text(if (updatePhoto == null) tr("+ Foto") else tr("Foto toegevoegd")) })
                    Button(onClick = ::post, enabled = draft) { Text(tr("Plaatsen")) }
                }
            }
            SectionTitle(tr("Geschiedenis"))
            TaskHistory(repo, state, t, nav)
            VSpace(24.dp)
        }
        // Bij takenlimiet of volle taak grijs in plaats van verborgen, met uitleg in de inhoud.
        if (joinable) BottomActionBar {
            PrimaryAction(tr("Ik doe dit"), enabled = canJoin) {
                repo.emit(TaskJoined(t.id))
                feedback.show(tr("✓ Je doet: %s", t.title))
            }
        } else if (joined && t.status != TaskStatus.DONE) BottomActionBar {
            PrimaryAction(tr("Klaar"), icon = Icons.Default.Check) { dialog = "complete" }
            // Teruggeven: de taak komt weer in de lijst voor iemand anders (spec task-coordination "Aanmelden en afmelden").
            OutlinedButton(onClick = { dialog = "giveUp" }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Gaat me niet lukken")) }
        }
    }

    when (dialog) {
        "complete" -> TextDialog(tr("Taak afronden"), tr("Afsluitende opmerking (optioneel)"), allowEmpty = true, onDismiss = { dialog = null }) {
            repo.emit(TaskCompleted(t.id, it.trim())); dialog = null
            feedback.show(tr("✓ Taak klaar: %s", t.title))
        }
        // De reden gaat als bericht bij de taak, zodat wie hem daarna oppakt weet waarom.
        "giveUp" -> TextDialog(tr("Gaat je niet lukken?"), tr("Waarom niet? (mag leeg)"), allowEmpty = true, onDismiss = { dialog = null }) { reason ->
            val note = reason.trim().takeIf { it.isNotEmpty() }?.let { listOf(TaskUpdatePosted(t.id, newId(), tr("Gaat me niet lukken: %s", it), null)) }.orEmpty()
            feedback.pending(tr("✓ Teruggegeven: \"%s\" staat weer in de lijst voor anderen", t.title), note + TaskLeft(t.id))
            dialog = null
        }
        "unsent" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(tr("Bericht plaatsen?")) },
            text = { Text(tr("Je bericht is nog niet geplaatst. Anderen zien het pas na \"Plaatsen\".")) },
            confirmButton = { TextButton(onClick = { post(); dialog = null; nav.back() }) { Text(tr("Plaatsen")) } },
            dismissButton = {
                TextButton(onClick = { updateText = ""; updatePhoto = null; dialog = null; nav.back() }) { Text(tr("Weggooien")) }
            },
        )
        "description" -> TextDialog(tr("Omschrijving"), tr("Wat moet er precies gebeuren?"), t.description, multiline = true, allowEmpty = true, onDismiss = { dialog = null }) {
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
    enabled: Boolean = true, placeholder: String = tr("Kiezen"), onPick: (T) -> Unit,
) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 6.dp))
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
        TaskStatus.DONE -> listOf(TaskStatus.OPEN)
        else -> listOf(TaskStatus.DONE)
    }
    val feedback = LocalFeedback.current
    PropertyDropdown(
        tr("Status"), statuses, t.status,
        {
            when {
                t.status == TaskStatus.NEW && it == TaskStatus.OPEN -> tr("Open (%s)", Labels.priority(PRIORITY_MEDIUM))
                t.status == TaskStatus.DONE && it == TaskStatus.OPEN -> tr("Heropenen")
                else -> Labels.taskStatus(it)
            }
        },
        { STATUS_COLORS.getValue(it) },
    ) { s ->
        when {
            s == t.status -> Unit
            t.status == TaskStatus.DONE -> feedback.pending(tr("✓ Taak heropend: %s", t.title), listOf(TaskReopened(t.id)))
            s == TaskStatus.OPEN -> repo.emit(TaskTriaged(t.id, PRIORITY_MEDIUM, t.maxHelpers))
            s == TaskStatus.DONE -> onComplete()
        }
    }
    // Terugzetten kan alleen naar een eerdere prioriteit; een verzoek kan niet terug naar "geen prioriteit".
    val revert = t.priority?.let { TaskTriaged(t.id, it, t.maxHelpers) }
    PropertyDropdown(tr("Prioriteit"), PRIORITIES, t.priority, { Labels.priority(it) }, ::priorityColor, placeholder = tr("Kies een prioriteit")) { p ->
        if (p != t.priority) feedback.revertible(tr("✓ Prioriteit: %s", Labels.priority(p)), TaskTriaged(t.id, p, t.maxHelpers), revert)
    }
    val outline = MaterialTheme.colorScheme.outline
    PropertyDropdown(
        tr("Maximaal aantal hulpverleners"),
        ((1..MAX_HELPERS_CHOICE) + t.maxHelpers).distinct().sorted(), t.maxHelpers.takeIf { t.priority != null },
        { "$it" }, { outline }, enabled = t.priority != null, placeholder = tr("Kies eerst een prioriteit"),
    ) { n -> t.priority?.let { if (n != t.maxHelpers) feedback.revertible(tr("✓ Maximaal %s hulpverleners", n), TaskTriaged(t.id, it, n), revert) } }
}

/** Toewijzen voor de coordinator, ingeklapt: hulpverleners pakken taken zelf op, toewijzen is zelden nodig. */
@Composable
private fun AssignHelpers(repo: Repository, state: CommunityState, t: Task) {
    val feedback = LocalFeedback.current
    val limit = state.settings.taskLimit
    val me = repo.me
    var assigning by rememberSaveable(t.id) { mutableStateOf(false) }
    Collapsible(tr("Toewijzen of van de taak halen"), assigning, { assigning = !assigning }) {
        // Meerkeuzelijst: aanvinken wijst toe, uitvinken haalt iemand (ook jezelf) van de taak.
        Column {
            state.activeMembers.sortedBy { it.name }.forEach { m ->
                val on = m.id in t.helpers
                val load = state.activeTasksOf(m.id).size
                fun toggle() {
                    when {
                        !on -> feedback.pending(tr("✓ %s toegewezen", m.name), listOf(TaskAssigned(t.id, m.id)))
                        m.id == me -> feedback.pending(tr("✓ Jij bent van de taak gehaald"), listOf(TaskLeft(t.id)))
                        else -> feedback.pending(tr("✓ %s van de taak gehaald", m.name), listOf(TaskUnassigned(t.id, m.id)))
                    }
                }
                Row(Modifier.fillMaxWidth().clickable { toggle() }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(on, { toggle() })
                    Column(Modifier.weight(1f)) {
                        Text(m.name + if (m.id == me) " (jij)" else "", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            tr("%s/%s taken", load, limit) + if (!on && load >= limit) tr(" – vol") else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (!on && load >= limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Geschiedenis van een taak, nieuwste eerst: aangemaakt, wat er met de taak gebeurde (uit het logboek), berichten en
 * "gevraagd hoe het gaat" met per hulpverlener of het aankwam.
 */
@Composable
private fun TaskHistory(repo: Repository, state: CommunityState, t: Task, nav: Nav) {
    val entries = buildList<Pair<Hlc, @Composable () -> Unit>> {
        val created = if (t.kind == TaskKind.NEED) tr("vroeg om hulp") else tr("maakte de taak aan")
        add(t.createdAt to { HistoryLine("${state.memberName(t.createdBy)} $created", t.createdAt) })
        state.activity.filter { it.taskId == t.id && it.taskNote != null }.forEach { a ->
            add(a.at to { HistoryLine("${state.memberName(a.author)} ${a.taskNote}", a.at) })
        }
        t.updates.forEach { u ->
            add(u.at to {
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(state.memberName(u.by), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        if (u.text.isNotBlank()) Text(u.text, style = MaterialTheme.typography.bodyLarge)
                        u.photo?.let { p -> BlobImage(repo, p.preview, Modifier.size(120.dp).clickable { nav.go(Screen.PhotoView(p, t.title)) }) }
                        Hint(timeText(u.at.wall))
                    }
                }
            })
        }
        t.statusRequests.forEach { r ->
            add(r.at to {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text(tr("%s vroeg hoe het gaat", state.memberName(r.by)), style = MaterialTheme.typography.bodyLarge)
                    r.recipients.forEach { m ->
                        val d = when (r.deliveryOf(m)) {
                            StatusRequest.Delivery.NOT_RECEIVED -> tr("nog niet ontvangen")
                            StatusRequest.Delivery.RECEIVED -> tr("ontvangen, nog geen bericht")
                            StatusRequest.Delivery.ANSWERED -> tr("bericht geplaatst")
                        }
                        Text("${state.memberName(m)}: $d", style = MaterialTheme.typography.bodyMedium)
                    }
                    Hint(timeText(r.at.wall))
                }
            })
        }
    }.sortedByDescending { it.first }
    entries.forEach { it.second() }
}

@Composable
private fun HistoryLine(text: String, at: Hlc) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        Hint(timeText(at.wall))
    }
}

/** Gemeenschapstaak aanmaken door de coordinator (spec task-coordination "Taakbronnen"). */
@Composable
fun TaskNewScreen(repo: Repository, nav: Nav, lat: Double?, lon: Double?) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableIntStateOf(PRIORITY_MEDIUM) }
    var maxHelpers by rememberSaveable { mutableIntStateOf(DEFAULT_MAX_HELPERS) }
    val outline = MaterialTheme.colorScheme.outline
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Nieuwe taak"), nav::back)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text(tr("Titel")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text(tr("Omschrijving")) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            if (lat != null && lon != null) Hint(tr("Locatie: %.5f, %.5f").format(lat, lon))
            PropertyDropdown(tr("Prioriteit"), PRIORITIES, priority, { Labels.priority(it) }, ::priorityColor) { priority = it }
            PropertyDropdown(tr("Maximaal aantal hulpverleners"), (1..MAX_HELPERS_CHOICE).toList(), maxHelpers, { "$it" }, { outline }) { maxHelpers = it }
            Button(
                onClick = {
                    val id = newId()
                    repo.emitAll(listOf(TaskCreated(id, title.trim(), description.trim(), lat, lon), TaskTriaged(id, priority, maxHelpers)))
                    nav.replace(Screen.TaskDetail(id))
                },
                enabled = title.isNotBlank(), modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("Aanmaken")) }
        }
    }
}
