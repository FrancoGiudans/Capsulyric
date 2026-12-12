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

package com.example.islandlyrics.feature.faq.miuix

import android.text.method.LinkMovementMethod
import com.example.islandlyrics.feature.faq.material.FormattedText
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.faq.material.FAQScreen
import android.widget.TextView
import androidx.core.text.HtmlCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

@Composable
fun MiuixFAQScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())

    // FAQ data - reuse the same resource keys as FAQScreen.kt
    data class QAItem(val question: CharSequence, val answer: CharSequence)
    data class FAQCategory(val title: String, val items: List<QAItem>)

    val faqData = remember {
        listOf(
            FAQCategory(
                context.getString(R.string.faq_cat_guide),
                listOfNotNull(
                    QAItem(context.resources.getText(R.string.faq_q_add_rule), context.resources.getText(R.string.faq_a_add_rule)),
                    QAItem(context.resources.getText(R.string.faq_q_config_online_lyrics), context.resources.getText(R.string.faq_a_config_online_lyrics)),
                    QAItem(context.resources.getText(R.string.settings_prerelease_desc), context.resources.getText(R.string.dialog_prerelease_desc_message)),
                    if (com.example.islandlyrics.core.platform.RomUtils.isHyperOsVersionAtLeast(3, 0, 0) || android.os.Build.VERSION.SDK_INT >= 36) {
                        QAItem(context.resources.getText(R.string.faq_q_island_modes), context.resources.getText(R.string.faq_a_island_modes))
                    } else null,
                    QAItem(context.resources.getText(R.string.faq_q_hide_launcher_entry), context.resources.getText(R.string.faq_a_hide_launcher_entry))
                )
            ),
            FAQCategory(
                context.getString(R.string.faq_cat_online),
                listOf(
                    QAItem(context.resources.getText(R.string.faq_q_online_match_wrong), context.resources.getText(R.string.faq_a_online_match_wrong)),
                    QAItem(context.resources.getText(R.string.faq_q_online_match_no_change), context.resources.getText(R.string.faq_a_online_match_no_change)),
                    QAItem(context.resources.getText(R.string.faq_q_clear_online_cache), context.resources.getText(R.string.faq_a_clear_online_cache)),
                    QAItem(context.resources.getText(R.string.faq_q_access_diagnostics), context.resources.getText(R.string.faq_a_access_diagnostics)),
                    QAItem(context.resources.getText(R.string.faq_q_offline_mode_online_lyrics), context.resources.getText(R.string.faq_a_offline_mode_online_lyrics))
                )
            ),
            FAQCategory(
                context.getString(R.string.faq_cat_func),
                listOf(
                    QAItem(context.resources.getText(R.string.faq_q_no_lyrics), context.resources.getText(R.string.faq_a_no_lyrics)),
                    QAItem(context.resources.getText(R.string.faq_q_service_error), context.resources.getText(R.string.faq_a_service_error)),
                    QAItem(context.resources.getText(R.string.faq_q_how_to_diagnostics), context.resources.getText(R.string.faq_a_how_to_diagnostics)),
                    QAItem(context.resources.getText(R.string.faq_q_island_camera_overlap), context.resources.getText(R.string.faq_a_island_camera_overlap)),
                    QAItem(context.resources.getText(R.string.faq_q_no_pinyin_translation), context.resources.getText(R.string.faq_a_no_pinyin_translation)),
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
                    QAItem(context.resources.getText(R.string.faq_q_unresolved), context.resources.getText(R.string.faq_a_unresolved)),
                    QAItem(context.resources.getText(R.string.faq_q_get_log), context.resources.getText(R.string.faq_a_get_log))
                )
            )
        )
    }

    MiuixBlurScaffold(
        topBar = {
            MiuixBlurTopAppBar(
                title = stringResource(R.string.faq_title),
                largeTitle = stringResource(R.string.faq_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (showBackButton) {
                        MiuixTopBarIconButton(onClick = onBack, legacyModifier = Modifier.padding(start = 12.dp)) {
                            MiuixBackIcon(contentDescription = stringResource(R.string.action_back))
                        }
                    }
                }
            )
        },
        popupHost = { MiuixPopupHost() }
    ) { padding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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
                modifier = Modifier
                    .fillMaxSize()
                    .miuixPageScroll(scrollBehavior),
                contentPadding = padding.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraStart = singlePaneHorizontalExtra,
                    extraEnd = singlePaneHorizontalExtra,
                    extraBottom = 24.dp,
                )
            ) {
                faqData.forEach { category ->
                    item {
                        SmallTitle(text = category.title)
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                            category.items.forEach { qa ->
                                MiuixFAQItem(question = qa.question, answer = qa.answer)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixFAQItem(question: CharSequence, answer: CharSequence) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = question.toString(),
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = MiuixTheme.colorScheme.onSurface
            )
            val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
            Text(
                text = "▼",
                fontSize = 12.sp,
                modifier = Modifier.rotate(rotation),
                color = MiuixTheme.colorScheme.onSurfaceVariantActions
            )
        }

        AnimatedVisibility(visible = expanded) {
            FormattedText(
                text = answer,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 14f,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}


