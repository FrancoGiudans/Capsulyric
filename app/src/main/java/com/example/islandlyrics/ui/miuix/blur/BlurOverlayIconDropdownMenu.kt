/*
 * This file is part of Capsulyric (IslandLyrics).
 * Portions of this file are derived from or based on compose-miuix-ui/miuix
 * (https://github.com/compose-miuix-ui/miuix), version 0.9.4.
 *
 * Original: Copyright 2025, compose-miuix-ui contributors
 * Original license: Apache License 2.0 (full text: LICENSES/Apache-2.0.txt)
 *
 * Upstream source: OverlayIconDropdownMenu (miuix-preference/src/commonMain/kotlin/top/yukonga/miuix/kmp/menu/OverlayIconDropdownMenu.kt), OverlayDropdownPopup (miuix-preference/src/commonMain/kotlin/top/yukonga/miuix/kmp/popup/OverlayDropdownPopup.kt) and miuix-blur
 *
 * Modifications by FrancoGiudans for Capsulyric (IslandLyrics):
 *   - Added blur backdrop and per-entry dropdown colors customization.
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
 *  *
 *
 */

package com.example.islandlyrics.ui.miuix.blur

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.DropdownColors
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.IconButtonDefaults
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/**
 * Shared option row for glass popups, preserving multi-line [DropdownItem.summary] wrapping and
 * optional composable [DropdownItem.icon] while delegating plain items to official [GlassPopupItem].
 */
@Composable
internal fun MiuixGlassPopupItem(
    item: DropdownItem,
    enabled: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MiuixTheme.colorScheme.onSurfaceContainer,
    summaryColor: Color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
    selectedContentColor: Color = MiuixTheme.colorScheme.primary,
    pressedColor: Color = GlassPopupDefaults.itemPressedColor(),
) {
    if (item.summary.isNullOrEmpty() && item.icon == null) {
        GlassPopupItem(
            text = item.text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            selected = selected,
            contentColor = contentColor,
            summaryColor = summaryColor,
            selectedContentColor = selectedContentColor,
            pressedColor = pressedColor,
        )
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    val itemShape = remember { RoundedCornerShape(GlassPopupDefaults.ItemPressRadius) }
    val itemIndication = remember(pressedColor) {
        MiuixIndication(
            color = pressedColor.copy(alpha = 1f),
            pressAlpha = pressedColor.alpha,
        )
    }
    val resolvedContentColor = when {
        !enabled -> contentColor.copy(alpha = 0.4f)
        selected -> selectedContentColor
        else -> contentColor
    }
    val resolvedSummaryColor = if (!enabled) summaryColor.copy(alpha = 0.4f) else summaryColor

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = GlassPopupDefaults.ItemMinHeight)
            .padding(horizontal = GlassPopupDefaults.ItemPressInset)
            .clip(itemShape)
            .selectable(
                selected = selected,
                enabled = enabled,
                interactionSource = interactionSource,
                indication = itemIndication,
            ) { onClick() }
            .padding(
                horizontal = GlassPopupDefaults.ItemPaddingHorizontal - GlassPopupDefaults.ItemPressInset,
                vertical = GlassPopupDefaults.ItemPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item.icon?.let { iconContent ->
            iconContent(
                Modifier
                    .padding(end = GlassPopupDefaults.ItemIconGap)
                    .size(GlassPopupDefaults.ItemIconSize)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.text,
                fontSize = MiuixTheme.textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
                color = resolvedContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val summaryText = item.summary
            if (!summaryText.isNullOrEmpty()) {
                Text(
                    text = summaryText,
                    style = MiuixTheme.textStyles.body2,
                    color = resolvedSummaryColor,
                )
            }
        }
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok, weight = SymbolWeights.Max),
            contentDescription = null,
            modifier = Modifier
                .padding(start = GlassPopupDefaults.ItemIconGap)
                .size(GlassPopupDefaults.ItemTickSize),
            tint = if (selected) selectedContentColor else Color.Transparent,
        )
    }
}

/**
 * A blur-enabled [top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu] wrapper supporting per-entry and per-item dropdown colors.
 */
