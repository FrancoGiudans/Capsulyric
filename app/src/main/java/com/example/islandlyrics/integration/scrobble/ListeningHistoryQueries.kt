package com.example.islandlyrics.integration.scrobble

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteStatement
import android.util.LruCache
import com.example.islandlyrics.integration.listenbrainz.listeningCoverUrl
import java.security.MessageDigest
import java.time.LocalDate
import org.json.JSONArray

internal const val LOCAL_HISTORY_PAGE_SIZE = 20
internal const val LOCAL_HISTORY_GROUP_BATCH = 20

internal data class LocalListeningEvent(
    val at: Long,
    val event: ByteArray,
    val track: ListeningTrack,
    val playerPackage: String?,
    val durationMs: Long?,
    val listenedMs: Long?,
    val isrc: String? = null,
    val providerTrackRef: String? = null,
)

internal data class LocalHistoryRequest(
    val page: Int = 1,
    val collapse: Boolean = true,
    val expanded: Map<Pair<Long, String>, Int> = emptyMap(),
)

internal data class LocalHistoryGroup(
    val records: List<ListeningRecord>,
    val count: Long,
)

internal data class LocalHistoryPage(
    val revision: Long,
    val number: Int,
    val totalPages: Long,
    val request: LocalHistoryRequest,
    val groups: List<LocalHistoryGroup>,
    val songCounts: Map<String, Long>,
)

internal fun SQLiteDatabase.listeningLocalTotals(calendar: FootprintCalendar): ListeningTotals =
    ListeningTotals(
        historyCount("p.at >= ${calendar.startOfDay(calendar.today)} AND p.at < ${calendar.startOfDay(calendar.today.plusDays(1))}"),
        historyCount("p.at >= ${calendar.startOfDay(calendar.today.minusDays(6))} AND p.at < ${calendar.startOfDay(calendar.today.plusDays(1))}"),
        calendar.today.toString(), calendar.zone.id,
    )

internal fun SQLiteDatabase.listeningTotalCount(): Long = historyCount("1")

internal fun SQLiteDatabase.createListeningHistory(version: Int = HISTORY_VERSION) {
    execSQL("""CREATE TABLE IF NOT EXISTS history_credits (
        id INTEGER PRIMARY KEY, signature BLOB NOT NULL UNIQUE, label TEXT NOT NULL
    )""")
    val v4 = version >= LOCAL_MERGE_VERSION
    val artistExtra = if (v4) ", canonical_key BLOB, group_id INTEGER" else ""
    val releaseExtra = if (v4) ", raw_artist TEXT, group_id INTEGER" else ""
    val trackExtra = if (v4) ", group_id INTEGER, isrc TEXT, provider_track_ref TEXT" else ""
    execSQL("""CREATE TABLE IF NOT EXISTS history_artists (
        id INTEGER PRIMARY KEY, identity BLOB NOT NULL UNIQUE, name TEXT NOT NULL, mbid TEXT$artistExtra
    )""")
    execSQL("""CREATE TABLE IF NOT EXISTS history_credit_artists (
        credit INTEGER NOT NULL, artist INTEGER NOT NULL, position INTEGER NOT NULL,
        PRIMARY KEY (credit, artist)
    ) WITHOUT ROWID""")
    execSQL("""CREATE TABLE IF NOT EXISTS history_releases (
        id INTEGER PRIMARY KEY, signature BLOB NOT NULL UNIQUE, album_key BLOB NOT NULL, title TEXT,
        mbid TEXT, group_mbid TEXT, cover_release TEXT, cover_id INTEGER$releaseExtra
    )""")
    execSQL("""CREATE TABLE IF NOT EXISTS history_tracks (
        id INTEGER PRIMARY KEY, signature BLOB NOT NULL UNIQUE, song_key BLOB NOT NULL, text_key BLOB NOT NULL,
        title TEXT NOT NULL, credit INTEGER NOT NULL, release INTEGER, mbid TEXT$trackExtra
    )""")
    val localColumns = if (version >= 3) "player_package TEXT, duration_ms INTEGER, listened_ms INTEGER," else ""
    execSQL("""CREATE TABLE IF NOT EXISTS history_plays (
        at INTEGER NOT NULL, event BLOB NOT NULL, track INTEGER NOT NULL, run_size INTEGER,
        $localColumns
        PRIMARY KEY (at, event)
    ) WITHOUT ROWID""")
    execSQL("CREATE INDEX IF NOT EXISTS history_play_track ON history_plays(track, at)")
    execSQL("CREATE INDEX IF NOT EXISTS history_run_head ON history_plays(at, event) WHERE run_size IS NOT NULL")
    execSQL("CREATE INDEX IF NOT EXISTS history_song ON history_tracks(song_key)")
    execSQL("CREATE INDEX IF NOT EXISTS history_track_text ON history_tracks(text_key)")
    if (version >= 3) createHistoryReferenceIndexes()
}

internal fun SQLiteDatabase.migrateListeningHistoryV2() {
    execSQL("""CREATE TABLE history_plays_new (
        at INTEGER NOT NULL, event BLOB NOT NULL, track INTEGER NOT NULL, run_size INTEGER,
        player_package TEXT, duration_ms INTEGER, listened_ms INTEGER,
        PRIMARY KEY (at, event)
    ) WITHOUT ROWID""")
    execSQL("""INSERT INTO history_plays_new(at, event, track, run_size)
        SELECT at, event, track, run_size FROM history_plays""")
    execSQL("DROP TABLE history_plays")
    execSQL("ALTER TABLE history_plays_new RENAME TO history_plays")
    execSQL("CREATE INDEX IF NOT EXISTS history_play_track ON history_plays(track, at)")
    execSQL("CREATE INDEX IF NOT EXISTS history_run_head ON history_plays(at, event) WHERE run_size IS NOT NULL")
    createHistoryReferenceIndexes()
}

internal fun SQLiteDatabase.migrateListeningHistoryV2Legacy() {
    execSQL("ALTER TABLE history_plays ADD COLUMN player_package TEXT")
    execSQL("ALTER TABLE history_plays ADD COLUMN duration_ms INTEGER")
    execSQL("ALTER TABLE history_plays ADD COLUMN listened_ms INTEGER")
    createHistoryReferenceIndexes()
}

private fun SQLiteDatabase.createHistoryReferenceIndexes() {
    execSQL("CREATE INDEX IF NOT EXISTS history_track_credit ON history_tracks(credit)")
    execSQL("CREATE INDEX IF NOT EXISTS history_track_release ON history_tracks(release)")
    execSQL("CREATE INDEX IF NOT EXISTS history_artist_credit ON history_credit_artists(artist)")
}

internal fun SQLiteDatabase.replaceListeningHistory(
    from: Long?,
    through: Long,
    checkActive: () -> Unit,
    read: ((FootprintListen) -> Unit) -> Unit,
) {
    val bounds = if (from == null) {
        for (table in listOf("plays", "tracks", "releases", "credit_artists", "credits", "artists")) {
            delete("history_$table", null, null)
        }
        ""
    } else {
        val affected = historyRunBounds(from, through)
        delete("history_plays", "at BETWEEN ? AND ?", arrayOf(from.toString(), through.toString()))
        affected
    }
    HistoryWriter(this).use { writer ->
        read { listen ->
            checkActive()
            if (listen.at <= through && (from == null || listen.at >= from)) writer.add(listen)
        }
    }
    rebuildRuns(bounds, checkActive)
}

internal fun SQLiteDatabase.appendLocalListen(
    event: LocalListeningEvent,
    config: LocalCanonicalConfig = readLocalCanonicalConfig(),
): Boolean {
    val bounds = historyRunBounds(event.at, event.at)
    var inserted = false
    var createdNewTrack = false
    HistoryWriter(this).use { writer ->
        inserted = writer.add(event)
        createdNewTrack = writer.createdNewTrack
    }
    if (!inserted) return false
    if (hasLocalMergeSchema()) {
        if (createdNewTrack || readLocalCanonicalConfig() != config) {
            rebuildLocalCanonical(config)
            rebuildRuns("") {}
        } else {
            rebuildRuns(bounds) {}
        }
    } else {
        rebuildRuns(bounds) {}
    }
    return true
}

