package io.xpatch.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.xpatch.R
import io.xpatch.data.CrashCatalog
import io.xpatch.data.CrashReport
import io.xpatch.data.RuntimeLogStore
import io.xpatch.ui.components.BottomSheet
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.ExpandChevron
import io.xpatch.ui.components.ExpandCollapse
import io.xpatch.ui.components.LocalSheetDismiss
import io.xpatch.ui.components.SegmentedControl
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.format.readableSize
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.ShapeTokens
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import java.io.File
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun FilterPanel(
    state: LogsState,
    apps: List<LogAppFilter>,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
) {
    var appPickerOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val layerLabels = LogLayer.entries.map { stringResource(it.labelRes) }
    val viewLabels = LogViewMode.entries.map { stringResource(it.labelRes) }
    val groupOrderShorts = GroupOrder.entries.map { stringResource(it.shortRes) }
    val timeOrderLabels = TimeOrder.entries.map { stringResource(it.labelRes) }
    BottomSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.logspanel_filter_sort_title),
        onReset = onReset,
    ) {
        PanelRow(stringResource(R.string.logspanel_layer)) {
            SegmentedControl(
                options = layerLabels,
                selectedIndex = LogLayer.entries.indexOf(state.layer),
                modifier = Modifier.fillMaxWidth(),
            ) { index -> state.layer = LogLayer.entries[index] }
        }
        PanelRow(stringResource(R.string.logspanel_view)) {
            SegmentedControl(
                options = viewLabels,
                selectedIndex = LogViewMode.entries.indexOf(state.view),
                modifier = Modifier.fillMaxWidth(),
            ) { index -> state.view = LogViewMode.entries[index] }
        }
        PanelRow(stringResource(R.string.logspanel_group_order)) {
            SegmentedControl(
                options = groupOrderShorts,
                selectedIndex = GroupOrder.entries.indexOf(state.groupOrder),
                modifier = Modifier.fillMaxWidth(),
            ) { index -> state.groupOrder = GroupOrder.entries[index] }
        }
        PanelRow(stringResource(R.string.logspanel_time_order)) {
            SegmentedControl(
                options = timeOrderLabels,
                selectedIndex = TimeOrder.entries.indexOf(state.timeOrder),
                modifier = Modifier.fillMaxWidth(),
            ) { index -> state.timeOrder = TimeOrder.entries[index] }
        }
        PanelRow(stringResource(R.string.logspanel_app)) {
            Row(
                Modifier.heightIn(min = ControlHeight.min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    appChipText(context, state.apps, apps),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Space.s))
                XpCompactButton(
                    text = stringResource(R.string.logspanel_select),
                    onClick = { appPickerOpen = true },
                )
            }
        }
    }
    if (appPickerOpen) {
        AppFilterDialog(
            apps = apps,
            selected = state.apps,
            onConfirm = {
                state.apps = it
                appPickerOpen = false
            },
            onDismiss = { appPickerOpen = false },
        )
    }
}

@Composable
private fun PanelRow(label: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(vertical = Space.s)) {
        Text(
            label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(bottom = Space.s),
        )
        content()
    }
}

