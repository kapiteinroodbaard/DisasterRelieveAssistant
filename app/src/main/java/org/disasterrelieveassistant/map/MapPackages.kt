package org.disasterrelieveassistant.map

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.event.BBox
import org.disasterrelieveassistant.core.event.MapPackagePublished
import org.disasterrelieveassistant.core.pmtiles.PMTiles
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.core.i18n.I18n
import org.disasterrelieveassistant.data.Repository
import java.io.File
import java.net.URL
import org.disasterrelieveassistant.core.i18n.tr

/** Voortgang van het downloaden van een kaartpakket. */
data class DownloadState(
    val running: Boolean = false,
    val step: String = "",
    val tilesDone: Int = 0,
    val tilesTotal: Int = 0,
    val bytes: Long = 0,
    val error: String? = null,
    val finished: String? = null,
)

/**
 * Kaartpakketten (spec offline-map, design D9): downloaden van een Protomaps-uitsnede in een overzichtsdeel
 * (zoom 0–12) en een detaildeel (zoom 13–15) plus een adresindex, en het actieve kaartbestand samenstellen uit
 * alle actieve pakketten die lokaal compleet zijn.
 */
object MapPackages {
    const val OVERVIEW_MAX_ZOOM = 12
    const val DETAIL_MAX_ZOOM = 15

    private val _download = MutableStateFlow(DownloadState())
    val download: StateFlow<DownloadState> = _download
    private var job: Job? = null

    fun startDownload(repo: Repository, name: String, bbox: BBox) {
        if (job?.isActive == true) return
        job = repo.scope.launch(Dispatchers.IO) {
            val tmp = File(dir(), "download").apply { mkdirs() }
            try {
                _download.value = DownloadState(true, tr("Nieuwste kaartbuild zoeken…"))
                val build = latestBuild(Fixed.PROTOMAPS_BUILDS_URL)
                val url = Fixed.PROTOMAPS_BASE_URL.trimEnd('/') + "/" + build
                val src = PMTiles.HttpSource(url, Fixed.USER_AGENT)
                val box = doubleArrayOf(bbox.south, bbox.west, bbox.north, bbox.east)
                val low = File(tmp, "overview.pmtiles"); val high = File(tmp, "detail.pmtiles"); val addr = File(tmp, "addresses.db")
                _download.value = DownloadState(true, tr("Overzicht (zoom 0–%s) ophalen…", OVERVIEW_MAX_ZOOM))
                PMTiles.extract(src, low, box, 0, OVERVIEW_MAX_ZOOM) { p ->
                    _download.value = _download.value.copy(tilesDone = p.tilesDone, tilesTotal = p.tilesTotal, bytes = p.bytes)
                }
                _download.value = _download.value.copy(step = tr("Adressen ophalen (Overpass)…"), tilesDone = 0, tilesTotal = 0)
                val addresses = runCatching { AddressIndex.download(Fixed.OVERPASS_URL, bbox, addr) }
                _download.value = _download.value.copy(step = tr("Straatdetails (zoom %s–%s) ophalen…", OVERVIEW_MAX_ZOOM + 1, DETAIL_MAX_ZOOM))
                PMTiles.extract(src, high, box, OVERVIEW_MAX_ZOOM + 1, DETAIL_MAX_ZOOM) { p ->
                    _download.value = _download.value.copy(tilesDone = p.tilesDone, tilesTotal = p.tilesTotal, bytes = src.bytesRead)
                }
                _download.value = _download.value.copy(step = tr("Opslaan en delen…"))
                val lowRef = low.inputStream().use { repo.blobs.put(it) }
                val highRef = high.inputStream().use { repo.blobs.put(it) }
                val addrRef = if (addresses.isSuccess) addr.inputStream().use { repo.blobs.put(it) } else null
                withContext(Dispatchers.Main) {
                    repo.emit(
                        MapPackagePublished(
                            packageId = java.util.UUID.randomUUID().toString(), name = name, bbox = bbox,
                            createdAt = System.currentTimeMillis(), overview = lowRef, detail = highRef, addresses = addrRef,
                            source = "Protomaps $build",
                        ),
                    )
                }
                _download.value = DownloadState(
                    finished = tr("Klaar: %s MB", (lowRef.size + highRef.size + (addrRef?.size ?: 0)) / 1024 / 1024) +
                        (addresses.getOrNull()?.let { tr(", %s adressen", it) } ?: tr(", adressen niet gelukt: %s", addresses.exceptionOrNull()?.message)),
                )
            } catch (e: Exception) {
                _download.value = DownloadState(error = e.message ?: e.javaClass.simpleName)
            } finally {
                tmp.deleteRecursively()
            }
        }
    }

    /** Vierkant gebied van [km] in elke richting rond een punt. */
    fun square(lat: Double, lon: Double, km: Double): BBox {
        val dLat = km / 111.0
        val dLon = km / (111.0 * kotlin.math.cos(Math.toRadians(lat)))
        return BBox(lat - dLat, lon - dLon, lat + dLat, lon + dLon)
    }

    private fun latestBuild(buildsUrl: String): String {
        val text = URL(buildsUrl).openStream().use { it.readBytes().decodeToString() }
        return Regex("\"key\"\\s*:\\s*\"(\\d{8}\\.pmtiles)\"").findAll(text).map { it.groupValues[1] }.maxOrNull()
            ?: error(tr("Geen kaartbuild gevonden"))
    }

    private lateinit var appContext: Context
    fun init(context: Context) { appContext = context.applicationContext }
    private fun dir(): File = File(appContext.filesDir, "map").apply { mkdirs() }

    /**
     * Het kaartbestand voor MapLibre: alle actieve pakketten samengevoegd (nieuwste wint). Een pakket waarvan het
     * detail nog niet binnen is draagt alleen zijn overzicht bij (spec offline-map "Overzicht eerst").
     */
    fun activeArchive(repo: Repository): File? {
        val parts = repo.state.value.activeMapPackages.sortedByDescending { it.event.createdAt }.flatMap { p ->
            listOfNotNull(p.event.detail?.let { repo.blobs.file(it) }, repo.blobs.file(p.event.overview))
        }
        if (parts.isEmpty()) return null
        if (parts.size == 1) return parts.first()
        val key = Crypto.sha256Hex(parts.joinToString("|") { it.name }.toByteArray()).take(16)
        val out = File(dir(), "active-$key.pmtiles")
        if (!out.exists()) {
            dir().listFiles { f -> f.name.startsWith("active-") }?.forEach { it.delete() }
            PMTiles.merge(parts, out)
        }
        return out
    }

    /** Stijl-JSON met het lokale kaartbestand als bron; [dark] kiest de donkere Protomaps-flavor. */
    fun styleJson(context: Context, archive: File?, dark: Boolean = false): String {
        val template = context.assets.open(if (dark) "map/style-dark.json" else "map/style.json").use { it.readBytes().decodeToString() }
            // De stijl is gegenereerd met Nederlandse labels; in het Engels dezelfde stijl met de Engelse namen.
            .let { if (I18n.english) it.replace("\"name:nl\"", "\"name:en\"") else it }
        return if (archive != null) {
            template.replace("\"PMTILES_URL\"", "\"pmtiles://file://${archive.absolutePath}\"")
        } else {
            """{"version":8,"glyphs":"asset://map/fonts/{fontstack}/{range}.pbf","sources":{},"layers":[{"id":"bg","type":"background","paint":{"background-color":"${if (dark) "#34373d" else "#e8e4dc"}"}}]}"""
        }
    }
}
