package org.disasterrelieveassistant.core.event

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/** Alle eventtypes. De serialnaam is het `type` van het [Event]. */
@Serializable
sealed class EventBody

enum class Role { ADMIN, RESCUER }
enum class Safety { UNKNOWN, EVACUATED, SAFE, UNSAFE }
enum class Health { UNKNOWN, HEALTHY, LIGHTLY_INJURED, SERIOUSLY_INJURED, DECEASED, MISSING }

/** Verwijzing naar een content-addressed blob (design D6). */
@Serializable
data class BlobRef(val hash: String, val size: Long, val chunks: List<String>)

@Serializable
data class PhotoRef(val full: BlobRef, val preview: BlobRef, val takenAt: Long? = null)

@Serializable
data class BBox(val south: Double, val west: Double, val north: Double, val east: Double) {
    fun contains(lat: Double, lon: Double) = lat in south..north && lon in west..east
    fun area() = (north - south).coerceAtLeast(0.0) * (east - west).coerceAtLeast(0.0)
    fun intersection(o: BBox): BBox? {
        val s = maxOf(south, o.south); val n = minOf(north, o.north)
        val w = maxOf(west, o.west); val e = minOf(east, o.east)
        return if (s < n && w < e) BBox(s, w, n, e) else null
    }
}

@Serializable
data class PersonInit(val personId: String, val name: String)

// --- Community en lidmaatschap (spec community-identity) ---

@Serializable @SerialName("community_created")
data class CommunityCreated(val communityId: String, val name: String, val founderName: String) : EventBody()

@Serializable @SerialName("member_added")
data class MemberAdded(val member: String, val name: String) : EventBody()

@Serializable @SerialName("member_revoked")
data class MemberRevoked(val member: String) : EventBody()

@Serializable @SerialName("role_changed")
data class RoleChanged(val member: String, val role: Role) : EventBody()

@Serializable @SerialName("community_settings")
data class CommunitySettings(
    val meteoAlarmCountry: String? = null,
    val meteoAlarmRegion: String? = null,
    val meteoAlarmRegionName: String? = null,
) : EventBody()

/** Locatie van de gemeenschap: middelpunt voor kaartdownload en weerbericht (spec community-identity). */
@Serializable @SerialName("community_location_set")
data class CommunityLocationSet(val lat: Double, val lon: Double, val label: String, val radiusKm: Double) : EventBody()

// --- Huizen en personen (spec households) ---

@Serializable @SerialName("house_created")
data class HouseCreated(
    val houseId: String,
    val lat: Double,
    val lon: Double,
    val address: String,
    val group: Int,
    val persons: List<PersonInit>,
) : EventBody()

@Serializable @SerialName("house_location_set")
data class HouseLocationSet(val houseId: String, val lat: Double, val lon: Double, val address: String) : EventBody()

@Serializable @SerialName("house_group_set")
data class HouseGroupSet(val houseId: String, val group: Int) : EventBody()

@Serializable @SerialName("house_safety_set")
data class HouseSafetySet(val houseId: String, val safety: Safety) : EventBody()

@Serializable @SerialName("house_contact")
data class HouseContact(val houseId: String, val note: String = "") : EventBody()

@Serializable @SerialName("person_added")
data class PersonAdded(val houseId: String, val personId: String, val name: String) : EventBody()

@Serializable @SerialName("person_renamed")
data class PersonRenamed(val personId: String, val name: String) : EventBody()

@Serializable @SerialName("person_health_set")
data class PersonHealthSet(val personId: String, val health: Health) : EventBody()

@Serializable @SerialName("person_notes_set")
data class PersonNotesSet(val personId: String, val notes: String) : EventBody()

@Serializable @SerialName("person_removed")
data class PersonRemoved(val personId: String) : EventBody()

@Serializable @SerialName("help_request_added")
data class HelpRequestAdded(val requestId: String, val houseId: String, val text: String) : EventBody()

@Serializable @SerialName("help_offer_added")
data class HelpOfferAdded(val offerId: String, val houseId: String, val text: String) : EventBody()

@Serializable @SerialName("help_offer_removed")
data class HelpOfferRemoved(val offerId: String) : EventBody()

@Serializable @SerialName("house_photo_added")
data class HousePhotoAdded(val photoId: String, val houseId: String, val photo: PhotoRef, val caption: String = "") : EventBody()

@Serializable @SerialName("houses_merged")
data class HousesMerged(val keepId: String, val mergedId: String) : EventBody()

// --- Kaartmarkeringen (spec map-markers) ---

@Serializable @SerialName("marker_added")
data class MarkerAdded(
    val markerId: String,
    val kind: String,
    val name: String,
    val text: String,
    val lat: Double,
    val lon: Double,
    val photo: PhotoRef? = null,
) : EventBody()

