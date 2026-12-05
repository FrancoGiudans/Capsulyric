package com.example.islandlyrics.feature.lastfm

import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningHistoryPagesTest {
    @Test
    fun latestHundredRecordsSupplyFiveCompletePagesWithoutOverlap() {
        val records = records(100)
        val pages = ListeningHistoryPages(records, collapse = false)

        assertTrue(pages.hasFullPage(5))
        assertFalse(pages.hasPage(6))
        assertEquals(records, (1..5).flatMap { page -> pages.rows(page, emptySet()).map { it.record } })
    }

    @Test
    fun partialCachedPageAndKnownEndUseActualAvailableRecords() {
        val records = records(198)
        val pages = ListeningHistoryPages(records, collapse = false)

        assertTrue(pages.hasPage(10))
        assertFalse(pages.hasFullPage(10))
        assertEquals(records.takeLast(18), pages.rows(10, emptySet()).map { it.record })
        assertEquals(10L, pages.totalPages(190, exhausted = false))
        assertEquals(11L, pages.totalPages(201, exhausted = false))
        assertEquals(10L, pages.totalPages(201, exhausted = true))
        assertNull(pages.totalPages(null, exhausted = false))
    }

    @Test
    fun expandedRepeatsStayOnThePageOfTheirGroup() {
        val leading = records(19)
        val repeated = (100L..122L).map { ListeningRecord(ListeningTrack("Repeat", "Artist"), it) }
        val following = ListeningRecord(ListeningTrack("Last", "Artist"), 1L)
        val pages = ListeningHistoryPages(leading + repeated + following, collapse = true)

        assertEquals(20, pages.rows(1, emptySet()).size)
        val expanded = pages.rows(1, setOf(repeated.first().key))
        assertEquals(repeated.size, expanded[19].repeatCount)
        assertEquals(repeated.drop(1), expanded.filter(ListeningHistoryRow::child).map { it.record })
        assertEquals(listOf(ListeningHistoryRow(following)), pages.rows(2, emptySet()))
        assertNull(pages.totalPages(100, exhausted = false))
    }

    private fun records(count: Int) = List(count) { index ->
        ListeningRecord(ListeningTrack("Track $index", "Artist"), 1_000L - index)
    }
}
