package demo.settings

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Add both shells to the same module. The caller owns the style preference and navigation stack.
enum class SettingsStyle { OS3, OS4 }

@Composable
fun DualStyle(
    value: Settings,
    onChange: (SettingsUpdate) -> Unit,
    style: SettingsStyle,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets? = null
) {
    SettingsTheme(
        value = value
    ) {
        SettingsHost(
            value = value,
            onChange = onChange,
            modifier = modifier,
            windowInsets = windowInsets
        ) {
            when (style) {
                SettingsStyle.OS3 -> Os3Shell()
                SettingsStyle.OS4 -> Os4Shell()
            }
        }
    }
}
