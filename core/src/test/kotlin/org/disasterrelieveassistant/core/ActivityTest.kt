package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.ActivityCategory
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.AddressSafetySet
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MarkerRemoved
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.TaskAssigned
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.event.TaskCreated
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.TaskLeft
import org.disasterrelieveassistant.core.event.TaskTriaged
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityTest {
    private val admin = Identity.generate()
    private val jan = Identity.generate()
    private val pieter = Identity.generate()
    private val outsider = Identity.generate()
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()
    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }
    private fun state() = Projector.project(events)
    private fun lines() = state().let { s -> s.activity.map { "${s.memberName(it.author)} ${it.text}" } }

    init {
        emit(admin, CommunityCreated("c", "C", "Anna"))
        emit(admin, MemberAdded(jan.id, "Jan"))
        emit(admin, MemberAdded(pieter.id, "Pieter"))
    }

    @Test
    fun `taken en markeringen in het logboek`() {
        emit(admin, TaskCreated("a", "Water halen", ""))
        emit(admin, TaskTriaged("a", 1, 3))
        emit(pieter, TaskJoined("a"))
        emit(admin, TaskAssigned("a", jan.id))
        emit(jan, TaskLeft("a"))
        emit(pieter, TaskCompleted("a", "gelukt"))
        emit(jan, MarkerAdded("m", "fire", "", "", 50.0, 4.0))
        assertEquals(
            listOf(
                "Anna liet Jan toe als lid",
                "Anna liet Pieter toe als lid",
                "Anna maakte een nieuwe taak aan: Water halen",
                "Anna gaf prioriteit Hoog (max 3): Water halen",
                "Pieter nam taak op zich: Water halen",
                "Anna wees taak toe aan Jan: Water halen",
                "Jan meldde zich af voor: Water halen",
                "Pieter rondde taak af: Water halen — gelukt",
                "Jan plaatste een markering op de kaart: Brand",
            ),
            lines(),
        )
        val created = state().activity.first { it.text.startsWith("maakte") }
        assertEquals(ActivityCategory.TASK, created.category)
        assertEquals("a", created.taskId)
        assertEquals("m", state().activity.last().markerId)
        // Korte regels voor de geschiedenis van de taak, zonder titel; aanmaken toont het taakscherm zelf.
        assertEquals(
            listOf("gaf prioriteit Hoog (max 3)", "nam de taak op zich", "wees de taak toe aan Jan", "gaf de taak terug", "meldde de taak klaar: gelukt"),
            state().activity.filter { it.taskId == "a" }.mapNotNull { it.taskNote },
        )
    }

    @Test
    fun `geweigerde en dubbele wijzigingen komen er niet in`() {
        emit(jan, TaskCreated("x", "Mag niet", "")) // geen beheerder
        emit(outsider, MarkerAdded("o", "fire", "", "", 50.0, 4.0)) // geen lid
        emit(admin, TaskCreated("a", "Water halen", ""))
        emit(pieter, TaskJoined("a"))
        emit(pieter, TaskJoined("a")) // al aangemeld
        emit(jan, TaskLeft("a")) // was niet aangemeld
        emit(jan, MarkerAdded("m", "fire", "", "", 50.0, 4.0))
        emit(pieter, MarkerRemoved("m")) // niet de auteur, geen beheerder
        assertEquals(
            listOf(
                "Anna maakte een nieuwe taak aan: Water halen",
                "Pieter nam taak op zich: Water halen",
                "Jan plaatste een markering op de kaart: Brand",
            ),
            lines().drop(2),
        )
    }

    @Test
    fun `wijzigingen aan mensen en adressen, volgorde-onafhankelijk`() {
        emit(jan, PersonAdded("p", "Piet", "Jansen", 2, address = AddressRef("k", "Kerkstraat 1", 50.0, 4.0)))
        emit(jan, AddressSafetySet("k", Safety.UNSAFE))
        val a = state().activity.drop(2)
        assertEquals(listOf("Piet Jansen: toegevoegd (Groep 2, Kerkstraat 1)", "Kerkstraat 1: pand onveilig"), a.map { it.text })
        assertEquals(ActivityCategory.PEOPLE, a[0].category)
        assertEquals("p", a[0].personId)
        assertEquals("k", a[1].addressKey)
        assertEquals(state().activity, Projector.project(events.reversed()).activity)
    }
}
