/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.mediacontrol.miuix

import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.feature.customsettings.miuix.MiuixEditableColorSection
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.preference.BlurOverlayDropdownPreference
import com.example.islandlyrics.ui.miuix.reorderable.MiuixBlurReorderablePanel
import com.example.islandlyrics.ui.miuix.reorderable.MiuixReorderableListItem
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MiuixMediaControlSettings(
    prefs: SharedPreferences,
    settingModifier: @Composable (String) -> Modifier = { Modifier },
    onOpenTopMenuSheet: () -> Unit,
) {
    val config = MiuixMediaControlPreferences.observe(prefs)
    val isHyperOsSupported = remember { RomUtils.isHyperOsVersionAtLeast(3, 0, 300) }
    val availableActions = remember(isHyperOsSupported) {
        MediaControlQuickAction.availableEntries(isHyperOsSupported)
    }

    SwitchPreference(
        title = stringResource(R.string.settings_media_control_top_menu),
        summary = stringResource(R.string.settings_media_control_top_menu_desc),
        checked = config.topMenuEnabled,
        modifier = settingModifier("key_media_control_top_menu"),
        onCheckedChange = { enabled ->
            MiuixMediaControlPreferences.setTopMenuEnabled(prefs, enabled)
        },
    )

    if (config.topMenuEnabled) {
        val displayedItems = config.topMenuItems.filter { it in availableActions }
        val summaryLabels = displayedItems.map { stringResource(it.labelRes) }
        ArrowPreference(
            title = stringResource(R.string.settings_media_control_top_menu_items),
            summary = summaryLabels.joinToString(" · "),
            modifier = settingModifier("key_media_control_top_menu_items"),
            endActions = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    displayedItems.forEach { action ->
                        MediaControlQuickActionIcon(
                            action = action,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            compact = true,
                        )
                    }
                }
            },
            onClick = onOpenTopMenuSheet,
        )
    }

    MiuixColorSettingSection(
        switchTitle = stringResource(R.string.settings_media_control_lyric_color),
        switchSummary = stringResource(R.string.settings_media_control_lyric_color_desc),
        switchKey = "key_media_control_lyric_color",
        sourceTitle = stringResource(R.string.settings_media_control_lyric_color_source),
        sourceSummary = stringResource(R.string.settings_media_control_lyric_color_source_desc),
        sourceKey = "key_media_control_lyric_color_source",
        customColorTitle = stringResource(R.string.settings_media_control_lyric_custom_color),
        customColorKey = "key_media_control_lyric_custom_color",
        enabled = config.lyricColorEnabled,
        colorSource = config.lyricColorSource,
        customColorArgb = config.lyricCustomColor,
        onEnabledChange = { MiuixMediaControlPreferences.setLyricColorEnabled(prefs, it) },
        onSourceChange = { MiuixMediaControlPreferences.setLyricColorSource(prefs, it) },
        onCustomColorChange = { MiuixMediaControlPreferences.setLyricCustomColor(prefs, it) },
        settingModifier = settingModifier,
    )

    MiuixColorSettingSection(
        switchTitle = stringResource(R.string.settings_media_control_progress_color),
        switchSummary = stringResource(R.string.settings_media_control_progress_color_desc),
        switchKey = "key_media_control_progress_color",
        sourceTitle = stringResource(R.string.settings_media_control_progress_color_source),
        sourceSummary = stringResource(R.string.settings_media_control_progress_color_source_desc),
        sourceKey = "key_media_control_progress_color_source",
        customColorTitle = stringResource(R.string.settings_media_control_progress_custom_color),
        customColorKey = "key_media_control_progress_custom_color",
        enabled = config.progressColorEnabled,
        colorSource = config.progressColorSource,
        customColorArgb = config.progressCustomColor,
        onEnabledChange = { MiuixMediaControlPreferences.setProgressColorEnabled(prefs, it) },
        onSourceChange = { MiuixMediaControlPreferences.setProgressColorSource(prefs, it) },
        onCustomColorChange = { MiuixMediaControlPreferences.setProgressCustomColor(prefs, it) },
        settingModifier = settingModifier,
    )
}