@Composable
fun BlurOverlayIconDropdownMenu(
    entries: List<DropdownEntry>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxHeight: Dp? = null,
    dropdownColors: DropdownColors = DropdownDefaults.dropdownColors(),
    entryColors: Map<Int, DropdownColors> = emptyMap(),
    itemColors: Map<Pair<Int, Int>, DropdownColors> = emptyMap(),
    renderInRootScaffold: Boolean = true,
    collapseOnSelection: Boolean = entries.size <= 1,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    backgroundColor: Color = Color.Unspecified,
    cornerRadius: Dp = IconButtonDefaults.CornerRadius,
    minHeight: Dp = IconButtonDefaults.MinHeight,
    minWidth: Dp = IconButtonDefaults.MinWidth,
    topBarGlassButton: Boolean = false,
    topBarGlassPill: Boolean = false,
    content: @Composable () -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val backdrop = LocalMiuixBlurBackdrop.current
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val useSoftGlass = isMiuixSoftGlassEnabled() && backdrop != null && isRuntimeShaderSupported()
    var isExpanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var latestBounds by remember { mutableStateOf<Rect?>(null) }
    var popupAnchorBounds by remember { mutableStateOf<Rect?>(null) }
    val anchor = rememberGlassPopupAnchor()
    val density = LocalDensity.current
    val gapPx = with(density) { 6.dp.toPx() }
    val actualEnabled = enabled && entries.any { it.items.isNotEmpty() }

    fun setExpanded(expanded: Boolean) {
        if (isExpanded != expanded) {
            isExpanded = expanded
            if (expanded) {
                popupAnchorBounds = latestBounds?.let { b ->
                    if (topBarGlassPill) {
                        Rect(b.left, b.bottom + gapPx, b.right, b.bottom + gapPx)
                    } else {
                        b
                    }
                }
                mounted.value = true
            }
            onExpandedChange?.invoke(expanded)
        }
    }

    LaunchedEffect(actualEnabled) {
        if (!actualEnabled) setExpanded(false)
    }
    LaunchedEffect(isExpanded) {
        if (!isExpanded && mounted.value) {
            delay(600L)
            mounted.value = false
        }
    }

    if (useSoftGlass && topBarGlassButton) {
        GlassIconButton(
            onClick = {
                if (actualEnabled) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    setExpanded(!isExpanded)
                }
            },
            modifier = modifier
                .glassPopupAnchor(anchor, cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2)
                .then(if (!actualEnabled) Modifier.alpha(0.38f) else Modifier),
        ) {
            Box(modifier = Modifier.glassPopupAnchorContent(anchor)) {
                content()
            }
        }
    } else if (useSoftGlass && topBarGlassPill) {
        val pillShape = remember { GlassShape(GlassTopAppBarDefaults.ButtonSize / 2) }
        val interactionSource = remember { MutableInteractionSource() }
        val pressedOverlay = GlassTopAppBarDefaults.buttonPressedOverlay()
        val indication = remember(pressedOverlay) {
            MiuixIndication(
                color = pressedOverlay.copy(alpha = 1f),
                pressAlpha = pressedOverlay.alpha,
                hoverAlpha = 0f,
            )
        }
        Box(
            modifier = modifier
                .onGloballyPositioned { latestBounds = it.boundsInWindow() }
                .height(GlassTopAppBarDefaults.ButtonSize)
                .glassPanel(
                    backdrop = backdrop,
                    shape = pillShape,
                    style = GlassDefaults.style(isDark),
                    material = GlassTopAppBarDefaults.buttonMaterial(),
                    stroke = GlassTopAppBarDefaults.buttonStroke(),
                    shadow = GlassShadows.Regular,
                    shading = false,
                )
                .clip(CircleShape)
                .clickable(
                    enabled = actualEnabled,
                    role = Role.DropdownList,
                    interactionSource = interactionSource,
                    indication = indication,
                    onClick = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        setExpanded(!isExpanded)
                    },
                )
                .then(if (!actualEnabled) Modifier.alpha(0.38f) else Modifier)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    } else {
        Box(
            modifier = modifier.onGloballyPositioned { latestBounds = it.boundsInWindow() },
        ) {
            IconButton(
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    setExpanded(!isExpanded)
                },
                enabled = actualEnabled,
                holdDownState = isExpanded,
                backgroundColor = backgroundColor,
                cornerRadius = cornerRadius,
                minHeight = minHeight,
                minWidth = minWidth,
                content = content,
            )

            if (!useSoftGlass) {
                BlurOverlayIconDropdownMenuPopup(
                    show = isExpanded,
                    entries = entries,
                    dropdownColors = dropdownColors,
                    entryColors = entryColors,
                    itemColors = itemColors,
                    onDismiss = { setExpanded(false) },
                    onDismissFinished = { setExpanded(false) },
                    maxHeight = maxHeight,
                    renderInRootScaffold = renderInRootScaffold,
                    collapseOnSelection = collapseOnSelection,
                )
            }
        }
    }

    if (useSoftGlass && mounted.value) {
        PopupLayout(
            visible = mounted,
            enableWindowDim = false,
            enableBackHandler = false,
            enterTransition = EnterTransition.None,
            exitTransition = ExitTransition.None,
            renderInRootScaffold = renderInRootScaffold,
        ) {
            var popupShow by remember { mutableStateOf(false) }
            LaunchedEffect(isExpanded) {
                popupShow = isExpanded
            }
            val popupSizing = if (maxHeight != null) GlassPopupSizing(maxHeight = maxHeight) else GlassPopupSizing()
            val popupVisuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(isDark))
            val popupItemsContent: @Composable ColumnScope.() -> Unit = {
                val nonEmptyEntries = entries.mapIndexedNotNull { entryIndex, entry ->
                    if (entry.items.isEmpty()) null else entryIndex to entry
                }
                nonEmptyEntries.forEachIndexed { visibleGroupIdx, (entryIndex, entry) ->
                    entry.items.forEachIndexed { itemIndex, item ->
                        val customColors = itemColors[entryIndex to itemIndex] ?: entryColors[entryIndex]
                        MiuixGlassPopupItem(
                            item = item,
                            enabled = entry.enabled && item.enabled,
                            selected = item.selected,
                            contentColor = customColors?.contentColor ?: MiuixTheme.colorScheme.onSurfaceContainer,
                            summaryColor = customColors?.summaryColor ?: MiuixTheme.colorScheme.onSurfaceContainerVariant,
                            onClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                item.onClick?.invoke()
                                if (collapseOnSelection) {
                                    setExpanded(false)
                                }
                            },
                        )
                    }
                    if (visibleGroupIdx < nonEmptyEntries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(
                                horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
                                vertical = GlassPopupDefaults.DividerPaddingVertical,
                            ),
                            thickness = GlassPopupDefaults.DividerThickness,
                        )
                    }
                }
            }
            if (topBarGlassButton) {
                Box(modifier = Modifier.fillMaxSize()) {
                    GlassTransformPopup(
                        show = popupShow,
                        onDismissRequest = { setExpanded(false) },
                        anchor = anchor,
                        backdrop = backdrop,
                        anchorContent = content,
                        sizing = popupSizing,
                        horizontalAlignment = Alignment.End,
                        visuals = popupVisuals,
                        content = popupItemsContent,
                    )
                }
            } else {
                val bounds = popupAnchorBounds ?: latestBounds?.let { b ->
                    if (topBarGlassPill) {
                        Rect(b.left, b.bottom + gapPx, b.right, b.bottom + gapPx)
                    } else {
                        b
                    }
                }
                if (isExpanded && bounds == null) return@PopupLayout
                Box(modifier = Modifier.fillMaxSize()) {
                    GlassPopup(
                        show = popupShow,
                        onDismissRequest = { setExpanded(false) },
                        anchorBounds = bounds ?: Rect.Zero,
                        backdrop = backdrop,
                        sizing = popupSizing,
                        visuals = popupVisuals,
                        horizontalAlignment = Alignment.End,
                        content = popupItemsContent,
                    )
                }
            }
        }
    }
}

