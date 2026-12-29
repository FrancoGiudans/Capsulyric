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

package com.example.islandlyrics.feature.onlinelyricdebug

import android.app.Application
import android.text.format.DateUtils
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.online.OnlineLyricFetchSnapshotStore
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore.QuerySource
import com.example.islandlyrics.lyrics.importer.LyricifyDatabaseImporter
import com.example.islandlyrics.lyrics.online.parser.OnlineLyricSidecarMerger
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import com.example.islandlyrics.lyrics.online.OnlineLyricCommitCoordinator
import com.example.islandlyrics.lyrics.online.OnlineLyricCommitCoordinator.MainSelectionUpdate
import com.example.islandlyrics.lyrics.online.OnlineLyricFetchSnapshotStore.Selection
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricResult
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.ProviderAttempt
import com.example.islandlyrics.lyrics.online.provider.AppleMusicIsrc
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.islandlyrics.R

internal fun trackIdSongKey(mediaInfo: LyricRepository.MediaInfo?): String? =
    mediaInfo?.let { "${it.packageName}|${it.title}|${it.artist}" }

internal fun retainTrackIdAttempt(
    attempts: List<OnlineLyricFetcher.ProviderAttempt>,
    attempt: OnlineLyricFetcher.ProviderAttempt
): List<OnlineLyricFetcher.ProviderAttempt> = attempts.filterNot {
    it.queryVariant == "track_id" && it.provider == attempt.provider &&
        it.result?.providerTrackId == attempt.result?.providerTrackId
} + attempt

internal fun sameCandidate(a: LyricResult?, b: LyricResult?): Boolean =
    a != null && b != null && (a === b || LyricifyDatabaseImporter.candidateKey(a) == LyricifyDatabaseImporter.candidateKey(b))

internal fun preferredProviderAttempt(
    attempts: List<OnlineLyricFetcher.ProviderAttempt>,
    selectedResult: OnlineLyricFetcher.LyricResult?
): OnlineLyricFetcher.ProviderAttempt? =
    attempts.firstOrNull { sameCandidate(it.result, selectedResult) }
        ?: attempts.lastOrNull { it.queryVariant == "track_id" }
        ?: attempts.maxByOrNull { it.result?.score ?: Int.MIN_VALUE }

internal fun restoredMainResult(
    snapshot: OnlineLyricFetchSnapshotStore.Snapshot,
    cachedResult: OnlineLyricFetcher.LyricResult?
): OnlineLyricFetcher.LyricResult? =
    if (snapshot.selection != null) snapshot.bestResult else cachedResult ?: snapshot.bestResult

