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

package com.example.islandlyrics.ui.overlay.display
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandTextLimitConfig
import com.example.islandlyrics.ui.overlay.superisland.calibration.RightCalibrationRuntime
import com.example.islandlyrics.ui.overlay.superisland.calibration.CalibratedLyricWindowResolver
import com.example.islandlyrics.ui.overlay.config.LyricTextDisplayMode
import com.example.islandlyrics.ui.overlay.config.CapsuleRenderMode
import com.example.islandlyrics.ui.overlay.capsule.config.LiveUpdateTextLimitConfig
import com.example.islandlyrics.ui.overlay.capsule.LyricCapsuleHandler
import com.example.islandlyrics.ui.overlay.config.OverlayRenderDefaults
import com.example.islandlyrics.ui.overlay.model.UIState
import com.example.islandlyrics.ui.overlay.model.LyricPresentation
import com.example.islandlyrics.ui.overlay.model.VisibleSidecarTiming
import com.example.islandlyrics.ui.overlay.model.WordProgressCalculator
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsClock
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsSession
import com.example.islandlyrics.ui.overlay.floating.clockFor
import com.example.islandlyrics.ui.overlay.floating.toFloatingLyricsTrack
import android.content.Context
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.timing.SidecarTimingIndex
import com.example.islandlyrics.lyrics.timing.TimedSidecarText
import com.example.islandlyrics.core.logging.LogManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.LabFeatureManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.Observer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * LyricDisplayManager
 * Centralized processor for lyric scrolling, visual weight calculation, 
 * adaptive delay timings, and album art color extraction.
 * Emits UIState for renderers (LyricCapsuleHandler and SuperIslandHandler).
 */
class LyricDisplayManager(private val context: Context) {

    // Output callback
    var onStateUpdated: ((UIState) -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var isRunning = false
    private var pendingImmediateUpdate = false
    private var immediateUpdateQueued = false
    
    // Core state
    private val albumArtColorExtractor = AlbumArtColorExtractor(OverlayRenderDefaults.COLOR_PRIMARY)
    private val albumArtScope = CoroutineScope(Dispatchers.Main.immediate)
    private var albumArtJob: Job? = null
    
    // Scroll state machine
    private enum class ScrollState {
        INITIAL_PAUSE, SCROLLING, FINAL_PAUSE, DONE
    }

    private var scrollState = ScrollState.INITIAL_PAUSE
    private var initialPauseStartTime: Long = 0
    
    // Config / Preferences
    private var displayConfig = OverlayDisplayConfig.from(AppPreferences.of(context))
    private val calibratedWindow = CalibratedLyricWindowResolver()
    private var calibrationSignature: Any? = null
    private val calibrationListener: () -> Unit = {
        val policy = currentRightCalibration()
        if (calibrationSignature != policy?.calibration) {
            calibrationSignature = policy?.calibration
            calibratedWindow.reset()
            forceUpdate()
        }
    }
    
    // Adaptive scroll metrics
    private var lastLyricChangeTime: Long = 0
    private var lastLyricLength: Int = 0
    private val lyricDurations = mutableListOf<Long>()
    private val maxHistory = 5
    private var adaptiveDelay: Long = OverlayRenderDefaults.SCROLL_STEP_DELAY
    private val isHeavySkin = RomUtils.isHeavySkin()
    private val baseMaxDisplayWeight = if (isHeavySkin) 16 else 10
    
    private val initialPauseDuration = 400L
    private val finalPauseDuration = 300L
    private val compensationThreshold = 20
    
    // Current parsed lyrics info
    private var parsedLyricState = ParsedLyricDisplayState()
    private var sidecarTimings = SidecarTimingIndex.EMPTY
    private val visibleSidecar = VisibleSidecarTiming<SidecarSelection, TimedSidecarText>()
    private var playbackSession = FloatingLyricsSession()
    private var previousTrackClock: FloatingLyricsClock? = null
    private var lastStableDisplayLyric = ""
    private var lastStableFullLyric = ""
    private var timingGapActive = false
    private var timingGapNextDelayMs = 0L

    // ── Tick-level diff cache: avoid rebuilding UIState when nothing changed ──
    // When the current tick's inputs match the last emitted tick, skip the
    // entire processTick() body (except timer scheduling). This eliminates
    // most per-frame allocations during stable playback.
    private var lastTickInputHash: Int = 0
    private var lastTickProgressPercent: Int = -1

    // ── LyricPresentation cache: avoid rebuilding DisplayLines every tick ──
    private var cachedPresentation: LyricPresentation? = null
    private var cachedPresentationLineIndex: Int = -2
    private var cachedPresentationTrackKey: String = ""
    private var cachedPresentationContentKey: PresentationContentKey? = null

    private data class SidecarSelection(
        val mode: String,
        val line: OnlineLyricFetcher.LyricLine? = null,
        val shared: OnlineLyricFetcher.SharedTranslation? = null,
    )

    /**
     * The line index alone is not enough to identify a presentation. Media
     * notification lyrics are delivered as one changing line, so their index
     * stays at -1 for the whole song. Keep the content that produced the
     * cached presentation in the key as well.
     */
    private data class PresentationContentKey(
        val liveLyric: LyricRepository.LyricInfo?,
        val currentLine: OnlineLyricFetcher.LyricLine?,
        val previousLine: OnlineLyricFetcher.LyricLine?,
        val nextLine: OnlineLyricFetcher.LyricLine?,
        val nextNextLine: OnlineLyricFetcher.LyricLine?,
        val timelineCapability: LyricRepository.TimelineCapability
    )

    // Observers
    private val parsedLyricsObserver = Observer<LyricRepository.ParsedLyricsInfo?> { parsedInfo ->
        parsedLyricState = ParsedLyricDisplayState.from(parsedInfo)
        sidecarTimings = parsedInfo?.sidecarTimings ?: SidecarTimingIndex.EMPTY
        if (parsedLyricState.lines.isNullOrEmpty()) visibleSidecar.reset()

        // Parsed lyrics can arrive in the middle of a slow idle frame window.
        // Refresh immediately so BEFORE_FIRST / long-gap placeholder states do
        // not miss their entry point and accidentally show the lyric first.
        if (isRunning) {
            forceUpdate()
        } else {
            pendingImmediateUpdate = true
        }
    }
    
    private val albumArtObserver = Observer<Bitmap?> { bitmap ->
        albumArtJob?.cancel()
        albumArtJob = albumArtScope.launch {
            albumArtColorExtractor.extract(bitmap)
        }
    }

    private val prefChangeListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        when (key) {
            AppPreferences.Keys.DISABLE_LYRIC_SCROLLING,
            LyricTextDisplayMode.PREF_KEY,
            CapsuleRenderMode.PREF_KEY,
            AppPreferences.Keys.SUPER_ISLAND_ENABLED_LEGACY,
            AppPreferences.Keys.SUPER_ISLAND_NOTIFICATION_STYLE,
            AppPreferences.Keys.SUPER_ISLAND_LYRIC_MODE,
            AppPreferences.Keys.SUPER_ISLAND_FULL_LYRIC_SHOW_LEFT_COVER,
            AppPreferences.Keys.SUPER_ISLAND_COLLAPSED_RIGHT_PROGRESS_RING,
            LabFeatureManager.KEY_SUPER_ISLAND_RIGHT_ISLAND_PROGRESS_LAB_ENABLED,
            SuperIslandTextLimitConfig.KEY_RIGHT_CHARS,
            SuperIslandTextLimitConfig.KEY_LEFT_WITH_COVER_CHARS,
            SuperIslandTextLimitConfig.KEY_LEFT_NO_COVER_CHARS,
            OverlayDisplayConfig.KEY_SUPER_ISLAND_RELAXED_TEXT_LIMITS,
            LabFeatureManager.KEY_LYRIC_VISUAL_CENTER_ENABLED,
            LabFeatureManager.KEY_LIVE_UPDATE_TEXT_LIMITS_ENABLED,
            LiveUpdateTextLimitConfig.KEY_CHARS -> {
                displayConfig = OverlayDisplayConfig.from(prefs)
                forceUpdate()
            }
        }
    }

