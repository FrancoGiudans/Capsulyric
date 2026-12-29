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

package com.example.islandlyrics.lyrics.source

import android.content.Context
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.runtime.service.LyricService
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.importer.LyricifyDatabaseImporter
import com.example.islandlyrics.lyrics.cache.TrackIdentityCacheStore
import com.example.islandlyrics.lyrics.online.OnlineLyricCommitCoordinator
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.online.OnlineLyricFetchSnapshotStore
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.lyrics.online.parser.OnlineLyricPresentationProcessor
import com.example.islandlyrics.lyrics.online.parser.OnlineLyricSidecarMerger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

// Keep this consistent with LyricService's metadataObserver track key.
internal fun sameLyricRequestTrack(first: LyricRepository.MediaInfo, second: LyricRepository.MediaInfo?): Boolean =
    second != null && first.packageName == second.packageName && first.title == second.title && first.artist == second.artist

/**
 * OnlineLyricSource
 *
 * Encapsulates the online-lyric-fetch path that was previously inlined in
 * LyricService.  Responsibilities:
 *  - Receive a (title, artist, packageName) trigger
 *  - Guard against fetches disabled by per-app rule
 *  - Cancel in-flight requests when the song changes
 *  - Write results to [LyricRepository] (parsedLyrics + startProgressUpdater signal)
 *
 * Thread-safety: [fetchFor] and [cancel] are safe to call from any thread.
 */
class OnlineLyricSource internal constructor(private val context: Context, private val fetcher: OnlineLyricFetcher) {
    constructor(context: Context) : this(context, OnlineLyricFetcher { !OfflineModeManager.isEnabled(context) })

    private val cacheStore = OnlineLyricCacheStore(context)
    private val commits get() = OnlineLyricCommitCoordinator.playback
    private val identityCacheStore = TrackIdentityCacheStore(context)
    private val scope      = CoroutineScope(Dispatchers.Main + Job())
    private var importedJob: Job? = null
    private var fetchJob: Job? = null
    private var reapplyJob: Job? = null

    @Volatile
    private var lastResolvedMatchedDurationMs: Long? = null

    fun isFetching(): Boolean = fetchJob?.isActive == true

    fun lastMatchedDurationMs(): Long? = lastResolvedMatchedDurationMs

    private suspend fun resolveQuery(
        packageName: String,
        fallbackTitle: String,
        fallbackArtist: String
    ): OnlineLyricCacheStore.CurrentSongCacheState? = withContext(Dispatchers.IO) {
        val rule = ParserRuleHelper.getRuleForPackage(context, packageName)
            ?: ParserRuleHelper.createDefaultRule(packageName)
        val liveMetadata = LyricRepository.getInstance().liveMetadata.value
        val metadata = if (liveMetadata?.packageName == packageName) liveMetadata else null
        if (metadata != null) {
            cacheStore.getCurrentSongState(
                mediaInfo = metadata,
                fallbackTitle = fallbackTitle,
                fallbackArtist = fallbackArtist,
                useRawMetadata = rule.useRawMetadataForOnlineMatching
            )
        } else {
            OnlineLyricCacheStore.CurrentSongCacheState(
                effectiveTitle = fallbackTitle,
                effectiveArtist = fallbackArtist,
                querySource = OnlineLyricCacheStore.QuerySource.DEFAULT_METADATA,
                matchOverride = null
            )
        }
    }

    private fun songKey(media: LyricRepository.MediaInfo) = "${media.packageName}|${media.title}|${media.artist}"

    private fun report(outcome: OnlineLyricCommitCoordinator.Outcome, found: Boolean, callback: ((Boolean) -> Unit)?) {
        when (outcome) {
            OnlineLyricCommitCoordinator.Outcome.PUBLISHED -> callback?.invoke(found)
            OnlineLyricCommitCoordinator.Outcome.ALREADY_APPLIED -> callback?.invoke(true)
            OnlineLyricCommitCoordinator.Outcome.OBSOLETE -> Unit
        }
    }

