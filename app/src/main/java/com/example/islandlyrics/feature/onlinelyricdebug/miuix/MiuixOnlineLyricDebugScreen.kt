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

package com.example.islandlyrics.feature.onlinelyricdebug.miuix

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.DisposableEffect
import com.example.islandlyrics.feature.onlinelyricdebug.sameCandidate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.feature.applemusic.AppleMusicSettingsActivity
import com.example.islandlyrics.feature.cache.CacheManagementActivity
import com.example.islandlyrics.feature.parserrule.ParserRuleActivity
import com.example.islandlyrics.lyrics.online.OnlineLyricFetcher
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import com.example.islandlyrics.feature.onlinelyricdebug.OnlineLyricDebugViewModel
import com.example.islandlyrics.feature.onlinelyricdebug.trackIdSongKey
import com.example.islandlyrics.ui.miuix.blur.BlurOverlayIconDropdownMenu
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurBottomSheet
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.miuix.preference.BlurOverlayDropdownPreference
import com.example.islandlyrics.ui.adaptive.AdaptiveTwoPane
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.search.MiuixLookingForOtherSettings
import com.example.islandlyrics.ui.miuix.search.OtherSettingLink
import com.example.islandlyrics.ui.rememberBoundTextFieldState
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownColors
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.rememberTopAppBarState
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MiuixOnlineLyricDebugScreen(
    onBack: () -> Unit,
    viewModel: OnlineLyricDebugViewModel = viewModel(),
    showBackButton: Boolean = true,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val offlineModeEnabled = OfflineModeManager.isEnabled(context)
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val mediaInfo by viewModel.liveMetadata.observeAsState()
    val songKey = trackIdSongKey(mediaInfo)
    val mediaId = mediaInfo?.mediaId
    val albumArt by viewModel.liveAlbumArt.observeAsState()
    val liveProgress by viewModel.liveProgress.observeAsState()
    val liveLyric by viewModel.liveLyric.observeAsState()
    val parsedLyrics by viewModel.liveParsedLyrics.observeAsState()
    val isFetching by viewModel.isFetching.observeAsState(false)
    val applying by viewModel.isApplyingSelection.observeAsState(false)
    val availableMain by viewModel.availableMain.observeAsState()
    val busy = isFetching || applying
    val activity = LocalActivity.current
    DisposableEffect(viewModel) {
        onDispose { if (activity?.isChangingConfigurations != true) viewModel.leavePage() }
    }
    val selectedResult by viewModel.selectedResult.observeAsState()
    val selectedMainResult by viewModel.selectedMainResult.observeAsState()
    val selectedTranslationResult by viewModel.selectedTranslationResult.observeAsState()
    val selectedRomanResult by viewModel.selectedRomanResult.observeAsState()
    val attempts by viewModel.attempts.observeAsState(emptyList())
    val dialogAttempt by viewModel.dialogAttempt.observeAsState()
    val trackIdPreview by viewModel.trackIdPreview.observeAsState()
    val error by viewModel.error.observeAsState()
    val customMatchTitle by viewModel.customMatchTitle.observeAsState("")
    val customMatchArtist by viewModel.customMatchArtist.observeAsState("")
    val isInstrumental by viewModel.isInstrumental.observeAsState(false)
    val isAlbumInstrumental by viewModel.isAlbumInstrumental.observeAsState(false)
    var editedTitle by rememberSaveable(songKey, mediaId) { mutableStateOf<String?>(null) }
    var editedArtist by rememberSaveable(songKey, mediaId) { mutableStateOf<String?>(null) }
    var editingField by remember(songKey, mediaId) { mutableStateOf<MatchField?>(null) }
    val playbackTitle = mediaInfo?.title.orEmpty()
    val playbackArtist = mediaInfo?.artist.orEmpty()
    val matchTitle = editedTitle ?: customMatchTitle.ifBlank { playbackTitle }
    val matchArtist = editedArtist ?: customMatchArtist.ifBlank { playbackArtist }
    val canEditMatch = mediaInfo != null && !busy
    val canRematch = canEditMatch && !offlineModeEnabled

    var dialogTitle by remember { mutableStateOf<String?>(null) }
    var dialogText by remember { mutableStateOf("") }
    var dialogResult by remember { mutableStateOf<OnlineLyricFetcher.LyricResult?>(null) }
    var showTrackIdSheet by rememberSaveable { mutableStateOf(false) }
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var editingFieldCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun dismissEditing() {
        editingField = null
        editingFieldCoords = null
        focusManager.clearFocus()
        keyboard?.hide()
    }

    LaunchedEffect(editingField) {
        if (editingField == null) editingFieldCoords = null
    }

    MiuixBackHandler(enabled = editingField != null) {
        dismissEditing()
    }

    val activeTrackIdPreview = trackIdPreview?.takeIf { trackIdSongKey(it.mediaInfo) == songKey }
    LaunchedEffect(activeTrackIdPreview) {
        if (activeTrackIdPreview != null) {
            keyboard?.hide()
            showTrackIdSheet = false
        }
    }

    LaunchedEffect(songKey, mediaInfo?.mediaId, mediaInfo?.album, mediaInfo?.rawTitle, mediaInfo?.rawArtist) {
        viewModel.syncTrackIdSong()
        if (mediaInfo != null) viewModel.syncProviderOrderFromCurrentRule()
    }

    val currentFullLyrics = remember(parsedLyrics) {
        viewModel.parsedLyricsText(parsedLyrics?.lines)
    }
    val currentLyricsText = currentFullLyrics.ifBlank { liveLyric?.lyric.orEmpty() }
    val rematchedLyrics = remember(selectedResult) {
        viewModel.resultLyricsText(selectedResult)
    }
    val duration = liveProgress?.duration?.takeIf { it > 0 } ?: mediaInfo?.duration ?: 0L
    val currentFullLyricsTitle = stringResource(R.string.online_lyric_rematch_current_full_lyrics)
    val resultFullLyricsTitle = stringResource(R.string.online_lyric_rematch_result_full_lyrics)
    val mainCandidates = remember(attempts, selectedMainResult) {
        viewModel.groupAttemptsByProvider(attempts, OnlineLyricDebugViewModel.ResultRole.MAIN, selectedMainResult)
    }
    val translationCandidates = remember(attempts, selectedTranslationResult) {
        viewModel.groupAttemptsByProvider(attempts, OnlineLyricDebugViewModel.ResultRole.TRANSLATION, selectedTranslationResult)
    }
    val romanizationCandidates = remember(attempts, selectedRomanResult) {
        viewModel.groupAttemptsByProvider(attempts, OnlineLyricDebugViewModel.ResultRole.ROMANIZATION, selectedRomanResult)
    }
    val hasOtherResults = mainCandidates.isNotEmpty() ||
        translationCandidates.isNotEmpty() || selectedTranslationResult != null ||
        romanizationCandidates.isNotEmpty() || selectedRomanResult != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { containerCoords = it }
            .pointerInput(editingField != null) {
                if (editingField == null) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val fieldAtDown = editingField ?: return@awaitEachGesture
                    val downPos = down.position
                    val downWindowPos = containerCoords?.takeIf { it.isAttached }?.localToWindow(downPos)
                    val activeBounds = editingFieldCoords?.takeIf { it.isAttached }?.boundsInWindow()
                    val startedInside = downWindowPos != null && activeBounds != null && activeBounds.contains(downWindowPos)
                    var movedTooFar = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        if (event.type == PointerEventType.Exit) break
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if ((change.position - downPos).getDistance() > viewConfiguration.touchSlop) {
                            movedTooFar = true
                        }
                        if (!change.pressed) {
                            if (!startedInside && !movedTooFar && editingField == fieldAtDown) {
                                dismissEditing()
                            }
                            break
                        }
                    }
                }
            }
    ) {
        MiuixBlurScaffold(
            topBar = {
                MiuixBlurTopAppBar(
                    title = stringResource(R.string.online_lyric_rematch_title),
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        if (showBackButton) {
                            MiuixTopBarIconButton(onClick = onBack, legacyModifier = Modifier.padding(start = 12.dp)) {
                                MiuixBackIcon(contentDescription = stringResource(R.string.online_lyric_debug_back))
                            }
                        }
                    },
                    actions = {
                        val activeColor = DropdownDefaults.dropdownColors(contentColor = MiuixTheme.colorScheme.primary)
                        val moreItemColors = buildMap<Pair<Int, Int>, DropdownColors> {
                            if (isInstrumental) put(1 to 0, activeColor)
                            if (isAlbumInstrumental) put(1 to 1, activeColor)
                        }
                        BlurOverlayIconDropdownMenu(
                            entries = listOf(
                                DropdownEntry(
                                    items = listOf(
                                        DropdownItem(
                                            text = stringResource(R.string.online_lyric_track_id_title),
                                            onClick = {
                                                dismissEditing()
                                                viewModel.clearTrackIdError()
                                                showTrackIdSheet = true
                                            },
                                        )
                                    )
                                ),
                                DropdownEntry(
                                    items = listOf(
                                        DropdownItem(
                                            text = stringResource(
                                                if (isInstrumental) {
                                                    R.string.online_lyric_rematch_clear_instrumental
                                                } else {
                                                    R.string.online_lyric_rematch_mark_instrumental
                                                }
                                            ),
                                            enabled = !busy && mediaInfo != null,
                                            onClick = {
                                                dismissEditing()
                                                if (isInstrumental) {
                                                    viewModel.clearCurrentSongInstrumentalMarker()
                                                } else {
                                                    viewModel.markCurrentSongInstrumental()
                                                }
                                            },
                                        ),
                                        DropdownItem(
                                            text = stringResource(
                                                if (isAlbumInstrumental) {
                                                    R.string.online_lyric_rematch_clear_album_instrumental
                                                } else {
                                                    R.string.online_lyric_rematch_mark_album_instrumental
                                                }
                                            ),
                                            enabled = !busy && !mediaInfo?.album.isNullOrBlank(),
                                            onClick = {
                                                dismissEditing()
                                                if (isAlbumInstrumental) {
                                                    viewModel.clearCurrentAlbumInstrumentalMarker()
                                                } else {
                                                    viewModel.markCurrentAlbumInstrumental()
                                                }
                                            },
                                        ),
                                    )
                                ),
                            ),
                            itemColors = moreItemColors,
                            topBarGlassButton = true,
                            collapseOnSelection = true,
                            onExpandedChange = { expanded -> if (expanded) dismissEditing() },
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                                contentDescription = stringResource(R.string.online_lyric_rematch_more),
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                    },
                )
            }
        ) { padding ->
        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize().imePadding()) {
            val layoutInfo = LocalAppWindowLayout.current
            val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
            val useTwoPane = layoutInfo.useTwoPanePreview && maxWidth >= 600.dp
            val singlePaneHorizontalExtra = if (
                !useTwoPane &&
                layoutInfo.maxReadableWidth != androidx.compose.ui.unit.Dp.Unspecified &&
                maxWidth > layoutInfo.maxReadableWidth
            ) {
                (maxWidth - layoutInfo.maxReadableWidth) / 2
            } else {
                0.dp
            }
            val dividerColor = MiuixTheme.colorScheme.dividerLine
            val leftItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {
            item { SmallTitle(text = stringResource(R.string.online_lyric_rematch_current_playback)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        CurrentPlaybackContent(
                            albumArt = albumArt,
                            album = mediaInfo?.album.orEmpty(),
                            duration = duration,
                            currentLyric = liveLyric?.lyric.orEmpty(),
                            canOpenLyrics = currentLyricsText.isNotBlank(),
                            onOpenLyrics = {
                                dismissEditing()
                                dialogTitle = currentFullLyricsTitle
                                dialogText = currentLyricsText
                                dialogResult = null
                            },
                        ) {
                            EditableMatchField(
                                label = stringResource(R.string.online_lyric_rematch_song_title),
                                value = matchTitle,
                                fallback = playbackTitle.ifBlank { stringResource(R.string.media_control_unknown_title) },
                                textStyle = MiuixTheme.textStyles.main.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                                isEditing = editingField == MatchField.Title,
                                enabled = canEditMatch,
                                onEdit = { editingField = MatchField.Title },
                                onValueChange = { editedTitle = it },
                                onEditingPositioned = { editingFieldCoords = it },
                                onFinish = { if (editingField == MatchField.Title) dismissEditing() },
                            )
                            EditableMatchField(
                                label = stringResource(R.string.online_lyric_rematch_artist),
                                value = matchArtist,
                                fallback = playbackArtist.ifBlank { stringResource(R.string.media_control_unknown_artist) },
                                textStyle = MiuixTheme.textStyles.main.copy(
                                    fontSize = 14.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                                ),
                                isEditing = editingField == MatchField.Artist,
                                enabled = canEditMatch,
                                onEdit = { editingField = MatchField.Artist },
                                onValueChange = { editedArtist = it },
                                onEditingPositioned = { editingFieldCoords = it },
                                onFinish = { if (editingField == MatchField.Artist) dismissEditing() },
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                dismissEditing()
                                viewModel.rematchLyrics(
                                    matchTitle.ifBlank { playbackTitle },
                                    matchArtist.ifBlank { playbackArtist },
                                )
                            },
                            enabled = canRematch,
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                stringResource(
                                    when {
                                        applying -> R.string.online_lyric_debug_applying
                                        isFetching -> R.string.online_lyric_debug_fetching
                                        else -> R.string.online_lyric_rematch_action
                                    }
                                )
                            )
                        }
                        error?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(it, color = MiuixTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                dismissEditing()
                                viewModel.rematchSidecarLyrics()
                            },
                            enabled = canRematch,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Translate),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.online_lyric_rematch_sidecar_action))
                        }
                    }
                }
            }
            }
            val rightItems: androidx.compose.foundation.lazy.LazyListScope.() -> Unit = {

            if (selectedResult != null && rematchedLyrics.isNotBlank()) {
                item { SmallTitle(text = stringResource(R.string.online_lyric_rematch_result_title)) }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .clickable {
                                dialogTitle = resultFullLyricsTitle
                                dialogText = rematchedLyrics
                                dialogResult = selectedResult
                            }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                selectedResult?.provider?.displayName(context).orEmpty(),
                                color = MiuixTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = rematchedLyrics,
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 10,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (hasOtherResults) {
                item { SmallTitle(text = stringResource(R.string.online_lyric_rematch_other_results)) }
                item {
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            CandidateSection(
                                title = stringResource(R.string.online_lyric_debug_main_candidates),
                                attempts = mainCandidates,
                                selectedResult = selectedMainResult,
                                preview = { viewModel.resultLyricsText(it) },
                                onOpen = {
                                    viewModel.openAttempt(OnlineLyricDebugViewModel.ResultRole.MAIN, it)
                                }
                            )
                            CandidateSection(
                                title = stringResource(R.string.online_lyric_debug_translation_candidates),
                                attempts = translationCandidates,
                                selectedResult = selectedTranslationResult,
                                preview = { viewModel.resultTranslationText(it) },
                                clearTitle = stringResource(R.string.online_lyric_debug_no_translation_match),
                                clearEnabled = !applying && availableMain != null,
                                onClear = {
                                    viewModel.clearSidecarForRole(OnlineLyricDebugViewModel.ResultRole.TRANSLATION)
                                },
                                onOpen = {
                                    viewModel.openAttempt(OnlineLyricDebugViewModel.ResultRole.TRANSLATION, it)
                                }
                            )
                            CandidateSection(
                                title = stringResource(R.string.online_lyric_debug_roman_candidates),
                                attempts = romanizationCandidates,
                                selectedResult = selectedRomanResult,
                                preview = { viewModel.resultRomanText(it) },
                                clearTitle = stringResource(R.string.online_lyric_debug_no_romanization_match),
                                clearEnabled = !applying && availableMain != null,
                                onClear = {
                                    viewModel.clearSidecarForRole(OnlineLyricDebugViewModel.ResultRole.ROMANIZATION)
                                },
                                onOpen = {
                                    viewModel.openAttempt(OnlineLyricDebugViewModel.ResultRole.ROMANIZATION, it)
                                }
                            )
                        }
                    }
                }
            }
            item {
                MiuixLookingForOtherSettings(
                    links = listOf(
                        OtherSettingLink(
                            titleRes = R.string.apple_music_settings_title,
                            action = SettingsSearchAction.Navigate(SettingsNavigationTarget.APPLE_MUSIC),
                            onClick = {
                                context.startActivity(Intent(context, AppleMusicSettingsActivity::class.java))
                            }
                        ),
                        OtherSettingLink(
                            titleRes = R.string.settings_link_parser_rules,
                            action = SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES),
                            onClick = {
                                context.startActivity(Intent(context, ParserRuleActivity::class.java))
                            }
                        ),
                        OtherSettingLink(
                            titleRes = R.string.title_cache_management,
                            action = SettingsSearchAction.Navigate(SettingsNavigationTarget.CACHE_MANAGEMENT),
                            onClick = {
                                context.startActivity(Intent(context, CacheManagementActivity::class.java))
                            }
                        )
                    ),
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            }
            if (useTwoPane) {
                AdaptiveTwoPane(
                    startWeight = 0.42f,
                    dividerColor = dividerColor,
                    modifier = Modifier.fillMaxSize(),
                    startPane = {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .miuixPageScroll(scrollBehavior),
                            contentPadding = padding.adaptiveContentPadding(
                                layoutDirection = layoutDirection,
                                extraBottom = 24.dp,
                                extraEnd = 4.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = leftItems,
                        )
                    },
                    endPane = {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .miuixPageScroll(scrollBehavior),
                            contentPadding = padding.adaptiveContentPadding(
                                layoutDirection = layoutDirection,
                                extraStart = 4.dp,
                                extraBottom = 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = rightItems,
                        )
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .miuixPageScroll(scrollBehavior),
                    contentPadding = padding.adaptiveContentPadding(
                        layoutDirection = layoutDirection,
                        extraStart = singlePaneHorizontalExtra,
                        extraEnd = singlePaneHorizontalExtra,
                        extraBottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    leftItems()
                    rightItems()
                }
            }
        }

        dialogTitle?.let { title ->
            MiuixBlurDialog(
                title = title,
                show = true,
                onDismissRequest = {
                    dialogTitle = null
                    dialogResult = null
                }
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    ResultTextSections(
                        mainText = dialogText.ifBlank { stringResource(R.string.online_lyric_rematch_no_lyrics) },
                        translationText = viewModel.resultTranslationText(dialogResult),
                        romanText = viewModel.resultRomanText(dialogResult),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 420.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            dialogTitle = null
                            dialogResult = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.online_lyric_debug_close))
                    }
                }
            }
        }

        TrackIdBottomSheet(
            show = showTrackIdSheet,
            viewModel = viewModel,
            isFetching = busy,
            offlineModeEnabled = offlineModeEnabled,
            isInstrumental = isInstrumental || isAlbumInstrumental,
            onDismiss = {
                keyboard?.hide()
                showTrackIdSheet = false
            },
        )

        activeTrackIdPreview?.let { preview ->
            AttemptResultDialog(
                attempt = preview.attempt,
                text = viewModel.resultLyricsText(preview.attempt.result),
                translationText = viewModel.resultTranslationText(preview.attempt.result),
                romanText = viewModel.resultRomanText(preview.attempt.result),
                canSelect = viewModel.canUseAttemptForRole(preview.attempt, OnlineLyricDebugViewModel.ResultRole.MAIN),
                selectLabel = stringResource(R.string.online_lyric_debug_use_as_main),
                applying = applying,
                onSelect = viewModel::applyTrackIdPreview,
                onDismiss = viewModel::closeTrackIdPreview,
                details = viewModel.trackIdPreviewDetails(preview)
            )
        }

        dialogAttempt?.let { preview ->
            val attempt = preview.attempt
            val role = preview.role
            AttemptResultDialog(
                attempt = attempt,
                text = viewModel.resultLyricsText(attempt.result),
                translationText = viewModel.resultTranslationText(attempt.result),
                romanText = viewModel.resultRomanText(attempt.result),
                canSelect = viewModel.canUseAttemptForRole(attempt, role),
                selectLabel = when (role) {
                    OnlineLyricDebugViewModel.ResultRole.MAIN -> stringResource(R.string.online_lyric_debug_use_as_main)
                    OnlineLyricDebugViewModel.ResultRole.TRANSLATION -> stringResource(R.string.online_lyric_debug_use_as_translation)
                    OnlineLyricDebugViewModel.ResultRole.ROMANIZATION -> stringResource(R.string.online_lyric_debug_use_as_romanization)
                },
                applying = applying,
                needsMain = role != OnlineLyricDebugViewModel.ResultRole.MAIN && availableMain == null,
                onSelect = { viewModel.confirmPreview(preview) },
                onDismiss = viewModel::closeDialog
            )
        }

        }
    }
}

