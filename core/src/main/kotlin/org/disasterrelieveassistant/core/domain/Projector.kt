package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.AssignmentResolved
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.CommunityLocationSet
import org.disasterrelieveassistant.core.event.CommunitySettings
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.HelpOfferAdded
import org.disasterrelieveassistant.core.event.HelpOfferRemoved
import org.disasterrelieveassistant.core.event.HelpRequestAdded
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.core.event.HouseContact
import org.disasterrelieveassistant.core.event.HouseCreated
import org.disasterrelieveassistant.core.event.HouseGroupSet
import org.disasterrelieveassistant.core.event.HouseLocationSet
import org.disasterrelieveassistant.core.event.HousePhotoAdded
import org.disasterrelieveassistant.core.event.HouseSafetySet
import org.disasterrelieveassistant.core.event.HousesMerged
import org.disasterrelieveassistant.core.event.MapPackagePublished
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MarkerRemoved
import org.disasterrelieveassistant.core.event.MarkerTextSet
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.MemberRevoked
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonNotesSet
import org.disasterrelieveassistant.core.event.PersonRemoved
import org.disasterrelieveassistant.core.event.PersonRenamed
import org.disasterrelieveassistant.core.event.PhotoRef
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.RoleChanged
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.StatusRequestReceived
import org.disasterrelieveassistant.core.event.StatusRequested
import org.disasterrelieveassistant.core.event.TaskAssigned
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.event.TaskCreated
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.TaskLeft
import org.disasterrelieveassistant.core.event.TaskTriaged
import org.disasterrelieveassistant.core.event.TaskUpdatePosted
import org.disasterrelieveassistant.core.event.WeatherFetched

/**
 * Bouwt de [CommunityState] door alle events in totale volgorde (HLC, auteur, id) af te spelen. Omdat de volgorde
 * deterministisch is, levert dezelfde verzameling events op elk toestel dezelfde toestand op, ongeacht de volgorde
 * van ontvangst (design D1). Autorisatie is onderdeel van de projectie (design D2): events van niet-leden, van
 * ingetrokken leden (na intrekking) of zonder vereiste rol worden overgeslagen.
 */
object Projector {

    fun project(events: Collection<Event>): CommunityState {
        val p = Projection()
        events.sortedWith(Event.ORDER).forEach { e ->
            val body = try {
                e.decode()
            } catch (ex: Exception) {
                return@forEach // onbekend type van een nieuwere app-versie
            }
            p.apply(e, body)
        }
        return p.freeze()
    }

    private class MMember(
        val id: String, var name: String, var role: Role, val invitedBy: String?, val addedAt: Hlc,
        var revokedAt: Hlc? = null, var revokedBy: String? = null,
    )

    private class MPerson(val id: String, var houseId: String, var name: String, var health: Health = Health.UNKNOWN, var notes: String = "")

    private class MHouse(
        val id: String, var lat: Double, var lon: Double, var address: String, var group: Int,
        val createdBy: String, val createdAt: Long,
    ) {
        var safety = Safety.UNKNOWN
        var lastContact: Contact? = null
        val persons = LinkedHashMap<String, MPerson>()
        val requests = ArrayList<HelpItem>()
        val offers = LinkedHashMap<String, HelpItem>()
        val photos = ArrayList<Photo>()
        val history = ArrayList<HistoryEntry>()
    }

    private class MTask(
        val id: String, val kind: TaskKind, var title: String, val description: String, var houseId: String?,
        val lat: Double?, val lon: Double?, val createdAt: Hlc, val createdBy: String,
    ) {
        var priority: Int? = null
        var maxHelpers = DEFAULT_MAX_HELPERS
        val helpers = ArrayList<String>()
        val updates = ArrayList<TaskUpdate>()
        var completedAt: Hlc? = null
        var completedBy: String? = null
        var completionNote = ""
        val statusRequests = LinkedHashMap<String, MStatusRequest>()
        val pendingAssignments = LinkedHashSet<String>()
    }

    private class MStatusRequest(val id: String, val at: Hlc, val by: String, val recipients: List<String>) {
        val received = HashSet<String>()
        val answered = HashSet<String>()
    }

    private class Projection {
        var communityId: String? = null
        var name: String? = null
        val members = LinkedHashMap<String, MMember>()
        val houses = LinkedHashMap<String, MHouse>()
        val houseAlias = HashMap<String, String>()
        val personHouse = HashMap<String, String>()
        val markers = LinkedHashMap<String, Marker>()
        val tasks = LinkedHashMap<String, MTask>()
        val statusRequestTask = HashMap<String, String>()
        var weather: WeatherFetched? = null
        var weatherBy: String? = null
        val packages = ArrayList<Pair<MapPackagePublished, String>>()
        var settings = Settings()

