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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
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
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val MiuixMaterialStyle.labelRes: Int
    get() = when (this) {
        MiuixMaterialStyle.SOFT_GLASS -> R.string.settings_visual_style_soft_glass
        MiuixMaterialStyle.FROSTED_GLASS -> R.string.settings_visual_style_frosted_glass
    }

@Composable
internal fun MiuixMaterialStylePreference(
    selectedStyle: MiuixMaterialStyle,
    onSelectStyle: (MiuixMaterialStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSheet by remember { mutableStateOf(false) }
    var pendingStyle by remember { mutableStateOf<MiuixMaterialStyle?>(null) }
    val title = stringResource(R.string.settings_material_style)
    ArrowPreference(
        title = title,
        modifier = modifier,
        endActions = {
            Text(
                text = stringResource(selectedStyle.labelRes),
                modifier = Modifier.padding(end = 8.dp).weight(1f, fill = false),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.End,
            )
        },
        onClick = {
            pendingStyle = null
            showSheet = true
        },
    )
    MiuixBlurBottomSheet(
        show = showSheet,
        title = title,
        insideMargin = DpSize(20.dp, 16.dp),
        onDismissRequest = { showSheet = false },
        onDismissFinished = {
            val chosen = pendingStyle
            pendingStyle = null
            if (chosen != null && chosen != selectedStyle) onSelectStyle(chosen)
        },
    ) {
        VisualStyleOptions(
            selectedStyle = pendingStyle ?: selectedStyle,
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
        ) { style ->
            if (showSheet) {
                pendingStyle = style
                showSheet = false
            }
        }
    }
}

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
        VisualStyleOptions(selectedStyle, onSelectStyle = onSelectStyle)
    }
}

@Composable
private fun VisualStyleOptions(
    selectedStyle: MiuixMaterialStyle,
    modifier: Modifier = Modifier,
    onSelectStyle: (MiuixMaterialStyle) -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(MiuixMaterialStyle.SOFT_GLASS, MiuixMaterialStyle.FROSTED_GLASS).forEach { style ->
            VisualStylePreviewCard(
                style = style,
                selected = selectedStyle == style,
                isDark = isDark,
                onClick = { onSelectStyle(style) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun VisualStylePreviewCard(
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
        backgroundColor = if (isDark) Color(0xFF1A2A3D) else Color(0xFF6BA6D9),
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
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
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
                // Only the wallpaper backdrop is recorded into previewBackdrop so the sibling glass
                // capsule samples the alpine lake photo cleanly without self-sampling.
                VisualStylePhotoBackdrop(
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
                        val edgeHighlightEnabled = LocalMiuixBlurEdgeHighlightEnabled.current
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
                                .let {
                                    if (edgeHighlightEnabled) {
                                        it.edgeStroke(
                                            shape = CircleShape,
                                            stroke = if (isDark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight,
                                        )
                                    } else {
                                        it.border(
                                            width = 0.6.dp,
                                            color = Color.White.copy(alpha = if (isDark) 0.08f else 0.22f),
                                            shape = CircleShape,
                                        )
                                    }
                                }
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
            text = stringResource(style.labelRes),
            style = MiuixTheme.textStyles.body1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Preview backdrop photo (`R.drawable.bg_visual_style_preview`).
 * Image by Himmelstraeume (https://pixabay.com/users/himmelstraeume-28503001/?utm_source=link-attribution&utm_medium=referral&utm_campaign=image&utm_content=7572681)
 * from Pixabay (https://pixabay.com//?utm_source=link-attribution&utm_medium=referral&utm_campaign=image&utm_content=7572681).
 */
@Composable
private fun VisualStylePhotoBackdrop(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.bg_visual_style_preview),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (isDark) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A1628).copy(alpha = 0.22f)),
            )
        }
    }
}
