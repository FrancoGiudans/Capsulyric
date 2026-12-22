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

package com.example.islandlyrics.feature.settings.material


import com.example.islandlyrics.ui.material.blur.MaterialBlurAlertDialog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.SettingsBackupManager.ListeningImportMode
import com.example.islandlyrics.feature.settings.BackupCategorySelection
import com.example.islandlyrics.feature.settings.createExportSelection
import com.example.islandlyrics.ui.material.rememberExpandedOnlySheetState

/**
 * Material3 dialog for selecting backup categories with per-subgroup checkboxes.
 *
 * Leaf selection: atomic categories use their category ID; expandable categories
 * use their subgroup IDs. The onConfirm callback receives a set of leaf IDs.
 */
@Composable
fun BackupCategoryDialog(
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
    val selection = remember(categories, initialSelected) { BackupCategorySelection(categories, initialSelected) }
    MaterialBlurAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                BackupCategoryContent(selection, Modifier.heightIn(max = 320.dp), listeningMode, onListeningModeChange)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selection.selected) }, enabled = selection.selected.isNotEmpty()) {
            Text(stringResource(R.string.backup_dialog_confirm))
        } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.backup_dialog_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupExportSheet(
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val selection = remember(context) { createExportSelection(context) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberExpandedOnlySheetState(),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text(stringResource(R.string.backup_dialog_export_title), style = MaterialTheme.typography.titleLarge)
            BackupCategoryContent(selection, Modifier.weight(1f, fill = false))
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.backup_dialog_cancel)) }
                Button(onClick = { onConfirm(selection.selected) }, enabled = selection.selected.isNotEmpty()) {
                    Text(stringResource(R.string.backup_dialog_confirm))
                }
            }
        }
    }
}

@Composable
private fun BackupCategoryContent(
    selection: BackupCategorySelection,
    listModifier: Modifier,
    listeningMode: ListeningImportMode? = null,
    onListeningModeChange: (ListeningImportMode) -> Unit = {},
) {
    val expanded = remember { mutableStateMapOf(BackupCategories.LISTENING_CATEGORY_ID to true) }
    Row(Modifier.fillMaxWidth().clickable { selection.toggleAll() }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        TriStateCheckbox(
            state = when {
                selection.allBulkSelected -> ToggleableState.On
                selection.anyBulkSelected -> ToggleableState.Indeterminate
                else -> ToggleableState.Off
            },
            onClick = null,
        )
        Spacer(Modifier.width(8.dp))
        Text(stringResource(if (selection.allBulkSelected) R.string.backup_dialog_deselect_all
            else R.string.backup_dialog_select_all), style = MaterialTheme.typography.bodyMedium)
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    LazyColumn(listModifier) {
        items(selection.categories, key = { it.id }) { category ->
            val hasChildren = category.subGroups.isNotEmpty()
            val isExpanded = expanded[category.id] == true
            val canSelect = !hasChildren || category.subGroups.any { !it.requiresUpgrade }
            Column {
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = canSelect) {
                        selection.setCategory(category, !selection.all(category))
                    }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasChildren) TriStateCheckbox(
                        state = when {
                            selection.all(category) -> ToggleableState.On
                            selection.any(category) -> ToggleableState.Indeterminate
                            else -> ToggleableState.Off
                        },
                        onClick = null,
                        enabled = canSelect,
                    ) else Checkbox(checked = selection.all(category), onCheckedChange = null)
                    Spacer(Modifier.width(4.dp))
                    Text(categoryLabel(category.id), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (hasChildren) FontWeight.Medium else FontWeight.Normal)
                    if (hasChildren) IconButton(onClick = { expanded[category.id] = !isExpanded }) {
                        Icon(
                            if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            stringResource(if (isExpanded) R.string.backup_dialog_collapse_category
                                else R.string.backup_dialog_expand_category),
                        )
                    }
                }
                AnimatedVisibility(isExpanded && hasChildren, enter = expandVertically(), exit = shrinkVertically()) {
                    Column(Modifier.padding(start = 32.dp)) {
                        if (category.id == BackupCategories.LISTENING_CATEGORY_ID) {
                            Text(stringResource(R.string.backup_listening_privacy), style = MaterialTheme.typography.bodySmall)
                        }
                        for (leaf in category.subGroups) {
                            Row(Modifier.fillMaxWidth().clickable(enabled = !leaf.requiresUpgrade) {
                                selection.setLeaf(leaf.id, leaf.id !in selection.selected)
                            }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(leaf.id in selection.selected, onCheckedChange = null, enabled = !leaf.requiresUpgrade)
                                Spacer(Modifier.width(4.dp))
                                Column(Modifier.weight(1f)) {
                                    val label = leaf.labelOverride ?: subGroupLabel(leaf.id)
                                    Text(leaf.itemCount?.let { stringResource(R.string.backup_listening_item_count, label, it) }
                                        ?: label, style = MaterialTheme.typography.bodySmall)
                                    if (leaf.requiresUpgrade) Text(stringResource(R.string.backup_listening_upgrade),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (category.id == BackupCategories.LISTENING_CATEGORY_ID &&
                            selection.hasListening && listeningMode != null
                        ) {
                            Text(stringResource(R.string.backup_listening_restore_mode), style = MaterialTheme.typography.titleSmall)
                            ListeningImportMode.entries.forEach { mode ->
                                Row(Modifier.fillMaxWidth().clickable(role = Role.RadioButton) {
                                    onListeningModeChange(mode)
                                }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = listeningMode == mode, onClick = null)
                                    Text(stringResource(if (mode == ListeningImportMode.Merge) R.string.backup_listening_merge
                                        else R.string.backup_listening_replace), Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    Text(stringResource(R.string.backup_dialog_selected_count, selection.selected.size, selection.totalCount),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp))
}

@Composable
fun categoryLabel(catId: String): String {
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
fun subGroupLabel(subId: String): String {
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
