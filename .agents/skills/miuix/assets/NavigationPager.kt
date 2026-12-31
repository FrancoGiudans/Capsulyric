package demo.settings

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Composable
internal fun rememberTabNavigation(state: PagerState): TabNavigation {
    val scope = rememberCoroutineScope()
    return remember(state, scope) { TabNavigation(state, scope) }
}

internal class TabNavigation(
    val state: PagerState,
    private val scope: CoroutineScope
) {
    private var motion: Job? = null
    private var tapped by mutableStateOf<Int?>(null)

    // Taps move the indicator immediately. A drag takes over when it cancels the motion.
    val selectedPage: Int get() = tapped ?: state.currentPage

    fun select(index: Int, animate: Boolean = true) {
        // A fling can still be heading away from the highlighted tab.
        if (index == tapped) return
        if (!state.isScrollInProgress && index == selectedPage) return
        motion?.cancel()
        tapped = index
        val job = scope.launch {
            if (animate) state.springAnimateToPage(index) else state.scrollToPage(index)
        }
        motion = job
        job.invokeOnCompletion {
            if (motion === job) {
                tapped = null
                motion = null
            }
        }
    }
}

@Composable
internal fun TabPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    mode: PagerInterceptionMode = PagerInterceptionMode.CrossAxis,
    swipeEnabled: Boolean = true,
    pageContent: @Composable PagerScope.(Int) -> Unit
) {
    val flingBehavior = PagerDefaults.flingBehavior(
        state = state,
        snapAnimationSpec = PagerNavigationSpringSpec
    )

    // Keep the nearest page if a gesture change interrupts snapping.
    LaunchedEffect(state, mode, swipeEnabled) {
        if (state.pageCount > 0 &&
            (state.isScrollInProgress || state.currentPageOffsetFraction != 0f)
        ) {
            state.requestScrollToPage(state.currentPage)
        }
    }

    HorizontalPager(
        state = state,
        modifier = modifier.pagerGestureOverride(
            pagerState = state,
            flingBehavior = flingBehavior,
            mode = mode,
            enabled = swipeEnabled
        ),
        userScrollEnabled = swipeEnabled && mode == PagerInterceptionMode.Native,
        pageNestedScrollConnection = if (mode == PagerInterceptionMode.CrossAxis) {
            PagerGestureNestedScrollConnection
        } else {
            PagerDefaults.pageNestedScrollConnection(
                state = state,
                orientation = Orientation.Horizontal
            )
        },
        flingBehavior = flingBehavior,
        beyondViewportPageCount = 1,
        pageContent = pageContent
    )
}
