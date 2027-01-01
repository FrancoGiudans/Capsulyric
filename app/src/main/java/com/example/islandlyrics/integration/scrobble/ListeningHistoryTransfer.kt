package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.core.database.sqlite.transaction
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzApiClient
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzSecureStore
import com.example.islandlyrics.integration.listenbrainz.ListenBrainzUploads
import com.example.islandlyrics.integration.listenbrainz.ListeningHistoryConsent
import com.example.islandlyrics.integration.listenbrainz.PendingListenPhase
import com.example.islandlyrics.integration.listenbrainz.listeningCoverUrl
import com.example.islandlyrics.integration.listenbrainz.toFootprintListen
import com.example.islandlyrics.integration.listenbrainz.toTransferEvent
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal enum class HistoryTransferDirection { APPLE_TO_DEVICE, BRAINZ_TO_DEVICE, DEVICE_TO_BRAINZ }
internal enum class HistoryTransferSlot { FRAGMENTS, SOURCE, TARGET, PLAN }
internal enum class HistoryTransferMatch { NEW, PRESENT, REVIEW }
internal enum class HistoryTransferIssue { FORMAT, ACCOUNT, CONSENT, CHANGED, OFFLINE, RATE_LIMITED }
internal class HistoryTransferFailure(val issue: HistoryTransferIssue) : Exception()

internal enum class HistoryTransferPhase {
    READING_FILES,
    SYNCING_CLOUD,
    EXPORTING_CLOUD,
    DOWNLOADING_CLOUD,
    MATCHING,
    WRITING_LOCAL,
    UPLOADING_CLOUD,
    VERIFYING_CLOUD,
}

internal data class HistoryTransferProgress(
    val phase: HistoryTransferPhase,
    val processed: Int = 0,
    val total: Int? = null,
) {
    val fraction: Float?
        get() = total?.takeIf { it > 0 }?.let { (processed.toFloat() / it).coerceIn(0f, 1f) }
}

internal data class HistoryTransferRange(val from: Long, val until: Long) {
    init {
        require(from in 0 until until && until <= MAX_LISTENING_EPOCH_SECONDS + 1)
    }

    operator fun contains(at: Long) = at >= from && at < until
}

internal enum class HistorySource(val code: Int) { APPLE(1), BRAINZ(2) }
internal data class HistorySourceKey(val source: HistorySource, val account: String, val at: Long, val id: String)
internal data class HistoryPlayKey(val at: Long, val event: String)

internal data class HistoryTransferPlay(
    val event: LocalListeningEvent,
    val sources: List<HistorySourceKey> = emptyList(),
    val fromBrainz: Boolean = false,
    val approvedNew: Boolean = true,
    val fragment: ApplePlaybackFragment? = null,
) {
    val key get() = HistoryPlayKey(event.at, event.event.toHistoryHex())
    val at get() = event.at
    val track get() = event.track
}

internal data class HistoryTransferDecision(val match: HistoryTransferMatch, val existing: HistoryTransferPlay? = null)

internal data class HistoryTransferCounts(
    val toAdd: Int = 0,
    val present: Int = 0,
    val review: Int = 0,
    val skipped: Int = 0,
    val pending: Int = 0,
    val invalid: Int = 0,
    val short: Int = 0,
    val missingArtist: Int = 0,
    val rejected: Int = 0,
    val incomplete: Boolean = false,
) {
    fun count(match: HistoryTransferMatch) = when (match) {
        HistoryTransferMatch.NEW -> copy(toAdd = toAdd + 1)
        HistoryTransferMatch.PRESENT -> copy(present = present + 1)
        HistoryTransferMatch.REVIEW -> copy(review = review + 1)
    }
}

internal const val HISTORY_REVIEW_SECONDS = 5L
internal const val BRAINZ_HISTORY_MIN_TIME = 1_033_430_400L

internal fun historySourceDigest(vararg parts: String): String {
    val key = parts.joinToString("") { "${it.length}:$it" }
    return historyDigest(key)
}

// The footprint cache uses this same digest for the recording key.
internal fun historyDigest(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).copyOf(16).toHistoryHex()

internal fun ByteArray.toHistoryHex(): String = buildString(size * 2) {
    val digits = "0123456789abcdef"
    for (byte in this@toHistoryHex) {
        append(digits[(byte.toInt() and 0xff) ushr 4])
        append(digits[byte.toInt() and 0xf])
    }
}

internal fun String.historyHexBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

internal fun compatibleHistoryTrack(first: LocalListeningEvent, second: LocalListeningEvent): Boolean {
    if (!resemblesHistoryTrack(first, second)) return false
    val a = first.track
    val b = second.track
    if (first.isrc != null && second.isrc != null && first.isrc != second.isrc) return false
    val firstDuration = first.durationMs
    val secondDuration = second.durationMs
    if (firstDuration != null && secondDuration != null &&
        kotlin.math.abs(firstDuration - secondDuration) > maxOf(8_000L, minOf(firstDuration, secondDuration) / 20)
    ) return false
    if (first.isrc != null && first.isrc == second.isrc) return true
    return a.title.normalized() == b.title.normalized() && a.artist.normalized() == b.artist.normalized() &&
        (a.album.isNullOrBlank() || b.album.isNullOrBlank() || a.album.normalized() == b.album.normalized())
}

