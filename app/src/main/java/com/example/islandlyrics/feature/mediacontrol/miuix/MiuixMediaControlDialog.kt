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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.ColorUtils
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
import com.example.islandlyrics.feature.main.lyricsPlaybackRequest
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
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SeekSyncThresholdMs = 250L
private const val SeekFallbackTimeoutMs = 4000L
private val MediaDialogCornerRadius = 32.dp

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MiuixMediaControlDialog(
    show: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val hostLifecycleOwner = LocalLifecycleOwner.current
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
    val primarySession by MediaMonitorService.primarySessionPlayback.collectAsState()
    val playbackRequest = remember(repoMetadata, repoParsedLyrics, primarySession?.token) {
        repoMetadata.lyricsPlaybackRequest(primarySession?.token)?.takeIf {
            repoParsedLyrics.playbackLines().isNotEmpty()
        }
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
                else -> 420.dp
            }
            val colorScheme = MiuixTheme.colorScheme
            val textStyles = MiuixTheme.textStyles
            val isDark = colorScheme.surface.luminance() < 0.5f
            val dialogColors = if (!isDark) {
                val secondaryVariant = lerpColor(colorScheme.surface, Color.Black, 0.08f)
                colorScheme.copy(
                    secondaryVariant = secondaryVariant,
                    disabledSecondaryVariant = secondaryVariant.copy(alpha = 0.72f),
                )
            } else {
                colorScheme
            }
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
                    val horizontalMarginPx = with(density) { 12.dp.roundToPx() }
                    val bottomOffsetPx = with(density) { 16.dp.roundToPx() }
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
                val baseBlurRadius = if (useSoftGlass) 100f else 130f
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

            val panelShape = remember { GlassShape(MediaDialogCornerRadius) }
            val frostedEdgeStroke = if (frostedEdgeHighlightActive) {
                miuixBlurEdgeStroke(colorScheme.surface, MiuixBlurEdgeSize.BIG)
            } else {
                null
            }
            val panelSurfaceColor = when {
                windowBlurActive && useSoftGlass ->
                    colorScheme.surface.copy(alpha = if (isDark) 0.48f else 0.54f)
                windowBlurActive ->
                    colorScheme.surface.copy(alpha = if (isDark) 0.66f else 0.72f)
                else -> colorScheme.surface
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

            fun launchFullLyrics() {
                val expected = playbackRequest ?: return
                val page = whitelistedControllers.getOrNull(pagerState.currentPage) ?: return
                if (page.sessionToken != expected.session || activeControllers.none { it.sessionToken == expected.session }) return
                val primary = MediaMonitorService.primarySessionPlayback.value?.token
                if (repo.liveMetadata.value.lyricsPlaybackRequest(primary) != expected) return
                if (repo.liveParsedLyrics.value.playbackLines().isEmpty()) return
                context.startActivity(MainActivity.lyricsPlaybackIntent(context, expected))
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

            MiuixTheme(colors = dialogColors, textStyles = textStyles) {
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
                        .clip(panelShape)
                        .background(panelSurfaceColor)
                        .let { mod ->
                            when {
                                windowBlurActive && canRenderSoftGlass -> mod.edgeStroke(
                                    shape = panelShape,
                                    stroke = GlassDialogDefaults.stroke(),
                                )
                                frostedEdgeStroke != null -> mod.edgeStroke(
                                    shape = panelShape,
                                    stroke = frostedEdgeStroke,
                                )
                                else -> mod.border(
                                    width = 0.5.dp,
                                    color = (if (isDark) Color.White else Color.Black).copy(
                                        alpha = if (isDark) 0.10f else 0.06f,
                                    ),
                                    shape = panelShape,
                                )
                            }
                        },
                ) {
                    val pageToken = whitelistedControllers.getOrNull(pagerState.currentPage)?.sessionToken
                    val isCurrentPagePrimary = pageToken != null && pageToken == mediaCards.primaryToken

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(dragToDismissModifier)
                                .padding(
                                    start = if (isCompactLandscape) 20.dp else 24.dp,
                                    end = if (isCompactLandscape) 12.dp else 16.dp,
                                    top = if (isCompactLandscape) 12.dp else 18.dp,
                                    bottom = if (isCompactLandscape) 6.dp else 12.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.media_control_title),
                                style = MiuixTheme.textStyles.title4,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Spacer(modifier = Modifier.weight(1f))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isCurrentPagePrimary && showOnlineLyricRematch) {
                                    IconButton(
                                        onClick = {
                                            context.startActivity(Intent(context, OnlineLyricDebugActivity::class.java))
                                            triggerDismiss()
                                        },
                                        minWidth = 36.dp,
                                        minHeight = 36.dp,
                                    ) {
                                        Icon(
                                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                                            contentDescription = stringResource(R.string.online_lyric_rematch_entry),
                                            tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                if (restoreDesktopLyrics != null) {
                                    IconButton(
                                        onClick = restoreDesktopLyrics,
                                        minWidth = 36.dp,
                                        minHeight = 36.dp,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_desktop_lyrics),
                                            contentDescription = stringResource(R.string.settings_floating_lyrics_show),
                                            tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = launchHomeApp,
                                    minWidth = 36.dp,
                                    minHeight = 36.dp,
                                ) {
                                    Icon(
                                        painter = painterResource(R.mipmap.ic_launcher_monochrome),
                                        contentDescription = stringResource(R.string.app_name),
                                        tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                                        modifier = Modifier.requiredSize(30.dp),
                                    )
                                }

                                if (isHyperOsSupported) {
                                    IconButton(
                                        onClick = launchMiPlay,
                                        minWidth = 36.dp,
                                        minHeight = 36.dp,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_miplay),
                                            contentDescription = stringResource(R.string.action_miplay),
                                            tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }

                                if (BuildConfig.DEBUG) {
                                    IconButton(
                                        onClick = {
                                            Toast.makeText(
                                                context,
                                                "$statusMessage (Whitelisted: ${enabledControllers.size})",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        },
                                        minWidth = 36.dp,
                                        minHeight = 36.dp,
                                    ) {
                                        Icon(
                                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Info),
                                            contentDescription = stringResource(R.string.media_status),
                                            tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (whitelistedControllers.isNotEmpty()) {
                            val sessionTokens = remember(whitelistedControllers) {
                                whitelistedControllers.map { it.sessionToken }
                            }
                            val pageHeights = remember(isCompactLandscape) {
                                mutableStateMapOf<Any, Int>()
                            }
                            LaunchedEffect(sessionTokens) {
                                pageHeights.keys.retainAll(sessionTokens.toSet())
                            }
                            val minPageHeight = with(density) {
                                (pageHeights.values.maxOrNull() ?: 0).toDp()
                            }

                            HorizontalPager(
                                state = pagerState,
                                contentPadding = PaddingValues(horizontal = 0.dp),
                                pageSpacing = 16.dp,
                                beyondViewportPageCount = if (whitelistedControllers.size > 1) 1 else 0,
                                verticalAlignment = Alignment.Top,
                                key = { page -> whitelistedControllers[page].sessionToken },
                            ) { page ->
                                val controller = whitelistedControllers[page]
                                val isPrimary = controller.sessionToken == mediaCards.primaryToken

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = minPageHeight),
                                    contentAlignment = Alignment.TopStart,
                                ) {
                                    MiuixMediaSessionLayout(
                                        controller = controller,
                                        context = context,
                                        isPrimary = isPrimary,
                                        primaryMetadata = repoMetadata.takeIf { isPrimary },
                                        primaryAlbumArt = repoAlbumArt.takeIf { isPrimary },
                                        primaryLyric = homeLyricPreview.takeIf { isPrimary },
                                        primaryWordLine = previewWordLine.takeIf { isPrimary },
                                        primarySidecarTimings = previewSidecarTimings.takeIf { isPrimary },
                                        primaryHasTimeline = isPrimary && repoParsedLyrics?.lines?.isNotEmpty() == true,
                                        primaryLyricResolveState = repoLyricResolveState,
                                        primaryProgress = if (isPrimary) repoProgress else null,
                                        primaryLyricSource = if (isPrimary) primaryLyricSource else null,
                                        primaryIsInstrumental = isPrimary && isCurrentTrackInstrumental,
                                        compactLandscape = isCompactLandscape,
                                        isDark = isDark,
                                        hostLifecycleOwner = hostLifecycleOwner,
                                        modifier = Modifier.onSizeChanged { size ->
                                            if (pageHeights[controller.sessionToken] != size.height) {
                                                pageHeights[controller.sessionToken] = size.height
                                            }
                                        },
                                        onOpenApp = triggerDismiss,
                                    )
                                }
                            }

                            if (whitelistedControllers.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = if (isCompactLandscape) 8.dp else 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    repeat(whitelistedControllers.size) { iteration ->
                                        val active = pagerState.currentPage == iteration
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 3.dp)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    MiuixTheme.colorScheme.onSurface.copy(
                                                        alpha = if (active) 0.65f else 0.18f,
                                                    ),
                                                ),
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_music_note),
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.media_control_no_sessions),
                                    textAlign = TextAlign.Center,
                                    fontSize = 14.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = if (isCompactLandscape) 20.dp else 24.dp,
                                    end = if (isCompactLandscape) 20.dp else 24.dp,
                                    top = if (isCompactLandscape) 12.dp else 18.dp,
                                    bottom = if (isCompactLandscape) 14.dp else 22.dp,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val buttonMargin = if (isCompactLandscape) {
                                PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            } else {
                                ButtonDefaults.InsideMargin
                            }
                            if (isCurrentPagePrimary && pageToken == playbackRequest?.session) {
                                TextButton(
                                    text = stringResource(R.string.media_control_close),
                                    onClick = triggerDismiss,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.textButtonColors(),
                                    insideMargin = buttonMargin,
                                )
                                TextButton(
                                    text = stringResource(R.string.lyrics_playback_open_short),
                                    onClick = ::launchFullLyrics,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                    insideMargin = buttonMargin,
                                )
                            } else {
                                TextButton(
                                    text = stringResource(R.string.media_control_close),
                                    onClick = triggerDismiss,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.textButtonColors(),
                                    insideMargin = buttonMargin,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixMediaSessionLayout(
    controller: MediaController,
    context: Context,
    isPrimary: Boolean,
    primaryMetadata: LyricRepository.MediaInfo?,
    primaryAlbumArt: Bitmap?,
    primaryLyric: HomeLyricPreviewDisplay.Preview?,
    primaryWordLine: LyricLine?,
    primarySidecarTimings: LineSidecarTimings?,
    primaryHasTimeline: Boolean,
    primaryLyricResolveState: LyricRepository.LyricResolveState,
    primaryProgress: LyricRepository.PlaybackProgress?,
    primaryLyricSource: String?,
    primaryIsInstrumental: Boolean,
    compactLandscape: Boolean = false,
    isDark: Boolean,
    hostLifecycleOwner: LifecycleOwner,
    modifier: Modifier = Modifier,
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
    val displayTitle = primaryMetadata?.title?.takeIf { it.isNotBlank() } ?: title
    val displayArtist = primaryMetadata?.artist?.takeIf { it.isNotBlank() } ?: artist
    val duration = if (isPrimary) {
        primaryProgress?.duration?.takeIf { it > 0L }
            ?: primaryMetadata?.duration?.takeIf { it > 0L }
            ?: metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)
            ?: 0L
    } else {
        metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    }
    val position = if (isPrimary) primaryProgress?.position ?: 0L else playbackState?.position ?: 0L
    val sessionStateKey = buildString {
        append(pkg)
        append('|')
        append(displayTitle)
        append('|')
        append(displayArtist)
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
        val artShape = remember(compactLandscape) {
            GlassShape(if (compactLandscape) 18.dp else 20.dp)
        }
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
                    contentDescription = stringResource(R.string.main_album_art_cd),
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
                        modifier = Modifier.size(if (compactLandscape) 28.dp else 34.dp),
                    )
                }
            }

            if (appIcon != null) {
                val badgeSize = if (compactLandscape) 22.dp else 26.dp
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(if (compactLandscape) 4.dp else 6.dp)
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = appIcon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(if (compactLandscape) 16.dp else 19.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }

    @Composable
    fun HeroSection(artSize: Dp) {
        val playInteraction = remember { MutableInteractionSource() }
        val playPressed by playInteraction.collectIsPressedAsState()
        val playScale by animateFloatAsState(
            targetValue = if (playPressed) 0.90f else 1f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
            label = "playScale",
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArtBox(artSize = artSize)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = artSize),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = displayTitle,
                        fontSize = if (compactLandscape) 18.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = displayArtist,
                        fontSize = if (compactLandscape) 13.sp else 14.sp,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { controller.transportControls.skipToPrevious() },
                        minWidth = 40.dp,
                        minHeight = 40.dp,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_previous),
                            contentDescription = stringResource(R.string.action_previous),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(if (compactLandscape) 24.dp else 28.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(if (compactLandscape) 40.dp else 44.dp)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .clip(CircleShape)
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
                            contentDescription = stringResource(if (isPlaying) R.string.action_pause else R.string.action_play),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(if (compactLandscape) 30.dp else 36.dp),
                        )
                    }

                    IconButton(
                        onClick = { controller.transportControls.skipToNext() },
                        minWidth = 40.dp,
                        minHeight = 40.dp,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next),
                            contentDescription = stringResource(R.string.action_next),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(if (compactLandscape) 24.dp else 28.dp),
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun LyricBlock(modifier: Modifier = Modifier) {
        val lyricShape = remember { RoundedCornerShape(8.dp) }
        val primaryFontSize = if (compactLandscape) 14.sp else 15.sp
        val primaryLineHeight = if (compactLandscape) 19.sp else 21.sp

        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(lyricShape)
                .clickable(enabled = effectiveLyric != null) {
                    effectiveLyric?.let {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Lyric", it))
                        Toast.makeText(context, context.getString(R.string.toast_copied), Toast.LENGTH_SHORT).show()
                    }
                }
                .padding(vertical = 2.dp),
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
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (primaryStatus != null) "$appName · $primaryStatus" else appName,
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    @Composable
    fun ProgressSection() {
        Column(modifier = Modifier.fillMaxWidth()) {
            HyperOsMediaSeekBar(
                value = displayProgress,
                enabled = duration > 0L,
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
                isDark = isDark,
            )
            Spacer(modifier = Modifier.height(2.dp))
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
                    fontSize = 12.sp,
                    style = timestampStyle,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = formatPlaybackTime(duration),
                    fontSize = 12.sp,
                    style = timestampStyle,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    if (compactLandscape) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(0.48f)) {
                HeroSection(artSize = 84.dp)
            }
            Column(modifier = Modifier.weight(0.52f)) {
                ProgressSection()
                Spacer(modifier = Modifier.height(8.dp))
                LyricBlock(modifier = Modifier.fillMaxWidth())
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            HeroSection(artSize = 104.dp)
            Spacer(modifier = Modifier.height(16.dp))
            ProgressSection()
            Spacer(modifier = Modifier.height(12.dp))
            LyricBlock(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun HyperOsMediaSeekBar(
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    var isInteracting by remember { mutableStateOf(false) }

    val trackHeight by animateDpAsState(
        targetValue = if (isInteracting) 12.dp else 6.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "seekTrackHeight",
    )
    val activeColor = MiuixTheme.colorScheme.onSurface
    val trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.22f else 0.14f)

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
                color = trackColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackH),
                cornerRadius = corner,
            )

            val clamped = value.coerceIn(0f, 1f)
            val fillWidth = (trackH + (size.width - trackH) * clamped).coerceIn(trackH, size.width)
            val fillLeft = if (isRtl) size.width - fillWidth else 0f
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(fillLeft, topY),
                size = Size(fillWidth, trackH),
                cornerRadius = corner,
            )
        }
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
