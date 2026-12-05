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

import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.lastfm.ListeningHistoryPages
import com.example.islandlyrics.feature.lastfm.ListeningHistoryRow
import com.example.islandlyrics.feature.lastfm.ListeningSyncCover
import com.example.islandlyrics.feature.lastfm.ListeningSyncOverlay
import com.example.islandlyrics.feature.lastfm.ListeningSyncPlatform
import com.example.islandlyrics.feature.lastfm.ListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.ListeningSyncTab
import com.example.islandlyrics.feature.lastfm.compactLabel
import com.example.islandlyrics.feature.lastfm.currentTrack
import com.example.islandlyrics.feature.lastfm.label
import com.example.islandlyrics.feature.lastfm.listeningChartRangeOptions
import com.example.islandlyrics.feature.lastfm.listeningCount
import com.example.islandlyrics.feature.lastfm.listeningHistoryPageLabel
import com.example.islandlyrics.feature.lastfm.relativeListeningTime
import com.example.islandlyrics.feature.lastfm.rememberListeningClock
import com.example.islandlyrics.feature.lastfm.rememberListeningHistoryListState
import com.example.islandlyrics.feature.lastfm.rememberListeningHistoryPages
import com.example.islandlyrics.feature.lastfm.rememberListeningSyncSettingsState
import com.example.islandlyrics.feature.lastfm.todayIsCurrent
import com.example.islandlyrics.integration.lastfm.LastFmApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.scrobble.LISTENING_CHART_SIZES
import com.example.islandlyrics.integration.scrobble.ListeningChartDimension
import com.example.islandlyrics.integration.scrobble.ListeningDashboard
import com.example.islandlyrics.integration.scrobble.ListeningRank
import com.example.islandlyrics.integration.scrobble.ListeningSnapshot
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastFmSettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val sync = rememberListeningSyncSettingsState()
    val history by sync.dashboard.collectAsState()
    val dashboard = history.takeIf { it.account == sync.listenBrainzAccount } ?: ListeningDashboard()
    val now = rememberListeningClock()

    MaterialBlurScaffold(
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
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val readableWidth = LocalAppWindowLayout.current.maxReadableWidth
            val inset = if (readableWidth != Dp.Unspecified && maxWidth > readableWidth) {
                (maxWidth - readableWidth) / 2
            } else 0.dp

            if (sync.initializing) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                val notice = sync.notice.takeIf { sync.overlay == null && sync.connected }
                val pages = if (sync.connected && sync.platform == ListeningSyncPlatform.LISTENBRAINZ &&
                    sync.visibleTab == ListeningSyncTab.OVERVIEW
                ) rememberListeningHistoryPages(dashboard, sync.collapseRepeats) else null
                val page = pages?.loadedPage(sync.historyPage) ?: 1
                val expandedGroups = sync.expandedGroups
                val rows = remember(pages, page, expandedGroups) { pages?.rows(page, expandedGroups).orEmpty() }
                val listState = rememberListeningHistoryListState(page, pages != null, notice != null)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().imePadding(),
                    contentPadding = padding.adaptiveContentPadding(
                        layoutDirection = LocalLayoutDirection.current,
                        extraTop = 12.dp, extraStart = inset + 16.dp, extraEnd = inset + 16.dp, extraBottom = 24.dp,
                    ),
                ) {
                    if (sync.connected) item {
                        MaterialAccountCard(sync)
                    }
                    item {
                        MaterialSegments(
                            labels = sync.tabs.map { stringResource(it.label) },
                            selected = sync.tabs.indexOf(sync.visibleTab),
                            onSelect = { sync.selectTab(sync.tabs[it]) },
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                    if (!sync.connected) item {
                        ListeningCard(Modifier.padding(bottom = 12.dp)) {
                            MaterialCredentials(sync, inSheet = false)
                        }
                    }
                    notice?.let { message -> item { MaterialMessage(stringResource(message)) } }

                    if (sync.visibleTab == ListeningSyncTab.RULES) {
                        item { MaterialRules(sync) }
                    } else if (sync.platform == ListeningSyncPlatform.LAST_FM) {
                        item { MaterialLastFmInfo(sync) }
                    } else if (pages != null) {
                        item { MaterialKpis(dashboard, now) }
                        item { MaterialHistoryHeader(sync, dashboard, now) }
                        dashboard.issue?.let { issue -> item {
                            MaterialMessage(stringResource(issue.label), Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow))
                        } }
                        val snapshot = dashboard.snapshot
                        val current = if (page == 1) dashboard.currentTrack(now, sync.historyOffline) else null
                        val totals = snapshot.allTimeSongCounts()
                        if (current != null) item {
                            MaterialTrackRow(sync, current, null, now, totals[current.identity], divider = rows.isNotEmpty())
                        }
                        itemsIndexed(rows, key = { _, row -> row.record.key.toString() }) { index, row ->
                            MaterialTrackRow(sync, row.record.track, row, now, totals[row.record.track.identity],
                                divider = index < rows.lastIndex)
                        }
                        if (rows.isEmpty() && current == null && !dashboard.refreshing) item {
                            MaterialMessage(stringResource(if (snapshot.recent == null) {
                                R.string.listening_sync_no_cache
                            } else R.string.listening_sync_no_recent), Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow))
                        }
                        item { MaterialHistoryPager(sync, dashboard, pages, page) }
                    } else if (sync.connected) {
                        val chart = dashboard.snapshot.chart(sync.selectedChart)
                        item { MaterialChartHeader(sync, dashboard, chart?.updatedAt, now) }
                        dashboard.issue?.let { issue -> item { MaterialMessage(stringResource(issue.label)) } }
                        val ranks = chart?.value.orEmpty().take(sync.chartLimit)
                        val max = ranks.maxOfOrNull(ListeningRank::count) ?: 1L
                        items(ranks.size) { index ->
                            MaterialRankRow(ranks[index], index, max,
                                Modifier.clip(listeningRowShape(first = index == 0, last = index == ranks.lastIndex)),
                                divider = index < ranks.lastIndex)
                        }
                        if (ranks.isEmpty() && !dashboard.refreshing && dashboard.issue == null) item {
                            MaterialMessage(stringResource(if (chart == null) R.string.listening_sync_no_cache
                                else R.string.listening_sync_no_chart))
                        }
                    }
                }
            }
        }
        MaterialAccountOverlay(sync, dashboard)
    }
}

