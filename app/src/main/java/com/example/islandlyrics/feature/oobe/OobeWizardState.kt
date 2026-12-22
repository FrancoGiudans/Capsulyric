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

package com.example.islandlyrics.feature.oobe

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.PowerManager
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import com.example.islandlyrics.R
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.lyrics.state.LyricRepository.LyricResolveState
import com.example.islandlyrics.rules.FieldOrder
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.rules.ParserRuleHelper

enum class OobeStep(val stepNumber: Int) {
    WELCOME(1),
    FEATURES(2),
    PERMISSIONS(3),
    PLAYERS(4),
    PERSONALIZATION(5),
    READY(6);

    companion object {
        const val TOTAL_STEPS = 6

        fun fromOrdinal(ordinal: Int): OobeStep =
            entries.getOrElse(ordinal) { WELCOME }
    }
}

fun nextOobeStep(current: OobeStep, restoredFromBackup: Boolean): OobeStep? = when (current) {
    OobeStep.WELCOME -> OobeStep.FEATURES
    OobeStep.FEATURES -> OobeStep.PERMISSIONS
    OobeStep.PERMISSIONS -> if (restoredFromBackup) OobeStep.READY else OobeStep.PLAYERS
    OobeStep.PLAYERS -> OobeStep.PERSONALIZATION
    OobeStep.PERSONALIZATION -> OobeStep.READY
    OobeStep.READY -> null
}

fun previousOobeStep(current: OobeStep, restoredFromBackup: Boolean): OobeStep? = when (current) {
    OobeStep.WELCOME -> null
    OobeStep.FEATURES -> OobeStep.WELCOME
    OobeStep.PERMISSIONS -> if (restoredFromBackup) OobeStep.WELCOME else OobeStep.FEATURES
    OobeStep.PLAYERS -> OobeStep.PERMISSIONS
    OobeStep.PERSONALIZATION -> OobeStep.PLAYERS
    OobeStep.READY -> if (restoredFromBackup) OobeStep.PERMISSIONS else OobeStep.PERSONALIZATION
}

@StringRes
internal fun readyDemoLyricPlaceholder(
    isPlaying: Boolean,
    lyric: String?,
    resolveState: LyricResolveState,
): Int? = when {
    !isPlaying -> R.string.oobe_ready_live_resume_hint
    !lyric.isNullOrBlank() -> null
    resolveState == LyricResolveState.NOT_FOUND -> R.string.main_lyrics_not_found
    resolveState == LyricResolveState.FOUND -> R.string.oobe_ready_live_waiting_lyric
    else -> R.string.main_waiting_for_lyrics
}

enum class OobeLyricSourcePreset {
    ONLINE,
    CAR_BLUETOOTH,
    PLUGIN_API
}

data class KnownMusicPlayer(
    val packageName: String,
    @param:StringRes val fallbackNameRes: Int? = null,
    val fallbackDisplayName: String,
    val defaultSeparator: String = "-",
    val defaultFieldOrder: FieldOrder = FieldOrder.TITLE_ARTIST,
    val supportsCarGuide: Boolean = false,
    @param:StringRes val carGuideRes: Int? = null,
)

