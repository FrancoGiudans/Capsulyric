/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.ui.overlay.floating

import android.content.SharedPreferences
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.SettingsBackupManager
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SharedTranslation
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.timing.LineSidecarTimings
import com.example.islandlyrics.lyrics.timing.TimedSidecarText
import com.example.islandlyrics.lyrics.timing.TimedTextRange
import com.example.islandlyrics.lyrics.timing.TimingSlice
import com.example.islandlyrics.ui.overlay.model.LyricPresentation
import com.example.islandlyrics.ui.overlay.model.LyricPresentation.DisplayLine
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextMode.*
import com.example.islandlyrics.ui.overlay.model.UIState
import java.lang.reflect.Proxy
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingLyricsDisplayConfigTest {
    private val current = DisplayLine("现在", romanization = "xiàn zài", translation = "Now")
    private val frame = LyricPresentation(currentLine = current, nextLine = DisplayLine("下一句"))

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
    fun simpleChoicesExcludeTheMainSourceAndClearConflicts() {
        assertEquals(listOf(ORIGINAL, TRANSLATION, ROMANIZATION), FloatingLyricsTextMode.primaryOptions)
        for (mode in FloatingLyricsTextMode.primaryOptions) {
            val display = FloatingLyricsDisplayConfig(primary = mode)
            assertEquals(FloatingLyricsTextMode.entries.filterNot { it == mode }, display.secondaryOptions)
            assertNull(display.resolveSecondary(frame))
        }
        val display = FloatingLyricsDisplayConfig(secondary = TRANSLATION)
        assertEquals(NONE, display.withPrimary(TRANSLATION).secondary)
        assertEquals(TRANSLATION, display.withPrimary(ROMANIZATION).secondary)
        assertEquals(NONE, display.withSecondary(ORIGINAL).secondary)
    }

    @Test
    fun nextLineChoiceFollowsTheMainLanguageWithoutChangingTheStoredMode() {
        val prefs = floatingPreferences(mutableMapOf())
        val next = FloatingLyricsDisplayConfig(secondary = NEXT_LYRIC)
        for ((source, label) in listOf(
            ORIGINAL to R.string.settings_floating_mode_next,
            TRANSLATION to R.string.settings_floating_mode_next_translation,
            ROMANIZATION to R.string.settings_floating_mode_next_romanization
        )) {
            next.withPrimary(source).saveLines(prefs)
            val restored = FloatingLyricsDisplayConfig.from(prefs)
            assertEquals(source, restored.primary)
            assertEquals(NEXT_LYRIC, restored.secondary)
            assertEquals(label, restored.secondaryLabels[restored.secondaryOptions.indexOf(NEXT_LYRIC)])
        }
    }

    @Test
    fun eachMainSourceCanStandAloneOrPairWithEitherOtherSource() {
        val text = mapOf(ORIGINAL to "现在", TRANSLATION to "Now", ROMANIZATION to "xiàn zài")
        for ((primary, expected) in text) {
            val display = FloatingLyricsDisplayConfig(primary = primary)
            assertEquals(expected, display.resolvePrimary(current)?.text)
            assertNull(display.resolveSecondary(frame))
            for ((secondary, other) in text) {
                assertEquals(other.takeUnless { primary == secondary },
                    display.copy(secondary = secondary).resolveSecondary(frame)?.text)
            }
        }
    }

    @Test
    fun missingMainFallsBackPerLineAndTheOriginalIsNeverRepeated() {
        for (source in listOf(TRANSLATION, ROMANIZATION)) {
            val display = FloatingLyricsDisplayConfig(primary = source, secondary = ORIGINAL)
            for (missing in listOf(null, "", "  ", " ♪ ")) {
                val line = if (source == TRANSLATION) current.copy(translation = missing) else current.copy(romanization = missing)
                assertEquals(FloatingLyricsLine(ORIGINAL, current.text), display.resolvePrimary(line))
                assertNull(display.resolveSecondary(frame.copy(currentLine = line)))
                assertNull(FloatingLyricsDisplayConfig(secondary = source).resolveSecondary(frame.copy(currentLine = line)))
            }
            assertEquals(source, display.resolvePrimary(current)?.mode)
            assertEquals(current.text, display.resolveSecondary(frame)?.text)
            assertNull(display.resolvePrimary(null))
        }
    }

    @Test
    fun hidesMatchingTextOnlyWithinTheSameLine() {
        val translated = FloatingLyricsDisplayConfig(primary = TRANSLATION, secondary = ROMANIZATION)
        assertNull(translated.resolveSecondary(frame.copy(currentLine = current.copy(romanization = " Now "))))
        assertNull(FloatingLyricsDisplayConfig(secondary = TRANSLATION).resolveSecondary(
            frame.copy(currentLine = current.copy(translation = " 现在 "))
        ))
        assertEquals("xiàn zài", translated.resolveSecondary(frame.copy(currentLine = current.copy(translation = null)))?.text)
    }

    @Test
    fun repeatedNextLinesRemainVisibleInEveryLanguageAndLayout() {
        val repeated = frame.copy(nextLine = current.copy(startTime = 1_000L))
        for (mode in FloatingLyricsTextMode.primaryOptions) {
            for (alignment in FloatingLyricsNeighborAlignment.entries) {
                val display = FloatingLyricsDisplayConfig(mode, NEXT_LYRIC, alignment)
                val expected = requireNotNull(display.resolvePrimary(current)).text
                assertEquals(FloatingLyricsLine(NEXT_LYRIC, expected), display.resolveSecondary(repeated))
            }
        }
    }

    @Test
    fun fallbackAndDeduplicationAreTemporaryAcrossLineChangesAndSeeks() {
        val timeline = requireNotNull(FloatingLyricsTimeline.from(LyricRepository.ParsedLyricsInfo(
            lines = listOf(
                LyricLine(0, 1_000, "早上好", translation = "Good morning", roma = "zǎo shang hǎo"),
                LyricLine(1_000, 2_000, "Good morning"),
                LyricLine(2_000, 3_000, "Some words", translation = " Some   words ", roma = "Some\twords"),
                LyricLine(3_000, 4_000, "晚安", translation = "Good night", roma = "wǎn ān")
            ),
            hasSyllable = false,
            timelineCapability = LyricRepository.TimelineCapability.MULTI_LINE
        )))
        for (source in listOf(TRANSLATION, ROMANIZATION)) {
            val display = FloatingLyricsDisplayConfig(source, ORIGINAL)
            val missing = timeline.presentationAt(1_200)
            assertEquals(FloatingLyricsLine(ORIGINAL, "Good morning"), display.resolvePrimary(missing.currentLine))
            assertNull(display.resolveSecondary(missing))
            assertNull(display.resolveSecondary(timeline.presentationAt(2_300)))
            assertEquals("晚安", display.resolveSecondary(timeline.presentationAt(3_200))?.text)
            assertEquals("早上好", display.resolveSecondary(timeline.presentationAt(500))?.text)
        }
        val next = FloatingLyricsDisplayConfig(TRANSLATION, NEXT_LYRIC, FloatingLyricsNeighborAlignment.SPLIT_START_END)
        // The next line falls back to its original, which matches the currently visible translation.
        assertEquals(FloatingLyricsLine(NEXT_LYRIC, "Good morning"), next.resolveSecondary(timeline.presentationAt(500)))
        val last = timeline.presentationAt(3_200)
        assertNull(next.resolveSecondary(last))
        assertTrue(next.alternates(last))
        assertTrue(next.alternates(timeline.presentationAt(1_200)))
        assertTrue(next.alternates(timeline.presentationAt(null)))
    }

    @Test
    fun nextLineUsesRequestedLanguageWithIndependentFallbackAndAlignment() {
        val next = DisplayLine("下一句", translation = "Next", romanization = "xià yī jù")
        for ((mode, text) in listOf(TRANSLATION to "Next", ROMANIZATION to "xià yī jù")) {
            val display = FloatingLyricsDisplayConfig(mode, NEXT_LYRIC, FloatingLyricsNeighborAlignment.SPLIT_START_END)
            assertTrue(display.canAlignNextLine)
            val result = display.resolveSecondary(frame.copy(currentLine = DisplayLine("现在"), nextLine = next))
            assertEquals(FloatingLyricsLine(NEXT_LYRIC, text), result)
            assertTrue(display.alternates(frame))
            assertFalse(display.copy(neighborAlignment = FloatingLyricsNeighborAlignment.CENTER).alternates(frame))
            assertEquals(text, display.resolveSecondary(frame.copy(currentLine = null, nextLine = next))?.text)
            assertEquals("下一句", display.resolveSecondary(frame)?.text)
            assertNull(display.resolveSecondary(frame.copy(nextLine = null)))
            assertNull(display.resolveSecondary(frame.copy(nextLine = DisplayLine("♪"))))
            assertTrue(display.alternates(frame.copy(nextLine = null, currentLineIndex = 1)))
            assertFalse(display.alternates(LyricPresentation(currentLine = current)))
            assertFalse(display.alternates(LyricPresentation()))
            val original = display.copy(secondary = ORIGINAL)
            assertFalse(original.canAlignNextLine)
            assertFalse(original.alternates(frame))
        }
    }

    @Test
    fun progressUsesTheDisplayedSourceOnBothLinesAndAfterFallback() {
        val original = LyricPresentation.WordProgress("现", 1, 2, 0.5f)
        fun timing(text: String) = TimedSidecarText(
            text, listOf(TimedTextRange(0, text.length, listOf(TimingSlice(0.0, 1_000.0)))),
            intArrayOf(0, text.length)
        )
        val timings = LineSidecarTimings(timing("Now"), timing("xiàn zài"))
        for (mode in listOf(TRANSLATION, ROMANIZATION)) {
            val display = FloatingLyricsDisplayConfig(mode, ORIGINAL)
            assertTrue(display.copy(secondary = NONE).needsSidecarTiming)
            val primary = requireNotNull(display.resolvePrimary(current))
            assertEquals(primary.text, primary.progressAt(original, timings, 250L)?.syllables?.single()?.text)
            assertEquals(0.25f, requireNotNull(primary.progressAt(original, timings, 250L)).lineProgress, 0f)
            assertNull(primary.progressAt(original, null, 250L))
            assertNull(primary.copy(text = "changed").progressAt(original, timings, 250L))
            assertEquals(original, display.resolveSecondary(frame)?.progressAt(original, timings, 250L))
            assertEquals(original, display.resolvePrimary(DisplayLine("现在"))?.progressAt(original, timings, 250L))
            assertNull(display.copy(secondary = NEXT_LYRIC).resolveSecondary(frame)?.progressAt(original, timings, 250L))
        }
    }

    @Test
    fun sharedTranslationTimingAppliesToEitherVisibleLine() {
        val group = SharedTranslation("Now", listOf(0L, 1_000L), 2_000L)
        val last = frame.copy(currentLine = current.copy(sharedTranslation = group), nextLine = null)
        assertEquals(group, last.sharedTranslationFor(FloatingLyricsDisplayConfig(primary = TRANSLATION)))
        assertEquals(group, last.sharedTranslationFor(FloatingLyricsDisplayConfig(ROMANIZATION, TRANSLATION)))
        assertNull(last.sharedTranslationFor(FloatingLyricsDisplayConfig(secondary = NEXT_LYRIC)))
        assertNull(last.sharedTranslationFor(FloatingLyricsDisplayConfig(primary = TRANSLATION, wordHighlight = false)))
        val duplicate = last.copy(currentLine = current.copy(text = "Now", sharedTranslation = group))
        assertNull(duplicate.sharedTranslationFor(FloatingLyricsDisplayConfig(secondary = TRANSLATION)))
    }

    @Test
    fun legacySelectionsKeepTheOriginalLanguageCombinationWithoutANeighborSwitch() {
        fun read(value: Any): FloatingLyricsDisplayConfig =
            FloatingLyricsDisplayConfig.from(floatingPreferences(mutableMapOf(FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE to value)))

        assertEquals(FloatingLyricsDisplayConfig(), read(""))
        assertEquals(FloatingLyricsDisplayConfig(), read("single_line"))
        assertEquals(FloatingLyricsDisplayConfig(ORIGINAL, NEXT_LYRIC), read("neighbor_line"))
        for (language in listOf(TRANSLATION, ROMANIZATION)) {
            val both = FloatingLyricsDisplayConfig(ORIGINAL, language)
            val only = FloatingLyricsDisplayConfig(primary = language)
            assertEquals(both, read(language.value))
            assertEquals(both, read("lyric,${language.value}"))
            assertEquals(both, read(setOf(language.value, "lyric")))
            assertEquals(only, read("${language.value},"))
            assertEquals(only, read(setOf(language.value)))
        }
        assertEquals(FloatingLyricsDisplayConfig(TRANSLATION, ROMANIZATION), read("translation+romanization"))
        assertEquals(FloatingLyricsDisplayConfig(ORIGINAL, TRANSLATION), read("lyric,translation,romanization"))
    }

    @Test
    fun legacyNeighborSwitchOnlyAffectsTheNextLyricUntilAPriorityListIsSaved() {
        val values = mutableMapOf<String, Any>(
            FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE to "lyric,translation",
            FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE to false
        )
        val prefs = floatingPreferences(values)
        assertEquals(FloatingLyricsDisplayConfig(ORIGINAL, TRANSLATION), FloatingLyricsDisplayConfig.from(prefs))
        values[FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE] = "translation,"
        assertEquals(FloatingLyricsDisplayConfig(TRANSLATION, NONE), FloatingLyricsDisplayConfig.from(prefs))
        values[FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE] = true
        assertEquals(FloatingLyricsDisplayConfig(TRANSLATION, NEXT_LYRIC), FloatingLyricsDisplayConfig.from(prefs))
        values[FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES] = "romanization,translation"
        assertEquals(FloatingLyricsDisplayConfig(ORIGINAL, ROMANIZATION), FloatingLyricsDisplayConfig.from(prefs))
        values[FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE] = false
        assertEquals(FloatingLyricsDisplayConfig(ORIGINAL, NONE), FloatingLyricsDisplayConfig.from(prefs))
        val selected = FloatingLyricsDisplayConfig(ROMANIZATION, ORIGINAL)
        selected.saveLines(prefs)
        assertEquals(selected, FloatingLyricsDisplayConfig.from(prefs))
    }

    @Test
    fun migratesFirstEnabledChoiceAndRetainsDisabledState() {
        val values = mutableMapOf<String, Any>()
        val prefs = floatingPreferences(values)
        assertEquals(FloatingLyricsDisplayConfig(), FloatingLyricsDisplayConfig.from(prefs))
        values[FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE] = "neighbor_line"
        assertEquals(NEXT_LYRIC, FloatingLyricsDisplayConfig.from(prefs).secondary)
        values[FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE] = setOf("lyric", "translation")
        values[FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE] = true
        assertEquals(TRANSLATION, FloatingLyricsDisplayConfig.from(prefs).secondary)
        values[FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES] = "unknown,romanization,translation,next_lyric"
        assertEquals(FloatingLyricsDisplayConfig(ORIGINAL, ROMANIZATION), FloatingLyricsDisplayConfig.from(prefs))
        values[FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE] = false
        assertEquals(NONE, FloatingLyricsDisplayConfig.from(prefs).secondary)
    }

    @Test
    fun wrongTypesFallBackIndividuallyAndDoNotHideValidLegacyLines() {
        val values = mutableMapOf<String, Any>(
            FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE to "false",
            FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE to 3,
            FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES to setOf("translation"),
            FloatingLyricsDisplayConfig.KEY_NEIGHBOR_ALIGNMENT to false,
            FloatingLyricsDisplayConfig.KEY_WORD_HIGHLIGHT to "false"
        )
        val prefs = floatingPreferences(values)
        assertEquals(FloatingLyricsDisplayConfig(), FloatingLyricsDisplayConfig.from(prefs))
        values[FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE] = setOf("translation")
        assertEquals(FloatingLyricsDisplayConfig(TRANSLATION), FloatingLyricsDisplayConfig.from(prefs))
        values[FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE] = ROMANIZATION.value
        values[FloatingLyricsDisplayConfig.KEY_WORD_HIGHLIGHT] = false
        assertEquals(FloatingLyricsDisplayConfig(ROMANIZATION, wordHighlight = false), FloatingLyricsDisplayConfig.from(prefs))
    }

    @Test
    fun malformedStylesDoNotBlockRendererInitializationOrLaterAdjustments() {
        val values = mutableMapOf<String, Any>(
            FloatingLyricsStyleStore.KEY_TEXT_SIZE to "12",
            AppPreferences.Keys.FLOATING_TEXT_WEIGHT to 500f,
            FloatingLyricsStyleStore.KEY_TEXT_COLOR to "blue",
            FloatingLyricsStyleStore.KEY_TEXT_STROKE to setOf("false"),
            FloatingLyricsStyleStore.KEY_SHOW_ALBUM_ART to false,
            FloatingLyricsStyleStore.KEY_TEXT_BACKGROUND to 1,
            FloatingLyricsStyleStore.KEY_FOLLOW_ALBUM_COLOR to 0
        )
        val store = FloatingLyricsStyleStore(floatingPreferences(values))
        val expected = FloatingLyricsStyle(15f, FloatingLyricsTextWeight.REGULAR, -1, true, false, true, false)
        assertEquals(expected, store.style)
        store.adjustTextSize(1f)
        store.adjustTextWeight(1)
        assertEquals(expected.copy(textSizeSp = 16f, textWeight = FloatingLyricsTextWeight.MEDIUM), store.reload())
    }

    @Test
    fun floatingBackupRequiresTheCorrectPayloadAsWellAsTheDeclaredType() {
        fun wrapped(type: String, value: Any) = JSONObject().put("type", type).put("value", value)
        val enabled = FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE
        val primary = FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE
        val secondary = FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES
        val legacy = FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE
        val set = wrapped("string_set", JSONArray().put("translation"))
        assertNull(SettingsBackupManager.validatedFloatingValue(enabled, "false"))
        assertNull(SettingsBackupManager.validatedFloatingValue(enabled, wrapped("boolean", "false")))
        assertNull(SettingsBackupManager.validatedFloatingValue(enabled, wrapped("string", false)))
        assertNull(SettingsBackupManager.validatedFloatingValue(primary, wrapped("string", 3)))
        assertNull(SettingsBackupManager.validatedFloatingValue(primary, JSONObject.NULL))
        assertNull(SettingsBackupManager.validatedFloatingValue(secondary, set))
        assertNull(SettingsBackupManager.validatedFloatingValue(legacy, wrapped("string_set", JSONArray().put(1))))
        assertNull(SettingsBackupManager.validatedFloatingValue(FloatingLyricsStyleStore.KEY_TEXT_COLOR, "123"))
        assertEquals(false, SettingsBackupManager.validatedFloatingValue(enabled, wrapped("boolean", false)))
        assertEquals("translation", SettingsBackupManager.validatedFloatingValue(legacy, "translation"))
        assertEquals(set, SettingsBackupManager.validatedFloatingValue(legacy, set))
        assertEquals(15f, SettingsBackupManager.validatedFloatingValue(FloatingLyricsStyleStore.KEY_TEXT_SIZE, wrapped("float", 15)))
    }

    @Test
    fun floatingBackupRejectsUnknownModesInFlatAndWrappedValues() {
        val invalid = listOf(
            FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE to "invalid_mode",
            FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE to " , + ",
            FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE to NONE.value,
            FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE to NEXT_LYRIC.value,
            FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES to "unknown,invalid",
            FloatingLyricsDisplayConfig.KEY_NEIGHBOR_ALIGNMENT to "left",
            FloatingLyricsVisibility.RECOVERY to "broken"
        )
        for ((key, value) in invalid) {
            assertNull(SettingsBackupManager.validatedFloatingValue(key, value))
            val wrapped = JSONObject().put("type", "string").put("value", value)
            assertNull(SettingsBackupManager.validatedFloatingValue(key, wrapped))
        }
        val legacy = FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE
        for (array in listOf(JSONArray(), JSONArray().put("invalid_mode"))) {
            assertNull(SettingsBackupManager.validatedFloatingValue(legacy, array))
            val wrapped = JSONObject().put("type", "string_set").put("value", array)
            assertNull(SettingsBackupManager.validatedFloatingValue(legacy, wrapped))
        }
    }

    @Test
    fun floatingBackupKeepsCurrentChoicesAndParsableLegacyFormats() {
        fun accepts(key: String, value: String) {
            assertEquals(value, SettingsBackupManager.validatedFloatingValue(key, value))
        }
        FloatingLyricsTextMode.primaryOptions.forEach { accepts(FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE, it.value) }
        FloatingLyricsTextMode.entries.forEach { accepts(FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES, it.value) }
        FloatingLyricsNeighborAlignment.entries.forEach { accepts(FloatingLyricsDisplayConfig.KEY_NEIGHBOR_ALIGNMENT, it.value) }
        FloatingLyricsRecovery.entries.forEach { accepts(FloatingLyricsVisibility.RECOVERY, it.value) }
        for (value in listOf("", "single_line", "neighbor_line", "translation", "translation,", "translation+romanization")) {
            accepts(FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE, value)
        }
        accepts(FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES, "unknown,romanization,translation")
    }

    @Test
    fun backupAcceptsOnlySupportedTextWeights() {
        val key = AppPreferences.Keys.FLOATING_TEXT_WEIGHT
        for (weight in listOf(0, 400, 500, 550, 600, 700, 999)) {
            val expected = weight.takeIf { it in listOf(400, 500, 600, 700) }
            assertEquals(expected, SettingsBackupManager.validatedFloatingValue(key, weight))
            val wrapped = JSONObject().put("type", "int").put("value", weight)
            assertEquals(expected, SettingsBackupManager.validatedFloatingValue(key, wrapped))
        }
    }

    @Test
    fun onlyLegacyLineSelectionsClearSupersededLocalChoices() {
        val primary = FloatingLyricsDisplayConfig.KEY_PRIMARY_TEXT_MODE
        val secondary = FloatingLyricsDisplayConfig.KEY_SECONDARY_TEXT_MODES
        val legacy = FloatingLyricsDisplayConfig.KEY_DISPLAY_MODE
        val show = FloatingLyricsDisplayConfig.KEY_SHOW_NEIGHBOR_LINE
        fun cleared(vararg fields: Pair<String, Any>) = SettingsBackupManager.obsoleteFloatingLineKeys(mapOf(*fields))

        assertTrue(cleared(show to true).isEmpty())
        assertTrue(cleared(secondary to ORIGINAL.value).isEmpty())
        assertTrue(cleared(secondary to NONE.value).isEmpty())
        assertTrue(cleared(primary to ROMANIZATION.value, secondary to TRANSLATION.value).isEmpty())
        assertEquals(setOf(primary, secondary, show), cleared(legacy to "translation,"))
        val priorities = JSONObject().put("type", "string").put("value", "unknown,translation,next_lyric")
        assertEquals(setOf(primary, legacy), cleared(secondary to priorities, show to false))
    }

    @Test
    fun textSizeUsesTheSameBoundsForBackupsStoredStylesAndAdjustments() {
        val key = FloatingLyricsStyleStore.KEY_TEXT_SIZE
        val values = mutableMapOf<String, Any>()
        val store = FloatingLyricsStyleStore(floatingPreferences(values))
        for (size in listOf(9.99f, 32.01f, 999f, Float.NaN, Float.POSITIVE_INFINITY)) {
            values[key] = size
            assertEquals(15f, store.reload().textSizeSp)
            assertNull(SettingsBackupManager.validatedFloatingValue(key, size))
        }
        for (size in listOf(10f, 15.5f, 32f)) {
            values[key] = size
            assertEquals(size, store.reload().textSizeSp)
            assertEquals(size, SettingsBackupManager.validatedFloatingValue(key, size))
        }
        assertEquals(32f, store.adjustTextSize(1f).textSizeSp)
        assertEquals(10f, store.adjustTextSize(-30f).textSizeSp)
    }

    @Test
    fun savingLineChoicesPreservesHighlightAndRestoresOriginalAsASecondLine() {
        val prefs = floatingPreferences(mutableMapOf(FloatingLyricsDisplayConfig.KEY_WORD_HIGHLIGHT to false))
        val display = FloatingLyricsDisplayConfig(TRANSLATION, ORIGINAL, FloatingLyricsNeighborAlignment.SPLIT_START_END)
        display.saveLines(prefs)
        assertEquals(display.copy(wordHighlight = false), FloatingLyricsDisplayConfig.from(prefs))
        display.copy(secondary = NONE).saveLines(prefs)
        assertEquals(NONE, FloatingLyricsDisplayConfig.from(prefs).secondary)
        display.copy(secondary = NEXT_LYRIC).saveLines(prefs)
        assertTrue(FloatingLyricsDisplayConfig.from(prefs).canAlignNextLine)
        display.copy(secondary = TRANSLATION).saveLines(prefs)
        assertEquals(NONE, FloatingLyricsDisplayConfig.from(prefs).secondary)
    }
}

internal fun floatingPreferences(values: MutableMap<String, Any>): SharedPreferences {
    val loader = SharedPreferences::class.java.classLoader
    val editor = Proxy.newProxyInstance(loader, arrayOf(SharedPreferences.Editor::class.java)) { proxy, method, args ->
        when (method.name) {
            "putString", "putStringSet", "putBoolean", "putFloat", "putInt" -> { values[args!![0] as String] = args[1]; proxy }
            "remove" -> { values.remove(args!![0]); proxy }
            "apply" -> null
            else -> error(method.name)
        }
    }
    return Proxy.newProxyInstance(loader, arrayOf(SharedPreferences::class.java)) { _, method, args ->
        when (method.name) {
            "getString", "getBoolean" -> values[args!![0]] ?: args[1]
            "getAll" -> values
            "contains" -> values.containsKey(args!![0])
            "edit" -> editor
            else -> error(method.name)
        }
    } as SharedPreferences
}
