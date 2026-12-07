package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListeningHistoryConsent
import com.example.islandlyrics.integration.listenbrainz.toFootprintListen
import java.io.IOException
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class ListeningTrack(
    val title: String,
    val artist: String,
    val album: String? = null,
    val recordingMbid: String? = null,
    val coverUrl: String? = null,
    val artistCredits: List<ListeningArtist> = emptyList(),
    val releaseGroupMbid: String? = null,
    val releaseMbid: String? = null,
    val coverReleaseMbid: String? = null,
    val coverId: Long? = null,
    val rawTitle: String? = null,
    val rawArtist: String? = null,
    val rawAlbum: String? = null,
    val canonicalKey: String? = null,
    val groupId: Long? = null,
    val variantCount: Int = 1,
    val durationMs: Long? = null,
    val playerPackage: String? = null,
    val primaryCoverTitle: String? = null,
    val primaryCoverArtist: String? = null,
    val primaryCoverAlbum: String? = null,
) {
    val identity: String
        get() = canonicalKey ?: recordingIdentity(title, artist, recordingMbid)

    val effectiveRawTitle: String get() = rawTitle ?: title
    val effectiveRawArtist: String get() = rawArtist ?: artist
    val effectiveRawAlbum: String? get() = if (rawTitle != null || rawArtist != null || rawAlbum != null) rawAlbum else album
}

internal data class ListeningArtist(val name: String, val mbid: String? = null)

internal data class ListeningRecord(
    val track: ListeningTrack,
    val listenedAt: Long,
    val recordingMsid: String? = null,
    val localKey: String? = null,
) {
    val key: Pair<Long, String>
        get() = listenedAt to (localKey ?: recordingMsid ?: track.identity + '\u0000' + track.album.orEmpty())
}

internal data class ListeningPage(
    val records: List<ListeningRecord>,
    val rawCount: Int,
    val newestAt: Long?,
    val oldestAt: Long?,
    val skippedCount: Int = 0,
    val skippedTimestamps: Set<Long> = emptySet(),
)

internal data class ListeningRank(
    val name: String,
    val count: Long,
    val artist: String? = null,
    val recordingMbid: String? = null,
    val canonicalKey: String? = null,
    val groupId: Long? = null,
    val variantCount: Int = 1,
) {
    val recordingKey: String? get() = canonicalKey ?: artist?.let { recordingIdentity(name, it, recordingMbid) }
}
internal data class ListeningTotals(val today: Long, val week: Long, val localDate: String, val localZone: String? = null)
internal data class ListeningSnapshotValue<T>(val value: T, val updatedAt: Long, val stale: Boolean = false)

internal enum class ListeningChartRange(val days: Int) {
    WEEK(7), MONTH(30), ALL_TIME(0),
}

internal enum class ListeningChartDimension { ARTIST, ALBUM, SONG }

internal data class ListeningChartKey(
    val range: ListeningChartRange,
    val dimension: ListeningChartDimension = ListeningChartDimension.SONG,
    val limit: Int = 20,
)

internal data class ListeningSnapshot(
    val recent: ListeningSnapshotValue<List<ListeningRecord>>? = null,
    val totals: ListeningSnapshotValue<ListeningTotals>? = null,
    val allTime: ListeningSnapshotValue<Long>? = null,
    val charts: Map<ListeningChartKey, ListeningSnapshotValue<List<ListeningRank>>> = emptyMap(),
) {
    fun chart(query: ListeningChartKey, coveredOnly: Boolean = false): ListeningSnapshotValue<List<ListeningRank>>? {
        val matches = charts.entries.filter { it.key.range == query.range && it.key.dimension == query.dimension }
        val covered = matches.filter { it.key.limit >= query.limit }
            .maxWithOrNull(compareBy({ it.value.updatedAt }, { it.key.limit }))
        return covered?.value ?: if (coveredOnly) null else matches.maxByOrNull { it.key.limit }?.value
    }

    fun allTimeSongCounts(): Map<String, Long> = chart(
        ListeningChartKey(ListeningChartRange.ALL_TIME, limit = LISTENING_CHART_MAX),
    )?.value.orEmpty().mapNotNull { rank -> rank.recordingKey?.let { it to rank.count } }.toMap()
}

