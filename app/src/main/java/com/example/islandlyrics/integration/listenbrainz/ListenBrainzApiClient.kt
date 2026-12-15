package com.example.islandlyrics.integration.listenbrainz

import android.net.Network
import android.os.SystemClock
import com.example.islandlyrics.BuildConfig
import com.example.islandlyrics.integration.scrobble.FOOTPRINT_PAGE_LIMIT
import com.example.islandlyrics.integration.scrobble.FootprintArtistMap
import com.example.islandlyrics.integration.scrobble.FootprintListen
import com.example.islandlyrics.integration.scrobble.FootprintRange
import com.example.islandlyrics.integration.scrobble.FootprintRegion
import com.example.islandlyrics.integration.scrobble.ListeningArtist
import com.example.islandlyrics.integration.scrobble.ListeningChartDimension
import com.example.islandlyrics.integration.scrobble.ListeningChartKey
import com.example.islandlyrics.integration.scrobble.ListeningPage
import com.example.islandlyrics.integration.scrobble.ListeningRank
import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject

internal class ListenBrainzApiClient(
    private val client: OkHttpClient = sharedClient,
    private val networkAllowed: () -> Boolean,
) {
    private val importClient by lazy {
        client.newBuilder().retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false).build()
    }
    suspend fun validateToken(token: String): Result<String> {
        return request(token, endpoint("validate-token")).mapCatching { value ->
            val response = requireNotNull(value)
            require(response.optBoolean("valid")) { "Invalid ListenBrainz token" }
            response.getString("user_name").also { require(it.isNotBlank()) }
        }
    }

    suspend fun listens(
        token: String,
        user: String,
        before: Long,
        count: Int,
        canSend: () -> Boolean = { true },
    ): Result<ListeningPage> {
        val url = userEndpoint(user, "listens")
            .addQueryParameter("max_ts", before.toString())
            .addQueryParameter("count", count.toString()).build()
        return request(token, url, canSend = canSend).mapCatching { response ->
            val rows = requireNotNull(response).getJSONObject("payload").listenRows()
            require(rows.length() <= count)
            var newest: Long? = null
            var oldest: Long? = null
            var skippedCount = 0
            val skippedTimestamps = mutableSetOf<Long>()
            val records = buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.getJSONObject(index)
                    val timestamp = row.getLong("listened_at")
                    require(timestamp >= 0 && timestamp <= (oldest ?: before - 1))
                    if (newest == null) newest = timestamp
                    oldest = timestamp
                    val track = row.readTrack()
                    if (track == null) {
                        skippedCount++
                        skippedTimestamps.add(timestamp)
                        continue
                    }
                    add(ListeningRecord(track, timestamp, row.recordingMsid()))
                }
            }
            ListeningPage(records, rows.length(), newest, oldest, skippedCount, skippedTimestamps)
        }
    }

    /** max_ts is exclusive. Replay the last second of a full page before accepting it. */
    suspend fun visitHistoryRange(
        token: String,
        user: String,
        from: Long,
        until: Long,
        allowed: () -> Boolean,
        consume: (List<ListeningRecord>) -> Unit,
    ): Boolean {
        var before = until
        repeat(10) {
            val page = listens(token, user, before, FOOTPRINT_PAGE_LIMIT, allowed).getOrThrow()
            val oldest = page.oldestAt
            if (page.rawCount != page.records.size + page.skippedCount || page.skippedTimestamps.any { it >= from }) {
                return false
            }
            if (page.rawCount < FOOTPRINT_PAGE_LIMIT || oldest == null || oldest < from) {
                consume(page.records.filter { it.listenedAt >= from })
                return true
            }
            if (oldest + 1 >= before) return false
            consume(page.records.filter { it.listenedAt > oldest })
            before = oldest + 1
        }
        return false
    }

    suspend fun playingNow(token: String, user: String): Result<ListeningTrack?> =
        request(token, userEndpoint(user, "playing-now").build()).mapCatching {
            val rows = requireNotNull(it).getJSONObject("payload").listenRows()
            require(rows.length() <= 1)
            rows.optJSONObject(0)?.readTrack()
        }

    suspend fun listenCount(token: String, user: String): Result<Long> =
        request(token, userEndpoint(user, "listen-count").build()).mapCatching {
            requireNotNull(it).getJSONObject("payload").getLong("count").also { count -> require(count >= 0) }
        }

    suspend fun footprintListens(token: String, user: String, after: Long? = null): List<FootprintListen> {
        val url = userEndpoint(user, "listens")
            .addQueryParameter("count", FOOTPRINT_PAGE_LIMIT.toString())
            .apply { after?.let { addQueryParameter("min_ts", it.toString()) } }
            .build()
        val rows = requireNotNull(request(token, url).getOrThrow()).getJSONObject("payload").listenRows()
        require(rows.length() <= FOOTPRINT_PAGE_LIMIT)
        var previous = Long.MAX_VALUE
        return List(rows.length()) { index ->
            rows.getJSONObject(index).toFootprintListen().also {
                require(it.at <= previous && (after == null || it.at > after))
                previous = it.at
            }
        }
    }

    suspend fun artistMap(token: String, user: String, range: FootprintRange): FootprintArtistMap? {
        val url = userEndpoint(user, "artist-map", stats = true)
            .addQueryParameter("range", range.artistMapRange).build()
        val result = request(token, url, allowNoContent = true).getOrThrow() ?: return null
        val payload = result.getJSONObject("payload")
        require(payload.getString("range") == range.artistMapRange)
        val rows = payload.getJSONArray("artist_map")
        val from = payload.getLong("from_ts")
        val to = payload.getLong("to_ts")
        require(from >= 0 && to >= from)
        val counts = mutableMapOf<String?, Long>()
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val code = row.optionalString("country")?.uppercase(Locale.ROOT)
                ?.takeIf { it.matches(COUNTRY_CODE) && it !in UNKNOWN_COUNTRIES }
            val count = row.getLong("artist_count")
            require(count >= 0)
            if (count > 0) counts[code] = (counts[code] ?: 0) + count
        }
        return FootprintArtistMap(from, to, counts.map { (code, count) -> FootprintRegion(code, count) }
            .sortedWith(compareByDescending<FootprintRegion> { it.count }.thenBy { it.code }))
    }

    suspend fun exports(token: String, allowed: () -> Boolean = { true }): List<ListenBrainzExport> =
        requireNotNull(call(token, exportEndpoint("list"), canSend = allowed) { response ->
            val rows = JSONArray(response.body.string())
            List(rows.length()) { index -> rows.getJSONObject(index).toListenBrainzExport() }
        }.getOrThrow())

    suspend fun createExport(token: String, from: Long?, to: Long?, allowed: () -> Boolean = { true }): ListenBrainzExport {
        val body = if (from == null && to == null) "".toRequestBody()
        else JSONObject().put("start_time", from).put("end_time", to).toString().toRequestBody(JSON)
        return requireNotNull(call(token, exportEndpoint(trailingSlash = true), body = body, canSend = allowed) {
            JSONObject(it.body.string()).toListenBrainzExport()
        }.getOrThrow())
    }

    suspend fun exportStatus(token: String, id: Long, allowed: () -> Boolean = { true }): ListenBrainzExport? =
        try {
            requireNotNull(request(token, exportEndpoint(id.toString()), canSend = allowed).getOrThrow()).toListenBrainzExport()
        } catch (failure: HttpFailure) {
            if (failure.status == 404) null else throw failure
        }

    suspend fun downloadExport(token: String, id: Long, destination: File, allowed: () -> Boolean = { true }): Unit =
        requireNotNull(call(token, exportEndpoint(id.toString(), "download"), canSend = allowed) { response ->
            val type = response.body.contentType()
            require(type?.type == "application" && type.subtype == "zip")
            val bytes = destination.outputStream().use { output ->
                response.body.byteStream().copyTo(output)
            }
            val expected = response.body.contentLength()
            if (expected >= 0 && expected != bytes) throw IOException("Incomplete ListenBrainz archive")
        }.getOrThrow())

    suspend fun topChart(token: String, user: String, chart: ListeningChartKey): Result<List<ListeningRank>?> {
        val (endpoint, collection, nameKey) = when (chart.dimension) {
            ListeningChartDimension.ARTIST -> Triple("artists", "artists", "artist_name")
            ListeningChartDimension.ALBUM -> Triple("release-groups", "release_groups", "release_group_name")
            ListeningChartDimension.SONG -> Triple("recordings", "recordings", "track_name")
        }
        val url = userEndpoint(user, endpoint, stats = true)
            .addQueryParameter("range", "all_time").addQueryParameter("count", chart.limit.toString()).build()
        return request(token, url, allowNoContent = true).mapCatching { response ->
            response?.getJSONObject("payload")?.let { payload ->
                require(payload.getString("range") == "all_time")
                val rows = payload.getJSONArray(collection)
                require(rows.length() <= chart.limit && payload.getInt("count") == rows.length())
                buildList {
                    for (index in 0 until rows.length()) {
                        val row = rows.optJSONObject(index) ?: continue
                        val name = row.optionalString(nameKey) ?: continue
                        val artist = if (chart.dimension == ListeningChartDimension.ARTIST) null
                            else row.optionalString("artist_name") ?: continue
                        add(ListeningRank(name, row.getLong("listen_count").also { require(it > 0) }, artist,
                            row.optionalString("recording_mbid")))
                    }
                }
            }
        }
    }

    suspend fun submit(
        token: String,
        title: String,
        artist: String,
        album: String?,
        durationMs: Long,
        listenedAt: Long?,
        canSend: () -> Boolean,
    ): Result<Unit> {
        val listen = listenJson(title, artist, album, durationMs, listenedAt)
        val body = JSONObject()
            .put("listen_type", if (listenedAt == null) "playing_now" else "single")
            .put("payload", JSONArray().put(listen))
        return request(token, endpoint("submit-listens"), body, canSend).map { }
    }

    suspend fun submitHistory(
        token: String,
        plays: List<com.example.islandlyrics.integration.scrobble.HistoryTransferPlay>,
        allowed: () -> Boolean,
    ): Result<Unit> {
        val body = JSONObject().put("listen_type", "import").put("payload", JSONArray(plays.map {
            listenJson(it.track.title, it.track.artist, it.track.album, it.event.durationMs ?: 0, it.at)
        }))
        return request(token, endpoint("submit-listens"), body, allowed, retryTransport = false).map { }
    }

    private fun listenJson(title: String, artist: String, album: String?, durationMs: Long, at: Long?): JSONObject {
        val metadata = JSONObject().put("track_name", title).put("artist_name", artist).put("release_name", album)
        if (durationMs > 0) metadata.put("additional_info", JSONObject().put("duration_ms", durationMs))
        return JSONObject().put("track_metadata", metadata).put("listened_at", at)
    }

    private suspend fun request(
        token: String,
        url: HttpUrl,
        body: JSONObject? = null,
        canSend: () -> Boolean = { true },
        allowNoContent: Boolean = false,
        retryTransport: Boolean = true,
    ): Result<JSONObject?> {
        val payload = body?.toString()?.toRequestBody(JSON)?.let { content ->
            if (retryTransport) content else object : RequestBody() {
                override fun contentType() = content.contentType()
                override fun contentLength() = content.contentLength()
                override fun isOneShot() = true
                override fun writeTo(sink: BufferedSink) = content.writeTo(sink)
            }
        }
        return call(token, url, payload, canSend, allowNoContent, retryTransport) { JSONObject(it.body.string()) }
    }

    private suspend fun <T : Any> call(
        token: String,
        url: HttpUrl,
        body: RequestBody? = null,
        canSend: () -> Boolean = { true },
        allowNoContent: Boolean = false,
        retryTransport: Boolean = true,
        read: (Response) -> T,
    ): Result<T?> {
        val result = requestLock.withLock {
            val now = SystemClock.elapsedRealtime()
            if (now < rateLimitUntil) {
                return@withLock Result.failure(RateLimited((rateLimitUntil - now + 999) / 1_000))
            }
            delay((nextRequestAt - now).coerceAtLeast(0))
            if (!networkAllowed() || !canSend()) {
                return@withLock Result.failure(RequestBlocked())
            }
            val request = runCatching {
                Request.Builder().url(url)
                    .header("Authorization", "Token $token")
                    .header("User-Agent", USER_AGENT)
                    .apply { if (body != null) post(body) }
                    .build()
            }.getOrElse { return@withLock Result.failure(it) }
            nextRequestAt = SystemClock.elapsedRealtime() + 1_000
            val opened = execute(request, retryTransport).getOrElse { return@withLock Result.failure(it) }
            val response = opened.response
            val limited = response.code == 429
            if (limited || response.headers["X-RateLimit-Remaining"]?.toLongOrNull() == 0L) {
                val seconds = rateLimitDelay(response.headers, limited)
                rateLimitUntil = SystemClock.elapsedRealtime() + seconds * 1_000
                if (limited) {
                    response.close()
                    return@withLock Result.failure(RateLimited(seconds))
                }
            }
            Result.success(opened)
        }
        val (call, response) = result.getOrElse { return Result.failure(it) }
        return response.use { body ->
            when {
                body.code == 204 && allowNoContent -> Result.success(null)
                body.code != 200 -> Result.failure(HttpFailure(body.code))
                else -> coroutineScope {
                    val finished = AtomicBoolean()
                    val cancellation = launch(start = CoroutineStart.UNDISPATCHED) {
                        try {
                            awaitCancellation()
                        } finally {
                            if (!finished.get()) call.cancel()
                        }
                    }
                    try {
                        Result.success(runInterruptible(Dispatchers.IO) { read(body) })
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Result.failure(failure)
                    } finally {
                        finished.set(true)
                        cancellation.cancel()
                    }
                }
            }
        }
    }

    private data class OpenResponse(val call: Call, val response: Response)

    private suspend fun execute(request: Request, retryTransport: Boolean): Result<OpenResponse> =
        suspendCancellableCoroutine { continuation ->
            val call = (if (retryTransport) client else importClient).newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    continuation.resume(Result.success(OpenResponse(call, response))) { _, _, _ -> response.close() }
                }
            })
        }

    internal class RateLimited(val retryAfterSeconds: Long) : IOException("ListenBrainz is rate limited")
    internal class HttpFailure(val status: Int) : IOException("ListenBrainz HTTP $status")
    internal class RequestBlocked : IOException("ListenBrainz request is no longer allowed")

    private fun endpoint(path: String): HttpUrl = API.newBuilder().addPathSegment(path).build()

    private fun exportEndpoint(vararg path: String, trailingSlash: Boolean = false): HttpUrl =
        API.newBuilder().addPathSegment("export").apply {
            path.forEach { addPathSegment(it) }
            if (trailingSlash) addPathSegment("")
        }.build()

    private fun userEndpoint(user: String, path: String, stats: Boolean = false): HttpUrl.Builder =
        API.newBuilder().apply {
            if (stats) addPathSegment("stats")
            addPathSegment("user").addPathSegment(user).addPathSegment(path)
        }

    companion object {
        const val SETTINGS_URL = "https://listenbrainz.org/settings/"
        private val API = "https://api.listenbrainz.org/1/".toHttpUrl()
        private const val USER_AGENT =
            "Capsulyric/${BuildConfig.VERSION_NAME} (https://github.com/FrancoGiudans/Capsulyric)"
        private val JSON = "application/json".toMediaType()
        private val sharedClient = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        private val COUNTRY_CODE = Regex("[A-Z]{2,3}")
        private val UNKNOWN_COUNTRIES = setOf("XX", "XXX", "ZZ", "ZZZ", "XWW")
        private val requestLock = Mutex()
        private var nextRequestAt = 0L
        private var rateLimitUntil = 0L

        fun onNetwork(network: Network, networkAllowed: () -> Boolean): ListenBrainzApiClient {
            val client = sharedClient.newBuilder().socketFactory(network.socketFactory)
                .dns { network.getAllByName(it).toList() }
                .connectionPool(ConnectionPool())
                .build()
            return ListenBrainzApiClient(client, networkAllowed)
        }
    }
}