internal fun resemblesHistoryTrack(first: LocalListeningEvent, second: LocalListeningEvent): Boolean =
    first.isrc != null && first.isrc == second.isrc ||
        first.track.artist.isNotBlank() && first.track.title.isNotBlank() &&
        first.track.artist.normalized() == second.track.artist.normalized() &&
        first.track.title.normalized() == second.track.title.normalized()

internal fun decideHistoryTransfer(
    play: HistoryTransferPlay,
    nearby: List<HistoryTransferPlay>,
    sourcePeers: List<HistoryTransferPlay> = emptyList(),
): HistoryTransferDecision {
    if (sourcePeers.count { it.at == play.at && resemblesHistoryTrack(play.event, it.event) } > 1) {
        return HistoryTransferDecision(HistoryTransferMatch.REVIEW)
    }
    val exact = nearby.filter { it.at == play.at && compatibleHistoryTrack(play.event, it.event) }
    val overlapping = nearby.any {
        it.at == play.at && (it.track.title.isBlank() || it.track.artist.isBlank()) ||
            resemblesHistoryTrack(play.event, it.event)
    }
    if (exact.size == 1) {
        val candidate = exact.single()
        if (nearby.count { resemblesHistoryTrack(play.event, it.event) } == 1 &&
            nearby.none { it.at == play.at && (it.track.title.isBlank() || it.track.artist.isBlank()) }
        ) return HistoryTransferDecision(HistoryTransferMatch.PRESENT, candidate)
    }
    return HistoryTransferDecision(if (overlapping) HistoryTransferMatch.REVIEW else HistoryTransferMatch.NEW)
}

internal fun FootprintListen.asHistoryTransferPlay(accountKey: String): HistoryTransferPlay {
    val key = historyDigest(recordingKey)
    val raw = track
    val duration = raw?.durationMs?.takeIf { it in LOCAL_MIN_DURATION_MS..2_073_600_000L }
    // Local history database validation requires MBID and cover columns to stay null (covers live in covers.db).
    val localTrack = ListeningTrack(raw?.title.orEmpty(), raw?.artist.orEmpty(), raw?.album, durationMs = duration)
    val event = LocalListeningEvent(at, historySourceDigest("listenbrainz", accountKey, key).historyHexBytes(),
        localTrack, null, duration, null)
    val sources = if (recordingKey.startsWith("msid:")) {
        listOf(HistorySourceKey(HistorySource.BRAINZ, accountKey, at, key))
    } else emptyList()
    return HistoryTransferPlay(event, sources, fromBrainz = true)
}

internal fun ListeningRecord.asHistoryTransferPlay(accountKey: String): HistoryTransferPlay =
    toFootprintListen().asHistoryTransferPlay(accountKey)

internal fun LocalListeningEvent.hasTransferMetadata(): Boolean =
    at in 0..MAX_LISTENING_EPOCH_SECONDS && track.title.isNotBlank() && track.artist.isNotBlank() &&
        !isListeningAdvertisement(track.artist) &&
        listOf(track.title, track.artist, track.album.orEmpty()).all {
            it.toByteArray(Charsets.UTF_8).size <= MAX_LISTENING_TEXT_BYTES
        }

/** Keeps large imports and cloud push plans off the UI thread and out of memory. */
internal class HistoryTransferStage(context: Context) : Closeable {
    private val file = File.createTempFile("listening-transfer-", ".db", context.cacheDir)
    private val db = try {
        SQLiteDatabase.openOrCreateDatabase(file, null)
    } catch (failure: Exception) {
        file.delete()
        throw failure
    }

    init {
        try {
            db.execSQL("""CREATE TABLE transfers (
                seq INTEGER PRIMARY KEY, slot INTEGER NOT NULL, at INTEGER NOT NULL, order_at INTEGER NOT NULL,
                event TEXT NOT NULL, data TEXT NOT NULL, UNIQUE (slot, at, event)
            )""")
            db.execSQL("CREATE INDEX transfer_order ON transfers(slot, order_at, seq)")
        } catch (failure: Exception) {
            close()
            throw failure
        }
    }

    fun write(slot: HistoryTransferSlot, block: ((HistoryTransferPlay) -> Boolean) -> Unit) = db.transaction {
        compileStatement("INSERT OR IGNORE INTO transfers(slot, at, order_at, event, data) VALUES (?, ?, ?, ?, ?)").use { insert ->
            block { play ->
                insert.bindLong(1, slot.ordinal.toLong())
                insert.bindLong(2, play.at)
                insert.bindLong(3, play.fragment?.startedMs ?: play.at * 1_000)
                insert.bindString(4, play.key.event)
                insert.bindString(5, play.toTransferJson().toString())
                insert.executeInsert() >= 0
            }
        }
    }

