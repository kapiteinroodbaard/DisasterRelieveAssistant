package org.disasterrelieveassistant.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Korte melding na een actie, met "Ongedaan maken" (spec app-usability "Terugkoppeling na een actie" en
 * "Ongedaan maken", design D1/D2). Alleen de nieuwste melding is zichtbaar; een nieuwe legt de vorige definitief vast.
 */
class Feedback(private val repo: Repository, val host: SnackbarHostState, private val scope: CoroutineScope) {
    private var job: Job? = null
    /** Wat er moet gebeuren als de huidige melding verdwijnt zonder "Ongedaan maken". */
    private var finish: (() -> Unit)? = null

    /** Melding zonder vastleggen; met [undo] een knop "Ongedaan maken". */
    fun show(text: String, undo: (() -> Unit)? = null, onDone: (() -> Unit)? = null) {
        finish?.invoke()
        finish = onDone
        job?.cancel()
        job = scope.launch {
            val result = withTimeoutOrNull(if (undo != null) 6_000L else 3_000L) {
                host.showSnackbar(text, actionLabel = undo?.let { tr("Ongedaan maken") }, duration = SnackbarDuration.Indefinite)
            }
            val done = finish
            finish = null
            if (result == SnackbarResult.ActionPerformed) undo?.invoke() else done?.invoke()
        }
    }

    /** Legt [bodies] uitgesteld vast: zichtbaar, maar pas gedeeld als de melding verdwijnt zonder "Ongedaan maken". */
    fun pending(text: String, bodies: List<EventBody>) {
        val id = repo.emitPending(bodies)
        show(text, undo = { repo.cancelPending(id) }, onDone = { repo.commitPending(id) })
    }

    /** Legt [body] direct vast; "Ongedaan maken" legt [revert] vast (de vorige waarde). */
    fun revertible(text: String, body: EventBody, revert: EventBody?) {
        repo.emit(body)
        show(text, undo = revert?.let { r -> { repo.emit(r); Unit } })
    }
}

val LocalFeedback = staticCompositionLocalOf<Feedback> { error(tr("geen Feedback")) }
