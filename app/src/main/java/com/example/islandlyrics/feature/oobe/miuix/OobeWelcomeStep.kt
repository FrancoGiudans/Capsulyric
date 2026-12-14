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
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.islandlyrics.R
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.WindowSizeTier
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.effects.MiuixAuroraBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PRIVACY_POLICY_URL = "https://github.com/FrancoGiudans/Capsulyric/blob/main/docs/PRIVACY.md"

@Composable
internal fun OobeWelcomeStep(
    appIcon: Bitmap,
    privacyNoticeViewed: Boolean,
    onPrivacyNoticeOpened: () -> Unit,
    onStartFresh: () -> Unit,
    onRestoreBackup: () -> Unit,
    dialogsContent: @Composable () -> Unit = {},
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val layoutInfo = LocalAppWindowLayout.current
    val isCompactLandscape = layoutInfo.tier == WindowSizeTier.CompactLandscape
    var showPrivacyNotice by rememberSaveable { mutableStateOf(false) }
    val openPrivacyNotice = {
        showPrivacyNotice = true
        onPrivacyNoticeOpened()
    }

    MiuixBlurScaffold(
        containerColor = MiuixTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            MiuixAuroraBackground(
                modifier = Modifier.matchParentSize(),
                isDark = isDark,
                dynamicBackground = true,
                effectBackground = true,
                alpha = { 0.45f }
            ) {}

            if (isCompactLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 28.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WelcomeFloatingCapsulePill()
                        Spacer(modifier = Modifier.height(18.dp))
                        WelcomeBrandHero(appIcon = appIcon, compact = true)
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .widthIn(max = 300.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WelcomeActionButtons(
                            privacyNoticeViewed = privacyNoticeViewed,
                            onViewPrivacyNotice = openPrivacyNotice,
                            onStartFresh = onStartFresh,
                            onRestoreBackup = onRestoreBackup,
                            compact = true
                        )
                    }
                }
            } else {
                val heroMaxWidth = if (layoutInfo.tier == WindowSizeTier.CompactPortrait) 480.dp else 520.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    WelcomeFloatingCapsulePill()

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = heroMaxWidth)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        WelcomeBrandHero(appIcon = appIcon, compact = false)
                    }

                    Column(
                        modifier = Modifier
                            .widthIn(max = heroMaxWidth)
                            .fillMaxWidth()
                            .padding(bottom = 14.dp, top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WelcomeActionButtons(
                            privacyNoticeViewed = privacyNoticeViewed,
                            onViewPrivacyNotice = openPrivacyNotice,
                            onStartFresh = onStartFresh,
                            onRestoreBackup = onRestoreBackup,
                            compact = false
                        )
                    }
                }
            }

            WelcomePrivacyNoticeDialog(
                show = showPrivacyNotice,
                onDismiss = { showPrivacyNotice = false }
            )
            dialogsContent()
        }
    }
}

@Composable
private fun WelcomeFloatingCapsulePill(
    modifier: Modifier = Modifier,
) {
    val capsuleLines = listOf(
        stringResource(R.string.oobe_welcome_pill_playing),
        stringResource(R.string.oobe_welcome_demo_lyric_1),
        stringResource(R.string.oobe_welcome_demo_lyric_2),
        stringResource(R.string.oobe_welcome_demo_lyric_3),
    )
    var lineIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(2800L)
            lineIndex = (lineIndex + 1) % capsuleLines.size
        }
    }

    Row(
        modifier = modifier
            .widthIn(min = 210.dp, max = 278.dp)
            .height(44.dp)
            .clip(CircleShape)
            .background(Color(0xFF1A1A1D))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFFFB4C2), Color(0xFFF398AB))
                    )
                )
        )

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            AnimatedContent(
                targetState = capsuleLines[lineIndex],
                transitionSpec = {
                    (slideInVertically(tween(340)) { it / 2 } + fadeIn(tween(340)))
                        .togetherWith(slideOutVertically(tween(240)) { -it / 2 } + fadeOut(tween(240)))
                },
                label = "welcomeFloatingCapsuleText"
            ) { text ->
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        WelcomeWaveformBars()
    }
}

