/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint as AndroidPaint
import android.graphics.Shader
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.feature.main.belongsTo
import com.example.islandlyrics.feature.main.rememberWhitelistedMediaSessions
import com.example.islandlyrics.feature.main.selectHomePlaybackController
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricAlignment
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SharedTranslation
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import com.example.islandlyrics.lyrics.timing.SidecarTimingIndex
import com.example.islandlyrics.lyrics.timing.TimedSidecarText
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.miuix.HyperOsMediaSeekBar
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurBackdrop
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurEnabled
import com.example.islandlyrics.ui.miuix.blur.isMiuixSoftGlassEnabled
import com.example.islandlyrics.ui.miuix.blur.rememberMiuixOverlayBackdrop
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.navigation.LocalPageExpansionProgress
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsClock
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsVisibility
import com.example.islandlyrics.ui.overlay.floating.toLyricsClock
import com.example.islandlyrics.ui.overlay.model.SecondaryTextResolver
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.ui.overlay.model.forSecondary
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.RotateLeft
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val CurrentLineScale = 1.11f
private const val LyricRowScaleLimit = 1.13f
private val LyricRowSpacing = 10.dp
private val LyricVerticalPadding = 6.dp
private val InterludeDotDiameter = 11.dp
private val InterludeDotSpacing = 11.dp
private val InterludeDotWidth = 60.dp
private const val InterludeBreathPeriodMillis = 1_250L
private const val SeekAcknowledgementTimeout = 4_000L
private const val SeekPositionTolerance = 1_000L
private const val ControlsHideDelayMillis = 4_500L
private const val ControlsVisibilityMillis = 220
private const val AutoFollowDelayMillis = 5_000L
private const val LyricSelectionPreviewMillis = 180
private const val LyricSpringDampingRatio = 0.86f
private const val LyricSpringStiffness = 125f
private val LyricScrollSpringSpec = spring(
    dampingRatio = LyricSpringDampingRatio,
    stiffness = LyricSpringStiffness,
    visibilityThreshold = 0.0005f,
)
private val LyricWaveSpringSpec = spring(
    dampingRatio = LyricSpringDampingRatio,
    stiffness = LyricSpringStiffness,
    visibilityThreshold = 0.25f,
)
private val LyricWaveSettleSpringSpec = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 420f,
    visibilityThreshold = 0.25f,
)
private val LyricInterludeSpringSpec = spring(
    dampingRatio = 0.88f,
    stiffness = 130f,
    visibilityThreshold = 0.0005f,
)
private val LyricInterludeExitEasing = CubicBezierEasing(0.37f, 0f, 0.22f, 1f)

private enum class PlaybackSheet { Settings, Volume }
private enum class LyricSelectionPhase { Preview, Open, Closing }

@Composable
internal fun MiuixLyricsPlaybackScreen(
    start: LyricsPlaybackStart,
    onBack: () -> Unit,
    onOpenOnlineLyricRematch: () -> Unit,
    oledClockMode: Boolean = false,
    onOledClockModeChange: (Boolean) -> Unit = {},
    orientationOverridden: Boolean = false,
    onOrientationOverriddenChange: (Boolean) -> Unit = {},
) {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        LyricsPlaybackContent(
            start = start,
            onBack = onBack,
            onOpenOnlineLyricRematch = onOpenOnlineLyricRematch,
            oledClockMode = oledClockMode,
            onOledClockModeChange = onOledClockModeChange,
            orientationOverridden = orientationOverridden,
            onOrientationOverriddenChange = onOrientationOverriddenChange,
        )
    }
}

@Composable
private fun PlaybackSystemBars(hideBars: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val lightStatusBars = controller.isAppearanceLightStatusBars
        val lightNavigationBars = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = lightStatusBars
            controller.isAppearanceLightNavigationBars = lightNavigationBars
        }
    }
    if (hideBars) {
        DisposableEffect(window, view) {
            val controller = WindowCompat.getInsetsController(window, view)
            val bars = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
            val previousBehavior = controller.systemBarsBehavior
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(bars)
            onDispose {
                controller.show(bars)
                controller.systemBarsBehavior = previousBehavior
            }
        }
    }
}

