package demo.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavController
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.theme.MiuixTheme

enum class NotesTab(
    val id: String
) {
    All("all"),
    Favorites("favorites")
}

@Serializable
private sealed interface NotesRoute : NavKey {
    @Serializable
    data object ListPage : NotesRoute
}

private object Note {
    @Serializable
    data class Detail(
        val id: Long
    ) : NotesRoute
}

private object Attachment {
    @Serializable
    data class Detail(
        val id: Long
    ) : NotesRoute
}

@Composable
fun NotesHost(
    fullScreen: Boolean,
    modifier: Modifier = Modifier,
    tab: NotesTab = NotesTab.All
) {
    val allNotes = rememberNavController<NotesRoute>(NotesRoute.ListPage)
    val favorites = rememberNavController<NotesRoute>(NotesRoute.ListPage)
    val nav = when (tab) {
        NotesTab.All -> allNotes
        NotesTab.Favorites -> favorites
    }
    val pages = rememberSaveableStateHolder()
    val radius = if (fullScreen) rememberNavSystemCornerRadius() else 0.dp
    val effects = remember(radius) { NavDisplayEffects(cornerClipRadius = radius) }
    val swipe = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
        NavSwipeDirection.RightToLeft
    } else {
        NavSwipeDirection.LeftToRight
    }

    pages.SaveableStateProvider(
        key = tab.id
    ) {
        // Each tab holds one note. Reset on open even if the previous note is still exiting.
        var expanded by rememberSaveable { mutableStateOf(false) }
        NavDisplay(
            navController = nav,
            modifier = if (fullScreen) modifier else modifier.clipToBounds(),
            effects = effects
        ) {
            entry<NotesRoute.ListPage> {
                NotePage {
                    TextButton(
                        text = "Open note 42",
                        onClick = {
                            if (nav.backStack.last() == NotesRoute.ListPage) {
                                expanded = false
                                nav.push(Note.Detail(42L))
                            }
                        }
                    )
                }
            }

            // Both Detail(42) routes stringify alike. Include the type in the saved state key.
            entry<Note.Detail>(
                contentKey = { "note:${it.id}" },
                swipeDismiss = swipe
            ) { note ->
                NotePage {
                    // Check the top entry on click, even while this page exits.
                    TextButton(
                        text = if (expanded) "Hide attachments" else "Show attachments",
                        onClick = {
                            if (nav.backStack.last() == note) {
                                expanded = !expanded
                            }
                        }
                    )

                    if (expanded) {
                        TextButton(
                            text = "Open attachment 42",
                            onClick = {
                                if (nav.backStack.last() == note) {
                                    nav.push(Attachment.Detail(42L))
                                }
                            }
                        )
                    }

                    TextButton(
                        text = "Back to list from note ${note.id}",
                        onClick = {
                            if (nav.backStack.last() == note) {
                                nav.pop()
                            }
                        }
                    )
                }
            }

            entry<Attachment.Detail>(
                contentKey = { "attachment:${it.id}" },
                swipeDismiss = swipe
            ) { attachment ->
                NotePage {
                    TextButton(
                        text = "Back to note from attachment ${attachment.id}",
                        onClick = {
                            if (nav.backStack.last() == attachment) {
                                nav.pop()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotePage(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        content()
    }
}
