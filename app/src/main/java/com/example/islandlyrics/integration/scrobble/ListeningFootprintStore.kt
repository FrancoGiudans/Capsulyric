package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.islandlyrics.integration.listenbrainz.toFootprintListen
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.util.zip.ZipFile
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject

internal data class FootprintExportRequest(
    val from: Long?,
    val to: Long?,
    val freshSince: Long,
    val id: Long? = null,
    val checkAfter: Long = 0,
    val pollSeconds: Long = 30,
    val paused: Boolean = false,
)

internal data class StoredFootprint(
    val coveredThrough: Long,
    val syncedAt: Long,
    val stats: FootprintStats,
)

internal data class StoredArtistMap(
    val value: FootprintArtistMap?,
    val checkedAt: Long,
    val notReady: Boolean = false,
)

internal class ListeningFootprintStore(context: Context) {
    private val root = File(context.noBackupFilesDir, "listening_sync/footprint")

    fun history(user: String, calendar: FootprintCalendar, checkActive: () -> Unit): StoredFootprint? {
        if (!file(user).isFile) return null
        return database(user).use { db ->
            val covered = db.meta("covered")?.toLong() ?: return@use null
            val synced = requireNotNull(db.meta("synced")).toLong()
            val cached = db.meta("summary")?.let { summary ->
                runCatching { JSONObject(summary).toStats(calendar) }.getOrNull()
            }
            val stats = cached ?: db.aggregate(calendar, checkActive).also {
                checkActive()
                db.meta("summary", it.toJson().toString())
            }
            StoredFootprint(covered, synced, stats)
        }
    }

    fun pending(user: String): FootprintExportRequest? {
        if (!file(user).isFile) return null
        return database(user).use { db ->
            db.meta("export")?.let { value ->
                val json = JSONObject(value)
                FootprintExportRequest(
                    json.optionalLong("from"),
                    json.optionalLong("to"),
                    json.getLong("fresh_since"),
                    json.optionalLong("id"),
                    json.getLong("check_after"),
                    json.getLong("poll"),
                    json.getBoolean("paused"),
                )
            }
        }
    }

    fun savePending(user: String, request: FootprintExportRequest) {
        database(user).use { db ->
            db.meta("export", JSONObject().put("fresh_since", request.freshSince)
                .put("from", request.from).put("to", request.to).put("id", request.id)
                .put("check_after", request.checkAfter).put("poll", request.pollSeconds)
                .put("paused", request.paused).toString())
        }
    }

    fun artistMap(user: String, range: FootprintRange): StoredArtistMap? {
        if (!file(user).isFile) return null
        return database(user).use { db ->
            db.meta("map_${range.name}")?.let { value ->
                val json = JSONObject(value)
                val map = json.optJSONObject("data")?.let { data ->
                    val rows = data.getJSONArray("regions")
                    FootprintArtistMap(data.getLong("from"), data.getLong("to"), List(rows.length()) { i ->
                        val row = rows.getJSONObject(i)
                        FootprintRegion(if (row.isNull("code")) null else row.getString("code"), row.getLong("count"))
                    })
                }
                StoredArtistMap(map, json.getLong("checked"), json.getBoolean("waiting"))
            }
        }
    }

    fun saveArtistMap(user: String, range: FootprintRange, entry: StoredArtistMap) {
        val map = entry.value?.let { value ->
            JSONObject().put("from", value.from).put("to", value.to)
                .put("regions", JSONArray(value.regions.map { region ->
                    JSONObject().put("code", region.code).put("count", region.count)
                }))
        }
        database(user).use { db ->
            db.meta("map_${range.name}", JSONObject().put("data", map).put("checked", entry.checkedAt)
                .put("waiting", entry.notReady).toString())
        }
    }

    fun newArchive(user: String): File = File.createTempFile("export-", ".zip", accountDirectory(user).apply {
        check(isDirectory || mkdirs())
    })

    fun removeArchives(user: String) {
        accountDirectory(user).listFiles()?.filter { it.name.startsWith("export-") && it.extension == "zip" }
            ?.forEach { check(it.delete() || !it.exists()) }
    }

    fun delete(user: String) {
        val directory = accountDirectory(user)
        check(!directory.exists() || directory.deleteRecursively())
    }

    fun replace(
        user: String,
        from: Long?,
        coveredThrough: Long,
        syncedAt: Long,
        calendar: FootprintCalendar,
        checkActive: () -> Unit,
        read: ((FootprintListen) -> Unit) -> Unit,
    ): StoredFootprint = database(user).use { db ->
        db.beginTransaction()
        try {
            if (from == null) db.delete("listens", null, null)
            else db.delete("listens", "at BETWEEN ? AND ?", arrayOf(from.toString(), coveredThrough.toString()))

            val digest = MessageDigest.getInstance("SHA-256")
            db.compileStatement("INSERT OR IGNORE INTO listens(at, recording) VALUES (?, ?)").use { insert ->
                read { listen ->
                    checkActive()
                    if (from == null || listen.at in from..coveredThrough) {
                        val hash = digest.digest(listen.recordingKey.toByteArray(Charsets.UTF_8)).copyOf(16)
                        insert.bindLong(1, listen.at)
                        insert.bindBlob(2, hash)
                        insert.executeInsert()
                    }
                }
            }
            val stats = db.aggregate(calendar, checkActive)
            db.meta("covered", coveredThrough.toString())
            db.meta("synced", syncedAt.toString())
            db.meta("summary", stats.toJson().toString())
            db.delete("metadata", "name = 'export'", null)
            checkActive()
            db.setTransactionSuccessful()
            StoredFootprint(coveredThrough, syncedAt, stats)
        } finally {
            db.endTransaction()
        }
    }

