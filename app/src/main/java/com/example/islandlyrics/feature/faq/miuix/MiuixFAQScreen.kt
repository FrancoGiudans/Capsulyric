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

import com.example.islandlyrics.feature.faq.material.FormattedText
import com.example.islandlyrics.R
import androidx.compose.ui.platform.LocalConfiguration
import com.example.islandlyrics.feature.faq.faqCategories
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CollapseList
import top.yukonga.miuix.kmp.icon.symbol.ExpandList
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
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

    val faqData = remember(context, LocalConfiguration.current) { faqCategories(context) }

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
            Icon(
                painter = rememberSymbolPainter(
                    if (expanded) MiuixIcons.Symbol.CollapseList else MiuixIcons.Symbol.ExpandList
                ),
                contentDescription = null,
                modifier = Modifier.padding(start = 8.dp).size(20.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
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


