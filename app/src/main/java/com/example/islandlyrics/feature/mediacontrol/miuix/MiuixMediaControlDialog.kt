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
import com.example.islandlyrics.R
import com.example.islandlyrics.runtime.media.MediaSessionVisibilityBridge
import com.example.islandlyrics.runtime.media.openMediaApp
import com.example.islandlyrics.ui.overlay.floating.rememberFloatingLyricsRestoreAction
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.runtime.service.MediaMonitorService
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.feature.main.HomeLyricPreviewDisplay
import com.example.islandlyrics.feature.main.rememberHighlightedLyricPreview
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.feature.main.rememberMediaSessionCards
import com.example.islandlyrics.feature.main.MainActivity
import com.example.islandlyrics.feature.onlinelyricdebug.OnlineLyricDebugActivity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import android.os.Build
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.WindowSizeTier
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val SeekSyncThresholdMs = 250L
private const val SeekFallbackTimeoutMs = 4000L

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MiuixMediaControlDialog(
    show: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeControllers by remember { mutableStateOf<List<MediaController>>(emptyList()) }
    var statusMessage by remember { mutableStateOf(context.getString(R.string.media_control_scanning)) }

    // Check for HyperOS 3.0.300+
    val isHyperOsSupported = remember { RomUtils.isHyperOsVersionAtLeast(3, 0, 300) }

    // Load controllers & Listen for changes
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
        } catch (e: SecurityException) {
            statusMessage = context.getString(R.string.media_control_perm_required)
        } catch (e: Exception) {
            statusMessage = context.getString(R.string.media_control_error_prefix, e.message)
        }

        onDispose {
            try {
                mediaSessionManager.removeOnActiveSessionsChangedListener(listener)
            } catch (e: Exception) {}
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
    val mediaCards = rememberMediaSessionCards(enabledControllers, repoMetadata)
    val whitelistedControllers = mediaCards.controllers
    val repoLyric by repo.liveLyric.observeAsState()
    val repoProgress by repo.liveProgress.observeAsState()
    val repoParsedLyrics by repo.liveParsedLyrics.observeAsState()
    val repoCurrentLine by repo.liveCurrentLine.observeAsState()
    val previewWordLine = HomeLyricPreviewDisplay.wordLine(repoCurrentLine, repoParsedLyrics, repoLyric)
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
        nextLine = repoNextLine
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
        repoLyric?.lyric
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
                    useRawMetadata = rule.useRawMetadataForOnlineMatching
                ).isInstrumental
            }
        }
    }
    val activeParsedLyrics = repoParsedLyrics?.takeIf { it.lines.isNotEmpty() }
    val primaryLyricSource = formatPrimaryLyricSource(
        apiPath = activeParsedLyrics?.apiPath ?: repoLyric?.apiPath,
        sourceLabel = activeParsedLyrics?.sourceLabel,
        sourceApp = repoLyric?.sourceApp
    )
    val showOnlineLyricRematch = !OfflineModeManager.isEnabled(context) &&
        (isOnlineLyricSource(repoLyric?.apiPath) ||
            isOnlineLyricSource(repoParsedLyrics?.apiPath) ||
            (repoLyric?.lyric.isNullOrBlank() && repoParsedLyrics?.lines.isNullOrEmpty()))

    val blurEnabled = remember {
        AppPreferences.of(context).getBoolean(AppPreferences.Keys.CARD_BLUR_ENABLED, false)
    }

    var visibleState by remember { mutableStateOf(false) }
    var dismissRequested by remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) visibleState = true
    }
    val triggerDismiss = {
        if (!dismissRequested) {
            dismissRequested = true
            visibleState = false
        }
    }
    val restoreDesktopLyrics = rememberFloatingLyricsRestoreAction(triggerDismiss)

    if (show || visibleState) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = triggerDismiss,
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            val view = androidx.compose.ui.platform.LocalView.current
            val density = LocalDensity.current
            val layoutInfo = LocalAppWindowLayout.current
            val useCenteredMediaWindow = layoutInfo.useNavigationRail
            val isCompactLandscape = layoutInfo.tier == WindowSizeTier.CompactLandscape
            val maxMediaWindowWidthDp = when (layoutInfo.tier) {
                WindowSizeTier.CompactLandscape -> 580.dp
                WindowSizeTier.CompactPortrait -> Dp.Unspecified
                else -> 460.dp
            }

            SideEffect {
                val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
                if (window != null) {
                    val horizontalMarginPx = with(density) { 16.dp.roundToPx() }
                    val bottomOffsetPx = with(density) { 32.dp.roundToPx() }
                    val cornerRadiusPx = with(density) { 28.dp.toPx() }
                    window.setGravity(
                        if (useCenteredMediaWindow) android.view.Gravity.CENTER else android.view.Gravity.BOTTOM
                    )
                    val params = window.attributes
                    val availableWidthPx = (view.resources.displayMetrics.widthPixels - horizontalMarginPx * 2).coerceAtLeast(0)
                    params.width = if (maxMediaWindowWidthDp != Dp.Unspecified) {
                        minOf(availableWidthPx, with(density) { maxMediaWindowWidthDp.roundToPx() })
                    } else {
                        availableWidthPx
                    }
                    params.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT
                    params.y = if (useCenteredMediaWindow) 0 else bottomOffsetPx
                    window.attributes = params

                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    window.setDimAmount(0f)
                    window.setBackgroundDrawable(
                        GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = cornerRadiusPx
                            setColor(android.graphics.Color.TRANSPARENT)
                        }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        try {
                            window.setBackgroundBlurRadius(
                                if (blurEnabled && visibleState) 140 else 0
                            )
                        } catch (_: Exception) {}
                    }
                }
            }

            val scale by animateFloatAsState(
                targetValue = if (visibleState) 1f else 0.8f,
                animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 300f),
                finishedListener = {
                    if (!visibleState && dismissRequested) {
                        onDismiss()
                    }
                },
                label = "scale"
            )
            val alpha by animateFloatAsState(
                targetValue = if (visibleState) 1f else 0f,
                animationSpec = tween(200),
                label = "alpha"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                androidx.compose.material3.Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = (layoutInfo.heightDp - 32.dp).coerceAtLeast(240.dp))
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                            transformOrigin = if (useCenteredMediaWindow) {
                                androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                            } else {
                                androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                            }
                        },
                    shape = RoundedCornerShape(28.dp),
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = MiuixTheme.colorScheme.surface.copy(alpha = if (blurEnabled) 0.38f else 0.92f)
                    ),
                    elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(if (isCompactLandscape) 12.dp else 16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 10.dp else 16.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            Text(
                                text = stringResource(R.string.media_control_title),
                                color = MiuixTheme.colorScheme.onSurface,
                                fontSize = if (isCompactLandscape) 16.sp else 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(
                                    top = if (isCompactLandscape) 2.dp else 4.dp,
                                    bottom = if (isCompactLandscape) 2.dp else 8.dp
                                )
                            )
                        }
                        if (whitelistedControllers.isNotEmpty()) {
                            val pagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { whitelistedControllers.size })

                            androidx.compose.foundation.pager.HorizontalPager(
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
                                    primaryLyric = homeLyricPreview.takeIf { isPrimary },
                                    primaryWordLine = previewWordLine.takeIf { isPrimary },
                                    primaryHasTimeline = isPrimary && repoParsedLyrics?.lines?.isNotEmpty() == true,
                                    primaryLyricResolveState = repoLyricResolveState,
                                    primaryProgress = if (isPrimary) repoProgress else null,
                                    primaryLyricSource = if (isPrimary) primaryLyricSource else null,
                                    primaryIsInstrumental = isPrimary && isCurrentTrackInstrumental,
                                    showOnlineLyricRematch = isPrimary && showOnlineLyricRematch,
                                    compactLandscape = isCompactLandscape,
                                    onOpenOnlineLyricRematch = {
                                        context.startActivity(Intent(context, OnlineLyricDebugActivity::class.java))
                                        triggerDismiss()
                                    },
                                    onOpenApp = {
                                        triggerDismiss()
                                    }
                                )
                            }

                            if (whitelistedControllers.size > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    repeat(whitelistedControllers.size) { iteration ->
                                        val active = pagerState.currentPage == iteration
                                        val color = if (active) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            MiuixTheme.colorScheme.surfaceVariant
                                        }
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 4.dp)
                                                .height(8.dp)
                                                .width(if (active) 28.dp else 8.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.media_control_no_sessions), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (restoreDesktopLyrics != null) {
                                IconButton(
                                    onClick = restoreDesktopLyrics,
                                    modifier = Modifier.background(MiuixTheme.colorScheme.surfaceVariant, CircleShape)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_desktop_lyrics),
                                        contentDescription = stringResource(R.string.settings_floating_lyrics_show),
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    val intent = Intent(context, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    }
                                    context.startActivity(intent)
                                    triggerDismiss()
                                },
                                modifier = Modifier.background(MiuixTheme.colorScheme.surfaceVariant, CircleShape)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_pill),
                                    contentDescription = "Open Capsulyric",
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            if (isHyperOsSupported) {
                                IconButton(
                                    onClick = {
                                        try {
                                            val intent = Intent()
                                            intent.component = android.content.ComponentName(
                                                "miui.systemui.plugin",
                                                "miui.systemui.miplay.MiPlayDetailActivity"
                                            )
                                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                            context.startActivity(intent)
                                            triggerDismiss()
                                        } catch (e: Exception) {
                                            Toast.makeText(context, context.getString(R.string.media_control_miplay_failed, e.message), Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.background(MiuixTheme.colorScheme.surfaceVariant, CircleShape)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_miplay),
                                        contentDescription = "Mi Play",
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    Toast.makeText(context, "$statusMessage (Whitelisted: ${enabledControllers.size})", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.background(MiuixTheme.colorScheme.surfaceVariant, CircleShape)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_info),
                                    contentDescription = "Status",
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    modifier = Modifier.size(24.dp)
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
    primaryLyric: HomeLyricPreviewDisplay.Preview?,
    primaryWordLine: LyricLine?,
    primaryHasTimeline: Boolean,
    primaryLyricResolveState: LyricRepository.LyricResolveState,
    primaryProgress: LyricRepository.PlaybackProgress?,
    primaryLyricSource: String?,
    primaryIsInstrumental: Boolean,
    showOnlineLyricRematch: Boolean,
    compactLandscape: Boolean = false,
    onOpenOnlineLyricRematch: () -> Unit,
    onOpenApp: (() -> Unit)? = null
) {
    var playbackState by remember(controller) { mutableStateOf(controller.playbackState) }
    var metadata by remember(controller) { mutableStateOf(controller.metadata) }

    DisposableEffect(controller) {
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) { playbackState = state }
            override fun onMetadataChanged(meta: MediaMetadata?) { metadata = meta }
        }
        controller.registerCallback(callback)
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

    val albumArtBitmap = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
    val appName = remember(pkg) { ParserRuleHelper.getAppNameForPackage(context, pkg) }
    val appIcon = remember(pkg) {
        try {
            val pm = context.packageManager
            val drawable = pm.getApplicationIcon(pkg)
            (drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap ?: run {
                val bmp = Bitmap.createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }
        } catch (e: Exception) { null }
    }

    val isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING || playbackState?.state == PlaybackState.STATE_BUFFERING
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
            val palette = Palette.from(bmp).generate()
            val swatch = palette.vibrantSwatch ?: palette.mutedSwatch ?: palette.dominantSwatch
            swatch?.rgb?.let { Color(it) }
        }
    }
    val animatedAccent by animateColorAsState(
        targetValue = dominantColor ?: MiuixTheme.colorScheme.primary,
        animationSpec = tween(600),
        label = "accent"
    )

    val openApp = { openMediaApp(context, controller, appName, onOpened = onOpenApp) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface.copy(alpha = 0.28f),
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                MiuixTheme.colorScheme.surface.copy(alpha = 0.12f),
                                MiuixTheme.colorScheme.surface.copy(alpha = 0.22f)
                            )
                        )
                    )
            )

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
            val currentProgress = if (duration > 0) (effectivePosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
            val displayProgress = if (isDragging) dragProgress else currentProgress
            val primaryStatus = when {
                isPrimary && primaryIsInstrumental -> stringResource(R.string.main_instrumental_marked)
                isPrimary && !primaryLyricSource.isNullOrBlank() ->
                    stringResource(R.string.main_lyric_source_fmt, primaryLyricSource)
                else -> null
            }
            val effectiveLyric = primaryLyric?.text ?: parsedLyricFromTitle

            @Composable
            fun AlbumArtBox(artSize: Dp) {
                Box(
                    modifier = Modifier
                        .size(artSize)
                        .clip(RoundedCornerShape(if (compactLandscape) 12.dp else 16.dp))
                        .then(openAppModifier)
                ) {
                    if (albumArtBitmap != null) {
                        Image(
                            bitmap = albumArtBitmap.asImageBitmap(),
                            contentDescription = "Album Art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MiuixTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_music_note),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(if (compactLandscape) 24.dp else 32.dp)
                            )
                        }
                    }

                    if (appIcon != null) {
                        Image(
                            bitmap = appIcon.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }

            @Composable
            fun TrackInfoColumn(modifier: Modifier = Modifier) {
                Column(modifier = modifier) {
                    Text(
                        text = title,
                        fontSize = if (compactLandscape) 16.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(if (compactLandscape) 2.dp else 4.dp))
                    Text(
                        text = artist,
                        fontSize = if (compactLandscape) 13.sp else 16.sp,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(if (compactLandscape) 2.dp else 4.dp))
                    Text(text = appName, fontSize = 12.sp, color = animatedAccent, maxLines = 1)
                    if (primaryStatus != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = primaryStatus,
                            fontSize = 11.sp,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            @Composable
            fun LyricSection(modifier: Modifier = Modifier) {
                Column(
                    modifier = modifier.clickable(enabled = effectiveLyric != null) {
                        effectiveLyric?.let {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("Lyric", it))
                            Toast.makeText(context, context.getString(R.string.toast_copied), Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    if (effectiveLyric != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "Lyric:", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.tap_to_copy_hint),
                                fontSize = 10.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f)
                            )
                        }
                        Spacer(modifier = Modifier.height(if (compactLandscape) 4.dp else 8.dp))
                        Text(
                            text = if (primaryLyric != null) {
                                rememberHighlightedLyricPreview(
                                    preview = primaryLyric,
                                    wordLine = primaryWordLine,
                                    color = animatedAccent,
                                    playbackState = playbackState,
                                    fallbackPositionMs = primaryProgress?.position,
                                )
                            } else {
                                AnnotatedString(effectiveLyric)
                            },
                            fontSize = if (compactLandscape) 15.sp else 18.sp,
                            fontWeight = FontWeight.Normal,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = animatedAccent,
                            lineHeight = if (compactLandscape) 20.sp else 24.sp
                        )
                    } else if (isPrimary) {
                        Text(text = "Lyric:", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        Spacer(modifier = Modifier.height(if (compactLandscape) 4.dp else 8.dp))
                        Text(
                            text = when {
                                primaryIsInstrumental -> stringResource(R.string.main_no_lyrics)
                                primaryHasTimeline -> stringResource(
                                    R.string.main_lyrics_sync_placeholder_fmt,
                                    formatPlaybackTime(position),
                                    formatPlaybackTime(duration)
                                )
                                primaryLyricResolveState == LyricRepository.LyricResolveState.NOT_FOUND ->
                                    stringResource(R.string.main_lyrics_not_found)
                                else -> stringResource(R.string.main_waiting_for_lyrics)
                            },
                            fontSize = if (compactLandscape) 14.sp else 16.sp,
                            fontStyle = FontStyle.Italic,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    } else {
                        Text(text = "Lyric:", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        Spacer(modifier = Modifier.height(if (compactLandscape) 4.dp else 8.dp))
                        Text(
                            text = stringResource(R.string.main_lyrics_unavailable),
                            fontSize = if (compactLandscape) 14.sp else 16.sp,
                            fontStyle = FontStyle.Italic,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                }
            }

            @Composable
            fun ProgressSlider() {
                Slider(
                    value = displayProgress,
                    onValueChange = {
                        isDragging = true
                        dragProgress = it
                    },
                    onValueChangeFinished = {
                        isDragging = false
                        if (duration > 0) {
                            seekOriginPosition = position
                            pendingSeekPosition = (dragProgress * duration).toLong()
                            pendingSeekStartedAt = SystemClock.elapsedRealtime()
                            controller.transportControls.seekTo(pendingSeekPosition)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    height = if (compactLandscape) 10.dp else 12.dp,
                    colors = SliderDefaults.sliderColors(foregroundColor = animatedAccent, thumbColor = animatedAccent)
                )
            }

            @Composable
            fun TransportRow() {
                val playButtonSize = if (compactLandscape) 46.dp else 56.dp
                val iconSize = if (compactLandscape) 26.dp else 32.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { controller.transportControls.skipToPrevious() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_previous),
                            contentDescription = "Previous",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isPlaying) controller.transportControls.pause()
                            else controller.transportControls.play()
                        },
                        modifier = Modifier.size(playButtonSize).background(animatedAccent, CircleShape)
                    ) {
                        Icon(
                            painter = painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                    IconButton(onClick = { controller.transportControls.skipToNext() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_skip_next),
                            contentDescription = "Next",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }
            }

            if (compactLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(0.48f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AlbumArtBox(artSize = 60.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            TrackInfoColumn(modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        ProgressSlider()
                    }
                    Column(modifier = Modifier.weight(0.52f)) {
                        LyricSection(modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp))
                        if (showOnlineLyricRematch) {
                            Spacer(modifier = Modifier.height(8.dp))
                            top.yukonga.miuix.kmp.basic.Button(
                                onClick = onOpenOnlineLyricRematch,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.online_lyric_rematch_entry_short),
                                    color = Color.Black
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        TransportRow()
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AlbumArtBox(artSize = 80.dp)
                        Spacer(modifier = Modifier.width(16.dp))
                        TrackInfoColumn(modifier = Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    LyricSection(modifier = Modifier.fillMaxWidth().height(90.dp))

                    if (showOnlineLyricRematch) {
                        Spacer(modifier = Modifier.height(12.dp))
                        top.yukonga.miuix.kmp.basic.Button(
                            onClick = onOpenOnlineLyricRematch,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.online_lyric_rematch_entry_short),
                                color = Color.Black
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    ProgressSlider()
                    Spacer(modifier = Modifier.height(12.dp))
                    TransportRow()
                }
            }
        }
    }
}

private fun isOnlineLyricSource(apiPath: String?): Boolean {
    return apiPath == "Online API" || apiPath == "Online Cache"
}

private fun formatPrimaryLyricSource(
    apiPath: String?,
    sourceLabel: String?,
    sourceApp: String?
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
