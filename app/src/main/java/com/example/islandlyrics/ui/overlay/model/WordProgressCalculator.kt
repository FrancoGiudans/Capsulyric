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
 *  *
 *  *
 */

package com.example.islandlyrics.ui.overlay.model

import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import com.example.islandlyrics.lyrics.timing.TimedSidecarText

/**
 * 逐字进度的共享计算器：
 * 全局显示循环与悬浮窗高频动画队列复用同一实现，保证两种刷新路径的进度一致。
 */
internal object WordProgressCalculator {
    const val UNSUNG_ALPHA = 0.42f

    fun syllableFraction(syllable: OnlineLyricFetcher.SyllableInfo, position: Long): Float = when {
        position >= syllable.endTime -> 1f
        position <= syllable.startTime -> 0f
        else -> {
            val duration = syllable.endTime - syllable.startTime
            if (duration > 0) {
                ((position - syllable.startTime).toFloat() / duration).coerceIn(0f, 1f)
            } else {
                1f
            }
        }
    }

    fun highlightAlpha(progress: Float): Float {
        val fraction = progress.coerceIn(0f, 1f)
        val eased = fraction * fraction * (3f - 2f * fraction)
        return UNSUNG_ALPHA + eased * (1f - UNSUNG_ALPHA)
    }

    fun compute(
        text: String,
        startTime: Long,
        endTime: Long,
        syllables: List<OnlineLyricFetcher.SyllableInfo>?,
        position: Long
    ): LyricPresentation.WordProgress? {
        val syllableList = syllables?.takeIf { it.isNotEmpty() } ?: return null
        val sungSyllables = syllableList.filter { it.startTime <= position }
        val lineDuration = endTime - startTime
        val lineProgress = if (lineDuration > 0) {
            ((position - startTime).toFloat() / lineDuration.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val syllableProgresses = buildList {
            var charOffset = 0
            syllableList.forEach { syllable ->
                val charStart = charOffset
                charOffset += syllable.text.length
                val charEnd = charOffset
                val progress = syllableFraction(syllable, position)
                add(
                    LyricPresentation.WordProgress.SyllableProgress(
                        text = syllable.text,
                        charStart = charStart,
                        charEnd = charEnd,
                        progress = progress
                    )
                )
            }
        }

        return LyricPresentation.WordProgress(
            sungText = sungSyllables.joinToString("") { it.text },
            sungSyllableCount = sungSyllables.size,
            totalSyllableCount = syllableList.size,
            lineProgress = lineProgress,
            syllables = syllableProgresses
        )
    }

    fun compute(timing: TimedSidecarText, position: Long): LyricPresentation.WordProgress {
        val syllables = timing.ranges.map { range ->
            LyricPresentation.WordProgress.SyllableProgress(
                text = timing.text.substring(range.startOffset, range.endOffset),
                charStart = range.startOffset,
                charEnd = range.endOffset,
                progress = range.fractionAt(position),
            )
        }
        val begun = timing.ranges.indexOfLast { position >= it.startMs } + 1
        val lineProgress = (syllables.sumOf { it.progress.toDouble() } / syllables.size).toFloat()
        return LyricPresentation.WordProgress(
            sungText = timing.text.substring(0, timing.ranges.getOrNull(begun - 1)?.endOffset ?: 0),
            sungSyllableCount = begun,
            totalSyllableCount = syllables.size,
            lineProgress = lineProgress,
            syllables = syllables,
        )
    }
}

internal fun LineSidecarTimings.forSecondary(mode: SecondaryTextMode, text: String): TimedSidecarText? =
    when (mode) {
        SecondaryTextMode.TRANSLATION -> translation
        SecondaryTextMode.ROMANIZATION -> romanization
        SecondaryTextMode.NEXT_LYRIC -> null
    }?.takeIf { it.text == text }

/** Keep the timing chosen when a line becomes visible, including the decision to use its fallback. */
internal class VisibleSidecarTiming<Key : Any, Timing : Any> {
    private var key: Key? = null
    var timing: Timing? = null
        private set

    fun select(key: Key?, resolve: (Key) -> Timing?): Timing? {
        if (this.key != key) {
            this.key = key
            timing = key?.let(resolve)
        }
        return timing
    }

    fun reset() {
        key = null
        timing = null
    }
}
