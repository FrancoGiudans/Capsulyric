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

package com.example.islandlyrics.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import com.example.islandlyrics.ui.theme.material.LocalMaterialExpressiveActive
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEvent.Companion.EDGE_LEFT
import androidx.compose.ui.platform.LocalContext
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.example.islandlyrics.core.settings.AppPreferences

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> PageStackHost(
    stack: List<T>,
    onPop: () -> Unit,
    backdropColor: Color,
    modifier: Modifier = Modifier,
    key: (T) -> Any = { it as Any },
    useMiuixNavForDefault: Boolean = false,
    pageExpansion: (T) -> PageExpansion? = { null },
    backgroundContent: @Composable BoxScope.() -> Unit,
    pageContent: @Composable BoxScope.(T) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember {
        AppPreferences.of(context)
    }
    val target = stack.toList()
    var displayedStack by remember { mutableStateOf(target) }
    val targetKeys = target.map(key)
    val currentOnPop by rememberUpdatedState(onPop)
    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)
    var latestGesture by remember { mutableStateOf<NavigationEvent?>(null) }
    var backStartProgress by remember { mutableStateOf<Float?>(null) }
    val completingBackPop = backStartProgress != null
    val predictiveBackEnabled = rememberPredictiveBackEnabledState(prefs)
    val animationMode = rememberPredictiveBackAnimationModeState(prefs)
    val animationStyle = rememberPredictiveBackAnimationStyleState(prefs)
    val useExpressiveMotion = LocalMaterialExpressiveActive.current
    val spatialMotionSpec = if (useExpressiveMotion) {
        MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    } else {
        null
    }

    if (useMiuixNavForDefault && predictiveBackEnabled && animationMode == PredictiveBackAnimationMode.PageSpecific) {
        MiuixNavPageStackHost(
            stack = stack,
            onPop = onPop,
            backdropColor = backdropColor,
            modifier = modifier,
            key = key,
            pageExpansion = pageExpansion,
            backgroundContent = backgroundContent,
            pageContent = pageContent,
        )
        return
    }

    val useConsistentAnimation = predictiveBackEnabled && animationMode == PredictiveBackAnimationMode.Consistent
    val transitionState = navEventState.transitionState
    val gestureState = if (predictiveBackEnabled && !completingBackPop && displayedStack.size <= target.size) {
        transitionState as? NavigationEventTransitionState.InProgress
    } else {
        null
    }
    val gestureProgress = gestureState?.latestEvent?.progress ?: 0f
    if (gestureState != null) {
        // Keep the progress and edge from the same rendered frame, even when the dispatcher goes idle.
        SideEffect { latestGesture = gestureState.latestEvent }
    }

    // The first frame after release is composed before the animation coroutine starts.
    val transitionProgress = remember(backStartProgress) { Animatable(backStartProgress ?: 1f) }

    // Only this effect drives the animation. A second back must not cancel a running pop.
    LaunchedEffect(targetKeys, backStartProgress) {
        // A layout change can replace the pages underneath the top page.
        // Only a shared prefix represents a push or a pop.
        val commonSize = minOf(target.size, displayedStack.size)
        val samePrefix = (0 until commonSize).all { key(displayedStack[it]) == targetKeys[it] }
        if (samePrefix && target.size > displayedStack.size) {
            displayedStack = target
            transitionProgress.snapTo(0f)
            transitionProgress.animateTo(
                targetValue = 1f,
                animationSpec = spatialMotionSpec ?: pageStackTween(durationMillis = 430)
            )
        } else {
            if (samePrefix && target.size < displayedStack.size) {
                transitionProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spatialMotionSpec ?: pageStackTween(durationMillis = 380)
                )
            }
            // Replace the entire stack, also finishing a cancelled pop back to the same keys.
            displayedStack = target
            transitionProgress.snapTo(1f)
        }
        if (completingBackPop) {
            backStartProgress = null
            latestGesture = null
        }
    }

    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = target.isNotEmpty(),
        onBackCancelled = {
            if (backStartProgress == null) latestGesture = null
        },
        onBackCompleted = {
            if (backStartProgress == null && displayedStack.size <= target.size) {
                backStartProgress = if (predictiveBackEnabled) {
                    (1f - (latestGesture?.progress ?: 0f)).coerceIn(0f, 1f)
                } else {
                    1f
                }
                currentOnPop()
            }
        }
    )

    val topCoverProgress = if (gestureState != null) {
        1f - gestureProgress
    } else {
        transitionProgress.value
    }.coerceIn(0f, 1f)
    val depth = displayedStack.size
    val topExpansion = displayedStack.lastOrNull()?.let(pageExpansion)
    val gestureEdge = gestureState?.latestEvent?.swipeEdge ?: latestGesture?.swipeEdge ?: EDGE_LEFT
    val transitionDirection = predictiveBackExitDirection(gestureEdge == EDGE_LEFT)
    val pageStackDirection = 1f

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(backdropColor)
    ) {
        PageStackLayer(
            zIndex = 0f,
            coverProgress = if (depth == 1) topCoverProgress else if (depth > 1) 1f else 0f,
            isUnderlay = depth > 0,
            keepUnderlayInPlace = depth == 1 && topExpansion != null,
            backdropColor = backdropColor,
            usePredictiveAnimation = useConsistentAnimation,
            animationStyle = animationStyle,
            direction = if (depth == 1 && (gestureState != null || completingBackPop)) {
                transitionDirection
            } else {
                pageStackDirection
            },
            isGestureActive = gestureState != null,
            gestureProgress = gestureProgress,
            dismissProgress = if (depth == 1) 1f - topCoverProgress else 0f
        ) {
            backgroundContent()
        }

        displayedStack.forEachIndexed { index, page ->
            val isTop = index == depth - 1
            val isImmediateUnderlay = index == depth - 2
            val pageProgress = when {
                isTop -> topCoverProgress
                isImmediateUnderlay -> topCoverProgress
                index < depth - 2 -> 1f
                else -> 1f
            }

            PageStackLayer(
                zIndex = (index + 1).toFloat(),
                coverProgress = pageProgress,
                isTop = isTop,
                isUnderlay = isImmediateUnderlay,
                isHiddenBelowUnderlay = index < depth - 2,
                expansion = topExpansion.takeIf { isTop },
                keepUnderlayInPlace = isImmediateUnderlay && topExpansion != null,
                backdropColor = backdropColor,
                usePredictiveAnimation = useConsistentAnimation,
                animationStyle = animationStyle,
                direction = if ((isTop || isImmediateUnderlay) && (gestureState != null || completingBackPop)) {
                    transitionDirection
                } else {
                    pageStackDirection
                },
                isGestureActive = isTop && gestureState != null,
                gestureProgress = if (isTop) gestureProgress else 0f,
                dismissProgress = 1f - pageProgress
            ) {
                androidx.compose.runtime.key(key(page)) { pageContent(page) }
            }
        }
    }
}

