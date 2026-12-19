package io.xpatch.ui.components

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.ListMetrics
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class PatchProgress(
    val running: Boolean,
    val progress: Int,
    val logs: List<String>,
    val title: String,
)

@Composable
internal fun PatchProgressDialog(
    state: PatchProgress,
    failed: String?,
    resultPath: String?,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    onCopyLog: () -> Unit,
) {
    val done = !state.running
    val surface = MiuixTheme.colorScheme.surfaceContainer
    val onSurface = MiuixTheme.colorScheme.onSurface
    val secondary = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val primary = MiuixTheme.colorScheme.primary
    val error = MiuixTheme.colorScheme.error
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    Dialog(
        onDismissRequest = { if (done) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = done,
            dismissOnClickOutside = done,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.xl)
                .clip(xpShape(Radius.dialog))
                .background(surface)
                .padding(PagePad.content),
        ) {
            PatchHeader(state, done, failed, onSurface, secondary, primary)
            Spacer(Modifier.height(Space.s))
            LinearProgressIndicator(
                progress = { state.progress.coerceIn(0, 100) / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ListMetrics.progressBarHeight)
                    .clip(xpShape(ListMetrics.progressBarHeight / 2)),
                colors = ProgressIndicatorDefaults.progressIndicatorColors(
                    foregroundColor = if (failed != null) error else primary,
                    backgroundColor = secondary.copy(alpha = Alpha.track),
                ),
            )
            Spacer(Modifier.height(Space.m))
            LiveLogs(state.logs, secondary, primary)
            if (done) {
                Spacer(Modifier.height(Space.m))
                if (failed == null) {
                    if (!resultPath.isNullOrBlank()) {
                        Text(
                            resultPath,
                            style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                            color = secondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(xpShape(Radius.control))
                                .background(secondary.copy(alpha = Alpha.subtleSurface))
                                .clickable {
                                    scope.launch {
                                        clipboard.setClipEntry(
                                            ClipEntry(ClipData.newPlainText("XPatch", resultPath)),
                                        )
                                    }
                                }
                                .padding(horizontal = Space.m, vertical = Space.s),
                        )
                        Spacer(Modifier.height(Space.s))
                    }
                    ResultActions(
                        primary = primary,
                        onExport = onExport,
                        onShare = onShare,
                        onInstall = onInstall,
                        onCopyLog = onCopyLog,
                    )
                } else {
                    Text(
                        failed,
                        style = MiuixTheme.textStyles.footnote1,
                        color = error,
                    )
                    Spacer(Modifier.height(Space.s))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        ActionLabel(stringResource(R.string.patch_copy_log), primary, onClick = onCopyLog)
                        Spacer(Modifier.width(Space.m))
                        ActionLabel(stringResource(R.string.dialog_know_it), primary, onClick = onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun PatchHeader(
    state: PatchProgress,
    done: Boolean,
    failed: String?,
    onSurface: Color,
    secondary: Color,
    primary: Color,
) {
    var startedAt by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.running) {
        if (state.running) {
            startedAt = System.currentTimeMillis()
            while (true) {
                elapsed = System.currentTimeMillis() - startedAt
                delay(200)
            }
        }
    }
    val header = when {
        failed != null -> stringResource(R.string.patch_failed)
        done -> stringResource(R.string.patch_done)
        else -> state.title
    }
    val accent = if (failed != null) MiuixTheme.colorScheme.error else primary
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            header,
            style = MiuixTheme.textStyles.headline2,
            fontWeight = FontWeight.Medium,
            color = onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            formatElapsed(elapsed),
            style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
            color = secondary,
        )
        Spacer(Modifier.width(Space.s))
        Text(
            state.progress.coerceIn(0, 100).toString() + "%",
            style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
    }
}

@Composable
private fun LiveLogs(
    logs: List<String>,
    secondary: Color,
    primary: Color,
) {
    val listState = rememberLazyListState()
    var autoFollow by remember { mutableStateOf(true) }

    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount == 0 || last >= info.totalItemsCount - 1
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to atBottom }
            .distinctUntilChanged()
            .collect { (scrolling, bottom) ->
                if (scrolling && !bottom) autoFollow = false
            }
    }

    LaunchedEffect(atBottom) {
        if (atBottom) autoFollow = true
    }

    LaunchedEffect(logs.size, autoFollow) {
        if (autoFollow && logs.isNotEmpty()) {
            listState.scrollToItem(logs.lastIndex)
        }
    }

    val maxHeight = (LocalConfiguration.current.screenHeightDp * ListMetrics.logMaxHeightFraction)
        .roundToInt()
        .dp

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ListMetrics.logMinHeight, max = maxHeight)
            .clip(xpShape(Radius.control))
            .background(secondary.copy(alpha = Alpha.subtleSurface)),
        contentPadding = PaddingValues(horizontal = Space.m, vertical = Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        itemsIndexed(logs) { index, line ->
            val fresh = index == logs.lastIndex
            Text(
                line,
                style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                color = if (fresh) primary else secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ResultActions(
    primary: Color,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onInstall: () -> Unit,
    onCopyLog: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.s, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionLabel(stringResource(R.string.patch_copy_log), primary, onClick = onCopyLog)
        ActionLabel(stringResource(R.string.patch_export), primary, onClick = onExport)
        ActionLabel(stringResource(R.string.patch_share), primary, onClick = onShare)
        XpCompactButton(text = stringResource(R.string.dialog_install), onClick = onInstall)
    }
}

@Composable
private fun ActionLabel(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    MiuixTextButton(
        text,
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            textColor = color,
        ),
        textStyle = MiuixTheme.textStyles.footnote1,
        insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
    )
}

private fun formatElapsed(ms: Long): String {
    val total = ms / 1000
    val m = total / 60
    val s = total % 60
    return if (m > 0) stringResource(R.string.patch_elapsed_min_sec, m, s) else stringResource(R.string.patch_elapsed_sec, s)
}
