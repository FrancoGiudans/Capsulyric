/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.feature.main.miuix

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

internal const val OledShiftIntervalMs = 180_000L
private const val GridCells = 17 * 19
private const val CandidateCount = 32
// Eight uninterrupted samples carry the same extra weight as 64 scattered ones
// at equal intensity in the squared part of the cost.
private const val StreakWeight = 64f

internal fun computeOledBurnInOffset(
    step: Long,
    maxShiftXDp: Float = 10f,
    maxShiftYDp: Float = 8f,
): OledBurnInOffset {
    // Coprime grid lengths and strides visit every cell once in 323 intervals.
    val x = (Math.floorMod(step, 17L) * 7 % 17) - 8
    val y = (Math.floorMod(step, 19L) * 5 % 19) - 9
    return OledBurnInOffset(x / 8f * maxShiftXDp, y / 9f * maxShiftYDp)
}

// One equally weighted observation per visible interval. Values estimate emitted
// RGB from the composited image, not physical panel wear or hardware brightness.
internal class OledLoadMap(val width: Int, val height: Int) {
    private val history = FloatArray(width * height * 3)
    private val current = FloatArray(history.size)
    private val streak = FloatArray(history.size)
    private val recent = IntArray(32) { -1 }
    private var cursor = 0
    private val lit = IntArray(width * height)

    fun next(
        pixels: IntArray?,
        previous: OledBurnInOffset,
        bounds: OledBurnInOffset,
        widthDp: Float,
        heightDp: Float,
        step: Long,
    ): OledBurnInOffset {
        val fallback = computeOledBurnInOffset(step, bounds.xDp, bounds.yDp)
        if (pixels == null || widthDp <= 0 || heightDp <= 0) {
            streak.fill(0f)
            return fallback
        }
        var count = 0
        for (i in pixels.indices) {
            val color = pixels[i]
            if (color and 0xffffff == 0) {
                streak.fill(0f, i * 3, i * 3 + 3)
                continue
            }
            lit[count++] = i
            for (channel in 0..2) {
                val value = linear[(color ushr (channel * 8)) and 255]
                val index = i * 3 + channel
                current[index] = value
                history[index] += value
                // Ignore faint antialiasing when deciding whether a bright run continues.
                streak[index] = if (value >= 0.01f) streak[index] + value else 0f
            }
        }
        if (count == 0) return fallback

        // Rotate through the grid in disjoint batches until wraparound. No extra samples.
        var best = fallback
        var bestCell = -1
        var lowest = Double.POSITIVE_INFINITY
        val start = Math.floorMod(step, GridCells.toLong()).toInt() * CandidateCount
        for (n in 0 until CandidateCount) {
            val cell = (start + n) % GridCells
            if (cell in recent) continue
            val candidate = computeOledBurnInOffset(cell.toLong(), bounds.xDp, bounds.yDp)
            val x = candidate.xDp
            val y = candidate.yDp
            val dx = ((x - previous.xDp) * width / widthDp).roundToInt()
            val dy = ((y - previous.yDp) * height / heightDp).roundToInt()
            // Move across both horizontal and vertical strokes, even on sparse dials.
            if (dx == 0 || dy == 0) continue
            if (abs(x - previous.xDp) > bounds.xDp * 1.55f ||
                abs(y - previous.yDp) > bounds.yDp * 1.55f
            ) continue

            var score = 0.0
            for (k in 0 until count) {
                val src = lit[k]
                val tx = src % width + dx
                val ty = src / width + dy
                // Never reward a candidate for moving light outside the sampled area.
                val dst = if (tx in 0 until width && ty in 0 until height) ty * width + tx else src
                for (channel in 0..2) {
                    val index = dst * 3 + channel
                    val load = history[index]
                    val light = current[src * 3 + channel]
                    // Cubic exposure cost plus a stronger cost for uninterrupted illumination.
                    val run = streak[index]
                    score += (light * (load * (load + light) + StreakWeight * run * run)).toDouble()
                }
                if (score >= lowest) break
            }
            if (score < lowest) {
                lowest = score
                best = candidate
                bestCell = cell
            }
        }
        recent[cursor] = bestCell
        cursor = (cursor + 1) % recent.size
        return best
    }

    private companion object {
        val linear = FloatArray(256) {
            val s = it / 255f
            if (s <= 0.04045f) s / 12.92f else ((s + 0.055f) / 1.055f).pow(2.4f)
        }
    }
}
