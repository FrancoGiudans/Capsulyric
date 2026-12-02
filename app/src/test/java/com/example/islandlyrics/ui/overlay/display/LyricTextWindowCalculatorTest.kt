package com.example.islandlyrics.ui.overlay.display

import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.timing.TimedSidecarText
import com.example.islandlyrics.lyrics.timing.TimedTextRange
import com.example.islandlyrics.lyrics.timing.TimingSlice
import com.example.islandlyrics.ui.overlay.model.VisibleSidecarTiming
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandLyricLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.BreakIterator
import java.util.Locale

class LyricTextWindowCalculatorTest {
    @Test
    fun sharedTranslationKeepsTheSameSelectionAcrossMemberRowsAndTheirGap() {
        val text = "一二三四五六七八九十"
        val shared = OnlineLyricFetcher.SharedTranslation(text, listOf(1_000L, 3_300L), 5_000)
        val rows = listOf(
            OnlineLyricFetcher.LyricLine(1_000, 3_000, "第一行", translation = text, sharedTranslation = shared),
            OnlineLyricFetcher.LyricLine(3_300, 5_000, "第二行", translation = text, sharedTranslation = shared),
        )
        val state = ParsedLyricDisplayState.from(LyricRepository.ParsedLyricsInfo(
            rows, hasSyllable = false, timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
        ))
        val ready = TimedSidecarText(text, listOf(
            TimedTextRange(0, text.length, listOf(TimingSlice(1_100.0, 5_000.0))),
        ), IntArray(text.length + 1) { it })
        val visible = VisibleSidecarTiming<OnlineLyricFetcher.SharedTranslation, TimedSidecarText>()
        fun groupAt(position: Long) = state.currentLine(position)?.sharedTranslation ?: state.sharedTranslationInGap(position)
        assertNull(visible.select(groupAt(2_800)) { null })
        assertNull(state.currentLine(3_100))
        assertSame(shared, groupAt(3_100))
        assertNull(visible.select(groupAt(3_100)) { ready })
        assertNull(visible.select(groupAt(3_300)) { ready })
        val continued = LyricTextWindowCalculator.lrcWindow(text, shared.startTime, shared.endTime, 3_300, 6)
        assertTrue(continued != LyricTextWindowCalculator.lrcWindow(text, 3_300, 5_000, 3_300, 6))
        assertNull(visible.select(groupAt(5_000)) { ready })
        assertSame(ready, visible.select(groupAt(3_300)) { ready })
    }

    @Test
    fun timingReadyMidLineIsUsedOnlyAfterTheLineOrDisplayChoiceChanges() {
        val text = "Alpha bravo charlie delta echo foxtrot"
        val mapped = TimedSidecarText(text, listOf(
            TimedTextRange(0, 20, listOf(TimingSlice(1_000.0, 1_600.0))),
            TimedTextRange(20, text.length, listOf(TimingSlice(3_500.0, 4_100.0))),
        ), IntArray(text.length + 1) { it })
        val selection = VisibleSidecarTiming<Pair<Long, String>, TimedSidecarText>()
        val translation = 1_000L to "translation"
        val romanization = 1_000L to "romanization"
        var available: TimedSidecarText? = null
        fun window() = selection.select(translation) { available }?.let {
            LyricTextWindowCalculator.sidecarWindow(it, 3_300, 10, null, false)
        } ?: LyricTextWindowCalculator.lrcWindow(text, 1_000, 4_100, 3_300, 10)

        val displayed = window()
        available = mapped
        assertEquals(displayed, window())
        assertSame(mapped, selection.select(4_100L to "translation") { available })
        assertSame(mapped, selection.select(romanization) { available })
        assertSame(mapped, selection.select(translation) { available })
        selection.reset()
        assertSame(mapped, selection.select(translation) { available })
    }

