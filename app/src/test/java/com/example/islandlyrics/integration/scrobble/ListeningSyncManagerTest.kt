package com.example.islandlyrics.integration.scrobble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningSyncManagerTest {
    @Test fun oneClockAllowsOneListenPerEligiblePlatform() {
        val play = ListeningPlay(sample(), startedAt = 10L)
        val destinations = ListeningDestination.entries
        for (destination in destinations) {
            assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(destination))
        }
        for (second in 0L..59L) {
            play.advance(sample(second, second))
        }
        for (destination in destinations) {
            assertNull(play.reserveUpdate(destination))
        }
        play.advance(sample(60, 60))
        for (destination in destinations) {
            assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(destination))
            assertNull(play.reserveUpdate(destination))
        }
        play.interrupt()
        play.advance(sample(68, 60))
        assertEquals(60_000, play.listenedMs)
        assertNull(play.reserveUpdate(ListeningDestination.LAST_FM))
    }

    @Test fun seeksAndMissedSamplesDoNotContributeTime() {
        val play = ListeningPlay(sample(), startedAt = 10L)
        play.advance(sample())
        play.advance(sample(1, 1))
        play.advance(sample(2, 96))
        play.advance(sample(3, 97))
        play.advance(sample(4, 12))
        play.advance(sample(14, 22))
        play.advance(sample(15, 23))
        play.interrupt()
        play.advance(sample(20, 23))
        assertEquals(3_000, play.listenedMs)
    }

    @Test fun distinctQueueItemsAndContinuousWrapCanStartAnotherPlay() {
        val play = ListeningPlay(sample(), startedAt = 10L)
        assertFalse(play.matches(sample().copy(queueItemId = 9L)))
        assertFalse(play.matches(sample().copy(mediaId = "another")))
        play.advance(sample(119, 119))
        assertFalse(play.isNaturalRepeat(sample(120, 45)))
        assertTrue(play.isNaturalRepeat(sample(121, 1)))
        play.interrupt()
        assertFalse(play.isNaturalRepeat(sample(121, 1)))
    }

    @Test fun shortTracksUseThePlatformsOwnDurationRules() {
        val start = sample().copy(durationMs = 20_000L)
        val play = ListeningPlay(start, startedAt = 10L)
        for (destination in ListeningDestination.entries) play.reserveUpdate(destination)
        for (second in 0L..10L) play.advance(sample(second, second).copy(durationMs = start.durationMs))
        assertNull(play.reserveUpdate(ListeningDestination.LAST_FM))
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
    }

    private fun sample(second: Long = 0, positionSeconds: Long = 0) = ListeningSample(
        packageName = "com.example.player",
        title = "Track",
        artist = "Artist",
        album = null,
        mediaId = "track",
        mediaUri = "",
        queueItemId = 1,
        positionMs = positionSeconds * 1_000,
        durationMs = 120_000,
        speed = 1f,
        sampledAtMs = second * 1_000,
    )
}
