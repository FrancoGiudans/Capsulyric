/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.content.pm.ActivityInfo
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.islandlyrics.R
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.ui.overlay.model.SecondaryTextResolver
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.RotateLeft
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val OledControlsHideDelayMillis = 3_500L
private const val OledBurnInShiftAnimationMillis = 1600
private const val OledInterludeDots = "•••"

internal fun shouldShowOrientationToggle(smallestScreenWidthDp: Int): Boolean =
    smallestScreenWidthDp < 600

internal fun nextPlaybackOrientation(isCurrentlyLandscape: Boolean): Int =
    if (isCurrentlyLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

@Immutable
internal data class AnalogClockAngles(val hourDegrees: Float, val minuteDegrees: Float)

internal fun computeAnalogClockAngles(hour24: Int, minute: Int): AnalogClockAngles {
    val safeMinute = Math.floorMod(minute, 60)
    val safeHour = Math.floorMod(hour24, 12)
    val hourDeg = (safeHour + safeMinute / 60f) * 30f
    val minuteDeg = safeMinute * 6f
    return AnalogClockAngles(hourDegrees = hourDeg, minuteDegrees = minuteDeg)
}

@Immutable
internal data class OledBurnInOffset(val xDp: Float, val yDp: Float)

internal fun oledShiftBounds(widthDp: Float, heightDp: Float): OledBurnInOffset =
    OledBurnInOffset(
        xDp = (widthDp * 0.04f).coerceIn(0f, 40f),
        yDp = (heightDp * 0.04f).coerceIn(0f, 36f),
    )

@Immutable
internal data class OledClockLyricDisplay(
    val previous: String? = null,
    val primary: String? = null,
    val secondaryLines: List<String> = emptyList(),
    val next: String? = null,
)

@Immutable
internal data class OledLyricTypographySpec(
    val contextSizeSp: Float,
    val primarySizeSp: Float,
    val primaryMaxLines: Int,
    val secondarySizeSp: Float,
    val secondaryLineMaxLines: Int,
    val nextMaxLines: Int,
    val showNext: Boolean,
    val blockSpacingDp: Float,
    val secondaryTopGapDp: Float,
    val betweenSecondaryGapDp: Float,
)

internal fun computeOledLyricTypographySpec(
    availableHeightDp: Float,
    compact: Boolean,
    dualSecondaryEnabled: Boolean,
): OledLyricTypographySpec = when {
    dualSecondaryEnabled && (compact || availableHeightDp < 270f) -> OledLyricTypographySpec(
        contextSizeSp = 15.5f,
        primarySizeSp = 24f,
        primaryMaxLines = 2,
        secondarySizeSp = 14.5f,
        secondaryLineMaxLines = 2,
        nextMaxLines = 1,
        showNext = availableHeightDp >= 205f,
        blockSpacingDp = 10f,
        secondaryTopGapDp = 5f,
        betweenSecondaryGapDp = 3f,
    )
    dualSecondaryEnabled -> OledLyricTypographySpec(
        contextSizeSp = 17f,
        primarySizeSp = 27f,
        primaryMaxLines = 3,
        secondarySizeSp = 15.5f,
        secondaryLineMaxLines = 2,
        nextMaxLines = 1,
        showNext = true,
        blockSpacingDp = 12f,
        secondaryTopGapDp = 6f,
        betweenSecondaryGapDp = 4f,
    )
    compact -> OledLyricTypographySpec(
        contextSizeSp = 17f,
        primarySizeSp = 26f,
        primaryMaxLines = if (availableHeightDp < 235f) 2 else 3,
        secondarySizeSp = 15.5f,
        secondaryLineMaxLines = 2,
        nextMaxLines = if (availableHeightDp < 245f) 1 else 2,
        showNext = availableHeightDp >= 170f,
        blockSpacingDp = 12f,
        secondaryTopGapDp = 6f,
        betweenSecondaryGapDp = 4f,
    )
    else -> OledLyricTypographySpec(
        contextSizeSp = 19f,
        primarySizeSp = 30f,
        primaryMaxLines = 3,
        secondarySizeSp = 17.5f,
        secondaryLineMaxLines = 3,
        nextMaxLines = 2,
        showNext = true,
        blockSpacingDp = 14f,
        secondaryTopGapDp = 6f,
        betweenSecondaryGapDp = 4f,
    )
}

internal fun resolveOledClockLyricDisplay(
    hasTrack: Boolean,
    lines: List<LyricLine>,
    interludes: Map<Int, PlaybackInterlude>,
    positionMs: Long?,
    fallbackCurrentLine: LyricLine?,
    fallbackLyric: LyricRepository.LyricInfo?,
    showTranslation: Boolean,
    showRomanization: Boolean,
): OledClockLyricDisplay {
    if (!hasTrack) return OledClockLyricDisplay()
    if (lines.isNotEmpty()) {
        val currentIdx = positionMs?.let(lines::currentPlaybackLine) ?: -1
        val interlude = positionMs?.let { interludes.activeInterlude(currentIdx, it) }
        if (interlude != null) {
            return OledClockLyricDisplay(
                previous = lines.getOrNull(interlude.beforeLineIndex - 1)?.text,
                primary = OledInterludeDots,
                secondaryLines = emptyList(),
                next = lines.getOrNull(interlude.beforeLineIndex)?.text,
            )
        }
        if (currentIdx in lines.indices) {
            val line = lines[currentIdx]
            val resolvedSecondary = playbackSecondaryText(
                romanization = line.roma,
                translation = line.translation ?: line.sharedTranslation?.text,
                showRomanization = showRomanization,
                showTranslation = showTranslation,
            ).map { it.text }
            return OledClockLyricDisplay(
                previous = lines.getOrNull(currentIdx - 1)?.text,
                primary = line.text,
                secondaryLines = resolvedSecondary,
                next = lines.getOrNull(currentIdx + 1)?.text,
            )
        }
        return OledClockLyricDisplay(
            previous = null,
            primary = OledInterludeDots,
            secondaryLines = emptyList(),
            next = lines.firstOrNull()?.text,
        )
    }

    val validLine = fallbackCurrentLine?.takeUnless { SecondaryTextResolver.isPlaceholder(it.text) }
    val validLyric = fallbackLyric?.takeUnless { SecondaryTextResolver.isPlaceholder(it.lyric) }
    if (validLine == null && validLyric == null) {
        return OledClockLyricDisplay()
    }
    val secondaryLines = playbackSecondaryText(
        romanization = if (validLine != null) validLine.roma else validLyric?.roma,
        translation = if (validLine != null) {
            validLine.translation ?: validLine.sharedTranslation?.text
        } else {
            validLyric?.translation
        },
        showRomanization = showRomanization,
        showTranslation = showTranslation,
    ).map { it.text }
    return OledClockLyricDisplay(
        previous = null,
        primary = validLine?.text ?: validLyric?.lyric,
        secondaryLines = secondaryLines,
        next = null,
    )
}

internal fun resolveEffectiveOledPositionMs(
    livePositionMs: Long?,
    clockPositionMs: Long?,
    durationMs: Long,
): Long? {
    val raw = livePositionMs ?: clockPositionMs ?: return null
    val nonNegative = raw.coerceAtLeast(0L)
    return if (durationMs > 0L) nonNegative.coerceAtMost(durationMs) else nonNegative
}

internal fun resolveOledSecondaryFlags(
    mode: OledClockSecondaryTextMode,
    playbackShowTranslation: Boolean,
    playbackShowRomanization: Boolean,
): Pair<Boolean, Boolean> = when (mode) {
    OledClockSecondaryTextMode.FOLLOW_PLAYBACK -> playbackShowTranslation to playbackShowRomanization
    OledClockSecondaryTextMode.TRANSLATION -> true to false
    OledClockSecondaryTextMode.ROMANIZATION -> false to true
    OledClockSecondaryTextMode.BOTH -> true to true
    OledClockSecondaryTextMode.NONE -> false to false
}

@Immutable
private data class OledClockPalette(
    val background: Color,
    val controlBorder: Color,
    val clockText: Color,
    val clockSecondaryText: Color,
    val analogMinuteTick: Color,
    val analogHourTick: Color,
    val analogCardinalTick: Color,
    val analogAccent: Color,
    val dateText: Color,
    val titleText: Color,
    val artistText: Color,
    val albumText: Color,
    val previousLyric: Color,
    val primaryLyric: Color,
    val secondaryLyric: Color,
    val nextLineLyric: Color,
    val controlSurface: Color,
    val controlTint: Color,
)

private fun oledClockPalette(
    themeColorMode: OledClockThemeColorMode,
    customColorArgb: Int,
): OledClockPalette = when (themeColorMode) {
    OledClockThemeColorMode.DEFAULT -> OledClockPalette(
        background = Color.Black,
        controlBorder = Color.White.copy(alpha = 0.14f),
        clockText = Color(0xFFE0E0E0),
        clockSecondaryText = Color(0xFFA8A8A8),
        analogMinuteTick = Color.White.copy(alpha = 0.20f),
        analogHourTick = Color.White.copy(alpha = 0.62f),
        analogCardinalTick = Color.White.copy(alpha = 0.86f),
        analogAccent = Color(0xFFD97736),
        dateText = Color.White.copy(alpha = 0.48f),
        titleText = Color(0xFFE4E4E4),
        artistText = Color.White.copy(alpha = 0.68f),
        albumText = Color.White.copy(alpha = 0.48f),
        previousLyric = Color.White.copy(alpha = 0.24f),
        primaryLyric = Color(0xFFECECEC),
        secondaryLyric = Color.White.copy(alpha = 0.56f),
        nextLineLyric = Color.White.copy(alpha = 0.36f),
        controlSurface = Color(0xFF161616).copy(alpha = 0.92f),
        controlTint = Color(0xFFDCDCDC),
    )
    OledClockThemeColorMode.NIGHT_RED -> tintedOledPalette(
        base = Color(0xFFE03A3A),
        accent = Color(0xFFFF5252),
    )
    OledClockThemeColorMode.CUSTOM -> {
        val base = Color(customColorArgb).copy(alpha = 1f)
        tintedOledPalette(
            base = base,
            accent = base,
        )
    }
}

private fun tintedOledPalette(base: Color, accent: Color): OledClockPalette = OledClockPalette(
    background = Color.Black,
    controlBorder = base.copy(alpha = 0.24f),
    clockText = base,
    clockSecondaryText = base.copy(alpha = 0.72f),
    analogMinuteTick = base.copy(alpha = 0.22f),
    analogHourTick = base.copy(alpha = 0.58f),
    analogCardinalTick = base.copy(alpha = 0.88f),
    analogAccent = accent,
    dateText = base.copy(alpha = 0.52f),
    titleText = base.copy(alpha = 0.92f),
    artistText = base.copy(alpha = 0.72f),
    albumText = base.copy(alpha = 0.50f),
    previousLyric = base.copy(alpha = 0.26f),
    primaryLyric = base.copy(alpha = 0.96f),
    secondaryLyric = base.copy(alpha = 0.60f),
    nextLineLyric = base.copy(alpha = 0.40f),
    controlSurface = Color(
        red = base.red * 0.12f,
        green = base.green * 0.12f,
        blue = base.blue * 0.12f,
        alpha = 0.94f,
    ),
    controlTint = base,
)

@Composable
internal fun LyricsPlaybackOledClockScreen(
    hasTrack: Boolean,
    title: String,
    artist: String,
    album: String,
    lyricDisplay: OledClockLyricDisplay,
    isPlaying: Boolean,
    actions: Long,
    controller: MediaController?,
    landscape: Boolean,
    isShortHeight: Boolean,
    themeColorMode: OledClockThemeColorMode,
    customThemeColorArgb: Int,
    analogClock: Boolean,
    onToggleClockStyle: () -> Unit,
    onToggleOrientation: (() -> Unit)?,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    dualSecondaryEnabled: Boolean = false,
    resolveState: LyricRepository.LyricResolveState = LyricRepository.LyricResolveState.PENDING,
    previewTimeMillis: Long? = null,
    brightnessScale: Float = 1f,
    initialControlsVisible: Boolean = false,
) {
    val palette = remember(themeColorMode, customThemeColorArgb) {
        oledClockPalette(themeColorMode, customThemeColorArgb)
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val liveTimeMillis by produceState(
        initialValue = previewTimeMillis ?: System.currentTimeMillis(),
        lifecycle,
        previewTimeMillis,
    ) {
        if (previewTimeMillis != null) {
            value = previewTimeMillis
            return@produceState
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                value = now
                val waitMillis = (60_000L - (now % 60_000L)).coerceIn(250L, 60_000L)
                delay(waitMillis)
            }
        }
    }
    val nowMillis = previewTimeMillis ?: liveTimeMillis
    var safeArea by remember { mutableStateOf(android.graphics.Rect()) }
    val bounds = with(LocalDensity.current) {
        oledShiftBounds(safeArea.width().toDp().value, safeArea.height().toDp().value)
    }
    var controlsVisible by remember { mutableStateOf(initialControlsVisible) }
    val targetShift = rememberOledShift(safeArea, bounds, controlsVisible, previewTimeMillis != null)
    val shiftX by animateDpAsState(
        targetValue = targetShift.xDp.dp,
        animationSpec = tween(OledBurnInShiftAnimationMillis),
        label = "oled burn-in x",
    )
    val shiftY by animateDpAsState(
        targetValue = targetShift.yDp.dp,
        animationSpec = tween(OledBurnInShiftAnimationMillis),
        label = "oled burn-in y",
    )
    var interactionTick by remember { mutableIntStateOf(0) }
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(interactionTick, previewTimeMillis) {
        idle = false
        if (previewTimeMillis == null) {
            delay(30_000L)
            idle = true
        }
    }
    val idleAlpha by animateFloatAsState(
        targetValue = if (idle) 0.55f else 1f,
        animationSpec = tween(if (idle) 2_000 else 150),
        label = "OLED idle dimming",
    )
    LaunchedEffect(controlsVisible, interactionTick, previewTimeMillis) {
        if (previewTimeMillis != null || !controlsVisible) return@LaunchedEffect
        delay(OledControlsHideDelayMillis)
        controlsVisible = false
    }

    val safeCutout = WindowInsets.displayCutout.asPaddingValues()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .graphicsLayer { alpha = brightnessScale }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed && !it.previousPressed }) interactionTick++
                    }
                }
            }
            .keepScreenOn()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                controlsVisible = !controlsVisible
                if (controlsVisible) interactionTick++
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(safeCutout)
                .onGloballyPositioned { safeArea = it.boundsInWindow().toAndroidRect() }
                .padding(
                    horizontal = maxOf(if (landscape) 16.dp else 20.dp, bounds.xDp.dp),
                    vertical = maxOf(if (landscape) 14.dp else 20.dp, bounds.yDp.dp),
                )
                .graphicsLayer {
                    alpha = idleAlpha
                    translationX = shiftX.toPx().coerceIn(-bounds.xDp.dp.toPx(), bounds.xDp.dp.toPx())
                    translationY = shiftY.toPx().coerceIn(-bounds.yDp.dp.toPx(), bounds.yDp.dp.toPx())
                },
        ) {
            if (landscape) {
                if (hasTrack) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(if (isShortHeight) 16.dp else 28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OledStandByClockPane(
                            timeMillis = nowMillis,
                            analogClock = analogClock,
                            palette = palette,
                            modifier = Modifier.weight(0.5f).fillMaxHeight(),
                        )
                        OledStandByLyricsPanel(
                            title = title,
                            artist = artist,
                            album = album,
                            lyricDisplay = lyricDisplay,
                            resolveState = resolveState,
                            palette = palette,
                            compact = isShortHeight,
                            landscape = true,
                            dualSecondaryEnabled = dualSecondaryEnabled,
                            modifier = Modifier.weight(0.5f).fillMaxHeight(),
                        )
                    }
                } else {
                    OledStandByClockPane(
                        timeMillis = nowMillis,
                        analogClock = analogClock,
                        palette = palette,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    OledStandByClockPane(
                        timeMillis = nowMillis,
                        analogClock = analogClock,
                        palette = palette,
                        modifier = Modifier.weight(if (hasTrack) 0.44f else 1f).fillMaxWidth(),
                    )
                    if (hasTrack) {
                        OledStandByLyricsPanel(
                            title = title,
                            artist = artist,
                            album = album,
                            lyricDisplay = lyricDisplay,
                            resolveState = resolveState,
                            palette = palette,
                            compact = false,
                            landscape = false,
                            dualSecondaryEnabled = dualSecondaryEnabled,
                            modifier = Modifier.weight(0.56f).fillMaxWidth(),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(safeCutout)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(260)),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.controlSurface)
                    .border(1.dp, palette.controlBorder, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        interactionTick++
                        onToggleClockStyle()
                    },
                    minWidth = 38.dp,
                    minHeight = 38.dp,
                ) {
                    Icon(
                        imageVector = if (analogClock) {
                            OledClockStyleIcons.DigitalClockIcon
                        } else {
                            OledClockStyleIcons.AnalogClockIcon
                        },
                        contentDescription = stringResource(R.string.lyrics_playback_oled_clock_style),
                        tint = palette.controlTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (onToggleOrientation != null) {
                    IconButton(
                        onClick = {
                            interactionTick++
                            onToggleOrientation()
                        },
                        minWidth = 38.dp,
                        minHeight = 38.dp,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(
                                symbol = MiuixIcons.Symbol.RotateLeft,
                                weight = SymbolWeights.Medium,
                                defaultSize = 20.dp,
                            ),
                            contentDescription = stringResource(R.string.lyrics_playback_toggle_orientation),
                            tint = palette.controlTint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onExit,
                    minWidth = 38.dp,
                    minHeight = 38.dp,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(
                            symbol = MiuixIcons.Symbol.Close1,
                            weight = SymbolWeights.Medium,
                            defaultSize = 20.dp,
                        ),
                        contentDescription = stringResource(R.string.lyrics_playback_oled_clock_exit),
                        tint = palette.controlTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && hasTrack,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(safeCutout)
                .padding(bottom = if (isShortHeight) 14.dp else 22.dp),
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(260)),
        ) {
            val transport = controller?.transportControls
            val playAction = if (isPlaying) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
            val canToggle = actions and (playAction or PlaybackState.ACTION_PLAY_PAUSE) != 0L
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.controlSurface)
                    .border(1.dp, palette.controlBorder, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OledTransportIconButton(
                    icon = PlaybackTransportIcons.SkipPrevious,
                    description = R.string.action_previous,
                    enabled = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
                    tint = palette.controlTint,
                    buttonSize = 40.dp,
                    iconSize = 22.dp,
                ) {
                    interactionTick++
                    transport.dispatchOledAction { skipToPrevious() }
                }
                OledTransportIconButton(
                    icon = if (isPlaying) PlaybackTransportIcons.Pause else PlaybackTransportIcons.Play,
                    description = if (isPlaying) R.string.lyrics_playback_pause else R.string.action_play,
                    enabled = canToggle,
                    tint = palette.controlTint,
                    buttonSize = 46.dp,
                    iconSize = 28.dp,
                ) {
                    interactionTick++
                    transport.dispatchOledAction { if (isPlaying) pause() else play() }
                }
                OledTransportIconButton(
                    icon = PlaybackTransportIcons.SkipNext,
                    description = R.string.lyrics_playback_next,
                    enabled = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
                    tint = palette.controlTint,
                    buttonSize = 40.dp,
                    iconSize = 22.dp,
                ) {
                    interactionTick++
                    transport.dispatchOledAction { skipToNext() }
                }
            }
        }
    }
}

@Composable
private fun OledStandByClockPane(
    timeMillis: Long,
    analogClock: Boolean,
    palette: OledClockPalette,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = analogClock,
        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
        modifier = modifier,
        label = "oled clock style",
    ) { isAnalog ->
        if (isAnalog) {
            OledAnalogClock(
                timeMillis = timeMillis,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            OledStackedDigitalClock(
                timeMillis = timeMillis,
                palette = palette,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun OledStackedDigitalClock(
    timeMillis: Long,
    palette: OledClockPalette,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val locale = remember { Locale.getDefault() }
    val datePattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "MMMdEEE") }
    val date = remember(timeMillis / 60_000L) { Date(timeMillis) }
    val hourText = remember(date, is24Hour, locale) {
        SimpleDateFormat(if (is24Hour) "HH" else "hh", locale).format(date)
    }
    val minuteText = remember(date, locale) {
        SimpleDateFormat("mm", locale).format(date)
    }
    val dateStrip = remember(date, datePattern, is24Hour, locale) {
        val formattedDate = SimpleDateFormat(datePattern, locale).format(date)
        if (is24Hour) {
            formattedDate
        } else {
            "${SimpleDateFormat("a", locale).format(date)} · $formattedDate"
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val dateFontSize = if (maxHeight < 360.dp) 13.5.sp else 15.sp
        val dateReserveHeight = 28.dp
        val clockAreaHeight = (maxHeight - dateReserveHeight).coerceAtLeast(120.dp)
        val digitSizeDp = minOf(clockAreaHeight * 0.40f, maxWidth * 0.62f).coerceIn(64.dp, 200.dp)
        val digitSizeSp = with(density) { digitSizeDp.toSp() }
        val digitStyle = MiuixTheme.textStyles.title1.copy(
            fontSize = digitSizeSp,
            lineHeight = digitSizeSp * 0.80f,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-3).sp,
            fontFeatureSettings = "tnum",
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        )
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((-digitSizeDp * 0.06f).coerceAtMost(0.dp)),
            ) {
                Text(
                    text = hourText,
                    style = digitStyle,
                    color = palette.clockText,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = minuteText,
                    style = digitStyle,
                    color = palette.clockSecondaryText,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = dateStrip,
                style = MiuixTheme.textStyles.body2.copy(
                    fontSize = dateFontSize,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                ),
                color = palette.dateText,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun OledAnalogClock(
    timeMillis: Long,
    palette: OledClockPalette,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val locale = remember { Locale.getDefault() }
    val datePattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "MdEEE") }
    val minuteEpoch = timeMillis / 60_000L
    val (hour24, minute, dateLabel) = remember(minuteEpoch, datePattern, locale) {
        val calendar = Calendar.getInstance().apply { timeInMillis = timeMillis }
        Triple(
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            SimpleDateFormat(datePattern, locale).format(Date(timeMillis)),
        )
    }
    val angles = remember(hour24, minute) { computeAnalogClockAngles(hour24, minute) }
    val textMeasurer = rememberTextMeasurer()
    val baseTitleStyle = MiuixTheme.textStyles.title2
    val baseBodyStyle = MiuixTheme.textStyles.body2

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val dialSize = (minOf(maxWidth, maxHeight) * 0.90f).coerceAtLeast(120.dp)
        val numeralSizeSp = with(density) { (dialSize * 0.11f).toSp() }
        val dateSizeSp = with(density) { (dialSize * 0.056f).toSp() }
        val numeralStyle = remember(baseTitleStyle, numeralSizeSp, palette.clockText) {
            baseTitleStyle.copy(
                fontSize = numeralSizeSp,
                fontWeight = FontWeight.SemiBold,
                color = palette.clockText,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            )
        }
        val dateStyle = remember(baseBodyStyle, dateSizeSp, palette.dateText) {
            baseBodyStyle.copy(
                fontSize = dateSizeSp,
                fontWeight = FontWeight.Medium,
                color = palette.dateText,
                fontFeatureSettings = "tnum",
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            )
        }
        val cardinalLayouts = remember(numeralStyle, textMeasurer) {
            listOf("12", "3", "6", "9").mapIndexed { index, label ->
                (index * 90f) to textMeasurer.measure(text = label, style = numeralStyle, maxLines = 1)
            }
        }
        val dateLayout = remember(dateLabel, dateStyle, textMeasurer) {
            textMeasurer.measure(text = dateLabel, style = dateStyle, maxLines = 1)
        }

        Canvas(modifier = Modifier.size(dialSize)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // 60 dial ticks directly on pure OLED black
            for (tick in 0 until 60) {
                val angleRad = (tick * 6.0 - 90.0) * PI / 180.0
                val isCardinal = tick % 15 == 0
                val isHour = tick % 5 == 0
                val innerFactor = when {
                    isCardinal -> 0.82f
                    isHour -> 0.845f
                    else -> 0.875f
                }
                val outerFactor = 0.92f
                val strokeWidth = when {
                    isCardinal -> radius * 0.024f
                    isHour -> radius * 0.017f
                    else -> radius * 0.0085f
                }
                val tickColor = when {
                    isCardinal -> palette.analogCardinalTick
                    isHour -> palette.analogHourTick
                    else -> palette.analogMinuteTick
                }
                drawLine(
                    color = tickColor,
                    start = Offset(
                        center.x + (cos(angleRad) * radius * innerFactor).toFloat(),
                        center.y + (sin(angleRad) * radius * innerFactor).toFloat(),
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * radius * outerFactor).toFloat(),
                        center.y + (sin(angleRad) * radius * outerFactor).toFloat(),
                    ),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }

            // Cardinal numerals (12, 3, 6, 9)
            val numeralRadius = radius * 0.66f
            cardinalLayouts.forEach { (deg, layoutResult) ->
                val rad = (deg - 90f) * PI / 180.0
                val cx = center.x + (cos(rad) * numeralRadius).toFloat()
                val cy = center.y + (sin(rad) * numeralRadius).toFloat()
                drawText(
                    textLayoutResult = layoutResult,
                    topLeft = Offset(
                        cx - layoutResult.size.width / 2f,
                        cy - layoutResult.size.height / 2f,
                    ),
                )
            }

            // Compact date label inside lower dial
            drawText(
                textLayoutResult = dateLayout,
                topLeft = Offset(
                    center.x - dateLayout.size.width / 2f,
                    center.y + radius * 0.34f - dateLayout.size.height / 2f,
                ),
            )

            // Hour and minute baton hands
            drawBatonHand(
                center = center,
                radius = radius,
                degrees = angles.hourDegrees,
                stemEndFactor = 0.14f,
                tipFactor = 0.50f,
                stemWidthFactor = 0.028f,
                batonWidthFactor = 0.082f,
                color = palette.clockText,
            )
            drawBatonHand(
                center = center,
                radius = radius,
                degrees = angles.minuteDegrees,
                stemEndFactor = 0.14f,
                tipFactor = 0.73f,
                stemWidthFactor = 0.024f,
                batonWidthFactor = 0.062f,
                color = palette.clockText,
            )

            // Center pivot
            drawCircle(color = palette.analogAccent, radius = radius * 0.052f, center = center)
            drawCircle(color = palette.background, radius = radius * 0.022f, center = center)
        }
    }
}

private fun DrawScope.drawBatonHand(
    center: Offset,
    radius: Float,
    degrees: Float,
    stemEndFactor: Float,
    tipFactor: Float,
    stemWidthFactor: Float,
    batonWidthFactor: Float,
    color: Color,
) {
    val rad = (degrees - 90f) * PI / 180.0
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val stemEnd = Offset(center.x + cosA * radius * stemEndFactor, center.y + sinA * radius * stemEndFactor)
    val tip = Offset(center.x + cosA * radius * tipFactor, center.y + sinA * radius * tipFactor)
    drawLine(
        color = color,
        start = center,
        end = stemEnd,
        strokeWidth = radius * stemWidthFactor,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = stemEnd,
        end = tip,
        strokeWidth = radius * batonWidthFactor,
        cap = StrokeCap.Round,
    )
}

@Composable
private fun OledStandByLyricsPanel(
    title: String,
    artist: String,
    album: String,
    lyricDisplay: OledClockLyricDisplay,
    resolveState: LyricRepository.LyricResolveState,
    palette: OledClockPalette,
    compact: Boolean,
    landscape: Boolean,
    dualSecondaryEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val primaryPlaceholder = stringResource(
        when (resolveState) {
            LyricRepository.LyricResolveState.NOT_FOUND -> R.string.main_lyrics_not_found
            LyricRepository.LyricResolveState.FOUND -> R.string.main_no_lyrics
            else -> R.string.main_waiting_for_lyrics
        },
    )
    val metadataToLyricsGap = when {
        landscape -> if (compact) 16.dp else 22.dp
        dualSecondaryEnabled -> 20.dp
        else -> 28.dp
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = if (compact) 8.dp else 12.dp,
                end = if (compact) 16.dp else 12.dp,
                top = if (compact) 10.dp else 14.dp,
                bottom = if (compact) 10.dp else 14.dp,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            FadingEdgeSingleLineText(
                text = title,
                color = palette.titleText,
                style = MiuixTheme.textStyles.title3.copy(
                    fontSize = if (compact) 26.sp else 30.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (artist.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                FadingEdgeSingleLineText(
                    text = artist,
                    color = palette.artistText,
                    style = MiuixTheme.textStyles.body2.copy(
                        fontSize = if (compact) 18.sp else 20.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (album.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                FadingEdgeSingleLineText(
                    text = album,
                    color = palette.albumText,
                    style = MiuixTheme.textStyles.footnote1.copy(
                        fontSize = if (compact) 15.sp else 17.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(metadataToLyricsGap))
        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = if (landscape) Alignment.CenterStart else Alignment.TopStart,
        ) {
            val spec = remember(maxHeight, compact, dualSecondaryEnabled) {
                computeOledLyricTypographySpec(
                    availableHeightDp = maxHeight.value,
                    compact = compact,
                    dualSecondaryEnabled = dualSecondaryEnabled,
                )
            }
            val contextSize = spec.contextSizeSp.sp
            val primarySize = spec.primarySizeSp.sp
            val secondarySize = spec.secondarySizeSp.sp
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spec.blockSpacingDp.dp),
            ) {
                Text(
                    text = lyricDisplay.previous?.takeIf { it.isNotBlank() }.orEmpty(),
                    style = MiuixTheme.textStyles.body1.copy(
                        fontSize = contextSize,
                        lineHeight = contextSize * 1.28f,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.previousLyric,
                    minLines = 1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    val primaryText = lyricDisplay.primary?.takeIf { it.isNotBlank() }
                    Text(
                        text = primaryText ?: primaryPlaceholder,
                        style = MiuixTheme.textStyles.title1.copy(
                            fontSize = if (primaryText != null) primarySize else secondarySize,
                            lineHeight = if (primaryText != null) primarySize * 1.22f else secondarySize * 1.28f,
                            fontWeight = if (primaryText != null) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (primaryText != null) palette.primaryLyric else palette.nextLineLyric,
                        maxLines = spec.primaryMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val secondaryLines = lyricDisplay.secondaryLines.filter { it.isNotBlank() }
                    if (secondaryLines.isNotEmpty()) {
                        Spacer(Modifier.height(spec.secondaryTopGapDp.dp))
                        secondaryLines.forEachIndexed { index, secondaryText ->
                            if (index > 0) {
                                Spacer(Modifier.height(spec.betweenSecondaryGapDp.dp))
                            }
                            Text(
                                text = secondaryText,
                                style = MiuixTheme.textStyles.body1.copy(
                                    fontSize = secondarySize,
                                    lineHeight = secondarySize * 1.28f,
                                    fontWeight = FontWeight.Normal,
                                ),
                                color = palette.secondaryLyric,
                                maxLines = spec.secondaryLineMaxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                val nextText = lyricDisplay.next?.takeIf { it.isNotBlank() }
                if (spec.showNext && nextText != null) {
                    Text(
                        text = nextText,
                        style = MiuixTheme.textStyles.body1.copy(
                            fontSize = contextSize,
                            lineHeight = contextSize * 1.28f,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = palette.nextLineLyric,
                        maxLines = spec.nextMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private object OledClockStyleIcons {
    val AnalogClockIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "OledAnalogClockIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                // Outer circle using 4 cubic/quad approximation (two arcs)
                moveTo(12f, 3.2f)
                arcToRelative(8.8f, 8.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 0f, 17.6f)
                arcToRelative(8.8f, 8.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 0f, -17.6f)
                close()
                // Hour & minute hands
                moveTo(12f, 7.2f)
                lineTo(12f, 12f)
                lineTo(15.6f, 14.2f)
            }
        }.build()
    }

    val DigitalClockIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "OledDigitalClockIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                // Top row representing hours ("HH")
                roundedBlock(5.0f, 4.2f, 11.1f, 10.6f, 1.8f)
                roundedBlock(12.9f, 4.2f, 19.0f, 10.6f, 1.8f)
                // Bottom row representing minutes ("mm")
                roundedBlock(5.0f, 13.4f, 11.1f, 19.8f, 1.8f)
                roundedBlock(12.9f, 13.4f, 19.0f, 19.8f, 1.8f)
            }
        }.build()
    }

    private fun PathBuilder.roundedBlock(left: Float, top: Float, right: Float, bottom: Float, radius: Float) {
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
private fun OledTransportIconButton(
    icon: ImageVector,
    @StringRes description: Int,
    enabled: Boolean,
    tint: Color,
    buttonSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        minWidth = buttonSize,
        minHeight = buttonSize,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(description),
            modifier = Modifier.size(iconSize),
            tint = tint.copy(alpha = if (enabled) 1f else 0.35f),
        )
    }
}

private inline fun MediaController.TransportControls?.dispatchOledAction(
    action: MediaController.TransportControls.() -> Unit,
) {
    if (this == null) return
    try {
        action()
    } catch (_: RuntimeException) {
        // The active media session may have ended since the control was shown.
    }
}

private const val PreviewClockTimeMillis = 1797948480000L // 2026-12-22 22:08 UTC+8
private const val PreviewActions = PlaybackState.ACTION_PLAY or
    PlaybackState.ACTION_PAUSE or
    PlaybackState.ACTION_PLAY_PAUSE or
    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
    PlaybackState.ACTION_SKIP_TO_NEXT

@Preview(
    name = "OLED StandBy Landscape (Stacked Digital)",
    widthDp = 915,
    heightDp = 412,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
private fun MiuixOledClockPhoneLandscapePreview() {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        LyricsPlaybackOledClockScreen(
            hasTrack = true,
            title = "Bohemian Rhapsody (2011 Remastered Deluxe Edition)",
            artist = "Queen",
            album = "A Night at the Opera",
            lyricDisplay = OledClockLyricDisplay(
                previous = "Caught in a landslide, no escape from reality",
                primary = "Open your eyes, look up to the skies and see",
                secondaryLines = listOf("睁开你的双眼，抬头仰望天空吧"),
                next = "I'm just a poor boy, I need no sympathy",
            ),
            isPlaying = true,
            actions = PreviewActions,
            controller = null,
            landscape = true,
            isShortHeight = true,
            themeColorMode = OledClockThemeColorMode.DEFAULT,
            customThemeColorArgb = LyricsPlaybackOledClockPreferences.DEFAULT_CUSTOM_COLOR,
            analogClock = false,
            onToggleClockStyle = {},
            onToggleOrientation = {},
            onExit = {},
            previewTimeMillis = PreviewClockTimeMillis,
            initialControlsVisible = false,
        )
    }
}

@Preview(
    name = "OLED StandBy Landscape (Analog Dial)",
    widthDp = 915,
    heightDp = 412,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
private fun MiuixOledClockAnalogLandscapePreview() {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        LyricsPlaybackOledClockScreen(
            hasTrack = true,
            title = "Bohemian Rhapsody",
            artist = "Queen",
            album = "A Night at the Opera",
            lyricDisplay = OledClockLyricDisplay(
                previous = "Is this the real life? Is this just fantasy?",
                primary = "Caught in a landslide, no escape from reality",
                secondaryLines = listOf("深陷泥沼之中，无处逃离现实"),
                next = "Open your eyes, look up to the skies and see",
            ),
            isPlaying = true,
            actions = PreviewActions,
            controller = null,
            landscape = true,
            isShortHeight = true,
            themeColorMode = OledClockThemeColorMode.DEFAULT,
            customThemeColorArgb = LyricsPlaybackOledClockPreferences.DEFAULT_CUSTOM_COLOR,
            analogClock = true,
            onToggleClockStyle = {},
            onToggleOrientation = {},
            onExit = {},
            previewTimeMillis = PreviewClockTimeMillis,
            initialControlsVisible = false,
        )
    }
}

@Preview(
    name = "OLED StandBy Landscape (Custom Color + Controls)",
    widthDp = 915,
    heightDp = 412,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
private fun MiuixOledClockCustomColorLandscapePreview() {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        LyricsPlaybackOledClockScreen(
            hasTrack = true,
            title = "夜曲",
            artist = "周杰伦",
            album = "十一月的萧邦",
            lyricDisplay = OledClockLyricDisplay(
                previous = "一群嗜血的蚂蚁被腐肉所吸引",
                primary = "为你弹奏萧邦的夜曲",
                secondaryLines = emptyList(),
                next = "纪念我死去的爱情",
            ),
            isPlaying = true,
            actions = PreviewActions,
            controller = null,
            landscape = true,
            isShortHeight = true,
            themeColorMode = OledClockThemeColorMode.CUSTOM,
            customThemeColorArgb = LyricsPlaybackOledClockPreferences.DEFAULT_CUSTOM_COLOR,
            analogClock = false,
            onToggleClockStyle = {},
            onToggleOrientation = {},
            onExit = {},
            previewTimeMillis = PreviewClockTimeMillis,
            initialControlsVisible = true,
        )
    }
}

@Preview(
    name = "OLED StandBy Portrait (Dual Secondary Japanese)",
    widthDp = 412,
    heightDp = 915,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
private fun MiuixOledClockPortraitPreview() {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        LyricsPlaybackOledClockScreen(
            hasTrack = true,
            title = "Kataomoi - From THE FIRST TAKE",
            artist = "Aimer",
            album = "Kataomoi - From THE FIRST TAKE - Single",
            lyricDisplay = OledClockLyricDisplay(
                previous = "ねぇdarlin' 夢が叶ったの",
                primary = "お似合いの言葉が見つからないよ",
                secondaryLines = listOf(
                    "o ni a i no ko to ba ga mi tsu ka ra na i yo",
                    "找不到与之相称的话语",
                ),
                next = "Darlin' 夢が叶ったの",
            ),
            isPlaying = true,
            actions = PreviewActions,
            controller = null,
            landscape = false,
            isShortHeight = false,
            themeColorMode = OledClockThemeColorMode.DEFAULT,
            customThemeColorArgb = LyricsPlaybackOledClockPreferences.DEFAULT_CUSTOM_COLOR,
            analogClock = true,
            dualSecondaryEnabled = true,
            onToggleClockStyle = {},
            onToggleOrientation = {},
            onExit = {},
            previewTimeMillis = PreviewClockTimeMillis,
            initialControlsVisible = false,
        )
    }
}

@Preview(
    name = "OLED StandBy Landscape (Dual Secondary Japanese)",
    widthDp = 915,
    heightDp = 412,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
@Composable
private fun MiuixOledClockDualSecondaryLandscapePreview() {
    MiuixTheme(colors = remember { darkColorScheme() }) {
        LyricsPlaybackOledClockScreen(
            hasTrack = true,
            title = "Kataomoi - From THE FIRST TAKE",
            artist = "Aimer",
            album = "Kataomoi - From THE FIRST TAKE - Single",
            lyricDisplay = OledClockLyricDisplay(
                previous = "ねぇdarlin' 夢が叶ったの",
                primary = "お似合いの言葉が見つからないよ",
                secondaryLines = listOf(
                    "o ni a i no ko to ba ga mi tsu ka ra na i yo",
                    "找不到与之相称的话语",
                ),
                next = "Darlin' 夢が叶ったの",
            ),
            isPlaying = true,
            actions = PreviewActions,
            controller = null,
            landscape = true,
            isShortHeight = true,
            themeColorMode = OledClockThemeColorMode.DEFAULT,
            customThemeColorArgb = LyricsPlaybackOledClockPreferences.DEFAULT_CUSTOM_COLOR,
            analogClock = true,
            dualSecondaryEnabled = true,
            onToggleClockStyle = {},
            onToggleOrientation = {},
            onExit = {},
            previewTimeMillis = PreviewClockTimeMillis,
            initialControlsVisible = false,
        )
    }
}