@Serializable @SerialName("marker_text_set")
data class MarkerTextSet(val markerId: String, val text: String) : EventBody()

@Serializable @SerialName("marker_removed")
data class MarkerRemoved(val markerId: String) : EventBody()

// --- Taken (spec task-coordination) ---

@Serializable @SerialName("task_created")
data class TaskCreated(
    val taskId: String,
    val title: String,
    val description: String,
    val lat: Double? = null,
    val lon: Double? = null,
) : EventBody()

/** Omschrijving (notitie van de coordinator) van een taak van elk type; vervangt de vorige. */
@Serializable @SerialName("task_description_set")
data class TaskDescriptionSet(val taskId: String, val description: String) : EventBody()

@Serializable @SerialName("task_triaged")
data class TaskTriaged(val taskId: String, val priority: Int, val maxHelpers: Int) : EventBody()

@Serializable @SerialName("task_joined")
data class TaskJoined(val taskId: String) : EventBody()

@Serializable @SerialName("task_left")
data class TaskLeft(val taskId: String) : EventBody()

@Serializable @SerialName("task_assigned")
data class TaskAssigned(val taskId: String, val member: String) : EventBody()

/** Antwoord van de hulpverlener op een toewijzing boven de WIP-limiet. */
@Serializable @SerialName("assignment_resolved")
data class AssignmentResolved(val taskId: String, val returnedTaskId: String? = null) : EventBody()

@Serializable @SerialName("task_update")
data class TaskUpdatePosted(val taskId: String, val updateId: String, val text: String, val photo: PhotoRef? = null) : EventBody()

@Serializable @SerialName("task_completed")
data class TaskCompleted(val taskId: String, val note: String = "") : EventBody()

@Serializable @SerialName("status_requested")
data class StatusRequested(val taskId: String, val requestId: String) : EventBody()

@Serializable @SerialName("status_request_received")
data class StatusRequestReceived(val requestId: String) : EventBody()

// --- Weer (spec weather-info) ---

@Serializable
data class WeatherHour(val time: Long, val temperature: Double?, val precipitation: Double?, val windSpeed: Double?, val windGusts: Double?, val weatherCode: Int?)

@Serializable
data class WeatherDay(val date: String, val tempMin: Double?, val tempMax: Double?, val precipitationSum: Double?, val windMax: Double?, val weatherCode: Int?, val sunrise: String?, val sunset: String?)

@Serializable
data class WeatherWarning(
    val id: String,
    val event: String,
    val severity: String,
    val areaName: String,
    val areaCode: String,
    val onset: Long?,
    val expires: Long?,
    val title: String,
    /** CAP-polygoon "lat,lon lat,lon ..." als de feed die geeft; anders leeg en geldt [areaCode]. */
    val polygon: String = "",
)

@Serializable @SerialName("weather_fetched")
data class WeatherFetched(
    val lat: Double,
    val lon: Double,
    val fetchedAt: Long,
    val hours: List<WeatherHour>,
    val days: List<WeatherDay>,
    val warnings: List<WeatherWarning>,
    val warningsFetched: Boolean,
    val source: String,
) : EventBody()

// --- Kaartpakketten (spec offline-map) ---

@Serializable @SerialName("map_package")
data class MapPackagePublished(
    val packageId: String,
    val name: String,
    val bbox: BBox,
    val createdAt: Long,
    val overview: BlobRef,
    val detail: BlobRef?,
    val addresses: BlobRef?,
    val source: String,
) : EventBody()

// --- Beheer ---

/** Categorieën voor [DataCleared]. Als tekst opgeslagen zodat een onbekende categorie het event niet onleesbaar maakt. */
object DataCategory {
    const val MAP = "map"
    const val WEATHER = "weather"
    const val TASKS = "tasks"
    const val MARKERS = "markers"
    const val HOUSES = "houses"
    const val ACTIVITY = "activity"
}

/**
 * Coordinator wist data voor de hele gemeenschap: alles van de gekozen [categories] dat in de totale volgorde vóór
 * dit event ligt, verdwijnt uit de projectie. Wat daarna wordt toegevoegd blijft gewoon zichtbaar.
 */
@Serializable @SerialName("data_cleared")
data class DataCleared(val categories: List<String>) : EventBody()

object EventCodec {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    fun encodeBody(body: EventBody): String = json.encodeToString(EventBody.serializer(), body)

    fun decodeBody(text: String): EventBody = json.decodeFromString(EventBody.serializer(), text)

    fun typeOf(body: EventBody): String =
        serializer(body::class.java).descriptor.serialName
}
