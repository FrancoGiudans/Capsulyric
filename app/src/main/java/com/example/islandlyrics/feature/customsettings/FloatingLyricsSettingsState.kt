/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.customsettings

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.LabFeatureManager
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsDisplayConfig
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsNeighborAlignment
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsPlayback
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsRecovery
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsRenderer
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsStyleStore
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextWeight
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsVisibility
import com.example.islandlyrics.ui.overlay.floating.floatingLabel
import com.example.islandlyrics.ui.overlay.floating.rememberFloatingLyricsPermissionAction
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode

/** Keep unchecked rows in place while dragging. Only checked rows are saved, in visual order. */
internal data class SecondLineDraft(
    val config: FloatingLyricsDisplayConfig,
    val order: List<SecondaryTextMode> = (config.secondaryTextModes + SecondaryTextMode.entries).distinct()
) {
    fun move(from: Int, to: Int): SecondLineDraft {
        val reordered = order.toMutableList().apply { add(to, removeAt(from)) }
        return copy(
            order = reordered,
            config = config.copy(secondaryTextModes = reordered.filter { it in config.secondaryTextModes })
        )
    }

    fun toggle(mode: SecondaryTextMode, checked: Boolean): SecondLineDraft? {
        val selected = order.filter { if (it == mode) checked else it in config.secondaryTextModes }
        return if (selected.isEmpty()) null else copy(config = config.copy(secondaryTextModes = selected))
    }
}

internal data class FloatingWindowStatus(
    @param:StringRes val label: Int,
    @param:StringRes val action: Int? = null,
    val onAction: () -> Unit = {}
)

