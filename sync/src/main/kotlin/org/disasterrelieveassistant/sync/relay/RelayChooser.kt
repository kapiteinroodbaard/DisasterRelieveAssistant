package org.disasterrelieveassistant.sync.relay

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.toHex
import java.util.Base64

/** Uitkomst van het testen van een relay. */
data class RelayProbe(val url: String, val ok: Boolean, val millis: Long, val error: String? = null)

/**
 * Kiest de relays voor de gemeenschap (op de telefoon van een coordinator): elke kandidaat krijgt een echte test-batch
 * zo groot als onze grootste en moet die daarna teruggeven. De snelste die slagen, winnen.
 */
object RelayChooser {
    const val WANTED = 5

    /**
     * Ingebouwde startlijst (getest december 2026 met `RelayLiveTest`); de gemeenschap houdt daarna haar eigen, geteste
     * lijst bij (`relays_set`).
     */
    val BUILTIN = listOf(
        "wss://nos.lol",
        "wss://nostr.mom",
        "wss://relay.snort.social",
        "wss://nostr.oxtr.dev",
        "wss://relay.nostr.net",
        "wss://nostr.sathoarder.com",
        "wss://nostr.data.haus",
        "wss://relay.damus.io",
        "wss://offchain.pub",
        "wss://relay.nostr.wirednet.jp",
    )

    suspend fun probe(client: RelayClient, now: () -> Long = System::currentTimeMillis, timeoutMs: Long = 25_000): RelayProbe {
        val t0 = now()
        return try {
            withTimeoutOrNull(timeoutMs) {
                val tag = Crypto.randomBytes(16).toHex()
                // Willekeurige inhoud van de maximale batchgrootte: zo weten we dat onze batches passen.
                val content = Base64.getEncoder().encodeToString(Crypto.randomBytes(RelayBatch.MAX_CONTENT * 3 / 4 - 16))
                val ne = Nostr.create(Schnorr.newPrivateKey(), now() / 1000, Nostr.KIND_APP_DATA, listOf(listOf("t", tag)), content)
                val res = client.publish(ne)
                if (!res.accepted) return@withTimeoutOrNull RelayProbe(client.url, false, now() - t0, res.message.ifBlank { "geweigerd" })
                val back = client.query(NostrFilter(listOf(Nostr.KIND_APP_DATA), mapOf("t" to listOf(tag)), limit = 5))
                if (back.none { it.id == ne.id }) RelayProbe(client.url, false, now() - t0, "geeft het niet terug")
                else RelayProbe(client.url, true, now() - t0)
            } ?: RelayProbe(client.url, false, now() - t0, "te traag")
        } catch (e: Exception) {
            RelayProbe(client.url, false, now() - t0, e.message ?: e.javaClass.simpleName)
        } finally {
            client.close()
        }
    }

    /** Test alle kandidaten tegelijk en geeft de beste [WANTED] terug, plus alle uitkomsten. */
    suspend fun choose(candidates: List<String>, client: (String) -> RelayClient): Pair<List<String>, List<RelayProbe>> = coroutineScope {
        val probes = candidates.distinct().map { url -> async { probe(client(url)) } }.awaitAll()
        probes.filter { it.ok }.sortedBy { it.millis }.take(WANTED).map { it.url } to probes
    }
}