val KNOWN_MUSIC_PLAYERS: List<KnownMusicPlayer> = listOf(
    KnownMusicPlayer(
        packageName = "com.tencent.qqmusic",
        fallbackNameRes = R.string.oobe_tab_qq,
        fallbackDisplayName = "QQ Music",
        defaultSeparator = "-",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
        supportsCarGuide = true,
        carGuideRes = R.string.oobe_guide_qq,
    ),
    KnownMusicPlayer(
        packageName = "com.netease.cloudmusic",
        fallbackNameRes = R.string.oobe_tab_netease,
        fallbackDisplayName = "NetEase Cloud Music",
        defaultSeparator = " - ",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
        supportsCarGuide = true,
        carGuideRes = R.string.oobe_guide_netease,
    ),
    KnownMusicPlayer(
        packageName = "com.miui.player",
        fallbackNameRes = R.string.oobe_tab_xiaomi,
        fallbackDisplayName = "Mi Music",
        defaultSeparator = "-",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
        supportsCarGuide = true,
        carGuideRes = R.string.oobe_guide_xiaomi,
    ),
    KnownMusicPlayer(
        packageName = "com.kugou.android",
        fallbackNameRes = R.string.oobe_player_kugou,
        fallbackDisplayName = "KuGou Music",
        defaultSeparator = "-",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
    ),
    KnownMusicPlayer(
        packageName = "com.apple.android.music",
        fallbackDisplayName = "Apple Music",
        defaultSeparator = " - ",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
    ),
    KnownMusicPlayer(
        packageName = "com.luna.music",
        fallbackNameRes = R.string.oobe_player_soda,
        fallbackDisplayName = "Soda Music",
        defaultSeparator = " - ",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
    ),
    KnownMusicPlayer(
        packageName = "com.spotify.music",
        fallbackDisplayName = "Spotify",
        defaultSeparator = " - ",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
    ),
    KnownMusicPlayer(
        packageName = "com.google.android.apps.youtube.music",
        fallbackDisplayName = "YouTube Music",
        defaultSeparator = " - ",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
    ),
    KnownMusicPlayer(
        packageName = "cn.kuwo.player",
        fallbackNameRes = R.string.oobe_player_kuwo,
        fallbackDisplayName = "KuWo Music",
        defaultSeparator = "-",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
    ),
    KnownMusicPlayer(
        packageName = "com.salt.music",
        fallbackNameRes = R.string.oobe_player_salt,
        fallbackDisplayName = "Salt Player",
        defaultSeparator = " - ",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
    ),
    KnownMusicPlayer(
        packageName = "com.maxmpz.audioplayer",
        fallbackDisplayName = "Poweramp",
        defaultSeparator = " - ",
        defaultFieldOrder = FieldOrder.TITLE_ARTIST,
    ),
)

data class OobePlayerCandidate(
    val packageName: String,
    val displayName: String,
    val installed: Boolean,
    val knownSpec: KnownMusicPlayer? = null,
)

data class OobePlayerDraftConfig(
    val selectedPackages: Set<String> = emptySet(),
    val preset: OobeLyricSourcePreset = OobeLyricSourcePreset.ONLINE,
    val perPackagePreset: Map<String, OobeLyricSourcePreset> = emptyMap(),
    val receiveOnlineTranslation: Boolean = false,
    val receiveOnlineRomanization: Boolean = false,
    val useLocalLyrics: Boolean = false,
    val useSuperLyricApi: Boolean = false,
    val useLyriconApi: Boolean = false,
)

@Suppress("UNUSED_PARAMETER")
fun buildInitialPlayerDraft(
    candidates: List<OobePlayerCandidate>,
    existingRules: List<ParserRule>,
    offlineModeEnabled: Boolean,
): OobePlayerDraftConfig {
    val activeRules = existingRules.filter { it.enabled }
    val initialPreset = when {
        !offlineModeEnabled -> OobeLyricSourcePreset.ONLINE
        else -> OobeLyricSourcePreset.CAR_BLUETOOTH
    }

    return OobePlayerDraftConfig(
        selectedPackages = emptySet(),
        preset = initialPreset,
        receiveOnlineTranslation = activeRules.any { it.receiveOnlineTranslation },
        receiveOnlineRomanization = activeRules.any { it.receiveOnlineRomanization },
        useLocalLyrics = activeRules.any { it.useLocalLyrics },
        useSuperLyricApi = activeRules.any { it.useSuperLyricApi },
        useLyriconApi = activeRules.any { it.useLyriconApi },
    )
}