        fun active(author: String) = members[author]?.let { it.revokedAt == null } == true
        fun admin(author: String) = members[author]?.let { it.revokedAt == null && it.role == Role.ADMIN } == true

        fun house(id: String): MHouse? {
            var cur = id
            repeat(16) { houseAlias[cur]?.let { cur = it } ?: return houses[cur] }
            return houses[cur]
        }

        fun person(id: String): MPerson? = personHouse[id]?.let { house(it) }?.persons?.get(id)

        fun apply(e: Event, b: EventBody) {
            if (b is CommunityCreated) {
                if (communityId == null) {
                    communityId = b.communityId
                    name = b.name
                    members[e.author] = MMember(e.author, b.founderName, Role.ADMIN, null, e.hlc)
                }
                return
            }
            if (!active(e.author)) return
            val wall = e.hlc.wall
            when (b) {
                is MemberAdded -> if (b.member !in members) {
                    members[b.member] = MMember(b.member, b.name, Role.RESCUER, e.author, e.hlc)
                }
                is MemberRevoked -> if (admin(e.author)) members[b.member]?.let {
                    if (it.revokedAt == null) { it.revokedAt = e.hlc; it.revokedBy = e.author }
                }
                is RoleChanged -> if (admin(e.author)) members[b.member]?.let { if (it.revokedAt == null) it.role = b.role }
                is CommunitySettings -> if (admin(e.author)) settings = settings.copy(meteoAlarmCountry = b.meteoAlarmCountry, meteoAlarmRegion = b.meteoAlarmRegion, meteoAlarmRegionName = b.meteoAlarmRegionName)
                is CommunityLocationSet -> if (admin(e.author)) settings = settings.copy(location = CommunityLocation(b.lat, b.lon, b.label, b.radiusKm))

                is HouseCreated -> if (b.houseId !in houses) {
                    val h = MHouse(b.houseId, b.lat, b.lon, b.address, b.group, e.author, wall)
                    b.persons.forEach { pi ->
                        h.persons[pi.personId] = MPerson(pi.personId, h.id, pi.name)
                        personHouse[pi.personId] = h.id
                    }
                    h.history += HistoryEntry(e.hlc, e.author, "Huis toegevoegd (Groep ${b.group})")
                    houses[h.id] = h
                    tasks[statusTaskId(h.id)] = MTask(
                        statusTaskId(h.id), TaskKind.STATUS_CHECK, "Status opnemen: ${b.address.ifBlank { "huis" }}",
                        "", h.id, b.lat, b.lon, e.hlc, e.author,
                    )
                }
                is HouseLocationSet -> house(b.houseId)?.let {
                    it.lat = b.lat; it.lon = b.lon; it.address = b.address
                    it.history += HistoryEntry(e.hlc, e.author, "Locatie/adres gewijzigd: ${b.address}")
                }
                is HouseGroupSet -> house(b.houseId)?.let {
                    it.group = b.group
                    it.history += HistoryEntry(e.hlc, e.author, "Velddienstgroep: Groep ${b.group}")
                }
                is HouseSafetySet -> house(b.houseId)?.let {
                    it.safety = b.safety
                    it.lastContact = Contact(wall, e.author)
                    it.history += HistoryEntry(e.hlc, e.author, "Veiligheid: ${Labels.safety(b.safety)}")
                }
                is HouseContact -> house(b.houseId)?.let {
                    it.lastContact = Contact(wall, e.author)
                    it.history += HistoryEntry(e.hlc, e.author, "Contact" + if (b.note.isNotBlank()) ": ${b.note}" else "")
                }
                is PersonAdded -> house(b.houseId)?.let { h ->
                    if (b.personId !in personHouse) {
                        h.persons[b.personId] = MPerson(b.personId, h.id, b.name)
                        personHouse[b.personId] = h.id
                        h.history += HistoryEntry(e.hlc, e.author, "Bewoner toegevoegd: ${b.name}")
                    }
                }
                is PersonRenamed -> person(b.personId)?.let { it.name = b.name }
                is PersonHealthSet -> person(b.personId)?.let { p ->
                    p.health = b.health
                    house(p.houseId)?.let { h ->
                        h.lastContact = Contact(wall, e.author)
                        h.history += HistoryEntry(e.hlc, e.author, "${p.name}: ${Labels.health(b.health)}")
                    }
                }
                is PersonNotesSet -> person(b.personId)?.let { it.notes = b.notes }
                is PersonRemoved -> person(b.personId)?.let { p ->
                    house(p.houseId)?.let { h ->
                        h.persons.remove(p.id)
                        h.history += HistoryEntry(e.hlc, e.author, "Bewoner verwijderd: ${p.name}")
                    }
                }
                is HelpRequestAdded -> house(b.houseId)?.let { h ->
                    val tid = helpTaskId(b.requestId)
                    if (tid !in tasks) {
                        h.requests += HelpItem(b.requestId, h.id, b.text, wall, e.author)
                        h.history += HistoryEntry(e.hlc, e.author, "Hulpvraag: ${b.text}")
                        tasks[tid] = MTask(tid, TaskKind.HELP_REQUEST, b.text, "", h.id, h.lat, h.lon, e.hlc, e.author)
                    }
                }
                is HelpOfferAdded -> house(b.houseId)?.let { h ->
                    h.offers[b.offerId] = HelpItem(b.offerId, h.id, b.text, wall, e.author)
                    h.history += HistoryEntry(e.hlc, e.author, "Hulpaanbod: ${b.text}")
                }
                is HelpOfferRemoved -> houses.values.forEach { it.offers.remove(b.offerId) }
                is HousePhotoAdded -> house(b.houseId)?.let { h ->
                    if (h.photos.none { it.id == b.photoId }) {
                        h.photos += Photo(b.photoId, b.photo, b.caption, wall, e.author)
                        h.history += HistoryEntry(e.hlc, e.author, "Foto toegevoegd")
                    }
                }
                is HousesMerged -> if (admin(e.author)) merge(e, b)

                is MarkerAdded -> if (b.markerId !in markers) {
                    markers[b.markerId] = Marker(b.markerId, b.kind, b.name, b.text, b.lat, b.lon, b.photo, e.author, wall)
                }
                is MarkerTextSet -> markers[b.markerId]?.let { markers[b.markerId] = it.copy(text = b.text) }
                is MarkerRemoved -> markers[b.markerId]?.let { if (it.author == e.author || admin(e.author)) markers.remove(b.markerId) }

                is TaskCreated -> if (admin(e.author) && b.taskId !in tasks) {
                    tasks[b.taskId] = MTask(b.taskId, TaskKind.COMMUNITY, b.title, b.description, null, b.lat, b.lon, e.hlc, e.author)
                }
                is TaskTriaged -> if (admin(e.author)) tasks[b.taskId]?.let {
                    it.priority = b.priority.coerceIn(1, 5)
                    it.maxHelpers = b.maxHelpers.coerceAtLeast(1)
                }
                is TaskJoined -> tasks[b.taskId]?.let { if (it.completedAt == null && e.author !in it.helpers) it.helpers += e.author }
                is TaskLeft -> tasks[b.taskId]?.let { it.helpers.remove(e.author); it.pendingAssignments.remove(e.author) }
                is TaskAssigned -> if (admin(e.author)) tasks[b.taskId]?.let { t ->
                    if (t.completedAt == null && active(b.member) && b.member !in t.helpers) {
                        val load = tasks.values.count { it.completedAt == null && b.member in it.helpers }
                        t.helpers += b.member
                        if (load >= WIP_LIMIT) t.pendingAssignments += b.member
                    }
                }
                is AssignmentResolved -> tasks[b.taskId]?.pendingAssignments?.remove(e.author)
                is TaskUpdatePosted -> tasks[b.taskId]?.let { t ->
                    if (e.author in t.helpers || admin(e.author)) {
                        if (t.updates.none { it.id == b.updateId }) t.updates += TaskUpdate(b.updateId, b.text, b.photo, e.hlc, e.author)
                        t.statusRequests.values.forEach { r -> if (e.author in r.recipients && e.hlc > r.at) r.answered += e.author }
                    }
                }
                is TaskCompleted -> tasks[b.taskId]?.let { t ->
                    if (t.completedAt == null && (e.author in t.helpers || admin(e.author))) {
                        t.completedAt = e.hlc; t.completedBy = e.author; t.completionNote = b.note
                        t.pendingAssignments.clear()
                        if (t.kind == TaskKind.HELP_REQUEST) t.houseId?.let { house(it) }?.let { h ->
                            h.requests.removeAll { helpTaskId(it.id) == t.id }
                        }
                    }
                }
                is StatusRequested -> if (admin(e.author)) tasks[b.taskId]?.let { t ->
                    if (b.requestId !in t.statusRequests) {
                        t.statusRequests[b.requestId] = MStatusRequest(b.requestId, e.hlc, e.author, t.helpers.toList())
                        statusRequestTask[b.requestId] = t.id
                    }
                }
                is StatusRequestReceived -> statusRequestTask[b.requestId]?.let { tasks[it] }
                    ?.statusRequests?.get(b.requestId)?.received?.add(e.author)

                is WeatherFetched -> if (weather == null || b.fetchedAt >= weather!!.fetchedAt) { weather = b; weatherBy = e.author }
                is MapPackagePublished -> if (packages.none { it.first.packageId == b.packageId }) packages += b to e.author
                is CommunityCreated -> Unit
            }
        }

