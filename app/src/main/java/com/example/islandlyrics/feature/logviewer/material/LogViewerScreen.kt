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

package com.example.islandlyrics.feature.logviewer.material

import com.example.islandlyrics.ui.material.blur.MaterialBlurAlertDialog
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu

import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import android.widget.Toast
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import com.example.islandlyrics.ui.theme.material.MaterialExpressiveGroup
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.logging.LogManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogViewerScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var searchQuery by remember { mutableStateOf("") }
    var filterLevel by remember { mutableStateOf("ALL") } // ALL, E, W, D
    var logs by remember { mutableStateOf<List<LogManager.LogEntry>>(emptyList()) }
    var originalLogs by remember { mutableStateOf<List<LogManager.LogEntry>>(emptyList()) }
    var showRecordLevelMenu by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var exportToDownloads by remember { mutableStateOf(false) }
    var recordLevel by remember {
        mutableStateOf(
            AppLogger.LogLevel.fromPreference(
                AppPreferences.of(context).getString(AppPreferences.Keys.LOG_RECORD_LEVEL, null)
            )
        )
    }
    val listState = rememberLazyListState()
    val levelError = stringResource(R.string.log_viewer_level_error)
    val levelWarnPlus = stringResource(R.string.log_viewer_level_warn_plus)
    val levelInfoPlus = stringResource(R.string.log_viewer_level_info_plus)
    val levelDebugPlus = stringResource(R.string.log_viewer_level_debug_plus)
    val recordLevelOptions = listOf(
        AppLogger.LogLevel.ERROR to levelError,
        AppLogger.LogLevel.WARN to levelWarnPlus,
        AppLogger.LogLevel.INFO to levelInfoPlus,
        AppLogger.LogLevel.DEBUG to levelDebugPlus
    )
    val exportOptions = listOf(
        stringResource(R.string.log_viewer_time_last_1h),
        stringResource(R.string.log_viewer_time_last_24h),
        stringResource(R.string.log_viewer_time_all)
    )

    // Load logs
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val loaded = LogManager.getInstance().getLogEntries(context)
            withContext(Dispatchers.Main) {
                originalLogs = loaded
                logs = loaded
                if (logs.isNotEmpty()) {
                    listState.scrollToItem(logs.size - 1)
                }
            }
        }
    }

    // Filter logic
    LaunchedEffect(searchQuery, filterLevel, originalLogs) {
        logs = originalLogs.filter { entry ->
            val levelMatch = filterLevel == "ALL" || entry.level == filterLevel
            val textMatch = searchQuery.isEmpty() ||
                    entry.message.contains(searchQuery, ignoreCase = true) ||
                    entry.tag.contains(searchQuery, ignoreCase = true)
            levelMatch && textMatch
        }
    }

    val layoutInfo = LocalAppWindowLayout.current
    val hasStartRail = LocalAdaptiveHasStartRail.current
    val filterHorizontalInsets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(if (hasStartRail) WindowInsetsSides.End else WindowInsetsSides.Horizontal)
    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        topBar = {
            MaterialBlurTopAppBar(
                title = { Text(stringResource(R.string.log_viewer_title)) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.log_viewer_back))
                        }
                    }
                },
                actions = {
                    // Export
                    IconButton(onClick = {
                        exportToDownloads = false
                        showExportDialog = true
                    }) {
                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.log_viewer_export))
                    }
                    // Save
                    IconButton(onClick = {
                        exportToDownloads = true
                        showExportDialog = true
                    }) {
                        Icon(Icons.Default.Download, contentDescription = stringResource(R.string.log_viewer_save))
                    }
                    // Clear
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.log_viewer_clear))
                    }
                },
                scrollBehavior = topBarScrollBehavior,
                bottomContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(filterHorizontalInsets),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .widthIn(max = 1000.dp)
                                .fillMaxWidth()
                        ) {
                            val compactFilterRow = layoutInfo.isLandscape && maxWidth >= 600.dp
                            Column(modifier = Modifier.padding(8.dp)) {
                                if (compactFilterRow) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            label = { Text(stringResource(R.string.log_viewer_search)) },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true
                                        )
                                        FilterChip(
                                            selected = filterLevel == "ALL",
                                            onClick = { filterLevel = "ALL" },
                                            label = { Text(stringResource(R.string.log_viewer_level_all)) }
                                        )
                                        FilterChip(
                                            selected = filterLevel == "E",
                                            onClick = { filterLevel = "E" },
                                            label = { Text(stringResource(R.string.log_viewer_level_error)) },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.errorContainer)
                                        )
                                        FilterChip(
                                            selected = filterLevel == "W",
                                            onClick = { filterLevel = "W" },
                                            label = { Text(stringResource(R.string.log_viewer_level_warn)) },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer)
                                        )
                                        FilterChip(
                                            selected = filterLevel == "D",
                                            onClick = { filterLevel = "D" },
                                            label = { Text(stringResource(R.string.log_viewer_level_debug)) }
                                        )
                                        Box {
                                            AssistChip(
                                                onClick = { showRecordLevelMenu = true },
                                                label = {
                                                    Text(stringResource(R.string.log_viewer_record_prefix, recordLevelOptions.first { it.first == recordLevel }.second))
                                                },
                                                trailingIcon = {
                                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                                }
                                            )
                                            MaterialBlurDropdownMenu(
                                                expanded = showRecordLevelMenu,
                                                onDismissRequest = { showRecordLevelMenu = false }
                                            ) {
                                                recordLevelOptions.forEach { (level, label) ->
                                                    DropdownMenuItem(
                                                        text = { Text(label) },
                                                        onClick = {
                                                            recordLevel = level
                                                            AppPreferences.of(context)
                                                                .edit()
                                                                .putString(AppPreferences.Keys.LOG_RECORD_LEVEL, level.preferenceValue)
                                                                .apply()
                                                            AppLogger.getInstance().setMinimumLevel(level)
                                                            showRecordLevelMenu = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        label = { Text(stringResource(R.string.log_viewer_search)) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = filterLevel == "ALL",
                                            onClick = { filterLevel = "ALL" },
                                            label = { Text(stringResource(R.string.log_viewer_level_all)) }
                                        )
                                        FilterChip(
                                            selected = filterLevel == "E",
                                            onClick = { filterLevel = "E" },
                                            label = { Text(stringResource(R.string.log_viewer_level_error)) },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.errorContainer)
                                        )
                                        FilterChip(
                                            selected = filterLevel == "W",
                                            onClick = { filterLevel = "W" },
                                            label = { Text(stringResource(R.string.log_viewer_level_warn)) },
                                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer)
                                        )
                                        FilterChip(
                                            selected = filterLevel == "D",
                                            onClick = { filterLevel = "D" },
                                            label = { Text(stringResource(R.string.log_viewer_level_debug)) }
                                        )
                                    }
                                    Box(modifier = Modifier.padding(top = 8.dp)) {
                                        AssistChip(
                                            onClick = { showRecordLevelMenu = true },
                                            label = {
                                                Text(stringResource(R.string.log_viewer_record_prefix, recordLevelOptions.first { it.first == recordLevel }.second))
                                            },
                                            trailingIcon = {
                                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                            }
                                        )
                                        MaterialBlurDropdownMenu(
                                            expanded = showRecordLevelMenu,
                                            onDismissRequest = { showRecordLevelMenu = false }
                                        ) {
                                            recordLevelOptions.forEach { (level, label) ->
                                                DropdownMenuItem(
                                                    text = { Text(label) },
                                                    onClick = {
                                                        recordLevel = level
                                                        AppPreferences.of(context)
                                                            .edit()
                                                            .putString(AppPreferences.Keys.LOG_RECORD_LEVEL, level.preferenceValue)
                                                            .apply()
                                                        AppLogger.getInstance().setMinimumLevel(level)
                                                        showRecordLevelMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    scope.launch {
                        if (logs.isNotEmpty()) {
                            listState.animateScrollToItem(logs.size - 1)
                        }
                    }
                }
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.log_viewer_scroll_bottom))
            }
        },
        containerColor = materialPageContainerColor()
    ) { padding ->
        val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
        val startPadding = padding.calculateStartPadding(layoutDirection)
        val endPadding = padding.calculateEndPadding(layoutDirection)
        val topPadding = padding.calculateTopPadding()
        val bottomPadding = padding.calculateBottomPadding()
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .padding(start = startPadding, end = endPadding)
                    .widthIn(max = 1000.dp)
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                contentPadding = PaddingValues(top = topPadding + 4.dp, bottom = bottomPadding + 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (logs.isEmpty()) {
                    item {
                        MaterialExpressiveGroup(horizontalPadding = 0.dp) {
                            item {
                                ListItem(
                                    headlineContent = { Text(stringResource(R.string.log_viewer_no_match_title)) },
                                    supportingContent = { Text(stringResource(R.string.log_viewer_no_match_summary)) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                )
                            }
                        }
                    }
                } else {
                    items(logs) { entry ->
                        LogItem(entry)
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        MaterialBlurAlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(stringResource(R.string.log_viewer_export_title)) },
            text = {
                Column {
                    exportOptions.forEachIndexed { index, label ->
                        TextButton(
                            onClick = {
                                val timeRange = when (index) {
                                    0 -> 60 * 60 * 1000L
                                    1 -> 24 * 60 * 60 * 1000L
                                    else -> -1L
                                }
                                if (exportToDownloads) {
                                    LogManager.getInstance().exportLogToDownloads(context, timeRange)
                                } else {
                                    LogManager.getInstance().exportLog(context, timeRange)
                                }
                                showExportDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(stringResource(R.string.log_viewer_cancel))
                }
            }
        )
    }

    if (showClearDialog) {
        val logsClearedMessage = stringResource(R.string.log_viewer_cleared)
        MaterialBlurAlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.log_viewer_clear_title)) },
            text = { Text(stringResource(R.string.log_viewer_clear_message)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        LogManager.getInstance().clearLog(context)
                        withContext(Dispatchers.Main) {
                            originalLogs = emptyList()
                            logs = emptyList()
                            Toast.makeText(context, logsClearedMessage, Toast.LENGTH_SHORT).show()
                            showClearDialog = false
                        }
                    }
                }) {
                    Text(stringResource(R.string.log_viewer_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.log_viewer_cancel))
                }
            }
        )
    }
}

@Composable
fun LogItem(entry: LogManager.LogEntry) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val warningColor = if (isDark) Color(0xFFFFCA28) else Color(0xFFB26A00)
    val color = when (entry.level) {
        "E" -> MaterialTheme.colorScheme.error
        "W" -> warningColor
        "D" -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.level,
                    color = color,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = Modifier.width(24.dp)
                )
                Text(
                    text = entry.timestamp.substringAfter(" "), // Show only time
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = entry.tag,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                fontSize = 12.sp
            )
        }
    }
}
