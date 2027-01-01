/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 *
 * Capsulyric is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Capsulyric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.islandlyrics.integration.scrobble

import android.database.sqlite.SQLiteDatabase
import android.system.Os
import androidx.core.database.sqlite.transaction
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

internal const val LISTENING_MANIFEST_ENTRY = "listening/manifest.json"
internal const val LISTENING_MANIFEST_LIMIT = 16 * 1024
internal const val MAX_LISTENING_TEXT_BYTES = 4_096
internal const val MAX_LISTENING_EPOCH_SECONDS = 32_503_680_000L

internal enum class ListeningDatabaseKind(
    val entry: String,
    val version: Int,
    val appId: Int,
    val maxBytes: Long,
) {
    HISTORY("listening/history.db", LOCAL_HISTORY_VERSION, 0x434C4849, 256L * 1024L * 1024L),
    COVERS("listening/covers.db", COVER_VERSION, 0x434C4341, 32L * 1024L * 1024L),
}

internal data class ListeningDatabaseEntry(
    val kind: ListeningDatabaseKind,
    val schema: Int,
    val count: Long,
    val bytes: Long,
    val sha256: String,
) {
    val requiresUpgrade: Boolean get() = schema > kind.version
}

internal class ListeningBackupUpgradeRequired : IOException("Listening backup requires a newer Capsulyric version")

internal fun listeningDatabaseEntry(kind: ListeningDatabaseKind, file: File, count: Long): ListeningDatabaseEntry {
    val bytes = file.length()
    require(bytes in 1..kind.maxBytes)
    return ListeningDatabaseEntry(kind, kind.version, count, bytes, file.sha256())
}

internal fun listeningManifest(entries: List<ListeningDatabaseEntry>, exportedAt: Long): String =
    JSONObject().put("version", 1).put("exported_at", exportedAt).put("databases", JSONArray().apply {
        for (entry in entries) put(JSONObject()
            .put("kind", entry.kind.name)
            .put("schema", entry.schema)
            .put("count", entry.count)
            .put("bytes", entry.bytes)
            .put("sha256", entry.sha256))
    }).toString()

internal fun readListeningManifest(text: String): Map<ListeningDatabaseKind, ListeningDatabaseEntry> {
    val root = JSONObject(text)
    val version = root.getInt("version")
    if (version > 1) throw ListeningBackupUpgradeRequired()
    require(version == 1 && root.getLong("exported_at") >= 0)
    val entries = root.getJSONArray("databases")
    require(entries.length() in 1..ListeningDatabaseKind.entries.size)
    return buildMap {
        for (index in 0 until entries.length()) {
            val item = entries.getJSONObject(index)
            val kind = ListeningDatabaseKind.valueOf(item.getString("kind"))
            val schema = item.getInt("schema")
            val count = item.getLong("count")
            val bytes = item.getLong("bytes")
            val digest = item.getString("sha256")
            require(kind !in this && schema > 0 && count >= 0 && bytes in 1..kind.maxBytes && SHA256.matches(digest))
            put(kind, ListeningDatabaseEntry(kind, schema, count, bytes, digest))
        }
    }
}

internal suspend fun prepareListeningDatabase(
    file: File,
    entry: ListeningDatabaseEntry,
    checkActive: () -> Unit,
    onMigration: suspend () -> Unit = {},
) {
    if (entry.requiresUpgrade) throw ListeningBackupUpgradeRequired()
    require(file.length() == entry.bytes)
    require(file.inputStream().use { it.readNBytes(SQLITE_HEADER.size) }.contentEquals(SQLITE_HEADER))
    require(file.sha256(checkActive) == entry.sha256)
    verifyListeningDatabase(file, entry.kind, entry.schema, entry.count, checkActive)
    if (entry.schema < entry.kind.version) {
        require(entry.kind == ListeningDatabaseKind.HISTORY && entry.schema in 2 until LOCAL_HISTORY_VERSION)
        onMigration()
        openListeningDatabaseWritable(file).use { db ->
            db.transaction {
                migrateLocalHistory(entry.schema)
                version = LOCAL_HISTORY_VERSION
            }
        }
        verifyListeningDatabase(file, entry.kind, entry.kind.version, entry.count, checkActive)
    }
}

