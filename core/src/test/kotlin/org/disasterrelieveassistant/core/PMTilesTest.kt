package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.pmtiles.PMTiles
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PMTilesTest {
    private val dir = Files.createTempDirectory("pm").toFile()

    @Test
    fun `tile-id volgens de specificatie`() {
        assertEquals(0L, PMTiles.zxyToTileId(0, 0, 0))
        assertEquals(1L, PMTiles.zxyToTileId(1, 0, 0))
        assertEquals(2L, PMTiles.zxyToTileId(1, 0, 1))
        assertEquals(3L, PMTiles.zxyToTileId(1, 1, 1))
        assertEquals(4L, PMTiles.zxyToTileId(1, 1, 0))
        assertEquals(5L, PMTiles.zxyToTileId(2, 0, 0))
        assertEquals(19078479L, PMTiles.zxyToTileId(12, 3423, 1763))
    }

    private fun tileBytes(z: Int, x: Long, y: Long) = "tile $z/$x/$y".toByteArray()

    /** Wereldarchief z0..8 met unieke inhoud per tegel, plus veel identieke "zee"-tegels. */
    private fun world(file: File) {
        val tiles = java.util.TreeMap<Long, ByteArray>()
        for (z in 0..8) for (x in 0 until (1L shl z)) for (y in 0 until (1L shl z)) {
            tiles[PMTiles.zxyToTileId(z, x, y)] = if (z >= 4 && x % 3 == 0L) "zee".toByteArray() else tileBytes(z, x, y)
        }
        val w = PMTiles.Writer(file)
        tiles.forEach { (id, b) -> w.add(id, b) }
        val template = PMTiles.Header(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, true, 2, 2, 1, 0, 8, 0, 0, 0, 0, 0, 0, 0)
        w.finish(template, """{"name":"test"}""".toByteArray(), 0, 8, doubleArrayOf(-85.0, -180.0, 85.0, 180.0))
    }

    @Test
    fun `schrijven en lezen inclusief leaf-directories`() {
        val f = File(dir, "world.pmtiles")
        world(f)
        PMTiles.Reader(PMTiles.FileSource(f)).use { r ->
            assertEquals(8, r.header.maxZoom)
            assertTrue("leaf directories gebruikt", r.header.leafLength > 0)
            val id = PMTiles.zxyToTileId(5, 7, 9)
            val (off, len) = r.find(longArrayOf(id)).getValue(id)
            assertArrayEquals(tileBytes(5, 7, 9), r.readTile(off, len))
            assertEquals("""{"name":"test"}""", String(r.metadataJson()))
            assertEquals((0..8).sumOf { 1L shl (2 * it) }, r.allEntries().sumOf { it.runLength.toLong() })
        }
    }

    @Test
    fun `uitsnede bevat precies de tegels van het gebied`() {
        val f = File(dir, "world2.pmtiles")
        world(f)
        val out = File(dir, "nl.pmtiles")
        val bbox = doubleArrayOf(50.7, 3.3, 53.6, 7.3) // Nederland
        val n = PMTiles.extract(PMTiles.FileSource(f), out, bbox, 0, 5)
        val expected = PMTiles.tileIds(bbox[0], bbox[1], bbox[2], bbox[3], 0, 5)
        assertEquals(expected.size, n)
        PMTiles.Reader(PMTiles.FileSource(out)).use { r ->
            assertEquals(5, r.header.maxZoom)
            val found = r.find(expected)
            assertEquals(expected.size, found.size)
            val z5x = PMTiles.lonToX(5.0, 5); val z5y = PMTiles.latToY(52.0, 5)
            val id = PMTiles.zxyToTileId(5, z5x, z5y)
            val (off, len) = found.getValue(id)
            val bytes = r.readTile(off, len)
            assertTrue(bytes.contentEquals(tileBytes(5, z5x, z5y)) || String(bytes) == "zee")
            assertTrue(r.find(longArrayOf(PMTiles.zxyToTileId(5, 0, 0))).isEmpty())
        }
    }

    @Test
    fun `samenvoegen van overzicht en detail`() {
        val f = File(dir, "world3.pmtiles")
        world(f)
        val bbox = doubleArrayOf(50.7, 3.3, 53.6, 7.3)
        val low = File(dir, "low.pmtiles"); val high = File(dir, "high.pmtiles"); val merged = File(dir, "m.pmtiles")
        val nLow = PMTiles.extract(PMTiles.FileSource(f), low, bbox, 0, 3)
        val nHigh = PMTiles.extract(PMTiles.FileSource(f), high, bbox, 4, 6)
        PMTiles.merge(listOf(high, low), merged)
        PMTiles.Reader(PMTiles.FileSource(merged)).use { r ->
            assertEquals(0, r.header.minZoom)
            assertEquals(6, r.header.maxZoom)
            assertEquals((nLow + nHigh).toLong(), r.allEntries().sumOf { it.runLength.toLong() })
        }
    }
}