@Composable
private fun TrackIdBottomSheet(
    show: Boolean,
    viewModel: OnlineLyricDebugViewModel,
    isFetching: Boolean,
    offlineModeEnabled: Boolean,
    isInstrumental: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val mediaInfo by viewModel.liveMetadata.observeAsState()
    val songKey = trackIdSongKey(mediaInfo)
    val error by viewModel.trackIdError.observeAsState()
    val providers = remember { OnlineLyricProvider.defaultOrder().filter { it.supportsTrackId } }
    var provider by rememberSaveable(songKey) {
        mutableStateOf(OnlineLyricProvider.defaultOrderForPackage(mediaInfo?.packageName).first { it.supportsTrackId })
    }
    var input by rememberSaveable(songKey) { mutableStateOf("") }
    val canFetch = !isFetching && !offlineModeEnabled && !isInstrumental && mediaInfo != null && input.isNotBlank()

    MiuixBlurBottomSheet(
        show = show,
        title = stringResource(R.string.online_lyric_track_id_title),
        onDismissRequest = onDismiss,
        startAction = {
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(R.string.online_lyric_debug_close),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                BlurOverlayDropdownPreference(
                    title = stringResource(R.string.online_lyric_track_id_platform),
                    items = providers.map { it.displayName(context) },
                    selectedIndex = providers.indexOf(provider).coerceAtLeast(0),
                    enabled = !isFetching,
                    renderInRootScaffold = false,
                    onSelectedIndexChange = { index ->
                        if (provider != providers[index]) input = ""
                        provider = providers[index]
                        viewModel.clearTrackIdError()
                    },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            TextField(
                state = rememberBoundTextFieldState(input) {
                    input = it
                    viewModel.clearTrackIdError()
                },
                label = stringResource(provider.trackIdLabelResId),
                lineLimits = TextFieldLineLimits.SingleLine,
                enabled = !isFetching,
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                    keyboardType = if (provider == OnlineLyricProvider.QQMusic || provider == OnlineLyricProvider.Kugou) {
                        KeyboardType.Ascii
                    } else {
                        KeyboardType.Number
                    },
                ),
                onKeyboardAction = {
                    if (canFetch) {
                        keyboard?.hide()
                        viewModel.fetchLyricsById(provider, input)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(provider.trackIdHintResId),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (isInstrumental) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.online_lyric_track_id_instrumental),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            error?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    keyboard?.hide()
                    viewModel.fetchLyricsById(provider, input)
                },
                enabled = canFetch,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (isFetching) R.string.online_lyric_debug_fetching else R.string.online_lyric_track_id_fetch
                    )
                )
            }
        }
    }
}

