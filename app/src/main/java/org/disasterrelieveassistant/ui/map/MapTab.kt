package org.disasterrelieveassistant.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.MarkerKinds
import org.disasterrelieveassistant.core.domain.Occupancy
import org.disasterrelieveassistant.core.domain.TaskKind
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.location.LocationRecord
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.map.Address
import org.disasterrelieveassistant.map.AddressIndex
import org.disasterrelieveassistant.map.MapPackages
import org.disasterrelieveassistant.map.PlaceSearch
import org.disasterrelieveassistant.ui.PeopleFilterPanel
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.ui.ContactImportHolder
import org.disasterrelieveassistant.ui.pinnedImportAddress
import org.disasterrelieveassistant.ui.LocalDarkTheme
import org.disasterrelieveassistant.ui.PeopleFilterHolder
import org.disasterrelieveassistant.ui.SHELTER_KINDS
import org.disasterrelieveassistant.ui.Nav
import org.disasterrelieveassistant.ui.Notice
import org.disasterrelieveassistant.ui.NoticeKind
import org.disasterrelieveassistant.ui.MapWeatherButton
import org.disasterrelieveassistant.ui.WeatherSummaryCard
import org.disasterrelieveassistant.ui.Screen
import org.disasterrelieveassistant.ui.rememberNow
import org.disasterrelieveassistant.ui.ago
import org.disasterrelieveassistant.ui.loadBlobBitmap
import org.disasterrelieveassistant.ui.severityColor
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.iconAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.iconImage
import org.maplibre.android.style.layers.PropertyFactory.iconOpacity
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textAnchor
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textOffset
import org.maplibre.android.style.layers.PropertyFactory.textOptional
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import org.disasterrelieveassistant.core.i18n.tr

private const val SRC_ADDRESSES = "dra-addresses"
private const val SRC_MARKERS = "dra-markers"
private const val SRC_MEMBERS = "dra-members"
private const val SRC_TASKS = "dra-tasks"
private const val SRC_HQ = "dra-hq"

/** Straatniveau: huizen en straatnamen leesbaar, en binnen het detailpakket (z13–15). */
private const val ZOOM_ME = 15.0
private val CLICKABLE = arrayOf("dra-hq", "dra-addresses", "dra-markers", "dra-members", "dra-tasks")

