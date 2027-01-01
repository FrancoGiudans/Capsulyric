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

package com.example.islandlyrics.feature.main.material

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import android.widget.Toast
import com.example.islandlyrics.core.network.OfflineModeManager
import androidx.core.graphics.createBitmap
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.islandlyrics.R
import com.example.islandlyrics.ui.adaptive.AdaptiveTwoPane
import com.example.islandlyrics.ui.adaptive.AdaptiveWidthItem
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.WindowSizeTier
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import kotlinx.coroutines.launch
import com.example.islandlyrics.runtime.media.openMediaApp
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.runtime.service.MediaMonitorService
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.theme.material.MaterialBlurMediumTopAppBar
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import com.example.islandlyrics.core.theme.generatePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.feature.main.HomeLyricPreviewDisplay
import com.example.islandlyrics.feature.main.activeWordAnchorChar
import com.example.islandlyrics.feature.main.computeWordFollowScrollOffset
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackStart
import com.example.islandlyrics.feature.main.miuix.MiuixHomeColorConfig
import com.example.islandlyrics.feature.main.miuix.MiuixHomeColorPreferences
import com.example.islandlyrics.feature.main.miuix.playbackLines
import com.example.islandlyrics.feature.main.miuix.playbackWriters
import com.example.islandlyrics.feature.main.rememberHighlightedLyricPreviewState
import com.example.islandlyrics.feature.main.rememberHomeMediaCards
import com.example.islandlyrics.feature.mediacontrol.miuix.MediaControlColorSource
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import com.example.islandlyrics.ui.overlay.model.LyricPresentation
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode

private enum class BigStatusType {
    PERMISSION_REQUIRED,
    CONNECTING,
    DISCONNECTED,
    REBIND_FAILED,
    ACTIVE_PLAYING,
    ACTIVE_IDLE,
}

private const val SeekSyncThresholdMs = 250L
private const val SeekFallbackTimeoutMs = 4000L