class OnlineLyricDebugViewModel internal constructor(
    application: Application, private val fetcher: OnlineLyricFetcher
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, OnlineLyricFetcher { !OfflineModeManager.isEnabled(application) })

    enum class ResultRole {
        MAIN,
        TRANSLATION,
        ROMANIZATION
    }

    private val repo = LyricRepository.getInstance()
    private val appContext = application.applicationContext
    private val cacheStore = OnlineLyricCacheStore(application)

    private val _isFetching = MutableLiveData(false)
    val isFetching: LiveData<Boolean> = _isFetching

    private val _isApplyingSelection = MutableLiveData(false)
    val isApplyingSelection: LiveData<Boolean> = _isApplyingSelection
    private val commits = OnlineLyricCommitCoordinator.playback
    private var playback = commits.ticket()
    private var page = commits.page
    private var searchJob: Job? = null
    private var applyJob: Job? = null
    private var hydrateJob: Job? = null
    private var userSelectedDuringSearch = false
    private var selectedAttempts = emptyList<ProviderAttempt>()
    private val _availableMain = MutableLiveData<LyricResult?>(null)
    val availableMain: LiveData<LyricResult?> = _availableMain

    private val _error = MutableLiveData<String?>(null)
    val error: LiveData<String?> = _error

    private val _providerOrder = MutableLiveData(OnlineLyricProvider.defaultOrder())
    val providerOrder: LiveData<List<OnlineLyricProvider>> = _providerOrder
    private val _useSmartSelection = MutableLiveData(true)
    val useSmartSelection: LiveData<Boolean> = _useSmartSelection

    private val _attempts = MutableLiveData<List<OnlineLyricFetcher.ProviderAttempt>>(emptyList())
    val attempts: LiveData<List<OnlineLyricFetcher.ProviderAttempt>> = _attempts

    private val _selectedResult = MutableLiveData<OnlineLyricFetcher.LyricResult?>(null)
    val selectedResult: LiveData<OnlineLyricFetcher.LyricResult?> = _selectedResult

    private val _isCurrentSelectionFromCache = MutableLiveData(false)
    val isCurrentSelectionFromCache: LiveData<Boolean> = _isCurrentSelectionFromCache

    private val _selectedMainResult = MutableLiveData<OnlineLyricFetcher.LyricResult?>(null)
    val selectedMainResult: LiveData<OnlineLyricFetcher.LyricResult?> = _selectedMainResult

    private val _selectedTranslationResult = MutableLiveData<OnlineLyricFetcher.LyricResult?>(null)
    val selectedTranslationResult: LiveData<OnlineLyricFetcher.LyricResult?> = _selectedTranslationResult

    private val _selectedRomanResult = MutableLiveData<OnlineLyricFetcher.LyricResult?>(null)
    val selectedRomanResult: LiveData<OnlineLyricFetcher.LyricResult?> = _selectedRomanResult

    private var translationDisabledByUser = false
    private var romanDisabledByUser = false

    private val _usedCleanTitleFallback = MutableLiveData(false)
    val usedCleanTitleFallback: LiveData<Boolean> = _usedCleanTitleFallback
    private var hydratedSnapshotKey: String? = null

    data class AttemptPreview(val role: ResultRole, val attempt: ProviderAttempt, val page: Long)
    private val _dialogAttempt = MutableLiveData<AttemptPreview?>(null)
    val dialogAttempt: LiveData<AttemptPreview?> = _dialogAttempt

    data class TrackIdPreview(
        val mediaInfo: LyricRepository.MediaInfo,
        val attempt: ProviderAttempt,
        val page: Long,
        val query: Pair<String, String>
    )

    private val _trackIdPreview = MutableLiveData<TrackIdPreview?>(null)
    val trackIdPreview: LiveData<TrackIdPreview?> = _trackIdPreview
    private val _trackIdError = MutableLiveData<String?>(null)
    val trackIdError: LiveData<String?> = _trackIdError
    private var trackIdJob: Job? = null
    private data class SearchQuery(
        val terms: Pair<String, String>,
        val appliedTerms: Pair<String, String> = terms,
        val pendingOverride: Pair<String, String>? = null,
        val replacesInstrumental: Boolean = false
    )

    private var searchQuery: SearchQuery? = null

    private fun overrideTerms(media: LyricRepository.MediaInfo, override: Pair<String, String>) =
        override.first.ifBlank { media.rawTitle.ifBlank { media.title } } to
            override.second.ifBlank { media.rawArtist.ifBlank { media.artist } }

    private fun SearchQuery.matches(state: OnlineLyricCacheStore.CurrentSongCacheState, media: LyricRepository.MediaInfo) =
        state.isInstrumental == replacesInstrumental && !state.isAlbumInstrumental &&
            (state.effectiveTitle to state.effectiveArtist) == appliedTerms &&
            (pendingOverride == null || overrideTerms(media, pendingOverride) == terms)

    private val _customMatchTitle = MutableLiveData("")
    val customMatchTitle: LiveData<String> = _customMatchTitle

    private val _customMatchArtist = MutableLiveData("")
    val customMatchArtist: LiveData<String> = _customMatchArtist

    private val _effectiveQuery = MutableLiveData("" to "")
    val effectiveQuery: LiveData<Pair<String, String>> = _effectiveQuery

    private val _querySourceLabel = MutableLiveData("")
    val querySourceLabel: LiveData<String> = _querySourceLabel

    private val _cacheStatus = MutableLiveData<String?>(null)
    val cacheStatus: LiveData<String?> = _cacheStatus

    private val _isInstrumental = MutableLiveData(false)
    val isInstrumental: LiveData<Boolean> = _isInstrumental

    private val _isAlbumInstrumental = MutableLiveData(false)
    val isAlbumInstrumental: LiveData<Boolean> = _isAlbumInstrumental

    val liveMetadata = repo.liveMetadata
    val liveLyric = repo.liveLyric
    val liveProgress = repo.liveProgress
    val liveAlbumArt = repo.liveAlbumArt
    val liveParsedLyrics = repo.liveParsedLyrics
    val isPlaying = repo.isPlaying
    private fun s(id: Int, vararg args: Any): String = getApplication<Application>().getString(id, *args)

    fun parsedLyricsText(lines: List<OnlineLyricFetcher.LyricLine>?): String {
        val lyricLines = lines.orEmpty()
            .map { it.text.trim() }
            .filter { it.isNotBlank() }
        return lyricLines.filterIndexed { index, text ->
            index == 0 || text != lyricLines[index - 1]
        }.joinToString("\n")
    }

    fun resultLyricsText(result: OnlineLyricFetcher.LyricResult?): String {
        val parsed = parsedLyricsText(result?.parsedLines)
        return parsed.ifBlank { visibleLyricText(result?.lyrics) }
    }

    fun resultTranslationText(result: OnlineLyricFetcher.LyricResult?): String {
        return sidecarLyricsText(result?.translationLyrics)
    }

    fun resultRomanText(result: OnlineLyricFetcher.LyricResult?): String {
        return sidecarLyricsText(result?.romanLyrics)
    }

    private fun sidecarLyricsText(content: String?): String {
        return visibleLyricText(content)
    }

    private fun visibleLyricText(content: String?): String {
        if (content.isNullOrBlank()) return ""
        val lineTimestampRegex = Regex("""\[\d{1,2}:\d{2}(?:\.\d{1,3})?]""")
        val qrcHeaderRegex = Regex("""\[\d+,\d+]""")
        val wordTokenRegex = Regex("""(?:<|\()\d+,\d+(?:,\d+)?(?:>|\))""")
        val lines = content
            .lineSequence()
            .map { rawLine ->
                rawLine
                    .replace(lineTimestampRegex, "")
                    .replace(qrcHeaderRegex, "")
                    .replace(wordTokenRegex, "")
                    .trim()
            }
            .filter { it.isNotBlank() }
            .toList()
        return lines
            .filterIndexed { index, text ->
                index == 0 || text != lines[index - 1]
            }
            .joinToString("\n")
    }

    private fun findCurrentLine(
        lines: List<OnlineLyricFetcher.LyricLine>,
        position: Long
    ): OnlineLyricFetcher.LyricLine? {
        return lines.firstOrNull { position >= it.startTime && position < it.endTime }
    }

    private fun findFallbackLine(
        lines: List<OnlineLyricFetcher.LyricLine>,
        position: Long
    ): OnlineLyricFetcher.LyricLine? {
        return lines.lastOrNull { it.startTime <= position }
    }

    fun canUseAttemptForRole(
        attempt: OnlineLyricFetcher.ProviderAttempt,
        role: ResultRole
    ): Boolean {
        val result = attempt.result ?: return false
        return canUseResultForRole(result, role)
    }

    fun canUseResultForRole(
        result: OnlineLyricFetcher.LyricResult?,
        role: ResultRole
    ): Boolean {
        if (result == null || result.error != null) return false
        return when (role) {
            ResultRole.MAIN -> isUsableMainResult(result)
            ResultRole.TRANSLATION -> resultTranslationText(result).isNotBlank()
            ResultRole.ROMANIZATION -> resultRomanText(result).isNotBlank()
        }
    }

    private fun isUsableMainResult(result: OnlineLyricFetcher.LyricResult): Boolean {
        return !result.parsedLines.isNullOrEmpty() &&
            parsedLyricsText(result.parsedLines).isNotBlank()
    }

    /** Collapses diagnostic query variants into one best visible result per provider. */
    fun groupAttemptsByProvider(
        attempts: List<OnlineLyricFetcher.ProviderAttempt>,
        role: ResultRole,
        selectedResult: OnlineLyricFetcher.LyricResult?
    ): List<OnlineLyricFetcher.ProviderAttempt> {
        val (imported, online) = attempts.filter { canUseAttemptForRole(it, role) }
            .partition { it.queryVariant == "lyricify_import" }
        val order = if (_useSmartSelection.value == true) OnlineLyricProvider.defaultOrderForPackage(liveMetadata.value?.packageName)
            else _providerOrder.value.orEmpty()
        return (imported + online
            .groupBy { it.provider }
            .values
            .mapNotNull { providerAttempts ->
                preferredProviderAttempt(providerAttempts, selectedResult)
            }.sortedBy { order.indexOf(it.provider) }).distinctBy { it.result?.let(LyricifyDatabaseImporter::candidateKey) }
    }

    private suspend fun importedAttempts(
        mediaInfo: LyricRepository.MediaInfo, title: String, artist: String
    ): List<OnlineLyricFetcher.ProviderAttempt> = withContext(Dispatchers.IO) {
        cacheStore.getImportedCandidates(mediaInfo, title, artist).map {
            OnlineLyricFetcher.ProviderAttempt(it.provider, it, 0L, false, queryVariant = "lyricify_import")
        }
    }

    private fun selectBestSidecarResult(
        attempts: List<OnlineLyricFetcher.ProviderAttempt>,
        preferredMain: OnlineLyricFetcher.LyricResult?,
        role: ResultRole,
        targetTitle: String,
        targetArtist: String,
        targetAlbum: String = "",
        targetDurationMs: Long = 0L
    ): OnlineLyricFetcher.LyricResult? {
        val kind = when (role) {
            ResultRole.TRANSLATION -> OnlineLyricSidecarMerger.SidecarKind.TRANSLATION
            ResultRole.ROMANIZATION -> OnlineLyricSidecarMerger.SidecarKind.ROMANIZATION
            ResultRole.MAIN -> return preferredMain
        }
        // 与自动抓取路径共用同一套严格 sidecar 身份校验（含专辑/时长/版本冲突防护）
        return OnlineLyricSidecarMerger.selectBestSidecarSource(
            attempts = attempts,
            preferredMain = preferredMain,
            kind = kind,
            targetTitle = targetTitle,
            targetArtist = targetArtist,
            targetAlbum = targetAlbum,
            targetDurationMs = targetDurationMs
        )
    }

    private fun buildCombinedResult(
        mainResult: OnlineLyricFetcher.LyricResult,
        translationResult: OnlineLyricFetcher.LyricResult?,
        romanResult: OnlineLyricFetcher.LyricResult?
    ): OnlineLyricFetcher.LyricResult {
        return OnlineLyricSidecarMerger.combineSidecars(
            main = mainResult,
            translationSource = translationResult?.takeIf { resultTranslationText(it).isNotBlank() },
            romanSource = romanResult?.takeIf { resultRomanText(it).isNotBlank() },
            api = buildCombinedApiLabel(mainResult, translationResult, romanResult),
        )
    }

    private fun buildCombinedApiLabel(
        mainResult: OnlineLyricFetcher.LyricResult,
        translationResult: OnlineLyricFetcher.LyricResult?,
        romanResult: OnlineLyricFetcher.LyricResult?
    ): String {
        val sidecars = buildList {
            if (translationResult != null && translationResult.api != mainResult.api) {
                add("T:${translationResult.api}")
            }
            if (romanResult != null && romanResult.api != mainResult.api) {
                add("R:${romanResult.api}")
            }
        }
        return if (sidecars.isEmpty()) {
            mainResult.api
        } else {
            "${mainResult.api} + ${sidecars.joinToString(" + ")}"
        }
    }

    private fun setSelectionState(
        mainResult: OnlineLyricFetcher.LyricResult?,
        translationResult: OnlineLyricFetcher.LyricResult?,
        romanResult: OnlineLyricFetcher.LyricResult?,
        fromCache: Boolean = false
    ): OnlineLyricFetcher.LyricResult? {
        val visibleTranslationResult = translationResult
            ?.takeIf { canUseResultForRole(it, ResultRole.TRANSLATION) }
        val visibleRomanResult = romanResult
            ?.takeIf { canUseResultForRole(it, ResultRole.ROMANIZATION) }
        _selectedMainResult.value = mainResult
        _selectedTranslationResult.value = visibleTranslationResult
        _selectedRomanResult.value = visibleRomanResult
        _isCurrentSelectionFromCache.value = fromCache && mainResult != null
        val combined = mainResult?.let {
            buildCombinedResult(
                mainResult = it,
                translationResult = visibleTranslationResult,
                romanResult = visibleRomanResult
            )
        }
        _selectedResult.value = combined
        return combined
    }

    private fun clearSelectionState() {
        _selectedResult.value = null
        _isCurrentSelectionFromCache.value = false
        _selectedMainResult.value = null
        _selectedTranslationResult.value = null
        _selectedRomanResult.value = null
        translationDisabledByUser = false
        romanDisabledByUser = false
    }

    private fun applyResultToRepository(
        mediaInfo: LyricRepository.MediaInfo,
        result: OnlineLyricFetcher.LyricResult,
        apiPath: String = "Online API"
    ): Boolean {
        val rule = ParserRuleHelper.getRuleForPackage(getApplication(), mediaInfo.packageName)
            ?: ParserRuleHelper.createDefaultRule(mediaInfo.packageName)
        val processed = com.example.islandlyrics.lyrics.online.parser.OnlineLyricPresentationProcessor.prepare(
            context = getApplication(),
            result = result,
            rule = rule,
            mediaInfo = mediaInfo
        )
        if (processed.instrumental) {
            return repo.applyDetectedInstrumental(
                mediaInfo.packageName, apiPath, result.api, processed.writers, processed.productionCredits
            )
        }
        val lines = processed.lines
        val accepted = repo.updateParsedLyrics(
            lines = lines,
            hasSyllable = result.hasSyllable,
            sourceLabel = result.api,
            apiPath = apiPath,
            timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
            receiveTranslation = result.hasTranslationContent,
            receiveRomanization = result.hasRomanContent,
            writers = processed.writers
        )
        if (!accepted) return false

        val appLabel = ParserRuleHelper.getAppNameForPackage(getApplication(), mediaInfo.packageName)
        val position = liveProgress.value?.position ?: 0L
        val currentLine = findCurrentLine(lines, position)
        repo.updateCurrentLine(currentLine)
        val displayLine = currentLine ?: findFallbackLine(lines, position)
        repo.updateLyric(
            lyric = displayLine?.text.orEmpty(),
            app = appLabel,
            apiPath = apiPath,
            translation = displayLine?.translation,
            roma = displayLine?.roma,
            receiveTranslation = result.hasTranslationContent,
            receiveRomanization = result.hasRomanContent
        )
        AppLogger.getInstance().d(
            "OnlineLyricDebug",
            "Applied ${result.api}: lines=${lines.size}, translation=${displayLine?.translation != null}, roma=${displayLine?.roma != null}"
        )
        return true
    }

    private fun applyNoLyricsState(mediaInfo: LyricRepository.MediaInfo) {
        repo.updateLyric("", mediaInfo.packageName, LyricRepository.API_PATH_INSTRUMENTAL)
        repo.updateParsedLyrics(
            lines = emptyList(),
            hasSyllable = false,
            timelineCapability = LyricRepository.TimelineCapability.NONE
        )
        repo.updateCurrentLine(null)
        clearSelectionState()
        _attempts.value = emptyList()
    }

    private fun ownsPage(id: Long) = page == id && commits.page == id && commits.samePlayback(playback)

    private fun currentSelection(): Selection? = _selectedMainResult.value?.let {
        Selection(it, _selectedTranslationResult.value, _selectedRomanResult.value, translationDisabledByUser, romanDisabledByUser)
    }

    private fun showSelection(selection: Selection, combined: LyricResult, updateAvailableMain: Boolean = true) {
        _selectedMainResult.value = selection.main
        _selectedTranslationResult.value = selection.translation
        _selectedRomanResult.value = selection.roman
        translationDisabledByUser = selection.translationCleared
        romanDisabledByUser = selection.romanCleared
        _isCurrentSelectionFromCache.value = false
        _selectedResult.value = combined
        if (updateAvailableMain) _availableMain.value = selection.main
    }

    private fun showQuery(query: Pair<String, String>, source: QuerySource) {
        _effectiveQuery.value = query
        _querySourceLabel.value = when (source) {
            QuerySource.CUSTOM_OVERRIDE -> s(R.string.online_lyric_debug_query_source_custom)
            QuerySource.RAW_METADATA -> s(R.string.online_lyric_debug_query_source_raw)
            QuerySource.DEFAULT_METADATA -> s(R.string.online_lyric_debug_query_source_default)
        }
    }

    /** Caller holds the shared commit mutex. Once persistence starts, finish the accepted selection. */
    private suspend fun persistSelection(
        id: Long, media: LyricRepository.MediaInfo, query: SearchQuery,
        selection: Selection, mainUpdate: MainSelectionUpdate, idAttempt: ProviderAttempt? = null
    ) {
        val combined = buildCombinedResult(selection.main, selection.translation, selection.roman)
            .withoutClearedSidecars(selection.translationCleared, selection.romanCleared)
        val (title, artist) = query.terms
        val songKey = trackIdSongKey(media)
        val usesCurrentCandidates = searchQuery?.terms == query.terms
        val appliedSnapshot = if (usesCurrentCandidates) null else
            OnlineLyricFetchSnapshotStore.get(media.packageName, title, artist, songKey)
        val capturedAttempts = if (usesCurrentCandidates) _attempts.value.orEmpty() else appliedSnapshot?.attempts.orEmpty()
        val chosen = capturedAttempts.filter { attempt ->
            listOf(selection.main, selection.translation, selection.roman).any { sameCandidate(it, attempt.result) }
        }
        val retained = OnlineLyricFetchSnapshotStore.getTrackId(songKey)?.attempts.orEmpty()
        withContext(NonCancellable) {
            withContext(Dispatchers.IO) { cacheStore.saveLyricResult(media, title, artist, combined, query.pendingOverride) }
            if (commits.page != id) return@withContext
            commits.pageApplied(mainUpdate)
            val latestAttempts = if (usesCurrentCandidates && ownsPage(id)) _attempts.value.orEmpty() else capturedAttempts
            var attempts = retained.fold(latestAttempts, ::retainTrackIdAttempt)
            if (idAttempt != null) attempts = retainTrackIdAttempt(attempts, idAttempt)
            val usedCleanTitleFallback = if (usesCurrentCandidates) _usedCleanTitleFallback.value == true
                else appliedSnapshot?.usedCleanTitleFallback == true
            val applied = applyResultToRepository(media, combined)
            OnlineLyricFetchSnapshotStore.save(
                OnlineLyricFetchSnapshotStore.Snapshot(
                    media.packageName, title, artist, System.currentTimeMillis(), combined, attempts,
                    usedCleanTitleFallback, songKey = songKey, selection = selection
                ),
                appliedToPlayback = applied
            )
            if (ownsPage(id)) {
                hydratedSnapshotKey = OnlineLyricFetchSnapshotStore.buildKey(media.packageName, title, artist)
                if (query.pendingOverride != null || idAttempt != null) searchQuery = SearchQuery(query.terms)
                if (query.replacesInstrumental) _isInstrumental.value = false
                val updatesCurrentCandidates = usesCurrentCandidates || idAttempt != null
                if (updatesCurrentCandidates) {
                    _attempts.value = attempts
                    _usedCleanTitleFallback.value = usedCleanTitleFallback
                }
                showSelection(selection, combined, updateAvailableMain = updatesCurrentCandidates)
                if (mainUpdate == MainSelectionUpdate.MANUAL && updatesCurrentCandidates) {
                    userSelectedDuringSearch = true
                    selectedAttempts = (chosen + listOfNotNull(idAttempt)).distinct()
                }
                _cacheStatus.value = s(R.string.online_lyric_debug_cache_written_fmt, combined.api)
            }
        }
    }

    fun syncProviderOrderFromCurrentRule() {
        val pkg = liveMetadata.value?.packageName ?: return
        val rule = ParserRuleHelper.getRuleForPackage(getApplication(), pkg)
            ?: ParserRuleHelper.createDefaultRule(pkg)
        _useSmartSelection.value = rule.useSmartOnlineLyricSelection
        _providerOrder.value = OnlineLyricProvider.normalizeOrder(rule.onlineLyricProviderOrder)
        syncCurrentSongQuery()
    }

    fun resetProviderOrder() {
        _providerOrder.value = OnlineLyricProvider.defaultOrder()
    }

    fun moveProvider(provider: OnlineLyricProvider, direction: Int) {
        val current = _providerOrder.value.orEmpty().toMutableList()
        val index = current.indexOf(provider)
        if (index == -1) return
        val target = (index + direction).coerceIn(0, current.lastIndex)
        if (target == index) return
        current.removeAt(index)
        current.add(target, provider)
        _providerOrder.value = current
    }

    fun updateCustomMatchTitle(value: String) {
        _customMatchTitle.value = value
    }

    fun updateCustomMatchArtist(value: String) {
        _customMatchArtist.value = value
    }

    fun rematchWithCurrentPlayback() {
        val mediaInfo = liveMetadata.value
        if (mediaInfo == null || (mediaInfo.title.isBlank() && mediaInfo.artist.isBlank())) {
            _error.value = s(R.string.online_lyric_debug_error_no_song)
            return
        }
        _customMatchTitle.value = mediaInfo.title.trim()
        _customMatchArtist.value = mediaInfo.artist.trim()
        startSearch(forceRefresh = true, override = mediaInfo.title.trim() to mediaInfo.artist.trim())
    }

    fun syncCurrentSongQuery() {
        syncTrackIdSong()
        if (_isApplyingSelection.value == true) return
        val id = page
        val mediaInfo = liveMetadata.value ?: return
        val activeQuery = searchQuery
        if (_isFetching.value == true || activeQuery?.pendingOverride != null) {
            val query = activeQuery ?: return
            hydrateJob?.cancel()
            hydrateJob = viewModelScope.launch {
                val state = currentTrackIdSongState(mediaInfo)
                if (ownsPage(id) && searchQuery === query && !query.matches(state, mediaInfo)) {
                    leavePage()
                    syncCurrentSongQuery()
                }
            }
            return
        }
        val songKey = trackIdSongKey(mediaInfo)
        val rule = ParserRuleHelper.getRuleForPackage(getApplication(), mediaInfo.packageName)
            ?: ParserRuleHelper.createDefaultRule(mediaInfo.packageName)
        hydrateJob?.cancel()
        hydrateJob = viewModelScope.launch {
            val state = withContext(Dispatchers.IO) {
                cacheStore.getCurrentSongState(
                    mediaInfo = mediaInfo,
                    fallbackTitle = mediaInfo.title,
                    fallbackArtist = mediaInfo.artist,
                    useRawMetadata = rule.useRawMetadataForOnlineMatching
                )
            }
            val cachedHit = if (!state.isInstrumental) {
                withContext(Dispatchers.IO) {
                    cacheStore.getCachedLyric(
                        mediaInfo,
                        state.effectiveTitle,
                        state.effectiveArtist
                    )
                }
            } else {
                null
            }
            val imported = if (state.isInstrumental) emptyList() else
                importedAttempts(mediaInfo, state.effectiveTitle, state.effectiveArtist)
            if (!ownsPage(id)) return@launch
            val snapshot = if (!state.isInstrumental) {
                OnlineLyricFetchSnapshotStore.get(
                    mediaInfo.packageName,
                    state.effectiveTitle,
                    state.effectiveArtist,
                    songKey
                )
            } else {
                null
            }
            val snapshotKey = OnlineLyricFetchSnapshotStore.buildKey(
                mediaInfo.packageName,
                state.effectiveTitle,
                state.effectiveArtist
            )
            if (hydratedSnapshotKey != snapshotKey || state.isInstrumental) {
                closeDialog()
                closeTrackIdPreview()
                hydratedSnapshotKey = null
                _attempts.value = emptyList()
                _usedCleanTitleFallback.value = false
                clearSelectionState()
            }
            _customMatchTitle.value = state.matchOverride?.title.orEmpty()
            _customMatchArtist.value = state.matchOverride?.artist.orEmpty()
            val query = state.effectiveTitle to state.effectiveArtist
            showQuery(query, state.querySource)
            _isInstrumental.value = state.isInstrumental
            _isAlbumInstrumental.value = state.isAlbumInstrumental
            searchQuery = SearchQuery(query)
            if (snapshot != null) {
                hydratedSnapshotKey = snapshotKey
                _attempts.value = snapshot.attempts
                _usedCleanTitleFallback.value = snapshot.usedCleanTitleFallback
                val main = restoredMainResult(snapshot, cachedHit?.result)
                if (snapshot.selection != null && snapshot.bestResult != null) {
                    showSelection(snapshot.selection, snapshot.bestResult)
                } else if (main != null) {
                    setSelectionState(
                        mainResult = main,
                        translationResult = main.takeIf { !it.translationLyrics.isNullOrBlank() },
                        romanResult = main.takeIf { !it.romanLyrics.isNullOrBlank() },
                        fromCache = snapshot.songKey == null && cachedHit != null && snapshot.bestResult != main
                    )
                }
                _cacheStatus.value = if (snapshot.fromCache) {
                    s(R.string.online_lyric_debug_cache_hit)
                } else {
                    s(
                        R.string.online_lyric_debug_snapshot_status,
                        DateUtils.getRelativeTimeSpanString(
                            snapshot.fetchedAt,
                            System.currentTimeMillis(),
                            DateUtils.MINUTE_IN_MILLIS
                        )
                    )
                }
            } else if (cachedHit != null) {
                hydratedSnapshotKey = snapshotKey
                val main = cachedHit.result
                setSelectionState(
                    mainResult = main,
                    translationResult = main.takeIf { !it.translationLyrics.isNullOrBlank() },
                    romanResult = main.takeIf { !it.romanLyrics.isNullOrBlank() },
                    fromCache = true
                )
                _attempts.value = listOf(
                    OnlineLyricFetcher.ProviderAttempt(
                        provider = main.provider,
                        result = main,
                        durationMs = 0L,
                        usedCleanTitleFallback = false
                    )
                )
                _usedCleanTitleFallback.value = false
                _cacheStatus.value = s(
                    R.string.online_lyric_debug_cached_provider_fmt,
                    main.api
                )
            } else {
                _cacheStatus.value = when {
                    state.isInstrumental -> {
                        if (state.isAlbumInstrumental) {
                            s(R.string.online_lyric_debug_album_instrumental_status)
                        } else {
                            s(R.string.online_lyric_debug_instrumental_status)
                        }
                    }
                    state.cachedLyricUpdatedAt != null -> {
                        s(
                            R.string.online_lyric_debug_cached_provider_fmt,
                            state.cachedProviderLabel ?: s(R.string.online_lyric_debug_cached_default_provider)
                        )
                    }
                    else -> s(R.string.online_lyric_debug_no_cached_lyric)
                }
            }
            _availableMain.value = _selectedMainResult.value
            if (imported.isNotEmpty()) {
                val current = (_selectedMainResult.value ?: cachedHit?.result)?.let {
                    OnlineLyricFetcher.ProviderAttempt(it.provider, it, 0L, false, queryVariant = "lyricify_import")
                }
                _attempts.value = (listOfNotNull(current) + imported + _attempts.value.orEmpty())
                    .distinctBy { it.result?.let(LyricifyDatabaseImporter::candidateKey) }
            }
        }
    }

    fun markCurrentSongInstrumental() = setInstrumental(album = false, marked = true)
    fun clearCurrentSongInstrumentalMarker() = setInstrumental(album = false, marked = false)
    fun markCurrentAlbumInstrumental() = setInstrumental(album = true, marked = true)
    fun clearCurrentAlbumInstrumentalMarker() = setInstrumental(album = true, marked = false)

    private fun setInstrumental(album: Boolean, marked: Boolean) {
        val media = liveMetadata.value ?: return
        if (album && media.album.isBlank()) {
            _error.value = s(R.string.online_lyric_debug_error_no_album)
            return
        }
        if (_isFetching.value == true || _isApplyingSelection.value == true) return
        syncTrackIdSong()
        val id = page
        applySelection(id) {
            withContext(Dispatchers.IO) {
                when {
                    album && marked -> cacheStore.markAlbumInstrumental(media)
                    album -> cacheStore.clearAlbumInstrumentalMarker(media)
                    marked -> cacheStore.markInstrumental(media)
                    else -> cacheStore.clearInstrumentalMarker(media)
                }
            }
            if (commits.page == id) commits.instrumentalChanged(marked)
            if (ownsPage(id)) {
                OnlineLyricFetchSnapshotStore.clear()
                if (marked) applyNoLyricsState(media)
                _isInstrumental.value = marked
                _isAlbumInstrumental.value = album && marked
                _availableMain.value = null
                _dialogAttempt.value = null
                _trackIdPreview.value = null
            }
        }.also { job -> job?.invokeOnCompletion { if (ownsPage(id)) syncCurrentSongQuery() } }
    }

    fun rematchLyrics() = rematchLyrics(_customMatchTitle.value.orEmpty(), _customMatchArtist.value.orEmpty())

    fun rematchLyrics(matchTitle: String, matchArtist: String) {
        val title = matchTitle.trim()
        val artist = matchArtist.trim()
        if (title.isBlank() && artist.isBlank()) {
            _error.value = s(R.string.online_lyric_debug_error_empty_override)
            return
        }
        startSearch(forceRefresh = true, override = title to artist)
    }

    fun rematchSidecarLyrics() = startSearch(forceRefresh = true, sidecarOnly = true)
    fun fetchLyrics(forceRefresh: Boolean = false) = startSearch(forceRefresh)

    private fun startSearch(
        forceRefresh: Boolean, sidecarOnly: Boolean = false, override: Pair<String, String>? = null
    ) {
        if (OfflineModeManager.isEnabled(appContext)) {
            _error.value = s(R.string.offline_mode_network_blocked)
            return
        }
        val media = liveMetadata.value ?: run {
            _error.value = s(R.string.online_lyric_debug_error_no_song)
            return
        }
        syncTrackIdSong()
        if (_isApplyingSelection.value == true) return
        val rule = ParserRuleHelper.getRuleForPackage(appContext, media.packageName)
            ?: ParserRuleHelper.createDefaultRule(media.packageName)
        searchJob?.cancel()
        hydrateJob?.cancel()
        trackIdJob?.cancel()
        closeDialog()
        closeTrackIdPreview()
        val id = commits.beginPageRequest()
        page = id
        userSelectedDuringSearch = false
        selectedAttempts = emptyList()
        val previousQuery = searchQuery?.terms
        searchQuery = null
        _availableMain.value = null
        _isFetching.value = true
        _error.value = null
        val previousAttempts = _attempts.value.orEmpty()
        _attempts.value = emptyList()
        _usedCleanTitleFallback.value = false
        var refreshQuery = false
        searchJob = viewModelScope.launch {
            try {
                val state = currentTrackIdSongState(media)
                if (!ownsPage(id)) return@launch
                val appliedTerms = state.effectiveTitle to state.effectiveArtist
                val query = override?.let { overrideTerms(media, it) } ?: appliedTerms
                val replacesInstrumental = override != null && state.isInstrumental && !state.isAlbumInstrumental
                val key = OnlineLyricFetchSnapshotStore.buildKey(media.packageName, query.first, query.second)
                searchQuery = SearchQuery(query, appliedTerms, override, replacesInstrumental)
                showQuery(query, if (override != null) QuerySource.CUSTOM_OVERRIDE else state.querySource)
                _isInstrumental.value = state.isInstrumental
                _isAlbumInstrumental.value = state.isAlbumInstrumental
                if (state.isInstrumental && !replacesInstrumental) {
                    applyNoLyricsState(media)
                    return@launch
                }
                if (query.first.isBlank() && query.second.isBlank()) {
                    _error.value = s(R.string.online_lyric_debug_error_no_song)
                    return@launch
                }
                val sameQuery = key == hydratedSnapshotKey
                val hit = if (!forceRefresh || !sameQuery || _selectedMainResult.value == null) withContext(Dispatchers.IO) {
                    cacheStore.getCachedLyric(media, query.first, query.second)
                } else null
                val imported = importedAttempts(media, query.first, query.second)
                if (!ownsPage(id)) return@launch
                if (hit != null && (!sameQuery || _selectedMainResult.value == null)) {
                    setSelectionState(hit.result, hit.result.takeIf { canUseResultForRole(it, ResultRole.TRANSLATION) },
                        hit.result.takeIf { canUseResultForRole(it, ResultRole.ROMANIZATION) }, fromCache = true)
                    translationDisabledByUser = false
                    romanDisabledByUser = false
                    hydratedSnapshotKey = key
                }
                val initialMain = _selectedMainResult.value.takeIf { hydratedSnapshotKey == key }
                val retainedIds = OnlineLyricFetchSnapshotStore.getTrackId(trackIdSongKey(media))?.attempts.orEmpty()
                val initial = (if (sidecarOnly && sameQuery && previousQuery == query) previousAttempts else emptyList()) + imported + retainedIds
                _attempts.value = initial.distinct()
                _availableMain.value = initialMain
                if (!forceRefresh && hit != null) {
                    _attempts.value = (listOf(ProviderAttempt(hit.result.provider, hit.result, 0L, false)) + initial).distinct()
                    _cacheStatus.value = s(R.string.online_lyric_debug_cache_hit)
                    commits.background(playback, valid = { ownsPage(id) }) {
                        applyResultToRepository(media, hit.result, "Online Cache")
                    }
                    return@launch
                }
                val outcome = fetcher.fetchLyrics(
                    title = query.first, artist = query.second, album = media.album, durationMs = media.duration,
                    albumArtist = media.albumArtist, mediaId = media.mediaId, mediaUri = media.mediaUri,
                    providerOrderIds = if (rule.useSmartOnlineLyricSelection) OnlineLyricProvider.defaultIdsForPackage(media.packageName)
                        else _providerOrder.value.orEmpty().map { it.id },
                    useSmartSelection = rule.useSmartOnlineLyricSelection, collectAllResults = true,
                    onDiagnosticProgress = { progress ->
                        if (ownsPage(id)) {
                            _attempts.value = mergeSearchAttempts(initial, progress.attempts)
                            if (!userSelectedDuringSearch || hydratedSnapshotKey != key) {
                                _availableMain.value = initialMain ?: progress.usableMain
                            }
                        }
                    }
                )
                refreshQuery = finishSearch(id, media, query, key, outcome, imported + retainedIds, sidecarOnly, rule)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (ownsPage(id)) _error.value = s(R.string.online_lyric_debug_error_fetch_failed_fmt, e.message.orEmpty())
            } finally {
                if (page == id) {
                    _isFetching.value = false
                    if (refreshQuery) syncCurrentSongQuery()
                }
            }
        }
    }

    private suspend fun finishSearch(
        id: Long,
        media: LyricRepository.MediaInfo,
        query: Pair<String, String>,
        key: String,
        outcome: OnlineLyricFetcher.FetchOutcome,
        retained: List<ProviderAttempt>,
        sidecarOnly: Boolean,
        rule: ParserRule
    ): Boolean {
        while (ownsPage(id)) {
            applyJob?.join()
            val refreshQuery = commits.withCommit {
                if (!ownsPage(id)) return@withCommit false
                val latest = liveMetadata.value ?: return@withCommit false
                val state = currentTrackIdSongState(latest)
                if (!ownsPage(id)) return@withCommit false
                val request = searchQuery ?: return@withCommit true
                if (request.terms != query || !request.matches(state, latest)) return@withCommit true
                // A click may have arrived while the query was being read on IO.
                // Release the mutex so the confirmation can finish first.
                if (_isApplyingSelection.value == true) return@withCommit null

                _attempts.value = mergeSearchAttempts(retained, outcome.attempts)
                _usedCleanTitleFallback.value = outcome.usedCleanTitleFallback
                val songKey = trackIdSongKey(media)
                val selected = currentSelection()
                val previous = selected.takeIf { hydratedSnapshotKey == key }
                val mainBelongsToAnotherQuery = sidecarOnly && previous == null &&
                    (selected != null || OnlineLyricFetchSnapshotStore.appliedFor(songKey) != null)
                val main = when {
                    userSelectedDuringSearch -> previous?.main
                    sidecarOnly -> previous?.main ?: outcome.bestResult
                    else -> outcome.bestResult
                }
                if (main == null && !mainBelongsToAnotherQuery && !userSelectedDuringSearch) {
                    _error.value = s(R.string.online_lyric_debug_all_apis_failed)
                } else if (main != null && !mainBelongsToAnotherQuery) {
                    val next = completedSelection(main, previous, outcome.attempts, query, latest, sidecarOnly, rule)
                    if (sidecarOnly && next.translation == null && next.roman == null && !userSelectedDuringSearch) {
                        _error.value = s(R.string.online_lyric_debug_no_translation_candidates)
                    } else if ((!userSelectedDuringSearch && !sidecarOnly) || previous != next) {
                        _isApplyingSelection.value = true
                        try {
                            val mainUpdate = if (userSelectedDuringSearch || (sidecarOnly && previous != null)) {
                                MainSelectionUpdate.KEEP
                            } else {
                                MainSelectionUpdate.AUTOMATIC
                            }
                            persistSelection(id, latest, request, next, mainUpdate)
                        } finally {
                            if (page == id) _isApplyingSelection.value = false
                        }
                    }
                }
                if (ownsPage(id)) {
                    val stored = OnlineLyricFetchSnapshotStore.get(media.packageName, query.first, query.second, songKey)
                    val snapshot = stored ?: OnlineLyricFetchSnapshotStore.Snapshot(
                        media.packageName, query.first, query.second, System.currentTimeMillis(),
                        null, emptyList(), false, songKey = songKey
                    )
                    OnlineLyricFetchSnapshotStore.save(snapshot.copy(
                        attempts = _attempts.value.orEmpty(), usedCleanTitleFallback = outcome.usedCleanTitleFallback
                    ))
                }
                false
            }
            if (refreshQuery != null) return refreshQuery
        }
        return false
    }

    private fun mergeSearchAttempts(initial: List<ProviderAttempt>, incoming: List<ProviderAttempt>): List<ProviderAttempt> {
        val attempts = incoming + initial + selectedAttempts
        return attempts.distinctBy { attempt ->
            listOf(attempt.provider, attempt.queryVariant, attempt.queryTitle, attempt.queryArtist,
                attempt.result?.let(LyricifyDatabaseImporter::candidateKey))
        }
    }

    private fun completedSelection(
        main: LyricResult, previous: Selection?, attempts: List<ProviderAttempt>, query: Pair<String, String>,
        media: LyricRepository.MediaInfo, sidecarOnly: Boolean, rule: ParserRule
    ): Selection {
        val manual = userSelectedDuringSearch
        fun pick(role: ResultRole, old: LyricResult?, cleared: Boolean, receive: Boolean): LyricResult? {
            if (cleared || (manual && (old != null || !receive))) return old
            val candidates = if (manual) {
                val mainIsrc = AppleMusicIsrc.normalize(main.isrc)
                attempts.filter { candidate ->
                    val other = candidate.result
                    val isrc = AppleMusicIsrc.normalize(other?.isrc)
                    sameCandidate(main, other) || ((mainIsrc == null || isrc == null || mainIsrc == isrc) &&
                        ((!main.matchedTitle.isNullOrBlank() && !main.matchedArtist.isNullOrBlank()) ||
                            (mainIsrc != null && mainIsrc == isrc)))
                }
            } else attempts
            return selectBestSidecarResult(candidates, main, role,
                if (manual) main.matchedTitle.orEmpty() else query.first,
                if (manual) main.matchedArtist.orEmpty() else query.second,
                if (manual) main.matchedAlbum.orEmpty() else media.album,
                if (manual) main.matchedDurationMs ?: 0L else media.duration)
                ?: old.takeIf { sidecarOnly }
        }
        val noTranslation = previous?.translationCleared == true
        val noRoman = previous?.romanCleared == true
        return Selection(main, pick(ResultRole.TRANSLATION, previous?.translation, noTranslation, rule.receiveOnlineTranslation),
            pick(ResultRole.ROMANIZATION, previous?.roman, noRoman, rule.receiveOnlineRomanization), noTranslation, noRoman)
    }

    fun leavePage() {
        page = -1
        searchQuery = null
        searchJob?.cancel()
        hydrateJob?.cancel()
        trackIdJob?.cancel()
        _isFetching.value = false
        closeDialog()
        closeTrackIdPreview()
    }

    fun syncTrackIdSong() {
        if (ownsPage(page)) return
        leavePage()
        playback = commits.ticket()
        _isApplyingSelection.value = false
        page = commits.page
        hydratedSnapshotKey = null
        clearSelectionState()
        _attempts.value = emptyList()
        _availableMain.value = null
        _customMatchTitle.value = ""
        _customMatchArtist.value = ""
        _trackIdError.value = null
        _error.value = null
    }

    fun clearTrackIdError() {
        _trackIdError.value = null
    }

    fun closeTrackIdPreview() {
        _trackIdPreview.value = null
    }

    fun trackIdPreviewDetails(preview: TrackIdPreview): String = buildString {
        val result = preview.attempt.result
        appendLine(s(R.string.online_lyric_track_id_preview_id, result?.providerTrackId.orEmpty()))
        listOfNotNull(result?.matchedTitle, result?.matchedArtist)
            .filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotBlank() }
            ?.let { appendLine(it) }
        append(s(R.string.online_lyric_track_id_preview_target, preview.mediaInfo.title, preview.mediaInfo.artist))
        if (!canUseResultForRole(result, ResultRole.MAIN)) {
            append("\n\n")
            append(s(R.string.online_lyric_track_id_no_timing))
        }
    }

    fun fetchLyricsById(provider: OnlineLyricProvider, input: String) {
        if (_isFetching.value == true || _isApplyingSelection.value == true) return
        val mediaInfo = liveMetadata.value
        if (mediaInfo == null || (mediaInfo.title.isBlank() && mediaInfo.artist.isBlank())) {
            _trackIdError.value = s(R.string.online_lyric_debug_error_no_song)
            return
        }
        if (OfflineModeManager.isEnabled(appContext)) {
            _trackIdError.value = s(R.string.offline_mode_network_blocked)
            return
        }
        val id = provider.normalizeTrackId(input)
        if (id == null) {
            _trackIdError.value = s(R.string.online_lyric_track_id_invalid)
            return
        }
        syncTrackIdSong()
        val requestPage = page
        _isFetching.value = true
        _trackIdError.value = null
        _trackIdPreview.value = null
        closeDialog()
        trackIdJob = viewModelScope.launch {
            try {
                val state = currentTrackIdSongState(mediaInfo)
                if (!ownsPage(requestPage)) return@launch
                if (state.isInstrumental) {
                    _trackIdError.value = s(R.string.online_lyric_track_id_instrumental)
                    return@launch
                }
                val start = android.os.SystemClock.elapsedRealtime()
                val result = fetcher.fetchLyricsById(provider, id)
                if (!ownsPage(requestPage)) return@launch
                if (result == null || result.error != null || resultLyricsText(result).isBlank()) {
                    _trackIdError.value = result?.error ?: s(R.string.online_lyric_track_id_not_found)
                    return@launch
                }
                _trackIdPreview.value = TrackIdPreview(
                    mediaInfo,
                    OnlineLyricFetcher.ProviderAttempt(
                        provider = provider,
                        result = result,
                        durationMs = android.os.SystemClock.elapsedRealtime() - start,
                        usedCleanTitleFallback = false,
                        queryVariant = "track_id"
                    ),
                    page = requestPage,
                    query = state.effectiveTitle to state.effectiveArtist
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (ownsPage(requestPage)) {
                    _trackIdError.value = s(R.string.online_lyric_debug_error_fetch_failed_fmt, e.message.orEmpty())
                }
            } finally {
                if (ownsPage(requestPage)) _isFetching.value = false
            }
        }
    }

    private suspend fun currentTrackIdSongState(mediaInfo: LyricRepository.MediaInfo) =
        withContext(Dispatchers.IO) {
            val rule = ParserRuleHelper.getRuleForPackage(getApplication(), mediaInfo.packageName)
                ?: ParserRuleHelper.createDefaultRule(mediaInfo.packageName)
            cacheStore.getCurrentSongState(
                mediaInfo = mediaInfo,
                fallbackTitle = mediaInfo.title,
                fallbackArtist = mediaInfo.artist,
                useRawMetadata = rule.useRawMetadataForOnlineMatching
            )
        }

    fun applyTrackIdPreview() {
        val preview = _trackIdPreview.value ?: return
        val result = preview.attempt.result ?: return
        if (!ownsPage(preview.page) || !canUseResultForRole(result, ResultRole.MAIN)) return
        applySelection(preview.page, forTrackId = true) {
            val state = currentTrackIdSongState(liveMetadata.value ?: return@applySelection)
            if (!ownsPage(preview.page)) return@applySelection
            if (state.isInstrumental) {
                _trackIdError.value = s(R.string.online_lyric_track_id_instrumental)
                return@applySelection
            }
            val query = state.effectiveTitle to state.effectiveArtist
            if (query != preview.query) {
                closeTrackIdPreview()
                _trackIdError.value = s(R.string.online_lyric_track_id_song_changed)
                return@applySelection
            }
            val selection = Selection(result, result.takeIf { canUseResultForRole(it, ResultRole.TRANSLATION) },
                result.takeIf { canUseResultForRole(it, ResultRole.ROMANIZATION) })
            persistSelection(preview.page, preview.mediaInfo, SearchQuery(query), selection,
                MainSelectionUpdate.MANUAL, idAttempt = preview.attempt)
            if (ownsPage(preview.page)) {
                showQuery(query, state.querySource)
                closeTrackIdPreview()
            }
        }
    }

    fun openAttempt(role: ResultRole, attempt: ProviderAttempt) {
        if (!ownsPage(page) || !canUseAttemptForRole(attempt, role)) return
        val stillAvailable = _attempts.value.orEmpty().any {
            it === attempt || (it.queryVariant == attempt.queryVariant && it.queryTitle == attempt.queryTitle &&
                it.queryArtist == attempt.queryArtist && sameCandidate(it.result, attempt.result))
        }
        if (stillAvailable) {
            closeTrackIdPreview()
            _dialogAttempt.value = AttemptPreview(role, attempt, page)
        }
    }

    fun closeDialog() {
        _dialogAttempt.value = null
    }

    fun confirmPreview(preview: AttemptPreview) {
        if (_dialogAttempt.value !== preview || !ownsPage(preview.page)) return
        selectRole(preview.role, preview.attempt)
    }

    fun clearSidecarForRole(role: ResultRole) {
        if (role != ResultRole.MAIN) selectRole(role, null)
    }

    private fun selectRole(role: ResultRole, attempt: ProviderAttempt?) {
        val id = page
        val request = searchQuery ?: return
        if (!ownsPage(id) || (attempt != null && !canUseAttemptForRole(attempt, role))) return
        // Clearing an already selected sidecar updates the applied lyrics, even during a trial.
        val query = if (attempt == null) SearchQuery(request.appliedTerms) else request
        val media = liveMetadata.value ?: return
        val key = OnlineLyricFetchSnapshotStore.buildKey(media.packageName, query.terms.first, query.terms.second)
        val previous = currentSelection().takeIf { hydratedSnapshotKey == key }
        // Freeze the base displayed when the user confirmed. Ranking can continue while the write waits.
        val main = when {
            role == ResultRole.MAIN -> attempt?.result
            attempt == null -> previous?.main
            else -> _availableMain.value
        } ?: return
        if (!isUsableMainResult(main)) return
        val selection = selectionForRole(role, attempt?.result, main, previous)
        applySelection(id) {
            val latest = liveMetadata.value ?: return@applySelection
            val state = currentTrackIdSongState(latest)
            if (!ownsPage(id) || searchQuery !== request || !query.matches(state, latest)) return@applySelection
            persistSelection(id, latest, query, selection, MainSelectionUpdate.MANUAL)
            if (ownsPage(id)) closeDialog()
        }
    }

    private fun applySelection(id: Long, forTrackId: Boolean = false, action: suspend () -> Unit): Job? {
        if (!ownsPage(id) || _isApplyingSelection.value == true) return null
        _isApplyingSelection.value = true
        _error.value = null
        hydrateJob?.cancel()
        return viewModelScope.launch {
            try {
                commits.withCommit { if (ownsPage(id)) action() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (ownsPage(id)) {
                    val message = s(R.string.online_lyric_debug_error_switch_failed_fmt, e.message.orEmpty())
                    if (forTrackId) _trackIdError.value = message else _error.value = message
                }
            } finally {
                if (page == id) _isApplyingSelection.value = false
            }
        }.also { applyJob = it }
    }
}

private fun selectionForRole(
    role: OnlineLyricDebugViewModel.ResultRole, result: LyricResult?, main: LyricResult, previous: Selection?
): Selection {
    val translationCleared = previous?.translationCleared == true
    val romanCleared = previous?.romanCleared == true
    val translation = previous?.translation ?: main.takeIf { !it.translationLyrics.isNullOrBlank() }
    val roman = previous?.roman ?: main.takeIf { !it.romanLyrics.isNullOrBlank() }
    val selection = Selection(
        main, translation.takeUnless { translationCleared }, roman.takeUnless { romanCleared },
        translationCleared, romanCleared
    )
    return when (role) {
        OnlineLyricDebugViewModel.ResultRole.MAIN -> selection
        OnlineLyricDebugViewModel.ResultRole.TRANSLATION -> selection.copy(translation = result, translationCleared = result == null)
        OnlineLyricDebugViewModel.ResultRole.ROMANIZATION -> selection.copy(roman = result, romanCleared = result == null)
    }
}