internal fun SQLiteDatabase.appendConfirmedListens(listens: List<FootprintListen>): Boolean {
    val bounds = historyRunBounds(listens.minOf(FootprintListen::at), listens.maxOf(FootprintListen::at))
    var inserted = false
    HistoryWriter(this).use { writer ->
        for (listen in listens) if (writer.add(listen)) inserted = true
    }
    if (inserted) rebuildRuns(bounds) {}
    return inserted
}

internal fun SQLiteDatabase.mergeLocalListens(
    source: SQLiteDatabase,
    checkActive: () -> Unit,
    config: LocalCanonicalConfig = readLocalCanonicalConfig(),
): Long {
    var first = Long.MAX_VALUE
    var last = Long.MIN_VALUE
    var inserted = 0L
    HistoryWriter(this).use { writer ->
        source.visitLocalListens { event ->
            checkActive()
            val sourcePlay = HistoryPlayKey(event.at, event.event.toHistoryHex())
            val links = if (source.hasHistoryImportLinks()) source.historySourceLinks(sourcePlay) else emptyList()
            val linked = links.mapNotNull { findHistorySource(it.first) }.distinct()
            if (linked.size > 1) return@visitLocalListens
            val target = linked.singleOrNull() ?: sourcePlay
            if (linked.isEmpty() && writer.add(event)) {
                first = minOf(first, event.at)
                last = maxOf(last, event.at)
                inserted++
            }
            for ((key, created) in links) linkHistorySource(key, target, created && target == sourcePlay)
        }
    }
    if (hasLocalMergeSchema()) {
        mergeLocalRulesFrom(source, checkActive)
        rebuildLocalCanonical(config, checkActive)
        rebuildRuns("", checkActive)
    } else if (inserted > 0) {
        rebuildRuns(historyRunBounds(first, last), checkActive)
    }
    return inserted
}

internal fun SQLiteDatabase.rebuildLocalRuns(checkActive: () -> Unit) = rebuildRuns("", checkActive)

internal fun SQLiteDatabase.deleteLocalListen(at: Long, event: String): Boolean {
    require(event.length == 32 && event.all { it in '0'..'9' || it in 'A'..'F' })
    val position = PlayPosition(at, event)
    val track = rawQuery("SELECT track FROM history_plays WHERE (at, event) = ${position.sql}", null)
        .use { if (it.moveToFirst()) it.getLong(0) else return false }
    val bounds = historyRunBounds(at, at)
    if (hasHistoryImportLinks()) {
        delete("history_import_links", "local_at = ? AND hex(local_event) = ?",
            arrayOf(at.toString(), event))
    }
    execSQL("DELETE FROM history_plays WHERE (at, event) = ${position.sql}")
    pruneLocalTrack(track)
    rebuildRuns(bounds) {}
    return true
}

private fun SQLiteDatabase.pruneLocalTrack(track: Long) {
    val used = compileStatement("SELECT EXISTS(SELECT 1 FROM history_plays WHERE track = ?)")
        .use { it.bindLong(1, track); it.simpleQueryForLong() } != 0L
    if (used) return
    val (credit, release) = rawQuery("SELECT credit, release FROM history_tracks WHERE id = ?", arrayOf(track.toString()))
        .use { check(it.moveToFirst()); it.getLong(0) to it.takeUnless { row -> row.isNull(1) }?.getLong(1) }
    execSQL("DELETE FROM history_tracks WHERE id = ?", arrayOf(track))
    if (release != null) {
        execSQL("""DELETE FROM history_releases WHERE id = ?
            AND NOT EXISTS (SELECT 1 FROM history_tracks WHERE release = history_releases.id)""", arrayOf(release))
    }
    val removedCredit = compileStatement("""DELETE FROM history_credits WHERE id = ?
        AND NOT EXISTS (SELECT 1 FROM history_tracks WHERE credit = history_credits.id)""").use {
        it.bindLong(1, credit)
        it.executeUpdateDelete() > 0
    }
    if (removedCredit) {
        execSQL("""DELETE FROM history_artists WHERE id IN (SELECT artist FROM history_credit_artists WHERE credit = ?)
            AND NOT EXISTS (SELECT 1 FROM history_credit_artists WHERE artist = history_artists.id AND credit <> ?)""",
            arrayOf(credit, credit))
        execSQL("DELETE FROM history_credit_artists WHERE credit = ?", arrayOf(credit))
    }
}

private fun SQLiteDatabase.historyRunBounds(from: Long, through: Long): String {
    // Include both neighboring runs because a mutation can split or join them.
    val newer = playPosition("at > $through", ascending = true)?.let(::runHead)
    val older = playPosition("at < $from", ascending = false)?.let(::runHead)
    val lower = older?.let { playPosition("(at, event) < ${it.sql}", false, heads = true) }
    return listOfNotNull(newer?.let { "(p.at, p.event) <= ${it.sql}" }, lower?.let { "(p.at, p.event) > ${it.sql}" })
        .joinToString(" AND ")
}

internal fun SQLiteDatabase.visitLocalListens(
    range: HistoryTransferRange? = null,
    key: HistoryPlayKey? = null,
    consume: (LocalListeningEvent) -> Unit,
) {
    val extra = if (hasLocalMergeSchema()) ", t.isrc, t.provider_track_ref" else ""
    val args = when {
        key != null -> arrayOf(key.at.toString(), key.event.uppercase(java.util.Locale.ROOT))
        range != null -> arrayOf(range.from.toString(), range.until.toString())
        else -> null
    }
    val where = when {
        key != null -> "WHERE p.at = ? AND hex(p.event) = ?"
        range != null -> "WHERE p.at >= ? AND p.at < ?"
        else -> ""
    }
    rawQuery("""SELECT p.at, p.event, t.title, c.label, r.title, p.player_package, p.duration_ms, p.listened_ms$extra
        FROM history_plays p JOIN history_tracks t ON t.id = p.track JOIN history_credits c ON c.id = t.credit
        LEFT JOIN history_releases r ON r.id = t.release $where ORDER BY p.at, p.event""", args).use { rows ->
        val hasExtra = hasLocalMergeSchema()
        while (rows.moveToNext()) {
            consume(LocalListeningEvent(rows.getLong(0), rows.getBlob(1),
                ListeningTrack(rows.getString(2), rows.getString(3), rows.getString(4)), rows.getString(5),
                rows.takeUnless { it.isNull(6) }?.getLong(6), rows.takeUnless { it.isNull(7) }?.getLong(7),
                if (hasExtra) rows.getString(8) else null,
                if (hasExtra) rows.getString(9) else null))
        }
    }
}

internal fun SQLiteDatabase.visitMirrorPlays(
    accountKey: String,
    checkActive: () -> Unit,
    consume: (HistoryTransferPlay) -> Unit,
) {
    rawQuery("""SELECT p.at, p.event, t.title, c.label, r.title, p.duration_ms
        FROM history_plays p JOIN history_tracks t ON t.id = p.track JOIN history_credits c ON c.id = t.credit
        LEFT JOIN history_releases r ON r.id = t.release ORDER BY p.at, p.event""", null).use { rows ->
        var index = 0
        while (rows.moveToNext()) {
            if (index++ and 127 == 0) checkActive()
            val at = rows.getLong(0)
            val sourceId = rows.getBlob(1).toHistoryHex()
            val durationMs = rows.takeUnless { it.isNull(5) }?.getLong(5)
                ?.takeIf { it in LOCAL_MIN_DURATION_MS..2_073_600_000L }
            // Local history backup validation requires MBID and cover columns in history.db to stay null.
            val track = ListeningTrack(
                title = rows.getString(2),
                artist = rows.getString(3),
                album = rows.getString(4),
                durationMs = durationMs,
            )
            val localEvent = historySourceDigest("listenbrainz", accountKey, sourceId).historyHexBytes()
            val event = LocalListeningEvent(at, localEvent, track, null, durationMs, null)
            val source = HistorySourceKey(HistorySource.BRAINZ, accountKey, at, sourceId)
            consume(HistoryTransferPlay(event, listOf(source), fromBrainz = true))
        }
    }
}