private fun verifyListeningDatabase(
    file: File,
    kind: ListeningDatabaseKind,
    schema: Int,
    count: Long,
    checkActive: () -> Unit,
) {
    if (schema > kind.version) throw ListeningBackupUpgradeRequired()
    require(schema == kind.version || kind == ListeningDatabaseKind.HISTORY && schema in 2 until LOCAL_HISTORY_VERSION)
    openListeningDatabaseReadOnly(file).use { db ->
        db.execPerConnectionSQL("PRAGMA trusted_schema=OFF", emptyArray())
        require(db.version == schema && db.pragmaNumber("application_id") == kind.appId.toLong())
        val actual = db.schemaObjects()
        val expected = inMemorySchemaObjects { reference ->
            when (kind) {
                ListeningDatabaseKind.HISTORY -> reference.createLocalHistorySchema(schema)
                ListeningDatabaseKind.COVERS -> reference.createListeningCoverSchema()
            }
        }
        if (actual != expected) {
            require(kind == ListeningDatabaseKind.HISTORY && schema >= 3) { "Unexpected listening database schema" }
            // RENAME TABLE quotes history_plays in sqlite_schema. Compare the exact schemas
            // produced by both migrations without stripping quotes from untrusted SQL.
            fun fromV2(upgrade: SQLiteDatabase.() -> Unit) = inMemorySchemaObjects { reference ->
                reference.createLocalHistorySchema(2)
                reference.upgrade()
                if (schema >= LOCAL_MERGE_VERSION) reference.migrateLocalHistoryV3ToV4(LocalCanonicalConfig())
                if (schema >= LOCAL_HISTORY_VERSION) reference.createHistoryImportLinks()
            }
            require(actual == fromV2(SQLiteDatabase::migrateListeningHistoryV2) ||
                actual == fromV2(SQLiteDatabase::migrateListeningHistoryV2Legacy)
            ) { "Unexpected listening database schema" }
        }
        checkActive()
        db.rawQuery("PRAGMA integrity_check(1)", null).use {
            require(it.moveToFirst() && it.getString(0) == "ok" && !it.moveToNext())
        }
        checkActive()
        when (kind) {
            ListeningDatabaseKind.HISTORY -> {
                require(db.listeningTotalCount() == count)
                db.validateLocalHistoryValues(schema)
            }
            ListeningDatabaseKind.COVERS -> {
                db.validateListeningCovers(count, checkActive)
            }
        }
    }
}

private data class SchemaObject(val type: String, val name: String, val table: String, val sql: String?)

private inline fun inMemorySchemaObjects(build: (SQLiteDatabase) -> Unit): List<SchemaObject> =
    SQLiteDatabase.createInMemory(
        SQLiteDatabase.OpenParams.Builder().addOpenFlags(SQLiteDatabase.NO_LOCALIZED_COLLATORS).build()
    ).use { reference ->
        build(reference)
        reference.schemaObjects()
    }

private fun SQLiteDatabase.schemaObjects(): List<SchemaObject> =
    rawQuery("SELECT type, name, tbl_name, substr(sql, 1, 8192), length(sql) FROM sqlite_schema ORDER BY name", null)
        .use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    require(rows.getString(0) in setOf("table", "index") && rows.getLong(4) <= 8192 && size < 64)
                    add(SchemaObject(rows.getString(0), rows.getString(1), rows.getString(2),
                        rows.getString(3)?.lowercase(Locale.ROOT)?.replace(SQL_WHITESPACE, "")))
                }
            }
        }

