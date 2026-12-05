package com.example.islandlyrics.runtime.media

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaControllerSelectionTest {
    @Test
    fun primarySelectionScorePrefersControllableSessionOnSameStateTie() {
        val auxScore = MediaControllerSelection.primarySelectionScore(
            whitelisted = true,
            state = PlaybackState.STATE_PLAYING,
            actions = 0L,
            flags = 0L,
        )
        val controllableScore = MediaControllerSelection.primarySelectionScore(
            whitelisted = true,
            state = PlaybackState.STATE_PLAYING,
            actions = PlaybackState.ACTION_PLAY_PAUSE,
            flags = 7L,
        )
        assertTrue(controllableScore > auxScore)

        val bufferingScore = MediaControllerSelection.primarySelectionScore(
            whitelisted = true,
            state = PlaybackState.STATE_BUFFERING,
            actions = PlaybackState.ACTION_PLAY_PAUSE,
            flags = 7L,
        )
        assertTrue(auxScore > bufferingScore)
    }

    @Test
    fun primarySelectionScorePrioritizesWhitelistedActiveSessionsFirst() {
        val whitelistedPlaying = MediaControllerSelection.primarySelectionScore(
            whitelisted = true,
            state = PlaybackState.STATE_PLAYING,
            actions = 0L,
            flags = 0L,
        )
        val whitelistedPaused = MediaControllerSelection.primarySelectionScore(
            whitelisted = true,
            state = PlaybackState.STATE_PAUSED,
            actions = PlaybackState.ACTION_PLAY,
            flags = 7L,
        )
        val nonWhitelistedPlaying = MediaControllerSelection.primarySelectionScore(
            whitelisted = false,
            state = PlaybackState.STATE_PLAYING,
            actions = PlaybackState.ACTION_PLAY_PAUSE,
            flags = 7L,
        )
        assertTrue(whitelistedPlaying > whitelistedPaused)
        assertTrue(whitelistedPaused > nonWhitelistedPlaying)
    }

    @Test
    fun visibilityBridgeRejectsBlankAndSelfPackages() {
        assertFalse(MediaSessionVisibilityBridge.shouldProbePackage(null, "com.franco.capsulyric"))
        assertFalse(MediaSessionVisibilityBridge.shouldProbePackage("   ", "com.franco.capsulyric"))
        assertFalse(MediaSessionVisibilityBridge.shouldProbePackage("com.franco.capsulyric", "com.franco.capsulyric"))
        assertTrue(MediaSessionVisibilityBridge.shouldProbePackage("com.apple.android.music", "com.franco.capsulyric"))
    }

    @Test
    fun visibilityBridgePrefersExportedPermissionlessMedia3Service() {
        val protectedMedia3 = MediaSessionVisibilityBridge.MediaServiceCandidate(
            action = "androidx.media3.session.MediaSessionService",
            packageName = "com.example.player",
            serviceName = "com.example.player.ProtectedService",
            exported = true,
            permission = "android.permission.MEDIA_CONTENT_CONTROL",
        )
        val nonExportedMedia3 = MediaSessionVisibilityBridge.MediaServiceCandidate(
            action = "androidx.media3.session.MediaSessionService",
            packageName = "com.example.player",
            serviceName = "com.example.player.PrivateService",
            exported = false,
            permission = null,
        )
        val browserService = MediaSessionVisibilityBridge.MediaServiceCandidate(
            action = "android.media.browse.MediaBrowserService",
            packageName = "com.example.player",
            serviceName = "com.example.player.BrowserService",
            exported = true,
            permission = null,
        )
        val media3Service = MediaSessionVisibilityBridge.MediaServiceCandidate(
            action = "androidx.media3.session.MediaSessionService",
            packageName = "com.example.player",
            serviceName = "com.example.player.Media3Service",
            exported = true,
            permission = null,
        )

        assertNull(
            MediaSessionVisibilityBridge.selectBindableCandidate(listOf(protectedMedia3, nonExportedMedia3))
        )
        assertEquals(
            browserService,
            MediaSessionVisibilityBridge.selectBindableCandidate(listOf(protectedMedia3, browserService))
        )
        assertEquals(
            media3Service,
            MediaSessionVisibilityBridge.selectBindableCandidate(
                listOf(protectedMedia3, nonExportedMedia3, browserService, media3Service)
            )
        )
    }
}
