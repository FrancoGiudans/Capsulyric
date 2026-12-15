package com.example.islandlyrics.integration.scrobble

import java.io.InputStream
import java.io.PushbackInputStream
import java.io.PushbackReader
import java.io.Reader
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import kotlin.coroutines.cancellation.CancellationException
import org.json.JSONObject

internal data class ApplePlaybackFragment(
    val startedMs: Long,
    val endedMs: Long?,
    val startPosition: Long?,
    val endPosition: Long?,
    val paused: Boolean,
    val session: String?,
) {
    fun toJson() = JSONObject().put("start", startedMs).put("end", endedMs)
        .put("start_position", startPosition).put("end_position", endPosition).put("pause", paused).put("session", session)
}

internal fun JSONObject.toAppleFragment() = ApplePlaybackFragment(
    getLong("start"), transferLong("end"), transferLong("start_position"), transferLong("end_position"),
    getBoolean("pause"), optString("session").takeIf(String::isNotBlank),
)

/** Reads Apple Music privacy exports (.zip or .csv), matching companion daily tracks, library tracks, and album containers. */
internal class AppleMusicHistoryImporter {
    private val artistByTitle = HashMap<String, String>()
    private val artistByBaseTitle = HashMap<String, String>()
    private val artistByAlbumTitle = HashMap<Pair<String, String>, String>()
    private val artistByCatalogId = HashMap<String, String>()
    private val albumArtistByAlbum = HashMap<String, String>()
    private val descriptionByCatalogId = HashMap<String, String>()

    fun isActivity(read: Reader): Boolean = runCatching {
        AppleColumns(AppleCsv(read).next().orEmpty()).isActivity
    }.getOrDefault(false)

    fun importMetadataStream(
        raw: InputStream,
        checkActive: () -> Unit = {},
        maxStreamBytes: Long = MAX_APPLE_STREAM_BYTES,
    ) {
        visitAppleStreams(
            raw = raw,
            budget = AppleStreamBudget(maxBytes = maxStreamBytes),
            depth = 0,
            includeLibraryJson = true,
            checkActive = checkActive,
            consumeCsv = { reader -> readMetadataIfApplicable(reader, checkActive) },
            consumeLibraryJson = { reader -> readLibraryTracksJson(reader, checkActive) },
        )
    }

    fun importActivityStream(
        raw: InputStream,
        checkActive: () -> Unit = {},
        emit: (HistoryTransferPlay) -> Boolean,
    ): Pair<Int, HistoryTransferCounts> {
        var tables = 0
        var counts = HistoryTransferCounts()
        visitAppleStreams(
            raw = raw,
            budget = AppleStreamBudget(maxBytes = MAX_APPLE_STREAM_BYTES),
            depth = 0,
            includeLibraryJson = false,
            checkActive = checkActive,
            consumeCsv = { reader ->
                readActivityIfApplicable(reader, checkActive, emit)?.let { tableCounts ->
                    tables++
                    counts += tableCounts
                }
            },
        )
        return tables to counts
    }

    fun readMetadata(read: Reader, checkActive: () -> Unit = {}) {
        val csv = AppleCsv(read)
        val columns = AppleColumns(csv.next().orEmpty())
        if (!columns.isMetadata) throw invalidAppleFile()
        consumeMetadataRows(csv, columns, checkActive)
    }

    private fun readMetadataIfApplicable(read: Reader, checkActive: () -> Unit) {
        val csv = AppleCsv(read)
        val header = nextCsvOrNull(csv) ?: return
        val columns = AppleColumns(header)
        if (columns.isMetadata) consumeMetadataRows(csv, columns, checkActive)
    }

