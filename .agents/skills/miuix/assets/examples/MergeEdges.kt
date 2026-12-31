package demo.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.LayoutDirection

internal fun mergeEdges(
    inner: PaddingValues,
    outer: PaddingValues
): PaddingValues = object : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) =
        maxOf(
            inner.calculateLeftPadding(layoutDirection),
            outer.calculateLeftPadding(layoutDirection)
        )

    override fun calculateRightPadding(layoutDirection: LayoutDirection) =
        maxOf(
            inner.calculateRightPadding(layoutDirection),
            outer.calculateRightPadding(layoutDirection)
        )

    override fun calculateTopPadding() = maxOf(
        inner.calculateTopPadding(),
        outer.calculateTopPadding()
    )

    override fun calculateBottomPadding() = maxOf(
        inner.calculateBottomPadding(),
        outer.calculateBottomPadding()
    )
}
