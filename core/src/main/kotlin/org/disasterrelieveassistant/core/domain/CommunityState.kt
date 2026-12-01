package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.BBox
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.core.event.MapPackagePublished
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.PhotoRef
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.WeatherFetched
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.disasterrelieveassistant.core.i18n.tr

/** Afgeleide toestand van de community: de projectie over het eventlog (design D1, D2, D12). */
data class CommunityState(
    val communityId: String?,
    val name: String?,
    val members: Map<String, Member>,
    /** Gemeenschapsleden (spec people). */
    val people: Map<String, Person>,
    /** Afgeleide adressen: alleen adressen waar minstens één persoon woont (design D2, D5). */
    val addresses: Map<String, Address>,
    val markers: Map<String, Marker>,
    val tasks: Map<String, Task>,
    /** Logboek voor de coordinator: alle doorgevoerde wijzigingen, oudste eerst. */
    val activity: List<Activity>,
    val weather: WeatherFetched?,
    val weatherFetchedBy: String?,
    val mapPackages: List<MapPackage>,
    val settings: Settings,
    /** Tijdstip van de laatste [org.disasterrelieveassistant.core.event.DataCleared], om lokale bestanden op te ruimen. */
    val dataClearedAt: Hlc? = null,
    /** Samengevoegde personen: dubbel -> persoon waarin die opging (spec people "Dubbele personen samenvoegen"). */
    val mergedPeople: Map<String, String> = emptyMap(),
    /** Mededelingen van coordinatoren, oudste eerst (spec announcements). */
    val announcements: List<Announcement> = emptyList(),
    /** Delen via internet: relays, sleutels per lid en internetsleutels. */
    val internet: InternetState = InternetState(),
) {
    val activeMembers: List<Member> get() = members.values.filter { !it.isRevoked }
    val admins: List<Member> get() = activeMembers.filter { it.role == Role.ADMIN }

    fun isAdmin(memberId: String) = members[memberId]?.let { it.role == Role.ADMIN && !it.isRevoked } == true
    fun isMember(memberId: String) = members[memberId]?.isRevoked == false
    fun memberName(memberId: String?) = memberId?.let { members[it]?.name } ?: "onbekend"
    fun personName(personId: String?) = personId?.let { people[it]?.name } ?: "onbekend"

    /** Persoon waaraan hulpverlener [memberId] gekoppeld is. */
    fun personOf(memberId: String): Person? = people.values.firstOrNull { it.linkedMember == memberId }

    /** Personen die op kaartpin [markerId] verblijven (spec map-markers). */
    fun peopleAt(markerId: String): List<Person> =
        people.values.filter { it.whereabouts.kind == WhereaboutsKind.MARKER && it.whereabouts.markerId == markerId }

    /** Taken waarop [memberId] actief is aangemeld (telt voor de takenlimiet). */
    fun activeTasksOf(memberId: String): List<Task> =
        tasks.values.filter { it.status != TaskStatus.DONE && memberId in it.helpers }

    /** Toewijzingen waarover [memberId] nog moet beslissen (boven de takenlimiet). */
    fun pendingAssignmentsOf(memberId: String): List<Task> =
        tasks.values.filter { memberId in it.pendingAssignments && it.status != TaskStatus.DONE }

    /** Kaartpakketten die niet zijn vervangen door een nieuwer pakket van (grotendeels) hetzelfde gebied. */
    val activeMapPackages: List<MapPackage> get() = mapPackages.filter { !it.superseded }

    companion object {
        val EMPTY = CommunityState(null, null, emptyMap(), emptyMap(), emptyMap(), emptyMap(), emptyMap(), emptyList(), null, null, emptyList(), Settings())
    }
}

data class Settings(
    val meteoAlarmCountry: String? = null,
    val meteoAlarmRegion: String? = null,
    val meteoAlarmRegionName: String? = null,
    val location: CommunityLocation? = null,
    val headquarters: HeadquartersRef? = null,
    /** Maximaal aantal taken tegelijk per hulpverlener (spec task-coordination "Takenlimiet"). */
    val taskLimit: Int = DEFAULT_TASK_LIMIT,
)

