/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.content.pm.ActivityInfo
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.state.LyricRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsPlaybackOledClockTest {

    @Test
    fun shouldShowOrientationToggle_hidesOnLargeScreens() {
        assertTrue(shouldShowOrientationToggle(360))
        assertTrue(shouldShowOrientationToggle(412))
        assertTrue(shouldShowOrientationToggle(599))
        assertFalse(shouldShowOrientationToggle(600))
        assertFalse(shouldShowOrientationToggle(800))
    }

    @Test
    fun nextPlaybackOrientation_togglesBetweenSensorPortraitAndLandscape() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
            nextPlaybackOrientation(isCurrentlyLandscape = true),
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            nextPlaybackOrientation(isCurrentlyLandscape = false),
        )
    }

    @Test
    fun computeOledBurnInOffset_staysWithinBoundsAndShiftsOverTime() {
        val maxX = 10f
        val maxY = 8f
        val offsets = (0L until 200L).map { minute ->
            computeOledBurnInOffset(minute, maxShiftXDp = maxX, maxShiftYDp = maxY)
        }
        offsets.forEach { offset ->
            assertTrue("x=${offset.xDp} out of bounds", offset.xDp in -maxX..maxX)
            assertTrue("y=${offset.yDp} out of bounds", offset.yDp in -maxY..maxY)
        }
        assertTrue(offsets.any { it.xDp != 0f || it.yDp != 0f })
        assertTrue(offsets.distinct().size > 10)
    }

    @Test
    fun oledGrid_visitsEveryCellWithSpacedStepsIncludingWraparound() {
        val offsets = (-1L..322L).map { computeOledBurnInOffset(it, 16f, 18f) }
        assertEquals(offsets.first(), offsets.last())
        assertEquals(323, offsets.dropLast(1).distinct().size)
        offsets.zipWithNext().forEach { (a, b) ->
            assertTrue(kotlin.math.abs(a.xDp - b.xDp) >= 14f)
            assertTrue(kotlin.math.abs(a.yDp - b.yDp) >= 10f)
        }
    }

    @Test
    fun oledLoadMap_fallsBackOnMissingOrBlackSample() {
        assertEquals(180_000L, OledShiftIntervalMs)
        val map = OledLoadMap(72, 128)
        val origin = OledBurnInOffset(0f, 0f)
        val bounds = OledBurnInOffset(16f, 32f)
        for (sample in listOf(null, IntArray(72 * 128) { 0xff000000.toInt() })) {
            assertEquals(
                computeOledBurnInOffset(3L, 16f, 32f),
                map.next(sample, origin, bounds, 400f, 800f, 3L),
            )
        }
    }

    @Test
    fun oledLoadMap_avoidsPriorExposureOnTheSameChannel() {
        val origin = OledBurnInOffset(0f, 0f)
        val bounds = OledBurnInOffset(8f, 9f)
        val center = 9 * 17 + 8
        val red = IntArray(323).apply { this[center] = 0xff0000 }
        fun select(prior: Int, index: Int): OledBurnInOffset {
            val map = OledLoadMap(17, 19)
            val history = IntArray(323).apply { this[index] = prior }
            map.next(history, origin, bounds, 17f, 19f, 24L)
            return map.next(red, origin, bounds, 17f, 19f, 25L)
        }
        val first = select(0, center)
        val hotspot = center + first.yDp.toInt() * 17 + first.xDp.toInt()
        assertEquals(first, select(0x0000ff, hotspot))
        assertFalse(first == select(0xff0000, hotspot))
    }

    @Test
    fun oledLoadMap_prefersInterruptedExposureWhenTotalsMatch() {
        val map = OledLoadMap(35, 39)
        val bounds = OledBurnInOffset(8f, 9f)
        val origin = OledBurnInOffset(0f, 0f)
        // The first candidate overlaps two successive red samples. All other
        // destinations have the same cumulative red load with a dark interval.
        val red = 0xff0000
        val center = 19 * 35 + 17
        val target = center - 9 * 35 - 8
        val rest = IntArray(35 * 39) { red }.apply { this[target] = 0 }
        map.next(rest, origin, bounds, 35f, 39f, 320L)
        map.next(rest, origin, bounds, 35f, 39f, 321L)
        val current = IntArray(rest.size).apply { this[target] = red }
        map.next(current, origin, bounds, 35f, 39f, 322L)
        current[center] = red
        val next = map.next(current, origin, bounds, 35f, 39f, 323L)
        assertFalse(next == OledBurnInOffset(-8f, -9f))
    }

    @Test
    fun oledLoadMap_skipsRecentLocationsEvenWithTiedScores() {
        val map = OledLoadMap(17, 19)
        val pixels = IntArray(323) { 0xffffff }
        val bounds = OledBurnInOffset(8f, 9f)
        val choices = (1L..33L).map { step ->
            map.next(pixels, OledBurnInOffset(0f, 0f), bounds, 17f, 19f, step)
        }
        assertEquals(33, choices.distinct().size)
    }

    @Test
    fun oledLoadMap_distributesEightHoursOfStaticLightWithinBounds() {
        val map = OledLoadMap(72, 128)
        val bounds = OledBurnInOffset(8f, 9f)
        val pixels = IntArray(72 * 128)
        val exposure = IntArray(pixels.size)
        var offset = OledBurnInOffset(0f, 0f)
        for (step in 1L..160L) {
            pixels.fill(0)
            val index = (64 + offset.yDp.toInt()) * 72 + 36 + offset.xDp.toInt()
            pixels[index] = 0xffffff
            exposure[index]++
            val next = map.next(pixels, offset, bounds, 72f, 128f, step)
            assertTrue(next.xDp in -8f..8f && next.yDp in -9f..9f)
            assertFalse(next == offset)
            offset = next
        }
        assertTrue(exposure.count { it > 0 } > 100)
        assertTrue(exposure.max() <= 3)
    }

    @Test
    fun oledBounds_adaptToSafeAreaAndCapLargeDisplays() {
        assertEquals(OledBurnInOffset(0f, 0f), oledShiftBounds(0f, 0f))
        assertEquals(OledBurnInOffset(8f, 6f), oledShiftBounds(200f, 150f))
        assertEquals(OledBurnInOffset(16f, 32f), oledShiftBounds(400f, 800f))
        assertEquals(OledBurnInOffset(32f, 16f), oledShiftBounds(800f, 400f))
        assertEquals(OledBurnInOffset(40f, 36f), oledShiftBounds(1600f, 1200f))
    }

    @Test
    fun oledBrightness_limitsManualAndExplicitWindowsWithoutRaisingLowerBrightness() {
        assertEquals(OledBrightness(-1f, 1f), resolveOledBrightness(-1f, 20, 40))
        assertEquals(OledBrightness(0.4f, 1f), resolveOledBrightness(-1f, 200, 40))
        assertEquals(OledBrightness(0.2f, 1f), resolveOledBrightness(0.2f, 255, 40))
        assertEquals(OledBrightness(0.4f, 1f), resolveOledBrightness(0.8f, null, 40))
    }

    @Test
    fun oledBrightness_preservesAutomaticOrUnknownDisplayLevels() {
        for (level in listOf(null, -1, 1024)) {
            assertEquals(OledBrightness(-1f, 0.4f), resolveOledBrightness(-1f, level, 40))
        }
    }

    @Test
    fun resolveOledClockLyricDisplay_noTrackReturnsEmpty() {
        val display = resolveOledClockLyricDisplay(
            hasTrack = false,
            lines = listOf(LyricLine(0L, 5_000L, "Hello", translation = "你好")),
            interludes = emptyMap(),
            positionMs = 1_000L,
            fallbackCurrentLine = null,
            fallbackLyric = null,
            showTranslation = true,
            showRomanization = false,
        )
        assertNull(display.previous)
        assertNull(display.primary)
        assertTrue(display.secondaryLines.isEmpty())
        assertNull(display.next)
    }

    @Test
    fun resolveOledClockLyricDisplay_multiLineReturnsThreeLineContextWithTranslation() {
        val lines = listOf(
            LyricLine(0L, 5_000L, "Line 1", translation = "译文 1"),
            LyricLine(5_000L, 10_000L, "Line 2", translation = "译文 2"),
            LyricLine(10_000L, 15_000L, "Line 3", translation = "译文 3"),
        )
        val display = resolveOledClockLyricDisplay(
            hasTrack = true,
            lines = lines,
            interludes = emptyMap(),
            positionMs = 7_000L,
            fallbackCurrentLine = null,
            fallbackLyric = null,
            showTranslation = true,
            showRomanization = false,
        )
        assertEquals("Line 1", display.previous)
        assertEquals("Line 2", display.primary)
        assertEquals(listOf("译文 2"), display.secondaryLines)
        assertEquals("Line 3", display.next)
    }

    @Test
    fun resolveOledClockLyricDisplay_multiLineKeepsRomanizationAndTranslationSeparate() {
        val lines = listOf(
            LyricLine(0L, 5_000L, "ねぇdarlin'", roma = "nee darlin'", translation = "呐，亲爱的"),
            LyricLine(
                5_000L,
                10_000L,
                "お似合いの言葉が見つからないよ",
                roma = "o ni a i no ko to ba ga mi tsu ka ra na i yo",
                translation = "找不到与之相称的话语",
            ),
            LyricLine(10_000L, 15_000L, "Darlin' 夢が叶ったの"),
        )
        val display = resolveOledClockLyricDisplay(
            hasTrack = true,
            lines = lines,
            interludes = emptyMap(),
            positionMs = 7_000L,
            fallbackCurrentLine = null,
            fallbackLyric = null,
            showTranslation = true,
            showRomanization = true,
        )
        assertEquals(
            listOf("o ni a i no ko to ba ga mi tsu ka ra na i yo", "找不到与之相称的话语"),
            display.secondaryLines,
        )
    }

    @Test
    fun resolveOledClockLyricDisplay_multiLineWithoutSecondaryKeepsNextSeparately() {
        val lines = listOf(
            LyricLine(0L, 5_000L, "Line 1", translation = "译文 1"),
            LyricLine(5_000L, 10_000L, "Line 2", translation = "译文 2"),
            LyricLine(10_000L, 15_000L, "Line 3"),
        )
        val display = resolveOledClockLyricDisplay(
            hasTrack = true,
            lines = lines,
            interludes = emptyMap(),
            positionMs = 7_000L,
            fallbackCurrentLine = null,
            fallbackLyric = null,
            showTranslation = false,
            showRomanization = false,
        )
        assertEquals("Line 1", display.previous)
        assertEquals("Line 2", display.primary)
        assertTrue(display.secondaryLines.isEmpty())
        assertEquals("Line 3", display.next)
    }

    @Test
    fun resolveOledClockLyricDisplay_interludeShowsDotsWithPreviousAndUpcomingLine() {
        val lines = listOf(
            LyricLine(0L, 4_000L, "Intro line"),
            LyricLine(18_000L, 24_000L, "First verse"),
        )
        val interludes = lines.playbackInterludes()
        val display = resolveOledClockLyricDisplay(
            hasTrack = true,
            lines = lines,
            interludes = interludes,
            positionMs = 9_000L,
            fallbackCurrentLine = null,
            fallbackLyric = null,
            showTranslation = true,
            showRomanization = false,
        )
        assertEquals("Intro line", display.previous)
        assertEquals("•••", display.primary)
        assertTrue(display.secondaryLines.isEmpty())
        assertEquals("First verse", display.next)
    }

    @Test
    fun resolveOledClockLyricDisplay_usesFallbackSingleLineLyric() {
        val display = resolveOledClockLyricDisplay(
            hasTrack = true,
            lines = emptyList(),
            interludes = emptyMap(),
            positionMs = 2_000L,
            fallbackCurrentLine = null,
            fallbackLyric = LyricRepository.LyricInfo(
                lyric = "Single line lyric",
                sourceApp = "TestPlayer",
                translation = "单行译文",
            ),
            showTranslation = true,
            showRomanization = false,
        )
        assertNull(display.previous)
        assertEquals("Single line lyric", display.primary)
        assertEquals(listOf("单行译文"), display.secondaryLines)
        assertNull(display.next)
    }

    @Test
    fun computeOledLyricTypographySpec_fitsWorstCaseWithinAvailableHeight() {
        fun worstCaseHeightDp(spec: OledLyricTypographySpec, secondaryCount: Int): Float {
            var total = spec.contextSizeSp * 1.28f // previous (1 line)
            total += spec.blockSpacingDp
            total += spec.primarySizeSp * 1.22f * spec.primaryMaxLines
            if (secondaryCount > 0) {
                total += spec.secondaryTopGapDp
                total += spec.secondarySizeSp * 1.28f * spec.secondaryLineMaxLines * secondaryCount
                total += spec.betweenSecondaryGapDp * (secondaryCount - 1)
            }
            if (spec.showNext) {
                total += spec.blockSpacingDp
                total += spec.contextSizeSp * 1.28f * spec.nextMaxLines
            }
            return total
        }

        val landscapeDual = computeOledLyricTypographySpec(220f, compact = true, dualSecondaryEnabled = true)
        assertTrue(worstCaseHeightDp(landscapeDual, 2) <= 220f)

        val landscapeDualTypical = computeOledLyricTypographySpec(260f, compact = true, dualSecondaryEnabled = true)
        assertTrue(worstCaseHeightDp(landscapeDualTypical, 2) <= 260f)

        val splitScreenDual = computeOledLyricTypographySpec(190f, compact = true, dualSecondaryEnabled = true)
        assertFalse(splitScreenDual.showNext)
        assertTrue(worstCaseHeightDp(splitScreenDual, 2) <= 190f)

        val portraitDual = computeOledLyricTypographySpec(320f, compact = false, dualSecondaryEnabled = true)
        assertTrue(worstCaseHeightDp(portraitDual, 2) <= 320f)

        val landscapeSingle = computeOledLyricTypographySpec(220f, compact = true, dualSecondaryEnabled = false)
        assertTrue(worstCaseHeightDp(landscapeSingle, 1) <= 220f)

        val landscapeSingleTypical = computeOledLyricTypographySpec(260f, compact = true, dualSecondaryEnabled = false)
        assertTrue(worstCaseHeightDp(landscapeSingleTypical, 1) <= 260f)
    }

    @Test
    fun computeAnalogClockAngles_returnsExpectedDegrees() {
        val noon = computeAnalogClockAngles(hour24 = 12, minute = 0)
        assertEquals(0f, noon.hourDegrees, 0.001f)
        assertEquals(0f, noon.minuteDegrees, 0.001f)

        val afternoon = computeAnalogClockAngles(hour24 = 15, minute = 30)
        assertEquals(105f, afternoon.hourDegrees, 0.001f)
        assertEquals(180f, afternoon.minuteDegrees, 0.001f)

        val night = computeAnalogClockAngles(hour24 = 22, minute = 8)
        assertEquals(304f, night.hourDegrees, 0.001f)
        assertEquals(48f, night.minuteDegrees, 0.001f)

        val midnight = computeAnalogClockAngles(hour24 = 0, minute = 45)
        assertEquals(22.5f, midnight.hourDegrees, 0.001f)
        assertEquals(270f, midnight.minuteDegrees, 0.001f)
    }

    @Test
    fun oledClockPreferenceEnums_parseValidValuesAndFallbackSafely() {
        assertEquals(OledClockThemeColorMode.DEFAULT, OledClockThemeColorMode.from("default"))
        assertEquals(OledClockThemeColorMode.NIGHT_RED, OledClockThemeColorMode.from("red"))
        assertEquals(OledClockThemeColorMode.CUSTOM, OledClockThemeColorMode.from("custom"))
        assertEquals(OledClockThemeColorMode.DEFAULT, OledClockThemeColorMode.from("unknown"))
        assertEquals(OledClockThemeColorMode.DEFAULT, OledClockThemeColorMode.from(null))

        assertEquals(OledClockSecondaryTextMode.FOLLOW_PLAYBACK, OledClockSecondaryTextMode.from("follow_playback"))
        assertEquals(OledClockSecondaryTextMode.TRANSLATION, OledClockSecondaryTextMode.from("translation"))
        assertEquals(OledClockSecondaryTextMode.ROMANIZATION, OledClockSecondaryTextMode.from("romanization"))
        assertEquals(OledClockSecondaryTextMode.BOTH, OledClockSecondaryTextMode.from("both"))
        assertEquals(OledClockSecondaryTextMode.NONE, OledClockSecondaryTextMode.from("none"))
        assertEquals(OledClockSecondaryTextMode.FOLLOW_PLAYBACK, OledClockSecondaryTextMode.from("invalid"))
        assertEquals(OledClockSecondaryTextMode.FOLLOW_PLAYBACK, OledClockSecondaryTextMode.from(null))
    }

    @Test
    fun resolveOledSecondaryFlags_mapsAllFiveModes() {
        assertEquals(
            true to false,
            resolveOledSecondaryFlags(
                mode = OledClockSecondaryTextMode.FOLLOW_PLAYBACK,
                playbackShowTranslation = true,
                playbackShowRomanization = false,
            ),
        )
        assertEquals(
            false to true,
            resolveOledSecondaryFlags(
                mode = OledClockSecondaryTextMode.FOLLOW_PLAYBACK,
                playbackShowTranslation = false,
                playbackShowRomanization = true,
            ),
        )
        assertEquals(
            true to false,
            resolveOledSecondaryFlags(
                mode = OledClockSecondaryTextMode.TRANSLATION,
                playbackShowTranslation = false,
                playbackShowRomanization = true,
            ),
        )
        assertEquals(
            false to true,
            resolveOledSecondaryFlags(
                mode = OledClockSecondaryTextMode.ROMANIZATION,
                playbackShowTranslation = true,
                playbackShowRomanization = false,
            ),
        )
        assertEquals(
            true to true,
            resolveOledSecondaryFlags(
                mode = OledClockSecondaryTextMode.BOTH,
                playbackShowTranslation = false,
                playbackShowRomanization = false,
            ),
        )
        assertEquals(
            false to false,
            resolveOledSecondaryFlags(
                mode = OledClockSecondaryTextMode.NONE,
                playbackShowTranslation = true,
                playbackShowRomanization = true,
            ),
        )
    }

    @Test
    fun resolveEffectiveOledPositionMs_prefersLiveFallsBackToClockAndClamps() {
        assertEquals(
            42_000L,
            resolveEffectiveOledPositionMs(
                livePositionMs = 42_000L,
                clockPositionMs = 50_000L,
                durationMs = 180_000L,
            ),
        )
        assertEquals(
            50_000L,
            resolveEffectiveOledPositionMs(
                livePositionMs = null,
                clockPositionMs = 50_000L,
                durationMs = 180_000L,
            ),
        )
        assertEquals(
            0L,
            resolveEffectiveOledPositionMs(
                livePositionMs = null,
                clockPositionMs = -500L,
                durationMs = 180_000L,
            ),
        )
        assertEquals(
            180_000L,
            resolveEffectiveOledPositionMs(
                livePositionMs = null,
                clockPositionMs = 250_000L,
                durationMs = 180_000L,
            ),
        )
        assertNull(
            resolveEffectiveOledPositionMs(
                livePositionMs = null,
                clockPositionMs = null,
                durationMs = 180_000L,
            ),
        )
    }
}
