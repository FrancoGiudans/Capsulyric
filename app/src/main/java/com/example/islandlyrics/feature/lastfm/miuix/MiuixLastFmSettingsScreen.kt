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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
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
                                val summary = when {
                                    offline -> stringResource(R.string.listening_sync_offline_paused)
                                    !sync.enabled -> stringResource(R.string.listening_sync_paused)
                                    !canSelectLastFm && !canSelectListenBrainz ->
                                        stringResource(R.string.listening_sync_configure_destination)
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
                                SyncCard {
                                    SwitchPreference(
                                        title = stringResource(R.string.lastfm_enable),
                                        summary = summary,
                                        checked = sync.enabled,
                                        enabled = sync.enabled || !offline,
                                        onCheckedChange = sync::setSyncEnabled,
                                    )
                                }
                            }
                            item {
                                Column {
                                    SmallTitle(stringResource(R.string.listening_sync_destinations))
                                    SyncCard {
                                        listeningSyncTargets.forEachIndexed { index, (preference, platform) ->
                                            if (index > 0) SyncDivider()
                                            val isLastFm = platform == R.string.lastfm_platform
                                            val selectionEnabled = if (isLastFm) canSelectLastFm else canSelectListenBrainz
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
                            item {
                                SyncCard {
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
                                    SyncDivider()
                                    ArrowPreference(
                                        title = stringResource(R.string.listening_sync_help),
                                        onClick = { page = SyncPage.HELP },
                                    )
                                }
                            }
                            item {
                                Text(
                                    text = stringResource(R.string.listening_sync_player_rule_note),
                                    modifier = Modifier.padding(horizontal = 26.dp, vertical = 2.dp),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }

                        SyncPage.LAST_FM -> {
                            item {
                                val userName = credentials.username?.takeIf {
                                    lastFmStatus == R.string.listening_sync_connected && it.isNotBlank()
                                }
                                val notice = lastFmNotice
                                SyncStatusCard(
                                    status = lastFmStatus,
                                    connectedLabel = userName?.let { stringResource(R.string.lastfm_connected_as, it) },
                                    hint = when {
                                        notice != null -> stringResource(notice)
                                        authInProgress -> stringResource(R.string.lastfm_auth_opened)
                                        else -> null
                                    },
                                    isError = notice != null && notice != R.string.lastfm_saved,
                                )
                            }
                            if (!credentials.isConnected && !authInProgress) {
                                item {
                                    SyncCredentialsCard(R.string.lastfm_api_credentials) {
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
                                }
                            }
                            if (authInProgress) {
                                item {
                                    SyncPrimaryButton(
                                        title = R.string.lastfm_finish_connect,
                                        enabled = !busy && !offline,
                                        onClick = ::finishConnection,
                                    )
                                }
                            } else if (!credentials.isConnected) {
                                item {
                                    SyncPrimaryButton(
                                        title = R.string.lastfm_open_auth,
                                        enabled = !busy && !offline,
                                        onClick = { openAuthorization(!credentials.isConnected) },
                                    )
                                }
                            }
                            item {
                                SyncCard {
                                    if (authInProgress || credentials.isConnected) {
                                        SyncLocalAction(
                                            title = if (authInProgress) R.string.lastfm_open_auth else R.string.lastfm_reauthorize,
                                            onClick = { openAuthorization(false) },
                                            enabled = !busy && !offline,
                                        )
                                    } else {
                                        SyncLocalAction(
                                            title = R.string.lastfm_save_credentials,
                                            onClick = { if (saveCredentials()) lastFmNotice = R.string.lastfm_saved },
                                            enabled = !busy,
                                        )
                                        SyncDivider()
                                        ArrowPreference(
                                            title = stringResource(R.string.lastfm_create_api_key),
                                            modifier = Modifier.semantics { role = Role.Button },
                                            onClick = {
                                                if (!openLink(LastFmApiClient.API_KEY_CREATE_URL)) {
                                                    lastFmNotice = R.string.listening_sync_link_unavailable
                                                }
                                            },
                                            enabled = !offline,
                                        )
                                    }
                                }
                            }
                            if (credentials.hasApiCredentials) {
                                item {
                                    SyncDisconnectCard(
                                        enabled = !busy,
                                        onClick = {
                                            store.clearAll()
                                            authInProgress = false
                                            lastFmNotice = null
                                            refresh()
                                        },
                                    )
                                }
                            }
                        }

                        SyncPage.LISTENBRAINZ -> {
                            val needsToken = listenBrainzAccount == null || editingToken
                            item {
                                val connectionLabel = listenBrainzConnectionLabel(listenBrainzAccount)
                                val notice = listenBrainzNotice
                                SyncStatusCard(
                                    status = listenBrainzStatus,
                                    connectedLabel = connectionLabel.takeIf { !listenBrainzAccount?.userName.isNullOrBlank() },
                                    hint = notice?.let { stringResource(it) }
                                        ?: connectionLabel.takeIf { listenBrainzStatus == R.string.listening_sync_awaiting_verification },
                                    isError = notice != null,
                                )
                            }
                            if (needsToken) {
                                item {
                                    SyncCredentialsCard(R.string.listenbrainz_token_title) {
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
                                }
                            }
                            if (needsToken || listenBrainzAccount.userName == null) {
                                item {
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
                            }
                            item {
                                SyncCard {
                                    if (needsToken) {
                                        ArrowPreference(
                                            title = stringResource(R.string.listenbrainz_open_settings),
                                            modifier = Modifier.semantics { role = Role.Button },
                                            onClick = {
                                                if (!openLink(ListenBrainzApiClient.SETTINGS_URL)) {
                                                    listenBrainzNotice = R.string.listening_sync_link_unavailable
                                                }
                                            },
                                            enabled = !offline,
                                        )
                                    } else {
                                        SyncLocalAction(
                                            title = R.string.listening_sync_edit_token,
                                            onClick = {
                                                editingToken = true
                                                listenBrainzNotice = null
                                            },
                                            enabled = !sync.busy,
                                        )
                                    }
                                }
                            }
                            if (listenBrainzAccount != null) {
                                item {
                                    SyncDisconnectCard(
                                        enabled = !sync.busy,
                                        onClick = {
                                            scope.launch {
                                                listenBrainzNotice = if (sync.disconnect()) {
                                                    editingToken = false
                                                    null
                                                } else R.string.listenbrainz_account_failed
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        SyncPage.HELP -> item {
                            SyncCard {
                                SyncHelpSection(R.string.listening_sync_conditions_title, R.string.listening_sync_conditions)
                                SyncDivider()
                                SyncHelpSection(R.string.lastfm_privacy_title, R.string.lastfm_privacy_body)
                                SyncDivider()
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
private fun SyncCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp),
        cornerRadius = 16.dp,
        content = content,
    )
}

@Composable
private fun SyncDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
}

@Composable
private fun SyncStatusCard(
    @StringRes status: Int,
    connectedLabel: String?,
    hint: String?,
    isError: Boolean,
) {
    val colors = MiuixTheme.colorScheme
    val statusColor = syncStatusColor(status)
    SyncCard {
        BasicComponent(
            title = stringResource(R.string.listening_sync_account_status),
            endActions = {
                Text(
                    text = connectedLabel ?: stringResource(status),
                    style = MiuixTheme.textStyles.body2,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        if (hint != null) {
            val color = when {
                isError -> colors.error
                status == R.string.listening_sync_awaiting_authorization ||
                    status == R.string.listening_sync_awaiting_verification -> statusColor
                else -> colors.primary
            }
            Text(
                text = hint,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                    .background(color.copy(alpha = if (isError) 0.12f else 0.10f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = color,
            )
        }
    }
}

@Composable
private fun SyncCredentialsCard(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SmallTitle(stringResource(title))
        SyncCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun SyncPrimaryButton(@StringRes title: Int, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        text = stringResource(title),
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColorsPrimary(),
    )
}

@Composable
private fun SyncLocalAction(@StringRes title: Int, enabled: Boolean, onClick: () -> Unit) {
    BasicComponent(
        title = stringResource(title),
        role = Role.Button,
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
private fun SyncDisconnectCard(enabled: Boolean, onClick: () -> Unit) {
    SyncCard(modifier = Modifier.padding(top = 6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.lastfm_disconnect),
                style = MiuixTheme.textStyles.button,
                color = MiuixTheme.colorScheme.error.copy(alpha = if (enabled) 1f else 0.38f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SyncHelpSection(@StringRes title: Int, @StringRes body: Int) {
    val colors = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(title),
            style = textStyles.body1,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
        )
        Text(
            text = stringResource(body),
            style = textStyles.body2,
            color = colors.onSurfaceSecondary,
            lineHeight = 22.sp,
        )
    }
}

@Composable
private fun syncStatusColor(@StringRes status: Int): Color {
    val colors = MiuixTheme.colorScheme
    return when (status) {
        R.string.listening_sync_connected -> colors.primary
        R.string.listening_sync_awaiting_authorization, R.string.listening_sync_awaiting_verification ->
            lerp(colors.error, colors.onSurfaceSecondary, 0.35f)
        else -> colors.onSurfaceSecondary
    }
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
    val colors = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val displayedStatus = if (selectionEnabled) status else R.string.lastfm_not_connected
    val statusLabel = stringResource(displayedStatus)
    val accountLabel = stringResource(R.string.listening_sync_manage_account, platform, statusLabel)
    val accountDescription = Modifier.semantics { contentDescription = accountLabel }
    BasicComponent(
        modifier = if (selectionEnabled) Modifier else accountDescription,
        insideMargin = PaddingValues(end = 16.dp),
        role = Role.Button,
        onClick = if (selectionEnabled) null else onOpenAccount,
        endActions = {
            if (selectionEnabled) {
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    enabled = switchEnabled,
                    modifier = Modifier.semantics { contentDescription = selectionLabel },
                )
            } else {
                Text(statusLabel, style = textStyles.body2, color = colors.onSurfaceSecondary)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 4.dp).size(16.dp),
                    tint = colors.onSurfaceVariantActions,
                )
            }
        },
    ) {
        val accountAction = if (selectionEnabled) {
            Modifier.clickable(role = Role.Button, onClick = onOpenAccount).then(accountDescription)
        } else Modifier
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .then(accountAction)
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(platform, style = textStyles.body1, color = colors.onSurface)
            if (selectionEnabled) {
                val connectedUser = userName?.takeIf { status == R.string.listening_sync_connected && it.isNotBlank() }
                Text(
                    text = connectedUser ?: statusLabel,
                    style = textStyles.footnote1,
                    color = if (connectedUser != null) colors.onSurfaceSecondary else syncStatusColor(status),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
