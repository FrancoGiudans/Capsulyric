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

package com.example.islandlyrics.integration.scrobble

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteStatement
import com.example.islandlyrics.lyrics.online.selection.JapaneseRomajiMatcher
import com.example.islandlyrics.lyrics.online.selection.MatchNormalizer
import java.security.SecureRandom

internal const val LOCAL_MERGE_VERSION = 4
internal const val LOCAL_HISTORY_VERSION = 5
internal const val CANONICAL_CONFIG_META_KEY = "canonical_config"

internal data class LocalMergeMemberInput(
    val sourceKeyHex: String,
    val rawName: String,
    val rawArtist: String? = null,
    val rawAlbum: String? = null,
    val isPrimary: Boolean = false,
)

internal data class LocalMergeRuleItem(
    val kind: LocalMergeKind,
    val sourceKeyHex: String,
    val groupId: Long,
    val rawName: String,
    val rawArtist: String?,
    val rawAlbum: String?,
    val isPrimary: Boolean,
    val playCount: Long,
    val medianDurationMs: Long? = null,
)

internal data class LocalMergeGroupDetail(
    val id: Long,
    val kind: LocalMergeKind,
    val groupKeyHex: String,
    val displayName: String,
    val displayArtist: String?,
    val displayAlbum: String?,
    val customDisplay: Boolean,
    val totalPlays: Long,
    val rules: List<LocalMergeRuleItem>,
)

internal data class LocalAutoMergedVariant(
    val rawKeyHex: String,
    val rawName: String,
    val rawArtist: String?,
    val rawAlbum: String?,
    val playCount: Long,
    val medianDurationMs: Long?,
)

internal data class LocalAutoMergedCluster(
    val kind: LocalMergeKind,
    val canonicalKeyHex: String,
    val displayName: String,
    val displayArtist: String?,
    val totalPlays: Long,
    val variants: List<LocalAutoMergedVariant>,
)

internal data class LocalMergeExclusionItem(
    val kind: LocalMergeKind,
    val leftKeyHex: String,
    val rightKeyHex: String,
    val reason: LocalExclusionReason,
    val leftLabel: String,
    val rightLabel: String,
    val createdAt: Long,
)

internal data class LocalMergeSummary(
    val manualGroupCount: Int = 0,
    val suggestionCount: Int = 0,
)

internal data class LocalMergeSummaryFingerprint(
    val key: String,
    val manualGroupCount: Int,
)

internal data class LocalMergeSummaryInput(
    val manualGroupCount: Int,
    val songs: List<LocalSuggestionEntity>,
    val artists: List<LocalSuggestionEntity>,
    val albums: List<LocalSuggestionEntity>,
    val exclusions: Map<LocalMergeKind, Set<Pair<String, String>>>,
)

internal data class LocalMergeOverview(
    val kind: LocalMergeKind,
    val manualGroups: List<LocalMergeGroupDetail>,
    val autoClusters: List<LocalAutoMergedCluster>,
    val suggestions: List<LocalMergeSuggestion>,
    val exclusions: List<LocalMergeExclusionItem>,
)

internal data class LocalMergeCandidateItem(
    val kind: LocalMergeKind,
    val canonicalKeyHex: String,
    val groupId: Long?,
    val displayName: String,
    val displayArtist: String?,
    val displayAlbum: String?,
    val playCount: Long,
    val medianDurationMs: Long?,
    val members: List<LocalMergeMemberInput>,
    val variantCount: Int,
)

internal data class LocalEntityVariantsDetail(
    val kind: LocalMergeKind,
    val canonicalKeyHex: String,
    val displayName: String,
    val displayArtist: String?,
    val displayAlbum: String?,
    val groupId: Long?,
    val customDisplay: Boolean,
    val totalPlays: Long,
    val variants: List<LocalAutoMergedVariant>,
)

internal fun SQLiteDatabase.createLocalMergeSchema() {
    execSQL(
        """CREATE TABLE IF NOT EXISTS local_merge_groups (
            id INTEGER PRIMARY KEY, kind INTEGER NOT NULL, group_key BLOB NOT NULL,
            display_name TEXT NOT NULL, display_artist TEXT, display_album TEXT,
            custom_display INTEGER NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
            UNIQUE(kind, group_key)
        )"""
    )
    execSQL(
        """CREATE TABLE IF NOT EXISTS local_merge_rules (
            kind INTEGER NOT NULL, source_key BLOB NOT NULL, group_id INTEGER NOT NULL,
            raw_name TEXT NOT NULL, raw_artist TEXT, raw_album TEXT,
            is_primary INTEGER NOT NULL, created_at INTEGER NOT NULL,
            PRIMARY KEY (kind, source_key)
        ) WITHOUT ROWID"""
    )
    execSQL("CREATE INDEX IF NOT EXISTS local_merge_rule_group ON local_merge_rules(group_id)")
    execSQL(
        """CREATE TABLE IF NOT EXISTS local_merge_exclusions (
            kind INTEGER NOT NULL, left_key BLOB NOT NULL, right_key BLOB NOT NULL,
            reason INTEGER NOT NULL, left_label TEXT NOT NULL, right_label TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            PRIMARY KEY (kind, left_key, right_key)
        ) WITHOUT ROWID"""
    )
    execSQL("CREATE INDEX IF NOT EXISTS local_artist_canonical ON history_artists(canonical_key)")
}

internal fun SQLiteDatabase.migrateLocalHistoryV3ToV4(config: LocalCanonicalConfig = LocalCanonicalConfig()) {
    execSQL("ALTER TABLE history_artists ADD COLUMN canonical_key BLOB")
    execSQL("ALTER TABLE history_artists ADD COLUMN group_id INTEGER")
    execSQL("ALTER TABLE history_releases ADD COLUMN raw_artist TEXT")
    execSQL("ALTER TABLE history_releases ADD COLUMN group_id INTEGER")
    execSQL("ALTER TABLE history_tracks ADD COLUMN group_id INTEGER")
    execSQL("ALTER TABLE history_tracks ADD COLUMN isrc TEXT")
    execSQL("ALTER TABLE history_tracks ADD COLUMN provider_track_ref TEXT")
    execSQL(
        """UPDATE history_releases
        SET raw_artist = (
            SELECT c.label FROM history_tracks t
            JOIN history_credits c ON c.id = t.credit
            WHERE t.release = history_releases.id
            ORDER BY t.id LIMIT 1
        )
        WHERE raw_artist IS NULL"""
    )
    createLocalMergeSchema()
    rebuildLocalCanonical(config, assumeV4 = true)
    rebuildLocalRuns {}
}

internal fun SQLiteDatabase.readLocalCanonicalConfig(): LocalCanonicalConfig =
    rawQuery("SELECT value FROM metadata WHERE name = ?", arrayOf(CANONICAL_CONFIG_META_KEY)).use { row ->
        if (row.moveToFirst()) LocalCanonicalConfig.decode(row.getString(0)) else null
    } ?: LocalCanonicalConfig()

internal fun SQLiteDatabase.writeLocalCanonicalConfig(config: LocalCanonicalConfig) {
    execSQL("INSERT OR REPLACE INTO metadata(name, value) VALUES (?, ?)", arrayOf(CANONICAL_CONFIG_META_KEY, config.encode()))
}

internal fun SQLiteDatabase.hasLocalMergeSchema(): Boolean = version >= LOCAL_MERGE_VERSION

