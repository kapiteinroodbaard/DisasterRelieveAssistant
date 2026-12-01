package org.disasterrelieveassistant.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.disasterrelieveassistant.core.crypto.BoxKeyPair
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.crypto.fromB64
import org.disasterrelieveassistant.core.crypto.toB64
import org.disasterrelieveassistant.core.domain.CommunityLocation
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.CommunityLocationSet
import org.disasterrelieveassistant.core.event.CommunitySettings
import org.disasterrelieveassistant.core.weather.MeteoRegions
import org.disasterrelieveassistant.core.weather.WarningArea
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.core.event.HeadquartersSet
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.location.LocationRecord
import org.disasterrelieveassistant.map.MapPackages
import org.disasterrelieveassistant.sync.blob.FileBlobStore
import org.disasterrelieveassistant.sync.net.CommunityCredentials
import org.disasterrelieveassistant.sync.protocol.WantedBlobs
import org.disasterrelieveassistant.weather.WeatherFetcher
import java.io.File
import java.util.UUID
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Centrale toegang tot de lokale data: identiteit, community, eventlog, blobs en locaties.
 * De zichtbare toestand ([state]) is de projectie over het eventlog en wordt opnieuw berekend na elke wijziging.
 */
class Repository(private val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = AppSettings(context)
    private val vault = KeyVault(context)
    private val prefs = context.getSharedPreferences("identity", Context.MODE_PRIVATE)

    private val db by lazy { AppDatabase(context, vault.getOrCreate("db_password", 32)) }
    val events by lazy { SqlEventStore(db) }
    val locations by lazy { SqlLocationStore(db) }
    val blobs by lazy { FileBlobStore(File(context.filesDir, "blobs")) }
    val relayLedger by lazy { SqlRelayLedger(db, context) }
    val importMemory by lazy { ImportMemory(File(context.filesDir, "contact-import.json")) }
    /** MeteoAlarm-landen en -regio's, offline meegeleverd (spec weather-info "Waarschuwingsregio"). */
    val meteoRegions by lazy {
        MeteoRegions.parse(context.assets.open("weather/regions.json").use { it.readBytes().decodeToString() })
    }

    /** Het gebied waarvoor waarschuwingen gelden, uit de gemeenschapsinstellingen. */
    fun warningArea(s: CommunityState = state.value): WarningArea =
        WarningArea.of(meteoRegions, s.settings.meteoAlarmCountry, s.settings.meteoAlarmRegion, s.settings.meteoAlarmRegionName)
    val clock = HlcClock()

    private val _identity = MutableStateFlow(loadIdentity())
    val identity: StateFlow<Identity?> = _identity
    val profileName: String get() = prefs.getString("name", "") ?: ""

    private val _credentials = MutableStateFlow(loadCredentials())
    val credentials: StateFlow<CommunityCredentials?> = _credentials

    private val _state = MutableStateFlow(CommunityState.EMPTY)
    val state: StateFlow<CommunityState> = _state

    private val _locations = MutableStateFlow<List<LocationRecord>>(emptyList())
    val locationFlow: StateFlow<List<LocationRecord>> = _locations

    /** Telt op zodra er een blob compleet binnen is (kaart herladen, foto tonen). */
    private val _blobVersion = MutableStateFlow(0)
    val blobVersion: StateFlow<Int> = _blobVersion

    fun blobCompleted(@Suppress("UNUSED_PARAMETER") ref: org.disasterrelieveassistant.core.event.BlobRef) {
        _blobVersion.value = _blobVersion.value + 1
    }

    /** Gaat af bij elke lokale wijziging, zodat de sync-engine direct een ronde kan starten. */
    val localChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val reproject = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            events.all().maxOfOrNull { it.hlc }?.let { clock.observe(it) }
            _locations.value = locations.all()
            reprojectNow()
            for (u in reproject) reprojectNow()
        }
    }

    private fun reprojectNow() {
        val s = Projector.project(events.all() + pending.all())
        _state.value = s
        // Na het wissen van data (ook door een andere coordinator, via sync) de bestanden lokaal opruimen.
        val cleared = s.dataClearedAt?.toString()
        if (cleared != null && cleared != prefs.getString("cleaned_after", null)) {
            prefs.edit().putString("cleaned_after", cleared).apply()
            scope.launch(Dispatchers.IO) { collectGarbage(); importMemory.clear() }
        }
    }

    /** Verwijdert blobs (foto's, kaartpakketten) waar de huidige toestand niet meer naar verwijst. */
    fun collectGarbage(): Long {
        val s = _state.value
        val freed = blobs.retainOnly(WantedBlobs.index(s).keys, minAgeMs = 10 * 60_000L)
        if (s.activeMapPackages.isEmpty()) {
            File(context.filesDir, "map").listFiles { f -> f.name.startsWith("active-") }?.forEach { it.delete() }
        }
        return freed
    }

    /** Projectie over alles wat nu in het eventlog staat, meteen (niet op de achtergrond); niet vanaf de UI-thread. */
    fun freshState(): CommunityState {
        reprojectNow()
        return _state.value
    }

    fun requestReproject() {
        reproject.trySend(Unit)
    }

    fun refreshLocations() {
        _locations.value = locations.all()
    }

    val me: String? get() = _identity.value?.id

    // --- Identiteit ---

    private fun loadIdentity(): Identity? {
        val pub = prefs.getString("public", null) ?: return null
        val priv = runCatching { vault.get("identity_private") }.getOrNull() ?: return null
        return Identity(priv, pub.fromB64())
    }

    /** X25519-sleutelpaar om de internetsleutel te ontvangen; los van de identiteit, aangemaakt bij het eerste gebruik. */
    val boxKey: BoxKeyPair by lazy {
        runCatching { vault.get("box_private") }.getOrNull()?.let(BoxKeyPair::fromPrivate)
            ?: BoxKeyPair.generate().also { vault.put("box_private", it.privateKey) }
    }

    fun createIdentity(name: String): Identity {
        val id = Identity.generate()
        vault.put("identity_private", id.privateKey)
        prefs.edit().putString("public", id.publicKey.toB64()).putString("name", name.trim()).apply()
        _identity.value = id
        return id
    }

    /**
     * Gemeenschap verlaten: stopt het delen en laat Android alle app-data wissen (database, bestanden, voorkeuren en
     * sleutels). Het proces stopt daarbij; bij de volgende start begint de app bij het eerste scherm. Er wordt niets
     * aan andere telefoons gemeld.
     */
    fun leaveCommunity() {
        org.disasterrelieveassistant.sync.DeploymentService.Control(context).stop()
        context.getSystemService(android.app.ActivityManager::class.java).clearApplicationUserData()
    }

    // --- Community ---

    private fun loadCredentials(): CommunityCredentials? {
        val cid = prefs.getString("community_id", null) ?: return null
        val key = runCatching { vault.get("community_key") }.getOrNull() ?: return null
        return CommunityCredentials(cid, key)
    }

    private fun saveCredentials(communityId: String, key: ByteArray) {
        vault.put("community_key", key)
        prefs.edit().putString("community_id", communityId).apply()
        _credentials.value = CommunityCredentials(communityId, key)
    }

    /** Spec community-identity "Community aanmaken": de aanmaker wordt beheerder. */
    fun createCommunity(
        name: String, location: CommunityLocation, headquarters: HeadquartersRef? = null, warnings: CommunitySettings? = null,
    ) {
        val id = _identity.value ?: error(tr("geen identiteit"))
        val communityId = UUID.randomUUID().toString()
        saveCredentials(communityId, Crypto.randomBytes(32))
        emit(CommunityCreated(communityId, name.trim(), profileName))
        headquarters?.let { emit(HeadquartersSet(it)) }
        warnings?.let { emit(it) }
        setCommunityLocation(location)
    }

    /** Legt de locatie van de gemeenschap vast en haalt meteen kaart en weer op (als er internet is). */
    fun setCommunityLocation(location: CommunityLocation) {
        emit(CommunityLocationSet(location.lat, location.lon, location.label, location.radiusKm))
        MapPackages.startDownload(this, location.label.substringBefore(','), MapPackages.square(location.lat, location.lon, location.radiusKm))
        scope.launch { WeatherFetcher.fetch(this@Repository) }
        // Meteen ook de relays voor delen via internet kiezen: er is nu toch internet.
        scope.launch { org.disasterrelieveassistant.sync.InternetSharing.chooseRelays(this@Repository, force = true) }
    }

    /** Laat een nieuwe gebruiker toe en geeft de uitnodigings-QR terug die de nieuwe gebruiker moet scannen. */
    fun admit(newMember: Invites.IdentityCode, hint: Invites.PersonHint? = null): String {
        val creds = _credentials.value ?: error(tr("geen community"))
        val added = emit(MemberAdded(newMember.memberId, newMember.name))
        return Invites.joinCode(
            Invites.JoinCode(creds.communityId, _state.value.name ?: "", creds.key.toB64(), added, hint),
        )
    }

    /**
     * Koppelt de gebruiker aan persoon [personId] ("Wie ben jij?") en neemt "status opnemen" van het eigen huishouden
     * op zich als die taak nog open staat en niemand ermee bezig is: wie er woont, weet het snelst hoe het met de
     * huisgenoten gaat.
     */
    fun linkSelf(personId: String) {
        val me = me ?: return
        emit(MemberPersonLinked(me, personId))
        val key = _state.value.people[personId]?.address?.key ?: return
        val task = _state.value.tasks[Projector.statusTaskId(key)] ?: return
        if (task.completedAt == null && task.helpers.isEmpty()) emit(TaskJoined(task.id))
    }

    /** Voorstel van het toelatende lid ("Ben jij …?"), tot de gebruiker het bevestigt of afwijst. */
    var suggestedPerson: Invites.PersonHint?
        get() = prefs.getString("suggested_person", null)?.let(Invites::decodeHint)
        set(v) { prefs.edit().apply { if (v == null) remove("suggested_person") else putString("suggested_person", Invites.encodeHint(v)) }.apply() }

    /** Verwerkt de uitnodiging van een lid; de rest van de data komt binnen via synchronisatie. */
    fun join(code: Invites.JoinCode): Result<Unit> = runCatching {
        val me = _identity.value ?: error(tr("geen identiteit"))
        val body = code.memberAdded.decode() as? MemberAdded ?: error(tr("ongeldige uitnodiging"))
        require(body.member == me.id) { tr("Deze uitnodiging is voor iemand anders") }
        require(code.memberAdded.isAuthentic()) { tr("Uitnodiging is niet echt") }
        saveCredentials(code.communityId, code.key.fromB64())
        clock.observe(code.memberAdded.hlc)
        events.add(code.memberAdded)
        prefs.edit().putString("pending_community_name", code.communityName).putBoolean("initial_sync_pending", true)
            .putBoolean("map_wait_pending", true).apply()
        suggestedPerson = code.suggestedPerson
        _initialSyncPending.value = true
        _mapWaitPending.value = true
        requestReproject()
        localChanges.tryEmit(Unit)
    }

    val pendingCommunityName: String? get() = prefs.getString("pending_community_name", null)

    private val _initialSyncPending = MutableStateFlow(prefs.getBoolean("initial_sync_pending", false))

    /**
     * Na toetreden: de eerste synchronisatie is nog niet rond. Zolang dit waar is toont de app de laadbalk en wordt
     * nog niet gevraagd wie de gebruiker is (de personenlijst is dan nog niet compleet).
     */
    val initialSyncPending: StateFlow<Boolean> = _initialSyncPending

    private val _mapWaitPending = MutableStateFlow(prefs.getBoolean("map_wait_pending", false))

    /**
     * Na toetreden en de eerste synchronisatie: wachten tot overzicht en adreslijst van de offline kaart binnen zijn,
     * zodat een nieuwe hulpverlener niet zonder kaart (en dus zonder adressen) op pad gaat.
     */
    val mapWaitPending: StateFlow<Boolean> = _mapWaitPending

    fun finishMapWait() {
        prefs.edit().putBoolean("map_wait_pending", false).apply()
        _mapWaitPending.value = false
    }

    /**
     * Na een sessie waarin de peer al zijn ontbrekende events gestuurd heeft: rondt de eerste synchronisatie af,
     * mits de community daarmee binnen is (een peer die zelf net is toegetreden heeft die misschien nog niet).
     */
    fun finishInitialSync() {
        if (!_initialSyncPending.value) return
        reprojectNow()
        if (_state.value.name == null) return
        prefs.edit().putBoolean("initial_sync_pending", false).apply()
        _initialSyncPending.value = false
    }

    // --- Wijzigingen ---

    /** Wanneer de gebruiker voor het laatst iets wijzigde; voor "✓ Opgeslagen om …" op bewerkschermen. */
    private val _lastSaved = MutableStateFlow<Long?>(null)
    val lastSaved: StateFlow<Long?> = _lastSaved

    fun emit(body: EventBody): Event {
        val id = _identity.value ?: error(tr("geen identiteit"))
        val e = Event.create(id, clock.tick(), body)
        events.add(e)
        _lastSaved.value = System.currentTimeMillis()
        reprojectNow()
        localChanges.tryEmit(Unit)
        return e
    }

    /** Nog niet vastgelegde events (design D2 van ux-stress-simplification). */
    private val pending = PendingEvents()

    /**
     * Legt events vast die nog ongedaan gemaakt kunnen worden: ze zijn direct zichtbaar, maar worden pas opgeslagen en
     * gedeeld na [commitPending] (of [commitAllPending] als de app naar de achtergrond gaat).
     */
    fun emitPending(bodies: List<EventBody>): Long {
        val id = _identity.value ?: error(tr("geen identiteit"))
        val handle = pending.add(bodies.map { Event.create(id, clock.tick(), it) })
        _lastSaved.value = System.currentTimeMillis()
        reprojectNow()
        return handle
    }

    fun commitPending(handle: Long) {
        pending.take(handle)?.let { store(it) }
    }

    fun cancelPending(handle: Long) {
        if (pending.cancel(handle)) reprojectNow()
    }

    fun commitAllPending() {
        pending.takeAll().takeIf { it.isNotEmpty() }?.let { store(it) }
    }

    private fun store(list: List<Event>) {
        events.addAll(list)
        localChanges.tryEmit(Unit)
    }

    fun emitAll(bodies: List<EventBody>): List<Event> {
        val id = _identity.value ?: error(tr("geen identiteit"))
        val list = bodies.map { Event.create(id, clock.tick(), it) }
        events.addAll(list)
        _lastSaved.value = System.currentTimeMillis()
        reprojectNow()
        localChanges.tryEmit(Unit)
        return list
    }

    fun offerOwnLocation(r: LocationRecord) {
        if (locations.offer(r)) refreshLocations()
        localChanges.tryEmit(Unit)
    }

    companion object {
        @Volatile private var instance: Repository? = null
        fun get(context: Context): Repository =
            instance ?: synchronized(this) { instance ?: Repository(context.applicationContext).also { instance = it } }
    }
}