private fun SQLiteDatabase.validateLocalHistoryValues(schema: Int) {
    requireNoRows("""SELECT 1 FROM history_plays p LEFT JOIN history_tracks t ON t.id = p.track
        WHERE t.id IS NULL OR typeof(p.at) != 'integer' OR p.at NOT BETWEEN 0 AND $MAX_LISTENING_EPOCH_SECONDS
        OR typeof(p.event) != 'blob' OR length(p.event) != 16 LIMIT 1""")
    if (schema >= 3) requireNoRows("""SELECT 1 FROM history_plays WHERE
        (player_package IS NOT NULL AND (typeof(player_package) != 'text' OR length(CAST(player_package AS BLOB)) > 255))
        OR (duration_ms IS NOT NULL AND (typeof(duration_ms) != 'integer' OR duration_ms < 30000))
        OR (listened_ms IS NOT NULL AND (typeof(listened_ms) != 'integer' OR listened_ms < 0)) LIMIT 1""")
    requireNoRows("""SELECT 1 FROM history_tracks t LEFT JOIN history_credits c ON c.id = t.credit
        LEFT JOIN history_releases r ON r.id = t.release WHERE c.id IS NULL OR (t.release IS NOT NULL AND r.id IS NULL)
        OR t.mbid IS NOT NULL OR ${invalidText("t.title")} LIMIT 1""")
    requireNoRows("""SELECT 1 FROM history_releases WHERE mbid IS NOT NULL OR group_mbid IS NOT NULL
        OR cover_release IS NOT NULL OR cover_id IS NOT NULL OR ${invalidText("title")} LIMIT 1""")
    requireNoRows("""SELECT 1 FROM history_artists WHERE mbid IS NOT NULL OR ${invalidText("name")} LIMIT 1""")
    requireNoRows("""SELECT 1 FROM history_credits c WHERE ${invalidText("c.label")} OR NOT EXISTS (
        SELECT 1 FROM history_credit_artists ca WHERE ca.credit = c.id) LIMIT 1""")
    requireNoRows("""SELECT 1 FROM history_credit_artists ca LEFT JOIN history_credits c ON c.id = ca.credit
        LEFT JOIN history_artists a ON a.id = ca.artist WHERE c.id IS NULL OR a.id IS NULL LIMIT 1""")
    val allowedMeta = if (schema >= LOCAL_MERGE_VERSION) {
        "('summary', 'history_revision', '$CANONICAL_CONFIG_META_KEY')"
    } else "('summary', 'history_revision')"
    requireNoRows("""SELECT 1 FROM metadata WHERE name NOT IN $allowedMeta
        OR length(CAST(value AS BLOB)) > 524288 LIMIT 1""")
    if (schema >= LOCAL_MERGE_VERSION) validateLocalMergeTables()
    if (schema >= LOCAL_HISTORY_VERSION) {
        requireNoRows("""SELECT 1 FROM history_import_links l LEFT JOIN history_plays p
            ON p.at = l.local_at AND p.event = l.local_event
            WHERE p.at IS NULL OR typeof(l.source_at) != 'integer' OR l.source_at NOT BETWEEN 0 AND $MAX_LISTENING_EPOCH_SECONDS
            OR l.source NOT IN (1, 2) OR l.created_play NOT IN (0, 1)
            OR typeof(l.source_event) != 'text' OR length(l.source_event) != 32 OR l.source_event GLOB '*[^0-9a-f]*'
            OR (l.source = 1 AND l.account != '') OR
            (l.source = 2 AND (typeof(l.account) != 'text' OR length(l.account) != 64 OR l.account GLOB '*[^0-9a-f]*'))
            LIMIT 1""")
    }
}

private fun invalidText(column: String) =
    "($column IS NOT NULL AND (typeof($column) != 'text' OR length(CAST($column AS BLOB)) > $MAX_LISTENING_TEXT_BYTES))"

private fun SQLiteDatabase.requireNoRows(sql: String) = rawQuery(sql, null).use { require(!it.moveToFirst()) }

internal fun SQLiteDatabase.pragmaNumber(name: String): Long =
    rawQuery("PRAGMA $name", null).use { check(it.moveToFirst()); it.getLong(0) }

internal fun openListeningDatabase(
    file: File,
    kind: ListeningDatabaseKind,
    migrate: (SQLiteDatabase, Int) -> Unit = { _, _ -> },
    create: (SQLiteDatabase) -> Unit,
): SQLiteDatabase {
    val db = openListeningDatabaseWritable(file)
    try {
        if (db.version == 0 && db.pragmaNumber("application_id") == 0L && db.schemaObjects().isEmpty()) {
            if (kind == ListeningDatabaseKind.COVERS) db.execSQL("PRAGMA auto_vacuum=INCREMENTAL")
            db.transaction {
                create(db)
                execSQL("PRAGMA application_id=${kind.appId}")
                version = kind.version
            }
        } else if (db.pragmaNumber("application_id") == kind.appId.toLong() && db.version in 1 until kind.version) {
            val from = db.version
            db.transaction {
                migrate(db, from)
                version = kind.version
            }
        }
        check(db.version == kind.version && db.pragmaNumber("application_id") == kind.appId.toLong())
        return db
    } catch (failure: Exception) {
        db.close()
        throw failure
    }
}