    fun clear(slot: HistoryTransferSlot) {
        db.delete("transfers", "slot = ?", arrayOf(slot.ordinal.toString()))
    }

    fun count(slot: HistoryTransferSlot): Int =
        db.compileStatement("SELECT COUNT(*) FROM transfers WHERE slot = ?").use { stmt ->
            stmt.bindLong(1, slot.ordinal.toLong())
            stmt.simpleQueryForLong().toInt()
        }

    fun duplicateTimes(slot: HistoryTransferSlot): Set<Long> =
        db.rawQuery("SELECT at FROM transfers WHERE slot = ? GROUP BY at HAVING COUNT(*) > 1",
            arrayOf(slot.ordinal.toString())).use { rows ->
            HashSet<Long>().apply { while (rows.moveToNext()) add(rows.getLong(0)) }
        }

    fun visit(slot: HistoryTransferSlot, consume: (HistoryTransferPlay) -> Unit) {
        db.rawQuery("SELECT data FROM transfers WHERE slot = ? ORDER BY order_at, seq",
            arrayOf(slot.ordinal.toString())).use { rows ->
            while (rows.moveToNext()) consume(JSONObject(rows.getString(0)).toTransferPlay())
        }
    }

    fun near(slot: HistoryTransferSlot, at: Long, radius: Long = HISTORY_REVIEW_SECONDS): List<HistoryTransferPlay> =
        db.rawQuery("SELECT data FROM transfers WHERE slot = ? AND at BETWEEN ? AND ?",
            arrayOf(slot.ordinal.toString(), (at - radius).toString(), (at + radius).toString())).use { rows ->
            buildList { while (rows.moveToNext()) add(JSONObject(rows.getString(0)).toTransferPlay()) }
        }

    fun page(after: Long, limit: Int): List<Pair<Long, HistoryTransferPlay>> =
        db.rawQuery("SELECT seq, data FROM transfers WHERE slot = ? AND seq > ? ORDER BY seq LIMIT ?",
            arrayOf(HistoryTransferSlot.PLAN.ordinal.toString(), after.toString(), limit.toString())).use { rows ->
            buildList { while (rows.moveToNext()) add(rows.getLong(0) to JSONObject(rows.getString(1)).toTransferPlay()) }
        }

    override fun close() {
        db.close()
        SQLiteDatabase.deleteDatabase(file)
    }
}

internal fun HistoryTransferPlay.toTransferJson(): JSONObject = JSONObject()
    .put("at", at).put("event", key.event).put("title", track.title).put("artist", track.artist)
    .put("album", track.album).put("recording_mbid", track.recordingMbid)
    .put("release_group_mbid", track.releaseGroupMbid).put("release_mbid", track.releaseMbid)
    .put("cover_release", track.coverReleaseMbid).put("cover_id", track.coverId)
    .put("credits", JSONArray(track.artistCredits.map { JSONObject().put("name", it.name).put("mbid", it.mbid) }))
    .put("duration", event.durationMs).put("listened", event.listenedMs)
    .put("player", event.playerPackage).put("isrc", event.isrc).put("ref", event.providerTrackRef)
    .put("from_brainz", fromBrainz).put("approved_new", approvedNew)
    .put("fragment", fragment?.toJson())
    .put("sources", JSONArray(sources.map {
        JSONObject().put("type", it.source.code).put("account", it.account).put("at", it.at).put("id", it.id)
    }))

internal fun JSONObject.toTransferPlay(): HistoryTransferPlay {
    val coverRelease = transferText("cover_release")
    val coverId = transferLong("cover_id")
    val duration = transferLong("duration")
    val credits = optJSONArray("credits")?.let { array ->
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            ListeningArtist(item.getString("name"), item.transferText("mbid"))
        }
    }.orEmpty()
    val track = ListeningTrack(
        title = getString("title"),
        artist = getString("artist"),
        album = transferText("album"),
        recordingMbid = transferText("recording_mbid"),
        coverUrl = listeningCoverUrl(coverRelease, coverId),
        artistCredits = credits,
        releaseGroupMbid = transferText("release_group_mbid"),
        releaseMbid = transferText("release_mbid"),
        coverReleaseMbid = coverRelease,
        coverId = coverId,
        durationMs = duration,
    )
    return HistoryTransferPlay(
        LocalListeningEvent(getLong("at"), getString("event").historyHexBytes(), track, transferText("player"),
            duration, transferLong("listened"), transferText("isrc"), transferText("ref")),
        getJSONArray("sources").let { keys ->
            List(keys.length()) { index ->
                val key = keys.getJSONObject(index)
                HistorySourceKey(HistorySource.entries.first { it.code == key.getInt("type") },
                    key.getString("account"), key.getLong("at"), key.getString("id"))
            }
        },
        optBoolean("from_brainz"), optBoolean("approved_new", true), optJSONObject("fragment")?.toAppleFragment(),
    )
}

private fun JSONObject.transferText(key: String): String? = optString(key).takeIf { !isNull(key) && it.isNotEmpty() }
internal fun JSONObject.transferLong(key: String): Long? = if (isNull(key)) null else getLong(key)