@Composable
private fun WelcomeWaveformBars() {
    val transition = rememberInfiniteTransition(label = "welcomeWave")
    val bar1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waveBar1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(640, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waveBar2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.52f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(460, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waveBar3"
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(590, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waveBar4"
    )

    val barColor = Color(0xFFFFB4C2)
    val maxBarHeight = 16.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        listOf(bar1, bar2, bar3, bar4).forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(maxBarHeight * fraction)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun WelcomeBrandHero(
    appIcon: Bitmap,
    compact: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 8.dp)
    ) {
        Image(
            bitmap = remember(appIcon) { appIcon.asImageBitmap() },
            contentDescription = null,
            modifier = Modifier
                .size(if (compact) 72.dp else 96.dp)
                .clip(RoundedCornerShape(if (compact) 18.dp else 24.dp))
        )
        Spacer(modifier = Modifier.height(if (compact) 14.dp else 24.dp))
        Text(
            text = stringResource(R.string.app_name),
            fontSize = if (compact) 30.sp else 38.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(if (compact) 8.dp else 14.dp))
        Text(
            text = stringResource(R.string.oobe_welcome_slogan),
            fontSize = if (compact) 16.sp else 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(if (compact) 6.dp else 10.dp))
        Text(
            text = stringResource(R.string.oobe_welcome_desc_multiline),
            fontSize = if (compact) 13.sp else 14.sp,
            lineHeight = if (compact) 19.sp else 21.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun WelcomeActionButtons(
    privacyNoticeViewed: Boolean,
    onViewPrivacyNotice: () -> Unit,
    onStartFresh: () -> Unit,
    onRestoreBackup: () -> Unit,
    compact: Boolean,
) {
    TextButton(
        text = stringResource(
            if (privacyNoticeViewed) R.string.oobe_privacy_notice else R.string.oobe_privacy_view_to_continue
        ),
        onClick = onViewPrivacyNotice,
        modifier = Modifier.fillMaxWidth(),
        minHeight = 48.dp,
        colors = ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            textColor = MiuixTheme.colorScheme.primary
        )
    )

    Button(
        onClick = onStartFresh,
        modifier = Modifier.fillMaxWidth(),
        enabled = privacyNoticeViewed,
        minHeight = if (compact) 48.dp else 56.dp,
        cornerRadius = if (compact) 24.dp else 28.dp,
        colors = ButtonDefaults.buttonColorsPrimary()
    ) {
        Text(
            text = stringResource(R.string.oobe_welcome_start_setup),
            fontSize = if (compact) 16.sp else 18.sp,
            fontWeight = FontWeight.SemiBold
        )
    }

    TextButton(
        text = stringResource(R.string.oobe_welcome_restore_existing),
        onClick = onRestoreBackup,
        modifier = Modifier.fillMaxWidth(),
        enabled = privacyNoticeViewed,
        minHeight = if (compact) 40.dp else 44.dp,
        cornerRadius = 22.dp,
        colors = ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            textColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    )
}

@Composable
private fun WelcomePrivacyNoticeDialog(show: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val openLinkFailed = stringResource(R.string.community_dialog_open_failed)

    MiuixBlurDialog(
        show = show,
        title = stringResource(R.string.oobe_privacy_title),
        onDismissRequest = onDismiss
    ) {
        val noticeHtml = stringResource(R.string.oobe_privacy_summary)
        val notice = remember(noticeHtml) { AnnotatedString.fromHtml(noticeHtml) }
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = notice,
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.body2
                )
                TextButton(
                    text = stringResource(R.string.oobe_privacy_full_policy),
                    onClick = {
                        try {
                            uriHandler.openUri(PRIVACY_POLICY_URL)
                        } catch (_: IllegalArgumentException) {
                            Toast.makeText(context, openLinkFailed, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 48.dp,
                    colors = ButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary
                    )
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                text = stringResource(R.string.oobe_privacy_close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 48.dp
            )
        }
    }
}
