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

package com.example.islandlyrics.runtime.service
import com.example.islandlyrics.R

import android.app.Notification
import android.app.PendingIntent
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Build
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.lifecycle.Observer
import com.example.islandlyrics.BuildConfig
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.LabFeatureManager
import com.example.islandlyrics.integration.scrobble.ListeningSyncManager
import com.example.islandlyrics.integration.scrobble.LocalThresholdPoll
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.state.TrackChangeDetector
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.lyrics.source.LyricGetterSource
import com.example.islandlyrics.lyrics.source.LocalLyricSource
import com.example.islandlyrics.lyrics.source.LyriconSource
import com.example.islandlyrics.lyrics.source.OnlineLyricSource
import com.example.islandlyrics.lyrics.source.SuperLyricSource
import com.example.islandlyrics.runtime.foreground.DelayedStopController
import com.example.islandlyrics.runtime.foreground.LyricForegroundController
import com.example.islandlyrics.runtime.media.LyricMediaCommandRouter
import com.example.islandlyrics.runtime.media.MediaActionController
import com.example.islandlyrics.runtime.media.ProgressSyncController
import com.example.islandlyrics.runtime.metadata.AppNameResolver
import com.example.islandlyrics.runtime.metadata.MetadataLyricFetchCoordinator
import com.example.islandlyrics.runtime.metadata.StaticLyricDetector
import com.example.islandlyrics.runtime.render.RenderModeCoordinator
import com.example.islandlyrics.ui.overlay.capsule.LyricCapsuleHandler
import com.example.islandlyrics.ui.overlay.display.LyricDisplayManager
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsRenderer
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsPlayback
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsVisibility
import com.example.islandlyrics.ui.overlay.superisland.SuperIslandHandler
import com.example.islandlyrics.ui.overlay.superisland.calibration.RightWizardController
import com.example.islandlyrics.ui.overlay.model.UIState
import com.example.islandlyrics.ui.overlay.config.CapsuleRenderMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class LyricService : Service() {

    private val trackChangeDetector = TrackChangeDetector()
    private var lastObservedTrackKey: String? = null
    private var lastObservedMetadata: LyricRepository.MediaInfo? = null

    // ── Lyric sources (each handles one acquisition path) ────────────────────
    private lateinit var localLyricSource: LocalLyricSource
    private lateinit var onlineLyricSource: OnlineLyricSource
    private lateinit var superLyricSource: SuperLyricSource
    private lateinit var lyricGetterSource: LyricGetterSource
    private lateinit var lyriconSource: LyriconSource

    private lateinit var progressSyncController: ProgressSyncController
    private lateinit var listeningSync: ListeningSyncManager
    @Volatile private var acceptingListeningSamples = false
    private lateinit var mediaActionController: MediaActionController
    private lateinit var mediaCommandRouter: LyricMediaCommandRouter
    private lateinit var appNameResolver: AppNameResolver
    private lateinit var metadataLyricFetchCoordinator: MetadataLyricFetchCoordinator
    private lateinit var foregroundController: LyricForegroundController
    private var renderModeCoordinator: RenderModeCoordinator? = null
    private var delayedStopController: DelayedStopController? = null

    private val lyricObserver = Observer<LyricRepository.LyricInfo?> { info ->
        floatingLyricsRenderer?.onLyricChanged()
        if (info != null && info.lyric.isNotBlank()) {
            val lyric = info.lyric
            val metadata = LyricRepository.getInstance().liveMetadata.value
            val title = metadata?.title ?: ""
            val artist = metadata?.artist ?: ""
            val pkg = metadata?.packageName

            if (StaticLyricDetector.isStaticMetadataLyric(lyric, metadata)) {
                AppLogger.getInstance().log(TAG, "⚠️ Detected static metadata as lyric: '$lyric'")
                
                if (pkg != null) {
                    val rule = ParserRuleHelper.getRuleForPackage(this, pkg) 
                               ?: ParserRuleHelper.createDefaultRule(pkg)

                    if (rule.useOnlineLyrics) {
                        AppLogger.getInstance().log(TAG, "Static metadata detected -> Triggering online fetch")
                        onlineLyricSource.fetchFor(title, artist, pkg) { found ->
                            val repo = LyricRepository.getInstance()
                            if (found) {
                                repo.updateLyricResolveState(LyricRepository.LyricResolveState.FOUND)
                            } else {
                                repo.reportLyricResolveFailed()
                            }
                        }
                        return@Observer
                    } else {
                        AppLogger.getInstance().log(TAG, "Static metadata detected but online fetch disabled")
                    }
                }
            }

            updateActiveHandler()
            displayManager.notifyLyricChanged(lyric)
        } else {
            // In the gap of track switching, lyrics might temporarily clear.
            // As long as we have valid metadata, update UI but DO NOT stop the handler.
            if (LyricRepository.getInstance().liveMetadata.value != null) {
                updateActiveHandler()
                displayManager.forceUpdate()
            }
        }
    }

    private val playbackObserver = Observer<Boolean> { playing ->
        if (BuildConfig.DEBUG) {
            val currentLyric = LyricRepository.getInstance().liveLyric.value
            val hasLyric = currentLyric?.lyric?.isNotBlank() == true
            val hasMetadata = LyricRepository.getInstance().liveMetadata.value != null
            AppLogger.getInstance().log(
                TAG,
                "[NotifyTrace] playbackObserver playing=$playing isAlive=$isAlive superRunning=${superIslandHandler.isRunning} capsuleRunning=${capsuleHandler?.isRunning()} hasMetadata=$hasMetadata hasLyric=$hasLyric"
            )
        }
        if (playing) {
            updateActiveHandler()
            progressSyncController.start()
            syncFloatingLyricsState(AppPreferences.of(this))
            // After the renderer is started (or confirmed running), immediately push
            // a display update so the notification appears without waiting for the
            // next visualizerLoop tick. This is especially important when resuming
            // after a background pause where the loop was idle.
            displayManager.forceUpdate()
        } else {
            progressSyncController.cancelListeningSample()
            listeningSync.interrupt()
            syncFloatingLyricsState(AppPreferences.of(this))
        }
        delayedStopController?.onPlaybackChanged(playing)
    }

    private val metadataObserver = Observer<LyricRepository.MediaInfo?> { info ->
        val current = info?.withoutRawMetadata()
        if (lastObservedMetadata == current) return@Observer
        lastObservedMetadata = current
        if (info != null) {
            progressSyncController.setDurationIfValid(info.duration)
            val trackKey = "${info.packageName}|${info.title}|${info.artist}"
            val previousTrackKey = lastObservedTrackKey
            val trackChanged = trackChangeDetector.didTrackChange(info)
            lastObservedTrackKey = trackKey
            if (BuildConfig.DEBUG) {
                AppLogger.getInstance().log(
                    TAG,
                    "[NotifyTrace] metadataObserver prevTrackKey=$previousTrackKey newTrackKey=$trackKey trackChanged=$trackChanged duration=${info.duration} rawTitle=${info.rawTitle} rawArtist=${info.rawArtist}"
                )
            }

            // A bind can recreate this service for a still-paused track with lyrics in the repository.
            val restoringPausedTrack = previousTrackKey == null &&
                FloatingLyricsVisibility.session.value.playback == FloatingLyricsPlayback.PAUSED
            if (trackChanged && !restoringPausedTrack) {
                resetForTrackChange(info)
            }
            metadataLyricFetchCoordinator.onMetadataChanged(info, trackChanged)

            // Metadata can arrive after the playback callback.  In that case
            // the first callback saw no renderable content and stopped the
            // display loop; make the renderer lifecycle follow the now-valid
            // metadata before requesting the immediate frame below.
            updateActiveHandler()
            
            // CRITICAL: Force immediate UI update to propagate new track metadata to SuperIsland
            displayManager.forceUpdate()
        }
    }

    private fun resetForTrackChange(info: LyricRepository.MediaInfo) {
        val repo = LyricRepository.getInstance()
        repo.updateLyric("", info.packageName, "System")
        repo.updateLyricResolveState(LyricRepository.LyricResolveState.PENDING)
        repo.updateParsedLyrics(
            lines = emptyList(),
            hasSyllable = false,
            timelineCapability = LyricRepository.TimelineCapability.NONE
        )
        repo.updateCurrentLine(null)
        progressSyncController.resetLineIndex()
        progressSyncController.resetProgressForTrackChange(info.duration)

        if (repo.isPlaying.value == true) {
            progressSyncController.start()
            updateActiveHandler()
        }
        if (::superLyricSource.isInitialized) superLyricSource.onTrackChanged()
        if (::lyriconSource.isInitialized) lyriconSource.onTrackChanged()
    }

    // ── SuperLyric API stub is now in SuperLyricSource ────────────────────────
    // (Removed: superLyricStub inline definition)

    private val handler = Handler(Looper.getMainLooper())

    // Cached system services — initialized once in onCreate() to avoid repeated IPC
    private var cachedMediaSessionManager: android.media.session.MediaSessionManager? = null
    private var cachedMediaComponent: android.content.ComponentName? = null

    private var capsuleHandler: LyricCapsuleHandler? = null
    private lateinit var superIslandHandler: SuperIslandHandler
    private lateinit var displayManager: LyricDisplayManager
    private var floatingLyricsRenderer: FloatingLyricsRenderer? = null
    private val floatingLyricsScope = CoroutineScope(Dispatchers.Main.immediate)
    private val pausedWindowBinder = Binder()
    private var capsuleRenderMode = CapsuleRenderMode.XIAOMI_SUPER_ISLAND
    private var calibrationController: RightWizardController? = null
    private var calibrationStartedService = false
    private var lastRenderState: UIState? = null

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (LyricRepository.ACTION_REFRESH_DIAGNOSTICS == intent?.action) {
                AppLogger.getInstance().log(TAG, "Manual diagnostic refresh requested.")
                updateAdvancedDiagnostics()
            }
        }
    }

    private val lockScreenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action
            if (action == Intent.ACTION_SCREEN_OFF ||
                action == Intent.ACTION_SCREEN_ON ||
                action == Intent.ACTION_USER_PRESENT
            ) {
                calibrationController?.finish()
                AppLogger.getInstance().log(TAG, "Lock screen state changed: $action")
                refreshLockScreenVisibility()
            }
        }
    }

    private val prefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
        if (key == CapsuleRenderMode.PREF_KEY ||
            (key == AppPreferences.Keys.SUPER_ISLAND_ENABLED_LEGACY && !p.contains(CapsuleRenderMode.PREF_KEY))
        ) {
            capsuleRenderMode = CapsuleRenderMode.effective(p)
            AppLogger.getInstance().log(TAG, "Mode Switched via Settings -> capsuleRenderMode: $capsuleRenderMode")
            renderModeCoordinator?.setMode(capsuleRenderMode)
            updateActiveHandler()
        } else if (
            key == LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED || key == FloatingLyricsVisibility.KEEP_ON_PAUSE ||
            key == "service_enabled"
        ) {
            syncFloatingLyricsState(p)
        } else if (key == OfflineModeManager.KEY_FULLY_OFFLINE_MODE && p.getBoolean(key, false)) {
            AppLogger.getInstance().log(TAG, "Offline mode enabled -> cancelling online lyric requests")
            onlineLyricSource.cancel()
        } else if (key == "parser_rules_json") {
            syncPushLyricSources()
        } else if (key == AppPreferences.Keys.NOTIFICATION_LOCK_SCREEN_HIDDEN) {
            refreshLockScreenVisibility()
        } else if (
            key == AppPreferences.Keys.FILTER_ONLINE_LYRIC_INFO_LINES ||
            key == AppPreferences.Keys.FULLSCREEN_PLAYBACK_DUET_ALIGNMENT
        ) {
            AppLogger.getInstance().log(TAG, "Online lyric presentation preference changed ($key) -> reapplying")
            if (::progressSyncController.isInitialized) {
                progressSyncController.resetLineIndex()
            }
            if (::onlineLyricSource.isInitialized) {
                onlineLyricSource.reapplyForCurrentTrack()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isAlive = true
        
        val prefs = AppPreferences.of(this)
        capsuleRenderMode = CapsuleRenderMode.effective(prefs)

        foregroundController = LyricForegroundController(this)
        foregroundController.createNotificationChannel()
        if (RomUtils.isLiveUpdateSupported()) {
            capsuleHandler = LyricCapsuleHandler(this, this)
        }
        superIslandHandler = SuperIslandHandler(this, this)
        floatingLyricsRenderer = FloatingLyricsRenderer(this) { action ->
            mediaCommandRouter.handleServiceAction(action)
        }
        displayManager = LyricDisplayManager(this).apply {
            onStateUpdated = { state ->
                lastRenderState = state
                if (calibrationController?.active != true) {
                    renderModeCoordinator?.render(state)
                    floatingLyricsRenderer?.render(state)
                }
            }
        }
        renderModeCoordinator = RenderModeCoordinator(
            displayManager,
            capsuleHandler,
            superIslandHandler
        )
        renderModeCoordinator!!.setMode(capsuleRenderMode)
        delayedStopController = DelayedStopController(
            handler = handler,
            prefsProvider = { AppPreferences.of(this@LyricService) },
            onStop = {
                if (calibrationController?.active != true) {
                    progressSyncController.stop()
                    listeningSync.interrupt()
                    renderModeCoordinator!!.stopForCurrentMode()
                    AppLogger.getInstance().log(TAG, "🛑 Renderer stopped: Playback stopped (Delayed)")
                }
            }
        )
        calibrationController = RightWizardController(this,
            prepareRenderer = {
                delayedStopController?.cancel()
                floatingLyricsRenderer?.stop()
                superIslandHandler.prepareCalibration(lastRenderState)
            },
            restoreRenderer = { restoreAfterCalibration() }
        )

        // Cache system services once here rather than in every IPC call
        cachedMediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as android.media.session.MediaSessionManager
        cachedMediaComponent = android.content.ComponentName(this, MediaMonitorService::class.java)
        appNameResolver = AppNameResolver(this)
        listeningSync = ListeningSyncManager.of(this)
        acceptingListeningSamples = true
        progressSyncController = ProgressSyncController(
            repo = LyricRepository.getInstance(),
            appNameProvider = { pkg -> getAppName(pkg) },
            mediaSessionManagerProvider = { cachedMediaSessionManager },
            mediaComponentProvider = { cachedMediaComponent },
            onMediaSessionPoll = { info, sessions ->
                if (acceptingListeningSamples && listeningSync.shouldSample() && info?.mediaSessionToken != null) {
                    val primaryToken = MediaMonitorService.currentLyricsPlayer()?.sessionToken
                    val controller = sessions.firstOrNull { it.sessionToken == primaryToken }
                    listeningSync.observe(
                        info, controller,
                        pollWindowMs = progressSyncController.controllerPollWindowMs,
                        schedule = ::scheduleThresholdPoll,
                    )
                } else {
                    listeningSync.interrupt()
                }
            },
        )
        mediaActionController = MediaActionController(
            mediaSessionManagerProvider = { cachedMediaSessionManager },
            mediaComponentProvider = { cachedMediaComponent },
            targetPackageProvider = { LyricRepository.getInstance().liveMetadata.value?.packageName }
        )
        mediaCommandRouter = LyricMediaCommandRouter(this, mediaActionController)
        
        // Initialise lyric sources
        localLyricSource = LocalLyricSource(this)
        onlineLyricSource = OnlineLyricSource(this)
        superLyricSource  = SuperLyricSource(
            context = this,
            onlineLyricSource = onlineLyricSource
        )
        lyricGetterSource = LyricGetterSource(this, onlineLyricSource)
        lyriconSource = LyriconSource(this)
        metadataLyricFetchCoordinator = MetadataLyricFetchCoordinator(
            context = this,
            localLyricSource = localLyricSource,
            onlineLyricSource = onlineLyricSource
        )
        syncPushLyricSources()

        // Attempt to restore state after a fair-memory KILL
        com.example.islandlyrics.runtime.memory.FairMemoryManager.getInstance().tryRestoreState(this)

        mediaCommandRouter.register()

        // Register refresh receiver
        val refreshFilter = IntentFilter(LyricRepository.ACTION_REFRESH_DIAGNOSTICS)
        registerReceiver(refreshReceiver, refreshFilter, Context.RECEIVER_NOT_EXPORTED)

        val lockScreenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(lockScreenReceiver, lockScreenFilter, Context.RECEIVER_EXPORTED)

        AppPreferences.of(this).registerOnSharedPreferenceChangeListener(prefsListener)

        // Observe Repository
        val repo = LyricRepository.getInstance()
        repo.liveLyric.observeForever(lyricObserver)
        repo.isPlaying.observeForever(playbackObserver)  // Controls capsule lifecycle + progress tracking
        repo.liveMetadata.observeForever(metadataObserver)
        repo.liveParsedLyrics.observeForever(parsedLyricsObserver)
        repo.liveProgress.observeForever(progressObserver)
        floatingLyricsScope.launch {
            FloatingLyricsVisibility.session.collect { session ->
                displayManager.updatePlaybackSession(session)
                syncFloatingLyricsState(AppPreferences.of(this@LyricService))
            }
        }
        floatingLyricsScope.launch {
            FloatingLyricsVisibility.permissionChanged.collect {
                syncFloatingLyricsState(AppPreferences.of(this@LyricService))
            }
        }
    }

    private fun scheduleThresholdPoll(poll: LocalThresholdPoll) {
        progressSyncController.scheduleListeningSample(poll.atMs) {
            if (!acceptingListeningSamples || !listeningSync.needsThresholdPoll(poll)) return@scheduleListeningSample
            val component = cachedMediaComponent ?: return@scheduleListeningSample
            val sessions = cachedMediaSessionManager?.getActiveSessions(component) ?: return@scheduleListeningSample
            val token = MediaMonitorService.currentLyricsPlayer()?.sessionToken
            val current = sessions.firstOrNull { it.sessionToken == token }
            listeningSync.observe(
                LyricRepository.getInstance().liveMetadata.value,
                current,
                extra = poll,
                schedule = ::scheduleThresholdPoll,
            )
        }
    }

    private val progressObserver = Observer<LyricRepository.PlaybackProgress?> {
        floatingLyricsRenderer?.onPlaybackPositionChanged()
    }

    private val parsedLyricsObserver = Observer<LyricRepository.ParsedLyricsInfo?> { parsed ->
        floatingLyricsRenderer?.onParsedLyricsChanged(parsed)
    }

    private fun syncFloatingLyricsState(prefs: android.content.SharedPreferences) {
        val calibrating = calibrationController?.active == true
        val shouldRun = FloatingLyricsVisibility.shouldShow(this, prefs, calibrating)
        floatingLyricsRenderer?.updatePlayback(FloatingLyricsVisibility.session.value)
        if (shouldRun) {
            floatingLyricsRenderer?.start()
        } else {
            floatingLyricsRenderer?.stop()
        }
    }

    private fun finishPlaybackService() {
        delayedStopController?.cancel()
        progressSyncController.stop()
        listeningSync.interrupt()
        renderModeCoordinator?.stopForCurrentMode()
        stopForeground(STOP_FOREGROUND_REMOVE)
        foregroundController.clearForegroundSlotPrimed("mediaIdle")
        stopSelf()
    }

    private fun syncPushLyricSources() {
        if (!::superLyricSource.isInitialized || !::lyricGetterSource.isInitialized || !::lyriconSource.isInitialized) return
        superLyricSource.stop()
        lyricGetterSource.stop()
        lyriconSource.stop()
        superLyricSource.start()
        lyricGetterSource.start()
        lyriconSource.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: "null"
        if (action == RightWizardController.ACTION_START) {
            if (calibrationController?.active == true) return START_NOT_STICKY
            calibrationStartedService = intent?.getBooleanExtra(RightWizardController.EXTRA_STARTED_FOR_CALIBRATION, false) == true
            val stopIntent = PendingIntent.getService(this, 9011,
                Intent(this, LyricService::class.java).setAction(RightWizardController.ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            startForegroundTracked(1001, Notification.Builder(this, "lyric_capsule_channel")
                .setSmallIcon(R.drawable.ic_music_note).setContentTitle(getString(R.string.wizard_running))
                .setOngoing(true).setOnlyAlertOnce(true)
                .addAction(Notification.Action.Builder(null, getString(R.string.wizard_pause), stopIntent).build())
                .build(), "rightCalibrationStart")
            if (calibrationController?.start() != true) restoreAfterCalibration()
            return START_NOT_STICKY
        }
        if (action == RightWizardController.ACTION_STOP) {
            calibrationController?.finish()
            return START_NOT_STICKY
        }
        AppLogger.getInstance().log(TAG, "onStartCommand Received Action: $action")
        if (BuildConfig.DEBUG) {
            AppLogger.getInstance().log(
                TAG,
                "[NotifyTrace] onStartCommand action=$action startId=$startId isAlive=$isAlive mode=$capsuleRenderMode superRunning=${superIslandHandler.isRunning} capsuleRunning=${capsuleHandler?.isRunning()}"
            )
        }

        // 1. Proactively sync the render mode preference
        val prefs = AppPreferences.of(this)
        capsuleRenderMode = CapsuleRenderMode.effective(prefs)
        renderModeCoordinator?.setMode(capsuleRenderMode)
        syncFloatingLyricsState(prefs)

        if (action == ACTION_MEDIA_IDLE) {
            if (calibrationController?.active == true ||
                FloatingLyricsVisibility.session.value.playback == FloatingLyricsPlayback.PLAYING
            ) return START_STICKY
            // The media listener binds for a visible paused window. End the started service
            // and its foreground notification; the binding keeps the window alive.
            finishPlaybackService()
            return START_NOT_STICKY
        }

        // [Fix Task 1] Immediate Foreground Promotion
        foregroundController.createNotificationChannel()

        foregroundController.maybeWarmForegroundSlot(action)

        // 2. Ensure only the correct handler is running
        updateActiveHandler()

        // CRITICAL FIX: Prioritize the Rich Capsule Notification if it's already active
        // 3. Promote to foreground (avoid redundant channel creation)
        if (superIslandHandler.isRunning == true ||
            capsuleHandler?.isRunning() == true
        ) {
            displayManager.forceUpdate()
        }

        if ("ACTION_STOP" == action) {
            calibrationController?.finish(restore = false)
            @Suppress("DEPRECATION")
            stopForeground(true)
            foregroundController.clearForegroundSlotPrimed("actionStop")
            stopSelf()
            return START_NOT_STICKY
        } else if (mediaCommandRouter.handleServiceAction(action)) {
            return START_STICKY
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder = pausedWindowBinder

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        floatingLyricsRenderer?.onDisplayConfigurationChanged()
    }

    override fun onDestroy() {
        acceptingListeningSamples = false
        listeningSync.interrupt()
        super.onDestroy()
        isAlive = false
        floatingLyricsScope.cancel()
        calibrationController?.finish(restore = false)
        foregroundController.clearForegroundSlotPrimed("onDestroy")
        AppLogger.getInstance().log(TAG, "Service Destroyed")
        progressSyncController.stop()
        progressSyncController.destroy()
        delayedStopController?.cancel()
        floatingLyricsRenderer?.stop()
        renderModeCoordinator?.stopAll() ?: run {
            // Fallback: manually stop SuperIsland when coordinator isn't initialized
            superIslandHandler.stop()
            displayManager.stop()
        }
        
        superLyricSource.stop()
        lyricGetterSource.stop()
        lyriconSource.stop()
        localLyricSource.cancel()
        onlineLyricSource.cancel()
        
        AppPreferences.of(this).unregisterOnSharedPreferenceChangeListener(prefsListener)
        val repo = LyricRepository.getInstance()
        repo.liveLyric.removeObserver(lyricObserver)
        repo.isPlaying.removeObserver(playbackObserver)
        repo.liveMetadata.removeObserver(metadataObserver)
        repo.liveParsedLyrics.removeObserver(parsedLyricsObserver)
        repo.liveProgress.removeObserver(progressObserver)
        
        try {
            mediaCommandRouter.unregister()
            unregisterReceiver(refreshReceiver)
            unregisterReceiver(lockScreenReceiver)
        } catch (e: Exception) {
            AppLogger.getInstance().e(TAG, "Failed to unregister receivers: ${e.message}")
        }
        
        broadcastStatus("🔴 Stopped")
    }
    
    // ── Online lyric fetching is now in OnlineLyricSource ────────────────────
    // (Removed: tryFetchOnlineLyrics inline implementation)

    fun isForegroundSlotPrimed(): Boolean = foregroundController.isForegroundSlotPrimed()

    fun startForegroundTracked(notificationId: Int, notification: Notification, reason: String) {
        foregroundController.startForegroundTracked(notificationId, notification, reason)
    }

    private fun broadcastStatus(status: String) {
        val intent = Intent("com.example.islandlyrics.STATUS_UPDATE")
        intent.putExtra("status", status)
        intent.setPackage(packageName)
        sendBroadcast(intent)
    }

    private fun refreshLockScreenVisibility() {
        renderModeCoordinator?.refreshLockScreenVisibility()
    }

    private fun updateActiveHandler() {
        if (calibrationController?.active == true) return
        val currentLyric = LyricRepository.getInstance().liveLyric.value
        val hasLyric = currentLyric != null && currentLyric.lyric.isNotBlank()
        val hasMetadata = LyricRepository.getInstance().liveMetadata.value != null
        val playing = LyricRepository.getInstance().isPlaying.value ?: false
        val shouldRender = playing && (hasMetadata || hasLyric)

        val coordinator = renderModeCoordinator
        if (coordinator != null) {
            // Render state should follow MediaSession playback + session content,
            // not whether a lyric source happened to push a line.
            coordinator.updateActiveHandler(shouldRender)
        } else {
            // Live Update disabled: SuperIsland is the only renderer
            if (shouldRender && !superIslandHandler.isRunning) {
                superIslandHandler.start()
            } else if (!shouldRender) {
                superIslandHandler.stop()
            }
        }
    }

    private fun restoreAfterCalibration() {
        if (!isAlive) return
        superIslandHandler.stop()
        updateActiveHandler()
        val prefs = AppPreferences.of(this)
        syncFloatingLyricsState(prefs)
        displayManager.forceUpdate()
        if (FloatingLyricsVisibility.session.value.playback == FloatingLyricsPlayback.PAUSED &&
            FloatingLyricsVisibility.shouldShow(this, prefs)
        ) {
            finishPlaybackService()
            return
        }
        if (superIslandHandler.isRunning != true && capsuleHandler?.isRunning() != true) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            foregroundController.clearForegroundSlotPrimed("rightCalibrationEnd")
            if (calibrationStartedService) stopSelf()
        }
    }

    private fun getAppName(pkg: String): String {
        return appNameResolver.resolve(pkg)
    }

    private fun updateAdvancedDiagnostics() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val canPost = if (Build.VERSION.SDK_INT >= 36) {
            nm.canPostPromotedNotifications()
        } else {
            false
        }
        
        LyricRepository.getInstance().mergeDiagnostics { old ->
            old.copy(
                canPostPromoted = canPost,
                isIslandSupported = com.example.islandlyrics.core.platform.RomUtils.isIslandSupported(),
                islandVersion = com.example.islandlyrics.core.platform.RomUtils.getFocusProtocolVersion(this),
                hasFocusPermission = com.example.islandlyrics.core.platform.RomUtils.hasFocusPermission(this)
            )
        }
    }

    companion object {
        internal const val ACTION_MEDIA_IDLE = "com.example.islandlyrics.ACTION_MEDIA_IDLE"
        private const val TAG = "LyricService"
        @Volatile var isAlive: Boolean = false
    }
}
