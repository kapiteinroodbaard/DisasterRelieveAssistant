package org.disasterrelieveassistant

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.data.AppDatabase
import org.disasterrelieveassistant.data.SqlEventStore
import org.disasterrelieveassistant.map.AddressIndex
import org.disasterrelieveassistant.sync.blob.FileBlobStore
import org.disasterrelieveassistant.ui.PhotoProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class StorageTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun eventstoreIsIdempotentEnVersleuteld() {
        val name = "test-${System.nanoTime()}.db"
        val db = AppDatabase(ctx, ByteArray(32) { 3 }, name)
        val store = SqlEventStore(db)
        val e = Event.create(Identity.generate(), Hlc(1, 0), MarkerAdded("m", "fire", "Brand", "", 52.0, 5.0))
        assertTrue(store.add(e))
        assertFalse(store.add(e))
        assertEquals(1, store.count())
        db.close()
        // Opnieuw openen met de sleutel: event is er nog.
        assertEquals(1, SqlEventStore(AppDatabase(ctx, ByteArray(32) { 3 }, name)).count())
        // Zonder sleutel (gewone SQLite) is het bestand onleesbaar.
        val file = ctx.getDatabasePath(name)
        try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { it.rawQuery("SELECT count(*) FROM events", null).use { c -> c.moveToFirst() } }
            fail("database had onleesbaar moeten zijn")
        } catch (expected: Exception) {
        }
        assertFalse(String(file.readBytes().copyOf(16)).startsWith("SQLite format"))
    }

    @Test
    fun grootFotoWordtOnder500KBGecomprimeerd() {
        // Ruis-foto van 4000x3000 als PNG (> 10 MB) die zich slecht laat comprimeren.
        val bmp = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        val rnd = Random(1)
        val px = IntArray(4000 * 3000) { Color.rgb(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256)) }
        bmp.setPixels(px, 0, 4000, 0, 0, 4000, 3000)
        val png = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        assertTrue("bron is ${png.size / 1024} KB", png.size > 10 * 1024 * 1024)
        val src = File(ctx.cacheDir, "big.png").apply { writeBytes(png) }
        val blobs = FileBlobStore(File(ctx.cacheDir, "blobs-${System.nanoTime()}"))
        val ref = PhotoProcessor.process(ctx, android.net.Uri.fromFile(src), blobs)
        assertTrue("volledig ${ref.full.size / 1024} KB", ref.full.size < 500 * 1024)
        assertTrue("voorvertoning ${ref.preview.size / 1024} KB", ref.preview.size < 40 * 1024)
        val decoded = android.graphics.BitmapFactory.decodeFile(blobs.file(ref.full)!!.path)
        assertEquals(1600, maxOf(decoded.width, decoded.height))
    }

    @Test
    fun adresindexZoektEnVindtDichtstbijzijnde() {
        val out = File(ctx.cacheDir, "addr-${System.nanoTime()}.db")
        val n = InstrumentationRegistry.getInstrumentation().context.assets.open("overpass-woerden.json").use { AddressIndex.build(it, out) }
        assertEquals(4, n)
        SQLiteDatabase.openDatabase(out.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            fun count(q: String) = db.rawQuery("SELECT count(*) FROM addr WHERE id IN (SELECT rowid FROM addr_fts WHERE content MATCH ?)", arrayOf(q)).use { c -> c.moveToFirst(); c.getInt(0) }
            assertEquals(2, count("molenstr*"))
            assertEquals(1, count("molenstr* 9*"))
            assertEquals(1, count("3441bb*"))
            assertEquals(1, count("westdampark*"))
        }
    }
}
