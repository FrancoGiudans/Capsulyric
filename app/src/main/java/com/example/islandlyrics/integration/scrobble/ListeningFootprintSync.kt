package com.example.islandlyrics.integration.scrobble

import android.database.sqlite.SQLiteDatabase
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzExport
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzExportStatus
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListeningHistoryConsent
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class FootprintCommand { OPEN, REFRESH, START, REBUILD }
internal enum class FootprintPhase { READING, EXPORTING, DOWNLOADING, IMPORTING }
internal enum class FootprintIssue { ERROR, RATE_LIMITED, VERIFY, EXPORT_FAILED }

internal data class FootprintFailure(val issue: FootprintIssue, val retryAt: Long? = null)

internal data class FootprintRegionState(
    val cache: StoredArtistMap? = null,
    val loading: Boolean = false,
    val failure: FootprintFailure? = null,
)

internal data class ListeningFootprint(
    val account: ListenBrainzSecureStore.Account? = null,
    val history: StoredFootprint? = null,
    val phase: FootprintPhase? = null,
    val pending: FootprintExportRequest? = null,
    val failure: FootprintFailure? = null,
    val regions: Map<FootprintRange, FootprintRegionState> = emptyMap(),
    val needsHistoryConfirmation: Boolean = false,
    val historyScope: ListeningHistoryScope? = account?.userName?.let { ListeningHistoryScope.ListenBrainz(it) },
) {
    val hasCache get() = history != null || pending != null || phase != null || regions.values.any { it.cache != null }
}

internal fun footprintCalendar(now: Long = epochNow()): FootprintCalendar {
    val zone = ZoneId.systemDefault()
    return FootprintCalendar(Instant.ofEpochSecond(now).atZone(zone).toLocalDate(), zone)
}

internal enum class ConfirmedListenWrite { RETRY, HISTORY, RECENT }

