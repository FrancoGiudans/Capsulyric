/*
 * Copyright (c) 2026 FrancoGiudans
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.example.islandlyrics.runtime.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.media.session.MediaController
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.example.islandlyrics.core.logging.AppLogger
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ensures external Media3 players can resolve our package when checking
 * `MediaSessionManager.isTrustedForMediaControl()`.
 *
 * Media3 1.11+ restricts untrusted controllers to read-only commands and evaluates
 * NotificationListener trust via PackageManager lookups that fail under Android 11+
 * package visibility filtering unless the player explicitly queries us or we bind once
 * to one of its exported services (`grantImplicitAccess`).
 */
internal object MediaSessionVisibilityBridge {

    private const val TAG = "MediaVisibility"
    private const val UNBIND_TIMEOUT_MS = 2_000L

    private val MEDIA_SERVICE_ACTIONS = listOf(
        "androidx.media3.session.MediaSessionService",
        "android.media.browse.MediaBrowserService",
    )

    private val completedPackages = ConcurrentHashMap.newKeySet<String>()
    private val inFlightPackages = ConcurrentHashMap.newKeySet<String>()
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    internal data class MediaServiceCandidate(
        val action: String,
        val packageName: String,
        val serviceName: String,
        val exported: Boolean,
        val permission: String?,
    ) {
        fun toComponentName(): ComponentName = ComponentName(packageName, serviceName)
    }

    internal fun selectBindableCandidate(candidates: List<MediaServiceCandidate>): MediaServiceCandidate? {
        for (action in MEDIA_SERVICE_ACTIONS) {
            val match = candidates.firstOrNull {
                it.action == action && it.exported && it.permission.isNullOrEmpty()
            }
            if (match != null) return match
        }
        return null
    }

    internal fun shouldProbePackage(packageName: String?, selfPackageName: String?): Boolean {
        val normalized = packageName?.trim().orEmpty()
        if (normalized.isEmpty() || normalized == selfPackageName) return false
        return !completedPackages.contains(normalized)
    }

    fun ensureVisible(context: Context, controller: MediaController?) {
        ensureVisible(context, controller?.packageName)
    }

    fun ensureVisible(context: Context, packageName: String?) {
        val appContext = context.applicationContext ?: context
        val targetPackage = packageName?.trim().orEmpty()
        if (!shouldProbePackage(targetPackage, appContext.packageName)) return
        if (!inFlightPackages.add(targetPackage)) return

        val candidate = resolveBindableService(appContext.packageManager, targetPackage)
        if (candidate == null) {
            completedPackages.add(targetPackage)
            inFlightPackages.remove(targetPackage)
            return
        }

        val component = candidate.toComponentName()
        val serviceIntent = Intent(candidate.action).setComponent(component)
        val finished = AtomicBoolean(false)
        lateinit var timeoutRunnable: Runnable

        val connection = object : ServiceConnection {
            private fun complete(reason: String, markCompleted: Boolean) {
                if (!finished.compareAndSet(false, true)) return
                mainHandler.removeCallbacks(timeoutRunnable)
                val _ = runCatching { appContext.unbindService(this) }
                if (markCompleted) {
                    completedPackages.add(targetPackage)
                }
                inFlightPackages.remove(targetPackage)
                AppLogger.getInstance().log(
                    TAG,
                    "Handshake $reason for $targetPackage (${component.flattenToShortString()})",
                )
            }

            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                complete("connected", markCompleted = true)
            }

            override fun onNullBinding(name: ComponentName?) {
                complete("null_binding", markCompleted = true)
            }

            override fun onBindingDied(name: ComponentName?) {
                complete("binding_died", markCompleted = false)
            }

            override fun onServiceDisconnected(name: ComponentName?) = Unit
        }

        timeoutRunnable = Runnable {
            if (!finished.compareAndSet(false, true)) return@Runnable
            val _ = runCatching { appContext.unbindService(connection) }
            inFlightPackages.remove(targetPackage)
            AppLogger.getInstance().log(
                TAG,
                "Handshake timeout for $targetPackage (${component.flattenToShortString()})",
            )
        }
        mainHandler.postDelayed(timeoutRunnable, UNBIND_TIMEOUT_MS)

        val boundResult = runCatching {
            appContext.bindService(serviceIntent, connection, 0)
        }
        val bound = boundResult.getOrNull() == true
        if (bound) {
            completedPackages.add(targetPackage)
            AppLogger.getInstance().log(
                TAG,
                "Handshake bound=true for $targetPackage (${component.flattenToShortString()})",
            )
        } else {
            if (finished.compareAndSet(false, true)) {
                mainHandler.removeCallbacks(timeoutRunnable)
                if (boundResult.isSuccess) {
                    val _ = runCatching { appContext.unbindService(connection) }
                }
                inFlightPackages.remove(targetPackage)
            }
            val reason = boundResult.exceptionOrNull()?.let { "${it.javaClass.simpleName}: ${it.message}" }
                ?: "bindService returned false"
            AppLogger.getInstance().log(
                TAG,
                "Handshake skipped/failed for $targetPackage ($reason)",
            )
        }
    }

    private fun resolveBindableService(
        packageManager: PackageManager,
        packageName: String,
    ): MediaServiceCandidate? {
        val candidates = buildList {
            for (action in MEDIA_SERVICE_ACTIONS) {
                val queryIntent = Intent(action).setPackage(packageName)
                val resolved: List<ResolveInfo> = runCatching {
                    packageManager.queryIntentServices(queryIntent, 0)
                }.getOrDefault(emptyList())
                for (info in resolved) {
                    val serviceInfo = info.serviceInfo ?: continue
                    add(
                        MediaServiceCandidate(
                            action = action,
                            packageName = serviceInfo.packageName,
                            serviceName = serviceInfo.name,
                            exported = serviceInfo.exported,
                            permission = serviceInfo.permission,
                        )
                    )
                }
            }
        }
        return selectBindableCandidate(candidates)
    }
}
