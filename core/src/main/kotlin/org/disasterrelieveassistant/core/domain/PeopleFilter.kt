package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.WhereaboutsKind

/**
 * Filter op het overzicht Mensen en de kaart (spec people "Filteren op mensen"). Alle ingevulde onderdelen moeten
 * kloppen; een leeg filter laat iedereen door.
 */
data class PeopleFilter(
    /** Snelfilter: gezondheid of open behoeften vragen aandacht. */
    val care: Boolean = false,
    /** Snelfilter: gezondheid of verblijf onbekend. */
    val unknown: Boolean = false,
    val contact: ContactFilter? = null,
    val contactHours: Int = 12,
    val health: Health? = null,
    val whereabouts: WhereaboutsKind? = null,
    /** Specifieke opvangplek (bij [whereabouts] MARKER). */
    val markerId: String? = null,
    val need: NeedCategory? = null,
    /** Groepnummer, of [Person.NO_GROUP] voor "Zonder groep". */
    val group: Int? = null,
    val vulnerable: Boolean = false,
    /** Alleen personen die hulpverlener zijn (gekoppeld aan een lid). */
    val helper: Boolean = false,
) {
    enum class ContactFilter { NEVER, STALE }

    val active get() = this != PeopleFilter()

    fun matches(p: Person, now: Long): Boolean {
        if (care && p.severity < Severity.WARNING) return false
        if (unknown && p.health != Health.UNKNOWN && p.whereabouts.kind != WhereaboutsKind.UNKNOWN) return false
        when (contact) {
            ContactFilter.NEVER -> if (p.lastContact != null) return false
            ContactFilter.STALE -> p.lastContact?.let { if (now - it.at.wall <= contactHours * 3_600_000L) return false }
            null -> Unit
        }
        if (health != null && p.health != health) return false
        if (whereabouts != null && p.whereabouts.kind != whereabouts) return false
        if (markerId != null && p.whereabouts.markerId != markerId) return false
        if (need != null && p.openNeeds.none { it.category == need }) return false
        if (group != null && p.group != group) return false
        if (vulnerable && p.vulnerabilities.isEmpty()) return false
        if (helper && !p.isHelper) return false
        return true
    }

    /** Adres op de kaart telt mee als minstens één bewoner of aanwezige voldoet. */
    fun matches(a: Address, people: Map<String, Person>, now: Long): Boolean =
        (a.residents + a.present).any { id -> people[id]?.let { matches(it, now) } == true }

    companion object {
        /** Grootste zorg bovenaan, daarna wie het langst geen contact had, dan op naam. */
        val ORDER: Comparator<Person> = compareByDescending<Person> { it.severity }
            .thenBy { it.lastContact?.at?.wall ?: Long.MIN_VALUE }
            .thenBy { it.familyName.lowercase() }
            .thenBy { it.givenName.lowercase() }
    }
}
