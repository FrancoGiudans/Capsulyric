package com.example.islandlyrics.lyrics.online.parser

import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.rules.ParserRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineLyricSidecarMergerTest {
    @Test
    fun simplifiesSpellingAndIgnoresExplicitRolesOnlyForMatching() {
        val lines = mergeLrcTranslation(
            main = "[00:01.000]男：晚風\n[00:02.500]女：吹過",
            donor = "[00:01.000]晚风吹过",
            translation = "[00:01.000]The evening breeze blew",
        )

        assertEquals(listOf("男：晚風", "女：吹過"), lines.map { it.text })
        assertEquals(listOf("The evening breeze blew", "The evening breeze blew"), lines.map { it.translation })
        assertEquals(listOf(1_000L, 2_500L), lines.first().sharedTranslation?.memberStarts)
        assertSame(lines[0].sharedTranslation, lines[1].sharedTranslation)
    }

    @Test
    fun timestampPlaceholdersDoNotBlockSplitMatchesOrBecomePartOfTheGroup() {
        val lines = mergeLrcTranslation(
            main = "[00:01.000]走れ\n[00:02.500]\n[00:02.500]声を上げて\n[00:06.000]最後の行",
            donor = "[00:01.000]\n[00:01.000]走れ声を上げて\n[00:06.000]最後の行",
            translation = "[00:01.000]跑吧，让声音响起\n[00:06.000]最后一句",
        )

        assertEquals(listOf("跑吧，让声音响起", null, "跑吧，让声音响起", "最后一句"), lines.map { it.translation })
        assertEquals(LyricLine(2_500, 2_500, ""), lines[1])
        assertEquals(listOf(1_000L, 2_500L), lines.first().sharedTranslation?.memberStarts)
        assertSame(lines[0].sharedTranslation, lines[2].sharedTranslation)
    }

    @Test
    fun pairsDifferentSpellingsBetweenAnchorsUsingTheEstablishedClockOffset() {
        val lines = mergeLrcTranslation(
            main = "[00:01.000]夜明け\n[00:04.000]君を待つ\n[00:08.000]Stay (yeah)\n[00:12.000]最後の行",
            donor = "[00:03.000]夜明け\n[00:06.200]きみを待つ\n[00:10.250]Stay\n[00:14.000]最後の行",
            translation = "[00:03.000]黎明\n[00:06.200]等着你\n[00:10.250]留下来\n[00:14.000]最后一句",
        )

        assertEquals(listOf("黎明", "等着你", "留下来", "最后一句"), lines.map { it.translation })
        assertTrue(lines.all { it.sharedTranslation == null })
    }

    @Test
    fun mainAndDonorCanShareAnExactClockWithoutTextAnchors() {
        val lines = mergeLrcTranslation(
            main = "[00:01.000]綺麗だね\n[00:04.000]君を待つ",
            donor = "[00:01.000]奇麗だね\n[00:04.000]きみを待つ",
            translation = "[00:01.000]真好看\n[00:04.000]等着你",
        )

        assertEquals(listOf("真好看", "等着你"), lines.map { it.translation })
        assertTrue(lines.all { it.sharedTranslation == null })
    }

    @Test
    fun emptyReferenceRequiresTheCompleteExactClock() {
        val main = "[00:01.000]First line\n[00:04.000]Second line"
        val first = "[00:01.000]第一句"
        val second = "[00:04.000]第二句"
        val exact = mergeLrcTranslation(main, null, "$first\n$second")
        assertEquals(listOf("第一句", "第二句"), exact.map { it.translation })
        assertTrue(exact.all { it.sharedTranslation == null })

        for (unverifiedClock in listOf(first, "$first\n[00:04.010]第二句", "$first\n[00:01.000]冲突译文\n$second")) {
            assertTrue(mergeLrcTranslation(main, null, unverifiedClock).all { it.translation == null })
        }
    }

    @Test
    fun timingCannotOverrideConflictingDonorRowsOrInventAMatchAcrossASplit() {
        val sharedStart = mergeLrcTranslation(
            main = "[00:01.000]第一句\n[00:04.000]第二句",
            donor = "[00:01.000]另一个唱词\n[00:01.000]第一句\n[00:04.000]第二句",
            translation = "[00:01.000]不能确定\n[00:04.000]可用译文",
        )
        assertEquals(listOf(null, "可用译文"), sharedStart.map { it.translation })

        val split = mergeLrcTranslation(
            main = "[00:01.000]第一句\n[00:04.000]半句\n[00:05.000]另半句\n[00:08.000]完",
            donor = "[00:01.000]第一句\n[00:04.000]写法不同，且无法判断覆盖几行\n[00:08.000]完",
            translation = "[00:01.000]开始\n[00:04.000]不能确定\n[00:08.000]结束",
        )
        assertEquals(listOf("开始", null, null, "结束"), split.map { it.translation })

        val crossedText = mergeLrcTranslation(
            main = "[00:01.000]开头\n[00:04.000]白云\n[00:06.000]小船\n[00:09.000]结尾",
            donor = "[00:01.000]开头\n[00:04.000]小船\n[00:06.000]白云\n[00:09.000]结尾",
            translation = "[00:01.000]开始\n[00:04.000]Small boat\n[00:06.000]White cloud\n[00:09.000]结束",
        )
        assertEquals(listOf("开始", null, null, "结束"), crossedText.map { it.translation })
    }

    @Test
    fun matchesOneTranslationAcrossSplitOriginalRowsWithADifferentSourceClock() {
        val phrase = "奔跑吧 就用这样的步幅，奔跑吧 让声音轰响吧"
        val mainRows = listOf(
            LyricLine(1_000, 2_800, "まだ知らない朝"),
            LyricLine(4_000, 5_950, "走れ その歩幅で"),
            LyricLine(6_250, 8_100, "走れ 声 轟かせてくれ"),
            LyricLine(8_500, 10_900, "音のない場所"),
            LyricLine(11_000, 13_000, "君と今を紡ぐ"),
        )
        val main = result(OnlineLyricProvider.Kugou, "Kugou").copy(parsedLines = mainRows)
        val donor = result(
            OnlineLyricProvider.Netease, "Netease",
            translationLyrics = "[00:03.000]未知的清晨\n[00:06.000]$phrase\n[00:13.000]和你编织当下",
        ).copy(parsedLines = listOf(
            LyricLine(3_000, 4_800, "まだ知らない朝"),
            LyricLine(6_000, 10_100, "走れ　その歩幅で、走れ 声 轟かせてくれ"),
            LyricLine(10_500, 12_900, "音のない場所"),
            LyricLine(13_000, 15_000, "君と今を紡ぐ"),
        ))
        val rule = ParserRule("test.music", receiveOnlineTranslation = true)
        val automatic = OnlineLyricSidecarMerger.mergeSidecarsFromAttempts(
            main, listOf(attempt(main), attempt(donor)), rule, "Song", "Artist",
        )
        val manual = OnlineLyricSidecarMerger.combineSidecars(main, donor, null)
        assertEquals(manual.translationReference, automatic.translationReference)
        assertEquals(OnlineLyricProvider.Netease.id, automatic.translationReference?.providerId)
        val lines = OnlineLyricPresentationProcessor.prepare(automatic, rule, filterInfoLines = false).lines

        assertEquals(listOf("未知的清晨", phrase, phrase, null, "和你编织当下"), lines.map { it.translation })
        assertEquals(lines, OnlineLyricPresentationProcessor.prepare(manual, rule, filterInfoLines = false).lines)
        assertEquals(mainRows, lines.map { it.copy(translation = null, sharedTranslation = null) })
        val group = requireNotNull(lines[1].sharedTranslation)
        assertSame(group, lines[2].sharedTranslation)
        assertEquals(listOf(4_000L, 6_250L), group.memberStarts)
        assertEquals(8_100L, group.endTime)
        assertEquals(
            mainRows, OnlineLyricSidecarMerger.withSidecars(automatic, rule.copy(receiveOnlineTranslation = false)),
        )
    }

    @Test
    fun ambiguousRepeatedOriginalsAndACloserDifferentLineAreNotFilled() {
        val main = result(OnlineLyricProvider.Kugou, "Kugou").copy(parsedLines = listOf(
            LyricLine(1_000, 1_320, "走れ"),
            LyricLine(1_380, 1_800, "声を上げて"),
            LyricLine(1_850, 2_190, "諦めるほど", translation = "旧错配"),
            LyricLine(2_210, 2_600, "走れ"),
            LyricLine(2_700, 3_100, "声を上げて"),
        ))
        val donor = result(
            OnlineLyricProvider.Netease, "Netease", translationLyrics = "[00:01.850]跑吧，让声音响起",
        ).copy(parsedLines = listOf(LyricLine(1_850, 3_200, "走れ、声を上げて")))
        val merged = OnlineLyricSidecarMerger.combineSidecars(main, donor, null)

        val lines = OnlineLyricSidecarMerger.withSidecars(merged, ParserRule("test.music", receiveOnlineTranslation = true))

        assertEquals(List(5) { null }, lines.map { it.translation })
        assertEquals(List(5) { null }, lines.map { it.sharedTranslation })
    }

    @Test
    fun usesOriginalDonorWhenRecombiningAPreviouslyComposedResult() {
        val main = result(OnlineLyricProvider.Kugou, "Kugou")
        val donor = result(OnlineLyricProvider.Netease, "Netease", translationLyrics = "[00:01.00]正确译文")
        val composed = OnlineLyricSidecarMerger.combineSidecars(main, donor, null)
        val nextMain = result(OnlineLyricProvider.QQMusic, "QQMusic")

        assertSame(composed.translationReference, OnlineLyricSidecarMerger.combineSidecars(nextMain, composed, null).translationReference)
        val legacy = composed.copy(translationReference = null)
        assertNull(OnlineLyricSidecarMerger.combineSidecars(nextMain, legacy, null).translationReference)
    }

    @Test
    fun conflictingDonorTranslationsWithTheSameTimestampRemainUnassigned() {
        val main = result(OnlineLyricProvider.Kugou, "Kugou")
        val donor = result(
            OnlineLyricProvider.Netease, "Netease",
            translationLyrics = "[00:01.00]第一个版本\n[00:01.00]第二个版本",
        )
        val merged = OnlineLyricSidecarMerger.combineSidecars(main, donor, null)
        assertNull(OnlineLyricSidecarMerger.withSidecars(
            merged, ParserRule("test.music", receiveOnlineTranslation = true),
        ).single().translation)
    }

    @Test
    fun refreshingTheSameOriginalTimelineKeepsTheProviderSidecarBehavior() {
        val refreshed = result(
            OnlineLyricProvider.Netease, "Netease",
            translationLyrics = "[00:01.00]第一个版本\n[00:01.00]第二个版本",
        )
        val cachedMain = refreshed.copy(
            parsedLines = refreshed.parsedLines?.map { it.copy(endTime = 2_500) },
            translationLyrics = null,
            translationUsesOwnTimeline = false,
        )
        val merged = OnlineLyricSidecarMerger.combineSidecars(cachedMain, refreshed, null)

        assertNull(merged.translationReference)
        assertTrue(merged.translationUsesOwnTimeline)
        assertEquals("第二个版本", OnlineLyricSidecarMerger.withSidecars(
            merged, ParserRule("test.music", receiveOnlineTranslation = true),
        ).single().translation)
    }

    @Test
    fun mergesSidecarsFromProvidersDifferentFromMainLyricSource() {
        val main = result(
            provider = OnlineLyricProvider.LrcApi,
            api = "LrcApi"
        )
        val translation = result(
            provider = OnlineLyricProvider.Netease,
            api = "Netease",
            translationLyrics = "[00:01.00]翻译歌词"
        )
        val romanization = result(
            provider = OnlineLyricProvider.QQMusic,
            api = "QQMusic",
            romanLyrics = "[00:01.20]pin yin"
        )
        val attempts = listOf(
            attempt(main),
            attempt(translation),
            attempt(romanization)
        )
        val rule = ParserRule(
            packageName = "test.music",
            receiveOnlineTranslation = true,
            receiveOnlineRomanization = true
        )

        val merged = OnlineLyricSidecarMerger.mergeSidecarsFromAttempts(
            main = main,
            attempts = attempts,
            rule = rule,
            targetTitle = "Song",
            targetArtist = "Artist"
        )
        val lines = OnlineLyricSidecarMerger.withSidecars(
            result = merged,
            rule = rule
        )

        assertEquals("[00:01.00]翻译歌词", merged.translationLyrics)
        assertEquals("[00:01.20]pin yin", merged.romanLyrics)
        assertNotNull(lines.single().translation)
        assertEquals("翻译歌词", lines.single().translation)
        assertEquals("pin yin", lines.single().roma)
    }

    @Test
    fun filtersSidecarCopyrightAndPlaceholdersWhenEnabled() {
        val resultWithNoise = OnlineLyricFetcher.LyricResult(
            api = "QQMusic",
            lyrics = "[00:00.80]First sung line\n[00:05.00]Second sung line",
            parsedLines = listOf(
                OnlineLyricFetcher.LyricLine(startTime = 800L, endTime = 4_000L, text = "First sung line"),
                OnlineLyricFetcher.LyricLine(startTime = 5_000L, endTime = 8_000L, text = "Second sung line")
            ),
            hasSyllable = false,
            provider = OnlineLyricProvider.QQMusic,
            translationLyrics = """
                [00:00.00]腾讯音乐享有本翻译作品的著作权
                [00:00.80]//
                [00:05.00]第二句翻译
            """.trimIndent()
        )
        val rule = ParserRule(
            packageName = "test.music",
            receiveOnlineTranslation = true
        )

        val filtered = OnlineLyricSidecarMerger.withSidecars(
            result = resultWithNoise,
            rule = rule,
            filterInfoLines = true
        )

        assertNull(filtered[0].translation)
        assertEquals("第二句翻译", filtered[1].translation)
    }

    @Test
    fun doesNotFallbackToCoverRomanizationWhenOriginalHasNoRomanization() {
        val mainOriginal = OnlineLyricFetcher.LyricResult(
            api = "QQMusic",
            lyrics = "[00:01.00]あの日見渡した渚を",
            parsedLines = listOf(
                OnlineLyricFetcher.LyricLine(1_000L, 4_000L, "あの日見渡した渚を")
            ),
            hasSyllable = true,
            provider = OnlineLyricProvider.QQMusic,
            matchedTitle = "打上花火",
            matchedArtist = "DAOKO/米津玄师",
            matchedAlbum = "打上花火",
            matchedDurationMs = 289_000L,
            translationLyrics = "[00:01.00]那天眺望过的海岸"
        )
        val coverWithRoman = OnlineLyricFetcher.LyricResult(
            api = "Netease",
            lyrics = "[00:01.00]あの日見渡した渚を",
            parsedLines = listOf(
                OnlineLyricFetcher.LyricLine(1_000L, 4_000L, "あの日見渡した渚を")
            ),
            hasSyllable = false,
            provider = OnlineLyricProvider.Netease,
            matchedTitle = "打上花火",
            matchedArtist = "某翻唱歌手",
            matchedAlbum = "翻唱合集",
            matchedDurationMs = 289_000L,
            romanLyrics = "[00:01.00]cover roma"
        )
        val rule = ParserRule(
            packageName = "test.music",
            receiveOnlineTranslation = true,
            receiveOnlineRomanization = true
        )

        val merged = OnlineLyricSidecarMerger.mergeSidecarsFromAttempts(
            main = mainOriginal,
            attempts = listOf(attempt(mainOriginal), attempt(coverWithRoman)),
            rule = rule,
            targetTitle = "打上花火",
            targetArtist = "DAOKO × 米津玄師",
            targetAlbum = "打上花火",
            targetDurationMs = 289_000L
        )

        assertEquals("[00:01.00]那天眺望过的海岸", merged.translationLyrics)
        assertNull(merged.romanLyrics)
    }

    @Test
    fun mergesOriginalRomanizationAcrossTraditionalArtistAndMultiplicationSeparator() {
        val mainOriginal = OnlineLyricFetcher.LyricResult(
            api = "QQMusic",
            lyrics = "[00:01.00]あの日見渡した渚を",
            parsedLines = listOf(
                OnlineLyricFetcher.LyricLine(1_000L, 4_000L, "あの日見渡した渚を")
            ),
            hasSyllable = true,
            provider = OnlineLyricProvider.QQMusic,
            matchedTitle = "打上花火",
            matchedArtist = "DAOKO/米津玄师",
            matchedDurationMs = 289_000L,
            translationLyrics = "[00:01.00]那天眺望过的海岸"
        )
        val neteaseOriginalWithRoman = OnlineLyricFetcher.LyricResult(
            api = "Netease",
            lyrics = "[00:01.00]あの日見渡した渚を",
            parsedLines = listOf(
                OnlineLyricFetcher.LyricLine(1_000L, 4_000L, "あの日見渡した渚を")
            ),
            hasSyllable = false,
            provider = OnlineLyricProvider.Netease,
            matchedTitle = "打上花火",
            matchedArtist = "DAOKO / 米津玄師",
            matchedDurationMs = 289_500L,
            romanLyrics = "[00:01.00]a no hi mi wa ta shi ta"
        )
        val rule = ParserRule(
            packageName = "test.music",
            receiveOnlineTranslation = true,
            receiveOnlineRomanization = true
        )

        val merged = OnlineLyricSidecarMerger.mergeSidecarsFromAttempts(
            main = mainOriginal,
            attempts = listOf(attempt(mainOriginal), attempt(neteaseOriginalWithRoman)),
            rule = rule,
            targetTitle = "打上花火",
            targetArtist = "DAOKO × 米津玄師",
            targetDurationMs = 289_000L
        )

        assertEquals("[00:01.00]a no hi mi wa ta shi ta", merged.romanLyrics)
    }

    @Test
    fun rejectsSidecarWithLargeDurationDriftAndPreservesArtistsContainingXOrFt() {
        val main = OnlineLyricFetcher.LyricResult(
            api = "QQMusic",
            lyrics = "[00:01.00]Lyric",
            parsedLines = listOf(OnlineLyricFetcher.LyricLine(1_000L, 2_000L, "Lyric")),
            hasSyllable = true,
            provider = OnlineLyricProvider.QQMusic,
            matchedTitle = "Cruel Summer",
            matchedArtist = "Taylor Swift",
            matchedDurationMs = 178_000L
        )
        val driftedSidecar = OnlineLyricFetcher.LyricResult(
            api = "Netease",
            lyrics = "[00:01.00]Lyric",
            parsedLines = listOf(OnlineLyricFetcher.LyricLine(1_000L, 2_000L, "Lyric")),
            hasSyllable = false,
            provider = OnlineLyricProvider.Netease,
            matchedTitle = "Cruel Summer",
            matchedArtist = "Taylor Swift",
            matchedDurationMs = 210_000L,
            translationLyrics = "[00:01.00]错版翻译"
        )
        val alignedSidecar = driftedSidecar.copy(
            provider = OnlineLyricProvider.Kugou,
            api = "Kugou",
            matchedDurationMs = 179_000L,
            translationLyrics = "[00:01.00]正确翻译"
        )
        val rule = ParserRule(
            packageName = "test.music",
            receiveOnlineTranslation = true
        )

        val merged = OnlineLyricSidecarMerger.mergeSidecarsFromAttempts(
            main = main,
            attempts = listOf(attempt(main), attempt(driftedSidecar), attempt(alignedSidecar)),
            rule = rule,
            targetTitle = "Cruel Summer",
            targetArtist = "Taylor Swift",
            targetDurationMs = 178_000L
        )

        assertEquals("[00:01.00]正确翻译", merged.translationLyrics)
    }

    @Test
    fun doesNotMergeStudioSidecarsIntoTheFirstTakeMainLyricEvenWithSameDuration() {
        val tftMain = OnlineLyricFetcher.LyricResult(
            api = "QQMusic",
            lyrics = "[00:18.00]誰が袖に咲く幻花",
            parsedLines = listOf(OnlineLyricFetcher.LyricLine(18_000L, 22_000L, "誰が袖に咲く幻花")),
            hasSyllable = false,
            provider = OnlineLyricProvider.QQMusic,
            matchedTitle = "残響散歌 - From THE FIRST TAKE",
            matchedArtist = "Aimer",
            matchedAlbum = "残響散歌 - From THE FIRST TAKE",
            matchedDurationMs = 184_952L
        )
        val studioSidecar = OnlineLyricFetcher.LyricResult(
            api = "Netease",
            lyrics = "[00:01.00]誰が袖に咲く幻花",
            parsedLines = listOf(OnlineLyricFetcher.LyricLine(1_000L, 5_000L, "誰が袖に咲く幻花")),
            hasSyllable = false,
            provider = OnlineLyricProvider.Netease,
            matchedTitle = "残響散歌",
            matchedArtist = "Aimer",
            matchedAlbum = "残響散歌",
            matchedDurationMs = 184_000L,
            translationLyrics = "[00:01.00]错轴录音室版翻译",
            romanLyrics = "[00:01.00]ta ga so de ni sa ku"
        )
        val rule = ParserRule(
            packageName = "test.music",
            receiveOnlineTranslation = true,
            receiveOnlineRomanization = true
        )

        val merged = OnlineLyricSidecarMerger.mergeSidecarsFromAttempts(
            main = tftMain,
            attempts = listOf(attempt(tftMain), attempt(studioSidecar)),
            rule = rule,
            targetTitle = "残響散歌 - From THE FIRST TAKE",
            targetArtist = "Aimer",
            targetDurationMs = 184_952L
        )

        assertNull(merged.translationLyrics)
        assertNull(merged.romanLyrics)
    }

    private fun mergeLrcTranslation(main: String, donor: String?, translation: String): List<LyricLine> {
        val mainResult = result(OnlineLyricProvider.Kugou, "Kugou").copy(
            lyrics = main,
            parsedLines = OnlineLyricParser.parseLrcLyrics(main),
        )
        val donorResult = result(OnlineLyricProvider.Netease, "Netease", translationLyrics = translation).copy(
            lyrics = donor,
            parsedLines = donor?.let(OnlineLyricParser::parseLrcLyrics),
        )
        val rule = ParserRule("test.music", receiveOnlineTranslation = true)
        val combined = OnlineLyricSidecarMerger.mergeSidecarsFromAttempts(
            mainResult, listOf(attempt(mainResult), attempt(donorResult)), rule, "Song", "Artist",
        )
        return OnlineLyricSidecarMerger.withSidecars(combined, rule)
    }

    private fun result(
        provider: OnlineLyricProvider,
        api: String,
        translationLyrics: String? = null,
        romanLyrics: String? = null
    ) = OnlineLyricFetcher.LyricResult(
        api = api,
        lyrics = "[00:01.00]Song lyric",
        parsedLines = listOf(
            OnlineLyricFetcher.LyricLine(
                startTime = 1_000L,
                endTime = 2_000L,
                text = "Song lyric"
            )
        ),
        hasSyllable = false,
        provider = provider,
        matchedTitle = "Song",
        matchedArtist = "Artist",
        translationLyrics = translationLyrics,
        romanLyrics = romanLyrics
    )

    private fun attempt(result: OnlineLyricFetcher.LyricResult) =
        OnlineLyricFetcher.ProviderAttempt(
            provider = result.provider,
            result = result,
            durationMs = 10L,
            usedCleanTitleFallback = false,
            queryTitle = "Song",
            queryArtist = "Artist",
            queryVariant = "exact"
        )
}
