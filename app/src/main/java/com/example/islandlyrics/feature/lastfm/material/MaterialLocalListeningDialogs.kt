/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 *
 * Capsulyric is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Capsulyric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.islandlyrics.feature.lastfm.material

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.lastfm.ListeningSyncOverlay
import com.example.islandlyrics.feature.settings.material.LocalMaterialRelatedSettingsNavigator
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.LocalAvatarCropPreview
import com.example.islandlyrics.feature.lastfm.firstAvatarGlyph
import com.example.islandlyrics.feature.lastfm.historyTransferCloudPlanLines
import com.example.islandlyrics.feature.lastfm.historyTransferResultLines
import com.example.islandlyrics.feature.lastfm.label
import com.example.islandlyrics.feature.lastfm.listeningCount
import com.example.islandlyrics.feature.lastfm.rememberHistoryTransferPicker
import com.example.islandlyrics.feature.lastfm.rememberLocalProfileAvatar
import com.example.islandlyrics.feature.lastfm.rememberLocalProgressEditor
import com.example.islandlyrics.integration.scrobble.HistoryTransferDirection
import com.example.islandlyrics.ui.material.blur.MaterialBlurAlertDialog
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu
import com.example.islandlyrics.ui.material.rememberExpandedOnlySheetState

@Composable
internal fun MaterialLocalRecordMenu(
    hasVariantsOrRaw: Boolean,
    onMerge: () -> Unit,
    onRename: () -> Unit,
    onShowVariants: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.local_listening_record_actions))
        }
        MaterialBlurDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_merge_action_merge_song)) },
                onClick = { expanded = false; onMerge() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_merge_action_rename)) },
                onClick = { expanded = false; onRename() },
            )
            if (hasVariantsOrRaw) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.local_merge_action_variants)) },
                    onClick = { expanded = false; onShowVariants() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_listening_delete), color = MaterialTheme.colorScheme.error) },
                onClick = { expanded = false; onDelete() },
            )
        }
    }
}

