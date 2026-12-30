/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextWeight

internal enum class LyricsPlaybackPreference(
    private val key: String,
    val settingKey: String,
    private val default: Boolean = false,
) {
    AlbumProgress(AppPreferences.Keys.FULLSCREEN_PLAYBACK_ALBUM_PROGRESS, "key_fullscreen_playback_album_progress"),
    LyricBlur(AppPreferences.Keys.FULLSCREEN_PLAYBACK_LYRIC_BLUR, "key_fullscreen_playback_lyric_blur", true),
    AlbumText(AppPreferences.Keys.FULLSCREEN_PLAYBACK_ALBUM_TEXT, "key_fullscreen_playback_album_text"),
    KeepScreenOn(AppPreferences.Keys.FULLSCREEN_PLAYBACK_KEEP_SCREEN_ON, "key_fullscreen_playback_keep_screen_on"),
    HideSystemBars(AppPreferences.Keys.FULLSCREEN_PLAYBACK_HIDE_SYSTEM_BARS, "key_fullscreen_playback_hide_system_bars"),
    AutoHideControls(AppPreferences.Keys.FULLSCREEN_PLAYBACK_AUTO_HIDE_CONTROLS, "key_fullscreen_playback_auto_hide_controls"),
    AutoFollow(AppPreferences.Keys.FULLSCREEN_PLAYBACK_AUTO_FOLLOW, "key_fullscreen_playback_auto_follow", true),
    ShowWriters(AppPreferences.Keys.FULLSCREEN_PLAYBACK_SHOW_WRITERS, "key_fullscreen_playback_show_writers", true),
    DuetAlignment(AppPreferences.Keys.FULLSCREEN_PLAYBACK_DUET_ALIGNMENT, "key_fullscreen_playback_duet_alignment", true),
    Translation(AppPreferences.Keys.FULLSCREEN_PLAYBACK_TRANSLATION, "key_fullscreen_playback_translation"),
    Romanization(AppPreferences.Keys.FULLSCREEN_PLAYBACK_ROMANIZATION, "key_fullscreen_playback_romanization"),
    OledAnalogClock(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_ANALOG_CLOCK, "key_fullscreen_playback_oled_analog_clock");

    @Composable
    fun observe(prefs: SharedPreferences): Boolean {
        var enabled by remember(prefs, this) { mutableStateOf(prefs.getBoolean(key, default)) }
        DisposableEffect(prefs, this) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { source, changedKey ->
                if (changedKey == key || changedKey == null) enabled = source.getBoolean(key, default)
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        return enabled
    }

    fun set(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(key, enabled).apply()
    }
}

internal data class LyricsPlaybackTypography(val size: Int, val weight: FloatingLyricsTextWeight) {
    companion object {
        const val TextSizeSettingKey = "key_fullscreen_playback_text_size"
        const val TextWeightSettingKey = "key_fullscreen_playback_text_weight"
        val sizeRange = 16..36
        private const val DefaultSize = 28
        private val DefaultWeight = FloatingLyricsTextWeight.BOLD
        private const val SizeKey = AppPreferences.Keys.FULLSCREEN_PLAYBACK_TEXT_SIZE
        private const val WeightKey = AppPreferences.Keys.FULLSCREEN_PLAYBACK_TEXT_WEIGHT

        @Composable
        fun observe(prefs: SharedPreferences): LyricsPlaybackTypography {
            var typography by remember(prefs) { mutableStateOf(read(prefs)) }
            DisposableEffect(prefs) {
                val listener = SharedPreferences.OnSharedPreferenceChangeListener { source, key ->
                    if (key == SizeKey || key == WeightKey || key == null) typography = read(source)
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }
            return typography
        }

        fun setSize(prefs: SharedPreferences, size: Int) {
            prefs.edit().putInt(SizeKey, size.coerceIn(sizeRange)).apply()
        }

        fun setWeight(prefs: SharedPreferences, weight: FloatingLyricsTextWeight) {
            prefs.edit().putInt(WeightKey, weight.weight).apply()
        }

        private fun read(prefs: SharedPreferences): LyricsPlaybackTypography {
            val size = prefs.getInt(SizeKey, DefaultSize).coerceIn(sizeRange)
            val weight = prefs.getInt(WeightKey, DefaultWeight.weight)
            return LyricsPlaybackTypography(
                size,
                FloatingLyricsTextWeight.entries.firstOrNull { it.weight == weight } ?: DefaultWeight,
            )
        }
    }
}

internal enum class OledClockThemeColorMode(
    val preferenceValue: String,
    @param:StringRes val label: Int,
    @param:StringRes val description: Int,
) {
    DEFAULT("default", R.string.oled_clock_theme_color_default, R.string.oled_clock_theme_color_default_desc),
    NIGHT_RED("red", R.string.oled_clock_theme_color_red, R.string.oled_clock_theme_color_red_desc),
    CUSTOM("custom", R.string.oled_clock_theme_color_custom, R.string.oled_clock_theme_color_custom_desc);

    companion object {
        fun from(value: String?): OledClockThemeColorMode =
            entries.firstOrNull { it.preferenceValue == value } ?: DEFAULT
    }
}

internal enum class OledClockSecondaryTextMode(val preferenceValue: String, @param:StringRes val label: Int) {
    FOLLOW_PLAYBACK("follow_playback", R.string.oled_clock_secondary_text_follow),
    TRANSLATION("translation", R.string.lyric_text_display_mode_translation),
    ROMANIZATION("romanization", R.string.lyrics_playback_romanization),
    BOTH("both", R.string.oled_clock_secondary_text_both),
    NONE("none", R.string.oled_clock_secondary_text_none);

    companion object {
        fun from(value: String?): OledClockSecondaryTextMode =
            entries.firstOrNull { it.preferenceValue == value } ?: FOLLOW_PLAYBACK
    }
}

internal data class OledClockConfig(
    val brightnessPercent: Int = 40,
    val analogClock: Boolean = false,
    val themeColorMode: OledClockThemeColorMode = OledClockThemeColorMode.DEFAULT,
    val customColorArgb: Int = LyricsPlaybackOledClockPreferences.DEFAULT_CUSTOM_COLOR,
    val secondaryTextMode: OledClockSecondaryTextMode = OledClockSecondaryTextMode.FOLLOW_PLAYBACK,
)

internal object LyricsPlaybackOledClockPreferences {
    const val BrightnessSettingKey = "key_fullscreen_playback_oled_brightness"
    val brightnessRange = 10..100
    val brightnessSteps = (brightnessRange.last - brightnessRange.first) / 5 - 1

    fun setBrightness(prefs: SharedPreferences, percent: Int) {
        prefs.edit { putInt(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_BRIGHTNESS, percent.coerceIn(brightnessRange)) }
    }

    const val ClockStyleSettingKey = "key_fullscreen_playback_oled_clock_style"
    const val ThemeColorSettingKey = "key_fullscreen_playback_oled_theme_color"
    const val CustomColorSettingKey = "key_fullscreen_playback_oled_custom_color"
    const val SecondaryTextSettingKey = "key_fullscreen_playback_oled_secondary_text"
    const val DEFAULT_CUSTOM_COLOR: Int = 0xFFE08840.toInt()

    private val observedKeys = setOf(
        AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_BRIGHTNESS,
        AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_ANALOG_CLOCK,
        AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_THEME_COLOR_MODE,
        AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_CUSTOM_COLOR,
        AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_SECONDARY_TEXT,
    )

    fun read(prefs: SharedPreferences): OledClockConfig = OledClockConfig(
        brightnessPercent = prefs.getInt(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_BRIGHTNESS, 40).coerceIn(brightnessRange),
        analogClock = prefs.getBoolean(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_ANALOG_CLOCK, false),
        themeColorMode = OledClockThemeColorMode.from(
            prefs.getString(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_THEME_COLOR_MODE, null),
        ),
        customColorArgb = prefs.getInt(
            AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_CUSTOM_COLOR,
            DEFAULT_CUSTOM_COLOR,
        ),
        secondaryTextMode = OledClockSecondaryTextMode.from(
            prefs.getString(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_SECONDARY_TEXT, null),
        ),
    )

    @Composable
    fun observe(prefs: SharedPreferences): OledClockConfig {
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

    fun setAnalogClock(prefs: SharedPreferences, analogClock: Boolean) {
        prefs.edit { putBoolean(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_ANALOG_CLOCK, analogClock) }
    }

    fun setThemeColorMode(prefs: SharedPreferences, mode: OledClockThemeColorMode) {
        prefs.edit { putString(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_THEME_COLOR_MODE, mode.preferenceValue) }
    }

    fun setCustomColor(prefs: SharedPreferences, argb: Int) {
        prefs.edit { putInt(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_CUSTOM_COLOR, argb) }
    }

    fun setSecondaryTextMode(prefs: SharedPreferences, mode: OledClockSecondaryTextMode) {
        prefs.edit { putString(AppPreferences.Keys.FULLSCREEN_PLAYBACK_OLED_SECONDARY_TEXT, mode.preferenceValue) }
    }
}
