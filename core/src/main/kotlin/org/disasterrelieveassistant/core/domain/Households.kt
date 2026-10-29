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

/** Namen van personen (spec people). */
object NameParser {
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

    /** Voornaam en familienaam uit een volledige naam: "Jan van der Berg" → ("Jan", "van der Berg"); één woord is de voornaam. */
    fun split(fullName: String): Pair<String, String> {
        val words = fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= 1) return (words.firstOrNull() ?: "") to ""
        val family = familyName(fullName)
        return words.dropLast(family.split(' ').size).joinToString(" ") to family
    }

    /**
     * Past [person] bij de getypte [query]? Elk woord van de zoekopdracht moet het begin van een woord in de naam zijn,
     * zonder op hoofdletters en accenten te letten ("jose jan" vindt "José Jansen").
     */
    fun matches(query: String, person: String): Boolean {
        val q = words(query)
        val p = words(person)
        return q.isNotEmpty() && q.all { w -> p.any { it.startsWith(w) } }
    }

    private fun words(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").split(Regex("[^\\p{L}\\p{N}']+")).filter { it.isNotEmpty() }

    /** Volledige naam uit aparte velden: ("Piet", "Jansen") → "Piet Jansen"; zonder voornaam alleen de familienaam. */
    fun join(given: String, family: String): String = listOf(given.trim(), family.trim()).filter { it.isNotEmpty() }.joinToString(" ")
}

/**
 * Sleutels van adressen (design D1). Een adres uit de offline adresindex krijgt een sleutel uit het genormaliseerde
 * adres, zodat toestellen met verschillende kaartpakketten op hetzelfde adres uitkomen; een geprikt adres krijgt een
 * willekeurige sleutel.
 */
object AddressKeys {
    fun fromIndex(street: String, number: String, postcode: String, city: String): String {
        val nr = compact(number)
        val pc = compact(postcode)
        val basis = if (pc.isNotEmpty()) "pc|$pc|$nr" else "st|${words(street)}|$nr|${words(city)}"
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(basis.toByteArray())
        return "adr:" + digest.take(10).joinToString("") { "%02x".format(it) }
    }

    fun pinned(): String = "pin:" + java.util.UUID.randomUUID()

    /** Kleine letters zonder spaties en streepjes: "1234 AB" → "1234ab", "4 - A" → "4a". */
    private fun compact(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** Kleine letters met enkele spaties; leestekens blijven staan ("kerkstr." is niet "kerkstraat"). */
    private fun words(s: String) = s.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
}
