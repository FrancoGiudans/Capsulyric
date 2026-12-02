package com.example.islandlyrics.lyrics.online

import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.runtime.metadata.isSameTrackForOnlineFetch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Used on Main. Only a completed lookup's disk write and publication share the mutex. */
internal class OnlineLyricCommitCoordinator {
    data class Ticket(val track: Long, val revision: Long)
    enum class Outcome { PUBLISHED, ALREADY_APPLIED, OBSOLETE }
    enum class MainSelectionUpdate { KEEP, MANUAL, AUTOMATIC }

    private val commits = Mutex()
    private var metadata: LyricRepository.MediaInfo? = null
    private var track = 0L
    private var revision = 0L
    private var hasPageResult = false
    private var manual = false
    var page = 0L
        private set

    fun observeTrack(next: LyricRepository.MediaInfo?) {
        val previous = metadata
        if (previous != null && isSameTrackForOnlineFetch(previous, next)) {
            if (next != null && next.mediaId.isNotBlank()) metadata = next
            return
        }
        if (next == null && previous == null) return
        metadata = next
        track++
        page++
        revision = 0
        hasPageResult = false
        manual = false
    }

    fun ticket() = Ticket(track, revision)
    fun samePlayback(ticket: Ticket) = ticket.track == track
    fun beginPageRequest(): Long = ++page

    suspend fun <T> withCommit(block: suspend () -> T): T = commits.withLock { block() }

    fun pageApplied(update: MainSelectionUpdate) {
        revision++
        hasPageResult = true
        when (update) {
            MainSelectionUpdate.KEEP -> Unit
            MainSelectionUpdate.MANUAL -> manual = true
            MainSelectionUpdate.AUTOMATIC -> manual = false
        }
    }

    fun instrumentalChanged(marked: Boolean) {
        revision++
        hasPageResult = marked
        manual = marked
    }

    private fun superseded(ticket: Ticket, reapply: Boolean): Outcome? = when {
        !samePlayback(ticket) -> Outcome.OBSOLETE
        ticket.revision != revision || (manual && !reapply) ->
            if (hasPageResult) Outcome.ALREADY_APPLIED else Outcome.OBSOLETE
        else -> null
    }

    suspend fun background(
        ticket: Ticket,
        reapply: Boolean = false,
        valid: suspend () -> Boolean = { true },
        save: suspend () -> Unit = {},
        publish: () -> Unit
    ): Outcome = withCommit {
        superseded(ticket, reapply)?.let { return@withCommit it }
        if (!valid()) return@withCommit Outcome.OBSOLETE
        superseded(ticket, reapply)?.let { return@withCommit it }
        save()
        superseded(ticket, reapply)?.let { return@withCommit it }
        publish()
        Outcome.PUBLISHED
    }

    companion object {
        // The service and all rematch activities observe one playback lifetime, including A → B → A.
        val playback by lazy {
            OnlineLyricCommitCoordinator().also { coordinator ->
                LyricRepository.getInstance().liveMetadata.observeForever { info ->
                    val before = coordinator.ticket()
                    coordinator.observeTrack(info)
                    if (!coordinator.samePlayback(before)) OnlineLyricFetchSnapshotStore.clear()
                }
            }
        }
    }
}
