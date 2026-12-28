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

package com.example.islandlyrics.feature.main.miuix

import com.example.islandlyrics.ui.miuix.HyperOsMediaSeekBar
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import android.graphics.Bitmap
import com.example.islandlyrics.R
import com.example.islandlyrics.runtime.media.openMediaApp
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.runtime.service.MediaMonitorService
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.core.graphics.createBitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import com.example.islandlyrics.ui.adaptive.AdaptiveTwoPane
import com.example.islandlyrics.ui.adaptive.AdaptiveWidthItem
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.WindowSizeTier
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.launch
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.palette.graphics.Palette
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Maintenance
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.feature.main.HighlightedLyricPreviewState
import com.example.islandlyrics.feature.main.HomeLyricPreviewDisplay
import com.example.islandlyrics.feature.main.activeWordAnchorChar
import com.example.islandlyrics.feature.main.computeWordFollowScrollOffset
import com.example.islandlyrics.feature.main.highlightLyricPreview
import com.example.islandlyrics.feature.mediacontrol.miuix.MediaControlColorSource
import com.example.islandlyrics.feature.main.rememberHighlightedLyricPreviewState
import com.example.islandlyrics.feature.main.rememberHomeMediaCards
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SyllableInfo
import com.example.islandlyrics.ui.overlay.model.LyricPresentation
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.ui.overlay.model.SecondaryTextResolver
import com.example.islandlyrics.ui.overlay.model.WordProgressCalculator
import com.example.islandlyrics.core.update.UpdateChecker
import com.example.islandlyrics.feature.update.miuix.MiuixUpdateDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private val StatusActive = Color(0xFF4CAF50)
private val StatusInactive = Color(0xFFF44336)
private const val SeekSyncThresholdMs = 250L
private const val SeekFallbackTimeoutMs = 4000L

