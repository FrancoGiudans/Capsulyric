/*
 * This file is part of Capsulyric (IslandLyrics).
 * Portions of this file are derived from or based on compose-miuix-ui/miuix
 * (https://github.com/compose-miuix-ui/miuix), version 0.9.4.
 *
 * Original: Copyright 2025, compose-miuix-ui contributors
 * Original license: Apache License 2.0 (full text: LICENSES/Apache-2.0.txt)
 *
 * Upstream source: miuix-blur: Backdrop, layerBackdrop, rememberLayerBackdrop (miuix-blur/src/commonMain/kotlin/top/yukonga/miuix/kmp/blur/)
 *
 * Modifications by FrancoGiudans for Capsulyric (IslandLyrics):
 *   - Added a local blur-backdrop container and toggles (LocalMiuixBlurBackdrop / LocalMiuixBlurEnabled) on top of miuix-blur APIs.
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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import com.example.islandlyrics.core.settings.MiuixMaterialStyle
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * CompositionLocal to provide a [Backdrop] to child components for blur effects.
 */
val LocalMiuixBlurBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * CompositionLocal to provide the root full-screen [Backdrop] (e.g. across master-detail
 * split panes) for root-hosted overlays with `renderInRootScaffold = true`.
 */
val LocalMiuixRootBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * CompositionLocal indicating whether an enclosing Miuix `Scaffold` with [MiuixBlurPopupHost]
 * is mounted in the current window so blurred dialogs and bottom sheets can render via
 * `MiuixPopupUtils.DialogLayout` instead of spawning a separate Android `Dialog` window.
 */
val LocalMiuixPopupHostAvailable = staticCompositionLocalOf { false }

/**
 * CompositionLocal to provide a global blur enabled state.
 */
val LocalMiuixBlurEnabled = compositionLocalOf { false }

/**
 * CompositionLocal to provide the selected Miuix glass material style (Frosted glass vs Soft glass).
 */
val LocalMiuixMaterialStyle = compositionLocalOf { MiuixMaterialStyle.FROSTED_GLASS }

@Composable
fun isMiuixSoftGlassEnabled(): Boolean =
    LocalMiuixBlurEnabled.current && LocalMiuixMaterialStyle.current == MiuixMaterialStyle.SOFT_GLASS

/**
 * CompositionLocal to provide the global MIUIX blur edge highlight state.
 */
val LocalMiuixBlurEdgeHighlightEnabled = compositionLocalOf { false }

/**
 * Extra title opacity applied by chrome covering a [GlassTopAppBar]'s title,
 * such as a collapsed [top.yukonga.miuix.kmp.glass.GlassNavigationRail].
 */
val LocalMiuixGlassRailTitleAlpha = staticCompositionLocalOf<() -> Float> { { 1f } }

/**
 * Start offset of centered chrome (such as a collapsed [top.yukonga.miuix.kmp.glass.GlassNavigationRail])
 * obstructing the top bar's centered title.
 */
val LocalMiuixGlassRailCenterObstructionStart = staticCompositionLocalOf<() -> Dp> { { Dp.Unspecified } }

/**
 * Marks that the current composition is already rendered on a blurred
 * surface (for example inside a [top.yukonga.miuix.kmp.blur.textureBlur]
 * panel or a Miuix blur dialog). Child surfaces that can render their own
 * blur should inherit the host surface instead of stacking another blur.
 */
val LocalMiuixBlurSurfaceActive = compositionLocalOf { false }
