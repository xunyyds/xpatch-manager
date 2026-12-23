package io.xpatch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.xpatch.R
import io.xpatch.data.DownloadCenter
import io.xpatch.data.ModuleUpdate
import io.xpatch.data.RepoStore
import io.xpatch.data.RepoUpdateItem
import io.xpatch.ui.components.Spinner
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.format.formatDateTime
import io.xpatch.ui.format.daysAgo
import io.xpatch.ui.format.formatVersion
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.ListMetrics
import io.xpatch.ui.theme.LocalOs4Backdrop
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.Space
import io.xpatch.ui.util.LocalTopBarPadding
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberPageScrollState
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ModuleUpdatesScreen(
    modules: List<RepoStore.RepoModule>,
    snapshot: RepoInstallSnapshot,
    checking: Boolean,
    checkFailed: Boolean,
    lastCheckedAt: Long,
    downloadTaskIds: Map<String, Long>,
    downloadTask: (Long) -> DownloadCenter.Task?,
    onRecheck: () -> Unit,
    onUpdate: (RepoUpdateItem) -> Unit,
    onInstall: (RepoUpdateItem) -> Unit,
    onOpenDetail: (RepoStore.RepoModule) -> Unit,
    onOpenRepo: () -> Unit,
) {
    val summary = remember(modules, snapshot) { ModuleUpdate.summarizeUpdates(modules, snapshot) }
    if (summary.count == 0) {
        Box(Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
            ModuleUpdatesEmpty(
                checking = checking,
                checkFailed = checkFailed,
                lastCheckedAt = lastCheckedAt,
                onRecheck = onRecheck,
                onOpenRepo = onOpenRepo,
            )
        }
        return
    }
    val bottomPadding = rememberListBottomPadding(true)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current),
            state = rememberPageScrollState(),
            contentPadding = PaddingValues(bottom = bottomPadding + ControlHeight.primary + Space.l),
        ) {
            item {
                ModuleUpdatesHeader(
                    checking = checking,
                    checkFailed = checkFailed,
                    lastCheckedAt = lastCheckedAt,
                )
            }
            item {
                MiuixCard(
                    modifier = Modifier
                        .padding(horizontal = PagePad.gutter)
                        .padding(bottom = Space.m),
                ) {
                    Column {
                        summary.updates.forEachIndexed { index, item ->
                            val taskId = downloadTaskIds[RepoStore.DownloadEntry.keyOf(item.module.packageName, item.module.version)]
                            ModuleUpdateRow(
                                item = item,
                                task = taskId?.let(downloadTask),
                                enabled = !checking,
                                onUpdate = { onUpdate(item) },
                                onInstall = { onInstall(item) },
                                onOpen = { onOpenDetail(item.module) },
                            )
                            if (index < summary.updates.lastIndex) {
                                ModuleUpdateDivider()
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = PagePad.gutter)
                .padding(bottom = bottomPadding),
        ) {
            GlassPillButton(
                onClick = {
                    summary.updates.forEach { item ->
                        val taskId = downloadTaskIds[RepoStore.DownloadEntry.keyOf(item.module.packageName, item.module.version)]
                        val task = taskId?.let(downloadTask)
                        val downloading = task != null && task.failed == null && !task.done
                        val ready = item.cached || task?.done == true
                        if (!downloading) {
                            if (ready) onInstall(item) else onUpdate(item)
                        }
                    }
                },
                backdrop = LocalOs4Backdrop.current,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(IconSize.medium),
                )
                Spacer(Modifier.width(Space.xs))
                MiuixText(
                    text = stringResource(R.string.module_updates_update_all, summary.count),
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ModuleUpdatesHeader(
    checking: Boolean,
    checkFailed: Boolean,
    lastCheckedAt: Long,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter)
            .padding(top = Space.xs, bottom = Space.s),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (checking) {
                Spinner(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                Spacer(Modifier.width(Space.xs))
            }
            MiuixText(
                text = moduleUpdateStatusText(checking, checkFailed, lastCheckedAt),
                style = MiuixTheme.textStyles.footnote2,
                color = if (checkFailed) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun moduleUpdateStatusText(
    checking: Boolean,
    checkFailed: Boolean,
    lastCheckedAt: Long,
): String = when {
    checking -> stringResource(R.string.module_updates_checking)
    checkFailed -> stringResource(R.string.module_updates_check_failed)
    lastCheckedAt > 0L -> stringResource(R.string.module_updates_last_checked, formatDateTime(lastCheckedAt))
    else -> stringResource(R.string.module_updates_never_checked)
}

@Composable
private fun ModuleUpdateRow(
    item: RepoUpdateItem,
    task: DownloadCenter.Task?,
    enabled: Boolean,
    onUpdate: () -> Unit,
    onInstall: () -> Unit,
    onOpen: () -> Unit,
) {
    val module = item.module
    val updatedText = if (module.updateTime > 0L) {
        stringResource(R.string.repo_time_updated, stringResource(R.string.time_days_ago, daysAgo(module.updateTime)))
    } else {
        ""
    }
    val meta = when {
        module.author.isBlank() -> updatedText
        updatedText.isBlank() -> module.author
        else -> "${module.author} · $updatedText"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .heightIn(min = RowMetrics.twoLine)
            .padding(horizontal = PagePad.content, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            MiuixText(
                text = module.name,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(Space.xxs))
                MiuixText(
                    text = meta,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(Space.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiuixText(
                    text = formatVersion(item.installedVersion.orEmpty()),
                    style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textDecoration = TextDecoration.LineThrough,
                    maxLines = 1,
                )
                MiuixText(
                    text = " → ",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
                MiuixText(
                    text = formatVersion(module.version),
                    style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(Space.s))
        ModuleUpdateAction(item, task, enabled, onUpdate, onInstall)
    }
}

@Composable
private fun ModuleUpdateAction(
    item: RepoUpdateItem,
    task: DownloadCenter.Task?,
    enabled: Boolean,
    onUpdate: () -> Unit,
    onInstall: () -> Unit,
) {
    val percent = task?.percent?.coerceIn(0, 100) ?: 0
    val downloading = task != null && task.failed == null && !task.done
    val ready = item.cached || task?.done == true
    val installed = item.installedVersion != null &&
        !ModuleUpdate.isUpdate(item.module.version, item.module.versionCode, item.installedVersion, item.installedVersionCode)
    when {
        installed -> MiuixText(
            text = stringResource(R.string.module_updates_installed),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        downloading -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.size(IconSize.medium),
                strokeWidth = IconSize.stroke,
            )
            Spacer(Modifier.width(Space.xs))
            MiuixText(
                text = if (task?.paused == true) {
                    stringResource(R.string.download_paused, percent)
                } else {
                    stringResource(R.string.module_updates_downloading, percent)
                },
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
        ready -> XpCompactButton(
            text = stringResource(R.string.module_updates_installing),
            onClick = onInstall,
            modifier = Modifier.widthIn(min = ListMetrics.labelWidth),
            enabled = enabled,
            container = MiuixTheme.colorScheme.surfaceContainerHigh,
            contentColor = MiuixTheme.colorScheme.onSurface,
        )
        else -> XpCompactButton(
            text = stringResource(R.string.repo_action_update),
            onClick = onUpdate,
            modifier = Modifier.widthIn(min = ListMetrics.labelWidth),
            enabled = enabled,
        )
    }
}

@Composable
private fun ModuleUpdateDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.content)
            .height(1.dp)
            .background(MiuixTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
private fun ModuleUpdatesEmpty(
    checking: Boolean,
    checkFailed: Boolean,
    lastCheckedAt: Long,
    onRecheck: () -> Unit,
    onOpenRepo: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = PagePad.gutter)
            .padding(bottom = Space.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            checking -> {
                Spinner(modifier = Modifier.size(IconSize.emptyIcon), strokeWidth = 2.dp)
                Spacer(Modifier.height(Space.l))
                MiuixText(
                    text = stringResource(R.string.module_updates_checking),
                    style = MiuixTheme.textStyles.title4,
                    color = MiuixTheme.colorScheme.onSurface,
                )
            }
            checkFailed -> {
                EmptyStateBadge(icon = Icons.Rounded.Warning, error = true)
                Spacer(Modifier.height(Space.l))
                MiuixText(
                    text = stringResource(R.string.module_updates_check_failed),
                    style = MiuixTheme.textStyles.title4,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(Space.l))
                XpCompactButton(text = stringResource(R.string.module_updates_recheck), onClick = onRecheck)
                Spacer(Modifier.height(Space.xs))
                MiuixTextButton(
                    text = stringResource(R.string.module_updates_go_repo),
                    onClick = onOpenRepo,
                    colors = ButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary,
                    ),
                    textStyle = MiuixTheme.textStyles.footnote1,
                )
            }
            else -> {
                EmptyStateBadge(icon = Icons.Rounded.Check, error = false)
                Spacer(Modifier.height(Space.l))
                MiuixText(
                    text = stringResource(R.string.module_updates_empty_title),
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(Space.s))
                MiuixText(
                    text = if (lastCheckedAt > 0L) {
                        stringResource(R.string.module_updates_last_checked, formatDateTime(lastCheckedAt))
                    } else {
                        stringResource(R.string.module_updates_never_checked)
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(Space.l))
                XpCompactButton(text = stringResource(R.string.module_updates_recheck), onClick = onRecheck)
                Spacer(Modifier.height(Space.xs))
                MiuixTextButton(
                    text = stringResource(R.string.module_updates_go_repo),
                    onClick = onOpenRepo,
                    colors = ButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary,
                    ),
                    textStyle = MiuixTheme.textStyles.footnote1,
                )
            }
        }
    }
}

@Composable
private fun EmptyStateBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    error: Boolean,
) {
    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(CircleShape)
            .background(if (error) MiuixTheme.colorScheme.errorContainer else MiuixTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (error) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
    }
}
