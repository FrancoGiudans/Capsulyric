package com.example.islandlyrics.ui.miuix

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun MiuixSecureTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val colors = TextFieldDefaults.textFieldColors()
    val radius = TextFieldDefaults.CornerRadius
    val margin = TextFieldDefaults.InsideMargin
    BasicSecureTextField(
        state = state,
        modifier = modifier,
        enabled = enabled,
        interactionSource = interactions,
        textObfuscationMode = TextObfuscationMode.Hidden,
        textStyle = MiuixTheme.textStyles.main.copy(color = LocalContentColor.current),
        cursorBrush = SolidColor(colors.borderColor),
        decorator = { innerTextField ->
            Column(
                Modifier.fillMaxWidth()
                    .squircleBackground(color = colors.backgroundColor, cornerRadius = radius)
                    .squircleBorder(
                        width = 2.dp,
                        color = if (focused) colors.borderColor else Color.Transparent,
                        cornerRadius = radius,
                    )
                    .padding(margin.width, margin.height)
            ) {
                Text(label, style = MiuixTheme.textStyles.footnote1, color = colors.labelColor)
                innerTextField()
            }
        },
    )
}