@Composable
private fun CurrentPlaybackContent(
    albumArt: Bitmap?,
    album: String,
    duration: Long,
    currentLyric: String,
    canOpenLyrics: Boolean,
    onOpenLyrics: () -> Unit,
    matchFields: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MiuixTheme.colorScheme.secondary),
            contentAlignment = Alignment.Center
        ) {
            if (albumArt != null) {
                Image(
                    bitmap = albumArt.asImageBitmap(),
                    contentDescription = stringResource(R.string.main_album_art_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(modifier = Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            matchFields()
            Text(
                text = album.ifBlank { stringResource(R.string.online_lyric_rematch_unknown_album) },
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.online_lyric_rematch_duration_fmt, formatTime(duration)),
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.primary
            )
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                enabled = canOpenLyrics,
                onClickLabel = stringResource(R.string.online_lyric_rematch_current_full_lyrics),
                onClick = onOpenLyrics,
            ),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.online_lyric_rematch_current_line),
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier.weight(1f),
            )
            if (canOpenLyrics) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = currentLyric.ifBlank { stringResource(R.string.online_lyric_rematch_no_lyrics) },
            fontSize = 17.sp,
            color = MiuixTheme.colorScheme.primary,
        )
    }
}

private enum class MatchField { Title, Artist }

@Composable
private fun EditableMatchField(
    label: String,
    value: String,
    fallback: String,
    textStyle: TextStyle,
    isEditing: Boolean,
    enabled: Boolean,
    onEdit: () -> Unit,
    onValueChange: (String) -> Unit,
    onEditingPositioned: (LayoutCoordinates) -> Unit,
    onFinish: () -> Unit,
) {
    if (isEditing && enabled) {
        val focusRequester = remember { FocusRequester() }
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        var hasFocus by remember { mutableStateOf(false) }
        LaunchedEffect(focusRequester) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
        TextField(
            state = rememberBoundTextFieldState(value, onValueChange),
            label = label,
            useLabelAsPlaceholder = true,
            textStyle = textStyle,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = {
                focusManager.clearFocus()
                keyboard?.hide()
                onFinish()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .onGloballyPositioned(onEditingPositioned)
                .focusRequester(focusRequester)
                .onFocusChanged {
                    if (hasFocus && !it.isFocused) onFinish()
                    hasFocus = it.isFocused
                },
        )
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .clickable(enabled = enabled, onClickLabel = label, onClick = onEdit)
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value.ifBlank { fallback },
                style = textStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (enabled) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}

@Composable
private fun CandidateSection(
    title: String,
    attempts: List<OnlineLyricFetcher.ProviderAttempt>,
    selectedResult: OnlineLyricFetcher.LyricResult?,
    preview: (OnlineLyricFetcher.LyricResult?) -> String,
    clearTitle: String? = null,
    clearEnabled: Boolean = true,
    onClear: (() -> Unit)? = null,
    onOpen: (OnlineLyricFetcher.ProviderAttempt) -> Unit
) {
    val context = LocalContext.current
    val hasClearAction = selectedResult != null && clearTitle != null && onClear != null
    if (attempts.isEmpty() && !hasClearAction) return
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MiuixTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
    )
    if (hasClearAction) {
        SourceResultRow(
            title = clearTitle.orEmpty(),
            preview = "",
            enabled = clearEnabled,
            selected = false,
            onClick = onClear
        )
    }
    attempts.forEach { attempt ->
        val result = attempt.result
        val selected = sameCandidate(result, selectedResult)
        SourceResultRow(
            title = attempt.provider.displayName(context),
            preview = remember(result) { preview(result) },
            enabled = true,
            selected = selected,
            onClick = { onOpen(attempt) }
        )
    }
}

@Composable
private fun SourceResultRow(
    title: String,
    preview: String,
    enabled: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) {
                    MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(14.dp)
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )
        if (preview.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = preview,
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
private fun AttemptResultDialog(
    attempt: OnlineLyricFetcher.ProviderAttempt,
    text: String,
    translationText: String,
    romanText: String,
    canSelect: Boolean,
    selectLabel: String,
    applying: Boolean,
    onSelect: () -> Unit,
    onDismiss: () -> Unit,
    needsMain: Boolean = false,
    details: String? = null
) {
    MiuixBlurDialog(
        title = attempt.provider.displayName(LocalContext.current),
        show = true,
        onDismissRequest = onDismiss
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            val bodyText = attempt.result?.error?.let {
                    stringResource(R.string.online_lyric_debug_error_fmt, it)
                } ?: text.ifBlank { stringResource(R.string.online_lyric_rematch_no_lyrics) }
            ResultTextSections(
                mainText = bodyText,
                details = if (needsMain) stringResource(R.string.online_lyric_debug_need_main) else details,
                translationText = if (attempt.result?.error == null) translationText else "",
                romanText = if (attempt.result?.error == null) romanText else "",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 420.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (canSelect) {
                    Button(
                        onClick = onSelect,
                        enabled = !applying && !needsMain,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (applying) stringResource(R.string.online_lyric_debug_applying) else selectLabel)
                    }
                }
                Button(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.online_lyric_debug_close))
                }
            }
        }
    }
}

@Composable
private fun ResultTextSections(
    mainText: String,
    translationText: String,
    romanText: String,
    modifier: Modifier = Modifier,
    details: String? = null
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        details?.let {
            Text(it, style = MiuixTheme.textStyles.footnote1)
            Spacer(modifier = Modifier.height(14.dp))
        }
        if (mainText.isNotBlank()) {
            ResultTextSection(
                title = stringResource(R.string.online_lyric_debug_result_main_lyrics),
                text = mainText
            )
        }
        if (translationText.isNotBlank()) {
            if (mainText.isNotBlank()) Spacer(modifier = Modifier.height(14.dp))
            ResultTextSection(
                title = stringResource(R.string.online_lyric_debug_result_translation),
                text = translationText
            )
        }
        if (romanText.isNotBlank()) {
            if (mainText.isNotBlank() || translationText.isNotBlank()) Spacer(modifier = Modifier.height(14.dp))
            ResultTextSection(
                title = stringResource(R.string.online_lyric_debug_result_romanization),
                text = romanText
            )
        }
    }
}

@Composable
private fun ResultTextSection(title: String, text: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MiuixTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = text,
        color = MiuixTheme.colorScheme.onSurface
    )
}


