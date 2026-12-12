/*
 * This file is part of Capsulyric (IslandLyrics).
 * Portions of this file are derived from or based on compose-miuix-ui/miuix
 * (https://github.com/compose-miuix-ui/miuix), version 0.9.4.
 *
 * Original: Copyright 2025, compose-miuix-ui contributors
 * Original license: Apache License 2.0 (full text: LICENSES/Apache-2.0.txt)
 *
 * Upstream source: TopAppBar / SmallTopAppBar (miuix-ui/src/commonMain/kotlin/top/yukonga/miuix/kmp/basic/TopAppBar.kt) and miuix-blur
 *
 * Modifications by FrancoGiudans for Capsulyric (IslandLyrics):
 *   - Added blurred background variants (MiuixBlurTopAppBar / MiuixBlurSmallTopAppBar).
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

import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.miuix.theme.neutralMiuixTopBarColor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Top bar icon button that renders as a [GlassIconButton] in Soft glass mode
 * and a standard [IconButton] otherwise.
 */
@Composable
fun MiuixTopBarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    legacyModifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val useSoftGlass = isMiuixSoftGlassEnabled() &&
        LocalMiuixBlurBackdrop.current != null &&
        isRuntimeShaderSupported()
    if (useSoftGlass) {
        GlassIconButton(
            onClick = { if (enabled) onClick() },
            modifier = modifier.then(if (!enabled) Modifier.alpha(0.38f) else Modifier),
            content = content,
        )
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier.then(legacyModifier),
            enabled = enabled,
            content = content,
        )
    }
}

/**
 * A [TopAppBar] with blur effect.
 * @param preferProgressiveBlur Use the progressive header independently of the selected card material.
 */
