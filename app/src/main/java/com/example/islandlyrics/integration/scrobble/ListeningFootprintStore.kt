package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.core.database.sqlite.transaction
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.integration.listenbrainz.toFootprintListen
import java.io.File
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.ReentrantReadWriteLock
import java.util.zip.ZipFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okio.buffer
import okio.source
import org.json.JSONArray
import org.json.JSONObject

internal data class FootprintExportRequest(
    val from: Long?,
    val to: Long?,
    val freshSince: Long,
    val id: Long? = null,
    val checkAfter: Long = 0,
    val pollSeconds: Long = 30,
    val paused: Boolean = false,
)

internal data class StoredFootprint(
    val coveredThrough: Long,
    val syncedAt: Long,
    val stats: FootprintStats,
    val revision: Long? = null,
    val memories: Map<Int, FootprintMemoryTracks> = emptyMap(),
)

internal data class StoredArtistMap(
    val value: FootprintArtistMap?,
    val checkedAt: Long,
    val notReady: Boolean = false,
)

internal sealed interface ListeningHistoryScope {
    data object Device : ListeningHistoryScope
    data class ListenBrainz(val user: String) : ListeningHistoryScope
}

internal class ListeningFootprintStore private constructor(private val context: Context) {
    private val root = File(context.noBackupFilesDir, "listening_sync")
    private val locks = ConcurrentHashMap<ListeningHistoryScope, Any>()
    private val deviceLock = ReentrantReadWriteLock()
    private val mutableLocalRevision = MutableStateFlow(0L)
    val localRevision = mutableLocalRevision.asStateFlow()
    private val captureGeneration = AtomicLong()
    // An imported row keeps its own key. Retain just the last merge for a repeated capture call.
    private var lastMergedCapture: Pair<HistoryPlayKey, HistoryPlayKey>? = null
    val localCaptureGeneration: Long get() = captureGeneration.get()

    private inline fun <T> locked(scope: ListeningHistoryScope, block: () -> T): T =
        synchronized(locks.computeIfAbsent(scope) { Any() }, block)

    private inline fun <T> readDeviceLocked(block: () -> T): T {
        val lock = deviceLock.readLock()
        lock.lock()
        return try {
            block()
        } finally {
            lock.unlock()
        }
    }

    private inline fun <T> writeDeviceLocked(block: () -> T): T {
        val lock = deviceLock.writeLock()
        lock.lock()
        return try {
            block()
        } finally {
            lock.unlock()
        }
    }

    private inline fun <T> account(user: String, block: () -> T): T =
        locked(ListeningHistoryScope.ListenBrainz(user), block)

    fun history(user: String, calendar: FootprintCalendar, checkActive: () -> Unit): StoredFootprint? = account(user) {
        if (!file(user).isFile) return null
        database(user).use { db ->
            val covered = db.meta("covered")?.toLong() ?: return@use null
            val synced = requireNotNull(db.meta("synced")).toLong()
            val stats = db.cachedStats(calendar) ?: db.aggregate(calendar, checkActive).also {
                checkActive()
                db.meta("summary", it.toJson().toString())
            }
            db.storedHistory(covered, synced, stats)
        }
    }

    fun <T> readLocal(user: String, read: SQLiteDatabase.(Long) -> T): T? = account(user) {
        if (!file(user).isFile) return null
        database(user).use { db ->
            if (db.version != HISTORY_VERSION) null else db.read(requireNotNull(db.meta("history_revision")).toLong())
        }
    }

    fun pending(user: String): FootprintExportRequest? = account(user) {
        if (!file(user).isFile) return null
        database(user).use { db ->
            db.meta("export")?.let { value ->
                val json = JSONObject(value)
                FootprintExportRequest(
                    json.optionalLong("from"),
                    json.optionalLong("to"),
                    json.getLong("fresh_since"),
                    json.optionalLong("id"),
                    json.getLong("check_after"),
                    json.getLong("poll"),
                    json.getBoolean("paused"),
                )
            }
        }
    }