internal fun SQLiteDatabase.createHistoryImportLinks() {
    execSQL("""CREATE TABLE history_import_links (
        source INTEGER NOT NULL, account TEXT NOT NULL, source_at INTEGER NOT NULL, source_event TEXT NOT NULL,
        local_at INTEGER NOT NULL, local_event BLOB NOT NULL, created_play INTEGER NOT NULL,
        PRIMARY KEY (source, account, source_at, source_event)
    ) WITHOUT ROWID""")
    execSQL("CREATE INDEX history_import_local ON history_import_links(local_at, local_event)")
    execSQL("""CREATE UNIQUE INDEX history_import_brainz_play ON history_import_links(account, local_at, local_event)
        WHERE source = 2""")
}

internal fun SQLiteDatabase.hasHistoryImportLinks(): Boolean = version >= LOCAL_HISTORY_VERSION

private fun HistorySourceKey.sqlArgs() = arrayOf(source.code.toString(), account, at.toString(), id)

internal fun SQLiteDatabase.findHistorySource(key: HistorySourceKey): HistoryPlayKey? =
    rawQuery("""SELECT local_at, lower(hex(local_event)) FROM history_import_links
        WHERE source = ? AND account = ? AND source_at = ? AND source_event = ?""", key.sqlArgs()).use {
        if (it.moveToFirst()) HistoryPlayKey(it.getLong(0), it.getString(1)) else null
    }

internal fun SQLiteDatabase.historySourceLinks(key: HistoryPlayKey): List<Pair<HistorySourceKey, Boolean>> =
    rawQuery("""SELECT source, account, source_at, source_event, created_play FROM history_import_links
        WHERE local_at = ? AND hex(local_event) = ?""",
        arrayOf(key.at.toString(), key.event.uppercase(java.util.Locale.ROOT))).use { rows ->
        buildList {
            while (rows.moveToNext()) {
                val source = HistorySource.entries.first { it.code == rows.getInt(0) }
                add(HistorySourceKey(source, rows.getString(1), rows.getLong(2), rows.getString(3)) to (rows.getInt(4) != 0))
            }
        }
    }

internal fun SQLiteDatabase.linkHistorySource(source: HistorySourceKey, local: HistoryPlayKey, createdPlay: Boolean) {
    execSQL("""INSERT OR IGNORE INTO history_import_links
        (source, account, source_at, source_event, local_at, local_event, created_play) VALUES (?, ?, ?, ?, ?, ?, ?)""",
        arrayOf(source.source.code, source.account, source.at, source.id, local.at, local.event.historyHexBytes(),
            if (createdPlay) 1 else 0))
}

internal fun SQLiteDatabase.readTransferPlay(key: HistoryPlayKey): HistoryTransferPlay? {
    var result: HistoryTransferPlay? = null
    visitLocalListens(key = key) { event ->
        val links = historySourceLinks(key)
        result = HistoryTransferPlay(event, links.map { it.first }, links.any { it.first.source == HistorySource.BRAINZ && it.second })
    }
    return result
}

internal fun SQLiteDatabase.visitTransferPlays(
    range: HistoryTransferRange? = null,
    consume: (HistoryTransferPlay) -> Unit,
) {
    visitLocalListens(range) { event ->
        val key = HistoryPlayKey(event.at, event.event.toHistoryHex())
        val links = historySourceLinks(key)
        consume(HistoryTransferPlay(event, links.map { it.first },
            links.any { it.first.source == HistorySource.BRAINZ && it.second }))
    }
}

private fun SQLiteDatabase.nearTransferPlays(at: Long, radius: Long = HISTORY_REVIEW_SECONDS): List<HistoryTransferPlay> =
    buildList {
        visitLocalListens(HistoryTransferRange((at - radius).coerceAtLeast(0),
            (at + radius + 1).coerceAtMost(MAX_LISTENING_EPOCH_SECONDS + 1))) { add(HistoryTransferPlay(it)) }
    }

internal fun SQLiteDatabase.inspectHistoryTransfer(play: HistoryTransferPlay, sourcePeers: List<HistoryTransferPlay>): HistoryTransferDecision {
    val linked = play.sources.mapNotNull(::findHistorySource).distinct()
    if (linked.size > 1) return HistoryTransferDecision(HistoryTransferMatch.REVIEW)
    linked.singleOrNull()?.let { key ->
        return HistoryTransferDecision(HistoryTransferMatch.PRESENT, checkNotNull(readTransferPlay(key)))
    }
    val decision = decideHistoryTransfer(play, nearTransferPlays(play.at), sourcePeers)
    val target = decision.existing ?: return decision
    val brainz = play.sources.singleOrNull { it.source == HistorySource.BRAINZ }
    if (brainz != null && historySourceLinks(target.key).any {
            it.first.source == HistorySource.BRAINZ && it.first.account == brainz.account && it.first != brainz
        }
    ) return HistoryTransferDecision(HistoryTransferMatch.REVIEW)
    return decision
}

internal fun SQLiteDatabase.applyHistoryTransfer(
    stage: HistoryTransferStage,
    config: LocalCanonicalConfig,
    checkActive: () -> Unit,
    isPending: (HistoryTransferPlay) -> Boolean,
    slot: HistoryTransferSlot = HistoryTransferSlot.PLAN,
    onProgress: (Int, Int) -> Unit = { _, _ -> },
): HistoryTransferCounts {
    var counts = HistoryTransferCounts()
    val total = stage.count(slot)
    var processed = 0
    val duplicateSourceTimes = stage.duplicateTimes(HistoryTransferSlot.SOURCE)
    val hasSourceStmt = compileStatement("""SELECT EXISTS(SELECT 1 FROM history_import_links
        WHERE source = ? AND account = ? AND source_at = ? AND source_event = ?)""")
    val hasNearbyStmt = compileStatement("SELECT EXISTS(SELECT 1 FROM history_plays WHERE at BETWEEN ? AND ?)")
    val linkStmt = compileStatement("""INSERT OR IGNORE INTO history_import_links
        (source, account, source_at, source_event, local_at, local_event, created_play) VALUES (?, ?, ?, ?, ?, ?, ?)""")

    fun sourceExists(key: HistorySourceKey): Boolean {
        hasSourceStmt.bindLong(1, key.source.code.toLong())
        hasSourceStmt.bindString(2, key.account)
        hasSourceStmt.bindLong(3, key.at)
        hasSourceStmt.bindString(4, key.id)
        return hasSourceStmt.simpleQueryForLong() != 0L
    }

    fun hasNearbyPlay(at: Long): Boolean {
        hasNearbyStmt.bindLong(1, (at - HISTORY_REVIEW_SECONDS).coerceAtLeast(0))
        hasNearbyStmt.bindLong(2, (at + HISTORY_REVIEW_SECONDS).coerceAtMost(MAX_LISTENING_EPOCH_SECONDS))
        return hasNearbyStmt.simpleQueryForLong() != 0L
    }

    fun saveLink(source: HistorySourceKey, local: HistoryPlayKey, localBytes: ByteArray, createdPlay: Boolean) {
        linkStmt.bindLong(1, source.source.code.toLong())
        linkStmt.bindString(2, source.account)
        linkStmt.bindLong(3, source.at)
        linkStmt.bindString(4, source.id)
        linkStmt.bindLong(5, local.at)
        linkStmt.bindBlob(6, localBytes)
        linkStmt.bindLong(7, if (createdPlay) 1L else 0L)
        linkStmt.executeInsert()
    }

    try {
        HistoryWriter(this).use { writer ->
            stage.visit(slot) { play ->
                checkActive()
                if (isPending(play)) {
                    counts = counts.copy(pending = counts.pending + 1)
                } else {
                    val peers = if (play.at in duplicateSourceTimes) {
                        stage.near(HistoryTransferSlot.SOURCE, play.at, radius = 0)
                    } else listOf(play)
                    val anyLinked = play.sources.any(::sourceExists)
                    val decision = if (!anyLinked && !hasNearbyPlay(play.at)) {
                        decideHistoryTransfer(play, emptyList(), peers)
                    } else {
                        inspectHistoryTransfer(play, peers)
                    }
                    val match = when (decision.match) {
                        HistoryTransferMatch.NEW -> {
                            if (!play.approvedNew) HistoryTransferMatch.REVIEW
                            else if (writer.add(play.event)) {
                                play.sources.forEach { saveLink(it, play.key, play.event.event, createdPlay = true) }
                                HistoryTransferMatch.NEW
                            } else {
                                play.sources.forEach { saveLink(it, play.key, play.event.event, createdPlay = false) }
                                HistoryTransferMatch.PRESENT
                            }
                        }
                        HistoryTransferMatch.PRESENT -> {
                            val target = checkNotNull(decision.existing)
                            play.sources.forEach { saveLink(it, target.key, target.event.event, createdPlay = false) }
                            HistoryTransferMatch.PRESENT
                        }
                        HistoryTransferMatch.REVIEW -> HistoryTransferMatch.REVIEW
                    }
                    counts = counts.count(match)
                }
                processed++
                if (processed == total || processed and 127 == 0) onProgress(processed, total)
            }
        }
    } finally {
        linkStmt.close()
        hasNearbyStmt.close()
        hasSourceStmt.close()
    }
    if (counts.toAdd > 0) {
        rebuildLocalCanonical(config, checkActive)
        rebuildLocalRuns(checkActive)
    }
    return counts
}

