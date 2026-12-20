/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.feature.mediacontrol.miuix.MediaControlColorSource

internal data class MiuixHomeColorConfig(
    val lyricColorEnabled: Boolean = false,
    val lyricColorSource: String = MediaControlColorSource.ALBUM_ART_SMART,
    val lyricCustomColor: Int = MediaControlColorSource.DEFAULT_CUSTOM_COLOR,
    val progressColorEnabled: Boolean = false,
    val progressColorSource: String = MediaControlColorSource.ALBUM_ART_SMART,
    val progressCustomColor: Int = MediaControlColorSource.DEFAULT_CUSTOM_COLOR,
)

internal object MiuixHomeColorPreferences {
    private val observedKeys = setOf(
        AppPreferences.Keys.HOME_LYRIC_COLOR_ENABLED,
        AppPreferences.Keys.HOME_LYRIC_COLOR_SOURCE,
        AppPreferences.Keys.HOME_LYRIC_CUSTOM_COLOR,
        AppPreferences.Keys.HOME_PROGRESS_COLOR_ENABLED,
        AppPreferences.Keys.HOME_PROGRESS_COLOR_SOURCE,
        AppPreferences.Keys.HOME_PROGRESS_CUSTOM_COLOR,
    )

    fun read(prefs: SharedPreferences): MiuixHomeColorConfig = MiuixHomeColorConfig(
        lyricColorEnabled = prefs.getBoolean(AppPreferences.Keys.HOME_LYRIC_COLOR_ENABLED, false),
        lyricColorSource = MediaControlColorSource.normalize(
            prefs.getString(AppPreferences.Keys.HOME_LYRIC_COLOR_SOURCE, null),
        ),
        lyricCustomColor = prefs.getInt(
            AppPreferences.Keys.HOME_LYRIC_CUSTOM_COLOR,
            MediaControlColorSource.DEFAULT_CUSTOM_COLOR,
        ),
        progressColorEnabled = prefs.getBoolean(AppPreferences.Keys.HOME_PROGRESS_COLOR_ENABLED, false),
        progressColorSource = MediaControlColorSource.normalize(
            prefs.getString(AppPreferences.Keys.HOME_PROGRESS_COLOR_SOURCE, null),
        ),
        progressCustomColor = prefs.getInt(
            AppPreferences.Keys.HOME_PROGRESS_CUSTOM_COLOR,
            MediaControlColorSource.DEFAULT_CUSTOM_COLOR,
        ),
    )

    @Composable
    fun observe(prefs: SharedPreferences): MiuixHomeColorConfig {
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

    fun setLyricColorEnabled(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit { putBoolean(AppPreferences.Keys.HOME_LYRIC_COLOR_ENABLED, enabled) }
    }

    fun setLyricColorSource(prefs: SharedPreferences, source: String) {
        prefs.edit {
            putString(
                AppPreferences.Keys.HOME_LYRIC_COLOR_SOURCE,
                MediaControlColorSource.normalize(source),
            )
        }
    }

    fun setLyricCustomColor(prefs: SharedPreferences, color: Int) {
        prefs.edit { putInt(AppPreferences.Keys.HOME_LYRIC_CUSTOM_COLOR, color) }
    }

    fun setProgressColorEnabled(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit { putBoolean(AppPreferences.Keys.HOME_PROGRESS_COLOR_ENABLED, enabled) }
    }

    fun setProgressColorSource(prefs: SharedPreferences, source: String) {
        prefs.edit {
            putString(
                AppPreferences.Keys.HOME_PROGRESS_COLOR_SOURCE,
                MediaControlColorSource.normalize(source),
            )
        }
    }

    fun setProgressCustomColor(prefs: SharedPreferences, color: Int) {
        prefs.edit { putInt(AppPreferences.Keys.HOME_PROGRESS_CUSTOM_COLOR, color) }
    }
}
