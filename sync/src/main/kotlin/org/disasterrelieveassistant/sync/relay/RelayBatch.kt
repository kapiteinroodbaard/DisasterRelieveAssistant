package org.disasterrelieveassistant.sync.relay

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.cbor.Cbor
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.toHex
import org.disasterrelieveassistant.core.event.Event
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Een batch events als inhoud van een Nostr-event: CBOR, deflate en AES-GCM onder de internetsleutel van een epoch.
 * De kop (versie en epoch-id) is niet geheim maar wel geauthenticeerd. De tag waaronder de batch staat, wisselt per
 * dag en is zonder de sleutel niet aan de gemeenschap te koppelen.
 */
@OptIn(ExperimentalSerializationApi::class)
object RelayBatch {
    private const val VERSION: Byte = 1
    /** Ruim onder de 64 KB die vrijwel elke relay toestaat, ook na base64. */
    const val MAX_CONTENT = 48 * 1024
    private val cbor = Cbor { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(Event.serializer())

    private fun batchKey(key: ByteArray) = Crypto.hkdf(key, ByteArray(0), "dra-relay-batch-v1".toByteArray(), 32)
    private fun tagKey(key: ByteArray) = Crypto.hkdf(key, ByteArray(0), "dra-relay-tag-v1".toByteArray(), 32)

    /** Dagnummer (UTC) van een tijdstip in seconden. */
    fun day(epochSeconds: Long) = Math.floorDiv(epochSeconds, 86_400L)

    /** Nostr-tag voor batches van deze epoch op [day]. */
    fun dayTag(key: ByteArray, day: Long): String = Crypto.hmacSha256(tagKey(key), "day:$day".toByteArray()).copyOf(16).toHex()

    private fun header(epoch: String) = byteArrayOf(VERSION) + epoch.toByteArray().let { byteArrayOf(it.size.toByte()) + it }

    fun encode(epoch: String, key: ByteArray, events: List<Event>): String {
        val plain = deflate(cbor.encodeToByteArray(listSerializer, events))
        val head = header(epoch)
        return Base64.getEncoder().encodeToString(head + Crypto.seal(batchKey(key), plain, head))
    }

    /** Epoch-id uit de kop, of null als het geen batch van ons is. */
    fun epochOf(content: String): String? = runCatching {
        val raw = Base64.getDecoder().decode(content)
        if (raw[0] != VERSION) return null
        String(raw, 2, raw[1].toInt())
    }.getOrNull()

    /** Null als de sleutel niet past of de inhoud niet klopt. */
    fun decode(content: String, key: ByteArray): List<Event>? = runCatching {
        val raw = Base64.getDecoder().decode(content)
        val headLen = 2 + raw[1].toInt()
        val head = raw.copyOfRange(0, headLen)
        val plain = Crypto.open(batchKey(key), raw.copyOfRange(headLen, raw.size), head) ?: return null
        cbor.decodeFromByteArray(listSerializer, inflate(plain))
    }.getOrNull()

    /** Verdeelt [events] in batches die elk onder [MAX_CONTENT] blijven. */
    fun split(epoch: String, key: ByteArray, events: List<Event>, maxContent: Int = MAX_CONTENT): List<Pair<List<Event>, String>> {
        if (events.isEmpty()) return emptyList()
        val out = ArrayList<Pair<List<Event>, String>>()
        fun go(part: List<Event>) {
            val content = encode(epoch, key, part)
            if (content.length <= maxContent || part.size == 1) {
                if (content.length <= maxContent) out += part to content
            } else {
                go(part.subList(0, part.size / 2)); go(part.subList(part.size / 2, part.size))
            }
        }
        events.chunked(400).forEach(::go)
        return out
    }

    private fun deflate(b: ByteArray): ByteArray {
        val d = Deflater(Deflater.BEST_COMPRESSION).apply { setInput(b); finish() }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return out.toByteArray()
    }

    private fun inflate(b: ByteArray): ByteArray {
        val i = Inflater().apply { setInput(b) }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (!i.finished()) {
            val n = i.inflate(buf)
            if (n == 0 && (i.needsInput() || i.needsDictionary())) break
            out.write(buf, 0, n)
            if (out.size() > 16 * 1024 * 1024) error("te groot")
        }
        i.end()
        return out.toByteArray()
    }
}
