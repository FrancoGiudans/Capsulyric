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

package com.example.islandlyrics.ui.theme.material

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import com.example.islandlyrics.ui.material.blur.LocalMaterialBlurEnabled
import com.example.islandlyrics.ui.material.blur.LocalMaterialBlurRadius
import com.example.islandlyrics.ui.material.blur.materialBlurPanel

// TopAppBar blends with the page background when the large title is expanded.
// When collapsed (scrolled), it picks up surfaceContainer for a subtle floating tint.
@Composable
fun neutralMaterialTopBarColors(): TopAppBarColors {
    val blurEnabled = LocalMaterialBlurEnabled.current
    return TopAppBarDefaults.topAppBarColors(
        containerColor = if (blurEnabled) Color.Transparent else MaterialTheme.colorScheme.background,
        scrolledContainerColor = if (blurEnabled) {
            Color.Transparent
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
    )
}

@Composable
fun materialPageContainerColor() = MaterialTheme.colorScheme.background

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun isMaterialTopBarScrolled(scrollBehavior: TopAppBarScrollBehavior?): Boolean {
    val isScrolled by remember(scrollBehavior) {
        derivedStateOf {
            val state = scrollBehavior?.state ?: return@derivedStateOf false
            state.overlappedFraction > 0.01f || state.collapsedFraction > 0.01f
        }
    }
    return isScrolled
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberMaterialTopBarContainerColor(scrollBehavior: TopAppBarScrollBehavior? = null): Color {
    val blurEnabled = LocalMaterialBlurEnabled.current
    val isScrolled = isMaterialTopBarScrolled(scrollBehavior)
    val animatedColor by animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.background
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "materialTopBarContainerColor",
    )
    return if (blurEnabled) Color.Transparent else animatedColor
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun transparentMaterialTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = Color.Transparent,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialBlurTopAppBar(
    title: @Composable () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val effectiveInsets = rememberMaterialTopBarInsets()
    if (bottomContent == null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .materialBlurPanel(
                    shape = RectangleShape,
                    radius = maxOf(LocalMaterialBlurRadius.current, 28.dp),
                    tint = Color.Transparent,
                )
        ) {
            TopAppBar(
                title = title,
                navigationIcon = navigationIcon ?: {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = actions,
                windowInsets = effectiveInsets,
                colors = neutralMaterialTopBarColors(),
                scrollBehavior = scrollBehavior,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        val unifiedContainerColor = rememberMaterialTopBarContainerColor(scrollBehavior)
        Column(
            modifier = modifier
                .fillMaxWidth()
                .materialBlurPanel(
                    shape = RectangleShape,
                    radius = maxOf(LocalMaterialBlurRadius.current, 28.dp),
                    tint = Color.Transparent,
                    backgroundColor = unifiedContainerColor,
                )
        ) {
            TopAppBar(
                title = title,
                navigationIcon = navigationIcon ?: {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = actions,
                windowInsets = effectiveInsets,
                colors = transparentMaterialTopBarColors(),
                scrollBehavior = scrollBehavior,
                modifier = Modifier.fillMaxWidth(),
            )
            bottomContent()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialBlurMediumTopAppBar(
    title: @Composable () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val effectiveInsets = rememberMaterialTopBarInsets()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .materialBlurPanel(
                shape = RectangleShape,
                radius = maxOf(LocalMaterialBlurRadius.current, 28.dp),
                tint = Color.Transparent,
            )
    ) {
        MediumFlexibleTopAppBar(
            title = title,
            subtitle = subtitle,
            navigationIcon = navigationIcon ?: {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            },
            actions = actions,
            windowInsets = effectiveInsets,
            colors = neutralMaterialTopBarColors(),
            scrollBehavior = scrollBehavior,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialBlurLargeTopAppBar(
    title: @Composable () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val effectiveInsets = rememberMaterialTopBarInsets()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .materialBlurPanel(
                shape = RectangleShape,
                radius = maxOf(LocalMaterialBlurRadius.current, 28.dp),
                tint = Color.Transparent,
            )
    ) {
        LargeFlexibleTopAppBar(
            title = title,
            subtitle = subtitle,
            navigationIcon = navigationIcon ?: {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            },
            actions = actions,
            windowInsets = effectiveInsets,
            colors = neutralMaterialTopBarColors(),
            scrollBehavior = scrollBehavior,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberMaterialTopBarInsets(): WindowInsets {
    val hasStartRail = LocalAdaptiveHasStartRail.current
    val baseInsets = TopAppBarDefaults.windowInsets.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
    )
    return if (hasStartRail) {
        baseInsets.exclude(
            WindowInsets.displayCutout.only(WindowInsetsSides.Start)
                .union(WindowInsets.navigationBars.only(WindowInsetsSides.Start))
        )
    } else {
        baseInsets
    }
}
