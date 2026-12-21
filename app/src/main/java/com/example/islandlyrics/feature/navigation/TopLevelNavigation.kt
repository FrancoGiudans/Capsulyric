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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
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

// All positions are in logical tab units, with zero at the first tab's centre.
internal class LiquidNavigationDrag(
    private val down: Float,
    private val lastIndex: Int,
    private val slop: Float,
    visiblePosition: Float,
    private val startIndex: Int,
) {
    private val pressedIndex = down.roundToInt().coerceIn(0, lastIndex)
    private val anchor = if (abs(down - visiblePosition) < 0.5f) visiblePosition else pressedIndex.toFloat()
    private var page = startIndex
    var position = anchor
        private set
    var moved = false
        private set
    var active by mutableStateOf(true)
        private set
    private var releaseVelocity = 0f

    fun moveTo(pointer: Float): Int? {
        val delta = pointer - down
        if (!moved && abs(delta) < slop) return null
        moved = true
        // Preserve the grab offset in both directions, even across a page change.
        position = (anchor + delta).coerceIn(-1f, lastIndex + 1f)
        val next = position.roundToInt().coerceIn(0, lastIndex)
        if (page == next) return null
        page = next
        return next
    }

    // A horizontal drag already navigated on its last move. Only a tap needs a click.
    fun release(velocity: Float, insideBar: Boolean): Int? {
        active = false
        releaseVelocity = if (moved) liquidReleaseVelocity(velocity, page - position) else 0f
        return pressedIndex.takeIf { insideBar && !moved && it != startIndex }
    }

    fun takeReleaseVelocity(): Float = releaseVelocity.also { releaseVelocity = 0f }

    fun cancel(): Int? {
        active = false
        return startIndex.takeIf { it != page }
    }
}

internal fun liquidGlassElasticPosition(position: Float, lastIndex: Int, tabWidthDp: Float): Float {
    val limit = 11f / tabWidthDp
    val clamped = position.coerceIn(0f, lastIndex.toFloat())
    val overflow = position - clamped
    return clamped + overflow / (1f + abs(overflow) / limit)
}

internal fun liquidBarWidthDp(available: Float): Float {
    // Reserve room for the expanded cap, elastic travel and the panel following it.
    val margin = minOf(33f, available * 0.115f)
    return (available * 0.70f).coerceIn(272f, 360f).coerceAtMost(available - 2f * margin)
}

// Velocity is measured in tabs per second, independent of screen density and refresh rate.
internal fun liquidLensStretch(velocity: Float): Float {
    val speed = abs(velocity) / 8f
    return speed / (1f + speed)
}

internal fun liquidReleaseVelocity(velocity: Float, distance: Float): Float {
    // Preserve momentum towards the selected tab. A reversal or cancellation must not
    // carry the lens farther away from its new target.
    if (velocity * distance <= 0f) return 0f
    val limit = (abs(distance) * 28f).coerceAtMost(10f)
    return velocity.coerceIn(-limit, limit)
}

internal fun liquidTabPosition(x: Float, width: Float, tabWidth: Float, count: Int, rtl: Boolean): Float {
    val fromCenter = (x - width / 2f) / tabWidth
    return (count - 1) / 2f + if (rtl) -fromCenter else fromCenter
}

// Use the page's bounds, not the capsule's. Outside the panel the lens still sees the page.
// A separate tint pass affects only the glyphs in the lens, leaving the actual tabs unchanged.
private class LiquidLensBackdrop(
    private val page: Backdrop,
    private val panel: Backdrop,
    private val tabs: Backdrop,
    accent: Color,
) : Backdrop by page {
    private val tint = Paint().apply { colorFilter = ColorFilter.tint(accent) }

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {
        with(page) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
        with(panel) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
        val canvas = drawContext.canvas
        canvas.saveLayer(Rect(Offset.Zero, size), tint)
        try {
            with(tabs) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
        } finally {
            canvas.restore()
        }
    }
}

