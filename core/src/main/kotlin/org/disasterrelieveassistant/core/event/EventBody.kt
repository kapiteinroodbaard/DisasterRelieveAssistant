package org.disasterrelieveassistant.core.event

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/** Alle eventtypes. De serialnaam is het `type` van het [Event]. */
@Serializable
sealed class EventBody

enum class Role { ADMIN, RESCUER }
/** Veiligheid van een pand (spec households). Of mensen geëvacueerd zijn volgt uit hun verblijf. */
enum class Safety { UNKNOWN, SAFE, UNSAFE }
enum class Health { UNKNOWN, HEALTHY, LIGHTLY_INJURED, SERIOUSLY_INJURED, DECEASED, MISSING }

/** Hoe er contact was met een persoon (spec people). */
enum class ContactKind { SEEN, CALLED, VIA_OTHER, SELF }

/** Soort verblijfplaats van een persoon (spec people). */
enum class WhereaboutsKind { UNKNOWN, HOME, MARKER, WITH_PERSON, ADDRESS, AWAY_UNKNOWN }

enum class NeedCategory { MEDICAL, MEDICATION, WATER_FOOD, SHELTER, TRANSPORT, OTHER }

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

/**
 * Verwijzing naar een adres (design D1, D2): [key] groepeert bewoners, label en positie reizen mee zodat het adres
 * zonder apart event kan ontstaan.
 */
@Serializable
data class AddressRef(val key: String, val label: String, val lat: Double, val lon: Double)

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

/** Hoofdkwartier van de gemeenschap, duidelijk zichtbaar op de kaart. */
@Serializable
data class HeadquartersRef(val name: String, val label: String, val lat: Double, val lon: Double)

/** Hoofdkwartier instellen of (met null) weghalen; alleen door een beheerder. */
@Serializable @SerialName("headquarters_set")
data class HeadquartersSet(val headquarters: HeadquartersRef?) : EventBody()

/** Nieuwe naam van de community; alleen door een beheerder (spec community-identity "Communitynaam wijzigen"). */
@Serializable @SerialName("community_renamed")
data class CommunityRenamed(val name: String) : EventBody()

/** Takenlimiet: maximaal aantal taken tegelijk per hulpverlener; alleen door een beheerder (spec task-coordination). */
@Serializable @SerialName("task_limit_set")
data class TaskLimitSet(val limit: Int) : EventBody()

// --- Mensen en adressen (spec people, households) ---

@Serializable @SerialName("person_added")
data class PersonAdded(
    val personId: String,
    val givenName: String,
    val familyName: String,
    val group: Int,
    val vulnerabilities: List<String> = emptyList(),
    val address: AddressRef? = null,
) : EventBody()

/** Vervangt naam, groep en kwetsbaarheden (niet het adres). */
@Serializable @SerialName("person_details_set")
data class PersonDetailsSet(
    val personId: String,
    val givenName: String,
    val familyName: String,
    val group: Int,
    val vulnerabilities: List<String> = emptyList(),
) : EventBody()

@Serializable @SerialName("person_address_set")
data class PersonAddressSet(val personId: String, val address: AddressRef?) : EventBody()

/** Alleen door een beheerder. */
@Serializable @SerialName("person_removed")
data class PersonRemoved(val personId: String) : EventBody()

/**
 * Alleen door een coordinator: [personId] is dubbel ingevoerd en gaat op in [intoPersonId]. De nieuwste status per
 * soort, hulpvragen, geschiedenis en koppeling gaan over; latere events over [personId] (van telefoons die het
 * samenvoegen nog niet kenden) gelden voor [intoPersonId]. Oudere versies negeren dit event en tonen beide personen.
 */
@Serializable @SerialName("person_merged")
data class PersonMerged(val personId: String, val intoPersonId: String) : EventBody()

@Serializable @SerialName("person_contact")
data class PersonContact(val personId: String, val kind: ContactKind, val note: String = "") : EventBody()

/** Geldt ook als contact (gezien), of als contact via een ander als [via] waar is (design D4). */
@Serializable @SerialName("person_health_set")
data class PersonHealthSet(val personId: String, val health: Health, val via: Boolean = false) : EventBody()

@Serializable @SerialName("person_whereabouts_set")
data class PersonWhereaboutsSet(
    val personId: String,
    val kind: WhereaboutsKind,
    val markerId: String? = null,
    val withPersonId: String? = null,
    val address: AddressRef? = null,
    val note: String = "",
    val via: Boolean = false,
) : EventBody()

@Serializable @SerialName("need_added")
data class NeedAdded(val needId: String, val personId: String, val category: NeedCategory, val text: String) : EventBody()

/** Behoefte vervalt (situatie veranderd of ten onrechte gemeld); de bijbehorende taak verdwijnt mee. */
@Serializable @SerialName("need_removed")
data class NeedRemoved(val needId: String) : EventBody()

/** Vervallen (hulpaanbod is uit de app, 2.9): blijft leesbaar voor oude logs, de projector negeert het. */
@Serializable @SerialName("offer_added")
data class OfferAdded(val offerId: String, val personId: String, val text: String) : EventBody()

@Serializable @SerialName("offer_removed")
data class OfferRemoved(val offerId: String) : EventBody()

