package com.example.islandlyrics.integration.scrobble

import com.example.islandlyrics.integration.listenbrainz.listeningCoverUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningHistoryTransferTest {
    private val at = 1_735_689_600L
    private val scope = listeningAccountKey("verified-user")

    @Test fun transfersInBothDirectionsCheckOnlyTheArtistForAnAdCounter() {
        val counter = "广告 • 第 2 个，共 3 个"
        val base = play("Gemini", at, 1).event.copy(durationMs = 30_000L, listenedMs = 15_000L)
        val ad = base.track.copy(artist = counter)
        val song = base.track.copy(title = counter, album = counter)
        assertFalse(HistoryTransferPlay(base.copy(track = ad)).eligibleForBrainz())
        assertTrue(HistoryTransferPlay(base.copy(track = song)).eligibleForBrainz())
        assertFalse(ListeningRecord(ad, at).asHistoryTransferPlay(scope).event.hasTransferMetadata())
        assertTrue(ListeningRecord(song, at).asHistoryTransferPlay(scope).event.hasTransferMetadata())
    }

    @Test fun localProgressNeverSubstitutesForListeningEvidenceOrTheLegacyPairOfNulls() {
        val event = play("Track", at, 1).event
        fun restored(duration: Long?, listened: Long?, player: String? = "player") =
            HistoryTransferPlay(event.copy(durationMs = duration, listenedMs = listened, playerPackage = player))
                .toTransferJson().toTransferPlay()
        assertTrue(restored(null, null).eligibleForBrainz())
        assertFalse(restored(null, null, null).eligibleForBrainz())
        assertFalse(restored(null, 90_000).eligibleForBrainz())
        assertFalse(restored(180_000, null).eligibleForBrainz())
        assertFalse(restored(180_000, 0).eligibleForBrainz())
        assertFalse(restored(180_000, 36_000).eligibleForBrainz())
        assertFalse(restored(180_000, 89_999).eligibleForBrainz())
        val qualified = restored(180_000, 90_000)
        assertTrue(qualified.eligibleForBrainz())
        assertFalse(qualified.copy(fromBrainz = true).eligibleForBrainz())
        assertTrue(restored(600_000, 240_000).eligibleForBrainz())
    }

    @Test fun appleImportSkipsAdCountersButKeepsShortSongsWithTheSameTitle() {
        val activity = """
            Event Start Timestamp,Song Name,Artist Name,Play Duration Milliseconds,Media Duration In Milliseconds
            2025-05-03T01:00:00Z,Android,Ad • 1 of 4,30000,30000
            2025-05-03T01:00:30Z,Android,Artist,30000,30000
        """.trimIndent()
        val plays = mutableListOf<HistoryTransferPlay>()
        AppleMusicHistoryImporter().readActivity(activity.reader()) { plays.add(it) }
        assertEquals("Artist", plays.single().track.artist)
    }

    @Test fun transferOnlyTreatsUnambiguousSameSecondEvidenceAsAlreadyPresent() {
        val a = play("A", at, 1)
        val aAgain = play("A", at + 120, 2)
        val b = play("B", at, 3)
        val otherRelease = play("A", at, 4, "Another release")
        assertEquals(HistoryTransferMatch.PRESENT, decideHistoryTransfer(a, listOf(a, b)).match)
        assertEquals(HistoryTransferMatch.NEW, decideHistoryTransfer(aAgain, emptyList()).match)
        assertEquals(HistoryTransferMatch.NEW, decideHistoryTransfer(b, listOf(a)).match)
        assertEquals(HistoryTransferMatch.REVIEW, decideHistoryTransfer(a, listOf(otherRelease)).match)
        assertEquals(HistoryTransferMatch.REVIEW, decideHistoryTransfer(a, listOf(a), listOf(a, otherRelease)).match)
        assertEquals(HistoryTransferMatch.REVIEW, decideHistoryTransfer(a, listOf(a.copy(event = a.event.copy(at = at - 3)))).match)
    }

    @Test fun receiptChecksKeepOriginalTimesAndConfirmOnlyVisibleRows() {
        val a = play("A", at, 1)
        val b = play("B", at + 100, 2)
        val cloudA = ListeningRecord(a.track, at, "cloud-a")
        val previousB = ListeningRecord(b.track, at + 99, "cloud-b")
        assertEquals(listOf(a to cloudA), historyReceipts(listOf(a, b), listOf(cloudA, previousB), scope))
        assertTrue(historyReceipts(listOf(a), listOf(cloudA.copy(recordingMsid = null)), scope).isEmpty())
        assertTrue(historyReceipts(listOf(a), listOf(cloudA, cloudA.copy(recordingMsid = "other-msid")), scope).isEmpty())
        val source = cloudA.asHistoryTransferPlay(scope)
        assertEquals(source.sources, cloudA.copy(track = cloudA.track.copy(title = "Renamed display"))
            .asHistoryTransferPlay(scope).sources)
        assertNotEquals(source.key, cloudA.asHistoryTransferPlay(listeningAccountKey("other-user")).key)
    }

    @Test fun brainzToLocalPlayKeepsBackupValidatorColumnsCleanAndPreservesDuration() {
        val releaseMbid = "11111111-2222-3333-4444-555555555555"
        val recordingMbid = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
        val richTrack = ListeningTrack(
            title = "Track",
            artist = "Artist",
            album = "Album",
            recordingMbid = recordingMbid,
            coverUrl = listeningCoverUrl(releaseMbid, 42L),
            artistCredits = listOf(ListeningArtist("Artist", "12345678-1234-1234-1234-1234567890ab")),
            releaseMbid = releaseMbid,
            coverReleaseMbid = releaseMbid,
            coverId = 42L,
            durationMs = 210_000L,
        )
        val original = FootprintListen(at, "msid:abc-123", richTrack).asHistoryTransferPlay(scope)
        val restored = original.toTransferJson().toTransferPlay()

        assertTrue(restored.fromBrainz)
        assertEquals("Track", restored.track.title)
        assertEquals("Artist", restored.track.artist)
        assertEquals("Album", restored.track.album)
        assertNull(restored.track.recordingMbid)
        assertNull(restored.track.coverReleaseMbid)
        assertNull(restored.track.coverId)
        assertTrue(restored.track.artistCredits.isEmpty())
        assertEquals(original.sources, restored.sources)
        assertEquals(210_000L, restored.event.durationMs)
    }

    private fun play(title: String, at: Long, value: Int, album: String = "Album") = HistoryTransferPlay(
        LocalListeningEvent(at, ByteArray(16) { value.toByte() }, ListeningTrack(title, "Artist", album),
            "player", 180_000L, 90_000L),
    )
}
