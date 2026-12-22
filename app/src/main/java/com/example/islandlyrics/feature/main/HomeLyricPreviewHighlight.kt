/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main

import android.media.session.PlaybackState
import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import com.example.islandlyrics.ui.overlay.floating.isFullySung
import com.example.islandlyrics.ui.overlay.floating.toLyricsClock
import com.example.islandlyrics.ui.overlay.model.LyricPresentation
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.ui.overlay.model.WordProgressCalculator
import com.example.islandlyrics.ui.overlay.model.forSecondary
import kotlinx.coroutines.delay

private const val LyricHighlightIntervalMs = 33L

internal data class HighlightedLyricPreviewState(
    val annotated: AnnotatedString,
    val primaryText: AnnotatedString,
    val secondaryText: AnnotatedString?,
    val primaryProgress: LyricPresentation.WordProgress?,
    val secondaryProgress: LyricPresentation.WordProgress?,
)

@Composable
internal fun rememberHighlightedLyricPreview(
    preview: HomeLyricPreviewDisplay.Preview,
    wordLine: LyricLine?,
    color: Color,
    playbackState: PlaybackState?,
    fallbackPositionMs: Long?,
    sidecarTimings: LineSidecarTimings? = null,
): AnnotatedString = rememberHighlightedLyricPreviewState(
    preview = preview,
    wordLine = wordLine,
    color = color,
    playbackState = playbackState,
    fallbackPositionMs = fallbackPositionMs,
    sidecarTimings = sidecarTimings,
).annotated

@Composable
internal fun rememberHighlightedLyricPreviewState(
    preview: HomeLyricPreviewDisplay.Preview,
    wordLine: LyricLine?,
    color: Color,
    playbackState: PlaybackState?,
    fallbackPositionMs: Long?,
    sidecarTimings: LineSidecarTimings? = null,
): HighlightedLyricPreviewState {
    val line = wordLine?.takeIf {
        !it.syllables.isNullOrEmpty() && preview.primary == it.text
    }
    val shared = line?.sharedTranslation?.takeIf {
        preview.secondary?.mode == SecondaryTextMode.TRANSLATION && preview.secondary.text == it.text
    }
    val secondary = remember(shared ?: line, preview.secondary) {
        line?.let { preview.secondary?.let { text -> sidecarTimings?.forSecondary(text.mode, text.text) } }
    }
    val clock = if (line != null) {
        remember(playbackState, fallbackPositionMs) {
            playbackState.toLyricsClock(fallbackPositionMs)
        }
    } else {
        null
    }
    val positionMs = if (line != null && clock != null) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val endTime = remember(line, secondary) {
            maxOf(line.syllables.orEmpty().maxOf { it.endTime }, kotlin.math.ceil(secondary?.endMs ?: 0.0).toLong())
        }
        var position by remember(line, clock) {
            mutableLongStateOf(clock.positionAt(SystemClock.elapsedRealtime()))
        }
        LaunchedEffect(line, clock, lifecycle, endTime) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                do {
                    position = clock.positionAt(SystemClock.elapsedRealtime())
                    if (clock.speed <= 0f || position >= endTime) break
                    delay(LyricHighlightIntervalMs)
                } while (true)
            }
        }
        position
    } else {
        null
    }

    val progress = remember(line, positionMs) {
        if (line == null || positionMs == null) null
        else WordProgressCalculator.compute(line.text, line.startTime, line.endTime, line.syllables, positionMs)
    }
    val secondaryProgress = remember(secondary, positionMs) {
        if (secondary == null || positionMs == null) null else WordProgressCalculator.compute(secondary, positionMs)
    }
    val gapProgress = preview.gapProgress?.let {
        animateFloatAsState(it, tween(250, easing = LinearEasing), label = "Lyric gap").value
    }
    val annotated = remember(preview, progress, color, secondaryProgress, gapProgress) {
        highlightLyricPreview(preview, progress, color, secondaryProgress, gapProgress)
    }
    return remember(preview, annotated, progress, secondaryProgress) {
        HighlightedLyricPreviewState(
            annotated = annotated,
            primaryText = annotated.subSequence(0, preview.primary.length),
            secondaryText = preview.secondaryText?.let {
                annotated.subSequence(preview.primary.length + 1, annotated.length)
            },
            primaryProgress = progress,
            secondaryProgress = secondaryProgress,
        )
    }
}

