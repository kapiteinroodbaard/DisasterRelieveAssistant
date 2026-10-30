package org.disasterrelieveassistant

import android.Manifest
import android.content.ContentProviderOperation
import android.database.sqlite.SQLiteDatabase
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.disasterrelieveassistant.core.domain.ContactImport.Status
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.data.ContactMatcher
import org.disasterrelieveassistant.data.Contacts
import org.disasterrelieveassistant.data.ImportMemory
import org.disasterrelieveassistant.map.AddressIndex
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Contacten lezen, onthoudtabel en matchen tegen een kleine adresindex (change import-contacts, taken 3.1–3.3). */
@RunWith(AndroidJUnit4::class)
class ContactImportTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val tag = "dra-test-${System.nanoTime()}"
    private val created = ArrayList<Long>()

    @Before
    fun grant() {
        listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)
            .forEach { instr.uiAutomation.grantRuntimePermission(ctx.packageName, it) }
    }

    @After
    fun cleanup() {
        created.forEach { id ->
            ctx.contentResolver.delete(ContactsContract.RawContacts.CONTENT_URI, "${ContactsContract.RawContacts._ID} = ?", arrayOf("$id"))
        }
    }

    private fun contact(given: String, family: String, home: String? = null, work: String? = null) {
        val ops = arrayListOf(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null).build(),
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                .withValue(ContactsContract.Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                .withValue(StructuredName.GIVEN_NAME, given)
                .withValue(StructuredName.FAMILY_NAME, "$family $tag").build(),
        )
        listOfNotNull(work?.let { it to StructuredPostal.TYPE_WORK }, home?.let { it to StructuredPostal.TYPE_HOME }).forEach { (text, type) ->
            ops += ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                .withValue(ContactsContract.Data.MIMETYPE, StructuredPostal.CONTENT_ITEM_TYPE)
                .withValue(StructuredPostal.TYPE, type)
                .withValue(StructuredPostal.FORMATTED_ADDRESS, text).build()
        }
        val res = ctx.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
        created += res[0].uri!!.lastPathSegment!!.toLong()
    }

    private fun mine() = Contacts.read(ctx).filter { it.familyName.endsWith(tag) }

    @Test
    fun leestNaamEnThuisadres() {
        contact("Anna", "van der Berg", home = "Houtweg 122, Assen", work = "Stationsplein 1, Assen")
        contact("Kees", "Bakker")
        contact("Ria", "Jansen", home = "Houtweg 122\nAssen")
        val read = mine()
        assertEquals(listOf("Kees", "Ria", "Anna"), read.map { it.givenName }) // op achternaam: Bakker, Jansen, van der Berg
        val anna = read.single { it.givenName == "Anna" }
        assertEquals("van der Berg $tag", anna.familyName)
        assertEquals("Houtweg 122, Assen", anna.homeAddress)
        assertNull(read.single { it.givenName == "Kees" }.homeAddress)
        assertEquals("Houtweg 122, Assen", read.single { it.givenName == "Ria" }.homeAddress)
    }

    @Test
    fun onthoudtabelOverleeftHerstartEnWissen() {
        val file = File(ctx.cacheDir, "$tag.json")
        val ref = AddressRef("pin:x", "Hoeve De Linde", 53.0, 6.5)
        ImportMemory(file).put("Nieuweweg 9, Assen", ref)
        assertEquals(ref, ImportMemory(file).get(" nieuweweg 9 , ASSEN"))
        ImportMemory(file).clear()
        assertNull(ImportMemory(file).get("Nieuweweg 9, Assen"))
        assertTrue(!file.exists())
    }

    @Test
    fun matchtTegenAdresindex() {
        val json = """{"elements":[
            {"type":"node","lat":53.0,"lon":6.5,"tags":{"addr:street":"Houtweg","addr:housenumber":"122","addr:postcode":"9401 AB","addr:city":"Assen"}},
            {"type":"node","lat":53.0,"lon":6.5,"tags":{"addr:street":"Houtweg","addr:housenumber":"12","addr:postcode":"9401 AB","addr:city":"Assen"}},
            {"type":"node","lat":52.8,"lon":6.9,"tags":{"addr:street":"Dorpsstraat","addr:housenumber":"5","addr:postcode":"7894 AA","addr:city":"Klijndijk"}}
        ]}"""
        val file = File(ctx.cacheDir, "$tag.sqlite")
        AddressIndex.build(json.byteInputStream(), file)
        val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        val memory = ImportMemory(File(ctx.cacheDir, "$tag-mem.json"))
        fun row(home: String?) = ContactMatcher.match(Contacts.Entry(1, "Piet", "Jansen", home), memory) { AddressIndex.search(listOf(db), it, 200) }
        try {
            val houtweg = row("Houtweg 122, Assen")
            assertEquals(Status.FOUND, houtweg.status)
            assertEquals("Houtweg 122, Assen", houtweg.address!!.label)
            assertTrue(houtweg.ready)
            assertEquals(Status.CHECK, row("Dorpsstraat 5, Emmen").status)
            assertEquals(Status.NOT_FOUND, row("Nieuweweg 9, Assen").status)
            assertEquals(Status.NO_ADDRESS, row(null).status)
            // Met de hand opgelost: daarna gevonden via de onthoudtabel.
            memory.put("Nieuweweg 9, Assen", AddressRef("pin:y", "Nieuweweg 9", 53.0, 6.5))
            assertTrue(row("Nieuweweg 9, Assen").ready)
        } finally {
            db.close(); file.delete(); memory.clear()
        }
    }
}