@Composable
private fun LyricsPlaybackContent(
    start: LyricsPlaybackStart,
    onBack: () -> Unit,
    onOpenOnlineLyricRematch: () -> Unit,
    oledClockMode: Boolean = false,
    onOledClockModeChange: (Boolean) -> Unit = {},
    orientationOverridden: Boolean = false,
    onOrientationOverriddenChange: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val layoutInfo = LocalAppWindowLayout.current
    val landscape = layoutInfo.isLandscape && layoutInfo.widthDp >= 560.dp
    val repo = remember { LyricRepository.getInstance() }
    val reportedTrack = repo.liveMetadata.observeAsState(start.track)
    val track by remember(reportedTrack) {
        derivedStateOf(structuralEqualityPolicy()) { reportedTrack.value?.withoutRawMetadata() }
    }
    val parsed by repo.liveParsedLyrics.observeAsState()
    val lyricState = repo.liveLyric.observeAsState()
    val currentLineState = repo.liveCurrentLine.observeAsState()
    val albumArt by repo.liveTrackAlbumArt.observeAsState()
    val repoProgress = repo.liveProgress.observeAsState()
    val resolveState by repo.liveLyricResolveState.observeAsState(LyricRepository.LyricResolveState.PENDING)
    val primaryTokens = remember { FloatingLyricsVisibility.session.map { it.mediaSession }.distinctUntilChanged() }
    val primaryToken by primaryTokens.collectAsState(FloatingLyricsVisibility.session.value.mediaSession)
    val controllers = rememberWhitelistedMediaSessions()
    val controller by remember(controllers, reportedTrack, primaryToken) {
        derivedStateOf(structuralEqualityPolicy()) {
            val current = reportedTrack.value
            selectHomePlaybackController(controllers, current, current?.mediaSessionToken ?: primaryToken)
        }
    }
    var media by remember(controller) { mutableStateOf(controller?.metadata) }
    var playback by remember(controller) { mutableStateOf(controller?.playbackState) }

    DisposableEffect(controller) {
        val callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) { media = metadata }
            override fun onPlaybackStateChanged(state: PlaybackState?) { playback = state }
            override fun onSessionDestroyed() {
                media = null
                playback = null
            }
        }
        controller?.registerCallback(callback)
        onDispose { controller?.unregisterCallback(callback) }
    }

    // A notification lyric can change the raw title before the repository sees the metadata.
    val hasMatchingSession by remember(controller, reportedTrack) {
        derivedStateOf(structuralEqualityPolicy()) {
            val current = reportedTrack.value
            controller != null && current != null &&
                (current.mediaSessionToken?.let { it == controller?.sessionToken } ?: media.belongsTo(current))
        }
    }
    val cover by remember(albumArt, track, controller) {
        derivedStateOf(structuralEqualityPolicy()) {
            val published = albumArt?.takeIf { it.trackKey == track?.albumArtKey }?.bitmap
            published?.takeUnless(Bitmap::isRecycled) ?: media.takeIf { it.belongsTo(reportedTrack.value) }?.let {
                (it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    ?: it.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON))?.takeUnless(Bitmap::isRecycled)
            }
        }
    }
    val matchedPlayback = playback.takeIf { hasMatchingSession }
    val actions = matchedPlayback?.actions ?: 0L
    val playing = matchedPlayback?.state == PlaybackState.STATE_PLAYING
    val sessionDuration by remember(controller, track?.duration, hasMatchingSession) {
        derivedStateOf(structuralEqualityPolicy()) {
            if (hasMatchingSession && (track?.duration ?: 0L) <= 0L) {
                media?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
            } else {
                0L
            }
        }
    }
    val duration = track?.duration?.takeIf { it > 0L }
        ?: sessionDuration
    val sessionClock = remember(matchedPlayback) { matchedPlayback.toLyricsClock(null) }
    val hasTrack = track != null
    val clock = remember(sessionClock, matchedPlayback, hasTrack, repoProgress) {
        derivedStateOf {
            sessionClock ?: matchedPlayback.toLyricsClock(repoProgress.value?.position?.takeIf { hasTrack })
        }
    }
    val liveLines = remember(parsed) { parsed.playbackLines() }
    val liveWriters = remember(parsed) { parsed.playbackWriters() }
    val prefs = remember(context) { AppPreferences.of(context) }
    val activity = LocalActivity.current
    val configuration = LocalConfiguration.current
    val canToggleOrientation = activity != null && shouldShowOrientationToggle(configuration.smallestScreenWidthDp)
    val latestOrientationOverridden = rememberUpdatedState(orientationOverridden)
    val latestOnOrientationOverriddenChange = rememberUpdatedState(onOrientationOverriddenChange)
    val latestOnOledClockModeChange = rememberUpdatedState(onOledClockModeChange)
    DisposableEffect(activity) {
        onDispose {
            if (activity != null && !activity.isChangingConfigurations) {
                if (latestOrientationOverridden.value) {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    latestOnOrientationOverriddenChange.value(false)
                }
                latestOnOledClockModeChange.value(false)
            }
        }
    }
    val onToggleOrientation: (() -> Unit)? = if (canToggleOrientation) {
        {
            onOrientationOverriddenChange(true)
            activity.requestedOrientation = nextPlaybackOrientation(layoutInfo.isLandscape)
        }
    } else {
        null
    }
    val oledClockConfig = LyricsPlaybackOledClockPreferences.observe(prefs)
    val oledBrightnessScale = if (oledClockMode) {
        rememberOledBrightnessScale(oledClockConfig.brightnessPercent)
    } else 1f
    PlaybackSystemBars(LyricsPlaybackPreference.HideSystemBars.observe(prefs) || oledClockMode)
    MiuixBackHandler(enabled = oledClockMode) { onOledClockModeChange(false) }
    val showTranslation = LyricsPlaybackPreference.Translation.observe(prefs)
    val showRomanization = LyricsPlaybackPreference.Romanization.observe(prefs)
    val showWriters = LyricsPlaybackPreference.ShowWriters.observe(prefs)
    val duetAlignment = LyricsPlaybackPreference.DuetAlignment.observe(prefs)
    val blurLyrics = LyricsPlaybackPreference.LyricBlur.observe(prefs)
    val typography = LyricsPlaybackTypography.observe(prefs)
    val baseTitleStyle = MiuixTheme.textStyles.title2
    val baseBodyStyle = MiuixTheme.textStyles.body2
    val mainLyricStyle = remember(baseTitleStyle, typography) {
        baseTitleStyle.copy(
            fontSize = typography.size.sp,
            fontWeight = FontWeight(typography.weight.weight),
        )
    }
    val secondaryLyricStyle = remember(baseBodyStyle, typography) {
        baseBodyStyle.copy(
            fontSize = (typography.size * (14f / 24f)).coerceAtLeast(12f).sp,
            fontWeight = FontWeight((typography.weight.weight - 200).coerceAtLeast(FontWeight.Normal.weight)),
        )
    }
    val tintProgress = LyricsPlaybackPreference.AlbumProgress.observe(prefs)
    val tintLyrics = LyricsPlaybackPreference.AlbumText.observe(prefs)
    val keepScreenOn = LyricsPlaybackPreference.KeepScreenOn.observe(prefs)
    val autoHideControls = LyricsPlaybackPreference.AutoHideControls.observe(prefs)
    val autoFollow = LyricsPlaybackPreference.AutoFollow.observe(prefs)
    val coverAppearance by rememberPlaybackCoverAppearance(cover)
    val albumAccent = remember(coverAppearance) { playbackAlbumAccent(coverAppearance?.colors) }
    val lyricColor = if (tintLyrics) albumAccent else MiuixTheme.colorScheme.onSurface
    val expansionProgress = LocalPageExpansionProgress.current
    val title = stringResource(R.string.main_now_playing_title)
    val trackIdentity = remember(track) { track?.albumArtKey?.copy(duration = 0L) }
    var retainedLines by remember(start, trackIdentity) {
        mutableStateOf(start.lines.takeIf { start.matches(track) }.orEmpty())
    }
    var retainedWriters by remember(start, trackIdentity) {
        mutableStateOf(start.writers.takeIf { start.matches(track) }.orEmpty())
    }
    val lines = when {
        track == null -> emptyList()
        liveLines.isNotEmpty() -> liveLines
        resolveState == LyricRepository.LyricResolveState.NOT_FOUND -> emptyList()
        else -> retainedLines
    }
    val writers = when {
        track == null -> emptyList()
        liveLines.isNotEmpty() -> liveWriters
        resolveState == LyricRepository.LyricResolveState.NOT_FOUND -> emptyList()
        else -> retainedWriters
    }
    val writersText = remember(writers, showWriters) {
        if (showWriters) formatPlaybackWriters(writers) else null
    }
    SideEffect {
        retainedLines = lines
        retainedWriters = writers
    }
    val position = key(track?.packageName, track?.title, track?.artist) {
        rememberLyricsPlaybackPosition(clock, duration)
    }
    var following by remember(trackIdentity) { mutableStateOf(true) }
    var pendingSeek by remember(trackIdentity, controller) { mutableStateOf<Long?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var controlsTouched by remember { mutableStateOf(false) }
    var controlsInteraction by remember { mutableIntStateOf(0) }
    var languageMenuOpen by remember(landscape) { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<PlaybackSheet?>(null) }
    var sheetVisible by remember { mutableStateOf(false) }
    fun openSheet(target: PlaybackSheet) {
        sheet = target
        sheetVisible = true
    }
    fun finishClosingSheet(target: PlaybackSheet) {
        if (sheet == target && !sheetVisible) sheet = null
    }
    var lyricSelection by remember(trackIdentity) { mutableStateOf<LyricSelection?>(null) }
    var selectionPhase by remember(trackIdentity) { mutableStateOf(LyricSelectionPhase.Preview) }
    var controlsVisibleBeforeSelection by remember(trackIdentity) { mutableStateOf(true) }
    var loopRange by remember(trackIdentity, controller?.sessionToken) { mutableStateOf<LyricLoopRange?>(null) }
    val selectionActive = lyricSelection != null
    val previewIndex = lyricSelection?.initialIndex?.takeIf { selectionPhase == LyricSelectionPhase.Preview }
    LaunchedEffect(trackIdentity, previewIndex) {
        if (previewIndex != null) {
            delay(LyricSelectionPreviewMillis.toLong())
            selectionPhase = LyricSelectionPhase.Open
        }
    }
    val playbackBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val useSoftGlass = isMiuixSoftGlassEnabled() && isRuntimeShaderSupported()
    val recordBackdrop = selectionActive && LocalMiuixBlurEnabled.current ||
        useSoftGlass && (sheet != null || languageMenuOpen)
    val playbackBackdropModifier = if (recordBackdrop) {
        Modifier.layerBackdrop(playbackBackdrop)
    } else {
        Modifier
    }
    val overlayOpen = sheet != null || languageMenuOpen || selectionActive
    val canHideControls = !landscape && autoHideControls && playing && lines.isNotEmpty() && following &&
        !controlsTouched && !overlayOpen && pendingSeek == null && loopRange == null
    val showControls = if (selectionActive) controlsVisibleBeforeSelection else controlsVisible || !canHideControls
    LaunchedEffect(canHideControls, controlsVisible, controlsInteraction, selectionActive) {
        if (selectionActive) return@LaunchedEffect
        if (!canHideControls) {
            controlsVisible = true
        } else if (controlsVisible) {
            delay(ControlsHideDelayMillis)
            controlsVisible = false
        }
    }
    val seekController = controller?.takeIf {
        hasMatchingSession && duration > 0L && (actions == 0L || actions and PlaybackState.ACTION_SEEK_TO != 0L)
    }
    fun canSeekInCurrentTrack(controller: MediaController): Boolean {
        val current = repo.liveMetadata.value ?: return false
        if (current.albumArtKey != track?.albumArtKey) return false
        return current.mediaSessionToken?.let { it == controller.sessionToken }
            ?: controller.metadata.belongsTo(current)
    }
    val seek = if (seekController != null) { requested: Long ->
        if (canSeekInCurrentTrack(seekController)) {
            val target = requested.coerceIn(0L, duration)
            if (runCatching { seekController.transportControls.seekTo(target) }.isSuccess) {
                loopRange = null
                pendingSeek = target
            }
        }
    } else {
        null
    }
    val loopFailure = stringResource(R.string.lyrics_share_loop_failed)
    RunLyricsPlaybackLoop(
        range = loopRange,
        position = position,
        playing = playing,
        onSeek = { loopStart, initial ->
            seekController != null && canSeekInCurrentTrack(seekController) && runCatching {
                val transport = seekController.transportControls
                transport.seekTo(loopStart)
                if (initial && !playing &&
                    actions and (PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE) != 0L
                ) {
                    transport.play()
                }
            }.isSuccess
        },
        onSeekFailed = {
            loopRange = null
            Toast.makeText(context, loopFailure, Toast.LENGTH_SHORT).show()
        },
    )
    LaunchedEffect(seekController) {
        if (seekController == null) loopRange = null
    }

    LaunchedEffect(pendingSeek, trackIdentity, controller) {
        val target = pendingSeek ?: return@LaunchedEffect
        val confirmed = withTimeoutOrNull(SeekAcknowledgementTimeout) {
            snapshotFlow { position.value }.first { it != null && abs(it - target) <= SeekPositionTolerance }
        }
        if (confirmed != null) following = true
        pendingSeek = null
    }

    val lyricsContent: @Composable (Modifier, Modifier, PaddingValues, Boolean, Dp) -> Unit =
        { listModifier, fallbackModifier, contentPadding, blurEnabled, rowSpacing ->
            if (lines.isNotEmpty()) {
                key(trackIdentity) {
                    LyricsPlaybackList(
                        lines = lines,
                        sidecarTimings = parsed?.sidecarTimings ?: SidecarTimingIndex.EMPTY,
                        writersText = writersText,
                        duetAlignment = duetAlignment,
                        showTranslation = showTranslation,
                        showRomanization = showRomanization,
                        color = lyricColor,
                        mainStyle = mainLyricStyle,
                        secondaryStyle = secondaryLyricStyle,
                        position = position,
                        following = following,
                        autoFollow = autoFollow && playing && !overlayOpen && pendingSeek == null,
                        suspendScroll = selectionActive,
                        previewIndex = previewIndex,
                        blurEnabled = blurEnabled,
                        landscape = landscape,
                        onFollowingChange = { following = it },
                        onSeek = seek.takeUnless { selectionActive },
                        onSelect = { index ->
                            if (!overlayOpen) {
                                controlsVisibleBeforeSelection = controlsVisible || !canHideControls
                                selectionPhase = LyricSelectionPhase.Preview
                                lyricSelection = LyricSelection.start(lines, index)
                            }
                        },
                        contentPadding = contentPadding,
                        rowSpacing = rowSpacing,
                        modifier = listModifier,
                    )
                }
            } else {
                PlaybackLyricFallback(
                    hasTrack = hasTrack,
                    currentLine = currentLineState.value?.takeUnless { SecondaryTextResolver.isPlaceholder(it.text) } ?: parsed?.takeIf {
                        it.timelineCapability == LyricRepository.TimelineCapability.ACTIVE_LINE_ONLY
                    }?.lines?.firstOrNull(),
                    sidecarTimings = parsed?.sidecarTimings ?: SidecarTimingIndex.EMPTY,
                    lyric = lyricState.value,
                    resolveState = resolveState,
                    position = position,
                    lyricColor = lyricColor,
                    mainStyle = mainLyricStyle,
                    secondaryStyle = secondaryLyricStyle,
                    showTranslation = showTranslation,
                    showRomanization = showRomanization,
                    modifier = fallbackModifier,
                )
            }
        }
    val languageAction: @Composable () -> Unit = {
        PlaybackLanguageMenu(
            showTranslation = showTranslation,
            showRomanization = showRomanization,
            onTranslationChange = { LyricsPlaybackPreference.Translation.set(prefs, it) },
            onRomanizationChange = { LyricsPlaybackPreference.Romanization.set(prefs, it) },
            onExpandedChange = { languageMenuOpen = it },
            backdrop = playbackBackdrop.takeIf { useSoftGlass },
        )
    }
    val controls: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (loopRange != null) {
                TextButton(
                    text = stringResource(R.string.lyrics_share_loop_active),
                    onClick = { loopRange = null },
                    cornerRadius = 24.dp,
                )
            }
            val compactControls = landscape && layoutInfo.isShortHeight
            val spaciousLandscapeControls = landscape && !layoutInfo.isShortHeight
            LyricsPlaybackControls(
                controller = controller.takeIf { hasMatchingSession },
                position = position,
                duration = duration,
                pendingSeek = pendingSeek,
                actions = actions,
                isPlaying = playing,
                onSeek = seek,
                onOpenVolume = { openSheet(PlaybackSheet.Volume) },
                onOpenSettings = { openSheet(PlaybackSheet.Settings) },
                progressColor = if (tintProgress) albumAccent else Color.White,
                compact = compactControls,
                secondaryCenterAction = if (landscape) languageAction else null,
                secondaryTopSpacing = if (spaciousLandscapeControls) 14.dp else 0.dp,
            )
        }
    }
    val showFollowButton = lines.isNotEmpty() && !following
    val followButton: @Composable () -> Unit = {
        TextButton(
            text = stringResource(R.string.lyrics_playback_follow),
            onClick = { following = true },
        )
    }
    val lyricModifier = Modifier.fillMaxSize().graphicsLayer {
        alpha = ((expansionProgress() - 0.1f) / 0.65f).coerceIn(0f, 1f)
    }
    Scaffold(
        modifier = if (oledClockMode || (keepScreenOn && playing)) Modifier.keepScreenOn() else Modifier,
        containerColor = if (oledClockMode) Color.Black else MiuixTheme.colorScheme.surface.copy(alpha = 1f),
    ) { insets ->
        val hasOnlineSource by remember(parsed?.apiPath, lyricState) {
            derivedStateOf { isOnlineLyricSource(parsed?.apiPath ?: lyricState.value?.apiPath) }
        }
        val canRematch = hasTrack && !AppPreferences.isOfflineModeEnabled(prefs) && hasOnlineSource
        LyricsPlaybackSettingsSheet(
            show = sheetVisible && sheet == PlaybackSheet.Settings,
            prefs = prefs,
            playbackBackdrop = playbackBackdrop,
            onDismiss = { if (sheet == PlaybackSheet.Settings) sheetVisible = false },
            onDismissFinished = { finishClosingSheet(PlaybackSheet.Settings) },
            onOpenOnlineLyricRematch = if (canRematch) {
                {
                    if (sheetVisible && sheet == PlaybackSheet.Settings) {
                        sheetVisible = false
                        onOpenOnlineLyricRematch()
                    }
                }
            } else {
                null
            },
            onOpenOledClockMode = {
                if (sheetVisible && sheet == PlaybackSheet.Settings) {
                    sheetVisible = false
                    sheet = null
                    onOledClockModeChange(true)
                }
            },
        )
        LyricsPlaybackVolumeSheet(
            show = sheetVisible && sheet == PlaybackSheet.Volume,
            playbackBackdrop = playbackBackdrop,
            onDismiss = { if (sheet == PlaybackSheet.Volume) sheetVisible = false },
            onDismissFinished = { finishClosingSheet(PlaybackSheet.Volume) },
        )
        val selection = lyricSelection
        if (!oledClockMode && selection != null && selectionPhase != LyricSelectionPhase.Preview) {
            CompositionLocalProvider(LocalMiuixBlurBackdrop provides playbackBackdrop) {
                LyricSelectionSheet(
                    show = selectionPhase == LyricSelectionPhase.Open,
                    selection = selection,
                    title = track?.title ?: title,
                    artist = track?.artist.orEmpty(),
                    cover = cover,
                    appearance = coverAppearance,
                    loopRange = selection.loopRange(duration).takeIf { seekController != null },
                    onSelectionChange = { lyricSelection = it },
                    onLoop = { range ->
                        pendingSeek = null
                        loopRange = range
                        following = true
                        selectionPhase = LyricSelectionPhase.Closing
                    },
                    onDismiss = { selectionPhase = LyricSelectionPhase.Closing },
                    onDismissFinished = {
                        if (selectionPhase == LyricSelectionPhase.Closing) lyricSelection = null
                    },
                )
            }
        }
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val statusBarInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues()
        val navigationBarInsets = WindowInsets.navigationBars.asPaddingValues()
        val headerInset = maxOf(insets.calculateTopPadding(), statusBarInsets.calculateTopPadding())
        val footerInset = maxOf(insets.calculateBottomPadding(), navigationBarInsets.calculateBottomPadding())
        val sidePadding = PaddingValues(
            start = insets.calculateStartPadding(layoutDirection) + 20.dp,
            end = insets.calculateEndPadding(layoutDirection) + 20.dp,
        )
        val useBlur = blurLyrics && isRenderEffectSupported()
        Crossfade(
            targetState = oledClockMode,
            animationSpec = tween(320),
            label = "oled clock mode",
        ) { isOledClock ->
            if (isOledClock) {
                val (oledShowTranslation, oledShowRomanization) = resolveOledSecondaryFlags(
                    mode = oledClockConfig.secondaryTextMode,
                    playbackShowTranslation = showTranslation,
                    playbackShowRomanization = showRomanization,
                )
                val oledInterludes = remember(lines) { lines.playbackInterludes() }
                val oledLyricDisplay by remember(
                    hasTrack,
                    lines,
                    oledInterludes,
                    position,
                    clock,
                    duration,
                    currentLineState,
                    lyricState,
                    oledShowTranslation,
                    oledShowRomanization,
                ) {
                    derivedStateOf {
                        val currentPositionMs = resolveEffectiveOledPositionMs(
                            livePositionMs = position.value,
                            clockPositionMs = clock.value?.positionAt(SystemClock.elapsedRealtime()),
                            durationMs = duration,
                        )
                        resolveOledClockLyricDisplay(
                            hasTrack = hasTrack,
                            lines = lines,
                            interludes = oledInterludes,
                            positionMs = currentPositionMs,
                            fallbackCurrentLine = currentLineState.value,
                            fallbackLyric = lyricState.value,
                            showTranslation = oledShowTranslation,
                            showRomanization = oledShowRomanization,
                        )
                    }
                }
                val albumTitle = track?.album?.takeIf { it.isNotBlank() }
                    ?: media.takeIf { it.belongsTo(reportedTrack.value) }
                        ?.getString(MediaMetadata.METADATA_KEY_ALBUM)
                        .orEmpty()
                LyricsPlaybackOledClockScreen(
                    hasTrack = hasTrack,
                    title = track?.title ?: title,
                    artist = track?.artist.orEmpty(),
                    album = albumTitle,
                    lyricDisplay = oledLyricDisplay,
                    isPlaying = playing,
                    actions = actions,
                    controller = controller.takeIf { hasMatchingSession },
                    landscape = landscape,
                    isShortHeight = layoutInfo.isShortHeight,
                    themeColorMode = oledClockConfig.themeColorMode,
                    customThemeColorArgb = oledClockConfig.customColorArgb,
                    analogClock = oledClockConfig.analogClock,
                    dualSecondaryEnabled = oledShowTranslation && oledShowRomanization,
                    onToggleClockStyle = {
                        LyricsPlaybackOledClockPreferences.setAnalogClock(prefs, !oledClockConfig.analogClock)
                    },
                    onToggleOrientation = onToggleOrientation,
                    brightnessScale = oledBrightnessScale,
                    onExit = { onOledClockModeChange(false) },
                    resolveState = resolveState,
                )
            } else if (landscape) {
                val hasSubLyrics = remember(lines, showTranslation, showRomanization) {
                    lines.any { playbackSecondaryText(it.roma, it.translation, showRomanization, showTranslation).isNotEmpty() }
                }
                Box(Modifier.fillMaxSize().then(playbackBackdropModifier)) {
                    LyricsPlaybackBackground(coverAppearance, playing)
                    LandscapeLyricsPlaybackLayout(
                        title = track?.title ?: title,
                        artist = track?.artist.orEmpty(),
                        cover = cover,
                        onBack = onBack,
                        hasSubLyrics = hasSubLyrics,
                        followButton = followButton.takeIf { showFollowButton },
                        onToggleOrientation = onToggleOrientation,
                        controls = controls,
                        lyrics = { listModifier, padding, rowSpacing ->
                            lyricsContent(lyricModifier.then(listModifier), lyricModifier, padding, useBlur, rowSpacing)
                        },
                        modifier = Modifier.fillMaxSize()
                            .padding(top = headerInset + 4.dp, bottom = footerInset + 8.dp),
                    )
                }
            } else {
                var headerHeight by remember { mutableStateOf(0.dp) }
                var footerHeight by remember { mutableStateOf(0.dp) }
                val headerDragOffsetPx = remember { Animatable(0f) }
                val scope = rememberCoroutineScope()
                val dismissThresholdPx = with(density) { 56.dp.toPx() }
                var dismissTriggered by remember { mutableStateOf(false) }

                BoxWithConstraints(
                    Modifier.fillMaxSize()
                        .then(playbackBackdropModifier)
                        .graphicsLayer { translationY = (headerDragOffsetPx.value * 0.35f).coerceAtLeast(0f) },
                ) {
                    val availableForLyrics = (maxHeight - headerHeight - footerHeight).coerceAtLeast(0.dp)
                    val fadeDistance = (availableForLyrics / 5f).coerceAtMost(56.dp)
                    val anchor = headerHeight + availableForLyrics / 3f
                    val trailingSpace = (maxHeight - anchor - 32.dp).coerceAtLeast(0.dp)
                    val visibleBottomFade = (footerHeight - 8.dp).coerceAtLeast(footerInset)
                    val bottomFade = if (autoHideControls) {
                        animateDpAsState(
                            targetValue = if (showControls) visibleBottomFade else footerInset,
                            animationSpec = tween(ControlsVisibilityMillis),
                            label = "lyric bottom fade position",
                        )
                    } else {
                        rememberUpdatedState(visibleBottomFade)
                    }

                    Box(Modifier.fillMaxSize()) {
                        LyricsPlaybackBackground(coverAppearance, playing)
                        val topFade = (headerHeight - 16.dp).coerceAtLeast(headerInset)
                        lyricsContent(
                            lyricModifier.fadeLyricsAroundBars(topFade, bottomFade, fadeDistance).padding(sidePadding),
                            lyricModifier.padding(sidePadding).padding(top = headerHeight, bottom = footerHeight),
                            PaddingValues(top = anchor, bottom = trailingSpace),
                            useBlur,
                            LyricRowSpacing,
                        )
                    }

                    val headerDragModifier = if (!overlayOpen) {
                        Modifier.draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                if (!dismissTriggered) {
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        headerDragOffsetPx.snapTo((headerDragOffsetPx.value + delta).coerceAtLeast(0f))
                                    }
                                }
                            },
                            onDragStopped = { velocity ->
                                if (dismissTriggered) return@draggable
                                if (headerDragOffsetPx.value >= dismissThresholdPx || velocity > 700f) {
                                    dismissTriggered = true
                                    onBack()
                                } else {
                                    scope.launch {
                                        headerDragOffsetPx.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
                                        )
                                    }
                                }
                            },
                        )
                    } else {
                        Modifier
                    }
                    LyricsPlaybackHeader(
                        title = track?.title ?: title,
                        artist = track?.artist.orEmpty(),
                        cover = cover,
                        onBack = {
                            if (!dismissTriggered) {
                                dismissTriggered = true
                                onBack()
                            }
                        },
                        onToggleOrientation = onToggleOrientation,
                        modifier = Modifier.align(Alignment.TopCenter)
                            .onSizeChanged { headerHeight = with(density) { it.height.toDp() } }
                            .then(headerDragModifier)
                            .padding(sidePadding).padding(top = headerInset)
                            .revealPlaybackChrome(expansionProgress),
                    )

                    if (!showControls && !selectionActive) {
                        val revealLabel = stringResource(R.string.lyrics_playback_show_controls)
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(footerInset + 52.dp)
                                .semantics { contentDescription = revealLabel }
                                .clickable(role = Role.Button) { controlsVisible = true },
                        )
                    }
                    AnimatedVisibility(
                        visible = showControls,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        enter = fadeIn(tween(ControlsVisibilityMillis)),
                        exit = fadeOut(tween(ControlsVisibilityMillis)),
                    ) {
                        val interactionModifier = if (autoHideControls) {
                            Modifier.pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    controlsTouched = true
                                    controlsInteraction++
                                    try {
                                        do {
                                            val event = awaitPointerEvent(PointerEventPass.Final)
                                        } while (event.changes.any { it.pressed })
                                    } finally {
                                        controlsTouched = false
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                        Column(
                            Modifier.fillMaxWidth()
                                .onSizeChanged { footerHeight = with(density) { it.height.toDp() } }
                                .padding(sidePadding).padding(bottom = footerInset + 12.dp)
                                .revealPlaybackChrome(expansionProgress)
                                .then(interactionModifier),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                languageAction()
                                if (showFollowButton) followButton()
                            }
                            controls()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberLyricsPlaybackPosition(clock: State<FloatingLyricsClock?>, duration: Long): State<Long?> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latestClock = rememberUpdatedState(clock)
    return produceState<Long?>(null, duration, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { latestClock.value.value }.collectLatest { anchor ->
                if (anchor == null) return@collectLatest
                while (true) {
                    val position = anchor.positionAt(SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    value = if (duration > 0L) position.coerceAtMost(duration) else position
                    if (anchor.speed <= 0f || (duration > 0L && position >= duration)) break
                    withFrameNanos { }
                }
            }
        }
    }
}

private fun Modifier.revealPlaybackChrome(progress: () -> Float): Modifier = graphicsLayer {
    alpha = ((progress() - 0.42f) / 0.58f).coerceIn(0f, 1f)
}

internal fun playbackSecondaryText(
    romanization: String?,
    translation: String?,
    showRomanization: Boolean,
    showTranslation: Boolean,
): List<SecondaryTextResolver.Resolved> = listOfNotNull(
    romanization?.takeIf { showRomanization }?.let { SecondaryTextResolver.Resolved(SecondaryTextMode.ROMANIZATION, it) },
    translation?.takeIf { showTranslation }?.let { SecondaryTextResolver.Resolved(SecondaryTextMode.TRANSLATION, it) },
).filterNot { SecondaryTextResolver.isPlaceholder(it.text) }.distinctBy { it.text }

@Composable
private fun PlaybackLyricFallback(
    hasTrack: Boolean,
    currentLine: LyricLine?,
    sidecarTimings: SidecarTimingIndex,
    lyric: LyricRepository.LyricInfo?,
    resolveState: LyricRepository.LyricResolveState,
    position: State<Long?>,
    lyricColor: Color,
    mainStyle: TextStyle,
    secondaryStyle: TextStyle,
    showTranslation: Boolean,
    showRomanization: Boolean,
    modifier: Modifier = Modifier,
) {
    val line = currentLine?.takeIf { hasTrack && !SecondaryTextResolver.isPlaceholder(it.text) }
    val timing = remember(line, showTranslation, showRomanization) { sidecarTimings.forLine(line) }
    val text = lyric?.takeIf { hasTrack && !SecondaryTextResolver.isPlaceholder(it.lyric) }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        Column {
            when {
                line != null -> PlaybackLyricText(line, current = true, position = position, color = Color.White, style = mainStyle)
                text != null -> Text(text.lyric, style = mainStyle, color = Color.White)
                else -> Text(
                    text = stringResource(
                        when {
                            !hasTrack -> R.string.main_now_playing_subtitle_idle
                            resolveState == LyricRepository.LyricResolveState.NOT_FOUND -> R.string.main_lyrics_not_found
                            resolveState == LyricRepository.LyricResolveState.FOUND -> R.string.main_no_lyrics
                            else -> R.string.main_waiting_for_lyrics
                        }
                    ),
                    style = MiuixTheme.textStyles.body1,
                    color = lyricColor,
                )
            }
            playbackSecondaryText(
                if (line != null) line.roma else text?.roma,
                if (line != null) line.translation else text?.translation,
                showRomanization,
                showTranslation,
            ).forEach { secondary ->
                PlaybackSidecarText(
                    text = secondary.text,
                    timing = timing?.forSecondary(secondary.mode, secondary.text),
                    current = true,
                    position = position,
                    style = secondaryStyle,
                    color = lyricColor.copy(alpha = PlaybackFocusedSecondaryAlpha),
                )
            }
        }
    }
}

@Composable
private fun LandscapeLyricsPlaybackLayout(
    title: String,
    artist: String,
    cover: Bitmap?,
    onBack: () -> Unit,
    hasSubLyrics: Boolean,
    followButton: (@Composable () -> Unit)?,
    controls: @Composable () -> Unit,
    lyrics: @Composable (Modifier, PaddingValues, Dp) -> Unit,
    modifier: Modifier = Modifier,
    onToggleOrientation: (() -> Unit)? = null,
) {
    val expansionProgress = LocalPageExpansionProgress.current
    val direction = LocalLayoutDirection.current
    val horizontalInsets = WindowInsets.displayCutout.union(WindowInsets.navigationBars).asPaddingValues()
    Row(modifier) {
        LandscapePlaybackPanel(
            title, artist, cover, onBack, controls,
            cutoutStart = horizontalInsets.calculateStartPadding(direction),
            modifier = Modifier.weight(0.44f).fillMaxHeight().revealPlaybackChrome(expansionProgress),
        )
        BoxWithConstraints(
            Modifier.weight(0.56f).fillMaxHeight()
                .padding(start = 24.dp, end = 20.dp + horizontalInsets.calculateEndPadding(direction)),
        ) {
            val anchor = maxHeight * LandscapeLyricFocusFraction
            val trailingSpace = maxHeight - anchor
            val topFade = (maxHeight * 0.09f).coerceAtMost(28.dp)
            val bottomFade = (maxHeight * 0.11f).coerceAtMost(32.dp)
            val spaceFraction = ((maxHeight - 260.dp) / 160.dp).coerceIn(0f, 1f)
            // Lyrics already have 12 dp of vertical row padding.
            val rowSpacing = if (hasSubLyrics) lerp(6f, 8f, spaceFraction).dp else lerp(16f, 20f, spaceFraction).dp
            val constrainLyricsWidth = maxWidth > 600.dp
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .then(if (constrainLyricsWidth) Modifier.widthIn(max = 600.dp) else Modifier),
                ) {
                    lyrics(
                        Modifier.fadeLyricsAroundBars(0.dp, rememberUpdatedState(0.dp), topFade, bottomFade),
                        PaddingValues(top = anchor, bottom = trailingSpace),
                        rowSpacing,
                    )
                }
            }
            if (followButton != null || onToggleOrientation != null) {
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).revealPlaybackChrome(expansionProgress),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    followButton?.invoke()
                    if (onToggleOrientation != null) {
                        PlaybackOrientationButton(onClick = onToggleOrientation)
                    }
                }
            }
        }
    }
}

