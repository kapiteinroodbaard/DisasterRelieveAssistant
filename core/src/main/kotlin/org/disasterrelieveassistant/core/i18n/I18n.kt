package org.disasterrelieveassistant.core.i18n

import java.util.Locale

/** Taal van de app: volgt de telefoon (Nederlands als die Nederlands is, anders Engels), of vast gekozen. */
enum class AppLanguage { SYSTEM, NL, EN }

/**
 * Vertaling van de UI. De Nederlandse tekst staat in de code en is zelf de sleutel: `tr("Mijn taken")`. Engels staat in
 * [En]; ontbreekt een vertaling, dan blijft het Nederlands staan (`I18nTest` bewaakt dat alles vertaald is).
 *
 * De taal wordt één keer bij het starten van de app gekozen ([use]); wisselen herstart de app, zodat ook vooraf
 * berekende teksten (projectie, uitleg, meldingskanalen) meegaan.
 */
object I18n {
    @Volatile
    var english: Boolean = false
        private set

    val locale: Locale get() = if (english) Locale.UK else Locale.forLanguageTag("nl-NL")

    /** Taalcode voor internetbronnen, bijv. Nominatim (`accept-language`). */
    val code: String get() = if (english) "en" else "nl"

    fun use(choice: AppLanguage, system: Locale = Locale.getDefault()) {
        english = when (choice) {
            AppLanguage.NL -> false
            AppLanguage.EN -> true
            AppLanguage.SYSTEM -> system.language != "nl"
        }
    }
}

/**
 * Vertaalt [nl]. Met [args] is [nl] een opmaakpatroon (`%s`, `%d`, `%1$s`): `tr("Al %d uur geen nieuws", uren)`.
 * Zonder argumenten wordt er niet opgemaakt, dus een losse `%` mag dan gewoon in de tekst.
 */
fun tr(nl: String, vararg args: Any?): String {
    val pattern = if (I18n.english) En.table[nl] ?: nl else nl
    return if (args.isEmpty()) pattern else String.format(I18n.locale, pattern, *args)
}

/** Enkelvoud of meervoud naar [n]; [n] is het eerste argument: `trn(n, "%d taak", "%d taken")`. */
fun trn(n: Int, one: String, other: String, vararg args: Any?): String = tr(if (n == 1) one else other, n, *args)
