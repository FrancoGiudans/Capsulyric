package demo.settings

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.glass.rememberGlassSearchBarAlpha
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.Symbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

enum class SearchEntry { TopBar, SettingsRow }

data class SearchGroup(
    val id: String,
    val title: String,
    val rows: List<SearchItem>
)

data class SearchItem(
    val id: String,
    val title: String,
    val summary: String? = null
) {
    internal fun matches(query: String): Boolean =
        title.contains(query, ignoreCase = true) ||
            summary?.contains(query, ignoreCase = true) == true
}

private data class SearchExit(
    val query: String,
    val resultId: String?
)

// The overlay blocks touch through its exit. Each layer owns focus and semantics only while active.
private fun Modifier.searchLayer(active: Boolean) = this
    .focusProperties {
        onEnter = {
            if (!active) {
                cancelFocusChange()
            }
        }
    }
    .focusGroup()
    .then(if (active) Modifier else Modifier.clearAndSetSemantics { })

private const val SEARCH_STATUS = "search_status"

// Both lists use the same titles, row keys and joined card edges from GroupedSettings.kt.
private fun LazyListScope.searchGroups(
    groups: List<SearchGroup>,
    enabled: Boolean,
    onResult: (String) -> Unit
) {
    for (group in groups) {
        settingsGroup(
            group = group.id,
            title = group.title,
            rows = group.rows,
            id = { it.id }
        ) { row ->
            ArrowPreference(
                title = row.title,
                summary = row.summary,
                enabled = enabled,
                onClick = { onResult(row.id) }
            )
        }
    }
}

