package com.example.islandlyrics.lyrics.timing

import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SharedTranslation
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SyllableInfo
import com.example.islandlyrics.lyrics.online.parser.OnlineLyricParser
import com.example.islandlyrics.ui.overlay.model.WordProgressCalculator
import java.text.BreakIterator
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SidecarTimingMapperTest {
    private val source = LyricLine(
        100, 1_100, "晚风",
        listOf(SyllableInfo(100, 500, "晚"), SyllableInfo(700, 1_100, "风")),
        translation = "Wind",
        roma = "wǎnfēng",
    )

    @Test
    fun sharedTranslationUsesOneTimelineAndHoldsThroughTheGapBetweenLines() {
        val text = "wait for the morning light"
        val group = SharedTranslation(text, listOf(100, 1_700), 2_800)
        val first = source.copy(translation = text, sharedTranslation = group)
        val second = LyricLine(
            1_700, 2_800, "继续",
            listOf(SyllableInfo(1_700, 2_250, "继"), SyllableInfo(2_300, 2_800, "续")),
            translation = text, sharedTranslation = group,
        )
        val analysis = analysis("晚" to "wǎn", "风" to "fēng")
        val index = SidecarTimingIndex.prepare(listOf(first, second), analysis, true, true) {}
        val timing = requireNotNull(index.forSharedTranslation(group))
        assertSame(timing, index.forLine(first)?.translation)
        assertSame(timing, index.forLine(second)?.translation)
        assertNotNull(index.forLine(first)?.romanization)
        assertEquals(2_800.0, timing.endMs, 0.0)
        assertEquals(WordProgressCalculator.compute(timing, 1_100), WordProgressCalculator.compute(timing, 1_699))
        assertTrue(WordProgressCalculator.compute(timing, 1_700).lineProgress > 0f)
        assertTrue(WordProgressCalculator.compute(timing, 2_800).lineProgress == 1f)

        val partial = SidecarTimingIndex.prepare(listOf(first, second.copy(syllables = null)), analysis, true, true) {}
        assertNull(partial.forSharedTranslation(group))
        assertNull(partial.forLine(first)?.translation)
        assertNotNull(partial.forLine(first)?.romanization)
    }

    @Test
    fun enablesOnlyLinesWithDistinctValidOriginalWordTimes() {
        val invalid = listOf(
            source.copy(syllables = null),
            source.copy(syllables = listOf(SyllableInfo(100, 1_100, source.text))),
            source.copy(syllables = listOf(SyllableInfo(100, 500, "晚"), SyllableInfo(100, 800, "风"))),
            source.copy(syllables = listOf(SyllableInfo(100, 500, "晚"), SyllableInfo(700, 700, "风"))),
            source.copy(syllables = listOf(SyllableInfo(700, 1_100, "晚"), SyllableInfo(100, 500, "风"))),
            source.copy(text = "错误"),
            source.copy(text = "晚！", syllables = listOf(SyllableInfo(100, 500, "晚"), SyllableInfo(700, 1_100, "！"))),
        )
        invalid.forEach { assertNull(SidecarTimingMapper.map(it, analysis())) }
        assertNotNull(SidecarTimingMapper.map(source, analysis()))
        assertNotNull(SidecarTimingMapper.map(source.copy(text = "（晚风！）"), analysis()))
    }

    @Test
    fun ignoresInvalidIntervalsWhenAtLeastTwoTimedWordsSurvive() {
        val parsed = OnlineLyricParser.parseLrcLyrics(
            "[00:01.000]<00:01.000>你<00:01.500>我<00:02.000>啊<00:02.000>",
        ).single().copy(translation = "You and me", roma = "nǐ wǒ a")
        val timing = requireNotNull(SidecarTimingMapper.map(parsed, analysis("你" to "nǐ", "我" to "wǒ")))
        assertNotNull(timing.translation)
        assertEquals(
            listOf(TimingSlice(1_000.0, 1_500.0), TimingSlice(1_500.0, 2_000.0), TimingSlice(2_000.0, 2_000.0)),
            timing.romanization?.ranges?.map { it.slices.single() },
        )

        val clipped = source.copy(
            text = "晚风吹",
            endTime = 1_000,
            syllables = listOf(SyllableInfo(100, 500, "晚"), SyllableInfo(600, 900, "风"), SyllableInfo(1_000, 1_200, "吹")),
        )
        assertEquals(900.0, SidecarTimingMapper.map(clipped, analysis())?.translation?.endMs)
    }

    @Test
    fun identicalSidecarsKeepOriginalWordTimesEvenWhenSyllableSpacingDiffers() {
        val expected = listOf(TimingSlice(1_000.0, 1_300.0), TimingSlice(2_000.0, 2_700.0), TimingSlice(3_200.0, 3_400.0))
        for ((text, parts) in listOf(
            "Remember hold on" to listOf("Remember ", "hold ", "on"),
            "(Remember hold on!)" to listOf("Remember", " hold", " on"),
        )) {
            val row = LyricLine(
                startTime = 1_000, endTime = 3_400, text = text,
                syllables = listOf(
                    SyllableInfo(1_000, 1_300, parts[0]),
                    SyllableInfo(2_000, 2_700, parts[1]),
                    SyllableInfo(3_200, 3_400, parts[2]),
                ),
                translation = text, roma = text,
            )
            val timing = requireNotNull(SidecarTimingMapper.map(row, analysis()))
            for (sidecar in listOf(timing.translation, timing.romanization).map(::requireNotNull)) {
                assertEquals(text, sidecar.text)
                assertEquals(expected, sidecar.ranges.map { it.slices.single() })
                val second = sidecar.ranges[1]
                assertEquals("hold ", sidecar.text.substring(second.startOffset, second.endOffset))
            }
        }
    }

    @Test
    fun extraRomanizedTextKeepsTheMatchedTimesInOrder() {
        val analysis = analysis("晚" to "wǎn", "风" to "fēng")
        for (text in listOf("ah wǎn fēng", "wǎn (ah) fēng", "wǎn fēng ah", "wǎnfēng ah")) {
            val timing = requireNotNull(SidecarTimingMapper.map(source.copy(roma = text), analysis)?.romanization)
            assertEquals(text, timing.ranges.joinToString("") { text.substring(it.startOffset, it.endOffset) })
            val sung = timing.ranges.filter { it.startMs < it.endMs }
            assertEquals(listOf(TimingSlice(100.0, 500.0), TimingSlice(700.0, 1_100.0)), sung.map { it.slices.single() })
            val extra = timing.ranges.single { it.startMs == it.endMs }
            assertEquals(0f, extra.fractionAt(extra.startMs.toLong() - 1), 0f)
            assertEquals(1f, extra.fractionAt(extra.startMs.toLong()), 0f)
            assertEquals(sung.first(), timing.currentRange(699))
        }
    }

    @Test
    fun groupingKeepsAnAbbreviatedTitleWithItsName() {
        val text = "You should call Mr. Blue tonight"
        val timing = requireNotNull(SidecarTimingMapper.map(source.copy(translation = text), analysis())?.translation)
        val parts = timing.ranges.map { text.substring(it.startOffset, it.endOffset) }

        assertEquals(text, parts.joinToString(""))
        assertTrue(parts.any { "Mr. Blue" in it })
    }

    @Test
    fun mergesZeroDurationSameStartWordsAndAlignsUColonPinyin() {
        val mergedLine = LyricLine(
            100, 1_100, "晚风吹",
            listOf(SyllableInfo(100, 100, "晚"), SyllableInfo(100, 500, "风"), SyllableInfo(700, 1_100, "吹")),
            roma = "wǎnfēng chuī",
        )
        val merged = requireNotNull(
            SidecarTimingMapper.map(mergedLine, analysis("晚风" to "wǎnfēng", "吹" to "chuī"))?.romanization
        )
        assertEquals(listOf("wǎnfēng ", "chuī"), merged.ranges.map { merged.text.substring(it.startOffset, it.endOffset) })
        assertEquals(listOf(100.0, 700.0), merged.ranges.map { it.startMs })

        val uColonLine = LyricLine(
            100, 1_100, "女律",
            listOf(SyllableInfo(100, 500, "女"), SyllableInfo(700, 1_100, "律")),
            roma = "nu:3lu:4",
        )
        val uColon = requireNotNull(
            SidecarTimingMapper.map(uColonLine, analysis("女" to "nǚ", "律" to "lǜ"))?.romanization
        )
        assertEquals(listOf("nu:3", "lu:4"), uColon.ranges.map { uColon.text.substring(it.startOffset, it.endOffset) })
        assertEquals(listOf(100.0, 700.0), uColon.ranges.map { it.startMs })

        val kanaLine = LyricLine(
            100, 1_100, "スターだよ",
            listOf(SyllableInfo(100, 500, "スター"), SyllableInfo(700, 1_100, "だよ")),
            roma = "sutādayo",
        )
        val kana = requireNotNull(
            SidecarTimingMapper.map(kanaLine, analysis("スター" to "sutaー", "だよ" to "dayo"))?.romanization
        )
        assertEquals(listOf("sutā", "dayo"), kana.ranges.map { kana.text.substring(it.startOffset, it.endOffset) })
        assertEquals(listOf(100.0, 700.0), kana.ranges.map { it.startMs })
    }

    @Test
    fun joinedRomanizationUsesItsOwnGraphemeOffsetsAndOriginalWordTimes() {
        val result = requireNotNull(SidecarTimingMapper.map(source, analysis("晚" to "wǎn", "风" to "fēng"))?.romanization)

        assertEquals("wǎnfēng", result.text)
        assertEquals(listOf("wǎn", "fēng"), result.ranges.map { result.text.substring(it.startOffset, it.endOffset) })
        assertEquals(listOf(100.0, 700.0), result.ranges.map { it.startMs })
        assertEquals(listOf(500.0, 1_100.0), result.ranges.map { it.endMs })
    }

    @Test
    fun composedAndNumberedPinyinKeepAccentsWhitespaceAndPunctuationInDisplay() {
        val roman = "  wan3 fe\u0304ng! "
        val timing = requireNotNull(SidecarTimingMapper.map(source.copy(roma = roman), analysis("晚" to "wǎn", "风" to "fēng"))?.romanization)

        assertEquals(roman, timing.text)
        assertEquals(listOf("  wan3 ", "fe\u0304ng! "), timing.ranges.map { roman.substring(it.startOffset, it.endOffset) })
        assertEquals(700.0, timing.ranges.last().startMs, 0.0)
    }

    @Test
    fun repeatedReadingIsEstimatedWhileUnambiguousMatchKeepsItsTime() {
        val row = LyricLine(
            0, 1_500, "走走吧",
            listOf(SyllableInfo(0, 350, "走"), SyllableInfo(600, 950, "走"), SyllableInfo(1_200, 1_500, "吧")),
            roma = "zou ba",
        )
        val timing = requireNotNull(SidecarTimingMapper.map(row, analysis("走" to "zǒu", "吧" to "ba"))?.romanization)
        assertEquals(2, timing.ranges.first().slices.size)
        assertEquals(0.5f, timing.ranges.first().fractionAt(500), 0f)
        assertEquals(listOf(TimingSlice(1_200.0, 1_500.0)), timing.ranges.last().slices)
    }

    @Test
    fun translationHoldsInsideAWordAcrossSourceSilenceAndCanSeekBack() {
        val timing = requireNotNull(SidecarTimingMapper.map(source, analysis())?.translation)
        val range = timing.ranges.single()

        assertEquals(2, range.slices.size)
        assertEquals(0f, range.fractionAt(99), 0f)
        assertEquals(0.5f, range.fractionAt(500), 0f)
        assertEquals(WordProgressCalculator.compute(timing, 500), WordProgressCalculator.compute(timing, 699))
        assertEquals(0.75f, range.fractionAt(900), 0f)
        assertEquals(1f, range.fractionAt(1_100), 0f)
        assertEquals(0.25f, range.fractionAt(300), 0f)
    }

    @Test
    fun projectionKeepsEveryTargetCharacterAndStopsAtOriginalLineEnd() {
        val translation = "Wait, keep going! I'll be there."
        val row = source.copy(translation = translation, endTime = 1_000)
        val timing = requireNotNull(SidecarTimingMapper.map(row, analysis())?.translation)

        assertEquals(translation, timing.ranges.joinToString("") { translation.substring(it.startOffset, it.endOffset) })
        assertEquals(1_000.0, timing.endMs, 0.0)
        assertTrue(timing.ranges.zipWithNext().all { (first, second) -> first.endMs <= second.startMs })
    }

    @Test
    fun snapshotUsesTheExactLineAndRespectsTheEnabledSidecars() {
        val shifted = source.copy(startTime = 2_000, endTime = 3_000,
            syllables = source.syllables?.map { it.copy(startTime = it.startTime + 1_900, endTime = it.endTime + 1_900) })
        val timing = SidecarTimingIndex.prepare(listOf(source, shifted), analysis(), true, false) {}

        assertEquals(100.0, timing.forLine(source)?.translation?.ranges?.first()?.startMs)
        assertEquals(2_000.0, timing.forLine(shifted)?.translation?.ranges?.first()?.startMs)
        assertNull(timing.forLine(source)?.romanization)
        assertNull(timing.forLine(source.copy(translation = "Other version")))
    }

    private fun analysis(vararg reading: Pair<String, String>) = object : LyricTextAnalysis {
        private val readings = reading.toMap()

        override fun wordBoundaries(text: String) = boundaries(BreakIterator.getWordInstance(Locale.ROOT), text)
        override fun graphemeBoundaries(text: String) = boundaries(BreakIterator.getCharacterInstance(Locale.ROOT), text)
        override fun readings(original: String, words: List<String>) = words.map { readings[it] }

        private fun boundaries(iterator: BreakIterator, text: String): IntArray {
            iterator.setText(text)
            return generateSequence(iterator.first()) { iterator.next().takeIf { it != BreakIterator.DONE } }
                .toList().toIntArray()
        }
    }
}
