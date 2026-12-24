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

package com.example.islandlyrics.feature.customsettings.material

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.customsettings.FloatingLyricsSettingsState
import com.example.islandlyrics.feature.customsettings.rememberFloatingLyricsSettings
import com.example.islandlyrics.feature.lastfm.material.MaterialSegments
import com.example.islandlyrics.feature.settings.material.SettingsSectionHeader
import com.example.islandlyrics.feature.settings.material.SettingsSwitchItem
import com.example.islandlyrics.feature.settings.material.SettingsTextItem
import com.example.islandlyrics.ui.adaptive.AdaptiveReadableBox
import com.example.islandlyrics.ui.adaptive.AdaptiveTwoPane
import com.example.islandlyrics.ui.material.SettingsSlider
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu
import com.example.islandlyrics.ui.material.rememberExpandedOnlySheetState
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsNeighborAlignment
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsRecovery
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsSettingsPreview
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextMode
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextWeight
import com.example.islandlyrics.ui.theme.material.MaterialExpressiveGroup

@Composable
fun FloatingLyricsSettingsSubScreen(
    prefs: SharedPreferences,
    settingModifier: @Composable (String) -> Modifier = { Modifier },
    twoPanePreview: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(),
    footerContent: (@Composable () -> Unit)? = null,
) {
    val state = rememberFloatingLyricsSettings(prefs)
    val previewContent: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier, contentAlignment = Alignment.Center) {
            FloatingLyricsSettingsPreview(
                style = state.previewStyle,
                display = state.display,
                wordAnimationHighFps = state.highFps,
                useMiuix = false
            )
        }
    }

    val settingsContent: @Composable () -> Unit = {
        MaterialExpressiveGroup {
            item {
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_floating_lyrics_enabled),
                    subtitle = stringResource(R.string.settings_floating_lyrics_enabled_desc),
                    checked = state.enabled,
                    modifier = settingModifier("key_floating_lyrics_enabled"),
                    onCheckedChange = state::changeEnabled
                )
            }
        }

        SettingsSectionHeader(stringResource(R.string.settings_floating_section_window), marginTop = 16.dp)
        MaterialExpressiveGroup {
            item {
                val status = state.windowStatus()
                ListItem(
                    modifier = settingModifier("key_floating_lyrics_show"),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    content = { Text(stringResource(R.string.settings_floating_window_status)) },
                    supportingContent = { Text(stringResource(status.label)) },
                    trailingContent = {
                        status.action?.let { label ->
                            TextButton(onClick = status.onAction) { Text(stringResource(label)) }
                        }
                    }
                )
            }
            item {
                FloatingDropdown(
                    title = stringResource(R.string.settings_floating_recovery),
                    labels = FloatingLyricsRecovery.entries.map { stringResource(it.label) },
                    selected = state.recovery.ordinal,
                    modifier = settingModifier("key_floating_recovery"),
                    onSelect = state::changeRecovery
                )
            }
            item {
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_floating_keep_on_pause),
                    checked = state.keepOnPause,
                    modifier = settingModifier("key_floating_keep_on_pause"),
                    onCheckedChange = state::changeKeepOnPause
                )
            }
            item {
                ListItem(
                    modifier = settingModifier("key_floating_position_reset")
                        .clickable(role = Role.Button, onClick = state::resetPosition),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    content = { Text(stringResource(R.string.settings_floating_position_reset)) }
                )
            }
        }

        SettingsSectionHeader(stringResource(R.string.settings_floating_section_lyrics), marginTop = 16.dp)
        MaterialExpressiveGroup {
            item {
                val choices = FloatingLyricsTextMode.primaryOptions
                FloatingDropdown(
                    title = stringResource(R.string.settings_floating_primary_lyrics),
                    labels = choices.map { stringResource(it.label) },
                    selected = choices.indexOf(state.display.primary),
                    modifier = settingModifier("key_floating_primary_lyrics"),
                    onSelect = { state.changePrimary(choices[it]) }
                )
            }
            item {
                val choices = state.display.secondaryOptions
                val highlight = settingModifier("key_floating_show_second_line")
                FloatingDropdown(
                    title = stringResource(R.string.settings_floating_second_line),
                    labels = state.display.secondaryLabels.map { stringResource(it) },
                    selected = choices.indexOf(state.display.secondary),
                    modifier = if (state.display.canAlignNextLine) highlight else
                        highlight.then(settingModifier("key_floating_neighbor_alignment")),
                    onSelect = { state.changeSecondary(choices[it]) }
                )
            }
            if (state.display.canAlignNextLine) {
                item {
                    FloatingDropdown(
                        title = stringResource(R.string.settings_floating_neighbor_alignment),
                        labels = FloatingLyricsNeighborAlignment.entries.map { stringResource(it.label) },
                        selected = state.display.neighborAlignment.ordinal,
                        modifier = settingModifier("key_floating_neighbor_alignment"),
                        onSelect = state::changeAlignment
                    )
                }
            }
            item {
                val highlight = settingModifier("key_floating_word_highlight")
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_floating_word_highlight),
                    checked = state.display.wordHighlight,
                    modifier = if (state.display.wordHighlight) highlight else
                        highlight.then(settingModifier("key_floating_word_animation_fps")),
                    onCheckedChange = state::changeHighlight
                )
            }
            if (state.display.wordHighlight) {
                item {
                    FloatingDropdown(
                        title = stringResource(R.string.settings_floating_word_animation_fps),
                        labels = listOf(30, 60).map { stringResource(R.string.settings_floating_word_animation_fps_value, it) },
                        selected = if (state.highFps) 1 else 0,
                        modifier = settingModifier("key_floating_word_animation_fps"),
                        onSelect = state::changeFps
                    )
                }
            }
        }

        SettingsSectionHeader(stringResource(R.string.settings_floating_section_appearance), marginTop = 16.dp)
        MaterialExpressiveGroup {
            item {
                FloatingSheetLink(
                    title = stringResource(R.string.settings_floating_font_settings),
                    summary = state.fontSummary(),
                    modifier = settingModifier("key_floating_font_settings"),
                    onClick = { state.showFont = true }
                )
            }
            item {
                FloatingSheetLink(
                    title = stringResource(R.string.settings_floating_text_color),
                    summary = state.colorSummary(),
                    swatch = if (state.style.followAlbumColor) null else Color(state.style.baseTextColor),
                    modifier = settingModifier("key_floating_follow_album_color"),
                    onClick = state::editColor
                )
            }
            item {
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_floating_text_stroke),
                    checked = state.style.enableTextStroke,
                    modifier = settingModifier("key_floating_text_stroke"),
                    onCheckedChange = state::changeStroke
                )
            }
            item {
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_floating_show_album_art),
                    checked = state.style.showAlbumArt,
                    modifier = settingModifier("key_floating_show_album_art"),
                    onCheckedChange = state::changeCover
                )
            }
            item {
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_floating_text_background),
                    checked = state.style.enableTextBackground,
                    modifier = settingModifier("key_floating_text_background"),
                    onCheckedChange = state::changeBackground
                )
            }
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
                    start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                    end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp
                ),
            startPane = {
                previewContent(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            top = contentPadding.calculateTopPadding() + 12.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp
                        )
                )
            },
            endPane = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            top = contentPadding.calculateTopPadding() + 12.dp,
                            bottom = contentPadding.calculateBottomPadding() + 24.dp
                        )
                ) {
                    settingsContent()
                    footerContent?.invoke()
                }
            }
        )
    } else {
        AdaptiveReadableBox {
            Column(modifier = Modifier.fillMaxWidth()) {
                previewContent(Modifier.fillMaxWidth())
                settingsContent()
                footerContent?.invoke()
            }
        }
    }

    if (state.showFont) {
        MaterialFloatingFontSettingsSheet(
            textSizeSp = state.style.textSizeSp,
            textWeight = state.style.textWeight,
            onTextSizeChange = state::changeSize,
            onTextWeightChange = state::changeWeight,
            onDismiss = { state.showFont = false }
        )
    }
    if (state.showColor) FloatingColorSheet(state)
}

