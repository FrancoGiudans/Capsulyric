package demo.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.MutableWindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.onConsumedWindowInsetsChanged
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.utils.getRoundedCorner
import top.yukonga.miuix.kmp.utils.overScrollVertical

private const val ADAPTIVE_LAYOUT = true

// Persist these values at the app boundary, not in a page or a dialog.
data class Settings(
    val name: String = "Guest",
    val mode: ColorSchemeMode = ColorSchemeMode.System,
    val smoothCorners: Boolean = true,
    val blurEnabled: Boolean = true
)

// The owner applies each edit to its latest snapshot, including after an asynchronous write.
typealias SettingsUpdate = (Settings) -> Settings

internal val tabs = listOf("Profile", "Settings")
internal val modeGroups = listOf(
    mapOf(
        ColorSchemeMode.System to "System",
        ColorSchemeMode.Light to "Light",
        ColorSchemeMode.Dark to "Dark"
    ),
    mapOf(
        ColorSchemeMode.MonetSystem to "Dynamic (system)",
        ColorSchemeMode.MonetLight to "Dynamic (light)",
        ColorSchemeMode.MonetDark to "Dynamic (dark)"
    )
)

@Composable
internal fun rememberTabIcons() = remember {
    listOf(
        MiuixIcons.Symbol.Profile.toImageVector(),
        MiuixIcons.Symbol.SettingsFill.toImageVector()
    )
}

@Composable
fun SettingsTheme(
    value: Settings,
    content: @Composable () -> Unit
) {
    val controller = remember(value.mode) { ThemeController(colorSchemeMode = value.mode) }
    CompositionLocalProvider(
        LocalSquircleEnabled provides value.smoothCorners
    ) {
        MiuixTheme(
            controller = controller,
            content = content
        )
    }
}

@Composable
private fun settingsInsets() = WindowInsets.systemBars
    .union(WindowInsets.captionBar)
    .union(WindowInsets.displayCutout)

@Composable
fun SettingsApp(
    value: Settings,
    onChange: (SettingsUpdate) -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets? = null
) {
    SettingsTheme(
        value = value
    ) {
        SettingsScreen(
            value = value,
            onChange = onChange,
            modifier = modifier,
            windowInsets = windowInsets
        )
    }
}

@Composable
fun SettingsScreen(
    value: Settings,
    onChange: (SettingsUpdate) -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets? = null
) {
    SettingsHost(
        value = value,
        onChange = onChange,
        modifier = modifier,
        windowInsets = windowInsets
    )
}

internal class SettingsTab(
    val title: String,
    val list: LazyListState,
    val scroll: ScrollBehavior
)

// Retain interaction state above the style boundary. Each shell owns only its visual surfaces.
internal class SettingsPage(
    val value: Settings,
    val onChange: (SettingsUpdate) -> Unit,
    val safe: WindowInsets,
    val bottomInsets: WindowInsets?,
    val wide: Boolean,
    val expandRail: Boolean,
    val runtimeShaderSupported: Boolean,
    val navigation: TabNavigation,
    val editor: NameEditor,
    val profile: SettingsTab,
    val appearance: SettingsTab
) {
    val tab: Int get() = navigation.selectedPage
    val canNavigate: Boolean get() = !editor.editing && !editor.focus.active
    val blurActive = value.blurEnabled && runtimeShaderSupported
    val smoothCornersActive = value.smoothCorners && runtimeShaderSupported
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsHost(
    value: Settings,
    onChange: (SettingsUpdate) -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets? = null,
    runtimeShaderSupported: Boolean = isRuntimeShaderSupported(),
    shell: @Composable SettingsPage.() -> Unit = { Os3Shell() }
) {
    val navigation = rememberTabNavigation(rememberPagerState(initialPage = 1) { tabs.size })
    val editor = rememberNameEditor()
    val profile = SettingsTab(tabs[0], rememberLazyListState(), MiuixScrollBehavior())
    val appearance = SettingsTab(tabs[1], rememberLazyListState(), MiuixScrollBehavior())
    // Supply original insets. Only the breakpoint calculation needs explicit subtraction.
    val safe = windowInsets ?: settingsInsets()
    val consumed = remember { MutableWindowInsets() }
    val onConsumed = remember { { insets: WindowInsets -> consumed.insets = insets } }
    val padding = remember(safe) { safe.exclude(consumed) }.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onConsumedWindowInsetsChanged(onConsumed)
    ) {
        val left = padding.calculateLeftPadding(direction)
        val right = padding.calculateRightPadding(direction)
        val usableWidth = maxWidth - left - right
        val wide = ADAPTIVE_LAYOUT && usableWidth >= 600.dp &&
            (maxWidth >= 840.dp || maxHeight < maxWidth * 1.2f)
        val useDefaultBottomInsets = windowInsets == null && consumed.getBottom(density) == 0
        SettingsPage(
            value = value,
            onChange = onChange,
            safe = safe,
            bottomInsets = if (useDefaultBottomInsets) null else safe,
            wide = wide,
            expandRail = maxWidth >= 1200.dp,
            runtimeShaderSupported = runtimeShaderSupported,
            navigation = navigation,
            editor = editor,
            profile = profile,
            appearance = appearance
        ).shell()
    }
}

@Composable
internal fun rememberBodySource(enabled: Boolean): LayerBackdrop? =
    if (enabled) {
        rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    } else {
        null
    }

