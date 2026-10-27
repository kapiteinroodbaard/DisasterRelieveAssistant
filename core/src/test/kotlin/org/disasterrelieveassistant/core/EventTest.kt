package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.InMemoryEventStore
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventTest {
    private val alice = Identity.generate()
    private val bob = Identity.generate()

    private fun marker(id: String = "m1") = MarkerAdded(id, "fire", "Brand", "", 52.0, 5.0)

    @Test
    fun `zelfde event heeft op twee toestellen dezelfde id`() {
        val e = Event.create(alice, Hlc(1000, 0), marker())
        // Toestel B ontvangt de geserialiseerde vorm en rekent de id opnieuw uit.
        val json = kotlinx.serialization.json.Json.encodeToString(Event.serializer(), e)
        val received = kotlinx.serialization.json.Json.decodeFromString(Event.serializer(), json)
        assertEquals(e.id, received.id)
        assertTrue(received.isAuthentic())
    }

    @Test
    fun `gewijzigde payload wordt verworpen`() {
        val e = Event.create(alice, Hlc(1000, 0), marker())
        val tampered = e.copy(body = e.body.replace("Brand", "Geen brand"))
        assertFalse(tampered.isAuthentic())
        // Ook met een herberekende id klopt de handtekening niet meer.
        val bytes = tampered.signedBytes()
        val reId = tampered.copy(id = org.disasterrelieveassistant.core.crypto.Crypto.sha256Hex(bytes))
        assertFalse(reId.isAuthentic())
    }

    @Test
    fun `verkeerde auteur wordt verworpen`() {
        val e = Event.create(alice, Hlc(1000, 0), marker())
        assertFalse(e.copy(author = bob.id).isAuthentic())
    }

    @Test
    fun `store is idempotent en weigert vervalste events`() {
        val store = InMemoryEventStore()
        val e = Event.create(alice, Hlc(1000, 0), marker())
        assertTrue(store.add(e))
        assertFalse(store.add(e))
        assertFalse(store.add(e.copy(author = bob.id)))
        assertEquals(1, store.count())
    }

    @Test
    fun `hlc is monotoon ook als de klok terugspringt`() {
        var now = 10_000L
        val clock = HlcClock({ now })
        val a = clock.tick()
        now = 5_000L
        val b = clock.tick()
        val c = clock.tick()
        assertTrue(a < b && b < c)
    }

    @Test
    fun `hlc volgt een peer die voorloopt en negeert absurde toekomst`() {
        var now = 10_000L
        val clock = HlcClock({ now }, maxDriftMs = 60_000)
        clock.observe(Hlc(50_000, 3))
        val t = clock.tick()
        assertTrue(t > Hlc(50_000, 3))
        clock.observe(Hlc(10_000_000, 0)) // klok van peer staat jaren verkeerd
        assertTrue(clock.tick().wall < 1_000_000)
    }
}
