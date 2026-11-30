package org.disasterrelieveassistant.core

import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.AddressKeys
import org.disasterrelieveassistant.core.domain.NameParser
import org.disasterrelieveassistant.core.domain.Occupancy
import org.disasterrelieveassistant.core.domain.Person
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.core.domain.Severity
import org.disasterrelieveassistant.core.domain.TaskKind
import org.disasterrelieveassistant.core.domain.TaskStatus
import org.disasterrelieveassistant.core.event.AddressCorrected
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.AddressSafetySet
import org.disasterrelieveassistant.core.event.CommunityCreated
import org.disasterrelieveassistant.core.event.CommunityRenamed
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.EventCodec
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.HlcClock
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MarkerRemoved
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.NeedAdded
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.NeedRemoved
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.core.event.HeadquartersSet
import org.disasterrelieveassistant.core.event.OfferAdded
import org.disasterrelieveassistant.core.event.OfferRemoved
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonAddressSet
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonDetailsSet
import org.disasterrelieveassistant.core.event.PersonMerged
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonRemoved
import org.disasterrelieveassistant.core.event.PersonWhereaboutsSet
import org.disasterrelieveassistant.core.event.Safety
import org.disasterrelieveassistant.core.event.TaskCompleted
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Personen, afgeleide adressen en hun taken (specs people, households, task-coordination, community-identity). */
class PeopleTest {
    private val admin = Identity.generate()
    private val jan = Identity.generate()
    private val kees = Identity.generate()
    private var now = 1_000L
    private val clock = HlcClock({ now++ })
    private val events = ArrayList<Event>()
    private fun emit(who: Identity, body: EventBody) = Event.create(who, clock.tick(), body).also { events += it }
    private fun state() = Projector.project(events)

    private val kerkstraat = AddressRef(AddressKeys.fromIndex("Kerkstraat", "4", "1234 AB", "Stadje"), "Kerkstraat 4, Stadje", 52.0, 5.0)
    private val dorpsweg = AddressRef(AddressKeys.fromIndex("Dorpsweg", "12", "1234 AC", "Stadje"), "Dorpsweg 12, Stadje", 52.1, 5.1)

    init {
        emit(admin, CommunityCreated("c", "C", "Admin"))
        emit(admin, MemberAdded(jan.id, "Jan"))
        emit(admin, MemberAdded(kees.id, "Kees"))
    }

    private fun jansens() {
        emit(jan, PersonAdded("piet", "Piet", "Jansen", 3, listOf("rolstoel"), kerkstraat))
        emit(jan, PersonAdded("ria", "Ria", "Jansen", 3, address = kerkstraat))
    }

    private fun whereabouts(who: Identity, person: String, kind: WhereaboutsKind, markerId: String? = null, withPerson: String? = null) =
        emit(who, PersonWhereaboutsSet(person, kind, markerId = markerId, withPersonId = withPerson))

    // --- 2.1 events ---

    @Test
    fun `nieuwe events overleven encode en decode`() {
        val bodies = listOf(
            PersonAdded("p", "Piet", "Jansen", 3, listOf("insuline"), kerkstraat),
            PersonDetailsSet("p", "Pieter", "Jansen", 4, emptyList()),
            PersonAddressSet("p", null),
            PersonRemoved("p"),
            PersonContact("p", ContactKind.CALLED, "via de telefoon"),
            PersonHealthSet("p", Health.LIGHTLY_INJURED, via = true),
            PersonWhereaboutsSet("p", WhereaboutsKind.ADDRESS, address = dorpsweg, note = "bij zus"),
            NeedAdded("n", "p", NeedCategory.MEDICATION, "insuline"),
            OfferAdded("o", "p", "aggregaat"),
            AddressSafetySet(kerkstraat.key, Safety.UNSAFE),
            AddressCorrected(kerkstraat.key, "Kerkstraat 4", 52.0001, 5.0001),
            MemberPersonLinked(jan.id, "p"),
        )
        bodies.forEach { assertEquals(it, EventCodec.decodeBody(EventCodec.encodeBody(it))) }
    }

