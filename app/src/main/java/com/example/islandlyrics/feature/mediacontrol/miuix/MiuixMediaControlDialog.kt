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

package com.example.islandlyrics.feature.mediacontrol.miuix

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.palette.graphics.Palette
import com.example.islandlyrics.BuildConfig
import com.example.islandlyrics.R
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.feature.main.HomeLyricPreviewDisplay
import com.example.islandlyrics.feature.main.MainActivity
import com.example.islandlyrics.feature.main.miuix.playbackLines
import com.example.islandlyrics.feature.main.rememberHighlightedLyricPreview
import com.example.islandlyrics.feature.main.rememberMediaSessionCards
import com.example.islandlyrics.feature.onlinelyricdebug.OnlineLyricDebugActivity
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.runtime.media.MediaSessionVisibilityBridge
import com.example.islandlyrics.runtime.media.openMediaApp
import com.example.islandlyrics.runtime.service.MediaMonitorService
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.WindowSizeTier
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurEnabled
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurEdgeSize
import com.example.islandlyrics.ui.miuix.blur.isMiuixBlurEdgeHighlightActive
import com.example.islandlyrics.ui.miuix.blur.isMiuixSoftGlassEnabled
import com.example.islandlyrics.ui.miuix.blur.miuixBlurEdgeStroke
import com.example.islandlyrics.ui.overlay.floating.rememberFloatingLyricsRestoreAction
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SeekSyncThresholdMs = 250L
private const val SeekFallbackTimeoutMs = 4000L
private val MediaDialogCornerRadius = 30.dp

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MiuixMediaControlDialog(
    show: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val hostLifecycleOwner = LocalLifecycleOwner.current
    val selfAppIcon = remember(context) {
        try {
            val drawable = context.packageManager.getApplicationIcon(context.packageName)
            val bmp = createBitmap(128, 128)
            val canvas = android.graphics.Canvas(bmp)
            drawable.setBounds(0, 0, 128, 128)
            drawable.draw(canvas)
            bmp
        } catch (_: Exception) {
            null
        }
    }
    var activeControllers by remember { mutableStateOf<List<MediaController>>(emptyList()) }
    var statusMessage by remember { mutableStateOf(context.getString(R.string.media_control_scanning)) }
    val isHyperOsSupported = remember { RomUtils.isHyperOsVersionAtLeast(3, 0, 300) }

    DisposableEffect(Unit) {
        val mediaSessionManager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val componentName = android.content.ComponentName(context, MediaMonitorService::class.java)

        val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            activeControllers = controllers ?: emptyList()
            statusMessage = context.getString(R.string.media_control_found_sessions, activeControllers.size)
        }

        try {
            activeControllers = mediaSessionManager.getActiveSessions(componentName)
            statusMessage = context.getString(R.string.media_control_found_sessions, activeControllers.size)
            mediaSessionManager.addOnActiveSessionsChangedListener(listener, componentName)
        } catch (_: SecurityException) {
            statusMessage = context.getString(R.string.media_control_perm_required)
        } catch (e: Exception) {
            statusMessage = context.getString(R.string.media_control_error_prefix, e.message)
        }

        onDispose {
            try {
                mediaSessionManager.removeOnActiveSessionsChangedListener(listener)
            } catch (_: Exception) {}
        }
    }

    val enabledControllers = remember(activeControllers) {
        val enabledPackages = ParserRuleHelper.getEnabledPackages(context)
        activeControllers.filter { enabledPackages.contains(it.packageName) }
    }
    LaunchedEffect(enabledControllers) {
        enabledControllers.forEach { MediaSessionVisibilityBridge.ensureVisible(context, it) }
    }

    val repo = remember { LyricRepository.getInstance() }
    val repoMetadata by repo.liveMetadata.observeAsState()
    val repoAlbumArt by repo.liveAlbumArt.observeAsState()
    val mediaCards = rememberMediaSessionCards(enabledControllers, repoMetadata)
    val whitelistedControllers = mediaCards.controllers
    val repoLyric by repo.liveLyric.observeAsState()
    val repoProgress by repo.liveProgress.observeAsState()
    val repoParsedLyrics by repo.liveParsedLyrics.observeAsState()
    val repoCurrentLine by repo.liveCurrentLine.observeAsState()
    val previewWordLine = HomeLyricPreviewDisplay.wordLine(repoCurrentLine, repoParsedLyrics, repoLyric)
    val previewSidecarTimings = remember(repoParsedLyrics, previewWordLine) {
        repoParsedLyrics?.sidecarTimings?.forLine(previewWordLine)
    }
    val repoLyricResolveState by repo.liveLyricResolveState.observeAsState(LyricRepository.LyricResolveState.PENDING)
    val homeLyricPreviewModes = remember { HomeLyricPreviewDisplay.read(AppPreferences.of(context)) }
    val repoNextLine = remember(repoParsedLyrics, repoCurrentLine) {
        val lines = repoParsedLyrics?.lines
        if (lines.isNullOrEmpty() || repoCurrentLine == null) {
            null
        } else {
            val index = lines.indexOfFirst {
                it === repoCurrentLine || it.startTime == repoCurrentLine?.startTime
            }
            if (index >= 0 && index + 1 < lines.size) lines[index + 1] else null
        }
    }
    val homeLyricPreview = HomeLyricPreviewDisplay.preview(
        modes = homeLyricPreviewModes,
        currentLine = repoCurrentLine,
        lyricInfo = repoLyric,
        nextLine = repoNextLine,
    )
    val onlineLyricCacheStore = remember(context) { OnlineLyricCacheStore(context) }
    var isCurrentTrackInstrumental by remember { mutableStateOf(false) }
    LaunchedEffect(
        repoMetadata?.packageName,
        repoMetadata?.title,
        repoMetadata?.artist,
        repoMetadata?.rawTitle,
        repoMetadata?.rawArtist,
        repoLyric?.apiPath,
        repoLyric?.lyric,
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
                    useRawMetadata = rule.useRawMetadataForOnlineMatching,
                ).isInstrumental
            }
        }
    }

    val activeParsedLyrics = repoParsedLyrics?.takeIf { it.lines.isNotEmpty() }
    val primaryLyricSource = formatPrimaryLyricSource(
        apiPath = activeParsedLyrics?.apiPath ?: repoLyric?.apiPath,
        sourceLabel = activeParsedLyrics?.sourceLabel,
        sourceApp = repoLyric?.sourceApp,
    )
    val showOnlineLyricRematch = !OfflineModeManager.isEnabled(context) &&
        (isOnlineLyricSource(repoLyric?.apiPath) ||
            isOnlineLyricSource(repoParsedLyrics?.apiPath) ||
            (repoLyric?.lyric.isNullOrBlank() && repoParsedLyrics?.lines.isNullOrEmpty()))
    val canOpenFullLyrics = remember(repoMetadata, repoParsedLyrics) {
        repoMetadata != null && repoParsedLyrics.playbackLines().isNotEmpty()
    }

    val blurEnabled = LocalMiuixBlurEnabled.current
    var osCrossWindowBlurEnabled by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager)
                    ?.isCrossWindowBlurEnabled == true
            } else {
                false
            }
        )
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        DisposableEffect(context) {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
            val listener = java.util.function.Consumer<Boolean> { enabled ->
                osCrossWindowBlurEnabled = enabled
            }
            try {
                wm?.addCrossWindowBlurEnabledListener(listener)
            } catch (_: Exception) {}
            onDispose {
                try {
                    wm?.removeCrossWindowBlurEnabledListener(listener)
                } catch (_: Exception) {}
            }
        }
    }
    val useSoftGlass = isMiuixSoftGlassEnabled()
    val canRenderSoftGlass = useSoftGlass && isRuntimeShaderSupported()
    val windowBlurActive = blurEnabled && osCrossWindowBlurEnabled
    val frostedEdgeHighlightActive = !useSoftGlass && isMiuixBlurEdgeHighlightActive(windowBlurActive)

    var visibleState by remember { mutableStateOf(show) }
    var dismissRequested by remember { mutableStateOf(false) }
    var dismissCompleted by remember { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(show) {
        if (show) {
            visibleState = true
            dismissRequested = false
            dismissCompleted = false
        }
    }

    val triggerDismiss = {
        if (!dismissRequested) {
            dismissRequested = true
        }
    }
    val restoreDesktopLyrics = rememberFloatingLyricsRestoreAction(triggerDismiss)

    if (show || visibleState) {
        Dialog(
            onDismissRequest = triggerDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            val view = LocalView.current
            val density = LocalDensity.current
            val layoutInfo = LocalAppWindowLayout.current
            val useCenteredMediaWindow = layoutInfo.useNavigationRail
            val isCompactLandscape = layoutInfo.tier == WindowSizeTier.CompactLandscape
            val maxMediaWindowWidthDp = when (layoutInfo.tier) {
                WindowSizeTier.CompactLandscape -> 560.dp
                WindowSizeTier.CompactPortrait -> Dp.Unspecified
                else -> 440.dp
            }
            val colorScheme = MiuixTheme.colorScheme
            val isDark = colorScheme.surface.luminance() < 0.5f
            val scope = rememberCoroutineScope()

            val appearProgress = remember { Animatable(0f) }
            val dragOffsetPx = remember { Animatable(0f) }
            val dismissThresholdPx = with(density) { 64.dp.toPx() }
            val enterTranslationPx = with(density) { 28.dp.toPx() }

            LaunchedEffect(show, dismissRequested) {
                if (dismissRequested || !show) {
                    appearProgress.animateTo(0f, tween(180))
                    if (!dismissCompleted) {
                        dismissCompleted = true
                        visibleState = false
                        currentOnDismiss()
                    }
                } else {
                    appearProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.84f, stiffness = 360f),
                    )
                }
            }

            val dialogWindow = (view.parent as? DialogWindowProvider)?.window

            SideEffect {
                if (dialogWindow != null) {
                    val horizontalMarginPx = with(density) { 16.dp.roundToPx() }
                    val bottomOffsetPx = with(density) { 24.dp.roundToPx() }
                    val cornerRadiusPx = with(density) { MediaDialogCornerRadius.toPx() }
                    dialogWindow.setGravity(
                        if (useCenteredMediaWindow) android.view.Gravity.CENTER else android.view.Gravity.BOTTOM
                    )
                    val params = dialogWindow.attributes
                    val availableWidthPx =
                        (view.resources.displayMetrics.widthPixels - horizontalMarginPx * 2).coerceAtLeast(0)
                    params.width = if (maxMediaWindowWidthDp != Dp.Unspecified) {
                        minOf(availableWidthPx, with(density) { maxMediaWindowWidthDp.roundToPx() })
                    } else {
                        availableWidthPx
                    }
                    params.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT
                    params.y = if (useCenteredMediaWindow) 0 else bottomOffsetPx
                    dialogWindow.attributes = params

                    dialogWindow.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    dialogWindow.setDimAmount(0f)
                    dialogWindow.setBackgroundDrawable(
                        GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = cornerRadiusPx
                            setColor(android.graphics.Color.TRANSPARENT)
                        }
                    )
                }
            }

            LaunchedEffect(dialogWindow, windowBlurActive, useSoftGlass, dismissThresholdPx) {
                if (dialogWindow == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
                val baseBlurRadius = if (useSoftGlass) 100f else 120f
                snapshotFlow {
                    val dragFactor = 1f - (dragOffsetPx.value / dismissThresholdPx).coerceIn(0f, 1f)
                    if (windowBlurActive) {
                        (baseBlurRadius * appearProgress.value * dragFactor).roundToInt().coerceAtLeast(0)
                    } else {
                        0
                    }
                }
                    .distinctUntilChanged()
                    .collect { radius ->
                        try {
                            dialogWindow.setBackgroundBlurRadius(radius)
                        } catch (_: Exception) {}
                    }
            }

            val pagerState = rememberPagerState(
                pageCount = { whitelistedControllers.size.coerceAtLeast(1) },
            )
            val sessionAmbientColors = remember { mutableStateMapOf<Any, Color>() }
            val currentController = whitelistedControllers.getOrNull(pagerState.currentPage)
            val targetAmbientColor =
                currentController?.sessionToken?.let { sessionAmbientColors[it] } ?: colorScheme.primary
            val animatedAmbientColor by animateColorAsState(
                targetValue = targetAmbientColor,
                animationSpec = tween(500),
                label = "ambientColor",
            )

            val panelShape = remember { GlassShape(MediaDialogCornerRadius) }
            val internalBackdrop = rememberLayerBackdrop(backgroundColor = colorScheme.surface)
            val frostedEdgeStroke = if (frostedEdgeHighlightActive) {
                miuixBlurEdgeStroke(colorScheme.surface, MiuixBlurEdgeSize.BIG)
            } else {
                null
            }
            val panelSurfaceColor = when {
                windowBlurActive && useSoftGlass ->
                    colorScheme.surface.copy(alpha = if (isDark) 0.56f else 0.62f)
                windowBlurActive ->
                    colorScheme.surface.copy(alpha = if (isDark) 0.68f else 0.74f)
                else -> colorScheme.surfaceContainerHigh
            }
            val ambientGlowAlpha = when {
                isDark && useSoftGlass -> 0.24f
                isDark -> 0.16f
                useSoftGlass -> 0.14f
                else -> 0.09f
            }

            val dragToDismissModifier = if (!useCenteredMediaWindow) {
                Modifier.draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        if (!dismissRequested) {
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                dragOffsetPx.snapTo((dragOffsetPx.value + delta).coerceAtLeast(0f))
                            }
                        }
                    },
                    onDragStopped = { velocity ->
                        if (dismissRequested) return@draggable
                        if (dragOffsetPx.value >= dismissThresholdPx || velocity > 800f) {
                            triggerDismiss()
                        } else {
                            scope.launch {
                                dragOffsetPx.animateTo(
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

            val launchFullLyrics = {
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_OPEN_LYRICS_PLAYBACK, true)
                }
                context.startActivity(intent)
                triggerDismiss()
            }
            val launchHomeApp = {
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                context.startActivity(intent)
                triggerDismiss()
            }
            val launchMiPlay = {
                try {
                    val intent = Intent().apply {
                        component = android.content.ComponentName(
                            "miui.systemui.plugin",
                            "miui.systemui.miplay.MiPlayDetailActivity",
                        )
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    triggerDismiss()
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.media_control_miplay_failed, e.message),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = (layoutInfo.heightDp - 32.dp).coerceAtLeast(240.dp))
                    .graphicsLayer {
                        val progress = appearProgress.value.coerceIn(0f, 1f)
                        scaleX = lerp(0.94f, 1f, progress)
                        scaleY = lerp(0.94f, 1f, progress)
                        alpha = progress
                        translationY = (if (useCenteredMediaWindow) 0f else (1f - progress) * enterTranslationPx) +
                            dragOffsetPx.value.coerceAtLeast(0f)
                        transformOrigin = if (useCenteredMediaWindow) {
                            TransformOrigin(0.5f, 0.5f)
                        } else {
                            TransformOrigin(0.5f, 1f)
                        }
                    }
                    .let { mod ->
                        when {
                            canRenderSoftGlass -> mod.edgeStroke(
                                shape = panelShape,
                                stroke = GlassEdgeStrokes.forTheme(isDark),
                            )
                            frostedEdgeStroke != null -> mod.edgeStroke(
                                shape = panelShape,
                                stroke = frostedEdgeStroke,
                            )
                            else -> mod.border(
                                width = 1.dp,
                                color = (if (isDark) Color.White else Color.Black).copy(
                                    alpha = if (isDark) 0.10f else 0.06f,
                                ),
                                shape = panelShape,
                            )
                        }
                    },
            ) {
                // Sibling Layer 1: translucent glass fill + radial album-art ambient glow,
                // recorded into internalBackdrop so child glass controls refract cleanly without self-sampling.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(panelShape)
                        .then(if (canRenderSoftGlass) Modifier.layerBackdrop(internalBackdrop) else Modifier)
                        .background(panelSurfaceColor)
                        .drawBehind {
                            if (size.width > 0f && size.height > 0f) {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            animatedAmbientColor.copy(alpha = ambientGlowAlpha),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width * 0.2f, size.height * 0.18f),
                                        radius = maxOf(size.width, size.height) * 0.85f,
                                    ),
                                )
                            }
                        },
                )

                // Sibling Layer 2: foreground controls and session content.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(panelShape)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (!useCenteredMediaWindow) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(dragToDismissModifier)
                                .padding(
                                    top = if (isCompactLandscape) 8.dp else 10.dp,
                                    bottom = if (isCompactLandscape) 2.dp else 4.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        colorScheme.onSurface.copy(alpha = if (isDark) 0.22f else 0.16f),
                                    ),
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(if (isCompactLandscape) 12.dp else 16.dp))
                    }

                    if (whitelistedControllers.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 0.dp),
                            pageSpacing = 16.dp,
                            key = { page -> whitelistedControllers[page].sessionToken },
                        ) { page ->
                            val controller = whitelistedControllers[page]
                            val isPrimary = controller.sessionToken == mediaCards.primaryToken

                            MiuixMediaSessionLayout(
                                controller = controller,
                                context = context,
                                isPrimary = isPrimary,
                                primaryAlbumArt = repoAlbumArt.takeIf { isPrimary },
                                primaryLyric = homeLyricPreview.takeIf { isPrimary },
                                primaryWordLine = previewWordLine.takeIf { isPrimary },
                                primarySidecarTimings = previewSidecarTimings.takeIf { isPrimary },
                                primaryHasTimeline = isPrimary && repoParsedLyrics?.lines?.isNotEmpty() == true,
                                primaryLyricResolveState = repoLyricResolveState,
                                primaryProgress = if (isPrimary) repoProgress else null,
                                primaryLyricSource = if (isPrimary) primaryLyricSource else null,
                                primaryIsInstrumental = isPrimary && isCurrentTrackInstrumental,
                                showOnlineLyricRematch = isPrimary && showOnlineLyricRematch,
                                compactLandscape = isCompactLandscape,
                                isDark = isDark,
                                internalBackdrop = if (canRenderSoftGlass) internalBackdrop else null,
                                hostLifecycleOwner = hostLifecycleOwner,
                                onAmbientColorChanged = { extractedColor ->
                                    if (extractedColor != null) {
                                        sessionAmbientColors[controller.sessionToken] = extractedColor
                                    } else {
                                        sessionAmbientColors.remove(controller.sessionToken)
                                    }
                                },
                                onOpenOnlineLyricRematch = {
                                    context.startActivity(Intent(context, OnlineLyricDebugActivity::class.java))
                                    triggerDismiss()
                                },
                                onOpenApp = triggerDismiss,
                            )
                        }

                        if (whitelistedControllers.size > 1) {
                            Spacer(modifier = Modifier.height(if (isCompactLandscape) 6.dp else 8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(whitelistedControllers.size) { iteration ->
                                    val active = pagerState.currentPage == iteration
                                    val pillWidth by animateDpAsState(
                                        targetValue = if (active) 22.dp else 6.dp,
                                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f),
                                        label = "pagerIndicatorWidth",
                                    )
                                    val pillColor by animateColorAsState(
                                        targetValue = if (active) {
                                            animatedAmbientColor
                                        } else {
                                            colorScheme.onSurface.copy(alpha = 0.22f)
                                        },
                                        animationSpec = tween(250),
                                        label = "pagerIndicatorColor",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .height(6.dp)
                                            .width(pillWidth)
                                            .clip(CircleShape)
                                            .background(pillColor),
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(colorScheme.onSurface.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_music_note),
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceSecondary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.media_control_no_sessions),
                                textAlign = TextAlign.Center,
                                fontSize = 14.sp,
                                color = colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactLandscape) 10.dp else 14.dp))

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = if (isCompactLandscape) 16.dp else 20.dp),
                        thickness = 0.5.dp,
                        color = colorScheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.06f),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(dragToDismissModifier)
                            .padding(
                                start = if (isCompactLandscape) 16.dp else 20.dp,
                                end = if (isCompactLandscape) 16.dp else 20.dp,
                                top = if (isCompactLandscape) 10.dp else 12.dp,
                                bottom = if (isCompactLandscape) 12.dp else 16.dp,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dockBackdrop = if (canRenderSoftGlass) internalBackdrop else null
                        if (canOpenFullLyrics) {
                            MediaDockPill(
                                onClick = launchFullLyrics,
                                backdrop = dockBackdrop,
                                isDark = isDark,
                                icon = {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Music1),
                                        contentDescription = null,
                                        tint = colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                label = stringResource(R.string.lyrics_playback_open_short),
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            MediaDockPill(
                                onClick = launchHomeApp,
                                backdrop = dockBackdrop,
                                isDark = isDark,
                                icon = {
                                    if (selfAppIcon != null) {
                                        Image(
                                            bitmap = selfAppIcon.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape),
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_pill),
                                            contentDescription = null,
                                            tint = colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                label = stringResource(R.string.app_name),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (isHyperOsSupported) {
                            if (restoreDesktopLyrics == null) {
                                MediaDockPill(
                                    onClick = launchMiPlay,
                                    backdrop = dockBackdrop,
                                    isDark = isDark,
                                    icon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_miplay),
                                            contentDescription = null,
                                            tint = colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    label = stringResource(R.string.action_miplay),
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                MediaDockIconButton(
                                    onClick = launchMiPlay,
                                    backdrop = dockBackdrop,
                                    isDark = isDark,
                                    icon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_miplay),
                                            contentDescription = stringResource(R.string.action_miplay),
                                            tint = colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                )
                            }
                        }

                        if (restoreDesktopLyrics != null) {
                            MediaDockIconButton(
                                onClick = restoreDesktopLyrics,
                                backdrop = dockBackdrop,
                                isDark = isDark,
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_desktop_lyrics),
                                        contentDescription = stringResource(R.string.settings_floating_lyrics_show),
                                        tint = colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }

                        if (canOpenFullLyrics) {
                            MediaDockIconButton(
                                onClick = launchHomeApp,
                                backdrop = dockBackdrop,
                                isDark = isDark,
                                icon = {
                                    if (selfAppIcon != null) {
                                        Image(
                                            bitmap = selfAppIcon.asImageBitmap(),
                                            contentDescription = stringResource(R.string.app_name),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape),
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_pill),
                                            contentDescription = stringResource(R.string.app_name),
                                            tint = colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                            )
                        }

                        if (BuildConfig.DEBUG) {
                            MediaDockIconButton(
                                onClick = {
                                    Toast.makeText(
                                        context,
                                        "$statusMessage (Whitelisted: ${enabledControllers.size})",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                backdrop = dockBackdrop,
                                isDark = isDark,
                                icon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_info),
                                        contentDescription = "Status",
                                        tint = colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaDockPill(
    onClick: () -> Unit,
    backdrop: Backdrop?,
    isDark: Boolean,
    icon: @Composable () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val dockShape = remember { GlassShape(20.dp) }
    val surfaceModifier = if (backdrop != null && isRuntimeShaderSupported()) {
        Modifier.glassPanel(
            backdrop = backdrop,
            shape = dockShape,
            style = GlassDefaults.style(isDark),
            material = GlassMaterials.puredThinGlass(isDark),
            stroke = GlassEdgeStrokes.forTheme(isDark),
            shadow = null,
            shading = true,
        )
    } else {
        Modifier.background(
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.09f else 0.06f),
            shape = dockShape,
        )
    }

    Row(
        modifier = modifier
            .height(40.dp)
            .clip(dockShape)
            .then(surfaceModifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MediaDockIconButton(
    onClick: () -> Unit,
    backdrop: Backdrop?,
    isDark: Boolean,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canGlass = backdrop != null && isRuntimeShaderSupported()
    if (canGlass) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier,
            backdrop = backdrop,
            inheritTopBarMaterial = false,
            style = GlassDefaults.style(isDark),
            material = GlassMaterials.puredThinGlass(isDark),
            size = 40.dp,
            fill = Color.Transparent,
            stroke = GlassEdgeStrokes.forTheme(isDark),
            shadow = null,
            content = icon,
        )
    } else {
        val buttonShape = remember { RoundedCornerShape(20.dp) }
        Box(
            modifier = modifier
                .size(40.dp)
                .clip(buttonShape)
                .background(
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.09f else 0.06f),
                    shape = buttonShape,
                )
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
    }
}

@Composable
private fun MiuixMediaSessionLayout(
    controller: MediaController,
    context: Context,
    isPrimary: Boolean,
    primaryAlbumArt: Bitmap?,
    primaryLyric: HomeLyricPreviewDisplay.Preview?,
    primaryWordLine: LyricLine?,
    primarySidecarTimings: LineSidecarTimings?,
    primaryHasTimeline: Boolean,
    primaryLyricResolveState: LyricRepository.LyricResolveState,
    primaryProgress: LyricRepository.PlaybackProgress?,
    primaryLyricSource: String?,
    primaryIsInstrumental: Boolean,
    showOnlineLyricRematch: Boolean,
    compactLandscape: Boolean = false,
    isDark: Boolean,
    internalBackdrop: Backdrop?,
    hostLifecycleOwner: LifecycleOwner,
    onAmbientColorChanged: (Color?) -> Unit,
    onOpenOnlineLyricRematch: () -> Unit,
    onOpenApp: (() -> Unit)? = null,
) {
    var playbackState by remember(controller) { mutableStateOf(controller.playbackState) }
    var metadata by remember(controller) { mutableStateOf(controller.metadata) }

    DisposableEffect(controller) {
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                playbackState = state
            }

            override fun onMetadataChanged(meta: MediaMetadata?) {
                metadata = meta
            }
        }
        controller.registerCallback(callback)
        playbackState = controller.playbackState
        metadata = controller.metadata
        onDispose { controller.unregisterCallback(callback) }
    }

    val pkg = controller.packageName
    var title by remember { mutableStateOf(context.getString(R.string.media_control_unknown_title)) }
    var artist by remember { mutableStateOf(context.getString(R.string.media_control_unknown_artist)) }
    var parsedLyricFromTitle by remember { mutableStateOf<String?>(null) }

    val rawTitle = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
    val rawArtist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)

    LaunchedEffect(rawTitle, rawArtist, pkg) {
        var finalTitle = rawTitle ?: context.getString(R.string.media_control_unknown_title)
        var finalArtist = rawArtist ?: context.getString(R.string.media_control_unknown_artist)
        parsedLyricFromTitle = null

        val rule = ParserRuleHelper.getRuleForPackage(context, pkg)
        if (rule != null && rule.enabled) {
            val titleParse = ParserRuleHelper.parseWithRule(rawTitle ?: "", rule)
            if (titleParse.third) {
                finalTitle = titleParse.first
                finalArtist = titleParse.second
            } else {
                val artistParse = ParserRuleHelper.parseWithRule(rawArtist ?: "", rule)
                if (artistParse.third) {
                    finalTitle = artistParse.first
                    finalArtist = artistParse.second
                    if (!rawTitle.isNullOrEmpty()) {
                        parsedLyricFromTitle = rawTitle
                    }
                }
            }
        }
        title = finalTitle
        artist = finalArtist
    }

    val albumArtBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
        ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        ?: primaryAlbumArt
    val appName = remember(pkg) { ParserRuleHelper.getAppNameForPackage(context, pkg) }
    val appIcon = remember(pkg) {
        try {
            val pm = context.packageManager
            val drawable = pm.getApplicationIcon(pkg)
            (drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: run {
                val w = drawable.intrinsicWidth.coerceAtLeast(1)
                val h = drawable.intrinsicHeight.coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }
        } catch (_: Exception) {
            null
        }
    }

    val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING ||
        playbackState?.state == PlaybackState.STATE_BUFFERING
    val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    val position = if (isPrimary) primaryProgress?.position ?: 0L else playbackState?.position ?: 0L
    val sessionStateKey = buildString {
        append(pkg)
        append('|')
        append(title)
        append('|')
        append(artist)
    }
    var pendingSeekPosition by remember(sessionStateKey) { mutableLongStateOf(-1L) }
    var pendingSeekStartedAt by remember(sessionStateKey) { mutableLongStateOf(0L) }
    var seekOriginPosition by remember(sessionStateKey) { mutableLongStateOf(-1L) }

    val dominantColor by produceState<Color?>(initialValue = null, key1 = albumArtBitmap) {
        value = albumArtBitmap?.let { bmp ->
            withContext(Dispatchers.Default) {
                val palette = Palette.from(bmp).generate()
                val swatch = palette.vibrantSwatch ?: palette.mutedSwatch ?: palette.dominantSwatch
                swatch?.rgb?.let { Color(it) }
            }
        }
    }
    val fallbackAccent = MiuixTheme.colorScheme.primary
    val accessibleAccent = remember(dominantColor, fallbackAccent, isDark) {
        dominantColor?.let {
            resolveAccessibleAccentColor(it, fallbackAccent, isDark)
        } ?: fallbackAccent
    }
    LaunchedEffect(accessibleAccent, dominantColor) {
        onAmbientColorChanged(if (dominantColor != null) accessibleAccent else null)
    }
    val animatedAccent by animateColorAsState(
        targetValue = accessibleAccent,
        animationSpec = tween(500),
        label = "accent",
    )

    val openApp = { openMediaApp(context, controller, appName, onOpened = onOpenApp) }
    val openAppModifier = Modifier.clickable(onClick = openApp)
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
    val currentProgress = if (duration > 0L) {
        (effectivePosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayProgress = if (isDragging) dragProgress else currentProgress
    val displayedPositionMs = if (isDragging && duration > 0L) {
        (dragProgress * duration).toLong()
    } else {
        effectivePosition
    }

    val primaryStatus = when {
        isPrimary && primaryIsInstrumental -> stringResource(R.string.main_instrumental_marked)
        isPrimary && !primaryLyricSource.isNullOrBlank() ->
            stringResource(R.string.main_lyric_source_fmt, primaryLyricSource)
        else -> null
    }
    val effectiveLyric = primaryLyric?.text ?: parsedLyricFromTitle

    @Composable
    fun AlbumArtBox(artSize: Dp) {
        val artCorner = if (compactLandscape) 14.dp else 16.dp
        val artShape = remember(artCorner) { RoundedCornerShape(artCorner) }
        Box(
            modifier = Modifier
                .size(artSize)
                .clip(artShape)
                .border(
                    width = 0.5.dp,
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.14f else 0.08f),
                    shape = artShape,
                )
                .then(openAppModifier),
        ) {
            if (albumArtBitmap != null) {
                Image(
                    bitmap = albumArtBitmap.asImageBitmap(),
                    contentDescription = "Album Art",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MiuixTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music_note),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.size(if (compactLandscape) 24.dp else 30.dp),
                    )
                }
            }

            if (appIcon != null) {
                val badgeSize = if (compactLandscape) 18.dp else 20.dp
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(if (compactLandscape) 3.dp else 4.dp)
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = appIcon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(if (compactLandscape) 14.dp else 16.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }

    @Composable
    fun TrackInfoColumn(modifier: Modifier = Modifier) {
        Column(modifier = modifier) {
            Text(
                text = title,
                fontSize = if (compactLandscape) 16.sp else 18.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = artist,
                fontSize = if (compactLandscape) 13.sp else 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(if (compactLandscape) 3.dp else 5.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(animatedAccent),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = appName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = animatedAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (primaryStatus != null) {
                    Text(
                        text = " · $primaryStatus",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }

    @Composable
    fun LyricCapsule(modifier: Modifier = Modifier) {
        val capsuleShape = remember { RoundedCornerShape(16.dp) }
        val capsuleBg = if (internalBackdrop != null) {
            MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.07f else 0.045f)
        } else {
            MiuixTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.42f else 0.55f)
        }
        val capsuleRim = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.05f)
        val primaryFontSize = if (compactLandscape) 14.sp else 15.sp
        val primaryLineHeight = if (compactLandscape) 19.sp else 21.sp

        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(capsuleShape)
                .background(capsuleBg, capsuleShape)
                .border(0.5.dp, capsuleRim, capsuleShape)
                .clickable(enabled = effectiveLyric != null) {
                    effectiveLyric?.let {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Lyric", it))
                        Toast.makeText(context, context.getString(R.string.toast_copied), Toast.LENGTH_SHORT).show()
                    }
                }
                .padding(
                    horizontal = if (compactLandscape) 12.dp else 14.dp,
                    vertical = if (compactLandscape) 9.dp else 11.dp,
                ),
        ) {
            when {
                effectiveLyric != null && primaryLyric != null -> {
                    MiuixMediaLyricText(
                        preview = primaryLyric,
                        wordLine = primaryWordLine,
                        sidecarTimings = primarySidecarTimings,
                        color = animatedAccent,
                        playbackState = playbackState,
                        fallbackPositionMs = primaryProgress?.position,
                        hostLifecycleOwner = hostLifecycleOwner,
                        compactLandscape = compactLandscape,
                    )
                }

                effectiveLyric != null -> {
                    MiuixMediaLyricLine(
                        text = AnnotatedString(effectiveLyric),
                        color = animatedAccent,
                        fontSize = primaryFontSize,
                        lineHeight = primaryLineHeight,
                        fontWeight = FontWeight.Medium,
                        lines = 2,
                    )
                }

                isPrimary -> {
                    val placeholderText = when {
                        primaryIsInstrumental -> stringResource(R.string.main_no_lyrics)
                        primaryHasTimeline -> stringResource(
                            R.string.main_lyrics_sync_placeholder_fmt,
                            formatPlaybackTime(position),
                            formatPlaybackTime(duration),
                        )
                        primaryLyricResolveState == LyricRepository.LyricResolveState.NOT_FOUND ->
                            stringResource(R.string.main_lyrics_not_found)
                        else -> stringResource(R.string.main_waiting_for_lyrics)
                    }
                    Text(
                        text = placeholderText,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        fontStyle = FontStyle.Italic,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                else -> {
                    Text(
                        text = stringResource(R.string.main_lyrics_unavailable),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        fontStyle = FontStyle.Italic,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    @Composable
    fun ProgressSection() {
        Column(modifier = Modifier.fillMaxWidth()) {
            Slider(
                value = displayProgress,
                onValueChange = {
                    isDragging = true
                    dragProgress = it
                },
                onValueChangeFinished = {
                    isDragging = false
                    if (duration > 0L) {
                        seekOriginPosition = position
                        pendingSeekPosition = (dragProgress * duration).toLong()
                        pendingSeekStartedAt = SystemClock.elapsedRealtime()
                        controller.transportControls.seekTo(pendingSeekPosition)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                height = if (compactLandscape) 8.dp else 10.dp,
                colors = SliderDefaults.sliderColors(
                    foregroundColor = animatedAccent,
                    backgroundColor = MiuixTheme.colorScheme.onSurface.copy(
                        alpha = if (isDark) 0.14f else 0.10f,
                    ),
                    thumbColor = animatedAccent,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val timestampStyle = MiuixTheme.textStyles.footnote1.copy(
                    fontFeatureSettings = "tnum",
                )
                Text(
                    text = formatPlaybackTime(displayedPositionMs),
                    fontSize = 11.sp,
                    style = timestampStyle,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = formatPlaybackTime(duration),
                    fontSize = 11.sp,
                    style = timestampStyle,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    @Composable
    fun TransportRow() {
        val playButtonSize = if (compactLandscape) 46.dp else 56.dp
        val sideButtonSize = if (compactLandscape) 42.dp else 46.dp
        val sideIconSize = if (compactLandscape) 22.dp else 24.dp
        val playIconSize = if (compactLandscape) 24.dp else 28.dp

        val playInteraction = remember { MutableInteractionSource() }
        val playPressed by playInteraction.collectIsPressedAsState()
        val playScale by animateFloatAsState(
            targetValue = if (playPressed) 0.92f else 1f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
            label = "playScale",
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                space = if (compactLandscape) 20.dp else 24.dp,
                alignment = Alignment.CenterHorizontally,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportSideButton(
                onClick = { controller.transportControls.skipToPrevious() },
                size = sideButtonSize,
                iconSize = sideIconSize,
                iconRes = R.drawable.ic_skip_previous,
                contentDescription = "Previous",
                isDark = isDark,
                backdrop = internalBackdrop,
            )

            Box(
                modifier = Modifier
                    .size(playButtonSize)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .clip(CircleShape)
                    .background(animatedAccent, CircleShape)
                    .clickable(
                        interactionSource = playInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            if (isPlaying) controller.transportControls.pause()
                            else controller.transportControls.play()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = onAccentContentColor(animatedAccent),
                    modifier = Modifier.size(playIconSize),
                )
            }

            TransportSideButton(
                onClick = { controller.transportControls.skipToNext() },
                size = sideButtonSize,
                iconSize = sideIconSize,
                iconRes = R.drawable.ic_skip_next,
                contentDescription = "Next",
                isDark = isDark,
                backdrop = internalBackdrop,
            )
        }
    }

    if (compactLandscape) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(0.47f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AlbumArtBox(artSize = 58.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    TrackInfoColumn(modifier = Modifier.weight(1f))
                    if (showOnlineLyricRematch) {
                        Spacer(modifier = Modifier.width(8.dp))
                        OnlineRematchCircleButton(
                            onClick = onOpenOnlineLyricRematch,
                            accentColor = animatedAccent,
                            isDark = isDark,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                ProgressSection()
            }
            Column(modifier = Modifier.weight(0.53f)) {
                LyricCapsule(modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(12.dp))
                TransportRow()
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AlbumArtBox(artSize = 68.dp)
                Spacer(modifier = Modifier.width(14.dp))
                TrackInfoColumn(modifier = Modifier.weight(1f))
                if (showOnlineLyricRematch) {
                    Spacer(modifier = Modifier.width(8.dp))
                    OnlineRematchCircleButton(
                        onClick = onOpenOnlineLyricRematch,
                        accentColor = animatedAccent,
                        isDark = isDark,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LyricCapsule(modifier = Modifier.fillMaxWidth())

            Spacer(modifier = Modifier.height(14.dp))
            ProgressSection()

            Spacer(modifier = Modifier.height(10.dp))
            TransportRow()
        }
    }
}

@Composable
private fun OnlineRematchCircleButton(
    onClick: () -> Unit,
    accentColor: Color,
    isDark: Boolean,
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                color = accentColor.copy(alpha = if (isDark) 0.16f else 0.11f),
                shape = CircleShape,
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
            contentDescription = stringResource(R.string.online_lyric_rematch_entry),
            tint = accentColor,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun MiuixMediaLyricText(
    preview: HomeLyricPreviewDisplay.Preview,
    wordLine: LyricLine?,
    sidecarTimings: LineSidecarTimings?,
    color: Color,
    playbackState: PlaybackState?,
    fallbackPositionMs: Long?,
    hostLifecycleOwner: LifecycleOwner,
    compactLandscape: Boolean,
) {
    val primaryFontSize = if (compactLandscape) 14.sp else 15.sp
    val primaryLineHeight = if (compactLandscape) 19.sp else 21.sp
    val secondaryFontSize = if (compactLandscape) 12.sp else 13.sp
    val secondaryLineHeight = if (compactLandscape) 17.sp else 18.sp

    CompositionLocalProvider(LocalLifecycleOwner provides hostLifecycleOwner) {
        val highlighted = rememberHighlightedLyricPreview(
            preview = preview,
            wordLine = wordLine,
            color = color,
            playbackState = playbackState,
            fallbackPositionMs = fallbackPositionMs,
            sidecarTimings = sidecarTimings,
        )
        if (preview.secondary == null) {
            MiuixMediaLyricLine(
                text = highlighted,
                color = color,
                fontSize = primaryFontSize,
                lineHeight = primaryLineHeight,
                fontWeight = FontWeight.Medium,
                lines = 2,
            )
        } else {
            Column {
                MiuixMediaLyricLine(
                    text = highlighted.subSequence(0, preview.primary.length),
                    color = color,
                    fontSize = primaryFontSize,
                    lineHeight = primaryLineHeight,
                    fontWeight = FontWeight.Medium,
                    lines = 1,
                )
                Spacer(modifier = Modifier.height(2.dp))
                MiuixMediaLyricLine(
                    text = highlighted.subSequence(preview.primary.length + 1, highlighted.length),
                    color = color,
                    fontSize = secondaryFontSize,
                    lineHeight = secondaryLineHeight,
                    fontWeight = FontWeight.Normal,
                    lines = 1,
                )
            }
        }
    }
}

@Composable
private fun MiuixMediaLyricLine(
    text: AnnotatedString,
    color: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    fontWeight: FontWeight,
    lines: Int,
) {
    val mergedStyle = MiuixTheme.textStyles.main.copy(
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = fontWeight,
    )
    BasicText(
        text = text,
        style = mergedStyle,
        minLines = lines,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun TransportSideButton(
    onClick: () -> Unit,
    size: Dp,
    iconSize: Dp,
    iconRes: Int,
    contentDescription: String,
    isDark: Boolean,
    backdrop: Backdrop?,
) {
    if (backdrop != null && isRuntimeShaderSupported()) {
        GlassIconButton(
            onClick = onClick,
            backdrop = backdrop,
            inheritTopBarMaterial = false,
            style = GlassDefaults.style(isDark),
            material = GlassMaterials.puredThinGlass(isDark),
            size = size,
            fill = Color.Transparent,
            stroke = GlassEdgeStrokes.forTheme(isDark),
            shadow = null,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize),
            )
        }
    } else {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.90f else 1f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
            label = "sideScale",
        )
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.05f),
                    shape = CircleShape,
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

private fun resolveAccessibleAccentColor(
    raw: Color,
    fallback: Color,
    isDark: Boolean,
): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(raw.toArgb(), hsl)
    if (hsl[1] < 0.08f) return fallback
    hsl[1] = hsl[1].coerceIn(0.38f, 0.85f)
    hsl[2] = if (isDark) {
        hsl[2].coerceIn(0.58f, 0.78f)
    } else {
        hsl[2].coerceIn(0.30f, 0.48f)
    }
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun onAccentContentColor(accent: Color): Color =
    if (accent.luminance() > 0.46f) Color(0xFF141414) else Color.White

private fun isOnlineLyricSource(apiPath: String?): Boolean {
    return apiPath == "Online API" || apiPath == "Online Cache"
}

private fun formatPrimaryLyricSource(
    apiPath: String?,
    sourceLabel: String?,
    sourceApp: String?,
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

private fun formatPlaybackTime(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}
