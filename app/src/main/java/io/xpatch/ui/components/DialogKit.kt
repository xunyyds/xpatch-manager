package io.xpatch.ui.components

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import io.xpatch.ui.theme.DialogMetrics
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

internal data class DialogAction(
    val label: String,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
internal fun XPatchDialog(
    onDismiss: () -> Unit,
    title: String,
    actions: List<DialogAction>,
    dismissible: Boolean = true,
    fixedContentHeight: Dp? = null,
    scrollableContent: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val configuration = LocalConfiguration.current
    val maxContentHeight = (configuration.screenHeightDp * DialogMetrics.MIUIX_FRACTION)
        .roundToInt().coerceAtLeast(DialogMetrics.MIUIX_MIN)
    val contentHeightModifier = if (fixedContentHeight != null) {
        Modifier.height(fixedContentHeight.coerceAtMost(maxContentHeight.dp))
    } else {
        Modifier.heightIn(max = maxContentHeight.dp)
    }
    val scrollModifier = if (scrollableContent) {
        Modifier.verticalScroll(rememberScrollState())
    } else {
        Modifier
    }
    WindowDialog(
        show = true,
        onDismissRequest = { if (dismissible) onDismiss() },
        title = title,
    ) {
        Column {
            Column(contentHeightModifier.then(scrollModifier)) {
                content()
            }
            if (actions.isNotEmpty()) {
                Spacer(Modifier.height(Space.l))
                val confirmIndex = actions.indexOfLast { !it.destructive }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (actions.size == 2) {
                        Arrangement.spacedBy(Space.m)
                    } else {
                        Arrangement.spacedBy(Space.s, Alignment.End)
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions.forEachIndexed { index, action ->
                        val colors = when {
                            action.destructive -> ButtonDefaults.textButtonColors(
                                textColor = MiuixTheme.colorScheme.error,
                            )

                            index == confirmIndex && index == actions.lastIndex ->
                                ButtonDefaults.textButtonColorsPrimary()

                            else -> ButtonDefaults.textButtonColors()
                        }
                        TextButton(
                            text = action.label,
                            onClick = action.onClick,
                            enabled = action.enabled,
                            colors = colors,
                            modifier = if (actions.size == 2) Modifier.weight(1f) else Modifier,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun XpDiagnosticDialog(
    title: String,
    summary: String,
    onDismiss: () -> Unit,
    code: String? = null,
    technicalDetail: String? = null,
    onCopied: (() -> Unit)? = null,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    val copyPayload = buildString {
        if (!code.isNullOrBlank()) append(code).append(" ")
        append(title)
        if (summary.isNotBlank()) append("\n").append(summary)
        if (!technicalDetail.isNullOrBlank()) append("\n\n").append(technicalDetail)
    }

    XPatchDialog(
        onDismiss = onDismiss,
        title = title,
        actions = buildList {
            if (!technicalDetail.isNullOrBlank() || !code.isNullOrBlank()) {
                add(
                    DialogAction(stringResource(R.string.dialog_copy_diagnostic)) {
                        scope.launch {
                            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", copyPayload)))
                            onCopied?.invoke()
                        }
                    },
                )
            }
            add(DialogAction(stringResource(R.string.dialog_close), onClick = onDismiss))
        },
    ) {
        if (!code.isNullOrBlank()) {
            XpTag(
                text = code,
                color = MiuixTheme.colorScheme.error,
                container = MiuixTheme.colorScheme.errorContainer,
            )
            Spacer(Modifier.height(Space.s))
        }
        Text(
            text = summary,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
        )
        if (!technicalDetail.isNullOrBlank()) {
            Spacer(Modifier.height(Space.m))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(xpShape(Radius.tag))
                    .clickable { expanded = !expanded }
                    .padding(vertical = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (expanded) stringResource(R.string.dialog_collapse_details) else stringResource(R.string.dialog_view_details),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(IconSize.small),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Space.xs)
                        .clip(xpShape(Radius.control))
                        .background(MiuixTheme.colorScheme.surfaceContainerHighest)
                        .padding(Space.m),
                ) {
                    Text(
                        text = technicalDetail,
                        style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}
