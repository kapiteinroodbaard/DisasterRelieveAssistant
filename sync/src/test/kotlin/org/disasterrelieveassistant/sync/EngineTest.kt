package org.disasterrelieveassistant.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MemberRevoked
import org.disasterrelieveassistant.sync.engine.SyncEngine
import org.disasterrelieveassistant.sync.engine.TransportKind
import org.disasterrelieveassistant.sync.net.MemoryPipe
import org.disasterrelieveassistant.sync.net.SecureChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.disasterrelieveassistant.core.domain.TaskKind
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonContact
import org.junit.Test

class EngineTest {

    @Test
    fun `transport dat pas na de start beschikbaar komt of uitvalt wordt (opnieuw) gestart`() = runBlocking {
        val (a, b) = community(2)
        a.emit(MarkerAdded("m", "fire", "x", "", 52.0, 5.0))
        val net = MemoryNetwork()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val ta = MemoryTransport(net)
        val tb = MemoryTransport(net).apply { isAvailable = false } // bijv. Bluetooth nog uit bij het starten
        val engines = listOf(SyncEngine(a, listOf(ta), scope, tickMs = 20), SyncEngine(b, listOf(tb), scope, tickMs = 20))
        val beacon = scope.launch { while (true) { net.broadcast(System.currentTimeMillis()); delay(20) } }
        engines.forEach { it.start() }
        try {
            delay(200)
            assertEquals(0, tb.starts)
            assertFalse(b.events.ids().containsAll(a.events.ids()))
            tb.isAvailable = true // Bluetooth aangezet
            withTimeout(10_000) { while (!b.events.ids().containsAll(a.events.ids())) delay(20) }
            assertEquals(1, tb.starts)
            tb.isRunning = false // kanaal uitgevallen (Bluetooth uit en weer aan)
            withTimeout(5_000) { while (tb.starts < 2) delay(20) }
            assertTrue(tb.isRunning)
        } finally {
            beacon.cancel(); engines.forEach { it.stop() }; scope.cancel()
        }
    }

    @Test
    fun `dertig nodes convergeren zonder meer dan K uitgaande verbindingen`() = runBlocking {
        val k = 4
        val nodes = community(30)
        nodes.forEachIndexed { i, n -> repeat(5) { j -> n.emit(MarkerAdded("n$i-$j", "fire", "x", "", 52.0, 5.0)) } }
        // Mensen op gedeelde adressen, offline op verschillende toestellen ingevoerd en gesproken.
        nodes.forEachIndexed { i, n ->
            n.emit(PersonAdded("p$i", "Persoon", "Fam${i % 3}", i % 5, address = AddressRef("adr:${i % 3}", "Straat ${i % 3}", 52.0, 5.0)))
            n.emit(PersonContact("p$i", ContactKind.SEEN))
        }
        val net = MemoryNetwork()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engines = nodes.map { SyncEngine(it, listOf(MemoryTransport(net)), scope, maxConnections = k, tickMs = 20) }
        val beacon = scope.launch { while (true) { net.broadcast(System.currentTimeMillis()); delay(20) } }
        engines.forEach { it.start() }
        val target = nodes.flatMap { it.events.ids() }.toSet()
        try {
            withTimeout(60_000) {
                while (nodes.any { it.events.ids() != target }) delay(100)
            }
        } finally {
            beacon.cancel(); engines.forEach { it.stop() }; scope.cancel()
        }
        engines.forEach { assertTrue("max uitgaand ${it.state.value.maxOutgoingObserved}", it.state.value.maxOutgoingObserved <= k) }
        val reference = nodes[0].state()
        nodes.forEach { assertEquals(reference, it.state()) }
        assertEquals(30, reference.people.size)
        assertEquals(3, reference.addresses.size)
        assertTrue(reference.tasks.values.filter { it.kind == TaskKind.STATUS_CHECK }.all { it.status == TaskStatus.DONE })
    }

