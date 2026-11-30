package org.disasterrelieveassistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.Activity
import org.disasterrelieveassistant.core.domain.ActivityCategory
import org.disasterrelieveassistant.core.domain.CommunityState
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.core.i18n.tr

private fun categoryLabel(c: ActivityCategory) = when (c) {
    ActivityCategory.TASK -> tr("Taken")
    ActivityCategory.MAP -> tr("Kaart")
    ActivityCategory.PEOPLE -> tr("Mensen")
    ActivityCategory.MEMBERS -> tr("Gemeenschap")
}

/**
 * Logboek voor de coordinator (spec task-coordination "Logboek"): wat er in de gemeenschap gebeurt, nieuwste eerst.
 * Regels die sinds het vorige bezoek binnenkwamen (van anderen) zijn gemarkeerd.
 */
@Composable
fun ActivityLog(repo: Repository, nav: Nav, state: CommunityState, me: String) {
    var filter by rememberSaveable { mutableStateOf<ActivityCategory?>(null) }
    // Vast bij openen, zodat de markering blijft staan zolang je kijkt.
    val seenAtOpen = remember { repo.settings.value.activitySeen }
    val latest = state.activity.lastOrNull()?.at?.wall ?: 0
    LaunchedEffect(latest) {
        if (latest > repo.settings.value.activitySeen) repo.settings.update { it.copy(activitySeen = latest) }
    }
    val list = state.activity.asReversed().filter { filter == null || it.category == filter }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(filter == null, { filter = null }, { Text(tr("Alles")) })
            ActivityCategory.entries.forEach { c -> FilterChip(filter == c, { filter = if (filter == c) null else c }, { Text(categoryLabel(c)) }) }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(list) { a ->
                ActivityRow(state, a, isNew = a.at.wall > seenAtOpen && a.author != me) { target(state, a)?.let(nav::go) }
                HorizontalDivider()
            }
            if (list.isEmpty()) item { Hint(tr("Nog niets gebeurd."), Modifier.padding(16.dp)) }
        }
    }
}

/** Waar een regel naartoe leidt; niets als het onderwerp intussen weg is. */
private fun target(state: CommunityState, a: Activity): Screen? =
    a.taskId?.takeIf { it in state.tasks }?.let { Screen.TaskDetail(it) }
        ?: a.markerId?.takeIf { it in state.markers }?.let { Screen.MarkerDetail(it) }
        ?: a.personId?.takeIf { it in state.people }?.let { Screen.PersonDetail(it) }
        ?: a.addressKey?.takeIf { it in state.addresses }?.let { Screen.AddressDetail(it) }

@Composable
private fun ActivityRow(state: CommunityState, a: Activity, isNew: Boolean, onClick: () -> Unit) {
    val highlight = if (isNew) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    ListItem(
        headlineContent = {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(state.memberName(a.author)) }
                    append(" ")
                    append(a.text)
                },
                maxLines = 4,
            )
        },
        supportingContent = { Text("${ago(a.at.wall)} · ${categoryLabel(a.category)}" + if (isNew) tr(" · nieuw") else "") },
        colors = ListItemDefaults.colors(containerColor = highlight),
        modifier = Modifier.clickable(onClick = onClick),
    )
}
