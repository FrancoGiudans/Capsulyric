/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

internal data class OledBrightness(val window: Float, val content: Float)

internal fun resolveOledBrightness(original: Float, manualLevel: Int?, percent: Int): OledBrightness {
    val limit = percent.coerceIn(LyricsPlaybackOledClockPreferences.brightnessRange) / 100f
    return when {
        original >= 0f -> OledBrightness(minOf(original, limit), 1f)
        // An override would disable automatic brightness and could brighten a dark screen.
        manualLevel == null || manualLevel !in 0..255 -> OledBrightness(original, limit)
        manualLevel > limit * 255f -> OledBrightness(limit, 1f)
        else -> OledBrightness(original, 1f)
    }
}

@Composable
internal fun rememberOledBrightnessScale(percent: Int): Float {
    val activity = LocalActivity.current ?: return percent / 100f
    val window = activity.window
    var scale by remember(window) { mutableFloatStateOf(percent / 100f) }
    DisposableEffect(window, percent) {
        val resolver = activity.contentResolver
        val original = window.attributes.screenBrightness
        fun setWindowBrightness(value: Float) {
            val attributes = window.attributes
            if (attributes.screenBrightness != value) {
                attributes.screenBrightness = value
                window.attributes = attributes
            }
        }
        var active = true
        fun update() {
            if (!active) return
            val mode = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, -1)
            val manual = if (mode == Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) {
                Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
            } else null
            val brightness = resolveOledBrightness(original, manual, percent)
            setWindowBrightness(brightness.window)
            scale = brightness.content
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = update()
        }
        for (key in listOf(Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS)) {
            resolver.registerContentObserver(Settings.System.getUriFor(key), false, observer)
        }
        update()
        onDispose {
            active = false
            resolver.unregisterContentObserver(observer)
            setWindowBrightness(original)
        }
    }
    return scale
}
