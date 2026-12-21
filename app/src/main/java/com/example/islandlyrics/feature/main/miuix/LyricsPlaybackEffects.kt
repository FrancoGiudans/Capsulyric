/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.timing.TimedSidecarText
import com.example.islandlyrics.ui.overlay.model.WordProgressCalculator
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun FadingEdgeSingleLineText(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    fadeWidth: Dp = 28.dp,
) {
    var overflows by remember(text, style, textAlign) { mutableStateOf(false) }
    val effectiveTextAlign = if (overflows) TextAlign.Start else textAlign
    Text(
        text = text,
        color = color,
        style = style,
        textAlign = effectiveTextAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            val clipped = result.didOverflowWidth || result.hasVisualOverflow
            if (overflows != clipped) overflows = clipped
        },
        modifier = modifier
            .graphicsLayer {
                compositingStrategy = if (overflows) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
            .drawWithContent {
                drawContent()
                if (overflows && size.width > 0f) {
                    val fadePx = fadeWidth.toPx().coerceAtMost(size.width * 0.4f)
                    val isRtl = layoutDirection == LayoutDirection.Rtl
                    val brush = if (isRtl) {
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.Black),
                            startX = 0f,
                            endX = fadePx,
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startX = size.width - fadePx,
                            endX = size.width,
                        )
                    }
                    drawRect(brush = brush, blendMode = BlendMode.DstIn)
                }
            },
    )
}

internal fun Modifier.fadeLyricsAroundBars(top: Dp, bottom: State<Dp>, feather: Dp, bottomFeather: Dp = feather): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            if (size.height <= 0f) return@drawWithCache onDrawWithContent { drawContent() }
            val upperBar = (top.toPx() / size.height).coerceIn(0f, 1f)
            val lowerBar = (1f - bottom.value.toPx() / size.height).coerceIn(upperBar, 1f)
            val featherLimit = (lowerBar - upperBar) / 2f
            val upperEdge = (feather.toPx() / size.height).coerceIn(0f, featherLimit)
            val lowerEdge = (bottomFeather.toPx() / size.height).coerceIn(0f, featherLimit)
            val shallow = Color.Black.copy(alpha = 0.16f)
            val middle = Color.Black.copy(alpha = 0.5f)
            val deep = Color.Black.copy(alpha = 0.84f)
            val mask = Brush.verticalGradient(
                upperBar to Color.Transparent,
                upperBar + upperEdge * 0.25f to shallow,
                upperBar + upperEdge * 0.5f to middle,
                upperBar + upperEdge * 0.75f to deep,
                upperBar + upperEdge to Color.Black,
                lowerBar - lowerEdge to Color.Black,
                lowerBar - lowerEdge * 0.75f to deep,
                lowerBar - lowerEdge * 0.5f to middle,
                lowerBar - lowerEdge * 0.25f to shallow,
                lowerBar to Color.Transparent,
            )
            onDrawWithContent {
                drawContent()
                drawRect(mask, blendMode = BlendMode.DstIn)
            }
        }

@Composable
internal fun PlaybackLyricText(
    line: LyricLine,
    current: Boolean,
    position: State<Long?>,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    sweepStrength: () -> Float = { 1f },
    unsungAlpha: () -> Float = {
        1f - (1f - WordProgressCalculator.UNSUNG_ALPHA) * sweepStrength().coerceIn(0f, 1f)
    },
    autoSize: TextAutoSize? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val spans = remember(line.syllables) {
        var offset = 0
        line.syllables.orEmpty().map { syllable ->
            val start = offset
            offset += syllable.text.length
            PlaybackSweepSpan(start, offset, syllable.endTime.toDouble()) {
                WordProgressCalculator.syllableFraction(syllable, it)
            }
        }
    }
    PlaybackTimedText(
        line.text, spans, current, position, color, style, modifier, sweepStrength, unsungAlpha,
        brighten = true, autoSize = autoSize, maxLines = maxLines,
    )
}

@Composable
internal fun PlaybackSidecarText(
    text: String,
    timing: TimedSidecarText?,
    current: Boolean,
    position: State<Long?>,
    color: Color,
    style: TextStyle,
    sweepStrength: () -> Float = { 1f },
) {
    if (timing == null) {
        Text(text = text, style = style, color = color)
        return
    }
    val spans = remember(timing) {
        timing.ranges.map { range -> PlaybackSweepSpan(range.startOffset, range.endOffset, range.endMs, range::fractionAt) }
    }
    PlaybackTimedText(
        text, spans, current, position, color, style, Modifier, sweepStrength,
        unsungAlpha = { 1f - (1f - WordProgressCalculator.UNSUNG_ALPHA) * sweepStrength().coerceIn(0f, 1f) },
        brighten = false,
    )
}

