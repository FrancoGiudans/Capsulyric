/*
 * This file is part of Capsulyric (IslandLyrics).
 * Portions of this file are derived from or based on compose-miuix-ui/miuix
 * (https://github.com/compose-miuix-ui/miuix), version 0.9.4.
 *
 * Original: Copyright 2025, compose-miuix-ui contributors
 * Original license: Apache License 2.0 (full text: LICENSES/Apache-2.0.txt)
 *
 * Upstream source: OverlayBottomSheet (miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/overlay/OverlayBottomSheet.kt) and miuix-blur
 *
 * Modifications by FrancoGiudans for Capsulyric (IslandLyrics):
 *   - Added blur backdrop and adjusted default sizes/colors while keeping the OverlayBottomSheet API surface.
 */

/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of IslandLyrics.
 *
 * IslandLyrics is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * IslandLyrics is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with IslandLyrics. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.islandlyrics.ui.miuix.blur

import android.os.Build
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.OnBackInvokedDefaultInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.example.islandlyrics.core.settings.MiuixMaterialStyle
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.DialogLayout
import kotlin.coroutines.cancellation.CancellationException
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import kotlin.math.abs

/**
 * A Miuix-styled bottom sheet with optional MIUIX texture blur.
 *
 * Drop-in wrapper around [top.yukonga.miuix.kmp.overlay.OverlayBottomSheet]'s
 * API, rendered inside a [Dialog] the same way as [MiuixBlurDialog]. When a
 * blur backdrop is available (i.e. the sheet is hosted inside
 * [MiuixBlurScaffold] with blur enabled) the panel is drawn with a frosted
 * MIUIX texture blur; otherwise it falls back to the plain surface color.
 *
 * Behaviour follows the upstream bottom sheet:
 * - Slides up from the bottom and adapts its height to the content.
 * - Supports drag-to-dismiss via the drag handle and nested scroll, plus the
 *   predictive back gesture when [allowDismiss] is true.
 * - [LocalDismissState] is provided inside [content], [startAction] and
 *   [endAction] so inner composables can request dismissal.
 *
 * @param show Whether the bottom sheet is shown.
 * @param modifier Modifier applied to the bottom sheet panel.
 * @param title Optional title displayed in the sheet header.
 * @param startAction Optional composable displayed at the start of the header.
 * @param endAction Optional composable displayed at the end of the header.
 * @param enableWindowDim Whether to dim the window behind the sheet.
 * @param cornerRadius Corner radius of the top corners of the sheet.
 * @param sheetMaxWidth Maximum width of the sheet.
 * @param onDismissRequest Called when the user requests dismissal.
 * @param onDismissFinished Invoked after the hide animation completes; not
 *   invoked if the hide is cancelled mid-flight.
 * @param outsideMargin Margin outside the sheet.
 * @param insideMargin Margin inside the sheet.
 * @param defaultWindowInsetsPadding Whether to apply default window insets padding.
 * @param dragHandleColor Color of the drag handle.
 * @param allowDismiss Whether to allow dismissing the sheet via drag or back gesture.
 * @param enableNestedScroll Whether to enable nested scrolling for the content.
 * @param renderInRootScaffold Kept for API compatibility with
 *   [top.yukonga.miuix.kmp.overlay.OverlayBottomSheet]; this implementation
 *   always renders in a dedicated window.
 * @param content The content of the bottom sheet. The content area is already vertically
 *   scrollable (drag handle and title stay fixed); avoid nesting another vertically scrollable
 *   container (e.g. LazyColumn) as the root of [content].
 */
