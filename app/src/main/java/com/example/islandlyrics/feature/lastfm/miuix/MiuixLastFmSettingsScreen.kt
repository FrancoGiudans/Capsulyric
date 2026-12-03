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

package com.example.islandlyrics.feature.lastfm.miuix

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.lastfm.listenBrainzConnectionLabel
import com.example.islandlyrics.feature.lastfm.listeningSyncTargets
import com.example.islandlyrics.feature.lastfm.rememberListeningSyncSettingsState
import com.example.islandlyrics.feature.parserrule.ParserRuleActivity
import com.example.islandlyrics.integration.lastfm.LastFmApiClient
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.miuix.search.LocalRelatedSettingsNavigator
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

private enum class SyncPage(@StringRes val title: Int) {
    OVERVIEW(R.string.lastfm_title),
    LAST_FM(R.string.lastfm_platform),
    LISTENBRAINZ(R.string.listenbrainz_platform),
    HELP(R.string.listening_sync_help),
}

@Composable
fun MiuixLastFmSettingsScreen(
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
    var lastFmNotice by remember { mutableStateOf<String?>(null) }
    var listenBrainzNotice by remember { mutableStateOf<String?>(null) }
    var editingToken by rememberSaveable { mutableStateOf(false) }
    val listenBrainzAccount = sync.account

    val savedText = stringResource(R.string.lastfm_saved)
    val missingCredentialsText = stringResource(R.string.lastfm_missing_credentials)
    val authOpenedText = stringResource(R.string.lastfm_auth_opened)
    val connectFailedText = stringResource(R.string.lastfm_connect_failed)
    val offlineBlockedText = stringResource(R.string.offline_mode_network_blocked)
    val listenBrainzFailure = stringResource(R.string.listenbrainz_account_failed)
    val linkFailure = stringResource(R.string.listening_sync_link_unavailable)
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
            lastFmNotice = missingCredentialsText
            return false
        }
        return runCatching {
            store.saveApiCredentials(apiKey, apiSecret)
            refresh()
        }.onFailure {
            lastFmNotice = connectFailedText
        }.isSuccess
    }

    fun openAuthorization(saveFirst: Boolean) {
        if (OfflineModeManager.isEnabled(context)) {
            lastFmNotice = offlineBlockedText
            return
        }
        if (saveFirst && !saveCredentials()) return
        val fresh = store.getCredentials()
        if (!fresh.hasApiCredentials) {
            lastFmNotice = missingCredentialsText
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
                    if (openLink(api.authUrl(fresh.apiKey, token))) null else linkFailure
                }.getOrElse { connectFailedText }
            } finally {
                busy = false
            }
        }
    }

    fun finishConnection() {
        if (OfflineModeManager.isEnabled(context)) {
            lastFmNotice = offlineBlockedText
            return
        }
        val token = store.getPendingToken()
        val fresh = store.getCredentials()
        if (token.isNullOrBlank() || !fresh.hasApiCredentials) {
            authInProgress = false
            lastFmNotice = missingCredentialsText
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
                }.onFailure { lastFmNotice = connectFailedText }
            } finally {
                busy = false
            }
        }
    }

    MiuixBackHandler(enabled = page != SyncPage.OVERVIEW, onBack = ::goBack)
    val relatedSettings = LocalRelatedSettingsNavigator.current
    val scrollBehavior = key(page) { MiuixScrollBehavior(rememberTopAppBarState()) }

    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                title = stringResource(page.title),
                largeTitle = stringResource(page.title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (showBackButton || page != SyncPage.OVERVIEW) {
                        IconButton(onClick = ::goBack, modifier = Modifier.padding(start = 12.dp)) {
                            MiuixBackIcon(contentDescription = backLabel)
                        }
                    }
                },
            )
        },
        popupHost = { MiuixPopupHost() },
    ) { padding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val readableWidth = LocalAppWindowLayout.current.maxReadableWidth
            val inset = if (readableWidth != Dp.Unspecified && maxWidth > readableWidth) {
                (maxWidth - readableWidth) / 2
            } else 0.dp

            key(page) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().imePadding().miuixPageScroll(scrollBehavior),
                    contentPadding = padding.adaptiveContentPadding(
                        layoutDirection = LocalLayoutDirection.current,
                        extraTop = 12.dp,
                        extraStart = inset,
                        extraEnd = inset,
                        extraBottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when (page) {
                        SyncPage.OVERVIEW -> {
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    SwitchPreference(
                                        title = stringResource(R.string.lastfm_enable),
                                        checked = sync.enabled,
                                        enabled = sync.enabled || !offline,
                                        onCheckedChange = sync::setSyncEnabled,
                                    )
                                }
                            }
                            item { SmallTitle(stringResource(R.string.listening_sync_destinations)) }
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    listeningSyncTargets.forEachIndexed { index, (preference, platform) ->
                                        if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                        val isLastFm = platform == R.string.lastfm_platform
                                        val status = when {
                                            isLastFm && credentials.isConnected ||
                                                !isLastFm && listenBrainzAccount?.userName != null -> R.string.listening_sync_connected
                                            isLastFm && authInProgress -> R.string.listening_sync_awaiting_authorization
                                            !isLastFm && listenBrainzAccount != null -> R.string.listening_sync_awaiting_verification
                                            else -> R.string.lastfm_not_connected
                                        }
                                        SyncTargetRow(
                                            platform = stringResource(platform),
                                            status = stringResource(status),
                                            selectionLabel = stringResource(
                                                if (isLastFm) R.string.parser_lastfm_scrobble else R.string.parser_listenbrainz_scrobble
                                            ),
                                            checked = sync.isSelected(preference),
                                            onCheckedChange = { sync.setTarget(preference, it) },
                                            onOpenAccount = {
                                                page = if (isLastFm) SyncPage.LAST_FM else SyncPage.LISTENBRAINZ
                                            },
                                        )
                                    }
                                }
                            }
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    ArrowPreference(
                                        title = stringResource(R.string.listening_sync_player_permissions),
                                        onClick = {
                                            if (relatedSettings != null) {
                                                relatedSettings(SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES))
                                            } else {
                                                context.startActivity(Intent(context, ParserRuleActivity::class.java))
                                            }
                                        },
                                    )
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    ArrowPreference(
                                        title = stringResource(R.string.listening_sync_help),
                                        onClick = { page = SyncPage.HELP },
                                    )
                                }
                            }
                        }

                        SyncPage.LAST_FM -> item {
                            SyncPanel {
                                val userName = credentials.username?.takeIf(String::isNotBlank)
                                Text(
                                    when {
                                        authInProgress -> stringResource(R.string.listening_sync_awaiting_authorization)
                                        credentials.isConnected && userName != null ->
                                            stringResource(R.string.lastfm_connected_as, userName)
                                        credentials.isConnected -> stringResource(R.string.listening_sync_connected)
                                        else -> stringResource(R.string.lastfm_not_connected)
                                    }
                                )
                                if (!credentials.isConnected && !authInProgress) {
                                    TextField(
                                        value = apiKey,
                                        onValueChange = { apiKey = it },
                                        label = stringResource(R.string.lastfm_api_key),
                                        singleLine = true,
                                        enabled = !busy,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    TextField(
                                        value = apiSecret,
                                        onValueChange = { apiSecret = it },
                                        label = stringResource(R.string.lastfm_api_secret),
                                        singleLine = true,
                                        enabled = !busy,
                                        visualTransformation = PasswordVisualTransformation(),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                (lastFmNotice ?: authOpenedText.takeIf { authInProgress })?.let { Text(it) }
                                if (authInProgress) {
                                    Button(onClick = ::finishConnection, enabled = !busy && !offline) {
                                        Text(stringResource(R.string.lastfm_finish_connect))
                                    }
                                    TextButton(
                                        text = stringResource(R.string.lastfm_open_auth),
                                        onClick = { openAuthorization(false) },
                                        enabled = !busy && !offline,
                                    )
                                } else {
                                    Button(
                                        onClick = { openAuthorization(!credentials.isConnected) },
                                        enabled = !busy && !offline,
                                    ) {
                                        Text(stringResource(if (credentials.isConnected) R.string.lastfm_reauthorize else R.string.lastfm_open_auth))
                                    }
                                    if (!credentials.isConnected) {
                                        TextButton(
                                            text = stringResource(R.string.lastfm_save_credentials),
                                            onClick = { if (saveCredentials()) lastFmNotice = savedText },
                                            enabled = !busy,
                                        )
                                        TextButton(
                                            text = stringResource(R.string.lastfm_create_api_key),
                                            onClick = { if (!openLink(LastFmApiClient.API_KEY_CREATE_URL)) lastFmNotice = linkFailure },
                                            enabled = !offline,
                                        )
                                    }
                                }
                                if (credentials.hasApiCredentials) {
                                    TextButton(
                                        text = stringResource(R.string.lastfm_disconnect),
                                        onClick = {
                                            store.clearAll()
                                            authInProgress = false
                                            lastFmNotice = null
                                            refresh()
                                        },
                                        enabled = !busy,
                                    )
                                }
                            }
                        }

                        SyncPage.LISTENBRAINZ -> item {
                            SyncPanel {
                                val needsToken = listenBrainzAccount == null || editingToken
                                Text(listenBrainzConnectionLabel(listenBrainzAccount))
                                if (needsToken) {
                                    TextField(
                                        value = sync.token,
                                        onValueChange = { sync.token = it },
                                        label = stringResource(R.string.listenbrainz_token),
                                        singleLine = true,
                                        enabled = !sync.busy,
                                        visualTransformation = PasswordVisualTransformation(),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                listenBrainzNotice?.let { Text(it) }
                                if (needsToken || listenBrainzAccount.userName == null) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                listenBrainzNotice = if (sync.connect()) {
                                                    editingToken = false
                                                    null
                                                } else listenBrainzFailure
                                            }
                                        },
                                        enabled = !offline && !sync.busy && (!needsToken || sync.token.isNotBlank()),
                                    ) { Text(stringResource(R.string.listenbrainz_verify)) }
                                }
                                if (needsToken) {
                                    TextButton(
                                        text = stringResource(R.string.listenbrainz_open_settings),
                                        onClick = { if (!openLink(ListenBrainzApiClient.SETTINGS_URL)) listenBrainzNotice = linkFailure },
                                        enabled = !offline,
                                    )
                                } else {
                                    TextButton(
                                        text = stringResource(R.string.listening_sync_edit_token),
                                        onClick = {
                                            editingToken = true
                                            listenBrainzNotice = null
                                        },
                                        enabled = !sync.busy,
                                    )
                                }
                                if (listenBrainzAccount != null) {
                                    TextButton(
                                        text = stringResource(R.string.lastfm_disconnect),
                                        onClick = {
                                            scope.launch {
                                                listenBrainzNotice = if (sync.disconnect()) {
                                                    editingToken = false
                                                    null
                                                } else listenBrainzFailure
                                            }
                                        },
                                        enabled = !sync.busy,
                                    )
                                }
                            }
                        }

                        SyncPage.HELP -> item {
                            SyncPanel {
                                Text(stringResource(R.string.listening_sync_conditions))
                                Text(stringResource(R.string.lastfm_privacy_body))
                                Text(stringResource(R.string.lastfm_security_body))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncPanel(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun SyncTargetRow(
    platform: String,
    status: String,
    selectionLabel: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onOpenAccount: () -> Unit,
) {
    val accountLabel = stringResource(R.string.listening_sync_manage_account, platform, status)
    BasicComponent(
        title = platform,
        endActions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onOpenAccount)
                        .semantics { contentDescription = accountLabel }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(status, color = MiuixTheme.colorScheme.primary)
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
                        .semantics { contentDescription = selectionLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Checkbox(
                        state = if (checked) ToggleableState.On else ToggleableState.Off,
                        modifier = Modifier.clearAndSetSemantics {},
                        onClick = null,
                    )
                }
            }
        },
    )
}
