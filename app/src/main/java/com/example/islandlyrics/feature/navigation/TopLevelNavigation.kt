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

package com.example.islandlyrics.feature.navigation

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted as MaterialFormatListBulleted
import androidx.compose.material.icons.filled.Home as MaterialHome
import androidx.compose.material.icons.filled.Settings as MaterialSettings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail as Material3NavigationRail
import androidx.compose.material3.NavigationRailItem as Material3NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider as Material3VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.main.MainActivity
import com.example.islandlyrics.feature.parserrule.ParserRuleActivity
import com.example.islandlyrics.feature.settings.SettingsActivity
import com.example.islandlyrics.ui.material.blur.LocalMaterialBlurEnabled
import com.example.islandlyrics.ui.material.blur.LocalMaterialBlurRadius
import com.example.islandlyrics.ui.material.blur.materialBlurPanel
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurBackdrop
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurEnabled
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurEdgeSize
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurNavigationBar
import com.example.islandlyrics.ui.miuix.blur.miuixBlurEdgeStroke
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailDefaults
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

enum class TopLevelDestination(
    val labelRes: Int,
    val materialIcon: ImageVector,
) {
    HOME(R.string.tab_home, Icons.Filled.MaterialHome),
    PARSER_RULES(R.string.tab_rules, Icons.AutoMirrored.Filled.MaterialFormatListBulleted),
    SETTINGS(R.string.tab_settings, Icons.Filled.MaterialSettings),
}

private object MiuixNavIcons {
    val HomeRegular by lazy { MiuixIcons.Symbol.HomeScreen.toImageVector(weight = SymbolWeights.Regular) }
    val HomeDemibold by lazy { MiuixIcons.Symbol.HomeScreen.toImageVector(weight = SymbolWeights.Demibold) }
    val FileRegular by lazy { MiuixIcons.Symbol.File.toImageVector(weight = SymbolWeights.Regular) }
    val FileDemibold by lazy { MiuixIcons.Symbol.File.toImageVector(weight = SymbolWeights.Demibold) }
    val SettingsRegular by lazy { MiuixIcons.Symbol.Settings.toImageVector(weight = SymbolWeights.Regular) }
    val SettingsDemibold by lazy { MiuixIcons.Symbol.Settings.toImageVector(weight = SymbolWeights.Demibold) }
}

private fun TopLevelDestination.miuixIcon(selected: Boolean): ImageVector {
    return when (this) {
        TopLevelDestination.HOME -> if (selected) MiuixNavIcons.HomeDemibold else MiuixNavIcons.HomeRegular
        TopLevelDestination.PARSER_RULES -> if (selected) MiuixNavIcons.FileDemibold else MiuixNavIcons.FileRegular
        TopLevelDestination.SETTINGS -> if (selected) MiuixNavIcons.SettingsDemibold else MiuixNavIcons.SettingsRegular
    }
}