internal data class HistoryTransferCloudPlan(
    val account: ListenBrainzSecureStore.Account,
    val counts: HistoryTransferCounts,
    val generation: Long,
    val stage: HistoryTransferStage,
) : Closeable {
    val canConfirm get() = counts.toAdd > 0
    override fun close() = stage.close()
}

/** Coordinates direct local imports and local-mirror-backed ListenBrainz transfers. */
internal class ListeningHistoryTransfer(private val context: Context) {
    private val device = LocalListeningHistoryRepository.of(context)
    private val repository = ListeningSyncReadRepository.of(context)
    private val accounts = ListenBrainzSecureStore(context)
    private val pending = ListenBrainzUploads.of(context).pending
    private val api = ListenBrainzApiClient { !OfflineModeManager.isEnabled(context) }

    suspend fun importAppleToDevice(
        files: List<Uri>,
        onProgress: (HistoryTransferProgress) -> Unit = {},
    ): HistoryTransferCounts = withContext(Dispatchers.IO) {
        val job = coroutineContext.job
        val generation = device.captureGeneration
        HistoryTransferStage(context).use { stage ->
            onProgress(HistoryTransferProgress(HistoryTransferPhase.READING_FILES))
            val parsed = readApple(files, stage, job::ensureActive)
            val total = stage.count(HistoryTransferSlot.SOURCE)
            onProgress(HistoryTransferProgress(HistoryTransferPhase.WRITING_LOCAL, 0, total))
            val imported = device.importTransfer(
                stage = stage,
                generation = generation,
                check = job::ensureActive,
                slot = HistoryTransferSlot.SOURCE,
            ) { done, count ->
                onProgress(HistoryTransferProgress(HistoryTransferPhase.WRITING_LOCAL, done, count))
            }
            parsed + imported
        }
    }

    suspend fun importBrainzToDevice(
        account: ListenBrainzSecureStore.Account?,
        networkAvailable: Boolean,
        onProgress: (HistoryTransferProgress) -> Unit = {},
    ): HistoryTransferCounts = withContext(Dispatchers.IO) {
        val job = coroutineContext.job
        val owner = requireConsentAccount(account)
        val user = requireNotNull(owner.userName)
        val online = networkAvailable && !OfflineModeManager.isEnabled(context)
        val generation = device.captureGeneration
        HistoryTransferStage(context).use { stage ->
            onProgress(HistoryTransferProgress(HistoryTransferPhase.SYNCING_CLOUD))
            var preCounts = HistoryTransferCounts()
            val buffer = ArrayList<HistoryTransferPlay>(512)
            fun flush() {
                if (buffer.isEmpty()) return
                stage.write(HistoryTransferSlot.SOURCE) { insert ->
                    for (play in buffer) {
                        if (!play.event.hasTransferMetadata()) {
                            preCounts = preCounts.copy(invalid = preCounts.invalid + 1)
                        } else if (!insert(play)) {
                            preCounts = preCounts.copy(present = preCounts.present + 1)
                        }
                    }
                }
                buffer.clear()
            }
            try {
                repository.footprint.readMirrorForTransfer(
                    account = owner,
                    online = online,
                    requireFreshOnline = false,
                    onPhase = { onProgress(HistoryTransferProgress(it.toTransferPhase())) },
                ) { play ->
                    buffer.add(play)
                    if (buffer.size >= 512) flush()
                }
                flush()
            } catch (failure: ListenBrainzApiClient.RateLimited) {
                throw HistoryTransferFailure(HistoryTransferIssue.RATE_LIMITED)
            }
            val total = stage.count(HistoryTransferSlot.SOURCE)
            onProgress(HistoryTransferProgress(HistoryTransferPhase.WRITING_LOCAL, 0, total))
            pending.withHistoryDelivery {
                val active = requireConsentAccount(owner)
                val ongoing = pending.historyRecords(user)
                var checks = 0
                val imported = device.importTransfer(
                    stage = stage,
                    generation = generation,
                    check = {
                        job.ensureActive()
                        if (checks++ and 127 == 0) requireConsentAccount(active)
                    },
                    beforeCommit = { requireConsentAccount(active) },
                    isPending = { it.overlapsUnconfirmed(ongoing) },
                    slot = HistoryTransferSlot.SOURCE,
                ) { done, count ->
                    onProgress(HistoryTransferProgress(HistoryTransferPhase.WRITING_LOCAL, done, count))
                }
                preCounts + imported
            }
        }
    }

