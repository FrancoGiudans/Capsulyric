/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.customsettings.miuix.MiuixEditableColorSection
import com.example.islandlyrics.ui.miuix.preference.BlurOverlayDropdownPreference
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextWeight
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import kotlin.math.roundToInt

@Composable
internal fun LyricsPlaybackSettings(
    prefs: SharedPreferences,
    renderInRootScaffold: Boolean = true,
    settingModifier: @Composable (String) -> Modifier = { Modifier },
) {
    val settings = listOf(
        LyricsPlaybackPreference.AlbumProgress to R.string.settings_fullscreen_playback_album_progress,
        LyricsPlaybackPreference.LyricBlur to R.string.settings_fullscreen_playback_lyric_blur,
        LyricsPlaybackPreference.AlbumText to R.string.settings_fullscreen_playback_album_text,
        LyricsPlaybackPreference.KeepScreenOn to R.string.settings_fullscreen_playback_keep_screen_on,
        LyricsPlaybackPreference.HideSystemBars to R.string.settings_fullscreen_playback_hide_system_bars,
        LyricsPlaybackPreference.AutoHideControls to R.string.settings_fullscreen_playback_auto_hide_controls,
        LyricsPlaybackPreference.AutoFollow to R.string.settings_fullscreen_playback_auto_follow,
        LyricsPlaybackPreference.ShowWriters to R.string.settings_fullscreen_playback_show_writers,
        LyricsPlaybackPreference.DuetAlignment to R.string.settings_fullscreen_playback_duet_alignment,
    )
    settings.forEach { (preference, label) ->
        SwitchPreference(
            title = stringResource(label),
            summary = when (preference) {
                LyricsPlaybackPreference.AutoHideControls ->
                    stringResource(R.string.settings_fullscreen_playback_auto_hide_controls_summary)
                LyricsPlaybackPreference.AutoFollow ->
                    stringResource(R.string.settings_fullscreen_playback_auto_follow_summary)
                LyricsPlaybackPreference.ShowWriters ->
                    stringResource(R.string.settings_fullscreen_playback_show_writers_summary)
                LyricsPlaybackPreference.DuetAlignment ->
                    stringResource(R.string.settings_fullscreen_playback_duet_alignment_summary)
                else -> null
            },
            checked = preference.observe(prefs),
            onCheckedChange = { preference.set(prefs, it) },
            modifier = settingModifier(preference.settingKey),
        )
    }
    val typography = LyricsPlaybackTypography.observe(prefs)
    val sizeRange = LyricsPlaybackTypography.sizeRange
    SliderPreference(
        title = stringResource(R.string.settings_floating_text_size),
        value = typography.size.toFloat(),
        valueText = stringResource(R.string.floating_settings_text_size_value, typography.size),
        valueRange = sizeRange.first.toFloat()..sizeRange.last.toFloat(),
        steps = sizeRange.last - sizeRange.first - 1,
        showKeyPoints = false,
        hapticEffect = SliderDefaults.SliderHapticEffect.Step,
        onValueChange = { LyricsPlaybackTypography.setSize(prefs, it.roundToInt()) },
        modifier = settingModifier(LyricsPlaybackTypography.TextSizeSettingKey),
    )
    BlurOverlayDropdownPreference(
        title = stringResource(R.string.settings_floating_text_weight),
        items = FloatingLyricsTextWeight.entries.map { stringResource(it.label) },
        selectedIndex = typography.weight.ordinal,
        onSelectedIndexChange = { index ->
            LyricsPlaybackTypography.setWeight(prefs, FloatingLyricsTextWeight.entries[index])
        },
        modifier = settingModifier(LyricsPlaybackTypography.TextWeightSettingKey),
        renderInRootScaffold = renderInRootScaffold,
    )
}

