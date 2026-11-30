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
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.importer.LyricifyDatabaseImporter
import com.example.islandlyrics.lyrics.cache.TrackIdentityCacheStore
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
class OnlineLyricSource(private val context: Context) {

    private val fetcher    = OnlineLyricFetcher(networkAllowed = { !OfflineModeManager.isEnabled(context) })
    private val cacheStore = OnlineLyricCacheStore(context)
    private val identityCacheStore = TrackIdentityCacheStore(context)
    private val scope      = CoroutineScope(Dispatchers.Main + Job())
    private var importedJob: Job? = null
    private var fetchJob: Job? = null
    private var reapplyJob: Job? = null

    // Track the last request so we can discard stale results
    private var pendingTitle  = ""
    private var pendingArtist = ""
    private var pendingPackageName = ""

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

    fun fetchImportedFor(metadata: LyricRepository.MediaInfo, onResolve: (Boolean) -> Unit) {
        importedJob?.cancel()
        importedJob = null
        val rule = ParserRuleHelper.getRuleForPackage(context, metadata.packageName)
            ?: ParserRuleHelper.createDefaultRule(metadata.packageName)
        importedJob = scope.launch {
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
                if (lookup == null) { onResolve(false); return@launch }
                val (state, candidates, hit) = lookup
                if (hit == null) { onResolve(false); return@launch }
                val attempts = (listOf(hit.result) + candidates).distinctBy(LyricifyDatabaseImporter::candidateKey).map { result ->
                    OnlineLyricFetcher.ProviderAttempt(result.provider, result, 0L, false, queryVariant = "lyricify_import")
                }
                OnlineLyricFetchSnapshotStore.save(OnlineLyricFetchSnapshotStore.Snapshot(
                    packageName = metadata.packageName, queryTitle = state.effectiveTitle, queryArtist = state.effectiveArtist,
                    fetchedAt = hit.updatedAt, bestResult = hit.result, attempts = attempts,
                    usedCleanTitleFallback = false, fromCache = true
                ))
                val processed = OnlineLyricPresentationProcessor.prepare(context, hit.result, rule, metadata)
                LyricRepository.getInstance().updateParsedLyrics(
                    lines = processed.lines, hasSyllable = hit.result.hasSyllable,
                    sourceLabel = "${hit.result.api} · Cache", apiPath = "Online Cache",
                    timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
                    writers = processed.writers
                )
                onResolve(true)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                AppLogger.getInstance().e(TAG, "Imported lyric lookup failed: ${error.message}")
                coroutineContext.ensureActive()
                if (sameLyricRequestTrack(metadata, LyricRepository.getInstance().liveMetadata.value)) onResolve(false)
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
            try {
                val currentSongState = resolveQuery(packageName, title, artist) ?: return@launch
                if (requestedMetadata != null && !sameLyricRequestTrack(requestedMetadata, LyricRepository.getInstance().liveMetadata.value)) return@launch
                if (currentSongState.isInstrumental) {
                    AppLogger.getInstance().i(TAG, "[$packageName] Marked instrumental — using no-lyrics state")
                    LyricRepository.getInstance().updateLyric("", packageName, LyricRepository.API_PATH_INSTRUMENTAL)
                    LyricRepository.getInstance().updateParsedLyrics(
                        lines = emptyList(), hasSyllable = false,
                        timelineCapability = LyricRepository.TimelineCapability.NONE
                    )
                    LyricRepository.getInstance().updateCurrentLine(null)
                    onResolve?.invoke(true)
                    return@launch
                }
                val queryTitle = currentSongState.effectiveTitle
                val queryArtist = currentSongState.effectiveArtist
                if (queryTitle.isBlank() && queryArtist.isBlank()) {
                    AppLogger.getInstance().log(TAG, "Missing title/artist — cannot fetch")
                    onResolve?.invoke(false)
                    return@launch
                }
                pendingTitle = queryTitle
                pendingArtist = queryArtist
                pendingPackageName = packageName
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
                    lastResolvedMatchedDurationMs = cacheHit.result.matchedDurationMs
                    AppLogger.getInstance().i(
                        TAG,
                        "♻️ Online lyric cache hit [${cacheHit.result.api}] custom=${cacheHit.hasCustomMatch}"
                    )
                    val processed = OnlineLyricPresentationProcessor.prepare(context, cacheHit.result, rule, metadata)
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
                            fromCache = true
                        )
                    )
                    LyricRepository.getInstance().updateParsedLyrics(
                        lines = processed.lines,
                        hasSyllable = cacheHit.result.hasSyllable,
                        sourceLabel = "${cacheHit.result.api} · Cache",
                        apiPath = "Online Cache",
                        timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
                        writers = processed.writers
                    )
                    onResolve?.invoke(true)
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

                // Staleness check: ensure the song hasn't changed while we were fetching
                val current = LyricRepository.getInstance().liveMetadata.value
                val currentQuery = if (current?.packageName == pendingPackageName) {
                    resolveQuery(current.packageName, current.title, current.artist)
                } else {
                    null
                }
                if (currentQuery?.isInstrumental == true) {
                    AppLogger.getInstance().i(TAG, "⚠️ Stale fetch discarded (track is marked instrumental)")
                    return@launch
                }
                if (currentQuery?.effectiveTitle != pendingTitle || currentQuery.effectiveArtist != pendingArtist) {
                    AppLogger.getInstance().i(TAG,
                        "⚠️ Stale fetch discarded (song changed). Expected: $pendingTitle")
                    return@launch
                }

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
                lastResolvedMatchedDurationMs = result?.matchedDurationMs

                // 进程内抓取快照：保留所有源的 attempts 与最佳结果，供在线歌词重匹配页直接填充
                OnlineLyricFetchSnapshotStore.save(
                    OnlineLyricFetchSnapshotStore.Snapshot(
                        packageName = packageName,
                        queryTitle = queryTitle,
                        queryArtist = queryArtist,
                        fetchedAt = System.currentTimeMillis(),
                        bestResult = result,
                        attempts = outcome.attempts,
                        usedCleanTitleFallback = outcome.usedCleanTitleFallback
                    )
                )

                if (result != null &&
                    result.parsedLines != null &&
                    result.parsedLines.isNotEmpty())
                {
                    // Save raw unfiltered parsed lines to cache so toggling info-line filtering
                    // or duet alignment later can reprocess losslessly without re-fetching.
                    val cacheResult = if (result.translationReference != null) result else {
                        result.copy(parsedLines = OnlineLyricSidecarMerger.withSidecars(result, rule, filterInfoLines = false))
                    }
                    val currentMetadata = LyricRepository.getInstance().liveMetadata.value
                    if (currentMetadata?.packageName == packageName) {
                        withContext(Dispatchers.IO) {
                            cacheStore.saveLyricResult(
                                mediaInfo = currentMetadata,
                                queryTitle = queryTitle,
                                queryArtist = queryArtist,
                                result = cacheResult
                            )
                        }
                    }
                    val processed = OnlineLyricPresentationProcessor.prepare(context, result, rule, currentMetadata)
                    AppLogger.getInstance().i(TAG,
                        "✅ Online fetch OK [${result.api}] syllable=${result.hasSyllable} filtered=${processed.removedInfoLineCount} writers=${processed.writers.size} fallback=${outcome.usedCleanTitleFallback}")
                    LyricRepository.getInstance()
                        .updateParsedLyrics(
                            lines = processed.lines,
                            hasSyllable = result.hasSyllable,
                            sourceLabel = result.api,
                            apiPath = "Online API",
                            timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
                            writers = processed.writers
                        )
                    onResolve?.invoke(true)
                } else {
                    AppLogger.getInstance().i(TAG, "Online fetch: no usable result")
                    onResolve?.invoke(false)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                AppLogger.getInstance().d(TAG, "Online fetch cancelled (song changed)")
            } catch (e: Exception) {
                AppLogger.getInstance().e(TAG, "Online fetch error: ${e.message}")
                onResolve?.invoke(false)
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
            try {
                val songState = resolveQuery(metadata.packageName, metadata.title, metadata.artist) ?: return@launch
                if (songState.isInstrumental) return@launch
                val queryTitle = songState.effectiveTitle
                val queryArtist = songState.effectiveArtist

                val snapshotResult = OnlineLyricFetchSnapshotStore.get(
                    packageName = metadata.packageName,
                    queryTitle = queryTitle,
                    queryArtist = queryArtist
                )?.bestResult
                val rawResult = snapshotResult ?: withContext(Dispatchers.IO) {
                    cacheStore.getCachedLyric(metadata, queryTitle, queryArtist)?.result
                } ?: return@launch

                coroutineContext.ensureActive()
                if (!sameLyricRequestTrack(metadata, repo.liveMetadata.value)) return@launch

                val apiPath = currentParsed.apiPath
                val processed = OnlineLyricPresentationProcessor.prepare(context, rawResult, rule, metadata)
                val accepted = repo.updateParsedLyrics(
                    lines = processed.lines,
                    hasSyllable = rawResult.hasSyllable,
                    sourceLabel = currentParsed.sourceLabel ?: rawResult.api,
                    apiPath = apiPath,
                    timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
                    writers = processed.writers
                )
                if (accepted) {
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
                                receiveTranslation = currentParsed.receiveTranslation,
                                receiveRomanization = currentParsed.receiveRomanization
                            )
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

