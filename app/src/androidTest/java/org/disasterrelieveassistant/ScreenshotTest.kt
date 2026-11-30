package org.disasterrelieveassistant

import android.content.Intent
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.disasterrelieveassistant.core.crypto.Identity
import org.disasterrelieveassistant.core.domain.AddressKeys
import org.disasterrelieveassistant.core.domain.CommunityLocation
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.core.event.AnnouncementPosted
import org.disasterrelieveassistant.core.event.AnnouncementReceived
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventBody
import org.disasterrelieveassistant.core.event.HeadquartersRef
import org.disasterrelieveassistant.core.event.Health
import org.disasterrelieveassistant.core.event.MarkerAdded
import org.disasterrelieveassistant.core.event.MemberAdded
import org.disasterrelieveassistant.core.event.MemberPersonLinked
import org.disasterrelieveassistant.core.event.NeedAdded
import org.disasterrelieveassistant.core.event.NeedCategory
import org.disasterrelieveassistant.core.event.PersonAdded
import org.disasterrelieveassistant.core.event.PersonContact
import org.disasterrelieveassistant.core.event.PersonHealthSet
import org.disasterrelieveassistant.core.event.PersonWhereaboutsSet
import org.disasterrelieveassistant.core.event.ContactKind
import org.disasterrelieveassistant.core.event.Role
import org.disasterrelieveassistant.core.event.RoleChanged
import org.disasterrelieveassistant.core.event.TaskCreated
import org.disasterrelieveassistant.core.event.TaskJoined
import org.disasterrelieveassistant.core.event.TaskTriaged
import org.disasterrelieveassistant.core.event.WhereaboutsKind
import org.disasterrelieveassistant.core.domain.Projector
import org.disasterrelieveassistant.data.Repository
import org.disasterrelieveassistant.ui.Screen
import org.disasterrelieveassistant.ui.Tab
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Screenshots voor F-Droid (fastlane/metadata/android/en-US/images/phoneScreenshots): vult een verzonnen gemeenschap
 * en legt de hoofdschermen vast. Draait alleen met `-e screenshots true` (zie scripts/screenshots.sh), want hij
 * downloadt een offline kaart en vult de app met voorbeelddata.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    private val instr = InstrumentationRegistry.getInstrumentation()
    private val ctx = instr.targetContext
    private val repo by lazy { Repository.get(ctx) }

    // Een stukje Utrecht als kaart; namen en adressen zijn verzonnen.
    private val lat = 52.0907
    private val lon = 5.1214

    @Test
    fun screenshots() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("screenshots") == "true")
        grantPermissions()
        seed()
        waitForMap()

        val intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        pause(6_000)
        shot("1", Tab.NOW)
        shot("2", Tab.MAP, settle = 8_000)
        shot("3", Tab.TASKS) { tap(0.44, 0.152) } // tabblad "Open" (Pixel 7-emulator, 1080x2400)
        shot("4", Tab.PEOPLE)
        shot("5", screen = Screen.PersonDetail("ria"))
        shot("6", screen = Screen.Announcements)
    }

    private fun shot(name: String, tab: Tab? = null, screen: Screen? = null, settle: Long = 2_500, then: () -> Unit = {}) {
        instr.runOnMainSync {
            val nav = MainActivity.nav
            while (nav.stack.size > 1) nav.back()
            tab?.let { nav.selectTab(it) }
            screen?.let { nav.go(it) }
        }
        pause(settle)
        then()
        pause(1_500)
        val bmp = instr.uiAutomation.takeScreenshot() ?: error("geen screenshot")
        val dir = File(ctx.getExternalFilesDir(null), "screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun pause(ms: Long) = Thread.sleep(ms)

    /** Tik op een plek op het scherm, als fractie van breedte en hoogte. */
    private fun tap(x: Double, y: Double) {
        val m = ctx.resources.displayMetrics
        instr.uiAutomation.executeShellCommand("input tap ${(m.widthPixels * x).toInt()} ${(m.heightPixels * y).toInt()}").close()
    }

    private fun grantPermissions() {
        listOf(
            "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "ACCESS_BACKGROUND_LOCATION", "POST_NOTIFICATIONS",
            "BLUETOOTH_SCAN", "BLUETOOTH_CONNECT", "BLUETOOTH_ADVERTISE", "NEARBY_WIFI_DEVICES", "CAMERA", "READ_CONTACTS",
        ).forEach { p -> runCatching { instr.uiAutomation.grantRuntimePermission(ctx.packageName, "android.permission.$p") } }
    }

    private fun addr(street: String, nr: String, dLat: Double, dLon: Double) =
        AddressRef(AddressKeys.fromIndex(street, nr, "3500 AA", "Voorbeeld"), "$street $nr", lat + dLat, lon + dLon)

    /** Events van een ander lid, alsof ze via synchronisatie binnenkwamen. */
    private fun from(who: Identity, body: EventBody) {
        repo.events.add(Event.create(who, repo.clock.tick(), body))
    }

    private fun seed() {
        if (repo.identity.value == null) repo.createIdentity("Jan de Vries")
        val me = repo.me!!
        if (repo.credentials.value == null) {
            repo.createCommunity(
                "Gemeenschap Voorbeeld", CommunityLocation(lat, lon, "Voorbeeld", 1.0),
                HeadquartersRef("Kerk", "Kerkplein 1", lat, lon),
            )
        }
        repo.settings.update { it.copy(selfSetupAsked = true, tutorialsOn = false) }

        val esther = Identity.generate(); val kees = Identity.generate(); val lisa = Identity.generate(); val thomas = Identity.generate()
        listOf(esther to "Esther", kees to "Kees", lisa to "Lisa", thomas to "Thomas").forEach { (id, n) -> repo.emit(MemberAdded(id.id, n)) }
        repo.emit(RoleChanged(esther.id, Role.ADMIN))

        val linde = addr("Lindelaan", "3", 0.0021, -0.0030)
        val molen = addr("Molenweg", "14", -0.0025, 0.0032)
        val kerkpad = addr("Kerkpad", "7", 0.0009, 0.0014)
        val esdoorn = addr("Esdoornlaan", "21", -0.0040, -0.0021)
        val beuken = addr("Beukenlaan", "9", 0.0036, 0.0040)
        val kastanje = addr("Kastanjelaan", "2", -0.0012, -0.0048)
        val dorp = addr("Dorpsstraat", "40", 0.0045, -0.0005)
        val populier = addr("Populierenlaan", "5", -0.0049, 0.0011)
        listOf(
            PersonAdded("jan", "Jan", "de Vries", 1, address = linde),
            PersonAdded("ria", "Ria", "Bakker", 1, address = molen),
            PersonAdded("gert", "Gert", "Smit", 2, address = kerkpad),
            PersonAdded("ina", "Ina", "Smit", 2, address = kerkpad),
            PersonAdded("henk", "Henk", "Visser", 2, address = esdoorn),
            PersonAdded("marieke", "Marieke", "Visser", 2, address = esdoorn),
            PersonAdded("daan", "Daan", "Visser", 2, address = esdoorn),
            PersonAdded("joke", "Joke", "Verhoef", 3, address = beuken),
            PersonAdded("willem", "Willem", "Bosman", 3, address = kastanje),
            PersonAdded("kees", "Kees", "Mulder", 3, address = dorp),
            PersonAdded("lisa", "Lisa", "de Wit", 1, address = populier),
            PersonAdded("thomas", "Thomas", "de Wit", 1, address = populier),
        ).forEach { repo.emit(it) }
        repo.emit(MemberPersonLinked(me, "jan"))
        from(kees, MemberPersonLinked(kees.id, "kees"))
        from(lisa, MemberPersonLinked(lisa.id, "lisa"))
        from(thomas, MemberPersonLinked(thomas.id, "thomas"))

        repo.emit(MarkerAdded("kerk", "shelter", "Kerk (opvang)", "Open tot 23:00, dekens aanwezig", lat, lon))
        repo.emit(MarkerAdded("laad", "charging", "Laadpunt", "Aggregaat, stekkerdoos in de hal", lat + 0.0003, lon + 0.0006))
        from(kees, MarkerAdded("boom", "tree_down", "", "Boom over het fietspad", lat - 0.0018, lon + 0.0018))
        from(lisa, MarkerAdded("weg", "road_closed", "", "Afgezet door de brandweer", lat + 0.0030, lon - 0.0040))

        repo.emit(PersonHealthSet("jan", Health.HEALTHY)); repo.emit(PersonContact("jan", ContactKind.SELF))
        from(thomas, PersonHealthSet("ria", Health.LIGHTLY_INJURED))
        from(thomas, NeedAdded("n-ria", "ria", NeedCategory.MEDICATION, "Medicijnen ophalen, nog voor 2 dagen"))
        from(lisa, PersonHealthSet("gert", Health.HEALTHY)); from(lisa, PersonHealthSet("ina", Health.HEALTHY))
        from(lisa, PersonWhereaboutsSet("gert", WhereaboutsKind.MARKER, markerId = "kerk"))
        from(lisa, PersonWhereaboutsSet("ina", WhereaboutsKind.MARKER, markerId = "kerk"))
        from(kees, PersonHealthSet("joke", Health.HEALTHY))
        from(kees, NeedAdded("n-joke", "joke", NeedCategory.SHELTER, "Koud, geen verwarming"))
        from(esther, PersonHealthSet("willem", Health.SERIOUSLY_INJURED))
        from(esther, NeedAdded("n-willem", "willem", NeedCategory.TRANSPORT, "Pols gebroken, vervoer naar ziekenhuis"))
        from(kees, PersonHealthSet("kees", Health.HEALTHY))
        from(lisa, PersonHealthSet("lisa", Health.HEALTHY)); from(thomas, PersonHealthSet("thomas", Health.HEALTHY))

        repo.emit(TaskTriaged(Projector.needTaskId("n-willem"), 1, 2)); from(thomas, TaskJoined(Projector.needTaskId("n-willem")))
        repo.emit(TaskTriaged(Projector.needTaskId("n-ria"), 2, 1)); from(lisa, TaskJoined(Projector.needTaskId("n-ria")))
        repo.emit(TaskTriaged(Projector.needTaskId("n-joke"), 2, 2))
        repo.emit(TaskCreated("aggregaat", "Aggregaat aansluiten in de kerk", "Licht, laadpunt en router op het aggregaat van Pieter."))
        repo.emit(TaskTriaged("aggregaat", 2, 2)); from(kees, TaskJoined("aggregaat"))
        repo.emit(TaskCreated("water", "Waterzakken vullen", "300 liter, keukenkraan in de kerk."))
        repo.emit(TaskTriaged("water", 3, 2)); repo.emit(TaskJoined("water"))
        repo.emit(TaskCreated("powerbanks", "Powerbanks verzamelen", "Voor wie geen stroom meer heeft."))
        repo.emit(TaskTriaged("powerbanks", 3, 2))

        repo.emit(
            AnnouncementPosted(
                "a1", "De kerk is open als opvang tot 23:00. Neem dekens en eten mee. Morgen 08:00 verzamelen in de kerk.",
                System.currentTimeMillis() + 6 * 3_600_000L,
            ),
        )
        from(esther, AnnouncementReceived("a1")); from(kees, AnnouncementReceived("a1"))
        repo.requestReproject()
        pause(2_000)
    }

    /** Wacht (hooguit 5 minuten) tot overzicht en details van de offline kaart binnen zijn. */
    private fun waitForMap() {
        val until = System.currentTimeMillis() + 5 * 60_000L
        while (System.currentTimeMillis() < until) {
            val pkgs = repo.state.value.activeMapPackages
            if (pkgs.isNotEmpty() && pkgs.all { p -> p.blobs.all { repo.blobs.isComplete(it) } }) return
            pause(3_000)
        }
    }
}
