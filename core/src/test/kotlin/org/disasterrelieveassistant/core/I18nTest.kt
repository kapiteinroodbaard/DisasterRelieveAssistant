package org.disasterrelieveassistant.core

import java.io.File
import java.util.Locale
import org.disasterrelieveassistant.core.i18n.AppLanguage
import org.disasterrelieveassistant.core.i18n.En
import org.disasterrelieveassistant.core.i18n.I18n
import org.disasterrelieveassistant.core.i18n.tr
import org.disasterrelieveassistant.core.i18n.trn
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Elke tekst in `tr(...)`/`trn(...)` heeft een Engelse vertaling met dezelfde opmaakvelden, en de tabel heeft geen restanten. */
class I18nTest {
    @After fun reset() = I18n.use(AppLanguage.NL)

    private val lit = """"((?:[^"\\]|\\.)*)""""
    private val trCall = Regex("""\btr\(\s*$lit""")
    private val trnCall = Regex("""\btrn\([^,"]+,\s*$lit,\s*$lit""")
    private val spec = Regex("""%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z%]""")

    private fun unescape(s: String) = Regex("""\\(.)""").replace(s) { m ->
        when (val c = m.groupValues[1]) { "n" -> "\n"; "t" -> "\t"; else -> c }
    }

    /** Alle Nederlandse bronteksten in de code van core, sync en app (de tests draaien vanuit `core/`). */
    private fun sourceKeys(): Map<String, String> {
        val roots = listOf("src/main/kotlin", "../sync/src/main/kotlin", "../app/src/main/java").map(::File)
        val keys = LinkedHashMap<String, String>()
        roots.filter { it.isDirectory }.flatMap { r -> r.walk().filter { it.extension == "kt" && it.parentFile.name != "i18n" } }.forEach { f ->
            val src = f.readText()
            trCall.findAll(src).forEach { keys.putIfAbsent(unescape(it.groupValues[1]), f.name) }
            trnCall.findAll(src).forEach { m -> (1..2).forEach { keys.putIfAbsent(unescape(m.groupValues[it]), f.name) } }
        }
        return keys
    }

    @Test fun everyTextHasAnEnglishTranslation() {
        val keys = sourceKeys()
        assertTrue("geen teksten gevonden; klopt de werkmap?", keys.size > 500)
        val missing = keys.filterKeys { it !in En.table }
        assertTrue("Engelse vertaling ontbreekt (core/i18n/En.kt):\n" + missing.entries.joinToString("\n") { "${it.value}: ${it.key}" }, missing.isEmpty())
    }

    @Test fun noTemplatesInKeys() {
        // Een Kotlin-template in de sleutel ("$naam") maakt hem elke keer anders: gebruik %s met een argument.
        val bad = sourceKeys().keys.filter { Regex("""\$[A-Za-z{]""").containsMatchIn(it) }
        assertTrue("template in tr(): $bad", bad.isEmpty())
    }

    @Test fun placeholdersMatch() {
        val wrong = En.table.filter { (nl, en) -> spec.findAll(nl).map { it.value }.sorted().toList() != spec.findAll(en).map { it.value }.sorted().toList() }
        assertTrue("opmaakvelden verschillen: $wrong", wrong.isEmpty())
    }

    @Test fun sameSurroundingSpaces() {
        // Teksten worden vaak aan elkaar geplakt ("Laatste melding: " + tijd): spaties aan begin en eind moeten blijven.
        val wrong = En.table.filter { (nl, en) -> nl.takeWhile { it == ' ' } != en.takeWhile { it == ' ' } || nl.takeLastWhile { it == ' ' } != en.takeLastWhile { it == ' ' } }
        assertTrue("spaties aan begin/eind verschillen: $wrong", wrong.isEmpty())
    }

    @Test fun noUnusedTranslations() {
        val unused = En.table.keys - sourceKeys().keys
        assertTrue("vertalingen zonder tekst in de code: $unused", unused.isEmpty())
    }

    @Test fun languageChoice() {
        I18n.use(AppLanguage.SYSTEM, Locale.forLanguageTag("nl-BE"))
        assertFalse(I18n.english)
        I18n.use(AppLanguage.SYSTEM, Locale.GERMANY)
        assertTrue(I18n.english)
        I18n.use(AppLanguage.NL, Locale.US)
        assertFalse(I18n.english)
        I18n.use(AppLanguage.EN, Locale.forLanguageTag("nl-NL"))
        assertTrue(I18n.english)
    }

    @Test fun translatesAndFormats() {
        I18n.use(AppLanguage.EN)
        assertEquals("My tasks", tr("Mijn taken"))
        assertEquals("No news for 3 hours", tr("Al %s uur geen nieuws", 3))
        assertEquals("✓ 1 person saved", trn(1, "✓ %d persoon opgeslagen", "✓ %d personen opgeslagen"))
        assertEquals("✓ 2 people saved", trn(2, "✓ %d persoon opgeslagen", "✓ %d personen opgeslagen"))
        assertEquals("Onvertaald 100%", tr("Onvertaald 100%"))
        I18n.use(AppLanguage.NL)
        assertEquals("Mijn taken", tr("Mijn taken"))
        assertEquals("Al 3 uur geen nieuws", tr("Al %s uur geen nieuws", 3))
    }
}