@Composable
private fun FloatingSheetLink(
    title: String,
    summary: String,
    modifier: Modifier,
    swatch: Color? = null,
    onClick: () -> Unit
) {
    ListItem(
        modifier = modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        content = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = { Text(summary) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (swatch != null) {
                    Spacer(Modifier.size(20.dp).background(swatch, CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
    )
}

@Composable
private fun FloatingDropdown(
    title: String,
    labels: List<String>,
    selected: Int,
    modifier: Modifier,
    onSelect: (Int) -> Unit
) {
    var expanded by remember(labels, selected) { mutableStateOf(false) }
    Box {
        SettingsTextItem(title = title, value = labels[selected], modifier = modifier, onClick = { expanded = true })
        MaterialBlurDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            labels.forEachIndexed { index, label ->
                val checked = index == selected
                DropdownMenuItem(
                    modifier = Modifier.semantics { this.selected = checked },
                    text = { Text(label) },
                    trailingIcon = {
                        if (checked) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                    },
                    onClick = {
                        expanded = false
                        if (!checked) onSelect(index)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialFloatingFontSettingsSheet(
    textSizeSp: Float,
    textWeight: FloatingLyricsTextWeight,
    onTextSizeChange: (Float) -> Unit,
    onTextWeightChange: (FloatingLyricsTextWeight) -> Unit,
    onDismiss: () -> Unit
) {
    var weightMenuExpanded by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            Text(
                text = stringResource(R.string.settings_floating_font_settings),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                content = {
                    Text(stringResource(R.string.settings_floating_text_size), style = MaterialTheme.typography.bodyLarge)
                },
                trailingContent = {
                    Text(
                        text = stringResource(R.string.floating_settings_text_size_value, textSizeSp.toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
            SettingsSlider(
                value = textSizeSp,
                onValueChange = onTextSizeChange,
                valueRange = 10f..32f,
                steps = 10,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            Box {
                SettingsTextItem(
                    title = stringResource(R.string.settings_floating_text_weight),
                    value = stringResource(textWeight.label),
                    onClick = { weightMenuExpanded = true }
                )
                MaterialBlurDropdownMenu(
                    expanded = weightMenuExpanded,
                    onDismissRequest = { weightMenuExpanded = false }
                ) {
                    FloatingLyricsTextWeight.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(stringResource(option.label)) },
                            onClick = {
                                onTextWeightChange(option)
                                weightMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FloatingColorSheet(state: FloatingLyricsSettingsState) {
    val dismiss = { state.showColor = false }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberExpandedOnlySheetState()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.settings_floating_text_color),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            MaterialSegments(
                labels = state.colorOptions(),
                selected = if (state.followCover) 0 else 1,
                onSelect = { state.followCover = it == 0 },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            if (state.followCover) {
                FloatingSheetActions(dismiss, state::applyColor)
            } else {
                MaterialEditableColorSection(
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
}

@Composable
private fun FloatingSheetActions(onDismiss: () -> Unit, onApply: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
    ) {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_btn_cancel)) }
        Button(onClick = onApply) { Text(stringResource(R.string.apply)) }
    }
}
