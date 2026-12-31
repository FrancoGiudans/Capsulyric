package demo.settings

import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Short group: the parent supplies 12.dp on both sides and spacing between groups.
@Composable
internal fun InsetSettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
    ) {
        SmallTitle(
            text = title,
            insideMargin = PaddingValues(
                horizontal = 16.dp,
                vertical = 8.dp
            )
        )

        Card(content = content)
    }
}

// Long group: the list has no horizontal padding or spacing between items.
internal fun <T> LazyListScope.settingsGroup(
    group: String,
    title: String,
    rows: List<T>,
    id: (T) -> String,
    row: @Composable (T) -> Unit
) {
    if (rows.isEmpty()) {
        return
    }

    item(
        key = "title:$group",
        contentType = "title"
    ) {
        SmallTitle(text = title)
    }

    itemsIndexed(
        items = rows,
        key = { _, item -> "row:${group.length}:$group:${id(item)}" },
        contentType = { _, _ -> "setting" }
    ) { index, item ->
        val colors = MiuixTheme.colorScheme
        val last = index == rows.lastIndex
        val surface = Modifier.cardSegmentSurface(
            isFirst = index == 0,
            isLast = last,
            color = colors.surfaceContainer,
            outerBottomPadding = if (last) 12.dp else 0.dp
        )

        CompositionLocalProvider(
            LocalContentColor provides colors.onSurfaceContainer
        ) {
            Column(
                modifier = surface
            ) {
                row(item)
            }
        }
    }
}

internal class CardItem(
    val key: String,
    // Null marks a persistent anchor row that can own a rounded outer edge.
    val visible: Boolean? = null,
    val content: @Composable ColumnScope.() -> Unit
)

private val cardItemEnter = fadeIn() + expandVertically()
private val cardItemExit = fadeOut() + shrinkVertically()

private fun Modifier.cardSegmentSeam(
    color: Color,
    overlapBottom: Boolean
): Modifier {
    if (!overlapBottom || color.alpha != 1f) {
        return this
    }
    return drawBehind {
        if (size.height > 0f) {
            val y = (size.height - 2f).coerceAtLeast(0f)
            drawRect(
                color = color,
                topLeft = Offset(x = 0f, y = y),
                size = Size(
                    width = size.width,
                    height = size.height + 2f - y
                )
            )
        }
    }
}

@Composable
private fun Modifier.cardSegmentSurface(
    isFirst: Boolean,
    isLast: Boolean,
    color: Color,
    outerTopPadding: Dp = 0.dp,
    outerBottomPadding: Dp = 0.dp
): Modifier {
    val base = this
        .fillMaxWidth()
        .padding(
            start = 12.dp,
            top = outerTopPadding,
            end = 12.dp,
            bottom = outerBottomPadding
        )
        .cardSegmentSeam(
            color = color,
            overlapBottom = !isLast
        )
    if (!isFirst && !isLast) {
        return base.background(color)
    }
    val top = if (isFirst) 16.dp else 0.dp
    val bottom = if (isLast) 16.dp else 0.dp
    return base.squircleSurface(
        color = color,
        topStart = top,
        topEnd = top,
        bottomEnd = bottom,
        bottomStart = bottom
    )
}

// Dynamic group: merges hideable leading/trailing rows with the nearest persistent anchor.
internal fun LazyListScope.groupedCardItems(
    keyPrefix: String,
    items: List<CardItem>,
    outerTopPadding: Dp = 0.dp,
    outerBottomPadding: Dp = 12.dp,
    animateItems: Boolean = true
) {
    val firstAnchor = items.indexOfFirst { it.visible == null }
    val lastAnchor = items.indexOfLast { it.visible == null }
    val animatePlacement = animateItems && items.all { it.visible == null }
    var start = 0
    while (start < items.size) {
        val end = when {
            firstAnchor == lastAnchor -> items.lastIndex
            start == 0 -> firstAnchor
            start == lastAnchor -> items.lastIndex
            else -> start
        }
        val first = start
        item(
            key = "${keyPrefix.length}:$keyPrefix:${items[first].key}",
            contentType = "card_segment"
        ) {
            CardItemSegment(
                items = items,
                modifier = if (animatePlacement) Modifier.animateItem() else Modifier,
                first = first,
                last = end,
                outerTopPadding = outerTopPadding,
                outerBottomPadding = outerBottomPadding
            )
        }
        start = end + 1
    }
}

@Composable
private fun CardItemSegment(
    items: List<CardItem>,
    modifier: Modifier = Modifier,
    first: Int = 0,
    last: Int = items.lastIndex,
    outerTopPadding: Dp = 0.dp,
    outerBottomPadding: Dp = 0.dp
) {
    if (first > last) {
        return
    }
    val isFirst = first == 0
    val isLast = last == items.lastIndex
    val firstItem = items[first]
    val content: @Composable ColumnScope.() -> Unit =
        if (first == last && firstItem.visible == null) {
            firstItem.content
        } else {
            {
                for (index in first..last) {
                    val item = items[index]
                    key(item.key) {
                        val visible = item.visible
                        if (visible == null) {
                            item.content(this)
                        } else {
                            CapturedAnimatedVisibility(
                                visible = visible,
                                enter = cardItemEnter,
                                exit = cardItemExit
                            ) {
                                Column(content = item.content)
                            }
                        }
                    }
                }
            }
        }
    val segment: @Composable () -> Unit = {
        val colors = MiuixTheme.colorScheme
        CompositionLocalProvider(
            LocalContentColor provides colors.onSurfaceContainer
        ) {
            Column(
                modifier = modifier.cardSegmentSurface(
                    isFirst = isFirst,
                    isLast = isLast,
                    color = colors.surfaceContainer,
                    outerTopPadding = if (isFirst) outerTopPadding else 0.dp,
                    outerBottomPadding = if (isLast) outerBottomPadding else 0.dp
                ),
                content = content
            )
        }
    }
    val canCollapse = (isFirst || isLast) && (first..last).all { items[it].visible != null }
    if (canCollapse) {
        CapturedAnimatedVisibility(
            visible = (first..last).any { items[it].visible == true },
            enter = cardItemEnter,
            exit = cardItemExit,
            content = segment
        )
    } else {
        segment()
    }
}
