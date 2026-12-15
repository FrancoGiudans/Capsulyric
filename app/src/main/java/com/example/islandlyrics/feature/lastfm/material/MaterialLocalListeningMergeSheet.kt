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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Badge
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.lastfm.LocalListeningMergeState
import com.example.islandlyrics.feature.lastfm.LocalMergeTab
import com.example.islandlyrics.feature.lastfm.formatLocalDuration
import com.example.islandlyrics.feature.lastfm.labelRes
import com.example.islandlyrics.feature.lastfm.listeningCount
import com.example.islandlyrics.feature.lastfm.resolveLocalPlayerLabel
import com.example.islandlyrics.integration.scrobble.LocalAutoMergedCluster
import com.example.islandlyrics.integration.scrobble.LocalMergeExclusionItem
import com.example.islandlyrics.integration.scrobble.LocalMergeGroupDetail
import com.example.islandlyrics.integration.scrobble.LocalMergeKind
import com.example.islandlyrics.integration.scrobble.LocalMergeSuggestion
import com.example.islandlyrics.integration.scrobble.LocalSuggestionConfidence
import com.example.islandlyrics.integration.scrobble.LocalSuggestionEntity
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.material.blur.MaterialBlurAlertDialog
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor

private val MERGE_KIND_ORDER = listOf(LocalMergeKind.SONG, LocalMergeKind.ARTIST, LocalMergeKind.ALBUM)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MaterialLocalListeningMergeScreen(
    merge: LocalListeningMergeState,
    onBack: () -> Unit,
) {
    BackHandler {
        if (merge.hasActiveDialog) merge.dismissDialogs() else onBack()
    }
    val overview = merge.overview?.takeIf { it.kind == merge.kind }
    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
        containerColor = materialPageContainerColor(),
        topBar = {
            MaterialBlurTopAppBar(
                title = { Text(stringResource(R.string.local_merge_manage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.listening_sync_back))
                    }
                },
                actions = {
                    IconButton(onClick = merge::refreshOverview, enabled = !merge.loadingOverview && !merge.busy) {
                        if (merge.loadingOverview) LoadingIndicator(Modifier.size(20.dp))
                        else Icon(Icons.Default.Refresh, stringResource(R.string.local_merge_rescan))
                    }
                },
                scrollBehavior = topBarScrollBehavior,
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val readableWidth = LocalAppWindowLayout.current.maxReadableWidth
            val inset = if (readableWidth != Dp.Unspecified && maxWidth > readableWidth) (maxWidth - readableWidth) / 2 else 0.dp
            LazyColumn(
                modifier = Modifier.fillMaxSize().imePadding(),
                contentPadding = padding.adaptiveContentPadding(
                    layoutDirection = LocalLayoutDirection.current,
                    extraTop = 12.dp, extraStart = inset + 16.dp, extraEnd = inset + 16.dp, extraBottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    MaterialSegments(
                        labels = MERGE_KIND_ORDER.map { stringResource(it.labelRes) },
                        selected = MERGE_KIND_ORDER.indexOf(merge.kind).coerceAtLeast(0),
                        onSelect = { merge.selectKind(MERGE_KIND_ORDER[it]) },
                    )
                }
                item {
                    val tabLabels = listOf(
                        formatTabLabel(R.string.local_merge_tab_suggestions, overview?.suggestions?.size),
                        formatTabLabel(R.string.local_merge_tab_merged, overview?.let { it.manualGroups.size + it.autoClusters.size }),
                        formatTabLabel(R.string.local_merge_tab_ignored, overview?.exclusions?.size),
                    )
                    MaterialSegments(
                        labels = tabLabels,
                        selected = merge.tab.ordinal,
                        onSelect = { merge.selectTab(LocalMergeTab.entries[it]) },
                    )
                }
                merge.notice?.let { msg ->
                    item {
                        Text(
                            stringResource(msg),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
                if (overview == null && merge.loadingOverview) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator()
                        }
                    }
                } else if (overview != null) {
                    when (merge.tab) {
                        LocalMergeTab.SUGGESTIONS -> {
                            if (overview.suggestions.isEmpty()) {
                                item { MaterialEmptyNote(R.string.local_merge_empty_suggestions) }
                            } else {
                                items(overview.suggestions, key = { it.stableId }) { suggestion ->
                                    MaterialSuggestionCard(
                                        suggestion = suggestion,
                                        enabled = !merge.busy,
                                        onMerge = { merge.openConfirmForSuggestion(suggestion) },
                                        onIgnore = { merge.dismissSuggestion(suggestion) },
                                    )
                                }
                            }
                        }
                        LocalMergeTab.MERGED -> {
                            if (overview.manualGroups.isEmpty() && overview.autoClusters.isEmpty()) {
                                item { MaterialEmptyNote(R.string.local_merge_empty_merged) }
                            } else {
                                if (overview.manualGroups.isNotEmpty()) {
                                    item {
                                        Text(
                                            stringResource(R.string.local_merge_section_manual),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                        )
                                    }
                                    items(overview.manualGroups, key = { "grp:${it.id}" }) { group ->
                                        MaterialManualGroupCard(group, merge)
                                    }
                                }
                                if (overview.autoClusters.isNotEmpty()) {
                                    item {
                                        Surface(
                                            shape = MaterialTheme.shapes.large,
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) {
                                                merge.autoClustersExpanded = !merge.autoClustersExpanded
                                            },
                                        ) {
                                            ListItem(
                                                headlineContent = {
                                                    Text(stringResource(R.string.local_merge_section_auto, overview.autoClusters.size))
                                                },
                                                supportingContent = { Text(stringResource(R.string.local_merge_auto_hint)) },
                                                trailingContent = {
                                                    Icon(
                                                        if (merge.autoClustersExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                        contentDescription = null,
                                                    )
                                                },
                                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                            )
                                        }
                                    }
                                    if (merge.autoClustersExpanded) {
                                        items(overview.autoClusters, key = { "auto:${it.canonicalKeyHex}" }) { cluster ->
                                            MaterialAutoClusterCard(cluster, merge)
                                        }
                                    }
                                }
                            }
                        }
                        LocalMergeTab.IGNORED -> {
                            if (overview.exclusions.isEmpty()) {
                                item { MaterialEmptyNote(R.string.local_merge_empty_ignored) }
                            } else {
                                items(overview.exclusions, key = { "ex:${it.kind.code}:${it.leftKeyHex}:${it.rightKeyHex}" }) { ex ->
                                    MaterialExclusionCard(ex, !merge.busy) { merge.restoreExclusion(ex) }
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        stringResource(R.string.local_merge_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }
            }
        }
        MaterialLocalMergeModals(merge)
    }
}

@Composable
private fun formatTabLabel(labelRes: Int, count: Int?): String {
    val label = stringResource(labelRes)
    return if (count != null) stringResource(R.string.local_merge_tab_count, label, count) else label
}

@Composable
private fun MaterialEmptyNote(messageRes: Int) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(messageRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaterialSuggestionCard(
    suggestion: LocalMergeSuggestion,
    enabled: Boolean,
    onMerge: () -> Unit,
    onIgnore: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val (badgeBg, badgeFg) = when (suggestion.confidence) {
        LocalSuggestionConfidence.HIGH -> scheme.primaryContainer to scheme.onPrimaryContainer
        LocalSuggestionConfidence.MEDIUM -> scheme.secondaryContainer to scheme.onSecondaryContainer
        LocalSuggestionConfidence.REVIEW -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    }
    Surface(shape = MaterialTheme.shapes.large, color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Badge(containerColor = badgeBg, contentColor = badgeFg) {
                    Text(stringResource(suggestion.confidence.labelRes), Modifier.padding(horizontal = 4.dp))
                }
                suggestion.reasons.forEach { reason ->
                    Badge(containerColor = scheme.surfaceContainerHighest, contentColor = scheme.onSurfaceVariant) {
                        Text(stringResource(reason.labelRes), Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
            MaterialEntityLine(suggestion.left)
            HorizontalDivider(thickness = 0.5.dp)
            MaterialEntityLine(suggestion.right)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onIgnore, enabled = enabled) {
                    Text(stringResource(R.string.local_merge_button_ignore))
                }
                FilledTonalButton(onClick = onMerge, enabled = enabled, contentPadding = PaddingValues(horizontal = 14.dp)) {
                    Text(stringResource(R.string.local_merge_button_merge))
                }
            }
        }
    }
}

@Composable
private fun MaterialEntityLine(entity: LocalSuggestionEntity) {
    val context = LocalContext.current
    val meta = remember(entity) {
        buildList {
            entity.displayArtist?.takeIf { it.isNotBlank() }?.let(::add)
            formatLocalDuration(entity.medianDurationMs)?.let(::add)
            entity.playerPackages.take(2).forEach { pkg -> add(resolveLocalPlayerLabel(context, pkg)) }
        }.joinToString(" · ")
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(entity.displayName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (meta.isNotEmpty()) {
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(
            stringResource(R.string.listening_sync_play_count, listeningCount(entity.playCount)),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun MaterialManualGroupCard(group: LocalMergeGroupDetail, merge: LocalListeningMergeState) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(group.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = listOfNotNull(group.displayArtist, group.displayAlbum).filter { it.isNotBlank() }.joinToString(" · ")
                    if (sub.isNotEmpty()) {
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (group.customDisplay) {
                    Badge(containerColor = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer) {
                        Text(stringResource(R.string.local_merge_badge_renamed), Modifier.padding(horizontal = 4.dp))
                    }
                }
                Text(
                    stringResource(R.string.listening_sync_play_count, listeningCount(group.totalPlays)),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(thickness = 0.5.dp)
            group.rules.forEach { rule ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.weight(1f)) {
                        val title = listOfNotNull(rule.rawName, rule.rawArtist).filter { it.isNotBlank() }.joinToString(" · ")
                        Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val info = buildList {
                            if (rule.isPrimary) add(stringResource(R.string.local_merge_badge_primary))
                            add(stringResource(R.string.listening_sync_play_count, listeningCount(rule.playCount)))
                            formatLocalDuration(rule.medianDurationMs)?.let(::add)
                        }.joinToString(" · ")
                        Text(info, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    if (group.rules.size > 1) {
                        TextButton(onClick = { merge.removeRule(group.kind, rule.sourceKeyHex) }, enabled = !merge.busy) {
                            Text(stringResource(R.string.local_merge_button_remove_alias))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { merge.openPickerForGroup(group) }, enabled = !merge.busy) {
                    Text(stringResource(R.string.local_merge_action_add_alias))
                }
                TextButton(onClick = { merge.openRenameForGroup(group) }, enabled = !merge.busy) {
                    Text(stringResource(R.string.local_merge_action_rename))
                }
                TextButton(onClick = { merge.dissolveGroup(group.id) }, enabled = !merge.busy) {
                    Text(stringResource(R.string.local_merge_button_dissolve), color = scheme.error)
                }
            }
        }
    }
}

@Composable
private fun MaterialAutoClusterCard(cluster: LocalAutoMergedCluster, merge: LocalListeningMergeState) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.large, color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(cluster.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    cluster.displayArtist?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(stringResource(R.string.listening_sync_play_count, listeningCount(cluster.totalPlays)),
                    style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            HorizontalDivider(thickness = 0.5.dp)
            cluster.variants.forEach { variant ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val title = listOfNotNull(variant.rawName, variant.rawArtist).filter { it.isNotBlank() }.joinToString(" · ")
                        Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val info = listOfNotNull(
                            stringResource(R.string.listening_sync_play_count, listeningCount(variant.playCount)),
                            formatLocalDuration(variant.medianDurationMs),
                        ).joinToString(" · ")
                        Text(info, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                    TextButton(
                        onClick = { merge.splitAutoClusterVariant(cluster.kind, variant, cluster.variants) },
                        enabled = !merge.busy,
                    ) {
                        Text(stringResource(R.string.local_merge_button_split_auto))
                    }
                }
            }
            if (cluster.variants.size > 2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { merge.splitWholeAutoCluster(cluster) }, enabled = !merge.busy) {
                        Text(stringResource(R.string.local_merge_button_split_all), color = scheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialExclusionCard(
    item: LocalMergeExclusionItem,
    enabled: Boolean,
    onRestore: () -> Unit,
) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = {
                Text("${item.leftLabel} ↔ ${item.rightLabel}", maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            supportingContent = { Text(stringResource(item.reason.labelRes)) },
            trailingContent = {
                TextButton(onClick = onRestore, enabled = enabled) {
                    Text(stringResource(R.string.local_merge_button_restore))
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MaterialLocalMergeModals(merge: LocalListeningMergeState) {
    merge.picker?.let { picker ->
        ModalBottomSheet(
            onDismissRequest = merge::dismissDialogs,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.local_merge_picker_title, stringResource(picker.kind.labelRes)),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    stringResource(R.string.local_merge_picker_source, picker.source.displayName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                OutlinedTextField(
                    value = picker.query,
                    onValueChange = merge::updatePickerQuery,
                    label = { Text(stringResource(R.string.local_merge_picker_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(320.dp)) {
                    when {
                        picker.loading -> ContainedLoadingIndicator(Modifier.align(Alignment.Center))
                        picker.candidates.isEmpty() -> Text(
                            stringResource(R.string.local_merge_picker_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp),
                        )
                        else -> LazyColumn(Modifier.fillMaxSize()) {
                            items(picker.candidates, key = { it.canonicalKeyHex }) { item ->
                                val selected = item.canonicalKeyHex in picker.selectedKeys
                                ListItem(
                                    modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable {
                                        merge.togglePickerSelection(item.canonicalKeyHex)
                                    },
                                    leadingContent = { Checkbox(checked = selected, onCheckedChange = { merge.togglePickerSelection(item.canonicalKeyHex) }) },
                                    headlineContent = { Text(item.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = {
                                        val meta = listOfNotNull(
                                            item.displayArtist?.takeIf { it.isNotBlank() },
                                            formatLocalDuration(item.medianDurationMs),
                                            stringResource(R.string.listening_sync_play_count, listeningCount(item.playCount)),
                                        ).joinToString(" · ")
                                        Text(meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = merge::dismissDialogs) { Text(stringResource(android.R.string.cancel)) }
                    FilledTonalButton(
                        onClick = merge::proceedPickerToConfirm,
                        enabled = picker.selectedKeys.isNotEmpty() && !merge.busy,
                    ) {
                        Text(stringResource(R.string.local_merge_button_next, picker.selectedKeys.size))
                    }
                }
            }
        }
        return
    }

    merge.confirm?.let { confirm ->
        MaterialBlurAlertDialog(
            title = { Text(stringResource(R.string.local_merge_confirm_title)) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.local_merge_confirm_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.local_merge_confirm_pick_primary), style = MaterialTheme.typography.labelLarge)
                    confirm.options.forEach { option ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable {
                                merge.selectConfirmPrimary(option.key)
                            }.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = confirm.primaryOptionKey == option.key, onClick = { merge.selectConfirmPrimary(option.key) })
                            Column(Modifier.weight(1f)) {
                                Text(option.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                val sub = listOfNotNull(
                                    option.displayArtist?.takeIf { it.isNotBlank() },
                                    stringResource(R.string.listening_sync_play_count, listeningCount(option.playCount)),
                                ).joinToString(" · ")
                                Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = confirm.displayName,
                        onValueChange = { merge.updateConfirmText(name = it) },
                        label = { Text(stringResource(R.string.local_merge_field_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (confirm.kind != LocalMergeKind.ARTIST) {
                        OutlinedTextField(
                            value = confirm.displayArtist,
                            onValueChange = { merge.updateConfirmText(artist = it) },
                            label = { Text(stringResource(R.string.local_merge_field_artist)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (confirm.kind == LocalMergeKind.SONG) {
                        OutlinedTextField(
                            value = confirm.displayAlbum,
                            onValueChange = { merge.updateConfirmText(album = it) },
                            label = { Text(stringResource(R.string.local_merge_field_album)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    confirm.linkArtistOption?.let { (from, to) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { merge.toggleConfirmLinkArtist(!confirm.linkArtistChecked) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = confirm.linkArtistChecked, onCheckedChange = merge::toggleConfirmLinkArtist)
                            Text(stringResource(R.string.local_merge_link_artist, from, to), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    confirm.linkAlbumOption?.let { (from, to) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { merge.toggleConfirmLinkAlbum(!confirm.linkAlbumChecked) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = confirm.linkAlbumChecked, onCheckedChange = merge::toggleConfirmLinkAlbum)
                            Text(stringResource(R.string.local_merge_link_album, from, to), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            onDismissRequest = merge::dismissDialogs,
            dismissButton = { TextButton(onClick = merge::dismissDialogs) { Text(stringResource(android.R.string.cancel)) } },
            confirmButton = {
                TextButton(onClick = merge::submitConfirmMerge, enabled = confirm.displayName.isNotBlank() && !merge.busy) {
                    Text(stringResource(R.string.local_merge_button_confirm))
                }
            },
        )
        return
    }

    merge.rename?.let { rename ->
        MaterialBlurAlertDialog(
            title = { Text(stringResource(R.string.local_merge_rename_title)) },
            text = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rename.displayName,
                        onValueChange = { merge.updateRenameText(name = it) },
                        label = { Text(stringResource(R.string.local_merge_field_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (rename.kind != LocalMergeKind.ARTIST) {
                        OutlinedTextField(
                            value = rename.displayArtist,
                            onValueChange = { merge.updateRenameText(artist = it) },
                            label = { Text(stringResource(R.string.local_merge_field_artist)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (rename.kind == LocalMergeKind.SONG) {
                        OutlinedTextField(
                            value = rename.displayAlbum,
                            onValueChange = { merge.updateRenameText(album = it) },
                            label = { Text(stringResource(R.string.local_merge_field_album)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            onDismissRequest = merge::dismissDialogs,
            dismissButton = { TextButton(onClick = merge::dismissDialogs) { Text(stringResource(android.R.string.cancel)) } },
            confirmButton = {
                TextButton(onClick = merge::submitRename, enabled = rename.displayName.isNotBlank() && !merge.busy) {
                    Text(stringResource(R.string.local_merge_button_save))
                }
            },
        )
        return
    }

    merge.variantsDialog?.let { dlg ->
        val context = LocalContext.current
        val detail = dlg.detail
        MaterialBlurAlertDialog(
            title = { Text(stringResource(R.string.local_merge_variants_title)) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dlg.recordContext?.track?.let { tr ->
                        val rawLine = listOfNotNull(tr.effectiveRawTitle, tr.effectiveRawArtist, tr.effectiveRawAlbum)
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        Text(stringResource(R.string.local_merge_variants_record_raw, rawLine), style = MaterialTheme.typography.bodySmall)
                        tr.playerPackage?.takeIf { it.isNotBlank() }?.let { pkg ->
                            Text(
                                stringResource(R.string.local_merge_variants_record_player, resolveLocalPlayerLabel(context, pkg)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp)
                    }
                    val noteRes = when {
                        detail.groupId != null -> R.string.local_merge_variants_manual_note
                        detail.variants.size > 1 -> R.string.local_merge_variants_auto_note
                        else -> R.string.local_merge_variants_single_note
                    }
                    Text(stringResource(noteRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    detail.variants.forEach { variant ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                val text = listOfNotNull(variant.rawName, variant.rawArtist).filter { it.isNotBlank() }.joinToString(" · ")
                                Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val meta = listOfNotNull(
                                    stringResource(R.string.listening_sync_play_count, listeningCount(variant.playCount)),
                                    formatLocalDuration(variant.medianDurationMs),
                                ).joinToString(" · ")
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (detail.groupId != null && detail.variants.size > 1) {
                                TextButton(onClick = { merge.removeRule(detail.kind, variant.rawKeyHex) }, enabled = !merge.busy) {
                                    Text(stringResource(R.string.local_merge_button_remove_alias))
                                }
                            } else if (detail.groupId == null && detail.variants.size > 1) {
                                TextButton(
                                    onClick = { merge.splitAutoClusterVariant(detail.kind, variant, detail.variants) },
                                    enabled = !merge.busy,
                                ) {
                                    Text(stringResource(R.string.local_merge_button_split_auto))
                                }
                            }
                        }
                    }
                }
            },
            onDismissRequest = merge::dismissDialogs,
            dismissButton = detail.groupId?.let { gid ->
                {
                    TextButton(onClick = { merge.dissolveGroup(gid) }, enabled = !merge.busy) {
                        Text(stringResource(R.string.local_merge_button_dissolve), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = merge::dismissDialogs) { Text(stringResource(R.string.local_merge_button_close)) } },
        )
    }
}