    suspend fun prepareDeviceToBrainz(
        account: ListenBrainzSecureStore.Account?,
        networkAvailable: Boolean,
        onProgress: (HistoryTransferProgress) -> Unit = {},
    ): HistoryTransferCloudPlan {
        var temporary: HistoryTransferStage? = null
        try {
            return withContext(Dispatchers.IO) {
                val job = coroutineContext.job
                val owner = requireOnlineAccount(account, networkAvailable)
                val user = requireNotNull(owner.userName)
                val scope = listeningAccountKey(user)
                if (pending.historyRecords(user).isNotEmpty()) {
                    onProgress(HistoryTransferProgress(HistoryTransferPhase.VERIFYING_CLOUD))
                    reconcilePendingHistory(owner)
                }
                val generation = device.captureGeneration
                val stage = HistoryTransferStage(context).also { temporary = it }
                onProgress(HistoryTransferProgress(HistoryTransferPhase.SYNCING_CLOUD))
                val mirrorBuffer = ArrayList<HistoryTransferPlay>(512)
                fun flushMirror() {
                    if (mirrorBuffer.isEmpty()) return
                    stage.write(HistoryTransferSlot.TARGET) { insert -> mirrorBuffer.forEach { val _ = insert(it) } }
                    mirrorBuffer.clear()
                }
                try {
                    repository.footprint.readMirrorForTransfer(
                        account = owner,
                        online = true,
                        requireFreshOnline = true,
                        onPhase = { onProgress(HistoryTransferProgress(it.toTransferPhase())) },
                    ) { play ->
                        mirrorBuffer.add(play)
                        if (mirrorBuffer.size >= 512) flushMirror()
                    }
                    flushMirror()
                } catch (failure: ListenBrainzApiClient.RateLimited) {
                    throw HistoryTransferFailure(HistoryTransferIssue.RATE_LIMITED)
                }
                onProgress(HistoryTransferProgress(HistoryTransferPhase.MATCHING))
                device.stageTransferSource(stage, job::ensureActive)
                val ongoing = pending.historyRecords(user)
                val live = pending.records(user).filter { it.phase != PendingListenPhase.REJECTED }.map { it.toTransferEvent() }
                val matchedLinks = ArrayList<Pair<HistoryPlayKey, HistorySourceKey>>()
                var counts = HistoryTransferCounts()
                stage.write(HistoryTransferSlot.PLAN) { insert ->
                    stage.visit(HistoryTransferSlot.SOURCE) { play ->
                        job.ensureActive()
                        when {
                            play.isKnownInBrainz(scope) -> counts = counts.copy(present = counts.present + 1)
                            !play.eligibleForBrainz() -> counts = counts.copy(skipped = counts.skipped + 1)
                            play.overlapsPending(ongoing, live) -> counts = counts.copy(pending = counts.pending + 1)
                            else -> {
                                val peers = stage.near(HistoryTransferSlot.SOURCE, play.at, radius = 0)
                                val result = decideHistoryTransfer(play, stage.near(HistoryTransferSlot.TARGET, play.at), peers)
                                counts = counts.count(result.match)
                                when (result.match) {
                                    HistoryTransferMatch.PRESENT ->
                                        result.existing?.sources?.singleOrNull()?.let { matchedLinks.add(play.key to it) }
                                    HistoryTransferMatch.NEW -> {
                                        val _ = insert(play.copy(approvedNew = true))
                                    }
                                    HistoryTransferMatch.REVIEW -> Unit
                                }
                            }
                        }
                    }
                }
                requireOnlineAccount(owner, networkAvailable)
                if (matchedLinks.isNotEmpty()) device.rememberTransferSources(matchedLinks)
                if (generation != device.captureGeneration) throw HistoryTransferFailure(HistoryTransferIssue.CHANGED)
                HistoryTransferCloudPlan(owner, counts, generation, stage)
            }
        } catch (failure: Exception) {
            temporary?.close()
            throw failure
        }
    }

    suspend fun confirmDeviceToBrainz(
        plan: HistoryTransferCloudPlan,
        networkAvailable: Boolean,
        onProgress: (HistoryTransferProgress) -> Unit = {},
    ): HistoryTransferCounts = withContext(Dispatchers.IO) {
        val job = coroutineContext.job
        val account = requireOnlineAccount(plan.account, networkAvailable)
        val base = plan.counts.copy(toAdd = 0)
        push(plan, account, networkAvailable, base, job, onProgress)
    }

    private suspend fun reconcilePendingHistory(account: ListenBrainzSecureStore.Account) {
        val user = requireNotNull(account.userName)
        pending.withHistoryDelivery {
            val earlier = pending.historyRecords(user)
            if (earlier.isNotEmpty()) confirmCloudClusters(account, earlier)
        }
    }

