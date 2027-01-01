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

package com.example.islandlyrics.core.settings.search

import android.content.Context
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.customsettings.CustomSettingsTab
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackOledClockPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy

class SettingsSearchEngineTest {
    @Test
    fun listeningFootprintAndRulesFindTheExistingPageInBothThemes() {
        for (variant in SettingsUiVariant.entries) {
            for (query in listOf("收听足迹", "聆聽足跡", "Sync rules", "足あと")) {
                val match = SettingsSearchEngine.search(stringResolver = { "Other" }, query = query, variant = variant)
                    .first { it.item.id == "page_lastfm" }.item
                assertEquals(SettingsSearchAction.Navigate(SettingsNavigationTarget.LAST_FM), match.action)
            }
        }
    }

    @Test
    fun localHistorySearchTargetsTheDeviceCardInBothThemes() {
        for (variant in SettingsUiVariant.entries) {
            for (query in listOf("本机听歌记录", "本機聆聽紀錄", "offline listening history", "ローカル再生履歴")) {
                val item = SettingsSearchEngine.search(stringResolver = { "" }, query = query, variant = variant)
                    .first { it.item.id == "page_local_listening" }.item
                val action = item.action as SettingsSearchAction.Navigate
                assertEquals(SettingsNavigationTarget.LAST_FM, action.target)
                assertEquals(com.example.islandlyrics.feature.lastfm.LOCAL_LISTENING_SEARCH_TARGET, action.targetItemKey)
            }
        }
    }

    @Test
    fun testRegistryItemIntegrity_uniqueIdsAndValidResources() {
        val allItems = SettingsSearchRegistry.getAllItems()
        assertTrue("Settings registry should not be empty", allItems.isNotEmpty())

        val ids = mutableSetOf<String>()
        for (item in allItems) {
            assertFalse("Duplicate item id found: ${item.id}", ids.contains(item.id))
            ids.add(item.id)
            assertTrue("Title resource should be positive for ${item.id}", item.titleRes > 0)
            assertTrue("Breadcrumbs should not be empty for ${item.id}", item.breadcrumbResList.isNotEmpty())
        }
    }

    @Test
    fun testSearchEngine_emptyQueryReturnsEmpty() {
        val result = SettingsSearchEngine.search(
            stringResolver = { "mock_str" },
            query = ""
        )
        assertTrue(result.isEmpty())
        val whitespaceResult = SettingsSearchEngine.search(
            stringResolver = { "mock_str" },
            query = "   "
        )
        assertTrue(whitespaceResult.isEmpty())
    }

    @Test
    fun testSearchEngine_keywordMatch() {
        val map = mapOf(
            R.string.settings_card_blur to "高级材质",
            R.string.page_title_personalization to "个性化",
            R.string.tab_app_ui to "界面"
        )

        // "毛玻璃" is a keyword in pref_card_blur
        val results = SettingsSearchEngine.search(
            stringResolver = { map[it] ?: "mock_$it" },
            query = "毛玻璃"
        )
        assertTrue("Should find results for '毛玻璃'", results.isNotEmpty())
        val topMatch = results.first()
        assertEquals("pref_card_blur", topMatch.item.id)
        assertEquals("高级材质", topMatch.title)
    }

    @Test
    fun testSearchEngine_titleMatch() {
        val map = mapOf(
            R.string.settings_capsule_notification to "胶囊与通知",
            R.string.settings_display_appearance_header to "显示与外观"
        )

        val results = SettingsSearchEngine.search(
            stringResolver = { map[it] ?: "mock_$it" },
            query = "胶囊与通知"
        )
        assertTrue(results.isNotEmpty())
        assertEquals("page_capsule_notification", results.first().item.id)
    }

