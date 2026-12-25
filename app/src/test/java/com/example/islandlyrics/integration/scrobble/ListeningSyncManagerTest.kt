package com.example.islandlyrics.integration.scrobble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningSyncManagerTest {
    @Test fun explicitAdFlagsAndCompleteArtistCountersAreFiltered() {
        assertTrue(isListeningAdvertisement("Artist", adFlag = 1L))
        assertTrue(isListeningAdvertisement("Artist", adFlag = -1L))
        assertFalse(isListeningAdvertisement("Artist", adFlag = 0L))
        for (label in listOf(
            "广告 • 第 2 个，共 3 个", "广告 • 第 1 个，共 4 个", "广告 • 第 3 个，共 3 个",
            "廣告·第１個,共４個", " 广告　•　第２个，共３个 ", "Ad • 2 of 3", "Advertisement · 1 of 2",
            "AD 1 OF 1", "Ａｄ\u00a0・\u00a0１ of ３", "広告 • １／３",
        )) {
            assertTrue(label, isListeningAdvertisement(label, rawArtist = "Player"))
            assertTrue(label, isListeningAdvertisement("Parsed artist", rawArtist = label))
        }
    }

    @Test fun ambiguousNamesFragmentsAndInvalidCountersAreLeftAlone() {
        for (artist in listOf(
            "Ad", "广告", "Advertisement", "Gemini", "Android", "Topsify", "Radiohead", "Ad 2",
            "广告歌", "广告 • 第 1 个", "副歌 广告 • 第 2 个，共 3 个", "Ad • 1 of 2 feat. Artist",
            "Ad • 0 of 3", "Ad • 3 of 2", "广告 • 第 1 个，共 0 个", "広告 • 2/1",
        )) {
            assertFalse(artist, isListeningAdvertisement(artist, rawArtist = artist))
        }
    }

    @Test fun consecutiveInterruptionsKeepTheSongAndExcludeTheGapFromBothClocks() {
        val play = ListeningPlay(sample())
        for (second in 0L..58L) play.advance(sample(second, second), local = true)
        for (destination in ListeningDestination.entries) {
            assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(destination))
        }
        // The gap is short enough to count as continuous playback without the interruption.
        play.interrupt()
        play.interrupt()
        val resumed = sample(60, 60)
        assertTrue(play.matches(resumed))
        play.advance(resumed, local = true)
        assertEquals(58_000L, play.localListenedMs)
        assertEquals(58_000L, play.listenedMs)
        assertFalse(play.reserveLocalListen())
        for (destination in ListeningDestination.entries) assertNull(play.reserveUpdate(destination))

        play.advance(sample(62, 62), local = true)
        assertTrue(play.reserveLocalListen())
        assertFalse(play.reserveLocalListen())
        for (destination in ListeningDestination.entries) {
            assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(destination))
            assertNull(play.reserveUpdate(destination))
        }
    }

    @Test fun oneClockAllowsOneListenPerEligiblePlatform() {
        val play = ListeningPlay(sample())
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
        val play = ListeningPlay(sample())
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
        val play = ListeningPlay(sample())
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
        val play = ListeningPlay(start)
        for (destination in ListeningDestination.entries) play.reserveUpdate(destination)
        for (second in 0L..10L) play.advance(sample(second, second).copy(durationMs = start.durationMs))
        assertNull(play.reserveUpdate(ListeningDestination.LAST_FM))
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
    }

    @Test fun listenBrainzQualifiesEvenWhenNowPlayingCouldNotBeSent() {
        val first = ListeningPlay(sample())
        assertEquals(ListeningUpdate.NOW_PLAYING, first.reserveUpdate(ListeningDestination.LISTENBRAINZ))

        for (second in 0L..60L) first.advance(sample(second, second))
        assertEquals(ListeningUpdate.LISTEN, first.reserveUpdate(ListeningDestination.LISTENBRAINZ))
        assertNull(first.reserveUpdate(ListeningDestination.LISTENBRAINZ))

        val next = sample(61).copy(mediaId = "next-track", title = "Next track")
        assertFalse(first.matches(next))
        val second = ListeningPlay(next)
        assertEquals(ListeningUpdate.NOW_PLAYING, second.reserveUpdate(ListeningDestination.LISTENBRAINZ))
        assertNull(second.reserveUpdate(ListeningDestination.LISTENBRAINZ))
    }

    @Test fun enabledDeviceSamplingQualifiesOfflineWithoutCreditingTheCloudClock() {
        val play = ListeningPlay(sample())
        for (second in 0L..60L) {
            play.advance(sample(second, second), cloud = false, local = true)
        }
        assertEquals(60_000L, play.localListenedMs)
        assertEquals(0L, play.listenedMs)
        assertTrue(play.reserveLocalListen())
        assertFalse(play.reserveLocalListen())
        play.advance(sample(61, 61), cloud = true, local = true)
        assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
        assertNull(play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
    }

    @Test fun deviceDurationFilterAndPermissionResetShareThePlaybackClock() {
        for (duration in listOf(0L, 29_999L, 30_000L)) {
            val source = sample().copy(durationMs = duration)
            val play = ListeningPlay(source)
            for (second in 0L..15L) play.advance(sample(second, second).copy(durationMs = duration), local = false)
            for (second in 16L..30L) play.advance(sample(second, second).copy(durationMs = duration), local = true)
            assertFalse(play.reserveLocalListen())
            play.advance(sample(31, 31).copy(durationMs = duration), local = true)
            assertEquals(duration == 30_000L, play.reserveLocalListen())
        }
    }

    @Test fun localEventIdentityIsDeterministicAndKeepsSameSecondPlaysDistinct() {
        val sample = sample()
        val event = requireNotNull(sample.localEvent(10_250, 180_000, 60_000))
        val same = requireNotNull(sample.localEvent(10_250, 180_000, 60_000))
        val repeat = requireNotNull(sample.localEvent(10_250, 300_000, 60_000))
        assertEquals(10L, event.at)
        assertTrue(event.event.contentEquals(same.event))
        assertFalse(event.event.contentEquals(repeat.event))
    }

    @Test fun extrapolatedStaticPlaybackStateAdvancesContinuouslyAndRespectsDurationAndSeeks() {
        val durationMs = 120_000L
        val play = ListeningPlay(sample(0, 0).copy(durationMs = durationMs))
        assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))

        // Standard MediaSession players emit PlaybackState once and keep position=0, lastPositionUpdateTime=1_000.
        for (second in 1L..61L) {
            val nowMs = second * 1_000L
            val pos = requireNotNull(
                extrapolatePlaybackPositionMs(
                    positionMs = 0L,
                    lastPositionUpdateTimeMs = 1_000L,
                    playbackSpeed = 1f,
                    nowMs = nowMs,
                    durationMs = durationMs,
                )
            )
            play.advance(sample(second, 0).copy(positionMs = pos, sampledAtMs = nowMs), cloud = true, local = true)
        }
        assertEquals(60_000L, play.listenedMs)
        assertEquals(60_000L, play.localListenedMs)
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
        assertTrue(play.reserveLocalListen())

        // A user seek jumps position discontinuously and must not be credited as continuous playback.
        val seekPos = requireNotNull(
            extrapolatePlaybackPositionMs(95_000L, 62_000L, 1f, 62_000L, durationMs)
        )
        play.advance(sample(62, 0).copy(positionMs = seekPos, sampledAtMs = 62_000L), cloud = true, local = true)
        assertEquals(60_000L, play.listenedMs)

        // Stuck STATE_PLAYING past duration + grace margin is rejected.
        assertEquals(durationMs, extrapolatePlaybackPositionMs(0L, 1_000L, 1f, 123_000L, durationMs))
        assertNull(extrapolatePlaybackPositionMs(0L, 1_000L, 1f, 127_000L, durationMs))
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