internal data class LandscapePlaybackPanelHorizontalMetrics(
    val backStart: Int,
    val coverSize: Int,
    val coverStart: Int,
    val trackWidth: Int,
    val trackStart: Int,
    val controlsWidth: Int,
    val controlsStart: Int,
)

internal fun calculateLandscapePlaybackPanelHorizontalMetrics(
    panelWidth: Int,
    safeStartInset: Int,
    edgeMargin: Int,
    backEdgeMargin: Int,
    coverLimit: Int,
    coverHeightAvailable: Int,
    minControlsWidth: Int,
    maxControlsWidth: Int,
): LandscapePlaybackPanelHorizontalMetrics {
    val width = panelWidth.coerceAtLeast(0)
    val safeStart = safeStartInset.coerceIn(0, width)
    val minContentStart = (safeStart + edgeMargin).coerceAtMost(width)
    val maxContentEnd = (width - edgeMargin).coerceAtLeast(minContentStart)
    val availableContentWidth = (maxContentEnd - minContentStart).coerceAtLeast(0)
    val backStart = (safeStart + backEdgeMargin).coerceAtMost(width)
    val coverSize = minOf(coverLimit, coverHeightAvailable, availableContentWidth).coerceAtLeast(0)
    val controlsWidth = minOf(
        maxOf(coverSize, minControlsWidth),
        (width * 0.85f).toInt(),
        availableContentWidth,
        maxControlsWidth,
    ).coerceAtLeast(0)
    val centeredStart = (width - controlsWidth) / 2
    val maxControlsStart = (maxContentEnd - controlsWidth).coerceAtLeast(minContentStart)
    val controlsStart = centeredStart.coerceIn(minContentStart, maxControlsStart)
    val coverStart = controlsStart + (controlsWidth - coverSize) / 2
    return LandscapePlaybackPanelHorizontalMetrics(
        backStart = backStart,
        coverSize = coverSize,
        coverStart = coverStart,
        trackWidth = controlsWidth,
        trackStart = controlsStart,
        controlsWidth = controlsWidth,
        controlsStart = controlsStart,
    )
}

