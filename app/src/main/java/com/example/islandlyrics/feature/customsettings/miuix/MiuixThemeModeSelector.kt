// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// Adapted from miuix v0.9.5-rc06 ThemeSettingsPage.kt for Capsulyric.
// Uses localized labels, the available pane width and app-owned theme selection.

package com.example.islandlyrics.feature.customsettings.miuix

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MiuixThemeModeSelector(
    isDark: Boolean,
    onSelectDark: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ThemeModeCard(dark = false, isSelected = !isDark, wide = wide) { onSelectDark(false) }
            ThemeModeCard(dark = true, isSelected = isDark, wide = wide) { onSelectDark(true) }
        }
    }
}

@Composable
private fun RowScope.ThemeModeCard(
    dark: Boolean,
    isSelected: Boolean,
    wide: Boolean,
    onClick: () -> Unit
) {
    val colors = MiuixTheme.colorScheme
    Card(
        modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        onClick = onClick
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(
                    width = 3.dp,
                    color = if (isSelected) colors.primary else Color.Transparent,
                    cornerRadius = 26.dp
                )
                .padding(6.dp)
                .aspectRatio(if (wide) 2f else 1f)
                .squircleClip(20.dp)
                .themeIllustration(dark, wide)
        )
        Text(
            text = stringResource(if (dark) R.string.settings_theme_dark_mode else R.string.settings_theme_light_mode),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (isSelected) colors.primary else colors.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

private fun Modifier.themeIllustration(dark: Boolean, wide: Boolean) = drawWithCache {
    val background = Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA)))
    val panel = (if (dark) Color.Black else Color.White).copy(alpha = 0.2f)
    val line = if (dark) Color.White.copy(alpha = 0.35f) else Color(0xFF285ABC).copy(alpha = 0.6f)

    // Scale the upstream 680 × 680 illustration independently of the selection border.
    val width = size.width * if (wide) 0.7f else 1f
    val left = (size.width - width) / 2f
    val x = width / 680f
    val y = size.height / 680f
    val panelCorner = CornerRadius(44f * minOf(x, y))
    val lineCorner = CornerRadius(12f * minOf(x, y))
    val lineX = left + 112f * x

    fun DrawScope.drawPanel(top: Float) {
        drawRoundRect(panel, Offset(left + 48f * x, top * y), Size(584f * x, 176f * y), panelCorner)
        drawRoundRect(line, Offset(lineX, (top + 52f) * y), Size(460f * x, 24f * y), lineCorner)
        drawRoundRect(line, Offset(lineX, (top + 100f) * y), Size(312f * x, 24f * y), lineCorner)
    }

    onDrawBehind {
        drawRect(brush = background)
        drawPanel(148f)
        drawPanel(356f)
    }
}
