/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.mediacontrol.miuix

import android.content.SharedPreferences
import android.graphics.Color
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.theme.ensureColorContrast

internal enum class MediaControlQuickAction(
    val preferenceValue: String,
    @param:StringRes val labelRes: Int,
) {
    REMATCH("rematch", R.string.media_control_quick_action_rematch),
    DESKTOP_LYRICS("desktop_lyrics", R.string.media_control_quick_action_desktop_lyrics),
    OPEN_APP("open_app", R.string.media_control_quick_action_open_app),
    MIPLAY("miplay", R.string.media_control_quick_action_miplay);

    companion object {
        val DEFAULT_ORDER: List<MediaControlQuickAction> = listOf(
            REMATCH,
            DESKTOP_LYRICS,
            OPEN_APP,
            MIPLAY,
        )

        fun fromPreference(value: String?): MediaControlQuickAction? =
            entries.firstOrNull { it.preferenceValue == value }

        fun availableEntries(isHyperOsSupported: Boolean): List<MediaControlQuickAction> =
            if (isHyperOsSupported) DEFAULT_ORDER else DEFAULT_ORDER.filterNot { it == MIPLAY }

        fun parsePreference(raw: String?): List<MediaControlQuickAction> {
            if (raw.isNullOrBlank()) return DEFAULT_ORDER
            val result = LinkedHashSet<MediaControlQuickAction>()
            raw.split(',').forEach { token ->
                fromPreference(token.trim())?.let { result.add(it) }
            }
            return if (result.isEmpty()) DEFAULT_ORDER else result.toList()
        }

        fun serializePreference(items: List<MediaControlQuickAction>): String =
            items.distinct().joinToString(",") { it.preferenceValue }

        fun orderForEditing(
            selected: List<MediaControlQuickAction>,
            isHyperOsSupported: Boolean,
        ): List<MediaControlQuickAction> {
            val available = availableEntries(isHyperOsSupported)
            val result = LinkedHashSet<MediaControlQuickAction>()
            selected.forEach { if (it in available) result.add(it) }
            available.forEach { result.add(it) }
            return result.toList()
        }

        fun selectedForEditing(
            persisted: List<MediaControlQuickAction>,
            isHyperOsSupported: Boolean,
        ): List<MediaControlQuickAction> {
            val available = availableEntries(isHyperOsSupported)
            val availableSet = available.toSet()
            val persistedDistinct = persisted.distinct()
            val visibleSelected = persistedDistinct.filter { it in availableSet }
            val hasHiddenPersisted = persistedDistinct.any { it !in availableSet }
            return if (visibleSelected.isNotEmpty() || hasHiddenPersisted) {
                visibleSelected
            } else {
                available
            }
        }

        fun mergeEditedSelection(
            persisted: List<MediaControlQuickAction>,
            editedVisibleSelected: List<MediaControlQuickAction>,
            isHyperOsSupported: Boolean,
        ): List<MediaControlQuickAction> {
            val available = availableEntries(isHyperOsSupported)
            val availableSet = available.toSet()
            val visibleCommitted = editedVisibleSelected.filter { it in availableSet }.distinct()
            val persistedDistinct = persisted.distinct()
            val hiddenPersisted = persistedDistinct.filter { it !in availableSet }
            if (hiddenPersisted.isEmpty()) {
                return visibleCommitted.ifEmpty { DEFAULT_ORDER }
            }

            val lastVisibleIndex = persistedDistinct.indexOfLast { it in availableSet }
            val visibleQueue = ArrayDeque(visibleCommitted)
            val result = ArrayList<MediaControlQuickAction>(visibleCommitted.size + hiddenPersisted.size)
            val trailingHidden = mutableListOf<MediaControlQuickAction>()

            persistedDistinct.forEachIndexed { index, item ->
                if (item !in availableSet) {
                    if (index > lastVisibleIndex) {
                        trailingHidden.add(item)
                    } else {
                        result.add(item)
                    }
                } else if (visibleQueue.isNotEmpty()) {
                    result.add(visibleQueue.removeFirst())
                }
            }
            while (visibleQueue.isNotEmpty()) {
                result.add(visibleQueue.removeFirst())
            }
            result.addAll(trailingHidden)

            return result.distinct().ifEmpty { DEFAULT_ORDER }
        }
    }
}

internal object MediaControlColorSource {
    const val ALBUM_ART = "album_art"
    const val ALBUM_ART_SMART = "album_art_smart"
    const val CUSTOM = "custom"

    const val DEFAULT_CUSTOM_COLOR = 0xFF3482FF.toInt()
    const val SMART_MIN_CONTRAST = 4.5

    val values: List<String> = listOf(ALBUM_ART_SMART, ALBUM_ART, CUSTOM)

    fun normalize(raw: String?, default: String = ALBUM_ART_SMART): String =
        raw?.takeIf { it in values } ?: default

    fun resolveColor(
        enabled: Boolean,
        source: String,
        albumColor: Int?,
        customColor: Int,
        backgroundColor: Int,
        defaultColor: Int,
        albumFallbackColor: Int = defaultColor,
    ): Int {
        if (!enabled) return defaultColor
        return when (normalize(source)) {
            CUSTOM -> customColor
            ALBUM_ART -> albumColor ?: albumFallbackColor
            ALBUM_ART_SMART -> {
                if (albumColor == null) return albumFallbackColor
                val opaqueFg = ColorUtils.setAlphaComponent(albumColor, 255)
                val opaqueBg = ColorUtils.setAlphaComponent(backgroundColor, 255)
                val contrastColor = if (
                    ColorUtils.calculateContrast(Color.WHITE, opaqueBg) >
                    ColorUtils.calculateContrast(Color.BLACK, opaqueBg)
                ) {
                    Color.WHITE
                } else {
                    Color.BLACK
                }
                ensureColorContrast(
                    color = opaqueFg,
                    background = opaqueBg,
                    contrastColor = contrastColor,
                    minimumContrast = SMART_MIN_CONTRAST,
                    minimumBlend = 0f,
                )
            }
            else -> defaultColor
        }
    }
}

