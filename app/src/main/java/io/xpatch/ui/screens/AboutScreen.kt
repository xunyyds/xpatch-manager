package io.xpatch.ui.screens

import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import io.xpatch.BuildConfig
import io.xpatch.R
import io.xpatch.data.DownloadCenter
import io.xpatch.data.SettingsStore
import io.xpatch.data.UpdateChecker
import io.xpatch.patch.InstallHelper
import io.xpatch.ui.components.AppIcon
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.MarkdownView
import io.xpatch.ui.components.SettingGroup
import io.xpatch.ui.components.SettingItem
import io.xpatch.ui.components.SettingSwitchItem
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpTag
import io.xpatch.ui.components.rememberMarkdownBlocks
import io.xpatch.ui.format.readableSize
import io.xpatch.ui.theme.Alpha
import io.xpatch.ui.theme.RowMetrics
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.adaptiveDialogListHeight
import io.xpatch.ui.util.rememberListBottomPadding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun AboutScreen(
    onOpenDisclaimer: () -> Unit,
    onOpenAcknowledgements: () -> Unit,
    onOpenReleases: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { SettingsStore(context) }
    var receiveBeta by remember { mutableStateOf(settingsStore.load().receiveBeta) }
    var checking by remember { mutableStateOf(false) }
    var updateState by remember { mutableStateOf<UpdateChecker.CheckResult?>(null) }
    var downloadTaskId by remember { mutableStateOf<Long?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var showBetaConfirm by remember { mutableStateOf(false) }
    val downloadTasks by DownloadCenter.tasks.collectAsState()
    val downloadTask = downloadTaskId?.let { downloadTasks[it] }
    val downloading = downloadTask != null && !downloadTask.done && downloadTask.failed == null
    val downloadPercent = downloadTask?.percent ?: 0

    val appIcon = remember {
        runCatching { context.packageManager.getApplicationIcon(context.packageName) }.getOrNull()
    }
    val status = updateShortStatus(context, checking, updateState)

    fun applyReceiveBeta(enabled: Boolean) {
        receiveBeta = enabled
        settingsStore.setReceiveBeta(enabled)
        updateState = null
    }

    fun checkUpdate() {
        if (checking || downloading) return
        checking = true
        updateState = null
        scope.launch {
            val result = runCatching {
                withTimeoutOrNull(25_000) { UpdateChecker.check(context, force = true) }
            }.getOrNull()
            checking = false
            updateState = result ?: UpdateChecker.CheckResult.Failed(context.getString(R.string.about_check_timeout))
            if (result is UpdateChecker.CheckResult.UpToDate) {
                Toast.makeText(context, context.getString(R.string.about_up_to_date), Toast.LENGTH_SHORT).show()
            } else if (result is UpdateChecker.CheckResult.Failed) {
                Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun startDownload(release: UpdateChecker.ReleaseInfo) {
        if (downloading) return
        if (!InstallHelper.canInstall(context)) {
            Toast.makeText(context, context.getString(R.string.about_need_install_permission), Toast.LENGTH_SHORT).show()
            InstallHelper.openInstallPermission(context)
            return
        }
        downloadTaskId = DownloadCenter.startUpdate(context, release)
        Toast.makeText(context, context.getString(R.string.about_downloading_background), Toast.LENGTH_SHORT).show()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = Space.s,
            bottom = rememberListBottomPadding(false),
        ),
    ) {
        item { AboutHeader(appIcon) }
        item {
            SettingGroup(stringResource(R.string.about_group_version)) {
                SettingItem(
                    title = stringResource(R.string.about_check_updates),
                    value = status,
                    arrow = !checking,
                    onClick = { checkUpdate() },
                )
                SettingItem(
                    title = stringResource(R.string.about_changelog),
                    arrow = true,
                    onClick = onOpenReleases,
                )
                SettingSwitchItem(
                    title = stringResource(R.string.about_receive_beta),
                    checked = receiveBeta,
                    onCheckedChange = { enabled ->
                        if (enabled && !receiveBeta) {
                            showBetaConfirm = true
                        } else {
                            applyReceiveBeta(enabled)
                        }
                    },
                )
                (updateState as? UpdateChecker.CheckResult.Available)?.let { available ->
                    SettingItem(
                        title = stringResource(R.string.about_download_install, available.release.version),
                        subtitle = if (downloading) {
                            stringResource(R.string.about_downloading_percent, downloadPercent)
                        } else {
                            readableSize(available.release.apkSize) + " · " + stringResource(R.string.about_github_releases)
                        },
                        arrow = !downloading,
                        onClick = { startDownload(available.release) },
                    )
                }
            }
        }
        item {
            SettingGroup(stringResource(R.string.about_group_more)) {
                SettingItem(
                    stringResource(R.string.about_disclaimer),
                    arrow = true,
                    onClick = { onOpenDisclaimer() },
                )
                SettingItem(
                    stringResource(R.string.about_project_home),
                    "github.com/xunyyds/xpatch-manager",
                    arrow = true,
                    onClick = { runCatching { uriHandler.openUri(UpdateChecker.REPO_URL) } },
                )
                SettingItem(
                    stringResource(R.string.about_acknowledgements),
                    stringResource(R.string.about_acknowledgements_sub),
                    arrow = true,
                    onClick = { onOpenAcknowledgements() },
                )
                SettingItem(
                    stringResource(R.string.about_open_source_license),
                    stringResource(R.string.about_open_source_license_sub),
                    arrow = true,
                    onClick = { runCatching { uriHandler.openUri(UpdateChecker.REPO_URL + "/blob/main/LICENSE") } },
                )
            }
        }
        item {
            SettingGroup {
                SettingItem(
                    stringResource(R.string.about_user_group),
                    stringResource(R.string.about_user_group_sub),
                    arrow = true,
                    onClick = { runCatching { uriHandler.openUri("https://qm.qq.com/q/fLiqpUojq8") } },
                )
                SettingItem(
                    stringResource(R.string.about_feedback_email),
                    DisclaimerData.CONTACT,
                    arrow = true,
                    onClick = { runCatching { uriHandler.openUri("mailto:" + DisclaimerData.CONTACT) } },
                )
            }
        }
    }

    val available = updateState as? UpdateChecker.CheckResult.Available
    if (available != null && !downloading && updateError == null) {
        XPatchDialog(
            onDismiss = { updateState = null },
            title = stringResource(R.string.about_new_version, available.release.version),
            actions = listOf(
                DialogAction(stringResource(R.string.about_later), onClick = { updateState = null }),
                DialogAction(stringResource(R.string.about_download_install_dialog)) { startDownload(available.release) },
            ),
        ) {
            Text(
                stringResource(R.string.about_current_to_latest, BuildConfig.VERSION_NAME, available.release.version),
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.SemiBold,
            )
            if (available.release.notes.isNotBlank()) {
                Spacer(Modifier.height(Space.s))
                val blocks = rememberMarkdownBlocks(available.release.notes)
                if (blocks.isNotEmpty()) {
                    Column(
                        Modifier
                            .heightIn(max = adaptiveDialogListHeight())
                            .verticalScroll(rememberScrollState()),
                    ) {
                        MarkdownView(blocks = blocks)
                    }
                }
            }
        }
    }

    updateError?.let { message ->
        XPatchDialog(
            onDismiss = { updateError = null },
            title = stringResource(R.string.about_update_failed),
            actions = listOf(DialogAction(stringResource(R.string.about_know_it), onClick = { updateError = null })),
        ) {
            Text(message, style = MiuixTheme.textStyles.body2)
        }
    }

    if (showBetaConfirm) {
        XPatchDialog(
            onDismiss = { showBetaConfirm = false },
            title = stringResource(R.string.about_receive_beta),
            actions = listOf(
                DialogAction(stringResource(R.string.user_picker_cancel), onClick = { showBetaConfirm = false }),
                DialogAction(stringResource(R.string.about_enable)) {
                    showBetaConfirm = false
                    applyReceiveBeta(true)
                },
            ),
        ) {
            Text(stringResource(R.string.about_beta_warning), style = MiuixTheme.textStyles.body2)
        }
    }
}

private fun updateShortStatus(
    context: android.content.Context,
    checking: Boolean,
    state: UpdateChecker.CheckResult?,
): String? = when {
    checking -> context.getString(R.string.about_checking)
    state is UpdateChecker.CheckResult.Available -> "v" + state.release.version
    state is UpdateChecker.CheckResult.UpToDate -> context.getString(R.string.about_already_latest)
    state is UpdateChecker.CheckResult.Failed -> context.getString(R.string.about_failed)
    else -> null
}

@Composable
private fun AboutHeader(appIcon: Drawable?) {
    val primary = MiuixTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Space.m),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(appIcon, size = RowMetrics.iconHero.value.toInt())
        Spacer(Modifier.height(Space.l))
        Text(
            "XPatch",
            style = MiuixTheme.textStyles.headline1,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(Space.s))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            AboutPill("v" + BuildConfig.VERSION_NAME, primary)
            AboutPill("GPL-3.0", primary)
        }
    }
}

@Composable
private fun AboutPill(text: String, color: Color) {
    XpTag(
        text = text,
        color = color,
        container = color.copy(alpha = Alpha.subtleSurface),
    )
}
