package io.xpatch.ui.components
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import io.xpatch.data.UserDirectory
import io.xpatch.data.XpUser
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.Space
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
internal fun userTargetText(selected: Set<Int>): String {
    if (selected.isEmpty()) return UserDirectory.labelOf(UserDirectory.currentUserId())
    return selected.sorted().joinToString("、") { UserDirectory.labelOf(it) }
}

@Composable
internal fun UserTabs(
    users: List<XpUser>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (users.size <= 1) return
    val index = users.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    SegmentedControl(
        options = users.map { "${it.label}（${it.id}）" },
        selectedIndex = index,
        modifier = modifier.fillMaxWidth(),
        onSelect = { users.getOrNull(it)?.let { user -> onSelect(user.id) } },
    )
}

@Composable
internal fun UserTargetRows(
    users: List<XpUser>,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
) {
    val current = UserDirectory.currentUserId()
    users.forEach { user ->
        val checked = user.id in selected
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onToggle(user.id) }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    user.label,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(
                    user.subtitle,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (checked) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(IconSize.medium),
                )
            }
            if (user.id == current) {
                Text(
                        stringResource(R.string.user_picker_current),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
            }
        }
    }
}

@Composable
internal fun UserTargetDialog(
    users: List<XpUser>,
    selected: Set<Int>,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    var working by remember(selected) { mutableStateOf(selected) }
    val current = UserDirectory.currentUserId()
    val needsManager = working.any { it != current }
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.user_picker_install_to),
        actions = listOf(
            DialogAction(stringResource(R.string.user_picker_cancel)) { onDismiss() },
            DialogAction(stringResource(R.string.sheet_done)) { onConfirm(working) },
        ),
    ) {
        Column {
            UserTargetRows(users, working) { id ->
                working = if (id in working && working.size > 1) working - id else working + id
            }
            if (needsManager) {
                Spacer(Modifier.height(Space.s))
                Text(
                        stringResource(R.string.user_picker_install_manager_note),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
            }
        }
    }
}