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
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.edit
import com.example.islandlyrics.core.settings.AppPreferences
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal const val MAX_LOCAL_PROFILE_NAME_CODE_POINTS = 40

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

internal object LocalListeningProfileStore {
    private const val AVATAR_EDGE = 256
    private const val MAX_AVATAR_BYTES = 256 * 1024
    private val lock = Any()

    private fun avatarFile(context: Context): File =
        File(context.applicationContext.noBackupFilesDir, "listening_sync/local_profile/avatar.webp")

    fun loadAvatar(context: Context): Bitmap? = synchronized(lock) {
        val file = avatarFile(context)
        if (!file.isFile || file.length() !in 1..MAX_AVATAR_BYTES) return@synchronized null
        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun saveAvatarFromUri(context: Context, uri: Uri): Boolean = synchronized(lock) {
        val app = context.applicationContext
        return@synchronized try {
            val source = ImageDecoder.createSource(app.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val minSide = minOf(info.size.width, info.size.height)
                if (minSide > AVATAR_EDGE * 2) {
                    val targetW = (info.size.width.toLong() * AVATAR_EDGE / minSide).toInt().coerceAtLeast(1)
                    val targetH = (info.size.height.toLong() * AVATAR_EDGE / minSide).toInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }
            try {
                val bounds = centerCropSquareBounds(decoded.width, decoded.height)
                val cropped = if (
                    bounds[0] == 0 && bounds[1] == 0 &&
                    decoded.width == bounds[2] && decoded.height == bounds[2]
                ) {
                    decoded
                } else {
                    Bitmap.createBitmap(decoded, bounds[0], bounds[1], bounds[2], bounds[2])
                }
                try {
                    val scaled = if (cropped.width != AVATAR_EDGE || cropped.height != AVATAR_EDGE) {
                        Bitmap.createScaledBitmap(cropped, AVATAR_EDGE, AVATAR_EDGE, true)
                    } else {
                        cropped
                    }
                    try {
                        val output = ByteArrayOutputStream()
                        var encoded: ByteArray? = null
                        for (quality in listOf(85, 72, 58)) {
                            output.reset()
                            if (scaled.compress(Bitmap.CompressFormat.WEBP_LOSSY, quality, output) &&
                                output.size() in 1..MAX_AVATAR_BYTES
                            ) {
                                encoded = output.toByteArray()
                                break
                            }
                        }
                        val bytes = encoded ?: return@synchronized false
                        writeAtomically(avatarFile(app), bytes)
                        bumpAvatarRevision(app)
                        true
                    } finally {
                        if (scaled !== cropped) scaled.recycle()
                    }
                } finally {
                    if (cropped !== decoded) cropped.recycle()
                }
            } finally {
                decoded.recycle()
            }
        } catch (_: Exception) {
            false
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
