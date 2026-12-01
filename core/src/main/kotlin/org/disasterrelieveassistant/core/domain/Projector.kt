package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.AddressCorrected
import org.disasterrelieveassistant.core.event.AnnouncementPosted
import org.disasterrelieveassistant.core.event.AnnouncementReceived
import org.disasterrelieveassistant.core.event.AnnouncementWithdrawn
import org.disasterrelieveassistant.core.event.AddressPhotoAdded
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.AddressSafetySet
import org.disasterrelieveassistant.core.event.AssignmentResolved
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.CommunityLocationSet
import org.disasterrelieveassistant.core.event.CommunitySettings
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.DataCategory
import org.disasterrelieveassistant.core.event.DataCleared
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.CommunityRenamed
import org.disasterrelieveassistant.core.event.HeadquartersSet
import org.disasterrelieveassistant.core.event.RelaysSet
import org.disasterrelieveassistant.core.event.MemberBoxKey
import org.disasterrelieveassistant.core.event.InternetSharingSet
import org.disasterrelieveassistant.core.event.InternetKeyGranted
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.core.event.MapPackagePublished
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MarkerRemoved
import org.disasterrelieveassistant.core.event.MarkerTextSet
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.MemberRevoked
import org.disasterrelieveassistant.core.event.TaskReopened
import org.disasterrelieveassistant.core.event.NeedAdded
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.NeedRemoved
import org.disasterrelieveassistant.core.event.OfferAdded
import org.disasterrelieveassistant.core.event.OfferRemoved
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonAddressSet
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonDetailsSet
import org.disasterrelieveassistant.core.event.PersonMerged
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonRemoved
import org.disasterrelieveassistant.core.event.PersonWhereaboutsSet
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.RoleChanged
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.StatusRequestReceived
import org.disasterrelieveassistant.core.event.StatusRequested
import org.disasterrelieveassistant.core.event.TaskAssigned
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.event.TaskCreated
import org.disasterrelieveassistant.core.event.TaskDescriptionSet
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.TaskLeft
import org.disasterrelieveassistant.core.event.TaskLimitSet
import org.disasterrelieveassistant.core.event.TaskTriaged
import org.disasterrelieveassistant.core.event.TaskUnassigned
import org.disasterrelieveassistant.core.event.TaskUpdatePosted
import org.disasterrelieveassistant.core.event.WeatherFetched
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.disasterrelieveassistant.core.i18n.tr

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

    private class MPerson(
        val id: String, var given: String, var family: String, var group: Int, var vulnerabilities: List<String>,
        var addressKey: String?, val createdAt: Hlc, val createdBy: String,
    ) {
        var health = Health.UNKNOWN
        var healthAt: Hlc? = null
        var contact: Contact? = null
        var whereabouts = Whereabouts.UNKNOWN
        val needs = LinkedHashMap<String, MNeed>()
        val history = ArrayList<HistoryEntry>()
        val name get() = NameParser.join(given, family)
    }

    private class MNeed(val id: String, val category: NeedCategory, val text: String, val at: Hlc, val by: String)

    /** Alle ooit genoemde adressen; zichtbaar is een adres alleen zolang er iemand woont (design D2). */
    private class MAddress(val key: String, var label: String, var lat: Double, var lon: Double) {
        var safety = Safety.UNKNOWN
        val photos = ArrayList<Photo>()
        val history = ArrayList<HistoryEntry>()
    }

    private class MTask(
        val id: String, val kind: TaskKind, var title: String, var description: String,
        val addressKey: String?, var personId: String?,
        val lat: Double?, val lon: Double?, val createdAt: Hlc, val createdBy: String,
    ) {
        var priority: Int? = null
        var maxHelpers = DEFAULT_MAX_HELPERS
        var openSince: Hlc? = null
        val helpers = ArrayList<String>()
        val updates = ArrayList<TaskUpdate>()
        var completedAt: Hlc? = null
        var completedBy: String? = null
        var completionNote = ""
        val statusRequests = LinkedHashMap<String, MStatusRequest>()
        val pendingAssignments = LinkedHashSet<String>()
        var lastActivity: Hlc? = null

        /** Teken van leven van een hulpverlener (zie [Task.lastActivity]). */
        fun touch(e: Event) { if (e.author in helpers) lastActivity = e.hlc }
    }

    private class MEpoch(val id: String, val createdAt: Hlc, val createdBy: String) {
        val keys = LinkedHashMap<String, String>()
    }

    private class MAnnouncement(val id: String, val text: String, val at: Hlc, val by: String, val validUntil: Long?) {
        var withdrawnAt: Hlc? = null
        var withdrawnBy: String? = null
        val received = LinkedHashSet<String>()
    }

    private class MStatusRequest(val id: String, val at: Hlc, val by: String, val recipients: List<String>) {
        val received = HashSet<String>()
        val answered = HashSet<String>()
    }

    private class Projection {
        var communityId: String? = null
        var name: String? = null
        val members = LinkedHashMap<String, MMember>()
        val people = LinkedHashMap<String, MPerson>()
        val addresses = LinkedHashMap<String, MAddress>()
        /** Hulpverlener -> gekoppelde persoon. */
        val memberPerson = LinkedHashMap<String, String>()
        val announcements = LinkedHashMap<String, MAnnouncement>()
        /** Samengevoegde personen: dubbel -> persoon waarin die opging. */
        val merged = HashMap<String, String>()
        /** Verwijderde behoeften: een later afgespeeld [NeedAdded] met dezelfde id brengt ze niet terug. */
        val removedNeeds = HashSet<String>()
        val markers = LinkedHashMap<String, Marker>()
        val tasks = LinkedHashMap<String, MTask>()
        val statusRequestTask = HashMap<String, String>()
        var weather: WeatherFetched? = null
        var weatherBy: String? = null
        val packages = ArrayList<Pair<MapPackagePublished, String>>()
        var settings = Settings()
        val activity = ArrayList<Activity>()
        var dataClearedAt: Hlc? = null
        var internetEnabled = false
        var relays = emptyList<String>()
        var relaysTestedAt: Long? = null
        val boxKeys = LinkedHashMap<String, String>()
        val epochs = LinkedHashMap<String, MEpoch>()
        var lastRevokedAt: Hlc? = null

        fun log(
            e: Event, category: ActivityCategory, text: String, taskId: String? = null,
            personId: String? = null, addressKey: String? = null, markerId: String? = null, taskNote: String? = null,
        ) {
            activity += Activity(e.hlc, e.author, category, text, taskId, personId, addressKey, markerId, taskNote)
        }

        /** Persoonsgeschiedenis, geschiedenis van het woonadres én logboek: "<naam>: <tekst>". */
        fun note(p: MPerson, e: Event, text: String) {
            p.history += HistoryEntry(e.hlc, e.author, text)
            p.addressKey?.let { addresses[it] }?.history?.add(HistoryEntry(e.hlc, e.author, "${p.name}: $text"))
            log(e, ActivityCategory.PEOPLE, "${p.name}: $text", personId = p.id, addressKey = p.addressKey)
        }

        fun note(a: MAddress, e: Event, text: String) {
            a.history += HistoryEntry(e.hlc, e.author, text)
            log(e, ActivityCategory.PEOPLE, "${a.label}: $text", addressKey = a.key)
        }

        fun markerLabel(m: Marker) = MarkerKinds.byId(m.kind).label + if (m.name.isNotBlank()) " \"${m.name}\"" else ""

        fun active(author: String) = members[author]?.let { it.revokedAt == null } == true
        fun admin(author: String) = members[author]?.let { it.revokedAt == null && it.role == Role.ADMIN } == true

        /** Persoon waarin [id] (eventueel via meerdere samenvoegingen) is opgegaan, of [id] zelf. */
        fun resolve(id: String): String {
            var current = id
            repeat(merged.size) { current = merged[current] ?: return current }
            return current
        }

        /** Personen waarin het event over [id] terechtkomt: na samenvoegen de overgebleven persoon. */
        fun person(id: String): MPerson? = people[resolve(id)]

        /**
         * Dubbel [from] gaat op in [into]: per soort de nieuwste status, hulpvragen (met hun taken), geschiedenis,
         * groep en woonadres als [into] die nog niet heeft, en de koppeling met een hulpverlener.
         */
        fun merge(from: MPerson, into: MPerson, e: Event) {
            if (from.healthAt != null && (into.healthAt == null || from.healthAt!! > into.healthAt!!)) {
                into.health = from.health; into.healthAt = from.healthAt
            }
            if (from.contact != null && (into.contact == null || from.contact!!.at > into.contact!!.at)) into.contact = from.contact
            val fw = from.whereabouts.at
            if (fw != null && (into.whereabouts.at == null || fw > into.whereabouts.at!!)) into.whereabouts = from.whereabouts
            if (into.group == Person.NO_GROUP) into.group = from.group
            val oldAddress = from.addressKey
            if (into.addressKey == null) into.addressKey = oldAddress
            from.needs.forEach { (id, n) -> into.needs[id] = n; tasks[needTaskId(id)]?.personId = into.id }
            into.history += from.history
            into.history.sortBy { it.at }
            val linkedToFrom = memberPerson.filterValues { it == from.id }.keys
            val intoLinked = into.id in memberPerson.values
            linkedToFrom.forEach { m -> if (intoLinked) memberPerson.remove(m) else memberPerson[m] = into.id }
            people.values.forEach { o -> if (o.whereabouts.withPersonId == from.id) o.whereabouts = o.whereabouts.copy(withPersonId = into.id) }
            if (into.whereabouts.withPersonId == into.id) into.whereabouts = Whereabouts.UNKNOWN
            people.remove(from.id)
            merged[from.id] = into.id
            note(into, e, tr("samengevoegd met %s", from.name) + (from.addressKey?.let { k -> addresses[k]?.let { " (${it.label})" } } ?: ""))
            oldAddress?.let { if (it != into.addressKey) checkStatusTask(it, e) }
            into.addressKey?.let { checkStatusTask(it, e) }
        }

        fun touch(ref: AddressRef): MAddress = addresses.getOrPut(ref.key) { MAddress(ref.key, ref.label, ref.lat, ref.lon) }

        fun residents(key: String) = people.values.filter { it.addressKey == key }

        /** Contact vastleggen (design D4) en kijken of "status opnemen" daarmee rond is. */
        fun contact(p: MPerson, e: Event, kind: ContactKind) {
            p.contact = Contact(e.hlc, e.author, kind)
            p.addressKey?.let { tasks[statusTaskId(it)]?.touch(e) }
            p.needs.keys.forEach { tasks[needTaskId(it)]?.touch(e) }
            p.addressKey?.let { checkStatusTask(it, e) }
        }

        /** Soort contact bij een statuswijziging: via een ander, zelf (gekoppelde hulpverlener) of gezien. */
        fun implicitKind(p: MPerson, e: Event, via: Boolean) = when {
            via -> ContactKind.VIA_OTHER
            memberPerson[e.author] == p.id -> ContactKind.SELF
            else -> ContactKind.SEEN
        }

        /** Nieuwe bewoner op [key]: taak "status opnemen" aanmaken, of heropenen als die al rond was (design D6). */
        fun ensureStatusTask(key: String, p: MPerson, e: Event) {
            val id = statusTaskId(key)
            val t = tasks[id]
            if (t == null) {
                tasks[id] = MTask(id, TaskKind.STATUS_CHECK, tr("Status opnemen"), STATUS_CHECK_DESCRIPTION, key, null, null, null, e.hlc, e.author).apply {
                    priority = STATUS_CHECK_PRIORITY; maxHelpers = STATUS_CHECK_MAX_HELPERS; openSince = e.hlc
                }
            } else if (t.completedAt != null && (p.contact == null || p.contact!!.at < t.createdAt)) {
                t.completedAt = null; t.completedBy = null; t.completionNote = ""
                if (t.helpers.isEmpty()) t.openSince = e.hlc
                log(e, ActivityCategory.TASK, tr("heropende \"status opnemen\" (nieuwe bewoner %s)", p.name), taskId = id, addressKey = key, taskNote = tr("heropende de taak: nieuwe bewoner %s", p.name))
            }
        }

        /** Rondt "status opnemen" af zodra iedere bewoner contact heeft sinds de taak ontstond. */
        fun checkStatusTask(key: String, e: Event) {
            val t = tasks[statusTaskId(key)] ?: return
            if (t.completedAt != null) return
            val rs = residents(key)
            if (rs.isEmpty() || rs.any { it.contact == null || it.contact!!.at < t.createdAt }) return
            t.completedAt = e.hlc; t.completedBy = e.author; t.completionNote = tr("Alle bewoners gesproken")
            t.pendingAssignments.clear()
            log(e, ActivityCategory.TASK, tr("rondde af (alle bewoners gesproken): status opnemen %s", addresses[key]?.label ?: "").trimEnd(), taskId = t.id, addressKey = key, taskNote = tr("sprak de laatste bewoner: taak klaar"))
        }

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
                    log(e, ActivityCategory.MEMBERS, tr("liet %s toe als lid", b.name))
                }
                is MemberRevoked -> if (admin(e.author)) members[b.member]?.let {
                    if (it.revokedAt == null) {
                        it.revokedAt = e.hlc; it.revokedBy = e.author
                        lastRevokedAt = e.hlc
                        log(e, ActivityCategory.MEMBERS, tr("trok het lidmaatschap van %s in", it.name))
                    }
                }
                is RoleChanged -> if (admin(e.author)) members[b.member]?.let {
                    if (it.revokedAt == null && it.role != b.role) {
                        it.role = b.role
                        log(e, ActivityCategory.MEMBERS, tr("maakte %s %s", it.name, Labels.role(b.role).lowercase()))
                    }
                }
                is CommunitySettings -> if (admin(e.author)) settings = settings.copy(meteoAlarmCountry = b.meteoAlarmCountry, meteoAlarmRegion = b.meteoAlarmRegion, meteoAlarmRegionName = b.meteoAlarmRegionName)
                is CommunityLocationSet -> if (admin(e.author)) {
                    settings = settings.copy(location = CommunityLocation(b.lat, b.lon, b.label, b.radiusKm))
                    log(e, ActivityCategory.MEMBERS, tr("zette de locatie van de gemeenschap op %s", b.label))
                }
                is CommunityRenamed -> if (admin(e.author) && b.name.isNotBlank() && b.name.trim() != name) {
                    name = b.name.trim()
                    log(e, ActivityCategory.MEMBERS, tr("wijzigde de naam van de gemeenschap in %s", b.name.trim()))
                }
                is TaskLimitSet -> if (admin(e.author)) {
                    val limit = b.limit.coerceIn(1, MAX_TASK_LIMIT)
                    if (limit != settings.taskLimit) {
                        settings = settings.copy(taskLimit = limit)
                        log(e, ActivityCategory.MEMBERS, tr("zette de takenlimiet op %s", limit))
                    }
                }
                is HeadquartersSet -> if (admin(e.author) && settings.headquarters != b.headquarters) {
                    settings = settings.copy(headquarters = b.headquarters)
                    val hq = b.headquarters
                    log(e, ActivityCategory.MEMBERS, if (hq == null) tr("haalde het hoofdkwartier weg") else tr("zette het hoofdkwartier op %s", hq.name.ifBlank { hq.label }))
                }

                is PersonAdded -> if (b.personId !in people) {
                    val p = MPerson(b.personId, b.givenName.trim(), b.familyName.trim(), b.group, b.vulnerabilities, b.address?.key, e.hlc, e.author)
                    b.address?.let { touch(it) }
                    people[p.id] = p
                    note(p, e, tr("toegevoegd (%s", Person.groupLabel(b.group)) +(b.address?.let { ", ${addresses[it.key]!!.label}" } ?: "") + ")")
                    b.address?.let { ensureStatusTask(it.key, p, e) }
                }
                is PersonDetailsSet -> people[b.personId]?.let { p ->
                    val old = p.name
                    p.given = b.givenName.trim(); p.family = b.familyName.trim(); p.group = b.group; p.vulnerabilities = b.vulnerabilities
                    note(p, e, tr("gegevens gewijzigd") + if (old != p.name) tr(" (was %s)", old) else "")
                }
                is PersonAddressSet -> people[b.personId]?.let { p ->
                    val old = p.addressKey
                    if (old == b.address?.key) return@let
                    b.address?.let { touch(it) }
                    p.addressKey = b.address?.key
                    note(p, e, b.address?.let { tr("woonadres %s", addresses[it.key]!!.label) } ?: tr("geen woonadres meer"))
                    b.address?.let { ensureStatusTask(it.key, p, e) }
                    old?.let { checkStatusTask(it, e) }
                }
                is PersonRemoved -> if (admin(e.author)) people[b.personId]?.let { p ->
                    note(p, e, tr("verwijderd"))
                    people.remove(p.id)
                    memberPerson.values.removeAll { it == p.id }
                    // Open behoeften vervallen (spec people "Persoon verwijderen").
                    p.needs.keys.forEach { n -> tasks[needTaskId(n)]?.let { if (it.completedAt == null) tasks.remove(it.id) } }
                    p.addressKey?.let { checkStatusTask(it, e) }
                }
                is PersonMerged -> if (admin(e.author)) {
                    val from = people[b.personId]
                    val into = person(b.intoPersonId)
                    if (from != null && into != null && from !== into) merge(from, into, e)
                }
                is PersonContact -> person(b.personId)?.let { p ->
                    contact(p, e, b.kind)
                    val what = if (b.kind == ContactKind.SEEN) tr("contact gehad") else tr("contact (%s)", Labels.contact(b.kind).lowercase())
                    note(p, e, what + if (b.note.isNotBlank()) ": ${b.note}" else "")
                }
                is PersonHealthSet -> person(b.personId)?.let { p ->
                    p.health = b.health
                    p.healthAt = e.hlc
                    note(p, e, Labels.health(b.health) + if (b.via) tr(" (via een ander)") else "")
                    contact(p, e, implicitKind(p, e, b.via))
                }
                is PersonWhereaboutsSet -> person(b.personId)?.let { p ->
                    val with = b.withPersonId?.let(::resolve)
                    if (b.kind == WhereaboutsKind.WITH_PERSON && (with == null || with == p.id)) return@let
                    p.whereabouts = Whereabouts(b.kind, b.markerId, with, b.address, b.note.trim(), e.hlc, e.author)
                    note(p, e, "verblijf: " + whereaboutsText(p.whereabouts))
                    contact(p, e, implicitKind(p, e, b.via))
                }
                is NeedAdded -> person(b.personId)?.let { p ->
                    val tid = needTaskId(b.needId)
                    if (b.needId !in p.needs && tid !in tasks && b.needId !in removedNeeds) {
                        p.needs[b.needId] = MNeed(b.needId, b.category, b.text.trim(), e.hlc, e.author)
                        val title = "${Labels.need(b.category)}: ${b.text.trim()}"
                        tasks[tid] = MTask(tid, TaskKind.NEED, title, "", null, p.id, null, null, e.hlc, e.author)
                        note(p, e, tr("behoefte %s: %s", Labels.need(b.category).lowercase(), b.text.trim()))
                    }
                }
                is NeedRemoved -> people.values.firstOrNull { b.needId in it.needs }?.let { p ->
                    val n = p.needs.remove(b.needId)!!
                    removedNeeds += b.needId
                    tasks.remove(needTaskId(b.needId))
                    note(p, e, tr("behoefte vervallen: %s: %s", Labels.need(n.category).lowercase(), n.text))
                }
                // Hulpaanbod is uit de app verdwenen; oude events blijven leesbaar maar hebben geen effect (spec people).
                is OfferAdded, is OfferRemoved -> Unit
                is AddressSafetySet -> addresses[b.key]?.let { a ->
                    if (a.safety != b.safety) {
                        a.safety = b.safety
                        note(a, e, tr("pand %s", Labels.safety(b.safety).lowercase()))
                    }
                }
                is AddressPhotoAdded -> addresses[b.key]?.let { a ->
                    if (a.photos.none { it.id == b.photoId }) {
                        a.photos += Photo(b.photoId, b.photo, b.caption, wall, e.author)
                        note(a, e, tr("foto toegevoegd"))
                    }
                }
                is AddressCorrected -> addresses[b.key]?.let { a ->
                    a.label = b.label; a.lat = b.lat; a.lon = b.lon
                    note(a, e, tr("positie of adres gecorrigeerd"))
                }
                is MemberPersonLinked -> if (active(b.member) && (e.author == b.member || admin(e.author))) {
                    if (b.personId == null) {
                        memberPerson.remove(b.member)?.let { pid ->
                            log(e, ActivityCategory.MEMBERS, tr("ontkoppelde %s van %s", members[b.member]!!.name, people[pid]?.name ?: tr("een persoon")), personId = pid)
                        }
                    } else person(b.personId)?.let { p ->
                        val other = memberPerson.entries.firstOrNull { it.value == p.id && it.key != b.member }?.key
                        if (other != null && !admin(e.author)) return@let
                        other?.let { memberPerson.remove(it) }
                        memberPerson[b.member] = p.id
                        log(e, ActivityCategory.MEMBERS, tr("koppelde %s aan %s", members[b.member]!!.name, p.name), personId = p.id)
                    }
                }

                is MarkerAdded -> if (b.markerId !in markers) {
                    val m = Marker(b.markerId, b.kind, b.name, b.text, b.lat, b.lon, b.photo, e.author, wall)
                    markers[b.markerId] = m
                    log(e, ActivityCategory.MAP, tr("plaatste een markering op de kaart: %s", markerLabel(m)), markerId = m.id)
                }
                is MarkerTextSet -> markers[b.markerId]?.let {
                    markers[b.markerId] = it.copy(text = b.text)
                    log(e, ActivityCategory.MAP, tr("wijzigde de tekst van markering %s", markerLabel(it)), markerId = it.id)
                }
                is MarkerRemoved -> markers[b.markerId]?.let {
                    if (it.author == e.author || admin(e.author)) {
                        markers.remove(b.markerId)
                        log(e, ActivityCategory.MAP, tr("verwijderde markering %s", markerLabel(it)))
                    }
                }

                is TaskCreated -> if (admin(e.author) && b.taskId !in tasks) {
                    tasks[b.taskId] = MTask(b.taskId, TaskKind.COMMUNITY, b.title, b.description, null, null, b.lat, b.lon, e.hlc, e.author)
                    log(e, ActivityCategory.TASK, tr("maakte een nieuwe taak aan: %s", b.title), taskId = b.taskId)
                }
                is TaskDescriptionSet -> if (admin(e.author)) tasks[b.taskId]?.let {
                    if (it.description != b.description) {
                        it.description = b.description
                        log(e, ActivityCategory.TASK, tr("wijzigde de omschrijving van: %s", it.title), taskId = it.id, taskNote = tr("wijzigde de omschrijving"))
                    }
                }
                is TaskTriaged -> if (admin(e.author)) tasks[b.taskId]?.let {
                    val first = it.priority == null
                    if (first && it.helpers.isEmpty()) it.openSince = e.hlc
                    it.priority = b.priority.coerceIn(PRIORITY_HIGH, PRIORITY_LOW)
                    it.maxHelpers = b.maxHelpers.coerceAtLeast(1)
                    val what = if (first) tr("gaf prioriteit") else tr("wijzigde de prioriteit naar")
                    val detail = tr("%s (max %s)", Labels.priority(it.priority), it.maxHelpers)
                    log(e, ActivityCategory.TASK, "$what $detail: ${it.title}", taskId = it.id, taskNote = "$what $detail")
                }
                is TaskJoined -> tasks[b.taskId]?.let {
                    if (it.completedAt == null && e.author !in it.helpers) {
                        it.helpers += e.author
                        it.lastActivity = e.hlc
                        log(e, ActivityCategory.TASK, tr("nam taak op zich: %s", it.title), taskId = it.id, taskNote = tr("nam de taak op zich"))
                    }
                }
                is TaskLeft -> tasks[b.taskId]?.let {
                    if (it.helpers.remove(e.author)) {
                        if (it.helpers.isEmpty()) it.openSince = e.hlc
                        log(e, ActivityCategory.TASK, tr("meldde zich af voor: %s", it.title), taskId = it.id, taskNote = tr("gaf de taak terug"))
                    }
                    it.pendingAssignments.remove(e.author)
                }
                is TaskAssigned -> if (admin(e.author)) tasks[b.taskId]?.let { t ->
                    if (t.completedAt == null && active(b.member) && b.member !in t.helpers) {
                        val load = tasks.values.count { it.completedAt == null && b.member in it.helpers }
                        t.helpers += b.member
                        t.lastActivity = e.hlc
                        if (load >= settings.taskLimit) t.pendingAssignments += b.member
                        val who = if (b.member == e.author) tr("zichzelf") else members[b.member]!!.name
                        log(e, ActivityCategory.TASK, tr("wees taak toe aan %s: %s", who, t.title), taskId = t.id, taskNote = tr("wees de taak toe aan %s", who))
                    }
                }
                is TaskUnassigned -> if (admin(e.author)) tasks[b.taskId]?.let { t ->
                    if (t.helpers.remove(b.member)) {
                        if (t.helpers.isEmpty()) t.openSince = e.hlc
                        val who = if (b.member == e.author) tr("zichzelf") else members[b.member]?.name ?: tr("iemand")
                        log(e, ActivityCategory.TASK, tr("haalde %s van taak: %s", who, t.title), taskId = t.id, taskNote = tr("haalde %s van de taak", who))
                    }
                    t.pendingAssignments.remove(b.member)
                }
                is AssignmentResolved -> tasks[b.taskId]?.let { t -> t.pendingAssignments.remove(e.author); t.touch(e) }
                is TaskUpdatePosted -> tasks[b.taskId]?.let { t ->
                    if (e.author in t.helpers || admin(e.author)) {
                        if (t.updates.none { it.id == b.updateId }) {
                            t.updates += TaskUpdate(b.updateId, b.text, b.photo, e.hlc, e.author)
                            t.touch(e)
                            val photo = if (b.photo != null) tr(" (met foto)") else ""
                            log(e, ActivityCategory.TASK, tr("plaatste een update%s bij %s", photo, t.title) + if (b.text.isNotBlank()) ": ${b.text}" else "", taskId = t.id)
                        }
                        t.statusRequests.values.forEach { r -> if (e.author in r.recipients && e.hlc > r.at) r.answered += e.author }
                    }
                }
                is TaskCompleted -> tasks[b.taskId]?.let { t ->
                    if (t.completedAt == null && (e.author in t.helpers || admin(e.author))) {
                        t.completedAt = e.hlc; t.completedBy = e.author; t.completionNote = b.note
                        t.pendingAssignments.clear()
                        log(e, ActivityCategory.TASK, tr("rondde taak af: %s", t.title) + if (b.note.isNotBlank()) " — ${b.note}" else "", taskId = t.id,
                            taskNote = tr("meldde de taak klaar") + if (b.note.isNotBlank()) ": ${b.note}" else "")
                    }
                }
                is TaskReopened -> if (admin(e.author)) tasks[b.taskId]?.let { t ->
                    if (t.completedAt != null && t.completedAt!! < e.hlc) {
                        t.completedAt = null; t.completedBy = null; t.completionNote = ""
                        if (t.helpers.isEmpty()) t.openSince = e.hlc else t.lastActivity = e.hlc
                        log(e, ActivityCategory.TASK, tr("heropende taak: %s", t.title), taskId = t.id, taskNote = tr("heropende de taak"))
                    }
                }
                is StatusRequested -> if (admin(e.author)) tasks[b.taskId]?.let { t ->
                    if (b.requestId !in t.statusRequests) {
                        t.statusRequests[b.requestId] = MStatusRequest(b.requestId, e.hlc, e.author, t.helpers.toList())
                        statusRequestTask[b.requestId] = t.id
                        log(e, ActivityCategory.TASK, tr("vroeg een statusupdate bij: %s", t.title), taskId = t.id)
                    }
                }
                is StatusRequestReceived -> statusRequestTask[b.requestId]?.let { tasks[it] }
                    ?.statusRequests?.get(b.requestId)?.received?.add(e.author)

                is AnnouncementPosted -> if (admin(e.author) && b.announcementId !in announcements && b.text.isNotBlank()) {
                    val a = MAnnouncement(b.announcementId, b.text.trim(), e.hlc, e.author, b.validUntil)
                    a.received += e.author
                    announcements[a.id] = a
                    log(e, ActivityCategory.MEMBERS, tr("plaatste een mededeling: %s", a.text))
                }
                is AnnouncementWithdrawn -> if (admin(e.author)) announcements[b.announcementId]?.let { a ->
                    if (a.withdrawnAt == null) {
                        a.withdrawnAt = e.hlc; a.withdrawnBy = e.author
                        log(e, ActivityCategory.MEMBERS, tr("trok een mededeling in: %s", a.text))
                    }
                }
                is AnnouncementReceived -> announcements[b.announcementId]?.received?.add(e.author)

                is WeatherFetched -> if (weather == null || b.fetchedAt >= weather!!.fetchedAt) { weather = b; weatherBy = e.author }
                is MapPackagePublished -> if (packages.none { it.first.packageId == b.packageId }) {
                    packages += b to e.author
                    log(e, ActivityCategory.MAP, tr("deelde een offline kaart: %s", b.name))
                }
                is DataCleared -> if (admin(e.author)) clear(e, b.categories.toSet())
                is MemberBoxKey -> boxKeys[e.author] = b.publicKey
                is InternetKeyGranted -> if (admin(e.author)) {
                    val epoch = epochs.getOrPut(b.epoch) {
                        log(e, ActivityCategory.MEMBERS, tr("vernieuwde de sleutel voor delen via internet"))
                        MEpoch(b.epoch, e.hlc, e.author)
                    }
                    b.keys.forEach { (m, k) -> epoch.keys.putIfAbsent(m, k) }
                }
                is InternetSharingSet -> if (admin(e.author) && internetEnabled != b.enabled) {
                    internetEnabled = b.enabled
                    log(e, ActivityCategory.MEMBERS, if (b.enabled) tr("zette delen via internet aan") else tr("zette delen via internet uit"))
                }
                is RelaysSet -> if (admin(e.author)) { relays = b.relays; relaysTestedAt = b.testedAt }
                is CommunityCreated -> Unit
            }
        }

        fun clear(e: Event, what: Set<String>) {
            val labels = ArrayList<String>()
            if (DataCategory.PEOPLE in what) {
                people.clear(); addresses.clear(); memberPerson.clear(); merged.clear()
                tasks.values.removeAll { it.addressKey != null || it.personId != null }
                labels += tr("mensen en adressen")
            }
            if (DataCategory.TASKS in what) {
                tasks.clear(); statusRequestTask.clear()
                labels += tr("taken")
            }
            if (DataCategory.MARKERS in what) { markers.clear(); labels += tr("kaartmarkeringen") }
            if (DataCategory.MAP in what) { packages.clear(); labels += tr("offline kaarten") }
            if (DataCategory.WEATHER in what) { weather = null; weatherBy = null; labels += tr("weerdata") }
            if (DataCategory.ACTIVITY in what) { activity.clear(); labels += tr("logboek") }
            if (labels.isEmpty()) return
            dataClearedAt = e.hlc
            log(e, ActivityCategory.MEMBERS, tr("wiste data: %s", labels.joinToString(", ")))
        }

        /** Verblijf zoals getoond: een verwijzing naar een verdwenen pin of persoon wordt onbekend (spec map-markers). */
        fun resolvedWhereabouts(w: Whereabouts): Whereabouts = when {
            w.kind == WhereaboutsKind.MARKER && w.markerId !in markers ->
                w.copy(kind = WhereaboutsKind.UNKNOWN, markerId = null, note = tr("Opvangplek is opgeheven"))
            w.kind == WhereaboutsKind.WITH_PERSON && w.withPersonId !in people ->
                w.copy(kind = WhereaboutsKind.UNKNOWN, withPersonId = null, note = tr("Persoon staat niet meer in de app"))
            else -> w
        }

        fun whereaboutsText(w: Whereabouts): String {
            val base = when (w.kind) {
                WhereaboutsKind.MARKER -> markers[w.markerId]?.let { it.name.ifBlank { MarkerKinds.byId(it.kind).label } } ?: tr("opvangplek")
                WhereaboutsKind.WITH_PERSON -> tr("bij %s", people[w.withPersonId]?.name ?: tr("iemand"))
                WhereaboutsKind.ADDRESS -> w.address?.label ?: tr("ander adres")
                else -> Labels.whereabouts(w.kind).lowercase()
            }
            return base + if (w.note.isNotBlank()) " (${w.note})" else ""
        }

        fun freeze(): CommunityState {
            val frozenPackages = packages.map { (pkg, by) ->
                val superseded = packages.any { (other, _) ->
                    other.packageId != pkg.packageId && other.createdAt > pkg.createdAt && sameArea(pkg, other)
                }
                MapPackage(pkg, by, superseded)
            }
            val openTask = { id: String -> id in tasks && tasks[id]!!.completedAt == null }
            val frozenPeople = people.mapValues { (_, p) ->
                Person(
                    p.id, p.given, p.family, p.group, p.vulnerabilities,
                    p.addressKey?.let { addresses[it] }?.let { AddressRef(it.key, it.label, it.lat, it.lon) },
                    p.health, p.contact, resolvedWhereabouts(p.whereabouts),
                    p.needs.values.map { Need(it.id, p.id, it.category, it.text, it.at, it.by, openTask(needTaskId(it.id))) },
                    p.history.toList(),
                    memberPerson.entries.firstOrNull { it.value == p.id }?.key,
                    p.createdAt, p.createdBy,
                )
            }
            val byAddress = frozenPeople.values.filter { it.address != null }.groupBy { it.address!!.key }
            val frozenAddresses = byAddress.mapValues { (key, rs) -> freezeAddress(addresses[key]!!, rs, frozenPeople) }
            return CommunityState(
                communityId = communityId,
                name = name,
                members = members.mapValues { (_, m) -> Member(m.id, m.name, m.role, m.invitedBy, m.addedAt, m.revokedAt, m.revokedBy) },
                people = frozenPeople,
                addresses = frozenAddresses,
                markers = markers.toMap(),
                tasks = tasks.values.mapNotNull { t -> freezeTask(t, frozenPeople, frozenAddresses) }.associateBy { it.id },
                activity = activity.toList(),
                weather = weather,
                weatherFetchedBy = weatherBy,
                mapPackages = frozenPackages,
                settings = settings,
                dataClearedAt = dataClearedAt,
                mergedPeople = merged.keys.associateWith(::resolve),
                announcements = announcements.values.map {
                    Announcement(it.id, it.text, it.at, it.by, it.validUntil, it.withdrawnAt, it.withdrawnBy, it.received.toSet())
                },
                internet = freezeInternet(),
            )
        }

        fun freezeInternet(): InternetState {
            val frozen = epochs.values.map { InternetEpoch(it.id, it.createdAt, it.createdBy, it.keys.toMap()) }
            val current = frozen.lastOrNull()
            val missing = if (current == null) emptyList() else
                members.values.filter { it.revokedAt == null && it.id in boxKeys && it.id !in current.keys }.map { it.id }
            return InternetState(internetEnabled, relays, relaysTestedAt, boxKeys.toMap(), frozen, lastRevokedAt, missing)
        }
    }

    /** Bewoondheid, aanwezigen en ernst van een adres (design D5). */
    private fun freezeAddress(a: MAddress, rs: List<Person>, all: Map<String, Person>): Address {
        fun isHere(p: Person) = when (p.whereabouts.kind) {
            WhereaboutsKind.HOME -> p.address?.key == a.key
            WhereaboutsKind.WITH_PERSON -> all[p.whereabouts.withPersonId]?.address?.key == a.key
            WhereaboutsKind.ADDRESS -> p.whereabouts.address?.key == a.key
            else -> false
        }
        val present = all.values.filter(::isHere)
        val occupancy = when {
            present.isNotEmpty() -> Occupancy.INHABITED
            rs.all { it.whereabouts.knownAway } -> Occupancy.ABANDONED
            rs.any { it.whereabouts.knownAway } -> Occupancy.PARTLY_KNOWN
            else -> Occupancy.UNKNOWN
        }
        var severity = rs.maxOf { it.severity }
        if (a.safety == Safety.UNSAFE) {
            severity = maxOf(severity, if (present.isNotEmpty()) Severity.CRITICAL else Severity.WARNING)
        }
        return Address(
            a.key, a.label, a.lat, a.lon, a.safety, rs.map { it.id }, present.map { it.id }, occupancy, severity,
            a.photos.toList(), a.history.toList(),
        )
    }

    /** Taak met actuele titel en locatie; taken van verdwenen adressen of personen vallen weg. */
    private fun Projection.freezeTask(t: MTask, ppl: Map<String, Person>, adr: Map<String, Address>): Task? {
        var title = t.title
        var lat = t.lat
        var lon = t.lon
        when (t.kind) {
            TaskKind.STATUS_CHECK -> {
                val a = adr[t.addressKey] ?: return null
                title = statusTitle(a, ppl)
                lat = a.lat; lon = a.lon
            }
            TaskKind.NEED -> {
                val p = ppl[t.personId] ?: return null
                title = "${t.title} — ${p.name}"
                position(p, ppl)?.let { (la, lo) -> lat = la; lon = lo }
            }
            TaskKind.COMMUNITY -> Unit
        }
        return Task(
            t.id, t.kind, title, t.description, t.addressKey, t.personId, lat, lon, t.createdAt, t.createdBy,
            t.priority, t.maxHelpers, t.helpers.toList(), t.updates.toList(), t.completedAt, t.completedBy,
            t.completionNote,
            t.statusRequests.values.map { StatusRequest(it.id, it.at, it.by, it.recipients, it.received.toSet(), it.answered.toSet()) },
            t.pendingAssignments.toSet(), t.openSince, t.lastActivity,
        )
    }

    /** Waar een persoon nu te vinden is: verblijfplaats met positie, anders het woonadres (design D7). */
    private fun Projection.position(p: Person, ppl: Map<String, Person>): Pair<Double, Double>? {
        val w = p.whereabouts
        return when (w.kind) {
            WhereaboutsKind.MARKER -> markers[w.markerId]?.let { it.lat to it.lon }
            WhereaboutsKind.WITH_PERSON -> ppl[w.withPersonId]?.address?.let { it.lat to it.lon }
            WhereaboutsKind.ADDRESS -> w.address?.let { it.lat to it.lon }
            else -> null
        } ?: p.address?.let { it.lat to it.lon }
    }

    /** "Status opnemen: familie Jansen"; zonder familienamen het adres. */
    fun statusTitle(a: Address, ppl: Map<String, Person>): String {
        val families = a.residents.mapNotNull { ppl[it]?.familyName?.takeIf(String::isNotBlank) }.distinctBy { it.lowercase() }
        return tr("Status opnemen: ") + if (families.isNotEmpty()) tr("familie %s", families.joinToString(" / ")) else a.label
    }

    /** Twee pakketten beslaan "hetzelfde gebied" als de overlap minstens de helft van het kleinste is. */
    fun sameArea(a: MapPackagePublished, b: MapPackagePublished): Boolean {
        val inter = a.bbox.intersection(b.bbox) ?: return false
        val smaller = minOf(a.bbox.area(), b.bbox.area())
        return smaller > 0 && inter.area() >= 0.5 * smaller
    }

    fun statusTaskId(addressKey: String) = "status:$addressKey"
    fun needTaskId(needId: String) = "need:$needId"

    /** Standaardomschrijving van de taak "Status opnemen" die bij elk nieuw adres ontstaat. */
    val STATUS_CHECK_DESCRIPTION: String get() =
        tr("Ga langs (of bel) en vul per bewoner in: contact, gezondheid, waar is … nu? en hulpvragen. Klaar zodra iedere bewoner gesproken is.")
}
