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

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.core.content.edit
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.ui.navigation.BaseActivity
import com.example.islandlyrics.feature.main.MainActivity
import com.example.islandlyrics.feature.oobe.miuix.MiuixOobeScreen
import com.example.islandlyrics.ui.miuix.theme.MiuixAppTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme

import android.content.Intent

class OobeActivity : BaseActivity() {
    companion object {
        const val EXTRA_FROM_DIAGNOSTICS = "extra_from_diagnostics"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val fromDiagnostics = intent.getBooleanExtra(EXTRA_FROM_DIAGNOSTICS, false)

        setContent {
            val prefs = AppPreferences.of(this)
            val onFinish: () -> Unit = {
                // Mark OOBE as completed
                prefs.edit { putBoolean(AppPreferences.Keys.IS_SETUP_COMPLETE, true) }

                // Navigate to Main unless launched from Diagnostics
                if (!fromDiagnostics) {
                    val intent = Intent(this, MainActivity::class.java)
                    startActivity(intent)
                }
                finish()
            }
            val onImportAndFinish: (String) -> Unit = { snackbarMessage ->
                prefs.edit { putBoolean(AppPreferences.Keys.IS_SETUP_COMPLETE, true) }

                val intent = Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_STARTUP_SNACKBAR_MESSAGE, snackbarMessage)
                    if (fromDiagnostics) {
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                }
                startActivity(intent)
                finish()
            }

            if (!prefs.contains(AppPreferences.Keys.UI_USE_MIUIX)) {
                prefs.edit { putBoolean(AppPreferences.Keys.UI_USE_MIUIX, true) }
            }

            MiuixAppTheme(darkModeOverride = true) {
                val colors = MiuixTheme.colorScheme
                MiuixTheme(colors = colors.copy(background = colors.surface, surface = colors.surfaceContainer)) {
                    MiuixOobeScreen(
                        onFinish = onFinish,
                        onImportAndFinish = onImportAndFinish
                    )
                }
            }
        }
    }
}

