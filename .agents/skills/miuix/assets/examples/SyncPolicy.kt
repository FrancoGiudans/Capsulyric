package demo.settings

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference

private val syncOptions = listOf(true, false)

private fun syncLabel(wifiOnly: Boolean) = if (wifiOnly) "Wi-Fi only" else "All networks"

@Composable
internal fun SyncPolicy(
    wifiOnly: Boolean,
    onClick: () -> Unit,
    holdDownState: Boolean,
    modifier: Modifier = Modifier
) {
    ArrowPreference(
        modifier = modifier,
        title = Choice.Sync.title,
        summary = syncLabel(wifiOnly),
        holdDownState = holdDownState,
        onClick = onClick
    )
}

@Composable
internal fun SyncOptions(
    wifiOnly: Boolean,
    focus: DialogFocus,
    show: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Boolean) -> Unit
) {
    GlassCard(
        modifier = Modifier.selectableGroup()
    ) {
        focus.Panel(
            show = show,
            onDismiss = onDismiss,
            initial = if (wifiOnly) focus.first else focus.last
        ) {
            for (wifi in syncOptions) {
                val checked = wifiOnly == wifi
                RadioButtonPreference(
                    modifier = Modifier
                        .focusRequester(if (wifi) focus.first else focus.last)
                        .semantics { selected = checked },
                    title = syncLabel(wifi),
                    summary = if (wifi) null else "May use mobile data",
                    selected = checked,
                    enabled = show,
                    onClick = { onSelect(wifi) }
                )
            }
        }
    }
}
