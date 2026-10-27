package org.disasterrelieveassistant.sync

import org.disasterrelieveassistant.sync.blob.CHUNK_SIZE
import org.disasterrelieveassistant.sync.blob.FileBlobStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import kotlin.random.Random

class BlobStoreTest {
    private fun store() = FileBlobStore(Files.createTempDirectory("b").toFile())

    @Test
    fun `corrupte delen worden geweigerd en goede samengevoegd`() {
        val src = store()
        val data = Random(3).nextBytes(CHUNK_SIZE * 3 + 7)
        val ref = src.put(data)
        assertEquals(4, ref.chunks.size)
        val dst = store()
        val bad = src.readChunk(ref, 1)!!.also { it[0] = (it[0] + 1).toByte() }
        assertFalse(dst.writeChunk(ref, 1, bad))
        for (i in listOf(3, 0, 2, 1)) assertTrue(dst.writeChunk(ref, i, src.readChunk(ref, i)!!))
        assertTrue(dst.isComplete(ref))
        assertArrayEquals(data, dst.file(ref)!!.readBytes())
        assertArrayEquals(src.readChunk(ref, 3), dst.readChunk(ref, 3))
    }
}
