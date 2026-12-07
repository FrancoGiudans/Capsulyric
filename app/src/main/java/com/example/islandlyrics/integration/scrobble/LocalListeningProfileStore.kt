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

package com.example.islandlyrics.integration.scrobble

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.core.content.edit
import com.example.islandlyrics.core.settings.AppPreferences
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val MAX_LOCAL_PROFILE_NAME_CODE_POINTS = 40
internal const val MIN_AVATAR_CROP_SCALE = 1f
internal const val MAX_AVATAR_CROP_SCALE = 5f
internal const val MAX_AVATAR_FINE_ROTATION_DEGREES = 45f

private val PROFILE_WHITESPACE_REGEX = Regex("""[\s\r\n\t]+""")

internal fun normalizeLocalProfileName(raw: String?): String? {
    val collapsed = raw?.replace(PROFILE_WHITESPACE_REGEX, " ")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val limited = if (collapsed.codePointCount(0, collapsed.length) > MAX_LOCAL_PROFILE_NAME_CODE_POINTS) {
        val end = collapsed.offsetByCodePoints(0, MAX_LOCAL_PROFILE_NAME_CODE_POINTS)
        collapsed.substring(0, end).trim()
    } else {
        collapsed
    }
    return limited.takeIf { it.isNotEmpty() }
}

internal fun centerCropSquareBounds(width: Int, height: Int): IntArray {
    require(width > 0 && height > 0)
    val size = minOf(width, height)
    val left = (width - size) / 2
    val top = (height - size) / 2
    return intArrayOf(left, top, size)
}

internal data class LocalAvatarCropTransform(
    val scale: Float = MIN_AVATAR_CROP_SCALE,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val quarterTurns: Int = 0,
    val fineRotationDegrees: Float = 0f,
) {
    val totalRotationDegrees: Float get() = quarterTurns * 90f + fineRotationDegrees
}

internal fun clampAvatarCropTransform(
    sourceWidth: Int,
    sourceHeight: Int,
    transform: LocalAvatarCropTransform,
): LocalAvatarCropTransform {
    require(sourceWidth > 0 && sourceHeight > 0)
    val cleanScale = (if (transform.scale.isFinite()) transform.scale else MIN_AVATAR_CROP_SCALE)
        .coerceIn(MIN_AVATAR_CROP_SCALE, MAX_AVATAR_CROP_SCALE)
    val cleanFine = (if (transform.fineRotationDegrees.isFinite()) transform.fineRotationDegrees else 0f)
        .coerceIn(-MAX_AVATAR_FINE_ROTATION_DEGREES, MAX_AVATAR_FINE_ROTATION_DEGREES)
    val cleanTurns = ((transform.quarterTurns % 4) + 4) % 4
    val cleanOffsetX = if (transform.offsetX.isFinite()) transform.offsetX else 0f
    val cleanOffsetY = if (transform.offsetY.isFinite()) transform.offsetY else 0f

    val theta = Math.toRadians((cleanTurns * 90f + cleanFine).toDouble())
    val cosTheta = cos(theta).toFloat()
    val sinTheta = sin(theta).toFloat()
    val minSide = minOf(sourceWidth, sourceHeight).toFloat()
    val maxLocalX = maxOf(0f, (sourceWidth * cleanScale) / (2f * minSide) - 0.5f)
    val maxLocalY = maxOf(0f, (sourceHeight * cleanScale) / (2f * minSide) - 0.5f)

    val localX = (-cleanOffsetX * cosTheta - cleanOffsetY * sinTheta).coerceIn(-maxLocalX, maxLocalX)
    val localY = (cleanOffsetX * sinTheta - cleanOffsetY * cosTheta).coerceIn(-maxLocalY, maxLocalY)

    val clampedOffsetX = -localX * cosTheta + localY * sinTheta
    val clampedOffsetY = -localX * sinTheta - localY * cosTheta
    return LocalAvatarCropTransform(
        scale = cleanScale,
        offsetX = normalizeZero(clampedOffsetX),
        offsetY = normalizeZero(clampedOffsetY),
        quarterTurns = cleanTurns,
        fineRotationDegrees = normalizeZero(cleanFine),
    )
}

internal fun rotateAvatarCropQuarterTurn(
    sourceWidth: Int,
    sourceHeight: Int,
    transform: LocalAvatarCropTransform,
    deltaQuarters: Int,
): LocalAvatarCropTransform {
    val cleanDelta = ((deltaQuarters % 4) + 4) % 4
    val nextTurns = (((transform.quarterTurns + deltaQuarters) % 4) + 4) % 4
    val (nextX, nextY) = when (cleanDelta) {
        1 -> -transform.offsetY to transform.offsetX
        2 -> -transform.offsetX to -transform.offsetY
        3 -> transform.offsetY to -transform.offsetX
        else -> transform.offsetX to transform.offsetY
    }
    return clampAvatarCropTransform(
        sourceWidth = sourceWidth,
        sourceHeight = sourceHeight,
        transform = transform.copy(
            offsetX = nextX,
            offsetY = nextY,
            quarterTurns = nextTurns,
        ),
    )
}

