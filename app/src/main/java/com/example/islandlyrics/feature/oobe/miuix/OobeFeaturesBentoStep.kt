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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.lastfm.miuix.MiuixFootprintColors
import com.example.islandlyrics.feature.main.miuix.PlaybackLyricText
import com.example.islandlyrics.feature.oobe.OobeStep
import com.example.islandlyrics.feature.oobe.OobeSystemStatus
import com.example.islandlyrics.feature.oobe.checkOobeSystemStatus
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.LyricLine
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher.SyllableInfo
import java.text.BreakIterator
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val DEMO_LINE_INTERVAL_MS = 2500L
private const val DEMO_SWEEP_DURATION_MS = 2150

@Composable
internal fun OobeFeaturesBentoStep(
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val systemStatus = remember { checkOobeSystemStatus() }
    val demoLines = listOf(
        stringResource(R.string.oobe_bento_demo_lyric_1),
        stringResource(R.string.oobe_bento_demo_lyric_2),
        stringResource(R.string.oobe_bento_demo_lyric_3),
    )
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(DEMO_LINE_INTERVAL_MS)
            tick = (tick + 1) % demoLines.size
        }
    }

    MiuixOobeStepScaffold(
        step = OobeStep.FEATURES,
        title = stringResource(R.string.oobe_step_02_title),
        showBack = true,
        onBack = onBack,
        actionText = stringResource(R.string.oobe_next),
        onAction = onNext,
    ) {
        if (systemStatus != OobeSystemStatus.FullSupport) {
            SystemCompatibilityNoticeCard(systemStatus = systemStatus)
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Bento Row 1: Full-width Super Island / Live Update Capsule Hero
        BentoIslandLyricsCard(
            activeLine = if (tick == 0) stringResource(R.string.oobe_bento_demo_pill) else demoLines[tick],
            progress = (tick + 1) / demoLines.size.toFloat()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Bento Row 2: Two side-by-side equal-height preview tiles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BentoMediaControlCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            BentoFullscreenLyricsCard(
                lines = demoLines,
                activeIndex = (tick + 1) % demoLines.size,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Bento Row 3: Full-width Listening Archive Card
        BentoListeningArchiveCard()
    }
}

@Composable
private fun SystemCompatibilityNoticeCard(systemStatus: OobeSystemStatus) {
    val isUnsupported = systemStatus == OobeSystemStatus.Unsupported
    val badgeText = when (systemStatus) {
        OobeSystemStatus.CommunityVerified -> stringResource(R.string.oobe_compat_badge_community)
        OobeSystemStatus.UntestedA16 -> stringResource(R.string.oobe_compat_badge_untested)
        OobeSystemStatus.SuperIslandOnly -> stringResource(R.string.oobe_compat_badge_super_island)
        OobeSystemStatus.Unsupported -> stringResource(R.string.oobe_compat_badge_unsupported)
        OobeSystemStatus.FullSupport -> ""
    }
    val detailText = when (systemStatus) {
        OobeSystemStatus.CommunityVerified -> stringResource(R.string.oobe_compat_desc_community)
        OobeSystemStatus.UntestedA16 -> stringResource(R.string.oobe_compat_desc_untested)
        OobeSystemStatus.SuperIslandOnly -> stringResource(R.string.oobe_compat_desc_super_island)
        OobeSystemStatus.Unsupported -> stringResource(R.string.oobe_compat_desc_unsupported)
        OobeSystemStatus.FullSupport -> ""
    }

    OobeSectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OobeStatusBadge(
                text = badgeText,
                tone = if (isUnsupported) OobeBadgeTone.WARNING else OobeBadgeTone.PRIMARY
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = detailText,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun BentoIslandLyricsCard(
    activeLine: String,
    progress: Float,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val stageBg = if (isDark) Color(0xFF192233) else Color(0xFFEDF2FC)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "bentoIslandProgress"
    )

    OobeSectionCard(insideMargin = PaddingValues(16.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(stageBg)
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "09:41",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.5f))
                        )
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.35f))
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0E1014))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF4B7EFF), Color(0xFF39C5BB)))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_music_note),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.oobe_bento_demo_track),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(2f),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        AnimatedContent(
                            targetState = activeLine,
                            transitionSpec = {
                                (slideInVertically(tween(320)) { it / 2 } + fadeIn(tween(320)))
                                    .togetherWith(slideOutVertically(tween(240)) { -it / 2 } + fadeOut(tween(240)))
                            },
                            label = "bentoIslandLyric"
                        ) { line ->
                            Text(
                                text = line,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth(),
                                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = Color(0xFF7FA8FF),
                            backgroundColor = Color.White.copy(alpha = 0.2f)
                        ),
                        strokeWidth = 2.dp,
                        size = 16.dp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.oobe_bento_island_title),
            style = MiuixTheme.textStyles.headline2,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.oobe_bento_island_desc),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun BentoMediaControlCard(
    modifier: Modifier = Modifier,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val previewBg = if (isDark) Color(0xFF1F242D) else Color(0xFFF3F5FA)

    Card(
        modifier = modifier,
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(14.dp),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface,
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(previewBg)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFFFF7A59), Color(0xFF6B5BFF)))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_music_note),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f))
                        )
                    }
                }

                // Mini transport bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_previous),
                        contentDescription = stringResource(R.string.action_previous),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier.size(16.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Pause),
                            contentDescription = stringResource(R.string.action_pause),
                            tint = MiuixTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_next),
                        contentDescription = stringResource(R.string.action_next),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.oobe_bento_media_title),
            style = MiuixTheme.textStyles.headline2,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.oobe_bento_media_desc),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun BentoFullscreenLyricsCard(
    lines: List<String>,
    activeIndex: Int,
    modifier: Modifier = Modifier,
) {
    val prevLine = lines[(activeIndex + lines.size - 1) % lines.size]
    val currLine = lines[activeIndex]
    val nextLine = lines[(activeIndex + 1) % lines.size]

    Card(
        modifier = modifier,
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(14.dp),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface,
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF1C274C),
                            Color(0xFF2B1D42),
                            Color(0xFF152033)
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 11.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = prevLine,
                    color = Color.White.copy(alpha = 0.36f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 10.sp)
                )
                AnimatedContent(
                    targetState = currLine,
                    transitionSpec = {
                        fadeIn(tween(300)).togetherWith(fadeOut(tween(240)))
                    },
                    label = "bentoFullscreenLine"
                ) { line ->
                    BentoLyricSweep(line)
                }
                Text(
                    text = nextLine,
                    color = Color.White.copy(alpha = 0.42f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 10.sp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.oobe_bento_fullscreen_title),
            style = MiuixTheme.textStyles.headline2,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.oobe_bento_fullscreen_desc),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
