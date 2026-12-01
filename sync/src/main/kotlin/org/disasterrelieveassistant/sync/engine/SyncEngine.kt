package org.disasterrelieveassistant.sync.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.sync.net.Connection
import org.disasterrelieveassistant.sync.net.HandshakeFailed
import org.disasterrelieveassistant.sync.net.SecureChannel
import org.disasterrelieveassistant.sync.protocol.SessionProgress
import org.disasterrelieveassistant.sync.protocol.SyncNode
import org.disasterrelieveassistant.sync.protocol.SyncSession
import java.util.concurrent.atomic.AtomicLong

data class ActiveSession(
    val id: Long,
    val nodeTag: String?,
    val peerId: String?,
    val kind: TransportKind,
    val outgoing: Boolean,
    val description: String,
    val startedAt: Long,
    val progress: SessionProgress = SessionProgress(),
)

data class SyncRecord(
    val peerId: String?,
    val kind: TransportKind,
    val outgoing: Boolean,
    val at: Long,
    val progress: SessionProgress,
    val error: String?,
)

data class EngineState(
    val running: Boolean = false,
    val discovering: Boolean = false,
    val sessions: List<ActiveSession> = emptyList(),
    val history: List<SyncRecord> = emptyList(),
    val visiblePeers: List<PeerAdvert> = emptyList(),
    val maxConnections: Int = SyncEngine.DEFAULT_MAX_CONNECTIONS,
    val maxOutgoingObserved: Int = 0,
) {
    val lastSuccess: SyncRecord? get() = history.firstOrNull { it.error == null }
}

/**
 * Regelt wanneer en met wie gesynchroniseerd wordt (design D5, spec peer-sync).
 *
 * - Zolang er minder dan [maxConnections] verbindingen open zijn wordt er gezocht en zet het toestel zelf
 *   verbindingen op met de peer die het meest "aan de beurt" is.
 * - Bij [maxConnections] of meer open verbindingen stopt het zoeken en het zelf verbinden.
 * - Inkomende verbindingen worden altijd geaccepteerd, ook boven het maximum.
 */
