/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.ui.miuix

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun HyperOsMediaSeekBar(
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    activeColor: Color = MiuixTheme.colorScheme.onSurface,
    trackColor: Color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.22f),
    interactingActiveColor: Color = activeColor,
    interactingTrackColor: Color = trackColor,
    idleHeight: Dp = 6.dp,
    activeHeight: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    var isInteracting by remember { mutableStateOf(false) }

    val trackHeight by animateDpAsState(
        targetValue = if (isInteracting) activeHeight else idleHeight,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "seekTrackHeight",
    )
    val animatedActiveColor by animateColorAsState(
        targetValue = if (isInteracting) interactingActiveColor else activeColor,
        animationSpec = tween(150),
        label = "seekActiveColor",
    )
    val animatedTrackColor by animateColorAsState(
        targetValue = if (isInteracting) interactingTrackColor else trackColor,
        animationSpec = tween(150),
        label = "seekTrackColor",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(enabled, isRtl) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isInteracting = true
                    val widthPx = size.width.coerceAtLeast(1).toFloat()
                    val downRaw = (down.position.x / widthPx).coerceIn(0f, 1f)
                    val downFraction = if (isRtl) 1f - downRaw else downRaw
                    currentOnValueChange(downFraction)
                    var lastEdge = when {
                        downFraction <= 0f -> -1
                        downFraction >= 1f -> 1
                        else -> 0
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed()) {
                                change.consume()
                                break
                            }
                            if (change.isConsumed) break
                            change.consume()
                            val raw = (change.position.x / widthPx).coerceIn(0f, 1f)
                            val fraction = if (isRtl) 1f - raw else raw
                            val newEdge = when {
                                fraction <= 0f -> -1
                                fraction >= 1f -> 1
                                else -> 0
                            }
                            if (newEdge != 0 && newEdge != lastEdge) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            lastEdge = newEdge
                            currentOnValueChange(fraction)
                        }
                    } finally {
                        isInteracting = false
                        currentOnValueChangeFinished()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackH = trackHeight.toPx()
            val topY = (size.height - trackH) / 2f
            val corner = CornerRadius(trackH / 2f, trackH / 2f)

            drawRoundRect(
                color = animatedTrackColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackH),
                cornerRadius = corner,
            )

            val clamped = value.coerceIn(0f, 1f)
            val fillWidth = (trackH + (size.width - trackH) * clamped).coerceIn(trackH, size.width)
            val fillLeft = if (isRtl) size.width - fillWidth else 0f
            drawRoundRect(
                color = animatedActiveColor,
                topLeft = Offset(fillLeft, topY),
                size = Size(fillWidth, trackH),
                cornerRadius = corner,
            )
        }
    }
}
