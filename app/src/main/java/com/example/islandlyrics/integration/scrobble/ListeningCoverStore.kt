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

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.database.sqlite.transaction
import coil3.BitmapImage
import coil3.asImage
import coil3.memory.MemoryCache
import com.example.islandlyrics.core.cache.AppImageCacheManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

internal data class ListeningCoverStats(val count: Long = 0, val bytes: Long = 0)

internal class ListeningCoverStore private constructor(private val context: Context) {
    private val file = File(context.noBackupFilesDir, "listening_sync/album_covers/covers.db")
    private val lock = Any()
    private val cacheGeneration = AtomicLong()
    val generation get() = cacheGeneration.get()
    private val mutableRevision = MutableStateFlow(0L)
    val revision = mutableRevision.asStateFlow()
    private val memory get() = AppImageCacheManager.getImageLoader(context).memoryCache

    suspend fun load(key: String): Bitmap? = withContext(Dispatchers.IO) {
        synchronized(lock) {
            readOrRecover(null) {
                if (!file.isFile) {
                    if (memory?.get(memoryKey(key)) != null) invalidateMemory()
                    return@readOrRecover null
                }
                val now = System.currentTimeMillis()
                val cacheKey = memoryKey(key)
                val cached = memory?.get(cacheKey)
                val lastTouch = cached?.extras?.get("touched_at") as? Long
                val bitmap = (cached?.image as? BitmapImage)?.bitmap?.takeUnless(Bitmap::isRecycled)
                if (bitmap != null && lastTouch != null && now - lastTouch in 0 until TOUCH_INTERVAL_MS) {
                    return@readOrRecover bitmap
                }
                openCoverDatabase(file).use { db ->
                    val bytes = if (bitmap == null) db.readCover(key) else null
                    val current = bitmap ?: bytes?.let(::decodeCover) ?: return@readOrRecover null
                    db.touch(key, now)
                    memory?.set(cacheKey, MemoryCache.Value(current.asImage(), mapOf("touched_at" to now)))
                    current
                }
            }
        }
    }

    fun save(key: String, bitmap: Bitmap, expectedGeneration: Long, allowed: () -> Boolean) = synchronized(lock) {
        readOrRecover(Unit) {
            if (generation != expectedGeneration || !allowed()) return@readOrRecover
            openCoverDatabase(file).use { db ->
                val now = System.currentTimeMillis()
                if (db.coverExists(key)) {
                    db.touch(key, now)
                    return@readOrRecover
                }
                val bytes = encodeListeningCover(bitmap) ?: return@readOrRecover
                if (generation != expectedGeneration || !allowed()) return@readOrRecover
                val evicted = db.transaction {
                    insertCover(key, bytes, nextUse(now))
                    trimListeningCovers()
                }
                db.reclaimCoverPages()
                evicted.forEach { memory?.remove(memoryKey(it)) }
                mutableRevision.value++
            }
        }
    }

    fun statistics(): ListeningCoverStats = synchronized(lock) {
        readOrRecover(ListeningCoverStats()) {
            if (!file.isFile) return@readOrRecover ListeningCoverStats()
            val count = openCoverDatabase(file).use { it.coverCount() }
            val bytes = file.length() + listOf("-journal", "-wal", "-shm").sumOf { File(file.path + it).length() }
            ListeningCoverStats(count, bytes)
        }
    }

    fun clear(allowed: () -> Boolean = { true }) = synchronized(lock) {
        if (allowed()) {
            deleteListeningDatabase(file)
            invalidateMemory()
        }
    }

    fun snapshot(destination: File): Long = synchronized(lock) {
        if (!file.isFile) return@synchronized openCoverDatabase(destination).use { 0L }
        openLiveCovers().use {
            it.writeListeningSnapshot(destination)
            it.coverCount()
        }
    }

    fun merge(source: File, checkActive: () -> Unit): Long = synchronized(lock) {
        openLiveCovers().use { db ->
            var inserted = 0L
            val evicted = openListeningDatabaseReadOnly(source).use { incoming ->
                db.transaction {
                    incoming.visitCovers { key, bytes, lastUsed ->
                        checkActive()
                        if (insertCover(key, bytes, lastUsed)) inserted++
                    }
                    val removed = trimListeningCovers()
                    checkActive()
                    removed
                }
            }
            db.reclaimCoverPages()
            evicted.forEach { memory?.remove(memoryKey(it)) }
            if (inserted > 0 || evicted.isNotEmpty()) mutableRevision.value++
            inserted
        }
    }

