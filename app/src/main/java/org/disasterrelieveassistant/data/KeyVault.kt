package org.disasterrelieveassistant.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.disasterrelieveassistant.core.crypto.fromB64
import org.disasterrelieveassistant.core.crypto.toB64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Bewaart kleine geheimen (identiteitssleutel, community-sleutel, database-wachtwoord) versleuteld met een
 * AES-sleutel in de Android Keystore (design D3). De Keystore-sleutel zelf verlaat de hardware niet.
 */
class KeyVault(context: Context) {
    private val prefs = context.getSharedPreferences("vault", Context.MODE_PRIVATE)
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun masterKey(): SecretKey {
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    @Synchronized
    fun put(name: String, secret: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey())
        val ct = cipher.doFinal(secret)
        prefs.edit().putString(name, cipher.iv.toB64() + "." + ct.toB64()).apply()
    }

    @Synchronized
    fun get(name: String): ByteArray? {
        val stored = prefs.getString(name, null) ?: return null
        val (iv, ct) = stored.split(".").let { it[0].fromB64() to it[1].fromB64() }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, masterKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ct)
    }

    fun getOrCreate(name: String, size: Int): ByteArray =
        get(name) ?: org.disasterrelieveassistant.core.crypto.Crypto.randomBytes(size).also { put(name, it) }

    fun remove(name: String) = prefs.edit().remove(name).apply()

    companion object {
        private const val ALIAS = "dra_master"
    }
}