    private val visualizerLoop = object : Runnable {
        override fun run() {
            if (!isRunning) return
            immediateUpdateQueued = false
            try {
                processTick()

                mainHandler.postDelayed(this, computeNextFrameDelay())
            } catch (t: Throwable) {
                Log.e("LyricDisplayManager", "Crash in display loop", t)
            }
        }
    }

    fun start() {
        if (isRunning) return
        RightCalibrationRuntime.initialize(context)
        calibrationSignature = currentRightCalibration()?.calibration
        RightCalibrationRuntime.addListener(calibrationListener)
        isRunning = true

        // The output renderers may have been stopped while the same track was
        // still active.  A fresh start must always publish one complete state;
        // otherwise the tick cache can mistake the first frame for a duplicate
        // of the last frame emitted before the stop.
        invalidateTickCache()
        
        val prefs = AppPreferences.of(context)
        displayConfig = OverlayDisplayConfig.from(prefs)
        prefs.registerOnSharedPreferenceChangeListener(prefChangeListener)
        
        LyricRepository.getInstance().liveParsedLyrics.observeForever(parsedLyricsObserver)
        LyricRepository.getInstance().liveAlbumArt.observeForever(albumArtObserver)
        
        if (!pendingImmediateUpdate) {
            lastLyricChangeTime = 0
            lastLyricLength = 0
            lyricDurations.clear()
            adaptiveDelay = OverlayRenderDefaults.SCROLL_STEP_DELAY
            scrollState = ScrollState.INITIAL_PAUSE
            initialPauseStartTime = System.currentTimeMillis()
        }
        
        LogManager.getInstance().i(context, "LyricDisplayManager", 
            "Initialized. ROM: ${RomUtils.getRomType()}, HeavySkin: $isHeavySkin, MaxWeight: ${currentMaxDisplayWeight()}")
        
        pendingImmediateUpdate = false
        mainHandler.post(visualizerLoop)
    }

