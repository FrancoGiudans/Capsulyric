/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 */

package com.example.islandlyrics.feature.customsettings.material

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.customsettings.CustomSettingsAction

internal enum class MaterialThemeMode(@StringRes val labelRes: Int, val darkOverride: Boolean?) {
    FOLLOW_SYSTEM(R.string.oobe_theme_follow_system, null),
    LIGHT(R.string.oobe_theme_light, false),
    DARK(R.string.oobe_theme_dark, true);

    fun switchTo(target: MaterialThemeMode, dispatch: (CustomSettingsAction) -> Unit) {
        if (target == this) return
        // Store the manual choice before disabling follow-system, which applies it immediately.
        target.darkOverride?.let { dispatch(CustomSettingsAction.SetDarkMode(it)) }
        dispatch(CustomSettingsAction.SetFollowSystem(target == FOLLOW_SYSTEM))
    }

    companion object {
        fun from(followSystem: Boolean, darkMode: Boolean): MaterialThemeMode = when {
            followSystem -> FOLLOW_SYSTEM
            darkMode -> DARK
            else -> LIGHT
        }
    }
}

@Composable
internal fun MaterialThemeModeSelector(
    selected: MaterialThemeMode,
    lightScheme: ColorScheme,
    darkScheme: ColorScheme,
    onSelect: (MaterialThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(stringResource(R.string.oobe_personalize_theme_mode), style = MaterialTheme.typography.bodyLarge)
        BoxWithConstraints(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 480.dp).fillMaxWidth()) {
            val stacked = maxWidth < 224.dp * LocalDensity.current.fontScale
            val group = Modifier.fillMaxWidth().selectableGroup()

            @Composable
            fun Option(mode: MaterialThemeMode, modifier: Modifier) {
                val checked = mode == selected
                val colors = MaterialTheme.colorScheme
                val item = modifier.clip(MaterialTheme.shapes.large).selectable(
                    selected = checked, role = Role.RadioButton, onClick = { onSelect(mode) }
                )
                val content: @Composable () -> Unit = {
                    Canvas(
                        (if (stacked) Modifier.width(88.dp).height(60.dp) else Modifier.fillMaxWidth().height(74.dp))
                            .border(
                                width = 2.dp,
                                color = if (checked) colors.primary else Color.Transparent,
                                shape = MaterialTheme.shapes.large
                            )
                            .padding(5.dp)
                            .clip(MaterialTheme.shapes.medium)
                    ) {
                        when (mode) {
                            MaterialThemeMode.LIGHT -> drawThemePreview(lightScheme)
                            MaterialThemeMode.DARK -> drawThemePreview(darkScheme)
                            MaterialThemeMode.FOLLOW_SYSTEM -> {
                                clipRect(right = center.x) { drawThemePreview(lightScheme) }
                                clipRect(left = center.x) { drawThemePreview(darkScheme) }
                            }
                        }
                    }
                    Text(
                        text = stringResource(mode.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (checked) colors.primary else colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                if (stacked) {
                    Row(item, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { content() }
                } else {
                    Column(item, Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) { content() }
                }
            }

            if (stacked) {
                Column(group, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MaterialThemeMode.entries.forEach { Option(it, Modifier.fillMaxWidth()) }
                }
            } else {
                Row(group, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MaterialThemeMode.entries.forEach { Option(it, Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun DrawScope.drawThemePreview(scheme: ColorScheme) {
    val w = size.width
    val h = size.height
    drawRect(scheme.surface)
    drawRoundRect(
        color = scheme.secondaryContainer,
        topLeft = Offset(w * .1f, h * .16f),
        size = Size(w * .8f, h * .36f),
        cornerRadius = CornerRadius(h * .18f)
    )
    fun bar(index: Int, halfHeight: Float) {
        val x = center.x + index * h * .095f
        drawLine(
            scheme.primary, Offset(x, h * (.34f - halfHeight)), Offset(x, h * (.34f + halfHeight)),
            strokeWidth = h * .045f, cap = StrokeCap.Round
        )
    }
    bar(-2, .035f)
    bar(-1, .09f)
    bar(0, .055f)
    bar(1, .075f)
    bar(2, .035f)
    fun lyricLine(y: Float, end: Float, alpha: Float) {
        drawLine(
            scheme.onSurfaceVariant, Offset(w * .12f, h * y), Offset(w * end, h * y),
            strokeWidth = h * .065f, cap = StrokeCap.Round, alpha = alpha
        )
    }
    lyricLine(y = .66f, end = .74f, alpha = .62f)
    lyricLine(y = .8f, end = .52f, alpha = .34f)
}
