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

package com.example.islandlyrics.feature.main

import android.content.SharedPreferences
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.feature.main.miuix.activeInterlude
import com.example.islandlyrics.feature.main.miuix.formatPlaybackWriters
import com.example.islandlyrics.feature.main.miuix.playbackInterludes
import com.example.islandlyrics.feature.main.miuix.playbackLines
import com.example.islandlyrics.feature.main.miuix.playbackWriters
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.ui.overlay.model.SecondaryTextResolver

/**
 * 首页歌词的第二行内容，采用标准小米超级岛通知样式（模板2）的次要文本处理方式：
 * 多选并按列表顺序决定优先级，渲染时仅显示第一个可用内容。
 */
object HomeLyricPreviewDisplay {
    internal fun productionCredits(parsed: LyricRepository.ParsedLyricsInfo?): String =
        parsed?.productionCredits.orEmpty().joinToString("\n")
            .ifBlank { formatPlaybackWriters(parsed.playbackWriters()).orEmpty() }

    // 旧版（多选叠加）选项名，仅用于迁移
    private const val LEGACY_LYRIC = "lyric"
    private const val LEGACY_TRANSLATION = "translation"
    private const val LEGACY_ROMANIZATION = "romanization"

    val defaultModes: List<SecondaryTextMode> = SecondaryTextMode.DEFAULT

    fun read(prefs: SharedPreferences): List<SecondaryTextMode> {
        if (prefs.getString(AppPreferences.Keys.HOME_LYRIC_PREVIEW_SECONDARY_MODES, null) != null) {
            return SecondaryTextMode.read(
                prefs,
                AppPreferences.Keys.HOME_LYRIC_PREVIEW_SECONDARY_MODES
            )
        }
        val legacy = prefs.getStringSet(
            AppPreferences.Keys.HOME_LYRIC_PREVIEW_DISPLAY_MODES,
            null
        ) ?: return defaultModes
        val modes = LinkedHashSet<SecondaryTextMode>()
        if (LEGACY_TRANSLATION in legacy) modes.add(SecondaryTextMode.TRANSLATION)
        if (LEGACY_ROMANIZATION in legacy) modes.add(SecondaryTextMode.ROMANIZATION)
        if (LEGACY_LYRIC in legacy && modes.isEmpty()) modes.add(SecondaryTextMode.NEXT_LYRIC)
        return modes.toList().ifEmpty { defaultModes }
    }

    fun write(prefs: SharedPreferences, modes: List<SecondaryTextMode>) {
        SecondaryTextMode.write(
            prefs,
            AppPreferences.Keys.HOME_LYRIC_PREVIEW_SECONDARY_MODES,
            modes
        )
    }

    fun toggledModes(
        currentModes: List<SecondaryTextMode>,
        mode: SecondaryTextMode,
        checked: Boolean
    ): List<SecondaryTextMode>? {
        val sanitized = currentModes.filter { it in SecondaryTextMode.entries }
        if (checked) {
            if (mode !in sanitized) return sanitized + mode
            return sanitized
        }
        if (sanitized.size <= 1) return null
        return sanitized - mode
    }

    /**
     * 第一行固定为当前句歌词，第二行按多选优先级取第一个可用内容。
     */
    fun previewText(
        modes: List<SecondaryTextMode>,
        currentLine: OnlineLyricFetcher.LyricLine?,
        lyricInfo: LyricRepository.LyricInfo?,
        nextLine: OnlineLyricFetcher.LyricLine? = null
    ): String? = preview(modes, currentLine, lyricInfo, nextLine)?.text

    internal data class Preview(
        val primary: String,
        val secondary: SecondaryTextResolver.Resolved?,
        val writersText: String? = null,
        val gapProgress: Float? = null,
    ) {
        val secondaryText: String? get() = secondary?.text ?: writersText
        val text: String
            get() = if (gapProgress != null) secondaryText.orEmpty()
            else secondaryText?.let { "$primary\n$it" } ?: primary
    }

    internal data class Frame(
        val current: LyricLine?,
        val next: LyricLine?,
        val gapProgress: Float? = null,
        val writersText: String? = null,
    )

    internal class Timeline(parsed: LyricRepository.ParsedLyricsInfo?) {
        private val lines = parsed.playbackLines()
        private val interludes = lines.playbackInterludes()
        private val writersText = formatPlaybackWriters(parsed.playbackWriters())

        fun frame(active: LyricLine?, position: Long?): Frame {
            if (lines.isEmpty()) return Frame(active, null)
            // 长间隔中服务会清空当前行。保留时间轴中的下一句，并沿用全屏歌词的间奏判断。
            val index = when {
                position != null -> {
                    val found = lines.binarySearchBy(position) { it.startTime }
                    if (found < 0) -found - 2 else found
                }
                active != null -> lines.indexOfFirst { it.startTime == active.startTime }
                else -> return Frame(null, null)
            }
            val next = lines.getOrNull(index + 1)
            if (position != null) {
                interludes.activeInterlude(index, position)?.let { gap ->
                    val progress = (position - gap.startTime).toFloat() / (gap.endTime - gap.startTime)
                    return Frame(null, next, gapProgress = progress)
                }
            }
            val current = lines.getOrNull(index) ?: return Frame(null, null)
            return Frame(
                current = active?.takeIf { it.startTime == current.startTime } ?: current,
                next = next,
                writersText = writersText.takeIf { next == null },
            )
        }
    }

    internal fun homePreview(
        modes: List<SecondaryTextMode>,
        frame: Frame,
        lyricInfo: LyricRepository.LyricInfo?,
    ): Preview? {
        if (frame.gapProgress != null) {
            val upcoming = frame.next?.takeIf { SecondaryTextMode.NEXT_LYRIC in modes }?.let {
                SecondaryTextResolver.Resolved(SecondaryTextMode.NEXT_LYRIC, it.text)
            }
            return Preview("● ● ●", upcoming, gapProgress = frame.gapProgress)
        }
        val result = preview(modes, frame.current, lyricInfo, frame.next) ?: return null
        return if (frame.writersText != null && result.secondary == null) result.copy(writersText = frame.writersText) else result
    }

    internal fun wordLine(
        currentLine: OnlineLyricFetcher.LyricLine?,
        parsedLyrics: LyricRepository.ParsedLyricsInfo?,
        lyricInfo: LyricRepository.LyricInfo?,
    ): OnlineLyricFetcher.LyricLine? =
        currentLine ?: parsedLyrics
            ?.takeIf { it.timelineCapability == LyricRepository.TimelineCapability.ACTIVE_LINE_ONLY }
            ?.lines?.firstOrNull()?.takeIf { it.text == lyricInfo?.lyric }

    internal fun preview(
        modes: List<SecondaryTextMode>,
        currentLine: OnlineLyricFetcher.LyricLine?,
        lyricInfo: LyricRepository.LyricInfo?,
        nextLine: OnlineLyricFetcher.LyricLine?
    ): Preview? {
        val primary = (currentLine?.text ?: lyricInfo?.lyric)
            ?.takeIf { !SecondaryTextResolver.isPlaceholder(it) }
            ?: return null
        val selectedModes = modes.ifEmpty { defaultModes }
        val secondary = SecondaryTextResolver.resolveWithMode(
            modes = selectedModes,
            translation = currentLine?.translation ?: lyricInfo?.translation,
            romanization = currentLine?.roma ?: lyricInfo?.roma,
            nextLyric = nextLine?.text
        )?.takeIf { it.mode in selectedModes }
        return Preview(primary, secondary)
    }
}