@Composable
fun MiuixBlurTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    titleColor: Color = MiuixTheme.colorScheme.onSurface,
    largeTitle: String = title,
    largeTitleColor: Color = MiuixTheme.colorScheme.onSurface,
    subtitle: String = "",
    subtitleColor: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
    defaultWindowInsetsPadding: Boolean = true,
    titlePadding: Dp = TopAppBarDefaults.TitlePadding,
    navigationIconPadding: Dp = TopAppBarDefaults.NavigationIconPadding,
    actionIconPadding: Dp = TopAppBarDefaults.ActionIconPadding,
    preferProgressiveBlur: Boolean = false,
    bottomContent: @Composable () -> Unit = {},
) {
    val backdrop = LocalMiuixBlurBackdrop.current
    val blurEnabled = LocalMiuixBlurEnabled.current
    val layoutInfo = LocalAppWindowLayout.current
    val hasStartRail = LocalAdaptiveHasStartRail.current
    val topBarColor = if (color == Color.Unspecified) neutralMiuixTopBarColor() else color
    val shouldUseBlur = blurEnabled && backdrop != null
    val handleEndInsetsOnly = hasStartRail && defaultWindowInsetsPadding
    val innerInsetsModifier = if (handleEndInsetsOnly) {
        Modifier.windowInsetsPadding(
            WindowInsets.displayCutout.only(WindowInsetsSides.End)
                .union(WindowInsets.navigationBars.only(WindowInsetsSides.End))
        )
    } else {
        Modifier
    }
    val innerBarColor = if (shouldUseBlur || handleEndInsetsOnly) Color.Transparent else topBarColor
    val effectiveDefaultInsets = defaultWindowInsetsPadding && !hasStartRail
    val shaderSupported = isRuntimeShaderSupported()
    val useSoftGlass = isMiuixSoftGlassEnabled() && backdrop != null && shaderSupported
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val glassStyle = remember(isDark) { GlassDefaults.style(isDark) }
    val railTitleAlpha = LocalMiuixGlassRailTitleAlpha.current
    val railCenterObstructionStart = LocalMiuixGlassRailCenterObstructionStart.current()

    if (useSoftGlass || preferProgressiveBlur) {
        GlassTopAppBar(
            title = title,
            modifier = modifier,
            contentModifier = innerInsetsModifier,
            expandable = !layoutInfo.useCompactTopBar,
            progressiveBlur = true,
            backdrop = backdrop.takeIf { shaderSupported },
            largeTitle = largeTitle,
            subtitle = subtitle,
            scrollBehavior = scrollBehavior,
            bandBrush = remember(topBarColor) { GlassTopAppBarDefaults.bandBrush(topBarColor) },
            style = glassStyle,
            defaultWindowInsetsPadding = effectiveDefaultInsets,
            titleAlpha = railTitleAlpha,
            centerObstructionStart = railCenterObstructionStart,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
        return
    }

    DemoBlurredTopBar(
        modifier = modifier,
        backdrop = backdrop,
        blurEnabled = shouldUseBlur,
        surfaceColor = topBarColor,
        paintFallbackBackground = handleEndInsetsOnly
    ) {
        if (layoutInfo.useCompactTopBar) {
            SmallTopAppBar(
                title = title,
                modifier = innerInsetsModifier,
                color = innerBarColor,
                titleColor = titleColor,
                subtitle = subtitle,
                subtitleColor = subtitleColor,
                navigationIcon = navigationIcon,
                actions = actions,
                scrollBehavior = scrollBehavior,
                defaultWindowInsetsPadding = effectiveDefaultInsets,
                titlePadding = titlePadding,
                navigationIconPadding = navigationIconPadding,
                actionIconPadding = actionIconPadding,
                bottomContent = bottomContent
            )
        } else {
            TopAppBar(
                title = title,
                modifier = innerInsetsModifier,
                color = innerBarColor,
                titleColor = titleColor,
                largeTitle = largeTitle,
                largeTitleColor = largeTitleColor,
                subtitle = subtitle,
                subtitleColor = subtitleColor,
                navigationIcon = navigationIcon,
                actions = actions,
                scrollBehavior = scrollBehavior,
                defaultWindowInsetsPadding = effectiveDefaultInsets,
                titlePadding = titlePadding,
                navigationIconPadding = navigationIconPadding,
                actionIconPadding = actionIconPadding,
                bottomContent = bottomContent
            )
        }
    }
}

/**
 * A [SmallTopAppBar] with blur effect.
 */
@Composable
fun MiuixBlurSmallTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    titleColor: Color = MiuixTheme.colorScheme.onSurface,
    subtitle: String = "",
    subtitleColor: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: ScrollBehavior? = null,
    defaultWindowInsetsPadding: Boolean = true,
    titlePadding: Dp = TopAppBarDefaults.TitlePadding,
    navigationIconPadding: Dp = TopAppBarDefaults.NavigationIconPadding,
    actionIconPadding: Dp = TopAppBarDefaults.ActionIconPadding,
    bottomContent: @Composable () -> Unit = {},
) {
    val backdrop = LocalMiuixBlurBackdrop.current
    val blurEnabled = LocalMiuixBlurEnabled.current
    val hasStartRail = LocalAdaptiveHasStartRail.current
    val topBarColor = if (color == Color.Unspecified) neutralMiuixTopBarColor() else color
    val shouldUseBlur = blurEnabled && backdrop != null
    val handleEndInsetsOnly = hasStartRail && defaultWindowInsetsPadding
    val innerInsetsModifier = if (handleEndInsetsOnly) {
        Modifier.windowInsetsPadding(
            WindowInsets.displayCutout.only(WindowInsetsSides.End)
                .union(WindowInsets.navigationBars.only(WindowInsetsSides.End))
        )
    } else {
        Modifier
    }
    val innerBarColor = if (shouldUseBlur || handleEndInsetsOnly) Color.Transparent else topBarColor
    val effectiveDefaultInsets = defaultWindowInsetsPadding && !hasStartRail
    val useSoftGlass = isMiuixSoftGlassEnabled() && backdrop != null && isRuntimeShaderSupported()
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val glassStyle = remember(isDark) { GlassDefaults.style(isDark) }
    val railTitleAlpha = LocalMiuixGlassRailTitleAlpha.current
    val railCenterObstructionStart = LocalMiuixGlassRailCenterObstructionStart.current()

    if (useSoftGlass) {
        GlassTopAppBar(
            title = title,
            modifier = modifier,
            contentModifier = innerInsetsModifier,
            expandable = false,
            progressiveBlur = true,
            backdrop = backdrop,
            largeTitle = title,
            subtitle = subtitle,
            scrollBehavior = scrollBehavior,
            bandBrush = remember(topBarColor) { GlassTopAppBarDefaults.bandBrush(topBarColor) },
            style = glassStyle,
            defaultWindowInsetsPadding = effectiveDefaultInsets,
            titleAlpha = { railTitleAlpha() * titleColor.alpha },
            centerObstructionStart = railCenterObstructionStart,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
        return
    }

    DemoBlurredTopBar(
        modifier = modifier,
        backdrop = backdrop,
        blurEnabled = shouldUseBlur,
        surfaceColor = topBarColor,
        paintFallbackBackground = handleEndInsetsOnly
    ) {
        SmallTopAppBar(
            title = title,
            modifier = innerInsetsModifier,
            color = innerBarColor,
            titleColor = titleColor,
            subtitle = subtitle,
            subtitleColor = subtitleColor,
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
            defaultWindowInsetsPadding = effectiveDefaultInsets,
            titlePadding = titlePadding,
            navigationIconPadding = navigationIconPadding,
            actionIconPadding = actionIconPadding,
            bottomContent = bottomContent
        )
    }
}

@Composable
private fun DemoBlurredTopBar(
    modifier: Modifier = Modifier,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    blurEnabled: Boolean,
    surfaceColor: Color,
    paintFallbackBackground: Boolean = false,
    content: @Composable () -> Unit,
) {
    val blurModifier = if (blurEnabled && backdrop != null) {
        Modifier.textureBlur(
            backdrop = backdrop,
            shape = RectangleShape,
            blurRadius = 25f,
            colors = BlurColors(
                blendColors = listOf(
                    BlendColorEntry(color = surfaceColor.copy(alpha = 0.8f))
                )
            )
        )
    } else if (paintFallbackBackground) {
        Modifier.background(surfaceColor)
    } else {
        Modifier
    }

    Box(modifier = modifier.then(blurModifier)) {
        content()
    }
}