@Composable
fun MiuixBlurBottomSheet(
    show: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    enableWindowDim: Boolean = true,
    cornerRadius: Dp = 28.dp,
    sheetMaxWidth: Dp = 420.dp,
    onDismissRequest: (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    outsideMargin: DpSize = DpSize(0.dp, 0.dp),
    insideMargin: DpSize = DpSize(24.dp, 18.dp),
    defaultWindowInsetsPadding: Boolean = true,
    dragHandleColor: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.2f),
    allowDismiss: Boolean = true,
    enableNestedScroll: Boolean = true,
    renderInRootScaffold: Boolean = true,
    content: @Composable () -> Unit,
) {
    val backdrop = if (renderInRootScaffold) {
        LocalMiuixRootBackdrop.current ?: LocalMiuixBlurBackdrop.current
    } else {
        LocalMiuixBlurBackdrop.current
    }
    val blurEnabled = LocalMiuixBlurEnabled.current
    val materialStyle = LocalMiuixMaterialStyle.current
    val shouldUseBlur = blurEnabled && backdrop != null
    val useSoftGlass = isMiuixSoftGlassEnabled() && backdrop != null && isRuntimeShaderSupported()
    val edgeHighlightPref = LocalMiuixBlurEdgeHighlightEnabled.current
    val popupHostAvailable = LocalMiuixPopupHostAvailable.current
    val colorScheme = MiuixTheme.colorScheme
    val textStyles = MiuixTheme.textStyles
    val callerContentColor = LocalContentColor.current
    val windowDimmingColor = if (useSoftGlass) GlassBottomSheetDefaults.ScrimColor else colorScheme.windowDimming
    val panelColor = colorScheme.surface
    val isLightPanel = panelColor.luminance() > 0.5f
    val sheetContentColors = if (isLightPanel) {
        val secondaryVariant = lerp(panelColor, Color.Black, 0.08f)
        colorScheme.copy(
            secondaryVariant = secondaryVariant,
            disabledSecondaryVariant = secondaryVariant.copy(alpha = 0.72f)
        )
    } else {
        colorScheme
    }
    val borderAlpha = MiuixBlurStyleDefaults.BottomSheetBorderAlpha
    val borderColor = if (isLightPanel) {
        colorScheme.onPrimary
    } else {
        colorScheme.onSurface
    }.copy(alpha = borderAlpha)

    val windowInfo = LocalWindowInfo.current
    val effectiveSheetMaxWidth = remember(sheetMaxWidth, windowInfo.containerDpSize.width) {
        if (sheetMaxWidth == 420.dp && windowInfo.containerDpSize.width >= 600.dp) {
            520.dp
        } else {
            sheetMaxWidth
        }
    }

    MiuixBlurBottomSheetContent(
        show = show,
        modifier = modifier,
        title = title,
        startAction = startAction,
        endAction = endAction,
        enableWindowDim = enableWindowDim,
        cornerRadius = cornerRadius,
        sheetMaxWidth = effectiveSheetMaxWidth,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        outsideMargin = outsideMargin,
        insideMargin = insideMargin,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        dragHandleColor = dragHandleColor,
        allowDismiss = allowDismiss,
        enableNestedScroll = enableNestedScroll,
        renderInRootScaffold = renderInRootScaffold,
        popupHostAvailable = popupHostAvailable,
        panelColor = panelColor,
        windowDimmingColor = windowDimmingColor,
        shouldUseBlur = shouldUseBlur,
        useSoftGlass = useSoftGlass,
        blurEnabled = blurEnabled,
        materialStyle = materialStyle,
        edgeHighlightPref = edgeHighlightPref,
        backdrop = backdrop,
        borderColor = borderColor,
        sheetContentColors = sheetContentColors,
        textStyles = textStyles,
        callerContentColor = callerContentColor,
        content = content,
    )
}

