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
import com.example.islandlyrics.lyrics.timing.TimedSidecarText
import com.example.islandlyrics.ui.overlay.superisland.calibration.Glyphs

internal object LyricTextWindowCalculator {
    private const val DEFAULT_SHIFT_WEIGHT = 2
    private const val WESTERN_SCROLL_START_MIN_WEIGHT = 4
    private const val WESTERN_STATIC_RESERVE_MS = 750L
    private const val DEFAULT_STATIC_RESERVE_MS = 1_000L
    private const val BASE_FOCUS_DELAY_MS = 500L
    private const val MIN_SCROLL_DELAY_MS = 200L
    private const val MAX_SCROLL_DELAY_MS = 5_000L
    private const val DEFAULT_AVG_SHIFT_WEIGHT = 5

    fun charWeight(c: Char): Int {
        if (c.isWhitespace()) return 0
        return when (Character.UnicodeBlock.of(c)) {
            Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS,
            Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A,
            Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B,
            Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS,
            Character.UnicodeBlock.HIRAGANA,
            Character.UnicodeBlock.KATAKANA,
            Character.UnicodeBlock.HANGUL_SYLLABLES -> 2
            null -> 1
            else -> 1
        }
    }

    fun weight(text: String): Int = text.sumOf { charWeight(it) }

    fun isMostlyWestern(text: String): Boolean {
        val nonWhitespaceChars = text.count { !it.isWhitespace() }
        if (nonWhitespaceChars == 0) return false
        return text.count { !it.isWhitespace() && charWeight(it) == 2 } <= nonWhitespaceChars / 2
    }

    fun scrollStartThreshold(text: String, maxDisplayWeight: Int): Int {
        return if (isMostlyWestern(text)) {
            (maxDisplayWeight / 2).coerceAtLeast(WESTERN_SCROLL_START_MIN_WEIGHT)
        } else {
            maxDisplayWeight
        }
    }

    fun extractByWeight(text: String, startWeight: Int, maxWeight: Int): String {
        val boundaries = Glyphs.boundaries(text)
        var prefixWeight = 0
        var start = 0
        for (index in 0 until boundaries.lastIndex) {
            if (prefixWeight >= startWeight) {
                start = index
                break
            }
            prefixWeight += weight(text.substring(boundaries[index], boundaries[index + 1]))
        }
        while (start < boundaries.lastIndex) {
            val glyph = text.substring(boundaries[start], boundaries[start + 1])
            if (glyph.isNotBlank() && weight(glyph) <= maxWeight) break
            start++
        }
        var end = start
        var visibleWeight = 0
        while (end < boundaries.lastIndex) {
            val nextWeight = weight(text.substring(boundaries[end], boundaries[end + 1]))
            if (visibleWeight + nextWeight > maxWeight) break
            visibleWeight += nextWeight
            end++
        }
        return text.substring(boundaries[start], boundaries[end]).trim()
    }

