package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.BuildConfig
import org.disasterrelieveassistant.core.domain.Labels
import org.disasterrelieveassistant.core.event.CommunityRenamed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService
import org.disasterrelieveassistant.ui.map.MapTab
import org.disasterrelieveassistant.ui.map.MapPackagesScreen
import org.disasterrelieveassistant.ui.map.MarkerDetailScreen
import org.disasterrelieveassistant.ui.map.MarkerNewScreen
import kotlinx.coroutines.delay

@Composable
fun AppRoot(repo: Repository, nav: Nav, requestPermissions: () -> Unit) {
    // Per scherm in de stack eigen bewaarde state (scrollpositie, invoer), ook als er een scherm bovenop komt.
    val holder = rememberSaveableStateHolder()
    // Hier lezen (niet alleen binnen de content-lambda's hieronder), zodat AppRoot bij elke schermwissel opnieuw
    // samenstelt en de SideEffect onderaan de state van verdwenen schermen opruimt.
    val screenKey = "${nav.stack.lastIndex}:${nav.current}"
    val scope = rememberCoroutineScope()
    val feedback = remember { Feedback(repo, SnackbarHostState(), scope) }
    val issues = rememberPhoneIssues()
    val running by DeploymentService.running.collectAsState()
    // Pas na een paar seconden tonen: bij het opstarten draait de dienst nog even niet.
    var stoppedLong by remember { mutableStateOf(false) }
    LaunchedEffect(running) { stoppedLong = false; if (!running) { delay(4_000); stoppedLong = true } }
    CompositionLocalProvider(LocalFeedback provides feedback) {
        Column(Modifier.fillMaxSize()) {
            // Niet-blokkerende statusbalken boven elk scherm (spec peer-sync, design D8).
            if (stoppedLong) StatusBanner(
                "Delen met anderen staat uit", MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError,
                action = "Aanzetten", onClick = requestPermissions,
            )
            if (nav.current != Screen.PhoneCheck) PhoneCheckBanner(issues) { nav.go(Screen.PhoneCheck) }
            Box(Modifier.weight(1f)) {
                holder.SaveableStateProvider(screenKey) { Screens(repo, nav, requestPermissions) }
                // Boven de navigatiebalk en de vaste actieknop onderaan.
                SnackbarHost(feedback.host, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
            }
        }
        // Hoogstens één blokkerende melding: eerst de eigen status, dan een toewijzing (spec app-usability).
        if (!SelfStatusGate(repo, nav)) {
            val state by repo.state.collectAsState()
            repo.me?.let { me -> state.pendingAssignmentsOf(me).firstOrNull()?.let { AssignmentDialog(repo, state, it, me) } }
        }
    }
    // State van schermen die van de stack zijn gehaald vergeten; anders opent een nieuw formulier (zelfde sleutel)
    // met de invoer van de vorige keer.
    val known = remember { HashSet<String>() }
    SideEffect {
        val keys = nav.stack.mapIndexed { i, s -> "$i:$s" }.toSet()
        (known - keys).forEach { holder.removeState(it) }
        known.clear(); known += keys
    }
}

@Composable
private fun Screens(repo: Repository, nav: Nav, requestPermissions: () -> Unit) {
    when (val s = nav.current) {
        Screen.Main -> MainScaffold(repo, nav)
        Screen.Members -> MembersScreen(repo, nav)
        is Screen.MemberDetail -> MemberDetailScreen(repo, nav, s.id)
        is Screen.Admit -> AdmitScreen(repo, nav, s.personId)
        is Screen.AddressDetail -> AddressDetailScreen(repo, nav, s.key)
        is Screen.PersonDetail -> PersonDetailScreen(repo, nav, s.id)
        is Screen.PersonNew -> PersonNewScreen(repo, nav, s.lat, s.lon, s.addressKey, s.self)
        Screen.SelfSetup -> SelfSetupScreen(repo, nav)
        is Screen.TaskDetail -> TaskDetailScreen(repo, nav, s.id)
        is Screen.TaskNew -> TaskNewScreen(repo, nav, s.lat, s.lon)
        is Screen.MarkerNew -> MarkerNewScreen(repo, nav, s.lat, s.lon, s.photo)
        is Screen.MarkerDetail -> MarkerDetailScreen(repo, nav, s.id)
        is Screen.PhotoView -> PhotoViewScreen(repo, nav, s.photo, s.title)
        Screen.Weather -> WeatherScreen(repo, nav)
        Screen.Sync -> SyncScreen(repo, nav, requestPermissions)
        Screen.MapPackages -> MapPackagesScreen(repo, nav)
        Screen.ContactImport -> ContactImportScreen(repo, nav)
        Screen.ShareApp -> ShareAppScreen(nav)
        Screen.Settings -> SettingsScreen(repo, nav)
        Screen.PhoneCheck -> PhoneCheckScreen(nav)
        Screen.Community -> CommunityScreen(repo, nav)
        Screen.Help -> HelpScreen(nav)
        Screen.About -> AboutScreen(repo, nav)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(repo: Repository, nav: Nav) {
    val tab = nav.tab
    val tabStates = rememberSaveableStateHolder()
    val state by repo.state.collectAsState()
    val engine by DeploymentService.engine.collectAsState()
    val engineState = engine?.state?.collectAsState()?.value
    val me = repo.me
    val settings by repo.settings.flow.collectAsState()
    val isAdmin = me != null && state.isAdmin(me)
    var renaming by remember { mutableStateOf(false) }
    // Eén keer vragen wie de gebruiker is, zodra de community bekend is (na aanmaken, of na de eerste sync bij toetreden:
    // pas dan is de personenlijst compleet genoeg om zichzelf erin te vinden).
    val initialSync by repo.initialSyncPending.collectAsState()
    val needsSelf = me != null && state.isMember(me) && state.personOf(me) == null && !settings.selfSetupAsked && !initialSync
    LaunchedEffect(needsSelf) {
        // Het scherm zet de vlag pas bij verlaten; opnieuw lezen, want na terugkeren kan deze compositie verouderd zijn.
        // Na een toewijzing die op antwoord wacht (spec app-usability "Eén blokkerende melding tegelijk").
        if (needsSelf && !repo.settings.value.selfSetupAsked && state.pendingAssignmentsOf(me!!).isEmpty()) nav.go(Screen.SelfSetup)
    }
    if (renaming) TextDialog("Naam van de gemeenschap", "Naam", state.name.orEmpty(), onDismiss = { renaming = false }) { t ->
        if (t.isNotBlank() && t.trim() != state.name) repo.emit(CommunityRenamed(t.trim()))
        renaming = false
    }
    Scaffold(
        topBar = { CappedFontScale {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(state.name ?: repo.pendingCommunityName ?: "Rampenhulp", maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                            // Communitynaam wijzigen (spec community-identity "Communitynaam wijzigen").
                            if (isAdmin && state.name != null) IconButton(onClick = { renaming = true }) {
                                Icon(Icons.Default.Edit, "Naam van de gemeenschap wijzigen", Modifier.size(20.dp))
                            }
                        }
                        val sub = when {
                            engineState == null -> "Delen staat uit"
                            engineState.sessions.isNotEmpty() -> "Wisselt gegevens uit met ${engineState.sessions.size} ${if (engineState.sessions.size == 1) "telefoon" else "telefoons"}…"
                            engineState.lastSuccess != null -> "Bijgewerkt ${ago(engineState.lastSuccess!!.at)}"
                            else -> "Zoekt telefoons in de buurt…"
                        }
                        Text(
                            (me?.let { Labels.role(state.members[it]?.role ?: org.disasterrelieveassistant.core.event.Role.RESCUER) + " · " } ?: "") + sub,
                            style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = { IconButton(onClick = { nav.go(Screen.Sync) }) { Icon(Icons.Default.Sync, "Gegevens delen") } },
            )
        } },
        bottomBar = { CappedFontScale {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { nav.selectTab(t) },
                        icon = {
                            // Beheerders zien hoeveel verzoeken op hun prioriteit wachten (spec task-coordination).
                            val requests = if (t == Tab.NOW && me != null && state.isAdmin(me)) {
                                state.tasks.values.count { it.status == org.disasterrelieveassistant.core.domain.TaskStatus.NEW }
                            } else 0
                            androidx.compose.material3.BadgedBox(badge = { if (requests > 0) androidx.compose.material3.Badge { Text("$requests") } }) {
                                Icon(
                                    when (t) {
                                        Tab.NOW -> Icons.Default.Bolt
                                        Tab.MAP -> Icons.Default.Map
                                        Tab.TASKS -> Icons.AutoMirrored.Filled.List
                                        Tab.PEOPLE -> Icons.Default.People
                                        Tab.MORE -> Icons.Default.Menu
                                    },
                                    t.label,
                                )
                            }
                        },
                        label = { Text(t.label, maxLines = 1) },
                    )
                }
            }
        } },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (state.communityId == null) {
                Card(Modifier.fillMaxWidth().padding(8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Text(
                        "Je bent toegelaten. De gegevens komen binnen zodra je telefoon bij die van een ander lid is.",
                        Modifier.padding(12.dp),
                    )
                }
            }
            tabStates.SaveableStateProvider(tab.name) {
                when (tab) {
                    Tab.NOW -> NowTab(repo, nav)
                    Tab.MAP -> MapTab(repo, nav)
                    Tab.TASKS -> TasksTab(repo, nav)
                    Tab.PEOPLE -> PeopleTab(repo, nav)
                    Tab.MORE -> MoreTab(nav, isAdmin)
                }
            }
        }
    }
}