    fun replace(source: File, checkActive: () -> Unit): Long {
        val count = openCoverDatabase(source).use { db ->
            db.transaction {
                checkActive()
                trimListeningCovers()
            }
            db.reclaimCoverPages()
            db.coverCount()
        }
        return synchronized(lock) {
            checkActive()
            if (file.isFile) openLiveCovers().close()
            replaceListeningDatabase(file, source, { rollback ->
                openCoverDatabase(file).use { it.writeListeningSnapshot(rollback) }
            }) {
                openCoverDatabase(file).use { check(it.coverCount() == count) }
            }
            invalidateMemory()
            count
        }
    }

    private fun invalidateMemory() {
        cacheGeneration.incrementAndGet()
        val cache = memory
        cache?.keys?.filter { it.key.startsWith(MEMORY_PREFIX) }?.forEach(cache::remove)
        mutableRevision.value++
    }

    private inline fun <T> readOrRecover(fallback: T, block: () -> T): T = try {
        block()
    } catch (_: SQLiteDatabaseCorruptException) {
        try {
            rebuildCorruptCache()
        } catch (_: Exception) {
            com.example.islandlyrics.core.logging.AppLogger.getInstance()
                .e("ListeningCover", "Could not rebuild the album thumbnail cache")
        }
        fallback
    } catch (_: SQLiteException) {
        fallback
    } catch (_: IllegalStateException) {
        fallback
    }

    private fun rebuildCorruptCache() {
        invalidateMemory()
        deleteListeningDatabase(file)
        openCoverDatabase(file).close()
    }

    private fun openLiveCovers(): SQLiteDatabase = try {
        openCoverDatabase(file)
    } catch (_: SQLiteDatabaseCorruptException) {
        rebuildCorruptCache()
        openCoverDatabase(file)
    }

    companion object {
        private var instance: ListeningCoverStore? = null

        @Synchronized
        fun of(context: Context): ListeningCoverStore {
            val app = context.applicationContext
            return instance?.takeIf { it.context === app } ?: ListeningCoverStore(app).also { instance = it }
        }

        private fun memoryKey(key: String) = MemoryCache.Key("$MEMORY_PREFIX$key")
        private const val MEMORY_PREFIX = "listening-sync-local-cover:"
    }
}

internal fun listeningCoverKey(track: ListeningTrack): String? {
    val artist = track.artist.normalized()
    val title = track.title.normalized()
    if (artist.isEmpty() || title.isEmpty()) return null
    val album = track.album?.normalized()?.takeUnless { it in GENERIC_ALBUMS }
    val fields = if (album == null) listOf("song", title, artist) else listOf("album", album, artist)
    val text = fields.joinToString("") { "${it.length}:$it" }
    return MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

internal fun encodeListeningCover(bitmap: Bitmap): ByteArray? {
    if (bitmap.isRecycled) return null
    return try {
        val software = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        } else bitmap
        try {
            val longest = maxOf(software.width, software.height)
            val resized = if (longest > COVER_EDGE) {
                Bitmap.createScaledBitmap(
                    software,
                    (software.width.toLong() * COVER_EDGE / longest).toInt().coerceAtLeast(1),
                    (software.height.toLong() * COVER_EDGE / longest).toInt().coerceAtLeast(1),
                    true,
                )
            } else software
            try {
                val output = ByteArrayOutputStream()
                for (quality in listOf(82, 66, 50, 34)) {
                    output.reset()
                    if (resized.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, output) &&
                        output.size() in 1..MAX_COVER_BYTES
                    ) return output.toByteArray()
                }
                null
            } finally {
                if (resized !== software) resized.recycle()
            }
        } finally {
            if (software !== bitmap) software.recycle()
        }
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }
}

private fun decodeCover(bytes: ByteArray): Bitmap? =
    if (validCoverImage(bytes)) BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null

private fun validCoverImage(bytes: ByteArray): Boolean {
    if (bytes.size !in 1..MAX_COVER_BYTES) return false
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    return bounds.outMimeType == "image/webp" && bounds.outWidth in 1..COVER_EDGE && bounds.outHeight in 1..COVER_EDGE
}

private fun openCoverDatabase(file: File): SQLiteDatabase =
    openListeningDatabase(file, ListeningDatabaseKind.COVERS) { it.createListeningCoverSchema() }

internal fun SQLiteDatabase.createListeningCoverSchema() {
    execSQL("""CREATE TABLE covers (
        key TEXT PRIMARY KEY NOT NULL, data BLOB NOT NULL, last_used INTEGER NOT NULL
    ) WITHOUT ROWID""")
    execSQL("CREATE INDEX cover_lru ON covers(last_used, key)")
}