    @Test
    fun `oude huisevents worden overgeslagen`() {
        jansens()
        val template = events.last()
        events += template.copy(type = "house_created", body = """{"type":"house_created","houseId":"h","lat":1.0,"lon":2.0,"address":"x","group":1,"persons":[]}""")
        assertEquals(setOf("piet", "ria"), state().people.keys)
    }

    // --- import-contacts 1: groep optioneel ---

    @Test
    fun `persoon zonder groep en later een groep`() {
        emit(admin, PersonAdded("anna", "Anna", "de Vries", Person.NO_GROUP, address = kerkstraat))
        val anna = state().people["anna"]!!
        assertEquals(Person.NO_GROUP, anna.group)
        assertEquals("Geen groep", anna.groupLabel)
        assertEquals("toegevoegd (Geen groep, Kerkstraat 4, Stadje)", anna.history.single().text)

        emit(admin, PersonDetailsSet("anna", "Anna", "de Vries", 2))
        assertEquals("Groep 2", state().people["anna"]!!.groupLabel)
    }

    @Test
    fun `persoon zonder groep blijft leesbaar in het bestaande eventformaat`() {
        val body = PersonAdded("anna", "Anna", "de Vries", Person.NO_GROUP)
        val json = EventCodec.encodeBody(body)
        assertTrue(json.contains("\"group\":0"))
        assertEquals(body, EventCodec.decodeBody(json))
        // Zoals een 2.x-toestel het event ontvangt en weer leest.
        assertEquals(body, EventCodec.decodeBody("""{"type":"person_added","personId":"anna","givenName":"Anna","familyName":"de Vries","group":0}"""))
    }

    // --- usability-feedback ---

    @Test
    fun `beheerder hernoemt de community, anderen niet`() {
        emit(admin, CommunityRenamed("  Gemeente Emmen-Noord "))
        assertEquals("Gemeente Emmen-Noord", state().name)
        assertTrue(state().activity.any { it.text.contains("Gemeente Emmen-Noord") })
        emit(jan, CommunityRenamed("Jans club"))
        emit(admin, CommunityRenamed("   "))
        assertEquals("Gemeente Emmen-Noord", state().name)
        val body = CommunityRenamed("Gemeente Emmen-Noord")
        assertEquals(body, EventCodec.decodeBody(EventCodec.encodeBody(body)))
    }

    @Test
    fun `bewerken met de bestaande kwetsbaarheden wist ze niet`() {
        jansens()
        val piet = state().people["piet"]!!
        // Zoals de app bewerkt sinds kwetsbaarheden uit de schermen verdwenen zijn (design D2).
        emit(admin, PersonDetailsSet("piet", "Pieter", piet.familyName, piet.group, piet.vulnerabilities))
        assertEquals(listOf("rolstoel"), state().people["piet"]!!.vulnerabilities)
        assertEquals("Pieter", state().people["piet"]!!.givenName)
    }

    @Test
    fun `eigen status verouderd na de termijn`() {
        emit(admin, PersonAdded("wim", "Wim", "Lenaerts", 1))
        val hour = 3_600_000L
        val created = state().people["wim"]!!.createdAt.wall
        assertFalse(state().people["wim"]!!.selfStatusStale(6, created + 5 * hour)) // nooit gemeld: telt vanaf aanmaken
        assertTrue(state().people["wim"]!!.selfStatusStale(6, created + 7 * hour))
        now = created + 7 * hour
        emit(admin, PersonContact("wim", ContactKind.SELF))
        val wim = state().people["wim"]!!
        assertFalse(wim.selfStatusStale(6, now + hour)) // net gemeld
        assertTrue(wim.selfStatusStale(6, now + 7 * hour))
    }