internal data class MiuixMediaControlConfig(
    val topMenuEnabled: Boolean = true,
    val topMenuItems: List<MediaControlQuickAction> = MediaControlQuickAction.DEFAULT_ORDER,
    val lyricColorEnabled: Boolean = true,
    val lyricColorSource: String = MediaControlColorSource.ALBUM_ART_SMART,
    val lyricCustomColor: Int = MediaControlColorSource.DEFAULT_CUSTOM_COLOR,
    val progressColorEnabled: Boolean = false,
    val progressColorSource: String = MediaControlColorSource.ALBUM_ART_SMART,
    val progressCustomColor: Int = MediaControlColorSource.DEFAULT_CUSTOM_COLOR,
)

internal object MiuixMediaControlPreferences {
    private val observedKeys = setOf(
        AppPreferences.Keys.MEDIA_CONTROL_TOP_MENU_ENABLED,
        AppPreferences.Keys.MEDIA_CONTROL_TOP_MENU_ITEMS,
        AppPreferences.Keys.MEDIA_CONTROL_LYRIC_COLOR_ENABLED,
        AppPreferences.Keys.MEDIA_CONTROL_LYRIC_COLOR_SOURCE,
        AppPreferences.Keys.MEDIA_CONTROL_LYRIC_CUSTOM_COLOR,
        AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_COLOR_ENABLED,
        AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_COLOR_SOURCE,
        AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_CUSTOM_COLOR,
    )

    fun read(prefs: SharedPreferences): MiuixMediaControlConfig = MiuixMediaControlConfig(
        topMenuEnabled = prefs.getBoolean(AppPreferences.Keys.MEDIA_CONTROL_TOP_MENU_ENABLED, true),
        topMenuItems = MediaControlQuickAction.parsePreference(
            prefs.getString(AppPreferences.Keys.MEDIA_CONTROL_TOP_MENU_ITEMS, null),
        ),
        lyricColorEnabled = prefs.getBoolean(AppPreferences.Keys.MEDIA_CONTROL_LYRIC_COLOR_ENABLED, true),
        lyricColorSource = MediaControlColorSource.normalize(
            prefs.getString(AppPreferences.Keys.MEDIA_CONTROL_LYRIC_COLOR_SOURCE, null),
        ),
        lyricCustomColor = prefs.getInt(
            AppPreferences.Keys.MEDIA_CONTROL_LYRIC_CUSTOM_COLOR,
            MediaControlColorSource.DEFAULT_CUSTOM_COLOR,
        ),
        progressColorEnabled = prefs.getBoolean(AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_COLOR_ENABLED, false),
        progressColorSource = MediaControlColorSource.normalize(
            prefs.getString(AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_COLOR_SOURCE, null),
        ),
        progressCustomColor = prefs.getInt(
            AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_CUSTOM_COLOR,
            MediaControlColorSource.DEFAULT_CUSTOM_COLOR,
        ),
    )

    @Composable
    fun observe(prefs: SharedPreferences): MiuixMediaControlConfig {
        var config by remember(prefs) { mutableStateOf(read(prefs)) }
        DisposableEffect(prefs) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { source, changedKey ->
                if (changedKey == null || changedKey in observedKeys) {
                    config = read(source)
                }
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        return config
    }

    fun setTopMenuEnabled(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit { putBoolean(AppPreferences.Keys.MEDIA_CONTROL_TOP_MENU_ENABLED, enabled) }
    }

    fun setTopMenuItems(prefs: SharedPreferences, items: List<MediaControlQuickAction>) {
        val normalized = items.distinct().ifEmpty { MediaControlQuickAction.DEFAULT_ORDER }
        prefs.edit {
            putString(
                AppPreferences.Keys.MEDIA_CONTROL_TOP_MENU_ITEMS,
                MediaControlQuickAction.serializePreference(normalized),
            )
        }
    }

    fun setLyricColorEnabled(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit { putBoolean(AppPreferences.Keys.MEDIA_CONTROL_LYRIC_COLOR_ENABLED, enabled) }
    }

    fun setLyricColorSource(prefs: SharedPreferences, source: String) {
        prefs.edit {
            putString(
                AppPreferences.Keys.MEDIA_CONTROL_LYRIC_COLOR_SOURCE,
                MediaControlColorSource.normalize(source),
            )
        }
    }

    fun setLyricCustomColor(prefs: SharedPreferences, color: Int) {
        prefs.edit { putInt(AppPreferences.Keys.MEDIA_CONTROL_LYRIC_CUSTOM_COLOR, color) }
    }

    fun setProgressColorEnabled(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit { putBoolean(AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_COLOR_ENABLED, enabled) }
    }

    fun setProgressColorSource(prefs: SharedPreferences, source: String) {
        prefs.edit {
            putString(
                AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_COLOR_SOURCE,
                MediaControlColorSource.normalize(source),
            )
        }
    }

    fun setProgressCustomColor(prefs: SharedPreferences, color: Int) {
        prefs.edit { putInt(AppPreferences.Keys.MEDIA_CONTROL_PROGRESS_CUSTOM_COLOR, color) }
    }
}
