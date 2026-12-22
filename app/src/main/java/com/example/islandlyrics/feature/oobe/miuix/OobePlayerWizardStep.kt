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

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.oobe.OobeLyricSourcePreset
import com.example.islandlyrics.feature.oobe.OobePlayerCandidate
import com.example.islandlyrics.feature.oobe.OobePlayerDraftConfig
import com.example.islandlyrics.feature.oobe.OobeStep
import com.example.islandlyrics.feature.oobe.loadAppIconBitmap
import com.example.islandlyrics.feature.oobe.scanAllLaunchableApps
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import com.example.islandlyrics.ui.rememberBoundTextFieldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.preference.ArrowPreference as SuperArrow
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreferenceDefaults
import top.yukonga.miuix.kmp.preference.SwitchPreference as SuperSwitch
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun OobePlayerWizardStep(
    candidates: List<OobePlayerCandidate>,
    isLoadingPlayers: Boolean,
    draft: OobePlayerDraftConfig,
    offlineModeEnabled: Boolean,
    onDraftChange: (OobePlayerDraftConfig) -> Unit,
    onAddCustomCandidate: (OobePlayerCandidate) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val iconCache = remember { mutableStateMapOf<String, Bitmap?>() }
    var showUninstalledPlayers by remember { mutableStateOf(false) }
    var showAdvancedOptions by remember { mutableStateOf(false) }
    var showAppPickerSheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showAllSearchResults by remember { mutableStateOf(false) }
    var allInstalledApps by remember { mutableStateOf<List<OobePlayerCandidate>>(emptyList()) }
    var loadingAllApps by remember { mutableStateOf(false) }

    MiuixBackHandler(enabled = showAppPickerSheet) {
        showAppPickerSheet = false
    }

    LaunchedEffect(showAppPickerSheet) {
        if (showAppPickerSheet && allInstalledApps.isEmpty() && !loadingAllApps) {
            loadingAllApps = true
            allInstalledApps = withContext(Dispatchers.IO) {
                scanAllLaunchableApps(context)
            }
            loadingAllApps = false
        }
    }

    val installedCandidates = remember(candidates) {
        candidates.filter { it.installed }
    }
    val uninstalledCandidates = remember(candidates, draft.selectedPackages) {
        candidates.filter { !it.installed && (it.knownSpec != null || it.packageName in draft.selectedPackages) }
    }

    val selectedGuideCandidates = remember(candidates, draft.selectedPackages) {
        candidates.filter {
            it.packageName in draft.selectedPackages &&
                it.knownSpec?.supportsCarGuide == true &&
                it.knownSpec.carGuideRes != null
        }
    }

    val activePreset = if (offlineModeEnabled && draft.preset == OobeLyricSourcePreset.ONLINE) {
        OobeLyricSourcePreset.CAR_BLUETOOTH
    } else {
        draft.preset
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (showUninstalledPlayers) 180f else 0f,
        animationSpec = tween(180),
        label = "uninstalledPlayersChevron"
    )
    val advancedChevronRotation by animateFloatAsState(
        targetValue = if (showAdvancedOptions) 180f else 0f,
        animationSpec = tween(180),
        label = "advancedOptionsChevron"
    )

    fun togglePackage(pkg: String, selected: Boolean) {
        val updated = if (selected) {
            draft.selectedPackages + pkg
        } else {
            draft.selectedPackages - pkg
        }
        onDraftChange(draft.copy(selectedPackages = updated))
    }

    MiuixOobeStepScaffold(
        step = OobeStep.PLAYERS,
        title = stringResource(R.string.oobe_step_04_title),
        subtitle = stringResource(R.string.oobe_step_04_subtitle),
        showBack = true,
        onBack = onBack,
        actionText = stringResource(
            if (draft.selectedPackages.isNotEmpty()) {
                R.string.oobe_player_save_and_next
            } else {
                R.string.oobe_next
            }
        ),
        onAction = onNext,
        overlay = {
            MiuixBlurBottomSheet(
                show = showAppPickerSheet,
                title = stringResource(R.string.oobe_player_picker_title),
                onDismissRequest = { showAppPickerSheet = false }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TextField(
                        state = rememberBoundTextFieldState(searchQuery) { searchQuery = it },
                        label = stringResource(R.string.oobe_player_search_hint),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        leadingIcon = {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .size(18.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (loadingAllApps) {
                        BasicComponent(
                            title = stringResource(R.string.oobe_player_scanning),
                            summary = stringResource(R.string.oobe_player_scanning_desc)
                        )
                    } else {
                        val filtered = remember(allInstalledApps, searchQuery) {
                            val query = searchQuery.trim().lowercase()
                            if (query.isEmpty()) {
                                allInstalledApps
                            } else {
                                allInstalledApps.filter {
                                    it.displayName.lowercase().contains(query) ||
                                        it.packageName.lowercase().contains(query)
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            BasicComponent(
                                title = stringResource(R.string.oobe_player_no_match),
                                summary = stringResource(R.string.oobe_player_no_match_desc)
                            )
                        } else {
                            val visibleList = if (searchQuery.isBlank() && !showAllSearchResults && filtered.size > 30) {
                                filtered.take(30)
                            } else {
                                filtered
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                visibleList.forEachIndexed { index, app ->
                                    val selected = app.packageName in draft.selectedPackages
                                    CheckboxPreference(
                                        title = playerDisplayName(app),
                                        checked = selected,
                                        checkboxLocation = CheckboxLocation.End,
                                        startAction = {
                                            PlayerAppIcon(
                                                packageName = app.packageName,
                                                installed = true,
                                                iconCache = iconCache
                                            )
                                        },
                                        onCheckedChange = { checked ->
                                            if (checked) onAddCustomCandidate(app)
                                            togglePackage(app.packageName, checked)
                                        }
                                    )
                                    if (index < visibleList.lastIndex) {
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                                    }
                                }
                                if (searchQuery.isBlank() && !showAllSearchResults && filtered.size > 30) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(
                                        text = stringResource(R.string.oobe_player_show_all_apps, filtered.size),
                                        onClick = { showAllSearchResults = true },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.textButtonColors()
                                    )
                                }
                            }
                        }
                    }

                    TextButton(
                        text = stringResource(R.string.oobe_done),
                        onClick = { showAppPickerSheet = false },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColorsPrimary()
                    )
                }
            }
        }
    ) {
        SmallTitle(text = stringResource(R.string.oobe_player_section_apps))
        OobeListCard {
            when {
                isLoadingPlayers -> {
                    BasicComponent(
                        title = stringResource(R.string.oobe_player_scanning),
                        summary = stringResource(R.string.oobe_player_scanning_desc)
                    )
                }
                installedCandidates.isEmpty() -> {
                    BasicComponent(
                        title = stringResource(R.string.oobe_player_none_detected_title),
                        summary = stringResource(R.string.oobe_player_none_detected_desc)
                    )
                }
                else -> {
                    installedCandidates.forEachIndexed { index, candidate ->
                        val isSelected = candidate.packageName in draft.selectedPackages
                        CheckboxPreference(
                            title = playerDisplayName(candidate),
                            checked = isSelected,
                            checkboxLocation = CheckboxLocation.Start,
                            startAction = {
                                PlayerAppIcon(
                                    packageName = candidate.packageName,
                                    installed = true,
                                    iconCache = iconCache
                                )
                            },
                            onCheckedChange = { checked ->
                                togglePackage(candidate.packageName, checked)
                            }
                        )
                        if (index < installedCandidates.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OobeListCard {
            if (uninstalledCandidates.isNotEmpty()) {
                BasicComponent(
                    title = stringResource(
                        R.string.oobe_player_more_known_fmt,
                        uninstalledCandidates.size
                    ),
                    summary = stringResource(R.string.oobe_player_more_known_desc),
                    endActions = {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(90f + chevronRotation)
                        )
                    },
                    onClick = { showUninstalledPlayers = !showUninstalledPlayers }
                )
                AnimatedVisibility(visible = showUninstalledPlayers) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        uninstalledCandidates.forEach { candidate ->
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            CheckboxPreference(
                                title = playerDisplayName(candidate),
                                checked = candidate.packageName in draft.selectedPackages,
                                checkboxLocation = CheckboxLocation.Start,
                                startAction = {
                                    PlayerAppIcon(
                                        packageName = candidate.packageName,
                                        installed = false,
                                        iconCache = iconCache
                                    )
                                },
                                onCheckedChange = { checked ->
                                    togglePackage(candidate.packageName, checked)
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            }

            SuperArrow(
                title = stringResource(R.string.oobe_player_add_other),
                summary = stringResource(R.string.oobe_player_add_other_desc),
                startAction = {
                    OobePreferenceIconBox(painter = rememberSymbolPainter(MiuixIcons.Symbol.Add))
                },
                onClick = { showAppPickerSheet = true }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        SmallTitle(text = stringResource(R.string.oobe_player_section_source))
        OobeListCard {
            val sourceColors = RadioButtonPreferenceDefaults.radioButtonPreferenceColors(
                selectedSummaryColor = BasicComponentDefaults.summaryColor()
            )
            RadioButtonPreference(
                title = stringResource(R.string.oobe_source_online_title),
                summary = stringResource(
                    if (offlineModeEnabled) {
                        R.string.oobe_source_online_offline_desc
                    } else {
                        R.string.oobe_source_online_desc
                    }
                ),
                selected = activePreset == OobeLyricSourcePreset.ONLINE,
                colors = sourceColors,
                enabled = !offlineModeEnabled,
                radioButtonLocation = RadioButtonLocation.Start,
                endActions = {
                    OobeStatusBadge(
                        text = stringResource(
                            if (offlineModeEnabled) {
                                R.string.oobe_source_offline_badge
                            } else {
                                R.string.oobe_perm_recommended
                            }
                        ),
                        tone = if (offlineModeEnabled) OobeBadgeTone.WARNING else OobeBadgeTone.PRIMARY
                    )
                },
                onClick = {
                    onDraftChange(
                        draft.copy(
                            preset = OobeLyricSourcePreset.ONLINE,
                            perPackagePreset = emptyMap()
                        )
                    )
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            RadioButtonPreference(
                title = stringResource(R.string.oobe_source_car_title),
                summary = stringResource(R.string.oobe_source_car_desc),
                selected = activePreset == OobeLyricSourcePreset.CAR_BLUETOOTH,
                colors = sourceColors,
                radioButtonLocation = RadioButtonLocation.Start,
                onClick = {
                    onDraftChange(
                        draft.copy(
                            preset = OobeLyricSourcePreset.CAR_BLUETOOTH,
                            perPackagePreset = emptyMap()
                        )
                    )
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            RadioButtonPreference(
                title = stringResource(R.string.oobe_source_plugin_title),
                summary = stringResource(R.string.oobe_source_plugin_desc),
                selected = activePreset == OobeLyricSourcePreset.PLUGIN_API,
                colors = sourceColors,
                radioButtonLocation = RadioButtonLocation.Start,
                onClick = {
                    onDraftChange(
                        draft.copy(
                            preset = OobeLyricSourcePreset.PLUGIN_API,
                            perPackagePreset = emptyMap()
                        )
                    )
                }
            )
        }

        if (activePreset == OobeLyricSourcePreset.ONLINE && !offlineModeEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            OobeListCard {
                SuperSwitch(
                    checked = draft.receiveOnlineTranslation,
                    onCheckedChange = {
                        onDraftChange(draft.copy(receiveOnlineTranslation = it))
                    },
                    title = stringResource(R.string.oobe_source_online_translation),
                    summary = stringResource(R.string.oobe_source_online_translation_desc)
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                SuperSwitch(
                    checked = draft.receiveOnlineRomanization,
                    onCheckedChange = {
                        onDraftChange(draft.copy(receiveOnlineRomanization = it))
                    },
                    title = stringResource(R.string.oobe_source_online_romanization),
                    summary = stringResource(R.string.oobe_source_online_romanization_desc)
                )
            }
        }

        if (activePreset == OobeLyricSourcePreset.CAR_BLUETOOTH) {
            Spacer(modifier = Modifier.height(12.dp))
            OobeSectionCard {
                Text(
                    text = stringResource(R.string.oobe_car_guide_card_title),
                    style = MiuixTheme.textStyles.headline2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (selectedGuideCandidates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.oobe_car_guide_generic_desc),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                } else {
                    selectedGuideCandidates.forEachIndexed { idx, candidate ->
                        val guideRes = candidate.knownSpec?.carGuideRes ?: return@forEachIndexed
                        if (idx > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        Text(
                            text = playerDisplayName(candidate),
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OobeHtmlFormattedText(
                            text = stringResource(guideRes),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OobeListCard {
            BasicComponent(
                title = stringResource(R.string.oobe_player_advanced_title),
                summary = stringResource(R.string.oobe_player_advanced_desc),
                endActions = {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(90f + advancedChevronRotation)
                    )
                },
                onClick = { showAdvancedOptions = !showAdvancedOptions }
            )
            AnimatedVisibility(visible = showAdvancedOptions) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    SuperSwitch(
                        checked = draft.useLocalLyrics,
                        onCheckedChange = {
                            onDraftChange(draft.copy(useLocalLyrics = it))
                        },
                        title = stringResource(R.string.oobe_source_local_lyrics),
                        summary = stringResource(R.string.oobe_source_local_lyrics_desc)
                    )
                    if (draft.selectedPackages.size > 1) {
                        val selectedList = candidates.filter { it.packageName in draft.selectedPackages }
                        selectedList.forEach { candidate ->
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                            val effective = draft.perPackagePreset[candidate.packageName] ?: activePreset
                            BasicComponent(
                                title = playerDisplayName(candidate),
                                summary = stringResource(R.string.oobe_player_per_app_tap_cycle),
                                endActions = {
                                    OobeStatusBadge(
                                        text = presetShortLabel(effective),
                                        tone = OobeBadgeTone.NEUTRAL
                                    )
                                },
                                onClick = {
                                    val nextPreset = cyclePreset(effective, offlineModeEnabled)
                                    onDraftChange(
                                        draft.copy(
                                            perPackagePreset = draft.perPackagePreset + (candidate.packageName to nextPreset)
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun presetShortLabel(preset: OobeLyricSourcePreset): String = when (preset) {
    OobeLyricSourcePreset.ONLINE -> stringResource(R.string.oobe_source_badge_online)
    OobeLyricSourcePreset.CAR_BLUETOOTH -> stringResource(R.string.oobe_source_badge_car)
    OobeLyricSourcePreset.PLUGIN_API -> stringResource(R.string.oobe_source_badge_plugin)
}

private fun cyclePreset(
    current: OobeLyricSourcePreset,
    offlineModeEnabled: Boolean,
): OobeLyricSourcePreset = when (current) {
    OobeLyricSourcePreset.ONLINE -> OobeLyricSourcePreset.CAR_BLUETOOTH
    OobeLyricSourcePreset.CAR_BLUETOOTH -> OobeLyricSourcePreset.PLUGIN_API
    OobeLyricSourcePreset.PLUGIN_API -> {
        if (offlineModeEnabled) OobeLyricSourcePreset.CAR_BLUETOOTH else OobeLyricSourcePreset.ONLINE
    }
}

@Composable
internal fun playerDisplayName(candidate: OobePlayerCandidate): String =
    candidate.displayName.takeIf { it.isNotBlank() && it != candidate.packageName }
        ?: stringResource(R.string.oobe_player_unnamed_app)

@Composable
private fun PlayerAppIcon(
    packageName: String,
    installed: Boolean,
    iconCache: MutableMap<String, Bitmap?>,
) {
    val context = LocalContext.current
    val cachedIcon = iconCache[packageName]
    LaunchedEffect(packageName, installed) {
        if (installed && !iconCache.containsKey(packageName)) {
            iconCache[packageName] = withContext(Dispatchers.IO) {
                loadAppIconBitmap(context, packageName)
            }
        }
    }

    if (cachedIcon != null) {
        Image(
            bitmap = remember(cachedIcon) { cachedIcon.asImageBitmap() },
            contentDescription = null,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        OobePreferenceIconBox(painter = rememberSymbolPainter(MiuixIcons.Symbol.Music1))
    }
}
