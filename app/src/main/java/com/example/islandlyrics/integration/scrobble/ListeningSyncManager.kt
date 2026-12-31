package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteCantOpenDatabaseException
import android.database.sqlite.SQLiteDatabaseLockedException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteFullException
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
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzUploads
import com.example.islandlyrics.integration.listenbrainz.PendingListenBrainzListen
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.cache.TrackIdentityCacheStore
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import java.io.IOException
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
    // A token has an identity even while its first poll is waiting for credentials.
    private class Session(var active: ActivePlay? = null)
    private val sessions = LinkedHashMap<MediaSession.Token, Session>(4, 0.75f, true)
    private val activePlays get() = sessions.values.mapNotNull { it.active }
    private val submissions = mutableMapOf<Job, ListeningDestination>()
    private var selected: ActivePlay? = null

    private val polls = Dispatchers.IO.limitedParallelism(1)
    private var epoch = 0L

    // Backup restore can replace Last.fm credentials without going through the settings screen.
    private val credentialsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        scope.launch(polls) {
            val current = lastFm.connectedAccount()
            synchronized(this@ListeningSyncManager) {
                if (activePlays.any { it.lastFm != null && it.lastFm != current }) {
                    invalidateAccount(ListeningDestination.LAST_FM)
                }
            }
        }
    }
    private val policyListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            null, AppPreferences.Keys.LISTENING_SYNC_ENABLED, AppPreferences.Keys.LASTFM_ENABLED,
            AppPreferences.Keys.LISTENBRAINZ_ENABLED, AppPreferences.Keys.FULLY_OFFLINE_MODE,
            AppPreferences.Keys.PARSER_RULES_JSON, "service_enabled" -> {
                if (synchronized(this) { sessions.isEmpty() }) return@OnSharedPreferenceChangeListener
                val rules = currentCloudRules()
                synchronized(this) {
                    epoch++
                    activePlays.forEach { active ->
                        val rule = rules[active.play.packageName]
                        active.bindCloud(
                            active.lastFm?.takeIf { isSelected(rule, ListeningDestination.LAST_FM) },
                            active.listenBrainz?.takeIf { isSelected(rule, ListeningDestination.LISTENBRAINZ) }
                        )
                    }
                }
            }
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(policyListener)
        LastFmSecureStore(context).registerChangeListener(credentialsListener)
    }

    @Synchronized
    fun needsThresholdPoll(poll: LocalThresholdPoll): Boolean =
        local.enabled && poll.isCurrent(selected?.play, local.captureGeneration,
            AppPreferences.localListeningProgressPercent(prefs), epoch, local.policyVersion)

    // Snapshot the checked controller on the real poll, before any asynchronous account lookup.
    fun observe(
        info: LyricRepository.MediaInfo?,
        controller: MediaController?,
        extra: LocalThresholdPoll? = null,
        pollWindowMs: Long = 0L,
        schedule: ((LocalThresholdPoll) -> Unit)? = null,
    ) {
        fun stillNeeded() = extra == null || needsThresholdPoll(extra)
        if (controller == null) {
            synchronized(this) { if (stillNeeded()) interrupt() }
            return
        }
        val token = controller.sessionToken
        val version: Long
        val session: Session
        synchronized(this) {
            if (extra != null && (sessions[token]?.active !== selected || !stillNeeded())) return
            version = epoch
            session = sessions.getOrPut(token) { Session() }
            if (sessions.size > 8) {
                val oldest = sessions.entries.first { selected == null || it.value.active !== selected }
                sessions.remove(oldest.key)
            }
        }
        fun currentPoll() = version == epoch && sessions[token] === session && stillNeeded()
        val state = controller.playbackState
        var metadata: MediaMetadata? = null
        val sample = if (info != null && state != null) {
            readListeningSample(info, controller, state) { metadata = it }
        } else null
        if (sample == null) {
            synchronized(this) {
                if (!currentPoll()) return
                if (state?.state == PlaybackState.STATE_STOPPED) stop(token) else interrupt()
            }
            return
        }
        val wallTimeMs = System.currentTimeMillis()
        val generation = local.captureGeneration
        val policy = local.policyVersion
        val rule = ParserRuleHelper.getRuleForPackage(context, sample.packageName)
        val authorizedSince = local.authorizedSince(rule)
        val localAllowed = authorizedSince != null
        val cloud = networkAllowed()
        val allowed = ListeningDestination.entries.filterTo(mutableSetOf()) { cloud && isSelected(rule, it) }
        scope.launch(polls) {
            val previous = synchronized(this@ListeningSyncManager) {
                if (!currentPoll()) return@launch
                session.active
            }
            val fm = if (ListeningDestination.LAST_FM in allowed) {
                previous?.lastFm ?: lastFm.connectedAccount()
            } else null
            val brainz = if (ListeningDestination.LISTENBRAINZ in allowed) {
                previous?.listenBrainz ?: listenBrainzStore.getAccount()?.takeIf { it.userName != null }
            } else null
            synchronized(this@ListeningSyncManager) {
                if (!currentPoll() || policy != local.policyVersion || generation != local.captureGeneration) return@launch
                if (previous != null && sample.sampledAtMs <= previous.play.lastSampledAtMs) return@launch
                // An extra read may confirm only the original track. Leave transitions to normal polls.
                if (extra != null && (!localAllowed || !extra.accepts(sample))) {
                    if (localAllowed && schedule != null) extra.retryOnLag(sample)?.let(schedule)
                    return@launch
                }
                if (fm == null) allowed.remove(ListeningDestination.LAST_FM)
                if (brainz == null) allowed.remove(ListeningDestination.LISTENBRAINZ)
                val play = resolveListeningPlay(previous?.play, sample, wallTimeMs, generation)
                if (play == null) {
                    // Keep the last trusted play in this session for the next poll.
                    clearSelection()
                    return@launch
                }
                val active = previous?.takeIf { it.play === play } ?: ActivePlay(play, policy)
                if (selected !== active) selected?.play?.interrupt()
                active.bindCloud(fm, brainz)
                active.play.updateLocalAuthorization(active.localPolicy, authorizedSince)
                active.localPolicy = policy

                val artwork by lazy(LazyThreadSafetyMode.NONE) { captureCover(sample, metadata) }
                val percent = if (localAllowed) AppPreferences.localListeningProgressPercent(prefs) else null
                val record = localAllowed && generation == active.play.generation
                val next = play.advanceOrDefer(sample, wallTimeMs, allowed, record, generation) ?: return@launch
                val current = if (next !== play) {
                    submitQualified(active, percent.takeIf { record }) { artwork?.takeIf { it.track == active.play.sample.toTrack() } }
                    ActivePlay(next, policy).also { it.bindCloud(fm, brainz) }
                } else active
                selected = current
                session.active = current
                local.publishPlaying(
                    if (localAllowed) sample.toTrack().copy(
                        durationMs = sample.durationMs.takeIf { it > 0L },
                        playerPackage = sample.packageName,
                    ) else null
                )
                val localPercent = percent.takeIf { current.play.generation == generation }
                submitQualified(current, localPercent) { artwork }
                if (localPercent != null && extra == null && schedule != null) {
                    current.play.thresholdPoll(localPercent, pollWindowMs, version, policy)?.let(schedule)
                }
            }
        }
    }

    private fun submitQualified(active: ActivePlay, localPercent: Int?, artwork: () -> CoverCandidate?) {
        val play = active.play
        if (localPercent != null && play.localMeter.authorized) {
            if (play.reserveLocalListen(localPercent)) {
                submitLocal(active, artwork())
            } else {
                submitLocalEvidence(play, active.localPolicy)
            }
        }
        if (play.meter(ListeningDestination.LAST_FM).authorized) active.lastFm?.let { submitLastFm(active, it) }
        if (play.meter(ListeningDestination.LISTENBRAINZ).authorized) {
            active.listenBrainz?.let { submitListenBrainz(active, it, artwork) }
        }
    }

    fun shouldSample(): Boolean = local.enabled && local.playbackAvailable || shouldSampleCloud()

    private fun shouldSampleCloud(): Boolean = networkAllowed() &&
        (AppPreferences.isLastFmEnabled(prefs) || AppPreferences.isListenBrainzEnabled(prefs))

    // saveRules can notify us before invalidating its cache. Read once outside the session
    // lock, without re-creating default rules when preferences have been cleared.
    internal fun currentCloudRules(): Map<String, ParserRule> {
        if (!shouldSampleCloud() || !prefs.contains(AppPreferences.Keys.PARSER_RULES_JSON)) return emptyMap()
        return ParserRuleHelper.loadRules(context).associateBy { it.packageName }.filterValues { it.enabled }
    }

    @Synchronized
    fun interrupt() {
        epoch++
        clearSelection()
    }

    private fun clearSelection() {
        selected?.play?.interrupt()
        selected = null
        local.publishPlaying(null)
    }

    @Synchronized
    private fun stop(token: MediaSession.Token) {
        val stopped = sessions.remove(token)?.active ?: return
        if (selected === stopped) clearSelection()
    }

    @Synchronized
    fun changeAccount(destination: ListeningDestination, change: () -> Unit) {
        invalidateAccount(destination)
        change()
        if (destination == ListeningDestination.LISTENBRAINZ) listenBrainzUploads.schedule(replace = true)
    }

    private fun invalidateAccount(destination: ListeningDestination) {
        epoch++
        submissions.filterValues { it == destination }.keys.toList().forEach { it.cancel() }
        activePlays.forEach { active ->
            active.play.changeAccount(destination)
            when (destination) {
                ListeningDestination.LAST_FM -> active.lastFm = null
                ListeningDestination.LISTENBRAINZ -> active.listenBrainz = null
            }
        }
    }

    private fun launchSubmission(destination: ListeningDestination, submit: suspend () -> Unit) {
        val job = scope.launch(start = CoroutineStart.LAZY) { submit() }
        submissions[job] = destination
        job.invokeOnCompletion { synchronized(this) { submissions.remove(job) } }
        job.start()
    }

    private fun submitLocal(active: ActivePlay, artwork: CoverCandidate?) {
        val play = active.play
        val sample = play.sample
        val generation = play.generation
        val policy = active.localPolicy
        val listenedMs = play.localListenedMs
        val delivery = play.localMeter.delivery
        val attempt = checkNotNull(delivery.pending)
        fun allowed() = generation == local.captureGeneration && policy == local.policyVersion && local.enabled
        scope.launch {
            val identity = try {
                peekPassiveIdentity(sample)
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                null to null
            }
            val event = sample.localEvent(play.startedAtMs, play.startedElapsedMs, listenedMs,
                identity.first, identity.second, play.playId)
            val saved = delivery.persist(attempt) {
                if (event == null || generation != local.captureGeneration) return@persist null
                val capture = local.capture(event, generation, policy) {
                    delivery.releaseUnwritten(attempt)
                } ?: return@persist null
                ListenReceipt.Local(capture.key, sample.durationMs, listenedMs).takeIf { generation == local.captureGeneration }
            }
            if (!saved && allowed()) AppLogger.getInstance().e("LocalListening", "Could not save a local listen")
            if (saved && allowed()) {
                // The last qualifying interval may have arrived while the insert was in flight.
                synchronized(this@ListeningSyncManager) { submitLocalEvidence(play, policy) }
                if (artwork != null) saveCover(artwork, ::allowed)
            }
        }
    }

    private fun submitLocalEvidence(play: ListeningPlay, policy: Long) {
        if (policy != local.policyVersion || play.generation != local.captureGeneration) return
        val evidence = play.reserveLocalEvidence() ?: return
        val delivery = play.evidenceDelivery
        val attempt = checkNotNull(delivery.pending)
        scope.launch {
            delivery.persist(attempt) {
                evidence.takeIf {
                    local.updateEvidence(it.key, play.packageName, it.listenedMs, play.generation, policy) {
                        delivery.releaseUnwritten(attempt)
                    }
                }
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
        val delivery = active.play.meter(destination).delivery
        val attempt = delivery.pending
        launchSubmission(destination) {
            var sent = false
            try {
                sent = canSend(active, destination, update, delivery) && lastFm.isSameAccount(credentials) &&
                    lastFm.submit(credentials, sample, update, active.play.startedAtMs / 1_000)
            } finally {
                if (update == ListeningUpdate.LISTEN) {
                    delivery.finish(checkNotNull(attempt), ListenReceipt.NetworkCompleted.takeIf { sent })
                }
            }
        }
    }

    private fun submitListenBrainz(
        active: ActivePlay,
        account: ListenBrainzSecureStore.Account,
        artwork: () -> CoverCandidate?,
    ) {
        val destination = ListeningDestination.LISTENBRAINZ
        val play = active.play
        val update = play.reserveUpdate(destination) ?: return
        val sample = play.sample
        val delivery = play.meter(destination).delivery
        if (update == ListeningUpdate.NOW_PLAYING) {
            launchSubmission(destination) {
                if (!listenBrainzUploads.hasValidatedNetwork()) return@launchSubmission
                listenBrainz.submit(account.token, sample.title, sample.artist, sample.album, sample.durationMs, null) {
                    canSend(active, destination, update, delivery) && listenBrainzStore.getAccount() == account
                }.onFailure {
                    AppLogger.getInstance().e("ListenBrainz", "Could not report now playing")
                }
            }
            return
        }

        val attempt = checkNotNull(delivery.pending)
        val entry = PendingListenBrainzListen(play.startedAtMs / 1_000, sample.toTrack(), sample.durationMs, sample.packageName)
        val repository = ListeningSyncReadRepository.of(context)
        val coverGeneration = repository.cloudCoverGeneration
        val cover = artwork()
        launchSubmission(destination) {
            val saved = delivery.persist(attempt) {
                if (!canSend(active, destination, update, delivery)) return@persist null
                ListenReceipt.Queued(entry.id).takeIf { listenBrainzUploads.enqueue(account, entry) }
            }
            if (!saved) {
                AppLogger.getInstance().e("ListenBrainz", "Could not queue listen")
                return@launchSubmission
            }
            try {
                listenBrainzUploads.deliverQueued(account, entry) {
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

    private fun canSend(
        active: ActivePlay,
        destination: ListeningDestination,
        update: ListeningUpdate,
        delivery: ListenDelivery,
    ): Boolean {
        val rule = ParserRuleHelper.getRuleForPackage(context, active.play.packageName)
        if (!networkAllowed() || !isSelected(rule, destination)) return false
        return synchronized(this) {
            (update != ListeningUpdate.NOW_PLAYING || selected === active) &&
                active.play.meter(destination).delivery === delivery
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

    private class ActivePlay(
        val play: ListeningPlay,
        var localPolicy: Long,
    ) {
        var lastFm: LastFmCredentials? = null
        var listenBrainz: ListenBrainzSecureStore.Account? = null

        fun bindCloud(fm: LastFmCredentials?, brainz: ListenBrainzSecureStore.Account?) {
            if (lastFm != fm) {
                val destination = ListeningDestination.LAST_FM
                if (fm == null) play.revoke(destination)
                else play.bindAccount(destination, historyDigest(fm.username ?: fm.sessionKey.orEmpty()))
                lastFm = fm
            }
            if (listenBrainz != brainz) {
                val destination = ListeningDestination.LISTENBRAINZ
                if (brainz == null) play.revoke(destination)
                else play.bindAccount(destination, listeningAccountKey(requireNotNull(brainz.userName)))
                listenBrainz = brainz
            }
        }
    }

    private data class CoverCandidate(val track: ListeningTrack, val bitmap: Bitmap, val generation: Long)

    companion object {
        @Volatile private var instance: ListeningSyncManager? = null

        fun onStopped(token: MediaSession.Token) {
            instance?.stop(token)
        }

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
        state.playbackSpeed !in VALID_SPEED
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
        positionUpdatedAtMs = latest.lastPositionUpdateTime,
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
        playbackSpeed !in VALID_SPEED
    ) return null
    val elapsed = nowMs - lastPositionUpdateTimeMs
    val extrapolated = positionMs + (elapsed * playbackSpeed.toDouble()).toLong()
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
    """[广廣]告${AD_COUNTER_SEPARATOR}第\s*([0-9]{1,3})\s*[个個则則]\s*[,、]\s*共\s*([0-9]{1,3})\s*[个個则則]"""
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
    val positionUpdatedAtMs: Long,
) {
    fun toTrack() = ListeningTrack(title, artist, album)

    fun sameTrack(other: ListeningSample) =
        packageName == other.packageName && title == other.title && artist == other.artist &&
            mediaId == other.mediaId && mediaUri == other.mediaUri

    fun playId(wallTimeMs: Long, elapsedTimeMs: Long) = historySourceDigest(
        wallTimeMs.toString(), elapsedTimeMs.toString(), packageName,
        title.normalized(), artist.normalized(), album.orEmpty().normalized(),
    )

    fun localEvent(
        wallTimeMs: Long,
        elapsedTimeMs: Long,
        listenedMs: Long,
        isrc: String? = null,
        providerTrackRef: String? = null,
        playId: String = playId(wallTimeMs, elapsedTimeMs),
    ): LocalListeningEvent? {
        val at = wallTimeMs / 1_000
        if (at !in 0..MAX_LISTENING_EPOCH_SECONDS || durationMs < LOCAL_MIN_DURATION_MS ||
            packageName.toByteArray().size > 255 ||
            listOf(title, artist, album.orEmpty()).any { it.toByteArray().size > MAX_LISTENING_TEXT_BYTES }
        ) return null
        return LocalListeningEvent(at, playId.historyHexBytes(), toTrack(), packageName, durationMs, listenedMs,
            isrc, providerTrackRef)
    }
}

internal enum class ListeningDestination(val minimumDurationMs: Long) {
    LAST_FM(30_001), LISTENBRAINZ(1)
}

internal enum class ListeningUpdate { NOW_PLAYING, LISTEN }

internal sealed interface ListenReceipt {
    data class Local(val key: HistoryPlayKey, val durationMs: Long, val listenedMs: Long) : ListenReceipt
    data class Queued(val id: String) : ListenReceipt
    data object NetworkCompleted : ListenReceipt
}

/** Each attempt has a unique token, including reservations rejected before a local write. */
internal class ListenDelivery {
    private var attempts = 0
    private var storageFailures = 0
    private var closed = false
    var pending: Int? = null
        private set
    @Volatile var receipt: ListenReceipt? = null
        private set

    @Synchronized
    fun canReserve(): Boolean = !closed && pending == null && storageFailures < 3

    @Synchronized
    fun reserve(): Boolean {
        if (!canReserve()) return false
        pending = ++attempts
        return true
    }

    // Only the policy guard under the device write lock can prove that no transaction started.
    // A later authorized poll can reserve again. The old finally block cannot close its successor.
    @Synchronized
    fun releaseUnwritten(attempt: Int) {
        if (pending == attempt) pending = null
    }

    // Ordinary rejections and network outcomes are terminal.
    suspend fun persist(attempt: Int, write: () -> ListenReceipt?): Boolean {
        if (synchronized(this) { pending != attempt }) return false
        var result: ListenReceipt? = null
        var retryable = false
        try {
            currentCoroutineContext().ensureActive()
            result = write()
            return result != null
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            retryable = failure is IOException || failure is SQLiteDiskIOException ||
                failure is SQLiteFullException || failure is SQLiteDatabaseLockedException ||
                failure is SQLiteCantOpenDatabaseException
            return false
        } finally {
            finish(attempt, result, retryable)
        }
    }

    @Synchronized
    fun finish(attempt: Int, result: ListenReceipt?, retryable: Boolean = false) {
        if (pending != attempt) return
        pending = null
        receipt = result
        if (retryable) storageFailures++
        closed = result != null || !retryable
    }
}

internal class ListeningMeter(val delivery: ListenDelivery = ListenDelivery()) {
    val authorized get() = since != null
    var listenedMs = 0L
        private set
    private var since: Long? = null
    private var announced = false

    fun authorize(allowed: Boolean, now: Long) {
        since = if (allowed) since ?: now else null
    }

    fun credit(from: Long, until: Long) {
        val start = since ?: return
        listenedMs += (until - maxOf(start, from)).coerceAtLeast(0)
    }

    @Synchronized
    fun reserveUpdate(qualified: Boolean): ListeningUpdate? {
        if (qualified) return ListeningUpdate.LISTEN.takeIf { delivery.reserve() }
        if (announced) return null
        announced = true
        return ListeningUpdate.NOW_PLAYING
    }
}

private val VALID_SPEED = 0.25f..4f
private const val MAX_SAMPLE_GAP_MS = 2_500L
private const val POSITION_JITTER_MS = 250L
private const val REPEAT_CONFIRMATION_MS = 2_000L

private fun ListeningSample.nearStart() =
    positionMs <= MAX_SAMPLE_GAP_MS * speed + POSITION_JITTER_MS && (durationMs <= 0 || positionMs < durationMs)

private fun ListeningSample.projectsTo(next: ListeningSample): Boolean {
    val gap = next.sampledAtMs - sampledAtMs
    if (gap <= 0) return false
    val delta = next.positionMs - positionMs
    if (speed == next.speed) return abs(delta - (gap * speed).toLong()) <= POSITION_JITTER_MS
    // A speed change may fall anywhere between samples, but needs a new playback state.
    return next.positionUpdatedAtMs > sampledAtMs &&
        delta >= (gap * minOf(speed, next.speed)).toLong() - POSITION_JITTER_MS &&
        delta <= (gap * maxOf(speed, next.speed)).toLong() + POSITION_JITTER_MS
}

private fun ListeningSample.continuesAt(next: ListeningSample): Boolean =
    next.sampledAtMs - sampledAtMs in 1..MAX_SAMPLE_GAP_MS &&
        next.positionUpdatedAtMs >= positionUpdatedAtMs &&
        (next.positionMs == positionMs || (next.positionMs > positionMs && projectsTo(next)))

private fun ListeningSample.resetsAt(next: ListeningSample): Boolean {
    if (!next.nearStart() || next.positionUpdatedAtMs <= sampledAtMs) return false
    // A quick skip can leave a larger absolute position than the last sample, but still
    // fall behind where that sample would have reached by the next poll.
    val gap = next.sampledAtMs - sampledAtMs
    val expectedAdvance = if (gap in 1..MAX_SAMPLE_GAP_MS && next.speed == speed) (gap * speed).toLong() else 0L
    return next.positionMs - positionMs < expectedAdvance - POSITION_JITTER_MS
}

private fun ListeningSample.couldBeOldPosition(next: ListeningSample): Boolean {
    if (positionMs <= POSITION_JITTER_MS || next.positionMs == 0L) return false
    val delta = next.positionMs - positionMs
    val expected = ((next.sampledAtMs - sampledAtMs) * speed).toLong()
    // A player may keep refreshing a stale timestamp or clip the old position to a shorter duration.
    return delta == 0L || projectsTo(next) ||
        (next.positionMs == next.durationMs && delta <= expected + POSITION_JITTER_MS)
}

internal class LocalThresholdPoll(
    val atMs: Long,
    private val epoch: Long,
    private val policy: Long,
    private val play: ListeningPlay,
    private val percent: Int,
    private val thresholdMs: Long,
    private val retriesRemaining: Int = 1,
    private val source: ListeningSample = play.sample,
) {
    fun isCurrent(current: ListeningPlay?, generation: Long, currentPercent: Int, currentEpoch: Long, currentPolicy: Long) =
        current === play && play.sample === source && play.generation == generation && percent == currentPercent &&
            epoch == currentEpoch && policy == currentPolicy && play.localThresholdMs(percent) == thresholdMs &&
            play.localMeter.delivery.canReserve()

    fun accepts(next: ListeningSample): Boolean =
        next.sampledAtMs - source.sampledAtMs in 1..MAX_SAMPLE_GAP_MS &&
            play.matches(next) && next.durationMs == source.durationMs && next.positionMs in thresholdMs..source.durationMs

    fun retryOnLag(next: ListeningSample): LocalThresholdPoll? {
        if (retriesRemaining <= 0 || next.sampledAtMs - source.sampledAtMs !in 1..MAX_SAMPLE_GAP_MS) return null
        if (!play.matches(next) || next.durationMs != source.durationMs || next.speed !in VALID_SPEED) return null
        if (next.positionMs !in (source.positionMs + 1)..<thresholdMs) return null
        val delayMs = ceil((thresholdMs - next.positionMs) / next.speed.toDouble()).toLong().coerceAtLeast(1L)
        if (next.sampledAtMs + delayMs - source.sampledAtMs > MAX_SAMPLE_GAP_MS) return null
        if (next.positionMs + ceil(delayMs * next.speed.toDouble()).toLong() > next.durationMs) return null
        return LocalThresholdPoll(
            atMs = next.sampledAtMs + delayMs,
            epoch = epoch,
            policy = policy,
            play = play,
            percent = percent,
            thresholdMs = thresholdMs,
            retriesRemaining = retriesRemaining - 1,
            source = source,
        )
    }
}

/** Called only for successive polls of the same MediaSession.Token. */
internal fun resolveListeningPlay(
    previous: ListeningPlay?,
    next: ListeningSample,
    wallTimeMs: Long,
    generation: Long,
): ListeningPlay? {
    if (previous != null) {
        if (previous.matches(next)) return previous
        if (previous.hasResidualPosition(next)) return null
    }
    return ListeningPlay(next, wallTimeMs, generation)
}

internal class ListeningPlay(
    initialSample: ListeningSample,
    val startedAtMs: Long = System.currentTimeMillis(),
    val generation: Long = 0,
) {
    val packageName = initialSample.packageName
    val startedElapsedMs = initialSample.sampledAtMs
    val playId = initialSample.playId(startedAtMs, startedElapsedMs)
    var sample = initialSample
        private set
    private var queueItem = initialSample.queueItemId

    private class PositionReset(val previous: ListeningSample, val start: ListeningSample) {
        fun continues(last: ListeningSample, next: ListeningSample): Boolean {
            if (last.continuesAt(next)) return true
            // An unchanged playback state may be clipped to the short, still stale duration
            // until the metadata catches up. Only that same reset can explain the clipped gap.
            if (next.positionUpdatedAtMs != start.positionUpdatedAtMs || next.speed != start.speed ||
                next.sampledAtMs <= last.sampledAtMs || last.positionUpdatedAtMs != start.positionUpdatedAtMs
            ) return false
            val projected = extrapolatePlaybackPositionMs(
                start.positionMs, start.sampledAtMs, start.speed, next.sampledAtMs, next.durationMs
            ) ?: return false
            // Truncating fractional-speed elapsed time twice can under-project by at most 1 ms.
            return next.positionMs in projected..(projected + 1L)
        }
    }

    private var reset: PositionReset? = null

    // Keep the trusted tail and its meters untouched until the metadata has had time to catch up.
    private class PendingRepeat(
        first: ListeningSample,
        val wallTimeMs: Long,
        val generation: Long,
        val destinations: MutableSet<ListeningDestination>,
        var local: Boolean,
    ) {
        val samples = mutableListOf(first)
    }
    private var pendingRepeat: PendingRepeat? = null
    private val latest get() = pendingRepeat?.samples?.last() ?: sample
    val lastSampledAtMs get() = latest.sampledAtMs

    // The first observation identifies the candidate. Only adjacent observations prove
    // movement, so waiting at the start doesn't permanently invalidate the candidate.
    private class Candidate(val first: ListeningSample) {
        var last = first
    }
    private var candidate: Candidate? = null
    private var anchor: ListeningSample? = null
    private var creditedThrough = 0L
    private var lastProgressAt = 0L
    var localMeter = ListeningMeter()
        private set
    val evidenceDelivery = ListenDelivery()
    val localListenedMs get() = localMeter.listenedMs
    val localKey get() = (localMeter.delivery.receipt as? ListenReceipt.Local)?.key
    private val meters = ListeningDestination.entries.associateWith { ListeningMeter() }.toMutableMap()
    private val boundAccounts = mutableMapOf<ListeningDestination, String>()
    private val completed = mutableMapOf<Pair<ListeningDestination, String>, ListenDelivery>()
    fun meter(destination: ListeningDestination) = meters.getValue(destination)

    fun matches(next: ListeningSample): Boolean =
        sample.sameTrack(next) && (queueItem == -1L || next.queueItemId == -1L || queueItem == next.queueItemId)

    fun hasResidualPosition(next: ListeningSample): Boolean {
        if (pendingRepeat != null) interrupt()
        val pending = candidate?.takeIf {
            it.first.sameTrack(next) && it.first.queueItemId == next.queueItemId
        }
        val last = pending?.last ?: sample
        if (next.sampledAtMs <= last.sampledAtMs || next.positionUpdatedAtMs < last.positionUpdatedAtMs) return true

        val continuous = pending != null && last.continuesAt(next)
        if (pending != null && continuous && next.positionMs > last.positionMs &&
            (next.durationMs <= 0 || next.positionMs < next.durationMs)
        ) {
            // Check the new track's duration only. Its predecessor can be a short intro.
            val first = pending.first
            val followsReset = reset?.continues(sample, first) == true &&
                (next.durationMs <= 0 || first.positionMs < next.durationMs - first.positionMs)
            val freshStart = last.nearStart() && next.positionUpdatedAtMs > sample.sampledAtMs &&
                (first.positionMs <= sample.positionMs || !sample.projectsTo(next)) &&
                reset?.previous?.projectsTo(next) != true
            if (freshStart || followsReset) return false
        }

        // A queue change settles identity only. Keep a possible tail out of both submission
        // and repeat detection until an independent position arrives, even across a long gap.
        val unconfirmedTail = pending != null && !last.nearStart() && last.couldBeOldPosition(next)
        if (next.positionUpdatedAtMs > maxOf(sample.sampledAtMs, last.positionUpdatedAtMs) &&
            (pending == null || next.positionMs != last.positionMs) && !unconfirmedTail &&
            !sample.couldBeOldPosition(next) &&
            reset?.previous?.couldBeOldPosition(next) != true
        ) return false

        // A correction can replace a polluted first frame. Never promote the candidate's
        // observations into the trusted old track, even after a long series of rejections.
        if (pending == null || !continuous) candidate = Candidate(next) else pending.last = next
        return true
    }

    fun interrupt() {
        anchor = null
        pendingRepeat?.let {
            // A delayed title can still follow this reset, even with a single PlaybackState.
            val first = it.samples.first()
            reset = if (first.positionUpdatedAtMs > sample.sampledAtMs) PositionReset(sample, first) else null
            sample = it.samples.last()
            pendingRepeat = null
        }
    }

    fun updateLocalAuthorization(previousPolicy: Long, authorizedSince: Long?) {
        if ((localMeter.authorized || pendingRepeat?.local == true) &&
            (authorizedSince == null || authorizedSince > previousPolicy)
        ) {
            resetLocalListening()
        }
    }

    fun resetLocalListening() {
        // An in-flight transaction can still commit after permission changes.
        pendingRepeat?.local = false
        localMeter = ListeningMeter(localMeter.delivery)
    }

    fun bindAccount(destination: ListeningDestination, account: String) {
        if (boundAccounts[destination] == account) return
        if (destination in boundAccounts) changeAccount(destination)
        boundAccounts[destination] = account
        completed[destination to account]?.let { meters[destination] = ListeningMeter(it) }
    }

    fun changeAccount(destination: ListeningDestination) {
        pendingRepeat?.destinations?.remove(destination)
        val delivery = meter(destination).delivery
        val account = boundAccounts.remove(destination)
        if (account != null && delivery.receipt != null) completed[destination to account] = delivery
        meters[destination] = ListeningMeter()
    }

    fun revoke(destination: ListeningDestination) {
        val delivery = meter(destination).delivery
        if (delivery.receipt == null) changeAccount(destination)
        else {
            pendingRepeat?.destinations?.remove(destination)
            meter(destination).authorize(false, sample.sampledAtMs)
        }
    }

    private fun startSegment(next: ListeningSample) {
        anchor = next
        creditedThrough = next.sampledAtMs
        lastProgressAt = next.sampledAtMs
    }

    // A MediaSession position already includes extrapolation. Confirm a prefix of this speed
    // segment against BOTH clocks, so a late update can catch up without paying twice.
    private fun confirm(next: ListeningSample) {
        val start = anchor ?: return startSegment(next)
        val now = next.sampledAtMs
        val gap = now - sample.sampledAtMs
        val delta = next.positionMs - sample.positionMs
        val elapsed = now - start.sampledAtMs
        val mediaElapsed = ((next.positionMs - start.positionMs) / start.speed.toDouble()).toLong()
        val drift = mediaElapsed - elapsed
        if (gap > MAX_SAMPLE_GAP_MS || now - lastProgressAt > MAX_SAMPLE_GAP_MS ||
            delta < -POSITION_JITTER_MS || drift > POSITION_JITTER_MS ||
            (delta > 0 && drift < -1_000L)
        ) {
            startSegment(next)
            return
        }
        if (delta > 0) {
            lastProgressAt = now
            val confirmed = start.sampledAtMs + minOf(elapsed, mediaElapsed)
            if (confirmed > creditedThrough) {
                localMeter.credit(creditedThrough, confirmed)
                meters.values.forEach { it.credit(creditedThrough, confirmed) }
                creditedThrough = confirmed
            }
        }
        if (start.speed != next.speed) startSegment(next)
    }

    fun advance(
        next: ListeningSample,
        destinations: Set<ListeningDestination> = ListeningDestination.entries.toSet(),
        local: Boolean = false,
    ) {
        if (next.sampledAtMs < lastSampledAtMs || (next.sampledAtMs == lastSampledAtMs && anchor != null)) return
        if (next.positionMs < 0 || next.speed !in VALID_SPEED) return interrupt()
        // A rejected repeat breaks the meter, but a duration correction can precede the title.
        val wasTracking = anchor != null
        if (pendingRepeat != null) interrupt()
        candidate = null
        // Only the reset itself must be near zero. Metadata may lag for several more polls.
        reset = when {
            wasTracking && reset?.continues(sample, next) == true -> reset
            sample.resetsAt(next) -> PositionReset(sample, next)
            else -> null
        }
        localMeter.authorize(local, next.sampledAtMs)
        for ((destination, meter) in meters) meter.authorize(destination in destinations, next.sampledAtMs)
        confirm(next)
        if (next.queueItemId != -1L) queueItem = next.queueItemId
        sample = next
    }

    /** A wrap in the playback clock alone cannot distinguish a repeat from a track change. */
    fun looksLikeRepeat(next: ListeningSample): Boolean {
        val last = latest
        if (anchor == null || !matches(next) || last.speed != next.speed) return false
        val duration = last.durationMs
        val gap = next.sampledAtMs - last.sampledAtMs
        if (gap !in 1..MAX_SAMPLE_GAP_MS || duration <= 0 || duration != next.durationMs ||
            last.positionMs > duration || next.positionMs !in 0 until last.positionMs
        ) return false
        val wrapped = duration - last.positionMs + next.positionMs
        return wrapped > 0 && abs(wrapped / last.speed.toDouble() - gap) <= POSITION_JITTER_MS
    }

    /** Called after resolveListeningPlay. A null result keeps this play selected without submitting anything. */
    fun advanceOrDefer(
        next: ListeningSample,
        wallTimeMs: Long,
        destinations: Set<ListeningDestination>,
        local: Boolean,
        generation: Long,
    ): ListeningPlay? {
        val pending = pendingRepeat
        val wrap = looksLikeRepeat(next)
        var current = this
        if (pending != null) {
            // Replay only intervals that remained authorized throughout the wait.
            pending.destinations.retainAll(destinations)
            if (!local || generation != pending.generation) pending.local = false
            val first = pending.samples.first()
            val last = pending.samples.last()
            val elapsed = next.sampledAtMs - first.sampledAtMs
            val continuing = next.durationMs == first.durationMs && last.continuesAt(next)
            if (continuing && elapsed < REPEAT_CONFIRMATION_MS) {
                pending.samples += next
                if (next.queueItemId != -1L) queueItem = next.queueItemId
                return null
            }
            // Very short tracks may wrap again within the confirmation window.
            if (wrap || (continuing && next.positionMs > last.positionMs)) {
                current = confirmRepeat(pending)
            }
        }
        if (wrap) {
            current.pendingRepeat = PendingRepeat(next, wallTimeMs, generation, destinations.toMutableSet(), local)
            if (next.queueItemId != -1L) current.queueItem = next.queueItemId
            if (current === this) return null
        } else {
            current.advance(next, destinations, local)
        }
        return current
    }

    /** Split a verified wrap at the end of the old track. No wall time is inferred across a gap. */
    private fun confirmRepeat(pending: PendingRepeat): ListeningPlay {
        pendingRepeat = null
        val next = pending.samples.first()
        val continuous = pending.destinations.filterTo(mutableSetOf()) { meter(it).authorized }
        val localContinuous = pending.local && localMeter.authorized
        val gap = next.sampledAtMs - sample.sampledAtMs
        val tail = ((sample.durationMs - sample.positionMs) / sample.speed.toDouble()).toLong().coerceAtMost(gap)
        // Keep the repeated play's elapsed start distinct from the original play when attached at durationMs.
        val maxHead = (next.sampledAtMs - startedElapsedMs - 1L).coerceAtLeast(0L)
        val head = (next.positionMs / next.speed.toDouble()).toLong().coerceAtMost(minOf(gap - tail, maxHead))
        val previous = sample
        if (tail > 0) advance(sample.copy(positionMs = sample.durationMs, sampledAtMs = sample.sampledAtMs + tail),
            continuous, localContinuous)
        val boundary = next.copy(positionMs = 0, sampledAtMs = next.sampledAtMs - head)
        return ListeningPlay(boundary, pending.wallTimeMs - head, pending.generation).also { repeated ->
            if (head > 0) repeated.advance(boundary, continuous, localContinuous)
            repeated.advance(next, pending.destinations, pending.local)
            if (next.positionUpdatedAtMs > previous.sampledAtMs) repeated.reset = PositionReset(previous, next)
            for (index in 1 until pending.samples.size) {
                repeated.advance(pending.samples[index], pending.destinations, pending.local)
            }
        }
    }

    fun reserveUpdate(destination: ListeningDestination): ListeningUpdate? {
        val meter = meter(destination)
        return meter.reserveUpdate(qualifiesListening(sample.durationMs, meter.listenedMs, destination.minimumDurationMs))
    }

    fun localThresholdMs(percent: Int): Long? {
        val duration = sample.durationMs
        if (pendingRepeat != null || anchor == null || !localMeter.authorized || duration < LOCAL_MIN_DURATION_MS ||
            sample.positionMs !in 0..duration || percent !in 1..99
        ) return null
        // Divide before multiplying to keep ceil(duration * percent / 100) exact even for Long.MAX_VALUE.
        return duration / 100 * percent + (duration % 100 * percent + 99) / 100
    }

    fun reserveLocalListen(percent: Int = AppPreferences.Defaults.LOCAL_LISTENING_PROGRESS_PERCENT): Boolean {
        val threshold = localThresholdMs(percent) ?: return false
        return sample.positionMs >= threshold && localMeter.delivery.reserve()
    }

    fun thresholdPoll(percent: Int, pollWindowMs: Long, epoch: Long, policy: Long): LocalThresholdPoll? {
        val threshold = localThresholdMs(percent) ?: return null
        val speed = sample.speed.toDouble()
        // A stalled position cannot justify another timed read on every regular poll.
        if (lastProgressAt != sample.sampledAtMs || sample.positionMs >= threshold ||
            sample.durationMs - sample.positionMs > pollWindowMs * speed || !localMeter.delivery.canReserve()
        ) return null
        val delayMs = ceil((threshold - sample.positionMs) / speed).toLong()
        return LocalThresholdPoll(sample.sampledAtMs + delayMs, epoch, policy, this, percent, threshold)
    }

    fun reserveLocalEvidence(): ListenReceipt.Local? {
        val saved = localMeter.delivery.receipt as? ListenReceipt.Local ?: return null
        if (qualifiesListening(saved.durationMs, saved.listenedMs) ||
            !qualifiesListening(saved.durationMs, localListenedMs) || !evidenceDelivery.reserve()
        ) return null
        return saved.copy(listenedMs = localListenedMs)
    }
}

internal const val LOCAL_MIN_DURATION_MS = 30_000L

internal fun qualifiesListening(durationMs: Long, listenedMs: Long, minimumDurationMs: Long = LOCAL_MIN_DURATION_MS): Boolean =
    durationMs >= minimumDurationMs && listenedMs >= minOf(durationMs / 2 + durationMs % 2, 240_000L)
