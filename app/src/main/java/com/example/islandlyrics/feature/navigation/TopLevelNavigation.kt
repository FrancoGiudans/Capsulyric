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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted as MaterialFormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted as MaterialFormatListBulletedOutlined
import androidx.compose.material.icons.filled.Home as MaterialHome
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings as MaterialSettings
import androidx.compose.material.icons.outlined.Home as MaterialHomeOutlined
import androidx.compose.material.icons.outlined.Settings as MaterialSettingsOutlined
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider as Material3VerticalDivider
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.islandlyrics.R
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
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
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailDefaults
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.runtimeShaderEffect
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

enum class TopLevelDestination(
    val labelRes: Int,
    val materialIcon: ImageVector,
    val unselectedMaterialIcon: ImageVector,
) {
    HOME(R.string.tab_home, Icons.Filled.MaterialHome, Icons.Outlined.MaterialHomeOutlined),
    PARSER_RULES(
        R.string.tab_rules,
        Icons.AutoMirrored.Filled.MaterialFormatListBulleted,
        Icons.AutoMirrored.Outlined.MaterialFormatListBulletedOutlined,
    ),
    SETTINGS(R.string.tab_settings, Icons.Filled.MaterialSettings, Icons.Outlined.MaterialSettingsOutlined),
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialTopLevelNavigationBar(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
) {
    val blurEnabled = LocalMaterialBlurEnabled.current
    val blurRadius = LocalMaterialBlurRadius.current
    val navShape = CircleShape
    val navColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val navFallbackColor = navColor.copy(alpha = if (blurEnabled) 0.82f else 1f)
    val navTint = navColor.copy(alpha = 0.46f)
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val effectsColorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val effectsAlphaSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Box(
        modifier = Modifier
            .widthIn(min = 240.dp, max = 340.dp)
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
                .height(64.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .selectableGroup(),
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
                    animationSpec = effectsColorSpec,
                    label = "navItemTint"
                )
                val itemBackground by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = effectsColorSpec,
                    label = "navItemBackground"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(itemBackground)
                        .animateContentSize(animationSpec = spatialSpec)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onNavigate(destination) },
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (selected) destination.materialIcon else destination.unselectedMaterialIcon,
                            contentDescription = label,
                            tint = itemTint
                        )
                        AnimatedVisibility(
                            visible = selected,
                            enter = fadeIn(effectsAlphaSpec) + expandHorizontally(
                                animationSpec = spatialSpec,
                                expandFrom = Alignment.Start
                            ),
                            exit = fadeOut(effectsAlphaSpec) + shrinkHorizontally(
                                animationSpec = spatialSpec,
                                shrinkTowards = Alignment.Start
                            )
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(start = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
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

// Keep a little travel past each end, but never select a destination outside the bar.
internal class LiquidNavigationDrag(val startIndex: Int, private val lastIndex: Int) {
    var position by mutableFloatStateOf(startIndex.toFloat())
        private set
    val index: Int get() = position.roundToInt().coerceIn(0, lastIndex)

    fun move(deltaInTabs: Float, rtl: Boolean): Int? {
        val previous = index
        position = (position + if (rtl) -deltaInTabs else deltaInTabs).coerceIn(-0.35f, lastIndex + 0.35f)
        return index.takeIf { it != previous }
    }

    fun cancel(): Int? = startIndex.takeIf { it != index }
}

internal fun liquidGlassElasticPosition(position: Float, lastIndex: Int): Float {
    val clamped = position.coerceIn(0f, lastIndex.toFloat())
    val overflow = position - clamped
    return clamped + overflow / (1f + abs(overflow) * 2f)
}

@Composable
fun MiuixTopLevelLiquidGlassNavigationBar(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    backdrop: Backdrop?,
) {
    val destinations = TopLevelDestination.entries
    val selectedIndex by rememberUpdatedState(currentDestination.ordinal)
    val navigate by rememberUpdatedState(onNavigate)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var drag by remember { mutableStateOf<LiquidNavigationDrag?>(null) }
    val position by animateFloatAsState(
        targetValue = drag?.position ?: selectedIndex.toFloat(),
        animationSpec = if (drag != null) spring(stiffness = 1000f, visibilityThreshold = 0.001f)
            else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "liquidTabPosition",
    )
    val pressure by animateFloatAsState(
        targetValue = if (pressed || drag != null) 1f else 0f,
        animationSpec = spring(stiffness = 1000f),
        label = "liquidPress",
    )
    val pull by animateFloatAsState(
        targetValue = drag?.let { (it.position - it.startIndex) / destinations.size } ?: 0f,
        animationSpec = spring(stiffness = 300f),
        label = "liquidPanelPull",
    )
    val colors = MiuixTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val glass = backdrop != null && isRuntimeShaderSupported()
    val panelShape = remember { GlassShape(32.dp) }
    val panelStyle = remember(isDark) {
        val base = GlassDefaults.style(isDark)
        base.copy(blur = base.blur.copy(small = 2f * GlassDefaults.SourceDensity))
    }
    val tabs = rememberLayerBackdrop()
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val width = (maxWidth * 0.76f).coerceIn(280.dp, 360.dp).coerceAtMost(maxWidth)
        val tabWidth = ((width - 8.dp) / destinations.size).coerceAtLeast(1.dp)
        val tabPx = with(LocalDensity.current) { tabWidth.toPx() }
        Box(
            modifier = Modifier
                .width(width)
                .height(64.dp)
                .pointerInput(tabPx, rtl) {
                    try {
                        detectHorizontalDragGestures(
                            onDragStart = { drag = LiquidNavigationDrag(selectedIndex, destinations.lastIndex) },
                            onDragEnd = { drag = null },
                            onDragCancel = {
                                drag?.cancel()?.let { navigate(destinations[it]) }
                                drag = null
                            },
                        ) { change, delta ->
                            change.consume()
                            drag?.move(delta / tabPx, rtl)?.let { navigate(destinations[it]) }
                        }
                    } finally {
                        drag = null
                    }
                }
                .graphicsLayer {
                    translationX = 4.dp.toPx() * pull * (2f - abs(pull)) * if (rtl) -1f else 1f
                    scaleX = 1f + 16.dp.toPx() / size.width.coerceAtLeast(1f) * pressure
                    scaleY = scaleX
                },
        ) {
            // Record the panel and its labels once. The lens is a sibling, outside its own source.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .then(if (glass) Modifier.layerBackdrop(tabs) else Modifier)
                    .glassPanel(
                        backdrop = backdrop,
                        shape = panelShape,
                        style = panelStyle,
                        stroke = GlassEdgeStrokes.forTheme(isDark),
                        shadow = GlassShadows.Float,
                        shading = true,
                        fallback = Modifier.clip(panelShape).background(colors.surfaceContainer),
                    )
                    .padding(horizontal = 4.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { destination ->
                    val selected = destination == currentDestination
                    val tint by animateColorAsState(
                        if (selected) colors.primary else colors.onSurfaceVariantActions,
                        label = "liquidTabTint",
                    )
                    val scale by animateFloatAsState(
                        if (selected) 1.06f else 1f,
                        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
                        label = "liquidTabScale",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                interactionSource = interaction,
                                indication = null,
                                onClick = { navigate(destination) },
                            )
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            },
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MiuixIcon(
                            imageVector = destination.miuixIcon(selected),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(24.dp),
                        )
                        MiuixText(
                            text = stringResource(destination.labelRes),
                            color = tint,
                            style = MiuixTheme.textStyles.footnote1.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val active by remember { derivedStateOf { pressure > 0.001f } }
            val indicator = RoundedCornerShape(26.dp)
            val lensLayer: GraphicsLayerScope.() -> Unit = {
                val stretch = abs((drag?.position ?: position) - position).coerceAtMost(1f)
                scaleX = 1f + pressure * (0.16f + 0.06f * abs(pull) + 0.08f * stretch)
                scaleY = 1f + pressure * (0.12f - 0.04f * stretch)
                shadowElevation = 6.dp.toPx() * pressure
                shape = indicator
                clip = true
            }
            val tint = colors.onSurface
            Box(
                modifier = Modifier
                    .padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .offset {
                        IntOffset((liquidGlassElasticPosition(position, destinations.lastIndex) * tabPx).roundToInt(), 0)
                    }
                    .then(
                        if (glass && active) Modifier.drawBackdrop(
                            backdrop = tabs,
                            shape = { indicator },
                            layerBlock = lensLayer,
                            effects = {
                                val bounds = size
                                runtimeShaderEffect("CapsulyricLiquidLens", LiquidLensShader, "tabs") {
                                    setFloatUniform("bounds", bounds.width, bounds.height)
                                    setFloatUniform("pressure", pressure)
                                }
                            },
                        ) else Modifier.graphicsLayer(lensLayer)
                    )
                    .drawBehind { drawRect(tint, alpha = if (glass) 0.1f - 0.07f * pressure else 0.1f) }
            )
        }
    }
}

// Full-resolution, unblurred tab capture. Bend inward at the rim so an expanded lens at
// either end of the bar stays inside its source. Separate RGB samples only near the edge.
private const val LiquidLensShader = """
    uniform shader tabs;
    uniform float2 bounds;
    uniform float pressure;

    half4 main(float2 p) {
        float2 center = bounds * 0.5;
        float2 local = p - center;
        float radius = min(center.x, center.y) * 0.93;
        float2 axis = center - radius;
        float2 radial = local - clamp(local, -axis, axis);
        float d = length(radial);
        float2 normal = radial / max(d, 0.001);
        float edge = smoothstep(0.53, 1.0, d / radius);
        float2 bend = normal * radius * edge * pressure;
        float2 uv = p - local * (0.16 * pressure) - bend * 0.32;
        float2 split = bend * 0.035;
        float4 color = tabs.eval(uv);
        color.r = tabs.eval(uv + split).r;
        color.b = tabs.eval(uv - split).b;
        float rim = smoothstep(0.89, 1.0, d / radius);
        float light = abs(dot(normal, float2(0.55, 0.835)));
        color.rgb *= 1.0 - 0.12 * edge * pressure;
        color.rgb += (0.12 + 0.52 * light) * rim * pressure * color.a;
        return half4(clamp(color.rgb, 0.0, color.a), color.a);
    }
"""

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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialTopLevelNavigationRail(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    expandable: Boolean = false,
    expanded: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val railColor = MaterialTheme.colorScheme.surfaceContainerLow
    val railInsets = WindowInsets.systemBars
        .only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
    val railState = rememberWideNavigationRailState(
        initialValue = if (expanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed
    )
    LaunchedEffect(expanded) {
        if (expanded) railState.expand() else railState.collapse()
    }

    Row(modifier = modifier.fillMaxHeight()) {
        WideNavigationRail(
            state = railState,
            colors = WideNavigationRailDefaults.colors(containerColor = railColor),
            windowInsets = railInsets,
            arrangement = Arrangement.Center,
            header = if (expandable) {
                {
                    val isExpanded = railState.targetValue == WideNavigationRailValue.Expanded
                    IconButton(
                        onClick = {
                            scope.launch {
                                if (isExpanded) railState.collapse() else railState.expand()
                            }
                        },
                        modifier = Modifier.padding(start = 16.dp),
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Filled.Menu,
                            contentDescription = null,
                        )
                    }
                }
            } else {
                null
            },
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentDestination == destination
                val label = stringResource(destination.labelRes)
                WideNavigationRailItem(
                    railExpanded = railState.targetValue == WideNavigationRailValue.Expanded,
                    selected = selected,
                    onClick = { onNavigate(destination) },
                    icon = {
                        Icon(
                            imageVector = if (selected) destination.materialIcon else destination.unselectedMaterialIcon,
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
        }
        Material3VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}