    @Test
    fun uncenteredSidecarWindowKeepsTheFullWordInEitherColumnLayout() {
        val text = "love beautiful tomorrow"
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, 5, listOf(TimingSlice(1_000.0, 1_500.0))),
            TimedTextRange(5, 15, listOf(TimingSlice(1_500.0, 2_200.0))),
            TimedTextRange(15, text.length, listOf(TimingSlice(2_200.0, 3_000.0))),
        ), IntArray(text.length + 1) { it })

        for (leftColumn in listOf(null, 4)) {
            val window = LyricTextWindowCalculator.sidecarWindow(timing, 1_900, 10, leftColumn, false).orEmpty()
            assertTrue(window, "beautiful" in window)
            assertTrue(window, LyricTextWindowCalculator.weight(window) <= 10)
        }
    }

    @Test
    fun fallbackAndIslandTrimmingSkipAnOversizedGraphemeAsAWhole() {
        val family = "👨‍👩‍👧‍👦"
        val text = "$family Stay with me"
        val fallback = LyricTextWindowCalculator.lrcWindow(text, 1_000, 3_000, 1_000, 10)

        assertEquals("Stay with me", fallback)
        assertEquals(fallback, SuperIslandLyricLayout.takeByWeight(text, 10))
        assertEquals(family, SuperIslandLyricLayout.takeByWeight("${family}x", 11))
    }

    @Test
    fun sidecarWindowUsesTargetTimingAndHoldsTheWindowDuringASilentGap() {
        val text = "一二三四五六七八九十"
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, 2, listOf(TimingSlice(100.0, 400.0))),
            TimedTextRange(2, 5, listOf(TimingSlice(700.0, 1_000.0))),
            TimedTextRange(5, 8, listOf(TimingSlice(1_000.0, 1_400.0))),
            TimedTextRange(8, 10, listOf(TimingSlice(1_400.0, 2_000.0))),
        ), IntArray(text.length + 1) { it })
        fun window(position: Long, centered: Boolean = true) =
            LyricTextWindowCalculator.sidecarWindow(timing, position, 6, null, centered)

        assertEquals("一二三", window(0))
        assertEquals(window(400), window(699))
        assertEquals("三四五", window(700))
        assertEquals("八九十", window(1_400))
        assertEquals("八九十", window(1_400, centered = false))
    }

    @Test
    fun oversizedSidecarRangeCanReachTheTailWithoutBreakingGraphemes() {
        val text = "abu\u0308\u030cdefghijkl"
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, text.length, listOf(TimingSlice(0.0, 2_000.0))),
        ), intArrayOf(0, 1, 2, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14))
        fun window(position: Long) = LyricTextWindowCalculator.sidecarWindow(timing, position, 6, null, true)!!

        assertTrue(window(300).contains("u\u0308\u030c"))
        assertTrue(window(1_999).endsWith("kl"))
        val windows = (0L..2_000L step 20L).map(::window)
        assertTrue(windows.none { it.first() in "\u0308\u030c" || it.endsWith("u") || it.endsWith("u\u0308") })
    }

    @Test
    fun sidecarWindowKeepsMovingForwardAfterAnOversizedRangeWithCenteringOff() {
        val text = "一二三四五六七八九十甲乙"
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, 7, listOf(TimingSlice(0.0, 700.0))),
            TimedTextRange(7, 8, listOf(TimingSlice(700.0, 800.0))),
            TimedTextRange(8, 12, listOf(TimingSlice(800.0, 1_200.0))),
        ), IntArray(text.length + 1) { it })
        fun window(position: Long) = LyricTextWindowCalculator.sidecarWindow(timing, position, 10, null, false)!!

        val before = window(699)
        val after = window(700)
        assertTrue("七" in before && "八" in after)
        assertTrue(text.indexOf(after) >= text.indexOf(before))
    }

    @Test
    fun sidecarWindowDoesNotPrematurelyPinFinalRangeThatOverflowsHalfCharColumnSplit() {
        val text = "前文一二三四五六七八九十甲乙"
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, 2, listOf(TimingSlice(0.0, 200.0))),
            TimedTextRange(2, text.length, listOf(TimingSlice(200.0, 1_400.0))),
        ), IntArray(text.length + 1) { it })
        fun window(position: Long) = LyricTextWindowCalculator.sidecarWindow(
            timing = timing,
            position = position,
            maxDisplayWeight = 24,
            leftColumnWeight = 11,
            centered = true,
        )!!

        assertTrue("First char of last range should stay visible at start", "一" in window(200))
        assertEquals("二三四五六七八九十甲乙", window(1_400))
    }

    @Test
    fun lrcWindowMovesLongLinesFromStartToTail() {
        val examples = listOf(
            Triple("abcdefghijklmnopqrst", "abcdefgh", "mnopqrst"),
            Triple("一二三四五六七八九十", "一二三四", "七八九十")
        )
        for ((text, first, last) in examples) {
            assertEquals(text, first, LyricTextWindowCalculator.lrcWindow(text, 1_000, 11_000, 1_000, 8))
            val middle = LyricTextWindowCalculator.lrcWindow(text, 1_000, 11_000, 6_000, 8)
            assertFalse(text, middle == first)
            assertEquals(text, last, LyricTextWindowCalculator.lrcWindow(text, 1_000, 11_000, 10_999, 8))
        }
    }

    @Test
    fun lrcWindowKeepsShortLinesWholeAndClampsPlaybackPosition() {
        assertEquals("短歌词", LyricTextWindowCalculator.lrcWindow("短歌词", 1_000, 2_000, 1_500, 8))
        val text = "abcdefghijklmnopqrst"
        assertEquals("abcdefgh", LyricTextWindowCalculator.lrcWindow(text, 1_000, 11_000, 0, 8))
        assertEquals("mnopqrst", LyricTextWindowCalculator.lrcWindow(text, 1_000, 11_000, 12_000, 8))
        assertEquals("abcdefgh", LyricTextWindowCalculator.lrcWindow(text, 1_000, 1_000, 1_000, 8))
    }

    @Test
    fun visualCenterSyllableWindow_keepsShortLyricsWhole() {
        val text = "短歌词"

        val result = LyricTextWindowCalculator.visualCenterSyllableWindow(
            fullText = text,
            syllables = listOf(syllable(0, "短")),
            position = 0,
            maxDisplayWeight = 10
        )

        assertEquals(text, result)
    }

    @Test
    fun visualCenterSyllableWindow_pinsStartAndEndAndCentersMiddle() {
        val text = "一二三四五六七八九十"
        val units = charSyllables(text)

        assertEquals("一二三四五", center(text, units, position = 0, width = 10))
        assertEquals("五六七八九", center(text, units, position = 600, width = 10))
        assertEquals("六七八九十", center(text, units, position = 900, width = 10))
    }

    @Test
    fun visualCenterSyllableWindow_pinsCjkTailAtHalfCharacterLimits() {
        val text = "一二三四五六七八九十"
        val units = charSyllables(text)

        assertEquals("六七八九十", center(text, units, position = 900, width = 11))
        assertEquals("五六七八九十", center(text, units, position = 900, width = 13))
        assertEquals("四五六七八九十", center(text, units, position = 900, width = 15))
    }

    @Test
    fun visualCenterSyllableWindow_keepsMixedLanguageLastSyllableVisible() {
        val text = "一二三四五六七八九十A"
        val units = charSyllables(text)

        assertEquals("七八九十A", center(text, units, position = 1000, width = 10))
        assertEquals("四五六七八九十A", center(text, units, position = 1000, width = 16))
    }

    @Test
    fun visualCenterSyllableWindow_tailFitsEverySupportedCharacterBudget() {
        for (text in listOf("一二三四五六七八九十", "一二三四五六七八九十A", "abc一二三四五")) {
            val units = charSyllables(text)
            for (width in 2..LyricTextWindowCalculator.weight(text)) {
                val result = center(text, units, position = (units.size - 1) * 100L, width = width)
                assertTrue("Missing tail: text=$text width=$width result=$result", result.endsWith(text.last()))
                assertTrue("Window exceeds budget: width=$width result=$result", LyricTextWindowCalculator.weight(result) <= width)
            }
        }
    }

    @Test
    fun visualCenterSyllableWindow_centersCurrentEnglishWordAsAWhole() {
        val result = center(
            text = "we make changes",
            units = listOf(syllable(0, "we"), syllable(100, "make"), syllable(200, "changes")),
            position = 200,
            width = 8
        )

        assertEquals("e changes", result)
    }

    @Test
    fun visualCenterSyllableWindow_alignsWhitespaceDifferencesInOrder() {
        val result = center(
            text = "甲 乙丙丁戊己庚",
            units = listOf(
                syllable(0, "甲"),
                syllable(100, "乙"),
                syllable(200, "丙"),
                syllable(300, "丁"),
                syllable(400, "戊"),
                syllable(500, "己"),
                syllable(600, "庚")
            ),
            position = 200,
            width = 6
        )

        assertEquals("乙丙丁", result)
    }

    @Test
    fun visualCenterSyllableWindow_usesTheCorrectOccurrenceOfRepeatedWords() {
        val result = center(
            text = "start go xx go yy go end",
            units = listOf("start", "go", "xx", "go", "yy", "go", "end")
                .mapIndexed { index, unit -> syllable(index * 100L, unit) },
            position = 500,
            width = 6
        )

        assertEquals("yy go en", result)
    }

    @Test
    fun visualCenterSyllableWindow_rejectsMismatchedTimeline() {
        val result = LyricTextWindowCalculator.visualCenterSyllableWindow(
            fullText = "这是没有对应时间轴的长歌词",
            syllables = listOf(syllable(0, "错误")),
            position = 0,
            maxDisplayWeight = 6
        )

        assertNull(result)
    }

    @Test
    fun visualCenterSyllableWindow_keepsUnicodeCharactersIntact() {
        val text = "ab😀cd😀ef"
        val result = center(
            text = text,
            units = listOf("a", "b", "😀", "c", "d", "😀", "e", "f")
                .mapIndexed { index, unit -> syllable(index * 100L, unit) },
            position = 500,
            width = 4
        )

        assertEquals("d😀e", result)
        assertFalse(result.isNotEmpty() && Character.isHighSurrogate(result.last()))
    }

    @Test
    fun visualCenterSyllableWindow_holdsLastStartedSyllableDuringPause() {
        val text = "一二三四五六七八九十"
        val units = charSyllables(text)

        assertEquals(
            center(text, units, position = 650, width = 10),
            center(text, units, position = 699, width = 10)
        )
    }

    @Test
    fun fullLyricWindow_movesFromStartToTailUsingBothColumns() {
        val text = "一二三四五六七八九十甲乙丙丁戊己庚辛壬癸"
        val units = charSyllables(text)

        val start = center(text, units, position = 0, width = 26, leftColumnWeight = 12)
        val middle = center(text, units, position = 1100, width = 26, leftColumnWeight = 12)
        val tail = center(text, units, position = 1900, width = 26, leftColumnWeight = 12)

        assertEquals(text.take(13), start)
        assertFalse(start == middle)
        assertEquals(text.takeLast(13), tail)
        assertEquals(start, center(text, units, position = 0, width = 26, leftColumnWeight = 12))
        assertEquals(tail, center(text, units, position = 1900, width = 26, leftColumnWeight = 12))
    }

    @Test
    fun fullLyricWindow_keepsTailWhenSummedHalfCharacterBudgetsCannotFitWholeLine() {
        val text = "一二三四五六七八九十甲乙"
        val units = charSyllables(text)

        assertEquals(text.take(11), center(text, units, position = 0, width = 24, leftColumnWeight = 11))
        assertEquals(text.takeLast(11), center(text, units, position = 1100, width = 24, leftColumnWeight = 11))
    }

    @Test
    fun fullLyricWindow_keepsCurrentGraphemeThatOnlyFitsLeftColumn() {
        val prefix = "一二三四五六七八九十"
        val current = "e" + "\u0301".repeat(12)
        for (suffix in listOf("", "甲乙丙丁戊己庚辛壬癸")) {
            val text = prefix + current + suffix
            val units = charSyllables(prefix) + syllable(1000, current) +
                suffix.mapIndexed { index, char -> syllable(1100 + index * 100L, char.toString()) }
            val window = center(text, units, position = 1000, width = 28, leftColumnWeight = 16)
            val split = SuperIslandLyricLayout.splitFullLyric(
                window, showLeftCover = false, leftMaxWeight = 16, rightMaxWeight = 12
            )
            val message = "suffix=$suffix window=$window split=$split"

            assertTrue(message, window.contains(current))
            assertTrue(message, split.left.contains(current))
            assertEquals(
                message,
                window.filterNot(Char::isWhitespace),
                (split.left + split.right).filterNot(Char::isWhitespace)
            )
            assertTrue(message, LyricTextWindowCalculator.weight(split.left) <= 16)
            assertTrue(message, LyricTextWindowCalculator.weight(split.right) <= 12)
            val boundaries = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(window) }
            assertTrue(message, boundaries.isBoundary(split.left.length))
        }
    }

    @Test
    fun fullLyricWindow_fitsBothColumnsWithoutLosingOrSplittingCharacters() {
        val texts = listOf(
            "一二三四五六七八九十甲乙丙丁戊己庚辛壬癸",
            "ab一二三四五六七八九十甲乙丙丁戊己Z",
            "we make changes and keep moving forward",
            "一二😀三四五e\u0301六七八😀九十甲乙丙丁戊己",
            "😀"
        )
        val budgets = listOf(8 to 12, 9 to 13, 11 to 13, 12 to 14, 16 to 14)
        for (text in texts) {
            val units = text.codePoints().toArray().mapIndexed { index, codePoint ->
                syllable(index * 100L, String(Character.toChars(codePoint)))
            }
            for ((leftWeight, rightWeight) in budgets) {
                for (index in units.indices) {
                    val window = center(
                        text, units, index * 100L, leftWeight + rightWeight, leftColumnWeight = leftWeight
                    )
                    val split = SuperIslandLyricLayout.splitFullLyric(
                        window, showLeftCover = true, leftMaxWeight = leftWeight, rightMaxWeight = rightWeight
                    )
                    val message = "text=$text left=$leftWeight right=$rightWeight position=$index window=$window split=$split"
                    assertEquals(
                        message,
                        window.filterNot(Char::isWhitespace),
                        (split.left + split.right).filterNot(Char::isWhitespace)
                    )
                    assertTrue(message, LyricTextWindowCalculator.weight(split.left) <= leftWeight)
                    assertTrue(message, LyricTextWindowCalculator.weight(split.right) <= rightWeight)
                    val boundaries = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(window) }
                    assertTrue(message, boundaries.isBoundary(split.left.length))
                    assertFalse(message, window.isNotEmpty() && Character.isLowSurrogate(window.first()))
                    assertFalse(message, window.isNotEmpty() && Character.isHighSurrogate(window.last()))
                    if (index == units.lastIndex) {
                        assertTrue(message, window.endsWith(units.last().text))
                    }
                }
            }
        }
    }

    private fun center(
        text: String,
        units: List<OnlineLyricFetcher.SyllableInfo>,
        position: Long,
        width: Int,
        leftColumnWeight: Int? = null
    ): String = checkNotNull(
        LyricTextWindowCalculator.visualCenterSyllableWindow(text, units, position, width, leftColumnWeight)
    )

    private fun charSyllables(text: String): List<OnlineLyricFetcher.SyllableInfo> =
        text.mapIndexed { index, char -> syllable(index * 100L, char.toString()) }

    private fun syllable(startTime: Long, text: String) =
        OnlineLyricFetcher.SyllableInfo(
            startTime = startTime,
            endTime = startTime + 100L,
            text = text
        )
}
