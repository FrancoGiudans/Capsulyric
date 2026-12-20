/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.mediacontrol.miuix.MiuixColorSettingSection

@Composable
internal fun MiuixHomeColorSettings(
    prefs: SharedPreferences,
    settingModifier: @Composable (String) -> Modifier = { Modifier },
) {
    val config = MiuixHomeColorPreferences.observe(prefs)

    MiuixColorSettingSection(
        switchTitle = stringResource(R.string.settings_home_lyric_color),
        switchSummary = stringResource(R.string.settings_home_lyric_color_desc),
        switchKey = "key_home_lyric_color",
        sourceTitle = stringResource(R.string.settings_media_control_lyric_color_source),
        sourceSummary = stringResource(R.string.settings_media_control_lyric_color_source_desc),
        sourceKey = "key_home_lyric_color_source",
        customColorTitle = stringResource(R.string.settings_media_control_lyric_custom_color),
        customColorKey = "key_home_lyric_custom_color",
        enabled = config.lyricColorEnabled,
        colorSource = config.lyricColorSource,
        customColorArgb = config.lyricCustomColor,
        onEnabledChange = { MiuixHomeColorPreferences.setLyricColorEnabled(prefs, it) },
        onSourceChange = { MiuixHomeColorPreferences.setLyricColorSource(prefs, it) },
        onCustomColorChange = { MiuixHomeColorPreferences.setLyricCustomColor(prefs, it) },
        settingModifier = settingModifier,
    )

    MiuixColorSettingSection(
        switchTitle = stringResource(R.string.settings_home_progress_color),
        switchSummary = stringResource(R.string.settings_home_progress_color_desc),
        switchKey = "key_home_progress_color",
        sourceTitle = stringResource(R.string.settings_media_control_progress_color_source),
        sourceSummary = stringResource(R.string.settings_media_control_progress_color_source_desc),
        sourceKey = "key_home_progress_color_source",
        customColorTitle = stringResource(R.string.settings_media_control_progress_custom_color),
        customColorKey = "key_home_progress_custom_color",
        enabled = config.progressColorEnabled,
        colorSource = config.progressColorSource,
        customColorArgb = config.progressCustomColor,
        onEnabledChange = { MiuixHomeColorPreferences.setProgressColorEnabled(prefs, it) },
        onSourceChange = { MiuixHomeColorPreferences.setProgressColorSource(prefs, it) },
        onCustomColorChange = { MiuixHomeColorPreferences.setProgressCustomColor(prefs, it) },
        settingModifier = settingModifier,
    )
}
