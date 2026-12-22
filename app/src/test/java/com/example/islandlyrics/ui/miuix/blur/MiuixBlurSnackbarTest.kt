/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.ui.miuix.blur

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.basic.SnackbarColors
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

class MiuixBlurSnackbarTest {

    private fun defaultColorsFor(scheme: top.yukonga.miuix.kmp.theme.Colors): SnackbarColors = SnackbarColors(
        containerColor = scheme.onSecondaryVariant,
        contentColor = scheme.secondaryVariant,
        actionContentColor = scheme.onPrimary,
        dismissActionContentColor = scheme.onSurfaceContainerVariant,
        actionContainerColor = scheme.primary,
    )

    private fun softGlassColorsFor(scheme: top.yukonga.miuix.kmp.theme.Colors): SnackbarColors = SnackbarColors(
        containerColor = scheme.surfaceContainer,
        contentColor = scheme.onSurface,
        actionContentColor = scheme.onPrimary,
        dismissActionContentColor = scheme.onSurfaceSecondary,
        actionContainerColor = scheme.primary,
    )

    @Test
    fun resolveMiuixBlurSnackbarColors_lightSoftGlassUsesDarkTextOnLightGlass() {
        val scheme = lightColorScheme()
        val defaultColors = defaultColorsFor(scheme)
        val softGlassColors = softGlassColorsFor(scheme)

        val resolved = resolveMiuixBlurSnackbarColors(
            useSoftGlass = true,
            colors = defaultColors,
            defaultColors = defaultColors,
            softGlassColors = softGlassColors,
        )

        assertEquals(softGlassColors, resolved)
        assertTrue(resolved.contentColor.luminance() < 0.2f)
        assertTrue(defaultColors.contentColor.luminance() > 0.8f)
    }

    @Test
    fun resolveMiuixBlurSnackbarColors_darkSoftGlassUsesBrightTextOnDarkGlass() {
        val scheme = darkColorScheme()
        val defaultColors = defaultColorsFor(scheme)
        val softGlassColors = softGlassColorsFor(scheme)

        val resolved = resolveMiuixBlurSnackbarColors(
            useSoftGlass = true,
            colors = defaultColors,
            defaultColors = defaultColors,
            softGlassColors = softGlassColors,
        )

        assertEquals(softGlassColors, resolved)
        assertTrue(resolved.contentColor.luminance() > 0.8f)
        assertTrue(defaultColors.contentColor.luminance() < 0.2f)
    }

    @Test
    fun resolveMiuixBlurSnackbarColors_softGlassPreservesCustomCallerColors() {
        val scheme = lightColorScheme()
        val defaultColors = defaultColorsFor(scheme)
        val softGlassColors = softGlassColorsFor(scheme)
        val customColors = defaultColors.copy(contentColor = scheme.error)

        val resolved = resolveMiuixBlurSnackbarColors(
            useSoftGlass = true,
            colors = customColors,
            defaultColors = defaultColors,
            softGlassColors = softGlassColors,
        )

        assertEquals(customColors, resolved)
    }

    @Test
    fun resolveMiuixBlurSnackbarColors_nonSoftGlassKeepsOriginalInvertedColors() {
        val scheme = lightColorScheme()
        val defaultColors = defaultColorsFor(scheme)
        val softGlassColors = softGlassColorsFor(scheme)

        val resolved = resolveMiuixBlurSnackbarColors(
            useSoftGlass = false,
            colors = defaultColors,
            defaultColors = defaultColors,
            softGlassColors = softGlassColors,
        )

        assertEquals(defaultColors, resolved)
    }
}
