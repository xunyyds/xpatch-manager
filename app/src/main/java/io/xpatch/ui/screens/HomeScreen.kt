package io.xpatch.ui.screens

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import io.xpatch.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.xpatch.data.ModuleGuardStore
import io.xpatch.data.RestartCenter
import io.xpatch.data.UserDirectory
import io.xpatch.data.XpUser
import io.xpatch.model.AppInfo
import io.xpatch.ui.components.AppListSkeleton
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.EntryRow
import io.xpatch.ui.components.GroupHeader
import io.xpatch.ui.components.PullRefreshBox
import io.xpatch.ui.components.SettingItem
import io.xpatch.ui.components.SwipeableNotificationBanner
import io.xpatch.ui.components.UserTabs
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpCompactButton
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Radius
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.rememberListBottomPadding
import io.xpatch.ui.util.rememberPageScrollState
import io.xpatch.ui.util.rememberShowMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

@Composable
internal fun HomeScreen(
    apps: List<AppInfo>,
    refreshing: Boolean,
    catalogReady: Boolean,
    onRefresh: () -> Unit,
    onOpen: (AppInfo) -> Unit,
    onOpenGuardLogs: (String, String) -> Unit,
    onReenableGuard: (ModuleGuardStore.Event) -> Unit,
    users: List<XpUser> = emptyList(),
    viewUser: Int = 0,
    onViewUserChange: (Int) -> Unit = {},
    hidden: List<AppInfo> = emptyList(),
    onInstallHidden: (AppInfo) -> Unit = {},
    moduleCountOf: (String) -> Int = { _ -> 0 },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pendingRestarts by RestartCenter.pending.collectAsState()
    val guardEvents by ModuleGuardStore.events.collectAsState()
    var restartTargetKey by remember { mutableStateOf<String?>(null) }
    var restartBusy by remember { mutableStateOf(false) }
    var guardTargetKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { ModuleGuardStore.init(context) }
    val restartTarget = pendingRestarts.firstOrNull { it.key == restartTargetKey }
    val guardTarget = guardEvents.firstOrNull { it.key == guardTargetKey }

    LaunchedEffect(restartTargetKey, restartTarget) {
        if (restartTargetKey != null && restartTarget == null) {
            restartTargetKey = null
            restartBusy = false
        }
    }
    LaunchedEffect(guardTargetKey, guardTarget) {
        if (guardTargetKey != null && guardTarget == null) guardTargetKey = null
    }

    Column(Modifier.fillMaxSize()) {
        PullRefreshBox(
            refreshing = refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = rememberPageScrollState(),
                contentPadding = PaddingValues(
                    top = Space.s,
                    bottom = rememberListBottomPadding(true),
                ),
            ) {
                pendingRestarts.forEach { request ->
                    item(key = "restart:" + request.key) {
                        SwipeableNotificationBanner(
                            icon = Icons.Rounded.Refresh,
                            title = stringResource(R.string.home_restart_title, request.label),
                            subtitle = request.reason,
                            onClick = {
                                restartBusy = false
                                restartTargetKey = request.key
                            },
                            onDismiss = { RestartCenter.ignore(context, request.packageName, request.userId) },
                            modifier = Modifier
                                .padding(horizontal = PagePad.gutter)
                                .padding(bottom = Space.m),
                            secondaryActionLabel = stringResource(R.string.home_banner_ignore),
                            onSecondaryAction = { RestartCenter.ignore(context, request.packageName, request.userId) },
                            primaryActionLabel = stringResource(R.string.home_banner_restart),
                            onPrimaryAction = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        RestartCenter.restartNow(context, request.packageName, request.userId)
                                    }
                                }
                            },
                        )
                    }
                }
                guardEvents.forEach { event ->
                    item(key = "guard:" + event.key) {
                        SwipeableNotificationBanner(
                            icon = Icons.Rounded.Warning,
                            title = stringResource(R.string.home_guard_title, event.appLabel, event.moduleLabel)
                            subtitle = if (event.scopeWritten) stringResource(R.string.home_guard_scope_written) else stringResource(R.string.home_guard_scope_write_failed),
                            onClick = { guardTargetKey = event.key },
                            onDismiss = { ModuleGuardStore.dismiss(context, event.appPackage, event.modulePackage) },
                            modifier = Modifier
                                .padding(horizontal = PagePad.gutter)
                                .padding(bottom = Space.m),
                            accent = MiuixTheme.colorScheme.error,
                            accentContainer = MiuixTheme.colorScheme.errorContainer,
                            secondaryActionLabel = stringResource(R.string.home_banner_ignore),
                            onSecondaryAction = { ModuleGuardStore.dismiss(context, event.appPackage, event.modulePackage) },
                            primaryActionLabel = stringResource(R.string.home_guard_reenable),
                            onPrimaryAction = { onReenableGuard(event) },
                        )
                    }
                }
                if (apps.isEmpty() && hidden.isEmpty()) {
                    if (!catalogReady || refreshing) {
                        item { GroupHeader(stringResource(R.string.home_please_wait)) }
                        item {
                            MiuixCard(
                                modifier = Modifier
                                    .padding(horizontal = PagePad.gutter)
                                    .padding(bottom = Space.m),
                            ) {
                                AppListSkeleton()
                            }
                        }
                    } else {
                        item {
                            EmptyState(stringResource(R.string.home_no_apps), icon = Icons.Rounded.Apps)
                        }
                    }
                } else {
                    if (users.size > 1) {
                        item {
                            UserTabs(
                                users = users,
                                selected = viewUser,
                                onSelect = onViewUserChange,
                                modifier = Modifier.padding(horizontal = PagePad.gutter),
                            )
                        }
                    }
                    item {
                        GroupHeader(stringResource(R.string.home_packed_apps, apps.size, UserDirectory.labelOf(viewUser)))
                    }
                    if (apps.isNotEmpty()) {
                        item {
                            MiuixCard(
                                modifier = Modifier
                                    .padding(horizontal = PagePad.gutter)
                                    .padding(bottom = Space.m),
                            ) {
                                apps.forEach { app ->
                                    AppEntry(
                                        app = app,
                                        moduleCount = moduleCountOf(app.packageName),
                                        onOpen = onOpen,
                                        onOpenLogs = { onOpenGuardLogs(app.packageName, "") },
                                    )
                                }
                            }
                        }
                    }
                    if (hidden.isNotEmpty()) {
                        item { GroupHeader(stringResource(R.string.home_not_installed, hidden.size)) }
                        item {
                            MiuixCard(
                                modifier = Modifier
                                    .padding(horizontal = PagePad.gutter)
                                    .padding(bottom = Space.m),
                            ) {
                                hidden.forEach { app ->
                                    HiddenAppEntry(app, onInstallHidden)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (restartTarget != null) {
        RestartDetailDialog(
            request = restartTarget,
            busy = restartBusy,
            onDismiss = { if (!restartBusy) restartTargetKey = null },
            onIgnore = {
                RestartCenter.ignore(context, restartTarget.packageName, restartTarget.userId)
                restartTargetKey = null
            },
            onRestart = {
                if (!restartBusy) {
                    restartBusy = true
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            RestartCenter.restartNow(context, restartTarget.packageName, restartTarget.userId)
                        }
                        restartBusy = false
                        if (ok) restartTargetKey = null
                    }
                }
            },
        )
    }

    if (guardTarget != null) {
        GuardDetailDialog(
            event = guardTarget,
            onDismiss = { guardTargetKey = null },
            onIgnore = {
                ModuleGuardStore.dismiss(context, guardTarget.appPackage, guardTarget.modulePackage)
                guardTargetKey = null
            },
            onReenable = {
                onReenableGuard(guardTarget)
                guardTargetKey = null
            },
            onOpenLogs = {
                guardTargetKey = null
                onOpenGuardLogs(guardTarget.appPackage, guardTarget.modulePackage)
            },
        )
    }
}

@Composable
private fun RestartDetailDialog(
    request: RestartCenter.Request,
    busy: Boolean,
    onDismiss: () -> Unit,
    onIgnore: () -> Unit,
    onRestart: () -> Unit,
) {
    val name = if (request.userId == UserDirectory.currentUserId()) {
        request.label
    } else {
        request.label + " · " + UserDirectory.labelOf(request.userId)
    }
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.home_restart_title, name),
        actions = listOf(
            DialogAction(stringResource(R.string.home_banner_ignore), enabled = !busy, onClick = onIgnore),
            DialogAction(stringResource(R.string.home_banner_restart), enabled = !busy, onClick = onRestart),
        ),
        dismissible = !busy,
    ) {
        Text(
            text = request.reason,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun GuardDetailDialog(
    event: ModuleGuardStore.Event,
    onDismiss: () -> Unit,
    onIgnore: () -> Unit,
    onReenable: () -> Unit,
    onOpenLogs: () -> Unit,
) {
    val hasCrash = event.crashSignal.isNotBlank() ||
        event.crashFaultAddr.isNotBlank() ||
        event.crashTopFrame.isNotBlank() ||
        event.crashTopModule.isNotBlank()
    val reason = if (event.scopeWritten) {
        stringResource(R.string.home_guard_reason_scope_written, event.moduleLabel, event.appLabel)
    } else {
        stringResource(R.string.home_guard_reason_scope_failed, event.moduleLabel, event.appLabel)
    }
    XPatchDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.home_guard_detail_title, event.appLabel),
        actions = listOf(
            DialogAction(stringResource(R.string.home_banner_ignore), onClick = onIgnore),
            DialogAction(stringResource(R.string.home_guard_reenable), onClick = onReenable),
        ),
    ) {
        Text(
            text = stringResource(R.string.home_guard_last_crash),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(Space.xs))
        if (hasCrash) {
            if (event.crashSignal.isNotBlank()) {
                Text(
                    text = event.crashSignal,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            if (event.crashFaultAddr.isNotBlank()) {
                Text(
                    text = stringResource(R.string.home_guard_fault_addr, event.crashFaultAddr),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (event.crashTopFrame.isNotBlank()) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    text = stringResource(R.string.home_guard_top_frame, event.crashTopFrame),
                    style = MiuixTheme.textStyles.footnote2.copy(fontFamily = FontFamily.Monospace),
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(xpShape(Radius.tag))
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = Space.s, vertical = Space.xs),
                )
            } else if (event.crashTopModule.isNotBlank()) {
                Spacer(Modifier.height(Space.xs))
                Text(
                    text = stringResource(R.string.home_guard_top_module_attribution, event.crashTopModule),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else {
            Text(
                text = stringResource(R.string.home_guard_no_crash),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(Space.m))
        Text(
            text = stringResource(R.string.home_guard_cause),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            text = reason,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(Space.s))
        Text(
            text = stringResource(R.string.home_view_full_log),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.primary,
            modifier = Modifier
                .clip(xpShape(Radius.tag))
                .clickable(onClick = onOpenLogs)
                .padding(vertical = Space.xs),
        )
    }
}

@Composable
private fun HiddenAppEntry(app: AppInfo, onInstall: (AppInfo) -> Unit) {
    EntryRow(
        icon = app.icon,
        title = app.label,
        subtitle = app.packageName,
        trailing = {
            XpCompactButton(
                text = stringResource(R.string.dialog_install),
                onClick = { onInstall(app) },
            )
        },
    )
}

@Composable
internal fun ShellSettingsRows(
    status: io.xpatch.data.ShellStatus,
    onRequest: () -> Unit,
    onRecheck: () -> Unit,
) {
    SettingItem(
        title = stringResource(R.string.shell_service),
        value = when (status) {
            io.xpatch.data.ShellStatus.READY -> stringResource(R.string.shell_available)
            io.xpatch.data.ShellStatus.NO_PERMISSION -> stringResource(R.string.shell_no_permission)
            io.xpatch.data.ShellStatus.NOT_RUNNING -> stringResource(R.string.shell_not_running)
            io.xpatch.data.ShellStatus.NOT_INSTALLED -> stringResource(R.string.shell_unavailable)
        },
        arrow = true,
        onClick = when (status) {
            io.xpatch.data.ShellStatus.READY,
            io.xpatch.data.ShellStatus.NO_PERMISSION -> onRecheck
            else -> onRequest
        },
    )
}

@Composable
private fun AppEntry(
    app: AppInfo,
    moduleCount: Int,
    onOpen: (AppInfo) -> Unit,
    onOpenLogs: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberShowMessage()
    var menuOpen by remember { mutableStateOf(false) }

    val versionLine = if (app.versionCode > 0) {
        "${app.versionName} (${app.versionCode}) · ${stringResource(R.string.home_modules_count, moduleCount)}"
    } else {
        "${app.versionName} · ${stringResource(R.string.home_modules_count, moduleCount)}"
    }

    Box {
        EntryRow(
            icon = app.icon,
            title = app.label,
            subtitle = versionLine,
            caption = app.packageName,
            captionMaxLines = Int.MAX_VALUE,
            badge = {
                Spacer(Modifier.width(Space.s))
                XpTag(
                    text = "${app.hookCore ?: stringResource(R.string.home_unknown_hook_core)} · v${app.runtimeVersion}",
                    color = MiuixTheme.colorScheme.onPrimaryContainer,
                    container = MiuixTheme.colorScheme.primaryContainer.copy(alpha = Alpha.containerSoft),
                )
            },
            onClick = { onOpen(app) },
            onLongClick = { menuOpen = true },
        )
        WindowListPopup(
            show = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            ListPopupColumn {
                val options = listOf(stringResource(R.string.home_menu_module_details), stringResource(R.string.home_menu_runtime_log), stringResource(R.string.home_copy_package))
                options.forEachIndexed { index, label ->
                    DropdownImpl(
                        text = label,
                        optionSize = options.size,
                        isSelected = false,
                        index = index,
                        onSelectedIndexChange = {
                            menuOpen = false
                            when (index) {
                                0 -> onOpen(app)
                                1 -> onOpenLogs()
                                2 -> {
                                    scope.launch {
                                        clipboard.setClipEntry(
                                            ClipEntry(ClipData.newPlainText("XPatch", app.packageName)),
                                        )
                                    }
                                    showMessage(stringResource(R.string.home_copied_package, app.packageName))
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