@Suppress("ktlint:compose:modifier-not-used-at-root")
@Composable
private fun MiuixBlurBottomSheetContent(
    show: Boolean,
    modifier: Modifier,
    title: String?,
    startAction: @Composable (() -> Unit)?,
    endAction: @Composable (() -> Unit)?,
    enableWindowDim: Boolean,
    cornerRadius: Dp,
    sheetMaxWidth: Dp,
    onDismissRequest: (() -> Unit)?,
    onDismissFinished: (() -> Unit)?,
    outsideMargin: DpSize,
    insideMargin: DpSize,
    defaultWindowInsetsPadding: Boolean,
    dragHandleColor: Color,
    allowDismiss: Boolean,
    enableNestedScroll: Boolean,
    renderInRootScaffold: Boolean,
    popupHostAvailable: Boolean,
    panelColor: Color,
    windowDimmingColor: Color,
    shouldUseBlur: Boolean,
    useSoftGlass: Boolean,
    blurEnabled: Boolean,
    materialStyle: MiuixMaterialStyle,
    edgeHighlightPref: Boolean,
    backdrop: Backdrop?,
    borderColor: Color,
    sheetContentColors: Colors,
    textStyles: TextStyles,
    callerContentColor: Color,
    content: @Composable () -> Unit,
) {
    val animationProgress = remember { Animatable(0f, visibilityThreshold = 0.0001f) }
    val dragOffsetY = remember { Animatable(0f) }
    val currentOnDismissFinished by rememberUpdatedState(onDismissFinished)
    val internalVisible = remember { mutableStateOf(false) }

    LaunchedEffect(show) {
        if (show) {
            internalVisible.value = true
            dragOffsetY.snapTo(0f)
            animationProgress.animateTo(
                targetValue = 1f,
                animationSpec = folmeSpring(damping = 0.9f, response = 0.38f),
            )
        } else {
            if (!internalVisible.value) return@LaunchedEffect
            if (dragOffsetY.value > 0f) {
                // Sheet already dragged off-screen — snap immediately
                animationProgress.snapTo(0f)
            } else {
                // Button/back dismiss — animate normally
                animationProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = folmeSpring(damping = 0.9f, response = 0.38f),
                )
            }
            internalVisible.value = false
            currentOnDismissFinished?.invoke()
        }
    }

    if (!show && !internalVisible.value) return

    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val coroutineScope = rememberCoroutineScope()
    val sheetHeightPx = remember { mutableIntStateOf(0) }
    val dimAlpha = remember { mutableFloatStateOf(1f) }
    val dragSnapChannel = remember { Channel<Float>(capacity = Channel.CONFLATED) }
    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)

    val requestDismiss: () -> Unit = remember {
        { currentOnDismissRequest?.invoke() }
    }

    val resetGesture: suspend () -> Unit = {
        dragOffsetY.animateTo(0f, animationSpec = tween(durationMillis = 150))
        animate(dimAlpha.floatValue, 1f, animationSpec = tween(durationMillis = 150)) { value, _ ->
            dimAlpha.floatValue = value
        }
    }

    LaunchedEffect(dragOffsetY) {
        for (target in dragSnapChannel) dragOffsetY.snapTo(target)
    }

    val hostContent: @Composable (includeFallbackPopupHost: Boolean) -> Unit = { includeFallbackPopupHost ->
        val navEventState = rememberNavigationEventState(NavigationEventInfo.None)

        NavigationBackHandler(
            state = navEventState,
            isBackEnabled = show,
            onBackCancelled = { coroutineScope.launch { resetGesture() } },
            onBackCompleted = {
                if (allowDismiss) {
                    coroutineScope.launch {
                        val windowHeightPx = with(density) { windowInfo.containerDpSize.height.toPx() }
                        animateBlurSheetDismissOffScreen(
                            dragOffsetY = dragOffsetY,
                            sheetHeightPx = sheetHeightPx.intValue,
                            windowHeightPx = windowHeightPx,
                            dimAlpha = dimAlpha,
                        ) {
                            requestDismiss()
                        }
                    }
                } else {
                    coroutineScope.launch { resetGesture() }
                }
            },
        )

        LaunchedEffect(allowDismiss) {
            // Collect inside a single coroutine so the per-frame `transitionState` ticks during a
            // back gesture do not cancel/relaunch the LaunchedEffect on every progress update.
            snapshotFlow { navEventState.transitionState }
                .collect { transitionState ->
                    if (
                        transitionState is NavigationEventTransitionState.InProgress &&
                        transitionState.direction == NavigationEventTransitionState.TRANSITIONING_BACK
                    ) {
                        val maxOffset = if (sheetHeightPx.intValue > 0) sheetHeightPx.intValue.toFloat() else 500f
                        val offset = transitionState.latestEvent.progress * maxOffset
                        val finalOffset = if (!allowDismiss) offset * 0.1f else offset
                        dragSnapChannel.trySend(finalOffset)
                        if (allowDismiss) dimAlpha.floatValue = 1f - transitionState.latestEvent.progress
                    }
                }
        }

        CompositionLocalProvider(
            LocalMiuixBlurBackdrop provides backdrop,
            LocalMiuixBlurEnabled provides blurEnabled,
            LocalMiuixMaterialStyle provides materialStyle,
            LocalMiuixBlurEdgeHighlightEnabled provides edgeHighlightPref,
            LocalContentColor provides callerContentColor,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (enableWindowDim) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawRect(
                                    windowDimmingColor.copy(
                                        alpha = windowDimmingColor.alpha * dimAlpha.floatValue * animationProgress.value
                                    )
                                )
                            },
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (defaultWindowInsetsPadding) {
                                Modifier.windowInsetsPadding(
                                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                                )
                            } else {
                                Modifier
                            }
                        )
                        // Key on `allowDismiss` so the gesture coroutine restarts with the latest closure
                        // when the consumer toggles it; otherwise the in-flight detector keeps the stale value.
                        .pointerInput(allowDismiss) {
                            detectTapGestures(
                                onTap = {
                                    if (allowDismiss) {
                                        requestDismiss()
                                    }
                                },
                            )
                        }
                        .semantics {
                            if (allowDismiss) {
                                onClick(label = "Dismiss") {
                                    requestDismiss()
                                    true
                                }
                            }
                        },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val sheetModifier = modifier.graphicsLayer {
                        val progress = animationProgress.value
                        val currentHeight = sheetHeightPx.intValue.toFloat()
                        val windowHeightPx = with(density) { windowInfo.containerDpSize.height.toPx() }
                        val baseOffset = if (currentHeight > 0) currentHeight else windowHeightPx
                        translationY = baseOffset * (1f - progress) + dragOffsetY.value
                    }

                    BlurBottomSheetPanel(
                        title = title,
                        startAction = startAction,
                        endAction = endAction,
                        cornerRadius = cornerRadius,
                        sheetMaxWidth = sheetMaxWidth,
                        outsideMargin = outsideMargin,
                        insideMargin = insideMargin,
                        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                        dragHandleColor = dragHandleColor,
                        allowDismiss = allowDismiss,
                        enableNestedScroll = enableNestedScroll,
                        panelColor = panelColor,
                        shouldUseBlur = shouldUseBlur,
                        useSoftGlass = useSoftGlass,
                        backdrop = backdrop,
                        borderColor = borderColor,
                        sheetContentColors = sheetContentColors,
                        textStyles = textStyles,
                        sheetHeightPx = sheetHeightPx,
                        dragOffsetY = dragOffsetY,
                        dimAlpha = dimAlpha,
                        dragSnapChannel = dragSnapChannel,
                        onDismissRequest = {
                            if (allowDismiss) {
                                requestDismiss()
                            }
                        },
                        dismissState = requestDismiss,
                        modifier = sheetModifier,
                        content = content,
                    )
                }
                if (includeFallbackPopupHost) {
                    MiuixPopupHost()
                }
            }
        }
    }

    if (popupHostAvailable) {
        val visibleState = remember { mutableStateOf(false) }
        visibleState.value = show || internalVisible.value
        DialogLayout(
            visible = visibleState,
            enableWindowDim = false,
            enterTransition = EnterTransition.None,
            exitTransition = ExitTransition.None,
            enableAutoLargeScreen = false,
            renderInRootScaffold = renderInRootScaffold,
        ) {
            hostContent(false)
        }
    } else {
        Dialog(
            onDismissRequest = { currentOnDismissRequest?.invoke() },
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = true,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val dialogView = LocalView.current
            val dialogDispatcher = remember { NavigationEventDispatcher() }
            val dialogDispatcherOwner = remember(dialogDispatcher) {
                object : NavigationEventDispatcherOwner {
                    override val navigationEventDispatcher = dialogDispatcher
                }
            }
            DisposableEffect(dialogView) {
                if (Build.VERSION.SDK_INT >= 33) {
                    val backDispatcher = dialogView.findOnBackInvokedDispatcher()
                    if (backDispatcher != null) {
                        val input = OnBackInvokedDefaultInput(backDispatcher)
                        dialogDispatcher.addInput(input)
                        onDispose { dialogDispatcher.removeInput(input) }
                    } else {
                        onDispose { }
                    }
                } else {
                    onDispose { }
                }
            }

            CompositionLocalProvider(
                LocalNavigationEventDispatcherOwner provides dialogDispatcherOwner
            ) {
                hostContent(true)
            }
        }
    }
}

