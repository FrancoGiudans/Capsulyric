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

package com.example.islandlyrics.feature.lastfm

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.islandlyrics.R
import com.example.islandlyrics.integration.scrobble.ListeningChartDimension
import com.example.islandlyrics.integration.scrobble.ListeningRank
import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.integration.scrobble.LocalAutoMergedCluster
import com.example.islandlyrics.integration.scrobble.LocalAutoMergedVariant
import com.example.islandlyrics.integration.scrobble.LocalEntityVariantsDetail
import com.example.islandlyrics.integration.scrobble.LocalExclusionReason
import com.example.islandlyrics.integration.scrobble.LocalListeningCanonicalizer
import com.example.islandlyrics.integration.scrobble.LocalListeningHistoryRepository
import com.example.islandlyrics.integration.scrobble.LocalMergeCandidateItem
import com.example.islandlyrics.integration.scrobble.LocalMergeExclusionItem
import com.example.islandlyrics.integration.scrobble.LocalMergeGroupDetail
import com.example.islandlyrics.integration.scrobble.LocalMergeKind
import com.example.islandlyrics.integration.scrobble.LocalMergeMemberInput
import com.example.islandlyrics.integration.scrobble.LocalMergeOverview
import com.example.islandlyrics.integration.scrobble.LocalMergeSuggestion
import com.example.islandlyrics.integration.scrobble.LocalMergeSummary
import com.example.islandlyrics.integration.scrobble.LocalSuggestionConfidence
import com.example.islandlyrics.integration.scrobble.LocalSuggestionReason
import com.example.islandlyrics.integration.scrobble.hexToBytes
import com.example.islandlyrics.integration.scrobble.normalized
import com.example.islandlyrics.integration.scrobble.toHexLower
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal enum class LocalMergeTab(@StringRes val label: Int) {
    SUGGESTIONS(R.string.local_merge_tab_suggestions),
    MERGED(R.string.local_merge_tab_merged),
    IGNORED(R.string.local_merge_tab_ignored),
}

internal data class LocalMergePickerState(
    val kind: LocalMergeKind,
    val source: LocalMergeCandidateItem,
    val query: String = "",
    val candidates: List<LocalMergeCandidateItem> = emptyList(),
    val selectedKeys: Set<String> = emptySet(),
    val selectedItems: Map<String, LocalMergeCandidateItem> = emptyMap(),
    val loading: Boolean = true,
)

internal data class LocalMergeConfirmOption(
    val key: String,
    val displayName: String,
    val displayArtist: String?,
    val displayAlbum: String?,
    val playCount: Long,
    val members: List<LocalMergeMemberInput>,
)

internal data class LocalMergeConfirmState(
    val kind: LocalMergeKind,
    val options: List<LocalMergeConfirmOption>,
    val primaryOptionKey: String,
    val displayName: String,
    val displayArtist: String,
    val displayAlbum: String,
    val customEdited: Boolean = false,
    val linkArtistOption: Pair<String, String>? = null,
    val linkArtistChecked: Boolean = false,
    val linkAlbumOption: Pair<String, String>? = null,
    val linkAlbumChecked: Boolean = false,
)

internal data class LocalRenameState(
    val kind: LocalMergeKind,
    val groupId: Long?,
    val members: List<LocalMergeMemberInput>,
    val displayName: String,
    val displayArtist: String,
    val displayAlbum: String,
)

internal data class LocalVariantsDialogState(
    val detail: LocalEntityVariantsDetail,
    val recordContext: ListeningRecord? = null,
)

