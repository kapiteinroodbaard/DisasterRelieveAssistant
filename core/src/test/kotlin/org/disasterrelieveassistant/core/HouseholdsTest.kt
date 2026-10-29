package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.DuplicateDetector
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.HelpOfferAdded
import org.disasterrelieveassistant.core.event.HelpRequestAdded
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.HouseCreated
import org.disasterrelieveassistant.core.event.HouseSafetySet
import org.disasterrelieveassistant.core.event.HousesMerged
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonInit
import org.disasterrelieveassistant.core.event.Safety
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseholdsTest {
    private val admin = Identity.generate()
    private val r1 = Identity.generate()
    private val r2 = Identity.generate()
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()
    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }

    init {
        emit(admin, CommunityCreated("c", "C", "A"))
        emit(admin, MemberAdded(r1.id, "Jan"))
        emit(admin, MemberAdded(r2.id, "Kees"))
    }

    @Test
    fun `namen in een veld`() {
        assertEquals(listOf("Piet Jansen", "Ria Jansen", "Tom Jansen"), NameParser.parse("Jansen: Piet, Ria, Tom"))
        assertEquals(listOf("Ali", "Fatima"), NameParser.parse("Ali, Fatima"))
        assertEquals(listOf("De Vries"), NameParser.parse("De Vries:"))
        assertEquals(emptyList<String>(), NameParser.parse("  "))
    }

    @Test
    fun `aparte velden voor voornaam en familienaam`() {
        assertEquals("Piet Jansen", NameParser.join(" Piet ", "Jansen"))
        assertEquals("De Vries", NameParser.join("", "De Vries"))
        assertEquals("Jan" to "van der Berg", NameParser.split("Jan van der Berg"))
        assertEquals("" to "De Vries", NameParser.split("De Vries"))
        assertEquals("Jansen", NameParser.householdFamily(listOf("Piet Jansen", "Ria Jansen", "Ali Yilmaz")))
    }

    @Test
    fun `familienaam uit volledige naam`() {
        assertEquals("Jansen", NameParser.familyName("Piet Jansen"))
        assertEquals("van der Berg", NameParser.familyName("Jan van der Berg"))
        assertEquals("De Vries", NameParser.familyName("De Vries"))
        assertEquals("Ali", NameParser.familyName("Ali"))
        assertEquals("", NameParser.familyName("  "))
    }

    @Test
    fun `statustaak heet naar de familie, anders naar het adres`() {
        emit(r1, HouseCreated("h1", 52.0, 5.0, "Dorpstraat 12", 3, listOf(PersonInit("p1", "Piet Jansen"), PersonInit("p2", "Ria Jansen"))))
        emit(r1, HouseCreated("h2", 52.1, 5.0, "Kerkstraat 1", 3, emptyList()))
        val s = Projector.project(events)
        assertEquals("Status opnemen: familie Jansen", s.tasks[Projector.statusTaskId("h1")]!!.title)
        assertEquals("Status opnemen: Kerkstraat 1", s.tasks[Projector.statusTaskId("h2")]!!.title)

        emit(r2, PersonAdded("h2", "p3", "Fatima el Amrani"))
        assertEquals("Status opnemen: familie el Amrani", Projector.project(events).tasks[Projector.statusTaskId("h2")]!!.title)
    }

    @Test
    fun `statusgeschiedenis met tijd en auteur`() {
        emit(r1, HouseCreated("h1", 52.0, 5.0, "Kerkstraat 1", 3, listOf(PersonInit("p1", "Piet Jansen"))))
        emit(r2, HouseSafetySet("h1", Safety.UNSAFE))
        emit(r1, PersonHealthSet("p1", Health.MISSING))
        val h = Projector.project(events).houses["h1"]!!
        assertEquals(3, h.history.size)
        assertEquals(r2.id, h.history[1].author)
        assertTrue(h.history[2].text.contains("Vermist"))
        assertEquals(r1.id, h.lastContact!!.by)
    }

    @Test
    fun `dubbele huizen gedetecteerd en samengevoegd met behoud van data`() {
        emit(r1, HouseCreated("h1", 52.00000, 5.00000, "Kerkstraat 1", 3, listOf(PersonInit("p1", "Piet Jansen"))))
        emit(r2, HouseCreated("h2", 52.00003, 5.00002, "Kerkstraat 1", 3, listOf(PersonInit("p2", "Ria Jansen"))))
        emit(r2, HouseCreated("h3", 52.00003, 5.00002, "Kerkstraat 1", 4, emptyList())) // andere groep
        emit(r2, HelpRequestAdded("q1", "h2", "Water nodig"))
        emit(r2, HelpOfferAdded("o1", "h2", "Onderdak voor 2 personen"))
        emit(r2, HouseSafetySet("h2", Safety.UNSAFE))
        val s = Projector.project(events)
        val dups = DuplicateDetector.candidates(s)
        assertEquals(listOf("h1" to "h2"), dups.map { it.first.id to it.second.id })

        emit(admin, HousesMerged("h1", "h2"))
        val merged = Projector.project(events)
        assertNull(merged.houses["h2"])
        val h = merged.houses["h1"]!!
        assertEquals(setOf("p1", "p2"), h.persons.map { it.id }.toSet())
        assertEquals(1, h.helpRequests.size)
        assertEquals(1, h.helpOffers.size)
        assertEquals(Safety.UNSAFE, h.safety)
        assertEquals("h1", merged.tasks["help:q1"]!!.houseId)
        assertNull("niet-opgepakte statustaak van het dubbel vervalt", merged.tasks["status:h2"])
        assertTrue(DuplicateDetector.candidates(merged).isEmpty())
        // Latere events op het samengevoegde huis komen bij het behouden huis terecht.
        emit(r1, HouseSafetySet("h2", Safety.SAFE))
        assertEquals(Safety.SAFE, Projector.project(events).houses["h1"]!!.safety)
    }

    @Test
    fun `hulpvraag wordt taak en hulpaanbod niet`() {
        emit(r1, HouseCreated("h1", 52.0, 5.0, "Kerkstraat 1", 3, emptyList()))
        emit(r1, HelpRequestAdded("q1", "h1", "Water nodig voor 3 personen"))
        emit(r1, HelpOfferAdded("o1", "h1", "Onderdak voor 2 personen, heeft aggregaat"))
        val s = Projector.project(events)
        assertEquals(setOf("status:h1", "help:q1"), s.tasks.keys)
        assertEquals("Onderdak voor 2 personen, heeft aggregaat", s.houses["h1"]!!.helpOffers.single().text)
    }
}
