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

package com.example.islandlyrics.feature.customsettings.material

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.customsettings.CustomSettingsTab
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackOledClockPreferences
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackPreference
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackTypography
import com.example.islandlyrics.feature.main.miuix.OledClockSecondaryTextMode
import com.example.islandlyrics.feature.main.miuix.OledClockThemeColorMode
import com.example.islandlyrics.feature.settings.material.MaterialLookingForOtherSettings
import com.example.islandlyrics.feature.settings.material.MaterialOtherSettingLink
import com.example.islandlyrics.feature.settings.material.SettingsCard
import com.example.islandlyrics.feature.settings.material.SettingsCardDivider
import com.example.islandlyrics.feature.settings.material.SettingsSectionHeader
import com.example.islandlyrics.feature.settings.material.SettingsSwitchItem
import com.example.islandlyrics.feature.settings.material.SettingsTextItem
import com.example.islandlyrics.ui.adaptive.AdaptiveReadableBox
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.material.SettingsSlider
import com.example.islandlyrics.ui.material.blur.MaterialBlurDropdownMenu
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.material.search.materialSettingHighlight
import com.example.islandlyrics.ui.overlay.floating.FloatingLyricsTextWeight
import com.example.islandlyrics.ui.theme.material.MaterialBlurMediumTopAppBar
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullscreenPlaybackSettingsScreen(
    onBack: () -> Unit,
    targetItemKey: String? = null,
    onNavigate: ((SettingsSearchAction.Navigate) -> Unit)? = null,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences.of(context) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val targetBringIntoViewRequester = remember { BringIntoViewRequester() }
    var activeHighlightKey by remember(targetItemKey) { mutableStateOf(targetItemKey) }

    LaunchedEffect(activeHighlightKey) {
        if (activeHighlightKey != null) {
            delay(120)
            targetBringIntoViewRequester.bringIntoView()
        }
    }

    @Composable
    fun settingModifier(key: String): Modifier {
        val requesterModifier = if (activeHighlightKey == key) {
            Modifier.bringIntoViewRequester(targetBringIntoViewRequester)
        } else {
            Modifier
        }
        return requesterModifier.materialSettingHighlight(
            targetKey = activeHighlightKey,
            currentKey = key,
            onHighlightComplete = { activeHighlightKey = null },
        )
    }

    val fullscreenSwitches = listOf(
        Triple(LyricsPlaybackPreference.AlbumProgress, R.string.settings_fullscreen_playback_album_progress, null),
        Triple(LyricsPlaybackPreference.LyricBlur, R.string.settings_fullscreen_playback_lyric_blur, null),
        Triple(LyricsPlaybackPreference.AlbumText, R.string.settings_fullscreen_playback_album_text, null),
        Triple(LyricsPlaybackPreference.KeepScreenOn, R.string.settings_fullscreen_playback_keep_screen_on, null),
        Triple(LyricsPlaybackPreference.HideSystemBars, R.string.settings_fullscreen_playback_hide_system_bars, null),
        Triple(
            LyricsPlaybackPreference.AutoHideControls,
            R.string.settings_fullscreen_playback_auto_hide_controls,
            R.string.settings_fullscreen_playback_auto_hide_controls_summary,
        ),
        Triple(
            LyricsPlaybackPreference.AutoFollow,
            R.string.settings_fullscreen_playback_auto_follow,
            R.string.settings_fullscreen_playback_auto_follow_summary,
        ),
        Triple(
            LyricsPlaybackPreference.ShowWriters,
            R.string.settings_fullscreen_playback_show_writers,
            R.string.settings_fullscreen_playback_show_writers_summary,
        ),
        Triple(
            LyricsPlaybackPreference.DuetAlignment,
            R.string.settings_fullscreen_playback_duet_alignment,
            R.string.settings_fullscreen_playback_duet_alignment_summary,
        ),
    )

    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            MaterialBlurMediumTopAppBar(
                title = { Text(stringResource(R.string.settings_fullscreen_playback)) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.online_lyric_debug_back),
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        containerColor = materialPageContainerColor(),
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        AdaptiveReadableBox(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    innerPadding.adaptiveContentPadding(
                        layoutDirection = layoutDirection,
                        extraTop = 12.dp,
                        extraBottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    )
                ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsCard {
                    fullscreenSwitches.forEachIndexed { index, (pref, labelRes, summaryRes) ->
                        if (index > 0) SettingsCardDivider()
                        SettingsSwitchItem(
                            title = stringResource(labelRes),
                            subtitle = summaryRes?.let { stringResource(it) },
                            checked = pref.observe(prefs),
                            modifier = settingModifier(pref.settingKey),
                            onCheckedChange = { pref.set(prefs, it) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val typography = LyricsPlaybackTypography.observe(prefs)
                SettingsCard {
                    PlaybackSlider(
                        title = stringResource(R.string.settings_floating_text_size),
                        value = typography.size,
                        valueText = stringResource(R.string.floating_settings_text_size_value, typography.size),
                        range = LyricsPlaybackTypography.sizeRange,
                        modifier = settingModifier(LyricsPlaybackTypography.TextSizeSettingKey),
                        onValueChange = { LyricsPlaybackTypography.setSize(prefs, it) },
                    )
                    SettingsCardDivider()
                    PlaybackDropdown(
                        title = stringResource(R.string.settings_floating_text_weight),
                        options = FloatingLyricsTextWeight.entries,
                        selected = typography.weight,
                        label = { it.label },
                        modifier = settingModifier(LyricsPlaybackTypography.TextWeightSettingKey),
                        onSelect = { LyricsPlaybackTypography.setWeight(prefs, it) },
                    )
                }

                SettingsSectionHeader(stringResource(R.string.lyrics_playback_oled_clock))
                OledClockSettings(prefs, settingModifier = { settingModifier(it) })

                MaterialLookingForOtherSettings(
                    links = listOf(
                        MaterialOtherSettingLink(
                            titleRes = R.string.tab_capsule,
                            action = SettingsSearchAction.Navigate(
                                target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                tab = CustomSettingsTab.CAPSULE,
                            ),
                        ),
                        MaterialOtherSettingLink(
                            titleRes = R.string.tab_notification,
                            action = SettingsSearchAction.Navigate(
                                target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                tab = CustomSettingsTab.NOTIFICATION,
                            ),
                        ),
                        MaterialOtherSettingLink(
                            titleRes = R.string.settings_floating_lyrics,
                            action = SettingsSearchAction.Navigate(
                                target = SettingsNavigationTarget.DESKTOP_LYRICS,
                            ),
                        ),
                        MaterialOtherSettingLink(
                            titleRes = R.string.page_title_personalization,
                            action = SettingsSearchAction.Navigate(
                                target = SettingsNavigationTarget.APP_UI,
                            ),
                        ),
                    ),
                    onNavigate = onNavigate,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun OledClockSettings(
    prefs: SharedPreferences,
    settingModifier: @Composable (String) -> Modifier,
) {
    val clock = LyricsPlaybackOledClockPreferences
    val config = clock.observe(prefs)
    SettingsCard {
        PlaybackSlider(
            title = stringResource(R.string.settings_oled_clock_brightness),
            value = config.brightnessPercent,
            valueText = "${config.brightnessPercent}%",
            range = clock.brightnessRange,
            steps = clock.brightnessSteps,
            modifier = settingModifier(clock.BrightnessSettingKey),
            onValueChange = { clock.setBrightness(prefs, it) },
        )
        SettingsCardDivider()
        PlaybackDropdown(
            title = stringResource(R.string.settings_oled_clock_style),
            options = listOf(false, true),
            selected = config.analogClock,
            label = { analog -> if (analog) R.string.oled_clock_style_analog else R.string.oled_clock_style_digital },
            modifier = settingModifier(clock.ClockStyleSettingKey),
            onSelect = { clock.setAnalogClock(prefs, it) },
        )
        SettingsCardDivider()
        PlaybackDropdown(
            title = stringResource(R.string.settings_oled_clock_theme_color),
            subtitle = stringResource(config.themeColorMode.description),
            options = OledClockThemeColorMode.entries,
            selected = config.themeColorMode,
            label = { it.label },
            modifier = settingModifier(clock.ThemeColorSettingKey),
            onSelect = { clock.setThemeColorMode(prefs, it) },
        )
        if (config.themeColorMode == OledClockThemeColorMode.CUSTOM) {
            var draft by remember { mutableStateOf<Color?>(null) }
            val savedColor = Color(config.customColorArgb)
            SettingsCardDivider()
            MaterialEditableColorSection(
                title = stringResource(R.string.settings_oled_clock_custom_color),
                // The clock renders opaque RGB. Preserve the saved alpha when editing from Material.
                color = (draft ?: savedColor).copy(alpha = 1f),
                showAlphaSlider = false,
                isEditing = draft != null,
                defaultActionText = stringResource(R.string.settings_color_default),
                modifier = settingModifier(clock.CustomColorSettingKey),
                onStartEditing = { draft = savedColor },
                onColorChanged = { draft = it },
                onApply = {
                    draft?.let { clock.setCustomColor(prefs, it.copy(alpha = savedColor.alpha).toArgb()) }
                    draft = null
                },
                onCancel = { draft = null },
                onUseDefault = {
                    clock.setCustomColor(prefs, clock.DEFAULT_CUSTOM_COLOR)
                    draft = null
                },
            )
        }
        SettingsCardDivider()
        PlaybackDropdown(
            title = stringResource(R.string.settings_oled_clock_secondary_text),
            options = OledClockSecondaryTextMode.entries,
            selected = config.secondaryTextMode,
            label = { it.label },
            modifier = settingModifier(clock.SecondaryTextSettingKey),
            onSelect = { clock.setSecondaryTextMode(prefs, it) },
        )
    }
}

@Composable
private fun PlaybackSlider(
    title: String,
    value: Int,
    valueText: String,
    range: IntRange,
    modifier: Modifier,
    steps: Int = range.last - range.first - 1,
    onValueChange: (Int) -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            content = { Text(title, style = MaterialTheme.typography.bodyLarge) },
            trailingContent = {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        SettingsSlider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = steps,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun <T> PlaybackDropdown(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    modifier: Modifier,
    subtitle: String? = null,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxWidth()) {
        SettingsTextItem(
            title = title,
            subtitle = subtitle,
            value = stringResource(label(selected)),
            onClick = { expanded = true },
        )
        Box(Modifier.matchParentSize().wrapContentSize(Alignment.Center)) {
            MaterialBlurDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label(option))) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
