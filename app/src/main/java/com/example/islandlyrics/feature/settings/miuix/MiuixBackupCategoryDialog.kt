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
 *
 *
 */

package com.example.islandlyrics.feature.settings.miuix

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.SettingsBackupManager.ListeningImportMode
import com.example.islandlyrics.feature.settings.BackupCategorySelection
import com.example.islandlyrics.feature.settings.createExportSelection
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CollapseList
import top.yukonga.miuix.kmp.icon.symbol.ExpandList
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * MIUIX-style dialog for selecting backup categories with per-subgroup checkboxes.
 */
@Composable
fun MiuixBackupCategoryDialog(
    show: Boolean,
    titleRes: Int,
    categories: List<BackupCategories.Category> = BackupCategories.ALL_CATEGORIES,
    categoryKeyCounts: Map<String, Int>? = null,
    initialSelected: Set<String> = categories.flatMap { c ->
        if (c.subGroups.isNotEmpty()) c.subGroups.map { it.id } else listOf(c.id)
    }.toSet() - BackupCategories.LISTENING_LEAVES,
    listeningMode: ListeningImportMode? = null,
    onListeningModeChange: (ListeningImportMode) -> Unit = {},
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show) return
    val selection = remember(categories, initialSelected) { BackupCategorySelection(categories, initialSelected) }
    MiuixBlurDialog(show = true, title = stringResource(titleRes), onDismissRequest = onDismiss) {
        BackupCategoryContent(selection, 320.dp, onConfirm, onDismiss, listeningMode, onListeningModeChange)
    }
}

@Composable
internal fun MiuixBackupExportSheet(
    show: Boolean,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    MiuixBlurBottomSheet(
        show = show,
        title = stringResource(R.string.backup_dialog_export_title),
        insideMargin = DpSize(12.dp, 16.dp),
        onDismissRequest = onDismiss,
    ) {
        val context = LocalContext.current
        val selection = remember(context) { createExportSelection(context) }
        val listHeight = LocalWindowInfo.current.containerDpSize.height * 0.5f
        BackupCategoryContent(selection, listHeight, onConfirm, onDismiss, useListIcons = true)
    }
}

