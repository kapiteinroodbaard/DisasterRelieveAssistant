package org.disasterrelieveassistant.sync.blob

import org.disasterrelieveassistant.core.crypto.Crypto
import org.disasterrelieveassistant.core.crypto.toHex
import org.disasterrelieveassistant.core.event.BlobRef
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * Content-addressed opslag van grote bestanden in delen (design D6). Elk deel heeft een eigen hash in de
 * [BlobRef]; een deel wordt alleen geaccepteerd als die hash klopt. Delen mogen in willekeurige volgorde en van
 * verschillende peers komen, zodat een onderbroken overdracht later verdergaat.
 */
interface BlobStore {
    fun hasChunk(ref: BlobRef, index: Int): Boolean
    fun readChunk(ref: BlobRef, index: Int): ByteArray?
    /** Slaat een deel op als de hash klopt; geeft false bij een corrupt deel. */
    fun writeChunk(ref: BlobRef, index: Int, data: ByteArray): Boolean
    fun missingChunks(ref: BlobRef): List<Int>
    fun isComplete(ref: BlobRef): Boolean = missingChunks(ref).isEmpty()
    /** Het volledige bestand, of null als nog niet alle delen binnen zijn. */
    fun file(ref: BlobRef): File?
    /** Slaat een lokaal gemaakt bestand op en geeft de verwijzing terug. */
    fun put(input: InputStream): BlobRef
    fun put(bytes: ByteArray): BlobRef = put(bytes.inputStream())
}

const val CHUNK_SIZE = 256 * 1024

/**
 * Bestandsopslag: een compleet blob staat als `<hash>.blob`; een onvolledig blob als losse `<hash>.parts/<i>`.
 * Zodra alle delen binnen zijn wordt het samengevoegd en worden de losse delen verwijderd.
 */
class FileBlobStore(private val dir: File) : BlobStore {
    init {
        dir.mkdirs()
    }

    private fun complete(ref: BlobRef) = File(dir, "${ref.hash}.blob")
    private fun partsDir(ref: BlobRef) = File(dir, "${ref.hash}.parts")
    private fun part(ref: BlobRef, i: Int) = File(partsDir(ref), i.toString())

    private fun chunkLength(ref: BlobRef, i: Int): Int =
        (minOf(ref.size, (i + 1).toLong() * CHUNK_SIZE) - i.toLong() * CHUNK_SIZE).toInt()

    @Synchronized
    override fun hasChunk(ref: BlobRef, index: Int) = complete(ref).exists() || part(ref, index).exists()

    @Synchronized
    override fun readChunk(ref: BlobRef, index: Int): ByteArray? {
        if (index !in ref.chunks.indices) return null
        val c = complete(ref)
        if (c.exists()) {
            RandomAccessFile(c, "r").use { raf ->
                val buf = ByteArray(chunkLength(ref, index))
                raf.seek(index.toLong() * CHUNK_SIZE)
                raf.readFully(buf)
                return buf
            }
        }
        val p = part(ref, index)
        return if (p.exists()) p.readBytes() else null
    }

    @Synchronized
    override fun writeChunk(ref: BlobRef, index: Int, data: ByteArray): Boolean {
        if (index !in ref.chunks.indices) return false
        if (Crypto.sha256Hex(data) != ref.chunks[index]) return false
        if (complete(ref).exists()) return true
        partsDir(ref).mkdirs()
        val tmp = File(partsDir(ref), "$index.tmp")
        tmp.writeBytes(data)
        tmp.renameTo(part(ref, index))
        if (ref.chunks.indices.all { part(ref, it).exists() }) assemble(ref)
        return true
    }

    private fun assemble(ref: BlobRef) {
        val tmp = File(dir, "${ref.hash}.assembling")
        val md = MessageDigest.getInstance("SHA-256")
        tmp.outputStream().use { out ->
            ref.chunks.indices.forEach { i ->
                val bytes = part(ref, i).readBytes()
                md.update(bytes)
                out.write(bytes)
            }
        }
        if (md.digest().toHex() == ref.hash) {
            tmp.renameTo(complete(ref))
            partsDir(ref).deleteRecursively()
        } else {
            // Delen kloppen afzonderlijk maar het geheel niet: alles opnieuw ophalen.
            tmp.delete()
            partsDir(ref).deleteRecursively()
        }
    }

    @Synchronized
    override fun missingChunks(ref: BlobRef): List<Int> =
        if (complete(ref).exists()) emptyList() else ref.chunks.indices.filter { !part(ref, it).exists() }

    @Synchronized
    override fun file(ref: BlobRef): File? = complete(ref).takeIf { it.exists() }

    @Synchronized
    override fun put(input: InputStream): BlobRef {
        val tmp = File.createTempFile("blob", ".tmp", dir)
        val whole = MessageDigest.getInstance("SHA-256")
        val chunks = ArrayList<String>()
        var size = 0L
        tmp.outputStream().use { out ->
            val buf = ByteArray(CHUNK_SIZE)
            while (true) {
                var n = 0
                while (n < CHUNK_SIZE) {
                    val r = input.read(buf, n, CHUNK_SIZE - n)
                    if (r < 0) break
                    n += r
                }
                if (n == 0) break
                out.write(buf, 0, n)
                whole.update(buf, 0, n)
                chunks += Crypto.sha256Hex(buf.copyOf(n))
                size += n
                if (n < CHUNK_SIZE) break
            }
        }
        val ref = BlobRef(whole.digest().toHex(), size, chunks)
        val target = complete(ref)
        if (target.exists()) tmp.delete() else tmp.renameTo(target)
        return ref
    }

    /**
     * Verwijdert blobs (compleet of half binnen) waarvan de hash niet in [keep] staat. Bestanden die jonger zijn dan
     * [minAgeMs] blijven staan: een net gemaakte foto heeft nog geen event dat ernaar verwijst. Geeft vrijgekomen bytes.
     */
    @Synchronized
    fun retainOnly(keep: Set<String>, minAgeMs: Long, now: Long = System.currentTimeMillis()): Long {
        var freed = 0L
        dir.listFiles()?.forEach { f ->
            val hash = f.name.substringBefore('.')
            if (hash in keep || now - f.lastModified() < minAgeMs) return@forEach
            when {
                f.name.endsWith(".blob") -> { freed += f.length(); f.delete() }
                f.name.endsWith(".parts") -> { freed += f.walkBottomUp().filter { it.isFile }.sumOf { it.length() }; f.deleteRecursively() }
            }
        }
        return freed
    }
}
