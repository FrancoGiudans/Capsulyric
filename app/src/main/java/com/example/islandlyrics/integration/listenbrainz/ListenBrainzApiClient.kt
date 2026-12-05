package com.example.islandlyrics.integration.listenbrainz

import android.os.SystemClock
import com.example.islandlyrics.BuildConfig
import com.example.islandlyrics.integration.scrobble.ListeningRank
import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

internal class ListenBrainzApiClient(
    private val client: OkHttpClient = sharedClient,
    private val networkAllowed: () -> Boolean,
) {
    suspend fun validateToken(token: String): Result<String> {
        return request(token, endpoint("validate-token")).mapCatching { value ->
            val response = requireNotNull(value)
            require(response.optBoolean("valid")) { "Invalid ListenBrainz token" }
            response.getString("user_name").also { require(it.isNotBlank()) }
        }
    }

    suspend fun listens(token: String, user: String, before: Long, count: Int): Result<List<ListeningRecord>> {
        val url = userEndpoint(user, "listens")
            .addQueryParameter("max_ts", before.toString())
            .addQueryParameter("count", count.toString()).build()
        return request(token, url).mapCatching { response ->
            requireNotNull(response).getJSONObject("payload").listenRows { row ->
                ListeningRecord(row.readTrack(), row.getLong("listened_at").also { require(it >= 0) },
                    row.optionalString("recording_msid"))
            }
        }
    }

    suspend fun playingNow(token: String, user: String): Result<ListeningTrack?> =
        request(token, userEndpoint(user, "playing-now").build()).mapCatching {
            val listens = requireNotNull(it).getJSONObject("payload").listenRows(JSONObject::readTrack)
            require(listens.size <= 1)
            listens.firstOrNull()
        }

    suspend fun listenCount(token: String, user: String): Result<Long> =
        request(token, userEndpoint(user, "listen-count").build()).mapCatching {
            requireNotNull(it).getJSONObject("payload").getLong("count").also { count -> require(count >= 0) }
        }

    suspend fun topRecordings(token: String, user: String, count: Int): Result<List<ListeningRank>?> {
        val url = userEndpoint(user, "recordings", stats = true)
            .addQueryParameter("range", "all_time").addQueryParameter("count", count.toString()).build()
        return request(token, url, allowNoContent = true).mapCatching { response ->
            response?.getJSONObject("payload")?.let { payload ->
                require(payload.getString("range") == "all_time")
                val rows = payload.getJSONArray("recordings")
                require(rows.length() <= count && payload.getInt("count") == rows.length())
                List(rows.length()) { index ->
                    val row = rows.getJSONObject(index)
                    ListeningRank(
                        ListeningTrack(row.getString("track_name"), row.getString("artist_name"),
                            row.optionalString("release_name"), row.optionalString("recording_mbid")),
                        row.getLong("listen_count").also { require(it > 0) },
                    )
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
        val metadata = JSONObject()
            .put("track_name", title)
            .put("artist_name", artist)
            .put("release_name", album)
        if (durationMs > 0) {
            metadata.put("additional_info", JSONObject().put("duration_ms", durationMs))
        }
        val listen = JSONObject().put("track_metadata", metadata).put("listened_at", listenedAt)
        val body = JSONObject()
            .put("listen_type", if (listenedAt == null) "playing_now" else "single")
            .put("payload", JSONArray().put(listen))
        return request(token, endpoint("submit-listens"), body, canSend).map { }
    }

    private suspend fun request(
        token: String,
        url: HttpUrl,
        body: JSONObject? = null,
        canSend: () -> Boolean = { true },
        allowNoContent: Boolean = false,
    ): Result<JSONObject?> = requestLock.withLock {
        val now = SystemClock.elapsedRealtime()
        if (now < rateLimitUntil) {
            return@withLock Result.failure(RateLimited())
        }
        delay((nextRequestAt - now).coerceAtLeast(0))
        if (!networkAllowed() || !canSend()) {
            return@withLock Result.failure(IOException("ListenBrainz request is no longer allowed"))
        }
        val request = runCatching {
            Request.Builder()
                .url(url)
                .header("Authorization", "Token $token")
                .header("User-Agent", USER_AGENT)
                .apply { if (body != null) post(body.toString().toRequestBody(JSON)) }
                .build()
        }.getOrElse { return@withLock Result.failure(it) }
        nextRequestAt = SystemClock.elapsedRealtime() + 1_000
        val response = execute(request).getOrElse { return@withLock Result.failure(it) }
        if (response.code == 429 || response.headers["X-RateLimit-Remaining"]?.toLongOrNull() == 0L) {
            val seconds = rateLimitDelay(response.headers, response.code == 429)
            rateLimitUntil = SystemClock.elapsedRealtime() + seconds * 1_000L
        }
        when {
            response.code == 429 -> Result.failure(RateLimited())
            response.code == 204 && allowNoContent -> Result.success(null)
            response.code != 200 -> Result.failure(IOException("ListenBrainz HTTP ${response.code}"))
            else -> response.body.mapCatching(::JSONObject)
        }
    }

    private data class ApiResponse(val code: Int, val headers: Headers, val body: Result<String>)

    private suspend fun execute(request: Request): Result<ApiResponse> =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = response.use {
                        val body = if (it.code == 200) runCatching { it.body.string() } else Result.success("")
                        ApiResponse(it.code, it.headers, body)
                    }
                    continuation.resume(Result.success(result))
                }
            })
        }

    internal class RateLimited : IOException("ListenBrainz is rate limited")

    private fun endpoint(path: String): HttpUrl = API.newBuilder().addPathSegment(path).build()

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
        private val requestLock = Mutex()
        private var nextRequestAt = 0L
        private var rateLimitUntil = 0L
    }
}

private fun JSONObject.optionalString(key: String): String? =
    optString(key).takeIf { !isNull(key) && it.isNotBlank() }

private inline fun <T> JSONObject.listenRows(parse: (JSONObject) -> T): List<T> {
    val rows = getJSONArray("listens")
    if (has("count")) require(getInt("count") == rows.length())
    return List(rows.length()) { parse(rows.getJSONObject(it)) }
}

private fun JSONObject.readTrack(): ListeningTrack {
    val track = getJSONObject("track_metadata")
    val info = track.optJSONObject("additional_info")
    val mapping = track.optJSONObject("mbid_mapping")
    val release = mapping?.optionalString("caa_release_mbid") ?: info?.optionalString("release_mbid")
    val cover = release?.let { runCatching { UUID.fromString(it).toString() }.getOrNull() }
        ?.let { "https://coverartarchive.org/release/$it/front-250" }
    return ListeningTrack(
        title = track.getString("track_name").also { require(it.isNotBlank()) },
        artist = track.getString("artist_name").also { require(it.isNotBlank()) },
        album = track.optionalString("release_name"),
        recordingMbid = mapping?.optionalString("recording_mbid") ?: info?.optionalString("recording_mbid"),
        coverUrl = cover,
    )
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
