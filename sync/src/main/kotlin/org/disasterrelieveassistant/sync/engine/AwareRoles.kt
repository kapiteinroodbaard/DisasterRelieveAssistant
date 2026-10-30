package org.disasterrelieveassistant.sync.engine

/**
 * Wie start een Wi-Fi Aware-verbinding? Alleen het toestel met de laagste node-tag, zodat twee toestellen elkaar niet
 * tegelijk een datapad aanvragen (change fix-wifi-aware-sync, design D2).
 */
object AwareRoles {
    fun initiates(ownTag: String, peerTag: String): Boolean = ownTag < peerTag
}
