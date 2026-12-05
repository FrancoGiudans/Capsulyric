package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import com.example.islandlyrics.integration.lastfm.LastFmCredentials
import com.example.islandlyrics.integration.lastfm.LastFmApiClient
import com.example.islandlyrics.integration.lastfm.LastFmSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import java.io.File
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningSyncSnapshotStoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "listening_sync_test_" + UUID.randomUUID()
    private val directory = File(app.noBackupFilesDir, prefix)
    private val preferences = mutableSetOf<String>()
    private val context = object : ContextWrapper(app) {
        override fun getApplicationContext(): Context = this
        override fun getNoBackupFilesDir(): File = directory
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            super.getSharedPreferences((prefix + "_" + name).also { preferences.add(it) }, mode)
    }
    private val store = ListeningSyncSnapshotStore(context)
    private val credentials = ListenBrainzSecureStore(context)
    private val track = ListeningTrack("A song", "An artist", album = "An album")
    private val snapshot = ListeningSnapshot(
        recent = ListeningSnapshotValue(listOf(ListeningRecord(track, 70, "test-msid")), 100),
        totals = ListeningSnapshotValue(ListeningTotals(1, 2, "2026-12-05"), 101),
        allTime = ListeningSnapshotValue(3, 102),
        charts = mapOf(
            ListeningChartRange.WEEK to ListeningSnapshotValue(listOf(ListeningRank(track, 2)), 103),
            ListeningChartRange.ALL_TIME to ListeningSnapshotValue(listOf(ListeningRank(track, 3)), 104),
        ),
    )

    @After
    fun removeFixtures() {
        preferences.forEach { app.deleteSharedPreferences(it) }
        directory.deleteRecursively()
    }

    @Test
    fun snapshotSurvivesANewReaderAndRemovesOnlyTheRequestedAccount() {
        store.write("first", snapshot)
        store.write("second", snapshot.copy(recent = null))

        val reopened = ListeningSyncSnapshotStore(context)
        assertEquals(snapshot, reopened.read("first"))
        store.delete("first")
        assertEquals(ListeningSnapshot(), reopened.read("first"))
        assertEquals(snapshot.copy(recent = null), reopened.read("second"))
    }

    @Test
    fun unavailableAllTimeChartKeepsTheOldCompleteSnapshot() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        store.write("first", snapshot)
        val client = OkHttpClient.Builder().addInterceptor { chain -> response(chain.request(), 204, "") }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })

        repository.load(account, overview = false, range = ListeningChartRange.ALL_TIME, force = true, refreshAllowed = true)

        assertEquals(ListeningReadIssue.NOT_READY, repository.dashboard.value.issue)
        assertEquals(snapshot, store.read("first"))
    }

    @Test
    fun playingNowIsShownSeparatelyFromTheSavedListensAndCounts() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val listenedAt = System.currentTimeMillis() / 1_000 - 1
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val body = when (request.url.pathSegments.last()) {
                "listens" -> """
                    {"payload":{"count":1,"listens":[{"listened_at":$listenedAt,
                    "track_metadata":{"track_name":"Saved song","artist_name":"An artist"}}]}}
                """.trimIndent()
                "listen-count" -> """{"payload":{"count":1}}"""
                "playing-now" -> """
                    {"payload":{"count":1,"listens":[
                    {"track_metadata":{"track_name":"Live song","artist_name":"An artist"}}]}}
                """.trimIndent()
                else -> error("Unexpected test request")
            }
            response(request, 200, body)
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })

        repository.load(account, overview = true, range = null, force = true, refreshAllowed = true)

        assertEquals("Live song", repository.dashboard.value.playingNow?.value?.title)
        assertEquals("Saved song", store.read("first").recent?.value?.single()?.track?.title)
        assertEquals(1L, store.read("first").totals?.value?.week)
        assertEquals(1L, store.read("first").allTime?.value)
    }

    @Test
    fun listensAndTopRecordingsSkipBlankNamesAndKeepValidRows() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val body = if (request.url.pathSegments.last() == "listens") {
                """{"payload":{"count":3,"listens":[
                    {"listened_at":99,"track_metadata":{"track_name":" ","artist_name":"Artist"}},
                    {"listened_at":98,"track_metadata":{"track_name":"Valid","artist_name":"Artist"}},
                    {"listened_at":97,"track_metadata":{"track_name":"Song","artist_name":""}}
                ]}}""".trimIndent()
            } else {
                """{"payload":{"range":"all_time","count":3,"recordings":[
                    {"track_name":" ","artist_name":"Artist","listen_count":5},
                    {"track_name":"Valid","artist_name":"Artist","listen_count":4},
                    {"track_name":"Song","artist_name":"","listen_count":3}
                ]}}""".trimIndent()
            }
            response(request, 200, body)
        }.build()
        val api = ListenBrainzApiClient(client) { true }
        val page = api.listens("test-token", "first", 100, 100).getOrThrow()
        val ranks = api.topRecordings("test-token", "first", 20).getOrThrow()

        assertEquals("Valid", page.records.single().track.title)
        assertEquals(3, page.rawCount)
        assertEquals(97L, page.oldestAt)
        assertEquals(listOf("Valid"), ranks?.map { it.track.title })
    }

    @Test
    fun manualPagingAppendsMultiplePagesWithoutGrowingTheSavedSnapshot() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val source = (230L downTo 1L).map { ListeningRecord(track, it) }
        val cached = snapshot.copy(recent = ListeningSnapshotValue(source.take(100), 100))
        store.write("first", cached)
        val cursors = mutableListOf<Long>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val before = requireNotNull(request.url.queryParameter("max_ts")).toLong()
            val count = requireNotNull(request.url.queryParameter("count")).toInt()
            cursors += before
            val page = source.filter { it.listenedAt < before }.take(count)
            val listens = page.joinToString(",") {
                """{"listened_at":${it.listenedAt},"track_metadata":{"track_name":"A song","artist_name":"An artist",
                    "release_name":"An album"}}""".trimIndent()
            }
            response(request, 200, """{"payload":{"count":${page.size},"listens":[$listens]}}""")
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })
        repository.load(account, overview = true, range = null, force = false, refreshAllowed = false)
        repository.loadOlder(account)

        assertEquals(source.take(198), repository.dashboard.value.history)
        assertEquals(listOf(132L), cursors)

        repeat(2) { repository.loadOlder(account) }
        assertEquals(listOf(132L, 33L), cursors)
        assertEquals(source, repository.dashboard.value.history)
        assertTrue(repository.dashboard.value.historyExhausted)
        assertEquals(cached, store.read("first"))

        repository.invalidate(account)
        assertEquals(ListeningOlderHistory(), repository.dashboard.value.older)
        assertTrue(repository.dashboard.value.history.isEmpty())
    }

    @Test
    fun rateLimitedRefreshKeepsSnapshotAndHonorsTheCooldown() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        store.write("first", snapshot)
        val requests = AtomicInteger()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requests.incrementAndGet()
            response(chain.request(), 429, "").newBuilder().header("Retry-After", "2").build()
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })

        try {
            repeat(2) {
                repository.load(account, overview = false, range = ListeningChartRange.ALL_TIME,
                    force = true, refreshAllowed = true)
            }
            assertEquals(1, requests.get())
            assertEquals(ListeningReadIssue.RATE_LIMITED, repository.dashboard.value.issue)
            assertEquals(snapshot, store.read("first"))
        } finally {
            delay(2_050)
        }
    }

    @Test
    fun lastFmCredentialChangeKeepsTheOldSessionUntilNewAuthorizationSucceeds() {
        val lastFm = LastFmSecureStore(context)
        val active = LastFmCredentials("test-key", "test-secret", "test-session", "Old username")
        val draft = LastFmCredentials("draft-key", "draft-secret")
        lastFm.restoreFromBackup(active)
        val pending = LastFmSecureStore.PendingAuthorization(draft, "pending-token")
        lastFm.savePendingAuthorization(pending, active, null)

        val reopened = LastFmSecureStore(context)
        assertEquals(active, reopened.getCredentials())
        assertEquals(pending, reopened.getPendingAuthorization())
        reopened.saveSession(LastFmApiClient.Session("new-session", "New username"), pending, active)

        assertEquals(draft.copy(sessionKey = "new-session", username = "New username"), reopened.getCredentials())
        assertEquals(null, reopened.getPendingAuthorization())
    }

    @Test
    fun disconnectAndSameTokenRebindDiscardALateResponseAndKeepAnotherPlatform() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val lastFm = LastFmSecureStore(context)
        val otherCredentials = LastFmCredentials("test-key", "test-secret", "test-session", "Same user")
        lastFm.restoreFromBackup(otherCredentials)
        store.write("first", snapshot)
        store.write("second", snapshot)

        val started = CompletableDeferred<Unit>()
        val reply = CountDownLatch(1)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            started.complete(Unit)
            check(reply.await(10, TimeUnit.SECONDS))
            response(chain.request(), 200, """{"payload":{"listens":[],"count":0}}""")
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })
        val old = launch {
            repository.load(account, overview = true, range = null, force = true, refreshAllowed = true)
        }
        try {
            withTimeout(8_000) { started.await() }
            repository.invalidate(account) { delete ->
                credentials.clear(account, delete)
            }
            credentials.saveVerified(account.token, requireNotNull(account.userName), null)
            assertEquals(account, credentials.getAccount())
        } finally {
            reply.countDown()
        }
        withTimeout(8_000) { old.join() }

        assertTrue(old.isCancelled)
        assertEquals(ListeningSnapshot(), store.read("first"))
        assertEquals(ListeningSnapshot(), repository.dashboard.value.snapshot)
        assertEquals(snapshot, store.read("second"))
        assertEquals(otherCredentials, lastFm.getCredentials())
    }

    @Test
    fun clearingTheCacheCancelsAnInFlightOlderPage() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        store.write("first", snapshot)
        val started = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            started.complete(Unit)
            check(release.await(10, TimeUnit.SECONDS))
            response(chain.request(), 200, """{"payload":{"listens":[{"listened_at":69,"track_metadata":
                {"track_name":"Older","artist_name":"Artist"}}],"count":1}}""".trimIndent())
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })
        repository.load(account, overview = true, range = null, force = false, refreshAllowed = false)
        val load = launch { repository.loadOlder(account) }
        try {
            withTimeout(8_000) { started.await() }
            assertTrue(repository.dashboard.value.older.loading)
            repository.invalidate(account)
        } finally {
            release.countDown()
        }
        withTimeout(8_000) { load.join() }

        assertTrue(load.isCancelled)
        assertEquals(ListeningOlderHistory(), repository.dashboard.value.older)
        assertTrue(repository.dashboard.value.history.isEmpty())
        assertEquals(ListeningSnapshot(), store.read("first"))
    }

    private fun response(request: Request, code: Int, body: String): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("fixture")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()
}