@Composable
internal fun AppFilterDialog(
    apps: List<LogAppFilter>,
    selected: Set<String>,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf(selected) }
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.logspanel_filter_by_app),
        actions = listOf(
            DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss),
            DialogAction(stringResource(R.string.logspanel_app), onClick = { onConfirm(draft) }),
        ),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            MiuixTextButton(
                text = stringResource(R.string.logspanel_all_apps),
                onClick = { draft = emptySet() },
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
            )
            MiuixTextButton(
                text = stringResource(R.string.settings_backup_select_all),
                onClick = { draft = apps.map { it.target }.toSet() },
                enabled = apps.isNotEmpty(),
                textStyle = MiuixTheme.textStyles.footnote1,
                insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
            )
        }
        Spacer(Modifier.height(Space.xs))
        apps.forEach { app ->
            val checked = draft.isEmpty() || app.target in draft
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = ControlHeight.min)
                    .clip(ShapeTokens.control)
                    .background(
                        if (checked) {
                            MiuixTheme.colorScheme.primaryContainer.copy(alpha = Alpha.containerSoft)
                        } else {
                            Color.Transparent
                        },
                    )
                    .toggleable(
                        value = checked,
                        onValueChange = {
                            val base = if (draft.isEmpty()) apps.map { it.target }.toSet() else draft
                            draft = if (checked) base - app.target else base + app.target
                        },
                    )
                    .padding(vertical = Space.s, horizontal = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(IconSize.medium)
                        .clip(ShapeTokens.tag)
                        .background(
                            if (checked) MiuixTheme.colorScheme.primary
                            else MiuixTheme.colorScheme.surfaceContainerHighest,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(IconSize.small),
                            tint = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
                Spacer(Modifier.width(Space.s))
                Column(Modifier.weight(1f)) {
                    Text(
                        app.label,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        app.target,
                        style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.width(Space.s))
                Text(
                    countText(app.count),
                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (apps.isEmpty()) {
            Text(
                stringResource(R.string.logspanel_no_app_logs),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(vertical = Space.m),
            )
        }
    }
}

@Composable
internal fun ClearConfirmDialog(
    scope: ClearScope,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.logs_clear_crash),
        actions = listOf(
            DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss),
            DialogAction(stringResource(R.string.logspanel_clear_action), destructive = true, onClick = onConfirm),
        ),
    ) {
        scope.lines.forEachIndexed { index, line ->
            val warning = index == scope.lines.lastIndex
            if (warning) {
                Text(
                    line,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Space.xs)
                        .clip(xpShape(Radius.control))
                        .background(MiuixTheme.colorScheme.errorContainer.copy(alpha = Alpha.containerSoft))
                        .padding(horizontal = Space.m, vertical = Space.s),
                )
            } else {
                Text(
                    "· " + line,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(bottom = Space.s),
                )
            }
        }
    }
}

@Composable
internal fun ClearResultDialog(result: ClearOutcome, onDismiss: () -> Unit) {
    XPatchDialog(
        onDismiss = onDismiss,
        title = result.title,
        actions = listOf(DialogAction(stringResource(R.string.dialog_know_it), onClick = onDismiss)),
    ) {
        Text(
            result.message,
            style = MiuixTheme.textStyles.footnote1,
            color = if (result.ok) MiuixTheme.colorScheme.onSurface
            else MiuixTheme.colorScheme.error,
        )
    }
}

internal fun buildExportOptions(
    context: Context,
    tab: LogsTab,
    matched: Int,
    ordered: List<RuntimeLogStore.Entry>,
    totalLoaded: Int,
    loadedEntries: List<RuntimeLogStore.Entry>,
    filteredCrashes: List<CrashReport>,
    allCrashes: List<CrashReport>,
    store: RuntimeLogStore,
    crashArchive: suspend (List<CrashReport>, String) -> File,
    fullExport: (suspend (write: (String) -> Unit) -> Unit)? = null,
): List<LogExportOption> {
    val stamp = System.currentTimeMillis()
    return if (tab == LogsTab.Runtime) {
        listOfNotNull(
            LogExportOption(
                label = context.getString(R.string.logspanel_export_filtered),
                fileName = "xpatch-runtime-filtered-$stamp.zip",
                stream = { write -> store.exportTo(ordered) { write(it) } },
                hasContent = matched > 0,
            ),
            LogExportOption(
                label = context.getString(R.string.logspanel_export_loaded),
                fileName = "xpatch-runtime-loaded-$stamp.zip",
                stream = { write -> store.exportTo(loadedEntries) { write(it) } },
                hasContent = totalLoaded > 0,
            ),
            fullExport?.let { stream ->
                LogExportOption(
                    label = context.getString(R.string.logspanel_export_all_logs),
                    fileName = "xpatch-runtime-all-$stamp.zip",
                    hasContent = true,
                    stream = stream,
                )
            },
        )
    } else {
        val filteredName = "xpatch-crash-filtered-$stamp.zip"
        val allName = "xpatch-crash-all-$stamp.zip"
        listOf(
            LogExportOption(
                label = context.getString(R.string.logspanel_export_filtered),
                fileName = filteredName,
                hasContent = filteredCrashes.isNotEmpty(),
                archive = { crashArchive(filteredCrashes, filteredName) },
            ),
            LogExportOption(
                label = context.getString(R.string.logspanel_export_all_crashes),
                fileName = allName,
                hasContent = allCrashes.isNotEmpty(),
                archive = { crashArchive(allCrashes, allName) },
            ),
        )
    }
}

