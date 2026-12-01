package org.disasterrelieveassistant.data

import android.content.ContentValues
import android.content.Context
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SQLiteOpenHelper
import org.disasterrelieveassistant.core.event.Event
import org.disasterrelieveassistant.core.event.EventStore
import org.disasterrelieveassistant.core.event.Hlc
import org.disasterrelieveassistant.core.location.LocationRecord
import org.disasterrelieveassistant.core.location.LocationStore

/** Versleutelde lokale database (SQLCipher, design D3). Het wachtwoord staat in de [KeyVault]. */
class AppDatabase(context: Context, password: ByteArray, name: String = DB_NAME) :
    SQLiteOpenHelper(context, name, password, null, 2, 0, null, null, true) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE events (
                id TEXT PRIMARY KEY, author TEXT NOT NULL, wall INTEGER NOT NULL, counter INTEGER NOT NULL,
                type TEXT NOT NULL, body TEXT NOT NULL, sig TEXT NOT NULL)""",
        )
        db.execSQL("CREATE INDEX events_wall ON events(wall)")
        db.execSQL(
            """CREATE TABLE locations (
                member TEXT PRIMARY KEY, lat REAL NOT NULL, lon REAL NOT NULL, accuracy REAL NOT NULL,
                time INTEGER NOT NULL, paused INTEGER NOT NULL, sig TEXT NOT NULL)""",
        )
        createRelaySeen(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createRelaySeen(db)
    }

    /** Events die al op een relay staan (delen via internet, sinds 2.26). */
    private fun createRelaySeen(db: SQLiteDatabase) = db.execSQL("CREATE TABLE relay_seen (id TEXT PRIMARY KEY)")

    companion object {
        const val DB_NAME = "community.db"

        init {
            System.loadLibrary("sqlcipher")
        }
    }
}

/** [EventStore] op de versleutelde database, met een cache in het geheugen voor snelle projecties. */
class SqlEventStore(private val db: AppDatabase) : EventStore {
    private val cache: LinkedHashMap<String, Event> by lazy { load() }

    private fun load(): LinkedHashMap<String, Event> {
        val map = LinkedHashMap<String, Event>()
        db.readableDatabase.rawQuery("SELECT id, author, wall, counter, type, body, sig FROM events ORDER BY wall, counter", null).use { c ->
            while (c.moveToNext()) {
                val e = Event(c.getString(0), c.getString(1), Hlc(c.getLong(2), c.getInt(3)), c.getString(4), c.getString(5), c.getString(6))
                map[e.id] = e
            }
        }
        return map
    }

    @Synchronized
    override fun addAll(events: Collection<Event>): List<Event> {
        val fresh = events.filter { it.id !in cache && it.isAuthentic() }.distinctBy { it.id }
        if (fresh.isEmpty()) return fresh
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            for (e in fresh) {
                val v = ContentValues().apply {
                    put("id", e.id); put("author", e.author); put("wall", e.hlc.wall); put("counter", e.hlc.counter)
                    put("type", e.type); put("body", e.body); put("sig", e.sig)
                }
                w.insertWithOnConflict("events", null, v, SQLiteDatabase.CONFLICT_IGNORE)
            }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
        fresh.forEach { cache[it.id] = it }
        return fresh
    }

    @Synchronized override fun all(): List<Event> = cache.values.toList()
    @Synchronized override fun ids(): Set<String> = cache.keys.toSet()
    @Synchronized override fun get(ids: Collection<String>): List<Event> = ids.mapNotNull { cache[it] }
    @Synchronized override fun count(): Int = cache.size
}

class SqlLocationStore(private val db: AppDatabase) : LocationStore {
    private val cache: HashMap<String, LocationRecord> by lazy {
        val map = HashMap<String, LocationRecord>()
        db.readableDatabase.rawQuery("SELECT member, lat, lon, accuracy, time, paused, sig FROM locations", null).use { c ->
            while (c.moveToNext()) {
                val r = LocationRecord(c.getString(0), c.getDouble(1), c.getDouble(2), c.getFloat(3), c.getLong(4), c.getInt(5) != 0, c.getString(6))
                map[r.member] = r
            }
        }
        map
    }

    @Synchronized
    override fun offer(record: LocationRecord): Boolean {
        val cur = cache[record.member]
        if (cur != null && cur.time >= record.time) return false
        if (!record.isAuthentic()) return false
        val v = ContentValues().apply {
            put("member", record.member); put("lat", record.lat); put("lon", record.lon); put("accuracy", record.accuracy)
            put("time", record.time); put("paused", if (record.paused) 1 else 0); put("sig", record.sig)
        }
        db.writableDatabase.insertWithOnConflict("locations", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        cache[record.member] = record
        return true
    }

    @Synchronized override fun all(): List<LocationRecord> = cache.values.toList()
}

/** [RelayLedger] op de versleutelde database (gezien) en voorkeuren (tot wanneer per relay opgehaald). */
class SqlRelayLedger(private val db: AppDatabase, context: Context) : org.disasterrelieveassistant.sync.relay.RelayLedger {
    private val prefs = context.getSharedPreferences("relays", Context.MODE_PRIVATE)
    private val cache: HashSet<String> by lazy {
        HashSet<String>().also { set -> db.readableDatabase.rawQuery("SELECT id FROM relay_seen", null).use { c -> while (c.moveToNext()) set += c.getString(0) } }
    }

    override fun seen(): Set<String> = synchronized(this) { cache.toSet() }

    override fun markSeen(ids: Collection<String>) = synchronized(this) {
        val fresh = ids.filter { it !in cache }
        if (fresh.isEmpty()) return
        val w = db.writableDatabase
        w.beginTransaction()
        try {
            fresh.forEach { w.execSQL("INSERT OR IGNORE INTO relay_seen (id) VALUES (?)", arrayOf(it)) }
            w.setTransactionSuccessful()
        } finally {
            w.endTransaction()
        }
        cache += fresh
    }

    override fun cursor(relay: String): Long? = prefs.getLong("cursor:$relay", -1).takeIf { it >= 0 }

    override fun setCursor(relay: String, epochSeconds: Long) = prefs.edit().putLong("cursor:$relay", epochSeconds).apply()
}
