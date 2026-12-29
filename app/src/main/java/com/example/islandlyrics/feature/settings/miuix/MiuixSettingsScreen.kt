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

package com.example.islandlyrics.feature.settings.miuix

import com.example.islandlyrics.ui.miuix.MiuixSecureTextField
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import android.annotation.SuppressLint
import android.app.Activity
import com.example.islandlyrics.R
import com.example.islandlyrics.core.feed.CommunityFeedAction
import com.example.islandlyrics.core.feed.CommunityFeedActionStyle
import com.example.islandlyrics.core.feed.CommunityFeedItem
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.update.UpdateChecker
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
import android.content.Intent
import android.content.Context
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurBackdrop
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurEnabled
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.islandlyrics.ui.rememberBoundTextFieldState
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.preference.ArrowPreference as SuperArrow
import com.example.islandlyrics.ui.miuix.preference.BlurOverlayDropdownPreference as SuperDropdown
import top.yukonga.miuix.kmp.preference.SwitchPreference as SuperSwitch
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import com.example.islandlyrics.feature.update.miuix.MiuixUpdateDialog
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.LauncherAliasManager
import com.example.islandlyrics.core.settings.SettingsBackupManager
import com.example.islandlyrics.core.settings.SettingsBackupManager.ParserConflict
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.SettingsBackupManager.PreviewResult
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.core.settings.search.MainSettingsDialogType
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchEngine
import com.example.islandlyrics.core.settings.search.SettingsSearchHistoryStore
import com.example.islandlyrics.core.settings.search.SettingsUiVariant
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.runtime.service.MediaMonitorService
import com.example.islandlyrics.runtime.playingapp.NewPlayingAppNotifier
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurSnackbar
import com.example.islandlyrics.ui.miuix.search.miuixSettingHighlight
import top.yukonga.miuix.kmp.basic.SnackbarHost as MiuixSnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState as MiuixSnackbarHostState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
@SuppressLint("BatteryLife")
@Suppress("UNUSED_PARAMETER")
internal fun MiuixSettingsScreen(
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
    onOpenLocalLyricDirectories: (() -> Unit) = {},
    onOpenLocalLyricDirectory: ((Uri, String) -> Unit)? = null,
    onOpenOnlineLyricRematch: (() -> Unit)? = null,
    onOpenLastFm: (() -> Unit)? = null,
    onOpenCacheManagement: (() -> Unit)? = null,
    onOpenLab: (() -> Unit)? = null,
    onNavigateAction: ((SettingsSearchAction.Navigate) -> Unit)? = null,
    showBackButton: Boolean = true,
    bottomBar: @Composable () -> Unit = {},
    extraBottomPadding: Dp = 0.dp,
    onBottomBarVisibilityChange: (Boolean) -> Unit = {},
    updateReleaseInfo: UpdateChecker.ReleaseInfo? = null,
    onUpdateDismiss: () -> Unit = {},
    onUpdateIgnore: (String) -> Unit = {},
    isMasterPane: Boolean = false,
    selectedDetailTarget: SettingsNavigationTarget? = null,
) {
    val context = LocalContext.current
    val layoutInfo = LocalAppWindowLayout.current
    val layoutDirection = LocalLayoutDirection.current
    val hasStartRail = LocalAdaptiveHasStartRail.current
    val focusManager = LocalFocusManager.current
    val resources = LocalResources.current
    val prefs = remember { context.getSharedPreferences("IslandLyricsPrefs", Context.MODE_PRIVATE) }
    val offlineModeEnabled = OfflineModeManager.isEnabled(context)
    val snackbarHostState = remember { MiuixSnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val backupImportCoordinator = remember(context) { BackupImportCoordinator(context) }
    val canChooseImportSource = !backupImportCoordinator.isBusy && !thirdPartyImporter.busy
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyListState()
    val mainSettingBringIntoViewRequester = remember { BringIntoViewRequester() }
    var mainSettingHighlightKey by remember { mutableStateOf<String?>(null) }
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
    val listeningProfile = rememberListeningProfileSummary()
    val listeningProfileSubtitle = listeningProfile.resolveSubtitleText()

    // 设置页搜索栏状态
    var settingsSearchQuery by remember { mutableStateOf("") }
    var settingsSearchExpanded by remember { mutableStateOf(false) }
    var searchHistory by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(settingsSearchExpanded) {
        if (settingsSearchExpanded) {
            searchHistory = SettingsSearchHistoryStore.getHistory(context)
            listState.scrollToItem(0)
        }
    }
    val searchResults = remember(settingsSearchQuery, context) {
        if (settingsSearchQuery.isNotBlank()) {
            SettingsSearchEngine.search(context, settingsSearchQuery, SettingsUiVariant.MIUIX)
        } else {
            emptyList()
        }
    }

    @Composable
    fun mainSettingModifier(key: String): Modifier {
        val targetModifier = if (mainSettingHighlightKey == key) {
            Modifier.bringIntoViewRequester(mainSettingBringIntoViewRequester)
        } else {
            Modifier
        }
        return targetModifier.miuixSettingHighlight(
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
            delay(150)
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

    var showParserConflictDialog by remember { mutableStateOf(false) }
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
                snackbarHostState.showSnackbar(message = details)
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
            snackbarHostState.showSnackbar(message = details)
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
                val parserJson = preview.parserRulesJson
                val dynamicCategoriesList = BackupCategories.ALL_CATEGORIES.map { cat ->
                    when (cat.id) {
                        "parser_rules" -> cat.copy(
                            subGroups = BackupCategories.parserAppSubGroupsFromJson(parserJson, preview.hasParserTemplate)
                        )
                        else -> cat
                    }
                }
                selectedImportCategories = preview.categoryCounts.keys.flatMap { catId ->
                    val cat = dynamicCategoriesList.find { it.id == catId }
                    if (cat != null && cat.subGroups.isNotEmpty()) {
                        cat.subGroups.map { it.id }
                    } else {
                        listOf(catId)
                    }
                }.toSet()
                if (preview.lyricCacheEntryCount != 0) {
                    selectedImportCategories = selectedImportCategories + "lyric_cache"
                }
                showImportPreviewDialog = true
            } else {
                snackbarHostState.showSnackbar(message = preview.listeningError?.let { context.getString(it.messageRes()) }
                    ?: backupImportFailedText)
            }
        }
    }

    // State
    val showPrivacyDialog = remember { mutableStateOf(false) }
    val showHideLauncherDialog = remember { mutableStateOf(false) }
    var launcherHidden by remember { mutableStateOf(LauncherAliasManager.isHidden(context)) }

    MiuixBackHandler(enabled = showPrivacyDialog.value) { showPrivacyDialog.value = false }

    fun checkNotificationPermission(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
    fun checkPostNotificationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    var notificationGranted by remember { mutableStateOf(checkNotificationPermission()) }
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

    var newPlayingAppAlertEnabled by remember { mutableStateOf(prefs.getBoolean(NewPlayingAppNotifier.PREF_ENABLED, false)) }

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

    LaunchedEffect(listState) {
        var previousIndex = 0
        var previousOffset = 0
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .map { (index, offset) ->
                val delta = when {
                    index != previousIndex -> (index - previousIndex) * 10_000 + (offset - previousOffset)
                    else -> offset - previousOffset
                }
                previousIndex = index
                previousOffset = offset
                delta
            }
            .distinctUntilChanged()
            .collect { delta ->
                when {
                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 -> onBottomBarVisibilityChange(true)
                    delta > 6 -> onBottomBarVisibilityChange(false)
                    delta < -6 -> onBottomBarVisibilityChange(true)
                }
            }
    }

    val popupShowing = showPrivacyDialog.value ||
            showHideLauncherDialog.value ||
            updateReleaseInfo != null ||
            settingsSearchExpanded

    fun handleSettingsAction(action: SettingsSearchAction) {
        when (action) {
            SettingsSearchAction.RequestPostNotificationPermission -> requestPostNotificationPermission()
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
                        SettingsNavigationTarget.APPLE_MUSIC -> context.startActivity(Intent(context, com.example.islandlyrics.feature.applemusic.AppleMusicSettingsActivity::class.java))
                        SettingsNavigationTarget.FAQ -> onOpenFaq?.invoke() ?: Unit
                        SettingsNavigationTarget.COMMUNITY -> onOpenCommunity?.invoke() ?: Unit
                        SettingsNavigationTarget.ABOUT -> onOpenAbout?.invoke() ?: Unit
                        SettingsNavigationTarget.DIAGNOSTICS -> onShowDiagnostics()
                        SettingsNavigationTarget.LAB -> onOpenLab?.invoke() ?: Unit
                        SettingsNavigationTarget.PARSER_RULES -> context.startActivity(Intent(context, com.example.islandlyrics.feature.parserrule.ParserRuleActivity::class.java))
                    }
                }
            }
            is SettingsSearchAction.TriggerDialog -> {
                when (action.dialog) {
                    MainSettingsDialogType.PRIVACY_NOTIFICATION_LISTENER -> {
                        if (notificationGranted) {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } else {
                            showPrivacyDialog.value = true
                        }
                    }
                    MainSettingsDialogType.HIDE_LAUNCHER -> {
                        if (launcherHidden) {
                            launcherHidden = false
                            LauncherAliasManager.setAliasEnabled(context, true)
                        } else {
                            showHideLauncherDialog.value = true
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
                    // Ignore
                }
            }
        }
    }

    LaunchedEffect(popupShowing) {
        if (popupShowing) {
            onBottomBarVisibilityChange(false)
        } else if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            onBottomBarVisibilityChange(true)
        }
    }

    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                title = stringResource(R.string.title_app_settings),
                largeTitle = stringResource(R.string.title_app_settings),
                scrollBehavior = scrollBehavior,
                navigationIcon = if (showBackButton) {
                    {
                        MiuixTopBarIconButton(onClick = { (context as? Activity)?.finish() }, legacyModifier = Modifier.padding(start = 12.dp)) {
                            MiuixBackIcon(contentDescription = stringResource(R.string.action_back))
                        }
                    }
                } else {
                    {}
                },
                bottomContent = {
                    val backdrop = LocalMiuixBlurBackdrop.current
                    val blurEnabled = LocalMiuixBlurEnabled.current
                    val searchInteractionSource = remember { MutableInteractionSource() }
                    val isSearchFocused by searchInteractionSource.collectIsFocusedAsState()
                    val useFrostedCapsule = !settingsSearchExpanded &&
                        !isSearchFocused &&
                        blurEnabled &&
                        backdrop != null
                    val searchCapsuleColor by animateColorAsState(
                        targetValue = if (useFrostedCapsule) {
                            MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        } else {
                            MiuixTheme.colorScheme.surfaceContainerHigh
                        },
                        animationSpec = tween(durationMillis = 150),
                        label = "MiuixSettingsSearchCapsuleColor",
                    )

                    val searchCutoutInsets = WindowInsets.displayCutout.only(
                        if (hasStartRail) WindowInsetsSides.End else WindowInsetsSides.Horizontal
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (isMasterPane) Modifier else Modifier.windowInsetsPadding(searchCutoutInsets)),
                        contentAlignment = Alignment.Center
                    ) {
                        SearchBar(
                            modifier = Modifier
                                .then(
                                    if (isMasterPane) Modifier.fillMaxWidth()
                                    else Modifier.widthIn(max = layoutInfo.maxReadableWidth).fillMaxWidth()
                                )
                                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                            inputField = {
                                InputField(
                                    query = settingsSearchQuery,
                                    onQueryChange = { settingsSearchQuery = it },
                                    onSearch = { },
                                    expanded = settingsSearchExpanded,
                                    onExpandedChange = { settingsSearchExpanded = it },
                                    label = stringResource(R.string.settings_search),
                                    color = searchCapsuleColor,
                                    interactionSource = searchInteractionSource,
                                )
                            },
                            outsideEndAction = {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clickable(
                                            interactionSource = null,
                                            indication = null,
                                        ) {
                                            settingsSearchExpanded = false
                                            settingsSearchQuery = ""
                                            focusManager.clearFocus()
                                        }
                                        .padding(start = 12.dp, end = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.backup_dialog_cancel),
                                        style = MiuixTheme.textStyles.main,
                                        color = MiuixTheme.colorScheme.primary,
                                    )
                                }
                            },
                            insideMargin = androidx.compose.ui.unit.DpSize(0.dp, 0.dp),
                            expanded = settingsSearchExpanded,
                            onExpandedChange = { settingsSearchExpanded = it }
                        ) { }
                    }
                }
            )
        },
        snackbarHost = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp + extraBottomPadding),
                contentAlignment = Alignment.BottomCenter
            ) {
                MiuixSnackbarHost(
                    state = snackbarHostState,
                    content = { data -> MiuixBlurSnackbar(data = data) }
                )
            }
        },
        bottomBar = bottomBar,
    ) { padding ->
        val singlePaneHorizontalExtra = if (!isMasterPane && layoutInfo.widthDp > layoutInfo.maxReadableWidth) {
            (layoutInfo.widthDp - layoutInfo.maxReadableWidth) / 2
        } else {
            0.dp
        }
        val masterHighlightColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
        val masterRowModifier: (SettingsNavigationTarget) -> Modifier = { target ->
            if (isMasterPane && selectedDetailTarget == target) {
                Modifier.background(masterHighlightColor)
            } else {
                Modifier
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .miuixPageScroll(scrollBehavior),
            contentPadding = if (isMasterPane) {
                PaddingValues(
                    start = padding.calculateStartPadding(layoutDirection),
                    top = padding.calculateTopPadding() + 4.dp,
                    end = 4.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp + extraBottomPadding
                )
            } else {
                padding.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraTop = 4.dp,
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
                                    style = MiuixTheme.textStyles.title4,
                                    color = MiuixTheme.colorScheme.onSurfaceSecondary
                                )
                                Text(
                                    text = stringResource(R.string.settings_search_clear),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.clickable {
                                        SettingsSearchHistoryStore.clearHistory(context)
                                        searchHistory = emptyList()
                                    }
                                )
                            }
                        }
                        item {
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                searchHistory.forEach { historyQuery ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MiuixTheme.colorScheme.surfaceContainer)
                                            .clickable {
                                                settingsSearchQuery = historyQuery
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = historyQuery,
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (searchResults.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_search_no_results),
                                        style = MiuixTheme.textStyles.title3,
                                        color = MiuixTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.settings_search_no_results_desc),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                searchResults.forEach { match ->
                                    val item = match.item
                                    val breadcrumbText = item.breadcrumbResList.joinToString(" > ") { resources.getString(it) }
                                    val titleText = stringResource(item.titleRes)
                                    val summaryText = item.summaryRes?.let { stringResource(it) }
                                    val fullSummary = if (summaryText != null) "$breadcrumbText · $summaryText" else breadcrumbText

                                    SuperArrow(
                                        title = titleText,
                                        summary = fullSummary,
                                        onClick = {
                                            SettingsSearchHistoryStore.addHistory(context, settingsSearchQuery.trim())
                                            searchHistory = SettingsSearchHistoryStore.getHistory(context)
                                            settingsSearchExpanded = false
                                            settingsSearchQuery = ""
                                            focusManager.clearFocus()
                                            handleSettingsAction(item.action)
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
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    val avatarInitial = listeningProfile.avatarInitial
                    val localAvatar = rememberLocalProfileAvatar(listeningProfile.localAvatarRevision)
                    val statusDotColor = when (listeningProfile.tone) {
                        ListeningProfileTone.ACTIVE -> colorResource(R.color.status_active)
                        ListeningProfileTone.WARNING -> MiuixTheme.colorScheme.error
                        ListeningProfileTone.MUTED -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                        ListeningProfileTone.NONE -> null
                    }
                    SuperArrow(
                        title = listeningProfile.accountName ?: stringResource(R.string.lastfm_title),
                        summary = listeningProfileSubtitle,
                        modifier = masterRowModifier(SettingsNavigationTarget.LAST_FM),
                        startAction = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (avatarInitial != null) {
                                            MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        } else {
                                            MiuixTheme.colorScheme.secondaryContainer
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
                                        style = MiuixTheme.textStyles.title4,
                                        color = MiuixTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                } else {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Music1),
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        },
                        endActions = {
                            if (statusDotColor != null) {
                                Badge(
                                    containerColor = statusDotColor,
                                    modifier = Modifier.padding(end = 6.dp),
                                )
                            }
                        },
                        onClick = {
                            onOpenLastFm?.invoke()
                                ?: context.startActivity(Intent(context, LastFmSettingsActivity::class.java))
                        }
                    )
                }
            }

            // ═══ 1. Display & Appearance ═══ (index 1, 2)
            item { SmallTitle(text = stringResource(R.string.settings_display_appearance_header)) }
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    SuperArrow(
                        title = stringResource(R.string.settings_capsule_notification),
                        modifier = masterRowModifier(SettingsNavigationTarget.CAPSULE_NOTIFICATION),
                        onClick = onOpenCapsuleNotification
                    )
                    SuperArrow(
                        title = stringResource(R.string.settings_floating_lyrics),
                        modifier = masterRowModifier(SettingsNavigationTarget.DESKTOP_LYRICS),
                        onClick = {
                            onOpenDesktopLyrics?.invoke()
                                ?: onOpenCustomSettings()
                        }
                    )
                    SuperArrow(
                        title = stringResource(R.string.settings_fullscreen_playback),
                        modifier = masterRowModifier(SettingsNavigationTarget.FULLSCREEN_PLAYBACK),
                        onClick = {
                            onOpenFullscreenPlayback?.invoke()
                                ?: onOpenCustomSettings()
                        }
                    )
                    SuperArrow(
                        title = stringResource(R.string.page_title_personalization),
                        modifier = masterRowModifier(SettingsNavigationTarget.APP_UI),
                        onClick = onOpenCustomSettings
                    )
                }
            }

            // ═══ 2. Lyrics & Sources ═══ (index 3, 4)
            item { SmallTitle(text = stringResource(R.string.settings_lyrics_sources_header)) }
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    SuperArrow(
                        title = stringResource(R.string.settings_local_lyrics_title),
                        summary = stringResource(R.string.settings_local_lyrics_directories),
                        modifier = masterRowModifier(SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES),
                        onClick = onOpenLocalLyricDirectories
                    )
                    if (!offlineModeEnabled) {
                        SuperArrow(
                            title = stringResource(R.string.online_lyric_rematch_title),
                            summary = stringResource(R.string.online_lyric_rematch_settings_desc),
                            modifier = masterRowModifier(SettingsNavigationTarget.ONLINE_LYRIC_REMATCH),
                            onClick = {
                                onOpenOnlineLyricRematch?.invoke()
                                    ?: context.startActivity(Intent(context, com.example.islandlyrics.feature.onlinelyricdebug.OnlineLyricDebugActivity::class.java))
                            }
                        )
                        SuperArrow(
                            title = stringResource(R.string.apple_music_settings_title),
                            summary = stringResource(R.string.apple_music_settings_summary),
                            modifier = masterRowModifier(SettingsNavigationTarget.APPLE_MUSIC),
                            onClick = {
                                handleSettingsAction(SettingsSearchAction.Navigate(SettingsNavigationTarget.APPLE_MUSIC))
                            }
                        )
                    }
                    var filterOnlineLyricInfoLines by remember {
                        mutableStateOf(AppPreferences.isOnlineLyricInfoFilterEnabled(prefs))
                    }
                    SuperSwitch(
                        title = stringResource(R.string.settings_filter_online_lyric_info_lines),
                        summary = stringResource(R.string.settings_filter_online_lyric_info_lines_desc),
                        checked = filterOnlineLyricInfoLines,
                        modifier = mainSettingModifier("key_filter_online_lyric_info_lines"),
                        onCheckedChange = {
                            filterOnlineLyricInfoLines = it
                            prefs.edit { putBoolean(AppPreferences.Keys.FILTER_ONLINE_LYRIC_INFO_LINES, it) }
                        }
                    )
                    var detectInstrumental by remember {
                        mutableStateOf(AppPreferences.isInstrumentalDetectionEnabled(prefs))
                    }
                    SuperSwitch(
                        title = stringResource(R.string.settings_detect_instrumental),
                        summary = stringResource(R.string.settings_detect_instrumental_desc),
                        checked = detectInstrumental,
                        modifier = mainSettingModifier("key_detect_instrumental"),
                        onCheckedChange = {
                            detectInstrumental = it
                            prefs.edit { putBoolean(AppPreferences.Keys.DETECT_INSTRUMENTAL, it) }
                        }
                    )
                }
            }

            // ═══ 3. Players ═══ (index 5, 6)
            item { SmallTitle(text = stringResource(R.string.settings_players_services_header)) }
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    // Recommend Media App
                    var recommendMediaAppEnabled by remember { mutableStateOf(prefs.getBoolean("recommend_media_app", true)) }
                    SuperSwitch(
                        title = stringResource(R.string.settings_recommend_media_app),
                        summary = stringResource(R.string.settings_recommend_media_app_desc),
                        checked = recommendMediaAppEnabled,
                        modifier = mainSettingModifier("key_recommend_media_app"),
                        onCheckedChange = {
                            recommendMediaAppEnabled = it
                            prefs.edit { putBoolean("recommend_media_app", it) }
                        }
                    )

                    // New Playing App Alert — proactive extension of the above
                    SuperSwitch(
                        title = stringResource(R.string.settings_new_playing_app_alert),
                        summary = stringResource(R.string.settings_new_playing_app_alert_desc),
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
                        }
                    )
                }
            }

            // ═══ 4. Data & Backup ═══ (index 7, 8)
            item { SmallTitle(text = stringResource(R.string.settings_data_backup_header)) }
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    SuperArrow(
                        title = stringResource(R.string.title_cache_management),
                        summary = stringResource(R.string.settings_cache_management_desc),
                        modifier = masterRowModifier(SettingsNavigationTarget.CACHE_MANAGEMENT),
                        onClick = {
                            onOpenCacheManagement?.invoke()
                                ?: context.startActivity(Intent(context, com.example.islandlyrics.feature.cache.CacheManagementActivity::class.java))
                        }
                    )
                    SuperArrow(
                        title = stringResource(R.string.settings_backup_export),
                        summary = stringResource(R.string.settings_backup_export_desc),
                        onClick = {
                            if (!thirdPartyImporter.importing) showExportSheet = true
                        }
                    )
                    SuperArrow(
                        title = stringResource(R.string.settings_backup_import),
                        summary = stringResource(R.string.settings_backup_import_desc),
                        onClick = {
                            if (!thirdPartyImporter.importing) importSettingsLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                        }
                    )
                    SuperArrow(
                        title = stringResource(R.string.settings_import_other_apps),
                        summary = stringResource(R.string.settings_import_other_apps_desc),
                        onClick = { if (canChooseImportSource) thirdPartyImporter.openSources() }
                    )
                }
            }

            // ═══ 5. Permissions ═══ (index 9, 10)
            item { SmallTitle(text = stringResource(R.string.settings_permissions_header)) }
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    SuperSwitch(
                        title = stringResource(R.string.perm_read_notif),
                        summary = stringResource(R.string.perm_read_notif_desc),
                        checked = notificationGranted,
                        onCheckedChange = {
                            if (notificationGranted) {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            } else {
                                showPrivacyDialog.value = true
                            }
                        }
                    )
                    SuperSwitch(
                        title = stringResource(R.string.perm_post_notif),
                        summary = stringResource(R.string.perm_post_notif_desc),
                        checked = postNotificationGranted,
                        onCheckedChange = { requestPostNotificationPermission() }
                    )
                    if (showPostNotificationSettings && !postNotificationGranted) {
                        SuperArrow(
                            title = stringResource(R.string.main_status_open_settings),
                            onClick = { openPostNotificationSettings() }
                        )
                    }

                    SuperArrow(
                        title = stringResource(R.string.settings_general_battery),
                        summary = stringResource(R.string.summary_optimize_battery),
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

            // ═══ 6. General ═══ (index 11, 12)
            item { SmallTitle(text = stringResource(R.string.settings_general_header)) }
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    // Language
                    val langOptions = listOf("", "en", "zh-CN", "zh-TW", "ja")
                    val langNames = listOf(
                        stringResource(R.string.lang_sys_default),
                        stringResource(R.string.lang_english),
                        stringResource(R.string.lang_chinese),
                        stringResource(R.string.lang_chinese_traditional),
                        stringResource(R.string.lang_japanese)
                    )
                    val currentLangCode = ThemeHelper.getLanguage(context)
                    val currentLangIndex = langOptions.indexOf(currentLangCode).takeIf { it >= 0 } ?: 0

                    SuperDropdown(
                        title = stringResource(R.string.settings_language),
                        items = langNames,
                        selectedIndex = currentLangIndex,
                        modifier = mainSettingModifier("key_language"),
                        onSelectedIndexChange = { index ->
                            val code = langOptions[index]
                            ThemeHelper.setLanguage(context, code)
                            (context as? Activity)?.recreate()
                        }
                    )

                    // Hide Recents
                    var hideRecentsEnabled by remember { mutableStateOf(prefs.getBoolean("hide_recents_enabled", false)) }
                    SuperSwitch(
                        title = stringResource(R.string.settings_hide_recents),
                        summary = stringResource(R.string.settings_hide_recents_desc),
                        checked = hideRecentsEnabled,
                        modifier = mainSettingModifier("key_hide_recents"),
                        onCheckedChange = {
                            hideRecentsEnabled = it
                            prefs.edit { putBoolean("hide_recents_enabled", it) }
                        }
                    )
                    SuperSwitch(
                        title = stringResource(R.string.settings_hide_launcher),
                        summary = stringResource(R.string.settings_hide_launcher_desc),
                        checked = launcherHidden,
                        modifier = mainSettingModifier("key_hide_launcher"),
                        onCheckedChange = { newValue ->
                            if (newValue) {
                                showHideLauncherDialog.value = true
                            } else {
                                launcherHidden = false
                                LauncherAliasManager.setAliasEnabled(context, true)
                            }
                        }
                    )
                }
            }

            // ═══ 7. Help & Feedback ═══ (index 13, 14)
            item { SmallTitle(text = stringResource(R.string.settings_help_about_header)) }
            item {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    SuperArrow(
                        title = stringResource(R.string.faq_title),
                        summary = stringResource(R.string.summary_faq),
                        modifier = masterRowModifier(SettingsNavigationTarget.FAQ),
                        onClick = {
                            onOpenFaq?.invoke()
                                ?: context.startActivity(Intent(context, FAQActivity::class.java))
                        }
                    )
                    if (!offlineModeEnabled) {
                        SuperArrow(
                            title = stringResource(R.string.settings_community_header),
                            modifier = masterRowModifier(SettingsNavigationTarget.COMMUNITY),
                            onClick = {
                                onOpenCommunity?.invoke()
                            }
                        )
                    }
                    SuperArrow(
                        title = stringResource(R.string.settings_about_capsulyric),
                        modifier = masterRowModifier(SettingsNavigationTarget.ABOUT),
                        onClick = {
                            onOpenAbout?.invoke()
                                ?: context.startActivity(Intent(context, AboutActivity::class.java))
                        }
                    )
                }
            }

            if (devModeEnabled) {
                item { SmallTitle(text = stringResource(R.string.settings_developer_mode_header)) }
                item {
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                        SuperArrow(
                            title = stringResource(R.string.title_diagnostics),
                            summary = stringResource(R.string.summary_diagnostics),
                            modifier = masterRowModifier(SettingsNavigationTarget.DIAGNOSTICS),
                            onClick = onShowDiagnostics
                        )
                        SuperArrow(
                            title = stringResource(R.string.title_lab),
                            summary = stringResource(R.string.diag_lab_page_desc),
                            modifier = masterRowModifier(SettingsNavigationTarget.LAB),
                            onClick = {
                                onOpenLab?.invoke()
                                    ?: context.startActivity(Intent(context, com.example.islandlyrics.feature.lab.LabActivity::class.java))
                            }
                        )
                    }
                }
            }
            }
        }

        // --- Dialogs (must be inside Scaffold content for MiuixPopupHost) ---
        MiuixBlurDialog(
            title = stringResource(R.string.dialog_privacy_title),
            show = showPrivacyDialog.value,
            onDismissRequest = { showPrivacyDialog.value = false }
        ) {
            Text(
                text = stringResource(R.string.dialog_privacy_message),
                color = MiuixTheme.colorScheme.onSurface,
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    text = stringResource(R.string.dialog_btn_cancel),
                    onClick = { showPrivacyDialog.value = false },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                    )
                )
                Spacer(modifier = Modifier.width(12.dp))
                TextButton(
                    text = stringResource(R.string.dialog_btn_understand),
                    onClick = {
                        showPrivacyDialog.value = false
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary()
                )
            }
        }


        // Hide launcher icon confirmation dialog
        MiuixBlurDialog(
            title = stringResource(R.string.dialog_hide_launcher_title),
            show = showHideLauncherDialog.value,
            onDismissRequest = { showHideLauncherDialog.value = false }
        ) {
            Text(
                text = stringResource(R.string.dialog_hide_launcher_message),
                color = MiuixTheme.colorScheme.onSurface,
                style = MiuixTheme.textStyles.body2,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    text = stringResource(R.string.dialog_hide_launcher_btn_cancel),
                    onClick = { showHideLauncherDialog.value = false },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                    )
                )
                Spacer(modifier = Modifier.width(12.dp))
                TextButton(
                    text = stringResource(R.string.dialog_hide_launcher_btn_hide_now),
                    onClick = {
                        showHideLauncherDialog.value = false
                        launcherHidden = true
                        LauncherAliasManager.setAliasEnabled(context, false)
                        LauncherAliasManager.showAddTileToast(context)
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary()
                )
            }
        }
        if (updateReleaseInfo != null) {
            MiuixUpdateDialog(
                show = true,
                releaseInfo = updateReleaseInfo,
                onDismiss = onUpdateDismiss,
                onIgnore = onUpdateIgnore
            )
        }

        MiuixBackupExportSheet(
            show = showExportSheet,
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

        // Backup category import preview dialog
        val importPublicCategories = BackupCategories.ALL_CATEGORIES.map { cat ->
            when (cat.id) {
                "parser_rules" -> {
                    val parserJson = importPreviewResult?.parserRulesJson
                    cat.copy(subGroups = BackupCategories.parserAppSubGroupsFromJson(parserJson, importPreviewResult?.hasParserTemplate == true))
                }
                else -> cat
            }
        }
        val importCategories = importPublicCategories + listOfNotNull(
            importPreviewResult?.let(SettingsBackupManager::sensitiveImportCategory),
            importPreviewResult?.let(SettingsBackupManager::listeningImportCategory),
        )
        MiuixBackupCategoryDialog(
            show = showImportPreviewDialog && importPreviewResult != null,
            titleRes = R.string.backup_dialog_import_title,
            categories = importCategories,
            categoryKeyCounts = importPreviewResult?.categoryCounts,
            initialSelected = selectedImportCategories,
            listeningMode = listeningImportMode,
            onListeningModeChange = { listeningImportMode = it },
            onConfirm = { selected ->
                val sensitiveItemIds = SettingsBackupManager.selectedSensitiveItemIds(selected)
                val selectedLeafIds = selected - sensitiveItemIds
                selectedImportCategories = selected
                showImportPreviewDialog = false
                val uri = pendingImportUri ?: return@MiuixBackupCategoryDialog
                val preview = importPreviewResult ?: return@MiuixBackupCategoryDialog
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

        if (showSensitiveExportPasswordDialog) {
            MiuixSensitiveBackupPasswordDialog(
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
            MiuixSensitiveBackupPasswordDialog(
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

        // Parser import mode chooser dialog (MIUIX)
        if (showParserImportModeDialog) {
            MiuixBlurDialog(
                title = stringResource(R.string.backup_parser_mode_title),
                show = true,
                onDismissRequest = {
                    showParserImportModeDialog = false
                    clearPendingModeImport()
                }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.backup_parser_mode_description),
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            text = stringResource(R.string.backup_dialog_cancel),
                            onClick = {
                                showParserImportModeDialog = false
                                clearPendingModeImport()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            text = stringResource(R.string.backup_parser_mode_merge),
                            onClick = { resumePendingModeImport(SettingsBackupManager.ParserImportMode.Merge) },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            text = stringResource(R.string.backup_parser_mode_replace),
                            onClick = { resumePendingModeImport(SettingsBackupManager.ParserImportMode.Replace) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary()
                        )
                    }
                }
            }
        }

        // Parser conflict dialog (MIUIX)
        if (showParserConflictDialog && parserConflicts.isNotEmpty()) {
            MiuixBlurDialog(
                title = stringResource(R.string.backup_conflict_title),
                show = true,
                onDismissRequest = {
                    showParserConflictDialog = false
                    pendingConflictRules = null
                }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.backup_conflict_description),
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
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
                                state = if (conflict.packageName in conflictKeepExisting)
                                    androidx.compose.ui.state.ToggleableState.On
                                else androidx.compose.ui.state.ToggleableState.Off,
                                onClick = {
                                    conflictKeepExisting = if (conflict.packageName in conflictKeepExisting) {
                                        conflictKeepExisting - conflict.packageName
                                    } else {
                                        conflictKeepExisting + conflict.packageName
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(conflict.displayName, color = MiuixTheme.colorScheme.onSurface,
                                    fontSize = MiuixTheme.textStyles.body2.fontSize)
                                Text(conflict.packageName, color = MiuixTheme.colorScheme.onSurfaceSecondary,
                                    fontSize = MiuixTheme.textStyles.body2.fontSize)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            text = stringResource(R.string.backup_dialog_cancel),
                            onClick = { showParserConflictDialog = false; pendingConflictRules = null },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.onSurfaceVariantActions)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        TextButton(
                            text = stringResource(R.string.backup_conflict_apply),
                            onClick = {
                                showParserConflictDialog = false
                                val parserJson = pendingConflictRules ?: return@TextButton
                                coroutineScope.launch {
                                    val allConflictPkgs = parserConflicts.map { it.packageName }.toSet()
                                    val packagesToKeep = allConflictPkgs - conflictKeepExisting
                                    SettingsBackupManager.resolveParserConflicts(context, parserJson, packagesToKeep)
                                    snackbarHostState.showSnackbar(message =
                                        String.format(Locale.getDefault(), backupImportSuccessFormat, pendingConflictSelections.size))
                                    pendingConflictRules = null
                                    pendingConflictSelections = emptySet()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary()
                        )
                    }
                }
            }
        }

        MiuixThirdPartyImportDialogs(thirdPartyImporter)
        backupImportCoordinator.status?.let { status ->
            MiuixBackupImportProgressDialog(status = status)
        }
    }
}

@Composable
internal fun MiuixBackupImportProgressDialog(
    status: BackupImportStatus,
) {
    val stages = status.visibleStages()
    val currentIndex = stages.indexOf(status.progress.stage).let { if (it >= 0) it else 0 }

    MiuixBlurDialog(
        show = true,
        title = stringResource(
            if (status.operation == BackupImportOperation.PREVIEW) {
                R.string.backup_progress_preview_title
            } else {
                R.string.backup_progress_import_title
            }
        ),
        onDismissRequest = null,
        renderInRootScaffold = false,
    ) {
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
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            current -> CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                size = 18.dp,
                            )
                            else -> Box(
                                modifier = Modifier
                                    .padding(top = 5.dp)
                                    .size(8.dp)
                                    .background(
                                        MiuixTheme.colorScheme.outline,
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
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            MiuixTheme.colorScheme.outline
                                        }
                                    )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = miuixBackupProgressStageLabel(stage),
                        color = if (current) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            MiuixTheme.colorScheme.onSurfaceSecondary
                        },
                        fontSize = if (current) {
                            MiuixTheme.textStyles.body1.fontSize
                        } else {
                            MiuixTheme.textStyles.body2.fontSize
                        },
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
                if (index < stages.lastIndex) {
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}

@Composable
private fun miuixBackupProgressStageLabel(stage: SettingsBackupManager.ImportStage): String {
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
internal fun MiuixSensitiveBackupPasswordDialog(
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

    MiuixBlurDialog(
        title = title,
        show = true,
        onDismissRequest = {
            if (!submitting) onDismiss()
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = description,
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                fontSize = MiuixTheme.textStyles.body2.fontSize
            )
            MiuixSecureTextField(
                state = rememberBoundTextFieldState(password) {
                    password = it
                    error = null
                },
                label = stringResource(R.string.backup_sensitive_password),
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth()
            )
            if (requireConfirmation) {
                MiuixSecureTextField(
                    state = rememberBoundTextFieldState(confirmation) {
                        confirmation = it
                        error = null
                    },
                    label = stringResource(R.string.backup_sensitive_password_confirm),
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            error?.let {
                Text(
                    text = it,
                    color = MiuixTheme.colorScheme.error,
                    fontSize = MiuixTheme.textStyles.body2.fontSize
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    text = stringResource(R.string.backup_dialog_cancel),
                    onClick = {
                        if (!submitting) onDismiss()
                    },
                    enabled = !submitting,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                    )
                )
                Spacer(modifier = Modifier.width(12.dp))
                TextButton(
                    text = stringResource(R.string.backup_dialog_confirm),
                    onClick = {
                        if (!submitting) {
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
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary()
                )
            }
        }
    }
}

@Composable
fun CommunityArrowItem(
    title: String,
    item: CommunityFeedItem,
    fallbackSummary: String,
    onClick: () -> Unit
) {
    val summaryLines = buildList {
        add(item.title)
        item.summary.takeIf { it.isNotBlank() }?.let { add(it) }
    }

    SuperArrow(
        title = title,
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
    val textColor = MiuixTheme.colorScheme.onSurface.toArgb()
    val actions = state.item.actions

    MiuixBlurDialog(
        title = state.sectionTitle,
        show = true,
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = state.item.title,
                    fontSize = MiuixTheme.textStyles.body1.fontSize,
                    color = MiuixTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                CommunityMarkdownBody(
                    markdown = markdown,
                    textColor = textColor,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (actions.size <= 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        text = stringResource(R.string.community_dialog_close),
                        onClick = onDismiss,
                        colors = ButtonDefaults.textButtonColors(
                            textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (actions.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val action = actions.first()
                        TextButton(
                            text = action.text.ifBlank { stringResource(R.string.community_dialog_open) },
                            onClick = { onAction(action) },
                            modifier = Modifier.weight(1f),
                            colors = if (action.style == CommunityFeedActionStyle.PRIMARY) {
                                ButtonDefaults.textButtonColorsPrimary()
                            } else {
                                ButtonDefaults.textButtonColors(
                                    textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        actions.forEach { action ->
                            TextButton(
                                text = action.text.ifBlank { stringResource(R.string.community_dialog_open) },
                                onClick = { onAction(action) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = if (action.style == CommunityFeedActionStyle.PRIMARY) {
                                    ButtonDefaults.textButtonColorsPrimary()
                                } else {
                                    ButtonDefaults.textButtonColors(
                                        textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                                    )
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        text = stringResource(R.string.community_dialog_close),
                        onClick = onDismiss,
                        colors = ButtonDefaults.textButtonColors(
                            textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}



