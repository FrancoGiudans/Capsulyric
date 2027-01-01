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

    @Test fun repeatedBrainzMirrorImportsKeepOnlyOnePlayPerSourceAndPreserveCovers() {
        val config = LocalCanonicalConfig()
        val user = "listener"
        val owner = listeningAccountKey(user)
        val coverRelease = "11111111-2222-3333-4444-555555555555"
        val richFirst = first.copy(coverReleaseMbid = coverRelease, coverId = 99L, durationMs = 200_000L)
        val a = event(100, 1, first)
        val c = event(300, 3, second)
        assertTrue(append(a, config))
        assertTrue(append(c, config))
        val mirrorA = FootprintListen(100, "msid:a", first)
        val mirrorB = FootprintListen(180, "msid:b", richFirst)
        val mirrorC = FootprintListen(300, "msid:c", second)
        store.replace(user, null, 400L, 400L, calendar, {}) { emit ->
            listOf(mirrorA, mirrorB, mirrorC).forEach(emit)
        }
        store.rememberHistorySources(listOf(HistoryTransferPlay(a).key to mirrorA.asHistoryTransferPlay(owner).sources.single()))
        HistoryTransferStage(context).use { stage ->
            store.readLocal(user) {
                stage.write(HistoryTransferSlot.SOURCE) { insert ->
                    visitMirrorPlays(owner, {}, insert::invoke)
                }
            }
            val initial = store.importDevice(
                stage = stage,
                generation = store.localCaptureGeneration,
                calendar = calendar,
                config = config,
                checkActive = {},
                beforeCommit = {},
                isPending = { false },
                slot = HistoryTransferSlot.SOURCE,
            )
            assertEquals(1, initial.toAdd)
            assertEquals(2, initial.present)
            val repeat = store.importDevice(
                stage = stage,
                generation = store.localCaptureGeneration,
                calendar = calendar,
                config = config,
                checkActive = {},
                beforeCommit = {},
                isPending = { false },
                slot = HistoryTransferSlot.SOURCE,
            )
            assertEquals(0, repeat.toAdd)
            assertEquals(3, repeat.present)
            assertEquals(3L, store.deviceFootprint(calendar) {}?.stats?.todayCount)
        }
    }

    @Test fun captureReceiptsRequireTheSameEventAndCurrentAuthorization() {
        val generation = store.localCaptureGeneration
        val item = event(100, 1, first)
        val key = HistoryTransferPlay(item).key
        assertNull(store.captureDevice(item, generation, calendar) { false })
        assertEquals(LocalCapture(key, true), store.captureDevice(item, generation, calendar) { true })
        assertEquals(LocalCapture(key, false), store.captureDevice(item, generation, calendar) { true })
        assertNull(store.captureDevice(item.copy(track = second), generation, calendar) { true })
        assertEquals(1L, store.localRevision.value)
        store.clearDevice()
        assertNull(store.captureDevice(item, generation, calendar) { true })
        assertNull(store.deviceFootprint(calendar) {})
    }

    @Test fun liveCaptureReturnsTheImportedPrimaryKeyAndRetainsListeningEvidence() {
        val live = event(100, 4, first).copy(listenedMs = 12_000)
        val imported = HistoryTransferPlay(
            live.copy(event = ByteArray(16) { 7 }, playerPackage = null, listenedMs = null),
            listOf(
                HistorySourceKey(HistorySource.BRAINZ, "owner", live.at, "source-id"),
                HistorySourceKey(HistorySource.APPLE, "owner", live.at, "apple-id"),
            ),
            fromBrainz = true,
        )
        val generation = store.localCaptureGeneration
        HistoryTransferStage(context).use { stage ->
            stage.write(HistoryTransferSlot.SOURCE) { insert -> assertTrue(insert(imported)) }
            val counts = store.importDevice(stage, generation, calendar, LocalCanonicalConfig(),
                {}, {}, { false }, HistoryTransferSlot.SOURCE)
            assertEquals(1, counts.toAdd)
        }
        val capture = checkNotNull(store.captureDevice(live, generation, calendar) { true })
        assertEquals(LocalCapture(imported.key, true), capture)
        val revision = store.localRevision.value
        val retry = live.copy(event = live.event.copyOf())
        assertEquals(LocalCapture(imported.key, false), store.captureDevice(retry, generation, calendar) { true })
        assertEquals(revision, store.localRevision.value)
        assertEquals(1L, store.deviceFootprint(calendar) {}?.stats?.total)
        store.readDevice { db, _ ->
            checkNotNull(db)
            assertEquals(1L, db.listeningTotalCount())
            val saved = checkNotNull(db.readTransferPlay(capture.key))
            assertEquals(live.listenedMs, saved.event.listenedMs)
            assertEquals(live.playerPackage, saved.event.playerPackage)
            assertNull(db.readTransferPlay(HistoryTransferPlay(live).key))
            assertEquals(imported.sources.toSet(), saved.sources.toSet())
        }
        val player = checkNotNull(live.playerPackage)
        assertFalse(store.updateDeviceEvidence(HistoryTransferPlay(live).key, player, 30_000, generation) { true })
        assertFalse(store.updateDeviceEvidence(capture.key, player, 30_000, generation) { false })
        assertFalse(store.updateDeviceEvidence(capture.key, "another.player", 30_000, generation) { true })
        assertTrue(store.updateDeviceEvidence(capture.key, player, 30_000, generation) { true })
        assertFalse(store.updateDeviceEvidence(capture.key, player, 29_999, generation) { true })
        assertFalse(store.updateDeviceEvidence(capture.key, player, 30_000, generation) { true })
        assertEquals(revision + 1, store.localRevision.value)
        store.readDevice { db, _ ->
            checkNotNull(db)
            val saved = checkNotNull(db.readTransferPlay(capture.key))
            assertEquals(30_000L, saved.event.listenedMs)
            assertEquals(imported.sources.toSet(), saved.sources.toSet())
            assertFalse(saved.eligibleForBrainz())
            assertEquals(1L, db.listeningTotalCount())
        }
        val separate = event(live.at, 5, first)
        assertEquals(LocalCapture(HistoryTransferPlay(separate).key, true),
            store.captureDevice(separate, generation, calendar) { true })
        assertEquals(2L, store.deviceFootprint(calendar) {}?.stats?.total)
        store.clearDevice()
        assertNull(store.captureDevice(retry, generation, calendar) { true })
        assertNull(store.deviceFootprint(calendar) {})
    }

    @Test fun evidenceUpdatesNeverRecreateDeletedRowsOrTouchAReplacementWithTheSameKey() {
        val live = event(1_735_689_600L, 1, first).copy(listenedMs = 0)
        val generation = store.localCaptureGeneration
        val key = checkNotNull(store.captureDevice(live, generation, calendar) { true }).key
        fun upgrade() = store.updateDeviceEvidence(key, checkNotNull(live.playerPackage), 30_000, generation) { true }
        fun saved() = store.readDevice { db, _ -> db?.readTransferPlay(key) }
        assertFalse(checkNotNull(saved()).eligibleForBrainz())
        val snapshot = File(root, "snapshot.db")
        assertEquals(1L, store.snapshotDevice(snapshot))
        assertTrue(upgrade())
        assertTrue(checkNotNull(saved()).eligibleForBrainz())
        assertEquals(1L, store.readDevice { db, _ -> db?.listeningTotalCount() })
        assertTrue(store.deleteDevice(key.at, key.event, calendar))
        assertFalse(upgrade())
        assertNull(saved())
        assertEquals(1L, store.replaceDevice(snapshot, calendar, {}))
        assertFalse(upgrade())
        assertEquals(0L, checkNotNull(saved()).event.listenedMs)
        val restoredGeneration = store.localCaptureGeneration
        store.clearDevice()
        assertFalse(store.updateDeviceEvidence(key, checkNotNull(live.playerPackage), 30_000, restoredGeneration) { true })
        assertNull(store.captureDevice(live, restoredGeneration, calendar) { true })
        assertNull(saved())
    }

    @Test fun insertingIntoAMiddleRunAndDeletingTheInterruptionKeepsStatsAndReferencesConsistent() {
        val noSplit = LocalCanonicalConfig(autoNormalize = true, splitArtists = false)
        val original = event(100, 1, first)
        assertTrue(append(original, noSplit))
        assertTrue(append(event(300, 2, first), noSplit))
        assertFalse(append(original, noSplit))
        assertEquals(2L, store.localRevision.value)
        assertEquals(listOf(2L), groups())

        assertTrue(append(event(200, 3, second), noSplit))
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

    @Test fun conservativeNormalizationManualMergesSplitAutoAndKeepRulesClearWorkAcrossAllDimensions() {
        val defaultCfg = LocalCanonicalConfig(autoNormalize = true, splitArtists = true)
        // Traditional vs Simplified Chinese artist & fullwidth quotes auto-group and collapse runs.
        assertTrue(append(event(100, 1, ListeningTrack("It’s My Life", "米津玄師", "Album A"), 210_000L), defaultCfg))
        assertTrue(append(event(120, 2, ListeningTrack("It's My Life", "米津玄师", "Album A"), 212_000L), defaultCfg))
        assertTrue(append(event(140, 3, ListeningTrack("It's My Life", "米津玄师", "Album A"), 211_000L), defaultCfg))
        // Different version tag or large duration delta must NOT auto-group.
        assertTrue(append(event(200, 4, ListeningTrack("It's My Life (Live)", "米津玄师", "Album A"), 212_000L), defaultCfg))
        assertTrue(append(event(260, 5, ListeningTrack("It's My Life", "米津玄师", "Single"), 90_000L), defaultCfg))
        // Collaborating artists split while deduplicating when merged into the same group.
        assertTrue(append(event(300, 6, ListeningTrack("Duet", "G.E.M. / 邓紫棋", "启示录"), 200_000L), defaultCfg))
        assertEquals(listOf(1L, 1L, 1L, 3L), groups())

        // Representative display name picks the highest-play-count variant ("It's My Life" 2 vs 1).
        val songRanks = store.readDevice { db, _ ->
            checkNotNull(db).listeningChart(ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.SONG), calendar)
        }
        assertEquals("It's My Life", songRanks.first().name)
        assertEquals(3L, songRanks.first().count)

        // Live playing count resolves through canonical rules + duration guard.
        val liveCount = store.readDevice { db, _ ->
            checkNotNull(db).listeningSongCount(ListeningTrack("It’s My Life", "米津玄師", durationMs = 211_000L), config = defaultCfg)
        }
        assertEquals(3L, liveCount)

        // Merging "G.E.M." and "邓紫棋" must count the single duet play ONCE (not twice!).
        val gemKey = LocalListeningCanonicalizer.rawArtistKey("G.E.M.").toHexLower()
        val dzqKey = LocalListeningCanonicalizer.rawArtistKey("邓紫棋").toHexLower()
        assertTrue(store.mutateDeviceRules(calendar, defaultCfg) {
            upsertLocalMergeGroup(
                LocalMergeKind.ARTIST,
                listOf(
                    LocalMergeMemberInput(gemKey, "G.E.M.", isPrimary = true),
                    LocalMergeMemberInput(dzqKey, "邓紫棋"),
                ),
                displayName = "G.E.M. 邓紫棋",
                displayArtist = null,
                displayAlbum = null,
                customDisplay = true,
            )
            true
        })
        val artistRanks = store.readDevice { db, _ ->
            checkNotNull(db).listeningChart(ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.ARTIST), calendar)
        }
        assertEquals(1L, artistRanks.first { it.name == "G.E.M. 邓紫棋" }.count)

        // SPLIT_AUTO separates auto-grouped variants deterministically.
        val leftKey = LocalListeningCanonicalizer.rawSongKey("It’s My Life", "米津玄師").toHexLower()
        val rightKey = LocalListeningCanonicalizer.rawSongKey("It's My Life", "米津玄师").toHexLower()
        assertTrue(store.mutateDeviceRules(calendar, defaultCfg) {
            addLocalMergeExclusion(LocalMergeKind.SONG, leftKey, "It’s My Life", rightKey, "It's My Life", LocalExclusionReason.SPLIT_AUTO)
        })
        assertEquals(listOf(1L, 1L, 1L, 2L, 1L), groups())

        // Clearing plays with keepMergeRules = true preserves manual rules for future plays.
        store.clearDevice(keepMergeRules = true)
        assertNull(store.deviceFootprint(calendar) {})
        assertEquals(1, store.readDevice { db, _ -> checkNotNull(db).readLocalMergeSummary().manualGroupCount })
        assertTrue(append(event(500, 9, ListeningTrack("New Song", "邓紫棋", "Album B"), 180_000L), defaultCfg))
        val afterClearArtists = store.readDevice { db, _ ->
            checkNotNull(db).listeningChart(ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.ARTIST), calendar)
        }
        assertEquals(listOf("G.E.M. 邓紫棋"), afterClearArtists.map(ListeningRank::name))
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

    private fun append(
        event: LocalListeningEvent,
        config: LocalCanonicalConfig = LocalCanonicalConfig(),
    ) = store.appendDevice(event, store.localCaptureGeneration, calendar, config) { true }

    private fun event(at: Long, key: Byte, track: ListeningTrack, durationMs: Long = 60_000L) =
        LocalListeningEvent(at, ByteArray(16) { key }, track, "com.example.player", durationMs, 30_000L)

    private fun groups(): List<Long> = store.readDevice { db, revision ->
        checkNotNull(db).listeningPage(revision, LocalHistoryRequest(), null, false).groups.map(LocalHistoryGroup::count)
    }
}
