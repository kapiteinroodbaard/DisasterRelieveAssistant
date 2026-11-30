package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.domain.StatusRequest
import org.disasterrelieveassistant.core.domain.TaskKind
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.AssignmentResolved
import org.disasterrelieveassistant.core.event.BBox
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MapPackagePublished
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.StatusRequestReceived
import org.disasterrelieveassistant.core.event.StatusRequested
import org.disasterrelieveassistant.core.event.TaskAssigned
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.event.TaskCreated
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.TaskLeft
import org.disasterrelieveassistant.core.event.TaskReopened
import org.disasterrelieveassistant.core.event.TaskLimitSet
import org.disasterrelieveassistant.core.domain.DEFAULT_TASK_LIMIT
import org.disasterrelieveassistant.core.event.TaskTriaged
import org.disasterrelieveassistant.core.event.TaskUnassigned
import org.disasterrelieveassistant.core.event.TaskUpdatePosted
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskCoordinationTest {
    private val admin = Identity.generate()
    private val r = List(5) { Identity.generate() }
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()
    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }
    private fun state() = Projector.project(events)

    init {
        emit(admin, CommunityCreated("c", "C", "A"))
        r.forEachIndexed { i, id -> emit(admin, MemberAdded(id.id, "R$i")) }
    }

    @Test
    fun `levenscyclus nieuw open in uitvoering afgerond`() {
        emit(admin, TaskCreated("t", "Water halen", ""))
        assertEquals(TaskStatus.NEW, state().tasks["t"]!!.status)
        assertEquals(TaskKind.COMMUNITY, state().tasks["t"]!!.kind)
        emit(admin, TaskTriaged("t", 2, 3))
        assertEquals(TaskStatus.OPEN, state().tasks["t"]!!.status)
        emit(r[0], TaskJoined("t"))
        assertEquals(TaskStatus.IN_PROGRESS, state().tasks["t"]!!.status)
        emit(r[0], TaskLeft("t"))
        assertEquals(TaskStatus.OPEN, state().tasks["t"]!!.status)
        emit(r[1], TaskJoined("t"))
        emit(r[1], TaskCompleted("t", "klaar"))
        assertEquals(TaskStatus.DONE, state().tasks["t"]!!.status)
        assertTrue(state().activeTasksOf(r[1].id).isEmpty())
    }

    @Test
    fun `coordinator heropent en wijzigt een afgeronde taak`() {
        emit(admin, TaskCreated("t", "Water", ""))
        emit(admin, TaskTriaged("t", 2, 1))
        emit(r[0], TaskJoined("t"))
        emit(r[0], TaskCompleted("t", "klaar"))
        emit(r[1], TaskReopened("t"))
        assertEquals(TaskStatus.DONE, state().tasks["t"]!!.status)
        emit(admin, TaskTriaged("t", 1, 2))
        assertEquals(1, state().tasks["t"]!!.priority)
        emit(admin, TaskReopened("t"))
        val t = state().tasks["t"]!!
        assertEquals(TaskStatus.IN_PROGRESS, t.status)
        assertEquals(null, t.completedAt)
        assertTrue(r[0].id in t.helpers)
        emit(r[0], TaskCompleted("t"))
        assertEquals(TaskStatus.DONE, state().tasks["t"]!!.status)
    }

    @Test
    fun `coordinator haalt hulpverleners van een taak`() {
        emit(admin, TaskCreated("t", "Water", ""))
        emit(admin, TaskTriaged("t", 2, 3))
        emit(admin, TaskAssigned("t", r[0].id))
        emit(admin, TaskAssigned("t", admin.id))
        emit(r[1], TaskUnassigned("t", r[0].id))
        assertTrue(r[0].id in state().tasks["t"]!!.helpers)
        emit(admin, TaskUnassigned("t", r[0].id))
        emit(admin, TaskUnassigned("t", admin.id))
        val t = state().tasks["t"]!!
        assertTrue(t.helpers.isEmpty())
        assertEquals(TaskStatus.OPEN, t.status)
    }

    @Test
    fun `alleen beheerder maakt communitytaak en prioriteert`() {
        emit(r[0], TaskCreated("x", "Nep", ""))
        assertFalse("x" in state().tasks)
        emit(admin, TaskCreated("t", "Echt", ""))
        emit(r[0], TaskTriaged("t", 1, 9))
        assertEquals(null, state().tasks["t"]!!.priority)
    }

    @Test
    fun `overboeking na samenvoegen van twee partities`() {
        emit(admin, TaskCreated("t", "Graven", ""))
        emit(admin, TaskTriaged("t", 1, 3))
        val base = ArrayList(events)
        // Partitie A en B melden los van elkaar aan.
        val a = listOf(Event.create(r[0], clock.tick(), TaskJoined("t")), Event.create(r[1], clock.tick(), TaskJoined("t")))
        val b = listOf(Event.create(r[2], clock.tick(), TaskJoined("t")), Event.create(r[3], clock.tick(), TaskJoined("t")))
        assertFalse(Projector.project(base + a).tasks["t"]!!.isOverbooked)
        val merged = Projector.project(base + a + b).tasks["t"]!!
        assertEquals(4, merged.helpers.size)
        assertTrue(merged.isOverbooked)
    }

    @Test
    fun `toewijzing boven wip-limiet vraagt om keuze`() {
        listOf("t1", "t2", "t3").forEach { emit(admin, TaskCreated(it, it, "")); emit(admin, TaskTriaged(it, 3, 2)) }
        emit(r[0], TaskJoined("t1")); emit(r[0], TaskJoined("t2"))
        emit(admin, TaskAssigned("t3", r[0].id))
        var s = state()
        assertEquals(3, s.activeTasksOf(r[0].id).size)
        assertEquals(listOf("t3"), s.pendingAssignmentsOf(r[0].id).map { it.id })
        // Teruggeven van t1 en de toewijzing afhandelen.
        emit(r[0], TaskLeft("t1")); emit(r[0], AssignmentResolved("t3", "t1"))
        s = state()
        assertEquals(setOf("t2", "t3"), s.activeTasksOf(r[0].id).map { it.id }.toSet())
        assertTrue(s.pendingAssignmentsOf(r[0].id).isEmpty())
        // Toewijzing onder de limiet vraagt niets.
        emit(admin, TaskAssigned("t1", r[1].id))
        assertTrue(state().pendingAssignmentsOf(r[1].id).isEmpty())
    }

    @Test
    fun `takenlimiet alleen door beheerder, begrensd en gebruikt bij toewijzing`() {
        assertEquals(DEFAULT_TASK_LIMIT, state().settings.taskLimit)
        emit(r[0], TaskLimitSet(5))
        assertEquals(2, state().settings.taskLimit)
        emit(admin, TaskLimitSet(3))
        assertEquals(3, state().settings.taskLimit)
        assertTrue(state().activity.any { it.text == "zette de takenlimiet op 3" })
        emit(admin, TaskLimitSet(0))
        assertEquals(1, state().settings.taskLimit)
        emit(admin, TaskLimitSet(11))
        assertEquals(10, state().settings.taskLimit)
        emit(admin, TaskLimitSet(3))
        listOf("t1", "t2", "t3", "t4").forEach { emit(admin, TaskCreated(it, it, "")); emit(admin, TaskTriaged(it, 3, 2)) }
        emit(r[0], TaskJoined("t1")); emit(r[0], TaskJoined("t2"))
        emit(admin, TaskAssigned("t3", r[0].id))
        assertTrue(state().pendingAssignmentsOf(r[0].id).isEmpty()) // 2 < 3
        emit(admin, TaskAssigned("t4", r[0].id))
        assertEquals(listOf("t4"), state().pendingAssignmentsOf(r[0].id).map { it.id }) // 3 >= 3
        val e = Event.create(admin, clock.tick(), TaskLimitSet(4))
        assertEquals("task_limit_set", e.type)
        assertEquals(TaskLimitSet(4), e.decode())
    }

    @Test
    fun `open sinds volgt triage en laatste afmelding`() {
        emit(admin, TaskCreated("t", "Water halen", ""))
        assertEquals(null, state().tasks["t"]!!.openSince)
        val triage = emit(admin, TaskTriaged("t", 2, 2))
        assertEquals(triage.hlc, state().tasks["t"]!!.openSince)
        emit(r[0], TaskJoined("t")); emit(r[1], TaskJoined("t"))
        emit(admin, TaskTriaged("t", 1, 2))
        assertEquals(triage.hlc, state().tasks["t"]!!.openSince)
        emit(r[0], TaskLeft("t"))
        assertEquals(triage.hlc, state().tasks["t"]!!.openSince)
        val last = emit(r[1], TaskLeft("t"))
        assertEquals(last.hlc, state().tasks["t"]!!.openSince)
        assertEquals("Nog beoordelen", org.disasterrelieveassistant.core.domain.Labels.taskStatus(TaskStatus.NEW))
    }

    @Test
    fun `statusupdate-verzoek wordt ontvangen en beantwoord`() {
        emit(admin, TaskCreated("t", "Graven", "")); emit(admin, TaskTriaged("t", 1, 3))
        emit(r[0], TaskJoined("t")); emit(r[1], TaskJoined("t"))
        emit(admin, StatusRequested("t", "q"))
        var req = state().tasks["t"]!!.statusRequests.single()
        assertEquals(StatusRequest.Delivery.NOT_RECEIVED, req.deliveryOf(r[0].id))
        emit(r[0], StatusRequestReceived("q"))
        emit(r[1], StatusRequestReceived("q"))
        emit(r[1], TaskUpdatePosted("t", "u1", "We zijn halverwege, water nodig"))
        req = state().tasks["t"]!!.statusRequests.single()
        assertEquals(StatusRequest.Delivery.RECEIVED, req.deliveryOf(r[0].id))
        assertEquals(StatusRequest.Delivery.ANSWERED, req.deliveryOf(r[1].id))
        // Updates van niet-aangemelden worden genegeerd.
        emit(r[4], TaskUpdatePosted("t", "u2", "spam"))
        assertEquals(listOf("u1"), state().tasks["t"]!!.updates.map { it.id })
    }

    @Test
    fun `nieuwste kaartpakket van hetzelfde gebied wint`() {
        val blob = BlobRef("h", 1, listOf("c"))
        fun pkg(id: String, at: Long, box: BBox) = MapPackagePublished(id, id, box, at, blob, null, null, "test")
        emit(admin, pkg("oud", 1, BBox(52.0, 4.8, 52.1, 4.9)))
        emit(r[0], pkg("nieuw", 2, BBox(52.01, 4.81, 52.1, 4.9)))
        emit(r[1], pkg("elders", 3, BBox(51.0, 3.0, 51.1, 3.1)))
        assertEquals(setOf("nieuw", "elders"), state().activeMapPackages.map { it.id }.toSet())
    }

    @Test
    fun `bezige taak zonder nieuws wordt stil na een uur en een bericht van een hulpverlener telt als nieuws`() {
        val hour = 60 * 60_000L
        emit(admin, TaskCreated("t", "Water", ""))
        emit(admin, TaskTriaged("t", 2, 2))
        assertEquals(null, state().tasks["t"]!!.quietFor(now))
        emit(r[0], TaskJoined("t"))
        val joined = state().tasks["t"]!!.lastActivity!!
        assertFalse(state().tasks["t"]!!.isQuiet(now))
        now += hour
        assertTrue(state().tasks["t"]!!.isQuiet(now))
        // Een bericht van de coordinator is geen teken van leven van de hulpverlener.
        emit(admin, TaskUpdatePosted("t", "u1", "Hoe gaat het?"))
        assertEquals(joined, state().tasks["t"]!!.lastActivity)
        emit(r[0], TaskUpdatePosted("t", "u2", "Nog bezig"))
        assertFalse(state().tasks["t"]!!.isQuiet(now))
        now += hour
        emit(admin, TaskAssigned("t", r[1].id))
        assertFalse(state().tasks["t"]!!.isQuiet(now))
        emit(r[1], TaskCompleted("t"))
        assertEquals(null, state().tasks["t"]!!.quietFor(now + 5 * hour))
    }
}
