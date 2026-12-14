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
import android.text.method.LinkMovementMethod
import android.widget.TextView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import com.example.islandlyrics.R
import com.example.islandlyrics.core.theme.generatePalette
import com.example.islandlyrics.feature.oobe.OobeStep
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.WindowSizeTier
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.overlay.config.OneUiCapsuleColorMode
import com.example.islandlyrics.ui.overlay.config.OverlayRenderDefaults
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandColorSource
import com.example.islandlyrics.ui.overlay.superisland.config.SuperIslandLyricLayout
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

@Composable
internal fun MiuixOobeStepScaffold(
    step: OobeStep,
    title: String,
    subtitle: String = "",
    showBack: Boolean = true,
    onBack: () -> Unit,
    actionText: String,
    onAction: () -> Unit,
    actionEnabled: Boolean = true,
    actionHint: String? = null,
    secondaryActionText: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    topBarSkipText: String? = null,
    onTopBarSkip: (() -> Unit)? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val layoutInfo = LocalAppWindowLayout.current
    val layoutDirection = LocalLayoutDirection.current
    val isCompactLandscape = layoutInfo.tier == WindowSizeTier.CompactLandscape

    MiuixBlurScaffold(
        captureBackdropForTopBar = true,
        topBar = {
            MiuixBlurTopAppBar(
                title = title,
                largeTitle = title,
                scrollBehavior = scrollBehavior,
                color = MiuixTheme.colorScheme.background,
                preferProgressiveBlur = true,
                navigationIcon = {
                    if (showBack) {
                        MiuixTopBarIconButton(
                            onClick = onBack,
                            legacyModifier = Modifier.padding(start = 12.dp)
                        ) {
                            MiuixBackIcon(contentDescription = stringResource(R.string.online_lyric_debug_back))
                        }
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (topBarSkipText != null && onTopBarSkip != null) {
                            Text(
                                text = topBarSkipText,
                                style = MiuixTheme.textStyles.body2,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onTopBarSkip)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%02d / %02d",
                                    step.stepNumber,
                                    OobeStep.TOTAL_STEPS
                                ),
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                    }
                }
            )
        },
        containerColor = MiuixTheme.colorScheme.background,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = if (isCompactLandscape) 8.dp else 12.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!actionEnabled && !actionHint.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.background.copy(alpha = 0.92f))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = actionHint,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    if (secondaryActionText != null && onSecondaryAction != null) {
                        if (isCompactLandscape) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TextButton(
                                    text = secondaryActionText,
                                    onClick = onSecondaryAction,
                                    modifier = Modifier.weight(0.85f),
                                    minHeight = 48.dp,
                                    cornerRadius = 24.dp,
                                    colors = ButtonDefaults.textButtonColors(
                                        textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                                    )
                                )
                                Button(
                                    onClick = onAction,
                                    enabled = actionEnabled,
                                    modifier = Modifier.weight(1.15f),
                                    minHeight = 48.dp,
                                    cornerRadius = 24.dp,
                                    colors = ButtonDefaults.buttonColorsPrimary()
                                ) {
                                    Text(
                                        text = actionText,
                                        style = MiuixTheme.textStyles.button,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (actionEnabled) {
                                            MiuixTheme.colorScheme.onPrimary
                                        } else {
                                            MiuixTheme.colorScheme.disabledOnPrimaryButton
                                        }
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = onAction,
                                enabled = actionEnabled,
                                modifier = Modifier.fillMaxWidth(),
                                minHeight = 54.dp,
                                cornerRadius = 27.dp,
                                colors = ButtonDefaults.buttonColorsPrimary()
                            ) {
                                Text(
                                    text = actionText,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (actionEnabled) {
                                        MiuixTheme.colorScheme.onPrimary
                                    } else {
                                        MiuixTheme.colorScheme.disabledOnPrimaryButton
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                text = secondaryActionText,
                                onClick = onSecondaryAction,
                                modifier = Modifier.fillMaxWidth(),
                                minHeight = 44.dp,
                                cornerRadius = 22.dp,
                                colors = ButtonDefaults.textButtonColors(
                                    color = Color.Transparent,
                                    textColor = MiuixTheme.colorScheme.onSurfaceVariantActions
                                )
                            )
                        }
                    } else {
                        Button(
                            onClick = onAction,
                            enabled = actionEnabled,
                            modifier = Modifier.fillMaxWidth(),
                            minHeight = if (isCompactLandscape) 48.dp else 56.dp,
                            cornerRadius = if (isCompactLandscape) 24.dp else 28.dp,
                            colors = ButtonDefaults.buttonColorsPrimary()
                        ) {
                            Text(
                                text = actionText,
                                fontSize = if (isCompactLandscape) 16.sp else 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (actionEnabled) {
                                    MiuixTheme.colorScheme.onPrimary
                                } else {
                                    MiuixTheme.colorScheme.disabledOnPrimaryButton
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .miuixPageScroll(scrollBehavior),
                contentPadding = padding.adaptiveContentPadding(
                    layoutDirection = layoutDirection,
                    extraTop = 8.dp,
                    extraBottom = 16.dp
                )
            ) {
                item {
                    OobeReadableColumn(maxWidth = 680.dp) {
                        OobeSegmentedProgressBar(
                            currentStep = step.stepNumber,
                            totalSteps = OobeStep.TOTAL_STEPS,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        } else {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        content()
                    }
                }
            }

            overlay()
        }
    }
}

@Composable
internal fun OobeReadableColumn(
    maxWidth: Dp = 680.dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            content = content
        )
    }
}

@Composable
internal fun OobeSegmentedProgressBar(
    currentStep: Int,
    totalSteps: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (stepIndex in 1..totalSteps) {
            val isCompletedOrCurrent = stepIndex <= currentStep
            val isCurrent = stepIndex == currentStep
            val targetColor = when {
                isCurrent -> MiuixTheme.colorScheme.primary
                isCompletedOrCurrent -> MiuixTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.55f)
            }
            val barColor by animateColorAsState(
                targetValue = targetColor,
                animationSpec = tween(durationMillis = 260),
                label = "oobeStepSegment$stepIndex"
            )
            Box(
                modifier = Modifier
                    .weight(if (isCurrent) 1.5f else 1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
internal fun OobeSectionCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    insideMargin: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardModifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp)
    if (onClick != null) {
        Card(
            modifier = cardModifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surface,
                contentColor = MiuixTheme.colorScheme.onSurface
            ),
            onClick = onClick,
            showIndication = true,
            content = content
        )
    } else {
        Card(
            modifier = cardModifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surface,
                contentColor = MiuixTheme.colorScheme.onSurface
            ),
            content = content
        )
    }
}

@Composable
internal fun OobeListCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        cornerRadius = cornerRadius,
        insideMargin = PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface,
            contentColor = MiuixTheme.colorScheme.onSurface
        ),
        content = content
    )
}

