package org.disasterrelieveassistant.core.pmtiles

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

/**
 * Minimale PMTiles v3-implementatie (design D9): lezen via byte-ranges (lokaal bestand of HTTP), een uitsnede
 * maken van een gebied en zoomniveaus, en archieven samenvoegen. Zo halen we alleen ons gebied uit de publieke
 * Protomaps-build, zonder losse tegels te scrapen.
 */
object PMTiles {

    // --- Tile-id's (Hilbert-volgorde per zoomniveau) ---

    fun zxyToTileId(z: Int, x: Long, y: Long): Long {
        var acc = 0L
        for (t in 0 until z) acc += 1L shl (2 * t)
        val n = 1L shl z
        var rx: Long
        var ry: Long
        var d = 0L
        var tx = x
        var ty = y
        var s = n / 2
        while (s > 0) {
            rx = if (tx and s > 0) 1 else 0
            ry = if (ty and s > 0) 1 else 0
            d += s * s * ((3 * rx) xor ry)
            if (ry == 0L) {
                if (rx == 1L) { tx = s - 1 - tx; ty = s - 1 - ty }
                val t = tx; tx = ty; ty = t
            }
            s /= 2
        }
        return acc + d
    }

    fun lonToX(lon: Double, z: Int): Long = floor((lon + 180.0) / 360.0 * (1 shl z)).toLong().coerceIn(0, (1L shl z) - 1)
    fun latToY(lat: Double, z: Int): Long {
        val r = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
        return floor((1 - ln(tan(r) + 1 / kotlin.math.cos(r)) / PI) / 2 * (1 shl z)).toLong().coerceIn(0, (1L shl z) - 1)
    }
    fun yToLat(y: Long, z: Int): Double = Math.toDegrees(atan(sinh(PI * (1 - 2.0 * y / (1 shl z)))))

    /** Alle tile-id's binnen een gebied voor de gegeven zoomniveaus. */
    fun tileIds(south: Double, west: Double, north: Double, east: Double, minZoom: Int, maxZoom: Int): LongArray {
        val ids = ArrayList<Long>()
        for (z in minZoom..maxZoom) {
            val x0 = lonToX(west, z); val x1 = lonToX(east, z)
            val y0 = latToY(north, z); val y1 = latToY(south, z)
            for (x in x0..x1) for (y in y0..y1) ids += zxyToTileId(z, x, y)
        }
        return ids.toLongArray().also { it.sort() }
    }

    // --- Byte-bronnen ---

    interface Source : AutoCloseable {
        /** Totale grootte als die bekend is (lokaal bestand). */
        val size: Long? get() = null
        fun read(offset: Long, length: Int): ByteArray
        override fun close() {}
    }

    class FileSource(file: File) : Source {
        private val raf = RandomAccessFile(file, "r")
        override val size: Long = file.length()
        @Synchronized
        override fun read(offset: Long, length: Int): ByteArray {
            val b = ByteArray(length)
            raf.seek(offset)
            raf.readFully(b)
            return b
        }
        override fun close() = raf.close()
    }

    class HttpSource(private val url: String, private val userAgent: String = "DisasterRelieveAssistant") : Source {
        var bytesRead = 0L
            private set

        override fun read(offset: Long, length: Int): ByteArray {
            var attempt = 0
            while (true) {
                try {
                    val c = URL(url).openConnection() as HttpURLConnection
                    c.connectTimeout = 15_000
                    c.readTimeout = 60_000
                    c.setRequestProperty("Range", "bytes=$offset-${offset + length - 1}")
                    c.setRequestProperty("User-Agent", userAgent)
                    try {
                        if (c.responseCode != 206) error("Server ondersteunt geen byte-ranges (HTTP ${c.responseCode})")
                        val b = c.inputStream.use { it.readBytes() }
                        if (b.size != length) error("Onvolledig antwoord (${b.size}/$length bytes)")
                        bytesRead += b.size
                        return b
                    } finally {
                        c.disconnect()
                    }
                } catch (e: Exception) {
                    if (++attempt >= 3) throw e
                    Thread.sleep(1000L * attempt)
                }
            }
        }
    }

