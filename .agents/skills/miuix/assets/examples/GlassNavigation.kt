package demo.settings

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassActionBar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollHorizontal

// Keep both bars in the bottom slot. A contextual action never changes the active destination.
@Composable
internal fun GlassSelectionBars(
    destinations: List<GlassNavigationItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    actions: List<GlassNavigationItem>,
    selecting: Boolean,
    onAction: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        GlassNavigationBar(
            items = destinations,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = backdrop,
            visible = !selecting,
            capsuleMaxWidth = GlassNavigationBarDefaults.maxWidth(destinations.size)
        )

        GlassActionBar(
            items = actions,
            onAction = onAction,
            backdrop = backdrop,
            visible = selecting,
            enterDelayMillis = 100L
        )
    }
}

// GlassTopAppBar.navigationIcon supplies the glass material and button diameter.
@Composable
internal fun GlassBackButton(
    label: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val direction = LocalLayoutDirection.current
    GlassIconButton(
        onClick = onBack,
        modifier = modifier
    ) {
        Symbol(
            symbol = MiuixIcons.Symbol.ChevronBackward,
            contentDescription = label,
            modifier = Modifier
                .size(28.dp)
                .graphicsLayer {
                    scaleX = if (direction == LayoutDirection.Rtl) -1f else 1f
                },
            tint = MiuixTheme.colorScheme.onSurface
        )
    }
}

// Separate neighboring glass surfaces without adding space at either end.
@Composable
internal fun GlassNotesActions(
    onSearch: () -> Unit,
    onMore: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GlassIconButton(
            onClick = onSearch
        ) {
            Symbol(
                symbol = MiuixIcons.Symbol.Search,
                contentDescription = "Search",
                modifier = Modifier.size(28.dp),
                tint = MiuixTheme.colorScheme.onSurface
            )
        }

        if (onMore != null) {
            GlassIconButton(
                onClick = onMore
            ) {
                Symbol(
                    symbol = MiuixIcons.Symbol.More,
                    contentDescription = "More options",
                    modifier = Modifier.size(28.dp),
                    tint = MiuixTheme.colorScheme.onSurface
                )
            }
        }
    }
}

// In GlassTopAppBar.bottomContent, the tab row handles horizontal scrolling internally.
@Composable
internal fun GlassHeaderTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(
        LocalOverscrollFactory provides null
    ) {
        GlassScrollableTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = backdrop,
            modifier = modifier
                .fillMaxWidth()
                .overScrollHorizontal(),
            contentPadding = PaddingValues(horizontal = 16.dp)
        )
    }
}
