/*
 *
 *  * Copyright (c) 2026 FrancoGiudans
 *  *
 *  * This file is part of Capsulyric.
 *  *
 *  * Capsulyric is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * Capsulyric is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 *
 *
 */

package com.example.islandlyrics.feature.oobe

import com.example.islandlyrics.R
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.lyrics.state.LyricRepository.LyricResolveState
import com.example.islandlyrics.rules.FieldOrder
import com.example.islandlyrics.rules.ParserRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OobeWizardStateTest {

    @Test
    fun readyDemo_inactiveSession_promptsPlaybackEvenWhenLyricsWereReceived() {
        assertEquals(
            R.string.oobe_ready_live_resume_hint,
            readyDemoLyricPlaceholder(isPlaying = false, lyric = null, resolveState = LyricResolveState.PENDING),
        )
        assertEquals(
            R.string.oobe_ready_live_resume_hint,
            readyDemoLyricPlaceholder(isPlaying = false, lyric = "Last line", resolveState = LyricResolveState.FOUND),
        )
    }

    @Test
    fun readyDemo_playing_distinguishesWaitingForLyricsWaitingForLineAndNoResult() {
        assertEquals(
            R.string.main_waiting_for_lyrics,
            readyDemoLyricPlaceholder(isPlaying = true, lyric = null, resolveState = LyricResolveState.PENDING),
        )
        assertEquals(
            R.string.oobe_ready_live_waiting_lyric,
            readyDemoLyricPlaceholder(isPlaying = true, lyric = " ", resolveState = LyricResolveState.FOUND),
        )
        assertEquals(
            R.string.main_lyrics_not_found,
            readyDemoLyricPlaceholder(isPlaying = true, lyric = null, resolveState = LyricResolveState.NOT_FOUND),
        )
        assertNull(readyDemoLyricPlaceholder(isPlaying = true, lyric = "Live line", resolveState = LyricResolveState.FOUND))
    }

    @Test
    fun navigation_standardFlow_traversesAllSixSteps() {
        assertEquals(OobeStep.FEATURES, nextOobeStep(OobeStep.WELCOME, restoredFromBackup = false))
        assertEquals(OobeStep.PERMISSIONS, nextOobeStep(OobeStep.FEATURES, restoredFromBackup = false))
        assertEquals(OobeStep.PLAYERS, nextOobeStep(OobeStep.PERMISSIONS, restoredFromBackup = false))
        assertEquals(OobeStep.PERSONALIZATION, nextOobeStep(OobeStep.PLAYERS, restoredFromBackup = false))
        assertEquals(OobeStep.READY, nextOobeStep(OobeStep.PERSONALIZATION, restoredFromBackup = false))
        assertNull(nextOobeStep(OobeStep.READY, restoredFromBackup = false))

        assertNull(previousOobeStep(OobeStep.WELCOME, restoredFromBackup = false))
        assertEquals(OobeStep.WELCOME, previousOobeStep(OobeStep.FEATURES, restoredFromBackup = false))
        assertEquals(OobeStep.FEATURES, previousOobeStep(OobeStep.PERMISSIONS, restoredFromBackup = false))
        assertEquals(OobeStep.PERMISSIONS, previousOobeStep(OobeStep.PLAYERS, restoredFromBackup = false))
        assertEquals(OobeStep.PLAYERS, previousOobeStep(OobeStep.PERSONALIZATION, restoredFromBackup = false))
        assertEquals(OobeStep.PERSONALIZATION, previousOobeStep(OobeStep.READY, restoredFromBackup = false))
    }

    @Test
    fun navigation_restoredBackupFlow_skipsPlayersAndPersonalization() {
        assertEquals(OobeStep.READY, nextOobeStep(OobeStep.PERMISSIONS, restoredFromBackup = true))
        assertEquals(OobeStep.WELCOME, previousOobeStep(OobeStep.PERMISSIONS, restoredFromBackup = true))
        assertEquals(OobeStep.PERMISSIONS, previousOobeStep(OobeStep.READY, restoredFromBackup = true))
    }

    @Test
    fun buildInitialPlayerDraft_defaultsToManualSelectionAndOnlinePreset() {
        val candidates = listOf(
            OobePlayerCandidate(
                packageName = "com.tencent.qqmusic",
                displayName = "QQ Music",
                installed = true,
                knownSpec = KNOWN_MUSIC_PLAYERS.first { it.packageName == "com.tencent.qqmusic" }
            ),
            OobePlayerCandidate(
                packageName = "com.spotify.music",
                displayName = "Spotify",
                installed = false,
                knownSpec = KNOWN_MUSIC_PLAYERS.first { it.packageName == "com.spotify.music" }
            ),
        )
        val existingRules = listOf(
            ParserRule(packageName = "com.tencent.qqmusic", enabled = true, usesCarProtocol = true),
            ParserRule(packageName = "com.spotify.music", enabled = true, usesCarProtocol = false),
        )

        val onlineDraft = buildInitialPlayerDraft(candidates, existingRules, offlineModeEnabled = false)
        assertTrue(onlineDraft.selectedPackages.isEmpty())
        assertEquals(OobeLyricSourcePreset.ONLINE, onlineDraft.preset)

        val offlineDraft = buildInitialPlayerDraft(candidates, existingRules, offlineModeEnabled = true)
        assertTrue(offlineDraft.selectedPackages.isEmpty())
        assertEquals(OobeLyricSourcePreset.CAR_BLUETOOTH, offlineDraft.preset)
    }

    @Test
    fun buildRulesFromWizard_onlinePreset_disablesCarProtocolAndEnablesOnlineLyrics() {
        val qqPkg = "com.tencent.qqmusic"
        val customPkg = "com.custom.player"
        val existingRules = listOf(
            ParserRule(packageName = qqPkg, customName = "QQ Music", enabled = true, usesCarProtocol = true),
            ParserRule(packageName = "com.untouched.player", customName = "Untouched", enabled = true, useLocalLyrics = true),
        )
        val candidates = listOf(
            OobePlayerCandidate(
                packageName = qqPkg,
                displayName = "QQ Music",
                installed = true,
                knownSpec = KNOWN_MUSIC_PLAYERS.first { it.packageName == qqPkg }
            ),
            OobePlayerCandidate(
                packageName = customPkg,
                displayName = "My Player",
                installed = true,
                knownSpec = null
            ),
        )
        val draft = OobePlayerDraftConfig(
            selectedPackages = setOf(qqPkg, customPkg),
            preset = OobeLyricSourcePreset.ONLINE,
            receiveOnlineTranslation = true,
            receiveOnlineRomanization = true,
            useLocalLyrics = true,
        )

        val result = buildRulesFromWizard(existingRules, candidates, draft, offlineModeEnabled = false)
        val qqRule = result.firstOrNull { it.packageName == qqPkg }
        val customRule = result.firstOrNull { it.packageName == customPkg }
        val untouchedRule = result.firstOrNull { it.packageName == "com.untouched.player" }

        assertNotNull(qqRule)
        assertTrue(qqRule!!.enabled)
        assertTrue(qqRule.useOnlineLyrics)
        assertTrue(qqRule.useSmartOnlineLyricSelection)
        assertFalse(qqRule.usesCarProtocol)
        assertTrue(qqRule.receiveOnlineTranslation)
        assertTrue(qqRule.receiveOnlineRomanization)
        assertTrue(qqRule.useLocalLyrics)
        assertEquals(OnlineLyricProvider.QQMusic.id, qqRule.onlineLyricProviderOrder.first())

        assertNotNull(customRule)
        assertEquals("My Player", customRule!!.customName)
        assertTrue(customRule.useOnlineLyrics)
        assertFalse(customRule.usesCarProtocol)

        assertNotNull(untouchedRule)
        assertEquals("Untouched", untouchedRule!!.customName)
        assertTrue(untouchedRule.useLocalLyrics)
    }

    @Test
    fun buildRulesFromWizard_carBluetoothAndPluginAndOfflineFallback() {
        val neteasePkg = "com.netease.cloudmusic"
        val applePkg = "com.apple.android.music"
        val candidates = listOf(
            OobePlayerCandidate(
                packageName = neteasePkg,
                displayName = "NetEase",
                installed = true,
                knownSpec = KNOWN_MUSIC_PLAYERS.first { it.packageName == neteasePkg }
            ),
            OobePlayerCandidate(
                packageName = applePkg,
                displayName = "Apple Music",
                installed = true,
                knownSpec = KNOWN_MUSIC_PLAYERS.first { it.packageName == applePkg }
            ),
        )

        val carDraft = OobePlayerDraftConfig(
            selectedPackages = setOf(neteasePkg, applePkg),
            preset = OobeLyricSourcePreset.CAR_BLUETOOTH,
            perPackagePreset = mapOf(applePkg to OobeLyricSourcePreset.PLUGIN_API),
        )
        val carResult = buildRulesFromWizard(emptyList(), candidates, carDraft, offlineModeEnabled = false)

        val neteaseRule = carResult.first { it.packageName == neteasePkg }
        assertTrue(neteaseRule.usesCarProtocol)
        assertFalse(neteaseRule.useOnlineLyrics)
        assertEquals(" - ", neteaseRule.separatorPattern)
        assertEquals(FieldOrder.TITLE_ARTIST, neteaseRule.fieldOrder)

        val appleRule = carResult.first { it.packageName == applePkg }
        assertFalse(appleRule.usesCarProtocol)
        assertFalse(appleRule.useOnlineLyrics)
        assertTrue(appleRule.useSuperLyricApi)
        assertTrue(appleRule.useLyriconApi)

        val offlineDraft = OobePlayerDraftConfig(
            selectedPackages = setOf(neteasePkg),
            preset = OobeLyricSourcePreset.ONLINE,
        )
        val offlineResult = buildRulesFromWizard(emptyList(), candidates, offlineDraft, offlineModeEnabled = true)
        val offlineNetease = offlineResult.first { it.packageName == neteasePkg }
        assertFalse(offlineNetease.useOnlineLyrics)
        assertTrue(offlineNetease.usesCarProtocol)
    }
}
