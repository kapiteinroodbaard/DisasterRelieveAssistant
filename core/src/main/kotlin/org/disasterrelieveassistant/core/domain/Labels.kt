package org.disasterrelieveassistant.core.domain

import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.disasterrelieveassistant.core.i18n.tr

/** Nederlandse labels voor de vaste waarden. */
object Labels {
    fun safety(s: Safety) = when (s) {
        Safety.UNKNOWN -> tr("Onbekend")
        Safety.SAFE -> tr("Veilig")
        Safety.UNSAFE -> tr("Onveilig")
    }

    fun health(h: Health) = when (h) {
        Health.UNKNOWN -> tr("Onbekend")
        Health.HEALTHY -> tr("Gezond")
        Health.LIGHTLY_INJURED -> tr("Lichtgewond")
        Health.SERIOUSLY_INJURED -> tr("Zwaargewond")
        Health.DECEASED -> tr("Overleden")
        Health.MISSING -> tr("Vermist")
    }

    fun contact(k: ContactKind) = when (k) {
        ContactKind.SEEN -> tr("Contact gehad")
        ContactKind.CALLED -> tr("Gebeld")
        ContactKind.VIA_OTHER -> tr("Via een ander")
        ContactKind.SELF -> tr("Zelf doorgegeven")
    }

    fun whereabouts(w: WhereaboutsKind) = when (w) {
        WhereaboutsKind.UNKNOWN -> tr("Onbekend")
        WhereaboutsKind.HOME -> tr("Thuis")
        WhereaboutsKind.MARKER -> tr("Opvangplek")
        WhereaboutsKind.WITH_PERSON -> tr("Bij iemand")
        WhereaboutsKind.ADDRESS -> tr("Ander adres")
        WhereaboutsKind.AWAY_UNKNOWN -> tr("Weg, onbekend waar")
    }

    fun need(c: NeedCategory) = when (c) {
        NeedCategory.MEDICAL -> tr("Medisch")
        NeedCategory.MEDICATION -> tr("Medicatie")
        NeedCategory.WATER_FOOD -> tr("Water en voedsel")
        NeedCategory.SHELTER -> tr("Onderdak")
        NeedCategory.TRANSPORT -> tr("Vervoer")
        NeedCategory.OTHER -> tr("Overig")
    }

    fun occupancy(o: Occupancy) = when (o) {
        Occupancy.INHABITED -> tr("Bewoond")
        Occupancy.ABANDONED -> tr("Verlaten")
        Occupancy.PARTLY_KNOWN -> tr("Deels bekend")
        Occupancy.UNKNOWN -> tr("Onbekend")
    }

    fun role(r: Role) = when (r) {
        Role.ADMIN -> tr("Coordinator")
        Role.RESCUER -> tr("Hulpverlener")
    }

    fun taskStatus(s: TaskStatus) = when (s) {
        TaskStatus.NEW -> tr("Nog beoordelen")
        TaskStatus.OPEN -> tr("Wacht op iemand")
        TaskStatus.IN_PROGRESS -> tr("Bezig")
        TaskStatus.DONE -> tr("Klaar")
    }

    fun taskKind(k: TaskKind) = when (k) {
        TaskKind.STATUS_CHECK -> tr("Status opnemen")
        TaskKind.NEED -> tr("Hulpvraag")
        TaskKind.COMMUNITY -> tr("Taak")
    }

    fun priority(p: Int?) = when (p) {
        null -> tr("Geen prioriteit")
        // Drie niveaus, woorden zonder code "P1" (spec task-coordination "Prioriteit en maximum aantal hulpverleners").
        PRIORITY_HIGH -> tr("Hoog")
        PRIORITY_MEDIUM -> tr("Gemiddeld")
        else -> tr("Laag")
    }
}

/** Vaste lijst kaartmarkeringen (design D13). */
data class MarkerKind(val id: String, val label: String, val category: String)

object MarkerKinds {
    val all = listOf(
        MarkerKind("fire", tr("Brand"), tr("Gevaar")),
        MarkerKind("gas", tr("Gaslek / gaslucht"), tr("Gevaar")),
        MarkerKind("collapse_risk", tr("Instortingsgevaar"), tr("Gevaar")),
        MarkerKind("power_lines", tr("Hoogspanning / losse kabels"), tr("Gevaar")),
        MarkerKind("chemical", tr("Chemisch gevaar"), tr("Gevaar")),
        MarkerKind("flood", tr("Staat onder water"), tr("Gevaar")),
        MarkerKind("road_closed", tr("Weg afgesloten"), tr("Bereikbaarheid")),
        MarkerKind("road_difficult", tr("Weg begaanbaar met moeite"), tr("Bereikbaarheid")),
        MarkerKind("bridge_collapsed", tr("Brug ingestort"), tr("Bereikbaarheid")),
        MarkerKind("bridge_ok", tr("Brug begaanbaar"), tr("Bereikbaarheid")),
        MarkerKind("tree_down", tr("Omgevallen boom"), tr("Bereikbaarheid")),
        MarkerKind("debris", tr("Puin op de weg"), tr("Bereikbaarheid")),
        MarkerKind("charging", tr("Oplaadplek telefoon"), tr("Voorzieningen")),
        MarkerKind("water", tr("Drinkwater"), tr("Voorzieningen")),
        MarkerKind("food", tr("Voedseldistributie"), tr("Voorzieningen")),
        MarkerKind("shelter", tr("Onderdak / opvang"), tr("Voorzieningen")),
        MarkerKind("first_aid", tr("EHBO-post"), tr("Voorzieningen")),
        MarkerKind("toilet", tr("Toilet"), tr("Voorzieningen")),
        MarkerKind("wifi", tr("Wifi-punt (sync)"), tr("Voorzieningen")),
        MarkerKind("coordination", tr("Coordinatiecentrum"), tr("Organisatie")),
        MarkerKind("checkpoint", tr("Checkpoint"), tr("Organisatie")),
        MarkerKind("assembly", tr("Verzamelpunt"), tr("Organisatie")),
        MarkerKind("emergency_services", tr("Hulpdiensten aanwezig"), tr("Organisatie")),
        MarkerKind("photo", tr("Foto"), tr("Overig")),
        MarkerKind("other", tr("Anders"), tr("Overig")),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.last()
}
