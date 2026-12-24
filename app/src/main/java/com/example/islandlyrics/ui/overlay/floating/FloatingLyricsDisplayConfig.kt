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
        val second = when (secondary) {
            FloatingLyricsTextMode.NONE -> null
            // Resolve the next line independently. It may have a translation even if the current line doesn't.
            FloatingLyricsTextMode.NEXT_LYRIC -> resolvePrimary(presentation.nextLine)?.let {
                FloatingLyricsLine(secondary, it.text)
            }
            else -> content(presentation.currentLine, secondary)
        }
        // Compare what will actually be shown, without changing the text offsets used for highlighting.
        return second?.takeUnless { main != null && sameText(it.text, main.text) }
    }

    fun alternates(second: FloatingLyricsLine?): Boolean =
        canAlignNextLine && neighborAlignment == FloatingLyricsNeighborAlignment.SPLIT_START_END &&
            second?.mode == FloatingLyricsTextMode.NEXT_LYRIC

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
            val stored = prefs.getString(KEY_PRIMARY_TEXT_MODE, null)
            val primary = FloatingLyricsTextMode.primaryOptions.firstOrNull { it.value == stored }
                ?: FloatingLyricsTextMode.ORIGINAL
            val secondary = readSecondary(prefs)
            return FloatingLyricsDisplayConfig(
                primary = primary,
                secondary = if (secondary == primary) FloatingLyricsTextMode.NONE else secondary,
                neighborAlignment = FloatingLyricsNeighborAlignment.from(prefs.getString(KEY_NEIGHBOR_ALIGNMENT, null)),
                wordHighlight = prefs.getBoolean(KEY_WORD_HIGHLIGHT, true)
            )
        }

        private fun readSecondary(prefs: SharedPreferences): FloatingLyricsTextMode {
            // The old switch takes precedence over the saved list, even when the list is nonempty.
            val explicit = prefs.contains(KEY_SHOW_NEIGHBOR_LINE)
            if (explicit && !prefs.getBoolean(KEY_SHOW_NEIGHBOR_LINE, false)) {
                return FloatingLyricsTextMode.NONE
            }
            val saved = prefs.getString(KEY_SECONDARY_TEXT_MODES, null)
            val legacy = if (!explicit || saved == null) prefs.all[KEY_DISPLAY_MODE] else null
            val tokens = when (legacy) {
                is Set<*> -> legacy.filterIsInstance<String>().map { it.trim() }
                is String -> legacy.split(',', '+').map { it.trim() }
                else -> emptyList()
            }
            if (!explicit && "neighbor_line" !in tokens) {
                return FloatingLyricsTextMode.NONE
            }
            // Keep the first valid choice from the previous priority list. Older display modes
            // described the extra line only and must never change the user's primary text.
            if (saved != null) {
                return saved.split(',').firstNotNullOfOrNull { token ->
                    FloatingLyricsTextMode.entries.firstOrNull { it.value == token.trim() }
                } ?: FloatingLyricsTextMode.NEXT_LYRIC
            }
            return when {
                FloatingLyricsTextMode.TRANSLATION.value in tokens -> FloatingLyricsTextMode.TRANSLATION
                FloatingLyricsTextMode.ROMANIZATION.value in tokens -> FloatingLyricsTextMode.ROMANIZATION
                else -> FloatingLyricsTextMode.NEXT_LYRIC
            }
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