@Composable
fun MiuixTopLevelLiquidGlassNavigationBar(
    currentDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    onDragNavigate: (TopLevelDestination) -> Unit,
    backdrop: Backdrop?,
) {
    val destinations = TopLevelDestination.entries
    val navigate by rememberUpdatedState(onNavigate)
    val navigateDuringDrag by rememberUpdatedState(onDragNavigate)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var drag by remember { mutableStateOf<LiquidNavigationDrag?>(null) }
    val touching = drag?.active == true
    val selectedIndex by rememberUpdatedState(currentDestination.ordinal)
    var position by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    // Only the deformation follows a spring during direct manipulation. The lens centre
    // uses the pointer coordinate immediately, including when the pager reverses.
    var stretch by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val trail = Animatable(position)
        snapshotFlow { position }.collect { x ->
            launch {
                // Velocity alone isn't observable. Keep relaxing the lens while the finger rests.
                trail.animateTo(x, spring(0.86f, 1450f, 0.001f)) {
                    stretch = liquidLensStretch(velocity)
                }
                stretch = 0f
            }
        }
    }
    val gesture = drag
    LaunchedEffect(gesture, touching, currentDestination) {
        if (touching) return@LaunchedEffect
        val velocity = gesture?.takeReleaseVelocity() ?: 0f
        val target = currentDestination.ordinal.toFloat()
        if (position == target) return@LaunchedEffect
        animate(
            initialValue = position,
            targetValue = target,
            initialVelocity = velocity,
            animationSpec = spring(0.78f, 690f, 0.001f),
        ) { value, _ ->
            // A new down can arrive before this effect is cancelled by recomposition.
            if (drag === gesture) position = value
        }
    }
    val pressure by animateFloatAsState(
        targetValue = if (touching) 1f else 0f,
        animationSpec = if (touching) spring(0.78f, 1250f) else spring(0.86f, 620f),
        label = "liquidPress",
    )
    val active by remember { derivedStateOf { pressure > 0.002f } }
    val colors = MiuixTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val glass = backdrop != null && isRuntimeShaderSupported()
    val panelShape = remember { GlassShape(34.dp) }
    val panelStyle = remember(isDark) {
        val base = GlassDefaults.style(isDark)
        val unit = GlassDefaults.SourceDensity
        base.copy(
            edge = base.edge.copy(width = 6f * unit, thickness = 10f * unit, reflectOffset = 12f * unit),
            reflect = base.reflect.copy(strength = 0.12f),
            refract = base.refract.copy(ior = 1.42f),
            blur = base.blur.copy(small = 4f * unit, big = 25f * unit),
        )
    }
    val panel = if (glass) rememberLayerBackdrop() else null
    val tabs = if (glass) rememberLayerBackdrop() else null
    // The lens uses glyph alpha as its tint mask. Bake the neutral shade into RGB
    // so only the antialiased edges attenuate the accent during a drag.
    val inactiveTint = colors.onSurface.copy(alpha = if (isDark) 0.72f else 0.62f)
        .compositeOver(colors.surfaceContainer.copy(alpha = 1f))
    val lens = remember(backdrop, panel, tabs, colors.primary) {
        if (backdrop != null && panel != null && tabs != null) {
            LiquidLensBackdrop(backdrop, panel, tabs, colors.primary)
        } else null
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val width = liquidBarWidthDp(maxWidth.value).dp
        val tabWidth = ((width - 8.dp) / destinations.size).coerceAtLeast(1.dp)
        val tabPx = with(LocalDensity.current) { tabWidth.toPx() }
        val gutter = with(LocalDensity.current) { ((maxWidth - width) / 2).toPx() }
        val focusedIndex by remember {
            derivedStateOf { position.roundToInt().coerceIn(0, destinations.lastIndex) }
        }
        Box(
            modifier = Modifier
                .width(width)
                .height(64.dp)
                .pointerInput(tabPx, rtl) {
                    awaitEachGesture {
                        // Own touch on the initial pass. Child selectables still handle keyboard and accessibility.
                        val down = awaitFirstDown(pass = PointerEventPass.Initial)
                        val barWidth = size.width.toFloat()
                        fun logical(x: Float) = liquidTabPosition(x, barWidth, tabPx, destinations.size, rtl)
                        val touch = LiquidNavigationDrag(
                            logical(down.position.x), destinations.lastIndex,
                            viewConfiguration.touchSlop / tabPx, position, selectedIndex,
                        )
                        val tracker = VelocityTracker()
                        tracker.addPointerInputChange(down)
                        down.consume()
                        drag = touch
                        position = touch.position
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                // The initial hit owns this pointer, even far above or below the bar.
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) break
                                val up = change.changedToUp()
                                if (!change.pressed && !up) break
                                tracker.addPointerInputChange(change)
                                change.consume()
                                val page = touch.moveTo(logical(change.position.x))
                                position = touch.position
                                if (page != null) navigateDuringDrag(destinations[page])
                                if (up) {
                                    val speed = if (touch.moved) tracker.calculateVelocity().x / tabPx else 0f
                                    val tap = touch.release(
                                        velocity = if (rtl) -speed else speed,
                                        insideBar = change.position.x in 0f..barWidth &&
                                            change.position.y in 0f..size.height.toFloat(),
                                    )
                                    if (tap != null) navigate(destinations[tap])
                                    break
                                }
                            }
                        } finally {
                            if (touch.active) touch.cancel()?.let { navigateDuringDrag(destinations[it]) }
                        }
                    }
                }
                .layout { measurable, constraints ->
                    // Keep hit testing in the original coordinate space. Grow the actual
                    // captures together so the refracted glyphs stay registered with the row.
                    val lift = pressure.coerceIn(0f, 1f)
                    val x = position
                    val edge = x - x.coerceIn(0f, destinations.lastIndex.toFloat())
                    val pull = edge / (0.35f + abs(edge))
                    val extra = minOf(gutter, (3.dp.toPx() + 3.dp.toPx() * abs(pull)) * lift)
                    val w = constraints.maxWidth + 2 * extra.roundToInt()
                    val h = constraints.maxHeight + (4.dp.toPx() * lift).roundToInt()
                    val bar = measurable.measure(Constraints.fixed(w, h))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val dx = minOf(gutter - extra, 5.dp.toPx()) * pull
                        bar.placeRelative((dx - extra).roundToInt(), -(5.dp.toPx() * lift).roundToInt())
                    }
                },
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .then(if (panel != null) Modifier.layerBackdrop(panel) else Modifier)
                    .glassPanel(
                        backdrop = backdrop,
                        shape = panelShape,
                        style = panelStyle,
                        stroke = GlassEdgeStrokes.forTheme(isDark),
                        shadow = GlassShadows.Float,
                        // A transparent panel over pure black leaves no contrast for the resting pill.
                        shading = isDark,
                        fallback = Modifier.clip(panelShape).background(colors.surfaceContainer),
                    )
            )
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (tabs != null) Modifier.layerBackdrop(tabs) else Modifier)
                    .padding(horizontal = 4.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                destinations.forEach { destination ->
                    val selected = destination == currentDestination
                    val focused = touching && destination.ordinal == focusedIndex
                    val highlighted = if (touching) !glass && focused else selected
                    val iconScale by animateFloatAsState(
                        targetValue = if (focused) 1.07f else 1f,
                        animationSpec = spring(0.78f, 980f),
                        label = "liquidIconScale",
                    )
                    val tint by animateColorAsState(
                        if (highlighted) colors.primary else inactiveTint,
                        label = "liquidTabTint",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                interactionSource = null,
                                indication = null,
                                onClick = { navigate(destination) },
                            ),
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MiuixIcon(
                            imageVector = destination.miuixIcon(highlighted),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(24.dp).graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                        )
                        MiuixText(
                            text = stringResource(destination.labelRes),
                            color = tint,
                            style = MiuixTheme.textStyles.footnote1.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val restingTint = if (isDark) Color.Black.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.075f)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        // The lens flattens in motion, then regains depth as it slows down.
                        val lift = pressure.coerceIn(0f, 1f)
                        val center = liquidGlassElasticPosition(position, destinations.lastIndex, tabWidth.value)
                        val pitch = (constraints.maxWidth - 8.dp.toPx()) / destinations.size
                        val w = (pitch * (1f + lift * (0.19f + 0.18f * stretch))).roundToInt().coerceAtLeast(1)
                        val h = (56f + lift * (23f - 13f * stretch)).dp.roundToPx()
                        val child = measurable.measure(Constraints.fixed(w, h))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            val mid = constraints.maxWidth / 2f + (center - destinations.lastIndex / 2f) * pitch
                            child.placeRelative((mid - w / 2f).roundToInt(), (constraints.maxHeight - h) / 2)
                        }
                    }
                    .graphicsLayer {
                        shadowElevation = 1.25.dp.toPx() * pressure.coerceIn(0f, 1f)
                        shape = CircleShape
                        clip = true
                    }
                    .then(
                        if (lens != null && active) Modifier.drawBackdrop(
                            backdrop = lens,
                            shape = { CircleShape },
                            effects = {
                                val bounds = size
                                runtimeShaderEffect("CapsulyricLiquidLens", LiquidLensShader, "tabs") {
                                    setFloatUniform("bounds", bounds.width, bounds.height)
                                    setFloatUniform("pressure", pressure.coerceIn(0f, 1f))
                                    val side = position - destinations.lastIndex / 2f
                                    setFloatUniform("side", (if (rtl) -side else side).coerceIn(-1f, 1f))
                                }
                            },
                        ) else Modifier
                    )
                    .drawBehind {
                        val fade = if (lens != null) 1f - pressure.coerceIn(0f, 1f) else 1f
                        drawRect(restingTint.copy(alpha = restingTint.alpha * fade))
                    }
            )
        }
    }
}

