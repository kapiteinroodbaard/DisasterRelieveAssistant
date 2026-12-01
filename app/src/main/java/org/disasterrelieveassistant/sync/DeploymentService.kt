package org.disasterrelieveassistant.sync

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.disasterrelieveassistant.MainActivity
import org.disasterrelieveassistant.R
import org.disasterrelieveassistant.core.domain.TASK_QUIET_MINUTES
import org.disasterrelieveassistant.core.event.AnnouncementReceived
import org.disasterrelieveassistant.core.event.StatusRequestReceived
import org.disasterrelieveassistant.core.location.Fix
import org.disasterrelieveassistant.core.location.FixFilter
import org.disasterrelieveassistant.core.location.LocationRecord
import org.disasterrelieveassistant.core.weather.WeatherParsers
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.engine.EngineState
import org.disasterrelieveassistant.sync.engine.SyncEngine
import org.disasterrelieveassistant.sync.engine.SwitchableTransport
import org.disasterrelieveassistant.sync.engine.Transport
import org.disasterrelieveassistant.transport.BleTransport
import org.disasterrelieveassistant.transport.LanTransport
import org.disasterrelieveassistant.transport.WifiAwareTransport
import org.disasterrelieveassistant.ui.RadioCheck
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Voorgronddienst tijdens een actieve inzet (design D5, D7, risico "achtergrondwerk"):
 * draait de sync-engine met alle beschikbare transports, deelt de eigen locatie en meldt statusupdate-verzoeken
 * en toewijzingen. Houdt een partial wakelock vast zodat synchronisatie ook met vergrendeld scherm doorgaat.
 */
