package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.HelpRequestAdded
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.HouseCreated
import org.disasterrelieveassistant.core.event.HouseSafetySet
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MarkerRemoved
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonInit
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.TaskTriaged
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class ProjectionTest {
    private val admin = Identity.generate()
    private val r1 = Identity.generate()
    private val r2 = Identity.generate()
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()

    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }

    private fun scenario() {
        emit(admin, CommunityCreated("c1", "Gemeenschap Stadje", "Admin"))
        emit(admin, MemberAdded(r1.id, "Jan"))
        emit(r1, MemberAdded(r2.id, "Kees"))
        emit(r1, HouseCreated("h1", 52.0, 5.0, "Kerkstraat 1", 3, listOf(PersonInit("p1", "Piet Jansen"), PersonInit("p2", "Ria Jansen"))))
        emit(r2, HouseSafetySet("h1", Safety.UNSAFE))
        emit(r1, HouseSafetySet("h1", Safety.SAFE))
        emit(r2, PersonHealthSet("p1", Health.SERIOUSLY_INJURED))
        emit(r2, HelpRequestAdded("q1", "h1", "Water nodig voor 3 personen"))
        emit(admin, TaskTriaged("help:q1", 2, 3))
        emit(r1, TaskJoined("help:q1"))
        emit(r2, TaskJoined("help:q1"))
        emit(r1, MarkerAdded("m1", "bridge_collapsed", "Brug Molenweg", "", 52.1, 5.1))
        emit(r2, MarkerRemoved("m1")) // geen auteur, geen beheerder: genegeerd
        emit(r2, MarkerAdded("m2", "fire", "Brand", "", 52.1, 5.1))
    }

    @Test
    fun `willekeurige volgorde geeft dezelfde toestand`() {
        scenario()
        val reference = Projector.project(events)
        val rnd = Random(42)
        repeat(200) {
            assertEquals(reference, Projector.project(events.shuffled(rnd)))
        }
    }

    @Test
    fun `last writer wins op hlc`() {
        scenario()
        val s = Projector.project(events)
        assertEquals(Safety.SAFE, s.houses["h1"]!!.safety)
        assertEquals(Health.SERIOUSLY_INJURED, s.houses["h1"]!!.persons.first { it.id == "p1" }.health)
    }

    @Test
    fun `aanmeldingen als verzameling en afgeleide takenstatus`() {
        scenario()
        val s = Projector.project(events)
        val t = s.tasks["help:q1"]!!
        assertEquals(TaskStatus.IN_PROGRESS, t.status)
        assertEquals(listOf(r1.id, r2.id), t.helpers)
        assertEquals(TaskStatus.NEW, s.tasks["status:h1"]!!.status)
    }

    @Test
    fun `alleen auteur of beheerder verwijdert markering`() {
        scenario()
        val s = Projector.project(events)
        assertEquals(setOf("m1", "m2"), s.markers.keys)
        emit(r1, MarkerRemoved("m1"))
        emit(admin, MarkerRemoved("m2"))
        assertEquals(emptySet<String>(), Projector.project(events).markers.keys)
    }

    @Test
    fun `events van niet-leden worden genegeerd`() {
        scenario()
        val stranger = Identity.generate()
        emit(stranger, MarkerAdded("mx", "fire", "Nep", "", 0.0, 0.0))
        emit(stranger, HouseSafetySet("h1", Safety.EVACUATED))
        val s = Projector.project(events)
        assertEquals(null, s.markers["mx"])
        assertEquals(Safety.SAFE, s.houses["h1"]!!.safety)
    }
}
