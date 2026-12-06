package com.example.islandlyrics.lyrics.online

import com.example.islandlyrics.lyrics.online.provider.AppleMusicCatalogAlias
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.lyrics.online.selection.OnlineLyricSelector
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.runtime.metadata.isSameTrackForOnlineFetch
import com.example.islandlyrics.runtime.metadata.needsMetadataStabilizationDelay
import com.example.islandlyrics.runtime.metadata.shouldRefetchOnMetadataEnriched
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineLyricRacingAndMetadataTest {

    @Test
    fun exhaustiveSearchPublishesIndependentSnapshotsBeforeTheSlowSource() = runBlocking {
        val fast = OnlineLyricProvider.Lrclib
        val slow = OnlineLyricProvider.QQMusic
        for (smart in listOf(false, true)) {
            val release = CompletableDeferred<Unit>()
            val first = CompletableDeferred<OnlineLyricFetcher.DiagnosticProgress>()
            val fetcher = OnlineLyricFetcher({ true }, providerLookup = { query, provider ->
                if (provider == slow) release.await()
                OnlineLyricFetcher.LyricResult(provider.id, "[00:01]line",
                    listOf(OnlineLyricFetcher.LyricLine(1000, 2000, "line")), provider == slow, provider = provider,
                    matchedTitle = query.title, matchedArtist = query.artist)
            })
            val order = listOf(slow, fast)
            val disabled = OnlineLyricProvider.entries.filterNot { it in order }.map { it.id }.toSet()
            suspend fun fetch(progress: ((OnlineLyricFetcher.DiagnosticProgress) -> Unit)?) = fetcher.fetchLyrics(
                "Title", "Artist", providerOrderIds = order.map { it.id }, disabledProviderIds = disabled,
                useSmartSelection = smart, collectAllResults = true, onDiagnosticProgress = progress)
            val pending = async { fetch { first.complete(it) } }
            val early = withTimeout(4000) { first.await() }
            assertFalse(pending.isCompleted)
            val preview = requireNotNull(early.attempts.single().result)
            val originalScore = preview.score
            assertEquals(fast, early.usableMain?.provider)
            release.complete(Unit)
            val complete = pending.await()
            val baseline = fetch(null)
            assertEquals(baseline.bestResult, complete.bestResult)
            assertEquals(baseline.attempts.map { it.copy(durationMs = 0) }, complete.attempts.map { it.copy(durationMs = 0) })
            assertEquals(order, complete.attempts.map { it.provider })
            assertEquals(originalScore, preview.score)
            if (!smart) {
                assertEquals(150, originalScore)
                assertEquals(0, complete.attempts.last().result?.score)
            }
        }
    }

    @Test
    fun cleanTitleStreamsWhileExactIsPendingAndAliasesKeepTheirExistingOrder() = runBlocking {
        val provider = OnlineLyricProvider.QQMusic
        val exactTitle = "A song (Studio)"
        val alias = AppleMusicCatalogAlias("Localized song", "Artist", "Album", 180_000, "123", null, "jp")
        val exactRelease = CompletableDeferred<Unit>()
        val aliasStarted = CompletableDeferred<Unit>()
        val cleanReported = CompletableDeferred<OnlineLyricFetcher.DiagnosticProgress>()
        val fetcher = OnlineLyricFetcher({ true }, providerLookup = { query, source ->
            when (query.title) {
                exactTitle -> exactRelease.await()
                alias.title -> aliasStarted.complete(Unit)
            }
            OnlineLyricFetcher.LyricResult(source.id, "[00:01]${query.title}",
                listOf(OnlineLyricFetcher.LyricLine(1000, 2000, query.title)), false, provider = source,
                matchedTitle = query.title, matchedArtist = query.artist)
        })
        val pending = async {
            fetcher.fetchLyrics(
                title = exactTitle, artist = "Artist", album = "Album",
                cachedAppleAliases = listOf(alias), collectAllResults = true,
                disabledProviderIds = OnlineLyricProvider.entries.filterNot { it == provider }.map { it.id }.toSet(),
                onDiagnosticProgress = { progress ->
                    if (progress.attempts.any { it.queryVariant == "clean_title" }) cleanReported.complete(progress)
                }
            )
        }
        val early = withTimeout(4_000) { cleanReported.await() }
        assertEquals("A song", early.attempts.single().queryTitle)
        assertFalse(aliasStarted.isCompleted)
        exactRelease.complete(Unit)
        withTimeout(4_000) { aliasStarted.await() }
        val outcome = pending.await()
        assertEquals(setOf("exact", "clean_title", "apple_alias:jp"), outcome.attempts.filter { it.provider == provider }
            .map { it.queryVariant }.toSet())
    }

    @Test
    fun diagnosticTimeoutKeepsCompletedSourcesAndReportsUnfinishedProviders() = runBlocking {
        val fast = OnlineLyricProvider.QQMusic
        val slow = OnlineLyricProvider.Kugou
        val reported = mutableListOf<OnlineLyricProvider>()
        val attempts = OnlineLyricFetcher().raceProviders(
            OnlineLyricFetcher.LyricQuery("Title", "Artist"), listOf(fast, slow), false, "exact", true, true,
            fetchTimeoutMs = 150, onAttemptCompleted = { reported += it.provider }
        ) { provider ->
            if (provider == slow) CompletableDeferred<Unit>().await()
            null
        }
        assertEquals(listOf(fast), reported)
        assertEquals(listOf(fast, slow), attempts.map { it.provider })
        assertTrue(attempts.last().result?.error.orEmpty().contains("Timed out"))
    }

    @Test
    fun smartRaceWaitsForSlowerSyllableProviderInsteadOfCancellingAfterFastPlainLrc() = runBlocking {
        val fetcher = OnlineLyricFetcher()
        val query = OnlineLyricFetcher.LyricQuery(
            title = "打上花火",
            artist = "DAOKO × 米津玄師",
            album = "打上花火",
            durationMs = 289_000L
        )
        val providers = listOf(OnlineLyricProvider.Lrclib, OnlineLyricProvider.QQMusic)

        val attempts = fetcher.raceProviders(
            query = query,
            providerOrder = providers,
            usedCleanTitleFallback = false,
            queryVariant = "exact",
            collectAllResults = false,
            useSmartSelection = true,
            fetchTimeoutMs = 2_000L,
            syllableGracePeriodMs = 80L,
            lrcWaitForSyllableMs = 800L,
            plainNoSyllableGraceMs = 50L
        ) { provider ->
            when (provider) {
                OnlineLyricProvider.Lrclib -> {
                    delay(20L)
                    OnlineLyricFetcher.LyricResult(
                        api = "LRCLIB",
                        lyrics = "[00:01.00]あの日見渡した渚を",
                        parsedLines = listOf(OnlineLyricFetcher.LyricLine(1_000L, 4_000L, "あの日見渡した渚を")),
                        hasSyllable = false,
                        provider = OnlineLyricProvider.Lrclib,
                        matchedTitle = "打上花火",
                        matchedArtist = "DAOKO × 米津玄師",
                        matchedAlbum = "打上花火",
                        matchedDurationMs = 289_000L
                    )
                }
                OnlineLyricProvider.QQMusic -> {
                    delay(180L)
                    OnlineLyricFetcher.LyricResult(
                        api = "QQMusic",
                        lyrics = "[1000,3000]あ(1000,500)の(1500,500)日(2000,1000)",
                        parsedLines = listOf(
                            OnlineLyricFetcher.LyricLine(
                                startTime = 1_000L,
                                endTime = 4_000L,
                                text = "あの日",
                                syllables = listOf(
                                    OnlineLyricFetcher.SyllableInfo(1_000L, 1_500L, "あ"),
                                    OnlineLyricFetcher.SyllableInfo(1_500L, 2_000L, "の"),
                                    OnlineLyricFetcher.SyllableInfo(2_000L, 3_000L, "日")
                                )
                            )
                        ),
                        hasSyllable = true,
                        provider = OnlineLyricProvider.QQMusic,
                        matchedTitle = "打上花火",
                        matchedArtist = "DAOKO/米津玄师",
                        matchedAlbum = "打上花火",
                        matchedDurationMs = 289_000L
                    )
                }
                else -> null
            }
        }

        val selected = OnlineLyricSelector().selectBestResult(
            attempts = attempts,
            targetTitle = query.title,
            targetArtist = query.artist,
            providerOrder = providers,
            useSmartSelection = true,
            targetAlbum = query.album,
            targetDurationMs = query.durationMs
        )

        assertEquals(OnlineLyricProvider.QQMusic, selected?.provider)
        assertTrue(selected?.hasSyllable == true)
    }

    @Test
    fun priorityRaceNeverCancelsHigherPriorityProviderWhenLowerPriorityFinishesFirst() = runBlocking {
        val fetcher = OnlineLyricFetcher()
        val query = OnlineLyricFetcher.LyricQuery(
            title = "Song",
            artist = "Artist",
            album = "Album",
            durationMs = 200_000L
        )
        val providers = listOf(OnlineLyricProvider.QQMusic, OnlineLyricProvider.Lrclib)

        val attempts = fetcher.raceProviders(
            query = query,
            providerOrder = providers,
            usedCleanTitleFallback = false,
            queryVariant = "exact",
            collectAllResults = false,
            useSmartSelection = false,
            fetchTimeoutMs = 2_000L,
            prioritySidecarGraceMs = 50L
        ) { provider ->
            when (provider) {
                OnlineLyricProvider.Lrclib -> {
                    delay(20L)
                    OnlineLyricFetcher.LyricResult(
                        api = "LRCLIB",
                        lyrics = "[00:01.00]plain",
                        parsedLines = listOf(OnlineLyricFetcher.LyricLine(1_000L, 2_000L, "plain")),
                        hasSyllable = false,
                        provider = OnlineLyricProvider.Lrclib,
                        matchedTitle = "Song",
                        matchedArtist = "Artist",
                        matchedAlbum = "Album",
                        matchedDurationMs = 200_000L
                    )
                }
                OnlineLyricProvider.QQMusic -> {
                    delay(180L)
                    OnlineLyricFetcher.LyricResult(
                        api = "QQMusic",
                        lyrics = "[00:01.00]qq",
                        parsedLines = listOf(OnlineLyricFetcher.LyricLine(1_000L, 2_000L, "qq")),
                        hasSyllable = false,
                        provider = OnlineLyricProvider.QQMusic,
                        matchedTitle = "Song",
                        matchedArtist = "Artist",
                        matchedAlbum = "Album",
                        matchedDurationMs = 200_000L
                    )
                }
                else -> null
            }
        }

        val selected = OnlineLyricSelector().selectBestResult(
            attempts = attempts,
            targetTitle = query.title,
            targetArtist = query.artist,
            providerOrder = providers,
            useSmartSelection = false,
            targetAlbum = query.album,
            targetDurationMs = query.durationMs
        )

        assertEquals(OnlineLyricProvider.QQMusic, selected?.provider)
    }

    @Test
    fun delayedMetadataStabilizationAndEnrichmentRefetchRules() {
        val initialIncomplete = LyricRepository.MediaInfo(
            title = "打上花火",
            artist = "DAOKO × 米津玄師",
            packageName = "com.example.player",
            duration = 0L,
            album = ""
        )
        val enriched = initialIncomplete.copy(duration = 289_000L, album = "打上花火")
        val onlineParsed = LyricRepository.ParsedLyricsInfo(
            lines = listOf(OnlineLyricFetcher.LyricLine(1_000L, 2_000L, "line")),
            hasSyllable = false,
            sourceLabel = "Netease",
            apiPath = "Online API",
            timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE
        )

        assertTrue(needsMetadataStabilizationDelay(initialIncomplete))
        assertFalse(needsMetadataStabilizationDelay(enriched))

        // Late mediaId enrichment ("" -> "900463142") on the same song must NOT drop the online fetch!
        val initialEmptyMediaId = LyricRepository.MediaInfo(
            title = "新地球",
            artist = "林俊杰",
            packageName = "com.tencent.freemusic",
            duration = 0L,
            mediaId = ""
        )
        val lateMediaIdPopulated = initialEmptyMediaId.copy(duration = 277_000L, mediaId = "900463142")
        assertTrue(isSameTrackForOnlineFetch(initialEmptyMediaId, lateMediaIdPopulated))
        assertFalse(isSameTrackForOnlineFetch(lateMediaIdPopulated, lateMediaIdPopulated.copy(mediaId = "999999")))

        // Active in-flight fetch must NOT be interrupted mid-flight
        assertFalse(
            shouldRefetchOnMetadataEnriched(
                previous = initialIncomplete,
                updated = enriched,
                isOnlineFetching = true,
                resolveState = LyricRepository.LyricResolveState.PENDING,
                currentParsed = null,
                lastMatchedDurationMs = null
            )
        )

        // Initial fetch failed without duration/album -> retry with enriched metadata
        assertTrue(
            shouldRefetchOnMetadataEnriched(
                previous = initialIncomplete,
                updated = enriched,
                isOnlineFetching = false,
                resolveState = LyricRepository.LyricResolveState.NOT_FOUND,
                currentParsed = null,
                lastMatchedDurationMs = null
            )
        )

        // Initial fetch picked a wrong-duration version (e.g. TV size 90s vs 289s) -> refetch
        assertTrue(
            shouldRefetchOnMetadataEnriched(
                previous = initialIncomplete,
                updated = enriched,
                isOnlineFetching = false,
                resolveState = LyricRepository.LyricResolveState.FOUND,
                currentParsed = onlineParsed,
                lastMatchedDurationMs = 90_000L
            )
        )

        // Initial fetch already matched the right duration -> no unnecessary refetch
        assertFalse(
            shouldRefetchOnMetadataEnriched(
                previous = initialIncomplete,
                updated = enriched,
                isOnlineFetching = false,
                resolveState = LyricRepository.LyricResolveState.FOUND,
                currentParsed = onlineParsed,
                lastMatchedDurationMs = 289_500L
            )
        )
    }
}
