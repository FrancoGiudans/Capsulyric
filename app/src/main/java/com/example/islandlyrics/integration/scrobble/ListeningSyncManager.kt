package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.integration.lastfm.LastFmCredentials
import com.example.islandlyrics.integration.lastfm.LastFmScrobbleManager
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal class ListeningSyncManager private constructor(private val context: Context) {
    private val prefs = AppPreferences.of(context)
    private val lastFm = LastFmScrobbleManager(context)
    private val listenBrainzStore = ListenBrainzSecureStore(context)
    private val listenBrainz = ListenBrainzApiClient(networkAllowed = ::networkAllowed)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Paused players can temporarily disappear from getActiveSessions.
    private val sessions = LinkedHashMap<MediaSession.Token, ActivePlay>(4, 0.75f, true)
    private val submissions = mutableMapOf<Job, ListeningDestination>()
    private var selected: ActivePlay? = null

    // Called by the real MediaSession poll, on the progress thread.
    fun observe(
        info: LyricRepository.MediaInfo?,
        controller: MediaController?,
    ) {
        val rule = info?.let { ParserRuleHelper.getRuleForPackage(context, it.packageName) }
        synchronized(this) {
            val token = controller?.sessionToken
            val state = controller?.playbackState
            if (token != null && state?.state == PlaybackState.STATE_STOPPED) sessions.remove(token)
            val sample = if (info != null && controller != null && state != null) {
                readListeningSample(info, controller, state)
            } else null
            if (token == null || sample == null) {
                interrupt()
                return
            }

            val previous = sessions[token]
            val active = if (previous == null || !previous.play.matches(sample) ||
                previous.play.isNaturalRepeat(sample)
            ) {
                newPlay(sample, rule).also {
                    sessions[token] = it
                    if (sessions.size > 8) sessions.remove(sessions.keys.first())
                }
            } else previous
            if (selected !== active) selected?.play?.interrupt()
            selected = active
            if (!networkAllowed()) {
                active.play.interrupt()
                return
            }

            active.play.advance(sample)
            if (!isSelected(rule, ListeningDestination.LAST_FM)) active.lastFm = null
            if (!isSelected(rule, ListeningDestination.LISTENBRAINZ)) active.listenBrainz = null
            active.lastFm?.let { credentials ->
                submitLastFm(active, credentials)
            }
            active.listenBrainz?.let { account ->
                submitListenBrainz(active, account)
            }
        }
    }

    fun shouldSample(): Boolean = networkAllowed() &&
        (AppPreferences.isLastFmEnabled(prefs) || AppPreferences.isListenBrainzEnabled(prefs))

    @Synchronized
    fun interrupt() {
        selected?.play?.interrupt()
        selected = null
    }

    @Synchronized
    fun changeAccount(destination: ListeningDestination, change: () -> Unit) {
        submissions.filterValues { it == destination }.keys.forEach { it.cancel() }
        sessions.values.forEach { active ->
            when (destination) {
                ListeningDestination.LAST_FM -> active.lastFm = null
                ListeningDestination.LISTENBRAINZ -> active.listenBrainz = null
            }
        }
        change()
    }

    private fun launchSubmission(destination: ListeningDestination, submit: suspend () -> Unit) {
        val job = scope.launch(start = CoroutineStart.LAZY) { submit() }
        submissions[job] = destination
        job.invokeOnCompletion { synchronized(this) { submissions.remove(job) } }
        job.start()
    }

    private fun newPlay(sample: ListeningSample, rule: ParserRule?): ActivePlay {
        val active = ActivePlay(ListeningPlay(sample, System.currentTimeMillis() / 1_000))
        if (networkAllowed()) {
            if (isSelected(rule, ListeningDestination.LAST_FM)) active.lastFm = lastFm.connectedAccount()
            if (isSelected(rule, ListeningDestination.LISTENBRAINZ)) {
                active.listenBrainz = listenBrainzStore.getAccount()?.takeIf { it.userName != null }
            }
        }
        return active
    }

    private fun submitLastFm(
        active: ActivePlay,
        credentials: LastFmCredentials,
    ) {
        val destination = ListeningDestination.LAST_FM
        val update = active.play.reserveUpdate(destination) ?: return
        val sample = active.play.sample
        launchSubmission(destination) {
            if (!canSend(active, destination, update) || !lastFm.isSameAccount(credentials)) return@launchSubmission
            lastFm.submit(credentials, sample, update, active.play.startedAt)
        }
    }

    private fun submitListenBrainz(
        active: ActivePlay,
        account: ListenBrainzSecureStore.Account,
    ) {
        val destination = ListeningDestination.LISTENBRAINZ
        val update = active.play.reserveUpdate(destination) ?: return
        val sample = active.play.sample
        launchSubmission(destination) {
            listenBrainz.submit(
                token = account.token,
                title = sample.title,
                artist = sample.artist,
                album = sample.album,
                durationMs = sample.durationMs,
                listenedAt = active.play.startedAt.takeIf { update == ListeningUpdate.LISTEN },
                canSend = {
                    canSend(active, destination, update) && listenBrainzStore.getAccount() == account
                },
            ).onSuccess {
                if (update == ListeningUpdate.LISTEN && listenBrainzStore.getAccount() == account) {
                    ListeningSyncReadRepository.of(context).listenSubmitted(account)
                }
            }.onFailure {
                AppLogger.getInstance().e("ListenBrainz", "ListenBrainz submission skipped or failed")
            }
        }
    }

    private fun canSend(active: ActivePlay, destination: ListeningDestination, update: ListeningUpdate): Boolean {
        val rule = ParserRuleHelper.getRuleForPackage(context, active.play.packageName)
        if (!networkAllowed() || !isSelected(rule, destination)) return false
        return synchronized(this) {
            if (update == ListeningUpdate.NOW_PLAYING && selected !== active) return false
            when (destination) {
                ListeningDestination.LAST_FM -> active.lastFm != null
                ListeningDestination.LISTENBRAINZ -> active.listenBrainz != null
            }
        }
    }

    private fun networkAllowed(): Boolean =
        AppPreferences.isListeningSyncEnabled(prefs) &&
            prefs.getBoolean("service_enabled", true) &&
            !OfflineModeManager.isEnabled(context)

    private fun isSelected(rule: ParserRule?, destination: ListeningDestination): Boolean {
        if (rule == null) return false
        return when (destination) {
            ListeningDestination.LAST_FM -> AppPreferences.isLastFmEnabled(prefs) && rule.useLastFmScrobble
            ListeningDestination.LISTENBRAINZ -> AppPreferences.isListenBrainzEnabled(prefs) && rule.useListenBrainzScrobble
        }
    }

    private class ActivePlay(val play: ListeningPlay) {
        var lastFm: LastFmCredentials? = null
        var listenBrainz: ListenBrainzSecureStore.Account? = null
    }

    companion object {
        @Volatile private var instance: ListeningSyncManager? = null

        fun of(context: Context): ListeningSyncManager = instance ?: synchronized(this) {
            instance ?: ListeningSyncManager(context.applicationContext).also { instance = it }
        }
    }
}

