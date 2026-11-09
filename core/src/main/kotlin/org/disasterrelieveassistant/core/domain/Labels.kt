package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.WhereaboutsKind

/** Nederlandse labels voor de vaste waarden. */
object Labels {
    fun safety(s: Safety) = when (s) {
        Safety.UNKNOWN -> "Onbekend"
        Safety.SAFE -> "Veilig"
        Safety.UNSAFE -> "Onveilig"
    }

    fun health(h: Health) = when (h) {
        Health.UNKNOWN -> "Onbekend"
        Health.HEALTHY -> "Gezond"
        Health.LIGHTLY_INJURED -> "Lichtgewond"
        Health.SERIOUSLY_INJURED -> "Zwaargewond"
        Health.DECEASED -> "Overleden"
        Health.MISSING -> "Vermist"
    }

    fun contact(k: ContactKind) = when (k) {
        ContactKind.SEEN -> "Contact gehad"
        ContactKind.CALLED -> "Gebeld"
        ContactKind.VIA_OTHER -> "Via een ander"
        ContactKind.SELF -> "Zelf doorgegeven"
    }

    fun whereabouts(w: WhereaboutsKind) = when (w) {
        WhereaboutsKind.UNKNOWN -> "Onbekend"
        WhereaboutsKind.HOME -> "Thuis"
        WhereaboutsKind.MARKER -> "Opvangplek"
        WhereaboutsKind.WITH_PERSON -> "Bij iemand"
        WhereaboutsKind.ADDRESS -> "Ander adres"
        WhereaboutsKind.AWAY_UNKNOWN -> "Weg, onbekend waar"
    }

    fun need(c: NeedCategory) = when (c) {
        NeedCategory.MEDICAL -> "Medisch"
        NeedCategory.MEDICATION -> "Medicatie"
        NeedCategory.WATER_FOOD -> "Water en voedsel"
        NeedCategory.SHELTER -> "Onderdak"
        NeedCategory.TRANSPORT -> "Vervoer"
        NeedCategory.OTHER -> "Overig"
    }

    fun occupancy(o: Occupancy) = when (o) {
        Occupancy.INHABITED -> "Bewoond"
        Occupancy.ABANDONED -> "Verlaten"
        Occupancy.PARTLY_KNOWN -> "Deels bekend"
        Occupancy.UNKNOWN -> "Onbekend"
    }

    fun role(r: Role) = when (r) {
        Role.ADMIN -> "Coordinator"
        Role.RESCUER -> "Hulpverlener"
    }

    fun taskStatus(s: TaskStatus) = when (s) {
        TaskStatus.NEW -> "Nog beoordelen"
        TaskStatus.OPEN -> "Wacht op iemand"
        TaskStatus.IN_PROGRESS -> "Bezig"
        TaskStatus.DONE -> "Klaar"
    }

    fun taskKind(k: TaskKind) = when (k) {
        TaskKind.STATUS_CHECK -> "Status opnemen"
        TaskKind.NEED -> "Behoefte"
        TaskKind.COMMUNITY -> "Taak"
    }

    fun priority(p: Int?) = when (p) {
        null -> "Geen prioriteit"
        // Woorden zonder code "P1" (spec task-coordination "Prioriteit en maximum aantal hulpverleners").
        1 -> "Levensbedreigend"
        2 -> "Hoog"
        3 -> "Gemiddeld"
        4 -> "Laag"
        else -> "Zeer laag"
    }
}

/** Vaste lijst kaartmarkeringen (design D13). */
data class MarkerKind(val id: String, val label: String, val category: String)

object MarkerKinds {
    val all = listOf(
        MarkerKind("fire", "Brand", "Gevaar"),
        MarkerKind("gas", "Gaslek / gaslucht", "Gevaar"),
        MarkerKind("collapse_risk", "Instortingsgevaar", "Gevaar"),
        MarkerKind("power_lines", "Hoogspanning / losse kabels", "Gevaar"),
        MarkerKind("chemical", "Chemisch gevaar", "Gevaar"),
        MarkerKind("flood", "Staat onder water", "Gevaar"),
        MarkerKind("road_closed", "Weg afgesloten", "Bereikbaarheid"),
        MarkerKind("road_difficult", "Weg begaanbaar met moeite", "Bereikbaarheid"),
        MarkerKind("bridge_collapsed", "Brug ingestort", "Bereikbaarheid"),
        MarkerKind("bridge_ok", "Brug begaanbaar", "Bereikbaarheid"),
        MarkerKind("tree_down", "Omgevallen boom", "Bereikbaarheid"),
        MarkerKind("debris", "Puin op de weg", "Bereikbaarheid"),
        MarkerKind("charging", "Oplaadplek telefoon", "Voorzieningen"),
        MarkerKind("water", "Drinkwater", "Voorzieningen"),
        MarkerKind("food", "Voedseldistributie", "Voorzieningen"),
        MarkerKind("shelter", "Onderdak / opvang", "Voorzieningen"),
        MarkerKind("first_aid", "EHBO-post", "Voorzieningen"),
        MarkerKind("toilet", "Toilet", "Voorzieningen"),
        MarkerKind("wifi", "Wifi-punt (sync)", "Voorzieningen"),
        MarkerKind("coordination", "Coordinatiecentrum", "Organisatie"),
        MarkerKind("checkpoint", "Checkpoint", "Organisatie"),
        MarkerKind("assembly", "Verzamelpunt", "Organisatie"),
        MarkerKind("emergency_services", "Hulpdiensten aanwezig", "Organisatie"),
        MarkerKind("photo", "Foto", "Overig"),
        MarkerKind("other", "Anders", "Overig"),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.last()
}
