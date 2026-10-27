package org.disasterrelieveassistant.sync.engine

/**
 * Kiest met welke peer we als volgende synchroniseren (design D5). Rotatie: een peer met afwijkende digest die we
 * het langst niet spraken gaat voor. Een peer met gelijke digest is alleen interessant om locaties te verversen.
 */
class PeerSelector(
    private val locationRefreshMs: Long = 3 * 60_000L,
    private val advertTtlMs: Long = 90_000L,
    private val failureBackoffMs: Long = 30_000L,
    private val unknownDigestIntervalMs: Long = 30_000L,
) {
    private val adverts = HashMap<String, MutableMap<TransportKind, PeerAdvert>>()
    private val lastSync = HashMap<String, Long>()
    private val lastFailure = HashMap<String, Long>()

    @Synchronized
    fun seen(a: PeerAdvert) {
        adverts.getOrPut(a.nodeTag) { HashMap() }[a.kind] = a
    }

    @Synchronized
    fun synced(nodeTag: String, at: Long) {
        lastSync[nodeTag] = at
        lastFailure.remove(nodeTag)
    }

    @Synchronized
    fun failed(nodeTag: String, at: Long) {
        lastFailure[nodeTag] = at
    }

    @Synchronized
    fun lastSyncOf(nodeTag: String): Long? = lastSync[nodeTag]

    /** Snelste nog geldige advertentie van een peer (spec peer-sync "Transportvoorkeur"). */
    @Synchronized
    fun bestRoute(nodeTag: String, now: Long, usable: (TransportKind) -> Boolean = { true }): PeerAdvert? =
        adverts[nodeTag]?.values
            ?.filter { now - it.seenAt <= advertTtlMs && usable(it.kind) }
            ?.minByOrNull { it.kind.rank }

    @Synchronized
    fun visiblePeers(now: Long): List<PeerAdvert> =
        adverts.keys.mapNotNull { bestRoute(it, now) }

    @Synchronized
    fun next(
        ownTag: String,
        ownDigest: String,
        now: Long,
        busy: Set<String>,
        usable: (TransportKind) -> Boolean = { true },
    ): PeerAdvert? =
        adverts.keys
            .asSequence()
            .filter { it != ownTag && it !in busy }
            .filter { tag -> lastFailure[tag]?.let { now - it > failureBackoffMs } ?: true }
            .mapNotNull { bestRoute(it, now, usable) }
            .filter { a ->
                val since = now - (lastSync[a.nodeTag] ?: 0L)
                when (a.digest) {
                    ownDigest -> since > locationRefreshMs
                    UNKNOWN_DIGEST -> since > unknownDigestIntervalMs // bijv. via mDNS of QR gevonden
                    else -> true
                }
            }
            .sortedWith(compareBy<PeerAdvert> { if (it.digest != ownDigest) 0 else 1 }.thenBy { lastSync[it.nodeTag] ?: 0L })
            .firstOrNull()

    companion object {
        /** Digest voor peers waarvan de inhoud onbekend is (mDNS, handmatig via QR). */
        const val UNKNOWN_DIGEST = "?"
    }
}