    fun savePending(user: String, request: FootprintExportRequest) = account(user) {
        database(user).use { db ->
            db.meta("export", JSONObject().put("fresh_since", request.freshSince)
                .put("from", request.from).put("to", request.to).put("id", request.id)
                .put("check_after", request.checkAfter).put("poll", request.pollSeconds)
                .put("paused", request.paused).toString())
        }
    }

    fun artistMap(user: String, range: FootprintRange): StoredArtistMap? = account(user) {
        if (!file(user).isFile) return null
        database(user).use { db ->
            db.meta("map_${range.name}")?.let { value ->
                val json = JSONObject(value)
                val map = json.optJSONObject("data")?.let { data ->
                    val rows = data.getJSONArray("regions")
                    FootprintArtistMap(data.getLong("from"), data.getLong("to"), List(rows.length()) { i ->
                        val row = rows.getJSONObject(i)
                        FootprintRegion(if (row.isNull("code")) null else row.getString("code"), row.getLong("count"))
                    })
                }
                StoredArtistMap(map, json.getLong("checked"), json.getBoolean("waiting"))
            }
        }
    }

    fun saveArtistMap(user: String, range: FootprintRange, entry: StoredArtistMap) = account(user) {
        val map = entry.value?.let { value ->
            JSONObject().put("from", value.from).put("to", value.to)
                .put("regions", JSONArray(value.regions.map { region ->
                    JSONObject().put("code", region.code).put("count", region.count)
                }))
        }
        database(user).use { db ->
            db.meta("map_${range.name}", JSONObject().put("data", map).put("checked", entry.checkedAt)
                .put("waiting", entry.notReady).toString())
        }
    }

    fun newArchive(user: String): File = account(user) {
        File.createTempFile("export-", ".zip", accountDirectory(user).apply { check(isDirectory || mkdirs()) })
    }

    fun removeArchives(user: String) = account(user) {
        accountDirectory(user).listFiles()?.filter { it.name.startsWith("export-") && it.extension == "zip" }
            ?.forEach { check(it.delete() || !it.exists()) }
    }

    fun delete(user: String) = account(user) {
        val directory = accountDirectory(user)
        check(!directory.exists() || directory.deleteRecursively())
    }

    fun replace(
        user: String,
        from: Long?,
        coveredThrough: Long,
        syncedAt: Long,
        calendar: FootprintCalendar,
        checkActive: () -> Unit,
        read: ((FootprintListen) -> Unit) -> Unit,
    ): StoredFootprint = account(user) {
        database(user).use { db ->
            db.transaction {
                if (version != HISTORY_VERSION) {
                    check(from == null && version < HISTORY_VERSION)
                    createListeningHistory()
                    version = HISTORY_VERSION
                    execSQL("DROP TABLE IF EXISTS listens")
                }
                val cached = from?.let { cachedStats(calendar) }
                val before = if (cached != null) aggregate(calendar, checkActive, from, coveredThrough) else null
                replaceListeningHistory(from, coveredThrough, checkActive, read)
                val stats = if (cached == null || before == null) aggregate(calendar, checkActive)
                    else cached.replacing(before, aggregate(calendar, checkActive, from, coveredThrough))
                meta("covered", coveredThrough.toString())
                meta("synced", syncedAt.toString())
                saveStats(stats)
                delete("metadata", "name = 'export'", null)
                storedHistory(coveredThrough, syncedAt, stats).also { checkActive() }
            }
        }
    }

