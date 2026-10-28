package org.disasterrelieveassistant.core.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    /** Afstand in meters (haversine). */
    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }
}

/**
 * Snel invoeren van bewoners in één veld (spec households "Huis toevoegen"):
 * "Jansen: Piet, Ria, Tom" → Piet Jansen, Ria Jansen, Tom Jansen. Zonder dubbelepunt is elke naam los.
 */
object NameParser {
    fun parse(input: String): List<String> {
        val text = input.trim()
        if (text.isEmpty()) return emptyList()
        val idx = text.indexOf(':')
        if (idx < 0) return text.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        val family = text.substring(0, idx).trim()
        val given = text.substring(idx + 1).split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (given.isEmpty()) return listOf(family).filter { it.isNotEmpty() }
        return given.map { if (family.isEmpty()) it else "$it $family" }
    }

    private val PREFIXES = setOf(
        "van", "de", "der", "den", "het", "'t", "te", "ter", "ten", "in", "op", "aan", "bij", "uit", "d'", "l'",
        "la", "le", "du", "da", "di", "del", "dos", "von", "zu", "vd", "v.d.", "el", "al",
    )

    /**
     * Familienaam uit een volledige naam: "Piet Jansen" → "Jansen", "Jan van der Berg" → "van der Berg",
     * "De Vries" (alleen familienaam ingevoerd) → "De Vries". Eén woord is de naam zelf.
     */
    fun familyName(fullName: String): String {
        val words = fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= 1) return words.firstOrNull() ?: ""
        val prefix = words.dropLast(1).indexOfFirst { it.lowercase() in PREFIXES }
        return if (prefix >= 0) words.drop(prefix).joinToString(" ") else words.last()
    }
}

/** Mogelijke dubbele huizen: zelfde velddienstgroep en binnen [maxMeters] van elkaar (spec households). */
object DuplicateDetector {
    const val DEFAULT_MAX_METERS = 8.0

    fun candidates(state: CommunityState, maxMeters: Double = DEFAULT_MAX_METERS): List<Pair<House, House>> {
        val houses = state.houses.values.sortedBy { it.createdAt }
        val out = ArrayList<Pair<House, House>>()
        for (i in houses.indices) for (j in i + 1 until houses.size) {
            val a = houses[i]; val b = houses[j]
            if (a.group == b.group && Geo.distance(a.lat, a.lon, b.lat, b.lon) <= maxMeters) out += a to b
        }
        return out
    }
}
