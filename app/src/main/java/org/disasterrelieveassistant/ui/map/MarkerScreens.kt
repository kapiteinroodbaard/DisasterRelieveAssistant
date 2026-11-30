package org.disasterrelieveassistant.ui.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.domain.MarkerKinds
import org.disasterrelieveassistant.core.domain.PeopleFilter
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MarkerRemoved
import org.disasterrelieveassistant.core.event.MarkerTextSet
import org.disasterrelieveassistant.core.event.PhotoRef
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.ui.BlobImage
import org.disasterrelieveassistant.ui.Hint
import org.disasterrelieveassistant.ui.InfoRow
import org.disasterrelieveassistant.ui.LocalFeedback
import org.disasterrelieveassistant.ui.LocationActions
import org.disasterrelieveassistant.ui.Nav
import org.disasterrelieveassistant.ui.SHELTER_KINDS
import org.disasterrelieveassistant.ui.Screen
import org.disasterrelieveassistant.ui.SectionTitle
import org.disasterrelieveassistant.ui.SubScreenBar
import org.disasterrelieveassistant.ui.newId
import org.disasterrelieveassistant.ui.rememberPhotoPicker
import org.disasterrelieveassistant.ui.rememberSaveablePhoto
import org.disasterrelieveassistant.ui.timeText
import org.disasterrelieveassistant.ui.verticalScrollable
import org.disasterrelieveassistant.core.i18n.tr

/** Markering plaatsen of foto pinnen (spec map-markers). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkerNewScreen(repo: Repository, nav: Nav, lat: Double, lon: Double, photoMode: Boolean) {
    var kind by rememberSaveable { mutableStateOf(if (photoMode) "photo" else "") }
    var name by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveablePhoto()
    var error by remember { mutableStateOf<String?>(null) }
    val pick = rememberPhotoPicker(repo, onPhoto = { photo = it }, onError = { error = it })
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (photoMode && !askedOnce) { askedOnce = true; pick() } }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(if (photoMode) tr("Foto pinnen") else tr("Iets op de kaart zetten"), nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!photoMode) {
                MarkerKinds.all.groupBy { it.category }.forEach { (cat, kinds) ->
                    Text(cat, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        kinds.forEach { k ->
                            FilterChip(kind == k.id, {
                                if (name.isBlank() || MarkerKinds.all.any { it.label == name }) name = k.label
                                kind = k.id
                            }, { Text("${MarkerGlyphs.of(k.id)} ${k.label}") })
                        }
                    }
                }
            }
            OutlinedTextField(name, { name = it }, label = { Text(if (photoMode) tr("Naam (optioneel, onder de foto)") else tr("Naam (onder het icoon)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(text, { text = it }, label = { Text(tr("Toelichting")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = pick, label = { Text(if (photo == null) tr("+ Foto") else tr("Andere foto")) })
            }
            photo?.let { BlobImage(repo, it.preview, Modifier.fillMaxWidth().height(180.dp)) }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Hint(tr("Locatie: %.5f, %.5f").format(lat, lon))
            Button(
                onClick = {
                    repo.emit(MarkerAdded(newId(), kind.ifBlank { "other" }, name.trim().ifBlank { tr("Foto") }, text.trim(), lat, lon, photo))
                    nav.back()
                },
                enabled = (name.isNotBlank() || photo != null) && (kind.isNotBlank() || photo != null) && (!photoMode || photo != null),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("Plaatsen")) }
        }
    }
}

@Composable
fun MarkerDetailScreen(repo: Repository, nav: Nav, id: String) {
    val state by repo.state.collectAsState()
    val m = state.markers[id]
    if (m == null) {
        Column { SubScreenBar(tr("Markering"), nav::back); Hint(tr("Deze markering is verwijderd."), Modifier.padding(16.dp)) }
        return
    }
    val me = repo.me
    val feedback = LocalFeedback.current
    var text by rememberSaveable(id) { mutableStateOf(m.text) }
    Column(Modifier.fillMaxSize()) {
        SubScreenBar("${MarkerGlyphs.of(m.kind)} ${m.name}", nav::back) {
            LocationActions(nav, m.lat, m.lon, m.name)
        }
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoRow(tr("Type"), MarkerKinds.byId(m.kind).label)
            InfoRow(tr("Geplaatst"), tr("%s door %s", timeText(m.at), state.memberName(m.author)))
            if (m.kind in SHELTER_KINDS) {
                val here = state.peopleAt(m.id)
                InfoRow(tr("Verblijven hier"), "${here.size} ${if (here.size == 1) "persoon" else "personen"}")
                if (here.isNotEmpty()) OutlinedButton(onClick = {
                    nav.showPeople(PeopleFilter(whereabouts = WhereaboutsKind.MARKER, markerId = m.id))
                }) { Text(tr("Toon wie hier verblijft")) }
            }
            m.photo?.let { p ->
                BlobImage(repo, p.full, Modifier.fillMaxWidth().height(260.dp).clickable { nav.go(Screen.PhotoView(p, m.name)) }, ContentScale.Crop)
                Hint(tr("Tik op de foto om te vergroten."))
            }
            SectionTitle(tr("Toelichting"))
            OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { repo.emit(MarkerTextSet(m.id, text.trim())) }, enabled = text.trim() != m.text) { Text(tr("Opslaan")) }
                if (me != null && (me == m.author || state.isAdmin(me))) {
                    OutlinedButton(onClick = { feedback.pending(tr("✓ Markering \"%s\" verwijderd", m.name), listOf(MarkerRemoved(m.id))); nav.back() }) { Text(tr("Verwijderen")) }
                }
            }
        }
    }
}