fun buildRulesFromWizard(
    existingRules: List<ParserRule>,
    candidates: List<OobePlayerCandidate>,
    draft: OobePlayerDraftConfig,
    offlineModeEnabled: Boolean,
): List<ParserRule> {
    val candidateMap = candidates.associateBy { it.packageName }
    val knownMap = KNOWN_MUSIC_PLAYERS.associateBy { it.packageName }
    val ruleMap = existingRules.associateBy { it.packageName }.toMutableMap()

    for (rawPkg in draft.selectedPackages) {
        val pkg = rawPkg.trim()
        if (pkg.isEmpty()) continue

        val candidate = candidateMap[pkg]
        val knownSpec = candidate?.knownSpec ?: knownMap[pkg]
        val existing = ruleMap[pkg]

        val base = existing ?: ParserRule(
            packageName = pkg,
            customName = candidate?.displayName?.takeIf { it.isNotBlank() && it != pkg }
                ?: knownSpec?.fallbackDisplayName,
            enabled = true,
            usesCarProtocol = false,
            separatorPattern = knownSpec?.defaultSeparator ?: "-",
            fieldOrder = knownSpec?.defaultFieldOrder ?: FieldOrder.TITLE_ARTIST,
            onlineLyricProviderOrder = OnlineLyricProvider.defaultIdsForPackage(pkg),
        )

        val requestedPreset = draft.perPackagePreset[pkg] ?: draft.preset
        val effectivePreset = if (offlineModeEnabled && requestedPreset == OobeLyricSourcePreset.ONLINE) {
            OobeLyricSourcePreset.CAR_BLUETOOTH
        } else {
            requestedPreset
        }

        val resolvedCustomName = existing?.customName?.takeIf { it.isNotBlank() }
            ?: candidate?.displayName?.takeIf { it.isNotBlank() && it != pkg }
            ?: knownSpec?.fallbackDisplayName

        val resolvedProviderOrder = if (base.onlineLyricProviderOrder.isEmpty()) {
            OnlineLyricProvider.defaultIdsForPackage(pkg)
        } else {
            base.onlineLyricProviderOrder
        }

        val updated = when (effectivePreset) {
            OobeLyricSourcePreset.ONLINE -> base.copy(
                customName = resolvedCustomName,
                enabled = true,
                usesCarProtocol = false,
                useOnlineLyrics = true,
                useSmartOnlineLyricSelection = true,
                receiveOnlineTranslation = draft.receiveOnlineTranslation,
                receiveOnlineRomanization = draft.receiveOnlineRomanization,
                onlineLyricProviderOrder = resolvedProviderOrder,
                useLocalLyrics = draft.useLocalLyrics,
                useSuperLyricApi = draft.useSuperLyricApi,
                useLyriconApi = draft.useLyriconApi,
            )

            OobeLyricSourcePreset.CAR_BLUETOOTH -> base.copy(
                customName = resolvedCustomName,
                enabled = true,
                usesCarProtocol = true,
                useOnlineLyrics = false,
                separatorPattern = knownSpec?.defaultSeparator ?: base.separatorPattern,
                fieldOrder = knownSpec?.defaultFieldOrder ?: base.fieldOrder,
                onlineLyricProviderOrder = resolvedProviderOrder,
                useLocalLyrics = draft.useLocalLyrics,
                useSuperLyricApi = draft.useSuperLyricApi,
                useLyriconApi = draft.useLyriconApi,
            )

            OobeLyricSourcePreset.PLUGIN_API -> base.copy(
                customName = resolvedCustomName,
                enabled = true,
                usesCarProtocol = false,
                useOnlineLyrics = false,
                onlineLyricProviderOrder = resolvedProviderOrder,
                useSuperLyricApi = true,
                useLyriconApi = true,
                useLocalLyrics = draft.useLocalLyrics,
            )
        }

        ruleMap[pkg] = updated
    }

    return ruleMap.values.sorted()
}

fun scanMusicPlayers(
    context: Context,
    existingRules: List<ParserRule> = ParserRuleHelper.loadRules(context),
): List<OobePlayerCandidate> {
    val pm = context.packageManager
    val installedLabels = queryInstalledPackageLabels(context, pm)
    val knownMap = KNOWN_MUSIC_PLAYERS.associateBy { it.packageName }
    val existingMap = existingRules.associateBy { it.packageName }
    val seen = linkedSetOf<String>()
    val result = mutableListOf<OobePlayerCandidate>()

    fun addCandidate(pkg: String) {
        if (!seen.add(pkg)) return
        val known = knownMap[pkg]
        val existing = existingMap[pkg]
        val installedLabel = installedLabels[pkg]
        val installed = installedLabel != null || isPackageInstalled(pm, pkg)
        val resolvedName = installedLabel?.takeIf { it.isNotBlank() }
            ?: existing?.customName?.takeIf { it.isNotBlank() }
            ?: known?.fallbackNameRes?.let { runCatching { context.getString(it) }.getOrNull() }
            ?: known?.fallbackDisplayName
            ?: pkg
        result += OobePlayerCandidate(
            packageName = pkg,
            displayName = resolvedName,
            installed = installed,
            knownSpec = known,
        )
    }

    // Add known players first, then any custom rule packages
    KNOWN_MUSIC_PLAYERS.forEach { addCandidate(it.packageName) }
    existingRules.forEach { addCandidate(it.packageName) }

    return result.sortedWith(
        compareByDescending<OobePlayerCandidate> { it.installed }
            .thenBy { knownOrderIndex(it.packageName) }
            .thenBy { it.displayName.lowercase() }
    )
}