internal fun activeWordAnchorChar(
    progress: LyricPresentation.WordProgress?,
    textLength: Int,
): Float? {
    if (progress == null || textLength <= 0) return null
    if (progress.syllables.isEmpty()) {
        return progress.lineProgress.coerceIn(0f, 1f) * textLength
    }
    var previousEnd = 0
    for (syllable in progress.syllables) {
        val start = syllable.charStart.coerceIn(0, textLength)
        val end = syllable.charEnd.coerceIn(start, textLength)
        if (syllable.progress < 1f) {
            return if (syllable.progress > 0f) {
                start + (end - start) * syllable.progress
            } else {
                previousEnd.toFloat()
            }
        }
        previousEnd = end
    }
    return textLength.toFloat()
}

internal fun computeWordFollowScrollOffset(
    activeX: Float,
    viewportWidth: Float,
    contentWidth: Float,
    anchorFraction: Float = 0.42f,
): Float {
    if (contentWidth <= viewportWidth || viewportWidth <= 0f) return 0f
    val maxScroll = (contentWidth - viewportWidth).coerceAtLeast(0f)
    return (activeX - viewportWidth * anchorFraction).coerceIn(0f, maxScroll)
}

internal fun highlightLyricPreview(
    preview: HomeLyricPreviewDisplay.Preview,
    progress: LyricPresentation.WordProgress?,
    color: Color,
    secondaryProgress: LyricPresentation.WordProgress? = null,
    gapProgress: Float? = preview.gapProgress,
): AnnotatedString = buildAnnotatedString {
    if (gapProgress == null) {
        appendHighlightedLyric(preview.primary, progress, color)
    } else {
        append(preview.primary)
        repeat(3) { index ->
            val light = (gapProgress * 3f - index).coerceIn(0f, 1f)
            val dotColor = color.copy(alpha = color.alpha * (0.28f + 0.72f * light))
            addStyle(SpanStyle(color = dotColor), index * 2, index * 2 + 1)
        }
    }
    val unsungColor = color.copy(alpha = color.alpha * WordProgressCalculator.UNSUNG_ALPHA)
    preview.secondaryText?.let { text ->
        append('\n')
        val start = length
        if (preview.secondary?.mode == SecondaryTextMode.NEXT_LYRIC) {
            append(text)
            addStyle(SpanStyle(color = unsungColor), start, length)
        } else {
            appendHighlightedLyric(text, secondaryProgress, color)
        }
    }
}

private fun AnnotatedString.Builder.appendHighlightedLyric(
    text: String,
    progress: LyricPresentation.WordProgress?,
    color: Color,
) {
    val offset = length
    append(text)
    if (progress != null && !progress.isFullySung()) {
        var lastEnd = 0
        for (syllable in progress.syllables) {
            val start = syllable.charStart.coerceIn(0, text.length)
            val end = syllable.charEnd.coerceIn(start, text.length)
            if (start == end) continue
            val alpha = WordProgressCalculator.highlightAlpha(syllable.progress)
            addStyle(SpanStyle(color = color.copy(alpha = color.alpha * alpha)), offset + start, offset + end)
            lastEnd = end
        }
        if (lastEnd < text.length) {
            val unsungColor = color.copy(alpha = color.alpha * WordProgressCalculator.UNSUNG_ALPHA)
            addStyle(SpanStyle(color = unsungColor), offset + lastEnd, length)
        }
    }
}
