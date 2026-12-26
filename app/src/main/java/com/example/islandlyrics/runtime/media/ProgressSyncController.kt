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

package com.example.islandlyrics.runtime.media

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import com.example.islandlyrics.BuildConfig
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.runtime.service.MediaMonitorService

class ProgressSyncController(
    private val repo: LyricRepository,
    private val appNameProvider: (String) -> String,
    private val mediaSessionManagerProvider: () -> MediaSessionManager?,
    private val mediaComponentProvider: () -> ComponentName?,
    private val onMediaSessionPoll: ((LyricRepository.MediaInfo?, List<MediaController>) -> Unit)? = null,
) {
    @Volatile private var isRunning = false
    private var currentPosition = 0L
    private var duration = 0L
    private var lastLineIndex = -1
    private var lastLineSnapshot: OnlineLyricFetcher.LyricLine? = null
    private var consecutiveResolveMisses = 0
    private var lastResolvedControllerKey: String? = null
    private var lastRecheckRequestAtMs = 0L
    private var lastControllerPollAtMs = 0L
    private var lastPlaybackState: PlaybackState? = null
    private var lastProgressDispatchPosition = -1L
    private var lastProgressDispatchDuration = -1L

    // Dedicated background thread for progress polling to avoid main thread IPC blocking
    private val handlerThread = HandlerThread("ProgressSync").apply { start() }
    private val handler = Handler(handlerThread.looper)

    // A controller poll starts on the first progress tick after its interval elapses.
    internal val controllerPollWindowMs get() = CONTROLLER_POLL_INTERVAL_MS + PROGRESS_TICK_MS
    private var listeningTask: Runnable? = null

    @Synchronized
    internal fun scheduleListeningSample(atMs: Long, sample: () -> Unit) {
        if (!isRunning) return
        cancelListeningSample()
        val task = object : Runnable {
            override fun run() {
                synchronized(this@ProgressSyncController) {
                    if (!isRunning || listeningTask !== this) return
                    listeningTask = null
                }
                try {
                    sample()
                } catch (e: Exception) {
                    Log.w(TAG, "Listening threshold sample unavailable", e)
                }
            }
        }
        listeningTask = task
        handler.postDelayed(task, (atMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
    }

    @Synchronized
    internal fun cancelListeningSample() {
        listeningTask?.let { handler.removeCallbacks(it) }
        listeningTask = null
    }

    private val updateTask = object : Runnable {
        private var logCounter = 0

        override fun run() {
            if (!isRunning) {
                AppLogger.getInstance().log(TAG, "⏸️ updateTask stopped (isRunning=false)")
                return
            }

            logCounter++
            val shouldLog = (logCounter % 10 == 0)
            if (shouldLog) {
                AppLogger.getInstance().log(TAG, "🔄 updateTask running...")
            }

            updateProgress(shouldLog)

            val parsedLines = repo.liveParsedLyrics.value?.lines
            if (!parsedLines.isNullOrEmpty()) {
                updateCurrentLyricLine(parsedLines)
            }

            handler.postDelayed(this, PROGRESS_TICK_MS)
        }
    }

    fun start() {
        AppLogger.getInstance().log(TAG, "▶️ startProgressUpdater() called, isRunning=$isRunning")
        if (!isRunning) {
            isRunning = true
            handler.post(updateTask)
            AppLogger.getInstance().log(TAG, "✅ Posted updateTask to handler")
        } else {
            AppLogger.getInstance().log(TAG, "⚠️ Already running, skipping post")
        }
    }

    fun stop() {
        isRunning = false
        cancelListeningSample()
        handler.removeCallbacks(updateTask)
    }

    fun destroy() {
        stop()
        handlerThread.quitSafely()
    }

    fun setDurationIfValid(value: Long) {
        if (value > 0) duration = value
    }

    fun resetLineIndex() {
        lastLineIndex = -1
        lastLineSnapshot = null
    }

    fun resetProgressForTrackChange(newDuration: Long) {
        cancelListeningSample()
        if (BuildConfig.DEBUG) {
            val metadata = repo.liveMetadata.value
            AppLogger.getInstance().log(
                TAG,
                "[NotifyTrace] resetProgressForTrackChange pkg=${metadata?.packageName} title=${metadata?.title} artist=${metadata?.artist} oldPosition=$currentPosition oldDuration=$duration newDuration=$newDuration lastResolvedControllerKey=$lastResolvedControllerKey"
            )
        }
        duration = newDuration.coerceAtLeast(0L)
        currentPosition = 0L
        consecutiveResolveMisses = 0
        lastResolvedControllerKey = null
        lastPlaybackState = null
        lastControllerPollAtMs = 0L
        resetProgressDispatchWindow()
        repo.updateProgress(0L, duration)
    }

    private fun updateCurrentLyricLine(lines: List<OnlineLyricFetcher.LyricLine>) {
        val position = currentPosition
        var activeIndex = -1

        for (i in lines.indices) {
            val line = lines[i]
            if (position >= line.startTime && position < line.endTime) {
                activeIndex = i
                break
            }
            if (position < line.startTime) {
                break
            }
        }

        if (activeIndex == -1) {
            // Keep the previous line visible across short inter-line gaps so the
            // home dual-line preview can switch directly from (current,next) to
            // (next, next-next) without collapsing to one line in between.
            if (lastLineIndex >= 0) {
                val previous = lines.getOrNull(lastLineIndex)
                val canHoldPrevious = previous != null &&
                    position < previous.endTime + GAP_HOLD_MS
                if (canHoldPrevious) {
                    return
                }
                lastLineIndex = -1
                lastLineSnapshot = null
                repo.updateCurrentLine(null)
            }
            return
        }

        val line = lines[activeIndex]
        if (activeIndex != lastLineIndex || line != lastLineSnapshot) {
            lastLineIndex = activeIndex
            lastLineSnapshot = line

            val metadata = repo.liveMetadata.value
            val source = metadata?.packageName?.let { appNameProvider(it) } ?: "Online Lyrics"
            val parsedInfo = repo.liveParsedLyrics.value
            val apiPath = parsedInfo?.apiPath ?: "Online API"
            repo.updateLyric(
                lyric = line.text,
                app = source,
                apiPath = apiPath,
                translation = line.translation,
                roma = line.roma,
                receiveTranslation = parsedInfo?.receiveTranslation ?: true,
                receiveRomanization = parsedInfo?.receiveRomanization ?: true
            )
            repo.updateCurrentLine(line)
        }
    }

    private fun updateProgress(shouldLog: Boolean = true) {
        val now = SystemClock.elapsedRealtime()
        val state = lastPlaybackState
        val shouldPollController = state == null ||
                now - lastControllerPollAtMs >= CONTROLLER_POLL_INTERVAL_MS ||
                lastResolvedControllerKey == null

        if (shouldPollController) {
            updateProgressFromController(shouldLog)
        } else {
            updateProgressFromCachedState(state, now)
        }
    }

    private fun updateProgressFromController(shouldLog: Boolean = true) {
        if (shouldLog) {
            AppLogger.getInstance().log(TAG, "⚙️ updateProgressFromController() called")
        }

        try {
            lastControllerPollAtMs = SystemClock.elapsedRealtime()
            val mm = mediaSessionManagerProvider() ?: return
            val component = mediaComponentProvider() ?: return
            val controllers = mm.getActiveSessions(component)

            val currentMetadata = repo.liveMetadata.value
            val activeController = resolveActiveController(controllers, currentMetadata, shouldLog)
            onMediaSessionPoll?.let { observer ->
                try {
                    observer(currentMetadata, controllers)
                } catch (e: Exception) {
                    observer(null, emptyList())
                    Log.w(TAG, "Listening sync sample unavailable", e)
                }
            }

            if (activeController != null) {
                consecutiveResolveMisses = 0
                val state = activeController.playbackState
                val meta = activeController.metadata
                val durationLong = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
                if (durationLong > 0) duration = durationLong

                if (state != null) {
                    lastPlaybackState = state
                    val currentPos = computeCurrentPosition(state, SystemClock.elapsedRealtime())

                    if (shouldLog) {
                        AppLogger.getInstance().log(
                            TAG,
                            "📍 Progress [${activeController.packageName}]: ${currentPos}ms / ${duration}ms"
                        )
                    }
                    dispatchProgressIfNeeded(currentPos, force = true)
                }
            } else {
                consecutiveResolveMisses++
                lastPlaybackState = null
                maybeTriggerSessionRecheck(currentMetadata?.packageName, shouldLog)
                if (shouldLog) {
                    AppLogger.getInstance().log(TAG, "⚠️ No matching active MediaController found")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Progress Update Error: ${e.message}")
        }
    }

    private fun updateProgressFromCachedState(state: PlaybackState, now: Long) {
        val currentPos = computeCurrentPosition(state, now)
        dispatchProgressIfNeeded(currentPos, force = false)
    }

    private fun computeCurrentPosition(state: PlaybackState, now: Long): Long {
        var currentPos = state.position
        if (state.state == PlaybackState.STATE_PLAYING) {
            val timeDelta = now - state.lastPositionUpdateTime
            currentPos += (timeDelta * state.playbackSpeed).toLong()
        }

        if (duration > 0 && currentPos > duration) currentPos = duration
        if (currentPos < 0) currentPos = 0
        currentPosition = currentPos
        return currentPos
    }

    private fun dispatchProgressIfNeeded(position: Long, force: Boolean) {
        val durationChanged = duration != lastProgressDispatchDuration
        if (!force && !durationChanged && kotlin.math.abs(position - lastProgressDispatchPosition) < PROGRESS_DISPATCH_STEP_MS) {
            return
        }

        lastProgressDispatchPosition = position
        lastProgressDispatchDuration = duration
        repo.updateProgress(position, duration)
    }

    private fun resetProgressDispatchWindow() {
        lastProgressDispatchPosition = -1L
        lastProgressDispatchDuration = -1L
    }

    private fun resolveActiveController(
        controllers: List<MediaController>,
        currentMetadata: LyricRepository.MediaInfo?,
        shouldLog: Boolean
    ): MediaController? {
        val targetPackage = currentMetadata?.packageName
        val controller = MediaControllerSelection.selectProgressTarget(
            controllers = controllers,
            targetPackage = targetPackage,
            targetTitle = currentMetadata?.rawTitle ?: currentMetadata?.title,
            targetArtist = currentMetadata?.rawArtist ?: currentMetadata?.artist,
            targetDuration = currentMetadata?.duration ?: duration
        )

        if (controller == null) {
            if (!targetPackage.isNullOrBlank() && shouldLog) {
                AppLogger.getInstance().d(TAG, "⚠️ Target package '$targetPackage' has no active controller session")
            }
            lastResolvedControllerKey = null
            return null
        }

        val resolvedKey = buildControllerKey(controller)
        if (resolvedKey != lastResolvedControllerKey) {
            if (shouldLog) {
                AppLogger.getInstance().log(
                    TAG,
                    "🎯 Resolved controller -> ${controller.packageName} | ${controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown"}"
                )
            }
            lastResolvedControllerKey = resolvedKey
        }

        return controller
    }

    private fun maybeTriggerSessionRecheck(targetPackage: String?, shouldLog: Boolean) {
        if (targetPackage.isNullOrBlank()) return
        if (consecutiveResolveMisses < RECHECK_THRESHOLD) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastRecheckRequestAtMs < RECHECK_COOLDOWN_MS) return

        lastRecheckRequestAtMs = now
        if (shouldLog) {
            AppLogger.getInstance().log(
                TAG,
                "🔁 Controller resolve missed $consecutiveResolveMisses times for $targetPackage, requesting session recheck"
            )
        }
        MediaMonitorService.triggerRecheck()
    }

    private fun buildControllerKey(controller: MediaController): String {
        val metadata = controller.metadata
        return buildString {
            append(controller.packageName)
            append('|')
            append(controller.playbackState?.state ?: -1)
            append('|')
            append(metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "")
            append('|')
            append(metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "")
            append('|')
            append(metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L)
        }
    }

    private companion object {
        private const val TAG = "ProgressSyncController"
        private const val RECHECK_THRESHOLD = 5
        private const val RECHECK_COOLDOWN_MS = 1_500L
        private const val PROGRESS_TICK_MS = 200L
        private const val CONTROLLER_POLL_INTERVAL_MS = 1_000L
        private const val PROGRESS_DISPATCH_STEP_MS = 250L
        private const val GAP_HOLD_MS = 2_000L
    }
}