    @Test
    fun testSearchEngine_filtersByUiVariant() {
        val miuixResults = SettingsSearchEngine.search(
            stringResolver = { "mock_$it" },
            query = "毛玻璃",
            variant = SettingsUiVariant.MIUIX
        )
        assertTrue(miuixResults.any { it.item.id == "pref_card_blur" })

        val materialResults = SettingsSearchEngine.search(
            stringResolver = { "mock_$it" },
            query = "毛玻璃",
            variant = SettingsUiVariant.MATERIAL
        )
        assertTrue(materialResults.none { it.item.id == "pref_card_blur" })

        val materialOnlyResults = SettingsSearchEngine.search(
            stringResolver = { "mock_$it" },
            query = "Material 模糊",
            variant = SettingsUiVariant.MATERIAL
        )
        assertTrue(materialOnlyResults.any { it.item.id == "pref_material_page_blur" })
        assertTrue(
            SettingsSearchEngine.search(
                stringResolver = { "mock_$it" },
                query = "Material 模糊",
                variant = SettingsUiVariant.MIUIX
            ).none { it.item.id == "pref_material_page_blur" }
        )
    }

    @Test
    fun lyricVisualCenterSearch_opensTheLabSetting() {
        val item = SettingsSearchRegistry.getAllItems()
            .first { it.id == "pref_lyric_visual_center" }

        assertTrue(SettingsUiVariant.MIUIX in item.supportedVariants)
        assertTrue(SettingsUiVariant.MATERIAL in item.supportedVariants)
        assertEquals(
            "key_lyric_visual_center",
            (item.action as SettingsSearchAction.Navigate).targetItemKey
        )

        val results = SettingsSearchEngine.search(
            stringResolver = { "mock_$it" },
            isVisible = { true },
            query = "歌词居中",
            variant = SettingsUiVariant.MIUIX
        )
        assertTrue(results.any { it.item.id == item.id })
    }

    @Test
    fun testMainSettingsItemsNavigateToMainSettings() {
        val mainSettingIds = setOf(
            "pref_recommend_media_app",
            "pref_new_playing_app_alert",
            "pref_hide_recents"
        )
        val items = SettingsSearchRegistry.getAllItems()
            .filter { it.id in mainSettingIds }

        assertEquals(mainSettingIds, items.map { it.id }.toSet())
        items.forEach { item ->
            val action = item.action as SettingsSearchAction.Navigate
            assertEquals(SettingsNavigationTarget.MAIN_SETTINGS, action.target)
        }
    }

    @Test
    fun pureBlackSearchTargetsAppUiInBothThemes() {
        for (variant in SettingsUiVariant.entries) {
            for (query in listOf("纯黑", "OLED")) {
                val item = SettingsSearchEngine.search(stringResolver = { "" }, query = query, variant = variant)
                    .single { it.item.id == "pref_theme_pure_black" }.item
                val action = item.action as SettingsSearchAction.Navigate
                assertEquals(SettingsNavigationTarget.APP_UI, action.target)
                assertEquals(CustomSettingsTab.APP_UI, action.tab)
                assertEquals("key_theme_pure_black", action.targetItemKey)
            }
        }
    }

    @Test
    fun oledClockSearchTargetsEachFullscreenSettingInBothThemes() {
        val targets = mapOf(
            "pref_oled_clock_brightness" to LyricsPlaybackOledClockPreferences.BrightnessSettingKey,
            "pref_oled_clock_style" to LyricsPlaybackOledClockPreferences.ClockStyleSettingKey,
            "pref_oled_clock_theme_color" to LyricsPlaybackOledClockPreferences.ThemeColorSettingKey,
            "pref_oled_clock_secondary_text" to LyricsPlaybackOledClockPreferences.SecondaryTextSettingKey,
        )
        for (variant in SettingsUiVariant.entries) {
            val results = SettingsSearchEngine.search(stringResolver = { "" }, query = "OLED", variant = variant)
            for ((id, key) in targets) {
                assertEquals(
                    "$variant / $id",
                    SettingsSearchAction.Navigate(SettingsNavigationTarget.FULLSCREEN_PLAYBACK, targetItemKey = key),
                    results.singleOrNull { it.item.id == id }?.item?.action,
                )
            }
        }
    }

