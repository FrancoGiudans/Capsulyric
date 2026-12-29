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

package com.example.islandlyrics.feature.lastfm.miuix

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.lastfm.ListeningSyncOverlay
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.LocalAvatarCropPreview
import com.example.islandlyrics.feature.lastfm.LocalListeningConfirmation
import com.example.islandlyrics.feature.lastfm.firstAvatarGlyph
import com.example.islandlyrics.feature.lastfm.historyTransferCloudPlanLines
import com.example.islandlyrics.feature.lastfm.historyTransferResultLines
import com.example.islandlyrics.feature.lastfm.label
import com.example.islandlyrics.feature.lastfm.listeningCount
import com.example.islandlyrics.feature.lastfm.rememberHistoryTransferPicker
import com.example.islandlyrics.feature.lastfm.rememberLocalProfileAvatar
import com.example.islandlyrics.feature.lastfm.rememberLocalProgressEditor
import com.example.islandlyrics.integration.scrobble.HistoryTransferDirection
import com.example.islandlyrics.ui.miuix.blur.BlurOverlayIconDropdownMenu
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.search.LocalRelatedSettingsNavigator
import com.example.islandlyrics.ui.rememberBoundTextFieldState
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MiuixLocalRecordMenu(
    hasVariantsOrRaw: Boolean,
    onMerge: () -> Unit,
    onRename: () -> Unit,
    onShowVariants: () -> Unit,
    onDelete: () -> Unit,
) {
    val items = buildList {
        add(DropdownItem(text = stringResource(R.string.local_merge_action_merge_song), onClick = onMerge))
        add(DropdownItem(text = stringResource(R.string.local_merge_action_rename), onClick = onRename))
        if (hasVariantsOrRaw) {
            add(DropdownItem(text = stringResource(R.string.local_merge_action_variants), onClick = onShowVariants))
        }
        add(DropdownItem(text = stringResource(R.string.local_listening_delete), onClick = onDelete))
    }
    BlurOverlayIconDropdownMenu(
        entry = DropdownEntry(items = items),
        minWidth = 48.dp,
        minHeight = 48.dp,
    ) {
        Icon(rememberSymbolPainter(MiuixIcons.Symbol.More), stringResource(R.string.local_listening_record_actions))
    }
}

@Composable
internal fun MiuixLocalRankMenu(
    hasVariantsOrGroup: Boolean,
    onMerge: () -> Unit,
    onRename: () -> Unit,
    onShowVariants: () -> Unit,
) {
    val items = buildList {
        add(DropdownItem(text = stringResource(R.string.local_merge_action_merge_entity), onClick = onMerge))
        add(DropdownItem(text = stringResource(R.string.local_merge_action_rename), onClick = onRename))
        if (hasVariantsOrGroup) {
            add(DropdownItem(text = stringResource(R.string.local_merge_action_variants), onClick = onShowVariants))
        }
    }
    BlurOverlayIconDropdownMenu(
        entry = DropdownEntry(items = items),
        minWidth = 40.dp,
        minHeight = 40.dp,
    ) {
        Icon(rememberSymbolPainter(MiuixIcons.Symbol.More), stringResource(R.string.local_listening_record_actions))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MiuixLocalPlaybackProgressRow(state: ListeningSyncSettingsState) {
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
            Text(label, style = MiuixTheme.textStyles.body1, modifier = Modifier.alpha(textAlpha))
            if (state.localProgressPercent != editor.default) {
                TextButton(
                    text = stringResource(R.string.local_listening_progress_reset, editor.default),
                    onClick = { state.updateLocalProgressPercent(editor.default) },
                    enabled = editor.enabled,
                    minWidth = 0.dp,
                    minHeight = 48.dp,
                    insideMargin = PaddingValues(horizontal = 8.dp),
                    textStyle = MiuixTheme.textStyles.footnote1,
                    colors = ButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        disabledColor = Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary,
                    ),
                )
            }
        }
        Text(
            text = stringResource(R.string.local_listening_progress_summary),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.alpha(textAlpha),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            val decreaseEnabled = editor.enabled && editor.value > 1
            val increaseEnabled = editor.enabled && editor.value < 99
            val enabledTint = MiuixTheme.colorScheme.onSurface
            val disabledTint = enabledTint.copy(alpha = 0.38f)
            IconButton(
                onClick = { state.updateLocalProgressPercent(editor.value - 1) },
                enabled = decreaseEnabled,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    rememberVectorPainter(Icons.Filled.Remove),
                    stringResource(R.string.local_listening_progress_decrease),
                    tint = if (decreaseEnabled) enabledTint else disabledTint,
                )
            }
            Slider(
                value = editor.value.toFloat(),
                onValueChange = editor::preview,
                onValueChangeFinished = editor::finish,
                enabled = editor.enabled,
                valueRange = 1f..99f,
                steps = 97,
                showKeyPoints = false,
                modifier = editor.sliderModifier(label).weight(1f),
            )
            IconButton(
                onClick = { state.updateLocalProgressPercent(editor.value + 1) },
                enabled = increaseEnabled,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    rememberVectorPainter(Icons.Filled.Add),
                    stringResource(R.string.local_listening_progress_increase),
                    tint = if (increaseEnabled) enabledTint else disabledTint,
                )
            }
        }
    }
}

