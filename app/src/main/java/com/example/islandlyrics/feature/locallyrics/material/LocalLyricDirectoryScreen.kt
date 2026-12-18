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

package com.example.islandlyrics.feature.locallyrics.material

import com.example.islandlyrics.ui.material.blur.MaterialBlurAlertDialog

import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import com.example.islandlyrics.ui.theme.material.segmentedCardShape
import com.example.islandlyrics.lyrics.export.LyricExporter
import com.example.islandlyrics.lyrics.local.LocalLyricDirectoryManager
import com.example.islandlyrics.lyrics.local.LocalLyricDirectoryManager.LrcFileInfo
import com.example.islandlyrics.feature.lyric.toUserMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LocalLyricDirectoryScreen(
    directoryUri: Uri,
    directoryName: String,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val dirManager = remember { LocalLyricDirectoryManager.getInstance(context) }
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

    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        containerColor = materialPageContainerColor(),
        topBar = {
            MaterialBlurTopAppBar(
                title = { Text(directoryName) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        dirManager.setExportDirectory(directoryUri)
                        Toast.makeText(context, context.getString(R.string.local_lyric_export_dir_set), Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.FolderSpecial, contentDescription = stringResource(R.string.local_lyric_set_export_dir))
                    }
                    IconButton(onClick = {
                        exportScope.launch {
                            val result = LyricExporter.exportCurrentLyrics(context)
                            val msg = result.toUserMessage(context)
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Default.SaveAlt, contentDescription = stringResource(R.string.export_lyric_button))
                    }
                },
                scrollBehavior = topBarScrollBehavior,
            )
        }
    ) { padding ->
        var isRefreshing by remember { mutableStateOf(false) }
        val pullState = rememberPullToRefreshState()

        LaunchedEffect(isRefreshing) {
            if (isRefreshing) {
                reloadFiles()
                isRefreshing = false
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            state = pullState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize()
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
                        extraBottom = 16.dp,
                    )
                ) {
            if (loading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ContainedLoadingIndicator()
                    }
                }
            } else if (files.isEmpty()) {
                item { Text(stringResource(R.string.local_lyric_dir_empty), modifier = Modifier.padding(16.dp)) }
            } else {
                item {
                    Text(
                        stringResource(R.string.local_lyric_dir_file_count, files.size),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                itemsIndexed(files, key = { _, it -> it.uri.toString() }) { index, file ->
                    val shape = segmentedCardShape(index = index, count = files.size)
                    Surface(
                        onClick = {
                            editTarget = file
                            editTitle = file.customMatch?.title
                                ?: file.metadata?.title
                                ?: file.fileName.substringBeforeLast(".")
                            editArtist = file.customMatch?.artist
                                ?: file.metadata?.artist ?: ""
                        },
                        shape = shape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = if (index < files.lastIndex) 2.dp else 0.dp)
                            .clip(shape)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(file.fileName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    editTarget = file
                                    editTitle = file.customMatch?.title
                                        ?: file.metadata?.title
                                        ?: file.fileName.substringBeforeLast(".")
                                    editArtist = file.customMatch?.artist
                                        ?: file.metadata?.artist ?: ""
                                }) {
                                    Text(stringResource(R.string.local_lyric_edit_match))
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            val meta = file.metadata
                            MaterialFileInfoRow(stringResource(R.string.local_lyric_match_title), meta?.title ?: "-")
                            MaterialFileInfoRow(stringResource(R.string.local_lyric_match_artist), meta?.artist ?: "-")
                            if (file.customMatch != null) {
                                MaterialFileInfoRow(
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

        if (editTarget != null) {
            MaterialBlurAlertDialog(
                onDismissRequest = { editTarget = null },
                title = { Text(editTarget?.fileName ?: "") },
                text = {
                    Column {
                        val meta = editTarget?.metadata
                        meta?.let { metadata ->
                            if (metadata.title != null || metadata.artist != null) {
                                Text(
                                    stringResource(
                                        R.string.local_lyric_metadata_hint,
                                        metadata.artist.orEmpty(),
                                        metadata.title.orEmpty()
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            label = { Text(stringResource(R.string.local_lyric_match_title)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = editArtist,
                            onValueChange = { editArtist = it },
                            label = { Text(stringResource(R.string.local_lyric_match_artist)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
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
                    }) { Text(stringResource(android.R.string.ok)) }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            editTarget?.let { dirManager.removeCustomMatch(it.uri) }
                            files = files.map {
                                if (it.uri == editTarget?.uri) it.copy(customMatch = null) else it
                            }
                            editTarget = null
                        }) { Text(stringResource(R.string.local_lyric_reset_match)) }
                        TextButton(onClick = { editTarget = null }) {
                            Text(stringResource(android.R.string.cancel))
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun MaterialFileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(modifier = Modifier.height(4.dp))
}
