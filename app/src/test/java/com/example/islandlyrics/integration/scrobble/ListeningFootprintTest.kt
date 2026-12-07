package com.example.islandlyrics.integration.scrobble

import com.example.islandlyrics.integration.listenbrainz.ListenBrainzExport
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzExportStatus
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ListeningFootprintTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun localDateHourAndYearUseTheDeviceOffset() {
        val local = calculate("2026-01-01", "Asia/Kolkata",
            "2025-12-31T18:29:59Z", "2025-12-31T18:30:00Z", "2025-12-31T19:10:00Z")
        assertEquals(2L, local.todayCount)
        assertEquals(2L, local.yearToDate)
        assertEquals(2, local.currentStreak)
        assertEquals(2L, local.daysSinceFirst)
        assertEquals(2L, local.activity.getValue(FootprintRange.ALL).hours[0])
        assertEquals(1L, local.activity.getValue(FootprintRange.ALL).hours[23])
    }

    @Test
    fun yearToDateAverageIncludesDaysWithoutListensAndUsesTheLocalYear() {
        val stats = calculate("2024-03-01", "Asia/Kolkata",
            "2023-12-31T18:29:59Z", "2023-12-31T18:30:00Z",
            "2024-02-29T01:00:00Z", "2024-02-29T03:00:00Z", "2024-03-01T18:30:00Z")

        assertEquals(3L, stats.yearToDate)
        assertEquals(2, stats.yearActiveDays)
        assertEquals(3.0 / 61, stats.yearDailyAverage, 0.000001)
    }

    @Test
    fun repeatedAndSkippedDstHoursUseTheSameLocalBuckets() {
        val fall = calculate("2025-11-02", "America/New_York", "2025-11-02T05:30:00Z", "2025-11-02T06:30:00Z")
        assertEquals(2L, fall.activity.getValue(FootprintRange.MONTH).hours[1])
        assertEquals(2L, fall.todayCount)
        val spring = calculate("2025-03-09", "America/New_York", "2025-03-09T06:59:00Z", "2025-03-09T07:00:00Z")
        val hours = spring.activity.getValue(FootprintRange.YEAR).hours
        assertEquals(listOf(1L, 0L, 1L), hours.subList(1, 4))
    }

    @Test
    fun yesterdayKeepsTheStreakUntilTodayEndsAndWindowsCountLocalDates() {
        val stats = calculate("2026-06-30", "UTC",
            "2025-06-30T23:59:59Z", "2025-07-01T00:00:00Z", "2026-05-31T23:59:59Z",
            "2026-06-01T00:00:00Z", "2026-06-27T10:00:00Z", "2026-06-28T18:00:00Z", "2026-06-29T00:00:00Z")
        assertEquals(0L, stats.todayCount)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
        assertEquals(4L, stats.activity.getValue(FootprintRange.MONTH).total)
        assertEquals(6L, stats.activity.getValue(FootprintRange.YEAR).total)
        assertEquals(7L, stats.activity.getValue(FootprintRange.ALL).total)
    }

    @Test
    fun alignedGridPreservesEveryLeapDayAndEndsAtTodayForTheCurrentYear() {
        val full = calculate("2026-04-21", "UTC")
        val leap = full.weeks(2012)
        assertEquals(54, leap.size)
        assertEquals(366, leap.flatten().count { it != null })
        assertEquals(LocalDate.of(2012, 12, 31), leap.last().first())
        assertEquals(LocalDate.of(2026, 4, 21), full.weeks(2026).flatten().filterNotNull().last())
        assertEquals(53, full.weeks(2025).size)
    }

    @Test
    fun memoriesCrossTheYearBoundaryAndHandleAFormerNonLeapYear() {
        val newYear = calculate("2026-01-01", "UTC", "2024-12-31T23:00:00Z", "2025-01-01T10:00:00Z")
        assertEquals(1L, newYear.memories.first().sameDay)
        assertEquals(2L, newYear.memories.first().weekAround)
        val leap = calculate("2024-02-29", "UTC", "2023-02-28T10:00:00Z")
        assertNull(leap.memories.first().date)
        assertEquals(0L, leap.memories.first().sameDay)
        assertEquals(1L, leap.memories.first().weekAround)
    }

    @Test
    fun milestonesUseThousandPlayStepsBeforeTenThousand() {
        assertEquals(100L, footprintMilestone(0).next)
        assertEquals(1_000L, footprintMilestone(999).next)
        assertEquals(2_000L, footprintMilestone(1_000).next)
        assertEquals(8_000L, footprintMilestone(7_999).next)
        assertEquals(0.5f, footprintMilestone(9_500).progress, 0.001f)
        assertEquals(20_000L, footprintMilestone(10_000).next)
    }

    @Test
    fun fullPagesRequireExportEvenWhenTheExpectedTotalMatches() {
        assertFalse(footprintNeedsExport(999, expected = 999))
        assertTrue(footprintNeedsExport(998, expected = 999))
        assertTrue(footprintNeedsExport(1_000, expected = 1_000))
        assertTrue(footprintNeedsExport(1_000))
        assertFalse(footprintNeedsExport(999))
    }

    @Test
    fun exportReuseRequiresMatchingBoundsAndAUsableArchive() {
        val request = FootprintExportRequest(100, 200, freshSince = 300)
        val completed = ListenBrainzExport(7, ListenBrainzExportStatus.COMPLETED, 350, 500, 100, 200)
        assertTrue(completed.usable(request, 499))
        assertFalse(completed.usable(request, 500))
        assertFalse(completed.usable(request.copy(to = 300), 499))
        assertFalse(completed.copy(createdAt = 299).usable(request, 499))
        assertTrue(completed.copy(createdAt = 299).usable(request.copy(id = 7), 499))
        assertTrue(completed.copy(status = ListenBrainzExportStatus.IN_PROGRESS, availableUntil = null).usable(request, 499))
        assertFalse(completed.copy(status = ListenBrainzExportStatus.FAILED).usable(request, 499))
    }

    @Test
    fun archiveStreamsOnlyListensAndVerifiesItsOwner() {
        val file = temporary.newFile("history.zip")
        archive(file, "listener")
        val listens = mutableListOf<FootprintListen>()
        readFootprintArchive(file, "listener", listens::add)
        assertEquals(listOf("msid:first", "msid:second"), listens.map(FootprintListen::recordingKey))
        assertTrue(listens.all { it.at == 10L })
        assertNull(listens.first().track)
        val mapped = requireNotNull(listens.last().track)
        assertEquals("Track", mapped.title)
        assertEquals("Recording", mapped.recordingMbid)
        assertEquals(listOf(ListeningArtist("Artist", "Artist ID")), mapped.artistCredits)
        assertEquals("Release Edition", mapped.releaseMbid)
        assertEquals("https://coverartarchive.org/release/00000000-0000-0000-0000-000000000001/42-250.jpg", mapped.coverUrl)
        assertThrows(IllegalArgumentException::class.java) {
            readFootprintArchive(file, "other") { error("Wrong account reached the receiver") }
        }
    }

    @Test
    fun replacingAnOverlapRemovesDeletedPlaysAndUsesLocalBuckets() {
        val baseline = calculate("2026-01-01", "Asia/Kolkata",
            "2025-12-31T18:00:00Z", "2025-12-31T18:29:59Z", "2025-12-31T18:30:00Z")
        val removed = calculate("2026-01-01", "Asia/Kolkata",
            "2025-12-31T18:29:59Z", "2025-12-31T18:30:00Z")
        val inserted = calculate("2026-01-01", "Asia/Kolkata", "2025-12-31T19:31:00Z")
        val desired = calculate("2026-01-01", "Asia/Kolkata",
            "2025-12-31T18:00:00Z", "2025-12-31T19:31:00Z")
        assertEquals(desired, baseline.replacing(removed, inserted))
    }

    private fun calculate(today: String, zone: String, vararg listens: String): FootprintStats =
        footprintStats(FootprintCalendar(LocalDate.parse(today), ZoneId.of(zone))) { consume ->
            listens.forEach { consume(Instant.parse(it).epochSecond, 1L) }
        }

    private fun archive(file: File, user: String) {
        ZipOutputStream(file.outputStream()).use { zip ->
            fun entry(name: String, data: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data.toByteArray())
                zip.closeEntry()
            }
            entry("listens/2026/01.jsonl",
                """{"listened_at":10.0,"recording_msid":"first"}
                    |{"listened_at":10,"recording_msid":"second","track_metadata":{"track_name":"Track","artist_name":"Artist","release_name":"Album","mbid_mapping":{"recording_mbid":"Recording","release_mbid":"Release Edition","artists":[{"artist_credit_name":"Artist","artist_mbid":"Artist ID"}],"caa_release_mbid":"00000000-0000-0000-0000-000000000001","caa_id":42}}}""".trimMargin())
            entry("feedback.jsonl", "Deliberately ignored")
            entry("user.json", """{"user_id":1,"username":"$user"}""")
        }
    }
}
