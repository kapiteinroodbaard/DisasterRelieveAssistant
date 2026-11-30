package org.disasterrelieveassistant.core.location

import org.disasterrelieveassistant.core.domain.Geo

/** Eén meting van een locatieprovider (GPS of netwerk). */
data class Fix(val lat: Double, val lon: Double, val accuracy: Float, val time: Long)

/**
 * Kiest uit de metingen van GPS en netwerk de positie die gedeeld wordt, zodat het punt niet over de kaart springt:
 *
 * 1. een nieuwe meting vervangt de vorige alleen als hij ongeveer even nauwkeurig of beter is; de onzekerheid van de
 *    vorige groeit met haar leeftijd (je kunt intussen gelopen hebben), en na [staleMs] telt hij niet meer;
 * 2. een meting met meer dan [maxAccuracyM] onzekerheid wordt genegeerd zolang er een recente betere is;
 * 3. bij stilstand wordt over de laatste [windowMs] een gemiddelde genomen, gewogen naar nauwkeurigheid;
 * 4. een meting die een onmogelijke snelheid (meer dan [maxSpeedMps]) zou betekenen, wordt genegeerd.
 */
class FixFilter(
    private val staleMs: Long = 120_000,
    private val maxAccuracyM: Float = 100f,
    private val maxSpeedMps: Double = 150 / 3.6,
    private val windowMs: Long = 60_000,
    /** Hoe snel de onzekerheid van een oude meting groeit (ongeveer stevig wandelen). */
    private val driftMps: Double = 1.5,
) {
    private val window = ArrayDeque<Fix>()

    /** De laatst geaccepteerde meting. */
    val last: Fix? get() = window.lastOrNull()

    /** Verwerkt een meting; true als hij geaccepteerd is. */
    fun offer(f: Fix): Boolean {
        val prev = last
        if (prev != null && f.time >= prev.time - 1_000) {
            val age = f.time - prev.time
            if (age < staleMs) {
                if (f.accuracy > maxAccuracyM && prev.accuracy <= maxAccuracyM) return false
                if (f.accuracy > prev.accuracy + age / 1000.0 * driftMps + 10) return false
                val d = Geo.distance(prev.lat, prev.lon, f.lat, f.lon) - prev.accuracy - f.accuracy
                if (d > 0 && d / maxOf(age, 1_000) * 1000 > maxSpeedMps) return false
            }
        } else if (prev != null) return false // ouder dan wat we al hebben
        window.addLast(f)
        while (window.size > 1 && f.time - window.first().time > windowMs) window.removeFirst()
        return true
    }

    /**
     * De te delen positie: bij stilstand (alle metingen in het venster dicht bij de nieuwste) het naar nauwkeurigheid
     * gewogen gemiddelde, anders de nieuwste meting. Null als er niets is of de laatste meting ouder is dan [maxAgeMs].
     */
    fun current(now: Long, maxAgeMs: Long = staleMs): Fix? {
        val newest = last ?: return null
        if (now - newest.time > maxAgeMs) return null
        val still = window.all { Geo.distance(it.lat, it.lon, newest.lat, newest.lon) <= maxOf(20.0, newest.accuracy.toDouble()) }
        if (!still || window.size == 1) return newest
        var w = 0.0; var lat = 0.0; var lon = 0.0
        window.forEach {
            val wi = 1.0 / (it.accuracy.coerceAtLeast(1f).toDouble().let { a -> a * a })
            w += wi; lat += it.lat * wi; lon += it.lon * wi
        }
        return Fix(lat / w, lon / w, window.minOf { it.accuracy }, newest.time)
    }

    fun clear() = window.clear()
}
