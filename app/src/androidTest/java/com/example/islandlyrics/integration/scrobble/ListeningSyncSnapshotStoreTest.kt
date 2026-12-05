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
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
            ListeningChartKey(ListeningChartRange.WEEK) to ListeningSnapshotValue(listOf(ListeningRank(track.title, 2, track.artist)), 103),
            ListeningChartKey(ListeningChartRange.ALL_TIME) to ListeningSnapshotValue(listOf(ListeningRank(track.title, 3, track.artist)), 104),
            ListeningChartKey(ListeningChartRange.MONTH, ListeningChartDimension.ARTIST, 100) to
                ListeningSnapshotValue(listOf(ListeningRank(track.artist, 2)), 105),
            ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.ALBUM, 50) to
                ListeningSnapshotValue(listOf(ListeningRank("An album", 3, track.artist)), 106),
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
    fun existingSongOnlyChartSnapshotStillLoads() {
        val user = "legacy"
        val name = MessageDigest.getInstance("SHA-256").digest(user.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val file = File(directory, "listening_sync/listenbrainz/$name.json")
        check(file.parentFile?.mkdirs() == true)
        file.writeText("""{"version":1,"total":{"count":81,"updated_at":100},"charts":{"WEEK":{
            "updated_at":101,"items":[{"count":12,"track":{"title":"Legacy song","artist":"Legacy artist","mbid":"id"}}]}}}
        """.trimIndent())

        val cached = store.read(user)
        assertEquals(81L, cached.allTime?.value)
        assertEquals(ListeningSnapshotValue(listOf(ListeningRank("Legacy song", 12, "Legacy artist", "id")), 101),
            cached.chart(ListeningChartKey(ListeningChartRange.WEEK)))
        assertEquals(null, cached.chart(ListeningChartKey(ListeningChartRange.WEEK, ListeningChartDimension.ARTIST)))
        store.write(user, cached)
        assertEquals(cached, store.read(user))
    }

    @Test
    fun unavailableAllTimeChartKeepsTheOldCompleteSnapshot() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        store.write("first", snapshot)
        val client = OkHttpClient.Builder().addInterceptor { chain -> response(chain.request(), 204, "") }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })

        val key = ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.ALBUM, 50)
        repository.load(account, overview = false, chart = key, force = true, refreshAllowed = true)

        assertEquals(ListeningReadIssue.NOT_READY, repository.dashboard.value.issue)
        assertEquals(snapshot, store.read("first"))
    }

    @Test
    fun playingNowIsShownSeparatelyFromTheSavedListensAndCounts() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val listenedAt = System.currentTimeMillis() / 1_000 - 1
        val historyReads = AtomicInteger()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val body = when (request.url.pathSegments.last()) {
                "listens" -> """
                    {"payload":{"count":1,"listens":[{"listened_at":$listenedAt,
                    "track_metadata":{"track_name":"Saved song","artist_name":"An artist","release_name":"An album"}}]}}
                """.trimIndent().also { historyReads.incrementAndGet() }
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

        repository.load(account, overview = true, chart = null, force = true, refreshAllowed = true)

        assertEquals("Live song", repository.dashboard.value.playingNow?.value?.title)
        assertEquals("Saved song", store.read("first").recent?.value?.single()?.track?.title)
        assertEquals(1L, store.read("first").totals?.value?.week)
        assertEquals(1L, store.read("first").allTime?.value)

        val week = ListeningChartKey(ListeningChartRange.WEEK, ListeningChartDimension.ARTIST, 100)
        val month = ListeningChartKey(ListeningChartRange.MONTH, ListeningChartDimension.ALBUM, 50)
        repository.load(account, overview = false, chart = week, force = false, refreshAllowed = true)
        repository.load(account, overview = false, chart = month, force = false, refreshAllowed = true)
        assertEquals(1, historyReads.get())
        assertEquals(listOf(ListeningRank("An artist", 1)), store.read("first").chart(week)?.value)
        assertEquals(listOf(ListeningRank("An album", 1, "An artist")), store.read("first").chart(month)?.value)
    }

    @Test
    fun listensAndTopRecordingsSkipBlankNamesAndKeepValidRows() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val body = if (request.url.pathSegments.last() == "listens") {
                """{"payload":{"count":3,"listens":[
                    {"listened_at":99,"track_metadata":{"track_name":" ","artist_name":"Artist"}},
                    {"listened_at":98,"track_metadata":{"track_name":"Valid","artist_name":"Artist",
                    "mbid_mapping":{"release_group_mbid":"group","artists":[{"artist_credit_name":"Artist","artist_mbid":"id"}]}}},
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
        val ranks = api.topChart("test-token", "first", ListeningChartKey(ListeningChartRange.ALL_TIME)).getOrThrow()

        assertEquals("Valid", page.records.single().track.title)
        assertEquals(listOf(ListeningArtist("Artist", "id")), page.records.single().track.artistCredits)
        assertEquals("group", page.records.single().track.releaseGroupMbid)
        assertEquals(3, page.rawCount)
        assertEquals(97L, page.oldestAt)
        assertEquals(listOf("Valid"), ranks?.map(ListeningRank::name))
    }

    @Test
    fun allTimeSelectsTheOfficialEndpointsAndRequestedLimits() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val requests = mutableListOf<Pair<String, String?>>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val endpoint = request.url.pathSegments.last()
            check(request.url.encodedPath.startsWith("/1/stats/user/first/"))
            check(request.url.queryParameter("range") == "all_time")
            requests += endpoint to request.url.queryParameter("count")
            val results = when (endpoint) {
                "artists" -> """"artists":[{"artist_name":"Artist","listen_count":32}]"""
                "release-groups" -> """"release_groups":[{"release_group_name":"Album","artist_name":"Artist","listen_count":16}]"""
                "recordings" -> """"recordings":[{"track_name":"Song","artist_name":"Artist","listen_count":8}]"""
                else -> error("Unexpected endpoint")
            }
            response(request, 200, """{"payload":{"range":"all_time","count":1,$results}}""")
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })
        val artist = ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.ARTIST, 50)
        val album = ListeningChartKey(ListeningChartRange.ALL_TIME, ListeningChartDimension.ALBUM, 100)
        val song = ListeningChartKey(ListeningChartRange.ALL_TIME)
        for (query in listOf(artist, artist.copy(limit = 20), album, song)) {
            repository.load(account, overview = false, chart = query, force = false, refreshAllowed = true)
        }

        assertEquals(listOf("artists" to "50", "release-groups" to "100", "recordings" to "20"), requests)
        val saved = store.read("first")
        assertEquals(listOf(ListeningRank("Artist", 32)), saved.chart(artist)?.value)
        assertEquals(listOf(ListeningRank("Album", 16, "Artist")), saved.chart(album)?.value)
        assertEquals(listOf(ListeningRank("Song", 8, "Artist")), saved.chart(song)?.value)
        repository.invalidate(account)
        assertTrue(store.read("first").charts.isEmpty())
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
        repository.load(account, overview = true, chart = null, force = false, refreshAllowed = false)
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
                repository.load(account, overview = false, chart = ListeningChartKey(ListeningChartRange.ALL_TIME),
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
            repository.load(account, overview = true, chart = null, force = true, refreshAllowed = true)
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
        repository.load(account, overview = true, chart = null, force = false, refreshAllowed = false)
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

    @Test
    fun fullIncrementalPageKeepsCheckpointUntilTheBacklogArchiveIsImported() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val now = Instant.now().epochSecond
        val oldCheckpoint = now - 1_800
        val from = oldCheckpoint - FOOTPRINT_OVERLAP_SECONDS
        val footprintStore = ListeningFootprintStore(context)
        footprintStore.replace("first", null, oldCheckpoint, oldCheckpoint, footprintCalendar(now), {}) { consume ->
            consume(FootprintListen(from - 1, "older"))
        }
        val rows = List(FOOTPRINT_PAGE_LIMIT) { index ->
            JSONObject().put("listened_at", now - index - 1).put("recording_msid", "play-$index")
        }
        val missing = JSONObject().put("listened_at", now - 1_500).put("recording_msid", "gap")
        val archive = historyZip("first", rows + missing + missing)
        val requestStart = AtomicLong(-1)
        val requestEnd = AtomicLong(-1)
        val duringDownload = AtomicLong(-1)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            when (request.url.encodedPath) {
                "/1/user/first/listens" -> {
                    check(request.url.queryParameter("min_ts") == (from - 1).toString())
                    response(request, 200, JSONObject().put("payload", JSONObject().put("listens", JSONArray(rows))).toString())
                }
                "/1/export/list" -> response(request, 200, "[]")
                "/1/export/" -> {
                    val body = Buffer()
                    requireNotNull(request.body).writeTo(body)
                    val bounds = JSONObject(body.readUtf8())
                    requestStart.set(bounds.getLong("start_time"))
                    requestEnd.set(bounds.getLong("end_time"))
                    response(request, 200, bounds.put("export_id", 7).put("status", "completed")
                        .put("created", Instant.ofEpochSecond(now).toString())
                        .put("available_until", Instant.ofEpochSecond(now + 3_600).toString()).toString())
                }
                "/1/export/7/download" -> {
                    duringDownload.set(requireNotNull(footprintStore.history("first", footprintCalendar(now), {})).coveredThrough)
                    response(request, 200, "").newBuilder().body(archive.toResponseBody("application/zip".toMediaType())).build()
                }
                else -> error("Unexpected request ${request.url.encodedPath}")
            }
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })
        withTimeout(15_000) { repository.footprint.load(account, online = true, FootprintCommand.REFRESH) }

        assertEquals(from, requestStart.get())
        assertEquals(oldCheckpoint, duringDownload.get())
        val history = requireNotNull(footprintStore.history("first", footprintCalendar(now), {}))
        assertEquals(requestEnd.get(), history.coveredThrough)
        assertEquals(1_002L, history.stats.total)
        assertNull(footprintStore.pending("first"))
    }

    @Test
    fun clearingFootprintInvalidatesALateExportAndOnlyDeletesTheSelectedAccount() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val footprintStore = ListeningFootprintStore(context)
        val now = Instant.now().epochSecond
        footprintStore.savePending("first", FootprintExportRequest(null, null, now - 60, id = 8))
        footprintStore.savePending("second", FootprintExportRequest(null, null, now - 60, id = 9))
        val started = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            started.complete(Unit)
            check(release.await(10, TimeUnit.SECONDS))
            response(chain.request(), 200, JSONObject().put("export_id", 8).put("status", "completed")
                .put("created", Instant.ofEpochSecond(now).toString())
                .put("available_until", Instant.ofEpochSecond(now + 3_600).toString()).toString())
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })
        val task = launch { repository.footprint.load(account, online = true, FootprintCommand.OPEN) }
        try {
            withTimeout(8_000) { started.await() }
            repository.invalidate(account)
        } finally {
            release.countDown()
        }
        withTimeout(8_000) { task.join() }

        assertTrue(task.isCancelled)
        assertNull(footprintStore.history("first", footprintCalendar(now), {}))
        assertNull(footprintStore.pending("first"))
        assertEquals(9L, footprintStore.pending("second")?.id)
    }

    @Test
    fun cancellingFootprintPausesLocallyAndContinuesWithTheSameExport() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val now = Instant.now().epochSecond
        val footprintStore = ListeningFootprintStore(context)
        footprintStore.savePending("first", FootprintExportRequest(null, null, now - 60, id = 8, checkAfter = now + 60))
        val rows = listOf(JSONObject().put("listened_at", now - 60).put("recording_msid", "one"))
        val archive = historyZip("first", rows)
        val statusRequests = AtomicInteger()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            when (request.url.encodedPath) {
                "/1/export/8" -> {
                    statusRequests.incrementAndGet()
                    response(request, 200, JSONObject().put("export_id", 8).put("status", "completed")
                        .put("created", Instant.ofEpochSecond(now).toString())
                        .put("available_until", Instant.ofEpochSecond(now + 3_600).toString()).toString())
                }
                "/1/export/8/download" ->
                    response(request, 200, "").newBuilder().body(archive.toResponseBody("application/zip".toMediaType())).build()
                "/1/user/first/listens" ->
                    response(request, 200, JSONObject().put("payload", JSONObject().put("listens", JSONArray(rows))).toString())
                else -> error("Unexpected request ${request.url.encodedPath}")
            }
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })
        val task = launch { repository.footprint.load(account, online = true, FootprintCommand.OPEN) }
        withTimeout(8_000) { repository.footprint.state.first { it.phase == FootprintPhase.EXPORTING } }
        repository.footprint.cancel(account)
        assertTrue(task.isCancelled)
        val paused = requireNotNull(footprintStore.pending("first"))
        assertTrue(paused.paused)
        repository.footprint.load(account, online = true, FootprintCommand.OPEN)
        assertEquals(0, statusRequests.get())

        footprintStore.savePending("first", paused.copy(checkAfter = 0))
        withTimeout(12_000) { repository.footprint.load(account, online = true, FootprintCommand.START) }
        assertEquals(1, statusRequests.get())
        assertEquals(1L, repository.footprint.state.value.history?.stats?.total)
        assertNull(footprintStore.pending("first"))
    }

    @Test
    fun artistMapUsesTheOfficialRangeAndKeepsThePreviousSnapshotOn204() = runBlocking {
        credentials.saveVerified("test-token", "first", null)
        val account = requireNotNull(credentials.getAccount())
        val now = Instant.now().epochSecond
        val footprintStore = ListeningFootprintStore(context)
        footprintStore.replace("first", null, now, now, footprintCalendar(now), {}) { consume ->
            consume(FootprintListen(now - 100, "one"))
        }
        val map = FootprintArtistMap(20, 30, listOf(FootprintRegion("GBR", 3)))
        footprintStore.saveArtistMap("first", FootprintRange.YEAR, StoredArtistMap(map, now))
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            check(request.url.encodedPath == "/1/stats/user/first/artist-map")
            check(request.url.queryParameter("range") == "year")
            check(request.header("User-Agent")?.startsWith("Capsulyric/") == true)
            response(request, 204, "")
        }.build()
        val repository = ListeningSyncReadRepository(context, ListenBrainzApiClient(client) { true })
        repository.footprint.load(account, online = false, FootprintCommand.OPEN)
        repository.footprint.loadRegion(account, FootprintRange.YEAR, online = true, force = true)

        val cached = requireNotNull(footprintStore.artistMap("first", FootprintRange.YEAR))
        assertEquals(map, cached.value)
        assertTrue(cached.notReady)
    }

    @Test
    fun incompleteFootprintImportRollsBackHistoryAndCheckpoint() {
        val now = Instant.now().epochSecond
        val footprintStore = ListeningFootprintStore(context)
        val calendar = footprintCalendar(now)
        val previous = footprintStore.replace("first", null, now - 120, now - 120, calendar, {}) { consume ->
            consume(FootprintListen(now - 200, "old"))
        }
        assertThrows(IllegalStateException::class.java) {
            footprintStore.replace("first", null, now, now, calendar, {}) { consume ->
                consume(FootprintListen(now - 100, "new"))
                error("Truncated export")
            }
        }
        assertEquals(previous, footprintStore.history("first", calendar, {}))
    }

    private fun historyZip(user: String, rows: List<JSONObject>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("user.json"))
            zip.write(JSONObject().put("username", user).toString().toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("listens/2026/12.jsonl"))
            zip.write(rows.joinToString("\n").toByteArray())
            zip.closeEntry()
        }
        return output.toByteArray()
    }

    private fun response(request: Request, code: Int, body: String): Response = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("fixture")
        .body(body.toResponseBody("application/json".toMediaType()))
        .build()
}