@Composable
internal fun MiuixColorSettingSection(
    switchTitle: String,
    switchSummary: String,
    switchKey: String,
    sourceTitle: String,
    sourceSummary: String,
    sourceKey: String,
    customColorTitle: String,
    customColorKey: String,
    enabled: Boolean,
    colorSource: String,
    customColorArgb: Int,
    onEnabledChange: (Boolean) -> Unit,
    onSourceChange: (String) -> Unit,
    onCustomColorChange: (Int) -> Unit,
    settingModifier: @Composable (String) -> Modifier = { Modifier },
) {
    var draftColor by remember { mutableStateOf(Color(customColorArgb)) }
    var isEditing by remember { mutableStateOf(false) }
    var snapshotColor by remember { mutableStateOf(Color(customColorArgb)) }
    LaunchedEffect(customColorArgb) {
        if (!isEditing) {
            val saved = Color(customColorArgb)
            draftColor = saved
            snapshotColor = saved
        }
    }

    val colorSourceOptions = remember {
        listOf(
            Triple(
                MediaControlColorSource.ALBUM_ART_SMART,
                R.string.settings_super_island_color_source_album_art_smart,
                R.string.settings_media_control_color_source_smart_desc,
            ),
            Triple(
                MediaControlColorSource.ALBUM_ART,
                R.string.settings_super_island_color_source_album_art,
                R.string.settings_super_island_color_source_album_art_desc,
            ),
            Triple(
                MediaControlColorSource.CUSTOM,
                R.string.settings_super_island_color_source_custom,
                R.string.settings_super_island_color_source_custom_desc,
            ),
        )
    }

    SwitchPreference(
        title = switchTitle,
        summary = switchSummary,
        checked = enabled,
        modifier = settingModifier(switchKey),
        onCheckedChange = { checked ->
            if (!checked && isEditing) {
                draftColor = snapshotColor
                isEditing = false
            }
            onEnabledChange(checked)
        },
    )

    if (enabled) {
        BlurOverlayDropdownPreference(
            title = sourceTitle,
            summary = sourceSummary,
            modifier = settingModifier(sourceKey),
            entry = DropdownEntry(
                items = colorSourceOptions.map { (mode, nameId, descId) ->
                    DropdownItem(
                        text = stringResource(nameId),
                        summary = stringResource(descId),
                        selected = colorSource == mode,
                        onClick = {
                            if (isEditing) {
                                draftColor = snapshotColor
                                isEditing = false
                            }
                            onSourceChange(mode)
                        },
                    )
                },
            ),
        )

        if (colorSource == MediaControlColorSource.CUSTOM) {
            MiuixEditableColorSection(
                title = customColorTitle,
                color = draftColor,
                isEditing = isEditing,
                defaultActionText = stringResource(R.string.settings_color_default),
                modifier = settingModifier(customColorKey),
                onStartEditing = {
                    snapshotColor = draftColor
                    isEditing = true
                },
                onColorChanged = { color ->
                    draftColor = color
                },
                onApply = {
                    onCustomColorChange(draftColor.toArgb())
                    snapshotColor = draftColor
                    isEditing = false
                },
                onCancel = {
                    draftColor = snapshotColor
                    isEditing = false
                },
                onUseDefault = {
                    val defaultColor = Color(MediaControlColorSource.DEFAULT_CUSTOM_COLOR)
                    draftColor = defaultColor
                    snapshotColor = defaultColor
                    onCustomColorChange(defaultColor.toArgb())
                    isEditing = false
                },
            )
        }
    }
}

