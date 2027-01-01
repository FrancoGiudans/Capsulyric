package com.example.islandlyrics.ui.overlay.floating

import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.LabFeatureManager
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingLyricsVisibilityTest {
    private val song = FloatingLyricsTrack("player", "one", "", "First song", "Artist")

    @Test
    fun malformedStoredSwitchesAreSafeDuringStartupAndPauseRecovery() {
        val values = mutableMapOf<String, Any>(
            "lab_super_island_advanced_style_migrated" to 1,
            "lab_experiment_updates_migrated" to "false",
            "lab_floating_lyrics_migrated" to "false",
            "desktop_lyrics_visibility_migrated" to 1,
            AppPreferences.Keys.FLOATING_LYRICS_ENABLED to "false",
            LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED to 1,
            LabFeatureManager.KEY_FLOATING_WORD_HIGH_FPS_ENABLED to "true",
            FloatingLyricsVisibility.MANUALLY_HIDDEN to 1,
            FloatingLyricsVisibility.KEEP_ON_PAUSE to "true",
            FloatingLyricsVisibility.RECOVERY to setOf("on_resume"),
            FloatingLyricsVisibility.RESUME_NEXT_TRACK to "true"
        )
        val prefs = floatingPreferences(values)
        FloatingLyricsVisibility.restoreManualDismissal(prefs)
        for (key in LabFeatureManager.migrationKeys) assertEquals(true, values[key])
        assertFalse(FloatingLyricsVisibility.session.value.isHidden)
        assertFalse(LabFeatureManager.isFloatingLyricsEnabled(prefs))
        assertFalse(LabFeatureManager.isFloatingWordHighFpsEnabled(prefs))
        assertFalse(FloatingLyricsVisibility.readKeepOnPause(prefs))
        assertEquals(FloatingLyricsRecovery.OFF, FloatingLyricsVisibility.readRecovery(prefs))

        values[LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED] = "true"
        assertFalse(LabFeatureManager.isFloatingLyricsEnabled(prefs))
        values[FloatingLyricsVisibility.KEEP_ON_PAUSE] = true
        values[FloatingLyricsVisibility.RESUME_NEXT_TRACK] = true
        assertTrue(FloatingLyricsVisibility.readKeepOnPause(prefs))
        assertEquals(FloatingLyricsRecovery.NEXT_TRACK, FloatingLyricsVisibility.readRecovery(prefs))
        values[FloatingLyricsVisibility.RECOVERY] = "on_resume"
        assertEquals(FloatingLyricsRecovery.ON_RESUME, FloatingLyricsVisibility.readRecovery(prefs))
    }

    @Test
    fun permissionChangesNotifyTheServiceWithoutChangingPlaybackOrManualDismissal() = runBlocking {
        val visibility = FloatingLyricsVisibility
        val prefs = floatingPreferences(mutableMapOf())
        try {
            visibility.updatePlayback(FloatingLyricsPlayback.PLAYING, song)
            for (hidden in listOf(false, true)) {
                if (hidden) visibility.hide(prefs)
                val before = visibility.session.value
                val signal = async(start = CoroutineStart.UNDISPATCHED) { visibility.permissionChanged.first() }
                visibility.onPermissionChanged()
                withTimeout(1_000) { signal.await() }
                assertEquals(before, visibility.session.value)
                assertEquals(!hidden, before.shouldShow(true, false, true, false))
            }
        } finally {
            visibility.showNow(prefs)
            visibility.updatePlayback(FloatingLyricsPlayback.INACTIVE)
        }
    }

    @Test
    fun legacyHiddenStateStillMigratesAndCanBeCleared() {
        val prefs = floatingPreferences(mutableMapOf(
            "lab_super_island_advanced_style_migrated" to true,
            "lab_experiment_updates_migrated" to true,
            LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED to true,
            AppPreferences.Keys.FLOATING_LYRICS_ENABLED to false
        ))
        try {
            FloatingLyricsVisibility.restoreManualDismissal(prefs)
            assertTrue(FloatingLyricsVisibility.session.value.isHidden)
        } finally {
            FloatingLyricsVisibility.showNow(prefs)
        }
        FloatingLyricsVisibility.restoreManualDismissal(prefs)
        assertFalse(FloatingLyricsVisibility.session.value.isHidden)
    }

    @Test
    fun storedCoordinatesAreOnlyUsedAsAnIntPair() {
        val x = FloatingLyricsWindowPositionStore.KEY_POS_X
        val y = FloatingLyricsWindowPositionStore.KEY_POS_Y
        assertNull(FloatingLyricsWindowPositionStore.savedPosition(mapOf(x to "0", y to 240)))
        assertNull(FloatingLyricsWindowPositionStore.savedPosition(mapOf(x to 0, y to 240L)))
        assertNull(FloatingLyricsWindowPositionStore.savedPosition(mapOf(y to 240)))
        assertEquals(FloatingLyricsWindowPosition(-8, 240, true),
            FloatingLyricsWindowPositionStore.savedPosition(mapOf(x to -8, y to 240)))
    }

    @Test
    fun activeMediaClockInterpolatesBetweenProgressPublicationsEvenWithLyricsWindowHidden() {
        val playing = FloatingLyricsSession().withPlayback(FloatingLyricsPlayback.PLAYING, song, "session")
            .copy(clock = FloatingLyricsClock(1_000, 10_000, 1f))
            .hide(FloatingLyricsRecovery.OFF)
        val clock = requireNotNull(playing.clockFor(song, "session"))

        assertEquals(listOf(1_000L, 1_120L, 1_240L, 1_360L), (10_000L..10_360L step 120L).map(clock::positionAt))
        assertNull(playing.clockFor(song, "previous session"))
        assertNull(playing.clockFor(song.copy(mediaId = "other track"), "session"))

        val paused = playing.withPlayback(FloatingLyricsPlayback.PAUSED, song, "session")
            .copy(clock = FloatingLyricsClock(1_400, 10_400, 0f))
        assertEquals(1_400L, requireNotNull(paused.clockFor(song, "session")).positionAt(10_800))
        val seek = playing.copy(clock = FloatingLyricsClock(600, 10_800, 2f))
        assertEquals(840L, requireNotNull(seek.clockFor(song, "session")).positionAt(10_920))
    }

    @Test
    fun closeForCurrentTrackSurvivesResumeAndIncompleteMetadata() {
        val hidden = FloatingLyricsSession().withPlayback(FloatingLyricsPlayback.PLAYING, song)
            .copy(dismissal = FloatingLyricsDismissal.UNTIL_NEXT_TRACK)

        val resumed = hidden.withPlayback(FloatingLyricsPlayback.PAUSED, song.copy(mediaId = ""))
            .withPlayback(FloatingLyricsPlayback.INACTIVE, null)
            .withPlayback(FloatingLyricsPlayback.PLAYING, null)
            .withPlayback(FloatingLyricsPlayback.PLAYING, song)

        assertTrue(resumed.isHidden)
        assertFalse(resumed.shouldShow(true, true, true, false))
        assertTrue(resumed.copy(dismissal = FloatingLyricsDismissal.VISIBLE).shouldShow(true, true, true, false))
    }

    @Test
    fun nextTrackRestoresOnlyWhenShowingIsEnabled() {
        val hidden = FloatingLyricsSession().withPlayback(FloatingLyricsPlayback.PLAYING, song)
            .copy(dismissal = FloatingLyricsDismissal.UNTIL_NEXT_TRACK)
        val next = hidden.withPlayback(FloatingLyricsPlayback.PLAYING, song.copy(mediaId = "two"))

        assertFalse(next.isHidden)
        assertTrue(next.shouldShow(true, false, true, false))
        assertFalse(next.shouldShow(false, false, true, false))
    }

    @Test
    fun firstTrackIdentityDoesNotRestoreANextTrackDismissal() {
        val hidden = FloatingLyricsSession().hide(FloatingLyricsRecovery.NEXT_TRACK)
        val current = hidden.withPlayback(FloatingLyricsPlayback.PLAYING, song)
        assertTrue(current.isHidden)
        assertFalse(current.withPlayback(FloatingLyricsPlayback.PLAYING, song.copy(mediaId = "two")).isHidden)
    }

    @Test
    fun resumePolicyRequiresActualResumeOfTheSameMediaSession() {
        val hidden = FloatingLyricsSession().withPlayback(FloatingLyricsPlayback.PLAYING, song, "session")
            .hide(FloatingLyricsRecovery.ON_RESUME)
        val continuousPlayback = hidden.withPlayback(FloatingLyricsPlayback.PLAYING, song.copy(mediaId = "two"), "session")
        assertTrue(continuousPlayback.isHidden)

        val paused = hidden.withPlayback(FloatingLyricsPlayback.PAUSED, song, "session")
        val buffering = paused.withPlayback(FloatingLyricsPlayback.PLAYING, song, "session", isActuallyPlaying = false)
        assertTrue(buffering.isHidden)
        assertFalse(buffering.withPlayback(FloatingLyricsPlayback.PLAYING, song, "session").isHidden)
        assertTrue(paused.withPlayback(FloatingLyricsPlayback.PLAYING, song, "other").isHidden)
        assertTrue(paused.endMediaSession("session")
            .withPlayback(FloatingLyricsPlayback.PLAYING, song, "session").isHidden)
    }

    @Test
    fun hidingAnAlreadyPausedWindowRestoresOnSameSessionResume() {
        val hidden = FloatingLyricsSession().withPlayback(FloatingLyricsPlayback.PAUSED, song, "session")
            .hide(FloatingLyricsRecovery.ON_RESUME)
        val interrupted = hidden.withPlayback(FloatingLyricsPlayback.INACTIVE, null)
        assertFalse(interrupted.withPlayback(FloatingLyricsPlayback.PLAYING, song, "session").isHidden)
    }

    @Test
    fun metadataCanConfirmTrackChangeWhenThePlayerHasNoMediaId() {
        val original = song.copy(mediaId = "")
        val hidden = FloatingLyricsSession().withPlayback(FloatingLyricsPlayback.PLAYING, original)
            .copy(dismissal = FloatingLyricsDismissal.UNTIL_NEXT_TRACK)

        assertTrue(hidden.withPlayback(FloatingLyricsPlayback.PLAYING, original.copy(mediaId = "one")).isHidden)
        assertFalse(hidden.withPlayback(FloatingLyricsPlayback.PLAYING, original.copy(title = "Second song")).isHidden)
    }

    @Test
    fun manualDismissalSurvivesChangesOfTrackAndPlaybackSession() {
        val hidden = FloatingLyricsSession(dismissal = FloatingLyricsDismissal.UNTIL_MANUAL)
            .withPlayback(FloatingLyricsPlayback.PLAYING, song)
            .withPlayback(FloatingLyricsPlayback.INACTIVE, null)
            .withPlayback(FloatingLyricsPlayback.PLAYING, song.copy(mediaId = "two"))

        assertTrue(hidden.isHidden)
        assertFalse(hidden.shouldShow(true, true, true, false))
        assertTrue(hidden.copy(dismissal = FloatingLyricsDismissal.VISIBLE).shouldShow(true, true, true, false))
    }

    @Test
    fun pauseAndWindowAvailabilityFollowTheVisibilitySwitches() {
        val playing = FloatingLyricsSession().withPlayback(FloatingLyricsPlayback.PLAYING, song)
        val paused = playing.withPlayback(FloatingLyricsPlayback.PAUSED, song)

        assertFalse(paused.shouldShow(true, false, true, false))
        assertTrue(paused.shouldShow(true, true, true, false))
        assertFalse(paused.shouldShow(true, true, false, false))
        assertFalse(paused.shouldShow(true, true, true, true))
        assertFalse(paused.copy(dismissal = FloatingLyricsDismissal.UNTIL_NEXT_TRACK).shouldShow(true, true, true, false))
        assertFalse(paused.withPlayback(FloatingLyricsPlayback.INACTIVE, null).shouldShow(true, true, true, false))
        assertFalse(playing.withPlayback(FloatingLyricsPlayback.PAUSED, song, wasVisible = false)
            .shouldShow(true, true, true, false))
        assertFalse(FloatingLyricsSession().withPlayback(FloatingLyricsPlayback.PAUSED, song)
            .shouldShow(true, true, true, false))
    }
}