internal fun SQLiteDatabase.rebuildLocalCanonical(
    config: LocalCanonicalConfig,
    checkActive: () -> Unit = {},
    assumeV4: Boolean = false,
) {
    if (!assumeV4 && !hasLocalMergeSchema()) return
    writeLocalCanonicalConfig(config)

    val groupsById = loadGroupsMap()
    val rulesByKind = loadRulesMap()
    val splitAutoByKind = loadSplitAutoMap()

    // 1. Rebuild history_artists & history_credit_artists from immutable history_credits.label.
    val pinnedArtistRawKeys = rulesByKind[LocalMergeKind.ARTIST].orEmpty().keys
    val insertArtist = compileStatement("INSERT OR IGNORE INTO history_artists(identity, name, mbid) VALUES (?, ?, NULL)")
    val findArtist = compileStatement("SELECT id FROM history_artists WHERE identity = ?")
    val deleteLinks = compileStatement("DELETE FROM history_credit_artists WHERE credit = ?")
    val insertLink = compileStatement("INSERT OR IGNORE INTO history_credit_artists(credit, artist, position) VALUES (?, ?, ?)")
    try {
        val credits = rawQuery("SELECT id, label FROM history_credits ORDER BY id", null).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getLong(0) to cursor.getString(1)) }
        }
        val existingLinks = mutableMapOf<Long, MutableList<Long>>()
        rawQuery("SELECT credit, artist FROM history_credit_artists ORDER BY credit, position", null).use { cursor ->
            while (cursor.moveToNext()) {
                existingLinks.getOrPut(cursor.getLong(0)) { mutableListOf() }.add(cursor.getLong(1))
            }
        }
        for ((creditId, label) in credits) {
            checkActive()
            val atoms = LocalListeningCanonicalizer.splitArtists(label, config.splitArtists, pinnedArtistRawKeys)
                .ifEmpty { if (label.isBlank()) emptyList() else listOf(label) }
            val desiredIds = atoms.map { atom ->
                val identity = LocalListeningCanonicalizer.sha256(atom.normalized())
                insertArtist.bindBlob(1, identity)
                insertArtist.bindString(2, atom)
                val inserted = insertArtist.executeInsert()
                if (inserted >= 0L) inserted else {
                    findArtist.bindBlob(1, identity)
                    findArtist.simpleQueryForLong()
                }
            }.distinct()
            if (existingLinks[creditId].orEmpty() != desiredIds) {
                deleteLinks.bindLong(1, creditId)
                deleteLinks.executeUpdateDelete()
                desiredIds.forEachIndexed { pos, artistId ->
                    insertLink.bindLong(1, creditId)
                    insertLink.bindLong(2, artistId)
                    insertLink.bindLong(3, pos.toLong())
                    insertLink.executeInsert()
                }
            }
        }
        execSQL(
            """DELETE FROM history_artists
            WHERE NOT EXISTS (SELECT 1 FROM history_credit_artists ca WHERE ca.artist = history_artists.id)"""
        )
    } finally {
        insertLink.close()
        deleteLinks.close()
        findArtist.close()
        insertArtist.close()
    }

    // 2. Resolve canonical_key & group_id for every history_artists row.
    val artistStats = mutableMapOf<Long, Pair<Long, Long>>()
    rawQuery(
        """SELECT ca.artist, COUNT(*), MAX(p.at)
        FROM history_plays p JOIN history_tracks t ON t.id = p.track
        JOIN history_credit_artists ca ON ca.credit = t.credit
        GROUP BY ca.artist""",
        null,
    ).use { cursor ->
        while (cursor.moveToNext()) {
            artistStats[cursor.getLong(0)] = cursor.getLong(1) to cursor.getLong(2)
        }
    }
    data class ArtistRow(val id: Long, val name: String, val rawKey: ByteArray, val rawHex: String)
    val artistRows = rawQuery("SELECT id, name FROM history_artists ORDER BY id", null).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)
                val rawKey = LocalListeningCanonicalizer.rawArtistKey(name)
                add(ArtistRow(cursor.getLong(0), name, rawKey, rawKey.toHexLower()))
            }
        }
    }
    val artistRules = rulesByKind[LocalMergeKind.ARTIST].orEmpty()
    val artistExclusions = splitAutoByKind[LocalMergeKind.ARTIST].orEmpty()
    val resolvedArtistHexById = mutableMapOf<Long, String>()
    val updateArtist = compileStatement("UPDATE history_artists SET canonical_key = ?, group_id = ? WHERE id = ?")
    try {
        val autoBuckets = mutableMapOf<String, MutableList<LocalDurationBucketItem<ArtistRow>>>()
        for (row in artistRows) {
            checkActive()
            val ruleGroupId = artistRules[row.rawHex]
            val group = ruleGroupId?.let(groupsById::get)
            if (group != null) {
                val canon = LocalListeningCanonicalizer.groupCanonicalKey(LocalMergeKind.ARTIST, group.groupKey)
                updateArtist.bindBlob(1, canon)
                updateArtist.bindLong(2, group.id)
                updateArtist.bindLong(3, row.id)
                updateArtist.executeUpdateDelete()
                resolvedArtistHexById[row.id] = canon.toHexLower()
            } else if (config.autoNormalize && row.name.isNotBlank()) {
                val safe = LocalListeningCanonicalizer.safeNormalizeText(row.name)
                val (count, latest) = artistStats[row.id] ?: (0L to 0L)
                autoBuckets.getOrPut(safe) { mutableListOf() }.add(
                    LocalDurationBucketItem(row, row.rawHex, null, count, latest)
                )
            } else {
                updateArtist.bindBlob(1, row.rawKey)
                updateArtist.bindNull(2)
                updateArtist.bindLong(3, row.id)
                updateArtist.executeUpdateDelete()
                resolvedArtistHexById[row.id] = row.rawHex
            }
        }
        for ((safe, bucket) in autoBuckets) {
            val clusters = LocalListeningCanonicalizer.partitionWithExclusions(bucket, artistExclusions)
            for (cluster in clusters) {
                val distinctRaw = cluster.mapTo(mutableSetOf()) { it.rawKeyHex }
                val canon = if (distinctRaw.size == 1) cluster.first().value.rawKey
                else LocalListeningCanonicalizer.autoCanonicalKey(LocalMergeKind.ARTIST, safe, distinctRaw)
                val canonHex = canon.toHexLower()
                for (item in cluster) {
                    updateArtist.bindBlob(1, canon)
                    updateArtist.bindNull(2)
                    updateArtist.bindLong(3, item.value.id)
                    updateArtist.executeUpdateDelete()
                    resolvedArtistHexById[item.value.id] = canonHex
                }
            }
        }
    } finally {
        updateArtist.close()
    }

    val creditArtistKeys = mutableMapOf<Long, MutableSet<String>>()
    rawQuery("SELECT credit, artist FROM history_credit_artists", null).use { cursor ->
        while (cursor.moveToNext()) {
            val hex = resolvedArtistHexById[cursor.getLong(1)] ?: continue
            creditArtistKeys.getOrPut(cursor.getLong(0)) { mutableSetOf() }.add(hex)
        }
    }
    val creditLabelById = rawQuery("SELECT id, label FROM history_credits", null).use { cursor ->
        buildMap { while (cursor.moveToNext()) put(cursor.getLong(0), cursor.getString(1)) }
    }

    // 3. Resolve album_key & group_id for every history_releases row.
    val releaseStats = mutableMapOf<Long, Pair<Long, Long>>()
    val releaseCredits = mutableMapOf<Long, Long>()
    rawQuery(
        """SELECT t.release, COUNT(*), MAX(p.at), MIN(t.credit)
        FROM history_tracks t LEFT JOIN history_plays p ON p.track = t.id
        WHERE t.release IS NOT NULL GROUP BY t.release""",
        null,
    ).use { cursor ->
        while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            releaseStats[id] = cursor.getLong(1) to (if (cursor.isNull(2)) 0L else cursor.getLong(2))
            releaseCredits[id] = cursor.getLong(3)
        }
    }
    data class ReleaseRow(val id: Long, val title: String, val rawArtist: String, val rawKey: ByteArray, val rawHex: String)
    val releaseRows = rawQuery("SELECT id, title, raw_artist FROM history_releases ORDER BY id", null).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                val title = cursor.getString(1).orEmpty()
                val rawArtist = cursor.getString(2) ?: releaseCredits[id]?.let(creditLabelById::get).orEmpty()
                val rawKey = LocalListeningCanonicalizer.rawAlbumKey(title, rawArtist)
                add(ReleaseRow(id, title, rawArtist, rawKey, rawKey.toHexLower()))
            }
        }
    }
    val albumRules = rulesByKind[LocalMergeKind.ALBUM].orEmpty()
    val albumExclusions = splitAutoByKind[LocalMergeKind.ALBUM].orEmpty()
    val updateRelease = compileStatement("UPDATE history_releases SET album_key = ?, group_id = ?, raw_artist = ? WHERE id = ?")
    try {
        val autoBuckets = mutableMapOf<String, MutableList<LocalDurationBucketItem<ReleaseRow>>>()
        for (row in releaseRows) {
            checkActive()
            val group = albumRules[row.rawHex]?.let(groupsById::get)
            if (group != null) {
                val canon = LocalListeningCanonicalizer.groupCanonicalKey(LocalMergeKind.ALBUM, group.groupKey)
                updateRelease.bindBlob(1, canon)
                updateRelease.bindLong(2, group.id)
                updateRelease.bindString(3, row.rawArtist)
                updateRelease.bindLong(4, row.id)
                updateRelease.executeUpdateDelete()
            } else if (config.autoNormalize && row.title.isNotBlank()) {
                val artistKeys = releaseCredits[row.id]?.let(creditArtistKeys::get).orEmpty()
                    .ifEmpty { setOf(LocalListeningCanonicalizer.safeNormalizeText(row.rawArtist)) }
                val baseSafe = LocalListeningCanonicalizer.albumBaseSafeKey(row.title, artistKeys)
                val (count, latest) = releaseStats[row.id] ?: (0L to 0L)
                autoBuckets.getOrPut(baseSafe) { mutableListOf() }.add(
                    LocalDurationBucketItem(row, row.rawHex, null, count, latest)
                )
            } else {
                updateRelease.bindBlob(1, row.rawKey)
                updateRelease.bindNull(2)
                updateRelease.bindString(3, row.rawArtist)
                updateRelease.bindLong(4, row.id)
                updateRelease.executeUpdateDelete()
            }
        }
        for ((baseSafe, bucket) in autoBuckets) {
            val clusters = LocalListeningCanonicalizer.partitionWithExclusions(bucket, albumExclusions)
            for (cluster in clusters) {
                val distinctRaw = cluster.mapTo(mutableSetOf()) { it.rawKeyHex }
                val canon = if (distinctRaw.size == 1) cluster.first().value.rawKey
                else LocalListeningCanonicalizer.autoCanonicalKey(LocalMergeKind.ALBUM, baseSafe, distinctRaw)
                for (item in cluster) {
                    updateRelease.bindBlob(1, canon)
                    updateRelease.bindNull(2)
                    updateRelease.bindString(3, item.value.rawArtist)
                    updateRelease.bindLong(4, item.value.id)
                    updateRelease.executeUpdateDelete()
                }
            }
        }
    } finally {
        updateRelease.close()
    }

    // 4. Resolve song_key & group_id for every history_tracks row (with duration & version guard).
    val trackDurations = mutableMapOf<Long, MutableList<Long>>()
    val trackCounts = mutableMapOf<Long, Long>()
    val trackLatest = mutableMapOf<Long, Long>()
    rawQuery("SELECT track, at, duration_ms FROM history_plays", null).use { cursor ->
        while (cursor.moveToNext()) {
            val tid = cursor.getLong(0)
            val at = cursor.getLong(1)
            trackCounts[tid] = (trackCounts[tid] ?: 0L) + 1L
            trackLatest[tid] = maxOf(trackLatest[tid] ?: 0L, at)
            if (!cursor.isNull(2)) {
                val dur = cursor.getLong(2)
                if (dur > 0L) trackDurations.getOrPut(tid) { mutableListOf() }.add(dur)
            }
        }
    }
    data class TrackRow(
        val id: Long,
        val title: String,
        val creditId: Long,
        val artistLabel: String,
        val albumTitle: String?,
        val rawKey: ByteArray,
        val rawHex: String,
    )
    val trackRows = rawQuery(
        """SELECT t.id, t.title, t.credit, c.label, r.title
        FROM history_tracks t JOIN history_credits c ON c.id = t.credit
        LEFT JOIN history_releases r ON r.id = t.release ORDER BY t.id""",
        null,
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                val title = cursor.getString(1)
                val artistLabel = cursor.getString(3)
                val rawKey = LocalListeningCanonicalizer.rawSongKey(title, artistLabel)
                add(TrackRow(cursor.getLong(0), title, cursor.getLong(2), artistLabel, cursor.getString(4), rawKey, rawKey.toHexLower()))
            }
        }
    }
    val songRules = rulesByKind[LocalMergeKind.SONG].orEmpty()
    val songExclusions = splitAutoByKind[LocalMergeKind.SONG].orEmpty()
    val updateTrack = compileStatement("UPDATE history_tracks SET song_key = ?, group_id = ? WHERE id = ?")
    try {
        val autoBuckets = mutableMapOf<String, MutableList<LocalDurationBucketItem<TrackRow>>>()
        for (row in trackRows) {
            checkActive()
            val group = songRules[row.rawHex]?.let(groupsById::get)
            if (group != null) {
                val canon = LocalListeningCanonicalizer.groupCanonicalKey(LocalMergeKind.SONG, group.groupKey)
                updateTrack.bindBlob(1, canon)
                updateTrack.bindLong(2, group.id)
                updateTrack.bindLong(3, row.id)
                updateTrack.executeUpdateDelete()
            } else if (config.autoNormalize && row.title.isNotBlank()) {
                val artistKeys = creditArtistKeys[row.creditId].orEmpty()
                    .ifEmpty { setOf(LocalListeningCanonicalizer.safeNormalizeText(row.artistLabel)) }
                val baseSafe = LocalListeningCanonicalizer.songBaseSafeKey(row.title, row.albumTitle, artistKeys)
                val median = LocalListeningCanonicalizer.medianDuration(trackDurations[row.id].orEmpty())
                autoBuckets.getOrPut(baseSafe) { mutableListOf() }.add(
                    LocalDurationBucketItem(row, row.rawHex, median, trackCounts[row.id] ?: 0L, trackLatest[row.id] ?: 0L)
                )
            } else {
                updateTrack.bindBlob(1, row.rawKey)
                updateTrack.bindNull(2)
                updateTrack.bindLong(3, row.id)
                updateTrack.executeUpdateDelete()
            }
        }
        for ((baseSafe, bucket) in autoBuckets) {
            for (durCluster in LocalListeningCanonicalizer.clusterByDuration(bucket)) {
                for (cluster in LocalListeningCanonicalizer.partitionWithExclusions(durCluster, songExclusions)) {
                    val distinctRaw = cluster.mapTo(mutableSetOf()) { it.rawKeyHex }
                    val clusterBase = if (durCluster.size == bucket.size) {
                        baseSafe
                    } else {
                        "$baseSafe@${cluster.first().medianDurationMs ?: -1L}"
                    }
                    val canon = if (distinctRaw.size == 1 && durCluster.size == bucket.size) {
                        cluster.first().value.rawKey
                    } else {
                        LocalListeningCanonicalizer.autoCanonicalKey(LocalMergeKind.SONG, clusterBase, distinctRaw)
                    }
                    for (item in cluster) {
                        updateTrack.bindBlob(1, canon)
                        updateTrack.bindNull(2)
                        updateTrack.bindLong(3, item.value.id)
                        updateTrack.executeUpdateDelete()
                    }
                }
            }
        }
    } finally {
        updateTrack.close()
    }
}

