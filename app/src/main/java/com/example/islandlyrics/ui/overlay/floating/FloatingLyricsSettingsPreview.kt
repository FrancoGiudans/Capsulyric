package com.example.islandlyrics.ui.overlay.floating

import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import com.example.islandlyrics.ui.overlay.config.OverlayRenderDefaults
import com.example.islandlyrics.ui.overlay.display.AlbumArtColorExtractor
import com.example.islandlyrics.ui.overlay.model.LyricPresentation
import com.example.islandlyrics.ui.overlay.model.UIState
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Retain the last word fill so opening the page or changing the style mid-line never restarts it. */
internal class FloatingLyricsPreviewFrame(
    val state: UIState,
    val sidecarTimings: LineSidecarTimings?,
    positionMs: Long?,
) {
    data class Words(val progress: LyricPresentation.WordProgress?, val positionMs: Long?)

    private val current = MutableStateFlow(Words(state.lyricPresentation.wordProgress, positionMs))
    val words: StateFlow<Words> get() = current

    fun updateProgress(progress: LyricPresentation.WordProgress?, positionMs: Long?) {
        current.value = Words(progress, positionMs)
    }
}

internal class FloatingLyricsWindowFrame(
    val content: FloatingLyricsPreviewFrame,
    val expanded: Boolean,
    val blur: Boolean,
    val widthPx: Int,
    val background: Int,
)