fun Context.createTopLevelIntent(destination: TopLevelDestination): Intent {
    val target = when (destination) {
        TopLevelDestination.HOME -> MainActivity::class.java
        TopLevelDestination.PARSER_RULES -> ParserRuleActivity::class.java
        TopLevelDestination.SETTINGS -> SettingsActivity::class.java
    }
    return Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

fun Activity.navigateToTopLevel(destination: TopLevelDestination) {
    startActivity(createTopLevelIntent(destination))
}

@Composable
fun MaterialTopLevelNavigationBar(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
) {
    val blurEnabled = LocalMaterialBlurEnabled.current
    val blurRadius = LocalMaterialBlurRadius.current
    val navShape = RoundedCornerShape(26.dp)
    val navColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val navFallbackColor = navColor.copy(alpha = if (blurEnabled) 0.82f else 1f)
    val navTint = navColor.copy(alpha = 0.46f)

    Box(
        modifier = Modifier
            .width(300.dp)
            .shadow(elevation = 6.dp, shape = navShape, clip = false)
            .clip(navShape)
            .background(navFallbackColor)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .materialBlurPanel(
                    shape = navShape,
                    radius = blurRadius,
                    tint = navTint,
                    backgroundColor = Color.Transparent,
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentDestination == destination
                val label = stringResource(destination.labelRes)
                val itemTint by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "navItemTint"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.secondaryContainer
                            else Color.Transparent
                        )
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                        .clickable { onNavigate(destination) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = destination.materialIcon,
                            contentDescription = label,
                            tint = itemTint
                        )
                        AnimatedVisibility(
                            visible = selected,
                            enter = fadeIn() + expandHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                expandFrom = Alignment.Start
                            ),
                            exit = fadeOut() + shrinkHorizontally(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                shrinkTowards = Alignment.Start
                            )
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(start = 8.dp),
                                color = itemTint,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MiuixTopLevelFloatingNavigationBar(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
) {
    val backdrop = LocalMiuixBlurBackdrop.current
    val blurEnabled = LocalMiuixBlurEnabled.current
    val shouldUseBlur = blurEnabled && backdrop != null
    val navShape = RoundedCornerShape(28.dp)
    val navColor = MiuixTheme.colorScheme.surfaceContainer
    val isDark = navColor.luminance() < 0.5f
    val floatingStroke = miuixBlurEdgeStroke(navColor, MiuixBlurEdgeSize.MIDDLE)
    val navModifier = if (shouldUseBlur) {
        Modifier
            .textureBlur(
                backdrop = backdrop,
                shape = navShape,
                blurRadius = 25f,
                colors = BlurColors(
                    blendColors = listOf(
                        BlendColorEntry(color = navColor.copy(alpha = 0.6f))
                    )
                ),
            )
            .let { if (floatingStroke != null) it.edgeStroke(shape = navShape, stroke = floatingStroke) else it }
    } else {
        Modifier
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val barWidth = (maxWidth * 0.69f).coerceIn(240.dp, 360.dp)
        val totalHorizontalPadding = 24.dp
        val totalItemSpacing = 24.dp
        val itemWidth = (barWidth - totalHorizontalPadding - totalItemSpacing) / TopLevelDestination.entries.size

        FloatingNavigationBar(
            modifier = navModifier.width(barWidth),
            color = if (shouldUseBlur) Color.Transparent else navColor,
            cornerRadius = 28.dp,
            horizontalOutSidePadding = 24.dp,
            shadowElevation = 0.dp
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentDestination == destination
                FloatingNavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    icon = destination.miuixIcon(selected),
                    label = stringResource(destination.labelRes),
                    modifier = Modifier.width(itemWidth)
                )
            }
        }
    }
}

@Composable
fun MiuixTopLevelGlassNavigationBar(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    val destinations = TopLevelDestination.entries
    val selectedIndex = destinations.indexOf(currentDestination).coerceAtLeast(0)
    val items = destinations.map { destination ->
        GlassNavigationItem(
            icon = destination.miuixIcon(selected = destination == currentDestination),
            label = stringResource(destination.labelRes),
        )
    }
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val glassStyle = remember(isDark) { GlassDefaults.style(isDark) }
    GlassNavigationBar(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = { index ->
            destinations.getOrNull(index)?.let(onNavigate)
        },
        backdrop = backdrop,
        modifier = modifier
            .widthIn(max = 360.dp)
            .padding(horizontal = 24.dp),
        style = glassStyle,
        visible = visible,
    )
}

@Composable
fun MiuixTopLevelGlassNavigationRail(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    backdrop: Backdrop?,
    expandable: Boolean,
    expandedByDefault: Boolean,
    modifier: Modifier = Modifier,
    state: GlassNavigationRailState = rememberGlassNavigationRailState(initialExpanded = expandedByDefault),
) {
    val destinations = TopLevelDestination.entries
    val selectedIndex = destinations.indexOf(currentDestination).coerceAtLeast(0)
    val items = destinations.map { destination ->
        GlassNavigationItem(
            icon = destination.miuixIcon(selected = destination == currentDestination),
            label = stringResource(destination.labelRes),
        )
    }
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val glassStyle = remember(isDark) { GlassDefaults.style(isDark) }
    GlassNavigationRail(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = { index ->
            destinations.getOrNull(index)?.let(onNavigate)
        },
        backdrop = backdrop,
        modifier = modifier,
        state = state,
        showToggle = expandable,
        style = glassStyle,
    )
}

@Composable
fun MiuixTopLevelNavigationBar(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    MiuixBlurNavigationBar(
        modifier = modifier.fillMaxWidth(),
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = currentDestination == destination
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(destination) },
                icon = destination.miuixIcon(selected),
                label = stringResource(destination.labelRes)
            )
        }
    }
}

@Composable
fun MiuixTopLevelNavigationRail(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    expandable: Boolean,
    expandedByDefault: Boolean,
    modifier: Modifier = Modifier,
) {
    if (expandable) {
        val railState = rememberNavigationRailState(
            initialValue = if (expandedByDefault) NavigationRailValue.Expanded else NavigationRailValue.Collapsed,
        )
        LaunchedEffect(expandedByDefault) {
            if (expandedByDefault) railState.expand() else railState.collapse()
        }
        NavigationRail(
            state = railState,
            modifier = modifier,
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentDestination == destination
                NavigationRailItem(
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    icon = destination.miuixIcon(selected),
                    label = stringResource(destination.labelRes),
                )
            }
        }
    } else {
        NavigationRail(
            modifier = modifier,
            expanded = false,
            minWidth = 72.dp,
            expandedWidth = NavigationRailDefaults.ExpandedWidth,
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentDestination == destination
                NavigationRailItem(
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    icon = destination.miuixIcon(selected),
                    label = stringResource(destination.labelRes),
                )
            }
        }
    }
}

@Composable
fun MaterialTopLevelNavigationRail(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    expanded: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val railColor = MaterialTheme.colorScheme.surfaceContainerLow
    val railInsets = WindowInsets.systemBars
        .only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Start))

    Row(modifier = modifier.fillMaxHeight()) {
        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(212.dp)
                    .background(railColor)
                    .windowInsetsPadding(railInsets)
                    .padding(horizontal = 12.dp, vertical = 16.dp)
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TopLevelDestination.entries.forEach { destination ->
                    val selected = currentDestination == destination
                    val label = stringResource(destination.labelRes)
                    val containerColor = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        Color.Transparent
                    }
                    val contentColor = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(containerColor)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onNavigate(destination) },
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = destination.materialIcon,
                            contentDescription = null,
                            tint = contentColor,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = label,
                            color = contentColor,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            Material3NavigationRail(
                containerColor = railColor,
                windowInsets = railInsets,
            ) {
                Spacer(modifier = Modifier.weight(1f))
                TopLevelDestination.entries.forEach { destination ->
                    val selected = currentDestination == destination
                    val label = stringResource(destination.labelRes)
                    Material3NavigationRailItem(
                        selected = selected,
                        onClick = { onNavigate(destination) },
                        icon = {
                            Icon(
                                imageVector = destination.materialIcon,
                                contentDescription = label,
                            )
                        },
                        label = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
            }
        }
        Material3VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}