// All ray distances are relative to the measured capsule radius. The front of the
// lens magnifies gently. Its steep sides stretch glyphs and expose the page at the rim.
private const val LiquidLensShader = """
    uniform shader tabs;
    uniform float2 bounds;
    uniform float pressure;
    uniform float side;

    half4 main(float2 p) {
        float2 center = bounds * 0.5;
        float2 local = p - center;
        float radius = max(1.0, min(center.x, center.y));
        float2 axis = center - radius;
        float2 radial = local - clamp(local, -axis, axis);
        float d = length(radial);
        float2 normal = radial / max(d, 0.001);
        float r = clamp(d / radius, 0.0, 1.0);

        // Snell's law for an air/glass interface. Project the refracted ray onto
        // the captured layers, with a steeper incidence near the rounded ends.
        float eta = 1.0 / 1.48;
        float slope = 0.995 * smoothstep(0.48, 1.0, r);
        float cosIn = sqrt(1.0 - slope * slope);
        float cosOut = sqrt(1.0 - eta * eta * slope * slope);
        float bend = slope * (cosOut - eta * cosIn);
        float2 offset = local * 0.145 + normal * radius * (0.26 * bend);

        // Where the lens crosses the panel, turn the ray back out through its
        // lower edge. The centre-facing side still bends the neighbouring icon.
        // Blend the two normal components continuously across the corner.
        float outer = max(0.0, side * normal.x);
        float exposed = outer * outer + normal.y * normal.y;
        float wrap = exposed * smoothstep(0.66, 0.98, r);
        float2 uv = p - pressure * mix(offset, -normal * (radius - d) * 0.78, wrap);
        float2 split = normal * radius * (0.071 * bend * pressure);
        float2 lo = float2(0.5);
        float2 hi = bounds - lo;
        uv = clamp(uv, lo, hi);
        float4 color = tabs.eval(uv);
        // Retain the base pigment even when a narrow glyph crosses just one channel.
        color.r = mix(color.r, tabs.eval(clamp(uv + split, lo, hi)).r, 0.48);
        color.b = mix(color.b, tabs.eval(clamp(uv - split, lo, hi)).b, 0.48);

        float rim = smoothstep(0.962, 1.0, r);
        float light = dot(normal, float2(-0.42, -0.907));
        float glint = pow(max(light, 0.0), 9.0) + 0.62 * pow(max(-light, 0.0), 12.0);
        color.rgb *= 1.0 - pressure * (0.12 * bend + 0.22 * rim);
        color.rgb += (0.025 + 0.37 * glint) * rim * pressure * color.a;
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