internal class FloatingLyricsSettingsState(
    private val context: Context,
    private val prefs: SharedPreferences,
    private val enable: () -> Unit,
    private val restore: () -> Unit
) {
    private val styleStore = FloatingLyricsStyleStore(context)
    var style by mutableStateOf(styleStore.style)
        private set
    var display by mutableStateOf(FloatingLyricsDisplayConfig.from(prefs))
        private set
    var enabled by mutableStateOf(LabFeatureManager.isFloatingLyricsEnabled(prefs))
        private set
    var keepOnPause by mutableStateOf(prefs.getBoolean(FloatingLyricsVisibility.KEEP_ON_PAUSE, false))
        private set
    var recovery by mutableStateOf(FloatingLyricsVisibility.readRecovery(prefs))
        private set
    var highFps by mutableStateOf(LabFeatureManager.isFloatingWordHighFpsEnabled(prefs))
        private set
    private var serviceEnabled by mutableStateOf(prefs.getBoolean("service_enabled", true))
    private var hasPermission by mutableStateOf(Settings.canDrawOverlays(context))

    var showFont by mutableStateOf(false)
    var showColor by mutableStateOf(false)
    var followCover by mutableStateOf(style.followAlbumColor)
    var color by mutableStateOf(Color(style.baseTextColor))
    var showSecondLineSheet by mutableStateOf(false)
    var draft by mutableStateOf(SecondLineDraft(display))
        private set

    val previewStyle get() = if (showColor) {
        style.copy(followAlbumColor = followCover, baseTextColor = color.toArgb())
    } else style
    val previewDisplay get() = if (showSecondLineSheet) draft.config.copy(wordHighlight = display.wordHighlight) else display

    // The overlay quick settings can change the same preferences while this page stays open.
    val listener = SharedPreferences.OnSharedPreferenceChangeListener { source, key ->
        when (key) {
            LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED -> enabled = LabFeatureManager.isFloatingLyricsEnabled(source)
            LabFeatureManager.KEY_FLOATING_WORD_HIGH_FPS_ENABLED -> highFps = LabFeatureManager.isFloatingWordHighFpsEnabled(source)
            "service_enabled" -> serviceEnabled = source.getBoolean(key, true)
            FloatingLyricsVisibility.RECOVERY, FloatingLyricsVisibility.RESUME_NEXT_TRACK ->
                recovery = FloatingLyricsVisibility.readRecovery(source)
            FloatingLyricsVisibility.KEEP_ON_PAUSE -> keepOnPause = source.getBoolean(key, false)
            FloatingLyricsRenderer.PREF_SHOW_NEIGHBOR_LINE, FloatingLyricsRenderer.PREF_SECONDARY_TEXT_MODES,
            FloatingLyricsRenderer.PREF_NEIGHBOR_ALIGNMENT, FloatingLyricsRenderer.PREF_DISPLAY_MODE,
            FloatingLyricsRenderer.PREF_WORD_HIGHLIGHT -> display = FloatingLyricsDisplayConfig.from(source)
            FloatingLyricsRenderer.PREF_TEXT_COLOR, FloatingLyricsRenderer.PREF_FOLLOW_ALBUM_COLOR,
            FloatingLyricsRenderer.PREF_SHOW_ALBUM_ART, FloatingLyricsRenderer.PREF_TEXT_STROKE,
            FloatingLyricsRenderer.PREF_TEXT_BACKGROUND, FloatingLyricsRenderer.PREF_TEXT_SIZE,
            FloatingLyricsRenderer.PREF_TEXT_WEIGHT -> style = styleStore.reload()
        }
    }

    fun refreshPermission() { hasPermission = Settings.canDrawOverlays(context) }

    fun changeEnabled(value: Boolean) {
        if (value) enable() else LabFeatureManager.setFloatingLyricsEnabled(context, false)
    }

    @Composable
    fun windowStatus(): FloatingWindowStatus {
        val session by FloatingLyricsVisibility.session.collectAsState()
        return when {
            !enabled -> FloatingWindowStatus(R.string.settings_floating_recover_off)
            !hasPermission -> FloatingWindowStatus(
                R.string.floating_lyrics_grant_perm_summary, R.string.floating_lyrics_grant_perm, restore
            )
            session.isHidden -> FloatingWindowStatus(
                R.string.settings_floating_hidden, R.string.settings_floating_restore, restore
            )
            !serviceEnabled -> FloatingWindowStatus(R.string.settings_floating_service_off)
            FloatingLyricsRenderer.windowAttached -> FloatingWindowStatus(
                R.string.settings_floating_visible, R.string.settings_floating_hide
            ) { FloatingLyricsVisibility.hide(prefs) }
            session.playback == FloatingLyricsPlayback.PLAYING -> FloatingWindowStatus(R.string.settings_floating_unavailable)
            else -> FloatingWindowStatus(R.string.settings_floating_preview_idle)
        }
    }

    @Composable
    fun secondLineSummary(): String {
        if (!display.showSecondLine) return stringResource(R.string.settings_floating_recover_off)
        val modes = display.secondaryTextModes.map { stringResource(it.floatingLabel) }.joinToString(" → ")
        return if (display.canAlignNextLine) "$modes · ${stringResource(display.neighborAlignment.label)}" else modes
    }

    @Composable
    fun fontSummary(): String {
        val size = stringResource(R.string.floating_settings_text_size_value, style.textSizeSp.toInt())
        return "$size · ${stringResource(style.textWeight.label)}"
    }

    @Composable
    fun colorSummary(): String = stringResource(
        if (style.followAlbumColor) R.string.floating_settings_color_album else R.string.floating_settings_color_custom
    )

    @Composable
    fun colorOptions() = listOf(
        stringResource(R.string.floating_settings_color_album), stringResource(R.string.floating_settings_color_custom)
    )

    val colorCode get() = "#%08X".format(color.toArgb())

    fun useDefaultColor() {
        color = Color.White
        applyColor()
    }

    fun editSecondLine() {
        draft = SecondLineDraft(display)
        showSecondLineSheet = true
    }

    fun changeSecondLine(enabled: Boolean) {
        draft = draft.copy(config = draft.config.copy(showSecondLine = enabled))
    }

    fun moveMode(from: Int, to: Int) { draft = draft.move(from, to) }

    fun toggleMode(mode: SecondaryTextMode, checked: Boolean) {
        val updated = draft.toggle(mode, checked)
        if (updated == null) {
            Toast.makeText(context, R.string.settings_home_lyric_preview_keep_one, Toast.LENGTH_SHORT).show()
        } else draft = updated
    }

    fun changeAlignment(index: Int) {
        draft = draft.copy(config = draft.config.copy(neighborAlignment = FloatingLyricsNeighborAlignment.entries[index]))
    }

    fun applySecondLine() {
        draft.config.saveSecondLine(prefs)
        showSecondLineSheet = false
    }

    fun editColor() {
        followCover = style.followAlbumColor
        color = Color(style.baseTextColor)
        showColor = true
    }

    fun applyColor() {
        prefs.edit {
            putBoolean(FloatingLyricsRenderer.PREF_FOLLOW_ALBUM_COLOR, followCover)
            if (!followCover) putInt(FloatingLyricsRenderer.PREF_TEXT_COLOR, color.toArgb())
        }
        showColor = false
    }

    fun changeRecovery(index: Int) {
        prefs.edit { putString(FloatingLyricsVisibility.RECOVERY, FloatingLyricsRecovery.entries[index].value) }
    }

    fun changeKeepOnPause(value: Boolean) = prefs.edit { putBoolean(FloatingLyricsVisibility.KEEP_ON_PAUSE, value) }
    fun changeHighlight(value: Boolean) = prefs.edit { putBoolean(FloatingLyricsRenderer.PREF_WORD_HIGHLIGHT, value) }
    fun changeFps(index: Int) = LabFeatureManager.setFloatingWordHighFpsEnabled(context, index == 1)
    fun changeStroke(value: Boolean) = prefs.edit { putBoolean(FloatingLyricsRenderer.PREF_TEXT_STROKE, value) }
    fun changeCover(value: Boolean) = prefs.edit { putBoolean(FloatingLyricsRenderer.PREF_SHOW_ALBUM_ART, value) }
    fun changeBackground(value: Boolean) = prefs.edit { putBoolean(FloatingLyricsRenderer.PREF_TEXT_BACKGROUND, value) }
    fun changeSize(size: Float) = prefs.edit { putFloat(FloatingLyricsRenderer.PREF_TEXT_SIZE, size) }
    fun changeWeight(weight: FloatingLyricsTextWeight) = prefs.edit { putInt(FloatingLyricsRenderer.PREF_TEXT_WEIGHT, weight.weight) }

    fun resetPosition() {
        FloatingLyricsRenderer.resetPosition(context)
        Toast.makeText(context, R.string.settings_floating_position_reset_toast, Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun rememberFloatingLyricsSettings(prefs: SharedPreferences): FloatingLyricsSettingsState {
    val context = LocalContext.current
    val enable = rememberFloatingLyricsPermissionAction { LabFeatureManager.setFloatingLyricsEnabled(context, true) }
    val restore = rememberFloatingLyricsPermissionAction {
        if (LabFeatureManager.isFloatingLyricsEnabled(prefs)) FloatingLyricsVisibility.showNow(prefs)
    }
    val state = remember(context, prefs) { FloatingLyricsSettingsState(context, prefs, enable, restore) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(state, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) state.refreshPermission()
        }
        lifecycle.addObserver(observer)
        prefs.registerOnSharedPreferenceChangeListener(state.listener)
        onDispose {
            lifecycle.removeObserver(observer)
            prefs.unregisterOnSharedPreferenceChangeListener(state.listener)
        }
    }
    return state
}
