/*
 * Copyright (c) 2026 FrancoGiudans
 *
 * This file is part of Capsulyric.
 */

package com.example.islandlyrics.feature.settings.material

import com.example.islandlyrics.ui.theme.material.MaterialExpressiveGroup

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.R

internal val LocalMaterialRelatedSettingsNavigator =
    staticCompositionLocalOf<((SettingsSearchAction.Navigate) -> Unit)?> { null }

data class MaterialOtherSettingLink(
    @StringRes val titleRes: Int,
    val action: SettingsSearchAction.Navigate? = null,
    val onClick: (() -> Unit)? = null,
)

@Composable
fun MaterialLookingForOtherSettings(
    links: List<MaterialOtherSettingLink>,
    onNavigate: ((SettingsSearchAction.Navigate) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (links.isEmpty()) return
    val navigate = onNavigate ?: LocalMaterialRelatedSettingsNavigator.current

    Column(modifier = modifier) {
        SettingsSectionHeader(text = stringResource(R.string.settings_looking_for_other))
        MaterialExpressiveGroup {
            links.forEach { link ->
                item {
                    SettingsActionItem(
                        title = stringResource(link.titleRes),
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        onClick = {
                            if (link.action != null && navigate != null) {
                                navigate(link.action)
                            } else {
                                link.onClick?.invoke()
                            }
                        }
                    )
                }
            }
        }
    }
}
