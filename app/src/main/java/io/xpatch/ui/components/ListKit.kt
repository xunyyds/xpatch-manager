package io.xpatch.ui.components
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.style.TextOverflow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.theme.MiuixTheme
data class SortOption(val id: String, val label: String)

@Composable
fun SortMenu(
    options: List<SortOption>,
    selectedId: String,
    reversed: Boolean,
    onSelect: (String) -> Unit,
    onReverse: () -> Unit,
    modifier: Modifier = Modifier,
    extra: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    trigger: @Composable (open: () -> Unit) -> Unit,
) {
    val glassMenu = rememberGlassMenuController()
    var menuBounds by remember { mutableStateOf(Rect.Zero) }
    Box(modifier.glassMenuAnchor { menuBounds = it }) {
        trigger {
            glassMenu.show(menuBounds) {
                options.forEach { option ->
                    val active = option.id == selectedId
                    GlassPopupItem(
                        text = if (active) {
                            option.label + " " + (if (reversed) "↓" else "↑")
                        } else {
                            option.label
                        },
                        selected = active,
                        onClick = {
                            glassMenu.dismiss()
                            if (active) onReverse() else onSelect(option.id)
                        },
                    )
                }
                if (extra != null) {
                    extra { glassMenu.dismiss() }
                }
            }
        }
    }
}

@Composable
fun TrailingText(text: String) {

        Text(
            text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

}
