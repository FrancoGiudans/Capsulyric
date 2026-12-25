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

package com.example.islandlyrics.integration.lastfm

import android.content.Context
import com.example.islandlyrics.core.logging.AppLogger
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.integration.scrobble.ListeningSample
import com.example.islandlyrics.integration.scrobble.ListeningUpdate

internal class LastFmScrobbleManager(context: Context) {
    private val store = LastFmSecureStore(context)
    private val api = LastFmApiClient(networkAllowed = { !OfflineModeManager.isEnabled(context) })

    fun connectedAccount(): LastFmCredentials? = store.getCredentials().takeIf { it.isConnected }

    fun isSameAccount(credentials: LastFmCredentials): Boolean = store.getCredentials() == credentials

    suspend fun submit(
        credentials: LastFmCredentials,
        sample: ListeningSample,
        update: ListeningUpdate,
        startedAt: Long,
    ): Boolean {
        val track = LastFmTrack(sample.title, sample.artist, durationSeconds = sample.durationMs / 1_000)
        val result = when (update) {
            ListeningUpdate.NOW_PLAYING -> api.updateNowPlaying(credentials, track)
            ListeningUpdate.LISTEN -> api.scrobble(credentials, track, startedAt)
        }
        result.onFailure { AppLogger.getInstance().e("LastFm", "Last.fm submission failed") }
        return result.isSuccess
    }
}
