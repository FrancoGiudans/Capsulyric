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

package com.example.islandlyrics.feature.oobe.miuix

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.islandlyrics.R
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.feature.oobe.OobeStep
import com.example.islandlyrics.feature.oobe.checkBatteryOptimizationIgnored
import com.example.islandlyrics.feature.oobe.checkNotificationListenerPermission
import com.example.islandlyrics.feature.oobe.checkPostNotificationPermission
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.PrivacySecurity
import top.yukonga.miuix.kmp.preference.ArrowPreference as SuperArrow
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
@SuppressLint("BatteryLife")
internal fun OobePermissionsStep(
    restoredFromBackup: Boolean,
    listenerGranted: Boolean,
    postGranted: Boolean,
    onListenerGrantedChange: (Boolean) -> Unit,
    onPostGrantedChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var batteryGranted by remember { mutableStateOf(checkBatteryOptimizationIgnored(context)) }
    val showPromotedPermission = remember { RomUtils.isLiveUpdateSupported() }
    var promotedGranted by remember {
        mutableStateOf(!showPromotedPermission || RomUtils.canPostPromotedNotifications(context))
    }
    val autostartIntent = remember { RomUtils.getAutostartPermissionIntent(context) }
    val showAutostart = remember { RomUtils.isHeavySkin() && autostartIntent != null }
    var showListenerScopeDialog by remember { mutableStateOf(false) }
    var showPostNotificationSettings by remember { mutableStateOf(false) }

    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPostGrantedChange(granted)
        showPostNotificationSettings = !granted
    }

    MiuixBackHandler(enabled = showListenerScopeDialog) {
        showListenerScopeDialog = false
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onListenerGrantedChange(checkNotificationListenerPermission(context))
                onPostGrantedChange(checkPostNotificationPermission(context))
                batteryGranted = checkBatteryOptimizationIgnored(context)
                if (showPromotedPermission) {
                    promotedGranted = RomUtils.canPostPromotedNotifications(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    MiuixOobeStepScaffold(
        step = OobeStep.PERMISSIONS,
        title = stringResource(R.string.oobe_step_03_title),
        subtitle = stringResource(R.string.oobe_step_03_subtitle),
        showBack = true,
        onBack = onBack,
        actionText = stringResource(
            if (restoredFromBackup) R.string.oobe_perm_continue_to_ready else R.string.oobe_next
        ),
        onAction = onNext,
        actionEnabled = listenerGranted && postGranted,
        actionHint = stringResource(R.string.oobe_perm_required_hint),
        overlay = {
            MiuixBlurDialog(
                show = showListenerScopeDialog,
                title = stringResource(R.string.oobe_perm_listener_title),
                onDismissRequest = { showListenerScopeDialog = false }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.oobe_perm_listener_scope),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TextButton(
                            text = stringResource(R.string.dialog_btn_cancel),
                            onClick = { showListenerScopeDialog = false },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColors(
                                textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                            )
                        )
                        TextButton(
                            text = stringResource(R.string.dialog_btn_understand),
                            onClick = {
                                showListenerScopeDialog = false
                                val _ = runCatching {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary()
                        )
                    }
                }
            }
        }
    ) {
        if (restoredFromBackup) {
            OobeSectionCard {
                OobeStatusBadge(
                    text = stringResource(R.string.oobe_restore_banner_badge),
                    tone = OobeBadgeTone.POSITIVE
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.oobe_restore_banner_desc),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        OobeSectionCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.PrivacySecurity),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.oobe_privacy_title),
                    style = MiuixTheme.textStyles.headline2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.oobe_privacy_card_desc),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        SmallTitle(text = stringResource(R.string.oobe_perm_group_required))
        OobeListCard {
            SuperArrow(
                title = stringResource(R.string.oobe_perm_listener_title),
                summary = stringResource(R.string.oobe_perm_listener_desc),
                endActions = {
                    OobeStatusBadge(
                        text = stringResource(
                            if (listenerGranted) R.string.oobe_btn_granted else R.string.oobe_perm_pending
                        ),
                        tone = if (listenerGranted) OobeBadgeTone.POSITIVE else OobeBadgeTone.WARNING
                    )
                },
                onClick = {
                    if (!listenerGranted) {
                        showListenerScopeDialog = true
                    } else {
                        val _ = runCatching {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    }
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            SuperArrow(
                title = stringResource(R.string.oobe_perm_post_title),
                summary = stringResource(R.string.oobe_perm_post_desc),
                endActions = {
                    OobeStatusBadge(
                        text = stringResource(
                            if (postGranted) R.string.oobe_btn_granted else R.string.oobe_perm_pending
                        ),
                        tone = if (postGranted) OobeBadgeTone.POSITIVE else OobeBadgeTone.WARNING
                    )
                },
                onClick = {
                    if (postGranted || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        openPostNotificationSettings(context)
                    } else {
                        postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
            if (showPostNotificationSettings && !postGranted) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                SuperArrow(
                    title = stringResource(R.string.main_status_open_settings),
                    summary = stringResource(R.string.oobe_perm_open_system_notification_desc),
                    onClick = { openPostNotificationSettings(context) }
                )
            }
            if (showPromotedPermission) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                SuperArrow(
                    title = stringResource(R.string.oobe_perm_promoted_title),
                    summary = stringResource(R.string.oobe_perm_promoted_desc),
                    endActions = {
                        OobeStatusBadge(
                            text = stringResource(
                                if (promotedGranted) R.string.oobe_btn_granted else R.string.oobe_perm_recommended
                            ),
                            tone = if (promotedGranted) OobeBadgeTone.POSITIVE else OobeBadgeTone.NEUTRAL
                        )
                    },
                    onClick = { openPromotedNotificationSettings(context) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        SmallTitle(text = stringResource(R.string.oobe_perm_group_background))
        OobeListCard {
            SuperArrow(
                title = stringResource(R.string.oobe_perm_battery_title),
                summary = stringResource(R.string.oobe_perm_battery_desc),
                endActions = {
                    OobeStatusBadge(
                        text = stringResource(
                            if (batteryGranted) R.string.oobe_perm_battery_ignored else R.string.oobe_perm_optional
                        ),
                        tone = if (batteryGranted) OobeBadgeTone.POSITIVE else OobeBadgeTone.NEUTRAL
                    )
                },
                onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = "package:${context.packageName}".toUri()
                    }
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            val _ = runCatching {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        }
                }
            )
            if (showAutostart && autostartIntent != null) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                SuperArrow(
                    title = stringResource(R.string.oobe_perm_autostart_title),
                    summary = stringResource(R.string.oobe_perm_autostart_desc),
                    endActions = {
                        OobeStatusBadge(
                            text = stringResource(R.string.oobe_perm_optional),
                            tone = OobeBadgeTone.NEUTRAL
                        )
                    },
                    onClick = {
                        val _ = runCatching { context.startActivity(autostartIntent) }
                    }
                )
            }
        }
    }
}

private fun openPostNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        })
    }
}

private fun openPromotedNotificationSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= 36) {
        val promotedIntent = Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS").apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        val launched = runCatching {
            context.startActivity(promotedIntent)
            true
        }.getOrDefault(false)
        if (launched) return
    }
    openPostNotificationSettings(context)
}
