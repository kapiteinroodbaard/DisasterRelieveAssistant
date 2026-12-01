package org.disasterrelieveassistant.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.disasterrelieveassistant.core.crypto.toB64
import org.disasterrelieveassistant.core.domain.InternetKeys
import org.disasterrelieveassistant.core.event.MemberBoxKey
import org.disasterrelieveassistant.core.event.RelaysSet
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.relay.NostrRelayClient
import org.disasterrelieveassistant.sync.relay.RelayChooser
import org.disasterrelieveassistant.sync.relay.RelayKeys
import org.disasterrelieveassistant.sync.relay.RelayMailbox
import org.disasterrelieveassistant.sync.relay.RelayProbe
import org.disasterrelieveassistant.sync.relay.RelayRound
import org.disasterrelieveassistant.sync.relay.RelaySocket
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Wat het scherm over delen via internet laat zien. */
data class InternetStatus(
    val online: Boolean = false,
    val busy: Boolean = false,
    val last: RelayRound? = null,
    val lastSuccessAt: Long? = null,
    /** Uitkomst van de laatste relaykeuze op deze telefoon (alleen coordinatoren). */
    val probes: List<RelayProbe> = emptyList(),
    val probedAt: Long? = null,
)

/**
 * Delen via internet (Nostr-relays als postbus). Draait in de [DeploymentService]: houdt de eigen versleutelsleutel en
 * (op coordinator-telefoons) de internetsleutels bij, kiest relays en wisselt gegevens uit zolang de gebruiker het
 * aanzette, de gemeenschap het toestaat en er internet is.
 */
