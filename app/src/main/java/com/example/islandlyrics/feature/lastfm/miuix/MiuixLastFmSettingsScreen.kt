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

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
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
import com.example.islandlyrics.ui.miuix.MiuixSecureTextField
import com.example.islandlyrics.ui.miuix.search.miuixSettingHighlight
import com.example.islandlyrics.ui.miuix.blur.BlurOverlayIconDropdownMenu
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurBackdrop
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.blur.isMiuixSoftGlassEnabled
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.miuix.search.LocalRelatedSettingsNavigator
import com.example.islandlyrics.ui.rememberBoundTextFieldState
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.CollapseList
import top.yukonga.miuix.kmp.icon.symbol.ExpandList
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

@Composable
fun MiuixLastFmSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    targetItemKey: String? = null,
) {
    val sync = rememberListeningSyncSettingsState(targetItemKey)
    if (sync.isDevice && sync.overlay == ListeningSyncOverlay.LOCAL_MERGE_MANAGER) {
        MiuixLocalListeningMergeScreen(merge = sync.mergeState, onBack = sync::closeOverlay)
        return
    }
    val history by sync.dashboard.collectAsState()
    val dashboard = sync.dashboardFor(history)
    val footprintState by sync.footprint.collectAsState()
    val footprint = sync.footprintFor(footprintState)
    val now = rememberListeningClock()
    val title = stringResource(R.string.listening_sync_page_title)
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())

    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                title = title,
                largeTitle = title,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (showBackButton) MiuixTopBarIconButton(onClick = onBack, legacyModifier = Modifier.padding(start = 12.dp)) {
                        MiuixBackIcon(contentDescription = stringResource(R.string.listening_sync_back))
                    }
                },
                actions = { MiuixPlatformMenu(sync) },
            )
        },
        popupHost = { MiuixPopupHost() },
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
                modifier = Modifier.fillMaxSize().imePadding().miuixPageScroll(scrollBehavior),
                contentPadding = padding.adaptiveContentPadding(
                    layoutDirection = LocalLayoutDirection.current,
                    extraTop = 12.dp, extraStart = inset + 16.dp, extraEnd = inset + 16.dp, extraBottom = 24.dp,
                ),
            ) {
                item {
                    MiuixAccountCard(sync, dashboard, footprint,
                        Modifier.miuixSettingHighlight(targetItemKey, LOCAL_LISTENING_SEARCH_TARGET))
                }
                if (sync.hasTabs) item {
                    MiuixSegments(
                        labels = sync.tabs.map { stringResource(it.label) },
                        selected = sync.tabs.indexOf(sync.visibleTab),
                        onSelect = { sync.selectTab(sync.tabs[it]) },
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                notice?.let { message -> item { MiuixMessage(stringResource(message), Modifier.padding(top = 8.dp)) } }

                if (sync.hasTabs && sync.visibleTab == ListeningSyncTab.OVERVIEW) {
                    MiuixListeningFootprint(sync, footprint, now)
                } else if (!sync.initializing && sync.platform == ListeningSyncPlatform.LAST_FM) {
                    item { MiuixLastFmInfo(sync) }
                } else if (pages != null) {
                    item { MiuixHistoryHeader(sync, dashboard, now) }
                    dashboard.issue?.takeUnless { sync.isDevice }?.let { issue -> item {
                        MiuixMessage(stringResource(issue.label), Modifier.background(MiuixTheme.colorScheme.surfaceContainer))
                    } }
                    val snapshot = dashboard.snapshot
                    val current = if (page == 1) dashboard.currentTrack(now, sync.historyOffline) else null
                    val totals = snapshot.allTimeSongCounts()
                    val pending = sync.pendingUploadsFor(page, rows)
                    if (current != null) item {
                        MiuixTrackRow(sync, current, null, now, dashboard.songCount(current, totals, playingNow = true),
                            divider = pending.isNotEmpty() || rows.isNotEmpty())
                    }
                    itemsIndexed(pending, key = { _, entry -> "pending:${entry.id}" }) { index, entry ->
                        MiuixTrackRow(sync, entry.track, entry.historyRow(), now, null,
                            divider = index < pending.lastIndex || rows.isNotEmpty(), pendingLabel = entry.phase.label)
                    }
                    itemsIndexed(rows, key = { _, row -> row.record.key.toString() }) { index, row ->
                        MiuixTrackRow(sync, row.record.track, row, now, dashboard.songCount(row.record.track, totals),
                            divider = index < rows.lastIndex)
                    }
                    if (rows.isEmpty() && pending.isEmpty() && current == null) {
                        val loadingHistory = dashboard.refreshing || sync.loadingHistoryPage ||
                            (sync.isDevice && dashboard.localPage == null && dashboard.issue == null)
                        if (loadingHistory) item {
                            MiuixLoadingRow(Modifier.background(MiuixTheme.colorScheme.surfaceContainer))
                        } else item {
                            MiuixMessage(stringResource(if (sync.isDevice) sync.deviceEmptyLabel else if (snapshot.recent == null) {
                                R.string.listening_sync_no_cache
                            } else R.string.listening_sync_no_recent), Modifier.background(MiuixTheme.colorScheme.surfaceContainer))
                        }
                    }
                    item { MiuixHistoryPager(sync, dashboard, pages, page) }
                } else if (sync.hasTabs && sync.visibleTab == ListeningSyncTab.CHARTS) {
                    val chart = dashboard.snapshot.chart(sync.selectedChart)
                    item { MiuixChartHeader(sync, chart?.updatedAt?.takeUnless { sync.isDevice }, now) }
                    dashboard.issue?.takeUnless { sync.isDevice }?.let { issue -> item { MiuixMessage(stringResource(issue.label)) } }
                    val ranks = chart?.value.orEmpty().take(sync.chartLimit)
                    val max = ranks.maxOfOrNull(ListeningRank::count) ?: 1L
                    items(ranks.size) { index ->
                        val rank = ranks[index]
                        MiuixRankRow(
                            rank = rank,
                            index = index,
                            max = max,
                            modifier = Modifier.clip(listeningRowShape(first = index == 0, last = index == ranks.lastIndex)),
                            divider = index < ranks.lastIndex,
                            actions = if (sync.isDevice && sync.canDeleteRecord && rank.canonicalKey != null) {
                                {
                                    MiuixLocalRankMenu(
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
                        MiuixLoadingRow()
                    } else if (ranks.isEmpty() && dashboard.issue == null) item {
                        val emptyLabel = if (sync.isDevice) {
                            if (dashboard.localRevision != null && !sync.hasDeviceHistory) sync.deviceEmptyLabel
                            else R.string.listening_sync_no_chart
                        } else if (chart == null) {
                            R.string.listening_sync_no_cache
                        } else {
                            R.string.listening_sync_no_chart
                        }
                        MiuixMessage(stringResource(emptyLabel))
                    }
                }
            }
        }
        MiuixHistoryTransferDialogs(sync)
        MiuixLocalProfileSheet(sync)
        if (sync.isDevice) {
            MiuixLocalListeningDialogs(sync)
        } else {
            MiuixAccountOverlay(sync, dashboard, footprint)
        }
    }
}

@Composable
private fun MiuixPlatformMenu(sync: ListeningSyncSettingsState) {
    val useSoftGlassPill = isMiuixSoftGlassEnabled() &&
        LocalMiuixBlurBackdrop.current != null &&
        isRuntimeShaderSupported()
    val entries = ListeningSyncPlatform.entries.map { platform ->
        DropdownItem(
            text = stringResource(platform.label),
            summary = stringResource(sync.connectionLabel(platform)),
            selected = platform == sync.platform,
            onClick = { sync.selectPlatform(platform) },
        )
    }
    BlurOverlayIconDropdownMenu(
        entry = DropdownEntry(items = entries),
        modifier = if (useSoftGlassPill) Modifier else Modifier.padding(end = 4.dp),
        enabled = !sync.initializing,
        minHeight = 44.dp,
        topBarGlassPill = true,
    ) {
        Row(
            modifier = if (useSoftGlassPill) Modifier else Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(sync.platform.toolbarLabel),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            DropdownArrowEndAction(actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions)
        }
    }
}

@Composable
internal fun MiuixSegments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    if (isMiuixSoftGlassEnabled() && isRuntimeShaderSupported()) {
        // Use a separate layer because this control is inside the scaffold's recorded content.
        val backdrop = rememberLayerBackdrop(backgroundColor = colors.surface)
        Box(modifier.fillMaxWidth()) {
            Spacer(Modifier.matchParentSize().clip(CircleShape).layerBackdrop(backdrop))
            GlassSegmentedTabRow(
                tabs = labels,
                selectedIndex = selected,
                onSelect = onSelect,
                backdrop = backdrop,
                modifier = Modifier.fillMaxWidth(),
                height = 42.dp,
                style = GlassDefaults.style(colors.surface.luminance() < 0.5f),
            )
        }
        return
    }
    TabRowWithContour(
        tabs = labels,
        selectedTabIndex = selected,
        onTabSelected = onSelect,
        modifier = modifier.fillMaxWidth(),
        height = 42.dp,
        colors = TabRowDefaults.tabRowColors(
            backgroundColor = lerp(colors.surfaceContainer, colors.onSurface, 0.10f),
            contentColor = colors.onSurfaceVariantSummary,
            selectedBackgroundColor = colors.surfaceContainer,
            selectedContentColor = colors.onSurface,
        ),
    )
}

@Composable
private fun MiuixAccountCard(
    sync: ListeningSyncSettingsState,
    dashboard: ListeningDashboard,
    footprint: ListeningFootprint,
    modifier: Modifier = Modifier,
) {
    val theme = MiuixTheme.textStyles
    val colors = MiuixTheme.colorScheme
    val status = stringResource(sync.accountStatus())
    val dot = when {
        sync.reporting -> colorResource(R.color.status_active)
        sync.connected -> colors.error
        else -> colors.onSurfaceVariantSummary
    }
    val refreshing = dashboard.refreshing || footprint.phase != null ||
        sync.visibleTab == ListeningSyncTab.OVERVIEW && footprint.regions[sync.footprintRange]?.loading == true
    Card(Modifier.fillMaxWidth()) {
        BasicComponent(
            modifier = modifier,
            startAction = if (sync.isDevice) {
                {
                    val localAvatar = rememberLocalProfileAvatar(sync.localAvatarRevision)
                    val avatarInitial = firstAvatarGlyph(sync.localProfileName)
                    val profileDesc = stringResource(R.string.local_listening_profile_title)
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (avatarInitial != null || localAvatar != null) {
                                    colors.primary.copy(alpha = 0.16f)
                                } else {
                                    colors.secondaryContainer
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
                                style = theme.title4,
                                color = colors.primary,
                                maxLines = 1,
                                modifier = Modifier.semantics { contentDescription = profileDesc },
                            )
                            else -> Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Music1),
                                contentDescription = profileDesc,
                                tint = colors.onSurfaceVariantSummary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            } else null,
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sync.canRefresh) IconButton(
                        onClick = sync::refreshHistory,
                        enabled = !sync.historyOffline && !refreshing && !dashboard.older.loading &&
                            !sync.loadingHistoryPage && !sync.cleaningHistory,
                        minHeight = 44.dp, minWidth = 44.dp,
                    ) {
                        if (refreshing) CircularProgressIndicator(Modifier.size(20.dp))
                        else Icon(rememberSymbolPainter(MiuixIcons.Symbol.Refresh), stringResource(R.string.listening_sync_refresh), Modifier.size(20.dp))
                    }
                    if (sync.platform.requiresAccount && !sync.connected) TextButton(
                        text = stringResource(R.string.listening_sync_login),
                        onClick = sync::login,
                        enabled = !sync.initializing && !sync.busy,
                        minWidth = 0.dp, insideMargin = PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                    IconButton(onClick = sync::openSettings, enabled = !sync.initializing,
                        minHeight = 44.dp, minWidth = 44.dp) {
                        Icon(rememberSymbolPainter(MiuixIcons.Symbol.Settings), stringResource(sync.settingsLabel), Modifier.size(20.dp))
                    }
                }
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(sync.userName ?: stringResource(sync.platform.label), Modifier.weight(1f, fill = false),
                    style = theme.title4, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Badge(containerColor = dot)
            }
            Text(when {
                sync.isDevice -> sync.deviceHint?.let { stringResource(it) } ?: status
                sync.connected -> stringResource(R.string.listening_sync_account_subtitle, stringResource(sync.platform.label), status)
                sync.initializing || sync.hasCredentials -> status
                else -> stringResource(R.string.listening_sync_connect_hint)
            }, style = theme.body2, color = colors.onSurfaceVariantSummary)
        }
    }
}

@Composable
private fun MiuixHistoryHeader(sync: ListeningSyncSettingsState, dashboard: ListeningDashboard, now: Long) {
    val colors = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    Row(
        Modifier.fillMaxWidth().padding(top = ListeningSectionTopSpacing)
            .clip(listeningRowShape(first = true, last = false))
            .background(colors.surfaceContainer).padding(horizontal = ListeningCardHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.listening_sync_recent), style = textStyles.title4, maxLines = 1)
        TextButton(
            text = stringResource(if (sync.collapseRepeats) R.string.listening_sync_show_all else R.string.listening_sync_collapse),
            onClick = sync::toggleCollapse,
            minWidth = 0.dp,
            minHeight = 40.dp,
            insideMargin = PaddingValues(horizontal = 8.dp),
            textStyle = textStyles.footnote2,
            colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            dashboard.snapshot.recent?.takeUnless { sync.isDevice || it.updatedAt <= 0L }?.let {
                Text(stringResource(R.string.listening_sync_updated, relativeListeningTime(now, it.updatedAt)),
                    style = textStyles.footnote2, color = colors.onSurfaceVariantSummary,
                    textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MiuixChartHeader(sync: ListeningSyncSettingsState, updatedAt: Long?, now: Long) {
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MiuixChartFilter(
            labels = listeningChartRangeOptions.map { stringResource(it.label) },
            selected = listeningChartRangeOptions.indexOf(sync.chartRange),
            onSelect = { sync.chartRange = listeningChartRangeOptions[it] },
            selectedLabel = stringResource(sync.chartRange.compactLabel),
        )
        MiuixChartFilter(
            labels = ListeningChartDimension.entries.map { stringResource(it.label) },
            selected = sync.chartDimension.ordinal,
            onSelect = { sync.chartDimension = ListeningChartDimension.entries[it] },
        )
        MiuixChartFilter(
            labels = LISTENING_CHART_SIZES.map { stringResource(R.string.listening_sync_chart_top, it) },
            selected = LISTENING_CHART_SIZES.indexOf(sync.chartLimit),
            onSelect = { sync.chartLimit = LISTENING_CHART_SIZES[it] },
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (sync.isDevice) {
                val count = sync.mergeState.summary.suggestionCount
                TextButton(
                    text = if (count > 0) stringResource(R.string.local_merge_manage_badge, count)
                    else stringResource(R.string.local_merge_manage_short),
                    onClick = { sync.openLocalMergeManager() },
                    minWidth = 0.dp,
                    minHeight = 36.dp,
                    insideMargin = PaddingValues(horizontal = 8.dp),
                    textStyle = MiuixTheme.textStyles.footnote2,
                    colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = MiuixTheme.colorScheme.primary),
                )
            } else if (updatedAt != null && updatedAt > 0L) {
                val relative = relativeListeningTime(now, updatedAt)
                val description = stringResource(R.string.listening_sync_updated, relative)
                Text(relative, Modifier.clearAndSetSemantics { contentDescription = description },
                    style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun MiuixChartFilter(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    selectedLabel: String = labels[selected],
) {
    val labelColor = MiuixTheme.colorScheme.onBackgroundVariant
    BlurOverlayIconDropdownMenu(
        entry = DropdownEntry(items = labels.mapIndexed { index, label ->
            DropdownItem(text = label, selected = index == selected, onClick = { onSelect(index) })
        }),
        minHeight = 36.dp,
        minWidth = 0.dp,
        cornerRadius = 10.dp,
    ) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = selectedLabel,
                style = MiuixTheme.textStyles.subtitle,
                color = labelColor,
                maxLines = 1,
            )
            DropdownArrowEndAction(actionColor = labelColor)
        }
    }
}

@Composable
private fun MiuixHistoryPager(
    sync: ListeningSyncSettingsState,
    dashboard: ListeningDashboard,
    pages: ListeningHistoryPages,
    page: Int,
) {
    val colors = MiuixTheme.colorScheme
    val label = listeningHistoryPageLabel(page, pages.totalPages(dashboard.snapshot.allTime?.value, dashboard.historyExhausted))
    val firstPage = stringResource(R.string.listening_sync_history_first)
    val canGoBack = page > 1 && !sync.loadingHistoryPage
    val canGoForward = !sync.loadingHistoryPage && !sync.cleaningHistory &&
        (pages.hasPage(page + 1) || sync.canLoadOlderHistory(dashboard))
    Column(
        Modifier.fillMaxWidth().clip(listeningRowShape(first = false, last = true))
            .background(colors.surfaceContainer).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(
                onClick = { sync.showHistoryPage(page - 1) },
                modifier = Modifier.semantics(mergeDescendants = true) { if (!canGoBack) disabled() },
                enabled = canGoBack,
                minHeight = 44.dp,
                minWidth = 44.dp,
            ) {
                Icon(rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward), stringResource(R.string.listening_sync_history_previous), Modifier.size(20.dp),
                    tint = if (canGoBack) colors.onSurface else colors.onSurfaceVariantSummary)
            }
            TextButton(
                text = label,
                onClick = { sync.showHistoryPage(1) },
                enabled = canGoBack,
                modifier = Modifier.weight(1f, fill = false).semantics { if (canGoBack) onClick(label = firstPage, action = null) },
                cornerRadius = 22.dp,
                minHeight = 44.dp,
                minWidth = 0.dp,
                insideMargin = PaddingValues(horizontal = 14.dp),
                colors = ButtonDefaults.textButtonColors(
                    color = colors.secondaryContainer,
                    disabledColor = colors.secondaryContainer,
                    textColor = colors.onSurface,
                    disabledTextColor = colors.onSurface,
                ),
                textStyle = MiuixTheme.textStyles.footnote1,
            )
            IconButton(
                onClick = { sync.nextHistoryPage(pages) },
                modifier = Modifier.semantics(mergeDescendants = true) { if (!canGoForward) disabled() },
                enabled = canGoForward,
                minHeight = 44.dp,
                minWidth = 44.dp,
            ) {
                if (sync.loadingHistoryPage) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Icon(rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward), stringResource(R.string.listening_sync_history_next), Modifier.size(20.dp),
                    tint = if (canGoForward) colors.onSurface else colors.onSurfaceVariantSummary)
            }
        }
        sync.olderHistoryHint(dashboard, pages, page)?.let {
            Text(stringResource(it), Modifier.padding(top = 4.dp, bottom = 8.dp),
                style = MiuixTheme.textStyles.footnote2, color = colors.onSurfaceVariantSummary,
                textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun MiuixTrackRow(
    sync: ListeningSyncSettingsState,
    track: ListeningTrack,
    row: ListeningHistoryRow?,
    now: Long,
    count: Long?,
    divider: Boolean,
    pendingLabel: Int? = null,
) {
    val colors = MiuixTheme.colorScheme
    val theme = MiuixTheme.textStyles
    val badge = pendingLabel ?: R.string.listening_sync_playing_now.takeIf { row == null }
    Column(Modifier.fillMaxWidth().background(colors.surfaceContainer)) {
        BasicComponent(
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            startAction = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row?.child == true) VerticalDivider(Modifier.height(30.dp).padding(end = 10.dp), thickness = 0.5.dp)
                    val size = if (row?.child == true) 34.dp else 44.dp
                    ListeningSyncCover(
                        track = track,
                        allowNetwork = sync.coverNetworkAllowed,
                        playingNow = row == null,
                        modifier = Modifier.size(size).clip(RoundedCornerShape(8.dp)).background(colors.secondaryContainer),
                    ) {
                        Icon(rememberSymbolPainter(MiuixIcons.Symbol.Music1), contentDescription = null, Modifier.size(20.dp), tint = colors.onSurfaceVariantSummary)
                    }
                }
            },
            endActions = {
                if (badge != null) Badge(containerColor = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                    Text(stringResource(badge), maxLines = 1)
                } else if (row != null && sync.canDeleteRecord) MiuixLocalRecordMenu(
                    hasVariantsOrRaw = track.groupId != null || track.variantCount > 1 ||
                        track.rawTitle != null || track.rawArtist != null || track.playerPackage != null,
                    onMerge = { sync.mergeState.openPickerForTrack(track) },
                    onRename = { sync.mergeState.openRenameForTrack(track) },
                    onShowVariants = { sync.mergeState.openVariantsForRecord(row.record) },
                    onDelete = { sync.requestLocalDelete(row.record) },
                )
                else if (row != null && !sync.isDevice) Text(relativeListeningTime(now, row.record.listenedAt),
                    style = theme.footnote2, color = colors.onSurfaceVariantSummary, maxLines = 1)
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(track.title.ifBlank { stringResource(R.string.listening_sync_unknown_track) }, Modifier.weight(1f, fill = false), style = theme.body1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (row != null && row.repeatCount > 1) Badge(
                    modifier = Modifier.clickable(role = Role.Button) { sync.toggleGroup(row.record.key) },
                    containerColor = colors.secondaryContainer,
                    contentColor = colors.onSurface,
                ) {
                    Text(stringResource(if (row.expanded) R.string.listening_sync_repeats_expanded
                        else R.string.listening_sync_repeats, row.repeatCount), style = theme.footnote2, maxLines = 1)
                }
            }
            val artist = track.artist.ifBlank { stringResource(R.string.media_control_unknown_artist) }
            Text(if (count != null) stringResource(R.string.listening_sync_artist_count, artist, listeningCount(count)) else artist,
                style = theme.footnote1, color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if ((sync.isDevice || pendingLabel != null) && row != null) Text(relativeListeningTime(now, row.record.listenedAt),
                style = theme.footnote2, color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        row?.moreFrom?.let { key ->
            TextButton(text = stringResource(R.string.listening_sync_history_more_repeats),
                onClick = { sync.loadMoreGroup(key) }, modifier = Modifier.padding(start = 68.dp))
        }
        if (divider) HorizontalDivider(Modifier.padding(start = 68.dp, end = 12.dp), thickness = 0.5.dp)
    }
}

@Composable
private fun MiuixRankRow(
    rank: ListeningRank,
    index: Int,
    max: Long,
    modifier: Modifier,
    divider: Boolean,
    actions: (@Composable () -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val styles = MiuixTheme.textStyles
    val numberStyle = styles.footnote1.copy(fontFeatureSettings = "tnum")
    Column(modifier.fillMaxWidth().background(colors.surfaceContainer)) {
        BasicComponent(
            startAction = {
                Text(listeningCount((index + 1).toLong()), Modifier.width(28.dp), color = colors.primary,
                    style = numberStyle, textAlign = TextAlign.Center, maxLines = 1)
            },
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.listening_sync_play_count, listeningCount(rank.count)),
                        color = colors.onSurfaceVariantSummary, style = numberStyle, maxLines = 1)
                    actions?.invoke()
                }
            },
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Text(rank.name, style = styles.body1, maxLines = 1, overflow = TextOverflow.Ellipsis)
            rank.artist?.let { artist ->
                Text(artist, style = styles.footnote1, color = colors.onSurfaceVariantSummary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        LinearProgressIndicator(
            progress = (rank.count.toDouble() / max).toFloat(),
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                foregroundColor = colors.primary.copy(alpha = 0.35f),
                backgroundColor = colors.onSurfaceVariantSummary.copy(alpha = 0.10f),
            ),
            height = 2.dp,
        )
        if (divider) HorizontalDivider(Modifier.padding(horizontal = 12.dp), thickness = 0.5.dp)
    }
}

@Composable
private fun MiuixLoadingRow(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(Modifier.size(16.dp))
        Text(
            stringResource(R.string.listening_sync_loading_data),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun MiuixMessage(message: String, modifier: Modifier = Modifier) {
    Text(message, modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
}

@Composable
private fun MiuixLastFmInfo(sync: ListeningSyncSettingsState) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.listening_sync_lastfm_reading), style = MiuixTheme.textStyles.body2)
            TextButton(
                text = stringResource(R.string.listening_sync_lastfm_home),
                onClick = { sync.openLink(context, ListeningSyncSettingsState.LAST_FM_HOME) },
                enabled = !sync.offline,
            )
        }
    }
}

@Composable
private fun MiuixAccountOverlay(
    sync: ListeningSyncSettingsState,
    dashboard: ListeningDashboard,
    footprint: ListeningFootprint,
) {
    val context = LocalContext.current
    val relatedSettings = LocalRelatedSettingsNavigator.current
    val overlay = sync.overlay
    val lastFm = sync.platform == ListeningSyncPlatform.LAST_FM
    val credentials = remember { BringIntoViewRequester() }
    val helpRequester = remember { BringIntoViewRequester() }
    val hasDataActions = (overlay == ListeningSyncOverlay.ACCOUNT && sync.platform.historyTransferOptions.isNotEmpty()) ||
        (overlay != ListeningSyncOverlay.CREDENTIALS && sync.connected && !lastFm)
    MiuixBlurBottomSheet(
        show = overlay == ListeningSyncOverlay.ACCOUNT || overlay == ListeningSyncOverlay.CREDENTIALS,
        title = stringResource(R.string.listening_sync_settings_title),
        insideMargin = DpSize(16.dp, 16.dp),
        onDismissRequest = sync::closeOverlay,
    ) {
        LaunchedEffect(overlay) {
            if (overlay == ListeningSyncOverlay.CREDENTIALS) {
                withFrameNanos { }
                credentials.bringIntoView()
            }
        }
        LaunchedEffect(sync.helpExpanded) {
            if (sync.helpExpanded) {
                withFrameNanos { }
                helpRequester.bringIntoView()
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).exclude(WindowInsets.ime)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.fillMaxWidth()) {
                SmallTitle(
                    text = stringResource(R.string.listening_sync_rules_section),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                )
                MiuixSheetGroup {
                    SwitchPreference(
                        title = stringResource(R.string.listening_sync_master_switch),
                        summary = if (sync.offline) stringResource(R.string.listening_sync_status_offline) else null,
                        checked = sync.enabled,
                        onCheckedChange = sync::setSyncEnabled,
                        enabled = sync.enabled || !sync.offline,
                    )
                    SwitchPreference(
                        title = stringResource(sync.platform.syncLabel),
                        summary = stringResource(
                            sync.platformSwitchHint() ?: if (sync.isSelected(sync.platform)) {
                                R.string.listening_sync_platform_active
                            } else {
                                R.string.listening_sync_platform_paused
                            }
                        ),
                        checked = sync.isSelected(sync.platform),
                        onCheckedChange = sync::setTarget,
                        enabled = sync.enabled,
                    )
                    ArrowPreference(
                        title = stringResource(R.string.listening_sync_player_permissions),
                        summary = stringResource(R.string.listening_sync_player_rule_note),
                        onClick = {
                            sync.closeOverlay()
                            if (relatedSettings != null) {
                                relatedSettings(SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES))
                            } else sync.openPlayerPermissions(context)
                        },
                    )
                }
            }

            Column(Modifier.fillMaxWidth()) {
                SmallTitle(
                    text = stringResource(R.string.listening_sync_account_section),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                )
                MiuixSheetGroup {
                    if (overlay == ListeningSyncOverlay.CREDENTIALS) {
                        Box(Modifier.bringIntoViewRequester(credentials)) { MiuixCredentials(sync) }
                    } else if (!sync.connected) {
                        ArrowPreference(
                            title = stringResource(R.string.listening_sync_login),
                            summary = stringResource(sync.connectionLabel(sync.platform)),
                            enabled = !sync.busy,
                            onClick = sync::editCredentials,
                        )
                    } else {
                        val colors = MiuixTheme.colorScheme
                        val actionColors = ButtonDefaults.textButtonColors(
                            color = colors.secondaryContainer,
                            disabledColor = colors.secondaryContainer.copy(alpha = 0.6f),
                            textColor = colors.onSurface,
                            disabledTextColor = colors.disabledOnSecondaryVariant,
                        )
                        BasicComponent(
                            title = sync.userName ?: stringResource(sync.platform.label),
                            summary = stringResource(
                                R.string.listening_sync_account_subtitle,
                                stringResource(sync.platform.label),
                                stringResource(sync.accountStatus()),
                            ),
                            endActions = {
                                IconButton(
                                    onClick = { sync.openProfile(context) },
                                    enabled = !sync.offline,
                                    minHeight = 40.dp,
                                    minWidth = 40.dp,
                                ) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.OpenWithOtherApp),
                                        contentDescription = stringResource(R.string.listening_sync_profile),
                                        modifier = Modifier.size(20.dp),
                                        tint = if (!sync.offline) colors.primary else colors.onSurfaceVariantSummary,
                                    )
                                }
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                text = stringResource(
                                    if (lastFm) R.string.listening_sync_edit_credentials
                                    else R.string.listening_sync_edit_token
                                ),
                                onClick = sync::editCredentials,
                                enabled = !sync.busy,
                                modifier = Modifier.weight(1f),
                                cornerRadius = 12.dp,
                                minHeight = 40.dp,
                                minWidth = 0.dp,
                                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                colors = actionColors,
                                textStyle = MiuixTheme.textStyles.footnote1,
                            )
                            TextButton(
                                text = stringResource(when {
                                    !lastFm -> R.string.listenbrainz_verify
                                    sync.lastFmPending -> R.string.lastfm_finish_connect
                                    else -> R.string.lastfm_reauthorize
                                }),
                                onClick = {
                                    if (!lastFm) sync.verifyListenBrainz()
                                    else if (sync.lastFmPending) sync.finishLastFmAuthorization()
                                    else sync.authorizeLastFm(context, useDraft = false)
                                },
                                enabled = !sync.busy && !sync.historyOffline,
                                modifier = Modifier.weight(1f),
                                cornerRadius = 12.dp,
                                minHeight = 40.dp,
                                minWidth = 0.dp,
                                insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                colors = actionColors,
                                textStyle = MiuixTheme.textStyles.footnote1,
                            )
                        }
                    }
                }
            }

            if (hasDataActions) {
                MiuixSheetGroup {
                    if (overlay == ListeningSyncOverlay.ACCOUNT && sync.platform.historyTransferOptions.isNotEmpty()) {
                        ArrowPreference(
                            title = stringResource(R.string.history_transfer_title),
                            enabled = !sync.busy,
                            onClick = sync::openTransfer,
                        )
                    }
                    if (overlay != ListeningSyncOverlay.CREDENTIALS && sync.connected && !lastFm) {
                        ArrowPreference(
                            title = stringResource(R.string.footprint_rebuild),
                            enabled = !sync.historyOffline && !sync.busy && footprint.phase == null,
                            onClick = { sync.startFootprint(rebuild = true) },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.listening_sync_clear_cache),
                            enabled = !sync.busy && (dashboard.refreshing || dashboard.playingNow != null ||
                                dashboard.snapshot != ListeningSnapshot() || footprint.hasCache),
                            onClick = sync::clearHistory,
                        )
                    }
                }
            }

            sync.notice?.let { MiuixMessage(stringResource(it)) }

            MiuixSheetGroup(Modifier.bringIntoViewRequester(helpRequester)) {
                BasicComponent(
                    title = stringResource(R.string.listening_sync_help),
                    onClick = { sync.helpExpanded = !sync.helpExpanded },
                    endActions = {
                        Icon(
                            painter = rememberSymbolPainter(
                                if (sync.helpExpanded) MiuixIcons.Symbol.CollapseList else MiuixIcons.Symbol.ExpandList
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        )
                    },
                )
                AnimatedVisibility(visible = sync.helpExpanded) {
                    Column(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val style = MiuixTheme.textStyles.footnote1
                        val color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        Text(stringResource(R.string.listening_sync_conditions), style = style, color = color)
                        Text(stringResource(R.string.listening_sync_playback_conditions), style = style, color = color)
                        Text(stringResource(if (lastFm) R.string.lastfm_description else R.string.listening_sync_privacy), style = style, color = color)
                        if (!lastFm) Text(stringResource(R.string.footprint_privacy), style = style, color = color)
                    }
                }
            }

            if (sync.hasCredentials) {
                TextButton(
                    text = stringResource(R.string.listening_sync_disconnect),
                    onClick = sync::confirmDisconnect,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                )
            }
        }
    }
    MiuixBlurDialog(
        show = overlay == ListeningSyncOverlay.HISTORY_CONSENT,
        title = stringResource(R.string.listening_sync_history_consent_title),
        summary = stringResource(R.string.footprint_intro_body),
        onDismissRequest = { sync.chooseHistory(false) },
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (sync.notice == R.string.listening_sync_history_choice_failed) {
                Text(stringResource(R.string.listening_sync_history_choice_failed), color = MiuixTheme.colorScheme.error)
            }
            TextButton(text = stringResource(R.string.listening_sync_history_allow), onClick = { sync.chooseHistory(true) },
                modifier = Modifier.fillMaxWidth(), enabled = !sync.busy, colors = ButtonDefaults.textButtonColorsPrimary())
            TextButton(text = stringResource(R.string.listening_sync_history_defer), onClick = { sync.chooseHistory(false) },
                modifier = Modifier.fillMaxWidth(), enabled = !sync.busy)
        }
    }
    MiuixBlurDialog(
        show = overlay == ListeningSyncOverlay.DISCONNECT,
        title = stringResource(R.string.listening_sync_disconnect),
        summary = stringResource(if (lastFm) R.string.listening_sync_disconnect_credentials
            else R.string.listening_sync_disconnect_history),
        onDismissRequest = sync::cancelDisconnect,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(text = stringResource(android.R.string.cancel), onClick = sync::cancelDisconnect, Modifier.weight(1f))
            TextButton(
                text = stringResource(R.string.listening_sync_disconnect),
                onClick = sync::disconnect,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
            )
        }
    }
}

