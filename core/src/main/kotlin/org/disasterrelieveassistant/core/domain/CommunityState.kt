package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.BBox
import org.disasterrelieveassistant.core.event.BlobRef
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.core.event.MapPackagePublished
import org.disasterrelieveassistant.core.event.PhotoRef
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.WeatherFetched

/** Afgeleide toestand van de community: de projectie over het eventlog (design D1, D2, D12). */
data class CommunityState(
    val communityId: String?,
    val name: String?,
    val members: Map<String, Member>,
    val houses: Map<String, House>,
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
) {
    val activeMembers: List<Member> get() = members.values.filter { !it.isRevoked }
    val admins: List<Member> get() = activeMembers.filter { it.role == Role.ADMIN }

    fun isAdmin(memberId: String) = members[memberId]?.let { it.role == Role.ADMIN && !it.isRevoked } == true
    fun isMember(memberId: String) = members[memberId]?.isRevoked == false
    fun memberName(memberId: String?) = memberId?.let { members[it]?.name } ?: "onbekend"

    /** Taken waarop [memberId] actief is aangemeld (telt voor de WIP-limiet). */
    fun activeTasksOf(memberId: String): List<Task> =
        tasks.values.filter { it.status != TaskStatus.DONE && memberId in it.helpers }

    /** Toewijzingen waarover [memberId] nog moet beslissen (boven de WIP-limiet). */
    fun pendingAssignmentsOf(memberId: String): List<Task> =
        tasks.values.filter { memberId in it.pendingAssignments && it.status != TaskStatus.DONE }

    /** Kaartpakketten die niet zijn vervangen door een nieuwer pakket van (grotendeels) hetzelfde gebied. */
    val activeMapPackages: List<MapPackage> get() = mapPackages.filter { !it.superseded }

    companion object {
        val EMPTY = CommunityState(null, null, emptyMap(), emptyMap(), emptyMap(), emptyMap(), emptyList(), null, null, emptyList(), Settings())
    }
}

data class Settings(
    val meteoAlarmCountry: String? = null,
    val meteoAlarmRegion: String? = null,
    val meteoAlarmRegionName: String? = null,
    val location: CommunityLocation? = null,
)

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

data class Contact(val at: Long, val by: String)

data class HistoryEntry(val at: Hlc, val author: String, val text: String)

data class Person(val id: String, val houseId: String, val name: String, val health: Health, val notes: String)

data class HelpItem(val id: String, val houseId: String, val text: String, val at: Long, val by: String)

data class Photo(val id: String, val ref: PhotoRef, val caption: String, val at: Long, val by: String)

enum class Severity(val rank: Int) { OK(0), EVACUATED(1), UNKNOWN(2), WARNING(3), DECEASED(4), CRITICAL(5) }

data class House(
    val id: String,
    val lat: Double,
    val lon: Double,
    val address: String,
    val group: Int,
    val safety: Safety,
    val lastContact: Contact?,
    val persons: List<Person>,
    val helpRequests: List<HelpItem>,
    val helpOffers: List<HelpItem>,
    val photos: List<Photo>,
    val history: List<HistoryEntry>,
    val createdBy: String,
    val createdAt: Long,
) {
    /** Meest ernstige status van huis en bewoners, voor het kaarticoon. */
    val severity: Severity
        get() {
            val healths = persons.map { it.health }
            return when {
                safety == Safety.UNSAFE || Health.SERIOUSLY_INJURED in healths || Health.MISSING in healths -> Severity.CRITICAL
                Health.DECEASED in healths -> Severity.DECEASED
                Health.LIGHTLY_INJURED in healths || helpRequests.isNotEmpty() -> Severity.WARNING
                safety == Safety.UNKNOWN || Health.UNKNOWN in healths -> Severity.UNKNOWN
                safety == Safety.EVACUATED -> Severity.EVACUATED
                else -> Severity.OK
            }
        }

    /** Familienamen van de bewoners (meerdere gezinnen gescheiden door " / "), leeg als er geen bewoners zijn. */
    val familyName: String
        get() = persons.map { NameParser.familyName(it.name) }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.joinToString(" / ")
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

enum class TaskKind { STATUS_CHECK, HELP_REQUEST, COMMUNITY }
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
    val houseId: String?,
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
}

enum class ActivityCategory { TASK, MAP, HOUSE, MEMBERS }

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
    val houseId: String? = null,
    val markerId: String? = null,
)

data class MapPackage(val event: MapPackagePublished, val publishedBy: String, val superseded: Boolean) {
    val id get() = event.packageId
    val bbox: BBox get() = event.bbox
    val blobs: List<BlobRef> get() = listOfNotNull(event.overview, event.addresses, event.detail)
}

const val WIP_LIMIT = 2
const val DEFAULT_MAX_HELPERS = 2
