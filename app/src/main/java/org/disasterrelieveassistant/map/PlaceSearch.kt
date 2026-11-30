package org.disasterrelieveassistant.map

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.core.i18n.I18n
import org.disasterrelieveassistant.core.i18n.tr

/** Plaats zoeken met internet (Nominatim, OpenStreetMap) en de huidige locatie bepalen, voor de locatie van de gemeenschap. */
object PlaceSearch {
    data class Place(val label: String, val lat: Double, val lon: Double)

    suspend fun search(baseUrl: String, query: String): Result<List<Place>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$baseUrl?format=jsonv2&limit=8&accept-language=${I18n.code}&q=" + URLEncoder.encode(query.trim(), "UTF-8")
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            // Nominatim-gebruiksbeleid: herkenbare User-Agent, alleen op verzoek van de gebruiker.
            c.setRequestProperty("User-Agent", Fixed.USER_AGENT)
            try {
                if (c.responseCode != 200) error(tr("HTTP %s", c.responseCode))
                val arr = JSONArray(c.inputStream.use { it.readBytes().decodeToString() })
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Place(o.getString("display_name"), o.getString("lat").toDouble(), o.getString("lon").toDouble())
                }
            } finally {
                c.disconnect()
            }
        }
    }

    /** Huidige locatie (vereist locatietoestemming), of de laatst bekende als een nieuwe fix te lang duurt. */
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(context: Context): Location? {
        val lm = context.getSystemService(LocationManager::class.java)
        // Netwerk eerst: snel en binnen meestal genoeg voor het middelpunt van een gebied.
        val providers = lm.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER }
            .sortedBy { if (it == LocationManager.NETWORK_PROVIDER) 0 else 1 }
        val fresh = withTimeoutOrNull(20_000) {
            providers.firstNotNullOfOrNull { p ->
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = androidx.core.os.CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    LocationManagerCompat.getCurrentLocation(lm, p, signal, Executors.newSingleThreadExecutor()) { cont.resume(it) }
                }
            }
        }
        return fresh ?: providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
    }
}
