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

@file:Suppress("UnusedMaterial3ScaffoldPaddingParameter")

package com.example.islandlyrics.feature.settings.material



import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.OutlinedSecureTextField
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu

import com.example.islandlyrics.ui.material.blur.MaterialBlurAlertDialog

import android.annotation.SuppressLint
import android.app.Activity
import com.example.islandlyrics.R
import com.example.islandlyrics.core.feed.CommunityFeedAction
import com.example.islandlyrics.core.feed.CommunityFeedActionStyle
import com.example.islandlyrics.core.feed.CommunityFeedItem
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.theme.ThemeHelper
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.feature.faq.FAQActivity
import com.example.islandlyrics.feature.lastfm.LastFmSettingsActivity
import com.example.islandlyrics.feature.lastfm.ListeningProfileTone
import com.example.islandlyrics.feature.lastfm.rememberListeningProfileSummary
import com.example.islandlyrics.feature.lastfm.rememberLocalProfileAvatar
import com.example.islandlyrics.feature.lastfm.resolveSubtitleText
import com.example.islandlyrics.feature.settings.AboutActivity
import com.example.islandlyrics.feature.settings.BackupImportCoordinator
import com.example.islandlyrics.feature.settings.ThirdPartyImportUiState
import com.example.islandlyrics.feature.settings.BackupImportOperation
import com.example.islandlyrics.feature.settings.BackupImportStatus
import com.example.islandlyrics.feature.settings.visibleStages
import com.example.islandlyrics.feature.settings.CommunityDialogState
import com.example.islandlyrics.feature.settings.CommunityMarkdownBody
import com.example.islandlyrics.feature.settings.listeningMessages
import com.example.islandlyrics.feature.settings.messageRes
import com.example.islandlyrics.feature.settings.buildCommunityMarkdown
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider as MaterialHorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.window.DialogProperties
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.ui.rememberBoundTextFieldState
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import com.example.islandlyrics.core.settings.LauncherAliasManager
import com.example.islandlyrics.core.settings.SettingsBackupManager
import com.example.islandlyrics.core.settings.SettingsBackupManager.ParserConflict
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.SettingsBackupManager.PreviewResult
import com.example.islandlyrics.core.settings.search.MainSettingsDialogType
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.core.settings.search.SettingsSearchEngine
import com.example.islandlyrics.core.settings.search.SettingsSearchHistoryStore
import com.example.islandlyrics.core.settings.search.SettingsUiVariant
import com.example.islandlyrics.runtime.service.MediaMonitorService
import com.example.islandlyrics.runtime.playingapp.NewPlayingAppNotifier
import androidx.compose.foundation.background
import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import com.example.islandlyrics.ui.theme.material.MaterialExpressiveGroup
import com.example.islandlyrics.ui.theme.material.MaterialExpressiveSwitch
import com.example.islandlyrics.ui.theme.material.isMaterialTopBarScrolled
import com.example.islandlyrics.ui.material.search.materialSettingHighlight
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
@SuppressLint("BatteryLife")
@Suppress("UNUSED_PARAMETER")
internal fun SettingsScreen(
    thirdPartyImporter: ThirdPartyImportUiState,
    onCheckUpdate: () -> Unit,
    onShowDiagnostics: () -> Unit,
    updateVersionText: String,
    updateCodenameText: String,
    updateBuildText: String,
    onOpenCustomSettings: () -> Unit = {},
    onOpenCapsuleNotification: () -> Unit = {},
    onOpenDesktopLyrics: (() -> Unit)? = null,
    onOpenFullscreenPlayback: (() -> Unit)? = null,
    onOpenCommunity: (() -> Unit)? = null,
    onOpenFaq: (() -> Unit)? = null,
    onOpenAbout: (() -> Unit)? = null,
    onOpenLocalLyricDirectories: () -> Unit = {},
    onOpenLocalLyricDirectory: ((Uri, String) -> Unit)? = null,
    onOpenOnlineLyricRematch: (() -> Unit)? = null,
    onOpenLastFm: (() -> Unit)? = null,
    onOpenCacheManagement: (() -> Unit)? = null,
    onOpenLab: (() -> Unit)? = null,
    onNavigateAction: ((SettingsSearchAction.Navigate) -> Unit)? = null,
    showBackButton: Boolean = true,
    extraBottomPadding: androidx.compose.ui.unit.Dp = 0.dp,
    isMasterPane: Boolean = false,
    selectedDetailTarget: SettingsNavigationTarget? = null,
) {
    val context = LocalContext.current
    val layoutInfo = LocalAppWindowLayout.current
    val focusManager = LocalFocusManager.current
    val layoutDirection = LocalLayoutDirection.current
    val prefs = remember { context.getSharedPreferences("IslandLyricsPrefs", Context.MODE_PRIVATE) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val backupImportCoordinator = remember(context) { BackupImportCoordinator(context) }
    val canChooseImportSource = !backupImportCoordinator.isBusy && !thirdPartyImporter.busy
    val backupExportSuccessFormat = stringResource(R.string.settings_backup_export_success)
    val backupExportSuccessWithCacheFormat = stringResource(R.string.settings_backup_export_success_with_cache)
    val backupExportSuccessWithSensitiveFormat = stringResource(R.string.settings_backup_export_success_with_sensitive)
    val backupExportFailedText = stringResource(R.string.settings_backup_export_failed)
    val backupImportSuccessFormat = stringResource(R.string.settings_backup_import_success)
    val backupImportSuccessWithCacheFormat = stringResource(R.string.settings_backup_import_success_with_cache)
    val backupImportSuccessWithSensitiveFormat = stringResource(R.string.settings_backup_import_success_with_sensitive)
    val backupImportFailedText = stringResource(R.string.settings_backup_import_failed)
    val sensitivePasswordInvalidText = stringResource(R.string.backup_sensitive_password_invalid)
    val devModeEnabled by LyricRepository.getInstance().devModeEnabled.observeAsState(false)
    val offlineModeEnabled = OfflineModeManager.isEnabled(context)
    val listeningProfile = rememberListeningProfileSummary()
    val listeningProfileSubtitle = listeningProfile.resolveSubtitleText()
    val mainSettingBringIntoViewRequester = remember { BringIntoViewRequester() }
    var mainSettingHighlightKey by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    // Settings search state
    var settingsSearchQuery by remember { mutableStateOf("") }
    var settingsSearchExpanded by remember { mutableStateOf(false) }
    var searchHistory by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(settingsSearchExpanded) {
        if (settingsSearchExpanded) {
            searchHistory = SettingsSearchHistoryStore.getHistory(context)
            listState.scrollToItem(0)
        }
    }
    BackHandler(enabled = settingsSearchExpanded) {
        settingsSearchExpanded = false
        settingsSearchQuery = ""
        focusManager.clearFocus()
    }
    val searchResults = remember(settingsSearchQuery, context) {
        if (settingsSearchQuery.isNotBlank()) {
            SettingsSearchEngine.search(context, settingsSearchQuery, SettingsUiVariant.MATERIAL)
        } else {
            emptyList()
        }
    }
    var showLanguageDropdown by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    @Composable
    fun mainSettingModifier(key: String): Modifier {
        val targetModifier = if (mainSettingHighlightKey == key) {
            Modifier.bringIntoViewRequester(mainSettingBringIntoViewRequester)
        } else {
            Modifier
        }
        return targetModifier.materialSettingHighlight(
            targetKey = mainSettingHighlightKey,
            currentKey = key,
            onHighlightComplete = { mainSettingHighlightKey = null }
        )
    }

    LaunchedEffect(mainSettingHighlightKey) {
        val key = mainSettingHighlightKey
        if (key != null) {
            val cardIndex = when (key) {
                "key_filter_online_lyric_info_lines", "key_detect_instrumental" -> 4
                "key_recommend_media_app", "key_new_playing_app_alert" -> 6
                "key_language", "key_hide_recents", "key_hide_launcher" -> 12
                else -> null
            }
            if (cardIndex != null) {
                listState.animateScrollToItem(cardIndex)
            }
            kotlinx.coroutines.delay(150)
            mainSettingBringIntoViewRequester.bringIntoView()
        }
    }

    // Backup category selection states
    var showExportSheet by remember { mutableStateOf(false) }
    var selectedExportCategories by remember {
        mutableStateOf(BackupCategories.ALL_CATEGORIES.flatMap { c ->
            if (c.subGroups.isNotEmpty()) c.subGroups.map { it.id } else listOf(c.id)
        }.toSet())
    }
    var selectedSensitiveExportItems by remember { mutableStateOf(emptySet<String>()) }
    var pendingSensitiveExportPassword by remember { mutableStateOf<CharArray?>(null) }
    var showSensitiveExportPasswordDialog by remember { mutableStateOf(false) }
    var showImportPreviewDialog by remember { mutableStateOf(false) }
    var importPreviewResult by remember { mutableStateOf<PreviewResult?>(null) }
    var listeningImportMode by remember { mutableStateOf(SettingsBackupManager.ListeningImportMode.Merge) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var selectedImportCategories by remember { mutableStateOf(setOf<String>()) }
    var selectedSensitiveImportItems by remember { mutableStateOf(emptySet<String>()) }
    var pendingSensitiveImportPassword by remember { mutableStateOf<CharArray?>(null) }
    var showSensitiveImportPasswordDialog by remember { mutableStateOf(false) }

    // Parser conflict resolution state
    var showParserConflictDialog by remember { mutableStateOf(false) }
    var showHideLauncherDialog by remember { mutableStateOf(false) }
    var parserConflicts by remember { mutableStateOf<List<ParserConflict>>(emptyList()) }
    var pendingConflictRules by remember { mutableStateOf<String?>(null) }
    var pendingConflictSelections by remember { mutableStateOf(setOf<String>()) }
    var conflictKeepExisting by remember { mutableStateOf(setOf<String>()) }

    // Parser import mode chooser (merge vs replace) state
    var showParserImportModeDialog by remember { mutableStateOf(false) }
    var pendingModeImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingModeImportPreview by remember { mutableStateOf<PreviewResult?>(null) }
    var pendingModeImportLeafIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingModeImportSensitiveIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingModeImportPassword by remember { mutableStateOf<CharArray?>(null) }

    fun clearPendingModeImport() {
        pendingModeImportUri = null
        pendingModeImportPreview = null
        pendingModeImportLeafIds = emptySet()
        pendingModeImportSensitiveIds = emptySet()
        pendingModeImportPassword?.fill('\u0000')
        pendingModeImportPassword = null
    }

    fun importBackup(
        uri: Uri,
        preview: PreviewResult,
        selectedLeafIds: Set<String>,
        selectedSensitiveItemIds: Set<String>,
        sensitivePassword: CharArray? = null,
        parserImportMode: SettingsBackupManager.ParserImportMode? = null
    ) {
        if (backupImportCoordinator.isBusy) {
            sensitivePassword?.fill('\u0000')
            return
        }
        // If the selection includes parser rules and no mode was chosen yet,
        // ask the user whether to merge with or replace the existing rules.
        if (parserImportMode == null && BackupCategories.hasParserRuleSelection(selectedLeafIds)) {
            pendingModeImportUri = uri
            pendingModeImportPreview = preview
            pendingModeImportLeafIds = selectedLeafIds
            pendingModeImportSensitiveIds = selectedSensitiveItemIds
            pendingModeImportPassword = sensitivePassword
            showParserImportModeDialog = true
            return
        }
        coroutineScope.launch {
            val result = try {
                backupImportCoordinator.importSelected(
                    uri = uri,
                    preview = preview,
                    selectedLeafIds = selectedLeafIds,
                    selectedSensitiveItemIds = selectedSensitiveItemIds,
                    sensitivePassword = sensitivePassword,
                    parserImportMode = parserImportMode ?: SettingsBackupManager.ParserImportMode.Merge,
                    listeningImportMode = listeningImportMode,
                )
            } finally {
                if (!preview.isZip) sensitivePassword?.fill('\u0000')
            }
            if (result.parserConflicts.isNotEmpty()) {
                parserConflicts = result.parserConflicts
                pendingConflictRules = result.pendingParserRules
                pendingConflictSelections = selectedLeafIds
                conflictKeepExisting = emptySet()
                showParserConflictDialog = true
                val listeningMessages = result.listeningMessages(context)
                if (listeningMessages.isNotEmpty()) snackbarHostState.showSnackbar(listeningMessages.joinToString("\n"))
            } else {
                val sensitiveImportFailed = !result.success && selectedSensitiveItemIds.isNotEmpty() && result.listeningErrors.isEmpty()
                if (sensitiveImportFailed) {
                    showSensitiveImportPasswordDialog = true
                }
                val listeningMessages = result.listeningMessages(context)
                val message = if (result.listeningErrors.isNotEmpty()) {
                    listeningMessages.joinToString("\n")
                } else if (result.success) {
                    if (result.sensitiveItemCount > 0) {
                        String.format(
                            Locale.getDefault(),
                            backupImportSuccessWithSensitiveFormat,
                            result.importedCount,
                            result.lyricCacheCount,
                            result.sensitiveItemCount
                        )
                    } else if (result.lyricCacheCount > 0) {
                        String.format(
                            Locale.getDefault(),
                            backupImportSuccessWithCacheFormat,
                            result.importedCount,
                            result.lyricCacheCount
                        )
                    } else {
                        String.format(Locale.getDefault(), backupImportSuccessFormat, result.importedCount)
                    }
                } else {
                    if (selectedSensitiveItemIds.isNotEmpty()) {
                        sensitivePasswordInvalidText
                    } else {
                        backupImportFailedText
                    }
                }
                val details = if (result.success) (listOfNotNull(message.takeIf { result.importedCount > 0 ||
                    result.lyricCacheCount > 0 || result.sensitiveItemCount > 0 || listeningMessages.isEmpty() }) +
                    listeningMessages).joinToString("\n") else message
                snackbarHostState.showSnackbar(details)
            }
            if (result.success || selectedSensitiveItemIds.isEmpty() || result.listeningErrors.isNotEmpty()) {
                selectedSensitiveImportItems = emptySet()
                pendingImportUri = null
                importPreviewResult = null
            }
        }
    }

    // Resume the pending import with the chosen parser import mode.
    // Password ownership moves back to importBackup (it zeroes the array when done).
    fun resumePendingModeImport(mode: SettingsBackupManager.ParserImportMode) {
        showParserImportModeDialog = false
        val uri = pendingModeImportUri
        val preview = pendingModeImportPreview
        val leafIds = pendingModeImportLeafIds
        val sensitiveIds = pendingModeImportSensitiveIds
        val password = pendingModeImportPassword
        pendingModeImportUri = null
        pendingModeImportPreview = null
        pendingModeImportLeafIds = emptySet()
        pendingModeImportSensitiveIds = emptySet()
        pendingModeImportPassword = null
        if (uri != null && preview != null) {
            importBackup(uri, preview, leafIds, sensitiveIds, password, mode)
        }
    }

    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) {
            pendingSensitiveExportPassword?.fill('\u0000')
            pendingSensitiveExportPassword = null
            selectedSensitiveExportItems = emptySet()
            return@rememberLauncherForActivityResult
        }
        val sensitivePassword = pendingSensitiveExportPassword
        pendingSensitiveExportPassword = null
        val sensitiveItemIds = selectedSensitiveExportItems
        selectedSensitiveExportItems = emptySet()
        coroutineScope.launch {
            val includeLyricCache = selectedExportCategories.contains("lyric_cache")
            val result = SettingsBackupManager.exportToZip(
                context,
                uri,
                selectedExportCategories,
                includeLyricCache,
                sensitiveItemIds,
                sensitivePassword
            )
            val message = if (result.success) {
                if (result.sensitiveItemCount > 0) {
                    String.format(
                        Locale.getDefault(),
                        backupExportSuccessWithSensitiveFormat,
                        result.exportedCount,
                        result.lyricCacheCount,
                        result.sensitiveItemCount
                    )
                } else if (result.lyricCacheCount > 0) {
                    String.format(Locale.getDefault(), backupExportSuccessWithCacheFormat, result.exportedCount, result.lyricCacheCount)
                } else {
                    String.format(Locale.getDefault(), backupExportSuccessFormat, result.exportedCount)
                }
            } else {
                backupExportFailedText
            }
            val listeningMessages = result.listeningMessages(context)
            val details = if (result.success) (listOfNotNull(message.takeIf { result.exportedCount > 0 ||
                result.lyricCacheCount > 0 || result.sensitiveItemCount > 0 || listeningMessages.isEmpty() }) +
                listeningMessages).joinToString("\n") else message
            snackbarHostState.showSnackbar(details)
        }
    }
    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (backupImportCoordinator.isBusy) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val preview = backupImportCoordinator.preview(uri)
            if (preview.success) {
                importPreviewResult = preview
                listeningImportMode = SettingsBackupManager.ListeningImportMode.Merge
                pendingImportUri = uri
                // Build dynamic categories list (including parser rules from backup file)
                val parserJson = preview.parserRulesJson
                val dynamicCategoriesList = BackupCategories.ALL_CATEGORIES.map { cat ->
                    when (cat.id) {
                        "parser_rules" -> cat.copy(
                            subGroups = BackupCategories.parserAppSubGroupsFromJson(parserJson, preview.hasParserTemplate)
                        )
                        else -> cat
                    }
                }
                // Convert category IDs to leaf IDs for the dialog - ALL selected by default
                selectedImportCategories = preview.categoryCounts.keys.flatMap { catId ->
                    val cat = dynamicCategoriesList.find { it.id == catId }
                    if (cat != null && cat.subGroups.isNotEmpty()) {
                        cat.subGroups.map { it.id }
                    } else {
                        listOf(catId)
                    }
                }.toSet()
                // Also include lyric_cache if present in ZIP
                if (preview.lyricCacheEntryCount != 0) {
                    selectedImportCategories = selectedImportCategories + "lyric_cache"
                }
                showImportPreviewDialog = true
            } else {
                snackbarHostState.showSnackbar(preview.listeningError?.let { context.getString(it.messageRes()) }
                    ?: backupImportFailedText)
            }
        }
    }

    fun checkPostNotificationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    var postNotificationGranted by remember { mutableStateOf(checkPostNotificationPermission()) }
    var showPostNotificationSettings by remember { mutableStateOf(false) }
    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        postNotificationGranted = granted
        showPostNotificationSettings = !granted
    }

    fun openPostNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            })
        }
    }

    fun requestPostNotificationPermission() {
        if (postNotificationGranted) {
            openPostNotificationSettings()
        } else {
            postNotificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun checkNotificationPermission(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
    var notificationGranted by remember { mutableStateOf(checkNotificationPermission()) }
    var launcherHidden by remember { mutableStateOf(LauncherAliasManager.isHidden(context)) }

    fun handleSearchAction(action: SettingsSearchAction) {
        when (action) {
            SettingsSearchAction.RequestPostNotificationPermission -> {
                focusManager.clearFocus()
                requestPostNotificationPermission()
            }
            is SettingsSearchAction.Navigate -> {
                if (action.target == SettingsNavigationTarget.MAIN_SETTINGS) {
                    settingsSearchExpanded = false
                    settingsSearchQuery = ""
                    focusManager.clearFocus()
                    mainSettingHighlightKey = action.targetItemKey
                } else if (onNavigateAction != null) {
                    onNavigateAction(action)
                } else {
                    when (action.target) {
                        SettingsNavigationTarget.MAIN_SETTINGS -> Unit
                        SettingsNavigationTarget.CAPSULE_NOTIFICATION -> onOpenCapsuleNotification()
                        SettingsNavigationTarget.APP_UI -> onOpenCustomSettings()
                        SettingsNavigationTarget.DESKTOP_LYRICS -> onOpenDesktopLyrics?.invoke() ?: onOpenCustomSettings()
                        SettingsNavigationTarget.FULLSCREEN_PLAYBACK -> onOpenFullscreenPlayback?.invoke() ?: onOpenCustomSettings()
                        SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES -> onOpenLocalLyricDirectories()
                        SettingsNavigationTarget.CACHE_MANAGEMENT -> onOpenCacheManagement?.invoke() ?: Unit
                        SettingsNavigationTarget.ONLINE_LYRIC_REMATCH -> onOpenOnlineLyricRematch?.invoke() ?: Unit
                        SettingsNavigationTarget.LAST_FM -> {
                            if (action.targetItemKey == null && onOpenLastFm != null) onOpenLastFm()
                            else context.startActivity(Intent(context, LastFmSettingsActivity::class.java)
                                .putExtra(LastFmSettingsActivity.EXTRA_TARGET_ITEM_KEY, action.targetItemKey))
                        }
                        SettingsNavigationTarget.APPLE_MUSIC -> context.startActivity(
                            Intent(context, com.example.islandlyrics.feature.applemusic.AppleMusicSettingsActivity::class.java)
                        )
                        SettingsNavigationTarget.FAQ -> onOpenFaq?.invoke() ?: Unit
                        SettingsNavigationTarget.COMMUNITY -> onOpenCommunity?.invoke() ?: Unit
                        SettingsNavigationTarget.ABOUT -> onOpenAbout?.invoke() ?: Unit
                        SettingsNavigationTarget.DIAGNOSTICS -> onShowDiagnostics()
                        SettingsNavigationTarget.LAB -> onOpenLab?.invoke() ?: Unit
                        SettingsNavigationTarget.PARSER_RULES -> context.startActivity(
                            Intent(context, com.example.islandlyrics.feature.parserrule.ParserRuleActivity::class.java)
                        )
                    }
                }
            }
            is SettingsSearchAction.TriggerDialog -> {
                when (action.dialog) {
                    MainSettingsDialogType.PRIVACY_NOTIFICATION_LISTENER -> {
                        if (notificationGranted) {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } else {
                            showPrivacyDialog = true
                        }
                    }
                    MainSettingsDialogType.HIDE_LAUNCHER -> {
                        if (launcherHidden) {
                            launcherHidden = false
                            LauncherAliasManager.setAliasEnabled(context, true)
                        } else {
                            showHideLauncherDialog = true
                        }
                    }
                    MainSettingsDialogType.BACKUP_EXPORT -> showExportSheet = true
                    MainSettingsDialogType.BACKUP_IMPORT -> {
                        importSettingsLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                    }
                    MainSettingsDialogType.IMPORT_OTHER_APPS -> {
                        if (canChooseImportSource) thirdPartyImporter.openSources()
                    }
                    MainSettingsDialogType.LANGUAGE_PICKER -> {
                        mainSettingHighlightKey = "key_language"
                    }
                }
            }
            is SettingsSearchAction.LaunchIntent -> {
                try {
                    context.startActivity(action.intentBuilder(context))
                } catch (_: Exception) {
                    // Ignore unavailable system settings on this device.
                }
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                notificationGranted = checkNotificationPermission()
                postNotificationGranted = checkPostNotificationPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }


    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        snackbarHost = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 96.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                SnackbarHost(hostState = snackbarHostState)
            }
        },
        topBar = {
            val hasStartRail = LocalAdaptiveHasStartRail.current
            val searchCutoutInsets = WindowInsets.displayCutout.only(
                if (hasStartRail) WindowInsetsSides.End else WindowInsetsSides.Horizontal
            )
            val isScrolled = isMaterialTopBarScrolled(topBarScrollBehavior)
            val searchFieldContainerColor by animateColorAsState(
                targetValue = if (isScrolled) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "settingsSearchFieldContainerColor",
            )
            MaterialBlurTopAppBar(
                title = { Text(stringResource(R.string.title_app_settings)) },
                navigationIcon = if (showBackButton) {
                    {
                        IconButton(onClick = { (context as? Activity)?.finish() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                } else {
                    {}
                },
                scrollBehavior = topBarScrollBehavior,
                bottomContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isMasterPane) Modifier else Modifier.windowInsetsPadding(searchCutoutInsets)),
                        contentAlignment = Alignment.Center
                    ) {
                        TextField(
                            value = settingsSearchQuery,
                            onValueChange = {
                                settingsSearchQuery = it
                                settingsSearchExpanded = true
                            },
                            modifier = Modifier
                                .then(
                                    if (isMasterPane) Modifier.fillMaxWidth()
                                    else Modifier.widthIn(max = layoutInfo.maxReadableWidth).fillMaxWidth()
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .heightIn(min = 52.dp)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) settingsSearchExpanded = true
                                },
                            singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = searchFieldContainerColor,
                                unfocusedContainerColor = searchFieldContainerColor,
                                disabledContainerColor = searchFieldContainerColor,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent,
                            ),
                            placeholder = { Text(stringResource(R.string.settings_search)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = if (settingsSearchExpanded) {
                                {
                                    IconButton(
                                        onClick = {
                                            settingsSearchQuery = ""
                                            settingsSearchExpanded = false
                                            focusManager.clearFocus()
                                        }
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.backup_dialog_cancel)
                                        )
                                    }
                                }
                            } else {
                                null
                            }
                        )
                    }
                },
            )
        },
        containerColor = materialPageContainerColor()
    ) { paddingValues ->
        val currentLangCode = ThemeHelper.getLanguage(context)
        val currentLangText = when (currentLangCode) {
            "en" -> stringResource(R.string.lang_english)
            "zh-CN" -> stringResource(R.string.lang_chinese)
            "zh-TW" -> stringResource(R.string.lang_chinese_traditional)
            "ja" -> stringResource(R.string.lang_japanese)
            else -> stringResource(R.string.lang_sys_default)
        }
        var recommendMediaAppEnabled by remember { mutableStateOf(prefs.getBoolean("recommend_media_app", true)) }
        var filterOnlineLyricInfoLines by remember { mutableStateOf(AppPreferences.isOnlineLyricInfoFilterEnabled(prefs)) }
        var detectInstrumental by remember { mutableStateOf(AppPreferences.isInstrumentalDetectionEnabled(prefs)) }
        var hideRecentsEnabled by remember { mutableStateOf(prefs.getBoolean("hide_recents_enabled", false)) }
        var newPlayingAppAlertEnabled by remember { mutableStateOf(prefs.getBoolean(NewPlayingAppNotifier.PREF_ENABLED, false)) }
        val singlePaneHorizontalExtra = if (!isMasterPane && layoutInfo.widthDp > layoutInfo.maxReadableWidth) {
            (layoutInfo.widthDp - layoutInfo.maxReadableWidth) / 2
        } else {
            0.dp
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = if (isMasterPane) {
                PaddingValues(
                    start = paddingValues.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding(),
                    end = 4.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp + extraBottomPadding,
                )
            } else {
                paddingValues.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraBottom = 24.dp + extraBottomPadding,
                    extraStart = singlePaneHorizontalExtra,
                    extraEnd = singlePaneHorizontalExtra,
                )
            }
        ) {
            if (settingsSearchExpanded) {
                if (settingsSearchQuery.isBlank()) {
                    if (searchHistory.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_search_history),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        SettingsSearchHistoryStore.clearHistory(context)
                                        searchHistory = emptyList()
                                    }
                                ) {
                                    Text(stringResource(R.string.settings_search_clear))
                                }
                            }
                        }
                        item {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                searchHistory.forEach { historyQuery ->
                                    AssistChip(
                                        onClick = { settingsSearchQuery = historyQuery },
                                        label = { Text(historyQuery) }
                                    )
                                }
                            }
                        }
                    }
                } else if (searchResults.isEmpty()) {
                    item {
                        MaterialExpressiveGroup {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_search_no_results),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.settings_search_no_results_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        MaterialExpressiveGroup {
                            searchResults.forEach { match ->
                                val summary = buildString {
                                    append(match.breadcrumbText)
                                    match.summary?.let {
                                        append(" · ")
                                        append(it)
                                    }
                                }
                                item {
                                    SettingsActionItem(
                                        title = match.title,
                                        summary = summary,
                                        icon = Icons.Filled.Search,
                                        onClick = {
                                            SettingsSearchHistoryStore.addHistory(context, settingsSearchQuery.trim())
                                            searchHistory = SettingsSearchHistoryStore.getHistory(context)
                                            settingsSearchExpanded = false
                                            settingsSearchQuery = ""
                                            focusManager.clearFocus()
                                            handleSearchAction(match.item.action)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
            // ═══ 0. Listening Profile ═══ (index 0)
            item {
                val avatarInitial = listeningProfile.avatarInitial
                val localAvatar = rememberLocalProfileAvatar(listeningProfile.localAvatarRevision)
                val statusDotColor = when (listeningProfile.tone) {
                    ListeningProfileTone.ACTIVE -> colorResource(R.color.status_active)
                    ListeningProfileTone.WARNING -> MaterialTheme.colorScheme.tertiary
                    ListeningProfileTone.MUTED -> MaterialTheme.colorScheme.outline
                    ListeningProfileTone.NONE -> null
                }
                val profileSelected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.LAST_FM
                val profileContainerColor = if (profileSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    null
                }
                Spacer(modifier = Modifier.height(4.dp))
                MaterialExpressiveGroup {
                    item(containerColor = profileContainerColor) {
                        ListItem(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenLastFm?.invoke()
                                        ?: context.startActivity(Intent(context, LastFmSettingsActivity::class.java))
                                },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (avatarInitial != null) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            }
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (localAvatar != null) {
                                        Image(
                                            bitmap = localAvatar,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else if (avatarInitial != null) {
                                        Text(
                                            text = avatarInitial,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.MusicNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            },
                            content = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = listeningProfile.accountName ?: stringResource(R.string.lastfm_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (statusDotColor != null) {
                                        Badge(containerColor = statusDotColor)
                                    }
                                }
                            },
                            supportingContent = {
                                Text(
                                    text = listeningProfileSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            // ═══ 1. Display & Appearance ═══ (index 1, 2)
            item { SettingsSectionHeader(text = stringResource(R.string.settings_display_appearance_header)) }
            item {
                MaterialExpressiveGroup {
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_capsule_notification),
                            icon = Icons.Filled.MusicNote,
                            selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                            onClick = onOpenCapsuleNotification
                        )
                    }
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_floating_lyrics),
                            icon = Icons.Filled.Tune,
                            selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.DESKTOP_LYRICS,
                            onClick = {
                                onOpenDesktopLyrics?.invoke() ?: onOpenCustomSettings()
                            }
                        )
                    }
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_fullscreen_playback),
                            icon = Icons.Filled.Fullscreen,
                            selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.FULLSCREEN_PLAYBACK,
                            onClick = {
                                onOpenFullscreenPlayback?.invoke() ?: onOpenCustomSettings()
                            }
                        )
                    }
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.page_title_personalization),
                            icon = Icons.Filled.Palette,
                            selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.APP_UI,
                            onClick = onOpenCustomSettings
                        )
                    }
                }
            }

            // ═══ 2. Lyrics & Sources ═══ (index 3, 4)
            item { SettingsSectionHeader(text = stringResource(R.string.settings_lyrics_sources_header)) }
            item {
                MaterialExpressiveGroup {
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_local_lyrics_title),
                            summary = stringResource(R.string.settings_local_lyrics_directories),
                            icon = Icons.Filled.Folder,
                            selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES,
                            onClick = onOpenLocalLyricDirectories
                        )
                    }
                    if (!offlineModeEnabled) {
                        item {
                            SettingsActionItem(
                                title = stringResource(R.string.online_lyric_rematch_title),
                                summary = stringResource(R.string.online_lyric_rematch_settings_desc),
                                icon = Icons.Filled.Refresh,
                                selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.ONLINE_LYRIC_REMATCH,
                                onClick = {
                                    onOpenOnlineLyricRematch?.invoke()
                                        ?: context.startActivity(Intent(context, com.example.islandlyrics.feature.onlinelyricdebug.OnlineLyricDebugActivity::class.java))
                                }
                            )
                        }
                        item {
                            SettingsActionItem(
                                title = stringResource(R.string.apple_music_settings_title),
                                summary = stringResource(R.string.apple_music_settings_summary),
                                icon = Icons.Filled.Link,
                                selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.APPLE_MUSIC,
                                onClick = {
                                    onNavigateAction?.invoke(SettingsSearchAction.Navigate(SettingsNavigationTarget.APPLE_MUSIC))
                                        ?: context.startActivity(Intent(context, com.example.islandlyrics.feature.applemusic.AppleMusicSettingsActivity::class.java))
                                }
                            )
                        }
                    }
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.settings_filter_online_lyric_info_lines),
                            subtitle = stringResource(R.string.settings_filter_online_lyric_info_lines_desc),
                            checked = filterOnlineLyricInfoLines,
                            modifier = mainSettingModifier("key_filter_online_lyric_info_lines"),
                            onCheckedChange = {
                                filterOnlineLyricInfoLines = it
                                prefs.edit { putBoolean(AppPreferences.Keys.FILTER_ONLINE_LYRIC_INFO_LINES, it) }
                            },
                            icon = Icons.Filled.FilterAlt
                        )
                    }
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.settings_detect_instrumental),
                            subtitle = stringResource(R.string.settings_detect_instrumental_desc),
                            checked = detectInstrumental,
                            modifier = mainSettingModifier("key_detect_instrumental"),
                            onCheckedChange = {
                                detectInstrumental = it
                                prefs.edit { putBoolean(AppPreferences.Keys.DETECT_INSTRUMENTAL, it) }
                            },
                            icon = Icons.Filled.FilterAlt
                        )
                    }
                }
            }

            // ═══ 3. Players ═══ (index 5, 6)
            item { SettingsSectionHeader(text = stringResource(R.string.settings_players_services_header)) }
            item {
                MaterialExpressiveGroup {
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.settings_recommend_media_app),
                            subtitle = stringResource(R.string.settings_recommend_media_app_desc),
                            checked = recommendMediaAppEnabled,
                            modifier = mainSettingModifier("key_recommend_media_app"),
                            onCheckedChange = {
                                recommendMediaAppEnabled = it
                                prefs.edit { putBoolean("recommend_media_app", it) }
                            },
                            icon = Icons.Filled.AutoAwesome
                        )
                    }
                    // Extension of the above: proactive notification when an
                    // unconfigured app is detected playing.
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.settings_new_playing_app_alert),
                            subtitle = stringResource(R.string.settings_new_playing_app_alert_desc),
                            checked = newPlayingAppAlertEnabled,
                            modifier = mainSettingModifier("key_new_playing_app_alert"),
                            onCheckedChange = {
                                newPlayingAppAlertEnabled = it
                                prefs.edit { putBoolean(NewPlayingAppNotifier.PREF_ENABLED, it) }
                                if (it) {
                                    MediaMonitorService.triggerRecheck()
                                } else {
                                    NewPlayingAppNotifier.cancelAll(context)
                                }
                            },
                            icon = Icons.Filled.NotificationsActive
                        )
                    }
                }
            }

            // ═══ 4. Data & Backup ═══ (index 7, 8)
            item { SettingsSectionHeader(text = stringResource(R.string.settings_data_backup_header)) }
            item {
                MaterialExpressiveGroup {
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.title_cache_management),
                            summary = stringResource(R.string.settings_cache_management_desc),
                            icon = Icons.Filled.Storage,
                            selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.CACHE_MANAGEMENT,
                            onClick = {
                                onOpenCacheManagement?.invoke()
                                    ?: context.startActivity(Intent(context, com.example.islandlyrics.feature.cache.CacheManagementActivity::class.java))
                            }
                        )
                    }
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_backup_export),
                            summary = stringResource(R.string.settings_backup_export_desc),
                            icon = Icons.Filled.Upload,
                            onClick = {
                                if (!thirdPartyImporter.importing) showExportSheet = true
                            }
                        )
                    }
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_backup_import),
                            summary = stringResource(R.string.settings_backup_import_desc),
                            icon = Icons.Filled.Download,
                            onClick = {
                                if (!thirdPartyImporter.importing) importSettingsLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                            }
                        )
                    }
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_import_other_apps),
                            summary = stringResource(R.string.settings_import_other_apps_desc),
                            icon = Icons.Filled.Download,
                            onClick = { if (canChooseImportSource) thirdPartyImporter.openSources() }
                        )
                    }
                }
            }

            // ═══ 5. Permissions ═══ (index 9, 10)
            item { SettingsSectionHeader(text = stringResource(R.string.settings_permissions_header)) }
            item {
                MaterialExpressiveGroup {
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.perm_read_notif),
                            subtitle = stringResource(R.string.perm_read_notif_desc),
                            checked = notificationGranted,
                            enabled = true,
                            onClick = {
                                if (notificationGranted) {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                } else {
                                    showPrivacyDialog = true
                                }
                            },
                            onCheckedChange = {},
                            icon = Icons.Filled.Notifications
                        )
                    }
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.perm_post_notif),
                            subtitle = stringResource(R.string.perm_post_notif_desc),
                            checked = postNotificationGranted,
                            enabled = true,
                            onClick = { requestPostNotificationPermission() },
                            onCheckedChange = {},
                            icon = Icons.Filled.NotificationsActive
                        )
                    }
                    if (showPostNotificationSettings && !postNotificationGranted) {
                        item {
                            SettingsActionItem(
                                title = stringResource(R.string.main_status_open_settings),
                                icon = Icons.Filled.Settings,
                                onClick = { openPostNotificationSettings() }
                            )
                        }
                    }
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_general_battery),
                            summary = stringResource(R.string.summary_optimize_battery),
                            icon = Icons.Filled.BatterySaver,
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = "package:${context.packageName}".toUri()
                                }
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                    } catch (_: Exception) {}
                                }
                            }
                        )
                    }
                }
            }

            // ═══ 6. General ═══ (index 11, 12)
            item { SettingsSectionHeader(text = stringResource(R.string.settings_general_header)) }
            item {
                MaterialExpressiveGroup {
                    item {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            SettingsTextItem(
                                title = stringResource(R.string.settings_language),
                                value = currentLangText,
                                modifier = mainSettingModifier("key_language"),
                                onClick = { showLanguageDropdown = true },
                                icon = Icons.Filled.Language
                            )
                            Box(modifier = Modifier.matchParentSize().wrapContentSize(Alignment.CenterEnd)) {
                                MaterialBlurDropdownMenu(
                                    expanded = showLanguageDropdown,
                                    onDismissRequest = { showLanguageDropdown = false }
                                ) {
                                    val languages = listOf(
                                        stringResource(R.string.lang_sys_default) to "",
                                        stringResource(R.string.lang_english) to "en",
                                        stringResource(R.string.lang_chinese) to "zh-CN",
                                        stringResource(R.string.lang_chinese_traditional) to "zh-TW",
                                        stringResource(R.string.lang_japanese) to "ja"
                                    )
                                    languages.forEach { (label, code) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                ThemeHelper.setLanguage(context, code)
                                                (context as? Activity)?.recreate()
                                                showLanguageDropdown = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.settings_hide_recents),
                            subtitle = stringResource(R.string.settings_hide_recents_desc),
                            checked = hideRecentsEnabled,
                            modifier = mainSettingModifier("key_hide_recents"),
                            onCheckedChange = {
                                hideRecentsEnabled = it
                                prefs.edit { putBoolean("hide_recents_enabled", it) }
                            },
                            icon = Icons.Filled.VisibilityOff
                        )
                    }
                    item {
                        SettingsSwitchItem(
                            title = stringResource(R.string.settings_hide_launcher),
                            subtitle = stringResource(R.string.settings_hide_launcher_desc),
                            checked = launcherHidden,
                            modifier = mainSettingModifier("key_hide_launcher"),
                            onCheckedChange = { newValue ->
                                if (newValue) {
                                    showHideLauncherDialog = true
                                } else {
                                    launcherHidden = false
                                    LauncherAliasManager.setAliasEnabled(context, true)
                                }
                            },
                            icon = Icons.Filled.VisibilityOff
                        )
                    }
                }
            }

            // ═══ 7. Help & Feedback ═══ (index 13, 14)
            item { SettingsSectionHeader(text = stringResource(R.string.settings_help_about_header)) }
            item {
                MaterialExpressiveGroup {
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.faq_title),
                            summary = stringResource(R.string.summary_faq),
                            icon = Icons.AutoMirrored.Filled.Help,
                            selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.FAQ,
                            onClick = {
                                onOpenFaq?.invoke()
                                    ?: context.startActivity(Intent(context, FAQActivity::class.java))
                            }
                        )
                    }
                    if (!offlineModeEnabled) {
                        item {
                            SettingsActionItem(
                                title = stringResource(R.string.settings_community_header),
                                icon = Icons.Filled.Info,
                                selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.COMMUNITY,
                                onClick = {
                                    onOpenCommunity?.invoke()
                                }
                            )
                        }
                    }
                    item {
                        SettingsActionItem(
                            title = stringResource(R.string.settings_about_capsulyric),
                            icon = Icons.Filled.Info,
                            selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.ABOUT,
                            onClick = {
                                onOpenAbout?.invoke()
                                    ?: context.startActivity(Intent(context, AboutActivity::class.java))
                            }
                        )
                    }
                }
            }

            if (devModeEnabled) {
                item { SettingsSectionHeader(text = stringResource(R.string.settings_developer_mode_header)) }
                item {
                    MaterialExpressiveGroup {
                        item {
                            SettingsActionItem(
                                title = stringResource(R.string.title_diagnostics),
                                summary = stringResource(R.string.summary_diagnostics),
                                icon = Icons.Filled.BugReport,
                                selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.DIAGNOSTICS,
                                onClick = onShowDiagnostics
                            )
                        }
                        item {
                            SettingsActionItem(
                                title = stringResource(R.string.title_lab),
                                summary = stringResource(R.string.diag_lab_page_desc),
                                icon = Icons.Filled.Science,
                                selected = isMasterPane && selectedDetailTarget == SettingsNavigationTarget.LAB,
                                onClick = {
                                    onOpenLab?.invoke()
                                        ?: context.startActivity(Intent(context, com.example.islandlyrics.feature.lab.LabActivity::class.java))
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }

        if (showPrivacyDialog) {
            MaterialBlurAlertDialog(
                onDismissRequest = { showPrivacyDialog = false },
                title = { Text(stringResource(R.string.dialog_privacy_title)) },
                text = { Text(stringResource(R.string.dialog_privacy_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        showPrivacyDialog = false
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }) {
                        Text(stringResource(R.string.dialog_btn_understand))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPrivacyDialog = false }) {
                        Text(stringResource(R.string.dialog_btn_cancel))
                    }
                }
            )
        }


        if (showHideLauncherDialog) {
            MaterialBlurAlertDialog(
                onDismissRequest = { showHideLauncherDialog = false },
                title = { Text(stringResource(R.string.dialog_hide_launcher_title)) },
                text = { Text(stringResource(R.string.dialog_hide_launcher_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        showHideLauncherDialog = false
                        launcherHidden = true
                        LauncherAliasManager.setAliasEnabled(context, false)
                        LauncherAliasManager.showAddTileToast(context)
                    }) {
                        Text(stringResource(R.string.dialog_hide_launcher_btn_hide_now))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showHideLauncherDialog = false }) {
                        Text(stringResource(R.string.dialog_hide_launcher_btn_cancel))
                    }
                }
            )
        }

        if (showExportSheet) {
            BackupExportSheet(
                onConfirm = { selected ->
                    val sensitiveItemIds = SettingsBackupManager.selectedSensitiveItemIds(selected)
                    selectedExportCategories = selected - sensitiveItemIds
                    selectedSensitiveExportItems = sensitiveItemIds
                    showExportSheet = false
                    if (sensitiveItemIds.isEmpty()) {
                        exportSettingsLauncher.launch(SettingsBackupManager.buildExportFileName())
                    } else {
                        showSensitiveExportPasswordDialog = true
                    }
                },
                onDismiss = {
                    selectedSensitiveExportItems = emptySet()
                    showExportSheet = false
                }
            )
        }

        // Backup category import preview dialog
        if (showImportPreviewDialog && importPreviewResult != null) {
            val preview = importPreviewResult!!
            val publicCategories = BackupCategories.ALL_CATEGORIES.map { cat ->
                when (cat.id) {
                    "parser_rules" -> {
                        val parserJson = preview.parserRulesJson
                        cat.copy(subGroups = BackupCategories.parserAppSubGroupsFromJson(parserJson, preview.hasParserTemplate))
                    }
                    else -> cat
                }
            }
            val categories = publicCategories + listOfNotNull(
                SettingsBackupManager.sensitiveImportCategory(preview),
                SettingsBackupManager.listeningImportCategory(preview),
            )
            BackupCategoryDialog(
                titleRes = R.string.backup_dialog_import_title,
                categories = categories,
                categoryKeyCounts = preview.categoryCounts,
                initialSelected = selectedImportCategories,
                listeningMode = listeningImportMode,
                onListeningModeChange = { listeningImportMode = it },
                onConfirm = { selected ->
                    val sensitiveItemIds = SettingsBackupManager.selectedSensitiveItemIds(selected)
                    val selectedLeafIds = selected - sensitiveItemIds
                    selectedImportCategories = selected
                    showImportPreviewDialog = false
                    val uri = pendingImportUri ?: return@BackupCategoryDialog
                    if (sensitiveItemIds.isEmpty()) {
                        selectedSensitiveImportItems = emptySet()
                        importBackup(uri, preview, selectedLeafIds, emptySet())
                    } else {
                        selectedSensitiveImportItems = sensitiveItemIds
                        showSensitiveImportPasswordDialog = true
                    }
                },
                onDismiss = {
                    showImportPreviewDialog = false
                    pendingImportUri = null
                    importPreviewResult = null
                    selectedSensitiveImportItems = emptySet()
                }
            )
        }

        if (showSensitiveExportPasswordDialog) {
            SensitiveBackupPasswordDialog(
                title = stringResource(R.string.backup_sensitive_password_export_title),
                description = stringResource(R.string.backup_sensitive_password_export_description),
                requireConfirmation = true,
                onSubmit = { password ->
                    pendingSensitiveExportPassword?.fill('\u0000')
                    pendingSensitiveExportPassword = password.toCharArray()
                    null
                },
                onSuccess = {
                    showSensitiveExportPasswordDialog = false
                    exportSettingsLauncher.launch(SettingsBackupManager.buildExportFileName())
                },
                onDismiss = {
                    pendingSensitiveExportPassword?.fill('\u0000')
                    pendingSensitiveExportPassword = null
                    selectedSensitiveExportItems = emptySet()
                    showSensitiveExportPasswordDialog = false
                }
            )
        }

        if (showSensitiveImportPasswordDialog) {
            SensitiveBackupPasswordDialog(
                title = stringResource(R.string.backup_sensitive_password_import_title),
                description = stringResource(R.string.backup_sensitive_password_import_description),
                requireConfirmation = false,
                onSubmit = { password ->
                    if (pendingImportUri == null || importPreviewResult == null) {
                        sensitivePasswordInvalidText
                    } else {
                        pendingSensitiveImportPassword?.fill('\u0000')
                        pendingSensitiveImportPassword = password.toCharArray()
                        null
                    }
                },
                onSuccess = {
                    showSensitiveImportPasswordDialog = false
                    val uri = pendingImportUri
                    val preview = importPreviewResult
                    val password = pendingSensitiveImportPassword
                    pendingSensitiveImportPassword = null
                    if (uri != null && preview != null && password != null) {
                        val sensitiveItemIds = selectedSensitiveImportItems
                        importBackup(
                            uri,
                            preview,
                            selectedImportCategories - sensitiveItemIds,
                            sensitiveItemIds,
                            password
                        )
                    } else {
                        password?.fill('\u0000')
                        showImportPreviewDialog = true
                    }
                },
                onDismiss = {
                    pendingSensitiveImportPassword?.fill('\u0000')
                    pendingSensitiveImportPassword = null
                    showSensitiveImportPasswordDialog = false
                    showImportPreviewDialog = true
                }
            )
        }

        // Parser import mode chooser dialog
        if (showParserImportModeDialog) {
            MaterialBlurAlertDialog(
                onDismissRequest = {
                    showParserImportModeDialog = false
                    clearPendingModeImport()
                },
                title = { Text(stringResource(R.string.backup_parser_mode_title)) },
                text = {
                    Text(
                        stringResource(R.string.backup_parser_mode_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                dismissButton = {
                    TextButton(onClick = {
                        resumePendingModeImport(SettingsBackupManager.ParserImportMode.Merge)
                    }) { Text(stringResource(R.string.backup_parser_mode_merge)) }
                },
                confirmButton = {
                    TextButton(onClick = {
                        resumePendingModeImport(SettingsBackupManager.ParserImportMode.Replace)
                    }) { Text(stringResource(R.string.backup_parser_mode_replace)) }
                }
            )
        }

        // Parser conflict resolution dialog
        if (showParserConflictDialog && parserConflicts.isNotEmpty()) {
            MaterialBlurAlertDialog(
                onDismissRequest = {
                    showParserConflictDialog = false
                    pendingConflictRules = null
                },
                title = { Text(stringResource(R.string.backup_conflict_title)) },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.backup_conflict_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        for (conflict in parserConflicts) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        conflictKeepExisting = if (conflict.packageName in conflictKeepExisting) {
                                            conflictKeepExisting - conflict.packageName
                                        } else {
                                            conflictKeepExisting + conflict.packageName
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = conflict.packageName in conflictKeepExisting,
                                    onCheckedChange = { checked ->
                                        conflictKeepExisting = if (checked) {
                                            conflictKeepExisting + conflict.packageName
                                        } else {
                                            conflictKeepExisting - conflict.packageName
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(conflict.displayName, style = MaterialTheme.typography.bodyMedium)
                                    Text(conflict.packageName, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showParserConflictDialog = false
                        val parserJson = pendingConflictRules ?: return@TextButton
                        coroutineScope.launch {
                            val allConflictPkgs = parserConflicts.map { it.packageName }.toSet()
                            val packagesToKeep = allConflictPkgs - conflictKeepExisting
                            SettingsBackupManager.resolveParserConflicts(context, parserJson, packagesToKeep)
                            snackbarHostState.showSnackbar(
                                String.format(Locale.getDefault(), backupImportSuccessFormat,
                                    pendingConflictSelections.size))
                            pendingConflictRules = null
                            pendingConflictSelections = emptySet()
                        }
                    }) { Text(stringResource(R.string.backup_conflict_apply)) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showParserConflictDialog = false
                        pendingConflictRules = null
                    }) { Text(stringResource(R.string.backup_dialog_cancel)) }
                }
            )
        }

        ThirdPartyImportDialogs(thirdPartyImporter)
        backupImportCoordinator.status?.let { status ->
            BackupImportProgressDialog(status = status)
        }
    }
}

@Composable
private fun BackupImportProgressDialog(
    status: BackupImportStatus,
) {
    val stages = status.visibleStages()
    val currentIndex = stages.indexOf(status.progress.stage).let { if (it >= 0) it else 0 }

    MaterialBlurAlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        title = {
            Text(
                stringResource(
                    if (status.operation == BackupImportOperation.PREVIEW) {
                        R.string.backup_progress_preview_title
                    } else {
                        R.string.backup_progress_import_title
                    }
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(16.dp))
                stages.forEachIndexed { index, stage ->
                    val completed = index < currentIndex
                    val current = index == currentIndex
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.width(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            when {
                                completed -> Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                current -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                else -> Box(
                                    modifier = Modifier
                                        .padding(top = 5.dp)
                                        .size(8.dp)
                                        .background(
                                            MaterialTheme.colorScheme.outlineVariant,
                                            CircleShape,
                                        )
                                )
                            }
                            if (index < stages.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(24.dp)
                                        .background(
                                            if (completed) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = backupProgressStageLabel(stage),
                            style = if (current) {
                                MaterialTheme.typography.bodyMedium
                            } else {
                                MaterialTheme.typography.bodySmall
                            },
                            color = if (current) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(top = 1.dp),
                        )
                    }
                    if (index < stages.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun backupProgressStageLabel(stage: SettingsBackupManager.ImportStage): String {
    return stringResource(
        when (stage) {
            SettingsBackupManager.ImportStage.READING_BACKUP -> R.string.backup_progress_reading
            SettingsBackupManager.ImportStage.VERIFYING_SENSITIVE_DATA -> R.string.backup_progress_verifying
            SettingsBackupManager.ImportStage.EXTRACTING_ARCHIVE -> R.string.backup_progress_extracting
            SettingsBackupManager.ImportStage.VERIFYING_LISTENING_DATABASES -> R.string.backup_progress_listening_validate
            SettingsBackupManager.ImportStage.MIGRATING_LISTENING_DATABASES -> R.string.backup_progress_listening_migrate
            SettingsBackupManager.ImportStage.RESTORING_LISTENING_HISTORY -> R.string.backup_progress_listening_history
            SettingsBackupManager.ImportStage.RESTORING_LISTENING_COVERS -> R.string.backup_progress_listening_covers
            SettingsBackupManager.ImportStage.IMPORTING_SETTINGS -> R.string.backup_progress_settings
            SettingsBackupManager.ImportStage.IMPORTING_PARSER_RULES -> R.string.backup_progress_parser_rules
            SettingsBackupManager.ImportStage.IMPORTING_LYRIC_CACHE -> R.string.backup_progress_lyric_cache
            SettingsBackupManager.ImportStage.RESTORING_SENSITIVE_DATA -> R.string.backup_progress_sensitive
        }
    )
}

@Composable
fun FeedbackSelectionDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    MaterialBlurAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_feedback_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val browserIntent = Intent(Intent.ACTION_VIEW, "https://github.com/FrancoGiudans/Capsulyric/issues/new?template=bug_report.yml".toUri())
                            context.startActivity(browserIntent)
                            onDismiss()
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dialog_feedback_github),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.dialog_feedback_github_desc),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val browserIntent = Intent(Intent.ACTION_VIEW, "https://gitee.com/franklinsmithson/Capsulyric/issues/new?template=bug_report.yml".toUri())
                            context.startActivity(browserIntent)
                            onDismiss()
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dialog_feedback_gitee),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.dialog_feedback_gitee_desc),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val browserIntent = Intent(Intent.ACTION_VIEW, "https://f.wps.cn/g/qACKW9I3/".toUri())
                            context.startActivity(browserIntent)
                            onDismiss()
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dialog_feedback_wps),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.dialog_feedback_wps_desc),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val browserIntent = Intent(Intent.ACTION_VIEW, "https://v.wjx.cn/vm/rGK24xY.aspx".toUri())
                            context.startActivity(browserIntent)
                            onDismiss()
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dialog_feedback_wjx),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.dialog_feedback_wjx_desc),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
@Composable
fun NotificationClickDialog(
    currentStyle: String,
    onStyleSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val styles = listOf(
        "default" to stringResource(R.string.settings_click_action_default) to stringResource(R.string.settings_click_action_default_desc),
        "media_controls" to stringResource(R.string.settings_click_action_media) to stringResource(R.string.settings_click_action_media_desc),
        "open_playing_app" to stringResource(R.string.settings_click_action_open_playing_app) to stringResource(R.string.settings_click_action_open_playing_app_desc)
    )

    MaterialBlurAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_click_action_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                styles.forEach { (styleInfo, desc) ->
                    val (styleId, name) = styleInfo
                    val isSelected = currentStyle == styleId

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onStyleSelected(styleId) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onStyleSelected(styleId) }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = desc,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        }
    )
}
@Composable
fun DismissDelaySelectionDialog(
    currentDelay: Long,
    onDelaySelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(
        0L to R.string.dismiss_delay_immediate,
        1000L to R.string.dismiss_delay_1s,
        3000L to R.string.dismiss_delay_3s,
        5000L to R.string.dismiss_delay_5s
    )

    MaterialBlurAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_dismiss_delay_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                options.forEach { (delay, labelRes) ->
                    val isSelected = currentDelay == delay
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDelaySelected(delay) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onDelaySelected(delay) }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(labelRes),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
@Composable
fun LanguageSelectionDialog(onDismiss: () -> Unit) {
    val languages = listOf(
        stringResource(R.string.lang_sys_default) to "",
        stringResource(R.string.lang_english) to "en",
        stringResource(R.string.lang_chinese) to "zh-CN",
        stringResource(R.string.lang_chinese_traditional) to "zh-TW",
        stringResource(R.string.lang_japanese) to "ja"
    )
    val context = LocalContext.current
    
    MaterialBlurAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language)) },
        text = {
            Column {
                languages.forEach { (label, code) ->
                    TextButton(
                        onClick = {
                            ThemeHelper.setLanguage(context, code)
                            (context as? Activity)?.recreate()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        Text(
                            text = label, 
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Start
                        )
                    }
                }
            }
        },
        confirmButton = {
             TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
@Composable
fun IconStyleSelectionDialog(
    currentStyle: String,
    isHyperOs: Boolean,
    onStyleSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val styles = buildList {
        add(Triple("classic", R.string.icon_style_classic, R.string.icon_style_classic_desc))
        if (isHyperOs) add(Triple("advanced", R.string.icon_style_advanced, R.string.icon_style_advanced_desc))
        add(Triple("album_art", R.string.icon_style_album_art, R.string.icon_style_album_art_desc))
    }
    
    MaterialBlurAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_icon_style_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                styles.forEach { (styleId, nameId, descId) ->
                    val isSelected = currentStyle == styleId
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onStyleSelected(styleId) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onStyleSelected(styleId) }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(nameId),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(descId),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        }
    )
}