/**
 * Single [DropdownEntry] overload for [BlurOverlayIconDropdownMenu].
 */
@Composable
fun BlurOverlayIconDropdownMenu(
    entry: DropdownEntry,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxHeight: Dp? = null,
    dropdownColors: DropdownColors = DropdownDefaults.dropdownColors(),
    itemColors: Map<Int, DropdownColors> = emptyMap(),
    renderInRootScaffold: Boolean = true,
    collapseOnSelection: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    backgroundColor: Color = Color.Unspecified,
    cornerRadius: Dp = IconButtonDefaults.CornerRadius,
    minHeight: Dp = IconButtonDefaults.MinHeight,
    minWidth: Dp = IconButtonDefaults.MinWidth,
    topBarGlassButton: Boolean = false,
    topBarGlassPill: Boolean = false,
    content: @Composable () -> Unit,
) {
    BlurOverlayIconDropdownMenu(
        entries = listOf(entry),
        modifier = modifier,
        enabled = enabled,
        maxHeight = maxHeight,
        dropdownColors = dropdownColors,
        itemColors = itemColors.mapKeys { 0 to it.key },
        renderInRootScaffold = renderInRootScaffold,
        collapseOnSelection = collapseOnSelection,
        onExpandedChange = onExpandedChange,
        backgroundColor = backgroundColor,
        cornerRadius = cornerRadius,
        minHeight = minHeight,
        minWidth = minWidth,
        topBarGlassButton = topBarGlassButton,
        topBarGlassPill = topBarGlassPill,
        content = content
    )
}