@Composable
private fun LandscapePlaybackPanel(
    title: String,
    artist: String,
    cover: Bitmap?,
    onBack: () -> Unit,
    controls: @Composable () -> Unit,
    cutoutStart: Dp,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val coverLimit = minOf(maxWidth * 0.68f, maxHeight * 0.46f, 320.dp)
        Layout(
            modifier = Modifier.fillMaxSize(),
            contents = listOf(
                {
                    IconButton(onClick = onBack) {
                        MiuixBackIcon(contentDescription = stringResource(R.string.online_lyric_debug_back))
                    }
                },
                { LyricsPlaybackCover(cover, Modifier, cornerRadius = 16.dp) },
                { LyricsPlaybackTrackInfo(title, artist, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fadingEdge = true) },
                controls,
            ),
        ) { (back, artwork, metadata, transport), constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val safeStart = cutoutStart.roundToPx().coerceIn(0, width)
            val edgeMargin = 16.dp.roundToPx()
            val backEdgeMargin = 20.dp.roundToPx()
            val minContentStart = (safeStart + edgeMargin).coerceAtMost(width)
            val maxContentEnd = (width - edgeMargin).coerceAtLeast(minContentStart)
            val availableContentWidth = (maxContentEnd - minContentStart).coerceAtLeast(0)
            val backStart = (safeStart + backEdgeMargin).coerceAtMost(width)
            val toolbarConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val backPlaceable = back.single().measure(
                toolbarConstraints.copy(maxWidth = (width - backStart).coerceAtLeast(0)),
            )
            val toolbarHeight = backPlaceable.height
            val groupHeightLimit = (height - toolbarHeight).coerceAtLeast(0)
            val controls = transport.single()
            val controlsHeight = controls.maxIntrinsicHeight(availableContentWidth).coerceAtMost(groupHeightLimit)
            val metadataHeightLimit = (groupHeightLimit - controlsHeight).coerceAtLeast(0)
            val track = metadata.single()
            val trackHeight = track.maxIntrinsicHeight(availableContentWidth).coerceAtMost(metadataHeightLimit)
            val available = (metadataHeightLimit - trackHeight).coerceAtLeast(0)
            val gap = minOf(16.dp.roundToPx(), available / 4)
            val metrics = calculateLandscapePlaybackPanelHorizontalMetrics(
                panelWidth = width,
                safeStartInset = safeStart,
                edgeMargin = edgeMargin,
                backEdgeMargin = backEdgeMargin,
                coverLimit = coverLimit.roundToPx(),
                coverHeightAvailable = (available - 2 * gap).coerceAtLeast(0),
                minControlsWidth = 250.dp.roundToPx(),
                maxControlsWidth = 400.dp.roundToPx(),
            )
            val coverPlaceable = artwork.single().measure(Constraints.fixed(metrics.coverSize, metrics.coverSize))
            val trackPlaceable = track.measure(
                Constraints.fixedWidth(metrics.trackWidth).copy(maxHeight = trackHeight),
            )
            val controlsPlaceable = controls.measure(
                Constraints.fixedWidth(metrics.controlsWidth).copy(
                    maxHeight = (groupHeightLimit - metrics.coverSize - 2 * gap - trackPlaceable.height)
                        .coerceAtLeast(0),
                ),
            )
            val groupHeight = metrics.coverSize + 2 * gap + trackPlaceable.height + controlsPlaceable.height
            layout(width, height) {
                backPlaceable.placeRelative(metrics.backStart, (toolbarHeight - backPlaceable.height) / 2)
                val groupTop = toolbarHeight + (groupHeightLimit - groupHeight) / 2
                coverPlaceable.placeRelative(metrics.coverStart, groupTop)
                val trackTop = groupTop + metrics.coverSize + gap
                trackPlaceable.placeRelative(metrics.trackStart, trackTop)
                controlsPlaceable.placeRelative(
                    metrics.controlsStart,
                    trackTop + trackPlaceable.height + gap,
                )
            }
        }
    }
}

@Composable
private fun PlaybackOrientationButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        minWidth = 40.dp,
        minHeight = 40.dp,
    ) {
        Icon(
            painter = rememberSymbolPainter(
                symbol = MiuixIcons.Symbol.RotateLeft,
                weight = SymbolWeights.Medium,
                defaultSize = 20.dp,
            ),
            contentDescription = stringResource(R.string.lyrics_playback_toggle_orientation),
            tint = Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun LyricsPlaybackHeader(
    title: String,
    artist: String,
    cover: Bitmap?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleOrientation: (() -> Unit)? = null,
) {
    val backLabel = stringResource(R.string.online_lyric_debug_back)
    Column(
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .semantics { contentDescription = backLabel }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClickLabel = backLabel,
                    onClick = onBack,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.36f)),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LyricsPlaybackCover(cover, Modifier.size(52.dp), cornerRadius = 12.dp)
            LyricsPlaybackTrackInfo(title, artist, Modifier.weight(1f), fadingEdge = true)
            if (onToggleOrientation != null) {
                PlaybackOrientationButton(onClick = onToggleOrientation)
            }
        }
    }
}

@Composable
private fun LyricsPlaybackCover(
    cover: Bitmap?,
    modifier: Modifier,
    cornerRadius: Dp,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = modifier.clip(RoundedCornerShape(cornerRadius)).background(colors.surface),
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            Image(
                bitmap = cover.asImageBitmap(),
                contentDescription = stringResource(R.string.main_album_art_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(painterResource(R.drawable.ic_music_note), contentDescription = null, tint = colors.onSurface)
        }
    }
}