private fun BentoLyricSweep(text: String) {
    val lyric = remember(text) {
        val characters = BreakIterator.getCharacterInstance().apply { setText(text) }
        val ranges = generateSequence(characters.first()) {
            characters.next().takeUnless { it == BreakIterator.DONE }
        }.zipWithNext().toList()
        val duration = DEMO_SWEEP_DURATION_MS.toLong()
        val syllables = ranges.mapIndexed { index, (start, end) ->
            SyllableInfo(
                startTime = duration * index / ranges.size,
                endTime = duration * (index + 1) / ranges.size,
                text = text.substring(start, end),
            )
        }
        LyricLine(startTime = 0L, endTime = duration, text = text, syllables = syllables)
    }
    val playhead = remember(text) { Animatable(0f) }
    val position = remember(playhead) { derivedStateOf<Long?> { playhead.value.toLong() } }
    LaunchedEffect(playhead) {
        playhead.animateTo(DEMO_SWEEP_DURATION_MS.toFloat(), tween(DEMO_SWEEP_DURATION_MS, easing = LinearEasing))
    }

    PlaybackLyricText(
        line = lyric,
        current = true,
        position = position,
        color = Color.White,
        style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
        unsungAlpha = { 0.36f },
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp),
        maxLines = 1,
    )
}

@Composable
private fun BentoListeningArchiveCard() {
    val heatColors = MiuixFootprintColors().levels
    val heatLevels = remember {
        listOf(
            listOf(0, 1, 2, 0, 2, 1, 4),
            listOf(1, 3, 0, 1, 4, 3, 1),
            listOf(0, 2, 3, 2, 4, 1, 0),
            listOf(1, 0, 2, 4, 2, 3, 0),
        )
    }

    OobeSectionCard(insideMargin = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MiuixTheme.colorScheme.background)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                heatLevels.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { level ->
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .background(heatColors[level], RoundedCornerShape(2.dp))
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.oobe_bento_archive_sample_stat),
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.oobe_bento_archive_title),
            style = MiuixTheme.textStyles.headline2,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.oobe_bento_archive_desc),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}
