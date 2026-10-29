package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.domain.TaskKind
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.DataCategory
import org.disasterrelieveassistant.core.event.DataCleared
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.NeedAdded
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.TaskCreated
import org.disasterrelieveassistant.core.event.TaskDescriptionSet
import org.disasterrelieveassistant.core.event.WeatherFetched
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Taakomschrijvingen en het wissen van data door de coordinator. */
class DataManagementTest {
    private val admin = Identity.generate()
    private val rescuer = Identity.generate()
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()
    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }
    private fun state() = Projector.project(events)

    init {
        emit(admin, CommunityCreated("c", "C", "A"))
        emit(admin, MemberAdded(rescuer.id, "R"))
    }

    private fun house(id: String) = emit(rescuer, PersonAdded("p$id", "Jan", "Jansen", 1, address = AddressRef(id, "Dorpsstraat 1", 52.0, 5.0)))

    @Test
    fun `statustaak krijgt een standaardomschrijving`() {
        house("h")
        val t = state().tasks[Projector.statusTaskId("h")]!!
        assertEquals(TaskKind.STATUS_CHECK, t.kind)
        assertEquals(Projector.STATUS_CHECK_DESCRIPTION, t.description)
    }

    @Test
    fun `coordinator zet omschrijving bij elk taaktype, hulpverlener niet`() {
        house("h")
        emit(rescuer, NeedAdded("r", "ph", NeedCategory.WATER_FOOD, "Water nodig"))
        emit(admin, TaskCreated("t", "Zandzakken", ""))
        val ids = listOf(Projector.statusTaskId("h"), Projector.needTaskId("r"), "t")
        ids.forEach { emit(admin, TaskDescriptionSet(it, "Notitie $it")) }
        emit(rescuer, TaskDescriptionSet("t", "door hulpverlener"))
        val s = state()
        ids.forEach { assertEquals("Notitie $it", s.tasks[it]!!.description) }
    }

    @Test
    fun `wissen raakt alleen gekozen categorieen en alleen eerdere data`() {
        house("h1")
        emit(rescuer, MarkerAdded("m1", "fire", "", "", 52.0, 5.0))
        emit(admin, TaskCreated("t1", "Oud", ""))
        emit(rescuer, WeatherFetched(52.0, 5.0, 1, emptyList(), emptyList(), emptyList(), false, "test"))
        emit(admin, DataCleared(listOf(DataCategory.PEOPLE, DataCategory.WEATHER)))
        house("h2")
        val s = state()
        assertEquals(setOf("ph2"), s.people.keys)
        assertEquals(setOf("h2"), s.addresses.keys)
        assertNull(s.tasks[Projector.statusTaskId("h1")])
        assertNotNull(s.tasks[Projector.statusTaskId("h2")])
        assertNotNull(s.tasks["t1"])
        assertNotNull(s.markers["m1"])
        assertNull(s.weather)
        assertNotNull(s.dataClearedAt)
    }

    @Test
    fun `alleen een beheerder kan wissen`() {
        house("h")
        emit(rescuer, DataCleared(listOf(DataCategory.PEOPLE, DataCategory.TASKS, DataCategory.MARKERS)))
        val s = state()
        assertEquals(1, s.people.size)
        assertNull(s.dataClearedAt)
    }

    @Test
    fun `taken wissen sluit ook openstaande behoeften, logboek wissen houdt de wismelding`() {
        house("h")
        emit(rescuer, NeedAdded("r", "ph", NeedCategory.WATER_FOOD, "Water nodig"))
        emit(admin, DataCleared(listOf(DataCategory.TASKS, DataCategory.ACTIVITY, "onbekend")))
        val s = state()
        assertTrue(s.tasks.isEmpty())
        assertTrue(s.people["ph"]!!.openNeeds.isEmpty())
        assertEquals(1, s.activity.size)
        assertTrue(s.activity.single().text.startsWith("wiste data"))
    }
}