internal fun SQLiteDatabase.resolveLocalPlayingSongKey(
    track: ListeningTrack,
    config: LocalCanonicalConfig,
): ByteArray? {
    if (track.title.isBlank() || track.artist.isBlank()) return null
    val rawKey = LocalListeningCanonicalizer.rawSongKey(track.title, track.artist)
    if (!hasLocalMergeSchema()) return null

    // 1. Explicit manual song rule.
    rawQuery(
        """SELECT g.group_key FROM local_merge_rules r
        JOIN local_merge_groups g ON g.id = r.group_id
        WHERE r.kind = ${LocalMergeKind.SONG.code} AND r.source_key = X'${rawKey.toHexLower()}'""",
        null,
    ).use { cursor ->
        if (cursor.moveToFirst()) {
            return LocalListeningCanonicalizer.groupCanonicalKey(LocalMergeKind.SONG, cursor.getBlob(0))
        }
    }

    // 2. Exact existing text_key row (if unambiguous or matches duration).
    val textHex = LocalListeningCanonicalizer.sha256(recordingIdentity(track.title, track.artist, null)).toHexLower()
    val exactMatches = rawQuery(
        """SELECT t.song_key, p.duration_ms FROM history_tracks t
        JOIN history_plays p ON p.track = t.id WHERE t.text_key = X'$textHex'""",
        null,
    ).use { cursor ->
        val grouped = mutableMapOf<String, MutableList<Long>>()
        while (cursor.moveToNext()) {
            val hex = cursor.getBlob(0).toHexLower()
            val list = grouped.getOrPut(hex) { mutableListOf() }
            if (!cursor.isNull(1)) list += cursor.getLong(1)
        }
        grouped
    }
    if (exactMatches.size == 1) {
        val (hex, durs) = exactMatches.entries.first()
        val median = LocalListeningCanonicalizer.medianDuration(durs)
        val liveDur = track.durationMs?.takeIf { it > 0L }
        if (liveDur == null || median == null || LocalListeningCanonicalizer.isDurationAutoCompatible(liveDur, median)) {
            return hex.hexToBytes()
        }
    } else if (exactMatches.size > 1) {
        val liveDur = track.durationMs?.takeIf { it > 0L }
        if (liveDur != null) {
            val compatible = exactMatches.filterValues { durs ->
                LocalListeningCanonicalizer.isDurationAutoCompatible(liveDur, LocalListeningCanonicalizer.medianDuration(durs))
            }
            if (compatible.size == 1) return compatible.keys.first().hexToBytes()
        }
        return null
    }

    if (!config.autoNormalize) return rawKey

    // 3. Single compatible conservative bucket in DB.
    val artistRules = loadRulesMap()[LocalMergeKind.ARTIST].orEmpty()
    val groups = loadGroupsMap()
    val atoms = LocalListeningCanonicalizer.splitArtists(track.artist, config.splitArtists, artistRules.keys)
    val liveArtistKeys = atoms.map { atom ->
        val aRaw = LocalListeningCanonicalizer.rawArtistKey(atom)
        val aHex = aRaw.toHexLower()
        val g = artistRules[aHex]?.let(groups::get)
        if (g != null) LocalListeningCanonicalizer.groupCanonicalKey(LocalMergeKind.ARTIST, g.groupKey).toHexLower()
        else {
            val safe = LocalListeningCanonicalizer.safeNormalizeText(atom)
            findArtistCanonicalKeyBySafe(safe) ?: aHex
        }
    }.toSet()
    val liveBaseSafe = LocalListeningCanonicalizer.songBaseSafeKey(track.title, track.album, liveArtistKeys)
    val liveRawHex = rawKey.toHexLower()
    val splitAuto = loadSplitAutoMap()[LocalMergeKind.SONG].orEmpty()
    val candidateDurs = mutableMapOf<String, MutableMap<Long, Long>>()
    val creditArtists = mutableMapOf<Long, MutableSet<String>>()
    rawQuery(
        """SELECT ca.credit, hex(a.canonical_key) FROM history_credit_artists ca
        JOIN history_artists a ON a.id = ca.artist WHERE a.canonical_key IS NOT NULL""",
        null,
    ).use { c ->
        while (c.moveToNext()) {
            c.getString(1)?.let { key ->
                creditArtists.getOrPut(c.getLong(0)) { mutableSetOf() }.add(key.lowercase())
            }
        }
    }
    val matchedTracks = mutableMapOf<Long, Boolean>()
    rawQuery(
        """SELECT t.id, t.song_key, t.title, t.credit, c.label, r.title, p.duration_ms, COUNT(*)
        FROM history_tracks t JOIN history_credits c ON c.id = t.credit
        LEFT JOIN history_releases r ON r.id = t.release
        JOIN history_plays p ON p.track = t.id WHERE t.group_id IS NULL
        GROUP BY t.id, p.duration_ms""",
        null,
    ).use { cursor ->
        while (cursor.moveToNext()) {
            val trackId = cursor.getLong(0)
            val matched = matchedTracks.getOrPut(trackId) {
                val title = cursor.getString(2)
                val artistLabel = cursor.getString(4)
                val tRawHex = LocalListeningCanonicalizer.rawSongKey(title, artistLabel).toHexLower()
                if (orderedHexPair(liveRawHex, tRawHex) in splitAuto) {
                    false
                } else {
                    val tArtistKeys = creditArtists[cursor.getLong(3)].orEmpty()
                    val tBaseSafe = LocalListeningCanonicalizer.songBaseSafeKey(title, cursor.getString(5), tArtistKeys)
                    tBaseSafe == liveBaseSafe
                }
            }
            if (matched) {
                val map = candidateDurs.getOrPut(cursor.getBlob(1).toHexLower()) { mutableMapOf() }
                if (!cursor.isNull(6)) {
                    val d = cursor.getLong(6)
                    val cnt = cursor.getLong(7)
                    if (d > 0L && cnt > 0L) map[d] = (map[d] ?: 0L) + cnt
                }
            }
        }
    }
    val liveDur = track.durationMs?.takeIf { it > 0L }
    val matching = candidateDurs.filterValues { durs ->
        val med = LocalListeningCanonicalizer.weightedMedianDuration(durs)
        if (liveDur == null) true else LocalListeningCanonicalizer.isDurationAutoCompatible(liveDur, med)
    }
    return if (matching.size == 1) matching.keys.first().hexToBytes() else rawKey
}

private fun SQLiteDatabase.findArtistCanonicalKeyBySafe(safeName: String): String? {
    val found = mutableSetOf<String>()
    rawQuery("SELECT name, canonical_key FROM history_artists WHERE group_id IS NULL", null).use { cursor ->
        while (cursor.moveToNext()) {
            if (LocalListeningCanonicalizer.safeNormalizeText(cursor.getString(0)) == safeName) {
                found += cursor.getBlob(1).toHexLower()
                if (found.size > 1) return null
            }
        }
    }
    return found.singleOrNull()
}