@Composable
private fun LyricsPlaybackTrackInfo(
    title: String,
    artist: String,
    modifier: Modifier,
    textAlign: TextAlign = TextAlign.Start,
    fadingEdge: Boolean = false,
) {
    val color = MiuixTheme.colorScheme.onSurface
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (fadingEdge) {
            FadingEdgeSingleLineText(
                text = title,
                color = color,
                style = MiuixTheme.textStyles.title4,
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth(),
            )
            if (artist.isNotBlank()) {
                FadingEdgeSingleLineText(
                    text = artist,
                    color = color.copy(alpha = 0.72f),
                    style = MiuixTheme.textStyles.body2,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Text(
                title, Modifier.fillMaxWidth(), color = color, style = MiuixTheme.textStyles.title4,
                textAlign = textAlign, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (artist.isNotBlank()) {
                Text(
                    artist, Modifier.fillMaxWidth(), color = color, style = MiuixTheme.textStyles.body2,
                    textAlign = textAlign, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LyricsPlaybackList(
    lines: List<LyricLine>,
    sidecarTimings: SidecarTimingIndex,
    writersText: String?,
    duetAlignment: Boolean,
    showTranslation: Boolean,
    showRomanization: Boolean,
    color: Color,
    mainStyle: TextStyle,
    secondaryStyle: TextStyle,
    position: State<Long?>,
    following: Boolean,
    autoFollow: Boolean,
    suspendScroll: Boolean,
    previewIndex: Int?,
    blurEnabled: Boolean,
    landscape: Boolean,
    onFollowingChange: (Boolean) -> Unit,
    onSeek: ((Long) -> Unit)?,
    onSelect: (Int) -> Unit,
    contentPadding: PaddingValues,
    rowSpacing: Dp,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var manualBlurSuppressed by remember { mutableStateOf(false) }
    val latestAutoFollow = rememberUpdatedState(autoFollow)
    val updateFollowing by rememberUpdatedState(onFollowingChange)
    LaunchedEffect(following) {
        if (following) {
            manualBlurSuppressed = false
        } else {
            manualBlurSuppressed = true
            snapshotFlow { listState.isScrollInProgress }.collectLatest { scrolling ->
                if (scrolling) {
                    manualBlurSuppressed = true
                } else {
                    delay(AutoFollowDelayMillis)
                    manualBlurSuppressed = false
                    if (latestAutoFollow.value) {
                        updateFollowing(true)
                    }
                }
            }
        }
    }
    LaunchedEffect(autoFollow, following, manualBlurSuppressed) {
        if (autoFollow && !following && !manualBlurSuppressed) {
            snapshotFlow { listState.isScrollInProgress }.collectLatest { scrolling ->
                if (!scrolling) {
                    delay(AutoFollowDelayMillis)
                    updateFollowing(true)
                }
            }
        }
    }
    val blurStrength = animateFloatAsState(
        targetValue = if (blurEnabled && !manualBlurSuppressed) 1f else 0f,
        animationSpec = tween(250),
        label = "lyric blur strength",
    )
    val density = LocalDensity.current
    val spacing = with(density) { rowSpacing.roundToPx() }
    val linePadding = with(density) { LyricVerticalPadding.roundToPx() }
    val textMeasurer = rememberTextMeasurer()
    val interludeHeight = textMeasurer.measure("•••", style = mainStyle, maxLines = 1).size.height
    val interludes = remember(lines) { lines.playbackInterludes() }
    val sharedTranslations = remember(lines) { lines.mapNotNull { it.sharedTranslation }.distinct() }
    val activeSharedTranslation by remember(position, sharedTranslations, showTranslation) {
        derivedStateOf {
            val now = position.value
            if (!showTranslation || now == null) null else sharedTranslations.firstOrNull {
                now >= it.startTime && now < it.endTime
            }
        }
    }
    val target by remember(lines, position) {
        derivedStateOf {
            val playbackMs = position.value
            val current = playbackMs?.let(lines::currentPlaybackLine) ?: -1
            val interlude = playbackMs?.let { interludes.activeInterlude(current, it) }
            if (interlude != null && playbackMs >= interlude.exitStartTime) {
                PlaybackFocus(interlude.beforeLineIndex, null)
            } else {
                PlaybackFocus(current, interlude)
            }
        }
    }
    val frame = remember(lines) { mutableStateOf(PlaybackLyricFrame(target.highlightedLine)) }
    val programmaticScroll = remember(lines) { mutableFloatStateOf(0f) }
    val scrollVelocityPx = remember(lines) { mutableFloatStateOf(0f) }
    var wave by remember(lines) { mutableStateOf(PlaybackScrollWave()) }
    LaunchedEffect(following) {
        if (!following) {
            scrollVelocityPx.floatValue = 0f
            if (wave.mode == PlaybackWaveMode.Wave) {
                wave = PlaybackScrollWave(
                    id = wave.id + 1,
                    mode = PlaybackWaveMode.Settle,
                    targetScroll = programmaticScroll.floatValue,
                )
            }
        }
    }
    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) updateFollowing(false)
                return Offset.Zero
            }
        }
    }
    val expectedItemCount = lines.size + if (writersText != null) 1 else 0
    LaunchedEffect(
        target, lines, writersText, duetAlignment, following, suspendScroll, contentPadding, mainStyle, secondaryStyle,
        interludeHeight, showTranslation, showRomanization, spacing, landscape, linePadding,
    ) {
        if (suspendScroll) return@LaunchedEffect
        val layout = snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount == expectedItemCount }
        val targetIndex = target.lineIndex.coerceAtLeast(0)
        val from = frame.value
        val targetGap = target.interlude
        val previousGap = from.interlude
        val lineFocusOffset = if (landscape && following && targetGap == null) {
            val textWidth = (layout.viewportSize.width / LyricRowScaleLimit).roundToInt()
            val textHeight = textMeasurer.measure(
                lines[targetIndex].text,
                style = mainStyle,
                constraints = Constraints(maxWidth = textWidth),
            ).size.height
            mainLyricCenter(textHeight, linePadding, activation = 1f).roundToInt()
        } else {
            0
        }
        when {
            targetGap != null -> {
                scrollVelocityPx.floatValue = 0f
                if (wave.mode == PlaybackWaveMode.Wave) {
                    wave = PlaybackScrollWave(
                        id = wave.id + 1,
                        mode = PlaybackWaveMode.Settle,
                        targetScroll = programmaticScroll.floatValue,
                    )
                }
                val intro = targetGap.beforeLineIndex == 0
                val continuing = previousGap == targetGap
                if (!continuing && previousGap != null) {
                    frame.value = PlaybackLyricFrame(target.highlightedLine)
                }
                val item = layout.visibleItemsInfo.firstOrNull { it.index == targetIndex }
                val anchorItem = if (following && (item == null || !continuing && previousGap != null)) {
                    listState.scrollToItem(targetIndex)
                    listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
                } else {
                    item
                }
                val startOffset = -(anchorItem?.offset ?: 0).toFloat()
                val startHeight = if (continuing) from.gapHeight else 0f
                val height = interludeHeight.toFloat()
                val rowHeight = if (intro) 0f else anchorItem?.let { it.size - startHeight } ?: height
                val targetOffset = rowHeight + if (landscape) height / 2f else 0f
                if (continuing && startHeight == height && from.dotAlpha == 1f && from.dotScale == 1f) {
                    if (following) listState.scrollToItem(targetIndex, targetOffset.roundToInt())
                    return@LaunchedEffect
                }
                val interrupted = if (continuing) null else from.asInterruptedStart()
                animate(0f, 1f, animationSpec = LyricInterludeSpringSpec) { rawProgress, _ ->
                    val progress = rawProgress.coerceIn(0f, 1f)
                    val gapHeight = lerp(startHeight, height, progress)
                    val enterDots = if (continuing) progress else ((progress - 0.35f) / 0.65f).coerceAtLeast(0f)
                    frame.value = PlaybackLyricFrame(
                        focusedLine = -1,
                        previousLine = from.focusedLine,
                        progress = progress,
                        interlude = targetGap,
                        gapHeight = gapHeight,
                        dotAlpha = lerp(if (continuing) from.dotAlpha else 0f, 1f, enterDots),
                        dotScale = lerp(if (continuing) from.dotScale else 0.75f, 1f, enterDots),
                        interruptedFrom = interrupted.takeIf { progress < 1f },
                    )
                    if (following) {
                        // Move past the outgoing row as the single-line slot opens.
                        val offset = lerp(startOffset, targetOffset, progress)
                        listState.requestScrollToItem(targetIndex, offset.roundToInt())
                    }
                }
            }
            previousGap != null && previousGap.beforeLineIndex == target.lineIndex -> {
                scrollVelocityPx.floatValue = 0f
                if (wave.mode == PlaybackWaveMode.Wave) {
                    wave = PlaybackScrollWave(
                        id = wave.id + 1,
                        mode = PlaybackWaveMode.Settle,
                        targetScroll = programmaticScroll.floatValue,
                    )
                }
                val intro = targetIndex == 0
                val anchorIndex = if (intro) 0 else targetIndex - 1
                val anchorItem = layout.visibleItemsInfo.firstOrNull { it.index == anchorIndex }
                val startHeight = from.gapHeight
                val endOffset = lineFocusOffset + if (intro) 0f else {
                    (anchorItem?.let { it.size - startHeight } ?: startHeight) + spacing
                }
                val startOffset = anchorItem?.let { -it.offset.toFloat() } ?: endOffset
                val startProgress = if (from.focusedLine == target.highlightedLine && from.progress < 1f) {
                    from.progress
                } else {
                    0f
                }
                snapshotFlow { position.value ?: previousGap.endTime }.first { playbackMs ->
                    val progress = LyricInterludeExitEasing.transform(previousGap.exitProgress(playbackMs))
                    val remainingProgress = ((progress - startProgress) / (1f - startProgress)).coerceIn(0f, 1f)
                    frame.value = PlaybackLyricFrame(
                        focusedLine = target.highlightedLine,
                        previousLine = -1,
                        progress = progress,
                        interlude = previousGap.takeIf { progress < 1f },
                        gapHeight = startHeight * (1f - remainingProgress),
                        dotAlpha = from.dotAlpha,
                        dotScale = from.dotScale,
                    )
                    if (following) {
                        if (progress == 1f) {
                            listState.requestScrollToItem(targetIndex, lineFocusOffset)
                        } else {
                            listState.requestScrollToItem(
                                anchorIndex,
                                lerp(startOffset, endOffset, remainingProgress).roundToInt(),
                            )
                        }
                    }
                    progress == 1f
                }
            }
            else -> {
                val item = layout.visibleItemsInfo.firstOrNull { it.index == targetIndex }
                val distance = (item?.offset ?: 0) + lineFocusOffset
                val jumpToTarget = item == null || (from.focusedLine < 0 && targetIndex > 0 && previousGap == null)
                when {
                    previousGap != null || following && jumpToTarget -> {
                        scrollVelocityPx.floatValue = 0f
                        wave = PlaybackScrollWave(
                            id = wave.id + 1,
                            mode = PlaybackWaveMode.Snap,
                            targetScroll = programmaticScroll.floatValue,
                        )
                        frame.value = PlaybackLyricFrame(target.highlightedLine)
                        if (following) listState.scrollToItem(targetIndex, lineFocusOffset)
                    }
                    following && distance != 0 -> {
                        val interrupted = from.asInterruptedStart()
                        val startScroll = programmaticScroll.floatValue
                        val targetScroll = startScroll + distance
                        val initialProgressVelocity = (scrollVelocityPx.floatValue / distance).coerceIn(-4f, 4f)
                        wave = PlaybackScrollWave(
                            id = wave.id + 1,
                            mode = PlaybackWaveMode.Wave,
                            targetScroll = targetScroll,
                            pivotLine = from.focusedLine.takeIf { it >= 0 } ?: targetIndex,
                            scrollDownwardInList = distance >= 0,
                            startTimeNanos = System.nanoTime(),
                        )
                        var completed = false
                        try {
                            listState.scroll {
                                var scrolled = 0f
                                animate(
                                    initialValue = 0f,
                                    targetValue = 1f,
                                    initialVelocity = initialProgressVelocity,
                                    animationSpec = LyricScrollSpringSpec,
                                ) { rawProgress, velocity ->
                                    val consumed = scrollBy(distance * rawProgress - scrolled)
                                    scrolled += consumed
                                    programmaticScroll.floatValue += consumed
                                    scrollVelocityPx.floatValue = velocity * distance
                                    val clamped = rawProgress.coerceIn(0f, 1f)
                                    frame.value = PlaybackLyricFrame(
                                        focusedLine = target.highlightedLine,
                                        previousLine = from.focusedLine,
                                        progress = clamped,
                                        scaleProgress = rawProgress.coerceIn(-0.02f, 1.02f),
                                        interruptedFrom = interrupted.takeIf { clamped < 1f },
                                    )
                                }
                            }
                            completed = true
                        } finally {
                            if (completed) {
                                scrollVelocityPx.floatValue = 0f
                                if (abs(programmaticScroll.floatValue - targetScroll) > 0.5f) {
                                    wave = PlaybackScrollWave(
                                        id = wave.id + 1,
                                        mode = PlaybackWaveMode.Settle,
                                        targetScroll = programmaticScroll.floatValue,
                                    )
                                }
                            }
                        }
                    }
                    target.highlightedLine != from.focusedLine || from.progress < 1f -> {
                        val interrupted = from.asInterruptedStart()
                        animate(0f, 1f, animationSpec = LyricScrollSpringSpec) { rawProgress, _ ->
                            val clamped = rawProgress.coerceIn(0f, 1f)
                            frame.value = PlaybackLyricFrame(
                                focusedLine = target.highlightedLine,
                                previousLine = from.focusedLine,
                                progress = clamped,
                                scaleProgress = rawProgress.coerceIn(-0.02f, 1.02f),
                                interruptedFrom = interrupted.takeIf { clamped < 1f },
                            )
                        }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.clipToBounds().nestedScroll(scrollConnection),
        state = listState,
        userScrollEnabled = !suspendScroll,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(rowSpacing),
    ) {
        items(count = lines.size, key = { it }) { index ->
            val line = lines[index]
            val isRightAligned = duetAlignment && line.alignment == LyricAlignment.RIGHT
            val shared = line.sharedTranslation?.takeIf { showTranslation }
            val hostedTranslation = shared?.takeIf { it.lastMemberStart == line.startTime }
            val sharedTiming = remember(sidecarTimings, hostedTranslation) {
                hostedTranslation?.let(sidecarTimings::forSharedTranslation)
            }
            val secondary = remember(line, showTranslation, showRomanization) {
                playbackSecondaryText(line.roma, line.translation, showRomanization, showTranslation && shared == null)
            }
            val timing = remember(sidecarTimings, line) { sidecarTimings.forLine(line) }
            Column {
                if (index == 0 && interludes.containsKey(0)) {
                    PlaybackInterludeSpace(
                        beforeIndex = 0,
                        lineHeight = interludeHeight,
                        frame = frame,
                        position = position,
                        color = color,
                        alignEnd = isRightAligned,
                    )
                }
                PlaybackLyricRow(
                    line = line,
                    secondary = secondary,
                    sidecarTimings = timing,
                    sharedTranslation = hostedTranslation,
                    sharedTiming = sharedTiming,
                    sharedActive = hostedTranslation != null && hostedTranslation == activeSharedTranslation,
                    index = index,
                    isRightAligned = isRightAligned,
                    frame = frame,
                    programmaticScroll = programmaticScroll,
                    wave = wave,
                    following = following,
                    selectionPreview = index == previewIndex,
                    blurStrength = blurStrength,
                    listState = listState,
                    landscape = landscape,
                    color = color,
                    mainStyle = mainStyle,
                    secondaryStyle = secondaryStyle,
                    position = position,
                    onSeek = onSeek,
                    onSelect = { onSelect(index) },
                )
                if (interludes.containsKey(index + 1)) {
                    val nextRightAligned = duetAlignment &&
                        lines.getOrNull(index + 1)?.alignment == LyricAlignment.RIGHT
                    PlaybackInterludeSpace(
                        beforeIndex = index + 1,
                        lineHeight = interludeHeight,
                        frame = frame,
                        position = position,
                        color = color,
                        alignEnd = nextRightAligned,
                    )
                }
            }
        }
        if (writersText != null) {
            item(key = "lyrics_writers_footer") {
                PlaybackWritersFooter(
                    text = writersText,
                    index = lines.size,
                    frame = frame,
                    programmaticScroll = programmaticScroll,
                    wave = wave,
                    following = following,
                    blurStrength = blurStrength,
                    listState = listState,
                    landscape = landscape,
                    color = color,
                )
            }
        }
    }
}

private data class PlaybackFocus(val lineIndex: Int, val interlude: PlaybackInterlude?) {
    val highlightedLine: Int get() = if (interlude == null) lineIndex else -1
}

@Composable
private fun PlaybackInterludeSpace(
    beforeIndex: Int,
    lineHeight: Int,
    frame: State<PlaybackLyricFrame>,
    position: State<Long?>,
    color: Color,
    alignEnd: Boolean = false,
) {
    val interlude = remember(beforeIndex, frame) {
        derivedStateOf { frame.value.interlude?.takeIf { it.beforeLineIndex == beforeIndex } }
    }.value ?: return
    val description = stringResource(R.string.lyrics_playback_interlude)
    val lineHeightDp = with(LocalDensity.current) { lineHeight.toDp() }
    Box(
        contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = lineHeight, maxHeight = lineHeight))
                val height = constraints.constrainHeight(frame.value.gapHeight.roundToInt())
                layout(placeable.width, height) { placeable.placeRelative(0, 0) }
            },
    ) {
        Canvas(
            modifier = Modifier
                .width(InterludeDotWidth)
                .height(lineHeightDp)
                .semantics { contentDescription = description },
        ) {
            val motion = frame.value
            val playbackMs = position.value ?: interlude.startTime
            val elapsed = (playbackMs - interlude.startTime).coerceAtLeast(0L)
            val cycle = (elapsed % InterludeBreathPeriodMillis).toFloat() / InterludeBreathPeriodMillis
            val charge = FastOutSlowInEasing.transform(interlude.chargeProgress(playbackMs))
            val exit = if (motion.focusedLine == interlude.beforeLineIndex) motion.progress else 0f
            val groupScale = lerp(1f, 1.08f, charge) * (1f - exit) * motion.dotScale
            val baseRadius = InterludeDotDiameter.toPx() / 2f
            val pitch = (InterludeDotDiameter + InterludeDotSpacing).toPx()
            repeat(3) { index ->
                val phase = cycle + 0.22f - index * 0.14f
                val breath = (1f - cos(phase * 2.0 * Math.PI).toFloat()) / 2f
                val light = interlude.dotProgress(index, playbackMs)
                val breathScale = 1f + 0.04f * breath * light * (1f - charge)
                val dotScale = lerp(0.85f, 1f, light) * breathScale * groupScale
                val centerX = (baseRadius + index * pitch) * groupScale
                drawCircle(
                    color = color.copy(alpha = motion.dotAlpha * (1f - exit) * lerp(0.28f, 0.95f, light)),
                    radius = baseRadius * dotScale,
                    center = Offset(centerX, size.height / 2f),
                )
            }
        }
    }
}

@Composable
private fun rememberRowWaveTranslationY(
    index: Int,
    programmaticScroll: State<Float>,
    wave: PlaybackScrollWave,
): State<Float> {
    val trackedScroll = remember(programmaticScroll) { Animatable(programmaticScroll.value) }
    var effectiveTarget by remember(trackedScroll) { mutableFloatStateOf(trackedScroll.value) }
    var animationMode by remember { mutableStateOf(PlaybackWaveMode.Idle) }
    var targetVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(wave.id) {
        when (wave.mode) {
            PlaybackWaveMode.Idle -> Unit
            PlaybackWaveMode.Snap -> {
                animationMode = PlaybackWaveMode.Snap
                effectiveTarget = programmaticScroll.value
                targetVersion++
            }
            PlaybackWaveMode.Settle -> {
                animationMode = PlaybackWaveMode.Settle
                effectiveTarget = wave.targetScroll
                targetVersion++
            }
            PlaybackWaveMode.Wave -> {
                val delayMs = playbackWaveDelayMillis(index, wave.pivotLine, wave.scrollDownwardInList)
                val elapsedMs = if (wave.startTimeNanos > 0L) {
                    ((System.nanoTime() - wave.startTimeNanos) / 1_000_000L).coerceAtLeast(0L)
                } else {
                    0L
                }
                val remainingDelay = (delayMs - elapsedMs).coerceAtLeast(0L)
                if (remainingDelay > 0L) delay(remainingDelay)
                animationMode = PlaybackWaveMode.Wave
                effectiveTarget = wave.targetScroll
                targetVersion++
            }
        }
    }

    LaunchedEffect(targetVersion) {
        when (animationMode) {
            PlaybackWaveMode.Idle -> Unit
            PlaybackWaveMode.Snap -> trackedScroll.snapTo(effectiveTarget)
            PlaybackWaveMode.Settle -> {
                if (abs(trackedScroll.value - effectiveTarget) > 0.25f || trackedScroll.isRunning) {
                    trackedScroll.animateTo(effectiveTarget, animationSpec = LyricWaveSettleSpringSpec)
                } else {
                    trackedScroll.snapTo(effectiveTarget)
                }
            }
            PlaybackWaveMode.Wave -> {
                if (abs(trackedScroll.value - effectiveTarget) > 0.25f || trackedScroll.isRunning) {
                    trackedScroll.animateTo(effectiveTarget, animationSpec = LyricWaveSpringSpec)
                } else {
                    trackedScroll.snapTo(effectiveTarget)
                }
            }
        }
    }

    return remember(programmaticScroll, trackedScroll) {
        derivedStateOf { programmaticScroll.value - trackedScroll.value }
    }
}

@Composable
private fun PlaybackLyricRow(
    line: LyricLine,
    secondary: List<SecondaryTextResolver.Resolved>,
    sidecarTimings: LineSidecarTimings?,
    sharedTranslation: SharedTranslation?,
    sharedTiming: TimedSidecarText?,
    sharedActive: Boolean,
    index: Int,
    isRightAligned: Boolean,
    frame: State<PlaybackLyricFrame>,
    programmaticScroll: State<Float>,
    wave: PlaybackScrollWave,
    following: Boolean,
    selectionPreview: Boolean,
    blurStrength: State<Float>,
    listState: LazyListState,
    landscape: Boolean,
    color: Color,
    mainStyle: TextStyle,
    secondaryStyle: TextStyle,
    position: State<Long?>,
    onSeek: ((Long) -> Unit)?,
    onSelect: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val waveTranslationY = rememberRowWaveTranslationY(index, programmaticScroll, wave)
    val blurCache = remember { CachedBlurEffect() }
    val rowMainStyle = remember(mainStyle, isRightAligned) {
        if (isRightAligned) mainStyle.copy(textAlign = TextAlign.End) else mainStyle
    }
    val rowSecondaryStyle = remember(secondaryStyle, isRightAligned) {
        if (isRightAligned) secondaryStyle.copy(textAlign = TextAlign.End) else secondaryStyle
    }
    val selectionScale = remember { Animatable(1f) }
    LaunchedEffect(selectionPreview) {
        if (selectionPreview) {
            selectionScale.animateTo(1f, keyframes {
                durationMillis = LyricSelectionPreviewMillis
                1.03f at 62 using FastOutSlowInEasing
                0.998f at 139
            })
        } else {
            selectionScale.snapTo(1f)
        }
    }
    val sweeping by remember(frame, index) {
        derivedStateOf { frame.value.activation(index) > 0f }
    }
    val activeSidecarTimings = if (sweeping) remember(line, secondary) { sidecarTimings } else null
    val mainTextHeight = remember { mutableIntStateOf(0) }
    val linePadding = with(LocalDensity.current) { LyricVerticalPadding.roundToPx() }
    val depth = remember(frame, index, listState, landscape, linePadding, waveTranslationY) {
        derivedStateOf {
            val motion = frame.value
            val layout = if (landscape) listState.layoutInfo else null
            val item = layout?.visibleItemsInfo?.firstOrNull { it.index == index }
            val distance = if (layout != null && item != null && mainTextHeight.intValue > 0) {
                val introHeight = if (index == 0 && motion.interlude?.beforeLineIndex == 0) motion.gapHeight else 0f
                val center = item.offset + waveTranslationY.value + introHeight +
                    mainLyricCenter(mainTextHeight.intValue, linePadding, motion.activation(index))
                landscapeLyricDistance(center, layout.viewportStartOffset, layout.viewportEndOffset)
            } else {
                motion.distance(index)
            }
            playbackLyricDepth(distance, landscape)
        }
    }
    val rowBlur = {
        val strength = blurStrength.value
        if (strength > 0f && isRowVisibleInViewport(listState, index, waveTranslationY.value)) {
            depth.value.mainBlur * strength
        } else {
            0f
        }
    }
    val rowAlignment = if (isRightAligned) Alignment.End else Alignment.Start
    BoxWithConstraints(
        contentAlignment = if (isRightAligned) Alignment.TopEnd else Alignment.TopStart,
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer {
                translationY = waveTranslationY.value
                scaleX = selectionScale.value
                scaleY = selectionScale.value
            }
            .background(
                if (selectionPreview) MiuixTheme.colorScheme.onSurface.copy(alpha = 0.16f) else Color.Transparent,
                RoundedCornerShape(16.dp),
            )
            .combinedClickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = { onSeek?.invoke(line.startTime) },
                onLongClickLabel = stringResource(R.string.lyrics_share_select),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSelect()
                },
            )
            .padding(vertical = LyricVerticalPadding),
    ) {
        Column(
            modifier = Modifier.width(maxWidth / LyricRowScaleLimit)
                .layout { measurable, constraints ->
                    val child = measurable.measure(constraints)
                    val height = constraints.constrainHeight((child.height * LyricRowScaleLimit).roundToInt())
                    val top = ((height - child.height) / 2f).roundToInt().coerceAtLeast(0)
                    layout(child.width, height) { child.placeRelative(0, top) }
                }
                .graphicsLayer {
                    val motion = frame.value
                    val scale = lerp(1f, CurrentLineScale, motion.scaleActivation(index))
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(if (isRightAligned) 1f else 0f, 0.5f)
                    renderEffect = if (sharedTranslation == null) blurCache.resolve(rowBlur().dp.toPx()) else null
                },
            horizontalAlignment = rowAlignment,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val lineContent: @Composable () -> Unit = {
                val mainModifier = Modifier.graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    val activation = frame.value.activation(index)
                    alpha = playbackLyricMainAlpha(depth.value.mainAlpha, activation, following)
                }
                val measuredMainModifier = if (landscape) {
                    mainModifier.onSizeChanged { mainTextHeight.intValue = it.height }
                } else {
                    mainModifier
                }
                PlaybackLyricText(
                    line = line,
                    current = sweeping,
                    position = position,
                    color = color,
                    style = rowMainStyle,
                    modifier = measuredMainModifier,
                    sweepStrength = { frame.value.activation(index) },
                    unsungAlpha = {
                        playbackLyricUnsungMaskAlpha(depth.value.mainAlpha, frame.value.activation(index), following)
                    },
                )
                if (secondary.isNotEmpty()) {
                    Column(
                        modifier = Modifier.graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            val activation = frame.value.activation(index)
                            alpha = playbackLyricSecondaryAlpha(depth.value.secondaryAlpha, activation, following)
                        },
                        horizontalAlignment = rowAlignment,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        secondary.forEach { content ->
                            PlaybackSidecarText(
                                text = content.text,
                                timing = activeSidecarTimings?.forSecondary(content.mode, content.text),
                                current = sweeping,
                                position = position,
                                style = rowSecondaryStyle,
                                color = color,
                                sweepStrength = { frame.value.activation(index) },
                            )
                        }
                    }
                }
            }
            if (sharedTranslation == null) {
                lineContent()
            } else {
                // Keep the row geometry shared while the original and translation dim on their own clocks.
                Column(
                    modifier = Modifier.graphicsLayer { renderEffect = blurCache.resolve(rowBlur().dp.toPx()) },
                    horizontalAlignment = rowAlignment,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = { lineContent() },
                )
                key(sharedTranslation) {
                    val groupActivation by animateFloatAsState(
                        targetValue = if (sharedActive) 1f else 0f,
                        animationSpec = LyricScrollSpringSpec,
                        label = "sharedTranslationActivation",
                    )
                    val sharedBlurCache = remember { CachedBlurEffect() }
                    Box(
                        modifier = Modifier.graphicsLayer {
                            val activation = groupActivation.coerceIn(0f, 1f)
                            alpha = playbackLyricSecondaryAlpha(depth.value.secondaryAlpha, activation, following)
                            renderEffect = sharedBlurCache.resolve((rowBlur() * (1f - activation)).dp.toPx())
                        },
                    ) {
                        PlaybackSidecarText(
                            text = sharedTranslation.text,
                            timing = sharedTiming.takeIf { sharedActive },
                            current = sharedActive,
                            position = position,
                            style = rowSecondaryStyle,
                            color = color,
                            sweepStrength = { groupActivation },
                        )
                    }
                }
            }
        }
    }
}

