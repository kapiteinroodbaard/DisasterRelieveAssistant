package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.AnnouncementPosted
import org.disasterrelieveassistant.core.event.AnnouncementReceived
import org.disasterrelieveassistant.core.event.AnnouncementWithdrawn
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.RoleChanged
import org.disasterrelieveassistant.core.event.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mededelingen van de coordinator aan de hele gemeenschap (spec announcements). */
class AnnouncementTest {
    private val admin = Identity.generate()
    private val jan = Identity.generate()
    private val kees = Identity.generate()
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()
    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }
    private fun state() = Projector.project(events)

    init {
        emit(admin, CommunityCreated("c", "C", "Admin"))
        emit(admin, MemberAdded(jan.id, "Jan"))
        emit(admin, MemberAdded(kees.id, "Kees"))
    }

    @Test
    fun `alleen een coordinator plaatst en trekt in, ontvangst wordt per lid bijgehouden`() {
        emit(jan, AnnouncementPosted("x", "Ik ben de baas"))
        assertTrue(state().announcements.isEmpty())

        emit(admin, AnnouncementPosted("a", "  Kerk open tot 23:00  "))
        var a = state().announcements.single()
        assertEquals("Kerk open tot 23:00", a.text)
        assertEquals(setOf(admin.id), a.received)
        assertTrue(a.isActive(now))

        emit(jan, AnnouncementReceived("a"))
        emit(jan, AnnouncementReceived("a"))
        assertEquals(setOf(admin.id, jan.id), state().announcements.single().received)

        emit(jan, AnnouncementWithdrawn("a"))
        assertTrue(state().announcements.single().isActive(now))
        emit(admin, RoleChanged(kees.id, Role.ADMIN))
        emit(kees, AnnouncementWithdrawn("a"))
        a = state().announcements.single()
        assertFalse(a.isActive(now))
        assertEquals(kees.id, a.withdrawnBy)
    }

    @Test
    fun `mededeling met einde verloopt vanzelf`() {
        emit(admin, AnnouncementPosted("a", "Morgen 08:00 verzamelen", validUntil = 50_000L))
        val a = state().announcements.single()
        assertTrue(a.isActive(49_999L))
        assertFalse(a.isActive(50_000L))
    }
}
