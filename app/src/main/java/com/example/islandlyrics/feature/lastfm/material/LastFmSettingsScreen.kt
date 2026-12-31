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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.lastfm.LOCAL_LISTENING_SEARCH_TARGET
import com.example.islandlyrics.feature.lastfm.ListeningHistoryPages
import com.example.islandlyrics.feature.lastfm.ListeningHistoryRow
import com.example.islandlyrics.feature.lastfm.ListeningCardHorizontalPadding
import com.example.islandlyrics.feature.lastfm.ListeningSectionTopSpacing
import com.example.islandlyrics.feature.lastfm.ListeningSyncCover
import com.example.islandlyrics.feature.lastfm.ListeningSyncOverlay
import com.example.islandlyrics.feature.lastfm.ListeningSyncPlatform
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.ListeningSyncTab
import com.example.islandlyrics.feature.lastfm.compactLabel
import com.example.islandlyrics.feature.lastfm.currentTrack
import com.example.islandlyrics.feature.lastfm.firstAvatarGlyph
import com.example.islandlyrics.feature.lastfm.historyRow
import com.example.islandlyrics.feature.lastfm.label
import com.example.islandlyrics.feature.lastfm.listeningChartRangeOptions
import com.example.islandlyrics.feature.lastfm.listeningCount
import com.example.islandlyrics.feature.lastfm.listeningHistoryPageLabel
import com.example.islandlyrics.feature.lastfm.relativeListeningTime
import com.example.islandlyrics.feature.lastfm.rememberListeningClock
import com.example.islandlyrics.feature.lastfm.rememberListeningHistoryListState
import com.example.islandlyrics.feature.lastfm.rememberListeningHistoryPages
import com.example.islandlyrics.feature.lastfm.rememberListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.rememberLocalProfileAvatar
import com.example.islandlyrics.feature.settings.material.LocalMaterialRelatedSettingsNavigator
import com.example.islandlyrics.feature.settings.material.SettingsCard
import com.example.islandlyrics.feature.settings.material.SettingsSectionHeader
import com.example.islandlyrics.feature.settings.material.SettingsSwitchItem
import com.example.islandlyrics.integration.lastfm.LastFmApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.scrobble.LISTENING_CHART_SIZES
import com.example.islandlyrics.integration.scrobble.ListeningChartDimension
import com.example.islandlyrics.integration.scrobble.ListeningDashboard
import com.example.islandlyrics.integration.scrobble.ListeningFootprint
import com.example.islandlyrics.integration.scrobble.ListeningRank
import com.example.islandlyrics.integration.scrobble.ListeningSnapshot
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.material.rememberExpandedOnlySheetState
import com.example.islandlyrics.ui.material.search.materialSettingHighlight
import com.example.islandlyrics.ui.material.blur.MaterialBlurAlertDialog
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.rememberBoundTextFieldState
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import com.example.islandlyrics.ui.theme.material.MaterialExpressiveGroup
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastFmSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    targetItemKey: String? = null,
) {
    val sync = rememberListeningSyncSettingsState(targetItemKey)
    if (sync.isDevice && sync.overlay == ListeningSyncOverlay.LOCAL_MERGE_MANAGER) {
        MaterialLocalListeningMergeScreen(merge = sync.mergeState, onBack = sync::closeOverlay)
        return
    }
    val history by sync.dashboard.collectAsState()
    val dashboard = sync.dashboardFor(history)
    val footprintState by sync.footprint.collectAsState()
    val footprint = sync.footprintFor(footprintState)
    val now = rememberListeningClock()

    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
        containerColor = materialPageContainerColor(),
        topBar = {
            MaterialBlurTopAppBar(
                title = {
                    Text(
                        stringResource(R.string.listening_sync_page_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = MaterialTheme.typography.titleMedium.fontSize,
                            maxFontSize = MaterialTheme.typography.titleLarge.fontSize,
                        ),
                    )
                },
                navigationIcon = {
                    if (showBackButton) IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.listening_sync_back))
                    }
                },
                actions = { MaterialPlatformMenu(sync) },
                scrollBehavior = topBarScrollBehavior,
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val readableWidth = LocalAppWindowLayout.current.maxReadableWidth
            val inset = if (readableWidth != Dp.Unspecified && maxWidth > readableWidth) {
                (maxWidth - readableWidth) / 2
            } else 0.dp

            val notice = sync.notice.takeIf { sync.overlay == null }
            val pages = if (sync.hasTabs && sync.visibleTab == ListeningSyncTab.HISTORY) {
                rememberListeningHistoryPages(dashboard, sync.collapseRepeats)
            } else null
            val page = pages?.loadedPage(sync.historyPage) ?: 1
            val expandedGroups = sync.expandedGroups
            val rows = remember(pages, page, expandedGroups) { pages?.rows(page, expandedGroups).orEmpty() }
            val listState = key(sync.platform, sync.visibleTab, sync.historyScope) {
                rememberListeningHistoryListState(page, pages != null, notice != null)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().imePadding(),
                contentPadding = padding.adaptiveContentPadding(
                    layoutDirection = LocalLayoutDirection.current,
                    extraTop = 12.dp, extraStart = inset + 16.dp, extraEnd = inset + 16.dp, extraBottom = 24.dp,
                ),
            ) {
                item {
                    MaterialAccountCard(sync, dashboard, footprint,
                        Modifier.materialSettingHighlight(targetItemKey, LOCAL_LISTENING_SEARCH_TARGET))
                }
                if (sync.hasTabs) item {
                    MaterialSegments(
                        labels = sync.tabs.map { stringResource(it.label) },
                        selected = sync.tabs.indexOf(sync.visibleTab),
                        onSelect = { sync.selectTab(sync.tabs[it]) },
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                notice?.let { message -> item { MaterialMessage(stringResource(message), Modifier.padding(top = 8.dp)) } }

                if (sync.hasTabs && sync.visibleTab == ListeningSyncTab.OVERVIEW) {
                    MaterialListeningFootprint(sync, footprint, now)
                } else if (!sync.initializing && sync.platform == ListeningSyncPlatform.LAST_FM) {
                    item { MaterialLastFmInfo(sync) }
                } else if (pages != null) {
                    item { MaterialHistoryHeader(sync, dashboard, now) }
                    dashboard.issue?.takeUnless { sync.isDevice }?.let { issue -> item {
                        MaterialMessage(stringResource(issue.label), Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow))
                    } }
                    val snapshot = dashboard.snapshot
                    val current = if (page == 1) dashboard.currentTrack(now, sync.historyOffline) else null
                    val totals = snapshot.allTimeSongCounts()
                    val pending = sync.pendingUploadsFor(page, rows)
                    if (current != null) item {
                        MaterialTrackRow(sync, current, null, now, dashboard.songCount(current, totals, playingNow = true),
                            divider = pending.isNotEmpty() || rows.isNotEmpty())
                    }
                    itemsIndexed(pending, key = { _, entry -> "pending:${entry.id}" }) { index, entry ->
                        MaterialTrackRow(sync, entry.track, entry.historyRow(), now, null,
                            divider = index < pending.lastIndex || rows.isNotEmpty(), pendingLabel = entry.phase.label)
                    }
                    itemsIndexed(rows, key = { _, row -> row.record.key.toString() }) { index, row ->
                        MaterialTrackRow(sync, row.record.track, row, now, dashboard.songCount(row.record.track, totals),
                            divider = index < rows.lastIndex)
                    }
                    if (rows.isEmpty() && pending.isEmpty() && current == null) {
                        val loadingHistory = dashboard.refreshing || sync.loadingHistoryPage ||
                            (sync.isDevice && dashboard.localPage == null && dashboard.issue == null)
                        if (loadingHistory) item {
                            MaterialLoadingRow(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow))
                        } else item {
                            MaterialMessage(stringResource(if (sync.isDevice) sync.deviceEmptyLabel else if (snapshot.recent == null) {
                                R.string.listening_sync_no_cache
                            } else R.string.listening_sync_no_recent), Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow))
                        }
                    }
                    item { MaterialHistoryPager(sync, dashboard, pages, page) }
                } else if (sync.hasTabs && sync.visibleTab == ListeningSyncTab.CHARTS) {
                    val chart = dashboard.snapshot.chart(sync.selectedChart)
                    item { MaterialChartHeader(sync, chart?.updatedAt?.takeUnless { sync.isDevice }, now) }
                    dashboard.issue?.takeUnless { sync.isDevice }?.let { issue -> item { MaterialMessage(stringResource(issue.label)) } }
                    val ranks = chart?.value.orEmpty().take(sync.chartLimit)
                    val max = ranks.maxOfOrNull(ListeningRank::count) ?: 1L
                    items(ranks.size) { index ->
                        val rank = ranks[index]
                        MaterialRankRow(
                            rank = rank,
                            index = index,
                            max = max,
                            modifier = Modifier.clip(listeningRowShape(first = index == 0, last = index == ranks.lastIndex)),
                            divider = index < ranks.lastIndex,
                            actions = if (sync.isDevice && sync.canDeleteRecord && rank.canonicalKey != null) {
                                {
                                    MaterialLocalRankMenu(
                                        hasVariantsOrGroup = rank.groupId != null || rank.variantCount > 1,
                                        onMerge = { sync.mergeState.openPickerForRank(sync.chartDimension, rank) },
                                        onRename = { sync.mergeState.openRenameForRank(sync.chartDimension, rank) },
                                        onShowVariants = { sync.mergeState.openVariantsForRank(sync.chartDimension, rank) },
                                    )
                                }
                            } else null,
                        )
                    }
                    val loadingChart = dashboard.refreshing || (sync.isDevice && chart == null && dashboard.issue == null)
                    if (ranks.isEmpty() && loadingChart) item {
                        MaterialLoadingRow()
                    } else if (ranks.isEmpty() && dashboard.issue == null) item {
                        val emptyLabel = if (sync.isDevice) {
                            if (dashboard.localRevision != null && !sync.hasDeviceHistory) sync.deviceEmptyLabel
                            else R.string.listening_sync_no_chart
                        } else if (chart == null) {
                            R.string.listening_sync_no_cache
                        } else {
                            R.string.listening_sync_no_chart
                        }
                        MaterialMessage(stringResource(emptyLabel))
                    }
                }
            }
        }
        when {
            sync.overlay == ListeningSyncOverlay.HISTORY_TRANSFER -> MaterialHistoryTransferDialogs(sync)
            sync.isDevice -> MaterialLocalListeningDialogs(sync)
            else -> MaterialAccountOverlay(sync, dashboard, footprint)
        }
    }
}