private class CachedBlurEffect {
    private var lastQuantizedRadius = 0f
    private var cachedEffect: BlurEffect? = null

    fun resolve(radiusPx: Float): BlurEffect? {
        if (radiusPx <= 0.05f) {
            lastQuantizedRadius = 0f
            cachedEffect = null
            return null
        }
        val quantized = (radiusPx * 4f).roundToInt() / 4f
        val current = cachedEffect
        if (current != null && quantized == lastQuantizedRadius) {
            return current
        }
        lastQuantizedRadius = quantized
        return BlurEffect(quantized, quantized, TileMode.Decal).also { cachedEffect = it }
    }
}

@Composable
private fun PlaybackWritersFooter(
    text: String,
    index: Int,
    frame: State<PlaybackLyricFrame>,
    programmaticScroll: State<Float>,
    wave: PlaybackScrollWave,
    following: Boolean,
    blurStrength: State<Float>,
    listState: LazyListState,
    landscape: Boolean,
    color: Color,
) {
    val waveTranslationY = rememberRowWaveTranslationY(index, programmaticScroll, wave)
    val blurCache = remember { CachedBlurEffect() }
    val depth = remember(frame, index, landscape) {
        derivedStateOf {
            playbackLyricDepth(frame.value.distance(index), landscape)
        }
    }
    val baseBodyStyle = MiuixTheme.textStyles.body2
    val footerStyle = remember(baseBodyStyle) {
        baseBodyStyle.copy(
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Start,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = waveTranslationY.value
                val strength = blurStrength.value
                val radius = if (strength > 0f && isRowVisibleInViewport(listState, index, waveTranslationY.value)) {
                    depth.value.secondaryBlur.dp.toPx() * strength
                } else {
                    0f
                }
                renderEffect = blurCache.resolve(radius)
                compositingStrategy = CompositingStrategy.ModulateAlpha
                alpha = if (following) {
                    (depth.value.mainAlpha * 0.9f).coerceIn(0.32f, 0.54f)
                } else {
                    0.54f
                }
            }
            .padding(top = 12.dp, bottom = 16.dp),
    ) {
        Text(
            text = text,
            style = footerStyle,
            color = color,
        )
    }
}