@Composable
internal fun MiuixMediaControlTopMenuBottomSheet(
    show: Boolean,
    prefs: SharedPreferences,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val keepOneText = stringResource(R.string.settings_home_lyric_preview_keep_one)
    val isHyperOsSupported = remember { RomUtils.isHyperOsVersionAtLeast(3, 0, 300) }
    val availableActions = remember(isHyperOsSupported) {
        MediaControlQuickAction.availableEntries(isHyperOsSupported)
    }
    val config = MiuixMediaControlPreferences.observe(prefs)
    val persistedItems = config.topMenuItems

    var itemOrder by remember {
        mutableStateOf(MediaControlQuickAction.orderForEditing(persistedItems, isHyperOsSupported))
    }
    var selectedItems by remember {
        mutableStateOf(MediaControlQuickAction.selectedForEditing(persistedItems, isHyperOsSupported))
    }

    LaunchedEffect(show, persistedItems, availableActions) {
        if (show) {
            itemOrder = MediaControlQuickAction.orderForEditing(persistedItems, isHyperOsSupported)
            selectedItems = MediaControlQuickAction.selectedForEditing(persistedItems, isHyperOsSupported)
        }
    }

    MiuixBlurBottomSheet(
        show = show,
        title = stringResource(R.string.settings_media_control_top_menu_items),
        onDismissRequest = onDismiss,
        startAction = {
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(R.string.backup_dialog_cancel),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            }
        },
        endAction = {
            IconButton(
                onClick = {
                    val committed = MediaControlQuickAction.mergeEditedSelection(
                        persisted = persistedItems,
                        editedVisibleSelected = itemOrder.filter { it in selectedItems },
                        isHyperOsSupported = isHyperOsSupported,
                    )
                    MiuixMediaControlPreferences.setTopMenuItems(prefs, committed)
                    onDismiss()
                },
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = stringResource(R.string.backup_dialog_confirm),
                    tint = MiuixTheme.colorScheme.primary,
                )
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.settings_media_control_top_menu_items_desc),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            MiuixBlurReorderablePanel(
                items = itemOrder.map { action ->
                    val isSelected = action in selectedItems
                    MiuixReorderableListItem(
                        id = action.preferenceValue,
                        title = stringResource(action.labelRes),
                        checked = isSelected,
                        leadingContent = {
                            MediaControlQuickActionIcon(
                                action = action,
                                tint = if (isSelected) {
                                    MiuixTheme.colorScheme.onSurface
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceVariantActions
                                },
                            )
                        },
                    )
                },
                onMove = { from, to ->
                    val updatedOrder = itemOrder.toMutableList().apply { add(to, removeAt(from)) }
                    itemOrder = updatedOrder
                    selectedItems = updatedOrder.filter { it in selectedItems }
                },
                onCheckedChange = { id, checked ->
                    val target = MediaControlQuickAction.fromPreference(id) ?: return@MiuixBlurReorderablePanel
                    if (checked) {
                        selectedItems = itemOrder.filter { it == target || it in selectedItems }
                    } else {
                        if (selectedItems.size <= 1) {
                            Toast.makeText(context, keepOneText, Toast.LENGTH_SHORT).show()
                            return@MiuixBlurReorderablePanel
                        }
                        selectedItems = selectedItems - target
                    }
                },
                onReset = {
                    itemOrder = availableActions
                    selectedItems = availableActions
                },
                resetLabel = stringResource(R.string.online_lyric_debug_reset_order),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun MediaControlQuickActionIcon(
    action: MediaControlQuickAction,
    tint: Color,
    compact: Boolean = false,
) {
    when (action) {
        MediaControlQuickAction.REMATCH -> Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (compact) 15.dp else 18.dp),
        )
        MediaControlQuickAction.DESKTOP_LYRICS -> Icon(
            painter = painterResource(R.drawable.ic_desktop_lyrics),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (compact) 16.dp else 19.dp),
        )
        MediaControlQuickAction.OPEN_APP -> Box(
            modifier = Modifier.size(if (compact) 18.dp else 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.mipmap.ic_launcher_monochrome),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.requiredSize(if (compact) 22.dp else 28.dp),
            )
        }
        MediaControlQuickAction.MIPLAY -> Icon(
            painter = painterResource(R.drawable.ic_miplay),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(if (compact) 16.dp else 19.dp),
        )
    }
}