    @Test
    fun `fietser brengt data tussen twee locaties zonder directe verbinding`() = runBlocking {
        val (centrum, fietser, graafploeg) = community(3)
        val tags = listOf(centrum, fietser, graafploeg).associateWith { SyncEngine.nodeTagOf(it.identity.id) }
        centrum.emit(MarkerAdded("prio", "checkpoint", "Graven bij mevr. X heeft prioriteit", "", 52.0, 5.0))
        graafploeg.emit(MarkerAdded("nodig", "other", "Water en koevoet nodig", "", 52.0, 5.0))
        val net = MemoryNetwork()
        var location = "centrum"
        net.blocked = { a, b ->
            val pair = setOf(a, b)
            when {
                tags[centrum] in pair && tags[graafploeg] in pair -> true
                tags[fietser] in pair && location == "centrum" -> tags[graafploeg] in pair
                tags[fietser] in pair && location == "graafploeg" -> tags[centrum] in pair
                else -> false
            }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engines = listOf(centrum, fietser, graafploeg).map { SyncEngine(it, listOf(MemoryTransport(net)), scope, tickMs = 20) }
        val beacon = scope.launch { while (true) { net.broadcast(System.currentTimeMillis()); delay(20) } }
        engines.forEach { it.start() }
        try {
            withTimeout(20_000) { while (!fietser.events.ids().containsAll(centrum.events.ids())) delay(50) }
            location = "graafploeg"
            withTimeout(20_000) { while (!graafploeg.state().markers.containsKey("prio")) delay(50) }
            location = "centrum"
            withTimeout(20_000) { while (!centrum.state().markers.containsKey("nodig")) delay(50) }
        } finally {
            beacon.cancel(); engines.forEach { it.stop() }; scope.cancel()
        }
        assertTrue(graafploeg.state().markers.containsKey("prio"))
        assertTrue(centrum.state().markers.containsKey("nodig"))
    }

    @Test
    fun `node op het maximum accepteert inkomende verbinding en zoekt niet verder`() = runBlocking {
        val (a, b, c) = community(3)
        val net = MemoryNetwork()
        val transport = MemoryTransport(net)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engine = SyncEngine(a, listOf(transport), scope, maxConnections = 1, tickMs = 20)
        engine.start()
        // Peer b maakt verbinding en blijft na de handshake stil: de sessie blijft open.
        val (toA1, fromB) = MemoryPipe.pair()
        engine.onIncoming(toA1, TransportKind.MEMORY)
        scope.launch { SecureChannel.initiate(fromB, b.identity, b.credentials); delay(30_000) }
        withTimeout(5_000) { while (engine.state.value.sessions.size < 1) delay(10) }
        delay(100)
        assertFalse("zoekt niet meer op het maximum", transport.discovering)
        // Peer c maakt ook verbinding: boven het maximum, toch geaccepteerd.
        val (toA2, fromC) = MemoryPipe.pair()
        engine.onIncoming(toA2, TransportKind.MEMORY)
        scope.launch { SecureChannel.initiate(fromC, c.identity, c.credentials); delay(30_000) }
        withTimeout(5_000) { while (engine.state.value.sessions.count { it.peerId != null } < 2) delay(10) }
        assertEquals(2, engine.state.value.sessions.size)
        assertEquals(0, engine.state.value.maxOutgoingObserved)
        engine.stop(); scope.cancel()
    }

    @Test
    fun `lid van wie de toegang is afgenomen krijgt niets meer via de radio`() = runBlocking {
        val (a, b) = community(2)
        a.emit(MemberRevoked(b.identity.id))
        val marker = a.emit(MarkerAdded("m", "fire", "x", "", 52.0, 5.0))
        val net = MemoryNetwork()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val ea = SyncEngine(a, listOf(MemoryTransport(net)), scope, tickMs = 20)
        val eb = SyncEngine(b, listOf(MemoryTransport(net)), scope, tickMs = 20)
        val beacon = scope.launch { while (true) { net.broadcast(System.currentTimeMillis()); delay(20) } }
        listOf(ea, eb).forEach { it.start() }
        try {
            withTimeout(5_000) { while (ea.state.value.history.none { it.error == "toegang afgenomen" }) delay(20) }
            assertFalse(marker.id in b.events.ids())
        } finally {
            beacon.cancel(); ea.stop(); eb.stop(); scope.cancel()
        }
    }
}