/** Een internetsleutel: [keys] is lid -> voor hem versleutelde sleutel. */
data class InternetEpoch(val id: String, val createdAt: Hlc, val createdBy: String, val keys: Map<String, String>)

/**
 * Delen via internet. Een nieuwe internetsleutel is nodig als er nog geen is of als iemand na de huidige zijn
 * toegang verloor ([needsRotation]); leden met een versleutelsleutel maar zonder internetsleutel staan in
 * [missingGrants]. Coordinator-telefoons handelen beide automatisch af.
 */
data class InternetState(
    /** Standaard uit: pas aan als een coordinator het voor de gemeenschap aanzet. */
    val enabled: Boolean = false,
    val relays: List<String> = emptyList(),
    val relaysTestedAt: Long? = null,
    val boxKeys: Map<String, String> = emptyMap(),
    /** Oudste eerst; de laatste is de huidige. */
    val epochs: List<InternetEpoch> = emptyList(),
    val lastRevokedAt: Hlc? = null,
    val missingGrants: List<String> = emptyList(),
) {
    val current: InternetEpoch? get() = epochs.lastOrNull()
    val needsRotation: Boolean get() = current.let { it == null || (lastRevokedAt != null && lastRevokedAt > it.createdAt) }
}

data class CommunityLocation(val lat: Double, val lon: Double, val label: String, val radiusKm: Double)

data class Member(
    val id: String,
    val name: String,
    val role: Role,
    val invitedBy: String?,
    val addedAt: Hlc,
    val revokedAt: Hlc?,
    val revokedBy: String?,
) {
    val isRevoked get() = revokedAt != null
}

data class Contact(val at: Hlc, val by: String, val kind: ContactKind)

data class HistoryEntry(val at: Hlc, val author: String, val text: String)


data class Photo(val id: String, val ref: PhotoRef, val caption: String, val at: Long, val by: String)

/**
 * Ernst van een persoon of adres, oplopend (vergelijken gaat op volgorde). [NEEDS] is gezond of onbekend met een open
 * hulpvraag, apart van [WARNING] (lichtgewond), zodat een hulpvraag niet als gewond gelezen wordt. Afgeleid, geen event.
 */
enum class Severity(val rank: Int) { OK(0), UNKNOWN(1), NEEDS(2), WARNING(3), DECEASED(4), CRITICAL(5) }

/** Waar een persoon nu is. [markerId], [withPersonId] of [address] horen bij de bijbehorende [kind]. */
data class Whereabouts(
    val kind: WhereaboutsKind,
    val markerId: String? = null,
    val withPersonId: String? = null,
    val address: AddressRef? = null,
    val note: String = "",
    val at: Hlc? = null,
    val by: String? = null,
) {
    /** Bekend dat de persoon niet op zijn woonadres is. */
    val knownAway get() = kind != WhereaboutsKind.UNKNOWN && kind != WhereaboutsKind.HOME

    companion object {
        val UNKNOWN = Whereabouts(WhereaboutsKind.UNKNOWN)
    }
}

/** Behoefte van een persoon; [open] zolang de taak [taskId] niet is afgerond. */
data class Need(val id: String, val personId: String, val category: NeedCategory, val text: String, val at: Hlc, val by: String, val open: Boolean) {
    val taskId get() = Projector.needTaskId(id)
}

