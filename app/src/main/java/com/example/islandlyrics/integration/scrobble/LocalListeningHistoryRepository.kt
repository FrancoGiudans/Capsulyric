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
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.edit
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper
import java.time.LocalDate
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
    // Writes use the global version. Elapsed time belongs to each player's uninterrupted grant.
    private val grantedSince = mutableMapOf<String, Long>()
    private val policyListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            null, AppPreferences.Keys.LOCAL_LISTENING_ENABLED, "service_enabled" -> invalidateGrants()
            AppPreferences.Keys.PARSER_RULES_JSON -> {
                // saveRules can notify us before it invalidates its package cache.
                val hasGrants = synchronized(grantedSince) { grantedSince.isNotEmpty() }
                val allowed: Set<String> = if (hasGrants && preferences.contains(key)) {
                    ParserRuleHelper.loadRules(context).filter(::canRecord).mapTo(mutableSetOf()) { it.packageName }
                } else emptySet()
                invalidateGrants(allowed)
            }
        }
    }

    val enabled get() = AppPreferences.isLocalListeningEnabled(recordingPreferences)
    val autoNormalizeEnabled get() = AppPreferences.isLocalListeningAutoNormalizeEnabled(recordingPreferences)
    val splitArtistsEnabled get() = AppPreferences.isLocalListeningSplitArtistsEnabled(recordingPreferences)
    val profileUserName get() = AppPreferences.localListeningUserName(recordingPreferences)
    val avatarRevision get() = AppPreferences.localListeningAvatarRevision(recordingPreferences)
    val canonicalConfig get() = LocalCanonicalConfig(autoNormalizeEnabled, splitArtistsEnabled)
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
        invalidateGrants()
        recordingPreferences.edit { putBoolean(AppPreferences.Keys.LOCAL_LISTENING_ENABLED, value) }
        if (!value) publishPlaying(null)
    }

    suspend fun setAutoNormalize(value: Boolean) {
        if (autoNormalizeEnabled == value) return
        recordingPreferences.edit { putBoolean(AppPreferences.Keys.LOCAL_LISTENING_AUTO_NORMALIZE, value) }
        withContext(Dispatchers.IO) { store.rebuildDeviceCanonical(footprintCalendar(), canonicalConfig) }
    }

    suspend fun setSplitArtists(value: Boolean) {
        if (splitArtistsEnabled == value) return
        recordingPreferences.edit { putBoolean(AppPreferences.Keys.LOCAL_LISTENING_SPLIT_ARTISTS, value) }
        withContext(Dispatchers.IO) { store.rebuildDeviceCanonical(footprintCalendar(), canonicalConfig) }
    }

    fun setProfileUserName(raw: String?) {
        val normalized = normalizeLocalProfileName(raw)
        recordingPreferences.edit {
            if (normalized == null) remove(AppPreferences.Keys.LOCAL_LISTENING_USERNAME)
            else putString(AppPreferences.Keys.LOCAL_LISTENING_USERNAME, normalized)
        }
    }

    suspend fun decodeProfileAvatarSource(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        LocalListeningProfileStore.decodeAvatarSource(context, uri)
    }

    suspend fun saveCroppedProfileAvatar(source: Bitmap, transform: LocalAvatarCropTransform): Boolean =
        withContext(Dispatchers.IO) {
            LocalListeningProfileStore.saveCroppedAvatar(context, source, transform)
        }

    suspend fun clearProfileAvatar() = withContext(Dispatchers.IO) {
        LocalListeningProfileStore.clearAvatar(context)
    }

    suspend fun loadProfileAvatar(): Bitmap? = withContext(Dispatchers.IO) {
        LocalListeningProfileStore.loadAvatar(context)
    }

    fun canRecord(rule: ParserRule?): Boolean =
        enabled && playbackAvailable && rule?.enabled == true && rule.useLocalListening

    private fun invalidateGrants(continuing: Set<String> = emptySet()) = synchronized(grantedSince) {
        grantedSince.keys.retainAll(continuing)
        policy.incrementAndGet()
    }

    fun authorizedSince(rule: ParserRule?): Long? {
        if (rule == null || !canRecord(rule)) return null
        return synchronized(grantedSince) { grantedSince.getOrPut(rule.packageName) { policyVersion } }
    }

    fun publishPlaying(track: ListeningTrack?) {
        mutablePlaying.value = track
    }

    fun append(event: LocalListeningEvent, generation: Long, policyVersion: Long): Boolean =
        capture(event, generation, policyVersion)?.changed == true

    fun capture(
        event: LocalListeningEvent, generation: Long, policyVersion: Long, onPolicyRejected: () -> Unit = {},
    ): LocalCapture? = store.captureDevice(event, generation, footprintCalendar(), canonicalConfig) {
        canCapture(event.playerPackage, policyVersion, onPolicyRejected)
    }

    fun updateEvidence(
        key: HistoryPlayKey, player: String, listenedMs: Long, generation: Long, policyVersion: Long,
        onPolicyRejected: () -> Unit = {},
    ) = store.updateDeviceEvidence(key, player, listenedMs, generation) {
        canCapture(player, policyVersion, onPolicyRejected)
    }

    private fun canCapture(player: String?, version: Long, onPolicyRejected: () -> Unit): Boolean {
        if (player == null) return false
        // A lookup can wait for a concurrent saveRules call and its preference listener.
        if (version == policyVersion && canRecord(ParserRuleHelper.getRuleForPackage(context, player)) &&
            version == policyVersion
        ) return true
        onPolicyRejected()
        return false
    }

    fun stageTransferSource(stage: HistoryTransferStage, check: () -> Unit) =
        store.readDevice { db, _ ->
            stage.write(HistoryTransferSlot.SOURCE) { insert ->
                db?.visitTransferPlays { play ->
                    check()
                    val _ = insert(play)
                }
            }
        }

    fun importTransfer(
        stage: HistoryTransferStage,
        generation: Long,
        check: () -> Unit,
        beforeCommit: () -> Unit = {},
        isPending: (HistoryTransferPlay) -> Boolean = { false },
        slot: HistoryTransferSlot = HistoryTransferSlot.SOURCE,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): HistoryTransferCounts =
        store.importDevice(stage, generation, footprintCalendar(), canonicalConfig, check, beforeCommit, isPending, slot, onProgress)

    fun activeTransferPlays(plays: List<HistoryTransferPlay>, expectedGeneration: Long): List<HistoryTransferPlay> =
        store.readDevice { db, _ ->
            if (expectedGeneration != store.localCaptureGeneration) throw HistoryTransferFailure(HistoryTransferIssue.CHANGED)
            plays.mapNotNull { db?.readTransferPlay(it.key) }
        }

    fun rememberTransferSources(pairs: List<Pair<HistoryPlayKey, HistorySourceKey>>) = store.rememberHistorySources(pairs)

    fun hasBrainzTransferLink(account: String, event: LocalListeningEvent): Boolean = store.readDevice { db, _ ->
        db ?: return@readDevice false
        var linked = 0
        db.visitLocalListens(HistoryTransferRange(event.at, event.at + 1)) { candidate ->
            if (compatibleHistoryTrack(event, candidate) &&
                db.historySourceLinks(HistoryTransferPlay(candidate).key).any {
                    it.first.source == HistorySource.BRAINZ && it.first.account == account
                }
            ) linked++
        }
        linked > 0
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
                .copy(localPlayingCount = playing?.let { db.listeningSongCount(it, config = canonicalConfig) }, issue = null)
        }
    }

    suspend fun footprint(calendar: FootprintCalendar): ListeningFootprint = withContext(Dispatchers.IO) {
        ListeningFootprint(history = store.deviceFootprint(calendar) { ensureActive() },
            historyScope = ListeningHistoryScope.Device)
    }

    suspend fun footprintDay(
        calendar: FootprintCalendar,
        date: LocalDate,
        offset: Long,
        limit: Int,
    ): List<ListeningRecord> = withContext(Dispatchers.IO) {
        store.readDevice { db, _ -> db?.listeningDayRecords(calendar, date, offset, limit).orEmpty() }
    }

    suspend fun delete(record: ListeningRecord): Boolean = withContext(Dispatchers.IO) {
        store.deleteDevice(record.listenedAt, requireNotNull(record.localKey), footprintCalendar())
    }

    suspend fun clear(keepMergeRules: Boolean = false) = withContext(Dispatchers.IO) {
        val cleared = store.clearDevice(keepMergeRules)
        val repository = ListeningSyncReadRepository.of(context)
        val cloudGeneration = repository.cloudCoverGeneration
        val cloud = ListenBrainzSecureStore(context)
        if (cloud.getAccount()?.userName == null) {
            ListeningCoverStore.of(context).clear {
                revision.value == cleared && repository.cloudCoverGeneration == cloudGeneration
            }
        }
    }

    suspend fun mergeSummary(): LocalMergeSummary {
        val lookup = withContext(Dispatchers.IO) {
            store.readDevice { db, _ ->
                val fp = db?.readLocalMergeSummaryFingerprint(canonicalConfig)
                    ?: return@readDevice MergeSummaryLookup.Empty
                val hit = AppPreferences.cachedLocalMergeSuggestionCount(recordingPreferences, fp.key)
                if (hit != null) {
                    MergeSummaryLookup.Hit(LocalMergeSummary(fp.manualGroupCount, hit))
                } else {
                    val input = db.readLocalMergeSummaryInput() ?: return@readDevice MergeSummaryLookup.Empty
                    MergeSummaryLookup.Miss(fp.key, input)
                }
            }
        }
        return when (lookup) {
            MergeSummaryLookup.Empty -> LocalMergeSummary()
            is MergeSummaryLookup.Hit -> lookup.summary
            is MergeSummaryLookup.Miss -> {
                val computed = withContext(Dispatchers.Default) {
                    computeLocalMergeSummary(lookup.input)
                }
                AppPreferences.saveCachedLocalMergeSuggestionCount(
                    recordingPreferences, lookup.fingerprint, computed.suggestionCount
                )
                computed
            }
        }
    }

    suspend fun mergeOverview(kind: LocalMergeKind): LocalMergeOverview = withContext(Dispatchers.IO) {
        store.readDevice { db, _ ->
            db?.readLocalMergeOverview(kind) ?: LocalMergeOverview(kind, emptyList(), emptyList(), emptyList(), emptyList())
        }
    }

    suspend fun searchMergeCandidates(
        kind: LocalMergeKind,
        query: String,
        excludeCanonicalKeyHex: String? = null,
        referenceName: String? = null,
    ): List<LocalMergeCandidateItem> = withContext(Dispatchers.IO) {
        store.readDevice { db, _ ->
            db?.searchLocalMergeCandidates(kind, query, excludeCanonicalKeyHex, referenceName).orEmpty()
        }
    }

    suspend fun entityVariants(kind: LocalMergeKind, canonicalKeyHex: String): LocalEntityVariantsDetail? =
        withContext(Dispatchers.IO) {
            store.readDevice { db, _ -> db?.readLocalEntityVariants(kind, canonicalKeyHex) }
        }

    suspend fun mergeEntities(
        kind: LocalMergeKind,
        members: List<LocalMergeMemberInput>,
        displayName: String,
        displayArtist: String? = null,
        displayAlbum: String? = null,
        customDisplay: Boolean = false,
        linkedArtistMerge: Pair<List<LocalMergeMemberInput>, String>? = null,
        linkedAlbumMerge: Triple<List<LocalMergeMemberInput>, String, String?>? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        store.mutateDeviceRules(footprintCalendar(), canonicalConfig) {
            upsertLocalMergeGroup(kind, members, displayName, displayArtist, displayAlbum, customDisplay)
            linkedArtistMerge?.let { (artistMembers, artistName) ->
                if (artistMembers.size >= 2 && artistName.isNotBlank()) {
                    upsertLocalMergeGroup(LocalMergeKind.ARTIST, artistMembers, artistName, null, null, false)
                }
            }
            linkedAlbumMerge?.let { (albumMembers, albumName, albumArtist) ->
                if (albumMembers.size >= 2 && albumName.isNotBlank()) {
                    upsertLocalMergeGroup(LocalMergeKind.ALBUM, albumMembers, albumName, albumArtist, null, false)
                }
            }
            true
        }
    }

    suspend fun renameEntity(
        kind: LocalMergeKind,
        groupId: Long?,
        members: List<LocalMergeMemberInput>,
        displayName: String,
        displayArtist: String? = null,
        displayAlbum: String? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        store.mutateDeviceRules(footprintCalendar(), canonicalConfig) {
            if (groupId != null) {
                renameLocalMergeGroup(groupId, displayName, displayArtist, displayAlbum)
            } else {
                upsertLocalMergeGroup(kind, members, displayName, displayArtist, displayAlbum, customDisplay = true)
                true
            }
        }
    }

    suspend fun removeRule(kind: LocalMergeKind, sourceKeyHex: String): Boolean = withContext(Dispatchers.IO) {
        store.mutateDeviceRules(footprintCalendar(), canonicalConfig) {
            removeLocalMergeRule(kind, sourceKeyHex)
        }
    }

    suspend fun dissolveGroup(groupId: Long): Boolean = withContext(Dispatchers.IO) {
        store.mutateDeviceRules(footprintCalendar(), canonicalConfig) {
            dissolveLocalMergeGroup(groupId)
        }
    }

    suspend fun splitAutoVariant(
        kind: LocalMergeKind,
        targetKeyHex: String,
        targetLabel: String,
        peers: List<Pair<String, String>>,
    ): Boolean = withContext(Dispatchers.IO) {
        store.mutateDeviceRules(footprintCalendar(), canonicalConfig) {
            var changed = false
            for ((peerKey, peerLabel) in peers) {
                if (addLocalMergeExclusion(kind, targetKeyHex, targetLabel, peerKey, peerLabel, LocalExclusionReason.SPLIT_AUTO)) {
                    changed = true
                }
            }
            changed
        }
    }

    suspend fun dismissSuggestion(suggestion: LocalMergeSuggestion): Boolean = withContext(Dispatchers.IO) {
        store.mutateDeviceRules(footprintCalendar(), canonicalConfig, rebuildAll = false) {
            val leftLabel = suggestion.left.displayArtist?.let { "${suggestion.left.displayName} · $it" } ?: suggestion.left.displayName
            val rightLabel = suggestion.right.displayArtist?.let { "${suggestion.right.displayName} · $it" } ?: suggestion.right.displayName
            addLocalMergeExclusion(
                suggestion.kind,
                suggestion.left.primaryRawKeyHex,
                leftLabel,
                suggestion.right.primaryRawKeyHex,
                rightLabel,
                LocalExclusionReason.DISMISSED_SUGGESTION,
            )
        }
    }

    suspend fun restoreExclusion(item: LocalMergeExclusionItem): Boolean = withContext(Dispatchers.IO) {
        store.mutateDeviceRules(
            footprintCalendar(),
            canonicalConfig,
            rebuildAll = item.reason == LocalExclusionReason.SPLIT_AUTO,
        ) {
            removeLocalMergeExclusion(item.kind, item.leftKeyHex, item.rightKeyHex)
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

private sealed interface MergeSummaryLookup {
    data object Empty : MergeSummaryLookup
    data class Hit(val summary: LocalMergeSummary) : MergeSummaryLookup
    data class Miss(val fingerprint: String, val input: LocalMergeSummaryInput) : MergeSummaryLookup
}
