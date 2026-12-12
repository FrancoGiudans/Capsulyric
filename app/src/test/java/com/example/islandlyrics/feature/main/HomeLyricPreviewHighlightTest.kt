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
}
