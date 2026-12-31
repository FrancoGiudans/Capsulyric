/*
 * This file is part of Capsulyric (IslandLyrics).
 * Portions of this file are derived from or based on compose-miuix-ui/miuix
 * (https://github.com/compose-miuix-ui/miuix), version 0.9.4.
 *
 * Original: Copyright 2025, compose-miuix-ui contributors
 * Original license: Apache License 2.0 (full text: LICENSES/Apache-2.0.txt)
 *
 * Upstream source: OverlayDialog (miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/overlay/OverlayDialog.kt) and miuix-blur
 *
 * Modifications by FrancoGiudans for Capsulyric (IslandLyrics):
 *   - Added blur backdrop (LocalMiuixBlurBackdrop), edge highlight, 28.dp corner radius and adjusted defaults while keeping the OverlayDialog API surface.
 */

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

package com.example.islandlyrics.ui.miuix.blur

import android.os.Build
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.captionBarPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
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
import com.example.islandlyrics.core.settings.MiuixMaterialStyle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.DialogLayout

private val BlurDialogShape = RoundedCornerShape(28.dp)

@Composable
fun MiuixBlurDialog(
    show: Boolean,
    title: String? = null,
    summary: String? = null,
    modifier: Modifier = Modifier,
    enableWindowDim: Boolean = true,
    onDismissRequest: (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    outsideMargin: DpSize = DpSize(24.dp, 24.dp),
    insideMargin: DpSize = DpSize.Zero,
    defaultWindowInsetsPadding: Boolean = true,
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
    val edgeHighlightEnabled = LocalMiuixBlurEdgeHighlightEnabled.current
    val popupHostAvailable = LocalMiuixPopupHostAvailable.current
    val hasOpened = remember { mutableStateOf(show) }
    if (show) {
        hasOpened.value = true
    }
    if (!show && (!popupHostAvailable || !hasOpened.value)) {
        return
    }

    val shouldUseBlur = blurEnabled && backdrop != null
    val useSoftGlass = isMiuixSoftGlassEnabled() && backdrop != null && isRuntimeShaderSupported()
    val colorScheme = MiuixTheme.colorScheme
    val overlayBackdrop = rememberMiuixOverlayBackdrop(backdrop)
    val textStyles = MiuixTheme.textStyles
    val callerContentColor = LocalContentColor.current
    val windowDimmingColor = if (useSoftGlass) GlassDialogDefaults.ScrimColor else colorScheme.windowDimming
    val panelColor = colorScheme.surface
    val isLightPanel = panelColor.luminance() > 0.5f
    val dialogContentColors = if (isLightPanel) {
        val secondaryVariant = lerp(panelColor, Color.Black, 0.08f)
        colorScheme.copy(
            secondaryVariant = secondaryVariant,
            disabledSecondaryVariant = secondaryVariant.copy(alpha = 0.72f)
        )
    } else {
        colorScheme
    }
    val currentOnDismissRequest by rememberUpdatedState(onDismissRequest)
    val currentOnDismissFinished by rememberUpdatedState(onDismissFinished)
    val windowInfo = LocalWindowInfo.current
    val isCenteredDialog = remember(windowInfo.containerDpSize) {
        windowInfo.containerDpSize.width >= 600.dp ||
            windowInfo.containerDpSize.width > windowInfo.containerDpSize.height
    }
    val maxDialogWidth = remember(windowInfo.containerDpSize) {
        if (windowInfo.containerDpSize.width > windowInfo.containerDpSize.height &&
            windowInfo.containerDpSize.width >= 600.dp
        ) {
            500.dp
        } else {
            420.dp
        }
    }
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val captionBarPadding = WindowInsets.captionBar.asPaddingValues().calculateTopPadding()
    val displayCutoutPadding = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInset = remember(statusBarPadding, captionBarPadding, displayCutoutPadding) {
        maxOf(statusBarPadding, captionBarPadding, displayCutoutPadding)
    }
    val maxDialogHeight = remember(
        windowInfo.containerDpSize.height,
        topInset,
        navBarBottomPadding,
        outsideMargin.height
    ) {
        (windowInfo.containerDpSize.height - topInset - navBarBottomPadding - outsideMargin.height - 16.dp)
            .coerceAtLeast(220.dp)
    }
    val borderColor = if (isLightPanel) {
        Color.White
    } else {
        colorScheme.onSurface
    }.copy(alpha = MiuixBlurStyleDefaults.DialogBorderAlpha)

    if (popupHostAvailable) {
        if (useSoftGlass && overlayBackdrop != null) {
            GlassDialog(
                onDismissRequest = { currentOnDismissRequest?.invoke() },
                show = show,
                backdrop = overlayBackdrop,
                modifier = modifier,
                enableWindowDim = enableWindowDim,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                renderInRootScaffold = renderInRootScaffold,
                largeScreen = isCenteredDialog,
                title = title,
                summary = summary,
                maxWidth = maxDialogWidth,
                outsideMargin = outsideMargin,
                insideMargin = DpSize(
                    DialogDefaults.insideMargin.width + insideMargin.width,
                    DialogDefaults.insideMargin.height + insideMargin.height,
                ),
                onDismissFinished = {
                    hasOpened.value = false
                    currentOnDismissFinished?.invoke()
                },
            ) {
                CompositionLocalProvider(
                    LocalMiuixBlurBackdrop provides backdrop,
                    LocalMiuixBlurEnabled provides blurEnabled,
                    LocalMiuixMaterialStyle provides materialStyle,
                    LocalMiuixBlurEdgeHighlightEnabled provides edgeHighlightEnabled,
                    LocalMiuixBlurSurfaceActive provides true,
                    LocalContentColor provides callerContentColor,
                ) {
                    MiuixTheme(colors = dialogContentColors, textStyles = textStyles) {
                        content()
                    }
                }
            }
            return
        }
        val visibleState = remember { mutableStateOf(false) }
        visibleState.value = show
        DialogLayout(
            visible = visibleState,
            enableWindowDim = false,
            enterTransition = EnterTransition.None,
            exitTransition = ExitTransition.None,
            enableAutoLargeScreen = false,
            onDismissFinished = {
                hasOpened.value = false
                currentOnDismissFinished?.invoke()
            },
            renderInRootScaffold = renderInRootScaffold,
        ) {
            BlurDialogHostContent(
                title = title,
                summary = summary,
                modifier = modifier,
                enableWindowDim = enableWindowDim,
                isBackEnabled = show,
                onDismissRequest = currentOnDismissRequest,
                outsideMargin = outsideMargin,
                insideMargin = insideMargin,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                isCenteredDialog = isCenteredDialog,
                maxDialogWidth = maxDialogWidth,
                maxDialogHeight = maxDialogHeight,
                topInset = topInset,
                shouldUseBlur = shouldUseBlur,
                useSoftGlass = useSoftGlass,
                backdrop = backdrop,
                blurEnabled = blurEnabled,
                materialStyle = materialStyle,
                edgeHighlightEnabled = edgeHighlightEnabled,
                panelColor = panelColor,
                windowDimmingColor = windowDimmingColor,
                borderColor = borderColor,
                dialogContentColors = dialogContentColors,
                textStyles = textStyles,
                callerContentColor = callerContentColor,
                includeFallbackPopupHost = false,
                content = content,
            )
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
                BlurDialogHostContent(
                    title = title,
                    summary = summary,
                    modifier = modifier,
                    enableWindowDim = enableWindowDim,
                    isBackEnabled = true,
                    onDismissRequest = currentOnDismissRequest,
                    outsideMargin = outsideMargin,
                    insideMargin = insideMargin,
                    defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                    isCenteredDialog = isCenteredDialog,
                    maxDialogWidth = maxDialogWidth,
                    maxDialogHeight = maxDialogHeight,
                    topInset = topInset,
                    shouldUseBlur = shouldUseBlur,
                    useSoftGlass = useSoftGlass,
                    backdrop = backdrop,
                    blurEnabled = blurEnabled,
                    materialStyle = materialStyle,
                    edgeHighlightEnabled = edgeHighlightEnabled,
                    panelColor = panelColor,
                    windowDimmingColor = windowDimmingColor,
                    borderColor = borderColor,
                    dialogContentColors = dialogContentColors,
                    textStyles = textStyles,
                    callerContentColor = callerContentColor,
                    includeFallbackPopupHost = true,
                    content = content,
                )
            }
        }
    }
}