class SyncEngine(
    private val node: SyncNode,
    private val transports: List<Transport>,
    private val scope: CoroutineScope,
    maxConnections: Int = DEFAULT_MAX_CONNECTIONS,
    private val tickMs: Long = 2_000,
    private val now: () -> Long = System::currentTimeMillis,
    private val selector: PeerSelector = PeerSelector(),
    private val log: (String) -> Unit = {},
) : TransportListener {
    private val _state = MutableStateFlow(EngineState(maxConnections = maxConnections))
    val state: StateFlow<EngineState> = _state

    @Volatile var maxConnections: Int = maxConnections
        set(value) {
            field = value.coerceAtLeast(1)
            _state.update { it.copy(maxConnections = field) }
        }

    private val ids = AtomicLong()
    private val sessions = LinkedHashMap<Long, ActiveSession>()
    private var loop: Job? = null
    private var digestCache: Pair<Int, String>? = null
    private val tickLock = Mutex()

    val ownTag: String get() = nodeTagOf(node.identity.id)

    /** Gestarte transports; [syncTransports] houdt dit gelijk met wat beschikbaar is. */
    private val started = HashSet<Transport>()

    /**
     * Start transports die beschikbaar werden (Bluetooth of wifi pas na de start aangezet) en stopt wat wegviel of
     * zelf uitviel, zodat het daarna opnieuw start. Draait bij de start en elke ronde.
     */
    private fun syncTransports() = synchronized(started) {
        transports.forEach { t ->
            val available = runCatching { t.isAvailable }.getOrDefault(false)
            val running = t in started && runCatching { t.isRunning }.getOrDefault(false)
            if (t in started && (!available || !running)) {
                runCatching { t.stop() }
                started -= t
                log("${t.kind.label} gestopt" + if (available) " (uitgevallen)" else "")
            }
            if (available && t !in started) {
                runCatching { t.start(this) }
                    .onSuccess { started += t; log("${t.kind.label} gestart") }
                    .onFailure { e -> log("${t.kind.label} start mislukt: ${e.message}") }
            }
        }
    }

    private fun activeTransports(): List<Transport> = synchronized(started) { started.toList() }

    fun start() {
        if (loop != null) return
        syncTransports()
        _state.update { it.copy(running = true) }
        loop = scope.launch {
            while (isActive) {
                runCatching { tick() }.onFailure { log("tick: ${it.message}") }
                delay(tickMs)
            }
        }
    }

    fun stop() {
        loop?.cancel()
        loop = null
        synchronized(started) {
            transports.forEach { runCatching { it.stop() } }
            started.clear()
        }
        _state.update { it.copy(running = false, discovering = false) }
    }

    /** Vraagt om direct een ronde te starten, bijv. na een eigen wijziging. */
    fun poke() {
        scope.launch { runCatching { tick() } }
    }

    fun digest(): String {
        val count = node.events.count()
        val wanted = node.wantedBlobs()
        val key = count * 31 + wanted.size
        digestCache?.let { (k, d) -> if (k == key) return d }
        val ids = node.events.ids().sorted().joinToString("")
        val blobs = wanted.map { it.hash }.sorted().joinToString("")
        val d = Crypto.sha256Hex((ids + "|" + blobs).toByteArray()).take(12) // past in BLE-advertentie (6 bytes)
        digestCache = key to d
        return d
    }

    private fun openCount() = synchronized(sessions) { sessions.size }

    private fun busyTags() = synchronized(sessions) { sessions.values.mapNotNull { it.nodeTag }.toSet() }

    private suspend fun tick() = tickLock.withLock { tickLocked() }

    private suspend fun tickLocked() {
        syncTransports()
        // Alleen gestarte transports: een niet-gestart transport zou "zoeken aan" onthouden zonder te scannen.
        val active = activeTransports()
        val t = now()
        val digest = digest()
        active.forEach { runCatching { it.updateAdvert(ownTag, digest) } }
        val canSearch = openCount() < maxConnections
        active.forEach { runCatching { it.setDiscovery(canSearch) } }
        _state.update { it.copy(discovering = canSearch, visiblePeers = selector.visiblePeers(t)) }
        if (!canSearch) return
        val usable = active.map { it.kind }.toSet()
        val candidate = selector.next(ownTag, digest, t, busyTags()) { it in usable } ?: return
        val transport = transports.firstOrNull { it.kind == candidate.kind } ?: return
        val id = register(candidate.nodeTag, null, candidate.kind, outgoing = true, description = candidate.address)
        scope.launch {
            var conn: Connection? = null
            try {
                conn = withTimeout(30_000) { transport.connect(candidate) }
                runSession(id, conn, outgoing = true, kind = candidate.kind, advertTag = candidate.nodeTag)
            } catch (e: Exception) {
                conn?.close()
                selector.failed(candidate.nodeTag, now())
                finish(id, null, e.message ?: e.javaClass.simpleName)
            }
        }
    }

    override fun onPeerSeen(advert: PeerAdvert) {
        if (advert.nodeTag != ownTag) selector.seen(advert)
    }

    /** Inkomende verbindingen worden altijd geaccepteerd, ongeacht het maximum. */
    override fun onIncoming(conn: Connection, kind: TransportKind) {
        val id = register(null, null, kind, outgoing = false, description = conn.description)
        scope.launch {
            try {
                runSession(id, conn, outgoing = false, kind = kind)
            } catch (e: Exception) {
                conn.close()
                finish(id, null, e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private suspend fun runSession(id: Long, raw: Connection, outgoing: Boolean, kind: TransportKind, advertTag: String? = null) {
        val secure = withTimeout(20_000) {
            if (outgoing) SecureChannel.initiate(raw, node.identity, node.credentials)
            else SecureChannel.accept(raw, node.identity, node.credentials)
        }
        if (!node.acceptsPeer(secure.peerId)) {
            secure.close()
            throw HandshakeFailed("toegang afgenomen")
        }
        val tag = nodeTagOf(secure.peerId)
        update(id) { it.copy(peerId = secure.peerId, nodeTag = tag) }
        val result = SyncSession(secure, node, onProgress = { p -> update(id) { it.copy(progress = p) } }).run()
        selector.synced(tag, now())
        if (advertTag != null && advertTag != tag) selector.synced(advertTag, now()) // bijv. handmatige peer via QR
        finish(id, result, null)
    }

    private fun register(tag: String?, peerId: String?, kind: TransportKind, outgoing: Boolean, description: String): Long {
        val id = ids.incrementAndGet()
        synchronized(sessions) {
            sessions[id] = ActiveSession(id, tag, peerId, kind, outgoing, description, now())
            val outgoingNow = sessions.values.count { it.outgoing }
            _state.update {
                it.copy(sessions = sessions.values.toList(), maxOutgoingObserved = maxOf(it.maxOutgoingObserved, outgoingNow))
            }
        }
        if (openCount() >= maxConnections) activeTransports().forEach { runCatching { it.setDiscovery(false) } }
        return id
    }

    private fun update(id: Long, f: (ActiveSession) -> ActiveSession) {
        synchronized(sessions) {
            sessions[id]?.let { sessions[id] = f(it) }
            _state.update { it.copy(sessions = sessions.values.toList()) }
        }
    }

    private fun finish(id: Long, progress: SessionProgress?, error: String?) {
        synchronized(sessions) {
            val s = sessions.remove(id) ?: return
            val record = SyncRecord(s.peerId, s.kind, s.outgoing, now(), progress ?: s.progress, error)
            _state.update { it.copy(sessions = sessions.values.toList(), history = (listOf(record) + it.history).take(50)) }
        }
        if (error != null) log("sync fout: $error")
    }

    companion object {
        const val DEFAULT_MAX_CONNECTIONS = 4
        fun nodeTagOf(memberId: String) = Crypto.sha256Hex(memberId.toByteArray()).take(16)
    }
}
