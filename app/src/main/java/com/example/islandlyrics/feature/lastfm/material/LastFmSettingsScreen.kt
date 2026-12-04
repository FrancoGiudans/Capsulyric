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

package com.example.islandlyrics.feature.lastfm.material

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.example.islandlyrics.R
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.feature.lastfm.listenBrainzConnectionLabel
import com.example.islandlyrics.feature.lastfm.listeningSyncTargets
import com.example.islandlyrics.feature.lastfm.rememberListeningSyncSettingsState
import com.example.islandlyrics.feature.parserrule.ParserRuleActivity
import com.example.islandlyrics.feature.settings.material.SettingsSectionHeader
import com.example.islandlyrics.integration.lastfm.LastFmApiClient
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import kotlinx.coroutines.launch

private enum class SyncPage(@StringRes val title: Int) {
    OVERVIEW(R.string.lastfm_title),
    LAST_FM(R.string.lastfm_platform),
    LISTENBRAINZ(R.string.listenbrainz_platform),
    HELP(R.string.listening_sync_help),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastFmSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val sync = rememberListeningSyncSettingsState()
    val store = remember { LastFmSecureStore(context) }
    val api = remember { LastFmApiClient(networkAllowed = { !OfflineModeManager.isEnabled(context) }) }
    val scope = rememberCoroutineScope()
    val offline = sync.offline

    var page by rememberSaveable { mutableStateOf(SyncPage.OVERVIEW) }
    var credentials by remember { mutableStateOf(store.getCredentials()) }
    var apiKey by remember { mutableStateOf(credentials.apiKey) }
    var apiSecret by remember { mutableStateOf(credentials.apiSecret) }
    var busy by remember { mutableStateOf(false) }
    var authInProgress by remember { mutableStateOf(!store.getPendingToken().isNullOrBlank()) }
    var lastFmNotice by remember { mutableStateOf<Int?>(null) }
    var listenBrainzNotice by remember { mutableStateOf<Int?>(null) }
    var editingToken by rememberSaveable { mutableStateOf(false) }
    val listenBrainzAccount = sync.account
    val canSelectLastFm = credentials.hasApiCredentials
    val canSelectListenBrainz = listenBrainzAccount != null
    val lastFmStatus = when {
        authInProgress -> R.string.listening_sync_awaiting_authorization
        credentials.isConnected -> R.string.listening_sync_connected
        else -> R.string.lastfm_not_connected
    }
    val listenBrainzStatus = when {
        listenBrainzAccount?.userName != null -> R.string.listening_sync_connected
        listenBrainzAccount != null -> R.string.listening_sync_awaiting_verification
        else -> R.string.lastfm_not_connected
    }

    val backLabel = stringResource(R.string.listening_sync_back)

    fun goBack() {
        if (page == SyncPage.OVERVIEW) {
            onBack()
            return
        }
        if (page == SyncPage.LISTENBRAINZ) {
            editingToken = false
            sync.token = ""
            listenBrainzNotice = null
        } else if (page == SyncPage.LAST_FM) {
            lastFmNotice = null
        }
        page = SyncPage.OVERVIEW
    }

