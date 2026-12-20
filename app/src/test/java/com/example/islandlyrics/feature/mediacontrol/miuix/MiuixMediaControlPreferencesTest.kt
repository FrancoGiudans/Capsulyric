/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.mediacontrol.miuix

import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.BackupCategories
import org.junit.Assert.assertEquals
import org.junit.Test

class MiuixMediaControlPreferencesTest {
    @Test
    fun parsePreference_fallsBackToDefaultWhenNullBlankOrInvalid() {
        assertEquals(MediaControlQuickAction.DEFAULT_ORDER, MediaControlQuickAction.parsePreference(null))
        assertEquals(MediaControlQuickAction.DEFAULT_ORDER, MediaControlQuickAction.parsePreference(""))
        assertEquals(MediaControlQuickAction.DEFAULT_ORDER, MediaControlQuickAction.parsePreference("   "))
        assertEquals(MediaControlQuickAction.DEFAULT_ORDER, MediaControlQuickAction.parsePreference("unknown,invalid"))
    }

    @Test
    fun parsePreference_preservesCustomOrderAndRemovesDuplicatesAndUnknowns() {
        val parsed = MediaControlQuickAction.parsePreference(
            "miplay, open_app, unknown, miplay, desktop_lyrics"
        )
        assertEquals(
            listOf(
                MediaControlQuickAction.MIPLAY,
                MediaControlQuickAction.OPEN_APP,
                MediaControlQuickAction.DESKTOP_LYRICS,
            ),
            parsed,
        )
    }

    @Test
    fun orderForEditing_putsSelectedFirstAndFiltersMiPlayWhenUnsupported() {
        val hyperOsOrder = MediaControlQuickAction.orderForEditing(
            selected = listOf(MediaControlQuickAction.OPEN_APP, MediaControlQuickAction.REMATCH),
            isHyperOsSupported = true,
        )
        assertEquals(
            listOf(
                MediaControlQuickAction.OPEN_APP,
                MediaControlQuickAction.REMATCH,
                MediaControlQuickAction.DESKTOP_LYRICS,
                MediaControlQuickAction.MIPLAY,
            ),
            hyperOsOrder,
        )

        val nonHyperOsOrder = MediaControlQuickAction.orderForEditing(
            selected = listOf(MediaControlQuickAction.MIPLAY, MediaControlQuickAction.OPEN_APP),
            isHyperOsSupported = false,
        )
        assertEquals(
            listOf(
                MediaControlQuickAction.OPEN_APP,
                MediaControlQuickAction.REMATCH,
                MediaControlQuickAction.DESKTOP_LYRICS,
            ),
            nonHyperOsOrder,
        )
    }

    @Test
    fun colorSource_normalizeAndResolvePureKotlinBranches() {
        val defaultColor = 0xFF112233.toInt()
        val albumFallback = 0xFF223344.toInt()
        val albumColor = 0xFFAA5500.toInt()
        val customColor = 0xFF00BBCC.toInt()
        val bg = 0xFF121212.toInt()

        assertEquals(MediaControlColorSource.ALBUM_ART_SMART, MediaControlColorSource.normalize(null))
        assertEquals(MediaControlColorSource.ALBUM_ART_SMART, MediaControlColorSource.normalize("invalid"))
        assertEquals(MediaControlColorSource.ALBUM_ART, MediaControlColorSource.normalize("album_art"))
        assertEquals(MediaControlColorSource.CUSTOM, MediaControlColorSource.normalize("custom"))

        assertEquals(
            defaultColor,
            MediaControlColorSource.resolveColor(
                enabled = false,
                source = MediaControlColorSource.ALBUM_ART,
                albumColor = albumColor,
                customColor = customColor,
                backgroundColor = bg,
                defaultColor = defaultColor,
                albumFallbackColor = albumFallback,
            ),
        )
        assertEquals(
            customColor,
            MediaControlColorSource.resolveColor(
                enabled = true,
                source = MediaControlColorSource.CUSTOM,
                albumColor = albumColor,
                customColor = customColor,
                backgroundColor = bg,
                defaultColor = defaultColor,
                albumFallbackColor = albumFallback,
            ),
        )
        assertEquals(
            albumColor,
            MediaControlColorSource.resolveColor(
                enabled = true,
                source = MediaControlColorSource.ALBUM_ART,
                albumColor = albumColor,
                customColor = customColor,
                backgroundColor = bg,
                defaultColor = defaultColor,
                albumFallbackColor = albumFallback,
            ),
        )
        assertEquals(
            albumFallback,
            MediaControlColorSource.resolveColor(
                enabled = true,
                source = MediaControlColorSource.ALBUM_ART,
                albumColor = null,
                customColor = customColor,
                backgroundColor = bg,
                defaultColor = defaultColor,
                albumFallbackColor = albumFallback,
            ),
        )
        assertEquals(
            albumFallback,
            MediaControlColorSource.resolveColor(
                enabled = true,
                source = MediaControlColorSource.ALBUM_ART_SMART,
                albumColor = null,
                customColor = customColor,
                backgroundColor = bg,
                defaultColor = defaultColor,
                albumFallbackColor = albumFallback,
            ),
        )
    }

    @Test
    fun backupCategories_mapsAllMediaControlKeysUnderAppearance() {
        val keys = listOf(
            AppPreferences.Keys.MEDIA_CONTROL_TOP_MENU_ENABLED,
            AppPreferences.Keys.MEDIA_CONTROL_TOP_MENU_ITEMS,
            AppPreferences.Keys.MEDIA_CONTROL_LYRIC_COLOR_ENABLED,
            AppPreferences.Keys.MEDIA_CONTROL_LYRIC_COLOR_SOURCE,
            AppPreferences.Keys.MEDIA_CONTROL_LYRIC_CUSTOM_COLOR,
            AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_COLOR_ENABLED,
            AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_COLOR_SOURCE,
            AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_CUSTOM_COLOR,
        )
        keys.forEach { key ->
            assertEquals("Expected APPEARANCE backup category for $key", BackupCategories.APPEARANCE, BackupCategories.categoryForKey(key))
        }
        val uiStyleCollected = BackupCategories.collectKeysForLeafIds(keys.toSet(), setOf("appearance_ui_style"))
        assertEquals(keys.toSet(), uiStyleCollected)
    }

    @Test
    fun backupCategories_mapsAllHomeColorKeysUnderAppearance() {
        val keys = listOf(
            AppPreferences.Keys.HOME_LYRIC_COLOR_ENABLED,
            AppPreferences.Keys.HOME_LYRIC_COLOR_SOURCE,
            AppPreferences.Keys.HOME_LYRIC_CUSTOM_COLOR,
            AppPreferences.Keys.HOME_PROGRESS_COLOR_ENABLED,
            AppPreferences.Keys.HOME_PROGRESS_COLOR_SOURCE,
            AppPreferences.Keys.HOME_PROGRESS_CUSTOM_COLOR,
        )
        keys.forEach { key ->
            assertEquals("Expected APPEARANCE backup category for $key", BackupCategories.APPEARANCE, BackupCategories.categoryForKey(key))
        }
        val uiStyleCollected = BackupCategories.collectKeysForLeafIds(keys.toSet(), setOf("appearance_ui_style"))
        assertEquals(keys.toSet(), uiStyleCollected)
    }
}