@Composable
private fun BlurOverlayIconDropdownMenuPopup(
    show: Boolean,
    entries: List<DropdownEntry>,
    dropdownColors: DropdownColors,
    entryColors: Map<Int, DropdownColors>,
    itemColors: Map<Pair<Int, Int>, DropdownColors>,
    onDismiss: () -> Unit,
    onDismissFinished: (() -> Unit)?,
    maxHeight: Dp?,
    renderInRootScaffold: Boolean,
    collapseOnSelection: Boolean,
) {
    val currentEntries by rememberUpdatedState(entries)
    val onItemClicked: (Int, Int) -> Unit = remember(collapseOnSelection) {
        { entryIndex, itemIndex ->
            currentEntries.getOrNull(entryIndex)
                ?.items
                ?.getOrNull(itemIndex)
                ?.onClick
                ?.invoke()
            if (collapseOnSelection) {
                onDismiss()
            }
        }
    }

    val backdrop = LocalMiuixBlurBackdrop.current
    val blurEnabled = LocalMiuixBlurEnabled.current && backdrop != null
    val panelShape = RoundedCornerShape(16.dp)
    val panelColor = MiuixTheme.colorScheme.surface
    val isLight = panelColor.luminance() > 0.5f
    val panelDropdownColors = if (blurEnabled) {
        val selectedContainer = if (dropdownColors.selectedContainerColor != dropdownColors.containerColor) {
            dropdownColors.selectedContainerColor
        } else {
            MiuixTheme.colorScheme.primary.copy(alpha = if (isLight) 0.12f else 0.22f)
        }
        dropdownColors.copy(
            containerColor = Color.Transparent,
            selectedContainerColor = selectedContainer,
        )
    } else {
        dropdownColors
    }

    OverlayListPopup(
        show = show,
        alignment = PopupPositionProvider.Align.End,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
        maxHeight = maxHeight,
        renderInRootScaffold = renderInRootScaffold,
    ) {
        val hasActiveEdgeHighlight = isMiuixBlurEdgeHighlightActive(blurEnabled)
        Box(
            modifier = Modifier
                .wrapContentSize()
                .clip(panelShape)
                .miuixSurfaceBlur(
                    enabled = blurEnabled,
                    backdrop = backdrop,
                    shape = panelShape,
                    fallbackColor = panelColor,
                    blurRadius = MiuixBlurStyleDefaults.BlurRadius,
                    colors = miuixBlurColors(panelColor),
                    edgeSize = MiuixBlurEdgeSize.MIDDLE,
                )
                .let {
                    if (hasActiveEdgeHighlight) {
                        it
                    } else {
                        it.border(
                            width = 1.dp,
                            color = if (isLight) {
                                Color.White.copy(alpha = 0.35f)
                            } else {
                                MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                            },
                            shape = panelShape,
                        )
                    }
                },
        ) {
            ListPopupColumn {
                val lastEntryIndex = entries.lastIndex
                entries.forEachIndexed { entryIndex, entry ->
                    val lastItemIndex = entry.items.lastIndex
                    entry.items.forEachIndexed { itemIndex, item ->
                        val customColors = itemColors[entryIndex to itemIndex] ?: entryColors[entryIndex]
                        val itemResolvedColors = if (customColors != null) {
                            panelDropdownColors.copy(
                                contentColor = customColors.contentColor,
                                summaryColor = customColors.summaryColor
                            )
                        } else {
                            panelDropdownColors
                        }
                        DropdownImpl(
                            item = item,
                            optionSize = entry.items.size,
                            isSelected = item.selected,
                            index = itemIndex,
                            dropdownColors = itemResolvedColors,
                            enabled = entry.enabled && item.enabled,
                            isFirst = entryIndex == 0 && itemIndex == 0,
                            isLast = entryIndex == lastEntryIndex && itemIndex == lastItemIndex,
                            onSelectedIndexChange = {
                                onItemClicked(entryIndex, it)
                            },
                        )
                    }
                    if (entryIndex != lastEntryIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                            thickness = 1.5.dp,
                        )
                    }
                }
            }
        }
    }
}