    fun lrcWindow(
        fullText: String,
        startTime: Long,
        endTime: Long,
        position: Long,
        maxDisplayWeight: Int
    ): String {
        val fullWeight = weight(fullText)
        if (fullWeight <= maxDisplayWeight) return fullText

        val lineDuration = endTime - startTime
        val lineProgress = if (lineDuration > 0) {
            ((position - startTime).toFloat() / lineDuration.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val currentProgressWeight = (lineProgress * fullWeight).toInt()
        val threshold = scrollStartThreshold(fullText, maxDisplayWeight)
        val targetOffset = if (currentProgressWeight < threshold) 0 else currentProgressWeight - threshold
        // Keep the window at the configured width when scrolling to the tail.
        val maxAllowedScroll = maxOf(0, fullWeight - maxDisplayWeight)
        return extractByWeight(fullText, minOf(targetOffset, maxAllowedScroll), maxDisplayWeight)
    }

    fun syllableWindow(
        fullText: String,
        sungText: String,
        maxDisplayWeight: Int
    ): String {
        val fullWeight = weight(fullText)
        if (fullWeight <= maxDisplayWeight) return fullText

        val sungWeight = weight(sungText)
        val scrollStartThreshold = scrollStartThreshold(fullText, maxDisplayWeight)
        val maxOffset = maxOf(0, fullWeight - maxDisplayWeight)
        val targetOffset = maxOf(0, sungWeight - scrollStartThreshold)
        val finalOffset = minOf(targetOffset, maxOffset)
        return extractByWeight(fullText, finalOffset, maxDisplayWeight)
    }

    /**
     * Returns a width-limited lyric window centered on the syllable active at [position].
     * Returns null when the syllable text cannot be aligned with [fullText].
     */
    fun visualCenterSyllableWindow(
        fullText: String,
        syllables: List<OnlineLyricFetcher.SyllableInfo>?,
        position: Long,
        maxDisplayWeight: Int,
        leftColumnWeight: Int? = null
    ): String? = windowAtFocus(fullText, maxDisplayWeight, leftColumnWeight, centered = true) {
        originalFocus(fullText, syllables, position)
    }

    fun sidecarWindow(
        timing: TimedSidecarText,
        position: Long,
        maxDisplayWeight: Int,
        leftColumnWeight: Int?,
        centered: Boolean,
    ): String? {
        val text = timing.text
        val range = timing.currentRange(position)
        val wholeRangeFits = range == null || fitsWindow(
            text, range.startOffset, range.endOffset, timing.graphemes, maxDisplayWeight, leftColumnWeight,
        )
        val focus = when {
            range == null -> IntRange.EMPTY
            wholeRangeFits -> range.startOffset until range.endOffset
            else -> timing.graphemeAt(range, position)
        }
        val pinTail = range === timing.ranges.last() && (wholeRangeFits || position >= timing.endMs)
        return windowAtFocus(text, maxDisplayWeight, leftColumnWeight, centered, timing.graphemes, pinTail) { focus }
    }

    private fun fitsWindow(
        text: String,
        startOffset: Int,
        endOffset: Int,
        graphemes: IntArray,
        maxDisplayWeight: Int,
        leftColumnWeight: Int?,
    ): Boolean {
        if (maxDisplayWeight <= 0) return false
        if (leftColumnWeight == null) return weight(text.substring(startOffset, endOffset)) <= maxDisplayWeight
        return windowEnd(text, graphemes, startOffset, maxDisplayWeight, leftColumnWeight) >= endOffset
    }

    private fun originalFocus(
        fullText: String,
        syllables: List<OnlineLyricFetcher.SyllableInfo>?,
        position: Long,
    ): IntRange? {
        val nonWhitespaceOffsets = fullText.indices.filterNot { fullText[it].isWhitespace() }
        val normalizedText = buildString(nonWhitespaceOffsets.size) {
            nonWhitespaceOffsets.forEach { append(fullText[it]) }
        }
        val alignedSyllables = syllables
            ?.asSequence()
            ?.filter { it.text.any { char -> !char.isWhitespace() } }
            ?.toList()
            ?.takeIf { it.isNotEmpty() }
            ?: return null

        var normalizedOffset = 0
        var focusedRange = IntRange.EMPTY
        alignedSyllables.forEach { syllable ->
            val normalizedSyllable = syllable.text.filterNot { it.isWhitespace() }
            if (normalizedSyllable.isEmpty() ||
                normalizedOffset + normalizedSyllable.length > normalizedText.length ||
                !normalizedText.regionMatches(normalizedOffset, normalizedSyllable, 0, normalizedSyllable.length)
            ) {
                return null
            }

            val range = nonWhitespaceOffsets[normalizedOffset]..nonWhitespaceOffsets[
                normalizedOffset + normalizedSyllable.length - 1
            ]
            if (position >= syllable.startTime) focusedRange = range
            normalizedOffset += normalizedSyllable.length
        }
        if (normalizedOffset != normalizedText.length) return null
        return focusedRange
    }

    private inline fun windowAtFocus(
        fullText: String,
        maxDisplayWeight: Int,
        leftColumnWeight: Int?,
        centered: Boolean,
        graphemes: IntArray? = null,
        pinTail: Boolean = false,
        findFocus: () -> IntRange?,
    ): String? {
        if (maxDisplayWeight <= 0) return null
        val totalWeight = weight(fullText)
        if (leftColumnWeight == null && totalWeight <= maxDisplayWeight) return fullText

        val boundaries = graphemes ?: Glyphs.boundaries(fullText).toIntArray()
        val rightColumnWeight = maxDisplayWeight - (leftColumnWeight ?: 0)
        var maxStartWeight = maxOf(0, totalWeight - maxDisplayWeight)
        if (leftColumnWeight != null) {
            // Fit the suffix into the right column, then the left. A summed
            // budget alone can hide the last glyph at half-character limits.
            var tailStartIndex = fullText.length
            var columnWeight = 0
            var columnLimit = rightColumnWeight
            var isLeftColumn = false
            for (index in boundaries.lastIndex - 1 downTo 0) {
                val previousBoundary = boundaries[index]
                val segmentWeight = weight(fullText.substring(previousBoundary, tailStartIndex))
                if (columnWeight + segmentWeight > columnLimit && !isLeftColumn) {
                    isLeftColumn = true
                    columnLimit = leftColumnWeight
                    columnWeight = 0
                }
                if (columnWeight + segmentWeight > columnLimit) break
                columnWeight += segmentWeight
                tailStartIndex = previousBoundary
            }
            if (tailStartIndex == 0) return fullText
            maxStartWeight = weight(fullText.substring(0, tailStartIndex))
        }

        val range = findFocus() ?: return null
        val targetStartWeight = when {
            pinTail -> maxStartWeight.toDouble()
            range.isEmpty() -> 0.0
            centered -> weight(fullText.substring(0, range.first)) +
                weight(fullText.substring(range.first, range.last + 1)) / 2.0 - maxDisplayWeight / 2.0
            else -> weight(fullText.substring(0, range.last + 1)).toDouble() -
                scrollStartThreshold(fullText, maxDisplayWeight).coerceAtMost(maxDisplayWeight)
        }.coerceIn(0.0, maxStartWeight.toDouble())

        var bestStartIndex = 0
        var bestStartWeight = 0
        var bestDistance = kotlin.math.abs(targetStartWeight)
        var prefixWeight = 0
        for (index in 0 until boundaries.lastIndex) {
            val segmentStart = boundaries[index]
            if (!centered && prefixWeight >= targetStartWeight) {
                bestStartIndex = segmentStart
                break
            }
            // The first boundary at or past maxStartWeight is the earliest
            // suffix that fits. Pin to it at the tail, even when rounding
            // backwards would preserve more context but hide the last glyph.
            val isTailBoundary = prefixWeight >= maxStartWeight
            val pinToTail = isTailBoundary && targetStartWeight == maxStartWeight.toDouble()
            val distance = kotlin.math.abs(prefixWeight - targetStartWeight)
            if (pinToTail || distance < bestDistance ||
                (distance == bestDistance && prefixWeight < bestStartWeight)
            ) {
                bestStartIndex = segmentStart
                bestStartWeight = prefixWeight
                bestDistance = distance
            }
            if (isTailBoundary) break
            prefixWeight += weight(fullText.substring(segmentStart, boundaries[index + 1]))
        }

        if (leftColumnWeight != null && !range.isEmpty()) {
            val focusedStart = boundaries.last { it <= range.first }
            val focusedEnd = boundaries.first { it > range.first }
            val focusedWeight = weight(fullText.substring(focusedStart, focusedEnd))
            // A grapheme wider than the right column must fit in the left.
            // Drop preceding graphemes only when they would push it out.
            if (focusedWeight > rightColumnWeight && focusedWeight <= leftColumnWeight) {
                while (bestStartIndex < focusedStart &&
                    weight(fullText.substring(bestStartIndex, focusedEnd)) > leftColumnWeight
                ) {
                    bestStartIndex = boundaries[boundaries.binarySearch(bestStartIndex) + 1]
                }
            }
        }

        val keepFocus = graphemes != null && !range.isEmpty() && fitsWindow(
            fullText, range.first, range.last + 1, boundaries, maxDisplayWeight, leftColumnWeight,
        )
        if (keepFocus) bestStartIndex = minOf(bestStartIndex, range.first)
        var endIndex = windowEnd(fullText, boundaries, bestStartIndex, maxDisplayWeight, leftColumnWeight)
        while (keepFocus && bestStartIndex < range.first && endIndex <= range.last) {
            bestStartIndex = boundaries[boundaries.binarySearch(bestStartIndex) + 1]
            endIndex = windowEnd(fullText, boundaries, bestStartIndex, maxDisplayWeight, leftColumnWeight)
        }
        if (endIndex <= bestStartIndex) return null
        return fullText.substring(bestStartIndex, endIndex).trim().takeUnless(String::isEmpty)
    }

    private fun windowEnd(text: String, boundaries: IntArray, start: Int, maxWeight: Int, leftWeight: Int?): Int {
        var end = start
        var columnWeight = 0
        var columnLimit = leftWeight ?: maxWeight
        var isRightColumn = leftWeight == null
        for (index in boundaries.binarySearch(start) + 1..boundaries.lastIndex) {
            val nextBoundary = boundaries[index]
            val segmentWeight = weight(text.substring(end, nextBoundary))
            if (columnWeight + segmentWeight > columnLimit && !isRightColumn) {
                isRightColumn = true
                columnLimit = maxWeight - (leftWeight ?: 0)
                columnWeight = 0
            }
            if (columnWeight + segmentWeight > columnLimit) break
            columnWeight += segmentWeight
            end = nextBoundary
        }
        return end
    }

    fun smartShiftWeight(text: String, currentOffset: Int): Int {
        val segment = extractByWeight(text, currentOffset, 10)
        if (segment.isEmpty()) return DEFAULT_SHIFT_WEIGHT

        val nonWhitespaceChars = segment.count { !it.isWhitespace() }
        val cjkCount = segment.count { !it.isWhitespace() && charWeight(it) == 2 }
        val isCjk = nonWhitespaceChars > 0 && cjkCount > nonWhitespaceChars / 2

        return if (isCjk) {
            if (segment.isNotEmpty()) charWeight(segment[0]) else DEFAULT_SHIFT_WEIGHT
        } else {
            DEFAULT_SHIFT_WEIGHT
        }
    }

    fun adaptiveDelay(
        text: String,
        lyricDurations: List<Long>,
        defaultDelayMs: Long
    ): Long {
        if (lyricDurations.isEmpty()) return defaultDelayMs

        val avgDuration = lyricDurations.average().toLong()
        val avgLyricWeight = weight(text)
        val staticReserve = if (isMostlyWestern(text)) WESTERN_STATIC_RESERVE_MS else DEFAULT_STATIC_RESERVE_MS

        if (avgLyricWeight == 0 || avgDuration < staticReserve) return defaultDelayMs

        val estimatedSteps = maxOf(1, avgLyricWeight / DEFAULT_AVG_SHIFT_WEIGHT)
        val availableTime = avgDuration - staticReserve - (estimatedSteps * BASE_FOCUS_DELAY_MS)
        val timePerUnit = if (availableTime > 0 && avgLyricWeight > 0) {
            availableTime / avgLyricWeight
        } else {
            100L
        }

        val calculatedDelay = BASE_FOCUS_DELAY_MS + (timePerUnit * DEFAULT_AVG_SHIFT_WEIGHT)
        return calculatedDelay.coerceIn(MIN_SCROLL_DELAY_MS, MAX_SCROLL_DELAY_MS)
    }
}
