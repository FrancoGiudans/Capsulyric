package com.example.islandlyrics.integration.scrobble

import android.content.Context
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
) {
    val identity: String
        get() = recordingMbid ?: artist.trim().lowercase(Locale.ROOT) + '\u0000' +
            title.trim().lowercase(Locale.ROOT)
}

internal data class ListeningRecord(
    val track: ListeningTrack,
    val listenedAt: Long,
    val recordingMsid: String? = null,
) {
    val key: Pair<Long, String>
        get() = listenedAt to (recordingMsid ?: track.identity + '\u0000' + track.album.orEmpty())
}

internal data class ListeningPage(
    val records: List<ListeningRecord>,
    val rawCount: Int,
    val newestAt: Long?,
    val oldestAt: Long?,
)

internal data class ListeningRank(val track: ListeningTrack, val count: Long)
internal data class ListeningTotals(val today: Long, val week: Long, val localDate: String)
internal data class ListeningSnapshotValue<T>(val value: T, val updatedAt: Long)

internal enum class ListeningChartRange(val days: Int) {
    WEEK(7), MONTH(30), ALL_TIME(0),
}

internal data class ListeningSnapshot(
    val recent: ListeningSnapshotValue<List<ListeningRecord>>? = null,
    val totals: ListeningSnapshotValue<ListeningTotals>? = null,
    val allTime: ListeningSnapshotValue<Long>? = null,
    val charts: Map<ListeningChartRange, ListeningSnapshotValue<List<ListeningRank>>> = emptyMap(),
)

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
) {
    val history: List<ListeningRecord>
        get() = snapshot.recent?.value.orEmpty() + older.records

    val historyExhausted: Boolean
        get() = recentExhausted || older.exhausted || snapshot.recent?.value?.isEmpty() == true
}