    @Test
    fun materialStyleSearchKeepsOldNamesAndTargetsOnlyMiuix() {
        for (query in listOf("材质风格", "视觉风格", "視覺風格", "ビジュアルスタイル", "Visual style", "柔光玻璃", "磨砂玻璃")) {
            val item = SettingsSearchEngine.search(stringResolver = { "" }, query = query)
                .single { it.item.id == "pref_miuix_material_style" }.item
            assertEquals(R.string.settings_material_style, item.titleRes)
            assertEquals(setOf(SettingsUiVariant.MIUIX), item.supportedVariants)
            val action = item.action as SettingsSearchAction.Navigate
            assertEquals(SettingsNavigationTarget.APP_UI, action.target)
            assertEquals(CustomSettingsTab.APP_UI, action.tab)
            assertEquals("key_miuix_material_style", action.targetItemKey)
        }
    }

    @Test
    fun testSearchRegistryFixes_tabsKeysVariantsAndSummaries() {
        val itemsById = SettingsSearchRegistry.getAllItems().associateBy { it.id }

        val dualLine = itemsById.getValue("pref_super_island_dual_line_mode").action as SettingsSearchAction.Navigate
        assertEquals(SettingsNavigationTarget.CAPSULE_NOTIFICATION, dualLine.target)
        assertEquals(CustomSettingsTab.NOTIFICATION, dualLine.tab)
        assertEquals("key_super_island_dual_line_mode", dualLine.targetItemKey)

        val blockXmsf = itemsById.getValue("pref_block_xmsf").action as SettingsSearchAction.Navigate
        assertEquals(SettingsNavigationTarget.CAPSULE_NOTIFICATION, blockXmsf.target)
        assertEquals(CustomSettingsTab.CAPSULE, blockXmsf.tab)
        assertEquals("key_block_xmsf", blockXmsf.targetItemKey)

        val homeLyricPreview = itemsById.getValue("pref_home_lyric_preview")
        assertNull(homeLyricPreview.summaryRes)

        val language = itemsById.getValue("pref_language").action as SettingsSearchAction.Navigate
        assertEquals(SettingsNavigationTarget.MAIN_SETTINGS, language.target)
        assertEquals("key_language", language.targetItemKey)

        val desktopItems = SettingsSearchRegistry.getAllItems().filter { it.id.startsWith("pref_desktop_lyrics_") }
        assertTrue(desktopItems.size >= 11)
        desktopItems.forEach { item ->
            val nav = item.action as SettingsSearchAction.Navigate
            assertEquals(SettingsNavigationTarget.DESKTOP_LYRICS, nav.target)
            assertFalse("Missing targetItemKey on ${item.id}", nav.targetItemKey.isNullOrBlank())
        }

        val fullscreenPage = itemsById.getValue("page_fullscreen_playback")
        assertEquals(
            listOf(R.string.settings_display_appearance_header),
            fullscreenPage.breadcrumbResList
        )
        assertEquals(SettingsNavigationTarget.FULLSCREEN_PLAYBACK, (fullscreenPage.action as SettingsSearchAction.Navigate).target)
        assertTrue(SettingsUiVariant.MIUIX in fullscreenPage.supportedVariants)
        assertTrue(SettingsUiVariant.MATERIAL in fullscreenPage.supportedVariants)

        val fullscreenItems = SettingsSearchRegistry.getAllItems().filter { it.id.startsWith("pref_fullscreen_playback_") }
        assertTrue(fullscreenItems.size >= 11)
        fullscreenItems.forEach { item ->
            val nav = item.action as SettingsSearchAction.Navigate
            assertEquals(SettingsNavigationTarget.FULLSCREEN_PLAYBACK, nav.target)
            assertFalse("Missing targetItemKey on ${item.id}", nav.targetItemKey.isNullOrBlank())
            assertTrue(SettingsUiVariant.MIUIX in item.supportedVariants)
            assertTrue(SettingsUiVariant.MATERIAL in item.supportedVariants)
        }

        val importOtherApps = itemsById.getValue("dialog_import_other_apps").action as SettingsSearchAction.TriggerDialog
        assertEquals(MainSettingsDialogType.IMPORT_OTHER_APPS, importOtherApps.dialog)

        val offlineMode = itemsById.getValue("pref_full_offline_mode").action as SettingsSearchAction.Navigate
        assertEquals(SettingsNavigationTarget.LAB, offlineMode.target)
        assertEquals("key_full_offline_mode", offlineMode.targetItemKey)
    }