/** The live capture may have been attached to an imported row with a different primary key. */
internal data class LocalCapture(val key: HistoryPlayKey, val changed: Boolean)

internal fun SQLiteDatabase.captureLocalListen(
    event: LocalListeningEvent,
    config: LocalCanonicalConfig,
    key: HistoryPlayKey = HistoryTransferPlay(event).key,
    merged: HistoryPlayKey? = null,
): LocalCapture? {
    val nearby = nearTransferPlays(event.at, radius = 0)
    val existing = nearby.firstOrNull { it.key == (merged ?: key) }
    if (existing != null) {
        if (existing.event.playerPackage != event.playerPackage || !compatibleHistoryTrack(existing.event, event)) return null
        return LocalCapture(existing.key, changed = false)
    }
    if (merged != null) return null // The merged row was deleted. Never recreate it from a retry.

    val target = nearby.filter { compatibleHistoryTrack(event, it.event) }
        .singleOrNull()?.takeIf { it.event.playerPackage == null }
    if (target == null || historySourceLinks(target.key).none { it.second }) {
        return if (appendLocalListen(event, config)) LocalCapture(key, changed = true) else null
    }
    execSQL("""UPDATE history_plays SET player_package = ?, duration_ms = COALESCE(duration_ms, ?),
        listened_ms = MAX(COALESCE(listened_ms, 0), COALESCE(?, 0))
        WHERE at = ? AND event = ?""",
        arrayOf(event.playerPackage, event.durationMs, event.listenedMs, target.at, target.event.event))
    return LocalCapture(target.key, changed = true)
}

internal fun SQLiteDatabase.updateLocalEvidence(key: HistoryPlayKey, player: String, listenedMs: Long): Boolean =
    compileStatement("""UPDATE history_plays SET listened_ms = ?
        WHERE at = ? AND event = ? AND player_package = ? AND duration_ms IS NOT NULL
        AND (listened_ms IS NULL OR listened_ms < ?)""").use {
        it.bindLong(1, listenedMs)
        it.bindLong(2, key.at)
        it.bindBlob(3, key.event.historyHexBytes())
        it.bindString(4, player)
        it.bindLong(5, listenedMs)
        it.executeUpdateDelete() == 1
    }

private data class PlayPosition(val at: Long, val event: String) {
    val sql get() = "($at, X'$event')"
}

private fun SQLiteDatabase.playPosition(where: String, ascending: Boolean, heads: Boolean = false): PlayPosition? {
    val direction = if (ascending) "ASC" else "DESC"
    val filter = if (heads) "run_size IS NOT NULL AND $where" else where
    return rawQuery("SELECT at, hex(event) FROM history_plays WHERE $filter ORDER BY at $direction, event $direction LIMIT 1",
        null).use { row -> if (row.moveToFirst()) PlayPosition(row.getLong(0), row.getString(1)) else null }
}

private fun SQLiteDatabase.runHead(position: PlayPosition): PlayPosition? =
    playPosition("(at, event) >= ${position.sql}", ascending = true, heads = true)

private fun SQLiteDatabase.rebuildRuns(bounds: String, checkActive: () -> Unit) {
    val where = bounds.takeIf(String::isNotEmpty)?.let { "WHERE $it" }.orEmpty()
    val marked = if (where.isEmpty()) "WHERE run_size IS NOT NULL" else "$where AND run_size IS NOT NULL"
    execSQL("UPDATE history_plays SET run_size = NULL ${marked.replace("p.", "")}")
    compileStatement("UPDATE history_plays SET run_size = ? WHERE at = ? AND event = ?").use { mark ->
        rawQuery("""SELECT p.at, p.event, CASE WHEN t.title = '' THEN p.event ELSE t.song_key END
            FROM history_plays p JOIN history_tracks t ON t.id = p.track
            $where ORDER BY p.at DESC, p.event DESC""", null).use { rows ->
            var at = 0L
            var event = byteArrayOf()
            var song: ByteArray? = null
            var count = 0L
            fun finishRun() {
                if (count == 0L) return
                mark.bindLong(1, count)
                mark.bindLong(2, at)
                mark.bindBlob(3, event)
                mark.executeUpdateDelete()
            }
            while (rows.moveToNext()) {
                checkActive()
                val next = rows.getBlob(2)
                if (song?.contentEquals(next) != true) {
                    finishRun()
                    at = rows.getLong(0)
                    event = rows.getBlob(1)
                    song = next
                    count = 0L
                }
                count++
            }
            finishRun()
        }
    }
}

private class HistoryWriter(private val db: SQLiteDatabase) : AutoCloseable {
    private val isLocalV4 = db.hasLocalMergeSchema()
    var createdNewTrack = false
        private set
    private val statements = mutableListOf<SQLiteStatement>()
    private fun statement(sql: String) = db.compileStatement(sql).also(statements::add)
    private val play = statement("""INSERT OR IGNORE INTO history_plays
        (at, event, track, player_package, duration_ms, listened_ms) VALUES (?, ?, ?, ?, ?, ?)""")
    private val playExists = statement("SELECT EXISTS(SELECT 1 FROM history_plays WHERE at = ? AND event = ?)")
    private val track = statement("""INSERT OR IGNORE INTO history_tracks
        (signature, song_key, text_key, title, credit, release, mbid) VALUES (?, ?, ?, ?, ?, ?, ?)""")
    private val release = statement("""INSERT OR IGNORE INTO history_releases
        (signature, album_key, title, mbid, group_mbid, cover_release, cover_id) VALUES (?, ?, ?, ?, ?, ?, ?)""")
    private val credit = statement("INSERT OR IGNORE INTO history_credits(signature, label) VALUES (?, ?)")
    private val artist = statement("INSERT OR IGNORE INTO history_artists(identity, name, mbid) VALUES (?, ?, ?)")
    private val link = statement("INSERT OR IGNORE INTO history_credit_artists(credit, artist, position) VALUES (?, ?, ?)")
    private val trackId = statement("SELECT id FROM history_tracks WHERE signature = ?")
    private val releaseId = statement("SELECT id FROM history_releases WHERE signature = ?")
    private val creditId = statement("SELECT id FROM history_credits WHERE signature = ?")
    private val artistId = statement("SELECT id FROM history_artists WHERE identity = ?")
    private val setReleaseArtist = if (isLocalV4) statement("UPDATE history_releases SET raw_artist = COALESCE(raw_artist, ?) WHERE id = ?") else null
    private val setTrackSignals = if (isLocalV4) statement("UPDATE history_tracks SET isrc = COALESCE(isrc, ?), provider_track_ref = COALESCE(provider_track_ref, ?) WHERE id = ?") else null
    private val tracks = LruCache<ListeningTrack, Long>(1024)
    private val digest = MessageDigest.getInstance("SHA-256")

