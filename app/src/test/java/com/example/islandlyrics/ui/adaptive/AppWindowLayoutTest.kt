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

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.customsettings.CustomSettingsTab
import com.example.islandlyrics.feature.main.AppPage
import com.example.islandlyrics.feature.main.MainNavigationViewModel
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackStart
import com.example.islandlyrics.feature.main.pageBackAction
import com.example.islandlyrics.feature.navigation.TopLevelDestination
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppWindowLayoutTest {

    private val permissions = SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES)
    private val listening = SettingsSearchAction.Navigate(SettingsNavigationTarget.LAST_FM)

    @Test
    fun sharedBackAfterLeavingHomePopsSettingsDetailsOneAtATime() {
        val nav = MainNavigationViewModel()
        nav.activateTab(TopLevelDestination.HOME)
        // Match the structural equality policy used by rememberUpdatedState in PageStackHost.
        val back = mutableStateOf(nav.pageBackAction(singlePaneSettings = false))
        val settings = TopLevelDestination.SETTINGS
        val parent = AppPage.CustomSettings("key_theme_dark_mode")
        nav.openFromTab(settings, parent, useMasterDetail = false)
        back.value = nav.pageBackAction(singlePaneSettings = true)
        nav.openFromTab(settings, AppPage.FullscreenPlayback(), useMasterDetail = false)

        back.value()
        assertEquals(listOf(parent), nav.visiblePages(true))
        back.value()
        assertTrue(nav.visiblePages(true).isEmpty())
        assertNull(nav.selectedSettingsDetail)
    }

    @Test
    fun sharedBackAfterExpandingToTwoPanesPreservesTheSettingsDetail() {
        val nav = MainNavigationViewModel()
        val detail = AppPage.DesktopLyrics()
        nav.selectSettingsDetail(detail)
        val back = mutableStateOf(nav.pageBackAction(singlePaneSettings = true))
        back.value = nav.pageBackAction(singlePaneSettings = false)
        nav.openFromTab(TopLevelDestination.SETTINGS, AppPage.Faq, useMasterDetail = true)
        back.value()
        assertTrue(nav.visiblePages(false).isEmpty())
        // A late full-page callback must not remove an underlying two-pane detail.
        back.value()
        assertSame(detail, nav.selectedSettingsDetail)

        back.value = nav.pageBackAction(singlePaneSettings = true)
        back.value()
        assertNull(nav.selectedSettingsDetail)
    }

    @Test
    fun reopeningListeningFromSettingsAfterHomeAlwaysDismissesTheDetail() {
        val nav = MainNavigationViewModel()
        val back = mutableStateOf(nav.pageBackAction(singlePaneSettings = false))
        repeat(2) {
            nav.activateTab(TopLevelDestination.HOME)
            back.value = nav.pageBackAction(singlePaneSettings = false)
            nav.openFromTab(TopLevelDestination.SETTINGS, AppPage.LastFm(), useMasterDetail = false)
            back.value = nav.pageBackAction(singlePaneSettings = true)
            assertEquals(listOf(AppPage.LastFm()), nav.visiblePages(true))
            back.value()
            assertTrue(nav.visiblePages(true).isEmpty())
            assertNull(nav.selectedSettingsDetail)
        }
    }

    @Test
    fun resizingOnTheSameTabPreservesThePathAndBackOrder() {
        val nav = MainNavigationViewModel()
        nav.activateTab(TopLevelDestination.SETTINGS)
        val parent = AppPage.LastFm(targetItemKey = "account")
        nav.selectSettingsDetail(parent)
        nav.navigateSettingsDetail(permissions)
        nav.navigateSettingsDetail(permissions)
        repeat(2) {
            assertTrue(nav.visiblePages(singlePaneSettings = false).isEmpty())
            nav.activateTab(TopLevelDestination.SETTINGS)
            assertEquals(listOf(parent, AppPage.ParserRules), nav.visiblePages(singlePaneSettings = true))
        }
        nav.popPage(singlePaneSettings = true)
        assertSame(parent, nav.activeSettingsDetail)
        assertFalse(nav.hasSettingsParent)
        nav.popPage(singlePaneSettings = true)
        assertNull(nav.selectedSettingsDetail)
        assertTrue(nav.visiblePages(singlePaneSettings = true).isEmpty())
    }

    @Test
    fun changingTabsClearsBothVisibleAndHiddenDetailsBeforeReturningInAnotherLayout() {
        for (singlePane in listOf(true, false)) {
            val nav = MainNavigationViewModel()
            nav.activateTab(TopLevelDestination.SETTINGS)
            nav.selectSettingsDetail(AppPage.LastFm())
            nav.navigateSettingsDetail(permissions)
            nav.permissionsEditor.open(ParserRule("player"), isNewRule = false)
            assertEquals(singlePane, nav.visiblePages(singlePane).isNotEmpty())
            nav.activateTab(TopLevelDestination.HOME)
            assertNull(nav.permissionsEditor.entry)
            assertFalse(nav.permissionsEditor.visible)
            nav.pushPage(AppPage.CustomSettings(), singlePaneSettings = false)
            nav.activateTab(TopLevelDestination.SETTINGS)
            assertNull(nav.selectedSettingsDetail)
            assertFalse(nav.hasSettingsParent)
            assertTrue(nav.activeSettingsDetail is AppPage.CapsuleNotification)
            assertTrue(nav.visiblePages(!singlePane).isEmpty())
            assertTrue(nav.visiblePages(singlePane).isEmpty())
        }
    }

    @Test
    fun openingAnIncomingTabBeforeThePagerSettlesKeepsItsOwnNavigation() {
        val nav = MainNavigationViewModel()
        val settings = TopLevelDestination.SETTINGS
        val rules = TopLevelDestination.PARSER_RULES
        nav.activateTab(TopLevelDestination.HOME)
        nav.openFromTab(settings, AppPage.About, useMasterDetail = false)
        nav.activateTab(settings)
        assertEquals(listOf(AppPage.About), nav.visiblePages(true))
        assertTrue(nav.visiblePages(false).isEmpty())
        assertSame(AppPage.About, nav.selectedSettingsDetail)

        nav.selectParserRule("player")
        nav.activateTab(rules)
        assertNull(nav.selectedSettingsDetail)
        assertEquals("player", nav.selectedParserRuleKey)

        nav.selectSettingsDetail(AppPage.LastFm())
        nav.activateTab(settings)
        assertNull(nav.selectedParserRuleKey)
        assertEquals(AppPage.LastFm(), nav.activeSettingsDetail)

        val editor = AppPage.ParserRuleEditor("player", "Player")
        nav.openFromTab(rules, editor, useMasterDetail = false)
        nav.activateTab(rules)
        assertNull(nav.selectedSettingsDetail)
        assertEquals(listOf(editor), nav.visiblePages(false))
    }

    @Test
    fun relatedLinksPopToTheExistingParentInBothLayouts() {
        val nav = MainNavigationViewModel()
        val parent = AppPage.LastFm(targetItemKey = "local")
        nav.pushPage(parent, singlePaneSettings = true)
        repeat(3) {
            nav.navigatePage(permissions, singlePaneSettings = true)
            assertSame(AppPage.ParserRules, nav.activeSettingsDetail)
            nav.navigateSettingsDetail(listening)
            assertSame(parent, nav.activeSettingsDetail)
            nav.navigateSettingsDetail(permissions)
            nav.navigatePage(listening, singlePaneSettings = true)
            assertEquals(listOf(parent), nav.visiblePages(singlePaneSettings = true))
        }
        nav.selectSettingsDetail(AppPage.Lab())
        nav.navigateSettingsDetail(listening)
        nav.navigateSettingsDetail(permissions)
        nav.navigateSettingsDetail(listening)
        assertEquals(listOf(AppPage.Lab(), AppPage.LastFm()), nav.visiblePages(singlePaneSettings = true))
        nav.popSettingsDetail()
        assertEquals(AppPage.Lab(), nav.activeSettingsDetail)
    }

    @Test
    fun relatedLinksReuseHighlightedParentsWithoutLosingExplicitDestinations() {
        val nav = MainNavigationViewModel()
        for ((parent, link) in listOf(
            AppPage.CustomSettings("item") to AppPage.CustomSettings(),
            AppPage.CapsuleNotification(CustomSettingsTab.NOTIFICATION, "item") to
                AppPage.CapsuleNotification(CustomSettingsTab.NOTIFICATION),
            AppPage.DesktopLyrics("item") to AppPage.DesktopLyrics(),
            AppPage.FullscreenPlayback("item") to AppPage.FullscreenPlayback(),
            AppPage.LastFm("item") to AppPage.LastFm(),
            AppPage.Lab("item") to AppPage.Lab(),
        )) {
            nav.selectSettingsDetail(parent)
            nav.pushSettingsDetail(AppPage.Faq)
            nav.pushSettingsDetail(link)
            assertSame(parent, nav.activeSettingsDetail)
            assertFalse(nav.hasSettingsParent)
        }
        val notification = AppPage.CapsuleNotification(CustomSettingsTab.NOTIFICATION, "item")
        val capsule = AppPage.CapsuleNotification(CustomSettingsTab.CAPSULE)
        nav.selectSettingsDetail(notification)
        nav.pushSettingsDetail(capsule)
        assertEquals(listOf(notification, capsule), nav.visiblePages(true))
        val first = AppPage.DesktopLyrics("first")
        val second = AppPage.DesktopLyrics("second")
        nav.selectSettingsDetail(first)
        nav.pushSettingsDetail(second)
        assertEquals(listOf(first, second), nav.visiblePages(true))
    }

    @Test
    fun onlyAnExplicitCapsuleVisitIsPartOfSinglePaneHistory() {
        val nav = MainNavigationViewModel()
        assertTrue(nav.visiblePages(singlePaneSettings = true).isEmpty())
        val link = SettingsSearchAction.Navigate(SettingsNavigationTarget.APP_UI)
        nav.navigateSettingsDetail(link)
        assertEquals(listOf(AppPage.CustomSettings()), nav.visiblePages(singlePaneSettings = true))
        nav.popPage(singlePaneSettings = true)
        assertTrue(nav.visiblePages(singlePaneSettings = true).isEmpty())
        nav.selectSettingsDetail(AppPage.CapsuleNotification())
        nav.navigateSettingsDetail(link)
        assertEquals(listOf(AppPage.CapsuleNotification(), AppPage.CustomSettings()), nav.visiblePages(true))
        nav.clearPages()
        assertTrue(nav.visiblePages(singlePaneSettings = true).isEmpty())
    }

    @Test
    fun permissionsOwnTheInlineEditorAndItsDraftUntilThePageIsPopped() {
        val nav = MainNavigationViewModel()
        nav.navigatePage(listening, singlePaneSettings = true)
        nav.navigatePage(permissions, singlePaneSettings = true)
        val page = AppPage.ParserRules
        assertSame(page, nav.visiblePages(true).last())
        val editor = nav.permissionsEditor
        editor.open(ParserRule("player", customName = "Player"), isNewRule = false)
        val original = checkNotNull(editor.entry)
        original.draft.value = original.draft.value.copy(customName = "Unfinished")
        assertTrue(nav.visiblePages(singlePaneSettings = false).isEmpty())
        assertSame(page, nav.activeSettingsDetail)
        val restored = nav.permissionsEditor
        assertTrue(restored.visible)
        assertEquals("Unfinished", restored.entry?.draft?.value?.customName)
        assertSame(page, nav.visiblePages(true).last())
        assertEquals(2, nav.visiblePages(true).size)

        restored.close()
        restored.open(ParserRule(""), isNewRule = false, isTemplate = true)
        assertFalse(restored.finishClose(original))
        assertTrue(restored.entry?.isTemplate == true)
        restored.close()
        assertFalse(restored.visible)
        assertTrue(restored.finishClose(restored.entry))
        assertNull(restored.entry)
        assertSame(page, nav.activeSettingsDetail)
        editor.open(ParserRule("player"), isNewRule = false)
        nav.popSettingsDetail()
        assertEquals(AppPage.LastFm(), nav.activeSettingsDetail)
        nav.navigateSettingsDetail(permissions)
        assertFalse(nav.permissionsEditor.visible)
        assertNull(nav.permissionsEditor.entry)
    }

    @Test
    fun fullPageRuleDraftSurvivesFaqAndResizeButNotPopOrTabChange() {
        val nav = MainNavigationViewModel()
        nav.activateTab(TopLevelDestination.PARSER_RULES)
        val page = AppPage.ParserRuleEditor("player", "Player")
        val rule = ParserRule("player")
        nav.pushPage(page, singlePaneSettings = false)
        val draft = nav.editorDraft(page, rule)
        draft.value = draft.value.copy(customName = "Unfinished")
        nav.pushPage(AppPage.Faq, singlePaneSettings = false)
        nav.popPage(singlePaneSettings = false)
        assertSame(draft, nav.editorDraft(page, rule))
        assertEquals("Unfinished", nav.editorDraft(page, rule).value.customName)
        nav.popPage(singlePaneSettings = false)
        nav.pushPage(page, singlePaneSettings = false)
        val reopened = nav.editorDraft(page, rule)
        assertNotSame(draft, reopened)
        nav.selectParserRule("player")
        nav.activateTab(TopLevelDestination.HOME)
        assertNull(nav.selectedParserRuleKey)
        nav.activateTab(TopLevelDestination.PARSER_RULES)
        nav.pushPage(page, singlePaneSettings = false)
        assertNotSame(reopened, nav.editorDraft(page, rule))
    }

    @Test
    fun fullScreenLyricsStayOnTopUntilClosedInEitherLayout() {
        val track = LyricRepository.MediaInfo("Song", "Artist", "player", 120_000)
        val lyrics = AppPage.LyricsPlayback(null, LyricsPlaybackStart(track, emptyList()))
        for (singlePane in listOf(true, false)) {
            val nav = MainNavigationViewModel()
            nav.selectSettingsDetail(AppPage.LastFm())
            nav.navigateSettingsDetail(permissions)
            val path = nav.visiblePages(singlePaneSettings = true)
            nav.pushPage(lyrics, singlePaneSettings = singlePane)
            assertEquals(path + lyrics, nav.visiblePages(singlePaneSettings = true))
            assertEquals(listOf(lyrics), nav.visiblePages(singlePaneSettings = false))
            nav.popPage(singlePaneSettings = !singlePane)
            assertSame(path.last(), nav.activeSettingsDetail)
            assertEquals(path, nav.visiblePages(singlePaneSettings = true))
            assertTrue(nav.visiblePages(singlePaneSettings = false).isEmpty())
        }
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

    @Test
    fun relatedLinksDeduplicateDefaultCapsuleImplicitPreviewAndNonSettingsStack() {
        val nav = MainNavigationViewModel()
        // CapsuleNotification(null) matches CapsuleNotification(CAPSULE)
        nav.selectSettingsDetail(AppPage.CapsuleNotification())
        nav.pushSettingsDetail(AppPage.CustomSettings())
        nav.pushSettingsDetail(AppPage.CapsuleNotification(CustomSettingsTab.CAPSULE))
        assertFalse(nav.hasSettingsParent)
        assertEquals(AppPage.CapsuleNotification(), nav.activeSettingsDetail)

        // Two-pane implicit Capsule preview -> App UI -> Capsule returns to implicit root without cycling
        nav.clearPages()
        nav.pushSettingsDetail(AppPage.CustomSettings())
        assertEquals(listOf(AppPage.CustomSettings()), nav.visiblePages(singlePaneSettings = true))
        nav.pushSettingsDetail(AppPage.CapsuleNotification(CustomSettingsTab.CAPSULE))
        assertFalse(nav.hasSettingsParent)
        assertEquals(AppPage.CapsuleNotification(), nav.activeSettingsDetail)

        // Single-pane after resize from implicit two-pane detail still pushes Capsule instead of popping to list
        nav.clearPages()
        nav.pushSettingsDetail(AppPage.CustomSettings())
        nav.pushPage(AppPage.CapsuleNotification(CustomSettingsTab.CAPSULE), singlePaneSettings = true)
        assertEquals(
            listOf(AppPage.CustomSettings(), AppPage.CapsuleNotification(CustomSettingsTab.CAPSULE)),
            nav.visiblePages(singlePaneSettings = true)
        )

        // Non-settings tab related links deduplicate inside pageStack
        nav.clearPages()
        nav.activateTab(TopLevelDestination.HOME)
        nav.pushPage(AppPage.CustomSettings(), singlePaneSettings = false)
        nav.pushPage(AppPage.DesktopLyrics(), singlePaneSettings = false)
        nav.pushPage(AppPage.CustomSettings(), singlePaneSettings = false)
        assertEquals(listOf(AppPage.CustomSettings()), nav.visiblePages(singlePaneSettings = false))
    }

    @Test
    fun twoPaneParserRuleDraftSurvivesRuleRefreshAndClearsOnSwitchOrSave() {
        val nav = MainNavigationViewModel()
        nav.selectParserRule("player.a")
        val initial = ParserRule("player.a", customName = "Original")
        val draft = nav.parserRuleDraft("player.a", initial)
        draft.value = draft.value.copy(customName = "Edited")

        // Re-reading with a refreshed rule (e.g. after toggling a source switch) keeps the draft
        val refreshed = initial.copy(useOnlineLyrics = true)
        assertSame(draft, nav.parserRuleDraft("player.a", refreshed))
        assertEquals("Edited", nav.parserRuleDraft("player.a", refreshed).value.customName)

        // Selecting another rule or clearing removes the old draft
        nav.selectParserRule("player.b")
        val reopened = nav.parserRuleDraft("player.a", refreshed)
        assertNotSame(draft, reopened)
        assertEquals("Original", reopened.value.customName)
        nav.clearParserRuleDraft("player.a")
        assertNotSame(reopened, nav.parserRuleDraft("player.a", refreshed))
    }
}