@Composable
internal fun LyricsPlaybackOledClockSettings(
    prefs: SharedPreferences,
    renderInRootScaffold: Boolean = true,
    settingModifier: @Composable (String) -> Modifier = { Modifier },
) {
    val config = LyricsPlaybackOledClockPreferences.observe(prefs)
    val brightnessRange = LyricsPlaybackOledClockPreferences.brightnessRange
    SliderPreference(
        title = stringResource(R.string.settings_oled_clock_brightness),
        value = config.brightnessPercent.toFloat(),
        valueText = "${config.brightnessPercent}%",
        valueRange = brightnessRange.first.toFloat()..brightnessRange.last.toFloat(),
        steps = (brightnessRange.last - brightnessRange.first) / 5 - 1,
        showKeyPoints = false,
        hapticEffect = SliderDefaults.SliderHapticEffect.Step,
        onValueChange = { LyricsPlaybackOledClockPreferences.setBrightness(prefs, it.roundToInt()) },
        modifier = settingModifier(LyricsPlaybackOledClockPreferences.BrightnessSettingKey),
    )
    val styleItems = listOf(
        stringResource(R.string.oled_clock_style_digital),
        stringResource(R.string.oled_clock_style_analog),
    )
    BlurOverlayDropdownPreference(
        title = stringResource(R.string.settings_oled_clock_style),
        items = styleItems,
        selectedIndex = if (config.analogClock) 1 else 0,
        onSelectedIndexChange = { index ->
            LyricsPlaybackOledClockPreferences.setAnalogClock(prefs, index == 1)
        },
        modifier = settingModifier(LyricsPlaybackOledClockPreferences.ClockStyleSettingKey),
        renderInRootScaffold = renderInRootScaffold,
    )

    var draftColor by remember { mutableStateOf(Color(config.customColorArgb)) }
    var isEditingColor by remember { mutableStateOf(false) }
    var snapshotColor by remember { mutableStateOf(Color(config.customColorArgb)) }
    LaunchedEffect(config.customColorArgb) {
        if (!isEditingColor) {
            val saved = Color(config.customColorArgb)
            draftColor = saved
            snapshotColor = saved
        }
    }

    val themeColorOptions = remember {
        listOf(
            Triple(
                OledClockThemeColorMode.DEFAULT,
                R.string.oled_clock_theme_color_default,
                R.string.oled_clock_theme_color_default_desc,
            ),
            Triple(
                OledClockThemeColorMode.NIGHT_RED,
                R.string.oled_clock_theme_color_red,
                R.string.oled_clock_theme_color_red_desc,
            ),
            Triple(
                OledClockThemeColorMode.CUSTOM,
                R.string.oled_clock_theme_color_custom,
                R.string.oled_clock_theme_color_custom_desc,
            ),
        )
    }
    BlurOverlayDropdownPreference(
        title = stringResource(R.string.settings_oled_clock_theme_color),
        modifier = settingModifier(LyricsPlaybackOledClockPreferences.ThemeColorSettingKey),
        renderInRootScaffold = renderInRootScaffold,
        entry = DropdownEntry(
            items = themeColorOptions.map { (mode, titleRes, descRes) ->
                DropdownItem(
                    text = stringResource(titleRes),
                    summary = stringResource(descRes),
                    selected = config.themeColorMode == mode,
                    onClick = {
                        if (isEditingColor) {
                            draftColor = snapshotColor
                            isEditingColor = false
                        }
                        LyricsPlaybackOledClockPreferences.setThemeColorMode(prefs, mode)
                    },
                )
            },
        ),
    )

    if (config.themeColorMode == OledClockThemeColorMode.CUSTOM) {
        MiuixEditableColorSection(
            title = stringResource(R.string.settings_oled_clock_custom_color),
            color = draftColor,
            isEditing = isEditingColor,
            defaultActionText = stringResource(R.string.settings_color_default),
            modifier = settingModifier(LyricsPlaybackOledClockPreferences.CustomColorSettingKey),
            onStartEditing = {
                snapshotColor = draftColor
                isEditingColor = true
            },
            onColorChanged = { color ->
                draftColor = color
            },
            onApply = {
                LyricsPlaybackOledClockPreferences.setCustomColor(prefs, draftColor.toArgb())
                snapshotColor = draftColor
                isEditingColor = false
            },
            onCancel = {
                draftColor = snapshotColor
                isEditingColor = false
            },
            onUseDefault = {
                val defaultColor = Color(LyricsPlaybackOledClockPreferences.DEFAULT_CUSTOM_COLOR)
                draftColor = defaultColor
                snapshotColor = defaultColor
                LyricsPlaybackOledClockPreferences.setCustomColor(prefs, defaultColor.toArgb())
                isEditingColor = false
            },
        )
    }

    val secondaryTextModes = OledClockSecondaryTextMode.entries
    val secondaryTextLabels = secondaryTextModes.map { mode ->
        stringResource(
            when (mode) {
                OledClockSecondaryTextMode.FOLLOW_PLAYBACK -> R.string.oled_clock_secondary_text_follow
                OledClockSecondaryTextMode.TRANSLATION -> R.string.lyric_text_display_mode_translation
                OledClockSecondaryTextMode.ROMANIZATION -> R.string.lyrics_playback_romanization
                OledClockSecondaryTextMode.BOTH -> R.string.oled_clock_secondary_text_both
                OledClockSecondaryTextMode.NONE -> R.string.oled_clock_secondary_text_none
            },
        )
    }
    BlurOverlayDropdownPreference(
        title = stringResource(R.string.settings_oled_clock_secondary_text),
        items = secondaryTextLabels,
        selectedIndex = config.secondaryTextMode.ordinal,
        onSelectedIndexChange = { index ->
            LyricsPlaybackOledClockPreferences.setSecondaryTextMode(prefs, secondaryTextModes[index])
        },
        modifier = settingModifier(LyricsPlaybackOledClockPreferences.SecondaryTextSettingKey),
        renderInRootScaffold = renderInRootScaffold,
    )
}