object InternetSharing {
    private val _status = MutableStateFlow(InternetStatus())
    val status: StateFlow<InternetStatus> = _status

    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).pingInterval(30, TimeUnit.SECONDS).build()
    }
    private val chooseLock = Mutex()
    private val roundLock = Mutex()

    /** Draait tot de scope van de dienst stopt. */
    fun start(context: Context, repo: Repository, scope: CoroutineScope): ConnectivityManager.NetworkCallback {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val online = MutableStateFlow(false)
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                online.value = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
            override fun onLost(network: Network) { online.value = false }
        }
        runCatching { cm.registerDefaultNetworkCallback(cb) }
        scope.launch { online.collect { o -> _status.update { it.copy(online = o) } } }
        // Sleutels bijhouden, ook zonder internet: een coordinator geeft ze via Bluetooth en wifi door.
        scope.launch { repo.state.collect { runCatching { maintainKeys(repo) } } }
        scope.launch {
            val wake = Channel<Unit>(Channel.CONFLATED)
            launch { merge(repo.localChanges, repo.settings.flow.drop(1).map { }, online.drop(1).map { }).collect { wake.trySend(Unit) } }
            while (true) {
                if (online.value) {
                    runCatching { chooseRelays(repo) }
                    if (active(repo)) runCatching { round(repo) }
                }
                val wait = if (online.value && active(repo)) ROUND_INTERVAL_MS else IDLE_INTERVAL_MS
                withTimeoutOrNull(wait) { wake.receive() }
                delay(DEBOUNCE_MS) // meerdere wijzigingen kort na elkaar in één ronde
                wake.tryReceive()
            }
        }
        return cb
    }

    /** Wil deze telefoon nu via internet delen (eigen schakelaar en gemeenschap)? */
    fun active(repo: Repository) = repo.settings.value.shareInternet && repo.state.value.internet.enabled && repo.credentials.value != null

    /** Eigen versleutelsleutel publiceren en, als coordinator, internetsleutels aanmaken of uitdelen. */
    private fun maintainKeys(repo: Repository) {
        val me = repo.me ?: return
        if (repo.initialSyncPending.value) return
        val s = repo.state.value
        if (!s.isMember(me)) return
        val pub = repo.boxKey.publicKey.toB64()
        if (s.internet.boxKeys[me] != pub) {
            repo.emit(MemberBoxKey(pub))
            return
        }
        InternetKeys.next(s, me, repo.boxKey)?.let { repo.emit(it) }
    }

    private fun keys(repo: Repository): RelayKeys {
        val me = repo.me ?: return RelayKeys(emptyList(), null)
        val s = repo.freshState()
        val unlocked = InternetKeys.unlock(s, me, repo.boxKey)
        val epochs = s.internet.epochs.mapNotNull { e -> unlocked[e.id]?.let { e.id to it } }
        val current = s.internet.current?.let { c -> unlocked[c.id]?.let { c.id to it } }
        return RelayKeys(epochs, current)
    }

    private fun client(url: String, scope: CoroutineScope) = NostrRelayClient(url, scope, { connect(it) })

    /** Eén ronde ophalen en versturen; valt terug op de ingebouwde relays als geen enkele van de gemeenschap werkt. */
    suspend fun round(repo: Repository): Unit = roundLock.withLock {
        _status.update { it.copy(busy = true) }
        try {
            val mailbox = RelayMailbox(repo.events, repo.clock, repo.relayLedger, onReceived = { repo.requestReproject() }, log = ::log)
            val community = repo.state.value.internet.relays
            val urls = community.ifEmpty { RelayChooser.BUILTIN.take(RelayChooser.WANTED) }
            var result = useClients(repo, urls) { mailbox.round(it) { keys(repo) } }
            if (result.relaysOk.isEmpty() && community.isNotEmpty()) {
                result = useClients(repo, RelayChooser.BUILTIN.filter { it !in community }.take(RelayChooser.WANTED)) { mailbox.round(it) { keys(repo) } }
            }
            log("ronde: $result")
            _status.update {
                it.copy(last = result, lastSuccessAt = if (result.relaysOk.isNotEmpty()) result.at else it.lastSuccessAt)
            }
        } finally {
            _status.update { it.copy(busy = false) }
        }
    }

    private suspend fun <T> useClients(repo: Repository, urls: List<String>, f: suspend (List<NostrRelayClient>) -> T): T {
        val clients = urls.map { client(it, repo.scope) }
        try {
            return f(clients)
        } finally {
            clients.forEach { it.close() }
        }
    }

    /**
     * Relays kiezen (alleen op coordinator-telefoons, als de gemeenschap delen via internet toestaat): bij de eerste
     * kaartdownload ([force]), daarna wekelijks en als geen enkele relay van de gemeenschap nog werkt.
     */
    suspend fun chooseRelays(repo: Repository, force: Boolean = false): Unit = chooseLock.withLock {
        val me = repo.me ?: return@withLock
        val s = repo.state.value
        if (!s.isAdmin(me) || !s.internet.enabled) return@withLock
        val now = System.currentTimeMillis()
        val tested = s.internet.relaysTestedAt
        val failing = _status.value.last?.let { it.relaysOk.isEmpty() && it.relaysFailed.isNotEmpty() } == true
        if (!force && tested != null && now - tested < RECHOOSE_MS && !failing && s.internet.relays.isNotEmpty()) return@withLock
        if (!force && _status.value.probedAt?.let { now - it < MIN_PROBE_GAP_MS } == true) return@withLock
        val (chosen, probes) = RelayChooser.choose(s.internet.relays + RelayChooser.BUILTIN) { client(it, repo.scope) }
        _status.update { it.copy(probes = probes, probedAt = now) }
        if (chosen.isNotEmpty()) repo.emit(RelaysSet(chosen, now))
    }

    private fun log(msg: String) { android.util.Log.i("DRA-relay", msg) }

    /** Websocket via OkHttp. */
    private suspend fun connect(url: String): RelaySocket = suspendCancellableCoroutine { cont ->
        val incoming = Channel<String>(Channel.UNLIMITED)
        val request = Request.Builder().url(url).header("User-Agent", Fixed.USER_AGENT).build()
        val ws = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (cont.isActive) cont.resume(OkSocket(webSocket, incoming))
            }
            override fun onMessage(webSocket: WebSocket, text: String) { incoming.trySend(text) }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); incoming.close() }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { incoming.close() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                incoming.close(t)
                if (cont.isActive) cont.resumeWithException(t)
            }
        })
        cont.invokeOnCancellation { ws.cancel() }
    }

    private class OkSocket(private val ws: WebSocket, override val incoming: Channel<String>) : RelaySocket {
        override suspend fun send(text: String) {
            if (!ws.send(text)) throw org.disasterrelieveassistant.sync.relay.RelayError("versturen mislukt")
        }
        override fun close() { ws.close(1000, null); incoming.close() }
    }

    private const val ROUND_INTERVAL_MS = 2 * 60_000L
    private const val IDLE_INTERVAL_MS = 10 * 60_000L
    private const val DEBOUNCE_MS = 5_000L
    private const val RECHOOSE_MS = 7 * 86_400_000L
    private const val MIN_PROBE_GAP_MS = 60 * 60_000L
}
