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

package com.example.islandlyrics.ui.overlay.floating

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import com.example.islandlyrics.ui.overlay.config.LyricTextDisplayMode
import com.example.islandlyrics.ui.overlay.model.LyricPresentation
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.ui.overlay.model.SecondaryTextResolver
import com.example.islandlyrics.ui.overlay.model.WordProgressCalculator
import com.example.islandlyrics.ui.overlay.model.forSecondary

internal enum class FloatingLyricsTextMode(val value: String, @param:StringRes val label: Int) {
    NONE("none", R.string.settings_floating_mode_none),
    ORIGINAL(LyricTextDisplayMode.LYRIC, R.string.settings_floating_mode_single),
    TRANSLATION(LyricTextDisplayMode.TRANSLATION, R.string.settings_floating_mode_translation),
    ROMANIZATION(LyricTextDisplayMode.ROMANIZATION, R.string.settings_floating_mode_romanization),
    NEXT_LYRIC(SecondaryTextMode.NEXT_LYRIC.preferenceValue, R.string.settings_floating_mode_next);

    val isSidecar get() = this == TRANSLATION || this == ROMANIZATION

    companion object {
        val primaryOptions = listOf(ORIGINAL, TRANSLATION, ROMANIZATION)

        fun parsePrimary(value: String?) = primaryOptions.firstOrNull { it.value == value }

        fun parseSecondary(value: String?) = value?.split(',')?.firstNotNullOfOrNull { token ->
            entries.firstOrNull { it.value == token.trim() }
        }
    }
}

/** The actual source after fallback determines which word timings apply. */
internal data class FloatingLyricsLine(val mode: FloatingLyricsTextMode, val text: String) {
    fun progressAt(
        original: LyricPresentation.WordProgress?,
        timings: LineSidecarTimings?,
        positionMs: Long?
    ): LyricPresentation.WordProgress? {
        if (mode == FloatingLyricsTextMode.ORIGINAL) return original
        if (positionMs == null || timings == null) return null
        val type = when (mode) {
            FloatingLyricsTextMode.TRANSLATION -> SecondaryTextMode.TRANSLATION
            FloatingLyricsTextMode.ROMANIZATION -> SecondaryTextMode.ROMANIZATION
            else -> return null
        }
        return timings.forSecondary(type, text)?.let { WordProgressCalculator.compute(it, positionMs) }
    }
}

