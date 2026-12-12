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

package com.example.islandlyrics.feature.faq

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.text.HtmlCompat
import com.example.islandlyrics.R
import com.example.islandlyrics.core.platform.RomUtils

internal data class QAItem(val question: CharSequence, val answer: CharSequence)
internal data class FAQCategory(val title: String, val items: List<QAItem>)

internal fun faqCategories(context: Context): List<FAQCategory> {
    fun item(@StringRes question: Int, @StringRes answer: Int) =
        QAItem(context.getText(question), context.getText(answer))

    return listOf(
        FAQCategory(
            context.getString(R.string.faq_cat_guide),
            listOfNotNull(
                item(R.string.faq_q_add_rule, R.string.faq_a_add_rule),
                item(R.string.faq_q_local, R.string.faq_a_local),
                item(R.string.faq_q_privacy, R.string.faq_a_privacy),
                item(R.string.faq_q_config_online_lyrics, R.string.faq_a_config_online_lyrics),
                item(R.string.settings_prerelease_desc, R.string.dialog_prerelease_desc_message),
                if (RomUtils.isHyperOs() || RomUtils.isLiveUpdateSupported()) {
                    item(R.string.faq_q_island_modes, R.string.faq_a_island_modes)
                } else null,
                item(R.string.faq_q_hide_launcher_entry, R.string.faq_a_hide_launcher_entry)
            )
        ),
        FAQCategory(
            context.getString(R.string.faq_cat_online),
            listOf(
                item(R.string.faq_q_online_match_wrong, R.string.faq_a_online_match_wrong),
                item(R.string.faq_q_online_match_no_change, R.string.faq_a_online_match_no_change),
                item(R.string.faq_q_clear_online_cache, R.string.faq_a_clear_online_cache),
                item(R.string.faq_q_access_diagnostics, R.string.faq_a_access_diagnostics),
                item(R.string.faq_q_offline_mode_online_lyrics, R.string.faq_a_offline_mode_online_lyrics)
            )
        ),
        FAQCategory(
            context.getString(R.string.faq_cat_func),
            listOf(
                item(R.string.faq_q_no_lyrics, R.string.faq_a_no_lyrics),
                item(R.string.faq_q_service_error, R.string.faq_a_service_error),
                item(R.string.faq_q_how_to_diagnostics, R.string.faq_a_how_to_diagnostics),
                item(R.string.faq_q_island_camera_overlap, R.string.faq_a_island_camera_overlap),
                item(R.string.faq_q_no_pinyin_translation, R.string.faq_a_no_pinyin_translation),
                QAItem(
                    context.resources.getText(R.string.faq_q_lyricon_core_service),
                    HtmlCompat.fromHtml(
                        context.getString(R.string.faq_a_lyricon_core_service),
                        HtmlCompat.FROM_HTML_MODE_COMPACT
                    )
                )
            )
        ),
        FAQCategory(
            context.getString(R.string.faq_cat_feedback),
            listOf(
                item(R.string.faq_q_unresolved, R.string.faq_a_unresolved),
                item(R.string.faq_q_get_log, R.string.faq_a_get_log)
            )
        )
    )
}