internal data class ListeningRecordGroup(val records: List<ListeningRecord>)

internal fun groupListeningRecords(records: List<ListeningRecord>): List<ListeningRecordGroup> {
    val groups = mutableListOf<MutableList<ListeningRecord>>()
    for (record in records) {
        val previous = groups.lastOrNull()
        if (previous != null && previous.first().track.identity == record.track.identity) {
            previous.add(record)
        } else {
            groups.add(mutableListOf(record))
        }
    }
    return groups.map(::ListeningRecordGroup)
}

internal enum class ListeningReadIssue { ERROR, RATE_LIMITED, NOT_READY }

internal data class ListeningOlderHistory(
    val records: List<ListeningRecord> = emptyList(),
    val nextBefore: Long? = null,
    val exhausted: Boolean = false,
    val loading: Boolean = false,
    val issue: ListeningReadIssue? = null,
)

internal data class ListeningDashboard(
    val account: ListenBrainzSecureStore.Account? = null,
    val snapshot: ListeningSnapshot = ListeningSnapshot(),
    val playingNow: ListeningSnapshotValue<ListeningTrack?>? = null,
    val refreshing: Boolean = false,
    val issue: ListeningReadIssue? = null,
    val recentExhausted: Boolean = false,
    val older: ListeningOlderHistory = ListeningOlderHistory(),
    val incompleteMonth: ListeningWindowRanks? = null,
    val localRevision: Long? = null,
    val localPage: LocalHistoryPage? = null,
    val localPlayingCount: Long? = null,
    val historyScope: ListeningHistoryScope? = account?.userName?.let { ListeningHistoryScope.ListenBrainz(it) },
) {
    val history: List<ListeningRecord>
        get() = snapshot.recent?.value.orEmpty() + older.records

    val historyExhausted: Boolean
        get() = recentExhausted || older.exhausted || snapshot.recent?.value?.isEmpty() == true

    fun songCount(track: ListeningTrack, onlineCounts: Map<String, Long>, playingNow: Boolean = false): Long? =
        if (localRevision == null) onlineCounts[track.identity]
        else if (playingNow) localPlayingCount else localPage?.songCounts?.get(track.identity)
}

internal fun SQLiteDatabase.readStoredListeningDashboard(
    previous: ListeningDashboard,
    revision: Long,
    calendar: FootprintCalendar,
    now: Long,
    overview: Boolean,
    chart: ListeningChartKey?,
    request: LocalHistoryRequest,
): ListeningDashboard {
    val previousTotals = previous.snapshot.totals?.value
    val current = previous.localRevision == revision && previousTotals != null &&
        previousTotals.localZone == calendar.zone.id &&
        previousTotals.localDate == calendar.today.toString()
    val cached = if (current) previous.snapshot else ListeningSnapshot(
        totals = ListeningSnapshotValue(listeningLocalTotals(calendar), now),
        allTime = ListeningSnapshotValue(listeningTotalCount(), now),
    )
    val previousPage = previous.localPage
    val page = if (!overview || previousPage?.revision == revision && previousPage.request == request) previousPage
        else listeningPage(revision, request, previousPage, previousPage?.revision != revision)
    val ranks = chart?.takeUnless { cached.chart(it, coveredOnly = true) != null }
        ?.let { mapOf(it to ListeningSnapshotValue(listeningChart(it, calendar), now)) }.orEmpty()
    return previous.copy(
        snapshot = cached.copy(
            recent = page?.let { ListeningSnapshotValue(it.groups.map { group -> group.records.first() }, now) },
            charts = cached.charts + ranks,
        ),
        localRevision = revision,
        localPage = page,
        localPlayingCount = if (current) previous.localPlayingCount
            else previous.playingNow?.value?.let { listeningSongCount(it, resolveText = true) },
        recentExhausted = true,
        older = ListeningOlderHistory(),
        incompleteMonth = null,
    )
}

