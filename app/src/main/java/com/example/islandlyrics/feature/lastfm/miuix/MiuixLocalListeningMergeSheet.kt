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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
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
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.rememberBoundTextFieldState
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

private val MIUIX_MERGE_KIND_ORDER = listOf(LocalMergeKind.SONG, LocalMergeKind.ARTIST, LocalMergeKind.ALBUM)

@Composable
internal fun MiuixLocalListeningMergeScreen(
    merge: LocalListeningMergeState,
    onBack: () -> Unit,
) {
    MiuixBackHandler(enabled = true) {
        if (merge.hasActiveDialog) merge.dismissDialogs() else onBack()
    }
    val overview = merge.overview?.takeIf { it.kind == merge.kind }
    val title = stringResource(R.string.local_merge_manage)
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val colors = MiuixTheme.colorScheme
    val styles = MiuixTheme.textStyles

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val readableWidth = LocalAppWindowLayout.current.maxReadableWidth
        val inset = if (readableWidth != Dp.Unspecified && maxWidth > readableWidth) (maxWidth - readableWidth) / 2 else 0.dp
        val contentPadding = inset + 16.dp
        MiuixBlurScaffold(
            topBar = {
                MiuixBlurTopAppBar(
                    title = title,
                    largeTitle = title,
                    titlePadding = contentPadding,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        MiuixTopBarIconButton(onClick = onBack, legacyModifier = Modifier.padding(start = 12.dp)) {
                            MiuixBackIcon(contentDescription = stringResource(R.string.listening_sync_back))
                        }
                    },
                    actions = {
                        MiuixTopBarIconButton(
                            onClick = merge::refreshOverview,
                            enabled = !merge.loadingOverview && !merge.busy,
                            legacyModifier = Modifier.padding(end = 8.dp),
                        ) {
                            if (merge.loadingOverview) {
                                CircularProgressIndicator(size = 20.dp, strokeWidth = 2.dp)
                            } else {
                                Icon(rememberSymbolPainter(MiuixIcons.Symbol.Refresh), stringResource(R.string.local_merge_rescan), Modifier.size(20.dp))
                            }
                        }
                    },
                )
            },
            popupHost = { MiuixPopupHost() },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().imePadding().miuixPageScroll(scrollBehavior),
                contentPadding = padding.adaptiveContentPadding(
                    layoutDirection = LocalLayoutDirection.current,
                    extraTop = 12.dp, extraStart = contentPadding, extraEnd = contentPadding, extraBottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    MiuixSegments(
                        labels = MIUIX_MERGE_KIND_ORDER.map { stringResource(it.labelRes) },
                        selected = MIUIX_MERGE_KIND_ORDER.indexOf(merge.kind).coerceAtLeast(0),
                        onSelect = { merge.selectKind(MIUIX_MERGE_KIND_ORDER[it]) },
                    )
                }
                item {
                    val tabLabels = listOf(
                        miuixTabLabel(R.string.local_merge_tab_suggestions, overview?.suggestions?.size),
                        miuixTabLabel(R.string.local_merge_tab_merged, overview?.let { it.manualGroups.size + it.autoClusters.size }),
                        miuixTabLabel(R.string.local_merge_tab_ignored, overview?.exclusions?.size),
                    )
                    MiuixSegments(
                        labels = tabLabels,
                        selected = merge.tab.ordinal,
                        onSelect = { merge.selectTab(LocalMergeTab.entries[it]) },
                    )
                }
                merge.notice?.let { msg ->
                    item {
                        Text(
                            stringResource(msg),
                            style = styles.footnote1,
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
                if (overview == null && merge.loadingOverview) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (overview != null) {
                    when (merge.tab) {
                        LocalMergeTab.SUGGESTIONS -> {
                            if (overview.suggestions.isEmpty()) {
                                item { MiuixEmptyNote(R.string.local_merge_empty_suggestions) }
                            } else {
                                items(overview.suggestions, key = { it.stableId }) { suggestion ->
                                    MiuixSuggestionCard(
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
                                item { MiuixEmptyNote(R.string.local_merge_empty_merged) }
                            } else {
                                if (overview.manualGroups.isNotEmpty()) {
                                    item {
                                        Text(
                                            stringResource(R.string.local_merge_section_manual),
                                            style = styles.footnote1,
                                            color = colors.onSurfaceVariantSummary,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                        )
                                    }
                                    items(overview.manualGroups, key = { "grp:${it.id}" }) { group ->
                                        MiuixManualGroupCard(group, merge)
                                    }
                                }
                                if (overview.autoClusters.isNotEmpty()) {
                                    item {
                                        Card(Modifier.fillMaxWidth()) {
                                            ArrowPreference(
                                                title = stringResource(R.string.local_merge_section_auto, overview.autoClusters.size),
                                                summary = stringResource(R.string.local_merge_auto_hint),
                                                onClick = { merge.autoClustersExpanded = !merge.autoClustersExpanded },
                                            )
                                        }
                                    }
                                    if (merge.autoClustersExpanded) {
                                        items(overview.autoClusters, key = { "auto:${it.canonicalKeyHex}" }) { cluster ->
                                            MiuixAutoClusterCard(cluster, merge)
                                        }
                                    }
                                }
                            }
                        }
                        LocalMergeTab.IGNORED -> {
                            if (overview.exclusions.isEmpty()) {
                                item { MiuixEmptyNote(R.string.local_merge_empty_ignored) }
                            } else {
                                items(overview.exclusions, key = { "ex:${it.kind.code}:${it.leftKeyHex}:${it.rightKeyHex}" }) { ex ->
                                    MiuixExclusionCard(ex, !merge.busy) { merge.restoreExclusion(ex) }
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        stringResource(R.string.local_merge_privacy_note),
                        style = styles.footnote2,
                        color = colors.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }
            }
            MiuixLocalMergeModals(merge)
        }
    }
}

@Composable
private fun miuixTabLabel(labelRes: Int, count: Int?): String {
    val label = stringResource(labelRes)
    return if (count != null) stringResource(R.string.local_merge_tab_count, label, count) else label
}

@Composable
private fun MiuixEmptyNote(messageRes: Int) {
    Card(Modifier.fillMaxWidth()) {
        Text(
            stringResource(messageRes),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiuixSuggestionCard(
    suggestion: LocalMergeSuggestion,
    enabled: Boolean,
    onMerge: () -> Unit,
    onIgnore: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val styles = MiuixTheme.textStyles
    val (badgeBg, badgeFg) = when (suggestion.confidence) {
        LocalSuggestionConfidence.HIGH -> colors.primary to colors.onPrimary
        LocalSuggestionConfidence.MEDIUM -> colors.secondaryContainer to colors.onSecondaryContainer
        LocalSuggestionConfidence.REVIEW -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Badge(containerColor = badgeBg, contentColor = badgeFg) {
                    Text(stringResource(suggestion.confidence.labelRes), style = styles.footnote2, modifier = Modifier.padding(horizontal = 4.dp))
                }
                suggestion.reasons.forEach { reason ->
                    Badge(containerColor = colors.secondaryContainer, contentColor = colors.onSurfaceVariantSummary) {
                        Text(stringResource(reason.labelRes), style = styles.footnote2, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
            MiuixEntityLine(suggestion.left)
            HorizontalDivider(thickness = 0.5.dp)
            MiuixEntityLine(suggestion.right)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(
                    text = stringResource(R.string.local_merge_button_ignore),
                    onClick = onIgnore,
                    enabled = enabled,
                    minWidth = 0.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
                TextButton(
                    text = stringResource(R.string.local_merge_button_merge),
                    onClick = onMerge,
                    enabled = enabled,
                    minWidth = 0.dp,
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun MiuixEntityLine(entity: LocalSuggestionEntity) {
    val context = LocalContext.current
    val styles = MiuixTheme.textStyles
    val colors = MiuixTheme.colorScheme
    val meta = remember(entity) {
        buildList {
            entity.displayArtist?.takeIf { it.isNotBlank() }?.let(::add)
            formatLocalDuration(entity.medianDurationMs)?.let(::add)
            entity.playerPackages.take(2).forEach { pkg -> add(resolveLocalPlayerLabel(context, pkg)) }
        }.joinToString(" · ")
    }
    BasicComponent(
        insideMargin = PaddingValues(0.dp),
        endActions = {
            Text(
                stringResource(R.string.listening_sync_play_count, listeningCount(entity.playCount)),
                style = styles.footnote1,
                color = colors.onSurfaceVariantSummary,
                maxLines = 1,
            )
        },
    ) {
        Text(entity.displayName, style = styles.body1, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (meta.isNotEmpty()) {
            Text(meta, style = styles.footnote1, color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MiuixManualGroupCard(group: LocalMergeGroupDetail, merge: LocalListeningMergeState) {
    val colors = MiuixTheme.colorScheme
    val styles = MiuixTheme.textStyles
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicComponent(
                insideMargin = PaddingValues(0.dp),
                endActions = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (group.customDisplay) {
                            Badge(containerColor = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                                Text(stringResource(R.string.local_merge_badge_renamed), style = styles.footnote2, modifier = Modifier.padding(horizontal = 4.dp))
                            }
                        }
                        Text(
                            stringResource(R.string.listening_sync_play_count, listeningCount(group.totalPlays)),
                            style = styles.footnote1,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }
                },
            ) {
                Text(group.displayName, style = styles.title4, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(group.displayArtist, group.displayAlbum).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = styles.footnote1, color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(thickness = 0.5.dp)
            group.rules.forEach { rule ->
                BasicComponent(
                    insideMargin = PaddingValues(vertical = 2.dp),
                    endActions = {
                        if (group.rules.size > 1) {
                            TextButton(
                                text = stringResource(R.string.local_merge_button_remove_alias),
                                onClick = { merge.removeRule(group.kind, rule.sourceKeyHex) },
                                enabled = !merge.busy,
                                minWidth = 0.dp,
                                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
                            )
                        }
                    },
                ) {
                    val title = listOfNotNull(rule.rawName, rule.rawArtist).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(title, style = styles.body2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val info = buildList {
                        if (rule.isPrimary) add(stringResource(R.string.local_merge_badge_primary))
                        add(stringResource(R.string.listening_sync_play_count, listeningCount(rule.playCount)))
                        formatLocalDuration(rule.medianDurationMs)?.let(::add)
                    }.joinToString(" · ")
                    Text(info, style = styles.footnote2, color = colors.onSurfaceVariantSummary)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                TextButton(
                    text = stringResource(R.string.local_merge_action_add_alias),
                    onClick = { merge.openPickerForGroup(group) },
                    enabled = !merge.busy,
                    minWidth = 0.dp,
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
                )
                TextButton(
                    text = stringResource(R.string.local_merge_action_rename),
                    onClick = { merge.openRenameForGroup(group) },
                    enabled = !merge.busy,
                    minWidth = 0.dp,
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
                )
                TextButton(
                    text = stringResource(R.string.local_merge_button_dissolve),
                    onClick = { merge.dissolveGroup(group.id) },
                    enabled = !merge.busy,
                    minWidth = 0.dp,
                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.error),
                )
            }
        }
    }
}

@Composable
private fun MiuixAutoClusterCard(cluster: LocalAutoMergedCluster, merge: LocalListeningMergeState) {
    val colors = MiuixTheme.colorScheme
    val styles = MiuixTheme.textStyles
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicComponent(
                insideMargin = PaddingValues(0.dp),
                endActions = {
                    Text(
                        stringResource(R.string.listening_sync_play_count, listeningCount(cluster.totalPlays)),
                        style = styles.footnote1,
                        color = colors.onSurfaceVariantSummary,
                    )
                },
            ) {
                Text(cluster.displayName, style = styles.body1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                cluster.displayArtist?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = styles.footnote1, color = colors.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            HorizontalDivider(thickness = 0.5.dp)
            cluster.variants.forEach { variant ->
                BasicComponent(
                    insideMargin = PaddingValues(vertical = 2.dp),
                    endActions = {
                        TextButton(
                            text = stringResource(R.string.local_merge_button_split_auto),
                            onClick = { merge.splitAutoClusterVariant(cluster.kind, variant, cluster.variants) },
                            enabled = !merge.busy,
                            minWidth = 0.dp,
                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
                        )
                    },
                ) {
                    val title = listOfNotNull(variant.rawName, variant.rawArtist).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(title, style = styles.body2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val info = listOfNotNull(
                        stringResource(R.string.listening_sync_play_count, listeningCount(variant.playCount)),
                        formatLocalDuration(variant.medianDurationMs),
                    ).joinToString(" · ")
                    Text(info, style = styles.footnote2, color = colors.onSurfaceVariantSummary)
                }
            }
            if (cluster.variants.size > 2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(
                        text = stringResource(R.string.local_merge_button_split_all),
                        onClick = { merge.splitWholeAutoCluster(cluster) },
                        enabled = !merge.busy,
                        minWidth = 0.dp,
                        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.error),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixExclusionCard(
    item: LocalMergeExclusionItem,
    enabled: Boolean,
    onRestore: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val styles = MiuixTheme.textStyles
    Card(Modifier.fillMaxWidth()) {
        BasicComponent(
            endActions = {
                TextButton(
                    text = stringResource(R.string.local_merge_button_restore),
                    onClick = onRestore,
                    enabled = enabled,
                    minWidth = 0.dp,
                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
                )
            },
        ) {
            Text("${item.leftLabel} ↔ ${item.rightLabel}", style = styles.body2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(item.reason.labelRes), style = styles.footnote2, color = colors.onSurfaceVariantSummary)
        }
    }
}

@Composable
internal fun MiuixLocalMergeModals(merge: LocalListeningMergeState) {
    val colors = MiuixTheme.colorScheme
    val styles = MiuixTheme.textStyles

    merge.picker?.let { picker ->
        MiuixBlurBottomSheet(
            show = true,
            title = stringResource(R.string.local_merge_picker_title, stringResource(picker.kind.labelRes)),
            insideMargin = DpSize(12.dp, 16.dp),
            onDismissRequest = merge::dismissDialogs,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.local_merge_picker_source, picker.source.displayName),
                    style = styles.footnote1,
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                TextField(
                    state = rememberBoundTextFieldState(picker.query, merge::updatePickerQuery),
                    label = stringResource(R.string.local_merge_picker_search),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(Modifier.fillMaxWidth().height(300.dp)) {
                    when {
                        picker.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        picker.candidates.isEmpty() -> Text(
                            stringResource(R.string.local_merge_picker_empty),
                            style = styles.body2,
                            color = colors.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 20.dp),
                        )
                        else -> LazyColumn(Modifier.fillMaxSize()) {
                            items(picker.candidates, key = { it.canonicalKeyHex }) { item ->
                                val selected = item.canonicalKeyHex in picker.selectedKeys
                                val meta = listOfNotNull(
                                    item.displayArtist?.takeIf { it.isNotBlank() },
                                    formatLocalDuration(item.medianDurationMs),
                                    stringResource(R.string.listening_sync_play_count, listeningCount(item.playCount)),
                                ).joinToString(" · ")
                                CheckboxPreference(
                                    title = item.displayName,
                                    summary = meta,
                                    checked = selected,
                                    onCheckedChange = { merge.togglePickerSelection(item.canonicalKeyHex) },
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = merge::dismissDialogs,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = stringResource(R.string.local_merge_button_next, picker.selectedKeys.size),
                        onClick = merge::proceedPickerToConfirm,
                        enabled = picker.selectedKeys.isNotEmpty() && !merge.busy,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
        return
    }

    merge.confirm?.let { confirm ->
        MiuixBlurDialog(
            show = true,
            title = stringResource(R.string.local_merge_confirm_title),
            summary = stringResource(R.string.local_merge_confirm_hint),
            onDismissRequest = merge::dismissDialogs,
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.local_merge_confirm_pick_primary), style = styles.footnote1, color = colors.onSurfaceVariantSummary)
                confirm.options.forEach { option ->
                    val sub = listOfNotNull(
                        option.displayArtist?.takeIf { it.isNotBlank() },
                        stringResource(R.string.listening_sync_play_count, listeningCount(option.playCount)),
                    ).joinToString(" · ")
                    CheckboxPreference(
                        title = option.displayName,
                        summary = sub,
                        checked = confirm.primaryOptionKey == option.key,
                        onCheckedChange = { merge.selectConfirmPrimary(option.key) },
                    )
                }
                TextField(
                    state = rememberBoundTextFieldState(confirm.displayName) { merge.updateConfirmText(name = it) },
                    label = stringResource(R.string.local_merge_field_name),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (confirm.kind != LocalMergeKind.ARTIST) {
                    TextField(
                        state = rememberBoundTextFieldState(confirm.displayArtist) { merge.updateConfirmText(artist = it) },
                        label = stringResource(R.string.local_merge_field_artist),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (confirm.kind == LocalMergeKind.SONG) {
                    TextField(
                        state = rememberBoundTextFieldState(confirm.displayAlbum) { merge.updateConfirmText(album = it) },
                        label = stringResource(R.string.local_merge_field_album),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                confirm.linkArtistOption?.let { (from, to) ->
                    CheckboxPreference(
                        title = stringResource(R.string.local_merge_link_artist, from, to),
                        checked = confirm.linkArtistChecked,
                        onCheckedChange = merge::toggleConfirmLinkArtist,
                    )
                }
                confirm.linkAlbumOption?.let { (from, to) ->
                    CheckboxPreference(
                        title = stringResource(R.string.local_merge_link_album, from, to),
                        checked = confirm.linkAlbumChecked,
                        onCheckedChange = merge::toggleConfirmLinkAlbum,
                    )
                }
                TextButton(
                    text = stringResource(R.string.local_merge_button_confirm),
                    onClick = merge::submitConfirmMerge,
                    enabled = confirm.displayName.isNotBlank() && !merge.busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = merge::dismissDialogs,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        return
    }

    merge.rename?.let { rename ->
        MiuixBlurDialog(
            show = true,
            title = stringResource(R.string.local_merge_rename_title),
            onDismissRequest = merge::dismissDialogs,
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    state = rememberBoundTextFieldState(rename.displayName) { merge.updateRenameText(name = it) },
                    label = stringResource(R.string.local_merge_field_name),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (rename.kind != LocalMergeKind.ARTIST) {
                    TextField(
                        state = rememberBoundTextFieldState(rename.displayArtist) { merge.updateRenameText(artist = it) },
                        label = stringResource(R.string.local_merge_field_artist),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (rename.kind == LocalMergeKind.SONG) {
                    TextField(
                        state = rememberBoundTextFieldState(rename.displayAlbum) { merge.updateRenameText(album = it) },
                        label = stringResource(R.string.local_merge_field_album),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                TextButton(
                    text = stringResource(R.string.local_merge_button_save),
                    onClick = merge::submitRename,
                    enabled = rename.displayName.isNotBlank() && !merge.busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = merge::dismissDialogs,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        return
    }

    merge.variantsDialog?.let { dlg ->
        val context = LocalContext.current
        val detail = dlg.detail
        val noteRes = when {
            detail.groupId != null -> R.string.local_merge_variants_manual_note
            detail.variants.size > 1 -> R.string.local_merge_variants_auto_note
            else -> R.string.local_merge_variants_single_note
        }
        MiuixBlurDialog(
            show = true,
            title = stringResource(R.string.local_merge_variants_title),
            summary = stringResource(noteRes),
            onDismissRequest = merge::dismissDialogs,
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dlg.recordContext?.track?.let { tr ->
                    val rawLine = listOfNotNull(tr.effectiveRawTitle, tr.effectiveRawArtist, tr.effectiveRawAlbum)
                        .filter { it.isNotBlank() }.joinToString(" · ")
                    Text(stringResource(R.string.local_merge_variants_record_raw, rawLine), style = styles.footnote1)
                    tr.playerPackage?.takeIf { it.isNotBlank() }?.let { pkg ->
                        Text(
                            stringResource(R.string.local_merge_variants_record_player, resolveLocalPlayerLabel(context, pkg)),
                            style = styles.footnote2,
                            color = colors.onSurfaceVariantSummary,
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp)
                }
                detail.variants.forEach { variant ->
                    BasicComponent(
                        insideMargin = PaddingValues(vertical = 2.dp),
                        endActions = {
                            if (detail.groupId != null && detail.variants.size > 1) {
                                TextButton(
                                    text = stringResource(R.string.local_merge_button_remove_alias),
                                    onClick = { merge.removeRule(detail.kind, variant.rawKeyHex) },
                                    enabled = !merge.busy,
                                    minWidth = 0.dp,
                                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
                                )
                            } else if (detail.groupId == null && detail.variants.size > 1) {
                                TextButton(
                                    text = stringResource(R.string.local_merge_button_split_auto),
                                    onClick = { merge.splitAutoClusterVariant(detail.kind, variant, detail.variants) },
                                    enabled = !merge.busy,
                                    minWidth = 0.dp,
                                    insideMargin = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.textButtonColors(color = Color.Transparent, textColor = colors.primary),
                                )
                            }
                        },
                    ) {
                        val text = listOfNotNull(variant.rawName, variant.rawArtist).filter { it.isNotBlank() }.joinToString(" · ")
                        Text(text, style = styles.body2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val meta = listOfNotNull(
                            stringResource(R.string.listening_sync_play_count, listeningCount(variant.playCount)),
                            formatLocalDuration(variant.medianDurationMs),
                        ).joinToString(" · ")
                        Text(meta, style = styles.footnote2, color = colors.onSurfaceVariantSummary)
                    }
                }
                detail.groupId?.let { gid ->
                    TextButton(
                        text = stringResource(R.string.local_merge_button_dissolve),
                        onClick = { merge.dissolveGroup(gid) },
                        enabled = !merge.busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(textColor = colors.error),
                    )
                }
                TextButton(
                    text = stringResource(R.string.local_merge_button_close),
                    onClick = merge::dismissDialogs,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
