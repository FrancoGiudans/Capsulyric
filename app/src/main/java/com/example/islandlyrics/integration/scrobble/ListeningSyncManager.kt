package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.graphics.Bitmap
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
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzUploads
import com.example.islandlyrics.integration.listenbrainz.PendingListenBrainzListen
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.cache.TrackIdentityCacheStore
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import java.security.MessageDigest
import java.text.Normalizer
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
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
    private val listenBrainzUploads = ListenBrainzUploads.of(context)
    private val local = LocalListeningHistoryRepository.of(context)
    private val covers = ListeningCoverStore.of(context)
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
            var coverMetadata: MediaMetadata? = null
            val sample = if (info != null && controller != null && state != null) {
                readListeningSample(info, controller, state) { coverMetadata = it }
            } else null
            if (token == null || sample == null) {
                interrupt()
                return
            }

            val previous = sessions[token]
            val active = if (previous == null || !previous.play.matches(sample) ||
                previous.play.isNaturalRepeat(sample)
            ) {
                ActivePlay(ListeningPlay(sample)).also {
                    sessions[token] = it
                    if (sessions.size > 8) sessions.remove(sessions.keys.first())
                }
            } else previous
            if (selected !== active) selected?.play?.interrupt()
            selected = active
            val cloud = shouldSampleCloud()
            val localAllowed = local.canRecord(rule)
            val localPolicy = local.policyVersion
            if (active.localPolicy != localPolicy) {
                active.localPolicy = localPolicy
                active.play.resetLocalListening()
                active.localStartedAt = null
            }
            val wallTimeMs = System.currentTimeMillis()
            if (localAllowed && active.localStartedAt == null) {
                active.localStartedAt = wallTimeMs to sample.sampledAtMs
            } else if (!localAllowed) {
                active.localStartedAt = null
            }
            if (cloud && active.cloudStartedAt == null) bindCloud(active, rule, wallTimeMs / 1_000)
            active.play.advance(sample, cloud, localAllowed)
            local.publishPlaying(
                if (localAllowed) sample.toTrack().copy(
                    durationMs = sample.durationMs.takeIf { it > 0L },
                    playerPackage = sample.packageName,
                ) else null
            )

            val artwork by lazy(LazyThreadSafetyMode.NONE) { captureCover(sample, coverMetadata) }
            if (localAllowed && active.play.reserveLocalListen()) {
                submitLocal(active, sample, artwork, localPolicy)
            }
            if (!cloud) return
            if (!isSelected(rule, ListeningDestination.LAST_FM)) active.lastFm = null
            if (!isSelected(rule, ListeningDestination.LISTENBRAINZ)) active.listenBrainz = null
            active.lastFm?.let { credentials ->
                submitLastFm(active, credentials)
            }
            active.listenBrainz?.let { account ->
                submitListenBrainz(active, account) { artwork }
            }
        }
    }

    fun shouldSample(): Boolean = local.enabled && local.playbackAvailable || shouldSampleCloud()

    private fun shouldSampleCloud(): Boolean = networkAllowed() &&
        (AppPreferences.isLastFmEnabled(prefs) || AppPreferences.isListenBrainzEnabled(prefs))

    @Synchronized
    fun interrupt() {
        selected?.play?.interrupt()
        selected = null
        local.publishPlaying(null)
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
        if (destination == ListeningDestination.LISTENBRAINZ) listenBrainzUploads.schedule(replace = true)
    }

    private fun launchSubmission(destination: ListeningDestination, submit: suspend () -> Unit) {
        val job = scope.launch(start = CoroutineStart.LAZY) { submit() }
        submissions[job] = destination
        job.invokeOnCompletion { synchronized(this) { submissions.remove(job) } }
        job.start()
    }

    private fun bindCloud(active: ActivePlay, rule: ParserRule?, startedAt: Long) {
        active.cloudStartedAt = startedAt
        if (isSelected(rule, ListeningDestination.LAST_FM)) active.lastFm = lastFm.connectedAccount()
        if (isSelected(rule, ListeningDestination.LISTENBRAINZ)) {
            active.listenBrainz = listenBrainzStore.getAccount()?.takeIf { it.userName != null }
        }
    }

    private fun submitLocal(active: ActivePlay, sample: ListeningSample, artwork: CoverCandidate?, policy: Long) {
        val (wallTimeMs, elapsedTimeMs) = requireNotNull(active.localStartedAt)
        val generation = local.captureGeneration
        val listenedMs = active.play.localListenedMs
        scope.launch {
            val (isrc, providerRef) = runCatching { peekPassiveIdentity(sample) }.getOrDefault(null to null)
            val event = sample.localEvent(wallTimeMs, elapsedTimeMs, listenedMs, isrc, providerRef) ?: return@launch
            val added = runCatching { local.append(event, generation, policy) }.getOrElse {
                AppLogger.getInstance().e("LocalListening", "Could not save a local listen")
                return@launch
            }
            if (added && artwork != null) saveCover(artwork) {
                generation == local.captureGeneration && policy == local.policyVersion && local.enabled
            }
        }
    }

    /** Strictly read-only passive lookup from existing local lyric/alias caches (zero network). */
    private fun peekPassiveIdentity(sample: ListeningSample): Pair<String?, String?> {
        val aliases = TrackIdentityCacheStore(context).getAliases(
            packageName = sample.packageName,
            title = sample.title,
            artist = sample.artist,
            album = sample.album.orEmpty(),
            durationMs = sample.durationMs,
            mediaId = sample.mediaId,
            mediaUri = sample.mediaUri,
        )
        val aliasIsrc = aliases.firstOrNull {
            LocalListeningCanonicalizer.isSafePassiveSignal(
                sample.title, sample.album, sample.durationMs, it.title, it.album, it.durationMs
            )
        }?.isrc?.let(LocalListeningCanonicalizer::normalizeIsrc)
        val cached = OnlineLyricCacheStore(context).peekTrackIdentity(
            packageName = sample.packageName,
            title = sample.title,
            artist = sample.artist,
            durationMs = sample.durationMs,
        )?.takeIf {
            LocalListeningCanonicalizer.isSafePassiveSignal(
                sample.title, sample.album, sample.durationMs,
                it.matchedTitle, it.matchedAlbum, it.matchedDurationMs,
            )
        }
        val isrc = aliasIsrc ?: LocalListeningCanonicalizer.normalizeIsrc(cached?.isrc)
        val providerRef = LocalListeningCanonicalizer.normalizeProviderRef(cached?.providerId, cached?.providerTrackId)
        return isrc to providerRef
    }

    private fun captureCover(sample: ListeningSample, metadata: MediaMetadata?): CoverCandidate? {
        val bitmap = runCatching {
            metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        }.getOrNull()
        return bitmap?.takeUnless(Bitmap::isRecycled)?.let { CoverCandidate(sample.toTrack(), it, covers.generation) }
    }

    private fun saveCover(artwork: CoverCandidate, allowed: () -> Boolean) {
        scope.launch {
            val key = listeningCoverKey(artwork.track) ?: return@launch
            covers.save(key, artwork.bitmap, artwork.generation, allowed)
        }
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
            lastFm.submit(credentials, sample, update, requireNotNull(active.cloudStartedAt))
        }
    }

    private fun submitListenBrainz(
        active: ActivePlay,
        account: ListenBrainzSecureStore.Account,
        artwork: () -> CoverCandidate?,
    ) {
        val destination = ListeningDestination.LISTENBRAINZ
        val update = active.play.reserveUpdate(destination) ?: return
        val sample = active.play.sample
        if (update == ListeningUpdate.NOW_PLAYING) {
            if (!listenBrainzUploads.hasValidatedNetwork()) return
            launchSubmission(destination) {
                listenBrainz.submit(account.token, sample.title, sample.artist, sample.album, sample.durationMs, null) {
                    canSend(active, destination, update) && listenBrainzStore.getAccount() == account
                }.onFailure {
                    AppLogger.getInstance().e("ListenBrainz", "Could not report now playing")
                }
            }
            return
        }

        val entry = PendingListenBrainzListen(requireNotNull(active.cloudStartedAt), sample.toTrack(),
            sample.durationMs, sample.packageName)
        val repository = ListeningSyncReadRepository.of(context)
        val coverGeneration = repository.cloudCoverGeneration
        val cover = artwork()
        scope.launch {
            try {
                listenBrainzUploads.enqueue(account, entry) {
                    if (cover != null) saveCover(cover) {
                        repository.cloudCoverGeneration == coverGeneration && listenBrainzStore.getAccount() == account
                    }
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                AppLogger.getInstance().e("ListenBrainz", "Could not process the queued listen")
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
        var cloudStartedAt: Long? = null
        var localStartedAt: Pair<Long, Long>? = null
        var localPolicy: Long = -1
    }

    private data class CoverCandidate(val track: ListeningTrack, val bitmap: Bitmap, val generation: Long)

    companion object {
        @Volatile private var instance: ListeningSyncManager? = null

        fun of(context: Context): ListeningSyncManager {
            val app = context.applicationContext
            return instance?.takeIf { it.context === app } ?: synchronized(this) {
                instance?.takeIf { it.context === app } ?: ListeningSyncManager(app).also { instance = it }
            }
        }
    }
}

internal fun readListeningSample(
    info: LyricRepository.MediaInfo,
    controller: MediaController,
    state: PlaybackState,
    coverMetadata: (MediaMetadata) -> Unit = {},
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
    // Reject before selecting a play so ads interrupt the clock without replacing the song.
    @Suppress("DEPRECATION") // The platform MediaMetadata class doesn't expose this AndroidX key.
    val adFlag = metadata.getLong(android.support.v4.media.MediaMetadataCompat.METADATA_KEY_ADVERTISEMENT)
    if (isListeningAdvertisement(info.artist, rawArtist, adFlag)) return null

    val durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
    val hasMediaKey = mediaId.isNotBlank() || mediaUri.isNotBlank()
    if (mediaId != info.mediaId || mediaUri != info.mediaUri ||
        (!rawTitle.isNullOrBlank() && rawTitle != info.rawTitle) ||
        (!rawArtist.isNullOrBlank() && rawArtist != info.rawArtist) ||
        (!hasMediaKey && rawTitle.isNullOrBlank()) ||
        (durationMs > 0 && info.duration > 0 && durationMs != info.duration)
    ) return null

    // Recheck after reading metadata. A player can update the two values independently.
    val latest = controller.playbackState ?: return null
    if (latest.state != state.state || latest.activeQueueItemId != state.activeQueueItemId ||
        latest.playbackSpeed != state.playbackSpeed || latest.position < 0
    ) return null
    val sinceStateUpdate = latest.lastPositionUpdateTime - state.lastPositionUpdateTime
    val stateAdvance = (sinceStateUpdate * state.playbackSpeed).toLong()
    if (sinceStateUpdate < 0 || abs(latest.position - state.position - stateAdvance) > 250L) return null

    val now = SystemClock.elapsedRealtime()
    val effectivePositionMs = extrapolatePlaybackPositionMs(
        positionMs = latest.position,
        lastPositionUpdateTimeMs = latest.lastPositionUpdateTime,
        playbackSpeed = latest.playbackSpeed,
        nowMs = now,
        durationMs = durationMs,
    ) ?: return null

    // Only hand out the already checked snapshot, including its album identity.
    if (metadata.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty() == info.album) coverMetadata(metadata)
    return ListeningSample(
        packageName = info.packageName,
        title = info.title,
        artist = info.artist,
        album = info.album.takeIf(String::isNotBlank),
        mediaId = mediaId,
        mediaUri = mediaUri,
        queueItemId = state.activeQueueItemId,
        positionMs = effectivePositionMs,
        durationMs = durationMs,
        speed = latest.playbackSpeed,
        sampledAtMs = now,
    )
}

internal fun extrapolatePlaybackPositionMs(
    positionMs: Long,
    lastPositionUpdateTimeMs: Long,
    playbackSpeed: Float,
    nowMs: Long,
    durationMs: Long,
): Long? {
    if (positionMs < 0L || lastPositionUpdateTimeMs !in 1..nowMs ||
        !playbackSpeed.isFinite() || playbackSpeed <= 0f
    ) return null
    val elapsed = nowMs - lastPositionUpdateTimeMs
    val extrapolated = positionMs + (elapsed * playbackSpeed).toLong()
    if (extrapolated < 0L) return null
    if (durationMs > 0L) {
        if (extrapolated > durationMs + 5_000L) return null
        return extrapolated.coerceAtMost(durationMs)
    }
    return extrapolated
}

private fun isTrackText(value: String): Boolean = value.isNotBlank() && !value.equals("Unknown", ignoreCase = true)

// Match only a complete ad counter in the artist field. Titles can contain lyrics or brand names.
private const val AD_COUNTER_SEPARATOR = """(?:\s*[•·‧・:–—-]\s*|\s+)"""
private val chineseAdCounter = Regex(
    """[广廣]告${AD_COUNTER_SEPARATOR}第\s*([0-9]{1,3})\s*[个個]\s*[,、]\s*共\s*([0-9]{1,3})\s*[个個]"""
)
private val englishAdCounter = Regex(
    """Ad(?:vertisement)?${AD_COUNTER_SEPARATOR}([0-9]{1,3})\s+of\s+([0-9]{1,3})""", RegexOption.IGNORE_CASE
)
private val japaneseAdCounter = Regex("""広告${AD_COUNTER_SEPARATOR}([0-9]{1,3})\s*/\s*([0-9]{1,3})""")

private fun isAdCounter(artist: String): Boolean {
    if (artist.none(Char::isDigit)) return false
    val text = Normalizer.normalize(artist, Normalizer.Form.NFKC).trim()
    val counter = chineseAdCounter.matchEntire(text) ?: englishAdCounter.matchEntire(text)
        ?: japaneseAdCounter.matchEntire(text) ?: return false
    val (index, total) = counter.destructured
    return index.toInt() in 1..total.toInt()
}

internal fun isListeningAdvertisement(artist: String, rawArtist: String? = null, adFlag: Long = 0L): Boolean =
    adFlag != 0L || isAdCounter(artist) || (rawArtist != null && rawArtist != artist && isAdCounter(rawArtist))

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
) {
    fun toTrack() = ListeningTrack(title, artist, album)

    fun localEvent(
        wallTimeMs: Long,
        elapsedTimeMs: Long,
        listenedMs: Long,
        isrc: String? = null,
        providerTrackRef: String? = null,
    ): LocalListeningEvent? {
        val at = wallTimeMs / 1_000
        if (at !in 0..MAX_LISTENING_EPOCH_SECONDS || durationMs < LOCAL_MIN_DURATION_MS ||
            packageName.toByteArray().size > 255 ||
            listOf(title, artist, album.orEmpty()).any { it.toByteArray().size > MAX_LISTENING_TEXT_BYTES }
        ) return null
        val identity = listOf(wallTimeMs.toString(), elapsedTimeMs.toString(), packageName,
            title.normalized(), artist.normalized(), album.orEmpty().normalized())
            .joinToString("") { "${it.length}:$it" }
        val event = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8)).copyOf(16)
        return LocalListeningEvent(at, event, toTrack(), packageName, durationMs, listenedMs, isrc, providerTrackRef)
    }
}

