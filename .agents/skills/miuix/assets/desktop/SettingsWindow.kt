package demo.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.LocalMiuixWindowInfo
import top.yukonga.miuix.kmp.window.MiuixCaptionBar
import top.yukonga.miuix.kmp.window.MiuixWindow
import top.yukonga.miuix.kmp.window.MiuixWindowProperties
import top.yukonga.miuix.kmp.window.WindowDraggableArea
import top.yukonga.miuix.kmp.window.platform.linux.LinuxWindowBackend

@OptIn(ExperimentalComposeUiApi::class)
fun main() = application {
    val state = rememberWindowState(
        size = DpSize(
            width = 980.dp,
            height = 720.dp
        )
    )
    var value by remember { mutableStateOf(Settings()) }
    val systemCaption = System.getProperty("os.name").startsWith("Linux") &&
        LinuxWindowBackend.current == LinuxWindowBackend.FallbackSystem
    SettingsTheme(
        value = value
    ) {
        val surface = MiuixTheme.colorScheme.surface
        val dark = surface.luminance() < 0.5f
        MiuixWindow(
            onCloseRequest = ::exitApplication,
            state = state,
            title = "Settings",
            properties = MiuixWindowProperties.default(
                minSize = DpSize(
                    width = 320.dp,
                    height = 400.dp
                ),
                captionButtonIsDarkTheme = dark,
                backgroundIsDarkTheme = dark
            )
        ) {
            val height = LocalMiuixWindowInfo.current.captionBarHeight
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                if (!systemCaption && state.placement != WindowPlacement.Fullscreen &&
                    height > 0.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(height)
                            .background(surface)
                    ) {
                        WindowDraggableArea()
                        MiuixCaptionBar {
                            Text(
                                text = "Settings",
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 12.dp)
                            )
                        }
                    }
                }

                SettingsScreen(
                    value = value,
                    onChange = { edit -> value = edit(value) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}