    fun add(listen: FootprintListen): Boolean =
        add(
            at = listen.at,
            event = hash(listen.recordingKey).copyOf(16),
            metadata = listen.track ?: EMPTY_TRACK,
            durationMs = listen.track?.durationMs?.takeIf { it in LOCAL_MIN_DURATION_MS..2_073_600_000L },
        )

    fun add(event: LocalListeningEvent): Boolean {
        playExists.bindLong(1, event.at)
        playExists.bindBlob(2, event.event)
        if (playExists.simpleQueryForLong() != 0L) {
            if (isLocalV4 && (event.isrc != null || event.providerTrackRef != null)) {
                val id = tracks.get(event.track) ?: saveTrack(event.track).also { tracks.put(event.track, it) }
                backfillSignals(id, event.isrc, event.providerTrackRef)
            }
            return false
        }
        return add(event.at, event.event, event.track, event.playerPackage, event.durationMs, event.listenedMs,
            event.isrc, event.providerTrackRef)
    }

    private fun add(
        at: Long,
        event: ByteArray,
        metadata: ListeningTrack,
        playerPackage: String? = null,
        durationMs: Long? = null,
        listenedMs: Long? = null,
        isrc: String? = null,
        providerTrackRef: String? = null,
    ): Boolean {
        val id = tracks.get(metadata) ?: saveTrack(metadata).also { tracks.put(metadata, it) }
        if (isLocalV4 && (isrc != null || providerTrackRef != null)) backfillSignals(id, isrc, providerTrackRef)
        play.bindLong(1, at)
        play.bindBlob(2, event)
        play.bindLong(3, id)
        play.bindText(4, playerPackage)
        if (durationMs == null) play.bindNull(5) else play.bindLong(5, durationMs)
        if (listenedMs == null) play.bindNull(6) else play.bindLong(6, listenedMs)
        return play.executeUpdateDelete() != 0
    }

    private fun backfillSignals(id: Long, isrc: String?, providerTrackRef: String?) {
        val normalizedIsrc = LocalListeningCanonicalizer.normalizeIsrc(isrc)
        val cleanRef = providerTrackRef?.trim()?.takeIf { it.isNotEmpty() && it.toByteArray(Charsets.UTF_8).size <= 255 }
        if (normalizedIsrc == null && cleanRef == null) return
        setTrackSignals?.let { stmt ->
            stmt.bindText(1, normalizedIsrc)
            stmt.bindText(2, cleanRef)
            stmt.bindLong(3, id)
            stmt.executeUpdateDelete()
        }
    }

    private fun saveTrack(value: ListeningTrack): Long {
        val album = if (value.album != null || value.releaseMbid != null || value.coverReleaseMbid != null) {
            val releaseKey = value.releaseGroupMbid?.normalized() ?: value.releaseMbid?.normalized()
                ?: recordingIdentity(value.album.orEmpty(), value.artist, null)
            val albumKey = hash(releaseKey)
            release.bindBlob(2, albumKey)
            release.bindText(3, value.album)
            release.bindText(4, value.releaseMbid)
            release.bindText(5, value.releaseGroupMbid)
            release.bindText(6, value.coverReleaseMbid)
            if (value.coverId == null) release.bindNull(7) else release.bindLong(7, value.coverId)
            ensure(release, releaseId, signature(releaseKey, value.album, value.releaseMbid, value.releaseGroupMbid,
                value.coverReleaseMbid, value.coverId)).also { relId ->
                setReleaseArtist?.let { stmt ->
                    stmt.bindString(1, value.artist)
                    stmt.bindLong(2, relId)
                    stmt.executeUpdateDelete()
                }
            }
        } else null
        val credits = value.artistCredits.ifEmpty { listOf(ListeningArtist(value.artist)) }
            .filter { it.name.isNotBlank() }
        val creditSignature = JSONArray().put(value.artist)
        credits.forEach { creditSignature.put(JSONArray().put(it.name).put(it.mbid)) }
        val creditKey = hash(creditSignature.toString())
        credit.bindString(2, value.artist)
        credit.bindBlob(1, creditKey)
        val creditRow = credit.executeInsert()
        val creditReference = if (creditRow >= 0L) {
            credits.forEachIndexed { index, artistValue ->
                artist.bindString(2, artistValue.name)
                artist.bindText(3, artistValue.mbid)
                val key = hash(artistValue.mbid?.normalized() ?: artistValue.name.normalized())
                link.bindLong(1, creditRow)
                link.bindLong(2, ensure(artist, artistId, key))
                link.bindLong(3, index.toLong())
                link.executeInsert()
            }
            creditRow
        } else creditId.find(creditKey)
        track.bindBlob(2, if (isLocalV4) LocalListeningCanonicalizer.rawSongKey(value.title, value.artist) else hash(value.identity))
        track.bindBlob(3, hash(recordingIdentity(value.title, value.artist, null)))
        track.bindString(4, value.title)
        track.bindLong(5, creditReference)
        if (album == null) track.bindNull(6) else track.bindLong(6, album)
        track.bindText(7, value.recordingMbid)
        val sig = signature(value.title, creditReference, album, value.recordingMbid)
        track.bindBlob(1, sig)
        val insertedId = track.executeInsert()
        return if (insertedId >= 0L) {
            createdNewTrack = true
            insertedId
        } else trackId.find(sig)
    }

    private fun ensure(insert: SQLiteStatement, select: SQLiteStatement, key: ByteArray): Long {
        insert.bindBlob(1, key)
        val id = insert.executeInsert()
        return if (id >= 0L) id else select.find(key)
    }

    private fun SQLiteStatement.find(key: ByteArray): Long {
        bindBlob(1, key)
        return simpleQueryForLong()
    }

    private fun SQLiteStatement.bindText(index: Int, text: String?) {
        if (text == null) bindNull(index) else bindString(index, text)
    }

    private fun signature(vararg values: Any?) = hash(JSONArray(values.asList()).toString())
    private fun hash(value: String) = digest.digest(value.toByteArray(Charsets.UTF_8))
    override fun close() = statements.asReversed().forEach(SQLiteStatement::close)
}

private val EMPTY_TRACK = ListeningTrack("", "")

internal fun SQLiteDatabase.listeningPage(
    revision: Long,
    request: LocalHistoryRequest,
    previous: LocalHistoryPage?,
    reanchor: Boolean,
): LocalHistoryPage {
    val heads = if (request.collapse) "p.run_size IS NOT NULL" else "1"
    val count = historyCount(heads)
    val totalPages = ((count + LOCAL_HISTORY_PAGE_SIZE - 1) / LOCAL_HISTORY_PAGE_SIZE).coerceAtLeast(1)
    val anchor = previous?.groups?.firstOrNull()?.records?.firstOrNull()
    val page = if (reanchor && request.page > 1 && previous?.request?.page == request.page &&
        previous.request.collapse == request.collapse && anchor != null
    ) {
        val position = PlayPosition(anchor.listenedAt, requireNotNull(anchor.localKey))
        // A changed run may now have an earlier visible head. Follow the record if it still exists.
        val target = if (request.collapse && playPosition("(at, event) = ${position.sql}", false) != null) {
            runHead(position) ?: position
        } else position
        historyCount("$heads AND (p.at, p.event) > ${target.sql}") / LOCAL_HISTORY_PAGE_SIZE + 1
    } else request.page.toLong()
    val number = page.coerceIn(1, totalPages).toInt()
    val offset = (number - 1L) * LOCAL_HISTORY_PAGE_SIZE
    val rows = historyRows(heads, "LIMIT $LOCAL_HISTORY_PAGE_SIZE OFFSET $offset")
    val groups = rows.map { (record, run) ->
        val expanded = request.expanded[record.key]?.toLong()?.coerceAtMost(run - 1) ?: 0L
        val position = PlayPosition(record.listenedAt, requireNotNull(record.localKey))
        val children = if (expanded > 0L) {
            historyRows("(p.at, p.event) < ${position.sql}", "LIMIT $expanded").map(HistoryRow::record)
        } else emptyList()
        LocalHistoryGroup(listOf(record) + children, if (request.collapse) run else 1)
    }
    val counts = rows.map { it.record.track }.filter { it.title.isNotBlank() }.distinctBy(ListeningTrack::identity)
        .associate { it.identity to listeningSongCount(it) }
    return LocalHistoryPage(revision, number, totalPages, request, groups, counts)
}