    private suspend fun push(
        plan: HistoryTransferCloudPlan,
        account: ListenBrainzSecureStore.Account,
        networkAvailable: Boolean,
        initial: HistoryTransferCounts,
        job: Job,
        onProgress: (HistoryTransferProgress) -> Unit,
    ): HistoryTransferCounts {
        val user = requireNotNull(account.userName)
        val scope = listeningAccountKey(user)
        val totalPlanned = plan.stage.count(HistoryTransferSlot.PLAN)
        var processed = 0
        var report = initial
        val acceptedAll = ArrayList<HistoryTransferPlay>()
        var timedOutBatch: List<HistoryTransferPlay>? = null
        var after = 0L
        var stoppedEarly = false
        var batchRateLimitRetries = 0

        onProgress(HistoryTransferProgress(HistoryTransferPhase.UPLOADING_CLOUD, 0, totalPlanned))
        while (true) {
            job.ensureActive()
            requireOnlineAccount(account, networkAvailable)
            val page = plan.stage.page(after, HISTORY_SEND_LIMIT)
            if (page.isEmpty()) break

            val batchResult = pending.withHistoryDelivery {
                requireOnlineAccount(account, networkAvailable)
                val local = device.activeTransferPlays(page.map { it.second }, plan.generation).associateBy { it.key }
                val ongoing = pending.historyRecords(user)
                val live = pending.records(user).filter { it.phase != PendingListenPhase.REJECTED }.map { it.toTransferEvent() }
                val outgoing = ArrayList<HistoryTransferPlay>(page.size)
                var tally = HistoryTransferCounts()
                for ((_, saved) in page) {
                    val play = local[saved.key]
                    when {
                        play == null -> tally = tally.copy(skipped = tally.skipped + 1)
                        play.isKnownInBrainz(scope) -> tally = tally.copy(present = tally.present + 1)
                        !play.eligibleForBrainz() -> tally = tally.copy(skipped = tally.skipped + 1)
                        play.overlapsPending(ongoing, live) -> tally = tally.copy(pending = tally.pending + 1)
                        else -> outgoing.add(play)
                    }
                }
                if (outgoing.isEmpty()) return@withHistoryDelivery BatchSendResult(tally)
                val journal = (ongoing + outgoing).distinctBy { it.key }.sortedBy { it.at }
                pending.saveHistory(user, journal)
                val failure = api.submitHistory(account.token, outgoing) {
                    if (!accountAllowed(account) || !job.isActive) false
                    else runCatching {
                        val stillPresent = device.activeTransferPlays(outgoing, plan.generation)
                        val newlyPending = pending.records(user).filter { it.phase != PendingListenPhase.REJECTED }
                        stillPresent.size == outgoing.size && stillPresent.none { play ->
                            play.isKnownInBrainz(scope) || !play.eligibleForBrainz() ||
                                newlyPending.any { resemblesNear(play, it.toTransferEvent()) }
                        }
                    }.getOrDefault(false)
                }.exceptionOrNull()
                when {
                    failure == null -> {
                        acceptedAll.addAll(outgoing)
                        BatchSendResult(tally.copy(toAdd = outgoing.size))
                    }
                    failure is ListenBrainzApiClient.RateLimited -> {
                        pending.saveHistory(user, ongoing)
                        BatchSendResult(HistoryTransferCounts(), rateLimitWaitSeconds = failure.retryAfterSeconds)
                    }
                    failure is ListenBrainzApiClient.RequestBlocked -> {
                        pending.saveHistory(user, ongoing)
                        BatchSendResult(HistoryTransferCounts(), requestBlocked = true)
                    }
                    failure is ListenBrainzApiClient.HttpFailure && failure.status in DEFINITE_REJECTIONS -> {
                        pending.saveHistory(user, ongoing)
                        BatchSendResult(tally.copy(rejected = outgoing.size))
                    }
                    else -> {
                        timedOutBatch = outgoing
                        BatchSendResult(tally)
                    }
                }
            }
            val rateLimitWait = batchResult.rateLimitWaitSeconds
            if (rateLimitWait != null) {
                if (rateLimitWait in 1L..MAX_TRANSFER_RATE_LIMIT_WAIT_SECONDS &&
                    batchRateLimitRetries < MAX_RATE_LIMIT_RETRIES
                ) {
                    batchRateLimitRetries++
                    delay(rateLimitWait * 1_000L)
                    job.ensureActive()
                    continue
                }
                if (acceptedAll.isEmpty()) throw HistoryTransferFailure(HistoryTransferIssue.RATE_LIMITED)
                stoppedEarly = true
                break
            }
            if (batchResult.requestBlocked) {
                job.ensureActive()
                requireOnlineAccount(account, networkAvailable)
                stoppedEarly = true
                break
            }
            after = page.last().first
            batchRateLimitRetries = 0
            report += batchResult.tally
            if (timedOutBatch != null || batchResult.tally.rejected > 0) {
                if (batchResult.tally.rejected > 0 || plan.stage.page(after, 1).isNotEmpty()) {
                    stoppedEarly = true
                }
                break
            }
            processed = (processed + page.size).coerceAtMost(totalPlanned)
            onProgress(HistoryTransferProgress(HistoryTransferPhase.UPLOADING_CLOUD, processed, totalPlanned))
        }

        val toVerify = buildList {
            timedOutBatch?.let(::addAll)
            addAll(acceptedAll)
        }
        if (toVerify.isNotEmpty()) {
            onProgress(HistoryTransferProgress(HistoryTransferPhase.VERIFYING_CLOUD))
            pending.withHistoryDelivery {
                var remaining = toVerify
                repeat(2) { pass ->
                    if (remaining.isEmpty() || !accountAllowed(account)) return@repeat
                    delay(if (pass == 0) 1_200L else 2_000L)
                    confirmCloudClusters(account, remaining)
                    val unresolved = pending.historyRecords(user).mapTo(HashSet()) { it.key }
                    remaining = remaining.filter { it.key in unresolved }
                }
                val timedOut = timedOutBatch
                if (timedOut != null) {
                    val unresolved = pending.historyRecords(user).mapTo(HashSet()) { it.key }
                    val confirmedFromTimeout = timedOut.count { it.key !in unresolved }
                    val unconfirmedTimeout = timedOut.size - confirmedFromTimeout
                    report = report.copy(
                        toAdd = report.toAdd + confirmedFromTimeout,
                        pending = report.pending + unconfirmedTimeout,
                        incomplete = report.incomplete || stoppedEarly || unconfirmedTimeout > 0,
                    )
                } else if (stoppedEarly) {
                    report = report.copy(incomplete = true)
                }
            }
        } else if (stoppedEarly) {
            report = report.copy(incomplete = true)
        }
        return report
    }