class DeploymentService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var repo: Repository
    private var engine: SyncEngine? = null
    private var engineScope: CoroutineScope? = null
    private var started = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var locationJob: Job? = null
    private val fixes = FixFilter()
    private val locationListener = LocationListener { loc ->
        val first = fixes.last == null
        if (!fixes.offer(Fix(loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy else 1_000f, loc.time))) return@LocationListener
        // De eerste meting direct delen, niet pas na een volledig interval.
        if (first) shareFix()
    }

    private fun shareFix() {
        val identity = repo.identity.value ?: return
        val now = System.currentTimeMillis()
        fixes.current(now, Fixed.LOCATION_INTERVAL_SEC * 3000L)?.let { f ->
            repo.offerOwnLocation(LocationRecord.create(identity, f.lat, f.lon, f.accuracy, now))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        repo = Repository.get(this)
        createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!startInForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!started) startService()
        restartLocation()
        return START_STICKY
    }

    private fun hasLocation() = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun startInForeground(): Boolean {
        val types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
            (if (hasLocation()) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
        return runCatching {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, notification(tr("Delen met anderen staat aan")), types)
            else startForeground(NOTIF_ID, notification(tr("Delen met anderen staat aan")))
        }.isSuccess
    }

    /** Eenmalig per dienst: sync, locatie, verzoeken en internet. */
    private fun startService() {
        started = true
        _running.value = true
        startEngine()
        scope.launch { watchRequests() }
        scope.launch { watchSelfStatus() }
        scope.launch { watchQuietTasks() }
        scope.launch { watchWeather() }
        watchInternet()
        relayCallback = InternetSharing.start(this, repo, scope)
        // Locatie later aangezet (of uitgezet): providers opnieuw kiezen, anders blijft het delen stil.
        registerReceiver(providersReceiver, android.content.IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION))
        registerReceiver(bluetoothReceiver, android.content.IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
    }

    private fun stopEngine() {
        engine?.stop()
        engineScope?.cancel()
        engine = null; engineScope = null
        _engine.value = null
        _lan.value = null
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null
    }

    @SuppressLint("WakelockTimeout")
    private fun startEngine() {
        if (engine != null) return
        val identity = repo.identity.value ?: return
        val creds = repo.credentials.value ?: return
        // Eigen scope per engine: stoppen breekt ook lopende sessies af.
        val es = CoroutineScope(SupervisorJob(scope.coroutineContext[Job]) + Dispatchers.Default)
        engineScope = es
        val node = AppSyncNode(repo, identity, creds)
        val log: (String) -> Unit = { android.util.Log.i("DRA-sync", it) }
        val lanT = LanTransport(this, creds.tagHex, log).also { _lan.value = it }
        // Per telefoon aan/uit te zetten op Nu; de engine stopt en start ze vanzelf.
        val settings = repo.settings
        val transports = listOf<Transport>(
            SwitchableTransport(lanT) { settings.value.shareWifi },
            SwitchableTransport(WifiAwareTransport(this, creds.tagHex, awarePassphrase(creds.key), log)) { settings.value.shareWifi },
            SwitchableTransport(BleTransport(this, creds.tagHex, log)) { settings.value.shareBluetooth },
        )
        val e = SyncEngine(node, transports, es, maxConnections = Fixed.MAX_CONNECTIONS, log = log)
        engine = e
        _engine.value = e
        e.start()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dra:deployment").apply { acquire() }

        es.launch { repo.localChanges.collect { e.poke() } }
        es.launch {
            // Eerste synchronisatie na toetreden: rond zodra een peer al zijn events gestuurd heeft.
            e.state.map { s -> (s.sessions.map { it.progress } + s.history.map { it.progress }).count { it.eventsComplete } }
                .distinctUntilChanged()
                .collect { complete -> if (complete > 0 && repo.initialSyncPending.value) repo.finishInitialSync() }
        }
        es.launch {
            e.state.map { notificationText(it) }.distinctUntilChanged().collect { text ->
                getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notification(text))
            }
        }
    }

    private fun notificationText(s: EngineState): String {
        val active = s.sessions.size
        val last = s.lastSuccess?.let { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, org.disasterrelieveassistant.core.i18n.I18n.locale).format(it.at) }
        return buildString {
            append(tr("Delen staat aan"))
            if (active > 0) append(tr(" · wisselt uit met %s", active)) else if (last != null) append(tr(" · bijgewerkt %s", last))
        }
    }

    /**
     * Statusupdate-verzoeken, toewijzingen en nieuwe berichten bij taken voor mij: ontvangst bevestigen en een
     * notificatie tonen. Een bericht meldt de app aan wie aan de taak werkt en aan wie er eerder op schreef (zo krijgt
     * de coordinator die iets vroeg ook het antwoord); berichten van vóór het starten van de dienst niet. Geldende
     * mededelingen die deze telefoon nog niet had worden bevestigd en gemeld.
     */
    private suspend fun watchRequests() {
        val notified = HashSet<String>()
        var seenUpdates: MutableSet<String>? = null
        repo.state.collectLatest { state ->
            val me = repo.me ?: return@collectLatest
            val seen = seenUpdates ?: state.tasks.values.flatMap { t -> t.updates.map { it.id } }.toMutableSet().also { seenUpdates = it }
            for (task in state.tasks.values) {
                for (u in task.updates) {
                    if (!seen.add(u.id) || u.by == me) continue
                    if (me in task.helpers || task.updates.any { it.by == me }) {
                        notifyUser("upd:${u.id}", tr("Bericht bij: %s", task.title), "${state.memberName(u.by)}: ${u.text.ifBlank { "(foto)" }}", notified)
                    }
                }
                for (req in task.statusRequests) {
                    if (me in req.recipients && me !in req.received) {
                        repo.emit(StatusRequestReceived(req.id))
                        notifyUser("req:${req.id}", tr("Hoe gaat het met je taak?"), tr("%s vraagt hoe het gaat met: %s", state.memberName(req.by), task.title), notified)
                    }
                }
                if (me in task.pendingAssignments) {
                    notifyUser("assign:${task.id}", tr("Taak aan jou toegewezen"), task.title, notified)
                }
            }
            // Mededelingen: ontvangst bevestigen en melden, ook als ze van vóór het toetreden zijn (spec announcements).
            val now = System.currentTimeMillis()
            for (a in state.announcements) {
                if (me in a.received || !a.isActive(now) || !notified.add("ann:${a.id}")) continue
                repo.emit(AnnouncementReceived(a.id))
                if (!canNotify()) continue
                val n = Notification.Builder(this, CHANNEL_ANNOUNCEMENTS)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(tr("Mededeling van %s", state.memberName(a.by)))
                    .setContentText(a.text)
                    .setStyle(Notification.BigTextStyle().bigText(a.text))
                    .setContentIntent(openApp(MainActivity.SCREEN_ANNOUNCEMENTS))
                    .setAutoCancel(true)
                    .build()
                getSystemService(NotificationManager::class.java).notify("ann:${a.id}".hashCode(), n)
            }
        }
    }

    /**
     * "Hoe gaat het met jou?" (spec people "Zelf status doorgeven"): notificatie zodra de laatste melding over de
     * gekoppelde persoon ouder is dan de ingestelde termijn, en daarna opnieuw na elke termijn zonder melding.
     */
    private suspend fun watchSelfStatus() {
        var shownFor: Pair<Long, Long>? = null
        while (true) {
            val nm = getSystemService(NotificationManager::class.java)
            val mine = repo.me?.let { repo.state.value.personOf(it) }
            val limit = Fixed.SELF_STATUS_HOURS * 3_600_000L
            val now = System.currentTimeMillis()
            val last = mine?.let { it.lastContact?.at?.wall ?: it.createdAt.wall }
            val age = last?.let { now - it }
            if (mine == null || age == null || !mine.selfStatusStale(Fixed.SELF_STATUS_HOURS, now)) {
                if (shownFor != null) nm.cancel(SELF_NOTIF_ID)
                shownFor = null
            } else if (shownFor != last to age / limit && canNotify()) {
                shownFor = last to age / limit
                val ok = PendingIntent.getBroadcast(
                    this, 2, Intent(this, SelfStatusReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val hours = age / 3_600_000L
                val text = if (mine.lastContact == null) tr("Je hebt nog geen status doorgegeven.") else tr("Je laatste melding is %s uur oud. Geef door hoe het gaat.", hours)
                val n = Notification.Builder(this, CHANNEL_SELF)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(tr("Hoe gaat het met jou, %s?", mine.givenName.ifBlank { mine.name }))
                    .setContentText(text)
                    .setStyle(Notification.BigTextStyle().bigText(text))
                    .setContentIntent(openApp())
                    .setAutoCancel(true)
                    .addAction(Notification.Action.Builder(null, tr("Ik ben in orde"), ok).build())
                    .build()
                nm.notify(SELF_NOTIF_ID, n)
            }
            // Elke 5 minuten, of meteen na een wijziging (zodat de notificatie verdwijnt na een melding in de app).
            withTimeoutOrNull(5 * 60_000L) { repo.state.drop(1).first() }
        }
    }

    /**
     * "Hoe gaat het met je taak?" bij een opgepakte taak zonder nieuws: na [TASK_QUIET_MINUTES] en daarna elk uur
     * opnieuw, tot een van de hulpverleners iets laat horen. "Nog bezig" en "Klaar" werken zonder de app te openen
     * ([TaskStatusReceiver]); aantikken opent de taak.
     */
    private suspend fun watchQuietTasks() {
        // Taak -> (laatste teken van leven, aantal uren stil) waarvoor de melding staat.
        val shown = HashMap<String, Pair<Long, Long>>()
        while (true) {
            val nm = getSystemService(NotificationManager::class.java)
            val me = repo.me
            val now = System.currentTimeMillis()
            val quiet = if (me == null) emptyList() else repo.state.value.tasks.values
                .filter { me in it.helpers && me !in it.pendingAssignments && it.isQuiet(now) }
            val ids = quiet.map { it.id }.toSet()
            shown.keys.filter { it !in ids }.forEach { nm.cancel(TaskStatusReceiver.notifId(it)); shown.remove(it) }
            for (t in quiet) {
                val quietFor = t.quietFor(now) ?: continue
                val key = (t.lastActivity ?: t.createdAt).wall to quietFor / 3_600_000L
                if (shown[t.id] == key || !canNotify()) continue
                shown[t.id] = key
                val text = tr("%s: al %s uur geen nieuws. Laat de anderen weten hoe het gaat.", t.title, quietFor / 3_600_000L)
                val n = Notification.Builder(this, CHANNEL_ALERTS)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(tr("Hoe gaat het met je taak?"))
                    .setContentText(text)
                    .setStyle(Notification.BigTextStyle().bigText(text))
                    .setContentIntent(openTask(t.id))
                    .setAutoCancel(true)
                    .addAction(Notification.Action.Builder(null, tr("Nog bezig"), TaskStatusReceiver.intent(this, t.id, TaskStatusReceiver.ACTION_BUSY)).build())
                    .addAction(Notification.Action.Builder(null, tr("Klaar"), TaskStatusReceiver.intent(this, t.id, TaskStatusReceiver.ACTION_DONE)).build())
                    .addAction(Notification.Action.Builder(null, tr("Bericht plaatsen"), openTask(t.id)).build())
                    .build()
                nm.notify(TaskStatusReceiver.notifId(t.id), n)
            }
            // Elke 5 minuten, of meteen na een wijziging (zodat de melding verdwijnt zodra er nieuws is).
            withTimeoutOrNull(5 * 60_000L) { repo.state.drop(1).first() }
        }
    }

    /**
     * Melding bij een nieuwe of zwaardere weerswaarschuwing voor het gebied van de gemeenschap, ook als die via
     * synchronisatie binnenkomt (spec weather-info "Melding bij een weerswaarschuwing", design D4). Per gebied, soort
     * en niveau één melding zolang de waarschuwing geldt; de sleutels overleven een herstart.
     */
    private suspend fun watchWeather() {
        val prefs = getSharedPreferences("weather_alerts", MODE_PRIVATE)
        repo.state.map { it.weather to repo.warningArea(it) }.distinctUntilChanged().collect { (w, area) ->
            if (w == null) return@collect
            val now = System.currentTimeMillis()
            val loc = repo.state.value.settings.location
            val seen = prefs.getString("seen", "").orEmpty().lines().mapNotNull { line ->
                val (k, exp) = line.split('\t').takeIf { it.size == 2 } ?: return@mapNotNull null
                exp.toLongOrNull()?.takeIf { it > now }?.let { k to it }
            }.toMap(LinkedHashMap())
            val local = WeatherParsers.local(w.warnings, loc?.lat ?: w.lat, loc?.lon ?: w.lon, area)
                .filter { WeatherParsers.severityRank(it.severity) >= 1 && (it.expires ?: Long.MAX_VALUE) > now }
            for (warning in local.sortedByDescending { WeatherParsers.severityRank(it.severity) }) {
                val key = "${warning.areaName}|${warning.event}|${warning.severity}"
                val until = warning.expires ?: (now + 24 * 3_600_000L)
                if (key in seen) { seen[key] = maxOf(seen[key]!!, until); continue }
                seen[key] = until
                if (!canNotify()) continue
                val period = (warning.onset?.takeIf { it > now }?.let { tr("vanaf %s", shortTime(it)) } ?: tr("nu geldig")) +
                    (warning.expires?.let { tr(" tot %s", shortTime(it)) } ?: "")
                val text = "${warning.event} · ${warning.areaName} · $period"
                val n = Notification.Builder(this, CHANNEL_WEATHER)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(tr("Weerswaarschuwing: %s", WeatherParsers.severityLabel(warning.severity)))
                    .setContentText(text)
                    .setStyle(Notification.BigTextStyle().bigText(text))
                    .setContentIntent(openApp(MainActivity.SCREEN_WEATHER))
                    .setAutoCancel(true)
                    .build()
                getSystemService(NotificationManager::class.java).notify(key.hashCode(), n)
            }
            prefs.edit().putString("seen", seen.entries.toList().takeLast(200).joinToString("\n") { "${it.key}\t${it.value}" }).apply()
        }
    }

    private fun shortTime(t: Long) =
        org.disasterrelieveassistant.ui.timeText(t)

    private fun canNotify() =
        Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun notifyUser(key: String, title: String, text: String, seen: MutableSet<String>) {
        if (!seen.add(key)) return
        if (!canNotify()) return
        val n = Notification.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(key.hashCode(), n)
    }

    // --- Weer ophalen zodra er internet is (spec weather-info) ---

    private var internetCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private var relayCallback: android.net.ConnectivityManager.NetworkCallback? = null

    private fun watchInternet() {
        val cm = getSystemService(android.net.ConnectivityManager::class.java)
        val cb = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) {
                if (!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
                val last = repo.state.value.weather?.fetchedAt ?: 0L
                if (System.currentTimeMillis() - last < 60 * 60_000L) return
                scope.launch { org.disasterrelieveassistant.weather.WeatherFetcher.fetch(repo) }
            }
        }
        internetCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    // --- Locatie delen (spec location-sharing, design D7) ---

    @SuppressLint("MissingPermission")
    private fun restartLocation() {
        locationJob?.cancel()
        val lm = getSystemService(LocationManager::class.java)
        runCatching { lm.removeUpdates(locationListener) }
        if (!hasLocation()) return
        if (repo.identity.value == null) return
        val intervalMs = Fixed.LOCATION_INTERVAL_SEC * 1000L
        // Streamen over alle ingeschakelde providers (GPS en netwerk); [FixFilter] kiest welke meting telt.
        lm.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER }.forEach { p ->
            runCatching { lm.requestLocationUpdates(p, minOf(intervalMs, 30_000L), 0f, locationListener, Looper.getMainLooper()) }
        }
        locationJob = scope.launch {
            while (isActive) {
                delay(intervalMs)
                shareFix()
            }
        }
    }

    private val providersReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = restartLocation()
    }

    /**
     * Bluetooth gaat uit tijdens de inzet, door de gebruiker of door een automatisch-uit-optie (zoals in GrapheneOS na
     * 10 minuten zonder verbonden apparaat). Die optie is voor apps niet leesbaar en de app mag Bluetooth niet zelf
     * aanzetten, dus melden met een knop die het weer aanzet; de melding verdwijnt zodra Bluetooth weer aan is.
     */
    private val bluetoothReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                BluetoothAdapter.STATE_OFF -> notifyBluetoothOff()
                BluetoothAdapter.STATE_ON -> getSystemService(NotificationManager::class.java).cancel(BT_NOTIF_ID)
            }
        }
    }

    private fun notifyBluetoothOff() {
        if (!canNotify()) return
        val enable = PendingIntent.getActivity(
            this, 3, RadioCheck.fixIntent(this, RadioCheck.Issue.BLUETOOTH_OFF).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = tr("Telefoons in de buurt kunnen nu geen gegevens uitwisselen. Gaat Bluetooth vaker vanzelf uit, ") +
            tr("zet dan de optie uit die Bluetooth automatisch uitschakelt (Bluetooth-instellingen).")
        val n = Notification.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr("Bluetooth staat uit"))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(enable)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, tr("Bluetooth aanzetten"), enable).build())
            .build()
        getSystemService(NotificationManager::class.java).notify(BT_NOTIF_ID, n)
    }

    override fun onDestroy() {
        runCatching { getSystemService(LocationManager::class.java).removeUpdates(locationListener) }
        if (started) runCatching { unregisterReceiver(providersReceiver) }
        if (started) runCatching { unregisterReceiver(bluetoothReceiver) }
        getSystemService(NotificationManager::class.java).cancel(BT_NOTIF_ID)
        listOfNotNull(internetCallback, relayCallback).forEach { cb -> runCatching { getSystemService(android.net.ConnectivityManager::class.java).unregisterNetworkCallback(cb) } }
        stopEngine()
        _running.value = false
        scope.cancel()
        super.onDestroy()
    }

    private fun openApp(screen: String? = null) = PendingIntent.getActivity(
        this, if (screen == null) 0 else screen.hashCode(),
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { screen?.let { putExtra(MainActivity.EXTRA_SCREEN, it) } },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openTask(taskId: String) = PendingIntent.getActivity(
        this, "task:$taskId".hashCode(),
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_SCREEN, MainActivity.SCREEN_TASK).putExtra(MainActivity.EXTRA_TASK, taskId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun notification(text: String): Notification {
        return Notification.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openApp())
            .build()
    }

    /** Aan- en uitzetten vanaf Nu. */
    class Control(private val context: Context) {
        fun start() {
            val i = Intent(context, DeploymentService::class.java)
            context.startForegroundService(i)
        }

        /** Bewust uitzetten: blijft uit (ook na herstart van de app) tot de gebruiker het weer aanzet. */
        fun stop() {
            Repository.get(context).settings.update { it.copy(shareBluetooth = false, shareWifi = false, shareInternet = false) }
            context.stopService(Intent(context, DeploymentService::class.java))
        }
    }

    companion object {
        const val NOTIF_ID = 1
        const val SELF_NOTIF_ID = 2
        const val BT_NOTIF_ID = 3
        const val CHANNEL_SERVICE = "deployment"
        const val CHANNEL_ALERTS = "alerts"
        const val CHANNEL_SELF = "self_status"
        const val CHANNEL_WEATHER = "weather_warnings"
        const val CHANNEL_ANNOUNCEMENTS = "announcements"

        private val _running = MutableStateFlow(false)
        /** Draait de inzet-dienst (ook als synchronisatie gepauzeerd is). */
        val running: StateFlow<Boolean> = _running
        private val _engine = MutableStateFlow<SyncEngine?>(null)
        val engine: StateFlow<SyncEngine?> = _engine

        /** De LAN-transport van de draaiende dienst (voor netwerk-QR en handmatig verbinden). */
        private val _lan = MutableStateFlow<LanTransport?>(null)
        val lan: StateFlow<LanTransport?> = _lan

        fun awarePassphrase(key: ByteArray): String =
            org.disasterrelieveassistant.core.crypto.Crypto.hmacSha256(key, "dra-aware-psk".toByteArray())
                .copyOf(16).joinToString("") { "%02x".format(it) }

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL_SERVICE, tr("Delen met anderen"), NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ALERTS, tr("Taken en vragen"), NotificationManager.IMPORTANCE_HIGH))
            nm.createNotificationChannel(NotificationChannel(CHANNEL_SELF, tr("Hoe gaat het met jou?"), NotificationManager.IMPORTANCE_DEFAULT))
            nm.createNotificationChannel(NotificationChannel(CHANNEL_WEATHER, tr("Weerswaarschuwingen"), NotificationManager.IMPORTANCE_HIGH))
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ANNOUNCEMENTS, tr("Mededelingen"), NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}