internal enum class OobeBadgeTone {
    POSITIVE,
    WARNING,
    PRIMARY,
    NEUTRAL
}

@Composable
internal fun OobeStatusBadge(
    text: String,
    tone: OobeBadgeTone,
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val (bgColor, fgColor) = when (tone) {
        OobeBadgeTone.POSITIVE -> if (isDark) {
            Color(0xFF1B3B28) to Color(0xFF7BE09B)
        } else {
            Color(0xFFE5F6EB) to Color(0xFF1B7A3E)
        }
        OobeBadgeTone.WARNING -> MiuixTheme.colorScheme.errorContainer to MiuixTheme.colorScheme.onErrorContainer
        OobeBadgeTone.PRIMARY -> MiuixTheme.colorScheme.tertiaryContainer to MiuixTheme.colorScheme.onTertiaryContainer
        OobeBadgeTone.NEUTRAL -> MiuixTheme.colorScheme.secondaryContainer to MiuixTheme.colorScheme.onSecondaryContainer
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.SemiBold,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun OobePreferenceIconBox(
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MiuixTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun OobePreferenceIconBox(
    painter: Painter,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MiuixTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painter,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun OobeHtmlFormattedText(
    text: CharSequence,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    fontSizeSp: Float = 14f,
) {
    val linkColor = MiuixTheme.colorScheme.primary.toArgb()
    val textColor = color.toArgb()
    val formatted = remember(text) {
        if (text is String) {
            HtmlCompat.fromHtml(text.replace("\n", "<br/>"), HtmlCompat.FROM_HTML_MODE_COMPACT)
        } else {
            text
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextView(ctx).apply {
                setTextColor(textColor)
                textSize = fontSizeSp
                setLineSpacing(0f, 1.25f)
                movementMethod = LinkMovementMethod.getInstance()
                setLinkTextColor(linkColor)
            }
        },
        update = { textView ->
            textView.text = formatted
            textView.setTextColor(textColor)
            textView.textSize = fontSizeSp
            textView.setLinkTextColor(linkColor)
        }
    )
}

/**
 * Pure Miuix capsule preview for OOBE Personalization and Live Demo surfaces.
 * Uses real [LyricRepository] playback if active, or falls back to curated sample track/lyrics.
 */
@Composable
internal fun OobeMiuixCapsulePreview(
    superIslandEnabled: Boolean,
    superIslandLyricMode: String,
    superIslandShowLeftCover: Boolean,
    rightProgressRingEnabled: Boolean,
    liveUpdateShowProgressBar: Boolean,
    liveUpdateProgressColorEnabled: Boolean,
    modifier: Modifier = Modifier,
    sampleTitle: String = stringResource(R.string.oobe_preview_sample_song),
    sampleArtist: String = stringResource(R.string.oobe_preview_sample_artist),
    sampleLyric: String = stringResource(R.string.oobe_preview_sample_lyric),
    liveUpdateDynamicIconEnabled: Boolean = true,
    oneuiCapsuleColorMode: String = OneUiCapsuleColorMode.BLACK,
) {
    val repo = remember { LyricRepository.getInstance() }
    val metadata by repo.liveMetadata.observeAsState()
    val lyricInfo by repo.liveLyric.observeAsState()
    val progressInfo by repo.liveProgress.observeAsState()
    val albumArt by repo.liveAlbumArt.observeAsState()

    val title = metadata?.title?.takeIf { it.isNotBlank() } ?: sampleTitle
    val artist = metadata?.artist?.takeIf { it.isNotBlank() } ?: sampleArtist
    val currentLyric = lyricInfo?.lyric?.takeIf { it.isNotBlank() } ?: sampleLyric
    val titleWithArtist = if (artist.isNotBlank()) "$title - $artist" else title

    var extractedColor by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(albumArt) {
        val bitmap = albumArt
        if (bitmap == null) {
            extractedColor = null
        } else {
            val palette = bitmap.generatePalette() ?: return@LaunchedEffect
            val color = palette.getVibrantColor(
                palette.getMutedColor(
                    palette.getDominantColor(android.graphics.Color.BLACK)
                )
            )
            extractedColor = Color(color)
        }
    }

    val duration = progressInfo?.duration ?: 0L
    val progress = if (duration > 0L) {
        ((progressInfo?.position ?: 0L).toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0.62f
    }

    val previewAlbumColor = extractedColor?.toArgb() ?: OverlayRenderDefaults.COLOR_PRIMARY
    val pillColor = if (superIslandEnabled) {
        Color.Black
    } else {
        Color(
            OneUiCapsuleColorMode.resolveColor(
                mode = oneuiCapsuleColorMode,
                albumColor = extractedColor?.toArgb() ?: Color.Black.toArgb()
            )
        )
    }
    val accentColor = Color(
        SuperIslandColorSource.resolveColor(
            source = SuperIslandColorSource.ALBUM_ART,
            albumColor = previewAlbumColor,
            customColor = MiuixTheme.colorScheme.primary.toArgb(),
            smartMinimumContrast = SuperIslandColorSource.SMART_CONTRAST_DEFAULT,
            smartWhiteRatio = SuperIslandColorSource.SMART_WHITE_RATIO_DEFAULT
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (superIslandEnabled) {
            val split = SuperIslandLyricLayout.splitFullLyric(currentLyric, superIslandShowLeftCover)
            val leftText = when (superIslandLyricMode) {
                "full" -> split.left.ifEmpty { "♪" }
                else -> SuperIslandLyricLayout.takeByWeight(
                    titleWithArtist.ifBlank { "♪" },
                    if (superIslandShowLeftCover) 13 else 16
                ).ifEmpty { "♪" }
            }
            val rightText = when (superIslandLyricMode) {
                "full" -> split.right.ifEmpty { "♪" }
                else -> SuperIslandLyricLayout.takeByWeight(currentLyric.ifBlank { "♪" }, 14).ifEmpty { "♪" }
            }

            Row(
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (superIslandShowLeftCover) {
                    CapsuleMiniArtwork(bitmap = albumArt, accent = accentColor, size = 32.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = leftText,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(if (superIslandShowLeftCover) 1.05f else 1.2f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = rightText,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                    if (rightProgressRingEnabled) {
                        Spacer(modifier = Modifier.width(6.dp))
                        CircularProgressIndicator(
                            progress = { progress },
                            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                foregroundColor = Color.White,
                                backgroundColor = Color.White.copy(alpha = 0.22f)
                            ),
                            strokeWidth = 2.dp,
                            size = 20.dp
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(pillColor)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (liveUpdateDynamicIconEnabled) {
                        CapsuleMiniArtwork(bitmap = albumArt, accent = accentColor, size = 32.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.85f)
                        )
                    } else {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Music1),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = currentLyric,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (liveUpdateShowProgressBar) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = if (liveUpdateProgressColorEnabled) {
                                accentColor
                            } else {
                                Color.White
                            },
                            backgroundColor = Color.White.copy(alpha = 0.2f)
                        ),
                        height = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CapsuleMiniArtwork(
    bitmap: Bitmap?,
    accent: Color,
    size: Dp,
) {
    val shape = RoundedCornerShape(8.dp)
    if (bitmap != null) {
        Image(
            bitmap = remember(bitmap) { bitmap.asImageBitmap() },
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(shape),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.9f),
                            accent.copy(alpha = 0.45f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_music_note),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}
