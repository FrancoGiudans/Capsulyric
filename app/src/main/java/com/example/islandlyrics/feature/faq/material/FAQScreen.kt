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
import androidx.compose.ui.platform.LocalConfiguration
import com.example.islandlyrics.feature.faq.faqCategories
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.islandlyrics.ui.theme.material.MaterialExpressiveGroup
import com.example.islandlyrics.ui.theme.material.materialPageContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FAQScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val faqData = remember(context, LocalConfiguration.current) { faqCategories(context) }

    val topBarScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    MaterialBlurScaffold(
        modifier = Modifier.nestedScroll(topBarScrollBehavior.nestedScrollConnection),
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
                scrollBehavior = topBarScrollBehavior,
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
                    item {
                        MaterialExpressiveGroup {
                            category.items.forEach { faqItem ->
                                item {
                                    FAQItem(question = faqItem.question, answer = faqItem.answer)
                                }
                            }
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
                
                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FAQItem(question: CharSequence, answer: CharSequence) {
    var expanded by remember { mutableStateOf(false) }
    val rotationState by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "rotation"
    )
    val bodyFontSizeSp = MaterialTheme.typography.bodyMedium.fontSize.value
    val expandSpatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
    val fadeEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(horizontal = 20.dp, vertical = 16.dp)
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
        
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = expandSpatialSpec) + fadeIn(animationSpec = fadeEffectsSpec),
            exit = shrinkVertically(animationSpec = expandSpatialSpec) + fadeOut(animationSpec = fadeEffectsSpec),
        ) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                FormattedText(
                    text = answer,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = bodyFontSizeSp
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
