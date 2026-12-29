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

package com.example.islandlyrics.feature.customsettings.miuix

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.customsettings.CustomSettingsTab
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackOledClockSettings
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackSettings
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.blur.LocalMiuixBlurEnabled
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.effects.syncAfterProgrammaticScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.miuix.search.MiuixLookingForOtherSettings
import com.example.islandlyrics.ui.miuix.search.OtherSettingLink
import com.example.islandlyrics.ui.miuix.search.miuixSettingHighlight
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

@Composable
fun MiuixFullscreenPlaybackSettingsScreen(
    onBack: () -> Unit,
    targetItemKey: String? = null,
    onNavigate: ((SettingsSearchAction.Navigate) -> Unit)? = null,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences.of(context) }
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyListState()
    val targetBringIntoViewRequester = remember { BringIntoViewRequester() }
    var activeHighlightKey by remember(targetItemKey) { mutableStateOf(targetItemKey) }

    val layoutInfo = LocalAppWindowLayout.current
    val cardBlurEnabled = LocalMiuixBlurEnabled.current
    LaunchedEffect(activeHighlightKey) {
        if (activeHighlightKey != null) {
            delay(120)
            targetBringIntoViewRequester.bringIntoView()
            scrollBehavior.syncAfterProgrammaticScroll(listState, layoutInfo.useCompactTopBar, cardBlurEnabled)
        }
    }

    @Composable
    fun settingModifier(key: String): Modifier {
        val requesterModifier = if (activeHighlightKey == key) {
            Modifier.bringIntoViewRequester(targetBringIntoViewRequester)
        } else {
            Modifier
        }
        return requesterModifier.miuixSettingHighlight(
            targetKey = activeHighlightKey,
            currentKey = key,
            onHighlightComplete = { activeHighlightKey = null },
        )
    }

    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                title = stringResource(R.string.settings_fullscreen_playback),
                largeTitle = stringResource(R.string.settings_fullscreen_playback),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (showBackButton) {
                        MiuixTopBarIconButton(onClick = onBack, legacyModifier = Modifier.padding(start = 12.dp)) {
                            MiuixBackIcon(contentDescription = stringResource(R.string.online_lyric_debug_back))
                        }
                    }
                },
            )
        },
        popupHost = { MiuixPopupHost() },
    ) { padding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutInfo = LocalAppWindowLayout.current
            val layoutDirection = LocalLayoutDirection.current
            val singlePaneHorizontalExtra = if (
                layoutInfo.maxReadableWidth != Dp.Unspecified &&
                maxWidth > layoutInfo.maxReadableWidth
            ) {
                (maxWidth - layoutInfo.maxReadableWidth) / 2
            } else {
                0.dp
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .miuixPageScroll(scrollBehavior),
                contentPadding = padding.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraTop = 12.dp,
                    extraStart = singlePaneHorizontalExtra,
                    extraEnd = singlePaneHorizontalExtra,
                    extraBottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                ),
            ) {
                item {
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                        LyricsPlaybackSettings(
                            prefs = prefs,
                            settingModifier = { settingModifier(it) },
                        )
                    }
                }
                item {
                    SmallTitle(text = stringResource(R.string.lyrics_playback_oled_clock))
                }
                item {
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                        LyricsPlaybackOledClockSettings(
                            prefs = prefs,
                            settingModifier = { settingModifier(it) },
                        )
                    }
                }
                item {
                    MiuixLookingForOtherSettings(
                        links = listOf(
                            OtherSettingLink(
                                titleRes = R.string.tab_capsule,
                                action = SettingsSearchAction.Navigate(
                                    target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                    tab = CustomSettingsTab.CAPSULE,
                                ),
                            ),
                            OtherSettingLink(
                                titleRes = R.string.tab_notification,
                                action = SettingsSearchAction.Navigate(
                                    target = SettingsNavigationTarget.CAPSULE_NOTIFICATION,
                                    tab = CustomSettingsTab.NOTIFICATION,
                                ),
                            ),
                            OtherSettingLink(
                                titleRes = R.string.settings_floating_lyrics,
                                action = SettingsSearchAction.Navigate(
                                    target = SettingsNavigationTarget.DESKTOP_LYRICS,
                                ),
                            ),
                            OtherSettingLink(
                                titleRes = R.string.page_title_personalization,
                                action = SettingsSearchAction.Navigate(
                                    target = SettingsNavigationTarget.APP_UI,
                                ),
                            ),
                        ),
                        onNavigate = onNavigate,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }
}
