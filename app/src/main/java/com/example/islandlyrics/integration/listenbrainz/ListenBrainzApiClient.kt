package com.example.islandlyrics.integration.listenbrainz

import android.os.SystemClock
import com.example.islandlyrics.BuildConfig
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.Callback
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
        return request(token, "validate-token").mapCatching { response ->
            require(response.optBoolean("valid")) { "Invalid ListenBrainz token" }
            response.getString("user_name").also { require(it.isNotBlank()) }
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
        return request(token, "submit-listens", body, canSend).map { }
    }

    private suspend fun request(
        token: String,
        endpoint: String,
        body: JSONObject? = null,
        canSend: () -> Boolean = { true },
    ): Result<JSONObject> = requestLock.withLock {
        val now = SystemClock.elapsedRealtime()
        if (now < rateLimitUntil) {
            return@withLock Result.failure(IOException("ListenBrainz is rate limited"))
        }
        delay((nextRequestAt - now).coerceAtLeast(0))
        if (!networkAllowed() || !canSend()) {
            return@withLock Result.failure(IOException("ListenBrainz request is no longer allowed"))
        }
        val request = runCatching {
            Request.Builder()
                .url("https://api.listenbrainz.org/1/$endpoint")
                .header("Authorization", "Token $token")
                .header("User-Agent", USER_AGENT)
                .apply { if (body != null) post(body.toString().toRequestBody(JSON)) }
                .build()
        }.getOrElse { return@withLock Result.failure(it) }
        nextRequestAt = SystemClock.elapsedRealtime() + 1_000
        val response = execute(request).getOrElse { return@withLock Result.failure(it) }
        response.use {
            if (it.code == 429 || it.header("X-RateLimit-Remaining")?.toLongOrNull() == 0L) {
                val seconds = it.header("X-RateLimit-Reset-In")?.toLongOrNull()
                    ?: it.header("Retry-After")?.toLongOrNull()
                    ?: 1L
                rateLimitUntil = SystemClock.elapsedRealtime() + seconds.coerceIn(1L, 86_400L) * 1_000L
            }
            if (!it.isSuccessful) {
                return@withLock Result.failure(IOException("ListenBrainz HTTP ${it.code}"))
            }
            runCatching { JSONObject(it.body.string()) }
        }
    }

    private suspend fun execute(request: Request): Result<Response> =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resume(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    continuation.resume(Result.success(response)) { _, _, _ -> response.close() }
                }
            })
        }

    companion object {
        const val SETTINGS_URL = "https://listenbrainz.org/settings/"
        private const val USER_AGENT =
            "Capsulyric/${BuildConfig.VERSION_NAME} (https://github.com/FrancoGiudans/Capsulyric)"
        private val JSON = "application/json".toMediaType()
        private val sharedClient = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        private val requestLock = Mutex()
        private var nextRequestAt = 0L
        private var rateLimitUntil = 0L
    }
}
