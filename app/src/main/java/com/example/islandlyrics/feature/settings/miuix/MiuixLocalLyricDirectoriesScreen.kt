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
 *  *
 *  *
 */

package com.example.islandlyrics.feature.settings.miuix

import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.cache.CacheManagementActivity
import com.example.islandlyrics.feature.locallyrics.LocalLyricDirectoryActivity
import com.example.islandlyrics.feature.parserrule.ParserRuleActivity
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.miuix.search.MiuixLookingForOtherSettings
import com.example.islandlyrics.ui.miuix.search.OtherSettingLink
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MiuixLocalLyricDirectoriesScreen(
    onBack: () -> Unit,
    onOpenDirectory: ((Uri, String) -> Unit)? = null,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val state = rememberLocalLyricDirectoriesState()

    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                scrollBehavior = scrollBehavior,
                title = stringResource(R.string.settings_local_lyrics_title),
                largeTitle = stringResource(R.string.settings_local_lyrics_title),
                navigationIcon = {
                    if (showBackButton) {
                        MiuixTopBarIconButton(onClick = onBack, legacyModifier = Modifier.padding(start = 12.dp)) {
                            MiuixBackIcon(contentDescription = stringResource(R.string.action_back))
                        }
                    }
                }
            )
        },
        containerColor = MiuixTheme.colorScheme.surface
    ) { padding ->
        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutInfo = LocalAppWindowLayout.current
            val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
            val singlePaneHorizontalExtra = if (
                layoutInfo.maxReadableWidth != androidx.compose.ui.unit.Dp.Unspecified &&
                maxWidth > layoutInfo.maxReadableWidth
            ) {
                (maxWidth - layoutInfo.maxReadableWidth) / 2
            } else {
                0.dp
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().miuixPageScroll(scrollBehavior),
                contentPadding = padding.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraTop = 12.dp,
                    extraStart = singlePaneHorizontalExtra,
                    extraEnd = singlePaneHorizontalExtra,
                    extraBottom = 24.dp,
                )
            ) {
                item {
                    MiuixLocalLyricDirectoriesContent(
                        state = state,
                        showHeader = false,
                        onOpenDirectory = onOpenDirectory
                            ?: { uri, name ->
                                context.startActivity(
                                    Intent(context, LocalLyricDirectoryActivity::class.java).apply {
                                        putExtra(LocalLyricDirectoryActivity.EXTRA_DIRECTORY_URI, uri.toString())
                                        putExtra(LocalLyricDirectoryActivity.EXTRA_DIRECTORY_NAME, name)
                                    }
                                )
                            }
                    )
                }
                item {
                    MiuixLookingForOtherSettings(
                        links = listOf(
                            OtherSettingLink(
                                titleRes = R.string.settings_link_parser_rules,
                                action = SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES),
                                onClick = {
                                    context.startActivity(Intent(context, ParserRuleActivity::class.java))
                                }
                            ),
                            OtherSettingLink(
                                titleRes = R.string.title_cache_management,
                                action = SettingsSearchAction.Navigate(SettingsNavigationTarget.CACHE_MANAGEMENT),
                                onClick = {
                                    context.startActivity(Intent(context, CacheManagementActivity::class.java))
                                }
                            )
                        ),
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        }
    }

    MiuixLocalLyricDirectoriesDialog(state)
}
