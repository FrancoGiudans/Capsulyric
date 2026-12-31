/*
 * This file is part of Capsulyric (IslandLyrics).
 * Portions of this file are derived from or based on compose-miuix-ui/miuix
 * (https://github.com/compose-miuix-ui/miuix), version 0.9.4.
 *
 * Original: Copyright 2025, compose-miuix-ui contributors
 * Original license: Apache License 2.0 (full text: LICENSES/Apache-2.0.txt)
 *
 * Upstream source: Scaffold (miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/Scaffold.kt) and miuix-blur layerBackdrop / rememberLayerBackdrop
 *
 * Modifications by FrancoGiudans for Capsulyric (IslandLyrics):
 *   - Wrapper adding a layer-backdrop blur behind the miuix Scaffold.
 */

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

package com.example.islandlyrics.ui.miuix.blur

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A wrapper for [Scaffold] that provides a [top.yukonga.miuix.kmp.blur.Backdrop]
 * for blur effects in [TopAppBar] and popups.
 * @param captureBackdropForTopBar Record the backdrop for a progressive top bar even when card blur is disabled.
 */
@Composable
fun MiuixBlurScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    floatingActionButtonPosition: FabPosition = FabPosition.End,
    popupHost: @Composable () -> Unit = { MiuixPopupHost() },
    containerColor: Color = MiuixTheme.colorScheme.surface,
    contentWindowInsets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
    captureBackdropForTopBar: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        AppPreferences.of(context)
    }
    var blurEnabled by remember(prefs) {
        mutableStateOf(prefs.getBoolean(AppPreferences.Keys.CARD_BLUR_ENABLED, false))
    }
    var materialStyle by remember(prefs) {
        mutableStateOf(AppPreferences.miuixMaterialStyle(prefs))
    }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                AppPreferences.Keys.CARD_BLUR_ENABLED -> blurEnabled = prefs.getBoolean(key, false)
                AppPreferences.Keys.MIUIX_MATERIAL_STYLE -> materialStyle = AppPreferences.miuixMaterialStyle(prefs)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val backdropBackground = if (containerColor.alpha > 0f) {
        containerColor
    } else {
        MiuixTheme.colorScheme.surface
    }
    val backdrop = rememberLayerBackdrop(backgroundColor = backdropBackground)
    val captureBackdrop = blurEnabled || (captureBackdropForTopBar && isRuntimeShaderSupported())
    val hasStartRail = LocalAdaptiveHasStartRail.current
    val effectiveWindowInsets = if (hasStartRail) {
        contentWindowInsets.exclude(
            WindowInsets.displayCutout.only(WindowInsetsSides.Start)
                .union(WindowInsets.navigationBars.only(WindowInsetsSides.Start))
        )
    } else {
        contentWindowInsets
    }
    
    CompositionLocalProvider(
        LocalMiuixBlurBackdrop provides backdrop,
        LocalMiuixBlurEnabled provides blurEnabled,
        LocalMiuixMaterialStyle provides materialStyle,
        LocalMiuixPopupHostAvailable provides true,
    ) {
        Scaffold(
            modifier = modifier,
            topBar = topBar,
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            floatingActionButton = floatingActionButton,
            floatingActionButtonPosition = floatingActionButtonPosition,
            containerColor = containerColor,
            contentWindowInsets = effectiveWindowInsets,
            popupHost = popupHost
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (captureBackdrop) Modifier.layerBackdrop(backdrop) else Modifier)
            ) {
                content(paddingValues)
            }
        }
    }
}

