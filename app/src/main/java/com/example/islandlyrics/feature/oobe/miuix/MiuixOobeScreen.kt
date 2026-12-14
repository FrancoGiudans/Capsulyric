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

package com.example.islandlyrics.feature.oobe.miuix

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.islandlyrics.R
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.SettingsBackupManager
import com.example.islandlyrics.core.settings.SettingsBackupManager.PreviewResult
import com.example.islandlyrics.core.theme.ThemeHelper
import com.example.islandlyrics.feature.oobe.OobePlayerCandidate
import com.example.islandlyrics.feature.oobe.OobePlayerDraftConfig
import com.example.islandlyrics.feature.oobe.OobeStep
import com.example.islandlyrics.feature.oobe.buildInitialPlayerDraft
import com.example.islandlyrics.feature.oobe.buildRulesFromWizard
import com.example.islandlyrics.feature.oobe.checkNotificationListenerPermission
import com.example.islandlyrics.feature.oobe.checkPostNotificationPermission
import com.example.islandlyrics.feature.oobe.loadSelfAppIconBitmap
import com.example.islandlyrics.feature.oobe.nextOobeStep
import com.example.islandlyrics.feature.oobe.previousOobeStep
import com.example.islandlyrics.feature.oobe.scanMusicPlayers
import com.example.islandlyrics.feature.settings.BackupImportCoordinator
import com.example.islandlyrics.feature.settings.listeningMessages
import com.example.islandlyrics.feature.settings.messageRes
import com.example.islandlyrics.feature.settings.miuix.MiuixBackupCategoryDialog
import com.example.islandlyrics.feature.settings.miuix.MiuixBackupImportProgressDialog
import com.example.islandlyrics.feature.settings.miuix.MiuixSensitiveBackupPasswordDialog
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.runtime.service.MediaMonitorService
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