@Composable
fun NotificationActionsDialog(
    currentStyle: String,
    isHyperOsSupported: Boolean,
    onStyleSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val allStyles = listOf(
        "disabled" to R.string.settings_action_style_off to R.string.settings_action_style_off_desc,
        "media_controls" to R.string.settings_action_style_media to R.string.settings_action_style_media_desc,
        "miplay" to R.string.settings_action_style_miplay to R.string.settings_action_style_miplay_desc
    )
    
    val styles = allStyles.filter { 
        val (styleInfo, _) = it
        val (styleId, _) = styleInfo
        if (styleId == "miplay") isHyperOsSupported else true
    }

    MaterialBlurAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_notification_actions)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                styles.forEach { (styleInfo, descId) ->
                    val (styleId, nameId) = styleInfo
                    val isSelected = currentStyle == styleId

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onStyleSelected(styleId) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onStyleSelected(styleId) }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(nameId),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(descId),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        }
    )
}


@Composable
fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@Composable
fun SettingsCardDivider() {
    MaterialHorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
fun SettingsSectionHeader(text: String, marginTop: androidx.compose.ui.unit.Dp = 8.dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, top = marginTop, bottom = 8.dp)
    )
}

@Composable
fun SettingsSwitchItem(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    ListItem(
        modifier = Modifier
            .then(modifier)
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick?.invoke() ?: onCheckedChange(!checked) },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent
        ),
        leadingContent = icon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        content = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        trailingContent = {
            MaterialExpressiveSwitch(
                checked = checked,
                onCheckedChange = {
                    if (onClick != null) {
                        onClick()
                    } else {
                        onCheckedChange(it)
                    }
                },
                enabled = enabled
            )
        }
    )
}

