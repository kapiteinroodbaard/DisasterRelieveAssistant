package org.disasterrelieveassistant.data

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonContact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uitgesteld vastleggen en ongedaan maken (ux-stress-simplification D2). */
class PendingEventsTest {
    private val admin = Identity.generate()
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val stored = ArrayList<Event>()
    private val pending = PendingEvents()
    private fun event(body: EventBody) = Event.create(admin, clock.tick(), body)
    private fun state() = Projector.project(stored + pending.all())

    init {
        stored += event(CommunityCreated("c", "C", "Admin"))
        stored += event(PersonAdded("piet", "Piet", "Jansen", 1))
    }

    @Test
    fun `pending telt mee en vastleggen verandert niets aan de toestand`() {
        val id = pending.add(listOf(event(PersonContact("piet", ContactKind.SEEN))))
        val withPending = state()
        assertNotNull(withPending.people["piet"]!!.lastContact)
        stored += pending.take(id)!!
        assertEquals(withPending.people["piet"]!!.lastContact, state().people["piet"]!!.lastContact)
        assertTrue(pending.all().isEmpty())
    }

    @Test
    fun `annuleren zet de toestand terug en er wordt niets opgeslagen`() {
        val before = state().people["piet"]!!.lastContact
        val id = pending.add(listOf(event(PersonContact("piet", ContactKind.SEEN))))
        assertTrue(pending.cancel(id))
        assertEquals(before, state().people["piet"]!!.lastContact)
        assertNull(pending.take(id))
        assertEquals(2, stored.size)
    }

    @Test
    fun `alles vastleggen bij naar de achtergrond gaan`() {
        pending.add(listOf(event(PersonContact("piet", ContactKind.SEEN))))
        pending.add(listOf(event(PersonContact("piet", ContactKind.CALLED))))
        stored += pending.takeAll()
        assertEquals(4, stored.size)
        assertTrue(pending.all().isEmpty())
    }
}
