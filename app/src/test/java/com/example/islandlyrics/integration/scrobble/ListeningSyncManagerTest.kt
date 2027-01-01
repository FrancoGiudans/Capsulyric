package com.example.islandlyrics.integration.scrobble

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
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
        assertEquals(58_000L, play.meter(ListeningDestination.LAST_FM).listenedMs)
        assertFalse(play.reserveLocalListen(51))
        assertTrue(play.reserveLocalListen(50))
        for (destination in ListeningDestination.entries) assertNull(play.reserveUpdate(destination))

        play.advance(sample(62, 62), local = true)
        assertEquals(60_000L, play.localListenedMs)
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
        assertEquals(60_000, play.meter(ListeningDestination.LAST_FM).listenedMs)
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
        assertEquals(3_000, play.meter(ListeningDestination.LAST_FM).listenedMs)
    }

    @Test fun distinctQueueItemsAndContinuousWrapCanStartAnotherPlay() {
        val play = ListeningPlay(sample())
        assertFalse(play.matches(sample().copy(queueItemId = 9L)))
        assertFalse(play.matches(sample().copy(mediaId = "another")))
        play.advance(sample(119, 119))
        assertFalse(play.looksLikeRepeat(sample(120, 45)))
        assertTrue(play.looksLikeRepeat(sample(121, 1)))
        play.interrupt()
        assertFalse(play.looksLikeRepeat(sample(121, 1)))
    }

    @Test fun metadataBeforePositionCannotCreateAnExtraPlayAtTheEndOfThePreviousTrack() {
        val a = sample(100, 99).copy(durationMs = 100_000, positionUpdatedAtMs = 99_000)
        val previous = ListeningPlay(a).apply { advance(a, local = true) }
        val b = a.copy(title = "B", mediaId = "b", sampledAtMs = 101_000, positionMs = 100_000)
        assertNull(resolveListeningPlay(previous, b, 201_000, 4))
        assertEquals(a, previous.sample)
        assertEquals(0L, previous.localListenedMs)
        assertEquals(0L, previous.meter(ListeningDestination.LAST_FM).listenedMs)

        val fresh = b.copy(positionMs = 950, sampledAtMs = 102_000, positionUpdatedAtMs = 101_050)
        val play = checkNotNull(resolveListeningPlay(previous, fresh, 202_000, 4))
        assertEquals(202_000L, play.startedAtMs)
        assertEquals(4L, play.generation)
        assertFalse(play.looksLikeRepeat(fresh))
        play.advance(fresh, local = true)
        assertFalse(play.reserveLocalListen())
        for (s in 1L..49L) {
            val poll = fresh.copy(positionMs = 950 + s * 1_000, sampledAtMs = 102_000 + s * 1_000)
            assertTrue(resolveListeningPlay(play, poll, 202_000 + s * 1_000, 4) === play)
            assertFalse(play.looksLikeRepeat(poll))
            play.advance(poll, local = true)
            assertFalse(play.reserveLocalListen())
        }
        play.advance(fresh.copy(positionMs = 50_000, sampledAtMs = 151_050), local = true)
        assertEquals(49_050L, play.localListenedMs)
        assertTrue(play.reserveLocalListen())
        assertFalse(play.reserveLocalListen())
        assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(ListeningDestination.LAST_FM))
    }

    @Test fun changedDurationAndRepeatedPollsCannotAdoptTheOldPlaybackState() {
        val a = sample(200, 150).copy(durationMs = 240_000, positionUpdatedAtMs = 190_000)
        val previous = ListeningPlay(a).apply { advance(a, local = true) }
        val b = a.copy(title = "B", mediaId = "b", durationMs = 180_000, sampledAtMs = 201_000)
        assertNull(resolveListeningPlay(previous, b, 301_000, 0))
        assertNull(resolveListeningPlay(previous, b.copy(positionUpdatedAtMs = 199_999), 301_000, 0))
        assertNull(resolveListeningPlay(previous, b.copy(sampledAtMs = 210_000, positionMs = 160_000), 310_000, 0))
        val start = b.copy(sampledAtMs = 211_000, positionUpdatedAtMs = 210_000, positionMs = 1_000)
        val play = checkNotNull(resolveListeningPlay(previous, start, 311_000, 0))
        play.advance(start, local = true)
        assertFalse(play.reserveLocalListen())
        val seek = start.copy(sampledAtMs = 212_000, positionUpdatedAtMs = 212_000, positionMs = 162_000)
        assertTrue(resolveListeningPlay(play, seek, 312_000, 0) === play)
        play.advance(seek, local = true)
        assertTrue(play.reserveLocalListen(90))
        assertEquals(0L, play.localListenedMs)
    }

    @Test fun refreshedTimestampsCannotTurnTheOldTrajectoryIntoANewListen() {
        val a = sample(100, 99).copy(durationMs = 100_000, queueItemId = -1)
        val previous = ListeningPlay(a).apply { advance(a, local = true) }
        val b = a.copy(title = "B", mediaId = "b", positionMs = 100_000)
        for (ms in 101_000L..104_000L step 1_000L) {
            val stale = b.copy(sampledAtMs = ms, positionUpdatedAtMs = ms)
            assertNull(resolveListeningPlay(previous, stale, ms, 0))
        }
        val fresh = b.copy(sampledAtMs = 105_000, positionUpdatedAtMs = 104_050, positionMs = 950)
        val play = checkNotNull(resolveListeningPlay(previous, fresh, 105_000, 0))
        play.advance(fresh, local = true)
        assertFalse(play.reserveLocalListen(1))
        assertEquals(0L, play.localListenedMs)
    }

    @Test fun oldProgressClampedToAShorterSongCannotTriggerAnImmediateListen() {
        val a = sample(200, 150).copy(durationMs = 240_000)
        val previous = ListeningPlay(a).apply { advance(a, local = true) }
        val b = sample(201, 100).copy(title = "B", mediaId = "b", durationMs = 100_000)
        assertNull(resolveListeningPlay(previous, b, 301_000, 0))
        val reset = b.copy(positionMs = 0, sampledAtMs = 202_000, positionUpdatedAtMs = 202_000)
        val play = checkNotNull(resolveListeningPlay(previous, reset, 302_000, 0))
        play.advance(reset, local = true)
        assertFalse(play.reserveLocalListen(1))
    }

    @Test fun positionBeforeMetadataRecoversWithEitherOnePlaybackStateOrFreshTimestamps() {
        val a = sample(100, 65).copy(queueItemId = -1)
        for (fixed in listOf(true, false)) for (firstB in listOf(102L, 104L, 105L, 107L)) {
            val polls = (101L..220L).map { second ->
                val now = second * 1_000
                val updated = if (fixed) 100_500L else now
                val position = checkNotNull(extrapolatePlaybackPositionMs(updated - 100_500, updated, 1f, now, 120_000))
                val point = a.copy(sampledAtMs = now, positionUpdatedAtMs = updated, positionMs = position)
                if (second < firstB) point else point.copy(title = "B", mediaId = "b")
            }
            assertSwitch(listOf(a) + polls, firstConfirmedB = (firstB + 1) * 1_000, local = listOf("Track", "B"))
        }
    }

    @Test fun aQuickSkipCanResetBehindTheProjectedPositionEvenWithoutAnAbsoluteDrop() {
        for ((old, low) in listOf(400L to 500L, 750L to 500L, 751L to 500L, 800L to 600L, 800L to 800L)) {
            val a = sample(100).copy(queueItemId = -1, positionMs = old)
            val updated = 101_000 - low
            val polls = (101L..220L).map { second ->
                val now = second * 1_000
                val position = checkNotNull(extrapolatePlaybackPositionMs(0, updated, 1f, now, a.durationMs))
                val point = a.copy(sampledAtMs = now, positionUpdatedAtMs = updated, positionMs = position)
                if (second == 101L) point else point.copy(title = "B", mediaId = "b")
            }
            assertSwitch(listOf(a) + polls, firstConfirmedB = 103_000, local = listOf("B"))
        }
    }

    @Test fun aResetMustRemainContinuousAndCannotJustifyTheNextSongsHighPosition() {
        val a = sample(100, 65)
        val reset = sample(101).copy(positionMs = 500, positionUpdatedAtMs = 100_500)
        for (discontinuity in listOf(false, true)) {
            val play = ListeningPlay(a).apply {
                advance(a, local = true)
                advance(reset, local = true)
            }
            // A seek off the reset trajectory or a much later tail needs independent evidence.
            val last = if (discontinuity) 105L else 165L
            fun point(s: Long) = sample(s).copy(positionMs = (s - 101) * 1_000 + if (discontinuity) 5_000 else 500)
            for (s in 102L..last) play.advance(point(s), local = true)
            for (s in last + 1..last + 3) {
                val b = point(s).copy(title = "B", mediaId = "b", queueItemId = 2)
                assertNull(resolveListeningPlay(play, b, s * 1_000, 0))
                play.interrupt()
            }
        }
    }

    @Test fun aLowPositionFollowingTheOldClockWithoutAResetCannotConfirmAStaleState() {
        val a = sample(100).copy(positionMs = 400, positionUpdatedAtMs = 99_600)
        val play = ListeningPlay(a).apply {
            advance(a)
            advance(a.copy(sampledAtMs = 101_000, positionMs = 1_400))
        }
        for (s in 102L..106L) {
            val b = a.copy(title = "B", mediaId = "b", sampledAtMs = s * 1_000, positionMs = 400 + (s - 100) * 1_000)
            assertNull(resolveListeningPlay(play, b, s * 1_000, 0))
        }
    }

    private fun ListeningPlay.poll(
        point: ListeningSample,
        wallTimeMs: Long = point.sampledAtMs,
        destinations: Set<ListeningDestination> = ListeningDestination.entries.toSet(),
    ): ListeningPlay? {
        val resolved = resolveListeningPlay(this, point, wallTimeMs, generation)
        if (resolved == null) {
            interrupt()
            return null
        }
        return resolved.advanceOrDefer(point, wallTimeMs, destinations, true, generation)
    }

    @Test fun aResetThatLooksLikeAWrapWaitsForTheNextTitleWithoutSubmittingAnotherPlay() {
        for (fixed in listOf(true, false)) for (firstB in listOf(102L, 103L)) {
            val tail = sample(100).copy(positionMs = 39_500, durationMs = 40_000, queueItemId = -1)
            val previous = ListeningPlay(tail).apply { advance(tail, local = true) }
            assertTrue(previous.reserveLocalListen(1))
            for (destination in ListeningDestination.entries) {
                assertEquals(ListeningUpdate.NOW_PLAYING, previous.reserveUpdate(destination))
            }
            fun point(s: Long) = tail.copy(
                positionMs = s * 1_000 - 100_500, sampledAtMs = s * 1_000,
                positionUpdatedAtMs = if (fixed) 100_500 else s * 1_000,
            )
            // Even the first stale head (500 ms) is above the 1% local threshold.
            for (s in 101L until firstB) {
                assertNull(previous.poll(point(s)))
                assertEquals(tail, previous.sample)
                assertEquals(s * 1_000, previous.lastSampledAtMs)
            }
            fun b(s: Long) = point(s).copy(title = "B", mediaId = "b")
            assertNull(previous.poll(b(firstB)))
            val play = checkNotNull(previous.poll(b(firstB + 1)))
            assertEquals("B", play.sample.title)
            assertEquals((firstB + 1) * 1_000, play.startedElapsedMs)
            assertEquals(0L, previous.localListenedMs)
            assertEquals(0L, play.localListenedMs)
            assertTrue(play.reserveLocalListen(1))
            assertFalse(play.reserveLocalListen(1))
            for (destination in ListeningDestination.entries) {
                assertNull(previous.reserveUpdate(destination))
                assertEquals(0L, play.meter(destination).listenedMs)
                assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(destination))
            }
        }
    }

    @Test fun queueChangeAloneCanCancelARepeatEvenWhenTheTailHadNoQueueId() {
        val tail = sample(119, 119).copy(queueItemId = -1)
        val play = ListeningPlay(tail).apply { advance(tail, local = true) }
        assertNull(play.poll(sample(120, 0)))
        val changed = sample(121, 1).copy(queueItemId = 2)
        val next = checkNotNull(play.poll(changed))
        assertEquals(changed.sampledAtMs, next.startedElapsedMs)
        assertEquals(0L, play.localListenedMs)
        assertEquals(0L, next.localListenedMs)
    }

    @Test fun durationBeforeTitleKeepsTheOriginalResetForAPlayerWithOnePlaybackState() {
        val tail = sample(119, 119)
        val play = ListeningPlay(tail).apply { advance(tail, local = true) }
        assertNull(play.poll(sample(120)))
        val corrected = sample(121, 1).copy(durationMs = 180_000, positionUpdatedAtMs = 120_000)
        assertTrue(play.poll(corrected) === play)
        val b = corrected.copy(title = "B", mediaId = "b", sampledAtMs = 122_000, positionMs = 2_000)
        assertNull(play.poll(b))
        val next = checkNotNull(play.poll(b.copy(sampledAtMs = 123_000, positionMs = 3_000)))
        assertEquals("B", next.sample.title)
        assertEquals(0L, next.localListenedMs)
    }

    @Test fun aRealRepeatReplaysAdjacentPollsEvenWhenTheirTotalGapExceedsTheMeterLimit() {
        val tail = sample(39, 39).copy(durationMs = 40_000)
        val play = ListeningPlay(tail).apply { advance(tail, local = true) }
        val head = sample(40).copy(durationMs = 40_000)
        assertNull(play.poll(head))
        assertNull(play.poll(head.copy(sampledAtMs = 41_400, positionMs = 1_400)))
        val next = checkNotNull(play.poll(head.copy(sampledAtMs = 42_800, positionMs = 2_800)))
        assertEquals(40_000L, next.startedElapsedMs)
        assertEquals(1_000L, play.localListenedMs)
        assertEquals(2_800L, next.localListenedMs)
        assertTrue(next.reserveLocalListen(1))
        assertFalse(next.reserveLocalListen(1))
        for (destination in ListeningDestination.entries) {
            assertEquals(2_800L, next.meter(destination).listenedMs)
            assertEquals(ListeningUpdate.NOW_PLAYING, next.reserveUpdate(destination))
            assertNull(next.reserveUpdate(destination))
        }
    }

    @Test fun interruptionSeekStallAndMissedPollCannotConfirmThePendingWrap() {
        val tail = sample(119, 119)
        for (point in listOf(sample(122, 2), sample(122, 45), sample(122, 0), sample(123, 3),
            sample(122, 2).copy(durationMs = 130_000))) {
            val play = ListeningPlay(tail).apply { advance(tail, local = true) }
            assertNull(play.poll(sample(120)))
            if (point == sample(122, 2)) play.interrupt()
            assertTrue(play.poll(point) === play)
            assertEquals(0L, play.localListenedMs)
            assertEquals(0L, play.meter(ListeningDestination.LAST_FM).listenedMs)
        }
    }

    @Test fun aGrantChangeWhileWaitingCannotTransferTheBufferedInterval() {
        val tail = sample(119, 119)
        val play = ListeningPlay(tail).apply { advance(tail, local = true) }
        assertNull(play.poll(sample(120)))
        assertNull(play.poll(sample(121, 1)))
        play.changeAccount(ListeningDestination.LAST_FM)
        play.resetLocalListening()
        val next = checkNotNull(play.poll(sample(122, 2)))
        assertEquals(0L, next.meter(ListeningDestination.LAST_FM).listenedMs)
        assertEquals(0L, next.localListenedMs)
        assertEquals(2_000L, next.meter(ListeningDestination.LISTENBRAINZ).listenedMs)
        assertTrue(next.poll(sample(123, 3)) === next)
        assertEquals(1_000L, next.localListenedMs)
        assertEquals(1_000L, next.meter(ListeningDestination.LAST_FM).listenedMs)
    }

    @Test fun equalLowPositionsNeedStableIdentityAndActualProgress() {
        val a = sample(100).copy(positionMs = 800, queueItemId = -1)
        val polls = (101L..220L).map { second ->
            sample(second).copy(title = "B", mediaId = "b", queueItemId = -1, positionMs = 800 + (second - 101) * 1_000)
        }
        assertSwitch(listOf(a) + polls, firstConfirmedB = 102_000, local = listOf("B"))

        val previous = ListeningPlay(a).apply { advance(a, local = true) }
        assertNull(resolveListeningPlay(previous, polls.first(), 101_000, 0))
        assertNull(resolveListeningPlay(previous, polls[1].copy(positionMs = 800), 102_000, 0))
        assertNull(resolveListeningPlay(previous, polls[2].copy(title = "C", mediaId = "c", positionMs = 800), 103_000, 0))
    }

    @Test fun aStalledLowCandidateRecoversOnlyWhenTheSameSongResumes() {
        val a = sample(100).copy(positionMs = 800, queueItemId = -1)
        for (stall in listOf(1L, 4L)) for (fixed in listOf(true, false)) {
            val resume = (101 + stall) * 1_000
            val polls = (101L..220L + stall).map { second ->
                val now = second * 1_000
                val updated = if (fixed) minOf(now, resume) else now
                val base = 800 + (updated - resume).coerceAtLeast(0)
                val pos = checkNotNull(extrapolatePlaybackPositionMs(base, updated, 1f, now, a.durationMs))
                a.copy(title = "B", mediaId = "b", positionMs = pos, sampledAtMs = now, positionUpdatedAtMs = updated)
            }
            assertSwitch(listOf(a) + polls, firstConfirmedB = resume + 1_000, local = listOf("B"))
        }
    }

    @Test fun metadataOneFrameEarlyCanCorrectToTheSameLowPositionAsThePreviousTrack() {
        val a = sample(100).copy(positionMs = 800, positionUpdatedAtMs = 99_200, queueItemId = -1)
        for (fixed in listOf(true, false)) for (queue in listOf(-1L, 11L)) {
            val polls = (101L..221L).map { second ->
                val now = second * 1_000
                val start = if (second == 101L) 99_200L else 101_200L
                val updated = if (fixed) start else now
                val pos = checkNotNull(extrapolatePlaybackPositionMs(updated - start, updated, 1f, now, a.durationMs))
                a.copy(title = "B", mediaId = "b", queueItemId = queue, positionMs = pos,
                    sampledAtMs = now, positionUpdatedAtMs = updated)
            }
            assertSwitch(listOf(a) + polls, firstConfirmedB = 103_000, local = listOf("B"))
        }
    }

    @Test fun equalLowStartAtQuarterSpeedCanAdvanceByExactlyTheJitterAllowance() {
        val a = sample(100).copy(positionMs = 800, queueItemId = -1, speed = 0.25f)
        val polls = (101L..577L).map { second ->
            a.copy(title = "B", mediaId = "b", positionMs = 800 + (second - 101) * 250,
                sampledAtMs = second * 1_000, positionUpdatedAtMs = 101_000)
        }
        assertSwitch(listOf(a) + polls, firstConfirmedB = 102_000, local = listOf("B"))
    }

    @Test fun refreshedOldLowTrajectoryNeedsARealCorrectionBeforeConfirmation() {
        val a = sample(100).copy(positionMs = 800, queueItemId = -1)
        val polls = (101L..225L).map { second ->
            val position = 800 + (if (second < 106) second - 100 else second - 106) * 1_000
            sample(second).copy(title = "B", mediaId = "b", queueItemId = -1, positionMs = position)
        }
        assertSwitch(listOf(a) + polls, firstConfirmedB = 107_000, local = listOf("B"))
    }

    @Test fun shortIntroCannotExpireTheResetEvenWhenItsDurationClipsThePosition() {
        for (duration in listOf(2_000L, 6_000L)) {
            val a = sample(100).copy(positionMs = 600, durationMs = duration, queueItemId = -1)
            val polls = (101L..220L).map { second ->
                val now = second * 1_000
                val track = if (second < 105) a else a.copy(title = "B", mediaId = "b", durationMs = 120_000)
                val pos = checkNotNull(extrapolatePlaybackPositionMs(0, 100_500, 1f, now, track.durationMs))
                track.copy(positionMs = pos, sampledAtMs = now, positionUpdatedAtMs = 100_500)
            }
            assertSwitch(listOf(a) + polls, firstConfirmedB = 106_000, local = listOf("B"))
        }
    }

    @Test fun smallPerSampleClockDriftDoesNotAccumulateIntoARejectedReset() {
        for (speed in listOf(1f, 1.5f)) for (drift in listOf(-100L, -84L, -83L, 100L)) {
            val a = sample(100, 65).copy(queueItemId = -1, speed = speed)
            val polls = (101L..220L).map { second ->
                val elapsed = second - 101
                val position = 500 + elapsed * (speed * 1_000).toLong() + minOf(3, elapsed) * drift
                val point = a.copy(positionMs = position, sampledAtMs = second * 1_000, positionUpdatedAtMs = second * 1_000)
                if (second < 105) point else point.copy(title = "B", mediaId = "b")
            }.takeWhile { it.positionMs < it.durationMs }
            assertSwitch(listOf(a) + polls, firstConfirmedB = 106_000, local = listOf("Track", "B"))
        }
    }

    @Test fun stalledHighTailCannotConfirmItselfWhenPlaybackResumes() {
        val a = sample(100, 65)
        val previous = ListeningPlay(a).apply { advance(a, local = true) }
        for (second in 101L..155L) {
            val b = sample(second, maxOf(66L, second - 36)).copy(title = "B", mediaId = "b", queueItemId = 2)
            assertNull(resolveListeningPlay(previous, b, second * 1_000, 0))
            previous.interrupt()
        }
        assertEquals(a, previous.sample)
        val start = sample(156).copy(title = "B", mediaId = "b", queueItemId = 2, positionMs = 500)
        val confirmed = checkNotNull(resolveListeningPlay(previous, start, 156_000, 0))
        confirmed.advance(start, local = true)
        assertFalse(confirmed.reserveLocalListen())
        assertEquals(0L, confirmed.localListenedMs)
    }

    @Test fun newQueueCannotSubmitTheOldTailOrTurnItsCorrectionIntoARepeat() {
        val a = sample(100).copy(durationMs = 100_000, positionMs = 98_500, queueItemId = 10)
        val tail = a.copy(title = "B", mediaId = "b", queueItemId = 11, positionMs = 99_500,
            sampledAtMs = 101_000, positionUpdatedAtMs = 101_000)
        val polls = (102L..201L).map { second ->
            tail.copy(sampledAtMs = second * 1_000, positionUpdatedAtMs = second * 1_000,
                positionMs = 500 + (second - 102) * 1_000)
        }
        assertSwitch(listOf(a, tail) + polls, firstConfirmedB = 102_000, local = listOf("Track", "B"))
    }

    private fun assertSwitch(polls: List<ListeningSample>, firstConfirmedB: Long, local: List<String>) {
        var current: ListeningPlay? = null
        val records = mutableListOf<String>()
        val cloud = mutableListOf<ListeningDestination>()
        for (point in polls) {
            val now = point.sampledAtMs
            val play = resolveListeningPlay(current, point, now, 0)
            if (point.title == "B" && now < firstConfirmedB) {
                assertNull(play)
                current?.interrupt()
                continue
            }
            checkNotNull(play)
            if (point.title == "B") assertEquals(firstConfirmedB, play.startedElapsedMs)
            assertTrue(play.advanceOrDefer(point, now, ListeningDestination.entries.toSet(), true, 0) === play)
            if (now == firstConfirmedB) {
                assertEquals(0L, play.localListenedMs)
                for (destination in ListeningDestination.entries) assertEquals(0L, play.meter(destination).listenedMs)
            }
            if (play.reserveLocalListen(50)) {
                records += point.title
                val delivery = play.localMeter.delivery
                val key = HistoryPlayKey(play.startedAtMs / 1_000, play.playId)
                delivery.finish(checkNotNull(delivery.pending), ListenReceipt.Local(key, point.durationMs, play.localListenedMs))
            }
            for (destination in ListeningDestination.entries) {
                if (play.reserveUpdate(destination) == ListeningUpdate.LISTEN) {
                    assertEquals("B", point.title)
                    assertEquals(point.durationMs / 2, now - firstConfirmedB)
                    cloud += destination
                }
            }
            current = play
        }
        assertEquals(local, records)
        assertEquals(ListeningDestination.entries, cloud)
    }

    @Test fun highTrajectoryNeverAgesIntoANewPlayEvenAcrossAQueueChangeOrPollGap() {
        val a = sample(100, 65)
        val previous = ListeningPlay(a).apply { advance(a, local = true) }
        for (s in listOf(101L, 102L, 108L, 109L)) {
            val projected = sample(s, s - 35).copy(title = "B", mediaId = "b", queueItemId = 2)
            assertNull(resolveListeningPlay(previous, projected, s * 1_000, 0))
            previous.interrupt()
        }
        val seek = sample(110, 90).copy(title = "B", mediaId = "b", queueItemId = 2)
        val play = checkNotNull(resolveListeningPlay(previous, seek, 110_000, 0))
        play.advance(seek, local = true)
        assertTrue(play.reserveLocalListen(75))
        assertEquals(0L, play.localListenedMs)
    }

    @Test fun anEarlyResetDoesNotGiveTheOldHighTrajectoryToTheNewTrack() {
        val a = sample(100, 65)
        val previous = ListeningPlay(a).apply {
            advance(a, local = true)
            advance(sample(101).copy(positionMs = 500), local = true)
        }
        val b = sample(102, 67).copy(title = "B", mediaId = "b")
        assertNull(resolveListeningPlay(previous, b, 102_000, 0))
        assertNull(resolveListeningPlay(previous, b.copy(sampledAtMs = 103_000, positionMs = 68_000), 103_000, 0))
    }

    @Test fun firstObservationFreshSeekIndependentQueueStartAndRealRepeatKeepTheirOriginalSemantics() {
        val a = sample(100, 99).copy(durationMs = 100_000, positionUpdatedAtMs = 1_000)
        val first = checkNotNull(resolveListeningPlay(null, a, 100_000, 0))
        first.advance(a, local = true)
        assertTrue(first.reserveLocalListen(99))
        val wrap = a.copy(sampledAtMs = 102_000, positionMs = 1_000, positionUpdatedAtMs = 101_000)
        assertTrue(resolveListeningPlay(first, wrap, 102_000, 0) === first)
        assertTrue(first.looksLikeRepeat(wrap))
        val b = sample(101, 90).copy(title = "B", mediaId = "b", durationMs = 100_000)
        val seek = checkNotNull(resolveListeningPlay(first, b, 101_000, 0))
        seek.advance(b, local = true)
        assertTrue(seek.reserveLocalListen(90))
        val tail = b.copy(positionMs = 100_000, queueItemId = 2)
        assertNull(resolveListeningPlay(first, tail.copy(positionUpdatedAtMs = 1_000), 101_000, 0))
        assertNull(resolveListeningPlay(first, tail, 101_000, 0))
        val queued = b.copy(positionMs = 92_000, queueItemId = 2)
        val independent = ListeningPlay(a).apply { advance(a, local = true) }
        val next = checkNotNull(resolveListeningPlay(independent, queued, 101_000, 0))
        next.advance(queued, local = true)
        assertTrue(next.reserveLocalListen(90))
        val second = queued.copy(sampledAtMs = 102_000, positionUpdatedAtMs = 102_000, positionMs = 93_000)
        assertTrue(resolveListeningPlay(next, second, 102_000, 0) === next)
        next.advance(second, local = true)
        assertFalse(next.reserveLocalListen(90))
        assertEquals(1_000L, next.localListenedMs)
    }

    @Test fun fiveSecondLoopsEachQualifyOnceOnlyForListenBrainz() {
        val destinations = ListeningDestination.entries.toSet()
        fun at(s: Long) = sample(s, s % 5).copy(durationMs = 5_000L)
        var play = ListeningPlay(at(0), startedAtMs = 10_000L).apply { advance(at(0), local = true) }
        for (start in listOf(0L, 5L)) {
            for (destination in destinations) {
                assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(destination))
            }
            for (s in play.lastSampledAtMs / 1_000 + 1 until start + 5) assertTrue(play.poll(at(s)) === play)
            val wrap = at(start + 5)
            assertNull(play.poll(wrap, 10_000 + wrap.sampledAtMs))
            assertNull(play.poll(at(start + 6)))
            val next = checkNotNull(play.poll(at(start + 7)))
            assertFalse(play.playId == next.playId)
            assertEquals(5_000L, play.meter(ListeningDestination.LISTENBRAINZ).listenedMs)
            assertEquals(2_000L, next.localListenedMs)
            assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
            assertNull(play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
            assertNull(play.reserveUpdate(ListeningDestination.LAST_FM))
            assertFalse(play.reserveLocalListen())
            play = next
        }
    }

    @Test fun aSecondShortWrapConfirmsTheFirstAndStartsAnotherCandidate() {
        fun at(s: Long) = sample(s, s % 2).copy(durationMs = 2_000L)
        var play = ListeningPlay(at(0)).apply { advance(at(0), local = true) }
        assertTrue(play.poll(at(1)) === play)
        assertNull(play.poll(at(2)))
        for (s in listOf(3L, 5L)) {
            assertNull(play.poll(at(s)))
            val next = checkNotNull(play.poll(at(s + 1)))
            assertEquals(2_000L, play.meter(ListeningDestination.LISTENBRAINZ).listenedMs)
            assertEquals((s - 1) * 1_000, next.startedElapsedMs)
            assertEquals((s + 1) * 1_000, next.lastSampledAtMs)
            play = next
        }
    }

    @Test fun doubleSpeedWrapRequiresTheRemainingDistanceToFitTheGap() {
        val start = sample(14, 28).copy(durationMs = 32_000L, speed = 2f)
        val play = ListeningPlay(start)
        play.advance(start, local = true)
        val wrap = start.copy(positionMs = 0, sampledAtMs = 16_000)
        assertFalse(play.looksLikeRepeat(wrap.copy(sampledAtMs = 15_000)))
        assertFalse(play.looksLikeRepeat(wrap.copy(sampledAtMs = 17_000, positionMs = 2_000)))
        assertNull(play.poll(wrap))
        val next = checkNotNull(play.poll(wrap.copy(positionMs = 4_000, sampledAtMs = 18_000)))
        assertEquals(2_000L, play.localListenedMs)
        assertEquals(2_000L, next.localListenedMs)
    }

    @Test fun switchingPlayersBreaksBothIntervalsWithoutSharingProgress() {
        val a = ListeningPlay(sample())
        val other = sample(2, 2).copy(packageName = "other")
        val b = ListeningPlay(other)
        a.advance(sample(), local = true)
        a.advance(sample(1, 1), local = true)
        a.interrupt()
        b.advance(other, local = true)
        b.interrupt()
        a.advance(sample(3, 3), local = true)
        a.advance(sample(4, 4), local = true)
        assertEquals(2_000L, a.localListenedMs)
        assertEquals(0L, b.localListenedMs)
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
            play.advance(sample(second, second), destinations = emptySet(), local = true)
        }
        assertEquals(60_000L, play.localListenedMs)
        assertEquals(0L, play.meter(ListeningDestination.LAST_FM).listenedMs)
        assertTrue(play.reserveLocalListen())
        assertFalse(play.reserveLocalListen())
        play.advance(sample(61, 61), local = true)
        assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
        assertNull(play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
    }

    @Test fun deviceDurationFilterAndPermissionResetShareThePlaybackClock() {
        for (duration in listOf(0L, 29_999L, 30_000L)) {
            val source = sample().copy(durationMs = duration)
            val play = ListeningPlay(source)
            for (second in 0L..15L) play.advance(sample(second, second).copy(durationMs = duration), local = false)
            assertFalse(play.reserveLocalListen(1))
            for (second in 16L..30L) play.advance(sample(second, second - 16).copy(durationMs = duration), local = true)
            assertEquals(14_000L, play.localListenedMs)
            assertFalse(play.reserveLocalListen())
            play.advance(sample(31, 15).copy(durationMs = duration), local = true)
            assertEquals(15_000L, play.localListenedMs)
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
            play.advance(sample(second, 0).copy(positionMs = pos, sampledAtMs = nowMs), local = true)
        }
        assertEquals(60_000L, play.meter(ListeningDestination.LAST_FM).listenedMs)
        assertEquals(60_000L, play.localListenedMs)
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
        assertTrue(play.reserveLocalListen())

        // A user seek jumps position discontinuously and must not be credited as continuous playback.
        val seekPos = requireNotNull(
            extrapolatePlaybackPositionMs(95_000L, 62_000L, 1f, 62_000L, durationMs)
        )
        play.advance(sample(62, 0).copy(positionMs = seekPos, sampledAtMs = 62_000L), local = true)
        assertEquals(60_000L, play.meter(ListeningDestination.LAST_FM).listenedMs)

        // Stuck STATE_PLAYING past duration + grace margin is rejected.
        assertEquals(durationMs, extrapolatePlaybackPositionMs(0L, 1_000L, 1f, 123_000L, durationMs))
        assertNull(extrapolatePlaybackPositionMs(0L, 1_000L, 1f, 127_000L, durationMs))
    }

    @Test fun wholeSecondPositionsAtQuarterSecondAndRealPollCadencesReachHalfOnce() {
        for (step in listOf(250L, 1_000L)) {
            val start = sample().copy(durationMs = 180_000)
            val play = ListeningPlay(start)
            val destination = ListeningDestination.LISTENBRAINZ
            assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(destination))
            // Previously each 1,000 ms jump over 250 ms exceeded the 250 ms error limit.
            for (ms in 0L until 90_000L step step) {
                play.advance(start.copy(sampledAtMs = ms, positionMs = ms / 1_000 * 1_000), local = true)
                assertFalse(play.reserveLocalListen())
                assertNull(play.reserveUpdate(destination))
            }
            play.advance(start.copy(sampledAtMs = 90_000, positionMs = 90_000), local = true)
            assertEquals(90_000L, play.meter(destination).listenedMs)
            assertEquals(90_000L, play.localListenedMs)
            assertTrue(play.reserveLocalListen())
            assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(destination))
            assertNull(play.reserveUpdate(destination))
        }
    }

    @Test fun jitterCatchesUpWithoutCountingUnverifiedStallsOrLateSamples() {
        val play = ListeningPlay(sample())
        val meter = play.meter(ListeningDestination.LISTENBRAINZ)
        play.advance(sample())
        play.advance(sample(1).copy(positionMs = 800))
        assertEquals(800L, meter.listenedMs)
        play.advance(sample(2, 2))
        assertEquals(2_000L, meter.listenedMs) // Per-poll min would only credit 1,800.
        play.advance(sample(3, 2))
        assertEquals(2_000L, meter.listenedMs)
        play.advance(sample(4, 4))
        play.advance(sample(3, 90))
        play.advance(sample(4, 95))
        play.advance(sample(5, 5))
        assertEquals(5_000L, meter.listenedMs)
        for (s in 6L..13L) play.advance(sample(s, 5))
        assertEquals(5_000L, meter.listenedMs)
        play.advance(sample(14, 14))
        assertEquals(5_000L, meter.listenedMs)
    }

    @Test fun speedSegmentsUseElapsedTimeAndInvalidSpeedBreaksContinuity() {
        val play = ListeningPlay(sample(), startedAtMs = 20_000)
        val meter = play.meter(ListeningDestination.LAST_FM)
        play.advance(sample())
        play.advance(sample(1, 1).copy(speed = 2f))
        play.advance(sample(2, 3).copy(speed = 2f))
        play.advance(sample(3, 5).copy(speed = 0.5f))
        play.advance(sample(5, 6).copy(speed = 0.5f))
        assertEquals(5_000L, meter.listenedMs)
        for (speed in listOf(0f, -1f, 100f, Float.NaN, Float.POSITIVE_INFINITY)) {
            assertNull(extrapolatePlaybackPositionMs(0, 1, speed, 1001, 60_000))
            play.advance(sample(6, 7).copy(speed = speed))
        }
        play.advance(sample(7, 7))
        assertEquals(5_000L, meter.listenedMs)
        play.advance(sample(8, 8))
        assertEquals(6_000L, meter.listenedMs)
    }

    @Test fun pauseOrAdExcludesThirtySecondsAndASeekDoesNotCreditSkippedAudio() {
        val play = ListeningPlay(sample())
        for (s in 0L..20L) play.advance(sample(s, s), local = true)
        play.interrupt()
        for (s in 50L..60L) play.advance(sample(s, s - 30), local = true)
        assertEquals(30_000L, play.localListenedMs)
        play.advance(sample(61, 108), local = true)
        assertEquals(30_000L, play.localListenedMs)
        assertEquals(30_000L, play.meter(ListeningDestination.LISTENBRAINZ).listenedMs)
    }

    @Test fun aWrapSplitsBothSidesAndKeepsOriginalTimeEvenIfWallClockMovesBack() {
        val first = ListeningPlay(sample(), startedAtMs = 500_000)
        for (s in 0L..119L) first.advance(sample(s, s), local = true)
        assertTrue(first.reserveLocalListen())
        val wrapped = sample(121, 1)
        assertNull(first.poll(wrapped, 400_000))
        assertNull(first.poll(sample(122, 2), 401_000))
        val second = checkNotNull(first.poll(sample(123, 3), 402_000))
        assertEquals(500_000L, first.startedAtMs)
        assertEquals(399_000L, second.startedAtMs)
        assertEquals(120_000L, first.localListenedMs)
        assertEquals(3_000L, second.localListenedMs)
        for (destination in ListeningDestination.entries) {
            assertEquals(120_000L, first.meter(destination).listenedMs)
            assertEquals(3_000L, second.meter(destination).listenedMs)
        }
        assertFalse(first.playId == second.playId)
        assertFalse(first.reserveLocalListen())
        for (s in 124L..180L) second.advance(sample(s, s - 120), local = true)
        assertTrue(second.reserveLocalListen())
        assertTrue(second.poll(sample(181, 0)) === second)
        for (s in 182L..241L) second.advance(sample(s, s - 181), local = true)
        assertFalse(second.reserveLocalListen())
    }

    @Test fun onlyAuthorizedIntervalsReachEachBoundAccountIncludingPendingProgress() {
        val fm = ListeningDestination.LAST_FM
        val brainz = ListeningDestination.LISTENBRAINZ
        val play = ListeningPlay(sample())
        for (s in 0L..40L) play.advance(sample(s, s), setOf(fm), local = true)
        play.advance(sample(41, 40), setOf(fm, brainz), local = true)
        play.advance(sample(42, 42), setOf(fm, brainz), local = true)
        assertEquals(1_000L, play.meter(brainz).listenedMs)
        val old = play.meter(fm)
        play.changeAccount(fm)
        for (s in 43L..103L) play.advance(sample(s, s), setOf(fm, brainz), local = true)
        assertEquals(42_000L, old.listenedMs)
        assertEquals(60_000L, play.meter(fm).listenedMs)
        assertEquals(62_000L, play.meter(brainz).listenedMs)
        assertEquals(103_000L, play.localListenedMs)
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(fm))
        val pending = play.meter(fm).delivery
        play.changeAccount(fm)
        pending.finish(checkNotNull(pending.pending), ListenReceipt.NetworkCompleted)
        assertNull(play.meter(fm).delivery.receipt)
        assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(fm))
        assertNull(play.reserveUpdate(fm))
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(brainz))
    }

    @Test fun returningToDeliveredAccountKeepsItsReceiptWithoutSharingTime() {
        val play = ListeningPlay(sample())
        val destination = ListeningDestination.LISTENBRAINZ
        play.bindAccount(destination, "first")
        for (s in 0L..60L) play.advance(sample(s, s), setOf(destination))
        assertEquals(0L, play.localListenedMs)
        assertEquals(0L, play.meter(ListeningDestination.LAST_FM).listenedMs)
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(destination))
        val delivery = play.meter(destination).delivery
        val receipt = ListenReceipt.Queued("first-entry")
        delivery.finish(checkNotNull(delivery.pending), receipt)
        play.changeAccount(destination)
        play.bindAccount(destination, "second")
        assertNull(play.meter(destination).delivery.receipt)
        assertEquals(0L, play.meter(destination).listenedMs)
        play.bindAccount(destination, "first")
        assertEquals(receipt, play.meter(destination).delivery.receipt)
        assertFalse(play.meter(destination).delivery.reserve())
    }

    @Test fun knownShortTracksAndOddMillisecondsKeepSeparateEligibilityBoundaries() {
        for (duration in listOf(30_000L, 30_001L)) {
            val source = sample().copy(durationMs = duration)
            val play = ListeningPlay(source)
            for (dest in ListeningDestination.entries) play.reserveUpdate(dest)
            for (ms in 0L..15_000L step 1_000L) {
                play.advance(source.copy(positionMs = ms, sampledAtMs = ms), local = true)
            }
            assertNull(play.reserveUpdate(ListeningDestination.LAST_FM))
            if (duration == 30_001L) {
                assertFalse(play.reserveLocalListen())
                assertNull(play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
                play.advance(source.copy(positionMs = 15_001, sampledAtMs = 15_001), local = true)
                assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(ListeningDestination.LAST_FM))
            }
            assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
            assertTrue(play.reserveLocalListen())
        }
        assertFalse(qualifiesListening(900_000, 239_999))
        assertTrue(qualifiesListening(900_000, 240_000))
    }

    @Test fun concurrentReservationsRetryOnlyTransientFailuresAndIgnoreLateResults() = runBlocking {
        val play = ListeningPlay(sample())
        for (s in 0L..60L) play.advance(sample(s, s), emptySet(), local = true)
        val wins = List(16) { async(Dispatchers.Default) { play.reserveLocalListen() } }.awaitAll()
        assertEquals(1, wins.count { it })
        val delivery = play.localMeter.delivery
        val attempt = checkNotNull(delivery.pending)
        assertFalse(delivery.persist(attempt) { throw IOException("storage unavailable") })
        assertNull(play.localKey)
        assertTrue(play.reserveLocalListen())
        val next = checkNotNull(delivery.pending)
        delivery.finish(attempt, ListenReceipt.Local(HistoryPlayKey(1, "stale"), 120_000, 60_000))
        assertEquals(next, delivery.pending)
        val importedKey = HistoryPlayKey(123, "ab".repeat(16))
        assertTrue(delivery.persist(next) {
            // The transaction committed but a policy update arrived before its receipt.
            play.resetLocalListening()
            assertEquals(0L, play.localListenedMs)
            assertFalse(play.localMeter.delivery.reserve())
            ListenReceipt.Local(importedKey, 120_000, 60_000)
        })
        assertEquals(importedKey, play.localKey)
        for (s in 61L..121L) play.advance(sample(s, s - 61), emptySet(), local = true)
        assertEquals(60_000L, play.localListenedMs)
        assertFalse(play.reserveLocalListen())

        val queue = ListenDelivery()
        repeat(3) {
            assertTrue(queue.reserve())
            assertFalse(queue.persist(checkNotNull(queue.pending)) { throw IOException() })
        }
        assertFalse(queue.reserve())
        assertNull(queue.receipt)
        val rejected = ListenDelivery()
        assertTrue(rejected.reserve())
        assertFalse(rejected.persist(checkNotNull(rejected.pending)) { null })
        assertFalse(rejected.reserve())
        assertNull(rejected.receipt)
    }

    @Test fun anotherPlayersRuleChangePreservesTimeAndHistoryTransferEligibility() {
        val play = ListeningPlay(sample(), startedAtMs = 1_735_689_600_000L)
        for (s in 0L..70L) play.advance(sample(s, s), local = true)
        assertFalse(play.reserveLocalListen(80))
        play.updateLocalAuthorization(previousPolicy = 7, authorizedSince = 4)
        for (s in 71L..96L) play.advance(sample(s, s), local = true)
        assertTrue(play.reserveLocalListen(80))
        assertEquals(96_000L, play.localListenedMs)
        val event = checkNotNull(play.sample.localEvent(play.startedAtMs, play.startedElapsedMs, play.localListenedMs))
        assertTrue(HistoryTransferPlay(event).eligibleForBrainz())
        assertEquals(96_000L, play.meter(ListeningDestination.LISTENBRAINZ).listenedMs)
    }

    @Test fun revokedOrReplacedGrantsDoNotInheritElapsedTimeOrDuplicateASavedPlay() {
        for (since in listOf(null, 9L)) {
            val play = ListeningPlay(sample())
            for (s in 0L..70L) play.advance(sample(s, s), local = true)
            assertTrue(play.reserveLocalListen(50))
            val saved = ListenReceipt.Local(HistoryPlayKey(10, play.playId), 120_000, play.localListenedMs)
            play.localMeter.delivery.finish(1, saved)
            play.updateLocalAuthorization(previousPolicy = 7, authorizedSince = since)
            assertEquals(0L, play.localListenedMs)
            assertFalse(play.localMeter.authorized)
            play.advance(sample(71, 71), local = true)
            play.advance(sample(72, 72), local = true)
            assertEquals(1_000L, play.localListenedMs)
            assertEquals(72_000L, play.meter(ListeningDestination.LAST_FM).listenedMs)
            assertEquals(saved.key, play.localKey)
            assertFalse(play.reserveLocalListen(50))
        }
    }

    @Test fun policyRejectedBeforeWritingAllowsOnlyANewAuthorizedAttemptInEitherOrder() = runBlocking {
        for (resetFirst in listOf(false, true)) {
            val point = sample(100, 65)
            val play = ListeningPlay(point).apply { advance(point, local = true) }
            assertTrue(play.reserveLocalListen())
            val delivery = play.localMeter.delivery
            val attempt = checkNotNull(delivery.pending)
            if (resetFirst) {
                play.resetLocalListening()
                play.advance(sample(101, 66), local = true)
                assertFalse(play.reserveLocalListen())
            }
            assertFalse(delivery.persist(attempt) {
                delivery.releaseUnwritten(attempt)
                null
            })
            if (!resetFirst) play.resetLocalListening()
            play.advance(sample(102, 67), local = false)
            assertFalse(play.reserveLocalListen())
            play.advance(sample(103, 68), local = true)
            assertTrue(play.reserveLocalListen())
            val replacement = checkNotNull(play.localMeter.delivery.pending)
            val saved = ListenReceipt.Local(HistoryPlayKey(100, play.playId), point.durationMs, 0)
            delivery.finish(attempt, saved.copy(key = HistoryPlayKey(1, "stale")))
            delivery.releaseUnwritten(attempt)
            assertNull(play.localKey)
            assertEquals(replacement, play.localMeter.delivery.pending)
            assertTrue(play.localMeter.delivery.persist(replacement) { saved })
            assertEquals(saved.key, play.localKey)
            assertFalse(play.reserveLocalListen())
        }
    }

    @Test fun policyChangesCannotExhaustTheStorageRetryBudgetOrReopenAnUnknownOutcome() = runBlocking {
        val point = sample(100, 65)
        val play = ListeningPlay(point).apply { advance(point, local = true) }
        val delivery = play.localMeter.delivery
        repeat(4) {
            assertTrue(play.reserveLocalListen())
            val attempt = checkNotNull(delivery.pending)
            play.resetLocalListening()
            assertFalse(delivery.persist(attempt) {
                delivery.releaseUnwritten(attempt)
                null
            })
            play.advance(sample(101L + it, 66L + it), local = true)
        }
        assertTrue(play.reserveLocalListen())
        assertFalse(delivery.persist(checkNotNull(delivery.pending)) { null })
        play.resetLocalListening()
        play.advance(sample(105, 70), local = true)
        assertFalse(play.reserveLocalListen())
    }

    @Test fun revokedOrCancelledWritesCannotConfirmAReplacement() = runBlocking {
        val play = ListeningPlay(sample())
        for (s in 0L..60L) play.advance(sample(s, s), local = true)
        assertTrue(play.reserveLocalListen())
        val old = play.localMeter.delivery
        val attempt = checkNotNull(old.pending)
        play.resetLocalListening()
        assertFalse(old.persist(attempt) { null })
        old.finish(attempt, ListenReceipt.Local(HistoryPlayKey(1, "old"), 120_000, 60_000))
        assertNull(play.localKey)
        assertFalse(play.reserveLocalListen())
        val destination = ListeningDestination.LISTENBRAINZ
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(destination))
        val delivery = play.meter(destination).delivery
        try {
            delivery.persist(checkNotNull(delivery.pending)) { throw CancellationException() }
            error("Cancellation was swallowed")
        } catch (_: CancellationException) {
            assertNull(delivery.receipt)
            assertNull(delivery.pending)
        }
        play.revoke(destination)
        assertEquals(0L, play.meter(destination).listenedMs)
    }

    @Test fun revokedCloudAttemptCannotCloseTheRenewedGrantOrResetTheOtherPlatform() {
        for (destination in ListeningDestination.entries) {
            val other = ListeningDestination.entries.single { it != destination }
            val play = ListeningPlay(sample())
            play.bindAccount(destination, "account")
            for (s in 0L..60L) play.advance(sample(s, s))
            assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(destination))
            val old = play.meter(destination).delivery
            play.revoke(destination)
            play.bindAccount(destination, "account")
            play.interrupt()
            play.advance(sample(61, 60))
            old.finish(checkNotNull(old.pending), null)
            assertEquals(0L, play.meter(destination).listenedMs)
            assertEquals(60_000L, play.meter(other).listenedMs)
            assertEquals(ListeningUpdate.NOW_PLAYING, play.reserveUpdate(destination))
            for (s in 62L..121L) play.advance(sample(s, s - 1))
            assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(destination))
            val renewed = play.meter(destination).delivery
            renewed.finish(checkNotNull(renewed.pending), ListenReceipt.NetworkCompleted)
            play.revoke(destination)
            play.bindAccount(destination, "account")
            assertFalse(play.meter(destination).delivery.canReserve())
        }
    }

    @Test fun localPositionUsesExactIntegerCeilingWithoutTheCloudCap() {
        fun qualifies(duration: Long, position: Long, percent: Int): Boolean {
            val first = sample().copy(durationMs = duration, positionMs = position)
            return ListeningPlay(first).run {
                advance(first, local = true)
                reserveLocalListen(percent)
            }
        }
        assertFalse(qualifies(180_000, 89_999, 50))
        assertTrue(qualifies(180_000, 90_000, 50))
        assertFalse(qualifies(600_000, 240_000, 80))
        assertFalse(qualifies(600_000, 479_999, 80))
        assertTrue(qualifies(600_000, 480_000, 80))
        assertFalse(qualifies(0, 0, 1))
        assertFalse(qualifies(29_999, 29_999, 1))
        assertFalse(qualifies(30_000, 299, 1))
        assertTrue(qualifies(30_000, 300, 1))
        assertFalse(qualifies(30_001, 29_700, 99))
        assertTrue(qualifies(30_001, 29_701, 99))
        assertFalse(qualifies(Long.MAX_VALUE, Long.MAX_VALUE / 2, 50))
        assertTrue(qualifies(Long.MAX_VALUE, Long.MAX_VALUE / 2 + 1, 50))
        assertFalse(qualifies(30_000, 30_001, 99))
        assertFalse(qualifies(30_000, 0, 0))
        assertFalse(qualifies(30_000, 30_000, 100))
    }

    @Test fun lateStartSeekAndPreferenceChangesKeepOneOriginalEventAndNoSkippedTime() {
        val first = sample(20, 108)
        val play = ListeningPlay(first, startedAtMs = 1_735_689_600_456)
        play.advance(first, local = true)
        assertTrue(play.reserveLocalListen(90))
        val event = checkNotNull(first.localEvent(play.startedAtMs, play.startedElapsedMs, play.localListenedMs))
        assertEquals(1_735_689_600L, event.at)
        assertEquals(0L, event.listenedMs)
        val key = HistoryTransferPlay(event).key
        assertEquals(play.playId, key.event)
        play.localMeter.delivery.finish(1, ListenReceipt.Local(key, first.durationMs, 0))
        play.advance(sample(21, 1), local = true)
        play.advance(sample(22, 108), local = true)
        assertFalse(play.reserveLocalListen(20))
        play.resetLocalListening()
        play.advance(sample(23, 109), local = true)
        assertFalse(play.reserveLocalListen(90))
        assertEquals(key, play.localKey)
        assertNull(play.reserveLocalEvidence())
        assertFalse(HistoryTransferPlay(event).eligibleForBrainz())

        val seek = ListeningPlay(sample())
        seek.advance(sample(), local = true)
        seek.advance(sample(1, 108), local = true)
        assertFalse(seek.reserveLocalListen(99))
        seek.interrupt()
        assertFalse(seek.reserveLocalListen(20))
        seek.advance(sample(2, 108), local = false)
        assertFalse(seek.reserveLocalListen(20))
        seek.advance(sample(3, 108), local = true)
        assertTrue(seek.reserveLocalListen(20))
        assertEquals(0L, seek.localListenedMs)
        assertEquals(ListeningUpdate.NOW_PLAYING, seek.reserveUpdate(ListeningDestination.LISTENBRAINZ))
    }

    @Test fun earlyCaptureUpgradesOnlyAtRealHalfEvenIfReceiptArrivesAfterPlayback() = runBlocking {
        for (late in listOf(false, true)) {
            val start = sample().copy(durationMs = 180_000)
            val play = ListeningPlay(start)
            fun advance(s: Long) = play.advance(sample(s, s).copy(durationMs = start.durationMs), emptySet(), true)
            for (s in 0L..36L) advance(s)
            assertTrue(play.reserveLocalListen(20))
            val saved = ListenReceipt.Local(HistoryPlayKey(42, "ab".repeat(16)), start.durationMs, play.localListenedMs)
            assertEquals(36_000L, saved.listenedMs)
            if (!late) play.localMeter.delivery.finish(1, saved)
            for (s in 37L..89L) advance(s)
            assertNull(play.reserveLocalEvidence())
            advance(90)
            if (late) {
                play.interrupt()
                assertNull(play.reserveLocalEvidence())
                play.localMeter.delivery.finish(1, saved)
            }
            val evidence = checkNotNull(play.reserveLocalEvidence())
            assertEquals(saved.copy(listenedMs = 90_000), evidence)
            assertNull(play.reserveLocalEvidence())
            assertFalse(play.evidenceDelivery.persist(1) { throw IOException("busy") })
            assertEquals(evidence, play.reserveLocalEvidence())
            assertTrue(play.evidenceDelivery.persist(2) { evidence })
            assertNull(play.reserveLocalEvidence())
            assertFalse(play.reserveLocalListen(1))
            assertEquals(0L, play.meter(ListeningDestination.LISTENBRAINZ).listenedMs)
        }
    }

    @Test fun cloudCanQualifyBeforeTheLocalThresholdWithoutASecondEvidenceWrite() {
        val play = ListeningPlay(sample())
        for (s in 0L..60L) play.advance(sample(s, s), local = true)
        assertEquals(ListeningUpdate.LISTEN, play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
        assertFalse(play.reserveLocalListen(80))
        for (s in 61L..96L) play.advance(sample(s, s), local = true)
        assertTrue(play.reserveLocalListen(80))
        play.localMeter.delivery.finish(1, ListenReceipt.Local(HistoryPlayKey(1, "key"), 120_000, play.localListenedMs))
        assertNull(play.reserveLocalEvidence())
        assertNull(play.reserveUpdate(ListeningDestination.LISTENBRAINZ))
    }

    @Test fun doubleSpeedWrapCanSupplyTheLastRealSecondOfEvidence() {
        val start = sample().copy(durationMs = 30_000, speed = 2f)
        val play = ListeningPlay(start)
        for (s in 0L..3L) play.advance(start.copy(positionMs = s * 2_000, sampledAtMs = s * 1_000), local = true)
        assertTrue(play.reserveLocalListen(20))
        val key = HistoryPlayKey(42, "ab".repeat(16))
        play.localMeter.delivery.finish(1, ListenReceipt.Local(key, start.durationMs, play.localListenedMs))
        for (s in 4L..14L) play.advance(start.copy(positionMs = s * 2_000, sampledAtMs = s * 1_000), local = true)
        assertNull(play.reserveLocalEvidence())
        val wrap = start.copy(sampledAtMs = 15_000)
        assertNull(play.poll(wrap, destinations = emptySet()))
        assertNull(play.reserveLocalEvidence())
        val next = checkNotNull(play.poll(wrap.copy(sampledAtMs = 17_000, positionMs = 4_000), destinations = emptySet()))
        assertEquals(ListenReceipt.Local(key, 30_000, 15_000), play.reserveLocalEvidence())
        assertNull(next.reserveLocalEvidence())
    }

    @Test fun extraReadAtNinetyNinePercentRecordsOnceBeforeTheNextTrack() {
        val start = sample().copy(durationMs = 30_000)
        val play = ListeningPlay(start, startedAtMs = 123_000)
        for (s in 0L..29L) play.advance(start.copy(positionMs = s * 1_000, sampledAtMs = s * 1_000), local = true)
        val last = start.copy(positionMs = 29_100, sampledAtMs = 29_100)
        play.advance(last, local = true)
        val poll = checkNotNull(play.thresholdPoll(99, 1_200, 1, 2))
        assertEquals(29_700L, poll.atMs)
        assertTrue(poll.isCurrent(play, 0, 99, 1, 2))
        assertFalse(play.reserveLocalListen(99))
        assertEquals(29_100L, play.localListenedMs)

        val actual = last.copy(positionMs = 29_700, sampledAtMs = poll.atMs)
        assertFalse(poll.accepts(actual.copy(positionMs = 29_699)))
        assertFalse(poll.accepts(actual.copy(positionMs = 0)))
        assertTrue(poll.accepts(actual))
        play.advance(actual, local = true)
        assertEquals(29_700L, play.localListenedMs)
        assertEquals(29_700L, play.meter(ListeningDestination.LISTENBRAINZ).listenedMs)
        assertTrue(play.reserveLocalListen(99))
        assertNull(play.thresholdPoll(99, 1_200, 1, 2))
        assertFalse(poll.isCurrent(play, 0, 99, 1, 2))
        assertFalse(play.reserveLocalListen(99))
        val next = sample(30).copy(mediaId = "next", title = "Next")
        assertFalse(play.matches(next))
        assertFalse(poll.accepts(next))
    }

    @Test fun thresholdPollUsesSpeedAndRoundsUpAndOnlyCoversTheLastPollingWindow() {
        fun plan(position: Long, speed: Float = 1f, duration: Long = 30_000, local: Boolean = true): Long? {
            val point = sample(10).copy(durationMs = duration, positionMs = position, speed = speed)
            val play = ListeningPlay(point)
            play.advance(point, local = local)
            return play.thresholdPoll(99, 1_200, 1, 2)?.atMs
        }
        assertEquals(10_300L, plan(29_100, 2f))
        assertEquals(10_301L, plan(29_100, 2f, 30_001))
        assertEquals(10_150L, plan(29_100, 4f))
        assertEquals(10_400L, plan(29_500, 0.5f))
        assertEquals(10_900L, plan(28_800))
        assertNull(plan(28_799))
        assertNull(plan(29_100, 0.5f))
        assertNull(plan(29_700))
        assertNull(plan(29_100, local = false))
        assertNull(plan(29_100, duration = 29_999))
        assertNull(plan(0, duration = 0))
        assertNull(plan(29_100, Float.NaN))
        assertNull(plan(177_900, duration = 180_000))
    }

    @Test fun staleThresholdPollCannotFollowAnotherPlayPolicyOrCaptureGeneration() {
        val point = sample(29, 29).copy(durationMs = 30_000)
        val play = ListeningPlay(point, generation = 7).apply { advance(point, local = true) }
        val poll = checkNotNull(play.thresholdPoll(99, 1_200, 1, 2))
        val reached = point.copy(positionMs = 29_700, sampledAtMs = poll.atMs)
        assertFalse(poll.accepts(reached.copy(mediaId = "other")))
        assertFalse(poll.accepts(reached.copy(queueItemId = 3)))
        assertFalse(poll.accepts(reached.copy(durationMs = 31_000)))
        assertFalse(poll.accepts(reached.copy(sampledAtMs = 40_000)))
        assertFalse(poll.isCurrent(null, 7, 99, 1, 2))
        assertFalse(poll.isCurrent(ListeningPlay(point, generation = 7), 7, 99, 1, 2))
        assertFalse(poll.isCurrent(play, 8, 99, 1, 2))
        assertFalse(poll.isCurrent(play, 7, 98, 1, 2))
        assertFalse(poll.isCurrent(play, 7, 99, 2, 2))
        assertFalse(poll.isCurrent(play, 7, 99, 1, 3))
        play.interrupt()
        assertFalse(poll.isCurrent(play, 7, 99, 1, 2))
        assertNull(play.thresholdPoll(99, 1_200, 1, 2))
        assertFalse(play.reserveLocalListen(99))
    }

    @Test fun ordinarySampleSupersedesPendingReadAndDeliveryPreventsRearmingAfterSeek() {
        val point = sample(29, 29).copy(durationMs = 30_000)
        val play = ListeningPlay(point).apply { advance(point, local = true) }
        val poll = checkNotNull(play.thresholdPoll(99, 1_200, 1, 2))
        play.advance(point.copy(sampledAtMs = 29_200), local = true)
        assertFalse(poll.isCurrent(play, 0, 99, 1, 2))
        assertNull(play.thresholdPoll(99, 1_200, 1, 2))
        play.advance(point.copy(sampledAtMs = 29_300, positionMs = 29_300), local = true)
        assertEquals(29_700L, play.thresholdPoll(99, 1_200, 1, 2)?.atMs)
        assertTrue(play.reserveLocalListen(90))
        assertNull(play.thresholdPoll(99, 1_200, 1, 2))
        play.localMeter.delivery.finish(1, ListenReceipt.Local(HistoryPlayKey(1, "key"), 30_000, 300))
        play.advance(point.copy(sampledAtMs = 30_000), local = true)
        assertNull(play.thresholdPoll(99, 1_200, 1, 2))
        assertFalse(play.reserveLocalListen(90))
    }

    @Test fun onlyVerifiedWrapCompletesTheOldPlaysLastPercent() {
        val start = sample().copy(durationMs = 30_000)
        val play = ListeningPlay(start, startedAtMs = 123_000)
        for (s in 0L..29L) play.advance(sample(s, s).copy(durationMs = start.durationMs), local = true)
        assertFalse(play.reserveLocalListen(99))
        val wrap = start.copy(sampledAtMs = 30_000)
        assertFalse(play.looksLikeRepeat(wrap.copy(title = "Skipped to another track", mediaId = "next")))
        assertFalse(play.looksLikeRepeat(wrap.copy(sampledAtMs = 34_000)))
        assertFalse(play.looksLikeRepeat(wrap.copy(sampledAtMs = 29_100)))
        val scheduled = checkNotNull(play.thresholdPoll(99, 1_200, 1, 2))
        assertNull(play.poll(wrap, 153_000, emptySet()))
        assertFalse(scheduled.isCurrent(play, 0, 99, 1, 2))
        assertFalse(play.reserveLocalListen(99))
        val next = checkNotNull(play.poll(wrap.copy(sampledAtMs = 32_000, positionMs = 2_000), 155_000, emptySet()))
        assertTrue(play.reserveLocalListen(99))
        assertFalse(play.reserveLocalListen(99))
        assertEquals(123_000L, play.startedAtMs)
        assertEquals(30_000L, play.localListenedMs)
        assertFalse(next.reserveLocalListen(99))
        assertFalse(next.playId == play.playId)
        next.advance(wrap.copy(positionMs = 29_000, sampledAtMs = 59_000), local = true)
        next.interrupt()
        assertFalse(next.looksLikeRepeat(wrap.copy(sampledAtMs = 60_000)))
        assertFalse(next.reserveLocalListen(99))
    }

    @Test fun fractionalSpeedClippedResetAcceptsOneMillisecondTruncationDifference() {
        val intro = sample(100, 10).copy(
            mediaId = "intro",
            title = "Intro",
            durationMs = 15_000,
            speed = 1.5f,
            sampledAtMs = 100_000,
            positionUpdatedAtMs = 100_000,
        )
        val play = ListeningPlay(intro).apply { advance(intro, local = true) }
        val resetPos = checkNotNull(extrapolatePlaybackPositionMs(0, 100_500, 1.5f, 101_001, 15_000))
        play.advance(intro.copy(positionMs = resetPos, sampledAtMs = 101_001, positionUpdatedAtMs = 100_500), local = true)
        val clipped = checkNotNull(extrapolatePlaybackPositionMs(0, 100_500, 1.5f, 112_000, 15_000))
        play.advance(intro.copy(positionMs = clipped, sampledAtMs = 112_000, positionUpdatedAtMs = 100_500), local = true)
        val newPos1 = checkNotNull(extrapolatePlaybackPositionMs(0, 100_500, 1.5f, 113_000, 120_000))
        val newPos2 = checkNotNull(extrapolatePlaybackPositionMs(0, 100_500, 1.5f, 114_000, 120_000))
        val nextTrack1 = intro.copy(
            mediaId = "next", title = "Next", durationMs = 120_000,
            positionMs = newPos1, sampledAtMs = 113_000, positionUpdatedAtMs = 100_500,
        )
        val nextTrack2 = nextTrack1.copy(positionMs = newPos2, sampledAtMs = 114_000)
        assertTrue(play.hasResidualPosition(nextTrack1))
        assertFalse(play.hasResidualPosition(nextTrack2))
    }

    @Test fun naturalRepeatStartingAtDurationEndAssignsDistinctPlayId() {
        val atEnd = sample(10, 30).copy(durationMs = 30_000)
        val play = ListeningPlay(atEnd, startedAtMs = 100_000).apply { advance(atEnd, local = true) }
        val wrap = atEnd.copy(positionMs = 1_000, sampledAtMs = 11_000, positionUpdatedAtMs = 11_000)
        assertNull(play.poll(wrap, 101_000, emptySet()))
        val next = checkNotNull(play.poll(wrap.copy(positionMs = 3_000, sampledAtMs = 13_000), 103_000, emptySet()))
        assertTrue(next.startedElapsedMs > play.startedElapsedMs)
        assertFalse(next.playId == play.playId)
    }

    @Test fun thresholdPollRetriesOnceWhenSampleLagsSlightlyBehindThreshold() {
        val start = sample(29, 29).copy(durationMs = 30_000)
        val play = ListeningPlay(start).apply { advance(start, local = true) }
        val poll = checkNotNull(play.thresholdPoll(99, 1_200, 1, 2))
        assertEquals(29_700L, poll.atMs)
        val lagged = start.copy(positionMs = 29_680, sampledAtMs = 29_700, positionUpdatedAtMs = 29_700)
        assertFalse(poll.accepts(lagged))
        val retry = checkNotNull(poll.retryOnLag(lagged))
        assertEquals(29_720L, retry.atMs)
        assertTrue(retry.isCurrent(play, 0, 99, 1, 2))
        assertTrue(retry.accepts(start.copy(positionMs = 29_700, sampledAtMs = 29_720, positionUpdatedAtMs = 29_720)))
        assertNull(retry.retryOnLag(start.copy(positionMs = 29_690, sampledAtMs = 29_720, positionUpdatedAtMs = 29_720)))
    }

    @Test fun taiwanTraditionalChineseAdCounterIsFiltered() {
        assertTrue(isListeningAdvertisement("廣告 • 第 1 則，共 2 則"))
        assertTrue(isListeningAdvertisement("广告 - 第1则,共2则"))
        assertFalse(isListeningAdvertisement("廣告 • 第 3 則，共 2 則"))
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
        positionUpdatedAtMs = second * 1_000,
    )
}