    private fun publishLyrics(
        result: OnlineLyricFetcher.LyricResult,
        rule: ParserRule,
        metadata: LyricRepository.MediaInfo?,
        apiPath: String,
        sourceLabel: String
    ): Boolean {
        val processed = OnlineLyricPresentationProcessor.prepare(context, result, rule, metadata)
        if (processed.instrumental) {
            return LyricRepository.getInstance().applyDetectedInstrumental(
                metadata?.packageName.orEmpty(), apiPath, sourceLabel,
                processed.writers, processed.productionCredits
            )
        }
        return LyricRepository.getInstance().updateParsedLyrics(
            lines = processed.lines,
            hasSyllable = result.hasSyllable,
            sourceLabel = sourceLabel,
            apiPath = apiPath,
            timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
            receiveTranslation = result.hasTranslationContent,
            receiveRomanization = result.hasRomanContent,
            writers = processed.writers
        )
    }

    fun fetchImportedFor(metadata: LyricRepository.MediaInfo, onResolve: (Boolean) -> Unit) {
        importedJob?.cancel()
        importedJob = null
        val rule = ParserRuleHelper.getRuleForPackage(context, metadata.packageName)
            ?: ParserRuleHelper.createDefaultRule(metadata.packageName)
        importedJob = scope.launch {
            val ticket = commits.ticket()
            try {
                val lookup = withContext(Dispatchers.IO) {
                    if (!cacheStore.hasImportedLyrics()) null else {
                        val state = cacheStore.getCurrentSongState(metadata, metadata.title, metadata.artist, rule.useRawMetadataForOnlineMatching)
                        val candidates = if (state.isInstrumental) emptyList() else
                            cacheStore.getImportedCandidates(metadata, state.effectiveTitle, state.effectiveArtist)
                        Triple(state, candidates, if (candidates.isEmpty()) null else
                            cacheStore.getCachedLyric(metadata, state.effectiveTitle, state.effectiveArtist))
                    }
                }
                coroutineContext.ensureActive()
                if (!sameLyricRequestTrack(metadata, LyricRepository.getInstance().liveMetadata.value)) return@launch
                val outcome = commits.background(ticket) {
                    if (lookup != null && lookup.third != null) {
                        val (state, candidates, cached) = lookup
                        val hit = checkNotNull(cached)
                        val attempts = (listOf(hit.result) + candidates).distinctBy(LyricifyDatabaseImporter::candidateKey).map { result ->
                            OnlineLyricFetcher.ProviderAttempt(result.provider, result, 0L, false, queryVariant = "lyricify_import")
                        }
                        val applied = publishLyrics(hit.result, rule, metadata, "Online Cache", "${hit.result.api} · Cache")
                        OnlineLyricFetchSnapshotStore.save(
                            OnlineLyricFetchSnapshotStore.Snapshot(
                                metadata.packageName, state.effectiveTitle, state.effectiveArtist, hit.updatedAt, hit.result,
                                attempts, false, fromCache = true, songKey = songKey(metadata)
                            ),
                            appliedToPlayback = applied
                        )
                    }
                }
                report(outcome, lookup?.third != null, onResolve)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                AppLogger.getInstance().e(TAG, "Imported lyric lookup failed: ${error.message}")
                coroutineContext.ensureActive()
                report(commits.background(ticket) {}, false, onResolve)
            }
        }
    }

