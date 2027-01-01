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

package com.example.islandlyrics.feature.customsettings.miuix

import com.example.islandlyrics.ui.miuix.theme.MiuixThemeWithPureBlack
import com.example.islandlyrics.ui.miuix.theme.rememberIslandLyricsMiuixThemeController
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.effects.syncAfterProgrammaticScroll
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.blur.MiuixMaterialStylePreference
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurBackdrop
import com.example.islandlyrics.ui.miuix.blur.isMiuixSoftGlassEnabled
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import android.app.Activity
import com.example.islandlyrics.ui.preview.NotificationPreview
import com.example.islandlyrics.ui.preview.CapsulePreview
import com.example.islandlyrics.ui.overlay.config.CapsuleRenderMode
import com.example.islandlyrics.ui.overlay.config.LyricTextDisplayMode
import com.example.islandlyrics.ui.overlay.config.OneUiCapsuleColorMode
import com.example.islandlyrics.ui.overlay.capsule.config.LiveUpdateTextLimitConfig
import com.example.islandlyrics.ui.navigation.PredictiveBackAnimationMode
import com.example.islandlyrics.ui.navigation.PredictiveBackAnimationStyle
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandColorSource
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandDualLineMode
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandSecondaryTextMode
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandTemplate2PicSource
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandTemplate18ButtonAction
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandTemplate18TextMode
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandTextLimitConfig
import com.example.islandlyrics.R
import com.example.islandlyrics.core.platform.XmsfBypassMode
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.LabFeatureManager
import com.example.islandlyrics.core.settings.MiuixMaterialStyle
import com.example.islandlyrics.core.settings.MiuixNavigationBarStyle
import com.example.islandlyrics.core.theme.ThemeHelper
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.runtime.service.LyricService
import com.example.islandlyrics.feature.main.MainActivity
import com.example.islandlyrics.feature.main.miuix.MiuixHomeColorSettings
import com.example.islandlyrics.feature.mediacontrol.miuix.MiuixMediaControlSettings
import com.example.islandlyrics.feature.mediacontrol.miuix.MiuixMediaControlTopMenuBottomSheet
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.feature.customsettings.CustomSettingsAction
import com.example.islandlyrics.feature.customsettings.RightManualLimitSetting
import com.example.islandlyrics.feature.customsettings.RightCalibrationSheet
import com.example.islandlyrics.feature.customsettings.CustomSettingsTab
import com.example.islandlyrics.feature.customsettings.CustomSettingsViewModel
import com.example.islandlyrics.ui.miuix.reorderable.MiuixBlurReorderablePanel
import com.example.islandlyrics.ui.miuix.reorderable.MiuixReorderableListItem
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.*
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.ui.adaptive.AdaptiveTwoPane
import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.search.MiuixLookingForOtherSettings
import com.example.islandlyrics.ui.miuix.search.OtherSettingLink
import com.example.islandlyrics.ui.miuix.search.miuixSettingHighlight
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import java.util.Locale
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.preference.ArrowPreference as SuperArrow
import com.example.islandlyrics.ui.miuix.preference.BlurOverlayDropdownPreference as SuperDropdown
import top.yukonga.miuix.kmp.preference.SwitchPreference as SuperSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private const val MIUIX_THEME_COLOR_SOURCE_PREF_KEY = "miuix_theme_color_source"

