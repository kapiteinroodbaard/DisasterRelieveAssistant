package org.disasterrelieveassistant.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr

/**
 * Eén uitlegstap: de wolk wijst naar [target] (zie [tutorialTarget]); zonder zichtbaar doel staat hij in het midden.
 * Een [optional] stap valt weg als zijn doel er niet is (bijv. "Taken beoordelen" zonder iets te beoordelen).
 */
data class TutorialStep(val target: String?, val title: String, val text: String, val optional: Boolean = false)

/**
 * Uitleg bij het eerste bezoek aan Nu, Taken en Mensen. Coordinators krijgen een uitgebreidere versie met een eigen
 * sleutel, zodat wie later coordinator wordt die alsnog ziet. Gezien of overgeslagen wordt per telefoon onthouden
 * ([org.disasterrelieveassistant.data.Settings.tutorialsSeen]); aan/uit staat in Instellingen.
 */
object Tutorials {
    fun key(tab: Tab, admin: Boolean) = tab.name.lowercase() + if (admin) ".coordinator" else ""

    fun steps(tab: Tab, admin: Boolean): List<TutorialStep> = when (tab) {
        Tab.NOW -> listOfNotNull(
            TutorialStep(
                "now.announcement", tr("Mededelingen"),
                tr("Berichten van de coordinator aan iedereen staan hier bovenaan. Gezien? Tik op ✕ om hem hier te verbergen; ") +
                    tr("onder Meer › Mededelingen blijft hij staan."),
            ),
            if (admin) TutorialStep(
                "now.post", tr("Mededeling aan iedereen"),
                tr("Stuur een kort bericht naar alle telefoons, bijvoorbeeld een verzamelplek. Het komt aan zodra telefoons gegevens uitwisselen."),
            ) else null,
            if (admin) TutorialStep(
                "now.review", tr("Taken beoordelen"),
                tr("Nieuwe taken en hulpvragen wachten op jou. Kies een prioriteit; pas dan zien hulpverleners ze. ") +
                    tr("Het getal bij Nu onderaan telt hoeveel er wachten."),
                optional = true,
            ) else null,
            TutorialStep(
                "now.tasks", tr("Mijn taken"),
                tr("De taken waar jij mee bezig bent. Tik op een taak om hem te openen; daar zet je hem ook op Klaar. Een nieuwe taak kies je op het tabblad Taken."),
            ),
            TutorialStep(
                "now.status", tr("Mijn status"),
                tr("Geef hier door hoe het met jou gaat. Elke %s uur vraagt ", org.disasterrelieveassistant.data.Fixed.SELF_STATUS_HOURS) +
                    tr("de app het opnieuw, zodat de coordinator weet dat je in orde bent."),
            ),
            TutorialStep(
                "now.sharing", tr("Delen met anderen"),
                tr("Met Bluetooth en wifi in de buurt wisselt je telefoon gegevens uit met telefoons dichtbij, ook zonder internet, ") +
                    tr("en zien anderen waar je bent. Laat die aan staan. Met Internet gaat het ook over grote afstand, zodra er internet is."),
            ),
        )
        Tab.TASKS -> if (admin) listOf(
            TutorialStep(
                "tasks.tabs", tr("Beoordelen, open, bezig"),
                tr("Beoordelen: nieuwe taken en hulpvragen; kies een prioriteit, dan zien hulpverleners ze. ") +
                    tr("Open: wacht op iemand. Bezig: iemand doet het."),
            ),
            TutorialStep("tasks.new", tr("Taak maken"), tr("Maak een nieuwe taak, bijvoorbeeld \"zandzakken naar de Kerkstraat\".")),
            TutorialStep("tasks.menu", tr("Klaar en logboek"), tr("Hier vind je de taken die klaar zijn en het logboek met alles wat er gebeurde.")),
        ) else listOf(
            TutorialStep(
                "tasks.mine", tr("Mijn taken"),
                tr("De taken waar jij mee bezig bent. Het getal zegt hoeveel taken je tegelijk mag doen."),
            ),
            TutorialStep(
                "tasks.open", tr("Kun je oppakken"),
                tr("Taken die nog iemand nodig hebben, de belangrijkste eerst. Tik op een taak en kies \"Ik doe dit\"."),
            ),
        )
        Tab.PEOPLE -> listOfNotNull(
            TutorialStep(
                "people.search", tr("Iemand opzoeken"),
                tr("Zoek op naam, of tik op het filter om bijvoorbeeld iedereen te vinden die een hulpvraag heeft."),
            ),
            if (admin) TutorialStep(
                "people.quick", tr("Wie heeft aandacht nodig?"),
                tr("Met deze knoppen zie je snel wie zorg nodig heeft, van wie nog niets bekend is en met wie al lang geen contact was."),
            ) else null,
            TutorialStep(
                "people.first", tr("Status bijwerken"),
                tr("Tik op iemand om te zien hoe het gaat en dat bij te werken: contact, gezondheid, waar iemand is en hulpvragen. ") +
                    tr("Het icoon vooraan laat zien hoe het met iemand gaat."),
            ),
            TutorialStep(
                "people.add", tr("Toevoegen of toelaten"),
                tr("Voer iemand in die nog niet in de lijst staat. Helpt iemand mee met de app? Kies \"Iemand toelaten tot de app\" ") +
                    tr("en scan in persoon diens QR-code.") + if (admin) tr(" Als coordinator kun je ook mensen uit je contacten importeren.") else "",
            ),
        )
        else -> emptyList()
    }
}