    fun appendConfirmed(user: String, listens: List<FootprintListen>, calendar: FootprintCalendar): StoredFootprint? = account(user) {
        if (!file(user).isFile) return@account null
        database(user).use { db ->
            if (db.version != HISTORY_VERSION) return@use null
            val covered = db.meta("covered")?.toLong() ?: return@use null
            val synced = db.meta("synced")?.toLong() ?: return@use null
            db.transaction {
                val cached = cachedStats(calendar)
                val first = listens.minOf(FootprintListen::at)
                val last = listens.maxOf(FootprintListen::at)
                val before = cached?.let { aggregate(calendar, {}, first, last) }
                val inserted = appendConfirmedListens(listens)
                val stats = when {
                    cached == null -> aggregate(calendar, {})
                    !inserted -> cached
                    else -> cached.replacing(requireNotNull(before), aggregate(calendar, {}, first, last))
                }
                if (inserted) saveStats(stats)
                storedHistory(covered, synced, stats)
            }
        }
    }

    private fun currentLocalConfig(): LocalCanonicalConfig {
        val prefs = AppPreferences.localListening(context)
        return LocalCanonicalConfig(
            autoNormalize = AppPreferences.isLocalListeningAutoNormalizeEnabled(prefs),
            splitArtists = AppPreferences.isLocalListeningSplitArtistsEnabled(prefs),
        )
    }

    fun <T> readDevice(read: (SQLiteDatabase?, Long) -> T): T {
        val initial: DeviceReadResult<T> = readDeviceLocked {
            val revision = localRevision.value
            if (!deviceFile.isFile) {
                DeviceReadResult.Value(read(null, revision))
            } else {
                openListeningDatabaseReadOnly(deviceFile).use { db ->
                    if (db.version == LOCAL_HISTORY_VERSION &&
                        db.pragmaNumber("application_id") == ListeningDatabaseKind.HISTORY.appId.toLong()
                    ) {
                        DeviceReadResult.Value(read(db, revision))
                    } else {
                        DeviceReadResult.NeedsMigration
                    }
                }
            }
        }
        if (initial is DeviceReadResult.Value) return initial.value
        writeDeviceLocked {
            if (deviceFile.isFile) openLocalHistory(deviceFile, currentLocalConfig()).close()
        }
        return readDeviceLocked {
            val revision = localRevision.value
            if (!deviceFile.isFile) read(null, revision)
            else openListeningDatabaseReadOnly(deviceFile).use { read(it, revision) }
        }
    }

    fun deviceFootprint(calendar: FootprintCalendar, checkActive: () -> Unit): StoredFootprint? {
        val lookup = readDevice { db, revision ->
            db ?: return@readDevice DeviceFootprintLookup.Empty
            val latest = db.rawQuery("SELECT MAX(at) FROM history_plays", null).use {
                if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null
            } ?: return@readDevice DeviceFootprintLookup.Empty
            val stats = db.cachedStats(calendar) ?: return@readDevice DeviceFootprintLookup.NeedsStats
            DeviceFootprintLookup.Ready(StoredFootprint(latest, latest, stats, revision, db.listeningMemoryTracks(stats)))
        }
        return when (lookup) {
            DeviceFootprintLookup.Empty -> null
            is DeviceFootprintLookup.Ready -> lookup.value
            DeviceFootprintLookup.NeedsStats -> writeDeviceLocked {
                val revision = localRevision.value
                if (!deviceFile.isFile) return@writeDeviceLocked null
                openLocalHistory(deviceFile, currentLocalConfig()).use { db ->
                    val latest = db.rawQuery("SELECT MAX(at) FROM history_plays", null).use {
                        if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else return@writeDeviceLocked null
                    }
                    val stats = db.cachedStats(calendar) ?: db.aggregate(calendar, checkActive).also {
                        db.meta("summary", it.toJson().toString())
                    }
                    StoredFootprint(latest, latest, stats, revision, db.listeningMemoryTracks(stats))
                }
            }
        }
    }

    fun appendDevice(
        event: LocalListeningEvent,
        generation: Long,
        calendar: FootprintCalendar,
        config: LocalCanonicalConfig = currentLocalConfig(),
        allowed: () -> Boolean,
    ): Boolean = captureDevice(event, generation, calendar, config, allowed)?.changed == true

