package io.xpatch.ui.screens

import android.content.ClipData
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.xpatch.R
import io.xpatch.data.DownloadCenter
import io.xpatch.data.OnlinePackageStore
import io.xpatch.data.SoftwareSource
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.Spinner
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.components.controlSurface
import io.xpatch.ui.components.rememberSyncedTextFieldState
import io.xpatch.ui.format.formatTime
import io.xpatch.ui.format.formatVersion
import io.xpatch.ui.format.readableSize
import io.xpatch.ui.format.tabularNumbers
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.LocalXpDark
import io.xpatch.ui.theme.Motion
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.adaptiveDialogListHeight
import io.xpatch.ui.theme.adaptiveLoadingHeight
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberShowMessage
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class OnlinePrompt(
    val app: OnlinePackageStore.OnlineApp,
    val versions: List<OnlinePackageStore.OnlineVersion>,
    val loading: Boolean,
    val error: String?,
    val currentVersion: String = "",
    val latestVersion: String = "",
)

internal data class OnlineProgress(
    val app: OnlinePackageStore.OnlineApp,
    val version: OnlinePackageStore.OnlineVersion,
    val taskId: Long,
    val onlyDownload: Boolean = false,
)

@Composable
internal fun OnlinePromptDialog(
    prompt: OnlinePrompt,
    cached: List<OnlinePackageStore.OnlineEntry>,
    source: SoftwareSource,
    onSourceChange: (SoftwareSource) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onUse: (OnlinePackageStore.OnlineVersion, Boolean) -> Unit,
) {
    var selected by remember(prompt.app.packageName, prompt.versions, prompt.latestVersion) {
        mutableStateOf(
            prompt.versions.firstOrNull { it.version == prompt.latestVersion }
                ?: prompt.versions.firstOrNull(),
        )
    }
    var query by remember(prompt.app.packageName) { mutableStateOf("") }
    var sourceMenu by remember(prompt.app.packageName) { mutableStateOf(false) }
    var sourceBounds by remember(prompt.app.packageName) { mutableStateOf(Rect.Zero) }
    val filtered = remember(prompt.versions, query) {
        if (query.isBlank()) {
            prompt.versions
        } else {
            val q = query.trim()
            prompt.versions.filter {
                it.version.contains(q, true) || it.versionCode.contains(q) || it.sizeText.contains(q, true)
            }
        }
    }
    val hasList = !prompt.loading && prompt.error == null && prompt.versions.isNotEmpty()
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.online_versions_title),
        fixedContentHeight = if (hasList) adaptiveDialogListHeight() else null,
        scrollableContent = !hasList,
        actions = listOf(
            DialogAction(stringResource(R.string.action_cancel), onClick = onDismiss),
            DialogAction(stringResource(R.string.online_action_download_only), enabled = selected != null, onClick = { selected?.let { onUse(it, true) } }),
            DialogAction(stringResource(R.string.online_action_download_and_pack), enabled = selected != null, onClick = { selected?.let { onUse(it, false) } }),
        ),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.online_current_version, prompt.currentVersion.ifBlank { "—" }.let { if (it == "—") it else formatVersion(it) }),
                style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                stringResource(R.string.online_latest_prefix),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                prompt.latestVersion.ifBlank { "—" }.let { if (it == "—") it else formatVersion(it) },
                style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.primary,
            )
            Spacer(Modifier.weight(1f))
            val sourceInteraction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .heightIn(min = ControlHeight.min)
                    .clickable(
                        interactionSource = sourceInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = { sourceMenu = true },
                    )
                    .onGloballyPositioned { sourceBounds = it.boundsInWindow() },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier
                        .heightIn(min = ControlHeight.compact)
                        .controlSurface(
                            interaction = sourceInteraction,
                            color = MiuixTheme.colorScheme.primaryContainer.copy(alpha = Alpha.containerSoft),
                            outline = xpShape(Radius.tag),
                        )
                        .padding(horizontal = Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(prompt.app.source.labelRes),
                        style = MiuixTheme.textStyles.footnote2,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onPrimaryContainer,
                    )
                    Icon(
                        Icons.Rounded.ArrowDropDown,
                        contentDescription = stringResource(R.string.online_switch_source_cd),
                        tint = MiuixTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(IconSize.small),
                    )
                }
                GlassDropdownPopup(
                    show = sourceMenu,
                    onDismissRequest = { sourceMenu = false },
                    anchorBounds = sourceBounds,
                    backdrop = null,
                    visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(LocalXpDark.current)),
                ) {
                    val sources = SoftwareSource.entries
                    val activeIndex = sources.indexOf(source)
                    sources.forEachIndexed { index, entry ->
                        GlassPopupItem(
                            text = stringResource(entry.labelRes),
                            selected = index == activeIndex,
                            onClick = {
                                sourceMenu = false
                                onSourceChange(entry)
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.s))
        when {
            prompt.loading -> {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(adaptiveLoadingHeight()),
                    contentAlignment = Alignment.Center,
                ) {
                    Spinner()
                }
            }

            prompt.error != null -> {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Space.m, vertical = Space.l),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        prompt.error,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(Space.m))
                    XpCompactButton(text = stringResource(R.string.action_retry), onClick = onRetry)
                }
            }

            prompt.versions.isEmpty() -> {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = Space.xl),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.repo_no_versions),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            else -> {
                Column(Modifier.fillMaxSize()) {
                    val queryState = rememberTextFieldState(query)
                    LaunchedEffect(queryState.text) { query = queryState.text.toString() }
                    MiuixTextField(
                        state = queryState,
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.online_search_version_placeholder),
                        useLabelAsPlaceholder = true,
                        textStyle = MiuixTheme.textStyles.footnote1,
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                    Text(
                        stringResource(R.string.online_version_count, filtered.size) + if (query.isNotBlank()) stringResource(R.string.online_filtered_suffix) else "",
                        style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = Space.m, vertical = Space.s),
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        if (filtered.isEmpty()) {
                            item {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = Space.xxl),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        stringResource(R.string.online_no_matching_version),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                        items(filtered, key = { it.versionCode }) { version ->
                            val isSelected = selected?.versionCode == version.versionCode
                            val cachedEntry = cached.firstOrNull { it.versionCode == version.versionCode }
                            val isLatest = version.version == prompt.latestVersion
                            val isCurrent = prompt.currentVersion.isNotBlank() &&
                                version.version == prompt.currentVersion
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = RowMetrics.compact)
                                    .clip(xpShape(Radius.control))
                                    .background(
                                        if (isSelected) {
                                            MiuixTheme.colorScheme.primary.copy(alpha = Alpha.subtleSurface)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable { selected = version }
                                    .padding(horizontal = Space.m, vertical = Space.s),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            formatVersion(version.version),
                                            style = MiuixTheme.textStyles.body2.tabularNumbers(),
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) {
                                                MiuixTheme.colorScheme.primary
                                            } else {
                                                MiuixTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (isLatest) {
                                            Spacer(Modifier.width(Space.xs))
                                            XpTag(
                                                text = stringResource(R.string.online_latest_tag),
                                                color = MiuixTheme.colorScheme.onPrimaryContainer,
                                                container = MiuixTheme.colorScheme.primaryContainer,
                                            )
                                        }
                                    }
                                    val meta = mutableListOf<String>()
                                    if (version.releaseText.isNotBlank()) meta.add(version.releaseText)
                                    if (version.sizeText.isNotBlank()) meta.add(version.sizeText)
                                    if (isCurrent) meta.add(stringResource(R.string.online_current_tag))
                                    if (cachedEntry != null) meta.add(stringResource(R.string.repo_state_downloaded))
                                    if (meta.isNotEmpty()) {
                                        Text(
                                            meta.joinToString(" · "),
                                            style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    if (version.summary.isNotBlank()) {
                                        Spacer(Modifier.height(Space.xxs))
                                        Text(
                                            version.summary,
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(Space.m))
                                Box(
                                    Modifier
                                        .size(IconSize.medium)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) {
                                                MiuixTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MiuixTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(IconSize.small),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OriginalsPanel(
    entries: List<OnlinePackageStore.OnlineEntry>,
    totalSize: Long,
    onOpen: (OnlinePackageStore.OnlineEntry) -> Unit,
    onDelete: (OnlinePackageStore.OnlineEntry) -> Unit,
    error: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PagePad.content, vertical = Space.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.online_originals_summary, entries.size, readableSize(totalSize)),
                style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
            )
        }
        if (error != null) {
            Text(
                error,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PagePad.content, vertical = Space.xs),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = rememberListBottomPadding(false)),
        ) {
            OnlineDownloadEntries(
                entries = entries,
                onOpen = onOpen,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
internal fun OnlineNoticeDialog(
    title: String,
    message: String,
    rawError: String,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    val errorCopiedText = stringResource(R.string.online_error_copied)
    XPatchDialog(
        onDismiss = onDismiss,
        title = title,
        actions = listOf(
            DialogAction(stringResource(R.string.online_action_copy_detail)) {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", rawError)))
                }
                showMessage(errorCopiedText)
            },
            DialogAction(stringResource(R.string.action_close), onClick = onDismiss),
            DialogAction(stringResource(R.string.action_retry), onClick = onRetry),
        ),
    ) {
        Text(message, style = MiuixTheme.textStyles.body2)
        Spacer(Modifier.height(Space.m))
        MiuixTextField(
            state = rememberSyncedTextFieldState(rawError) {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 8),
        )
    }
}

@Composable
internal fun OnlineProgressDialog(
    progress: OnlineProgress,
    task: DownloadCenter.Task?,
    onHide: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onFailedLink: (String) -> Unit,
    onDone: () -> Unit,
) {
    val done = task?.done == true
    val failed = task?.failed
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    val errorAndLinkCopiedText = stringResource(R.string.online_error_and_link_copied)
    XPatchDialog(
        onDismiss = onHide,
        title = stringResource(R.string.online_download_title),
        dismissible = true,
        actions = buildList {
            if (failed != null) {
                add(DialogAction(stringResource(R.string.logs_copy_error)) {
                    scope.launch {
                        clipboard.setClipEntry(
                            ClipEntry(
                                ClipData.newPlainText(
                                    "XPatch",
                                    "${progress.app.packageName} ${progress.version.version}\n$failed\n${progress.version.downloadUrl}",
                                ),
                            ),
                        )
                    }
                    showMessage(errorAndLinkCopiedText)
                })
                add(DialogAction(stringResource(R.string.online_action_link), onClick = { onFailedLink(progress.version.downloadUrl) }))
                add(DialogAction(stringResource(R.string.action_retry), onClick = onRetry))
            } else {
                add(DialogAction(stringResource(if (done) R.string.online_action_done else R.string.online_action_hide), onClick = if (done) onDone else onHide))
            }
        },
    ) {
        Text(
            progress.app.name + " " + formatVersion(progress.version.version),
            style = MiuixTheme.textStyles.body2.tabularNumbers(),
            fontWeight = FontWeight.Medium,
        )
        val progressMeta = listOfNotNull(
            progress.version.releaseText.takeIf { it.isNotBlank() },
            progress.version.sizeText.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        if (progressMeta.isNotBlank()) {
            Spacer(Modifier.height(Space.xxs))
            Text(
                progressMeta,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(Space.m))
        when {
            done -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(IconSize.medium),
                    )
                    Spacer(Modifier.width(Space.s))
                    Text(stringResource(R.string.online_download_complete), style = MiuixTheme.textStyles.body2)
                }
            }

            failed != null -> {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.error,
                        modifier = Modifier.size(IconSize.medium),
                    )
                    Spacer(Modifier.width(Space.s))
                    Column(Modifier.weight(1f)) {
                        Text(
                            failed,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error,
                        )
                        if (progress.version.source == SoftwareSource.WANDOUJIA) {
                            Spacer(Modifier.height(Space.xxs))
                            Text(
                                stringResource(R.string.online_switch_source_hint),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            else -> {
                val percent = task?.percent ?: 0
                LinearProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.xs))
                Text(
                    if (percent > 0) percent.toString() + "%" else stringResource(R.string.online_preparing),
                    style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                    fontWeight = if (percent > 0) FontWeight.Medium else FontWeight.Normal,
                    color = if (percent > 0) {
                        MiuixTheme.colorScheme.onSurface
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    },
                )
                Spacer(Modifier.height(Space.s))
                MiuixTextButton(
                    text = stringResource(R.string.online_cancel_download),
                    onClick = onCancel,
                    textStyle = MiuixTheme.textStyles.footnote1,
                    insideMargin = PaddingValues(horizontal = Space.m, vertical = Space.xs),
                )
            }
        }
    }
}

@Composable
internal fun OnlineFailedLinkDialog(
    url: String,
    detailUrl: String = "",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val showMessage = rememberShowMessage()
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    val browserUrl = detailUrl
    val usableUrl = url.ifBlank { browserUrl }
    val browserFailedText = stringResource(R.string.online_open_browser_failed)
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.online_download_link_title),
        actions = buildList {
            add(DialogAction(stringResource(R.string.action_close), onClick = onDismiss))
            if (browserUrl.isNotBlank()) {
                add(
                    DialogAction(stringResource(R.string.online_action_open_browser)) {
                        val opened = runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, android.net.Uri.parse(browserUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.isSuccess
                        if (!opened) showMessage(browserFailedText)
                    },
                )
            }
        },
    ) {
        MiuixTextField(
            state = rememberSyncedTextFieldState(usableUrl) {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6),
        )
        Spacer(Modifier.height(Space.s))
        XpCompactButton(
            text = if (copied) stringResource(R.string.online_copied) else stringResource(R.string.online_copy_link),
            onClick = {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", usableUrl)))
                }
                copied = true
            },
        )
    }
}

@Composable
internal fun OnlineStatusCapsule(
    percent: Int?,
    state: OnlineCapsuleState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = when (state) {
        OnlineCapsuleState.CHECKING -> MiuixTheme.colorScheme.secondaryContainer
        OnlineCapsuleState.FOUND -> MiuixTheme.colorScheme.primaryContainer
        OnlineCapsuleState.DOWNLOADING -> MiuixTheme.colorScheme.primaryContainer
        OnlineCapsuleState.DONE -> MiuixTheme.colorScheme.tertiaryContainer
        OnlineCapsuleState.HIDDEN -> MiuixTheme.colorScheme.surfaceVariant
    }
    val content = when (state) {
        OnlineCapsuleState.CHECKING -> MiuixTheme.colorScheme.onSecondaryContainer
        OnlineCapsuleState.FOUND -> MiuixTheme.colorScheme.onPrimaryContainer
        OnlineCapsuleState.DOWNLOADING -> MiuixTheme.colorScheme.onPrimaryContainer
        OnlineCapsuleState.DONE -> MiuixTheme.colorScheme.onTertiaryContainer
        OnlineCapsuleState.HIDDEN -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    val interaction = remember { MutableInteractionSource() }
    val reduced = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val colorSpec = if (reduced) snap<Color>() else Motion.controlColor
    val animatedContainer by animateColorAsState(targetValue = container, animationSpec = colorSpec, label = "capsuleContainer")
    val animatedContent by animateColorAsState(targetValue = content, animationSpec = colorSpec, label = "capsuleContent")
    Box(
        modifier = modifier
            .heightIn(min = ControlHeight.min)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = ControlHeight.chip)
                .controlSurface(interaction, animatedContainer, CircleShape)
                .padding(horizontal = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (state) {
                OnlineCapsuleState.CHECKING -> {
                    Spinner(size = IconSize.small, strokeWidth = IconSize.stroke, color = animatedContent)
                    Spacer(Modifier.width(Space.xs))
                    Text(stringResource(R.string.online_capsule_checking), style = MiuixTheme.textStyles.footnote1, color = animatedContent)
                }

                OnlineCapsuleState.FOUND -> Text(
                    stringResource(R.string.online_capsule_found),
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = animatedContent,
                )

                OnlineCapsuleState.DOWNLOADING -> {
                    Spinner(size = IconSize.small, strokeWidth = IconSize.stroke, color = animatedContent)
                    Spacer(Modifier.width(Space.xs))
                    Text(
                        if (percent != null) stringResource(R.string.online_capsule_downloading_percent, percent) else stringResource(R.string.online_capsule_downloading),
                        style = MiuixTheme.textStyles.footnote1.tabularNumbers(),
                        fontWeight = FontWeight.Medium,
                        color = animatedContent,
                    )
                }

                OnlineCapsuleState.DONE -> {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(IconSize.small),
                        tint = animatedContent,
                    )
                    Spacer(Modifier.width(Space.xs))
                    Text(
                        stringResource(R.string.online_capsule_done),
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = animatedContent,
                    )
                }

                OnlineCapsuleState.HIDDEN -> Text(
                    stringResource(R.string.online_versions_title),
                    style = MiuixTheme.textStyles.footnote1,
                    color = animatedContent,
                )
            }
        }
    }
}

internal enum class OnlineCapsuleState {
    CHECKING,
    FOUND,
    DOWNLOADING,
    DONE,
    HIDDEN,
}

@Composable
internal fun OnlineDownloadEntries(
    entries: List<OnlinePackageStore.OnlineEntry>,
    onOpen: (OnlinePackageStore.OnlineEntry) -> Unit,
    onDelete: (OnlinePackageStore.OnlineEntry) -> Unit,
) {
    if (entries.isEmpty()) {
        EmptyState(stringResource(R.string.online_no_originals), icon = Icons.Rounded.Download)
        return
    }
    MiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePad.gutter)
            .padding(bottom = Space.m),
    ) {
        entries.forEach { entry ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = RowMetrics.compact)
                    .clickable { onOpen(entry) }
                    .padding(horizontal = PagePad.content, vertical = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        entry.name.ifBlank { entry.packageName },
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(Space.xxs))
                    Text(
                        entry.packageName,
                        style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(Space.xxs))
                    Text(
                        listOfNotNull(
                            formatVersion(entry.version),
                            readableSize(entry.size),
                            formatTime(entry.time).takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MiuixTheme.textStyles.footnote2.tabularNumbers(),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.width(Space.s))
                MiuixTextButton(
                    text = stringResource(R.string.repo_action_delete),
                    onClick = { onDelete(entry) },
                    colors = ButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        textColor = MiuixTheme.colorScheme.error,
                    ),
                    textStyle = MiuixTheme.textStyles.footnote1,
                    insideMargin = PaddingValues(horizontal = Space.s, vertical = Space.xs),
                )
            }
        }
    }
}