@Suppress("ktlint:compose:modifier-not-used-at-root")
@Composable
private fun BlurBottomSheetPanel(
    title: String?,
    startAction: @Composable (() -> Unit)?,
    endAction: @Composable (() -> Unit)?,
    cornerRadius: Dp,
    sheetMaxWidth: Dp,
    outsideMargin: DpSize,
    insideMargin: DpSize,
    defaultWindowInsetsPadding: Boolean,
    dragHandleColor: Color,
    allowDismiss: Boolean,
    enableNestedScroll: Boolean,
    panelColor: Color,
    shouldUseBlur: Boolean,
    useSoftGlass: Boolean,
    backdrop: Backdrop?,
    borderColor: Color,
    sheetContentColors: Colors,
    textStyles: TextStyles,
    sheetHeightPx: MutableIntState,
    dragOffsetY: Animatable<Float, *>,
    dimAlpha: MutableFloatState,
    dragSnapChannel: Channel<Float>,
    onDismissRequest: (() -> Unit)?,
    dismissState: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val windowInfo = LocalWindowInfo.current
    val windowHeight = windowInfo.containerDpSize.height
    // Do NOT use windowHeight as a remember key — IME resize would recreate handlers and trigger dismiss.
    val currentWindowHeight by rememberUpdatedState(windowHeight)
    val coroutineScope = rememberCoroutineScope()
    val contentScrollState = rememberScrollState()

    val settlingJob = remember { mutableStateOf<Job?>(null) }
    val isSettling = remember { mutableStateOf(false) }

    val statusBars = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val captionBar = WindowInsets.captionBar.asPaddingValues().calculateTopPadding()
    val displayCutout = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    val topInset = maxOf(statusBars, captionBar, displayCutout)

    val calculateNewOffset = remember(allowDismiss) {
        { current: Float, delta: Float ->
            val newOffset = current + delta
            if (newOffset < 0) {
                val dampingFactor = 0.1f
                (current + delta * dampingFactor).coerceAtMost(0f)
            } else if (newOffset >= 0 && !allowDismiss) {
                val dampingFactor = 0.1f
                val dampedAmount = if (delta > 0) delta * dampingFactor else delta
                (current + dampedAmount).coerceAtLeast(0f)
            } else {
                newOffset
            }
        }
    }

    val updateDimAlpha = remember(allowDismiss) {
        { offset: Float ->
            val thresholdPx = if (sheetHeightPx.intValue > 0) sheetHeightPx.intValue.toFloat() else 500f
            val alpha = if (offset >= 0 && allowDismiss) {
                1f - (offset / thresholdPx).coerceIn(0f, 1f)
            } else {
                1f
            }
            dimAlpha.floatValue = alpha
        }
    }

    // Settlement logic
    val performSettle: (Float) -> Unit = remember(allowDismiss, density) {
        { velocity ->
            settlingJob.value?.cancel()
            isSettling.value = true
            settlingJob.value = coroutineScope.launch {
                val currentOffset = dragOffsetY.value
                val dismissThresholdPx = with(density) { 150.dp.toPx() }
                // Velocity comes from gesture pipeline as px/s; the threshold is intentionally
                // expressed as a dp value converted to px so the trigger feels equivalent across
                // densities (higher-density screens both demand and produce proportionally larger
                // px/s values, which roughly cancels out).
                val velocityThresholdPx = with(density) { 800.dp.toPx() }
                val windowHeightPx = with(density) { currentWindowHeight.toPx() }

                val shouldDismiss = allowDismiss && (
                    (velocity > velocityThresholdPx) ||
                        (currentOffset > dismissThresholdPx && velocity > -velocityThresholdPx)
                    )

                try {
                    if (shouldDismiss) {
                        if (currentOffset >= windowHeightPx) {
                            onDismissRequest?.invoke()
                        } else {
                            animateBlurSheetDismissOffScreen(
                                dragOffsetY = dragOffsetY,
                                sheetHeightPx = sheetHeightPx.intValue,
                                windowHeightPx = windowHeightPx,
                                dimAlpha = dimAlpha,
                                velocity = velocity,
                            ) {
                                onDismissRequest?.invoke()
                            }
                        }
                    } else {
                        val effectiveVelocity = if (!allowDismiss && velocity > 0) 0f else velocity
                        dragOffsetY.animateTo(
                            targetValue = 0f,
                            animationSpec = folmeSpring(damping = 0.85f, response = 0.4f),
                            initialVelocity = effectiveVelocity,
                        ) {
                            updateDimAlpha(value)
                        }
                        dimAlpha.floatValue = 1f
                    }
                } catch (_: CancellationException) {
                    // Animation is interrupted
                } finally {
                    // Reset state after animation completes
                    isSettling.value = false
                }
            }
        }
    }

    val isNestedScrollGestureStarted = remember { mutableStateOf(false) }
    val canDragSheetFromNestedScroll = remember { mutableStateOf(false) }

    fun resetNestedScrollGesture() {
        isNestedScrollGestureStarted.value = false
        canDragSheetFromNestedScroll.value = false
    }

    // Nested scroll logic
    val nestedScrollConnection = remember(enableNestedScroll, allowDismiss, density) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enableNestedScroll || source != NestedScrollSource.UserInput) return Offset.Zero

                // Allow interruption whenever settling
                if (isSettling.value) {
                    settlingJob.value?.cancel()
                    isSettling.value = false
                }

                val delta = available.y
                // If the sheet is offset, prioritize restoring its position
                if (delta < 0 && dragOffsetY.value > 0) {
                    val newOffset = calculateNewOffset(dragOffsetY.value, delta).coerceAtLeast(0f)
                    val consumedY = dragOffsetY.value - newOffset
                    if (consumedY != 0f) {
                        dragSnapChannel.trySend(newOffset)
                        updateDimAlpha(newOffset)
                        return Offset(0f, consumedY * -1f)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!enableNestedScroll || source != NestedScrollSource.UserInput) return Offset.Zero

                val delta = available.y
                if (!isNestedScrollGestureStarted.value) {
                    isNestedScrollGestureStarted.value = true
                    canDragSheetFromNestedScroll.value = delta > 0 && abs(consumed.y) < 0.5f
                }

                if (delta > 0 && canDragSheetFromNestedScroll.value) {
                    if (!allowDismiss) return Offset.Zero

                    if (isSettling.value) {
                        settlingJob.value?.cancel()
                        isSettling.value = false
                    }

                    val newOffset = calculateNewOffset(dragOffsetY.value, delta)
                    dragSnapChannel.trySend(newOffset)
                    updateDimAlpha(newOffset)

                    // Dismiss immediately if dragged beyond window height
                    val windowHeightPx = with(density) { currentWindowHeight.toPx() }
                    if (newOffset > windowHeightPx) {
                        performSettle(0f)
                        return available
                    }

                    return available
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                try {
                    if (!enableNestedScroll || isSettling.value) return Velocity.Zero

                    // Take over fling if the sheet is offset.
                    if (dragOffsetY.value > 0) {
                        performSettle(available.y)
                        return available
                    }
                    return Velocity.Zero
                } finally {
                    resetNestedScrollGesture()
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                try {
                    if (!enableNestedScroll || isSettling.value) return Velocity.Zero

                    if (dragOffsetY.value > 0) {
                        performSettle(available.y)
                        return available
                    }
                    return super.onPostFling(consumed, available)
                } finally {
                    resetNestedScrollGesture()
                }
            }
        }
    }

    val sheetShape = remember(cornerRadius) {
        RoundedCornerShape(
            topStart = cornerRadius,
            topEnd = cornerRadius,
            bottomEnd = 0.dp,
            bottomStart = 0.dp,
        )
    }
    val edgeBrush = remember(borderColor) {
        // BloomStroke switches corner radii halfway down this shape. A fading outline
        // keeps the side highlights continuous and leaves the bottom edge clear.
        Brush.verticalGradient(0f to borderColor, 0.9f to Color.Transparent)
    }
    val glassSheetShape = remember(cornerRadius) {
        GlassShape(
            topStart = cornerRadius,
            topEnd = cornerRadius,
            bottomEnd = 0.dp,
            bottomStart = 0.dp,
        )
    }
    val overlayBackdrop = rememberMiuixOverlayBackdrop(backdrop)
    val sheetSurfaceModifier = if (useSoftGlass && overlayBackdrop != null) {
        Modifier.glassPanel(
            backdrop = overlayBackdrop,
            shape = glassSheetShape,
            style = GlassDefaults.style(panelColor.luminance() < 0.5f),
            material = GlassBottomSheetDefaults.material(),
            stroke = GlassBottomSheetDefaults.stroke(),
            shadow = null,
            shading = false,
        )
    } else {
        val bottomSheetStroke = if (shouldUseBlur) {
            miuixBlurEdgeStroke(panelColor, MiuixBlurEdgeSize.BIG)
        } else {
            null
        }
        val hasActiveEdgeHighlight = isMiuixBlurEdgeHighlightActive(shouldUseBlur)
        Modifier
            .clip(sheetShape)
            .miuixSurfaceBlur(
                enabled = shouldUseBlur,
                backdrop = overlayBackdrop,
                shape = sheetShape,
                fallbackColor = panelColor,
                blurRadius = MiuixBlurStyleDefaults.BottomSheetBlurRadius,
                noiseCoefficient = MiuixBlurStyleDefaults.BottomSheetNoiseCoefficient,
                colors = miuixDialogBlurColors(surfaceColor = panelColor),
                showEdgeHighlight = false,
            )
            .let {
                if (hasActiveEdgeHighlight && bottomSheetStroke != null) {
                    it.miuixBottomSheetEdgeStroke(shape = sheetShape, stroke = bottomSheetStroke)
                } else {
                    it.border(1.dp, edgeBrush, sheetShape)
                }
            }
    }
    val imeInsets = WindowInsets.ime

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BlurBottomSheetOverscrollBackground(
            dragOffsetY = dragOffsetY,
            sheetMaxWidth = sheetMaxWidth,
            outsideMargin = outsideMargin,
            backgroundColor = panelColor,
        )

        CompositionLocalProvider(LocalMiuixBlurSurfaceActive provides true) {
            MiuixTheme(colors = sheetContentColors, textStyles = textStyles) {
                Column(
                    modifier = modifier
                        .pointerInput(Unit) { detectTapGestures { /* Consume click */ } }
                        .then(if (enableNestedScroll) Modifier.nestedScroll(nestedScrollConnection) else Modifier)
                        .widthIn(max = sheetMaxWidth)
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .heightIn(max = windowHeight - topInset)
                        .onGloballyPositioned { coordinates ->
                            // Only capture the natural sheet height while the IME is closed; otherwise the
                            // bottom inset added by imePadding would inflate sheetHeightPx, shifting the
                            // dim threshold and causing translationY jumps mid-animation.
                            if (imeInsets.getBottom(density) == 0) {
                                sheetHeightPx.intValue = coordinates.size.height
                            }
                        }
                        .then(if (defaultWindowInsetsPadding) Modifier.imePadding() else Modifier)
                        .padding(horizontal = outsideMargin.width)
                        .then(sheetSurfaceModifier)
                        .padding(horizontal = insideMargin.width)
                        .padding(bottom = insideMargin.height),
                ) {
                    BlurBottomSheetDragHandleArea(
                        dragHandleColor = dragHandleColor,
                        allowDismiss = allowDismiss,
                        dragOffsetY = dragOffsetY,
                        coroutineScope = coroutineScope,
                        dragSnapChannel = dragSnapChannel,
                        onSettle = performSettle,
                        onUpdateAlpha = updateDimAlpha,
                    )

                    BlurBottomSheetTitleAndActionsRow(
                        title = title,
                        startAction = startAction?.let { action ->
                            {
                                CompositionLocalProvider(LocalDismissState provides dismissState) {
                                    action()
                                }
                            }
                        },
                        endAction = endAction?.let { action ->
                            {
                                CompositionLocalProvider(LocalDismissState provides dismissState) {
                                    action()
                                }
                            }
                        },
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(contentScrollState),
                    ) {
                        CompositionLocalProvider(LocalDismissState provides dismissState) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders the elastic background fill that follows the sheet upward when the user
 * drags past the top of its contents (negative `dragOffsetY`). Lives in its own
 * composable so the only state it reads — `dragOffsetY.value` — invalidates this
 * subtree alone, leaving the surrounding panel free of per-frame recomposition
 * during a drag.
 */
@Composable
private fun BoxScope.BlurBottomSheetOverscrollBackground(
    dragOffsetY: Animatable<Float, *>,
    sheetMaxWidth: Dp,
    outsideMargin: DpSize,
    backgroundColor: Color,
) {
    val density = LocalDensity.current
    val overscrollOffsetPx by remember { derivedStateOf { (-dragOffsetY.value).coerceAtLeast(0f) } }
    if (overscrollOffsetPx > 0f) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = sheetMaxWidth)
                .fillMaxWidth()
                .height(with(density) { overscrollOffsetPx.toDp() } + 1.dp)
                .padding(horizontal = outsideMargin.width)
                .background(backgroundColor),
        )
    }
}

private fun CoroutineScope.animateHandlePressDown(
    pressScale: Animatable<Float, *>,
    pressWidth: Animatable<Float, *>,
) {
    launch { pressScale.animateTo(targetValue = 1.15f, animationSpec = tween(durationMillis = 100)) }
    launch { pressWidth.animateTo(targetValue = 55f, animationSpec = tween(durationMillis = 100)) }
}

private fun CoroutineScope.animateHandlePressRelease(
    pressScale: Animatable<Float, *>,
    pressWidth: Animatable<Float, *>,
) {
    launch { pressScale.animateTo(targetValue = 1f, animationSpec = tween(durationMillis = 150)) }
    launch { pressWidth.animateTo(targetValue = 45f, animationSpec = tween(durationMillis = 150)) }
}

/**
 * Drag handle strip at the top of the sheet. Animates a press scale/width when the user
 * touches or drags the handle, and delegates the settle logic to the shared [onSettle]
 * callback on drag release.
 */
@Composable
private fun BlurBottomSheetDragHandleArea(
    dragHandleColor: Color,
    allowDismiss: Boolean,
    dragOffsetY: Animatable<Float, *>,
    coroutineScope: CoroutineScope,
    dragSnapChannel: Channel<Float>,
    onSettle: (velocity: Float) -> Unit,
    onUpdateAlpha: (Float) -> Unit,
) {
    val isPressing = remember { mutableFloatStateOf(0f) }
    val pressScale = remember { Animatable(1f) }
    val pressWidth = remember { Animatable(45f) }
    val handleShape = remember { RoundedCornerShape(2.dp) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressing.floatValue = 1f
                        coroutineScope.animateHandlePressDown(pressScale, pressWidth)
                        val released = tryAwaitRelease()
                        if (released) {
                            isPressing.floatValue = 0f
                            coroutineScope.animateHandlePressRelease(pressScale, pressWidth)
                        }
                    },
                )
            }
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { dragAmount ->
                    val newOffset = dragOffsetY.value + dragAmount
                    val finalOffset = if (newOffset < 0) {
                        // Damping up
                        (dragOffsetY.value + dragAmount * 0.1f).coerceAtMost(0f)
                    } else if (newOffset >= 0 && !allowDismiss) {
                        // Damping down if not dismissible
                        val dampedAmount = if (dragAmount > 0) dragAmount * 0.1f else dragAmount
                        (dragOffsetY.value + dampedAmount).coerceAtLeast(0f)
                    } else {
                        newOffset
                    }

                    dragSnapChannel.trySend(finalOffset)
                    onUpdateAlpha(finalOffset)
                },
                onDragStarted = {
                    isPressing.floatValue = 1f
                    coroutineScope.animateHandlePressDown(pressScale, pressWidth)
                },
                onDragStopped = { velocity ->
                    isPressing.floatValue = 0f
                    coroutineScope.animateHandlePressRelease(pressScale, pressWidth)
                    // Delegate the settle logic to the shared function
                    onSettle(velocity)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(pressWidth.value.dp)
                .height(4.dp)
                .graphicsLayer {
                    scaleY = pressScale.value
                }
                .clip(handleShape)
                .drawBehind {
                    val handleAlpha = lerp(0.2f, 0.35f, isPressing.floatValue)
                    drawRect(dragHandleColor.copy(alpha = handleAlpha))
                },
        )
    }
}

