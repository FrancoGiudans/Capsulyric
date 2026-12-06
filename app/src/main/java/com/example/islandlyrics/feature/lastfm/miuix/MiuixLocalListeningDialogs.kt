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
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.example.islandlyrics.ui.miuix.blur.BlurOverlayIconDropdownMenu
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.search.LocalRelatedSettingsNavigator
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MiuixLocalRecordMenu(onDelete: () -> Unit) {
    BlurOverlayIconDropdownMenu(
        entry = DropdownEntry(items = listOf(DropdownItem(
            text = stringResource(R.string.local_listening_delete),
            onClick = onDelete,
        ))),
        minWidth = 48.dp,
        minHeight = 48.dp,
    ) {
        Icon(MiuixIcons.More, stringResource(R.string.local_listening_record_actions))
    }
}

@Composable
internal fun MiuixLocalListeningDialogs(state: ListeningSyncSettingsState) {
    val overlay = state.overlay ?: return
    if (overlay == ListeningSyncOverlay.LOCAL_SETTINGS) {
        val context = LocalContext.current
        val related = LocalRelatedSettingsNavigator.current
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
                ArrowPreference(
                    title = stringResource(R.string.listening_sync_player_permissions),
                    summary = stringResource(R.string.local_listening_players_hint),
                    onClick = {
                        state.closeOverlay()
                        if (related != null) related(SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES))
                        else state.openPlayerPermissions(context)
                    },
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
    MiuixBlurDialog(
        show = true,
        title = stringResource(confirm.title),
        summary = confirm.description(),
        onDismissRequest = state::closeOverlay,
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