    fun captureDevice(
        event: LocalListeningEvent,
        generation: Long,
        calendar: FootprintCalendar,
        config: LocalCanonicalConfig = currentLocalConfig(),
        allowed: () -> Boolean,
    ): LocalCapture? = writeDeviceLocked {
        if (generation != localCaptureGeneration || !allowed()) return@writeDeviceLocked null
        val key = HistoryTransferPlay(event).key
        val merged = lastMergedCapture?.takeIf { it.first == key }?.second
        var capture: LocalCapture? = null
        mutateDevice(event.at, calendar, config) {
            capture = captureLocalListen(event, config, key, merged)
            capture?.changed == true
        }
        // Only expose a key after the transaction has committed.
        capture?.also { if (it.key != key && it.changed) lastMergedCapture = key to it.key }
    }

    fun updateDeviceEvidence(
        key: HistoryPlayKey,
        player: String,
        listenedMs: Long,
        generation: Long,
        allowed: () -> Boolean,
    ): Boolean = writeDeviceLocked {
        if (generation != localCaptureGeneration || !deviceFile.isFile || !allowed()) return@writeDeviceLocked false
        // Evidence alone does not change listening counts, groups or chart aggregates.
        val changed = openLocalHistory(deviceFile, currentLocalConfig()).use { db ->
            db.updateLocalEvidence(key, player, listenedMs)
        }
        if (changed) mutableLocalRevision.value++
        changed
    }

    fun importDevice(
        stage: HistoryTransferStage,
        generation: Long,
        calendar: FootprintCalendar,
        config: LocalCanonicalConfig,
        checkActive: () -> Unit,
        beforeCommit: () -> Unit,
        isPending: (HistoryTransferPlay) -> Boolean,
        slot: HistoryTransferSlot = HistoryTransferSlot.PLAN,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): HistoryTransferCounts = writeDeviceLocked {
        checkActive()
        if (generation != localCaptureGeneration) throw HistoryTransferFailure(HistoryTransferIssue.CHANGED)
        val result = openLocalHistory(deviceFile, config).use { db ->
            db.transaction {
                val counts = applyHistoryTransfer(stage, config, checkActive, isPending, slot, onProgress)
                if (counts.toAdd > 0) saveStats(aggregate(calendar, checkActive))
                checkActive()
                beforeCommit()
                counts
            }
        }
        if (result.toAdd > 0) mutableLocalRevision.value++
        result
    }

    fun rememberHistorySources(pairs: List<Pair<HistoryPlayKey, HistorySourceKey>>) = writeDeviceLocked {
        if (!deviceFile.isFile || pairs.isEmpty()) return@writeDeviceLocked
        openLocalHistory(deviceFile, currentLocalConfig()).use { db ->
            db.transaction {
                for ((local, source) in pairs) {
                    if (readTransferPlay(local) != null) linkHistorySource(source, local, createdPlay = false)
                }
            }
        }
    }

    fun deleteDevice(at: Long, event: String, calendar: FootprintCalendar): Boolean = writeDeviceLocked {
        if (!deviceFile.isFile) return@writeDeviceLocked false
        mutateDevice(at, calendar) { deleteLocalListen(at, event) }
    }

    fun mutateDeviceRules(
        calendar: FootprintCalendar,
        config: LocalCanonicalConfig = currentLocalConfig(),
        rebuildAll: Boolean = true,
        mutate: SQLiteDatabase.() -> Boolean,
    ): Boolean = writeDeviceLocked {
        if (!deviceFile.isFile && !rebuildAll) return@writeDeviceLocked false
        val changed = openLocalHistory(deviceFile, config).use { db ->
            db.transaction {
                if (!mutate()) return@transaction false
                if (rebuildAll) {
                    rebuildLocalCanonical(config)
                    rebuildLocalRuns {}
                }
                val stats = cachedStats(calendar) ?: aggregate(calendar, {})
                saveStats(stats)
                true
            }
        }
        if (changed) mutableLocalRevision.value++
        changed
    }