@Composable
private fun PageStackLayer(
    zIndex: Float,
    coverProgress: Float,
    isTop: Boolean = false,
    isUnderlay: Boolean = false,
    isHiddenBelowUnderlay: Boolean = false,
    expansion: PageExpansion? = null,
    keepUnderlayInPlace: Boolean = false,
    backdropColor: Color,
    usePredictiveAnimation: Boolean,
    animationStyle: PredictiveBackAnimationStyle,
    direction: Float,
    isGestureActive: Boolean,
    gestureProgress: Float,
    dismissProgress: Float,
    content: @Composable BoxScope.() -> Unit,
) {
    val progress = { coverProgress }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(zIndex)
            .graphicsLayer {
                when {
                    expansion != null || keepUnderlayInPlace -> Unit
                    isTop -> {
                        if (!usePredictiveAnimation) {
                            val width = size.width
                            translationX = width * (1f - coverProgress)
                            alpha = 0.96f + 0.04f * coverProgress
                        } else if (isGestureActive) {
                            applyPredictiveBackFrontTransform(
                                style = animationStyle,
                                progress = gestureProgress,
                                direction = direction
                            )
                        } else {
                            val progress = 1f - coverProgress
                            applyPredictiveBackFrontTransform(
                                style = animationStyle,
                                progress = progress,
                                direction = direction
                            )
                        }
                    }
                    isUnderlay -> {
                        if (usePredictiveAnimation) {
                            applyPredictiveBackUnderlayTransform(
                                style = animationStyle,
                                dismissProgress = dismissProgress,
                                direction = direction
                            )
                        } else {
                            val width = size.width
                            translationX = -width * 0.105f * coverProgress
                            val scale = 1f - 0.035f * coverProgress
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - 0.04f * coverProgress
                        }
                    }
                    isHiddenBelowUnderlay -> {
                        alpha = 0f
                    }
                }
            }
            .then(if (expansion != null) Modifier.expandFrom(expansion, progress) else Modifier.background(backdropColor))
    ) {
        if (expansion != null) {
            CompositionLocalProvider(LocalPageExpansionProgress provides progress) { content() }
        } else {
            content()
        }
        if (isUnderlay && !keepUnderlayInPlace && coverProgress > 0f) {
            val scrimAlpha = if (usePredictiveAnimation) {
                predictiveBackUnderlayScrimAlpha(dismissProgress)
            } else {
                0.06f * coverProgress
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
            )
        }
    }
}

private fun pageStackTween(durationMillis: Int) = tween<Float>(
    durationMillis = durationMillis,
    easing = FastOutSlowInEasing
)
