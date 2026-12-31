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

package com.example.islandlyrics.feature.main

import com.example.islandlyrics.ui.navigation.BaseActivity
import com.example.islandlyrics.ui.miuix.theme.isMiuixEnabled
import com.example.islandlyrics.BuildConfig
import com.example.islandlyrics.R
import com.example.islandlyrics.core.update.UpdateChecker
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.MiuixMaterialStyle
import com.example.islandlyrics.core.settings.MiuixNavigationBarStyle
import com.example.islandlyrics.ui.miuix.search.LocalRelatedSettingsNavigator
import com.example.islandlyrics.runtime.service.MediaMonitorService
import com.example.islandlyrics.feature.applemusic.material.AppleMusicSettingsScreen
import com.example.islandlyrics.feature.applemusic.miuix.MiuixAppleMusicSettingsScreen
import com.example.islandlyrics.feature.cache.material.CacheManagementScreen
import com.example.islandlyrics.feature.cache.miuix.MiuixCacheManagementScreen
import com.example.islandlyrics.feature.customsettings.material.CustomSettingsScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixCustomSettingsScreen
import com.example.islandlyrics.feature.customsettings.material.AppUiScreen
import com.example.islandlyrics.feature.customsettings.material.CapsuleNotificationScreen
import com.example.islandlyrics.feature.customsettings.material.DesktopLyricsScreen
import com.example.islandlyrics.feature.customsettings.material.FullscreenPlaybackSettingsScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixAppUiScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixCapsuleNotificationScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixDesktopLyricsScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixFullscreenPlaybackSettingsScreen
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.feature.customsettings.CustomSettingsTab
import com.example.islandlyrics.feature.diagnostics.material.DiagnosticsScreen
import com.example.islandlyrics.feature.diagnostics.miuix.MiuixDiagnosticsScreen
import com.example.islandlyrics.feature.faq.material.FAQScreen
import com.example.islandlyrics.feature.faq.miuix.MiuixFAQScreen
import com.example.islandlyrics.feature.lab.material.LabScreen
import com.example.islandlyrics.feature.lab.miuix.MiuixLabScreen
import com.example.islandlyrics.feature.settings.ThirdPartyImportUiState
import com.example.islandlyrics.feature.settings.rememberThirdPartyImporter
import com.example.islandlyrics.feature.lastfm.material.LastFmSettingsScreen
import com.example.islandlyrics.feature.lastfm.miuix.MiuixLastFmSettingsScreen
import com.example.islandlyrics.feature.locallyrics.material.LocalLyricDirectoryScreen
import com.example.islandlyrics.feature.locallyrics.miuix.MiuixLocalLyricDirectoryScreen
import com.example.islandlyrics.feature.logviewer.material.LogViewerScreen
import com.example.islandlyrics.feature.logviewer.miuix.MiuixLogViewerScreen
import com.example.islandlyrics.feature.navigation.MaterialTopLevelNavigationBar
import com.example.islandlyrics.feature.navigation.MaterialTopLevelNavigationRail
import com.example.islandlyrics.feature.navigation.MiuixTopLevelFloatingNavigationBar
import com.example.islandlyrics.feature.navigation.MiuixTopLevelGlassNavigationBar
import com.example.islandlyrics.feature.navigation.MiuixTopLevelLiquidGlassNavigationBar
import com.example.islandlyrics.feature.navigation.MiuixTopLevelGlassNavigationRail
import com.example.islandlyrics.feature.navigation.MiuixTopLevelNavigationBar
import com.example.islandlyrics.feature.navigation.MiuixTopLevelNavigationRail
import com.example.islandlyrics.feature.navigation.TopLevelDestination
import com.example.islandlyrics.feature.main.miuix.MiuixMainScreen
import com.example.islandlyrics.feature.main.miuix.MiuixLyricsPlaybackScreen
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackStart
import com.example.islandlyrics.feature.main.miuix.playbackLines
import com.example.islandlyrics.feature.main.miuix.playbackWriters
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.feature.onlinelyricdebug.material.OnlineLyricDebugScreen
import com.example.islandlyrics.feature.onlinelyricdebug.miuix.MiuixOnlineLyricDebugScreen
import com.example.islandlyrics.feature.oobe.OobeActivity
import androidx.compose.ui.platform.LocalContext
import com.example.islandlyrics.feature.parserrule.ParserRuleEditorOverlay
import com.example.islandlyrics.feature.parserrule.ParserRuleEditorState
import com.example.islandlyrics.feature.parserrule.toEditorState
import com.example.islandlyrics.feature.parserrule.material.ParserRuleEditorScreen
import com.example.islandlyrics.feature.parserrule.material.ParserRuleScreen
import com.example.islandlyrics.feature.parserrule.miuix.MiuixParserRuleEditorScreen
import com.example.islandlyrics.feature.parserrule.miuix.MiuixParserRuleScreen
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.feature.settings.ReleaseDialogMode
import com.example.islandlyrics.feature.settings.ReleaseDialogState
import com.example.islandlyrics.feature.settings.material.AboutScreen
import com.example.islandlyrics.feature.settings.material.LocalMaterialRelatedSettingsNavigator
import com.example.islandlyrics.feature.settings.material.SettingsScreen
import com.example.islandlyrics.feature.settings.material.CommunityScreen
import com.example.islandlyrics.feature.settings.material.LocalLyricDirectoriesScreen
import com.example.islandlyrics.feature.settings.miuix.MiuixAboutScreen
import com.example.islandlyrics.feature.settings.miuix.MiuixSettingsScreen
import com.example.islandlyrics.feature.settings.miuix.MiuixCommunityScreen
import com.example.islandlyrics.feature.settings.miuix.MiuixLocalLyricDirectoriesScreen
import com.example.islandlyrics.ui.miuix.theme.MiuixAppTheme
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurBackdrop
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurEnabled
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixGlassRailCenterObstructionStart
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixGlassRailTitleAlpha
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixMaterialStyle
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixPopupHostAvailable
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixRootBackdrop
import com.example.islandlyrics.feature.update.material.UpdateDialog
import com.example.islandlyrics.feature.update.miuix.MiuixUpdateDialog
import com.example.islandlyrics.feature.main.material.MainScreen
import com.example.islandlyrics.ui.adaptive.AdaptiveTwoPane
import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.navigation.PageStackHost
import com.example.islandlyrics.ui.navigation.PageExpansion
import com.example.islandlyrics.ui.theme.material.IslandLyricsMaterialTheme
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.session.MediaSession
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurSnackbar
import top.yukonga.miuix.kmp.basic.SnackbarDuration as MiuixSnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost as MiuixSnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState as MiuixSnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult as MiuixSnackbarResult
import kotlin.math.roundToInt

internal data class LyricsPlaybackRequest(val session: MediaSession.Token, val trackKey: List<String>)

internal fun LyricRepository.MediaInfo?.lyricsPlaybackRequest(primary: MediaSession.Token?): LyricsPlaybackRequest? {
    if (this == null || primary == null || mediaSessionToken != primary) return null
    return LyricsPlaybackRequest(primary, listOf(packageName, title, artist, mediaId, mediaUri))
}