    fun rebuildDeviceCanonical(
        calendar: FootprintCalendar,
        config: LocalCanonicalConfig = currentLocalConfig(),
    ) = writeDeviceLocked {
        if (!deviceFile.isFile) return@writeDeviceLocked
        openLocalHistory(deviceFile, config).use { db ->
            db.transaction {
                rebuildLocalCanonical(config)
                rebuildLocalRuns {}
                val stats = cachedStats(calendar) ?: aggregate(calendar, {})
                saveStats(stats)
            }
        }
        mutableLocalRevision.value++
    }

    private fun mutateDevice(
        at: Long,
        calendar: FootprintCalendar,
        config: LocalCanonicalConfig = currentLocalConfig(),
        mutate: SQLiteDatabase.() -> Boolean,
    ): Boolean = writeDeviceLocked {
        val changed = openLocalHistory(deviceFile, config).use { db ->
            db.transaction {
                val cached = cachedStats(calendar)
                val before = cached?.let { aggregate(calendar, {}, at, at) }
                if (!mutate()) return@transaction false
                val stats = if (cached == null || before == null) aggregate(calendar, {})
                    else cached.replacing(before, aggregate(calendar, {}, at, at))
                saveStats(stats)
                true
            }
        }
        if (changed) mutableLocalRevision.value++
        changed
    }

    fun clearDevice(keepMergeRules: Boolean = false): Long = writeDeviceLocked {
        if (keepMergeRules && deviceFile.isFile) {
            openLocalHistory(deviceFile, currentLocalConfig()).use { db ->
                db.transaction { clearLocalPlaysKeepingRules() }
                db.execSQL("VACUUM")
            }
        } else {
            deleteListeningDatabase(deviceFile)
        }
        lastMergedCapture = null
        captureGeneration.incrementAndGet()
        (++mutableLocalRevision.value)
    }

    fun snapshotDevice(destination: File): Long = writeDeviceLocked {
        if (!deviceFile.isFile) {
            return@writeDeviceLocked openLocalHistory(destination, currentLocalConfig()).use { 0L }
        }
        openLocalHistory(deviceFile, currentLocalConfig()).use {
            it.writeListeningSnapshot(destination)
            it.listeningTotalCount()
        }
    }

    fun mergeDevice(
        source: File,
        calendar: FootprintCalendar,
        checkActive: () -> Unit,
        config: LocalCanonicalConfig = currentLocalConfig(),
    ): Long = writeDeviceLocked {
        var sourceHasRules = false
        val added = openLocalHistory(deviceFile, config).use { db ->
            openListeningDatabaseReadOnly(source).use { incoming ->
                sourceHasRules = incoming.hasLocalMergeSchema() && incoming.rawQuery(
                    "SELECT EXISTS(SELECT 1 FROM local_merge_groups) OR EXISTS(SELECT 1 FROM local_merge_exclusions)",
                    null,
                ).use { c -> c.moveToFirst() && c.getLong(0) != 0L }
                db.transaction {
                    mergeLocalListens(incoming, checkActive, config).also {
                        if (it > 0 || sourceHasRules) saveStats(aggregate(calendar, checkActive))
                        checkActive()
                    }
                }
            }
        }
        if (added > 0L || sourceHasRules) mutableLocalRevision.value++
        added
    }

    fun replaceDevice(
        source: File,
        calendar: FootprintCalendar,
        checkActive: () -> Unit,
        config: LocalCanonicalConfig = currentLocalConfig(),
    ): Long {
        // Rebuild derived values on the validated temporary copy before swapping the live file.
        val count = openLocalHistory(source, config).use { db ->
            db.transaction {
                rebuildLocalCanonical(config, checkActive)
                rebuildLocalRuns(checkActive)
                saveStats(aggregate(calendar, checkActive))
                listeningTotalCount()
            }
        }
        return writeDeviceLocked {
            checkActive()
            replaceListeningDatabase(
                deviceFile,
                source,
                { rollback ->
                    try {
                        snapshotDeviceFile(rollback)
                    } catch (_: SQLiteException) {
                        rollback.delete()
                    } catch (_: IllegalStateException) {
                        rollback.delete()
                    }
                },
            ) {
                openLocalHistory(deviceFile, config).use { check(it.listeningTotalCount() == count) }
            }
            lastMergedCapture = null
            captureGeneration.incrementAndGet()
            mutableLocalRevision.value++
            count
        }
    }

