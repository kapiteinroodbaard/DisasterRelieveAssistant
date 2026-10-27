package org.disasterrelieveassistant.core.location

import kotlinx.serialization.Serializable
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.crypto.fromB64
import org.disasterrelieveassistant.core.crypto.toB64

/**
 * Laatst bekende locatie van een lid. Geen permanent event maar een vervangbaar "laatste-waarde"-record
 * (design D7): alleen het nieuwste record per lid wordt bewaard en doorgegeven. Ondertekend door het lid zelf.
 */
@Serializable
data class LocationRecord(
    val member: String,
    val lat: Double,
    val lon: Double,
    val accuracy: Float,
    val time: Long,
    val paused: Boolean = false,
    val sig: String,
) {
    fun isAuthentic(): Boolean =
        try {
            Crypto.verify(member.fromB64(), sig.fromB64(), bytes(member, lat, lon, accuracy, time, paused))
        } catch (e: Exception) {
            false
        }

    companion object {
        private fun bytes(member: String, lat: Double, lon: Double, accuracy: Float, time: Long, paused: Boolean) =
            "loc1\n$member\n$lat\n$lon\n$accuracy\n$time\n$paused".toByteArray()

        fun create(identity: Identity, lat: Double, lon: Double, accuracy: Float, time: Long, paused: Boolean = false) =
            LocationRecord(identity.id, lat, lon, accuracy, time, paused, identity.sign(bytes(identity.id, lat, lon, accuracy, time, paused)).toB64())
    }
}

interface LocationStore {
    /** Bewaart [record] als het authentiek en nieuwer is dan wat er al is; geeft true als het werd opgeslagen. */
    fun offer(record: LocationRecord): Boolean
    fun all(): List<LocationRecord>
}

class InMemoryLocationStore : LocationStore {
    private val latest = HashMap<String, LocationRecord>()

    @Synchronized
    override fun offer(record: LocationRecord): Boolean {
        val cur = latest[record.member]
        if (cur != null && cur.time >= record.time) return false
        if (!record.isAuthentic()) return false
        latest[record.member] = record
        return true
    }

    @Synchronized
    override fun all(): List<LocationRecord> = latest.values.toList()
}
