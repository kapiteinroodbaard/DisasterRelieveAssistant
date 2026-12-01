package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.BoxKeyPair
import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.crypto.toB64
import org.disasterrelieveassistant.core.domain.InternetKeys
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.InternetKeyGranted
import org.disasterrelieveassistant.core.event.InternetSharingSet
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.MemberBoxKey
import org.disasterrelieveassistant.core.event.MemberRevoked
import org.disasterrelieveassistant.core.event.RelaysSet
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InternetKeysTest {
    private val admin = Identity.generate()
    private val jan = Identity.generate()
    private val kees = Identity.generate()
    private val boxes = mapOf(admin.id to BoxKeyPair.generate(), jan.id to BoxKeyPair.generate(), kees.id to BoxKeyPair.generate())
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()
    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }
    private fun state() = Projector.project(events)
    private fun box(who: Identity) = emit(who, MemberBoxKey(boxes[who.id]!!.publicKey.toB64()))

    /** Wat de coordinator-telefoon automatisch doet. */
    private fun coordinatorStep(): InternetKeyGranted? =
        InternetKeys.next(state(), admin.id, boxes[admin.id]!!)?.also { emit(admin, it) }

    private fun setup() {
        emit(admin, CommunityCreated("c", "C", "Coordinator"))
        emit(admin, MemberAdded(jan.id, "Jan"))
        emit(admin, MemberAdded(kees.id, "Kees"))
        listOf(admin, jan, kees).forEach(::box)
        emit(admin, InternetSharingSet(true))
    }

    @Test
    fun `sealed box alleen te openen door de ontvanger`() {
        val a = BoxKeyPair.generate()
        val sealed = BoxKeyPair.seal(a.publicKey, "geheim".toByteArray())
        assertArrayEquals("geheim".toByteArray(), a.open(sealed))
        assertNull(BoxKeyPair.generate().open(sealed))
    }

    @Test
    fun `standaard uit, geen sleutels tot een coordinator het aanzet`() {
        emit(admin, CommunityCreated("c", "C", "Coordinator"))
        box(admin)
        assertFalse(state().internet.enabled)
        assertNull(coordinatorStep())
        emit(admin, InternetSharingSet(true))
        assertNotNull(coordinatorStep())
    }

    @Test
    fun `eerste sleutel voor alle leden en daarna niets meer te doen`() {
        setup()
        assertTrue(state().internet.needsRotation)
        val grant = coordinatorStep()!!
        assertEquals(setOf(admin.id, jan.id, kees.id), grant.keys.keys)
        val s = state()
        assertFalse(s.internet.needsRotation)
        val adminKey = InternetKeys.unlock(s, admin.id, boxes[admin.id]!!)[grant.epoch]
        assertArrayEquals(adminKey, InternetKeys.unlock(s, jan.id, boxes[jan.id]!!)[grant.epoch])
        assertNull(coordinatorStep())
    }

    @Test
    fun `toegang afnemen leidt tot nieuwe sleutel zonder dat lid`() {
        setup()
        val first = coordinatorStep()!!
        emit(admin, MemberRevoked(kees.id))
        assertTrue(state().internet.needsRotation)
        val second = coordinatorStep()!!
        assertEquals(setOf(admin.id, jan.id), second.keys.keys)
        val s = state()
        assertEquals(second.epoch, s.internet.current!!.id)
        // Kees houdt de oude sleutel, maar krijgt de nieuwe niet.
        assertEquals(setOf(first.epoch), InternetKeys.unlock(s, kees.id, boxes[kees.id]!!).keys)
        assertEquals(setOf(first.epoch, second.epoch), InternetKeys.unlock(s, jan.id, boxes[jan.id]!!).keys)
    }

    @Test
    fun `nieuw lid krijgt de huidige sleutel zodra zijn versleutelsleutel er is`() {
        setup()
        val grant = coordinatorStep()!!
        val bram = Identity.generate()
        val bramBox = BoxKeyPair.generate()
        emit(admin, MemberAdded(bram.id, "Bram"))
        assertNull(coordinatorStep()) // nog geen versleutelsleutel
        emit(bram, MemberBoxKey(bramBox.publicKey.toB64()))
        assertEquals(listOf(bram.id), state().internet.missingGrants)
        val extra = coordinatorStep()!!
        assertEquals(grant.epoch, extra.epoch)
        val s = state()
        assertTrue(s.internet.missingGrants.isEmpty())
        assertArrayEquals(
            InternetKeys.unlock(s, admin.id, boxes[admin.id]!!)[grant.epoch],
            InternetKeys.unlock(s, bram.id, bramBox)[grant.epoch],
        )
    }

    @Test
    fun `alleen coordinatoren beheren sleutels, relays en de gemeenschapsschakelaar`() {
        setup()
        emit(jan, InternetKeyGranted("x", mapOf(jan.id to "y")))
        emit(jan, RelaysSet(listOf("wss://evil"), 1))
        emit(jan, InternetSharingSet(false))
        emit(jan, InternetSharingSet(true))
        assertNull(InternetKeys.next(state(), jan.id, boxes[jan.id]!!))
        var s = state()
        assertTrue(s.internet.epochs.isEmpty())
        assertTrue(s.internet.relays.isEmpty())
        assertTrue("jan kan het niet uitzetten", s.internet.enabled)
        emit(admin, RelaysSet(listOf("wss://a", "wss://b"), 5))
        emit(admin, InternetSharingSet(false))
        s = state()
        assertEquals(listOf("wss://a", "wss://b"), s.internet.relays)
        assertFalse(s.internet.enabled)
        assertNull("uit voor de gemeenschap: geen sleutels", coordinatorStep())
        emit(admin, InternetSharingSet(true))
        assertNotNull(coordinatorStep())
    }
}