internal class ListeningSyncReadRepository(
    private val context: Context,
    private val api: ListenBrainzApiClient =
        ListenBrainzApiClient { !OfflineModeManager.isEnabled(context) },
) {
    private val accounts = ListenBrainzSecureStore(context)
    private val store = ListeningSyncSnapshotStore(context)
    val footprint = ListeningFootprintSync(ListeningFootprintStore.of(context), api, accounts)
    private val mutableRestores = MutableStateFlow(0)
    val restoredCredentials = mutableRestores.asStateFlow()
    private val mutableSubmissions = MutableSharedFlow<ListenBrainzSecureStore.Account>(extraBufferCapacity = 1)
    val successfulSubmissions = mutableSubmissions.asSharedFlow()
    private val coverGeneration = AtomicLong()
    val cloudCoverGeneration get() = coverGeneration.get()
    private val lock = Mutex()
    private var inFlight: Job? = null
    private val mutableDashboard = MutableStateFlow(ListeningDashboard())
    val dashboard = mutableDashboard.asStateFlow()

    suspend fun confirmSubmittedListen(account: ListenBrainzSecureStore.Account, record: ListeningRecord): Boolean =
        confirmSubmittedListens(account, listOf(record))

    suspend fun confirmSubmittedListens(account: ListenBrainzSecureStore.Account, records: List<ListeningRecord>): Boolean =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (accounts.getAccount() != account) return@withLock false
                when (footprint.mergeConfirmed(account, records.map { it.toFootprintListen() })) {
                    ConfirmedListenWrite.RETRY -> return@withLock false
                    ConfirmedListenWrite.HISTORY -> Unit
                    ConfirmedListenWrite.RECENT -> rememberConfirmedRecent(account, records)
                }
                mutableSubmissions.tryEmit(account)
                true
            }
        }

    private fun rememberConfirmedRecent(account: ListenBrainzSecureStore.Account, records: List<ListeningRecord>) {
        val user = requireNotNull(account.userName)
        val snapshot = store.read(user)
        val recent = snapshot.recent?.value.orEmpty()
        val merged = (records + recent).distinctBy(ListeningRecord::key)
            .sortedByDescending(ListeningRecord::listenedAt).take(LISTENING_RECENT_LIMIT)
        if (merged == recent) return
        val updated = snapshot.copy(recent = ListeningSnapshotValue(merged, snapshot.recent?.updatedAt ?: 0L, stale = true))
        store.write(user, updated)
        val current = mutableDashboard.value
        if (current.account == account && current.localRevision == null) {
            inFlight?.cancel()
            inFlight = null
            mutableDashboard.value = current.copy(
                snapshot = updated,
                refreshing = false,
                older = current.older.copy(loading = false),
            )
        }
    }

    suspend fun resetOlderHistory(account: ListenBrainzSecureStore.Account) = lock.withLock {
        val current = mutableDashboard.value
        if (current.account != account) return@withLock
        if (current.older.loading) {
            inFlight?.cancel()
            inFlight = null
        }
        mutableDashboard.value = current.copy(older = ListeningOlderHistory())
    }

    suspend fun load(
        account: ListenBrainzSecureStore.Account,
        overview: Boolean,
        chart: ListeningChartKey?,
        force: Boolean,
        refreshAllowed: Boolean,
        localRequest: LocalHistoryRequest = LocalHistoryRequest(),
    ) = withContext(Dispatchers.IO) {
        val userName = requireNotNull(account.userName)
        val job = coroutineContext.job
        val initial = lock.withLock {
            if (accounts.getAccount() != account) return@withContext
            inFlight?.cancel()
            inFlight = job
            val cached = mutableDashboard.value.takeIf { it.account == account }
                ?: ListeningDashboard(account, store.read(userName))
            val footprintRevision = footprint.state.value.takeIf { it.account == account }?.history?.revision
            val hasLocalMirror = footprintRevision != null || cached.localRevision != null
            val willLoadLocal = hasLocalMirror && (
                cached.localRevision != footprintRevision ||
                    (chart != null && cached.snapshot.chart(chart, coveredOnly = true) == null) ||
                    (overview && (cached.localPage == null || cached.localPage.request != localRequest))
                )
            cached.copy(refreshing = willLoadLocal, issue = null, older = cached.older.copy(loading = false))
                .also { mutableDashboard.value = it }
        }
        val now = System.currentTimeMillis() / 1_000
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val calendar = FootprintCalendar(today, zone)
        val snapshot = if (initial.localRevision == null) initial.snapshot else store.read(userName)
        val totals = snapshot.totals?.value
        val overviewDue = overview && (force || !snapshot.recent.isFresh(now, OVERVIEW_TTL) ||
            !snapshot.totals.isFresh(now, OVERVIEW_TTL) ||
            totals?.localDate != today.toString() || totals.localZone != zone.id)
        val countDue = overview && (force || !snapshot.allTime.isFresh(now, OVERVIEW_TTL))
        val chartToRefresh = chart?.takeIf { requested ->
            force || if (requested.range == ListeningChartRange.ALL_TIME) {
                !snapshot.chart(requested, coveredOnly = true).isFresh(now, CHART_TTL)
            } else {
                ListeningChartDimension.entries.any { dimension ->
                    !snapshot.charts[ListeningChartKey(requested.range, dimension, LISTENING_CHART_MAX)].isFresh(now, CHART_TTL)
                }
            }
        }
        val playingDue = overview && (force || !initial.playingNow.isFresh(now, NOW_PLAYING_TTL))

        suspend fun publish(
            nextSnapshot: ListeningSnapshot? = null,
            update: (ListeningDashboard) -> ListeningDashboard = { it },
        ) = lock.withLock {
            job.ensureActive()
            if (inFlight !== job || accounts.getAccount() != account) throw CancellationException()
            val current = mutableDashboard.value
            val next = if (nextSnapshot != null) {
                store.write(userName, nextSnapshot)
                current.copy(snapshot = nextSnapshot)
            } else current
            mutableDashboard.value = update(next)
        }

        val fetch: suspend (Long, Int) -> ListeningPage = { cursor, count ->
            api.listens(account.token, userName, cursor, count).getOrThrow()
        }
        var issue: ListeningReadIssue? = null
        suspend fun <T> refreshPart(block: suspend () -> T): T? =
            try {
                block()
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: ListenBrainzApiClient.RateLimited) {
                issue = ListeningReadIssue.RATE_LIMITED
                null
            } catch (_: Exception) {
                if (issue != ListeningReadIssue.RATE_LIMITED) issue = ListeningReadIssue.ERROR
                null
            }

        try {
            val local = refreshPart {
                footprint.readLocal(account) { revision ->
                    job.ensureActive()
                    readStoredListeningDashboard(initial, revision, calendar, now, overview, chart, localRequest)
                }
            }
            if (local != null) {
                publish { local.copy(refreshing = false) }
                if (refreshAllowed && playingDue) refreshPart {
                    val playing = api.playingNow(account.token, userName).getOrThrow()
                    val count = if (playing == null) null
                        else footprint.readLocal(account) { listeningSongCount(playing, resolveText = true) }
                    publish { it.copy(playingNow = ListeningSnapshotValue(playing, now), localPlayingCount = count) }
                }
                return@withContext
            }
            if (issue != null && initial.localRevision != null) {
                publish { it.copy(issue = issue) }
                return@withContext
            }
            if (initial.localRevision != null) publish { ListeningDashboard(account, snapshot) }
            if (!refreshAllowed || !(overviewDue || countDue || chartToRefresh != null || playingDue)) {
                if (issue != null) publish { it.copy(issue = issue) }
                return@withContext
            }
            publish { it.copy(refreshing = true, issue = null) }
            if (overviewDue) refreshPart {
                val next = readListeningOverview(now, calendar, snapshot.recent?.value.orEmpty(), fetch)
                val updatedAt = System.currentTimeMillis() / 1_000
                val current = mutableDashboard.value.snapshot
                publish(current.copy(
                    recent = ListeningSnapshotValue(next.recent, updatedAt),
                    totals = ListeningSnapshotValue(next.totals, updatedAt),
                    charts = current.charts + next.window.charts(),
                )) {
                    val older = if (next.historyExhausted) ListeningOlderHistory()
                        else retainOlderHistory(snapshot.recent?.value.orEmpty(), next.recent, it.older)
                    it.copy(recentExhausted = next.historyExhausted, older = older, incompleteMonth = next.window.incompleteMonth)
                }
            }
            if (countDue) refreshPart {
                val count = api.listenCount(account.token, userName).getOrThrow()
                publish(mutableDashboard.value.snapshot.copy(
                    allTime = ListeningSnapshotValue(count, System.currentTimeMillis() / 1_000),
                ))
            }
            if (chartToRefresh != null) refreshPart {
                val current = mutableDashboard.value.snapshot
                if (chartToRefresh.range == ListeningChartRange.ALL_TIME) {
                    val ranks = api.topChart(account.token, userName, chartToRefresh).getOrThrow()
                    if (ranks == null) {
                        issue = ListeningReadIssue.NOT_READY
                    } else {
                        val value = ListeningSnapshotValue(ranks, System.currentTimeMillis() / 1_000)
                        publish(current.copy(charts = current.charts + (chartToRefresh to value)))
                    }
                } else {
                    val prefix = initial.incompleteMonth?.takeIf {
                        !force && chartToRefresh.range == ListeningChartRange.MONTH && now - it.asOf in 0 until CHART_TTL
                    }
                    val result = readListeningChart(now, chartToRefresh.range, prefix, fetch)
                    publish(current.copy(charts = current.charts + result.charts())) {
                        it.copy(incompleteMonth = result.incompleteMonth)
                    }
                }
            }
            if (playingDue) refreshPart {
                val playing = api.playingNow(account.token, userName).getOrThrow()
                publish { it.copy(playingNow = ListeningSnapshotValue(playing, System.currentTimeMillis() / 1_000)) }
            }
            publish { it.copy(issue = issue) }
        } finally {
            finish(job)
        }
    }

    suspend fun loadOlder(account: ListenBrainzSecureStore.Account) = withContext(Dispatchers.IO) {
        val userName = requireNotNull(account.userName)
        val job = coroutineContext.job
        val initial = lock.withLock {
            val current = mutableDashboard.value
            if (inFlight != null || current.account != account || accounts.getAccount() != account ||
                current.localRevision != null || current.historyExhausted
            ) return@withContext
            val before = current.older.nextBefore
                ?: current.snapshot.recent?.value?.lastOrNull()?.listenedAt?.plus(1)
                ?: return@withContext
            inFlight = job
            mutableDashboard.value = current.copy(older = current.older.copy(loading = true, issue = null))
            current to before
        }

        try {
            val (current, before) = initial
            val older = try {
                val page = readOlderListeningPage(before) { cursor, count ->
                    api.listens(account.token, userName, cursor, count).getOrThrow()
                }
                val headKeys = current.snapshot.recent?.value.orEmpty().mapTo(HashSet(), ListeningRecord::key)
                val appended = page.records.filterNot { it.key in headKeys }
                current.older.copy(
                    records = (current.older.records + appended).distinctBy(ListeningRecord::key),
                    nextBefore = page.nextBefore,
                    exhausted = page.nextBefore == null,
                    issue = null,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: ListenBrainzApiClient.RateLimited) {
                current.older.copy(issue = ListeningReadIssue.RATE_LIMITED)
            } catch (_: Exception) {
                current.older.copy(issue = ListeningReadIssue.ERROR)
            }
            lock.withLock {
                job.ensureActive()
                if (inFlight === job && accounts.getAccount() == account) {
                    mutableDashboard.value = mutableDashboard.value.copy(older = older)
                }
            }
        } finally {
            finish(job)
        }
    }

    private suspend fun finish(job: Job) = withContext(NonCancellable) {
        lock.withLock {
            if (inFlight === job) {
                inFlight = null
                val current = mutableDashboard.value
                mutableDashboard.value = current.copy(refreshing = false, older = current.older.copy(loading = false))
            }
        }
    }

    suspend fun invalidate(
        account: ListenBrainzSecureStore.Account?,
        removeSnapshot: Boolean = true,
        changeAccount: ((() -> Unit) -> Unit) = { remove -> remove() },
    ) = withContext(Dispatchers.IO) {
        lock.withLock {
            check(accounts.getAccount() == account)
            withContext(NonCancellable) {
                if (mutableDashboard.value.account == account) {
                    inFlight?.cancel()
                    inFlight = null
                    val current = mutableDashboard.value
                    mutableDashboard.value = current.copy(
                        refreshing = false, playingNow = null, older = current.older.copy(loading = false),
                    )
                }
                coverGeneration.incrementAndGet()
                try {
                    footprint.invalidate(account) { deleteFootprint ->
                        changeAccount {
                            if (removeSnapshot) {
                                deleteFootprint()
                                account?.userName?.let(store::delete)
                            }
                        }
                    }
                } finally {
                    coverGeneration.incrementAndGet()
                }
                if (mutableDashboard.value.account == account) {
                    mutableDashboard.value = if (removeSnapshot) ListeningDashboard(account) else ListeningDashboard()
                }
            }
        }
    }

    suspend fun restoreCredentials(token: String) {
        val previous = withContext(Dispatchers.IO) { accounts.getAccount() }
        invalidate(previous) { remove ->
            ListeningSyncManager.of(context).changeAccount(ListeningDestination.LISTENBRAINZ) {
                remove()
                accounts.restoreFromBackup(token)
            }
        }
        mutableRestores.update { it + 1 }
        if (previous?.userName != null) cleanUnusedCovers()
    }

    suspend fun clearHistory(account: ListenBrainzSecureStore.Account) {
        invalidate(account) { remove ->
            check(accounts.setHistoryConsent(account, ListeningHistoryConsent.DEFERRED))
            remove()
        }
        cleanUnusedCovers()
    }

    suspend fun disconnect(account: ListenBrainzSecureStore.Account) {
        invalidate(account) { remove ->
            ListeningSyncManager.of(context).changeAccount(ListeningDestination.LISTENBRAINZ) {
                accounts.clear(account, remove)
            }
        }
        cleanUnusedCovers()
    }

    private suspend fun cleanUnusedCovers() = withContext(NonCancellable + Dispatchers.IO) {
        runCatching { LocalListeningHistoryRepository.of(context).clearUnusedCoversAfterCloudRemoval() }
            .onFailure { com.example.islandlyrics.core.logging.AppLogger.getInstance()
                .e("ListeningCover", "Could not clear unused listening covers") }
        Unit
    }

    companion object {
        const val NOW_PLAYING_TTL = 120L
        private const val OVERVIEW_TTL = 15 * 60L
        private const val CHART_TTL = 60 * 60L
        private var instance: ListeningSyncReadRepository? = null

        @Synchronized
        fun of(context: Context): ListeningSyncReadRepository {
            val application = context.applicationContext
            return instance?.takeIf { it.context === application }
                ?: ListeningSyncReadRepository(application).also { instance = it }
        }
    }
}

