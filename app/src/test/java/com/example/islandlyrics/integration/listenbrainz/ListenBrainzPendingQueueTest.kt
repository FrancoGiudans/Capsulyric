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

package com.example.islandlyrics.integration.listenbrainz

import com.example.islandlyrics.integration.scrobble.ListeningPage
import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.integration.scrobble.HistoryTransferPlay
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ListenBrainzPendingQueueTest {
    @get:Rule val directory = TemporaryFolder()

    private var now = 1_800_000_000L
    private val user = "first-account"
    private val entry = PendingListenBrainzListen(now - 60, ListeningTrack("Song", "Beyoncé", "Album"), 120_000L, "player")

    private fun open() = ListenBrainzPendingQueue(directory.root) { now }
    private fun record() = ListeningRecord(entry.track, entry.listenedAt, "server-msid")

    @Test fun adsNeverEnterTheQueueAndLegacyAdsCannotBeRetriedById() = runBlocking {
        val song = entry.copy(track = entry.track.copy(title = "Gemini"), durationMs = 30_000L)
        val ad = song.copy(track = song.track.copy(artist = "广告 • 第 2 个，共 3 个"))
        val queue = open()
        assertTrue(!queue.enqueue(user, ad))
        assertTrue(directory.root.listFiles()!!.isEmpty())
        assertTrue(queue.enqueue(user, song))

        // Recreate an older installation's pending file alongside a real song with the same title.
        val accountDir = directory.root.listFiles()!!.single()
        val legacy = accountDir.resolve("${ad.id}.json")
        val data = JSONObject(accountDir.resolve("${song.id}.json").readText()).put("artist", ad.track.artist)
        for (phase in listOf(PendingListenPhase.READY, PendingListenPhase.UNCONFIRMED)) {
            legacy.writeText(data.put("phase", phase.name).toString())
            val reopened = open()
            assertEquals(listOf(song), reopened.records(user))
            reopened.process(user, ad.id, { true }, submit = { error("Ad was submitted") },
                readBack = { error("Ad was retried") }, confirm = { error("Ad was confirmed") })
            assertTrue(legacy.isFile)
        }
    }

    @Test fun pendingHistorySurvivesReopenAndBlocksAnOverlappingLiveSend() = runBlocking {
        val play = HistoryTransferPlay(entry.toTransferEvent().copy(event = ByteArray(16) { 7 }))
        open().saveHistory(user, listOf(play))
        val reopened = open()
        assertEquals(play.key, reopened.historyRecords(user).single().key)
        assertTrue(reopened.historyRecords("other-account").isEmpty())
        assertTrue(reopened.records(user).isEmpty())
        reopened.enqueue(user, entry)
        reopened.process(user, entry.id, { true }, submit = { error("Historical request may have reached the server") },
            readBack = { Result.success(ListeningPage(emptyList(), 0, null, null)) },
            confirm = { error("No receipt") }, historyConflict = { true })
        assertEquals(PendingListenPhase.READY, reopened.records(user).single().phase)
        assertEquals(play.key, open().historyRecords(user).single().key)
    }

    @Test fun overlappingHistoryWithAMissingAlbumCanConfirmTheLiveEntry() = runBlocking {
        val queue = open()
        queue.enqueue(user, entry)
        val fromHistory = record().copy(track = entry.track.copy(album = null))
        queue.process(user, entry.id, { true }, submit = { error("The history already contains this listen") },
            readBack = { Result.success(ListeningPage(listOf(fromHistory), 1, entry.listenedAt, entry.listenedAt)) },
            confirm = { it == fromHistory }, historyConflict = { true })
        assertTrue(queue.records(user).isEmpty())
    }

    @Test fun offlineTracksSurviveReopenAndStayWithTheirAccount() = runBlocking {
        val firstQueue = open()
        val next = entry.copy(listenedAt = entry.listenedAt + 120, track = entry.track.copy(title = "Next"))
        firstQueue.enqueue(user, entry)
        firstQueue.enqueue(user, next)
        firstQueue.enqueue(user, entry)

        val reopened = open()
        assertEquals(listOf(entry, next), reopened.records(user))
        assertTrue(reopened.records("second-account").isEmpty())
        reopened.process("second-account", entry.id, { true }, { error("Wrong account") },
            { error("Wrong account") }, { error("Wrong account") })
        reopened.process(user, entry.id, { false }, { error("Player authorization was revoked") },
            { error("Player authorization was revoked") }, { error("Player authorization was revoked") })
        assertEquals(listOf(entry, next), reopened.records(user))
    }

    @Test fun enqueueAcknowledgesExistingDurableEntryWithoutResettingItsPhase() {
        val pending = entry.copy(phase = PendingListenPhase.UNCONFIRMED, attempts = 2, retryAt = now + 30)
        assertTrue(open().enqueue(user, pending))
        val reopened = open()
        assertTrue(reopened.enqueue(user, entry))
        assertEquals(pending, reopened.records(user).single())
        assertEquals(0L, reopened.revision.value)
    }

    @Test fun acceptanceKeepsTheEntryUntilTheExactListenIsReadAndSaved() = runBlocking {
        val queue = open()
        queue.enqueue(user, entry)
        queue.process(user, entry.id, { true }, submit = { listen ->
            assertEquals(entry.listenedAt, listen.listenedAt)
            assertEquals(PendingListenPhase.UNCONFIRMED, open().records(user).single().phase)
            Result.success(Unit)
        }, readBack = { error("Initial attempt should upload") }, confirm = { error("No readback") })
        assertEquals(PendingListenPhase.ACCEPTED, open().records(user).single().phase)

        val earlier = record().copy(listenedAt = entry.listenedAt - 1)
        val otherAlbum = record().copy(track = entry.track.copy(album = "Different release"))
        queue.process(user, entry.id, { true }, submit = { error("Already accepted") },
            readBack = { before ->
                assertEquals(entry.listenedAt + 1, before)
                Result.success(page(otherAlbum, earlier))
            }, confirm = { error("No exact match") })
        assertEquals(PendingListenPhase.ACCEPTED, queue.records(user).single().phase)

        val matched = record().copy(track = ListeningTrack(" SONG ", "BEYONCE\u0301", " ALBUM "))
        now += 600
        queue.process(user, entry.id, { true }, submit = { error("Already accepted") },
            readBack = { Result.success(page(matched)) }, confirm = { false })
        assertEquals(PendingListenPhase.ACCEPTED, queue.records(user).single().phase)

        now += 600
        open().process(user, entry.id, { true }, submit = { error("Already accepted") },
            readBack = { Result.success(page(matched)) }, confirm = { verified ->
                assertEquals(matched, verified)
                assertEquals(PendingListenPhase.ACCEPTED, queue.records(user).single().phase)
                true
            })
        assertTrue(queue.records(user).isEmpty())
    }

    @Test fun timeoutUsesTheOriginalSecondToConfirmWithoutUploadingAgain() = runBlocking {
        val queue = open()
        queue.enqueue(user, entry)
        queue.process(user, entry.id, { true }, submit = { Result.failure(IOException("Response lost")) },
            readBack = { error("Initial attempt should upload") }, confirm = { error("No readback") })
        assertEquals(PendingListenPhase.UNCONFIRMED, open().records(user).single().phase)

        now += 60
        val remote = record()
        open().process(user, entry.id, { true }, submit = { error("Server already has the listen") },
            readBack = { before ->
                assertEquals(entry.listenedAt + 1, before)
                Result.success(page(remote))
            }, confirm = { assertEquals(remote, it); true })
        assertTrue(queue.records(user).isEmpty())
    }

    @Test fun uncertainUploadWaitsForACompleteReadBeforeResending() = runBlocking {
        val queue = open()
        queue.enqueue(user, entry)
        queue.process(user, entry.id, { true }, submit = { Result.failure(IOException("Offline")) },
            readBack = { error("Initial attempt should upload") }, confirm = { error("No readback") })

        now += 60
        val incomplete = ListeningPage(emptyList(), PENDING_LISTEN_VERIFICATION_LIMIT, entry.listenedAt, entry.listenedAt)
        queue.process(user, entry.id, { true }, submit = { error("Requested second was incomplete") },
            readBack = { Result.success(incomplete) }, confirm = { error("No matching record") })
        assertEquals(PendingListenPhase.UNCONFIRMED, queue.records(user).single().phase)

        now += 60
        val operations = mutableListOf<String>()
        queue.process(user, entry.id, { true }, submit = {
            operations.add("upload")
            assertEquals(entry.id, it.id)
            assertEquals(entry.listenedAt, it.listenedAt)
            assertEquals(entry.track, it.track)
            Result.success(Unit)
        }, readBack = {
            operations.add("read")
            Result.success(page())
        }, confirm = { error("No matching record") })
        assertEquals(listOf("read", "upload"), operations)
        assertEquals(PendingListenPhase.ACCEPTED, queue.records(user).single().phase)
    }

    @Test fun rateLimitRetainsTheEntryUntilTheServerRetryTime() = runBlocking {
        val queue = open()
        queue.enqueue(user, entry)
        queue.process(user, entry.id, { true }, submit = { Result.failure(ListenBrainzApiClient.RateLimited(120)) },
            readBack = { error("Initial attempt should upload") }, confirm = { error("No readback") })
        val waiting = open().records(user).single()
        assertEquals(PendingListenPhase.READY, waiting.phase)
        assertEquals(now + 120, waiting.retryAt)

        now += 119
        queue.process(user, entry.id, { true }, submit = { error("Still rate limited") },
            readBack = { error("Still rate limited") }, confirm = { error("Still rate limited") })
        assertEquals(waiting, queue.records(user).single())
    }

    @Test fun corruptFilesDoNotBreakValidPendingQueueOrHistory() = runBlocking {
        val queue = open()
        queue.enqueue(user, entry)
        val accountDir = directory.root.listFiles()!!.single()
        java.io.File(accountDir, "broken.json").writeText("{not-json")
        java.io.File(accountDir, "history.pending").writeText("{corrupt")

        assertEquals(listOf(entry), queue.records(user))
        assertTrue(queue.historyRecords(user).isEmpty())
    }

    @Test fun skippedRowAtEarlierSecondDoesNotBlockUnconfirmedRetryWhileSameSecondWaits() = runBlocking {
        val queue = open()
        queue.enqueue(user, entry)
        queue.process(user, entry.id, { true }, submit = { Result.failure(IOException("Timeout")) },
            readBack = { error("Initial attempt should upload") }, confirm = { error("No readback") })
        assertEquals(PendingListenPhase.UNCONFIRMED, queue.records(user).single().phase)

        now += 60
        val sameSecondSkipped = ListeningPage(
            records = emptyList(),
            rawCount = 1,
            newestAt = entry.listenedAt,
            oldestAt = entry.listenedAt,
            skippedCount = 1,
            skippedTimestamps = setOf(entry.listenedAt),
        )
        queue.process(user, entry.id, { true }, submit = { error("Same second had skipped row") },
            readBack = { Result.success(sameSecondSkipped) }, confirm = { error("No record") })
        assertEquals(PendingListenPhase.UNCONFIRMED, queue.records(user).single().phase)

        now += 120
        val earlierSkipped = ListeningPage(
            records = listOf(record().copy(listenedAt = entry.listenedAt - 2, track = ListeningTrack("Earlier", "Other"))),
            rawCount = 2,
            newestAt = entry.listenedAt - 2,
            oldestAt = entry.listenedAt - 5,
            skippedCount = 1,
            skippedTimestamps = setOf(entry.listenedAt - 5),
        )
        var uploaded = false
        queue.process(user, entry.id, { true }, submit = { uploaded = true; Result.success(Unit) },
            readBack = { Result.success(earlierSkipped) }, confirm = { error("No match") })
        assertTrue(uploaded)
        assertEquals(PendingListenPhase.ACCEPTED, queue.records(user).single().phase)
    }

    @Test fun acceptedListenExpiresAfterMaxAttemptsAndTtlOnCompleteReadBack() = runBlocking {
        val queue = open()
        queue.enqueue(user, entry)
        queue.process(user, entry.id, { true }, submit = { Result.success(Unit) },
            readBack = { error("Initial upload") }, confirm = { error("No readback") })
        assertEquals(PendingListenPhase.ACCEPTED, queue.records(user).single().phase)

        repeat(6) {
            now += 600
            queue.process(user, entry.id, { true }, submit = { error("Already accepted") },
                readBack = { Result.success(page()) }, confirm = { error("No record") })
        }
        assertEquals(PendingListenPhase.ACCEPTED, queue.records(user).single().phase)

        now += 24 * 3_600L
        queue.process(user, entry.id, { true }, submit = { error("Already accepted") },
            readBack = { Result.success(page()) }, confirm = { error("No record") })
        assertTrue(queue.records(user).isEmpty())
    }

    private fun page(vararg records: ListeningRecord) = ListeningPage(
        records.toList(), records.size, records.firstOrNull()?.listenedAt, records.lastOrNull()?.listenedAt,
    )
}