private data class HistoryRow(val record: ListeningRecord, val run: Long)

internal fun SQLiteDatabase.listeningDayRecords(
    calendar: FootprintCalendar,
    date: LocalDate,
    offset: Long,
    limit: Int,
): List<ListeningRecord> {
    val start = calendar.startOfDay(date)
    val end = calendar.startOfDay(date.plusDays(1))
    return historyRows("p.at >= $start AND p.at < $end", "LIMIT $limit OFFSET $offset").map(HistoryRow::record)
}

private fun SQLiteDatabase.historyRows(where: String, limit: String): List<HistoryRow> {
    if (hasLocalMergeSchema()) return localHistoryRows(where, limit)
    val credits = mutableSetOf<Long>()
    val rows = rawQuery("""SELECT p.at, hex(p.event), p.run_size, t.title, c.label, r.title, t.mbid,
        r.group_mbid, r.mbid, r.cover_release, r.cover_id, c.id
        FROM history_plays p JOIN history_tracks t ON t.id = p.track JOIN history_credits c ON c.id = t.credit
        LEFT JOIN history_releases r ON r.id = t.release
        WHERE $where ORDER BY p.at DESC, p.event DESC $limit""", null).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                val coverRelease = cursor.getString(9)
                val coverId = cursor.takeUnless { it.isNull(10) }?.getLong(10)
                val track = ListeningTrack(cursor.getString(3), cursor.getString(4), cursor.getString(5),
                    cursor.getString(6), listeningCoverUrl(coverRelease, coverId), releaseGroupMbid = cursor.getString(7),
                    releaseMbid = cursor.getString(8), coverReleaseMbid = coverRelease, coverId = coverId)
                val credit = cursor.getLong(11)
                credits.add(credit)
                add(credit to HistoryRow(ListeningRecord(track, cursor.getLong(0), localKey = cursor.getString(1)),
                    if (cursor.isNull(2)) 1L else cursor.getLong(2)))
            }
        }
    }
    if (credits.isEmpty()) return emptyList()
    val artists = mutableMapOf<Long, MutableList<ListeningArtist>>()
    credits.chunked(200).forEach { batch ->
        rawQuery("""SELECT ca.credit, a.name, a.mbid FROM history_credit_artists ca
            JOIN history_artists a ON a.id = ca.artist WHERE ca.credit IN (${batch.joinToString()})
            ORDER BY ca.credit, ca.position""", null).use { cursor ->
            while (cursor.moveToNext()) {
                artists.getOrPut(cursor.getLong(0)) { mutableListOf() }.add(ListeningArtist(cursor.getString(1), cursor.getString(2)))
            }
        }
    }
    return rows.map { (credit, row) ->
        row.copy(record = row.record.copy(track = row.record.track.copy(artistCredits = artists[credit].orEmpty())))
    }
}

private fun SQLiteDatabase.historyCount(where: String): Long =
    compileStatement("SELECT COUNT(*) FROM history_plays p WHERE $where").use(SQLiteStatement::simpleQueryForLong)

private data class LocalSongDisplay(
    val title: String,
    val artist: String,
    val album: String?,
    val groupId: Long?,
    val variantCount: Int,
    val coverTitle: String?,
    val coverArtist: String?,
    val coverAlbum: String?,
)

private fun SQLiteDatabase.localHistoryRows(where: String, limit: String): List<HistoryRow> {
    data class RawPlayRow(
        val at: Long,
        val eventHex: String,
        val runSize: Long,
        val rawTitle: String,
        val rawArtist: String,
        val rawAlbum: String?,
        val songKeyHex: String,
        val groupId: Long?,
        val playerPackage: String?,
        val durationMs: Long?,
    )
    val rawRows = rawQuery(
        """SELECT p.at, hex(p.event), p.run_size, t.title, c.label, r.title,
        lower(hex(t.song_key)), t.group_id, p.player_package, p.duration_ms
        FROM history_plays p JOIN history_tracks t ON t.id = p.track JOIN history_credits c ON c.id = t.credit
        LEFT JOIN history_releases r ON r.id = t.release
        WHERE $where ORDER BY p.at DESC, p.event DESC $limit""",
        null,
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    RawPlayRow(
                        at = cursor.getLong(0),
                        eventHex = cursor.getString(1),
                        runSize = if (cursor.isNull(2)) 1L else cursor.getLong(2),
                        rawTitle = cursor.getString(3),
                        rawArtist = cursor.getString(4),
                        rawAlbum = cursor.getString(5),
                        songKeyHex = cursor.getString(6),
                        groupId = cursor.takeUnless { it.isNull(7) }?.getLong(7),
                        playerPackage = cursor.getString(8),
                        durationMs = cursor.takeUnless { it.isNull(9) }?.getLong(9),
                    )
                )
            }
        }
    }
    if (rawRows.isEmpty()) return emptyList()
    val songKeys = rawRows.map { it.songKeyHex }.distinct()
    val displayByKey = mutableMapOf<String, LocalSongDisplay>()
    val groupIds = rawRows.mapNotNull { it.groupId }.distinct()
    val primaryRuleByGroup = mutableMapOf<Long, Triple<String, String?, String?>>()
    if (groupIds.isNotEmpty()) {
        rawQuery(
            """SELECT group_id, raw_name, raw_artist, raw_album FROM local_merge_rules
            WHERE group_id IN (${groupIds.joinToString()}) ORDER BY is_primary DESC, created_at ASC""",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                primaryRuleByGroup.putIfAbsent(c.getLong(0), Triple(c.getString(1), c.getString(2), c.getString(3)))
            }
        }
    }
    songKeys.chunked(80).forEach { batch ->
        val inClause = batch.joinToString(",") { "X'$it'" }
        data class VariantAcc(val title: String, val artist: String, val album: String?, val count: Long, val latest: Long)
        val variantsByKey = mutableMapOf<String, MutableMap<String, VariantAcc>>()
        val groupByKey = mutableMapOf<String, Triple<Long, String, Pair<String?, String?>>>()
        rawQuery(
            """SELECT lower(hex(t.song_key)), t.title, c.label, r.title, COUNT(*), MAX(p.at),
            g.id, g.display_name, g.display_artist, g.display_album
            FROM history_plays p JOIN history_tracks t ON t.id = p.track
            JOIN history_credits c ON c.id = t.credit
            LEFT JOIN history_releases r ON r.id = t.release
            LEFT JOIN local_merge_groups g ON g.id = t.group_id
            WHERE t.song_key IN ($inClause)
            GROUP BY t.id""",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val sk = c.getString(0)
                val title = c.getString(1)
                val artist = c.getString(2)
                val album = c.getString(3)
                val cnt = c.getLong(4)
                val latest = c.getLong(5)
                if (!c.isNull(6)) {
                    groupByKey[sk] = Triple(c.getLong(6), c.getString(7), c.getString(8) to c.getString(9))
                }
                val rk = LocalListeningCanonicalizer.rawSongKey(title, artist).toHexLower()
                val map = variantsByKey.getOrPut(sk) { linkedMapOf() }
                val prev = map[rk]
                map[rk] = if (prev == null || cnt > prev.count) {
                    VariantAcc(title, artist, album ?: prev?.album, (prev?.count ?: 0L) + cnt, maxOf(prev?.latest ?: 0L, latest))
                } else prev.copy(count = prev.count + cnt, latest = maxOf(prev.latest, latest), album = prev.album ?: album)
            }
        }
        batch.forEach { sk ->
            val variants = variantsByKey[sk]?.values.orEmpty()
            val best = variants.maxWithOrNull(compareBy<VariantAcc> { it.count }.thenBy { it.latest })
            val grp = groupByKey[sk]
            val primary = grp?.first?.let(primaryRuleByGroup::get)
            val dispTitle = grp?.second ?: best?.title.orEmpty()
            val dispArtist = grp?.third?.first ?: best?.artist.orEmpty()
            val dispAlbum = grp?.third?.second ?: best?.album
            displayByKey[sk] = LocalSongDisplay(
                title = dispTitle,
                artist = dispArtist,
                album = dispAlbum,
                groupId = grp?.first,
                variantCount = variants.size.coerceAtLeast(1),
                coverTitle = primary?.first ?: best?.title,
                coverArtist = primary?.second ?: best?.artist,
                coverAlbum = primary?.third ?: best?.album,
            )
        }
    }
    return rawRows.map { r ->
        val disp = displayByKey[r.songKeyHex]
        val shownTitle = disp?.title?.ifBlank { r.rawTitle } ?: r.rawTitle
        val shownArtist = disp?.artist?.ifBlank { r.rawArtist } ?: r.rawArtist
        val shownAlbum = disp?.album ?: r.rawAlbum
        val track = ListeningTrack(
            title = shownTitle,
            artist = shownArtist,
            album = shownAlbum,
            rawTitle = r.rawTitle.takeIf { it != shownTitle || r.rawArtist != shownArtist || r.rawAlbum != shownAlbum },
            rawArtist = r.rawArtist.takeIf { it != shownArtist || r.rawTitle != shownTitle || r.rawAlbum != shownAlbum },
            rawAlbum = r.rawAlbum.takeIf { r.rawTitle != shownTitle || r.rawArtist != shownArtist || it != shownAlbum },
            canonicalKey = r.songKeyHex,
            groupId = disp?.groupId ?: r.groupId,
            variantCount = disp?.variantCount ?: 1,
            durationMs = r.durationMs,
            playerPackage = r.playerPackage,
            primaryCoverTitle = disp?.coverTitle,
            primaryCoverArtist = disp?.coverArtist,
            primaryCoverAlbum = disp?.coverAlbum,
        )
        HistoryRow(ListeningRecord(track, r.at, localKey = r.eventHex), r.runSize)
    }
}

