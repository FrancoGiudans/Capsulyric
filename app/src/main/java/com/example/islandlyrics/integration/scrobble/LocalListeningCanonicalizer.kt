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

import com.example.islandlyrics.lyrics.online.provider.AppleMusicIsrc
import com.example.islandlyrics.lyrics.online.selection.CandidateMatcher
import com.example.islandlyrics.lyrics.online.selection.JapaneseRomajiMatcher
import com.example.islandlyrics.lyrics.online.selection.MatchNormalizer
import com.example.islandlyrics.lyrics.online.selection.VersionTag
import com.example.islandlyrics.lyrics.online.selection.VersionTagDetector
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

internal enum class LocalMergeKind(val code: Int, val prefix: String) {
    ARTIST(1, "artist"),
    ALBUM(2, "album"),
    SONG(3, "song");

    companion object {
        fun fromCode(code: Int): LocalMergeKind? = entries.firstOrNull { it.code == code }
        fun fromDimension(dimension: ListeningChartDimension): LocalMergeKind = when (dimension) {
            ListeningChartDimension.ARTIST -> ARTIST
            ListeningChartDimension.ALBUM -> ALBUM
            ListeningChartDimension.SONG -> SONG
        }
    }
}

internal enum class LocalExclusionReason(val code: Int) {
    DISMISSED_SUGGESTION(1),
    SPLIT_AUTO(2);

    companion object {
        fun fromCode(code: Int): LocalExclusionReason? = entries.firstOrNull { it.code == code }
    }
}

internal enum class LocalSuggestionConfidence(val priority: Int) {
    HIGH(3),
    MEDIUM(2),
    REVIEW(1),
}

internal enum class LocalSuggestionReason {
    SAME_ISRC,
    SAME_PROVIDER_TRACK,
    SAME_CLEAN_TITLE,
    BILINGUAL_TITLE,
    ROMAJI_EQUIVALENT,
    REMASTER_VARIANT,
    SIMILAR_DURATION,
    CROSS_SCRIPT_SAME_ARTIST,
    BILINGUAL_ALIAS,
    ISRC_CO_OCCURRENCE,
    SAME_TRACK_CO_OCCURRENCE,
    ALBUM_EDITION_VARIANT,
}

internal data class LocalCanonicalConfig(
    val autoNormalize: Boolean = true,
    val splitArtists: Boolean = true,
) {
    fun encode(): String = "${if (autoNormalize) 1 else 0}:${if (splitArtists) 1 else 0}"

    companion object {
        fun decode(raw: String?): LocalCanonicalConfig? {
            if (raw == null) return null
            val parts = raw.split(':')
            if (parts.size != 2 || parts.any { it != "0" && it != "1" }) return null
            return LocalCanonicalConfig(autoNormalize = parts[0] == "1", splitArtists = parts[1] == "1")
        }
    }
}

internal data class LocalDurationBucketItem<T>(
    val value: T,
    val rawKeyHex: String,
    val medianDurationMs: Long?,
    val playCount: Long,
    val latestAt: Long,
)

internal data class LocalSuggestionEntity(
    val kind: LocalMergeKind,
    val canonicalKeyHex: String,
    val primaryRawKeyHex: String,
    val rawSourceKeys: Set<String>,
    val displayName: String,
    val displayArtist: String? = null,
    val displayAlbum: String? = null,
    val playCount: Long = 0L,
    val medianDurationMs: Long? = null,
    val groupId: Long? = null,
    val variantCount: Int = 1,
    val resolvedArtistKeys: Set<String> = emptySet(),
    val isrcs: Set<String> = emptySet(),
    val providerRefs: Set<String> = emptySet(),
    val playerPackages: Set<String> = emptySet(),
)

internal data class LocalMergeSuggestion(
    val kind: LocalMergeKind,
    val left: LocalSuggestionEntity,
    val right: LocalSuggestionEntity,
    val confidence: LocalSuggestionConfidence,
    val score: Int,
    val reasons: List<LocalSuggestionReason>,
) {
    val stableId: String
        get() = "${kind.code}:${minOf(left.canonicalKeyHex, right.canonicalKeyHex)}:${maxOf(left.canonicalKeyHex, right.canonicalKeyHex)}"
}

internal enum class LocalExtraVersionTag {
    TV_SIZE,
    SHORT_VER,
    DEMO,
    SPEED_UP,
    SLOWED,
    REMASTER,
    RE_RECORDED,
    DELUXE,
}

internal data class LocalVersionSignature(
    val base: Set<VersionTag>,
    val extra: Set<LocalExtraVersionTag>,
) {
    fun withoutRemaster(): LocalVersionSignature =
        LocalVersionSignature(base, extra - LocalExtraVersionTag.REMASTER)

    fun canonicalToken(): String {
        val parts = base.map { it.name }.sorted() + extra.map { it.name }.sorted()
        return parts.joinToString(",")
    }
}

internal object LocalListeningCanonicalizer {

    private val INDIVISIBLE_ARTISTS = setOf(
        "ac/dc",
        "earth, wind & fire",
        "simon & garfunkel",
        "hall & oates",
        "daryl hall & john oates",
        "guns n' roses",
        "tears for fears",
        "mumford & sons",
        "florence + the machine",
        "florence and the machine",
        "above & beyond",
        "chase & status",
        "brooks & dunn",
        "angus & julia stone",
        "belle & sebastian",
        "she & him",
        "kool & the gang",
        "sly & the family stone",
        "ike & tina turner",
        "kc & the sunshine band",
        "nick cave & the bad seeds",
        "tom petty & the heartbreakers",
        "bob marley & the wailers",
        "echo & the bunnymen",
        "crosby, stills & nash",
        "crosby, stills, nash & young",
        "peter, paul & mary",
        "bruce springsteen & the e street band",
        "emerson, lake & palmer",
        "blood, sweat & tears",
        "hoyo-mix",
        "b'z",
        "m-flo",
        "f(x)",
        "g.e.m.",
        "s.h.e",
        "a-ha",
        "r&b",
        "d&b",
    )