private fun isRowVisibleInViewport(listState: LazyListState, index: Int, translationY: Float = 0f): Boolean {
    val layout = listState.layoutInfo
    val item = layout.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
    val top = item.offset + translationY
    val bottom = top + item.size
    return top < layout.viewportEndOffset && bottom > layout.viewportStartOffset
}

private fun mainLyricCenter(textHeight: Int, linePadding: Int, @Suppress("UNUSED_PARAMETER") activation: Float): Float =
    linePadding + textHeight * LyricRowScaleLimit / 2f

@Composable
private fun LyricsPlaybackControls(
    controller: MediaController?,
    position: State<Long?>,
    duration: Long,
    pendingSeek: Long?,
    actions: Long,
    isPlaying: Boolean,
    onSeek: ((Long) -> Unit)?,
    onOpenVolume: () -> Unit,
    onOpenSettings: () -> Unit,
    progressColor: Color,
    compact: Boolean,
    modifier: Modifier = Modifier,
    secondaryCenterAction: (@Composable () -> Unit)? = null,
    secondaryTopSpacing: Dp = 0.dp,
) {
    val playAction = if (isPlaying) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
    val canToggle = actions and (playAction or PlaybackState.ACTION_PLAY_PAUSE) != 0L
    val controls = controller?.transportControls
    Column(
        modifier = modifier.fillMaxWidth().padding(top = if (compact) 0.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp),
    ) {
        LyricsPlaybackProgress(position, duration, pendingSeek, progressColor, onSeek)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                space = if (compact) 16.dp else 24.dp,
                alignment = Alignment.CenterHorizontally,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val skipButtonSize = if (compact) 44.dp else 54.dp
            val skipIconSize = if (compact) 26.dp else 32.dp
            PlaybackControl(
                icon = PlaybackTransportIcons.SkipPrevious,
                description = R.string.action_previous,
                enabled = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
                buttonSize = skipButtonSize,
                iconSize = skipIconSize,
            ) {
                controls.dispatch { skipToPrevious() }
            }
            PlaybackControl(
                icon = if (isPlaying) PlaybackTransportIcons.Pause else PlaybackTransportIcons.Play,
                description = if (isPlaying) R.string.lyrics_playback_pause else R.string.action_play,
                enabled = canToggle,
                buttonSize = if (compact) 58.dp else 72.dp,
                iconSize = if (compact) 38.dp else 48.dp,
            ) {
                controls.dispatch { if (isPlaying) pause() else play() }
            }
            PlaybackControl(
                icon = PlaybackTransportIcons.SkipNext,
                description = R.string.lyrics_playback_next,
                enabled = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
                buttonSize = skipButtonSize,
                iconSize = skipIconSize,
            ) {
                controls.dispatch { skipToNext() }
            }
        }
        PlaybackSecondaryActions(
            onOpenVolume = onOpenVolume,
            onOpenSettings = onOpenSettings,
            compact = compact,
            centerAction = secondaryCenterAction,
            modifier = Modifier.padding(top = secondaryTopSpacing),
        )
    }
}

@Composable
private fun PlaybackSecondaryActions(
    onOpenVolume: () -> Unit,
    onOpenSettings: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
    centerAction: (@Composable () -> Unit)? = null,
) {
    val iconSize = if (compact) 20.dp else 21.dp
    val buttonSize = if (compact) 36.dp else 44.dp
    val iconTint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onOpenVolume,
            minWidth = buttonSize,
            minHeight = buttonSize,
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.VolumeUp, defaultSize = iconSize),
                contentDescription = stringResource(R.string.lyrics_playback_volume),
                tint = iconTint,
                modifier = Modifier.size(iconSize),
            )
        }
        centerAction?.invoke()
        IconButton(
            onClick = onOpenSettings,
            minWidth = buttonSize,
            minHeight = buttonSize,
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Settings, defaultSize = iconSize),
                contentDescription = stringResource(R.string.settings_fullscreen_playback),
                tint = iconTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun LyricsPlaybackProgress(
    position: State<Long?>,
    duration: Long,
    pendingSeek: Long?,
    color: Color,
    onSeek: ((Long) -> Unit)?,
) {
    var draggedProgress by remember(duration, onSeek != null) { mutableStateOf<Float?>(null) }
    var trackWidth by remember { mutableIntStateOf(0) }
    val latestPendingSeek by rememberUpdatedState(pendingSeek)
    val displayed = remember(position, duration, onSeek != null) {
        derivedStateOf {
            draggedProgress?.let { (it * duration).roundToLong() }
                ?: latestPendingSeek ?: position.value ?: 0L
        }
    }
    val elapsedSecond by remember(displayed) { derivedStateOf { displayed.value / 1_000L } }
    val fraction by remember(displayed, duration, onSeek != null) {
        derivedStateOf(structuralEqualityPolicy()) {
            val progress = if (duration > 0L) (displayed.value.toDouble() / duration).coerceIn(0.0, 1.0) else 0.0
            val width = trackWidth
            if (width > 0 && draggedProgress == null && latestPendingSeek == null) {
                (progress * width).roundToInt().toFloat() / width
            } else {
                progress.toFloat()
            }
        }
    }
    val timeStyle = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum")
    val timeColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.52f)
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        HyperOsMediaSeekBar(
            value = fraction,
            enabled = onSeek != null,
            onValueChange = { draggedProgress = it },
            onValueChangeFinished = {
                draggedProgress?.let { onSeek?.invoke((it * duration).roundToLong()) }
                draggedProgress = null
            },
            activeColor = color.copy(alpha = if (onSeek != null) 0.56f else 0.30f),
            interactingActiveColor = color.copy(alpha = 0.88f),
            trackColor = Color.White.copy(alpha = if (onSeek != null) 0.16f else 0.10f),
            interactingTrackColor = Color.White.copy(alpha = 0.24f),
            idleHeight = 6.dp,
            activeHeight = 12.dp,
            modifier = Modifier.fillMaxWidth().onSizeChanged { trackWidth = it.width }.semantics {
                if (onSeek != null) {
                    setProgress { target ->
                        onSeek((target.coerceIn(0f, 1f) * duration).roundToLong())
                        true
                    }
                }
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatPlaybackTime(elapsedSecond * 1_000L), style = timeStyle, color = timeColor, maxLines = 1)
            Text(formatPlaybackTime(duration), style = timeStyle, color = timeColor, maxLines = 1)
        }
    }
}

@Composable
private fun PlaybackLanguageMenu(
    showTranslation: Boolean,
    showRomanization: Boolean,
    onTranslationChange: (Boolean) -> Unit,
    onRomanizationChange: (Boolean) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val popupBackdrop = rememberMiuixOverlayBackdrop(backdrop)
    val active = showTranslation || showRomanization
    val containerColor by animateColorAsState(
        targetValue = if (active) Color.White.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.14f),
        animationSpec = tween(180),
        label = "languageBadgeContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) Color(0xFF141414).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.76f),
        animationSpec = tween(180),
        label = "languageBadgeContent",
    )
    val shape = remember { RoundedCornerShape(9.dp) }
    Box(modifier) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 32.dp)
                .clip(shape)
                .background(containerColor)
                .clickable(role = Role.Button) {
                    expanded = !expanded
                    if (expanded) onExpandedChange(true)
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = rememberSymbolPainter(
                    symbol = MiuixIcons.Symbol.Translate,
                    weight = if (active) SymbolWeights.Demibold else SymbolWeights.Medium,
                    defaultSize = 20.dp,
                ),
                contentDescription = stringResource(R.string.lyric_text_display_mode_translation),
                modifier = Modifier.size(20.dp),
                tint = contentColor,
            )
        }
        OverlayListPopup(
            show = expanded,
            enableWindowDim = false,
            renderInRootScaffold = false,
            onDismissRequest = { expanded = false },
            onDismissFinished = { onExpandedChange(false) },
        ) {
            val surface = if (popupBackdrop != null) {
                Modifier.glassPanel(
                    backdrop = popupBackdrop,
                    shape = GlassPopupDefaults.shape(16.dp),
                    material = GlassPopupDefaults.material(),
                    stroke = GlassPopupDefaults.stroke(),
                    shadow = null,
                    shading = false,
                )
            } else {
                Modifier
            }
            Box(surface) {
                ListPopupColumn {
                    PlaybackLanguageOption(
                        label = stringResource(R.string.lyric_text_display_mode_translation),
                        checked = showTranslation,
                        onCheckedChange = onTranslationChange,
                    )
                    PlaybackLanguageOption(
                        label = stringResource(R.string.lyrics_playback_romanization),
                        checked = showRomanization,
                        onCheckedChange = onRomanizationChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackLanguageOption(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MiuixTheme.textStyles.body1)
        Switch(checked = checked, onCheckedChange = null)
    }
}

private inline fun MediaController.TransportControls?.dispatch(action: MediaController.TransportControls.() -> Unit) {
    if (this == null) return
    try {
        action()
    } catch (_: RuntimeException) {
        // The active media session may have ended since the button was enabled.
    }
}

internal object PlaybackTransportIcons {
    val Play: ImageVector by lazy {
        transportIcon("PlaybackPlay") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.0f, 6.2f)
                quadTo(6.0f, 3.8f, 8.08f, 5.0f)
                lineTo(18.12f, 10.8f)
                quadTo(20.2f, 12.0f, 18.12f, 13.2f)
                lineTo(8.08f, 19.0f)
                quadTo(6.0f, 20.2f, 6.0f, 17.8f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        transportIcon("PlaybackPause") {
            path(fill = SolidColor(Color.White)) {
                roundedRect(6.0f, 4.2f, 10.6f, 19.8f, 1.8f)
                roundedRect(13.4f, 4.2f, 18.0f, 19.8f, 1.8f)
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        transportIcon("PlaybackSkipNext") {
            path(fill = SolidColor(Color.White)) {
                moveTo(4.0f, 7.0f)
                quadTo(4.0f, 5.0f, 5.73f, 6.0f)
                lineTo(14.37f, 11.0f)
                quadTo(16.1f, 12.0f, 14.37f, 13.0f)
                lineTo(5.73f, 18.0f)
                quadTo(4.0f, 19.0f, 4.0f, 17.0f)
                close()
                roundedRect(16.6f, 5.4f, 19.8f, 18.6f, 1.5f)
            }
        }
    }

    val SkipPrevious: ImageVector by lazy {
        transportIcon("PlaybackSkipPrevious") {
            path(fill = SolidColor(Color.White)) {
                roundedRect(4.2f, 5.4f, 7.4f, 18.6f, 1.5f)
                moveTo(20.0f, 7.0f)
                quadTo(20.0f, 5.0f, 18.27f, 6.0f)
                lineTo(9.63f, 11.0f)
                quadTo(7.9f, 12.0f, 9.63f, 13.0f)
                lineTo(18.27f, 18.0f)
                quadTo(20.0f, 19.0f, 20.0f, 17.0f)
                close()
            }
        }
    }

    private inline fun transportIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun PathBuilder.roundedRect(left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
        val r = radius.coerceAtMost(minOf(right - left, bottom - top) / 2f)
        moveTo(left + r, top)
        lineTo(right - r, top)
        quadTo(right, top, right, top + r)
        lineTo(right, bottom - r)
        quadTo(right, bottom, right - r, bottom)
        lineTo(left + r, bottom)
        quadTo(left, bottom, left, bottom - r)
        lineTo(left, top + r)
        quadTo(left, top, left + r, top)
        close()
    }
}

@Composable
private fun PlaybackControl(
    icon: ImageVector,
    @StringRes description: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 56.dp,
    iconSize: Dp = 34.dp,
    onClick: () -> Unit,
) {
    val color = MiuixTheme.colorScheme.onSurface
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled, minWidth = buttonSize, minHeight = buttonSize) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(description),
            modifier = Modifier.size(iconSize),
            tint = color.copy(alpha = if (enabled) 1f else 0.38f),
        )
    }
}

@Composable
private fun rememberPreviewCoverBitmap(): Bitmap = remember {
    Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888).apply {
        val canvas = AndroidCanvas(this)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 128f, 128f,
                intArrayOf(0xFF3A7BD5.toInt(), 0xFF8E44AD.toInt(), 0xFFE67E22.toInt()),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, 128f, 128f, paint)
    }
}

