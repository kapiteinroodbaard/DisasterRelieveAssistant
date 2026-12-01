package org.disasterrelieveassistant.sync.relay

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.hexToBytes
import org.disasterrelieveassistant.core.crypto.toHex

/** Nostr-event (NIP-01). Velden heten zoals in het protocol. */
@Suppress("PropertyName")
@Serializable
data class NostrEvent(
    val id: String,
    val pubkey: String,
    val created_at: Long,
    val kind: Int,
    val tags: List<List<String>>,
    val content: String,
    val sig: String,
) {
    fun tag(name: String): String? = tags.firstOrNull { it.size >= 2 && it[0] == name }?.get(1)
}

/** Filter voor een REQ (NIP-01); [tags] is bijv. "t" -> waarden. */
data class NostrFilter(
    val kinds: List<Int> = emptyList(),
    val tags: Map<String, List<String>> = emptyMap(),
    val since: Long? = null,
    val until: Long? = null,
    val limit: Int? = null,
) {
    fun toJson(): JsonObject = buildJsonObject {
        if (kinds.isNotEmpty()) put("kinds", JsonArray(kinds.map(::JsonPrimitive)))
        tags.forEach { (k, v) -> put("#$k", JsonArray(v.map(::JsonPrimitive))) }
        since?.let { put("since", it) }
        until?.let { put("until", it) }
        limit?.let { put("limit", it) }
    }

    fun matches(e: NostrEvent): Boolean =
        (kinds.isEmpty() || e.kind in kinds) &&
            tags.all { (k, v) -> e.tags.any { it.size >= 2 && it[0] == k && it[1] in v } } &&
            (since == null || e.created_at >= since) && (until == null || e.created_at <= until)
}

/** Berichten van een relay naar ons. */
sealed class RelayMessage {
    data class Event(val sub: String, val event: NostrEvent) : RelayMessage()
    data class Eose(val sub: String) : RelayMessage()
    data class Ok(val id: String, val accepted: Boolean, val message: String) : RelayMessage()
    data class Closed(val sub: String, val message: String) : RelayMessage()
    data class Notice(val message: String) : RelayMessage()
}

object Nostr {
    /** NIP-78: app-specifieke data. Bekend bij relays, dus minder vaak geweigerd dan een eigen kind. */
    const val KIND_APP_DATA = 30078

    val json = Json { ignoreUnknownKeys = true }

    fun idOf(pubkey: String, createdAt: Long, kind: Int, tags: List<List<String>>, content: String): String {
        val arr = buildJsonArray {
            add(JsonPrimitive(0)); add(JsonPrimitive(pubkey)); add(JsonPrimitive(createdAt)); add(JsonPrimitive(kind))
            add(JsonArray(tags.map { t -> JsonArray(t.map(::JsonPrimitive)) })); add(JsonPrimitive(content))
        }
        return Crypto.sha256Hex(arr.toString().toByteArray(Charsets.UTF_8))
    }

    /** Ondertekent een nieuw event met [privateKey] (BIP-340). */
    fun create(privateKey: ByteArray, createdAt: Long, kind: Int, tags: List<List<String>>, content: String): NostrEvent {
        val pub = Schnorr.publicKey(privateKey).toHex()
        val id = idOf(pub, createdAt, kind, tags, content)
        return NostrEvent(id, pub, createdAt, kind, tags, content, Schnorr.sign(privateKey, id.hexToBytes()).toHex())
    }

    fun isValid(e: NostrEvent): Boolean = runCatching {
        idOf(e.pubkey, e.created_at, e.kind, e.tags, e.content) == e.id &&
            Schnorr.verify(e.pubkey.hexToBytes(), e.id.hexToBytes(), e.sig.hexToBytes())
    }.getOrDefault(false)

    fun eventMessage(e: NostrEvent): String =
        buildJsonArray { add(JsonPrimitive("EVENT")); add(json.encodeToJsonElement(NostrEvent.serializer(), e)) }.toString()

    fun reqMessage(sub: String, filter: NostrFilter): String =
        buildJsonArray { add(JsonPrimitive("REQ")); add(JsonPrimitive(sub)); add(filter.toJson()) }.toString()

    fun closeMessage(sub: String): String = buildJsonArray { add(JsonPrimitive("CLOSE")); add(JsonPrimitive(sub)) }.toString()

    /** Null bij een onbekend of onleesbaar bericht. */
    fun parse(text: String): RelayMessage? = runCatching {
        val a = json.parseToJsonElement(text).jsonArray
        fun str(i: Int) = a.getOrNull(i)?.jsonPrimitive?.contentOrNull ?: ""
        when (str(0)) {
            "EVENT" -> RelayMessage.Event(str(1), json.decodeFromJsonElement(NostrEvent.serializer(), a[2]))
            "EOSE" -> RelayMessage.Eose(str(1))
            "OK" -> RelayMessage.Ok(str(1), a[2].jsonPrimitive.booleanOrNull == true, str(3))
            "CLOSED" -> RelayMessage.Closed(str(1), str(2))
            "NOTICE" -> RelayMessage.Notice(str(1))
            else -> null
        }
    }.getOrNull()
}
