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
 *  *
 *  *
 */

package com.example.islandlyrics.feature.customsettings.miuix

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.customsettings.FloatingLyricsSettingsState
import com.example.islandlyrics.feature.customsettings.rememberFloatingLyricsSettings
import com.example.islandlyrics.feature.lastfm.miuix.MiuixSegments
import com.example.islandlyrics.ui.adaptive.AdaptiveTwoPane
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.preference.BlurOverlayDropdownPreference as SuperDropdown
import com.example.islandlyrics.ui.miuix.reorderable.MiuixBlurReorderablePanel
import com.example.islandlyrics.ui.miuix.reorderable.MiuixReorderableListItem
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsNeighborAlignment
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsRecovery
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsSettingsPreview
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextWeight
import com.example.islandlyrics.ui.overlay.floating.floatingLabel
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import kotlinx.coroutines.CoroutineScope
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.ArrowPreference as SuperArrow
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference as SuperSwitch
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
@Suppress("UNUSED_PARAMETER")
fun MiuixFloatingLyricsSettingsSubScreen(
    prefs: SharedPreferences,
    scope: CoroutineScope,
    settingModifier: @Composable (String) -> Modifier = { Modifier },
    twoPanePreview: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(),
    scrollBehavior: ScrollBehavior? = null,
    footerContent: (@Composable () -> Unit)? = null,
) {
    val state = rememberFloatingLyricsSettings(prefs)
    val previewContent: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier, contentAlignment = Alignment.Center) {
            FloatingLyricsSettingsPreview(
                style = state.previewStyle,
                display = state.previewDisplay,
                wordAnimationHighFps = state.highFps,
                useMiuix = true
            )
        }
    }

    val settingsContent: @Composable () -> Unit = {
        val card = Modifier.fillMaxWidth().padding(horizontal = if (twoPanePreview) 0.dp else 12.dp)
        Card(modifier = card) {
            SuperSwitch(
                title = stringResource(R.string.settings_floating_lyrics_enabled),
                summary = stringResource(R.string.settings_floating_lyrics_enabled_desc),
                checked = state.enabled,
                modifier = settingModifier("key_floating_lyrics_enabled"),
                onCheckedChange = state::changeEnabled
            )
        }

        SmallTitle(text = stringResource(R.string.settings_floating_section_window))
        Card(modifier = card) {
            val status = state.windowStatus()
            BasicComponent(
                title = stringResource(R.string.settings_floating_window_status),
                summary = stringResource(status.label),
                modifier = settingModifier("key_floating_lyrics_show"),
                endActions = {
                    status.action?.let { label ->
                        Text(
                            text = stringResource(label),
                            color = MiuixTheme.colorScheme.primary,
                            style = MiuixTheme.textStyles.main,
                            modifier = Modifier.clickable(role = Role.Button, onClick = status.onAction)
                                .padding(horizontal = 6.dp, vertical = 12.dp)
                        )
                    }
                }
            )
            SuperDropdown(
                title = stringResource(R.string.settings_floating_recovery),
                items = FloatingLyricsRecovery.entries.map { stringResource(it.label) },
                selectedIndex = state.recovery.ordinal,
                modifier = settingModifier("key_floating_recovery"),
                onSelectedIndexChange = state::changeRecovery
            )
            SuperSwitch(
                title = stringResource(R.string.settings_floating_keep_on_pause),
                checked = state.keepOnPause,
                modifier = settingModifier("key_floating_keep_on_pause"),
                onCheckedChange = state::changeKeepOnPause
            )
            BasicComponent(
                title = stringResource(R.string.settings_floating_position_reset),
                modifier = settingModifier("key_floating_position_reset"),
                onClick = state::resetPosition
            )
        }

        SmallTitle(text = stringResource(R.string.settings_floating_section_lyrics))
        Card(modifier = card) {
            SuperArrow(
                title = stringResource(R.string.settings_floating_mode_neighbor),
                summary = state.secondLineSummary(),
                modifier = settingModifier("key_floating_show_second_line"),
                onClick = state::editSecondLine
            )
            val highlight = settingModifier("key_floating_word_highlight")
            SuperSwitch(
                title = stringResource(R.string.settings_floating_word_highlight),
                checked = state.display.wordHighlight,
                modifier = if (state.display.wordHighlight) highlight else
                    highlight.then(settingModifier("key_floating_word_animation_fps")),
                onCheckedChange = state::changeHighlight
            )
            if (state.display.wordHighlight) {
                SuperDropdown(
                    title = stringResource(R.string.settings_floating_word_animation_fps),
                    items = listOf(30, 60).map { stringResource(R.string.settings_floating_word_animation_fps_value, it) },
                    selectedIndex = if (state.highFps) 1 else 0,
                    modifier = settingModifier("key_floating_word_animation_fps"),
                    onSelectedIndexChange = state::changeFps
                )
            }
        }

        SmallTitle(text = stringResource(R.string.settings_floating_section_text))
        Card(modifier = card) {
            SuperArrow(
                title = stringResource(R.string.settings_floating_font_settings),
                summary = state.fontSummary(),
                modifier = settingModifier("key_floating_font_settings"),
                onClick = { state.showFont = true }
            )
            SuperArrow(
                title = stringResource(R.string.settings_floating_text_color),
                summary = state.colorSummary(),
                endActions = {
                    if (!state.style.followAlbumColor) {
                        Spacer(Modifier.padding(end = 8.dp).size(20.dp)
                            .background(Color(state.style.baseTextColor), CircleShape)
                            .border(1.dp, MiuixTheme.colorScheme.outline, CircleShape))
                    }
                },
                modifier = settingModifier("key_floating_follow_album_color"),
                onClick = state::editColor
            )
            SuperSwitch(
                title = stringResource(R.string.settings_floating_text_stroke),
                checked = state.style.enableTextStroke,
                modifier = settingModifier("key_floating_text_stroke"),
                onCheckedChange = state::changeStroke
            )
        }

        SmallTitle(text = stringResource(R.string.settings_floating_section_collapsed))
        Card(modifier = card) {
            SuperSwitch(
                title = stringResource(R.string.settings_floating_compact_cover),
                checked = state.style.showAlbumArt,
                modifier = settingModifier("key_floating_show_album_art"),
                onCheckedChange = state::changeCover
            )
            SuperSwitch(
                title = stringResource(R.string.settings_floating_compact_background),
                checked = state.style.enableTextBackground,
                modifier = settingModifier("key_floating_text_background"),
                onCheckedChange = state::changeBackground
            )
        }
    }

    if (twoPanePreview) {
        val layoutDirection = LocalLayoutDirection.current
        AdaptiveTwoPane(
            startWeight = 0.40f,
            spacing = 16.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDirection) + 12.dp,
                    end = contentPadding.calculateEndPadding(layoutDirection) + 12.dp
                ),
            startPane = {
                previewContent(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            top = contentPadding.calculateTopPadding(),
                            bottom = contentPadding.calculateBottomPadding()
                        )
                )
            },
            endPane = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .let { if (scrollBehavior != null) it.miuixPageScroll(scrollBehavior) else it },
                    contentPadding = PaddingValues(
                        top = contentPadding.calculateTopPadding(),
                        bottom = contentPadding.calculateBottomPadding()
                    )
                ) {
                    item { settingsContent() }
                    if (footerContent != null) {
                        item { footerContent() }
                    }
                }
            }
        )
    } else {
        previewContent(Modifier.fillMaxWidth())
        settingsContent()
        footerContent?.invoke()
    }

    MiuixBlurBottomSheet(
        show = state.showFont,
        title = stringResource(R.string.settings_floating_font_settings),
        onDismissRequest = { state.showFont = false }
    ) {
        SliderPreference(
            title = stringResource(R.string.settings_floating_text_size),
            value = state.style.textSizeSp,
            valueText = stringResource(R.string.floating_settings_text_size_value, state.style.textSizeSp.toInt()),
            onValueChange = state::changeSize,
            valueRange = 10f..32f,
            steps = 10,
            hapticEffect = SliderDefaults.SliderHapticEffect.Step
        )
        SuperDropdown(
            title = stringResource(R.string.settings_floating_text_weight),
            items = FloatingLyricsTextWeight.entries.map { stringResource(it.label) },
            selectedIndex = state.style.textWeight.ordinal,
            renderInRootScaffold = false,
            onSelectedIndexChange = { state.changeWeight(FloatingLyricsTextWeight.entries[it]) }
        )
    }
    FloatingColorSheet(state)
    FloatingSecondLineSheet(state)
}