@Composable
private fun MaterialPlatformMenu(sync: ListeningSyncSettingsState) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.padding(end = 4.dp)) {
        TextButton(onClick = { expanded = true }, enabled = !sync.initializing) {
            Text(stringResource(sync.platform.toolbarLabel), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        MaterialBlurDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ListeningSyncPlatform.entries.forEach { platform ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(stringResource(platform.label))
                            Text(stringResource(sync.connectionLabel(platform)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    trailingIcon = if (platform == sync.platform) {
                        { Icon(Icons.Default.Check, contentDescription = null) }
                    } else null,
                    onClick = {
                        expanded = false
                        sync.selectPlatform(platform)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MaterialSegments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colors = ToggleButtonDefaults.colors(
        containerColor = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurfaceVariant,
        checkedContainerColor = scheme.secondaryContainer,
        checkedContentColor = scheme.onSecondaryContainer,
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        labels.forEachIndexed { index, label ->
            val shapes = when {
                labels.size <= 1 -> ToggleButtonShapes(
                    shape = ToggleButtonDefaults.shape,
                    pressedShape = ToggleButtonDefaults.pressedShape,
                    checkedShape = ToggleButtonDefaults.checkedShape,
                )
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = selected == index,
                onCheckedChange = { onSelect(index) },
                modifier = Modifier.weight(1f),
                shapes = shapes,
                colors = colors,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialAccountCard(
    sync: ListeningSyncSettingsState,
    dashboard: ListeningDashboard,
    footprint: ListeningFootprint,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val status = stringResource(sync.accountStatus())
    val dot = when {
        sync.reporting -> colorResource(R.color.status_active)
        sync.connected -> scheme.tertiary
        else -> scheme.outline
    }
    val refreshing = dashboard.refreshing || footprint.phase != null ||
        sync.visibleTab == ListeningSyncTab.OVERVIEW && footprint.regions[sync.footprintRange]?.loading == true
    ListeningCard {
        ListItem(
            modifier = modifier,
            leadingContent = if (sync.isDevice) {
                {
                    val localAvatar = rememberLocalProfileAvatar(sync.localAvatarRevision)
                    val avatarInitial = firstAvatarGlyph(sync.localProfileName)
                    val profileDesc = stringResource(R.string.local_listening_profile_title)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (avatarInitial != null || localAvatar != null) {
                                    scheme.primaryContainer
                                } else {
                                    scheme.secondaryContainer
                                }
                            )
                            .clickable(role = Role.Button, onClickLabel = profileDesc) {
                                sync.openLocalProfile(returnToSettings = false)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            localAvatar != null -> Image(
                                bitmap = localAvatar,
                                contentDescription = profileDesc,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            avatarInitial != null -> Text(
                                text = avatarInitial,
                                style = MaterialTheme.typography.titleMedium,
                                color = scheme.onPrimaryContainer,
                                maxLines = 1,
                                modifier = Modifier.semantics { contentDescription = profileDesc },
                            )
                            else -> Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = profileDesc,
                                tint = scheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            } else null,
            content = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(sync.userName ?: stringResource(sync.platform.label), Modifier.weight(1f, fill = false),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Badge(containerColor = dot)
                }
            },
            supportingContent = {
                Text(when {
                    sync.isDevice -> sync.deviceHint?.let { stringResource(it) } ?: status
                    sync.connected -> stringResource(R.string.listening_sync_account_subtitle,
                        stringResource(sync.platform.label), status)
                    sync.initializing || sync.hasCredentials -> status
                    else -> stringResource(R.string.listening_sync_connect_hint)
                })
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sync.canRefresh) IconButton(
                        onClick = sync::refreshHistory,
                        enabled = !sync.historyOffline && !refreshing && !dashboard.older.loading &&
                            !sync.loadingHistoryPage && !sync.cleaningHistory,
                    ) {
                        if (refreshing) LoadingIndicator(Modifier.size(20.dp))
                        else Icon(Icons.Default.Refresh, stringResource(R.string.listening_sync_refresh))
                    }
                    if (sync.platform.requiresAccount && !sync.connected) FilledTonalButton(onClick = sync::login,
                        enabled = !sync.initializing && !sync.busy, contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Text(stringResource(R.string.listening_sync_login))
                    }
                    IconButton(onClick = sync::openSettings, enabled = !sync.initializing) {
                        Icon(Icons.Default.Settings, stringResource(sync.settingsLabel))
                    }
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun MaterialHistoryHeader(sync: ListeningSyncSettingsState, dashboard: ListeningDashboard, now: Long) {
    Row(
        Modifier.fillMaxWidth().padding(top = ListeningSectionTopSpacing)
            .clip(listeningRowShape(first = true, last = false))
            .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = ListeningCardHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.listening_sync_recent), style = MaterialTheme.typography.titleSmall, maxLines = 1)
        TextButton(onClick = sync::toggleCollapse, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text(stringResource(if (sync.collapseRepeats) R.string.listening_sync_show_all
                else R.string.listening_sync_collapse), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            dashboard.snapshot.recent?.takeUnless { sync.isDevice || it.updatedAt <= 0L }?.let {
                Text(stringResource(R.string.listening_sync_updated, relativeListeningTime(now, it.updatedAt)),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MaterialChartHeader(sync: ListeningSyncSettingsState, updatedAt: Long?, now: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MaterialChartFilter(
            labels = listeningChartRangeOptions.map { stringResource(it.label) },
            selected = listeningChartRangeOptions.indexOf(sync.chartRange),
            onSelect = { sync.chartRange = listeningChartRangeOptions[it] },
            selectedLabel = stringResource(sync.chartRange.compactLabel),
        )
        MaterialChartFilter(
            labels = ListeningChartDimension.entries.map { stringResource(it.label) },
            selected = sync.chartDimension.ordinal,
            onSelect = { sync.chartDimension = ListeningChartDimension.entries[it] },
        )
        MaterialChartFilter(
            labels = LISTENING_CHART_SIZES.map { stringResource(R.string.listening_sync_chart_top, it) },
            selected = LISTENING_CHART_SIZES.indexOf(sync.chartLimit),
            onSelect = { sync.chartLimit = LISTENING_CHART_SIZES[it] },
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (sync.isDevice) {
                val count = sync.mergeState.summary.suggestionCount
                TextButton(
                    onClick = { sync.openLocalMergeManager() },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        if (count > 0) stringResource(R.string.local_merge_manage_badge, count)
                        else stringResource(R.string.local_merge_manage_short),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else if (updatedAt != null && updatedAt > 0L) {
                val relative = relativeListeningTime(now, updatedAt)
                val description = stringResource(R.string.listening_sync_updated, relative)
                Text(relative, Modifier.clearAndSetSemantics { contentDescription = description },
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun MaterialChartFilter(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    selectedLabel: String = labels[selected],
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text(selectedLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, Modifier.size(18.dp))
        }
        MaterialBlurDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            labels.forEachIndexed { index, label ->
                DropdownMenuItem(
                    text = { Text(label) },
                    trailingIcon = if (index == selected) {
                        { Icon(Icons.Default.Check, contentDescription = null) }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelect(index)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialHistoryPager(
    sync: ListeningSyncSettingsState,
    dashboard: ListeningDashboard,
    pages: ListeningHistoryPages,
    page: Int,
) {
    val colors = MaterialTheme.colorScheme
    val label = listeningHistoryPageLabel(page, pages.totalPages(dashboard.snapshot.allTime?.value, dashboard.historyExhausted))
    val firstPage = stringResource(R.string.listening_sync_history_first)
    val canGoForward = !sync.loadingHistoryPage && !sync.cleaningHistory &&
        (pages.hasPage(page + 1) || sync.canLoadOlderHistory(dashboard))
    Column(
        Modifier.fillMaxWidth().clip(listeningRowShape(first = false, last = true))
            .background(colors.surfaceContainerLow).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalIconButton(onClick = { sync.showHistoryPage(page - 1) }, enabled = page > 1 && !sync.loadingHistoryPage) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.listening_sync_history_previous))
            }
            FilledTonalButton(
                onClick = { sync.showHistoryPage(1) },
                enabled = page > 1 && !sync.loadingHistoryPage,
                modifier = Modifier.weight(1f, fill = false).semantics { if (page > 1) onClick(label = firstPage, action = null) },
                colors = ButtonDefaults.filledTonalButtonColors(
                    disabledContainerColor = colors.secondaryContainer,
                    disabledContentColor = colors.onSecondaryContainer,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalIconButton(
                onClick = { sync.nextHistoryPage(pages) },
                enabled = canGoForward,
            ) {
                if (sync.loadingHistoryPage) LoadingIndicator(Modifier.size(18.dp))
                else Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.listening_sync_history_next))
            }
        }
        sync.olderHistoryHint(dashboard, pages, page)?.let {
            Text(stringResource(it), Modifier.padding(bottom = 8.dp),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun MaterialTrackRow(
    sync: ListeningSyncSettingsState,
    track: ListeningTrack,
    row: ListeningHistoryRow?,
    now: Long,
    count: Long?,
    divider: Boolean,
    pendingLabel: Int? = null,
) {
    val badge = pendingLabel ?: R.string.listening_sync_playing_now.takeIf { row == null }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        ListItem(
            content = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(track.title.ifBlank { stringResource(R.string.listening_sync_unknown_track) }, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (row != null && row.repeatCount > 1) {
                        Badge(
                            modifier = Modifier.clickable(role = Role.Button) { sync.toggleGroup(row.record.key) },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(stringResource(if (row.expanded) R.string.listening_sync_repeats_expanded
                                else R.string.listening_sync_repeats, row.repeatCount), maxLines = 1)
                        }
                    }
                }
            },
            supportingContent = {
                val artist = track.artist.ifBlank { stringResource(R.string.media_control_unknown_artist) }
                val subtitle = if (count != null) stringResource(R.string.listening_sync_artist_count, artist,
                    listeningCount(count)) else artist
                Column {
                    Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if ((sync.isDevice || pendingLabel != null) && row != null) Text(relativeListeningTime(now, row.record.listenedAt),
                        style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            leadingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row?.child == true) VerticalDivider(Modifier.height(30.dp).padding(end = 10.dp), thickness = 0.5.dp)
                    ListeningSyncCover(
                        track = track,
                        allowNetwork = sync.coverNetworkAllowed,
                        playingNow = row == null,
                        modifier = Modifier.size(if (row?.child == true) 34.dp else 44.dp).clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            trailingContent = {
                if (badge != null) Badge(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) { Text(stringResource(badge), maxLines = 1) }
                else if (row != null && sync.canDeleteRecord) MaterialLocalRecordMenu(
                    hasVariantsOrRaw = track.groupId != null || track.variantCount > 1 ||
                        track.rawTitle != null || track.rawArtist != null || track.playerPackage != null,
                    onMerge = { sync.mergeState.openPickerForTrack(track) },
                    onRename = { sync.mergeState.openRenameForTrack(track) },
                    onShowVariants = { sync.mergeState.openVariantsForRecord(row.record) },
                    onDelete = { sync.requestLocalDelete(row.record) },
                )
                else if (row != null && !sync.isDevice) Text(relativeListeningTime(now, row.record.listenedAt),
                    style = MaterialTheme.typography.labelSmall, maxLines = 1)
            },
            colors = listeningRowColors(),
        )
        row?.moreFrom?.let { key ->
            TextButton(onClick = { sync.loadMoreGroup(key) }, modifier = Modifier.padding(start = 64.dp)) {
                Text(stringResource(R.string.listening_sync_history_more_repeats))
            }
        }
        if (divider) HorizontalDivider(Modifier.padding(start = 76.dp, end = 16.dp), thickness = 0.5.dp)
    }
}

@Composable
private fun MaterialRankRow(
    rank: ListeningRank,
    index: Int,
    max: Long,
    modifier: Modifier,
    divider: Boolean,
    actions: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val numberStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    Column(modifier.fillMaxWidth().background(colors.surfaceContainerLow)) {
        ListItem(
            content = { Text(rank.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = if (rank.artist != null) {
                { Text(rank.artist, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            } else null,
            leadingContent = {
                Text(listeningCount((index + 1).toLong()), Modifier.width(28.dp), color = colors.primary,
                    style = numberStyle, textAlign = TextAlign.Center, maxLines = 1)
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.listening_sync_play_count, listeningCount(rank.count)),
                        style = numberStyle, color = colors.onSurfaceVariant, maxLines = 1)
                    actions?.invoke()
                }
            },
            colors = listeningRowColors(),
        )
        LinearProgressIndicator(
            progress = { (rank.count.toDouble() / max).toFloat() },
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp).height(2.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        if (divider) HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialLoadingRow(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LoadingIndicator(Modifier.size(20.dp))
        Text(
            stringResource(R.string.listening_sync_loading_data),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MaterialMessage(message: String, modifier: Modifier = Modifier) {
    Text(message, modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MaterialLastFmInfo(sync: ListeningSyncSettingsState) {
    val context = LocalContext.current
    ListeningCard(Modifier.padding(top = 12.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.listening_sync_lastfm_reading), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { sync.openLink(context, ListeningSyncSettingsState.LAST_FM_HOME) },
                enabled = !sync.offline) { Text(stringResource(R.string.listening_sync_lastfm_home)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ListeningSettingsSheet(
    sync: ListeningSyncSettingsState,
    content: @Composable (navigate: (() -> Unit) -> Unit) -> Unit,
) {
    val sheetState = rememberExpandedOnlySheetState()
    val scope = rememberCoroutineScope()
    val source = sync.overlay
    ModalBottomSheet(onDismissRequest = sync::closeOverlay, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(sync.settingsLabel),
                Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            content { action ->
                scope.launch {
                    sheetState.hide()
                    if (!sheetState.isVisible && sync.overlay == source) action()
                    // Keep the sheet available if the request was rejected or the user started editing.
                    if (sync.overlay == source || sync.overlay == ListeningSyncOverlay.CREDENTIALS) sheetState.show()
                }
            }
        }
    }
}

@Composable
internal fun ListeningSettingsAction(
    title: Int,
    summary: String? = null,
    enabled: Boolean = true,
    icon: ImageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.38f),
        content = { Text(stringResource(title)) },
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
internal fun ListeningPlayerPermissions(sync: ListeningSyncSettingsState, navigate: (() -> Unit) -> Unit) {
    val context = LocalContext.current
    val relatedNavigate = LocalMaterialRelatedSettingsNavigator.current
    ListeningSettingsAction(
        title = R.string.listening_sync_player_permissions,
        summary = stringResource(
            if (sync.isDevice) R.string.local_listening_players_hint else R.string.listening_sync_player_rule_note
        ),
    ) {
        navigate {
            sync.closeOverlay()
            if (relatedNavigate != null) {
                relatedNavigate(SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES))
            } else {
                sync.openPlayerPermissions(context)
            }
        }
    }
}

@Composable
internal fun ListeningDangerButton(title: Int, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) {
        Text(stringResource(title), textAlign = TextAlign.Center)
    }
}

@Composable
private fun MaterialAccountOverlay(
    sync: ListeningSyncSettingsState,
    dashboard: ListeningDashboard,
    footprint: ListeningFootprint,
) {
    val overlay = sync.overlay ?: return
    val lastFm = sync.platform == ListeningSyncPlatform.LAST_FM
    if (overlay == ListeningSyncOverlay.HISTORY_CONSENT) {
        MaterialBlurAlertDialog(
            onDismissRequest = { sync.chooseHistory(false) },
            title = { Text(stringResource(R.string.listening_sync_history_consent_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.footprint_intro_body))
                    if (sync.notice == R.string.listening_sync_history_choice_failed) {
                        Text(stringResource(R.string.listening_sync_history_choice_failed), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { sync.chooseHistory(true) }, enabled = !sync.busy) {
                Text(stringResource(R.string.listening_sync_history_allow))
            } },
            dismissButton = { TextButton(onClick = { sync.chooseHistory(false) }, enabled = !sync.busy) {
                Text(stringResource(R.string.listening_sync_history_defer))
            } },
        )
        return
    }
    if (overlay == ListeningSyncOverlay.DISCONNECT) {
        MaterialBlurAlertDialog(
            onDismissRequest = sync::cancelDisconnect,
            title = { Text(stringResource(R.string.listening_sync_disconnect)) },
            text = { Text(stringResource(if (lastFm) R.string.listening_sync_disconnect_credentials
                else R.string.listening_sync_disconnect_history)) },
            confirmButton = { TextButton(onClick = sync::disconnect) {
                Text(stringResource(R.string.listening_sync_disconnect), color = MaterialTheme.colorScheme.error)
            } },
            dismissButton = { TextButton(onClick = sync::cancelDisconnect) { Text(stringResource(android.R.string.cancel)) } },
        )
        return
    }

    ListeningSettingsSheet(sync) { navigate ->
        Column {
            SettingsSectionHeader(stringResource(R.string.listening_sync_rules_section), marginTop = 0.dp)
            MaterialExpressiveGroup {
                item {
                    SettingsSwitchItem(
                        title = stringResource(R.string.listening_sync_master_switch),
                        subtitle = if (sync.offline) stringResource(R.string.listening_sync_status_offline) else null,
                        checked = sync.enabled,
                        onCheckedChange = sync::setSyncEnabled,
                        enabled = sync.enabled || !sync.offline,
                    )
                }
                item {
                    val selected = sync.isSelected(sync.platform)
                    SettingsSwitchItem(
                        title = stringResource(sync.platform.syncLabel),
                        subtitle = stringResource(
                            sync.platformSwitchHint() ?: if (selected) R.string.listening_sync_platform_active
                            else R.string.listening_sync_platform_paused
                        ),
                        checked = selected,
                        onCheckedChange = sync::setTarget,
                        enabled = sync.enabled,
                    )
                }
                item { ListeningPlayerPermissions(sync, navigate) }
            }
        }

        Column {
            SettingsSectionHeader(stringResource(R.string.listening_sync_account_section), marginTop = 0.dp)
            SettingsCard {
                when {
                    overlay == ListeningSyncOverlay.CREDENTIALS -> {
                        val credentials = remember { BringIntoViewRequester() }
                        Box(Modifier.bringIntoViewRequester(credentials)) { MaterialCredentials(sync) }
                        LaunchedEffect(Unit) {
                            withFrameNanos { }
                            credentials.bringIntoView()
                        }
                    }
                    sync.connected -> MaterialConnectedAccount(sync, lastFm)
                    else -> ListeningSettingsAction(
                        title = R.string.listening_sync_login,
                        summary = stringResource(sync.connectionLabel(sync.platform)),
                        enabled = !sync.busy,
                        onClick = sync::editCredentials,
                    )
                }
            }
        }

        if (overlay == ListeningSyncOverlay.ACCOUNT) {
            MaterialExpressiveGroup {
                if (sync.platform.historyTransferOptions.isNotEmpty()) {
                    item {
                        ListeningSettingsAction(R.string.history_transfer_title, enabled = !sync.busy) {
                            navigate(sync::openTransfer)
                        }
                    }
                }
                if (sync.connected && !lastFm) {
                    item {
                        ListeningSettingsAction(
                            title = R.string.footprint_rebuild,
                            enabled = !sync.historyOffline && !sync.busy && footprint.phase == null,
                            icon = Icons.Filled.Refresh,
                        ) { sync.startFootprint(rebuild = true) }
                    }
                    item {
                        ListeningSettingsAction(
                            title = R.string.listening_sync_clear_cache,
                            enabled = !sync.busy && (dashboard.refreshing || dashboard.playingNow != null ||
                                dashboard.snapshot != ListeningSnapshot() || footprint.hasCache),
                            icon = Icons.Filled.DeleteOutline,
                            onClick = sync::clearHistory,
                        )
                    }
                }
            }
        }
        sync.notice?.let { MaterialMessage(stringResource(it), Modifier.padding(horizontal = 8.dp)) }
        MaterialSyncHelp(sync, lastFm)
        if (overlay == ListeningSyncOverlay.ACCOUNT && sync.hasCredentials) {
            ListeningDangerButton(R.string.listening_sync_disconnect) { navigate(sync::confirmDisconnect) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialConnectedAccount(sync: ListeningSyncSettingsState, lastFm: Boolean) {
    val context = LocalContext.current
    val platform = stringResource(sync.platform.label)
    ListItem(
        content = { Text(sync.userName ?: platform, style = MaterialTheme.typography.titleMedium) },
        supportingContent = {
            Text(stringResource(R.string.listening_sync_account_subtitle, platform, stringResource(sync.accountStatus())))
        },
        trailingContent = {
            IconButton(onClick = { sync.openProfile(context) }, enabled = !sync.offline) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.listening_sync_profile))
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val buttonModifier = Modifier.weight(1f).fillMaxHeight()
        val buttonPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        FilledTonalButton(
            onClick = sync::editCredentials,
            enabled = !sync.busy,
            modifier = buttonModifier,
            contentPadding = buttonPadding,
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(
                stringResource(if (lastFm) R.string.listening_sync_edit_credentials else R.string.listening_sync_edit_token),
                textAlign = TextAlign.Center,
            )
        }
        FilledTonalButton(
            onClick = {
                if (!lastFm) sync.verifyListenBrainz()
                else if (sync.lastFmPending) sync.finishLastFmAuthorization()
                else sync.authorizeLastFm(context, useDraft = false)
            },
            enabled = !sync.historyOffline && !sync.busy,
            modifier = buttonModifier,
            contentPadding = buttonPadding,
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(
                stringResource(when {
                    !lastFm -> R.string.listenbrainz_verify
                    sync.lastFmPending -> R.string.lastfm_finish_connect
                    else -> R.string.lastfm_reauthorize
                }),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialSyncHelp(sync: ListeningSyncSettingsState, lastFm: Boolean) {
    val requester = remember { BringIntoViewRequester() }
    val expanded = remember { MutableTransitionState(false) }
    expanded.targetState = sync.helpExpanded
    val rotation by animateFloatAsState(
        targetValue = if (sync.helpExpanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "syncHelpArrow",
    )
    val sizeSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val fadeSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    SettingsCard {
        ListItem(
            modifier = Modifier.clickable(role = Role.Button) { sync.helpExpanded = !sync.helpExpanded }
                .semantics {
                    if (sync.helpExpanded) collapse {
                        sync.helpExpanded = false
                        true
                    } else expand {
                        sync.helpExpanded = true
                        true
                    }
                },
            content = { Text(stringResource(R.string.listening_sync_help)) },
            trailingContent = {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(rotation))
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        AnimatedVisibility(
            visibleState = expanded,
            enter = expandVertically(animationSpec = sizeSpec, expandFrom = Alignment.Top) + fadeIn(animationSpec = fadeSpec),
            exit = shrinkVertically(animationSpec = sizeSpec, shrinkTowards = Alignment.Top) + fadeOut(animationSpec = fadeSpec),
        ) {
            Column(
                Modifier.bringIntoViewRequester(requester).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.listening_sync_conditions), style = style)
                Text(stringResource(R.string.listening_sync_playback_conditions), style = style)
                Text(stringResource(if (lastFm) R.string.lastfm_description else R.string.listening_sync_privacy), style = style)
                if (!lastFm) Text(stringResource(R.string.footprint_privacy), style = style)
            }
        }
    }
    if (expanded.isIdle && expanded.currentState) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
}

@Composable
private fun MaterialCredentials(sync: ListeningSyncSettingsState) {
    val context = LocalContext.current
    val lastFm = sync.platform == ListeningSyncPlatform.LAST_FM
    val canConnect = !sync.historyOffline && !sync.busy
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(if (lastFm) R.string.lastfm_api_credentials else R.string.listenbrainz_token_title),
            style = MaterialTheme.typography.titleMedium)
        Text(stringResource(when {
            lastFm && sync.lastFmPending -> R.string.lastfm_auth_opened
            lastFm -> R.string.lastfm_credentials_note
            sync.listenBrainzAccount != null && !sync.verifiedListenBrainz -> R.string.listenbrainz_pending_note
            else -> R.string.listenbrainz_token_note
        }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (lastFm) {
            OutlinedTextField(sync.apiKey, { sync.apiKey = it }, Modifier.fillMaxWidth(), enabled = !sync.busy,
                label = { Text(stringResource(R.string.lastfm_api_key)) }, singleLine = true)
            OutlinedSecureTextField(
                state = rememberBoundTextFieldState(sync.apiSecret) { sync.apiSecret = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !sync.busy,
                textObfuscationMode = TextObfuscationMode.Hidden,
                label = { Text(stringResource(R.string.lastfm_api_secret)) },
            )
            if (sync.lastFmPending) Button(onClick = sync::finishLastFmAuthorization, Modifier.fillMaxWidth(), enabled = canConnect) {
                Text(stringResource(R.string.lastfm_finish_connect))
            }
            Button(onClick = { sync.authorizeLastFm(context, useDraft = true) }, Modifier.fillMaxWidth(),
                enabled = canConnect && sync.apiKey.isNotBlank() && sync.apiSecret.isNotBlank()) {
                Text(stringResource(R.string.lastfm_open_auth))
            }
            if (!sync.connected) TextButton(onClick = sync::saveLastFmCredentials,
                enabled = !sync.busy && sync.apiKey.isNotBlank() && sync.apiSecret.isNotBlank()) {
                Text(stringResource(R.string.lastfm_save_credentials))
            }
            TextButton(onClick = { sync.openLink(context, LastFmApiClient.API_KEY_CREATE_URL) }, enabled = !sync.offline) {
                Text(stringResource(R.string.lastfm_create_api_key))
            }
        } else {
            OutlinedSecureTextField(
                state = rememberBoundTextFieldState(sync.token) { sync.token = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !sync.busy,
                textObfuscationMode = TextObfuscationMode.Hidden,
                label = { Text(stringResource(R.string.listenbrainz_token)) },
            )
            Button(onClick = sync::verifyListenBrainz, Modifier.fillMaxWidth(),
                enabled = canConnect && (sync.token.isNotBlank() || (!sync.connected && sync.listenBrainzAccount != null))) {
                Text(stringResource(R.string.listenbrainz_verify))
            }
            TextButton(onClick = { sync.openLink(context, ListenBrainzApiClient.SETTINGS_URL) }, enabled = !sync.offline) {
                Text(stringResource(R.string.listenbrainz_open_settings))
            }
        }
    }
}

@Composable
internal fun ListeningCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        content = content,
    )
}

@Composable
private fun listeningRowColors() = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)

@Composable
private fun listeningRowShape(first: Boolean, last: Boolean): RoundedCornerShape {
    val shape = MaterialTheme.shapes.extraLarge
    val square = CornerSize(0.dp)
    return RoundedCornerShape(
        topStart = if (first) shape.topStart else square,
        topEnd = if (first) shape.topEnd else square,
        bottomStart = if (last) shape.bottomStart else square,
        bottomEnd = if (last) shape.bottomEnd else square,
    )
}
