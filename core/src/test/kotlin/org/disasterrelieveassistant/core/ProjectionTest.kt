package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.NeedAdded
import org.disasterrelieveassistant.core.event.AddressSafetySet
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MarkerRemoved
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.PersonHealthSet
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

    private val home = AddressRef("adr:kerkstraat1", "Kerkstraat 1", 52.0, 5.0)

    private fun scenario() {
        emit(admin, CommunityCreated("c1", "Gemeenschap Stadje", "Admin"))
        emit(admin, MemberAdded(r1.id, "Jan"))
        emit(r1, MemberAdded(r2.id, "Kees"))
        emit(r1, PersonAdded("p1", "Piet", "Jansen", 3, address = home))
        emit(r1, PersonAdded("p2", "Ria", "Jansen", 3, address = home))
        emit(r2, AddressSafetySet(home.key, Safety.UNSAFE))
        emit(r1, AddressSafetySet(home.key, Safety.SAFE))
        emit(r2, PersonHealthSet("p1", Health.SERIOUSLY_INJURED))
        emit(r2, NeedAdded("q1", "p1", NeedCategory.WATER_FOOD, "Water nodig voor 3 personen"))
        emit(admin, TaskTriaged("need:q1", 2, 3))
        emit(r1, TaskJoined("need:q1"))
        emit(r2, TaskJoined("need:q1"))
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
        assertEquals(Safety.SAFE, s.addresses[home.key]!!.safety)
        assertEquals(Health.SERIOUSLY_INJURED, s.people["p1"]!!.health)
    }

    @Test
    fun `aanmeldingen als verzameling en afgeleide takenstatus`() {
        scenario()
        val s = Projector.project(events)
        val t = s.tasks["need:q1"]!!
        assertEquals(TaskStatus.IN_PROGRESS, t.status)
        assertEquals(listOf(r1.id, r2.id), t.helpers)
        assertEquals(TaskStatus.OPEN, s.tasks[Projector.statusTaskId(home.key)]!!.status)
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
        emit(stranger, AddressSafetySet(home.key, Safety.UNSAFE))
        val s = Projector.project(events)
        assertEquals(null, s.markers["mx"])
        assertEquals(Safety.SAFE, s.addresses[home.key]!!.safety)
    }
}