/** Gemeenschapslid (spec people). */
data class Person(
    val id: String,
    val givenName: String,
    val familyName: String,
    val group: Int,
    val vulnerabilities: List<String>,
    /** Woonadres (actuele positie en label van het adres), of null. */
    val address: AddressRef?,
    val health: Health,
    val lastContact: Contact?,
    val whereabouts: Whereabouts,
    val needs: List<Need>,
    val history: List<HistoryEntry>,
    val linkedMember: String?,
    val createdAt: Hlc,
    val createdBy: String,
) {
    val name get() = NameParser.join(givenName, familyName)
    val groupLabel get() = groupLabel(group)
    /** Gekoppeld aan een hulpverlener (gebruiker van de app). */
    val isHelper get() = linkedMember != null
    val openNeeds get() = needs.filter { it.open }

    /** Laatste melding (of aanmaken) ouder dan [hours]: tijd voor "Hoe gaat het met jou?" (spec people "Zelf status doorgeven"). */
    /**
     * "Hoe gaat het met jou?" vragen: gezondheid nog onbekend (bijv. net toegetreden) of eigen melding verouderd
     * ([selfStatusStale]).
     */
    fun selfStatusDue(hours: Int, now: Long): Boolean = health == Health.UNKNOWN || selfStatusStale(hours, now)

    fun selfStatusStale(hours: Int, now: Long): Boolean = now - (lastContact?.at?.wall ?: createdAt.wall) > hours * 3_600_000L

    /** Ernstigste zorg (kleur in lijst en op de kaart). */
    val severity: Severity
        get() = when {
            health == Health.SERIOUSLY_INJURED || health == Health.MISSING -> Severity.CRITICAL
            health == Health.DECEASED -> Severity.DECEASED
            health == Health.LIGHTLY_INJURED -> Severity.WARNING
            openNeeds.isNotEmpty() -> Severity.NEEDS
            health == Health.UNKNOWN -> Severity.UNKNOWN
            else -> Severity.OK
        }

    companion object {
        /**
         * Groep 0 betekent "geen groep" (spec people). Het veld blijft een verplichte Int in de events, zodat oudere
         * versies personen zonder groep blijven lezen.
         */
        const val NO_GROUP = 0

        fun groupLabel(group: Int) = if (group == NO_GROUP) tr("Geen groep") else tr("Groep %s", group)
    }
}

/** Bewoondheid van een adres, afgeleid uit het verblijf van de bewoners (spec households). */
enum class Occupancy { INHABITED, ABANDONED, PARTLY_KNOWN, UNKNOWN }

/** Afgeleid adres: bestaat zolang er iemand woont (design D2, D5). */
data class Address(
    val key: String,
    val label: String,
    val lat: Double,
    val lon: Double,
    val safety: Safety,
    /** Bewoners (personen met dit woonadres). */
    val residents: List<String>,
    /** Personen die nu op dit adres zijn: bewoners thuis en logeerders. */
    val present: List<String>,
    val occupancy: Occupancy,
    val severity: Severity,
    val photos: List<Photo>,
    val history: List<HistoryEntry>,
) {
    val ref get() = AddressRef(key, label, lat, lon)
}

data class Marker(
    val id: String,
    val kind: String,
    val name: String,
    val text: String,
    val lat: Double,
    val lon: Double,
    val photo: PhotoRef?,
    val author: String,
    val at: Long,
)

enum class TaskKind { STATUS_CHECK, NEED, COMMUNITY }
enum class TaskStatus { NEW, OPEN, IN_PROGRESS, DONE }

data class TaskUpdate(val id: String, val text: String, val photo: PhotoRef?, val at: Hlc, val by: String)

data class StatusRequest(
    val id: String,
    val at: Hlc,
    val by: String,
    val recipients: List<String>,
    val received: Set<String>,
    val answered: Set<String>,
) {
    enum class Delivery { NOT_RECEIVED, RECEIVED, ANSWERED }

    fun deliveryOf(member: String) = when (member) {
        in answered -> Delivery.ANSWERED
        in received -> Delivery.RECEIVED
        else -> Delivery.NOT_RECEIVED
    }
}

