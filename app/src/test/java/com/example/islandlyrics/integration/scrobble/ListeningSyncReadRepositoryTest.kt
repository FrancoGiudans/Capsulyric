package com.example.islandlyrics.integration.scrobble

import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningSyncReadRepositoryTest {
    private val now = 4_000_000L

    @Test
    fun overviewCountsTheFullWindowAndKeepsOnlyTheRecentListLimit() = runBlocking {
        val plays = (0L..600L).map { record(now - it) } + record(now - 604_801)
        val result = readListeningOverview(now, now - 100, "2026-12-05", emptyList(), pages(plays))

        assertEquals(101L, result.totals.today)
        assertEquals(601L, result.totals.week)
        assertEquals(601L, result.week.single().count)
        assertEquals(LISTENING_RECENT_LIMIT, result.recent.size)
        assertEquals(now - 99, result.recent.last().listenedAt)
        assertFalse(result.historyExhausted)
    }

    @Test
    fun rollingChartsIncludeTheBoundaryAndCountDistinctPlaysWithinOneSecond() = runBlocking {
        val boundary = now - 604_800
        val sameSecond = now - 499
        val plays = (0L..499L).map { record(now - it) } +
            listOf(record(sameSecond), record(sameSecond, "Different track"), record(boundary),
                record(boundary - 1, "Different track"), record(now - 30 * 86_400L, "Different track"))

        val week = readListeningChart(now, 7, pages(plays))
        val month = readListeningChart(now, 30, pages(plays))

        assertEquals(listOf(501L, 1L), week.map(ListeningRank::count))
        assertEquals(listOf(501L, 3L), month.map(ListeningRank::count))
    }

    @Test
    fun overviewUsesConfirmedOverlapWithoutReaddingRemoteDeletionsAtTheEnd() = runBlocking {
        val first = record(now, "New")
        val overlap = record(now - 1)
        val removed = record(now - 2, "Deleted")
        val result = readListeningOverview(
            now, now - 100, "2026-12-05", listOf(overlap, removed), pages(listOf(first, overlap)),
        )

        assertEquals(listOf(first, overlap), result.recent)
        assertTrue(result.historyExhausted)
    }

    @Test
    fun recentGroupsOnlyAdjacentCopiesOfATrack() {
        val records = listOf(record(10), record(9), record(8, "Other"), record(7))

        assertEquals(listOf(2, 1, 1), groupListeningRecords(records).map { it.records.size })
    }

    @Test
    fun pagingFailsWhenTheCursorCannotCoverAllEntriesAtItsBoundary() = runBlocking {
        val sameSecond = (1..1_001).map { record(now, "Track " + it) }
        val result = runCatching { readListeningChart(now, 7, pages(sameSecond)) }

        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun malformedLaterPagesCannotProduceAPartialChart() = runBlocking {
        val plays = (0L..500L).map { record(now - it) }
        var calls = 0
        val result = runCatching {
            readListeningChart(now, 7) { before, count ->
                calls++
                if (calls == 1) pages(plays)(before, count) else page(listOf(record(before + 1)))
            }
        }

        assertEquals(2, calls)
        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun skippedRowsDoNotEndTheScanBeforeTheRawPageEnds() = runBlocking {
        val boundary = now - 499
        val valid = record(now)
        val older = record(boundary - 1)
        val calls = mutableListOf<Long>()

        val chart = readListeningChart(now, 7) { before, _ ->
            calls += before
            if (calls.size == 1) ListeningPage(listOf(valid), 500, now, boundary) else page(listOf(older))
        }

        assertEquals(listOf(now + 1, boundary + 1), calls)
        assertEquals(2L, chart.single().count)
    }

    @Test
    fun manualPageKeepsTheBoundarySecondForTheNextRequest() = runBlocking {
        val boundary = now - 99
        val plays = (0L..99L).map { record(now - it) } +
            listOf(record(boundary, "Same second"), record(boundary - 1))
        val first = readOlderListeningPage(now + 1, pages(plays))
        val second = readOlderListeningPage(requireNotNull(first.nextBefore), pages(plays))

        assertEquals(plays.take(99), first.records)
        assertEquals(boundary + 1, first.nextBefore)
        assertEquals(plays.drop(99), second.records)
        assertEquals(null, second.nextBefore)
    }

    private fun record(at: Long, title: String = "Track") = ListeningRecord(ListeningTrack(title, "Artist"), at)

    private fun pages(records: List<ListeningRecord>): suspend (Long, Int) -> ListeningPage {
        val sorted = records.sortedByDescending(ListeningRecord::listenedAt)
        return { before, count -> page(sorted.asSequence().filter { it.listenedAt < before }.take(count).toList()) }
    }

    private fun page(records: List<ListeningRecord>) = ListeningPage(
        records, records.size, records.firstOrNull()?.listenedAt, records.lastOrNull()?.listenedAt,
    )
}
