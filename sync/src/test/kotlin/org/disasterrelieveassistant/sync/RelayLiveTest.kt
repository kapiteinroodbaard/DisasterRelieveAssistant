package org.disasterrelieveassistant.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.future.await
import kotlinx.coroutines.runBlocking
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.sync.relay.InMemoryRelayLedger
import org.disasterrelieveassistant.sync.relay.NostrRelayClient
import org.disasterrelieveassistant.sync.relay.RelayChooser
import org.disasterrelieveassistant.sync.relay.RelayKeys
import org.disasterrelieveassistant.sync.relay.RelayMailbox
import org.disasterrelieveassistant.sync.relay.RelaySocket
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.time.Duration
import java.util.concurrent.CompletionStage

/** Tegen echte relays; alleen met `DRA_NET_TEST=1`. */
class RelayLiveTest {

    private class JvmSocket(private val ws: WebSocket, override val incoming: Channel<String>) : RelaySocket {
        override suspend fun send(text: String) { ws.sendText(text, true).await() }
        override fun close() { runCatching { ws.sendClose(WebSocket.NORMAL_CLOSURE, "") }; incoming.close() }
    }

    private suspend fun connect(url: String): RelaySocket {
        val incoming = Channel<String>(Channel.UNLIMITED)
        val buf = StringBuilder()
        val ws = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build().newWebSocketBuilder()
            .buildAsync(URI(url), object : WebSocket.Listener {
                override fun onText(ws: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
                    buf.append(data)
                    if (last) { incoming.trySend(buf.toString()); buf.setLength(0) }
                    ws.request(1); return null
                }
                override fun onClose(ws: WebSocket, code: Int, reason: String): CompletionStage<*>? { incoming.close(); return null }
                override fun onError(ws: WebSocket, error: Throwable) { incoming.close(error) }
            }).await()
        return JvmSocket(ws, incoming)
    }

    @Test
    fun `ingebouwde relays testen en via de beste uitwisselen`() = runBlocking {
        assumeTrue(System.getenv("DRA_NET_TEST") == "1")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val (chosen, probes) = RelayChooser.choose(RelayChooser.BUILTIN) { NostrRelayClient(it, scope, ::connect) }
            probes.sortedBy { it.millis }.forEach { println("${if (it.ok) "OK  " else "FOUT"} ${it.millis} ms ${it.url} ${it.error ?: ""}") }
            assertTrue("minstens drie werkende relays", chosen.size >= 3)

            val (a, b) = community(2)
            val m = a.emit(MarkerAdded("live", "fire", "x", "", 52.0, 5.0))
            val key = Crypto.randomBytes(32)
            val keys = { RelayKeys(listOf("live" to key), "live" to key) }
            val ra = RelayMailbox(a.events, a.clock, InMemoryRelayLedger(), {}).round(chosen.map { NostrRelayClient(it, scope, ::connect) }, keys)
            println("a: $ra")
            val rb = RelayMailbox(b.events, b.clock, InMemoryRelayLedger(), {}).round(chosen.map { NostrRelayClient(it, scope, ::connect) }, keys)
            println("b: $rb")
            assertTrue(m.id in b.events.ids())
        } finally {
            scope.cancel()
        }
    }
}
