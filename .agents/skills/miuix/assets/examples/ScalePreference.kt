package demo.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val scaleRange = 80..110
private val sliderRange = scaleRange.first.toFloat()..scaleRange.last.toFloat()

internal enum class Choice(
    val title: String
) {
    Scale("Page zoom"),
    Sync("Auto-sync")
}

// Wrap the page inside Scaffold. The dialog and draft outlive both lazy rows.
@Composable
fun ChoiceRows(
    percent: Int,
    wifiOnly: Boolean,
    page: Backdrop?,
    onScaleChange: (Int) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    fallback: FocusRequester? = null,
    content: @Composable (scale: @Composable () -> Unit, sync: @Composable () -> Unit) -> Unit
) {
    var preview by remember(percent) { mutableIntStateOf(percent) }
    val draft = rememberTextFieldState()
    val scaleFocus = remember(fallback) { DialogFocus(fallback) }
    val syncFocus = remember(fallback) { DialogFocus(fallback) }
    var choice by rememberSaveable { mutableStateOf(Choice.Scale) }
    var show by rememberSaveable { mutableStateOf(false) }
    // Keep content and focus through exit before allowing another dialog to open.
    var closing by remember { mutableStateOf(false) }
    val focus = when (choice) {
        Choice.Scale -> scaleFocus
        Choice.Sync -> syncFocus
    }
    val dismiss = {
        closing = true
        show = false
    }

    fun open(row: Choice) {
        if (show || closing) {
            return
        }
        if (row == Choice.Scale) {
            draft.setTextAndPlaceCursorAtEnd(percent.toString())
        }
        choice = row
        show = true
    }

    Box(
        modifier = modifier.then(focus.background)
    ) {
        content(
            {
                SliderPreference(
                    modifier = scaleFocus.triggerModifier(),
                    title = Choice.Scale.title,
                    value = preview.toFloat(),
                    valueText = "$preview%",
                    valueRange = sliderRange,
                    steps = scaleRange.last - scaleRange.first - 1,
                    onValueChange = { preview = it.roundToInt() },
                    // Commit the last preview even if dragging was interrupted.
                    onValueChangeFinished = {
                        if (preview != percent) {
                            onScaleChange(preview)
                        }
                    },
                    onClick = { open(Choice.Scale) },
                    holdDownState = show && choice == Choice.Scale
                )
            },
            {
                SyncPolicy(
                    wifiOnly = wifiOnly,
                    modifier = syncFocus.triggerModifier(),
                    onClick = { open(Choice.Sync) },
                    holdDownState = show && choice == Choice.Sync
                )
            }
        )
    }

    GlassDialog(
        show = show,
        backdrop = page,
        title = choice.title,
        onDismissRequest = dismiss,
        onDismissFinished = {
            closing = false
            focus.restore()
        }
    ) {
        when (choice) {
            Choice.Scale -> ScaleInput(
                draft = draft,
                focus = focus,
                show = show,
                onDismiss = dismiss
            ) { next ->
                if (show) {
                    dismiss()
                    if (next != percent) {
                        onScaleChange(next)
                    }
                }
            }
            Choice.Sync -> SyncOptions(
                wifiOnly = wifiOnly,
                focus = focus,
                show = show,
                onDismiss = dismiss
            ) { next ->
                if (show) {
                    dismiss()
                    if (next != wifiOnly) {
                        onWifiOnlyChange(next)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScaleInput(
    draft: TextFieldState,
    focus: DialogFocus,
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val next = draft.text.toString().toIntOrNull()?.takeIf { it in scaleRange }
    focus.Panel(
        show = show,
        onDismiss = onDismiss,
        lastEnabled = next != null
    ) {
        GlassTextField(
            state = draft,
            readOnly = !show,
            modifier = Modifier.focusRequester(focus.first),
            label = "Whole percent (${scaleRange.first}–${scaleRange.last})",
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassDialogButton(
                onClick = onDismiss,
                enabled = show,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus.cancel)
            ) {
                Text(
                    text = "Cancel",
                    style = MiuixTheme.textStyles.button
                )
            }

            GlassDialogButton(
                onClick = {
                    if (next != null) {
                        onConfirm(next)
                    }
                },
                enabled = show && next != null,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus.last),
                role = GlassDialogButtonRole.Primary
            ) {
                Text(
                    text = "Apply",
                    style = MiuixTheme.textStyles.button
                )
            }
        }
    }
}
