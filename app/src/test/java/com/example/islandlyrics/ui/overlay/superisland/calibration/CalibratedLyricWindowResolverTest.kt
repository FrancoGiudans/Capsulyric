package com.example.islandlyrics.ui.overlay.superisland.calibration

import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.timing.TimedSidecarText
import com.example.islandlyrics.lyrics.timing.TimedTextRange
import com.example.islandlyrics.lyrics.timing.TimingSlice
import org.junit.Assert.*
import org.junit.Test

class CalibratedLyricWindowResolverTest {
    private val policy = RightTextWidthPolicy(RightTextCalibration(capacity = 3f)) { it.length * 0.5f }
    private val text = "一二三四五六七八九十"

    private fun resolve(resolver: CalibratedLyricWindowResolver, now: Long, text: String = this.text,
        line: OnlineLyricFetcher.LyricLine? = null, position: Long = 0L, disabled: Boolean = false,
        syllables: Boolean = false, left: Int? = null, centered: Boolean = true,
        sidecarTiming: TimedSidecarText? = null,
        shared: OnlineLyricFetcher.SharedTranslation? = null) = resolver.resolve(
        text = text, policy = policy, leftLimit = left, disabled = disabled, line = line,
        syllablesEnabled = syllables, centered = centered, position = position, now = now,
        shiftDelay = 100L, initialPause = 400L, finalPause = 300L, sidecarTiming = sidecarTiming, sharedTranslation = shared,
    )

    @Test fun disabledScrollingKeepsPrefixAndDoesNotAnimate() {
        val r = resolve(CalibratedLyricWindowResolver(), 0, disabled = true)
        assertEquals("一二三", r.text)
        assertTrue(r.done)
    }

    @Test fun calibratedFallbackUsesSharedBoundsEvenWhenTheOriginalLineChanges() {
        val shared = OnlineLyricFetcher.SharedTranslation(text, listOf(1_000L, 3_300L), 5_000)
        val first = OnlineLyricFetcher.LyricLine(1_000, 3_000, "原文第一行")
        val second = OnlineLyricFetcher.LyricLine(3_300, 5_000, "原文第二行")
        val resolver = CalibratedLyricWindowResolver()
        val position = 3_300L
        val withoutPrimary = resolve(resolver, position, position = position, shared = shared).text
        assertEquals(withoutPrimary, resolve(resolver, position, line = first, position = position, shared = shared).text)
        assertEquals(withoutPrimary, resolve(resolver, position, line = second, position = position, shared = shared).text)
        assertNotEquals(withoutPrimary, resolve(resolver, position, line = second, position = position).text)
    }

    @Test fun adaptiveScrollKeepsInitialPauseReachesTailAndResetsForNextLine() {
        val resolver = CalibratedLyricWindowResolver()
        assertEquals("一二三", resolve(resolver, 0).text)
        assertEquals("一二三", resolve(resolver, 399).text)
        assertEquals("二三四", resolve(resolver, 400).text)
        for (time in 500L..1_000L step 100L) resolve(resolver, time)
        assertEquals("八九十", resolve(resolver, 1_100).text)
        assertTrue(resolve(resolver, 1_400).done)
        assertEquals("甲乙丙", resolve(resolver, 1_500, text = "甲乙丙丁戊己庚辛").text)
    }

    @Test fun lineProgressEndsOnSuffixIncludingSpacesAndPunctuation() {
        val text = "一 二，三 四。五 六！"
        val line = OnlineLyricFetcher.LyricLine(0L, 1_000L, text)
        val resolver = CalibratedLyricWindowResolver()
        val windows = (0L..1_000L step 50).map { resolve(resolver, it, text, line, it).text }
        assertTrue(windows.last().endsWith("六！"))
        assertTrue(windows.all { policy.fits(it) })
        assertTrue(windows.any { ' ' in it })
    }

    @Test fun syllableWindowShowsLastSyllableWithoutDroppingWhitespaceDuringMeasurement() {
        val text = "一 二三四 五六七八"
        val units = text.filterNot(Char::isWhitespace).mapIndexed { index, char ->
            OnlineLyricFetcher.SyllableInfo(index * 100L, (index + 1) * 100L, char.toString())
        }
        val line = OnlineLyricFetcher.LyricLine(0, 800, text, units)
        val resolver = CalibratedLyricWindowResolver()
        val last = resolve(resolver, 750, text, line, 750, syllables = true)
        assertTrue(last.text.endsWith("八"))
        assertTrue(policy.fits(last.text))
    }