internal fun SQLiteDatabase.listeningSongCount(
    track: ListeningTrack,
    resolveText: Boolean = false,
    config: LocalCanonicalConfig = readLocalCanonicalConfig(),
): Long {
    if (hasLocalMergeSchema()) {
        val keyBytes = track.canonicalKey?.let { hex ->
            if (hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) hex.hexToBytes() else null
        } ?: resolveLocalPlayingSongKey(track, config) ?: return 0L
        return compileStatement(
            "SELECT COUNT(*) FROM history_tracks t JOIN history_plays p ON p.track = t.id WHERE t.song_key = ?"
        ).use { it.bindBlob(1, keyBytes); it.simpleQueryForLong() }
    }
    val song = hashLiteral(track.identity)
    val where = if (resolveText && track.recordingMbid == null) {
        rawQuery("""SELECT DISTINCT hex(t.song_key) FROM history_tracks t WHERE t.text_key = $song
            AND EXISTS (SELECT 1 FROM history_plays p WHERE p.track = t.id) LIMIT 2""", null).use { rows ->
            if (rows.moveToFirst()) {
                val matched = rows.getString(0)
                if (rows.moveToNext()) song else "X'$matched'"
            } else song
        }
    } else song
    return compileStatement("""SELECT COUNT(*) FROM history_tracks t
        JOIN history_plays p ON p.track = t.id WHERE t.song_key = $where""").use(SQLiteStatement::simpleQueryForLong)
}

private fun hashLiteral(value: String) = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8)).joinToString("", "X'", "'") { "%02x".format(it) }

internal fun SQLiteDatabase.listeningChart(
    query: ListeningChartKey,
    calendar: FootprintCalendar,
): List<ListeningRank> {
    val from = if (query.range.days == 0) 0L else calendar.startOfDay(calendar.today.minusDays(query.range.days - 1L))
    return historyRanks(query.dimension, "p.at >= $from AND p.at < ${calendar.startOfDay(calendar.today.plusDays(1))}",
        query.limit)
}

internal fun SQLiteDatabase.listeningMemoryTracks(stats: FootprintStats): Map<Int, FootprintMemoryTracks> =
    stats.memories.associate { memory ->
        val calendar = stats.calendar
        val center = memory.center(stats.today)
        val start = calendar.startOfDay(center)
        val end = calendar.startOfDay(center.plusDays(1))
        val sameDay = if (memory.sameDay > 0L) historyRanks(ListeningChartDimension.SONG, "p.at >= $start AND p.at < $end", 3)
            else emptyList()
        val from = calendar.startOfDay(center.minusDays(7))
        val until = calendar.startOfDay(center.plusDays(8))
        val window = if (memory.date == null) "p.at >= $from AND p.at < $until"
            else "p.at >= $from AND p.at < $until AND (p.at < $start OR p.at >= $end)"
        memory.year to FootprintMemoryTracks(sameDay, historyRanks(ListeningChartDimension.SONG, window, 3))
    }

private fun SQLiteDatabase.historyRanks(dimension: ListeningChartDimension, where: String, limit: Int): List<ListeningRank> {
    if (hasLocalMergeSchema()) return localHistoryRanks(dimension, where, limit)
    val trackCounts = "SELECT p.track AS track_id, COUNT(*) AS cnt FROM history_plays p WHERE $where GROUP BY p.track"
    val aggregation = when (dimension) {
        ListeningChartDimension.ARTIST -> """SELECT MIN(a.id) id, SUM(tc.cnt) count FROM track_counts tc
            JOIN history_tracks t ON t.id = tc.track_id
            JOIN history_credit_artists ca ON ca.credit = t.credit
            JOIN history_artists a ON a.id = ca.artist
            GROUP BY a.identity"""
        ListeningChartDimension.ALBUM -> """SELECT MIN(t.id) id, SUM(tc.cnt) count FROM track_counts tc
            JOIN history_tracks t ON t.id = tc.track_id
            JOIN history_releases r ON r.id = t.release
            WHERE r.title <> '' GROUP BY r.album_key"""
        ListeningChartDimension.SONG -> """SELECT MIN(t.id) id, SUM(tc.cnt) count FROM track_counts tc
            JOIN history_tracks t ON t.id = tc.track_id
            WHERE t.title <> '' GROUP BY t.song_key"""
    }
    val select = when (dimension) {
        ListeningChartDimension.ARTIST -> "a.name, NULL, NULL FROM ranks JOIN history_artists a ON a.id = ranks.id"
        ListeningChartDimension.ALBUM -> """r.title, c.label, NULL FROM ranks JOIN history_tracks t ON t.id = ranks.id
            JOIN history_credits c ON c.id = t.credit JOIN history_releases r ON r.id = t.release"""
        ListeningChartDimension.SONG -> """t.title, c.label, t.mbid FROM ranks JOIN history_tracks t ON t.id = ranks.id
            JOIN history_credits c ON c.id = t.credit"""
    }
    return rawQuery("""WITH track_counts AS ($trackCounts), ranks AS ($aggregation) SELECT ranks.count, $select
        ORDER BY ranks.count DESC, 2 COLLATE NOCASE, 3 COLLATE NOCASE, 4, ranks.id LIMIT $limit""", null).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.rank()) }
    }
}

private fun Cursor.rank() = ListeningRank(getString(1), getLong(0), getString(2), getString(3))

