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

package com.example.islandlyrics.ui.overlay.display
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.ui.overlay.model.LyricPresentation

internal data class ParsedLyricDisplayState(
    val scrollingMode: ScrollingMode = ScrollingMode.NONE,
    val lines: List<OnlineLyricFetcher.LyricLine>? = null,
    val timelineCapability: LyricRepository.TimelineCapability = LyricRepository.TimelineCapability.NONE
) {
    val useSyllableScrolling: Boolean
        get() = scrollingMode == ScrollingMode.SYLLABLE

    val useLrcScrolling: Boolean
        get() = scrollingMode == ScrollingMode.LRC

    fun currentLine(position: Long): OnlineLyricFetcher.LyricLine? {
        val currentLines = lines ?: return null
        return if (timelineCapability == LyricRepository.TimelineCapability.ACTIVE_LINE_ONLY) {
            currentLines.firstOrNull()
        } else {
            currentLineIndex(position).takeIf { it >= 0 }?.let(currentLines::get)
        }
    }

    fun sharedTranslationInGap(position: Long): OnlineLyricFetcher.SharedTranslation? =
        lines?.firstNotNullOfOrNull { it.sharedTranslation?.takeIf { shared ->
            position >= shared.startTime && position < shared.endTime
        } }

    fun currentLineIndex(position: Long): Int {
        val currentLines = lines ?: return -1
        return if (timelineCapability == LyricRepository.TimelineCapability.ACTIVE_LINE_ONLY) {
            if (currentLines.isNotEmpty()) 0 else -1
        } else {
            currentLines.indexOfFirst { line ->
                position >= line.startTime && position < line.endTime
            }
        }
    }

    fun previousLine(index: Int): OnlineLyricFetcher.LyricLine? {
        val currentLines = lines ?: return null
        if (index < 0) return null
        if (timelineCapability != LyricRepository.TimelineCapability.MULTI_LINE) return null
        return currentLines.getOrNull(index - 1)
    }

    fun nextLine(index: Int, offset: Int = 1): OnlineLyricFetcher.LyricLine? {
        val currentLines = lines ?: return null
        if (index < 0 || offset < 1) return null
        if (timelineCapability != LyricRepository.TimelineCapability.MULTI_LINE) return null
        return currentLines.getOrNull(index + offset)
    }

    fun lineIndexBefore(position: Long): Int {
        val currentLines = lines ?: return -1
        if (timelineCapability != LyricRepository.TimelineCapability.MULTI_LINE) return -1
        return currentLines.indexOfLast { line -> position >= line.endTime }
    }

    fun lineIndexAfter(position: Long): Int {
        val currentLines = lines ?: return -1
        if (timelineCapability != LyricRepository.TimelineCapability.MULTI_LINE) return -1
        return currentLines.indexOfFirst { line -> position < line.startTime }
    }

    enum class ScrollingMode {
        NONE,
        SYLLABLE,
        LRC
    }

    companion object {
        fun from(parsedInfo: LyricRepository.ParsedLyricsInfo?): ParsedLyricDisplayState {
            val timelineCapability = parsedInfo?.timelineCapability ?: LyricRepository.TimelineCapability.NONE
            return when {
                parsedInfo != null && parsedInfo.hasSyllable -> ParsedLyricDisplayState(
                    scrollingMode = ScrollingMode.SYLLABLE,
                    lines = parsedInfo.lines,
                    timelineCapability = timelineCapability
                )
                parsedInfo != null && parsedInfo.lines.isNotEmpty() -> ParsedLyricDisplayState(
                    scrollingMode = ScrollingMode.LRC,
                    lines = parsedInfo.lines,
                    timelineCapability = timelineCapability
                )
                else -> ParsedLyricDisplayState(timelineCapability = timelineCapability)
            }
        }
    }
}

internal fun OnlineLyricFetcher.LyricLine.toDisplayLine() = LyricPresentation.DisplayLine(
    text = text,
    romanization = roma?.takeIf(String::isNotBlank),
    translation = translation?.takeIf(String::isNotBlank),
    startTime = startTime,
    endTime = endTime,
    syllables = syllables,
    sharedTranslation = sharedTranslation,
)
