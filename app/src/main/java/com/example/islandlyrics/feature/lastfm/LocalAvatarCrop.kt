/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 *
 * Capsulyric is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Capsulyric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.islandlyrics.feature.lastfm

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.integration.scrobble.LocalAvatarCropTransform
import com.example.islandlyrics.integration.scrobble.buildAvatarCropMatrix
import com.example.islandlyrics.integration.scrobble.rotateAvatarCropQuarterTurn
import com.example.islandlyrics.integration.scrobble.transformAvatarCropGesture

private const val CROP_DIAMETER_FRACTION = 0.88f

@Stable
internal class LocalAvatarCropState(val source: Bitmap) {
    var transform by mutableStateOf(LocalAvatarCropTransform())
        private set

    fun rotateClockwise() {
        transform = rotateAvatarCropQuarterTurn(source.width, source.height, transform, deltaQuarters = 1)
    }

    fun reset() {
        transform = LocalAvatarCropTransform()
    }

    fun adjust(pivot: Offset, pan: Offset, zoom: Float, rotationDegrees: Float) {
        transform = transformAvatarCropGesture(
            source.width,
            source.height,
            transform,
            pivot.x,
            pivot.y,
            pan.x,
            pan.y,
            zoom,
            rotationDegrees,
        )
    }
}

@Composable
internal fun LocalAvatarCropPreview(
    crop: LocalAvatarCropState,
    background: Color,
    scrim: Color,
    outline: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val preview = stringResource(R.string.local_listening_avatar_crop_preview)
    val zoomIn = stringResource(R.string.local_listening_avatar_zoom_in)
    val zoomOut = stringResource(R.string.local_listening_avatar_zoom_out)
    Spacer(
        modifier
            .widthIn(max = 280.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clipToBounds()
            .pointerInput(crop, enabled) {
                if (!enabled) return@pointerInput
                detectTransformGestures { centroid, pan, zoom, rotation ->
                    val diameter = minOf(size.width, size.height) * CROP_DIAMETER_FRACTION
                    val center = Offset(size.width / 2f, size.height / 2f)
                    crop.adjust((centroid - center) / diameter, pan / diameter, zoom, rotation)
                }
            }
            .semantics {
                contentDescription = preview
                if (enabled) {
                    customActions = listOf(
                        CustomAccessibilityAction(zoomIn) {
                            crop.adjust(Offset.Zero, Offset.Zero, 1.25f, 0f)
                            true
                        },
                        CustomAccessibilityAction(zoomOut) {
                            crop.adjust(Offset.Zero, Offset.Zero, 0.8f, 0f)
                            true
                        },
                    )
                }
            }
            .drawWithCache {
                val diameter = size.minDimension * CROP_DIAMETER_FRACTION
                val radius = diameter / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val shade = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
                }
                val matrix = Matrix()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val outerStroke = Stroke(width = 3.dp.toPx())
                val innerStroke = Stroke(width = 1.dp.toPx())
                val source = crop.source
                onDrawBehind {
                    drawRect(background)
                    buildAvatarCropMatrix(
                        source.width, source.height, diameter, center.x, center.y, crop.transform, matrix,
                    )
                    drawContext.canvas.nativeCanvas.drawBitmap(source, matrix, paint)
                    drawPath(shade, scrim)
                    drawCircle(background, radius, style = outerStroke)
                    drawCircle(outline, radius, style = innerStroke)
                }
            },
    )
}
