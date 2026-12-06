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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.lastfm.ListeningSyncOverlay
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.ui.material.blur.MaterialBlurAlertDialog
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu

@Composable
internal fun MaterialLocalRecordMenu(onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.local_listening_record_actions))
        }
        MaterialBlurDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.local_listening_delete)) },
                onClick = { expanded = false; onDelete() },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MaterialLocalListeningDialogs(state: ListeningSyncSettingsState) {
    val overlay = state.overlay ?: return
    if (overlay == ListeningSyncOverlay.LOCAL_SETTINGS) {
        val context = LocalContext.current
        ModalBottomSheet(
            onDismissRequest = state::closeOverlay,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Text(stringResource(R.string.local_listening_settings),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
                ListItem(
                    headlineContent = { Text(stringResource(R.string.local_listening_enable)) },
                    supportingContent = state.deviceHint?.let { { Text(stringResource(it)) } },
                    trailingContent = { Switch(state.localSelected, state::setLocalRecording) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                ListItem(
                    modifier = Modifier.clickable(role = Role.Button) {
                        state.closeOverlay()
                        state.openPlayerPermissions(context)
                    },
                    headlineContent = { Text(stringResource(R.string.listening_sync_player_permissions)) },
                    supportingContent = { Text(stringResource(R.string.local_listening_players_hint)) },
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
    MaterialBlurAlertDialog(
        title = { Text(stringResource(confirm.title)) },
        text = { Text(confirm.description()) },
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