internal fun SQLiteDatabase.upsertLocalMergeGroup(
    kind: LocalMergeKind,
    members: List<LocalMergeMemberInput>,
    displayName: String,
    displayArtist: String?,
    displayAlbum: String?,
    customDisplay: Boolean,
    nowSec: Long = System.currentTimeMillis() / 1_000L,
): Long {
    val cleanName = displayName.trim()
    require(cleanName.isNotEmpty() && members.isNotEmpty())
    require(cleanName.toByteArray(Charsets.UTF_8).size <= MAX_LISTENING_TEXT_BYTES)
    val cleanArtist = displayArtist?.trim()?.takeIf { it.isNotEmpty() && kind != LocalMergeKind.ARTIST }
    val cleanAlbum = displayAlbum?.trim()?.takeIf { it.isNotEmpty() && kind == LocalMergeKind.SONG }
    require((cleanArtist?.toByteArray(Charsets.UTF_8)?.size ?: 0) <= MAX_LISTENING_TEXT_BYTES)
    require((cleanAlbum?.toByteArray(Charsets.UTF_8)?.size ?: 0) <= MAX_LISTENING_TEXT_BYTES)

    val distinctMembers = members.distinctBy { requireHex64(it.sourceKeyHex) }
    val existingGroupIds = linkedSetOf<Long>()
    for (member in distinctMembers) {
        val key = requireHex64(member.sourceKeyHex)
        rawQuery(
            "SELECT group_id FROM local_merge_rules WHERE kind = ${kind.code} AND source_key = X'$key'",
            null,
        ).use { c -> if (c.moveToFirst()) existingGroupIds += c.getLong(0) }
    }

    val targetGroupId = if (existingGroupIds.isNotEmpty()) {
        val keeper = existingGroupIds.first()
        compileStatement(
            """UPDATE local_merge_groups
            SET display_name = ?, display_artist = ?, display_album = ?, custom_display = ?, updated_at = ?
            WHERE id = ?"""
        ).use { stmt ->
            stmt.bindString(1, cleanName)
            if (cleanArtist == null) stmt.bindNull(2) else stmt.bindString(2, cleanArtist)
            if (cleanAlbum == null) stmt.bindNull(3) else stmt.bindString(3, cleanAlbum)
            stmt.bindLong(4, if (customDisplay) 1L else 0L)
            stmt.bindLong(5, nowSec)
            stmt.bindLong(6, keeper)
            stmt.executeUpdateDelete()
        }
        // Flatten any other merged groups into keeper so rules remain strictly 1-hop.
        existingGroupIds.drop(1).forEach { absorbed ->
            execSQL("UPDATE local_merge_rules SET group_id = ?, is_primary = 0 WHERE group_id = ?", arrayOf(keeper, absorbed))
            execSQL("DELETE FROM local_merge_groups WHERE id = ?", arrayOf(absorbed))
        }
        keeper
    } else {
        val groupKey = ByteArray(16).also(SECURE_RANDOM::nextBytes)
        compileStatement(
            """INSERT INTO local_merge_groups
            (kind, group_key, display_name, display_artist, display_album, custom_display, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)"""
        ).use { stmt ->
            stmt.bindLong(1, kind.code.toLong())
            stmt.bindBlob(2, groupKey)
            stmt.bindString(3, cleanName)
            if (cleanArtist == null) stmt.bindNull(4) else stmt.bindString(4, cleanArtist)
            if (cleanAlbum == null) stmt.bindNull(5) else stmt.bindString(5, cleanAlbum)
            stmt.bindLong(6, if (customDisplay) 1L else 0L)
            stmt.bindLong(7, nowSec)
            stmt.bindLong(8, nowSec)
            stmt.executeInsert()
        }
    }

    val hasExplicitPrimary = distinctMembers.any { it.isPrimary }
    if (hasExplicitPrimary) {
        execSQL("UPDATE local_merge_rules SET is_primary = 0 WHERE group_id = ?", arrayOf(targetGroupId))
    }
    compileStatement(
        """INSERT INTO local_merge_rules
        (kind, source_key, group_id, raw_name, raw_artist, raw_album, is_primary, created_at)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(kind, source_key) DO UPDATE SET
            group_id = excluded.group_id,
            raw_name = excluded.raw_name,
            raw_artist = excluded.raw_artist,
            raw_album = excluded.raw_album,
            is_primary = excluded.is_primary"""
    ).use { stmt ->
        distinctMembers.forEachIndexed { idx, member ->
            stmt.bindLong(1, kind.code.toLong())
            stmt.bindBlob(2, member.sourceKeyHex.hexToBytes())
            stmt.bindLong(3, targetGroupId)
            stmt.bindString(4, member.rawName)
            val mArtist = member.rawArtist?.takeIf { it.isNotBlank() && kind != LocalMergeKind.ARTIST }
            val mAlbum = member.rawAlbum?.takeIf { it.isNotBlank() && kind == LocalMergeKind.SONG }
            if (mArtist == null) stmt.bindNull(5) else stmt.bindString(5, mArtist)
            if (mAlbum == null) stmt.bindNull(6) else stmt.bindString(6, mAlbum)
            val primary = if (hasExplicitPrimary) member.isPrimary else (idx == 0 && existingGroupIds.isEmpty())
            stmt.bindLong(7, if (primary) 1L else 0L)
            stmt.bindLong(8, nowSec)
            stmt.executeUpdateDelete()
        }
    }

    // Ensure at least one primary rule exists.
    val primaryCount = compileStatement("SELECT COUNT(*) FROM local_merge_rules WHERE group_id = ? AND is_primary = 1")
        .use { it.bindLong(1, targetGroupId); it.simpleQueryForLong() }
    if (primaryCount == 0L) {
        execSQL(
            """UPDATE local_merge_rules SET is_primary = 1
            WHERE group_id = ? AND source_key = (SELECT source_key FROM local_merge_rules WHERE group_id = ? ORDER BY created_at LIMIT 1)""",
            arrayOf(targetGroupId, targetGroupId),
        )
    }

    // Clear any stale exclusions between members now explicitly inside the same group.
    val allMemberHex = rawQuery(
        "SELECT lower(hex(source_key)) FROM local_merge_rules WHERE group_id = ?",
        arrayOf(targetGroupId.toString()),
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
    for (i in 0 until allMemberHex.lastIndex) {
        for (j in i + 1 until allMemberHex.size) {
            val (l, r) = orderedHexPair(allMemberHex[i], allMemberHex[j])
            execSQL("DELETE FROM local_merge_exclusions WHERE kind = ${kind.code} AND left_key = X'$l' AND right_key = X'$r'")
        }
    }
    return targetGroupId
}

internal fun SQLiteDatabase.renameLocalMergeGroup(
    groupId: Long,
    displayName: String,
    displayArtist: String?,
    displayAlbum: String?,
    nowSec: Long = System.currentTimeMillis() / 1_000L,
): Boolean {
    val cleanName = displayName.trim()
    require(cleanName.isNotEmpty() && cleanName.toByteArray(Charsets.UTF_8).size <= MAX_LISTENING_TEXT_BYTES)
    val kind = rawQuery("SELECT kind FROM local_merge_groups WHERE id = ?", arrayOf(groupId.toString()))
        .use { if (it.moveToFirst()) LocalMergeKind.fromCode(it.getInt(0)) else null } ?: return false
    val cleanArtist = displayArtist?.trim()?.takeIf { it.isNotEmpty() && kind != LocalMergeKind.ARTIST }
    val cleanAlbum = displayAlbum?.trim()?.takeIf { it.isNotEmpty() && kind == LocalMergeKind.SONG }
    return compileStatement(
        """UPDATE local_merge_groups
        SET display_name = ?, display_artist = ?, display_album = ?, custom_display = 1, updated_at = ?
        WHERE id = ?"""
    ).use { stmt ->
        stmt.bindString(1, cleanName)
        if (cleanArtist == null) stmt.bindNull(2) else stmt.bindString(2, cleanArtist)
        if (cleanAlbum == null) stmt.bindNull(3) else stmt.bindString(3, cleanAlbum)
        stmt.bindLong(4, nowSec)
        stmt.bindLong(5, groupId)
        stmt.executeUpdateDelete() > 0
    }
}

internal fun SQLiteDatabase.removeLocalMergeRule(kind: LocalMergeKind, sourceKeyHex: String): Boolean {
    val cleanHex = requireHex64(sourceKeyHex)
    val groupId = rawQuery(
        "SELECT group_id FROM local_merge_rules WHERE kind = ${kind.code} AND source_key = X'$cleanHex'",
        null,
    ).use { if (it.moveToFirst()) it.getLong(0) else return false }
    execSQL("DELETE FROM local_merge_rules WHERE kind = ${kind.code} AND source_key = X'$cleanHex'")
    val remaining = rawQuery(
        "SELECT raw_name, raw_artist, raw_album, is_primary FROM local_merge_rules WHERE group_id = ? ORDER BY is_primary DESC, created_at ASC",
        arrayOf(groupId.toString()),
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(Triple(c.getString(0), c.getString(1), c.getString(2)) to (c.getInt(3) == 1))
        }
    }
    val custom = compileStatement("SELECT custom_display FROM local_merge_groups WHERE id = ?")
        .use { it.bindLong(1, groupId); it.simpleQueryForLong() == 1L }
    if (remaining.isEmpty() || (remaining.size == 1 && !custom)) {
        execSQL("DELETE FROM local_merge_rules WHERE group_id = ?", arrayOf(groupId))
        execSQL("DELETE FROM local_merge_groups WHERE id = ?", arrayOf(groupId))
    } else if (remaining.none { it.second }) {
        execSQL(
            """UPDATE local_merge_rules SET is_primary = 1
            WHERE group_id = ? AND source_key = (SELECT source_key FROM local_merge_rules WHERE group_id = ? ORDER BY created_at LIMIT 1)""",
            arrayOf(groupId, groupId),
        )
        if (!custom) {
            val (firstName, firstArtist, firstAlbum) = remaining.first().first
            compileStatement(
                "UPDATE local_merge_groups SET display_name = ?, display_artist = ?, display_album = ? WHERE id = ?"
            ).use { s ->
                s.bindString(1, firstName)
                if (firstArtist == null) s.bindNull(2) else s.bindString(2, firstArtist)
                if (firstAlbum == null) s.bindNull(3) else s.bindString(3, firstAlbum)
                s.bindLong(4, groupId)
                s.executeUpdateDelete()
            }
        }
    }
    return true
}