    @Test
    fun testSearchRegistry_updatedGroupBreadcrumbs() {
        val itemsById = SettingsSearchRegistry.getAllItems().associateBy { it.id }

        assertEquals(
            listOf(R.string.settings_display_appearance_header),
            itemsById.getValue("page_personalization").breadcrumbResList
        )
        assertEquals(
            listOf(R.string.settings_lyrics_sources_header),
            itemsById.getValue("page_local_lyrics").breadcrumbResList
        )
        assertEquals(
            listOf(R.string.title_app_settings),
            itemsById.getValue("page_lastfm").breadcrumbResList
        )
        assertEquals(
            listOf(R.string.title_app_settings, R.string.listening_sync_page_title),
            itemsById.getValue("page_local_listening").breadcrumbResList
        )
        assertEquals(
            listOf(R.string.settings_help_about_header),
            itemsById.getValue("page_about").breadcrumbResList
        )
        assertEquals(
            listOf(R.string.settings_data_backup_header),
            itemsById.getValue("page_cache_management").breadcrumbResList
        )
        assertEquals(
            listOf(R.string.settings_permissions_header),
            itemsById.getValue("perm_read_notif").breadcrumbResList
        )
        assertEquals(
            listOf(R.string.settings_general_header),
            itemsById.getValue("pref_language").breadcrumbResList
        )
    }

    @Test
    fun mediaControlDialogSettingsSearch_isMiuixOnlyAndTargetsAppUiTab() {
        val itemsById = SettingsSearchRegistry.getAllItems().associateBy { it.id }
        val expected = mapOf(
            "pref_media_control_top_menu" to "key_media_control_top_menu",
            "pref_media_control_lyric_color" to "key_media_control_lyric_color",
            "pref_media_control_progress_color" to "key_media_control_progress_color",
        )
        expected.forEach { (id, targetKey) ->
            val item = itemsById.getValue(id)
            assertEquals(setOf(SettingsUiVariant.MIUIX), item.supportedVariants)
            val action = item.action as SettingsSearchAction.Navigate
            assertEquals(SettingsNavigationTarget.APP_UI, action.target)
            assertEquals(CustomSettingsTab.APP_UI, action.tab)
            assertEquals(targetKey, action.targetItemKey)
        }
    }

    @Test
    fun homeColorSettingsSearch_isMiuixOnlyAndTargetsAppUiTab() {
        val itemsById = SettingsSearchRegistry.getAllItems().associateBy { it.id }
        val expected = mapOf(
            "pref_home_lyric_color" to "key_home_lyric_color",
            "pref_home_progress_color" to "key_home_progress_color",
        )
        expected.forEach { (id, targetKey) ->
            val item = itemsById.getValue(id)
            assertEquals(setOf(SettingsUiVariant.MIUIX), item.supportedVariants)
            val action = item.action as SettingsSearchAction.Navigate
            assertEquals(SettingsNavigationTarget.APP_UI, action.target)
            assertEquals(CustomSettingsTab.APP_UI, action.tab)
            assertEquals(targetKey, action.targetItemKey)
        }
    }
}