        fun merge(e: Event, b: HousesMerged) {
            val keep = house(b.keepId) ?: return
            val merged = house(b.mergedId) ?: return
            if (keep === merged) return
            merged.persons.values.forEach { p -> p.houseId = keep.id; keep.persons[p.id] = p; personHouse[p.id] = keep.id }
            keep.requests += merged.requests.map { it.copy(houseId = keep.id) }
            merged.offers.values.forEach { keep.offers[it.id] = it.copy(houseId = keep.id) }
            keep.photos += merged.photos
            keep.history += merged.history
            keep.history.sortBy { it.at }
            keep.history += HistoryEntry(e.hlc, e.author, "Samengevoegd met dubbel huis (${merged.address})")
            if (keep.safety == Safety.UNKNOWN) keep.safety = merged.safety
            val contacts = listOfNotNull(keep.lastContact, merged.lastContact)
            keep.lastContact = contacts.maxByOrNull { it.at }
            houses.remove(merged.id)
            houseAlias[merged.id] = keep.id
            tasks.values.filter { it.houseId == merged.id }.forEach { it.houseId = keep.id }
            // Een nog niet opgepakte "status opnemen"-taak van het dubbele huis is overbodig.
            tasks[statusTaskId(merged.id)]?.let { t ->
                if (t.completedAt == null && t.helpers.isEmpty()) tasks.remove(t.id)
            }
        }