internal class ListeningFootprintSync(
    private val store: ListeningFootprintStore,
    private val api: ListenBrainzApiClient,
    private val accounts: ListenBrainzSecureStore,
) {
    private val lock = Mutex()
    @Volatile private var historyJob: Job? = null
    private var regionJob: Job? = null
    private var invalidating = false
    private val mutableState = MutableStateFlow(ListeningFootprint())
    val state = mutableState.asStateFlow()

    suspend fun chooseHistory(account: ListenBrainzSecureStore.Account, allow: Boolean, onlyIfOffered: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val saved = isCurrent(account) && accounts.setHistoryConsent(account,
                    if (allow) ListeningHistoryConsent.ALLOWED else ListeningHistoryConsent.DEFERRED, onlyIfOffered)
                val current = mutableState.value
                if (saved && current.account == account) {
                    mutableState.value = current.copy(needsHistoryConfirmation = false)
                }
                saved
            }
        }

    suspend fun <T> readLocal(account: ListenBrainzSecureStore.Account, read: SQLiteDatabase.(Long) -> T): T? =
        lock.withLock {
            if (!isCurrent(account)) null else store.readLocal(requireNotNull(account.userName), read)
        }

    suspend fun mergeConfirmed(account: ListenBrainzSecureStore.Account, listens: List<FootprintListen>): ConfirmedListenWrite =
        lock.withLock {
            if (!isCurrent(account) || historyJob?.isActive == true) return@withLock ConfirmedListenWrite.RETRY
            if (accounts.historyConsent(account) != ListeningHistoryConsent.ALLOWED) return@withLock ConfirmedListenWrite.RECENT
            val history = store.appendConfirmed(requireNotNull(account.userName), listens, footprintCalendar())
                ?: return@withLock ConfirmedListenWrite.RECENT
            mutableState.value = stateFor(account).copy(history = history)
            ConfirmedListenWrite.HISTORY
        }

    suspend fun readMirrorForTransfer(
        account: ListenBrainzSecureStore.Account,
        online: Boolean,
        requireFreshOnline: Boolean,
        onPhase: (FootprintPhase) -> Unit = {},
        consume: (HistoryTransferPlay) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val job = coroutineContext.job
        val user = requireNotNull(account.userName)
        val accountKey = listeningAccountKey(user)
        fun allowed() = !invalidating && accounts.getAccount() == account &&
            accounts.historyConsent(account) == ListeningHistoryConsent.ALLOWED && job.isActive
        if (accounts.getAccount() != account) throw HistoryTransferFailure(HistoryTransferIssue.ACCOUNT)
        if (accounts.historyConsent(account) != ListeningHistoryConsent.ALLOWED) {
            throw HistoryTransferFailure(HistoryTransferIssue.CONSENT)
        }

        while (true) {
            val running = lock.withLock {
                if (!allowed()) throw HistoryTransferFailure(
                    if (accounts.getAccount() != account) HistoryTransferIssue.ACCOUNT else HistoryTransferIssue.CONSENT,
                )
                historyJob?.takeIf { it.isActive }.also { if (it == null) historyJob = job }
            } ?: break
            mutableState.value.phase?.let(onPhase)
            running.join()
        }

        try {
            val (initial, pending) = lock.withLock {
                if (!allowed()) throw HistoryTransferFailure(
                    if (accounts.getAccount() != account) HistoryTransferIssue.ACCOUNT else HistoryTransferIssue.CONSENT,
                )
                store.removeArchives(user)
                val history = store.history(user, footprintCalendar(), job::ensureActive)
                val export = store.pending(user)?.takeIf { it.from == null || history?.revision != null }
                val current = stateFor(account).copy(history = history, pending = export, needsHistoryConfirmation = false)
                mutableState.value = current
                history to export
            }
            val complete = initial?.takeIf { it.revision != null && pending == null }
            if (complete == null) {
                if (!online) throw HistoryTransferFailure(HistoryTransferIssue.OFFLINE)
                val task = HistoryTask(account, job, onPhase)
                if (pending != null) task.importExport(pending.copy(paused = false))
                else task.loadHistory(initial)
            } else if (online) {
                if (requireFreshOnline || epochNow() - complete.syncedAt >= 30L) {
                    try {
                        HistoryTask(account, job, onPhase).incremental(complete)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        if (requireFreshOnline) throw failure
                    }
                }
            } else if (requireFreshOnline) {
                throw HistoryTransferFailure(HistoryTransferIssue.OFFLINE)
            }

            val loaded = lock.withLock {
                if (!allowed()) throw HistoryTransferFailure(
                    if (accounts.getAccount() != account) HistoryTransferIssue.ACCOUNT else HistoryTransferIssue.CONSENT,
                )
                store.readLocal(user) {
                    visitMirrorPlays(accountKey, job::ensureActive, consume)
                    true
                }
            }
            if (loaded != true) throw HistoryTransferFailure(HistoryTransferIssue.OFFLINE)
        } finally {
            withContext(NonCancellable) {
                lock.withLock {
                    if (historyJob === job) {
                        historyJob = null
                        mutableState.value = mutableState.value.copy(phase = null)
                    }
                }
            }
        }
    }

    suspend fun load(
        account: ListenBrainzSecureStore.Account,
        online: Boolean,
        command: FootprintCommand,
    ) = withContext(Dispatchers.IO) {
        val job = coroutineContext.job
        val task = HistoryTask(account, job)
        try {
            val (initial, consent) = lock.withLock {
                if (!isCurrent(account) || historyJob?.isActive == true) return@withContext
                historyJob = job
                val consent = accounts.historyConsent(account)
                store.removeArchives(task.user)
                val history = store.history(task.user, footprintCalendar(), job::ensureActive)
                val pending = store.pending(task.user)?.takeIf { it.from == null || history?.revision != null }
                val current = stateFor(account).copy(
                    history = history,
                    pending = pending,
                    needsHistoryConfirmation = consent == ListeningHistoryConsent.RECONFIRMATION_REQUIRED,
                )
                mutableState.value = current
                current to consent
            }
            if (!online || consent != ListeningHistoryConsent.ALLOWED) return@withContext
            val now = epochNow()
            val complete = initial.history?.takeIf { it.revision != null }
            val due = complete?.let { now - it.syncedAt !in 0 until HISTORY_TTL } ?: true
            if (initial.pending?.paused == true && (command == FootprintCommand.OPEN || command == FootprintCommand.REFRESH)) {
                return@withContext
            }
            if (command == FootprintCommand.OPEN && initial.pending == null && !due) return@withContext
            val resume = initial.pending?.takeIf { command != FootprintCommand.REBUILD || it.from == null }
            when {
                resume != null -> task.importExport(resume.copy(paused = false))
                complete == null || command == FootprintCommand.REBUILD -> task.loadHistory(initial.history)
                else -> task.incremental(complete)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            lock.withLock {
                if (historyJob === job && isCurrent(account)) {
                    mutableState.value = stateFor(account).copy(failure = failure.toFootprintFailure())
                }
            }
        } finally {
            withContext(NonCancellable) {
                lock.withLock {
                    if (historyJob === job) {
                        historyJob = null
                        mutableState.value = mutableState.value.copy(phase = null)
                    }
                }
            }
        }
    }

    suspend fun cancel(account: ListenBrainzSecureStore.Account) = withContext(Dispatchers.IO) {
        val job = historyJob?.takeIf { mutableState.value.account == account } ?: return@withContext
        job.cancel()
        job.join()
        lock.withLock {
            if (isCurrent(account) && historyJob == null && mutableState.value.account == account) {
                val pending = store.pending(requireNotNull(account.userName))?.copy(paused = true)
                pending?.let { store.savePending(account.userName, it) }
                if (pending == null && mutableState.value.history?.revision == null) {
                    accounts.setHistoryConsent(account, ListeningHistoryConsent.DEFERRED)
                }
                mutableState.value = mutableState.value.copy(pending = pending, failure = null, phase = null)
            }
        }
    }

    suspend fun updateCalendar(account: ListenBrainzSecureStore.Account, calendar: FootprintCalendar) =
        withContext(Dispatchers.IO) {
            val job = coroutineContext.job
            lock.withLock {
                val current = mutableState.value
                if (isCurrent(account) && current.account == account && current.history != null &&
                    current.history.stats.calendar != calendar
                ) {
                    try {
                        val next = store.history(requireNotNull(account.userName), calendar, job::ensureActive)
                        job.ensureActive()
                        mutableState.value = current.copy(history = next)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        mutableState.value = current.copy(failure = failure.toFootprintFailure())
                    }
                }
            }
        }

    suspend fun loadRegion(
        account: ListenBrainzSecureStore.Account,
        range: FootprintRange,
        online: Boolean,
        force: Boolean,
    ) = withContext(Dispatchers.IO) {
        val user = requireNotNull(account.userName)
        val job = coroutineContext.job
        try {
            val cache = lock.withLock {
                if (!isCurrent(account) || mutableState.value.account != account ||
                    (mutableState.value.history?.stats?.total ?: 0) == 0L
                ) return@withContext
                regionJob?.cancel()
                regionJob = job
                store.artistMap(user, range).also {
                    updateRegion(range, FootprintRegionState(it))
                }
            }
            if (!online || !force && cache != null && epochNow() - cache.checkedAt in 0 until MAP_TTL) {
                return@withContext
            }
            lock.withLock {
                if (regionJob !== job || !isCurrent(account)) return@withContext
                updateRegion(range, FootprintRegionState(cache, loading = true))
            }
            val map = api.artistMap(account.token, user, range)
            lock.withLock {
                job.ensureActive()
                if (regionJob !== job || !isCurrent(account)) return@withContext
                val entry = StoredArtistMap(map ?: cache?.value, epochNow(), notReady = map == null)
                store.saveArtistMap(user, range, entry)
                updateRegion(range, FootprintRegionState(entry))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            lock.withLock {
                if (regionJob === job && isCurrent(account)) {
                    val current = mutableState.value.regions[range] ?: FootprintRegionState()
                    updateRegion(range, current.copy(loading = false, failure = failure.toFootprintFailure()))
                }
            }
        } finally {
            withContext(NonCancellable) {
                lock.withLock {
                    if (regionJob === job) {
                        regionJob = null
                        mutableState.value.regions[range]?.let { updateRegion(range, it.copy(loading = false)) }
                    }
                }
            }
        }
    }

    // The read repository serializes credential replacement and footprint maintenance.
    suspend fun invalidate(account: ListenBrainzSecureStore.Account?, change: (() -> Unit) -> Unit) {
        historyJob?.cancel()
        val jobs = lock.withLock {
            invalidating = true
            listOfNotNull(historyJob, regionJob).onEach { it.cancel() }
        }
        try {
            jobs.joinAll()
            lock.withLock {
                change { account?.userName?.let(store::delete) }
                mutableState.value = ListeningFootprint()
            }
        } finally {
            lock.withLock { invalidating = false }
        }
    }

    private fun isCurrent(account: ListenBrainzSecureStore.Account) = !invalidating && accounts.getAccount() == account

    private fun stateFor(account: ListenBrainzSecureStore.Account): ListeningFootprint =
        mutableState.value.takeIf { it.account == account } ?: ListeningFootprint(account)

    private fun updateRegion(range: FootprintRange, entry: FootprintRegionState) {
        val current = mutableState.value
        mutableState.value = current.copy(regions = current.regions + (range to entry))
    }

    private inner class HistoryTask(
        val account: ListenBrainzSecureStore.Account,
        val job: Job,
        val onPhase: (FootprintPhase) -> Unit = {},
    ) {
        val user = requireNotNull(account.userName)

        private suspend fun <T> active(block: () -> T): T = lock.withLock {
            checkActive()
            block()
        }

        private fun checkActive() {
            job.ensureActive()
            if (historyJob !== job || !isCurrent(account)) throw CancellationException()
        }

        private suspend fun phase(phase: FootprintPhase) = active {
            mutableState.value = mutableState.value.copy(phase = phase, failure = null)
            onPhase(phase)
        }

        suspend fun loadHistory(previous: StoredFootprint?) {
            phase(FootprintPhase.READING)
            val bound = epochNow()
            val count = api.listenCount(account.token, user).getOrThrow()
            if (count < FOOTPRINT_PAGE_LIMIT) {
                val page = api.footprintListens(account.token, user)
                if (!footprintNeedsExport(page.size, count)) {
                    commit(null, bound) { page.forEach(it) }
                    return
                }
            }
            val since = maxOf(bound - MAX_REUSED_ARCHIVE_AGE, previous?.syncedAt ?: 0L)
            importExport(FootprintExportRequest(null, null, since))
        }

        suspend fun incremental(previous: StoredFootprint) {
            phase(FootprintPhase.READING)
            val end = epochNow()
            if (end < previous.coveredThrough) return
            val from = (previous.coveredThrough - FOOTPRINT_OVERLAP_SECONDS).coerceAtLeast(1L)
            if (end - from <= MAX_INCREMENTAL_AGE) {
                val page = api.footprintListens(account.token, user, after = from - 1)
                if (!footprintNeedsExport(page.size)) {
                    commit(from, end) { page.forEach(it) }
                    return
                }
            }
            // A full page contains the newest entries only. Keep the old checkpoint until the full interval is imported.
            importExport(FootprintExportRequest(from, end, end - MAX_REUSED_ARCHIVE_AGE))
        }

        suspend fun importExport(request: FootprintExportRequest) {
            phase(FootprintPhase.EXPORTING)
            var pending = request
            save(pending)
            val export = awaitExport(pending)
            pending = export.first
            val ready = export.second
            phase(FootprintPhase.DOWNLOADING)
            val file = active { store.newArchive(user) }
            val history = try {
                try {
                    api.downloadExport(account.token, ready.id, file)
                } catch (failure: ListenBrainzApiClient.HttpFailure) {
                    if (failure.status == 404) {
                        val status = api.exportStatus(account.token, ready.id)
                        val missing = status == null || !status.usable(pending, epochNow())
                        save(pending.copy(id = if (missing) null else ready.id, checkAfter = epochNow() + 30))
                    }
                    throw failure
                }
                phase(FootprintPhase.IMPORTING)
                val covered = pending.to ?: minOf(ready.createdAt, epochNow())
                commit(pending.from, covered) { readFootprintArchive(file, user, it) }
            } finally {
                file.delete()
            }
            // A full export is generated from live data. Reconcile the time since its creation with overlap.
            if (pending.from == null) incremental(history)
        }

        private suspend fun awaitExport(
            request: FootprintExportRequest,
            allowed: () -> Boolean = { isCurrent(account) && accounts.historyConsent(account) == ListeningHistoryConsent.ALLOWED && job.isActive },
            persist: suspend (FootprintExportRequest) -> Unit = ::save,
        ): Pair<FootprintExportRequest, ListenBrainzExport> {
            var pending = request
            fun ListenBrainzExport.matches(now: Long): Boolean = usable(pending, now)
            while (true) {
                delay((pending.checkAfter - epochNow()).coerceIn(0, 130) * 1_000)
                checkActive()
                if (!allowed()) throw HistoryTransferFailure(HistoryTransferIssue.CONSENT)
                val saved = pending.id?.let { api.exportStatus(account.token, it, allowed) }
                if (saved?.status == ListenBrainzExportStatus.FAILED) {
                    persist(pending.copy(id = null, paused = true))
                    throw ExportFailed()
                }
                val export = if (saved != null && saved.matches(epochNow())) saved else {
                    val available = api.exports(account.token, allowed)
                    val reusable = available.firstOrNull { it.matches(epochNow()) }
                    if (reusable == null && available.any(ListenBrainzExport::pending)) {
                        pending = postpone(pending, null).also { persist(it) }
                        continue
                    }
                    reusable ?: run {
                        // Save a backoff before POST. If the connection drops, the next attempt lists first.
                        pending = pending.copy(id = null, checkAfter = epochNow() + pending.pollSeconds)
                        persist(pending)
                        api.createExport(account.token, pending.from, pending.to, allowed)
                    }
                }
                when (export.status) {
                    ListenBrainzExportStatus.COMPLETED -> {
                        require(export.matches(epochNow()))
                        pending = pending.copy(id = export.id, checkAfter = 0)
                        persist(pending)
                        return pending to export
                    }
                    ListenBrainzExportStatus.FAILED -> {
                        persist(pending.copy(id = null, paused = true))
                        throw ExportFailed()
                    }
                    else -> pending = postpone(pending, export.id).also { persist(it) }
                }
            }
        }

        private fun postpone(request: FootprintExportRequest, id: Long?): FootprintExportRequest {
            val interval = request.pollSeconds
            return request.copy(id = id, checkAfter = epochNow() + interval + Random.nextLong(0, 7),
                pollSeconds = (interval * 2).coerceAtMost(120))
        }

        private suspend fun save(request: FootprintExportRequest) = active {
            store.savePending(user, request)
            mutableState.value = mutableState.value.copy(pending = request)
        }

        private suspend fun commit(
            from: Long?,
            coveredThrough: Long,
            read: ((FootprintListen) -> Unit) -> Unit,
        ): StoredFootprint = active {
            val now = epochNow()
            store.replace(user, from, coveredThrough, now, footprintCalendar(now), job::ensureActive, read).also {
                mutableState.value = mutableState.value.copy(history = it, pending = null, failure = null)
            }
        }
    }
}

internal fun ListenBrainzExport.usable(request: FootprintExportRequest, now: Long): Boolean {
    if (from != request.from || to != request.to) return false
    return pending || status == ListenBrainzExportStatus.COMPLETED &&
        (availableUntil ?: 0L) > now && (createdAt >= request.freshSince || id == request.id)
}

private class ExportFailed : IOException()

private fun Exception.toFootprintFailure(): FootprintFailure = when {
    this is ListenBrainzApiClient.RateLimited ->
        FootprintFailure(FootprintIssue.RATE_LIMITED, epochNow() + retryAfterSeconds)
    this is ListenBrainzApiClient.HttpFailure && status == 401 -> FootprintFailure(FootprintIssue.VERIFY)
    this is ExportFailed -> FootprintFailure(FootprintIssue.EXPORT_FAILED)
    else -> FootprintFailure(FootprintIssue.ERROR)
}

private fun epochNow(): Long = Instant.now().epochSecond
private const val HISTORY_TTL = 15 * 60L
private const val MAP_TTL = 60 * 60L
private const val MAX_INCREMENTAL_AGE = 14 * 86_400L
private const val MAX_REUSED_ARCHIVE_AGE = 86_400L
