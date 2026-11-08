package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.AddressRef

/** Adres uit de offline adresindex (OSM-tags), zoals het invoerformulier en de contactimport het gebruiken. */
data class IndexAddress(val street: String, val number: String, val postcode: String, val city: String, val lat: Double, val lon: Double) {
    val label: String get() = listOf("$street $number".trim(), city).filter { it.isNotBlank() }.joinToString(", ")

    /** Verwijzing met de sleutel uit [AddressKeys.fromIndex] (design D1); handmatig kiezen en importeren gebruiken dit allebei. */
    fun toRef() = AddressRef(AddressKeys.fromIndex(street, number, postcode, city), label, lat, lon)
}

/**
 * Mensen importeren uit contacten (spec people "Adres van een geïmporteerd contact", "Herhaald importeren"):
 * het thuisadres parseren, de treffers uit de adresindex beoordelen en dubbele personen herkennen (design D3, D4).
 */
object ContactImport {
    /** Thuisadres van een contact, uit elkaar gehaald: "Houtweg 122a, Assen" → ("Houtweg", "122a", "Assen"). */
    data class ParsedAddress(val street: String, val number: String, val city: String)

    enum class Status { FOUND, CHECK, NOT_FOUND, NO_ADDRESS }

    data class Match(val status: Status, val address: IndexAddress? = null)

    private val POSTCODE = Regex("^\\d{4}\\s?[A-Za-z]{2}\\b\\s*")
    private val SUFFIX = Regex("^([A-Za-z]{1,2}|-\\w{1,4})$")

    /**
     * "Straat Huisnummer, Plaats" met een optionele toevoeging ("122a", "122-1", "122 A"). Zonder komma wordt alles na
     * het huisnummer als plaats gezien; een postcode vóór de plaats wordt genegeerd. Geen huisnummer → null.
     */
    fun parseAddress(text: String): ParsedAddress? {
        val segments = text.split(',').map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }
        if (segments.isEmpty()) return null
        val tokens = segments.first().split(' ')
        val at = tokens.indexOfFirst { it.first().isDigit() }
        if (at <= 0) return null
        val street = tokens.take(at).joinToString(" ")
        var number = tokens[at]
        var rest = tokens.drop(at + 1)
        if (number.all(Char::isDigit) && rest.isNotEmpty() && SUFFIX.matches(rest.first())) {
            number += if (rest.first().startsWith("-")) rest.first() else " " + rest.first()
            rest = rest.drop(1)
        }
        val city = (if (segments.size > 1) segments.last() else rest.joinToString(" ")).replace(POSTCODE, "").trim()
        return ParsedAddress(street, number, city)
    }

    /**
     * Beoordeelt de kandidaten uit de adresindex (design D3): alleen gelijke straat en huisnummer tellen; precies één
     * met gelijke plaats is gevonden, één met een andere plaats moet gecontroleerd worden, anders niet gevonden.
     */
    fun classify(address: ParsedAddress, candidates: List<IndexAddress>): Match {
        val same = candidates
            .filter { compact(it.street) == compact(address.street) && compact(it.number) == compact(address.number) }
            .distinctBy { it.toRef().key }
        val sameCity = same.filter { address.city.isNotBlank() && compact(it.city) == compact(address.city) }
        return when {
            sameCity.size == 1 -> Match(Status.FOUND, sameCity.single())
            same.size == 1 -> Match(Status.CHECK, same.single())
            else -> Match(Status.NOT_FOUND)
        }
    }

    /** Sleutel van een contactadres in de onthoudtabel (design D5): zonder hoofdletters, accenten en leestekens. */
    fun addressTextKey(text: String) = words(text).joinToString(" ")

    /** Naam en adres samen; gelijk betekent "staat al in Mensen" (design D4). */
    fun personKey(givenName: String, familyName: String, addressKey: String) =
        words(givenName).joinToString(" ") + "|" + words(familyName).joinToString(" ") + "|" + addressKey

    /** Alle personen met een woonadres in de gemeenschap als [personKey]. */
    fun existingKeys(state: CommunityState): Set<String> =
        state.people.values.mapNotNull { p -> p.address?.let { personKey(p.givenName, p.familyName, it.key) } }.toSet()

    /**
     * Sorteersleutel van een contact (change contact-import-selection, design D2): achternaam, dan voornaam, zonder
     * hoofdletters en accenten. Zonder achternaam telt de voornaam als eerste sleutel, zodat "Piet" bij de P staat.
     */
    fun sortKey(givenName: String, familyName: String): String {
        val given = words(givenName).joinToString(" ")
        val family = words(familyName).joinToString(" ")
        return if (family.isEmpty()) "$given|" else "$family|$given"
    }

    /** Naam zoals de controlelijst hem toont: "Jansen, Piet"; zonder achternaam of voornaam alleen het ingevulde deel. */
    fun displayName(givenName: String, familyName: String): String =
        listOf(familyName.trim(), givenName.trim()).filter { it.isNotEmpty() }.joinToString(", ")

    /** Zoekopdracht op naam: elk woord moet het begin van een woord in voor- of achternaam zijn, in willekeurige volgorde. */
    fun matchesQuery(givenName: String, familyName: String, query: String): Boolean {
        val terms = words(query)
        if (terms.isEmpty()) return true
        val name = words("$givenName $familyName")
        return terms.all { t -> name.any { it.startsWith(t) } }
    }

    private fun normalize(s: String) =
        java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    /** Alleen letters en cijfers: "Van Speijk-straat" → "vanspeijkstraat", "122 A" → "122a". */
    private fun compact(s: String) = normalize(s).filter { it.isLetterOrDigit() }

    private fun words(s: String) = normalize(s).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
}