@Composable
private fun BackupCategoryContent(
    selection: BackupCategorySelection,
    listHeight: Dp,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    listeningMode: ListeningImportMode? = null,
    onListeningModeChange: (ListeningImportMode) -> Unit = {},
    useListIcons: Boolean = false,
) {
    val expanded = remember { mutableStateMapOf(BackupCategories.LISTENING_CATEGORY_ID to true) }
    Column(Modifier.fillMaxWidth()) {
        CheckboxPreference(
            title = stringResource(if (selection.allBulkSelected) R.string.backup_dialog_deselect_all
                else R.string.backup_dialog_select_all),
            checked = selection.allBulkSelected,
            onCheckedChange = { selection.toggleAll() },
        )
        HorizontalDivider(Modifier.fillMaxWidth())
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = listHeight)) {
            items(selection.categories, key = { it.id }) { category ->
                val hasChildren = category.subGroups.isNotEmpty()
                val isExpanded = expanded[category.id] == true
                Column {
                    CheckboxPreference(
                        title = miuixCategoryLabel(category.id),
                        checked = selection.all(category),
                        enabled = !hasChildren || category.subGroups.any { !it.requiresUpgrade },
                        onCheckedChange = { selection.setCategory(category, it) },
                        endActions = if (hasChildren) {{
                            IconButton(onClick = { expanded[category.id] = !isExpanded }) {
                                val icon = when {
                                    !useListIcons -> MiuixIcons.Symbol.ExpandMore1
                                    isExpanded -> MiuixIcons.Symbol.CollapseList
                                    else -> MiuixIcons.Symbol.ExpandList
                                }
                                Icon(
                                    painter = rememberSymbolPainter(icon),
                                    contentDescription = stringResource(
                                        if (isExpanded) R.string.backup_dialog_collapse_category
                                        else R.string.backup_dialog_expand_category
                                    ),
                                    modifier = if (!useListIcons && isExpanded) Modifier.rotate(180f) else Modifier,
                                )
                            }
                        }} else null,
                    )
                    AnimatedVisibility(isExpanded && hasChildren, enter = expandVertically(), exit = shrinkVertically()) {
                        Column(Modifier.padding(start = 24.dp)) {
                            if (category.id == BackupCategories.LISTENING_CATEGORY_ID) {
                                Text(stringResource(R.string.backup_listening_privacy), Modifier.padding(horizontal = 10.dp),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            }
                            for (leaf in category.subGroups) {
                                val label = leaf.labelOverride ?: miuixSubGroupLabel(leaf.id)
                                CheckboxPreference(
                                    title = leaf.itemCount?.let { stringResource(R.string.backup_listening_item_count, label, it) }
                                        ?: label,
                                    summary = if (leaf.requiresUpgrade) stringResource(R.string.backup_listening_upgrade) else null,
                                    checked = leaf.id in selection.selected,
                                    enabled = !leaf.requiresUpgrade,
                                    onCheckedChange = { selection.setLeaf(leaf.id, it) },
                                )
                            }
                            if (category.id == BackupCategories.LISTENING_CATEGORY_ID &&
                                selection.hasListening && listeningMode != null
                            ) {
                                Text(stringResource(R.string.backup_listening_restore_mode), Modifier.padding(horizontal = 10.dp),
                                    style = MiuixTheme.textStyles.title4)
                                ListeningImportMode.entries.forEach { mode ->
                                    RadioButtonPreference(
                                        title = stringResource(if (mode == ListeningImportMode.Merge) R.string.backup_listening_merge
                                            else R.string.backup_listening_replace),
                                        selected = listeningMode == mode,
                                        onClick = { onListeningModeChange(mode) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.fillMaxWidth())
        Text(stringResource(R.string.backup_dialog_selected_count, selection.selected.size, selection.totalCount),
            color = MiuixTheme.colorScheme.onSurfaceSecondary, style = MiuixTheme.textStyles.body2,
            modifier = Modifier.padding(vertical = 12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(text = stringResource(R.string.backup_dialog_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
            TextButton(text = stringResource(R.string.backup_dialog_confirm), onClick = { onConfirm(selection.selected) },
                enabled = selection.selected.isNotEmpty(), modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary())
        }
    }
}

@Composable
fun miuixCategoryLabel(catId: String): String {
    return when (catId) {
        "capsule" -> stringResource(R.string.backup_cat_capsule)
        "notifications" -> stringResource(R.string.backup_cat_notifications)
        "appearance" -> stringResource(R.string.backup_cat_appearance)
        "general" -> stringResource(R.string.backup_cat_general)
        "parser_rules" -> stringResource(R.string.backup_cat_parser_rules)
        "lyric_cache" -> stringResource(R.string.backup_cat_lyric_cache)
        "advanced" -> stringResource(R.string.backup_cat_advanced)
        BackupCategories.LISTENING_CATEGORY_ID -> stringResource(R.string.backup_listening_category)
        "sensitive_data" -> stringResource(R.string.backup_cat_sensitive_data)
        else -> catId
    }
}

@Composable
fun miuixSubGroupLabel(subId: String): String {
    return when (subId) {
        "capsule_style" -> stringResource(R.string.backup_sub_capsule_style)
        "capsule_layout" -> stringResource(R.string.backup_sub_capsule_layout)
        "capsule_color_share" -> stringResource(R.string.backup_sub_capsule_color_share)
        "notif_behavior" -> stringResource(R.string.backup_sub_notif_behavior)
        "notif_dynamic_icon" -> stringResource(R.string.backup_sub_notif_dynamic_icon)
        "notif_floating" -> stringResource(R.string.backup_sub_notif_floating)
        "notif_appearance" -> stringResource(R.string.backup_sub_notif_appearance)
        "notif_alert" -> stringResource(R.string.backup_sub_notif_alert)
        "appearance_theme" -> stringResource(R.string.backup_sub_appearance_theme)
        "appearance_blur" -> stringResource(R.string.backup_sub_appearance_blur)
        "appearance_ui_style" -> stringResource(R.string.backup_sub_appearance_ui_style)
        "general_language" -> stringResource(R.string.backup_sub_general_language)
        "general_behavior" -> stringResource(R.string.backup_sub_general_behavior)
        "general_lyric_display" -> stringResource(R.string.backup_sub_general_lyric_display)
        "general_lastfm" -> stringResource(R.string.backup_sub_general_lastfm)
        "general_apple_music" -> stringResource(R.string.backup_sub_general_apple_music)
        "advanced_lab" -> stringResource(R.string.backup_sub_advanced_lab)
        "advanced_offline" -> stringResource(R.string.backup_sub_advanced_offline)
        "advanced_dev" -> stringResource(R.string.backup_sub_advanced_dev)
        "advanced_lyric_dir" -> stringResource(R.string.backup_sub_advanced_lyric_dir)
        "advanced_updates" -> stringResource(R.string.backup_sub_advanced_updates)
        "advanced_xmsf" -> stringResource(R.string.backup_sub_advanced_xmsf)
        "parser_all" -> stringResource(R.string.backup_sub_parser_all)
        BackupCategories.PARSER_TEMPLATE_LEAF_ID -> stringResource(R.string.backup_sub_parser_template)
        BackupCategories.LISTENING_HISTORY_LEAF_ID -> stringResource(R.string.backup_listening_history)
        BackupCategories.LISTENING_COVERS_LEAF_ID -> stringResource(R.string.listening_covers_title)
        "sensitive_lastfm" -> stringResource(R.string.backup_sub_sensitive_lastfm)
        "sensitive_listenbrainz" -> stringResource(R.string.backup_sub_sensitive_listenbrainz)
        "sensitive_apple_music" -> stringResource(R.string.backup_sub_sensitive_apple_music)
        else -> subId
    }
}

