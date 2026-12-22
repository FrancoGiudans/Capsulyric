package com.example.islandlyrics.feature.main

import androidx.compose.ui.graphics.Color
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeLyricPreviewDisplayTest {
    private val first = LyricLine(1000, 2000, "第一句")
    private val last = LyricLine(12000, 13000, "末句", translation = "Last", roma = "mo ju")
    private val timeline = LyricRepository.ParsedLyricsInfo(
        lines = listOf(first, last),
        hasSyllable = false,
        timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE,
    )

    private val display = HomeLyricPreviewDisplay.Timeline(timeline)

    @Test
    fun keepsNextLineThroughoutInterludeAndAdvancesOnTime() {
        val frame = display.frame(null, 8000)
        val preview = HomeLyricPreviewDisplay.homePreview(listOf(NEXT_LYRIC), frame, null)!!
        assertEquals(0.6f, preview.gapProgress)
        assertEquals("末句", preview.text)
        assertEquals("● ● ●\n末句", highlightLyricPreview(preview, null, Color.White).text)
        assertEquals(frame, display.frame(null, 8000))
        assertEquals(last, display.frame(null, 12000).current)
        assertNull(display.frame(null, 12000).gapProgress)
    }

    @Test
    fun introRespectsNextLineSelection() {
        val intro = HomeLyricPreviewDisplay.Timeline(timeline.copy(lines = listOf(last)))
        val frame = intro.frame(null, 6000)
        assertEquals(0.5f, frame.gapProgress)
        assertEquals(last, frame.next)
        assertNull(HomeLyricPreviewDisplay.homePreview(listOf(TRANSLATION), frame, null)?.secondary)
        assertEquals("末句", HomeLyricPreviewDisplay.homePreview(listOf(NEXT_LYRIC), frame, null)?.secondaryText)
    }

    @Test
    fun skipsMarkersAndKeepsShortGapsStable() {
        val marker = LyricLine(3000, 11000, "♪")
        val parsed = timeline.copy(lines = listOf(first, marker, last))
        val marked = HomeLyricPreviewDisplay.Timeline(parsed)
        assertEquals(last, marked.frame(first, 1000).next)
        assertEquals(last, marked.frame(marker, 6000).next)
        val short = HomeLyricPreviewDisplay.Timeline(timeline.copy(lines = listOf(first, last.copy(startTime = 5000))))
        assertEquals(first, short.frame(null, 4500).current)
        assertNull(short.frame(null, 4500).gapProgress)
    }

    @Test
    fun showsAllWritersOnlyAsLastLineFallback() {
        val credits = HomeLyricPreviewDisplay.Timeline(timeline.copy(writers = listOf("甲", "乙")))
        assertNull(credits.frame(first, 1000).writersText)
        val end = credits.frame(last, 12500)
        val preview = HomeLyricPreviewDisplay.homePreview(listOf(NEXT_LYRIC), end, null)!!
        assertEquals("末句\nWritten by: 甲, 乙", preview.text)
        assertEquals(preview.text, highlightLyricPreview(preview, null, Color.White).text)
        assertEquals("Last", HomeLyricPreviewDisplay.homePreview(listOf(NEXT_LYRIC, TRANSLATION), end, null)?.secondaryText)
        assertNull(HomeLyricPreviewDisplay.homePreview(listOf(NEXT_LYRIC), display.frame(last, 12500), null)?.secondaryText)
    }

    @Test
    fun lastLineDoesNotFallBackToUncheckedModes() {
        assertEquals("末句", HomeLyricPreviewDisplay.previewText(listOf(NEXT_LYRIC), last, null))
        assertNull(HomeLyricPreviewDisplay.preview(listOf(TRANSLATION), first, null, last)?.secondary)
    }

    @Test
    fun lastLineUsesFirstAvailableCheckedMode() {
        val modes = listOf(NEXT_LYRIC, ROMANIZATION, TRANSLATION)
        assertEquals("末句\nmo ju", HomeLyricPreviewDisplay.previewText(modes, last, null))
    }
}
