package org.disasterrelieveassistant.sync

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.sync.net.CommunityCredentials
import org.disasterrelieveassistant.sync.protocol.SyncNode
import org.disasterrelieveassistant.sync.protocol.WantedBlobs

/** Koppelt de sync-engine aan de lokale [Repository]. */
class AppSyncNode(
    private val repo: Repository,
    override val identity: Identity,
    override val credentials: CommunityCredentials,
) : SyncNode {
    override val events get() = repo.events
    override val blobs get() = repo.blobs
    override val locations get() = repo.locations
    override val clock get() = repo.clock

    override fun wantedBlobs(): List<BlobRef> = WantedBlobs.missing(repo.state.value, repo.blobs)
    override fun resolveBlob(hash: String): BlobRef? = WantedBlobs.index(repo.state.value)[hash]

    override fun acceptsPeer(peerId: String) = repo.state.value.members[peerId]?.isRevoked != true
    override fun onEventsReceived(events: List<Event>) = repo.requestReproject()
    override fun onLocationsReceived() = repo.refreshLocations()
    override fun onChunkReceived(ref: BlobRef) {
        if (repo.blobs.isComplete(ref)) repo.blobCompleted(ref)
    }
}
