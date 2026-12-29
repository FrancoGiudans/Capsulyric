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

package com.example.islandlyrics.feature.parserrule.miuix

import com.example.islandlyrics.ui.miuix.navigation.MiuixBackHandler
import android.content.Context
import android.content.Intent
import com.example.islandlyrics.R
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.applemusic.AppleMusicSettingsActivity
import com.example.islandlyrics.feature.lastfm.LastFmSettingsActivity
import com.example.islandlyrics.feature.settings.SettingsActivity
import com.example.islandlyrics.ui.miuix.search.MiuixLookingForOtherSettings
import com.example.islandlyrics.ui.miuix.search.OtherSettingLink
import com.example.islandlyrics.core.network.OfflineModeManager
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.rules.ParserRuleHelper
import com.example.islandlyrics.feature.parserrule.InlineParserRuleEditorState
import com.example.islandlyrics.feature.parserrule.ParserRuleEditorOverlay
import com.example.islandlyrics.feature.parserrule.ParserRuleEditorState
import com.example.islandlyrics.feature.parserrule.toEditorState
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.lyrics.online.provider.OnlineLyricProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.preference.ArrowPreference as SuperArrow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import com.example.islandlyrics.ui.adaptive.AdaptiveTwoPane
import com.example.islandlyrics.ui.adaptive.AdaptiveWidthItem
import com.example.islandlyrics.ui.adaptive.LocalAdaptiveHasStartRail
import com.example.islandlyrics.ui.adaptive.LocalAppWindowLayout
import com.example.islandlyrics.ui.adaptive.adaptiveContentPadding
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurScaffold
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurTopAppBar
import com.example.islandlyrics.ui.miuix.blur.MiuixTopBarIconButton
import com.example.islandlyrics.ui.miuix.navigation.MiuixBackIcon
import com.example.islandlyrics.ui.miuix.effects.miuixPageScroll
import com.example.islandlyrics.ui.navigation.OverlaySheetHost
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val TEMPLATE_DETAIL_KEY = "__TEMPLATE__"
private const val NEW_RULE_DETAIL_PREFIX = "__NEW__|"

private fun encodeNewRuleDetailKey(packageName: String?, suggestedName: String?): String =
    "$NEW_RULE_DETAIL_PREFIX${packageName.orEmpty()}|${suggestedName.orEmpty()}"