    fun openLink(url: String): Boolean {
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    fun refresh() {
        credentials = store.getCredentials()
        apiKey = credentials.apiKey
        apiSecret = credentials.apiSecret
    }

    fun saveCredentials(): Boolean {
        if (apiKey.isBlank() || apiSecret.isBlank()) {
            lastFmNotice = R.string.lastfm_missing_credentials
            return false
        }
        return runCatching {
            store.saveApiCredentials(apiKey, apiSecret)
            refresh()
        }.onFailure {
            lastFmNotice = R.string.lastfm_connect_failed
        }.isSuccess
    }

    fun openAuthorization(saveFirst: Boolean) {
        if (OfflineModeManager.isEnabled(context)) {
            lastFmNotice = R.string.offline_mode_network_blocked
            return
        }
        if (saveFirst && !saveCredentials()) return
        val fresh = store.getCredentials()
        if (!fresh.hasApiCredentials) {
            lastFmNotice = R.string.lastfm_missing_credentials
            return
        }
        busy = true
        lastFmNotice = null
        scope.launch {
            try {
                val result = api.getToken(fresh)
                if (page != SyncPage.LAST_FM) return@launch
                lastFmNotice = result.mapCatching { token ->
                    store.savePendingToken(token)
                    authInProgress = true
                    if (openLink(api.authUrl(fresh.apiKey, token))) null else R.string.listening_sync_link_unavailable
                }.getOrElse { R.string.lastfm_connect_failed }
            } finally {
                busy = false
            }
        }
    }

    fun finishConnection() {
        if (OfflineModeManager.isEnabled(context)) {
            lastFmNotice = R.string.offline_mode_network_blocked
            return
        }
        val token = store.getPendingToken()
        val fresh = store.getCredentials()
        if (token.isNullOrBlank() || !fresh.hasApiCredentials) {
            authInProgress = false
            lastFmNotice = R.string.lastfm_missing_credentials
            return
        }
        busy = true
        lastFmNotice = null
        scope.launch {
            try {
                api.getSession(fresh, token).mapCatching { session ->
                    store.saveSession(session.key, session.username)
                    authInProgress = false
                    refresh()
                }.onFailure { lastFmNotice = R.string.lastfm_connect_failed }
            } finally {
                busy = false
            }
        }
    }

    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = page != SyncPage.OVERVIEW,
        onBackCompleted = ::goBack,
    )

    MaterialBlurScaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            MaterialBlurTopAppBar(
                title = { Text(stringResource(page.title)) },
                navigationIcon = {
                    if (showBackButton || page != SyncPage.OVERVIEW) {
                        IconButton(onClick = ::goBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backLabel)
                        }
                    }
                },
            )
        },
        containerColor = materialPageContainerColor(),
    ) { padding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val readableWidth = LocalAppWindowLayout.current.maxReadableWidth
            val inset = if (readableWidth != Dp.Unspecified && maxWidth > readableWidth) {
                (maxWidth - readableWidth) / 2
            } else 0.dp

            key(page) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().imePadding(),
                    contentPadding = padding.adaptiveContentPadding(
                        layoutDirection = LocalLayoutDirection.current,
                        extraStart = inset,
                        extraEnd = inset,
                        extraBottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (page) {
                        SyncPage.OVERVIEW -> {
                            item {
                                val subtitle = when {
                                    offline -> stringResource(R.string.listening_sync_offline_paused)
                                    !canSelectLastFm && !canSelectListenBrainz ->
                                        stringResource(R.string.listening_sync_configure_destination)
                                    !sync.enabled -> stringResource(R.string.listening_sync_paused)
                                    else -> {
                                        val selected = listeningSyncTargets.mapNotNull { (preference, platform) ->
                                            val canSelect = if (platform == R.string.lastfm_platform) canSelectLastFm else canSelectListenBrainz
                                            if (canSelect && sync.isSelected(preference)) stringResource(platform) else null
                                        }
                                        if (selected.isEmpty()) {
                                            stringResource(R.string.listening_sync_select_destination)
                                        } else {
                                            stringResource(R.string.listening_sync_active_destinations, selected.joinToString(" · "))
                                        }
                                    }
                                }
                                SyncMasterSwitch(
                                    subtitle = subtitle,
                                    checked = sync.enabled,
                                    enabled = sync.enabled || !offline,
                                    onCheckedChange = sync::setSyncEnabled,
                                )
                            }
                            item {
                                Column {
                                    SettingsSectionHeader(stringResource(R.string.listening_sync_destinations))
                                    SyncSegments {
                                        listeningSyncTargets.forEachIndexed { index, (preference, platform) ->
                                            val isLastFm = platform == R.string.lastfm_platform
                                            val selectionEnabled = if (isLastFm) canSelectLastFm else canSelectListenBrainz
                                            SyncSegment(first = index == 0, last = index == listeningSyncTargets.lastIndex) {
                                                SyncTargetRow(
                                                    platform = stringResource(platform),
                                                    status = if (isLastFm) lastFmStatus else listenBrainzStatus,
                                                    userName = if (isLastFm) credentials.username else listenBrainzAccount?.userName,
                                                    selectionLabel = stringResource(
                                                        if (isLastFm) R.string.parser_lastfm_scrobble else R.string.parser_listenbrainz_scrobble
                                                    ),
                                                    checked = selectionEnabled && sync.isSelected(preference),
                                                    selectionEnabled = selectionEnabled,
                                                    switchEnabled = sync.enabled,
                                                    onCheckedChange = { sync.setTarget(preference, it) },
                                                    onOpenAccount = {
                                                        page = if (isLastFm) SyncPage.LAST_FM else SyncPage.LISTENBRAINZ
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                SyncSegments {
                                    SyncSegment(first = true) {
                                        SyncLinkRow(stringResource(R.string.listening_sync_player_permissions)) {
                                            context.startActivity(Intent(context, ParserRuleActivity::class.java))
                                        }
                                    }
                                    SyncSegment(last = true) {
                                        SyncLinkRow(stringResource(R.string.listening_sync_help)) { page = SyncPage.HELP }
                                    }
                                }
                            }
                        }

                        SyncPage.LAST_FM -> {
                            item {
                                val userName = credentials.username?.takeIf(String::isNotBlank)
                                SyncStatusCard(
                                    status = lastFmStatus,
                                    title = when (lastFmStatus) {
                                        R.string.listening_sync_awaiting_authorization ->
                                            stringResource(R.string.lastfm_authorization_pending_title)
                                        R.string.listening_sync_connected -> userName ?: stringResource(R.string.lastfm_platform)
                                        else -> stringResource(R.string.listening_sync_no_account)
                                    },
                                    note = when (lastFmStatus) {
                                        R.string.listening_sync_awaiting_authorization -> R.string.lastfm_auth_opened
                                        R.string.listening_sync_connected -> R.string.lastfm_connected_note
                                        else -> R.string.lastfm_credentials_note
                                    },
                                )
                            }
                            if (!credentials.isConnected && !authInProgress) {
                                item {
                                    SyncCard(spacing = 12.dp) {
                                        OutlinedTextField(
                                            value = apiKey,
                                            onValueChange = { apiKey = it },
                                            label = { Text(stringResource(R.string.lastfm_api_key)) },
                                            singleLine = true,
                                            enabled = !busy,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        OutlinedTextField(
                                            value = apiSecret,
                                            onValueChange = { apiSecret = it },
                                            label = { Text(stringResource(R.string.lastfm_api_secret)) },
                                            singleLine = true,
                                            enabled = !busy,
                                            visualTransformation = PasswordVisualTransformation(),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            lastFmNotice?.let { notice ->
                                item { SyncNotice(notice, isError = notice != R.string.lastfm_saved) }
                            }
                            item {
                                SyncActions {
                                    when {
                                        authInProgress -> {
                                            SyncPrimaryButton(
                                                title = R.string.lastfm_finish_connect,
                                                enabled = !busy && !offline,
                                                onClick = ::finishConnection,
                                            )
                                            SyncSecondaryButton(
                                                title = R.string.lastfm_open_auth,
                                                enabled = !busy && !offline,
                                                onClick = { openAuthorization(false) },
                                            )
                                        }
                                        credentials.isConnected -> {
                                            FilledTonalButton(
                                                onClick = { openAuthorization(false) },
                                                enabled = !busy && !offline,
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                                shape = CircleShape,
                                            ) { Text(stringResource(R.string.lastfm_reauthorize)) }
                                        }
                                        else -> {
                                            SyncPrimaryButton(
                                                title = R.string.lastfm_open_auth,
                                                enabled = !busy && !offline,
                                                onClick = { openAuthorization(!credentials.isConnected) },
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                SyncSecondaryButton(
                                                    title = R.string.lastfm_save_credentials,
                                                    enabled = !busy,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = { if (saveCredentials()) lastFmNotice = R.string.lastfm_saved },
                                                )
                                                SyncSecondaryButton(
                                                    title = R.string.lastfm_create_api_key,
                                                    enabled = !offline,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = {
                                                        if (!openLink(LastFmApiClient.API_KEY_CREATE_URL)) {
                                                            lastFmNotice = R.string.listening_sync_link_unavailable
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    if (credentials.hasApiCredentials) {
                                        SyncDisconnectButton(enabled = !busy, onClick = {
                                            store.clearAll()
                                            authInProgress = false
                                            lastFmNotice = null
                                            refresh()
                                        })
                                    }
                                }
                            }
                        }

                        SyncPage.LISTENBRAINZ -> {
                            val needsToken = listenBrainzAccount == null || editingToken
                            item {
                                val userName = listenBrainzAccount?.userName?.takeIf(String::isNotBlank)
                                SyncStatusCard(
                                    status = listenBrainzStatus,
                                    title = when (listenBrainzStatus) {
                                        R.string.listening_sync_connected -> userName ?: stringResource(R.string.listenbrainz_platform)
                                        R.string.listening_sync_awaiting_verification -> listenBrainzConnectionLabel(listenBrainzAccount)
                                        else -> stringResource(R.string.listening_sync_no_account)
                                    },
                                    note = when (listenBrainzStatus) {
                                        R.string.listening_sync_connected -> R.string.listenbrainz_connected_note
                                        R.string.listening_sync_awaiting_verification -> R.string.listenbrainz_pending_note
                                        else -> R.string.listenbrainz_token_note
                                    },
                                )
                            }
                            if (needsToken) {
                                item {
                                    SyncCard {
                                        OutlinedTextField(
                                            value = sync.token,
                                            onValueChange = { sync.token = it },
                                            label = { Text(stringResource(R.string.listenbrainz_token)) },
                                            singleLine = true,
                                            enabled = !sync.busy,
                                            visualTransformation = PasswordVisualTransformation(),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                            listenBrainzNotice?.let { notice ->
                                item { SyncNotice(notice, isError = true) }
                            }
                            item {
                                SyncActions {
                                    val showVerify = needsToken || listenBrainzAccount.userName == null
                                    if (showVerify) {
                                        SyncPrimaryButton(
                                            title = R.string.listenbrainz_verify,
                                            enabled = !offline && !sync.busy && (!needsToken || sync.token.isNotBlank()),
                                            onClick = {
                                                scope.launch {
                                                    listenBrainzNotice = if (sync.connect()) {
                                                        editingToken = false
                                                        null
                                                    } else R.string.listenbrainz_account_failed
                                                }
                                            },
                                        )
                                    }
                                    if (needsToken) {
                                        SyncSecondaryButton(
                                            title = R.string.listenbrainz_open_settings,
                                            enabled = !offline,
                                            onClick = {
                                                if (!openLink(ListenBrainzApiClient.SETTINGS_URL)) {
                                                    listenBrainzNotice = R.string.listening_sync_link_unavailable
                                                }
                                            },
                                        )
                                    } else {
                                        val editToken = {
                                            editingToken = true
                                            listenBrainzNotice = null
                                        }
                                        if (showVerify) {
                                            SyncSecondaryButton(
                                                title = R.string.listening_sync_edit_token,
                                                enabled = !sync.busy,
                                                onClick = editToken,
                                            )
                                        } else {
                                            FilledTonalButton(
                                                onClick = editToken,
                                                enabled = !sync.busy,
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                                shape = CircleShape,
                                            ) { Text(stringResource(R.string.listening_sync_edit_token)) }
                                        }
                                    }
                                    if (listenBrainzAccount != null) {
                                        SyncDisconnectButton(enabled = !sync.busy, onClick = {
                                            scope.launch {
                                                listenBrainzNotice = if (sync.disconnect()) {
                                                    editingToken = false
                                                    null
                                                } else R.string.listenbrainz_account_failed
                                            }
                                        })
                                    }
                                }
                            }
                        }

                        SyncPage.HELP -> item {
                            val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            SyncCard(spacing = 0.dp, contentPadding = PaddingValues(0.dp)) {
                                SyncHelpSection(R.string.listening_sync_conditions_title, R.string.listening_sync_conditions)
                                HorizontalDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp, color = dividerColor)
                                SyncHelpSection(R.string.lastfm_privacy_title, R.string.lastfm_privacy_body)
                                HorizontalDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp, color = dividerColor)
                                SyncHelpSection(R.string.lastfm_security_title, R.string.lastfm_security_body)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncMasterSwitch(
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        color = if (checked) colors.primaryContainer else colors.surfaceContainerHighest,
        contentColor = if (checked) colors.onPrimaryContainer else colors.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(stringResource(R.string.lastfm_enable), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

@Composable
private fun SyncSegments(
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

@Composable
private fun SyncSegment(
    first: Boolean = false,
    last: Boolean = false,
    content: @Composable () -> Unit,
) {
    val top = if (first) 24.dp else 4.dp
    val bottom = if (last) 24.dp else 4.dp
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        content = content,
    )
}

@Composable
private fun SyncCard(
    spacing: Dp = 8.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        color = color,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
private fun SyncStatusCard(@StringRes status: Int, title: String, @StringRes note: Int) {
    val colors = MaterialTheme.colorScheme
    val connected = status == R.string.listening_sync_connected
    val statusColor = when (status) {
        R.string.listening_sync_connected -> colors.onPrimaryContainer
        R.string.listening_sync_awaiting_authorization, R.string.listening_sync_awaiting_verification ->
            colors.tertiary
        else -> colors.onSurfaceVariant
    }
    SyncCard(
        color = if (connected) colors.primaryContainer else colors.surfaceContainerLow,
        contentColor = if (connected) colors.onPrimaryContainer else colors.onSurface,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.size(7.dp).background(statusColor, CircleShape))
            Text(
                text = stringResource(status),
                style = MaterialTheme.typography.labelMedium,
                color = statusColor,
            )
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            text = stringResource(note),
            style = MaterialTheme.typography.bodyMedium,
            color = if (connected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun SyncNotice(@StringRes message: Int, isError: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isError) colors.errorContainer else colors.secondaryContainer,
        contentColor = if (isError) colors.onErrorContainer else colors.onSecondaryContainer,
    ) {
        Text(
            text = stringResource(message),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun SyncActions(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun SyncPrimaryButton(@StringRes title: Int, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = CircleShape,
    ) { Text(stringResource(title), textAlign = TextAlign.Center) }
}

@Composable
private fun SyncSecondaryButton(
    @StringRes title: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) { Text(stringResource(title), textAlign = TextAlign.Center) }
}

@Composable
private fun SyncDisconnectButton(enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { Text(stringResource(R.string.lastfm_disconnect), textAlign = TextAlign.Center) }
}

@Composable
private fun SyncTargetRow(
    platform: String,
    @StringRes status: Int,
    userName: String?,
    selectionLabel: String,
    checked: Boolean,
    selectionEnabled: Boolean,
    switchEnabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onOpenAccount: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val displayedStatus = if (selectionEnabled) status else R.string.lastfm_not_connected
    val statusLabel = stringResource(displayedStatus)
    val connectedUser = userName?.takeIf { displayedStatus == R.string.listening_sync_connected && it.isNotBlank() }
    val accountLabel = stringResource(R.string.listening_sync_manage_account, platform, statusLabel)
    val statusColor = when (displayedStatus) {
        R.string.listening_sync_connected -> colors.primary
        R.string.listening_sync_awaiting_authorization, R.string.listening_sync_awaiting_verification -> colors.tertiary
        else -> colors.onSurfaceVariant
    }
    val accountAction = Modifier
        .clickable(role = Role.Button, onClick = onOpenAccount)
        .semantics { contentDescription = accountLabel }
    Row(
        modifier = Modifier.fillMaxWidth().then(if (selectionEnabled) Modifier else accountAction),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(if (selectionEnabled) accountAction else Modifier)
                .heightIn(min = 68.dp)
                .padding(start = 20.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(platform, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                text = if (connectedUser != null) "$statusLabel · $connectedUser" else statusLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selectionEnabled) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = switchEnabled,
                modifier = Modifier.padding(end = 16.dp).semantics { contentDescription = selectionLabel },
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.padding(end = 20.dp).size(16.dp),
                tint = colors.onSurfaceVariant.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun SyncLinkRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        )
    }
}

@Composable
private fun SyncHelpSection(@StringRes title: Int, @StringRes body: Int) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 22.sp,
        )
    }
}