@Composable
fun MiuixOobeScreen(
    onFinish: () -> Unit,
    onImportAndFinish: (String) -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val backupImportCoordinator = remember(context) { BackupImportCoordinator(context) }

    val backupImportSuccessFormat = stringResource(R.string.settings_backup_import_success)
    val backupImportSuccessWithCacheFormat = stringResource(R.string.settings_backup_import_success_with_cache)
    val backupImportSuccessWithSensitiveFormat = stringResource(R.string.settings_backup_import_success_with_sensitive)
    val backupImportFailedText = stringResource(R.string.settings_backup_import_failed)
    val sensitivePasswordInvalidText = stringResource(R.string.backup_sensitive_password_invalid)
    val restoreNeedPermissionsToast = stringResource(R.string.oobe_restore_need_permissions_toast)

    var currentStepOrdinal by rememberSaveable { mutableIntStateOf(OobeStep.WELCOME.ordinal) }
    var privacyNoticeViewed by rememberSaveable { mutableStateOf(false) }
    var restoredFromBackup by rememberSaveable { mutableStateOf(false) }
    var pendingImportSnackbar by rememberSaveable { mutableStateOf<String?>(null) }
    val currentStep = OobeStep.fromOrdinal(currentStepOrdinal)

    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportPreview by remember { mutableStateOf<PreviewResult?>(null) }
    var listeningImportMode by remember { mutableStateOf(SettingsBackupManager.ListeningImportMode.Merge) }
    var selectedImportCategories by remember { mutableStateOf(emptySet<String>()) }
    var selectedSensitiveImportItems by remember { mutableStateOf(emptySet<String>()) }
    var showImportCategoryDialog by remember { mutableStateOf(false) }
    var pendingSensitiveImportPassword by remember { mutableStateOf<CharArray?>(null) }
    var showSensitiveImportPasswordDialog by remember { mutableStateOf(false) }

    val appIcon = remember { loadSelfAppIconBitmap(context) }
    var listenerGranted by remember { mutableStateOf(checkNotificationListenerPermission(context)) }
    var postGranted by remember { mutableStateOf(checkPostNotificationPermission(context)) }

    var offlineModeEnabled by remember { mutableStateOf(OfflineModeManager.isEnabled(context)) }
    var playerCandidates by remember { mutableStateOf<List<OobePlayerCandidate>>(emptyList()) }
    var isLoadingPlayers by remember { mutableStateOf(true) }
    var playerDraft by remember { mutableStateOf(OobePlayerDraftConfig()) }

    fun reloadPlayerState() {
        coroutineScope.launch {
            isLoadingPlayers = true
            val offline = OfflineModeManager.isEnabled(context)
            val existingRules = withContext(Dispatchers.IO) {
                ParserRuleHelper.loadRules(context)
            }
            val scanned = withContext(Dispatchers.IO) {
                scanMusicPlayers(context, existingRules)
            }
            offlineModeEnabled = offline
            playerCandidates = scanned
            playerDraft = buildInitialPlayerDraft(
                candidates = scanned,
                existingRules = existingRules,
                offlineModeEnabled = offline,
            )
            isLoadingPlayers = false
        }
    }

    LaunchedEffect(Unit) {
        reloadPlayerState()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                listenerGranted = checkNotificationListenerPermission(context)
                postGranted = checkPostNotificationPermission(context)
                offlineModeEnabled = OfflineModeManager.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun navigateTo(step: OobeStep) {
        currentStepOrdinal = step.ordinal
    }

    fun navigateBack() {
        previousOobeStep(currentStep, restoredFromBackup)?.let(::navigateTo)
    }

    fun savePlayerConfiguration() {
        val updatedRules = buildRulesFromWizard(
            existingRules = ParserRuleHelper.loadRules(context),
            candidates = playerCandidates,
            draft = playerDraft,
            offlineModeEnabled = offlineModeEnabled,
        )
        ParserRuleHelper.saveRules(context, updatedRules)
        MediaMonitorService.triggerRecheck()
    }

    fun completeOobeFlow() {
        val importedMsg = pendingImportSnackbar
        if (restoredFromBackup && !importedMsg.isNullOrBlank()) {
            onImportAndFinish(importedMsg)
        } else {
            onFinish()
        }
    }

    fun importOobeBackup(
        uri: Uri,
        preview: PreviewResult,
        selectedLeafIds: Set<String>,
        selectedSensitiveItemIds: Set<String> = emptySet(),
        sensitivePassword: CharArray? = null,
    ) {
        if (backupImportCoordinator.isBusy) {
            sensitivePassword?.fill('\u0000')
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
                    parserImportMode = SettingsBackupManager.ParserImportMode.Initialize,
                    listeningImportMode = listeningImportMode,
                )
            } finally {
                if (!preview.isZip) sensitivePassword?.fill('\u0000')
            }
            if (result.success) {
                val message = when {
                    result.sensitiveItemCount > 0 -> String.format(
                        Locale.getDefault(),
                        backupImportSuccessWithSensitiveFormat,
                        result.importedCount,
                        result.lyricCacheCount,
                        result.sensitiveItemCount
                    )
                    result.lyricCacheCount > 0 -> String.format(
                        Locale.getDefault(),
                        backupImportSuccessWithCacheFormat,
                        result.importedCount,
                        result.lyricCacheCount
                    )
                    else -> String.format(
                        Locale.getDefault(),
                        backupImportSuccessFormat,
                        result.importedCount
                    )
                }
                val listeningMessages = result.listeningMessages(context)
                val detail = (listOfNotNull(
                    message.takeIf {
                        result.importedCount > 0 ||
                            result.sensitiveItemCount > 0 ||
                            result.lyricCacheCount > 0 ||
                            listeningMessages.isEmpty()
                    }
                ) + listeningMessages).joinToString("\n")

                val prefs = AppPreferences.of(context)
                val langCode = prefs.getString(AppPreferences.Keys.LANGUAGE_CODE, "") ?: ""
                val hasListener = checkNotificationListenerPermission(context)
                val hasPost = checkPostNotificationPermission(context)
                listenerGranted = hasListener
                postGranted = hasPost
                reloadPlayerState()

                if (hasListener && hasPost) {
                    if (langCode.isNotEmpty()) {
                        ThemeHelper.setLanguage(context, langCode)
                    }
                    onImportAndFinish(detail)
                } else {
                    restoredFromBackup = true
                    pendingImportSnackbar = detail
                    currentStepOrdinal = OobeStep.PERMISSIONS.ordinal
                    Toast.makeText(context, restoreNeedPermissionsToast, Toast.LENGTH_SHORT).show()
                    if (langCode.isNotEmpty()) {
                        ThemeHelper.setLanguage(context, langCode)
                    }
                }
            } else {
                if (selectedSensitiveItemIds.isNotEmpty() && result.listeningErrors.isEmpty()) {
                    showSensitiveImportPasswordDialog = true
                }
                Toast.makeText(
                    context,
                    if (result.listeningErrors.isNotEmpty()) {
                        result.listeningMessages(context).joinToString("\n")
                    } else if (selectedSensitiveItemIds.isNotEmpty()) {
                        sensitivePasswordInvalidText
                    } else {
                        backupImportFailedText
                    },
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || backupImportCoordinator.isBusy) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val preview = backupImportCoordinator.preview(uri)
            if (!preview.success) {
                Toast.makeText(
                    context,
                    preview.listeningError?.let { context.getString(it.messageRes()) } ?: backupImportFailedText,
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                pendingImportUri = uri
                pendingImportPreview = preview
                listeningImportMode = SettingsBackupManager.ListeningImportMode.Merge
                val parserJson = preview.parserRulesJson
                val dynamicCategories = BackupCategories.ALL_CATEGORIES.map { category ->
                    if (category.id == "parser_rules") {
                        category.copy(
                            subGroups = BackupCategories.parserAppSubGroupsFromJson(parserJson, preview.hasParserTemplate)
                        )
                    } else {
                        category
                    }
                }
                selectedImportCategories = preview.categoryCounts.keys.flatMap { categoryId ->
                    val category = dynamicCategories.find { it.id == categoryId }
                    if (category != null && category.subGroups.isNotEmpty()) {
                        category.subGroups.map { it.id }
                    } else {
                        listOf(categoryId)
                    }
                }.toSet().let { selected ->
                    if (preview.lyricCacheEntryCount != 0) selected + "lyric_cache" else selected
                }
                selectedSensitiveImportItems = emptySet()
                showImportCategoryDialog = true
            }
        }
    }

    val dialogOpen = showImportCategoryDialog || showSensitiveImportPasswordDialog || backupImportCoordinator.status != null
    MiuixBackHandler(enabled = currentStep != OobeStep.WELCOME && !dialogOpen) {
        navigateBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.background)
    ) {
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                if (targetState.stepNumber > initialState.stepNumber) {
                    (slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Left,
                        animationSpec = tween(420, easing = FastOutSlowInEasing)
                    ) + fadeIn(tween(420, easing = FastOutSlowInEasing)))
                        .togetherWith(
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = tween(420, easing = FastOutSlowInEasing)
                            ) + fadeOut(tween(420, easing = FastOutSlowInEasing))
                        )
                } else {
                    (slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = tween(360, easing = FastOutSlowInEasing)
                    ) + fadeIn(tween(360, easing = FastOutSlowInEasing)))
                        .togetherWith(
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = tween(360, easing = FastOutSlowInEasing)
                            ) + fadeOut(tween(360, easing = FastOutSlowInEasing))
                        )
                }
            },
            label = "oobeWizardStep"
        ) { step ->
            when (step) {
                OobeStep.WELCOME -> OobeWelcomeStep(
                    appIcon = appIcon,
                    privacyNoticeViewed = privacyNoticeViewed,
                    onPrivacyNoticeOpened = { privacyNoticeViewed = true },
                    onStartFresh = {
                        restoredFromBackup = false
                        pendingImportSnackbar = null
                        navigateTo(OobeStep.FEATURES)
                    },
                    onRestoreBackup = {
                        if (!backupImportCoordinator.isBusy) {
                            importSettingsLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                        }
                    },
                    dialogsContent = {
                        backupImportCoordinator.status?.let { status ->
                            MiuixBackupImportProgressDialog(status = status)
                        }
                        val importPublicCategories = BackupCategories.ALL_CATEGORIES.map { category ->
                            if (category.id == "parser_rules") {
                                val parserJson = pendingImportPreview?.parserRulesJson
                                category.copy(
                                    subGroups = BackupCategories.parserAppSubGroupsFromJson(
                                        parserJson,
                                        pendingImportPreview?.hasParserTemplate == true
                                    )
                                )
                            } else {
                                category
                            }
                        }
                        val importCategories = importPublicCategories + listOfNotNull(
                            pendingImportPreview?.let(SettingsBackupManager::sensitiveImportCategory),
                            pendingImportPreview?.let(SettingsBackupManager::listeningImportCategory),
                        )
                        MiuixBackupCategoryDialog(
                            show = showImportCategoryDialog && pendingImportPreview != null,
                            titleRes = R.string.backup_dialog_import_title,
                            categories = importCategories,
                            categoryKeyCounts = pendingImportPreview?.categoryCounts,
                            initialSelected = selectedImportCategories,
                            listeningMode = listeningImportMode,
                            onListeningModeChange = { listeningImportMode = it },
                            onConfirm = { selected ->
                                val sensitiveItemIds = SettingsBackupManager.selectedSensitiveItemIds(selected)
                                selectedImportCategories = selected
                                selectedSensitiveImportItems = sensitiveItemIds
                                showImportCategoryDialog = false
                                val uri = pendingImportUri
                                val preview = pendingImportPreview
                                if (uri == null || preview == null) return@MiuixBackupCategoryDialog
                                if (sensitiveItemIds.isEmpty()) {
                                    pendingImportUri = null
                                    pendingImportPreview = null
                                    selectedImportCategories = emptySet()
                                    selectedSensitiveImportItems = emptySet()
                                    importOobeBackup(uri, preview, selected - sensitiveItemIds)
                                } else {
                                    showSensitiveImportPasswordDialog = true
                                }
                            },
                            onDismiss = {
                                showImportCategoryDialog = false
                                pendingImportUri = null
                                pendingImportPreview = null
                                selectedImportCategories = emptySet()
                                selectedSensitiveImportItems = emptySet()
                            }
                        )
                        if (showSensitiveImportPasswordDialog) {
                            MiuixSensitiveBackupPasswordDialog(
                                title = stringResource(R.string.backup_sensitive_password_import_title),
                                description = stringResource(R.string.backup_sensitive_password_import_description),
                                requireConfirmation = false,
                                onSubmit = { password ->
                                    if (pendingImportUri == null || pendingImportPreview == null) {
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
                                    val preview = pendingImportPreview
                                    val password = pendingSensitiveImportPassword
                                    val selectedSensitiveItems = selectedSensitiveImportItems
                                    val selectedLeafIds = selectedImportCategories - selectedSensitiveItems
                                    pendingSensitiveImportPassword = null
                                    if (uri != null && preview != null && password != null) {
                                        importOobeBackup(
                                            uri,
                                            preview,
                                            selectedLeafIds,
                                            selectedSensitiveItems,
                                            password
                                        )
                                    } else {
                                        password?.fill('\u0000')
                                    }
                                },
                                onDismiss = {
                                    pendingSensitiveImportPassword?.fill('\u0000')
                                    pendingSensitiveImportPassword = null
                                    showSensitiveImportPasswordDialog = false
                                    showImportCategoryDialog = true
                                }
                            )
                        }
                    }
                )

                OobeStep.FEATURES -> OobeFeaturesBentoStep(
                    onBack = { navigateBack() },
                    onNext = {
                        nextOobeStep(OobeStep.FEATURES, restoredFromBackup)?.let(::navigateTo)
                    }
                )

                OobeStep.PERMISSIONS -> OobePermissionsStep(
                    restoredFromBackup = restoredFromBackup,
                    listenerGranted = listenerGranted,
                    postGranted = postGranted,
                    onListenerGrantedChange = { listenerGranted = it },
                    onPostGrantedChange = { postGranted = it },
                    onBack = { navigateBack() },
                    onNext = {
                        nextOobeStep(OobeStep.PERMISSIONS, restoredFromBackup)?.let(::navigateTo)
                    }
                )

                OobeStep.PLAYERS -> OobePlayerWizardStep(
                    candidates = playerCandidates,
                    isLoadingPlayers = isLoadingPlayers,
                    draft = playerDraft,
                    offlineModeEnabled = offlineModeEnabled,
                    onDraftChange = { playerDraft = it },
                    onAddCustomCandidate = { added ->
                        if (playerCandidates.none { it.packageName == added.packageName }) {
                            playerCandidates = playerCandidates + added
                        }
                    },
                    onBack = { navigateBack() },
                    onNext = {
                        savePlayerConfiguration()
                        nextOobeStep(OobeStep.PLAYERS, restoredFromBackup)?.let(::navigateTo)
                    }
                )

                OobeStep.PERSONALIZATION -> OobePersonalizationStep(
                    onBack = { navigateBack() },
                    onSkip = { navigateTo(OobeStep.READY) },
                    onNext = {
                        nextOobeStep(OobeStep.PERSONALIZATION, restoredFromBackup)?.let(::navigateTo)
                    }
                )

                OobeStep.READY -> OobeReadyStep(
                    listenerGranted = listenerGranted,
                    postGranted = postGranted,
                    candidates = playerCandidates,
                    onGoToPermissions = { navigateTo(OobeStep.PERMISSIONS) },
                    onGoToPlayers = { navigateTo(OobeStep.PLAYERS) },
                    onBack = { navigateBack() },
                    onEnterHome = { completeOobeFlow() }
                )
            }
        }
    }
}