@Composable
internal fun MiuixLocalListeningDialogs(state: ListeningSyncSettingsState) {
    if (state.mergeState.hasActiveDialog) {
        MiuixLocalMergeModals(state.mergeState)
    }

    val context = LocalContext.current
    val related = LocalRelatedSettingsNavigator.current
    val overlay = state.overlay
    val summary = state.mergeState.summary
    val mergeSubtitle = if (summary.manualGroupCount > 0 || summary.suggestionCount > 0) {
        stringResource(R.string.local_merge_summary, summary.manualGroupCount, summary.suggestionCount)
    } else stringResource(R.string.local_merge_summary_empty)

    MiuixBlurBottomSheet(
        show = overlay == ListeningSyncOverlay.LOCAL_SETTINGS,
        title = stringResource(R.string.local_listening_settings),
        insideMargin = DpSize(16.dp, 16.dp),
        onDismissRequest = state::closeOverlay,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).exclude(WindowInsets.ime)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val localAvatar = rememberLocalProfileAvatar(state.localAvatarRevision)
            val avatarInitial = firstAvatarGlyph(state.localProfileName)
            MiuixSheetGroup {
                ArrowPreference(
                    title = stringResource(R.string.local_listening_profile_title),
                    summary = state.localProfileName ?: stringResource(R.string.local_listening_profile_summary_default),
                    enabled = !state.busy,
                    startAction = {
                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (avatarInitial != null || localAvatar != null) {
                                        MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        MiuixTheme.colorScheme.secondaryContainer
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
                                    style = MiuixTheme.textStyles.title4,
                                    color = MiuixTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                                else -> Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Music1),
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    onClick = { state.openLocalProfile(returnToSettings = true) },
                )
            }

            MiuixSheetGroup {
                SwitchPreference(
                    title = stringResource(R.string.local_listening_enable),
                    summary = state.deviceHint?.let { stringResource(it) },
                    checked = state.localSelected,
                    onCheckedChange = state::setLocalRecording,
                )
                MiuixLocalPlaybackProgressRow(state)
                ArrowPreference(
                    title = stringResource(R.string.listening_sync_player_permissions),
                    summary = stringResource(R.string.local_listening_players_hint),
                    onClick = {
                        state.closeOverlay()
                        if (related != null) related(SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES))
                        else state.openPlayerPermissions(context)
                    },
                )
            }

            MiuixSheetGroup {
                SwitchPreference(
                    title = stringResource(R.string.local_listening_auto_normalize),
                    summary = stringResource(R.string.local_listening_auto_normalize_summary),
                    checked = state.localAutoNormalize,
                    enabled = !state.busy,
                    onCheckedChange = state::updateLocalAutoNormalize,
                )
                SwitchPreference(
                    title = stringResource(R.string.local_listening_split_artists),
                    summary = stringResource(R.string.local_listening_split_artists_summary),
                    checked = state.localSplitArtists,
                    enabled = !state.busy,
                    onCheckedChange = state::updateLocalSplitArtists,
                )
                ArrowPreference(
                    title = stringResource(R.string.local_merge_manage),
                    summary = mergeSubtitle,
                    onClick = { state.openLocalMergeManager() },
                )
            }

            MiuixSheetGroup {
                ArrowPreference(
                    title = stringResource(R.string.history_transfer_title),
                    summary = stringResource(R.string.local_listening_transfer_summary, stringResource(R.string.settings_backup_header)),
                    enabled = !state.busy,
                    onClick = state::openTransfer,
                )
            }

            Text(
                text = stringResource(R.string.local_listening_data_help),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )

            TextButton(
                text = stringResource(R.string.local_listening_clear),
                onClick = state::requestLocalClear,
                enabled = state.canClearLocal,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
            )
        }
    }

    val confirm = state.localConfirmation
    var retainedConfirm by remember { mutableStateOf<LocalListeningConfirmation?>(null) }
    var retainedKeepRules by remember { mutableStateOf(false) }
    if (confirm != null) {
        retainedConfirm = confirm
        retainedKeepRules = overlay == ListeningSyncOverlay.LOCAL_CLEAR_CONFIRM
    }
    val activeConfirm = confirm ?: retainedConfirm
    if (activeConfirm != null) {
        MiuixBlurDialog(
            show = confirm != null,
            title = stringResource(activeConfirm.title),
            summary = activeConfirm.description(),
            onDismissRequest = state::closeOverlay,
            onDismissFinished = {
                if (state.localConfirmation == null) {
                    retainedConfirm = null
                }
            },
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (retainedKeepRules) {
                    CheckboxPreference(
                        title = stringResource(R.string.local_listening_keep_merge_rules),
                        checked = state.keepMergeRulesOnClear,
                        onCheckedChange = { state.keepMergeRulesOnClear = it },
                    )
                }
                TextButton(
                    text = stringResource(activeConfirm.action),
                    onClick = activeConfirm.onConfirm,
                    modifier = Modifier.fillMaxWidth(),
                    colors = if (activeConfirm.destructive) {
                        ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.textButtonColorsPrimary()
                    },
                )
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = state::closeOverlay,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun MiuixLocalProfileSheet(state: ListeningSyncSettingsState) {
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(state::selectLocalAvatar)
    }
    val show = state.overlay == ListeningSyncOverlay.LOCAL_PROFILE
    val crop = state.localAvatarCrop
    val focusManager = LocalFocusManager.current
    val localAvatar = rememberLocalProfileAvatar(state.localAvatarRevision)
    val previewInitial = firstAvatarGlyph(state.localProfileNameDraft.ifBlank { state.localProfileName })

    MiuixBlurBottomSheet(
        show = show,
        title = stringResource(if (crop == null) R.string.local_listening_profile_title
            else R.string.local_listening_avatar_crop_title),
        insideMargin = DpSize(24.dp, 18.dp),
        allowDismiss = !state.localProfileSaving,
        onDismissRequest = state::dismissLocalProfile,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (crop != null) {
                val colors = MiuixTheme.colorScheme
                LocalAvatarCropPreview(
                    crop = crop,
                    background = colors.primary.copy(alpha = 0.16f).compositeOver(colors.surface),
                    scrim = colors.windowDimming.copy(alpha = 0.62f),
                    outline = colors.onSurface,
                    enabled = !state.localProfileSaving,
                )
                Text(
                    text = stringResource(R.string.local_listening_avatar_crop_hint),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.onSurfaceVariantSummary,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(
                        text = stringResource(R.string.local_listening_avatar_rotate),
                        onClick = crop::rotateClockwise,
                        modifier = Modifier.weight(1f),
                        enabled = !state.localProfileSaving,
                    )
                    TextButton(
                        text = stringResource(R.string.local_listening_avatar_reset),
                        onClick = crop::reset,
                        modifier = Modifier.weight(1f),
                        enabled = !state.localProfileSaving,
                    )
                }
                if (state.localProfileSaving) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                state.localProfileError?.let { errorRes ->
                    Text(stringResource(errorRes), color = colors.error, style = MiuixTheme.textStyles.footnote1)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = state::dismissLocalProfile,
                        modifier = Modifier.weight(1f),
                        enabled = !state.localProfileSaving,
                    )
                    TextButton(
                        text = stringResource(R.string.local_listening_avatar_apply),
                        onClick = state::saveLocalAvatarCrop,
                        modifier = Modifier.weight(1f),
                        enabled = !state.localProfileSaving,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
                return@Column
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        if (previewInitial != null || localAvatar != null) {
                            MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MiuixTheme.colorScheme.secondaryContainer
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
                        style = MiuixTheme.textStyles.title2,
                        color = MiuixTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    else -> Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Music1),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.local_listening_avatar_choose),
                    onClick = {
                        focusManager.clearFocus()
                        pickAvatar.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !state.localProfileSaving,
                )
                if (localAvatar != null) {
                    TextButton(
                        text = stringResource(R.string.local_listening_avatar_remove),
                        onClick = state::clearLocalAvatar,
                        modifier = Modifier.weight(1f),
                        enabled = !state.localProfileSaving,
                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                    )
                }
            }
            if (state.localProfileSaving) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            state.localProfileError?.let { errorRes ->
                Text(
                    text = stringResource(errorRes),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            TextField(
                state = rememberBoundTextFieldState(state.localProfileNameDraft) { state.localProfileNameDraft = it },
                label = stringResource(R.string.local_listening_username_label),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.local_listening_username_hint),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = state::dismissLocalProfile,
                    modifier = Modifier.weight(1f),
                    enabled = !state.localProfileSaving,
                    colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions),
                )
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = state::saveLocalProfileName,
                    modifier = Modifier.weight(1f),
                    enabled = !state.localProfileSaving,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
internal fun MiuixHistoryTransferDialogs(state: ListeningSyncSettingsState) {
    val context = LocalContext.current
    val pickFiles = rememberHistoryTransferPicker(state)
    val show = state.overlay == ListeningSyncOverlay.HISTORY_TRANSFER
    val direction = state.transferDirection

    MiuixBlurBottomSheet(
        show = show,
        title = stringResource(if (direction == null) R.string.history_transfer_title else state.transferDialogTitle()),
        insideMargin = DpSize(12.dp, 16.dp),
        allowDismiss = !state.transferBusy,
        onDismissRequest = { if (!state.transferBusy) state.dismissTransfer() },
    ) {
        if (direction == null) {
            Column(Modifier.fillMaxWidth()) {
                for (option in state.platform.historyTransferOptions) {
                    ArrowPreference(
                        title = stringResource(option.label),
                        onClick = { state.selectTransferDirection(option.direction) },
                    )
                }
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = state::dismissTransfer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions),
                )
            }
        } else {
            val isApple = direction == HistoryTransferDirection.APPLE_TO_DEVICE
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val error = state.transferError
                val plan = state.transferCloudPlan
                when {
                    state.transferBusy -> {
                        val progress = state.transferProgress
                        Text(
                            text = stringResource(progress?.phase?.label() ?: R.string.history_transfer_working),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = progress?.fraction,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val total = progress?.total?.takeIf { it > 0 }
                        if (total != null) {
                            Text(
                                text = stringResource(
                                    R.string.history_transfer_progress_count,
                                    listeningCount(progress.processed.toLong()),
                                    listeningCount(total.toLong()),
                                ),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = state::cancelTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions),
                        )
                    }
                    state.transferResult != null -> {
                        historyTransferResultLines(state).forEachIndexed { index, line ->
                            Text(
                                text = line,
                                style = MiuixTheme.textStyles.body2,
                                color = if (index == 0) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.onSurfaceSecondary,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            text = stringResource(R.string.lab_lyricify_import_done),
                            onClick = state::finishTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                    error != null -> {
                        Text(
                            text = stringResource(error),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            text = stringResource(if (isApple) R.string.history_transfer_reselect_file else R.string.history_transfer_retry),
                            onClick = if (isApple) pickFiles else state::retryTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = state::dismissTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions),
                        )
                    }
                    plan != null -> {
                        val lines = historyTransferCloudPlanLines(plan)
                        lines.forEachIndexed { index, line ->
                            Text(
                                text = line,
                                style = MiuixTheme.textStyles.body2,
                                color = if (index <= 1) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.onSurfaceSecondary,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            text = stringResource(R.string.history_transfer_start_upload),
                            onClick = state::confirmTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = state::dismissTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions),
                        )
                    }
                    state.transferNeedsAccount -> {
                        Text(
                            text = stringResource(R.string.history_transfer_account_required),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            text = stringResource(R.string.history_transfer_open_account),
                            onClick = state::openTransferAccount,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = state::dismissTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions),
                        )
                    }
                    state.transferNeedsConsent -> {
                        Text(
                            text = stringResource(R.string.history_transfer_consent),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            text = stringResource(R.string.history_transfer_allow),
                            onClick = state::allowAndContinueTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = state::dismissTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions),
                        )
                    }
                    isApple -> {
                        Text(
                            text = stringResource(R.string.history_transfer_apple_guide_intro),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.history_transfer_apple_guide_steps),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            text = stringResource(R.string.history_transfer_files),
                            onClick = pickFiles,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton(
                            text = stringResource(R.string.history_transfer_apple_request_data),
                            onClick = { state.openApplePrivacyPage(context) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = state::dismissTransfer,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions),
                        )
                    }
                }
            }
        }
    }
}
