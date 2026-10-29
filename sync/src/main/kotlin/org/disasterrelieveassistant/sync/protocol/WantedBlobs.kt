package org.disasterrelieveassistant.sync.protocol

import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.sync.blob.BlobStore

/**
 * Welke blobs een toestel nog mist, in volgorde van prioriteit (design D5, D9): eerst voorvertoningen van foto's,
 * dan volledige foto's, dan het overzichtsdeel van kaartpakketten, de adresindex en als laatste het kaartdetail.
 */
object WantedBlobs {
    fun referenced(state: CommunityState): List<BlobRef> {
        val photos = state.markers.values.mapNotNull { it.photo } +
            state.addresses.values.flatMap { a -> a.photos.map { it.ref } } +
            state.tasks.values.flatMap { t -> t.updates.mapNotNull { it.photo } }
        val packages = state.activeMapPackages.sortedByDescending { it.event.createdAt }
        return (photos.map { it.preview } +
            photos.map { it.full } +
            packages.map { it.event.overview } +
            packages.mapNotNull { it.event.addresses } +
            packages.mapNotNull { it.event.detail }).distinctBy { it.hash }
    }

    fun missing(state: CommunityState, blobs: BlobStore): List<BlobRef> =
        referenced(state).filter { !blobs.isComplete(it) }

    /** Alle blobs die in de community bekend zijn (ook vervangen kaartpakketten), om verzoeken te beantwoorden. */
    fun index(state: CommunityState): Map<String, BlobRef> =
        (referenced(state) + state.mapPackages.flatMap { it.blobs }).associateBy { it.hash }
}
