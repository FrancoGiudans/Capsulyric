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

package com.example.islandlyrics.ui.adaptive

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.main.AppPage
import com.example.islandlyrics.feature.main.MainNavigationViewModel
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackStart
import com.example.islandlyrics.lyrics.state.LyricRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppWindowLayoutTest {

    @Test
    fun playerPermissionsRetainTheListeningParentAcrossLayoutChangesAndBack() {
        val nav = MainNavigationViewModel()
        val listening = AppPage.LastFm(targetItemKey = "account")
        nav.adaptSettingsLayout(inSettings = true, twoPane = true)
        nav.selectedSettingsDetail = listening
        val permissions = SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES)
        nav.navigateSettingsDetail(permissions)
        nav.navigateSettingsDetail(permissions)

        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        assertEquals(listOf(listening, AppPage.ParserRules), nav.pageStack.toList())
        assertNull(nav.selectedSettingsDetail)
        assertTrue(nav.settingsDetailSubStack.isEmpty())
        nav.adaptSettingsLayout(inSettings = true, twoPane = true)
        assertTrue(nav.pageStack.isEmpty())
        assertEquals(listening, nav.selectedSettingsDetail)
        assertEquals(listOf(AppPage.ParserRules), nav.settingsDetailSubStack.toList())

        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        nav.pageStack.removeAt(nav.pageStack.lastIndex)
        nav.adaptSettingsLayout(inSettings = true, twoPane = true)
        assertEquals(listening, nav.activeSettingsDetail)
        assertTrue(nav.settingsDetailSubStack.isEmpty())
        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        nav.pageStack.removeAt(nav.pageStack.lastIndex)
        nav.adaptSettingsLayout(inSettings = true, twoPane = true)
        assertNull(nav.selectedSettingsDetail)
        assertTrue(nav.settingsDetailSubStack.isEmpty())
        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        assertTrue(nav.pageStack.isEmpty())
    }

    @Test
    fun singlePaneRuleEditorKeepsItsArgumentsAndBackOrder() {
        val nav = MainNavigationViewModel()
        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        val editor = AppPage.ParserRuleEditor("player", "Player")
        nav.pageStack.addAll(listOf(AppPage.LastFm(), AppPage.ParserRules, editor))
        nav.adaptSettingsLayout(inSettings = true, twoPane = true)
        assertEquals(editor, nav.activeSettingsDetail)
        nav.settingsDetailSubStack.removeAt(nav.settingsDetailSubStack.lastIndex)
        assertEquals(AppPage.ParserRules, nav.activeSettingsDetail)
        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        assertEquals(listOf(AppPage.LastFm(), AppPage.ParserRules), nav.pageStack.toList())
    }

    @Test
    fun layoutChangesLeaveOtherTabsAndFullScreenPlaybackAlone() {
        val nav = MainNavigationViewModel()
        val editor = AppPage.ParserRuleEditor("player", null)
        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        nav.pageStack.add(editor)
        nav.adaptSettingsLayout(inSettings = false, twoPane = true)
        assertEquals(listOf(editor), nav.pageStack.toList())
        assertNull(nav.selectedSettingsDetail)
        nav.pageStack.clear()

        nav.adaptSettingsLayout(inSettings = true, twoPane = true)
        nav.pushSettingsDetail(AppPage.Faq)
        val track = LyricRepository.MediaInfo("Song", "Artist", "player", 120_000)
        val lyrics = AppPage.LyricsPlayback(null, LyricsPlaybackStart(track, emptyList()))
        nav.pageStack.add(lyrics)
        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        assertEquals(listOf(lyrics), nav.pageStack.toList())
        assertEquals(AppPage.Faq, nav.activeSettingsDetail)
        nav.pageStack.clear()
        nav.adaptSettingsLayout(inSettings = true, twoPane = false)
        assertEquals(listOf(AppPage.CapsuleNotification(), AppPage.Faq), nav.pageStack.toList())
    }

    @Test
    fun phonePortrait_isCompactPortrait() {
        val info = classifyAppWindowLayout(widthDp = 412.dp, heightDp = 915.dp)

        assertEquals(WindowSizeTier.CompactPortrait, info.tier)
        assertFalse(info.isLandscape)
        assertFalse(info.useNavigationRail)
        assertFalse(info.useCompactTopBar)
        assertFalse(info.useMasterDetail)
        assertFalse(info.useTwoPanePreview)
        assertEquals(Dp.Unspecified, info.maxReadableWidth)
    }

    @Test
    fun phoneLandscape_isCompactLandscapeEvenWhenWidthExceeds840Dp() {
        val cases = listOf(
            915.dp to 412.dp,
            780.dp to 360.dp,
            640.dp to 360.dp,
        )

        cases.forEach { (width, height) ->
            val info = classifyAppWindowLayout(widthDp = width, heightDp = height)
            assertEquals(WindowSizeTier.CompactLandscape, info.tier)
            assertTrue(info.isLandscape)
            assertTrue(info.isShortHeight)
            assertTrue(info.useNavigationRail)
            assertTrue(info.useCompactTopBar)
            assertFalse(info.useMasterDetail)
            assertTrue(info.useTwoPanePreview)
        }
    }

    @Test
    fun foldableUnfolded_isMedium() {
        val info = classifyAppWindowLayout(widthDp = 700.dp, heightDp = 840.dp)

        assertEquals(WindowSizeTier.Medium, info.tier)
        assertFalse(info.isLandscape)
        assertTrue(info.useNavigationRail)
        assertFalse(info.useCompactTopBar)
        assertFalse(info.useMasterDetail)
        assertFalse(info.useTwoPanePreview)
        assertTrue(info.showNavigationRailToggle)
        assertFalse(info.expandNavigationRailByDefault)
        assertEquals(680.dp, info.maxReadableWidth)
    }

    @Test
    fun foldableSquare720Dp_enablesTwoPanePreviewWithoutMasterDetail() {
        val info = classifyAppWindowLayout(widthDp = 720.dp, heightDp = 760.dp)

        assertEquals(WindowSizeTier.Medium, info.tier)
        assertTrue(info.useTwoPanePreview)
        assertFalse(info.useMasterDetail)
    }

    @Test
    fun tabletLandscape_isExpanded() {
        val cases = listOf(
            1024.dp to 640.dp,
            840.dp to 540.dp,
        )

        cases.forEach { (width, height) ->
            val info = classifyAppWindowLayout(widthDp = width, heightDp = height)
            assertEquals(WindowSizeTier.Expanded, info.tier)
            assertTrue(info.useNavigationRail)
            assertFalse(info.useCompactTopBar)
            assertTrue(info.useMasterDetail)
            assertTrue(info.useTwoPanePreview)
            assertTrue(info.showNavigationRailToggle)
            assertFalse(info.expandNavigationRailByDefault)
        }
    }

    @Test
    fun largeTabletOrDesktop_isExtraLargeWithExpandedRail() {
        val info = classifyAppWindowLayout(widthDp = 1280.dp, heightDp = 800.dp)

        assertEquals(WindowSizeTier.ExtraLarge, info.tier)
        assertTrue(info.useNavigationRail)
        assertTrue(info.useMasterDetail)
        assertTrue(info.useTwoPanePreview)
        assertTrue(info.showNavigationRailToggle)
        assertTrue(info.expandNavigationRailByDefault)
        assertEquals(760.dp, info.maxReadableWidth)
    }

    @Test
    fun narrowSplitScreen_isCompactPortrait() {
        val info = classifyAppWindowLayout(widthDp = 450.dp, heightDp = 800.dp)

        assertEquals(WindowSizeTier.CompactPortrait, info.tier)
        assertFalse(info.useNavigationRail)
        assertFalse(info.useMasterDetail)
    }
}
