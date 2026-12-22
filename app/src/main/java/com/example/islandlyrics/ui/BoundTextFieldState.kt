package com.example.islandlyrics.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/** Keep selection and IME composition intact when the owner echoes an edit. */
@Composable
internal fun rememberBoundTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    // Avoid saving a second copy of the draft (which may contain credentials).
    val state = remember { TextFieldState(value) }
    val currentValue by rememberUpdatedState(value)
    val onEdit by rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        var previousValue = value
        var lastEdit = value
        snapshotFlow { currentValue to state.text.toString() }.collect { (external, text) ->
            // A delayed echo of the last edit must not overwrite a newer keystroke.
            if (external != previousValue && external != lastEdit) {
                if (external != text) state.setTextAndPlaceCursorAtEnd(external)
                lastEdit = external
            } else if (text != lastEdit) {
                lastEdit = text
                onEdit(text)
            }
            previousValue = external
        }
    }
    return state
}
