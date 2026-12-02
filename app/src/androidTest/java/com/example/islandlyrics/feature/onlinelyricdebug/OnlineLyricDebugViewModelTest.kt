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
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

    @Test fun restartedSearchAndRapidReturnToTheSameSongInvalidateOldPreviews() = runBlocking {
        val allowSlow = CompletableDeferred<Unit>()
        val vm = viewModel { provider ->
            when (provider) {
                fast -> lyric(fast)
                slow -> {
                    allowSlow.await()
                    lyric(slow)
                }
                else -> null
            }
        }
        onMain { vm.fetchLyrics(forceRefresh = true) }
        val firstAttempt = awaitAttempt(vm, fast)
        val first = onMain { open(vm, firstAttempt, ResultRole.MAIN) }
        onMain {
            vm.fetchLyrics(forceRefresh = true)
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
    }

    @Test fun automaticCompletionPublishesOnceAndFailedCorrectionKeepsThePreviousLyrics() = runBlocking {
        val slowRelease = CompletableDeferred<Unit>()
        val correctedLyricsAvailable = AtomicBoolean(false)
        val vm = newModel(OnlineLyricFetcher({ true }, providerLookup = { query, provider ->
            when {
                query.title == "Unmatched correction" -> {
                    if (provider == fast && correctedLyricsAvailable.get()) {
                        lyric(fast, text = "New main", translation = "New translation").copy(matchedTitle = query.title)
                    } else null
                }
                provider == fast -> lyric(fast)
                provider == slow -> {
                    slowRelease.await()
                    lyric(slow)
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

        correctedLyricsAvailable.set(true)
        onMain { vm.rematchSidecarLyrics() }
        eventually { vm.isFetching.value == false }
        onMain {
            assertEquals(applied, repo.liveParsedLyrics.value)
            assertEquals(1, publications)
            assertTrue(vm.attempts.value.orEmpty().any { it.result?.translationLyrics?.contains("New translation") == true })
        }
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
            clickLabel(activity.getString(R.string.online_lyric_rematch_current_playback_action), scroll = true)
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