@Stable
internal class LocalListeningMergeState(
    private val repository: LocalListeningHistoryRepository,
    private val scope: CoroutineScope,
    private val onGlobalNotice: (Int) -> Unit,
    private val onRuleSaved: () -> Unit,
) {
    var kind by mutableStateOf(LocalMergeKind.SONG)
        private set
    var tab by mutableStateOf(LocalMergeTab.SUGGESTIONS)
        private set
    var summary by mutableStateOf(LocalMergeSummary())
        private set
    private var summaryRevision: Long = -1L

    var overview by mutableStateOf<LocalMergeOverview?>(null)
        private set
    var loadingOverview by mutableStateOf(false)
        private set
    var autoClustersExpanded by mutableStateOf(false)
    var busy by mutableStateOf(false)
        private set
    var notice by mutableStateOf<Int?>(null)
        private set

    var picker by mutableStateOf<LocalMergePickerState?>(null)
        private set
    var confirm by mutableStateOf<LocalMergeConfirmState?>(null)
        private set
    var rename by mutableStateOf<LocalRenameState?>(null)
        private set
    var variantsDialog by mutableStateOf<LocalVariantsDialogState?>(null)
        private set

    private var summaryJob: Job? = null
    private var overviewJob: Job? = null
    private var searchJob: Job? = null
    private var modalLoadJob: Job? = null

    val hasActiveDialog: Boolean
        get() = picker != null || confirm != null || rename != null || variantsDialog != null

    fun dismissDialogs() {
        searchJob?.cancel()
        modalLoadJob?.cancel()
        picker = null
        confirm = null
        rename = null
        variantsDialog = null
    }

    fun selectKind(next: LocalMergeKind) {
        if (kind == next && overview?.kind == next) return
        kind = next
        notice = null
        refreshOverview()
    }

    fun selectTab(next: LocalMergeTab) {
        tab = next
        notice = null
    }

    fun ensureSummary(revision: Long, force: Boolean = false) {
        if (!force && summaryRevision == revision) return
        summaryJob?.cancel()
        summaryJob = scope.launch {
            try {
                summary = repository.mergeSummary()
                summaryRevision = revision
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep previous badge summary on transient read failure.
            }
        }
    }

    fun openManager(initialKind: LocalMergeKind = kind) {
        kind = initialKind
        notice = null
        refreshOverview()
        ensureSummary(repository.revision.value, force = true)
    }

    fun refreshOverview() {
        val requested = kind
        overviewJob?.cancel()
        loadingOverview = true
        overviewJob = scope.launch {
            try {
                val loaded = repository.mergeOverview(requested)
                if (kind == requested) overview = loaded
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (kind == requested) notice = R.string.local_merge_action_failed
            } finally {
                if (kind == requested) loadingOverview = false
            }
        }
    }

    fun openPickerForTrack(track: ListeningTrack) {
        val canonicalKey = track.canonicalKey ?: return
        launchModalLoad {
            val source = loadSourceCandidate(LocalMergeKind.SONG, canonicalKey)
                ?: fallbackSongCandidate(track, canonicalKey)
            startPicker(LocalMergeKind.SONG, source)
        }
    }

    fun openPickerForRank(dimension: ListeningChartDimension, rank: ListeningRank) {
        val canonicalKey = rank.canonicalKey ?: return
        val targetKind = LocalMergeKind.fromDimension(dimension)
        launchModalLoad {
            val source = loadSourceCandidate(targetKind, canonicalKey) ?: return@launchModalLoad
            startPicker(targetKind, source)
        }
    }

    fun openPickerForGroup(group: LocalMergeGroupDetail) {
        val source = LocalMergeCandidateItem(
            kind = group.kind,
            canonicalKeyHex = LocalListeningCanonicalizer.groupCanonicalKey(group.kind, group.groupKeyHex.hexToBytes()).toHexLower(),
            groupId = group.id,
            displayName = group.displayName,
            displayArtist = group.displayArtist,
            displayAlbum = group.displayAlbum,
            playCount = group.totalPlays,
            medianDurationMs = null,
            members = group.rules.map { LocalMergeMemberInput(it.sourceKeyHex, it.rawName, it.rawArtist, it.rawAlbum, it.isPrimary) },
            variantCount = group.rules.size,
        )
        startPicker(group.kind, source)
    }

    private fun startPicker(kind: LocalMergeKind, source: LocalMergeCandidateItem) {
        modalLoadJob?.cancel()
        confirm = null
        rename = null
        variantsDialog = null
        picker = LocalMergePickerState(kind = kind, source = source, loading = true)
        loadPickerCandidates("")
    }

    fun updatePickerQuery(query: String) {
        val current = picker ?: return
        picker = current.copy(query = query, loading = true)
        loadPickerCandidates(query)
    }

    fun togglePickerSelection(canonicalKeyHex: String) {
        val current = picker ?: return
        val nextItems = if (canonicalKeyHex in current.selectedItems) {
            current.selectedItems - canonicalKeyHex
        } else {
            val chosen = current.candidates.firstOrNull { it.canonicalKeyHex == canonicalKeyHex } ?: return
            current.selectedItems + (canonicalKeyHex to chosen)
        }
        picker = current.copy(selectedKeys = nextItems.keys, selectedItems = nextItems)
    }

    private fun loadPickerCandidates(query: String) {
        val active = picker ?: return
        searchJob?.cancel()
        searchJob = scope.launch {
            try {
                val results = repository.searchMergeCandidates(
                    kind = active.kind,
                    query = query,
                    excludeCanonicalKeyHex = active.source.canonicalKeyHex,
                    referenceName = active.source.displayName,
                )
                picker?.takeIf { it.source.canonicalKeyHex == active.source.canonicalKeyHex && it.query == query }?.let {
                    picker = it.copy(candidates = results, loading = false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                picker = picker?.copy(loading = false)
            }
        }
    }

    fun proceedPickerToConfirm() {
        val active = picker ?: return
        val chosen = active.selectedItems.values.toList()
        if (chosen.isEmpty()) return
        val all = (listOf(active.source) + chosen).sortedByDescending { it.playCount }
        val options = all.map {
            LocalMergeConfirmOption(
                key = it.canonicalKeyHex,
                displayName = it.displayName,
                displayArtist = it.displayArtist,
                displayAlbum = it.displayAlbum,
                playCount = it.playCount,
                members = it.members,
            )
        }
        picker = null
        openConfirm(active.kind, options)
    }

    fun openConfirmForSuggestion(suggestion: LocalMergeSuggestion) {
        launchModalLoad {
            val left = loadSourceCandidate(suggestion.kind, suggestion.left.canonicalKeyHex) ?: return@launchModalLoad
            val right = loadSourceCandidate(suggestion.kind, suggestion.right.canonicalKeyHex) ?: return@launchModalLoad
            val ordered = listOf(left, right).sortedByDescending { it.playCount }
            val options = ordered.map {
                LocalMergeConfirmOption(it.canonicalKeyHex, it.displayName, it.displayArtist, it.displayAlbum, it.playCount, it.members)
            }
            openConfirm(suggestion.kind, options)
        }
    }

    private fun openConfirm(kind: LocalMergeKind, options: List<LocalMergeConfirmOption>) {
        if (options.size < 2) return
        modalLoadJob?.cancel()
        val primary = options.first()
        val (artistLink, albumLink) = computeCrossDimensionLinks(kind, primary, options)
        confirm = LocalMergeConfirmState(
            kind = kind,
            options = options,
            primaryOptionKey = primary.key,
            displayName = primary.displayName,
            displayArtist = primary.displayArtist.orEmpty(),
            displayAlbum = primary.displayAlbum.orEmpty(),
            customEdited = false,
            linkArtistOption = artistLink,
            linkArtistChecked = false,
            linkAlbumOption = albumLink,
            linkAlbumChecked = false,
        )
    }

    fun selectConfirmPrimary(optionKey: String) {
        val current = confirm ?: return
        val primary = current.options.firstOrNull { it.key == optionKey } ?: return
        val (artistLink, albumLink) = computeCrossDimensionLinks(current.kind, primary, current.options)
        confirm = current.copy(
            primaryOptionKey = optionKey,
            displayName = primary.displayName,
            displayArtist = primary.displayArtist.orEmpty(),
            displayAlbum = primary.displayAlbum.orEmpty(),
            customEdited = false,
            linkArtistOption = artistLink,
            linkArtistChecked = if (artistLink == null) false else current.linkArtistChecked,
            linkAlbumOption = albumLink,
            linkAlbumChecked = if (albumLink == null) false else current.linkAlbumChecked,
        )
    }

    fun updateConfirmText(name: String? = null, artist: String? = null, album: String? = null) {
        val current = confirm ?: return
        confirm = current.copy(
            displayName = name ?: current.displayName,
            displayArtist = artist ?: current.displayArtist,
            displayAlbum = album ?: current.displayAlbum,
            customEdited = true,
        )
    }

    fun toggleConfirmLinkArtist(checked: Boolean) {
        confirm = confirm?.copy(linkArtistChecked = checked)
    }

    fun toggleConfirmLinkAlbum(checked: Boolean) {
        confirm = confirm?.copy(linkAlbumChecked = checked)
    }

    fun submitConfirmMerge() {
        val state = confirm ?: return
        val trimmedName = state.displayName.trim()
        if (trimmedName.isEmpty()) return
        val primaryOpt = state.options.firstOrNull { it.key == state.primaryOptionKey } ?: state.options.first()
        val primaryFirstKey = primaryOpt.members.firstOrNull()?.sourceKeyHex
        val allMembers = state.options.flatMap { it.members }
            .distinctBy { it.sourceKeyHex }
            .map { it.copy(isPrimary = it.sourceKeyHex == primaryFirstKey) }
        val customDisplay = state.customEdited && (
            trimmedName != primaryOpt.displayName ||
                (state.kind != LocalMergeKind.ARTIST && state.displayArtist.trim() != primaryOpt.displayArtist.orEmpty()) ||
                (state.kind == LocalMergeKind.SONG && state.displayAlbum.trim() != primaryOpt.displayAlbum.orEmpty())
            )

        val linkedArtist = if (state.kind == LocalMergeKind.SONG && state.linkArtistChecked) {
            val targetArtist = primaryOpt.displayArtist?.trim()?.takeIf { it.isNotEmpty() }
            val distinctArtists = allMembers.mapNotNull { it.rawArtist?.trim()?.takeIf(String::isNotEmpty) }
                .distinctBy { it.normalized() }
            if (targetArtist != null && distinctArtists.size >= 2) {
                val artistMembers = distinctArtists.map { name ->
                    LocalMergeMemberInput(
                        sourceKeyHex = LocalListeningCanonicalizer.rawArtistKey(name).toHexLower(),
                        rawName = name,
                        isPrimary = name.normalized() == targetArtist.normalized(),
                    )
                }
                artistMembers to targetArtist
            } else null
        } else null

        val linkedAlbum = if (state.kind == LocalMergeKind.SONG && state.linkAlbumChecked) {
            val targetAlbum = primaryOpt.displayAlbum?.trim()?.takeIf { !LocalListeningCanonicalizer.isGenericAlbum(it) }
            val targetArtist = primaryOpt.displayArtist?.trim()?.takeIf { it.isNotEmpty() }
            val distinctAlbums = allMembers.mapNotNull { m ->
                val alb = m.rawAlbum?.trim()?.takeIf { !LocalListeningCanonicalizer.isGenericAlbum(it) } ?: return@mapNotNull null
                val art = m.rawArtist?.trim().orEmpty()
                alb to art
            }.distinctBy { (alb, art) -> "${alb.normalized()}\u0000${art.normalized()}" }
            if (targetAlbum != null && distinctAlbums.size >= 2) {
                val albumMembers = distinctAlbums.map { (alb, art) ->
                    LocalMergeMemberInput(
                        sourceKeyHex = LocalListeningCanonicalizer.rawAlbumKey(alb, art).toHexLower(),
                        rawName = alb,
                        rawArtist = art,
                        isPrimary = alb.normalized() == targetAlbum.normalized(),
                    )
                }
                Triple(albumMembers, targetAlbum, targetArtist)
            } else null
        } else null

        runMutation(onSuccess = onRuleSaved) {
            repository.mergeEntities(
                kind = state.kind,
                members = allMembers,
                displayName = trimmedName,
                displayArtist = state.displayArtist.trim().takeIf { it.isNotEmpty() && state.kind != LocalMergeKind.ARTIST },
                displayAlbum = state.displayAlbum.trim().takeIf { it.isNotEmpty() && state.kind == LocalMergeKind.SONG },
                customDisplay = customDisplay,
                linkedArtistMerge = linkedArtist,
                linkedAlbumMerge = linkedAlbum,
            )
            confirm = null
        }
    }

    fun openRenameForTrack(track: ListeningTrack) {
        val canonicalKey = track.canonicalKey ?: return
        launchModalLoad {
            val detail = repository.entityVariants(LocalMergeKind.SONG, canonicalKey)
            val members = detail?.variants?.map {
                LocalMergeMemberInput(it.rawKeyHex, it.rawName, it.rawArtist, it.rawAlbum)
            } ?: fallbackSongCandidate(track, canonicalKey).members
            rename = LocalRenameState(
                kind = LocalMergeKind.SONG,
                groupId = detail?.groupId ?: track.groupId,
                members = members,
                displayName = detail?.displayName ?: track.title,
                displayArtist = detail?.displayArtist ?: track.artist,
                displayAlbum = detail?.displayAlbum ?: track.album.orEmpty(),
            )
        }
    }

    fun openRenameForRank(dimension: ListeningChartDimension, rank: ListeningRank) {
        val canonicalKey = rank.canonicalKey ?: return
        val targetKind = LocalMergeKind.fromDimension(dimension)
        launchModalLoad {
            val detail = repository.entityVariants(targetKind, canonicalKey) ?: return@launchModalLoad
            rename = LocalRenameState(
                kind = targetKind,
                groupId = detail.groupId,
                members = detail.variants.map { LocalMergeMemberInput(it.rawKeyHex, it.rawName, it.rawArtist, it.rawAlbum) },
                displayName = detail.displayName,
                displayArtist = detail.displayArtist.orEmpty(),
                displayAlbum = detail.displayAlbum.orEmpty(),
            )
        }
    }

    fun openRenameForGroup(group: LocalMergeGroupDetail) {
        modalLoadJob?.cancel()
        rename = LocalRenameState(
            kind = group.kind,
            groupId = group.id,
            members = group.rules.map { LocalMergeMemberInput(it.sourceKeyHex, it.rawName, it.rawArtist, it.rawAlbum, it.isPrimary) },
            displayName = group.displayName,
            displayArtist = group.displayArtist.orEmpty(),
            displayAlbum = group.displayAlbum.orEmpty(),
        )
    }

    fun updateRenameText(name: String? = null, artist: String? = null, album: String? = null) {
        val current = rename ?: return
        rename = current.copy(
            displayName = name ?: current.displayName,
            displayArtist = artist ?: current.displayArtist,
            displayAlbum = album ?: current.displayAlbum,
        )
    }

    fun submitRename() {
        val state = rename ?: return
        val trimmedName = state.displayName.trim()
        if (trimmedName.isEmpty() || state.members.isEmpty()) return
        runMutation(R.string.local_merge_renamed) {
            repository.renameEntity(
                kind = state.kind,
                groupId = state.groupId,
                members = state.members,
                displayName = trimmedName,
                displayArtist = state.displayArtist.trim().takeIf { it.isNotEmpty() && state.kind != LocalMergeKind.ARTIST },
                displayAlbum = state.displayAlbum.trim().takeIf { it.isNotEmpty() && state.kind == LocalMergeKind.SONG },
            )
            rename = null
        }
    }

    fun openVariantsForRecord(record: ListeningRecord) {
        val canonicalKey = record.track.canonicalKey ?: return
        launchModalLoad {
            val detail = repository.entityVariants(LocalMergeKind.SONG, canonicalKey) ?: return@launchModalLoad
            variantsDialog = LocalVariantsDialogState(detail, record)
        }
    }

    fun openVariantsForRank(dimension: ListeningChartDimension, rank: ListeningRank) {
        val canonicalKey = rank.canonicalKey ?: return
        val targetKind = LocalMergeKind.fromDimension(dimension)
        launchModalLoad {
            val detail = repository.entityVariants(targetKind, canonicalKey) ?: return@launchModalLoad
            variantsDialog = LocalVariantsDialogState(detail)
        }
    }

    fun removeRule(kind: LocalMergeKind, sourceKeyHex: String) {
        runMutation(R.string.local_merge_split_done) {
            repository.removeRule(kind, sourceKeyHex)
            variantsDialog = null
        }
    }

    fun dissolveGroup(groupId: Long) {
        runMutation(R.string.local_merge_split_done) {
            repository.dissolveGroup(groupId)
            variantsDialog = null
        }
    }

    fun splitAutoClusterVariant(kind: LocalMergeKind, variant: LocalAutoMergedVariant, allVariants: List<LocalAutoMergedVariant>) {
        val peers = allVariants.filter { it.rawKeyHex != variant.rawKeyHex }
            .map { it.rawKeyHex to variantLabel(it) }
        if (peers.isEmpty()) return
        runMutation(R.string.local_merge_split_done) {
            repository.splitAutoVariant(kind, variant.rawKeyHex, variantLabel(variant), peers)
            variantsDialog = null
        }
    }

    fun splitWholeAutoCluster(cluster: LocalAutoMergedCluster) {
        if (cluster.variants.size < 2) return
        runMutation(R.string.local_merge_split_done) {
            for (i in 0 until cluster.variants.lastIndex) {
                val left = cluster.variants[i]
                val peers = cluster.variants.drop(i + 1).map { it.rawKeyHex to variantLabel(it) }
                repository.splitAutoVariant(cluster.kind, left.rawKeyHex, variantLabel(left), peers)
            }
        }
    }

    fun dismissSuggestion(suggestion: LocalMergeSuggestion) {
        runMutation(R.string.local_merge_ignored_done) {
            repository.dismissSuggestion(suggestion)
        }
    }

    fun restoreExclusion(item: LocalMergeExclusionItem) {
        runMutation(R.string.local_merge_restored_done) {
            repository.restoreExclusion(item)
        }
    }

    private fun launchModalLoad(block: suspend () -> Unit) {
        modalLoadJob?.cancel()
        modalLoadJob = scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notice = R.string.local_merge_action_failed
                onGlobalNotice(R.string.local_merge_action_failed)
            }
        }
    }

    private fun runMutation(
        @StringRes successNotice: Int? = null,
        onSuccess: () -> Unit = {},
        block: suspend () -> Unit,
    ) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
                notice = successNotice
                successNotice?.let(onGlobalNotice)
                onSuccess()
                summaryRevision = -1L
                ensureSummary(repository.revision.value, force = true)
                if (overview != null) refreshOverview()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                notice = R.string.local_merge_action_failed
                onGlobalNotice(R.string.local_merge_action_failed)
            } finally {
                busy = false
            }
        }
    }

    private suspend fun loadSourceCandidate(kind: LocalMergeKind, canonicalKeyHex: String): LocalMergeCandidateItem? {
        val detail = repository.entityVariants(kind, canonicalKeyHex) ?: return null
        return LocalMergeCandidateItem(
            kind = detail.kind,
            canonicalKeyHex = detail.canonicalKeyHex,
            groupId = detail.groupId,
            displayName = detail.displayName,
            displayArtist = detail.displayArtist,
            displayAlbum = detail.displayAlbum,
            playCount = detail.totalPlays,
            medianDurationMs = detail.variants.firstNotNullOfOrNull { it.medianDurationMs },
            members = detail.variants.map { LocalMergeMemberInput(it.rawKeyHex, it.rawName, it.rawArtist, it.rawAlbum) },
            variantCount = detail.variants.size,
        )
    }

    private fun fallbackSongCandidate(track: ListeningTrack, canonicalKey: String): LocalMergeCandidateItem {
        val rawTitle = track.effectiveRawTitle
        val rawArtist = track.effectiveRawArtist
        val rawAlbum = track.effectiveRawAlbum
        val rawKey = LocalListeningCanonicalizer.rawSongKey(rawTitle, rawArtist).toHexLower()
        return LocalMergeCandidateItem(
            kind = LocalMergeKind.SONG,
            canonicalKeyHex = canonicalKey,
            groupId = track.groupId,
            displayName = track.title,
            displayArtist = track.artist,
            displayAlbum = track.album,
            playCount = 1L,
            medianDurationMs = track.durationMs,
            members = listOf(LocalMergeMemberInput(rawKey, rawTitle, rawArtist, rawAlbum)),
            variantCount = track.variantCount,
        )
    }

    private fun computeCrossDimensionLinks(
        kind: LocalMergeKind,
        primary: LocalMergeConfirmOption,
        options: List<LocalMergeConfirmOption>,
    ): Pair<Pair<String, String>?, Pair<String, String>?> {
        if (kind != LocalMergeKind.SONG) return null to null
        val allMembers = options.flatMap { it.members }
        val targetArtist = primary.displayArtist?.trim()?.takeIf { it.isNotEmpty() }
        val otherArtists = allMembers.mapNotNull { it.rawArtist?.trim()?.takeIf(String::isNotEmpty) }
            .filter { targetArtist != null && it.normalized() != targetArtist.normalized() }
            .distinctBy { it.normalized() }
        val artistLink = if (targetArtist != null && otherArtists.isNotEmpty()) {
            otherArtists.joinToString(" / ") to targetArtist
        } else null

        val targetAlbum = primary.displayAlbum?.trim()?.takeIf { !LocalListeningCanonicalizer.isGenericAlbum(it) }
        val otherAlbums = allMembers.mapNotNull { it.rawAlbum?.trim()?.takeIf { a -> !LocalListeningCanonicalizer.isGenericAlbum(a) } }
            .filter { targetAlbum != null && it.normalized() != targetAlbum.normalized() }
            .distinctBy { it.normalized() }
        val albumLink = if (targetAlbum != null && otherAlbums.isNotEmpty()) {
            otherAlbums.joinToString(" / ") to targetAlbum
        } else null
        return artistLink to albumLink
    }

    private fun variantLabel(variant: LocalAutoMergedVariant): String =
        variant.rawArtist?.takeIf { it.isNotBlank() }?.let { "${variant.rawName} · $it" } ?: variant.rawName
}

