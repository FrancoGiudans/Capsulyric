package com.example.islandlyrics.lyrics.cache

import android.content.Context
import android.content.ContextWrapper
import com.example.islandlyrics.lyrics.importer.LyricifyDatabaseImporter
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricResult
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SyllableInfo
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.TranslationReference
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.TranslationReferenceLine
import com.example.islandlyrics.lyrics.online.parser.OnlineLyricPresentationProcessor
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.ui.overlay.display.ParsedLyricDisplayState
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OnlineLyricCacheRecoveryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val body = "<00:01.000>Hello<00:02.000>"
    private val lyrics = "[00:01.000]$body"

    @Test
    fun successfulCorrectionStoresTheNewQueryAndLyricsTogether() {
        val dir = temporaryFolder.newFolder()
        val media = LyricRepository.MediaInfo("Player title", "Artist", "test.player", 0)
        val store = cacheStore(dir)
        store.saveLyricResult(media, media.title, media.artist, cachedResult())
        val corrected = "Corrected title" to media.artist
        val result = cachedResult().copy(lyrics = "[00:01.000]Replacement", hasSyllable = false,
            parsedLines = listOf(LyricLine(1_000, 2_000, "Replacement")))

        store.saveLyricResult(media, corrected.first, corrected.second, result, matchOverride = corrected)

        val reloaded = cacheStore(dir)
        assertEquals(corrected, reloaded.resolveQuery(media, media.title, media.artist, false))
        assertEquals(result.lyrics, reloaded.getCachedLyric(media, corrected.first, corrected.second)?.result?.lyrics)
        assertNull(reloaded.getCachedLyric(media, media.title, media.artist))
    }

    @Test
    fun legacyFailedCorrectionRecoversTheExactAppliedArtistOnlyQuery() {
        val dir = temporaryFolder.newFolder()
        val media = LyricRepository.MediaInfo("", "Artist", "test.player", 0)
        val store = cacheStore(dir)
        store.saveLyricResult(media, "", media.artist, cachedResult())
        val file = entryFile(dir, store.getLyricCacheSummaries().single().id)
        file.writeText(JSONObject(file.readText()).put("cachedAt", 1_000L)
            .put("overrideUpdatedAt", 2_000L).put("overrideTitle", "Failed title").toString())

        val reloaded = cacheStore(dir)
        assertEquals("" to media.artist, reloaded.resolveQuery(media, "", media.artist, false))
        assertNull(reloaded.getCachedLyric(media, "Failed title", media.artist))
        assertNull(reloaded.getCachedLyric(media.copy(packageName = "different.player"), "", media.artist))
        assertEquals(cachedResult().lyrics, reloaded.getCachedLyric(media, "", media.artist)?.result?.lyrics)

        reloaded.saveLyricResult(media, "", media.artist, cachedResult().copy(api = "refresh"))
        assertTrue(JSONObject(file.readText()).optString("overrideTitle").isEmpty())
        assertEquals("" to media.artist, cacheStore(dir).resolveQuery(media, "", media.artist, false))
        assertEquals("refresh", cacheStore(dir).getCachedLyric(media, "", media.artist)?.result?.api)
    }

    @Test
    fun legacyRecoveryRequiresAnOlderCompleteCachedQuery() {
        val dir = temporaryFolder.newFolder()
        val media = LyricRepository.MediaInfo("Title", "Artist", "test.player", 0)
        val store = cacheStore(dir)
        store.saveLyricResult(media, media.title, media.artist, cachedResult())
        val file = entryFile(dir, store.getLyricCacheSummaries().single().id)
        val entry = JSONObject(file.readText()).put("cachedAt", 1_000L).put("overrideTitle", "Other query")
        for (adjust in listOf<(JSONObject) -> Unit>(
            { it.put("overrideUpdatedAt", 1_000L) },
            { it.put("overrideUpdatedAt", 2_000L).remove("queryArtist") },
            { it.put("overrideUpdatedAt", 2_000L).put("lyricifyImported", true) }
        )) {
            val fixture = JSONObject(entry.toString()).also(adjust)
            file.writeText(fixture.toString())
            val reloaded = cacheStore(dir)
            assertEquals("Other query" to media.artist, reloaded.resolveQuery(media, media.title, media.artist, false))
        }
    }

    @Test
    fun interruptedSelectionRecoversBothFilesAndCanBeRetried() {
        val dir = temporaryFolder.newFolder()
        val media = LyricRepository.MediaInfo("Title", "Artist", "test.player", 0)
        val store = cacheStore(dir)
        val applied = "Applied correction" to media.artist
        val attempted = "Interrupted correction" to media.artist
        store.saveLyricResult(media, applied.first, applied.second, cachedResult(), matchOverride = applied)
        val id = store.getLyricCacheSummaries().single().id
        val file = entryFile(dir, id)
        val index = indexFile(dir)
        val journal = File(index.parentFile, "lyricify-import-transaction")
        val old = File(journal, "old").also { assertTrue(it.mkdirs()) }
        file.copyTo(File(old, "$id.json"))
        index.copyTo(File(old, "index.json"))
        File(journal, "manifest.json").writeText(JSONObject().put("ids", JSONArray(listOf(id)))
            .put("existingIds", JSONArray(listOf(id))).put("hadIndex", true).toString())
        file.writeText(JSONObject(file.readText()).put("lyrics", "uncommitted")
            .put("overrideTitle", attempted.first).put("queryTitle", attempted.first).toString())
        index.writeText(JSONObject(index.readText()).put("entries", JSONObject()).toString())
        val reloaded = cacheStore(dir)
        assertEquals(applied, reloaded.resolveQuery(media, media.title, media.artist, false))
        assertEquals(cachedResult().lyrics, reloaded.getCachedLyric(media, applied.first, applied.second)?.result?.lyrics)
        assertNull(reloaded.getCachedLyric(media, attempted.first, attempted.second))
        assertFalse(journal.exists())
        reloaded.saveLyricResult(media, attempted.first, attempted.second, cachedResult().copy(api = "retry"), matchOverride = attempted)
        assertEquals(attempted, reloaded.resolveQuery(media, media.title, media.artist, false))
        assertEquals("retry", reloaded.getCachedLyric(media, attempted.first, attempted.second)?.result?.api)
    }

    @Test
    fun cacheReloadRestoresTheDonorAndRebuildsTheSharedTranslation() {
        val dir = temporaryFolder.newFolder()
        val media = LyricRepository.MediaInfo("Title", "Artist", "test.music", 200_000)
        val original = listOf(LyricLine(1_000, 3_000, "走れ"), LyricLine(3_200, 5_000, "声を上げて"))
        val reference = TranslationReference("netease", listOf(
            TranslationReferenceLine(1_000, 1_000, ""),
            TranslationReferenceLine(1_000, 5_000, "走れ、声を上げて"),
        ))
        val incoming = cachedResult().copy(
            lyrics = "[00:01.000]走れ\n[00:03.200]声を上げて", parsedLines = original, hasSyllable = false,
            translationLyrics = "[00:01.000]跑吧，让声音响起", romanLyrics = null,
            translationReference = reference, translationUsesOwnTimeline = false,
        )
        val rule = ParserRule(media.packageName, receiveOnlineTranslation = true)
        cacheStore(dir).saveLyricResult(media, media.title, media.artist, incoming)

        val restored = requireNotNull(cacheStore(dir).getCachedLyric(media, media.title, media.artist)).result
        assertEquals(reference, restored.translationReference)
        assertFalse(restored.translationUsesOwnTimeline)
        assertEquals(original, restored.parsedLines)
        val lines = OnlineLyricPresentationProcessor.prepare(restored, rule, filterInfoLines = false).lines
        assertEquals(listOf("跑吧，让声音响起", "跑吧，让声音响起"), lines.map { it.translation })
        assertSame(lines.first().sharedTranslation, lines.last().sharedTranslation)
        assertEquals(listOf(1_000L, 3_200L), lines.first().sharedTranslation?.memberStarts)

        val file = entryFile(dir, cacheStore(dir).getLyricCacheSummaries().single().id)
        file.writeText(JSONObject(file.readText()).apply { remove("translationReference") }.toString())
        val legacy = requireNotNull(cacheStore(dir).getCachedLyric(media, media.title, media.artist)).result
        assertNull(legacy.translationReference)
        assertFalse(legacy.translationUsesOwnTimeline)
        assertEquals(original, legacy.parsedLines)
        val legacyLines = OnlineLyricPresentationProcessor.prepare(legacy, rule, filterInfoLines = false).lines
        assertEquals(listOf("跑吧，让声音响起", null), legacyLines.map { it.translation })
    }

    @Test
    fun emptyTranslationReferenceKeepsItsExactClockAfterCacheReload() {
        val dir = temporaryFolder.newFolder()
        val media = LyricRepository.MediaInfo("Title", "Artist", "test.music", 200_000)
        val reference = TranslationReference("netease", emptyList())
        val incoming = cachedResult().copy(
            lyrics = "[00:01.000]First\n[00:04.000]Second",
            parsedLines = listOf(LyricLine(1_000, 3_000, "First"), LyricLine(4_000, 6_000, "Second")),
            hasSyllable = false,
            translationLyrics = "[00:01.000]第一句\n[00:04.000]第二句",
            translationReference = reference,
            translationUsesOwnTimeline = false,
        )
        cacheStore(dir).saveLyricResult(media, media.title, media.artist, incoming)

        val restored = requireNotNull(cacheStore(dir).getCachedLyric(media, media.title, media.artist)).result
        assertEquals(reference, restored.translationReference)
        val rule = ParserRule(media.packageName, receiveOnlineTranslation = true)
        val lines = OnlineLyricPresentationProcessor.prepare(restored, rule, filterInfoLines = false).lines
        assertEquals(listOf("第一句", "第二句"), lines.map { it.translation })
        assertTrue(lines.all { it.sharedTranslation == null })
    }

    @Test
    fun legacyInlineTagsBecomeTextAndWordTiming() {
        val restored = restoreCachedEnhancedLrcLines(lyrics, listOf(LyricLine(1_000, 6_000, body)))

        assertEquals(listOf(LyricLine(1_000, 2_000, "Hello", listOf(SyllableInfo(1_000, 2_000, "Hello")))), restored)
    }

    @Test
    fun importedOffsetAndPerLineSidecarsSurviveRecovery() {
        val cached = LyricLine(2_500, 7_500, body, translation = "你好", roma = "ni hao")
        val restored = restoreCachedEnhancedLrcLines("[0:01]$body", listOf(cached)).single()

        assertEquals(2_500L, restored.startTime)
        assertEquals(3_500L, restored.endTime)
        assertEquals(listOf(SyllableInfo(2_500, 3_500, "Hello")), restored.syllables)
        assertEquals("你好", restored.translation)
        assertEquals("ni hao", restored.roma)
    }

    @Test
    fun negativeImportOffsetKeepsClampedLineAndWordTimes() {
        val first = "<00:00.100>A<00:01.000>"
        val second = "<00:02.000>B<00:03.000>"
        val restored = restoreCachedEnhancedLrcLines(
            "[00:00.100]$first\n[00:02.000]$second",
            listOf(LyricLine(0, 1_500, first), LyricLine(1_500, 6_500, second))
        )

        assertEquals(listOf(0L, 1_500L), restored.map { it.startTime })
        assertEquals(listOf(500L, 2_500L), restored.map { it.endTime })
        assertEquals(listOf(SyllableInfo(0, 500, "A")), restored.first().syllables)
        assertEquals(listOf(SyllableInfo(1_500, 2_500, "B")), restored.last().syllables)
    }

    @Test
    fun singleClampedStartRecoversOffsetFromLegacyEnd() {
        val text = "<00:00.100>A<00:01.100>"
        val restored = restoreCachedEnhancedLrcLines(
            "[00:00.100]$text", listOf(LyricLine(0, 4_900, text))
        ).single()

        assertEquals(0L, restored.startTime)
        assertEquals(900L, restored.endTime)
        assertEquals(listOf(SyllableInfo(0, 900, "A")), restored.syllables)
    }

    @Test
    fun mixedOrdinaryRowsAndBlankBoundariesAreRetained() {
        val restored = restoreCachedEnhancedLrcLines(
            "[00:00.000]\n$lyrics\n[00:03.000]Next",
            listOf(LyricLine(0, 1_000, ""), LyricLine(1_000, 3_000, body), LyricLine(3_000, 8_000, "Next"))
        )

        assertEquals(listOf("", "Hello", "Next"), restored.map { it.text })
        assertEquals(listOf(1_000L, 2_000L, 8_000L), restored.map { it.endTime })
        assertNull(restored.last().syllables)
    }

    @Test
    fun cachedOverlapFallsBackAtNextLineWithoutResettingOffset() {
        val cached = listOf(
            LyricLine(2_500, 6_500, "First", listOf(SyllableInfo(2_500, 6_500, "First")), "第一行", "first"),
            LyricLine(4_500, 5_500, "Second", listOf(SyllableInfo(4_500, 5_500, "Second")))
        )
        val restored = restoreCachedEnhancedLrcLines(
            "[00:01.000]<00:01.000>First<00:05.000>\n[00:03.000]<00:03.000>Second<00:04.000>", cached
        )

        assertEquals(cached.first().copy(endTime = 4_500, syllables = null), restored.first())
        assertEquals(cached.last(), restored.last())
        val state = ParsedLyricDisplayState.from(LyricRepository.ParsedLyricsInfo(
            lines = restored, hasSyllable = true, timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE
        ))
        assertEquals("Second", state.currentLine(5_000)!!.text)
    }

    @Test
    fun unalignableRawSourceKeepsCachedTextClockAndSidecars() {
        val cached = LyricLine(9_000, 10_000, "<00:01.000>Edited<00:02.000>", translation = "译文", roma = "roma")

        assertEquals(cached.copy(text = "Edited"), restoreCachedEnhancedLrcLines(lyrics, listOf(cached)).single())
    }

    @Test
    fun otherFormatsKeepTheirExistingTiming() {
        val lines = listOf(LyricLine(1_000, 2_000, "你好", listOf(SyllableInfo(1_000, 2_000, "你好"))))

        assertSame(lines, restoreCachedEnhancedLrcLines("[1000,1000]<0,1000,0>你好", lines))
        assertSame(lines, restoreCachedEnhancedLrcLines(null, lines))
    }

    @Test
    fun recoveredLinesAreStableOnLaterReads() {
        val restored = restoreCachedEnhancedLrcLines(lyrics, listOf(LyricLine(1_000, 6_000, body)))

        assertEquals(restored, restoreCachedEnhancedLrcLines(lyrics, restored))
        assertTrue(restored.any { !it.syllables.isNullOrEmpty() })
    }

    @Test
    fun sourceBeyondImportBudgetKeepsReadableCachedContent() {
        val oversized = lyrics + "x".repeat(LyricifyDatabaseImporter.MAX_PAYLOAD_BYTES.toInt())
        val cached = LyricLine(1_000, 6_000, body, translation = "译文")

        assertEquals(cached.copy(text = "Hello"), restoreCachedEnhancedLrcLines(oversized, listOf(cached)).single())
    }

    @Test
    fun clearingLyricsUpdatesTheIndexAndRetainsMatchAndInstrumentalSettings() {
        val filesDir = temporaryFolder.newFolder()
        val store = cacheStore(filesDir)
        val ordinary = LyricRepository.MediaInfo("Ordinary", "Artist", "test.player", 200_000)
        val customMatch = ordinary.copy(title = "Custom", rawTitle = "Custom")
        val instrumental = ordinary.copy(title = "Instrumental", rawTitle = "Instrumental")
        val lyric = cachedResult()
        store.saveLyricResult(ordinary, ordinary.title, ordinary.artist, lyric)
        store.saveLyricResult(customMatch, "Matched title", customMatch.artist, lyric,
            matchOverride = "Matched title" to customMatch.artist)
        store.markInstrumental(instrumental)
        val before = store.getLyricCacheSummaries().single { it.title == customMatch.title }
        assertTrue(before.hasCachedLyrics && before.hasTranslation && before.hasRomanization)

        store.clearLyricCache()

        val summaries = store.getLyricCacheSummaries()
        assertEquals(setOf(customMatch.title, instrumental.title), summaries.map { it.title }.toSet())
        val retainedMatch = summaries.single { it.id == before.id }
        assertTrue(retainedMatch.hasCustomMatch)
        assertFalse(retainedMatch.hasCachedLyrics)
        assertFalse(retainedMatch.hasSyllable)
        assertFalse(retainedMatch.hasTranslation)
        assertFalse(retainedMatch.hasRomanization)
        assertTrue(retainedMatch.sizeBytes < before.sizeBytes)
        assertNull(store.getEntryExportData(retainedMatch.id))
        assertEquals(1, store.getLyricCacheStats().matchOnlyCount)
        assertEquals("Matched title", store.resolveQuery(customMatch, customMatch.title, customMatch.artist, false).first)
        assertTrue(store.getCurrentSongState(instrumental, instrumental.title, instrumental.artist, false).isInstrumental)
    }

    @Test
    fun clearingRetainedImportedLyricsDropsCandidatesAndAutomaticMatchMetadata() {
        val filesDir = temporaryFolder.newFolder()
        val store = cacheStore(filesDir)
        val track = LyricRepository.MediaInfo("Imported", "Artist", "test.player", 200_000)
        store.saveLyricResult(track, track.title, track.artist, cachedResult(), matchOverride = track.title to track.artist)
        val id = store.getLyricCacheSummaries().single().id
        val file = entryFile(filesDir, id)
        val entry = JSONObject(file.readText())
        val candidate = JSONObject(entry.toString()).put("lyrics", "[00:01.000]Alternative")
        entry.put("lyricifyImported", true)
            .put("lyricifyAliases", JSONObject().put("lrcapi", "42"))
            .put("lyricifyCandidates", JSONArray().put(candidate))
        file.writeText(entry.toString())
        val indexFile = indexFile(filesDir)
        val index = JSONObject(indexFile.readText())
        index.getJSONObject("entries").getJSONObject(id).put("lyricifyImported", true)
        indexFile.writeText(index.toString())
        assertEquals(2, store.getImportedCandidates(track, track.title, track.artist).size)

        store.clearLyricCache()

        val cleared = JSONObject(file.readText())
        assertEquals(track.title, cleared.getString("overrideTitle"))
        assertEquals(track.artist, cleared.getString("overrideArtist"))
        for (field in listOf(
            "matchedAlbum", "matchedDurationMs", "providerTrackId", "isrc",
            "lyricifyImported", "lyricifyAliases", "lyricifyCandidates"
        )) {
            assertFalse(field, cleared.has(field))
        }
        assertFalse(store.hasImportedLyrics())
        assertTrue(store.getImportedCandidates(track, track.title, track.artist).isEmpty())
    }

    @Test
    fun clearingLyricsRepairsTheIndexForMissingOrUnreadableRetainedFiles() {
        val filesDir = temporaryFolder.newFolder()
        val store = cacheStore(filesDir)
        val missing = LyricRepository.MediaInfo("Missing", "Artist", "test.player", 200_000)
        val unreadable = missing.copy(title = "Unreadable", rawTitle = "Unreadable")
        for (track in listOf(missing, unreadable)) {
            store.saveLyricResult(track, track.title, track.artist, cachedResult(), matchOverride = track.title to track.artist)
        }
        val before = store.getLyricCacheSummaries().associateBy { it.title }
        val missingFile = entryFile(filesDir, before.getValue(missing.title).id)
        val unreadableFile = entryFile(filesDir, before.getValue(unreadable.title).id)
        assertTrue(missingFile.delete())
        unreadableFile.writeText("{")

        store.clearLyricCache()

        val remaining = store.getLyricCacheSummaries().associateBy { it.title }
        val stats = store.getLyricCacheStats()
        assertEquals(2, stats.matchOnlyCount)
        assertEquals(0, stats.syllableCount + stats.lineCount + stats.translationCount + stats.romanizationCount)
        for ((title, entry) in remaining) {
            assertTrue(entry.hasCustomMatch)
            assertEquals(before.getValue(title).updatedAt, entry.updatedAt)
        }
        assertEquals(0L, remaining.getValue(missing.title).sizeBytes)
        assertFalse(missingFile.exists())
        assertEquals("{", unreadableFile.readText())
    }

    @Test
    fun clearingLyricsPreservesMetadataOnlyEntriesAndRepairsStaleIndexFlags() {
        val filesDir = temporaryFolder.newFolder()
        val store = cacheStore(filesDir)
        val match = LyricRepository.MediaInfo("Match", "Artist", "test.player", 200_000)
        val instrumental = match.copy(title = "Instrumental", rawTitle = "Instrumental")
        store.saveLyricResult(match, match.title, match.artist, cachedResult(), matchOverride = match.title to match.artist)
        store.clearLyricCache()
        store.markInstrumental(instrumental)
        val entries = store.getLyricCacheSummaries()
        val indexFile = indexFile(filesDir)
        val index = JSONObject(indexFile.readText())
        val savedBodies = entries.associate { entry ->
            val file = entryFile(filesDir, entry.id)
            val body = JSONObject(file.readText()).put("updatedAt", 1_000L).toString(2)
            file.writeText(body)
            val indexed = index.getJSONObject("entries").getJSONObject(entry.id)
            indexed.put("updatedAt", 1_000L)
            if (entry.hasCustomMatch) {
                indexed.put("cachedAt", 900L).put("hasSyllable", true).put("lyricifyImported", true)
            }
            file to body
        }
        indexFile.writeText(index.toString())

        store.clearLyricCache()

        for ((file, body) in savedBodies) assertEquals(body, file.readText())
        val remaining = store.getLyricCacheSummaries()
        assertEquals(2, remaining.size)
        assertTrue(remaining.all { it.updatedAt == 1_000L && !it.hasCachedLyrics && !it.hasSyllable })
        assertEquals(1, store.getLyricCacheStats().matchOnlyCount)
        assertEquals(1, store.getLyricCacheStats().instrumentalCount)
        assertFalse(store.hasImportedLyrics())
    }

    private fun cacheStore(filesDir: File): OnlineLyricCacheStore =
        OnlineLyricCacheStore(object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = filesDir
        })

    private fun entryFile(filesDir: File, id: String): File =
        File(filesDir, "cache_store/lyrics/${id.take(2)}/$id.json")

    private fun indexFile(filesDir: File): File = File(filesDir, "cache_store/index.json")

    private fun cachedResult(): LyricResult = LyricResult(
        api = "LrcApi",
        lyrics = lyrics,
        parsedLines = listOf(LyricLine(1_000, 2_000, "Hello", listOf(SyllableInfo(1_000, 2_000, "Hello")))),
        hasSyllable = true,
        provider = OnlineLyricProvider.LrcApi,
        matchedAlbum = "Album",
        matchedDurationMs = 200_000,
        providerTrackId = "42",
        isrc = "TEST",
        translationLyrics = "[00:01.000]你好",
        romanLyrics = "[00:01.000]ni hao"
    )
}
