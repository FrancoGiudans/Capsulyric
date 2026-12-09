/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 *
 * Capsulyric is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Capsulyric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.islandlyrics.integration.scrobble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListeningCoverKeyTest {
    @Test
    fun albumMatchesAcrossSongNamesAndOptionalMusicBrainzIdentifiers() {
        val local = ListeningTrack("First", "Beyoncé & Friends", "Album")
        val remote = ListeningTrack("Second", "  BEYONCÉ & FRIENDS ", " ALBUM ", recordingMbid = "track-id",
            coverUrl = "https://example.test/cover.jpg", releaseGroupMbid = "release-group", releaseMbid = "release-id")
        assertEquals(listeningCoverKey(local), listeningCoverKey(remote))
        assertNotEquals(listeningCoverKey(local), listeningCoverKey(remote.copy(artist = "Another artist")))
    }

    @Test
    fun genericAlbumsUseTheSongAndArtistRatherThanSharingAllSingles() {
        val first = ListeningTrack("First", "Band / A, B & C")
        val key = listeningCoverKey(first)
        for (album in listOf("", " Unknown ", "Unknown Album", "Single", "未知专辑")) {
            assertEquals(key, listeningCoverKey(first.copy(album = album)))
            assertNotEquals(key, listeningCoverKey(first.copy(title = "Second", album = album)))
        }
        assertNotEquals(key, listeningCoverKey(first.copy(album = "First")))
        assertNull(listeningCoverKey(first.copy(artist = "")))
    }
}