    private val INDIVISIBLE_ARTIST_REGEXES = INDIVISIBLE_ARTISTS
        .filter { '/' in it || '&' in it || '+' in it }
        .map { band -> Regex("(?i)(?<![\\p{L}\\p{N}])${Regex.escape(band)}(?![\\p{L}\\p{N}])") }

    private val FEAT_BRACKET_REGEX = Regex(
        """(?i)[\(\[（【]\s*(?:feat\.?|ft\.?|featuring|with)\s+([^\)\]）】]+)[\)\]）】]"""
    )
    private val ARTIST_EXPLICIT_SEP_REGEX = Regex(
        """(?i)\s*[/、;×✕]\s*|\s+[&+]\s+|\s+(?:feat\.?|ft\.?|featuring|with)\s+"""
    )
    private val COMPACT_AMP_REGEX = Regex("""(?<![A-Za-z])&|&(?!\s)""")
    private val SINGLE_ASCII_AMP_REGEX = Regex("""^[A-Za-z0-9]&[A-Za-z0-9]$""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    private val TV_SIZE_REGEX = Regex("""(?<![a-z0-9])(?:tv[\s-]*(?:size|ver\.?|version|edit)|anime[\s-]*(?:ver\.?|version|edit)|(?:op|ed)[\s-]*ver\.?)(?![a-z0-9])""")
    private val SHORT_VER_REGEX = Regex("""(?<![a-z0-9])short[\s-]*(?:ver\.?|version|edit)(?![a-z0-9])""")
    private val DEMO_REGEX = Regex("""(?<![a-z0-9])demo(?:\s+(?:ver\.?|version|tape))?(?![a-z0-9])""")
    private val SPEED_UP_REGEX = Regex("""(?<![a-z0-9])(?:sped[\s-]*up|speed[\s-]*up|nightcore)(?![a-z0-9])""")
    private val SLOWED_REGEX = Regex("""(?<![a-z0-9])slowed(?:\s*(?:\+|and)?\s*(?:reverb|down))?(?![a-z0-9])""")
    private val REMASTER_REGEX = Regex("""(?<![a-z0-9])remaster(?:ed)?(?:\s+\d{4})?(?![a-z0-9])""")
    private val RE_RECORDED_REGEX = Regex("""(?<![a-z0-9])(?:taylor's\s+version|re[\s-]?recorded)(?![a-z0-9])""")
    private val DELUXE_REGEX = Regex("""(?<![a-z0-9])(?:deluxe|expanded|special\s+edition|anniversary|complete\s+edition|bonus\s+track)(?![a-z0-9])""")

    private val ALBUM_EDITION_BRACKET_REGEX = Regex(
        """(?i)[\(\[（【][^()\[\]（）【】]*(?:deluxe|expanded|special|anniversary|complete|remaster|bonus|edition|豪华|特别|典藏|纪念|重制|精选|加长)[^()\[\]（）【】]*[\)\]）】]"""
    )
    private val ALBUM_EDITION_SUFFIX_REGEX = Regex(
        """(?i)\s*[-–—:]\s*(?:deluxe|expanded|special|anniversary|complete|remaster(?:ed)?(?:\s+\d{4})?|bonus\s+track|edition|豪华版?|特别版?|典藏版?|纪念版?|重制版?).*$"""
    )

    private val GENERIC_ALBUM_NAMES = setOf(
        "", "unknown", "unknown album", "<unknown>", "single", "singles", "n/a",
        "未知", "未知专辑", "未知專輯", "单曲", "單曲", "不明", "不明なアルバム", "シングル",
    )

    private const val MAX_DURATION_BUCKET_SIZE = 60
    private const val MIN_DURATION_TOLERANCE_MS = 8_000L
    private const val DURATION_TOLERANCE_RATIO = 0.05
    private const val SUGGESTION_TEXT_DURATION_MIN_MS = 15_000L
    private const val SUGGESTION_TEXT_DURATION_RATIO = 0.08
    private const val SUGGESTION_STRICT_DURATION_MS = 8_000L

    private val SHA256_DIGEST = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-256") }

    fun sha256(value: String): ByteArray =
        requireNotNull(SHA256_DIGEST.get()).apply { reset() }.digest(value.toByteArray(Charsets.UTF_8))

    fun rawArtistKey(name: String): ByteArray = sha256("artist:raw:${name.normalized()}")

    fun rawAlbumKey(album: String, artist: String): ByteArray =
        sha256("album:raw:${album.normalized()}\u0000${artist.normalized()}")

    fun rawSongKey(title: String, artist: String): ByteArray =
        sha256("song:raw:${title.normalized()}\u0000${artist.normalized()}")

    fun groupCanonicalKey(kind: LocalMergeKind, groupKey: ByteArray): ByteArray =
        sha256("${kind.prefix}:group:${groupKey.toHexLower()}")

    fun autoCanonicalKey(kind: LocalMergeKind, baseSafeKey: String, clusterMemberKeys: Collection<String>): ByteArray {
        val anchor = clusterMemberKeys.minOrNull().orEmpty()
        return sha256("${kind.prefix}:auto:$baseSafeKey#$anchor")
    }

    fun safeNormalizeText(value: String): String = MatchNormalizer.normalizeText(value)

    fun isGenericAlbum(album: String?): Boolean = album?.normalized().orEmpty() in GENERIC_ALBUM_NAMES

    fun normalizeIsrc(raw: String?): String? = AppleMusicIsrc.normalize(raw)

    fun normalizeProviderRef(providerId: String?, trackId: String?): String? {
        val p = providerId?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
        val id = trackId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val ref = "$p:$id"
        return ref.takeIf { it.toByteArray(Charsets.UTF_8).size <= 255 }
    }

    fun detectSongVersion(title: String?, album: String?): LocalVersionSignature {
        val base = VersionTagDetector.detect(title, album)
        val text = MatchNormalizer.normalizeText("${title.orEmpty()} ${album.orEmpty()}")
        val extra = if (text.isBlank()) emptySet() else buildSet {
            if (TV_SIZE_REGEX.containsMatchIn(text) || text.contains("电视版") || text.contains("动画版")) add(LocalExtraVersionTag.TV_SIZE)
            if (SHORT_VER_REGEX.containsMatchIn(text) || text.contains("短版")) add(LocalExtraVersionTag.SHORT_VER)
            if (DEMO_REGEX.containsMatchIn(text) || text.contains("小样") || text.contains("デモ")) add(LocalExtraVersionTag.DEMO)
            if (SPEED_UP_REGEX.containsMatchIn(text) || text.contains("加速版") || text.contains("倍速")) add(LocalExtraVersionTag.SPEED_UP)
            if (SLOWED_REGEX.containsMatchIn(text) || text.contains("降速版") || text.contains("慢速")) add(LocalExtraVersionTag.SLOWED)
            if (REMASTER_REGEX.containsMatchIn(text) || text.contains("重制版") || text.contains("母带重制") || text.contains("リマスター")) {
                add(LocalExtraVersionTag.REMASTER)
            }
            if (RE_RECORDED_REGEX.containsMatchIn(text) || text.contains("再录") || text.contains("重录") ||
                text.contains("新录") || text.contains("再録")
            ) add(LocalExtraVersionTag.RE_RECORDED)
        }
        return LocalVersionSignature(base, extra)
    }

    fun detectAlbumEdition(album: String?): LocalVersionSignature {
        val base = VersionTagDetector.detect(album, null)
        val text = MatchNormalizer.normalizeText(album.orEmpty())
        val extra = if (text.isBlank()) emptySet() else buildSet {
            if (DEMO_REGEX.containsMatchIn(text) || text.contains("小样")) add(LocalExtraVersionTag.DEMO)
            if (REMASTER_REGEX.containsMatchIn(text) || text.contains("重制版") || text.contains("母带重制") || text.contains("リマスター")) {
                add(LocalExtraVersionTag.REMASTER)
            }
            if (RE_RECORDED_REGEX.containsMatchIn(text) || text.contains("再录") || text.contains("重录") || text.contains("再録")) {
                add(LocalExtraVersionTag.RE_RECORDED)
            }
            if (DELUXE_REGEX.containsMatchIn(text) || text.contains("豪华版") || text.contains("典藏版") ||
                text.contains("特别版") || text.contains("纪念版")
            ) add(LocalExtraVersionTag.DELUXE)
        }
        return LocalVersionSignature(base, extra)
    }

    fun hasHardSongVersionConflict(
        titleA: String,
        albumA: String?,
        titleB: String,
        albumB: String?,
    ): Boolean {
        if (CandidateMatcher.hasVersionConflict(titleA, albumA.orEmpty(), titleB, albumB)) return true
        val sigA = detectSongVersion(titleA, albumA).withoutRemaster()
        val sigB = detectSongVersion(titleB, albumB).withoutRemaster()
        return sigA != sigB
    }

    fun hasRemasterDifference(titleA: String, albumA: String?, titleB: String, albumB: String?): Boolean {
        val a = LocalExtraVersionTag.REMASTER in detectSongVersion(titleA, albumA).extra
        val b = LocalExtraVersionTag.REMASTER in detectSongVersion(titleB, albumB).extra
        return a != b
    }

    /**
     * Conservatively splits explicit multi-artist collaborations while preserving
     * known indivisible band names, user-pinned raw credits, and non-feat parenthetical
     * bilingual aliases such as `"陈奕迅 (Eason Chan)"`.
     */
    fun splitArtists(
        credit: String,
        splitEnabled: Boolean,
        pinnedUnsplitRawKeys: Set<String> = emptySet(),
    ): List<String> {
        val trimmed = credit.trim().replace(MULTI_SPACE_REGEX, " ")
        if (trimmed.isEmpty()) return emptyList()
        if (!splitEnabled) return listOf(trimmed)
        if (rawArtistKey(trimmed).toHexLower() in pinnedUnsplitRawKeys) return listOf(trimmed)
        val safeWhole = safeNormalizeText(trimmed)
        if (safeWhole in INDIVISIBLE_ARTISTS) return listOf(trimmed)

        val segments = mutableListOf<String>()
        val main = FEAT_BRACKET_REGEX.replace(trimmed) { match ->
            val featured = match.groupValues[1].trim()
            if (featured.isNotEmpty()) segments += featured
            " "
        }.trim()
        if (main.isNotEmpty()) segments.add(0, main)

        val result = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        for (segment in segments) {
            for (atom in splitSegmentSafely(segment)) {
                val cleaned = atom.trim().replace(MULTI_SPACE_REGEX, " ")
                if (cleaned.isEmpty()) continue
                val key = cleaned.normalized()
                if (seen.add(key)) result += cleaned
            }
        }
        return result.ifEmpty { listOf(trimmed) }
    }

    private fun splitSegmentSafely(segment: String): List<String> {
        val protectedMap = mutableMapOf<String, String>()
        var masked = segment
        // Normalize fullwidth separators without mutating case/script of artist text.
        masked = masked.replace('＆', '&').replace('／', '/').replace('；', ';').replace('＋', '+')
        var placeholderIndex = 0
        for (regex in INDIVISIBLE_ARTIST_REGEXES) {
            masked = regex.replace(masked) { match ->
                val token = "\uE000BAND${placeholderIndex++}\uE001"
                protectedMap[token] = match.value
                token
            }
        }
        val roughParts = masked.split(ARTIST_EXPLICIT_SEP_REGEX)
        val expanded = mutableListOf<String>()
        for (part in roughParts) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            if ('&' in trimmed && !SINGLE_ASCII_AMP_REGEX.matches(trimmed) && COMPACT_AMP_REGEX.containsMatchIn(trimmed)) {
                val sub = trimmed.split('&').map(String::trim)
                if (sub.size >= 2 && sub.all { it.length >= 2 || it.any { ch -> ch.code > 0x7F } }) {
                    expanded.addAll(sub)
                    continue
                }
            }
            expanded += trimmed
        }
        return expanded.map { token ->
            var restored = token
            protectedMap.forEach { (placeholder, original) -> restored = restored.replace(placeholder, original) }
            restored
        }
    }

    fun songBaseSafeKey(
        title: String,
        album: String?,
        resolvedArtistKeys: Collection<String>,
    ): String {
        val safeTitle = safeNormalizeText(title)
        val artists = resolvedArtistKeys.distinct().sorted().joinToString(",")
        val version = detectSongVersion(title, album).canonicalToken()
        return "$safeTitle\u0000$artists\u0000$version"
    }

    fun albumBaseSafeKey(
        album: String,
        resolvedArtistKeys: Collection<String>,
    ): String {
        val safeAlbum = safeNormalizeText(album)
        val artists = resolvedArtistKeys.distinct().sorted().joinToString(",")
        val edition = detectAlbumEdition(album).canonicalToken()
        return "$safeAlbum\u0000$artists\u0000$edition"
    }

    fun durationToleranceMs(a: Long, b: Long): Long =
        maxOf(MIN_DURATION_TOLERANCE_MS, (minOf(a, b) * DURATION_TOLERANCE_RATIO).toLong())

    fun isDurationAutoCompatible(a: Long?, b: Long?): Boolean {
        val validA = a?.takeIf { it > 0L }
        val validB = b?.takeIf { it > 0L }
        if (validA == null && validB == null) return true
        if (validA == null || validB == null) return false
        return abs(validA - validB) <= durationToleranceMs(validA, validB)
    }

    fun medianDuration(durations: List<Long>): Long? {
        val valid = durations.filter { it > 0L }.sorted()
        if (valid.isEmpty()) return null
        val mid = valid.size / 2
        return if (valid.size % 2 == 1) valid[mid] else (valid[mid - 1] + valid[mid]) / 2L
    }

    fun weightedMedianDuration(counts: Map<Long, Long>): Long? {
        if (counts.isEmpty()) return null
        val sorted = counts.entries
            .filter { it.key > 0L && it.value > 0L }
            .sortedBy { it.key }
        val total = sorted.sumOf { it.value }
        if (total <= 0L) return null
        val lowerIdx = (total - 1L) / 2L
        val upperIdx = total / 2L
        var lowerVal = 0L
        var upperVal = 0L
        var foundLower = false
        var seen = 0L
        for ((duration, count) in sorted) {
            seen += count
            if (!foundLower && seen > lowerIdx) {
                lowerVal = duration
                foundLower = true
            }
            if (seen > upperIdx) {
                upperVal = duration
                break
            }
        }
        return (lowerVal + upperVal) / 2L
    }

    /**
     * Complete-linkage duration clustering so chains like 180s -> 187s -> 194s -> 201s
     * never drift beyond tolerance. Unknown durations stay separated from known ones.
     */
    fun <T> clusterByDuration(items: List<LocalDurationBucketItem<T>>): List<List<LocalDurationBucketItem<T>>> {
        if (items.size <= 1) return if (items.isEmpty()) emptyList() else listOf(items)
        val unknown = items.filter { (it.medianDurationMs ?: 0L) <= 0L }
        val known = items.filter { (it.medianDurationMs ?: 0L) > 0L }
            .sortedWith(compareBy<LocalDurationBucketItem<T>> { it.medianDurationMs }.thenBy { it.rawKeyHex })
        val clusters = mutableListOf<MutableList<LocalDurationBucketItem<T>>>()
        var currentMin = 0L
        for (item in known) {
            val d = requireNotNull(item.medianDurationMs)
            val current = clusters.lastOrNull()
            if (current == null || d - currentMin > durationToleranceMs(currentMin, d)) {
                clusters += mutableListOf(item)
                currentMin = d
            } else {
                current += item
            }
        }
        if (unknown.isNotEmpty()) clusters += unknown.toMutableList()
        return clusters
    }

    /**
     * Deterministic greedy partitioning honoring pairwise SPLIT_AUTO exclusions.
     */
    fun <T> partitionWithExclusions(
        items: List<LocalDurationBucketItem<T>>,
        excludedPairs: Set<Pair<String, String>>,
    ): List<List<LocalDurationBucketItem<T>>> {
        if (items.size <= 1 || excludedPairs.isEmpty()) return if (items.isEmpty()) emptyList() else listOf(items)
        val relevant = items.mapTo(mutableSetOf()) { it.rawKeyHex }
        val hasConflict = excludedPairs.any { (l, r) -> l in relevant && r in relevant }
        if (!hasConflict) return listOf(items)

        val ordered = items.sortedWith(
            compareByDescending<LocalDurationBucketItem<T>> { it.playCount }
                .thenByDescending { it.latestAt }
                .thenBy { it.rawKeyHex }
        )
        val groups = mutableListOf<MutableList<LocalDurationBucketItem<T>>>()
        for (item in ordered) {
            val target = groups.firstOrNull { group ->
                group.none { existing -> orderedHexPair(existing.rawKeyHex, item.rawKeyHex) in excludedPairs }
            }
            if (target != null) target += item else groups += mutableListOf(item)
        }
        return groups
    }

    fun isSafePassiveSignal(
        trackTitle: String,
        trackAlbum: String?,
        trackDurationMs: Long,
        matchedTitle: String?,
        matchedAlbum: String?,
        matchedDurationMs: Long?,
    ): Boolean {
        if (matchedDurationMs != null && matchedDurationMs > 0L && trackDurationMs > 0L) {
            if (abs(trackDurationMs - matchedDurationMs) > 5_000L) return false
        }
        if (!matchedTitle.isNullOrBlank()) {
            if (hasHardSongVersionConflict(trackTitle, trackAlbum, matchedTitle, matchedAlbum)) return false
        }
        return true
    }

    fun stripAlbumEdition(album: String): String {
        val noBracket = album.replace(ALBUM_EDITION_BRACKET_REGEX, " ")
        val noSuffix = noBracket.replace(ALBUM_EDITION_SUFFIX_REGEX, " ")
        return noSuffix.replace(MULTI_SPACE_REGEX, " ").trim().ifEmpty { album.trim() }
    }

    fun findSuggestions(
        kind: LocalMergeKind,
        songs: List<LocalSuggestionEntity>,
        artists: List<LocalSuggestionEntity>,
        albums: List<LocalSuggestionEntity>,
        excludedPairs: Set<Pair<String, String>>,
        limit: Int = 60,
    ): List<LocalMergeSuggestion> = when (kind) {
        LocalMergeKind.SONG -> findSongSuggestions(songs, excludedPairs, limit)
        LocalMergeKind.ARTIST -> findArtistSuggestions(artists, songs, excludedPairs, limit)
        LocalMergeKind.ALBUM -> findAlbumSuggestions(albums, excludedPairs, limit)
    }

    private fun findSongSuggestions(
        songs: List<LocalSuggestionEntity>,
        excludedPairs: Set<Pair<String, String>>,
        limit: Int,
    ): List<LocalMergeSuggestion> {
        if (songs.size < 2) return emptyList()
        val pairs = LinkedHashSet<Pair<Int, Int>>()
        fun addBucket(indices: List<Int>, cap: Int = MAX_DURATION_BUCKET_SIZE) {
            if (indices.size < 2 || indices.size > cap) return
            for (i in 0 until indices.lastIndex) {
                for (j in i + 1 until indices.size) {
                    val a = indices[i]
                    val b = indices[j]
                    pairs += if (a < b) a to b else b to a
                }
            }
        }

        val byIsrc = mutableMapOf<String, MutableList<Int>>()
        val byProvider = mutableMapOf<String, MutableList<Int>>()
        val byCleanTitle = mutableMapOf<String, MutableList<Int>>()
        val byArtistDuration = mutableMapOf<Pair<String, Long>, MutableList<Int>>()

        songs.forEachIndexed { index, song ->
            song.isrcs.forEach { byIsrc.getOrPut(it) { mutableListOf() }.add(index) }
            song.providerRefs.forEach { byProvider.getOrPut(it) { mutableListOf() }.add(index) }
            val clean = MatchNormalizer.normalizeCompact(MatchNormalizer.cleanTitle(song.displayName))
            if (clean.length >= 2) byCleanTitle.getOrPut(clean) { mutableListOf() }.add(index)
            val bilingual = MatchNormalizer.extractBilingualPrimaryTitle(song.displayName)
                ?.let(MatchNormalizer::normalizeCompact)
            if (!bilingual.isNullOrBlank() && bilingual.length >= 2 && bilingual != clean) {
                byCleanTitle.getOrPut(bilingual) { mutableListOf() }.add(index)
            }
            val duration = song.medianDurationMs?.takeIf { it > 0L }
            if (duration != null) {
                val bucket = duration / 5_000L
                song.resolvedArtistKeys.forEach { artistKey ->
                    byArtistDuration.getOrPut(artistKey to bucket) { mutableListOf() }.add(index)
                }
            }
        }

        byIsrc.values.forEach { addBucket(it, cap = 200) }
        byProvider.values.forEach { addBucket(it, cap = 200) }
        byCleanTitle.values.forEach { addBucket(it) }
        byArtistDuration.forEach { (key, list) ->
            addBucket(list)
            val next = byArtistDuration[key.first to (key.second + 1L)]
            if (next != null && list.size <= MAX_DURATION_BUCKET_SIZE && next.size <= MAX_DURATION_BUCKET_SIZE) {
                for (a in list) for (b in next) if (a != b) pairs += if (a < b) a to b else b to a
            }
        }

        return pairs.mapNotNull { (i, j) -> scoreSongPair(songs[i], songs[j], excludedPairs) }
            .sortedWith(SUGGESTION_ORDER)
            .take(limit)
    }

    private fun scoreSongPair(
        first: LocalSuggestionEntity,
        second: LocalSuggestionEntity,
        excludedPairs: Set<Pair<String, String>>,
    ): LocalMergeSuggestion? {
        if (first.canonicalKeyHex == second.canonicalKeyHex) return null
        if (isEntityPairExcluded(first, second, excludedPairs)) return null
        if (hasHardSongVersionConflict(first.displayName, first.displayAlbum, second.displayName, second.displayAlbum)) {
            return null
        }

        val sameIsrc = first.isrcs.any { it in second.isrcs }
        val sameProvider = first.providerRefs.any { it in second.providerRefs }
        val d1 = first.medianDurationMs?.takeIf { it > 0L }
        val d2 = second.medianDurationMs?.takeIf { it > 0L }
        val durationDiff = if (d1 != null && d2 != null) abs(d1 - d2) else null

        val cleanA = MatchNormalizer.normalizeCompact(MatchNormalizer.cleanTitle(first.displayName))
        val cleanB = MatchNormalizer.normalizeCompact(MatchNormalizer.cleanTitle(second.displayName))
        val sameClean = cleanA.isNotEmpty() && cleanA == cleanB
        val biA = MatchNormalizer.extractBilingualPrimaryTitle(first.displayName)?.let(MatchNormalizer::normalizeCompact)
        val biB = MatchNormalizer.extractBilingualPrimaryTitle(second.displayName)?.let(MatchNormalizer::normalizeCompact)
        val bilingualMatch = !sameClean && (
            (biA != null && biA == cleanB) || (biB != null && biB == cleanA) || (biA != null && biA == biB)
            )
        val romajiMatch = !sameClean && !bilingualMatch &&
            cleanA.isNotEmpty() && cleanB.isNotEmpty() && JapaneseRomajiMatcher.areEquivalent(cleanA, cleanB)
        val sameArtist = first.resolvedArtistKeys.any { it in second.resolvedArtistKeys }
        val artistOverlap = sameArtist || MatchNormalizer.computeArtistOverlap(
            first.displayArtist.orEmpty(), second.displayArtist.orEmpty()
        ).hasOverlap
        val crossScript = sameArtist && !sameClean && !bilingualMatch && !romajiMatch &&
            MatchNormalizer.hasScriptDifference(first.displayName, second.displayName) &&
            durationDiff != null && durationDiff <= 3_000L
        val remasterDiff = hasRemasterDifference(first.displayName, first.displayAlbum, second.displayName, second.displayAlbum)

        if (!sameIsrc && !sameProvider) {
            if (!artistOverlap) return null
            if (!sameClean && !bilingualMatch && !romajiMatch && !crossScript) return null
            if (durationDiff != null) {
                val maxAllowed = if (crossScript) 3_000L
                else maxOf(SUGGESTION_TEXT_DURATION_MIN_MS, (minOf(requireNotNull(d1), requireNotNull(d2)) * SUGGESTION_TEXT_DURATION_RATIO).toLong())
                if (durationDiff > maxAllowed) return null
            }
        } else if (durationDiff != null && durationDiff > SUGGESTION_STRICT_DURATION_MS) {
            return null
        }

        val reasons = buildList {
            if (sameIsrc) add(LocalSuggestionReason.SAME_ISRC)
            if (sameProvider) add(LocalSuggestionReason.SAME_PROVIDER_TRACK)
            if (sameClean) add(LocalSuggestionReason.SAME_CLEAN_TITLE)
            if (bilingualMatch) add(LocalSuggestionReason.BILINGUAL_TITLE)
            if (romajiMatch) add(LocalSuggestionReason.ROMAJI_EQUIVALENT)
            if (crossScript) add(LocalSuggestionReason.CROSS_SCRIPT_SAME_ARTIST)
            if (remasterDiff) add(LocalSuggestionReason.REMASTER_VARIANT)
            if (durationDiff != null && durationDiff <= 5_000L) add(LocalSuggestionReason.SIMILAR_DURATION)
        }
        val (confidence, score) = when {
            sameIsrc -> LocalSuggestionConfidence.HIGH to (100 - if (remasterDiff) 10 else 0)
            sameProvider -> LocalSuggestionConfidence.HIGH to (92 - if (remasterDiff) 10 else 0)
            sameClean && remasterDiff -> LocalSuggestionConfidence.REVIEW to 68
            sameClean -> LocalSuggestionConfidence.MEDIUM to (82 + if ((durationDiff ?: Long.MAX_VALUE) <= 3_000L) 8 else 0)
            bilingualMatch -> LocalSuggestionConfidence.MEDIUM to (78 + if ((durationDiff ?: Long.MAX_VALUE) <= 3_000L) 6 else 0)
            romajiMatch -> LocalSuggestionConfidence.MEDIUM to 76
            else -> LocalSuggestionConfidence.REVIEW to 58
        }
        val (left, right) = orderDisplayPair(first, second)
        return LocalMergeSuggestion(LocalMergeKind.SONG, left, right, confidence, score, reasons)
    }

    private fun findArtistSuggestions(
        artists: List<LocalSuggestionEntity>,
        songs: List<LocalSuggestionEntity>,
        excludedPairs: Set<Pair<String, String>>,
        limit: Int,
    ): List<LocalMergeSuggestion> {
        if (artists.size < 2) return emptyList()
        val byCanon = artists.associateBy { it.canonicalKeyHex }
        val isrcCo = mutableSetOf<Pair<String, String>>()
        val trackCo = mutableSetOf<Pair<String, String>>()

        fun recordCoOccurrence(bucket: List<LocalSuggestionEntity>, target: MutableSet<Pair<String, String>>) {
            if (bucket.size < 2 || bucket.size > 40) return
            for (i in 0 until bucket.lastIndex) {
                val aKeys = bucket[i].resolvedArtistKeys
                if (aKeys.size != 1) continue
                for (j in i + 1 until bucket.size) {
                    val bKeys = bucket[j].resolvedArtistKeys
                    if (bKeys.size != 1) continue
                    val ka = aKeys.first()
                    val kb = bKeys.first()
                    if (ka != kb && ka in byCanon && kb in byCanon) {
                        val d1 = bucket[i].medianDurationMs?.takeIf { it > 0L }
                        val d2 = bucket[j].medianDurationMs?.takeIf { it > 0L }
                        if (d1 == null || d2 == null || abs(d1 - d2) <= 5_000L) {
                            target += orderedHexPair(ka, kb)
                        }
                    }
                }
            }
        }

        val songsByIsrc = mutableMapOf<String, MutableList<LocalSuggestionEntity>>()
        val songsByTitle = mutableMapOf<String, MutableList<LocalSuggestionEntity>>()
        for (song in songs) {
            song.isrcs.forEach { songsByIsrc.getOrPut(it) { mutableListOf() }.add(song) }
            val clean = MatchNormalizer.normalizeCompact(MatchNormalizer.cleanTitle(song.displayName))
            if (clean.length >= 3) songsByTitle.getOrPut(clean) { mutableListOf() }.add(song)
        }
        songsByIsrc.values.forEach { recordCoOccurrence(it, isrcCo) }
        songsByTitle.values.forEach { recordCoOccurrence(it, trackCo) }

        val candidatePairs = LinkedHashSet<Pair<String, String>>()
        candidatePairs += isrcCo
        candidatePairs += trackCo

        val byCompact = mutableMapOf<String, MutableList<String>>()
        val byToken = mutableMapOf<String, MutableList<String>>()
        val kanaArtists = mutableListOf<LocalSuggestionEntity>()
        val latinArtists = mutableListOf<LocalSuggestionEntity>()
        for (artist in artists) {
            val compact = MatchNormalizer.normalizeCompact(artist.displayName).replace(" ", "")
            if (compact.length >= 2) byCompact.getOrPut(compact) { mutableListOf() }.add(artist.canonicalKeyHex)
            val tokenKeys = linkedSetOf<String>()
            MatchNormalizer.normalizeArtistTokens(artist.displayName).forEach { token ->
                fun addKey(raw: String) {
                    val stripped = raw.filter { it.isLetterOrDigit() }
                    val pureLatin = stripped.all { it in 'a'..'z' || it in '0'..'9' }
                    if ((!pureLatin && stripped.length >= 2) || (pureLatin && stripped.length >= 3)) {
                        tokenKeys += stripped
                    }
                }
                addKey(token)
                token.split(MULTI_SPACE_REGEX).forEach(::addKey)
                val nonLatin = token.filter { it.code > 0x7F && it.isLetter() }
                if (nonLatin.length >= 2) tokenKeys += nonLatin
                val latinOnly = token.filter { it in 'a'..'z' || it in '0'..'9' }
                if (latinOnly.length >= 3) tokenKeys += latinOnly
            }
            tokenKeys.forEach { key ->
                byToken.getOrPut(key) { mutableListOf() }.add(artist.canonicalKeyHex)
            }
            if (artist.displayName.any { it in '\u3040'..'\u30FF' }) kanaArtists += artist
            else if (artist.displayName.any { it in 'A'..'Z' || it in 'a'..'z' }) latinArtists += artist
        }
        fun linkKeys(keys: List<String>) {
            if (keys.size < 2 || keys.size > 40) return
            for (i in 0 until keys.lastIndex) {
                for (j in i + 1 until keys.size) {
                    if (keys[i] != keys[j]) candidatePairs += orderedHexPair(keys[i], keys[j])
                }
            }
        }
        byCompact.values.forEach(::linkKeys)
        byToken.values.forEach(::linkKeys)
        if (kanaArtists.size * latinArtists.size <= 25_000) {
            for (k in kanaArtists) {
                for (l in latinArtists) {
                    if (k.canonicalKeyHex != l.canonicalKeyHex && JapaneseRomajiMatcher.areEquivalent(k.displayName, l.displayName)) {
                        candidatePairs += orderedHexPair(k.canonicalKeyHex, l.canonicalKeyHex)
                    }
                }
            }
        }

        return candidatePairs.mapNotNull { (ka, kb) ->
            val a = byCanon[ka] ?: return@mapNotNull null
            val b = byCanon[kb] ?: return@mapNotNull null
            if (isEntityPairExcluded(a, b, excludedPairs)) return@mapNotNull null
            val keyPair = orderedHexPair(ka, kb)
            val fromIsrc = keyPair in isrcCo
            val fromTrack = keyPair in trackCo
            val romaji = JapaneseRomajiMatcher.areEquivalent(a.displayName, b.displayName)
            val compactEq = MatchNormalizer.normalizeCompact(a.displayName).replace(" ", "") ==
                MatchNormalizer.normalizeCompact(b.displayName).replace(" ", "")
            val bilingual = !compactEq && !romaji &&
                MatchNormalizer.computeArtistOverlap(a.displayName, b.displayName).hasOverlap
            if (!fromIsrc && !fromTrack && !romaji && !compactEq && !bilingual) return@mapNotNull null

            val reasons = buildList {
                if (fromIsrc) add(LocalSuggestionReason.ISRC_CO_OCCURRENCE)
                if (romaji) add(LocalSuggestionReason.ROMAJI_EQUIVALENT)
                if (compactEq) add(LocalSuggestionReason.SAME_CLEAN_TITLE)
                if (bilingual) add(LocalSuggestionReason.BILINGUAL_ALIAS)
                if (fromTrack && !fromIsrc) add(LocalSuggestionReason.SAME_TRACK_CO_OCCURRENCE)
            }
            val (confidence, score) = when {
                fromIsrc -> LocalSuggestionConfidence.HIGH to 98
                compactEq -> LocalSuggestionConfidence.HIGH to 90
                romaji -> LocalSuggestionConfidence.HIGH to 88
                bilingual -> LocalSuggestionConfidence.MEDIUM to 78
                else -> LocalSuggestionConfidence.REVIEW to 64
            }
            val (left, right) = orderDisplayPair(a, b)
            LocalMergeSuggestion(LocalMergeKind.ARTIST, left, right, confidence, score, reasons)
        }.sortedWith(SUGGESTION_ORDER).take(limit)
    }

    private fun findAlbumSuggestions(
        albums: List<LocalSuggestionEntity>,
        excludedPairs: Set<Pair<String, String>>,
        limit: Int,
    ): List<LocalMergeSuggestion> {
        val valid = albums.filterNot { isGenericAlbum(it.displayName) }
        if (valid.size < 2) return emptyList()
        val byKey = mutableMapOf<Pair<String, String>, MutableList<Int>>()
        valid.forEachIndexed { index, album ->
            val stripped = MatchNormalizer.normalizeCompact(stripAlbumEdition(album.displayName))
            val bilingual = MatchNormalizer.extractBilingualPrimaryTitle(album.displayName)
                ?.let(MatchNormalizer::normalizeCompact)
            val artistKeys = album.resolvedArtistKeys.ifEmpty { setOf(safeNormalizeText(album.displayArtist.orEmpty())) }
            for (artistKey in artistKeys) {
                if (artistKey.isBlank()) continue
                if (stripped.length >= 2) byKey.getOrPut(artistKey to stripped) { mutableListOf() }.add(index)
                if (!bilingual.isNullOrBlank() && bilingual.length >= 2 && bilingual != stripped) {
                    byKey.getOrPut(artistKey to bilingual) { mutableListOf() }.add(index)
                }
            }
        }
        val pairs = LinkedHashSet<Pair<Int, Int>>()
        byKey.values.forEach { list ->
            if (list.size in 2..MAX_DURATION_BUCKET_SIZE) {
                for (i in 0 until list.lastIndex) {
                    for (j in i + 1 until list.size) {
                        val a = list[i]
                        val b = list[j]
                        pairs += if (a < b) a to b else b to a
                    }
                }
            }
        }
        return pairs.mapNotNull { (i, j) ->
            val a = valid[i]
            val b = valid[j]
            if (a.canonicalKeyHex == b.canonicalKeyHex) return@mapNotNull null
            if (isEntityPairExcluded(a, b, excludedPairs)) return@mapNotNull null
            val edA = detectAlbumEdition(a.displayName)
            val edB = detectAlbumEdition(b.displayName)
            if (edA.base != edB.base) return@mapNotNull null
            if ((LocalExtraVersionTag.DEMO in edA.extra) != (LocalExtraVersionTag.DEMO in edB.extra)) return@mapNotNull null

            val strippedA = MatchNormalizer.normalizeCompact(stripAlbumEdition(a.displayName))
            val strippedB = MatchNormalizer.normalizeCompact(stripAlbumEdition(b.displayName))
            val editionDiff = edA.extra != edB.extra
            val sameClean = strippedA.isNotEmpty() && strippedA == strippedB
            val reasons = buildList {
                if (sameClean) add(LocalSuggestionReason.SAME_CLEAN_TITLE)
                else add(LocalSuggestionReason.BILINGUAL_TITLE)
                if (editionDiff) add(LocalSuggestionReason.ALBUM_EDITION_VARIANT)
            }
            val (confidence, score) = if (editionDiff) {
                LocalSuggestionConfidence.REVIEW to 68
            } else {
                LocalSuggestionConfidence.MEDIUM to if (sameClean) 82 else 76
            }
            val (left, right) = orderDisplayPair(a, b)
            LocalMergeSuggestion(LocalMergeKind.ALBUM, left, right, confidence, score, reasons)
        }.sortedWith(SUGGESTION_ORDER).take(limit)
    }

    private fun isEntityPairExcluded(
        a: LocalSuggestionEntity,
        b: LocalSuggestionEntity,
        excludedPairs: Set<Pair<String, String>>,
    ): Boolean {
        if (excludedPairs.isEmpty()) return false
        for (ka in a.rawSourceKeys) {
            for (kb in b.rawSourceKeys) {
                if (orderedHexPair(ka, kb) in excludedPairs) return true
            }
        }
        return false
    }

    private fun orderDisplayPair(
        a: LocalSuggestionEntity,
        b: LocalSuggestionEntity,
    ): Pair<LocalSuggestionEntity, LocalSuggestionEntity> =
        if (a.playCount > b.playCount || (a.playCount == b.playCount && a.canonicalKeyHex <= b.canonicalKeyHex)) a to b else b to a

    private val SUGGESTION_ORDER = compareByDescending<LocalMergeSuggestion> { it.confidence.priority }
        .thenByDescending { it.score }
        .thenByDescending { it.left.playCount + it.right.playCount }
        .thenBy { it.left.canonicalKeyHex }
        .thenBy { it.right.canonicalKeyHex }
}

private val HEX_LOWER_DIGITS = charArrayOf(
    '0', '1', '2', '3', '4', '5', '6', '7',
    '8', '9', 'a', 'b', 'c', 'd', 'e', 'f',
)

internal fun ByteArray.toHexLower(): String {
    val chars = CharArray(size * 2)
    for (i in indices) {
        val v = this[i].toInt() and 0xFF
        chars[i * 2] = HEX_LOWER_DIGITS[v ushr 4]
        chars[i * 2 + 1] = HEX_LOWER_DIGITS[v and 0x0F]
    }
    return String(chars)
}

internal fun String.hexToBytes(): ByteArray {
    require(length % 2 == 0)
    return ByteArray(length / 2) { i ->
        val hi = Character.digit(this[i * 2], 16)
        val lo = Character.digit(this[i * 2 + 1], 16)
        require(hi >= 0 && lo >= 0)
        ((hi shl 4) or lo).toByte()
    }
}

internal fun compareUnsignedBytes(left: ByteArray, right: ByteArray): Int {
    val limit = minOf(left.size, right.size)
    for (i in 0 until limit) {
        val diff = (left[i].toInt() and 0xFF) - (right[i].toInt() and 0xFF)
        if (diff != 0) return diff
    }
    return left.size - right.size
}

internal fun orderedBytePair(a: ByteArray, b: ByteArray): Pair<ByteArray, ByteArray> =
    if (compareUnsignedBytes(a, b) <= 0) a to b else b to a

internal fun orderedHexPair(a: String, b: String): Pair<String, String> =
    if (a <= b) a to b else b to a
