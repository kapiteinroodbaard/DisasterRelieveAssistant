package org.disasterrelieveassistant.core.event

import kotlinx.serialization.Serializable
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.crypto.fromB64
import org.disasterrelieveassistant.core.crypto.toB64

/**
 * Onveranderlijk, ondertekend event (design D1). [body] is de JSON van een [EventBody] precies zoals de auteur
 * hem schreef; we hashen en ondertekenen die bytes, zodat er geen canonicalisatie nodig is en een doorgegeven
 * event op elk toestel dezelfde [id] heeft.
 */
@Serializable
data class Event(
    val id: String,
    val author: String,
    val hlc: Hlc,
    val type: String,
    val body: String,
    val sig: String,
) {
    fun signedBytes(): ByteArray = signedBytes(author, hlc, type, body)

    /** Klopt de id met de inhoud en de handtekening met de auteur? */
    fun isAuthentic(): Boolean =
        try {
            val bytes = signedBytes()
            Crypto.sha256Hex(bytes) == id && Crypto.verify(author.fromB64(), sig.fromB64(), bytes)
        } catch (e: Exception) {
            false
        }

    fun decode(): EventBody = EventCodec.decodeBody(body)

    companion object {
        private const val VERSION = "dra1"

        fun signedBytes(author: String, hlc: Hlc, type: String, body: String): ByteArray =
            "$VERSION\n$author\n${hlc.wall}.${hlc.counter}\n$type\n$body".toByteArray(Charsets.UTF_8)

        fun create(identity: Identity, hlc: Hlc, body: EventBody): Event {
            val json = EventCodec.encodeBody(body)
            val type = EventCodec.typeOf(body)
            val bytes = signedBytes(identity.id, hlc, type, json)
            return Event(
                id = Crypto.sha256Hex(bytes),
                author = identity.id,
                hlc = hlc,
                type = type,
                body = json,
                sig = identity.sign(bytes).toB64(),
            )
        }

        /** Totale, deterministische volgorde voor projecties: HLC, dan auteur, dan id. */
        val ORDER: Comparator<Event> = compareBy<Event> { it.hlc }.thenBy { it.author }.thenBy { it.id }
    }
}