@Composable
private fun PlaybackTimedText(
    text: String,
    spans: List<PlaybackSweepSpan>,
    current: Boolean,
    position: State<Long?>,
    color: Color,
    style: TextStyle,
    modifier: Modifier,
    sweepStrength: () -> Float,
    unsungAlpha: () -> Float,
    brighten: Boolean,
    autoSize: TextAutoSize? = null,
    maxLines: Int = Int.MAX_VALUE,
) {
    val timed = spans.isNotEmpty()
    val needsSweep = rememberUpdatedState(current)
    val textLayout = remember(text, style.textAlign) { mutableStateOf<TextLayoutResult?>(null) }
    val onTextLayout = remember(textLayout) { { layout: TextLayoutResult -> textLayout.value = layout } }
    val textColor = ColorProducer {
        when {
            !brighten || !needsSweep.value || color == Color.White -> color
            else -> lerpColor(color, Color.White, sweepStrength().coerceIn(0f, 1f))
        }
    }
    Text(
        text = text,
        modifier = modifier.then(if (timed) {
            Modifier.graphicsLayer {
                compositingStrategy = if (needsSweep.value) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
                .drawWithCache {
                    val layout = textLayout.value
                    val maskPaint = Paint().apply { blendMode = BlendMode.DstIn }
                    val runs = layout?.sweepRuns().orEmpty()
                    val width = runs.lastOrNull()?.let { it.distance + it.bounds.width } ?: 0f
                    val syllables = if (layout == null) emptyList() else {
                        spans.map { span ->
                            val start = runs.sweepDistance(layout, span.startOffset, width)
                            val end = runs.sweepDistance(layout, span.endOffset, width)
                            PlaybackSweepSyllable(span, start, end)
                        }
                    }
                    val endTime = spans.maxOfOrNull { it.endTime } ?: 0.0
                    val glyphCount = Character.codePointCount(text, 0, text.length).coerceAtLeast(1)
                    val feather = width / glyphCount * 1.25f
                    onDrawWithContent {
                        drawContent()
                        if (!needsSweep.value) return@onDrawWithContent
                        val strength = sweepStrength().coerceIn(0f, 1f)
                        if (strength == 0f) return@onDrawWithContent
                        val playbackMs = position.value ?: return@onDrawWithContent
                        if (width <= 0f || endTime <= 0L || playbackMs >= endTime) {
                            return@onDrawWithContent
                        }

                        // Keep one front across shaped runs, including across syllable boundaries.
                        var front = 0f
                        for (index in syllables.lastIndex downTo 0) {
                            val syllable = syllables[index]
                            val progress = syllable.span.fractionAt(playbackMs)
                            if (progress > 0f) {
                                front = lerp(syllable.start, syllable.end, progress)
                                break
                            }
                        }
                        val swept = front / width * (width + feather)
                        drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), maskPaint) }
                        drawRect(Color.White.copy(alpha = unsungAlpha().coerceIn(0f, 1f)))
                        for (run in runs) drawSweepRun(run, swept - run.distance, feather)
                        drawIntoCanvas { it.restore() }
                    }
                }
        } else {
            Modifier
        }),
        style = style,
        color = textColor,
        autoSize = autoSize,
        maxLines = maxLines,
        overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
        onTextLayout = onTextLayout.takeIf { timed },
    )
}

private data class PlaybackSweepSpan(
    val startOffset: Int,
    val endOffset: Int,
    val endTime: Double,
    val fractionAt: (Long) -> Float,
)

private data class PlaybackSweepSyllable(
    val span: PlaybackSweepSpan,
    val start: Float,
    val end: Float,
)

private data class PlaybackSweepRun(
    val start: Int,
    val end: Int,
    val path: Path,
    val bounds: Rect,
    val rtl: Boolean,
    val distance: Float,
)

private fun TextLayoutResult.sweepRuns(): List<PlaybackSweepRun> = buildList {
    var distance = 0f
    for (line in 0 until lineCount) {
        var start = getLineStart(line)
        val lineEnd = getLineEnd(line, visibleEnd = true)
        while (start < lineEnd) {
            val direction = getBidiRunDirection(start)
            var end = start + 1
            while (end < lineEnd && getBidiRunDirection(end) == direction) end++
            val path = getPathForRange(start, end)
            val bounds = path.getBounds()
            add(PlaybackSweepRun(start, end, path, bounds, direction == ResolvedTextDirection.Rtl, distance))
            distance += bounds.width
            start = end
        }
    }
}

private fun List<PlaybackSweepRun>.sweepDistance(layout: TextLayoutResult, offset: Int, width: Float): Float {
    val run = firstOrNull { offset < it.end } ?: return width
    if (offset <= run.start) return run.distance
    val glyph = layout.getBoundingBox(offset)
    val advance = if (run.rtl) run.bounds.right - glyph.right else glyph.left - run.bounds.left
    return run.distance + advance.coerceIn(0f, run.bounds.width)
}

private fun DrawScope.drawSweepRun(run: PlaybackSweepRun, swept: Float, feather: Float) {
    if (swept <= 0f || run.bounds.width <= 0f) return
    if (swept >= run.bounds.width + feather) {
        drawPath(run.path, Color.White)
        return
    }
    val startX = if (run.rtl) run.bounds.right else run.bounds.left
    val direction = if (run.rtl) -1f else 1f
    drawPath(
        run.path,
        Brush.horizontalGradient(
            colors = listOf(Color.White, Color.Transparent),
            startX = startX + direction * (swept - feather),
            endX = startX + direction * swept,
        ),
    )
}