@Composable
fun SettingsActionItem(
    title: String,
    icon: ImageVector,
    summary: String? = null,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier.background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent
        ),
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        content = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        supportingContent = summary?.let {
            {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
fun CommunityActionItem(
    title: String,
    item: CommunityFeedItem,
    fallbackSummary: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val summaryLines = buildList {
        add(item.title)
        item.summary.takeIf { it.isNotBlank() }?.let { add(it) }
    }

    SettingsActionItem(
        title = title,
        icon = icon,
        summary = summaryLines.joinToString("\n").ifBlank { fallbackSummary },
        onClick = onClick
    )
}

@Composable
fun CommunityDetailsDialog(
    state: CommunityDialogState,
    onDismiss: () -> Unit,
    onAction: (CommunityFeedAction) -> Unit
) {
    val markdown = buildCommunityMarkdown(state.item)
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val actions = state.item.actions

    MaterialBlurAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = state.sectionTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = state.item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                CommunityMarkdownBody(
                    markdown = markdown,
                    textColor = textColor,
                    modifier = Modifier.fillMaxWidth()
                )
                if (actions.size > 1) {
                    Spacer(modifier = Modifier.height(16.dp))
                    actions.forEach { action ->
                        val actionText = action.text.ifBlank { stringResource(R.string.community_dialog_open) }
                        TextButton(
                            onClick = { onAction(action) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = actionText,
                                color = if (action.style == CommunityFeedActionStyle.PRIMARY) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (actions.size == 1) {
                val action = actions.first()
                TextButton(onClick = { onAction(action) }) {
                    Text(action.text.ifBlank { stringResource(R.string.community_dialog_open) })
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.community_dialog_close))
            }
        }
    )
}



@Composable
fun SettingsTextItem(
    title: String,
    subtitle: String? = null,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    ListItem(
        modifier = Modifier
            .then(modifier)
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent
        ),
        leadingContent = icon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        content = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        trailingContent = {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Composable
private fun SensitiveBackupPasswordDialog(
    title: String,
    description: String,
    requireConfirmation: Boolean,
    onSubmit: suspend (String) -> String?,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val requiredText = stringResource(R.string.backup_sensitive_password_required)
    val mismatchText = stringResource(R.string.backup_sensitive_password_mismatch)
    val submitFailedText = stringResource(R.string.backup_sensitive_password_invalid)
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    MaterialBlurAlertDialog(
        onDismissRequest = {
            if (!submitting) onDismiss()
        },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedSecureTextField(
                    state = rememberBoundTextFieldState(password) {
                        password = it
                        error = null
                    },
                    textObfuscationMode = TextObfuscationMode.Hidden,
                    label = { Text(stringResource(R.string.backup_sensitive_password)) },
                    isError = error != null,
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth()
                )
                if (requireConfirmation) {
                    OutlinedSecureTextField(
                        state = rememberBoundTextFieldState(confirmation) {
                            confirmation = it
                            error = null
                        },
                        textObfuscationMode = TextObfuscationMode.Hidden,
                        label = { Text(stringResource(R.string.backup_sensitive_password_confirm)) },
                        isError = error != null,
                        enabled = !submitting,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                onClick = {
                    when {
                        password.isBlank() -> error = requiredText
                        requireConfirmation && password != confirmation -> error = mismatchText
                        else -> {
                            submitting = true
                            coroutineScope.launch {
                                val submitError = try {
                                    onSubmit(password)
                                } catch (_: Exception) {
                                    submitFailedText
                                }
                                submitting = false
                                if (submitError == null) {
                                    password = ""
                                    confirmation = ""
                                    error = null
                                    onSuccess()
                                } else {
                                    error = submitError
                                }
                            }
                        }
                    }
                }
            ) {
                Text(stringResource(R.string.backup_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = { if (!submitting) onDismiss() }) {
                Text(stringResource(R.string.backup_dialog_cancel))
            }
        }
    )
}

