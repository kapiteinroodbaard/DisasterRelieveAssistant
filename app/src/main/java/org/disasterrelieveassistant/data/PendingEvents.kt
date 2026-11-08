package org.disasterrelieveassistant.data

import org.disasterrelieveassistant.core.event.Event

/**
 * Events die nog ongedaan gemaakt kunnen worden (change ux-stress-simplification, design D2): ze tellen mee in de
 * projectie, maar worden pas opgeslagen en gedeeld na [take] (vastleggen). [cancel] laat ze verdwijnen zonder dat een
 * ander toestel ze ooit ziet.
 */
class PendingEvents {
    private val groups = LinkedHashMap<Long, List<Event>>()
    private var next = 0L

    @Synchronized
    fun add(events: List<Event>): Long = next++.also { groups[it] = events }

    /** Haalt een groep eruit om vast te leggen; null als hij al vastgelegd of geannuleerd is. */
    @Synchronized
    fun take(id: Long): List<Event>? = groups.remove(id)

    @Synchronized
    fun cancel(id: Long): Boolean = groups.remove(id) != null

    @Synchronized
    fun takeAll(): List<Event> = groups.values.flatten().also { groups.clear() }

    @Synchronized
    fun all(): List<Event> = groups.values.flatten()
}
