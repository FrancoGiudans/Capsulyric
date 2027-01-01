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

package com.example.islandlyrics.integration.listenbrainz

import com.example.islandlyrics.integration.scrobble.ListeningPage
import com.example.islandlyrics.integration.scrobble.ListeningRecord
import com.example.islandlyrics.integration.scrobble.ListeningTrack
import com.example.islandlyrics.integration.scrobble.HistoryTransferPlay
import com.example.islandlyrics.integration.scrobble.compatibleHistoryTrack
import com.example.islandlyrics.integration.scrobble.isListeningAdvertisement
import com.example.islandlyrics.integration.scrobble.listeningAccountKey
import com.example.islandlyrics.integration.scrobble.normalized
import com.example.islandlyrics.integration.scrobble.toTransferJson
import com.example.islandlyrics.integration.scrobble.toTransferPlay
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

internal enum class PendingListenPhase { READY, UNCONFIRMED, ACCEPTED, REJECTED }

internal data class PendingListenBrainzListen(
    val listenedAt: Long,
    val track: ListeningTrack,
    val durationMs: Long,
    val playerPackage: String,
    val phase: PendingListenPhase = PendingListenPhase.READY,
    val attempts: Int = 0,
    val retryAt: Long = 0,
    val acceptedAt: Long = 0,
) {
    val id: String = listeningAccountKey(
        listOf(listenedAt.toString(), track.title.normalized(), track.artist.normalized(), track.album.orEmpty().normalized())
            .joinToString("") { "${it.length}:$it" },
    )

    fun matches(record: ListeningRecord): Boolean = listenedAt == record.listenedAt &&
        track.title.normalized() == record.track.title.normalized() &&
        track.artist.normalized() == record.track.artist.normalized() &&
        track.album.orEmpty().normalized() == record.track.album.orEmpty().normalized()

    private fun retryDelay(): Long = 15L shl attempts.coerceIn(0, 5)

    fun retry(now: Long, phase: PendingListenPhase = this.phase, waitSeconds: Long = 0L): PendingListenBrainzListen =
        copy(phase = phase, attempts = (attempts + 1).coerceAtMost(6), retryAt = now + maxOf(waitSeconds, retryDelay()))
}

