package org.disasterrelieveassistant.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.disasterrelieveassistant.core.crypto.fromB64
import org.disasterrelieveassistant.core.crypto.toB64
import org.disasterrelieveassistant.core.event.Event

/** QR-inhoud voor toetreden en verbinden (spec community-identity, peer-sync). */
object Invites {
    private val json = Json { ignoreUnknownKeys = true }

    /** Identiteits-QR van een (nieuwe) gebruiker. */
    data class IdentityCode(val memberId: String, val name: String)

    fun identityCode(memberId: String, name: String) = "DRA-ID:1:$memberId:${name.toByteArray().toB64()}"

    fun parseIdentity(text: String): IdentityCode? {
        val p = text.trim().split(":")
        if (p.size != 4 || p[0] != "DRA-ID" || p[1] != "1") return null
        return runCatching { IdentityCode(p[2].also { require(it.fromB64().size == 32) }, String(p[3].fromB64())) }.getOrNull()
    }

    /**
     * Persoon die het toelatende lid koos bij "Wie is dit?" (spec community-identity "Hulpverlener koppelen aan een
     * persoon"). Naam, adres en huisgenoten reizen mee, zodat de vraag "Ben jij …?" ook leesbaar is als de persoon
     * nog niet binnen is.
     */
    @Serializable
    data class PersonHint(val id: String, val name: String, val address: String? = null, val housemates: List<String> = emptyList())

    /** Uitnodiging die de uitnodiger na het toelaten toont: community-gegevens plus het toelatingsevent. */
    @Serializable
    data class JoinCode(
        val communityId: String,
        val communityName: String,
        val key: String,
        val memberAdded: Event,
        /** Optioneel (2.9); oudere versies negeren het. */
        val suggestedPerson: PersonHint? = null,
    )

    fun joinCode(code: JoinCode) = "DRA-JOIN:1:" + json.encodeToString(JoinCode.serializer(), code).toByteArray().toB64()

    fun encodeHint(h: PersonHint): String = json.encodeToString(PersonHint.serializer(), h)

    fun decodeHint(s: String): PersonHint? = runCatching { json.decodeFromString(PersonHint.serializer(), s) }.getOrNull()

    fun parseJoin(text: String): JoinCode? {
        val t = text.trim()
        if (!t.startsWith("DRA-JOIN:1:")) return null
        return runCatching { json.decodeFromString(JoinCode.serializer(), String(t.removePrefix("DRA-JOIN:1:").fromB64())) }.getOrNull()
    }

    /** Netwerk-QR voor handmatig verbinden als automatisch vinden niet werkt (client-isolatie, geen mDNS). */
    data class NetworkCode(val host: String, val port: Int)

    fun networkCode(host: String, port: Int) = "DRA-NET:1:$host:$port"

    fun parseNetwork(text: String): NetworkCode? {
        val t = text.trim()
        if (!t.startsWith("DRA-NET:1:")) return null
        val rest = t.removePrefix("DRA-NET:1:")
        val idx = rest.lastIndexOf(':')
        if (idx <= 0) return null
        return runCatching { NetworkCode(rest.substring(0, idx), rest.substring(idx + 1).toInt()) }.getOrNull()
    }
}
