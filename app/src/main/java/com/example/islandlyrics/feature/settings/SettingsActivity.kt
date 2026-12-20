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

package com.example.islandlyrics.feature.settings

import com.example.islandlyrics.ui.navigation.BaseActivity
import com.example.islandlyrics.ui.navigation.PageStackHost
import com.example.islandlyrics.ui.navigation.PredictiveBackActivity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.islandlyrics.ui.miuix.theme.isMiuixEnabled
import com.example.islandlyrics.BuildConfig
import com.example.islandlyrics.R
import com.example.islandlyrics.core.update.UpdateChecker
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.feature.cache.material.CacheManagementScreen
import com.example.islandlyrics.feature.cache.miuix.MiuixCacheManagementScreen
import com.example.islandlyrics.feature.customsettings.material.CustomSettingsScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixCustomSettingsScreen
import com.example.islandlyrics.feature.diagnostics.material.DiagnosticsScreen
import com.example.islandlyrics.feature.diagnostics.miuix.MiuixDiagnosticsScreen
import com.example.islandlyrics.feature.faq.material.FAQScreen
import com.example.islandlyrics.feature.faq.miuix.MiuixFAQScreen
import com.example.islandlyrics.feature.lab.material.LabScreen
import com.example.islandlyrics.feature.lab.miuix.MiuixLabScreen
import com.example.islandlyrics.feature.settings.rememberThirdPartyImporter
import com.example.islandlyrics.feature.lastfm.material.LastFmSettingsScreen
import com.example.islandlyrics.feature.lastfm.miuix.MiuixLastFmSettingsScreen
import com.example.islandlyrics.feature.locallyrics.material.LocalLyricDirectoryScreen
import com.example.islandlyrics.feature.locallyrics.miuix.MiuixLocalLyricDirectoryScreen
import com.example.islandlyrics.feature.logviewer.material.LogViewerScreen
import com.example.islandlyrics.feature.logviewer.miuix.MiuixLogViewerScreen
import com.example.islandlyrics.feature.onlinelyricdebug.material.OnlineLyricDebugScreen
import com.example.islandlyrics.feature.onlinelyricdebug.miuix.MiuixOnlineLyricDebugScreen
import com.example.islandlyrics.feature.settings.miuix.MiuixSettingsScreen
import com.example.islandlyrics.feature.settings.miuix.MiuixCommunityScreen
import com.example.islandlyrics.feature.settings.miuix.MiuixLocalLyricDirectoriesScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixCapsuleNotificationScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixAppUiScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixDesktopLyricsScreen
import com.example.islandlyrics.feature.customsettings.miuix.MiuixFullscreenPlaybackSettingsScreen
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.feature.customsettings.CustomSettingsTab
import com.example.islandlyrics.ui.miuix.theme.MiuixAppTheme
import com.example.islandlyrics.feature.update.material.UpdateDialog
import com.example.islandlyrics.feature.settings.material.SettingsScreen
import com.example.islandlyrics.feature.settings.material.AboutScreen
import com.example.islandlyrics.feature.settings.miuix.MiuixAboutScreen
import com.example.islandlyrics.feature.settings.material.CommunityScreen
import com.example.islandlyrics.feature.settings.material.LocalLyricDirectoriesScreen
import com.example.islandlyrics.feature.customsettings.material.CapsuleNotificationScreen
import com.example.islandlyrics.feature.customsettings.material.AppUiScreen
import com.example.islandlyrics.feature.customsettings.material.DesktopLyricsScreen
import com.example.islandlyrics.feature.customsettings.material.FullscreenPlaybackSettingsScreen
import com.example.islandlyrics.ui.theme.material.IslandLyricsMaterialTheme
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class SettingsActivity : BaseActivity() {

    companion object {
        private const val EXTRA_NAVIGATION_TARGET = "settings_navigation_target"
        private const val EXTRA_NAVIGATION_TAB = "settings_navigation_tab"
        private const val EXTRA_NAVIGATION_ITEM = "settings_navigation_item"

        internal fun navigationIntent(context: Context, action: SettingsSearchAction.Navigate): Intent =
            Intent(context, SettingsActivity::class.java)
                .putExtra(EXTRA_NAVIGATION_TARGET, action.target.name)
                .putExtra(EXTRA_NAVIGATION_TAB, action.tab?.name)
                .putExtra(EXTRA_NAVIGATION_ITEM, action.targetItemKey)
    }

    private var updateReleaseInfo by mutableStateOf<UpdateChecker.ReleaseInfo?>(null)
    private var aboutReleaseDialogState by mutableStateOf<ReleaseDialogState?>(null)
    private var aboutReleaseLookupMessage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        
        // Retrieve version info
        var version = "Unknown"
        var build = "Unknown"
        val codename = BuildConfig.VERSION_CODENAME
        try {
            val pInfo = packageManager.getPackageInfo(packageName, 0)
            version = pInfo.versionName ?: "Unknown"
            build = BuildConfig.GIT_COMMIT_HASH
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val initialNavigation = initialNavigation(intent)
        setContent {
            val thirdPartyImporter = rememberThirdPartyImporter()
            if (isMiuixEnabled(this@SettingsActivity)) {
                MiuixAppTheme {
                    val pageStack = remember {
                        mutableStateListOf<SettingsPage>()
                    }
                    fun pushPage(page: SettingsPage) {
                        pageStack.add(page)
                    }
                    fun popPage() {
                        if (pageStack.isNotEmpty()) pageStack.removeAt(pageStack.lastIndex)
                    }
                    fun handleNavigate(action: SettingsSearchAction.Navigate) {
                        when (action.target) {
                            SettingsNavigationTarget.MAIN_SETTINGS -> Unit
                            SettingsNavigationTarget.CAPSULE_NOTIFICATION -> pushPage(SettingsPage.CapsuleNotification(initialTab = action.tab, targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.APP_UI -> pushPage(SettingsPage.CustomSettings(targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.DESKTOP_LYRICS -> pushPage(SettingsPage.DesktopLyrics(targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.FULLSCREEN_PLAYBACK -> pushPage(SettingsPage.FullscreenPlayback(targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES -> pushPage(SettingsPage.LocalLyricDirectories)
                            SettingsNavigationTarget.CACHE_MANAGEMENT -> pushPage(SettingsPage.CacheManagement)
                            SettingsNavigationTarget.ONLINE_LYRIC_REMATCH -> pushPage(SettingsPage.OnlineLyricDebug)
                            SettingsNavigationTarget.LAST_FM -> pushPage(SettingsPage.LastFm(action.targetItemKey))
                            SettingsNavigationTarget.APPLE_MUSIC -> startActivity(android.content.Intent(this@SettingsActivity, com.example.islandlyrics.feature.applemusic.AppleMusicSettingsActivity::class.java))
                            SettingsNavigationTarget.FAQ -> pushPage(SettingsPage.Faq)
                            SettingsNavigationTarget.COMMUNITY -> pushPage(SettingsPage.Community)
                            SettingsNavigationTarget.ABOUT -> pushPage(SettingsPage.About)
                            SettingsNavigationTarget.DIAGNOSTICS -> pushPage(SettingsPage.Diagnostics)
                            SettingsNavigationTarget.LAB -> pushPage(SettingsPage.Lab(targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.PARSER_RULES -> startActivity(android.content.Intent(this@SettingsActivity, com.example.islandlyrics.feature.parserrule.ParserRuleActivity::class.java))
                        }
                    }
                    LaunchedEffect(initialNavigation) {
                        if (!thirdPartyImporter.restoreSettings) initialNavigation?.let(::handleNavigate)
                    }
                    PredictiveBackActivity(enabled = pageStack.isEmpty()) {
                        PageStackHost(
                            stack = pageStack,
                            onPop = ::popPage,
                            backdropColor = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface),
                            useMiuixNavForDefault = true,
                            backgroundContent = {
                                MiuixSettingsScreen(
                                    thirdPartyImporter = thirdPartyImporter,
                                    onCheckUpdate = { performUpdateCheck() },
                                    onShowDiagnostics = { pushPage(SettingsPage.Diagnostics) },
                                    updateVersionText = version,
                                    updateCodenameText = codename,
                                    updateBuildText = build,
                                    onOpenCustomSettings = { pushPage(SettingsPage.CustomSettings()) },
                                    onOpenCapsuleNotification = { pushPage(SettingsPage.CapsuleNotification()) },
                                    onOpenDesktopLyrics = { pushPage(SettingsPage.DesktopLyrics()) },
                                    onOpenFullscreenPlayback = { pushPage(SettingsPage.FullscreenPlayback()) },
                                    onOpenCommunity = { pushPage(SettingsPage.Community) },
                                    onOpenFaq = { pushPage(SettingsPage.Faq) },
                                    onOpenAbout = { pushPage(SettingsPage.About) },
                                    onOpenLocalLyricDirectories = { pushPage(SettingsPage.LocalLyricDirectories) },
                                    onOpenLocalLyricDirectory = { uri, name ->
                                        pushPage(SettingsPage.LocalLyricDirectory(uri.toString(), name))
                                    },
                                    onOpenOnlineLyricRematch = { pushPage(SettingsPage.OnlineLyricDebug) },
                                    onOpenLastFm = { pushPage(SettingsPage.LastFm()) },
                                    onOpenCacheManagement = { pushPage(SettingsPage.CacheManagement) },
                                    onOpenLab = { pushPage(SettingsPage.Lab()) },
                                    onNavigateAction = ::handleNavigate,
                                    updateReleaseInfo = updateReleaseInfo,
                                    onUpdateDismiss = { updateReleaseInfo = null },
                                    onUpdateIgnore = { version ->
                                        UpdateChecker.setIgnoredVersion(this@SettingsActivity, version)
                                        AppLogger.getInstance().log("Update", "Ignored version: $version")
                                    }
                                )
                            },
                            pageContent = { page ->
                                MiuixSettingsPage(
                                    page = page,
                                    onBack = ::popPage,
                                    onPushPage = ::pushPage,
                                    onNavigate = ::handleNavigate,
                                    updateVersionText = version,
                                    updateBuildText = build
                                )
                            }
                        )
                    }
                }
            } else {
                IslandLyricsMaterialTheme {
                    val pageStack = remember {
                        mutableStateListOf<SettingsPage>()
                    }
                    fun pushPage(page: SettingsPage) {
                        pageStack.add(page)
                    }
                    fun popPage() {
                        if (pageStack.isNotEmpty()) pageStack.removeAt(pageStack.lastIndex)
                    }
                    fun handleNavigate(action: SettingsSearchAction.Navigate) {
                        when (action.target) {
                            SettingsNavigationTarget.MAIN_SETTINGS -> Unit
                            SettingsNavigationTarget.CAPSULE_NOTIFICATION -> pushPage(SettingsPage.CapsuleNotification(initialTab = action.tab, targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.APP_UI -> pushPage(SettingsPage.CustomSettings(targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.DESKTOP_LYRICS -> pushPage(SettingsPage.DesktopLyrics(targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.FULLSCREEN_PLAYBACK -> pushPage(SettingsPage.FullscreenPlayback(targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES -> pushPage(SettingsPage.LocalLyricDirectories)
                            SettingsNavigationTarget.CACHE_MANAGEMENT -> pushPage(SettingsPage.CacheManagement)
                            SettingsNavigationTarget.ONLINE_LYRIC_REMATCH -> pushPage(SettingsPage.OnlineLyricDebug)
                            SettingsNavigationTarget.LAST_FM -> pushPage(SettingsPage.LastFm(action.targetItemKey))
                            SettingsNavigationTarget.APPLE_MUSIC -> startActivity(android.content.Intent(this@SettingsActivity, com.example.islandlyrics.feature.applemusic.AppleMusicSettingsActivity::class.java))
                            SettingsNavigationTarget.FAQ -> pushPage(SettingsPage.Faq)
                            SettingsNavigationTarget.COMMUNITY -> pushPage(SettingsPage.Community)
                            SettingsNavigationTarget.ABOUT -> pushPage(SettingsPage.About)
                            SettingsNavigationTarget.DIAGNOSTICS -> pushPage(SettingsPage.Diagnostics)
                            SettingsNavigationTarget.LAB -> pushPage(SettingsPage.Lab(targetItemKey = action.targetItemKey))
                            SettingsNavigationTarget.PARSER_RULES -> startActivity(android.content.Intent(this@SettingsActivity, com.example.islandlyrics.feature.parserrule.ParserRuleActivity::class.java))
                        }
                    }
                    LaunchedEffect(initialNavigation) {
                        if (!thirdPartyImporter.restoreSettings) initialNavigation?.let(::handleNavigate)
                    }
                    PredictiveBackActivity(enabled = pageStack.isEmpty()) {
                        PageStackHost(
                            stack = pageStack,
                            onPop = ::popPage,
                            backdropColor = MaterialTheme.colorScheme.background,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            backgroundContent = {
                                SettingsScreen(
                                    thirdPartyImporter = thirdPartyImporter,
                                    onCheckUpdate = { performUpdateCheck() },
                                    onShowDiagnostics = { pushPage(SettingsPage.Diagnostics) },
                                    updateVersionText = version,
                                    updateCodenameText = codename,
                                    updateBuildText = build,
                                    onOpenCustomSettings = { pushPage(SettingsPage.CustomSettings()) },
                                    onOpenCapsuleNotification = { pushPage(SettingsPage.CapsuleNotification()) },
                                    onOpenDesktopLyrics = { pushPage(SettingsPage.DesktopLyrics()) },
                                    onOpenFullscreenPlayback = { pushPage(SettingsPage.FullscreenPlayback()) },
                                    onOpenCommunity = { pushPage(SettingsPage.Community) },
                                    onOpenFaq = { pushPage(SettingsPage.Faq) },
                                    onOpenAbout = { pushPage(SettingsPage.About) },
                                    onOpenLocalLyricDirectories = { pushPage(SettingsPage.LocalLyricDirectories) },
                                    onOpenLocalLyricDirectory = { uri, name ->
                                        pushPage(SettingsPage.LocalLyricDirectory(uri.toString(), name))
                                    },
                                    onOpenOnlineLyricRematch = { pushPage(SettingsPage.OnlineLyricDebug) },
                                    onOpenLastFm = { pushPage(SettingsPage.LastFm()) },
                                    onOpenCacheManagement = { pushPage(SettingsPage.CacheManagement) },
                                    onOpenLab = { pushPage(SettingsPage.Lab()) },
                                    onNavigateAction = ::handleNavigate
                                )

                                if (updateReleaseInfo != null) {
                                    UpdateDialog(
                                        releaseInfo = updateReleaseInfo!!,
                                        onDismiss = { updateReleaseInfo = null },
                                        onIgnore = { version ->
                                            UpdateChecker.setIgnoredVersion(this@SettingsActivity, version)
                                            AppLogger.getInstance().log("Update", "Ignored version: $version")
                                        }
                                    )
                                }
                            },
                            pageContent = { page ->
                                MaterialSettingsPage(
                                    page = page,
                                    onBack = ::popPage,
                                    onPushPage = ::pushPage,
                                    onNavigate = ::handleNavigate,
                                    updateVersionText = version,
                                    updateBuildText = build
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    private fun initialNavigation(intent: Intent): SettingsSearchAction.Navigate? {
        val targetName = intent.getStringExtra(EXTRA_NAVIGATION_TARGET)
        SettingsNavigationTarget.entries.firstOrNull { it.name == targetName }?.let { target ->
            val tabName = intent.getStringExtra(EXTRA_NAVIGATION_TAB)
            return SettingsSearchAction.Navigate(
                target = target,
                tab = CustomSettingsTab.entries.firstOrNull { it.name == tabName },
                targetItemKey = intent.getStringExtra(EXTRA_NAVIGATION_ITEM)
            )
        }
        return when (intent.getStringExtra("open_page")) {
            "local_lyrics" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES)
            "cache_management" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.CACHE_MANAGEMENT)
            "online_rematch" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.ONLINE_LYRIC_REMATCH)
            "last_fm" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.LAST_FM)
            "capsule" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.CAPSULE_NOTIFICATION, CustomSettingsTab.CAPSULE)
            "notification" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.CAPSULE_NOTIFICATION, CustomSettingsTab.NOTIFICATION)
            "app_ui" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.APP_UI)
            "desktop_lyrics" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.DESKTOP_LYRICS)
            "fullscreen_playback" -> SettingsSearchAction.Navigate(SettingsNavigationTarget.FULLSCREEN_PLAYBACK)
            else -> null
        }
    }

    @Composable
    private fun MaterialSettingsPage(
        page: SettingsPage,
        onBack: () -> Unit,
        onPushPage: (SettingsPage) -> Unit,
        onNavigate: (SettingsSearchAction.Navigate) -> Unit,
        updateVersionText: String,
        updateBuildText: String
    ) {
        when (page) {
            is SettingsPage.CustomSettings -> AppUiScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate
            )
            is SettingsPage.CapsuleNotification -> CapsuleNotificationScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                initialTab = page.initialTab,
                onNavigate = onNavigate
            )
            is SettingsPage.DesktopLyrics -> DesktopLyricsScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate
            )
            is SettingsPage.FullscreenPlayback -> FullscreenPlaybackSettingsScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate
            )
            SettingsPage.Community -> CommunityScreen(onBack = onBack)
            SettingsPage.LocalLyricDirectories -> LocalLyricDirectoriesScreen(
                onBack = onBack,
                onOpenDirectory = { uri, name ->
                    onPushPage(SettingsPage.LocalLyricDirectory(uri.toString(), name))
                }
            )
            SettingsPage.Faq -> FAQScreen(onBack = onBack)
            SettingsPage.About -> AboutScreen(
                updateVersionText = updateVersionText,
                updateCodenameText = BuildConfig.VERSION_CODENAME,
                updateBuildText = updateBuildText,
                onCheckUpdate = { performAboutUpdateCheck() },
                onViewCurrentVersionChangelog = { showCurrentVersionChangelog() },
                onBack = onBack,
                releaseDialogState = aboutReleaseDialogState,
                onReleaseDialogDismiss = { aboutReleaseDialogState = null },
                onUpdateIgnore = { version ->
                    UpdateChecker.setIgnoredVersion(this@SettingsActivity, version)
                    AppLogger.getInstance().log("Update", "Ignored version: $version")
                },
                releaseLookupMessage = aboutReleaseLookupMessage,
                onReleaseLookupMessageDismiss = { aboutReleaseLookupMessage = null }
            )
            SettingsPage.Diagnostics -> DiagnosticsScreen(
                onBack = onBack,
                onOpenLogViewer = { onPushPage(SettingsPage.LogViewer) }
            )
            SettingsPage.OnlineLyricDebug -> OnlineLyricDebugScreen(onBack = onBack)
            is SettingsPage.LastFm -> LastFmSettingsScreen(onBack = onBack, targetItemKey = page.targetItemKey)
            SettingsPage.CacheManagement -> CacheManagementScreen(onBack = onBack)
            is SettingsPage.Lab -> LabScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onOpenCapsuleNotification = { onPushPage(SettingsPage.CapsuleNotification()) }
            )
            SettingsPage.LogViewer -> LogViewerScreen(onBack = onBack)
            is SettingsPage.LocalLyricDirectory -> LocalLyricDirectoryScreen(
                directoryUri = page.directoryUri.toUri(),
                directoryName = page.directoryName,
                onBack = onBack
            )
        }
    }

    @Composable
    private fun MiuixSettingsPage(
        page: SettingsPage,
        onBack: () -> Unit,
        onPushPage: (SettingsPage) -> Unit,
        onNavigate: (SettingsSearchAction.Navigate) -> Unit,
        updateVersionText: String,
        updateBuildText: String
    ) {
        when (page) {
            is SettingsPage.CustomSettings -> MiuixAppUiScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate
            )
            is SettingsPage.CapsuleNotification -> MiuixCapsuleNotificationScreen(
                onBack = onBack,
                initialTab = page.initialTab,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate
            )
            is SettingsPage.DesktopLyrics -> MiuixDesktopLyricsScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate
            )
            is SettingsPage.FullscreenPlayback -> MiuixFullscreenPlaybackSettingsScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onNavigate = onNavigate
            )
            SettingsPage.Community -> MiuixCommunityScreen(onBack = onBack)
            SettingsPage.LocalLyricDirectories -> MiuixLocalLyricDirectoriesScreen(
                onBack = onBack,
                onOpenDirectory = { uri, name ->
                    onPushPage(SettingsPage.LocalLyricDirectory(uri.toString(), name))
                }
            )
            SettingsPage.Faq -> MiuixFAQScreen(onBack = onBack)
            SettingsPage.About -> MiuixAboutScreen(
                updateVersionText = updateVersionText,
                updateCodenameText = BuildConfig.VERSION_CODENAME,
                updateBuildText = updateBuildText,
                onCheckUpdate = { performAboutUpdateCheck() },
                onViewCurrentVersionChangelog = { showCurrentVersionChangelog() },
                onBack = onBack,
                releaseDialogState = aboutReleaseDialogState,
                onReleaseDialogDismiss = { aboutReleaseDialogState = null },
                onUpdateIgnore = { version ->
                    UpdateChecker.setIgnoredVersion(this@SettingsActivity, version)
                    AppLogger.getInstance().log("Update", "Ignored version: $version")
                },
                releaseLookupMessage = aboutReleaseLookupMessage,
                onReleaseLookupMessageDismiss = { aboutReleaseLookupMessage = null }
            )
            SettingsPage.Diagnostics -> MiuixDiagnosticsScreen(
                onBack = onBack,
                onOpenLogViewer = { onPushPage(SettingsPage.LogViewer) }
            )
            SettingsPage.OnlineLyricDebug -> MiuixOnlineLyricDebugScreen(onBack = onBack)
            is SettingsPage.LastFm -> MiuixLastFmSettingsScreen(onBack = onBack, targetItemKey = page.targetItemKey)
            SettingsPage.CacheManagement -> MiuixCacheManagementScreen(onBack = onBack)
            is SettingsPage.Lab -> MiuixLabScreen(
                onBack = onBack,
                targetItemKey = page.targetItemKey,
                onOpenCapsuleNotification = { onPushPage(SettingsPage.CapsuleNotification()) }
            )
            SettingsPage.LogViewer -> MiuixLogViewerScreen(onBack = onBack)
            is SettingsPage.LocalLyricDirectory -> MiuixLocalLyricDirectoryScreen(
                directoryUri = page.directoryUri.toUri(),
                directoryName = page.directoryName,
                onBack = onBack
            )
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
                val release = UpdateChecker.checkForUpdate(this@SettingsActivity)

                if (release != null) {
                    aboutReleaseDialogState = ReleaseDialogState(
                        releaseInfo = release,
                        mode = ReleaseDialogMode.UPDATE_AVAILABLE
                    )
                    AppLogger.getInstance().log("About", "Update found: ${UpdateChecker.getComparableVersion(release)}")
                } else {
                    Toast.makeText(
                        this@SettingsActivity,
                        R.string.update_no_update,
                        Toast.LENGTH_SHORT
                    ).show()
                    AppLogger.getInstance().log("About", "No update available")
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@SettingsActivity,
                    R.string.update_check_failed,
                    Toast.LENGTH_SHORT
                ).show()
                AppLogger.getInstance().log("About", "Update check failed: ${e.message}")
            }
        }
    }

    private fun showCurrentVersionChangelog() {
        if (OfflineModeManager.isEnabled(this)) {
            Toast.makeText(this, R.string.offline_mode_network_blocked, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, R.string.update_current_version_changelog_loading, Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            try {
                val release = UpdateChecker.fetchReleaseForVersion(this@SettingsActivity)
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
                Toast.makeText(
                    this@SettingsActivity,
                    R.string.update_check_failed,
                    Toast.LENGTH_SHORT
                ).show()
                AppLogger.getInstance().log("About", "Current version changelog lookup failed: ${e.message}")
            }
        }
    }

    private fun performUpdateCheck() {
        if (OfflineModeManager.isEnabled(this)) {
            Toast.makeText(this, R.string.offline_mode_network_blocked, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "Checking for updates...", Toast.LENGTH_SHORT).show()
        
        lifecycleScope.launch {
            try {
                val release = UpdateChecker.checkForUpdate(this@SettingsActivity)
                
                if (release != null) {
                    // Show update dialog
                    updateReleaseInfo = release
                    
                    AppLogger.getInstance().log("Settings", "Update found: ${UpdateChecker.getComparableVersion(release)}")
                } else {
                    // No update available
                    Toast.makeText(
                        this@SettingsActivity,
                        R.string.update_no_update,
                        Toast.LENGTH_SHORT
                    ).show()
                    
                    AppLogger.getInstance().log("Settings", "No update available")
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@SettingsActivity,
                    R.string.update_check_failed,
                    Toast.LENGTH_SHORT
                ).show()
                
                AppLogger.getInstance().log("Settings", "Update check failed: ${e.message}")
            }
        }
    }

    // onResume for auto-update check is preserved from base logic or can be re-added if needed.
    // Since UI is now declarative, checkPermissionsAndSyncUI is no longer needed as Compose reads state directly.
    // However, if we want to auto-refresh state on resume, the Composable will recompose if the state changes.
    // The state in SettingsScreen.kt initializes from SharedPreferences/SystemService. 
    // If user returns from Settings, Composable might not recompose unless we force it or use Lifecycle effects.
    // For simplicity, we rely on the fact that recreating the activity (common on theme change) or normal composition works.
    // To be safe for permission returns, we could trigger a recomposition or use `rememberUpdatedState`.
    // But `SettingsScreen` uses `remember { notificationGranted }` which won't update on resume automatically without extra logic.
    // For now, let's keep it simple. If "Sync UI" is critical, we might need a simpler mechanism or ViewModel.
}

private sealed class SettingsPage {
    data class CustomSettings(val targetItemKey: String? = null) : SettingsPage()
    data class CapsuleNotification(val initialTab: CustomSettingsTab? = null, val targetItemKey: String? = null) : SettingsPage()
    data class DesktopLyrics(val targetItemKey: String? = null) : SettingsPage()
    data class FullscreenPlayback(val targetItemKey: String? = null) : SettingsPage()
    data object Community : SettingsPage()
    data object LocalLyricDirectories : SettingsPage()
    data object Faq : SettingsPage()
    data object About : SettingsPage()
    data object Diagnostics : SettingsPage()
    data object OnlineLyricDebug : SettingsPage()
    data class LastFm(val targetItemKey: String? = null) : SettingsPage()
    data object CacheManagement : SettingsPage()
    data class Lab(val targetItemKey: String? = null) : SettingsPage()
    data object LogViewer : SettingsPage()
    data class LocalLyricDirectory(
        val directoryUri: String,
        val directoryName: String
    ) : SettingsPage()
}