data class Task(
    val id: String,
    val kind: TaskKind,
    val title: String,
    val description: String,
    /** Adres bij een taak "status opnemen". */
    val addressKey: String?,
    /** Persoon bij een behoeftetaak. */
    val personId: String?,
    val lat: Double?,
    val lon: Double?,
    val createdAt: Hlc,
    val createdBy: String,
    val priority: Int?,
    val maxHelpers: Int,
    val helpers: List<String>,
    val updates: List<TaskUpdate>,
    val completedAt: Hlc?,
    val completedBy: String?,
    val completionNote: String,
    val statusRequests: List<StatusRequest>,
    val pendingAssignments: Set<String>,
    /** Sinds wanneer de taak open staat zonder hulpverleners (laatste triage of afmelding); null als hij nooit open was. */
    val openSince: Hlc? = null,
    /**
     * Laatste teken van leven van de hulpverleners: oppakken, toewijzing, bericht of (bij "status opnemen") een
     * statuswijziging van een bewoner; null als niemand de taak ooit oppakte.
     */
    val lastActivity: Hlc? = null,
) {
    val status: TaskStatus
        get() = when {
            completedAt != null -> TaskStatus.DONE
            priority == null -> TaskStatus.NEW
            helpers.isEmpty() -> TaskStatus.OPEN
            else -> TaskStatus.IN_PROGRESS
        }

    val isOverbooked get() = status != TaskStatus.DONE && helpers.size > maxHelpers
    val isFull get() = helpers.size >= maxHelpers

    /** Hoe lang een opgepakte taak al zonder nieuws is (ms); null als de taak niet bezig is. */
    fun quietFor(now: Long): Long? =
        if (status != TaskStatus.IN_PROGRESS) null else maxOf(0L, now - (lastActivity ?: createdAt).wall)

    /** Bezig en al [TASK_QUIET_MINUTES] zonder nieuws: statusvraag aan de hulpverleners en een waarschuwing op de kaart. */
    fun isQuiet(now: Long): Boolean = (quietFor(now) ?: 0L) >= TASK_QUIET_MINUTES * 60_000L
}

/** Mededeling van een coordinator aan de hele gemeenschap (spec announcements). */
data class Announcement(
    val id: String,
    val text: String,
    val at: Hlc,
    val by: String,
    /** Tot wanneer de mededeling geldt (ms sinds epoch); null: tot hij wordt ingetrokken. */
    val validUntil: Long?,
    val withdrawnAt: Hlc?,
    val withdrawnBy: String?,
    /** Leden van wie de telefoon de mededeling heeft; de plaatser telt mee. */
    val received: Set<String>,
) {
    /** Niet ingetrokken en niet verlopen: staat op Nu en wordt gemeld. */
    fun isActive(now: Long) = withdrawnAt == null && (validUntil == null || validUntil > now)
}

enum class ActivityCategory { TASK, MAP, PEOPLE, MEMBERS }

/**
 * Regel in het logboek. [text] volgt op de naam van [author] ("Jan" + "plaatste een markering ..."); de verwijzingen
 * maken de regel aanklikbaar. Alleen events die de projectie werkelijk doorvoert komen erin, dus geen geweigerde of
 * dubbele wijzigingen.
 */
data class Activity(
    val at: Hlc,
    val author: String,
    val category: ActivityCategory,
    val text: String,
    val taskId: String? = null,
    val personId: String? = null,
    val addressKey: String? = null,
    val markerId: String? = null,
    /** Korte regel voor de geschiedenis van de taak ([taskId]), zonder de titel: "nam de taak op zich". */
    val taskNote: String? = null,
)

data class MapPackage(val event: MapPackagePublished, val publishedBy: String, val superseded: Boolean) {
    val id get() = event.packageId
    val bbox: BBox get() = event.bbox
    val blobs: List<BlobRef> get() = listOfNotNull(event.overview, event.addresses, event.detail)
}

const val DEFAULT_TASK_LIMIT = 2
const val MAX_TASK_LIMIT = 10
const val DEFAULT_MAX_HELPERS = 2
/** Na zoveel minuten zonder nieuws vraagt de app de hulpverleners van een bezige taak hoe het gaat. */
const val TASK_QUIET_MINUTES = 60
/** "Status opnemen" is direct op te pakken, zonder triage door de coordinator (design D5). */
/** Prioriteiten: 1 hoog, 2 gemiddeld, 3 laag (lager getal gaat voor). */
const val PRIORITY_HIGH = 1
const val PRIORITY_MEDIUM = 2
const val PRIORITY_LOW = 3

const val STATUS_CHECK_PRIORITY = PRIORITY_HIGH
const val STATUS_CHECK_MAX_HELPERS = 1