    /**
     * Triggers an online lyric fetch for the given track.
     * A concurrent fetch for a previous track is cancelled automatically.
     */
    fun fetchFor(
        title: String,
        artist: String,
        packageName: String,
        forceRefresh: Boolean = false,
        onResolve: ((found: Boolean) -> Unit)? = null
    ) {
        if (OfflineModeManager.isEnabled(context)) {
            val metadata = LyricRepository.getInstance().liveMetadata.value
            if (metadata?.packageName == packageName) {
                fetchImportedFor(metadata) { onResolve?.invoke(it) }
                return
            }
            AppLogger.getInstance().i(TAG, "[$packageName] Offline mode enabled — skipped")
            cancel()
            onResolve?.invoke(false)
            return
        }

        val rule = ParserRuleHelper.getRuleForPackage(context, packageName)
                   ?: ParserRuleHelper.createDefaultRule(packageName)

        if (!rule.useOnlineLyrics) {
            AppLogger.getInstance().d(TAG, "[$packageName] Online lyrics disabled by rule — skipped")
            onResolve?.invoke(false)
            return
        }

        // Cancel any in-flight request (e.g. rapid song skips)
        fetchJob?.cancel()
        val requestedMetadata = LyricRepository.getInstance().liveMetadata.value?.takeIf { it.packageName == packageName }

        fetchJob = scope.launch {
            val ticket = commits.ticket()
            try {
                val currentSongState = resolveQuery(packageName, title, artist) ?: return@launch
                if (requestedMetadata != null && !sameLyricRequestTrack(requestedMetadata, LyricRepository.getInstance().liveMetadata.value)) return@launch
                if (currentSongState.isInstrumental) {
                    AppLogger.getInstance().i(TAG, "[$packageName] Marked instrumental — using no-lyrics state")
                    val outcome = commits.background(ticket) {
                        LyricRepository.getInstance().updateLyric("", packageName, LyricRepository.API_PATH_INSTRUMENTAL)
                        LyricRepository.getInstance().updateParsedLyrics(
                            lines = emptyList(), hasSyllable = false,
                            timelineCapability = LyricRepository.TimelineCapability.NONE
                        )
                        LyricRepository.getInstance().updateCurrentLine(null)
                    }
                    report(outcome, true, onResolve)
                    return@launch
                }
                val queryTitle = currentSongState.effectiveTitle
                val queryArtist = currentSongState.effectiveArtist
                if (queryTitle.isBlank() && queryArtist.isBlank()) {
                    AppLogger.getInstance().log(TAG, "Missing title/artist — cannot fetch")
                    onResolve?.invoke(false)
                    return@launch
                }
                // If the player's first metadata frame arrived with duration=0, wait
                // briefly inside this coroutine so a second frame carrying real
                // duration/album/mediaId is picked up atomically without race conditions.
                var metadata = LyricRepository.getInstance().liveMetadata.value
                if (metadata?.packageName == packageName && metadata.duration <= 0L) {
                    delay(180L)
                    val refreshed = LyricRepository.getInstance().liveMetadata.value
                    if (refreshed != null && sameLyricRequestTrack(metadata, refreshed)) {
                        metadata = refreshed
                    }
                }
                AppLogger.getInstance().i(TAG, "🚀 Online fetch: $queryTitle - $queryArtist [$packageName] dur=${metadata?.duration ?: 0L}")
                val cacheHit = if (!forceRefresh && metadata?.packageName == packageName) {
                    withContext(Dispatchers.IO) {
                        cacheStore.getCachedLyric(metadata, queryTitle, queryArtist)
                    }
                } else {
                    null
                }

                if (cacheHit != null) {
                    val committed = commits.background(ticket) {
                        lastResolvedMatchedDurationMs = cacheHit.result.matchedDurationMs
                        AppLogger.getInstance().i(
                            TAG,
                            "♻️ Online lyric cache hit [${cacheHit.result.api}] custom=${cacheHit.hasCustomMatch}"
                        )
                        val applied = publishLyrics(cacheHit.result, rule, metadata, "Online Cache", "${cacheHit.result.api} · Cache")
                        OnlineLyricFetchSnapshotStore.save(
                            OnlineLyricFetchSnapshotStore.Snapshot(
                                packageName = packageName,
                                queryTitle = queryTitle,
                                queryArtist = queryArtist,
                                fetchedAt = cacheHit.updatedAt,
                                bestResult = cacheHit.result,
                                attempts = listOf(
                                    OnlineLyricFetcher.ProviderAttempt(
                                        provider = cacheHit.result.provider,
                                        result = cacheHit.result,
                                        durationMs = 0L,
                                        usedCleanTitleFallback = false
                                    )
                                ),
                                usedCleanTitleFallback = false,
                                fromCache = true,
                                songKey = metadata?.let(::songKey)
                            ),
                            appliedToPlayback = applied
                        )
                    }
                    report(committed, true, onResolve)
                    return@launch
                }

                val outcome = fetcher.fetchLyrics(
                    title = queryTitle,
                    artist = queryArtist,
                    album = metadata?.album.orEmpty(),
                    durationMs = metadata?.duration ?: 0L,
                    albumArtist = metadata?.albumArtist.orEmpty(),
                    mediaId = metadata?.mediaId.orEmpty(),
                    mediaUri = metadata?.mediaUri.orEmpty(),
                    cachedAppleAliases = if (metadata != null) {
                        withContext(Dispatchers.IO) {
                            identityCacheStore.getAliases(
                                packageName = packageName,
                                title = queryTitle,
                                artist = queryArtist,
                                album = metadata.album,
                                durationMs = metadata.duration,
                                mediaId = metadata.mediaId,
                                mediaUri = metadata.mediaUri
                            )
                        }
                    } else {
                        emptyList()
                    },
                    onAppleAliasesResolved = { aliases ->
                        if (metadata != null) {
                            withContext(Dispatchers.IO) {
                                identityCacheStore.saveAliases(
                                    packageName = packageName,
                                    title = queryTitle,
                                    artist = queryArtist,
                                    album = metadata.album,
                                    durationMs = metadata.duration,
                                    mediaId = metadata.mediaId,
                                    mediaUri = metadata.mediaUri,
                                    aliases = aliases
                                )
                            }
                        }
                    },
                    providerOrderIds = if (rule.useSmartOnlineLyricSelection) {
                        OnlineLyricProvider.defaultIdsForPackage(packageName)
                    } else {
                        rule.onlineLyricProviderOrder
                    },
                    useSmartSelection = rule.useSmartOnlineLyricSelection,
                    disabledProviderIds = rule.onlineLyricDisabledProviders
                )
                val mainResult = outcome.bestResult

                // The best main lyric and the best translation/romanization
                // may come from different providers. Merge sidecars before
                // snapshotting or caching so the normal playback path keeps
                // the same cross-provider behavior as rematch.
                val result = mainResult?.let { main ->
                    OnlineLyricSidecarMerger.mergeSidecarsFromAttempts(
                        main = main,
                        attempts = outcome.attempts,
                        rule = rule,
                        targetTitle = queryTitle,
                        targetArtist = queryArtist,
                        targetAlbum = metadata?.album.orEmpty(),
                        targetDurationMs = metadata?.duration ?: 0L
                    )
                }
                val usable = result?.takeIf { !it.parsedLines.isNullOrEmpty() }
                val target = metadata?.takeIf { it.packageName == packageName }
                val committed = commits.background(
                    ticket,
                    valid = {
                        val current = LyricRepository.getInstance().liveMetadata.value
                        if (current?.packageName != packageName || (target != null && !sameLyricRequestTrack(target, current))) false
                        else {
                            val state = resolveQuery(packageName, current.title, current.artist)
                            state != null && !state.isInstrumental && state.effectiveTitle == queryTitle && state.effectiveArtist == queryArtist
                        }
                    },
                    save = {
                        if (usable != null && target != null) {
                            val cacheResult = if (usable.translationReference != null) usable else
                                usable.copy(parsedLines = OnlineLyricSidecarMerger.withSidecars(usable, rule, filterInfoLines = false))
                            withContext(Dispatchers.IO) { cacheStore.saveLyricResult(target, queryTitle, queryArtist, cacheResult) }
                        }
                    }
                ) {
                    lastResolvedMatchedDurationMs = usable?.matchedDurationMs
                    val applied = usable != null && publishLyrics(usable, rule, target, "Online API", usable.api)
                    OnlineLyricFetchSnapshotStore.save(
                        OnlineLyricFetchSnapshotStore.Snapshot(
                            packageName, queryTitle, queryArtist, System.currentTimeMillis(), usable, outcome.attempts,
                            outcome.usedCleanTitleFallback, songKey = target?.let(::songKey)
                        ),
                        appliedToPlayback = applied
                    )
                }
                report(committed, usable != null, onResolve)
            } catch (e: kotlinx.coroutines.CancellationException) {
                AppLogger.getInstance().d(TAG, "Online fetch cancelled (song changed)")
            } catch (e: Exception) {
                AppLogger.getInstance().e(TAG, "Online fetch error: ${e.message}")
                coroutineContext.ensureActive()
                report(commits.background(ticket) {}, false, onResolve)
            }
        }
    }

