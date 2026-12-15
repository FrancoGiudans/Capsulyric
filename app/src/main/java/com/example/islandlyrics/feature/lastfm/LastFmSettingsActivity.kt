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

package com.example.islandlyrics.feature.lastfm

import android.os.Bundle
import androidx.activity.compose.setContent
import com.example.islandlyrics.feature.lastfm.material.LastFmSettingsScreen
import com.example.islandlyrics.feature.lastfm.miuix.MiuixLastFmSettingsScreen
import com.example.islandlyrics.ui.miuix.theme.MiuixAppTheme
import com.example.islandlyrics.ui.miuix.theme.isMiuixEnabled
import com.example.islandlyrics.ui.navigation.BaseActivity
import com.example.islandlyrics.ui.navigation.PredictiveBackActivity
import com.example.islandlyrics.ui.theme.material.AppTheme

class LastFmSettingsActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val targetItemKey = intent.getStringExtra(EXTRA_TARGET_ITEM_KEY)
        setContent {
            if (isMiuixEnabled(this)) {
                MiuixAppTheme {
                    PredictiveBackActivity {
                        MiuixLastFmSettingsScreen(onBack = { finish() }, targetItemKey = targetItemKey)
                    }
                }
            } else {
                AppTheme {
                    PredictiveBackActivity {
                        LastFmSettingsScreen(onBack = { finish() }, targetItemKey = targetItemKey)
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_TARGET_ITEM_KEY = "listening_sync_target_item"
    }
}