@Composable
internal fun Modifier.bottomBarPadding(
    insets: WindowInsets?,
    floating: Boolean
): Modifier {
    if (insets == null) {
        return this
    }
    val radius = getRoundedCorner()
    val gap = when {
        !floating -> (radius * 0.25f).coerceAtMost(21.dp)
        radius <= 0.dp -> 21.dp
        else -> (radius * 0.38f).coerceIn(12.dp, 28.dp)
    }
    val edges = insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    return windowInsetsPadding(edges.union(WindowInsets(bottom = gap)))
}

// Keep the draft at a stable call site, outside the popup host and its exit animation.
internal class NameEditor(
    val draft: TextFieldState,
    visible: MutableState<Boolean>
) {
    val focus = DialogFocus()
    var editing by visible
        private set
    val canSave by derivedStateOf { editing && draft.text.isNotBlank() }

    fun open(name: String) {
        draft.setTextAndPlaceCursorAtEnd(name)
        editing = true
    }

    fun dismiss() {
        editing = false
    }

    fun save(onChange: (SettingsUpdate) -> Unit) {
        if (!canSave) {
            return
        }
        val name = draft.text.toString().trim()
        editing = false
        onChange { it.copy(name = name) }
    }
}

@Composable
private fun rememberNameEditor(): NameEditor {
    val draft = rememberTextFieldState()
    val visible = rememberSaveable { mutableStateOf(false) }
    return remember(draft, visible) {
        NameEditor(
            draft = draft,
            visible = visible
        )
    }
}

// System insets are consumed once. A floating rail adds layout padding for both the title and rows.
internal fun Modifier.settingsContentPadding(
    horizontalInsets: WindowInsets,
    railPadding: PaddingValues?
): Modifier {
    val inset = windowInsetsPadding(horizontalInsets)
    return if (railPadding == null) inset else inset.padding(railPadding)
}

@Composable
internal fun SettingsPage.SettingsScaffold(
    horizontalInsets: WindowInsets,
    backdrop: LayerBackdrop?,
    topBar: @Composable SettingsTab.(LayerBackdrop?) -> Unit,
    bottomBar: @Composable () -> Unit,
    swipeEnabled: Boolean,
    railPadding: PaddingValues? = null,
    modePicker: @Composable () -> Unit
) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = safe.only(WindowInsetsSides.Bottom),
        bottomBar = bottomBar
    ) { outer ->
        // The fixed bottom bar samples the moving pages, including their headers.
        TabPager(
            state = navigation.state,
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop)),
            swipeEnabled = swipeEnabled
        ) { index ->
            val current = if (index == 0) profile else appearance
            val active = index == navigation.state.settledPage
            val focusManager = LocalFocusManager.current
            var hasFocus by remember { mutableStateOf(false) }
            // A preloaded page stays mounted. Release only focus still inside the outgoing page.
            LaunchedEffect(active) {
                if (!active && hasFocus) focusManager.clearFocus()
            }
            val body = rememberBodySource(blurActive)
            val bar = current.scroll.state
            val onOverscroll: (Float) -> Unit = remember(bar) { { bar.overscrollOffset = it } }
            Scaffold(
                modifier = Modifier
                    .focusProperties { onEnter = { if (!active) cancelFocusChange() } }
                    .onFocusChanged { hasFocus = it.hasFocus }
                    .focusGroup()
                    .then(if (active) Modifier else Modifier.clearAndSetSemantics { }),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0),
                topBar = { current.topBar(body) }
            ) { inner ->
                // Both scaffolds already account for consumed insets. Read their sizes in layout.
                val padding = remember(inner, outer) {
                    object : PaddingValues by inner {
                        override fun calculateBottomPadding() = outer.calculateBottomPadding()
                    }
                }
                // The recording already fills its background. Keep horizontal insets inside it.
                val surface = if (body == null) {
                    Modifier.background(MiuixTheme.colorScheme.surface)
                } else {
                    Modifier.layerBackdrop(body)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(surface)
                        .settingsContentPadding(
                            horizontalInsets = horizontalInsets,
                            railPadding = railPadding
                        ),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = current.list,
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                            // The bar scrolls first. The outer spring takes the remainder.
                            .overScrollVertical(onOffsetChanged = onOverscroll)
                            .nestedScroll(current.scroll.nestedScrollConnection)
                            .consumeWindowInsets(padding),
                        overscrollEffect = null,
                        contentPadding = padding
                    ) {
                        if (index == 1) {
                            item {
                                SmallTitle(text = "Appearance")
                            }
                        }

                        item {
                            Card(
                                modifier = Modifier.padding(
                                    start = 12.dp,
                                    top = if (index == 0) 12.dp else 0.dp,
                                    end = 12.dp,
                                    bottom = 12.dp
                                )
                            ) {
                                SettingsRows(index, modePicker)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPage.SettingsRows(index: Int, modePicker: @Composable () -> Unit) {
    if (index == 0) {
        ArrowPreference(
            title = "Display name",
            summary = value.name,
            modifier = editor.focus.triggerModifier(),
            onClick = { editor.open(value.name) },
            holdDownState = editor.editing
        )
    } else {
        modePicker()

        val reason = if (runtimeShaderSupported) null else "Not supported on this device"
        SwitchPreference(
            title = "Smooth corners",
            summary = reason,
            enabled = runtimeShaderSupported,
            checked = smoothCornersActive,
            onCheckedChange = { checked -> onChange { it.copy(smoothCorners = checked) } }
        )

        SwitchPreference(
            title = "Background blur",
            summary = reason,
            enabled = runtimeShaderSupported,
            checked = blurActive,
            onCheckedChange = { checked -> onChange { it.copy(blurEnabled = checked) } }
        )
    }
}
