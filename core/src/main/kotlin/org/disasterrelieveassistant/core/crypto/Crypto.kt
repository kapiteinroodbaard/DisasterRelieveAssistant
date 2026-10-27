package org.disasterrelieveassistant.core.crypto

import com.google.crypto.tink.subtle.Ed25519Sign
import com.google.crypto.tink.subtle.Ed25519Verify
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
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

fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
fun String.hexToBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
fun ByteArray.toB64(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)
fun String.fromB64(): ByteArray = Base64.getUrlDecoder().decode(this)
