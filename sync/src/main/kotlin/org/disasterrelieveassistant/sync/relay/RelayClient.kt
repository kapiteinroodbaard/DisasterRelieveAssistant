package org.disasterrelieveassistant.sync.relay

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.toHex
import java.util.concurrent.ConcurrentHashMap

/** Uitkomst van het publiceren van één event. */
data class PublishResult(val accepted: Boolean, val message: String)

/** Eén Nostr-relay, zoals de postbus hem gebruikt. */
interface RelayClient {
    val url: String

    suspend fun publish(event: NostrEvent): PublishResult

    /** Alle events die nu aan [filter] voldoen (tot EOSE). */
    suspend fun query(filter: NostrFilter): List<NostrEvent>

    fun close()
}

/** Websocket met tekstberichten; de app levert er een op basis van OkHttp, tests een op basis van java.net.http. */
interface RelaySocket {
    suspend fun send(text: String)

    /** Binnenkomende berichten; gesloten als de verbinding wegvalt. */
    val incoming: Channel<String>

    fun close()
}

class RelayError(msg: String) : Exception(msg)

/**
 * [RelayClient] over een [RelaySocket] (NIP-01). De verbinding wordt bij het eerste gebruik geopend en na een fout
 * opnieuw; [connect] opent een nieuwe socket.
 */
class NostrRelayClient(
    override val url: String,
    private val scope: CoroutineScope,
    private val connect: suspend (String) -> RelaySocket,
    private val timeoutMs: Long = 20_000,
) : RelayClient {
    private val lock = Mutex()
    private var socket: RelaySocket? = null
    private var reader: Job? = null
    private val pendingOk = ConcurrentHashMap<String, CompletableDeferred<PublishResult>>()
    private val subs = ConcurrentHashMap<String, Channel<RelayMessage>>()

    private suspend fun socket(): RelaySocket = lock.withLock {
        socket?.let { return it }
        val s = connect(url)
        socket = s
        reader = scope.launch {
            try {
                for (text in s.incoming) dispatch(Nostr.parse(text) ?: continue)
            } finally {
                lock.withLock { if (socket === s) socket = null }
                val gone = RelayError("verbinding met relay verbroken")
                pendingOk.values.forEach { it.completeExceptionally(gone) }
                subs.values.forEach { it.close(gone) }
            }
        }
        s
    }

    private fun dispatch(m: RelayMessage) {
        when (m) {
            is RelayMessage.Ok -> pendingOk.remove(m.id)?.complete(PublishResult(m.accepted, m.message))
            is RelayMessage.Event -> subs[m.sub]?.trySend(m)
            is RelayMessage.Eose -> subs[m.sub]?.trySend(m)
            is RelayMessage.Closed -> subs[m.sub]?.trySend(m)
            is RelayMessage.Notice -> Unit
        }
    }

    override suspend fun publish(event: NostrEvent): PublishResult {
        val s = socket()
        val done = CompletableDeferred<PublishResult>()
        pendingOk[event.id] = done
        try {
            s.send(Nostr.eventMessage(event))
            return withTimeout(timeoutMs) { done.await() }
        } finally {
            pendingOk.remove(event.id)
        }
    }

    override suspend fun query(filter: NostrFilter): List<NostrEvent> {
        val s = socket()
        val sub = Crypto.randomBytes(6).toHex()
        val ch = Channel<RelayMessage>(Channel.UNLIMITED)
        subs[sub] = ch
        val out = ArrayList<NostrEvent>()
        try {
            s.send(Nostr.reqMessage(sub, filter))
            withTimeout(timeoutMs) {
                for (m in ch) when (m) {
                    is RelayMessage.Event -> out += m.event
                    is RelayMessage.Eose -> break
                    is RelayMessage.Closed -> throw RelayError("relay weigert: ${m.message}")
                    else -> Unit
                }
            }
        } finally {
            subs.remove(sub)
            runCatching { s.send(Nostr.closeMessage(sub)) }
        }
        return out
    }

    override fun close() {
        socket?.close()
        socket = null
        reader?.cancel()
    }
}

/** Relay in het geheugen, voor tests en simulaties. */
class MemoryRelay(override val url: String = "memory") : RelayClient {
    val stored = ArrayList<NostrEvent>()
    var maxContent = 64 * 1024
    var online = true

    override suspend fun publish(event: NostrEvent): PublishResult = synchronized(stored) {
        if (!online) throw RelayError("offline")
        if (!Nostr.isValid(event)) return PublishResult(false, "invalid: bad signature")
        if (event.content.length > maxContent) return PublishResult(false, "invalid: too large")
        if (stored.none { it.id == event.id }) stored += event
        PublishResult(true, "")
    }

    override suspend fun query(filter: NostrFilter): List<NostrEvent> = synchronized(stored) {
        if (!online) throw RelayError("offline")
        stored.filter(filter::matches).sortedByDescending { it.created_at }.let { l -> filter.limit?.let { l.take(it) } ?: l }
    }

    override fun close() {}
}
