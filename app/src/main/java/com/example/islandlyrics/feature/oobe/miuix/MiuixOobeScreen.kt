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

package com.example.islandlyrics.feature.oobe.miuix

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.method.LinkMovementMethod
import android.widget.Toast
import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.islandlyrics.ui.adaptive.AdaptiveReadableBox
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.WindowSizeTier
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.islandlyrics.R
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.BackupCategories
import com.example.islandlyrics.core.settings.SettingsBackupManager
import com.example.islandlyrics.core.settings.SettingsBackupManager.PreviewResult
import com.example.islandlyrics.core.theme.ThemeHelper
import com.example.islandlyrics.feature.customsettings.CustomSettingsActivity
import com.example.islandlyrics.feature.faq.FAQActivity
import com.example.islandlyrics.feature.faq.material.FormattedText
import com.example.islandlyrics.feature.parserrule.ParserRuleActivity
import com.example.islandlyrics.feature.settings.SettingsActivity
import com.example.islandlyrics.feature.settings.BackupImportCoordinator
import com.example.islandlyrics.feature.settings.listeningMessages
import com.example.islandlyrics.feature.settings.messageRes
import com.example.islandlyrics.feature.settings.miuix.MiuixBackupCategoryDialog
import com.example.islandlyrics.feature.settings.miuix.MiuixBackupImportProgressDialog
import com.example.islandlyrics.feature.settings.miuix.MiuixSensitiveBackupPasswordDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.effects.MiuixAuroraBackground
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.preference.ArrowPreference as SuperArrow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MiuixOobeScreen(
    onFinish: () -> Unit,
    onImportAndFinish: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val backupImportCoordinator = remember(context) { BackupImportCoordinator(context) }
    val backupImportSuccessFormat = stringResource(R.string.settings_backup_import_success)
    val backupImportSuccessWithCacheFormat = stringResource(R.string.settings_backup_import_success_with_cache)
    val backupImportSuccessWithSensitiveFormat = stringResource(R.string.settings_backup_import_success_with_sensitive)
    val backupImportFailedText = stringResource(R.string.settings_backup_import_failed)
    val sensitivePasswordInvalidText = stringResource(R.string.backup_sensitive_password_invalid)
    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var showRuleGuideDialog by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportPreview by remember { mutableStateOf<PreviewResult?>(null) }
    var listeningImportMode by remember { mutableStateOf(SettingsBackupManager.ListeningImportMode.Merge) }
    var selectedImportCategories by remember { mutableStateOf(emptySet<String>()) }
    var selectedSensitiveImportItems by remember { mutableStateOf(emptySet<String>()) }
    var showImportCategoryDialog by remember { mutableStateOf(false) }
    var pendingSensitiveImportPassword by remember { mutableStateOf<CharArray?>(null) }
    var showSensitiveImportPasswordDialog by remember { mutableStateOf(false) }
    val appIcon = remember { appIconBitmap(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Permission states lifted for cross-step access
    var listenerGranted by remember { mutableStateOf(checkNotificationListener(context)) }
    var postGranted by remember { mutableStateOf(checkPostNotification(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                listenerGranted = checkNotificationListener(context)
                postGranted = checkPostNotification(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val guides = listOf(
        AppGuide(
            name = stringResource(R.string.oobe_tab_qq),
            guide = stringResource(R.string.oobe_guide_qq)
        ),
        AppGuide(
            name = stringResource(R.string.oobe_tab_netease),
            guide = stringResource(R.string.oobe_guide_netease)
        ),
        AppGuide(
            name = stringResource(R.string.oobe_tab_xiaomi),
            guide = stringResource(R.string.oobe_guide_xiaomi)
        )
    )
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
                // Apply imported language before finishing OOBE
                val prefs = AppPreferences.of(context)
                val langCode = prefs.getString(AppPreferences.Keys.LANGUAGE_CODE, "") ?: ""
                if (langCode.isNotEmpty()) {
                    ThemeHelper.setLanguage(context, langCode)
                }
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
                val detail = (listOfNotNull(message.takeIf { result.importedCount > 0 ||
                    result.sensitiveItemCount > 0 || result.lyricCacheCount > 0 || listeningMessages.isEmpty() }) +
                    listeningMessages).joinToString("\n")
                onImportAndFinish(detail)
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
        if (uri == null) return@rememberLauncherForActivityResult
        if (backupImportCoordinator.isBusy) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val preview = backupImportCoordinator.preview(uri)
            if (!preview.success) {
                Toast.makeText(context, preview.listeningError?.let { context.getString(it.messageRes()) }
                    ?: backupImportFailedText, Toast.LENGTH_SHORT).show()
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


    BackHandler(enabled = currentStep > 0 || showRuleGuideDialog) {
        when {
            showRuleGuideDialog -> showRuleGuideDialog = false
            currentStep > 0 -> currentStep -= 1
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
    ) {
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                if (targetState > initialState) {
                    // Forward: new page slides in from right, old slides out to left
                    (slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Left,
                        animationSpec = tween(430, easing = FastOutSlowInEasing)
                    ) + fadeIn(tween(430, easing = FastOutSlowInEasing)))
                        .togetherWith(
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = tween(430, easing = FastOutSlowInEasing)
                            ) + fadeOut(tween(430, easing = FastOutSlowInEasing))
                        )
                } else {
                    // Backward: old page slides back in from left, current slides out to right
                    (slideIntoContainer(
                        towards = AnimatedContentTransitionScope.SlideDirection.Right,
                        animationSpec = tween(380, easing = FastOutSlowInEasing)
                    ) + fadeIn(tween(380, easing = FastOutSlowInEasing)))
                        .togetherWith(
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = tween(380, easing = FastOutSlowInEasing)
                            ) + fadeOut(tween(380, easing = FastOutSlowInEasing))
                        )
                }
            },
            label = "oobePage"
        ) { step ->
            when (step) {
                0 -> LandingPage(
                appIcon = appIcon,
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.oobe_welcome_subtitle),
                actionText = stringResource(R.string.oobe_next),
                onAction = { currentStep = 1 },
                primary = true,
                useEffectBackground = true
            )

            1 -> StandardStepPage(
                title = stringResource(R.string.oobe_step_features),
                showBack = true,
                actionText = stringResource(R.string.oobe_next),
                onBack = { currentStep = 0 },
                onAction = { currentStep = 2 }
            ) {
                FeaturesStepBody()
            }

            2 -> StandardStepPage(
                title = stringResource(R.string.oobe_step_permissions),
                showBack = true,
                actionText = stringResource(R.string.oobe_next),
                actionEnabled = listenerGranted && postGranted,
                onBack = { currentStep = 1 },
                onAction = { currentStep = 3 }
            ) {
                PermissionsStepBody(
                    listenerGranted = listenerGranted,
                    postGranted = postGranted,
                    onListenerGrantedChange = { listenerGranted = it },
                    onPostGrantedChange = { postGranted = it }
                )
            }

            3 -> StandardStepPage(
                title = stringResource(R.string.oobe_step_restore),
                showBack = true,
                actionText = stringResource(R.string.oobe_restore_fresh_start),
                onBack = { currentStep = 2 },
                onAction = { currentStep = 4 }
            ) {
                RestoreStepBody(
                    onImportBackup = {
                        if (!backupImportCoordinator.isBusy) {
                            importSettingsLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                        }
                    }
                )
            }

            4 -> StandardStepPage(
                title = stringResource(R.string.oobe_step_apps),
                showBack = true,
                actionText = stringResource(R.string.oobe_next),
                onBack = { currentStep = 3 },
                onAction = { currentStep = OOBE_LAST_STEP },
                overlay = {
                    if (showRuleGuideDialog) {
                        RuleGuideDialog(
                            onDismiss = { showRuleGuideDialog = false },
                            onOpenParserRules = {
                                showRuleGuideDialog = false
                                context.startActivity(Intent(context, ParserRuleActivity::class.java))
                            }
                        )
                    }
                }
            ) {
                AppSetupStepBody(
                    guides = guides,
                    onOpenSettings = {
                        context.startActivity(Intent(context, SettingsActivity::class.java))
                    },
                    onOpenCustomSettings = {
                        context.startActivity(Intent(context, CustomSettingsActivity::class.java))
                    },
                    onOpenParserRules = {
                        context.startActivity(Intent(context, ParserRuleActivity::class.java))
                    },
                    onOpenFaq = {
                        context.startActivity(Intent(context, FAQActivity::class.java))
                    },
                    onOpenRuleGuide = { showRuleGuideDialog = true }
                )
            }

            else -> LandingPage(
                appIcon = appIcon,
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.oobe_finish_subtitle),
                actionText = stringResource(R.string.oobe_finish_start),
                onAction = onFinish,
                primary = true,
                useEffectBackground = true,
                showBack = true,
                onBack = { currentStep = 4 }
            )
        }
    }
    backupImportCoordinator.status?.let { status ->
        MiuixBackupImportProgressDialog(status = status)
    }
    val importPublicCategories = BackupCategories.ALL_CATEGORIES.map { category ->
        if (category.id == "parser_rules") {
            val parserJson = pendingImportPreview?.parserRulesJson
            category.copy(
                subGroups = BackupCategories.parserAppSubGroupsFromJson(parserJson, pendingImportPreview?.hasParserTemplate == true)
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
}

@Composable
private fun LandingPage(
    appIcon: Bitmap,
    title: String,
    subtitle: String,
    actionText: String,
    onAction: () -> Unit,
    primary: Boolean,
    useEffectBackground: Boolean = false,
    showBack: Boolean = false,
    onBack: (() -> Unit)? = null
) {
    val isDark = isSystemInDarkTheme()
    val layoutInfo = LocalAppWindowLayout.current
    val isCompactLandscape = layoutInfo.tier == WindowSizeTier.CompactLandscape

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        if (useEffectBackground) {
            MiuixAuroraBackground(
                modifier = Modifier.matchParentSize(),
                isDark = isDark,
                dynamicBackground = true,
                effectBackground = true
            ) {}
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(pageBackgroundColor())
            )
        }

        if (showBack && onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(start = 12.dp, top = 12.dp)
            ) {
                MiuixBackIcon(contentDescription = null)
            }
        }

        if (isCompactLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 32.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        bitmap = appIcon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(76.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = title,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = subtitle,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center
                    )
                }

                Box(
                    modifier = Modifier.weight(0.9f),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 260.dp),
                        minHeight = 52.dp,
                        cornerRadius = 26.dp,
                        colors = if (primary) {
                            ButtonDefaults.buttonColorsPrimary()
                        } else {
                            ButtonDefaults.buttonColors()
                        }
                    ) {
                        Text(
                            text = actionText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else {
            val heroMaxWidth = if (layoutInfo.tier == WindowSizeTier.CompactPortrait) 480.dp else 520.dp
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .widthIn(max = heroMaxWidth)
                    .padding(start = 24.dp, end = 24.dp, bottom = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    bitmap = appIcon.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(104.dp)
                )
                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = title,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = subtitle,
                    fontSize = 18.sp,
                    lineHeight = 26.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = onAction,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = heroMaxWidth)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                minHeight = 60.dp,
                cornerRadius = 30.dp,
                colors = if (primary) {
                    ButtonDefaults.buttonColorsPrimary()
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(
                    text = actionText,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun StandardStepPage(
    title: String,
    showBack: Boolean,
    actionText: String,
    onBack: () -> Unit,
    onAction: () -> Unit,
    actionEnabled: Boolean = true,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val layoutInfo = LocalAppWindowLayout.current
    val layoutDirection = LocalLayoutDirection.current
    val isCompactLandscape = layoutInfo.tier == WindowSizeTier.CompactLandscape

    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                title = title,
                largeTitle = title,
                scrollBehavior = scrollBehavior,
                color = pageBackgroundColor(),
                navigationIcon = {
                    if (showBack) {
                        MiuixTopBarIconButton(
                            onClick = onBack,
                            legacyModifier = Modifier.padding(start = 12.dp)
                        ) {
                            MiuixBackIcon(contentDescription = null)
                        }
                    }
                }
            )
        },
        containerColor = pageBackgroundColor(),
        popupHost = { MiuixPopupHost() }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackgroundColor())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .miuixPageScroll(scrollBehavior),
                    contentPadding = padding.adaptiveContentPadding(
                        layoutDirection = layoutDirection,
                        extraTop = 12.dp,
                        extraBottom = 12.dp
                    )
                ) {
                    item {
                        AdaptiveReadableBox(maxWidth = 640.dp) {
                            content()
                        }
                    }
                }

                if (!actionEnabled) {
                    Text(
                        text = stringResource(R.string.oobe_perm_required_hint),
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 4.dp)
                    )
                }

                Button(
                    onClick = onAction,
                    enabled = actionEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .padding(
                            start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                            end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                            top = if (!actionEnabled) 4.dp else 8.dp,
                            bottom = padding.calculateBottomPadding() + if (isCompactLandscape) 8.dp else 12.dp
                        ),
                    minHeight = if (isCompactLandscape) 48.dp else 60.dp,
                    cornerRadius = if (isCompactLandscape) 24.dp else 30.dp,
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    Text(
                        text = actionText,
                        fontSize = if (isCompactLandscape) 16.sp else 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            overlay()
        }
    }
}

@Composable
private fun FeaturesStepBody() {
    val systemStatus = remember { checkSystemStatus() }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (systemStatus != SystemStatus.FullSupport) {
            FilledCard {
                Text(
                    text = when (systemStatus) {
                        SystemStatus.CommunityVerified -> stringResource(R.string.oobe_warning_community_verified)
                        SystemStatus.UntestedA16 -> stringResource(R.string.oobe_warning_untested_system)
                        SystemStatus.SuperIslandOnly -> stringResource(R.string.oobe_warning_super_island_limited)
                        SystemStatus.Unsupported -> stringResource(R.string.oobe_error_unsupported_device)
                    },
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = MiuixTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        FilledCard {
            FeatureBlock(
                title = stringResource(R.string.oobe_feat_island_title),
                summary = stringResource(R.string.oobe_feat_island_desc)
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 2.dp))
            FeatureBlock(
                title = stringResource(R.string.oobe_feat_source_title),
                summary = stringResource(R.string.oobe_feat_source_desc)
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 2.dp))
            FeatureBlock(
                title = stringResource(R.string.oobe_feat_style_title),
                summary = stringResource(R.string.oobe_feat_style_desc)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        FilledCard {
            Text(
                text = stringResource(R.string.oobe_privacy_notice),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MiuixTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
@SuppressLint("BatteryLife")
private fun PermissionsStepBody(
    listenerGranted: Boolean,
    postGranted: Boolean,
    onListenerGrantedChange: (Boolean) -> Unit,
    onPostGrantedChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var batteryGranted by remember { mutableStateOf(checkBatteryOptimization(context)) }
    val autostartIntent = remember { RomUtils.getAutostartPermissionIntent(context) }
    val showAutostart = RomUtils.isHeavySkin() && autostartIntent != null
    var showListenerScopeDialog by remember { mutableStateOf(false) }
    var showPostNotificationSettings by remember { mutableStateOf(false) }
    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPostGrantedChange(granted)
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

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                onListenerGrantedChange(checkNotificationListener(context))
                onPostGrantedChange(checkPostNotification(context))
                batteryGranted = checkBatteryOptimization(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        FilledArrowCard {
            SuperArrow(
                title = stringResource(R.string.oobe_perm_listener_title),
                summary = permissionSummaryEnhanced(
                    granted = listenerGranted,
                    text = stringResource(R.string.oobe_perm_listener_desc),
                    isRequired = true
                ),
                endActions = {
                    if (listenerGranted) {
                        PermissionGrantedCheckmark()
                    }
                },
                onClick = {
                    if (!listenerGranted) {
                        showListenerScopeDialog = true
                    } else {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            SuperArrow(
                title = stringResource(R.string.oobe_perm_post_title),
                summary = permissionSummaryEnhanced(
                    granted = postGranted,
                    text = stringResource(R.string.oobe_perm_post_desc),
                    isRequired = true
                ),
                endActions = {
                    if (postGranted) {
                        PermissionGrantedCheckmark()
                    }
                },
                onClick = {
                    if (postGranted) {
                        openPostNotificationSettings()
                    } else {
                        postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
            if (showPostNotificationSettings && !postGranted) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                SuperArrow(
                    title = stringResource(R.string.main_status_open_settings),
                    onClick = { openPostNotificationSettings() }
                )
            }
            if (showAutostart) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                SuperArrow(
                    title = stringResource(R.string.oobe_perm_autostart_title),
                    summary = stringResource(R.string.oobe_perm_autostart_desc),
                    onClick = {
                        val _ = runCatching { context.startActivity(autostartIntent) }
                    }
                )
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            SuperArrow(
                title = stringResource(R.string.oobe_perm_battery_title),
                summary = permissionSummaryEnhanced(
                    granted = batteryGranted,
                    text = stringResource(R.string.oobe_perm_battery_desc),
                    isRequired = false
                ),
                onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = "package:${context.packageName}".toUri()
                    }
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                }
            )
        }
    }

    // Privacy / Scope Dialog for Notification Listener
    MiuixBlurDialog(
        show = showListenerScopeDialog,
        title = stringResource(R.string.oobe_perm_listener_title),
        onDismissRequest = { showListenerScopeDialog = false }
    ) {
        androidx.compose.material3.Text(
            text = stringResource(R.string.oobe_perm_listener_scope),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = MiuixTheme.textStyles.body2.fontSize,
            modifier = Modifier.padding(bottom = 24.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                text = stringResource(R.string.dialog_btn_cancel),
                onClick = { showListenerScopeDialog = false },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColors(
                    textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                )
            )
            Spacer(modifier = Modifier.width(12.dp))
            TextButton(
                text = stringResource(R.string.dialog_btn_understand),
                onClick = {
                    showListenerScopeDialog = false
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary()
            )
        }
    }
}

@Composable
private fun AppSetupStepBody(
    guides: List<AppGuide>,
    onOpenSettings: () -> Unit,
    onOpenCustomSettings: () -> Unit,
    onOpenParserRules: () -> Unit,
    onOpenFaq: () -> Unit,
    onOpenRuleGuide: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SmallTitle(text = stringResource(R.string.oobe_step_apps))
        FilledArrowCard {
            guides.forEachIndexed { index, guide ->
                GuideExpandableItem(
                    guide = guide,
                    initiallyExpanded = index == 0
                )
                if (index < guides.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        SmallTitle(text = stringResource(R.string.oobe_online_alt_title))
        FilledCard {
            Text(
                text = stringResource(R.string.oobe_online_alt_desc),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MiuixTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))
            FormattedText(
                text = stringResource(R.string.oobe_online_alt_guide),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 14f
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        FilledArrowCard {
            SuperArrow(
                title = stringResource(R.string.title_app_settings),

                startAction = {
                    PreferenceIcon(imageVector = Icons.Filled.Settings)
                },
                onClick = onOpenSettings
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            SuperArrow(
                title = stringResource(R.string.page_title_personalization),
                startAction = {
                    PreferenceIcon(imageVector = Icons.Filled.Palette)
                },
                onClick = onOpenCustomSettings
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            SuperArrow(
                title = stringResource(R.string.title_parser_whitelist_manager),
                startAction = {
                    PreferenceIcon(imageVector = Icons.Filled.Tune)
                },
                onClick = onOpenParserRules
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            SuperArrow(
                title = stringResource(R.string.faq_title),
                startAction = {
                    PreferenceIcon(imageVector = Icons.Filled.Settings)
                },
                onClick = onOpenFaq
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        FilledArrowCard {
            SuperArrow(
                title = stringResource(R.string.oobe_app_not_in_list),
                summary = stringResource(R.string.oobe_add_rule_guide_title),
                onClick = onOpenRuleGuide
            )
        }
    }
}

@Composable
private fun RestoreStepBody(
    onImportBackup: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SmallTitle(text = stringResource(R.string.oobe_step_restore))
        FilledCard {
            Text(
                text = stringResource(R.string.oobe_restore_intro_desc),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MiuixTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        FilledArrowCard {
            SuperArrow(
                title = stringResource(R.string.settings_backup_import),
                summary = stringResource(R.string.oobe_restore_import_desc),
                onClick = onImportBackup
            )
        }
    }
}

@Composable
private fun FilledCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface,
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            content = content
        )
    }
}

@Composable
private fun FilledArrowCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface,
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        content()
    }
}

@Composable
private fun FeatureBlock(title: String, summary: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = summary,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun PreferenceIcon(imageVector: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .background(
                color = Color(0x144B7EFF),
                shape = RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = Color(0xFF4B7EFF),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun GuideExpandableItem(
    guide: AppGuide,
    initiallyExpanded: Boolean
) {
    var expanded by remember(guide.name) { mutableStateOf(initiallyExpanded) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "guideExpandArrow"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = guide.name,
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = MiuixTheme.colorScheme.onSurface
            )
            Text(
                text = "▼",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                modifier = Modifier.rotate(rotation)
            )
        }

        AnimatedVisibility(visible = expanded) {
            FormattedText(
                text = guide.guide,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 14f,
                modifier = Modifier
                    .padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun RuleGuideDialog(
    onDismiss: () -> Unit,
    onOpenParserRules: () -> Unit
) {
    val faqGuideText = LocalResources.current.getText(R.string.faq_a_add_rule)
    MiuixBlurDialog(
        title = stringResource(R.string.oobe_add_rule_guide_title),
        show = true,
        onDismissRequest = onDismiss,
        renderInRootScaffold = false
    ) {
        HtmlFormattedText(
            text = faqGuideText,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 400.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                text = stringResource(R.string.dialog_btn_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColors(
                    textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                text = stringResource(R.string.oobe_i_understand),
                onClick = onOpenParserRules,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary()
            )
        }
    }
}

@Composable
private fun HtmlFormattedText(
    text: CharSequence,
    modifier: Modifier = Modifier
) {
    val linkColor = MiuixTheme.colorScheme.primary.toArgb()
    val textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary.toArgb()
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextView(ctx).apply {
                setTextColor(textColor)
                textSize = 14f
                movementMethod = LinkMovementMethod.getInstance()
                setLinkTextColor(linkColor)
            }
        },
        update = { textView ->
            textView.text = text
            textView.setTextColor(textColor)
            textView.textSize = 14f
            textView.setLinkTextColor(linkColor)
        }
    )
}

@Composable
private fun pageBackgroundColor(): Color = MiuixTheme.colorScheme.background

@Composable
private fun permissionSummaryEnhanced(granted: Boolean, text: String, isRequired: Boolean): String {
    val status = if (granted) {
        stringResource(R.string.oobe_btn_granted)
    } else if (isRequired) {
        "❌ ${stringResource(R.string.oobe_btn_grant)}"
    } else {
        stringResource(R.string.oobe_btn_grant)
    }
    return "$status · $text"
}

@Composable
private fun PermissionGrantedCheckmark() {
    androidx.compose.material3.Icon(
        imageVector = Icons.Filled.CheckCircle,
        contentDescription = stringResource(R.string.oobe_btn_granted),
        tint = androidx.compose.ui.graphics.Color(0xFF4CAF50),
        modifier = Modifier
            .size(22.dp)
            .padding(end = 4.dp)
    )
}

private fun appIconBitmap(context: Context): Bitmap {
    val drawable = context.packageManager.getApplicationIcon(context.packageName)
    return drawableToBitmap(drawable)
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 192
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 192
    val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

private data class AppGuide(
    val name: String,
    val guide: String
)

private enum class SystemStatus {
    FullSupport,
    CommunityVerified,
    UntestedA16,
    SuperIslandOnly,
    Unsupported
}

private fun checkSystemStatus(): SystemStatus {
    val sdkInt = Build.VERSION.SDK_INT
    val romType = RomUtils.getRomType()

    if (RomUtils.isLiveUpdateSupported() && RomUtils.isHyperOs()) {
        return SystemStatus.FullSupport
    }

    if (sdkInt >= 36) {
        return when (romType) {
            "ColorOS", "OneUI", "AOSP" -> SystemStatus.CommunityVerified
            else -> SystemStatus.UntestedA16
        }
    }

    if (RomUtils.isHyperOs() && RomUtils.isHyperOsVersionAtLeast(3, 0, 0)) {
        return SystemStatus.SuperIslandOnly
    }

    return SystemStatus.Unsupported
}

private fun checkNotificationListener(context: Context): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}

private fun checkPostNotification(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
}

private fun checkBatteryOptimization(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

private const val OOBE_LAST_STEP = 5