@Composable
fun MiuixParserRuleScreen(
    onBack: () -> Unit = {},
    showBackButton: Boolean = true,
    bottomBar: @Composable () -> Unit = {},
    extraBottomPadding: Dp = 0.dp,
    onBottomBarVisibilityChange: (Boolean) -> Unit = {},
    onOpenFaq: (() -> Unit)? = null,
    onOpenRuleEditor: ((packageName: String?, suggestedName: String?) -> Unit)? = null,
    onOpenTemplateEditor: (() -> Unit)? = null,
    selectedDetailKey: String? = null,
    onSelectDetailKey: ((String?) -> Unit)? = null,
    inlineEditor: ParserRuleEditorOverlay = remember { ParserRuleEditorOverlay() },
    detailDraftProvider: ((String, ParserRule) -> MutableState<ParserRuleEditorState>)? = null,
    onClearDetailDraft: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val layoutInfo = LocalAppWindowLayout.current
    val layoutDirection = LocalLayoutDirection.current
    val useMasterDetail = layoutInfo.useMasterDetail && onSelectDetailKey != null
    val offlineModeEnabled = OfflineModeManager.isEnabled(context)
    val scrollBehavior = MiuixScrollBehavior(rememberTopAppBarState())
    val listState = rememberLazyListState()

    var rules by remember { mutableStateOf<List<ParserRule>>(ParserRuleHelper.loadRules(context)) }
    var hasTemplate by remember { mutableStateOf(ParserRuleHelper.hasDefaultTemplate(context)) }
    val showDeleteDialog = remember { mutableStateOf(false) }
    var deletingRule by remember { mutableStateOf<ParserRule?>(null) }
    val inlineEditorState = inlineEditor.entry
    val inlineEditorVisible = inlineEditor.visible
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    MiuixBackHandler(enabled = showDeleteDialog.value) { showDeleteDialog.value = false }

    fun refreshRules() {
        rules = ParserRuleHelper.loadRules(context)
        hasTemplate = ParserRuleHelper.hasDefaultTemplate(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val prefs = AppPreferences.of(context)
        val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == AppPreferences.Keys.PARSER_RULES_JSON || key == AppPreferences.Keys.PARSER_RULE_TEMPLATE_JSON) {
                refreshRules()
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshRules()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(listState) {
        var previousIndex = 0
        var previousOffset = 0
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .map { (index, offset) ->
                val delta = when {
                    index != previousIndex -> (index - previousIndex) * 10_000 + (offset - previousOffset)
                    else -> offset - previousOffset
                }
                previousIndex = index
                previousOffset = offset
                delta
            }
            .distinctUntilChanged()
            .collect { delta ->
                when {
                    listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 -> onBottomBarVisibilityChange(true)
                    delta > 6 -> onBottomBarVisibilityChange(false)
                    delta < -6 -> onBottomBarVisibilityChange(true)
                }
            }
    }

    // Refresh recommendations on enter
    LaunchedEffect(Unit) {
        com.example.islandlyrics.runtime.service.MediaMonitorService.triggerRecheck()
    }

    fun openRuleEditor(packageName: String? = null, suggestedName: String? = null) {
        if (useMasterDetail) {
            val existingRule = if (!packageName.isNullOrBlank()) {
                rules.firstOrNull { it.packageName == packageName }
            } else {
                null
            }
            if (existingRule != null) {
                onSelectDetailKey(existingRule.packageName)
            } else {
                onSelectDetailKey(encodeNewRuleDetailKey(packageName, suggestedName))
            }
            return
        }
        if (onOpenRuleEditor != null) {
            onOpenRuleEditor(packageName, suggestedName)
            return
        }
        val existingRule = if (!packageName.isNullOrBlank()) {
            ParserRuleHelper.loadRules(context).firstOrNull { it.packageName == packageName }
        } else {
            null
        }
        val initialRule = when {
            !packageName.isNullOrBlank() -> {
                existingRule
                    ?: ParserRuleHelper.createDefaultRule(context, packageName).copy(customName = suggestedName)
            }
            else -> ParserRuleHelper.createDefaultRule(context, "").copy(customName = suggestedName)
        }
        inlineEditor.open(
            initialRule = initialRule,
            isNewRule = packageName.isNullOrBlank() || existingRule == null
        )
    }

    fun openTemplateEditor() {
        if (useMasterDetail) {
            onSelectDetailKey(TEMPLATE_DETAIL_KEY)
            return
        }
        if (onOpenTemplateEditor != null) {
            onOpenTemplateEditor()
            return
        }
        inlineEditor.open(
            initialRule = ParserRuleHelper.loadDefaultTemplate(context)
                ?: ParserRuleHelper.createDefaultRule(context, ""),
            isNewRule = false,
            isTemplate = true
        )
    }

    fun closeRuleEditor() {
        inlineEditor.close()
    }

    LaunchedEffect(inlineEditorVisible) {
        if (inlineEditorVisible) onBottomBarVisibilityChange(false)
    }

    val listScaffoldContent: @Composable () -> Unit = {
        MiuixBlurScaffold(
            topBar = {
                MiuixBlurTopAppBar(
                    title = stringResource(R.string.parser_rule_title),
                    largeTitle = stringResource(R.string.parser_rule_title),
                    scrollBehavior = scrollBehavior,
                    navigationIcon = if (showBackButton) {
                        {
                            MiuixTopBarIconButton(onClick = onBack, legacyModifier = Modifier.padding(start = 12.dp)) {
                                MiuixBackIcon(contentDescription = stringResource(R.string.action_back))
                            }
                        }
                    } else {
                        {}
                    },
                    actions = {
                        MiuixTopBarIconButton(onClick = {
                            onOpenFaq?.invoke()
                                ?: context.startActivity(android.content.Intent(context, com.example.islandlyrics.feature.faq.FAQActivity::class.java))
                        }, legacyModifier = Modifier.padding(end = 12.dp)) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Help),
                                contentDescription = stringResource(R.string.faq_title),
                                tint = MiuixTheme.colorScheme.onBackground
                            )
                        }
                    }
                )
            },
            bottomBar = bottomBar,
            floatingActionButton = {
                // Recommendation Logic
                val recommendEnabled = remember {
                    AppPreferences.of(context)
                        .getBoolean(AppPreferences.Keys.RECOMMEND_MEDIA_APP, true)
                }

                val metadata by LyricRepository.getInstance().liveSuggestionMetadata.observeAsState()
                val currentPkg = metadata?.packageName

                val isKnownApp = remember(rules, currentPkg) {
                    if (currentPkg == null) true
                    else rules.any { it.packageName == currentPkg }
                }

                val showRecommendation = recommendEnabled && !isKnownApp && currentPkg != null

                val appLabel = remember(currentPkg) {
                    if (currentPkg != null) {
                        try {
                            val pm = context.packageManager
                            val info = pm.getApplicationInfo(currentPkg, 0)
                            pm.getApplicationLabel(info).toString()
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                }

                FloatingActionButton(
                    onClick = {
                        if (showRecommendation) {
                            openRuleEditor(packageName = currentPkg, suggestedName = appLabel)
                        } else {
                            openRuleEditor()
                        }
                    },
                    modifier = Modifier.padding(bottom = extraBottomPadding + 16.dp, end = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.Add), contentDescription = null, tint = MiuixTheme.colorScheme.onPrimary)
                        if (showRecommendation) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.parser_add_app_fmt, appLabel ?: stringResource(R.string.parser_current_app)),
                                color = MiuixTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.parser_add_rule),
                                color = MiuixTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            },
            popupHost = { MiuixPopupHost() }
        ) { padding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .miuixPageScroll(scrollBehavior),
                contentPadding = if (useMasterDetail) {
                    PaddingValues(
                        start = padding.calculateStartPadding(layoutDirection),
                        top = padding.calculateTopPadding() + 12.dp,
                        end = 4.dp,
                        bottom = padding.calculateBottomPadding() + extraBottomPadding + 88.dp
                    )
                } else {
                    padding.adaptiveContentPadding(
                        layoutDirection = layoutDirection,
                        extraTop = 12.dp,
                        extraBottom = extraBottomPadding + 88.dp
                    )
                }
            ) {
                item {
                    val templateCard = @Composable {
                        MiuixParserRuleTemplateCard(
                            configured = hasTemplate,
                            selected = useMasterDetail && selectedDetailKey == TEMPLATE_DETAIL_KEY,
                            onClick = ::openTemplateEditor
                        )
                    }
                    if (useMasterDetail) templateCard() else AdaptiveWidthItem { templateCard() }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                if (rules.isEmpty()) {
                    item {
                        val emptyCard = @Composable {
                            Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                BasicComponent(
                                    title = stringResource(R.string.parser_no_rules),
                                    summary = stringResource(R.string.parser_no_rules_desc)
                                )
                            }
                        }
                        if (useMasterDetail) emptyCard() else AdaptiveWidthItem { emptyCard() }
                    }
                } else {
                    item {
                        val titleItem = @Composable {
                            SmallTitle(text = stringResource(R.string.parser_rules_count, rules.size))
                        }
                        if (useMasterDetail) titleItem() else AdaptiveWidthItem { titleItem() }
                    }
                    item {
                        val rulesCard = @Composable {
                            Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                rules.forEach { rule ->
                                    MiuixParserRuleItem(
                                        rule = rule,
                                        offlineModeEnabled = offlineModeEnabled,
                                        selected = useMasterDetail && selectedDetailKey == rule.packageName,
                                        onClick = {
                                            openRuleEditor(packageName = rule.packageName)
                                        },
                                        onLongClick = {
                                            deletingRule = rule
                                            showDeleteDialog.value = true
                                        },
                                        onToggle = { enabled ->
                                            val updatedRules = rules.toMutableList()
                                            val index = updatedRules.indexOfFirst { it.packageName == rule.packageName }
                                            if (index >= 0) {
                                                updatedRules[index] = rule.copy(enabled = enabled)
                                                ParserRuleHelper.saveRules(context, updatedRules)
                                                refreshRules()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        if (useMasterDetail) rulesCard() else AdaptiveWidthItem { rulesCard() }
                    }
                }

                item {
                    val footerCard = @Composable {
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
                                    titleRes = R.string.settings_local_lyrics_title,
                                    action = SettingsSearchAction.Navigate(SettingsNavigationTarget.LOCAL_LYRIC_DIRECTORIES),
                                    onClick = {
                                        context.startActivity(Intent(context, SettingsActivity::class.java).apply {
                                            putExtra("open_page", "local_lyrics")
                                        })
                                    }
                                ),
                                OtherSettingLink(
                                    titleRes = R.string.lastfm_title,
                                    action = SettingsSearchAction.Navigate(SettingsNavigationTarget.LAST_FM),
                                    onClick = {
                                        context.startActivity(Intent(context, LastFmSettingsActivity::class.java))
                                    }
                                )
                            ),
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                    if (useMasterDetail) footerCard() else AdaptiveWidthItem { footerCard() }
                }
            }

            // Dialogs must be inside Scaffold content for MiuixPopupHost
            MiuixBlurDialog(
                title = stringResource(R.string.parser_delete),
                summary = stringResource(R.string.dialog_delete_confirm, deletingRule?.customName ?: deletingRule?.packageName ?: ""),
                show = showDeleteDialog.value,
                onDismissRequest = { showDeleteDialog.value = false }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(
                        text = stringResource(R.string.dialog_btn_cancel),
                        onClick = { showDeleteDialog.value = false },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        text = stringResource(android.R.string.ok),
                        onClick = {
                            val deleted = deletingRule
                            val updatedRules = rules.toMutableList()
                            updatedRules.remove(deleted)
                            ParserRuleHelper.saveRules(context, updatedRules)
                            refreshRules()
                            if (deleted != null && selectedDetailKey == deleted.packageName) {
                                onSelectDetailKey?.invoke(null)
                            }
                            showDeleteDialog.value = false
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary()
                    )
                }
            }
        }
    }

    if (useMasterDetail) {
        AdaptiveTwoPane(
            startWeight = 0.38f,
            dividerColor = MiuixTheme.colorScheme.dividerLine,
            modifier = Modifier.fillMaxSize(),
            startPane = { listScaffoldContent() },
            endPane = {
                CompositionLocalProvider(LocalAdaptiveHasStartRail provides true) {
                    val detailKey = selectedDetailKey
                    val detailEditorState = remember(detailKey, rules, hasTemplate) {
                        when {
                            detailKey == null -> null
                            detailKey == TEMPLATE_DETAIL_KEY -> InlineParserRuleEditorState(
                                initialRule = ParserRuleHelper.loadDefaultTemplate(context)
                                    ?: ParserRuleHelper.createDefaultRule(context, ""),
                                isNewRule = false,
                                isTemplate = true
                            )
                            detailKey.startsWith(NEW_RULE_DETAIL_PREFIX) -> {
                                val parts = detailKey.removePrefix(NEW_RULE_DETAIL_PREFIX).split('|', limit = 2)
                                val pkg = parts.getOrNull(0).orEmpty()
                                val name = parts.getOrNull(1).orEmpty().ifBlank { null }
                                val existing = if (pkg.isNotBlank()) rules.firstOrNull { it.packageName == pkg } else null
                                val initial = if (pkg.isNotBlank()) {
                                    existing ?: ParserRuleHelper.createDefaultRule(context, pkg).copy(customName = name)
                                } else {
                                    ParserRuleHelper.createDefaultRule(context, "").copy(customName = name)
                                }
                                InlineParserRuleEditorState(
                                    initialRule = initial,
                                    isNewRule = pkg.isBlank() || existing == null,
                                    isTemplate = false
                                )
                            }
                            else -> rules.firstOrNull { it.packageName == detailKey }?.let { rule ->
                                InlineParserRuleEditorState(
                                    initialRule = rule,
                                    isNewRule = false,
                                    isTemplate = false
                                )
                            }
                        }
                    }
                    if (detailEditorState != null && detailKey != null) {
                        key(detailKey) {
                            val detailDraft = remember(detailKey) {
                                detailDraftProvider?.invoke(detailKey, detailEditorState.initialRule)
                                    ?: mutableStateOf(detailEditorState.initialRule.toEditorState())
                            }
                            MiuixParserRuleEditorScreen(
                                initialRule = detailEditorState.initialRule,
                                isNewRule = detailEditorState.isNewRule,
                                isTemplate = detailEditorState.isTemplate,
                                draft = detailDraft,
                                showBackButton = false,
                                onBack = { onSelectDetailKey(null) },
                                onDelete = { rule ->
                                    if (detailEditorState.isTemplate) {
                                        ParserRuleHelper.clearDefaultTemplate(context)
                                    } else {
                                        val updatedRules = ParserRuleHelper.loadRules(context).toMutableList()
                                        updatedRules.removeAll { it.packageName == rule.packageName }
                                        ParserRuleHelper.saveRules(context, updatedRules)
                                    }
                                    onClearDetailDraft?.invoke(detailKey)
                                    refreshRules()
                                    onSelectDetailKey(null)
                                },
                                onSaved = { rule ->
                                    if (detailEditorState.isTemplate) {
                                        ParserRuleHelper.saveDefaultTemplate(context, rule)
                                        onClearDetailDraft?.invoke(detailKey)
                                        refreshRules()
                                        onSelectDetailKey(TEMPLATE_DETAIL_KEY)
                                    } else {
                                        val updatedRules = ParserRuleHelper.loadRules(context).toMutableList()
                                        val index = updatedRules.indexOfFirst { it.packageName == rule.packageName }
                                        if (index >= 0) {
                                            updatedRules[index] = rule
                                        } else {
                                            updatedRules.add(rule)
                                        }
                                        updatedRules.sort()
                                        ParserRuleHelper.saveRules(context, updatedRules)
                                        onClearDetailDraft?.invoke(detailKey)
                                        refreshRules()
                                        onSelectDetailKey(rule.packageName)
                                    }
                                },
                                onOpenFaq = {
                                    onOpenFaq?.invoke()
                                        ?: context.startActivity(android.content.Intent(context, com.example.islandlyrics.feature.faq.FAQActivity::class.java))
                                }
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Card(modifier = Modifier.widthIn(max = 360.dp)) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stringResource(R.string.parser_rule_title),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.parser_rule_subtitle),
                                        fontSize = 13.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions
                                    )
                                }
                            }
                        }
                    }
                }
            }
        )
    } else {
        OverlaySheetHost(
            visible = inlineEditorVisible && inlineEditorState != null,
            onDismissRequest = ::closeRuleEditor,
            useMiuixNavForDefault = true,
            entryKey = inlineEditorState,
            onExitComplete = { closedEditor ->
                if (inlineEditor.finishClose(closedEditor)) onBottomBarVisibilityChange(true)
            },
            content = { listScaffoldContent() },
            sheetContent = {
                val editorState = inlineEditorState
                if (editorState != null) {
                    MiuixParserRuleEditorScreen(
                        initialRule = editorState.initialRule,
                        isNewRule = editorState.isNewRule,
                        isTemplate = editorState.isTemplate,
                        draft = editorState.draft,
                        onBack = ::closeRuleEditor,
                        onDelete = { rule ->
                            if (editorState.isTemplate) {
                                ParserRuleHelper.clearDefaultTemplate(context)
                                refreshRules()
                            } else {
                                val updatedRules = ParserRuleHelper.loadRules(context).toMutableList()
                                updatedRules.removeAll { it.packageName == rule.packageName }
                                ParserRuleHelper.saveRules(context, updatedRules)
                                refreshRules()
                            }
                            closeRuleEditor()
                        },
                        onSaved = { rule ->
                            if (editorState.isTemplate) {
                                ParserRuleHelper.saveDefaultTemplate(context, rule)
                                refreshRules()
                            } else {
                                val updatedRules = ParserRuleHelper.loadRules(context).toMutableList()
                                val index = updatedRules.indexOfFirst { it.packageName == rule.packageName }
                                if (index >= 0) {
                                    updatedRules[index] = rule
                                } else {
                                    updatedRules.add(rule)
                                }
                                updatedRules.sort()
                                ParserRuleHelper.saveRules(context, updatedRules)
                                refreshRules()
                            }
                            closeRuleEditor()
                        },
                        onOpenFaq = {
                            onOpenFaq?.invoke()
                                ?: context.startActivity(android.content.Intent(context, com.example.islandlyrics.feature.faq.FAQActivity::class.java))
                        }
                    )
                }
            }
        )
    }
}