@Composable
private fun BlurBottomSheetTitleAndActionsRow(
    title: String?,
    startAction: (@Composable () -> Unit)?,
    endAction: (@Composable () -> Unit)?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 12.dp),
    ) {
        // Start action (e.g. close button)
        Box(modifier = Modifier.align(Alignment.CenterStart)) {
            startAction?.invoke()
        }

        // Title text (constrained so long titles never overlap the actions)
        title?.let {
            Text(
                text = it,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 52.dp),
                fontSize = MiuixTheme.textStyles.title4.fontSize,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }

        // End action (e.g. submit button)
        Box(modifier = Modifier.align(Alignment.CenterEnd)) {
            endAction?.invoke()
        }
    }
}

/**
 * Animate the sheet off-screen, updating dim alpha along the way.
 * Dismisses as soon as the sheet leaves the viewport (offset >= sheetHeight).
 */
private suspend fun CoroutineScope.animateBlurSheetDismissOffScreen(
    dragOffsetY: Animatable<Float, *>,
    sheetHeightPx: Int,
    windowHeightPx: Float,
    dimAlpha: MutableFloatState,
    velocity: Float = 0f,
    onDismiss: () -> Unit,
) {
    val sheetHeight = sheetHeightPx.toFloat()
    val thresholdPx = if (sheetHeight > 0) sheetHeight else 500f
    val settleJob = launch {
        dragOffsetY.animateTo(
            targetValue = windowHeightPx,
            animationSpec = folmeSpring(damping = 0.85f, response = 0.4f),
            initialVelocity = velocity,
        ) {
            dimAlpha.floatValue = (1f - (value / thresholdPx).coerceIn(0f, 1f))
        }
    }
    snapshotFlow { dragOffsetY.value }
        .first { sheetHeight > 0 && it >= sheetHeight }
    settleJob.cancel()
    onDismiss()
}