    @Test
    fun `eigen status gevraagd zolang gezondheid onbekend`() {
        emit(admin, PersonAdded("wim", "Wim", "Lenaerts", 1))
        val created = state().people["wim"]!!.createdAt.wall
        assertTrue(state().people["wim"]!!.selfStatusDue(6, created + 1)) // net toegetreden, nog niets bekend
        emit(admin, PersonHealthSet("wim", Health.HEALTHY))
        assertFalse(state().people["wim"]!!.selfStatusDue(6, created + 1))
    }

    @Test
    fun `standaardomschrijving is kort en noemt wat je invult`() {
        jansens()
        val task = state().tasks.values.single { it.kind == TaskKind.STATUS_CHECK }
        assertTrue(task.description.length < 200)
        assertTrue(task.description.contains("gezondheid"))
        assertEquals("Taak", org.disasterrelieveassistant.core.domain.Labels.taskKind(TaskKind.COMMUNITY))
    }

    @Test
    fun `status opnemen is direct op te pakken en houdt aangepaste prioriteit bij heropenen`() {
        jansens()
        val id = Projector.statusTaskId(kerkstraat.key)
        var t = state().tasks[id]!!
        assertEquals(TaskStatus.OPEN, t.status)
        assertEquals(1, t.priority)
        assertEquals(1, t.maxHelpers)
        assertEquals(t.createdAt, t.openSince)
        emit(admin, org.disasterrelieveassistant.core.event.TaskTriaged(id, 3, 2))
        t = state().tasks[id]!!
        assertEquals(3, t.priority)
        assertEquals(2, t.maxHelpers)
        assertTrue(state().activity.any { it.text.startsWith("wijzigde de prioriteit naar") })
        emit(kees, PersonContact("piet", ContactKind.SEEN))
        emit(kees, PersonContact("ria", ContactKind.SEEN))
        assertEquals(TaskStatus.DONE, state().tasks[id]!!.status)
        emit(jan, PersonAdded("tom", "Tom", "Jansen", 3, address = kerkstraat))
        t = state().tasks[id]!!
        assertEquals(TaskStatus.OPEN, t.status)
        assertEquals(3, t.priority)
        assertEquals(state().people["tom"]!!.createdAt, t.openSince)
    }

    // --- 2.2 adressleutel ---

    @Test
    fun `adressleutel uit genormaliseerd adres`() {
        assertEquals(AddressKeys.fromIndex("Kerkstraat", "4", "1234 AB", "Stadje"), AddressKeys.fromIndex("kerkstraat", "4", "1234ab", "STADJE"))
        assertEquals(AddressKeys.fromIndex("Kerkstraat", "4 a", "", "Stadje"), AddressKeys.fromIndex("kerkstraat  ", "4A", "", " stadje"))
        assertNotEquals(AddressKeys.fromIndex("Kerkstraat", "4", "", "Stadje"), AddressKeys.fromIndex("Kerkstr.", "4", "", "Stadje"))
        assertNotEquals(AddressKeys.fromIndex("Kerkstraat", "4", "1234 AB", "Stadje"), AddressKeys.fromIndex("Kerkstraat", "6", "1234 AB", "Stadje"))
        assertNotEquals(AddressKeys.pinned(), AddressKeys.pinned())
        assertEquals("Piet Jansen", NameParser.join(" Piet ", "Jansen"))
        assertEquals("van der Berg", NameParser.familyName("Jan van der Berg"))
        assertEquals("Jan Willem" to "van der Berg", NameParser.split("Jan Willem van der Berg"))
        assertEquals("Wim" to "", NameParser.split("Wim"))
        assertTrue(NameParser.matches("jose jan", "José Jansen"))
        assertTrue(NameParser.matches("Berg", "Jan van der Berg"))
        assertFalse(NameParser.matches("Piet Jansen", "Ria Jansen"))
        assertFalse(NameParser.matches(" ", "Ria Jansen"))
    }

    // --- 2.3 personen ---