private data class MoreItem(val label: String, val sub: String, val icon: ImageVector, val screen: Screen)

@Composable
private fun MoreTab(nav: Nav, isAdmin: Boolean) {
    // Op hoe vaak iets tijdens een ramp nodig is (spec app-usability "Volgorde van het tabblad Meer").
    val items = listOfNotNull(
        MoreItem("Weer", "Verwachting, waarschuwingen, zon", Icons.Default.Cloud, Screen.Weather),
        MoreItem("Gegevens delen", "Met wie en wanneer, handmatig verbinden", Icons.Default.Sync, Screen.Sync),
        MoreItem("Hulpverleners", "Wie de app gebruikt: toelaten, coordinators", Icons.Default.Groups, Screen.Members),
        if (isAdmin) MoreItem("Gemeenschap", "Naam, locatie, hoofdkwartier, taken tegelijk", Icons.Default.Home, Screen.Community) else null,
        MoreItem("Offline kaarten", "Gebied downloaden en delen", Icons.Default.Terrain, Screen.MapPackages),
        MoreItem("Instellingen", "Weergave, locatie delen", Icons.Default.Settings, Screen.Settings),
        MoreItem("Hulp en voorbereiding", "Checklist router, installeren", Icons.AutoMirrored.Filled.Help, Screen.Help),
        MoreItem("App delen", "Installeren op andere telefoons", Icons.Default.Share, Screen.ShareApp),
        MoreItem("Over Rampenhulp", "Versie ${BuildConfig.VERSION_NAME}, licentie, bronnen", Icons.Default.Info, Screen.About),
    )
    LazyColumn {
        items(items) { i ->
            ListItem(
                leadingContent = { Icon(i.icon, null) },
                headlineContent = { Text(i.label) },
                supportingContent = { Text(i.sub) },
                modifier = Modifier.clickable { nav.go(i.screen) },
            )
        }
    }
}