    fun stop() {
        RightCalibrationRuntime.removeListener(calibrationListener)
        if (!isRunning) return
        isRunning = false

        invalidateTickCache()
        visibleSidecar.reset()
        
        AppPreferences.of(context).unregisterOnSharedPreferenceChangeListener(prefChangeListener)
        
        LyricRepository.getInstance().liveParsedLyrics.removeObserver(parsedLyricsObserver)
        LyricRepository.getInstance().liveAlbumArt.removeObserver(albumArtObserver)
        albumArtJob?.cancel()
        albumArtJob = null
        
        mainHandler.removeCallbacks(visualizerLoop)
    }

    internal fun updatePlaybackSession(session: FloatingLyricsSession) {
        val previous = playbackSession
        playbackSession = session
        val trackChanged = session.track?.let { candidate -> previous.track?.differsFrom(candidate) } == true
        if (trackChanged || previous.mediaSession != session.mediaSession) {
            previousTrackClock = previous.clock.takeIf { it == session.clock }
            visibleSidecar.reset()
        } else if (session.clock != previousTrackClock) {
            previousTrackClock = null
        }
        if (trackChanged || previous.mediaSession != session.mediaSession ||
            previous.clock != session.clock || previous.playback != session.playback
        ) forceUpdate()
    }
    
    fun forceUpdate() {
        // Run tick immediately without waiting for timer
        // A force update is also used when a renderer is attached or a new
        // track arrives.  It must bypass the tick-level de-duplication cache.
        invalidateTickCache()
        if (isRunning) {
            if (immediateUpdateQueued) return
            immediateUpdateQueued = true
            mainHandler.removeCallbacks(visualizerLoop)
            mainHandler.post(visualizerLoop)
        } else {
            pendingImmediateUpdate = true
        }
    }

    private fun invalidateTickCache() {
        lastTickInputHash = 0
        lastTickProgressPercent = -1
    }

    fun notifyLyricChanged(newLyric: String) {
        val now = System.currentTimeMillis()
        val duration = now - lastLyricChangeTime

        // Guard: ignore if called within the same scheduler tick (< 20 ms).
        // This prevents double-processing from observer + forceUpdate() re-entrancy,
        // but does NOT filter slow SuperLyric pushes which previously got dropped by
        // the old avgCharDuration < 50ms guard.
        if (lastLyricChangeTime > 0L && duration < 20L) return

        if (duration > 30000L) {
            // Very long gap (e.g. first lyric after background pause) — reset history
            // but still drive the display immediately.
            lyricDurations.clear()
        } else if (lastLyricChangeTime > 0L) {
            lyricDurations.add(duration)
            if (lyricDurations.size > maxHistory) lyricDurations.removeAt(0)
        }

        lastLyricChangeTime = now
        lastLyricLength = newLyric.length
        calibratedWindow.reset()

        calculateAdaptiveDelay(newLyric)
        scrollState = ScrollState.INITIAL_PAUSE
        initialPauseStartTime = now

        // Always kick the display loop so the notification fires immediately
        // instead of waiting for the next scheduled timer tick.
        if (isRunning) {
            forceUpdate()
        } else {
            pendingImmediateUpdate = true
        }
    }