@Composable
private fun statusActiveColor(): Color {
    return if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        Color(0xFF81C784)
    } else {
        Color(0xFF2E7D32)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("UNUSED_PARAMETER")
internal fun MainScreen(
    versionText: String,
    isDebugBuild: Boolean,
    onOpenSettings: () -> Unit,
    onOpenPersonalization: () -> Unit,
    onOpenWhitelist: () -> Unit,
    onOpenDebug: () -> Unit,
    onOpenPromotedSettings: () -> Unit,
    onStatusCardTap: () -> Unit,
    onOpenOnlineLyricRematch: () -> Unit,
    extraBottomPadding: Dp = 0.dp,
    onOpenLyricsPlayback: ((LayoutCoordinates?, LyricsPlaybackStart) -> Unit)? = null,
) {
    val repo = remember { LyricRepository.getInstance() }
    val context = LocalContext.current

    val repoPlaying by repo.isPlaying.observeAsState(false)
    val repoMetadata by repo.liveMetadata.observeAsState()
    val repoLyric by repo.liveLyric.observeAsState()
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

    val prefs = remember { AppPreferences.of(context) }
    val homeColors = MiuixHomeColorPreferences.observe(prefs)
    val onlineLyricCacheStore = remember(context) { OnlineLyricCacheStore(context) }
    var homeLyricPreviewDisplayModes by remember {
        mutableStateOf(HomeLyricPreviewDisplay.read(prefs))
    }
    var isCurrentTrackInstrumental by remember { mutableStateOf(false) }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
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

    val openPermissionSettings: () -> Unit = {
        try {
            context.startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        } catch (_: Exception) {}
    }

    val currentStatusType = when {
        !listenerEnabled -> BigStatusType.PERMISSION_REQUIRED
        isRebinding || serviceConnecting -> BigStatusType.CONNECTING
        serviceConnectionState == MediaMonitorService.ConnectionState.DISCONNECTED && rebindAttempts >= 2 -> BigStatusType.REBIND_FAILED
        serviceConnectionState == MediaMonitorService.ConnectionState.DISCONNECTED -> BigStatusType.DISCONNECTED
        whitelistedSessions.isNotEmpty() && repoPlaying -> BigStatusType.ACTIVE_PLAYING
        else -> BigStatusType.ACTIVE_IDLE
    }

    val (statusText, statusDetail, statusOnTap) = when (currentStatusType) {
        BigStatusType.PERMISSION_REQUIRED -> Triple(
            stringResource(R.string.main_status_permission_required),
            stringResource(R.string.main_status_open_settings),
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
        BigStatusType.ACTIVE_PLAYING, BigStatusType.ACTIVE_IDLE -> {
            val title = when {
                whitelistedSessions.isEmpty() -> R.string.main_status_service_ready
                repoPlaying -> R.string.main_status_listening_lyrics
                else -> R.string.main_status_connected_sessions
            }
            val detail = if (whitelistedSessions.isEmpty()) {
                stringResource(R.string.main_status_no_active_sessions)
            } else {
                stringResource(R.string.main_status_session_count_fmt, whitelistedSessions.size)
            }
            Triple(stringResource(title), detail, null)
        }
    }

    val layoutInfo = LocalAppWindowLayout.current
    val layoutDirection = LocalLayoutDirection.current
    val useTwoPane = layoutInfo.tier == WindowSizeTier.CompactLandscape ||
        layoutInfo.tier == WindowSizeTier.Expanded ||
        layoutInfo.tier == WindowSizeTier.ExtraLarge
    val compactLandscape = layoutInfo.tier == WindowSizeTier.CompactLandscape
    val sessionPagerState = rememberPagerState(pageCount = { whitelistedSessions.size.coerceAtLeast(1) })
    val showIdleCard = currentStatusType == BigStatusType.ACTIVE_IDLE && whitelistedSessions.isEmpty()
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

    val topBarState = rememberTopAppBarState()
    val useMediumTopBar = !useTwoPane && !layoutInfo.isShortHeight
    LaunchedEffect(useMediumTopBar) {
        if (!useMediumTopBar) topBarState.heightOffset = 0f
    }
    val topBarScrollBehavior = if (useMediumTopBar) {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topBarState)
    } else {
        TopAppBarDefaults.pinnedScrollBehavior(topBarState)
    }

    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        containerColor = materialPageContainerColor(),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (useMediumTopBar) {
                MaterialBlurMediumTopAppBar(
                    title = {
                        Text(text = stringResource(R.string.app_name))
                    },
                    actions = {
                        if (isDebugBuild) {
                            IconButton(onClick = onOpenDebug) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_bug_report),
                                    contentDescription = stringResource(R.string.main_debug_center_cd)
                                )
                            }
                        }
                    },
                    scrollBehavior = topBarScrollBehavior,
                )
            } else {
                MaterialBlurTopAppBar(
                    title = {
                        Text(text = stringResource(R.string.app_name))
                    },
                    actions = {
                        if (isDebugBuild) {
                            IconButton(onClick = onOpenDebug) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_bug_report),
                                    contentDescription = stringResource(R.string.main_debug_center_cd)
                                )
                            }
                        }
                    },
                    scrollBehavior = topBarScrollBehavior,
                )
            }
        }
    ) { innerPadding ->
        if (useTwoPane) {
            AdaptiveTwoPane(
                startWeight = if (compactLandscape) 0.36f else 0.38f,
                spacing = 16.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = innerPadding.calculateStartPadding(layoutDirection) + 20.dp,
                        end = innerPadding.calculateEndPadding(layoutDirection) + 20.dp
                    ),
                startPane = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = innerPadding.calculateTopPadding() + 12.dp,
                                bottom = innerPadding.calculateBottomPadding() + 16.dp + extraBottomPadding
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatusPill(
                            statusText = statusText,
                            statusDetail = statusDetail,
                            status = currentStatusType,
                            onTap = statusOnTap
                        )
                        if (whitelistedSessions.isNotEmpty()) {
                            MaterialHomeSessionSelectorCard(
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
                            .verticalScroll(rememberScrollState())
                            .padding(
                                top = innerPadding.calculateTopPadding() + 12.dp,
                                bottom = innerPadding.calculateBottomPadding() + 16.dp + extraBottomPadding
                            ),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = if (compactLandscape) 720.dp else 680.dp)
                        ) {
                            if (showIdleCard) {
                                IdleCard()
                            } else if (whitelistedSessions.isNotEmpty()) {
                                MaterialSessionPagerSection(
                                    sessions = whitelistedSessions,
                                    homeColors = homeColors,
                                    pagerState = sessionPagerState,
                                    compactLandscape = compactLandscape,
                                    primaryToken = mediaCards.primaryToken,
                                    primaryMetadata = repoMetadata,
                                    primaryLyricPreview = primaryLyricPreview,
                                    primaryWordLine = previewWordLine,
                                    primarySidecarTimings = previewSidecarTimings,
                                    primaryLyricSource = primaryLyricSourceText,
                                    primaryIsInstrumental = isCurrentTrackInstrumental,
                                    primaryHasTimeline = repoParsedLyrics?.lines?.isNotEmpty() == true,
                                    primaryLyricResolveState = repoLyricResolveState,
                                    primaryAlbumArt = repoAlbumArt,
                                    primaryProgress = repoProgress,
                                    primaryIsPlaying = repoPlaying,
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = innerPadding.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraTop = 16.dp,
                    extraBottom = 16.dp + extraBottomPadding,
                    extraStart = 16.dp,
                    extraEnd = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    AdaptiveWidthItem {
                        StatusPill(
                            statusText = statusText,
                            statusDetail = statusDetail,
                            status = currentStatusType,
                            onTap = statusOnTap
                        )
                    }
                }

                item {
                    AdaptiveWidthItem {
                        if (showIdleCard) {
                            IdleCard()
                        } else if (whitelistedSessions.isNotEmpty()) {
                            MaterialSessionPagerSection(
                                sessions = whitelistedSessions,
                                homeColors = homeColors,
                                pagerState = sessionPagerState,
                                compactLandscape = false,
                                primaryToken = mediaCards.primaryToken,
                                primaryMetadata = repoMetadata,
                                primaryLyricPreview = primaryLyricPreview,
                                primaryWordLine = previewWordLine,
                                primarySidecarTimings = previewSidecarTimings,
                                primaryLyricSource = primaryLyricSourceText,
                                primaryIsInstrumental = isCurrentTrackInstrumental,
                                primaryHasTimeline = repoParsedLyrics?.lines?.isNotEmpty() == true,
                                primaryLyricResolveState = repoLyricResolveState,
                                primaryAlbumArt = repoAlbumArt,
                                primaryProgress = repoProgress,
                                primaryIsPlaying = repoPlaying,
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
    }
}

@Composable
private fun MaterialSessionPagerSection(
    sessions: List<MediaController>,
    homeColors: MiuixHomeColorConfig,
    pagerState: androidx.compose.foundation.pager.PagerState,
    compactLandscape: Boolean,
    primaryToken: Any?,
    primaryMetadata: LyricRepository.MediaInfo?,
    primaryLyricPreview: HomeLyricPreviewDisplay.Preview?,
    primaryWordLine: LyricLine?,
    primarySidecarTimings: LineSidecarTimings?,
    primaryLyricSource: String?,
    primaryIsInstrumental: Boolean,
    primaryHasTimeline: Boolean,
    primaryLyricResolveState: LyricRepository.LyricResolveState,
    primaryAlbumArt: Bitmap?,
    primaryProgress: LyricRepository.PlaybackProgress?,
    primaryIsPlaying: Boolean?,
    showOnlineRematch: Boolean,
    onOpenOnlineLyricRematch: () -> Unit,
    playbackStart: LyricsPlaybackStart? = null,
    onOpenLyricsPlayback: ((LayoutCoordinates?, LyricsPlaybackStart) -> Unit)? = null,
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
            pageSpacing = 14.dp,
            beyondViewportPageCount = if (sessions.size > 1) 1 else 0,
            verticalAlignment = Alignment.Top,
            key = { sessions[it].sessionToken },
        ) { page ->
            val controller = sessions[page]
            val isPrimary = controller.sessionToken == primaryToken
            MediaSessionCard(
                controller = controller,
                homeColors = homeColors,
                isPrimary = isPrimary,
                primaryMetadata = if (isPrimary) primaryMetadata else null,
                primaryLyric = if (isPrimary) primaryLyricPreview else null,
                primaryWordLine = if (isPrimary) primaryWordLine else null,
                primarySidecarTimings = if (isPrimary) primarySidecarTimings else null,
                primaryLyricSource = if (isPrimary) primaryLyricSource else null,
                primaryIsInstrumental = isPrimary && primaryIsInstrumental,
                primaryHasTimeline = isPrimary && primaryHasTimeline,
                primaryLyricResolveState = primaryLyricResolveState,
                primaryAlbumArt = if (isPrimary) primaryAlbumArt else null,
                primaryProgress = if (isPrimary) primaryProgress else null,
                primaryIsPlaying = if (isPrimary) primaryIsPlaying else null,
                showOnlineLyricRematch = isPrimary && showOnlineRematch,
                onOpenOnlineLyricRematch = onOpenOnlineLyricRematch,
                minCardHeight = minCardHeight,
                onHeightMeasured = { measuredHeight ->
                    if (pageHeights[controller.sessionToken] != measuredHeight) {
                        pageHeights[controller.sessionToken] = measuredHeight
                    }
                },
                compactLandscape = compactLandscape,
                onOpenLyricsPlayback = if (isPrimary && onOpenLyricsPlayback != null && playbackStart != null) {
                    { anchor -> onOpenLyricsPlayback(anchor, playbackStart) }
                } else {
                    null
                },
            )
        }
        if (sessions.size > 1) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(sessions.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(if (active) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialHomeSessionSelectorCard(
    sessions: List<MediaController>,
    primaryToken: Any?,
    selectedIndex: Int,
    onSelectSession: (Int) -> Unit,
) {
    val context = LocalContext.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSession(index) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeDotColor = statusActiveColor()
                        ComposeCanvas(modifier = Modifier.size(8.dp)) {
                            drawCircle(
                                color = if (isPrimary) activeDotColor else Color.Gray.copy(alpha = 0.5f)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title?.takeIf { it.isNotBlank() } ?: appName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = appName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    statusText: String,
    statusDetail: String,
    status: BigStatusType,
    onTap: (() -> Unit)?,
) {
    val (icon, accent) = when (status) {
        BigStatusType.ACTIVE_PLAYING -> Icons.Rounded.GraphicEq to statusActiveColor()
        BigStatusType.ACTIVE_IDLE -> Icons.Rounded.CheckCircle to MaterialTheme.colorScheme.onSurfaceVariant
        BigStatusType.CONNECTING -> Icons.Default.Refresh to MaterialTheme.colorScheme.primary
        else -> Icons.Rounded.ErrorOutline to MaterialTheme.colorScheme.error
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = accent.copy(alpha = 0.09f).compositeOver(MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = statusText,
                    modifier = Modifier.padding(end = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = statusDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (onTap != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun IdleCard() {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 180.dp)
                .padding(24.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music_note),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(18.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = stringResource(R.string.status_idle_waiting), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.main_idle_card_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaSessionCard(
    controller: MediaController,
    homeColors: MiuixHomeColorConfig,
    isPrimary: Boolean,
    primaryMetadata: LyricRepository.MediaInfo?,
    primaryLyric: HomeLyricPreviewDisplay.Preview?,
    primaryWordLine: LyricLine?,
    primarySidecarTimings: LineSidecarTimings?,
    primaryLyricSource: String?,
    primaryIsInstrumental: Boolean,
    primaryHasTimeline: Boolean,
    primaryLyricResolveState: LyricRepository.LyricResolveState,
    primaryAlbumArt: Bitmap?,
    primaryProgress: LyricRepository.PlaybackProgress?,
    primaryIsPlaying: Boolean?,
    showOnlineLyricRematch: Boolean,
    onOpenOnlineLyricRematch: () -> Unit,
    minCardHeight: Dp,
    onHeightMeasured: (Int) -> Unit,
    compactLandscape: Boolean = false,
    onOpenLyricsPlayback: ((LayoutCoordinates?) -> Unit)? = null,
) {
    var lyricCoordinates by remember(controller) { mutableStateOf<LayoutCoordinates?>(null) }
    var localMetadata by remember(controller) { mutableStateOf(controller.metadata) }
    var localPlaybackState by remember(controller) { mutableStateOf(controller.playbackState) }

    DisposableEffect(controller) {
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                localPlaybackState = state
            }

            override fun onMetadataChanged(meta: MediaMetadata?) {
                localMetadata = meta
            }
        }
        controller.registerCallback(callback)
        onDispose { controller.unregisterCallback(callback) }
    }

    val title = if (isPrimary) {
        primaryMetadata?.title ?: localMetadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
    } else {
        localMetadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
    }
    val artist = if (isPrimary) {
        primaryMetadata?.artist ?: localMetadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
    } else {
        localMetadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
    }
    val albumArt = if (isPrimary) {
        primaryAlbumArt ?: localMetadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: localMetadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
    } else {
        localMetadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: localMetadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
    }
    val lyric = if (isPrimary) primaryLyric else null
    val duration = if (isPrimary) {
        primaryProgress?.duration ?: primaryMetadata?.duration
        ?: localMetadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    } else {
        localMetadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    }
    val position = if (isPrimary) {
        primaryProgress?.position ?: calculatePlaybackPosition(localPlaybackState, duration)
    } else {
        calculatePlaybackPosition(localPlaybackState, duration)
    }
    val isPlaying = if (isPrimary) {
        primaryIsPlaying ?: isPlaybackActive(localPlaybackState)
    } else {
        isPlaybackActive(localPlaybackState)
    }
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
    var albumColor by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(albumArt) {
        val palette = albumArt?.generatePalette()
        albumColor = (palette?.vibrantSwatch ?: palette?.mutedSwatch ?: palette?.dominantSwatch)?.rgb
    }
    val colors = MaterialTheme.colorScheme
    val cardColor = albumColor?.let { Color(it).copy(alpha = 0.14f).compositeOver(colors.surfaceContainerLow) }
        ?: colors.surfaceContainerLow
    val cardBackgroundColor by animateColorAsState(cardColor, tween(500), label = "cardTint")
    val (lyricTarget, progressTarget) = remember(homeColors, albumColor, colors, cardColor) {
        fun resolve(enabled: Boolean, source: String, custom: Int, background: Color) = Color(
            MediaControlColorSource.resolveColor(
                enabled, source, albumColor, custom, background.toArgb(), colors.primary.toArgb()
            )
        )
        with(homeColors) {
            resolve(lyricColorEnabled, lyricColorSource, lyricCustomColor, colors.surfaceContainer) to
                resolve(progressColorEnabled, progressColorSource, progressCustomColor, cardColor)
        }
    }
    val lyricColor by animateColorAsState(lyricTarget, tween(500), label = "lyricColor")
    val progressColor by animateColorAsState(progressTarget, tween(500), label = "progressColor")

    Card(
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(containerColor = cardBackgroundColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minCardHeight)
    ) {
        val cardPadding = if (compactLandscape) 16.dp else 20.dp
        val verticalPaddingPx = with(LocalDensity.current) { (cardPadding * 2).roundToPx() }
        var topHeightPx by remember(controller, compactLandscape) { mutableIntStateOf(0) }
        var bottomHeightPx by remember(controller, compactLandscape) { mutableIntStateOf(0) }
        val reportNaturalHeight = {
            if (topHeightPx > 0 && bottomHeightPx > 0) {
                onHeightMeasured(topHeightPx + bottomHeightPx + verticalPaddingPx)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minCardHeight)
                .padding(cardPadding),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val context = LocalContext.current
            val appName = remember(controller.packageName) {
                ParserRuleHelper.getAppNameForPackage(context, controller.packageName)
            }
            val appIcon = remember(controller.packageName) {
                try {
                    val pm = context.packageManager
                    val drawable = pm.getApplicationIcon(controller.packageName)
                    (drawable as? BitmapDrawable)?.bitmap ?: run {
                        val bmp = createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight)
                        val canvas = Canvas(bmp)
                        drawable.setBounds(0, 0, canvas.width, canvas.height)
                        drawable.draw(canvas)
                        bmp
                    }
                } catch (_: Exception) {
                    null
                }
            }
            val openApp = { openMediaApp(context, controller, appName) }

            var isDragging by remember(sessionStateKey) { mutableStateOf(false) }
            var dragProgress by remember(sessionStateKey) { mutableFloatStateOf(0f) }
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
                if (remaining > 0L) {
                    delay(remaining)
                }
                if (pendingSeekPosition >= 0L) {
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
            val currentProgress = if (isDragging) {
                dragProgress
            } else {
                if (duration > 0) (effectivePosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
            }

            val trackHeaderContent: @Composable () -> Unit = {
                val artSize = if (compactLandscape) 56.dp else 92.dp
                val badgeSize = if (compactLandscape) 20.dp else 24.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = artSize)
                        .clip(MaterialTheme.shapes.large)
                        .clickable(onClick = openApp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(artSize)
                            .clip(if (compactLandscape) MaterialTheme.shapes.medium else MaterialTheme.shapes.largeIncreased)
                    ) {
                        if (albumArt != null) {
                            Image(
                                bitmap = albumArt.asImageBitmap(),
                                contentDescription = stringResource(R.string.main_album_art_cd),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(if (compactLandscape) 12.dp else 16.dp),
                                color = MaterialTheme.colorScheme.surfaceDim,
                                modifier = Modifier.matchParentSize()
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_music_note),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(if (compactLandscape) 16.dp else 24.dp)
                                )
                            }
                        }

                        if (appIcon != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(if (compactLandscape) 2.dp else 4.dp)
                                    .size(badgeSize)
                            ) {
                                Image(
                                    bitmap = appIcon.asImageBitmap(),
                                    contentDescription = appName,
                                    modifier = Modifier.padding(if (compactLandscape) 3.dp else 4.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(if (compactLandscape) 12.dp else 16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title ?: stringResource(R.string.media_control_unknown_title),
                            style = if (compactLandscape) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(if (compactLandscape) 2.dp else 4.dp))
                        Text(
                            text = artist ?: stringResource(R.string.media_control_unknown_artist),
                            style = if (compactLandscape) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val primaryStatus = when {
                            primaryIsInstrumental -> stringResource(R.string.cache_management_type_instrumental)
                            !primaryLyricSource.isNullOrBlank() -> primaryLyricSource
                            else -> null
                        }
                        Spacer(modifier = Modifier.height(if (compactLandscape) 2.dp else 6.dp))
                        Text(
                            text = if (primaryStatus == null) appName else "$appName · $primaryStatus",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val lyricPanelContent: @Composable () -> Unit = {
                LyricPanel(
                    preview = lyric,
                    lyricColor = lyricColor,
                    compact = compactLandscape,
                    isPlaying = isPlaying,
                    wordLine = primaryWordLine,
                    sidecarTimings = primarySidecarTimings,
                    playbackState = localPlaybackState,
                    fallbackPositionMs = primaryProgress?.position,
                    onOpenLyricsPlayback = onOpenLyricsPlayback?.let { open -> { open(lyricCoordinates) } },
                    modifier = Modifier.onGloballyPositioned { lyricCoordinates = it },
                    emptyText = if (isPrimary) {
                        when {
                            primaryIsInstrumental -> stringResource(R.string.cache_management_type_instrumental)
                            primaryHasTimeline -> ""
                            primaryLyricResolveState == LyricRepository.LyricResolveState.NOT_FOUND ->
                                stringResource(R.string.main_lyrics_not_found)
                            else -> stringResource(R.string.main_waiting_for_lyrics)
                        }
                    } else {
                        stringResource(R.string.main_lyrics_unavailable)
                    }
                )
            }

            val sliderContent: @Composable () -> Unit = {
                val haptics = LocalHapticFeedback.current
                MediaProgressBar(
                    value = currentProgress,
                    color = progressColor,
                    enabled = duration > 0,
                    isPlaying = isPlaying,
                    isDragging = isDragging,
                    onValueChange = {
                        val previous = if (isDragging) dragProgress else currentProgress
                        if ((it == 0f || it == 1f) && it != previous) {
                            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        }
                        isDragging = true
                        dragProgress = it
                    },
                    onValueChangeFinished = {
                        if (isDragging && duration > 0) {
                            seekOriginPosition = position
                            pendingSeekPosition = (dragProgress.toDouble() * duration).toLong()
                            pendingSeekStartedAt = SystemClock.elapsedRealtime()
                            controller.transportControls.seekTo(pendingSeekPosition)
                        }
                        isDragging = false
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                val displayedMs = if (isDragging) (dragProgress.toDouble() * duration).toLong() else effectivePosition
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                    Text(
                        text = DateUtils.formatElapsedTime(displayedMs.coerceIn(0L, duration.coerceAtLeast(0L)) / 1000),
                        style = timeStyle,
                        color = if (isDragging) progressColor else colors.onSurface,
                        fontWeight = if (isDragging) FontWeight.Bold else FontWeight.Medium,
                    )
                    Text(
                        text = DateUtils.formatElapsedTime(duration.coerceAtLeast(0L) / 1000),
                        style = timeStyle,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            val transportRowContent: @Composable () -> Unit = {
                val playCorner by animateDpAsState(
                    targetValue = if (isPlaying) 22.dp else 36.dp,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "mainPlayShape"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 20.dp else 24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundTransportButton(R.drawable.ic_skip_previous, stringResource(R.string.action_previous)) { controller.transportControls.skipToPrevious() }
                    FilledIconButton(
                        onClick = { if (isPlaying) controller.transportControls.pause() else controller.transportControls.play() },
                        shape = RoundedCornerShape(playCorner),
                        modifier = Modifier.size(if (compactLandscape) 56.dp else 72.dp),
                    ) {
                        Icon(
                            painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                            contentDescription = if (isPlaying) {
                                stringResource(R.string.action_pause)
                            } else {
                                stringResource(R.string.action_play)
                            },
                            modifier = Modifier.size(if (compactLandscape) 28.dp else 34.dp)
                        )
                    }
                    RoundTransportButton(R.drawable.ic_skip_next, stringResource(R.string.action_next)) { controller.transportControls.skipToNext() }
                }
            }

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
                        Box(modifier = Modifier.weight(0.46f)) { trackHeaderContent() }
                        Box(modifier = Modifier.weight(0.54f)) {
                            lyricPanelContent()
                        }
                    }
                } else {
                    trackHeaderContent()
                    Spacer(modifier = Modifier.height(20.dp))
                    lyricPanelContent()
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged {
                        bottomHeightPx = it.height
                        reportNaturalHeight()
                    }
                    .padding(top = if (compactLandscape || showOnlineLyricRematch) 4.dp else 10.dp)
            ) {
                if (showOnlineLyricRematch) {
                    TextButton(onClick = onOpenOnlineLyricRematch, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.online_lyric_rematch_entry), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                sliderContent()
                Spacer(modifier = Modifier.height(if (compactLandscape) 8.dp else 14.dp))
                transportRowContent()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LyricPanel(
    preview: HomeLyricPreviewDisplay.Preview?,
    lyricColor: Color,
    compact: Boolean,
    isPlaying: Boolean,
    wordLine: LyricLine?,
    sidecarTimings: LineSidecarTimings?,
    playbackState: PlaybackState?,
    fallbackPositionMs: Long?,
    emptyText: String,
    onOpenLyricsPlayback: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val copiedText = stringResource(R.string.toast_copied)
    val lyricText = preview?.text?.takeIf { it.isNotBlank() }
    val lines = if (compact) 2 else 3
    val primaryStyle = MaterialTheme.typography.titleLarge.copy(
        fontSize = if (compact) 17.sp else 21.sp,
        lineHeight = if (compact) 23.sp else 28.sp,
        fontWeight = FontWeight.SemiBold,
    )
    // Match Compose's line-height ratio when system font scaling is nonlinear.
    val bodyHeight = with(LocalDensity.current) {
        val line = primaryStyle.fontSize.toDp() * (primaryStyle.lineHeight.value / primaryStyle.fontSize.value)
        line * lines
    }

    Surface(
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !lyricText.isNullOrBlank()) {
                lyricText?.let {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Lyric", it))
                    Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                }
            }
    ) {
        Column(modifier = Modifier.padding(if (compact) 10.dp else 16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.main_current_lyric_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (lyricText != null) {
                        Text(
                            text = stringResource(R.string.tap_to_copy_hint),
                            modifier = Modifier.padding(start = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onOpenLyricsPlayback != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalIconButton(
                        onClick = onOpenLyricsPlayback,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = stringResource(R.string.lyrics_playback_open),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = bodyHeight),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (preview != null) {
                    val state = rememberHighlightedLyricPreviewState(
                        preview = preview,
                        wordLine = wordLine,
                        color = lyricColor,
                        playbackState = playbackState,
                        fallbackPositionMs = fallbackPositionMs,
                        sidecarTimings = sidecarTimings,
                    )
                    val mode = preview.secondary?.mode
                    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
                        MaterialLyricLine(
                            state.primaryText, primaryStyle, lyricColor,
                            maxLines = if (state.secondaryText == null) lines else lines - 1,
                            progress = state.primaryProgress,
                            autoScroll = isPlaying,
                        )
                        state.secondaryText?.let { secondary ->
                            val secondaryStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = when {
                                    compact -> 13.sp
                                    mode == SecondaryTextMode.ROMANIZATION -> 14.sp
                                    else -> 15.sp
                                },
                                lineHeight = if (compact) 18.sp else 21.sp,
                            )
                            MaterialLyricLine(
                                secondary, secondaryStyle, lyricColor.copy(alpha = lyricColor.alpha * 0.8f),
                                maxLines = 1,
                                progress = state.secondaryProgress,
                                autoScroll = isPlaying && mode != SecondaryTextMode.NEXT_LYRIC,
                            )
                        }
                    }
                } else {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = lines,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialLyricLine(
    text: AnnotatedString,
    style: TextStyle,
    color: Color,
    maxLines: Int,
    progress: LyricPresentation.WordProgress?,
    autoScroll: Boolean,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = constraints.maxWidth
        // Highlight spans change on every tick, but do not affect wrapping.
        val overflow = remember(measurer, text.text, style, maxLines, width) {
            measurer.measure(
                text = text.text,
                style = style,
                maxLines = maxLines,
                constraints = Constraints(maxWidth = width),
            ).hasVisualOverflow
        }
        if (!overflow) {
            Text(text, style = style, color = color, maxLines = maxLines)
            return@BoxWithConstraints
        }

        val scroll = remember(text.text) { ScrollState(0) }
        var layout by remember(text.text, style) { mutableStateOf<TextLayoutResult?>(null) }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val limit = scroll.maxValue
        val speed = with(LocalDensity.current) { 36.dp.toPx() }
        val anchor = activeWordAnchorChar(progress, text.length)
        val target = layout?.let { line ->
            if (anchor == null) return@let null
            val index = anchor.toInt().coerceIn(0, text.length)
            val start = line.getHorizontalPosition(index, true)
            val end = line.getHorizontalPosition((index + 1).coerceAtMost(text.length), true)
            val x = start + (end - start) * (anchor - index)
            val contentWidth = line.size.width.toFloat()
            computeWordFollowScrollOffset(if (rtl) contentWidth - x else x, width.toFloat(), contentWidth).roundToInt()
        }
        var positioned by remember(scroll) { mutableStateOf(false) }
        LaunchedEffect(scroll, limit, target, progress != null, autoScroll, speed) {
            if (limit <= 1 || limit == Int.MAX_VALUE) return@LaunchedEffect
            if (progress != null) {
                if (target == null) return@LaunchedEffect
                if (positioned) scroll.animateScrollTo(target, tween(140)) else scroll.scrollTo(target)
                positioned = true
            } else {
                scroll.scrollTo(0)
                if (!autoScroll) return@LaunchedEffect
                val duration = (1000f * limit / speed).roundToInt().coerceAtLeast(800)
                while (true) {
                    delay(800)
                    scroll.animateScrollTo(limit, tween(duration, easing = LinearEasing))
                    delay(1200)
                    scroll.scrollTo(0)
                }
            }
        }
        Text(
            text = text,
            style = style,
            color = color,
            softWrap = false,
            maxLines = 1,
            onTextLayout = { layout = it },
            modifier = Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (size.width <= 0f || scroll.maxValue <= 1) return@drawWithContent
                    val fade = 24.dp.toPx().coerceAtMost(size.width * 0.45f)
                    val stop = fade / size.width
                    fun edge(px: Int) = Color.Black.copy(alpha = 1f - (px / fade).coerceIn(0f, 1f))
                    val left = if (rtl) scroll.maxValue - scroll.value else scroll.value
                    drawRect(
                        Brush.horizontalGradient(
                            0f to edge(left), stop to Color.Black,
                            1f - stop to Color.Black, 1f to edge(scroll.maxValue - left),
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
                .horizontalScroll(scroll, enabled = false),
        )
    }
}

@Composable
private fun RoundTransportButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(52.dp)) {
        Icon(painter = painterResource(iconRes), contentDescription = contentDescription, modifier = Modifier.size(26.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaProgressBar(
    value: Float,
    color: Color,
    enabled: Boolean,
    isPlaying: Boolean,
    isDragging: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = remember { SliderState(value) }
    state.value = value
    val interactions = remember { MutableInteractionSource() }
    val waveAmplitude by animateFloatAsState(
        targetValue = if (enabled && isPlaying && !isDragging) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "mainWaveAmplitude"
    )
    val density = LocalDensity.current
    val stroke = remember(density, isDragging) {
        Stroke(width = with(density) { (if (isDragging) 9.dp else 6.dp).toPx() }, cap = StrokeCap.Round)
    }
    Slider(
        state = state,
        modifier = modifier,
        enabled = enabled,
        interactionSource = interactions,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        thumb = {
            SliderDefaults.Thumb(
                interactionSource = interactions,
                colors = SliderDefaults.colors(thumbColor = color),
                enabled = enabled,
                thumbSize = if (isDragging) DpSize(8.dp, 32.dp) else DpSize(5.dp, 26.dp),
            )
        },
        track = { slider ->
            LinearWavyProgressIndicator(
                progress = { slider.value },
                modifier = Modifier.fillMaxWidth().height(28.dp).clearAndSetSemantics {},
                color = if (enabled) color else color.copy(alpha = 0.38f),
                trackColor = color.copy(alpha = if (enabled) 0.19f else 0.1f),
                stroke = stroke,
                trackStroke = stroke,
                gapSize = 8.dp,
                stopSize = 0.dp,
                amplitude = { waveAmplitude },
                wavelength = 24.dp,
                waveSpeed = 18.dp,
            )
        },
    )
}

@Composable
private fun formatPrimaryLyricSource(
    apiPath: String?,
    sourceLabel: String?,
    sourceApp: String?
): String? {
    val label = sourceLabel?.trim().takeUnless { it.isNullOrBlank() }
        ?: sourceApp?.trim().takeUnless { it.isNullOrBlank() }

    return when (apiPath) {
        "Online API" -> label?.let { "$it [${stringResource(R.string.oobe_source_badge_online)}]" }
            ?: stringResource(R.string.online_lyric_debug_cached_default_provider)
        "Online Cache" -> label?.let { "$it [${stringResource(R.string.cache_management_lyric_cache)}]" }
            ?: stringResource(R.string.cache_management_lyric_cache)
        "Local LRC" -> label ?: stringResource(R.string.settings_local_lyrics_title)
        "Lyricon" -> label?.let { "$it [Lyricon]" } ?: "Lyricon"
        "SuperLyric" -> label?.let { "$it [SuperLyric]" } ?: "SuperLyric"
        "Lyric Getter" -> label?.let { "$it [Lyric Getter]" } ?: "Lyric Getter"
        "Notification" -> label?.let { "$it [${stringResource(R.string.tab_notification)}]" }
            ?: stringResource(R.string.tab_notification)
        else -> label ?: apiPath?.trim().takeUnless { it.isNullOrBlank() }
    }
}

private fun isOnlineLyricSource(apiPath: String?): Boolean {
    return apiPath == "Online API" || apiPath == "Online Cache"
}

private fun isPlaybackActive(state: PlaybackState?): Boolean {
    val currentState = state?.state
    return currentState == PlaybackState.STATE_PLAYING || currentState == PlaybackState.STATE_BUFFERING
}

private fun calculatePlaybackPosition(
    state: PlaybackState?,
    duration: Long
): Long {
    if (state == null) return 0L
    var currentPos = state.position
    if (state.state == PlaybackState.STATE_PLAYING) {
        val timeDelta = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
        currentPos += (timeDelta * state.playbackSpeed).toLong()
    }
    if (duration > 0 && currentPos > duration) currentPos = duration
    return currentPos.coerceAtLeast(0L)
}
