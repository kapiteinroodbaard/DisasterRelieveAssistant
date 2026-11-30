package org.disasterrelieveassistant.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.disasterrelieveassistant.core.event.PhotoRef
import org.disasterrelieveassistant.core.i18n.tr

sealed interface Screen {
    data object Main : Screen
    data object Members : Screen
    data class MemberDetail(val id: String) : Screen
    /** Iemand toelaten; met [personId] staat die persoon bovenaan bij "Wie is dit?" (spec community-identity). */
    data class Admit(val personId: String? = null) : Screen
    /** Adresbezoek (spec households). */
    data class AddressDetail(val key: String) : Screen
    data class PersonDetail(val id: String) : Screen
    /**
     * Personen invoeren; optioneel op een plek op de kaart of op een bestaand adres. Met [self] voert de gebruiker
     * zichzelf en zijn gezin in en wordt de eerste persoon aan de gebruiker gekoppeld.
     */
    data class PersonNew(val lat: Double? = null, val lon: Double? = null, val addressKey: String? = null, val self: Boolean = false) : Screen
    /** "Wie ben jij?": jezelf opzoeken in de personenlijst of jezelf en je gezin invoeren. */
    data object SelfSetup : Screen
    data class TaskDetail(val id: String) : Screen
    data class TaskNew(val lat: Double? = null, val lon: Double? = null) : Screen
    data class MarkerNew(val lat: Double, val lon: Double, val photo: Boolean = false) : Screen
    data class MarkerDetail(val id: String) : Screen
    data class PhotoView(val photo: PhotoRef, val title: String) : Screen
    data object Weather : Screen
    /** Mededelingen van de coordinator (spec announcements). */
    data object Announcements : Screen
    data object Sync : Screen
    data object MapPackages : Screen
    data object ContactImport : Screen
    data object ShareApp : Screen
    data object Settings : Screen
    /** Checklist voor Bluetooth, wifi, locatie en batterij (spec peer-sync). */
    data object PhoneCheck : Screen
    /** Gemeenschapsinstellingen (coordinator) en gemeenschap verlaten (iedereen) (spec app-settings "Scherm Gemeenschap"). */
    data object Community : Screen
    data object Help : Screen
    data object About : Screen
}

enum class Tab(val label: String) { NOW(tr("Nu")), MAP(tr("Kaart")), TASKS(tr("Taken")), PEOPLE(tr("Mensen")), MORE(tr("Meer")) }

/**
 * Navigatie met een eenvoudige back stack. Leeft zo lang als het proces (niet als de activity), zodat een herstart
 * van de activity (camera, galerij, weinig geheugen) de gebruiker niet terug naar het begin stuurt.
 *
 * Terug-volgorde: detailscherm sluiten → terug naar het scherm vanwaar "toon op kaart" kwam → naar het tabblad Nu →
 * app verlaten.
 */
class Nav {
    val stack = mutableStateListOf<Screen>(Screen.Main)
    val current: Screen get() = stack.last()

    /** Actief tabblad van het hoofdscherm; blijft bewaard als je een detailscherm opent en terugkeert. */
    var tab by mutableStateOf(Tab.NOW)

    /** Kaartfocus die het kaarttabblad oppakt (bijv. "toon op kaart"). */
    var focus: Pair<Double, Double>? = null

    /** Laatste kaartpositie (lat, lon, zoom), zodat de kaart na terugkeer niet opnieuw begint. */
    var mapCamera: Triple<Double, Double, Double>? = null

    /** Waar "toon op kaart" vandaan kwam; terug brengt je daarheen. */
    private var returnTo: Pair<List<Screen>, Tab>? by mutableStateOf(null)

    val canGoBack: Boolean get() = stack.size > 1 || returnTo != null || tab != Tab.NOW

    fun go(s: Screen) {
        stack.add(s)
    }

    /** Vervangt het huidige scherm (bijv. "nieuw huis" → het aangemaakte huis), zodat terug niet naar het formulier gaat. */
    fun replace(s: Screen) {
        if (stack.size > 1) stack[stack.lastIndex] = s else stack.add(s)
    }

    fun selectTab(t: Tab) {
        returnTo = null
        tab = t
    }

    fun back() {
        val r = returnTo
        when {
            stack.size > 1 -> stack.removeAt(stack.lastIndex)
            r != null -> {
                returnTo = null
                tab = r.second
                stack.addAll(r.first.drop(1))
            }
            tab != Tab.NOW -> tab = Tab.NOW
        }
    }

    /** Alle detailschermen sluiten en naar tabblad [t], bijv. na "Wie ben jij?" naar Nu. */
    fun toTab(t: Tab) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        selectTab(t)
    }

    /** Naar het tabblad Mensen met een filter, bijv. "wie zit in de sporthal" (spec map-markers). */
    fun showPeople(filter: org.disasterrelieveassistant.core.domain.PeopleFilter) {
        PeopleFilterHolder.filter = filter
        toTab(Tab.PEOPLE)
    }

    fun showOnMap(lat: Double, lon: Double) {
        focus = lat to lon
        if (stack.size > 1 || tab != Tab.MAP) returnTo = stack.toList() to tab
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        tab = Tab.MAP
    }
}