@Composable
internal fun MaterialLocalRankMenu(
    hasVariantsOrGroup: Boolean,
    onMerge: () -> Unit,
    onRename: () -> Unit,
    onShowVariants: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.local_listening_record_actions))
        }
        MaterialBlurDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_merge_action_merge_entity)) },
                onClick = { expanded = false; onMerge() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_merge_action_rename)) },
                onClick = { expanded = false; onRename() },
            )
            if (hasVariantsOrGroup) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.local_merge_action_variants)) },
                    onClick = { expanded = false; onShowVariants() },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MaterialLocalPlaybackProgressRow(state: ListeningSyncSettingsState) {
    val editor = rememberLocalProgressEditor(state)
    val label = stringResource(R.string.local_listening_progress, editor.value)
    val textAlpha = if (editor.enabled) 1f else 0.38f
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.alpha(textAlpha))
            if (state.localProgressPercent != editor.default) {
                TextButton(
                    onClick = { state.updateLocalProgressPercent(editor.default) },
                    enabled = editor.enabled,
                ) {
                    Text(stringResource(R.string.local_listening_progress_reset, editor.default))
                }
            }
        }
        Text(
            text = stringResource(R.string.local_listening_progress_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alpha(textAlpha),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { state.updateLocalProgressPercent(editor.value - 1) },
                enabled = editor.enabled && editor.value > 1,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Filled.Remove, stringResource(R.string.local_listening_progress_decrease))
            }
            val slider = remember(editor) { SliderState(editor.value.toFloat(), 97, 1f..99f) }
            slider.value = editor.value.toFloat()
            Slider(
                state = slider,
                onValueChange = editor::preview,
                onValueChangeFinished = editor::finish,
                enabled = editor.enabled,
                track = {
                    SliderDefaults.Track(
                        sliderState = it,
                        enabled = editor.enabled,
                        drawTick = { _, _ -> },
                    )
                },
                modifier = editor.sliderModifier(label).weight(1f),
            )
            IconButton(
                onClick = { state.updateLocalProgressPercent(editor.value + 1) },
                enabled = editor.enabled && editor.value < 99,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Filled.Add, stringResource(R.string.local_listening_progress_increase))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MaterialLocalListeningDialogs(state: ListeningSyncSettingsState) {
    if (state.mergeState.hasActiveDialog) {
        MaterialLocalMergeModals(state.mergeState)
        return
    }
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(state::selectLocalAvatar)
    }
    val overlay = state.overlay ?: return
    if (overlay == ListeningSyncOverlay.LOCAL_PROFILE) {
        val crop = state.localAvatarCrop
        val focusManager = LocalFocusManager.current
        val localAvatar = rememberLocalProfileAvatar(state.localAvatarRevision)
        val previewInitial = firstAvatarGlyph(state.localProfileNameDraft.ifBlank { state.localProfileName })
        MaterialBlurAlertDialog(
            onDismissRequest = state::dismissLocalProfile,
            properties = DialogProperties(
                dismissOnBackPress = !state.localProfileSaving,
                dismissOnClickOutside = !state.localProfileSaving,
            ),
            title = {
                Text(stringResource(if (crop == null) R.string.local_listening_profile_title
                    else R.string.local_listening_avatar_crop_title))
            },
            text = {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (crop != null) {
                        val colors = MaterialTheme.colorScheme
                        LocalAvatarCropPreview(
                            crop = crop,
                            background = colors.primaryContainer,
                            scrim = colors.scrim.copy(alpha = 0.62f),
                            outline = colors.onPrimaryContainer,
                            enabled = !state.localProfileSaving,
                        )
                        Text(
                            text = stringResource(R.string.local_listening_avatar_crop_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = crop::rotateClockwise, enabled = !state.localProfileSaving) {
                                Text(stringResource(R.string.local_listening_avatar_rotate))
                            }
                            TextButton(onClick = crop::reset, enabled = !state.localProfileSaving) {
                                Text(stringResource(R.string.local_listening_avatar_reset))
                            }
                        }
                        if (state.localProfileSaving) LinearProgressIndicator(Modifier.fillMaxWidth())
                        state.localProfileError?.let { errorRes ->
                            Text(stringResource(errorRes), color = colors.error, style = MaterialTheme.typography.bodySmall)
                        }
                        return@Column
                    }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                if (previewInitial != null || localAvatar != null) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            localAvatar != null -> Image(
                                bitmap = localAvatar,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            previewInitial != null -> Text(
                                text = previewInitial,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                            else -> Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus()
                                pickAvatar.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !state.localProfileSaving,
                        ) {
                            Text(stringResource(R.string.local_listening_avatar_choose))
                        }
                        if (localAvatar != null) {
                            TextButton(
                                onClick = state::clearLocalAvatar,
                                enabled = !state.localProfileSaving,
                            ) {
                                Text(
                                    stringResource(R.string.local_listening_avatar_remove),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    if (state.localProfileSaving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    state.localProfileError?.let { errorRes ->
                        Text(
                            text = stringResource(errorRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = state.localProfileNameDraft,
                        onValueChange = { state.localProfileNameDraft = it },
                        label = { Text(stringResource(R.string.local_listening_username_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.local_listening_username_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = state::dismissLocalProfile, enabled = !state.localProfileSaving) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = if (crop == null) state::saveLocalProfileName else state::saveLocalAvatarCrop,
                    enabled = !state.localProfileSaving,
                ) {
                    Text(stringResource(if (crop == null) android.R.string.ok else R.string.local_listening_avatar_apply))
                }
            },
        )
        return
    }
    if (overlay == ListeningSyncOverlay.LOCAL_SETTINGS) {
        val context = LocalContext.current
        val summary = state.mergeState.summary
        val mergeSubtitle = if (summary.manualGroupCount > 0 || summary.suggestionCount > 0) {
            stringResource(R.string.local_merge_summary, summary.manualGroupCount, summary.suggestionCount)
        } else stringResource(R.string.local_merge_summary_empty)
        ModalBottomSheet(
            onDismissRequest = state::closeOverlay,
            sheetState = rememberExpandedOnlySheetState(),
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Text(stringResource(R.string.local_listening_settings),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
                val localAvatar = rememberLocalProfileAvatar(state.localAvatarRevision)
                val avatarInitial = firstAvatarGlyph(state.localProfileName)
                ListItem(
                    modifier = Modifier.clickable(enabled = !state.busy, role = Role.Button) {
                        state.openLocalProfile(returnToSettings = true)
                    },
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (avatarInitial != null || localAvatar != null) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                localAvatar != null -> Image(
                                    bitmap = localAvatar,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                avatarInitial != null -> Text(
                                    text = avatarInitial,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                )
                                else -> Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    content = { Text(stringResource(R.string.local_listening_profile_title)) },
                    supportingContent = {
                        Text(state.localProfileName ?: stringResource(R.string.local_listening_profile_summary_default))
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                ListItem(
                    content = { Text(stringResource(R.string.local_listening_enable)) },
                    supportingContent = state.deviceHint?.let { { Text(stringResource(it)) } },
                    trailingContent = { Switch(state.localSelected, state::setLocalRecording) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                MaterialLocalPlaybackProgressRow(state)
                ListItem(
                    content = { Text(stringResource(R.string.local_listening_auto_normalize)) },
                    supportingContent = { Text(stringResource(R.string.local_listening_auto_normalize_summary)) },
                    trailingContent = { Switch(state.localAutoNormalize, state::updateLocalAutoNormalize, enabled = !state.busy) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                ListItem(
                    content = { Text(stringResource(R.string.local_listening_split_artists)) },
                    supportingContent = { Text(stringResource(R.string.local_listening_split_artists_summary)) },
                    trailingContent = { Switch(state.localSplitArtists, state::updateLocalSplitArtists, enabled = !state.busy) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                ListItem(
                    modifier = Modifier.clickable(role = Role.Button) { state.openLocalMergeManager() },
                    content = { Text(stringResource(R.string.local_merge_manage)) },
                    supportingContent = { Text(mergeSubtitle) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                val relatedNavigate = LocalMaterialRelatedSettingsNavigator.current
                ListItem(
                    modifier = Modifier.clickable(role = Role.Button) {
                        state.closeOverlay()
                        if (relatedNavigate != null) {
                            relatedNavigate(SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES))
                        } else {
                            state.openPlayerPermissions(context)
                        }
                    },
                    content = { Text(stringResource(R.string.listening_sync_player_permissions)) },
                    supportingContent = { Text(stringResource(R.string.local_listening_players_hint)) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                ListItem(
                    content = { Text(stringResource(R.string.history_transfer_title)) },
                    supportingContent = {
                        Text(stringResource(R.string.local_listening_transfer_summary, stringResource(R.string.settings_backup_header)))
                    },
                    modifier = Modifier.clickable(enabled = !state.busy, role = Role.Button, onClick = state::openTransfer),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                Text(stringResource(R.string.local_listening_data_help),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = state::requestLocalClear, enabled = state.canClearLocal,
                    modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.local_listening_clear),
                        color = if (state.canClearLocal) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        return
    }

    val confirm = state.localConfirmation ?: return
    val showKeepRules = overlay == ListeningSyncOverlay.LOCAL_CLEAR_CONFIRM
    MaterialBlurAlertDialog(
        title = { Text(stringResource(confirm.title)) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(confirm.description())
                if (showKeepRules) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).clickable {
                            state.keepMergeRulesOnClear = !state.keepMergeRulesOnClear
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = state.keepMergeRulesOnClear, onCheckedChange = { state.keepMergeRulesOnClear = it })
                        Text(stringResource(R.string.local_listening_keep_merge_rules), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        onDismissRequest = state::closeOverlay,
        dismissButton = { TextButton(onClick = state::closeOverlay) { Text(stringResource(android.R.string.cancel)) } },
        confirmButton = {
            TextButton(onClick = confirm.onConfirm) {
                Text(stringResource(confirm.action),
                    color = if (confirm.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
    )
}

@Composable
internal fun MaterialHistoryTransferDialogs(state: ListeningSyncSettingsState) {
    val context = LocalContext.current
    val pickFiles = rememberHistoryTransferPicker(state)
    val direction = state.transferDirection
    if (direction == null) {
        MaterialBlurAlertDialog(
            onDismissRequest = state::dismissTransfer,
            title = { Text(stringResource(R.string.history_transfer_title)) },
            text = {
                Column {
                    for (option in state.platform.historyTransferOptions) {
                        TextButton(
                            onClick = { state.selectTransferDirection(option.direction) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(option.label)) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = state::dismissTransfer) { Text(stringResource(android.R.string.cancel)) }
            },
        )
        return
    }

    val isApple = direction == HistoryTransferDirection.APPLE_TO_DEVICE
    val error = state.transferError
    val plan = state.transferCloudPlan
    MaterialBlurAlertDialog(
        onDismissRequest = { if (!state.transferBusy) state.dismissTransfer() },
        properties = DialogProperties(
            dismissOnBackPress = !state.transferBusy,
            dismissOnClickOutside = !state.transferBusy,
        ),
        title = { Text(stringResource(state.transferDialogTitle())) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    state.transferBusy -> {
                        val progress = state.transferProgress
                        Text(stringResource(progress?.phase?.label() ?: R.string.history_transfer_working))
                        Spacer(Modifier.height(4.dp))
                        val fraction = progress?.fraction
                        if (fraction == null) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                        }
                        val total = progress?.total?.takeIf { it > 0 }
                        if (total != null) {
                            Text(
                                text = stringResource(
                                    R.string.history_transfer_progress_count,
                                    listeningCount(progress.processed.toLong()),
                                    listeningCount(total.toLong()),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    state.transferResult != null -> {
                        historyTransferResultLines(state).forEachIndexed { index, line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (index == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    error != null -> {
                        Text(stringResource(error), style = MaterialTheme.typography.bodyMedium)
                    }
                    plan != null -> {
                        historyTransferCloudPlanLines(plan).forEachIndexed { index, line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (index <= 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    state.transferNeedsAccount -> {
                        Text(stringResource(R.string.history_transfer_account_required), style = MaterialTheme.typography.bodyMedium)
                    }
                    state.transferNeedsConsent -> {
                        Text(stringResource(R.string.history_transfer_consent), style = MaterialTheme.typography.bodyMedium)
                    }
                    isApple -> {
                        Text(stringResource(R.string.history_transfer_apple_guide_intro), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = stringResource(R.string.history_transfer_apple_guide_steps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { state.openApplePrivacyPage(context) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.history_transfer_apple_request_data))
                        }
                    }
                }
            }
        },
        confirmButton = {
            when {
                state.transferBusy -> {
                    TextButton(onClick = state::cancelTransfer) { Text(stringResource(android.R.string.cancel)) }
                }
                state.transferResult != null -> {
                    TextButton(onClick = state::finishTransfer) { Text(stringResource(R.string.lab_lyricify_import_done)) }
                }
                error != null -> {
                    TextButton(onClick = if (isApple) pickFiles else state::retryTransfer) {
                        Text(stringResource(if (isApple) R.string.history_transfer_reselect_file else R.string.history_transfer_retry))
                    }
                }
                plan != null -> {
                    TextButton(onClick = state::confirmTransfer) { Text(stringResource(R.string.history_transfer_start_upload)) }
                }
                state.transferNeedsAccount -> {
                    TextButton(onClick = state::openTransferAccount) { Text(stringResource(R.string.history_transfer_open_account)) }
                }
                state.transferNeedsConsent -> {
                    TextButton(onClick = state::allowAndContinueTransfer) { Text(stringResource(R.string.history_transfer_allow)) }
                }
                isApple -> {
                    TextButton(onClick = pickFiles) { Text(stringResource(R.string.history_transfer_files)) }
                }
            }
        },
        dismissButton = {
            if (!state.transferBusy && state.transferResult == null) {
                TextButton(onClick = state::dismissTransfer) { Text(stringResource(android.R.string.cancel)) }
            }
        },
    )
}
