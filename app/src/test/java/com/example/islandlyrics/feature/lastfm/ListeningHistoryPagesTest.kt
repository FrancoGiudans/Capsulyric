package com.example.islandlyrics.feature.lastfm

import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningDashboard
import com.example.islandlyrics.integration.scrobble.ListeningHistoryScope
import com.example.islandlyrics.integration.scrobble.ListeningSnapshotValue
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.integration.scrobble.LocalHistoryGroup
import com.example.islandlyrics.integration.scrobble.LocalHistoryPage
import com.example.islandlyrics.integration.scrobble.LocalHistoryRequest
import com.example.islandlyrics.lyrics.state.LyricRepository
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
        assertEquals(repeated.size.toLong(), expanded[19].repeatCount)
        assertEquals(repeated.drop(1), expanded.filter(ListeningHistoryRow::child).map { it.record })
        assertEquals(listOf(ListeningHistoryRow(following)), pages.rows(2, emptySet()))
        assertNull(pages.totalPages(100, exhausted = false))
    }

    @Test
    fun localPagesKeepTheDatabasePageNumberAndGroupCountWhenExpanded() {
        val records = records(3)
        val key = records.first().key
        val request = LocalHistoryRequest(page = 16, expanded = mapOf(key to 2))
        val local = LocalHistoryPage(2, 17, 50, request, listOf(LocalHistoryGroup(records, 100)), emptyMap())
        val pages = ListeningHistoryPages(emptyList(), collapse = true, local)

        assertEquals(17, pages.loadedPage(request.page))
        assertEquals(50L, pages.totalPages(null, exhausted = false))
        assertTrue(pages.hasPage(50))
        assertFalse(pages.hasPage(51))
        val rows = pages.rows(17, setOf(key))
        assertEquals(100L, rows.first().repeatCount)
        assertEquals(key, rows.last().moreFrom)
        assertEquals(records, rows.map(ListeningHistoryRow::record))
    }

    @Test
    fun onlyExplicitDeviceOwnershipShowsLivePlaybackWhileOffline() {
        val track = ListeningTrack("Track", "Artist")
        val live = ListeningSnapshotValue<ListeningTrack?>(track, 1L)
        val device = ListeningDashboard(playingNow = live, historyScope = ListeningHistoryScope.Device)
        val cloud = ListeningDashboard(playingNow = live, historyScope = ListeningHistoryScope.ListenBrainz("local"))
        assertEquals(track, device.currentTrack(1000L, offline = true))
        assertNull(cloud.currentTrack(1000L, offline = true))
        assertNull(ListeningDashboard(playingNow = live).currentTrack(1000L, offline = true))
    }

    @Test
    fun currentArtworkMatchesNormalizedTrackMetadataWhenCloudOmitsAlbum() {
        val current = LyricRepository.MediaInfo("Track", "Beyoncé", "player", 180_000L, album = "Release")
        val cloud = ListeningTrack(" TRACK ", "BEYONCE\u0301", recordingMbid = "cloud-id")

        assertTrue(cloud.matchesPlayingArtwork(current, current.albumArtKey))
        assertTrue(cloud.copy(album = " RELEASE ").matchesPlayingArtwork(current, current.albumArtKey))
        assertFalse(cloud.copy(album = "Another release").matchesPlayingArtwork(current, current.albumArtKey))
        assertFalse(cloud.copy(artist = "Another artist").matchesPlayingArtwork(current, current.albumArtKey))
    }

    @Test
    fun currentArtworkRejectsThePreviousCoverOrRowAfterChangingSongs() {
        val previous = LyricRepository.MediaInfo("First", "Artist", "player", 180_000L, album = "Release")
        val current = previous.copy(title = "Second")
        val currentRow = ListeningTrack(current.title, current.artist, current.album)
        val previousRow = ListeningTrack(previous.title, previous.artist, previous.album)

        assertFalse(currentRow.matchesPlayingArtwork(current, previous.albumArtKey))
        assertFalse(previousRow.matchesPlayingArtwork(current, current.albumArtKey))
        assertTrue(currentRow.matchesPlayingArtwork(current, current.albumArtKey))
    }

    private fun records(count: Int) = List(count) { index ->
        ListeningRecord(ListeningTrack("Track $index", "Artist"), 1_000L - index)
    }
}