/** Gedeelde kaart (specs offline-map, households, map-markers, location-sharing). */
@Composable
fun MapTab(repo: Repository, nav: Nav) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by repo.state.collectAsState()
    val locations by repo.locationFlow.collectAsState()
    val blobVersion by repo.blobVersion.collectAsState()
    val filter = PeopleFilterHolder.filter
    val ctl = remember { MapController(context, repo, nav) }
    var longPress by remember { mutableStateOf<LatLng?>(null) }
    var showFilters by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Address>>(emptyList()) }
    var bubble by remember { mutableStateOf<String?>(null) }
    var cameraTick by remember { mutableIntStateOf(0) }
    var clockTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    ctl.onLongPress = { longPress = it }
    ctl.onMemberClick = { bubble = it }
    var hqSheet by remember { mutableStateOf(false) }
    var legend by remember { mutableStateOf(false) }
    var weatherOpen by rememberSaveable { mutableStateOf(false) }
    ctl.onHqClick = { hqSheet = true }
    ctl.onCameraMove = { if (bubble != null) cameraTick++ }
    LaunchedEffect(bubble) {
        while (bubble != null) { clockTick = System.currentTimeMillis(); delay(15_000) }
    }

    val archiveKey = state.activeMapPackages.joinToString { it.id } + "|" + blobVersion
    val dark = LocalDarkTheme.current
    LaunchedEffect(archiveKey, dark) {
        val archive = withContext(Dispatchers.IO) { runCatching { MapPackages.activeArchive(repo) }.getOrNull() }
        ctl.setStyle(archive, dark)
    }
    LaunchedEffect(state, locations, filter, blobVersion) { ctl.update(state, locations) }
    LaunchedEffect(search) {
        results = if (search.length < 2) emptyList() else withContext(Dispatchers.IO) { runCatching { AddressIndex.search(repo, search) }.getOrDefault(emptyList()) }
    }
    val focus = LocalFocusManager.current
    // Mensen op naam: een hulpverlener naar zijn laatste positie, anderen (of zonder positie) naar hun huis.
    val peopleHits = if (search.trim().length < 2) emptyList() else state.people.values
        .filter { NameParser.matches(search.trim(), it.name) }
        .sortedBy { it.name.lowercase() }.take(8)
    fun pickPerson(p: Person) {
        val loc = p.linkedMember?.let { m -> locations.firstOrNull { it.member == m } }
        val home = p.address
        when {
            loc != null -> { ctl.flyTo(loc.lat, loc.lon, 18.0); bubble = loc.member }
            home != null -> ctl.flyTo(home.lat, home.lon, 18.0)
            else -> return
        }
        search = ""; results = emptyList(); focus.clearFocus()
    }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> ctl.view.onStart()
                Lifecycle.Event.ON_RESUME -> ctl.view.onResume()
                Lifecycle.Event.ON_PAUSE -> ctl.view.onPause()
                Lifecycle.Event.ON_STOP -> ctl.view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) ctl.view.onStart()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) ctl.view.onResume()
        onDispose {
            lifecycle.removeObserver(obs)
            ctl.view.onPause(); ctl.view.onStop(); ctl.view.onDestroy()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView({ ctl.view }, Modifier.fillMaxSize())
        Column(Modifier.fillMaxWidth().padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    search, { search = it }, singleLine = true, placeholder = { Text(tr("Adres of naam zoeken")) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    modifier = Modifier.weight(1f).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
                )
                // Klein trechtericoon; gevuld zodra er een filter actief is.
                SmallFloatingActionButton(
                    onClick = { showFilters = !showFilters },
                    modifier = Modifier.padding(start = 6.dp).size(48.dp),
                    containerColor = if (filter.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                ) {
                    Icon(if (filter.active) Icons.Default.FilterAlt else Icons.Outlined.FilterAlt, tr("Filters"))
                }
            }
            if (results.isNotEmpty() || peopleHits.isNotEmpty()) {
                Card(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    LazyColumn {
                        items(peopleHits, key = { "p" + it.id }) { p ->
                            val loc = p.linkedMember?.let { m -> locations.firstOrNull { it.member == m } }
                            val where = when {
                                loc != null -> tr("hulpverlener, positie %s", ago(loc.time))
                                p.address != null -> p.address!!.label
                                else -> tr("geen woonadres")
                            }
                            Row(
                                Modifier.fillMaxWidth().clickable(enabled = loc != null || p.address != null) { pickPerson(p) }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Person, null, Modifier.padding(end = 8.dp))
                                Column {
                                    Text(p.name, fontWeight = FontWeight.Bold)
                                    Text(where, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        items(results) { a ->
                            Text(
                                a.label + if (a.postcode.isNotBlank()) " (${a.postcode})" else "",
                                Modifier.fillMaxWidth().clickable { ctl.flyTo(a.lat, a.lon, 18.0); search = ""; results = emptyList(); focus.clearFocus() }.padding(12.dp),
                            )
                        }
                    }
                }
            } else if (search.length >= 2) {
                Card { Text(if (state.activeMapPackages.any { it.event.addresses != null }) tr("Geen adres of persoon gevonden") else tr("Niemand gevonden. Voor adressen: download een offline kaart"), Modifier.padding(12.dp)) }
            }
            if (showFilters) Card(Modifier.padding(top = 4.dp)) { PeopleFilterPanel(state) }
            ContactImportHolder.pinFor?.let { row ->
                // Prikmodus van de contactimport (spec people "Controlelijst bij importeren").
                Card(Modifier.padding(top = 4.dp)) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr("Houd de kaart lang ingedrukt op de woning van %s %s", row.entry.givenName, row.entry.familyName).trim(),
                            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { ContactImportHolder.pinFor = null; nav.back() }) { Text(tr("Annuleren")) }
                    }
                }
            }
            if (state.activeMapPackages.isEmpty()) {
                Notice(tr("Nog geen kaart. Download hem via Meer → Offline kaarten, of houd je telefoon bij iemand die hem heeft."), NoticeKind.WARNING, Modifier.padding(top = 4.dp))
            }
        }
        bubble?.let { id ->
            val r = locations.firstOrNull { it.member == id }
            val pt = remember(r?.lat, r?.lon, cameraTick) { r?.let { ctl.screenPoint(it.lat, it.lon) } }
            if (r == null || pt == null) return@let
            MemberBubble(
                name = state.memberName(id) + if (id == repo.me) " (jij)" else "",
                text = (if (r.paused) tr("Locatie delen gepauzeerd · ") else "") + tr("positie %s bijgewerkt", ago(r.time, clockTick)),
                modifier = Modifier.layout { measurable, constraints ->
                    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        p.place((pt.x - p.width / 2f).toInt(), (pt.y - p.height - 20.dp.toPx()).toInt())
                    }
                },
                onClick = { bubble = null },
            )
        }
        val now = rememberNow()
        if (weatherOpen) Box(Modifier.align(Alignment.BottomStart).padding(16.dp).padding(end = 64.dp, bottom = 24.dp).widthIn(max = 340.dp)) {
            WeatherSummaryCard(repo, state, now) { nav.go(Screen.Weather) }
        }
        Column(Modifier.align(Alignment.BottomEnd).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Legenda: wat de symbolen en kleuren betekenen (spec app-usability "Betekenis niet alleen in kleur").
            SmallFloatingActionButton(onClick = { legend = true }, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Filled.HelpOutline, tr("Legenda")) }
            SmallFloatingActionButton(onClick = { ctl.centerOnMe() }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.MyLocation, tr("Mijn locatie")) }
            MapWeatherButton(state, now, weatherOpen) { weatherOpen = !weatherOpen }
        }
    }
    if (legend) MapLegendSheet { legend = false }
    if (hqSheet) state.settings.headquarters?.let { hq -> HeadquartersSheet(hq, onDismiss = { hqSheet = false }) }

    val pinFor = ContactImportHolder.pinFor
    if (pinFor != null) longPress?.let { ll ->
        var label by remember(ll) { mutableStateOf(pinFor.entry.homeAddress ?: AddressIndex.nearestLabel(repo, ll.latitude, ll.longitude) ?: "") }
        AlertDialog(
            onDismissRequest = { longPress = null },
            title = { Text(tr("Adres van %s %s", pinFor.entry.givenName, pinFor.entry.familyName).trim()) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AddressIndex.nearestLabel(repo, ll.latitude, ll.longitude)?.let { Text(tr("In de buurt: %s", it), style = MaterialTheme.typography.bodySmall) }
                    OutlinedTextField(label, { label = it }, label = { Text(tr("Adres of naam van de plek")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ContactImportHolder.resolve(repo, pinFor, pinnedImportAddress(pinFor, label, ll.latitude, ll.longitude))
                    ContactImportHolder.pinFor = null
                    longPress = null
                    nav.back()
                }) { Text(tr("Hier woont het")) }
            },
            dismissButton = { TextButton(onClick = { longPress = null }) { Text(tr("Annuleren")) } },
        )
    } else longPress?.let { ll ->
        val isAdmin = repo.me?.let { state.isAdmin(it) } == true
        AlertDialog(
            onDismissRequest = { longPress = null },
            title = { Text(tr("Op deze plek")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AddressIndex.nearestLabel(repo, ll.latitude, ll.longitude)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    TextButton(onClick = { longPress = null; nav.go(Screen.PersonNew(ll.latitude, ll.longitude)) }) { Text(tr("Persoon toevoegen")) }
                    TextButton(onClick = { longPress = null; nav.go(Screen.MarkerNew(ll.latitude, ll.longitude)) }) { Text(tr("Iets op de kaart zetten")) }
                    TextButton(onClick = { longPress = null; nav.go(Screen.MarkerNew(ll.latitude, ll.longitude, photo = true)) }) { Text(tr("Foto pinnen")) }
                    if (isAdmin) TextButton(onClick = { longPress = null; nav.go(Screen.TaskNew(ll.latitude, ll.longitude)) }) { Text(tr("Taak op deze plek")) }
                }
            },
            confirmButton = { TextButton(onClick = { longPress = null }) { Text(tr("Sluiten")) } },
        )
    }
}

