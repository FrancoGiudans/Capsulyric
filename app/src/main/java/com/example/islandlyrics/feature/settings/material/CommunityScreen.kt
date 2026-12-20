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
 *  *
 *  *
 */

package com.example.islandlyrics.feature.settings.material

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Poll
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.feed.CommunityFeed
import com.example.islandlyrics.core.feed.CommunityFeedActionHandler
import com.example.islandlyrics.core.feed.CommunityFeedRepository
import com.example.islandlyrics.core.feed.CommunityFeedStatus
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.LabFeatureManager
import com.example.islandlyrics.feature.settings.CommunityDialogState
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import com.example.islandlyrics.ui.theme.material.MaterialExpressiveGroup
import com.example.islandlyrics.ui.theme.material.MaterialExpressiveGroupScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val offlineModeEnabled = remember { OfflineModeManager.isEnabled(context) }
    var feedSourcePriority by remember { mutableStateOf(LabFeatureManager.getFeedSourcePriority(context)) }
    var showFeedSourceDropdown by remember { mutableStateOf(false) }
    var communityFeed by remember { mutableStateOf<CommunityFeed?>(null) }
    var communityFeedLoaded by remember { mutableStateOf(false) }
    var communityDialogState by remember { mutableStateOf<CommunityDialogState?>(null) }

    LaunchedEffect(offlineModeEnabled, feedSourcePriority) {
        communityFeedLoaded = false
        if (offlineModeEnabled) {
            communityFeed = null
            communityFeedLoaded = true
        } else {
            communityFeed = CommunityFeedRepository.fetchFeed(context)
            communityFeedLoaded = true
        }
    }

    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        topBar = {
            MaterialBlurTopAppBar(
                title = { Text(stringResource(R.string.settings_community_header)) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = { onBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                scrollBehavior = topBarScrollBehavior,
            )
        },
        containerColor = materialPageContainerColor()
    ) { paddingValues ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutInfo = LocalAppWindowLayout.current
            val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
            val singlePaneHorizontalExtra = if (
                layoutInfo.maxReadableWidth != androidx.compose.ui.unit.Dp.Unspecified &&
                maxWidth > layoutInfo.maxReadableWidth
            ) {
                (maxWidth - layoutInfo.maxReadableWidth) / 2
            } else {
                0.dp
            }
            val announcementSectionTitle = stringResource(R.string.community_announcement_title)
            val pollSectionTitle = stringResource(R.string.community_poll_title)
            val openInBrowserText = stringResource(R.string.community_open_in_browser)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = paddingValues.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraStart = singlePaneHorizontalExtra,
                    extraEnd = singlePaneHorizontalExtra,
                    extraBottom = 24.dp,
                )
            ) {
                item {
                    MaterialExpressiveGroup {
                        if (!offlineModeEnabled) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    SettingsTextItem(
                                        title = stringResource(R.string.diag_lab_feed_source_title),
                                        value = if (feedSourcePriority == LabFeatureManager.FEED_SOURCE_GITEE) {
                                            stringResource(R.string.diag_lab_feed_source_gitee)
                                        } else {
                                            stringResource(R.string.diag_lab_feed_source_github)
                                        },
                                        onClick = { showFeedSourceDropdown = true }
                                    )
                                    Box(modifier = Modifier.matchParentSize().wrapContentSize(Alignment.CenterEnd)) {
                                        MaterialBlurDropdownMenu(
                                            expanded = showFeedSourceDropdown,
                                            onDismissRequest = { showFeedSourceDropdown = false }
                                        ) {
                                            listOf(
                                                LabFeatureManager.FEED_SOURCE_GITHUB to stringResource(R.string.diag_lab_feed_source_github),
                                                LabFeatureManager.FEED_SOURCE_GITEE to stringResource(R.string.diag_lab_feed_source_gitee)
                                            ).forEach { (sourceKey, sourceLabel) ->
                                                DropdownMenuItem(
                                                    text = { Text(sourceLabel) },
                                                    onClick = {
                                                        feedSourcePriority = sourceKey
                                                        LabFeatureManager.setFeedSourcePriority(context, sourceKey)
                                                        showFeedSourceDropdown = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        addCommunitySectionItems(
                            communityFeed = communityFeed,
                            communityFeedLoaded = communityFeedLoaded,
                            announcementSectionTitle = announcementSectionTitle,
                            pollSectionTitle = pollSectionTitle,
                            openInBrowserText = openInBrowserText,
                            onCommunityItemClick = { communityDialogState = it },
                        )
                    }
                }
            }
        }
    }

    communityDialogState?.let { dialogState ->
        CommunityDetailsDialog(
            state = dialogState,
            onDismiss = { communityDialogState = null },
            onAction = { action ->
                if (CommunityFeedActionHandler.open(context, action)) {
                    communityDialogState = null
                } else {
                    Toast.makeText(context, R.string.community_dialog_open_failed, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun MaterialExpressiveGroupScope.addCommunitySectionItems(
    communityFeed: CommunityFeed?,
    communityFeedLoaded: Boolean,
    announcementSectionTitle: String,
    pollSectionTitle: String,
    openInBrowserText: String,
    onCommunityItemClick: (CommunityDialogState) -> Unit,
) {
    if (!communityFeedLoaded) {
        item {
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    LoadingIndicator(modifier = Modifier.size(24.dp))
                },
                headlineContent = {
                    Text(
                        text = stringResource(R.string.community_loading_title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                },
                supportingContent = {
                    Text(
                        text = stringResource(R.string.community_loading_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        return
    }

    val announcements = communityFeed?.announcements ?: emptyList()
    val polls = communityFeed?.polls ?: emptyList()
    if (announcements.isNotEmpty() || polls.isNotEmpty()) {
        announcements.forEach { announcement ->
            item {
                CommunityActionItem(
                    title = announcementSectionTitle,
                    item = announcement,
                    fallbackSummary = openInBrowserText,
                    icon = Icons.Filled.Campaign,
                    onClick = { onCommunityItemClick(CommunityDialogState(announcementSectionTitle, announcement)) }
                )
            }
        }
        polls.forEach { poll ->
            item {
                CommunityActionItem(
                    title = pollSectionTitle,
                    item = poll,
                    fallbackSummary = openInBrowserText,
                    icon = Icons.Filled.Poll,
                    onClick = { onCommunityItemClick(CommunityDialogState(pollSectionTitle, poll)) }
                )
            }
        }
        return
    }

    item {
        SettingsActionItem(
            title = if (communityFeed?.status == CommunityFeedStatus.UNAVAILABLE) {
                stringResource(R.string.community_unavailable_title)
            } else {
                stringResource(R.string.community_empty_title)
            },
            summary = if (communityFeed?.status == CommunityFeedStatus.UNAVAILABLE) {
                stringResource(R.string.community_unavailable_desc)
            } else {
                stringResource(R.string.community_empty_desc)
            },
            icon = Icons.Filled.Info,
            onClick = {}
        )
    }
}
