/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LandscapePlaybackPanelLayoutTest {
    @Test
    fun typicalPhoneLandscapeWithCutout_alignsTrackInfoToControlsAndClearsCutout() {
        val metrics = calculateLandscapePlaybackPanelHorizontalMetrics(
            panelWidth = 402,
            safeStartInset = 48,
            edgeMargin = 16,
            backEdgeMargin = 20,
            coverLimit = 180,
            coverHeightAvailable = 180,
            minControlsWidth = 250,
            maxControlsWidth = 400,
        )

        assertEquals(68, metrics.backStart)
        assertEquals(250, metrics.controlsWidth)
        assertEquals(76, metrics.controlsStart)
        assertEquals(metrics.controlsWidth, metrics.trackWidth)
        assertEquals(metrics.controlsStart, metrics.trackStart)
        assertTrue(metrics.trackStart >= 48 + 16)
        assertTrue(metrics.trackStart + metrics.trackWidth <= 402 - 16)
        assertEquals(metrics.controlsStart + metrics.controlsWidth / 2, metrics.coverStart + metrics.coverSize / 2)
    }

    @Test
    fun largeCutout_shiftsCoverTrackAndControlsTogether() {
        val metrics = calculateLandscapePlaybackPanelHorizontalMetrics(
            panelWidth = 360,
            safeStartInset = 64,
            edgeMargin = 16,
            backEdgeMargin = 20,
            coverLimit = 160,
            coverHeightAvailable = 160,
            minControlsWidth = 250,
            maxControlsWidth = 400,
        )

        assertEquals(84, metrics.backStart)
        assertEquals(80, metrics.controlsStart)
        assertEquals(80, metrics.trackStart)
        assertEquals(250, metrics.trackWidth)
        assertEquals(125, metrics.coverStart)
        assertEquals(metrics.controlsStart + metrics.controlsWidth / 2, metrics.coverStart + metrics.coverSize / 2)
        assertTrue(metrics.trackStart + metrics.trackWidth <= 360 - 16)
    }

    @Test
    fun narrowPhoneLandscape_shrinksGracefullyWithinSafeBounds() {
        val metrics = calculateLandscapePlaybackPanelHorizontalMetrics(
            panelWidth = 280,
            safeStartInset = 36,
            edgeMargin = 16,
            backEdgeMargin = 20,
            coverLimit = 160,
            coverHeightAvailable = 160,
            minControlsWidth = 250,
            maxControlsWidth = 400,
        )

        assertEquals(52, metrics.trackStart)
        assertEquals(212, metrics.trackWidth)
        assertEquals(metrics.controlsStart, metrics.trackStart)
        assertEquals(metrics.controlsWidth, metrics.trackWidth)
        assertTrue(metrics.trackStart + metrics.trackWidth <= 280 - 16)
        assertTrue(metrics.coverSize > 0)
    }

    @Test
    fun tabletLandscape_centersCoverTrackAndControlsSymmetrically() {
        val metrics = calculateLandscapePlaybackPanelHorizontalMetrics(
            panelWidth = 563,
            safeStartInset = 0,
            edgeMargin = 16,
            backEdgeMargin = 20,
            coverLimit = 320,
            coverHeightAvailable = 320,
            minControlsWidth = 250,
            maxControlsWidth = 400,
        )

        assertEquals(20, metrics.backStart)
        assertEquals(320, metrics.coverSize)
        assertEquals(320, metrics.controlsWidth)
        assertEquals(320, metrics.trackWidth)
        assertEquals(121, metrics.controlsStart)
        assertEquals(121, metrics.trackStart)
        assertEquals(121, metrics.coverStart)
    }
}