internal fun SQLiteDatabase.dissolveLocalMergeGroup(groupId: Long): Boolean {
    execSQL("DELETE FROM local_merge_rules WHERE group_id = ?", arrayOf(groupId))
    return compileStatement("DELETE FROM local_merge_groups WHERE id = ?")
        .use { it.bindLong(1, groupId); it.executeUpdateDelete() > 0 }
}

internal fun SQLiteDatabase.addLocalMergeExclusion(
    kind: LocalMergeKind,
    firstKeyHex: String,
    firstLabel: String,
    secondKeyHex: String,
    secondLabel: String,
    reason: LocalExclusionReason,
    nowSec: Long = System.currentTimeMillis() / 1_000L,
): Boolean {
    val a = firstKeyHex.hexToBytes()
    val b = secondKeyHex.hexToBytes()
    val cmp = compareUnsignedBytes(a, b)
    if (cmp == 0) return false
    val (leftKey, leftLbl, rightKey, rightLbl) = if (cmp < 0) {
        ExclusionQuad(a, firstLabel, b, secondLabel)
    } else {
        ExclusionQuad(b, secondLabel, a, firstLabel)
    }
    return compileStatement(
        """INSERT INTO local_merge_exclusions
        (kind, left_key, right_key, reason, left_label, right_label, created_at)
        VALUES (?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(kind, left_key, right_key) DO UPDATE SET
            reason = MAX(reason, excluded.reason),
            left_label = excluded.left_label,
            right_label = excluded.right_label"""
    ).use { stmt ->
        stmt.bindLong(1, kind.code.toLong())
        stmt.bindBlob(2, leftKey)
        stmt.bindBlob(3, rightKey)
        stmt.bindLong(4, reason.code.toLong())
        stmt.bindString(5, leftLbl.take(256))
        stmt.bindString(6, rightLbl.take(256))
        stmt.bindLong(7, nowSec)
        stmt.executeUpdateDelete() > 0
    }
}

private data class ExclusionQuad(
    val leftKey: ByteArray,
    val leftLabel: String,
    val rightKey: ByteArray,
    val rightLabel: String,
)

internal fun SQLiteDatabase.removeLocalMergeExclusion(
    kind: LocalMergeKind,
    leftKeyHex: String,
    rightKeyHex: String,
): Boolean {
    val (l, r) = orderedHexPair(requireHex64(leftKeyHex), requireHex64(rightKeyHex))
    return compileStatement(
        "DELETE FROM local_merge_exclusions WHERE kind = ${kind.code} AND left_key = X'$l' AND right_key = X'$r'"
    ).use { it.executeUpdateDelete() > 0 }
}

internal fun SQLiteDatabase.clearLocalPlaysKeepingRules() {
    if (hasHistoryImportLinks()) delete("history_import_links", null, null)
    for (table in listOf("plays", "tracks", "releases", "credit_artists", "credits", "artists")) {
        delete("history_$table", null, null)
    }
    delete("metadata", "name = 'summary'", null)
    val nextRev = rawQuery("SELECT value FROM metadata WHERE name = 'history_revision'", null).use { c ->
        if (c.moveToFirst()) (c.getString(0).toLongOrNull() ?: 0L) + 1L else 1L
    }
    execSQL("INSERT OR REPLACE INTO metadata(name, value) VALUES ('history_revision', ?)", arrayOf(nextRev.toString()))
}

internal fun SQLiteDatabase.readLocalMergeSummaryFingerprint(
    config: LocalCanonicalConfig,
): LocalMergeSummaryFingerprint? {
    if (!hasLocalMergeSchema()) return null
    val rev = rawQuery("SELECT value FROM metadata WHERE name = 'history_revision'", null).use { c ->
        if (c.moveToFirst()) c.getString(0) else "0"
    }
    val plays = compileStatement("SELECT COUNT(*) FROM history_plays").use { it.simpleQueryForLong() }
    val groups = compileStatement("SELECT COUNT(*) FROM local_merge_groups").use { it.simpleQueryForLong() }.toInt()
    val rules = compileStatement("SELECT COUNT(*) FROM local_merge_rules").use { it.simpleQueryForLong() }
    val exclusions = compileStatement("SELECT COUNT(*) FROM local_merge_exclusions").use { it.simpleQueryForLong() }
    return LocalMergeSummaryFingerprint(
        key = "$rev:$plays:$groups:$rules:$exclusions:${config.encode()}",
        manualGroupCount = groups,
    )
}

internal fun SQLiteDatabase.readLocalMergeSummaryInput(
    passiveSignals: Map<String, Pair<Set<String>, Set<String>>> = emptyMap(),
): LocalMergeSummaryInput? {
    if (!hasLocalMergeSchema()) return null
    val manualCount = compileStatement("SELECT COUNT(*) FROM local_merge_groups").use { it.simpleQueryForLong() }.toInt()
    val (songs, artists, albums) = loadSuggestionEntities(passiveSignals)
    val allExcl = loadAllExclusionsMap()
    return LocalMergeSummaryInput(manualCount, songs, artists, albums, allExcl)
}

internal fun computeLocalMergeSummary(input: LocalMergeSummaryInput): LocalMergeSummary {
    val suggestions = LocalMergeKind.entries.sumOf { kind ->
        LocalListeningCanonicalizer.findSuggestions(
            kind, input.songs, input.artists, input.albums, input.exclusions[kind].orEmpty()
        ).size
    }
    return LocalMergeSummary(input.manualGroupCount, suggestions)
}

internal fun SQLiteDatabase.readLocalMergeSummary(
    passiveSignals: Map<String, Pair<Set<String>, Set<String>>> = emptyMap(),
): LocalMergeSummary =
    readLocalMergeSummaryInput(passiveSignals)?.let(::computeLocalMergeSummary) ?: LocalMergeSummary()

internal fun SQLiteDatabase.readLocalMergeOverview(
    kind: LocalMergeKind,
    passiveSignals: Map<String, Pair<Set<String>, Set<String>>> = emptyMap(),
): LocalMergeOverview {
    if (!hasLocalMergeSchema()) {
        return LocalMergeOverview(kind, emptyList(), emptyList(), emptyList(), emptyList())
    }
    val rawStats = loadRawPlayStats(kind)
    val manualGroups = rawQuery(
        """SELECT id, lower(hex(group_key)), display_name, display_artist, display_album, custom_display
        FROM local_merge_groups WHERE kind = ${kind.code} ORDER BY updated_at DESC, id DESC""",
        null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val rules = rawQuery(
                    """SELECT lower(hex(source_key)), raw_name, raw_artist, raw_album, is_primary
                    FROM local_merge_rules WHERE group_id = ? ORDER BY is_primary DESC, created_at ASC""",
                    arrayOf(id.toString()),
                ).use { rc ->
                    buildList {
                        while (rc.moveToNext()) {
                            val key = rc.getString(0)
                            val stat = rawStats[key]
                            add(
                                LocalMergeRuleItem(
                                    kind = kind,
                                    sourceKeyHex = key,
                                    groupId = id,
                                    rawName = rc.getString(1),
                                    rawArtist = rc.getString(2),
                                    rawAlbum = rc.getString(3),
                                    isPrimary = rc.getInt(4) == 1,
                                    playCount = stat?.first ?: 0L,
                                    medianDurationMs = stat?.second,
                                )
                            )
                        }
                    }
                }
                add(
                    LocalMergeGroupDetail(
                        id = id,
                        kind = kind,
                        groupKeyHex = c.getString(1),
                        displayName = c.getString(2),
                        displayArtist = c.getString(3),
                        displayAlbum = c.getString(4),
                        customDisplay = c.getInt(5) == 1,
                        totalPlays = rules.sumOf { it.playCount },
                        rules = rules,
                    )
                )
            }
        }
    }
    val autoClusters = loadAutoMergedClusters(kind, rawStats)
    val (songs, artists, albums) = loadSuggestionEntities(passiveSignals)
    val allExcl = loadAllExclusionsMap()
    val suggestions = LocalListeningCanonicalizer.findSuggestions(kind, songs, artists, albums, allExcl[kind].orEmpty())
    val exclusions = rawQuery(
        """SELECT lower(hex(left_key)), lower(hex(right_key)), reason, left_label, right_label, created_at
        FROM local_merge_exclusions WHERE kind = ${kind.code} ORDER BY created_at DESC""",
        null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                val reason = LocalExclusionReason.fromCode(c.getInt(2)) ?: continue
                add(
                    LocalMergeExclusionItem(
                        kind, c.getString(0), c.getString(1), reason,
                        c.getString(3), c.getString(4), c.getLong(5),
                    )
                )
            }
        }
    }
    return LocalMergeOverview(kind, manualGroups, autoClusters, suggestions, exclusions)
}

internal fun SQLiteDatabase.searchLocalMergeCandidates(
    kind: LocalMergeKind,
    query: String,
    excludeCanonicalKeyHex: String? = null,
    referenceName: String? = null,
    limit: Int = 80,
): List<LocalMergeCandidateItem> {
    if (!hasLocalMergeSchema()) return emptyList()
    val all = loadAllCandidates(kind).filterNot { it.canonicalKeyHex == excludeCanonicalKeyHex }
    val qNorm = MatchNormalizer.normalizeText(query)
    val qCompact = MatchNormalizer.normalizeCompact(query)
    val refClean = referenceName?.let { MatchNormalizer.normalizeCompact(MatchNormalizer.cleanTitle(it)) }.orEmpty()
    val filtered = if (qNorm.isBlank()) all else all.filter { item ->
        val nameNorm = MatchNormalizer.normalizeText(item.displayName)
        val artistNorm = MatchNormalizer.normalizeText(item.displayArtist.orEmpty())
        val memberMatch = item.members.any {
            MatchNormalizer.normalizeText(it.rawName).contains(qNorm) ||
                MatchNormalizer.normalizeText(it.rawArtist.orEmpty()).contains(qNorm)
        }
        nameNorm.contains(qNorm) || artistNorm.contains(qNorm) || memberMatch ||
            (qCompact.isNotEmpty() && (
                MatchNormalizer.normalizeCompact(item.displayName).contains(qCompact) ||
                    JapaneseRomajiMatcher.areEquivalent(item.displayName, query)
                ))
    }
    return filtered.sortedWith(
        compareByDescending<LocalMergeCandidateItem> { item ->
            if (refClean.isEmpty()) 0 else {
                val c = MatchNormalizer.normalizeCompact(MatchNormalizer.cleanTitle(item.displayName))
                when {
                    c == refClean -> 3
                    c.contains(refClean) || refClean.contains(c) -> 2
                    JapaneseRomajiMatcher.areEquivalent(c, refClean) -> 2
                    else -> 0
                }
            }
        }.thenByDescending { it.playCount }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
    ).take(limit)
}