internal class ListeningSyncReadRepository(
    context: Context,
    private val api: ListenBrainzApiClient =
        ListenBrainzApiClient { !OfflineModeManager.isEnabled(context) },
) {
    private val accounts = ListenBrainzSecureStore(context)
    private val store = ListeningSyncSnapshotStore(context)
    private val lock = Mutex()
    private var inFlight: Job? = null
    private val mutableDashboard = MutableStateFlow(ListeningDashboard())
    val dashboard = mutableDashboard.asStateFlow()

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
        range: ListeningChartRange?,
        force: Boolean,
        refreshAllowed: Boolean,
    ) = withContext(Dispatchers.IO) {
        val userName = requireNotNull(account.userName)
        val job = coroutineContext.job
        val initial = lock.withLock {
            if (accounts.getAccount() != account) return@withContext
            inFlight?.cancel()
            inFlight = job
            val cached = mutableDashboard.value.takeIf { it.account == account }
                ?: ListeningDashboard(account, store.read(userName))
            cached.copy(refreshing = false, older = cached.older.copy(loading = false))
                .also { mutableDashboard.value = it }
        }
        val now = System.currentTimeMillis() / 1_000
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val snapshot = initial.snapshot
        val overviewDue = overview && (force || !snapshot.recent.isFresh(now, OVERVIEW_TTL) ||
            !snapshot.totals.isFresh(now, OVERVIEW_TTL) ||
            snapshot.totals?.value?.localDate != today.toString())
        val countDue = overview && (force || !snapshot.allTime.isFresh(now, OVERVIEW_TTL))
        val chartToRefresh = range?.takeIf { force || !snapshot.charts[it].isFresh(now, CHART_TTL) }
        val playingDue = overview && (overviewDue || !initial.playingNow.isFresh(now, NOW_PLAYING_TTL))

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
        suspend fun refreshPart(block: suspend () -> Unit) {
            try {
                block()
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: ListenBrainzApiClient.RateLimited) {
                issue = ListeningReadIssue.RATE_LIMITED
            } catch (_: Exception) {
                if (issue != ListeningReadIssue.RATE_LIMITED) issue = ListeningReadIssue.ERROR
            }
        }

        try {
            if (!refreshAllowed || !(overviewDue || countDue || chartToRefresh != null || playingDue)) return@withContext
            publish { it.copy(refreshing = true, issue = null) }
            if (overviewDue) refreshPart {
                val todayStart = today.atStartOfDay(zone).toEpochSecond()
                val next = readListeningOverview(now, todayStart, today.toString(), snapshot.recent?.value.orEmpty(), fetch)
                val updatedAt = System.currentTimeMillis() / 1_000
                val current = mutableDashboard.value.snapshot
                publish(current.copy(
                    recent = ListeningSnapshotValue(next.recent, updatedAt),
                    totals = ListeningSnapshotValue(next.totals, updatedAt),
                    charts = current.charts + (ListeningChartRange.WEEK to ListeningSnapshotValue(next.week, updatedAt)),
                )) {
                    val older = if (next.historyExhausted) ListeningOlderHistory()
                        else retainOlderHistory(snapshot.recent?.value.orEmpty(), next.recent, it.older)
                    it.copy(recentExhausted = next.historyExhausted, older = older)
                }
            }
            if (countDue) refreshPart {
                val count = api.listenCount(account.token, userName).getOrThrow()
                publish(mutableDashboard.value.snapshot.copy(
                    allTime = ListeningSnapshotValue(count, System.currentTimeMillis() / 1_000),
                ))
            }
            if (chartToRefresh != null) refreshPart {
                val ranks = if (chartToRefresh == ListeningChartRange.ALL_TIME) {
                    api.topRecordings(account.token, userName, LISTENING_CHART_LIMIT).getOrThrow()
                } else {
                    readListeningChart(now, chartToRefresh.days, fetch)
                }
                if (ranks == null) {
                    issue = ListeningReadIssue.NOT_READY
                } else {
                    val current = mutableDashboard.value.snapshot
                    val chart = ListeningSnapshotValue(ranks, System.currentTimeMillis() / 1_000)
                    publish(current.copy(charts = current.charts + (chartToRefresh to chart)))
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
                current.historyExhausted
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
        account: ListenBrainzSecureStore.Account,
        removeSnapshot: Boolean = true,
        changeAccount: ((() -> Unit) -> Unit) = { remove -> remove() },
    ) = withContext(Dispatchers.IO) {
        lock.withLock {
            check(accounts.getAccount() == account)
            if (mutableDashboard.value.account == account) {
                inFlight?.cancel()
                inFlight = null
                val current = mutableDashboard.value
                mutableDashboard.value = current.copy(
                    refreshing = false, playingNow = null, older = current.older.copy(loading = false),
                )
            }
            changeAccount {
                if (removeSnapshot) account.userName?.let(store::delete)
            }
            if (mutableDashboard.value.account == account) {
                mutableDashboard.value = if (removeSnapshot) ListeningDashboard(account) else ListeningDashboard()
            }
        }
    }

    companion object {
        const val NOW_PLAYING_TTL = 120L
        private const val OVERVIEW_TTL = 15 * 60L
        private const val CHART_TTL = 60 * 60L
        private var instance: ListeningSyncReadRepository? = null

        @Synchronized
        fun of(context: Context): ListeningSyncReadRepository =
            instance ?: ListeningSyncReadRepository(context.applicationContext).also { instance = it }
    }
}

internal const val LISTENING_RECENT_LIMIT = 100
internal const val LISTENING_CHART_LIMIT = 20
private const val SECONDS_PER_DAY = 86_400L
private const val MAX_PAGE_SIZE = 1_000

internal data class ListeningOverview(
    val recent: List<ListeningRecord>,
    val totals: ListeningTotals,
    val week: List<ListeningRank>,
    val historyExhausted: Boolean,
)

internal suspend fun readListeningOverview(
    now: Long,
    todayStart: Long,
    localDate: String,
    previousRecent: List<ListeningRecord>,
    fetch: suspend (Long, Int) -> ListeningPage,
): ListeningOverview {
    val weekStart = now - ListeningChartRange.WEEK.days * SECONDS_PER_DAY
    val previousKeys = previousRecent.mapTo(HashSet(), ListeningRecord::key)
    val recent = mutableListOf<ListeningRecord>()
    val rankings = ListeningRankings()
    var overlaps = false
    var hasOlderRecords = false
    var todayCount = 0L
    var weekCount = 0L
    val reachedEnd = scanListeningPages(now + 1, fetch) { page ->
        for (record in page) {
            if (recent.size < LISTENING_RECENT_LIMIT) recent.add(record) else hasOlderRecords = true
            if (!overlaps && record.key in previousKeys) overlaps = true
            if (record.listenedAt >= weekStart) {
                weekCount++
                rankings.add(record.track)
            }
            if (record.listenedAt >= todayStart) todayCount++
        }
        page.last().listenedAt >= weekStart || (recent.size < LISTENING_RECENT_LIMIT && !overlaps)
    }
    if (!reachedEnd && overlaps && recent.size < LISTENING_RECENT_LIMIT) {
        val oldest = recent.last().listenedAt
        recent.addAll(previousRecent.filter { it.listenedAt < oldest }.take(LISTENING_RECENT_LIMIT - recent.size))
    }
    return ListeningOverview(recent, ListeningTotals(todayCount, weekCount, localDate), rankings.top(),
        historyExhausted = reachedEnd && !hasOlderRecords)
}

internal suspend fun readListeningChart(
    now: Long,
    days: Int,
    fetch: suspend (Long, Int) -> ListeningPage,
): List<ListeningRank> {
    val start = now - days * SECONDS_PER_DAY
    val rankings = ListeningRankings()
    scanListeningPages(now + 1, fetch) { page ->
        page.takeWhile { it.listenedAt >= start }.forEach { rankings.add(it.track) }
        page.last().listenedAt >= start
    }
    return rankings.top()
}

internal suspend fun scanListeningPages(
    before: Long,
    fetch: suspend (Long, Int) -> ListeningPage,
    consume: (List<ListeningRecord>) -> Boolean,
): Boolean {
    val pageSize = 500
    var cursor = before
    var count = pageSize
    while (true) {
        val page = fetch(cursor, count).completeListeningPage(cursor, count)
        val next = page.nextBefore
        if (page.records.isNotEmpty() && !consume(page.records)) return next == null
        if (next == null) return true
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

private class ListeningRankings {
    private val counts = mutableMapOf<String, ListeningRank>()

    fun add(track: ListeningTrack) {
        val identity = track.identity
        val previous = counts[identity]
        counts[identity] = ListeningRank(previous?.track ?: track, (previous?.count ?: 0) + 1)
    }

    fun top(): List<ListeningRank> = counts.values
        .sortedWith(compareByDescending<ListeningRank> { it.count }.thenBy { it.track.identity })
        .take(LISTENING_CHART_LIMIT)
}

private fun ListeningSnapshotValue<*>?.isFresh(now: Long, seconds: Long): Boolean =
    this != null && now - updatedAt in 0 until seconds
