package org.disasterrelieveassistant.map

import android.database.sqlite.SQLiteDatabase
import android.util.JsonReader
import org.disasterrelieveassistant.core.domain.Geo
import org.disasterrelieveassistant.core.event.BBox
import org.disasterrelieveassistant.data.Repository
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.disasterrelieveassistant.data.Fixed
import org.disasterrelieveassistant.core.i18n.tr

data class Address(val street: String, val number: String, val postcode: String, val city: String, val lat: Double, val lon: Double) {
    val label: String get() = listOf("$street $number".trim(), city).filter { it.isNotBlank() }.joinToString(", ")
}

/**
 * Offline adresindex per kaartpakket (spec offline-map, design D9): een SQLite-bestand met FTS4-zoekindex,
 * gebouwd uit één Overpass-query naar alle objecten met een huisnummer in het gebied. Openbare OSM-data,
 * dus niet versleuteld; wordt als blob gedeeld.
 */
object AddressIndex {

    fun overpassQuery(b: BBox) =
        "[out:json][timeout:180];nwr[\"addr:housenumber\"](${b.south},${b.west},${b.north},${b.east});out center tags qt;"

    /** Haalt adressen op en bouwt het indexbestand. Geeft het aantal adressen terug. */
    fun download(overpassUrl: String, bbox: BBox, out: File): Int {
        // Gebruiksbeleid Overpass: bij 429 (te druk) of 504 (geen ruimte) 30 seconden wachten en dan opnieuw.
        repeat(3) { attempt ->
            val c = URL(overpassUrl).openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 20_000
            c.readTimeout = 240_000
            c.setRequestProperty("User-Agent", Fixed.USER_AGENT)
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            try {
                c.outputStream.use { it.write(("data=" + URLEncoder.encode(overpassQuery(bbox), "UTF-8")).toByteArray()) }
                val code = c.responseCode
                if (code == 200) return c.inputStream.use { build(it, out) }
                if ((code != 429 && code != 504) || attempt == 2) error(tr("Overpass antwoordde met HTTP %s", code))
            } finally {
                c.disconnect()
            }
            Thread.sleep(30_000)
        }
        error(tr("Overpass niet bereikbaar"))
    }

    fun build(json: InputStream, out: File): Int {
        out.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(out, null)
        var count = 0
        try {
            db.execSQL("CREATE TABLE addr (id INTEGER PRIMARY KEY, street TEXT, number TEXT, postcode TEXT, city TEXT, lat REAL, lon REAL)")
            db.execSQL("CREATE VIRTUAL TABLE addr_fts USING fts4(content)")
            db.beginTransaction()
            val ins = db.compileStatement("INSERT INTO addr (street, number, postcode, city, lat, lon) VALUES (?,?,?,?,?,?)")
            val fts = db.compileStatement("INSERT INTO addr_fts (rowid, content) VALUES (?,?)")
            JsonReader(json.reader().buffered()).use { r ->
                r.beginObject()
                while (r.hasNext()) {
                    if (r.nextName() != "elements") { r.skipValue(); continue }
                    r.beginArray()
                    while (r.hasNext()) {
                        val a = readElement(r) ?: continue
                        ins.clearBindings()
                        ins.bindString(1, a.street); ins.bindString(2, a.number); ins.bindString(3, a.postcode); ins.bindString(4, a.city)
                        ins.bindDouble(5, a.lat); ins.bindDouble(6, a.lon)
                        val id = ins.executeInsert()
                        fts.clearBindings()
                        fts.bindLong(1, id)
                        fts.bindString(2, "${a.street} ${a.number} ${a.postcode} ${a.postcode.replace(" ", "")} ${a.city}")
                        fts.executeInsert()
                        count++
                    }
                    r.endArray()
                }
                r.endObject()
            }
            db.execSQL("CREATE INDEX addr_lat ON addr(lat)")
            db.setTransactionSuccessful()
        } finally {
            if (db.inTransaction()) db.endTransaction()
            db.close()
        }
        return count
    }

