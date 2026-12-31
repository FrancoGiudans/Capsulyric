package demo.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.theme.MiuixTheme

private fun Modifier.record(source: LayerBackdrop?): Modifier =
    if (source == null) this else layerBackdrop(source)

// Read the animation during layout, and only add it on the logical start edge.
private class RailInsets(
    private val rail: GlassNavigationRailState
) : WindowInsets {
    private val expandedWidth = GlassNavigationRailDefaults.Margin +
        GlassNavigationRailDefaults.ExpandedWidth

    private fun width(density: Density) = with(density) {
        (expandedWidth * rail.progress).roundToPx()
    }

    override fun getLeft(
        density: Density,
        layoutDirection: LayoutDirection
    ) = if (layoutDirection == LayoutDirection.Ltr) width(density) else 0

    override fun getRight(
        density: Density,
        layoutDirection: LayoutDirection
    ) = if (layoutDirection == LayoutDirection.Rtl) width(density) else 0

    override fun getTop(density: Density) = 0

    override fun getBottom(density: Density) = 0
}

@Composable
internal fun SettingsPage.Os4Shell() {
    val icons = rememberTabIcons()
    val items = remember(icons) {
        tabs.mapIndexed { index, title ->
            GlassNavigationItem(
                icon = icons[index],
                label = title
            )
        }
    }
    val focus = editor.focus
    // Both enclosing layers already contain the opaque body.
    val page = if (blurActive) rememberLayerBackdrop() else null
    val behindRail = if (blurActive && wide) rememberLayerBackdrop() else null
    val rail = rememberGlassNavigationRailState(initialExpanded = expandRail)
    var menuOpen by remember { mutableStateOf(false) }
    val onSelect: (Int) -> Unit = { index ->
        if (canNavigate && !menuOpen) navigation.select(index, animate = !wide || !rail.expanded)
    }
    // Only crossing the breakpoint overrides a restored manual choice.
    var previousExpandRail by rememberSaveable { mutableStateOf(expandRail) }
    LaunchedEffect(expandRail) {
        if (previousExpandRail != expandRail) {
            rail.expanded = expandRail
            previousExpandRail = expandRail
        }
    }
    // Match the rail capsule and top buttons even when the window has no status bar.
    val aligned = remember(safe) {
        safe.union(WindowInsets(top = GlassNavigationRailDefaults.MinTopInset))
    }
    val horizontal = safe.only(WindowInsetsSides.Horizontal)
    // A floating rail adds start clearance to the safe area; it does not replace it.
    val railPadding = if (wide) {
        remember(rail) { RailInsets(rail) }.asPaddingValues()
    } else {
        null
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0)
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(focus.background)
                .record(page)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .record(behindRail)
            ) {
                val bars = rememberBodySource(blurActive && !wide)
                SettingsScaffold(
                    horizontalInsets = horizontal,
                    backdrop = bars,
                    swipeEnabled = canNavigate && !menuOpen,
                    topBar = { body ->
                        GlassTopAppBar(
                            title = title,
                            expandable = !wide,
                            isContentScrolled = list.canScrollBackward,
                            scrollBehavior = scroll,
                            backdrop = body,
                            progressiveBlur = blurActive,
                            contentModifier = Modifier
                                .settingsContentPadding(
                                    horizontalInsets = horizontal,
                                    railPadding = railPadding
                                )
                                .windowInsetsPadding(aligned.only(WindowInsetsSides.Top))
                                .consumeWindowInsets(
                                    WindowInsets.systemBars.only(WindowInsetsSides.Top)
                                ),
                            defaultWindowInsetsPadding = false,
                            titleAlpha = { if (wide) rail.progress else 1f },
                            centerObstructionStart = if (wide && !rail.expanded &&
                                rail.collapsedWidth > 0.dp
                            ) {
                                rail.collapsedStart
                            } else {
                                Dp.Unspecified
                            }
                        )
                    },
                    bottomBar = {
                        if (!wide) {
                            GlassNavigationBar(
                                items = items,
                                selectedIndex = tab,
                                onSelect = onSelect,
                                backdrop = bars,
                                capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(items.size),
                                defaultWindowInsetsPadding = bottomInsets == null,
                                modifier = Modifier
                                    .bottomBarPadding(
                                        insets = bottomInsets,
                                        floating = true
                                    )
                                    .padding(horizontal = 24.dp)
                            )
                        }
                    },
                    railPadding = railPadding
                ) {
                    val dispatch by rememberUpdatedState(onChange)
                    val entries = remember(value.mode) {
                        modeGroups.map { group ->
                            val options = group.map { (mode, label) ->
                                DropdownItem(
                                    text = label,
                                    selected = mode == value.mode,
                                    onClick = { dispatch { it.copy(mode = mode) } }
                                )
                            }
                            DropdownEntry(items = options)
                        }
                    }
                    GlassDropdownPreference(
                        title = "Color mode",
                        entries = entries,
                        collapseOnSelection = true,
                        onExpandedChange = { menuOpen = it },
                        backdrop = page
                    )
                }
            }

            if (wide) {
                GlassNavigationRail(
                    items = items,
                    selectedIndex = tab,
                    onSelect = onSelect,
                    state = rail,
                    backdrop = behindRail,
                    // With manual insets the panel already reserves Margin below itself.
                    modifier = Modifier.windowInsetsPadding(
                        aligned.exclude(WindowInsets(bottom = GlassNavigationRailDefaults.Margin))
                    ),
                    defaultWindowInsetsPadding = false,
                    expandContentDescription = "Expand navigation rail",
                    collapseContentDescription = "Collapse navigation rail"
                )
            }
        }

        GlassDialog(
            show = editor.editing,
            title = "Edit display name",
            backdrop = page,
            onDismissRequest = editor::dismiss,
            onDismissFinished = focus::restore
        ) {
            focus.Panel(
                show = editor.editing,
                onDismiss = editor::dismiss,
                lastEnabled = editor.canSave
            ) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    insideMargin = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "Current name: ${value.name}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                GlassTextField(
                    state = editor.draft,
                    readOnly = !editor.editing,
                    label = "New name",
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier
                        .focusRequester(focus.first)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassDialogButton(
                        onClick = editor::dismiss,
                        enabled = editor.editing,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focus.cancel)
                    ) {
                        Text(
                            text = "Cancel",
                            style = MiuixTheme.textStyles.button
                        )
                    }

                    GlassDialogButton(
                        onClick = { editor.save(onChange) },
                        enabled = editor.canSave,
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focus.last)
                    ) {
                        Text(
                            text = "Save",
                            style = MiuixTheme.textStyles.button
                        )
                    }
                }
            }
        }
    }
}
