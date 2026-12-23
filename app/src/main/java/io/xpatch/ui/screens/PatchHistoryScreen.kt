package io.xpatch.ui.screens

import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.xpatch.R
import io.xpatch.data.PatchExportRef
import io.xpatch.data.PatchRecord
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.PullRefreshBox
import io.xpatch.ui.components.SegmentedControl
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.components.glassMenuAnchor
import io.xpatch.ui.components.rememberGlassMenuController
import io.xpatch.ui.format.formatDateTime
import io.xpatch.ui.format.readableSize
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberPageScrollState
import io.xpatch.ui.util.rememberShowMessage
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PatchHistoryScreen(
    records: List<PatchRecord>,
    totalSize: Long,
    limit: Int,
    refreshing: Boolean,
    deletePromptRequired: Boolean,
    defaultDeleteArtifact: Boolean,
    onRefresh: () -> Unit,
    onInstall: (PatchRecord) -> Unit,
    onShare: (PatchRecord) -> Unit,
    onExport: (PatchRecord) -> Unit,
    onDeleteExport: (PatchRecord, PatchExportRef) -> Unit,
    onDelete: (PatchRecord, Boolean, Boolean) -> Unit,
    onClearMissing: () -> Unit,
    onOpenSettings: () -> Unit,
    tabIndex: Int = 0,
    onTabChange: (Int) -> Unit = {},
    originalsBadge: Int = 0,
    originalsContent: (@Composable () -> Unit)? = null,
) {
    val tabs = buildList {
        add(stringResource(R.string.history_tab_history))
        if (originalsContent != null) add(stringResource(R.string.history_tab_original) + if (originalsBadge > 0) " " + originalsBadge else "")
    }
    Column(Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
        if (originalsContent != null) {
            SegmentedControl(
                options = tabs,
                selectedIndex = tabIndex,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PagePad.gutter, vertical = Space.s),
                onSelect = onTabChange,
            )
        }
        if (tabIndex == 1 && originalsContent != null) {
            originalsContent()
        } else {
            PatchHistoryPanel(
                records = records,
                totalSize = totalSize,
                limit = limit,
                refreshing = refreshing,
                deletePromptRequired = deletePromptRequired,
                defaultDeleteArtifact = defaultDeleteArtifact,
                onRefresh = onRefresh,
                onInstall = onInstall,
                onShare = onShare,
                onExport = onExport,
                onDeleteExport = onDeleteExport,
                onDelete = onDelete,
                onClearMissing = onClearMissing,
                onOpenSettings = onOpenSettings,
            )
        }
    }
}

