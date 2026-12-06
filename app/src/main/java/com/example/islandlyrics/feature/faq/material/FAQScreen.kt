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

package com.example.islandlyrics.feature.faq.material

import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.material.blur.MaterialBlurScaffold
import com.example.islandlyrics.ui.theme.material.MaterialBlurTopAppBar
import android.text.method.LinkMovementMethod
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.settings.material.SettingsSectionHeader
import android.widget.TextView
import androidx.core.text.HtmlCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FAQScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    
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

    MaterialBlurScaffold(
        topBar = {
            MaterialBlurTopAppBar(
                title = { Text(stringResource(R.string.faq_title)) },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
            )
        },
        containerColor = materialPageContainerColor()
    ) { paddingValues ->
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = paddingValues.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraStart = singlePaneHorizontalExtra,
                    extraEnd = singlePaneHorizontalExtra,
                )
            ) {
                faqData.forEach { category ->
                    item {
                        SettingsSectionHeader(text = category.title)
                    }
                    items(category.items) { item ->
                        FAQItem(question = item.question, answer = item.answer)
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp))
                    }
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
                
                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
fun FAQItem(question: CharSequence, answer: CharSequence) {
    var expanded by remember { mutableStateOf(false) }
    val rotationState by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "rotation")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = question.toString(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Expand",
                modifier = Modifier.rotate(rotationState),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        
        AnimatedVisibility(visible = expanded) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                FormattedText(
                    text = answer,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14f
                )
            }
        }
    }
}

@Composable
fun FormattedText(
    text: CharSequence,
    color: androidx.compose.ui.graphics.Color,
    fontSize: Float,
    modifier: Modifier = Modifier
) {
    val linkColor = MaterialTheme.colorScheme.primary.toArgb()
    val textColor = color.toArgb()

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextView(ctx).apply {
                setTextColor(textColor)
                this.textSize = fontSize
                movementMethod = LinkMovementMethod.getInstance()
                setLinkTextColor(linkColor)
            }
        },
        update = { textView ->
            textView.text = text
            textView.setTextColor(textColor)
            textView.textSize = fontSize
            textView.setLinkTextColor(linkColor)
        }
    )
}