    private fun SQLiteDatabase.aggregate(calendar: FootprintCalendar, checkActive: () -> Unit): FootprintStats =
        footprintStats(calendar) { consume ->
            rawQuery("SELECT at, COUNT(*) FROM listens GROUP BY at", null).use { rows ->
                while (rows.moveToNext()) {
                    checkActive()
                    consume(rows.getLong(0), rows.getLong(1))
                }
            }
        }

    private fun database(user: String): SQLiteDatabase {
        val file = file(user)
        val parent = requireNotNull(file.parentFile)
        check(parent.isDirectory || parent.mkdirs())
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS listens (at INTEGER NOT NULL, recording BLOB NOT NULL, " +
                "PRIMARY KEY(at, recording)) WITHOUT ROWID")
            db.execSQL("CREATE TABLE IF NOT EXISTS metadata (name TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)")
        } catch (failure: Exception) {
            db.close()
            throw failure
        }
        return db
    }

    private fun accountDirectory(user: String) = File(root, listeningAccountKey(user))
    private fun file(user: String) = File(accountDirectory(user), "footprint.db")
}

internal fun readFootprintArchive(file: File, user: String, consume: (FootprintListen) -> Unit) {
    ZipFile(file).use { zip ->
        val owner = requireNotNull(zip.getEntry("user.json"))
        require(owner.size in 1..MAX_LISTEN_LINE)
        val account = zip.getInputStream(owner).source().buffer().use { source ->
            JSONObject(source.readUtf8(owner.size)).also { require(source.exhausted()) }
        }
        require(account.getString("username") == user) { "ListenBrainz export account does not match" }
        for (entry in zip.entries()) {
            if (entry.isDirectory || !entry.name.startsWith("listens/")) continue
            require(LISTEN_ENTRY.matches(entry.name))
            zip.getInputStream(entry).source().buffer().use { source ->
                while (!source.exhausted()) {
                    val newline = source.indexOf('\n'.code.toByte(), 0, MAX_LISTEN_LINE + 1)
                    val line = if (newline >= 0) requireNotNull(source.readUtf8Line()) else {
                        require(!source.request(MAX_LISTEN_LINE + 1))
                        source.readUtf8()
                    }
                    if (line.isNotBlank()) consume(JSONObject(line).toFootprintListen())
                }
            }
        }
    }
}

private const val MAX_LISTEN_LINE = 1_048_576L
private val LISTEN_ENTRY = Regex("listens/\\d{4}/\\d{1,2}\\.jsonl")

private fun SQLiteDatabase.meta(key: String): String? =
    rawQuery("SELECT value FROM metadata WHERE name = ?", arrayOf(key)).use { row ->
        if (row.moveToFirst()) row.getString(0) else null
    }

private fun SQLiteDatabase.meta(key: String, value: String) {
    execSQL("INSERT OR REPLACE INTO metadata(name, value) VALUES (?, ?)", arrayOf(key, value))
}

private fun JSONObject.optionalLong(key: String): Long? = if (isNull(key)) null else getLong(key)

private fun FootprintStats.toJson() = JSONObject()
    .put("date", calendar.today.toString())
    .put("zone", calendar.zone.id)
    .put("daily", JSONArray(daily.map { (date, count) -> JSONArray().put(date.toEpochDay()).put(count) }))
    .put("activity", JSONObject().apply {
        activity.forEach { (range, window) ->
            put(range.name, JSONObject().put("hours", JSONArray(window.hours)).put("days", JSONArray(window.weekdays)))
        }
    })

private fun JSONObject.toStats(calendar: FootprintCalendar): FootprintStats? {
    if (getString("date") != calendar.today.toString() || getString("zone") != calendar.zone.id) return null
    val rows = getJSONArray("daily")
    val daily = buildMap {
        for (index in 0 until rows.length()) {
            val row = rows.getJSONArray(index)
            put(LocalDate.ofEpochDay(row.getLong(0)), row.getLong(1))
        }
    }
    val activity = getJSONObject("activity")
    return FootprintStats(calendar, daily, FootprintRange.entries.associateWith { range ->
        val window = activity.getJSONObject(range.name)
        val hours = window.getJSONArray("hours")
        val days = window.getJSONArray("days")
        FootprintActivity(List(24, hours::getLong), List(7, days::getLong))
    })
}
