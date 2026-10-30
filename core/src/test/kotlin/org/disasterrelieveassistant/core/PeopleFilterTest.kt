package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.PeopleFilter
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.PeopleFilter.ContactFilter
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.NeedAdded
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonWhereaboutsSet
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** Filters en sortering van het overzicht Mensen (spec people). */
class PeopleFilterTest {
    private val admin = Identity.generate()
    private val hour = 3_600_000L
    private var now = 100 * hour
    private val clock = HlcClock({ now })
    private val events = ArrayList<Event>()
    private fun emit(body: EventBody) = Event.create(admin, clock.tick(), body).also { events += it }
    private val home = AddressRef("k", "Kerkstraat 4", 52.0, 5.0)

    init {
        emit(CommunityCreated("c", "C", "A"))
        emit(PersonAdded("piet", "Piet", "Jansen", 3, address = home))
        emit(PersonAdded("ria", "Ria", "Jansen", 3, listOf("insuline"), home))
        emit(PersonAdded("tom", "Tom", "de Vries", 5))
        emit(PersonAdded("ali", "Ali", "Yilmaz", 3))
        emit(MarkerAdded("hal", "shelter", "Sporthal", "", 52.2, 5.2))
        emit(PersonHealthSet("piet", Health.SERIOUSLY_INJURED)) // contact op t=100u
        now = 110 * hour
        emit(PersonContact("ali", ContactKind.CALLED)) // contact op t=110u
        emit(PersonHealthSet("ali", Health.HEALTHY))
        emit(PersonWhereaboutsSet("ria", WhereaboutsKind.MARKER, markerId = "hal", via = true)) // contact op t=110u
        emit(NeedAdded("n", "ria", NeedCategory.MEDICATION, "insuline bijna op"))
        now = 115 * hour
    }

    private fun names(f: PeopleFilter): List<String> {
        val s = Projector.project(events)
        return s.people.values.filter { f.matches(it, now) }.sortedWith(PeopleFilter.ORDER).map { it.givenName }
    }

    @Test
    fun `zonder filter iedereen, grootste zorg bovenaan`() {
        assertEquals(listOf("Piet", "Ria", "Tom", "Ali"), names(PeopleFilter()))
    }

    @Test
    fun `wie heeft niemand gesproken`() {
        assertEquals(listOf("Piet"), names(PeopleFilter(group = 3, contact = ContactFilter.STALE, contactHours = 12)))
        assertEquals(listOf("Tom"), names(PeopleFilter(contact = ContactFilter.NEVER)))
        assertEquals(listOf("Piet", "Ria", "Tom", "Ali"), names(PeopleFilter(contact = ContactFilter.STALE, contactHours = 1)))
    }

    @Test
    fun `wie heeft nog geen groep`() {
        emit(PersonAdded("anna", "Anna", "de Vries", Person.NO_GROUP))
        emit(PersonAdded("kees", "Kees", "Bakker", Person.NO_GROUP))
        assertEquals(listOf("Kees", "Anna"), names(PeopleFilter(group = Person.NO_GROUP)))
        assertEquals(listOf("Tom"), names(PeopleFilter(group = 5)))
    }

    @Test
    fun `filters op verblijf, behoefte, kwetsbaarheid en snelfilters`() {
        assertEquals(listOf("Ria"), names(PeopleFilter(whereabouts = WhereaboutsKind.MARKER, markerId = "hal")))
        assertEquals(listOf("Ria"), names(PeopleFilter(need = NeedCategory.MEDICATION)))
        assertEquals(listOf("Ria"), names(PeopleFilter(vulnerable = true)))
        assertEquals(listOf("Piet", "Ria"), names(PeopleFilter(care = true)))
        assertEquals(listOf("Piet", "Ria", "Tom", "Ali"), names(PeopleFilter(unknown = true)))
        assertEquals(listOf("Ali"), names(PeopleFilter(unknown = true, health = Health.HEALTHY)))
        assertEquals(listOf("Ali"), names(PeopleFilter(health = Health.HEALTHY)))
    }

    @Test
    fun `filter op hulpverleners`() {
        assertEquals(emptyList<String>(), names(PeopleFilter(helper = true)))
        emit(MemberPersonLinked(admin.id, "tom"))
        assertEquals(listOf("Tom"), names(PeopleFilter(helper = true)))
    }

    @Test
    fun `adres voldoet als een bewoner voldoet`() {
        val s = Projector.project(events)
        val a = s.addresses.getValue("k")
        assertEquals(true, PeopleFilter(need = NeedCategory.MEDICATION).matches(a, s.people, now))
        assertEquals(false, PeopleFilter(group = 5).matches(a, s.people, now))
    }
}