internal fun transformAvatarCropGesture(
    sourceWidth: Int,
    sourceHeight: Int,
    transform: LocalAvatarCropTransform,
    pivotX: Float,
    pivotY: Float,
    panX: Float,
    panY: Float,
    zoom: Float,
    rotationDegrees: Float,
): LocalAvatarCropTransform {
    val scale = (transform.scale * zoom).coerceIn(MIN_AVATAR_CROP_SCALE, MAX_AVATAR_CROP_SCALE)
    val scaleChange = scale / transform.scale
    val angle = transform.totalRotationDegrees + rotationDegrees
    val turns = (angle / 90f).roundToInt()
    val radians = Math.toRadians(rotationDegrees.toDouble())
    val cosTheta = cos(radians).toFloat()
    val sinTheta = sin(radians).toFloat()
    // Keep the image point under the previous gesture centroid under the new centroid.
    val x = transform.offsetX - pivotX
    val y = transform.offsetY - pivotY
    return clampAvatarCropTransform(
        sourceWidth,
        sourceHeight,
        LocalAvatarCropTransform(
            scale = scale,
            offsetX = pivotX + panX + (x * cosTheta - y * sinTheta) * scaleChange,
            offsetY = pivotY + panY + (x * sinTheta + y * cosTheta) * scaleChange,
            quarterTurns = turns,
            fineRotationDegrees = angle - turns * 90f,
        ),
    )
}

internal fun buildAvatarCropMatrix(
    sourceWidth: Int,
    sourceHeight: Int,
    outputDiameter: Float,
    centerX: Float,
    centerY: Float,
    transform: LocalAvatarCropTransform,
    outMatrix: Matrix = Matrix(),
): Matrix {
    val clamped = clampAvatarCropTransform(sourceWidth, sourceHeight, transform)
    val baseScale = outputDiameter / minOf(sourceWidth, sourceHeight).toFloat()
    val totalScale = baseScale * clamped.scale
    outMatrix.reset()
    outMatrix.postTranslate(-sourceWidth / 2f, -sourceHeight / 2f)
    outMatrix.postScale(totalScale, totalScale)
    outMatrix.postRotate(clamped.totalRotationDegrees)
    outMatrix.postTranslate(
        centerX + clamped.offsetX * outputDiameter,
        centerY + clamped.offsetY * outputDiameter,
    )
    return outMatrix
}

private fun normalizeZero(value: Float): Float = if (value == 0f) 0f else value

internal object LocalListeningProfileStore {
    private const val AVATAR_EDGE = 256
    private const val MAX_CROP_SOURCE_EDGE = 1280
    private const val MAX_AVATAR_BYTES = 256 * 1024
    private val lock = Any()

    private fun avatarFile(context: Context): File =
        File(context.applicationContext.noBackupFilesDir, "listening_sync/local_profile/avatar.webp")

    fun loadAvatar(context: Context): Bitmap? = synchronized(lock) {
        val file = avatarFile(context)
        if (!file.isFile || file.length() !in 1..MAX_AVATAR_BYTES) return@synchronized null
        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun decodeAvatarSource(context: Context, uri: Uri): Bitmap? {
        val app = context.applicationContext
        return try {
            val source = ImageDecoder.createSource(app.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > MAX_CROP_SOURCE_EDGE) {
                    val targetW = (info.size.width.toLong() * MAX_CROP_SOURCE_EDGE / maxSide)
                        .toInt().coerceAtLeast(1)
                    val targetH = (info.size.height.toLong() * MAX_CROP_SOURCE_EDGE / maxSide)
                        .toInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun saveCroppedAvatar(
        context: Context,
        source: Bitmap,
        transform: LocalAvatarCropTransform,
    ): Boolean = synchronized(lock) {
        val app = context.applicationContext
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return@synchronized false
        val outputBitmap = Bitmap.createBitmap(AVATAR_EDGE, AVATAR_EDGE, Bitmap.Config.ARGB_8888)
        return@synchronized try {
            val canvas = Canvas(outputBitmap)
            val matrix = buildAvatarCropMatrix(
                sourceWidth = source.width,
                sourceHeight = source.height,
                outputDiameter = AVATAR_EDGE.toFloat(),
                centerX = AVATAR_EDGE / 2f,
                centerY = AVATAR_EDGE / 2f,
                transform = transform,
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(source, matrix, paint)
            val byteStream = ByteArrayOutputStream()
            var encoded: ByteArray? = null
            for (quality in listOf(85, 72, 58)) {
                byteStream.reset()
                if (outputBitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, byteStream) &&
                    byteStream.size() in 1..MAX_AVATAR_BYTES
                ) {
                    encoded = byteStream.toByteArray()
                    break
                }
            }
            val bytes = encoded ?: return@synchronized false
            writeAtomically(avatarFile(app), bytes)
            bumpAvatarRevision(app)
            true
        } catch (_: Exception) {
            false
        } finally {
            outputBitmap.recycle()
        }
    }

    fun clearAvatar(context: Context) = synchronized(lock) {
        val app = context.applicationContext
        Files.deleteIfExists(avatarFile(app).toPath())
        bumpAvatarRevision(app)
    }

    private fun writeAtomically(file: File, bytes: ByteArray) {
        val parent = requireNotNull(file.parentFile)
        check(parent.isDirectory || parent.mkdirs())
        val staging = File(parent, "${file.name}.new")
        try {
            staging.outputStream().use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            Files.move(staging.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            staging.delete()
        }
    }

    private fun bumpAvatarRevision(context: Context) {
        val prefs = AppPreferences.localListening(context)
        val next = prefs.getLong(AppPreferences.Keys.LOCAL_LISTENING_AVATAR_REV, 0L) + 1L
        prefs.edit { putLong(AppPreferences.Keys.LOCAL_LISTENING_AVATAR_REV, next) }
    }
}