@Composable
private fun MiuixParserRuleTemplateCard(
    configured: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        SuperArrow(
            title = stringResource(R.string.parser_template_title),
            summary = stringResource(
                if (configured) R.string.parser_template_status_configured
                else R.string.parser_template_status_not_configured
            ),
            modifier = if (selected) {
                Modifier.background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
            } else {
                Modifier
            },
            onClick = onClick
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MiuixParserRuleItem(
    rule: ParserRule,
    offlineModeEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    selected: Boolean = false,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier.background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f))
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 12.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rule.customName ?: rule.packageName,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (rule.enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.onSurfaceVariantActions
            )
            if (!rule.customName.isNullOrEmpty()) {
                Text(
                    text = rule.packageName,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (!offlineModeEnabled && rule.useOnlineLyrics && !rule.useSmartOnlineLyricSelection) {
                val orderSummary = OnlineLyricProvider.normalizeOrder(rule.onlineLyricProviderOrder)
                    .filterNot { it.id in rule.onlineLyricDisabledProviders }
                    .joinToString(" > ") { it.displayName(context) }
                Text(
                    text = stringResource(R.string.parser_online_priority_summary, orderSummary),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiuixStatusBadge(active = rule.useLocalLyrics, label = "Local")
                Spacer(modifier = Modifier.width(8.dp))
                MiuixStatusBadge(active = rule.usesCarProtocol, label = "Notify")
                if (!offlineModeEnabled) {
                    Spacer(modifier = Modifier.width(8.dp))
                    MiuixStatusBadge(active = rule.useOnlineLyrics, label = "Online")
                }
                Spacer(modifier = Modifier.width(8.dp))
                MiuixStatusBadge(active = rule.useSuperLyricApi, label = "Super")
                Spacer(modifier = Modifier.width(8.dp))
                MiuixStatusBadge(active = rule.useLyricGetterApi, label = "LGetter")
                Spacer(modifier = Modifier.width(8.dp))
                MiuixStatusBadge(active = rule.useLyriconApi, label = "Lyricon")
            }
        }
        Switch(
            checked = rule.enabled,
            onCheckedChange = onToggle
        )
    }
}

@Composable
fun MiuixStatusBadge(active: Boolean, label: String) {
    Text(
        text = label,
        fontSize = 10.sp,
        color = if (active) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.5f)
    )
}


