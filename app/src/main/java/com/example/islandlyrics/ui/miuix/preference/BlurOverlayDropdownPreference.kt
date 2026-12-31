/*
 * This file is part of Capsulyric (IslandLyrics).
 * Portions of this file are derived from or based on compose-miuix-ui/miuix
 * (https://github.com/compose-miuix-ui/miuix), version 0.9.4.
 *
 * Original: Copyright 2025, compose-miuix-ui contributors
 * Original license: Apache License 2.0 (full text: LICENSES/Apache-2.0.txt)
 *
 * Upstream source: OverlayDropdownPreference (miuix-preference/src/commonMain/kotlin/top/yukonga/miuix/kmp/preference/OverlayDropdownPreference.kt), OverlayDropdownPopup (miuix-preference/src/commonMain/kotlin/top/yukonga/miuix/kmp/popup/OverlayDropdownPopup.kt) and miuix-blur
 *
 * Modifications by FrancoGiudans for Capsulyric (IslandLyrics):
 *   - Added blur backdrop to the dropdown preference and its popup.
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

package com.example.islandlyrics.ui.miuix.preference

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurBackdrop
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurEnabled
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurEdgeSize
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurStyleDefaults
import com.example.islandlyrics.ui.miuix.blur.WrappingGlassPopupItem
import com.example.islandlyrics.ui.miuix.blur.isMiuixBlurEdgeHighlightActive
import com.example.islandlyrics.ui.miuix.blur.isMiuixSoftGlassEnabled
import com.example.islandlyrics.ui.miuix.blur.miuixBlurColors
import com.example.islandlyrics.ui.miuix.blur.miuixSurfaceBlur
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownColors
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.glassPopupAnchorRow
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

@Composable
fun BlurOverlayDropdownPreference(
    items: List<String>,
    selectedIndex: Int,
    title: String,
    modifier: Modifier = Modifier,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summary: String? = null,
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    dropdownColors: DropdownColors = DropdownDefaults.dropdownColors(),
    startAction: @Composable (() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    maxHeight: Dp? = null,
    enabled: Boolean = true,
    showValue: Boolean = true,
    renderInRootScaffold: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    onSelectedIndexChange: ((Int) -> Unit)? = null,
) {
    val backdrop = LocalMiuixBlurBackdrop.current
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    if (isMiuixSoftGlassEnabled() && backdrop != null && isRuntimeShaderSupported()) {
        GlassDropdownPreference(
            onSelectedIndexChange = { onSelectedIndexChange?.invoke(it) },
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            backdrop = backdrop,
            modifier = modifier,
            enabled = enabled,
            showValue = showValue,
            renderInRootScaffold = renderInRootScaffold,
            titleColor = titleColor,
            summary = summary,
            summaryColor = summaryColor,
            startAction = startAction,
            bottomAction = bottomAction,
            insideMargin = insideMargin,
            sizing = if (maxHeight != null) GlassPopupSizing(maxHeight = maxHeight) else GlassPopupSizing(),
            visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(isDark)),
            onExpandedChange = onExpandedChange,
        )
        return
    }
    val entry = remember(items, selectedIndex, onSelectedIndexChange) {
        DropdownEntry(
            items = items.mapIndexed { index, item ->
                DropdownItem(
                    text = item,
                    selected = index == selectedIndex,
                    onClick = { onSelectedIndexChange?.invoke(index) },
                )
            },
        )
    }
    BlurOverlayDropdownPreference(
        entry = entry,
        title = title,
        modifier = modifier,
        titleColor = titleColor,
        summary = summary,
        summaryColor = summaryColor,
        dropdownColors = dropdownColors,
        startAction = startAction,
        bottomAction = bottomAction,
        insideMargin = insideMargin,
        maxHeight = maxHeight,
        enabled = enabled,
        showValue = showValue,
        renderInRootScaffold = renderInRootScaffold,
        onExpandedChange = onExpandedChange,
    )
}

@Composable
fun BlurOverlayDropdownPreference(
    entry: DropdownEntry,
    title: String,
    modifier: Modifier = Modifier,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summary: String? = null,
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    dropdownColors: DropdownColors = DropdownDefaults.dropdownColors(),
    startAction: @Composable (() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    maxHeight: Dp? = null,
    enabled: Boolean = true,
    showValue: Boolean = true,
    renderInRootScaffold: Boolean = true,
    collapseOnSelection: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
) {
    val backdrop = LocalMiuixBlurBackdrop.current
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    if (isMiuixSoftGlassEnabled() && backdrop != null && isRuntimeShaderSupported()) {
        // rc08 limits popup summaries to one line. Keep wrapping for explanatory text.
        if (entry.items.none { !it.summary.isNullOrEmpty() }) {
            GlassDropdownPreference(
                entry = entry,
                title = title,
                backdrop = backdrop,
                modifier = modifier,
                titleColor = titleColor,
                summary = summary,
                summaryColor = summaryColor,
                startAction = startAction,
                bottomAction = bottomAction,
                insideMargin = insideMargin,
                sizing = maxHeight?.let { GlassPopupSizing(maxHeight = it) } ?: GlassPopupSizing(),
                visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(isDark)),
                enabled = enabled,
                showValue = showValue,
                renderInRootScaffold = renderInRootScaffold,
                collapseOnSelection = collapseOnSelection,
                onExpandedChange = onExpandedChange,
            )
            return
        }
        SoftGlassEntryDropdownPreference(
            entry = entry,
            title = title,
            backdrop = backdrop,
            isDark = isDark,
            modifier = modifier,
            titleColor = titleColor,
            summary = summary,
            summaryColor = summaryColor,
            startAction = startAction,
            bottomAction = bottomAction,
            insideMargin = insideMargin,
            maxHeight = maxHeight,
            enabled = enabled,
            showValue = showValue,
            renderInRootScaffold = renderInRootScaffold,
            collapseOnSelection = collapseOnSelection,
            onExpandedChange = onExpandedChange,
        )
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    val expanded = remember { mutableStateOf(false) }
    val holdDown = remember { mutableStateOf(false) }
    val hapticFeedback = LocalHapticFeedback.current
    val currentHapticFeedback by rememberUpdatedState(hapticFeedback)
    val currentOnExpandedChange = rememberUpdatedState(onExpandedChange)
    val setExpanded: (Boolean) -> Unit = remember {
        { value ->
            if (expanded.value != value) {
                expanded.value = value
                currentOnExpandedChange.value?.invoke(value)
            }
        }
    }

    val hasItems = entry.items.isNotEmpty()
    val actualEnabled = enabled && hasItems
    val actionColor = if (actualEnabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSecondaryVariant
    }

    val handleClick = remember(actualEnabled) {
        {
            if (actualEnabled) {
                setExpanded(!expanded.value)
                if (expanded.value) {
                    holdDown.value = true
                    currentHapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                }
            }
        }
    }

    BasicComponent(
        modifier = modifier,
        interactionSource = interactionSource,
        insideMargin = insideMargin,
        title = title,
        titleColor = titleColor,
        summary = summary,
        summaryColor = summaryColor,
        startAction = startAction,
        endActions = {
            if (showValue && hasItems) {
                val value = entry.items.firstOrNull { it.selected }?.text
                if (!value.isNullOrEmpty()) {
                    Text(
                        text = value,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .align(Alignment.CenterVertically)
                            .weight(1f, fill = false),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                        textAlign = TextAlign.End,
                    )
                }
            }
            DropdownArrowEndAction(actionColor = actionColor)
            if (hasItems) {
                BlurOverlayDropdownPopup(
                    entries = listOf(entry),
                    show = expanded.value,
                    onDismiss = { setExpanded(false) },
                    onDismissFinished = { holdDown.value = false },
                    maxHeight = maxHeight,
                    dropdownColors = dropdownColors,
                    renderInRootScaffold = renderInRootScaffold,
                    collapseOnSelection = collapseOnSelection,
                )
            }
        },
        bottomAction = bottomAction,
        onClick = handleClick,
        role = Role.DropdownList,
        holdDownState = holdDown.value,
        enabled = actualEnabled,
    )
}

@Composable
private fun SoftGlassEntryDropdownPreference(
    entry: DropdownEntry,
    title: String,
    backdrop: Backdrop,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    titleColor: BasicComponentColors = BasicComponentDefaults.titleColor(),
    summary: String? = null,
    summaryColor: BasicComponentColors = BasicComponentDefaults.summaryColor(),
    startAction: @Composable (() -> Unit)? = null,
    bottomAction: (@Composable () -> Unit)? = null,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    maxHeight: Dp? = null,
    enabled: Boolean = true,
    showValue: Boolean = true,
    renderInRootScaffold: Boolean = true,
    collapseOnSelection: Boolean = true,
    onExpandedChange: ((Boolean) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var rowBounds by remember { mutableStateOf<Rect?>(null) }
    val anchor = rememberGlassPopupAnchor()
    val hasItems = entry.items.isNotEmpty()
    val actualEnabled = enabled && hasItems
    val hapticFeedback = LocalHapticFeedback.current
    val currentHapticFeedback by rememberUpdatedState(hapticFeedback)
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val setExpanded: (Boolean) -> Unit = remember {
        { next ->
            if (expanded != next) {
                expanded = next
                if (next) mounted.value = true
                currentOnExpandedChange?.invoke(next)
            }
        }
    }
    LaunchedEffect(actualEnabled) {
        if (!actualEnabled) setExpanded(false)
    }
    LaunchedEffect(expanded) {
        if (!expanded && mounted.value) {
            delay(500L)
            mounted.value = false
        }
    }

    val actionColor = if (actualEnabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSecondaryVariant
    }

    BasicComponent(
        modifier = modifier
            .glassPopupAnchorRow(anchor)
            .onGloballyPositioned { rowBounds = it.boundsInWindow() },
        title = title,
        titleColor = titleColor,
        summary = summary,
        summaryColor = summaryColor,
        startAction = startAction,
        endActions = {
            Row(
                modifier = Modifier.glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showValue && hasItems) {
                    val value = entry.items.firstOrNull { it.selected }?.text
                    if (!value.isNullOrEmpty()) {
                        Text(
                            text = value,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .weight(1f, fill = false),
                            fontSize = MiuixTheme.textStyles.body2.fontSize,
                            color = actionColor,
                            textAlign = TextAlign.End,
                        )
                    }
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
        bottomAction = bottomAction,
        insideMargin = insideMargin,
        onClick = {
            val next = !expanded
            setExpanded(next)
            if (next) {
                currentHapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
            }
        },
        role = Role.DropdownList,
        holdDownState = expanded,
        enabled = actualEnabled,
    )

    if (!mounted.value) return

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = renderInRootScaffold,
    ) {
        val bounds = rowBounds
        val show = expanded && actualEnabled
        if (show && bounds == null) return@PopupLayout
        Box(modifier = Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = show,
                onDismissRequest = { setExpanded(false) },
                anchorBounds = bounds ?: Rect.Zero,
                backdrop = backdrop,
                anchor = anchor,
                sizing = if (maxHeight != null) GlassPopupSizing(maxHeight = maxHeight) else GlassPopupSizing(),
                visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(isDark)),
            ) {
                entry.items.forEach { item ->
                    WrappingGlassPopupItem(
                        item = item,
                        enabled = entry.enabled && item.enabled,
                        onClick = {
                            currentHapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            item.onClick?.invoke()
                            if (collapseOnSelection) {
                                setExpanded(false)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BlurOverlayDropdownPopup(
    entries: List<DropdownEntry>,
    show: Boolean,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit,
    maxHeight: Dp?,
    dropdownColors: DropdownColors,
    renderInRootScaffold: Boolean,
    collapseOnSelection: Boolean,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val currentEntries by rememberUpdatedState(entries)
    val currentHapticFeedback by rememberUpdatedState(hapticFeedback)
    val onItemClicked: (Int, Int) -> Unit = remember {
        { entryIndex, itemIndex ->
            currentHapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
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
                        DropdownImpl(
                            item = item,
                            optionSize = entry.items.size,
                            isSelected = item.selected,
                            index = itemIndex,
                            dropdownColors = panelDropdownColors,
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
