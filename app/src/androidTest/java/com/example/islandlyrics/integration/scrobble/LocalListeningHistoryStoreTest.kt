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
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalListeningHistoryStoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(app.noBackupFilesDir, "local-history-test-" + UUID.randomUUID())
    private val context = object : ContextWrapper(app) {
        override fun getApplicationContext() = this
        override fun getNoBackupFilesDir() = root
    }
    private val store = ListeningFootprintStore.of(context)
    private val calendar = FootprintCalendar(LocalDate.of(1970, 1, 1), ZoneOffset.UTC)
    private val first = ListeningTrack("First", "Band & A / B, C", "Album")
    private val second = ListeningTrack("Second", "Solo artist", "Other album")

    @After fun cleanUp() {
        root.deleteRecursively()
    }

    @Test fun insertingIntoAMiddleRunAndDeletingTheInterruptionKeepsStatsAndReferencesConsistent() {
        val original = event(100, 1, first)
        assertTrue(append(original))
        assertTrue(append(event(300, 2, first)))
        assertFalse(append(original))
        assertEquals(2L, store.localRevision.value)
        assertEquals(listOf(2L), groups())

        assertTrue(append(event(200, 3, second)))
        assertEquals(listOf(1L, 1L, 1L), groups())
        val footprint = checkNotNull(store.deviceFootprint(calendar) {})
        assertEquals(3L, footprint.stats.todayCount)
        assertEquals(3L, footprint.stats.total)
        val key = store.readDevice { db, revision ->
            checkNotNull(db).listeningPage(revision, LocalHistoryRequest(), null, false).groups[1].records.single().localKey
        }
        assertTrue(store.deleteDevice(200, checkNotNull(key), calendar))
        assertFalse(store.deleteDevice(200, key, calendar))
        assertEquals(listOf(2L), groups())
        assertEquals(2L, store.deviceFootprint(calendar) {}?.stats?.todayCount)
        store.readDevice { db, _ ->
            checkNotNull(db)
            for (table in listOf("history_tracks", "history_releases", "history_credits", "history_credit_artists", "history_artists")) {
                db.rawQuery("SELECT COUNT(*) FROM $table", null).use { row ->
                    assertTrue(table, row.moveToFirst())
                    assertEquals(table, 1L, row.getLong(0))
                }
            }
            val artists = db.listeningChart(ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.ARTIST), calendar)
            assertEquals(listOf("Band & A / B, C"), artists.map(ListeningRank::name))
        }
    }

    @Test fun eachHistoryScopeHasItsOwnFileAndClearRejectsQueuedLocalWrites() {
        assertTrue(append(event(100, 1, first)))
        store.replace("local", null, 300, 300, calendar, {}) { add -> add(FootprintListen(200, "cloud", second)) }
        store.replace("another", null, 300, 300, calendar, {}) { add -> add(FootprintListen(300, "other", second)) }

        val local = File(root, "listening_sync/local_history/history.db")
        val cloud = File(root, "listening_sync/footprint/${listeningAccountKey("local")}/footprint.db")
        assertTrue(local.isFile)
        assertTrue(cloud.isFile)
        assertEquals(1L, store.readLocal("local") { listeningTotalCount() })
        val oldGeneration = store.localCaptureGeneration
        store.clearDevice()
        assertFalse(local.exists())
        assertTrue(cloud.exists())
        assertFalse(store.appendDevice(event(130, 5, first), oldGeneration, calendar) { true })
        assertNull(store.deviceFootprint(calendar) {})
        assertTrue(append(event(400, 7, first)))
        store.delete("local")
        assertTrue(local.exists())
        assertFalse(cloud.exists())
        assertEquals(1L, store.readLocal("another") { listeningTotalCount() })
    }

    @Test fun aBlockedLocalReadDoesNotHoldEitherCloudOrCoverLocks() = runBlocking {
        assertTrue(append(event(100, 1, first)))
        store.replace("cloud", null, 200, 200, calendar, {}) { add -> add(FootprintListen(100, "cloud", second)) }
        val entered = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val holding = async(Dispatchers.IO) {
            store.readDevice { _, _ ->
                entered.complete(Unit)
                check(release.await(15, TimeUnit.SECONDS))
            }
        }
        try {
            withTimeout(5_000) { entered.await() }
            assertEquals(1L, withTimeout(5_000) {
                async(Dispatchers.IO) { store.readLocal("cloud") { listeningTotalCount() } }.await()
            })
            assertEquals(0L, withTimeout(5_000) {
                async(Dispatchers.IO) { ListeningCoverStore.of(context).statistics().count }.await()
            })
        } finally {
            release.countDown()
        }
        holding.await()
    }

    private fun append(event: LocalListeningEvent) =
        store.appendDevice(event, store.localCaptureGeneration, calendar) { true }

    private fun event(at: Long, key: Byte, track: ListeningTrack) =
        LocalListeningEvent(at, ByteArray(16) { key }, track, "com.example.player", 60_000L, 30_000L)

    private fun groups(): List<Long> = store.readDevice { db, revision ->
        checkNotNull(db).listeningPage(revision, LocalHistoryRequest(), null, false).groups.map(LocalHistoryGroup::count)
    }
}