@Suppress("ktlint:compose:modifier-not-used-at-root")
@Composable
private fun BlurDialogHostContent(
    title: String?,
    summary: String?,
    modifier: Modifier,
    enableWindowDim: Boolean,
    isBackEnabled: Boolean,
    onDismissRequest: (() -> Unit)?,
    outsideMargin: DpSize,
    insideMargin: DpSize,
    defaultWindowInsetsPadding: Boolean,
    isCenteredDialog: Boolean,
    maxDialogWidth: Dp,
    maxDialogHeight: Dp,
    topInset: Dp,
    shouldUseBlur: Boolean,
    useSoftGlass: Boolean,
    backdrop: Backdrop?,
    blurEnabled: Boolean,
    materialStyle: MiuixMaterialStyle,
    edgeHighlightEnabled: Boolean,
    panelColor: Color,
    windowDimmingColor: Color,
    borderColor: Color,
    dialogContentColors: Colors,
    textStyles: TextStyles,
    callerContentColor: Color,
    includeFallbackPopupHost: Boolean,
    content: @Composable () -> Unit,
) {
    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)
    val currentDismiss by rememberUpdatedState(onDismissRequest)

    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = isBackEnabled,
        onBackCompleted = { currentDismiss?.invoke() }
    )

    val transitionState = navEventState.transitionState
    val progressInProgress = transitionState as? NavigationEventTransitionState.InProgress
    val gestureProgress = progressInProgress?.latestEvent?.progress ?: 0f
    val isGestureActive = progressInProgress != null
    val translationYPx = with(LocalDensity.current) { 200.dp.toPx() } * gestureProgress
    val overlayBackdrop = rememberMiuixOverlayBackdrop(backdrop)

    CompositionLocalProvider(
        LocalMiuixBlurBackdrop provides backdrop,
        LocalMiuixBlurEnabled provides blurEnabled,
        LocalMiuixMaterialStyle provides materialStyle,
        LocalMiuixBlurEdgeHighlightEnabled provides edgeHighlightEnabled,
        LocalContentColor provides callerContentColor,
    ) {
        MiuixTheme(colors = dialogContentColors, textStyles = textStyles) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (enableWindowDim) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(windowDimmingColor)
                    )
                }

                Box(
                    modifier = Modifier
                        .then(
                            if (defaultWindowInsetsPadding) {
                                Modifier
                                    .imePadding()
                                    .navigationBarsPadding()
                                    .captionBarPadding()
                                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                            } else {
                                Modifier
                            }
                        )
                        .fillMaxSize()
                        .pointerInput(currentDismiss) {
                            detectTapGestures(
                                onTap = { currentDismiss?.invoke() }
                            )
                        }
                        .padding(horizontal = outsideMargin.width)
                        .padding(top = topInset, bottom = outsideMargin.height)
                ) {
                    val panelShapeModifier = if (useSoftGlass && overlayBackdrop != null) {
                        Modifier.glassPanel(
                            backdrop = overlayBackdrop,
                            shape = remember { GlassShape(28.dp) },
                            style = GlassDefaults.style(panelColor.luminance() < 0.5f),
                            material = GlassDialogDefaults.material(),
                            stroke = GlassDialogDefaults.stroke(),
                            shadow = GlassShadows.Regular,
                            shading = false,
                        )
                    } else {
                        val hasActiveEdgeHighlight = isMiuixBlurEdgeHighlightActive(shouldUseBlur)
                        Modifier
                            .clip(BlurDialogShape)
                            .miuixSurfaceBlur(
                                enabled = shouldUseBlur,
                                backdrop = overlayBackdrop,
                                shape = BlurDialogShape,
                                fallbackColor = panelColor,
                                blurRadius = MiuixBlurStyleDefaults.DialogBlurRadius,
                                noiseCoefficient = MiuixBlurStyleDefaults.DialogNoiseCoefficient,
                                colors = miuixDialogBlurColors(surfaceColor = panelColor),
                                edgeSize = MiuixBlurEdgeSize.BIG,
                            )
                            .let {
                                if (hasActiveEdgeHighlight) it else it.border(1.dp, borderColor, BlurDialogShape)
                            }
                    }
                    val panelModifier = Modifier
                        .align(if (isCenteredDialog) Alignment.Center else Alignment.BottomCenter)
                        .widthIn(max = maxDialogWidth)
                        .heightIn(max = maxDialogHeight)
                        .fillMaxWidth()
                        .then(modifier)
                        .graphicsLayer {
                            if (isGestureActive) {
                                this.translationY = translationYPx
                                this.alpha = 1f - gestureProgress * 0.3f
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures { }
                        }
                        .then(panelShapeModifier)
                        .padding(
                            horizontal = 24.dp + insideMargin.width,
                            vertical = 22.dp + insideMargin.height
                        )

                    CompositionLocalProvider(LocalMiuixBlurSurfaceActive provides true) {
                        Box(modifier = panelModifier) {
                            Column {
                                if (!title.isNullOrBlank()) {
                                    Text(
                                        text = title,
                                        color = MiuixTheme.colorScheme.onSurface,
                                        fontSize = MiuixTheme.textStyles.title3.fontSize
                                    )
                                }
                                if (!summary.isNullOrBlank()) {
                                    if (!title.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                    Text(
                                        text = summary,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        fontSize = MiuixTheme.textStyles.body2.fontSize
                                    )
                                }
                                if (!title.isNullOrBlank() || !summary.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(20.dp))
                                }
                                content()
                            }
                        }
                    }
                }
                if (includeFallbackPopupHost) {
                    MiuixPopupHost()
                }
            }
        }
    }
}
