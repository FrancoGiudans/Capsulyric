package com.example.islandlyrics.integration.scrobble

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteStatement
import android.util.LruCache
import com.example.islandlyrics.integration.listenbrainz.listeningCoverUrl
import java.security.MessageDigest
import org.json.JSONArray

internal const val LOCAL_HISTORY_PAGE_SIZE = 20
internal const val LOCAL_HISTORY_GROUP_BATCH = 20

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

internal fun SQLiteDatabase.createListeningHistory() {
    execSQL("""CREATE TABLE IF NOT EXISTS history_credits (
        id INTEGER PRIMARY KEY, signature BLOB NOT NULL UNIQUE, label TEXT NOT NULL
    )""")
    execSQL("""CREATE TABLE IF NOT EXISTS history_artists (
        id INTEGER PRIMARY KEY, identity BLOB NOT NULL UNIQUE, name TEXT NOT NULL, mbid TEXT
    )""")
    execSQL("""CREATE TABLE IF NOT EXISTS history_credit_artists (
        credit INTEGER NOT NULL, artist INTEGER NOT NULL, position INTEGER NOT NULL,
        PRIMARY KEY (credit, artist)
    ) WITHOUT ROWID""")
    execSQL("""CREATE TABLE IF NOT EXISTS history_releases (
        id INTEGER PRIMARY KEY, signature BLOB NOT NULL UNIQUE, album_key BLOB NOT NULL, title TEXT,
        mbid TEXT, group_mbid TEXT, cover_release TEXT, cover_id INTEGER
    )""")
    execSQL("""CREATE TABLE IF NOT EXISTS history_tracks (
        id INTEGER PRIMARY KEY, signature BLOB NOT NULL UNIQUE, song_key BLOB NOT NULL, text_key BLOB NOT NULL,
        title TEXT NOT NULL, credit INTEGER NOT NULL, release INTEGER, mbid TEXT
    )""")
    execSQL("""CREATE TABLE IF NOT EXISTS history_plays (
        at INTEGER NOT NULL, event BLOB NOT NULL, track INTEGER NOT NULL, run_size INTEGER,
        PRIMARY KEY (at, event)
    ) WITHOUT ROWID""")
    execSQL("CREATE INDEX IF NOT EXISTS history_play_track ON history_plays(track, at)")
    execSQL("CREATE INDEX IF NOT EXISTS history_run_head ON history_plays(at, event) WHERE run_size IS NOT NULL")
    execSQL("CREATE INDEX IF NOT EXISTS history_song ON history_tracks(song_key)")
    execSQL("CREATE INDEX IF NOT EXISTS history_track_text ON history_tracks(text_key)")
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
        // Include both neighboring runs, since the new records can split or merge them.
        val newer = playPosition("at > $through", ascending = true)?.let(::runHead)
        val older = playPosition("at < $from", ascending = false)?.let(::runHead)
        val lower = older?.let { playPosition("(at, event) < ${it.sql}", false, heads = true) }
        delete("history_plays", "at BETWEEN ? AND ?", arrayOf(from.toString(), through.toString()))
        listOfNotNull(newer?.let { "(p.at, p.event) <= ${it.sql}" }, lower?.let { "(p.at, p.event) > ${it.sql}" })
            .joinToString(" AND ")
    }
    HistoryWriter(this).use { writer ->
        read { listen ->
            checkActive()
            if (listen.at <= through && (from == null || listen.at >= from)) writer.add(listen)
        }
    }
    rebuildRuns(bounds, checkActive)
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
    private val statements = mutableListOf<SQLiteStatement>()
    private fun statement(sql: String) = db.compileStatement(sql).also(statements::add)
    private val play = statement("INSERT OR IGNORE INTO history_plays(at, event, track) VALUES (?, ?, ?)")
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
    private val tracks = LruCache<ListeningTrack, Long>(1024)
    private val digest = MessageDigest.getInstance("SHA-256")

    fun add(listen: FootprintListen) {
        val metadata = listen.track ?: EMPTY_TRACK
        val id = tracks.get(metadata) ?: saveTrack(metadata).also { tracks.put(metadata, it) }
        play.bindLong(1, listen.at)
        play.bindBlob(2, hash(listen.recordingKey).copyOf(16))
        play.bindLong(3, id)
        play.executeInsert()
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
                value.coverReleaseMbid, value.coverId))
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
            credits.forEachIndexed { index, value ->
                artist.bindString(2, value.name)
                artist.bindText(3, value.mbid)
                val key = hash(value.mbid?.normalized() ?: value.name.normalized())
                link.bindLong(1, creditRow)
                link.bindLong(2, ensure(artist, artistId, key))
                link.bindLong(3, index.toLong())
                link.executeInsert()
            }
            creditRow
        } else creditId.find(creditKey)
        track.bindBlob(2, hash(value.identity))
        track.bindBlob(3, hash(recordingIdentity(value.title, value.artist, null)))
        track.bindString(4, value.title)
        track.bindLong(5, creditReference)
        if (album == null) track.bindNull(6) else track.bindLong(6, album)
        track.bindText(7, value.recordingMbid)
        return ensure(track, trackId, signature(value.title, creditReference, album, value.recordingMbid))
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

private fun SQLiteDatabase.historyRows(where: String, limit: String): List<HistoryRow> {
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

internal fun SQLiteDatabase.listeningSongCount(track: ListeningTrack, resolveText: Boolean = false): Long {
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
    val plays = "FROM history_plays p JOIN history_tracks t ON t.id = p.track"
    val aggregation = when (dimension) {
        ListeningChartDimension.ARTIST -> """SELECT MIN(a.id) id, COUNT(*) count $plays
            JOIN history_credit_artists ca ON ca.credit = t.credit JOIN history_artists a ON a.id = ca.artist
            WHERE $where GROUP BY a.identity"""
        ListeningChartDimension.ALBUM -> """SELECT MIN(t.id) id, COUNT(*) count $plays
            JOIN history_releases r ON r.id = t.release WHERE $where AND r.title <> '' GROUP BY r.album_key"""
        ListeningChartDimension.SONG -> """SELECT MIN(t.id) id, COUNT(*) count $plays
            WHERE $where AND t.title <> '' GROUP BY t.song_key"""
    }
    val select = when (dimension) {
        ListeningChartDimension.ARTIST -> "a.name, NULL, NULL FROM ranks JOIN history_artists a ON a.id = ranks.id"
        ListeningChartDimension.ALBUM -> """r.title, c.label, NULL FROM ranks JOIN history_tracks t ON t.id = ranks.id
            JOIN history_credits c ON c.id = t.credit JOIN history_releases r ON r.id = t.release"""
        ListeningChartDimension.SONG -> """t.title, c.label, t.mbid FROM ranks JOIN history_tracks t ON t.id = ranks.id
            JOIN history_credits c ON c.id = t.credit"""
    }
    return rawQuery("""WITH ranks AS ($aggregation) SELECT ranks.count, $select
        ORDER BY ranks.count DESC, 2 COLLATE NOCASE, 3 COLLATE NOCASE, 4, ranks.id LIMIT $limit""", null).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.rank()) }
    }
}

private fun Cursor.rank() = ListeningRank(getString(1), getLong(0), getString(2), getString(3))