    private fun snapshotDeviceFile(rollback: File) =
        openLocalHistory(deviceFile, currentLocalConfig()).use { it.writeListeningSnapshot(rollback) }

    private fun SQLiteDatabase.saveStats(stats: FootprintStats) {
        meta("summary", stats.toJson().toString())
        meta("history_revision", ((meta("history_revision")?.toLongOrNull() ?: 0L) + 1).toString())
    }

    private fun SQLiteDatabase.storedHistory(covered: Long, synced: Long, stats: FootprintStats): StoredFootprint =
        if (version >= HISTORY_VERSION) {
            StoredFootprint(covered, synced, stats, requireNotNull(meta("history_revision")).toLong(),
                listeningMemoryTracks(stats))
        } else StoredFootprint(covered, synced, stats)

    private fun SQLiteDatabase.cachedStats(calendar: FootprintCalendar): FootprintStats? = meta("summary")?.let { summary ->
        runCatching { JSONObject(summary).toStats(calendar) }.getOrNull()
    }

    private fun SQLiteDatabase.aggregate(
        calendar: FootprintCalendar,
        checkActive: () -> Unit,
        from: Long? = null,
        through: Long? = null,
    ): FootprintStats =
        footprintStats(calendar) { consume ->
            val table = if (version >= HISTORY_VERSION) "history_plays" else "listens"
            val where = if (from == null) "" else "WHERE at BETWEEN $from AND ${requireNotNull(through)}"
            rawQuery("SELECT at, COUNT(*) FROM $table $where GROUP BY at", null).use { rows ->
                while (rows.moveToNext()) {
                    checkActive()
                    consume(rows.getLong(0), rows.getLong(1))
                }
            }
        }

    private fun database(user: String): SQLiteDatabase {
        val file = file(user)
        val parent = requireNotNull(file.parentFile)
        check(parent.isDirectory || parent.mkdirs())
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS metadata (name TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)")
            if (db.version == 2) db.transaction {
                migrateListeningHistoryV2()
                version = HISTORY_VERSION
            }
        } catch (failure: Exception) {
            db.close()
            throw failure
        }
        return db
    }

    private fun accountDirectory(user: String) = File(root, "footprint/${listeningAccountKey(user)}")
    private fun file(user: String) = File(accountDirectory(user), "footprint.db")
    private val deviceFile = File(root, "local_history/history.db")

    companion object {
        private var instance: ListeningFootprintStore? = null

        @Synchronized
        fun of(context: Context): ListeningFootprintStore {
            val app = context.applicationContext
            return instance?.takeIf { it.context === app }
                ?: ListeningFootprintStore(app).also { instance = it }
        }
    }
}

private sealed interface DeviceReadResult<out T> {
    data class Value<T>(val value: T) : DeviceReadResult<T>
    data object NeedsMigration : DeviceReadResult<Nothing>
}

private sealed interface DeviceFootprintLookup {
    data object Empty : DeviceFootprintLookup
    data object NeedsStats : DeviceFootprintLookup
    data class Ready(val value: StoredFootprint) : DeviceFootprintLookup
}

internal fun openLocalHistory(
    file: File,
    config: LocalCanonicalConfig = LocalCanonicalConfig(),
): SQLiteDatabase = openListeningDatabase(
    file = file,
    kind = ListeningDatabaseKind.HISTORY,
    migrate = { db, from ->
        db.migrateLocalHistory(from, config)
    },
) { db ->
    db.createLocalHistorySchema(LOCAL_HISTORY_VERSION)
}