    internal fun readLibraryTracksJson(read: Reader, checkActive: () -> Unit = {}) {
        val parser = AppleLibraryJsonArrayReader(read)
        try {
            if (!parser.beginArray()) return
            var index = 0
            while (parser.hasNextObject()) {
                if (index and 127 == 0) checkActive()
                index++
                if (index > MAX_LIBRARY_TRACK_RECORDS) {
                    parser.skipObject()
                    continue
                }
                val item = parser.readTrackObject(RELEVANT_LIBRARY_KEYS)
                val title = item["Title"]?.trim().orEmpty()
                val artist = item["Artist"]?.trim().orEmpty()
                val album = item["Album"]?.trim()?.takeIf(String::isNotEmpty)
                val albumArtist = item["Album Artist"]?.trim()?.takeIf(String::isNotEmpty)
                val isCompilation = item["Is Part of Compilation"]?.equals("true", ignoreCase = true) == true
                if (title.isEmpty() || artist.isEmpty()) continue
                if (listOf(title, artist, album.orEmpty()).any { it.length > MAX_LISTENING_TEXT_BYTES }) continue
                val normTitle = title.normalized()
                val normBase = stripTrailingBrackets(title).normalized()
                rememberUnique(artistByTitle, normTitle, artist)
                if (normBase.isNotEmpty()) rememberUnique(artistByBaseTitle, normBase, artist)
                if (album != null) {
                    val normAlbum = album.normalized()
                    rememberUnique(artistByAlbumTitle, normAlbum to normTitle, artist)
                    if (normBase.isNotEmpty()) rememberUnique(artistByAlbumTitle, normAlbum to normBase, artist)
                    if (albumArtist != null && !isCompilation && !isVariousArtists(albumArtist) &&
                        albumArtist.length <= MAX_LISTENING_TEXT_BYTES
                    ) {
                        rememberUnique(albumArtistByAlbum, normAlbum, albumArtist)
                    }
                }
                for (idKey in LIBRARY_ID_KEYS) {
                    val rawId = item[idKey]?.trim()?.takeIf { it.isNotEmpty() && it != "null" && it.length <= 128 }
                    if (rawId != null) rememberUnique(artistByCatalogId, rawId, artist)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: HistoryTransferFailure) {
            throw failure
        } catch (_: Exception) {
            return
        }
    }

    private fun consumeMetadataRows(csv: AppleCsv, columns: AppleColumns, checkActive: () -> Unit) {
        if (columns.isContainerDetails) {
            consumeContainerDetailsRows(csv, columns, checkActive)
            return
        }
        while (true) {
            checkActive()
            val row = nextCsvOrNull(csv) ?: return
            val description = columns.get(row, "Track Description")
            val catalog = columns.catalogId(row)
            if (catalog != null && description != null && description.length <= MAX_LISTENING_TEXT_BYTES * 2) {
                rememberUnique(descriptionByCatalogId, catalog, description)
            }
            val title = columns.get(row, *TITLE_COLUMNS)
            val album = columns.get(row, *ALBUM_COLUMNS)
            val value = columns.get(row, *ARTIST_COLUMNS)
            if (!title.isNullOrBlank()) {
                val artist = value ?: descriptionArtist(description, title)
                if (!artist.isNullOrBlank() &&
                    listOf(title, artist, album.orEmpty()).all { it.length <= MAX_LISTENING_TEXT_BYTES }
                ) {
                    recordTrackMetadata(title, artist, album, catalog)
                }
            } else if (description != null && description.length <= MAX_LISTENING_TEXT_BYTES * 2) {
                indexHyphenatedDescription(description) { candidateArtist, candidateTitle ->
                    if (candidateArtist.length <= MAX_LISTENING_TEXT_BYTES &&
                        candidateTitle.length <= MAX_LISTENING_TEXT_BYTES
                    ) {
                        recordTrackMetadata(candidateTitle, candidateArtist, album, catalog)
                    }
                }
            }
        }
    }

    private fun recordTrackMetadata(title: String, artist: String, album: String?, catalog: String?) {
        val normName = title.normalized()
        val normBase = stripTrailingBrackets(title).normalized()
        rememberUnique(artistByTitle, normName, artist)
        if (normBase.isNotEmpty()) rememberUnique(artistByBaseTitle, normBase, artist)
        if (album != null) {
            val normAlbum = album.normalized()
            rememberUnique(artistByAlbumTitle, normAlbum to normName, artist)
            if (normBase.isNotEmpty()) rememberUnique(artistByAlbumTitle, normAlbum to normBase, artist)
        }
        if (catalog != null) rememberUnique(artistByCatalogId, catalog, artist)
    }

    private fun consumeContainerDetailsRows(csv: AppleCsv, columns: AppleColumns, checkActive: () -> Unit) {
        while (true) {
            checkActive()
            val row = nextCsvOrNull(csv) ?: return
            val containerType = columns.get(row, "Container Type")?.uppercase(Locale.ROOT)
            if (containerType != "ALBUM") continue
            val desc = columns.get(row, "Container Description") ?: continue
            if (desc.length <= MAX_LISTENING_TEXT_BYTES * 2) {
                indexHyphenatedDescription(desc) { candidateArtist, candidateAlbum ->
                    if (!isVariousArtists(candidateArtist) &&
                        candidateArtist.length <= MAX_LISTENING_TEXT_BYTES &&
                        candidateAlbum.length <= MAX_LISTENING_TEXT_BYTES
                    ) {
                        rememberUnique(albumArtistByAlbum, candidateAlbum.normalized(), candidateArtist)
                    }
                }
            }
        }
    }

    private inline fun indexHyphenatedDescription(
        description: String,
        record: (artist: String, titleOrAlbum: String) -> Unit,
    ) {
        var searchFrom = 0
        var splits = 0
        while (splits < 4) {
            val idx = description.indexOf(" - ", searchFrom)
            if (idx < 0) break
            val left = description.substring(0, idx).trim()
            val right = description.substring(idx + 3).trim()
            if (left.isNotEmpty() && right.isNotEmpty()) {
                record(left, right)
            }
            searchFrom = idx + 3
            splits++
        }
    }

    fun readActivity(
        read: Reader,
        checkActive: () -> Unit = {},
        emit: (HistoryTransferPlay) -> Boolean,
    ): HistoryTransferCounts {
        val csv = AppleCsv(read)
        val columns = AppleColumns(csv.next().orEmpty())
        if (!columns.isActivity) throw invalidAppleFile()
        return consumeActivityRows(csv, columns, checkActive, emit)
    }

    private fun readActivityIfApplicable(
        read: Reader,
        checkActive: () -> Unit,
        emit: (HistoryTransferPlay) -> Boolean,
    ): HistoryTransferCounts? {
        val csv = AppleCsv(read)
        val header = nextCsvOrNull(csv) ?: return null
        val columns = AppleColumns(header)
        if (!columns.isActivity) return null
        return consumeActivityRows(csv, columns, checkActive, emit)
    }

    private fun consumeActivityRows(
        csv: AppleCsv,
        columns: AppleColumns,
        checkActive: () -> Unit,
        emit: (HistoryTransferPlay) -> Boolean,
    ): HistoryTransferCounts {
        var report = HistoryTransferCounts()
        while (true) {
            checkActive()
            val row = csv.next() ?: return report
            if (row.all(String::isBlank)) continue
            if (row.size != columns.size) {
                report = report.copy(invalid = report.invalid + 1)
                continue
            }
            val type = columns.get(row, "Event Type")?.uppercase(Locale.ROOT)
            val kind = columns.get(row, "Media Type", "Content Type", "Item Type")?.uppercase(Locale.ROOT)
            if (type in NON_PLAY_EVENTS || kind in NON_SONG_TYPES) {
                report = report.copy(skipped = report.skipped + 1)
                continue
            }
            val title = columns.get(row, *TITLE_COLUMNS)
            val album = columns.get(row, *ALBUM_COLUMNS)
            val catalog = columns.catalogId(row)
            val artist = title?.let { name -> resolveArtist(columns, row, name, album, catalog) }
            val started = appleTimestamp(columns.get(row, "Event Start Timestamp", "Event Start Time", "Start Timestamp"))
            val ended = appleTimestamp(columns.get(row, "Event End Timestamp", "Event End Time", "End Timestamp"))
            val duration = columns.get(row, "Media Duration In Milliseconds", "Media Duration Milliseconds",
                "Media Duration (ms)", "Track Duration Milliseconds")?.toLongOrNull()
            val listened = columns.get(row, "Play Duration Milliseconds", "Play Duration In Milliseconds",
                "Play Duration (ms)", "Playback Duration Milliseconds")?.toLongOrNull()
            if (title == null || started == null || started < 0 || started / 1_000 > MAX_LISTENING_EPOCH_SECONDS ||
                ended != null && ended < started || listened == null || listened !in 0..MAX_SINGLE_PLAY_MS ||
                duration == null || duration !in 1..2_073_600_000L
            ) {
                report = report.copy(invalid = report.invalid + 1)
                continue
            }
            if (artist == null) {
                report = report.copy(missingArtist = report.missingArtist + 1)
                continue
            }
            if (listened == 0L || duration < LOCAL_MIN_DURATION_MS) {
                report = report.copy(short = report.short + 1)
                continue
            }
            val at = started / 1_000
            val position = columns.get(row, "Start Position In Milliseconds", "Start Position Milliseconds",
                "Start Position (ms)")?.toLongOrNull()?.takeIf { it in 0..duration }
            val endPosition = columns.get(row, "End Position In Milliseconds", "End Position Milliseconds",
                "End Position (ms)")?.toLongOrNull()?.takeIf { it in 0..duration }
            val reason = columns.get(row, "End Reason Type", "End Reason")?.uppercase(Locale.ROOT)
            val id = columns.get(row, "Event ID", "Playback Event ID", "Play Event ID")
            val eventKey = if (id != null) historySourceDigest("apple.event", id)
            else historySourceDigest("apple.activity", started.toString(), ended?.toString().orEmpty(),
                catalog ?: title.normalized(), album.orEmpty().normalized(), position?.toString().orEmpty(),
                endPosition?.toString().orEmpty(), listened.toString())
            val session = columns.get(row, "Playback Session ID", "Play Session ID", "Session ID")
                ?.let { historySourceDigest("apple.session", it) }
            val event = LocalListeningEvent(at, eventKey.historyHexBytes(), ListeningTrack(title, artist, album),
                null, duration, listened.coerceAtMost(duration),
                LocalListeningCanonicalizer.normalizeIsrc(columns.get(row, "ISRC")),
                catalog?.let { LocalListeningCanonicalizer.normalizeProviderRef("applemusic", it) })
            if (!event.hasTransferMetadata()) {
                report = report.copy(invalid = report.invalid + 1)
                continue
            }
            val key = HistorySourceKey(HistorySource.APPLE, "", 0L, eventKey)
            val fragment = ApplePlaybackFragment(started, ended, position, endPosition, reason in PAUSE_REASONS, session)
            if (!emit(HistoryTransferPlay(event, listOf(key), fragment = fragment))) {
                report = report.copy(present = report.present + 1)
            }
        }
    }

    private fun resolveArtist(
        columns: AppleColumns,
        row: List<String>,
        title: String,
        album: String?,
        catalog: String?,
    ): String? {
        columns.get(row, *ARTIST_COLUMNS)?.let { return it }
        descriptionArtist(columns.get(row, "Track Description"), title)?.let { return it }
        if (catalog != null) {
            artistByCatalogId[catalog]?.takeIf(String::isNotBlank)?.let { return it }
            descriptionByCatalogId[catalog]?.takeIf(String::isNotBlank)
                ?.let { descriptionArtist(it, title) }?.let { return it }
        }
        val normalizedTitle = title.normalized()
        val normalizedAlbum = album?.normalized()
        if (normalizedAlbum != null && artistByAlbumTitle.containsKey(normalizedAlbum to normalizedTitle)) {
            artistByAlbumTitle[normalizedAlbum to normalizedTitle]?.takeIf(String::isNotBlank)?.let { return it }
        }
        artistByTitle[normalizedTitle]?.takeIf(String::isNotBlank)?.let { return it }

        val normalizedBase = stripTrailingBrackets(title).normalized()
        if (normalizedAlbum != null && normalizedBase.isNotEmpty() &&
            artistByAlbumTitle.containsKey(normalizedAlbum to normalizedBase)
        ) {
            artistByAlbumTitle[normalizedAlbum to normalizedBase]?.takeIf(String::isNotBlank)?.let { return it }
        }
        if (normalizedBase.isNotEmpty()) {
            artistByBaseTitle[normalizedBase]?.takeIf(String::isNotBlank)?.let { return it }
        }
        if (normalizedAlbum != null) {
            albumArtistByAlbum[normalizedAlbum]?.takeIf(String::isNotBlank)?.let { return it }
        }
        if (columns.get(row, "Container Type")?.equals("ALBUM", ignoreCase = true) == true) {
            columns.get(row, "Container Artist Name")?.takeIf { !isVariousArtists(it) }?.let { return it }
        }
        return null
    }

    private fun descriptionArtist(description: String?, title: String): String? {
        if (description == null) return null
        val suffix = " - $title"
        return description.takeIf { it.endsWith(suffix, ignoreCase = true) }
            ?.dropLast(suffix.length)?.trim()?.takeIf(String::isNotBlank)
    }

    private companion object {
        val TITLE_COLUMNS = arrayOf("Song Name", "Content Name", "Track Name", "Title")
        val ARTIST_COLUMNS = arrayOf("Artist Name", "Track Artist Name", "Song Artist Name", "Artist", "Artists")
        val ALBUM_COLUMNS = arrayOf("Album Name", "Album", "Release Name")
        val LIBRARY_ID_KEYS = arrayOf("Apple Music Track Identifier", "Track Identifier", "Purchased Track Identifier")
        val RELEVANT_LIBRARY_KEYS = setOf("Title", "Artist", "Album", "Album Artist", "Is Part of Compilation") + LIBRARY_ID_KEYS
        val NON_PLAY_EVENTS = setOf("PLAY_START", "LYRIC_DISPLAY", "TIMED_METADATA_PING", "NOW_PLAYING")
        val NON_SONG_TYPES = setOf("VIDEO", "MUSIC_VIDEO", "PODCAST", "PODCAST_EPISODE", "AUDIOBOOK")
        val PAUSE_REASONS = setOf("PAUSE", "PAUSED", "PLAYBACK_PAUSED", "USER_PAUSE", "USER_PAUSED",
            "PLAYBACK_INTERRUPTED", "MANUAL_PAUSE")
        val VARIOUS_ARTISTS = setOf("various artists", "various", "群星", "合辑", "合輯", "ヴァリアス・アーティスト", "n/a")
        val TRAILING_BRACKETS_REGEX = Regex("""(?:\s*[\(\[（【][^()\[\]（）【】]+[\)\]）】])+\s*$""")
        const val MAX_SINGLE_PLAY_MS = 86_400_000L
        const val MAX_LIBRARY_TRACK_RECORDS = 500_000

        fun stripTrailingBrackets(title: String): String =
            title.replace(TRAILING_BRACKETS_REGEX, "").trim().ifEmpty { title.trim() }

        fun isVariousArtists(artist: String): Boolean = artist.normalized() in VARIOUS_ARTISTS
    }
}

internal fun mergeAppleFragments(first: HistoryTransferPlay, next: HistoryTransferPlay): HistoryTransferPlay? {
    val before = first.fragment ?: return null
    val after = next.fragment ?: return null
    val ended = before.endedMs ?: return null
    val previousPosition = before.endPosition ?: return null
    val nextPosition = after.startPosition ?: return null
    if (!before.paused || after.startedMs - ended !in 0..30_000L || nextPosition < 1_000L ||
        kotlin.math.abs(previousPosition - nextPosition) > 1_000L ||
        before.session != null && after.session != null && before.session != after.session ||
        !compatibleHistoryTrack(first.event, next.event) || first.event.durationMs != next.event.durationMs ||
        first.event.providerTrackRef != null && next.event.providerTrackRef != null &&
        first.event.providerTrackRef != next.event.providerTrackRef
    ) return null
    val duration = requireNotNull(first.event.durationMs)
    val listened = requireNotNull(first.event.listenedMs) + requireNotNull(next.event.listenedMs)
    if (listened > duration * 2 || first.sources.size >= 100) return null
    return first.copy(event = first.event.copy(listenedMs = listened.coerceAtMost(duration)),
        sources = first.sources + next.sources, fragment = after)
}

private class AppleStreamBudget(
    var bytes: Long = 0L,
    var entries: Int = 0,
    val maxBytes: Long = MAX_APPLE_STREAM_BYTES,
)

private const val MAX_APPLE_STREAM_BYTES = 2_000_000_000L
private const val MAX_APPLE_ZIP_ENTRIES = 2_000
private const val MAX_APPLE_ZIP_DEPTH = 3

private fun visitAppleStreams(
    raw: InputStream,
    budget: AppleStreamBudget,
    depth: Int,
    includeLibraryJson: Boolean,
    checkActive: () -> Unit,
    consumeCsv: (Reader) -> Unit,
    consumeLibraryJson: (Reader) -> Unit = {},
) {
    val pushback = PushbackInputStream(raw.buffered(), 8)
    val header = ByteArray(8)
    var read = 0
    while (read < 8) {
        val count = pushback.read(header, read, 8 - read)
        if (count < 0) break
        read += count
    }
    if (read > 0) pushback.unread(header, 0, read)
    val isEmptyZip = read >= 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
        header[2] == 0x05.toByte() && header[3] == 0x06.toByte()
    if (isEmptyZip) return
    val isZip = read >= 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() &&
        header[2] == 0x03.toByte() && header[3] == 0x04.toByte()
    if (!isZip) {
        val bomOffset = if (read >= 3 && header[0] == 0xEF.toByte() &&
            header[1] == 0xBB.toByte() && header[2] == 0xBF.toByte()
        ) 3 else 0
        val firstNonWs = (bomOffset until read).map { header[it].toInt().toChar() }.firstOrNull { !it.isWhitespace() }
        val reader = BoundedNonClosingInputStream(pushback, budget).reader(Charsets.UTF_8)
        if (includeLibraryJson && firstNonWs == '[') consumeLibraryJson(reader) else consumeCsv(reader)
        return
    }
    if (depth >= MAX_APPLE_ZIP_DEPTH) throw invalidAppleFile()
    val zip = ZipInputStream(pushback, Charsets.UTF_8)
    while (true) {
        checkActive()
        val entry = try {
            zip.nextEntry
        } catch (_: Exception) {
            throw invalidAppleFile()
        } ?: break
        if (++budget.entries > MAX_APPLE_ZIP_ENTRIES) throw invalidAppleFile()
        val name = entry.name
        val baseName = name.substringAfterLast('/')
        if (!entry.isDirectory && !name.startsWith("__MACOSX/") && !baseName.startsWith(".") &&
            !isIgnoredAppleExportPath(name, baseName)
        ) {
            when {
                baseName.endsWith(".csv", ignoreCase = true) ->
                    consumeCsv(BoundedNonClosingInputStream(zip, budget).reader(Charsets.UTF_8))
                includeLibraryJson && baseName.equals("Apple Music Library Tracks.json", ignoreCase = true) ->
                    consumeLibraryJson(BoundedNonClosingInputStream(zip, budget).reader(Charsets.UTF_8))
                baseName.endsWith(".zip", ignoreCase = true) && depth + 1 < MAX_APPLE_ZIP_DEPTH &&
                    (!baseName.endsWith(".json.zip", ignoreCase = true) ||
                        (includeLibraryJson && baseName.equals("Apple Music Library Tracks.json.zip", ignoreCase = true))) ->
                    visitAppleStreams(
                        raw = BoundedNonClosingInputStream(zip, budget),
                        budget = budget,
                        depth = depth + 1,
                        includeLibraryJson = includeLibraryJson,
                        checkActive = checkActive,
                        consumeCsv = consumeCsv,
                        consumeLibraryJson = consumeLibraryJson,
                    )
            }
        }
        drainBoundedEntry(zip, budget, checkActive)
        try {
            zip.closeEntry()
        } catch (failure: HistoryTransferFailure) {
            throw failure
        } catch (_: Exception) {
            throw invalidAppleFile()
        }
    }
}

private fun drainBoundedEntry(zip: ZipInputStream, budget: AppleStreamBudget, checkActive: () -> Unit) {
    val bounded = BoundedNonClosingInputStream(zip, budget)
    val scratch = ByteArray(8192)
    while (true) {
        checkActive()
        if (bounded.read(scratch) < 0) break
    }
}

private fun nextCsvOrNull(csv: AppleCsv): List<String>? = try {
    csv.next()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: HistoryTransferFailure) {
    throw failure
} catch (_: Exception) {
    null
}

private fun isIgnoredAppleExportPath(fullPath: String, baseName: String): Boolean {
    val lowerPath = fullPath.lowercase(Locale.ROOT)
    val lowerBase = baseName.lowercase(Locale.ROOT)
    return "/stores activity/" in "/$lowerPath" ||
        "/apps and services analytics/" in "/$lowerPath" ||
        lowerBase.endsWith("click activity.csv")
}

/** Pure-Kotlin streaming JSON array-of-objects reader so large library exports never allocate a full DOM. */
private class AppleLibraryJsonArrayReader(read: Reader) {
    private val input = PushbackReader(read.buffered(), 1)
    private var firstChar = true
    private var expectFirstElement = true
    private var ended = false

    fun beginArray(): Boolean {
        val ch = nextNonWhitespace()
        return ch == '['.code
    }

    fun hasNextObject(): Boolean {
        if (ended) return false
        var ch = nextNonWhitespace()
        if (!expectFirstElement) {
            if (ch == ','.code) {
                ch = nextNonWhitespace()
            } else if (ch == ']'.code) {
                ended = true
                return false
            } else {
                throw invalidAppleFile()
            }
        }
        expectFirstElement = false
        while (ch >= 0 && ch != '{'.code) {
            if (ch == ']'.code) {
                ended = true
                return false
            }
            skipValueStartingAt(ch)
            val after = nextNonWhitespace()
            if (after == ','.code) ch = nextNonWhitespace()
            else {
                ended = true
                return false
            }
        }
        if (ch != '{'.code) {
            ended = true
            return false
        }
        return true
    }

    fun skipObject() {
        skipBraced('{'.code, '}'.code)
    }

    fun readTrackObject(relevantKeys: Set<String>): Map<String, String> {
        val out = HashMap<String, String>(relevantKeys.size)
        var firstField = true
        while (true) {
            var ch = nextNonWhitespace()
            if (firstField && ch == '}'.code) return out
            if (!firstField) {
                if (ch == '}'.code) return out
                if (ch != ','.code) throw invalidAppleFile()
                ch = nextNonWhitespace()
            }
            firstField = false
            if (ch != '"'.code) throw invalidAppleFile()
            val key = readJsonString(maxLen = 256)
            if (nextNonWhitespace() != ':'.code) throw invalidAppleFile()
            val valStart = nextNonWhitespace()
            if (key != null && key in relevantKeys) {
                readScalarValue(valStart)?.let { out[key] = it }
            } else {
                skipValueStartingAt(valStart)
            }
        }
    }

    private fun readScalarValue(first: Int): String? = when (first) {
        '"'.code -> readJsonString(maxLen = MAX_LISTENING_TEXT_BYTES * 2)
        '{'.code -> { skipBraced('{'.code, '}'.code); null }
        '['.code -> { skipBraced('['.code, ']'.code); null }
        else -> {
            val token = readPrimitiveToken(first)
            if (token == "null") null else token
        }
    }

    private fun skipValueStartingAt(first: Int) {
        when (first) {
            '"'.code -> readJsonString(maxLen = -1)
            '{'.code -> skipBraced('{'.code, '}'.code)
            '['.code -> skipBraced('['.code, ']'.code)
            else -> readPrimitiveToken(first)
        }
    }

    private fun skipBraced(open: Int, close: Int) {
        var depth = 1
        while (depth > 0) {
            val ch = readChar()
            if (ch < 0) throw invalidAppleFile()
            when (ch) {
                '"'.code -> readJsonString(maxLen = -1)
                open -> depth++
                close -> depth--
            }
        }
    }

    private fun readPrimitiveToken(first: Int): String {
        if (first < 0) throw invalidAppleFile()
        val sb = StringBuilder()
        var ch = first
        while (ch >= 0) {
            val c = ch.toChar()
            if (c.isWhitespace() || ch == ','.code || ch == '}'.code || ch == ']'.code) {
                input.unread(ch)
                break
            }
            if (sb.length < 128) sb.append(c)
            ch = readChar()
        }
        return sb.toString()
    }

    private fun readJsonString(maxLen: Int): String? {
        val sb = if (maxLen >= 0) StringBuilder() else null
        var overflow = false
        while (true) {
            val ch = readChar()
            if (ch < 0) throw invalidAppleFile()
            if (ch == '"'.code) return if (overflow) null else sb?.toString()
            val decoded: Char = if (ch == '\\'.code) {
                when (val esc = readChar()) {
                    '"'.code -> '"'
                    '\\'.code -> '\\'
                    '/'.code -> '/'
                    'b'.code -> '\b'
                    'f'.code -> '\u000C'
                    'n'.code -> '\n'
                    'r'.code -> '\r'
                    't'.code -> '\t'
                    'u'.code -> {
                        var code = 0
                        repeat(4) {
                            val h = readChar()
                            val d = Character.digit(h, 16)
                            if (d < 0) throw invalidAppleFile()
                            code = (code shl 4) or d
                        }
                        code.toChar()
                    }
                    else -> throw invalidAppleFile()
                }
            } else {
                ch.toChar()
            }
            if (sb != null && !overflow) {
                if (sb.length < maxLen) sb.append(decoded) else overflow = true
            }
        }
    }

    private fun nextNonWhitespace(): Int {
        while (true) {
            val ch = readChar()
            if (ch < 0 || !ch.toChar().isWhitespace()) return ch
        }
    }

    private fun readChar(): Int {
        var ch = input.read()
        if (firstChar) {
            firstChar = false
            if (ch == 0xFEFF) ch = input.read()
        }
        return ch
    }
}

private class BoundedNonClosingInputStream(
    private val delegate: InputStream,
    private val budget: AppleStreamBudget,
) : InputStream() {
    override fun read(): Int {
        val value = try {
            delegate.read()
        } catch (_: ZipException) {
            throw invalidAppleFile()
        }
        if (value >= 0 && ++budget.bytes > budget.maxBytes) throw invalidAppleFile()
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = try {
            delegate.read(b, off, len)
        } catch (_: ZipException) {
            throw invalidAppleFile()
        }
        if (count > 0) {
            budget.bytes += count
            if (budget.bytes > budget.maxBytes) throw invalidAppleFile()
        }
        return count
    }

    override fun close() {
        // Leave the underlying ZipInputStream or caller-managed InputStream open.
    }
}

private fun <K> rememberUnique(values: MutableMap<K, String>, key: K, value: String) {
    val old = values.putIfAbsent(key, value)
    if (old != null && old.normalized() != value.normalized()) values[key] = ""
}

private fun appleTimestamp(value: String?): Long? {
    if (value == null) return null
    val normalized = value.removeSuffix(" UTC").let { date ->
        if (date.length > 10 && date[10] == ' ') date.replaceRange(10, 11, "T") else date
    }
    val iso = if (value.endsWith(" UTC")) "${normalized}Z" else normalized
    return runCatching {
        val timestamp = try {
            OffsetDateTime.parse(iso.replace(Regex(" ?([+-][0-9]{2}):?([0-9]{2})$"), "$1:$2")).toInstant()
        } catch (_: DateTimeParseException) {
            // Apple timestamps without an explicit offset are exported as UTC.
            LocalDateTime.parse(iso).toInstant(ZoneOffset.UTC)
        }
        timestamp.toEpochMilli()
    }.getOrNull()
}

private class AppleColumns(header: List<String>) {
    private val fields = header.map(String::normalized).withIndex().associate { it.value to it.index }
    val size = header.size
    val isActivity = has("Event Start Timestamp", "Event Start Time", "Start Timestamp") &&
        has("Play Duration Milliseconds", "Play Duration In Milliseconds", "Play Duration (ms)", "Playback Duration Milliseconds")
    val isContainerDetails = !isActivity && has("Container Description") && has("Container Type")
    val isMetadata = !isActivity && (
        isContainerDetails ||
            has("Track Description") ||
            (has("Song Name", "Content Name", "Track Name", "Title") &&
                has("Artist Name", "Track Artist Name", "Song Artist Name", "Artist", "Artists"))
        )

    fun has(vararg names: String): Boolean = names.any { fields.containsKey(it.normalized()) }

    fun get(row: List<String>, vararg names: String): String? = names.firstNotNullOfOrNull {
        fields[it.normalized()]?.let(row::getOrNull)?.trim()?.takeIf(String::isNotBlank)
    }

    fun catalogId(row: List<String>): String? = get(
        row,
        "Track Identifier",
        "Catalog Track ID",
        "Matched Catalog Track ID",
        "Track ID",
        "Song ID",
        "Content ID",
        "Track Apple ID",
        "Adam ID",
        "Media ID",
    )?.takeIf { it.length <= 128 }
}

private fun invalidAppleFile() = HistoryTransferFailure(HistoryTransferIssue.FORMAT)

private operator fun HistoryTransferCounts.plus(other: HistoryTransferCounts) =
    HistoryTransferCounts(toAdd + other.toAdd, present + other.present, review + other.review,
        skipped + other.skipped, pending + other.pending, invalid + other.invalid, short + other.short,
        missingArtist + other.missingArtist, rejected + other.rejected, incomplete || other.incomplete)

/** RFC 4180 records, including escaped quotes, trailing fields, BOM and multiline text. */
private class AppleCsv(read: Reader) {
    private val input = PushbackReader(read.buffered(), 1)
    private var first = true

    fun next(): List<String>? {
        val fields = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var closedQuote = false
        var chars = 0
        fun finish(): List<String> {
            fields.add(field.toString())
            return fields
        }
        while (true) {
            var value = input.read()
            if (first) {
                first = false
                if (value == 0xFEFF) value = input.read()
            }
            if (value < 0) {
                if (quoted) throw invalidAppleFile()
                return if (chars == 0) null else finish()
            }
            if (++chars > 2_000_000 || fields.size >= 512) throw invalidAppleFile()
            val char = value.toChar()
            if (quoted) {
                if (char != '"') field.append(char)
                else {
                    quoted = false
                    closedQuote = true
                }
            } else when {
                char == '"' && closedQuote -> {
                    field.append(char)
                    quoted = true
                    closedQuote = false
                }
                char == '"' && field.isEmpty() -> quoted = true
                char == ',' -> {
                    fields.add(field.toString())
                    field.clear()
                    closedQuote = false
                }
                char == '\r' || char == '\n' -> {
                    if (char == '\r') {
                        val following = input.read()
                        if (following >= 0 && following != '\n'.code) input.unread(following)
                    }
                    return finish()
                }
                char == '"' || closedQuote -> throw invalidAppleFile()
                else -> field.append(char)
            }
        }
    }
}