internal const val LISTENING_RECENT_LIMIT = 100
internal const val LISTENING_CHART_MAX = 100
internal val LISTENING_CHART_SIZES = listOf(20, 50, LISTENING_CHART_MAX)
private const val SECONDS_PER_DAY = 86_400L
private const val MAX_PAGE_SIZE = 1_000

internal data class ListeningOverview(
    val recent: List<ListeningRecord>,
    val totals: ListeningTotals,
    val window: ListeningWindowRanks,
    val historyExhausted: Boolean,
)

internal suspend fun readListeningOverview(
    now: Long,
    calendar: FootprintCalendar,
    previousRecent: List<ListeningRecord>,
    fetch: suspend (Long, Int) -> ListeningPage,
): ListeningOverview {
    val window = ListeningWindowRanks(now)
    val todayStart = calendar.startOfDay(calendar.today)
    val weekStart = calendar.startOfDay(calendar.today.minusDays(6))
    val scanStart = minOf(weekStart, window.start(ListeningChartRange.WEEK))
    val previousKeys = previousRecent.mapTo(HashSet(), ListeningRecord::key)
    val recent = mutableListOf<ListeningRecord>()
    var overlaps = false
    var hasOlderRecords = false
    var todayCount = 0L
    var weekCount = 0L
    val before = scanListeningPages(now + 1, fetch) { page ->
        for (record in page.records) {
            if (recent.size < LISTENING_RECENT_LIMIT) recent.add(record) else hasOlderRecords = true
            if (!overlaps && record.key in previousKeys) overlaps = true
            window.add(record)
            if (record.listenedAt >= weekStart) weekCount++
            if (record.listenedAt >= todayStart) todayCount++
        }
        (page.nextBefore ?: 0) > scanStart || (recent.size < LISTENING_RECENT_LIMIT && !overlaps)
    }
    val reachedEnd = before == null
    if (!reachedEnd && overlaps && recent.size < LISTENING_RECENT_LIMIT) {
        val oldest = recent.last().listenedAt
        recent.addAll(previousRecent.filter { it.listenedAt < oldest }.take(LISTENING_RECENT_LIMIT - recent.size))
    }
    return ListeningOverview(recent, ListeningTotals(todayCount, weekCount, calendar.today.toString(), calendar.zone.id),
        window.withCursor(before),
        historyExhausted = reachedEnd && !hasOlderRecords)
}