internal fun resolveLocalPlayerLabel(context: android.content.Context, packageName: String): String =
    runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

internal fun formatLocalDuration(durationMs: Long?): String? {
    val ms = durationMs?.takeIf { it > 0L } ?: return null
    val totalSec = ms / 1_000L
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return "%d:%02d".format(minutes, seconds)
}

internal val LocalMergeKind.labelRes: Int
    @StringRes get() = when (this) {
        LocalMergeKind.SONG -> R.string.listening_sync_chart_songs
        LocalMergeKind.ARTIST -> R.string.listening_sync_chart_artists
        LocalMergeKind.ALBUM -> R.string.listening_sync_chart_albums
    }

internal val LocalSuggestionConfidence.labelRes: Int
    @StringRes get() = when (this) {
        LocalSuggestionConfidence.HIGH -> R.string.local_merge_confidence_high
        LocalSuggestionConfidence.MEDIUM -> R.string.local_merge_confidence_medium
        LocalSuggestionConfidence.REVIEW -> R.string.local_merge_confidence_review
    }

internal val LocalSuggestionReason.labelRes: Int
    @StringRes get() = when (this) {
        LocalSuggestionReason.SAME_ISRC -> R.string.local_merge_reason_isrc
        LocalSuggestionReason.SAME_PROVIDER_TRACK -> R.string.local_merge_reason_provider
        LocalSuggestionReason.SAME_CLEAN_TITLE -> R.string.local_merge_reason_title
        LocalSuggestionReason.BILINGUAL_TITLE -> R.string.local_merge_reason_bilingual
        LocalSuggestionReason.ROMAJI_EQUIVALENT -> R.string.local_merge_reason_romaji
        LocalSuggestionReason.REMASTER_VARIANT -> R.string.local_merge_reason_remaster
        LocalSuggestionReason.SIMILAR_DURATION -> R.string.local_merge_reason_duration
        LocalSuggestionReason.CROSS_SCRIPT_SAME_ARTIST -> R.string.local_merge_reason_cross_script
        LocalSuggestionReason.BILINGUAL_ALIAS -> R.string.local_merge_reason_alias
        LocalSuggestionReason.ISRC_CO_OCCURRENCE -> R.string.local_merge_reason_isrc_co
        LocalSuggestionReason.SAME_TRACK_CO_OCCURRENCE -> R.string.local_merge_reason_track_co
        LocalSuggestionReason.ALBUM_EDITION_VARIANT -> R.string.local_merge_reason_edition
    }

internal val LocalExclusionReason.labelRes: Int
    @StringRes get() = when (this) {
        LocalExclusionReason.DISMISSED_SUGGESTION -> R.string.local_merge_exclusion_dismissed
        LocalExclusionReason.SPLIT_AUTO -> R.string.local_merge_exclusion_split_auto
    }
