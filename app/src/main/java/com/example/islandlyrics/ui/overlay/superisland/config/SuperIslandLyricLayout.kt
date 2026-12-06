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

package com.example.islandlyrics.ui.overlay.superisland.config

import com.example.islandlyrics.ui.overlay.display.LyricTextWindowCalculator
import com.example.islandlyrics.ui.overlay.superisland.calibration.RightTextWidthPolicy
import com.example.islandlyrics.ui.overlay.superisland.calibration.Glyphs

internal object SuperIslandLyricLayout {
    private const val FULL_LYRIC_LEFT_WITH_COVER_WEIGHT = 13
    private const val FULL_LYRIC_LEFT_NO_COVER_WEIGHT = 16
    private const val FULL_LYRIC_RIGHT_WEIGHT = 14
    private const val FULL_LYRIC_LEFT_NO_COVER_VISUAL_NUMERATOR = 5
    private const val FULL_LYRIC_LEFT_NO_COVER_VISUAL_DENOMINATOR = 6
    private const val FULL_LYRIC_LEFT_WITH_COVER_VISUAL_NUMERATOR = 6
    private const val FULL_LYRIC_LEFT_WITH_COVER_VISUAL_DENOMINATOR = 5
    private const val VISUAL_BALANCE_TOLERANCE_WEIGHT = 2
    private const val MAX_RIGHT_PADDING_SPACES = 4

    data class Split(val left: String, val right: String)

    fun splitFullLyric(
        text: String,
        showLeftCover: Boolean,
        leftMaxWeight: Int = if (showLeftCover) FULL_LYRIC_LEFT_WITH_COVER_WEIGHT else FULL_LYRIC_LEFT_NO_COVER_WEIGHT,
        rightMaxWeight: Int = FULL_LYRIC_RIGHT_WEIGHT,
        rightPolicy: RightTextWidthPolicy? = null
    ): Split {
        return splitBalancedByWeight(
            text = text,
            leftMaxWeight = leftMaxWeight,
            rightMaxWeight = rightMaxWeight,
            rightPolicy = rightPolicy,
            leftVisualNumerator = if (showLeftCover) {
                FULL_LYRIC_LEFT_WITH_COVER_VISUAL_NUMERATOR
            } else {
                FULL_LYRIC_LEFT_NO_COVER_VISUAL_NUMERATOR
            },
            leftVisualDenominator = if (showLeftCover) {
                FULL_LYRIC_LEFT_WITH_COVER_VISUAL_DENOMINATOR
            } else {
                FULL_LYRIC_LEFT_NO_COVER_VISUAL_DENOMINATOR
            }
        )
    }

    fun takeByWeight(text: String, maxWeight: Int): String {
        return LyricTextWindowCalculator.extractByWeight(text.trim(), 0, maxWeight)
    }

    fun calculateWeight(text: String): Int = LyricTextWindowCalculator.weight(text)

    private fun splitBalancedByWeight(
        text: String,
        leftMaxWeight: Int,
        rightMaxWeight: Int,
        rightPolicy: RightTextWidthPolicy?,
        leftVisualNumerator: Int,
        leftVisualDenominator: Int
    ): Split {
        val normalized = text.trim()
        if (normalized.isEmpty()) return Split("", "")

        val chars = normalized.toList()
        val boundaries = Glyphs.boundaries(normalized).toHashSet()
        val fullFit = findBestSplit(
            chars = chars,
            boundaries = boundaries,
            endIndices = chars.size..chars.size,
            leftMaxWeight = leftMaxWeight,
            rightMaxWeight = rightMaxWeight,
            rightPolicy = rightPolicy,
            leftVisualNumerator = leftVisualNumerator,
            leftVisualDenominator = leftVisualDenominator
        )
        val best = fullFit ?: findBestSplit(
            chars = chars,
            boundaries = boundaries,
            endIndices = 2..chars.size,
            leftMaxWeight = leftMaxWeight,
            rightMaxWeight = rightMaxWeight,
            rightPolicy = rightPolicy,
            leftVisualNumerator = leftVisualNumerator,
            leftVisualDenominator = leftVisualDenominator
        )

        if (best == null) {
            val totalWeight = calculateWeight(normalized)
            val leftTarget = minOf(
                leftMaxWeight,
                maxOf(
                    1,
                    (totalWeight * leftVisualDenominator + leftVisualNumerator + leftVisualDenominator - 1) /
                        (leftVisualNumerator + leftVisualDenominator)
                )
            )
            val end = boundaries.filter { calculateWeight(normalized.substring(0, it)) <= leftTarget }.maxOrNull() ?: 0
            val left = normalized.substring(0, end).let { if (rightPolicy == null) it.trim() else it }
            val remainder = normalized.substring(end)
            val right = rightPolicy?.prefix(remainder) ?: takeByWeight(remainder, rightMaxWeight)
            return balanceWithRightPadding(left, right, leftVisualNumerator, leftVisualDenominator, rightPolicy)
        }

        return balanceWithRightPadding(
            left = chars.subList(0, best.splitIndex).joinToString("").trim(),
            right = chars.subList(best.splitIndex, best.endIndex).joinToString("").let {
                if (rightPolicy == null) it.trim() else it
            },
            leftVisualNumerator = leftVisualNumerator,
            leftVisualDenominator = leftVisualDenominator,
            rightPolicy = rightPolicy
        )
    }

