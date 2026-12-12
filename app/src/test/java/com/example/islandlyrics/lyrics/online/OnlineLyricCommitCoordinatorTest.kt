package com.example.islandlyrics.lyrics.online

import com.example.islandlyrics.lyrics.online.OnlineLyricCommitCoordinator.MainSelectionUpdate
import com.example.islandlyrics.lyrics.online.OnlineLyricCommitCoordinator.Outcome
import com.example.islandlyrics.lyrics.state.LyricRepository.MediaInfo
import com.example.islandlyrics.runtime.metadata.isSameTrackForOnlineFetch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OnlineLyricCommitCoordinatorTest {
    private val first = MediaInfo("Title", "Artist", "test.player", 0)

    @Test fun sameTitleVersionChangeInvalidatesPendingLyrics() = runBlocking {
        val original = first.copy(mediaId = "1", mediaUri = "file:///a")
        for (next in listOf(original.copy(mediaId = "2"), original.copy(mediaUri = "file:///b"))) {
            val commits = OnlineLyricCommitCoordinator()
            commits.observeTrack(first)
            val ticket = commits.ticket()
            commits.observeTrack(original.copy(mediaId = ""))
            commits.observeTrack(original.copy(mediaUri = ""))
            commits.observeTrack(first.copy(duration = 1234))
            assertTrue(commits.samePlayback(ticket))
            assertTrue(isSameTrackForOnlineFetch(first, original))
            assertFalse(isSameTrackForOnlineFetch(original, next))
            commits.observeTrack(next)
            assertEquals(Outcome.OBSOLETE, commits.background(ticket) { fail("Published stale lyrics") })
            assertEquals(Outcome.PUBLISHED, commits.background(commits.ticket()) {})
        }
    }

    @Test fun pendingAndNewAutomaticFetchesRespectAManualCommit() = runBlocking {
        val commits = OnlineLyricCommitCoordinator().apply { observeTrack(first) }
        val earlier = commits.ticket()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val writes = mutableListOf<String>()
        val manual = async {
            commits.withCommit {
                started.complete(Unit)
                release.await()
                writes += "user"
                commits.pageApplied(MainSelectionUpdate.MANUAL)
            }
        }
        started.await()
        val queued = async { commits.background(earlier, save = { writes += "old disk" }) { writes += "old playback" } }
        release.complete(Unit)
        manual.await()
        assertEquals(OnlineLyricCommitCoordinator.Outcome.ALREADY_APPLIED, queued.await())
        assertEquals(OnlineLyricCommitCoordinator.Outcome.ALREADY_APPLIED,
            commits.background(commits.ticket()) { writes += "forced refresh" })
        assertEquals(OnlineLyricCommitCoordinator.Outcome.PUBLISHED,
            commits.background(commits.ticket(), reapply = true) { writes += "reapply" })
        assertEquals(listOf("user", "reapply"), writes)
    }

    @Test fun keepingTheMainSelectionPreservesItsProtectionAndInvalidatesEarlierFetches() = runBlocking {
        val commits = OnlineLyricCommitCoordinator().apply { observeTrack(first) }
        commits.withCommit { commits.pageApplied(MainSelectionUpdate.MANUAL) }
        val beforeSidecars = commits.ticket()
        commits.withCommit { commits.pageApplied(MainSelectionUpdate.KEEP) }

        assertEquals(Outcome.ALREADY_APPLIED,
            commits.background(beforeSidecars, reapply = true, save = { fail("stale disk write") }) { fail("stale playback") })
        assertEquals(Outcome.ALREADY_APPLIED,
            commits.background(commits.ticket(), save = { fail("overwritten manual cache") }) { fail("overwritten manual lyrics") })

        commits.withCommit { commits.pageApplied(MainSelectionUpdate.AUTOMATIC) }
        commits.withCommit { commits.pageApplied(MainSelectionUpdate.KEEP) }
        assertEquals(Outcome.PUBLISHED, commits.background(commits.ticket()) {})
    }

    @Test fun metadataEnrichmentPreservesPlaybackButDifferentIdsAndReturningSongsInvalidateIt() = runBlocking {
        val commits = OnlineLyricCommitCoordinator().apply { observeTrack(first) }
        val ticket = commits.ticket()
        val originalPage = commits.beginPageRequest()
        commits.observeTrack(first.copy(mediaId = "one", duration = 21_000, album = "Album"))
        commits.observeTrack(first)
        assertTrue(commits.samePlayback(ticket))
        assertEquals(originalPage, commits.page)
        commits.observeTrack(first.copy(mediaId = "two"))
        assertFalse(commits.samePlayback(ticket))
        commits.observeTrack(first.copy(title = "B"))
        commits.observeTrack(first.copy(mediaId = "one"))
        assertEquals(OnlineLyricCommitCoordinator.Outcome.OBSOLETE,
            commits.background(ticket, save = { fail("stale disk write") }) { fail("stale playback") })
    }

    @Test fun failedSaveReleasesTheCommitAndDoesNotPublish() = runBlocking {
        val commits = OnlineLyricCommitCoordinator().apply { observeTrack(first) }
        val ticket = commits.ticket()
        assertTrue(runCatching {
            commits.background(ticket, save = { throw java.io.IOException("disk full") }) { fail("uncommitted playback") }
        }.isFailure)
        assertEquals(OnlineLyricCommitCoordinator.Outcome.PUBLISHED, commits.background(ticket) {})
    }
}