@Composable
private fun PatchHistoryPanel(
    records: List<PatchRecord>,
    totalSize: Long,
    limit: Int,
    refreshing: Boolean,
    deletePromptRequired: Boolean,
    defaultDeleteArtifact: Boolean,
    onRefresh: () -> Unit,
    onInstall: (PatchRecord) -> Unit,
    onShare: (PatchRecord) -> Unit,
    onExport: (PatchRecord) -> Unit,
    onDeleteExport: (PatchRecord, PatchExportRef) -> Unit,
    onDelete: (PatchRecord, Boolean, Boolean) -> Unit,
    onClearMissing: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var pending by remember { mutableStateOf<PatchRecord?>(null) }
    val requestDelete: (PatchRecord) -> Unit = { record ->
        if (deletePromptRequired) {
            pending = record
        } else {
            onDelete(record, defaultDeleteArtifact, false)
        }
    }
    pending?.let { record ->
        DeleteRecordDialog(
            record = record,
            defaultDeleteArtifact = defaultDeleteArtifact,
            onDismiss = { pending = null },
            onConfirm = { deleteArtifact, rememberChoice ->
                pending = null
                onDelete(record, deleteArtifact, rememberChoice)
            },
        )
    }
    Column(Modifier.fillMaxSize()) {
        HistoryHeader(
            count = records.size,
            limit = limit,
            totalSize = totalSize,
            canClear = records.any { !it.hasArtifact() },
            onClearMissing = onClearMissing,
        )
        PullRefreshBox(
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
                    ) {
            LazyColumn(
                state = rememberPageScrollState(),
                contentPadding = PaddingValues(bottom = rememberListBottomPadding(false)),
            ) {
                if (records.isEmpty()) {
                    item(key = "history-empty") {
                        EmptyState(
                            text = stringResource(R.string.history_empty),
                            icon = Icons.Rounded.History,
                        )
                    }
                } else {
                    items(records, key = { it.id }) { record ->
                        HistoryEntry(
                            record = record,
                            onInstall = onInstall,
                            onShare = onShare,
                            onExport = onExport,
                            onDeleteExport = onDeleteExport,
                            onDelete = requestDelete,
                        )
                    }
                    if (limit > 0 && records.size >= limit) {
                        item(key = "history-settings") {
                            HistorySettingsHint(
                                limit = limit,
                                onOpenSettings = onOpenSettings,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryHeader(
    count: Int,
    limit: Int,
    totalSize: Long,
    canClear: Boolean,
    onClearMissing: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = PagePad.content, end = Space.s, top = Space.xs, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.history_header_summary, count, limit, readableSize(totalSize)),
            style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        MiuixTextButton(
            text = stringResource(R.string.history_clear_missing),
            onClick = onClearMissing,
            enabled = canClear,
            colors = ButtonDefaults.textButtonColors(
                color = Color.Transparent,
                textColor = MiuixTheme.colorScheme.primary,
            ),
            textStyle = MiuixTheme.textStyles.footnote1,
            insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
        )
    }
}

@Composable
private fun HistoryEntry(
    record: PatchRecord,
    onInstall: (PatchRecord) -> Unit,
    onShare: (PatchRecord) -> Unit,
    onExport: (PatchRecord) -> Unit,
    onDeleteExport: (PatchRecord, PatchExportRef) -> Unit,
    onDelete: (PatchRecord) -> Unit,
) {
    MiuixCard(
        modifier = Modifier
            .padding(horizontal = PagePad.gutter)
            .padding(bottom = Space.m),
    ) {
        HistoryEntryBody(record, onInstall, onShare, onExport, onDeleteExport, onDelete)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryEntryBody(
    record: PatchRecord,
    onInstall: (PatchRecord) -> Unit,
    onShare: (PatchRecord) -> Unit,
    onExport: (PatchRecord) -> Unit,
    onDeleteExport: (PatchRecord, PatchExportRef) -> Unit,
    onDelete: (PatchRecord) -> Unit,
) {
    val primary = MiuixTheme.colorScheme.primary
    val secondary = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val artifact = record.hasArtifact()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    val artifactPathCopiedText = stringResource(R.string.history_artifact_path_copied)
    var exportsOpen by remember(record.id) { mutableStateOf(false) }
    val glassMenu = rememberGlassMenuController()
    var menuBounds by remember(record.id) { mutableStateOf(Rect.Zero) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content, vertical = Space.m),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        record.label.ifBlank { record.packageName },
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(Space.s))
                    XpTag(
                        text = stringResource(if (artifact) R.string.history_reusable_tag else R.string.history_record_only_tag),
                        color = if (artifact) primary else secondary,
                        container = if (artifact) {
                            MiuixTheme.colorScheme.primaryContainer.copy(alpha = Alpha.containerSoft)
                        } else {
                            MiuixTheme.colorScheme.surfaceContainerHigh
                        },
                    )
                }
                Spacer(Modifier.height(Space.xxs))
                Text(
                    record.packageName,
                    style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                    color = secondary,
                )
                Spacer(Modifier.height(Space.xxs))
                Text(
                    historySummary(record),
                    style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                    color = secondary,
                )
            }
            Spacer(Modifier.width(Space.s))
            if (artifact) {
                XpCompactButton(
                    text = stringResource(R.string.repo_action_install),
                    onClick = { onInstall(record) },
                )
            }
            Box(Modifier.glassMenuAnchor { menuBounds = it }) {
                IconButton(onClick = {
                    glassMenu.show(menuBounds) {
                        if (artifact) {
                            GlassPopupItem(
                                text = stringResource(R.string.history_action_share),
                                onClick = {
                                    glassMenu.dismiss()
                                    onShare(record)
                                },
                            )
                            GlassPopupItem(
                                text = stringResource(R.string.dialog_export),
                                onClick = {
                                    glassMenu.dismiss()
                                    onExport(record)
                                },
                            )
                            GlassPopupItem(
                                text = stringResource(R.string.history_action_copy_path),
                                onClick = {
                                    glassMenu.dismiss()
                                    scope.launch {
                                        clipboard.setClipEntry(
                                            ClipEntry(ClipData.newPlainText("XPatch", record.apkPath)),
                                        )
                                    }
                                    showMessage(artifactPathCopiedText)
                                },
                            )
                        }
                        GlassPopupItem(
                            text = stringResource(R.string.history_action_delete_record),
                            onClick = {
                                glassMenu.dismiss()
                                onDelete(record)
                            },
                        )
                    }
                }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.logs_more_actions_cd),
                        tint = secondary,
                        modifier = Modifier.size(IconSize.medium),
                    )
                }
            }
        }

        if (record.optionSummary.isNotBlank()) {
            val parts = remember(record.optionSummary) {
                record.optionSummary.split(" · ", " / ", "|")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            }
            Spacer(Modifier.height(Space.s))
            if (parts.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    parts.forEach { token ->
                        XpTag(
                            text = token,
                            color = secondary,
                            container = MiuixTheme.colorScheme.surfaceContainerHigh,
                        )
                    }
                }
            } else {
                Text(
                    record.optionSummary,
                    style = MiuixTheme.textStyles.footnote2,
                    color = secondary,
                )
            }
        }

        if (record.exports.isNotEmpty()) {
            Spacer(Modifier.height(Space.s))
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = ControlHeight.min)
                    .clip(xpShape(Radius.tag))
                    .clickable { exportsOpen = !exportsOpen }
                    .padding(vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.history_exports_count, record.exports.size),
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.Medium,
                    color = primary,
                )
                Icon(
                    imageVector = if (exportsOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(if (exportsOpen) R.string.config_collapse else R.string.config_expand),
                    tint = primary,
                    modifier = Modifier
                        .padding(start = Space.xxs)
                        .size(IconSize.small),
                )
            }
            if (exportsOpen) {
                record.exports.forEach { ref ->
                    ExportLine(
                        ref = ref,
                        exists = record.exportExists(ref),
                        secondary = secondary,
                        onRemove = { onDeleteExport(record, ref) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportLine(
    ref: PatchExportRef,
    exists: Boolean,
    secondary: Color,
    onRemove: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = Space.s, top = Space.xs, bottom = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                ref.name,
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(Space.xxs))
            Text(
                if (exists) {
                    formatDateTime(ref.time)
                } else {
                    formatDateTime(ref.time) + stringResource(R.string.history_file_missing_suffix)
                },
                style = MiuixTheme.textStyles.footnote2,
                color = if (exists) secondary else MiuixTheme.colorScheme.error,
            )
        }
        MiuixTextButton(
            text = stringResource(R.string.repo_action_delete),
            onClick = onRemove,
            colors = ButtonDefaults.textButtonColors(
                color = Color.Transparent,
                textColor = MiuixTheme.colorScheme.error,
            ),
            textStyle = MiuixTheme.textStyles.footnote1,
            insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
        )
    }
}

@Composable
private fun HistorySettingsHint(
    limit: Int,
    onOpenSettings: () -> Unit,
) {
    MiuixCard(
        modifier = Modifier
            .padding(horizontal = PagePad.gutter)
            .padding(bottom = Space.m),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable { onOpenSettings() }
                .padding(horizontal = PagePad.content, vertical = Space.m),
        ) {
            Text(
                stringResource(R.string.history_limit_hint, limit),
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun DeleteRecordDialog(
    record: PatchRecord,
    defaultDeleteArtifact: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Boolean, Boolean) -> Unit,
) {
    var deleteArtifact by remember(record.id) { mutableStateOf(defaultDeleteArtifact) }
    var rememberChoice by remember(record.id) { mutableStateOf(false) }
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.history_delete_title),
        actions = listOf(
            DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss),
            DialogAction(stringResource(R.string.repo_action_delete), destructive = true) { onConfirm(deleteArtifact, rememberChoice) },
        ),
    ) {
        Text(
            record.label.ifBlank { record.packageName } + " · " + readableSize(record.apkSize),
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(Space.xxs))
        Text(
            record.packageName,
            style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(Space.s))
        CheckLine(stringResource(R.string.history_delete_artifact), deleteArtifact) { deleteArtifact = it }
        CheckLine(stringResource(R.string.history_dont_ask), rememberChoice) { rememberChoice = it }
    }
}

@Composable
private fun CheckLine(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(xpShape(Radius.control))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = Space.xs, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            onClick = { onCheckedChange(!checked) },
        )
        Spacer(Modifier.width(Space.xs))
        Text(
            title,
            style = MiuixTheme.textStyles.body2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun historySummary(record: PatchRecord): String {
    val version = stringResource(
        R.string.history_version_code,
        record.versionName.ifBlank { stringResource(R.string.history_unknown_version) },
        record.versionCode,
    )
    return listOf(
        version,
        formatDateTime(record.time),
        readableSize(record.apkSize),
    ).filter { it.isNotBlank() }.joinToString(" · ")
}