    private data class Candidate(val splitIndex: Int, val endIndex: Int, val score: Int)

    private fun findBestSplit(
        chars: List<Char>,
        boundaries: Set<Int>,
        endIndices: IntRange,
        leftMaxWeight: Int,
        rightMaxWeight: Int,
        rightPolicy: RightTextWidthPolicy?,
        leftVisualNumerator: Int,
        leftVisualDenominator: Int
    ): Candidate? {
        var best: Candidate? = null
        for (endIndex in endIndices) {
            if (endIndex !in boundaries) continue
            for (splitIndex in 0..endIndex) {
                if (splitIndex !in boundaries) continue
                // Keep original separating spaces on the right instead of
                // trimming them off the end of the left column.
                if (rightPolicy != null && splitIndex > 0 && chars[splitIndex - 1].isWhitespace()) continue
                val left = chars.subList(0, splitIndex).joinToString("").trim()
                val rawRight = chars.subList(splitIndex, endIndex).joinToString("")
                val right = if (rightPolicy != null) rawRight else rawRight.trim()
                val leftWeight = calculateWeight(left)
                val rightWeight = calculateWeight(right)

                if (leftWeight > leftMaxWeight) continue
                if (rightPolicy != null) {
                    if (!rightPolicy.fits(right)) continue
                } else if (rightWeight > rightMaxWeight) continue

                val leftVisualWeight = scaleVisualWeight(leftWeight, leftVisualNumerator, leftVisualDenominator)

                val paddingSpaces = rightPaddingSpaces(leftVisualWeight, rightWeight)
                val paddedRightVisualWeight = rightWeight + paddingSpaces
                val overBalance = (leftVisualWeight - paddedRightVisualWeight - VISUAL_BALANCE_TOLERANCE_WEIGHT).coerceAtLeast(0)
                val underBalance = (paddedRightVisualWeight - leftVisualWeight - VISUAL_BALANCE_TOLERANCE_WEIGHT).coerceAtLeast(0)
                val usedWeight = leftWeight + rightWeight
                val balancePenalty = kotlin.math.abs(leftVisualWeight - paddedRightVisualWeight) * 10 +
                    overBalance * 80 +
                    underBalance * 20
                val unusedPenalty = (leftMaxWeight + rightMaxWeight - usedWeight)
                val edgePenalty = if (left.isEmpty() || right.isEmpty()) 20 else 0
                val score = balancePenalty + unusedPenalty + edgePenalty

                if (best == null || score < best.score) {
                    best = Candidate(splitIndex, endIndex, score)
                }
            }
        }
        return best
    }

    private fun scaleVisualWeight(weight: Int, numerator: Int, denominator: Int): Int {
        return (weight * numerator + denominator / 2) / denominator
    }

    private fun balanceWithRightPadding(
        left: String,
        right: String,
        leftVisualNumerator: Int,
        leftVisualDenominator: Int,
        rightPolicy: RightTextWidthPolicy? = null
    ): Split {
        if (left.isEmpty() || right.isEmpty()) return Split(left, right)

        val leftVisualWeight = scaleVisualWeight(
            calculateWeight(left),
            leftVisualNumerator,
            leftVisualDenominator
        )
        val rightWeight = calculateWeight(right)
        val paddingSpaces = rightPaddingSpaces(leftVisualWeight, rightWeight)
        return Split(left, rightPolicy?.padded(right, paddingSpaces) ?: (right + " ".repeat(paddingSpaces)))
    }

    private fun rightPaddingSpaces(leftVisualWeight: Int, rightWeight: Int): Int {
        return (leftVisualWeight - rightWeight).coerceIn(0, MAX_RIGHT_PADDING_SPACES)
    }

}