internal enum class ListeningDestination(val minimumDurationMs: Long) {
    LAST_FM(30_000), LISTENBRAINZ(1)
}

internal enum class ListeningUpdate { NOW_PLAYING, LISTEN }

internal class ListeningPlay(initialSample: ListeningSample) {
    val packageName = initialSample.packageName
    var sample = initialSample
        private set
    var listenedMs = 0L
        private set
    var localListenedMs = 0L
        private set
    private var previous: ListeningSample? = null
    private var previousCloud = false
    private var previousLocal = false
    private var recordedLocal = false
    private val nowPlaying = mutableSetOf<ListeningDestination>()
    private val listens = mutableSetOf<ListeningDestination>()

    fun matches(next: ListeningSample): Boolean =
        packageName == next.packageName && sample.title == next.title && sample.artist == next.artist &&
            sample.mediaId == next.mediaId && sample.mediaUri == next.mediaUri &&
            (sample.queueItemId == -1L || next.queueItemId == -1L || sample.queueItemId == next.queueItemId)

    fun interrupt() {
        previous = null
    }

    fun resetLocalListening() {
        localListenedMs = 0
        previousLocal = false
    }

    fun advance(next: ListeningSample, cloud: Boolean = true, local: Boolean = false) {
        val before = previous
        if (before != null) {
            val interval = next.sampledAtMs - before.sampledAtMs
            val played = next.positionMs - before.positionMs
            if (isContinuous(before, next, played)) {
                val elapsed = minOf(interval, (played / before.speed).toLong())
                if (cloud && previousCloud) listenedMs += elapsed
                if (local && previousLocal) localListenedMs += elapsed
            }
        }
        previous = next
        previousCloud = cloud
        previousLocal = local
        if (!local) localListenedMs = 0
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
        if (!qualifies(destination.minimumDurationMs, listenedMs)) return null
        return ListeningUpdate.LISTEN.takeIf { listens.add(destination) }
    }

    fun reserveLocalListen(): Boolean {
        if (recordedLocal || !qualifies(LOCAL_MIN_DURATION_MS, localListenedMs)) return false
        recordedLocal = true
        return true
    }

    private fun qualifies(minimumDurationMs: Long, elapsed: Long): Boolean =
        qualifiesListening(sample.durationMs, elapsed, minimumDurationMs)

    private fun isContinuous(before: ListeningSample, next: ListeningSample, played: Long): Boolean {
        val interval = next.sampledAtMs - before.sampledAtMs
        if (interval !in 1..2_500 || played <= 0 || before.speed != next.speed) return false
        val expected = interval * before.speed
        return abs(played - expected) <= 250f
    }
}

internal const val LOCAL_MIN_DURATION_MS = 30_000L

internal fun qualifiesListening(durationMs: Long, listenedMs: Long, minimumDurationMs: Long = LOCAL_MIN_DURATION_MS): Boolean =
    durationMs >= minimumDurationMs && listenedMs >= minOf(durationMs / 2, 240_000L)
