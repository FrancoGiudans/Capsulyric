package demo.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val modes = modeGroups.flatMap { it.keys }
private val modeLabels = modeGroups.flatMap { it.values }

// Each header samples its list. The bottom bar samples the moving pages.
@Composable
private fun barBackground(source: LayerBackdrop?): Modifier {
    val surface = MiuixTheme.colorScheme.surface
    if (source == null) {
        return Modifier.background(surface)
    }
    val tint = remember(surface) { listOf(BlendColorEntry(surface.copy(alpha = 0.8f))) }
    return Modifier.textureBlur(
        backdrop = source,
        shape = RectangleShape,
        blurRadius = 25f,
        colors = BlurDefaults.blurColors(blendColors = tint)
    )
}

@Composable
internal fun SettingsPage.Os3Shell() {
    val icons = rememberTabIcons()
    val horizontal = safe.only(if (wide) WindowInsetsSides.End else WindowInsetsSides.Horizontal)

    val focus = editor.focus
    var menuOpen by remember { mutableStateOf(false) }
    val onSelect: (Int) -> Unit = { index ->
        if (canNavigate && !menuOpen) navigation.select(index)
    }
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0)
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .then(focus.background)
        ) {
            if (wide) {
                NavigationRail(
                    expanded = expandRail,
                    defaultWindowInsetsPadding = false,
                    color = Color.Transparent,
                    modifier = Modifier
                        .background(MiuixTheme.colorScheme.surface)
                        .windowInsetsPadding(
                            safe.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
                        )
                ) {
                    tabs.forEachIndexed { index, title ->
                        NavigationRailItem(
                            selected = tab == index,
                            onClick = { onSelect(index) },
                            icon = icons[index],
                            label = title
                        )
                    }
                }
            }

            val railInsets = if (wide) {
                Modifier.consumeWindowInsets(safe.only(WindowInsetsSides.Start))
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(railInsets)
                    .clipToBounds()
            ) {
                val bars = rememberBodySource(blurActive && !wide)
                SettingsScaffold(
                    horizontalInsets = horizontal,
                    backdrop = bars,
                    swipeEnabled = canNavigate && !menuOpen,
                    topBar = { body ->
                        TopAppBar(
                            title = title,
                            expandable = !wide,
                            scrollBehavior = scroll,
                            color = Color.Transparent,
                            defaultWindowInsetsPadding = false,
                            modifier = barBackground(body)
                                .windowInsetsPadding(horizontal)
                                .windowInsetsPadding(safe.only(WindowInsetsSides.Top))
                                .consumeWindowInsets(
                                    WindowInsets.systemBars.only(WindowInsetsSides.Top)
                                )
                        )
                    },
                    bottomBar = {
                        if (!wide) {
                            NavigationBar(
                                modifier = barBackground(bars).bottomBarPadding(
                                    insets = bottomInsets,
                                    floating = false
                                ),
                                color = Color.Transparent,
                                defaultWindowInsetsPadding = bottomInsets == null
                            ) {
                                tabs.forEachIndexed { index, title ->
                                    NavigationBarItem(
                                        selected = tab == index,
                                        onClick = { onSelect(index) },
                                        icon = icons[index],
                                        label = title
                                    )
                                }
                            }
                        }
                    }
                ) {
                    OverlayDropdownPreference(
                        title = "Color mode",
                        items = modeLabels,
                        selectedIndex = modes.indexOf(value.mode),
                        onExpandedChange = { menuOpen = it },
                        onSelectedIndexChange = { index ->
                            onChange { it.copy(mode = modes[index]) }
                        }
                    )
                }
            }
        }

        OverlayDialog(
            show = editor.editing,
            title = "Edit display name",
            onDismissRequest = editor::dismiss,
            onDismissFinished = focus::restore
        ) {
            focus.Panel(
                show = editor.editing,
                onDismiss = editor::dismiss,
                lastEnabled = editor.canSave
            ) {
                TextField(
                    state = editor.draft,
                    readOnly = !editor.editing,
                    label = "Display name",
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
                    TextButton(
                        text = "Cancel",
                        onClick = editor::dismiss,
                        enabled = editor.editing,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focus.cancel)
                    )

                    TextButton(
                        text = "Save",
                        onClick = { editor.save(onChange) },
                        enabled = editor.canSave,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focus.last),
                        colors = ButtonDefaults.textButtonColorsPrimary()
                    )
                }
            }
        }
    }
}