/** Tekstballon boven een hulpverlener op de kaart: wie het is en hoe oud de positie is. */
@Composable
private fun MemberBubble(name: String, text: String, modifier: Modifier, onClick: () -> Unit) {
    val bg = MaterialTheme.colorScheme.surface
    Column(modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = RoundedCornerShape(10.dp), color = bg, shadowElevation = 4.dp) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(name, style = MaterialTheme.typography.labelLarge)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Puntje naar de positie.
        Canvas(Modifier.size(14.dp, 8.dp)) {
            drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }, bg)
        }
    }
}

/** Beheert de MapView, de stijl en de eigen lagen. */
private class MapController(private val context: Context, private val repo: Repository, private val nav: Nav) {
    init {
        MapLibre.getInstance(context.applicationContext)
    }

    private val scope = kotlinx.coroutines.MainScope()
    val view: MapView = MapView(context).apply { onCreate(null) }
    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var archivePath: String? = "init"
    private var dark = false
    private var lastData: Pair<CommunityState, List<LocationRecord>>? = null
    private var cameraSet = false
    private var userMoved = false
    var onLongPress: (LatLng) -> Unit = {}
    /** Klik op een hulpverlener (lid-id), of null bij een klik ergens anders op de kaart. */
    var onMemberClick: (String?) -> Unit = {}
    var onHqClick: () -> Unit = {}
    var onCameraMove: () -> Unit = {}
    private val addedImages = HashSet<String>()

