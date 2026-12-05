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

import android.content.ComponentName
import com.example.islandlyrics.BuildConfig
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.lyrics.state.LyricRepository
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import androidx.core.content.edit
import androidx.core.graphics.scale
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.LabFeatureManager
import com.example.islandlyrics.runtime.media.MediaControllerSelection
import com.example.islandlyrics.runtime.media.MediaSessionVisibilityBridge
import com.example.islandlyrics.runtime.playingapp.NewPlayingAppNotifier
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsPlayback
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsClock
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTrack
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsVisibility
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class MediaMonitorService : NotificationListenerService() {

    enum class ConnectionState {
        CONNECTING,
        CONNECTED,
        DISCONNECTED
    }

    private var mediaSessionManager: MediaSessionManager? = null
    private var componentName: ComponentName? = null
    private var prefs: SharedPreferences? = null
    private var hasEstablishedConnection = false

    private val allowedPackages = HashSet<String>()
    private val configuredPackages = HashSet<String>()
    
    private val activeControllers = ArrayList<MediaController>()
    private val controllerCallbacks = HashMap<MediaController, MediaController.Callback>()
    
    // Deduplication: Track last metadata hash to avoid processing duplicates
    private var lastMetadataHash: Int = 0
    private var lastMetadataSession: MediaSession.Token? = null
    private var lastPlaybackMetadataCheckAt = 0L
    private var lastComputedIsPlaying: Boolean? = null

    // Debounce Token
    private val updateToken = Any()
    
    // Deduplication: Track last controller signatures
    private var lastControllerSignatures: String = ""

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        // Debounce updates (200ms)
        handler.removeCallbacksAndMessages(updateToken)
        val r = Runnable { updateControllers(controllers) }
        handler.postAtTime(r, updateToken, SystemClock.uptimeMillis() + 200)
    }

    private val handler = Handler(Looper.getMainLooper())
    private val floatingLyricsScope = CoroutineScope(Dispatchers.Main)
    private var pausedWindowBound = false
    private val pausedWindowConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) = Unit
        override fun onServiceDisconnected(name: ComponentName) = Unit
    }
    private val stopRunnable = Runnable {
        if (!LyricService.isAlive) return@Runnable
        AppLogger.getInstance().log(TAG, "Stopping service after debounce.")
        val intent = Intent(this@MediaMonitorService, LyricService::class.java)
        intent.action = LyricService.ACTION_MEDIA_IDLE
        startService(intent)
    }
    
    // Health check mechanism
    private val healthCheckRunnable = object : Runnable {
        override fun run() {
            // Verify connection is still valid
            if (isConnected && mediaSessionManager != null && componentName != null) {
                try {
                    // Test access - this will throw if permission is revoked
                    mediaSessionManager?.getActiveSessions(componentName)
                    AppLogger.getInstance().log(TAG, "Health Check: OK")
                } catch (_: SecurityException) {
                    AppLogger.getInstance().log(TAG, "Health Check: FAILED - Permission lost")
                    isConnected = false
                    // Request rebind
                    requestRebind(this@MediaMonitorService)
                }
            }
            // Keep health checks running in background so we can self-heal listener disconnects.
            handler.postDelayed(this, HEALTH_CHECK_INTERVAL_MS)
        }
    }

    private val rebindRetryRunnable = object : Runnable {
        override fun run() {
            if (isConnected) return
            requestRebind(this@MediaMonitorService)
            handler.postDelayed(this, REBIND_RETRY_INTERVAL_MS)
        }
    }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (PREF_PARSER_RULES == key) {
            loadWhitelist()
            recheckSessions()
        } else if ("service_enabled" == key) {
            recheckSessions()
            syncPausedWindowBinding()
        } else if (key == LabFeatureManager.KEY_FLOATING_LYRICS_ENABLED || key == FloatingLyricsVisibility.KEEP_ON_PAUSE) {
            syncPausedWindowBinding()
        } else if (NewPlayingAppNotifier.PREF_ENABLED == key) {
            if (prefs?.getBoolean(NewPlayingAppNotifier.PREF_ENABLED, false) == true) {
                recheckSessions()
            } else {
                NewPlayingAppNotifier.cancelAll(this)
            }
        }
    }

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (LyricRepository.ACTION_REFRESH_DIAGNOSTICS == intent?.action) {
                AppLogger.getInstance().log(TAG, "Manual diagnostic refresh requested.")
                updateDiagnostics()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = AppPreferences.of(this)
        // Load initial whitelist
        loadWhitelist()
        // Register pref listener
        prefs?.registerOnSharedPreferenceChangeListener(prefListener)
        floatingLyricsScope.launch {
            FloatingLyricsVisibility.session.collect { syncPausedWindowBinding() }
        }

        // Register refresh receiver
        val filter = IntentFilter(LyricRepository.ACTION_REFRESH_DIAGNOSTICS)
        registerReceiver(refreshReceiver, filter, RECEIVER_NOT_EXPORTED)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        hasEstablishedConnection = true
        isConnected = true
        handler.removeCallbacks(rebindRetryRunnable)
        AppLogger.getInstance().log(TAG, "onListenerConnected - Service binding initiated")

        val fgAt = lastForegroundUptimeMs
        if (fgAt > 0L) {
            val delay = SystemClock.uptimeMillis() - fgAt
            AppLogger.getInstance().log(TAG, "onListenerConnected delay since foreground: ${delay}ms")
        }
        
        // CRITICAL FIX: Ensure SharedPreferences is initialized
        // This may be called before onCreate() in some rebind scenarios
        if (prefs == null) {
            prefs = AppPreferences.of(this)
            prefs?.registerOnSharedPreferenceChangeListener(prefListener)
            AppLogger.getInstance().log(TAG, "SharedPreferences initialized in onListenerConnected")
        }
        
        // CRITICAL FIX: Reload whitelist to ensure it's current
        // This prevents stale or empty whitelist after service restart
        loadWhitelist()
        resetSessionTracking()
        
        mediaSessionManager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        componentName = ComponentName(this, MediaMonitorService::class.java)

        mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsChangedListener, componentName)

        // Start health check monitoring
        handler.postDelayed(healthCheckRunnable, 30000)

        // CRITICAL FIX: Add delayed retry mechanism for getActiveSessions
        // Permissions may not be fully effective immediately after rebind
        handler.postDelayed({
            try {
                val controllers = mediaSessionManager?.getActiveSessions(componentName)
                AppLogger.getInstance().log(TAG, "Successfully retrieved ${controllers?.size ?: 0} active sessions")
                updateControllers(controllers)
            } catch (e: SecurityException) {
                AppLogger.getInstance().log(TAG, "Security Error on initial check: ${e.message}")
                // Retry once after 200ms in case permission is still being granted
                handler.postDelayed({
                    try {
                        val controllers = mediaSessionManager?.getActiveSessions(componentName)
                        AppLogger.getInstance().log(TAG, "Retry successful: ${controllers?.size ?: 0} sessions")
                        updateControllers(controllers)
                    } catch (e2: SecurityException) {
                        AppLogger.getInstance().log(TAG, "Retry failed: ${e2.message} - Permission may need manual grant")
                    }
                }, 200)
            }
        }, 100)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (hasEstablishedConnection) {
            isConnected = false
        } else {
            AppLogger.getInstance().log(TAG, "onListenerDisconnected during initial binding; keep CONNECTING")
        }
        AppLogger.getInstance().log(TAG, "onListenerDisconnected - Service unbound")
        
        // Stop health check
        handler.removeCallbacks(healthCheckRunnable)
        handler.removeCallbacks(rebindRetryRunnable)
        handler.post(rebindRetryRunnable)
        
        mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        
        // Clean up all callbacks
        synchronized(activeControllers) {
            controllerCallbacks.forEach { (controller, callback) ->
                controller.unregisterCallback(callback)
            }
            controllerCallbacks.clear()
            activeControllers.clear()
        }
        resetSessionTracking()
        FloatingLyricsVisibility.updatePlayback(FloatingLyricsPlayback.INACTIVE)
        releasePausedWindowBinding()
        LyricRepository.getInstance().updatePlaybackStatus(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
            isConnected = false
        }
        handler.removeCallbacks(healthCheckRunnable)
        handler.removeCallbacks(rebindRetryRunnable)
        handler.removeCallbacksAndMessages(updateToken)
        handler.removeCallbacks(stopRunnable)
        floatingLyricsScope.cancel()
        releasePausedWindowBinding()
        prefs?.unregisterOnSharedPreferenceChangeListener(prefListener)
        try {
            unregisterReceiver(refreshReceiver)
        } catch (_: Exception) {
            // Ignored
        }
    }

    fun recheckSessions() {
        if (mediaSessionManager != null && componentName != null) {
            try {
                resetSessionTracking()
                updateControllers(mediaSessionManager?.getActiveSessions(componentName))
            } catch (e: SecurityException) {
                AppLogger.getInstance().log(TAG, "Error refreshing sessions: ${e.message}")
            }
        }
    }

    private fun loadWhitelist() {
        // Use ParserRuleHelper to get all configured parser rules
        val rules = ParserRuleHelper.loadRules(this)
        val set = rules.filter { it.enabled }.map { it.packageName }.toSet()
        allowedPackages.clear()
        allowedPackages.addAll(set)
        configuredPackages.clear()
        configuredPackages.addAll(rules.map { it.packageName })
        AppLogger.getInstance().log(TAG, "Whitelist updated: ${allowedPackages.size} enabled apps: ${allowedPackages.joinToString()}")
    }

    private fun updateControllers(controllers: List<MediaController>?) {

        // CHECK MASTER SWITCH
        val isServiceEnabled = prefs?.getBoolean("service_enabled", true) ?: true
        if (!isServiceEnabled) {
            AppLogger.getInstance().log(TAG, "Master Switch OFF. Ignoring updates.")
            NewPlayingAppNotifier.cancelAll(this)
            synchronized(activeControllers) {
                controllerCallbacks.forEach { (controller, callback) ->
                    controller.unregisterCallback(callback)
                }
                controllerCallbacks.clear()
                activeControllers.clear()
            }
            LyricRepository.getInstance().updatePlaybackStatus(false)
            FloatingLyricsVisibility.updatePlayback(FloatingLyricsPlayback.INACTIVE)
            return
        }

        controllers?.forEach { controller ->
            if (allowedPackages.contains(controller.packageName)) {
                MediaSessionVisibilityBridge.ensureVisible(this, controller)
            }
        }

        NewPlayingAppNotifier.maybeNotify(this, controllers ?: emptyList(), configuredPackages)
        
        // DEDUPLICATION CHECK
        val currentSignatures = controllers?.joinToString("|") { "${it.packageName}@${it.hashCode()}" } ?: "null"
        if (currentSignatures == lastControllerSignatures && hasFreshControllerBindings(controllers)) {
            AppLogger.getInstance().d(TAG, "Duplicate session update ignored.")
            return
        }
        lastControllerSignatures = currentSignatures
        AppLogger.getInstance().d(TAG, "Processing new session update: $currentSignatures")
        
        // Robust update: Wipe and Replace
        // This eliminates stale state issues at the cost of slight overhead
        synchronized(activeControllers) {
            // 1. Unregister ALL old
            controllerCallbacks.forEach { (controller, callback) ->
                try {
                    controller.unregisterCallback(callback)
                } catch (_: Exception) { /* Ignore */ }
            }
            controllerCallbacks.clear()
            activeControllers.clear()

            // 2. Register ALL new (if valid)
            if (controllers != null) {
                controllers.forEach { controller ->
                    try {
                        val callback = object : MediaController.Callback() {
                            override fun onPlaybackStateChanged(state: PlaybackState?) {
                                handler.post {
                                    checkServiceState() // Priority might have changed

                                    val primary = getPrimaryController()
                                    val now = SystemClock.elapsedRealtime()
                                    if (primary != null && (
                                            primary.sessionToken != lastMetadataSession ||
                                                (primary.sessionToken == controller.sessionToken &&
                                                    now - lastPlaybackMetadataCheckAt >= PLAYBACK_METADATA_POLL_MS)
                                            )
                                    ) {
                                        // Some players skip onMetadataChanged. Poll the primary session as a fallback.
                                        lastPlaybackMetadataCheckAt = now
                                        updateMetadataIfPrimary(primary)
                                    }

                                    val suggestion = getSuggestionController()
                                    if (suggestion != null) {
                                        updateMetadataForSuggestion(suggestion)
                                    }
                                    updateDiagnostics()
                                }
                            }

                            override fun onMetadataChanged(metadata: MediaMetadata?) {
                                handler.post {
                                    updateMetadataIfPrimary(controller)
                                }
                            }
                            
                            override fun onSessionDestroyed() {
                                handler.post {
                                    FloatingLyricsVisibility.endMediaSession(controller.sessionToken)
                                    recheckSessions() // Force full refresh
                                }
                            }
                        }
                        
                        controller.registerCallback(callback)
                        controllerCallbacks[controller] = callback
                        activeControllers.add(controller)
                        
                    } catch (_: Exception) {
                        AppLogger.getInstance().e(TAG, "Failed to hook controller: ${controller.packageName}")
                    }
                }
            }
        }

        // Initial check
        checkServiceState()

        // Force update from primary
        val primary = getPrimaryController()
        if (primary != null) {
            updateMetadataIfPrimary(primary)
        }

        // Suggestion update: find the best candidate for recommendation
        val suggestionCandidate = getSuggestionController()
        if (suggestionCandidate != null) {
            updateMetadataForSuggestion(suggestionCandidate)
        }
        
        // Report Diagnostics
        updateDiagnostics()
    }

    private fun updateDiagnostics() {
        val primary = getPrimaryController()
        LyricRepository.getInstance().mergeDiagnostics { old ->
            old.copy(
                isConnected = isConnected,
                totalControllers = activeControllers.size,
                whitelistedControllers = activeControllers.count { allowedPackages.contains(it.packageName) },
                primaryPackage = primary?.packageName ?: "None",
                whitelistSize = allowedPackages.size,
                lastUpdateParams = "Playing: ${primary?.playbackState?.state == PlaybackState.STATE_PLAYING}",
                timestamp = System.currentTimeMillis(),
                // OS level static checks
                isIslandSupported = com.example.islandlyrics.core.platform.RomUtils.isIslandSupported(),
                islandVersion = com.example.islandlyrics.core.platform.RomUtils.getFocusProtocolVersion(this),
                hasFocusPermission = com.example.islandlyrics.core.platform.RomUtils.hasFocusPermission(this),
                canPostPromoted = com.example.islandlyrics.core.platform.RomUtils.canPostPromotedNotifications(this)
            )
        }
    }

    private fun hasFreshControllerBindings(controllers: List<MediaController>?): Boolean {
        val expectedCount = controllers?.size ?: 0
        synchronized(activeControllers) {
            if (activeControllers.size != expectedCount || controllerCallbacks.size != expectedCount) {
                return false
            }
            return controllers?.all { controllerCallbacks.containsKey(it) } ?: controllerCallbacks.isEmpty()
        }
    }

    private fun resetSessionTracking() {
        lastMetadataHash = 0
        lastMetadataSession = null
        lastPlaybackMetadataCheckAt = 0L
        lastComputedIsPlaying = null
        lastControllerSignatures = ""
    }

    private fun checkServiceState() {
        if (prefs?.getBoolean("service_enabled", true) == false) return
        maybeNotifyNewPlayingApps()

        val primary = getPrimaryController()
        // STRICT: Only start service if primary is WHITELISTED
        val isWhitelisted = allowedPackages.contains(primary?.packageName)
        val playbackState = primary?.playbackState
        val state = playbackState?.state
        val isPlaying = isWhitelisted && (
            state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_BUFFERING ||
            state == PlaybackState.STATE_CONNECTING ||
            state == PlaybackState.STATE_SKIPPING_TO_NEXT ||
            state == PlaybackState.STATE_SKIPPING_TO_PREVIOUS ||
            state == PlaybackState.STATE_FAST_FORWARDING ||
            state == PlaybackState.STATE_REWINDING
        )

        val floatingPlayback = when {
            isPlaying -> FloatingLyricsPlayback.PLAYING
            isWhitelisted && state == PlaybackState.STATE_PAUSED -> FloatingLyricsPlayback.PAUSED
            else -> FloatingLyricsPlayback.INACTIVE
        }
        val track = if (primary != null && floatingPlayback != FloatingLyricsPlayback.INACTIVE) {
            val resolved = LyricRepository.getInstance().liveMetadata.value?.takeIf {
                it.mediaSessionToken == primary.sessionToken
            }
            resolved?.let {
                FloatingLyricsTrack(it.packageName, it.mediaId.trim(), it.mediaUri.trim(), it.title.trim(), it.artist.trim())
            } ?: primary.metadata?.let { metadata ->
                FloatingLyricsTrack(
                    player = primary.packageName,
                    mediaId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty().trim(),
                    mediaUri = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_URI).orEmpty().trim(),
                    title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty().trim(),
                    artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty().trim()
                )
            }
        } else {
            null
        }
        val floatingPrefs = prefs ?: AppPreferences.of(this)
        val wasVisible = floatingPlayback == FloatingLyricsPlayback.PAUSED && FloatingLyricsVisibility.shouldShow(this, floatingPrefs)
        val token = primary?.sessionToken?.takeIf { isWhitelisted }
        if (token != null && state == PlaybackState.STATE_STOPPED) FloatingLyricsVisibility.endMediaSession(token)
        FloatingLyricsVisibility.updatePlayback(
            floatingPlayback, track, token.takeIf { state != PlaybackState.STATE_STOPPED },
            isActuallyPlaying = state == PlaybackState.STATE_PLAYING,
            wasVisible = wasVisible,
            clock = playbackState?.takeIf {
                floatingPlayback != FloatingLyricsPlayback.INACTIVE && it.position >= 0L &&
                    (state != PlaybackState.STATE_PLAYING || it.lastPositionUpdateTime > 0L)
            }
                ?.let {
                    FloatingLyricsClock(
                        positionMs = it.position,
                        updatedAtMs = it.lastPositionUpdateTime,
                        speed = if (state == PlaybackState.STATE_PLAYING) it.playbackSpeed.coerceAtLeast(0f) else 0f
                    )
                }
        )

        val shouldForceStart = isPlaying && !LyricService.isAlive
        // Only act if the state has genuinely changed, unless LyricService died and needs recovery.
        if (lastComputedIsPlaying == isPlaying && !shouldForceStart) {
            return
        }
        lastComputedIsPlaying = isPlaying

        if (isPlaying) {
            // Cancel any pending stop
            handler.removeCallbacks(stopRunnable)

            // Start/Update Service
            val intent = Intent(this, LyricService::class.java)
            try {
                startForegroundService(intent)
            } catch (e: Exception) {
                AppLogger.getInstance().e(TAG, "Exception starting foreground service: ${e.message}")
                try {
                    startService(intent) // Fallback for strict OS limits
                } catch (e2: Exception) {
                    AppLogger.getInstance().e(TAG, "Fallback startService also failed: ${e2.message}")
                }
            }

            // Sync State
            LyricRepository.getInstance().updatePlaybackStatus(true)

        } else {
            // Debounce Stop
            handler.removeCallbacks(stopRunnable)
            
            // IMMEDIATELY sync the paused state so LyricService's progress updater stops running
            // (LyricService has its own UI debounce logic, so the UI won't flicker)
            LyricRepository.getInstance().updatePlaybackStatus(false)
            
            // Fix: Use user preference for delay
            // Default 500ms debounce for "Immediate" to handle track switches
            val dismissDelay = prefs?.getLong("notification_dismiss_delay", 0L) ?: 0L
            val finalDelay = if (dismissDelay == 0L) 500L else dismissDelay

            AppLogger.getInstance().log(TAG, "⏸️ Playback stopped/paused. Scheduling Stop in ${finalDelay}ms")
            handler.postDelayed(stopRunnable, finalDelay)
        }
    }

    private fun syncPausedWindowBinding() {
        val preferences = prefs ?: return
        val shouldBind = isConnected &&
            FloatingLyricsVisibility.session.value.playback == FloatingLyricsPlayback.PAUSED &&
            FloatingLyricsVisibility.shouldShow(this, preferences)
        if (!shouldBind) {
            releasePausedWindowBinding()
        } else if (!pausedWindowBound) {
            pausedWindowBound = bindService(
                Intent(this, LyricService::class.java),
                pausedWindowConnection,
                Context.BIND_AUTO_CREATE
            )
        }
    }

    private fun releasePausedWindowBinding() {
        if (!pausedWindowBound) return
        unbindService(pausedWindowConnection)
        pausedWindowBound = false
    }

    private fun getPrimaryController(): MediaController? {
        synchronized(activeControllers) {
            return MediaControllerSelection.selectPrimary(activeControllers, allowedPackages)
        }
    }

    private fun getSuggestionController(): MediaController? {
        synchronized(activeControllers) {
            return MediaControllerSelection.selectSuggestion(activeControllers, allowedPackages)
        }
    }

    private fun maybeNotifyNewPlayingApps() {
        val controllers = synchronized(activeControllers) { activeControllers.toList() }
        NewPlayingAppNotifier.maybeNotify(this, controllers, configuredPackages)
    }

    private fun updateMetadataForSuggestion(controller: MediaController) {
        val metadata = controller.metadata ?: return
        val pkg = controller.packageName
        
        val rawTitle = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
        val rawArtist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)

        LyricRepository.getInstance().updateSuggestionMetadata(
            title = rawTitle ?: "Unknown",
            artist = rawArtist ?: "Unknown",
            packageName = pkg,
            duration = duration
        )
    }

    private fun updateMetadataIfPrimary(controller: MediaController) {
        val primary = getPrimaryController() ?: return
        if (controller.sessionToken != primary.sessionToken) return

        val metadata = controller.metadata ?: return
        val playbackState = controller.playbackState
        val pkg = controller.packageName
        
        val rawTitle = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
        val rawArtist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val albumArtist = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
        val mediaId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty()
        val mediaUri = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_URI).orEmpty()
        val trackNumber = metadata.getLong(MediaMetadata.METADATA_KEY_TRACK_NUMBER).toInt()
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)

        // 2. CHECK WHITELIST - Strict blocking for Main UI
        if (!allowedPackages.contains(pkg)) {
            AppLogger.getInstance().log("Meta", "⛔ Ignored non-whitelisted: $pkg (Sent to suggestion only)")
            return 
        }

        // --- VALID WHITELISTED PROCESSING BELOW ---

        val artBitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) 
                        ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val metadataHash = java.util.Objects.hash(
            rawTitle,
            rawArtist,
            album,
            albumArtist,
            mediaId,
            mediaUri,
            trackNumber,
            pkg,
            duration
        )
        val repo = LyricRepository.getInstance()
        if (controller.sessionToken == lastMetadataSession && metadataHash == lastMetadataHash) {
            repo.liveMetadata.value?.takeIf { it.packageName == pkg }?.let { track ->
                publishAlbumArtIfChanged(track, artBitmap)
            }
            return
        }
        if (BuildConfig.DEBUG) {
            AppLogger.getInstance().log(
                TAG,
                "[NotifyTrace] updateMetadataIfPrimary pkg=$pkg rawTitle=$rawTitle rawArtist=$rawArtist duration=$duration hasArt=${artBitmap != null} metadataHash=$metadataHash lastMetadataHash=$lastMetadataHash state=${playbackState?.state}"
            )
        }
        lastMetadataSession = controller.sessionToken
        lastMetadataHash = metadataHash

        AppLogger.getInstance().log("Meta", "✅ Processing Whitelisted: $pkg - $rawTitle")

        var finalTitle = rawTitle
        var finalArtist = rawArtist
        var finalLyric: String? = null

        // Load parser rule for this package
        val rule = ParserRuleHelper.getRuleForPackage(this, pkg)
        val useNotificationLyrics = rule?.usesCarProtocol == true

        // Try restoring state if this is the first update for this package after a service restart
        var isDynamicLyricMode = packageLyricMode[pkg] ?: false
        tryRestoreParserState(pkg, rawArtist, duration)

        // Apply parsing rules if enabled
        if (rule != null && rule.enabled) {
            if (!useNotificationLyrics) {
                // Standard MediaSession player (usesCarProtocol = false):
                // Never treat song switches by the same artist (e.g. when duration is 0)
                // as dynamic notification lyric lines! Only sanitize redundant title-artist
                // concatenation when applicable.
                isDynamicLyricMode = false
                packageLyricMode.remove(pkg)
                packageRealTitle.remove(pkg)
                packageRealArtist.remove(pkg)

                val titleResolution = ParserRuleHelper.resolveTitleMetadata(rawTitle ?: "", rawArtist, rule)
                if (titleResolution.parsed) {
                    finalTitle = titleResolution.title
                    finalArtist = titleResolution.artist
                }

                packageLastTitle[pkg] = rawTitle
                packageLastArtist[pkg] = rawArtist
                packageLastDuration[pkg] = duration
            } else {

            // --- Anti-False-Positive Heuristics ---
            val isInstrumental = rawTitle?.contains("Instrument", ignoreCase = true) == true ||
                                 rawTitle?.contains("纯音乐") == true ||
                                 rawTitle?.contains("伴奏") == true
            // NOTE: We only compare against album, not display title.
            // On many devices (Xiaomi etc.), DISPLAY_TITLE == TITLE, making the check useless.
            val isLikelyRealTitle = album.isNotEmpty() && rawTitle == album
            val isFalsePositiveLyric = isInstrumental || isLikelyRealTitle

            // --- Read Previous State ---
            val prevTitle  = packageLastTitle[pkg]
            val prevArtist = packageLastArtist[pkg]
            val prevDuration = packageLastDuration[pkg] ?: 0L

            // New-song detection: duration change of >1000ms is a reliable indicator
            val durationDiffers = duration > 0 && prevDuration > 0 &&
                                  kotlin.math.abs(duration - prevDuration) > 1000L
            if (BuildConfig.DEBUG) {
                AppLogger.getInstance().log(
                    TAG,
                    "[NotifyTrace] parserInputs pkg=$pkg prevTitle=$prevTitle prevArtist=$prevArtist prevDuration=$prevDuration rawTitle=$rawTitle rawArtist=$rawArtist duration=$duration durationDiffers=$durationDiffers dynamicBefore=$isDynamicLyricMode"
                )
            }
            if (durationDiffers) {
                // Reset all cached state for this package
                isDynamicLyricMode = false
                packageRealTitle.remove(pkg)
                packageRealArtist.remove(pkg)
                AppLogger.getInstance().log("Parser", "🔄 New song detected for $pkg, resetting lyric state.")
            }
            
            // --- Core Dynamic Mode Detection ---
            // If title changes while artist stays the same → it's a live lyric feed!
            // This is the PRIMARY detection mechanism for most apps.
            if (!durationDiffers && rawTitle != prevTitle && 
                !rawTitle.isNullOrEmpty() && !prevTitle.isNullOrEmpty() &&
                rawArtist == prevArtist) {
                isDynamicLyricMode = true
                AppLogger.getInstance().log("Parser", "🔀 Title changed mid-song! Dynamic lyric mode ON. '$prevTitle' → '$rawTitle'")
            }

            // --- STRATEGY 1: Transition Detection (highest confidence) ---
            // Some apps enter lyric mode by changing BOTH Title and Artist simultaneously.
            // The new Artist field begins with the old Title: "RealTitle-Artist - Album".
            val isLyricTransition = !prevTitle.isNullOrEmpty() &&
                                    !prevArtist.isNullOrEmpty() &&
                                    rawTitle != prevTitle &&
                                    rawArtist != prevArtist &&
                                    !isFalsePositiveLyric &&
                                    (rawArtist?.startsWith(prevTitle) == true ||
                                     rawArtist?.startsWith("$prevTitle-") == true ||
                                     rawArtist?.contains("$prevTitle-") == true ||
                                     rawArtist?.contains("$prevTitle ") == true)

            if (isLyricTransition) {
                packageRealTitle[pkg]  = prevTitle
                packageRealArtist[pkg] = prevArtist
                isDynamicLyricMode = true
                AppLogger.getInstance().log("Parser", "🎯 Lyric transition detected for $pkg! RealTitle='$prevTitle'")
            }

            // --- STRATEGY 2: Sustained Dynamic Mode ---
            // If we have established dynamic mode before (but no transition this round),
            // use the cached real identity.
            if (isDynamicLyricMode && !isLyricTransition) {
                val cachedTitle  = packageRealTitle[pkg]
                val cachedArtist = packageRealArtist[pkg]
                if (!cachedTitle.isNullOrEmpty() && !isFalsePositiveLyric) {
                    // We have a cached identity from a previous transition or parse
                    finalTitle  = cachedTitle
                    finalArtist = cachedArtist ?: rawArtist
                    finalLyric  = rawTitle
                    AppLogger.getInstance().log("Parser", "🎵 Dynamic lyric (cached identity): '$rawTitle'")
                } else if (!isFalsePositiveLyric) {
                    // Dynamic mode confirmed (title keeps changing) but no cached identity yet.
                    // This happens with apps like 小米音乐 where rawArtist is always "songTitle-artist"
                    // from the start (no transition moment). Since we've PROVEN it's lyrics mode
                    // (title changed while artist stayed the same), parsing the artist is now SAFE.
                    val artistParse = ParserRuleHelper.parseWithRule(rawArtist ?: "", rule)
                    if (artistParse.third) {
                        val parsedTitle  = artistParse.first
                        val parsedArtist = artistParse.second
                        // Cache so we don't need to re-parse every line
                        packageRealTitle[pkg]  = parsedTitle
                        packageRealArtist[pkg] = parsedArtist
                        finalTitle  = parsedTitle
                        finalArtist = parsedArtist
                        finalLyric  = rawTitle
                        AppLogger.getInstance().log("Parser", "🎯 Dynamic mode: parsed & cached identity from artist field. Title='$parsedTitle' Lyric='$rawTitle'")
                    } else {
                        // Artist doesn't parse but title keeps changing → use rawTitle as lyric, keep rawArtist
                        finalLyric = rawTitle
                        AppLogger.getInstance().log("Parser", "🎵 Dynamic lyric (no parse, raw artist): '$rawTitle'")
                    }
                }
            } else if (isLyricTransition) {
                // Apply first lyric from this transition
                finalTitle  = prevTitle
                finalArtist = prevArtist
                finalLyric  = rawTitle
            } else {
                // --- STRATEGY 3: Parse-based detection (fallback for other formats) ---
                // Case A: Title contains "Artist - Title" / "Title - Artist" (e.g. bluetooth media)
                // Guard against overwriting a valid player artist with song subtitles such as
                // "夜に駆ける - From THE FIRST TAKE" (artist "YOASOBI").
                val titleResolution = ParserRuleHelper.resolveTitleMetadata(rawTitle ?: "", rawArtist, rule)
                if (titleResolution.parsed) {
                    finalTitle  = titleResolution.title
                    finalArtist = titleResolution.artist
                } else if (useNotificationLyrics) {
                    // Case B: Artist contains "Artist - Title" AND Title is lyrics (car/notification protocol only)
                    val artistParse = ParserRuleHelper.parseWithRule(rawArtist ?: "", rule)
                    if (artistParse.third) {
                        val suspectedTitle  = artistParse.first
                        val suspectedArtist = artistParse.second

                        val isRiskySeparator = rule.separatorPattern == "-" && rawArtist?.contains(" - ") != true
                        val isAnomalousParse = isRiskySeparator &&
                                               suspectedTitle.contains("/") &&
                                               !suspectedArtist.contains("/")
                        val signalAlbumMatch   = album.isNotEmpty() && suspectedTitle == album
                        val signalSafeSeparator = !isRiskySeparator
                        val isConfirmedLyric   = signalSafeSeparator || signalAlbumMatch

                        if (!isFalsePositiveLyric && !isAnomalousParse && isConfirmedLyric) {
                            finalTitle  = suspectedTitle
                            finalArtist = suspectedArtist
                            if (!rawTitle.isNullOrEmpty()) {
                                finalLyric = rawTitle
                                AppLogger.getInstance().log("Parser", "💡 Parse-based lyric: safe=$signalSafeSeparator album=$signalAlbumMatch")
                            }
                        } else if (isRiskySeparator) {
                            AppLogger.getInstance().log("Parser", "🚫 Risky separator, no signals. Title='$rawTitle'")
                        }
                    }
                }
            }

            // --- Save State ---
            packageLastTitle[pkg]    = rawTitle
            packageLastArtist[pkg]   = rawArtist
            packageLastDuration[pkg] = duration
            packageLyricMode[pkg]    = isDynamicLyricMode
            }
        }

        if (BuildConfig.DEBUG) {
            AppLogger.getInstance().log(
                TAG,
                "[NotifyTrace] metadataResolved pkg=$pkg finalTitle=$finalTitle finalArtist=$finalArtist finalLyric=$finalLyric dynamicAfter=$isDynamicLyricMode"
            )
        }

        val previousTrack = repo.liveMetadata.value
        val track = repo.updateMediaMetadata(
            title = finalTitle ?: "Unknown",
            artist = finalArtist ?: "Unknown",
            packageName = pkg,
            duration = duration,
            rawTitle = rawTitle ?: finalTitle ?: "Unknown",
            rawArtist = rawArtist ?: finalArtist ?: "Unknown",
            album = album,
            albumArtist = albumArtist,
            mediaId = mediaId,
            mediaUri = mediaUri,
            trackNumber = trackNumber,
            mediaSessionToken = controller.sessionToken,
        )

        // The parser also recovers the song identity for players that use the title field for lyrics.
        if (useNotificationLyrics) {
            finalLyric?.let { repo.updateLyric(it, getAppName(pkg), LyricRepository.API_PATH_NOTIFICATION) }
        } else {
            repo.clearNotificationLyrics(pkg)
        }

        // Some players auto-advance by publishing new metadata before sending a fresh
        // playback-state callback. Re-evaluate now so a delayed stop from the previous
        // track cannot dismiss the new focus notification.
        if (!LyricService.isAlive || previousTrack?.withoutRawMetadata() != track.withoutRawMetadata()) {
            checkServiceState()
            updateDiagnostics()
        }

        // --- Save state for persistence ---
        saveParserState(pkg, finalTitle, finalArtist, isDynamicLyricMode, duration)

        publishAlbumArtIfChanged(track, artBitmap)
    }

    private fun publishAlbumArtIfChanged(
        track: LyricRepository.MediaInfo,
        artBitmap: Bitmap?
    ) {
        val repo = LyricRepository.getInstance()
        val previous = repo.liveTrackAlbumArt.value
        val published = previous?.bitmap?.takeIf { previous.trackKey == track.albumArtKey }
        if (published != null && !published.isRecycled && artBitmap != null && !artBitmap.isRecycled &&
            artBitmap.config != Bitmap.Config.HARDWARE && published.config == artBitmap.config &&
            published.width == artBitmap.width && published.height == artBitmap.height &&
            published.sameAs(artBitmap)
        ) return

        val scaledArt = scaleDownBitmap(artBitmap)
        if (previous?.trackKey == track.albumArtKey) {
            if (scaledArt == null || published === scaledArt) return
            // A MediaSession IPC can return a fresh bitmap object for unchanged artwork.
            if (published != null && !published.isRecycled && published.sameAs(scaledArt)) {
                scaledArt.recycle()
                return
            }
        }
        repo.updateAlbumArt(track, scaledArt)
        if (BuildConfig.DEBUG) {
            AppLogger.getInstance().d(TAG, "[NotifyTrace] albumArtPublished pkg=${track.packageName} hasArt=${scaledArt != null}")
        }
    }

    private fun saveParserState(pkg: String, title: String?, artist: String?, lyricMode: Boolean, duration: Long) {
        val newState = PersistedParserState(title, artist, lyricMode, duration)
        if (persistedParserStates[pkg] == newState) {
            return
        }
        persistedParserStates[pkg] = newState

        val statePrefs = getSharedPreferences(PREFS_PARSER_STATE, MODE_PRIVATE)
        val historyJson = statePrefs.getString(PREF_STATE_HISTORY, "[]") ?: "[]"
        val history = JSONArray(historyJson)
        
        // Build new entry
        val entry = JSONObject().apply {
            put("pkg", pkg)
            put("title", title)
            put("artist", artist)
            put("mode", lyricMode)
            put("duration", duration)
            put("ts", System.currentTimeMillis())
        }

        // Update history (remove existing for same pkg)
        val newHistory = JSONArray()
        newHistory.put(entry)
        for (i in 0 until history.length()) {
            val old = history.getJSONObject(i)
            if (old.getString("pkg") != pkg) {
                newHistory.put(old)
            }
        }

        // Prune to last 5
        val finalHistory = JSONArray()
        for (i in 0 until minOf(newHistory.length(), 5)) {
            finalHistory.put(newHistory.get(i))
        }

        statePrefs.edit { putString(PREF_STATE_HISTORY, finalHistory.toString()) }
    }

    private fun tryRestoreParserState(pkg: String, currentArtist: String?, currentDuration: Long): Boolean {
        if (packageLastTitle.containsKey(pkg)) return false // Already have in-memory state

        val statePrefs = getSharedPreferences(PREFS_PARSER_STATE, MODE_PRIVATE)
        val historyJson = statePrefs.getString(PREF_STATE_HISTORY, "[]") ?: "[]"
        val history = JSONArray(historyJson)

        for (i in 0 until history.length()) {
            val entry = history.getJSONObject(i)
            if (entry.getString("pkg") == pkg) {
                val savedDuration = entry.getLong("duration")
                val savedArtist = entry.opt("artist") as? String
                
                // Validate: Duration must match (±1s) and artist must match
                if (kotlin.math.abs(savedDuration - currentDuration) < 1000L && savedArtist == currentArtist) {
                    packageRealTitle[pkg] = entry.opt("title") as? String
                    packageRealArtist[pkg] = savedArtist
                    packageLyricMode[pkg] = entry.getBoolean("mode")
                    packageLastDuration[pkg] = savedDuration
                    packageLastArtist[pkg] = savedArtist
                    persistedParserStates[pkg] = PersistedParserState(
                        title = entry.opt("title") as? String,
                        artist = savedArtist,
                        lyricMode = entry.getBoolean("mode"),
                        duration = savedDuration
                    )
                    AppLogger.getInstance().log(TAG, "♻️ Restored parser state for $pkg: ${entry.optString("title")}")
                    return true
                }
                break
            }
        }
        return false
    }

    private fun getAppName(packageName: String?): String {
        if (packageName == null) return "Music"
        return try {
            val pm = packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName // Fallback to package name if not found
        }
    }

    /**
     * Keep album art small and detached from MediaSession-owned bitmaps.
     * Even already-small source images are copied so the app does not retain
     * mutable framework/player bitmap instances longer than needed.
     */
    private fun scaleDownBitmap(src: Bitmap?): Bitmap? {
        if (src == null) return null
        if (src.isRecycled) return null
        val w = src.width
        val h = src.height
        val config = src.config?.takeUnless { it == Bitmap.Config.HARDWARE } ?: Bitmap.Config.ARGB_8888
        if (w <= MAX_ALBUM_ART_SIZE && h <= MAX_ALBUM_ART_SIZE) {
            return src.copy(config, false)
        }
        val scale = MAX_ALBUM_ART_SIZE.toFloat() / maxOf(w, h)
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        val scaled = src.scale(newW, newH)
        if (scaled.config != Bitmap.Config.HARDWARE) return scaled
        return scaled.copy(config, false).also { scaled.recycle() }
    }

    companion object {
        private data class PersistedParserState(
            val title: String?,
            val artist: String?,
            val lyricMode: Boolean,
            val duration: Long
        )

        private const val TAG = "MediaMonitorService"
        private const val PREF_PARSER_RULES = AppPreferences.Keys.PARSER_RULES_JSON
        
        private const val PREFS_PARSER_STATE = "MediaParserState"
        private const val PREF_STATE_HISTORY = "state_history"
        private const val HEALTH_CHECK_INTERVAL_MS = 30_000L
        private const val REBIND_RETRY_INTERVAL_MS = 5_000L
        /** Max dimension for stored album art; notification renderers downscale further. */
        private const val MAX_ALBUM_ART_SIZE = 320
        private const val PLAYBACK_METADATA_POLL_MS = 250L
        
        // --- Dynamic Lyric State Tracking Maps ---
        private val packageLyricMode    = HashMap<String, Boolean>()
        private val packageLastArtist   = HashMap<String, String?>()
        private val packageLastDuration = HashMap<String, Long>()
        private val packageLastTitle    = HashMap<String, String?>()
        // Cached confirmed real song identity (set at lyric-mode transition)
        private val packageRealTitle    = HashMap<String, String?>()
        private val packageRealArtist   = HashMap<String, String?>()
        private val persistedParserStates = HashMap<String, PersistedParserState>()

        // Singleton instance — set in onCreate, cleared in onDestroy
        @Volatile private var instance: MediaMonitorService? = null

        internal fun currentLyricsPlayer(): MediaController? {
            val monitor = instance ?: return null
            return monitor.getPrimaryController()?.takeIf { it.packageName in monitor.allowedPackages }
        }

        // 初始阶段属于“连接中”，不能把尚未完成首次绑定误报为“已断开”。
        private val _connectionStateFlow = kotlinx.coroutines.flow.MutableStateFlow(ConnectionState.CONNECTING)
        val connectionStateFlow: kotlinx.coroutines.flow.StateFlow<ConnectionState> get() = _connectionStateFlow

        private fun updateConnectionState(state: ConnectionState) {
            _connectionStateFlow.value = state
        }

        // 兼容老调用方：读写代理到 StateFlow，保持单一状态源
        var isConnected: Boolean
            get() = _connectionStateFlow.value == ConnectionState.CONNECTED
            set(value) {
                updateConnectionState(
                    if (value) ConnectionState.CONNECTED else ConnectionState.DISCONNECTED
                )
            }

        @Volatile private var lastForegroundUptimeMs: Long = 0L

        fun markForeground() {
            lastForegroundUptimeMs = SystemClock.uptimeMillis()
        }

        /**
         * Triggers an immediate re-scan of active media sessions.
         * Used by UI to ensure recommendations are current.
         */
        fun triggerRecheck() {
            instance?.let {
                it.loadWhitelist()
                it.recheckSessions()
            } ?: AppLogger.getInstance().d(TAG, "triggerRecheck: no running instance")
        }
        
        fun requestRebind(context: Context) {
            val componentName = ComponentName(context, MediaMonitorService::class.java)
            AppLogger.getInstance().d(TAG, "Requesting rebind for $componentName")
            if (!isConnected) {
                updateConnectionState(ConnectionState.CONNECTING)
            }
            try {
                requestRebind(componentName)
            } catch (e: Exception) {
                AppLogger.getInstance().e(TAG, "Failed to request rebind: ${e.message}")
            }
        }

        fun forceRebind(context: Context) {
             val pm = context.packageManager
             val componentName = ComponentName(context, MediaMonitorService::class.java)
             AppLogger.getInstance().log(TAG, "☢️ Executing FORCE REBIND (Component Toggle) for $componentName")
             if (!isConnected) {
                 updateConnectionState(ConnectionState.CONNECTING)
             }
             
             try {
                 // Disable
                 pm.setComponentEnabledSetting(
                     componentName,
                     PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                     PackageManager.DONT_KILL_APP
                 )
                 
                 // Enable
                 pm.setComponentEnabledSetting(
                     componentName,
                     PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                     PackageManager.DONT_KILL_APP
                 )
                 
                 AppLogger.getInstance().log(TAG, "☢️ Force Rebind Toggle Complete")
             } catch (e: Exception) {
                 AppLogger.getInstance().e(TAG, "Failed to force rebind: ${e.message}")
             }
        }
    }
}