internal enum class ListenBrainzExportStatus { WAITING, IN_PROGRESS, COMPLETED, FAILED }

internal data class ListenBrainzExport(
    val id: Long,
    val status: ListenBrainzExportStatus,
    val createdAt: Long,
    val availableUntil: Long?,
    val from: Long?,
    val to: Long?,
) {
    val pending get() = status == ListenBrainzExportStatus.WAITING || status == ListenBrainzExportStatus.IN_PROGRESS
}

private fun JSONObject.toListenBrainzExport() = ListenBrainzExport(
    id = getLong("export_id").also { require(it > 0) },
    status = ListenBrainzExportStatus.valueOf(getString("status").uppercase(Locale.ROOT)),
    createdAt = Instant.parse(getString("created")).epochSecond,
    availableUntil = optionalString("available_until")?.let { Instant.parse(it).epochSecond },
    from = if (isNull("start_time")) null else getLong("start_time"),
    to = if (isNull("end_time")) null else getLong("end_time"),
)

internal fun JSONObject.toFootprintListen(): FootprintListen {
    val at = getLong("listened_at").also { require(it >= 0) }
    val msid = recordingMsid()
    val track = readTrack()
    if (track != null) return ListeningRecord(track, at, msid).toFootprintListen()
    return FootprintListen(at, "msid:" + requireNotNull(msid).lowercase(Locale.ROOT))
}