private fun openListeningDatabaseWritable(file: File): SQLiteDatabase {
    val parent = requireNotNull(file.parentFile)
    check(parent.isDirectory || parent.mkdirs())
    return SQLiteDatabase.openDatabase(file, SQLiteDatabase.OpenParams.Builder()
        .addOpenFlags(SQLiteDatabase.CREATE_IF_NECESSARY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
        .setJournalMode(SQLiteDatabase.JOURNAL_MODE_DELETE)
        .setSynchronousMode(SQLiteDatabase.SYNC_MODE_FULL)
        .setErrorHandler { /* The owning store handles corruption, including file removal. */ }
        .build())
}

internal fun openListeningDatabaseReadOnly(file: File): SQLiteDatabase =
    SQLiteDatabase.openDatabase(file, SQLiteDatabase.OpenParams.Builder()
        .addOpenFlags(SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)
        .setErrorHandler {}
        .build())

internal fun SQLiteDatabase.writeListeningSnapshot(destination: File) {
    check(!inTransaction() && !destination.exists())
    try {
        execSQL("VACUUM INTO ?", arrayOf(destination.absolutePath))
        check(destination.isFile)
        FileOutputStream(destination, true).use { it.fd.sync() }
    } catch (failure: Exception) {
        destination.delete()
        throw failure
    }
}

internal fun deleteListeningDatabase(file: File) {
    SQLiteDatabase.deleteDatabase(file)
    check(!file.exists() && listeningSidecars(file).none(File::exists))
    file.parentFile?.listFiles { child ->
        child.name.startsWith(".${file.name}.restore-") || child.name.startsWith(".${file.name}.rollback-")
    }?.forEach { check(it.delete() || !it.exists()) }
}

/** The caller holds the destination database lock and passes a validated, closed temporary database. */
internal fun replaceListeningDatabase(
    destination: File,
    source: File,
    snapshotOld: (File) -> Unit,
    verifyReplacement: () -> Unit,
) {
    val parent = requireNotNull(destination.parentFile)
    check(parent.isDirectory || parent.mkdirs())
    val staged = File.createTempFile(".${destination.name}.restore-", ".db", parent)
    val rollback = File.createTempFile(".${destination.name}.rollback-", ".db", parent).also { check(it.delete()) }
    var swapped = false
    var keepRollback = false
    try {
        source.inputStream().use { input ->
            FileOutputStream(staged).use { output ->
                input.copyTo(output)
                output.fd.sync()
            }
        }
        if (destination.isFile) snapshotOld(rollback)
        listeningSidecars(destination).forEach { check(!it.exists() || it.delete()) }
        Os.rename(staged.absolutePath, destination.absolutePath)
        swapped = true
        verifyReplacement()
    } catch (failure: Exception) {
        if (swapped) {
            try {
                listeningSidecars(destination).forEach { check(!it.exists() || it.delete()) }
                if (rollback.isFile) Os.rename(rollback.absolutePath, destination.absolutePath)
                else deleteListeningDatabase(destination)
            } catch (recovery: Exception) {
                keepRollback = true
                failure.addSuppressed(recovery)
            }
        }
        throw failure
    } finally {
        staged.delete()
        if (!keepRollback) rollback.delete()
    }
}

private fun listeningSidecars(file: File): List<File> =
    listOf("-journal", "-wal", "-shm").map { suffix -> File(file.path + suffix) }

private fun File.sha256(checkActive: () -> Unit = {}): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            checkActive()
            val size = input.read(buffer)
            if (size < 0) break
            digest.update(buffer, 0, size)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
private val SHA256 = Regex("[a-f0-9]{64}")
private val SQL_WHITESPACE = Regex("\\s+")