internal suspend fun readListeningChart(
    now: Long,
    range: ListeningChartRange,
    prefix: ListeningWindowRanks? = null,
    fetch: suspend (Long, Int) -> ListeningPage,
): ListeningWindowRanks {
    val window = prefix?.copyForRefresh() ?: ListeningWindowRanks(now)
    val start = window.start(range)
    val before = scanListeningPages(requireNotNull(window.before), fetch) { page ->
        page.records.forEach(window::add)
        (page.nextBefore ?: 0) > start
    }
    return window.withCursor(before)
}

private suspend fun scanListeningPages(
    before: Long,
    fetch: suspend (Long, Int) -> ListeningPage,
    consume: (ListeningHistoryPage) -> Boolean,
): Long? {
    val pageSize = 500
    var cursor = before
    var count = pageSize
    while (true) {
        val page = fetch(cursor, count).completeListeningPage(cursor, count)
        val next = page.nextBefore
        if (!consume(page) || next == null) return next
        if (next == cursor) {
            if (count == MAX_PAGE_SIZE) throw IOException("ListenBrainz pagination did not advance")
            count = MAX_PAGE_SIZE
        } else {
            cursor = next
            count = pageSize
        }
    }
}

internal data class ListeningHistoryPage(val records: List<ListeningRecord>, val nextBefore: Long?)