internal fun SQLiteDatabase.readLocalEntityVariants(
    kind: LocalMergeKind,
    canonicalKeyHex: String,
): LocalEntityVariantsDetail? {
    if (!hasLocalMergeSchema()) return null
    val keyHex = canonicalKeyHex.lowercase()
    val candidate = loadAllCandidates(kind).firstOrNull { it.canonicalKeyHex == keyHex } ?: return null
    val rawStats = loadRawPlayStats(kind)
    val custom = candidate.groupId?.let { gid ->
        rawQuery("SELECT custom_display FROM local_merge_groups WHERE id = ?", arrayOf(gid.toString()))
            .use { if (it.moveToFirst()) it.getInt(0) == 1 else false }
    } ?: false
    val variants = candidate.members.map { m ->
        val stat = rawStats[m.sourceKeyHex]
        LocalAutoMergedVariant(
            rawKeyHex = m.sourceKeyHex,
            rawName = m.rawName,
            rawArtist = m.rawArtist,
            rawAlbum = m.rawAlbum,
            playCount = stat?.first ?: 0L,
            medianDurationMs = stat?.second,
        )
    }.sortedByDescending { it.playCount }
    return LocalEntityVariantsDetail(
        kind = kind,
        canonicalKeyHex = candidate.canonicalKeyHex,
        displayName = candidate.displayName,
        displayArtist = candidate.displayArtist,
        displayAlbum = candidate.displayAlbum,
        groupId = candidate.groupId,
        customDisplay = custom,
        totalPlays = candidate.playCount,
        variants = variants,
    )
}

internal fun SQLiteDatabase.mergeLocalRulesFrom(source: SQLiteDatabase, checkActive: () -> Unit) {
    if (!hasLocalMergeSchema() || !source.hasLocalMergeSchema()) return
    data class SourceGroup(
        val id: Long,
        val kind: LocalMergeKind,
        val displayName: String,
        val displayArtist: String?,
        val displayAlbum: String?,
        val customDisplay: Boolean,
        val updatedAt: Long,
    )
    val sourceGroups = source.rawQuery(
        "SELECT id, kind, display_name, display_artist, display_album, custom_display, updated_at FROM local_merge_groups ORDER BY id",
        null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                val kind = LocalMergeKind.fromCode(c.getInt(1)) ?: continue
                add(SourceGroup(c.getLong(0), kind, c.getString(2), c.getString(3), c.getString(4), c.getInt(5) == 1, c.getLong(6)))
            }
        }
    }
    for (group in sourceGroups) {
        checkActive()
        val members = source.rawQuery(
            "SELECT lower(hex(source_key)), raw_name, raw_artist, raw_album, is_primary FROM local_merge_rules WHERE group_id = ?",
            arrayOf(group.id.toString()),
        ).use { rc ->
            buildList {
                while (rc.moveToNext()) {
                    add(
                        LocalMergeMemberInput(
                            rc.getString(0), rc.getString(1), rc.getString(2), rc.getString(3), rc.getInt(4) == 1
                        )
                    )
                }
            }
        }
        if (members.isEmpty()) continue
        // If any source_key already lives in a local group, keep the destination device's display labels!
        val existingKeeper = members.firstNotNullOfOrNull { m ->
            rawQuery(
                """SELECT g.id, g.display_name, g.display_artist, g.display_album, g.custom_display
                FROM local_merge_rules r JOIN local_merge_groups g ON g.id = r.group_id
                WHERE r.kind = ${group.kind.code} AND r.source_key = X'${m.sourceKeyHex}'""",
                null,
            ).use { c ->
                if (c.moveToFirst()) {
                    KeeperDisplay(c.getString(1), c.getString(2), c.getString(3), c.getInt(4) == 1)
                } else null
            }
        }
        if (existingKeeper != null) {
            upsertLocalMergeGroup(
                kind = group.kind,
                members = members.map { it.copy(isPrimary = false) },
                displayName = existingKeeper.name,
                displayArtist = existingKeeper.artist,
                displayAlbum = existingKeeper.album,
                customDisplay = existingKeeper.custom,
                nowSec = group.updatedAt,
            )
        } else {
            upsertLocalMergeGroup(
                kind = group.kind,
                members = members,
                displayName = group.displayName,
                displayArtist = group.displayArtist,
                displayAlbum = group.displayAlbum,
                customDisplay = group.customDisplay,
                nowSec = group.updatedAt,
            )
        }
    }

    // Merge exclusions unless the pair is now manually merged into the same group.
    val currentRules = loadRulesMap()
    source.rawQuery(
        "SELECT kind, lower(hex(left_key)), lower(hex(right_key)), reason, left_label, right_label, created_at FROM local_merge_exclusions",
        null,
    ).use { c ->
        while (c.moveToNext()) {
            checkActive()
            val kind = LocalMergeKind.fromCode(c.getInt(0)) ?: continue
            val left = c.getString(1)
            val right = c.getString(2)
            val reason = LocalExclusionReason.fromCode(c.getInt(3)) ?: continue
            val map = currentRules[kind].orEmpty()
            val gL = map[left]
            val gR = map[right]
            if (gL != null && gL == gR) continue
            addLocalMergeExclusion(kind, left, c.getString(4), right, c.getString(5), reason, c.getLong(6))
        }
    }
}

private data class KeeperDisplay(val name: String, val artist: String?, val album: String?, val custom: Boolean)

internal fun SQLiteDatabase.validateLocalMergeTables() {
    fun badText(col: String) =
        "($col IS NOT NULL AND (typeof($col) != 'text' OR length(CAST($col AS BLOB)) > $MAX_LISTENING_TEXT_BYTES))"
    fun checkNone(sql: String) = rawQuery(sql, null).use { require(!it.moveToFirst()) }

    checkNone(
        """SELECT 1 FROM local_merge_groups WHERE kind NOT IN (1, 2, 3)
        OR typeof(group_key) != 'blob' OR length(group_key) != 16
        OR typeof(display_name) != 'text' OR length(trim(display_name)) = 0 OR ${badText("display_name")}
        OR ${badText("display_artist")} OR ${badText("display_album")}
        OR custom_display NOT IN (0, 1)
        OR typeof(created_at) != 'integer' OR created_at < 0
        OR typeof(updated_at) != 'integer' OR updated_at < 0 LIMIT 1"""
    )
    checkNone(
        """SELECT 1 FROM local_merge_rules r LEFT JOIN local_merge_groups g ON g.id = r.group_id
        WHERE r.kind NOT IN (1, 2, 3)
        OR typeof(r.source_key) != 'blob' OR length(r.source_key) != 32
        OR g.id IS NULL OR g.kind != r.kind
        OR typeof(r.raw_name) != 'text' OR ${badText("r.raw_name")}
        OR ${badText("r.raw_artist")} OR ${badText("r.raw_album")}
        OR r.is_primary NOT IN (0, 1)
        OR typeof(r.created_at) != 'integer' OR r.created_at < 0 LIMIT 1"""
    )
    checkNone(
        """SELECT 1 FROM local_merge_exclusions WHERE kind NOT IN (1, 2, 3)
        OR typeof(left_key) != 'blob' OR length(left_key) != 32
        OR typeof(right_key) != 'blob' OR length(right_key) != 32
        OR left_key >= right_key
        OR reason NOT IN (1, 2)
        OR typeof(left_label) != 'text' OR ${badText("left_label")}
        OR typeof(right_label) != 'text' OR ${badText("right_label")}
        OR typeof(created_at) != 'integer' OR created_at < 0 LIMIT 1"""
    )
    checkNone(
        """SELECT 1 FROM history_artists a LEFT JOIN local_merge_groups g ON g.id = a.group_id
        WHERE (a.canonical_key IS NOT NULL AND (typeof(a.canonical_key) != 'blob' OR length(a.canonical_key) != 32))
        OR (a.group_id IS NOT NULL AND (g.id IS NULL OR g.kind != 1)) LIMIT 1"""
    )
    checkNone(
        """SELECT 1 FROM history_releases r LEFT JOIN local_merge_groups g ON g.id = r.group_id
        WHERE ${badText("r.raw_artist")}
        OR (r.group_id IS NOT NULL AND (g.id IS NULL OR g.kind != 2)) LIMIT 1"""
    )
    checkNone(
        """SELECT 1 FROM history_tracks t LEFT JOIN local_merge_groups g ON g.id = t.group_id
        WHERE (t.group_id IS NOT NULL AND (g.id IS NULL OR g.kind != 3))
        OR (t.isrc IS NOT NULL AND (typeof(t.isrc) != 'text' OR length(t.isrc) != 12))
        OR (t.provider_track_ref IS NOT NULL AND (typeof(t.provider_track_ref) != 'text' OR length(CAST(t.provider_track_ref AS BLOB)) > 255))
        LIMIT 1"""
    )
    rawQuery("SELECT isrc FROM history_tracks WHERE isrc IS NOT NULL", null).use { c ->
        while (c.moveToNext()) require(LocalListeningCanonicalizer.normalizeIsrc(c.getString(0)) == c.getString(0))
    }
    rawQuery("SELECT value FROM metadata WHERE name = ?", arrayOf(CANONICAL_CONFIG_META_KEY)).use { c ->
        if (c.moveToFirst()) require(LocalCanonicalConfig.decode(c.getString(0)) != null)
    }
}

private data class GroupRow(
    val id: Long,
    val kind: LocalMergeKind,
    val groupKey: ByteArray,
    val displayName: String,
    val displayArtist: String?,
    val displayAlbum: String?,
)