@Composable
fun GlassSearch(
    groups: List<SearchGroup>,
    blurActive: Boolean,
    onResult: (id: String) -> Unit,
    modifier: Modifier = Modifier,
    entry: SearchEntry = SearchEntry.TopBar
) {
    val trigger = remember { FocusRequester() }
    val queryState = remember { TextFieldState() }
    var expanded by remember { mutableStateOf(false) }
    var exit by remember { mutableStateOf<SearchExit?>(null) }
    var recent by rememberSaveable { mutableStateOf("") }

    fun close(resultId: String? = null) {
        if (!expanded) {
            return
        }
        // rc07 clears the field on both transitions. Snapshot the query for the exit animation.
        val query = queryState.text.toString()
        if (query.isNotBlank()) {
            recent = query
        }
        exit = SearchExit(
            query = query,
            resultId = resultId
        )
        expanded = false
    }

    val safe = WindowInsets.systemBars
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
    val horizontal = Modifier.windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal))
    val browsing = rememberLazyListState()
    val scroll = MiuixScrollBehavior()
    val pageAlpha = rememberGlassSearchBarAlpha(expanded)
    val backdrop = if (blurActive) {
        rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    } else {
        null
    }
    val open = {
        exit = null
        expanded = true
    }

    // Only the browsing page fades. Search is a sibling with its own transition and list.
    Box(modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .graphicsLayer { alpha = pageAlpha.value }
                .searchLayer(active = !expanded),
            contentWindowInsets = safe.only(WindowInsetsSides.Vertical),
            topBar = {
                GlassTopAppBar(
                    title = "Settings",
                    scrollBehavior = scroll,
                    isContentScrolled = browsing.canScrollBackward,
                    backdrop = backdrop,
                    progressiveBlur = blurActive,
                    contentModifier = Modifier.glassSearchBarTransition(expanded, blurActive) { 1f },
                    actions = {
                        if (entry == SearchEntry.TopBar) {
                            GlassIconButton(onClick = open, modifier = Modifier.focusRequester(trigger)) {
                                Symbol(
                                    symbol = MiuixIcons.Symbol.Search,
                                    contentDescription = "Search settings",
                                    modifier = Modifier.size(28.dp),
                                    tint = MiuixTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                state = browsing,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (backdrop == null) Modifier else Modifier.layerBackdrop(backdrop))
                    .then(horizontal)
                    .overScrollVertical(onOffsetChanged = { scroll.state.overscrollOffset = it })
                    .nestedScroll(scroll.nestedScrollConnection)
                    .consumeWindowInsets(padding),
                userScrollEnabled = !expanded,
                overscrollEffect = null,
                contentPadding = padding
            ) {
                if (entry == SearchEntry.SettingsRow) {
                    item {
                        Card(modifier = Modifier.padding(12.dp)) {
                            ArrowPreference(
                                title = "Search settings",
                                modifier = Modifier.focusRequester(trigger),
                                enabled = !expanded,
                                onClick = open
                            )
                        }
                    }
                }
                searchGroups(groups, enabled = !expanded, onResult = onResult)
            }
        }

        SearchResults(
            groups = groups,
            expanded = expanded,
            exit = exit,
            recent = recent,
            queryState = queryState,
            safe = safe,
            horizontal = horizontal,
            blurActive = blurActive,
            onClose = ::close
        )
    }

    exit?.let { action ->
        val currentOnResult by rememberUpdatedState(onResult)
        LaunchedEffect(action) {
            // Let the overlay release focus before returning it or opening a detail.
            withFrameNanos { }
            if (action.resultId != null) {
                currentOnResult(action.resultId)
            } else if (entry == SearchEntry.TopBar || browsing.firstVisibleItemIndex == 0) {
                trigger.requestFocus()
            }
        }
    }
}

@Composable
private fun SearchResults(
    groups: List<SearchGroup>,
    expanded: Boolean,
    exit: SearchExit?,
    recent: String,
    queryState: TextFieldState,
    safe: WindowInsets,
    horizontal: Modifier,
    blurActive: Boolean,
    onClose: (String?) -> Unit
) {
    val resultList = rememberLazyListState()
    val top = safe.asPaddingValues().calculateTopPadding() + GlassSearchOverlayDefaults.BarHeight +
        GlassSearchOverlayDefaults.VerticalPadding * 2
    var bouncePx by remember { mutableFloatStateOf(0f) }
    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = { onClose(null) },
        scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding,
        modifier = Modifier.searchLayer(active = expanded),
        horizontalInsetsModifier = horizontal,
        label = "Setting name or description",
        topInsets = safe.only(WindowInsetsSides.Top),
        blurEnabled = blurActive,
        queryState = queryState,
        scrollOffset = {
            // Group headings scroll under the bar just like rows. History and prompts stay flat.
            val first = resultList.layoutInfo.visibleItemsInfo.firstOrNull()
            when {
                first == null || first.key == SEARCH_STATUS -> 0f
                resultList.firstVisibleItemIndex == 0 ->
                    resultList.firstVisibleItemScrollOffset - bouncePx
                else -> Float.MAX_VALUE
            }
        }
    ) { text ->
        // Freeze the inputs during exit. The overlay releases this cache when it closes.
        val query = (exit?.query ?: text).trim()
        val source = if (expanded) groups else remember { groups }
        val results = remember(source, query) {
            if (query.isEmpty()) return@remember emptyList<SearchGroup>()
            source.mapNotNull { group ->
                val matches = group.rows.filter { it.matches(query) }
                if (matches.isEmpty()) null else group.copy(rows = matches)
            }
        }
        LaunchedEffect(query) {
            // A broader query can insert a group before the previous first heading.
            resultList.requestScrollToItem(0)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(horizontal)
                .windowInsetsPadding(safe.only(WindowInsetsSides.Bottom))
                .overScrollVertical(onOffsetChanged = { bouncePx = it }),
            state = resultList,
            overscrollEffect = null,
            contentPadding = PaddingValues(top = top)
        ) {
            if (results.isNotEmpty()) {
                searchGroups(results, enabled = expanded, onResult = onClose)
            } else {
                item(key = SEARCH_STATUS) {
                    if (query.isEmpty() && recent.isNotEmpty()) {
                        Card(modifier = Modifier.padding(12.dp)) {
                            ArrowPreference(
                                title = "Restore last search",
                                summary = recent,
                                enabled = expanded,
                                onClick = { queryState.setTextAndPlaceCursorAtEnd(recent) }
                            )
                        }
                    } else {
                        Text(
                            text = if (query.isEmpty()) {
                                "Enter a search term"
                            } else {
                                "No matching settings. Try a different term."
                            },
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