@Composable
private fun MaterialPlatformMenu(sync: ListeningSyncSettingsState) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.padding(end = 4.dp)) {
        TextButton(onClick = { expanded = true }, enabled = !sync.initializing) {
            Text(stringResource(sync.platform.label), style = MaterialTheme.typography.labelMedium, maxLines = 1)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialSegments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val colors = SegmentedButtonDefaults.colors(
        activeContainerColor = scheme.surfaceContainerLow,
        activeContentColor = scheme.onSurface,
        inactiveContainerColor = Color.Transparent,
        inactiveContentColor = scheme.onSurfaceVariant,
    )
    SingleChoiceSegmentedButtonRow(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(scheme.surfaceContainerHighest).padding(3.dp),
        space = 0.dp,
    ) {
        labels.forEachIndexed { index, label ->
            SegmentedButton(
                selected = selected == index,
                onClick = { onSelect(index) },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.height(40.dp),
                colors = colors,
                border = BorderStroke(0.dp, Color.Transparent),
                contentPadding = PaddingValues(horizontal = 4.dp),
                icon = {},
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
private fun MaterialAccountCard(sync: ListeningSyncSettingsState) {
    val connected = stringResource(R.string.listening_sync_connected)
    ListeningCard {
        ListItem(
            modifier = Modifier.clickable(role = Role.Button, onClick = sync::openAccount),
            headlineContent = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(sync.userName ?: stringResource(sync.platform.label), Modifier.weight(1f, fill = false),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Badge(Modifier.semantics { contentDescription = connected }, containerColor = colorResource(R.color.status_active))
                }
            },
            supportingContent = {
                Text(stringResource(R.string.listening_sync_account_subtitle,
                    stringResource(sync.platform.label), stringResource(
                        if (sync.platform == ListeningSyncPlatform.LAST_FM) R.string.lastfm_api_credentials
                        else R.string.listenbrainz_token_title,
                    )), maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            trailingContent = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(stringResource(R.string.listening_sync_account_settings), Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            },
            colors = listeningRowColors(),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MaterialSwitchRow(
            stringResource(sync.platform.syncLabel), stringResource(sync.targetStatus()),
            sync.isSelected(sync.platform), sync::setTarget, enabled = sync.enabled,
        )
    }
}

@Composable
private fun MaterialSwitchRow(
    title: String, summary: String, checked: Boolean, onChecked: (Boolean) -> Unit, enabled: Boolean = true,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        trailingContent = { Switch(checked, onChecked, enabled = enabled) },
        colors = listeningRowColors(),
    )
}

@Composable
private fun MaterialKpis(dashboard: ListeningDashboard, now: Long) {
    val snapshot = dashboard.snapshot
    val totals = snapshot.totals
    ListeningCard(Modifier.padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(
                (if (totals != null && !dashboard.todayIsCurrent(now)) R.string.listening_sync_previous_today
                    else R.string.listening_sync_today) to totals?.value?.today,
                R.string.listening_sync_week to totals?.value?.week,
                R.string.listening_sync_total to snapshot.allTime?.value,
            ).forEachIndexed { index, (label, count) ->
                if (index != 0) VerticalDivider(Modifier.height(32.dp), thickness = 0.5.dp)
                Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(listeningCount(count), style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(label), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MaterialHistoryHeader(sync: ListeningSyncSettingsState, dashboard: ListeningDashboard, now: Long) {
    Row(
        Modifier.fillMaxWidth().clip(listeningRowShape(first = true, last = false))
            .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.listening_sync_recent), style = MaterialTheme.typography.titleSmall, maxLines = 1)
        TextButton(onClick = sync::toggleCollapse, contentPadding = PaddingValues(horizontal = 8.dp)) {
            Text(stringResource(if (sync.collapseRepeats) R.string.listening_sync_show_all
                else R.string.listening_sync_collapse), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            dashboard.snapshot.recent?.let {
                Text(stringResource(R.string.listening_sync_updated, relativeListeningTime(now, it.updatedAt)),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        MaterialRefresh(sync, dashboard)
    }
}

@Composable
private fun MaterialChartHeader(sync: ListeningSyncSettingsState, dashboard: ListeningDashboard, updatedAt: Long?, now: Long) {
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
            if (updatedAt != null) {
                val relative = relativeListeningTime(now, updatedAt)
                val description = stringResource(R.string.listening_sync_updated, relative)
                Text(relative, Modifier.clearAndSetSemantics { contentDescription = description },
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        MaterialRefresh(sync, dashboard)
    }
}

@Composable
private fun MaterialChartFilter(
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

@Composable
private fun MaterialRefresh(sync: ListeningSyncSettingsState, dashboard: ListeningDashboard) {
    IconButton(onClick = sync::refreshHistory,
        enabled = !sync.historyOffline && !dashboard.refreshing && !dashboard.older.loading &&
            !sync.loadingHistoryPage && !sync.cleaningHistory) {
        if (dashboard.refreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Icon(Icons.Default.Refresh, stringResource(R.string.listening_sync_refresh))
    }
}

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
            FilledTonalIconButton(onClick = { sync.showHistoryPage(page - 1) }, enabled = page > 1) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.listening_sync_history_previous))
            }
            FilledTonalButton(
                onClick = { sync.showHistoryPage(1) },
                enabled = page > 1,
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
                if (sync.loadingHistoryPage) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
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
) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        ListItem(
            headlineContent = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(track.title, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                val subtitle = if (count != null) stringResource(R.string.listening_sync_artist_count, track.artist,
                    listeningCount(count)) else track.artist
                Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            leadingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row?.child == true) VerticalDivider(Modifier.height(30.dp).padding(end = 10.dp), thickness = 0.5.dp)
                    ListeningSyncCover(track, !sync.historyOffline && !sync.cleaningHistory,
                        Modifier.size(if (row?.child == true) 34.dp else 44.dp).clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            trailingContent = {
                if (row == null) Badge(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) { Text(stringResource(R.string.listening_sync_playing_now)) }
                else Text(relativeListeningTime(now, row.record.listenedAt),
                    style = MaterialTheme.typography.labelSmall, maxLines = 1)
            },
            colors = listeningRowColors(),
        )
        if (divider) HorizontalDivider(Modifier.padding(start = 76.dp, end = 16.dp), thickness = 0.5.dp)
    }
}

@Composable
private fun MaterialRankRow(rank: ListeningRank, index: Int, max: Long, modifier: Modifier, divider: Boolean) {
    val colors = MaterialTheme.colorScheme
    val numberStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    Column(modifier.fillMaxWidth().background(colors.surfaceContainerLow)) {
        ListItem(
            headlineContent = { Text(rank.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = if (rank.artist != null) {
                { Text(rank.artist, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            } else null,
            leadingContent = {
                Text(listeningCount((index + 1).toLong()), Modifier.width(28.dp), color = colors.primary,
                    style = numberStyle, textAlign = TextAlign.Center, maxLines = 1)
            },
            trailingContent = {
                Text(stringResource(R.string.listening_sync_play_count, listeningCount(rank.count)),
                    style = numberStyle, color = colors.onSurfaceVariant, maxLines = 1)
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

@Composable
private fun MaterialMessage(message: String, modifier: Modifier = Modifier) {
    Text(message, modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun MaterialLastFmInfo(sync: ListeningSyncSettingsState) {
    val context = LocalContext.current
    ListeningCard {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.listening_sync_lastfm_reading), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { sync.openLink(context, ListeningSyncSettingsState.LAST_FM_HOME) },
                enabled = !sync.offline) { Text(stringResource(R.string.listening_sync_lastfm_home)) }
        }
    }
}

@Composable
private fun MaterialRules(sync: ListeningSyncSettingsState) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ListeningCard {
            MaterialSwitchRow(
                stringResource(R.string.listening_sync_master_switch),
                stringResource(if (sync.offline) R.string.listening_sync_offline_paused else R.string.listening_sync_conditions),
                sync.enabled, sync::setSyncEnabled, enabled = sync.enabled || !sync.offline,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ListItem(
                headlineContent = { Text(stringResource(R.string.listening_sync_player_permissions)) },
                supportingContent = { Text(stringResource(R.string.listening_sync_player_rule_note)) },
                modifier = Modifier.clickable(role = Role.Button) { sync.openPlayerPermissions(context) },
                colors = listeningRowColors(),
            )
        }
        ListeningCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.listening_sync_conditions_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.listening_sync_playback_conditions), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.lastfm_privacy_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.listening_sync_privacy), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaterialAccountOverlay(sync: ListeningSyncSettingsState, dashboard: ListeningDashboard) {
    val context = LocalContext.current
    val overlay = sync.overlay ?: return
    if (overlay == ListeningSyncOverlay.DISCONNECT) {
        AlertDialog(
            onDismissRequest = sync::closeOverlay,
            title = { Text(stringResource(R.string.listening_sync_disconnect)) },
            text = { Text(stringResource(if (sync.platform == ListeningSyncPlatform.LISTENBRAINZ)
                R.string.listening_sync_disconnect_history else R.string.listening_sync_disconnect_credentials)) },
            confirmButton = { TextButton(onClick = sync::disconnect) {
                Text(stringResource(R.string.listening_sync_disconnect), color = MaterialTheme.colorScheme.error)
            } },
            dismissButton = { TextButton(onClick = sync::closeOverlay) { Text(stringResource(android.R.string.cancel)) } },
        )
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        ModalBottomSheet(
            onDismissRequest = sync::closeOverlay,
            sheetState = sheetState,
        ) {
            val backDispatcher = (LocalView.current.parent as? DialogWindowProvider)?.window?.onBackInvokedDispatcher
            DisposableEffect(backDispatcher) {
                val callback = OnBackInvokedCallback {
                    scope.launch {
                        sheetState.hide()
                        sync.closeOverlay()
                    }
                }
                backDispatcher?.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
                onDispose { backDispatcher?.unregisterOnBackInvokedCallback(callback) }
            }
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Text(stringResource(R.string.listening_sync_account_settings),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
                if (overlay == ListeningSyncOverlay.CREDENTIALS) {
                    MaterialCredentials(sync, inSheet = true)
                } else {
                    val lastFm = sync.platform == ListeningSyncPlatform.LAST_FM
                    MaterialAccountAction(R.string.listening_sync_profile, enabled = !sync.offline) { sync.openProfile(context) }
                    MaterialAccountAction(if (lastFm) R.string.listening_sync_edit_credentials else R.string.listening_sync_edit_token,
                        enabled = !sync.busy, onClick = sync::editCredentials)
                    MaterialAccountAction(
                        when {
                            !lastFm -> R.string.listenbrainz_verify
                            sync.lastFmPending -> R.string.lastfm_finish_connect
                            else -> R.string.lastfm_reauthorize
                        },
                        enabled = !sync.offline && !sync.busy,
                    ) {
                        if (!lastFm) sync.verifyListenBrainz()
                        else if (sync.lastFmPending) sync.finishLastFmAuthorization()
                        else sync.authorizeLastFm(context, useDraft = false)
                    }
                    if (!lastFm) MaterialAccountAction(R.string.listening_sync_clear_cache,
                        enabled = !sync.busy && (dashboard.refreshing || dashboard.playingNow?.value != null ||
                            dashboard.snapshot != ListeningSnapshot()),
                        onClick = sync::clearHistory)
                    MaterialAccountAction(R.string.listening_sync_disconnect, destructive = true, onClick = sync::confirmDisconnect)
                    sync.notice?.let { MaterialMessage(stringResource(it)) }
                }
            }
        }
    }
}

@Composable
private fun MaterialAccountAction(title: Int, enabled: Boolean = true, destructive: Boolean = false, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(title), color = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            destructive -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurface
        }) },
        modifier = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
    )
}

@Composable
private fun MaterialCredentials(sync: ListeningSyncSettingsState, inSheet: Boolean) {
    val context = LocalContext.current
    val lastFm = sync.platform == ListeningSyncPlatform.LAST_FM
    val canConnect = !sync.offline && !sync.busy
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
            OutlinedTextField(sync.apiSecret, { sync.apiSecret = it }, Modifier.fillMaxWidth(), enabled = !sync.busy,
                label = { Text(stringResource(R.string.lastfm_api_secret)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation())
            if (sync.lastFmPending) Button(onClick = sync::finishLastFmAuthorization, Modifier.fillMaxWidth(), enabled = canConnect) {
                Text(stringResource(R.string.lastfm_finish_connect))
            }
            Button(onClick = { sync.authorizeLastFm(context, useDraft = true) }, Modifier.fillMaxWidth(),
                enabled = canConnect && sync.apiKey.isNotBlank() && sync.apiSecret.isNotBlank()) {
                Text(stringResource(R.string.lastfm_open_auth))
            }
            if (!inSheet) TextButton(onClick = sync::saveLastFmCredentials,
                enabled = !sync.busy && sync.apiKey.isNotBlank() && sync.apiSecret.isNotBlank()) {
                Text(stringResource(R.string.lastfm_save_credentials))
            }
            TextButton(onClick = { sync.openLink(context, LastFmApiClient.API_KEY_CREATE_URL) }, enabled = !sync.offline) {
                Text(stringResource(R.string.lastfm_create_api_key))
            }
        } else {
            OutlinedTextField(sync.token, { sync.token = it }, Modifier.fillMaxWidth(), enabled = !sync.busy,
                label = { Text(stringResource(R.string.listenbrainz_token)) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation())
            Button(onClick = sync::verifyListenBrainz, Modifier.fillMaxWidth(),
                enabled = canConnect && (sync.token.isNotBlank() || (sync.listenBrainzAccount != null && !inSheet))) {
                Text(stringResource(R.string.listenbrainz_verify))
            }
            TextButton(onClick = { sync.openLink(context, ListenBrainzApiClient.SETTINGS_URL) }, enabled = !sync.offline) {
                Text(stringResource(R.string.listenbrainz_open_settings))
            }
        }
        if (!inSheet && (sync.lastFmCredentials.hasApiCredentials && lastFm || sync.listenBrainzAccount != null && !lastFm)) {
            TextButton(onClick = sync::confirmDisconnect) {
                Text(stringResource(R.string.listening_sync_disconnect), color = MaterialTheme.colorScheme.error)
            }
        }
        sync.notice?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun ListeningCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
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