internal data class FloatingLyricsDisplayConfig(
    val primary: FloatingLyricsTextMode = FloatingLyricsTextMode.ORIGINAL,
    val secondary: FloatingLyricsTextMode = FloatingLyricsTextMode.NONE,
    val neighborAlignment: FloatingLyricsNeighborAlignment = FloatingLyricsNeighborAlignment.CENTER,
    val wordHighlight: Boolean = true
) {
    val secondaryOptions = FloatingLyricsTextMode.entries.filterNot { it == primary }
    val secondaryLabels = secondaryOptions.map { mode ->
        when {
            mode != FloatingLyricsTextMode.NEXT_LYRIC -> mode.label
            primary == FloatingLyricsTextMode.TRANSLATION -> R.string.settings_floating_mode_next_translation
            primary == FloatingLyricsTextMode.ROMANIZATION -> R.string.settings_floating_mode_next_romanization
            else -> mode.label
        }
    }
    val canAlignNextLine get() = secondary == FloatingLyricsTextMode.NEXT_LYRIC
    val needsSidecarTiming get() = wordHighlight && (primary.isSidecar || secondary.isSidecar)

    fun withPrimary(mode: FloatingLyricsTextMode): FloatingLyricsDisplayConfig {
        require(mode in FloatingLyricsTextMode.primaryOptions)
        return copy(primary = mode, secondary = if (secondary == mode) FloatingLyricsTextMode.NONE else secondary)
    }

    fun withSecondary(mode: FloatingLyricsTextMode): FloatingLyricsDisplayConfig =
        copy(secondary = if (mode == primary) FloatingLyricsTextMode.NONE else mode)

    private fun content(line: LyricPresentation.DisplayLine?, mode: FloatingLyricsTextMode): FloatingLyricsLine? {
        val text = when (mode) {
            FloatingLyricsTextMode.ORIGINAL -> line?.text
            FloatingLyricsTextMode.TRANSLATION -> line?.translation
            FloatingLyricsTextMode.ROMANIZATION -> line?.romanization
            else -> null
        }
        return if (text == null || SecondaryTextResolver.isPlaceholder(text)) null else FloatingLyricsLine(mode, text)
    }

    fun resolvePrimary(line: LyricPresentation.DisplayLine?): FloatingLyricsLine? =
        content(line, primary) ?: content(line, FloatingLyricsTextMode.ORIGINAL)

    fun resolveSecondary(
        presentation: LyricPresentation,
        main: FloatingLyricsLine? = resolvePrimary(presentation.currentLine)
    ): FloatingLyricsLine? {
        return when (secondary) {
            FloatingLyricsTextMode.NONE -> null
            // Repeated lines at different times are intentional, even after a language fallback.
            FloatingLyricsTextMode.NEXT_LYRIC -> resolvePrimary(presentation.nextLine)?.let {
                FloatingLyricsLine(secondary, it.text)
            }
            else -> content(presentation.currentLine, secondary)?.takeUnless {
                main != null && sameText(it.text, main.text)
            }
        }
    }

    // Keep the last timed line in its slot. Live sources without a timeline stay centered.
    fun alternates(presentation: LyricPresentation): Boolean =
        canAlignNextLine && neighborAlignment == FloatingLyricsNeighborAlignment.SPLIT_START_END &&
            (presentation.nextLine != null || presentation.currentLineIndex >= 0 || presentation.previousLine != null)

    fun saveLines(prefs: SharedPreferences) {
        prefs.edit {
            putString(KEY_PRIMARY_TEXT_MODE, primary.value)
            putBoolean(KEY_SHOW_NEIGHBOR_LINE, secondary != FloatingLyricsTextMode.NONE)
            putString(KEY_SECONDARY_TEXT_MODES, secondary.value)
            putString(KEY_NEIGHBOR_ALIGNMENT, neighborAlignment.value)
        }
    }

    companion object {
        private val spacing = Regex("""[\s\p{Z}]+""")

        private fun sameText(left: String, right: String): Boolean {
            val a = left.trim()
            val b = right.trim()
            return a == b || (a.firstOrNull() == b.firstOrNull() && a.lastOrNull() == b.lastOrNull() &&
                a.replace(spacing, " ") == b.replace(spacing, " "))
        }

        const val KEY_DISPLAY_MODE = AppPreferences.Keys.FLOATING_DISPLAY_MODE
        const val KEY_PRIMARY_TEXT_MODE = AppPreferences.Keys.FLOATING_PRIMARY_TEXT_MODE
        const val KEY_SECONDARY_TEXT_MODES = AppPreferences.Keys.FLOATING_SECONDARY_TEXT_MODES
        const val KEY_SHOW_NEIGHBOR_LINE = "floating_show_neighbor_line"
        const val KEY_NEIGHBOR_ALIGNMENT = AppPreferences.Keys.FLOATING_NEIGHBOR_ALIGNMENT
        const val KEY_WORD_HIGHLIGHT = AppPreferences.Keys.FLOATING_WORD_HIGHLIGHT

        fun from(prefs: SharedPreferences): FloatingLyricsDisplayConfig {
            // Old imports may have persisted values of the wrong type. Read a consistent snapshot.
            val values = prefs.all
            val (primary, secondary) = readLines(values)
            return FloatingLyricsDisplayConfig(
                primary = primary,
                secondary = if (secondary == primary) FloatingLyricsTextMode.NONE else secondary,
                neighborAlignment = FloatingLyricsNeighborAlignment.from(values[KEY_NEIGHBOR_ALIGNMENT] as? String),
                wordHighlight = values[KEY_WORD_HIGHLIGHT] as? Boolean ?: true
            )
        }

        private fun readLines(values: Map<String, *>): Pair<FloatingLyricsTextMode, FloatingLyricsTextMode> {
            val stored = values[KEY_PRIMARY_TEXT_MODE] as? String
            val saved = values[KEY_SECONDARY_TEXT_MODES] as? String
            val enabled = values[KEY_SHOW_NEIGHBOR_LINE] as? Boolean
            if (stored == null && saved == null && KEY_DISPLAY_MODE in values) {
                parseLegacyLines(values[KEY_DISPLAY_MODE], enabled)?.let { return it }
            }
            val primary = FloatingLyricsTextMode.parsePrimary(stored) ?: FloatingLyricsTextMode.ORIGINAL
            // Both the priority list and the current format use this switch for the entire second line.
            if (enabled == false) return primary to FloatingLyricsTextMode.NONE
            val secondary = FloatingLyricsTextMode.parseSecondary(saved)
                ?: if (enabled == true) FloatingLyricsTextMode.NEXT_LYRIC else FloatingLyricsTextMode.NONE
            return primary to secondary
        }

        fun parseLegacyLines(
            value: Any?,
            showNext: Boolean? = null
        ): Pair<FloatingLyricsTextMode, FloatingLyricsTextMode>? {
            // The first format used "translation" for original + translation. The later multi-select
            // format wrote "translation," or a singleton set for translation alone (likewise for romanization).
            val tokens = when (value) {
                is Set<*> -> value.filterIsInstance<String>().map { it.trim() }
                "" -> listOf(LyricTextDisplayMode.LYRIC)
                is String -> when (val mode = value.trim()) {
                    LyricTextDisplayMode.TRANSLATION, LyricTextDisplayMode.ROMANIZATION ->
                        listOf(LyricTextDisplayMode.LYRIC, mode)
                    else -> mode.split(',', '+').map { it.trim() }
                }
                else -> emptyList()
            }
            val sources = FloatingLyricsTextMode.primaryOptions.filter {
                it.value in tokens || (it == FloatingLyricsTextMode.ORIGINAL && "single_line" in tokens)
            }
            val neighbor = "neighbor_line" in tokens
            if (sources.isEmpty() && !neighbor) return null
            // In this format the switch controlled only the neighboring lyric, independently of languages.
            val primary = sources.firstOrNull() ?: FloatingLyricsTextMode.ORIGINAL
            val secondary = sources.getOrNull(1) ?: if (showNext ?: neighbor) {
                FloatingLyricsTextMode.NEXT_LYRIC
            } else FloatingLyricsTextMode.NONE
            return primary to secondary
        }
    }
}

internal enum class FloatingLyricsNeighborAlignment(val value: String, @param:StringRes val label: Int) {
    CENTER("center", R.string.settings_floating_alignment_center),
    SPLIT_START_END("split_start_end", R.string.settings_floating_alignment_split);

    companion object {
        fun from(value: String?): FloatingLyricsNeighborAlignment {
            return entries.firstOrNull { it.value == value } ?: CENTER
        }
    }
}
