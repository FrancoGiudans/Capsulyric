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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.MiuixMaterialStyle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.GlassBlur
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * HyperOS 4 dual-card material selector distinguishing [MiuixMaterialStyle.SOFT_GLASS]
 * (refraction + dispersion via `miuix-glass`) from [MiuixMaterialStyle.FROSTED_GLASS]
 * (classic Gaussian frost via `miuix-blur`).
 */
@Composable
fun MiuixVisualStyleSelector(
    selectedStyle: MiuixMaterialStyle,
    onSelectStyle: (MiuixMaterialStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_visual_style_title),
            style = MiuixTheme.textStyles.headline1,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.settings_visual_style_desc),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VisualStylePreviewCard(
                label = stringResource(R.string.settings_visual_style_soft_glass),
                style = MiuixMaterialStyle.SOFT_GLASS,
                selected = selectedStyle == MiuixMaterialStyle.SOFT_GLASS,
                isDark = isDark,
                onClick = { onSelectStyle(MiuixMaterialStyle.SOFT_GLASS) },
                modifier = Modifier.weight(1f),
            )
            VisualStylePreviewCard(
                label = stringResource(R.string.settings_visual_style_frosted_glass),
                style = MiuixMaterialStyle.FROSTED_GLASS,
                selected = selectedStyle == MiuixMaterialStyle.FROSTED_GLASS,
                isDark = isDark,
                onClick = { onSelectStyle(MiuixMaterialStyle.FROSTED_GLASS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun VisualStylePreviewCard(
    label: String,
    style: MiuixMaterialStyle,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerShape = RoundedCornerShape(22.dp)
    val innerShape = RoundedCornerShape(18.dp)
    val borderColor = if (selected) MiuixTheme.colorScheme.primary else Color.Transparent
    val labelColor = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface
    val previewBackdrop = rememberLayerBackdrop(
        backgroundColor = if (isDark) Color(0xFF103E8A) else Color(0xFF53B2F6),
    )
    val capsuleGlassShape = remember {
        GlassShape(
            topStart = CornerSize(50),
            topEnd = CornerSize(50),
            bottomEnd = CornerSize(50),
            bottomStart = CornerSize(50),
        )
    }

    Column(
        modifier = modifier
            .clip(outerShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 2.5.dp, color = borderColor, shape = outerShape)
                .padding(4.5.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.12f)
                    .clip(innerShape),
                contentAlignment = Alignment.Center,
            ) {
                // Only the wallpaper canvas is recorded into previewBackdrop so the sibling glass
                // capsule samples the ribbon artwork cleanly without self-sampling.
                VisualStyleRibbonBackdrop(
                    isDark = isDark,
                    modifier = Modifier
                        .matchParentSize()
                        .layerBackdrop(previewBackdrop),
                )

                val capsuleModifier = when (style) {
                    MiuixMaterialStyle.SOFT_GLASS -> {
                        if (isRuntimeShaderSupported()) {
                            val softGlassStyle = remember(isDark) {
                                GlassDefaults.style(isDark).copy(
                                    blur = GlassBlur(small = 8f, big = 360f),
                                )
                            }
                            Modifier.glassPanel(
                                backdrop = previewBackdrop,
                                shape = capsuleGlassShape,
                                style = softGlassStyle,
                                material = null,
                                stroke = GlassEdgeStrokes.forTheme(isDark),
                                shadow = GlassShadows.Regular,
                                shading = true,
                            )
                        } else {
                            Modifier
                                .clip(CircleShape)
                                .background(
                                    color = if (isDark) {
                                        Color(0xFF8CC8FF).copy(alpha = 0.24f)
                                    } else {
                                        Color.White.copy(alpha = 0.34f)
                                    },
                                    shape = CircleShape,
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.6f),
                                    shape = CircleShape,
                                )
                        }
                    }

                    MiuixMaterialStyle.FROSTED_GLASS -> {
                        val blendTint = if (isDark) {
                            Color(0xFF1A2538).copy(alpha = 0.52f)
                        } else {
                            Color.White.copy(alpha = 0.42f)
                        }
                        if (isRenderEffectSupported()) {
                            Modifier
                                .textureBlur(
                                    backdrop = previewBackdrop,
                                    shape = CircleShape,
                                    blurRadius = 24f,
                                    noiseCoefficient = 0.015f,
                                    colors = BlurColors(
                                        blendColors = listOf(BlendColorEntry(color = blendTint))
                                    ),
                                )
                                .edgeStroke(
                                    shape = CircleShape,
                                    stroke = if (isDark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight,
                                )
                        } else {
                            Modifier
                                .clip(CircleShape)
                                .background(
                                    color = if (isDark) {
                                        Color(0xFF1A2538).copy(alpha = 0.72f)
                                    } else {
                                        Color.White.copy(alpha = 0.64f)
                                    },
                                    shape = CircleShape,
                                )
                                .border(
                                    width = 0.8.dp,
                                    color = Color.White.copy(alpha = 0.48f),
                                    shape = CircleShape,
                                )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(44.dp)
                        .then(capsuleModifier),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun VisualStyleRibbonBackdrop(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Base luminous sky-to-cerulean field
        drawRect(
            brush = Brush.linearGradient(
                colors = if (isDark) {
                    listOf(
                        Color(0xFF5FA8EA),
                        Color(0xFF2B74CC),
                        Color(0xFF103E8A),
                    )
                } else {
                    listOf(
                        Color(0xFF9AD9FA),
                        Color(0xFF53B2F6),
                        Color(0xFF1E7AE6),
                    )
                },
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )

        // Upper-left luminous sky glow behind the capsule
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE9F8FF).copy(alpha = if (isDark) 0.58f else 0.78f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.28f, h * 0.24f),
                radius = w * 0.65f,
            ),
            center = Offset(w * 0.28f, h * 0.24f),
            radius = w * 0.65f,
        )

        // Diagonal sapphire ribbon fold crossing beneath the center glass pill
        val diagonalFold = Path().apply {
            moveTo(-w * 0.10f, h * 0.08f)
            cubicTo(
                w * 0.22f, h * 0.26f,
                w * 0.42f, h * 0.70f,
                w * 0.92f, h * 1.08f,
            )
            lineTo(w * 1.12f, h * 1.08f)
            cubicTo(
                w * 0.68f, h * 0.62f,
                w * 0.36f, h * 0.16f,
                w * 0.06f, -h * 0.08f,
            )
            close()
        }
        drawPath(
            path = diagonalFold,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF002D9C),
                    Color(0xFF1C75E8),
                    Color(0xFF83D8FF),
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )

        // Dark indigo rim accent along the upper-left curve
        val leftRim = Path().apply {
            moveTo(-w * 0.05f, h * 0.02f)
            cubicTo(
                w * 0.22f, h * 0.22f,
                w * 0.32f, h * 0.48f,
                w * 0.42f, h * 0.72f,
            )
        }
        drawPath(
            path = leftRim,
            color = Color(0xFF03144F),
            style = Stroke(width = w * 0.022f),
        )

        // Right-side sweeping ribbon wave & deep cobalt shadow arch
        val rightRibbon = Path().apply {
            moveTo(w * 0.68f, -h * 0.08f)
            cubicTo(
                w * 0.56f, h * 0.28f,
                w * 0.64f, h * 0.68f,
                w * 1.08f, h * 0.92f,
            )
            lineTo(w * 1.12f, -h * 0.08f)
            close()
        }
        drawPath(
            path = rightRibbon,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0B3FA8),
                    Color(0xFF399CF5),
                    Color(0xFFB5ECFF),
                ),
                start = Offset(w * 0.55f, 0f),
                end = Offset(w, h * 0.85f),
            ),
        )

        val rightRim = Path().apply {
            moveTo(w * 0.68f, -h * 0.08f)
            cubicTo(
                w * 0.56f, h * 0.28f,
                w * 0.64f, h * 0.68f,
                w * 1.08f, h * 0.92f,
            )
        }
        drawPath(
            path = rightRim,
            color = Color(0xFF020F3F),
            style = Stroke(width = w * 0.024f),
        )

        // Lower-left azure wave + delicate white specular edge
        val lowerWave = Path().apply {
            moveTo(-w * 0.06f, h * 0.74f)
            cubicTo(
                w * 0.24f, h * 0.66f,
                w * 0.52f, h * 0.78f,
                w * 0.78f, h * 1.08f,
            )
            lineTo(-w * 0.06f, h * 1.08f)
            close()
        }
        drawPath(
            path = lowerWave,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF2FA4FF),
                    Color(0xFF147DF2),
                    Color(0xFF0A5FD4),
                ),
                startY = h * 0.68f,
                endY = h,
            ),
        )
        val lowerEdgeHighlight = Path().apply {
            moveTo(-w * 0.06f, h * 0.74f)
            cubicTo(
                w * 0.24f, h * 0.66f,
                w * 0.52f, h * 0.78f,
                w * 0.78f, h * 1.08f,
            )
        }
        drawPath(
            path = lowerEdgeHighlight,
            color = Color.White.copy(alpha = 0.45f),
            style = Stroke(width = w * 0.009f),
        )
    }
}
