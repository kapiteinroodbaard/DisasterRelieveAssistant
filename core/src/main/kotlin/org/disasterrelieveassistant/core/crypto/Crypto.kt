package org.disasterrelieveassistant.core.crypto

import com.google.crypto.tink.subtle.Ed25519Sign
import com.google.crypto.tink.subtle.Ed25519Verify
import com.google.crypto.tink.subtle.X25519
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Kleine verzameling crypto-hulpmiddelen; Ed25519 via Tink (design D3). */
object Crypto {
    private val random = SecureRandom()

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { random.nextBytes(it) }

    fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

    fun sha256Hex(bytes: ByteArray): String = sha256(bytes).toHex()

    fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal(data)
        }

    /** HKDF-SHA256 (RFC 5869); een lege [salt] telt als 32 nulbytes. */
    fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray {
        val prk = hmacSha256(if (salt.isEmpty()) ByteArray(32) else salt, ikm)
        val out = ByteArray(length)
        var prev = ByteArray(0)
        var pos = 0
        var i = 1
        while (pos < length) {
            prev = hmacSha256(prk, prev + info + byteArrayOf(i.toByte()))
            val n = minOf(prev.size, length - pos)
            System.arraycopy(prev, 0, out, pos, n)
            pos += n; i++
        }
        return out
    }

    /** AES-256-GCM met willekeurige nonce: nonce (12 bytes) + versleutelde tekst. */
    fun seal(key: ByteArray, plain: ByteArray, aad: ByteArray = ByteArray(0)): ByteArray {
        val nonce = randomBytes(12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        c.updateAAD(aad)
        return nonce + c.doFinal(plain)
    }

    /** Omgekeerde van [seal]; null als de sleutel niet past of de inhoud gewijzigd is. */
    fun open(key: ByteArray, sealed: ByteArray, aad: ByteArray = ByteArray(0)): ByteArray? = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed, 0, 12))
        c.updateAAD(aad)
        c.doFinal(sealed, 12, sealed.size - 12)
    }.getOrNull()

    fun verify(publicKey: ByteArray, signature: ByteArray, data: ByteArray): Boolean =
        try {
            Ed25519Verify(publicKey).verify(signature, data)
            true
        } catch (e: Exception) {
            false
        }
}

/** Ed25519-sleutelpaar van een gebruiker. De privésleutel verlaat het toestel nooit. */
class Identity(val privateKey: ByteArray, val publicKey: ByteArray) {
    private val signer by lazy { Ed25519Sign(privateKey) }

    val id: String get() = publicKey.toB64()

    fun sign(data: ByteArray): ByteArray = signer.sign(data)

    companion object {
        fun generate(): Identity {
            val kp = Ed25519Sign.KeyPair.newKeyPair()
            return Identity(kp.privateKey, kp.publicKey)
        }
    }
}

/**
 * X25519-sleutelpaar om geheimen voor één lid te versleutelen (sealed box: tijdelijke X25519-sleutel, HKDF en
 * AES-GCM). Gebruikt voor de internetsleutel; staat los van de [Identity].
 */
class BoxKeyPair(val privateKey: ByteArray, val publicKey: ByteArray) {
    fun open(sealed: ByteArray): ByteArray? = runCatching {
        val eph = sealed.copyOfRange(0, 32)
        Crypto.open(boxKey(X25519.computeSharedSecret(privateKey, eph), eph, publicKey), sealed.copyOfRange(32, sealed.size))
    }.getOrNull()

    companion object {
        fun generate(): BoxKeyPair = fromPrivate(X25519.generatePrivateKey())

        fun fromPrivate(privateKey: ByteArray) = BoxKeyPair(privateKey, X25519.publicFromPrivate(privateKey))

        /** Versleutelt [plain] zodat alleen de eigenaar van [recipient] het kan lezen. */
        fun seal(recipient: ByteArray, plain: ByteArray): ByteArray {
            val eph = X25519.generatePrivateKey()
            val ephPub = X25519.publicFromPrivate(eph)
            return ephPub + Crypto.seal(boxKey(X25519.computeSharedSecret(eph, recipient), ephPub, recipient), plain)
        }

        private fun boxKey(shared: ByteArray, ephPub: ByteArray, recipient: ByteArray) =
            Crypto.hkdf(shared, ephPub + recipient, "dra-box-v1".toByteArray(), 32)
    }
}

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
fun String.hexToBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
fun ByteArray.toB64(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)
fun String.fromB64(): ByteArray = Base64.getUrlDecoder().decode(this)
