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

@Composable
fun AppRoot(repo: Repository, nav: Nav, requestPermissions: () -> Unit) {
    // Per scherm in de stack eigen bewaarde state (scrollpositie, invoer), ook als er een scherm bovenop komt.
    val holder = rememberSaveableStateHolder()
    holder.SaveableStateProvider("${nav.stack.lastIndex}:${nav.current}") { Screens(repo, nav, requestPermissions) }
    SelfStatusGate(repo, nav)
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
    RadioCheckDialog()
    // Eén keer vragen wie de gebruiker is, zodra de community bekend is (na aanmaken, of na de eerste sync bij toetreden:
    // pas dan is de personenlijst compleet genoeg om zichzelf erin te vinden).
    val initialSync by repo.initialSyncPending.collectAsState()
    val needsSelf = me != null && state.isMember(me) && state.personOf(me) == null && !settings.selfSetupAsked && !initialSync
    LaunchedEffect(needsSelf) {
        // Het scherm zet de vlag pas bij verlaten; opnieuw lezen, want na terugkeren kan deze compositie verouderd zijn.
        if (needsSelf && !repo.settings.value.selfSetupAsked) nav.go(Screen.SelfSetup)
    }
    if (renaming) TextDialog("Naam van de community", "Naam", state.name.orEmpty(), onDismiss = { renaming = false }) { t ->
        if (t.isNotBlank() && t.trim() != state.name) repo.emit(CommunityRenamed(t.trim()))
        renaming = false
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(state.name ?: repo.pendingCommunityName ?: "Rampenhulp", maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                            // Communitynaam wijzigen (spec community-identity "Communitynaam wijzigen").
                            if (isAdmin && state.name != null) IconButton(onClick = { renaming = true }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Edit, "Naam van de community wijzigen", Modifier.size(18.dp))
                            }
                        }
                        val sub = when {
                            engineState == null -> "Inzet gestopt"
                            engineState.sessions.isNotEmpty() -> "Synchroniseert met ${engineState.sessions.size}…"
                            engineState.lastSuccess != null -> "Laatste sync ${ago(engineState.lastSuccess!!.at)}"
                            else -> "Zoekt naar andere toestellen…"
                        }
                        Text(
                            (me?.let { Labels.role(state.members[it]?.role ?: org.disasterrelieveassistant.core.event.Role.RESCUER) + " · " } ?: "") + sub,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                },
                actions = { IconButton(onClick = { nav.go(Screen.Sync) }) { Icon(Icons.Default.Sync, "Synchronisatie") } },
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { nav.selectTab(t) },
                        icon = {
                            // Beheerders zien hoeveel verzoeken op hun prioriteit wachten (spec task-coordination).
                            val requests = if (t == Tab.TASKS && me != null && state.isAdmin(me)) {
                                state.tasks.values.count { it.status == org.disasterrelieveassistant.core.domain.TaskStatus.NEW }
                            } else 0
                            androidx.compose.material3.BadgedBox(badge = { if (requests > 0) androidx.compose.material3.Badge { Text("$requests") } }) {
                                Icon(
                                    when (t) {
                                        Tab.MAP -> Icons.Default.Map
                                        Tab.TASKS -> Icons.AutoMirrored.Filled.List
                                        Tab.PEOPLE -> Icons.Default.People
                                        Tab.MORE -> Icons.Default.Menu
                                    },
                                    t.label,
                                )
                            }
                        },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (state.communityId == null) {
                Card(Modifier.fillMaxWidth().padding(8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Text(
                        "Je bent toegelaten. De gegevens van de community komen binnen zodra je toestel synchroniseert met een ander lid (zelfde wifi of dichtbij).",
                        Modifier.padding(12.dp),
                    )
                }
            }
            tabStates.SaveableStateProvider(tab.name) {
                when (tab) {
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
    val items = listOfNotNull(
        MoreItem("Hulpverleners", "Wie de app gebruikt: toelaten, rollen", Icons.Default.Groups, Screen.Members),
        if (isAdmin) MoreItem("Gemeenschap", "Naam, locatie, hoofdkwartier, takenlimiet", Icons.Default.Home, Screen.Community) else null,
        MoreItem("Weer", "Verwachting, waarschuwingen, zon", Icons.Default.Cloud, Screen.Weather),
        MoreItem("Synchronisatie", "Status, peers, handmatig verbinden", Icons.Default.Sync, Screen.Sync),
        MoreItem("Kaartpakketten", "Gebied downloaden en delen", Icons.Default.Terrain, Screen.MapPackages),
        MoreItem("App delen", "Installeren op andere telefoons", Icons.Default.Share, Screen.ShareApp),
        MoreItem("Instellingen", "Weergave, locatie delen", Icons.Default.Settings, Screen.Settings),
        MoreItem("Hulp en voorbereiding", "Checklist router, installeren", Icons.AutoMirrored.Filled.Help, Screen.Help),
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