    @Test fun fullLyricModeRetainsItsSeparateLeftBudget() {
        val resolver = CalibratedLyricWindowResolver()
        val line = OnlineLyricFetcher.LyricLine(0, 1_000, text)
        val last = resolve(resolver, 1_000, text, line, 1_000, left = 4)
        assertEquals("六七八九十", last.text)
    }

    @Test fun centersAWholeMultiCharacterSyllableUsingTheCalibratedCapacity() {
        val line = OnlineLyricFetcher.LyricLine(0, 1_000, text, listOf(
            OnlineLyricFetcher.SyllableInfo(0, 300, "一二三四"),
            OnlineLyricFetcher.SyllableInfo(300, 600, "五六七"),
            OnlineLyricFetcher.SyllableInfo(600, 1_000, "八九十")
        ))
        val resolver = CalibratedLyricWindowResolver()

        assertEquals("五六七", resolve(resolver, 300, line = line, position = 300, syllables = true).text)
        assertEquals("三四五", resolve(resolver, 300, line = line, position = 300, syllables = true, centered = false).text)
        assertEquals("四五六七八", resolve(resolver, 300, line = line, position = 300, syllables = true, left = 4).text)
    }

    @Test fun finalLrcWindowAppearsBeforeLineEndRatherThanAtAnUnreachableEndpoint() {
        val line = OnlineLyricFetcher.LyricLine(0, 1_000, text)
        val result = resolve(CalibratedLyricWindowResolver(), 800, line = line, position = 800)
        assertEquals("八九十", result.text)
    }

    @Test fun lastMultiCharacterSyllablePinsTheFinalSuffix() {
        val line = OnlineLyricFetcher.LyricLine(0, 1_000, text, listOf(
            OnlineLyricFetcher.SyllableInfo(0, 800, "一二三四五六七"),
            OnlineLyricFetcher.SyllableInfo(800, 1_000, "八九十")
        ))
        val result = resolve(CalibratedLyricWindowResolver(), 850, line = line, position = 850, syllables = true)
        assertEquals("八九十", result.text)
    }

    @Test fun calibratedSidecarWindowKeepsMovingForwardAfterAnOversizedRangeWithCenteringOff() {
        val text = "一二三四五六七八九十甲乙"
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, 7, listOf(TimingSlice(0.0, 700.0))),
            TimedTextRange(7, 8, listOf(TimingSlice(700.0, 800.0))),
            TimedTextRange(8, 12, listOf(TimingSlice(800.0, 1_200.0))),
        ), IntArray(text.length + 1) { it })
        val resolver = CalibratedLyricWindowResolver()
        fun window(position: Long) = resolve(resolver, position, text, position = position,
            centered = false, sidecarTiming = timing).text

        val before = window(699)
        val after = window(700)
        assertTrue("七" in before && "八" in after)
        assertTrue(text.indexOf(after) >= text.indexOf(before))
    }

    @Test fun usesTheSelectedTargetsTimingWithBothCalibratedColumnLayouts() {
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, 4, listOf(TimingSlice(100.0, 450.0))),
            TimedTextRange(4, 7, listOf(TimingSlice(700.0, 1_400.0))),
            TimedTextRange(7, 10, listOf(TimingSlice(1_400.0, 2_000.0))),
        ), IntArray(text.length + 1) { it })
        val original = OnlineLyricFetcher.LyricLine(100, 2_000, "原文")
        val resolver = CalibratedLyricWindowResolver()
        fun window(position: Long, left: Int? = null, disabled: Boolean = false) = resolve(
            resolver, position, line = original, position = position, left = left, disabled = disabled, sidecarTiming = timing,
        ).text

        assertEquals(window(450), window(699))
        assertEquals("五六七", window(700))
        assertEquals("八九十", window(1_400))
        assertEquals("六七八九十", window(1_400, left = 4))
        assertEquals("一二三", window(1_400, disabled = true))
    }

    @Test fun calibrationPreservesTheWholeSidecarWordWithCenteringOff() {
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, 4, listOf(TimingSlice(100.0, 450.0))),
            TimedTextRange(4, 7, listOf(TimingSlice(700.0, 1_400.0))),
            TimedTextRange(7, 10, listOf(TimingSlice(1_400.0, 2_000.0))),
        ), IntArray(text.length + 1) { it })
        val resolver = CalibratedLyricWindowResolver()

        for (left in listOf(null, 4)) {
            val window = resolve(resolver, 700, position = 700, left = left, centered = false, sidecarTiming = timing).text
            assertTrue(window, "五六七" in window)
        }
    }
}