    /**
     * Re-runs presentation post-processing (info-line filtering + duet alignment)
     * on the currently playing online track from the in-memory snapshot or lossless cache,
     * so toggling settings takes effect immediately without network requests.
     */
    fun reapplyForCurrentTrack() {
        val repo = LyricRepository.getInstance()
        val metadata = repo.liveMetadata.value ?: return
        val currentParsed = repo.liveParsedLyrics.value ?: return
        if (currentParsed.apiPath != "Online API" && currentParsed.apiPath != "Online Cache") return

        val rule = ParserRuleHelper.getRuleForPackage(context, metadata.packageName)
            ?: ParserRuleHelper.createDefaultRule(metadata.packageName)

        reapplyJob?.cancel()
        reapplyJob = scope.launch {
            val ticket = commits.ticket()
            try {
                val songState = resolveQuery(metadata.packageName, metadata.title, metadata.artist) ?: return@launch
                if (songState.isInstrumental) return@launch
                val queryTitle = songState.effectiveTitle
                val queryArtist = songState.effectiveArtist

                val snapshotResult = OnlineLyricFetchSnapshotStore.appliedFor(songKey(metadata))?.bestResult
                val rawResult = snapshotResult ?: withContext(Dispatchers.IO) {
                    cacheStore.getCachedLyric(metadata, queryTitle, queryArtist)?.result
                } ?: return@launch

                coroutineContext.ensureActive()
                if (!sameLyricRequestTrack(metadata, repo.liveMetadata.value)) return@launch

                commits.background(ticket, reapply = true) {
                    val apiPath = currentParsed.apiPath
                    val processed = OnlineLyricPresentationProcessor.prepare(context, rawResult, rule, metadata)
                    if (processed.instrumental) {
                        repo.applyDetectedInstrumental(
                            metadata.packageName, apiPath, currentParsed.sourceLabel,
                            processed.writers, processed.productionCredits
                        )
                        return@background
                    }
                    val accepted = repo.updateParsedLyrics(
                        lines = processed.lines,
                        hasSyllable = rawResult.hasSyllable,
                        sourceLabel = currentParsed.sourceLabel ?: rawResult.api,
                        apiPath = apiPath,
                        timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
                        receiveTranslation = rawResult.hasTranslationContent,
                        receiveRomanization = rawResult.hasRomanContent,
                        writers = processed.writers
                    )
                    if (accepted) {
                        if (repo.liveLyric.value?.apiPath == LyricRepository.API_PATH_DETECTED_INSTRUMENTAL) {
                            repo.updateLyric("", metadata.packageName, "System")
                        }
                        val position = repo.liveProgress.value?.position
                        if (position != null) {
                            val activeLine = processed.lines.firstOrNull { position >= it.startTime && position < it.endTime }
                            repo.updateCurrentLine(activeLine)
                            if (activeLine != null) {
                                val appLabel = ParserRuleHelper.getAppNameForPackage(context, metadata.packageName)
                                repo.updateLyric(
                                    lyric = activeLine.text,
                                    app = appLabel,
                                    apiPath = apiPath,
                                    translation = activeLine.translation,
                                    roma = activeLine.roma,
                                    receiveTranslation = rawResult.hasTranslationContent,
                                    receiveRomanization = rawResult.hasRomanContent
                                )
                            }
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                AppLogger.getInstance().e(TAG, "Reapply online lyrics failed: ${e.message}")
            }
        }
    }

    /** Cancel any in-flight fetch immediately (call on song change or service stop). */
    fun cancel() {
        importedJob?.cancel()
        importedJob = null
        fetchJob?.cancel()
        fetchJob = null
        reapplyJob?.cancel()
        reapplyJob = null
    }

    companion object {
        private const val TAG = "OnlineLyricSource"
    }
}

