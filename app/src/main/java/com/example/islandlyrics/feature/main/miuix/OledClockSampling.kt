/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import android.graphics.Bitmap
import android.graphics.Rect
import android.view.PixelCopy
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

@Composable
internal fun rememberOledShift(
    area: Rect,
    bounds: OledBurnInOffset,
    controlsVisible: Boolean,
    preview: Boolean,
): OledBurnInOffset {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val density = LocalDensity.current.density
    val controls by rememberUpdatedState(controlsVisible)
    val origin = OledBurnInOffset(0f, 0f)
    if (preview || area.isEmpty) return origin
    var shift by remember(area, bounds) { mutableStateOf(origin) }
    LaunchedEffect(view, lifecycle, area, bounds, density) {
        val landscape = area.width() >= area.height()
        val map = if (landscape) OledLoadMap(128, 72) else OledLoadMap(72, 128)
        val pixels = IntArray(map.width * map.height)
        var step = System.currentTimeMillis() / OledShiftIntervalMs
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(OledShiftIntervalMs)
                val sampled = !controls && view.hasWindowFocus() &&
                    sampleClock(view, area, map, pixels)
                val previous = shift
                step++
                shift = withContext(Dispatchers.Default) {
                    map.next(
                        pixels.takeIf { sampled }, previous, bounds,
                        area.width() / density, area.height() / density, step,
                    )
                }
            }
        }
    }
    return shift
}

// Only the safe clock area is copied, directly into a small, in-memory bitmap.
// A cancelled request may still complete, so the callback owns its bitmap.
private suspend fun sampleClock(view: View, area: Rect, map: OledLoadMap, pixels: IntArray): Boolean =
    suspendCancellableCoroutine { continuation ->
        val bitmap = Bitmap.createBitmap(map.width, map.height, Bitmap.Config.ARGB_8888)
        try {
            val request = PixelCopy.Request.Builder.ofWindow(view)
                .setSourceRect(Rect(area))
                .setDestinationBitmap(bitmap)
                .build()
            PixelCopy.request(request, view.context.mainExecutor) { result ->
                val success = result.status == PixelCopy.SUCCESS && continuation.isActive
                if (success) bitmap.getPixels(pixels, 0, map.width, 0, 0, map.width, map.height)
                bitmap.recycle()
                continuation.resume(success)
            }
        } catch (_: IllegalArgumentException) {
            // The window may have lost its surface since the last layout.
            bitmap.recycle()
            continuation.resume(false)
        }
    }
