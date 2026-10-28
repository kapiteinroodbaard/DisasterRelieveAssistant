package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.CommunityLocationSet
import org.disasterrelieveassistant.core.event.CommunitySettings
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.MemberRevoked
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.RoleChanged
import org.disasterrelieveassistant.core.location.InMemoryLocationStore
import org.disasterrelieveassistant.core.location.LocationRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MembershipTest {
    private val founder = Identity.generate()
    private val jan = Identity.generate()
    private val kees = Identity.generate()
    private val bram = Identity.generate()
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()
    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }
    private fun state() = Projector.project(events)

    @Test
    fun `uitnodigingsketen via elk lid`() {
        emit(founder, CommunityCreated("c", "C", "Oprichter"))
        emit(founder, MemberAdded(jan.id, "Jan"))
        emit(jan, MemberAdded(kees.id, "Kees"))
        emit(kees, MemberAdded(bram.id, "Bram"))
        val s = state()
        assertEquals(Role.ADMIN, s.members[founder.id]!!.role)
        assertEquals(Role.RESCUER, s.members[bram.id]!!.role)
        assertEquals(kees.id, s.members[bram.id]!!.invitedBy)
        assertTrue(s.isMember(bram.id))
    }

    @Test
    fun `toelating door een niet-lid is ongeldig`() {
        emit(founder, CommunityCreated("c", "C", "Oprichter"))
        val stranger = Identity.generate()
        emit(stranger, MemberAdded(kees.id, "Kees"))
        assertFalse(state().isMember(kees.id))
    }

    @Test
    fun `vervalste toelating wordt niet geaccepteerd door de store`() {
        emit(founder, CommunityCreated("c", "C", "Oprichter"))
        val real = emit(founder, MemberAdded(jan.id, "Jan"))
        val forged = real.copy(body = real.body.replace(jan.id, kees.id))
        assertFalse(forged.isAuthentic())
    }

    @Test
    fun `rolwijziging alleen door beheerder`() {
        emit(founder, CommunityCreated("c", "C", "Oprichter"))
        emit(founder, MemberAdded(jan.id, "Jan"))
        emit(founder, MemberAdded(kees.id, "Kees"))
        emit(jan, RoleChanged(kees.id, Role.ADMIN))
        assertEquals(Role.RESCUER, state().members[kees.id]!!.role)
        emit(founder, RoleChanged(jan.id, Role.ADMIN))
        emit(jan, RoleChanged(kees.id, Role.ADMIN))
        assertEquals(Role.ADMIN, state().members[kees.id]!!.role)
    }

    @Test
    fun `intrekken treft alleen de persoon zelf`() {
        emit(founder, CommunityCreated("c", "C", "Oprichter"))
        emit(founder, MemberAdded(jan.id, "Jan"))
        emit(jan, MemberAdded(kees.id, "Kees"))
        emit(jan, MarkerAdded("voor", "fire", "Voor intrekken", "", 52.0, 5.0))
        emit(jan, MemberRevoked(founder.id)) // geen beheerder: genegeerd
        emit(founder, MemberRevoked(jan.id))
        emit(jan, MarkerAdded("na", "fire", "Na intrekken", "", 52.0, 5.0))
        emit(jan, MemberAdded(bram.id, "Bram")) // nieuwe toelatingen van ingetrokken lid tellen niet
        emit(kees, MarkerAdded("kees", "fire", "Kees", "", 52.0, 5.0))
        val s = state()
        assertTrue(s.members[jan.id]!!.isRevoked)
        assertTrue(s.isMember(founder.id))
        assertTrue("genodigde blijft lid", s.isMember(kees.id))
        assertFalse(s.isMember(bram.id))
        assertTrue("eerdere wijziging blijft", "voor" in s.markers)
        assertNull(s.markers["na"])
        assertTrue("kees" in s.markers)
    }

    @Test
    fun `alleen nieuwste locatie per lid wordt bewaard`() {
        val store = InMemoryLocationStore()
        repeat(100) { i -> store.offer(LocationRecord.create(jan, 52.0 + i * 1e-4, 5.0, 5f, 1_000L + i)) }
        assertFalse(store.offer(LocationRecord.create(jan, 0.0, 0.0, 5f, 500L)))
        val forged = LocationRecord.create(jan, 1.0, 1.0, 5f, 9_999L).copy(lat = 2.0)
        assertFalse(store.offer(forged))
        assertEquals(1, store.all().size)
        assertEquals(1_099L, store.all().single().time)
    }

    @Test
    fun `alleen beheerders zetten de locatie van de gemeenschap`() {
        emit(founder, CommunityCreated("c", "C", "Oprichter"))
        emit(founder, MemberAdded(jan.id, "Jan"))
        emit(founder, CommunityLocationSet(52.08, 4.88, "Woerden", 3.0))
        emit(jan, CommunityLocationSet(10.0, 10.0, "Elders", 1.0))
        emit(founder, CommunitySettings("NL", "NL001", "Utrecht"))
        val s = state()
        assertEquals("Woerden", s.settings.location!!.label)
        assertEquals("NL001", s.settings.meteoAlarmRegion)
    }
}
