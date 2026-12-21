package com.example.islandlyrics.feature.main

import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeLyricPreviewDisplayTest {
    private val first = LyricLine(1000, 2000, "第一句")
    private val last = LyricLine(12000, 13000, "末句", translation = "Last", roma = "mo ju")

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
