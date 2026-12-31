package com.example.islandlyrics.ui.navigation

import android.content.Intent
import android.os.SystemClock
import android.view.ViewTreeObserver
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.test.platform.app.InstrumentationRegistry
import com.example.islandlyrics.core.settings.AppPreferences
import com.example.islandlyrics.core.settings.search.SettingsNavigationTarget
import com.example.islandlyrics.core.settings.search.SettingsSearchAction
import com.example.islandlyrics.feature.faq.FAQActivity
import com.example.islandlyrics.feature.main.AppPage
import com.example.islandlyrics.feature.main.MainNavigationViewModel
import com.example.islandlyrics.feature.main.miuix.LyricsPlaybackStart
import com.example.islandlyrics.feature.main.pageBackAction
import com.example.islandlyrics.feature.main.topLevelNavigation
import com.example.islandlyrics.feature.navigation.TopLevelDestination
import com.example.islandlyrics.feature.parserrule.ParserRuleEditorOverlay
import com.example.islandlyrics.feature.parserrule.material.ParserRuleScreen
import com.example.islandlyrics.feature.parserrule.miuix.MiuixParserRuleScreen
import com.example.islandlyrics.lyrics.state.LyricRepository
import com.example.islandlyrics.rules.ParserRule
import com.example.islandlyrics.ui.miuix.theme.MiuixAppTheme
import com.example.islandlyrics.ui.theme.material.AppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PageStackHostTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val prefs = AppPreferences.of(context)
    private val originalEnabled = prefs.all[PREF_PREDICTIVE_BACK_ENABLED] as? Boolean
    private val originalMode = prefs.getString(PREF_PREDICTIVE_BACK_ANIMATION_MODE, null)
    private val originalStyle = prefs.getString(PREF_PREDICTIVE_BACK_ANIMATION_STYLE, null)
    private lateinit var activity: FAQActivity
    private val mounted = mutableListOf<AppPage>()

    @Before fun setUp() {
        activity = instrumentation.startActivitySync(
            Intent(context, FAQActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as FAQActivity
    }

    @After fun tearDown() {
        onMain { activity.finish() }
        instrumentation.waitForIdleSync()
        prefs.edit().apply {
            if (originalEnabled == null) remove(PREF_PREDICTIVE_BACK_ENABLED)
            else putBoolean(PREF_PREDICTIVE_BACK_ENABLED, originalEnabled)
            putString(PREF_PREDICTIVE_BACK_ANIMATION_MODE, originalMode)
            putString(PREF_PREDICTIVE_BACK_ANIMATION_STYLE, originalStyle)
        }.apply()
    }

    // Observe the host's actual page compositions, including outgoing layers during a pop.
    @Composable
    private fun MountedPage(page: AppPage, modifier: Modifier = Modifier) {
        DisposableEffect(page) {
            mounted.add(page)
            onDispose { mounted.remove(page) }
        }
        Box(modifier.fillMaxSize())
    }

    @Test fun materialPredictiveBackAfterSwitchingFromHomeDismissesPersonalization() =
        backFromSettings(miuix = false, page = AppPage.CustomSettings())

    @Test fun materialListeningExitsWithoutFlashingAfterRelease() = backFromSettings(miuix = false)

    @Test fun miuixListeningExitsWithoutFlashingAfterRelease() = backFromSettings(miuix = true)

    @Test fun miuixPageSpecificBackDismissesListeningAfterSwitchingFromHome() =
        backFromSettings(miuix = true, mode = PredictiveBackAnimationMode.PageSpecific)

    private fun backFromSettings(
        miuix: Boolean,
        page: AppPage = AppPage.LastFm(),
        mode: PredictiveBackAnimationMode = PredictiveBackAnimationMode.Consistent,
    ) {
        prefs.edit().putBoolean(PREF_PREDICTIVE_BACK_ENABLED, true)
            .putString(PREF_PREDICTIVE_BACK_ANIMATION_MODE, mode.prefValue)
            .putString(PREF_PREDICTIVE_BACK_ANIMATION_STYLE, PredictiveBackAnimationStyle.ScaleSlide.prefValue)
            .apply()
        val nav = MainNavigationViewModel()
        var tab by mutableStateOf(TopLevelDestination.HOME)
        var renderedTab: TopLevelDestination? = null
        var coordinates: LayoutCoordinates? = null
        val offsets = mutableListOf<Float>()
        val listener = ViewTreeObserver.OnPreDrawListener {
            coordinates?.takeIf { it.isAttached && it.size.width > 0 }?.let {
                offsets.add(it.localToRoot(Offset.Zero).x / it.size.width)
            }
            true
        }
        onMain {
            activity.setContent {
                DisposableEffect(Unit) {
                    val observer = activity.window.decorView.viewTreeObserver
                    observer.addOnPreDrawListener(listener)
                    onDispose { if (observer.isAlive) observer.removeOnPreDrawListener(listener) }
                }
                val host: @Composable () -> Unit = {
                    val singlePane = tab == TopLevelDestination.SETTINGS
                    PageStackHost(
                        stack = nav.visiblePages(singlePane),
                        onPop = remember(singlePane) { nav.pageBackAction(singlePane) },
                        backdropColor = Color.Black,
                        useMiuixNavForDefault = miuix,
                        backgroundContent = { SideEffect { renderedTab = tab } },
                        pageContent = { detail ->
                            MountedPage(detail, Modifier.onGloballyPositioned { coordinates = it })
                        },
                    )
                }
                if (miuix) MiuixAppTheme(content = host) else AppTheme(content = host)
            }
        }
        await("initial home callback") { renderedTab == TopLevelDestination.HOME }
        onMain {
            tab = TopLevelDestination.SETTINGS
            nav.openFromTab(tab, page, useMasterDetail = false)
        }
        awaitPages(page)
        await("page entered") { offsets.isNotEmpty() && offsets.last() in -0.01f..0.01f }
        val dispatcher = onMain { activity.onBackPressedDispatcher }
        if (mode == PredictiveBackAnimationMode.PageSpecific) {
            onMain { dispatcher.onBackPressed() }
            awaitPages()
            assertNull(onMain { nav.selectedSettingsDetail })
            return
        }
        onMain {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(100f, 400f, 0.25f, BackEventCompat.EDGE_LEFT))
        }
        await("left edge preview") { offsets.last() > 0.2f }
        onMain {
            dispatcher.dispatchOnBackCancelled()
            assertSame(page, nav.selectedSettingsDetail)
        }
        await("cancelled preview") { offsets.last() in -0.01f..0.01f }
        onMain {
            dispatcher.dispatchOnBackStarted(BackEventCompat(400f, 400f, 0f, BackEventCompat.EDGE_RIGHT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(20f, 400f, 0.95f, BackEventCompat.EDGE_RIGHT))
        }
        await("right edge preview") { offsets.last() < -0.8f }
        val release = onMain {
            val index = offsets.lastIndex
            dispatcher.onBackPressed()
            index
        }
        awaitPages()
        assertNull(onMain { nav.selectedSettingsDetail })
        // The outgoing page must never return to the center between release and disposal.
        val exit = onMain { offsets.drop(release) }
        assertTrue("Page moved back on screen: $exit", exit.all { it <= exit.first() + 0.01f })
    }

    @Test fun closingLyricsDuringResizeReplacesTheRenderedStackAndBackReturnsToListening() {
        val nav = MainNavigationViewModel()
        val listening = AppPage.LastFm("account")
        val permissions = SettingsSearchAction.Navigate(SettingsNavigationTarget.PARSER_RULES)
        val track = LyricRepository.MediaInfo("Song", "Artist", "player", 120_000)
        val lyrics = AppPage.LyricsPlayback(null, LyricsPlaybackStart(track, emptyList()))
        nav.selectSettingsDetail(listening)
        nav.navigateSettingsDetail(permissions)
        nav.navigateSettingsDetail(permissions)
        nav.pushPage(lyrics, singlePaneSettings = false)
        var singlePane by mutableStateOf(false)
        onMain {
            activity.setContent {
                AppTheme {
                    PageStackHost(
                        stack = nav.visiblePages(singlePane),
                        onPop = { nav.popPage(singlePane) },
                        backdropColor = Color.Black,
                        backgroundContent = {},
                        pageContent = { MountedPage(it) },
                    )
                }
            }
        }
        awaitPages(lyrics)
        // Both changes land in one frame. The longer stack has no common prefix.
        onMain {
            singlePane = true
            nav.popPage(singlePane)
        }
        awaitPages(listening, AppPage.ParserRules)
        onMain { activity.onBackPressedDispatcher.onBackPressed() }
        awaitPages(listening)

        onMain { nav.navigateSettingsDetail(permissions) }
        awaitPages(listening, AppPage.ParserRules)
        // The reverse change must not truncate the old stack to [listening].
        onMain {
            nav.pushPage(lyrics, singlePane)
            singlePane = false
        }
        awaitPages(lyrics)
        onMain { singlePane = true }
        awaitPages(listening, AppPage.ParserRules, lyrics)
        onMain { activity.onBackPressedDispatcher.onBackPressed() }
        awaitPages(listening, AppPage.ParserRules)
    }

    @Test fun repeatedBackDuringPopReleasesTheOutgoingPageAndReturnsControlToTheParent() {
        var pages by mutableStateOf(listOf<AppPage>(AppPage.About, AppPage.Faq))
        var pops = 0
        var parentBacks = 0
        fun back() = activity.onBackPressedDispatcher.onBackPressed()
        onMain {
            activity.setContent {
                AppTheme {
                    BackHandler { parentBacks++ }
                    PageStackHost(
                        stack = pages,
                        onPop = {
                            pops++
                            pages = pages.dropLast(1)
                        },
                        backdropColor = Color.Black,
                        backgroundContent = {},
                        pageContent = { MountedPage(it) }
                    )
                    if (pages.isEmpty()) LaunchedEffect(Unit) {
                        withFrameNanos { }
                        back()
                    }
                }
            }
        }
        awaitPages(AppPage.About, AppPage.Faq)
        onMain {
            back()
            back()
        }
        awaitPages(AppPage.About)
        assertEquals(1, pops)
        onMain { back() }
        await("last pop and parent back") { mounted.isEmpty() && parentBacks == 1 }
        assertEquals(2, pops)
    }

    @Test fun railAndPagerSwitchesClearDetailsButResizingOnSettingsKeepsThem() {
        val nav = MainNavigationViewModel()
        nav.selectSettingsDetail(AppPage.About)
        var dualPane by mutableStateOf(false)
        lateinit var navigate: (TopLevelDestination) -> Unit
        lateinit var pager: PagerState
        var renderedTab: TopLevelDestination? = null
        var openDuringScroll = false
        val settings = TopLevelDestination.SETTINGS
        val home = TopLevelDestination.HOME
        onMain {
            activity.setContent {
                AppTheme {
                    val state = rememberPagerState(settings.ordinal) { TopLevelDestination.entries.size }
                    val singlePane = !dualPane && state.currentPage == settings.ordinal
                    val navigateTab = topLevelNavigation(state, nav, singlePane)
                    SideEffect {
                        pager = state
                        navigate = navigateTab
                        if (openDuringScroll && singlePane && state.settledPage != settings.ordinal) {
                            openDuringScroll = false
                            nav.openFromTab(settings, AppPage.About, dualPane)
                        }
                    }
                    PageStackHost(
                        stack = nav.visiblePages(singlePane),
                        onPop = { nav.popPage(singlePane) },
                        backdropColor = Color.Black,
                        backgroundContent = {
                            HorizontalPager(state = state) { index ->
                                if (index == state.settledPage) {
                                    SideEffect { renderedTab = TopLevelDestination.entries[index] }
                                }
                                Box(Modifier.fillMaxSize())
                            }
                        },
                        pageContent = { MountedPage(it) },
                    )
                }
            }
        }
        awaitPages(AppPage.About)
        onMain { dualPane = true }
        awaitPages()
        onMain { dualPane = false }
        awaitPages(AppPage.About)
        onMain {
            navigate(home)
            assertNull(nav.selectedSettingsDetail)
        }
        await("rail switch to home") { renderedTab == home && mounted.isEmpty() }
        onMain {
            openDuringScroll = true
            navigate(settings)
        }
        await("rail return to settings") { renderedTab == settings && !pager.isScrollInProgress }
        assertFalse("The test must open a detail before settlement", openDuringScroll)
        awaitPages(AppPage.About)
        onMain { nav.popPage(singlePaneSettings = true) }
        awaitPages()
        onMain {
            dualPane = true
            nav.selectSettingsDetail(AppPage.LastFm())
            nav.pushSettingsDetail(AppPage.ParserRules)
        }
        // A pager change can bypass the rail callback (swipe or glass bottom bar).
        onMain {
            assertTrue(nav.hasSettingsParent)
            pager.requestScrollToPage(home.ordinal)
        }
        await("pager switch to home") { renderedTab == home && nav.selectedSettingsDetail == null }
        onMain {
            dualPane = false
            pager.requestScrollToPage(settings.ordinal)
        }
        await("pager return to settings") { renderedTab == settings }
        assertFalse(onMain { nav.hasSettingsParent })
        awaitPages()
    }

    @Test fun materialDisposesAnInterruptedEditorExit() = editorExit(miuix = false)

    @Test fun miuixDisposesAnInterruptedExitWithoutPredictiveBack() = editorExit(miuix = true, mode = null)

    @Test fun miuixDisposesAnInterruptedExitWithConsistentBack() = editorExit(miuix = true)

    @Test fun miuixDisposesAnInterruptedExitWithPageSpecificBack() =
        editorExit(miuix = true, mode = PredictiveBackAnimationMode.PageSpecific)

    private fun editorExit(miuix: Boolean, mode: PredictiveBackAnimationMode? = PredictiveBackAnimationMode.Consistent) {
        prefs.edit().putBoolean(PREF_PREDICTIVE_BACK_ENABLED, mode != null)
            .putString(PREF_PREDICTIVE_BACK_ANIMATION_MODE, mode?.prefValue)
            .apply()
        val editor = ParserRuleEditorOverlay()
        editor.open(ParserRule("test.player"), isNewRule = true)
        val first = checkNotNull(editor.entry)
        first.draft.value = first.draft.value.copy(customName = "Draft")
        var showPage by mutableStateOf(true)
        var pageMounted = false
        var interrupted = false
        var releases = 0
        onMain {
            activity.setContent {
                // Observe the retained entry outside the removable page. Scrolling the list
                // also updates the bottom bar, so its visibility cannot identify an exit.
                val retained = editor.entry
                if (retained != null) {
                    DisposableEffect(retained) {
                        onDispose { releases++ }
                    }
                }
                if (showPage) {
                    val closingFirst = !editor.visible && retained === first
                    DisposableEffect(Unit) {
                        pageMounted = true
                        onDispose { pageMounted = false }
                    }
                    if (miuix) {
                        MiuixAppTheme { MiuixParserRuleScreen(inlineEditor = editor) }
                    } else {
                        AppTheme { ParserRuleScreen(inlineEditor = editor) }
                    }
                    SideEffect {
                        // Remove the whole page on the first closing frame, before the 400 ms exit ends.
                        if (closingFirst) {
                            interrupted = true
                            showPage = false
                        }
                    }
                }
            }
        }
        await("initial editor") { pageMounted }
        onMain { showPage = false }
        await("detach open editor") { !pageMounted }
        assertSame(first, editor.entry)
        assertEquals("Draft", editor.entry?.draft?.value?.customName)
        assertEquals(0, releases)
        onMain { showPage = true }
        await("restore open editor") { pageMounted }
        onMain { editor.close() }
        await("interrupted exit") { !pageMounted && releases > 0 }
        assertTrue(interrupted)
        assertNull(editor.entry)
        assertEquals(1, releases)

        // A later editor must also release its own draft exactly once after a normal exit.
        onMain {
            editor.open(ParserRule("another.player"), isNewRule = true)
            showPage = true
        }
        await("reopen editor") { pageMounted }
        onMain { editor.close() }
        await("normal exit") { editor.entry == null && releases > 1 }
        assertTrue(pageMounted)
        assertEquals(2, releases)
    }

    private fun awaitPages(vararg expected: AppPage) {
        await("pages ${expected.toList()}") { mounted == expected.toList() }
    }

    private fun await(step: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 9_000
        while (!onMain(condition)) {
            if (SystemClock.uptimeMillis() >= deadline) {
                throw AssertionError("Timeout during $step, mounted pages ${onMain { mounted.toList() }}")
            }
            SystemClock.sleep(25)
        }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return requireNotNull(result).getOrThrow()
    }
}
