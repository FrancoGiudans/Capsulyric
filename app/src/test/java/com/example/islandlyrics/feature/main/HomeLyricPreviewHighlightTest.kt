package com.example.islandlyrics.feature.main

import androidx.compose.ui.graphics.Color
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SyllableInfo
import com.example.islandlyrics.lyrics.timing.TimedSidecarText
import com.example.islandlyrics.lyrics.timing.TimedTextRange
import com.example.islandlyrics.lyrics.timing.TimingSlice
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.ui.overlay.model.SecondaryTextResolver
import com.example.islandlyrics.ui.overlay.model.WordProgressCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeLyricPreviewHighlightTest {
    private val syllables = listOf(
        SyllableInfo(0L, 1_000L, "甲"),
        SyllableInfo(1_000L, 2_000L, "乙"),
    )

    @Test
    fun onlyTheCurrentLineFollowsThePlaybackPosition() {
        val preview = HomeLyricPreviewDisplay.Preview(
            "甲乙",
            SecondaryTextResolver.Resolved(SecondaryTextMode.NEXT_LYRIC, "丙丁"),
        )
        val color = Color.White
        val progress = WordProgressCalculator.compute(preview.primary, 0L, 2_000L, syllables, 500L)
        val styled = highlightLyricPreview(preview, progress, color)

        assertEquals(preview.text, styled.text)
        assertEquals(listOf(0, 1, 3), styled.spanStyles.map { it.start })
        assertEquals(listOf(1, 2, 5), styled.spanStyles.map { it.end })
        val unsung = color.copy(alpha = WordProgressCalculator.UNSUNG_ALPHA)
        assertEquals(color.copy(alpha = WordProgressCalculator.highlightAlpha(0.5f)), styled.spanStyles[0].item.color)
        assertEquals(unsung, styled.spanStyles[1].item.color)
        assertEquals(unsung, styled.spanStyles[2].item.color)
    }

    @Test
    fun translationKeepsItsTextColorAfterTheCurrentLineFinishes() {
        val preview = HomeLyricPreviewDisplay.Preview(
            "甲乙",
            SecondaryTextResolver.Resolved(SecondaryTextMode.TRANSLATION, "Translation"),
        )
        val finished = WordProgressCalculator.compute(preview.primary, 0L, 2_000L, syllables, 2_000L)

        assertEquals(preview.text, highlightLyricPreview(preview, finished, Color.White).text)
        assertEquals(emptyList<Any>(), highlightLyricPreview(preview, finished, Color.White).spanStyles)
    }

    @Test
    fun secondaryUsesItsOwnTextOffsetsForTranslationAndRomanization() {
        val text = "wǎn fēng"
        val timing = TimedSidecarText(text, listOf(
            TimedTextRange(0, 4, listOf(TimingSlice(0.0, 450.0))),
            TimedTextRange(4, 8, listOf(TimingSlice(650.0, 1_100.0))),
        ), IntArray(text.length + 1) { it })
        val progress = WordProgressCalculator.compute(timing, 500)
        for (mode in listOf(SecondaryTextMode.TRANSLATION, SecondaryTextMode.ROMANIZATION)) {
            val preview = HomeLyricPreviewDisplay.Preview("晚风", SecondaryTextResolver.Resolved(mode, text))
            val styled = highlightLyricPreview(preview, null, Color.White, progress)

            assertEquals(preview.text, styled.text)
            assertEquals(listOf(3, 7), styled.spanStyles.map { it.start })
            assertEquals(listOf(7, 11), styled.spanStyles.map { it.end })
            assertEquals(Color.White, styled.spanStyles.first().item.color)
            assertEquals(Color.White.copy(alpha = WordProgressCalculator.UNSUNG_ALPHA), styled.spanStyles.last().item.color)
        }
    }

    @Test
    fun subSequenceAndMapAnnotationsPreserveSpanStyles() {
        val preview = HomeLyricPreviewDisplay.Preview(
            "甲乙",
            SecondaryTextResolver.Resolved(SecondaryTextMode.TRANSLATION, "Translation"),
        )
        val color = Color.White
        val progress = WordProgressCalculator.compute(preview.primary, 0L, 2_000L, syllables, 500L)
        val styled = highlightLyricPreview(preview, progress, color)

        val primarySlice = styled.subSequence(0, preview.primary.length)
        assertEquals(preview.primary, primarySlice.text)
        assertEquals(2, primarySlice.spanStyles.size)
        assertEquals(styled.spanStyles.size, styled.mapAnnotations { it }.spanStyles.size)
        assertEquals(
            primarySlice.spanStyles.map { it.item.color },
            primarySlice.mapAnnotations { it }.spanStyles.map { it.item.color },
        )
    }

    @Test
    fun activeWordAnchorCharHandlesNullEmptyAndInterpolation() {
        assertNull(activeWordAnchorChar(null, 10))
        val midProgress = WordProgressCalculator.compute("甲乙", 0L, 2_000L, syllables, 1_500L)
        assertNull(activeWordAnchorChar(midProgress, 0))
        assertEquals(1.5f, activeWordAnchorChar(midProgress, 2)!!, 0.001f)

        val beforeStart = WordProgressCalculator.compute("甲乙", 0L, 2_000L, syllables, 0L)
        assertEquals(0f, activeWordAnchorChar(beforeStart, 2)!!, 0.001f)

        val finished = WordProgressCalculator.compute("甲乙", 0L, 2_000L, syllables, 2_500L)
        assertEquals(2f, activeWordAnchorChar(finished, 2)!!, 0.001f)
    }

    @Test
    fun computeWordFollowScrollOffsetClampsProperly() {
        // Fits inside viewport -> never scrolls.
        assertEquals(0f, computeWordFollowScrollOffset(120f, 300f, 280f), 0.001f)
        // Before 42% anchor (126px) -> stays at start.
        assertEquals(0f, computeWordFollowScrollOffset(100f, 300f, 600f), 0.001f)
        // Mid-line -> keeps active position near 42% anchor.
        assertEquals(124f, computeWordFollowScrollOffset(250f, 300f, 600f), 0.001f)
        // Near end -> clamps to maxScroll (300px).
        assertEquals(300f, computeWordFollowScrollOffset(550f, 300f, 600f), 0.001f)
    }
}