internal data class ClearScope(
    val lines: List<String>,
)

internal fun clearScope(context: Context, usage: CrashCatalog.Usage): ClearScope = ClearScope(
    listOf(
        context.getString(R.string.logspanel_clear_scope_summary, countText(usage.count), countText(usage.ownCount), countText(usage.hostCount)),
        context.getString(R.string.logs_private_dir_needs_shizuku),
        context.getString(R.string.logspanel_clear_scope_irreversible_note),
    ),
)

internal fun appChipText(context: Context, selected: Set<String>, apps: List<LogAppFilter>): String = when {
    selected.isEmpty() -> context.getString(R.string.logspanel_all_apps)
    selected.size == 1 -> {
        val target = selected.first()
        apps.firstOrNull { it.target == target }?.label ?: target
    }

    else -> context.getString(R.string.logspanel_apps_count, countText(selected.size))
}

internal data class ClearRuntimeGroup(
    val target: String,
    val label: String,
    val files: List<RuntimeLogStore.LogFileInfo>,
) {
    val bytes: Long get() = files.sumOf { it.size }
    val moduleCount: Int get() = files.map { it.module }.distinct().size
}

@Composable
internal fun ClearLogsSheet(
    groups: List<ClearRuntimeGroup>,
    ownCrashCount: Int,
    ownCrashBytes: Long,
    hostCrashCount: Int,
    hostCrashBytes: Long,
    onDismiss: () -> Unit,
    onConfirm: (targets: Set<String>, clearOwn: Boolean, clearHost: Boolean) -> Unit,
) {
    var selectedTargets by remember { mutableStateOf(setOf<String>()) }
    var clearOwn by remember { mutableStateOf(false) }
    var clearHost by remember { mutableStateOf(false) }
    var expandedRuntime by remember { mutableStateOf(true) }
    var expandedOwn by remember { mutableStateOf(false) }
    var expandedHost by remember { mutableStateOf(false) }

    val totalBytes = groups.filter { it.target in selectedTargets }.sumOf { it.bytes } +
        (if (clearOwn) ownCrashBytes else 0L) +
        (if (clearHost) hostCrashBytes else 0L)
    val selectedCount = selectedTargets.size +
        (if (clearOwn) 1 else 0) +
        (if (clearHost) 1 else 0)

    BottomSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.logspanel_clear_logs_title),
    ) {
        val close = LocalSheetDismiss.current ?: onDismiss
        Column(Modifier.fillMaxWidth()) {
            ClearSection(
                title = stringResource(R.string.logs_tab_runtime),
                summary = stringResource(R.string.logspanel_clear_section_summary, countText(groups.size), readableSize(groups.sumOf { it.bytes })),
                checked = selectedTargets.size == groups.size && groups.isNotEmpty(),
                enabled = groups.isNotEmpty(),
                expanded = expandedRuntime,
                onToggleCheck = {
                    selectedTargets = if (selectedTargets.size == groups.size) emptySet()
                    else groups.map { it.target }.toSet()
                },
                onToggleExpand = { expandedRuntime = !expandedRuntime },
            ) {
                if (groups.isEmpty()) {
                    Text(
                        stringResource(R.string.logs_no_runtime_logs),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = PagePad.content, vertical = Space.m),
                    )
                } else {
                    groups.forEach { group ->
                        val checked = group.target in selectedTargets
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = ControlHeight.min)
                                .clip(ShapeTokens.control)
                                .background(
                                    if (checked) {
                                        MiuixTheme.colorScheme.primaryContainer.copy(alpha = Alpha.containerSoft)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .toggleable(
                                    value = checked,
                                    onValueChange = { isChecked ->
                                        selectedTargets = if (isChecked) {
                                            selectedTargets + group.target
                                        } else {
                                            selectedTargets - group.target
                                        }
                                    },
                                )
                                .padding(start = RowMetrics.iconLarge, end = Space.m, top = Space.s, bottom = Space.s),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                state = if (checked) ToggleableState.On else ToggleableState.Off,
                                onClick = null,
                            )
                            Spacer(Modifier.width(Space.s))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    group.label,
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                                )
                                Text(
                                    stringResource(R.string.logspanel_module_count_summary, countText(group.moduleCount), readableSize(group.bytes)),
                                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }

            ClearSection(
                title = stringResource(R.string.logspanel_manager_crash),
                summary = stringResource(R.string.logspanel_crash_summary, countText(ownCrashCount), readableSize(ownCrashBytes)),
                checked = clearOwn,
                enabled = ownCrashCount > 0,
                expanded = expandedOwn,
                onToggleCheck = { clearOwn = !clearOwn },
                onToggleExpand = { expandedOwn = !expandedOwn },
            ) {
                Text(
                    stringResource(R.string.logspanel_local_crash_records),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = PagePad.content, vertical = Space.s),
                )
            }

            ClearSection(
                title = stringResource(R.string.logspanel_host_crash),
                summary = stringResource(R.string.logspanel_crash_summary, countText(hostCrashCount), readableSize(hostCrashBytes)),
                checked = clearHost,
                enabled = hostCrashCount > 0,
                expanded = expandedHost,
                onToggleCheck = { clearHost = !clearHost },
                onToggleExpand = { expandedHost = !expandedHost },
            ) {
                Text(
                    stringResource(R.string.logspanel_host_crash_note),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = PagePad.content, vertical = Space.s),
                )
            }

            Spacer(Modifier.height(Space.m))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (selectedCount == 0) stringResource(R.string.logspanel_nothing_selected)
                    else stringResource(R.string.logspanel_selected_summary, countText(selectedCount), readableSize(totalBytes)),
                    style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                    fontWeight = if (selectedCount > 0) FontWeight.Medium else FontWeight.Normal,
                    color = if (selectedCount > 0) {
                        MiuixTheme.colorScheme.onSurface
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                    modifier = Modifier.weight(1f),
                )
                MiuixTextButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = close,
                    textStyle = MiuixTheme.textStyles.footnote1,
                    insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
                )
                Spacer(Modifier.width(Space.xs))
                XpCompactButton(
                    text = stringResource(R.string.logspanel_clear_action),
                    onClick = { onConfirm(selectedTargets, clearOwn, clearHost) },
                    enabled = selectedCount > 0,
                    container = MiuixTheme.colorScheme.errorContainer,
                    contentColor = MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun ClearSection(
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean,
    expanded: Boolean,
    onToggleCheck: () -> Unit,
    onToggleExpand: () -> Unit,
    content: @Composable () -> Unit,
) {
    MiuixCard(
        modifier = Modifier.fillMaxWidth().padding(top = Space.s),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                state = if (checked) ToggleableState.On else ToggleableState.Off,
                onClick = { onToggleCheck() },
                enabled = enabled,
            )
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = ControlHeight.min)
                    .clickable(enabled = enabled) { onToggleExpand() }
                    .padding(vertical = Space.m),
            ) {
                Text(title, style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Medium)
                Text(
                    summary,
                    style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            IconButton(
                onClick = onToggleExpand,
                enabled = enabled,
            ) {
                ExpandChevron(
                    expanded = expanded,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    contentDescription = stringResource(if (expanded) R.string.config_collapse else R.string.config_expand),
                )
            }
        }
        ExpandCollapse(visible = expanded && enabled) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.s).padding(bottom = Space.s),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                content()
            }
        }
    }
}
