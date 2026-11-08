package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.AddressKeys
import org.disasterrelieveassistant.core.domain.ContactImport
import org.disasterrelieveassistant.core.domain.ContactImport.ParsedAddress
import org.disasterrelieveassistant.core.domain.ContactImport.Status
import org.disasterrelieveassistant.core.domain.IndexAddress
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.PersonAdded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mensen importeren uit contacten: adres parseren, matchen en ontdubbelen (change import-contacts, design D3–D5). */
class ContactImportTest {
    private fun idx(street: String, number: String, city: String, postcode: String = "9401 AA") =
        IndexAddress(street, number, postcode, city, 53.0, 6.5)

    // --- 2.1 parseren ---

    @Test
    fun `straat, huisnummer en plaats`() {
        assertEquals(ParsedAddress("Houtweg", "122", "Assen"), ContactImport.parseAddress("Houtweg 122, Assen"))
        assertEquals(ParsedAddress("Van der Waalsstraat", "3", "Emmen"), ContactImport.parseAddress("Van der Waalsstraat 3, Emmen"))
    }

    @Test
    fun `huisnummer met toevoeging`() {
        assertEquals("122a", ContactImport.parseAddress("Houtweg 122a, Assen")!!.number)
        assertEquals("122-1", ContactImport.parseAddress("Houtweg 122-1, Assen")!!.number)
        assertEquals("122 A", ContactImport.parseAddress("Houtweg 122 A, Assen")!!.number)
    }

    @Test
    fun `afwijkende vormen`() {
        assertEquals(ParsedAddress("Houtweg", "122", "Assen"), ContactImport.parseAddress("  Houtweg   122 ,Assen "))
        assertEquals(ParsedAddress("Houtweg", "122", "Assen"), ContactImport.parseAddress("Houtweg 122 Assen"))
        assertEquals(ParsedAddress("Houtweg", "122", "Assen"), ContactImport.parseAddress("Houtweg 122, 9401 AB Assen"))
        assertEquals(ParsedAddress("Houtweg", "122", "Assen"), ContactImport.parseAddress("Houtweg 122, bovenwoning, Assen"))
        assertEquals(ParsedAddress("Houtweg", "122", ""), ContactImport.parseAddress("Houtweg 122"))
    }

    @Test
    fun `zonder huisnummer of straat geen adres`() {
        assertNull(ContactImport.parseAddress("Houtweg, Assen"))
        assertNull(ContactImport.parseAddress("122, Assen"))
        assertNull(ContactImport.parseAddress(" "))
    }

    // --- 2.2 matchen ---

    @Test
    fun `een treffer met dezelfde plaats is gevonden`() {
        val houtweg = idx("Houtweg", "122", "Assen")
        val m = ContactImport.classify(ContactImport.parseAddress("houtweg 122, ASSEN")!!, listOf(houtweg, idx("Houtweg", "12", "Assen")))
        assertEquals(Status.FOUND, m.status)
        assertEquals(houtweg, m.address)
    }

    @Test
    fun `afwijkende plaats moet gecontroleerd worden`() {
        val m = ContactImport.classify(ContactImport.parseAddress("Dorpsstraat 5, Emmen")!!, listOf(idx("Dorpsstraat", "5", "Klijndijk")))
        assertEquals(Status.CHECK, m.status)
        assertEquals("Klijndijk", m.address!!.city)
    }

    @Test
    fun `toevoeging telt mee`() {
        val m = ContactImport.classify(ContactImport.parseAddress("Kerkstraat 4a, Assen")!!, listOf(idx("Kerkstraat", "4", "Assen"), idx("Kerkstraat", "4A", "Assen")))
        assertEquals(Status.FOUND, m.status)
        assertEquals("4A", m.address!!.number)
        assertEquals(Status.NOT_FOUND, ContactImport.classify(ParsedAddress("Kerkstraat", "4b", "Assen"), listOf(idx("Kerkstraat", "4", "Assen"))).status)
    }

    @Test
    fun `meerdere of geen treffers is niet gevonden`() {
        val twee = listOf(idx("Dorpsstraat", "5", "Klijndijk"), idx("Dorpsstraat", "5", "Odoorn", "7873 AA"))
        assertEquals(Status.NOT_FOUND, ContactImport.classify(ParsedAddress("Dorpsstraat", "5", "Emmen"), twee).status)
        assertEquals(Status.FOUND, ContactImport.classify(ParsedAddress("Dorpsstraat", "5", "Odoorn"), twee).status)
        assertEquals(Status.NOT_FOUND, ContactImport.classify(ParsedAddress("Nieuweweg", "9", "Assen"), emptyList()).status)
        // Afkortingen worden niet geraden, net als bij handmatig zoeken.
        assertEquals(Status.NOT_FOUND, ContactImport.classify(ParsedAddress("Kerkstr.", "4", "Assen"), listOf(idx("Kerkstraat", "4", "Assen"))).status)
    }