    @Test
    fun `persoon invoeren, wijzigen en zonder adres`() {
        jansens()
        emit(kees, PersonAdded("ali", "Ali", "Yilmaz", 5))
        emit(kees, PersonDetailsSet("piet", "Pieter", "Jansen", 4, listOf("rolstoel", "zuurstof")))
        val s = state()
        val piet = s.people["piet"]!!
        assertEquals("Pieter Jansen", piet.name)
        assertEquals(4, piet.group)
        assertEquals(listOf("rolstoel", "zuurstof"), piet.vulnerabilities)
        assertNull(s.people["ali"]!!.address)
        assertEquals(Health.UNKNOWN, s.people["ali"]!!.health)
        assertEquals(WhereaboutsKind.UNKNOWN, s.people["ali"]!!.whereabouts.kind)
        assertEquals(setOf(kerkstraat.key), s.addresses.keys)
    }

    @Test
    fun `alleen een beheerder verwijdert een persoon, met open behoeften`() {
        jansens()
        emit(jan, NeedAdded("n1", "piet", NeedCategory.MEDICAL, "wond verzorgen"))
        emit(kees, PersonRemoved("piet"))
        assertNotNull(state().people["piet"])
        emit(admin, PersonRemoved("piet"))
        val s = state()
        assertNull(s.people["piet"])
        assertNull(s.tasks[Projector.needTaskId("n1")])
        assertEquals(listOf("ria"), s.addresses[kerkstraat.key]!!.residents)
    }

    // --- 2.4 afgeleide adressen ---

    @Test
    fun `twee toestellen, hetzelfde adres`() {
        val viaJan = AddressRef(AddressKeys.fromIndex("Kerkstraat", "4", "1234 AB", "Stadje"), "Kerkstraat 4", 52.0, 5.0)
        val viaKees = AddressRef(AddressKeys.fromIndex("KERKSTRAAT", "4", "1234AB", "Stadje"), "Kerkstraat 4, Stadje", 52.00001, 5.00001)
        emit(jan, PersonAdded("piet", "Piet", "Jansen", 3, address = viaJan))
        emit(kees, PersonAdded("ria", "Ria", "Jansen", 3, address = viaKees))
        val s = state()
        assertEquals(1, s.addresses.size)
        assertEquals(listOf("piet", "ria"), s.addresses.values.single().residents)
        assertEquals(1, s.tasks.values.count { it.kind == TaskKind.STATUS_CHECK })
    }

    @Test
    fun `laatste bewoner verhuist en het adres verdwijnt`() {
        emit(jan, PersonAdded("tom", "Tom", "de Vries", 2, address = dorpsweg))
        assertNotNull(state().addresses[dorpsweg.key])
        emit(jan, PersonAddressSet("tom", kerkstraat))
        val s = state()
        assertNull(s.addresses[dorpsweg.key])
        assertNull(s.tasks[Projector.statusTaskId(dorpsweg.key)])
        assertEquals(listOf("tom"), s.addresses[kerkstraat.key]!!.residents)
    }

    @Test
    fun `correctie geldt voor alle bewoners en pandgegevens blijven bij het adres`() {
        jansens()
        emit(kees, AddressCorrected(kerkstraat.key, "Kerkstraat 4 (achterom)", 52.0002, 5.0002))
        emit(kees, AddressSafetySet(kerkstraat.key, Safety.UNSAFE))
        val s = state()
        listOf("piet", "ria").forEach {
            assertEquals(52.0002, s.people[it]!!.address!!.lat, 0.0)
            assertEquals("Kerkstraat 4 (achterom)", s.people[it]!!.address!!.label)
        }
        assertEquals(Safety.UNSAFE, s.addresses[kerkstraat.key]!!.safety)
        assertEquals(Health.UNKNOWN, s.people["piet"]!!.health)
    }

    // --- 2.5 contact en geschiedenis ---

    @Test
    fun `contactregels`() {
        jansens()
        emit(kees, PersonHealthSet("piet", Health.SERIOUSLY_INJURED))
        emit(jan, PersonHealthSet("ria", Health.HEALTHY, via = true))
        emit(jan, PersonContact("piet", ContactKind.CALLED))
        val s = state()
        assertEquals(ContactKind.CALLED, s.people["piet"]!!.lastContact!!.kind)
        assertEquals(jan.id, s.people["piet"]!!.lastContact!!.by)
        assertEquals(ContactKind.VIA_OTHER, s.people["ria"]!!.lastContact!!.kind)
        emit(admin, PersonAdded("x", "X", "Y", 1))
        assertNull(state().people["x"]!!.lastContact)
    }