internal fun readListeningSample(
    info: LyricRepository.MediaInfo,
    controller: MediaController,
    state: PlaybackState,
): ListeningSample? {
    if (info.mediaSessionToken != controller.sessionToken || info.packageName != controller.packageName ||
        state.state != PlaybackState.STATE_PLAYING || state.position < 0 ||
        !state.playbackSpeed.isFinite() || state.playbackSpeed <= 0f
    ) return null
    if (!isTrackText(info.title) || !isTrackText(info.artist)) return null

    val metadata = controller.metadata ?: return null
    val mediaId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty()
    val mediaUri = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_URI).orEmpty()
    val rawTitle = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)
    val rawArtist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
    val durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
    val hasMediaKey = mediaId.isNotBlank() || mediaUri.isNotBlank()
    if (mediaId != info.mediaId || mediaUri != info.mediaUri ||
        (!rawTitle.isNullOrBlank() && rawTitle != info.rawTitle) ||
        (!rawArtist.isNullOrBlank() && rawArtist != info.rawArtist) ||
        (!hasMediaKey && rawTitle.isNullOrBlank()) ||
        (durationMs > 0 && info.duration > 0 && durationMs != info.duration)
    ) return null

    val now = SystemClock.elapsedRealtime()
    if (state.lastPositionUpdateTime !in 1..now) return null
    // Recheck after reading metadata. A player can update the two values independently.
    val latest = controller.playbackState ?: return null
    if (latest.state != state.state || latest.activeQueueItemId != state.activeQueueItemId ||
        latest.playbackSpeed != state.playbackSpeed || latest.position < 0
    ) return null
    val sinceStateUpdate = latest.lastPositionUpdateTime - state.lastPositionUpdateTime
    val stateAdvance = (sinceStateUpdate * state.playbackSpeed).toLong()
    if (sinceStateUpdate < 0 || abs(latest.position - state.position - stateAdvance) > 250L) return null

    return ListeningSample(
        packageName = info.packageName,
        title = info.title,
        artist = info.artist,
        album = info.album.takeIf(String::isNotBlank),
        mediaId = mediaId,
        mediaUri = mediaUri,
        queueItemId = state.activeQueueItemId,
        positionMs = state.position,
        durationMs = durationMs,
        speed = state.playbackSpeed,
        sampledAtMs = now,
    )
}