internal fun ListeningRecord.toFootprintListen(): FootprintListen {
    val key = recordingMsid?.let { "msid:" + it.lowercase(Locale.ROOT) }
        ?: "track:" + listOf(track.artist, track.title, track.album.orEmpty())
            .joinToString("\u0000") { it.trim().lowercase(Locale.ROOT) }
    return FootprintListen(listenedAt, key, track)
}

private fun JSONObject.recordingMsid(): String? = optionalString("recording_msid")
    ?: optJSONObject("track_metadata")?.optJSONObject("additional_info")?.optionalString("recording_msid")

private fun JSONObject.optionalString(key: String): String? =
    optString(key).takeIf { !isNull(key) && it.isNotBlank() }

private fun JSONObject.listenRows(): JSONArray {
    val rows = getJSONArray("listens")
    if (has("count")) require(getInt("count") == rows.length())
    return rows
}

private fun JSONObject.readTrack(): ListeningTrack? {
    val track = optJSONObject("track_metadata") ?: return null
    val title = track.optionalString("track_name") ?: return null
    val artist = track.optionalString("artist_name") ?: return null
    val info = track.optJSONObject("additional_info")
    val mapping = track.optJSONObject("mbid_mapping")
    val release = mapping?.optionalString("release_mbid") ?: info?.optionalString("release_mbid")
    val coverRelease = mapping?.optionalString("caa_release_mbid") ?: release
    val coverId = mapping?.optLong("caa_id")?.takeIf { it > 0L }
    val credits = mapping?.optJSONArray("artists")?.let { artists ->
        buildList {
            for (index in 0 until artists.length()) {
                val row = artists.optJSONObject(index) ?: continue
                val name = row.optionalString("artist_credit_name") ?: continue
                add(ListeningArtist(name, row.optionalString("artist_mbid")))
            }
        }
    }.orEmpty()
    val artistMbids = mapping?.optJSONArray("artist_mbids") ?: info?.optJSONArray("artist_mbids")
    val singleArtistMbid = artistMbids?.takeIf { it.length() == 1 }?.opt(0) as? String
    return ListeningTrack(
        title = title,
        artist = artist,
        album = track.optionalString("release_name"),
        recordingMbid = mapping?.optionalString("recording_mbid") ?: info?.optionalString("recording_mbid"),
        coverUrl = listeningCoverUrl(coverRelease, coverId),
        artistCredits = credits.ifEmpty {
            singleArtistMbid?.takeIf(String::isNotBlank)?.let { listOf(ListeningArtist(artist, it)) }.orEmpty()
        },
        releaseGroupMbid = mapping?.optionalString("release_group_mbid") ?: info?.optionalString("release_group_mbid"),
        releaseMbid = release,
        coverReleaseMbid = coverRelease,
        coverId = coverId,
        durationMs = info?.optLong("duration_ms")?.takeIf { it > 0L }
            ?: info?.optLong("duration")?.takeIf { it in 1..2_073_600L }?.times(1_000L),
    )
}

internal fun listeningCoverUrl(release: String?, image: Long?): String? {
    val mbid = release?.let { runCatching { UUID.fromString(it).toString() }.getOrNull() } ?: return null
    val thumbnail = if (image != null && image > 0) "$image-250.jpg" else "front-250"
    return "https://coverartarchive.org/release/$mbid/$thumbnail"
}

private fun rateLimitDelay(headers: Headers, limited: Boolean): Long {
    val now = System.currentTimeMillis() / 1_000
    val reset = headers["X-RateLimit-Reset-In"]?.toLongOrNull()
        ?: headers["X-RateLimit-Reset"]?.toLongOrNull()?.minus(now)
    val retry = headers["Retry-After"]?.let {
        it.toLongOrNull() ?: runCatching {
            ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond() - now
        }.getOrNull()
    }
    return maxOf(reset ?: 0L, retry ?: 0L).takeIf { it > 0 }
        ?.coerceAtMost(Long.MAX_VALUE / 2_000) ?: if (limited) 60L else 1L
}
