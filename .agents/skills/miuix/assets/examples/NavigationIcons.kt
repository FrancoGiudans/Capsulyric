package demo.settings

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.NotesFill
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector

@Composable
fun GoBack(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val layoutDirection = LocalLayoutDirection.current
    IconButton(
        onClick = onBack,
        modifier = modifier
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
            contentDescription = "Back",
            modifier = Modifier.graphicsLayer {
                scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
            }
        )
    }
}

// TopAppBar.actions already lays out the borderless buttons in a row.
@Composable
internal fun RowScope.NotesActions(
    onSearch: () -> Unit,
    onMore: (() -> Unit)? = null
) {
    IconButton(
        onClick = onSearch
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
            contentDescription = "Search",
            modifier = Modifier.size(24.dp)
        )
    }

    if (onMore != null) {
        IconButton(
            onClick = onMore
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                contentDescription = "More options",
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun NotesTabs(
    selected: Int,
    select: (Int) -> Unit
) {
    val home = remember { MiuixIcons.Symbol.HomeFill.toImageVector() }
    val notes = remember { MiuixIcons.Symbol.NotesFill.toImageVector() }
    NavigationBar {
        NavigationBarItem(
            selected = selected == 0,
            onClick = { select(0) },
            icon = home,
            label = "Home"
        )
        NavigationBarItem(
            selected = selected == 1,
            onClick = { select(1) },
            icon = notes,
            label = "Notes"
        )
    }
}
