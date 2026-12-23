/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.ui.overlay.floating

import android.content.SharedPreferences
import com.example.islandlyrics.feature.customsettings.SecondLineDraft
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SharedTranslation
import com.example.islandlyrics.ui.overlay.model.LyricPresentation
import com.example.islandlyrics.ui.overlay.model.LyricPresentation.DisplayLine
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode.NEXT_LYRIC
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode.ROMANIZATION
import com.example.islandlyrics.ui.overlay.model.SecondaryTextMode.TRANSLATION
import com.example.islandlyrics.ui.overlay.model.UIState
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingLyricsDisplayConfigTest {
    private val current = DisplayLine("现在", romanization = "xiàn zài", translation = "Now")
    private val frame = LyricPresentation(currentLine = current, nextLine = DisplayLine("下一句"))

    private fun config(vararg modes: SecondaryTextMode) = FloatingLyricsDisplayConfig(
        secondaryTextModes = modes.toList(),
        showSecondLine = true,
        neighborAlignment = FloatingLyricsNeighborAlignment.SPLIT_START_END,
        wordHighlight = true
    )

    @Test
    fun previewUsesTheWindowWidthAndOnlyMiuixCapsItOnWideScreens() {
        assertEquals(880, FloatingLyricsChrome.overlayWidth(1_000, 3f, useMiuix = false))
        assertEquals(900, FloatingLyricsChrome.overlayWidth(1_000, 3f, useMiuix = true))
        assertEquals(1_760, FloatingLyricsChrome.overlayWidth(2_000, 2.5f, useMiuix = false))
        assertEquals(1_050, FloatingLyricsChrome.overlayWidth(2_000, 2.5f, useMiuix = true))
    }

    @Test
    fun previewReplaysLatestProgressOnOpenAndFollowsBackwardSeeks() {
        val initial = LyricPresentation.WordProgress("", 0, 2, 0f)
        val state = UIState(lyricPresentation = frame.copy(wordProgress = initial))
        val content = FloatingLyricsPreviewFrame(state, null, 100L)
        assertEquals(initial, content.words.value.progress)
        val sung = LyricPresentation.WordProgress("现在", 2, 2, 1f)
        content.updateProgress(sung, 900L)
        val preview = content.words
        assertEquals(sung, preview.value.progress)
        assertEquals(900L, preview.value.positionMs)

        val partial = LyricPresentation.WordProgress("现", 1, 2, 0.5f)
        content.updateProgress(partial, 450L)
        assertEquals(partial, preview.value.progress)
        assertEquals(450L, preview.value.positionMs)
        assertEquals(frame.nextLine, content.state.lyricPresentation.nextLine)
        content.updateProgress(null, null)
        assertNull(preview.value.progress)
        assertNull(preview.value.positionMs)
    }

    @Test
    fun unavailableChoicesDoNotFallBackToUncheckedContent() {
        for (missing in listOf(null, "", "  ", " ♪ ")) {
            assertNull(config(TRANSLATION).resolveSecondary(frame.copy(currentLine = current.copy(translation = missing))))
            assertNull(config(ROMANIZATION).resolveSecondary(frame.copy(currentLine = current.copy(romanization = missing))))
            assertNull(config(NEXT_LYRIC).resolveSecondary(frame.copy(nextLine = missing?.let { DisplayLine(it) })))
        }
        assertNull(config(TRANSLATION, ROMANIZATION).resolveSecondary(frame.copy(currentLine = DisplayLine("现在"))))
        assertNull(config(TRANSLATION).resolveSecondary(frame.copy(currentLine = null)))
    }

    @Test
    fun onlyAnActualNextLineAlternates() {
        val display = config(TRANSLATION, ROMANIZATION, NEXT_LYRIC)
        assertTrue(display.canAlignNextLine)
        val translation = display.resolveSecondary(frame)
        assertEquals("Now", translation?.text)
        assertFalse(display.alternates(translation))

        val romanization = display.resolveSecondary(frame.copy(currentLine = current.copy(translation = "♪")))
        assertEquals(ROMANIZATION, romanization?.mode)
        assertFalse(display.alternates(romanization))

        val next = display.resolveSecondary(frame.copy(currentLine = DisplayLine("现在")))
        assertEquals(NEXT_LYRIC, next?.mode)
        assertTrue(display.alternates(next))
        assertFalse(display.copy(neighborAlignment = FloatingLyricsNeighborAlignment.CENTER).alternates(next))
        assertFalse(display.alternates(null))
        assertFalse(config(TRANSLATION, ROMANIZATION).canAlignNextLine)
    }

    @Test
    fun disablingSecondLineRetainsSelectionAndSuppressesAllSecondaryOutput() {
        val display = config(NEXT_LYRIC, TRANSLATION)
        val disabled = display.copy(showSecondLine = false)
        assertFalse(disabled.canAlignNextLine)
        assertNull(disabled.resolveSecondary(frame))
        assertEquals(display, disabled.copy(showSecondLine = true))
        assertEquals(NEXT_LYRIC, display.resolveSecondary(frame.copy(currentLine = null))?.mode)
        assertEquals(TRANSLATION, display.resolveSecondary(frame.copy(nextLine = null))?.mode)
    }

    @Test
    fun turningOffAndBackOnKeepsLegacyOrderAndDoesNotChangeHighlighting() {
        val values = mutableMapOf<String, Any>(
            FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE to "translation",
            FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE to true,
            FloatingLyricsDisplayConfig.KEY_NEIGHBOR_ALIGNMENT to "split_start_end",
            FloatingLyricsDisplayConfig.KEY_WORD_HIGHLIGHT to false
        )
        val loader = javaClass.classLoader
        val editor = Proxy.newProxyInstance(loader, arrayOf(SharedPreferences.Editor::class.java)) { proxy, method, args ->
            when (method.name) {
                "putString", "putBoolean" -> { values[args!![0] as String] = args[1]; proxy }
                "apply" -> null
                else -> error(method.name)
            }
        }
        val prefs = Proxy.newProxyInstance(loader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
            when (method.name) {
                "getString", "getBoolean" -> values[args!![0]] ?: args[1]
                "getAll" -> values
                "contains" -> values.containsKey(args!![0])
                "edit" -> editor
                else -> error(method.name)
            }
        } as SharedPreferences

        val before = FloatingLyricsDisplayConfig.from(prefs)
        assertEquals(listOf(TRANSLATION, NEXT_LYRIC), before.secondaryTextModes)
        before.copy(showSecondLine = false, wordHighlight = true).saveSecondLine(prefs)
        val disabled = FloatingLyricsDisplayConfig.from(prefs)
        assertEquals(before.copy(showSecondLine = false), disabled)
        disabled.copy(showSecondLine = true).saveSecondLine(prefs)
        assertEquals(before, FloatingLyricsDisplayConfig.from(prefs))
    }

    @Test
    fun sharedTranslationTimingFollowsTheSameSelectedLineAsRendering() {
        val group = SharedTranslation("Now", listOf(0L, 1_000L), 2_000L)
        val last = frame.copy(currentLine = current.copy(sharedTranslation = group), nextLine = null)
        assertNull(last.sharedTranslationFor(config(NEXT_LYRIC)))
        assertNull(last.sharedTranslationFor(config(TRANSLATION).copy(showSecondLine = false)))
        assertNull(last.sharedTranslationFor(config(TRANSLATION).copy(wordHighlight = false)))
        assertNull(last.sharedTranslationFor(config(ROMANIZATION, TRANSLATION)))
        assertEquals(group, last.sharedTranslationFor(config(NEXT_LYRIC, TRANSLATION)))
    }

    @Test
    fun dragAndCheckUseOneOrderAndNeverClearTheLastSelection() {
        val original = config(TRANSLATION, NEXT_LYRIC)
        val draft = SecondLineDraft(original)
        assertEquals(listOf(TRANSLATION, NEXT_LYRIC, ROMANIZATION), draft.order)
        val moved = draft.move(2, 0)
        assertEquals(original, moved.config)
        val checked = requireNotNull(moved.toggle(ROMANIZATION, true)).move(2, 1)
        assertEquals(listOf(ROMANIZATION, NEXT_LYRIC, TRANSLATION), checked.config.secondaryTextModes)
        assertEquals(ROMANIZATION, checked.config.resolveSecondary(frame)?.mode)
        val noNext = requireNotNull(checked.toggle(NEXT_LYRIC, false))
        assertFalse(noNext.config.canAlignNextLine)
        val one = requireNotNull(noNext.toggle(TRANSLATION, false))
        assertNull(one.toggle(ROMANIZATION, false))
        assertEquals(listOf(ROMANIZATION, NEXT_LYRIC), one.toggle(NEXT_LYRIC, true)?.config?.secondaryTextModes)
        assertEquals(original, draft.config)
    }
}
