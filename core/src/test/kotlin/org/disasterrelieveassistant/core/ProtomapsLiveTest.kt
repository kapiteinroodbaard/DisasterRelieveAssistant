package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.pmtiles.PMTiles
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Alleen met DRA_NET_TEST=1: haalt een echte uitsnede uit de publieke Protomaps-build. */
class ProtomapsLiveTest {
    @Test
    fun `uitsnede van een stad uit de live build`() {
        assumeTrue(System.getenv("DRA_NET_TEST") == "1")
        val build = System.getenv("DRA_BUILD") ?: "20261027"
        val src = PMTiles.HttpSource("https://build.protomaps.com/$build.pmtiles")
        val bbox = doubleArrayOf(52.065, 4.85, 52.105, 4.91) // Woerden
        val dir = File(System.getenv("DRA_OUT") ?: System.getProperty("java.io.tmpdir"))
        val low = File(dir, "woerden-low.pmtiles"); val high = File(dir, "woerden-high.pmtiles")
        val t0 = System.currentTimeMillis()
        val nLow = PMTiles.extract(src, low, bbox, 0, 12)
        val nHigh = PMTiles.extract(src, high, bbox, 13, 15)
        println("overzicht: $nLow tegels, ${low.length() / 1024} KB; detail: $nHigh tegels, ${high.length() / 1024} KB; " +
            "${src.bytesRead / 1024} KB opgehaald in ${System.currentTimeMillis() - t0} ms")
        PMTiles.Reader(PMTiles.FileSource(high)).use { r -> println(String(r.metadataJson()).take(300)) }
        assertTrue(nLow > 10 && nHigh > 10)
    }
}
