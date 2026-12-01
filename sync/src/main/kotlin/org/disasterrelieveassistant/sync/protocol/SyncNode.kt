package org.disasterrelieveassistant.sync.protocol

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventStore
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.location.LocationStore
import org.disasterrelieveassistant.sync.blob.BlobStore
import org.disasterrelieveassistant.sync.net.CommunityCredentials

/** Alles wat een sync-sessie van het lokale toestel nodig heeft. */
interface SyncNode {
    val identity: Identity
    val credentials: CommunityCredentials
    val events: EventStore
    val blobs: BlobStore
    val locations: LocationStore
    val clock: HlcClock

    /** Blobs die dit toestel nog (deels) mist, in volgorde van prioriteit (design D5: foto's vóór kaartpakketten). */
    fun wantedBlobs(): List<BlobRef>

    /** Zoekt een blob op aan de hand van zijn hash, voor het beantwoorden van verzoeken van peers. */
    fun resolveBlob(hash: String): BlobRef?

    /**
     * Mag deze peer (identiteit na de handshake) gegevens uitwisselen? Niet als zijn toegang is afgenomen. Een nog
     * onbekend lid wordt wel toegelaten: zijn `member_added` kan nog onderweg zijn.
     */
    fun acceptsPeer(peerId: String): Boolean = true

    fun onEventsReceived(events: List<Event>) {}
    fun onLocationsReceived() {}
    fun onChunkReceived(ref: BlobRef) {}
}
