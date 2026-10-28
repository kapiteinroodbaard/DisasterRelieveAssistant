package org.disasterrelieveassistant.sync.engine

import org.disasterrelieveassistant.sync.net.Connection

/** Verbindingswegen in volgorde van voorkeur (spec peer-sync "Transportvoorkeur"). */
enum class TransportKind(val rank: Int, val label: String) {
    LAN(0, "Wifi-netwerk"),
    WIFI_AWARE(1, "Wi-Fi Aware"),
    BLUETOOTH(2, "Bluetooth"),
    MEMORY(3, "Geheugen"),
}

/**
 * Een peer zoals een transport hem ziet. [nodeTag] identificeert het toestel over transports heen,
 * [digest] vat zijn data samen: gelijke digest betekent dat er niets uit te wisselen is.
 */
data class PeerAdvert(
    val nodeTag: String,
    val digest: String,
    val kind: TransportKind,
    val address: String,
    val seenAt: Long,
    val handle: Any? = null,
)

interface TransportListener {
    fun onPeerSeen(advert: PeerAdvert)
    fun onIncoming(conn: Connection, kind: TransportKind)
}

/** Eén verbindingsweg (LAN, Wi-Fi Aware, Bluetooth). Accepteert altijd inkomende verbindingen zodra gestart. */
interface Transport {
    val kind: TransportKind
    val isAvailable: Boolean

    /** Draait het transport nog na [start]? Onwaar als het zelf is uitgevallen (bijv. Bluetooth uit en weer aan). */
    val isRunning: Boolean get() = true

    /** Start adverteren en het accepteren van inkomende verbindingen. */
    fun start(listener: TransportListener)
    fun stop()

    /** Zoeken naar peers aan/uit; uit zodra het maximum aantal open verbindingen bereikt is. */
    fun setDiscovery(enabled: Boolean)

    /** Werkt de geadverteerde digest bij. */
    fun updateAdvert(nodeTag: String, digest: String)

    suspend fun connect(advert: PeerAdvert): Connection
}
