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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.lastfm.ListeningSyncOverlay
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.historyTransferCloudPlanLines
import com.example.islandlyrics.feature.lastfm.historyTransferResultLines
import com.example.islandlyrics.feature.lastfm.label
import com.example.islandlyrics.feature.lastfm.listeningCount
import com.example.islandlyrics.feature.lastfm.rememberHistoryTransferPicker
import com.example.islandlyrics.integration.scrobble.HistoryTransferDirection
import com.example.islandlyrics.ui.miuix.blur.BlurOverlayIconDropdownMenu
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.search.LocalRelatedSettingsNavigator
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.More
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
        Icon(MiuixIcons.More, stringResource(R.string.local_listening_record_actions))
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
        Icon(MiuixIcons.More, stringResource(R.string.local_listening_record_actions))
    }
}

@Composable
internal fun MiuixLocalListeningDialogs(state: ListeningSyncSettingsState) {
    if (state.mergeState.hasActiveDialog) {
        MiuixLocalMergeModals(state.mergeState)
        return
    }
    val overlay = state.overlay ?: return
    if (overlay == ListeningSyncOverlay.HISTORY_TRANSFER) return
    if (overlay == ListeningSyncOverlay.LOCAL_SETTINGS) {
        val context = LocalContext.current
        val related = LocalRelatedSettingsNavigator.current
        val summary = state.mergeState.summary
        val mergeSubtitle = if (summary.manualGroupCount > 0 || summary.suggestionCount > 0) {
            stringResource(R.string.local_merge_summary, summary.manualGroupCount, summary.suggestionCount)
        } else stringResource(R.string.local_merge_summary_empty)
        MiuixBlurBottomSheet(
            show = true,
            title = stringResource(R.string.local_listening_settings),
            insideMargin = DpSize(12.dp, 16.dp),
            onDismissRequest = state::closeOverlay,
        ) {
            Column(Modifier.fillMaxWidth()) {
                SwitchPreference(
                    title = stringResource(R.string.local_listening_enable),
                    summary = state.deviceHint?.let { stringResource(it) },
                    checked = state.localSelected,
                    onCheckedChange = state::setLocalRecording,
                )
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
                ArrowPreference(
                    title = stringResource(R.string.listening_sync_player_permissions),
                    summary = stringResource(R.string.local_listening_players_hint),
                    onClick = {
                        state.closeOverlay()
                        if (related != null) related(SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES))
                        else state.openPlayerPermissions(context)
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.history_transfer_title),
                    enabled = !state.busy,
                    onClick = state::openTransfer,
                )
                Text(stringResource(R.string.local_listening_data_help), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                TextButton(text = stringResource(R.string.local_listening_clear), onClick = state::requestLocalClear,
                    enabled = state.canClearLocal, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error))
            }
        }
        return
    }

    val confirm = state.localConfirmation ?: return
    val showKeepRules = overlay == ListeningSyncOverlay.LOCAL_CLEAR_CONFIRM
    MiuixBlurDialog(
        show = true,
        title = stringResource(confirm.title),
        summary = confirm.description(),
        onDismissRequest = state::closeOverlay,
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showKeepRules) {
                CheckboxPreference(
                    title = stringResource(R.string.local_listening_keep_merge_rules),
                    checked = state.keepMergeRulesOnClear,
                    onCheckedChange = { state.keepMergeRulesOnClear = it },
                )
            }
            TextButton(
                text = stringResource(confirm.action),
                onClick = confirm.onConfirm,
                modifier = Modifier.fillMaxWidth(),
                colors = if (confirm.destructive) ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error)
                    else ButtonDefaults.textButtonColorsPrimary(),
            )
            TextButton(text = stringResource(android.R.string.cancel), onClick = state::closeOverlay,
                modifier = Modifier.fillMaxWidth())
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