internal fun SQLiteDatabase.validateListeningCovers(count: Long, checkActive: () -> Unit) {
    require(count == coverCount() && pragmaNumber("auto_vacuum") == 2L)
    rawQuery("""SELECT 1 FROM covers WHERE typeof(key) != 'text' OR length(key) != 64
        OR typeof(data) != 'blob' OR length(data) NOT BETWEEN 1 AND $MAX_COVER_BYTES
        OR typeof(last_used) != 'integer' OR last_used NOT BETWEEN 0 AND 32503680000000 LIMIT 1""", null)
        .use { require(!it.moveToFirst()) }
    visitCovers { key, bytes, _ ->
        checkActive()
        require(COVER_KEY.matches(key) && validCoverImage(bytes))
    }
}

private fun SQLiteDatabase.coverCount(): Long =
    compileStatement("SELECT COUNT(*) FROM covers").use { it.simpleQueryForLong() }

private fun SQLiteDatabase.coverExists(key: String): Boolean =
    rawQuery("SELECT 1 FROM covers WHERE key = ?", arrayOf(key)).use { it.moveToFirst() }

private fun SQLiteDatabase.readCover(key: String): ByteArray? =
    rawQuery("SELECT data FROM covers WHERE key = ? AND length(data) <= $MAX_COVER_BYTES", arrayOf(key))
        .use { if (it.moveToFirst()) it.getBlob(0) else null }

private fun SQLiteDatabase.touch(key: String, now: Long) {
    val latest = nextUse(now)
    execSQL("UPDATE covers SET last_used = ? WHERE key = ? AND last_used < ?",
        arrayOf<Any>(latest, key, latest - TOUCH_INTERVAL_MS))
}

private fun SQLiteDatabase.nextUse(now: Long): Long =
    maxOf(now, compileStatement("SELECT COALESCE(MAX(last_used), 0) FROM covers").use { it.simpleQueryForLong() } + 1L)

private fun SQLiteDatabase.insertCover(key: String, bytes: ByteArray, lastUsed: Long): Boolean =
    compileStatement("INSERT OR IGNORE INTO covers(key, data, last_used) VALUES (?, ?, ?)").use {
        it.bindString(1, key)
        it.bindBlob(2, bytes)
        it.bindLong(3, lastUsed)
        it.executeUpdateDelete() != 0
    }

private fun SQLiteDatabase.visitCovers(consume: (String, ByteArray, Long) -> Unit) {
    var after = ""
    while (true) {
        val batch = rawQuery("""SELECT key, data, last_used FROM covers WHERE key > ?
            ORDER BY key LIMIT $COVER_READ_BATCH""", arrayOf(after)).use { rows ->
            buildList {
                while (rows.moveToNext()) add(Triple(rows.getString(0), rows.getBlob(1), rows.getLong(2)))
            }
        }
        if (batch.isEmpty()) return
        batch.forEach { (key, bytes, lastUsed) -> consume(key, bytes, lastUsed) }
        after = batch.last().first
    }
}

private fun SQLiteDatabase.trimListeningCovers(): Set<String> {
    var payload = compileStatement("SELECT COALESCE(SUM(length(data)), 0) FROM covers").use { it.simpleQueryForLong() }
    val pageSize = pragmaNumber("page_size")
    fun usedBytes() = (pragmaNumber("page_count") - pragmaNumber("freelist_count")) * pageSize
    return buildSet {
        while (payload > COVER_PAYLOAD_BUDGET || usedBytes() > COVER_DISK_BUDGET) {
            val oldest = rawQuery("SELECT key, length(data) FROM covers ORDER BY last_used, key LIMIT 1", null)
                .use { if (it.moveToFirst()) it.getString(0) to it.getLong(1) else break }
            delete("covers", "key = ?", arrayOf(oldest.first))
            payload -= oldest.second
            add(oldest.first)
        }
    }
}

private fun SQLiteDatabase.reclaimCoverPages() {
    if (pragmaNumber("freelist_count") == 0L) return
    rawQuery("PRAGMA incremental_vacuum", null).use { rows ->
        while (rows.moveToNext()) {
            // SQLite can return a row for each reclaimed page.
        }
    }
}

internal const val COVER_VERSION = 1
internal const val COVER_EDGE = 128
internal const val MAX_COVER_BYTES = 32 * 1024
private const val COVER_READ_BATCH = 16
private const val TOUCH_INTERVAL_MS = 30_000L
private const val COVER_PAYLOAD_BUDGET = 24L * 1024L * 1024L
private const val COVER_DISK_BUDGET = 28L * 1024L * 1024L
private val COVER_KEY = Regex("[a-f0-9]{64}")
private val GENERIC_ALBUMS = setOf("", "unknown", "unknown album", "<unknown>", "single", "singles", "n/a",
    "未知", "未知专辑", "未知專輯", "单曲", "單曲", "不明", "不明なアルバム", "シングル")
