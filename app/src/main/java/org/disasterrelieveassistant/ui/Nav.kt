package org.disasterrelieveassistant.ui

import androidx.compose.runtime.mutableStateListOf
import org.disasterrelieveassistant.core.event.PhotoRef

sealed interface Screen {
    data object Main : Screen
    data object Members : Screen
    data class MemberDetail(val id: String) : Screen
    data object Admit : Screen
    data class HouseDetail(val id: String) : Screen
    data class HouseNew(val lat: Double, val lon: Double) : Screen
    data class TaskDetail(val id: String) : Screen
    data class TaskNew(val lat: Double? = null, val lon: Double? = null) : Screen
    data class MarkerNew(val lat: Double, val lon: Double, val photo: Boolean = false) : Screen
    data class MarkerDetail(val id: String) : Screen
    data class PhotoView(val photo: PhotoRef, val title: String) : Screen
    data object Weather : Screen
    data object Sync : Screen
    data object MapPackages : Screen
    data object ShareApp : Screen
    data object Settings : Screen
    data object Help : Screen
}

enum class Tab(val label: String) { MAP("Kaart"), TASKS("Taken"), HOUSES("Huizen"), MORE("Meer") }

/** Eenvoudige back stack. */
class Nav {
    val stack = mutableStateListOf<Screen>(Screen.Main)
    val current: Screen get() = stack.last()

    /** Kaartfocus die het kaarttabblad oppakt (bijv. "toon op kaart"). */
    var focus: Pair<Double, Double>? = null
    var tab: ((Tab) -> Unit)? = null

    fun go(s: Screen) {
        stack.add(s)
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    fun showOnMap(lat: Double, lon: Double) {
        focus = lat to lon
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        tab?.invoke(Tab.MAP)
    }
}