    init {
        view.getMapAsync { m ->
            map = m
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isAttributionEnabled = true
            m.uiSettings.isLogoEnabled = false
            m.addOnMapClickListener { ll -> onClick(m, ll) }
            m.addOnMapLongClickListener { ll -> onLongPress(ll); true }
            m.addOnCameraMoveListener { onCameraMove() }
            m.addOnCameraMoveStartedListener { reason -> if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) userMoved = true }
            // Pas onthouden zodra de beginpositie gekozen is; anders bewaren we de standaardcamera van MapLibre.
            m.addOnCameraIdleListener { if (cameraSet) m.cameraPosition.target?.let { t -> nav.mapCamera = Triple(t.latitude, t.longitude, m.cameraPosition.zoom) } }
            applyStyle()
        }
    }

    fun setStyle(file: java.io.File?, dark: Boolean) {
        val path = file?.absolutePath
        if (path == archivePath && dark == this.dark) return
        archivePath = path
        this.dark = dark
        applyStyle()
    }

    // Labels van de eigen lagen: donkere halo op de donkere kaart.
    private val halo get() = if (dark) "#202124" else "#ffffff"
    private val labelColor get() = if (dark) "#e8eaed" else "#000000"

    private fun applyStyle() {
        val m = map ?: return
        if (archivePath == "init") return
        val json = MapPackages.styleJson(context, archivePath?.let { java.io.File(it) }, dark)
        addedImages.clear()
        // De oude stijl is vanaf nu ongeldig (addImage erop gooit een IllegalStateException).
        style = null
        m.setStyle(Style.Builder().fromJson(json)) { s ->
            style = s
            addLayers(s)
            lastData?.let { (st, loc) -> scope.launch { update(st, loc) } }
            if (!cameraSet) initialCamera()
        }
    }

    private fun addLayers(s: Style) {
        listOf(SRC_TASKS, SRC_ADDRESSES, SRC_MARKERS, SRC_HQ, SRC_MEMBERS).forEach { s.addSource(GeoJsonSource(it)) }
        val font = textFont(arrayOf("Noto Sans Regular"))
        s.addLayer(
            SymbolLayer("dra-tasks", SRC_TASKS).withProperties(
                iconImage(get("icon")), iconAllowOverlap(true), textField(get("label")), font, textSize(11f),
                textAnchor("top"), textOffset(arrayOf(0f, 1.2f)), textOptional(true), textColor(labelColor), textHaloColor(halo), textHaloWidth(1.5f),
            ),
        )
        // Adressen: huisicoon per bewoondheid in de kleur van de ernst, met het aantal aanwezigen (design D9).
        s.addLayer(
            SymbolLayer("dra-addresses", SRC_ADDRESSES).withProperties(iconImage(get("icon")), iconAllowOverlap(true), iconOpacity(get("opacity"))),
        )
        s.addLayer(
            SymbolLayer("dra-addresses-label", SRC_ADDRESSES).withProperties(
                textField(get("label")), font, textSize(10f), textAnchor("top"), textOffset(arrayOf(0f, 0.9f)),
                textOptional(true), textColor(labelColor), textHaloColor(halo), textHaloWidth(1.2f),
            ).also { it.minZoom = 15.5f },
        )
        s.addLayer(
            SymbolLayer("dra-markers", SRC_MARKERS).withProperties(
                iconImage(get("icon")), iconAllowOverlap(true), textAllowOverlap(false), textField(get("name")), font, textSize(11f),
                textAnchor("top"), textOffset(arrayOf(0f, 1.6f)), textOptional(true), textColor(labelColor), textHaloColor(halo), textHaloWidth(1.5f),
            ),
        )
        s.addLayer(
            SymbolLayer("dra-hq", SRC_HQ).withProperties(
                iconImage(get("icon")), iconAllowOverlap(true), textAllowOverlap(true), textField(get("name")), font, textSize(13f),
                textAnchor("top"), textOffset(arrayOf(0f, 2.4f)), textColor(labelColor), textHaloColor(halo), textHaloWidth(2f),
            ),
        )
        s.addLayer(
            CircleLayer("dra-members", SRC_MEMBERS).withProperties(
                circleColor(get("color")), circleOpacity(get("opacity")), circleRadius(6f), circleStrokeColor("#ffffff"), circleStrokeWidth(2f),
            ),
        )
        s.addLayer(
            SymbolLayer("dra-members-label", SRC_MEMBERS).withProperties(
                textField(get("label")), font, textSize(10f), textAnchor("bottom"), textOffset(arrayOf(0f, -0.9f)),
                textColor(get("textColor")), textHaloColor(halo), textHaloWidth(1.5f), textOptional(true), iconOpacity(1f),
            ),
        )
    }

    private fun ensureImage(s: Style, id: String, make: () -> Bitmap?) {
        if (id in addedImages) return
        make()?.let { s.addImage(id, it); addedImages += id }
    }

    suspend fun update(state: CommunityState, locations: List<LocationRecord>) {
        lastData = state to locations
        // De stijl kan geladen zijn voordat er data was; dan alsnog de beginpositie kiezen.
        if (!cameraSet && style != null) initialCamera()
        // Eerst al het wachten (foto's laden); daarna de stijl pakken en zonder onderbreking bijwerken. Anders kan er
        // tijdens het wachten een nieuwe stijl laden en schrijven we in de oude (crash bij de eerste start).
        val photos = state.markers.values.mapNotNull { it.photo?.preview }.distinctBy { it.hash }
            .associate { ref -> ref.hash to loadBlobBitmap(repo, ref, 256)?.let { photoIcon(it.asAndroidBitmap()) } }
        val s = style?.takeIf { it.isFullyLoaded } ?: return
        val filter = PeopleFilterHolder.filter
        val nowMs = System.currentTimeMillis()
        val addresses = state.addresses.values.map { a ->
            val color = severityColor(a.severity)
            val count = a.present.size.coerceAtMost(10)
            val iconId = "adr-${a.occupancy}-${hex(color)}-$count"
            ensureImage(s, iconId) { addressIcon(a.occupancy, color.toArgb(), a.present.size) }
            val families = a.residents.mapNotNull { state.people[it]?.familyName?.takeIf(String::isNotBlank) }.distinctBy { it.lowercase() }
            Feature.fromGeometry(Point.fromLngLat(a.lon, a.lat)).apply {
                addStringProperty("kind", "address"); addStringProperty("id", a.key)
                addStringProperty("icon", iconId)
                addNumberProperty("opacity", if (!filter.active || filter.matches(a, state.people, nowMs)) 1.0 else 0.25)
                addStringProperty("label", families.joinToString(" / ").ifBlank { a.label })
            }
        }
        val markers = state.markers.values.map { mk ->
            val iconId = if (mk.photo != null) "photo-${mk.photo!!.preview.hash}" else "kind-${mk.kind}"
            if (mk.photo != null) {
                val bmp = photos[mk.photo!!.preview.hash]
                if (bmp != null) ensureImage(s, iconId) { bmp } else ensureImage(s, "kind-photo") { kindIcon("photo") }
            } else ensureImage(s, iconId) { kindIcon(mk.kind) }
            val usedIcon = if (mk.photo != null && iconId !in addedImages) "kind-photo" else iconId
            Feature.fromGeometry(Point.fromLngLat(mk.lon, mk.lat)).apply {
                addStringProperty("kind", "marker"); addStringProperty("id", mk.id)
                addStringProperty("icon", usedIcon)
                // Opvangplekken tonen hoeveel mensen er verblijven (spec map-markers).
                val here = if (mk.kind in SHELTER_KINDS) state.peopleAt(mk.id).size else 0
                addStringProperty("name", if (here > 0) "${mk.name.ifBlank { "Opvang" }} ($here)" else mk.name)
            }
        }
        // Hoofdkwartier: groot, opvallend icoon met naam (spec community-identity "Hoofdkwartier").
        val hq = state.settings.headquarters?.let { h ->
            ensureImage(s, "hq") { hqIcon() }
            Feature.fromGeometry(Point.fromLngLat(h.lon, h.lat)).apply {
                addStringProperty("kind", "hq"); addStringProperty("id", "hq")
                addStringProperty("icon", "hq"); addStringProperty("name", h.name.ifBlank { tr("Hoofdkwartier") })
            }
        }
        ensureImage(s, "task") { taskIcon() }
        val tasks = state.tasks.values.filter { it.kind == TaskKind.COMMUNITY && it.lat != null && it.lon != null && it.status != TaskStatus.DONE }.map { t ->
            Feature.fromGeometry(Point.fromLngLat(t.lon!!, t.lat!!)).apply {
                addStringProperty("kind", "task"); addStringProperty("id", t.id)
                addStringProperty("icon", "task"); addStringProperty("label", t.title.take(28))
            }
        }
        val now = System.currentTimeMillis()
        val members = locations.filter { state.isMember(it.member) }.map { r ->
            val stale = r.paused || now - r.time > Fixed.STALE_MINUTES * 60_000L
            val name = state.memberName(r.member).substringBefore(' ')
            Feature.fromGeometry(Point.fromLngLat(r.lon, r.lat)).apply {
                addStringProperty("kind", "member"); addStringProperty("id", r.member)
                addStringProperty("color", if (stale) "#9E9E9E" else if (r.member == repo.me) "#1565C0" else "#2E7D32")
                addNumberProperty("opacity", if (stale) 0.55 else 1.0)
                addStringProperty("textColor", if (dark) { if (stale) "#BDBDBD" else "#A5D6A7" } else { if (stale) "#757575" else "#1B5E20" })
                addStringProperty("label", when { r.paused -> tr("%s · gepauzeerd", name); stale -> "$name · ${ageShort(now - r.time)}"; else -> name })
            }
        }
        // Laadt er intussen een nieuwere stijl, dan is deze ongeldig; die nieuwe stijl werkt zichzelf bij na het laden.
        if (s !== style || !s.isFullyLoaded) return
        try {
            s.getSourceAs<GeoJsonSource>(SRC_ADDRESSES)?.setGeoJson(FeatureCollection.fromFeatures(addresses))
            s.getSourceAs<GeoJsonSource>(SRC_MARKERS)?.setGeoJson(FeatureCollection.fromFeatures(markers))
            s.getSourceAs<GeoJsonSource>(SRC_HQ)?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(hq)))
            s.getSourceAs<GeoJsonSource>(SRC_TASKS)?.setGeoJson(FeatureCollection.fromFeatures(tasks))
            s.getSourceAs<GeoJsonSource>(SRC_MEMBERS)?.setGeoJson(FeatureCollection.fromFeatures(members))
        } catch (_: IllegalStateException) {
            return
        }
        nav.focus?.let { (lat, lon) -> nav.focus = null; flyTo(lat, lon, 17.0) }
    }

    private fun ageShort(ms: Long): String {
        val min = ms / 60_000
        return if (min < 60) tr("%s min", min) else tr("%s u %s min", min / 60, min % 60)
    }

    private fun onClick(m: MapLibreMap, ll: LatLng): Boolean {
        val p = m.projection.toScreenLocation(ll)
        val box = RectF(p.x - 24, p.y - 24, p.x + 24, p.y + 24)
        val f = m.queryRenderedFeatures(box, *CLICKABLE).firstOrNull()
        val id = f?.getStringProperty("id")
        if (f == null || id == null) { onMemberClick(null); return false }
        if (f.getStringProperty("kind") != "member") onMemberClick(null)
        when (f.getStringProperty("kind")) {
            "address" -> nav.go(Screen.AddressDetail(id))
            "marker" -> nav.go(Screen.MarkerDetail(id))
            "task" -> nav.go(Screen.TaskDetail(id))
            "hq" -> onHqClick()
            "member" -> onMemberClick(id)
        }
        return true
    }

    /**
     * Beginpositie: eigen (laatst bekende) positie op straatniveau. Zonder bekende positie eerst de locatie van de
     * gemeenschap, een huis of het midden van het kaartpakket, en vliegen we naar de eigen positie zodra die er is
     * (zolang de gebruiker de kaart nog niet zelf verschoven heeft).
     */
    private fun initialCamera() {
        val m = map ?: return
        val (state, _) = lastData ?: return
        cameraSet = true
        nav.focus?.let { (lat, lon) -> nav.focus = null; m.cameraPosition = position(lat, lon, 17.0); return }
        nav.mapCamera?.let { (lat, lon, zoom) -> m.cameraPosition = position(lat, lon, zoom); return }
        ownPosition()?.let { (lat, lon) -> m.cameraPosition = position(lat, lon, ZOOM_ME); return }
        val pkg = state.activeMapPackages.maxByOrNull { it.event.createdAt }
        m.cameraPosition = when {
            state.settings.location != null -> state.settings.location!!.let { position(it.lat, it.lon, ZOOM_ME) }
            state.addresses.isNotEmpty() -> state.addresses.values.first().let { position(it.lat, it.lon, ZOOM_ME) }
            pkg != null -> position((pkg.bbox.south + pkg.bbox.north) / 2, (pkg.bbox.west + pkg.bbox.east) / 2, 14.0)
            else -> position(52.1, 5.1, 7.0)
        }
        if (hasLocationPermission()) scope.launch {
            val fix = PlaceSearch.currentLocation(context) ?: return@launch
            if (!userMoved) flyTo(fix.latitude, fix.longitude, ZOOM_ME)
        }
    }

    private fun position(lat: Double, lon: Double, zoom: Double) = CameraPosition.Builder().target(LatLng(lat, lon)).zoom(zoom).build()

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Eigen gedeelde positie, anders de laatst bekende positie van het toestel (zonder GPS aan te zetten). */
    @SuppressLint("MissingPermission")
    private fun ownPosition(): Pair<Double, Double>? {
        repo.locations.all().firstOrNull { it.member == repo.me }?.let { return it.lat to it.lon }
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        return lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }?.let { it.latitude to it.longitude }
    }

    /** Schermpositie (pixels in de MapView) van een punt, of null zolang de kaart niet klaar is. */
    fun screenPoint(lat: Double, lon: Double): android.graphics.PointF? = map?.projection?.toScreenLocation(LatLng(lat, lon))

    fun flyTo(lat: Double, lon: Double, zoom: Double) {
        cameraSet = true
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lon), zoom))
    }

    fun centerOnMe() {
        ownPosition()?.let { (lat, lon) -> flyTo(lat, lon, 16.0) }
    }

    private fun hex(c: Color) = String.format("#%06X", 0xFFFFFF and c.toArgb())

    private fun categoryColor(category: String) = when (category) {
        "Gevaar" -> 0xFFD32F2F.toInt(); "Bereikbaarheid" -> 0xFFEF6C00.toInt(); "Voorzieningen" -> 0xFF2E7D32.toInt()
        "Organisatie" -> 0xFF1565C0.toInt(); else -> 0xFF616161.toInt()
    }

    private fun kindIcon(kind: String): Bitmap {
        val k = MarkerKinds.byId(kind)
        val size = 72
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.WHITE
        c.drawCircle(size / 2f, size / 2f, size / 2f, p)
        p.color = categoryColor(k.category)
        c.drawCircle(size / 2f, size / 2f, size / 2f - 5, p)
        p.textSize = 38f
        p.textAlign = Paint.Align.CENTER
        val fm = p.fontMetrics
        c.drawText(MarkerGlyphs.of(kind), size / 2f, size / 2f - (fm.ascent + fm.descent) / 2, p)
        return bmp
    }

    /**
     * Adresicoon (design D9): rond in de ernstkleur met een huisje. Bewoond = gevuld, verlaten = alleen een rand,
     * deels bekend = half gevuld, onbekend = gevuld met een vraagteken. Rechtsonder het aantal aanwezigen.
     */
    private fun addressIcon(occupancy: Occupancy, color: Int, present: Int): Bitmap {
        val size = 60
        val r = 24f
        val cx = 26f
        val cy = 30f
        // Op 1,6× getekend: goed aan te tikken, ook met handschoenen.
        val scale = 1.6f
        val bmp = Bitmap.createBitmap((size * scale).toInt(), (size * scale).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(scale, scale)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.WHITE
        c.drawCircle(cx, cy, r, p)
        p.color = color
        when (occupancy) {
            Occupancy.INHABITED, Occupancy.UNKNOWN -> c.drawCircle(cx, cy, r - 3, p)
            Occupancy.PARTLY_KNOWN -> c.drawArc(RectF(cx - r + 3, cy - r + 3, cx + r - 3, cy + r - 3), 90f, 180f, true, p)
            Occupancy.ABANDONED -> Unit
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        c.drawCircle(cx, cy, r - 3, p)
        p.style = Paint.Style.FILL
        if (occupancy == Occupancy.UNKNOWN) {
            p.color = android.graphics.Color.WHITE
            p.textSize = 28f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
            c.drawText("?", cx, cy + 10, p)
        } else {
            p.color = when (occupancy) {
                Occupancy.INHABITED -> android.graphics.Color.WHITE
                Occupancy.PARTLY_KNOWN -> android.graphics.Color.DKGRAY
                else -> color
            }
            val roof = android.graphics.Path().apply { moveTo(cx, cy - 15); lineTo(cx + 14, cy - 2); lineTo(cx - 14, cy - 2); close() }
            c.drawPath(roof, p)
            c.drawRect(cx - 9, cy - 3, cx + 9, cy + 13, p)
        }
        if (present > 0) {
            p.color = android.graphics.Color.WHITE
            c.drawCircle(size - 13f, size - 13f, 12f, p)
            p.color = 0xFF212121.toInt()
            c.drawCircle(size - 13f, size - 13f, 10f, p)
            p.color = android.graphics.Color.WHITE
            p.textSize = 14f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
            c.drawText(if (present > 9) "9+" else "$present", size - 13f, size - 8f, p)
        }
        return bmp
    }

    /** Hoofdkwartier: groot blauw schild met ster en "HQ", goed te zien tussen de andere markeringen. */
    private fun hqIcon(): Bitmap {
        val size = 112
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.WHITE
        c.drawRoundRect(RectF(2f, 2f, size - 2f, size - 2f), 22f, 22f, p)
        p.color = 0xFF0D47A1.toInt()
        c.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), 18f, 18f, p)
        p.color = 0xFFFFC107.toInt()
        val star = android.graphics.Path()
        val cx = size / 2f; val cy = 42f; val ro = 24f; val ri = 10f
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) ro else ri
            val a = Math.PI / 2 + i * Math.PI / 5
            val x = cx + (r * Math.cos(a)).toFloat(); val y = cy - (r * Math.sin(a)).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        c.drawPath(star, p)
        p.color = android.graphics.Color.WHITE; p.textSize = 30f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
        c.drawText("HQ", cx, size - 18f, p)
        return bmp
    }

    private fun taskIcon(): Bitmap {
        val size = 64
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF6A1B9A.toInt() }
        c.drawRoundRect(RectF(4f, 4f, size - 4f, size - 4f), 12f, 12f, p)
        p.color = android.graphics.Color.WHITE; p.textSize = 34f; p.textAlign = Paint.Align.CENTER
        c.drawText("T", size / 2f, size / 2f + 12, p)
        return bmp
    }

    private fun photoIcon(src: Bitmap): Bitmap {
        val size = 96
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.WHITE
        c.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), 14f, 14f, p)
        val inner = RectF(5f, 5f, size - 5f, size - 5f)
        val layer = c.saveLayer(inner, null)
        c.drawRoundRect(inner, 10f, 10f, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val s = minOf(src.width, src.height)
        c.drawBitmap(src, android.graphics.Rect((src.width - s) / 2, (src.height - s) / 2, (src.width + s) / 2, (src.height + s) / 2), inner, p)
        c.restoreToCount(layer)
        return out
    }
}

/** Symbolen voor de vaste markeringstypen (design D13). */
object MarkerGlyphs {
    fun of(kind: String) = when (kind) {
        "fire" -> "🔥"; "gas" -> "💨"; "collapse_risk" -> "⚠"; "power_lines" -> "⚡"; "chemical" -> "☣"; "flood" -> "🌊"
        "road_closed" -> "⛔"; "road_difficult" -> "🚧"; "bridge_collapsed" -> "🌉"; "bridge_ok" -> "🌉"; "tree_down" -> "🌳"; "debris" -> "🪨"
        "charging" -> "🔋"; "water" -> "💧"; "food" -> "🍞"; "shelter" -> "🏠"; "first_aid" -> "➕"; "toilet" -> "🚻"; "wifi" -> "📶"
        "coordination" -> "⭐"; "checkpoint" -> "🚩"; "assembly" -> "👥"; "emergency_services" -> "🚑"; "photo" -> "📷"
        else -> "❓"
    }
}