@Composable
private fun FloatingColorSheet(state: FloatingLyricsSettingsState) {
    val dismiss = { state.showColor = false }
    MiuixBlurBottomSheet(
        show = state.showColor,
        title = stringResource(R.string.settings_floating_text_color),
        onDismissRequest = dismiss
    ) {
        MiuixSegments(
            labels = state.colorOptions(),
            selected = if (state.followCover) 0 else 1,
            onSelect = { state.followCover = it == 0 }
        )
        if (state.followCover) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = stringResource(R.string.dialog_btn_cancel),
                    onClick = dismiss,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    text = stringResource(R.string.apply),
                    onClick = state::applyColor,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            MiuixEditableColorSection(
                title = state.colorCode,
                color = state.color,
                isEditing = true,
                defaultActionText = stringResource(R.string.settings_color_default),
                onStartEditing = state::editColor,
                onColorChanged = { state.color = it },
                onApply = state::applyColor,
                onCancel = dismiss,
                onUseDefault = state::useDefaultColor
            )
        }
    }
}

@Composable
private fun FloatingSecondLineSheet(state: FloatingLyricsSettingsState) {
    val dismiss = { state.showSecondLineSheet = false }
    MiuixBlurBottomSheet(
        show = state.showSecondLineSheet,
        title = stringResource(R.string.settings_floating_mode_neighbor),
        onDismissRequest = dismiss,
        startAction = {
            IconButton(onClick = dismiss) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(R.string.backup_dialog_cancel),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                )
            }
        },
        endAction = {
            IconButton(onClick = state::applySecondLine) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = stringResource(R.string.backup_dialog_confirm),
                    tint = MiuixTheme.colorScheme.primary
                )
            }
        }
    ) {
        val config = state.draft.config
        SuperSwitch(
            title = stringResource(R.string.settings_floating_show_second_line),
            checked = config.showSecondLine,
            onCheckedChange = state::changeSecondLine
        )
        if (config.showSecondLine) {
            BasicComponent(
                title = stringResource(R.string.settings_floating_secondary_text_mode),
                summary = stringResource(R.string.settings_floating_show_second_line_desc)
            )
            MiuixBlurReorderablePanel(
                items = state.draft.order.map { mode ->
                    MiuixReorderableListItem(
                        id = mode.preferenceValue,
                        title = stringResource(mode.floatingLabel),
                        checked = mode in config.secondaryTextModes
                    )
                },
                onMove = state::moveMode,
                onCheckedChange = { id, checked ->
                    SecondaryTextMode.from(id)?.let { state.toggleMode(it, checked) }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (config.canAlignNextLine) {
                BasicComponent(title = stringResource(R.string.settings_floating_neighbor_alignment))
                MiuixSegments(
                    labels = FloatingLyricsNeighborAlignment.entries.map { stringResource(it.label) },
                    selected = config.neighborAlignment.ordinal,
                    onSelect = state::changeAlignment
                )
            }
        }
    }
}
