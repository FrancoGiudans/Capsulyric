/*
 *
 *  * Copyright (c) 2026 FrancoGiudans
 *  *
 *  * This file is part of Capsulyric.
 *  *
 *  * Capsulyric is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * Capsulyric is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 *
 *
 */

package com.example.islandlyrics.lyrics.state

internal fun LyricRepository.MediaInfo.matchesTrack(other: LyricRepository.MediaInfo): Boolean =
    packageName == other.packageName && title == other.title && artist == other.artist &&
        (mediaId.isBlank() || other.mediaId.isBlank() || mediaId == other.mediaId) &&
        (mediaUri.isBlank() || other.mediaUri.isBlank() || mediaUri == other.mediaUri)

internal class TrackChangeDetector {
    private var previous: LyricRepository.MediaInfo? = null

    fun didTrackChange(next: LyricRepository.MediaInfo?): Boolean {
        val last = previous
        if (last == null || next == null || !last.matchesTrack(next)) {
            previous = next
            return last != null || next != null
        }
        // Some players omit identifiers on intermediate metadata callbacks.
        previous = next.copy(
            mediaId = next.mediaId.ifBlank { last.mediaId },
            mediaUri = next.mediaUri.ifBlank { last.mediaUri }
        )
        return false
    }
}
