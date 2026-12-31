package demo.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.squircle.rememberSquircleShape
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun FloatingTabs(
    source: LayerBackdrop?,
    icons: List<ImageVector>,
    labels: List<String>,
    selected: Int,
    bottomInsets: WindowInsets?,
    onSelect: (Int) -> Unit
) {
    val colors = MiuixTheme.colorScheme
    val fill = colors.surfaceContainer
    val radius = FloatingToolbarDefaults.CornerRadius
    val effect = if (source != null) {
        val shape = rememberSquircleShape(remember(radius) { RoundedCornerShape(radius) })
        val stroke = if (colors.surface.luminance() < 0.5f) {
            EdgeStrokes.MiddleDark
        } else {
            EdgeStrokes.MiddleLight
        }
        val tint = remember(fill) { listOf(BlendColorEntry(fill.copy(alpha = 0.6f))) }
        Modifier
            .textureBlur(
                backdrop = source,
                shape = shape,
                blurRadius = 25f,
                colors = BlurDefaults.blurColors(blendColors = tint)
            )
            .edgeStroke(
                shape = shape,
                stroke = stroke
            )
    } else {
        Modifier
    }

    Box(
        modifier = Modifier.bottomBarPadding(
            insets = bottomInsets,
            floating = true
        )
    ) {
        FloatingNavigationBar(
            modifier = effect,
            color = if (source == null) fill else Color.Transparent,
            cornerRadius = radius,
            defaultWindowInsetsPadding = bottomInsets == null
        ) {
            labels.forEachIndexed { index, label ->
                FloatingNavigationBarItem(
                    selected = selected == index,
                    onClick = { onSelect(index) },
                    icon = icons[index],
                    label = label
                )
            }
        }
    }
}