    private suspend fun confirmCloudClusters(account: ListenBrainzSecureStore.Account, plays: List<HistoryTransferPlay>): Int {
        if (plays.isEmpty()) return 0
        val sorted = plays.sortedBy { it.at }
        var confirmed = 0
        var index = 0
        var clusters = 0
        while (index < sorted.size && clusters < MAX_CONFIRM_CLUSTERS && accountAllowed(account)) {
            val start = sorted[index].at
            val cluster = ArrayList<HistoryTransferPlay>()
            while (index < sorted.size && cluster.size < HISTORY_SEND_LIMIT &&
                sorted[index].at - start <= CONFIRM_CLUSTER_SPAN
            ) {
                cluster.add(sorted[index])
                index++
            }
            confirmed += confirmCloudRows(account, cluster)
            clusters++
        }
        return confirmed
    }

    private suspend fun confirmCloudRows(account: ListenBrainzSecureStore.Account, plays: List<HistoryTransferPlay>): Int {
        val user = requireNotNull(account.userName)
        val scope = listeningAccountKey(user)
        val range = HistoryTransferRange(plays.minOf { it.at }, plays.maxOf { it.at } + 1)
        val rows = readCloudWindow(account, range) ?: return 0
        val confirmed = historyReceipts(plays, rows, scope)
        if (confirmed.isEmpty()) return 0
        if (!accountAllowed(account)) return 0
        device.rememberTransferSources(confirmed.map { (play, record) ->
            play.key to record.asHistoryTransferPlay(scope).sources.single()
        })
        if (!repository.confirmSubmittedListens(account, confirmed.map { it.second })) return 0
        val keys = confirmed.mapTo(HashSet()) { it.first.key }
        pending.saveHistory(user, pending.historyRecords(user).filterNot { it.key in keys })
        return confirmed.size
    }

