package org.disasterrelieveassistant.sync.net

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.Cbor
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.crypto.fromB64
import org.disasterrelieveassistant.core.crypto.toHex
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Wat een toestel over zijn community weet om met andere leden te mogen praten. */
class CommunityCredentials(val communityId: String, val key: ByteArray) {
    /** Korte, niet-geheime aanduiding van de community voor advertenties (geen afleiding van de sleutel mogelijk). */
    val tag: ByteArray by lazy { Crypto.hmacSha256(key, "dra-tag".toByteArray()).copyOf(8) }
    val tagHex: String get() = tag.toHex()
}

class HandshakeFailed(msg: String) : Exception(msg)

@Serializable
private class Hello(val v: Int, val tag: ByteArray, val nonce: ByteArray, val pub: String)

@Serializable
private class Proof(val mac: ByteArray, val sig: ByteArray)

/**
 * Wederzijdse handshake (design D3, spec peer-sync "Geen communitydata zonder lidmaatschap"): beide kanten bewijzen
 * bezit van de community-sleutel (HMAC) en van hun identiteitssleutel (Ed25519). Daarna is alle verkeer
 * versleuteld met AES-GCM onder sessiesleutels afgeleid van de community-sleutel en beide nonces.
 */
@OptIn(ExperimentalSerializationApi::class)
object SecureChannel {
    private const val VERSION = 1
    private val cbor = Cbor { ignoreUnknownKeys = true }

    suspend fun initiate(conn: Connection, me: Identity, creds: CommunityCredentials): SecureConnection {
        val nonceA = Crypto.randomBytes(32)
        conn.send(cbor.encodeToByteArray(Hello.serializer(), Hello(VERSION, creds.tag, nonceA, me.id)))
        val helloB = cbor.decodeFromByteArray(Hello.serializer(), conn.receive())
        if (!helloB.tag.contentEquals(creds.tag)) throw HandshakeFailed("andere community")
        val t = transcript(nonceA, helloB.nonce, me.id, helloB.pub, creds.tag)
        val proofB = cbor.decodeFromByteArray(Proof.serializer(), conn.receive())
        verify(proofB, "B", t, helloB.pub, creds)
        conn.send(cbor.encodeToByteArray(Proof.serializer(), prove("A", t, me, creds)))
        val (kAB, kBA) = sessionKeys(creds, nonceA, helloB.nonce, t)
        return SecureConnection(conn, helloB.pub, sendKey = kAB, receiveKey = kBA)
    }

    suspend fun accept(conn: Connection, me: Identity, creds: CommunityCredentials): SecureConnection {
        val helloA = cbor.decodeFromByteArray(Hello.serializer(), conn.receive())
        if (helloA.v != VERSION) throw HandshakeFailed("onbekende protocolversie ${helloA.v}")
        if (!helloA.tag.contentEquals(creds.tag)) throw HandshakeFailed("andere community")
        val nonceB = Crypto.randomBytes(32)
        conn.send(cbor.encodeToByteArray(Hello.serializer(), Hello(VERSION, creds.tag, nonceB, me.id)))
        val t = transcript(helloA.nonce, nonceB, helloA.pub, me.id, creds.tag)
        conn.send(cbor.encodeToByteArray(Proof.serializer(), prove("B", t, me, creds)))
        val proofA = cbor.decodeFromByteArray(Proof.serializer(), conn.receive())
        verify(proofA, "A", t, helloA.pub, creds)
        val (kAB, kBA) = sessionKeys(creds, helloA.nonce, nonceB, t)
        return SecureConnection(conn, helloA.pub, sendKey = kBA, receiveKey = kAB)
    }

    private fun transcript(nA: ByteArray, nB: ByteArray, pubA: String, pubB: String, tag: ByteArray) =
        "dra-hs1".toByteArray() + nA + nB + pubA.toByteArray() + "|".toByteArray() + pubB.toByteArray() + tag

    private fun prove(role: String, t: ByteArray, me: Identity, creds: CommunityCredentials): Proof {
        val data = role.toByteArray() + t
        return Proof(Crypto.hmacSha256(creds.key, data), me.sign(data))
    }

    private fun verify(p: Proof, role: String, t: ByteArray, pub: String, creds: CommunityCredentials) {
        val data = role.toByteArray() + t
        if (!java.security.MessageDigest.isEqual(p.mac, Crypto.hmacSha256(creds.key, data))) {
            throw HandshakeFailed("geen geldig bewijs van lidmaatschap")
        }
        if (!Crypto.verify(pub.fromB64(), p.sig, data)) throw HandshakeFailed("ongeldige handtekening")
    }

    private fun sessionKeys(creds: CommunityCredentials, nA: ByteArray, nB: ByteArray, t: ByteArray): Pair<ByteArray, ByteArray> {
        val okm = hkdf(creds.key, nA + nB, "dra-session-v1".toByteArray() + Crypto.sha256(t), 64)
        return okm.copyOfRange(0, 32) to okm.copyOfRange(32, 64)
    }

    /** HKDF-SHA256 (RFC 5869). */
    fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prk = Crypto.hmacSha256(salt, ikm)
        val out = ByteArray(length)
        var prev = ByteArray(0)
        var pos = 0
        var i = 1
        while (pos < length) {
            prev = Crypto.hmacSha256(prk, prev + info + byteArrayOf(i.toByte()))
            val n = minOf(prev.size, length - pos)
            System.arraycopy(prev, 0, out, pos, n)
            pos += n; i++
        }
        return out
    }
}

/** Versleutelde verbinding na een geslaagde handshake. [peerId] is de identiteit (publieke sleutel) van de peer. */
class SecureConnection internal constructor(
    private val inner: Connection,
    val peerId: String,
    sendKey: ByteArray,
    receiveKey: ByteArray,
) : Connection {
    override val description: String get() = inner.description
    private val sendKey = SecretKeySpec(sendKey, "AES")
    private val receiveKey = SecretKeySpec(receiveKey, "AES")
    private var sendCounter = 0L
    private var receiveCounter = 0L

    private fun nonce(counter: Long) = ByteBuffer.allocate(12).putInt(0).putLong(counter).array()

    override suspend fun send(frame: ByteArray) {
        val c = synchronized(this) { sendCounter++ }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, sendKey, GCMParameterSpec(128, nonce(c)))
        inner.send(cipher.doFinal(frame))
    }

    override suspend fun receive(): ByteArray {
        val data = inner.receive()
        val c = receiveCounter++
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, receiveKey, GCMParameterSpec(128, nonce(c)))
        return try {
            cipher.doFinal(data)
        } catch (e: Exception) {
            close(); throw ConnectionClosed("ongeldig versleuteld frame")
        }
    }

    override fun close() = inner.close()
}