@Composable
internal fun FloatingLyricsSettingsPreview(
    style: FloatingLyricsStyle,
    display: FloatingLyricsDisplayConfig,
    wordAnimationHighFps: Boolean,
    useMiuix: Boolean
) {
    val window = FloatingLyricsRenderer.windowFrame
    val content = window?.content ?: rememberPlaybackFrame(display, wordAnimationHighFps)
    val previewLabel = stringResource(R.string.settings_floating_preview)
    Box(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = previewLabel }
            .padding(vertical = 12.dp).heightIn(min = 40.dp),
        contentAlignment = Alignment.Center
    ) {
        if (content == null) {
            val idle = stringResource(R.string.settings_floating_preview_idle)
            if (useMiuix) {
                MiuixText(idle, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            } else {
                MaterialText(idle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Box
        }

        val context = LocalContext.current
        var previewExpanded by rememberSaveable(window == null) { mutableStateOf(false) }
        val expanded = window?.expanded ?: previewExpanded
        val blur = window?.blur ?: remember(context, expanded, useMiuix) {
            expanded && context.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled == true &&
                (!useMiuix || AppPreferences.of(context).getBoolean(AppPreferences.Keys.CARD_BLUR_ENABLED, false))
        }
        val width = window?.widthPx ?: FloatingLyricsChrome.overlayWidth(
            LocalWindowInfo.current.containerSize.width, LocalDensity.current.density, useMiuix
        )
        // Only a standalone preview may toggle locally. A visible window controls its own expansion.
        val toggle = if (window == null) {
            val label = stringResource(
                if (expanded) R.string.settings_floating_preview_collapse else R.string.settings_floating_preview_expand
            )
            Modifier.clickable(onClickLabel = label) { previewExpanded = !previewExpanded }
        } else Modifier
        val clip = if (expanded) {
            Modifier.clip(RoundedCornerShape(FloatingLyricsChrome.ExpandedPanelRadiusDp.dp))
        } else Modifier

        Box(Modifier.atWindowWidth(width).then(clip).then(toggle)) {
            key(context, useMiuix, expanded, blur) {
                PreviewPanel(content, style, display, useMiuix, expanded, blur, window?.background)
            }
        }
    }
}

@Composable
private fun PreviewPanel(
    content: FloatingLyricsPreviewFrame,
    style: FloatingLyricsStyle,
    display: FloatingLyricsDisplayConfig,
    useMiuix: Boolean,
    expanded: Boolean,
    blur: Boolean,
    windowBackground: Int?,
) {
    val context = LocalContext.current
    val frame = content.state
    val renderer = if (useMiuix) null else remember { FloatingLyricsRenderer(context) }
    val panel = renderer?.let { remember { it.createMaterialPreview(expanded, blur) } }
    val lyrics = if (renderer == null) {
        remember { FloatingLyricsContentView(context) }
    } else {
        checkNotNull(renderer.materialPreviewLyrics)
    }
    val background = windowBackground ?: when {
        renderer != null -> renderer.materialPreviewBackground(expanded, style)
        expanded || style.enableTextBackground -> MiuixTheme.colorScheme.surfaceContainer.toArgb()
        else -> MiuixTheme.colorScheme.background.toArgb()
    }
    val textColor = remember(style, frame.albumColor, background) { style.textColor(frame.albumColor, background) }

    // Reuse the window's native text view for layout. Only its fill changes at 30/60 fps.
    val line: @Composable (Modifier) -> Unit = { modifier ->
        AndroidView(
            modifier = modifier,
            factory = { panel ?: lyrics },
            update = {
                val words = content.words.value
                lyrics.render(frame, style, display, textColor, frame.fullLyric, content.sidecarTimings, words.positionMs)
                if (display.wordHighlight) lyrics.renderWordProgress(words.progress, words.positionMs)
                renderer?.bindMaterialPreview(frame, style)
            }
        )
    }
    when {
        renderer != null -> line(Modifier.fillMaxWidth())
        expanded -> FloatingLyricsMiuixExpandedPanel(
            title = frame.title,
            artist = frame.artist,
            artwork = frame.albumArt,
            playing = frame.isPlaying,
            blur = blur,
            lyrics = line
        )
        else -> FloatingLyricsMiuixCompactPanel(
            artwork = frame.albumArt.takeIf { style.showAlbumArt },
            background = style.enableTextBackground,
            lyrics = line
        )
    }
    if (display.wordHighlight) {
        LaunchedEffect(content, lyrics) {
            content.words.collect { lyrics.renderWordProgress(it.progress, it.positionMs) }
        }
    }
}

// Measure at the same pixel width even on a narrow settings pane, so wrapping and alignment stay intact.
private fun Modifier.atWindowWidth(widthPx: Int) = layout { measurable, constraints ->
    val width = widthPx.coerceAtLeast(1)
    val child = measurable.measure(Constraints.fixedWidth(width))
    val available = minOf(width, constraints.maxWidth)
    val scale = available.toFloat() / width
    layout(available, (child.height * scale).roundToInt()) {
        child.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = scale
            scaleY = scale
        }
    }
}

@Composable
private fun rememberPlaybackFrame(display: FloatingLyricsDisplayConfig, highFps: Boolean): FloatingLyricsPreviewFrame? {
    val repo = remember { LyricRepository.getInstance() }
    val session by FloatingLyricsVisibility.session.collectAsState()
    val repoPlaying by repo.isPlaying.observeAsState(false)
    if (session.playback == FloatingLyricsPlayback.INACTIVE && !repoPlaying) return null

    val playing = session.playback != FloatingLyricsPlayback.PAUSED
    val metadata by repo.liveMetadata.observeAsState()
    val lyric by repo.liveLyric.observeAsState()
    val parsed by repo.liveParsedLyrics.observeAsState()
    val cover by repo.liveAlbumArt.observeAsState()
    val defaultColor = OverlayRenderDefaults.COLOR_PRIMARY
    val albumColor by produceState(defaultColor, cover) {
        value = defaultColor
        val extractor = AlbumArtColorExtractor(defaultColor)
        extractor.extract(cover)
        value = extractor.currentColor
    }

    val timeline = remember(parsed) { FloatingLyricsTimeline.from(parsed) }
    val liveLine = remember(parsed, lyric) { floatingLiveLine(parsed, lyric) }
    val clock = session.clock ?: run {
        val progress by repo.liveProgress.observeAsState()
        val sample = progress?.position
        remember(session.track, sample, playing) {
            sample?.let { FloatingLyricsClock(it, SystemClock.elapsedRealtime(), if (playing) 1f else 0f) }
        }
    }
    val wordHighlight = display.wordHighlight
    val presentation by key(timeline, clock, playing, liveLine.takeIf { timeline == null }) {
        produceState(timeline?.presentationAt(clock?.positionAt(SystemClock.elapsedRealtime())) ?: liveLine) {
            if (!playing || clock == null || timeline == null) return@produceState
            while (true) {
                val next = value.nextLine ?: break
                delay(clock.delayUntil(next.startTime, SystemClock.elapsedRealtime()) ?: break)
                value = timeline.presentationAt(clock.positionAt(SystemClock.elapsedRealtime()))
            }
        }
    }
    val lineTimings = remember(presentation.currentLine, session.track, wordHighlight, display.showSecondLine, display.secondaryTextModes) {
        if (wordHighlight && display.showSecondLine) parsed?.sidecarTimings?.forDisplayLine(presentation.currentLine) else null
    }
    val shared = presentation.sharedTranslationFor(display)
    val sharedTiming = remember(shared, session.track, display.secondaryTextModes) {
        shared?.let { parsed?.sidecarTimings?.forSharedTranslation(it) }
    }
    val sidecarTimings = if (shared == null) lineTimings else LineSidecarTimings(sharedTiming, lineTimings?.romanization)
    val state = UIState(
        title = metadata?.title ?: session.track?.title.orEmpty(),
        artist = metadata?.artist ?: session.track?.artist.orEmpty(),
        isPlaying = playing,
        albumArt = cover,
        albumColor = albumColor,
        fullLyric = presentation.currentLine?.text ?: "♪",
        lyricPresentation = presentation
    )
    val content = remember(state, sidecarTimings, wordHighlight) {
        FloatingLyricsPreviewFrame(state, sidecarTimings, null)
    }
    LaunchedEffect(content, clock, highFps) {
        val line = presentation.currentLine
        if (!wordHighlight || line?.hasSyllables != true || clock == null) {
            content.updateProgress(null, null)
            return@LaunchedEffect
        }
        val end = maxOf(line.syllables.orEmpty().maxOf { it.endTime }, ceil(sharedTiming?.endMs ?: 0.0).toLong())
        while (true) {
            val position = clock.positionAt(SystemClock.elapsedRealtime())
            content.updateProgress(line.wordProgressAt(position), position)
            if (!playing || clock.speed <= 0f || clock.updatedAtMs <= 0L || position >= end) break
            delay(if (highFps) 16L else 33L)
        }
    }
    return content
}