    @Test
    fun `geschiedenis per persoon en per adres met auteur`() {
        jansens()
        emit(kees, PersonHealthSet("piet", Health.LIGHTLY_INJURED))
        emit(jan, AddressSafetySet(kerkstraat.key, Safety.SAFE))
        val s = state()
        val piet = s.people["piet"]!!
        assertEquals(listOf("toegevoegd (Groep 3, Kerkstraat 4, Stadje)", "Lichtgewond"), piet.history.map { it.text })
        assertEquals(kees.id, piet.history.last().author)
        assertEquals(
            listOf("Piet Jansen: toegevoegd (Groep 3, Kerkstraat 4, Stadje)", "Ria Jansen: toegevoegd (Groep 3, Kerkstraat 4, Stadje)", "Piet Jansen: Lichtgewond", "pand veilig"),
            s.addresses[kerkstraat.key]!!.history.map { it.text },
        )
    }

    // --- 2.6 bewoondheid, aanwezigen en tellingen ---

    @Test
    fun `verlaten woning`() {
        jansens()
        emit(jan, MarkerAdded("hal", "shelter", "Sporthal", "", 52.2, 5.2))
        whereabouts(jan, "piet", WhereaboutsKind.MARKER, markerId = "hal")
        emit(jan, PersonWhereaboutsSet("ria", WhereaboutsKind.ADDRESS, address = dorpsweg, note = "bij haar zus"))
        val a = state().addresses[kerkstraat.key]!!
        assertEquals(Occupancy.ABANDONED, a.occupancy)
        assertEquals(0, a.present.size)
    }

    @Test
    fun `logeerders tellen mee als aanwezig`() {
        jansens()
        emit(jan, PersonAdded("tom", "Tom", "de Vries", 2, address = dorpsweg))
        whereabouts(jan, "piet", WhereaboutsKind.HOME)
        whereabouts(jan, "ria", WhereaboutsKind.HOME)
        whereabouts(jan, "tom", WhereaboutsKind.WITH_PERSON, withPerson = "ria")
        val s = state()
        assertEquals(Occupancy.INHABITED, s.addresses[kerkstraat.key]!!.occupancy)
        assertEquals(3, s.addresses[kerkstraat.key]!!.present.size)
        assertEquals(Occupancy.ABANDONED, s.addresses[dorpsweg.key]!!.occupancy)
    }

    @Test
    fun `deels bekend en onbekend`() {
        jansens()
        assertEquals(Occupancy.UNKNOWN, state().addresses[kerkstraat.key]!!.occupancy)
        whereabouts(jan, "piet", WhereaboutsKind.AWAY_UNKNOWN)
        assertEquals(Occupancy.PARTLY_KNOWN, state().addresses[kerkstraat.key]!!.occupancy)
    }

    @Test
    fun `sporthal vult zich en opvang opgeheven`() {
        jansens()
        emit(jan, MarkerAdded("hal", "shelter", "Sporthal", "", 52.2, 5.2))
        whereabouts(jan, "piet", WhereaboutsKind.MARKER, markerId = "hal")
        whereabouts(kees, "ria", WhereaboutsKind.MARKER, markerId = "hal")
        assertEquals(setOf("piet", "ria"), state().peopleAt("hal").map { it.id }.toSet())
        emit(admin, MarkerRemoved("hal"))
        val s = state()
        assertTrue(s.peopleAt("hal").isEmpty())
        assertEquals(WhereaboutsKind.UNKNOWN, s.people["piet"]!!.whereabouts.kind)
        assertEquals("Opvangplek is opgeheven", s.people["piet"]!!.whereabouts.note)
    }

