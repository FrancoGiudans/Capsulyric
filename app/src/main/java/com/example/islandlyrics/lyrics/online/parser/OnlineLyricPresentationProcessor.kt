/*
 *
 *  * Copyright (c) 2026 FrancoGiudans
 *  *
 *  * This file is part of Capsulyric.
 *  *
 *  * Capsulyric is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * Capsulyric is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 *
 *
 */

package com.example.islandlyrics.lyrics.online.parser

import android.content.Context
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule

internal data class ProcessedOnlineLyrics(
    val lines: List<OnlineLyricFetcher.LyricLine>,
    val writers: List<String>,
    val removedInfoLineCount: Int,
    val instrumental: Boolean = false,
    val productionCredits: List<String> = emptyList()
)

/**
 * Single presentation-layer pipeline applied to online lyric results right before
 * publishing to [LyricRepository]. Never mutates the cached raw [OnlineLyricFetcher.LyricResult].
 *
 * Order:
 * 1. Merge translation/romanization sidecars (dropping sidecar noise when filtering is enabled).
 * 2. Filter head/tail credit lines and copyright notices, while extracting songwriter credits.
 * 3. Detect duet vocalists (TTML `ttm:agent` or text prefixes), assign left/right alignment,
 *    and strip speaker prefixes along with matching syllable offsets.
 */
internal object OnlineLyricPresentationProcessor {

    fun prepare(
        context: Context,
        result: OnlineLyricFetcher.LyricResult,
        rule: ParserRule,
        mediaInfo: LyricRepository.MediaInfo?
    ): ProcessedOnlineLyrics {
        val prefs = AppPreferences.of(context)
        val filterInfoLines = AppPreferences.isOnlineLyricInfoFilterEnabled(prefs)
        val duetAlignmentEnabled = AppPreferences.isFullscreenPlaybackDuetAlignmentEnabled(prefs)
        val trackContext = TrackFilterContext(
            title = mediaInfo?.title.orEmpty(),
            artist = mediaInfo?.artist.orEmpty(),
            rawTitle = mediaInfo?.rawTitle.orEmpty(),
            rawArtist = mediaInfo?.rawArtist.orEmpty(),
            matchedTitle = result.matchedTitle,
            matchedArtist = result.matchedArtist
        )
        return prepare(
            result = result,
            rule = rule,
            trackContext = trackContext,
            filterInfoLines = filterInfoLines,
            duetAlignmentEnabled = duetAlignmentEnabled,
            detectInstrumental = AppPreferences.isInstrumentalDetectionEnabled(prefs)
        )
    }

    fun prepare(
        result: OnlineLyricFetcher.LyricResult,
        rule: ParserRule,
        trackContext: TrackFilterContext = TrackFilterContext(
            matchedTitle = result.matchedTitle,
            matchedArtist = result.matchedArtist
        ),
        filterInfoLines: Boolean = true,
        duetAlignmentEnabled: Boolean = true,
        detectInstrumental: Boolean = false
    ): ProcessedOnlineLyrics {
        val merged = OnlineLyricSidecarMerger.withSidecars(
            result = result,
            rule = rule,
            filterInfoLines = filterInfoLines
        )
        val filtered = OnlineLyricInfoFilter.process(
            lines = merged,
            rawLyrics = result.lyrics,
            context = trackContext,
            filterInfoLines = filterInfoLines || detectInstrumental
        )
        // Inspect the body even when the user wants credits displayed.
        val removed = if (filterInfoLines) filtered.removedCount else 0
        if (detectInstrumental && hasOnlyInstrumentalNotices(filtered.lines)) {
            return ProcessedOnlineLyrics(
                lines = emptyList(),
                writers = filtered.writers,
                removedInfoLineCount = removed,
                instrumental = true,
                productionCredits = OnlineLyricInfoFilter.productionCredits(merged, trackContext)
            )
        }
        val aligned = OnlineLyricDuetAligner.process(
            lines = if (filterInfoLines) filtered.lines else merged,
            rawLyrics = result.lyrics,
            context = trackContext,
            enabled = duetAlignmentEnabled,
            stripPrefixes = true
        )
        return ProcessedOnlineLyrics(
            lines = validateSharedTranslations(aligned),
            writers = filtered.writers,
            removedInfoLineCount = removed
        )
    }

    // The selector's fuzzy score penalty also matches "No lyrics" and substrings.
    // Suppressing playback needs positive evidence and no other sung lines.
    private val notice = Regex(
        "(?:(?:此歌曲|本歌曲|本曲|该歌曲|此曲|这首歌)(?:为|是))?" +
            "(?:没有填词的|未填词的|无歌词的)?纯音乐(?:请您?欣赏)?|" +
            "instrumental(?:version|track|only)?|インストゥルメンタル"
    )

    private val decoration = Regex("""[\p{P}\p{Z}\p{Cf}\s♪♫]+""")

    private fun hasOnlyInstrumentalNotices(lines: List<OnlineLyricFetcher.LyricLine>): Boolean {
        var found = false
        for (line in lines) {
            val text = decoration.replace(line.text, "")
            if (text.isEmpty()) continue
            if (!notice.matches(LyricChineseNormalizer.toSimplified(text).lowercase())) return false
            found = true
        }
        return found
    }

    private fun validateSharedTranslations(lines: List<OnlineLyricFetcher.LyricLine>): List<OnlineLyricFetcher.LyricLine> {
        val groups = lines.filter { it.sharedTranslation != null }.groupBy { checkNotNull(it.sharedTranslation) }
        if (groups.isEmpty()) return lines
        val checked = groups.mapValues { (group, members) ->
            val text = members.first().translation
            if (!text.isNullOrBlank() && members.map { it.startTime } == group.memberStarts &&
                members.all { it.translation == text }
            ) group.copy(text = text) else null
        }
        return lines.map { line ->
            val group = line.sharedTranslation ?: return@map line
            val replacement = checked[group]
            line.copy(translation = replacement?.text, sharedTranslation = replacement)
        }
    }
}
