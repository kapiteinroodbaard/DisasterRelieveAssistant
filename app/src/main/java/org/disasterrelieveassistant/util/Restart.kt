package org.disasterrelieveassistant.util

import android.content.Context
import android.content.Intent
import org.disasterrelieveassistant.data.Repository

/**
 * Start de app opnieuw, bijv. na het wisselen van taal: alle teksten (ook vooraf berekende, zoals de projectie en de
 * uitleg) komen dan in de nieuwe taal. Wat nog ongedaan gemaakt kon worden, wordt eerst vastgelegd; delen met anderen
 * gaat bij het openen vanzelf weer aan.
 */
fun restartApp(context: Context) {
    Repository.get(context).commitAllPending()
    val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    context.startActivity(Intent.makeRestartActivityTask(launch.component))
    Runtime.getRuntime().exit(0)
}
