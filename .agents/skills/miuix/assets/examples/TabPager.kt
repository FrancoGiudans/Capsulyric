package demo.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val mailboxTabs = listOf("Inbox", "Archive")

@Composable
internal fun TabPagerHost(
    inbox: List<String>,
    archive: List<String>,
    modifier: Modifier = Modifier,
    crossAxisEnabled: Boolean = true,
    navigationEnabled: Boolean = true,
    swipeEnabled: Boolean = true
) {
    val pagerState = rememberPagerState { mailboxTabs.size }
    val navigation = rememberTabNavigation(pagerState)
    val mode = if (crossAxisEnabled) {
        PagerInterceptionMode.CrossAxis
    } else {
        PagerInterceptionMode.Native
    }

    Column(
        modifier = modifier
    ) {
        TabRow(
            tabs = mailboxTabs,
            selectedTabIndex = navigation.selectedPage,
            onTabSelected = { index ->
                if (navigationEnabled) navigation.select(index)
            }
        )

        TabPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            mode = mode,
            swipeEnabled = navigationEnabled && swipeEnabled
        ) { page ->
            val messages = if (page == 0) inbox else archive
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical(),
                overscrollEffect = null
            ) {
                items(messages) { message ->
                    Text(
                        text = message,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                }
            }
        }
    }
}
