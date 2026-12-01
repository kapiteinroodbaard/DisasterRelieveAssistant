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
import androidx.compose.material.icons.filled.Campaign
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
import org.disasterrelieveassistant.core.event.CommunityRenamed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.DeploymentService
import org.disasterrelieveassistant.ui.map.MapTab
import org.disasterrelieveassistant.ui.map.MapPackagesScreen
import org.disasterrelieveassistant.ui.map.MarkerDetailScreen
import org.disasterrelieveassistant.ui.map.MarkerNewScreen
import org.disasterrelieveassistant.core.i18n.tr

@Composable
fun AppRoot(repo: Repository, nav: Nav, requestPermissions: () -> Unit) {
    // Aanzetten door de gebruiker heft bewust offline op (Bluetooth en wifi weer aan); de start bij het openen van de
    // app respecteert het.
    val turnOn = remember(requestPermissions) {
        { repo.settings.update { if (it.sharingOff) it.copy(shareBluetooth = true, shareWifi = true) else it }; requestPermissions() }
    }
    // Per scherm in de stack eigen bewaarde state (scrollpositie, invoer), ook als er een scherm bovenop komt.
    val holder = rememberSaveableStateHolder()
    // Hier lezen (niet alleen binnen de content-lambda's hieronder), zodat AppRoot bij elke schermwissel opnieuw
    // samenstelt en de SideEffect onderaan de state van verdwenen schermen opruimt.
    val screenKey = "${nav.stack.lastIndex}:${nav.current}"
    val scope = rememberCoroutineScope()
    val feedback = remember { Feedback(repo, SnackbarHostState(), scope) }
    val issues = rememberPhoneIssues()
    val tutorialTargets = remember { TutorialTargets() }
    CompositionLocalProvider(LocalFeedback provides feedback, LocalTutorialTargets provides tutorialTargets) { Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // Niet-blokkerende statusbalken boven elk scherm (spec peer-sync, design D8).
            // Delen met anderen uit staat als probleem in de telefoonbalk (zoals Bluetooth uit).
            if (nav.current != Screen.PhoneCheck) PhoneCheckBanner(issues) { nav.go(Screen.PhoneCheck) }
            Box(Modifier.weight(1f)) {
                holder.SaveableStateProvider(screenKey) { Screens(repo, nav, turnOn) }
                // Boven de navigatiebalk en de vaste actieknop onderaan.
                SnackbarHost(feedback.host, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
            }
        }
        // Hoogstens één blokkerende melding: eerst de eigen status, dan een toewijzing (spec app-usability).
        // Uitleg bij het eerste bezoek pas als er geen blokkerende melding openstaat.
        if (!SelfStatusGate(repo, nav)) {
            val state by repo.state.collectAsState()
            val assignment = repo.me?.let { me -> state.pendingAssignmentsOf(me).firstOrNull()?.let { it to me } }
            if (assignment != null) AssignmentDialog(repo, state, assignment.first, assignment.second)
            else TutorialHost(repo, nav)
        }
    } }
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
        Screen.Main -> MainScaffold(repo, nav, requestPermissions)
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
        Screen.Announcements -> AnnouncementsScreen(repo, nav)
        Screen.Sync -> SyncScreen(repo, nav)
        Screen.MapPackages -> MapPackagesScreen(repo, nav)
        Screen.ContactImport -> ContactImportScreen(repo, nav)
        Screen.ShareApp -> ShareAppScreen(nav)
        Screen.Settings -> SettingsScreen(repo, nav)
        Screen.PhoneCheck -> PhoneCheckScreen(nav, requestPermissions)
        Screen.Community -> CommunityScreen(repo, nav)
        Screen.Help -> HelpScreen(nav)
        Screen.About -> AboutScreen(repo, nav)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(repo: Repository, nav: Nav, turnOn: () -> Unit) {
    val tab = nav.tab
    val tabStates = rememberSaveableStateHolder()
    val state by repo.state.collectAsState()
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
    if (renaming) TextDialog(tr("Naam van de gemeenschap"), tr("Naam"), state.name.orEmpty(), onDismiss = { renaming = false }) { t ->
        if (t.isNotBlank() && t.trim() != state.name) repo.emit(CommunityRenamed(t.trim()))
        renaming = false
    }
    Scaffold(
        topBar = { CappedFontScale {
            TopAppBar(
                // Geen sync-status of -knop meer in de titelbalk: "Delen staat uit" en telefoonproblemen staan als
                // balk bovenaan, details op het scherm Gegevens delen (via Meer).
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(state.name ?: repo.pendingCommunityName ?: "Rampenhulp", maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        // Communitynaam wijzigen (spec community-identity "Communitynaam wijzigen").
                        if (isAdmin && state.name != null) IconButton(onClick = { renaming = true }) {
                            Icon(Icons.Default.Edit, tr("Naam van de gemeenschap wijzigen"), Modifier.size(20.dp))
                        }
                    }
                },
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
                        tr("Je bent toegelaten. De gegevens komen binnen zodra je telefoon bij die van een ander lid is."),
                        Modifier.padding(12.dp),
                    )
                }
            }
            tabStates.SaveableStateProvider(tab.name) {
                when (tab) {
                    Tab.NOW -> NowTab(repo, nav, turnOn)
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
        MoreItem(tr("Mededelingen"), tr("Berichten van de coordinator aan iedereen"), Icons.Default.Campaign, Screen.Announcements),
        MoreItem(tr("Weer"), tr("Verwachting, waarschuwingen, zon"), Icons.Default.Cloud, Screen.Weather),
        MoreItem(tr("Gegevens delen"), tr("Met wie en wanneer, handmatig verbinden"), Icons.Default.Sync, Screen.Sync),
        MoreItem(tr("Hulpverleners"), tr("Wie de app gebruikt: toelaten, coordinators"), Icons.Default.Groups, Screen.Members),
        MoreItem(tr("Gemeenschap"), if (isAdmin) tr("Naam, locatie, hoofdkwartier, taken tegelijk, verlaten") else tr("Gemeenschap verlaten"), Icons.Default.Home, Screen.Community),
        MoreItem(tr("Offline kaarten"), tr("Gebied downloaden en delen"), Icons.Default.Terrain, Screen.MapPackages),
        MoreItem(tr("Instellingen"), tr("Weergave, uitleg bij schermen"), Icons.Default.Settings, Screen.Settings),
        MoreItem(tr("Hulp en voorbereiding"), tr("Checklist router, installeren"), Icons.AutoMirrored.Filled.Help, Screen.Help),
        MoreItem(tr("App delen"), tr("Installeren op andere telefoons"), Icons.Default.Share, Screen.ShareApp),
        MoreItem(tr("Over Rampenhulp"), tr("Versie %s, licentie, bronnen", BuildConfig.VERSION_NAME), Icons.Default.Info, Screen.About),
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