private fun SQLiteDatabase.localHistoryRanks(
    dimension: ListeningChartDimension,
    where: String,
    limit: Int,
): List<ListeningRank> {
    val safeLimit = limit.coerceAtLeast(1)
    val cutoffOffset = safeLimit - 1
    val tieCap = maxOf(safeLimit * 4, 200)
    val sql = when (dimension) {
        ListeningChartDimension.ARTIST -> """
            WITH track_counts AS (
                SELECT p.track AS track_id, COUNT(*) AS cnt
                FROM history_plays p
                WHERE $where
                GROUP BY p.track
            ),
            credit_canon AS (
                SELECT DISTINCT ca.credit, a.canonical_key
                FROM history_credit_artists ca
                JOIN history_artists a ON a.id = ca.artist
                WHERE a.name <> ''
            ),
            counts AS (
                SELECT cc.canonical_key AS ck, SUM(tc.cnt) AS count
                FROM track_counts tc
                JOIN history_tracks t ON t.id = tc.track_id
                JOIN credit_canon cc ON cc.credit = t.credit
                GROUP BY cc.canonical_key
            ),
            cutoff AS (
                SELECT count AS min_count FROM counts ORDER BY count DESC LIMIT 1 OFFSET $cutoffOffset
            ),
            top_counts AS (
                SELECT ck, count FROM counts
                WHERE count > COALESCE((SELECT min_count FROM cutoff), 0)
                UNION ALL
                SELECT ck, count FROM (
                    SELECT ck, count FROM counts
                    WHERE count = (SELECT min_count FROM cutoff)
                    ORDER BY ck
                    LIMIT $tieCap
                )
            ),
            rep AS (
                SELECT a.canonical_key AS ck, a.name AS disp_name, a.group_id AS gid,
                    ROW_NUMBER() OVER (PARTITION BY a.canonical_key ORDER BY COUNT(p.at) DESC, MAX(p.at) DESC, a.id ASC) AS rn,
                    COUNT(*) OVER (PARTITION BY a.canonical_key) AS variants
                FROM history_artists a
                JOIN history_credit_artists ca ON ca.artist = a.id
                JOIN history_tracks t ON t.credit = ca.credit
                JOIN history_plays p ON p.track = t.id
                WHERE a.name <> '' AND a.canonical_key IN (SELECT ck FROM top_counts)
                GROUP BY a.id
            )
            SELECT c.count, COALESCE(g.display_name, rep.disp_name), NULL, NULL, lower(hex(c.ck)), g.id, rep.variants
            FROM top_counts c
            JOIN rep ON rep.ck = c.ck AND rep.rn = 1
            LEFT JOIN local_merge_groups g ON g.id = rep.gid
            ORDER BY c.count DESC, 2 COLLATE NOCASE, c.ck
            LIMIT $safeLimit
        """
        ListeningChartDimension.ALBUM -> """
            WITH track_counts AS (
                SELECT p.track AS track_id, COUNT(*) AS cnt
                FROM history_plays p
                WHERE $where
                GROUP BY p.track
            ),
            counts AS (
                SELECT r.album_key AS ck, SUM(tc.cnt) AS count
                FROM track_counts tc
                JOIN history_tracks t ON t.id = tc.track_id
                JOIN history_releases r ON r.id = t.release
                WHERE r.title IS NOT NULL AND r.title <> ''
                GROUP BY r.album_key
            ),
            cutoff AS (
                SELECT count AS min_count FROM counts ORDER BY count DESC LIMIT 1 OFFSET $cutoffOffset
            ),
            top_counts AS (
                SELECT ck, count FROM counts
                WHERE count > COALESCE((SELECT min_count FROM cutoff), 0)
                UNION ALL
                SELECT ck, count FROM (
                    SELECT ck, count FROM counts
                    WHERE count = (SELECT min_count FROM cutoff)
                    ORDER BY ck
                    LIMIT $tieCap
                )
            ),
            by_raw AS (
                SELECT r.album_key AS ck, lower(r.title) || char(0) || lower(COALESCE(r.raw_artist, cr.label)) AS rk,
                    r.title AS disp_name, COALESCE(r.raw_artist, cr.label) AS disp_artist, r.group_id AS gid,
                    COUNT(p.at) AS cnt, MAX(p.at) AS latest, MIN(r.id) AS min_id
                FROM history_releases r
                JOIN history_tracks t ON t.release = r.id
                JOIN history_credits cr ON cr.id = t.credit
                JOIN history_plays p ON p.track = t.id
                WHERE r.title IS NOT NULL AND r.title <> '' AND r.album_key IN (SELECT ck FROM top_counts)
                GROUP BY r.album_key, rk
            ),
            rep AS (
                SELECT ck, disp_name, disp_artist, gid,
                    ROW_NUMBER() OVER (PARTITION BY ck ORDER BY cnt DESC, latest DESC, min_id ASC) AS rn,
                    COUNT(*) OVER (PARTITION BY ck) AS variants
                FROM by_raw
            )
            SELECT c.count, COALESCE(g.display_name, rep.disp_name), COALESCE(g.display_artist, rep.disp_artist), NULL, lower(hex(c.ck)), g.id, rep.variants
            FROM top_counts c
            JOIN rep ON rep.ck = c.ck AND rep.rn = 1
            LEFT JOIN local_merge_groups g ON g.id = rep.gid
            ORDER BY c.count DESC, 2 COLLATE NOCASE, 3 COLLATE NOCASE, c.ck
            LIMIT $safeLimit
        """
        ListeningChartDimension.SONG -> """
            WITH track_counts AS (
                SELECT p.track AS track_id, COUNT(*) AS cnt
                FROM history_plays p
                WHERE $where
                GROUP BY p.track
            ),
            counts AS (
                SELECT t.song_key AS ck, SUM(tc.cnt) AS count
                FROM track_counts tc
                JOIN history_tracks t ON t.id = tc.track_id
                WHERE t.title <> ''
                GROUP BY t.song_key
            ),
            cutoff AS (
                SELECT count AS min_count FROM counts ORDER BY count DESC LIMIT 1 OFFSET $cutoffOffset
            ),
            top_counts AS (
                SELECT ck, count FROM counts
                WHERE count > COALESCE((SELECT min_count FROM cutoff), 0)
                UNION ALL
                SELECT ck, count FROM (
                    SELECT ck, count FROM counts
                    WHERE count = (SELECT min_count FROM cutoff)
                    ORDER BY ck
                    LIMIT $tieCap
                )
            ),
            by_raw AS (
                SELECT t.song_key AS ck, t.text_key AS rk, t.title AS disp_name, cr.label AS disp_artist, t.group_id AS gid,
                    COUNT(p.at) AS cnt, MAX(p.at) AS latest, MIN(t.id) AS min_id
                FROM history_tracks t
                JOIN history_credits cr ON cr.id = t.credit
                JOIN history_plays p ON p.track = t.id
                WHERE t.title <> '' AND t.song_key IN (SELECT ck FROM top_counts)
                GROUP BY t.song_key, t.text_key
            ),
            rep AS (
                SELECT ck, disp_name, disp_artist, gid,
                    ROW_NUMBER() OVER (PARTITION BY ck ORDER BY cnt DESC, latest DESC, min_id ASC) AS rn,
                    COUNT(*) OVER (PARTITION BY ck) AS variants
                FROM by_raw
            )
            SELECT c.count, COALESCE(g.display_name, rep.disp_name), COALESCE(g.display_artist, rep.disp_artist), NULL, lower(hex(c.ck)), g.id, rep.variants
            FROM top_counts c
            JOIN rep ON rep.ck = c.ck AND rep.rn = 1
            LEFT JOIN local_merge_groups g ON g.id = rep.gid
            ORDER BY c.count DESC, 2 COLLATE NOCASE, 3 COLLATE NOCASE, c.ck
            LIMIT $safeLimit
        """
    }
    return rawQuery(sql, null).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    ListeningRank(
                        name = cursor.getString(1),
                        count = cursor.getLong(0),
                        artist = cursor.getString(2),
                        recordingMbid = cursor.getString(3),
                        canonicalKey = cursor.getString(4),
                        groupId = cursor.takeUnless { it.isNull(5) }?.getLong(5),
                        variantCount = cursor.getInt(6).coerceAtLeast(1),
                    )
                )
            }
        }
    }
}
