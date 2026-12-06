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

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

internal class LocalListeningHistoryRepository private constructor(private val context: Context) {
    private val store = ListeningFootprintStore.of(context)
    private val preferences = AppPreferences.of(context)
    val recordingPreferences = AppPreferences.localListening(context)
    private val policy = AtomicLong()
    private val policyListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == AppPreferences.Keys.LOCAL_LISTENING_ENABLED ||
            key == AppPreferences.Keys.PARSER_RULES_JSON || key == "service_enabled"
        ) policy.incrementAndGet()
    }

    val enabled get() = AppPreferences.isLocalListeningEnabled(recordingPreferences)
    val playbackAvailable get() = preferences.getBoolean("service_enabled", true)
    val policyVersion get() = policy.get()
    val captureGeneration get() = store.localCaptureGeneration
    val revision = store.localRevision

    private val mutablePlaying = MutableStateFlow<ListeningTrack?>(null)
    val playing = mutablePlaying.asStateFlow()

    init {
        preferences.registerOnSharedPreferenceChangeListener(policyListener)
        recordingPreferences.registerOnSharedPreferenceChangeListener(policyListener)
    }

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        policy.incrementAndGet()
        recordingPreferences.edit { putBoolean(AppPreferences.Keys.LOCAL_LISTENING_ENABLED, value) }
        if (!value) publishPlaying(null)
    }

    fun canRecord(rule: ParserRule?): Boolean =
        enabled && playbackAvailable && rule?.enabled == true && rule.useLocalListening

    fun publishPlaying(track: ListeningTrack?) {
        mutablePlaying.value = track
    }

    fun append(event: LocalListeningEvent, generation: Long, policyVersion: Long): Boolean =
        store.appendDevice(event, generation, footprintCalendar()) {
            policyVersion == this.policyVersion && event.playerPackage?.let {
                canRecord(ParserRuleHelper.getRuleForPackage(context, it))
            } == true
        }

    suspend fun dashboard(
        previous: ListeningDashboard,
        calendar: FootprintCalendar,
        now: Long,
        tabShowsHistory: Boolean,
        chart: ListeningChartKey?,
        request: LocalHistoryRequest,
        playing: ListeningTrack?,
    ): ListeningDashboard = withContext(Dispatchers.IO) {
        store.readDevice { db, revision ->
            val base = previous.takeIf { it.historyScope == ListeningHistoryScope.Device }
                ?: ListeningDashboard(historyScope = ListeningHistoryScope.Device)
            val current = base.copy(playingNow = playing?.let { ListeningSnapshotValue(it, now) })
            if (db == null) {
                current.copy(
                    snapshot = ListeningSnapshot(
                        recent = ListeningSnapshotValue(emptyList(), now),
                        totals = ListeningSnapshotValue(ListeningTotals(0, 0, calendar.today.toString(), calendar.zone.id), now),
                        allTime = ListeningSnapshotValue(0L, now),
                        charts = chart?.let { mapOf(it to ListeningSnapshotValue(emptyList<ListeningRank>(), now)) }.orEmpty(),
                    ),
                    localRevision = revision,
                    localPage = LocalHistoryPage(revision, 1, 1, request, emptyList(), emptyMap()),
                    localPlayingCount = playing?.let { 0L },
                    recentExhausted = true,
                    issue = null,
                )
            } else db.readStoredListeningDashboard(current, revision, calendar, now, tabShowsHistory, chart, request)
                .copy(localPlayingCount = playing?.let { db.listeningSongCount(it) }, issue = null)
        }
    }

    suspend fun footprint(calendar: FootprintCalendar): ListeningFootprint = withContext(Dispatchers.IO) {
        ListeningFootprint(history = store.deviceFootprint(calendar) { ensureActive() },
            historyScope = ListeningHistoryScope.Device)
    }

    suspend fun delete(record: ListeningRecord): Boolean = withContext(Dispatchers.IO) {
        store.deleteDevice(record.listenedAt, requireNotNull(record.localKey), footprintCalendar())
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        val cleared = store.clearDevice()
        val repository = ListeningSyncReadRepository.of(context)
        val cloudGeneration = repository.cloudCoverGeneration
        val cloud = ListenBrainzSecureStore(context)
        if (cloud.getAccount()?.userName == null) {
            ListeningCoverStore.of(context).clear {
                revision.value == cleared && repository.cloudCoverGeneration == cloudGeneration
            }
        }
    }

    fun clearUnusedCoversAfterCloudRemoval() {
        if (enabled) return
        // The history owner is released before entering the cover owner.
        val emptyRevision = store.readDevice { db, version ->
            version.takeIf { db == null || db.listeningTotalCount() == 0L }
        } ?: return
        ListeningCoverStore.of(context).clear { !enabled && revision.value == emptyRevision }
    }

    companion object {
        private var instance: LocalListeningHistoryRepository? = null

        @Synchronized
        fun of(context: Context): LocalListeningHistoryRepository {
            val app = context.applicationContext
            return instance?.takeIf { it.context === app }
                ?: LocalListeningHistoryRepository(app).also { instance = it }
        }
    }
}
