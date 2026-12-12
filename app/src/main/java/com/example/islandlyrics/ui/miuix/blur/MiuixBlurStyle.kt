/*
 * This file is part of Capsulyric (IslandLyrics).
 * Portions of this file are derived from or based on compose-miuix-ui/miuix
 * (https://github.com/compose-miuix-ui/miuix), version 0.9.4.
 *
 * Original: Copyright 2025, compose-miuix-ui contributors
 * Original license: Apache License 2.0 (full text: LICENSES/Apache-2.0.txt)
 *
 * Upstream source: miuix-blur style APIs: BlurDefaults, BlurColors, BlendColorEntry, textureBlur, Highlight, BloomStroke, LightSource
 *
 * Modifications by FrancoGiudans for Capsulyric (IslandLyrics):
 *   - Custom blur color/highlight presets built on miuix-blur defaults.
 */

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

package com.example.islandlyrics.ui.miuix.blur

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal object MiuixBlurStyleDefaults {
    const val BlurRadius = 25f
    const val Contrast = 1f
    const val Saturation = 1f
    const val NoiseCoefficient = 0.0044f
    const val DialogBlurRadius = 72f
    const val DialogBrightness = 0f
    const val DialogContrast = 1.06f
    const val DialogSaturation = 1.1f
    const val DialogSurfaceAlpha = 0.6f
    const val DialogSurfaceVariantAlpha = 0.16f
    const val DialogNoiseCoefficient = 0.0045f
    const val DialogBorderAlpha = 0.06f

    const val BottomSheetBlurRadius = 72f
    const val BottomSheetNoiseCoefficient = 0.0045f
    const val BottomSheetBorderAlpha = 0.06f

    const val SnackbarBlurRadius = 72f
    const val SnackbarNoiseCoefficient = 0.0045f
}

internal enum class MiuixBlurEdgeSize {
    BIG,
    MIDDLE,
    SMALL,
}

@Composable
internal fun miuixBlurColors(
    surfaceColor: Color,
    @Suppress("UNUSED_PARAMETER")
    surfaceVariantColor: Color = MiuixTheme.colorScheme.surfaceVariant,
): BlurColors = BlurColors(
    blendColors = listOf(
        BlendColorEntry(color = surfaceColor.copy(alpha = 0.8f))
    )
)

@Composable
internal fun miuixDialogBlurColors(
    surfaceColor: Color,
    surfaceVariantColor: Color = surfaceColor,
): BlurColors {
    return BlurColors(
        blendColors = listOf(
            BlendColorEntry(
                surfaceColor.copy(alpha = MiuixBlurStyleDefaults.DialogSurfaceAlpha),
                BlurBlendMode.SrcOver
            ),
            BlendColorEntry(
                surfaceVariantColor.copy(alpha = MiuixBlurStyleDefaults.DialogSurfaceVariantAlpha),
                BlurBlendMode.SoftLight
            )
        ),
        brightness = MiuixBlurStyleDefaults.DialogBrightness,
        contrast = MiuixBlurStyleDefaults.DialogContrast,
        saturation = MiuixBlurStyleDefaults.DialogSaturation
    )
}

@Composable
internal fun miuixBlurEdgeStroke(
    surfaceColor: Color,
    size: MiuixBlurEdgeSize = MiuixBlurEdgeSize.MIDDLE,
): EdgeStroke? {
    if (!LocalMiuixBlurEdgeHighlightEnabled.current) {
        return null
    }
    val isLight = surfaceColor.luminance() > 0.5f
    return when (size) {
        MiuixBlurEdgeSize.BIG -> if (isLight) EdgeStrokes.BigLight else EdgeStrokes.BigDark
        MiuixBlurEdgeSize.MIDDLE -> if (isLight) EdgeStrokes.MiddleLight else EdgeStrokes.MiddleDark
        MiuixBlurEdgeSize.SMALL -> if (isLight) EdgeStrokes.SmallLight else EdgeStrokes.SmallDark
    }
}

@Composable
internal fun isMiuixBlurEdgeHighlightActive(blurEnabled: Boolean): Boolean =
    blurEnabled && LocalMiuixBlurEdgeHighlightEnabled.current && isRuntimeShaderSupported()

@Composable
internal fun Modifier.miuixSurfaceBlur(
    enabled: Boolean,
    backdrop: Backdrop?,
    shape: Shape,
    fallbackColor: Color,
    blurRadius: Float = MiuixBlurStyleDefaults.BlurRadius,
    noiseCoefficient: Float = MiuixBlurStyleDefaults.NoiseCoefficient,
    surfaceVariantColor: Color = MiuixTheme.colorScheme.surfaceVariant,
    colors: BlurColors = miuixBlurColors(
        surfaceColor = fallbackColor,
        surfaceVariantColor = surfaceVariantColor
    ),
    showEdgeHighlight: Boolean = true,
    edgeSize: MiuixBlurEdgeSize = MiuixBlurEdgeSize.MIDDLE,
): Modifier {
    return if (enabled && backdrop != null && isRenderEffectSupported()) {
        val stroke = if (showEdgeHighlight) miuixBlurEdgeStroke(fallbackColor, edgeSize) else null
        textureBlur(
            backdrop = backdrop,
            shape = shape,
            blurRadius = blurRadius,
            noiseCoefficient = noiseCoefficient,
            colors = colors,
        ).let { if (stroke != null) it.edgeStroke(shape = shape, stroke = stroke) else it }
    } else {
        background(fallbackColor, shape)
    }
}

internal fun Modifier.miuixBottomSheetEdgeStroke(
    shape: Shape,
    stroke: EdgeStroke?,
): Modifier = if (stroke == null) {
    this
} else {
    drawWithCache {
        val extraBottomPx = (stroke.width + stroke.bevel).toPx() + 1f
        val strokeSize = Size(size.width, size.height + extraBottomPx)
        val strokeDrawScope = CanvasDrawScope()
        onDrawWithContent {
            drawContent()
            clipRect {
                drawIntoCanvas { canvas ->
                    strokeDrawScope.draw(
                        density = this,
                        layoutDirection = layoutDirection,
                        canvas = canvas,
                        size = strokeSize,
                    ) {
                        drawEdgeStroke(shape = shape, stroke = stroke)
                    }
                }
            }
        }
    }
}