    private suspend fun readCloudWindow(account: ListenBrainzSecureStore.Account, range: HistoryTransferRange): List<ListeningRecord>? {
        if (!accountAllowed(account)) return null
        repeat(2) { attempt ->
            val rows = ArrayList<ListeningRecord>()
            try {
                val complete = api.visitHistoryRange(account.token, requireNotNull(account.userName), range.from, range.until,
                    { accountAllowed(account) }, rows::addAll)
                return rows.takeIf { complete }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (limited: ListenBrainzApiClient.RateLimited) {
                if (attempt == 0 && limited.retryAfterSeconds in 1L..15L) {
                    delay(limited.retryAfterSeconds * 1_000L)
                } else {
                    return null
                }
            } catch (_: Exception) {
                return null
            }
        }
        return null
    }

    private fun accountAllowed(account: ListenBrainzSecureStore.Account): Boolean =
        !OfflineModeManager.isEnabled(context) && accounts.getAccount() == account &&
            accounts.historyConsent(account) == ListeningHistoryConsent.ALLOWED

    private fun requireConsentAccount(account: ListenBrainzSecureStore.Account?): ListenBrainzSecureStore.Account {
        if (account?.userName == null || accounts.getAccount() != account) throw HistoryTransferFailure(HistoryTransferIssue.ACCOUNT)
        if (accounts.historyConsent(account) != ListeningHistoryConsent.ALLOWED) {
            throw HistoryTransferFailure(HistoryTransferIssue.CONSENT)
        }
        return account
    }

    private fun requireOnlineAccount(
        account: ListenBrainzSecureStore.Account?,
        networkAvailable: Boolean,
    ): ListenBrainzSecureStore.Account {
        val verified = requireConsentAccount(account)
        if (!networkAvailable || OfflineModeManager.isEnabled(context)) {
            throw HistoryTransferFailure(HistoryTransferIssue.OFFLINE)
        }
        return verified
    }

    private fun readApple(
        files: List<Uri>,
        stage: HistoryTransferStage,
        check: () -> Unit,
    ): HistoryTransferCounts {
        if (files.isEmpty()) throw HistoryTransferFailure(HistoryTransferIssue.FORMAT)
        val distinctFiles = files.distinct()
        val importer = AppleMusicHistoryImporter()
        for (uri in distinctFiles) {
            appleStream(uri).use { importer.importMetadataStream(it, check) }
        }
        var activityTables = 0
        var counts = HistoryTransferCounts()
        stage.write(HistoryTransferSlot.FRAGMENTS) { insert ->
            for (uri in distinctFiles) {
                appleStream(uri).use { stream ->
                    val (tables, tableCounts) = importer.importActivityStream(stream, check, insert)
                    activityTables += tables
                    counts += tableCounts
                }
            }
        }
        if (activityTables == 0) throw HistoryTransferFailure(HistoryTransferIssue.FORMAT)
        stage.write(HistoryTransferSlot.SOURCE) { insert ->
            fun finish(play: HistoryTransferPlay) {
                if (qualifiesListening(requireNotNull(play.event.durationMs), requireNotNull(play.event.listenedMs))) {
                    val _ = insert(play.copy(fragment = null))
                } else counts = counts.copy(short = counts.short + 1)
            }
            var previous: HistoryTransferPlay? = null
            stage.visit(HistoryTransferSlot.FRAGMENTS) { next ->
                check()
                val last = previous
                val combined = last?.let { mergeAppleFragments(it, next) }
                if (combined == null && last != null) finish(last)
                previous = combined ?: next
            }
            previous?.let(::finish)
        }
        stage.clear(HistoryTransferSlot.FRAGMENTS)
        return counts
    }

    private fun appleStream(uri: Uri): InputStream = context.contentResolver.openInputStream(uri)
        ?: throw HistoryTransferFailure(HistoryTransferIssue.FORMAT)
}

private fun FootprintPhase.toTransferPhase(): HistoryTransferPhase = when (this) {
    FootprintPhase.READING, FootprintPhase.IMPORTING -> HistoryTransferPhase.SYNCING_CLOUD
    FootprintPhase.EXPORTING -> HistoryTransferPhase.EXPORTING_CLOUD
    FootprintPhase.DOWNLOADING -> HistoryTransferPhase.DOWNLOADING_CLOUD
}

private fun HistoryTransferPlay.isKnownInBrainz(account: String) =
    sources.any { it.source == HistorySource.BRAINZ && it.account == account }

internal fun HistoryTransferPlay.eligibleForBrainz(): Boolean =
    !fromBrainz && at >= BRAINZ_HISTORY_MIN_TIME && event.hasTransferMetadata() && (
        event.durationMs?.takeIf { it in LOCAL_MIN_DURATION_MS..2_073_600_000L }
            ?.let { duration -> event.listenedMs?.let { qualifiesListening(duration, it) } } == true ||
            (event.playerPackage != null && event.durationMs == null && event.listenedMs == null)
        )

private fun resemblesNear(play: HistoryTransferPlay, event: LocalListeningEvent) =
    kotlin.math.abs(play.at - event.at) <= HISTORY_REVIEW_SECONDS && resemblesHistoryTrack(play.event, event)

private fun HistoryTransferPlay.overlapsUnconfirmed(pending: List<HistoryTransferPlay>) =
    pending.any { it.at == at || resemblesNear(this, it.event) }

private fun HistoryTransferPlay.overlapsPending(pending: List<HistoryTransferPlay>, live: List<LocalListeningEvent>) =
    overlapsUnconfirmed(pending) || live.any { resemblesNear(this, it) }

internal fun historyReceipts(
    attempted: List<HistoryTransferPlay>,
    rows: List<ListeningRecord>,
    scope: String,
): List<Pair<HistoryTransferPlay, ListeningRecord>> {
    val received = rows.filter { it.recordingMsid != null }.groupBy { it.listenedAt }
    return attempted.mapNotNull { play ->
        val match = received[play.at]?.singleOrNull {
            it.track.title.normalized() == play.track.title.normalized() &&
                it.track.artist.normalized() == play.track.artist.normalized() &&
                it.track.album.orEmpty().normalized() == play.track.album.orEmpty().normalized() &&
                it.asHistoryTransferPlay(scope).sources.size == 1
        }
        match?.let { play to it }
    }.groupBy { it.second.key }.values.mapNotNull { it.singleOrNull() }
}

private operator fun HistoryTransferCounts.plus(other: HistoryTransferCounts) =
    HistoryTransferCounts(toAdd + other.toAdd, present + other.present, review + other.review,
        skipped + other.skipped, pending + other.pending, invalid + other.invalid, short + other.short,
        missingArtist + other.missingArtist, rejected + other.rejected, incomplete || other.incomplete)

private data class BatchSendResult(
    val tally: HistoryTransferCounts,
    val rateLimitWaitSeconds: Long? = null,
    val requestBlocked: Boolean = false,
)

private const val HISTORY_SEND_LIMIT = 200
private const val CONFIRM_CLUSTER_SPAN = 14 * 86_400L
private const val MAX_CONFIRM_CLUSTERS = 100
private const val MAX_RATE_LIMIT_RETRIES = 2
private const val MAX_TRANSFER_RATE_LIMIT_WAIT_SECONDS = 60L
private val DEFINITE_REJECTIONS = setOf(400, 401, 403, 413, 422)