internal suspend fun readOlderListeningPage(
    before: Long,
    fetch: suspend (Long, Int) -> ListeningPage,
): ListeningHistoryPage {
    val count = LISTENING_RECENT_LIMIT
    val page = fetch(before, count).completeListeningPage(before, count)
    if (page.nextBefore != before) return page
    val densePage = fetch(before, MAX_PAGE_SIZE).completeListeningPage(before, MAX_PAGE_SIZE)
    if (densePage.nextBefore == before) throw IOException("ListenBrainz pagination did not advance")
    return densePage
}

private fun ListeningPage.completeListeningPage(before: Long, count: Int): ListeningHistoryPage {
    if (rawCount > count || (newestAt != null && newestAt >= before)) throw IOException("Invalid ListenBrainz page")
    if (rawCount < count) return ListeningHistoryPage(records.distinctBy(ListeningRecord::key), null)

    // Use the unfiltered cursor and revisit the whole oldest second on the next page.
    val oldest = requireNotNull(oldestAt)
    val complete = records.takeWhile { it.listenedAt > oldest }.distinctBy(ListeningRecord::key)
    return ListeningHistoryPage(complete, oldest + 1)
}

private fun retainOlderHistory(
    previousHead: List<ListeningRecord>,
    newHead: List<ListeningRecord>,
    older: ListeningOlderHistory,
): ListeningOlderHistory {
    if (older.nextBefore == null && !older.exhausted) return older
    val keys = newHead.mapTo(HashSet(), ListeningRecord::key)
    if (previousHead.none { it.key in keys }) return ListeningOlderHistory()
    val oldest = newHead.last().listenedAt
    val records = (previousHead + older.records).filter { it.listenedAt <= oldest && it.key !in keys }
    return older.copy(records = records, issue = null)
}