    @Test
    fun `ernst van persoon en adres`() {
        jansens()
        emit(jan, PersonHealthSet("piet", Health.HEALTHY))
        emit(jan, PersonHealthSet("ria", Health.HEALTHY))
        assertEquals(Severity.OK, state().addresses[kerkstraat.key]!!.severity)
        emit(jan, NeedAdded("n", "ria", NeedCategory.WATER_FOOD, "water"))
        assertEquals(Severity.NEEDS, state().people["ria"]!!.severity)
        assertEquals(Severity.NEEDS, state().addresses[kerkstraat.key]!!.severity)
        emit(jan, PersonHealthSet("ria", Health.LIGHTLY_INJURED))
        assertEquals(Severity.WARNING, state().people["ria"]!!.severity)
        emit(jan, PersonHealthSet("piet", Health.MISSING))
        assertEquals(Severity.CRITICAL, state().addresses[kerkstraat.key]!!.severity)
    }

    // --- 3.1 en 3.2 taken ---

    @Test
    fun `status opnemen per adres rondt zichzelf af en heropent bij een nieuwe bewoner`() {
        jansens()
        val id = Projector.statusTaskId(kerkstraat.key)
        assertEquals("Status opnemen: familie Jansen", state().tasks[id]!!.title)
        assertEquals(Projector.STATUS_CHECK_DESCRIPTION, state().tasks[id]!!.description)
        emit(jan, PersonHealthSet("piet", Health.HEALTHY))
        assertNull(state().tasks[id]!!.completedAt)
        emit(kees, PersonContact("ria", ContactKind.SEEN))
        val done = state().tasks[id]!!
        assertEquals(TaskStatus.DONE, done.status)
        assertEquals(kees.id, done.completedBy)
        emit(jan, PersonAdded("tom", "Tom", "Jansen", 3, address = kerkstraat))
        assertEquals(null, state().tasks[id]!!.completedAt)
        emit(jan, PersonContact("tom", ContactKind.SEEN))
        assertEquals(TaskStatus.DONE, state().tasks[id]!!.status)
    }

    @Test
    fun `status opnemen afronden over toestellen heen is volgorde-onafhankelijk`() {
        jansens()
        emit(jan, PersonContact("piet", ContactKind.SEEN))
        emit(kees, PersonContact("ria", ContactKind.SEEN))
        val reference = state()
        assertEquals(TaskStatus.DONE, reference.tasks[Projector.statusTaskId(kerkstraat.key)]!!.status)
        val rnd = Random(7)
        repeat(50) { assertEquals(reference, Projector.project(events.shuffled(rnd))) }
    }

    @Test
    fun `behoefte wordt taak met locatie uit verblijf`() {
        jansens()
        emit(jan, MarkerAdded("hal", "shelter", "Sporthal", "", 52.2, 5.2))
        emit(jan, NeedAdded("n", "ria", NeedCategory.SHELTER, "onderdak"))
        var t = state().tasks[Projector.needTaskId("n")]!!
        assertEquals(TaskKind.NEED, t.kind)
        assertEquals("Onderdak: onderdak — Ria Jansen", t.title)
        assertEquals(52.0, t.lat!!, 0.0)
        whereabouts(jan, "ria", WhereaboutsKind.MARKER, markerId = "hal")
        t = state().tasks[Projector.needTaskId("n")]!!
        assertEquals(52.2, t.lat!!, 0.0)
        assertTrue(state().people["ria"]!!.openNeeds.isNotEmpty())
        emit(admin, TaskCompleted(t.id))
        assertTrue(state().people["ria"]!!.openNeeds.isEmpty())
        emit(jan, OfferAdded("o", "piet", "aggregaat"))
        assertEquals(2, state().tasks.size)
    }