fun scanAllLaunchableApps(context: Context): List<OobePlayerCandidate> {
    val pm = context.packageManager
    val labels = queryInstalledPackageLabels(context, pm)
    val knownMap = KNOWN_MUSIC_PLAYERS.associateBy { it.packageName }
    val selfPkg = context.packageName

    return labels.entries
        .asSequence()
        .filter { (pkg, _) -> pkg != selfPkg }
        .map { (pkg, label) ->
            val known = knownMap[pkg]
            OobePlayerCandidate(
                packageName = pkg,
                displayName = label.ifBlank { known?.fallbackDisplayName ?: pkg },
                installed = true,
                knownSpec = known,
            )
        }
        .sortedWith(
            compareByDescending<OobePlayerCandidate> { it.knownSpec != null }
                .thenBy { it.displayName.lowercase() }
        )
        .toList()
}

private fun knownOrderIndex(pkg: String): Int {
    val idx = KNOWN_MUSIC_PLAYERS.indexOfFirst { it.packageName == pkg }
    return if (idx >= 0) idx else Int.MAX_VALUE
}

private fun queryInstalledPackageLabels(
    context: Context,
    pm: PackageManager,
): Map<String, String> {
    val labels = linkedMapOf<String, String>()
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val mediaServiceActions = listOf(
        "androidx.media3.session.MediaSessionService",
        "android.media.browse.MediaBrowserService",
    )

    val _ = runCatching {
        val activities = pm.queryIntentActivities(launcherIntent, 0)
        for (info in activities) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName) continue
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            labels.putIfAbsent(pkg, label)
        }
    }

    for (action in mediaServiceActions) {
        val _ = runCatching {
            val services = pm.queryIntentServices(Intent(action), 0)
            for (info in services) {
                val pkg = info.serviceInfo?.packageName ?: continue
                if (pkg == context.packageName) continue
                if (!labels.containsKey(pkg)) {
                    val label = runCatching {
                        val appInfo = pm.getApplicationInfo(pkg, 0)
                        pm.getApplicationLabel(appInfo).toString()
                    }.getOrDefault(pkg)
                    labels[pkg] = label
                }
            }
        }
    }

    return labels
}

private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean =
    runCatching {
        pm.getApplicationInfo(packageName, 0)
        true
    }.getOrDefault(false)

fun loadAppIconBitmap(context: Context, packageName: String): Bitmap? =
    runCatching {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        drawableToBitmap(drawable)
    }.getOrNull()

fun loadSelfAppIconBitmap(context: Context): Bitmap {
    val drawable = context.packageManager.getApplicationIcon(context.packageName)
    return drawableToBitmap(drawable)
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: 192
    val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: 192
    val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

fun launchMusicPlayer(context: Context, packageName: String, displayName: String) {
    val opened = runCatching {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return@runCatching false
        context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
    if (!opened) {
        val message = context.getString(R.string.media_control_cannot_open, displayName.ifBlank { packageName })
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}

enum class OobeSystemStatus {
    FullSupport,
    CommunityVerified,
    UntestedA16,
    SuperIslandOnly,
    Unsupported
}

fun checkOobeSystemStatus(): OobeSystemStatus {
    val sdkInt = Build.VERSION.SDK_INT
    val romType = RomUtils.getRomType()

    if (RomUtils.isLiveUpdateSupported() && RomUtils.isHyperOs()) {
        return OobeSystemStatus.FullSupport
    }

    if (sdkInt >= 36) {
        return when (romType) {
            "ColorOS", "OneUI", "AOSP" -> OobeSystemStatus.CommunityVerified
            else -> OobeSystemStatus.UntestedA16
        }
    }

    if (RomUtils.isHyperOs() && RomUtils.isHyperOsVersionAtLeast(3, 0, 0)) {
        return OobeSystemStatus.SuperIslandOnly
    }

    return OobeSystemStatus.Unsupported
}

fun checkNotificationListenerPermission(context: Context): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}

fun checkPostNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}

fun checkBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

/**
 * Checks whether the current Android 16+ system supports Live Update promoted notifications
 * and whether the permission is still pending.
 */
fun checkPromotedNotificationNeedsAttention(context: Context): Boolean {
    return RomUtils.isLiveUpdateSupported() && !RomUtils.canPostPromotedNotifications(context)
}
