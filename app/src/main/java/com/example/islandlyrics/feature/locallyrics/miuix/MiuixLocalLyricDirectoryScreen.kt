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

package com.example.islandlyrics.feature.locallyrics.miuix

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.lyrics.export.LyricExporter
import com.example.islandlyrics.lyrics.local.LocalLyricDirectoryManager
import com.example.islandlyrics.lyrics.local.LocalLyricDirectoryManager.LrcFileInfo
import com.example.islandlyrics.feature.lyric.toUserMessage
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

@Composable
fun MiuixLocalLyricDirectoryScreen(
    directoryUri: Uri,
    directoryName: String,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val dirManager = remember { LocalLyricDirectoryManager.getInstance(context) }
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val exportScope = rememberCoroutineScope()
    var files by remember { mutableStateOf<List<LrcFileInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var editTarget by remember { mutableStateOf<LrcFileInfo?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editArtist by remember { mutableStateOf("") }

    suspend fun reloadFiles() {
        files = withContext(Dispatchers.IO) {
            dirManager.listFilesInDirectory(directoryUri)
        }
        loading = false
    }

    LaunchedEffect(directoryUri) {
        reloadFiles()
    }

    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                title = directoryName,
                largeTitle = directoryName,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (showBackButton) {
                        MiuixTopBarIconButton(onClick = onBack, legacyModifier = Modifier.padding(start = 12.dp)) {
                            MiuixBackIcon(contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    MiuixTopBarIconButton(
                        onClick = {
                            dirManager.setExportDirectory(directoryUri)
                            Toast.makeText(context, context.getString(R.string.local_lyric_export_dir_set), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Folder),
                            contentDescription = stringResource(R.string.local_lyric_set_export_dir),
                            tint = MiuixTheme.colorScheme.onBackground
                        )
                    }
                    MiuixTopBarIconButton(onClick = {
                        exportScope.launch {
                            val result = LyricExporter.exportCurrentLyrics(context)
                            val msg = result.toUserMessage(context)
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Save),
                            contentDescription = stringResource(R.string.export_lyric_button),
                            tint = MiuixTheme.colorScheme.onBackground
                        )
                    }
                }
            )
        },
        popupHost = { MiuixPopupHost() }
    ) { padding ->
        var isRefreshing by remember { mutableStateOf(false) }
        val pullToRefreshState = rememberPullToRefreshState()
        val refreshTexts = listOf(
            stringResource(R.string.local_lyric_pull_refresh_pull),
            stringResource(R.string.local_lyric_pull_refresh_release),
            stringResource(R.string.local_lyric_pull_refresh_refreshing),
            stringResource(R.string.local_lyric_pull_refresh_complete),
        )

        LaunchedEffect(isRefreshing) {
            if (isRefreshing) {
                reloadFiles()
                isRefreshing = false
            }
        }

        PullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            pullToRefreshState = pullToRefreshState,
            topAppBarScrollBehavior = scrollBehavior,
            contentPadding = PaddingValues(top = padding.calculateTopPadding()),
            refreshTexts = refreshTexts,
        ) {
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
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = padding.adaptiveContentPadding(
                        layoutDirection = layoutDirection,
                        extraStart = singlePaneHorizontalExtra,
                        extraEnd = singlePaneHorizontalExtra,
                        extraBottom = 24.dp,
                    )
                ) {
                if (loading) {
                    item {
                        Text(
                            text = "Loading...",
                            modifier = Modifier.padding(16.dp),
                            color = MiuixTheme.colorScheme.onSurfaceSecondary
                        )
                    }
                } else if (files.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.local_lyric_dir_empty),
                            modifier = Modifier.padding(16.dp),
                            color = MiuixTheme.colorScheme.onSurfaceSecondary
                        )
                    }
                } else {
                    item {
                        SmallTitle(text = stringResource(R.string.local_lyric_dir_file_count, files.size))
                    }
                    items(files, key = { it.uri.toString() }) { file ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.fileName, fontWeight = FontWeight.SemiBold)
                                    }
                                    TextButton(
                                        text = stringResource(R.string.local_lyric_edit_match),
                                        onClick = {
                                            editTarget = file
                                            editTitle = file.customMatch?.title
                                                ?: file.metadata?.title
                                                ?: file.fileName.substringBeforeLast(".")
                                            editArtist = file.customMatch?.artist
                                                ?: file.metadata?.artist ?: ""
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                val meta = file.metadata
                                MiuixFileInfoRow(stringResource(R.string.local_lyric_match_title), meta?.title ?: "-")
                                MiuixFileInfoRow(stringResource(R.string.local_lyric_match_artist), meta?.artist ?: "-")
                                if (file.customMatch != null) {
                                    MiuixFileInfoRow(
                                        stringResource(R.string.local_lyric_custom_match_label_short),
                                        "${file.customMatch.artist} - ${file.customMatch.title}"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        MiuixBlurDialog(
            title = editTarget?.fileName ?: "",
            summary = stringResource(R.string.local_lyric_edit_match_desc),
            show = editTarget != null,
            onDismissRequest = { editTarget = null }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val meta = editTarget?.metadata
                meta?.let { metadata ->
                    if (metadata.title != null || metadata.artist != null) {
                        Text(
                            text = stringResource(
                                R.string.local_lyric_metadata_hint,
                                metadata.artist.orEmpty(),
                                metadata.title.orEmpty()
                            ),
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                }
                InputField(
                    query = editTitle,
                    onQueryChange = { editTitle = it },
                    onSearch = {},
                    expanded = false,
                    onExpandedChange = {},
                    label = stringResource(R.string.local_lyric_match_title)
                )
                Spacer(modifier = Modifier.height(8.dp))
                InputField(
                    query = editArtist,
                    onQueryChange = { editArtist = it },
                    onSearch = {},
                    expanded = false,
                    onExpandedChange = {},
                    label = stringResource(R.string.local_lyric_match_artist)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        text = stringResource(R.string.local_lyric_reset_match),
                        onClick = {
                            editTarget?.let { dirManager.removeCustomMatch(it.uri) }
                            files = files.map {
                                if (it.uri == editTarget?.uri) it.copy(customMatch = null) else it
                            }
                            editTarget = null
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(
                            textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        text = stringResource(android.R.string.ok),
                        onClick = {
                            if (editTitle.isNotBlank()) {
                                editTarget?.let { file ->
                                    dirManager.setCustomMatch(file.uri, editTitle.trim(), editArtist.trim())
                                    val newMatch = LocalLyricDirectoryManager.CustomMatch(
                                        file.uri.toString(), editTitle.trim(), editArtist.trim()
                                    )
                                    files = files.map {
                                        if (it.uri == file.uri) it.copy(customMatch = newMatch) else it
                                    }
                                }
                            }
                            editTarget = null
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary()
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixFileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MiuixTheme.colorScheme.onSurfaceSecondary)
        Text(value)
    }
    Spacer(modifier = Modifier.height(4.dp))
}