    @Test
    fun `oud hulpaanbod wordt genegeerd`() {
        jansens()
        val before = state().people["piet"]!!.history.size
        val tasks = state().tasks.keys
        emit(jan, OfferAdded("o", "piet", "aggregaat"))
        emit(jan, OfferRemoved("o"))
        emit(jan, OfferRemoved("bestaat-niet"))
        assertEquals(before, state().people["piet"]!!.history.size)
        assertEquals(2, state().people.size)
        assertEquals(tasks, state().tasks.keys)
    }

    @Test
    fun `behoefte verwijderen haalt ook de taak weg`() {
        jansens()
        emit(jan, NeedAdded("n", "ria", NeedCategory.WATER_FOOD, "water"))
        val added = events.last()
        assertNotNull(state().tasks[Projector.needTaskId("n")])
        emit(kees, NeedRemoved("n"))
        val s = state()
        assertTrue(s.people["ria"]!!.needs.isEmpty())
        assertNull(s.tasks[Projector.needTaskId("n")])
        assertEquals(Severity.UNKNOWN, s.people["ria"]!!.severity)
        assertTrue(s.people["ria"]!!.history.last().text.startsWith("behoefte vervallen"))
        // Hetzelfde NeedAdded nogmaals ontvangen brengt de behoefte niet terug, ook niet in een andere volgorde.
        events += added
        assertTrue(state().people["ria"]!!.needs.isEmpty())
        assertEquals(state(), Projector.project(events.shuffled(Random(3))))
    }

    @Test
    fun `hoofdkwartier alleen door een beheerder`() {
        val hq = HeadquartersRef("Kerkgebouw", "Kerkstraat 1, Stadje", 52.0, 5.0)
        emit(jan, HeadquartersSet(hq))
        assertNull(state().settings.headquarters)
        emit(admin, HeadquartersSet(hq))
        assertEquals(hq, state().settings.headquarters)
        emit(admin, HeadquartersSet(null))
        assertNull(state().settings.headquarters)
    }

    // --- 4.1 koppelen ---

    @Test
    fun `hulpverlener koppelen aan een persoon`() {
        jansens()
        emit(jan, MemberPersonLinked(jan.id, "piet"))
        assertEquals(jan.id, state().people["piet"]!!.linkedMember)
        assertEquals("piet", state().personOf(jan.id)!!.id)
        assertTrue(state().people["piet"]!!.isHelper)
        assertFalse(state().people["ria"]!!.isHelper)
        // Een ander lid kan niet koppelen en niet overnemen.
        emit(kees, MemberPersonLinked(jan.id, "ria"))
        emit(kees, MemberPersonLinked(kees.id, "piet"))
        assertEquals("piet", state().personOf(jan.id)!!.id)
        assertNull(state().personOf(kees.id))
        // Zelf status doorgeven telt als "zelf".
        emit(jan, PersonHealthSet("piet", Health.HEALTHY))
        assertEquals(ContactKind.SELF, state().people["piet"]!!.lastContact!!.kind)
        // Beheerder koppelt om en ontkoppelt.
        emit(admin, MemberPersonLinked(kees.id, "piet"))
        assertNull(state().personOf(jan.id))
        assertEquals("piet", state().personOf(kees.id)!!.id)
        emit(admin, MemberPersonLinked(kees.id, null))
        assertFalse(state().people.values.any { it.linkedMember != null })
    }

    // --- 8.1 prestaties ---

    @Test
    fun `projectie met 1000 personen blijft snel`() {
        repeat(1000) { i ->
            val addr = AddressRef("adr:$i", "Straat ${i / 3}", 52.0 + i * 1e-4, 5.0)
            val who = if (i % 2 == 0) jan else kees
            emit(who, PersonAdded("p$i", "Voornaam$i", "Familie${i / 3}", i % 12, address = AddressRef("adr:${i / 3}", addr.label, addr.lat, addr.lon)))
            emit(who, PersonHealthSet("p$i", Health.entries[i % Health.entries.size]))
            emit(who, PersonWhereaboutsSet("p$i", if (i % 4 == 0) WhereaboutsKind.AWAY_UNKNOWN else WhereaboutsKind.HOME))
            if (i % 10 == 0) emit(who, NeedAdded("n$i", "p$i", NeedCategory.WATER_FOOD, "water"))
        }
        repeat(3) { Projector.project(events) } // opwarmen
        val ms = (1..5).map { kotlin.system.measureTimeMillis { Projector.project(events) } }.sorted()[2]
        val s = state()
        assertEquals(1000, s.people.size)
        assertEquals(334, s.addresses.size)
        assertTrue("projectie duurde $ms ms", ms < 200)
    }