@Serializable @SerialName("address_safety_set")
data class AddressSafetySet(val key: String, val safety: Safety) : EventBody()

@Serializable @SerialName("address_photo_added")
data class AddressPhotoAdded(val photoId: String, val key: String, val photo: PhotoRef, val caption: String = "") : EventBody()

/** Positie of label van een adres corrigeren, voor alle bewoners. */
@Serializable @SerialName("address_corrected")
data class AddressCorrected(val key: String, val label: String, val lat: Double, val lon: Double) : EventBody()

/** Hulpverlener koppelen aan een persoon (of ontkoppelen met null); door het lid zelf of een beheerder. */
@Serializable @SerialName("member_person_linked")
data class MemberPersonLinked(val member: String, val personId: String?) : EventBody()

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

/** De coordinator haalt een hulpverlener (of zichzelf) van een taak. */
@Serializable @SerialName("task_unassigned")
data class TaskUnassigned(val taskId: String, val member: String) : EventBody()

/** Antwoord van de hulpverlener op een toewijzing boven de takenlimiet. */
@Serializable @SerialName("assignment_resolved")
data class AssignmentResolved(val taskId: String, val returnedTaskId: String? = null) : EventBody()

@Serializable @SerialName("task_update")
data class TaskUpdatePosted(val taskId: String, val updateId: String, val text: String, val photo: PhotoRef? = null) : EventBody()

@Serializable @SerialName("task_completed")
data class TaskCompleted(val taskId: String, val note: String = "") : EventBody()

/** Coordinator zet een afgeronde taak terug naar open; aangemelde hulpverleners blijven aangemeld. */
@Serializable @SerialName("task_reopened")
data class TaskReopened(val taskId: String) : EventBody()

@Serializable @SerialName("status_requested")
data class StatusRequested(val taskId: String, val requestId: String) : EventBody()

@Serializable @SerialName("status_request_received")
data class StatusRequestReceived(val requestId: String) : EventBody()

// --- Mededelingen (spec announcements) ---

/**
 * Alleen door een coordinator: mededeling aan de hele gemeenschap. [validUntil] (ms sinds epoch) laat hem vanzelf
 * verlopen; zonder geldt hij tot hij wordt ingetrokken.
 */
@Serializable @SerialName("announcement_posted")
data class AnnouncementPosted(val announcementId: String, val text: String, val validUntil: Long? = null) : EventBody()

/** Alleen door een coordinator. */
@Serializable @SerialName("announcement_withdrawn")
data class AnnouncementWithdrawn(val announcementId: String) : EventBody()

/** Automatisch door elke telefoon die de mededeling binnenkrijgt, zodat de coordinator ziet wie hem heeft. */
@Serializable @SerialName("announcement_received")
data class AnnouncementReceived(val announcementId: String) : EventBody()

// --- Weer (spec weather-info) ---

/** [windDirection]: graden waar de wind vandaan komt (0 = noord); `null` in weerberichten van vóór 2.25. */
@Serializable
data class WeatherHour(val time: Long, val temperature: Double?, val precipitation: Double?, val windSpeed: Double?, val windGusts: Double?, val weatherCode: Int?, val windDirection: Int? = null)

@Serializable
data class WeatherDay(val date: String, val tempMin: Double?, val tempMax: Double?, val precipitationSum: Double?, val windMax: Double?, val weatherCode: Int?, val sunrise: String?, val sunset: String?, val windDirection: Int? = null)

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
    /** MeteoAlarm-regio uit de link (`geocode=EMMA_ID:BE007`), als [areaCode] een andere code (bijv. NUTS2) is. */
    val emmaId: String = "",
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
    /** Mensen, adressen, koppelingen en hun taken. */
    const val PEOPLE = "people"
    const val ACTIVITY = "activity"
}

/**
 * Coordinator wist data voor de hele gemeenschap: alles van de gekozen [categories] dat in de totale volgorde vóór
 * dit event ligt, verdwijnt uit de projectie. Wat daarna wordt toegevoegd blijft gewoon zichtbaar.
 */
@Serializable @SerialName("data_cleared")
data class DataCleared(val categories: List<String>) : EventBody()

// --- Delen via internet (Nostr-relays als postbus) ---

/** Publieke X25519-sleutel van een lid (base64), waarmee coordinatoren de internetsleutel voor hem versleutelen. */
@Serializable @SerialName("member_box_key")
data class MemberBoxKey(val publicKey: String) : EventBody()

/**
 * Internetsleutel [epoch] voor leden: [keys] is lid -> sleutel versleuteld met zijn [MemberBoxKey] (base64). Het eerste
 * event van een epoch maakt hem aan, latere voegen ontvangers toe. Alleen door een coordinator.
 */
@Serializable @SerialName("internet_key")
data class InternetKeyGranted(val epoch: String, val keys: Map<String, String>) : EventBody()

/** Delen via internet voor de hele gemeenschap aan of uit (standaard uit). Alleen door een coordinator. */
@Serializable @SerialName("internet_sharing_set")
data class InternetSharingSet(val enabled: Boolean) : EventBody()

/** Relays (wss-adressen) waar de gemeenschap via internet gegevens uitwisselt. Alleen door een coordinator. */
@Serializable @SerialName("relays_set")
data class RelaysSet(val relays: List<String>, val testedAt: Long) : EventBody()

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
