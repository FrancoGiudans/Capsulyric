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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.islandlyrics.R
import com.example.islandlyrics.feature.oobe.OobePlayerCandidate
import com.example.islandlyrics.feature.oobe.OobeStep
import com.example.islandlyrics.feature.oobe.launchMusicPlayer
import com.example.islandlyrics.feature.oobe.readyDemoLyricPlaceholder
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.runtime.service.MediaMonitorService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.preference.ArrowPreference as SuperArrow
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OobeReadyStep(
    listenerGranted: Boolean,
    postGranted: Boolean,
    candidates: List<OobePlayerCandidate>,
    onGoToPermissions: () -> Unit,
    onGoToPlayers: () -> Unit,
    onBack: () -> Unit,
    onEnterHome: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val repo = remember { LyricRepository.getInstance() }

    val serviceConnectionState by MediaMonitorService.connectionStateFlow.collectAsState()
    val primarySession by MediaMonitorService.primarySessionPlayback.collectAsState()
    var isRebinding by remember { mutableStateOf(false) }
    var enabledRulePackages by remember {
        mutableStateOf(ParserRuleHelper.getEnabledPackages(context))
    }
    var refreshTick by remember { mutableIntStateOf(0) }

    val metadata by repo.liveMetadata.observeAsState()
    val lyricInfo by repo.liveLyric.observeAsState()
    val albumArt by repo.liveAlbumArt.observeAsState()
    val resolveState by repo.liveLyricResolveState.observeAsState(LyricRepository.LyricResolveState.PENDING)

    LaunchedEffect(Unit, refreshTick) {
        enabledRulePackages = ParserRuleHelper.getEnabledPackages(context)
        MediaMonitorService.triggerRecheck()
    }

    LaunchedEffect(serviceConnectionState) {
        if (serviceConnectionState == MediaMonitorService.ConnectionState.CONNECTED) {
            isRebinding = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionsReady = listenerGranted && postGranted
    val serviceConnected = serviceConnectionState == MediaMonitorService.ConnectionState.CONNECTED
    val serviceConnecting = isRebinding || serviceConnectionState == MediaMonitorService.ConnectionState.CONNECTING

    val quickLaunchPlayers = remember(candidates, enabledRulePackages) {
        candidates
            .filter { it.installed && it.packageName in enabledRulePackages }
            .take(3)
    }

    fun attemptRebind() {
        if (isRebinding) return
        isRebinding = true
        MediaMonitorService.requestRebind(context)
        coroutineScope.launch {
            delay(800L)
            if (!MediaMonitorService.isConnected) {
                MediaMonitorService.forceRebind(context)
            }
            delay(1200L)
            isRebinding = false
        }
    }

    MiuixOobeStepScaffold(
        step = OobeStep.READY,
        title = stringResource(R.string.oobe_step_06_title),
        subtitle = stringResource(R.string.oobe_step_06_subtitle),
        showBack = true,
        onBack = onBack,
        actionText = stringResource(R.string.oobe_enter_home),
        onAction = onEnterHome,
    ) {
        SmallTitle(text = stringResource(R.string.oobe_ready_section_checks))
        OobeListCard {
            SuperArrow(
                title = stringResource(R.string.oobe_ready_check_permissions),
                summary = stringResource(
                    if (permissionsReady) {
                        R.string.oobe_ready_check_permissions_ok
                    } else {
                        R.string.oobe_ready_check_permissions_missing
                    }
                ),
                endActions = {
                    OobeStatusBadge(
                        text = stringResource(
                            if (permissionsReady) R.string.oobe_ready_badge_ok else R.string.oobe_ready_badge_fix
                        ),
                        tone = if (permissionsReady) OobeBadgeTone.POSITIVE else OobeBadgeTone.WARNING
                    )
                },
                onClick = onGoToPermissions
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            BasicComponent(
                title = stringResource(R.string.oobe_ready_check_service),
                summary = when {
                    !listenerGranted -> stringResource(R.string.oobe_ready_service_need_perm)
                    serviceConnected -> stringResource(R.string.oobe_ready_service_connected_desc)
                    serviceConnecting -> stringResource(R.string.oobe_ready_service_connecting_desc)
                    else -> stringResource(R.string.oobe_ready_service_disconnected_desc)
                },
                endActions = {
                    OobeStatusBadge(
                        text = when {
                            !listenerGranted -> stringResource(R.string.oobe_perm_pending)
                            serviceConnected -> stringResource(R.string.diag_status_connected)
                            serviceConnecting -> stringResource(R.string.oobe_ready_badge_connecting)
                            else -> stringResource(R.string.oobe_ready_badge_reconnect)
                        },
                        tone = when {
                            !listenerGranted -> OobeBadgeTone.WARNING
                            serviceConnected -> OobeBadgeTone.POSITIVE
                            serviceConnecting -> OobeBadgeTone.NEUTRAL
                            else -> OobeBadgeTone.WARNING
                        }
                    )
                },
                onClick = {
                    if (!listenerGranted) {
                        onGoToPermissions()
                    } else if (!serviceConnected) {
                        attemptRebind()
                    } else {
                        MediaMonitorService.triggerRecheck()
                    }
                }
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
            SuperArrow(
                title = stringResource(R.string.oobe_ready_check_players),
                summary = stringResource(R.string.oobe_ready_check_players_fmt, enabledRulePackages.size),
                endActions = {
                    OobeStatusBadge(
                        text = stringResource(R.string.oobe_ready_badge_configured),
                        tone = if (enabledRulePackages.isNotEmpty()) OobeBadgeTone.PRIMARY else OobeBadgeTone.NEUTRAL
                    )
                },
                onClick = onGoToPlayers
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        SmallTitle(text = stringResource(R.string.oobe_ready_section_live_try))
        OobeSectionCard(insideMargin = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
            val session = primarySession
            val activeMetadata = metadata?.takeIf {
                listenerGranted && serviceConnected && session != null && it.mediaSessionToken == session.token
            }
            val isPlaying = session?.isPlaying == true
            if (activeMetadata != null) {
                val lyricPlaceholder = readyDemoLyricPlaceholder(isPlaying, lyricInfo?.lyric, resolveState)
                val liveLyric = lyricInfo.takeIf { lyricPlaceholder == null }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OobeStatusBadge(
                        text = stringResource(
                            if (isPlaying) R.string.oobe_ready_live_playing_badge else R.string.oobe_ready_live_paused_badge
                        ),
                        tone = if (isPlaying) OobeBadgeTone.POSITIVE else OobeBadgeTone.NEUTRAL
                    )
                    val apiPath = liveLyric?.apiPath?.takeIf { it.isNotBlank() && it != "Unknown" }
                    if (apiPath != null) {
                        OobeStatusBadge(text = apiPath, tone = OobeBadgeTone.PRIMARY)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val artBitmap = albumArt
                    if (artBitmap != null) {
                        Image(
                            bitmap = remember(artBitmap) { artBitmap.asImageBitmap() },
                            contentDescription = null,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MiuixTheme.colorScheme.primary,
                                            MiuixTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_music_note),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeMetadata.title.ifBlank { stringResource(R.string.media_control_unknown_title) },
                            style = MiuixTheme.textStyles.headline2,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (activeMetadata.artist.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = activeMetadata.artist,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val displayLyric = if (lyricPlaceholder != null) {
                    stringResource(lyricPlaceholder)
                } else {
                    liveLyric?.lyric.orEmpty()
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    AnimatedContent(
                        targetState = displayLyric,
                        transitionSpec = {
                            fadeIn(tween(240)).togetherWith(fadeOut(tween(180)))
                        },
                        label = "oobeReadyLiveLyric"
                    ) { line ->
                        Text(
                            text = line,
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface
                        )
                    }
                }

                val translation = liveLyric?.translation
                if (!translation.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = translation,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.oobe_ready_try_title),
                    style = MiuixTheme.textStyles.headline2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.oobe_ready_try_desc),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }

            if ((activeMetadata == null || !isPlaying) && quickLaunchPlayers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickLaunchPlayers.forEach { player ->
                        val displayName = playerDisplayName(player)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MiuixTheme.colorScheme.tertiaryContainer)
                                .clickable {
                                    launchMusicPlayer(
                                        context = context,
                                        packageName = player.packageName,
                                        displayName = displayName
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Play),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.oobe_ready_open_player_fmt, displayName),
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