    @Test
    fun `samenvoegen neemt nieuwste status, hulpvragen, geschiedenis en koppeling over`() {
        emit(admin, PersonAdded("fam", "Fam.", "de Graaf", 0, address = kerkstraat))
        emit(jan, PersonAdded("dub", "mevr.", "De Graaf", 2))
        emit(jan, PersonHealthSet("dub", Health.LIGHTLY_INJURED))
        emit(jan, NeedAdded("n1", "dub", NeedCategory.OTHER, "koud, geen licht"))
        emit(kees, MemberPersonLinked(kees.id, "dub"))
        emit(jan, PersonWhereaboutsSet("piet", WhereaboutsKind.UNKNOWN))
        emit(jan, PersonAdded("buur", "Buur", "Man", 0))
        emit(jan, PersonWhereaboutsSet("buur", WhereaboutsKind.WITH_PERSON, withPersonId = "dub"))

        // Alleen een coordinator mag samenvoegen.
        emit(jan, PersonMerged("dub", "fam"))
        assertNotNull(state().people["dub"])

        emit(admin, PersonMerged("dub", "fam"))
        val s = state()
        assertNull(s.people["dub"])
        assertEquals("fam", s.mergedPeople["dub"])
        val fam = s.people["fam"]!!
        assertEquals(Health.LIGHTLY_INJURED, fam.health)
        assertEquals(kerkstraat.key, fam.address!!.key)
        assertEquals(2, fam.group)
        assertEquals(listOf("koud, geen licht"), fam.openNeeds.map { it.text })
        assertEquals("fam", s.tasks["need:n1"]!!.personId)
        assertEquals(kees.id, fam.linkedMember)
        assertEquals("fam", s.people["buur"]!!.whereabouts.withPersonId)
        assertTrue(fam.history.any { it.text.startsWith("samengevoegd met mevr. De Graaf") })
        assertTrue(fam.history.any { it.text.contains("koud, geen licht") })
    }

    @Test
    fun `events over een samengevoegde persoon van een telefoon die het nog niet wist komen bij de overgebleven persoon`() {
        emit(admin, PersonAdded("fam", "Fam.", "Bosman", 0, address = kerkstraat))
        emit(jan, PersonAdded("dub", "Wim", "Bosman", 0))
        emit(admin, PersonMerged("dub", "fam"))
        // Jan wist nog niets van het samenvoegen: status telt, naam en adres van het dubbel niet.
        emit(jan, PersonHealthSet("dub", Health.HEALTHY))
        emit(jan, NeedAdded("n2", "dub", NeedCategory.OTHER, "medicijnen"))
        emit(jan, PersonDetailsSet("dub", "Willem", "Bosman", 0))
        emit(jan, PersonAddressSet("dub", dorpsweg))
        val fam = state().people["fam"]!!
        assertEquals(Health.HEALTHY, fam.health)
        assertEquals(listOf("medicijnen"), fam.openNeeds.map { it.text })
        assertEquals("Fam. Bosman", fam.name)
        assertEquals(kerkstraat.key, fam.address!!.key)
        assertEquals(1, state().people.size)
        // Doorgaand samenvoegen: wat in "fam" opging volgt mee naar de volgende.
        emit(admin, PersonAdded("bos", "W.", "Bosman", 0, address = kerkstraat))
        emit(admin, PersonMerged("fam", "bos"))
        emit(jan, PersonContact("dub", ContactKind.SEEN))
        assertEquals("bos", state().mergedPeople["dub"])
        assertNotNull(state().people["bos"]!!.lastContact)
    }
}
