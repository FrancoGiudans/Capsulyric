package com.example.islandlyrics.integration.scrobble

import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningSyncReadRepositoryTest {
    private val now = 4_000_000L

    @Test
    fun overviewCountsTheFullWindowAndKeepsOnlyTheRecentListLimit() = runBlocking {
        val local = Instant.ofEpochSecond(now).atZone(ZoneId.of("Asia/Kathmandu"))
        val calendar = FootprintCalendar(local.toLocalDate(), local.zone)
        val afterMidnight = calendar.startOfDay(calendar.today) + 100
        val plays = (0L..600L).map { record(afterMidnight - it) } + record(afterMidnight - 604_801)
        val result = readListeningOverview(afterMidnight, calendar, emptyList(), pages(plays))

        assertEquals(101L, result.totals.today)
        assertEquals(601L, result.totals.week)
        assertEquals(601L, result.window.ranks(ListeningChartRange.WEEK).single().count)
        assertEquals(LISTENING_RECENT_LIMIT, result.recent.size)
        assertEquals(afterMidnight - 99, result.recent.last().listenedAt)
        assertFalse(result.historyExhausted)
    }

    @Test
    fun rollingChartsIncludeTheBoundaryAndCountDistinctPlaysWithinOneSecond() = runBlocking {
        val boundary = now - 604_800
        val sameSecond = now - 499
        val plays = (0L..499L).map { record(now - it) } +
            listOf(record(sameSecond), record(sameSecond, "Different track"), record(boundary),
                record(boundary - 1, "Different track"), record(now - 30 * 86_400L, "Different track"))

        val week = readListeningChart(now, ListeningChartRange.WEEK, fetch = pages(plays))
        val month = readListeningChart(now, ListeningChartRange.MONTH, fetch = pages(plays))

        assertEquals(listOf(501L, 1L), week.ranks(ListeningChartRange.WEEK).map(ListeningRank::count))
        assertEquals(listOf(501L, 3L), month.ranks(ListeningChartRange.MONTH).map(ListeningRank::count))
    }

    @Test
    fun overviewUsesConfirmedOverlapWithoutReaddingRemoteDeletionsAtTheEnd() = runBlocking {
        val first = record(now, "New")
        val overlap = record(now - 1)
        val removed = record(now - 2, "Deleted")
        val result = readListeningOverview(
            now, footprintCalendar(now), listOf(overlap, removed), pages(listOf(first, overlap)),
        )

        assertEquals(listOf(first, overlap), result.recent)
        assertTrue(result.historyExhausted)
    }

    @Test
    fun overviewUsesSevenLocalDatesAndKeepsTheRollingChartWindow() = runBlocking {
        val local = Instant.parse("2026-12-06T12:00:00Z").atZone(ZoneId.of("Asia/Kolkata"))
        val calendar = FootprintCalendar(local.toLocalDate(), local.zone)
        val firstDay = calendar.startOfDay(calendar.today.minusDays(6))
        val result = readListeningOverview(local.toEpochSecond(), calendar, emptyList(),
            pages(listOf(record(local.toEpochSecond()), record(firstDay), record(firstDay - 1))))

        assertEquals(2L, result.totals.week)
        assertEquals("Asia/Kolkata", result.totals.localZone)
        assertEquals(3L, result.window.ranks(ListeningChartRange.WEEK).single().count)
    }

    @Test
    fun recentGroupsOnlyAdjacentCopiesOfATrack() {
        val records = listOf(record(10), record(9), record(8, "Other"), record(7))

        assertEquals(listOf(2, 1, 1), groupListeningRecords(records).map { it.records.size })
    }

    @Test
    fun completedLocalHistoryUsesExactCountsInsteadOfTheOnlineChartSnapshot() {
        val track = ListeningTrack("Track", "Artist")
        val chartCounts = mapOf(track.identity to 4L)
        val request = LocalHistoryRequest()
        val page = LocalHistoryPage(1, 1, 1, request, emptyList(), mapOf(track.identity to 7L))
        val dashboard = ListeningDashboard(localRevision = 1L, localPage = page, localPlayingCount = 9L)

        assertEquals(4L, ListeningDashboard().songCount(track, chartCounts))
        assertEquals(7L, dashboard.songCount(track, chartCounts))
        assertEquals(9L, dashboard.songCount(track, chartCounts, playingNow = true))
    }

    @Test
    fun pagingFailsWhenTheCursorCannotCoverAllEntriesAtItsBoundary() = runBlocking {
        val sameSecond = (1..1_001).map { record(now, "Track " + it) }
        val result = runCatching { readListeningChart(now, ListeningChartRange.WEEK, fetch = pages(sameSecond)) }

        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun malformedLaterPagesCannotProduceAPartialChart() = runBlocking {
        val plays = (0L..500L).map { record(now - it) }
        var calls = 0
        val result = runCatching {
            readListeningChart(now, ListeningChartRange.WEEK) { before, count ->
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

        val chart = readListeningChart(now, ListeningChartRange.WEEK) { before, _ ->
            calls += before
            if (calls.size == 1) ListeningPage(listOf(valid), 500, now, boundary) else page(listOf(older))
        }

        assertEquals(listOf(now + 1, boundary + 1), calls)
        assertEquals(2L, chart.ranks(ListeningChartRange.WEEK).single().count)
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

    @Test
    fun oneWindowRanksArtistCreditsAlbumGroupsAndSongs() = runBlocking {
        val collaboration = ListeningTrack("First", "Artist A & Artist B", "Edition One", "song",
            artistCredits = listOf(ListeningArtist("Artist A", "a"), ListeningArtist("Artist B", "b")),
            releaseGroupMbid = "group")
        val repeat = collaboration.copy(album = "Edition Two", artistCredits = listOf(ListeningArtist("ARTIST A", "A")))
        val other = ListeningTrack("Other", "Other Artist", "Edition One")
        val noAlbum = ListeningTrack("Single", "Other Artist")
        val records = listOf(collaboration, repeat, other, noAlbum).mapIndexed { index, track ->
            ListeningRecord(track, now - index)
        }

        val window = readListeningChart(now, ListeningChartRange.WEEK, fetch = pages(records))
        val artist = window.ranks(ListeningChartRange.WEEK, ListeningChartDimension.ARTIST).associate { it.name to it.count }
        val albums = window.ranks(ListeningChartRange.WEEK, ListeningChartDimension.ALBUM)

        assertEquals(mapOf("Artist A" to 2L, "Artist B" to 1L, "Other Artist" to 2L), artist)
        assertEquals(listOf(2L, 1L), albums.map(ListeningRank::count))
        assertEquals(listOf("Artist A & Artist B", "Other Artist"), albums.map(ListeningRank::artist))
        assertEquals(listOf(2L, 1L, 1L), window.ranks(ListeningChartRange.WEEK).map(ListeningRank::count))
        assertEquals(albums, window.ranks(ListeningChartRange.MONTH, ListeningChartDimension.ALBUM))
    }

    @Test
    fun monthContinuesAnExistingWindowWithoutRefetchingItsFirstPage() = runBlocking {
        val week = (0L..49L).map { record(now - it) }
        val older = (0L..749L).map { record(now - 8 * 86_400L - it) }
        val monthBoundary = record(now - 30 * 86_400L)
        val beforeMonth = record(monthBoundary.listenedAt - 1)
        val requests = mutableListOf<Long>()
        val fetch: suspend (Long, Int) -> ListeningPage = { before, count ->
            requests += before
            pages(week + older + monthBoundary + beforeMonth)(before, count)
        }
        val initial = readListeningChart(now, ListeningChartRange.WEEK, fetch = fetch)
        val previousCursor = requireNotNull(initial.before)
        assertEquals(listOf(now + 1), requests)
        assertTrue(initial.charts().keys.none { it.range == ListeningChartRange.MONTH })

        val extended = readListeningChart(now + 10, ListeningChartRange.MONTH, initial, fetch)

        assertEquals(listOf(now + 1, previousCursor), requests)
        assertEquals(50L, extended.ranks(ListeningChartRange.WEEK).single().count)
        assertEquals(801L, extended.ranks(ListeningChartRange.MONTH).single().count)
        assertTrue(initial.charts().keys.none { it.range == ListeningChartRange.MONTH })
    }

    @Test
    fun cachedChartCapsAreIsolatedAndReuseLargerResults() = runBlocking {
        val window = readListeningChart(now, ListeningChartRange.WEEK, fetch = pages((1..110).map {
            record(now - it, "Song $it")
        }))
        val large = ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.ARTIST, 100)
        val small = large.copy(limit = 20)
        val lastLarge = ListeningSnapshotValue(listOf(ListeningRank("Large", 100)), now - 1)
        val lastSmall = ListeningSnapshotValue(listOf(ListeningRank("Small", 50)), now)
        val snapshot = ListeningSnapshot(charts = window.charts() + mapOf(large to lastLarge, small to lastSmall))

        assertEquals(100, window.ranks(ListeningChartRange.WEEK).size)
        assertEquals(lastSmall, snapshot.chart(small))
        assertEquals(lastLarge, snapshot.chart(large.copy(limit = 50), coveredOnly = true))
        assertEquals(null, snapshot.chart(large.copy(dimension = ListeningChartDimension.ALBUM)))
        val partial = ListeningSnapshot(charts = mapOf(small to lastSmall))
        assertEquals(lastSmall, partial.chart(large))
        assertEquals(null, partial.chart(large, coveredOnly = true))
    }

    private fun ListeningWindowRanks.ranks(
        range: ListeningChartRange,
        dimension: ListeningChartDimension = ListeningChartDimension.SONG,
    ) = charts().getValue(ListeningChartKey(range, dimension, LISTENING_CHART_MAX)).value

    private fun record(at: Long, title: String = "Track") = ListeningRecord(ListeningTrack(title, "Artist"), at)

    private fun pages(records: List<ListeningRecord>): suspend (Long, Int) -> ListeningPage {
        val sorted = records.sortedByDescending(ListeningRecord::listenedAt)
        return { before, count -> page(sorted.asSequence().filter { it.listenedAt < before }.take(count).toList()) }
    }

    private fun page(records: List<ListeningRecord>) = ListeningPage(
        records, records.size, records.firstOrNull()?.listenedAt, records.lastOrNull()?.listenedAt,
    )
}