@Composable
@Suppress("UNUSED_PARAMETER")
internal fun MiuixMainScreen(
    versionText: String,
    isDebugBuild: Boolean,
    onOpenSettings: () -> Unit,
    onOpenPersonalization: () -> Unit,
    onOpenWhitelist: () -> Unit,
    onOpenDebug: () -> Unit,
    onOpenPromotedSettings: () -> Unit,
    onStatusCardTap: () -> Unit,
    onOpenOnlineLyricRematch: () -> Unit,
    bottomBar: @Composable () -> Unit = {},
    extraBottomPadding: Dp = 116.dp,
    onBottomBarVisibilityChange: (Boolean) -> Unit = {},
    updateReleaseInfo: UpdateChecker.ReleaseInfo? = null,
    onUpdateDismiss: () -> Unit = {},
    onUpdateIgnore: (String) -> Unit = {},
    onOpenLyricsPlayback: ((LayoutCoordinates?, LyricsPlaybackStart) -> Unit)? = null,
) {
    val repo = remember { LyricRepository.getInstance() }
    val context = LocalContext.current
    val layoutInfo = LocalAppWindowLayout.current
    val layoutDirection = LocalLayoutDirection.current
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyListState()
    val prefs = remember { AppPreferences.of(context) }
    val homeColorConfig = MiuixHomeColorPreferences.observe(prefs)
    val onlineLyricCacheStore = remember(context) { OnlineLyricCacheStore(context) }
    var dynamicThemeEnabled by remember { mutableStateOf(prefs.getBoolean(AppPreferences.Keys.THEME_DYNAMIC_COLOR, false)) }
    var homeLyricPreviewDisplayModes by remember {
        mutableStateOf(HomeLyricPreviewDisplay.read(prefs))
    }
    var isCurrentTrackInstrumental by remember { mutableStateOf(false) }

    val repoPlaying by repo.isPlaying.observeAsState(false)
    val repoMetadata by repo.liveMetadata.observeAsState()
    val repoLyric by repo.liveLyric.observeAsState()
    val isDetectedInstrumental = repoLyric?.apiPath == LyricRepository.API_PATH_DETECTED_INSTRUMENTAL &&
        repoLyric?.sourceApp == repoMetadata?.packageName
    val repoAlbumArt by repo.liveAlbumArt.observeAsState()
    val repoProgress by repo.liveProgress.observeAsState()
    val repoParsedLyrics by repo.liveParsedLyrics.observeAsState()
    val repoCurrentLine by repo.liveCurrentLine.observeAsState()
    val repoLyricResolveState by repo.liveLyricResolveState.observeAsState(LyricRepository.LyricResolveState.PENDING)
    val timeline = remember(repoParsedLyrics) { HomeLyricPreviewDisplay.Timeline(repoParsedLyrics) }
    val frame = timeline.frame(repoCurrentLine, repoProgress?.position)
    val previewWordLine = HomeLyricPreviewDisplay.wordLine(frame.current, repoParsedLyrics, repoLyric)
    val previewSidecarTimings = remember(repoParsedLyrics, previewWordLine) {
        repoParsedLyrics?.sidecarTimings?.forLine(previewWordLine)
    }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AppPreferences.Keys.THEME_DYNAMIC_COLOR) {
                dynamicThemeEnabled = prefs.getBoolean(AppPreferences.Keys.THEME_DYNAMIC_COLOR, false)
            }
            if (key == AppPreferences.Keys.HOME_LYRIC_PREVIEW_SECONDARY_MODES) {
                homeLyricPreviewDisplayModes = HomeLyricPreviewDisplay.read(prefs)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    LaunchedEffect(
        repoMetadata?.packageName,
        repoMetadata?.title,
        repoMetadata?.artist,
        repoMetadata?.rawTitle,
        repoMetadata?.rawArtist,
        repoLyric?.apiPath,
        repoLyric?.lyric
    ) {
        val mediaInfo = repoMetadata
        isCurrentTrackInstrumental = if (mediaInfo == null) {
            false
        } else {
            withContext(Dispatchers.IO) {
                val rule = ParserRuleHelper.getRuleForPackage(context, mediaInfo.packageName)
                    ?: ParserRuleHelper.createDefaultRule(mediaInfo.packageName)
                onlineLyricCacheStore.getCurrentSongState(
                    mediaInfo = mediaInfo,
                    fallbackTitle = mediaInfo.title,
                    fallbackArtist = mediaInfo.artist,
                    useRawMetadata = rule.useRawMetadataForOnlineMatching
                ).isInstrumental
            }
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

    val popupShowing = updateReleaseInfo != null

    LaunchedEffect(popupShowing) {
        if (popupShowing) {
            onBottomBarVisibilityChange(false)
        } else if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            onBottomBarVisibilityChange(true)
        }
    }

    val mediaCards = rememberHomeMediaCards(repoMetadata)
    val whitelistedSessions = mediaCards.controllers
    val playbackStart = remember(repoMetadata, repoParsedLyrics) {
        val track = repoMetadata
        val lines = repoParsedLyrics.playbackLines()
        val writers = repoParsedLyrics.playbackWriters()
        if (track != null && lines.isNotEmpty()) LyricsPlaybackStart(track, lines, writers) else null
    }

    var listenerEnabled by remember {
        mutableStateOf(
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?.contains(context.packageName) == true
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val listeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                listenerEnabled = listeners?.contains(context.packageName) == true
                MediaMonitorService.triggerRecheck()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        MediaMonitorService.triggerRecheck()
    }

    val serviceConnectionState by MediaMonitorService.connectionStateFlow.collectAsState()
    val serviceConnected = serviceConnectionState == MediaMonitorService.ConnectionState.CONNECTED
    val serviceConnecting = serviceConnectionState == MediaMonitorService.ConnectionState.CONNECTING
    val coroutineScope = rememberCoroutineScope()
    var isRebinding by remember { mutableStateOf(false) }
    var rebindAttempts by remember { mutableIntStateOf(0) }

    LaunchedEffect(serviceConnectionState) {
        if (serviceConnectionState == MediaMonitorService.ConnectionState.CONNECTED) {
            isRebinding = false
            rebindAttempts = 0
        }
    }

    val handleRebind: () -> Unit = {
        isRebinding = true
        rebindAttempts++
        MediaMonitorService.requestRebind(context)
        onStatusCardTap()
        coroutineScope.launch {
            delay(800)
            if (!MediaMonitorService.isConnected) {
                MediaMonitorService.forceRebind(context)
            }
            delay(1200)
            isRebinding = false
        }
    }

    val openPermissionSettings = {
        try {
            context.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        } catch (_: Exception) {}
    }

    val hasActiveSession = whitelistedSessions.isNotEmpty()

    val currentStatusType = when {
        !listenerEnabled -> BigStatusType.PERMISSION_REQUIRED
        isRebinding || serviceConnecting -> BigStatusType.CONNECTING
        serviceConnectionState == MediaMonitorService.ConnectionState.DISCONNECTED && rebindAttempts >= 2 -> BigStatusType.REBIND_FAILED
        serviceConnectionState == MediaMonitorService.ConnectionState.DISCONNECTED -> BigStatusType.DISCONNECTED
        hasActiveSession && (repoPlaying || repoMetadata != null) -> BigStatusType.ACTIVE_PLAYING
        else -> BigStatusType.ACTIVE_IDLE
    }

    val (cardTitle, cardDetail, cardOnTap) = when (currentStatusType) {
        BigStatusType.PERMISSION_REQUIRED -> Triple(
            stringResource(R.string.main_status_permission_required),
            stringResource(R.string.main_status_permission_detail),
            openPermissionSettings
        )
        BigStatusType.CONNECTING -> Triple(
            stringResource(R.string.main_status_connecting),
            stringResource(R.string.main_status_connecting_detail),
            null
        )
        BigStatusType.DISCONNECTED -> Triple(
            stringResource(R.string.main_status_disconnected_title),
            stringResource(R.string.main_status_tap_to_reconnect),
            handleRebind
        )
        BigStatusType.REBIND_FAILED -> Triple(
            stringResource(R.string.main_status_rebind_failed_title),
            stringResource(R.string.main_status_open_settings),
            openPermissionSettings
        )
        BigStatusType.ACTIVE_PLAYING -> {
            val title = if (repoPlaying) {
                stringResource(R.string.main_status_listening_lyrics)
            } else {
                stringResource(R.string.main_status_connected_sessions)
            }
            val detail = stringResource(R.string.main_status_session_count_fmt, whitelistedSessions.size)
            Triple(title, detail, null)
        }
        BigStatusType.ACTIVE_IDLE -> {
            val title = if (whitelistedSessions.isNotEmpty()) {
                stringResource(R.string.main_status_connected_sessions)
            } else {
                stringResource(R.string.main_status_service_ready)
            }
            val detail = if (whitelistedSessions.isNotEmpty()) {
                stringResource(R.string.main_status_session_count_fmt, whitelistedSessions.size)
            } else {
                stringResource(R.string.main_status_no_active_sessions)
            }
            Triple(title, detail, null)
        }
    }

    val useTwoPane = layoutInfo.tier == WindowSizeTier.CompactLandscape ||
        layoutInfo.tier == WindowSizeTier.Expanded ||
        layoutInfo.tier == WindowSizeTier.ExtraLarge
    val compactLandscape = layoutInfo.tier == WindowSizeTier.CompactLandscape
    val sessionPagerState = rememberPagerState(pageCount = { whitelistedSessions.size.coerceAtLeast(1) })

    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                title = stringResource(R.string.app_name),
                largeTitle = stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    val appIconBitmap = remember {
                        val drawable = context.packageManager.getApplicationIcon(context.packageName)
                        val bmp = createBitmap(128, 128)
                        val canvas = Canvas(bmp)
                        drawable.setBounds(0, 0, 128, 128)
                        drawable.draw(canvas)
                        bmp
                    }
                    Image(
                        bitmap = appIconBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.main_app_icon_cd),
                        modifier = Modifier.padding(start = 16.dp).size(32.dp).clip(CircleShape)
                    )
                },
                actions = {
                    if (isDebugBuild) {
                        MiuixTopBarIconButton(onClick = onOpenDebug, legacyModifier = Modifier.padding(end = 12.dp)) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Maintenance),
                                contentDescription = stringResource(R.string.main_debug_center_cd),
                                tint = MiuixTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            )
        },
        bottomBar = bottomBar,
        popupHost = { MiuixPopupHost() }
    ) { padding ->
        val showOnlineRematch = !OfflineModeManager.isEnabled(context) &&
            (isCurrentTrackInstrumental ||
                isOnlineLyricSource(repoLyric?.apiPath) ||
                isOnlineLyricSource(repoParsedLyrics?.apiPath) ||
                (repoLyric?.lyric.isNullOrBlank() && repoParsedLyrics?.lines.isNullOrEmpty()))
        val primaryLyricPreview = HomeLyricPreviewDisplay.homePreview(
            modes = homeLyricPreviewDisplayModes,
            frame = frame,
            lyricInfo = repoLyric,
        )
        val primaryLyricSourceText = run {
            val activeParsed = repoParsedLyrics?.takeIf { it.lines.isNotEmpty() }
            formatPrimaryLyricSource(
                apiPath = activeParsed?.apiPath ?: repoLyric?.apiPath,
                sourceLabel = activeParsed?.sourceLabel,
                sourceApp = repoLyric?.sourceApp
            )
        }

        if (useTwoPane) {
            AdaptiveTwoPane(
                startWeight = if (compactLandscape) 0.36f else 0.38f,
                spacing = 16.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = padding.calculateStartPadding(layoutDirection) + 12.dp,
                        end = padding.calculateEndPadding(layoutDirection) + 12.dp
                    ),
                startPane = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = padding.calculateTopPadding() + 8.dp,
                                bottom = padding.calculateBottomPadding() + 16.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MiuixBigStatusCard(
                            statusType = currentStatusType,
                            title = cardTitle,
                            detail = cardDetail,
                            isDebugBuild = isDebugBuild,
                            onTap = cardOnTap,
                            horizontalPadding = 0.dp,
                            compact = compactLandscape
                        )
                        if (whitelistedSessions.isNotEmpty()) {
                            MiuixHomeSessionSelectorCard(
                                sessions = whitelistedSessions,
                                primaryToken = mediaCards.primaryToken,
                                selectedIndex = sessionPagerState.currentPage.coerceIn(0, whitelistedSessions.lastIndex),
                                onSelectSession = { index ->
                                    coroutineScope.launch {
                                        sessionPagerState.animateScrollToPage(index)
                                    }
                                }
                            )
                        }
                    }
                },
                endPane = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .miuixPageScroll(scrollBehavior)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = padding.calculateTopPadding() + 8.dp,
                                bottom = padding.calculateBottomPadding() + 16.dp
                            ),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = if (compactLandscape) 720.dp else 680.dp)
                        ) {
                            if (whitelistedSessions.isEmpty()) {
                                MiuixIdleCard(horizontalPadding = 0.dp)
                            } else {
                                MiuixSessionPagerSection(
                                    sessions = whitelistedSessions,
                                    pagerState = sessionPagerState,
                                    horizontalPagePadding = 0.dp,
                                    compactLandscape = compactLandscape,
                                    primaryToken = mediaCards.primaryToken,
                                    dynamicThemeEnabled = dynamicThemeEnabled,
                                    homeColorConfig = homeColorConfig,
                                    primaryMetadata = repoMetadata,
                                    primaryLyricPreview = primaryLyricPreview,
                                    primaryWordLine = previewWordLine,
                                    primarySidecarTimings = previewSidecarTimings,
                                    primaryLyricSource = primaryLyricSourceText,
                                    primaryIsInstrumental = isCurrentTrackInstrumental,
                                    primaryIsDetectedInstrumental = isDetectedInstrumental,
                                    primaryProductionCredits = HomeLyricPreviewDisplay.productionCredits(repoParsedLyrics),
                                    primaryHasTimeline = repoParsedLyrics?.lines?.isNotEmpty() == true,
                                    primaryLyricResolveState = repoLyricResolveState,
                                    primaryAlbumArt = repoAlbumArt,
                                    primaryProgress = repoProgress,
                                    showOnlineRematch = showOnlineRematch,
                                    onOpenOnlineLyricRematch = onOpenOnlineLyricRematch,
                                    playbackStart = playbackStart,
                                    onOpenLyricsPlayback = onOpenLyricsPlayback
                                )
                            }
                        }
                    }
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
                    extraBottom = extraBottomPadding
                )
            ) {
                item {
                    AdaptiveWidthItem {
                        MiuixBigStatusCard(
                            statusType = currentStatusType,
                            title = cardTitle,
                            detail = cardDetail,
                            isDebugBuild = isDebugBuild,
                            onTap = cardOnTap
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }

                item {
                    AdaptiveWidthItem {
                        if (whitelistedSessions.isEmpty()) {
                            MiuixIdleCard()
                        } else {
                            MiuixSessionPagerSection(
                                sessions = whitelistedSessions,
                                pagerState = sessionPagerState,
                                horizontalPagePadding = 12.dp,
                                compactLandscape = false,
                                primaryToken = mediaCards.primaryToken,
                                dynamicThemeEnabled = dynamicThemeEnabled,
                                homeColorConfig = homeColorConfig,
                                primaryMetadata = repoMetadata,
                                primaryLyricPreview = primaryLyricPreview,
                                primaryWordLine = previewWordLine,
                                primarySidecarTimings = previewSidecarTimings,
                                primaryLyricSource = primaryLyricSourceText,
                                primaryIsInstrumental = isCurrentTrackInstrumental,
                                primaryIsDetectedInstrumental = isDetectedInstrumental,
                                primaryProductionCredits = HomeLyricPreviewDisplay.productionCredits(repoParsedLyrics),
                                primaryHasTimeline = repoParsedLyrics?.lines?.isNotEmpty() == true,
                                primaryLyricResolveState = repoLyricResolveState,
                                primaryAlbumArt = repoAlbumArt,
                                primaryProgress = repoProgress,
                                showOnlineRematch = showOnlineRematch,
                                onOpenOnlineLyricRematch = onOpenOnlineLyricRematch,
                                playbackStart = playbackStart,
                                onOpenLyricsPlayback = onOpenLyricsPlayback
                            )
                        }
                    }
                }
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
    }
}

@Composable
private fun MiuixSessionPagerSection(
    sessions: List<MediaController>,
    pagerState: androidx.compose.foundation.pager.PagerState,
    horizontalPagePadding: Dp,
    compactLandscape: Boolean,
    primaryToken: Any?,
    dynamicThemeEnabled: Boolean,
    homeColorConfig: MiuixHomeColorConfig,
    primaryMetadata: LyricRepository.MediaInfo?,
    primaryLyricPreview: HomeLyricPreviewDisplay.Preview?,
    primaryWordLine: LyricLine?,
    primarySidecarTimings: LineSidecarTimings?,
    primaryLyricSource: String?,
    primaryIsInstrumental: Boolean,
    primaryIsDetectedInstrumental: Boolean,
    primaryProductionCredits: String,
    primaryHasTimeline: Boolean,
    primaryLyricResolveState: LyricRepository.LyricResolveState,
    primaryAlbumArt: Bitmap?,
    primaryProgress: LyricRepository.PlaybackProgress?,
    showOnlineRematch: Boolean,
    onOpenOnlineLyricRematch: () -> Unit,
    playbackStart: LyricsPlaybackStart?,
    onOpenLyricsPlayback: ((LayoutCoordinates?, LyricsPlaybackStart) -> Unit)?,
) {
    val sessionTokens = remember(sessions) { sessions.map { it.sessionToken } }
    val pageHeights = remember(compactLandscape) { mutableStateMapOf<Any, Int>() }
    LaunchedEffect(sessionTokens) {
        pageHeights.keys.retainAll(sessionTokens.toSet())
    }
    val minCardHeight = with(LocalDensity.current) {
        (pageHeights.values.maxOrNull() ?: 0).toDp()
    }
    Column {
        HorizontalPager(
            state = pagerState,
            key = { sessions[it].sessionToken },
            pageSpacing = 16.dp,
            contentPadding = PaddingValues(horizontal = horizontalPagePadding),
            beyondViewportPageCount = if (sessions.size > 1) 1 else 0,
            verticalAlignment = Alignment.Top,
        ) { page ->
            val controller = sessions[page]
            val isPrimary = controller.sessionToken == primaryToken
            MiuixMediaSessionCard(
                controller = controller,
                isPrimary = isPrimary,
                dynamicThemeEnabled = dynamicThemeEnabled,
                homeColorConfig = homeColorConfig,
                primaryMetadata = if (isPrimary) primaryMetadata else null,
                primaryLyric = if (isPrimary) primaryLyricPreview else null,
                primaryWordLine = primaryWordLine.takeIf { isPrimary },
                primarySidecarTimings = primarySidecarTimings.takeIf { isPrimary },
                primaryLyricSource = if (isPrimary) primaryLyricSource else null,
                primaryIsInstrumental = isPrimary && primaryIsInstrumental,
                primaryIsDetectedInstrumental = primaryIsDetectedInstrumental,
                primaryProductionCredits = primaryProductionCredits,
                primaryHasTimeline = isPrimary && primaryHasTimeline,
                primaryLyricResolveState = primaryLyricResolveState,
                primaryAlbumArt = if (isPrimary) primaryAlbumArt else null,
                primaryProgress = if (isPrimary) primaryProgress else null,
                showOnlineLyricRematch = isPrimary && showOnlineRematch,
                onOpenOnlineLyricRematch = onOpenOnlineLyricRematch,
                onOpenLyricsPlayback = if (isPrimary && onOpenLyricsPlayback != null && playbackStart != null) {
                    { anchor -> onOpenLyricsPlayback(anchor, playbackStart) }
                } else {
                    null
                },
                minCardHeight = minCardHeight,
                onContentHeightMeasured = { measured ->
                    if (pageHeights[controller.sessionToken] != measured) {
                        pageHeights[controller.sessionToken] = measured
                    }
                },
                compactLandscape = compactLandscape,
            )
        }

        if (sessions.size > 1) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(sessions.size) { iteration ->
                    val active = pagerState.currentPage == iteration
                    val color = if (active) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.secondary
                    }
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(if (active) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixHomeSessionSelectorCard(
    sessions: List<MediaController>,
    primaryToken: Any?,
    selectedIndex: Int,
    onSelectSession: (Int) -> Unit,
) {
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sessions.forEachIndexed { index, controller ->
                val selected = index == selectedIndex
                var localMetadata by remember(controller) { mutableStateOf(controller.metadata) }
                DisposableEffect(controller) {
                    val callback = object : MediaController.Callback() {
                        override fun onMetadataChanged(meta: MediaMetadata?) {
                            localMetadata = meta
                        }
                    }
                    controller.registerCallback(callback)
                    onDispose { controller.unregisterCallback(callback) }
                }
                val appName = remember(controller.packageName) {
                    ParserRuleHelper.getAppNameForPackage(context, controller.packageName)
                }
                val title = localMetadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                val isPrimary = controller.sessionToken == primaryToken
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (selected) MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                        .clickable { onSelectSession(index) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPrimary) MiuixTheme.colorScheme.primary
                                else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f)
                            )
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title?.takeIf { it.isNotBlank() } ?: appName,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = appName,
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private enum class BigStatusType {
    ACTIVE_PLAYING,
    ACTIVE_IDLE,
    CONNECTING,
    DISCONNECTED,
    REBIND_FAILED,
    PERMISSION_REQUIRED
}

@Composable
private fun MiuixBigStatusCard(
    statusType: BigStatusType,
    title: String,
    detail: String,
    isDebugBuild: Boolean,
    onTap: (() -> Unit)?,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 12.dp,
    compact: Boolean = false,
) {
    val isDark = isSystemInDarkTheme() || MiuixTheme.colorScheme.surface.luminance() < 0.5f

    val (containerColor, contentColor, iconColor) = when (statusType) {
        BigStatusType.ACTIVE_PLAYING,
        BigStatusType.ACTIVE_IDLE -> {
            if (isDark) {
                listOf(
                    Color(0xFF163824),
                    Color.White,
                    Color(0xFF30D158)
                )
            } else {
                listOf(
                    Color(0xFFE2F3E7),
                    Color(0xFF104A26),
                    Color(0xFF229954)
                )
            }
        }
        BigStatusType.CONNECTING -> {
            if (isDark) {
                listOf(
                    Color(0xFF162A3B),
                    Color.White,
                    Color(0xFF3498DB)
                )
            } else {
                listOf(
                    Color(0xFFE3EDF7),
                    Color(0xFF143D59),
                    Color(0xFF2980B9)
                )
            }
        }
        BigStatusType.DISCONNECTED,
        BigStatusType.REBIND_FAILED -> {
            if (isDark) {
                listOf(
                    Color(0xFF381C1C),
                    Color.White,
                    Color(0xFFE74C3C)
                )
            } else {
                listOf(
                    Color(0xFFFFEBEE),
                    Color(0xFF7F1D1D),
                    Color(0xFFC0392B)
                )
            }
        }
        BigStatusType.PERMISSION_REQUIRED -> {
            if (isDark) {
                listOf(
                    Color(0xFF382A14),
                    Color.White,
                    Color(0xFFF39C12)
                )
            } else {
                listOf(
                    Color(0xFFFFF3E0),
                    Color(0xFF7C2D12),
                    Color(0xFFD35400)
                )
            }
        }
    }

    val cardCornerRadius = 18.dp

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .clip(RoundedCornerShape(cardCornerRadius)),
        cornerRadius = cardCornerRadius,
        colors = CardDefaults.defaultColors(color = containerColor),
        onClick = onTap
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 84.dp else 100.dp)
                .clip(RoundedCornerShape(cardCornerRadius))
        ) {
            // Big Corner Status Icon - firmly anchored at bottom-right, genuinely clipped
            Canvas(
                modifier = Modifier
                    .size(114.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 24.dp, y = 26.dp)
            ) {
                val strokeWidth = 7.5.dp.toPx()
                val radius = (size.minDimension - strokeWidth) / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Circle outline
                drawCircle(
                    color = iconColor,
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )

                when (statusType) {
                    BigStatusType.ACTIVE_PLAYING,
                    BigStatusType.ACTIVE_IDLE -> {
                        // Thick checkmark matching KernelSU
                        val checkPath = Path().apply {
                            moveTo(center.x - radius * 0.42f, center.y + radius * 0.02f)
                            lineTo(center.x - radius * 0.10f, center.y + radius * 0.36f)
                            lineTo(center.x + radius * 0.44f, center.y - radius * 0.30f)
                        }
                        drawPath(
                            path = checkPath,
                            color = iconColor,
                            style = Stroke(
                                width = 8.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                    BigStatusType.CONNECTING -> {
                        // Clean static arc (no animations)
                        drawArc(
                            color = iconColor,
                            startAngle = -45f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(center.x - radius * 0.42f, center.y - radius * 0.42f),
                            size = Size(radius * 0.84f, radius * 0.84f),
                            style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    BigStatusType.DISCONNECTED -> {
                        val cross = radius * 0.35f
                        drawLine(
                            color = iconColor,
                            start = Offset(center.x - cross, center.y - cross),
                            end = Offset(center.x + cross, center.y + cross),
                            strokeWidth = 8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = iconColor,
                            start = Offset(center.x + cross, center.y - cross),
                            end = Offset(center.x - cross, center.y + cross),
                            strokeWidth = 8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    BigStatusType.REBIND_FAILED,
                    BigStatusType.PERMISSION_REQUIRED -> {
                        drawLine(
                            color = iconColor,
                            start = Offset(center.x, center.y - radius * 0.44f),
                            end = Offset(center.x, center.y + radius * 0.08f),
                            strokeWidth = 8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = iconColor,
                            radius = 4.5.dp.toPx(),
                            center = Offset(center.x, center.y + radius * 0.36f)
                        )
                    }
                }
            }

            // Left content column: Title at top, Detail at bottom (separated like KernelSU)
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp, top = 16.dp, bottom = 16.dp, end = 86.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isDebugBuild) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(contentColor.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                                .border(1.dp, contentColor.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "DEBUG",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                        }
                    }
                }

                Text(
                    text = detail,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MiuixIdleCard(
    horizontalPadding: Dp = 12.dp,
) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 180.dp).padding(24.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music_note),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.status_idle_waiting),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MiuixMediaSessionCard(
    controller: MediaController,
    isPrimary: Boolean,
    dynamicThemeEnabled: Boolean,
    homeColorConfig: MiuixHomeColorConfig = MiuixHomeColorConfig(),
    primaryMetadata: LyricRepository.MediaInfo?,
    primaryLyric: HomeLyricPreviewDisplay.Preview?,
    primaryWordLine: LyricLine?,
    primarySidecarTimings: LineSidecarTimings?,
    primaryLyricSource: String?,
    primaryIsInstrumental: Boolean,
    primaryIsDetectedInstrumental: Boolean,
    primaryProductionCredits: String,
    primaryHasTimeline: Boolean,
    primaryLyricResolveState: LyricRepository.LyricResolveState,
    primaryAlbumArt: Bitmap?,
    primaryProgress: LyricRepository.PlaybackProgress?,
    showOnlineLyricRematch: Boolean,
    onOpenOnlineLyricRematch: () -> Unit,
    onOpenLyricsPlayback: ((LayoutCoordinates?) -> Unit)?,
    minCardHeight: Dp = 0.dp,
    onContentHeightMeasured: (Int) -> Unit = {},
    compactLandscape: Boolean = false,
) {
    var localMetadata by remember(controller) { mutableStateOf(controller.metadata) }
    var localPlaybackState by remember(controller) { mutableStateOf(controller.playbackState) }

    DisposableEffect(controller) {
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) { localPlaybackState = state }
            override fun onMetadataChanged(meta: MediaMetadata?) { localMetadata = meta }
        }
        controller.registerCallback(callback)
        onDispose { controller.unregisterCallback(callback) }
    }

    val title = if (isPrimary) primaryMetadata?.title
        else localMetadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
    val artist = if (isPrimary) primaryMetadata?.artist
        else localMetadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
    val albumArt = if (isPrimary) primaryAlbumArt
        else (localMetadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: localMetadata?.getBitmap(MediaMetadata.METADATA_KEY_ART))
    val lyric = if (isPrimary) primaryLyric else null
    val duration = if (isPrimary) primaryProgress?.duration ?: primaryMetadata?.duration ?: 0L
        else localMetadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    val position = if (isPrimary) primaryProgress?.position ?: 0L else localPlaybackState?.position ?: 0L
    val isPlaying = localPlaybackState?.state == PlaybackState.STATE_PLAYING ||
            localPlaybackState?.state == PlaybackState.STATE_BUFFERING
    val sessionStateKey = buildString {
        append(controller.packageName)
        append('|')
        append(title.orEmpty())
        append('|')
        append(artist.orEmpty())
    }
    var pendingSeekPosition by remember(sessionStateKey) { mutableLongStateOf(-1L) }
    var pendingSeekStartedAt by remember(sessionStateKey) { mutableLongStateOf(0L) }
    var seekOriginPosition by remember(sessionStateKey) { mutableLongStateOf(-1L) }
    var lyricCoordinates by remember(controller) { mutableStateOf<LayoutCoordinates?>(null) }

    val context = LocalContext.current
    val appName = remember(controller.packageName) {
        ParserRuleHelper.getAppNameForPackage(context, controller.packageName)
    }
    val appIcon = remember(controller.packageName) {
        try {
            drawableToBitmap(context.packageManager.getApplicationIcon(controller.packageName))
        } catch (_: Exception) {
            null
        }
    }
    val copiedText = stringResource(R.string.toast_copied)
    val openApp = { openMediaApp(context, controller, appName) }

    // ── Palette accent & custom color overrides ──
    val needsAlbumArtPalette = dynamicThemeEnabled ||
        (homeColorConfig.lyricColorEnabled &&
            homeColorConfig.lyricColorSource != MediaControlColorSource.CUSTOM) ||
        (homeColorConfig.progressColorEnabled &&
            homeColorConfig.progressColorSource != MediaControlColorSource.CUSTOM)
    val dominantColorRgb by produceState<Int?>(
        initialValue = null,
        key1 = albumArt,
        key2 = needsAlbumArtPalette,
    ) {
        value = if (needsAlbumArtPalette) {
            albumArt?.let { bmp ->
                withContext(Dispatchers.Default) {
                    val palette = Palette.from(bmp).generate()
                    val swatch = palette.vibrantSwatch ?: palette.mutedSwatch ?: palette.dominantSwatch
                    swatch?.rgb
                }
            }
        } else {
            null
        }
    }
    val primaryColor = MiuixTheme.colorScheme.primary
    val targetAccent = if (dynamicThemeEnabled && dominantColorRgb != null) {
        Color(dominantColorRgb!!)
    } else {
        primaryColor
    }
    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(600),
        label = "accent"
    )
    val cardBackgroundArgb = MiuixTheme.colorScheme.surfaceContainer.toArgb()
    val primaryArgb = primaryColor.toArgb()
    val accentArgb = targetAccent.toArgb()
    val targetLyricColor = remember(
        homeColorConfig.lyricColorEnabled,
        homeColorConfig.lyricColorSource,
        homeColorConfig.lyricCustomColor,
        dominantColorRgb,
        cardBackgroundArgb,
        primaryArgb,
        accentArgb,
    ) {
        Color(
            MediaControlColorSource.resolveColor(
                enabled = homeColorConfig.lyricColorEnabled,
                source = homeColorConfig.lyricColorSource,
                albumColor = dominantColorRgb,
                customColor = homeColorConfig.lyricCustomColor,
                backgroundColor = cardBackgroundArgb,
                defaultColor = accentArgb,
                albumFallbackColor = primaryArgb,
            ),
        )
    }
    val animatedLyricColor by animateColorAsState(
        targetValue = targetLyricColor,
        animationSpec = tween(600),
        label = "homeLyricColor"
    )
    val targetProgressColor = remember(
        homeColorConfig.progressColorEnabled,
        homeColorConfig.progressColorSource,
        homeColorConfig.progressCustomColor,
        dominantColorRgb,
        cardBackgroundArgb,
        primaryArgb,
        accentArgb,
    ) {
        Color(
            MediaControlColorSource.resolveColor(
                enabled = homeColorConfig.progressColorEnabled,
                source = homeColorConfig.progressColorSource,
                albumColor = dominantColorRgb,
                customColor = homeColorConfig.progressCustomColor,
                backgroundColor = cardBackgroundArgb,
                defaultColor = accentArgb,
                albumFallbackColor = primaryArgb,
            ),
        )
    }
    val animatedProgressColor by animateColorAsState(
        targetValue = targetProgressColor,
        animationSpec = tween(600),
        label = "homeProgressColor"
    )

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(position, pendingSeekPosition, pendingSeekStartedAt, seekOriginPosition, isPlaying) {
        if (pendingSeekPosition < 0L) return@LaunchedEffect
        val expectedPendingPosition = if (isPlaying && pendingSeekStartedAt > 0L) {
            (pendingSeekPosition + (SystemClock.elapsedRealtime() - pendingSeekStartedAt)).coerceAtMost(duration)
        } else {
            pendingSeekPosition
        }
        val hasActuallyMovedFromOrigin = seekOriginPosition < 0L ||
            abs(position - seekOriginPosition) > SeekSyncThresholdMs
        val isNearSeekTarget = abs(position - expectedPendingPosition) <= SeekSyncThresholdMs

        if (hasActuallyMovedFromOrigin && isNearSeekTarget) {
            pendingSeekPosition = -1L
            pendingSeekStartedAt = 0L
            seekOriginPosition = -1L
            return@LaunchedEffect
        }
        if (pendingSeekStartedAt <= 0L) return@LaunchedEffect
        val remaining = SeekFallbackTimeoutMs - (SystemClock.elapsedRealtime() - pendingSeekStartedAt)
        if (remaining > 0L) delay(remaining)
        if (pendingSeekPosition >= 0L && !isPlaying) {
            pendingSeekPosition = -1L
            pendingSeekStartedAt = 0L
            seekOriginPosition = -1L
        }
    }
    val effectivePosition = if (pendingSeekPosition >= 0L) {
        if (isPlaying && pendingSeekStartedAt > 0L) {
            (pendingSeekPosition + (SystemClock.elapsedRealtime() - pendingSeekStartedAt)).coerceAtMost(duration)
        } else {
            pendingSeekPosition
        }
    } else {
        position
    }
    val currentProgress = if (isDragging) dragProgress
        else if (duration > 0) (effectivePosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    val displayedPositionMs = if (isDragging && duration > 0L) {
        (dragProgress * duration).toLong()
    } else {
        effectivePosition
    }

    val trackHeaderContent: @Composable () -> Unit = {
        val artSize = if (compactLandscape) 60.dp else 80.dp
        val badgeSize = if (compactLandscape) 20.dp else 24.dp
        val badgeIconSize = if (compactLandscape) 12.dp else 15.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compactLandscape) 64.dp else 84.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(artSize)
                    .clip(RoundedCornerShape(if (compactLandscape) 12.dp else 16.dp))
                    .clickable(
                        onClickLabel = stringResource(R.string.lyrics_playback_open_player),
                        onClick = openApp,
                    )
            ) {
                if (albumArt != null) {
                    Image(
                        bitmap = albumArt.asImageBitmap(), contentDescription = stringResource(R.string.main_album_art_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.secondary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_music_note), contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSecondary, modifier = Modifier.size(if (compactLandscape) 24.dp else 32.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(if (compactLandscape) 3.dp else 5.dp)
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (appIcon != null) {
                        Image(
                            bitmap = appIcon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(badgeIconSize)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_music_note),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(badgeIconSize)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(if (compactLandscape) 12.dp else 16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title ?: "Unknown Title",
                    fontSize = if (compactLandscape) 17.sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(if (compactLandscape) 2.dp else 4.dp))
                Text(
                    text = artist ?: "Unknown Artist",
                    fontSize = if (compactLandscape) 14.sp else 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(if (compactLandscape) 2.dp else 4.dp))
                Text(text = appName, fontSize = 12.sp, color = animatedAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val primaryStatus = when {
                    isPrimary && primaryIsDetectedInstrumental -> stringResource(R.string.main_instrumental_detected)
                    isPrimary && primaryIsInstrumental -> stringResource(R.string.main_instrumental_marked)
                    isPrimary && !primaryLyricSource.isNullOrBlank() -> {
                        stringResource(R.string.main_lyric_source_fmt, primaryLyricSource)
                    }
                    else -> null
                }
                if (primaryStatus != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = primaryStatus,
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    val lyricBlockContent: @Composable (Modifier) -> Unit = { lyricModifier ->
        Column(
            modifier = lyricModifier
                .onGloballyPositioned { lyricCoordinates = it }
                .clickable(enabled = !lyric?.text.isNullOrBlank()) {
                    lyric?.let {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Lyric", it.text))
                        Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                    }
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lyric:",
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    if (lyric != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.tap_to_copy_hint),
                            fontSize = 10.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onOpenLyricsPlayback != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = { onOpenLyricsPlayback(lyricCoordinates) },
                        backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                        cornerRadius = 16.dp,
                        minWidth = 32.dp,
                        minHeight = 32.dp,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.FullScreen),
                            contentDescription = stringResource(R.string.lyrics_playback_open),
                            tint = MiuixTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            when {
                lyric != null -> {
                    MiuixHomeLyricText(
                        preview = lyric,
                        wordLine = primaryWordLine,
                        sidecarTimings = primarySidecarTimings,
                        color = animatedLyricColor,
                        playbackState = localPlaybackState,
                        fallbackPositionMs = primaryProgress?.position,
                        compactLandscape = compactLandscape,
                        isPlaying = isPlaying,
                    )
                }
                isPrimary -> {
                    Text(
                        text = when {
                            primaryIsDetectedInstrumental -> primaryProductionCredits
                            primaryIsInstrumental -> stringResource(R.string.main_no_lyrics)
                            primaryHasTimeline -> ""
                            primaryLyricResolveState == LyricRepository.LyricResolveState.NOT_FOUND ->
                                stringResource(R.string.main_lyrics_not_found)
                            else -> stringResource(R.string.main_waiting_for_lyrics)
                        },
                        fontSize = 15.sp,
                        fontStyle = FontStyle.Italic,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                else -> {
                    Text(
                        text = stringResource(R.string.main_lyrics_unavailable),
                        fontSize = 15.sp,
                        fontStyle = FontStyle.Italic,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
            }
        }
    }

    val rematchButtonContent: @Composable (Modifier) -> Unit = { btnModifier ->
        if (showOnlineLyricRematch) {
            Button(
                onClick = onOpenOnlineLyricRematch,
                modifier = btnModifier.fillMaxWidth()
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.online_lyric_rematch_entry), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    val sliderContent: @Composable () -> Unit = {
        val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        val timestampStyle = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum")
        Column(modifier = Modifier.fillMaxWidth()) {
            HyperOsMediaSeekBar(
                value = currentProgress,
                enabled = duration > 0L,
                onValueChange = { isDragging = true; dragProgress = it },
                onValueChangeFinished = {
                    if (duration > 0L) {
                        seekOriginPosition = position
                        pendingSeekPosition = (dragProgress * duration).toLong()
                        pendingSeekStartedAt = SystemClock.elapsedRealtime()
                        controller.transportControls.seekTo(pendingSeekPosition)
                    }
                    isDragging = false
                },
                activeColor = if (duration > 0L) animatedProgressColor else animatedProgressColor.copy(alpha = 0.38f),
                trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.18f else 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        if (duration > 0L) {
                            setProgress { target ->
                                val clamped = target.coerceIn(0f, 1f)
                                seekOriginPosition = position
                                pendingSeekPosition = (clamped * duration).toLong()
                                pendingSeekStartedAt = SystemClock.elapsedRealtime()
                                controller.transportControls.seekTo(pendingSeekPosition)
                                true
                            }
                        }
                    },
            )
            Spacer(modifier = Modifier.height(if (compactLandscape) 0.dp else 2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatPlaybackTime(displayedPositionMs),
                    fontSize = 12.sp,
                    style = timestampStyle,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
                Text(
                    text = formatPlaybackTime(duration),
                    fontSize = 12.sp,
                    style = timestampStyle,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
        }
    }

    val controlsRowContent: @Composable () -> Unit = {
        val playSize = if (compactLandscape) 44.dp else 56.dp
        val iconSize = if (compactLandscape) 26.dp else 32.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 20.dp else 24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { controller.transportControls.skipToPrevious() }) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_previous), contentDescription = stringResource(R.string.action_previous),
                    tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(iconSize)
                )
            }
            IconButton(
                onClick = {
                    if (isPlaying) controller.transportControls.pause()
                    else controller.transportControls.play()
                },
                modifier = Modifier.size(playSize).background(animatedAccent, CircleShape)
            ) {
                Icon(
                    painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                    contentDescription = stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
                    tint = Color.White, modifier = Modifier.size(iconSize)
                )
            }
            IconButton(onClick = { controller.transportControls.skipToNext() }) {
                Icon(
                    painter = painterResource(R.drawable.ic_skip_next), contentDescription = stringResource(R.string.action_next),
                    tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(iconSize)
                )
            }
        }
    }

    val density = LocalDensity.current
    val cardPadding = if (compactLandscape) 16.dp else 20.dp
    val verticalPaddingPx = with(density) { (cardPadding * 2).roundToPx() }
    var topHeightPx by remember(controller, compactLandscape) { mutableIntStateOf(0) }
    var bottomHeightPx by remember(controller, compactLandscape) { mutableIntStateOf(0) }
    val reportNaturalHeight = {
        if (topHeightPx > 0 && bottomHeightPx > 0) {
            onContentHeightMeasured(topHeightPx + bottomHeightPx + verticalPaddingPx)
        }
    }

    // ── Clean card — no background image, just palette accent on controls ──
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minCardHeight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minCardHeight)
                .padding(cardPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged {
                        topHeightPx = it.height
                        reportNaturalHeight()
                    }
            ) {
                if (compactLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(0.45f)) {
                            trackHeaderContent()
                            rematchButtonContent(Modifier.padding(top = 8.dp))
                        }
                        lyricBlockContent(Modifier.weight(0.55f).heightIn(min = 82.dp))
                    }
                } else {
                    trackHeaderContent()
                    Spacer(modifier = Modifier.height(20.dp))
                    lyricBlockContent(Modifier.fillMaxWidth().heightIn(min = 110.dp))
                    rematchButtonContent(Modifier.padding(top = 12.dp))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged {
                        bottomHeightPx = it.height
                        reportNaturalHeight()
                    }
                    .padding(top = if (compactLandscape) 6.dp else 10.dp)
            ) {
                sliderContent()
                Spacer(modifier = Modifier.height(if (compactLandscape) 6.dp else 10.dp))
                controlsRowContent()
            }
        }
    }
}

@Composable
private fun MiuixHomeLyricText(
    preview: HomeLyricPreviewDisplay.Preview,
    wordLine: LyricLine?,
    sidecarTimings: LineSidecarTimings?,
    color: Color,
    playbackState: PlaybackState?,
    fallbackPositionMs: Long?,
    compactLandscape: Boolean,
    isPlaying: Boolean,
    previewStateOverride: HighlightedLyricPreviewState? = null,
) {
    val state = previewStateOverride ?: rememberHighlightedLyricPreviewState(
        preview = preview,
        wordLine = wordLine,
        color = color,
        playbackState = playbackState,
        fallbackPositionMs = fallbackPositionMs,
        sidecarTimings = sidecarTimings,
    )
    val baseStyle = MiuixTheme.textStyles.main
    val primaryStyle = remember(baseStyle, compactLandscape) {
        baseStyle.copy(
            fontSize = if (compactLandscape) 16.sp else 18.sp,
            lineHeight = if (compactLandscape) 22.sp else 24.sp,
            fontWeight = FontWeight.Medium,
        )
    }
    val secondaryStyle = remember(baseStyle, compactLandscape) {
        baseStyle.copy(
            fontSize = if (compactLandscape) 13.sp else 14.sp,
            lineHeight = if (compactLandscape) 18.sp else 20.sp,
            fontWeight = FontWeight.Normal,
        )
    }
    val secondaryAlpha = if (preview.secondary?.mode == SecondaryTextMode.NEXT_LYRIC) 1f else 0.76f
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val slotGap = 4.dp
    val primarySlotHeight = with(density) {
        if (compactLandscape) 22.sp.toDp() else 48.sp.toDp()
    }
    val secondarySlotHeight = with(density) {
        if (compactLandscape) 18.sp.toDp() else 20.sp.toDp()
    }
    val totalSlotHeight = primarySlotHeight + slotGap + secondarySlotHeight

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val maxWidthPx = constraints.maxWidth.coerceAtLeast(1)
        val secondaryText = state.secondaryText
        val secondaryMeta = preview.secondaryText
        if (secondaryText == null || secondaryMeta == null) {
            val singleBlockMaxLines = if (compactLandscape) 2 else 3
            val exceedsCapacity = remember(preview.primary, primaryStyle, maxWidthPx, singleBlockMaxLines) {
                textMeasurer.measure(
                    text = preview.primary,
                    style = primaryStyle,
                    maxLines = singleBlockMaxLines,
                    constraints = Constraints(maxWidth = maxWidthPx),
                ).hasVisualOverflow
            }
            if (exceedsCapacity) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(totalSlotHeight),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    MiuixScrollingLyricLine(
                        text = state.primaryText,
                        style = primaryStyle,
                        color = color,
                        wordProgress = state.primaryProgress,
                        allowMarquee = isPlaying,
                    )
                }
            } else {
                Text(
                    text = state.primaryText,
                    style = primaryStyle,
                    color = color,
                    minLines = singleBlockMaxLines,
                    maxLines = singleBlockMaxLines,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.fillMaxWidth().height(totalSlotHeight),
                )
            }
        } else {
            val primaryMaxLines = if (compactLandscape) 1 else 2
            val primaryExceeds = remember(preview.primary, primaryStyle, maxWidthPx, primaryMaxLines) {
                textMeasurer.measure(
                    text = preview.primary,
                    style = primaryStyle,
                    maxLines = primaryMaxLines,
                    constraints = Constraints(maxWidth = maxWidthPx),
                ).hasVisualOverflow
            }
            val secondaryExceeds = remember(secondaryMeta, secondaryStyle, maxWidthPx) {
                textMeasurer.measure(
                    text = secondaryMeta,
                    style = secondaryStyle,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxWidthPx),
                ).hasVisualOverflow
            }
            Column(modifier = Modifier.fillMaxWidth().height(totalSlotHeight)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(primarySlotHeight),
                    contentAlignment = if (primaryExceeds) Alignment.CenterStart else Alignment.TopStart,
                ) {
                    if (primaryExceeds) {
                        MiuixScrollingLyricLine(
                            text = state.primaryText,
                            style = primaryStyle,
                            color = color,
                            wordProgress = state.primaryProgress,
                            allowMarquee = isPlaying,
                        )
                    } else {
                        Text(
                            text = state.primaryText,
                            style = primaryStyle,
                            color = color,
                            minLines = primaryMaxLines,
                            maxLines = primaryMaxLines,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(slotGap))
                Box(
                    modifier = Modifier.fillMaxWidth().height(secondarySlotHeight),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (secondaryExceeds) {
                        MiuixScrollingLyricLine(
                            text = secondaryText,
                            style = secondaryStyle,
                            color = color.copy(alpha = color.alpha * secondaryAlpha),
                            wordProgress = state.secondaryProgress,
                            allowMarquee = isPlaying && preview.secondary?.mode != SecondaryTextMode.NEXT_LYRIC,
                        )
                    } else {
                        Text(
                            text = secondaryText,
                            style = secondaryStyle,
                            color = color.copy(alpha = color.alpha * secondaryAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixScrollingLyricLine(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    wordProgress: LyricPresentation.WordProgress?,
    allowMarquee: Boolean,
    modifier: Modifier = Modifier,
    fadeWidth: Dp = 24.dp,
) {
    val density = LocalDensity.current
    var textLayout by remember(text.text, style) { mutableStateOf<TextLayoutResult?>(null) }
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    val scrollAnimatable = remember(text.text) { Animatable(0f) }
    var snappedInitial by remember(text.text) { mutableStateOf(false) }

    val contentWidthPx = textLayout?.size?.width?.toFloat() ?: 0f
    val maxScrollPx = (contentWidthPx - viewportWidthPx.toFloat()).coerceAtLeast(0f)
    val targetWordScrollPx = remember(textLayout, viewportWidthPx, contentWidthPx, wordProgress) {
        val layout = textLayout ?: return@remember 0f
        if (maxScrollPx <= 1f || text.isEmpty()) return@remember 0f
        val anchorChar = activeWordAnchorChar(wordProgress, text.length) ?: return@remember 0f
        val floorIndex = anchorChar.toInt().coerceIn(0, text.length)
        val ceilIndex = (floorIndex + 1).coerceIn(0, text.length)
        val fraction = (anchorChar - floorIndex).coerceIn(0f, 1f)
        val startX = layout.getHorizontalPosition(floorIndex, usePrimaryDirection = true)
        val endX = layout.getHorizontalPosition(ceilIndex, usePrimaryDirection = true)
        val activeX = startX + (endX - startX) * fraction
        computeWordFollowScrollOffset(
            activeX = activeX,
            viewportWidth = viewportWidthPx.toFloat(),
            contentWidth = contentWidthPx,
        )
    }

    LaunchedEffect(text.text, targetWordScrollPx, wordProgress != null) {
        if (wordProgress != null) {
            if (!snappedInitial) {
                scrollAnimatable.snapTo(targetWordScrollPx)
                snappedInitial = true
            } else {
                scrollAnimatable.animateTo(targetWordScrollPx, tween(140))
            }
        }
    }

    LaunchedEffect(text.text, maxScrollPx, allowMarquee, wordProgress == null) {
        if (wordProgress != null || !allowMarquee || maxScrollPx <= 1f) {
            if (wordProgress == null) scrollAnimatable.snapTo(0f)
            return@LaunchedEffect
        }
        val speedPxPerSec = with(density) { 36.dp.toPx() }.coerceAtLeast(1f)
        val durationMs = ((maxScrollPx / speedPxPerSec) * 1000f).roundToInt().coerceAtLeast(800)
        while (true) {
            scrollAnimatable.snapTo(0f)
            delay(800L)
            scrollAnimatable.animateTo(
                targetValue = maxScrollPx,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
            delay(1200L)
        }
    }

    val currentScrollPx = when {
        maxScrollPx <= 1f -> 0f
        wordProgress != null -> if (snappedInitial) scrollAnimatable.value else targetWordScrollPx
        allowMarquee -> scrollAnimatable.value
        else -> 0f
    }.coerceIn(0f, maxScrollPx)

    Layout(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .graphicsLayer {
                compositingStrategy = if (maxScrollPx > 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
            .drawWithContent {
                drawContent()
                if (maxScrollPx > 1f && size.width > 0f) {
                    val fadePx = fadeWidth.toPx().coerceAtMost(size.width * 0.45f)
                    val leftFadeStrength = (currentScrollPx / fadePx).coerceIn(0f, 1f)
                    val rightFadeStrength = ((maxScrollPx - currentScrollPx) / fadePx).coerceIn(0f, 1f)
                    val leftStop = (fadePx / size.width).coerceIn(0f, 0.45f)
                    val rightStop = (1f - leftStop).coerceIn(leftStop, 1f)
                    val startColor = Color.Black.copy(alpha = 1f - leftFadeStrength)
                    val endColor = Color.Black.copy(alpha = 1f - rightFadeStrength)
                    val isRtl = layoutDirection == LayoutDirection.Rtl
                    val mask = if (isRtl) {
                        Brush.horizontalGradient(
                            0f to endColor,
                            leftStop to Color.Black,
                            rightStop to Color.Black,
                            1f to startColor,
                        )
                    } else {
                        Brush.horizontalGradient(
                            0f to startColor,
                            leftStop to Color.Black,
                            rightStop to Color.Black,
                            1f to endColor,
                        )
                    }
                    drawRect(brush = mask, blendMode = BlendMode.DstIn)
                }
            },
        content = {
            Text(
                text = text,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                onTextLayout = { textLayout = it },
            )
        },
    ) { measurables, constraints ->
        val viewportWidth = constraints.maxWidth
        if (viewportWidthPx != viewportWidth) viewportWidthPx = viewportWidth
        val placeable = measurables.single().measure(
            constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity),
        )
        layout(viewportWidth, placeable.height) {
            placeable.placeRelative(x = -currentScrollPx.roundToInt(), y = 0)
        }
    }
}

private fun formatPrimaryLyricSource(
    apiPath: String?,
    sourceLabel: String?,
    sourceApp: String?
): String? {
    val label = sourceLabel?.trim().takeUnless { it.isNullOrBlank() }
        ?: sourceApp?.trim().takeUnless { it.isNullOrBlank() }

    return when (apiPath) {
        "Online API" -> label?.let { "$it [在线]" } ?: "在线歌词"
        "Online Cache" -> label?.let { "$it [缓存]" } ?: "在线歌词缓存"
        "Local LRC" -> label ?: "本地歌词"
        "Lyricon" -> label?.let { "$it [Lyricon]" } ?: "Lyricon"
        "SuperLyric" -> label?.let { "$it [SuperLyric]" } ?: "SuperLyric"
        "Lyric Getter" -> label?.let { "$it [Lyric Getter]" } ?: "Lyric Getter"
        "Notification" -> label?.let { "$it [通知歌词]" } ?: "通知歌词"
        else -> label ?: apiPath?.trim().takeUnless { it.isNullOrBlank() }
    }
}

internal fun isOnlineLyricSource(apiPath: String?): Boolean {
    return apiPath == "Online API" || apiPath == "Online Cache"
}

internal fun formatPlaybackTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 128
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 128
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

@Composable
private fun MiuixHomeMediaCardPreviewShell(
    title: String,
    artist: String,
    preview: HomeLyricPreviewDisplay.Preview,
    previewState: HighlightedLyricPreviewState,
    compactLandscape: Boolean,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    positionMs: Long = 72_000L,
    durationMs: Long = 218_000L,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val cardPadding = if (compactLandscape) 16.dp else 20.dp
    val timestampStyle = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum")

    val header: @Composable () -> Unit = {
        val artSize = if (compactLandscape) 60.dp else 80.dp
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = if (compactLandscape) 64.dp else 84.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(artSize)
                    .clip(RoundedCornerShape(if (compactLandscape) 12.dp else 16.dp))
                    .background(accentColor.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(if (compactLandscape) 24.dp else 32.dp),
                )
            }
            Spacer(modifier = Modifier.width(if (compactLandscape) 12.dp else 16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = if (compactLandscape) 17.sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(if (compactLandscape) 2.dp else 4.dp))
                Text(
                    text = artist,
                    fontSize = if (compactLandscape) 14.sp else 16.sp,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(if (compactLandscape) 2.dp else 4.dp))
                Text(
                    text = "Apple Music · QQ音乐 [在线]",
                    fontSize = 12.sp,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    val lyricBlock: @Composable (Modifier) -> Unit = { mod ->
        Column(modifier = mod) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Lyric:",
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tap to copy",
                        fontSize = 10.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f),
                        maxLines = 1,
                    )
                }
                IconButton(
                    onClick = {},
                    backgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                    cornerRadius = 16.dp,
                    minWidth = 32.dp,
                    minHeight = 32.dp,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.FullScreen),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            MiuixHomeLyricText(
                preview = preview,
                wordLine = null,
                sidecarTimings = null,
                color = accentColor,
                playbackState = null,
                fallbackPositionMs = null,
                compactLandscape = compactLandscape,
                isPlaying = true,
                previewStateOverride = previewState,
            )
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(cardPadding)) {
            if (compactLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(modifier = Modifier.weight(0.45f)) { header() }
                    lyricBlock(Modifier.weight(0.55f).heightIn(min = 82.dp))
                }
            } else {
                header()
                Spacer(modifier = Modifier.height(20.dp))
                lyricBlock(Modifier.fillMaxWidth().heightIn(min = 110.dp))
            }
            Column(modifier = Modifier.fillMaxWidth().padding(top = if (compactLandscape) 6.dp else 10.dp)) {
                HyperOsMediaSeekBar(
                    value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                    enabled = true,
                    onValueChange = {},
                    onValueChangeFinished = {},
                    activeColor = accentColor,
                    trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.18f else 0.12f),
                )
                Spacer(modifier = Modifier.height(if (compactLandscape) 0.dp else 2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatPlaybackTime(positionMs),
                        fontSize = 12.sp,
                        style = timestampStyle,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                    Text(
                        text = formatPlaybackTime(durationMs),
                        fontSize = 12.sp,
                        style = timestampStyle,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.height(if (compactLandscape) 6.dp else 10.dp))
                val playSize = if (compactLandscape) 44.dp else 56.dp
                val iconSize = if (compactLandscape) 26.dp else 32.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 20.dp else 24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {}) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_previous),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                    IconButton(
                        onClick = {},
                        modifier = Modifier.size(playSize).background(accentColor, CircleShape),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pause),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                    IconButton(onClick = {}) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                }
            }
        }
    }
}

private fun buildPreviewHighlightState(
    preview: HomeLyricPreviewDisplay.Preview,
    accentColor: Color,
    syllableWords: List<String>? = null,
    activePositionMs: Long = 0L,
    stepMs: Long = 450L,
): HighlightedLyricPreviewState {
    val progress = syllableWords?.let { words ->
        var t = 0L
        val syllables = words.map { word ->
            val start = t
            t += stepMs
            SyllableInfo(start, t, word)
        }
        WordProgressCalculator.compute(preview.primary, 0L, t, syllables, activePositionMs)
    }
    val annotated = highlightLyricPreview(preview, progress, accentColor)
    return HighlightedLyricPreviewState(
        annotated = annotated,
        primaryText = annotated.subSequence(0, preview.primary.length),
        secondaryText = preview.secondary?.let {
            annotated.subSequence(preview.primary.length + 1, annotated.length)
        },
        primaryProgress = progress,
        secondaryProgress = null,
    )
}

@Preview(
    name = "Home Long Lyric - Portrait Dark (2+1 vs Scroll)",
    widthDp = 412,
    heightDp = 760,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
private fun MiuixHomeLongLyricPortraitDarkPreview() {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        val accent = Color(0xFF64B5F6)
        val wrappedPreview = HomeLyricPreviewDisplay.Preview(
            primary = "Caught in a landslide, no escape from reality today",
            secondary = SecondaryTextResolver.Resolved(
                SecondaryTextMode.TRANSLATION,
                "深陷泥沼之中，今天也无处逃离现实",
            ),
        )
        val wrappedState = buildPreviewHighlightState(
            preview = wrappedPreview,
            accentColor = accent,
            syllableWords = listOf("Caught ", "in ", "a ", "landslide, ", "no ", "escape ", "from ", "reality ", "today"),
            activePositionMs = 2_000L,
        )
        val rapWords = listOf(
            "When ", "the ", "night ", "has ", "come ", "and ", "the ", "land ", "is ", "dark ",
            "and ", "the ", "moon ", "is ", "the ", "only ", "light ", "we'll ", "see ", "across ",
            "the ", "silver ", "sky ", "forever ", "burning ", "bright ", "through ", "the ", "silence",
        )
        val scrollPreview = HomeLyricPreviewDisplay.Preview(
            primary = rapWords.joinToString(""),
            secondary = SecondaryTextResolver.Resolved(
                SecondaryTextMode.TRANSLATION,
                "当黑夜降临大地归于沉寂，唯有明月照亮银色苍穹并在寂静中永恒闪耀",
            ),
        )
        val scrollState = buildPreviewHighlightState(
            preview = scrollPreview,
            accentColor = accent,
            syllableWords = rapWords,
            activePositionMs = 6_200L,
        )
        Column(
            modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MiuixHomeMediaCardPreviewShell(
                title = "Bohemian Rhapsody",
                artist = "Queen",
                preview = wrappedPreview,
                previewState = wrappedState,
                compactLandscape = false,
                accentColor = accent,
            )
            MiuixHomeMediaCardPreviewShell(
                title = "Ultra Long Rap Verse Demo",
                artist = "Capsulyric Preview",
                preview = scrollPreview,
                previewState = scrollState,
                compactLandscape = false,
                accentColor = accent,
                positionMs = 112_000L,
            )
        }
    }
}

@Preview(
    name = "Home Long Lyric - Portrait Light (2+1)",
    widthDp = 412,
    heightDp = 420,
    showBackground = true,
    backgroundColor = 0xFFF7F7F7,
)
@Composable
private fun MiuixHomeLongLyricPortraitLightPreview() {
    MiuixTheme(colors = remember { lightColorScheme() }) {
        val accent = Color(0xFF1E88E5)
        val wrappedPreview = HomeLyricPreviewDisplay.Preview(
            primary = "Open your eyes, look up to the skies and see the stars",
            secondary = SecondaryTextResolver.Resolved(
                SecondaryTextMode.TRANSLATION,
                "睁开双眼抬头仰望夜空，看见满天闪烁的星光",
            ),
        )
        val wrappedState = buildPreviewHighlightState(
            preview = wrappedPreview,
            accentColor = accent,
            syllableWords = listOf("Open ", "your ", "eyes, ", "look ", "up ", "to ", "the ", "skies ", "and ", "see ", "the ", "stars"),
            activePositionMs = 2_400L,
        )
        Box(modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface).padding(16.dp)) {
            MiuixHomeMediaCardPreviewShell(
                title = "Bohemian Rhapsody",
                artist = "Queen",
                preview = wrappedPreview,
                previewState = wrappedState,
                compactLandscape = false,
                accentColor = accent,
            )
        }
    }
}

@Preview(
    name = "Home Long Lyric - Compact Landscape (1+1 Scroll)",
    widthDp = 840,
    heightDp = 280,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
private fun MiuixHomeLongLyricCompactLandscapePreview() {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        val accent = Color(0xFF64B5F6)
        val words = listOf(
            "Because ", "I'm ", "easy ", "come, ", "easy ", "go, ", "little ", "high, ",
            "little ", "low, ", "any ", "way ", "the ", "wind ", "blows ", "doesn't ", "really ", "matter",
        )
        val scrollPreview = HomeLyricPreviewDisplay.Preview(
            primary = words.joinToString(""),
            secondary = SecondaryTextResolver.Resolved(
                SecondaryTextMode.NEXT_LYRIC,
                "Nothing really matters, anyone can see, nothing really matters to me",
            ),
        )
        val scrollState = buildPreviewHighlightState(
            preview = scrollPreview,
            accentColor = accent,
            syllableWords = words,
            activePositionMs = 3_900L,
        )
        Box(modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface).padding(16.dp)) {
            MiuixHomeMediaCardPreviewShell(
                title = "Bohemian Rhapsody",
                artist = "Queen",
                preview = scrollPreview,
                previewState = scrollState,
                compactLandscape = true,
                accentColor = accent,
            )
        }
    }
}


