package org.disasterrelieveassistant.data

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.Data
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.disasterrelieveassistant.core.domain.ContactImport
import org.disasterrelieveassistant.core.event.AddressRef
import org.disasterrelieveassistant.map.AddressIndex
import org.disasterrelieveassistant.ui.toIndex
import java.io.File

/**
 * Contacten van de coordinator lezen voor de import (spec people "Mensen importeren uit contacten", design D2):
 * alleen voornaam, achternaam en het eerste thuisadres. Telefoonnummers en andere velden worden niet gelezen.
 */
object Contacts {
    data class Entry(val contactId: Long, val givenName: String, val familyName: String, val homeAddress: String?)

    fun read(context: Context): List<Entry> {
        val names = LinkedHashMap<Long, Pair<String, String>>()
        val homes = HashMap<Long, String>()
        // Data1..Data7 per regel; de betekenis hangt af van het MIME-type.
        val cols = arrayOf(Data.CONTACT_ID, Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA3, Data.DATA4, Data.DATA7)
        context.contentResolver.query(
            Data.CONTENT_URI, cols, "${Data.MIMETYPE} IN (?, ?)",
            arrayOf(StructuredName.CONTENT_ITEM_TYPE, StructuredPostal.CONTENT_ITEM_TYPE), null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                fun col(i: Int) = c.getString(i)?.trim().orEmpty()
                when (c.getString(1)) {
                    StructuredName.CONTENT_ITEM_TYPE -> {
                        // GIVEN_NAME = DATA2, FAMILY_NAME = DATA3; bij meerdere ruwe contacten telt de eerste ingevulde naam.
                        if (names[id]?.let { it.first.isNotEmpty() || it.second.isNotEmpty() } != true) names[id] = col(3) to col(4)
                    }
                    StructuredPostal.CONTENT_ITEM_TYPE -> {
                        // TYPE = DATA2, FORMATTED_ADDRESS = DATA1, STREET = DATA4, CITY = DATA7.
                        if (c.getInt(3) != StructuredPostal.TYPE_HOME || id in homes) continue
                        val formatted = col(2).replace(Regex("\\s*\\n\\s*"), ", ")
                        val text = formatted.ifEmpty { listOf(col(5), col(6)).filter { it.isNotEmpty() }.joinToString(", ") }
                        if (text.isNotEmpty()) homes[id] = text
                    }
                }
            }
        }
        return names.filter { (_, n) -> n.first.isNotEmpty() || n.second.isNotEmpty() }
            .map { (id, n) -> Entry(id, n.first, n.second, homes[id]) }
            .sortedWith(compareBy({ it.familyName.lowercase() }, { it.givenName.lowercase() }))
    }
}

/**
 * Met de hand opgeloste contactadressen (design D5): contactadrestekst → gekozen of geprikt adres. Alleen op dit
 * toestel, niet gesynchroniseerd; gewist bij "data wissen".
 */
class ImportMemory(private val file: File) {
    private val serializer = MapSerializer(String.serializer(), AddressRef.serializer())
    private val json = Json { ignoreUnknownKeys = true }
    private val map: MutableMap<String, AddressRef> by lazy {
        runCatching { json.decodeFromString(serializer, file.readText()).toMutableMap() }.getOrDefault(HashMap())
    }

    @Synchronized
    fun get(addressText: String): AddressRef? = map[ContactImport.addressTextKey(addressText)]

    @Synchronized
    fun put(addressText: String, ref: AddressRef) {
        map[ContactImport.addressTextKey(addressText)] = ref
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(serializer, map))
    }

    @Synchronized
    fun clear() {
        map.clear()
        file.delete()
    }
}

/** Een contact zoals de controlelijst het toont, met zijn (voorlopig) gevonden adres. */
data class ImportRow(
    val entry: Contacts.Entry,
    val status: ContactImport.Status,
    val address: AddressRef?,
    /** Met de hand gekozen, geprikt of bevestigd (of uit de onthoudtabel). */
    val resolved: Boolean,
) {
    val ready get() = address != null && (status == ContactImport.Status.FOUND || resolved)
}

object ContactMatcher {
    /** Kandidaten per adres: ruim, zodat een straat met veel nummers ("1*") het juiste huisnummer niet afkapt. */
    private const val CANDIDATES = 200

    fun match(repo: Repository, entry: Contacts.Entry): ImportRow =
        match(entry, repo.importMemory) { AddressIndex.search(repo, it, CANDIDATES) }

    /** Eerst de onthoudtabel, dan de adresindex via [search] (design D3, D5). */
    fun match(entry: Contacts.Entry, memory: ImportMemory, search: (String) -> List<org.disasterrelieveassistant.map.Address>): ImportRow {
        val text = entry.homeAddress ?: return ImportRow(entry, ContactImport.Status.NO_ADDRESS, null, false)
        memory.get(text)?.let { return ImportRow(entry, ContactImport.Status.FOUND, it, true) }
        val parsed = ContactImport.parseAddress(text) ?: return ImportRow(entry, ContactImport.Status.NOT_FOUND, null, false)
        val candidates = search("${parsed.street} ${parsed.number}").map { it.toIndex() }
        val m = ContactImport.classify(parsed, candidates)
        return ImportRow(entry, m.status, m.address?.toRef(), false)
    }
}
