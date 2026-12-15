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

package com.example.islandlyrics.ui.theme.material

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Returns Material 3 Expressive segmented list item shape for an item at [index] in a group of [count].
 * Outer corners use [outerRadius] while adjacent inner corners use [innerRadius].
 */
fun segmentedCardShape(
    index: Int,
    count: Int,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 4.dp,
): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(outerRadius)
    return when (index) {
        0 -> RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomStart = innerRadius,
            bottomEnd = innerRadius,
        )
        count - 1 -> RoundedCornerShape(
            topStart = innerRadius,
            topEnd = innerRadius,
            bottomStart = outerRadius,
            bottomEnd = outerRadius,
        )
        else -> RoundedCornerShape(innerRadius)
    }
}

internal data class ExpressiveGroupEntry(
    val containerColor: Color?,
    val content: @Composable () -> Unit,
)

class MaterialExpressiveGroupScope internal constructor() {
    internal val entries = mutableListOf<ExpressiveGroupEntry>()

    fun item(
        containerColor: Color? = null,
        content: @Composable () -> Unit,
    ) {
        entries += ExpressiveGroupEntry(containerColor = containerColor, content = content)
    }
}

/**
 * Renders a Material 3 Expressive segmented list group where each row lives in its own
 * rounded surface separated by [itemSpacing] with no internal dividers.
 */
@Composable
fun MaterialExpressiveGroup(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 2.dp,
    itemSpacing: Dp = 2.dp,
    outerRadius: Dp = 24.dp,
    innerRadius: Dp = 4.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: MaterialExpressiveGroupScope.() -> Unit,
) {
    val scope = MaterialExpressiveGroupScope().apply(content)
    val entries = scope.entries
    if (entries.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        entries.forEachIndexed { index, entry ->
            val shape = segmentedCardShape(
                index = index,
                count = entries.size,
                outerRadius = outerRadius,
                innerRadius = innerRadius,
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape),
                shape = shape,
                color = entry.containerColor ?: containerColor,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                entry.content()
            }
        }
    }
}

/**
 * Material 3 Expressive Switch with checkmark icon inside the active thumb.
 */
@Composable
fun MaterialExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}