/** Each event changes phase on disk independently, including when a request is interrupted. */
internal class ListenBrainzPendingQueue(
    private val root: File,
    private val now: () -> Long = { System.currentTimeMillis() / 1_000 },
) {
    private val delivery = Mutex()
    private val mutableRevision = MutableStateFlow(0L)
    val revision = mutableRevision.asStateFlow()

    @Synchronized
    fun records(user: String): List<PendingListenBrainzListen> =
        directory(user).listFiles { file -> file.extension == "json" }.orEmpty()
            .mapNotNull { file -> runCatching { read(file) }.getOrElse { quarantineCorrupt(file); null } }
            .sortedBy(PendingListenBrainzListen::listenedAt)

    @Synchronized
    fun enqueue(user: String, listen: PendingListenBrainzListen): Boolean {
        if (isListeningAdvertisement(listen.track.artist)) return false
        val target = file(user, listen.id)
        // Reading validates both the legacy format and the event id. Never reset an existing phase.
        if (target.isFile) return read(target) != null
        write(user, listen)
        return true
    }

    suspend fun <T> withHistoryDelivery(block: suspend () -> T): T = delivery.withLock { block() }

    @Synchronized
    fun historyRecords(user: String): List<HistoryTransferPlay> {
        val file = historyFile(user)
        if (!file.isFile) return emptyList()
        return runCatching {
            val data = JSONObject(file.readText())
            require(data.getInt("version") == 1)
            val rows = data.getJSONArray("pending")
            List(rows.length()) { rows.getJSONObject(it).toTransferPlay() }
        }.getOrElse {
            quarantineCorrupt(file)
            emptyList()
        }
    }

    @Synchronized
    fun saveHistory(user: String, records: List<HistoryTransferPlay>) {
        val file = historyFile(user)
        if (records.isEmpty()) {
            if (Files.deleteIfExists(file.toPath())) mutableRevision.value++
        } else {
            writeAtomically(file, JSONObject().put("version", 1)
                .put("pending", JSONArray(records.map { it.toTransferJson() })))
        }
    }

    suspend fun process(
        user: String,
        id: String,
        canSend: (PendingListenBrainzListen) -> Boolean,
        submit: suspend (PendingListenBrainzListen) -> Result<Unit>,
        readBack: suspend (Long) -> Result<ListeningPage>,
        confirm: suspend (ListeningRecord) -> Boolean,
        historyConflict: (PendingListenBrainzListen) -> Boolean = { false },
        onAccepted: () -> Unit = {},
    ): Unit = delivery.withLock {
        val entry = current(user, id) ?: return@withLock
        if (entry.phase == PendingListenPhase.REJECTED || entry.retryAt > now() || !canSend(entry)) return@withLock

        val overlappingHistory = historyConflict(entry)
        if (entry.phase != PendingListenPhase.READY || overlappingHistory) {
            val page = readBack(entry.listenedAt + 1).getOrElse { failure ->
                write(user, entry.retry(now(), waitSeconds = failure.retrySeconds()))
                return@withLock
            }
            val record = page.records.firstOrNull(entry::matches) ?: if (overlappingHistory) {
                page.records.singleOrNull {
                    it.listenedAt == entry.listenedAt && it.recordingMsid != null &&
                        compatibleHistoryTrack(entry.toTransferEvent(), entry.copy(track = it.track).toTransferEvent())
                }
            } else null
            if (record != null) {
                val accepted = entry.copy(
                    phase = PendingListenPhase.ACCEPTED,
                    acceptedAt = entry.acceptedAt.takeIf { it > 0L } ?: now(),
                )
                if (entry.phase != accepted.phase || entry.acceptedAt != accepted.acceptedAt) write(user, accepted)
                if (confirm(record)) remove(user, id) else write(user, accepted.retry(now()))
                return@withLock
            }
            // A full page ending at this second may omit another listen with the same timestamp.
            val unaccountedSkipped = page.rawCount != page.records.size + page.skippedCount
            val completeSecond = !unaccountedSkipped && entry.listenedAt !in page.skippedTimestamps &&
                (page.rawCount < PENDING_LISTEN_VERIFICATION_LIMIT || page.oldestAt?.let { it < entry.listenedAt } == true)
            if (entry.phase == PendingListenPhase.ACCEPTED) {
                val currentNow = now()
                val acceptedSince = entry.acceptedAt.takeIf { it > 0L } ?: currentNow
                if (completeSecond && entry.attempts >= MAX_ACCEPTED_CONFIRM_ATTEMPTS &&
                    currentNow - acceptedSince >= ACCEPTED_CONFIRM_TTL_SECONDS
                ) {
                    remove(user, id)
                } else {
                    write(user, entry.copy(acceptedAt = acceptedSince).retry(currentNow))
                }
                return@withLock
            }
            if (overlappingHistory || !completeSecond) {
                write(user, entry.retry(now()))
                return@withLock
            }
        }

        if (!canSend(entry)) return@withLock
        // A timeout, cancellation or process death can happen after the server accepts the request.
        write(user, entry.retry(now(), PendingListenPhase.UNCONFIRMED))
        when (val failure = submit(entry).exceptionOrNull()) {
            null -> {
                write(user, entry.copy(phase = PendingListenPhase.ACCEPTED, attempts = 0, retryAt = 0L, acceptedAt = now()))
                onAccepted()
            }
            is ListenBrainzApiClient.RateLimited -> write(user, entry.retry(now(), waitSeconds = failure.retryAfterSeconds))
            is ListenBrainzApiClient.HttpFailure -> when (failure.status) {
                400, 413, 422 -> write(user, entry.copy(phase = PendingListenPhase.REJECTED))
                401, 403 -> write(user, entry.retry(now(), waitSeconds = failure.retrySeconds()))
                else -> Unit
            }
            else -> Unit
        }
    }

    @Synchronized
    private fun current(user: String, id: String): PendingListenBrainzListen? {
        val file = file(user, id)
        if (!file.isFile) return null
        return runCatching { read(file) }.getOrElse {
            quarantineCorrupt(file)
            null
        }
    }

    @Synchronized
    private fun write(user: String, entry: PendingListenBrainzListen) {
        val json = JSONObject().put("version", 1).put("at", entry.listenedAt)
            .put("title", entry.track.title).put("artist", entry.track.artist).put("album", entry.track.album)
            .put("duration", entry.durationMs).put("player", entry.playerPackage)
            .put("phase", entry.phase.name).put("attempts", entry.attempts).put("retry_at", entry.retryAt)
            .apply { if (entry.acceptedAt > 0L) put("accepted_at", entry.acceptedAt) }
        writeAtomically(file(user, entry.id), json)
    }

    private fun writeAtomically(file: File, json: JSONObject) {
        val directory = requireNotNull(file.parentFile)
        if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) throw java.io.IOException("Queue unavailable")
        val staging = File(directory, "${file.name}.new")
        try {
            staging.outputStream().use { stream ->
                stream.write(json.toString().toByteArray(Charsets.UTF_8))
                stream.fd.sync()
            }
            Files.move(staging.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            mutableRevision.value++
        } finally {
            staging.delete()
        }
    }

    // Ignore legacy ads in both the scheduled list and direct retries without deleting the files.
    private fun read(file: File): PendingListenBrainzListen? = JSONObject(file.readText()).run {
        require(getInt("version") == 1)
        PendingListenBrainzListen(
            listenedAt = getLong("at"),
            track = ListeningTrack(getString("title"), getString("artist"), optString("album").takeIf(String::isNotBlank)),
            durationMs = getLong("duration"),
            playerPackage = getString("player"),
            phase = PendingListenPhase.valueOf(getString("phase")),
            attempts = getInt("attempts"),
            retryAt = getLong("retry_at"),
            acceptedAt = optLong("accepted_at", 0L),
        ).also { require(file.nameWithoutExtension == it.id) }
            .takeUnless { isListeningAdvertisement(it.track.artist) }
    }

    @Synchronized
    private fun quarantineCorrupt(file: File) {
        if (Files.deleteIfExists(file.toPath())) mutableRevision.value++
    }

    @Synchronized
    private fun remove(user: String, id: String) {
        if (Files.deleteIfExists(file(user, id).toPath())) mutableRevision.value++
    }

    private fun file(user: String, id: String) = File(directory(user), "$id.json")
    private fun historyFile(user: String) = File(directory(user), "history.pending")
    private fun directory(user: String) = File(root, listeningAccountKey(user))
}

private fun Throwable.retrySeconds(): Long = when {
    this is ListenBrainzApiClient.RateLimited -> retryAfterSeconds
    this is ListenBrainzApiClient.HttpFailure && (status == 401 || status == 403) -> 300L
    else -> 0L
}

internal const val PENDING_LISTEN_VERIFICATION_LIMIT = 100
private const val MAX_ACCEPTED_CONFIRM_ATTEMPTS = 6
private const val ACCEPTED_CONFIRM_TTL_SECONDS = 24 * 3_600L