internal fun SQLiteDatabase.createLocalHistorySchema(version: Int = LOCAL_HISTORY_VERSION) {
    execSQL("CREATE TABLE metadata (name TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)")
    createListeningHistory(version)
    if (version >= LOCAL_MERGE_VERSION) createLocalMergeSchema()
    if (version >= LOCAL_HISTORY_VERSION) createHistoryImportLinks()
}

internal fun SQLiteDatabase.migrateLocalHistory(from: Int, config: LocalCanonicalConfig = LocalCanonicalConfig()) {
    check(from in 2 until LOCAL_HISTORY_VERSION) { "Unsupported local history schema version: $from" }
    if (from < 3) migrateListeningHistoryV2()
    if (from < LOCAL_MERGE_VERSION) migrateLocalHistoryV3ToV4(config)
    createHistoryImportLinks()
}
internal fun readFootprintArchive(file: File, user: String, consume: (FootprintListen) -> Unit) {
    ZipFile(file).use { zip ->
        val owner = requireNotNull(zip.getEntry("user.json"))
        require(owner.size in 1..MAX_LISTEN_LINE)
        val account = zip.getInputStream(owner).source().buffer().use { source ->
            JSONObject(source.readUtf8(owner.size)).also { require(source.exhausted()) }
        }
        require(account.getString("username") == user) { "ListenBrainz export account does not match" }
        for (entry in zip.entries()) {
            if (entry.isDirectory || !entry.name.startsWith("listens/")) continue
            require(LISTEN_ENTRY.matches(entry.name))
            zip.getInputStream(entry).source().buffer().use { source ->
                while (!source.exhausted()) {
                    val newline = source.indexOf('\n'.code.toByte(), 0, MAX_LISTEN_LINE + 1)
                    val line = if (newline >= 0) requireNotNull(source.readUtf8Line()) else {
                        require(!source.request(MAX_LISTEN_LINE + 1))
                        source.readUtf8()
                    }
                    if (line.isNotBlank()) consume(JSONObject(line).toFootprintListen())
                }
            }
        }
    }
}

private const val MAX_LISTEN_LINE = 1_048_576L
internal const val HISTORY_VERSION = 3
private val LISTEN_ENTRY = Regex("listens/\\d{4}/\\d{1,2}\\.jsonl")

private fun SQLiteDatabase.meta(key: String): String? =
    rawQuery("SELECT value FROM metadata WHERE name = ?", arrayOf(key)).use { row ->
        if (row.moveToFirst()) row.getString(0) else null
    }

private fun SQLiteDatabase.meta(key: String, value: String) {
    execSQL("INSERT OR REPLACE INTO metadata(name, value) VALUES (?, ?)", arrayOf(key, value))
}

private fun JSONObject.optionalLong(key: String): Long? = if (isNull(key)) null else getLong(key)

private fun FootprintStats.toJson() = JSONObject()
    .put("date", calendar.today.toString())
    .put("zone", calendar.zone.id)
    .put("daily", JSONArray(daily.map { (date, count) -> JSONArray().put(date.toEpochDay()).put(count) }))
    .put("activity", JSONObject().apply {
        activity.forEach { (range, window) ->
            put(range.name, JSONObject().put("hours", JSONArray(window.hours)).put("days", JSONArray(window.weekdays)))
        }
    })

private fun JSONObject.toStats(calendar: FootprintCalendar): FootprintStats? {
    if (getString("date") != calendar.today.toString() || getString("zone") != calendar.zone.id) return null
    val rows = getJSONArray("daily")
    val daily = buildMap {
        for (index in 0 until rows.length()) {
            val row = rows.getJSONArray(index)
            put(LocalDate.ofEpochDay(row.getLong(0)), row.getLong(1))
        }
    }
    val activity = getJSONObject("activity")
    return FootprintStats(calendar, daily, FootprintRange.entries.associateWith { range ->
        val window = activity.getJSONObject(range.name)
        val hours = window.getJSONArray("hours")
        val days = window.getJSONArray("days")
        FootprintActivity(List(24, hours::getLong), List(7, days::getLong))
    })
}
