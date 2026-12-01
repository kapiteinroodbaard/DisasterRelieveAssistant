package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.crypto.BoxKeyPair
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.fromB64
import org.disasterrelieveassistant.core.crypto.toB64
import org.disasterrelieveassistant.core.crypto.toHex
import org.disasterrelieveassistant.core.event.InternetKeyGranted

/**
 * Internetsleutels (sleutelrotatie, variant B): los van de gemeenschapssleutel, die voor Bluetooth en wifi blijft.
 * Elke epoch is een willekeurige sleutel, per lid versleuteld met zijn [BoxKeyPair]. Wie zijn toegang verloor, krijgt
 * de volgende epoch niet en kan wat daarna via internet gaat niet meer lezen.
 */
object InternetKeys {

    /** Epoch-id -> sleutel, voor alle epochs die voor [me] versleuteld zijn. */
    fun unlock(state: CommunityState, me: String, box: BoxKeyPair): Map<String, ByteArray> =
        state.internet.epochs.mapNotNull { e -> e.keys[me]?.let { k -> box.open(k.fromB64())?.let { e.id to it } } }.toMap()

    /**
     * Wat een coordinator-telefoon nu moet vastleggen: een nieuwe epoch als die nodig is (nog geen, of iemand verloor
     * na de huidige zijn toegang), anders de huidige sleutel voor leden die hem nog missen. Null als er niets te doen is.
     */
    fun next(state: CommunityState, me: String, box: BoxKeyPair): InternetKeyGranted? {
        val internet = state.internet
        if (!internet.enabled || !state.isAdmin(me) || internet.boxKeys[me] != box.publicKey.toB64()) return null
        if (internet.needsRotation) {
            val key = Crypto.randomBytes(32)
            return InternetKeyGranted(Crypto.randomBytes(8).toHex(), sealFor(state, state.activeMembers.map { it.id }, key))
        }
        val current = internet.current ?: return null
        if (internet.missingGrants.isEmpty()) return null
        val key = current.keys[me]?.let { box.open(it.fromB64()) } ?: return null
        return InternetKeyGranted(current.id, sealFor(state, internet.missingGrants, key))
    }

    private fun sealFor(state: CommunityState, members: List<String>, key: ByteArray): Map<String, String> =
        members.mapNotNull { m -> state.internet.boxKeys[m]?.let { m to BoxKeyPair.seal(it.fromB64(), key).toB64() } }.toMap()
}
