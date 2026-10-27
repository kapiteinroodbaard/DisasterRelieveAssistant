package org.disasterrelieveassistant.core.event

/** Opslag van events. Toevoegen is idempotent: een event met een bekende id wordt genegeerd. */
interface EventStore {
    /** Voegt authentieke, nieuwe events toe en geeft de werkelijk nieuwe terug. */
    fun addAll(events: Collection<Event>): List<Event>

    fun add(event: Event): Boolean = addAll(listOf(event)).isNotEmpty()

    fun all(): List<Event>

    fun ids(): Set<String>

    fun get(ids: Collection<String>): List<Event>

    fun count(): Int
}

class InMemoryEventStore : EventStore {
    private val events = LinkedHashMap<String, Event>()

    @Synchronized
    override fun addAll(events: Collection<Event>): List<Event> =
        events.filter { e -> e.id !in this.events && e.isAuthentic() }
            .onEach { this.events[it.id] = it }

    @Synchronized
    override fun all(): List<Event> = events.values.toList()

    @Synchronized
    override fun ids(): Set<String> = events.keys.toSet()

    @Synchronized
    override fun get(ids: Collection<String>): List<Event> = ids.mapNotNull { events[it] }

    @Synchronized
    override fun count(): Int = events.size
}