@Composable
@Suppress("UNUSED_PARAMETER")
fun MiuixCustomSettingsScreen(
    onBack: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onShowLogs: () -> Unit = {},
    updateVersionText: String = "",
    updateBuildText: String = "",
    title: String = stringResource(R.string.page_title_personalization),
    tabs: Set<CustomSettingsTab> = CustomSettingsTab.entries.toSet(),
    initialTab: CustomSettingsTab? = null,
    targetItemKey: String? = null,
    onNavigate: ((com.example.islandlyrics.core.settings.search.SettingsSearchAction.Navigate) -> Unit)? = null,
    showBackButton: Boolean = true,
    viewModel: CustomSettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("IslandLyricsPrefs", Context.MODE_PRIVATE) }
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val orderedTabs = buildList {
        if (CustomSettingsTab.CAPSULE in tabs) add(CustomSettingsTab.CAPSULE)
        if (CustomSettingsTab.NOTIFICATION in tabs) add(CustomSettingsTab.NOTIFICATION)
        if (CustomSettingsTab.APP_UI in tabs) add(CustomSettingsTab.APP_UI)
        if (CustomSettingsTab.DESKTOP_LYRICS in tabs) {
            add(CustomSettingsTab.DESKTOP_LYRICS)
        }
    }
    val tabLabels = orderedTabs.map { tab ->
        when (tab) {
            CustomSettingsTab.CAPSULE -> stringResource(R.string.tab_capsule)
            CustomSettingsTab.NOTIFICATION -> stringResource(R.string.tab_notification)
            CustomSettingsTab.APP_UI -> stringResource(R.string.tab_app_ui)
            CustomSettingsTab.DESKTOP_LYRICS -> stringResource(R.string.settings_floating_lyrics)
        }
    }
    val initialPageIndex = remember(initialTab, orderedTabs) {
        if (initialTab != null && orderedTabs.contains(initialTab)) {
            orderedTabs.indexOf(initialTab)
        } else {
            0
        }
    }
    val pagerState = rememberPagerState(
        initialPage = initialPageIndex,
        pageCount = { orderedTabs.size }
    )
    // Glass follows each list's own content offset, even when the pager disposes a page.
    val tabScrollBehaviors = orderedTabs.map { tab ->
        key(tab) { MiuixScrollBehavior(rememberTopAppBarState()) }
    }
    var topBarPage by remember(pagerState, orderedTabs) { mutableIntStateOf(pagerState.settledPage) }
    LaunchedEffect(pagerState, tabScrollBehaviors) {
        // Wait for a completed swipe so a cancelled gesture cannot change the other tab.
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page == topBarPage) return@collect
            val previous = tabScrollBehaviors[topBarPage].state
            val target = tabScrollBehaviors[page].state
            if (previous.collapsedFraction >= 1f) {
                // The shared title has the same measured height on a newly opened tab.
                target.heightOffsetLimit = previous.heightOffsetLimit
                target.heightOffset = previous.heightOffsetLimit
            }
            topBarPage = page
        }
    }

    LaunchedEffect(initialTab) {
        if (initialTab != null) {
            val targetIdx = orderedTabs.indexOf(initialTab)
            if (targetIdx >= 0 && targetIdx != pagerState.currentPage) {
                pagerState.scrollToPage(targetIdx)
            }
        }
    }

    var activeHighlightKey by remember(targetItemKey) { mutableStateOf(targetItemKey) }
    val handleNavigate: (com.example.islandlyrics.core.settings.search.SettingsSearchAction.Navigate) -> Unit = { action ->
        if (action.tab != null && orderedTabs.contains(action.tab)) {
            val targetIndex = orderedTabs.indexOf(action.tab)
            activeHighlightKey = action.targetItemKey
            scope.launch {
                pagerState.animateScrollToPage(targetIndex)
            }
        } else {
            onNavigate?.invoke(action)
        }
    }

    // State
    var iconStyle by remember(uiState.iconStyle) { mutableStateOf(uiState.iconStyle) }
    var customThemeColor by remember(uiState.customThemeColor) { mutableStateOf(Color(uiState.customThemeColor)) }

    var actionStyle by remember(uiState.actionStyle) { mutableStateOf(uiState.actionStyle) }
    var superIslandMediaButtonLayout by remember(uiState.superIslandMediaButtonLayout) {
        mutableStateOf(uiState.superIslandMediaButtonLayout)
    }
    var superIslandNotificationStyle by remember(uiState.superIslandNotificationStyle) {
        mutableStateOf(uiState.superIslandNotificationStyle)
    }
    var superIslandDualLineMode by remember(uiState.superIslandDualLineMode) {
        mutableStateOf(uiState.superIslandDualLineMode)
    }
    var superIslandShowProgressBar by remember(uiState.superIslandShowProgressBar) {
        mutableStateOf(uiState.superIslandShowProgressBar)
    }
    var superIslandSmallIslandShowProgressBar by remember(uiState.superIslandSmallIslandShowProgressBar) {
        mutableStateOf(uiState.superIslandSmallIslandShowProgressBar)
    }
    var superIslandCollapsedRightProgressRing by remember(uiState.superIslandCollapsedRightProgressRing) {
        mutableStateOf(uiState.superIslandCollapsedRightProgressRing)
    }
    var superIslandTemplate18TextModes by remember(uiState.superIslandTemplate18TextModes) {
        mutableStateOf(uiState.superIslandTemplate18TextModes)
    }
    var superIslandTemplate18ButtonAction by remember(uiState.superIslandTemplate18ButtonAction) {
        mutableStateOf(uiState.superIslandTemplate18ButtonAction)
    }
    var liveUpdateShowProgressBar by remember(uiState.liveUpdateShowProgressBar) {
        mutableStateOf(uiState.liveUpdateShowProgressBar)
    }
    var secondaryTextModes by remember(uiState.superIslandSecondaryTextModes) {
        mutableStateOf(uiState.superIslandSecondaryTextModes)
    }
    var showSecondaryTextModeDialog by remember { mutableStateOf(false) }
    var showTemplate18TextModeDialog by remember { mutableStateOf(false) }
    var showTemplate18ButtonActionDropdown by remember { mutableStateOf(false) }
    var template2PicSource by remember(uiState.superIslandTemplate2PicSource) {
        mutableStateOf(uiState.superIslandTemplate2PicSource)
    }
    var template2CustomPicUri by remember(uiState.superIslandTemplate2CustomPicUri) {
        mutableStateOf(uiState.superIslandTemplate2CustomPicUri)
    }
    var superIslandAdvancedStyleLabEnabled by remember(uiState.superIslandAdvancedStyleLabEnabled) {
        mutableStateOf(uiState.superIslandAdvancedStyleLabEnabled)
    }
    var superIslandTemplate18LabEnabled by remember(uiState.superIslandTemplate18LabEnabled) {
        mutableStateOf(uiState.superIslandTemplate18LabEnabled)
    }
    var superIslandRightIslandProgressLabEnabled by remember(uiState.superIslandRightIslandProgressLabEnabled) {
        mutableStateOf(uiState.superIslandRightIslandProgressLabEnabled)
    }
    var superIslandTextLimitsLabEnabled by remember(uiState.superIslandTextLimitsLabEnabled) {
        mutableStateOf(uiState.superIslandTextLimitsLabEnabled)
    }
    var superIslandRelaxedTextLimitsLabEnabled by remember(uiState.superIslandRelaxedTextLimitsLabEnabled) {
        mutableStateOf(uiState.superIslandRelaxedTextLimitsLabEnabled)
    }
    var liveUpdateTextLimitsLabEnabled by remember(uiState.liveUpdateTextLimitsLabEnabled) {
        mutableStateOf(uiState.liveUpdateTextLimitsLabEnabled)
    }
    var notificationClickStyle by remember(uiState.notificationClickStyle) {
        mutableStateOf(uiState.notificationClickStyle)
    }
    var dismissDelay by remember(uiState.dismissDelayMs) { mutableLongStateOf(uiState.dismissDelayMs) }

    var progressColorEnabled by remember(uiState.progressColorEnabled) { mutableStateOf(uiState.progressColorEnabled) }
    var lockScreenHideNotification by remember(uiState.lockScreenHideNotification) {
        mutableStateOf(uiState.lockScreenHideNotification)
    }
    var disableScrolling by remember(uiState.disableScrolling) { mutableStateOf(uiState.disableScrolling) }
    var lyricTextDisplayMode by remember(uiState.lyricTextDisplayMode) { mutableStateOf(uiState.lyricTextDisplayMode) }
    var oneuiCapsuleColorMode by remember(uiState.oneuiCapsuleColorMode) { mutableStateOf(uiState.oneuiCapsuleColorMode) }

    var capsuleRenderMode by remember(uiState.capsuleRenderMode) { mutableStateOf(uiState.capsuleRenderMode) }
    var superIslandLyricMode by remember(uiState.superIslandLyricMode) { mutableStateOf(uiState.superIslandLyricMode) }
    var superIslandFullLyricShowLeftCover by remember(uiState.superIslandFullLyricShowLeftCover) {
        mutableStateOf(uiState.superIslandFullLyricShowLeftCover)
    }
    var superIslandStandardShowLeftCover by remember(uiState.superIslandStandardShowLeftCover) {
        mutableStateOf(uiState.superIslandStandardShowLeftCover)
    }
    var superIslandTextColorEnabled by remember(uiState.superIslandTextColorEnabled) {
        mutableStateOf(uiState.superIslandTextColorEnabled)
    }
    var superIslandColorSource by remember(uiState.superIslandColorSource) {
        mutableStateOf(uiState.superIslandColorSource)
    }
    var superIslandCustomColor by remember(uiState.superIslandCustomColor) {
        mutableStateOf(Color(uiState.superIslandCustomColor))
    }
    var superIslandColorEditing by remember { mutableStateOf(false) }
    var superIslandColorSnapshot by remember { mutableStateOf(superIslandCustomColor) }
    var superIslandRightTextChars by remember {
        mutableFloatStateOf(SuperIslandTextLimitConfig.rightChars(prefs, superIslandRelaxedTextLimitsLabEnabled))
    }
    var superIslandLeftWithCoverTextChars by remember {
        mutableFloatStateOf(SuperIslandTextLimitConfig.leftChars(prefs, showLeftCover = true, superIslandRelaxedTextLimitsLabEnabled))
    }
    var superIslandLeftNoCoverTextChars by remember {
        mutableFloatStateOf(SuperIslandTextLimitConfig.leftChars(prefs, showLeftCover = false, superIslandRelaxedTextLimitsLabEnabled))
    }
    var liveUpdateTextChars by remember(uiState.liveUpdateTextChars) {
        mutableFloatStateOf(uiState.liveUpdateTextChars)
    }

    var superIslandShareEnabled by remember(uiState.superIslandShareEnabled) {
        mutableStateOf(uiState.superIslandShareEnabled)
    }
    var superIslandShareFormat by remember(uiState.superIslandShareFormat) {
        mutableStateOf(uiState.superIslandShareFormat)
    }
    var miuixEnabled by remember(uiState.miuixEnabled) { mutableStateOf(uiState.miuixEnabled) }
    var miuixNavigationBarStyle by remember(uiState.miuixNavigationBarStyle) {
        mutableStateOf(uiState.miuixNavigationBarStyle)
    }
    var predictiveBackEnabled by remember(uiState.predictiveBackEnabled) {
        mutableStateOf(uiState.predictiveBackEnabled)
    }
    var predictiveBackAnimationMode by remember(uiState.predictiveBackAnimationMode) {
        mutableStateOf(uiState.predictiveBackAnimationMode)
    }
    var predictiveBackAnimationStyle by remember(uiState.predictiveBackAnimationStyle) {
        mutableStateOf(uiState.predictiveBackAnimationStyle)
    }
    var homeLyricPreviewDisplayModes by remember(uiState.homeLyricPreviewDisplayModes) {
        mutableStateOf(uiState.homeLyricPreviewDisplayModes)
    }
    var showHomeLyricPreviewDialog by remember { mutableStateOf(false) }
    var showMediaControlTopMenuSheet by remember { mutableStateOf(false) }
    var showRightCalibration by remember { mutableStateOf(false) }
    var monetEnabled by remember(uiState.monetEnabled) { mutableStateOf(uiState.monetEnabled) }
    var customThemeGlobalTintEnabled by remember(uiState.customThemeGlobalTintEnabled) {
        mutableStateOf(uiState.customThemeGlobalTintEnabled)
    }
    var miuixThemeColorEditing by remember { mutableStateOf(false) }
    var miuixThemeColorSnapshot by remember { mutableStateOf(customThemeColor) }
    var miuixThemeColorSource by remember {
        mutableStateOf(
            prefs.getString(
                MIUIX_THEME_COLOR_SOURCE_PREF_KEY,
                if (customThemeGlobalTintEnabled) {
                    ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_CUSTOM
                } else {
                    ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_DEFAULT
                }
            ) ?: ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_DEFAULT
        )
    }
    var cardBlurEnabled by remember(uiState.cardBlurEnabled) { mutableStateOf(uiState.cardBlurEnabled) }
    val miuixMaterialStyle = uiState.miuixMaterialStyle
    var scrollEndHapticEnabled by remember {
        mutableStateOf(LabFeatureManager.isScrollEndHapticEnabled(context))
    }
    var blurEdgeHighlightEnabled by remember {
        mutableStateOf(LabFeatureManager.isMiuixBlurEdgeHighlightEnabled(context))
    }
    var blockXmsfMode by remember { mutableStateOf(XmsfBypassMode.read(prefs)) }
    var blockXmsfCustomDurationMs by remember { mutableIntStateOf(XmsfBypassMode.readCustomDurationMs(prefs)) }

    val template2PicPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
            // 无法持久化授权时，本次会话内仍可使用
        }
        template2CustomPicUri = uri.toString()
        viewModel.dispatch(CustomSettingsAction.SetSuperIslandTemplate2CustomPicUri(uri.toString()))
    }

    val isLiveUpdateSupported = remember { RomUtils.isLiveUpdateSupported() }
    val isHyperOs = remember { RomUtils.isHyperOs() }
    val effectiveCapsuleRenderMode = if (!isLiveUpdateSupported && capsuleRenderMode == CapsuleRenderMode.LIVE_UPDATE) {
        CapsuleRenderMode.XIAOMI_SUPER_ISLAND
    } else {
        capsuleRenderMode
    }
    val superIslandEnabled = effectiveCapsuleRenderMode == CapsuleRenderMode.XIAOMI_SUPER_ISLAND
    val islandStyleCapsuleEnabled = superIslandEnabled
    /**
     * 新通知逻辑：播放按键布局 + 显示进度条 推导生效的通知按键样式。
     * - 无按键 + 显示进度条：等价于旧「通知按键 = 关闭」
     * - 无按键 + 隐藏进度条：模板2通知（文本组件2 + 识别图形组件1）
     * - 有按键：媒体控制按钮
     */
    val effectiveActionStyle = if (superIslandEnabled) {
        when {
            superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_STANDARD &&
                superIslandMediaButtonLayout == "single_button" -> "template18"
            superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED ||
                superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED_LYRICS_DUAL -> "media_controls"
            superIslandMediaButtonLayout == "no_button" &&
                !superIslandShowProgressBar &&
                superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_STANDARD -> "template2"
            superIslandMediaButtonLayout == "no_button" -> "disabled"
            else -> "media_controls"
        }
    } else {
        actionStyle
    }
    fun setCapsuleRenderMode(mode: CapsuleRenderMode) {
        if (capsuleRenderMode == mode) return

        capsuleRenderMode = mode
        viewModel.dispatch(CustomSettingsAction.SetCapsuleRenderMode(mode))

        if (mode != CapsuleRenderMode.LIVE_UPDATE && actionStyle == "miplay") {
            actionStyle = "disabled"
            viewModel.dispatch(CustomSettingsAction.SetNotificationActionsStyle("disabled"))
        }

        val action = "ACTION_SET_CAPSULE_RENDER_MODE"
        val intent = Intent(context, LyricService::class.java).setAction(action)
        context.startService(intent)
    }

    LaunchedEffect(Unit) {
        LabFeatureManager.ensureInitialized(prefs)
        superIslandAdvancedStyleLabEnabled = LabFeatureManager.isSuperIslandAdvancedStyleEnabled(prefs)
        superIslandTextLimitsLabEnabled = LabFeatureManager.isSuperIslandTextLimitsEnabled(prefs)
        superIslandRelaxedTextLimitsLabEnabled = LabFeatureManager.isSuperIslandRelaxedTextLimitsEnabled(prefs)
        liveUpdateTextLimitsLabEnabled = LabFeatureManager.isLiveUpdateTextLimitsEnabled(prefs)
        liveUpdateTextChars = LiveUpdateTextLimitConfig.chars(prefs)
        liveUpdateShowProgressBar = AppPreferences.isLiveUpdateShowProgressBar(prefs)
        superIslandNotificationStyle = LabFeatureManager.sanitizeSuperIslandNotificationStyle(context)
    }
    LaunchedEffect(isLiveUpdateSupported) {
        if (!isLiveUpdateSupported) {
            if (iconStyle != "disabled") {
                iconStyle = "disabled"
                viewModel.dispatch(CustomSettingsAction.SetDynamicIconStyle("disabled"))
            }
            if (actionStyle == "miplay") {
                actionStyle = "disabled"
                viewModel.dispatch(CustomSettingsAction.SetNotificationActionsStyle("disabled"))
            }
        } else if (!isHyperOs && iconStyle == "advanced") {
            // Advanced style is HyperOS-only; reset to classic on other ROMs
            iconStyle = "disabled"
            viewModel.dispatch(CustomSettingsAction.SetDynamicIconStyle("disabled"))
        }
    }

    // MiPlay button is HyperOS-only; reset it on other ROMs
    LaunchedEffect(isHyperOs) {
        if (!isHyperOs && actionStyle == "miplay") {
            actionStyle = "disabled"
            viewModel.dispatch(CustomSettingsAction.SetNotificationActionsStyle("disabled"))
        }
    }

    val isSystemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val previewIsDarkTheme = if (uiState.followSystem) isSystemDark else uiState.darkMode

    fun selectManualTheme(dark: Boolean) {
        // Turning off system mode immediately applies the saved manual choice.
        if (uiState.darkMode != dark) {
            viewModel.dispatch(CustomSettingsAction.SetDarkMode(dark))
        }
        if (uiState.followSystem) {
            viewModel.dispatch(CustomSettingsAction.SetFollowSystem(false))
        }
    }

    val previewController = rememberIslandLyricsMiuixThemeController(
        dynamicColor = monetEnabled,
        followSystem = uiState.followSystem,
        forceDark = uiState.darkMode,
        customThemeColorArgb = customThemeColor.toArgb(),
        customThemeColorSource = miuixThemeColorSource,
        customThemeGlobalTintEnabled = customThemeGlobalTintEnabled
    )

    val layoutInfo = LocalAppWindowLayout.current
    val layoutDirection = LocalLayoutDirection.current
    val hasStartRail = LocalAdaptiveHasStartRail.current
    val twoPanePreview = layoutInfo.useTwoPanePreview
    val tabMaxWidth = if (layoutInfo.useNavigationRail) 144.dp else 96.dp
    val tabCutoutInsets = WindowInsets.displayCutout.only(
        if (hasStartRail) WindowInsetsSides.End else WindowInsetsSides.Horizontal
    )

    MiuixThemeWithPureBlack(previewController, usePureBlack = uiState.pureBlack && previewIsDarkTheme) {
        MiuixBlurScaffold(
            topBar = {
                MiuixBlurTopAppBar(
                    title = title,
                    largeTitle = title,
                    scrollBehavior = tabScrollBehaviors[topBarPage],
                    navigationIcon = if (showBackButton) {
                        {
                            MiuixTopBarIconButton(
                                onClick = onBack,
                                legacyModifier = Modifier.padding(start = 12.dp)
                            ) {
                                MiuixBackIcon(contentDescription = stringResource(R.string.action_back))
                            }
                        }
                    } else {
                        {}
                    },
                    bottomContent = {
                        if (tabLabels.size > 1) {
                            val backdrop = LocalMiuixBlurBackdrop.current
                            val useSoftGlass = isMiuixSoftGlassEnabled() && backdrop != null && isRuntimeShaderSupported()
                            val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
                            Column(modifier = Modifier.windowInsetsPadding(tabCutoutInsets)) {
                                Spacer(modifier = Modifier.height(12.dp))
                                if (useSoftGlass) {
                                    GlassSegmentedTabRow(
                                        tabs = tabLabels,
                                        selectedIndex = pagerState.currentPage,
                                        onSelect = { index ->
                                            scope.launch { pagerState.animateScrollToPage(index) }
                                        },
                                        backdrop = backdrop,
                                        style = GlassDefaults.style(isDark),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp),
                                    )
                                } else {
                                    TabRowWithContour(
                                        tabs = tabLabels,
                                        selectedTabIndex = pagerState.currentPage,
                                        onTabSelected = { index ->
                                            scope.launch { pagerState.animateScrollToPage(index) }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp),
                                        colors = TabRowDefaults.tabRowColors(
                                            backgroundColor = MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                            contentColor = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                            selectedBackgroundColor = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.12f),
                                            selectedContentColor = MiuixTheme.colorScheme.onBackground
                                        ),
                                        maxWidth = tabMaxWidth
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                )
            },
        ) { padding ->
            HorizontalPager(
                state = pagerState,
                key = { orderedTabs[it] },
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val listState = rememberLazyListState()
                val currentTab = orderedTabs[page]
                val scrollBehavior = tabScrollBehaviors[page]
                val targetBringIntoViewRequester = remember { BringIntoViewRequester() }
                val scrollOffsetAdjustment = if (twoPanePreview) 2 else 0

                @Composable
                fun settingModifier(key: String): Modifier {
                    val requesterModifier = if (activeHighlightKey == key) {
                        Modifier.bringIntoViewRequester(targetBringIntoViewRequester)
                    } else {
                        Modifier
                    }
                    return requesterModifier.miuixSettingHighlight(
                        targetKey = activeHighlightKey,
                        currentKey = key,
                        onHighlightComplete = { activeHighlightKey = null }
                    )
                }

                LaunchedEffect(activeHighlightKey, pagerState.currentPage, superIslandEnabled, twoPanePreview) {
                    val key = activeHighlightKey
                    if (key != null && pagerState.currentPage == page) {
                        val scrollIndex = when (currentTab) {
                            CustomSettingsTab.APP_UI -> when (key) {
                                "key_theme_dark_mode" -> 0
                                "key_app_ui_style", "key_theme_follow_system", "key_theme_pure_black",
                                "key_theme_dynamic_color", "key_theme_color_source", "key_theme_custom_color",
                                "key_theme_custom_color_global_tint" -> 1
                                "key_card_blur", "key_miuix_material_style",
                                "key_edge_highlight_texture", "key_navigation_bar_style" -> 2
                                "key_predictive_back", "key_predictive_back_animation_mode",
                                "key_predictive_back_animation", "key_edge_scroll_haptic" -> 4
                                "key_home_lyric_preview", "key_home_lyric_color",
                                "key_home_lyric_color_source", "key_home_lyric_custom_color",
                                "key_home_progress_color", "key_home_progress_color_source",
                                "key_home_progress_custom_color" -> 6
                                "key_media_control_dialog", "key_media_control_top_menu",
                                "key_media_control_top_menu_items", "key_media_control_lyric_color",
                                "key_media_control_lyric_color_source", "key_media_control_lyric_custom_color",
                                "key_media_control_progress_color", "key_media_control_progress_color_source",
                                "key_media_control_progress_custom_color" -> 8
                                else -> null
                            }
                            CustomSettingsTab.CAPSULE -> when (key) {
                                "key_super_island_small_island_show_progress_bar",
                                "key_super_island_collapsed_right_progress_ring" ->
                                    if (superIslandEnabled) (2 - scrollOffsetAdjustment).coerceAtLeast(0) else null
                                "key_disable_scrolling", "key_lyric_text_display_mode", "key_oneui_capsule_color",
                                "key_capsule_mode", "key_super_island_lyric_mode", "key_super_island_show_left_cover",
                                "key_super_island_right_calibration", "key_super_island_colorize",
                                "key_super_island_color_source", "key_super_island_share",
                                "key_super_island_share_format", "key_block_xmsf", "key_icon_style" ->
                                    ((if (superIslandEnabled) 4 else 2) - scrollOffsetAdjustment).coerceAtLeast(0)
                                else -> null
                            }
                            CustomSettingsTab.NOTIFICATION -> when (key) {
                                "key_notification_actions", "key_live_update_show_progress_bar",
                                "key_progress_color", "key_super_island_notification_style",
                                "key_super_island_dual_line_mode", "key_super_island_media_button_layout",
                                "key_super_island_template18_text_modes", "key_super_island_template18_button_action",
                                "key_super_island_show_progress_bar", "key_super_island_secondary_text_mode",
                                "key_super_island_template2_pic_source", "key_super_island_template2_pic_custom_pick",
                                "key_lock_screen_hide_notification", "key_click_action", "key_dismiss_delay" ->
                                    (2 - scrollOffsetAdjustment).coerceAtLeast(0)
                                else -> null
                            }
                            CustomSettingsTab.DESKTOP_LYRICS -> if (key.startsWith("key_floating_")) 0 else null
                        }
                        if (scrollIndex != null && !(twoPanePreview && currentTab == CustomSettingsTab.DESKTOP_LYRICS)) {
                            listState.animateScrollToItem(scrollIndex)
                            scrollBehavior.syncAfterProgrammaticScroll(listState, layoutInfo.useCompactTopBar, cardBlurEnabled)
                            delay(150)
                            targetBringIntoViewRequester.bringIntoView()
                            scrollBehavior.syncAfterProgrammaticScroll(listState, layoutInfo.useCompactTopBar, cardBlurEnabled)
                        } else if (scrollIndex != null) {
                            delay(150)
                            targetBringIntoViewRequester.bringIntoView()
                        }
                    }
                }

                val capsulePreviewBlock: @Composable () -> Unit = {
                    val previewIconStyle = if (superIslandEnabled) "advanced" else iconStyle
                    CapsulePreview(
                        dynamicIconEnabled = if (superIslandEnabled) true else iconStyle != "disabled",
                        iconStyle = previewIconStyle,
                        oneuiCapsuleColorMode = oneuiCapsuleColorMode,
                        superIslandEnabled = superIslandEnabled,
                        superIslandLyricMode = superIslandLyricMode,
                        superIslandFullLyricShowLeftCover = superIslandFullLyricShowLeftCover,
                        superIslandStandardShowLeftCover = superIslandStandardShowLeftCover,
                        superIslandColorSource = superIslandColorSource,
                        superIslandCustomColor = superIslandCustomColor,
                        superIslandSmartMinContrast = uiState.superIslandSmartMinContrast,
                        superIslandSmartWhiteRatio = uiState.superIslandSmartWhiteRatio,
                        rightIslandProgressRingEnabled = superIslandRightIslandProgressLabEnabled &&
                            superIslandCollapsedRightProgressRing,
                        showBorder = previewIsDarkTheme
                    )
                }

                val notificationPreviewBlock: @Composable () -> Unit = {
                    NotificationPreview(
                        progressColorEnabled = progressColorEnabled,
                        actionStyle = effectiveActionStyle,
                        superIslandEnabled = superIslandEnabled,
                        superIslandColorSource = superIslandColorSource,
                        superIslandCustomColor = superIslandCustomColor,
                        superIslandSmartMinContrast = uiState.superIslandSmartMinContrast,
                        superIslandSmartWhiteRatio = uiState.superIslandSmartWhiteRatio,
                        superIslandMediaButtonLayout = superIslandMediaButtonLayout,
                        superIslandNotificationStyle = superIslandNotificationStyle,
                        superIslandLyricMode = superIslandLyricMode,
                        superIslandFullLyricShowLeftCover = superIslandFullLyricShowLeftCover,
                        showProgressBar = if (superIslandEnabled) superIslandShowProgressBar else liveUpdateShowProgressBar,
                        template2PicSource = template2PicSource,
                        showBorder = previewIsDarkTheme,
                        superIslandSecondaryTextModes = secondaryTextModes,
                        template18SecondaryTextModes = superIslandTemplate18TextModes,
                        template18ButtonAction = superIslandTemplate18ButtonAction,
                        previewDarkTheme = previewIsDarkTheme
                    )
                }

                val singlePaneHorizontalExtra = if (
                    !twoPanePreview && layoutInfo.widthDp > layoutInfo.maxReadableWidth
                ) {
                    (layoutInfo.widthDp - layoutInfo.maxReadableWidth) / 2
                } else {
                    0.dp
                }

                val tabListContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
                when (currentTab) {
                        CustomSettingsTab.CAPSULE -> { // Capsule
                            if (!twoPanePreview) {
                                item {
                                    capsulePreviewBlock()
                                }
                                item { Spacer(modifier = Modifier.height(16.dp)) }
                            }
                            if (superIslandEnabled) {
                                item {
                                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                        SuperSwitch(
                                            title = stringResource(R.string.settings_super_island_small_progress),
                                            summary = stringResource(R.string.settings_super_island_small_progress_desc),
                                            checked = superIslandSmallIslandShowProgressBar,
                                            modifier = settingModifier("key_super_island_small_island_show_progress_bar"),
                                            onCheckedChange = {
                                                superIslandSmallIslandShowProgressBar = it
                                                viewModel.dispatch(
                                                    CustomSettingsAction.SetSuperIslandSmallIslandShowProgressBar(it)
                                                )
                                            }
                                        )
                                        if (superIslandRightIslandProgressLabEnabled) {
                                            SuperSwitch(
                                                title = stringResource(R.string.settings_super_island_right_progress),
                                                summary = stringResource(R.string.settings_super_island_right_progress_desc),
                                                checked = superIslandCollapsedRightProgressRing,
                                                modifier = settingModifier("key_super_island_collapsed_right_progress_ring"),
                                                onCheckedChange = {
                                                    superIslandCollapsedRightProgressRing = it
                                                    viewModel.dispatch(
                                                        CustomSettingsAction.SetSuperIslandCollapsedRightProgressRing(it)
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                                item { Spacer(modifier = Modifier.height(16.dp)) }
                            }
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    SuperSwitch(
                                        title = stringResource(R.string.settings_disable_scrolling),
                                        summary = stringResource(R.string.settings_disable_scrolling_desc),
                                        checked = disableScrolling,
                                        modifier = settingModifier("key_disable_scrolling"),
                                        onCheckedChange = {
                                            disableScrolling = it
                                            viewModel.dispatch(CustomSettingsAction.SetDisableScrolling(it))
                                        }
                                    )
                                    val lyricTextModes = LyricTextDisplayMode.values
                                    val lyricTextModeLabels = listOf(
                                        stringResource(R.string.lyric_text_display_mode_lyric),
                                        stringResource(R.string.lyric_text_display_mode_translation),
                                        stringResource(R.string.lyric_text_display_mode_romanization)
                                    )
                                    val currentLyricTextModeIndex = lyricTextModes.indexOf(lyricTextDisplayMode).takeIf { it >= 0 } ?: 0

                                    SuperDropdown(
                                        title = stringResource(R.string.settings_lyric_text_display_mode),
                                        summary = stringResource(R.string.settings_lyric_text_display_mode_desc),
                                        items = lyricTextModeLabels,
                                        selectedIndex = currentLyricTextModeIndex,
                                        modifier = settingModifier("key_lyric_text_display_mode"),
                                        onSelectedIndexChange = { index ->
                                            lyricTextDisplayMode = lyricTextModes[index]
                                            viewModel.dispatch(CustomSettingsAction.SetLyricTextDisplayMode(lyricTextDisplayMode))
                                        }
                                    )
                                    if (RomUtils.getRomType() == "OneUI") {
                                        val oneUiColorModes = OneUiCapsuleColorMode.values
                                        val oneUiColorModeLabels = listOf(
                                            stringResource(R.string.oneui_capsule_color_mode_black),
                                            stringResource(R.string.oneui_capsule_color_mode_transparent),
                                            stringResource(R.string.oneui_capsule_color_mode_translucent_black),
                                            stringResource(R.string.oneui_capsule_color_mode_album)
                                        )
                                        val currentModeIndex = oneUiColorModes.indexOf(oneuiCapsuleColorMode).takeIf { it >= 0 } ?: 0

                                        SuperDropdown(
                                            title = stringResource(R.string.settings_oneui_capsule_color),
                                            items = oneUiColorModeLabels,
                                            selectedIndex = currentModeIndex,
                                            modifier = settingModifier("key_oneui_capsule_color"),
                                            onSelectedIndexChange = { index ->
                                                val newMode = oneUiColorModes[index]
                                                oneuiCapsuleColorMode = newMode
                                                viewModel.dispatch(CustomSettingsAction.SetOneUiCapsuleColorMode(newMode))
                                            }
                                        )
                                    }
                                    if (isLiveUpdateSupported &&
                                        effectiveCapsuleRenderMode == CapsuleRenderMode.LIVE_UPDATE &&
                                        liveUpdateTextLimitsLabEnabled
                                    ) {
                                        MiuixSuperIslandTextLimitSlider(
                                            title = stringResource(R.string.settings_live_update_text_limit),
                                            value = liveUpdateTextChars.coerceIn(
                                                LiveUpdateTextLimitConfig.MIN_CHARS..
                                                    LiveUpdateTextLimitConfig.MAX_CHARS
                                            ),
                                            valueRange = LiveUpdateTextLimitConfig.MIN_CHARS..
                                                LiveUpdateTextLimitConfig.MAX_CHARS,
                                            onValueChange = { value ->
                                                liveUpdateTextChars = value
                                                viewModel.dispatch(CustomSettingsAction.SetLiveUpdateTextLimit(value))
                                            }
                                        )
                                    }
                                    if (isHyperOs) {
                                        if (isLiveUpdateSupported) {
                                            val capsuleModeItems = buildList {
                                                add(CapsuleRenderMode.LIVE_UPDATE to stringResource(R.string.capsule_mode_live_update))
                                                add(CapsuleRenderMode.XIAOMI_SUPER_ISLAND to stringResource(R.string.capsule_mode_super_island))
                                            }
                                            val capsuleModes = capsuleModeItems.map { it.first }
                                            val capsuleModeLabels = capsuleModeItems.map { it.second }
                                            val currentCapsuleModeIndex =
                                                capsuleModes.indexOf(effectiveCapsuleRenderMode).takeIf { it >= 0 } ?: 0

                                            SuperDropdown(
                                                title = stringResource(R.string.settings_capsule_mode),
                                                items = capsuleModeLabels,
                                                selectedIndex = currentCapsuleModeIndex,
                                                modifier = settingModifier("key_capsule_mode"),
                                                onSelectedIndexChange = { index ->
                                                    setCapsuleRenderMode(capsuleModes[index])
                                                }
                                            )
                                        }
                                        if (islandStyleCapsuleEnabled) {
                                            val lyricModeItems = buildList {
                                                add(Triple("standard", R.string.super_island_lyric_mode_standard, R.string.super_island_lyric_mode_standard_desc))
                                                add(Triple("full", R.string.super_island_lyric_mode_full, R.string.super_island_lyric_mode_full_desc))
                                            }
                                            val currentLyricModeItem = lyricModeItems.firstOrNull { it.first == superIslandLyricMode }
                                                ?: lyricModeItems.first()
                                            if (currentLyricModeItem.first != superIslandLyricMode) {
                                                superIslandLyricMode = currentLyricModeItem.first
                                                viewModel.dispatch(CustomSettingsAction.SetSuperIslandLyricMode(currentLyricModeItem.first))
                                            }

                                            SuperDropdown(
                                                title = stringResource(R.string.settings_super_island_lyric_mode),
                                                modifier = settingModifier("key_super_island_lyric_mode"),
                                                entry = DropdownEntry(
                                                    items = lyricModeItems.map { (modeId, nameId, descId) ->
                                                        DropdownItem(
                                                            text = stringResource(nameId),
                                                            summary = stringResource(descId),
                                                            selected = superIslandLyricMode == modeId,
                                                            onClick = {
                                                                superIslandLyricMode = modeId
                                                                viewModel.dispatch(CustomSettingsAction.SetSuperIslandLyricMode(modeId))
                                                            }
                                                        )
                                                    }
                                                )
                                            )

                                            if (superIslandLyricMode == "full") {
                                                SuperSwitch(
                                                    title = stringResource(R.string.settings_super_island_full_lyric_show_left_cover),
                                                    summary = stringResource(R.string.settings_super_island_full_lyric_show_left_cover_desc),
                                                    checked = superIslandFullLyricShowLeftCover,
                                                    modifier = settingModifier("key_super_island_show_left_cover"),
                                                    onCheckedChange = {
                                                        superIslandFullLyricShowLeftCover = it
                                                        viewModel.dispatch(CustomSettingsAction.SetSuperIslandFullLyricShowLeftCover(it))
                                                    }
                                                )
                                            }

                                            if (superIslandLyricMode == "standard") {
                                                SuperSwitch(
                                                    title = stringResource(R.string.settings_super_island_standard_show_left_cover),
                                                    summary = stringResource(R.string.settings_super_island_standard_show_left_cover_desc),
                                                    checked = superIslandStandardShowLeftCover,
                                                    modifier = settingModifier("key_super_island_show_left_cover"),
                                                    onCheckedChange = {
                                                        superIslandStandardShowLeftCover = it
                                                        viewModel.dispatch(CustomSettingsAction.SetSuperIslandStandardShowLeftCover(it))
                                                    }
                                                )
                                            }

                                            SuperArrow(
                                                title = stringResource(R.string.right_calibration_title),
                                                summary = stringResource(R.string.right_calibration_summary),
                                                modifier = settingModifier("key_super_island_right_calibration"),
                                                onClick = { showRightCalibration = true }
                                            )
                                            if (superIslandTextLimitsLabEnabled) {
                                                val rightRange = SuperIslandTextLimitConfig.RIGHT_MIN_CHARS..
                                                    SuperIslandTextLimitConfig.rightMaxChars(superIslandRelaxedTextLimitsLabEnabled)
                                                RightManualLimitSetting(miuix = true,
                                                    value = superIslandRightTextChars.coerceIn(rightRange), onValueChange = { value ->
                                                    superIslandRightTextChars = value
                                                    viewModel.dispatch(CustomSettingsAction.SetSuperIslandTextLimit(SuperIslandTextLimitConfig.KEY_RIGHT_CHARS, value))
                                                }) { onChange, summary ->
                                                    MiuixSuperIslandTextLimitSlider(
                                                        title = stringResource(R.string.settings_super_island_right_text_limit),
                                                        value = superIslandRightTextChars.coerceIn(rightRange),
                                                        valueRange = rightRange,
                                                        summary = summary,
                                                        onValueChange = onChange
                                                    )
                                                }

                                                if (superIslandLyricMode == "full") {
                                                    val leftValue = when {
                                                        superIslandFullLyricShowLeftCover -> superIslandLeftWithCoverTextChars
                                                        else -> superIslandLeftNoCoverTextChars
                                                    }
                                                    val leftRange = when {
                                                        superIslandFullLyricShowLeftCover -> SuperIslandTextLimitConfig.LEFT_WITH_COVER_MIN_CHARS..
                                                            SuperIslandTextLimitConfig.leftWithCoverMaxChars(superIslandRelaxedTextLimitsLabEnabled)
                                                        else -> SuperIslandTextLimitConfig.LEFT_NO_COVER_MIN_CHARS..
                                                            SuperIslandTextLimitConfig.leftNoCoverMaxChars(superIslandRelaxedTextLimitsLabEnabled)
                                                    }
                                                    val leftKey = when {
                                                        superIslandFullLyricShowLeftCover -> SuperIslandTextLimitConfig.KEY_LEFT_WITH_COVER_CHARS
                                                        else -> SuperIslandTextLimitConfig.KEY_LEFT_NO_COVER_CHARS
                                                    }
                                                    MiuixSuperIslandTextLimitSlider(
                                                        title = stringResource(R.string.settings_super_island_left_text_limit),
                                                        value = leftValue.coerceIn(leftRange),
                                                        valueRange = leftRange,
                                                        onValueChange = { value ->
                                                            if (superIslandFullLyricShowLeftCover) {
                                                                superIslandLeftWithCoverTextChars = value
                                                            } else {
                                                                superIslandLeftNoCoverTextChars = value
                                                            }
                                                            viewModel.dispatch(CustomSettingsAction.SetSuperIslandTextLimit(leftKey, value))
                                                        }
                                                    )
                                                }
                                            }

                                            SuperSwitch(
                                                title = stringResource(R.string.settings_super_island_colorize),
                                                summary = stringResource(R.string.settings_super_island_colorize_desc),
                                                checked = superIslandTextColorEnabled,
                                                modifier = settingModifier("key_super_island_colorize"),
                                                onCheckedChange = { enabled ->
                                                    if (!enabled && superIslandColorEditing) {
                                                        superIslandCustomColor = superIslandColorSnapshot
                                                        superIslandColorEditing = false
                                                    }
                                                    val newSource = if (enabled && superIslandColorSource == SuperIslandColorSource.OFF) {
                                                        SuperIslandColorSource.ALBUM_ART_SMART
                                                    } else {
                                                        superIslandColorSource
                                                    }
                                                    superIslandColorSource = newSource
                                                    superIslandTextColorEnabled = enabled
                                                    viewModel.dispatch(CustomSettingsAction.SetSuperIslandColorSource(newSource))
                                                }
                                            )

                                            if (superIslandTextColorEnabled) {
                                                val colorSourceOptions = listOf(
                                                    Triple(
                                                        SuperIslandColorSource.ALBUM_ART,
                                                        R.string.settings_super_island_color_source_album_art,
                                                        R.string.settings_super_island_color_source_album_art_desc
                                                    ),
                                                    Triple(
                                                        SuperIslandColorSource.ALBUM_ART_SMART,
                                                        R.string.settings_super_island_color_source_album_art_smart,
                                                        R.string.settings_super_island_color_source_album_art_smart_desc
                                                    ),
                                                    Triple(
                                                        SuperIslandColorSource.CUSTOM,
                                                        R.string.settings_super_island_color_source_custom,
                                                        R.string.settings_super_island_color_source_custom_desc
                                                    )
                                                )
                                                val colorSources = colorSourceOptions.map { it.first }
                                                val colorSourceLabels = colorSourceOptions.map { stringResource(it.second) }
                                                val currentColorSourceIndex =
                                                    colorSources.indexOf(superIslandColorSource).takeIf { it >= 0 } ?: 0

                                                SuperDropdown(
                                                    title = stringResource(R.string.settings_super_island_color_source),
                                                    summary = stringResource(R.string.settings_super_island_color_source_desc),
                                                    modifier = settingModifier("key_super_island_color_source"),
                                                    entry = DropdownEntry(
                                                        items = colorSourceOptions.map { (mode, nameId, descId) ->
                                                            DropdownItem(
                                                                text = stringResource(nameId),
                                                                summary = stringResource(descId),
                                                                selected = superIslandColorSource == mode,
                                                                onClick = {
                                                                    if (superIslandColorEditing) {
                                                                        superIslandCustomColor = superIslandColorSnapshot
                                                                        superIslandColorEditing = false
                                                                    }
                                                                    superIslandColorSource = mode
                                                                    viewModel.dispatch(CustomSettingsAction.SetSuperIslandColorSource(mode))
                                                                }
                                                            )
                                                        }
                                                    )
                                                )
                                            }

                                            if (superIslandColorSource == SuperIslandColorSource.CUSTOM) {
                                                MiuixEditableColorSection(
                                                    title = stringResource(R.string.settings_super_island_custom_color),
                                                    color = superIslandCustomColor,
                                                    isEditing = superIslandColorEditing,
                                                    defaultActionText = stringResource(R.string.settings_color_default),
                                                    onStartEditing = {
                                                        superIslandColorSnapshot = superIslandCustomColor
                                                        superIslandColorEditing = true
                                                    },
                                                    onColorChanged = { color ->
                                                        superIslandCustomColor = color
                                                    },
                                                    onApply = {
                                                        viewModel.dispatch(CustomSettingsAction.SetSuperIslandCustomColor(superIslandCustomColor.toArgb()))
                                                        superIslandColorEditing = false
                                                    },
                                                    onCancel = {
                                                        superIslandCustomColor = superIslandColorSnapshot
                                                        superIslandColorEditing = false
                                                    },
                                                    onUseDefault = {
                                                        val defaultColor = Color(SuperIslandColorSource.DEFAULT_CUSTOM_COLOR)
                                                        superIslandCustomColor = defaultColor
                                                        superIslandColorSnapshot = defaultColor
                                                        viewModel.dispatch(CustomSettingsAction.SetSuperIslandCustomColor(defaultColor.toArgb()))
                                                        superIslandColorEditing = false
                                                    }
                                                )
                                            }

                                            SuperSwitch(
                                                title = stringResource(R.string.settings_super_island_share),
                                                summary = stringResource(R.string.settings_super_island_share_desc),
                                                checked = superIslandShareEnabled,
                                                modifier = settingModifier("key_super_island_share"),
                                                onCheckedChange = {
                                                    superIslandShareEnabled = it
                                                    viewModel.dispatch(CustomSettingsAction.SetSuperIslandShareEnabled(it))
                                                }
                                            )

                                            if (superIslandShareEnabled) {
                                                val shareFormats = listOf("format_1", "format_2", "format_3")
                                                val shareFormatNames = listOf(
                                                    stringResource(R.string.share_format_1),
                                                    stringResource(R.string.share_format_2),
                                                    stringResource(R.string.share_format_3)
                                                )
                                                val currentFormatIndex = shareFormats.indexOf(superIslandShareFormat).takeIf { it >= 0 } ?: 0

                                                SuperDropdown(
                                                    title = stringResource(R.string.settings_super_island_share_format),
                                                    items = shareFormatNames,
                                                    selectedIndex = currentFormatIndex,
                                                    modifier = settingModifier("key_super_island_share_format"),
                                                    onSelectedIndexChange = { index ->
                                                        val newFormat = shareFormats[index]
                                                        superIslandShareFormat = newFormat
                                                        viewModel.dispatch(CustomSettingsAction.SetSuperIslandShareFormat(newFormat))
                                                    }
                                                )
                                            }

                                            val currentBlockXmsfDurationText = stringResource(
                                                R.string.settings_block_xmsf_duration_value,
                                                blockXmsfCustomDurationMs
                                            )
                                            val bypassOptions = listOf(
                                                Triple(
                                                    XmsfBypassMode.DISABLED,
                                                    stringResource(R.string.settings_block_xmsf_mode_disabled),
                                                    stringResource(R.string.settings_block_xmsf_mode_disabled_desc)
                                                ),
                                                Triple(
                                                    XmsfBypassMode.STANDARD,
                                                    stringResource(R.string.settings_block_xmsf_mode_standard),
                                                    stringResource(R.string.settings_block_xmsf_mode_standard_desc)
                                                ),
                                                Triple(
                                                    XmsfBypassMode.CUSTOM,
                                                    stringResource(R.string.settings_block_xmsf_mode_custom),
                                                    stringResource(R.string.settings_block_xmsf_mode_custom_desc)
                                                ),
                                                Triple(
                                                    XmsfBypassMode.AGGRESSIVE,
                                                    stringResource(R.string.settings_block_xmsf_mode_aggressive),
                                                    stringResource(R.string.settings_block_xmsf_mode_aggressive_desc)
                                                )
                                            )

                                            SuperDropdown(
                                                title = stringResource(R.string.settings_block_xmsf_mode),
                                                summary = stringResource(R.string.settings_block_xmsf_mode_desc),
                                                modifier = settingModifier("key_block_xmsf"),
                                                entry = DropdownEntry(
                                                    items = bypassOptions.map { (mode, label, summary) ->
                                                        DropdownItem(
                                                            text = label,
                                                            summary = summary,
                                                            selected = blockXmsfMode == mode,
                                                            onClick = {
                                                                if (mode == XmsfBypassMode.DISABLED) {
                                                                    blockXmsfMode = mode
                                                                    viewModel.dispatch(CustomSettingsAction.SetXmsfBypassMode(mode))
                                                                } else {
                                                                    scope.launch {
                                                                        try {
                                                                            com.example.islandlyrics.integration.shizuku.requireShizukuPermissionGranted {
                                                                                blockXmsfMode = mode
                                                                                viewModel.dispatch(CustomSettingsAction.SetXmsfBypassMode(mode))
                                                                            }
                                                                        } catch (_: Exception) {
                                                                            Toast.makeText(context, "Shizuku permission required", Toast.LENGTH_LONG).show()
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        )
                                                    }
                                                )
                                            )
                                            if (blockXmsfMode == XmsfBypassMode.CUSTOM) {
                                                MiuixXmsfBypassDurationSlider(
                                                    title = stringResource(R.string.settings_block_xmsf_custom_duration),
                                                    summary = stringResource(R.string.settings_block_xmsf_custom_duration_desc),
                                                    warning = stringResource(R.string.settings_block_xmsf_custom_duration_warning),
                                                    value = blockXmsfCustomDurationMs,
                                                    onValueChange = { newDurationMs ->
                                                        blockXmsfCustomDurationMs = newDurationMs
                                                        viewModel.dispatch(CustomSettingsAction.SetXmsfCustomDurationMs(newDurationMs))
                                                    }
                                                )
                                            }

                                        }
                                    }
                                    if (isLiveUpdateSupported && !superIslandEnabled) {
                                        val iconStyles = buildList {
                                            add("disabled")
                                            add("advanced")
                                            add("album_art")
                                        }
                                        val iconStyleNames = buildList {
                                            add(stringResource(R.string.icon_style_classic))
                                            add(stringResource(R.string.icon_style_advanced))
                                            add(stringResource(R.string.icon_style_album_art))
                                        }
                                        val currentIconIndex = iconStyles.indexOf(iconStyle).takeIf { it >= 0 } ?: 0
                                        
                                        SuperDropdown(
                                            title = stringResource(R.string.settings_icon_style),
                                            items = iconStyleNames,
                                            selectedIndex = currentIconIndex,
                                            modifier = settingModifier("key_icon_style"),
                                            onSelectedIndexChange = { index ->
                                                val newStyle = iconStyles[index]
                                                iconStyle = newStyle
                                                viewModel.dispatch(CustomSettingsAction.SetDynamicIconStyle(newStyle))
                                            }
                                        )
                                    }
                                }
                            }
                            item {
                                MiuixLookingForOtherSettings(
                                    links = listOf(
                                        OtherSettingLink(
                                            titleRes = R.string.tab_notification,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                                tab = CustomSettingsTab.NOTIFICATION
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.tab_app_ui,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.APP_UI
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.settings_floating_lyrics,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.DESKTOP_LYRICS
                                            )
                                        )
                                    ),
                                    onNavigate = handleNavigate,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }
                        CustomSettingsTab.NOTIFICATION -> { // Notification
                            if (!twoPanePreview) {
                                item {
                                    notificationPreviewBlock()
                                }
                                item { Spacer(modifier = Modifier.height(16.dp)) }
                            }
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    // 旧版「通知按键」仅保留给非超级岛（实时更新胶囊）使用
                                    if (!superIslandEnabled) {
                                        val actionStyles = mutableListOf("disabled", "media_controls")
                                        val actionStyleNames = mutableListOf(
                                            stringResource(R.string.settings_action_style_off),
                                            stringResource(R.string.settings_action_style_media)
                                        )
                                        if (isHyperOs) {
                                            actionStyles.add("miplay")
                                            actionStyleNames.add(stringResource(R.string.settings_action_style_miplay))
                                        }
                                        val currentActionIndex = actionStyles.indexOf(actionStyle).takeIf { it >= 0 } ?: 0

                                        SuperDropdown(
                                            title = stringResource(R.string.settings_notification_actions),
                                            items = actionStyleNames,
                                            selectedIndex = currentActionIndex,
                                            modifier = settingModifier("key_notification_actions"),
                                            onSelectedIndexChange = { index ->
                                                val newStyle = actionStyles[index]
                                                actionStyle = newStyle
                                                viewModel.dispatch(CustomSettingsAction.SetNotificationActionsStyle(newStyle))
                                            }
                                        )

                                        // 显示进度条（实时更新胶囊）
                                        SuperSwitch(
                                            title = stringResource(R.string.settings_live_update_show_progress_bar),
                                            summary = stringResource(R.string.settings_live_update_show_progress_bar_desc),
                                            checked = liveUpdateShowProgressBar,
                                            modifier = settingModifier("key_live_update_show_progress_bar"),
                                            onCheckedChange = {
                                                liveUpdateShowProgressBar = it
                                                viewModel.dispatch(CustomSettingsAction.SetLiveUpdateShowProgressBar(it))
                                            }
                                        )

                                        // 进度条颜色（实时更新胶囊保留原逻辑，仅在显示进度条时可见）
                                        if (liveUpdateShowProgressBar && (actionStyle == "disabled" || actionStyle == "media_controls")) {
                                            SuperSwitch(
                                                title = stringResource(R.string.settings_progress_color),
                                                summary = stringResource(R.string.settings_progress_color_desc),
                                                checked = progressColorEnabled,
                                                modifier = settingModifier("key_progress_color"),
                                                onCheckedChange = {
                                                    progressColorEnabled = it
                                                    viewModel.dispatch(CustomSettingsAction.SetProgressColorEnabled(it))
                                                }
                                            )
                                        }
                                    }

                                    if (superIslandEnabled) {
                                        // 1. 通知样式（通知页最上面）
                                        val notificationStyles = buildList {
                                            add(LabFeatureManager.SUPER_ISLAND_STYLE_STANDARD)
                                            if (superIslandAdvancedStyleLabEnabled) {
                                                add(LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED)
                                                add(LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED_LYRICS_DUAL)
                                            }
                                        }
                                        val notificationStyleNames = notificationStyles.map { style ->
                                            when (style) {
                                                LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED -> stringResource(R.string.super_island_notification_style_advanced_beta)
                                                LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED_LYRICS_DUAL -> stringResource(R.string.super_island_notification_style_advanced_lyrics_dual)
                                                else -> stringResource(R.string.super_island_notification_style_standard)
                                            }
                                        }
                                        val currentNotificationStyleIndex = notificationStyles.indexOf(superIslandNotificationStyle).takeIf { it >= 0 } ?: 0

                                        SuperDropdown(
                                            title = stringResource(R.string.settings_super_island_notification_style),
                                            items = notificationStyleNames,
                                            selectedIndex = currentNotificationStyleIndex,
                                            modifier = settingModifier("key_super_island_notification_style"),
                                            onSelectedIndexChange = { index ->
                                                val newStyle = notificationStyles[index]
                                                superIslandNotificationStyle = newStyle
                                                viewModel.dispatch(CustomSettingsAction.SetSuperIslandNotificationStyle(newStyle))
                                            }
                                        )



                                        // 第二行内容（高级双行歌词样式专属）
                                        if (superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED_LYRICS_DUAL) {
                                            val dualLineModes = SuperIslandDualLineMode.values
                                            val dualLineModeNames = dualLineModes.map { mode ->
                                                when (mode) {
                                                    SuperIslandDualLineMode.NEXT_LYRIC -> stringResource(R.string.super_island_dual_line_mode_next_lyric)
                                                    SuperIslandDualLineMode.ROMANIZATION -> stringResource(R.string.super_island_dual_line_mode_romanization)
                                                    else -> stringResource(R.string.super_island_dual_line_mode_translation)
                                                }
                                            }
                                            val currentDualLineModeIndex = dualLineModes.indexOf(superIslandDualLineMode).takeIf { it >= 0 } ?: 0

                                            SuperDropdown(
                                                title = stringResource(R.string.settings_super_island_dual_line_mode),
                                                summary = stringResource(R.string.settings_super_island_dual_line_mode_desc),
                                                items = dualLineModeNames,
                                                selectedIndex = currentDualLineModeIndex,
                                                modifier = settingModifier("key_super_island_dual_line_mode"),
                                                onSelectedIndexChange = { index ->
                                                    val newMode = dualLineModes[index]
                                                    superIslandDualLineMode = newMode
                                                    viewModel.dispatch(CustomSettingsAction.SetSuperIslandDualLineMode(newMode))
                                                }
                                            )
                                        }

                                        // 3. 播放按键布局（仅标准样式时显示）
                                        if (superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_STANDARD) {
                                            val buttonLayoutItems = listOfNotNull(
                                                Triple(
                                                    "no_button",
                                                    stringResource(R.string.super_island_media_button_layout_none),
                                                    stringResource(R.string.super_island_media_button_layout_none_desc)
                                                ),
                                                if (superIslandTemplate18LabEnabled) Triple(
                                                    "single_button",
                                                    stringResource(R.string.super_island_media_button_layout_single),
                                                    stringResource(R.string.super_island_media_button_layout_single_desc)
                                                ) else null,
                                                Triple(
                                                    "two_button",
                                                    stringResource(R.string.super_island_media_button_layout_two),
                                                    stringResource(R.string.super_island_media_button_layout_two_desc)
                                                ),
                                                Triple(
                                                    "three_button",
                                                    stringResource(R.string.super_island_media_button_layout_three),
                                                    stringResource(R.string.super_island_media_button_layout_three_desc)
                                                )
                                            )

                                            SuperDropdown(
                                                title = stringResource(R.string.settings_super_island_media_button_layout),
                                                modifier = settingModifier("key_super_island_media_button_layout"),
                                                entry = DropdownEntry(
                                                    items = buttonLayoutItems.map { (layoutId, name, desc) ->
                                                        DropdownItem(
                                                            text = name,
                                                            summary = desc,
                                                            selected = superIslandMediaButtonLayout == layoutId,
                                                            onClick = {
                                                                superIslandMediaButtonLayout = layoutId
                                                                viewModel.dispatch(CustomSettingsAction.SetSuperIslandMediaButtonLayout(layoutId))
                                                            }
                                                        )
                                                    }
                                                )
                                            )
                                        }

                                        if (superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_STANDARD &&
                                            superIslandMediaButtonLayout == "single_button"
                                        ) {
                                            val template18ModeLabels = superIslandTemplate18TextModes
                                                .mapNotNull { SuperIslandTemplate18TextMode.from(it) }
                                                .map { stringResource(it.titleRes) }
                                            val template18ModesLabel = template18ModeLabels.joinToString(" / ")
                                            SuperArrow(
                                                title = stringResource(R.string.settings_super_island_template18_text_modes),
                                                summary = template18ModesLabel,
                                                modifier = settingModifier("key_super_island_template18_text_modes"),
                                                onClick = { showTemplate18TextModeDialog = true }
                                            )

                                            val actionOptions = SuperIslandTemplate18ButtonAction.entries
                                            val actionNames = actionOptions.map { stringResource(it.titleRes) }
                                            val selectedActionIndex = actionOptions.indexOf(
                                                SuperIslandTemplate18ButtonAction.from(superIslandTemplate18ButtonAction)
                                            ).coerceAtLeast(0)
                                            SuperDropdown(
                                                title = stringResource(R.string.settings_super_island_template18_button_action),
                                                items = actionNames,
                                                selectedIndex = selectedActionIndex,
                                                modifier = settingModifier("key_super_island_template18_button_action"),
                                                onSelectedIndexChange = { index ->
                                                    val action = actionOptions[index]
                                                    superIslandTemplate18ButtonAction = action.preferenceValue
                                                    viewModel.dispatch(
                                                        CustomSettingsAction.SetSuperIslandTemplate18ButtonAction(action.preferenceValue)
                                                    )
                                                }
                                            )
                                        }

                                        // 4. 显示进度条（仅标准样式 + 无按键时出现）
                                        if (superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_STANDARD &&
                                            superIslandMediaButtonLayout == "no_button"
                                        ) {
                                            SuperSwitch(
                                                title = stringResource(R.string.settings_super_island_show_progress_bar),
                                                summary = stringResource(R.string.settings_super_island_show_progress_bar_desc),
                                                checked = superIslandShowProgressBar,
                                                modifier = settingModifier("key_super_island_show_progress_bar"),
                                                onCheckedChange = {
                                                    superIslandShowProgressBar = it
                                                    viewModel.dispatch(CustomSettingsAction.SetSuperIslandShowProgressBar(it))
                                                }
                                            )
                                        }

                                        // 5. 显示模式：仅模板2（标准样式 + 无按键 + 不显示进度条）时显示
                                        if (effectiveActionStyle == "template2") {
                                            val secondaryModesLabel = secondaryTextModes.mapNotNull { mode ->
                                                when (mode) {
                                                    SuperIslandSecondaryTextMode.NEXT_LYRIC.preferenceValue ->
                                                        stringResource(R.string.super_island_secondary_text_next_lyric)
                                                    SuperIslandSecondaryTextMode.ROMANIZATION.preferenceValue ->
                                                        stringResource(R.string.super_island_secondary_text_romanization)
                                                    else ->
                                                        stringResource(R.string.super_island_secondary_text_translation)
                                                }
                                            }.joinToString(" / ")

                                            SuperArrow(
                                                title = stringResource(R.string.settings_super_island_secondary_text_mode),
                                                summary = stringResource(
                                                    R.string.settings_super_island_secondary_text_mode_summary,
                                                    secondaryModesLabel.ifEmpty {
                                                        stringResource(R.string.super_island_secondary_text_next_lyric)
                                                    }
                                                ),
                                                modifier = settingModifier("key_super_island_secondary_text_mode"),
                                                onClick = { showSecondaryTextModeDialog = true }
                                            )
                                        }

                                        // 6. 进度条颜色（高级样式始终显示；标准样式在进度可见时显示）
                                        if ((superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED ||
                                                superIslandNotificationStyle == LabFeatureManager.SUPER_ISLAND_STYLE_ADVANCED_LYRICS_DUAL) ||
                                            (superIslandShowProgressBar &&
                                                (effectiveActionStyle == "disabled" || effectiveActionStyle == "media_controls"))
                                        ) {
                                            SuperSwitch(
                                                title = stringResource(R.string.settings_progress_color),
                                                summary = stringResource(R.string.settings_progress_color_desc),
                                                checked = progressColorEnabled,
                                                modifier = settingModifier("key_progress_color"),
                                                onCheckedChange = {
                                                    progressColorEnabled = it
                                                    viewModel.dispatch(CustomSettingsAction.SetProgressColorEnabled(it))
                                                }
                                            )
                                        }

                                        // 7. 模板2识别图形组件来源（标准样式 + 无按键 + 隐藏进度条时生效）
                                        if (effectiveActionStyle == "template2") {
                                            val picSourceItems = listOf(
                                                Triple(
                                                    SuperIslandTemplate2PicSource.ALBUM_ART.preferenceValue,
                                                    stringResource(R.string.super_island_template2_pic_album_art),
                                                    stringResource(R.string.super_island_template2_pic_album_art_desc)
                                                ),
                                                Triple(
                                                    SuperIslandTemplate2PicSource.PLAYING_APP.preferenceValue,
                                                    stringResource(R.string.super_island_template2_pic_playing_app),
                                                    stringResource(R.string.super_island_template2_pic_playing_app_desc)
                                                ),
                                                Triple(
                                                    SuperIslandTemplate2PicSource.APP_ICON.preferenceValue,
                                                    stringResource(R.string.super_island_template2_pic_app_icon),
                                                    stringResource(R.string.super_island_template2_pic_app_icon_desc)
                                                ),
                                                Triple(
                                                    SuperIslandTemplate2PicSource.CUSTOM.preferenceValue,
                                                    stringResource(R.string.super_island_template2_pic_custom),
                                                    stringResource(R.string.super_island_template2_pic_custom_desc)
                                                )
                                            )

                                            SuperDropdown(
                                                title = stringResource(R.string.settings_super_island_template2_pic_source),
                                                modifier = settingModifier("key_super_island_template2_pic_source"),
                                                entry = DropdownEntry(
                                                    items = picSourceItems.map { (sourceId, name, desc) ->
                                                        DropdownItem(
                                                            text = name,
                                                            summary = desc,
                                                            selected = template2PicSource == sourceId,
                                                            onClick = {
                                                                template2PicSource = sourceId
                                                                viewModel.dispatch(CustomSettingsAction.SetSuperIslandTemplate2PicSource(sourceId))
                                                            }
                                                        )
                                                    }
                                                )
                                            )

                                            if (template2PicSource == SuperIslandTemplate2PicSource.CUSTOM.preferenceValue) {
                                                SuperArrow(
                                                    title = stringResource(R.string.settings_super_island_template2_pic_custom_pick),
                                                    summary = template2CustomPicUri
                                                        ?: stringResource(R.string.settings_super_island_template2_pic_custom_none),
                                                    modifier = settingModifier("key_super_island_template2_pic_custom_pick"),
                                                    onClick = { template2PicPickerLauncher.launch(arrayOf("image/*")) }
                                                )
                                            }
                                        }
                                    }

                                    SuperSwitch(
                                        title = stringResource(R.string.settings_lock_screen_hide_notification),
                                        summary = stringResource(R.string.settings_lock_screen_hide_notification_desc),
                                        checked = lockScreenHideNotification,
                                        modifier = settingModifier("key_lock_screen_hide_notification"),
                                        onCheckedChange = {
                                            lockScreenHideNotification = it
                                            viewModel.dispatch(CustomSettingsAction.SetLockScreenHideNotification(it))
                                        }
                                    )

                                    val clickStyleItems = listOf(
                                        Triple("default",
                                            stringResource(R.string.settings_click_action_default),
                                            stringResource(R.string.settings_click_action_default_desc)),
                                        Triple("media_controls",
                                            stringResource(R.string.settings_click_action_media),
                                            stringResource(R.string.settings_click_action_media_desc)),
                                        Triple("open_playing_app",
                                            stringResource(R.string.settings_click_action_open_playing_app),
                                            stringResource(R.string.settings_click_action_open_playing_app_desc))
                                    )

                                    SuperDropdown(
                                        title = stringResource(R.string.settings_click_action_title),
                                        modifier = settingModifier("key_click_action"),
                                        entry = DropdownEntry(
                                            items = clickStyleItems.map { (styleId, name, desc) ->
                                                DropdownItem(
                                                    text = name,
                                                    summary = desc,
                                                    selected = notificationClickStyle == styleId,
                                                    onClick = {
                                                        notificationClickStyle = styleId
                                                        viewModel.dispatch(CustomSettingsAction.SetNotificationClickStyle(styleId))
                                                    }
                                                )
                                            }
                                        )
                                    )

                                    val delayOptions = listOf(0L, 1000L, 3000L, 5000L)
                                    val delayNames = listOf(
                                        stringResource(R.string.dismiss_delay_immediate),
                                        stringResource(R.string.dismiss_delay_1s),
                                        stringResource(R.string.dismiss_delay_3s),
                                        stringResource(R.string.dismiss_delay_5s)
                                    )
                                    val currentDelayIndex = delayOptions.indexOf(dismissDelay).takeIf { it >= 0 } ?: 0

                                    SuperDropdown(
                                        title = stringResource(R.string.settings_dismiss_delay_title),
                                        items = delayNames,
                                        selectedIndex = currentDelayIndex,
                                        modifier = settingModifier("key_dismiss_delay"),
                                        onSelectedIndexChange = { index ->
                                            val newDelay = delayOptions[index]
                                            dismissDelay = newDelay
                                            viewModel.dispatch(CustomSettingsAction.SetDismissDelay(newDelay))
                                        }
                                    )
                                }
                            }
                            item {
                                MiuixLookingForOtherSettings(
                                    links = listOf(
                                        OtherSettingLink(
                                            titleRes = R.string.tab_capsule,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                                tab = CustomSettingsTab.CAPSULE
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.tab_app_ui,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.APP_UI
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.settings_floating_lyrics,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.DESKTOP_LYRICS
                                            )
                                        )
                                    ),
                                    onNavigate = handleNavigate,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }
                        CustomSettingsTab.APP_UI -> { // App UI
                            // ═══ 1. Appearance & Theme ═══
                            item {
                                MiuixThemeModeSelector(
                                    isDark = previewIsDarkTheme,
                                    onSelectDark = ::selectManualTheme,
                                    modifier = Modifier
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                                        .then(settingModifier("key_theme_dark_mode"))
                                )
                            }
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    SuperSwitch(
                                        title = stringResource(R.string.settings_theme_follow_system),
                                        checked = uiState.followSystem,
                                        modifier = settingModifier("key_theme_follow_system"),
                                        onCheckedChange = { enabled ->
                                            if (enabled) {
                                                viewModel.dispatch(CustomSettingsAction.SetFollowSystem(true))
                                            } else {
                                                selectManualTheme(previewIsDarkTheme)
                                            }
                                        }
                                    )
                                    val usesMonetSurface = monetEnabled ||
                                        (miuixThemeColorSource == ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_CUSTOM &&
                                            customThemeGlobalTintEnabled)
                                    SuperSwitch(
                                        title = stringResource(R.string.settings_theme_pure_black),
                                        summary = stringResource(
                                            if (previewIsDarkTheme && !usesMonetSurface) {
                                                R.string.settings_theme_pure_black_miuix_default_desc
                                            } else {
                                                R.string.settings_theme_pure_black_desc
                                            }
                                        ),
                                        checked = if (usesMonetSurface) uiState.pureBlack else previewIsDarkTheme,
                                        enabled = previewIsDarkTheme && usesMonetSurface,
                                        modifier = settingModifier("key_theme_pure_black"),
                                        onCheckedChange = { viewModel.dispatch(CustomSettingsAction.SetPureBlack(it)) }
                                    )
                                    SuperSwitch(
                                        title = stringResource(R.string.settings_theme_dynamic_color),
                                        summary = stringResource(R.string.settings_theme_dynamic_color_desc),
                                        checked = monetEnabled,
                                        modifier = settingModifier("key_theme_dynamic_color"),
                                        onCheckedChange = { enabled ->
                                            monetEnabled = enabled
                                            viewModel.dispatch(CustomSettingsAction.SetDynamicColor(enabled))
                                        }
                                    )
                                    if (!monetEnabled) {
                                        val themeColorSources = listOf(
                                            ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_DEFAULT,
                                            ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_CUSTOM
                                        )
                                        val themeColorSourceLabels = listOf(
                                            stringResource(R.string.settings_theme_color_source_default),
                                            stringResource(R.string.settings_theme_color_source_custom)
                                        )
                                        val currentThemeColorSourceIndex =
                                            themeColorSources.indexOf(miuixThemeColorSource).takeIf { it >= 0 } ?: 0

                                        SuperDropdown(
                                            title = stringResource(R.string.settings_theme_color_source),
                                            items = themeColorSourceLabels,
                                            selectedIndex = currentThemeColorSourceIndex,
                                            modifier = settingModifier("key_theme_color_source"),
                                            onSelectedIndexChange = { index ->
                                                if (miuixThemeColorEditing) {
                                                    customThemeColor = miuixThemeColorSnapshot
                                                    miuixThemeColorEditing = false
                                                }
                                                miuixThemeColorSource = themeColorSources[index]
                                                viewModel.dispatch(CustomSettingsAction.SetMiuixThemeColorSource(miuixThemeColorSource))
                                            }
                                        )

                                        if (miuixThemeColorSource == ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_CUSTOM) {
                                            MiuixEditableColorSection(
                                                title = stringResource(R.string.settings_theme_custom_color),
                                                color = customThemeColor,
                                                isEditing = miuixThemeColorEditing,
                                                defaultActionText = stringResource(R.string.settings_theme_color_source_default),
                                                modifier = settingModifier("key_theme_custom_color"),
                                                onStartEditing = {
                                                    miuixThemeColorSnapshot = customThemeColor
                                                    miuixThemeColorEditing = true
                                                },
                                                onColorChanged = { color ->
                                                    customThemeColor = color
                                                },
                                                onApply = {
                                                    viewModel.dispatch(CustomSettingsAction.SetMiuixThemeCustomColor(customThemeColor.toArgb()))
                                                    miuixThemeColorEditing = false
                                                },
                                                onCancel = {
                                                    customThemeColor = miuixThemeColorSnapshot
                                                    miuixThemeColorEditing = false
                                                },
                                                onUseDefault = {
                                                    customThemeColor = miuixThemeColorSnapshot
                                                    miuixThemeColorSource = ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_DEFAULT
                                                    viewModel.dispatch(CustomSettingsAction.SetMiuixThemeColorSource(ThemeHelper.MATERIAL_THEME_COLOR_SOURCE_DEFAULT))
                                                    miuixThemeColorEditing = false
                                                }
                                            )
                                            SuperSwitch(
                                                title = stringResource(R.string.settings_theme_custom_color_global_tint),
                                                summary = stringResource(R.string.settings_theme_custom_color_global_tint_desc),
                                                checked = customThemeGlobalTintEnabled,
                                                modifier = settingModifier("key_theme_custom_color_global_tint"),
                                                onCheckedChange = { enabled ->
                                                    customThemeGlobalTintEnabled = enabled
                                                    viewModel.dispatch(CustomSettingsAction.SetMiuixThemeGlobalTintEnabled(enabled))
                                                }
                                            )
                                        }
                                    }

                                    val uiStyles = listOf(false, true)
                                    val uiStyleNames = listOf(
                                        stringResource(R.string.ui_style_material),
                                        stringResource(R.string.ui_style_miuix)
                                    )
                                    val currentUiIndex = uiStyles.indexOf(miuixEnabled).takeIf { it >= 0 } ?: 0

                                    SuperDropdown(
                                        title = stringResource(R.string.settings_app_ui_style),
                                        items = uiStyleNames,
                                        selectedIndex = currentUiIndex,
                                        modifier = settingModifier("key_app_ui_style"),
                                        onSelectedIndexChange = { index ->
                                            val newStyle = uiStyles[index]
                                            miuixEnabled = newStyle
                                            viewModel.dispatch(CustomSettingsAction.SetMiuixEnabled(newStyle))
                                            val restartIntent = Intent(context, MainActivity::class.java)
                                            restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                            context.startActivity(restartIntent)
                                            (context as? Activity)?.finish()
                                        }
                                    )
                                }
                            }

                            // ═══ 2. Visual Effects ═══
                            item { SmallTitle(text = stringResource(R.string.settings_personalization_visual_effects_header)) }
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    SuperSwitch(
                                        title = stringResource(R.string.settings_card_blur),
                                        summary = stringResource(R.string.settings_card_blur_desc),
                                        checked = cardBlurEnabled,
                                        modifier = settingModifier("key_card_blur"),
                                        onCheckedChange = {
                                            cardBlurEnabled = it
                                            viewModel.dispatch(CustomSettingsAction.SetCardBlurEnabled(it))
                                        }
                                    )
                                    if (miuixEnabled && cardBlurEnabled) {
                                        MiuixMaterialStylePreference(
                                            selectedStyle = miuixMaterialStyle,
                                            onSelectStyle = { style ->
                                                viewModel.dispatch(CustomSettingsAction.SetMiuixMaterialStyle(style))
                                            },
                                            modifier = settingModifier("key_miuix_material_style")
                                        )
                                        if (miuixMaterialStyle == MiuixMaterialStyle.FROSTED_GLASS) {
                                            SuperSwitch(
                                                title = stringResource(R.string.settings_edge_highlight_texture_title),
                                                summary = stringResource(R.string.settings_edge_highlight_texture_desc),
                                                checked = blurEdgeHighlightEnabled,
                                                modifier = settingModifier("key_edge_highlight_texture"),
                                                onCheckedChange = {
                                                    blurEdgeHighlightEnabled = it
                                                    LabFeatureManager.setMiuixBlurEdgeHighlightEnabled(context, it)
                                                }
                                            )
                                        }
                                    }
                                    if (miuixEnabled) {
                                        val softGlass = cardBlurEnabled && miuixMaterialStyle == MiuixMaterialStyle.SOFT_GLASS
                                        // NORMAL and FLOATING share the first item in soft glass mode.
                                        val navigationBarStyles = if (softGlass) {
                                            listOf(MiuixNavigationBarStyle.NORMAL, MiuixNavigationBarStyle.LIQUID)
                                        } else {
                                            MiuixNavigationBarStyle.entries
                                        }
                                        val navigationBarStyleLabels = navigationBarStyles.map { style ->
                                            stringResource(
                                                when (style) {
                                                    MiuixNavigationBarStyle.NORMAL -> if (softGlass) {
                                                        R.string.settings_visual_style_soft_glass
                                                    } else {
                                                        R.string.settings_navigation_bar_style_normal
                                                    }
                                                    MiuixNavigationBarStyle.FLOATING -> R.string.settings_navigation_bar_style_floating
                                                    MiuixNavigationBarStyle.LIQUID -> R.string.settings_navigation_bar_style_liquid
                                                }
                                            )
                                        }
                                        val currentNavigationBarStyleIndex = navigationBarStyles
                                            .indexOf(miuixNavigationBarStyle)
                                            .takeIf { it >= 0 } ?: 0
                                        SuperDropdown(
                                            title = stringResource(R.string.settings_navigation_bar_style),
                                            summary = stringResource(
                                                if (!cardBlurEnabled && miuixNavigationBarStyle == MiuixNavigationBarStyle.LIQUID) {
                                                    R.string.settings_navigation_bar_liquid_effects_off
                                                } else {
                                                    R.string.settings_navigation_bar_style_desc
                                                }
                                            ),
                                            items = navigationBarStyleLabels,
                                            selectedIndex = currentNavigationBarStyleIndex,
                                            modifier = settingModifier("key_navigation_bar_style"),
                                            onSelectedIndexChange = { index ->
                                                if (index != currentNavigationBarStyleIndex) {
                                                    val style = navigationBarStyles[index]
                                                    miuixNavigationBarStyle = style
                                                    viewModel.dispatch(CustomSettingsAction.SetMiuixNavigationBarStyle(style))
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            // ═══ 3. Gestures & Interaction ═══
                            item { SmallTitle(text = stringResource(R.string.settings_personalization_gestures_header)) }
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    SuperSwitch(
                                        title = stringResource(R.string.settings_predictive_back),
                                        summary = stringResource(R.string.settings_predictive_back_desc),
                                        checked = predictiveBackEnabled,
                                        modifier = settingModifier("key_predictive_back"),
                                        onCheckedChange = {
                                            predictiveBackEnabled = it
                                            viewModel.dispatch(CustomSettingsAction.SetPredictiveBackEnabled(it))
                                        }
                                    )
                                    val predictiveBackModes = PredictiveBackAnimationMode.options
                                    val predictiveBackModeLabels = predictiveBackModes.map { stringResource(it.labelRes) }
                                    val currentPredictiveBackModeIndex =
                                        predictiveBackModes.indexOf(predictiveBackAnimationMode).takeIf { it >= 0 } ?: 0

                                    SuperDropdown(
                                        title = stringResource(R.string.settings_predictive_back_animation_mode),
                                        summary = stringResource(R.string.settings_predictive_back_animation_mode_desc),
                                        items = predictiveBackModeLabels,
                                        selectedIndex = currentPredictiveBackModeIndex,
                                        modifier = settingModifier("key_predictive_back_animation_mode"),
                                        onSelectedIndexChange = { index ->
                                            val mode = predictiveBackModes[index]
                                            predictiveBackAnimationMode = mode
                                            viewModel.dispatch(CustomSettingsAction.SetPredictiveBackAnimationMode(mode))
                                        }
                                    )
                                    if (predictiveBackAnimationMode == PredictiveBackAnimationMode.Consistent) {
                                        val predictiveBackStyles = PredictiveBackAnimationStyle.options
                                        val predictiveBackStyleLabels = predictiveBackStyles.map { stringResource(it.labelRes) }
                                        val currentPredictiveBackStyleIndex =
                                            predictiveBackStyles.indexOf(predictiveBackAnimationStyle).takeIf { it >= 0 } ?: 0

                                        SuperDropdown(
                                            title = stringResource(R.string.settings_predictive_back_animation),
                                            summary = stringResource(R.string.settings_predictive_back_animation_desc),
                                            items = predictiveBackStyleLabels,
                                            selectedIndex = currentPredictiveBackStyleIndex,
                                            modifier = settingModifier("key_predictive_back_animation"),
                                            onSelectedIndexChange = { index ->
                                                val style = predictiveBackStyles[index]
                                                predictiveBackAnimationStyle = style
                                                viewModel.dispatch(CustomSettingsAction.SetPredictiveBackAnimationStyle(style))
                                            }
                                        )
                                    }
                                    if (miuixEnabled) {
                                        SuperSwitch(
                                            title = stringResource(R.string.settings_edge_scroll_haptic_title),
                                            summary = stringResource(R.string.settings_edge_scroll_haptic_desc),
                                            checked = scrollEndHapticEnabled,
                                            modifier = settingModifier("key_edge_scroll_haptic"),
                                            onCheckedChange = {
                                                scrollEndHapticEnabled = it
                                                LabFeatureManager.setScrollEndHapticEnabled(context, it)
                                            }
                                        )
                                    }
                                }
                            }

                            // ═══ 4. Content & Display ═══
                            item { SmallTitle(text = stringResource(R.string.settings_personalization_content_header)) }
                            item {
                                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    SuperArrow(
                                        title = stringResource(R.string.settings_home_lyric_preview_title),
                                        summary = stringResource(
                                            R.string.settings_home_lyric_preview_summary_fmt,
                                            homeLyricPreviewDisplayModes.labelForHomeLyricPreview()
                                        ),
                                        modifier = settingModifier("key_home_lyric_preview"),
                                        onClick = { showHomeLyricPreviewDialog = true }
                                    )
                                    MiuixHomeColorSettings(
                                        prefs = prefs,
                                        settingModifier = { settingModifier(it) },
                                    )
                                }
                            }
                            item { SmallTitle(text = stringResource(R.string.settings_media_control_dialog)) }
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                                        .then(settingModifier("key_media_control_dialog")),
                                ) {
                                    MiuixMediaControlSettings(
                                        prefs = prefs,
                                        settingModifier = { settingModifier(it) },
                                        onOpenTopMenuSheet = { showMediaControlTopMenuSheet = true },
                                    )
                                }
                            }
                            item {
                                MiuixLookingForOtherSettings(
                                    links = listOf(
                                        OtherSettingLink(
                                            titleRes = R.string.tab_capsule,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                                tab = CustomSettingsTab.CAPSULE
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.tab_notification,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                                tab = CustomSettingsTab.NOTIFICATION
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.settings_floating_lyrics,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.DESKTOP_LYRICS
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.settings_fullscreen_playback,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.FULLSCREEN_PLAYBACK
                                            )
                                        )
                                    ),
                                    onNavigate = handleNavigate,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }
                        CustomSettingsTab.DESKTOP_LYRICS -> { // Desktop Lyrics
                            item {
                                MiuixFloatingLyricsSettingsSubScreen(
                                    prefs = prefs,
                                    scope = scope,
                                    settingModifier = { settingModifier(it) }
                                )
                            }
                            item {
                                MiuixLookingForOtherSettings(
                                    links = listOf(
                                        OtherSettingLink(
                                            titleRes = R.string.tab_capsule,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                                tab = CustomSettingsTab.CAPSULE
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.tab_notification,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                                tab = CustomSettingsTab.NOTIFICATION
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.settings_fullscreen_playback,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.FULLSCREEN_PLAYBACK
                                            )
                                        ),
                                        OtherSettingLink(
                                            titleRes = R.string.page_title_personalization,
                                            action = SettingsSearchAction.Navigate(
                                                target = SettingsNavigationTarget.APP_UI
                                            )
                                        )
                                    ),
                                    onNavigate = handleNavigate,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }
                    }
                }

                if (twoPanePreview && currentTab == CustomSettingsTab.DESKTOP_LYRICS) {
                    MiuixFloatingLyricsSettingsSubScreen(
                        prefs = prefs,
                        scope = scope,
                        settingModifier = { settingModifier(it) },
                        twoPanePreview = true,
                        contentPadding = padding.adaptiveContentPadding(
                            layoutDirection = layoutDirection,
                            extraTop = 12.dp,
                            extraBottom = 24.dp
                        ),
                        scrollBehavior = scrollBehavior,
                        footerContent = {
                            MiuixLookingForOtherSettings(
                                links = listOf(
                                    OtherSettingLink(
                                        titleRes = R.string.tab_capsule,
                                        action = SettingsSearchAction.Navigate(
                                            target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                            tab = CustomSettingsTab.CAPSULE
                                        )
                                    ),
                                    OtherSettingLink(
                                        titleRes = R.string.tab_notification,
                                        action = SettingsSearchAction.Navigate(
                                            target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                            tab = CustomSettingsTab.NOTIFICATION
                                        )
                                    ),
                                    OtherSettingLink(
                                        titleRes = R.string.settings_fullscreen_playback,
                                        action = SettingsSearchAction.Navigate(
                                            target = SettingsNavigationTarget.FULLSCREEN_PLAYBACK
                                        )
                                    ),
                                    OtherSettingLink(
                                        titleRes = R.string.page_title_personalization,
                                        action = SettingsSearchAction.Navigate(
                                            target = SettingsNavigationTarget.APP_UI
                                        )
                                    )
                                ),
                                onNavigate = handleNavigate,
                                modifier = Modifier.padding(top = 12.dp),
                                horizontalPadding = 0.dp
                            )
                        }
                    )
                } else if (
                    twoPanePreview &&
                    (currentTab == CustomSettingsTab.CAPSULE || currentTab == CustomSettingsTab.NOTIFICATION)
                ) {
                    AdaptiveTwoPane(
                        startWeight = 0.40f,
                        spacing = 16.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = padding.calculateStartPadding(layoutDirection) + 12.dp,
                                end = padding.calculateEndPadding(layoutDirection) + 12.dp
                            ),
                        startPane = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        top = padding.calculateTopPadding() + 12.dp,
                                        bottom = padding.calculateBottomPadding() + 24.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (currentTab == CustomSettingsTab.CAPSULE) {
                                    capsulePreviewBlock()
                                } else {
                                    notificationPreviewBlock()
                                }
                            }
                        },
                        endPane = {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .miuixPageScroll(scrollBehavior),
                                contentPadding = PaddingValues(
                                    top = padding.calculateTopPadding() + 12.dp,
                                    bottom = padding.calculateBottomPadding() + 24.dp
                                ),
                                content = tabListContent
                            )
                        }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .miuixPageScroll(scrollBehavior),
                        contentPadding = padding.adaptiveContentPadding(
                            layoutDirection = layoutDirection,
                            extraTop = 12.dp,
                            extraBottom = 24.dp,
                            extraStart = singlePaneHorizontalExtra,
                            extraEnd = singlePaneHorizontalExtra
                        ),
                        content = tabListContent
                    )
                }
            }

            if (showRightCalibration) {
                RightCalibrationSheet(miuix = true, onDismiss = { showRightCalibration = false })
            }
            if (showHomeLyricPreviewDialog) {
                MiuixHomeLyricSecondaryTextModeBottomSheet(
                    selectedModes = homeLyricPreviewDisplayModes,
                    onDismiss = { showHomeLyricPreviewDialog = false },
                    onCommit = { modes ->
                        homeLyricPreviewDisplayModes = modes
                        viewModel.dispatch(
                            CustomSettingsAction.SetHomeLyricPreviewDisplayModes(modes)
                        )
                    }
                )
            }
            if (showSecondaryTextModeDialog) {
                MiuixSecondaryTextModeBottomSheet(
                    selectedModes = secondaryTextModes,
                    onDismiss = { showSecondaryTextModeDialog = false },
                    onCommit = { modes ->
                        secondaryTextModes = modes
                        viewModel.dispatch(CustomSettingsAction.SetSuperIslandSecondaryTextModes(modes))
                    }
                )
            }
            if (showTemplate18TextModeDialog) {
                MiuixTemplate18TextModeBottomSheet(
                    selectedModes = superIslandTemplate18TextModes,
                    onDismiss = { showTemplate18TextModeDialog = false },
                    onCommit = { modes ->
                        superIslandTemplate18TextModes = modes
                        viewModel.dispatch(CustomSettingsAction.SetSuperIslandTemplate18TextModes(modes))
                    }
                )
            }
            MiuixMediaControlTopMenuBottomSheet(
                show = showMediaControlTopMenuSheet,
                prefs = prefs,
                onDismiss = { showMediaControlTopMenuSheet = false },
            )
        }
    }
}

@Composable
private fun MiuixHomeLyricSecondaryTextModeBottomSheet(
    selectedModes: List<String>,
    onDismiss: () -> Unit,
    onCommit: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val keepOneText = stringResource(R.string.settings_home_lyric_preview_keep_one)
    var modes by remember(selectedModes) { mutableStateOf(selectedModes) }
    var modeOrder by remember(selectedModes) {
        mutableStateOf(homeLyricPreviewOrderOf(selectedModes))
    }

    MiuixBlurBottomSheet(
        show = true,
        title = stringResource(R.string.settings_home_lyric_preview_title),
        onDismissRequest = onDismiss,
        startAction = {
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(R.string.backup_dialog_cancel),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                )
            }
        },
        endAction = {
            IconButton(
                onClick = {
                    val finalModes = modes.mapNotNull { SecondaryTextMode.from(it) }
                        .ifEmpty { listOf(SecondaryTextMode.NEXT_LYRIC) }
                        .map { it.preferenceValue }
                    onCommit(finalModes)
                    onDismiss()
                }
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = stringResource(R.string.backup_dialog_confirm),
                    tint = MiuixTheme.colorScheme.primary
                )
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MiuixBlurReorderablePanel(
                items = modeOrder.map { id ->
                    MiuixReorderableListItem(
                        id = id,
                        title = stringResource(SecondaryTextMode.from(id)!!.labelRes()),
                        checked = id in modes
                    )
                },
                onMove = { from, to ->
                    modeOrder = modeOrder.toMutableList().apply { add(to, removeAt(from)) }
                    modes = modeOrder.filter { it in modes }
                },
                onCheckedChange = { id, checked ->
                    if (checked) {
                        modes = modeOrder.filter { it == id || it in modes }
                    } else {
                        if (modes.size <= 1) {
                            Toast.makeText(context, keepOneText, Toast.LENGTH_SHORT).show()
                            return@MiuixBlurReorderablePanel
                        }
                        modes = modes - id
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MiuixSecondaryTextModeBottomSheet(
    selectedModes: List<String>,
    onDismiss: () -> Unit,
    onCommit: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val keepOneText = stringResource(R.string.settings_home_lyric_preview_keep_one)
    var modes by remember(selectedModes) { mutableStateOf(selectedModes) }
    var modeOrder by remember(selectedModes) {
        mutableStateOf(superIslandSecondaryTextOrderOf(selectedModes))
    }

    MiuixBlurBottomSheet(
        show = true,
        title = stringResource(R.string.settings_super_island_secondary_text_mode),
        onDismissRequest = onDismiss,
        startAction = {
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(R.string.backup_dialog_cancel),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                )
            }
        },
        endAction = {
            IconButton(
                onClick = {
                    val finalModes = modes.mapNotNull { SuperIslandSecondaryTextMode.from(it) }
                        .ifEmpty { listOf(SuperIslandSecondaryTextMode.NEXT_LYRIC) }
                        .map { it.preferenceValue }
                    onCommit(finalModes)
                    onDismiss()
                }
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = stringResource(R.string.backup_dialog_confirm),
                    tint = MiuixTheme.colorScheme.primary
                )
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MiuixBlurReorderablePanel(
                items = modeOrder.map { id ->
                    MiuixReorderableListItem(
                        id = id,
                        title = stringResource(SuperIslandSecondaryTextMode.from(id)!!.labelRes()),
                        checked = id in modes
                    )
                },
                onMove = { from, to ->
                    modeOrder = modeOrder.toMutableList().apply { add(to, removeAt(from)) }
                    modes = modeOrder.filter { it in modes }
                },
                onCheckedChange = { id, checked ->
                    if (checked) {
                        modes = modeOrder.filter { it == id || it in modes }
                    } else {
                        if (modes.size <= 1) {
                            Toast.makeText(context, keepOneText, Toast.LENGTH_SHORT).show()
                            return@MiuixBlurReorderablePanel
                        }
                        modes = modes - id
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
@Composable
private fun MiuixTemplate18TextModeBottomSheet(
    selectedModes: List<String>,
    onDismiss: () -> Unit,
    onCommit: (List<String>) -> Unit
) {
    val context = LocalContext.current
    val keepTwoText = stringResource(R.string.settings_super_island_template18_min_two)
    var modes by remember(selectedModes) { mutableStateOf(selectedModes) }
    var modeOrder by remember(selectedModes) {
        mutableStateOf(template18TextModeOrderOf(selectedModes))
    }

    MiuixBlurBottomSheet(
        show = true,
        title = stringResource(R.string.settings_super_island_template18_text_modes),
        onDismissRequest = onDismiss,
        startAction = {
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(R.string.backup_dialog_cancel),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                )
            }
        },
        endAction = {
            IconButton(
                onClick = {
                    val selected = modes.mapNotNull { SuperIslandTemplate18TextMode.from(it) }
                    val finalModes = (selected.takeIf {
                        it.size >= SuperIslandTemplate18TextMode.MIN_SELECTED
                    } ?: SuperIslandTemplate18TextMode.DEFAULT).map { it.preferenceValue }
                    onCommit(finalModes)
                    onDismiss()
                }
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = stringResource(R.string.backup_dialog_confirm),
                    tint = MiuixTheme.colorScheme.primary
                )
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.settings_super_island_template18_text_modes_desc),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            MiuixBlurReorderablePanel(
                items = modeOrder.map { id ->
                    MiuixReorderableListItem(
                        id = id,
                        title = stringResource(SuperIslandTemplate18TextMode.from(id)!!.titleRes),
                        checked = id in modes
                    )
                },
                onMove = { from, to ->
                    modeOrder = modeOrder.toMutableList().apply { add(to, removeAt(from)) }
                    modes = modeOrder.filter { it in modes }
                },
                onCheckedChange = { id, checked ->
                    if (checked) {
                        modes = modeOrder.filter { it == id || it in modes }
                    } else {
                        if (modes.size <= SuperIslandTemplate18TextMode.MIN_SELECTED) {
                            Toast.makeText(context, keepTwoText, Toast.LENGTH_SHORT).show()
                            return@MiuixBlurReorderablePanel
                        }
                        modes = modes - id
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun template18TextModeOrderOf(modes: List<String>): List<String> {
    val result = LinkedHashSet<String>()
    modes.forEach { mode -> SuperIslandTemplate18TextMode.from(mode)?.let { result.add(it.preferenceValue) } }
    SuperIslandTemplate18TextMode.entries.forEach { result.add(it.preferenceValue) }
    return result.toList()
}

private fun SuperIslandSecondaryTextMode.labelRes(): Int = when (this) {
    SuperIslandSecondaryTextMode.NEXT_LYRIC -> R.string.super_island_secondary_text_next_lyric
    SuperIslandSecondaryTextMode.ROMANIZATION -> R.string.super_island_secondary_text_romanization
    SuperIslandSecondaryTextMode.TRANSLATION -> R.string.super_island_secondary_text_translation
}

@Composable
private fun SecondaryTextMode.labelRes(): Int = when (this) {
    SecondaryTextMode.NEXT_LYRIC -> R.string.super_island_secondary_text_next_lyric
    SecondaryTextMode.ROMANIZATION -> R.string.super_island_secondary_text_romanization
    SecondaryTextMode.TRANSLATION -> R.string.super_island_secondary_text_translation
}

private fun superIslandSecondaryTextOrderOf(modes: List<String>): List<String> {
    val result = LinkedHashSet<String>()
    modes.forEach { mode -> SuperIslandSecondaryTextMode.from(mode)?.let { result.add(it.preferenceValue) } }
    SuperIslandSecondaryTextMode.entries.forEach { result.add(it.preferenceValue) }
    return result.toList()
}

private fun homeLyricPreviewOrderOf(modes: List<String>): List<String> {
    val result = LinkedHashSet<String>()
    modes.forEach { mode -> SecondaryTextMode.from(mode)?.let { result.add(it.preferenceValue) } }
    SecondaryTextMode.entries.forEach { result.add(it.preferenceValue) }
    return result.toList()
}
@Composable
private fun MiuixSuperIslandTextLimitSlider(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    summary: String? = null
) {
    val clampedValue = value.coerceIn(valueRange)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(
            text = "$title: ${formatSuperIslandTextLimit(clampedValue)}",
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 15.dp.value.sp
        )
        if (summary != null) Text(summary, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        Spacer(modifier = Modifier.height(10.dp))
        Slider(
            value = clampedValue,
            onValueChange = { raw ->
                val stepped = (kotlin.math.round(raw * 2f) / 2f).coerceIn(valueRange)
                onValueChange(stepped)
            },
            valueRange = valueRange,
            steps = ((valueRange.endInclusive - valueRange.start) / 0.5f).toInt() - 1,
            hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            showKeyPoints = true
        )
    }
}

@Composable
private fun MiuixXmsfBypassDurationSlider(
    title: String,
    summary: String,
    warning: String,
    value: Int,
    onValueChange: (Int) -> Unit
) {
    val clampedValue = value.coerceIn(
        XmsfBypassMode.MIN_CUSTOM_DURATION_MS,
        XmsfBypassMode.MAX_CUSTOM_DURATION_MS
    )
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(
            text = "$title: ${stringResource(R.string.settings_block_xmsf_duration_value, clampedValue)}",
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 15.dp.value.sp
        )
        Text(
            text = summary,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 13.dp.value.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Slider(
            value = clampedValue.toFloat(),
            onValueChange = { raw ->
                onValueChange(snapXmsfBypassDuration(raw.roundToInt()))
            },
            valueRange = XmsfBypassMode.MIN_CUSTOM_DURATION_MS.toFloat()..XmsfBypassMode.MAX_CUSTOM_DURATION_MS.toFloat(),
            steps = ((XmsfBypassMode.MAX_CUSTOM_DURATION_MS - XmsfBypassMode.MIN_CUSTOM_DURATION_MS) /
                XmsfBypassMode.CUSTOM_DURATION_STEP_MS) - 1,
            hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            showKeyPoints = true
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = warning,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 13.dp.value.sp
        )
    }
}

private fun formatSuperIslandTextLimit(value: Float): String {
    return if (value % 1f == 0f) {
        value.toInt().toString()
    } else {
        "%.1f".format(Locale.US, value)
    }
}

private fun snapXmsfBypassDuration(durationMs: Int): Int {
    val clamped = durationMs.coerceIn(
        XmsfBypassMode.MIN_CUSTOM_DURATION_MS,
        XmsfBypassMode.MAX_CUSTOM_DURATION_MS
    )
    val offset = clamped - XmsfBypassMode.MIN_CUSTOM_DURATION_MS
    val steppedOffset = ((offset.toFloat() / XmsfBypassMode.CUSTOM_DURATION_STEP_MS).roundToInt()) *
        XmsfBypassMode.CUSTOM_DURATION_STEP_MS
    return (XmsfBypassMode.MIN_CUSTOM_DURATION_MS + steppedOffset)
        .coerceIn(XmsfBypassMode.MIN_CUSTOM_DURATION_MS, XmsfBypassMode.MAX_CUSTOM_DURATION_MS)
}
@Composable
private fun List<String>.labelForHomeLyricPreview(): String {
    val labels = mapNotNull { mode ->
        SecondaryTextMode.from(mode)?.let { stringResource(it.labelRes()) }
    }
    return labels.ifEmpty {
        listOf(stringResource(SecondaryTextMode.NEXT_LYRIC.labelRes()))
    }.joinToString(" / ")
}

@Composable
fun MiuixCapsuleNotificationScreen(
    onBack: () -> Unit,
    initialTab: CustomSettingsTab? = null,
    targetItemKey: String? = null,
    onNavigate: ((SettingsSearchAction.Navigate) -> Unit)? = null,
    showBackButton: Boolean = true,
    viewModel: CustomSettingsViewModel = viewModel()
) {
    MiuixCustomSettingsScreen(
        onBack = onBack,
        title = stringResource(R.string.settings_capsule_notification_title),
        tabs = setOf(CustomSettingsTab.CAPSULE, CustomSettingsTab.NOTIFICATION),
        initialTab = initialTab,
        targetItemKey = targetItemKey,
        onNavigate = onNavigate,
        showBackButton = showBackButton,
        viewModel = viewModel
    )
}

@Composable
fun MiuixAppUiScreen(
    onBack: () -> Unit,
    targetItemKey: String? = null,
    onNavigate: ((SettingsSearchAction.Navigate) -> Unit)? = null,
    showBackButton: Boolean = true,
    viewModel: CustomSettingsViewModel = viewModel()
) {
    MiuixCustomSettingsScreen(
        onBack = onBack,
        title = stringResource(R.string.page_title_personalization),
        tabs = setOf(CustomSettingsTab.APP_UI),
        targetItemKey = targetItemKey,
        onNavigate = onNavigate,
        showBackButton = showBackButton,
        viewModel = viewModel
    )
}

@Composable
fun MiuixDesktopLyricsScreen(
    onBack: () -> Unit,
    targetItemKey: String? = null,
    onNavigate: ((SettingsSearchAction.Navigate) -> Unit)? = null,
    showBackButton: Boolean = true,
    viewModel: CustomSettingsViewModel = viewModel()
) {
    MiuixCustomSettingsScreen(
        onBack = onBack,
        title = stringResource(R.string.settings_floating_lyrics),
        tabs = setOf(CustomSettingsTab.DESKTOP_LYRICS),
        targetItemKey = targetItemKey,
        onNavigate = onNavigate,
        showBackButton = showBackButton,
        viewModel = viewModel
    )
}