internal class ListeningWindowRanks private constructor(
    val asOf: Long,
    val before: Long?,
    private val week: ListeningRankings,
    private val month: ListeningRankings,
) {
    constructor(asOf: Long) : this(asOf, asOf + 1, ListeningRankings(), ListeningRankings())

    private val weekStart = start(ListeningChartRange.WEEK)
    private val monthStart = start(ListeningChartRange.MONTH)
    val incompleteMonth: ListeningWindowRanks? get() = takeUnless { covers(monthStart) }

    fun start(range: ListeningChartRange): Long = asOf - range.days * SECONDS_PER_DAY

    fun add(record: ListeningRecord) {
        if (record.listenedAt >= weekStart) week.add(record.track)
        if (record.listenedAt >= monthStart) month.add(record.track)
    }

    fun withCursor(before: Long?) = ListeningWindowRanks(asOf, before, week, month)

    fun copyForRefresh() = ListeningWindowRanks(asOf, before, week.copy(), month.copy())

    fun charts(): Map<ListeningChartKey, ListeningSnapshotValue<List<ListeningRank>>> = buildMap {
        if (covers(weekStart)) putAll(week.charts(ListeningChartRange.WEEK, asOf))
        if (covers(monthStart)) putAll(month.charts(ListeningChartRange.MONTH, asOf))
    }

    private fun covers(start: Long): Boolean = before == null || before <= start
}