private fun SQLiteDatabase.loadGroupsMap(): Map<Long, GroupRow> =
    rawQuery("SELECT id, kind, group_key, display_name, display_artist, display_album FROM local_merge_groups", null).use { c ->
        buildMap {
            while (c.moveToNext()) {
                val kind = LocalMergeKind.fromCode(c.getInt(1)) ?: continue
                put(c.getLong(0), GroupRow(c.getLong(0), kind, c.getBlob(2), c.getString(3), c.getString(4), c.getString(5)))
            }
        }
    }

private fun SQLiteDatabase.loadRulesMap(): Map<LocalMergeKind, Map<String, Long>> {
    val result = LocalMergeKind.entries.associateWith { mutableMapOf<String, Long>() }
    rawQuery("SELECT kind, lower(hex(source_key)), group_id FROM local_merge_rules", null).use { c ->
        while (c.moveToNext()) {
            val kind = LocalMergeKind.fromCode(c.getInt(0)) ?: continue
            result.getValue(kind)[c.getString(1)] = c.getLong(2)
        }
    }
    return result
}

private fun SQLiteDatabase.loadSplitAutoMap(): Map<LocalMergeKind, Set<Pair<String, String>>> =
    loadExclusionsMap("WHERE reason = ${LocalExclusionReason.SPLIT_AUTO.code}")

private fun SQLiteDatabase.loadAllExclusionsMap(): Map<LocalMergeKind, Set<Pair<String, String>>> =
    loadExclusionsMap("")

private fun SQLiteDatabase.loadExclusionsMap(where: String): Map<LocalMergeKind, Set<Pair<String, String>>> {
    val result = LocalMergeKind.entries.associateWith { mutableSetOf<Pair<String, String>>() }
    rawQuery("SELECT kind, lower(hex(left_key)), lower(hex(right_key)) FROM local_merge_exclusions $where", null).use { c ->
        while (c.moveToNext()) {
            val kind = LocalMergeKind.fromCode(c.getInt(0)) ?: continue
            result.getValue(kind).add(orderedHexPair(c.getString(1), c.getString(2)))
        }
    }
    return result
}

private fun SQLiteDatabase.loadRawPlayStats(kind: LocalMergeKind): Map<String, Pair<Long, Long?>> = when (kind) {
    LocalMergeKind.ARTIST -> rawQuery(
        """SELECT a.name, COUNT(*) FROM history_plays p
        JOIN history_tracks t ON t.id = p.track
        JOIN history_credit_artists ca ON ca.credit = t.credit
        JOIN history_artists a ON a.id = ca.artist GROUP BY a.id""",
        null,
    ).use { c ->
        val map = mutableMapOf<String, Long>()
        while (c.moveToNext()) {
            val key = LocalListeningCanonicalizer.rawArtistKey(c.getString(0)).toHexLower()
            map[key] = (map[key] ?: 0L) + c.getLong(1)
        }
        map.mapValues { it.value to null }
    }
    LocalMergeKind.ALBUM -> rawQuery(
        """SELECT r.title, COALESCE(r.raw_artist, c.label), COUNT(*) FROM history_plays p
        JOIN history_tracks t ON t.id = p.track
        JOIN history_credits c ON c.id = t.credit
        JOIN history_releases r ON r.id = t.release
        WHERE r.title IS NOT NULL AND r.title <> '' GROUP BY r.id""",
        null,
    ).use { c ->
        val map = mutableMapOf<String, Long>()
        while (c.moveToNext()) {
            val key = LocalListeningCanonicalizer.rawAlbumKey(c.getString(0), c.getString(1)).toHexLower()
            map[key] = (map[key] ?: 0L) + c.getLong(2)
        }
        map.mapValues { it.value to null }
    }
    LocalMergeKind.SONG -> rawQuery(
        """SELECT t.id, t.title, c.label, p.duration_ms, COUNT(*) FROM history_plays p
        JOIN history_tracks t ON t.id = p.track
        JOIN history_credits c ON c.id = t.credit WHERE t.title <> ''
        GROUP BY t.id, p.duration_ms""",
        null,
    ).use { c ->
        val counts = mutableMapOf<String, Long>()
        val durs = mutableMapOf<String, MutableMap<Long, Long>>()
        val rawKeysByTrack = HashMap<Long, String>()
        while (c.moveToNext()) {
            val trackId = c.getLong(0)
            val key = rawKeysByTrack.getOrPut(trackId) {
                LocalListeningCanonicalizer.rawSongKey(c.getString(1), c.getString(2)).toHexLower()
            }
            val cnt = c.getLong(4)
            counts[key] = (counts[key] ?: 0L) + cnt
            if (!c.isNull(3)) {
                val d = c.getLong(3)
                if (d > 0L && cnt > 0L) {
                    val map = durs.getOrPut(key) { mutableMapOf() }
                    map[d] = (map[d] ?: 0L) + cnt
                }
            }
        }
        counts.mapValues { (k, count) -> count to LocalListeningCanonicalizer.weightedMedianDuration(durs[k].orEmpty()) }
    }
}

private fun SQLiteDatabase.loadAutoMergedClusters(
    kind: LocalMergeKind,
    precomputedRawStats: Map<String, Pair<Long, Long?>>? = null,
): List<LocalAutoMergedCluster> {
    val clusters = loadAllCandidates(kind).filter { it.groupId == null && it.variantCount > 1 }
    if (clusters.isEmpty()) return emptyList()
    val rawStats = precomputedRawStats ?: loadRawPlayStats(kind)
    return clusters.map { item ->
        LocalAutoMergedCluster(
            kind = kind,
            canonicalKeyHex = item.canonicalKeyHex,
            displayName = item.displayName,
            displayArtist = item.displayArtist,
            totalPlays = item.playCount,
            variants = item.members.map { m ->
                val stat = rawStats[m.sourceKeyHex]
                LocalAutoMergedVariant(m.sourceKeyHex, m.rawName, m.rawArtist, m.rawAlbum, stat?.first ?: 0L, stat?.second)
            }.sortedByDescending { it.playCount },
        )
    }.sortedByDescending { it.totalPlays }
}