    @Test
    fun `dubbele indexregels voor hetzelfde adres tellen als een`() {
        val houtweg = idx("Houtweg", "122", "Assen")
        assertEquals(Status.FOUND, ContactImport.classify(ParsedAddress("Houtweg", "122", "Assen"), listOf(houtweg, houtweg.copy(lat = 53.0001))).status)
    }

    // --- 2.3 ontdubbelen ---

    @Test
    fun `zelfde naam op zelfde adres is dubbel, ander adres niet`() {
        val admin = Identity.generate()
        var now = 1L
        val clock = HlcClock({ now++ })
        val houtweg = idx("Houtweg", "122", "Assen").toRef()
        val events = listOf(
            Event.create(admin, clock.tick(), CommunityCreated("c", "C", "A")),
            Event.create(admin, clock.tick(), PersonAdded("p", "José", "van der Berg", Person.NO_GROUP, address = houtweg)),
            Event.create(admin, clock.tick(), PersonAdded("q", "Kees", "Bakker", 2)),
        )
        val existing = ContactImport.existingKeys(Projector.project(events))
        assertTrue(ContactImport.personKey("jose", "Van der Berg", houtweg.key) in existing)
        assertFalse(ContactImport.personKey("José", "van der Berg", "adr:anders") in existing)
        assertFalse(ContactImport.personKey("Josefien", "van der Berg", houtweg.key) in existing)
        assertEquals(1, existing.size) // Kees heeft geen adres
    }

    @Test
    fun `contactadrestekst als sleutel van de onthoudtabel`() {
        assertEquals(ContactImport.addressTextKey("Nieuweweg 9, Assen"), ContactImport.addressTextKey(" nieuweweg  9 ,ASSEN"))
        assertFalse(ContactImport.addressTextKey("Nieuweweg 9, Assen") == ContactImport.addressTextKey("Nieuweweg 9a, Assen"))
    }

    // --- 2.4 zelfde sleutel als handmatig kiezen ---

    @Test
    fun `geimporteerd indexadres heeft dezelfde sleutel als handmatig gekozen`() {
        val gevonden = ContactImport.classify(ContactImport.parseAddress("Houtweg 122, Assen")!!, listOf(idx("Houtweg", "122", "Assen", "9401 AB"))).address!!
        val handmatig = AddressRef(AddressKeys.fromIndex("Houtweg", "122", "9401 AB", "Assen"), "Houtweg 122, Assen", 53.0, 6.5)
        assertEquals(handmatig, gevonden.toRef())
    }

    @Test
    fun sorteertOpAchternaamZonderHoofdletterEnAccent() {
        val namen = listOf("Piet" to "", "Anna" to "van der Berg", "Émile" to "Bakker", "Cor" to "Aalbers", "Ria" to "bakker")
        val gesorteerd = namen.sortedBy { ContactImport.sortKey(it.first, it.second) }.map { it.first }
        assertEquals(listOf("Cor", "Émile", "Ria", "Piet", "Anna"), gesorteerd)
    }

    @Test
    fun zoektOpNaamInWillekeurigeVolgorde() {
        assertTrue(ContactImport.matchesQuery("Jan", "de Vries", "vries jan"))
        assertTrue(ContactImport.matchesQuery("Jan", "de Vries", "jan de vr"))
        assertTrue(ContactImport.matchesQuery("Émile", "Bakker", "emile"))
        assertFalse(ContactImport.matchesQuery("Jan", "de Vries", "piet"))
        assertTrue(ContactImport.matchesQuery("Jan", "de Vries", "  "))
    }

    @Test
    fun toontAchternaamEerst() {
        assertEquals("Jansen, Piet", ContactImport.displayName("Piet", "Jansen"))
        assertEquals("van der Berg, Anna", ContactImport.displayName("Anna", "van der Berg"))
        assertEquals("Piet", ContactImport.displayName("Piet", ""))
        assertEquals("Jansen", ContactImport.displayName("", "Jansen"))
    }
}