private class ListeningRankings(
    private val counts: Map<ListeningChartDimension, MutableMap<String, ListeningRank>> =
        ListeningChartDimension.entries.associateWith { mutableMapOf() },
) {
    fun add(track: ListeningTrack) {
        if (track.artistCredits.isEmpty()) {
            add(ListeningChartDimension.ARTIST, track.artist.normalized(), ListeningRank(track.artist, 1))
        } else {
            for (artist in track.artistCredits.distinctBy { (it.mbid ?: it.name).normalized() }) {
                add(ListeningChartDimension.ARTIST, (artist.mbid ?: artist.name).normalized(), ListeningRank(artist.name, 1))
            }
        }
        track.album?.trim()?.takeIf { it.isNotEmpty() }?.let { album ->
            val key = track.releaseGroupMbid?.normalized() ?: "${track.artist.normalized()}\u0000${album.normalized()}"
            add(ListeningChartDimension.ALBUM, key, ListeningRank(album, 1, track.artist))
        }
        add(ListeningChartDimension.SONG, track.identity, ListeningRank(track.title, 1, track.artist, track.recordingMbid))
    }

    private fun add(dimension: ListeningChartDimension, key: String, rank: ListeningRank) {
        val chart = counts.getValue(dimension)
        val previous = chart[key]
        chart[key] = previous?.copy(count = previous.count + 1) ?: rank
    }

    fun copy() = ListeningRankings(counts.mapValues { it.value.toMutableMap() })

    fun charts(range: ListeningChartRange, updatedAt: Long): Map<ListeningChartKey, ListeningSnapshotValue<List<ListeningRank>>> =
        counts.entries.associate { (dimension, chart) ->
            val ranks = chart.entries.sortedWith(compareByDescending<Map.Entry<String, ListeningRank>> { it.value.count }.thenBy { it.key })
                .take(LISTENING_CHART_MAX).map { it.value }
            ListeningChartKey(range, dimension, LISTENING_CHART_MAX) to ListeningSnapshotValue(ranks, updatedAt)
        }
}

internal fun recordingIdentity(title: String, artist: String, mbid: String?): String =
    mbid?.normalized() ?: artist.normalized() + '\u0000' + title.normalized()

internal fun String.normalized(): String = Normalizer.normalize(trim(), Normalizer.Form.NFC).lowercase(Locale.ROOT)

private fun ListeningSnapshotValue<*>?.isFresh(now: Long, seconds: Long): Boolean =
    this != null && !stale && updatedAt > 0L && now - updatedAt in 0 until seconds
