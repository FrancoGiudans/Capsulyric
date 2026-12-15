package com.example.islandlyrics.feature.lastfm

import com.example.islandlyrics.R
import com.example.islandlyrics.integration.scrobble.HistoryTransferDirection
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
    fun historyTransferOptionsFollowTheCurrentArchive() {
        assertEquals(
            listOf(
                HistoryTransferOption(HistoryTransferDirection.APPLE_TO_DEVICE, R.string.history_transfer_from_apple),
                HistoryTransferOption(HistoryTransferDirection.BRAINZ_TO_DEVICE, R.string.history_transfer_from_brainz),
                HistoryTransferOption(HistoryTransferDirection.DEVICE_TO_BRAINZ, R.string.history_transfer_to_brainz),
            ),
            ListeningSyncPlatform.DEVICE.historyTransferOptions,
        )
        assertEquals(
            listOf(
                HistoryTransferOption(HistoryTransferDirection.DEVICE_TO_BRAINZ, R.string.history_transfer_from_device),
                HistoryTransferOption(HistoryTransferDirection.BRAINZ_TO_DEVICE, R.string.history_transfer_to_device),
            ),
            ListeningSyncPlatform.LISTENBRAINZ.historyTransferOptions,
        )
        assertTrue(ListeningSyncPlatform.LAST_FM.historyTransferOptions.isEmpty())
    }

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

    @Test
    fun profileSummaryCoversUnconfiguredOfflineLocalAndPendingStates() {
        assertEquals(
            ListeningProfileSummary(null, ListeningProfileSubtitle.Default, ListeningProfileTone.NONE),
            resolveListeningProfileSummary(ListeningProfileSnapshot()),
        )
        assertEquals(
            ListeningProfileSummary(null, ListeningProfileSubtitle.OfflineUnconfigured, ListeningProfileTone.NONE),
            resolveListeningProfileSummary(ListeningProfileSnapshot(offlineMode = true)),
        )
        assertEquals(
            ListeningProfileSummary(null, ListeningProfileSubtitle.LocalActive, ListeningProfileTone.ACTIVE),
            resolveListeningProfileSummary(ListeningProfileSnapshot(localEnabled = true)),
        )
        assertEquals(
            ListeningProfileSummary(
                null,
                ListeningProfileSubtitle.Paused(emptyList(), includesLocal = true),
                ListeningProfileTone.WARNING,
            ),
            resolveListeningProfileSummary(ListeningProfileSnapshot(localEnabled = true, localPaused = true)),
        )
        assertEquals(
            ListeningProfileSummary(
                null,
                ListeningProfileSubtitle.SinglePending(ListeningSyncPlatform.LISTENBRAINZ),
                ListeningProfileTone.WARNING,
            ),
            resolveListeningProfileSummary(ListeningProfileSnapshot(listenBrainzPending = true)),
        )
        assertEquals(
            ListeningProfileSummary(null, ListeningProfileSubtitle.BothPending, ListeningProfileTone.WARNING),
            resolveListeningProfileSummary(
                ListeningProfileSnapshot(
                    listenBrainzPending = true,
                    listenBrainzUserName = "unverifiedListenBrainz",
                    lastFmPending = true,
                    lastFmUserName = "unverifiedLastFm",
                )
            ),
        )
        // Active local recording suppresses stale pending cloud credentials on the top settings card.
        assertEquals(
            ListeningProfileSummary(null, ListeningProfileSubtitle.LocalActive, ListeningProfileTone.ACTIVE),
            resolveListeningProfileSummary(ListeningProfileSnapshot(lastFmPending = true, localEnabled = true)),
        )
    }

    @Test
    fun profileSummaryListsOnlyBoundActiveSourcesAndAllThreeWhenAllEnabled() {
        // Blank Last.fm username falls back cleanly without crashing.
        val blankUser = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                lastFmConnected = true,
                lastFmUserName = "   ",
                lastFmSelected = true,
                masterSyncEnabled = true,
            )
        )
        assertNull(blankUser.accountName)
        assertNull(blankUser.avatarInitial)
        assertEquals(
            ListeningProfileSubtitle.CloudSyncing(listOf(ListeningSyncPlatform.LAST_FM)),
            blankUser.subtitle,
        )
        assertEquals(ListeningProfileTone.ACTIVE, blankUser.tone)

        // ListenBrainz + local active ignores pending or unchecked Last.fm completely.
        val lbAndLocalWithPendingLastFm = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "lbUser",
                listenBrainzSelected = true,
                lastFmPending = true,
                masterSyncEnabled = true,
                localEnabled = true,
            )
        )
        assertEquals("lbUser", lbAndLocalWithPendingLastFm.accountName)
        assertEquals("L", lbAndLocalWithPendingLastFm.avatarInitial)
        assertEquals(
            ListeningProfileSubtitle.MixedActive(listOf(ListeningSyncPlatform.LISTENBRAINZ)),
            lbAndLocalWithPendingLastFm.subtitle,
        )
        assertEquals(ListeningProfileTone.ACTIVE, lbAndLocalWithPendingLastFm.tone)

        // Connected-but-unchecked Last.fm is omitted and does not hijack avatarInitial.
        val lbActiveLastFmUnchecked = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "nova",
                listenBrainzSelected = true,
                lastFmConnected = true,
                lastFmUserName = "oldUser",
                lastFmSelected = false,
                masterSyncEnabled = true,
                localEnabled = true,
                lastViewedPlatform = ListeningSyncPlatform.LAST_FM,
            )
        )
        assertEquals("nova", lbActiveLastFmUnchecked.accountName)
        assertEquals("N", lbActiveLastFmUnchecked.avatarInitial)
        assertEquals(
            ListeningProfileSubtitle.MixedActive(listOf(ListeningSyncPlatform.LISTENBRAINZ)),
            lbActiveLastFmUnchecked.subtitle,
        )

        // All three platforms bound and active -> all three listed.
        val allThreeActive = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "lbUser",
                listenBrainzSelected = true,
                lastFmConnected = true,
                lastFmUserName = " \uD83C\uDFB5Nick ",
                lastFmSelected = true,
                masterSyncEnabled = true,
                localEnabled = true,
                lastViewedPlatform = ListeningSyncPlatform.LAST_FM,
            )
        )
        assertEquals("\uD83C\uDFB5Nick", allThreeActive.accountName)
        assertEquals("\uD83C\uDFB5", allThreeActive.avatarInitial)
        assertEquals(
            ListeningProfileSubtitle.MixedActive(
                listOf(ListeningSyncPlatform.LISTENBRAINZ, ListeningSyncPlatform.LAST_FM)
            ),
            allThreeActive.subtitle,
        )
        assertEquals(ListeningProfileTone.ACTIVE, allThreeActive.tone)

        // All three enabled, offline -> local active + cloud offline hint.
        val offlineWithLocalAndEnabledCloud = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "alice",
                listenBrainzSelected = true,
                masterSyncEnabled = true,
                offlineMode = true,
                localEnabled = true,
            )
        )
        assertEquals(ListeningProfileSubtitle.LocalActiveCloudOffline, offlineWithLocalAndEnabledCloud.subtitle)
        assertEquals(ListeningProfileTone.ACTIVE, offlineWithLocalAndEnabledCloud.tone)

        // Offline with cloud connected but sync disabled + local active -> just LocalActive (no false cloud offline).
        val offlineWithUncheckedCloud = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "alice",
                listenBrainzSelected = false,
                offlineMode = true,
                localEnabled = true,
            )
        )
        assertEquals(ListeningProfileSubtitle.LocalActive, offlineWithUncheckedCloud.subtitle)

        // Offline with only ListenBrainz selected (Last.fm connected but unchecked) -> only ListenBrainz offline.
        val offlineCloudOnlySelected = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "alice",
                listenBrainzSelected = true,
                lastFmConnected = true,
                lastFmUserName = "bob",
                lastFmSelected = false,
                masterSyncEnabled = true,
                offlineMode = true,
            )
        )
        assertEquals(
            ListeningProfileSubtitle.CloudOffline(listOf(ListeningSyncPlatform.LISTENBRAINZ)),
            offlineCloudOnlySelected.subtitle,
        )
        assertEquals(ListeningProfileTone.MUTED, offlineCloudOnlySelected.tone)

        // Paused master switch + local paused with both cloud bound & selected -> all three shown as paused.
        val allThreePaused = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "alice",
                listenBrainzSelected = true,
                lastFmConnected = true,
                lastFmUserName = "bob",
                lastFmSelected = true,
                masterSyncEnabled = false,
                localEnabled = true,
                localPaused = true,
            )
        )
        assertEquals("alice", allThreePaused.accountName)
        assertEquals("A", allThreePaused.avatarInitial)
        assertEquals(
            ListeningProfileSubtitle.Paused(
                platforms = listOf(ListeningSyncPlatform.LISTENBRAINZ, ListeningSyncPlatform.LAST_FM),
                includesLocal = true,
            ),
            allThreePaused.subtitle,
        )
        assertEquals(ListeningProfileTone.WARNING, allThreePaused.tone)
    }

    private fun records(count: Int) = List(count) { index ->
        ListeningRecord(ListeningTrack("Track $index", "Artist"), 1_000L - index)
    }
}
