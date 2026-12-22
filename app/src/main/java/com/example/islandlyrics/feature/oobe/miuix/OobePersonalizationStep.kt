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

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.example.islandlyrics.R
import com.example.islandlyrics.core.platform.RomUtils
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.theme.ThemeHelper
import com.example.islandlyrics.feature.oobe.OobeStep
import com.example.islandlyrics.runtime.service.LyricService
import com.example.islandlyrics.ui.miuix.blur.MiuixVisualStyleSelector
import com.example.islandlyrics.ui.overlay.config.CapsuleRenderMode
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference as SuperSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class OobeThemeModeOption {
    FOLLOW_SYSTEM,
    LIGHT,
    DARK
}

@Composable
internal fun OobePersonalizationStep(
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { AppPreferences.of(context) }

    var followSystem by remember {
        mutableStateOf(prefs.getBoolean(AppPreferences.Keys.THEME_FOLLOW_SYSTEM, true))
    }
    var darkMode by remember {
        mutableStateOf(prefs.getBoolean(AppPreferences.Keys.THEME_DARK_MODE, false))
    }
    var cardBlurEnabled by remember {
        mutableStateOf(prefs.getBoolean(AppPreferences.Keys.CARD_BLUR_ENABLED, false))
    }
    var materialStyle by remember {
        mutableStateOf(AppPreferences.miuixMaterialStyle(prefs))
    }

    val isHyperOs = remember { RomUtils.isHyperOs() }
    val isLiveUpdateSupported = remember { RomUtils.isLiveUpdateSupported() }
    var capsuleRenderMode by remember { mutableStateOf(CapsuleRenderMode.read(prefs)) }
    val effectiveMode = if (!isLiveUpdateSupported && capsuleRenderMode == CapsuleRenderMode.LIVE_UPDATE) {
        CapsuleRenderMode.XIAOMI_SUPER_ISLAND
    } else {
        capsuleRenderMode
    }
    val superIslandActive = effectiveMode == CapsuleRenderMode.XIAOMI_SUPER_ISLAND

    var superIslandLyricMode by remember { mutableStateOf(AppPreferences.superIslandLyricMode(prefs)) }
    var standardLeftCover by remember {
        mutableStateOf(AppPreferences.isSuperIslandStandardShowLeftCoverEnabled(prefs))
    }
    var fullLeftCover by remember {
        mutableStateOf(AppPreferences.isSuperIslandFullLyricLeftCoverEnabled(prefs))
    }
    var rightProgressRing by remember {
        mutableStateOf(AppPreferences.isSuperIslandCollapsedRightProgressRingEnabled(prefs))
    }
    var liveUpdateShowProgress by remember {
        mutableStateOf(AppPreferences.isLiveUpdateShowProgressBar(prefs))
    }
    var progressColorEnabled by remember {
        mutableStateOf(AppPreferences.isProgressBarColorEnabled(prefs))
    }

    val currentThemeMode = when {
        followSystem -> OobeThemeModeOption.FOLLOW_SYSTEM
        darkMode -> OobeThemeModeOption.DARK
        else -> OobeThemeModeOption.LIGHT
    }

    fun selectThemeMode(option: OobeThemeModeOption) {
        when (option) {
            OobeThemeModeOption.FOLLOW_SYSTEM -> {
                followSystem = true
                ThemeHelper.setFollowSystem(context, true)
            }
            OobeThemeModeOption.LIGHT -> {
                followSystem = false
                darkMode = false
                ThemeHelper.setDarkMode(context, false)
                ThemeHelper.setFollowSystem(context, false)
            }
            OobeThemeModeOption.DARK -> {
                followSystem = false
                darkMode = true
                ThemeHelper.setDarkMode(context, true)
                ThemeHelper.setFollowSystem(context, false)
            }
        }
    }

    fun selectCapsuleMode(mode: CapsuleRenderMode) {
        if (capsuleRenderMode == mode) return
        capsuleRenderMode = mode
        CapsuleRenderMode.write(prefs, mode)
        if (LyricService.isAlive) {
            val _ = runCatching {
                context.startService(
                    Intent(context, LyricService::class.java).setAction("ACTION_SET_CAPSULE_RENDER_MODE")
                )
            }
        }
    }

    MiuixOobeStepScaffold(
        step = OobeStep.PERSONALIZATION,
        title = stringResource(R.string.oobe_step_05_title),
        subtitle = stringResource(R.string.oobe_step_05_subtitle),
        showBack = true,
        onBack = onBack,
        actionText = stringResource(R.string.oobe_next),
        onAction = onNext,
        topBarSkipText = stringResource(R.string.oobe_skip),
        onTopBarSkip = onSkip,
    ) {
        SmallTitle(text = stringResource(R.string.oobe_personalize_section_appearance))
        OobeSectionCard(insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = stringResource(R.string.oobe_personalize_theme_mode),
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeOptionPill(
                    label = stringResource(R.string.oobe_theme_follow_system),
                    selected = currentThemeMode == OobeThemeModeOption.FOLLOW_SYSTEM,
                    onClick = { selectThemeMode(OobeThemeModeOption.FOLLOW_SYSTEM) },
                    modifier = Modifier.weight(1f)
                )
                ThemeOptionPill(
                    label = stringResource(R.string.oobe_theme_light),
                    selected = currentThemeMode == OobeThemeModeOption.LIGHT,
                    onClick = { selectThemeMode(OobeThemeModeOption.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
                ThemeOptionPill(
                    label = stringResource(R.string.oobe_theme_dark),
                    selected = currentThemeMode == OobeThemeModeOption.DARK,
                    onClick = { selectThemeMode(OobeThemeModeOption.DARK) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OobeListCard {
            SuperSwitch(
                checked = cardBlurEnabled,
                onCheckedChange = { enabled ->
                    cardBlurEnabled = enabled
                    prefs.edit { putBoolean(AppPreferences.Keys.CARD_BLUR_ENABLED, enabled) }
                },
                title = stringResource(R.string.settings_card_blur),
                summary = stringResource(R.string.settings_card_blur_desc)
            )
            AnimatedVisibility(visible = cardBlurEnabled) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    MiuixVisualStyleSelector(
                        selectedStyle = materialStyle,
                        onSelectStyle = { style ->
                            materialStyle = style
                            AppPreferences.setMiuixMaterialStyle(prefs, style)
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        SmallTitle(text = stringResource(R.string.oobe_personalize_section_capsule))

        OobeSectionCard(insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.oobe_personalize_preview_label),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                OobeStatusBadge(
                    text = stringResource(
                        if (superIslandActive) {
                            R.string.capsule_mode_super_island
                        } else {
                            R.string.capsule_mode_live_update
                        }
                    ),
                    tone = OobeBadgeTone.PRIMARY
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OobeMiuixCapsulePreview(
                superIslandEnabled = superIslandActive,
                superIslandLyricMode = superIslandLyricMode,
                superIslandShowLeftCover = if (superIslandLyricMode == "full") fullLeftCover else standardLeftCover,
                rightProgressRingEnabled = rightProgressRing,
                liveUpdateShowProgressBar = liveUpdateShowProgress,
                liveUpdateProgressColorEnabled = progressColorEnabled
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        OobeListCard {
            if (isHyperOs && isLiveUpdateSupported) {
                RadioButtonPreference(
                    title = stringResource(R.string.capsule_mode_super_island),
                    summary = stringResource(R.string.capsule_mode_super_island_desc),
                    selected = superIslandActive,
                    radioButtonLocation = RadioButtonLocation.Start,
                    onClick = { selectCapsuleMode(CapsuleRenderMode.XIAOMI_SUPER_ISLAND) }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                RadioButtonPreference(
                    title = stringResource(R.string.capsule_mode_live_update),
                    summary = stringResource(R.string.capsule_mode_live_update_desc),
                    selected = !superIslandActive,
                    radioButtonLocation = RadioButtonLocation.Start,
                    onClick = { selectCapsuleMode(CapsuleRenderMode.LIVE_UPDATE) }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            }

            if (superIslandActive) {
                RadioButtonPreference(
                    title = stringResource(R.string.super_island_lyric_mode_standard),
                    summary = stringResource(R.string.super_island_lyric_mode_standard_desc),
                    selected = superIslandLyricMode == "standard",
                    radioButtonLocation = RadioButtonLocation.Start,
                    onClick = {
                        superIslandLyricMode = "standard"
                        prefs.edit { putString(AppPreferences.Keys.SUPER_ISLAND_LYRIC_MODE, "standard") }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                RadioButtonPreference(
                    title = stringResource(R.string.super_island_lyric_mode_full),
                    summary = stringResource(R.string.super_island_lyric_mode_full_desc),
                    selected = superIslandLyricMode == "full",
                    radioButtonLocation = RadioButtonLocation.Start,
                    onClick = {
                        superIslandLyricMode = "full"
                        prefs.edit { putString(AppPreferences.Keys.SUPER_ISLAND_LYRIC_MODE, "full") }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                val currentLeftCover = if (superIslandLyricMode == "full") fullLeftCover else standardLeftCover
                SuperSwitch(
                    checked = currentLeftCover,
                    onCheckedChange = { checked ->
                        if (superIslandLyricMode == "full") {
                            fullLeftCover = checked
                            prefs.edit {
                                putBoolean(AppPreferences.Keys.SUPER_ISLAND_FULL_LYRIC_SHOW_LEFT_COVER, checked)
                            }
                        } else {
                            standardLeftCover = checked
                            prefs.edit {
                                putBoolean(AppPreferences.Keys.SUPER_ISLAND_STANDARD_SHOW_LEFT_COVER, checked)
                            }
                        }
                    },
                    title = stringResource(R.string.oobe_personalize_show_left_cover),
                    summary = stringResource(R.string.oobe_personalize_show_left_cover_desc)
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                SuperSwitch(
                    checked = rightProgressRing,
                    onCheckedChange = { checked ->
                        rightProgressRing = checked
                        prefs.edit {
                            putBoolean(AppPreferences.Keys.SUPER_ISLAND_COLLAPSED_RIGHT_PROGRESS_RING, checked)
                        }
                    },
                    title = stringResource(R.string.oobe_personalize_right_progress_ring),
                    summary = stringResource(R.string.oobe_personalize_right_progress_ring_desc)
                )
            } else {
                SuperSwitch(
                    checked = liveUpdateShowProgress,
                    onCheckedChange = { checked ->
                        liveUpdateShowProgress = checked
                        prefs.edit {
                            putBoolean(AppPreferences.Keys.LIVE_UPDATE_SHOW_PROGRESS_BAR, checked)
                        }
                    },
                    title = stringResource(R.string.settings_live_update_show_progress_bar),
                    summary = stringResource(R.string.settings_live_update_show_progress_bar_desc)
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                SuperSwitch(
                    checked = progressColorEnabled,
                    enabled = liveUpdateShowProgress,
                    onCheckedChange = { checked ->
                        progressColorEnabled = checked
                        prefs.edit {
                            putBoolean(AppPreferences.Keys.PROGRESS_BAR_COLOR_ENABLED, checked)
                        }
                    },
                    title = stringResource(R.string.settings_progress_color),
                    summary = stringResource(R.string.settings_progress_color_desc)
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    val bgColor = if (selected) {
        MiuixTheme.colorScheme.tertiaryContainer
    } else {
        MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (selected) {
        MiuixTheme.colorScheme.primary
    } else {
        Color.Transparent
    }
    val textColor = if (selected) {
        MiuixTheme.colorScheme.onTertiaryContainer
    } else {
        MiuixTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(width = 1.5.dp, color = borderColor, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
