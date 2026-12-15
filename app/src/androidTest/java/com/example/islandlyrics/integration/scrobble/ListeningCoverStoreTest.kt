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

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.core.database.sqlite.transaction
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningCoverStoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "album-cover-test-" + UUID.randomUUID()
    private val root = File(app.noBackupFilesDir, prefix)
    private val prefs = mutableSetOf<String>()
    private val context = object : ContextWrapper(app) {
        override fun getApplicationContext() = this
        override fun getNoBackupFilesDir() = root
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            super.getSharedPreferences((prefix + name).also { prefs.add(it) }, mode)
    }
    private val store = ListeningCoverStore.of(context)
    private val database = File(root, "listening_sync/album_covers/covers.db")

    @After fun cleanUp() {
        store.clear()
        prefs.forEach(app::deleteSharedPreferences)
        root.deleteRecursively()
    }

    @Test fun thumbnailsStaySmallAndRepeatedWritesKeepTheFirstImage() = runBlocking {
        val key = key(1)
        val bitmap = bitmap(Color.RED)
        val encoded = checkNotNull(encodeListeningCover(bitmap))
        assertTrue(encoded.size <= MAX_COVER_BYTES)
        val image = checkNotNull(BitmapFactory.decodeByteArray(encoded, 0, encoded.size))
        assertEquals(COVER_EDGE, image.width)
        assertEquals(COVER_EDGE / 2, image.height)
        store.save(key, bitmap, store.generation) { true }
        store.save(key, bitmap(Color.BLUE), store.generation) { true }
        assertEquals(1L, store.statistics().count)
        val cached = checkNotNull(store.load(key))
        assertTrue(Color.red(cached.getPixel(4, 4)) > Color.blue(cached.getPixel(4, 4)))
        val generation = store.generation
        store.clear()
        assertFalse(database.exists())
        assertNull(store.load(key))
        store.save(key, bitmap, generation) { true }
        assertFalse(database.exists())
    }

    @Test fun corruptCacheRebuildsAndDoesNotRemoveLocalListeningHistory() = runBlocking {
        val history = ListeningFootprintStore.of(context)
        val track = ListeningTrack("First", "Artist")
        val calendar = FootprintCalendar(LocalDate.of(1970, 1, 1), ZoneOffset.UTC)
        assertTrue(history.appendDevice(LocalListeningEvent(100, ByteArray(16), track, "com.example.player", 60_000, 30_000),
            history.localCaptureGeneration, calendar) { true })
        val key = key(2)
        store.save(key, bitmap(Color.RED), store.generation) { true }
        assertNotNull(store.load(key))
        database.writeText("Not a SQLite file")
        assertNull(store.load(key(3)))
        assertNull(store.load(key))
        assertEquals(1L, history.readDevice { db, _ -> db?.listeningTotalCount() })
        store.save(key, bitmap(Color.BLUE), store.generation) { true }
        assertNotNull(store.load(key))
    }

    @Test fun mergerEvictsOldestKeysAndReturnsDiskPages() = runBlocking {
        val source = File(root, "bulk-cover-fixture.db")
        val bytes = checkNotNull(encodeListeningCover(bitmap(Color.GREEN))).copyOf(MAX_COVER_BYTES)
        openListeningDatabase(source, ListeningDatabaseKind.COVERS) { it.createListeningCoverSchema() }.use { db ->
            db.transaction {
                compileStatement("INSERT INTO covers(key, data, last_used) VALUES (?, ?, ?)").use { insert ->
                    repeat(820) { index ->
                        insert.bindString(1, key(index))
                        insert.bindBlob(2, bytes)
                        insert.bindLong(3, index.toLong())
                        insert.executeUpdateDelete()
                    }
                }
            }
        }
        assertEquals(820L, store.merge(source) {})
        val stats = store.statistics()
        assertTrue(stats.count in 1L..819L)
        assertTrue(stats.bytes <= 28L * 1024L * 1024L)
        assertNull(store.load(key(0)))
        assertNotNull(store.load(key(819)))
        assertTrue(database.length() < source.length())
    }

    @Test fun cleanupKeepsCoversWhileRecordingIsEnabledOrDeviceHistoryStillExists() = runBlocking {
        val device = LocalListeningHistoryRepository.of(context)
        val history = ListeningFootprintStore.of(context)
        val calendar = FootprintCalendar(LocalDate.of(1970, 1, 1), ZoneOffset.UTC)
        val key = key(4)
        store.save(key, bitmap(Color.RED), store.generation) { true }
        device.setEnabled(true)
        device.clearUnusedCoversAfterCloudRemoval()
        assertEquals(1L, store.statistics().count)
        device.setEnabled(false)
        assertTrue(history.appendDevice(LocalListeningEvent(100, ByteArray(16), ListeningTrack("A", "B"),
            "com.example.player", 60_000, 30_000), history.localCaptureGeneration, calendar) { true })
        device.clearUnusedCoversAfterCloudRemoval()
        assertEquals(1L, store.statistics().count)
        history.clearDevice()
        device.clearUnusedCoversAfterCloudRemoval()
        assertFalse(database.exists())
    }

    private fun bitmap(color: Int): Bitmap = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
    private fun key(index: Int) = "%064x".format(Locale.ROOT, index)
}