@Composable
internal fun MiuixSheetGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isMiuixSoftGlassEnabled() && isRuntimeShaderSupported()) {
        GlassCard(modifier.fillMaxWidth(), content = content)
    } else {
        val colors = MiuixTheme.colorScheme
        val color = if (colors.surface.luminance() > 0.5f) colors.surfaceContainer else colors.surfaceContainerHigh
        Card(modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(color = color), content = content)
    }
}

private fun listeningRowShape(first: Boolean, last: Boolean): RoundedCornerShape {
    val top = if (first) 16.dp else 0.dp
    val bottom = if (last) 16.dp else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun MiuixCredentials(sync: ListeningSyncSettingsState) {
    val context = LocalContext.current
    val lastFm = sync.platform == ListeningSyncPlatform.LAST_FM
    val canConnect = !sync.historyOffline && !sync.busy
    val theme = MiuixTheme.textStyles
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(if (lastFm) R.string.lastfm_api_credentials else R.string.listenbrainz_token_title), style = theme.title4)
        Text(stringResource(when {
            lastFm && sync.lastFmPending -> R.string.lastfm_auth_opened
            lastFm -> R.string.lastfm_credentials_note
            sync.listenBrainzAccount != null && !sync.verifiedListenBrainz -> R.string.listenbrainz_pending_note
            else -> R.string.listenbrainz_token_note
        }), style = theme.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        if (lastFm) {
            TextField(
                state = rememberBoundTextFieldState(sync.apiKey) { sync.apiKey = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.lastfm_api_key),
                lineLimits = TextFieldLineLimits.SingleLine,
                enabled = !sync.busy,
            )
            MiuixSecureTextField(
                state = rememberBoundTextFieldState(sync.apiSecret) { sync.apiSecret = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.lastfm_api_secret),
                enabled = !sync.busy,
            )
            if (sync.lastFmPending) TextButton(text = stringResource(R.string.lastfm_finish_connect),
                onClick = sync::finishLastFmAuthorization, modifier = Modifier.fillMaxWidth(), enabled = canConnect,
                colors = ButtonDefaults.textButtonColorsPrimary())
            TextButton(
                text = stringResource(R.string.lastfm_open_auth),
                onClick = { sync.authorizeLastFm(context, useDraft = true) },
                modifier = Modifier.fillMaxWidth(),
                enabled = canConnect && sync.apiKey.isNotBlank() && sync.apiSecret.isNotBlank(),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
            if (!sync.connected) TextButton(
                text = stringResource(R.string.lastfm_save_credentials), onClick = sync::saveLastFmCredentials,
                modifier = Modifier.fillMaxWidth(), enabled = !sync.busy && sync.apiKey.isNotBlank() && sync.apiSecret.isNotBlank(),
            )
            TextButton(
                text = stringResource(R.string.lastfm_create_api_key),
                onClick = { sync.openLink(context, LastFmApiClient.API_KEY_CREATE_URL) },
                modifier = Modifier.fillMaxWidth(), enabled = !sync.offline,
            )
        } else {
            MiuixSecureTextField(
                state = rememberBoundTextFieldState(sync.token) { sync.token = it },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.listenbrainz_token),
                enabled = !sync.busy,
            )
            TextButton(
                text = stringResource(R.string.listenbrainz_verify), onClick = sync::verifyListenBrainz,
                modifier = Modifier.fillMaxWidth(),
                enabled = canConnect && (sync.token.isNotBlank() || (!sync.connected && sync.listenBrainzAccount != null)),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
            TextButton(
                text = stringResource(R.string.listenbrainz_open_settings),
                onClick = { sync.openLink(context, ListenBrainzApiClient.SETTINGS_URL) },
                modifier = Modifier.fillMaxWidth(), enabled = !sync.offline,
            )
        }
    }
}