    private fun readElement(r: JsonReader): Address? {
        var lat: Double? = null; var lon: Double? = null
        val tags = HashMap<String, String>()
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "lat" -> lat = r.nextDouble()
                "lon" -> lon = r.nextDouble()
                "center" -> {
                    r.beginObject()
                    while (r.hasNext()) when (r.nextName()) { "lat" -> lat = r.nextDouble(); "lon" -> lon = r.nextDouble(); else -> r.skipValue() }
                    r.endObject()
                }
                "tags" -> {
                    r.beginObject()
                    while (r.hasNext()) { val k = r.nextName(); tags[k] = r.nextString() }
                    r.endObject()
                }
                else -> r.skipValue()
            }
        }
        r.endObject()
        val number = tags["addr:housenumber"] ?: return null
        return Address(
            tags["addr:street"] ?: tags["addr:place"] ?: "", number, tags["addr:postcode"] ?: "", tags["addr:city"] ?: "",
            lat ?: return null, lon ?: return null,
        )
    }

    // --- Zoeken ---

    private val open = HashMap<String, SQLiteDatabase>()

    private fun databases(repo: Repository): List<SQLiteDatabase> =
        repo.state.value.activeMapPackages.sortedByDescending { it.event.createdAt }.mapNotNull { p ->
            val ref = p.event.addresses ?: return@mapNotNull null
            val f = repo.blobs.file(ref) ?: return@mapNotNull null
            synchronized(open) {
                open.getOrPut(ref.hash) { SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY) }
            }
        }

    private fun row(c: android.database.Cursor) = Address(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getDouble(4), c.getDouble(5))

    /** Staat er een actief kaartpakket met adresindex op dit toestel? */
    fun available(repo: Repository): Boolean = runCatching { databases(repo).isNotEmpty() }.getOrDefault(false)

    /** Zoekt op straat, huisnummer, postcode en plaats (prefixen), bijv. "kerkstr 12". */
    fun search(repo: Repository, text: String, limit: Int = 30): List<Address> = search(databases(repo), text, limit)

    fun search(dbs: List<SQLiteDatabase>, text: String, limit: Int = 30): List<Address> {
        val tokens = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        val match = tokens.joinToString(" ") { "$it*" }
        val out = LinkedHashMap<String, Address>()
        for (db in dbs) {
            db.rawQuery(
                "SELECT street, number, postcode, city, lat, lon FROM addr WHERE id IN (SELECT rowid FROM addr_fts WHERE content MATCH ?) LIMIT ?",
                arrayOf(match, (limit * 3).toString()),
            ).use { c -> while (c.moveToNext()) row(c).let { out.putIfAbsent(it.label, it) } }
        }
        val numberToken = tokens.firstOrNull { it.first().isDigit() }
        return out.values.sortedWith(compareBy<Address> { if (numberToken != null && it.number.lowercase() == numberToken) 0 else 1 }
            .thenBy { it.street }.thenBy { it.number.filter(Char::isDigit).toIntOrNull() ?: 0 }).take(limit)
    }

    /** Dichtstbijzijnde adres binnen [maxMeters]. */
    fun nearest(repo: Repository, lat: Double, lon: Double, maxMeters: Double = 60.0): Address? {
        val d = maxMeters / 111_000.0
        var best: Address? = null
        var bestDist = Double.MAX_VALUE
        for (db in databases(repo)) {
            db.rawQuery(
                "SELECT street, number, postcode, city, lat, lon FROM addr WHERE lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?",
                arrayOf((lat - d).toString(), (lat + d).toString(), (lon - 2 * d).toString(), (lon + 2 * d).toString()),
            ).use { c ->
                while (c.moveToNext()) {
                    val a = row(c)
                    val dist = Geo.distance(lat, lon, a.lat, a.lon)
                    if (dist < bestDist && dist <= maxMeters) { best = a; bestDist = dist }
                }
            }
        }
        return best
    }

    fun nearestLabel(repo: Repository, lat: Double, lon: Double): String? = runCatching { nearest(repo, lat, lon)?.label }.getOrNull()
}