@Composable
private fun rememberPreviewLyricLines(): List<LyricLine> = remember {
    listOf(
        LyricLine(0L, 28_000L, "Is this the real life? Is this just fantasy?", translation = "这是真实的人生，还是虚幻的梦境？"),
        LyricLine(28_000L, 52_000L, "Caught in a landslide, no escape from reality", translation = "深陷泥沼之中，无处逃离现实"),
        LyricLine(52_000L, 78_000L, "Open your eyes, look up to the skies and see", translation = "睁开你的双眼，抬头仰望天空吧"),
        LyricLine(78_000L, 105_000L, "I'm just a poor boy, I need no sympathy", translation = "我只是个可怜的孩子，无需任何同情"),
        LyricLine(105_000L, 132_000L, "Because I'm easy come, easy go, little high, little low", translation = "因为我来去匆匆，起起伏伏"),
        LyricLine(132_000L, 160_000L, "Any way the wind blows doesn't really matter to me", translation = "无论风吹向何方，对我都无关紧要"),
    )
}

@Composable
private fun LyricsPlaybackPortraitPreviewContent(
    title: String,
    artist: String,
    isPlaying: Boolean,
    showTranslation: Boolean,
    positionMs: Long,
) {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        Scaffold(containerColor = MiuixTheme.colorScheme.surface.copy(alpha = 1f)) {
            val density = LocalDensity.current
            val headerInset = 28.dp
            val footerInset = 18.dp
            val sidePadding = PaddingValues(horizontal = 20.dp)
            var headerHeight by remember { mutableStateOf(118.dp) }
            var footerHeight by remember { mutableStateOf(210.dp) }
            val cover = rememberPreviewCoverBitmap()
            val lines = rememberPreviewLyricLines()
            val positionState = remember(positionMs) { mutableStateOf<Long?>(positionMs) }
            val baseTitleStyle = MiuixTheme.textStyles.title2
            val baseBodyStyle = MiuixTheme.textStyles.body2
            val mainLyricStyle = remember(baseTitleStyle) {
                baseTitleStyle.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            val secondaryLyricStyle = remember(baseBodyStyle) {
                baseBodyStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SKIP_TO_NEXT

            BoxWithConstraints(Modifier.fillMaxSize()) {
                val availableForLyrics = (maxHeight - headerHeight - footerHeight).coerceAtLeast(0.dp)
                val fadeDistance = (availableForLyrics / 5f).coerceAtMost(56.dp)
                val anchor = headerHeight + availableForLyrics / 3f
                val trailingSpace = (maxHeight - anchor - 32.dp).coerceAtLeast(0.dp)
                val topFade = (headerHeight - 16.dp).coerceAtLeast(headerInset)
                val visibleBottomFade = (footerHeight - 8.dp).coerceAtLeast(footerInset)
                val bottomFade = rememberUpdatedState(visibleBottomFade)

                Box(Modifier.fillMaxSize()) {
                    StaticPlaybackBackground(
                        colors = listOf(
                            0xFF1D3557.toInt(),
                            0xFF4A2545.toInt(),
                            0xFF132238.toInt(),
                            0xFF2B193D.toInt(),
                        ),
                    )
                    LyricsPlaybackList(
                        lines = lines,
                        sidecarTimings = SidecarTimingIndex.EMPTY,
                        writersText = "Written by: Freddie Mercury",
                        duetAlignment = true,
                        showTranslation = showTranslation,
                        showRomanization = false,
                        color = MiuixTheme.colorScheme.onSurface,
                        mainStyle = mainLyricStyle,
                        secondaryStyle = secondaryLyricStyle,
                        position = positionState,
                        following = true,
                        autoFollow = false,
                        suspendScroll = false,
                        previewIndex = null,
                        blurEnabled = false,
                        landscape = false,
                        onFollowingChange = {},
                        onSeek = {},
                        onSelect = {},
                        contentPadding = PaddingValues(top = anchor, bottom = trailingSpace),
                        rowSpacing = LyricRowSpacing,
                        modifier = Modifier.fillMaxSize()
                            .fadeLyricsAroundBars(topFade, bottomFade, fadeDistance)
                            .padding(sidePadding),
                    )
                }

                LyricsPlaybackHeader(
                    title = title,
                    artist = artist,
                    cover = cover,
                    onBack = {},
                    onToggleOrientation = {},
                    modifier = Modifier.align(Alignment.TopCenter)
                        .onSizeChanged { headerHeight = with(density) { it.height.toDp() } }
                        .padding(sidePadding)
                        .padding(top = headerInset),
                )

                Column(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { footerHeight = with(density) { it.height.toDp() } }
                        .padding(sidePadding)
                        .padding(bottom = footerInset + 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaybackLanguageMenu(
                            showTranslation = showTranslation,
                            showRomanization = false,
                            onTranslationChange = {},
                            onRomanizationChange = {},
                            onExpandedChange = {},
                            backdrop = null,
                        )
                    }
                    LyricsPlaybackControls(
                        controller = null,
                        position = positionState,
                        duration = 238_000L,
                        pendingSeek = null,
                        actions = actions,
                        isPlaying = isPlaying,
                        onSeek = {},
                        onOpenVolume = {},
                        onOpenSettings = {},
                        progressColor = Color.White,
                        compact = false,
                    )
                }
            }
        }
    }
}

@Preview(
    name = "Portrait Playing + Translation ON + Long Title",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    backgroundColor = 0xFF121212,
)
@Composable
private fun MiuixLyricsPlaybackPortraitPlayingPreview() {
    LyricsPlaybackPortraitPreviewContent(
        title = "Bohemian Rhapsody (2011 Remastered Deluxe Edition Live at Wembley)",
        artist = "Queen & The Royal Philharmonic Orchestra Featuring Guest Artists",
        isPlaying = true,
        showTranslation = true,
        positionMs = 45_000L,
    )
}

@Preview(
    name = "Portrait Paused + Translation OFF + Short Title",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    backgroundColor = 0xFF121212,
)
@Composable
private fun MiuixLyricsPlaybackPortraitPausedPreview() {
    LyricsPlaybackPortraitPreviewContent(
        title = "夜曲",
        artist = "周杰伦",
        isPlaying = false,
        showTranslation = false,
        positionMs = 92_000L,
    )
}

@Composable
private fun LyricsPlaybackLandscapePreviewContent(
    title: String,
    artist: String,
    isPlaying: Boolean,
    showTranslation: Boolean,
    positionMs: Long,
    headerInset: Dp,
    footerInset: Dp,
    compact: Boolean,
    showOrientationToggle: Boolean = true,
) {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        Scaffold(containerColor = MiuixTheme.colorScheme.surface.copy(alpha = 1f)) {
            val cover = rememberPreviewCoverBitmap()
            val lines = rememberPreviewLyricLines()
            val positionState = remember(positionMs) { mutableStateOf<Long?>(positionMs) }
            val baseTitleStyle = MiuixTheme.textStyles.title2
            val baseBodyStyle = MiuixTheme.textStyles.body2
            val mainLyricStyle = remember(baseTitleStyle) {
                baseTitleStyle.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            val secondaryLyricStyle = remember(baseBodyStyle) {
                baseBodyStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SKIP_TO_NEXT

            Box(Modifier.fillMaxSize()) {
                StaticPlaybackBackground(
                    colors = listOf(
                        0xFF1D3557.toInt(),
                        0xFF4A2545.toInt(),
                        0xFF132238.toInt(),
                        0xFF2B193D.toInt(),
                    ),
                )
                LandscapeLyricsPlaybackLayout(
                    title = title,
                    artist = artist,
                    cover = cover,
                    onBack = {},
                    hasSubLyrics = showTranslation,
                    followButton = null,
                    onToggleOrientation = if (showOrientationToggle) ({}) else null,
                    controls = {
                        LyricsPlaybackControls(
                            controller = null,
                            position = positionState,
                            duration = 238_000L,
                            pendingSeek = null,
                            actions = actions,
                            isPlaying = isPlaying,
                            onSeek = {},
                            onOpenVolume = {},
                            onOpenSettings = {},
                            progressColor = Color.White,
                            compact = compact,
                            secondaryCenterAction = {
                                PlaybackLanguageMenu(
                                    showTranslation = showTranslation,
                                    showRomanization = false,
                                    onTranslationChange = {},
                                    onRomanizationChange = {},
                                    onExpandedChange = {},
                                    backdrop = null,
                                )
                            },
                            secondaryTopSpacing = if (!compact) 14.dp else 0.dp,
                        )
                    },
                    lyrics = { listModifier, padding, rowSpacing ->
                        LyricsPlaybackList(
                            lines = lines,
                            sidecarTimings = SidecarTimingIndex.EMPTY,
                            writersText = "Written by: Freddie Mercury",
                            duetAlignment = true,
                            showTranslation = showTranslation,
                            showRomanization = false,
                            color = MiuixTheme.colorScheme.onSurface,
                            mainStyle = mainLyricStyle,
                            secondaryStyle = secondaryLyricStyle,
                            position = positionState,
                            following = true,
                            autoFollow = false,
                            suspendScroll = false,
                            previewIndex = null,
                            blurEnabled = false,
                            landscape = true,
                            onFollowingChange = {},
                            onSeek = {},
                            onSelect = {},
                            contentPadding = padding,
                            rowSpacing = rowSpacing,
                            modifier = Modifier.fillMaxSize().then(listModifier),
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                        .padding(top = headerInset + 4.dp, bottom = footerInset + 8.dp),
                )
            }
        }
    }
}

@Preview(
    name = "Phone Landscape (915x412)",
    widthDp = 915,
    heightDp = 412,
    showBackground = true,
    backgroundColor = 0xFF121212,
)
@Composable
private fun MiuixLyricsPlaybackPhoneLandscapePreview() {
    LyricsPlaybackLandscapePreviewContent(
        title = "Bohemian Rhapsody (2011 Remastered Deluxe Edition Live at Wembley)",
        artist = "Queen",
        isPlaying = true,
        showTranslation = true,
        positionMs = 45_000L,
        headerInset = 12.dp,
        footerInset = 12.dp,
        compact = true,
    )
}

@Preview(
    name = "Tablet Landscape (1280x800)",
    widthDp = 1280,
    heightDp = 800,
    showBackground = true,
    backgroundColor = 0xFF121212,
)
@Composable
private fun MiuixLyricsPlaybackTabletLandscapePreview() {
    LyricsPlaybackLandscapePreviewContent(
        title = "Bohemian Rhapsody",
        artist = "Queen",
        isPlaying = true,
        showTranslation = true,
        positionMs = 45_000L,
        headerInset = 24.dp,
        footerInset = 16.dp,
        compact = false,
        showOrientationToggle = false,
    )
}