    private fun processTick() {
        val repo = LyricRepository.getInstance()
        val lyricInfo = repo.liveLyric.value
        val progressInfo = repo.liveProgress.value
        val metaInfo = repo.liveMetadata.value
        
        val isPlaying = repo.isPlaying.value == true
        val currentLyric = lyricInfo?.lyric ?: ""
        val duration = progressInfo?.duration ?: metaInfo?.duration ?: 0L
        val isInstrumental = lyricInfo?.apiPath == LyricRepository.API_PATH_INSTRUMENTAL ||
            lyricInfo?.apiPath == LyricRepository.API_PATH_DETECTED_INSTRUMENTAL
        val effectiveParsedLyricState = if (isInstrumental) ParsedLyricDisplayState() else parsedLyricState
        val now = SystemClock.elapsedRealtime()
        val clock = metaInfo?.mediaSessionToken?.takeIf { !effectiveParsedLyricState.lines.isNullOrEmpty() }?.let {
            playbackSession.clockFor(metaInfo.toFloatingLyricsTrack(), it)
        }?.takeIf { it != previousTrackClock && (isPlaying || it.speed == 0f) }
        val currentPosition = clock?.positionAt(now)?.coerceIn(0L, duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
            ?: progressInfo?.position ?: 0L
        val currentLine = effectiveParsedLyricState.currentLine(currentPosition)
        val mode = displayConfig.lyricTextDisplayMode
        val shared = if (mode == LyricTextDisplayMode.TRANSLATION) {
            if (currentLine == null) effectiveParsedLyricState.sharedTranslationInGap(currentPosition)
            else currentLine.sharedTranslation
        } else null
        val liveLyric = lyricInfo?.takeUnless {
            mode == LyricTextDisplayMode.TRANSLATION &&
                effectiveParsedLyricState.timelineCapability == LyricRepository.TimelineCapability.MULTI_LINE &&
                (repo.liveCurrentLine.value != currentLine || it.lyric != currentLine?.text)
        }
        val lineText = shared?.text ?: currentLine?.let { resolvePreferredLineText(it.text, liveLyric, it) }
        val selection = when {
            displayConfig.disableScrolling -> null
            shared != null -> SidecarSelection(mode, shared = shared)
            currentLine != null && (mode == LyricTextDisplayMode.TRANSLATION || mode == LyricTextDisplayMode.ROMANIZATION) ->
                SidecarSelection(mode, line = currentLine)
            else -> null
        }
        val sidecarTiming = visibleSidecar.select(selection) { selected ->
            val timing = if (selected.shared != null) sidecarTimings.forSharedTranslation(selected.shared) else {
                val timings = sidecarTimings.forLine(selected.line)
                if (selected.mode == LyricTextDisplayMode.TRANSLATION) timings?.translation else timings?.romanization
            }
            timing?.takeIf { it.text == lineText }
        }

        // ── Lightweight diff: skip full processing if nothing meaningful changed ──
        val tickInputHash = hashTickInputs(
            currentLyric = currentLyric,
            positionKey = if (sidecarTiming != null) currentPosition else currentPosition / 100,
            isPlaying = isPlaying,
            albumColor = albumArtColorExtractor.currentColor,
            metaTitle = metaInfo?.title ?: "",
            metaArtist = metaInfo?.artist ?: "",
            isInstrumental = isInstrumental,
            parsedStateHash = parsedLyricState.hashCode()
        )
        val progressPercent = if (duration > 0) {
            ((currentPosition.toFloat() / duration.toFloat()) * 100).toInt().coerceIn(0, 100)
        } else {
            -1
        }
        val progressChangedEnough = kotlin.math.abs(progressPercent - lastTickProgressPercent) >= 3

        if (tickInputHash == lastTickInputHash && !progressChangedEnough && lastTickInputHash != 0) {
            return  // nothing changed — skip allocation-heavy body, just reschedule timer
        }
        lastTickInputHash = tickInputHash
        lastTickProgressPercent = progressPercent
        val preferredPlainLyric = LyricTextDisplayMode.resolve(displayConfig.lyricTextDisplayMode, lyricInfo, currentLyric)
        val sourceApp = lyricInfo?.sourceApp ?: ""
        
        var displayLyric = ""
        var fullLyricForDisplay = currentLyric
        var preferMetadataLayout = false
        var isTimingGapPlaceholder = false
        var isTimingGapAnimated = false
        var isStatic = false
        timingGapActive = false
        timingGapNextDelayMs = 0L
        val maxDisplayWeight = currentMaxDisplayWeight()
        val leftColumnWeight = if (displayConfig.isSuperIslandFullLyricMode) {
            displayConfig.fullLyricLeftTextWeight(repo.liveAlbumArt.value != null)
        } else null
        
        if (isInstrumental) {
            displayLyric = ""
            fullLyricForDisplay = ""
            preferMetadataLayout = true
            scrollState = ScrollState.DONE
            isStatic = true
        } else if (displayConfig.disableScrolling) {
            if (lineText != null) {
                displayLyric = LyricTextWindowCalculator.extractByWeight(lineText, 0, maxDisplayWeight)
                fullLyricForDisplay = lineText
            } else {
                val gapDisplay = resolveTimingGapDisplay(effectiveParsedLyricState, currentPosition, isPlaying, maxDisplayWeight)
                if (gapDisplay != null) {
                    displayLyric = gapDisplay.displayLyric
                    fullLyricForDisplay = gapDisplay.fullLyric
                    preferMetadataLayout = gapDisplay.preferMetadataLayout
                    isTimingGapPlaceholder = gapDisplay.isTimingGapPlaceholder
                    isTimingGapAnimated = gapDisplay.isAnimated
                    timingGapActive = true
                    timingGapNextDelayMs = gapDisplay.nextDelayMs
                } else {
                    displayLyric = resolveNoCurrentLineDisplay(preferredPlainLyric, maxDisplayWeight)
                    fullLyricForDisplay = resolveNoCurrentLineFullLyric(preferredPlainLyric)
                }
            }
            scrollState = ScrollState.DONE
            isStatic = true
        } else if (lineText != null && (shared != null || (sidecarTiming != null && currentLine != null))) {
            displayLyric = sidecarTiming?.let {
                LyricTextWindowCalculator.sidecarWindow(
                    timing = it,
                    position = currentPosition,
                    maxDisplayWeight = maxDisplayWeight,
                    leftColumnWeight = leftColumnWeight,
                    centered = displayConfig.lyricVisualCenterEnabled,
                )
            } ?: LyricTextWindowCalculator.lrcWindow(
                lineText, shared?.startTime ?: checkNotNull(currentLine).startTime,
                shared?.endTime ?: checkNotNull(currentLine).endTime, currentPosition, maxDisplayWeight,
            )
            fullLyricForDisplay = lineText
            scrollState = ScrollState.SCROLLING
        } else if (effectiveParsedLyricState.useSyllableScrolling && effectiveParsedLyricState.lines != null) {
            if (currentLine != null && lineText != null && !currentLine.syllables.isNullOrEmpty()) {
                val text = lineText
                val visualCenterDisplay = if (
                    displayConfig.lyricVisualCenterEnabled && text == currentLine.text
                ) {
                    LyricTextWindowCalculator.visualCenterSyllableWindow(
                        fullText = text,
                        syllables = currentLine.syllables,
                        position = currentPosition,
                        maxDisplayWeight = maxDisplayWeight,
                        leftColumnWeight = leftColumnWeight,
                    )
                } else {
                    null
                }
                displayLyric = visualCenterDisplay ?: if (text == currentLine.text) {
                    val sungSyllables = currentLine.syllables.filter { it.startTime <= currentPosition }
                    LyricTextWindowCalculator.syllableWindow(
                        fullText = currentLine.text,
                        sungText = sungSyllables.joinToString("") { it.text },
                        maxDisplayWeight = maxDisplayWeight
                    )
                } else {
                    LyricTextWindowCalculator.lrcWindow(
                        text, currentLine.startTime, currentLine.endTime, currentPosition, maxDisplayWeight,
                    )
                }
                fullLyricForDisplay = text
                scrollState = ScrollState.SCROLLING
            } else if (currentLine != null && lineText != null) {
                displayLyric = LyricTextWindowCalculator.lrcWindow(
                    fullText = lineText,
                    startTime = currentLine.startTime,
                    endTime = currentLine.endTime,
                    position = currentPosition,
                    maxDisplayWeight = maxDisplayWeight
                )
                fullLyricForDisplay = lineText
                scrollState = ScrollState.SCROLLING
            } else {
                val gapDisplay = resolveTimingGapDisplay(effectiveParsedLyricState, currentPosition, isPlaying, maxDisplayWeight)
                if (gapDisplay != null) {
                    displayLyric = gapDisplay.displayLyric
                    fullLyricForDisplay = gapDisplay.fullLyric
                    preferMetadataLayout = gapDisplay.preferMetadataLayout
                    isTimingGapPlaceholder = gapDisplay.isTimingGapPlaceholder
                    isTimingGapAnimated = gapDisplay.isAnimated
                    timingGapActive = true
                    timingGapNextDelayMs = gapDisplay.nextDelayMs
                } else {
                    displayLyric = resolveNoCurrentLineDisplay(preferredPlainLyric, maxDisplayWeight)
                    fullLyricForDisplay = resolveNoCurrentLineFullLyric(preferredPlainLyric)
                }
            }
        } else if (effectiveParsedLyricState.useLrcScrolling && effectiveParsedLyricState.lines != null) {
            if (currentLine != null && lineText != null) {
                fullLyricForDisplay = lineText
                displayLyric = LyricTextWindowCalculator.lrcWindow(
                    fullText = lineText,
                    startTime = currentLine.startTime,
                    endTime = currentLine.endTime,
                    position = currentPosition,
                    maxDisplayWeight = maxDisplayWeight
                )
                scrollState = ScrollState.SCROLLING
            } else {
                val gapDisplay = resolveTimingGapDisplay(effectiveParsedLyricState, currentPosition, isPlaying, maxDisplayWeight)
                if (gapDisplay != null) {
                    displayLyric = gapDisplay.displayLyric
                    fullLyricForDisplay = gapDisplay.fullLyric
                    preferMetadataLayout = gapDisplay.preferMetadataLayout
                    isTimingGapPlaceholder = gapDisplay.isTimingGapPlaceholder
                    isTimingGapAnimated = gapDisplay.isAnimated
                    timingGapActive = true
                    timingGapNextDelayMs = gapDisplay.nextDelayMs
                } else {
                    displayLyric = resolveNoCurrentLineDisplay(preferredPlainLyric, maxDisplayWeight)
                    fullLyricForDisplay = resolveNoCurrentLineFullLyric(preferredPlainLyric)
                }
            }
        } else {
            val totalWeight = LyricTextWindowCalculator.weight(preferredPlainLyric)
            displayLyric = calculateAdaptiveScroll(preferredPlainLyric, totalWeight)
            fullLyricForDisplay = preferredPlainLyric
        }

        // A local calibration replaces both the source window and the final
        // right-column fit. Do not repair overflow by silently clipping a
        // second, narrower window only inside the notification builder.
        if (displayConfig.capsuleRenderMode == CapsuleRenderMode.XIAOMI_SUPER_ISLAND &&
            !preferMetadataLayout && !timingGapActive && fullLyricForDisplay.isNotBlank()
        ) {
            val policy = currentRightCalibration()
            if (policy != null) {
                val result = calibratedWindow.resolve(
                    text = fullLyricForDisplay, policy = policy,
                    leftLimit = leftColumnWeight,
                    disabled = displayConfig.disableScrolling,
                    line = currentLine,
                    syllablesEnabled = effectiveParsedLyricState.useSyllableScrolling,
                    centered = displayConfig.lyricVisualCenterEnabled,
                    position = currentPosition, now = now,
                    shiftDelay = adaptiveDelay, initialPause = initialPauseDuration, finalPause = finalPauseDuration,
                    sidecarTiming = sidecarTiming,
                    sharedTranslation = shared,
                )
                displayLyric = result.text
                isStatic = result.done
                scrollState = if (result.done) ScrollState.DONE else ScrollState.SCROLLING
            }
        }

        // Fall back to metadata layout (title | artist) when no lyric text
        // is available to display — e.g. searching, loading, no lyric source.
        // Deliberately excludes timing-gap placeholders ("♪") and countdown
        // indicators ("●●●") because those are not blank.
        if (!preferMetadataLayout && displayLyric.isBlank() && fullLyricForDisplay.isBlank() && !isInstrumental) {
            preferMetadataLayout = true
        }

        val shouldPersistStableDisplay = !timingGapActive && displayLyric.isNotBlank()
        if (shouldPersistStableDisplay) {
            lastStableDisplayLyric = displayLyric
            lastStableFullLyric = fullLyricForDisplay
        }
        
        val lyricPresentation = buildLyricPresentationCached(
            lyricInfo = lyricInfo,
            position = currentPosition,
            gapDisplayText = displayLyric,
            useGapContext = timingGapActive,
            useGapIndicatorLine = timingGapActive && (isTimingGapPlaceholder || isTimingGapAnimated),
            parsedState = effectiveParsedLyricState,
            metaInfo = metaInfo
        )
        
        val state = UIState(
            isPlaying = isPlaying,
            title = metaInfo?.title ?: sourceApp,
            artist = metaInfo?.artist ?: "",
            displayLyric = displayLyric,
            fullLyric = fullLyricForDisplay,
            preferMetadataLayout = preferMetadataLayout,
            isTimingGapPlaceholder = isTimingGapPlaceholder,
            timelineCapability = effectiveParsedLyricState.timelineCapability,
            isStatic = isStatic,
            progressMax = 100,
            progressCurrent = progressPercent,
            playbackPositionMs = currentPosition,
            playbackDurationMs = duration,
            albumColor = albumArtColorExtractor.currentColor,
            useSyllableScrolling = effectiveParsedLyricState.useSyllableScrolling,
            syllableLines = effectiveParsedLyricState.lines,
            currentLineIndex = lyricPresentation.currentLineIndex,
            lyricPresentation = lyricPresentation,
            mediaPackage = metaInfo?.packageName ?: "",
            albumArt = repo.liveAlbumArt.value
        )
        onStateUpdated?.invoke(state)
    }

    // ── Tick input hashing ──────────────────────────────────────────────────
    private fun hashTickInputs(
        currentLyric: String,
        positionKey: Long,
        isPlaying: Boolean,
        albumColor: Int,
        metaTitle: String,
        metaArtist: String,
        isInstrumental: Boolean,
        parsedStateHash: Int
    ): Int {
        var hash = currentLyric.hashCode()
        hash = 31 * hash + positionKey.hashCode()
        hash = 31 * hash + isPlaying.hashCode()
        hash = 31 * hash + albumColor
        hash = 31 * hash + metaTitle.hashCode()
        hash = 31 * hash + metaArtist.hashCode()
        hash = 31 * hash + isInstrumental.hashCode()
        hash = 31 * hash + parsedStateHash
        return hash
    }

    // ── LyricPresentation with caching ──────────────────────────────────────
    private fun buildLyricPresentationCached(
        lyricInfo: LyricRepository.LyricInfo?,
        position: Long,
        gapDisplayText: String,
        useGapContext: Boolean,
        useGapIndicatorLine: Boolean,
        parsedState: ParsedLyricDisplayState,
        metaInfo: LyricRepository.MediaInfo?
    ): LyricPresentation {
        val currentLineIndex = parsedState.currentLineIndex(position)
        val trackKey = "${metaInfo?.title}|${metaInfo?.artist}|${metaInfo?.packageName}"
        val contentKey = PresentationContentKey(
            liveLyric = lyricInfo,
            currentLine = parsedState.lines?.getOrNull(currentLineIndex),
            previousLine = parsedState.previousLine(currentLineIndex),
            nextLine = parsedState.nextLine(currentLineIndex),
            nextNextLine = parsedState.nextLine(currentLineIndex, offset = 2),
            timelineCapability = parsedState.timelineCapability
        )

        // Reuse cached presentation if line index and track haven't changed.
        // 逐字进度（wordProgress）随播放位置实时变化，不能随缓存冻结：
        // 缓存命中时仅重新计算 wordProgress，其余行数据继续复用。
        if (cachedPresentation != null &&
            currentLineIndex == cachedPresentationLineIndex &&
            trackKey == cachedPresentationTrackKey &&
            contentKey == cachedPresentationContentKey &&
            !useGapContext
        ) {
            val cached = cachedPresentation!!
            val freshWordProgress = buildWordProgress(
                parsedState.lines?.getOrNull(currentLineIndex),
                position
            )
            return if (freshWordProgress == cached.wordProgress) {
                cached
            } else {
                cached.copy(wordProgress = freshWordProgress)
            }
        }

        // Invalidate cache on track change
        if (trackKey != cachedPresentationTrackKey) {
            cachedPresentation = null
            cachedPresentationLineIndex = -2
            cachedPresentationTrackKey = trackKey
        }
        if (contentKey != cachedPresentationContentKey) {
            cachedPresentation = null
            cachedPresentationLineIndex = -2
            cachedPresentationContentKey = contentKey
        }

        val result = buildLyricPresentation(
            lyricInfo = lyricInfo,
            position = position,
            gapDisplayText = gapDisplayText,
            useGapContext = useGapContext,
            useGapIndicatorLine = useGapIndicatorLine,
            parsedState = parsedState
        )

        // Cache for reuse across ticks on the same line
        if (!useGapContext && result.currentLine != null) {
            cachedPresentation = result
            cachedPresentationLineIndex = currentLineIndex
            cachedPresentationContentKey = contentKey
        }

        return result
    }

    private fun buildLyricPresentation(
        lyricInfo: LyricRepository.LyricInfo?,
        position: Long,
        gapDisplayText: String,
        useGapContext: Boolean,
        useGapIndicatorLine: Boolean,
        parsedState: ParsedLyricDisplayState
    ): LyricPresentation {
        val currentIndex = parsedState.currentLineIndex(position)
        val parsedCurrentLine = parsedState.lines?.getOrNull(currentIndex)
        val isCompleteTimeline = parsedState.timelineCapability == LyricRepository.TimelineCapability.MULTI_LINE
        val beforeIndex = if (parsedCurrentLine == null && isCompleteTimeline) {
            parsedState.lineIndexBefore(position)
        } else {
            -1
        }
        val afterIndex = if (parsedCurrentLine == null && isCompleteTimeline) {
            parsedState.lineIndexAfter(position)
        } else {
            -1
        }
        val lines = parsedState.lines
        val canUseLiveLyricFallback =
            parsedState.timelineCapability != LyricRepository.TimelineCapability.MULTI_LINE
        val currentLine = parsedCurrentLine
            ?.toDisplayLine()
            ?: buildGapDisplayLine(gapDisplayText).takeIf { isCompleteTimeline && useGapIndicatorLine }
            ?: lines?.getOrNull(beforeIndex)?.toDisplayLine().takeIf { isCompleteTimeline && useGapContext }
            ?: lyricInfo?.takeIf { canUseLiveLyricFallback && it.lyric.isNotBlank() }?.let {
                LyricPresentation.DisplayLine(
                    text = it.lyric,
                    romanization = it.roma?.takeIf(String::isNotBlank),
                    translation = it.translation?.takeIf(String::isNotBlank)
                )
            }

        return LyricPresentation(
            currentLine = currentLine,
            previousLine = when {
                parsedCurrentLine != null -> parsedState.previousLine(currentIndex)?.toDisplayLine()
                currentLine != null && isCompleteTimeline && afterIndex < 0 -> lines?.getOrNull(beforeIndex - 1)?.toDisplayLine()
                isCompleteTimeline -> lines?.getOrNull(beforeIndex)?.toDisplayLine()
                else -> null
            },
            nextLine = when {
                parsedCurrentLine != null -> parsedState.nextLine(currentIndex)?.toDisplayLine()
                isCompleteTimeline -> lines?.getOrNull(afterIndex)?.toDisplayLine()
                else -> null
            },
            nextNextLine = when {
                parsedCurrentLine != null -> parsedState.nextLine(currentIndex, offset = 2)?.toDisplayLine()
                isCompleteTimeline -> afterIndex.takeIf { it >= 0 }
                    ?.plus(1)
                    ?.let { lines?.getOrNull(it)?.toDisplayLine() }
                else -> null
            },
            currentLineIndex = currentIndex,
            timelineCapability = parsedState.timelineCapability,
            wordProgress = buildWordProgress(parsedCurrentLine, position)
        )
    }

    private fun buildGapDisplayLine(text: String): LyricPresentation.DisplayLine {
        val normalizedText = text.takeUnless { it.isBlank() || it == "♪" } ?: "●●●"
        return LyricPresentation.DisplayLine(text = normalizedText)
    }

    private fun buildWordProgress(
        line: OnlineLyricFetcher.LyricLine?,
        position: Long
    ): LyricPresentation.WordProgress? = line?.let {
        WordProgressCalculator.compute(
            text = it.text,
            startTime = it.startTime,
            endTime = it.endTime,
            syllables = it.syllables,
            position = position
        )
    }

    private fun computeNextFrameDelay(): Long {
        if (timingGapActive) {
            return timingGapNextDelayMs.coerceAtLeast(1L)
        }

        if (scrollState == ScrollState.DONE) {
            return 1000L
        }

        return when {
            visibleSidecar.timing != null || parsedLyricState.useSyllableScrolling -> 120L
            parsedLyricState.useLrcScrolling -> 350L
            LyricRepository.getInstance().liveCurrentLine.value != null -> 350L
            else -> adaptiveDelay
        }
    }

    // ---------- Helper Methods ----------
    private fun resolvePreferredLineText(
        mainText: String,
        lyricInfo: LyricRepository.LyricInfo?,
        line: OnlineLyricFetcher.LyricLine? = null
    ): String {
        val preferred = when (displayConfig.lyricTextDisplayMode) {
            LyricTextDisplayMode.TRANSLATION -> line?.translation
            LyricTextDisplayMode.ROMANIZATION -> line?.roma
            else -> null
        }?.takeIf { it.isNotBlank() }
        if (preferred != null) return preferred

        return LyricTextDisplayMode.resolve(displayConfig.lyricTextDisplayMode, lyricInfo, mainText)
    }

    private fun currentMaxDisplayWeight(): Int {
        return displayConfig.maxDisplayWeight(
            baseMaxDisplayWeight,
            hasAlbumArt = LyricRepository.getInstance().liveAlbumArt.value != null
        )
    }

    private fun currentRightCalibration(): com.example.islandlyrics.ui.overlay.superisland.calibration.RightTextWidthPolicy? {
        val ring = LabFeatureManager.isSuperIslandRightIslandProgressLabEnabled(context) &&
            AppPreferences.isSuperIslandCollapsedRightProgressRingEnabled(AppPreferences.of(context))
        return RightCalibrationRuntime.policy(context, ring, includePreview = false)
    }

    private fun resolveTimingGapDisplay(
        state: ParsedLyricDisplayState,
        position: Long,
        isPlaying: Boolean,
        maxDisplayWeight: Int
    ): TimingGapDisplay? {
        return TimingGapDisplayResolver.resolve(
            lines = state.lines,
            position = position,
            isPlaying = isPlaying,
            timelineCapability = state.timelineCapability,
            lastStableDisplayLyric = lastStableDisplayLyric,
            lastStableFullLyric = lastStableFullLyric,
            maxDisplayWeight = maxDisplayWeight
        )
    }

    private fun resolveNoCurrentLineDisplay(currentLyric: String, maxDisplayWeight: Int): String {
        return TimingGapDisplayResolver.noCurrentLineDisplay(
            currentLyric = currentLyric,
            timelineCapability = parsedLyricState.timelineCapability,
            lastStableDisplayLyric = lastStableDisplayLyric,
            maxDisplayWeight = maxDisplayWeight
        )
    }

    private fun resolveNoCurrentLineFullLyric(currentLyric: String): String {
        return TimingGapDisplayResolver.noCurrentLineFullLyric(
            currentLyric = currentLyric,
            timelineCapability = parsedLyricState.timelineCapability,
            lastStableFullLyric = lastStableFullLyric
        )
    }

    private var scrollOffset = 0
    
    private fun calculateAdaptiveScroll(text: String, totalWeight: Int): String {
        val maxDisplayWeight = currentMaxDisplayWeight()
        if (totalWeight <= maxDisplayWeight) {
            scrollState = ScrollState.DONE
            return text
        }

        val now = System.currentTimeMillis()
        when (scrollState) {
            ScrollState.INITIAL_PAUSE -> {
                if (now - initialPauseStartTime > initialPauseDuration) {
                    scrollState = ScrollState.SCROLLING
                    scrollOffset = 0
                }
                return LyricTextWindowCalculator.extractByWeight(text, 0, maxDisplayWeight)
            }
            ScrollState.SCROLLING -> {
                val shiftWeight = LyricTextWindowCalculator.smartShiftWeight(text, scrollOffset)
                scrollOffset += shiftWeight
                
                val remainingWeight = totalWeight - scrollOffset
                if (remainingWeight <= compensationThreshold) {
                    scrollState = ScrollState.FINAL_PAUSE
                    initialPauseStartTime = now
                    scrollOffset = maxOf(0, totalWeight - maxDisplayWeight)
                }
                return LyricTextWindowCalculator.extractByWeight(text, scrollOffset, maxDisplayWeight)
            }
            ScrollState.FINAL_PAUSE -> {
                if (now - initialPauseStartTime > finalPauseDuration) {
                    scrollState = ScrollState.DONE
                }
                val snapOffset = maxOf(0, totalWeight - maxDisplayWeight)
                return LyricTextWindowCalculator.extractByWeight(text, snapOffset, maxDisplayWeight)
            }
            ScrollState.DONE -> {
                val snapOffset = maxOf(0, totalWeight - maxDisplayWeight)
                return LyricTextWindowCalculator.extractByWeight(text, snapOffset, maxDisplayWeight)
            }
        }
    }
    
    private fun calculateAdaptiveDelay(newLyric: String) {
        adaptiveDelay = LyricTextWindowCalculator.adaptiveDelay(
            text = newLyric,
            lyricDurations = lyricDurations,
            defaultDelayMs = OverlayRenderDefaults.SCROLL_STEP_DELAY
        )
    }
}
