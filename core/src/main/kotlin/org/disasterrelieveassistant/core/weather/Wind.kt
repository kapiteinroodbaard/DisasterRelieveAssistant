package org.disasterrelieveassistant.core.weather

import org.disasterrelieveassistant.core.i18n.tr

/**
 * Wind in drie standen in plaats van km/u: onder stress is "harde wind" duidelijker dan een getal.
 * Grenzen naar Beaufort: tot en met 2 Bft weinig wind, 3–5 Bft matig, vanaf 6 Bft hard.
 */
enum class WindStrength {
    CALM, MODERATE, STRONG;

    val label: String
        get() = when (this) {
            CALM -> tr("weinig wind")
            MODERATE -> tr("matige wind")
            STRONG -> tr("harde wind")
        }

    companion object {
        /** [kmh]: gemiddelde windsnelheid; `null` als die onbekend is. */
        fun of(kmh: Double?): WindStrength? = when {
            kmh == null -> null
            kmh < 12 -> CALM
            kmh < 39 -> MODERATE
            else -> STRONG
        }
    }
}

object Wind {
    /** "uit het zuidwesten" voor [degrees] waar de wind vandaan komt (0 = noord, 90 = oost). */
    fun from(degrees: Int): String = when (Math.floorMod(degrees + 22, 360) / 45) {
        0 -> tr("uit het noorden")
        1 -> tr("uit het noordoosten")
        2 -> tr("uit het oosten")
        3 -> tr("uit het zuidoosten")
        4 -> tr("uit het zuiden")
        5 -> tr("uit het zuidwesten")
        6 -> tr("uit het westen")
        else -> tr("uit het noordwesten")
    }

    /** "matige wind uit het zuidwesten"; de richting valt weg bij weinig wind of als hij onbekend is. */
    fun describe(kmh: Double?, degrees: Int?): String {
        val strength = WindStrength.of(kmh) ?: return tr("wind onbekend")
        return if (degrees == null || strength == WindStrength.CALM) strength.label else strength.label + " " + from(degrees)
    }
}