private fun isTrackText(value: String): Boolean = value.isNotBlank() && !value.equals("Unknown", ignoreCase = true)

internal data class ListeningSample(
    val packageName: String,
    val title: String,
    val artist: String,
    val album: String?,
    val mediaId: String,
    val mediaUri: String,
    val queueItemId: Long,
    val positionMs: Long,
    val durationMs: Long,
    val speed: Float,
    val sampledAtMs: Long,
)

internal enum class ListeningDestination(val minimumDurationMs: Long) {
    LAST_FM(30_000), LISTENBRAINZ(1)
}

internal enum class ListeningUpdate { NOW_PLAYING, LISTEN }

internal class ListeningPlay(initialSample: ListeningSample, val startedAt: Long) {
    val packageName = initialSample.packageName
    var sample = initialSample
        private set
    var listenedMs = 0L
        private set
    private var previous: ListeningSample? = null
    private val nowPlaying = mutableSetOf<ListeningDestination>()
    private val listens = mutableSetOf<ListeningDestination>()

    fun matches(next: ListeningSample): Boolean =
        packageName == next.packageName && sample.title == next.title && sample.artist == next.artist &&
            sample.mediaId == next.mediaId && sample.mediaUri == next.mediaUri &&
            (sample.queueItemId == -1L || next.queueItemId == -1L || sample.queueItemId == next.queueItemId)

    fun interrupt() {
        previous = null
    }

    fun advance(next: ListeningSample) {
        val before = previous
        if (before != null) {
            val interval = next.sampledAtMs - before.sampledAtMs
            val played = next.positionMs - before.positionMs
            if (isContinuous(before, next, played)) {
                listenedMs += minOf(interval, (played / before.speed).toLong())
            }
        }
        previous = next
        sample = next
    }

    fun isNaturalRepeat(next: ListeningSample): Boolean {
        val before = previous ?: return false
        val duration = before.durationMs
        if (duration <= 0 || before.positionMs > duration || before.positionMs <= next.positionMs ||
            duration != next.durationMs
        ) return false
        val wrappedAdvance = duration - before.positionMs + next.positionMs
        return isContinuous(before, next, wrappedAdvance)
    }

    fun reserveUpdate(destination: ListeningDestination): ListeningUpdate? {
        if (nowPlaying.add(destination)) return ListeningUpdate.NOW_PLAYING
        val duration = sample.durationMs
        if (duration < destination.minimumDurationMs || listenedMs < minOf(duration / 2, 240_000L)) return null
        return ListeningUpdate.LISTEN.takeIf { listens.add(destination) }
    }

    private fun isContinuous(before: ListeningSample, next: ListeningSample, played: Long): Boolean {
        val interval = next.sampledAtMs - before.sampledAtMs
        if (interval !in 1..2_500 || played <= 0 || before.speed != next.speed) return false
        val expected = interval * before.speed
        return abs(played - expected) <= 250f
    }
}