    // --- Header en directories ---

    data class Header(
        val rootOffset: Long, val rootLength: Long,
        val metadataOffset: Long, val metadataLength: Long,
        val leafOffset: Long, val leafLength: Long,
        val dataOffset: Long, val dataLength: Long,
        val addressedTiles: Long, val tileEntries: Long, val tileContents: Long,
        val clustered: Boolean,
        val internalCompression: Int, val tileCompression: Int, val tileType: Int,
        val minZoom: Int, val maxZoom: Int,
        val minLonE7: Int, val minLatE7: Int, val maxLonE7: Int, val maxLatE7: Int,
        val centerZoom: Int, val centerLonE7: Int, val centerLatE7: Int,
    ) {
        fun toBytes(): ByteArray {
            val b = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
            b.put("PMTiles".toByteArray()); b.put(3)
            listOf(rootOffset, rootLength, metadataOffset, metadataLength, leafOffset, leafLength, dataOffset, dataLength,
                addressedTiles, tileEntries, tileContents).forEach { b.putLong(it) }
            b.put(if (clustered) 1 else 0); b.put(internalCompression.toByte()); b.put(tileCompression.toByte()); b.put(tileType.toByte())
            b.put(minZoom.toByte()); b.put(maxZoom.toByte())
            b.putInt(minLonE7); b.putInt(minLatE7); b.putInt(maxLonE7); b.putInt(maxLatE7)
            b.put(centerZoom.toByte()); b.putInt(centerLonE7); b.putInt(centerLatE7)
            return b.array()
        }

        companion object {
            fun parse(bytes: ByteArray): Header {
                require(String(bytes, 0, 7) == "PMTiles" && bytes[7].toInt() == 3) { "Geen PMTiles v3-archief" }
                val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                b.position(8)
                val l = LongArray(11) { b.long }
                val clustered = b.get().toInt() == 1
                val ic = b.get().toInt(); val tc = b.get().toInt(); val tt = b.get().toInt()
                val minZ = b.get().toInt() and 0xff; val maxZ = b.get().toInt() and 0xff
                val minLon = b.int; val minLat = b.int; val maxLon = b.int; val maxLat = b.int
                val cz = b.get().toInt() and 0xff; val cLon = b.int; val cLat = b.int
                return Header(l[0], l[1], l[2], l[3], l[4], l[5], l[6], l[7], l[8], l[9], l[10], clustered, ic, tc, tt,
                    minZ, maxZ, minLon, minLat, maxLon, maxLat, cz, cLon, cLat)
            }
        }
    }

    data class Entry(val tileId: Long, val offset: Long, val length: Int, val runLength: Int)

    const val HEADER_SIZE = 127
    const val COMPRESSION_NONE = 1
    const val COMPRESSION_GZIP = 2

    private fun decompress(bytes: ByteArray, compression: Int): ByteArray = when (compression) {
        COMPRESSION_NONE, 0 -> bytes
        COMPRESSION_GZIP -> GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        else -> error("Niet-ondersteunde compressie $compression")
    }