class MainActivity : BaseActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val navViewModel by viewModels<MainNavigationViewModel>()

    // Compose state for API dashboard
    private var versionText by mutableStateOf("...")
    private var updateReleaseInfo by mutableStateOf<UpdateChecker.ReleaseInfo?>(null)
    private var pendingUpdateSnackbarReleaseInfo by mutableStateOf<UpdateChecker.ReleaseInfo?>(null)
    private var aboutReleaseDialogState by mutableStateOf<ReleaseDialogState?>(null)
    private var aboutReleaseLookupMessage by mutableStateOf<String?>(null)
    private var pendingStartupSnackbarMessage by mutableStateOf<String?>(null)
    private var pendingOpenLyricsPlayback by mutableStateOf<LyricsPlaybackRequest?>(null)


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            navViewModel.sanitizeRestoredTransitions()
        }

        // OOBE Check
        val prefs = AppPreferences.of(this)
        if (!prefs.getBoolean(AppPreferences.Keys.IS_SETUP_COMPLETE, false)) {
            startActivity(Intent(this, OobeActivity::class.java))
            finish()
            return
        }

        updateVersionInfo()

        // Auto-check for updates on startup
        if (!OfflineModeManager.isEnabled(this) && UpdateChecker.isAutoUpdateEnabled(this) && !hasCheckedForUpdates) {
            hasCheckedForUpdates = true
            lifecycleScope.launch {
                try {
                    val release = UpdateChecker.checkForUpdate(this@MainActivity)
                    if (release != null) {
                        pendingUpdateSnackbarReleaseInfo = release
                        AppLogger.getInstance().log("MainActivity", "Auto-update found: ${UpdateChecker.getComparableVersion(release)}")
                    }
                } catch (e: Exception) {
                    AppLogger.getInstance().log("MainActivity", "Auto-update check failed: ${e.message}")
                }
            }
        }

        val useMiuix = isMiuixEnabled(this)

        setContent {
            val thirdPartyImporter = rememberThirdPartyImporter()
            if (useMiuix) {
                MiuixAppTheme {
                    MiuixTopLevelPager(thirdPartyImporter)
                }
            } else {
                MaterialThemeHost(thirdPartyImporter)
            }
        }

        checkPromotedNotificationPermission()
        maybeHandleUpdateSnackbarIntent(intent)
        maybeHandleStartupSnackbarIntent(intent)
        maybeHandleOpenLyricsPlaybackIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        maybeHandleUpdateSnackbarIntent(intent)
        maybeHandleStartupSnackbarIntent(intent)
        maybeHandleOpenLyricsPlaybackIntent(intent)
    }

    // API 36 Permission Check (Standard Runtime Permission)
    private fun checkPromotedNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 36) {
            if (checkSelfPermission("android.permission.POST_PROMOTED_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf("android.permission.POST_PROMOTED_NOTIFICATIONS"), 102)
            }
        }
    }

    private fun openPromotedSettings() {
        if (Build.VERSION.SDK_INT >= 36) {
            try {
                val intent = Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS")
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                startActivity(intent)
                return
            } catch (_: Exception) {
                // Fallback to standard settings
            }
        }
        
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        startActivity(intent)
        if (Build.VERSION.SDK_INT >= 36) {
            Toast.makeText(this, "Promoted Settings not found, opening Notification Settings", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateVersionInfo() {
        try {
            val version = packageManager.getPackageInfo(packageName, 0).versionName
            val type = if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) "Debug" else "Release"
            versionText = getString(R.string.app_version_fmt, version, type)
        } catch (e: PackageManager.NameNotFoundException) {
            e.printStackTrace()
        }
    }


    override fun onResume() {
        super.onResume()

        // DIAGNOSTIC: Check actual permission state
        val listenerString = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        val isPermissionGranted = listenerString?.contains(packageName) == true
        val serviceConnected = MediaMonitorService.isConnected

        AppLogger.getInstance().log("MainActivity", "=== Service Status ===")
        AppLogger.getInstance().log("MainActivity", "Permission Granted: $isPermissionGranted")
        AppLogger.getInstance().log("MainActivity", "Service Connected: $serviceConnected")

        // ENHANCED: Auto-Rebind Check with detailed logging
        if (isPermissionGranted && !serviceConnected) {
            AppLogger.getInstance().log("MainActivity", "⚠️ Permission OK but service disconnected - attempting rebind")
            MediaMonitorService.requestRebind(this)

            handler.postDelayed({
                if (!MediaMonitorService.isConnected) {
                    AppLogger.getInstance().log("MainActivity", "⚠️ Rebind slow. Attempting FORCE REBIND (Component Toggle)")
                    MediaMonitorService.forceRebind(this)

                    handler.postDelayed({
                        if (!MediaMonitorService.isConnected) {
                            AppLogger.getInstance().log("MainActivity", "❌ ALL REBIND ATTEMPTS FAILED - Please toggle permission manually")
                        } else {
                            AppLogger.getInstance().log("MainActivity", "✅ Service connected after FORCE REBIND")
                        }
                    }, 1000)
                } else {
                    AppLogger.getInstance().log("MainActivity", "✅ Service connected after first retry")
                }
            }, 500)
        } else if (!isPermissionGranted) {
            AppLogger.getInstance().log("MainActivity", "❌ Notification Listener Permission NOT granted!")
        } else {
            AppLogger.getInstance().log("MainActivity", "✅ Service already connected")
        }

    }

    companion object {
        const val EXTRA_SHOW_DEBUG_UPDATE_SNACKBAR = "com.example.islandlyrics.extra.SHOW_DEBUG_UPDATE_SNACKBAR"
        const val EXTRA_DEBUG_UPDATE_TAG = "com.example.islandlyrics.extra.DEBUG_UPDATE_TAG"
        const val EXTRA_STARTUP_SNACKBAR_MESSAGE = "com.example.islandlyrics.extra.STARTUP_SNACKBAR_MESSAGE"
        const val EXTRA_OPEN_LYRICS_PLAYBACK = "com.example.islandlyrics.extra.OPEN_LYRICS_PLAYBACK"
        private const val EXTRA_LYRICS_SESSION = "com.example.islandlyrics.extra.LYRICS_SESSION"
        private const val EXTRA_LYRICS_TRACK = "com.example.islandlyrics.extra.LYRICS_TRACK"
        private const val UPDATE_SNACKBAR_DURATION_MS = 5000L
        private var hasCheckedForUpdates = false

        internal fun lyricsPlaybackIntent(context: Context, request: LyricsPlaybackRequest): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_LYRICS_PLAYBACK, true)
                putExtra(EXTRA_LYRICS_SESSION, request.session)
                putStringArrayListExtra(EXTRA_LYRICS_TRACK, ArrayList(request.trackKey))
            }
    }

    @Composable
    private fun MaterialThemeHost(thirdPartyImporter: ThirdPartyImportUiState) {
        IslandLyricsMaterialTheme {
            val snackbarHostState = remember { SnackbarHostState() }
            val pendingRelease = pendingUpdateSnackbarReleaseInfo
            val startupMessage = pendingStartupSnackbarMessage
            LaunchedEffect(pendingRelease) {
                if (pendingRelease != null) {
                    val comparableVersion = UpdateChecker.getComparableVersion(pendingRelease)
                    val result = withTimeoutOrNull(UPDATE_SNACKBAR_DURATION_MS) {
                        snackbarHostState.showSnackbar(
                            message = getString(R.string.update_available_snackbar, comparableVersion),
                            actionLabel = getString(R.string.update_view),
                            withDismissAction = true,
                            duration = SnackbarDuration.Indefinite
                        )
                    } ?: run {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        SnackbarResult.Dismissed
                    }
                    if (result == SnackbarResult.ActionPerformed) {
                        updateReleaseInfo = pendingRelease
                    }
                    if (pendingUpdateSnackbarReleaseInfo == pendingRelease) {
                        pendingUpdateSnackbarReleaseInfo = null
                    }
                }
            }
            LaunchedEffect(startupMessage) {
                if (!startupMessage.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(
                        message = startupMessage,
                        withDismissAction = true,
                        duration = SnackbarDuration.Long
                    )
                    if (pendingStartupSnackbarMessage == startupMessage) {
                        pendingStartupSnackbarMessage = null
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                val useRail = LocalAppWindowLayout.current.useNavigationRail
                MaterialTopLevelPager(thirdPartyImporter)
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = if (useRail) 24.dp else 96.dp),
                    snackbar = { data ->
                        androidx.compose.material3.Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            actionColor = MaterialTheme.colorScheme.primary,
                            dismissActionContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }

            if (updateReleaseInfo != null) {
                UpdateDialog(
                    releaseInfo = updateReleaseInfo!!,
                    onDismiss = { updateReleaseInfo = null },
                    onIgnore = { version ->
                        UpdateChecker.setIgnoredVersion(this@MainActivity, version)
                        AppLogger.getInstance().log("Update", "Ignored version: $version")
                    }
                )
            }
        }
    }

    @Composable
    private fun MaterialTopLevelPager(thirdPartyImporter: ThirdPartyImportUiState) {
        val pagerState = rememberPagerState(
            initialPage = if (thirdPartyImporter.restoreSettings) TopLevelDestination.SETTINGS.ordinal else 0,
            pageCount = { TopLevelDestination.entries.size },
        )
        var bottomBarVisible by androidx.compose.runtime.remember { mutableStateOf(true) }
        val layoutInfo = LocalAppWindowLayout.current
        val singlePaneSettings = pagerState.currentPage == TopLevelDestination.SETTINGS.ordinal && !layoutInfo.useMasterDetail
        val navigateTab = topLevelNavigation(pagerState, navViewModel, singlePaneSettings)
        val pageStack = navViewModel.visiblePages(singlePaneSettings)
        val popPage = remember(singlePaneSettings) { navViewModel.pageBackAction(singlePaneSettings) }
        val pushPage: (AppPage) -> Unit = { page ->
            navViewModel.openFromTab(
                TopLevelDestination.entries[pagerState.currentPage], page, layoutInfo.useMasterDetail
            )
        }
        val handleNavigate: (SettingsSearchAction.Navigate) -> Unit = { action ->
            action.toAppPage()?.let(pushPage)
        }

        androidx.compose.runtime.LaunchedEffect(pagerState.currentPage) {
            if (pageStack.isEmpty()) bottomBarVisible = true
        }
        LaunchedEffect(pendingOpenLyricsPlayback) {
            val expected = pendingOpenLyricsPlayback ?: return@LaunchedEffect
            pendingOpenLyricsPlayback = null
            val repo = LyricRepository.getInstance()
            val track = repo.liveMetadata.value ?: return@LaunchedEffect
            val current = track.lyricsPlaybackRequest(MediaMonitorService.primarySessionPlayback.value?.token)
            if (current != expected) return@LaunchedEffect
            val parsed = repo.liveParsedLyrics.value
            val lines = parsed.playbackLines()
            val writers = parsed.playbackWriters()
            if (lines.isNotEmpty() && pageStack.lastOrNull() !is AppPage.LyricsPlayback) {
                pushPage(AppPage.LyricsPlayback(expansion = null, start = LyricsPlaybackStart(track, lines, writers)))
            }
        }

        val targetBottomBarVisible = bottomBarVisible && pageStack.isEmpty()
        val topIsFullScreenLyrics = pageStack.lastOrNull() is AppPage.LyricsPlayback
        val hasBottomBar = !layoutInfo.useNavigationRail
        val showNavigationRail = layoutInfo.useNavigationRail && !topIsFullScreenLyrics
        val showBottomBar = hasBottomBar && targetBottomBarVisible
        var navigationBounds by remember { mutableStateOf(Rect.Zero) }

        CompositionLocalProvider(LocalMaterialRelatedSettingsNavigator provides handleNavigate) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (showNavigationRail) {
                MaterialTopLevelNavigationRail(
                    currentDestination = TopLevelDestination.entries[pagerState.currentPage],
                    onNavigate = navigateTab,
                    expandable = layoutInfo.showNavigationRailToggle,
                    expanded = layoutInfo.expandNavigationRailByDefault,
                )
            }
            CompositionLocalProvider(LocalAdaptiveHasStartRail provides showNavigationRail) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (showNavigationRail) Modifier.clipToBounds() else Modifier)
                ) {
                    PageStackHost(
                        stack = pageStack,
                        onPop = popPage,
                        backdropColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .onGloballyPositioned {
                                navigationBounds = it.boundsInWindow()
                            },
                        pageExpansion = { (it as? AppPage.LyricsPlayback)?.expansion },
                        backgroundContent = {
                            // Content fills the entire screen, including behind the floating nav bar.
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                // Tie bottom clearance to layout mode so hiding the bottom bar during subpage transitions or scroll does not shrink LazyColumn contentPadding and jump scroll position.
                                val bottomPadding = if (hasBottomBar) 120.dp else 24.dp
                                when (TopLevelDestination.entries[page]) {
                                    TopLevelDestination.HOME -> MainScreen(
                                        versionText = versionText,
                                        isDebugBuild = BuildConfig.DEBUG,
                                        onOpenSettings = {},
                                        onOpenPersonalization = { pushPage(AppPage.CustomSettings()) },
                                        onOpenWhitelist = {},
                                        onOpenDebug = { openDebugCenter() },
                                        onOpenPromotedSettings = { openPromotedSettings() },
                                        onStatusCardTap = {
                                            MediaMonitorService.requestRebind(this@MainActivity)
                                            Toast.makeText(this@MainActivity, "Requesting Rebind...", Toast.LENGTH_SHORT).show()
                                        },
                                        onOpenOnlineLyricRematch = { pushPage(AppPage.OnlineLyricDebug) },
                                        extraBottomPadding = bottomPadding,
                                        onOpenLyricsPlayback = { anchor, start ->
                                            if (pageStack.isEmpty()) {
                                                pushPage(AppPage.LyricsPlayback(PageExpansion.fromWindowBounds(anchor, navigationBounds), start))
                                            }
                                        },
                                    )

                                    TopLevelDestination.PARSER_RULES -> ParserRuleScreen(
                                        showBackButton = false,
                                        extraBottomPadding = bottomPadding,
                                        onBottomBarVisibilityChange = { bottomBarVisible = it },
                                        onOpenFaq = { pushPage(AppPage.Faq) },
                                        onOpenRuleEditor = { pkg, name ->
                                            pushPage(AppPage.ParserRuleEditor(packageName = pkg, suggestedName = name, isTemplate = false))
                                        },
                                        onOpenTemplateEditor = {
                                            pushPage(AppPage.ParserRuleEditor(packageName = null, suggestedName = null, isTemplate = true))
                                        },
                                        selectedDetailKey = navViewModel.selectedParserRuleKey,
                                        onSelectDetailKey = navViewModel::selectParserRule,
                                        detailDraftProvider = navViewModel::parserRuleDraft,
                                        onClearDetailDraft = navViewModel::clearParserRuleDraft
                                    )

                                    TopLevelDestination.SETTINGS -> {
                                        val selectSettingsDetail = navViewModel::selectSettingsDetail
                                        if (layoutInfo.useMasterDetail) {
                                            BackHandler(
                                                enabled = pageStack.isEmpty() &&
                                                    pagerState.currentPage == TopLevelDestination.SETTINGS.ordinal &&
                                                    navViewModel.hasSettingsParent,
                                                onBack = navViewModel::popSettingsDetail
                                            )
                                            val activeDetail = navViewModel.activeSettingsDetail
                                            val selectedTarget = (navViewModel.selectedSettingsDetail
                                                ?: AppPage.CapsuleNotification()).toSettingsDetailTarget()
                                            AdaptiveTwoPane(
                                                startWeight = 0.38f,
                                                dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                modifier = Modifier.fillMaxSize(),
                                                startPane = {
                                                    SettingsScreen(
                                                        thirdPartyImporter = thirdPartyImporter,
                                                        onCheckUpdate = { performUpdateCheckFromMain() },
                                                        onShowDiagnostics = { selectSettingsDetail(AppPage.Diagnostics) },
                                                        updateVersionText = getVersionNameForUi(),
                                                        updateCodenameText = BuildConfig.VERSION_CODENAME,
                                                        updateBuildText = BuildConfig.GIT_COMMIT_HASH,
                                                        onOpenCustomSettings = { selectSettingsDetail(AppPage.CustomSettings()) },
                                                        onOpenCapsuleNotification = { selectSettingsDetail(AppPage.CapsuleNotification()) },
                                                        onOpenDesktopLyrics = { selectSettingsDetail(AppPage.DesktopLyrics()) },
                                                        onOpenFullscreenPlayback = { selectSettingsDetail(AppPage.FullscreenPlayback()) },
                                                        onOpenCommunity = { selectSettingsDetail(AppPage.Community) },
                                                        onOpenFaq = { selectSettingsDetail(AppPage.Faq) },
                                                        onOpenAbout = { selectSettingsDetail(AppPage.About) },
                                                        onOpenLocalLyricDirectories = { selectSettingsDetail(AppPage.LocalLyricDirectories) },
                                                        onOpenLocalLyricDirectory = { uri, name ->
                                                            navViewModel.pushSettingsDetail(
                                                                AppPage.LocalLyricDirectory(uri.toString(), name)
                                                            )
                                                        },
                                                        onOpenOnlineLyricRematch = { selectSettingsDetail(AppPage.OnlineLyricDebug) },
                                                        onOpenLastFm = { selectSettingsDetail(AppPage.LastFm()) },
                                                        onOpenCacheManagement = { selectSettingsDetail(AppPage.CacheManagement) },
                                                        onOpenLab = { selectSettingsDetail(AppPage.Lab()) },
                                                        onNavigateAction = { action -> action.toAppPage()?.let(selectSettingsDetail) },
                                                        showBackButton = false,
                                                        extraBottomPadding = 0.dp,
                                                        isMasterPane = true,
                                                        selectedDetailTarget = selectedTarget
                                                    )
                                                },
                                                endPane = {
                                                    CompositionLocalProvider(
                                                        LocalAdaptiveHasStartRail provides true,
                                                        LocalMaterialRelatedSettingsNavigator provides navViewModel.navigateSettingsDetail,
                                                    ) {
                                                        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                                                            key(activeDetail) {
                                                                MaterialAppPage(
                                                                    page = activeDetail,
                                                                    showBackButton = navViewModel.hasSettingsParent,
                                                                    onBack = navViewModel::popSettingsDetail,
                                                                    onPushPage = navViewModel::pushSettingsDetail,
                                                                    onNavigate = navViewModel.navigateSettingsDetail
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            )
                                        } else {
                                            SettingsScreen(
                                                thirdPartyImporter = thirdPartyImporter,
                                                onCheckUpdate = { performUpdateCheckFromMain() },
                                                onShowDiagnostics = { pushPage(AppPage.Diagnostics) },
                                                updateVersionText = getVersionNameForUi(),
                                                updateCodenameText = BuildConfig.VERSION_CODENAME,
                                                updateBuildText = BuildConfig.GIT_COMMIT_HASH,
                                                onOpenCustomSettings = {
                                                    pushPage(AppPage.CustomSettings())
                                                },
                                                onOpenCapsuleNotification = { pushPage(AppPage.CapsuleNotification()) },
                                                onOpenDesktopLyrics = { pushPage(AppPage.DesktopLyrics()) },
                                                onOpenFullscreenPlayback = { pushPage(AppPage.FullscreenPlayback()) },
                                                onOpenCommunity = { pushPage(AppPage.Community) },
                                                onOpenFaq = { pushPage(AppPage.Faq) },
                                                onOpenAbout = { pushPage(AppPage.About) },
                                                onOpenLocalLyricDirectories = { pushPage(AppPage.LocalLyricDirectories) },
                                                onOpenLocalLyricDirectory = { uri, name ->
                                                    pushPage(AppPage.LocalLyricDirectory(uri.toString(), name))
                                                },
                                                onOpenOnlineLyricRematch = { pushPage(AppPage.OnlineLyricDebug) },
                                                onOpenLastFm = { pushPage(AppPage.LastFm()) },
                                                onOpenCacheManagement = { pushPage(AppPage.CacheManagement) },
                                                onOpenLab = { pushPage(AppPage.Lab()) },
                                                onNavigateAction = handleNavigate,
                                                showBackButton = false,
                                                extraBottomPadding = bottomPadding
                                            )
                                        }
                                    }
                                }
                            }

                            // Floating nav bar — sits above the system navigation bar, overlaid on content.
                            AdaptiveNavBottomBarContainer(
                                visible = showBottomBar,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = 12.dp)
                            ) {
                                MaterialTopLevelNavigationBar(
                                    currentDestination = TopLevelDestination.entries[pagerState.currentPage],
                                    onNavigate = navigateTab
                                )
                            }
                        },
                        pageContent = { page ->
                            MaterialAppPage(
                                page = page,
                                onBack = popPage,
                                onPushPage = pushPage,
                                onNavigate = handleNavigate
                            )
                        }
                    )
                }
            }
        }
        }
    }

    @Composable
    private fun MiuixTopLevelPager(thirdPartyImporter: ThirdPartyImportUiState) {
        val pagerState = rememberPagerState(
            initialPage = if (thirdPartyImporter.restoreSettings) TopLevelDestination.SETTINGS.ordinal else 0,
            pageCount = { TopLevelDestination.entries.size },
        )
        var bottomBarVisible by androidx.compose.runtime.remember { mutableStateOf(true) }
        val layoutInfo = LocalAppWindowLayout.current
        val singlePaneSettings = pagerState.currentPage == TopLevelDestination.SETTINGS.ordinal && !layoutInfo.useMasterDetail
        val navigateTab = topLevelNavigation(pagerState, navViewModel, singlePaneSettings)
        val pageStack = navViewModel.visiblePages(singlePaneSettings)
        val popPage = remember(singlePaneSettings) { navViewModel.pageBackAction(singlePaneSettings) }
        val pushPage: (AppPage) -> Unit = { page ->
            navViewModel.openFromTab(
                TopLevelDestination.entries[pagerState.currentPage], page, layoutInfo.useMasterDetail
            )
        }
        val handleNavigate: (SettingsSearchAction.Navigate) -> Unit = { action ->
            action.toAppPage()?.let(pushPage)
        }
        val snackbarHostState = remember { MiuixSnackbarHostState() }
        val backdropBackground = MiuixTheme.colorScheme.surface
        val backdrop = rememberLayerBackdrop(backgroundColor = backdropBackground)
        val sidebarBackdrop = rememberLayerBackdrop(backgroundColor = backdropBackground)
        val prefs = remember { AppPreferences.of(this) }
        var blurEnabled by remember { mutableStateOf(prefs.getBoolean(AppPreferences.Keys.CARD_BLUR_ENABLED, false)) }
        var materialStyle by remember { mutableStateOf(AppPreferences.miuixMaterialStyle(prefs)) }
        var navigationBarStyle by remember {
            mutableStateOf(AppPreferences.miuixNavigationBarStyle(prefs))
        }

        androidx.compose.runtime.LaunchedEffect(pagerState.currentPage) {
            if (pageStack.isEmpty()) bottomBarVisible = true
        }
        LaunchedEffect(pendingOpenLyricsPlayback) {
            val expected = pendingOpenLyricsPlayback ?: return@LaunchedEffect
            pendingOpenLyricsPlayback = null
            val repo = LyricRepository.getInstance()
            val track = repo.liveMetadata.value ?: return@LaunchedEffect
            val current = track.lyricsPlaybackRequest(MediaMonitorService.primarySessionPlayback.value?.token)
            if (current != expected) return@LaunchedEffect
            val parsed = repo.liveParsedLyrics.value
            val lines = parsed.playbackLines()
            val writers = parsed.playbackWriters()
            if (lines.isNotEmpty() && pageStack.lastOrNull() !is AppPage.LyricsPlayback) {
                pushPage(AppPage.LyricsPlayback(expansion = null, start = LyricsPlaybackStart(track, lines, writers)))
            }
        }
        DisposableEffect(prefs) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                when (key) {
                    AppPreferences.Keys.CARD_BLUR_ENABLED -> blurEnabled = prefs.getBoolean(key, false)
                    AppPreferences.Keys.MIUIX_MATERIAL_STYLE -> materialStyle = AppPreferences.miuixMaterialStyle(prefs)
                    AppPreferences.Keys.MIUIX_NAVIGATION_BAR_STYLE -> navigationBarStyle = AppPreferences.miuixNavigationBarStyle(prefs)
                }
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }

        val pendingRelease = pendingUpdateSnackbarReleaseInfo
        val startupMessage = pendingStartupSnackbarMessage
        LaunchedEffect(pendingRelease) {
            if (pendingRelease != null) {
                val comparableVersion = UpdateChecker.getComparableVersion(pendingRelease)
                val result = snackbarHostState.showSnackbar(
                    message = getString(R.string.update_available_snackbar, comparableVersion),
                    actionLabel = getString(R.string.update_view),
                    withDismissAction = true,
                    duration = MiuixSnackbarDuration.Custom(UPDATE_SNACKBAR_DURATION_MS)
                )
                if (result == MiuixSnackbarResult.ActionPerformed) {
                    updateReleaseInfo = pendingRelease
                }
                if (pendingUpdateSnackbarReleaseInfo == pendingRelease) {
                    pendingUpdateSnackbarReleaseInfo = null
                }
            }
        }
        LaunchedEffect(startupMessage) {
            if (!startupMessage.isNullOrBlank()) {
                snackbarHostState.showSnackbar(
                    message = startupMessage,
                    withDismissAction = true,
                    duration = MiuixSnackbarDuration.Long
                )
                if (pendingStartupSnackbarMessage == startupMessage) {
                    pendingStartupSnackbarMessage = null
                }
            }
        }

        CompositionLocalProvider(
            LocalMiuixBlurBackdrop provides backdrop,
            LocalMiuixBlurEnabled provides blurEnabled,
            LocalMiuixMaterialStyle provides materialStyle,
            LocalMiuixPopupHostAvailable provides true,
            LocalRelatedSettingsNavigator provides handleNavigate
        ) {
            MiuixScaffold(
                popupHost = { MiuixPopupHost() },
                containerColor = Color.Transparent
            ) {
                val useSoftGlass = blurEnabled && materialStyle == MiuixMaterialStyle.SOFT_GLASS
                val useLiquidNavBar = navigationBarStyle == MiuixNavigationBarStyle.LIQUID
                val useGlassNavBar = useSoftGlass || useLiquidNavBar
                val targetBottomBarVisible =
                    (if (!useGlassNavBar && navigationBarStyle == MiuixNavigationBarStyle.NORMAL) true else bottomBarVisible) &&
                        pageStack.isEmpty()
                val topIsFullScreenLyrics = pageStack.lastOrNull() is AppPage.LyricsPlayback
                val hasBottomBar = !layoutInfo.useNavigationRail
                val showNavigationRail = layoutInfo.useNavigationRail && !topIsFullScreenLyrics
                val useGlassNavRail = showNavigationRail && useSoftGlass
                val showBottomBar = hasBottomBar && targetBottomBarVisible
                var navigationBounds by remember { mutableStateOf(Rect.Zero) }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surface)
                ) {
                    if (showNavigationRail && !useGlassNavRail) {
                        MiuixTopLevelNavigationRail(
                            currentDestination = TopLevelDestination.entries[pagerState.currentPage],
                            onNavigate = navigateTab,
                            expandable = layoutInfo.showNavigationRailToggle,
                            expandedByDefault = layoutInfo.expandNavigationRailByDefault,
                        )
                    }
                    val glassRailState = rememberGlassNavigationRailState(
                        initialExpanded = layoutInfo.expandNavigationRailByDefault
                    )
                    LaunchedEffect(layoutInfo.expandNavigationRailByDefault) {
                        glassRailState.expanded = layoutInfo.expandNavigationRailByDefault
                    }
                    val glassRailTitleAlpha: () -> Float = remember(useGlassNavRail, glassRailState) {
                        if (useGlassNavRail) {
                            { glassRailState.progress }
                        } else {
                            { 1f }
                        }
                    }
                    val glassRailObstructionStart: () -> Dp = remember(useGlassNavRail, glassRailState) {
                        if (useGlassNavRail) {
                            {
                                if (!glassRailState.expanded) glassRailState.collapsedStart else Dp.Unspecified
                            }
                        } else {
                            { Dp.Unspecified }
                        }
                    }
                    CompositionLocalProvider(
                        LocalAdaptiveHasStartRail provides (showNavigationRail && !useGlassNavRail),
                        LocalMiuixGlassRailTitleAlpha provides glassRailTitleAlpha,
                        LocalMiuixGlassRailCenterObstructionStart provides glassRailObstructionStart,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(if (showNavigationRail) Modifier.clipToBounds() else Modifier)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (useGlassNavRail) Modifier.layerBackdrop(sidebarBackdrop) else Modifier)
                            ) {
                            PageStackHost(
                                stack = pageStack,
                                onPop = popPage,
                                backdropColor = MiuixTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (useGlassNavRail) {
                                            Modifier.layout { measurable, constraints ->
                                                val inset = ((GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth).toPx() * glassRailState.progress)
                                                    .roundToInt()
                                                    .coerceIn(0, constraints.maxWidth)
                                                val placeable = measurable.measure(constraints.offset(horizontal = -inset))
                                                layout(constraints.maxWidth, placeable.height) {
                                                    placeable.placeRelative(inset, 0)
                                                }
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .onGloballyPositioned {
                                        navigationBounds = it.boundsInWindow()
                                    },
                                useMiuixNavForDefault = true,
                                pageExpansion = { (it as? AppPage.LyricsPlayback)?.expansion },
                                backgroundContent = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clipToBounds()
                                            .then(
                                                if (blurEnabled) {
                                                    Modifier.layerBackdrop(backdrop)
                                                } else {
                                                    Modifier.background(MiuixTheme.colorScheme.surface)
                                                }
                                            )
                                    ) {
                                        HorizontalPager(
                                            state = pagerState,
                                            modifier = Modifier.fillMaxSize()
                                        ) { page ->
                                            when (TopLevelDestination.entries[page]) {
                                                TopLevelDestination.HOME -> MiuixMainScreen(
                                                    versionText = versionText,
                                                    isDebugBuild = BuildConfig.DEBUG,
                                                    onOpenSettings = {},
                                                    onOpenPersonalization = { pushPage(AppPage.CustomSettings()) },
                                                    onOpenWhitelist = {},
                                                    onOpenDebug = { openDebugCenter() },
                                                    onOpenPromotedSettings = { openPromotedSettings() },
                                                    onStatusCardTap = {
                                                        MediaMonitorService.requestRebind(this@MainActivity)
                                                        Toast.makeText(this@MainActivity, "Requesting Rebind...", Toast.LENGTH_SHORT).show()
                                                    },
                                                    onOpenOnlineLyricRematch = { pushPage(AppPage.OnlineLyricDebug) },
                                                    extraBottomPadding = if (hasBottomBar) 116.dp else 24.dp,
                                                    onBottomBarVisibilityChange = { bottomBarVisible = it },
                                                    onOpenLyricsPlayback = { anchor, start ->
                                                        if (pageStack.isEmpty()) {
                                                            pushPage(AppPage.LyricsPlayback(PageExpansion.fromWindowBounds(anchor, navigationBounds), start))
                                                        }
                                                    },
                                                )

                                                TopLevelDestination.PARSER_RULES -> MiuixParserRuleScreen(
                                                    showBackButton = false,
                                                    extraBottomPadding = if (hasBottomBar) 92.dp else 0.dp,
                                                    onBottomBarVisibilityChange = { bottomBarVisible = it },
                                                    onOpenFaq = { pushPage(AppPage.Faq) },
                                                    onOpenRuleEditor = { pkg, name ->
                                                        pushPage(AppPage.ParserRuleEditor(packageName = pkg, suggestedName = name, isTemplate = false))
                                                    },
                                                    onOpenTemplateEditor = {
                                                        pushPage(AppPage.ParserRuleEditor(packageName = null, suggestedName = null, isTemplate = true))
                                                    },
                                                    selectedDetailKey = navViewModel.selectedParserRuleKey,
                                                    onSelectDetailKey = navViewModel::selectParserRule,
                                                    detailDraftProvider = navViewModel::parserRuleDraft,
                                                    onClearDetailDraft = navViewModel::clearParserRuleDraft
                                                )

                                                TopLevelDestination.SETTINGS -> {
                                                    val selectSettingsDetail = navViewModel::selectSettingsDetail
                                                    if (layoutInfo.useMasterDetail) {
                                                        BackHandler(
                                                            enabled = pageStack.isEmpty() &&
                                                                pagerState.currentPage == TopLevelDestination.SETTINGS.ordinal &&
                                                                navViewModel.hasSettingsParent,
                                                            onBack = navViewModel::popSettingsDetail
                                                        )
                                                        val activeDetail = navViewModel.activeSettingsDetail
                                                        val selectedTarget = (navViewModel.selectedSettingsDetail
                                                            ?: AppPage.CapsuleNotification()).toSettingsDetailTarget()
                                                        CompositionLocalProvider(
                                                            LocalMiuixRootBackdrop provides backdrop
                                                        ) {
                                                            AdaptiveTwoPane(
                                                                startWeight = 0.38f,
                                                                dividerColor = MiuixTheme.colorScheme.dividerLine,
                                                                modifier = Modifier.fillMaxSize(),
                                                                startPane = {
                                                                    MiuixSettingsScreen(
                                                                        thirdPartyImporter = thirdPartyImporter,
                                                                        onCheckUpdate = { performUpdateCheckFromMain() },
                                                                        onShowDiagnostics = { selectSettingsDetail(AppPage.Diagnostics) },
                                                                        updateVersionText = getVersionNameForUi(),
                                                                        updateCodenameText = BuildConfig.VERSION_CODENAME,
                                                                        updateBuildText = BuildConfig.GIT_COMMIT_HASH,
                                                                        onOpenCustomSettings = { selectSettingsDetail(AppPage.CustomSettings()) },
                                                                        onOpenCapsuleNotification = { selectSettingsDetail(AppPage.CapsuleNotification()) },
                                                                        onOpenDesktopLyrics = { selectSettingsDetail(AppPage.DesktopLyrics()) },
                                                                        onOpenFullscreenPlayback = { selectSettingsDetail(AppPage.FullscreenPlayback()) },
                                                                        onOpenCommunity = { selectSettingsDetail(AppPage.Community) },
                                                                        onOpenFaq = { selectSettingsDetail(AppPage.Faq) },
                                                                        onOpenAbout = { selectSettingsDetail(AppPage.About) },
                                                                        onOpenLocalLyricDirectories = { selectSettingsDetail(AppPage.LocalLyricDirectories) },
                                                                        onOpenLocalLyricDirectory = { uri, name ->
                                                                            navViewModel.pushSettingsDetail(
                                                                                AppPage.LocalLyricDirectory(uri.toString(), name)
                                                                            )
                                                                        },
                                                                        onOpenOnlineLyricRematch = { selectSettingsDetail(AppPage.OnlineLyricDebug) },
                                                                        onOpenLastFm = { selectSettingsDetail(AppPage.LastFm()) },
                                                                        onOpenCacheManagement = { selectSettingsDetail(AppPage.CacheManagement) },
                                                                        onOpenLab = { selectSettingsDetail(AppPage.Lab()) },
                                                                        onNavigateAction = { action -> action.toAppPage()?.let(selectSettingsDetail) },
                                                                        showBackButton = false,
                                                                        extraBottomPadding = 0.dp,
                                                                        onBottomBarVisibilityChange = { bottomBarVisible = it },
                                                                        isMasterPane = true,
                                                                        selectedDetailTarget = selectedTarget
                                                                    )
                                                                },
                                                                endPane = {
                                                                    CompositionLocalProvider(
                                                                        LocalAdaptiveHasStartRail provides true,
                                                                        LocalRelatedSettingsNavigator provides navViewModel.navigateSettingsDetail,
                                                                    ) {
                                                                        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                                                                            key(activeDetail) {
                                                                                MiuixAppPage(
                                                                                    page = activeDetail,
                                                                                    showBackButton = navViewModel.hasSettingsParent,
                                                                                    onBack = navViewModel::popSettingsDetail,
                                                                                    onPushPage = navViewModel::pushSettingsDetail,
                                                                                    onNavigate = navViewModel.navigateSettingsDetail
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            )
                                                        }
                                                    } else {
                                                        MiuixSettingsScreen(
                                                            thirdPartyImporter = thirdPartyImporter,
                                                            onCheckUpdate = { performUpdateCheckFromMain() },
                                                            onShowDiagnostics = { pushPage(AppPage.Diagnostics) },
                                                            updateVersionText = getVersionNameForUi(),
                                                            updateCodenameText = BuildConfig.VERSION_CODENAME,
                                                            updateBuildText = BuildConfig.GIT_COMMIT_HASH,
                                                            onOpenCustomSettings = {
                                                                pushPage(AppPage.CustomSettings())
                                                            },
                                                            onOpenCapsuleNotification = { pushPage(AppPage.CapsuleNotification()) },
                                                            onOpenDesktopLyrics = { pushPage(AppPage.DesktopLyrics()) },
                                                            onOpenFullscreenPlayback = { pushPage(AppPage.FullscreenPlayback()) },
                                                            onOpenCommunity = { pushPage(AppPage.Community) },
                                                            onOpenFaq = { pushPage(AppPage.Faq) },
                                                            onOpenAbout = { pushPage(AppPage.About) },
                                                            onOpenLocalLyricDirectories = { pushPage(AppPage.LocalLyricDirectories) },
                                                            onOpenLocalLyricDirectory = { uri, name ->
                                                                pushPage(AppPage.LocalLyricDirectory(uri.toString(), name))
                                                            },
                                                            onOpenOnlineLyricRematch = { pushPage(AppPage.OnlineLyricDebug) },
                                                            onOpenLastFm = { pushPage(AppPage.LastFm()) },
                                                            onOpenCacheManagement = { pushPage(AppPage.CacheManagement) },
                                                            onOpenLab = { pushPage(AppPage.Lab()) },
                                                            onNavigateAction = handleNavigate,
                                                            showBackButton = false,
                                                            extraBottomPadding = if (hasBottomBar) 92.dp else 0.dp,
                                                            onBottomBarVisibilityChange = { bottomBarVisible = it }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (hasBottomBar) {
                                        if (useGlassNavBar) {
                                            // Keep the tapped tab selected while the pager animation catches up.
                                            var pendingDestination by remember(pagerState) {
                                                mutableStateOf<TopLevelDestination?>(null)
                                            }
                                            LaunchedEffect(pagerState, pendingDestination) {
                                                val target = pendingDestination ?: return@LaunchedEffect
                                                navViewModel.activateTab(target)
                                                try {
                                                    pagerState.animateScrollToPage(target.ordinal)
                                                } finally {
                                                    if (pendingDestination == target) pendingDestination = null
                                                }
                                            }
                                            val destination = pendingDestination ?: TopLevelDestination.entries[pagerState.currentPage]
                                            if (useLiquidNavBar) {
                                                AdaptiveNavBottomBarContainer(
                                                    visible = showBottomBar,
                                                    modifier = Modifier.align(Alignment.BottomCenter),
                                                ) {
                                                    MiuixTopLevelLiquidGlassNavigationBar(
                                                        currentDestination = destination,
                                                        onNavigate = {
                                                            if (showBottomBar && it != destination) pendingDestination = it
                                                        },
                                                        onDragNavigate = {
                                                            if (showBottomBar) {
                                                                // A reversal can arrive before recomposition. Always apply
                                                                // the latest crossing, superseding any tap animation.
                                                                pendingDestination = null
                                                                pagerState.requestScrollToPage(it.ordinal)
                                                            }
                                                        },
                                                        backdrop = if (blurEnabled) backdrop else null,
                                                    )
                                                }
                                            } else {
                                                MiuixTopLevelGlassNavigationBar(
                                                    currentDestination = destination,
                                                    onNavigate = { pendingDestination = it },
                                                    backdrop = if (blurEnabled) backdrop else null,
                                                    visible = targetBottomBarVisible,
                                                    modifier = Modifier.align(Alignment.BottomCenter),
                                                )
                                            }
                                        } else {
                                            AdaptiveNavBottomBarContainer(
                                                visible = showBottomBar,
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .then(
                                                        if (navigationBarStyle == MiuixNavigationBarStyle.FLOATING) {
                                                            Modifier.padding(horizontal = 4.dp)
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                            ) {
                                                val current = TopLevelDestination.entries[pagerState.currentPage]
                                                if (navigationBarStyle == MiuixNavigationBarStyle.FLOATING) {
                                                    MiuixTopLevelFloatingNavigationBar(current, navigateTab)
                                                } else {
                                                    MiuixTopLevelNavigationBar(current, navigateTab)
                                                }
                                            }
                                        }
                                    }

                                    MiuixSnackbarHost(
                                        state = snackbarHostState,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = if (showBottomBar) 82.dp else 16.dp),
                                        content = { data -> MiuixBlurSnackbar(data = data) }
                                    )

                                    if (updateReleaseInfo != null) {
                                        MiuixUpdateDialog(
                                            show = true,
                                            releaseInfo = updateReleaseInfo!!,
                                            onDismiss = { updateReleaseInfo = null },
                                            onIgnore = { version ->
                                                UpdateChecker.setIgnoredVersion(this@MainActivity, version)
                                                AppLogger.getInstance().log("Update", "Ignored version: $version")
                                            }
                                        )
                                    }
                                },
                                pageContent = { page ->
                                    MiuixAppPage(
                                        page = page,
                                        onBack = popPage,
                                        onPushPage = pushPage,
                                        onNavigate = handleNavigate
                                    )
                                }
                            )
                            }
                            if (useGlassNavRail) {
                                MiuixTopLevelGlassNavigationRail(
                                    currentDestination = TopLevelDestination.entries[pagerState.currentPage],
                                    onNavigate = navigateTab,
                                    backdrop = sidebarBackdrop,
                                    expandable = layoutInfo.showNavigationRailToggle,
                                    expandedByDefault = layoutInfo.expandNavigationRailByDefault,
                                    state = glassRailState,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun maybeHandleUpdateSnackbarIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_SHOW_DEBUG_UPDATE_SNACKBAR, false) != true) return
        pendingUpdateSnackbarReleaseInfo = UpdateChecker.ReleaseInfo(
            tagName = intent.getStringExtra(EXTRA_DEBUG_UPDATE_TAG) ?: "Debug.Version_C999",
            name = "Debug update prompt",
            body = buildDebugUpdateBody(),
            htmlUrl = "https://github.com/FrancoGiudans/Capsulyric/releases",
            publishedAt = "",
            prerelease = true
        )
        intent.removeExtra(EXTRA_SHOW_DEBUG_UPDATE_SNACKBAR)
        intent.removeExtra(EXTRA_DEBUG_UPDATE_TAG)
    }

    private fun maybeHandleStartupSnackbarIntent(intent: Intent?) {
        val message = intent?.getStringExtra(EXTRA_STARTUP_SNACKBAR_MESSAGE)
        if (message.isNullOrBlank()) return
        pendingStartupSnackbarMessage = message
        intent.removeExtra(EXTRA_STARTUP_SNACKBAR_MESSAGE)
    }

    private fun maybeHandleOpenLyricsPlaybackIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_LYRICS_PLAYBACK, false) != true) return
        val session = intent.getParcelableExtra(EXTRA_LYRICS_SESSION, MediaSession.Token::class.java)
        val key = intent.getStringArrayListExtra(EXTRA_LYRICS_TRACK)
        intent.removeExtra(EXTRA_OPEN_LYRICS_PLAYBACK)
        intent.removeExtra(EXTRA_LYRICS_SESSION)
        intent.removeExtra(EXTRA_LYRICS_TRACK)
        pendingOpenLyricsPlayback = if (session != null && key != null) LyricsPlaybackRequest(session, key) else null
    }

    private fun buildDebugUpdateBody(): String {
        val isChinese = resources.configuration.locales[0].language == "zh"
        return if (isChinese) {
            "## \uD83C\uDDE8\uD83C\uDDF3\n- 这是 Debug Center 触发的测试更新提示。\n- 点击 Snackbar 的查看按钮会打开完整更新弹窗。"
        } else {
            "## \uD83C\uDDEC\uD83C\uDDE7\n- This is a debug-triggered update prompt.\n- Tap the snackbar action to open the full update dialog."
        }
    }

    private fun openDebugCenter() {
        try {
            val clazz = Class.forName("com.example.islandlyrics.DebugCenterActivity")
            startActivity(Intent(this@MainActivity, clazz))
        } catch (_: Exception) {
            Toast.makeText(this@MainActivity, "Debug Activity not found", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getVersionNameForUi(): String {
        return try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "Unknown"
        } catch (_: Exception) {
            "Unknown"
        }
    }

    private fun performUpdateCheckFromMain() {
        if (OfflineModeManager.isEnabled(this)) {
            Toast.makeText(this, R.string.offline_mode_network_blocked, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "Checking for updates...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                val release = UpdateChecker.checkForUpdate(this@MainActivity)
                if (release != null) {
                    updateReleaseInfo = release
                    AppLogger.getInstance().log("MainActivity", "Update found from settings page: ${UpdateChecker.getComparableVersion(release)}")
                } else {
                    Toast.makeText(this@MainActivity, R.string.update_no_update, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, R.string.update_check_failed, Toast.LENGTH_SHORT).show()
                AppLogger.getInstance().log("MainActivity", "Settings-page update check failed: ${e.message}")
            }
        }
    }

    private fun performAboutUpdateCheck() {
        if (OfflineModeManager.isEnabled(this)) {
            Toast.makeText(this, R.string.offline_mode_network_blocked, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "Checking for updates...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                val release = UpdateChecker.checkForUpdate(this@MainActivity)
                if (release != null) {
                    aboutReleaseDialogState = ReleaseDialogState(
                        releaseInfo = release,
                        mode = ReleaseDialogMode.UPDATE_AVAILABLE
                    )
                    AppLogger.getInstance().log("About", "Update found: ${UpdateChecker.getComparableVersion(release)}")
                } else {
                    Toast.makeText(this@MainActivity, R.string.update_no_update, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, R.string.update_check_failed, Toast.LENGTH_SHORT).show()
                AppLogger.getInstance().log("About", "Update check failed: ${e.message}")
            }
        }
    }

    private fun showCurrentVersionChangelogFromMain() {
        if (OfflineModeManager.isEnabled(this)) {
            Toast.makeText(this, R.string.offline_mode_network_blocked, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, R.string.update_current_version_changelog_loading, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                val release = UpdateChecker.fetchReleaseForVersion(this@MainActivity)
                if (release != null) {
                    aboutReleaseDialogState = ReleaseDialogState(
                        releaseInfo = release,
                        mode = ReleaseDialogMode.CURRENT_VERSION_CHANGELOG
                    )
                    AppLogger.getInstance().log(
                        "About",
                        "Current version changelog found: ${UpdateChecker.getComparableVersion(release)}"
                    )
                } else {
                    aboutReleaseLookupMessage = getString(R.string.update_current_version_changelog_unavailable_message)
                }
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, R.string.update_check_failed, Toast.LENGTH_SHORT).show()
                AppLogger.getInstance().log("About", "Current version changelog lookup failed: ${e.message}")
            }
        }
    }

    @Composable
    private fun MaterialAppPage(
        page: AppPage,
        onBack: () -> Unit,
        onPushPage: (AppPage) -> Unit,
        onNavigate: (SettingsSearchAction.Navigate) -> Unit,
        showBackButton: Boolean = true,
    ) {
        when (page) {
            is AppPage.LyricsPlayback -> {
                val prefs = remember { AppPreferences.of(this@MainActivity) }
                var blurEnabled by remember { mutableStateOf(prefs.getBoolean(AppPreferences.Keys.CARD_BLUR_ENABLED, false)) }
                var materialStyle by remember { mutableStateOf(AppPreferences.miuixMaterialStyle(prefs)) }
                DisposableEffect(prefs) {
                    val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                        when (key) {
                            AppPreferences.Keys.CARD_BLUR_ENABLED -> blurEnabled = prefs.getBoolean(key, false)
                            AppPreferences.Keys.MIUIX_MATERIAL_STYLE -> materialStyle = AppPreferences.miuixMaterialStyle(prefs)
                        }
                    }
                    prefs.registerOnSharedPreferenceChangeListener(listener)
                    onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
                }
                CompositionLocalProvider(
                    LocalMiuixBlurEnabled provides blurEnabled,
                    LocalMiuixMaterialStyle provides materialStyle,
                    LocalMiuixPopupHostAvailable provides true,
                ) {
                    MiuixLyricsPlaybackScreen(
                        start = page.start,
                        onBack = onBack,
                        onOpenOnlineLyricRematch = { onPushPage(AppPage.OnlineLyricDebug) },
                        oledClockMode = navViewModel.lyricsPlaybackOledClockMode,
                        onOledClockModeChange = { navViewModel.lyricsPlaybackOledClockMode = it },
                        orientationOverridden = navViewModel.lyricsPlaybackOrientationOverridden,
                        onOrientationOverriddenChange = { navViewModel.lyricsPlaybackOrientationOverridden = it },
                    )
                }
            }
            is AppPage.CustomSettings -> AppUiScreen(
                onBack = onBack, targetItemKey = page.targetItemKey, onNavigate = onNavigate, showBackButton = showBackButton
            )
            is AppPage.CapsuleNotification -> CapsuleNotificationScreen(
                onBack = onBack, initialTab = page.initialTab, targetItemKey = page.targetItemKey,
                onNavigate = onNavigate, showBackButton = showBackButton
            )
            is AppPage.DesktopLyrics -> DesktopLyricsScreen(
                onBack = onBack, targetItemKey = page.targetItemKey, onNavigate = onNavigate, showBackButton = showBackButton
            )
            is AppPage.FullscreenPlayback -> FullscreenPlaybackSettingsScreen(
                onBack = onBack, targetItemKey = page.targetItemKey, onNavigate = onNavigate, showBackButton = showBackButton
            )
            AppPage.Community -> CommunityScreen(onBack = onBack, showBackButton = showBackButton)
            AppPage.LocalLyricDirectories -> LocalLyricDirectoriesScreen(
                onBack = onBack,
                showBackButton = showBackButton,
                onOpenDirectory = { uri, name ->
                    onPushPage(AppPage.LocalLyricDirectory(uri.toString(), name))
                }
            )
            AppPage.Faq -> FAQScreen(onBack = onBack, showBackButton = showBackButton)
            AppPage.About -> AboutScreen(
                updateVersionText = getVersionNameForUi(),
                updateCodenameText = BuildConfig.VERSION_CODENAME,
                updateBuildText = BuildConfig.GIT_COMMIT_HASH,
                onCheckUpdate = { performAboutUpdateCheck() },
                onViewCurrentVersionChangelog = { showCurrentVersionChangelogFromMain() },
                onBack = onBack,
                releaseDialogState = aboutReleaseDialogState,
                onReleaseDialogDismiss = { aboutReleaseDialogState = null },
                onUpdateIgnore = { version ->
                    UpdateChecker.setIgnoredVersion(this@MainActivity, version)
                    AppLogger.getInstance().log("Update", "Ignored version: $version")
                },
                releaseLookupMessage = aboutReleaseLookupMessage,
                onReleaseLookupMessageDismiss = { aboutReleaseLookupMessage = null },
                showBackButton = showBackButton,
            )
            AppPage.Diagnostics -> DiagnosticsScreen(
                onBack = onBack,
                onOpenLogViewer = { onPushPage(AppPage.LogViewer) },
                showBackButton = showBackButton,
            )
            AppPage.OnlineLyricDebug -> OnlineLyricDebugScreen(onBack = onBack, showBackButton = showBackButton)
            is AppPage.LastFm -> LastFmSettingsScreen(onBack = onBack, showBackButton = showBackButton, targetItemKey = page.targetItemKey)
            AppPage.AppleMusic -> AppleMusicSettingsScreen(onBack = onBack, showBackButton = showBackButton)
            AppPage.ParserRules -> ParserRuleScreen(
                inlineEditor = navViewModel.permissionsEditor,
                onBack = onBack,
                showBackButton = showBackButton,
                onOpenFaq = { onPushPage(AppPage.Faq) },
            )
            AppPage.CacheManagement -> CacheManagementScreen(onBack = onBack, showBackButton = showBackButton)
            is AppPage.Lab -> LabScreen(
                onBack = onBack, targetItemKey = page.targetItemKey,
                onOpenCapsuleNotification = { onPushPage(AppPage.CapsuleNotification()) },
                showBackButton = showBackButton,
            )
            AppPage.LogViewer -> LogViewerScreen(onBack = onBack, showBackButton = showBackButton)
            is AppPage.LocalLyricDirectory -> LocalLyricDirectoryScreen(
                directoryUri = page.directoryUri.toUri(),
                directoryName = page.directoryName,
                onBack = onBack,
                showBackButton = showBackButton,
            )
            is AppPage.ParserRuleEditor -> {
                val context = LocalContext.current
                val existingRule = remember(page.packageName, page.isTemplate) {
                    if (page.isTemplate) {
                        ParserRuleHelper.loadDefaultTemplate(context) ?: ParserRuleHelper.createDefaultRule(context, "")
                    } else if (!page.packageName.isNullOrBlank()) {
                        ParserRuleHelper.loadRules(context).firstOrNull { it.packageName == page.packageName }
                            ?: ParserRuleHelper.createDefaultRule(context, page.packageName).copy(customName = page.suggestedName)
                    } else {
                        ParserRuleHelper.createDefaultRule(context, "").copy(customName = page.suggestedName)
                    }
                }
                ParserRuleEditorScreen(
                    initialRule = existingRule,
                    draft = remember(page) { navViewModel.editorDraft(page, existingRule) },
                    isNewRule = !page.isTemplate && (page.packageName.isNullOrBlank() || ParserRuleHelper.loadRules(context).none { it.packageName == page.packageName }),
                    isTemplate = page.isTemplate,
                    showBackButton = showBackButton,
                    onBack = onBack,
                    onDelete = { rule ->
                        if (page.isTemplate) {
                            ParserRuleHelper.clearDefaultTemplate(context)
                        } else {
                            val updatedRules = ParserRuleHelper.loadRules(context).toMutableList()
                            updatedRules.removeAll { it.packageName == rule.packageName }
                            ParserRuleHelper.saveRules(context, updatedRules)
                        }
                        onBack()
                    },
                    onSaved = { rule ->
                        if (page.isTemplate) {
                            ParserRuleHelper.saveDefaultTemplate(context, rule)
                        } else {
                            val updatedRules = ParserRuleHelper.loadRules(context).toMutableList()
                            val idx = updatedRules.indexOfFirst { it.packageName == rule.packageName }
                            if (idx >= 0) {
                                updatedRules[idx] = rule
                            } else {
                                updatedRules.add(rule)
                            }
                            ParserRuleHelper.saveRules(context, updatedRules)
                        }
                        onBack()
                    },
                    onOpenFaq = { onPushPage(AppPage.Faq) }
                )
            }
        }
    }

    @Composable
    private fun MiuixAppPage(
        page: AppPage,
        onBack: () -> Unit,
        onPushPage: (AppPage) -> Unit,
        onNavigate: (SettingsSearchAction.Navigate) -> Unit,
        showBackButton: Boolean = true,
    ) {
        when (page) {
            is AppPage.LyricsPlayback -> MiuixLyricsPlaybackScreen(
                start = page.start,
                onBack = onBack,
                onOpenOnlineLyricRematch = { onPushPage(AppPage.OnlineLyricDebug) },
                oledClockMode = navViewModel.lyricsPlaybackOledClockMode,
                onOledClockModeChange = { navViewModel.lyricsPlaybackOledClockMode = it },
                orientationOverridden = navViewModel.lyricsPlaybackOrientationOverridden,
                onOrientationOverriddenChange = { navViewModel.lyricsPlaybackOrientationOverridden = it },
            )
            is AppPage.CustomSettings -> MiuixAppUiScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate,
                showBackButton = showBackButton,
            )
            is AppPage.CapsuleNotification -> MiuixCapsuleNotificationScreen(
                onBack = onBack,
                initialTab = page.initialTab,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate,
                showBackButton = showBackButton,
            )
            is AppPage.DesktopLyrics -> MiuixDesktopLyricsScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate,
                showBackButton = showBackButton,
            )
            is AppPage.FullscreenPlayback -> MiuixFullscreenPlaybackSettingsScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate,
                showBackButton = showBackButton,
            )
            AppPage.Community -> MiuixCommunityScreen(onBack = onBack, showBackButton = showBackButton)
            AppPage.LocalLyricDirectories -> MiuixLocalLyricDirectoriesScreen(
                onBack = onBack,
                showBackButton = showBackButton,
                onOpenDirectory = { uri, name ->
                    onPushPage(AppPage.LocalLyricDirectory(uri.toString(), name))
                }
            )
            AppPage.Faq -> MiuixFAQScreen(onBack = onBack, showBackButton = showBackButton)
            AppPage.About -> MiuixAboutScreen(
                updateVersionText = getVersionNameForUi(),
                updateCodenameText = BuildConfig.VERSION_CODENAME,
                updateBuildText = BuildConfig.GIT_COMMIT_HASH,
                onCheckUpdate = { performAboutUpdateCheck() },
                onViewCurrentVersionChangelog = { showCurrentVersionChangelogFromMain() },
                onBack = onBack,
                releaseDialogState = aboutReleaseDialogState,
                onReleaseDialogDismiss = { aboutReleaseDialogState = null },
                onUpdateIgnore = { version ->
                    UpdateChecker.setIgnoredVersion(this@MainActivity, version)
                    AppLogger.getInstance().log("Update", "Ignored version: $version")
                },
                releaseLookupMessage = aboutReleaseLookupMessage,
                onReleaseLookupMessageDismiss = { aboutReleaseLookupMessage = null },
                showBackButton = showBackButton,
            )
            AppPage.Diagnostics -> MiuixDiagnosticsScreen(
                onBack = onBack,
                onOpenLogViewer = { onPushPage(AppPage.LogViewer) },
                showBackButton = showBackButton,
            )
            AppPage.OnlineLyricDebug -> MiuixOnlineLyricDebugScreen(onBack = onBack, showBackButton = showBackButton)
            is AppPage.LastFm -> MiuixLastFmSettingsScreen(onBack = onBack, showBackButton = showBackButton, targetItemKey = page.targetItemKey)
            AppPage.AppleMusic -> MiuixAppleMusicSettingsScreen(onBack = onBack, showBackButton = showBackButton)
            AppPage.ParserRules -> MiuixParserRuleScreen(
                inlineEditor = navViewModel.permissionsEditor,
                onBack = onBack,
                showBackButton = showBackButton,
                onOpenFaq = { onPushPage(AppPage.Faq) },
            )
            AppPage.CacheManagement -> MiuixCacheManagementScreen(onBack = onBack, showBackButton = showBackButton)
            is AppPage.Lab -> MiuixLabScreen(
                onBack = onBack, targetItemKey = page.targetItemKey,
                onOpenCapsuleNotification = { onPushPage(AppPage.CapsuleNotification()) },
                showBackButton = showBackButton,
            )
            AppPage.LogViewer -> MiuixLogViewerScreen(onBack = onBack, showBackButton = showBackButton)
            is AppPage.LocalLyricDirectory -> MiuixLocalLyricDirectoryScreen(
                directoryUri = page.directoryUri.toUri(),
                directoryName = page.directoryName,
                onBack = onBack,
                showBackButton = showBackButton,
            )
            is AppPage.ParserRuleEditor -> {
                val context = LocalContext.current
                val existingRule = remember(page.packageName, page.isTemplate) {
                    if (page.isTemplate) {
                        ParserRuleHelper.loadDefaultTemplate(context) ?: ParserRuleHelper.createDefaultRule(context, "")
                    } else if (!page.packageName.isNullOrBlank()) {
                        ParserRuleHelper.loadRules(context).firstOrNull { it.packageName == page.packageName }
                            ?: ParserRuleHelper.createDefaultRule(context, page.packageName).copy(customName = page.suggestedName)
                    } else {
                        ParserRuleHelper.createDefaultRule(context, "").copy(customName = page.suggestedName)
                    }
                }
                MiuixParserRuleEditorScreen(
                    initialRule = existingRule,
                    draft = remember(page) { navViewModel.editorDraft(page, existingRule) },
                    isNewRule = !page.isTemplate && (page.packageName.isNullOrBlank() || ParserRuleHelper.loadRules(context).none { it.packageName == page.packageName }),
                    isTemplate = page.isTemplate,
                    showBackButton = showBackButton,
                    onBack = onBack,
                    onDelete = { rule ->
                        if (page.isTemplate) {
                            ParserRuleHelper.clearDefaultTemplate(context)
                        } else {
                            val updatedRules = ParserRuleHelper.loadRules(context).toMutableList()
                            updatedRules.removeAll { it.packageName == rule.packageName }
                            ParserRuleHelper.saveRules(context, updatedRules)
                        }
                        onBack()
                    },
                    onSaved = { rule ->
                        if (page.isTemplate) {
                            ParserRuleHelper.saveDefaultTemplate(context, rule)
                        } else {
                            val updatedRules = ParserRuleHelper.loadRules(context).toMutableList()
                            val idx = updatedRules.indexOfFirst { it.packageName == rule.packageName }
                            if (idx >= 0) {
                                updatedRules[idx] = rule
                            } else {
                                updatedRules.add(rule)
                            }
                            ParserRuleHelper.saveRules(context, updatedRules)
                        }
                        onBack()
                    },
                    onOpenFaq = { onPushPage(AppPage.Faq) }
                )
            }
        }
    }
}

// Local function references compare equal across pane changes, so rememberUpdatedState
// in PageStackHost would keep the callback from the previous tab.
internal fun MainNavigationViewModel.pageBackAction(singlePaneSettings: Boolean): () -> Unit =
    { popPage(singlePaneSettings) }

@Composable
internal fun topLevelNavigation(
    pager: PagerState,
    navigation: MainNavigationViewModel,
    singlePaneSettings: Boolean,
): (TopLevelDestination) -> Unit {
    val scope = rememberCoroutineScope()
    // A swipe can still be cancelled. Never re-activate the old tab during an animation.
    if (!pager.isScrollInProgress) {
        val settled = TopLevelDestination.entries[pager.settledPage]
        SideEffect { navigation.activateTab(settled) }
    }
    return { destination ->
        val dismissDetail = navigation.visiblePages(singlePaneSettings).isNotEmpty()
        navigation.activateTab(destination, dismissDetail)
        if (dismissDetail) {
            // A rail tap can dismiss a full-page detail, including on the same tab.
            pager.requestScrollToPage(destination.ordinal)
        } else {
            scope.launch { pager.animateScrollToPage(destination.ordinal) }
        }
    }
}

internal class MainNavigationViewModel : ViewModel() {
    private val pageStack = mutableStateListOf<AppPage>()
    private var activeTab: TopLevelDestination? = null
    val permissionsEditor = ParserRuleEditorOverlay()
    private val pageDrafts = mutableMapOf<AppPage.ParserRuleEditor, MutableState<ParserRuleEditorState>>()
    private val detailRuleDrafts = mutableMapOf<String, MutableState<ParserRuleEditorState>>()
    var selectedSettingsDetail by mutableStateOf<AppPage?>(null)
        private set
    private val settingsDetailSubStack = mutableStateListOf<AppPage>()
    val hasSettingsParent get() = settingsDetailSubStack.isNotEmpty()
    val activeSettingsDetail: AppPage
        get() = settingsDetailSubStack.lastOrNull() ?: selectedSettingsDetail ?: AppPage.CapsuleNotification()
    var selectedParserRuleKey by mutableStateOf<String?>(null)
        private set
    var lyricsPlaybackOledClockMode by mutableStateOf(false)
    var lyricsPlaybackOrientationOverridden by mutableStateOf(false)

    val navigateSettingsDetail: (SettingsSearchAction.Navigate) -> Unit = { action ->
        action.toAppPage()?.let(::pushSettingsDetail)
    }

    // Both layouts read the same path. The implicit capsule preview isn't a visit.
    fun visiblePages(singlePaneSettings: Boolean): List<AppPage> {
        return if (singlePaneSettings) listOfNotNull(selectedSettingsDetail) + settingsDetailSubStack + pageStack
        else pageStack.toList()
    }

    fun navigatePage(action: SettingsSearchAction.Navigate, singlePaneSettings: Boolean) {
        action.toAppPage()?.let { pushPage(it, singlePaneSettings) }
    }

    fun pushPage(page: AppPage, singlePaneSettings: Boolean) {
        if (page is AppPage.LyricsPlayback) {
            resetLyricsPlaybackSessionState()
        } else if (singlePaneSettings && pageStack.isEmpty()) {
            if (selectedSettingsDetail == null && !hasSettingsParent) selectSettingsDetail(page)
            else pushSettingsDetail(page, implicitRoot = false)
            return
        } else {
            val existing = pageStack.indexOfLast { it.matchesRelatedTarget(page) }
            if (existing >= 0) {
                while (pageStack.lastIndex > existing) {
                    val removed = pageStack.removeAt(pageStack.lastIndex)
                    if (removed is AppPage.ParserRuleEditor) pageDrafts.remove(removed)
                }
                releasePermissionsEditorIfRemoved()
                return
            }
        }
        pageStack.add(page)
    }

    fun editorDraft(page: AppPage.ParserRuleEditor, initial: ParserRule): MutableState<ParserRuleEditorState> {
        // A page may still be composed during its exit, after it was removed from the stack.
        if (page !in pageStack) return mutableStateOf(initial.toEditorState())
        return pageDrafts.getOrPut(page) { mutableStateOf(initial.toEditorState()) }
    }

    fun parserRuleDraft(detailKey: String, initial: ParserRule): MutableState<ParserRuleEditorState> {
        return detailRuleDrafts.getOrPut(detailKey) { mutableStateOf(initial.toEditorState()) }
    }

    fun clearParserRuleDraft(detailKey: String) {
        detailRuleDrafts.remove(detailKey)
    }

    fun popPage(singlePaneSettings: Boolean) {
        when {
            pageStack.isNotEmpty() -> {
                val removed = pageStack.removeAt(pageStack.lastIndex)
                if (removed is AppPage.ParserRuleEditor) pageDrafts.remove(removed)
            }
            singlePaneSettings && hasSettingsParent -> return popSettingsDetail()
            singlePaneSettings -> selectedSettingsDetail = null
        }
        releasePermissionsEditorIfRemoved()
    }

    fun activateTab(destination: TopLevelDestination, dismissDetail: Boolean = false) {
        if (dismissDetail || (activeTab != null && activeTab != destination)) clearPages()
        activeTab = destination
    }

    // A child can be opened on the incoming page before a swipe settles.
    fun openFromTab(destination: TopLevelDestination, page: AppPage, useMasterDetail: Boolean) {
        activateTab(destination)
        pushPage(page, singlePaneSettings = destination == TopLevelDestination.SETTINGS && !useMasterDetail)
    }

    fun selectParserRule(key: String?) {
        if (key != null) activateTab(TopLevelDestination.PARSER_RULES)
        if (selectedParserRuleKey != key) selectedParserRuleKey?.let(detailRuleDrafts::remove)
        selectedParserRuleKey = key
    }

    fun clearPages() {
        pageStack.clear()
        selectedSettingsDetail = null
        settingsDetailSubStack.clear()
        selectedParserRuleKey = null
        pageDrafts.clear()
        detailRuleDrafts.clear()
        permissionsEditor.clear()
    }

    fun selectSettingsDetail(page: AppPage) {
        activateTab(TopLevelDestination.SETTINGS)
        selectedSettingsDetail = page
        settingsDetailSubStack.clear()
        releasePermissionsEditorIfRemoved()
    }

    fun popSettingsDetail() {
        settingsDetailSubStack.removeLastOrNull()
        releasePermissionsEditorIfRemoved()
    }

    private fun releasePermissionsEditorIfRemoved() {
        if (selectedSettingsDetail != AppPage.ParserRules && AppPage.ParserRules !in settingsDetailSubStack &&
            AppPage.ParserRules !in pageStack
        ) permissionsEditor.clear()
    }

    fun pushSettingsDetail(page: AppPage, implicitRoot: Boolean = true) {
        activateTab(TopLevelDestination.SETTINGS)
        // A related-settings link back to a parent keeps its original arguments.
        val rootDetail = selectedSettingsDetail ?: if (implicitRoot) AppPage.CapsuleNotification() else null
        if (rootDetail?.matchesRelatedTarget(page) == true) {
            settingsDetailSubStack.clear()
            releasePermissionsEditorIfRemoved()
            return
        }
        val parent = settingsDetailSubStack.indexOfLast { it.matchesRelatedTarget(page) }
        if (parent < 0) {
            settingsDetailSubStack.add(page)
        } else {
            while (settingsDetailSubStack.lastIndex > parent) popSettingsDetail()
        }
    }

    fun resetLyricsPlaybackSessionState() {
        lyricsPlaybackOledClockMode = false
        lyricsPlaybackOrientationOverridden = false
    }

    fun sanitizeRestoredTransitions() {
        for (i in pageStack.indices) {
            val page = pageStack[i]
            if (page is AppPage.LyricsPlayback && page.expansion != null) {
                pageStack[i] = page.copy(expansion = null)
            }
        }
    }
}

private fun AppPage.withoutSearchTarget(): AppPage = when (this) {
    is AppPage.CustomSettings -> copy(targetItemKey = null)
    is AppPage.CapsuleNotification -> copy(
        initialTab = initialTab ?: CustomSettingsTab.CAPSULE,
        targetItemKey = null
    )
    is AppPage.DesktopLyrics -> copy(targetItemKey = null)
    is AppPage.FullscreenPlayback -> copy(targetItemKey = null)
    is AppPage.LastFm -> copy(targetItemKey = null)
    is AppPage.Lab -> copy(targetItemKey = null)
    else -> this
}

private fun AppPage.matchesRelatedTarget(target: AppPage): Boolean {
    if (this == target) return true
    val normalizedTarget = if (target is AppPage.CapsuleNotification && target.initialTab == null) {
        target.copy(initialTab = CustomSettingsTab.CAPSULE)
    } else target
    return withoutSearchTarget() == normalizedTarget
}

private fun AppPage.toSettingsDetailTarget(): SettingsNavigationTarget? = when (this) {
    is AppPage.CapsuleNotification -> SettingsNavigationTarget.CAPSULE_NOTIFICATION
    is AppPage.CustomSettings -> SettingsNavigationTarget.APP_UI
    is AppPage.DesktopLyrics -> SettingsNavigationTarget.DESKTOP_LYRICS
    is AppPage.FullscreenPlayback -> SettingsNavigationTarget.FULLSCREEN_PLAYBACK
    AppPage.Community -> SettingsNavigationTarget.COMMUNITY
    AppPage.LocalLyricDirectories, is AppPage.LocalLyricDirectory -> SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES
    AppPage.Faq -> SettingsNavigationTarget.FAQ
    AppPage.About -> SettingsNavigationTarget.ABOUT
    AppPage.Diagnostics, AppPage.LogViewer -> SettingsNavigationTarget.DIAGNOSTICS
    AppPage.OnlineLyricDebug -> SettingsNavigationTarget.ONLINE_LYRIC_REMATCH
    is AppPage.LastFm -> SettingsNavigationTarget.LAST_FM
    AppPage.AppleMusic -> SettingsNavigationTarget.APPLE_MUSIC
    AppPage.ParserRules, is AppPage.ParserRuleEditor -> SettingsNavigationTarget.PARSER_RULES
    AppPage.CacheManagement -> SettingsNavigationTarget.CACHE_MANAGEMENT
    is AppPage.Lab -> SettingsNavigationTarget.LAB
    is AppPage.LyricsPlayback -> null
}

internal sealed class AppPage {
    data class LyricsPlayback(val expansion: PageExpansion?, val start: LyricsPlaybackStart) : AppPage()
    data class CustomSettings(val targetItemKey: String? = null) : AppPage()
    data class CapsuleNotification(val initialTab: CustomSettingsTab? = null, val targetItemKey: String? = null) : AppPage()
    data class DesktopLyrics(val targetItemKey: String? = null) : AppPage()
    data class FullscreenPlayback(val targetItemKey: String? = null) : AppPage()
    data object Community : AppPage()
    data object LocalLyricDirectories : AppPage()
    data object Faq : AppPage()
    data object About : AppPage()
    data object Diagnostics : AppPage()
    data object OnlineLyricDebug : AppPage()
    data class LastFm(val targetItemKey: String? = null) : AppPage()
    data object AppleMusic : AppPage()
    data object ParserRules : AppPage()
    data object CacheManagement : AppPage()
    data class Lab(val targetItemKey: String? = null) : AppPage()
    data object LogViewer : AppPage()
    data class LocalLyricDirectory(
        val directoryUri: String,
        val directoryName: String
    ) : AppPage()
    data class ParserRuleEditor(
        val packageName: String?,
        val suggestedName: String?,
        val isTemplate: Boolean = false
    ) : AppPage()
}

private fun SettingsSearchAction.Navigate.toAppPage(): AppPage? = when (target) {
    SettingsNavigationTarget.MAIN_SETTINGS -> null
    SettingsNavigationTarget.CAPSULE_NOTIFICATION -> AppPage.CapsuleNotification(tab, targetItemKey)
    SettingsNavigationTarget.APP_UI -> AppPage.CustomSettings(targetItemKey)
    SettingsNavigationTarget.DESKTOP_LYRICS -> AppPage.DesktopLyrics(targetItemKey)
    SettingsNavigationTarget.FULLSCREEN_PLAYBACK -> AppPage.FullscreenPlayback(targetItemKey)
    SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES -> AppPage.LocalLyricDirectories
    SettingsNavigationTarget.CACHE_MANAGEMENT -> AppPage.CacheManagement
    SettingsNavigationTarget.ONLINE_LYRIC_REMATCH -> AppPage.OnlineLyricDebug
    SettingsNavigationTarget.LAST_FM -> AppPage.LastFm(targetItemKey)
    SettingsNavigationTarget.APPLE_MUSIC -> AppPage.AppleMusic
    SettingsNavigationTarget.FAQ -> AppPage.Faq
    SettingsNavigationTarget.COMMUNITY -> AppPage.Community
    SettingsNavigationTarget.ABOUT -> AppPage.About
    SettingsNavigationTarget.DIAGNOSTICS -> AppPage.Diagnostics
    SettingsNavigationTarget.LAB -> AppPage.Lab(targetItemKey)
    SettingsNavigationTarget.PARSER_RULES -> AppPage.ParserRules
}

@Composable
private fun AdaptiveNavBottomBarContainer(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier,
    ) {
        content()
    }
}



