package com.example.islandlyrics.feature.onlinelyricdebug

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.content.Intent
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.onlinelyricdebug.material.OnlineLyricDebugScreen
import com.example.islandlyrics.feature.onlinelyricdebug.miuix.MiuixOnlineLyricDebugScreen
import com.example.islandlyrics.ui.miuix.theme.MiuixAppTheme
import com.example.islandlyrics.ui.navigation.PredictiveBackActivity
import com.example.islandlyrics.ui.theme.material.AppTheme
import androidx.lifecycle.Observer
import androidx.test.platform.app.InstrumentationRegistry
import com.example.islandlyrics.feature.onlinelyricdebug.OnlineLyricDebugViewModel.ResultRole
import com.example.islandlyrics.lyrics.cache.OnlineLyricCacheStore
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricResult
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.ProviderAttempt
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.lyrics.source.OnlineLyricSource
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OnlineLyricDebugViewModelTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as Application
    private val repo = LyricRepository.getInstance()
    private val cache = OnlineLyricCacheStore(app)
    private val player = "test.rematch"
    private val title = "Rematch fixture ${UUID.randomUUID()}"
    private val artist = "Fixture artist"
    private val fast = OnlineLyricProvider.Lrclib
    private val slow = OnlineLyricProvider.QQMusic
    private lateinit var metadata: LyricRepository.MediaInfo
    private lateinit var originalRules: List<ParserRule>
    private var model: OnlineLyricDebugViewModel? = null
    private var playback: OnlineLyricSource? = null
    private var publications = 0
    private val observer = Observer<LyricRepository.ParsedLyricsInfo?> {
        if (!it?.lines.isNullOrEmpty()) publications++
    }

    @Before fun setUp() {
        originalRules = ParserRuleHelper.loadRules(app).toList()
        ParserRuleHelper.saveRules(app, originalRules.filterNot { it.packageName == player } + ParserRule(
            packageName = player,
            useOnlineLyrics = true,
            receiveOnlineTranslation = true,
            receiveOnlineRomanization = true
        ))
        onMain {
            metadata = repo.updateMediaMetadata(title, artist, player, 0L, mediaId = "first")
            repo.updateProgress(1_500L, 0L)
            repo.liveParsedLyrics.observeForever(observer)
        }
    }

    @After fun tearDown() {
        onMain {
            playback?.cancel()
            model?.leavePage()
            repo.liveParsedLyrics.removeObserver(observer)
            repo.updateMediaMetadata("", "", "test.rematch.finished", 0L)
        }
        ParserRuleHelper.saveRules(app, originalRules)
        cache.getLyricCacheSummaries().filter { it.packageName == player && it.title == title }
            .forEach { cache.deleteLyricEntry(it.id) }
    }

    @Test fun manualMainPublishesWhileSearchingAndAcceptsOnlyCompatibleLateSidecars() = runBlocking {
        val allowSlow = CompletableDeferred<Unit>()
        val allowBackground = CompletableDeferred<Unit>()
        val backgroundStarted = CompletableDeferred<Unit>()
        val resolved = CompletableDeferred<Boolean>()
        val vm = viewModel { provider ->
            when (provider) {
                fast -> lyric(fast)
                slow -> {
                    allowSlow.await()
                    lyric(slow, translation = "matching translation")
                }
                OnlineLyricProvider.Netease -> {
                    allowSlow.await()
                    lyric(provider, roman = "different recording", isrc = "USAAA2600002")
                }
                else -> null
            }
        }
        onMain {
            playback = OnlineLyricSource(app, OnlineLyricFetcher({ true }, providerLookup = { _, provider ->
                backgroundStarted.complete(Unit)
                allowBackground.await()
                if (provider == slow) lyric(slow, text = "automatic lyric") else null
            })).also { it.fetchFor(title, artist, player, forceRefresh = true) { found -> resolved.complete(found) } }
        }
        withTimeout(8_000) { backgroundStarted.await() }
        onMain { vm.fetchLyrics(forceRefresh = true) }
        val early = awaitAttempt(vm, fast)
        onMain {
            assertEquals(0, publications)
            assertTrue(vm.isFetching.value == true)
            val preview = open(vm, early, ResultRole.MAIN)
            vm.confirmPreview(preview)
            vm.confirmPreview(preview)
        }
        eventually { !vm.isApplyingSelection.value!! && vm.selectedMainResult.value?.provider == fast }
        onMain {
            assertEquals(1, publications)
            assertTrue(vm.isFetching.value == true)
        }
        allowBackground.complete(Unit)
        assertTrue(withTimeout(9_000) { resolved.await() })
        onMain { assertEquals(1, publications) }
        allowSlow.complete(Unit)
        eventually { vm.isFetching.value == false }
        onMain {
            assertEquals(fast, vm.selectedMainResult.value?.provider)
            assertEquals(slow, vm.selectedTranslationResult.value?.provider)
            assertNull(vm.selectedRomanResult.value)
            assertEquals("matching translation", repo.liveParsedLyrics.value?.lines?.first()?.translation)
            assertEquals(2, publications)
        }
        assertEquals(fast, cache.getCachedLyric(metadata, title, artist)?.result?.provider)
    }

    @Test fun clearingTranslationDuringSearchSurvivesLateResultsAndPresentationReload() = runBlocking {
        val allowSlow = CompletableDeferred<Unit>()
        val vm = viewModel { provider ->
            when (provider) {
                fast -> lyric(fast, translation = "selected translation", roman = "selected roman", embedded = true)
                slow -> {
                    allowSlow.await()
                    lyric(slow, translation = "late translation")
                }
                else -> null
            }
        }
        onMain { vm.fetchLyrics(forceRefresh = true) }
        val early = awaitAttempt(vm, fast)
        eventually { vm.availableMain.value?.provider == fast }
        onMain { vm.confirmPreview(open(vm, early, ResultRole.TRANSLATION)) }
        eventually { vm.selectedTranslationResult.value?.provider == fast }
        onMain {
            assertEquals(fast, vm.selectedMainResult.value?.provider)
            assertEquals("selected translation", repo.liveLyric.value?.translation)
            vm.clearSidecarForRole(ResultRole.TRANSLATION)
        }
        eventually { vm.isApplyingSelection.value == false && vm.selectedTranslationResult.value == null }
        onMain { assertNull(repo.liveLyric.value?.translation) }
        allowSlow.complete(Unit)
        eventually { vm.isFetching.value == false }
        val beforeReapply = onMain { publications }
        onMain {
            assertEquals(2, beforeReapply)
            playback = OnlineLyricSource(app).also { it.reapplyForCurrentTrack() }
        }
        eventually { publications > beforeReapply }
        onMain {
            assertFalse(requireNotNull(repo.liveParsedLyrics.value).receiveTranslation)
            assertNull(repo.liveLyric.value?.translation)
            assertEquals("selected roman", repo.liveLyric.value?.roma)
        }
        val disk = requireNotNull(cache.getCachedLyric(metadata, title, artist)).result
        assertFalse(disk.hasTranslationContent)
        assertTrue(disk.hasRomanContent)
        assertNull(disk.translationReference)
    }

    @Test fun automaticSidecarUpdateKeepsManualMainWhenAForcedRefreshStartsAfterward() = runBlocking {
        val translationAvailable = AtomicBoolean(false)
        val vm = viewModel { provider ->
            when {
                provider == fast -> lyric(fast)
                provider == slow && translationAvailable.get() -> lyric(slow, translation = "New translation")
                else -> null
            }
        }
        onMain { vm.fetchLyrics(forceRefresh = true) }
        eventually { vm.isFetching.value == false && vm.selectedMainResult.value?.provider == fast }
        val attempt = awaitAttempt(vm, fast)
        onMain { vm.confirmPreview(open(vm, attempt, ResultRole.MAIN)) }
        eventually { vm.isApplyingSelection.value == false && vm.dialogAttempt.value == null }

        translationAvailable.set(true)
        onMain { vm.rematchSidecarLyrics() }
        eventually { vm.isFetching.value == false }
        onMain {
            assertEquals("New translation", repo.liveParsedLyrics.value?.lines?.first()?.translation)
        }

        val resolved = CompletableDeferred<Boolean>()
        val replacementReturned = AtomicBoolean(false)
        onMain {
            playback = OnlineLyricSource(app, OnlineLyricFetcher({ true }, providerLookup = { _, provider ->
                if (provider == slow) {
                    replacementReturned.set(true)
                    lyric(slow, text = "Automatic replacement")
                } else null
            })).also { source ->
                source.fetchFor(title, artist, player, forceRefresh = true) { resolved.complete(it) }
            }
        }
        assertTrue(withTimeout(9_000) { resolved.await() })
        assertTrue(replacementReturned.get())
        onMain {
            val line = repo.liveParsedLyrics.value?.lines?.first()
            assertEquals("Original line", line?.text)
            assertEquals("New translation", line?.translation)
        }
        val disk = requireNotNull(cache.getCachedLyric(metadata, title, artist)).result
        assertEquals(fast, disk.provider)
        assertTrue(disk.translationLyrics.orEmpty().contains("New translation"))
    }

    @Test fun failedTrialQueryStillUsesTheAppliedCacheAfterReturningToTheSong() = runBlocking {
        val appliedTitle = "Accepted correction"
        val vm = newModel(OnlineLyricFetcher({ true }, providerLookup = { query, provider ->
            if (provider == fast && query.title == appliedTitle) lyric(fast).copy(matchedTitle = appliedTitle) else null
        }))
        onMain {
            vm.updateCustomMatchTitle(appliedTitle)
            vm.updateCustomMatchArtist(artist)
            vm.rematchLyrics()
        }
        eventually { vm.isFetching.value == false && vm.selectedMainResult.value?.provider == fast }
        onMain {
            vm.updateCustomMatchTitle("Failed correction")
            vm.rematchLyrics()
        }
        eventually { vm.isFetching.value == false && !vm.error.value.isNullOrBlank() }

        assertReplayUsesCache()
        assertEquals(appliedTitle, cache.resolveQuery(metadata, title, artist, false).first)
    }

    @Test fun replayRecoversAnExistingCacheFromBeforeTheFailedQueryFix() = runBlocking {
        val appliedTitle = "Previously applied title"
        cache.saveLyricResult(metadata, appliedTitle, artist, lyric(fast).copy(matchedTitle = appliedTitle),
            matchOverride = appliedTitle to artist)
        val id = cache.getLyricCacheSummaries().single { it.packageName == player && it.title == title }.id
        val file = File(app.filesDir, "cache_store/lyrics/${id.take(2)}/$id.json")
        file.writeText(JSONObject(file.readText()).put("cachedAt", 1_000L)
            .put("overrideUpdatedAt", 2_000L).put("overrideTitle", "Previously failed title").toString())

        assertReplayUsesCache()
        assertEquals(appliedTitle, cache.resolveQuery(metadata, title, artist, false).first)
        assertNull(cache.getCachedLyric(metadata, "Previously failed title", artist))
    }

    @Test fun clearingAnAppliedTranslationStillLetsTheTrialApplyAutomatically() = runBlocking {
        finishTrialAfterClearingAppliedSidecar(ResultRole.TRANSLATION, trialSucceeds = true)
    }

    @Test fun clearingAnAppliedRomanizationStillLetsTheTrialReportFailure() = runBlocking {
        finishTrialAfterClearingAppliedSidecar(ResultRole.ROMANIZATION, trialSucceeds = false)
    }

    @Test fun crossSourceTranslationSurvivesPlaybackRematchAndCacheReload() = runBlocking {
        val mainProvider = OnlineLyricProvider.Kugou
        val translationProvider = OnlineLyricProvider.Netease
        val translations = listOf("晚风吹过的译文", "今夜的译文")
        val main = lyric(mainProvider).copy(
            lyrics = "[00:01.000]晚風吹過\n[00:04.000]今夜",
            parsedLines = listOf(
                LyricLine(1_000, 3_000, "晚風吹過", listOf(
                    OnlineLyricFetcher.SyllableInfo(1_000, 2_000, "晚風"),
                    OnlineLyricFetcher.SyllableInfo(2_000, 3_000, "吹過"),
                )),
                LyricLine(4_000, 6_000, "今夜"),
            ),
            hasSyllable = true,
        )
        val donor = lyric(translationProvider).copy(
            lyrics = "[00:01.000]晚风吹过\n[00:04.000]今夜",
            parsedLines = listOf(LyricLine(1_000, 3_000, "晚风吹过"), LyricLine(4_000, 6_000, "今夜")),
            translationLyrics = "[00:01.000]${translations[0]}\n[00:04.000]${translations[1]}",
        )
        fun fetcher() = OnlineLyricFetcher({ true }, providerLookup = { _, provider ->
            when (provider) {
                mainProvider -> main
                translationProvider -> donor
                else -> null
            }
        })
        val resolved = CompletableDeferred<Boolean>()
        onMain {
            playback = OnlineLyricSource(app, fetcher()).also {
                it.fetchFor(title, artist, player, forceRefresh = true) { found -> resolved.complete(found) }
            }
        }
        assertTrue(withTimeout(9_000) { resolved.await() })
        onMain {
            assertEquals("晚風吹過", repo.liveParsedLyrics.value?.lines?.first()?.text)
            assertEquals(translations, repo.liveParsedLyrics.value?.lines?.map { it.translation })
        }

        val vm = newModel(fetcher())
        onMain { vm.fetchLyrics(forceRefresh = true) }
        eventually { vm.isFetching.value == false && vm.selectedMainResult.value?.provider == mainProvider }
        onMain { assertEquals(translations, repo.liveParsedLyrics.value?.lines?.map { it.translation }) }

        val replayed = CompletableDeferred<Boolean>()
        onMain {
            playback?.cancel()
            repo.updateMediaMetadata("Another song", artist, player, 0L, mediaId = "second")
            repo.updateMediaMetadata(title, artist, player, 0L, mediaId = "first")
            playback = OnlineLyricSource(app, OnlineLyricFetcher({ true }, providerLookup = { _, _ -> null })).also {
                it.fetchFor(title, artist, player) { found -> replayed.complete(found) }
            }
        }
        assertTrue(withTimeout(9_000) { replayed.await() })
        onMain {
            assertEquals("Online Cache", repo.liveParsedLyrics.value?.apiPath)
            assertEquals(translations, repo.liveParsedLyrics.value?.lines?.map { it.translation })
        }
    }

    private suspend fun finishTrialAfterClearingAppliedSidecar(role: ResultRole, trialSucceeds: Boolean) {
        val trialTitle = "Trial correction"
        val allowSlow = CompletableDeferred<Unit>()
        val waitsForSlow = CompletableDeferred<Unit>()
        val vm = newModel(OnlineLyricFetcher({ true }, providerLookup = { query, provider ->
            when {
                query.title == title && provider == fast -> lyric(fast, translation = "Old translation", roman = "Old roma")
                query.title == trialTitle && provider == fast && trialSucceeds ->
                    lyric(fast, text = "Trial line").copy(matchedTitle = trialTitle)
                query.title == trialTitle && provider == slow -> {
                    waitsForSlow.complete(Unit)
                    allowSlow.await()
                    null
                }
                else -> null
            }
        }, diagnosticFetchTimeoutMs = 30_000L))
        onMain { vm.fetchLyrics(forceRefresh = true) }
        eventually { vm.isFetching.value == false && vm.selectedRomanResult.value != null && vm.selectedTranslationResult.value != null }
        onMain {
            vm.updateCustomMatchTitle(trialTitle)
            vm.rematchLyrics()
        }
        withTimeout(9_000) { waitsForSlow.await() }
        if (trialSucceeds) eventually { vm.availableMain.value?.matchedTitle == trialTitle }
        onMain { vm.clearSidecarForRole(role) }
        eventually {
            vm.isApplyingSelection.value == false && when (role) {
                ResultRole.TRANSLATION -> vm.selectedTranslationResult.value == null
                else -> vm.selectedRomanResult.value == null
            }
        }
        val applied = requireNotNull(cache.getCachedLyric(metadata, title, artist)).result
        assertEquals(role == ResultRole.ROMANIZATION, applied.hasTranslationContent)
        assertEquals(role == ResultRole.TRANSLATION, applied.hasRomanContent)
        assertEquals(title to artist, cache.resolveQuery(metadata, title, artist, false))

        allowSlow.complete(Unit)
        eventually { vm.isFetching.value == false }
        val appliedTitle = if (trialSucceeds) trialTitle else title
        val expectedLine = if (trialSucceeds) "Trial line" else "Original line"
        assertEquals(appliedTitle to artist, cache.resolveQuery(metadata, title, artist, false))
        assertEquals(expectedLine, cache.getCachedLyric(metadata, appliedTitle, artist)?.result?.parsedLines?.first()?.text)
        onMain {
            assertEquals(trialSucceeds, vm.error.value.isNullOrBlank())
            assertEquals(expectedLine, repo.liveParsedLyrics.value?.lines?.first()?.text)
            if (trialSucceeds) assertEquals(trialTitle, vm.selectedMainResult.value?.matchedTitle)
        }
    }

    @Test fun confirmingAnEarlyTrialResultCommitsItsQueryBeforeTheSlowSourceReturns() = runBlocking {
        val trialTitle = "Trial correction"
        val allowSlow = CompletableDeferred<Unit>()
        val vm = newModel(OnlineLyricFetcher({ true }, providerLookup = { query, provider ->
            when {
                query.title == title && provider == fast -> lyric(fast, translation = "Old translation")
                query.title == trialTitle && provider == fast -> lyric(fast, text = "Chosen correction").copy(matchedTitle = trialTitle)
                query.title == trialTitle && provider == slow -> {
                    allowSlow.await()
                    lyric(slow, text = "Late alternative").copy(matchedTitle = trialTitle)
                }
                else -> null
            }
        }, diagnosticFetchTimeoutMs = 30_000L))
        onMain { vm.fetchLyrics(forceRefresh = true) }
        eventually { vm.isFetching.value == false && vm.selectedMainResult.value?.provider == fast }
        onMain {
            vm.updateCustomMatchTitle(trialTitle)
            vm.updateCustomMatchArtist("")
            vm.rematchLyrics()
        }
        val attempt = awaitAttempt(vm, fast)
        assertEquals(title to artist, cache.resolveQuery(metadata, title, artist, false))
        assertNull(cache.getCachedLyric(metadata, trialTitle, artist))
        onMain {
            assertEquals("Original line", repo.liveParsedLyrics.value?.lines?.first()?.text)
            vm.clearSidecarForRole(ResultRole.TRANSLATION)
        }
        eventually { vm.isApplyingSelection.value == false && vm.selectedTranslationResult.value == null }
        assertEquals(title to artist, cache.resolveQuery(metadata, title, artist, false))
        assertFalse(requireNotNull(cache.getCachedLyric(metadata, title, artist)).result.hasTranslationContent)
        onMain {
            vm.syncCurrentSongQuery()
            vm.confirmPreview(open(vm, attempt, ResultRole.MAIN))
        }
        eventually { vm.isApplyingSelection.value == false && vm.selectedMainResult.value?.matchedTitle == trialTitle }
        onMain {
            assertTrue(vm.isFetching.value == true)
            assertEquals("Chosen correction", repo.liveParsedLyrics.value?.lines?.first()?.text)
        }
        assertEquals(trialTitle to artist, cache.resolveQuery(metadata, title, artist, false))
        assertEquals("Chosen correction", cache.getCachedLyric(metadata, trialTitle, artist)?.result?.parsedLines?.first()?.text)
        allowSlow.complete(Unit)
        eventually { vm.isFetching.value == false }
        onMain { assertEquals("Chosen correction", repo.liveParsedLyrics.value?.lines?.first()?.text) }
    }

    @Test fun aTrialReplacesTheSingleSongInstrumentalMarkerOnlyAfterFindingLyrics() = runBlocking {
        val correctedTitle = "Find lyrics for this song"
        val hasLyrics = AtomicBoolean(false)
        val vm = newModel(OnlineLyricFetcher({ true }, providerLookup = { query, provider ->
            if (hasLyrics.get() && query.title == correctedTitle && provider == fast) {
                lyric(fast).copy(matchedTitle = correctedTitle)
            } else null
        }))
        onMain { vm.markCurrentSongInstrumental() }
        eventually { vm.isInstrumental.value == true && vm.isApplyingSelection.value == false }
        onMain {
            vm.updateCustomMatchTitle(correctedTitle)
            vm.rematchLyrics()
        }
        eventually { vm.isFetching.value == false && !vm.error.value.isNullOrBlank() }
        assertTrue(cache.getCurrentSongState(metadata, title, artist, false).isInstrumental)
        assertEquals(title to artist, cache.resolveQuery(metadata, title, artist, false))

        hasLyrics.set(true)
        onMain { vm.rematchLyrics() }
        eventually { vm.isFetching.value == false && vm.selectedMainResult.value?.matchedTitle == correctedTitle }
        assertFalse(cache.getCurrentSongState(metadata, title, artist, false).isInstrumental)
        assertEquals(correctedTitle to artist, cache.resolveQuery(metadata, title, artist, false))
        onMain { assertEquals("Original line", repo.liveParsedLyrics.value?.lines?.first()?.text) }
    }

    @Test fun restartedSearchAndRapidReturnToTheSameSongInvalidateOldPreviews() = runBlocking {
        val allowSlow = CompletableDeferred<Unit>()
        val vm = newModel(OnlineLyricFetcher({ true }, providerLookup = { query, provider ->
            when (provider) {
                fast -> lyric(fast).copy(matchedTitle = query.title)
                slow -> {
                    allowSlow.await()
                    lyric(slow).copy(matchedTitle = query.title)
                }
                else -> null
            }
        }))
        onMain { vm.fetchLyrics(forceRefresh = true) }
        val firstAttempt = awaitAttempt(vm, fast)
        val first = onMain { open(vm, firstAttempt, ResultRole.MAIN) }
        onMain {
            vm.updateCustomMatchTitle("Abandoned correction")
            vm.rematchLyrics()
            vm.confirmPreview(first)
            assertNull(vm.selectedMainResult.value)
        }
        val second = awaitAttempt(vm, fast)
        onMain {
            val stale = open(vm, second, ResultRole.MAIN)
            repo.updateMediaMetadata("Another song", artist, player, 0L, mediaId = "second")
            repo.updateMediaMetadata(title, artist, player, 0L, mediaId = "first")
            vm.confirmPreview(stale)
            vm.syncCurrentSongQuery()
        }
        allowSlow.complete(Unit)
        eventually { vm.isFetching.value == false }
        onMain {
            assertNull(vm.dialogAttempt.value)
            assertEquals(0, publications)
        }
        assertNull(cache.getCachedLyric(metadata, title, artist))
        assertNull(cache.getCachedLyric(metadata, "Abandoned correction", artist))
        assertEquals(title to artist, cache.resolveQuery(metadata, title, artist, false))
    }

    @Test fun automaticCompletionPublishesOnceAndFailedCorrectionKeepsThePreviousLyrics() = runBlocking {
        val slowRelease = CompletableDeferred<Unit>()
        val addSidecar = AtomicBoolean(false)
        val draftWasSearchedAgain = AtomicBoolean(false)
        val vm = newModel(OnlineLyricFetcher({ true }, providerLookup = { query, provider ->
            when {
                query.title == "Unmatched correction" -> {
                    if (addSidecar.get()) draftWasSearchedAgain.set(true)
                    null
                }
                provider == fast -> lyric(fast)
                provider == slow -> {
                    slowRelease.await()
                    lyric(slow, translation = "New translation".takeIf { addSidecar.get() })
                }
                else -> null
            }
        }))
        onMain { vm.fetchLyrics(forceRefresh = true) }
        awaitAttempt(vm, fast)
        onMain { assertEquals(0, publications) }
        slowRelease.complete(Unit)
        eventually { vm.isFetching.value == false }
        val applied = onMain {
            assertEquals(1, publications)
            repo.liveParsedLyrics.value
        }
        onMain {
            vm.updateCustomMatchTitle("Unmatched correction")
            vm.updateCustomMatchArtist(artist)
            vm.rematchLyrics()
        }
        eventually { vm.isFetching.value == false }
        onMain {
            assertEquals(applied, repo.liveParsedLyrics.value)
            assertEquals(1, publications)
            assertTrue(vm.error.value.orEmpty().isNotBlank())
        }
        assertNull(cache.getCachedLyric(metadata, "Unmatched correction", artist))
        assertTrue(cache.getCachedLyric(metadata, title, artist) != null)

        addSidecar.set(true)
        onMain { vm.rematchSidecarLyrics() }
        eventually { vm.isFetching.value == false }
        onMain {
            val line = repo.liveParsedLyrics.value?.lines?.first()
            assertEquals("Original line", line?.text)
            assertEquals("New translation", line?.translation)
        }
        assertFalse(draftWasSearchedAgain.get())
        assertNull(cache.getCachedLyric(metadata, "Unmatched correction", artist))
    }

    @Test fun trackIdCanBeAppliedAndPreviewIsBoundToItsPlayback() = runBlocking {
        val vm = newModel(OnlineLyricFetcher({ true }, providerLookup = null, trackIdLookup = { provider, id ->
            lyric(provider, text = "from track $id")
        }))
        onMain { vm.fetchLyricsById(slow, "12345") }
        eventually { vm.trackIdPreview.value != null && vm.isFetching.value == false }
        onMain { vm.applyTrackIdPreview() }
        eventually { vm.selectedMainResult.value?.providerTrackId == "12345" && vm.isApplyingSelection.value == false }
        onMain {
            assertEquals("from track 12345", repo.liveParsedLyrics.value?.lines?.first()?.text)
            vm.fetchLyricsById(slow, "45678")
        }
        eventually { vm.trackIdPreview.value?.attempt?.result?.providerTrackId == "45678" }
        onMain {
            repo.updateMediaMetadata("New song", artist, player, 0L, mediaId = "second")
            vm.applyTrackIdPreview()
            vm.syncCurrentSongQuery()
            assertNull(vm.trackIdPreview.value)
        }
        assertEquals("12345", cache.getCachedLyric(metadata, title, artist)?.result?.providerTrackId)
    }

    @Test fun materialConfirmsAVisibleCandidateBeforeTheSlowSource() = confirmEarlyFromScreen(miuix = false)

    @Test fun miuixConfirmsAVisibleCandidateBeforeTheSlowSource() = confirmEarlyFromScreen(miuix = true)

    private fun confirmEarlyFromScreen(miuix: Boolean) = runBlocking {
        val allowSlow = CompletableDeferred<Unit>()
        val vm = newModel(OnlineLyricFetcher(
            networkAllowed = { true },
            providerLookup = { _, provider ->
                when (provider) {
                    fast -> lyric(provider, text = "Fixture fast lyric")
                    slow -> {
                        allowSlow.await()
                        lyric(provider, text = "Fixture slow lyric")
                    }
                    else -> null
                }
            },
            // Keep network completion under the test's control during accessibility scrolls.
            diagnosticFetchTimeoutMs = 30_000L
        ))
        val activity = instrumentation.startActivitySync(
            Intent(app, OnlineLyricDebugActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as OnlineLyricDebugActivity
        try {
            onMain {
                activity.setContent {
                    if (miuix) {
                        MiuixAppTheme {
                            PredictiveBackActivity {
                                MiuixOnlineLyricDebugScreen(onBack = { activity.finish() }, viewModel = vm)
                            }
                        }
                    } else {
                        AppTheme {
                            PredictiveBackActivity {
                                OnlineLyricDebugScreen(onBack = { activity.finish() }, viewModel = vm)
                            }
                        }
                    }
                }
            }
            val automation = instrumentation.uiAutomation
            automation.serviceInfo = automation.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
            instrumentation.waitForIdleSync()
            val rematchAction = if (miuix) {
                R.string.online_lyric_rematch_action
            } else {
                R.string.online_lyric_rematch_current_playback_action
            }
            clickLabel(activity.getString(rematchAction), scroll = true)
            awaitAttempt(vm, fast)
            clickLabel("Fixture fast lyric", scroll = true)
            eventually { vm.dialogAttempt.value?.attempt?.provider == fast }
            clickLabel(activity.getString(R.string.online_lyric_debug_use_as_main))
            eventually { vm.selectedMainResult.value?.provider == fast && vm.isApplyingSelection.value == false }
            onMain {
                assertTrue("The slow source should still be pending when the UI confirms", vm.isFetching.value == true)
                assertEquals("Fixture fast lyric", repo.liveParsedLyrics.value?.lines?.first()?.text)
            }
            allowSlow.complete(Unit)
            eventually { vm.isFetching.value == false }
            onMain { assertEquals(fast, vm.selectedMainResult.value?.provider) }
        } finally {
            onMain { activity.finish() }
        }
    }

    private suspend fun clickLabel(label: String, scroll: Boolean = false) {
        val automation = instrumentation.uiAutomation
        val deadline = SystemClock.elapsedRealtime() + 6_000
        var scrollAfter = SystemClock.elapsedRealtime() + 350
        var labels = emptyList<String>()
        while (SystemClock.elapsedRealtime() < deadline) {
            automation.clearCache()
            val nodes = buildList {
                automation.windows.forEach { window -> window.root?.let { collectVisibleNodes(it, this) } }
            }
            labels = nodes.mapNotNull { it.text?.toString() ?: it.contentDescription?.toString() }
            var node = nodes.firstOrNull {
                it.text?.toString() == label || it.contentDescription?.toString() == label
            } ?: nodes.firstOrNull {
                it.text?.contains(label) == true || it.contentDescription?.contains(label) == true
            }
            while (node != null && !node.isClickable) node = node.parent
            if (node?.isEnabled == true && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
            if (scroll && SystemClock.elapsedRealtime() >= scrollAfter) {
                val scrolled = nodes.any { it.isScrollable && it.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) }
                if (!scrolled) swipeUp()
                scrollAfter = SystemClock.elapsedRealtime() + 350
            }
            delay(75)
        }
        error("Clickable label not found: $label. Visible labels: $labels")
    }

    private fun collectVisibleNodes(node: AccessibilityNodeInfo, nodes: MutableList<AccessibilityNodeInfo>) {
        if (node.isVisibleToUser) nodes.add(node)
        for (index in 0 until node.childCount) node.getChild(index)?.let { collectVisibleNodes(it, nodes) }
    }

    private fun swipeUp() {
        val display = app.resources.displayMetrics
        val start = SystemClock.uptimeMillis()
        for (step in 0..10) {
            val action = when (step) {
                0 -> MotionEvent.ACTION_DOWN
                10 -> MotionEvent.ACTION_UP
                else -> MotionEvent.ACTION_MOVE
            }
            val event = MotionEvent.obtain(
                start, SystemClock.uptimeMillis(), action,
                display.widthPixels * 0.5f, display.heightPixels * (0.83f - 0.058f * step), 0
            )
            try {
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                instrumentation.uiAutomation.injectInputEvent(event, true)
            } finally {
                event.recycle()
            }
            SystemClock.sleep(14)
        }
    }

    private suspend fun assertReplayUsesCache() {
        val resolved = CompletableDeferred<Boolean>()
        val usedNetwork = AtomicBoolean(false)
        onMain {
            repo.updateMediaMetadata("Another song", artist, player, 0L, mediaId = "second")
            repo.updateMediaMetadata(title, artist, player, 0L, mediaId = "first")
            playback = OnlineLyricSource(app, OnlineLyricFetcher({ true }, providerLookup = { _, _ ->
                usedNetwork.set(true)
                null
            })).also { source ->
                source.fetchFor(title, artist, player) { resolved.complete(it) }
            }
        }
        assertTrue("Replaying the song should resolve from the applied cache", withTimeout(9_000) { resolved.await() })
        assertFalse(usedNetwork.get())
        onMain {
            assertEquals("Online Cache", repo.liveParsedLyrics.value?.apiPath)
            assertEquals("Original line", repo.liveParsedLyrics.value?.lines?.first()?.text)
        }
    }

    private fun viewModel(lookup: suspend (OnlineLyricProvider) -> LyricResult?) =
        newModel(OnlineLyricFetcher({ true }, providerLookup = { _, provider -> lookup(provider) }))

    private fun newModel(fetcher: OnlineLyricFetcher) = onMain {
        OnlineLyricDebugViewModel(app, fetcher).also { model = it }
    }

    private fun lyric(
        provider: OnlineLyricProvider,
        text: String = "Original line",
        translation: String? = null,
        roman: String? = null,
        isrc: String = "USAAA2600001",
        embedded: Boolean = false
    ) = LyricResult(
        api = provider.id, lyrics = "[00:01]$text", hasSyllable = false, provider = provider,
        parsedLines = listOf(LyricLine(1_000, 4_000, text, translation = translation.takeIf { embedded }, roma = roman.takeIf { embedded })),
        matchedTitle = title, matchedArtist = artist, matchedDurationMs = 180_000L, isrc = isrc,
        translationLyrics = translation?.let { "[00:01]$it" },
        romanLyrics = roman?.let { "[00:01]$it" }
    )

    private fun open(vm: OnlineLyricDebugViewModel, attempt: ProviderAttempt, role: ResultRole): OnlineLyricDebugViewModel.AttemptPreview {
        vm.openAttempt(role, attempt)
        return requireNotNull(vm.dialogAttempt.value)
    }

    private suspend fun awaitAttempt(vm: OnlineLyricDebugViewModel, provider: OnlineLyricProvider): ProviderAttempt {
        eventually { vm.attempts.value.orEmpty().any { it.provider == provider && it.result != null && it.result.error == null } }
        return onMain { vm.attempts.value.orEmpty().first { it.provider == provider && it.result != null } }
    }

    private suspend fun eventually(condition: () -> Boolean) = withTimeout(9_000) {
        while (!onMain(condition)) delay(25)
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return requireNotNull(result).getOrThrow()
    }
}
