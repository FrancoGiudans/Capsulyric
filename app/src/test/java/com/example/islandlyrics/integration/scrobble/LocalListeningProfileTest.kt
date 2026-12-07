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

import com.example.islandlyrics.feature.lastfm.ListeningProfileSnapshot
import com.example.islandlyrics.feature.lastfm.ListeningSyncPlatform
import com.example.islandlyrics.feature.lastfm.resolveListeningProfileSummary
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalListeningProfileTest {
    @Test fun normalizeLocalProfileNameTrimsCollapsesAndLimitsCodePoints() {
        assertNull(normalizeLocalProfileName(null))
        assertNull(normalizeLocalProfileName("   \n\t  "))
        assertEquals("Alice Bob", normalizeLocalProfileName("  Alice\n\t  Bob  "))

        val fortyEmoji = "\uD83C\uDFB5".repeat(MAX_LOCAL_PROFILE_NAME_CODE_POINTS)
        val fortyTwoEmoji = "$fortyEmoji\uD83C\uDFB5\uD83C\uDFB5"
        val normalized = normalizeLocalProfileName(fortyTwoEmoji)
        assertEquals(fortyEmoji, normalized)
        assertEquals(
            MAX_LOCAL_PROFILE_NAME_CODE_POINTS,
            normalized!!.codePointCount(0, normalized.length),
        )
    }

    @Test fun centerCropSquareBoundsCropsAroundCenter() {
        assertArrayEquals(intArrayOf(100, 0, 200), centerCropSquareBounds(400, 200))
        assertArrayEquals(intArrayOf(0, 150, 300), centerCropSquareBounds(300, 600))
        assertArrayEquals(intArrayOf(0, 0, 256), centerCropSquareBounds(256, 256))
    }

    @Test fun listeningProfileSummaryIntegratesLocalNameAndAvatarRevision() {
        val localOnly = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                localEnabled = true,
                localUserName = "  Local Listener ",
                localAvatarRevision = 3L,
            )
        )
        assertEquals("Local Listener", localOnly.accountName)
        assertEquals("L", localOnly.avatarInitial)
        assertEquals(3L, localOnly.localAvatarRevision)

        val preferredDeviceOverCloud = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "lb_user",
                listenBrainzSelected = true,
                masterSyncEnabled = true,
                localEnabled = true,
                lastViewedPlatform = ListeningSyncPlatform.DEVICE,
                localUserName = "My Device",
                localAvatarRevision = 7L,
            )
        )
        assertEquals("My Device", preferredDeviceOverCloud.accountName)
        assertEquals(7L, preferredDeviceOverCloud.localAvatarRevision)

        val cloudPreferredWithLocalAvatar = resolveListeningProfileSummary(
            ListeningProfileSnapshot(
                listenBrainzConnected = true,
                listenBrainzUserName = "lb_user",
                listenBrainzSelected = true,
                masterSyncEnabled = true,
                lastViewedPlatform = ListeningSyncPlatform.LISTENBRAINZ,
                localUserName = "My Device",
                localAvatarRevision = 9L,
            )
        )
        assertEquals("lb_user", cloudPreferredWithLocalAvatar.accountName)
        assertEquals(9L, cloudPreferredWithLocalAvatar.localAvatarRevision)
    }
}