/** Waar de doelen van de uitleg op het scherm staan, en hoe ze in beeld te scrollen zijn. */
class TutorialTargets {
    val bounds = mutableStateMapOf<String, Rect>()
    val requesters = HashMap<String, BringIntoViewRequester>()
}

val LocalTutorialTargets = staticCompositionLocalOf { TutorialTargets() }

/** Maakt dit element het doel [id] van een uitlegstap. Per id hoogstens één element tegelijk. */
fun Modifier.tutorialTarget(id: String): Modifier = composed {
    val targets = LocalTutorialTargets.current
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(id) {
        targets.requesters[id] = requester
        onDispose { targets.requesters.remove(id); targets.bounds.remove(id) }
    }
    bringIntoViewRequester(requester).onGloballyPositioned { targets.bounds[id] = it.boundsInWindow() }
}

/**
 * Toont de uitleg van het huidige tabblad als die nog niet gezien is. Alleen op het hoofdscherm, na "Wie ben jij?" en
 * de eerste synchronisatie, en als er geen blokkerende melding openstaat (dat bepaalt de aanroeper in [AppRoot]).
 */
@Composable
fun TutorialHost(repo: Repository, nav: Nav) {
    val settings by repo.settings.flow.collectAsState()
    val state by repo.state.collectAsState()
    val initialSync by repo.initialSyncPending.collectAsState()
    val me = repo.me ?: return
    if (!settings.tutorialsOn || nav.current != Screen.Main || initialSync || state.communityId == null) return
    if (!state.isMember(me) || (state.personOf(me) == null && !settings.selfSetupAsked)) return
    val admin = state.isAdmin(me)
    val key = Tutorials.key(nav.tab, admin)
    if (key in settings.tutorialsSeen) return
    val targets = LocalTutorialTargets.current
    // Even wachten tot het scherm opgebouwd is, zodat de doelen hun plek hebben; dan pas weten we welke stappen er zijn.
    var steps by remember(key) { mutableStateOf<List<TutorialStep>?>(null) }
    LaunchedEffect(key) {
        delay(400)
        steps = Tutorials.steps(nav.tab, admin).filter { !it.optional || it.target in targets.requesters }
    }
    steps?.takeIf { it.isNotEmpty() }?.let { TutorialOverlay(key, it) { repo.settings.update { s -> s.copy(tutorialsSeen = s.tutorialsSeen + key) } } }
}

/** Donkere laag met een uitsparing rond het doel en een tekstwolk met "Volgende" en "Overslaan". */
@Composable
private fun TutorialOverlay(key: String, steps: List<TutorialStep>, onDone: () -> Unit) {
    val targets = LocalTutorialTargets.current
    val density = LocalDensity.current
    var index by remember(key) { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var width by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    var bubbleHeight by remember { mutableIntStateOf(0) }
    val step = steps[index]
    LaunchedEffect(key, index) { step.target?.let { targets.requesters[it] }?.bringIntoView() }
    BackHandler(onBack = onDone)

    val pad = with(density) { 6.dp.toPx() }
    val gap = with(density) { 12.dp.toPx() }
    val hole = step.target?.let { targets.bounds[it] }
        ?.translate(-origin)
        // Binnen de breedte van het scherm houden (een horizontaal scrollende rij is breder dan het scherm).
        ?.let { Rect((it.left - pad).coerceAtLeast(pad), it.top - pad, (it.right + pad).let { r -> if (width > 0) r.coerceAtMost(width - pad) else r }, it.bottom + pad) }
        ?.takeIf { height == 0 || (it.bottom > 0 && it.top < height) }
    val ring = MaterialTheme.colorScheme.primary

    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow(); width = it.size.width; height = it.size.height }
            // Tikken naast de wolk doet niets: de uitleg sluit alleen via de knoppen of terug.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            drawRect(Color.Black.copy(alpha = 0.6f))
            hole?.let {
                val r = CornerRadius(12.dp.toPx())
                drawRoundRect(Color.Transparent, it.topLeft, it.size, r, blendMode = BlendMode.Clear)
                drawRoundRect(ring, it.topLeft, it.size, r, style = Stroke(3.dp.toPx()))
            }
        }
        val y = when {
            hole == null -> null
            hole.center.y > height / 2f -> hole.top - gap - bubbleHeight
            else -> hole.bottom + gap
        }?.coerceIn(0f, (height - bubbleHeight).coerceAtLeast(0).toFloat())
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .then(if (y == null) Modifier.align(Alignment.Center) else Modifier.offset { IntOffset(0, y.toInt()) })
                .onSizeChanged { bubbleHeight = it.height },
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(step.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(step.text, style = MaterialTheme.typography.bodyLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (index < steps.lastIndex) TextButton(onClick = onDone) { Text(tr("Overslaan")) }
                    Spacer(Modifier.weight(1f))
                    if (steps.size > 1) Hint(tr("%s van %s", index + 1, steps.size), Modifier.padding(end = 12.dp))
                    Button(onClick = { if (index < steps.lastIndex) index++ else onDone() }) {
                        Text(if (index < steps.lastIndex) tr("Volgende") else tr("Begrepen"))
                    }
                }
            }
        }
    }
}