private fun SQLiteDatabase.loadAllCandidates(kind: LocalMergeKind): List<LocalMergeCandidateItem> {
    val groups = loadGroupsMap()
    return when (kind) {
        LocalMergeKind.ARTIST -> {
            val counts = mutableMapOf<String, Long>()
            rawQuery(
                """WITH track_counts AS (
                    SELECT track AS track_id, COUNT(*) AS cnt FROM history_plays GROUP BY track
                ),
                credit_canon AS (
                    SELECT DISTINCT ca.credit, lower(hex(a.canonical_key)) AS ck
                    FROM history_credit_artists ca JOIN history_artists a ON a.id = ca.artist
                )
                SELECT cc.ck, SUM(tc.cnt) FROM track_counts tc
                JOIN history_tracks t ON t.id = tc.track_id
                JOIN credit_canon cc ON cc.credit = t.credit GROUP BY cc.ck""",
                null,
            ).use { c -> while (c.moveToNext()) counts[c.getString(0)] = c.getLong(1) }

            data class ArtistAcc(var groupId: Long? = null, val members: MutableMap<String, Triple<String, Long, Long>> = linkedMapOf())
            val map = linkedMapOf<String, ArtistAcc>()
            rawQuery(
                """WITH track_counts AS (
                    SELECT track AS track_id, COUNT(*) AS cnt, COALESCE(MAX(at), 0) AS latest FROM history_plays GROUP BY track
                )
                SELECT lower(hex(a.canonical_key)), a.group_id, a.name, SUM(tc.cnt), COALESCE(MAX(tc.latest), 0)
                FROM history_artists a
                JOIN history_credit_artists ca ON ca.artist = a.id
                JOIN history_tracks t ON t.credit = ca.credit
                JOIN track_counts tc ON tc.track_id = t.id
                WHERE a.name <> '' GROUP BY a.id""",
                null,
            ).use { c ->
                while (c.moveToNext()) {
                    val ck = c.getString(0)
                    val gid = if (c.isNull(1)) null else c.getLong(1)
                    val name = c.getString(2)
                    val cnt = c.getLong(3)
                    val latest = c.getLong(4)
                    val rawHex = LocalListeningCanonicalizer.rawArtistKey(name).toHexLower()
                    val acc = map.getOrPut(ck) { ArtistAcc(gid) }
                    if (gid != null) acc.groupId = gid
                    val prev = acc.members[rawHex]
                    acc.members[rawHex] = if (prev == null || cnt > prev.second) {
                        Triple(name, (prev?.second ?: 0L) + cnt, maxOf(prev?.third ?: 0L, latest))
                    } else Triple(prev.first, prev.second + cnt, maxOf(prev.third, latest))
                }
            }
            map.entries.map { (ck, acc) ->
                val group = acc.groupId?.let(groups::get)
                val best = acc.members.entries.maxWithOrNull(compareBy<Map.Entry<String, Triple<String, Long, Long>>> { it.value.second }.thenBy { it.value.third })
                val members = acc.members.entries.map { (rk, v) ->
                    LocalMergeMemberInput(rk, v.first)
                }
                LocalMergeCandidateItem(
                    kind = LocalMergeKind.ARTIST,
                    canonicalKeyHex = ck,
                    groupId = group?.id,
                    displayName = group?.displayName ?: best?.value?.first.orEmpty(),
                    displayArtist = null,
                    displayAlbum = null,
                    playCount = counts[ck] ?: 0L,
                    medianDurationMs = null,
                    members = members,
                    variantCount = members.size,
                )
            }
        }
        LocalMergeKind.ALBUM -> {
            data class AlbumRaw(val name: String, val artist: String, val count: Long, val latest: Long)
            data class AlbumAcc(var groupId: Long? = null, var total: Long = 0L, val members: MutableMap<String, AlbumRaw> = linkedMapOf())
            val map = linkedMapOf<String, AlbumAcc>()
            rawQuery(
                """WITH track_counts AS (
                    SELECT track AS track_id, COUNT(*) AS cnt, MAX(at) AS latest FROM history_plays GROUP BY track
                )
                SELECT lower(hex(r.album_key)), r.group_id, r.title, COALESCE(r.raw_artist, c.label), SUM(tc.cnt), MAX(tc.latest)
                FROM track_counts tc JOIN history_tracks t ON t.id = tc.track_id
                JOIN history_credits c ON c.id = t.credit
                JOIN history_releases r ON r.id = t.release
                WHERE r.title IS NOT NULL AND r.title <> '' GROUP BY r.id""",
                null,
            ).use { c ->
                while (c.moveToNext()) {
                    val ck = c.getString(0)
                    val gid = if (c.isNull(1)) null else c.getLong(1)
                    val title = c.getString(2)
                    val artist = c.getString(3)
                    val cnt = c.getLong(4)
                    val latest = c.getLong(5)
                    val rk = LocalListeningCanonicalizer.rawAlbumKey(title, artist).toHexLower()
                    val acc = map.getOrPut(ck) { AlbumAcc(gid) }
                    if (gid != null) acc.groupId = gid
                    acc.total += cnt
                    val prev = acc.members[rk]
                    acc.members[rk] = if (prev == null || cnt > prev.count) {
                        AlbumRaw(title, artist, (prev?.count ?: 0L) + cnt, maxOf(prev?.latest ?: 0L, latest))
                    } else prev.copy(count = prev.count + cnt, latest = maxOf(prev.latest, latest))
                }
            }
            map.entries.map { (ck, acc) ->
                val group = acc.groupId?.let(groups::get)
                val best = acc.members.values.maxWithOrNull(compareBy<AlbumRaw> { it.count }.thenBy { it.latest })
                val members = acc.members.entries.map { (rk, v) -> LocalMergeMemberInput(rk, v.name, v.artist) }
                LocalMergeCandidateItem(
                    kind = LocalMergeKind.ALBUM,
                    canonicalKeyHex = ck,
                    groupId = group?.id,
                    displayName = group?.displayName ?: best?.name.orEmpty(),
                    displayArtist = group?.displayArtist ?: best?.artist,
                    displayAlbum = null,
                    playCount = acc.total,
                    medianDurationMs = null,
                    members = members,
                    variantCount = members.size,
                )
            }
        }
        LocalMergeKind.SONG -> {
            data class SongRaw(val title: String, val artist: String, val album: String?, val count: Long, val latest: Long)
            data class SongAcc(
                var groupId: Long? = null,
                var total: Long = 0L,
                val durationCounts: MutableMap<Long, Long> = mutableMapOf(),
                val members: MutableMap<String, SongRaw> = linkedMapOf(),
            )
            val map = linkedMapOf<String, SongAcc>()
            val rawKeysByTrack = HashMap<Long, String>()
            rawQuery(
                """SELECT t.id, lower(hex(t.song_key)), t.group_id, t.title, c.label, r.title,
                    p.duration_ms, COUNT(*), MAX(p.at)
                FROM history_plays p JOIN history_tracks t ON t.id = p.track
                JOIN history_credits c ON c.id = t.credit
                LEFT JOIN history_releases r ON r.id = t.release
                WHERE t.title <> ''
                GROUP BY t.id, p.duration_ms""",
                null,
            ).use { c ->
                while (c.moveToNext()) {
                    val trackId = c.getLong(0)
                    val ck = c.getString(1)
                    val gid = if (c.isNull(2)) null else c.getLong(2)
                    val title = c.getString(3)
                    val artist = c.getString(4)
                    val album = c.getString(5)
                    val cnt = c.getLong(7)
                    val maxAt = c.getLong(8)
                    val rk = rawKeysByTrack.getOrPut(trackId) {
                        LocalListeningCanonicalizer.rawSongKey(title, artist).toHexLower()
                    }
                    val acc = map.getOrPut(ck) { SongAcc(gid) }
                    if (gid != null) acc.groupId = gid
                    acc.total += cnt
                    if (!c.isNull(6)) {
                        val d = c.getLong(6)
                        if (d > 0L && cnt > 0L) {
                            acc.durationCounts[d] = (acc.durationCounts[d] ?: 0L) + cnt
                        }
                    }
                    val prev = acc.members[rk]
                    acc.members[rk] = if (prev == null) SongRaw(title, artist, album, cnt, maxAt)
                    else prev.copy(count = prev.count + cnt, latest = maxOf(prev.latest, maxAt), album = prev.album ?: album)
                }
            }
            map.entries.map { (ck, acc) ->
                val group = acc.groupId?.let(groups::get)
                val best = acc.members.values.maxWithOrNull(compareBy<SongRaw> { it.count }.thenBy { it.latest })
                val members = acc.members.entries.map { (rk, v) -> LocalMergeMemberInput(rk, v.title, v.artist, v.album) }
                LocalMergeCandidateItem(
                    kind = LocalMergeKind.SONG,
                    canonicalKeyHex = ck,
                    groupId = group?.id,
                    displayName = group?.displayName ?: best?.title.orEmpty(),
                    displayArtist = group?.displayArtist ?: best?.artist,
                    displayAlbum = group?.displayAlbum ?: best?.album,
                    playCount = acc.total,
                    medianDurationMs = LocalListeningCanonicalizer.weightedMedianDuration(acc.durationCounts),
                    members = members,
                    variantCount = members.size,
                )
            }
        }
    }
}

private fun SQLiteDatabase.loadSuggestionEntities(
    passiveSignals: Map<String, Pair<Set<String>, Set<String>>>,
): Triple<List<LocalSuggestionEntity>, List<LocalSuggestionEntity>, List<LocalSuggestionEntity>> {
    val creditArtists = mutableMapOf<Long, MutableSet<String>>()
    rawQuery(
        """SELECT ca.credit, lower(hex(a.canonical_key))
        FROM history_credit_artists ca JOIN history_artists a ON a.id = ca.artist
        WHERE a.canonical_key IS NOT NULL""",
        null,
    ).use { c ->
        while (c.moveToNext()) {
            c.getString(1)?.let { key ->
                creditArtists.getOrPut(c.getLong(0)) { mutableSetOf() }.add(key)
            }
        }
    }

    val songArtists = mutableMapOf<String, MutableSet<String>>()
    val songIsrcs = mutableMapOf<String, MutableSet<String>>()
    val songProviders = mutableMapOf<String, MutableSet<String>>()
    val songPlayers = mutableMapOf<String, MutableSet<String>>()
    val rawKeysByTrack = HashMap<Long, String>()
    rawQuery(
        """SELECT t.id, lower(hex(t.song_key)), t.credit, t.isrc, t.provider_track_ref, p.player_package, t.title, c.label
        FROM history_plays p JOIN history_tracks t ON t.id = p.track
        JOIN history_credits c ON c.id = t.credit WHERE t.title <> ''
        GROUP BY t.id, p.player_package""",
        null,
    ).use { c ->
        while (c.moveToNext()) {
            val trackId = c.getLong(0)
            val ck = c.getString(1)
            creditArtists[c.getLong(2)]?.let { songArtists.getOrPut(ck) { mutableSetOf() }.addAll(it) }
            c.getString(3)?.let { songIsrcs.getOrPut(ck) { mutableSetOf() }.add(it) }
            c.getString(4)?.let { songProviders.getOrPut(ck) { mutableSetOf() }.add(it) }
            c.getString(5)?.takeIf { it.isNotBlank() }?.let { songPlayers.getOrPut(ck) { mutableSetOf() }.add(it) }
            val rk = rawKeysByTrack.getOrPut(trackId) {
                LocalListeningCanonicalizer.rawSongKey(c.getString(6), c.getString(7)).toHexLower()
            }
            passiveSignals[rk]?.let { (extraIsrc, extraProv) ->
                if (extraIsrc.isNotEmpty()) songIsrcs.getOrPut(ck) { mutableSetOf() }.addAll(extraIsrc)
                if (extraProv.isNotEmpty()) songProviders.getOrPut(ck) { mutableSetOf() }.addAll(extraProv)
            }
        }
    }

    val albumArtists = mutableMapOf<String, MutableSet<String>>()
    rawQuery(
        """SELECT DISTINCT lower(hex(r.album_key)), t.credit
        FROM history_tracks t JOIN history_releases r ON r.id = t.release
        WHERE r.title IS NOT NULL AND r.title <> ''""",
        null,
    ).use { c ->
        while (c.moveToNext()) {
            creditArtists[c.getLong(1)]?.let { albumArtists.getOrPut(c.getString(0)) { mutableSetOf() }.addAll(it) }
        }
    }

    fun toEntities(kind: LocalMergeKind): List<LocalSuggestionEntity> = loadAllCandidates(kind).map { item ->
        val rawKeys = item.members.mapTo(linkedSetOf()) { it.sourceKeyHex }
        val primary = item.members.firstOrNull { it.isPrimary }?.sourceKeyHex ?: rawKeys.firstOrNull() ?: item.canonicalKeyHex
        LocalSuggestionEntity(
            kind = kind,
            canonicalKeyHex = item.canonicalKeyHex,
            primaryRawKeyHex = primary,
            rawSourceKeys = rawKeys,
            displayName = item.displayName,
            displayArtist = item.displayArtist,
            displayAlbum = item.displayAlbum,
            playCount = item.playCount,
            medianDurationMs = item.medianDurationMs,
            groupId = item.groupId,
            variantCount = item.variantCount,
            resolvedArtistKeys = when (kind) {
                LocalMergeKind.SONG -> songArtists[item.canonicalKeyHex].orEmpty()
                LocalMergeKind.ALBUM -> albumArtists[item.canonicalKeyHex].orEmpty()
                LocalMergeKind.ARTIST -> setOf(item.canonicalKeyHex)
            },
            isrcs = if (kind == LocalMergeKind.SONG) songIsrcs[item.canonicalKeyHex].orEmpty() else emptySet(),
            providerRefs = if (kind == LocalMergeKind.SONG) songProviders[item.canonicalKeyHex].orEmpty() else emptySet(),
            playerPackages = if (kind == LocalMergeKind.SONG) songPlayers[item.canonicalKeyHex].orEmpty() else emptySet(),
        )
    }

    return Triple(toEntities(LocalMergeKind.SONG), toEntities(LocalMergeKind.ARTIST), toEntities(LocalMergeKind.ALBUM))
}

private fun requireHex64(value: String): String {
    val clean = value.lowercase()
    require(clean.length == 64 && clean.all { it in '0'..'9' || it in 'a'..'f' }) { "Invalid 32-byte hex key" }
    return clean
}

private val SECURE_RANDOM = SecureRandom()