        fun freeze(): CommunityState {
            val frozenPackages = packages.map { (pkg, by) ->
                val superseded = packages.any { (other, _) ->
                    other.packageId != pkg.packageId && other.createdAt > pkg.createdAt && sameArea(pkg, other)
                }
                MapPackage(pkg, by, superseded)
            }
            val frozenHouses = houses.mapValues { (_, h) ->
                House(
                    h.id, h.lat, h.lon, h.address, h.group, h.safety, h.lastContact,
                    h.persons.values.map { Person(it.id, h.id, it.name, it.health, it.notes) },
                    h.requests.toList(), h.offers.values.toList(), h.photos.toList(), h.history.toList(),
                    h.createdBy, h.createdAt,
                )
            }
            return CommunityState(
                communityId = communityId,
                name = name,
                members = members.mapValues { (_, m) -> Member(m.id, m.name, m.role, m.invitedBy, m.addedAt, m.revokedAt, m.revokedBy) },
                houses = frozenHouses,
                markers = markers.toMap(),
                tasks = tasks.mapValues { (_, t) ->
                    // Titel van een statustaak volgt de actuele bewoners/het adres van het huis.
                    val title = if (t.kind == TaskKind.STATUS_CHECK) t.houseId?.let { frozenHouses[it] }?.let(::statusTitle) ?: t.title else t.title
                    Task(
                        t.id, t.kind, title, t.description, t.houseId, t.lat, t.lon, t.createdAt, t.createdBy,
                        t.priority, t.maxHelpers, t.helpers.toList(), t.updates.toList(), t.completedAt, t.completedBy,
                        t.completionNote,
                        t.statusRequests.values.map { StatusRequest(it.id, it.at, it.by, it.recipients, it.received.toSet(), it.answered.toSet()) },
                        t.pendingAssignments.toSet(),
                    )
                },
                weather = weather,
                weatherFetchedBy = weatherBy,
                mapPackages = frozenPackages,
                settings = settings,
            )
        }
    }

    /** Twee pakketten beslaan "hetzelfde gebied" als de overlap minstens de helft van het kleinste is. */
    fun sameArea(a: MapPackagePublished, b: MapPackagePublished): Boolean {
        val inter = a.bbox.intersection(b.bbox) ?: return false
        val smaller = minOf(a.bbox.area(), b.bbox.area())
        return smaller > 0 && inter.area() >= 0.5 * smaller
    }

    fun statusTaskId(houseId: String) = "status:$houseId"

    /** "Status opnemen: familie Jansen"; zonder bewoners het adres. */
    fun statusTitle(h: House) =
        "Status opnemen: " + if (h.familyName.isNotEmpty()) "familie ${h.familyName}" else h.address.ifBlank { "huis" }
    fun helpTaskId(requestId: String) = "help:$requestId"

    @Suppress("unused")
    private fun PhotoRef.blobs() = listOf(full, preview)
}
