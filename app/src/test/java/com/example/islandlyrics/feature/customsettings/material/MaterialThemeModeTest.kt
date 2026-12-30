/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 */

package com.example.islandlyrics.feature.customsettings.material

import com.example.islandlyrics.feature.customsettings.CustomSettingsAction
import com.example.islandlyrics.feature.customsettings.CustomSettingsAction.SetDarkMode
import com.example.islandlyrics.feature.customsettings.CustomSettingsAction.SetFollowSystem
import com.example.islandlyrics.feature.customsettings.material.MaterialThemeMode.DARK
import com.example.islandlyrics.feature.customsettings.material.MaterialThemeMode.FOLLOW_SYSTEM
import com.example.islandlyrics.feature.customsettings.material.MaterialThemeMode.LIGHT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaterialThemeModeTest {
    @Test
    fun systemSelectionIgnoresSavedManualModeAndDoesNotForceAppearance() {
        assertEquals(FOLLOW_SYSTEM, MaterialThemeMode.from(followSystem = true, darkMode = true))
        assertEquals(FOLLOW_SYSTEM, MaterialThemeMode.from(followSystem = true, darkMode = false))
        assertNull(FOLLOW_SYSTEM.darkOverride)
    }

    @Test
    fun manualSelectionStoresTheRequestedAppearanceBeforeLeavingSystemMode() {
        assertEquals(listOf(SetDarkMode(false), SetFollowSystem(false)), actions(FOLLOW_SYSTEM, LIGHT))
        assertEquals(listOf(SetDarkMode(true), SetFollowSystem(false)), actions(FOLLOW_SYSTEM, DARK))
    }

    @Test
    fun manualModesRoundTripThroughExistingPreferences() {
        for ((from, to) in listOf(LIGHT to DARK, DARK to LIGHT)) {
            val dark = to == DARK
            assertEquals(listOf(SetDarkMode(dark), SetFollowSystem(false)), actions(from, to))
            assertEquals(to, MaterialThemeMode.from(followSystem = false, darkMode = dark))
        }
    }

    @Test
    fun returningToSystemPreservesTheManualPreference() {
        assertEquals(listOf(SetFollowSystem(true)), actions(LIGHT, FOLLOW_SYSTEM))
        assertEquals(listOf(SetFollowSystem(true)), actions(DARK, FOLLOW_SYSTEM))
    }

    @Test
    fun reselectingAnyModeIsANoOp() {
        MaterialThemeMode.entries.forEach { assertTrue(actions(it, it).isEmpty()) }
    }

    private fun actions(from: MaterialThemeMode, to: MaterialThemeMode) =
        buildList<CustomSettingsAction> { from.switchTo(to) { add(it) } }
}
