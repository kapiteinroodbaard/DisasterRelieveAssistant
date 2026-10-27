package org.disasterrelieveassistant.core.event

import kotlinx.serialization.Serializable

/** Hybrid logical clock-tijdstempel: wandklok in ms plus teller voor gelijke ms (design D1). */
@Serializable
data class Hlc(val wall: Long, val counter: Int = 0) : Comparable<Hlc> {
    override fun compareTo(other: Hlc): Int =
        if (wall != other.wall) wall.compareTo(other.wall) else counter.compareTo(other.counter)

    override fun toString(): String = "$wall.$counter"
}

/**
 * Lokale HLC. [tick] geeft een strikt oplopende tijdstempel; [observe] verwerkt een ontvangen tijdstempel zodat
 * eigen events daarna causaal later liggen. Tijdstempels die meer dan [maxDriftMs] in de toekomst liggen
 * (verkeerd ingestelde klok van een peer) trekken de lokale klok niet mee.
 */
class HlcClock(
    private val now: () -> Long = System::currentTimeMillis,
    private val maxDriftMs: Long = 24 * 60 * 60 * 1000L,
) {
    private var last = Hlc(0, 0)

    @Synchronized
    fun tick(): Hlc {
        val pt = now()
        last = if (pt > last.wall) Hlc(pt, 0) else Hlc(last.wall, last.counter + 1)
        return last
    }

    @Synchronized
    fun observe(remote: Hlc) {
        val pt = now()
        if (remote.wall > pt + maxDriftMs) return
        val wall = maxOf(pt, last.wall, remote.wall)
        last = when {
            wall == last.wall && wall == remote.wall -> Hlc(wall, maxOf(last.counter, remote.counter) + 1)
            wall == last.wall -> Hlc(wall, last.counter + 1)
            wall == remote.wall -> Hlc(wall, remote.counter + 1)
            else -> Hlc(wall, 0)
        }
    }

    @Synchronized
    fun current(): Hlc = last
}