    private fun gzip(bytes: ByteArray): ByteArray = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(bytes) } }.toByteArray()

    private fun readVarint(b: ByteBuffer): Long {
        var result = 0L
        var shift = 0
        while (true) {
            val byte = b.get().toInt() and 0xff
            result = result or ((byte and 0x7f).toLong() shl shift)
            if (byte and 0x80 == 0) return result
            shift += 7
        }
    }

    private fun writeVarint(o: ByteArrayOutputStream, v: Long) {
        var x = v
        while (x >= 0x80) { o.write(((x and 0x7f) or 0x80).toInt()); x = x ushr 7 }
        o.write(x.toInt())
    }

    fun deserializeDirectory(bytes: ByteArray): List<Entry> {
        val b = ByteBuffer.wrap(bytes)
        val n = readVarint(b).toInt()
        val ids = LongArray(n); val runs = IntArray(n); val lens = IntArray(n); val offs = LongArray(n)
        var last = 0L
        for (i in 0 until n) { last += readVarint(b); ids[i] = last }
        for (i in 0 until n) runs[i] = readVarint(b).toInt()
        for (i in 0 until n) lens[i] = readVarint(b).toInt()
        for (i in 0 until n) {
            val v = readVarint(b)
            offs[i] = if (v == 0L && i > 0) offs[i - 1] + lens[i - 1] else v - 1
        }
        return List(n) { Entry(ids[it], offs[it], lens[it], runs[it]) }
    }

    fun serializeDirectory(entries: List<Entry>): ByteArray {
        val o = ByteArrayOutputStream()
        writeVarint(o, entries.size.toLong())
        var last = 0L
        entries.forEach { writeVarint(o, it.tileId - last); last = it.tileId }
        entries.forEach { writeVarint(o, it.runLength.toLong()) }
        entries.forEach { writeVarint(o, it.length.toLong()) }
        entries.forEachIndexed { i, e ->
            if (i > 0 && e.offset == entries[i - 1].offset + entries[i - 1].length) writeVarint(o, 0) else writeVarint(o, e.offset + 1)
        }
        return o.toByteArray()
    }

    // --- Lezen ---

    class Reader(private val source: Source) : AutoCloseable {
        val header: Header
        private val root: List<Entry>
        private val leafCache = HashMap<Long, List<Entry>>()

        init {
            val start = source.read(0, (source.size ?: 16384L).coerceAtMost(16384L).toInt())
            header = Header.parse(start)
            val rootBytes = if (header.rootOffset + header.rootLength <= start.size) {
                start.copyOfRange(header.rootOffset.toInt(), (header.rootOffset + header.rootLength).toInt())
            } else source.read(header.rootOffset, header.rootLength.toInt())
            root = deserializeDirectory(decompress(rootBytes, header.internalCompression))
        }

        fun metadataJson(): ByteArray =
            if (header.metadataLength == 0L) "{}".toByteArray()
            else decompress(source.read(header.metadataOffset, header.metadataLength.toInt()), header.internalCompression)

        private fun leaf(e: Entry): List<Entry> = leafCache.getOrPut(e.offset) {
            deserializeDirectory(decompress(source.read(header.leafOffset + e.offset, e.length), header.internalCompression))
        }

        /** Zoekt de tile-entries voor de gevraagde (gesorteerde) tile-id's. Resultaat: tileId → (offset, lengte). */
        fun find(ids: LongArray): Map<Long, Pair<Long, Int>> {
            val out = HashMap<Long, Pair<Long, Int>>()
            fun walk(dir: List<Entry>, lo: Int, hi: Int) {
                if (lo >= hi) return
                for ((i, e) in dir.withIndex()) {
                    val end = if (e.runLength > 0) e.tileId + e.runLength else if (i + 1 < dir.size) dir[i + 1].tileId else Long.MAX_VALUE
                    var a = lowerBound(ids, e.tileId, lo, hi)
                    val b = lowerBound(ids, end, lo, hi)
                    if (a >= b) continue
                    if (e.runLength > 0) {
                        while (a < b) { out[ids[a]] = e.offset to e.length; a++ }
                    } else {
                        walk(leaf(e), a, b)
                    }
                }
            }
            walk(root, 0, ids.size)
            return out
        }

        /** Alle tile-entries in het archief (voor samenvoegen van lokale bestanden). */
        fun allEntries(): List<Entry> {
            val out = ArrayList<Entry>()
            fun walk(dir: List<Entry>): Unit = dir.forEach { if (it.runLength > 0) out += it else walk(leaf(it)) }
            walk(root)
            return out
        }

        fun readTile(offset: Long, length: Int): ByteArray = source.read(header.dataOffset + offset, length)

        fun readRange(offset: Long, length: Int): ByteArray = source.read(header.dataOffset + offset, length)

        override fun close() = source.close()

        private fun lowerBound(a: LongArray, v: Long, lo: Int, hi: Int): Int {
            var l = lo; var h = hi
            while (l < h) { val m = (l + h) ushr 1; if (a[m] < v) l = m + 1 else h = m }
            return l
        }
    }

    // --- Schrijven ---

    /** Schrijft een geclusterd archief; [tiles] moet op tile-id gesorteerd zijn. */
    class Writer(private val file: File) {
        private val tmpData = File(file.path + ".data")
        private val data = tmpData.outputStream().buffered()
        private val entries = ArrayList<Entry>()
        private val byContent = HashMap<String, Pair<Long, Int>>()
        private var dataLength = 0L
        private var contents = 0L

        /** Voegt een tegel toe; identieke inhoud (bijv. zee) wordt één keer opgeslagen. */
        fun add(tileId: Long, bytes: ByteArray, contentKey: String? = null) {
            require(entries.isEmpty() || tileId > entries.last().tileId) { "tile-id's moeten oplopen" }
            val key = contentKey ?: org.disasterrelieveassistant.core.crypto.Crypto.sha256Hex(bytes)
            val existing = byContent[key]
            val (off, len) = existing ?: (dataLength to bytes.size).also {
                data.write(bytes); dataLength += bytes.size; contents++; byContent[key] = it
            }
            val last = entries.lastOrNull()
            if (last != null && last.offset == off && last.tileId + last.runLength == tileId) {
                entries[entries.size - 1] = last.copy(runLength = last.runLength + 1)
            } else {
                entries += Entry(tileId, off, len, 1)
            }
        }

        fun finish(template: Header, metadata: ByteArray, minZoom: Int, maxZoom: Int, bounds: DoubleArray) {
            data.close()
            val (rootBytes, leafBytes) = buildDirectories(entries)
            val meta = gzip(metadata)
            val rootOffset = HEADER_SIZE.toLong()
            val metaOffset = rootOffset + rootBytes.size
            val leafOffset = metaOffset + meta.size
            val dataOffset = leafOffset + leafBytes.size
            val addressed = entries.sumOf { it.runLength.toLong() }
            val (s, w, n, e) = bounds.toList()
            val header = template.copy(
                rootOffset = rootOffset, rootLength = rootBytes.size.toLong(),
                metadataOffset = metaOffset, metadataLength = meta.size.toLong(),
                leafOffset = leafOffset, leafLength = leafBytes.size.toLong(),
                dataOffset = dataOffset, dataLength = dataLength,
                addressedTiles = addressed, tileEntries = entries.size.toLong(), tileContents = contents,
                clustered = true, internalCompression = COMPRESSION_GZIP,
                minZoom = minZoom, maxZoom = maxZoom,
                minLonE7 = (w * 1e7).toInt(), minLatE7 = (s * 1e7).toInt(), maxLonE7 = (e * 1e7).toInt(), maxLatE7 = (n * 1e7).toInt(),
                centerZoom = ((minZoom + maxZoom) / 2).coerceAtMost(maxZoom),
                centerLonE7 = ((w + e) / 2 * 1e7).toInt(), centerLatE7 = ((s + n) / 2 * 1e7).toInt(),
            )
            val tmp = File(file.path + ".tmp")
            tmp.outputStream().buffered().use { out: OutputStream ->
                out.write(header.toBytes()); out.write(rootBytes); out.write(meta); out.write(leafBytes)
                tmpData.inputStream().use { it.copyTo(out) }
            }
            tmpData.delete()
            file.delete()
            tmp.renameTo(file)
        }

        private fun buildDirectories(entries: List<Entry>): Pair<ByteArray, ByteArray> {
            val root = gzip(serializeDirectory(entries))
            if (root.size <= 16384 - HEADER_SIZE) return root to ByteArray(0)
            var leafSize = 4096
            while (true) {
                val leaves = ByteArrayOutputStream()
                val rootEntries = ArrayList<Entry>()
                entries.chunked(leafSize).forEach { chunk ->
                    val bytes = gzip(serializeDirectory(chunk))
                    rootEntries += Entry(chunk.first().tileId, leaves.size().toLong(), bytes.size, 0)
                    leaves.write(bytes)
                }
                val r = gzip(serializeDirectory(rootEntries))
                if (r.size <= 16384 - HEADER_SIZE) return r to leaves.toByteArray()
                leafSize *= 2
            }
        }
    }

    // --- Uitsnede en samenvoegen ---

    data class Progress(val tilesDone: Int, val tilesTotal: Int, val bytes: Long)

    /**
     * Haalt de tegels van [bbox] (zuid, west, noord, oost) voor [minZoom]..[maxZoom] uit [source] en schrijft ze naar
     * [out]. Aaneengesloten byte-ranges worden samen opgehaald om het aantal verzoeken klein te houden.
     */
    fun extract(
        source: Source, out: File, bbox: DoubleArray, minZoom: Int, maxZoom: Int,
        onProgress: (Progress) -> Unit = {},
    ): Int {
        Reader(source).use { r ->
            val minZ = maxOf(minZoom, r.header.minZoom)
            val maxZ = minOf(maxZoom, r.header.maxZoom)
            val ids = tileIds(bbox[0], bbox[1], bbox[2], bbox[3], minZ, maxZ)
            val found = r.find(ids)
            val uniqueRanges = found.values.distinct().sortedBy { it.first }
            // Ranges samenvoegen: gat < 64 KB en blok < 4 MB.
            val blocks = ArrayList<Pair<Long, Long>>()
            for ((off, len) in uniqueRanges) {
                val end = off + len
                val last = blocks.lastOrNull()
                if (last != null && off - last.second < 65_536 && end - last.first < 4_000_000) blocks[blocks.size - 1] = last.first to maxOf(last.second, end)
                else blocks += off to end
            }
            val content = HashMap<Long, ByteArray>()
            var bytes = 0L
            var done = 0
            for ((start, end) in blocks) {
                val chunk = r.readRange(start, (end - start).toInt())
                bytes += chunk.size
                uniqueRanges.filter { it.first in start until end }.forEach { (off, len) ->
                    content[off] = chunk.copyOfRange((off - start).toInt(), (off - start).toInt() + len)
                    done++
                }
                onProgress(Progress(done, uniqueRanges.size, bytes))
            }
            val w = Writer(out)
            found.keys.sorted().forEach { id ->
                val (off, _) = found.getValue(id)
                w.add(id, content.getValue(off), contentKey = off.toString())
            }
            w.finish(r.header, r.metadataJson(), minZ, maxZ, bbox)
            return found.size
        }
    }

    /**
     * Voegt lokale archieven samen tot één bestand. Bij dezelfde tegel wint het eerste archief in [inputs]
     * (geef het nieuwste pakket eerst).
     */
    fun merge(inputs: List<File>, out: File) {
        require(inputs.isNotEmpty())
        val readers = inputs.map { Reader(FileSource(it)) }
        try {
            val chosen = java.util.TreeMap<Long, Pair<Int, Entry>>()
            readers.forEachIndexed { i, r ->
                r.allEntries().forEach { e ->
                    for (k in 0 until e.runLength) {
                        val id = e.tileId + k
                        if (id !in chosen) chosen[id] = i to e
                    }
                }
            }
            val w = Writer(out)
            chosen.forEach { (id, pair) ->
                val (i, e) = pair
                w.add(id, readers[i].readTile(e.offset, e.length), contentKey = "$i:${e.offset}")
            }
            val hs = readers.map { it.header }
            val bounds = doubleArrayOf(
                hs.minOf { it.minLatE7 } / 1e7, hs.minOf { it.minLonE7 } / 1e7,
                hs.maxOf { it.maxLatE7 } / 1e7, hs.maxOf { it.maxLonE7 } / 1e7,
            )
            w.finish(hs.first(), readers.first().metadataJson(), hs.minOf { it.minZoom }, hs.maxOf { it.maxZoom }, bounds)
        } finally {
            readers.forEach { it.close() }
        }
    }
}
