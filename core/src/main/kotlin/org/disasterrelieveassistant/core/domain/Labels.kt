package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.Safety

/** Nederlandse labels voor de vaste waarden. */
object Labels {
    fun safety(s: Safety) = when (s) {
        Safety.UNKNOWN -> "Onbekend"
        Safety.EVACUATED -> "Geëvacueerd"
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

    fun role(r: Role) = when (r) {
        Role.ADMIN -> "Beheerder"
        Role.RESCUER -> "Reddingswerker"
    }

    fun taskStatus(s: TaskStatus) = when (s) {
        TaskStatus.NEW -> "Nieuw"
        TaskStatus.OPEN -> "Open"
        TaskStatus.IN_PROGRESS -> "In uitvoering"
        TaskStatus.DONE -> "Afgerond"
    }

    fun taskKind(k: TaskKind) = when (k) {
        TaskKind.STATUS_CHECK -> "Status opnemen"
        TaskKind.HELP_REQUEST -> "Hulpvraag"
        TaskKind.COMMUNITY -> "Communitytaak"
    }

    fun priority(p: Int?) = when (p) {
        null -> "Geen prioriteit"
        1 -> "P1 – Levensbedreigend"
        2 -> "P2 – Hoog"
        3 -> "P3 – Gemiddeld"
        4 -> "P4 – Laag"
        else -> "P5 – Zeer laag"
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
