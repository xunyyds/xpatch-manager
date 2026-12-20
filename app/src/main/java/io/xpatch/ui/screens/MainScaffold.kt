package io.xpatch.ui.screens

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.xpatch.BuildConfig
import io.xpatch.data.BackupArchive
import io.xpatch.data.CrashStore
import io.xpatch.data.DiagLog
import io.xpatch.data.DownloadCenter
import io.xpatch.data.EnvInfoCollector
import io.xpatch.data.ExportStore
import io.xpatch.data.HostCrashImporter
import io.xpatch.data.ManagerServices
import io.xpatch.data.ModuleApiStore
import io.xpatch.data.ModuleGuardStore
import io.xpatch.data.ModuleUpdate
import io.xpatch.data.OnlinePackageStore
import io.xpatch.data.PatchExportRef
import io.xpatch.data.PermissionCenter
import io.xpatch.data.RepoStore
import io.xpatch.data.RestartCenter
import io.xpatch.data.RuntimeLogStore
import io.xpatch.data.SettingsStore
import io.xpatch.data.ShellStatus
import io.xpatch.data.SoftwareSource
import io.xpatch.data.ThemeColor
import io.xpatch.data.UpdateChecker
import io.xpatch.data.UserDirectory
import io.xpatch.data.UserSelectionStore
import io.xpatch.model.AppInfo
import io.xpatch.model.ModuleInfo
import io.xpatch.patch.InstallHelper
import io.xpatch.patch.InstallLaunch
import io.xpatch.patch.PatchFingerprint
import io.xpatch.patch.PatchOptions
import io.xpatch.patch.PatchService
import io.xpatch.patch.SilentInstaller
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.LiquidBottomTabs
import io.xpatch.ui.components.PatchProgress
import io.xpatch.ui.components.PatchProgressDialog
import io.xpatch.ui.components.RestartListRows
import io.xpatch.ui.components.StandardBottomBar
import io.xpatch.ui.components.UserTargetDialog
import io.xpatch.ui.components.UserTargetRows
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpBanner
import io.xpatch.ui.components.XpDiagnosticDialog
import io.xpatch.ui.components.rememberDownloadFlight
import io.xpatch.ui.components.userTargetText
import io.xpatch.ui.format.formatDateTime
import io.xpatch.ui.format.formatVersion
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.ListMetrics
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.Motion
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.StrokeWidth
import io.xpatch.ui.theme.xpShape
import io.xpatch.ui.util.AdaptiveWidth
import io.xpatch.ui.util.LocalBottomBarPadding
import io.xpatch.ui.util.LocalPageKey
import io.xpatch.ui.util.LocalScrollStateStore
import io.xpatch.ui.util.ScrollStateStore
import io.xpatch.ui.util.rememberShowMessage
import java.io.BufferedOutputStream
import java.io.BufferedWriter
import java.io.File
import java.io.OutputStreamWriter
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.FloatingActionButton as MiuixFloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowListPopup

@Composable
fun MainScaffold(
    onlineTaskRequest: Int = -1,
    onOnlineTaskHandled: () -> Unit = {},
    onThemeModeChange: (Int) -> Unit = {},
    onThemeColorChange: (ThemeColor) -> Unit = {},
    onCustomSeedChange: (Long) -> Unit = {},
    onMonetChange: (Boolean) -> Unit = {},
    onPaletteStyleChange: (Int) -> Unit = {},
    onOledDarkChange: (Boolean) -> Unit = {},
    onOnboardingDone: () -> Unit = {},
) {
    val context = LocalContext.current
    val services = remember { ManagerServices.of(context) }
    val gateways = services
    val centerFactory = remember { CenterFactory(services) }
    val settingsCenter: SettingsCenter = viewModel(factory = centerFactory)
    val catalogCenter: CatalogCenter = viewModel(factory = centerFactory)
    val patchCenter: PatchCenter = viewModel(factory = centerFactory)
    val scopeCenter: ScopeCenter = viewModel(factory = centerFactory)
    val logsCenter: LogsCenter = viewModel(factory = centerFactory)
    val repoCenter: RepoCenter = viewModel(factory = centerFactory)
    val onlineCenter: OnlineCenter = viewModel(factory = centerFactory)
    val historyCenter: HistoryCenter = viewModel(factory = centerFactory)
    val exportCenter: ExportCenter = viewModel(factory = centerFactory)
    val catalogState by catalogCenter.state.collectAsState()
    val repository = services.repository
    val settingsStore = services.settingsStore
    val repoStore = services.repoStore
    val backupArchive = services.backupArchive
    val exportStore = services.exportStore
    val patchService = services.patchService
    val signatureStore = services.signatureStore
    val historyStore = services.historyStore
    val historyState by historyCenter.snapshot.collectAsState()
    val currentRecordId by historyCenter.currentRecordId.collectAsState()
    val scope = rememberCoroutineScope()

    val nav = rememberNavigator()
    val navFlowKey = navFlowKeyOf(nav.page, nav.tab)
    var lastNavFlowKey by remember { mutableStateOf(navFlowKey) }
    LaunchedEffect(navFlowKey) {
        if (navFlowKey != lastNavFlowKey) {
            lastNavFlowKey = navFlowKey
            RestartCenter.flush(showDialog = true)
        }
    }
    val scrollStore = remember { ScrollStateStore() }
    val saveableStateHolder = rememberSaveableStateHolder()
    val retainedKeys = remember { mutableSetOf<String>() }
    val clipboard = LocalClipboard.current
    val uriHandler = LocalUriHandler.current
    val showMessage = rememberShowMessage()
    val logsState = remember { LogsState() }
    var logDetailState by remember { mutableStateOf(LogDetailState()) }
    val logDetailList = androidx.compose.foundation.lazy.rememberLazyListState()
    val logsStateHolder by logsCenter.state.collectAsState()
    val logsRefreshing = logsStateHolder.refreshing
    val logsRuntime = logsStateHolder.runtime
    var homeRefreshing by remember { mutableStateOf(false) }
    val shellState by services.registry.state.collectAsState()
    var modulesRefreshing by remember { mutableStateOf(false) }
    var pendingExportFileName by remember { mutableStateOf<String?>(null) }
    var pendingLogText by remember { mutableStateOf<String?>(null) }
    var restoreInFlight by remember { mutableStateOf(false) }
    var pendingLogStream by remember {
        mutableStateOf<(suspend ((String) -> Unit) -> Unit)?>(null)
    }
    var pendingLogArchive by remember { mutableStateOf<(suspend () -> File)?>(null) }
    val labelCache = remember { ConcurrentHashMap<String, String>() }
    val labelOf: (String) -> String = { packageName ->
        labelCache.getOrPut(packageName) {
            runCatching {
                val info = context.packageManager.getApplicationInfo(packageName, 0)
                context.packageManager.getApplicationLabel(info).toString()
            }.getOrDefault(packageName)
        }
    }
    var query by remember { mutableStateOf("") }
    var pickerQuery by remember { mutableStateOf("") }
    var scopeQuery by remember { mutableStateOf("") }
    var scopeSort by remember { mutableIntStateOf(0) }
    var scopeReversed by remember { mutableStateOf(false) }
    val scopeListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val includeSystem = catalogState.includeSystem
    var showAddMenu by remember { mutableStateOf(false) }
    val patchState by patchCenter.state.collectAsState()
    val busyText = patchState.busyText
    val patchRunning = patchState.running
    val patchProgress = patchState.progress
    val patchFailure = patchState.failure
    val patchLog = patchState.log
    val appendLog: (String) -> Unit = { line -> patchCenter.appendLog(line) }
    val result = patchState.result
    val failure = patchState.pageFailure
    val pendingInstall = patchState.pendingInstall
    val pendingInstallUsers = patchState.pendingInstallUsers
    val showPendingUserDialog = patchState.showPendingUserDialog
    val confirmInstall = patchState.confirmInstall
    val pendingUninstall = patchState.pendingUninstall
    val uninstallingTarget = patchState.uninstallingTarget
    val installBlocked = patchState.installBlocked
    var pendingUserInstall by remember { mutableStateOf<AppInfo?>(null) }
    val users = catalogState.users
    val usersInstalledIn = catalogState.usersInstalledIn
    val selectionStore = services.selectionStore
    val homeUser = catalogState.homeUser
    val moduleUser = catalogState.moduleUser
    val logsUser = catalogState.logsUser
    val activeLogStore = remember(logsUser) {
        RuntimeLogStore(
            userId = logsUser,
            pfdReader = services.registry.shell::openRead,
            context = services.context,
        )
    }

    val patchedApps = catalogState.patchedApps
    val modules = catalogState.modules
    val userRefreshTick = catalogState.userRefreshTick
    val catalogReady = catalogState.catalogReady
    val catalogRequests = remember { Channel<Unit>(Channel.CONFLATED) }
    var catalogNeedsScan by remember { mutableStateOf(false) }
    var catalogForceScan by remember { mutableStateOf(false) }
    val requestCatalogRefresh: (Boolean, Boolean) -> Unit = { scan, force ->
        catalogNeedsScan = catalogNeedsScan || scan
        catalogForceScan = catalogForceScan || force
        catalogRequests.trySend(Unit)
    }
    val settings by settingsCenter.settings.collectAsState()
    val signatures by settingsCenter.signatures.collectAsState()
    val defaultSignatureId by settingsCenter.defaultSignatureId.collectAsState()
    var diagLogUnwritable by remember { mutableStateOf(settings.diagLogUnwritable) }
    val onboardingDone = settings.onboardingDone
    if (!onboardingDone) {
        OnboardingScreen(
            onAcceptDisclaimer = {
                settingsCenter.setDisclaimerAcceptedAt(System.currentTimeMillis())
            },
            onComplete = {
                settingsCenter.setOnboardingDone(true)
                onOnboardingDone()
            },
            onExit = { (context as? android.app.Activity)?.finish() },
        )
        return
    }
    var startupUpdate by remember { mutableStateOf<UpdateChecker.ReleaseInfo?>(null) }
    var startupPrompted by remember { mutableStateOf(false) }
    LaunchedEffect(onboardingDone) {
        if (!onboardingDone || startupPrompted) return@LaunchedEffect
        val result = runCatching {
            withTimeoutOrNull(20_000) { UpdateChecker.check(context, force = false) }
        }.getOrNull()
        if (result is UpdateChecker.CheckResult.Available) {
            startupPrompted = true
            startupUpdate = result.release
        }
    }
    val crashTick = logsStateHolder.crashTick
    val repoState by repoCenter.state.collectAsState()
    val repoModules = repoState.modules
    val repoBusy = repoState.busy
    val onlineState by onlineCenter.state.collectAsState()
    val onlineApp = onlineState.app
    val onlineVersions = onlineState.versions
    val onlinePrompt = onlineState.prompt
    val onlineProgress = onlineState.progress
    val onlineCapsule = onlineState.capsule
    val onlineFailedUrl = onlineState.failedUrl
    val onlineFailedDetailUrl = onlineState.failedDetailUrl
    val onlineNotice = onlineState.notice
    val onlineTargetPending = onlineState.targetPending
    val onlineUseOnlyDownload = onlineState.useOnlyDownload
    val onlineEntries = onlineState.entries
    var historyTab by remember { mutableIntStateOf(0) }
    val onlineVersionsById = onlineCenter.versionsById
    var token by remember { mutableIntStateOf(0) }
    LaunchedEffect(token) {
        diagLogUnwritable = withContext(Dispatchers.IO) { settingsStore.load().diagLogUnwritable }
    }
    val homeSplit by produceState(
        initialValue = HomeSplit(emptyList(), emptyList()),
        patchedApps,
        homeUser,
        userRefreshTick,
    ) {
        value = withContext(Dispatchers.IO) {
            val visible = services.userPackages
                .visibleIn(homeUser, patchedApps.map { it.packageName })
            if (visible == null) {
                HomeSplit(visible = patchedApps, hidden = emptyList())
            } else {
                HomeSplit(
                    visible = patchedApps.filter { it.packageName in visible },
                    hidden = patchedApps.filter { it.packageName !in visible },
                )
            }
        }
    }
    val homeScopeCounts by produceState(
        initialValue = emptyMap<String, Int>(),
        patchedApps,
        homeUser,
        userRefreshTick,
    ) {
        value = withContext(Dispatchers.IO) {
            if (homeUser == UserDirectory.currentUserId()) {
                emptyMap()
            } else {
                val store = services.scopeStoreOf(homeUser)
                patchedApps.associate { it.packageName to store.countModules(it.packageName) }
            }
        }
    }
    val modulesForUser by produceState(
        initialValue = emptyList<ModuleInfo>(),
        modules,
        moduleUser,
        patchedApps,
        userRefreshTick,
    ) {
        value = withContext(Dispatchers.IO) {
            val store = if (moduleUser == UserDirectory.currentUserId()) null else services.scopeStoreOf(moduleUser)
            if (store == null) {
                modules
            } else {
                val patched = patchedApps.mapTo(HashSet()) { it.packageName }
                modules.map { module ->
                    module.copy(enabledApps = store.appsOf(module.packageName).count { it in patched })
                }
            }
        }
    }
    val exportTarget by exportCenter.target.collectAsState()
    val exportChecked by exportCenter.checked.collectAsState()
    LaunchedEffect(settings.exportTreeUri, token) {
        exportCenter.refreshTarget(settings.exportTreeUri)
    }
    val syncScopeFile: (String, Int) -> Unit = { appPackage, userId ->
        scopeCenter.syncScopeFile(appPackage, userId)
    }
    val setScopeFor: (String, String, Boolean, Int) -> Unit = { modulePackage, appPackage, inScope, userId ->
        scopeCenter.setScopeFor(modulePackage, appPackage, inScope, userId)
        token++
    }

    val startPatch: suspend (PatchTarget, PatchOptions) -> Unit = { target, options ->
        settingsCenter.update {
            it.copy(
                hookCore = options.hookCore,
                signatureBypassLevel = options.bypassLevel,
                injectSignature = options.injectSignature,
                fileProvider = options.fileProvider,
                forceOverwrite = options.forceOverwrite,
                sigMode = options.sigMode,
                injectObfuscate = options.obfuscate,
                injectKeepCrashPermission = options.obfuscateKeepCrashPermission,
            )
        }
        patchCenter.startPatch(target, options)
        historyCenter.refresh()
        token++
    }

    val openApkFile: (File) -> Unit = { file ->
        scope.launch {
            patchCenter.setBusy("正在读取 APK…")
            val info = withContext(Dispatchers.IO) {
                runCatching {
                    context.packageManager.getPackageArchiveInfo(
                        file.absolutePath,
                        0,
                    )?.apply { applicationInfo?.sourceDir = file.absolutePath }
                }.getOrNull()
            }
            patchCenter.setBusy(null)
            if (info == null) {
                patchCenter.setPageFailure("无法读取该 APK 的信息，文件可能已损坏")
            } else {
                val app = AppInfo(
                    packageName = info.packageName,
                    label = info.applicationInfo?.loadLabel(context.packageManager).toString(),
                    versionName = info.versionName.orEmpty(),
                    isSystem = false,
                    enabledModules = 0,
                    iconLoader = { info.applicationInfo?.loadIcon(context.packageManager) },
                    apkPath = file.absolutePath,
                    versionCode = @Suppress("DEPRECATION") info.versionCode.toLong(),
                )
                nav.replace(
                    Page.Config(
                        PatchTarget.FromFile(
                            file = file,
                            label = app.label,
                            packageName = app.packageName,
                            versionName = app.versionName,
                            versionCode = app.versionCode,
                            icon = app.icon,
                        ),
                    ),
                )
            }
        }
    }

    val openApkStream: (() -> java.io.InputStream?) -> Unit = { openInput ->
        scope.launch {
            patchCenter.setBusy("正在读取 APK…")
            val file = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "input").apply { mkdirs() }
                val target = File(dir, "picked.apk")
                runCatching {
                    openInput()?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                target
            }
            patchCenter.setBusy(null)
            if (!file.isFile || file.length() == 0L) {
                patchCenter.setPageFailure("读取所选文件失败")
                return@launch
            }
            openApkFile(file)
        }
    }

    val apkPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        openApkStream { context.contentResolver.openInputStream(uri) }
    }

    val pendingBackupScopeKeys by exportCenter.pendingBackupScopeKeys.collectAsState()
    val pendingRestorePath by exportCenter.pendingRestorePath.collectAsState()
    val pendingRestorePreview by exportCenter.pendingRestorePreview.collectAsState()
    LaunchedEffect(pendingRestorePath) {
        val path = pendingRestorePath ?: return@LaunchedEffect
        if (pendingRestorePreview != null) return@LaunchedEffect
        val preview = withContext(Dispatchers.IO) {
            val file = File(path)
            if (file.isFile) backupArchive.inspect(file) else null
        }
        if (preview == null) {
            exportCenter.setPendingRestorePath(null)
            withContext(Dispatchers.IO) { runCatching { File(path).delete() } }
            patchCenter.setPageFailure("无法识别该备份文件")
        } else {
            exportCenter.setPendingRestorePreview(preview)
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExportStore.MIME_ZIP),
    ) { uri ->
        val scopes = BackupArchive.Scope.ofKeys(pendingBackupScopeKeys)
        exportCenter.clearPendingBackupScopeKeys()
        if (uri == null) return@rememberLauncherForActivityResult
        if (scopes.isEmpty()) {
            scope.launch(Dispatchers.IO) { exportStore.delete(uri.toString()) }
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            patchCenter.setBusy("正在备份数据…")
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        backupArchive.write(output, scopes)
                    } ?: error("无法写入备份文件")
                }
            }
            patchCenter.setBusy(null)
            outcome.onSuccess {
                DiagLog.add(1, 4)
            }.onFailure {
                withContext(Dispatchers.IO) { exportStore.delete(uri.toString()) }
                DiagLog.add(3, 4)
                patchCenter.setPageFailure("备份失败：" + (it.message ?: "未知错误"))
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            patchCenter.setBusy("正在读取备份…")
            val staged = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "restore").apply {
                        deleteRecursively()
                        mkdirs()
                    }
                    val target = File(dir, "picked-backup")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("无法读取所选文件")
                    target
                }
            }
            patchCenter.setBusy(null)
            staged.onSuccess { file -> exportCenter.setPendingRestorePath(file.absolutePath) }
                .onFailure { patchCenter.setPageFailure("读取备份失败：" + (it.message ?: "未知错误")) }
        }
    }

    pendingRestorePreview?.let { preview ->
        val dismissRestore: () -> Unit = {
            exportCenter.setPendingRestorePreview(null)
            pendingRestorePath?.let { path -> scope.launch(Dispatchers.IO) { runCatching { File(path).delete() } } }
            exportCenter.setPendingRestorePath(null)
        }
        XPatchDialog(
            onDismiss = dismissRestore,
            title = "从备份恢复",
            actions = listOf(
                DialogAction("取消", onClick = dismissRestore),
                DialogAction("恢复", destructive = true) {
                    val path = pendingRestorePath
                    val scopeRestored = preview.scopes.contains(BackupArchive.Scope.SCOPE)
                    exportCenter.setPendingRestorePreview(null)
                    exportCenter.setPendingRestorePath(null)
                    if (path != null) {
                        scope.launch {
                            patchCenter.setBusy("正在恢复备份…")
                            val previousTargets = withContext(Dispatchers.IO) {
                                runCatching {
                                    services.scopeStoreOf(UserDirectory.currentUserId()).exportAll().values.flatten().toSet()
                                }.getOrDefault(emptySet())
                            }
                            val outcome = withContext(Dispatchers.IO) {
                                runCatching { backupArchive.restore(File(path)) }
                            }
                            outcome.onSuccess { restored ->
                                DiagLog.add(if (restored.ok) 1 else 3, 5)
                                val reloaded = settingsStore.load()
                                settingsCenter.reload()
                                onThemeModeChange(reloaded.themeMode)
                                onThemeColorChange(reloaded.themeColor)
                                onCustomSeedChange(reloaded.customSeed)
                                onMonetChange(reloaded.monet)
                                onPaletteStyleChange(reloaded.paletteStyle)
                                onOledDarkChange(reloaded.oledDark)
                                settingsCenter.reloadSignatures()
                                repository.invalidate()
                                repoStore.invalidate()
                                historyStore.invalidate()
                                historyCenter.refresh()
                                token++
                                if (scopeRestored) {
                                    patchCenter.setBusy("正在同步作用域…")
                                    val synced = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val current = services.scopeStoreOf(UserDirectory.currentUserId()).exportAll()
                                                .values.flatten().toSet()
                                            val targets = previousTargets + current
                                            val failed = services.scopeWriter.syncAll(targets) { }
                                            targets.size to failed
                                        }
                                    }
                                    synced.onSuccess { (_, failed) ->
                                        DiagLog.add(if (failed > 0) 3 else 1, 6)
                                    }.onFailure {
                                        DiagLog.add(3, 6)
                                    }
                                    patchCenter.setBusy(null)
                                } else {
                                    patchCenter.setBusy(null)
                                }
                                if (!restored.ok) {
                                    patchCenter.setPageFailure("恢复未完全成功：" + (
                                            restored.warnings.firstOrNull() ?: restored.summary
                                            ),
                                    )
                                }
                            }.onFailure {
                                patchCenter.setBusy(null)
                                DiagLog.add(3, 5)
                                patchCenter.setPageFailure("恢复失败：" + (it.message ?: "未知错误"))
                            }
                            runCatching { File(path).delete() }
                        }
                    }
                },
            ),
        ) {
            Text(
                "ZIP 备份 · XPatch " + preview.versionName,
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
            )
            if (preview.createdAt > 0) {
                Text(
                    formatDateTime(preview.createdAt),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(Space.s))
            preview.scopes.forEach { item ->
                val count = preview.counts[item.key] ?: 0
                Text(
                    "· " + item.title + (if (count > 0) " " + count + " 项" else ""),
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
            Spacer(Modifier.height(Space.s))
            Text(
                "覆盖当前对应数据，不可撤销",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.error,
            )
        }
    }

    val exportDirLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val target = withContext(Dispatchers.IO) { exportStore.saveTarget(uri.toString()) }
            if (target == null) {
                DiagLog.add(3, 7)
                patchCenter.setPageFailure("无法写入所选目录")
                return@launch
            }
            settingsCenter.reload()
            token++
        }
    }

    val logExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val text = pendingLogText
        val stream = pendingLogStream
        val archive = pendingLogArchive
        pendingLogText = null
        pendingLogStream = null
        pendingLogArchive = null
        val name = pendingExportFileName
        pendingExportFileName = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (text == null && stream == null && archive == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (archive != null) {
                        val file = archive()
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            file.inputStream().use { input -> input.copyTo(output) }
                        }
                        runCatching { file.delete() }
                        return@withContext
                    }
                    val baseName = (name ?: "xpatch-logs").removeSuffix(".zip").removeSuffix(".txt")
                    val extras = buildMap {
                        put(
                            "Shizuku",
                            when {
                                shellState.granted -> "已连接并授权"
                                shellState.available -> "可连接未授权"
                                else -> "不可用"
                            },
                        )
                        put("运行日志快照条数", (logsRuntime.snapshot?.totalLoaded ?: 0).toString())
                        put(
                            "运行日志文件数",
                            (logsRuntime.snapshot?.fileCount ?: 0).toString() +
                                "（已加载 " + (logsRuntime.snapshot?.loadedFiles ?: 0) + "）",
                        )
                    }
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                            fun putEntry(entryName: String, content: String) {
                                zip.putNextEntry(ZipEntry(entryName))
                                zip.write(content.toByteArray(Charsets.UTF_8))
                                zip.closeEntry()
                            }
                            if (stream != null) {
                                zip.putNextEntry(ZipEntry("logs/" + baseName + ".log"))
                                val buffered = BufferedWriter(
                                    OutputStreamWriter(zip, Charsets.UTF_8),
                                    64 * 1024,
                                )
                                var first = true
                                stream { line ->
                                    if (!first) buffered.write("\n")
                                    buffered.write(line)
                                    first = false
                                }
                                buffered.flush()
                                zip.closeEntry()
                            } else {
                                putEntry("logs/" + baseName + ".log", text.orEmpty())
                            }
                            putEntry("environment-info.txt", EnvInfoCollector.collect(context, extras))
                            CrashStore.lastCrashFile(context)?.let { crash ->
                                runCatching {
                                    zip.putNextEntry(ZipEntry("last-crash.txt"))
                                    crash.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                }
                            }
                        }
                    }
                }
            }.onSuccess {
                DiagLog.add(1, 7)
            }.onFailure {
                patchCenter.setPageFailure("日志导出失败：" + (it.message ?: "未知错误"))
                DiagLog.add(3, 7)
            }
        }
    }

    val loadRuntimeLogs: (Int) -> Unit = { requestUser ->
        logsCenter.loadRuntimeLogs(requestUser)
    }

    LaunchedEffect(logsUser) {
        logsCenter.restoreCached(logsUser)
    }

    LaunchedEffect(logsUser, logsRuntime) {
        logsCenter.rememberCache(logsUser)
    }

    LaunchedEffect(logsUser, crashTick) {
        logsCenter.refreshCrashes(logsUser)
    }

    val loadMoreRuntimeLogs: suspend () -> Unit = {
        logsCenter.loadMoreRuntimeLogs(logsUser)
    }

    LaunchedEffect(Unit) {
        logsCenter.setHasAccess(activeLogStore.hasAccess())
    }

    LaunchedEffect(repository) {
        for (request in catalogRequests) {
            catalogCenter.setCatalogLoading(true)
            val scan = catalogNeedsScan
            val force = catalogForceScan
            catalogNeedsScan = false
            catalogForceScan = false
            try {
                if (scan) {
                    withContext(Dispatchers.IO) {
                        services.userPackages.refreshAll(users.map { it.id })
                    }
                }
                val loaded = if (scan) repository.refresh(force) else repository.loadOverview()
                if (!catalogNeedsScan && !catalogForceScan) {
                    val initialSync = !catalogReady && loaded.packageScanComplete
                    catalogCenter.applyCatalog(loaded)
                    val syncTargets = loaded.affectedScopeApps.toMutableSet()
                    if (initialSync) {
                        val initialTargets = loaded.patchedApps.map { it.packageName }
                        withContext(Dispatchers.IO) { repository.requestScopeSync(initialTargets) }
                        syncTargets.addAll(initialTargets)
                    }
                    val owner = UserDirectory.currentUserId()
                    syncTargets.forEach { target -> scopeCenter.syncScopeFile(target, owner) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                DiagLog.add(3, 20)
                appendLog("目录刷新失败：" + (error.message ?: "未知错误"))
            } finally {
                if (!catalogNeedsScan && !catalogForceScan) {
                    catalogCenter.setCatalogLoading(false)
                    homeRefreshing = false
                    modulesRefreshing = false
                }
            }
        }
    }

    LaunchedEffect(token) {
        requestCatalogRefresh(false, false)
    }

    LaunchedEffect(catalogReady, modules, patchedApps, nav.page) {
        if (!catalogReady) return@LaunchedEffect
        when (val current = nav.page) {
            is Page.ModuleScope -> if (modules.none { it.packageName == current.module.packageName }) {
                nav.select(Tab.Modules)
            }
            is Page.ModuleDetail -> if (modules.none { it.packageName == current.module.packageName }) {
                nav.select(Tab.Modules)
            }
            is Page.AppScope -> if (patchedApps.none { it.packageName == current.app.packageName }) {
                nav.select(Tab.Home)
            }
            else -> Unit
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                services.registry.refresh()
                catalogCenter.refreshUsers()
                val access = activeLogStore.hasAccess()
                val hadAccess = logsRuntime.hasAccess
                logsCenter.setHasAccess(access)
                if (access && (logsRuntime.snapshot == null || !hadAccess) && !logsRefreshing) {
                    loadRuntimeLogs(logsUser)
                }
                requestCatalogRefresh(true, false)
            } else if (event == Lifecycle.Event.ON_STOP) {
                if ((lifecycleOwner as? Activity)?.isChangingConfigurations != true) {
                    RestartCenter.flush(showDialog = false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context, repository) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                val packageName = intent.data?.schemeSpecificPart ?: return
                val replacing = intent.action == Intent.ACTION_PACKAGE_REMOVED &&
                    intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
                if (intent.action == Intent.ACTION_PACKAGE_REMOVED) {
                    repository.onPackageRemoved(packageName, replacing)
                } else {
                    repository.onPackageChanged(packageName)
                }
                labelCache.remove(packageName)
                services.userPackages.invalidate()
                if (!replacing) requestCatalogRefresh(true, true)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(nav.tab) {
        if (nav.tab == Tab.Logs) {
            logsState.tab = LogsTab.Runtime
            if (logsRuntime.snapshot == null && !logsRefreshing) {
                loadRuntimeLogs(logsUser)
            }
        }
    }

    BackHandler(enabled = nav.canBack) { nav.back() }

    val title: String = when (val current = nav.page) {
        is Page.Home -> when (nav.tab) {
            Tab.Home -> "首页"
            Tab.Modules -> "模块"
            Tab.Logs -> "日志"
            Tab.Settings -> "设置"
        }
        is Page.Picker -> "选择应用"
        is Page.FileBrowser -> "选择 APK 文件"
        is Page.Signatures -> "签名管理"
        is Page.AppearanceSettings -> "外观"
        is Page.Users -> "用户"
        is Page.Releases -> "更新日志"
        is Page.Config -> "Patch 配置"
        is Page.ModuleScope -> current.module.label
        is Page.AppScope -> current.app.label
        is Page.ModuleDetail -> current.module.label
        is Page.Repo -> "模块仓库"
        is Page.RepoDownloads -> "下载管理"
        is Page.OnlineDownloads -> "下载管理"
        is Page.RepoDetail -> current.module.name
        is Page.PatchHistory -> if (historyTab == 1) "原包" else "打包历史"
        is Page.About -> "关于"
        is Page.Disclaimer -> "免责声明"
        is Page.Acknowledgements -> AcknowledgementsData.TITLE
        is Page.LogModule -> if (current.framework) LogLayer.Framework.label
        else labelOf(current.module)
    }

    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.background)
    val miuixBehavior = MiuixScrollBehavior()
    val scrollConnection = miuixBehavior.nestedScrollConnection

    val openStorageSettings: () -> Unit = {
        PermissionCenter.openSettingsPage(context, PermissionCenter.Id.ALL_FILES) { message ->
            if (message != null) showMessage(message)
        }
    }

    val applyOnlineTarget: (PatchTarget, File) -> Unit = apply@{ target, file ->
        onlineCenter.setCapsule(OnlineCapsuleState.DONE)
        val label = when (target) {
            is PatchTarget.Installed -> target.app.label
            is PatchTarget.FromFile -> target.label
        }
        val fromFile = PatchTarget.FromFile(
            file = file,
            label = label,
            packageName = patchPackageName(target).takeIf { it.isNotBlank() },
            versionName = patchVersionName(target),
            versionCode = patchVersionCode(target),
            icon = when (target) {
                is PatchTarget.Installed -> target.app.icon
                is PatchTarget.FromFile -> target.icon
            },
        )
        nav.navigate(Page.Config(fromFile))
        showMessage("已切换在线原包")
    }

    val installerLabel = remember(settings.installerPackage) {
        if (settings.installerPackage.isBlank()) "系统默认"
        else InstallHelper.installerLabel(context, settings.installerPackage)
    }

    val fallbackModuleInstall: (String, File, String) -> Unit = { _, file, pkg ->
        if (!InstallHelper.canInstall(context)) {
            patchCenter.setInstallBlocked(InstallBlock(pkg))
        } else {
            when (InstallHelper.installWithPreferred(context, file, settings.installerPackage)) {
                InstallLaunch.LAUNCHED -> Unit
                InstallLaunch.LAUNCHED_FALLBACK -> showMessage("指定安装器不可用，已使用系统安装器")
                InstallLaunch.NO_INSTALLER -> showMessage("无可用安装器")
            }
        }
    }

    val installModuleFile: (String, File, String) -> Unit = { name, file, pkg ->
        fallbackModuleInstall(name, file, pkg)
    }

    val fallbackInstall: (PatchService.Outcome) -> Unit = fallback@{ outcome ->
        if (!InstallHelper.canInstall(context)) {
            patchCenter.setInstallBlocked(InstallBlock(outcome.packageName))
            return@fallback
        }
        when (InstallHelper.installWithPreferred(context, outcome.apk, settings.installerPackage)) {
            InstallLaunch.LAUNCHED -> Unit
            InstallLaunch.LAUNCHED_FALLBACK -> showMessage("指定安装器不可用，已使用系统安装器")
            InstallLaunch.NO_INSTALLER -> showMessage("无可用安装器")
        }
    }

    val installOutcome: (PatchService.Outcome) -> Unit = { outcome ->
        patchCenter.install(outcome)
        token++
    }

    LaunchedEffect(patchCenter) {
        patchCenter.events.collect { event ->
            when (event) {
                is PatchEvent.Installed -> {
                    showMessage(event.message)
                    catalogCenter.bumpRefreshTick()
                    requestCatalogRefresh(true, true)
                }

                is PatchEvent.FallbackInstall -> {
                    if (event.message.isNotEmpty()) showMessage(event.message)
                    fallbackInstall(event.outcome)
                }

                is PatchEvent.RecordSaved -> {
                    historyCenter.setCurrentRecordId(event.recordId)
                    historyCenter.refresh()
                }
            }
        }
    }

    val beginInstall: (PatchService.Outcome, Set<Int>) -> Unit = beginInstall@{ outcome, picked ->
        val users2 = picked.ifEmpty { setOf(UserDirectory.currentUserId()) }
        val matched = InstallHelper.signatureMatches(
            context,
            outcome.packageName,
            InstallHelper.apkCertificate(context, outcome.apk),
        )
        val target = outcome.copy(installUsers = users2)
        patchCenter.setResult(null)
        token++
        if (matched == false) {
            patchCenter.setPendingInstall(target)
            patchCenter.setPendingInstallUsers(users2)
        } else {
            installOutcome(target)
        }
    }

    val uninstallLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { _ ->
        val target = uninstallingTarget
        patchCenter.setUninstallingTarget(null)
        if (target == null) return@rememberLauncherForActivityResult
        val stillInstalled = runCatching {
            context.packageManager.getPackageInfo(target.packageName, 0)
        }.isSuccess
        if (stillInstalled) {
            patchCenter.setPendingInstall(target)
            return@rememberLauncherForActivityResult
        }
        repository.onPackageChanged(target.packageName)
        requestCatalogRefresh(true, true)
        token++
        installOutcome(target)
    }

    val repoSnapshot = produceState(
        initialValue = RepoInstallSnapshot.Empty,
        token,
        repoModules,
        patchedApps,
    ) {
        value = withContext(Dispatchers.IO) {
            buildRepoSnapshot(context, repoStore, repoModules, patchedApps)
        }
    }

    LaunchedEffect(onlineTaskRequest) {
        if (onlineTaskRequest > 0) {
            val id = onlineTaskRequest.toLong()
            val task = DownloadCenter.taskOf(id)
            if (task != null) {
                DownloadCenter.requestOpenDialog(id)
            }
            onOnlineTaskHandled()
        }
    }
    LaunchedEffect(Unit) {
        DownloadCenter.openDialog.collect { id ->
            val task = DownloadCenter.taskOf(id)
            if (task != null && task.kind == DownloadCenter.Kind.ONLINE) {
                val saved = onlineVersionsById[id] ?: DownloadCenter.onlineTaskOf(id)
                if (saved != null) {
                    onlineCenter.setProgress(OnlineProgress(saved.first, saved.second, id))
                }
            }
        }
    }

    val downloadTasks by DownloadCenter.tasks.collectAsState()
    LaunchedEffect(Unit) {
        DownloadCenter.events.collect { event ->
            when (event) {
                is DownloadCenter.Event.ModuleReady -> {
                    showMessage("已下载 " + event.module.name)
                    token++
                }

                is DownloadCenter.Event.Failed -> {
                    DiagLog.add(3, 10)
                    showMessage(event.module?.let { event.message + "：" + it.name } ?: event.message)
                }

                is DownloadCenter.Event.OnlineReady -> {
                    onlineCenter.setCapsule(OnlineCapsuleState.DONE)
                    onlineCenter.bumpDownloadTick()
                    onlineCenter.bumpDownloadDone()
                    val live = onlineCenter.state.value
                    if (!live.useOnlyDownload) {
                        live.targetPending?.let { target ->
                            onlineCenter.setTargetPending(null)
                            applyOnlineTarget(target, event.file)
                        }
                    } else {
                        onlineCenter.setUseOnlyDownload(false)
                        showMessage("原包已保存")
                    }
                }

                is DownloadCenter.Event.OnlineFailed -> {
                    onlineCenter.setCapsule(OnlineCapsuleState.HIDDEN)
                }
            }
        }
    }

    fun currentVersionOf(target: PatchTarget?): String = when (target) {
        is PatchTarget.Installed -> target.app.versionName.orEmpty()
        is PatchTarget.FromFile -> target.versionName.orEmpty()
        else -> ""
    }

    fun buildOnlinePrompt(
        app: OnlinePackageStore.OnlineApp,
        versions: List<OnlinePackageStore.OnlineVersion>,
        target: PatchTarget? = null,
        loading: Boolean = false,
        error: String? = null,
    ): OnlinePrompt {
        val latest = versions.firstOrNull()?.version.orEmpty()
        return OnlinePrompt(app, versions, loading, error, currentVersionOf(target), latest)
    }

    fun showOnlineNotice(title: String, message: String, rawError: String) {
        onlineCenter.setNotice(Triple(title, message, rawError))
    }

    fun reloadOnlinePrompt(
        seed: OnlinePackageStore.OnlineApp,
        target: PatchTarget?,
        source: SoftwareSource,
    ) {
        val display = seed.copy(source = source)
        onlineCenter.bumpPromptToken()
        val promptToken = onlineState.promptToken
        onlineCenter.setApp(display)
        onlineCenter.setPrompt(buildOnlinePrompt(display, emptyList(), target = target, loading = true))
        scope.launch {
            val resolved = runCatching { onlineCenter.onlineStore.resolve(seed.packageName, source) }.getOrNull()
            if (promptToken != onlineCenter.state.value.promptToken) return@launch
            if (onlineCenter.state.value.prompt == null) return@launch
            if (resolved == null) {
                onlineCenter.setCapsule(OnlineCapsuleState.HIDDEN)
                onlineCenter.setPrompt(buildOnlinePrompt(
                    display,
                    emptyList(),
                    target = target,
                    error = "当前软件源未收录该应用",
                ))
                return@launch
            }
            onlineCenter.setApp(resolved)
            val listResult = runCatching { onlineCenter.onlineStore.history(resolved) }
            val list = listResult.getOrNull().orEmpty()
            if (promptToken != onlineCenter.state.value.promptToken) return@launch
            if (onlineCenter.state.value.prompt == null) return@launch
            onlineCenter.setVersions(list)
            if (list.isEmpty()) {
                onlineCenter.setCapsule(OnlineCapsuleState.HIDDEN)
                onlineCenter.setPrompt(buildOnlinePrompt(
                    resolved,
                    emptyList(),
                    target = target,
                    error = listResult.exceptionOrNull()?.message ?: "无可用版本",
                ))
            } else {
                onlineCenter.setCapsule(OnlineCapsuleState.FOUND)
                onlineCenter.setPrompt(buildOnlinePrompt(resolved, list, target = target))
            }
        }
    }

    fun resolveOnline(target: PatchTarget, showPrompt: Boolean, reportFailure: Boolean = false) {
        val pkg = patchPackageName(target)
        if (pkg.isBlank() || !pkg.contains('.')) return
        onlineCenter.setCapsule(OnlineCapsuleState.CHECKING)
        scope.launch {
            val resolveResult = runCatching { onlineCenter.onlineStore.resolve(pkg, settings.softwareSource) }
            val app = resolveResult.getOrNull()
            if (app == null) {
                onlineCenter.setCapsule(OnlineCapsuleState.HIDDEN)
                if (reportFailure) {
                    val error = resolveResult.exceptionOrNull()
                    if (error != null) {
                        showOnlineNotice("查询在线版本失败", "网络异常，无法获取版本列表。", error.toString())
                    } else {
                        showOnlineNotice("未找到在线版本", "未收录 $pkg。", "在线源未收录该应用")
                    }
                }
                return@launch
            }
            val historyResult = runCatching { onlineCenter.onlineStore.history(app) }
            val versions = historyResult.getOrNull().orEmpty()
            if (versions.isEmpty()) {
                onlineCenter.setCapsule(OnlineCapsuleState.HIDDEN)
                if (reportFailure) {
                    val error = historyResult.exceptionOrNull()
                    if (error != null) {
                        showOnlineNotice("读取历史版本失败", "无法解析 ${app.name} 的版本列表。", error.toString())
                    } else {
                        showOnlineNotice("无可用版本", "${app.name} 暂无可下载版本。", "版本列表为空")
                    }
                }
                return@launch
            }
            onlineCenter.setApp(app)
            onlineCenter.setVersions(versions)
            onlineCenter.setCapsule(OnlineCapsuleState.FOUND)
            if (showPrompt) {
                onlineCenter.setPrompt(buildOnlinePrompt(app, versions, target = target))
            }
        }
    }

    val openOriginal: (OnlinePackageStore.OnlineEntry) -> Unit = open@{ entry ->
        val file = File(entry.path)
        val code = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)?.versionCode?.toLong()
        }.getOrNull() ?: 0L
        val target = PatchTarget.FromFile(
            file = file,
            label = entry.name,
            packageName = entry.packageName,
            versionName = entry.version,
            versionCode = code,
        )
        val entryApp = OnlinePackageStore.OnlineApp(entry.packageName, "", entry.name)
        onlineCenter.setApp(entryApp)
        onlineCenter.setTargetPending(target)
        onlineCenter.setCapsule(OnlineCapsuleState.DONE)
        onlineCenter.bumpPromptToken()
        onlineCenter.setPrompt(buildOnlinePrompt(entryApp, emptyList(), target = target, loading = true))
        scope.launch {
            val app = runCatching { onlineCenter.onlineStore.resolve(entry.packageName, settings.softwareSource) }.getOrNull()
            if (app != null) {
                onlineCenter.setApp(app)
                val list = runCatching { onlineCenter.onlineStore.history(app) }
                onlineCenter.setPrompt(list.fold(
                    onSuccess = { buildOnlinePrompt(app, it, target = target) },
                    onFailure = { buildOnlinePrompt(app, emptyList(), target = target, error = it.message ?: "获取失败") },
                ))
            } else {
                onlineCenter.setPrompt(null)
                showMessage("已打开本地原包")
                nav.navigate(Page.Config(target))
            }
        }
    }

    val useOnlineVersion: (OnlinePackageStore.OnlineVersion, Boolean) -> Unit = use@{ version, onlyDownload ->
        val app = onlineApp ?: return@use
        onlineCenter.bumpPromptToken()
        onlineCenter.setUseOnlyDownload(onlyDownload)
        onlineCenter.setPrompt(null)
        val cached = onlineCenter.onlineStore.cachedApk(app.packageName, version.versionCode)
        if (cached != null) {
            onlineCenter.bumpDownloadDone()
            if (onlyDownload) {
                showMessage("该版本已在下载管理中")
            } else {
                val target = onlineTargetPending
                onlineCenter.setTargetPending(null)
                if (target != null) applyOnlineTarget(target, cached)
            }
            return@use
        }
        onlineCenter.setCapsule(OnlineCapsuleState.DOWNLOADING)
        onlineCenter.setProgress(OnlineProgress(app, version, -1L))
        scope.launch {
            val resolved = runCatching { onlineCenter.onlineStore.detail(app, version) }.getOrDefault(version)
            val wasHidden = onlineProgress == null
            val id = DownloadCenter.startOnline(context, onlineCenter.onlineStore, app, resolved)
            onlineVersionsById[id] = Pair(app, resolved)
            if (!wasHidden) {
                onlineCenter.setProgress(OnlineProgress(app, resolved, id))
            }
        }
    }

    val liquidBottomBar = settings.bottomBarStyle == SettingsStore.BOTTOM_BAR_LIQUID
    val showAddButton = nav.page is Page.Home && nav.tab == Tab.Home
    val moduleDownloadTask = downloadTasks.values.firstOrNull {
        it.kind == DownloadCenter.Kind.MODULE && it.failed == null && !it.done
    }
    val moduleDownloadPercent = moduleDownloadTask?.percent
    val reducedMotion = LocalAnimationQuality.current == AnimationQuality.REDUCED
    val flight = if (nav.page is Page.Repo && !reducedMotion) rememberDownloadFlight() else null

    fun downloadModule(module: RepoStore.RepoModule, version: RepoStore.RemoteVersion? = null, start: Offset? = null) {
        val source = nav.page
        scope.launch {
            val requested = if (version == null) module else module.copy(version = version.version)
            val cached = try {
                withContext(Dispatchers.IO) { repoStore.cachedApk(requested) != null }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                repoCenter.setError(error.message)
                DiagLog.add(3, 10)
                showMessage("无法读取下载记录")
                return@launch
            }
            if (cached) {
                if (version == null && nav.page == source) nav.navigate(Page.RepoDownloads)
                else showMessage("该版本已在下载管理中")
                return@launch
            }
            val started = try {
                repoCenter.startDownload(module, version)
            } catch (error: Exception) {
                repoCenter.setError(error.message)
                DiagLog.add(3, 10)
                showMessage("下载失败：" + module.name)
                return@launch
            }
            if (!started) {
                showMessage("该版本正在下载")
                return@launch
            }
            DiagLog.add(2, 10)
            if (start == null || nav.page != source || flight?.launchFrom(start) != true) {
                val label = if (version == null) module.name else module.name + " " + formatVersion(version.version)
                showMessage("开始下载 $label")
            }
        }
    }

    val configTarget = nav.page as? Page.Config
    val configPackage = configTarget?.let { patchPackageName(it.target) }.orEmpty()
    LaunchedEffect(configPackage, settings.softwareSource) {
        if (configPackage.isNotBlank() && configPackage.contains('.')) {
            if (onlineApp?.packageName != configPackage) {
                onlineCenter.setApp(null)
                onlineCenter.setPrompt(null)
                onlineCenter.setCapsule(OnlineCapsuleState.HIDDEN)
                onlineCenter.setTargetPending(configTarget?.target)
                resolveOnline(configTarget!!.target, showPrompt = false)
            }
        } else {
            onlineCenter.setCapsule(OnlineCapsuleState.HIDDEN)
        }
    }

    val renderSettings: @Composable (Boolean) -> Unit = { appearancePage ->
        SettingsScreen(
            settings = settings,
            installerLabel = installerLabel,
            onInstallerChange = { packageName ->
                settingsCenter.setInstallerPackage(packageName)
            },
            users = users,
            onInstallUsersChange = { picked ->
                settingsCenter.setInstallUsers(picked)
            },
            defaultSignatureName = signatures.firstOrNull { it.id == defaultSignatureId }?.name ?: "XPatch",
            exportLabel = exportTarget?.label ?: settings.exportTreeLabel,
            exportLost = exportChecked && settings.exportTreeUri.isNotBlank() && exportTarget == null,
            shellStatus = shellState.status,
            onRequestShell = {
                services.registry.requestPermission { granted ->
                    if (!granted) {
                        val state = services.registry.state.value
                        showMessage(
                            when {
                                state.status == ShellStatus.NOT_INSTALLED -> "未安装 Shizuku"
                                !services.registry.managerInstalled -> "Shizuku 未安装在当前用户"
                                state.available -> "Shizuku 未授权"
                                else -> "Shizuku 未启动"
                            },
                        )
                    }
                    DiagLog.add(if (granted) 1 else 3, 21)
                    catalogCenter.refreshUsers()
                    token++
                }
            },
            onRecheckShell = {
                val before = services.registry.state.value
                val next = services.registry.refresh()
                if (next.granted != before.granted || next.available != before.available) {
                    DiagLog.add(if (next.granted) 1 else 3, 21)
                }
                catalogCenter.refreshUsers()
                token++
            },
            onOpenSignatures = { nav.navigate(Page.Signatures) },
            onOpenUsers = { nav.navigate(Page.Users) },
            onLogLevelChange = {
                settingsCenter.setPatchLogLevel(it)
            },
            onSoftwareSourceChange = { source ->
                settingsCenter.setSoftwareSource(source)
                onlineCenter.bumpPromptToken()
                onlineCenter.setApp(null)
                onlineCenter.setVersions(emptyList())
                onlineCenter.setPrompt(null)
                onlineCenter.setCapsule(OnlineCapsuleState.HIDDEN)
            },
            onThemeChange = {
                settingsCenter.setThemeMode(it)
                onThemeModeChange(it)
            },
            onThemeColorChange = {
                settingsCenter.setThemeColor(it)
                onThemeColorChange(it)
            },
            onCustomSeedChange = {
                settingsCenter.setCustomSeed(it)
                onCustomSeedChange(it)
            },
            onMonetChange = {
                settingsCenter.setMonet(it)
                onMonetChange(it)
            },
            onPaletteStyleChange = {
                settingsCenter.setPaletteStyle(it)
                onPaletteStyleChange(it)
            },
            onOledDarkChange = {
                settingsCenter.setOledDark(it)
                onOledDarkChange(it)
            },
            onShowSystemChange = {
                settingsCenter.setShowSystemApps(it)
                token++
            },
            onBottomBarChange = {
                settingsCenter.setBottomBarStyle(it)
            },
            onLiquidGlassLevelChange = {
                settingsCenter.setLiquidGlassLevel(it)
            },
            onLanguageChange = {
                settingsCenter.setLanguage(it)
                (LocalContext.current as? Activity)?.recreate()
            },

            onPickExportDir = { exportDirLauncher.launch(null) },
            onClearExportDir = {
                val previous = settings.exportTreeUri
                settingsCenter.clearExportTree()
                token++
                scope.launch(Dispatchers.IO) { exportStore.release(previous) }
            },
            onBackup = { scopes ->
                exportCenter.setPendingBackupScopeKeys(scopes.map { it.key })
                backupLauncher.launch(backupArchive.defaultFileName())
            },
            onRestoreBackup = {
                restoreLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
            },
            onHistoryLimitChange = { limit ->
                settingsCenter.setPatchHistoryLimit(limit)
                historyCenter.refresh()
            },
            onDeleteArtifactChange = { delete ->
                settingsCenter.setDeleteArtifactOnRemove(delete)
            },
            onSkipDeletePromptChange = { skip ->
                settingsCenter.setSkipArtifactDeletePrompt(skip)
            },
            onFilePickerModeChange = { mode ->
                settingsCenter.setFilePickerMode(mode)
            },
            onOpenDisclaimer = { nav.navigate(Page.Disclaimer) },
            onOpenAbout = { nav.navigate(Page.About) },
            appearancePage = appearancePage,
            onOpenAppearance = { nav.navigate(Page.AppearanceSettings) },
        )
    }

    MiuixScaffold(
        modifier = flight?.overlay ?: Modifier,
        containerColor = MiuixTheme.colorScheme.background,
        topBar = {
            MiuixTopAppBar(
                title = title,
                expandable = !(nav.page is Page.Home && nav.tab == Tab.Logs),
                titleColor = MiuixTheme.colorScheme.onSurface,
                largeTitleColor = MiuixTheme.colorScheme.onSurface,
                scrollBehavior = miuixBehavior,
                navigationIcon = {
                    if (nav.page !is Page.Home) {
                        MiuixIconButton(onClick = { nav.back() }) {
                            MiuixIcon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                modifier = Modifier.size(IconSize.large),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
                actions = {
                    if (nav.page is Page.Home && nav.tab == Tab.Home) {
                        MiuixIconButton(onClick = { nav.navigate(Page.PatchHistory) }) {
                            MiuixIcon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "打包历史",
                                modifier = Modifier.size(IconSize.large),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (nav.page is Page.Repo) {
                        DownloadAction(
                            progress = moduleDownloadPercent,
                            badge = repoSnapshot.value.badge,
                            modifier = flight?.receiver ?: Modifier,
                            onClick = { nav.navigate(Page.RepoDownloads) },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (showAddButton) {
                Box {
                    MiuixFloatingActionButton(
                        onClick = { showAddMenu = true },
                        shape = xpShape(ControlHeight.primary / 2),
                        minWidth = ControlHeight.primary,
                        minHeight = ControlHeight.primary,
                    ) {
                        Row(
                            Modifier.padding(horizontal = PagePad.content),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MiuixIcon(
                                Icons.Rounded.Add,
                                contentDescription = "添加应用",
                                modifier = Modifier.size(IconSize.large),
                                tint = MiuixTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(Space.s))
                            Text(
                                "添加应用",
                                style = MiuixTheme.textStyles.body1,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                    WindowListPopup(
                        show = showAddMenu,
                        onDismissRequest = { showAddMenu = false },
                    ) {
                        ListPopupColumn {
                            val options = listOf(
                                DropdownItem(text = "选择已安装应用", summary = "从本机应用列表选取"),
                                DropdownItem(text = "选择 APK 文件", summary = "从设备存储挑选安装包"),
                            )
                            options.forEachIndexed { index, item ->
                                DropdownImpl(
                                    item = item,
                                    optionSize = options.size,
                                    isSelected = false,
                                    index = index,
                                    onSelectedIndexChange = {
                                        showAddMenu = false
                                        if (index == 0) {
                                            nav.navigate(Page.Picker)
                                            requestCatalogRefresh(true, false)
                                        } else if (settings.filePickerMode == SettingsStore.PICKER_MODE_BUILTIN) {
                                            nav.navigate(Page.FileBrowser)
                                        } else {
                                            apkPicker.launch(
                                                arrayOf("application/vnd.android.package-archive", "*/*"),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (nav.page is Page.Home) {
                if (liquidBottomBar) {
                    LiquidBottomTabs(
                        current = nav.tab,
                        backdrop = backdrop,
                        glassLevel = settings.liquidGlassLevel,
                        onSelect = { nav.select(it) },
                        scrollSignal = { miuixBehavior.state.visualContentOffset },
                    )
                } else {
                    StandardBottomBar(nav.tab) { nav.select(it) }
                }
            }
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .nestedScroll(scrollConnection)
                .padding(
                    PaddingValues(
                        top = innerPadding.calculateTopPadding(),
                        bottom = 0.dp,
                    ),
                )
                .background(
                    MiuixTheme.colorScheme.background,
                )
                .then(if (liquidBottomBar) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            AnimatedContent(
                targetState = nav.page,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        (slideInHorizontally(animationSpec = Motion.spatialEnter) { it / 8 } +
                            fadeIn(Motion.fadeIn))
                            .togetherWith(
                                slideOutHorizontally(animationSpec = Motion.spatialExit) { -it / 8 } +
                                    fadeOut(Motion.fadeOut),
                            )
                    }
                },
                label = "pageNav",
            ) { current ->
            AdaptiveWidth {
            val pageKey = navKeyOf(current, nav.tab)
            val liveKeys = remember(nav.page, nav.tab, nav.stackSize) {
                buildSet {
                    add(navKeyOf(nav.page, nav.tab))
                    nav.stackPages.forEach { add(navKeyOf(it, nav.tab)) }
                }
            }
            LaunchedEffect(liveKeys) {
                scrollStore.retain(liveKeys)
                val stale = retainedKeys - liveKeys
                stale.forEach { saveableStateHolder.removeState(it) }
                retainedKeys.clear()
                retainedKeys.addAll(liveKeys)
            }
            val bottomPadding = innerPadding.calculateBottomPadding() +
                if (showAddButton) ControlHeight.primary + Space.l else 0.dp
            CompositionLocalProvider(
                LocalPageKey provides pageKey,
                LocalBottomBarPadding provides bottomPadding,
                LocalScrollStateStore provides scrollStore,
            ) {
            saveableStateHolder.SaveableStateProvider(pageKey) {
            key(pageKey) {
            when (current) {
                is Page.Home -> when (nav.tab) {
                    Tab.Home -> HomeScreen(
                        apps = homeSplit.visible,
                        refreshing = homeRefreshing,
                        catalogReady = catalogReady,
                        onRefresh = {
                            if (!homeRefreshing) {
                                homeRefreshing = true
                                requestCatalogRefresh(true, true)
                            }
                        },
                        onOpen = { nav.navigate(Page.AppScope(it)) },
                        onOpenGuardLogs = { app, module ->
                            logsState.tab = LogsTab.Runtime
                            logsState.apps = setOf(app)
                            logsState.query = module
                            nav.openLogs()
                        },
                        onReenableGuard = { event ->
                            setScopeFor(event.modulePackage, event.appPackage, true, UserDirectory.currentUserId())
                            ModuleGuardStore.dismiss(context, event.appPackage, event.modulePackage)
                            RestartCenter.request(
                                context,
                                event.appPackage,
                                event.appLabel,
                                "已重新启用「" + event.moduleLabel + "」",
                                UserDirectory.currentUserId(),
                            )
                        },
                        users = users,
                        viewUser = homeUser,
                        onViewUserChange = { userId ->
                            selectionStore.set(UserSelectionStore.HOME, userId)
                            catalogCenter.setHomeUser(userId)
                        },
                        hidden = homeSplit.hidden,
                        moduleCountOf = { packageName ->
                            if (homeUser == UserDirectory.currentUserId()) {
                                patchedApps.firstOrNull { it.packageName == packageName }?.enabledModules ?: 0
                            } else {
                                homeScopeCounts[packageName] ?: 0
                            }
                        },
                        onInstallHidden = { app -> pendingUserInstall = app },
                    )

                    Tab.Modules -> ModulesScreen(
                        modules = modulesForUser,
                        query = query,
                        onQueryChange = { query = it },
                        onOpen = { nav.navigate(Page.ModuleScope(it)) },
                        refreshing = modulesRefreshing,
                        onRefresh = {
                            if (!modulesRefreshing) {
                                modulesRefreshing = true
                                requestCatalogRefresh(true, true)
                            }
                        },
                        onOpenRepo = {
                            DiagLog.add(2, 22)
                            nav.navigate(Page.Repo)
                            if (repoModules.isEmpty() && !repoBusy) {
                                scope.launch {
                                    repoCenter.setBusy(true)
                                    repoCenter.setError(null)
                                    runCatching { repoStore.fetch() }
                                        .onSuccess {
                                            repoCenter.setModules(it)
                                            DiagLog.add(1, 22)
                                        }
                                        .onFailure {
                                            repoCenter.setError(it.message ?: "仓库获取失败")
                                            DiagLog.add(3, 22)
                                        }
                                    repoCenter.setBusy(false)
                                }
                            }
                        },
                    )

                    Tab.Logs -> Column(modifier = Modifier.fillMaxSize()) {
                        if (diagLogUnwritable) {
                            XpBanner(
                                icon = Icons.Rounded.Warning,
                                title = "诊断记录不可写",
                                subtitle = "目录写入受限，部分异常码未持久化",
                                onClick = openStorageSettings,
                                modifier = Modifier
                                    .padding(horizontal = PagePad.gutter)
                                    .padding(bottom = Space.xs),
                                accent = MiuixTheme.colorScheme.error,
                                accentContainer = MiuixTheme.colorScheme.errorContainer,
                            )
                        }
                        LogsScreen(
                        runtime = logsRuntime,
                        crashes = logsStateHolder.crashes,
                        crashImportError = logsStateHolder.crashImportError,
                        state = logsState,
                        labelOf = labelOf,
                        users = users,
                        viewUser = logsUser,
                        onViewUserChange = { userId ->
                            selectionStore.set(UserSelectionStore.LOGS, userId)
                            catalogCenter.setLogsUser(userId)
                        },
                        onRefreshRuntime = { loadRuntimeLogs(logsUser) },
                        onRequestStorage = openStorageSettings,
                        onLoadMoreRuntime = { scope.launch { loadMoreRuntimeLogs() } },
                        onClearCrashes = { own, host ->
                            val ok = withContext(Dispatchers.IO) {
                                var success = true
                                if (own) {
                                    success = success && runCatching {
                                        val dir = File(context.noBackupFilesDir, "crash/own")
                                        !dir.exists() || dir.deleteRecursively()
                                    }.getOrDefault(false)
                                }
                                if (host) {
                                    val result = runCatching {
                                        HostCrashImporter(
                                            context,
                                            logsUser,
                                            pfdReader = services.registry.shell::openRead,
                                        ).purge(
                                            targets = repository.patchedPackageNames(),
                                            shellReader = services.commands.reader()?.let { reader ->
                                                HostCrashImporter.ShellReader { command -> reader(command) }
                                            },
                                        )
                                    }.getOrNull()
                                    success = success && (result?.ok ?: false)
                                }
                                success
                            }
                            logsCenter.refreshCrashes(logsUser)
                            ok
                        },
                        onRefreshCrashes = { logsCenter.refreshCrashes(logsUser) },
                        onExport = { fileName, text, stream, archive ->
                            pendingExportFileName = fileName
                            pendingLogText = text
                            pendingLogStream = stream
                            pendingLogArchive = archive
                            logExportLauncher.launch(fileName)
                        },
                        onOpenModule = { group ->
                            logDetailState = LogDetailState()
                            nav.navigate(
                                Page.LogModule(
                                    groupKey = group.key,
                                    module = group.module,
                                    framework = group.framework,
                                    targets = group.targets,
                                ),
                            )
                        },
                        listLogFiles = {
                            val targets = repository.patchedPackageNames()
                            withContext(Dispatchers.IO) {
                                val reader = services.commands.reader()
                                if (reader != null) {
                                    val shell = runCatching {
                                        activeLogStore.listShellFiles(
                                            reader = reader,
                                            targets = targets,
                                        )
                                    }.getOrDefault(emptyList())
                                    if (shell.isNotEmpty()) {
                                        shell
                                    } else {
                                        runCatching { activeLogStore.listLocalFiles(targets) }
                                            .getOrNull()?.first ?: emptyList()
                                    }
                                } else {
                                    runCatching { activeLogStore.listLocalFiles(targets) }
                                        .getOrNull()?.first ?: emptyList()
                                }
                            }
                        },
                        deleteLogFiles = { paths ->
                            withContext(Dispatchers.IO) {
                                val reader = services.commands.reader()
                                if (reader != null) {
                                    activeLogStore.deleteViaShell(
                                        reader = reader,
                                        paths = paths,
                                    )
                                } else {
                                    activeLogStore.clearFiles(paths)
                                }
                            }
                        },
                        fullSearchStore = activeLogStore,
                        )
                    }

                    Tab.Settings -> renderSettings(false)
                }

                is Page.Repo -> RepoPageScreen(
                    modules = repoModules,
                    busy = repoBusy,
                    snapshot = repoSnapshot.value,
                    readmeText = { pkg -> repoStore.readmeText(pkg) },
                    downloadTaskIds = repoState.downloadTaskIds,
                    downloadTask = { id -> downloadTasks[id] },
                    onRefresh = {
                        scope.launch {
                            repoCenter.setBusy(true)
                            repoCenter.setError(null)
                            runCatching { repoStore.fetch() }
                                .onSuccess { repoCenter.setModules(it) }
                                .onFailure {
                                    repoCenter.setError(it.message ?: "仓库获取失败")
                                }
                            repoCenter.setBusy(false)
                        }
                    },
                    onOpenDetail = { module ->
                        nav.navigate(Page.RepoDetail(module))
                    },
                    onAction = { module, start -> downloadModule(module, start = start) },
                )

                is Page.RepoDownloads -> DownloadsScreen(
                    modules = repoModules,
                    entries = repoSnapshot.value.cache.entries,
                    snapshot = repoSnapshot.value,
                    busy = repoBusy,
                    onInstall = { entry ->
                        val module = repoModules.firstOrNull { it.packageName == entry.packageName }
                        installModuleFile(
                            module?.name ?: entry.fileName,
                            File(entry.path),
                            entry.packageName,
                        )
                    },
                    onDelete = { entry ->
                        val ok = runCatching { repoStore.removeDownload(entry.key) }.getOrDefault(false)
                        DiagLog.add(if (ok) 1 else 3, 24)
                        showMessage(if (ok) "已删除" else "删除失败")
                        token++
                    },
                    onClearAll = {
                        runCatching { repoStore.clearCache() }
                        DiagLog.add(1, 24)
                        showMessage("已清空缓存")
                        token++
                    },
                    onOpenRepo = { nav.replace(Page.Repo) },
                    onOpenDetail = { module ->
                        nav.navigate(Page.RepoDetail(module))
                    },
                )

                is Page.OnlineDownloads -> OriginalsPanel(
                    entries = onlineEntries,
                    totalSize = onlineCenter.onlineStore.cacheSize(),
                    onOpen = { entry -> openOriginal(entry) },
                    onDelete = { entry ->
                        val ok = runCatching { onlineCenter.onlineStore.removeDownload(entry.key) }.getOrDefault(false)
                        DiagLog.add(if (ok) 1 else 3, 24)
                        showMessage(if (ok) "已删除" else "删除失败")
                        onlineCenter.bumpDownloadDone()
                    },
                    error = onlineState.entriesError,
                )

                is Page.RepoDetail -> {
                    var detailReadme by remember(current.module.packageName) { mutableStateOf<String?>(null) }
                    var detailVersions by remember(current.module.packageName) {
                        mutableStateOf<List<RepoStore.RemoteVersion>>(emptyList())
                    }
                    var versionsLoading by remember(current.module.packageName) { mutableStateOf(false) }
                    LaunchedEffect(current.module.packageName) {
                        detailReadme = withContext(Dispatchers.IO) {
                            repoStore.readmeText(current.module.packageName)
                        }
                    }
                    val detailSnapshot = repoSnapshot.value
                    RepoDetailScreen(
                        module = current.module,
                        installed = detailSnapshot.versionNameOf(current.module.packageName),
                        installedVersionCode = detailSnapshot.versionCodeOf(current.module.packageName),
                        cached = detailSnapshot.isCached(current.module),
                        busy = repoBusy,
                        readme = detailReadme,
                        downloadTaskIds = repoState.downloadTaskIds,
                        downloadTask = { id -> downloadTasks[id] },
                        versions = detailVersions,
                        versionsLoading = versionsLoading,
                        onLoadVersions = {
                            if (!versionsLoading) {
                                scope.launch {
                                    versionsLoading = true
                                    runCatching { repoStore.versions(current.module.packageName) }
                                        .onSuccess { detailVersions = it }
                                        .onFailure {
                                            showMessage("获取历史版本失败")
                                        }
                                    versionsLoading = false
                                }
                            }
                        },
                        onOpenVersion = { version -> downloadModule(current.module, version) },
                        onAction = { downloadModule(current.module) },
                        onOpenGitHub = {
                            val url = "https://github.com/Xposed-Modules-Repo/" + Uri.encode(current.module.packageName)
                            runCatching { uriHandler.openUri(url) }.onFailure { showMessage("无法打开 GitHub 链接") }
                        },
                    )
                }

                is Page.LogModule -> {
                    val targets = remember(current) { current.targets.toHashSet() }
                    val groupEntries = remember(logsRuntime, current) {
                        logsRuntime.entries.filter { entry ->
                            val targetHit = entry.target in targets
                            if (current.framework) targetHit && entry.framework
                            else targetHit && entry.module == current.module
                        }
                    }
                    LogModuleScreen(
                        module = current.module,
                        framework = current.framework,
                        targets = current.targets,
                        entries = groupEntries,
                        state = logDetailState,
                        listState = logDetailList,
                        onCopy = { entry ->
                            scope.launch {
                                clipboard.setClipEntry(
                                    ClipEntry(ClipData.newPlainText("XPatch", entry.fullText)),
                                )
                            }
                            showMessage("已复制 " + entry.timeText)
                        },
                    )
                }

                is Page.Picker -> PickerScreen(
                    apps = catalogState.patchableApps,
                    query = pickerQuery,
                    onQueryChange = { pickerQuery = it },
                    onPick = { nav.navigate(Page.Config(PatchTarget.Installed(it))) },
                    includeSystem = includeSystem,
                    onToggleSystem = { catalogCenter.setIncludeSystem(it) },
                    loading = catalogState.catalogLoading,
                )

                is Page.FileBrowser -> ApkFileBrowserScreen(
                    onPick = { file -> openApkStream { file.inputStream() } },
                )

                is Page.Config -> ConfigScreen(
                    target = current.target,
                    users = users,
                    defaults = settings,
                    signatures = signatures,
                    defaultSignatureId = defaultSignatureId,
                    busy = busyText != null,
                    forceOverwriteReady = shellState.granted,
                    forceOverwriteBlockReason = remember(shellState.granted, shellState.available) {
                        runCatching { services.registry.refresh() }
                        SilentInstaller(context, gateways).blockReason()
                    },
                    onForceOverwriteChange = { on ->
                        settingsCenter.setForceOverwrite(on)
                    },
                    onSignatureModeChange = { mode, level ->
                        settingsCenter.setSigMode(mode)
                        settingsCenter.setSignatureBypassLevel(level)
                    },
                    onObfuscateChange = { obfuscate, keepCrash ->
                        settingsCenter.setInjectObfuscate(obfuscate)
                        settingsCenter.setInjectKeepCrashPermission(keepCrash)
                    },
                    findReusable = { options ->
                        val pkg = patchPackageName(current.target)
                        if (pkg.isBlank()) {
                            null
                        } else {
                            val fingerprint = PatchFingerprint.of(patchSourceKey(current.target), options)
                            historyState.records.firstOrNull {
                                it.packageName == pkg && it.fingerprint == fingerprint && it.hasArtifact()
                            }
                        }
                    },
                    onReuse = { record ->
                        patchCenter.clearLog()
                        appendLog("复用产物：" + record.apkPath)
                        patchCenter.setProgress(100)
                        patchCenter.setPageFailure(null)
                        patchCenter.setRunning(false)
                        patchCenter.setResult(patchService.outcomeOf(record))
                        historyCenter.setCurrentRecordId(record.id)
                    },
                    onStart = { options ->
                        scope.launch { startPatch(current.target, options) }
                    },
                    onPickSignature = { profile ->
                        settingsCenter.setDefaultSignature(profile.id)
                        token++
                    },
                    onlineCapsule = onlineCapsule,
                    onlineCapsulePercent = onlineProgress?.let { downloadTasks[it.taskId]?.percent },
                    onOnlineCapsuleClick = {
                        when (onlineCapsule) {
                            OnlineCapsuleState.FOUND -> {
                                onlineCenter.bumpPromptToken()
                                onlineCenter.setTargetPending(current.target)
                                val app = onlineApp
                                if (app != null) {
                                    if (onlineVersions.isEmpty()) {
                                        onlineCenter.setPrompt(buildOnlinePrompt(app, emptyList(), target = current.target))
                                        scope.launch {
                                            val list = runCatching { onlineCenter.onlineStore.history(app) }.getOrDefault(emptyList())
                                            onlineCenter.setVersions(list)
                                            onlineCenter.setPrompt(buildOnlinePrompt(app, list, target = current.target))
                                        }
                                    } else {
                                        onlineCenter.setPrompt(buildOnlinePrompt(app, onlineVersions, target = current.target))
                                    }
                                }
                            }

                            OnlineCapsuleState.DOWNLOADING -> {
                                onlineProgress?.let { DownloadCenter.requestOpenDialog(it.taskId) }
                            }

                            OnlineCapsuleState.DONE -> {
                                onlineTargetPending?.let { target ->
                                    val entry = onlineCenter.onlineStore.findAny(patchPackageName(target))
                                    if (entry != null) applyOnlineTarget(target, File(entry.path))
                                } ?: run { nav.navigate(Page.OnlineDownloads) }
                            }

                            else -> Unit
                        }
                    },
                )

                is Page.PatchHistory -> PatchHistoryScreen(
                    records = historyState.records,
                    totalSize = historyState.totalSize,
                    limit = settings.patchHistoryLimit,
                    refreshing = false,
                    deletePromptRequired = !settings.skipArtifactDeletePrompt,
                    defaultDeleteArtifact = settings.deleteArtifactOnRemove,
                    onRefresh = { historyCenter.refresh() },
                    onInstall = { record ->
                        installOutcome(patchService.outcomeOf(record))
                    },
                    onShare = { record ->
                        val shared = runCatching {
                            InstallHelper.shareApk(context, patchService.outcomeOf(record).apk)
                        }.getOrDefault(false)
                        showMessage(if (shared) "已调起系统分享" else "无可用分享应用")
                    },
                    onExport = { record ->
                        scope.launch {
                            val outcome = patchService.outcomeOf(record)
                            val saved = withContext(Dispatchers.IO) {
                                runCatching { patchService.export(outcome) }
                            }
                            saved.onSuccess { exported ->
                                withContext(Dispatchers.IO) {
                                    historyStore.addExport(
                                        record.id,
                                        PatchExportRef(
                                            path = exported.path,
                                            name = exported.name,
                                            time = System.currentTimeMillis(),
                                            uri = exported.uri,
                                            size = exported.size,
                                        ),
                                    )
                                }
                                historyCenter.refresh()
                                showMessage("已导出 " + exported.name)
                            }.onFailure {
                                showMessage("导出失败：" + (it.message ?: "未知错误"))
                            }
                        }
                    },
                    onDeleteExport = { record, ref ->
                        scope.launch {
                            val removed = withContext(Dispatchers.IO) {
                                historyStore.removeExport(record.id, ref.path, ref.uri, true)
                            }
                            historyCenter.refresh()
                            showMessage(
                                when (removed) {
                                    null -> "记录不存在"
                                    true -> "已删除导出文件"
                                    false -> "记录已删，文件保留"
                                },
                            )
                        }
                    },
                    onDelete = { record, deleteArtifact, rememberChoice ->
                        scope.launch {
                            withContext(Dispatchers.IO) { historyStore.remove(record.id, deleteArtifact) }
                            if (rememberChoice) {
                                settingsCenter.setDeleteArtifactOnRemove(deleteArtifact)
                                settingsCenter.setSkipArtifactDeletePrompt(true)
                            }
                            historyCenter.clearCurrentRecordIfMatches(record.id)
                            historyCenter.refresh()
                            showMessage(if (deleteArtifact) "已删除记录与产物" else "已删除记录")
                        }
                    },
                    onClearMissing = {
                        scope.launch {
                            val removed = withContext(Dispatchers.IO) { historyStore.clearMissing() }
                            historyCenter.refresh()
                            showMessage(if (removed > 0) "已清理 $removed 条失效记录" else "无失效记录")
                        }
                    },
                    onOpenSettings = { nav.select(Tab.Settings) },
                    tabIndex = historyTab,
                    onTabChange = { historyTab = it },
                    originalsBadge = onlineEntries.size,
                    originalsContent = {
                        OriginalsPanel(
                            entries = onlineEntries,
                            totalSize = onlineCenter.onlineStore.cacheSize(),
                            onOpen = { entry -> openOriginal(entry) },
                            onDelete = { entry ->
                                val ok = runCatching { onlineCenter.onlineStore.removeDownload(entry.key) }.getOrDefault(false)
                                DiagLog.add(if (ok) 1 else 3, 11)
                                showMessage(if (ok) "已删除" else "删除失败")
                                onlineCenter.bumpDownloadDone()
                            },
                            error = onlineState.entriesError,
                        )
                    },
                )

                is Page.Signatures -> SignaturesScreen(
                    profiles = signatures,
                    defaultId = defaultSignatureId,
                    onSelect = { profile ->
                        settingsCenter.setDefaultSignature(profile.id)
                    },
                    onDelete = { profile ->
                        signatureStore.deleteCustom(profile.id)
                        settingsCenter.reloadSignatures()
                    },
                    onImported = {
                        settingsCenter.reloadSignatures()
                    },
                )

                is Page.AppearanceSettings -> renderSettings(true)
                is Page.Users -> UsersScreen(
                    users = users,
                    installedIn = usersInstalledIn,
                    channelLabel = UserDirectory.channelLabel(shellState),
                    onInstallManager = { userId ->
                        scope.launch {
                            patchCenter.setBusy("正在安装管理器…")
                            val installed = withContext(Dispatchers.IO) {
                                SilentInstaller(context, gateways).installExisting(context.packageName, userId)
                            }
                            patchCenter.setBusy(null)
                            if (installed) {
                                services.userPackages.invalidate()
                                DiagLog.add(1, 13)
                            } else {
                                DiagLog.add(3, 13)
                            }
                            catalogCenter.refreshUsers()
                            token++
                        }
                    },
                )
                is Page.Releases -> ReleasesScreen()
                is Page.About -> AboutScreen(
                    onOpenDisclaimer = { nav.navigate(Page.Disclaimer) },
                    onOpenAcknowledgements = { nav.navigate(Page.Acknowledgements) },
                    onOpenReleases = { nav.navigate(Page.Releases) },
                )
                is Page.Disclaimer -> DisclaimerScreen()
                is Page.Acknowledgements -> AcknowledgementsScreen()

                is Page.ModuleScope -> {
                    val scopeUser = moduleUser
                    ModuleScopeScreen(
                        module = modules.firstOrNull { it.packageName == current.module.packageName } ?: current.module,
                        apps = patchedApps,
                        users = users,
                        viewUser = scopeUser,
                        onViewUserChange = { userId ->
                            selectionStore.set(UserSelectionStore.MODULES, userId)
                            catalogCenter.setModuleUser(userId)
                        },
                        scopeOf = {
                            services.scopeStoreOf(scopeUser).appsOfModuleFor(current.module.packageName)
                        },
                        onToggle = { app, inScope ->
                            setScopeFor(current.module.packageName, app.packageName, inScope, scopeUser)
                            RestartCenter.request(
                                context,
                                app.packageName,
                                app.label,
                                "模块作用域已更新",
                                scopeUser,
                            )
                        },
                    )
                }

                is Page.AppScope -> {
                    val scopeUser = homeUser
                    AppScopeScreen(
                    app = patchedApps.firstOrNull { it.packageName == current.app.packageName }
                        ?: current.app.copy(enabledModules = repository.countModules(current.app.packageName)),
                    modules = modules,
                    users = users,
                    viewUser = scopeUser,
                    dexoptBlockReason = services.commands.dexoptBlockReason(scopeUser),
                    apiOf = remember(token, current.app.packageName, scopeUser) {
                        val store = ModuleApiStore(context, scopeUser)
                        val lookup: (ModuleInfo) -> Int = { module ->
                            store.apiOf(current.app.packageName, module.packageName)
                        }
                        lookup
                    },
                    onApiChange = { module, api ->
                        ModuleApiStore(context, scopeUser)
                            .setApi(current.app.packageName, module.packageName, api)
                        token++
                        syncScopeFile(current.app.packageName, scopeUser)
                        RestartCenter.request(
                            context,
                            current.app.packageName,
                            current.app.label,
                            "${module.label} API 改为 ${ModuleApiStore.label(api)}",
                            scopeUser,
                        )
                    },
                    onLaunch = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                services.commands.launch(current.app.packageName, scopeUser)
                            }
                            DiagLog.add(if (ok) 1 else 3, 14)
                            if (!ok) showMessage("无法启动应用")
                            token++
                        }
                    },
                    onForceStop = {
                        services.registry.ensureReady { ready ->
                            if (!ready) {
                                services.commands.openAppDetails(current.app.packageName)
                                showMessage("Shizuku 不可用")
                                return@ensureReady
                            }
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    services.commands.forceStop(current.app.packageName, scopeUser)
                                }
                                DiagLog.add(if (ok) 1 else 3, 15)
                                if (!ok) showMessage("强制停止失败")
                                token++
                            }
                        }
                    },
                    onRestart = {
                        services.registry.ensureReady { ready ->
                            if (!ready) {
                                services.commands.openAppDetails(current.app.packageName)
                                showMessage("Shizuku 不可用")
                                return@ensureReady
                            }
                            scope.launch {
                                DiagLog.add(2, 16)
                                val ok = withContext(Dispatchers.IO) {
                                    RestartCenter.restartNow(context, current.app.packageName, scopeUser)
                                }
                                DiagLog.add(if (ok) 1 else 3, 16)
                                token++
                            }
                        }
                    },
                    onDexopt = {
                        services.registry.ensureReady { ready ->
                            if (!ready) {
                                patchCenter.setPageFailure("优化启动速度需要 Shizuku 授权")
                                return@ensureReady
                            }
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    services.commands.dexopt(current.app.packageName)
                                }
                                DiagLog.add(if (ok) 1 else 3, 17)
                                showMessage(if (ok) "已调度 Dexopt 优化" else "Dexopt 调度失败")
                                token++
                            }
                        }
                    },
                    onAppInfo = { services.commands.openAppDetails(current.app.packageName) },
                    onViewLogs = { nav.openLogs() },
                    onUpdateCore = { nav.navigate(Page.Config(PatchTarget.Installed(current.app))) },
                    onRestore = restore@{
                        val live = patchCenter.state.value
                        if (restoreInFlight || live.busyText != null || live.pendingInstall != null ||
                            live.pendingUninstall != null || live.confirmInstall != null ||
                            live.uninstallingTarget != null
                        ) {
                            return@restore
                        }
                        val app = current.app
                        restoreInFlight = true
                        scope.launch {
                            patchCenter.setBusy("正在提取内嵌原包…")
                            try {
                                val outcome = withContext(Dispatchers.IO) {
                                    patchService.extractEmbedded(app)
                                }
                                patchCenter.setBusy(null)
                                if (users.size > 1) {
                                    patchCenter.setResult(null)
                                    patchCenter.setPendingInstallUsers(setOf(UserDirectory.currentUserId()))
                                    patchCenter.setConfirmInstall(outcome)
                                } else {
                                    beginInstall(outcome, emptySet())
                                }
                            } catch (error: CancellationException) {
                                patchCenter.setBusy(null)
                                throw error
                            } catch (error: Throwable) {
                                patchCenter.setBusy(null)
                                patchCenter.setPageFailure("还原失败：" + (error.message ?: "未知错误"))
                            } finally {
                                restoreInFlight = false
                            }
                        }
                    },
                    meta = remember(current.app.packageName, token) {
                        runCatching {
                            val pi = context.packageManager.getPackageInfo(current.app.packageName, 0)
                            val bytes = File(pi.applicationInfo?.sourceDir ?: "").length()
                            val size = when {
                                bytes >= 1024L * 1024 * 1024 -> "%.2f GB".format(bytes / 1024.0 / 1024.0 / 1024.0)
                                else -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
                            }
                            val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                                .format(java.util.Date(pi.lastUpdateTime))
                            AppScopeMeta(time, size)
                        }.getOrNull()
                    },
                    inScope = { module ->
                        services.scopeStoreOf(scopeUser).modulesOf(current.app.packageName)
                            .contains(module.packageName)
                    },
                    onOpenModule = { module ->
                        nav.navigate(Page.ModuleDetail(module, current.app))
                    },
                    listState = scopeListState,
                    query = scopeQuery,
                    onQueryChange = { scopeQuery = it },
                    sort = scopeSort,
                    onSortChange = { scopeSort = it },
                    reversed = scopeReversed,
                    onReversedChange = { scopeReversed = it },
                    onToggle = { module, inScope ->
                        setScopeFor(module.packageName, current.app.packageName, inScope, scopeUser)
                        RestartCenter.request(
                            context,
                            current.app.packageName,
                            current.app.label,
                            "模块作用域已更新",
                            scopeUser,
                        )
                    },
                )
                }

                is Page.ModuleDetail -> ModuleDetailScreen(
                    module = current.module,
                    appLabel = current.app.label,
                    checked = services.scopeStoreOf(homeUser).modulesOf(current.app.packageName)
                        .contains(current.module.packageName),
                    scopeCount = services.scopeStoreOf(homeUser).countApps(current.module.packageName),
                    onToggle = { inScope ->
                        setScopeFor(current.module.packageName, current.app.packageName, inScope, homeUser)
                        RestartCenter.request(
                            context,
                            current.app.packageName,
                            current.app.label,
                            "模块作用域已更新",
                            homeUser,
                        )
                    },
                )
            }
            }
            }
            }
            }
            }
        }
    }

    onlineNotice?.let { notice ->
        OnlineNoticeDialog(
            title = notice.first,
            message = notice.second,
            rawError = notice.third,
            onDismiss = { onlineCenter.setNotice(null)},
            onRetry = {
                onlineCenter.setNotice(null)
                val target = configTarget?.target ?: onlineTargetPending
                if (target != null) resolveOnline(target, showPrompt = true, reportFailure = true)
            },
        )
    }
    onlinePrompt?.let { prompt ->
        OnlinePromptDialog(
            prompt = prompt,
            cached = onlineEntries,
            source = settings.softwareSource,
            onSourceChange = { source ->
                settingsCenter.setSoftwareSource(source)
                reloadOnlinePrompt(prompt.app, onlineTargetPending ?: configTarget?.target, source)
            },
            onRetry = {
                reloadOnlinePrompt(prompt.app, onlineTargetPending ?: configTarget?.target, settings.softwareSource)
            },
            onDismiss = { onlineCenter.bumpPromptToken(); onlineCenter.setPrompt(null) },
            onUse = { version, onlyDownload -> useOnlineVersion(version, onlyDownload) },
        )
    }
    onlineProgress?.let { progress ->
        OnlineProgressDialog(
            progress = progress,
            task = downloadTasks[progress.taskId],
            onHide = { onlineCenter.setProgress(null)},
            onCancel = {
                DownloadCenter.cancel(progress.taskId)
                onlineCenter.setProgress(null)
            },
            onRetry = {
                val saved = onlineVersionsById[progress.taskId]
                if (saved != null) {
                    val id = DownloadCenter.startOnline(context, onlineCenter.onlineStore, saved.first, saved.second)
                    onlineVersionsById[id] = saved
                    onlineCenter.setProgress(OnlineProgress(saved.first, saved.second, id))
                } else {
                    onlineCenter.setProgress(null)
                }
            },
            onFailedLink = { url ->
                onlineCenter.setFailedUrl(url)
                onlineCenter.setFailedDetailUrl(progress.version.detailUrl)
            },
            onDone = {
                onlineCenter.setProgress(null)
                val version = onlineVersionsById[progress.taskId]?.second
                if (version != null && !onlineUseOnlyDownload) {
                    onlineTargetPending?.let { target ->
                        onlineCenter.onlineStore.cachedApk(version.packageName, version.versionCode)?.let { file ->
                            onlineCenter.setTargetPending(null)
                            applyOnlineTarget(target, file)
                        }
                    }
                }
            },
        )
    }
    onlineFailedUrl?.let { url ->
        OnlineFailedLinkDialog(
            url = url,
            detailUrl = onlineFailedDetailUrl,
            onDismiss = { onlineCenter.setFailedUrl(null)},
        )
    }
    startupUpdate?.let { release ->
        XPatchDialog(
            onDismiss = { startupUpdate = null },
            title = "发现新版本 v" + release.version,
            actions = listOf(
                DialogAction("稍后") { startupUpdate = null },
                DialogAction("查看") {
                    startupUpdate = null
                    nav.navigate(Page.About)
                },
            ),
        ) {
            Text(
                "当前 v" + BuildConfig.VERSION_NAME + " → 最新 v" + release.version,
                style = MiuixTheme.textStyles.body2,
            )
        }
    }

    busyText?.let { text ->
        XPatchDialog(
            onDismiss = { },
            title = "处理中",
            actions = emptyList(),
            dismissible = false,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(IconSize.emptyIcon), strokeWidth = StrokeWidth.stroke)
                Spacer(Modifier.width(Space.l))
                Text(text)
            }
        }
    }

    if (patchRunning || result != null || patchFailure != null) {
        PatchProgressDialog(
            state = PatchProgress(
                running = patchRunning,
                progress = patchProgress,
                logs = patchLog.toList(),
                title = "正在打包",
            ),
            failed = patchFailure,
            resultPath = result?.apk?.absolutePath,
            onExport = {
                val outcome = result ?: return@PatchProgressDialog
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching { patchService.export(outcome) }
                    }
                    saved.onSuccess { exported ->
                        val recordId = currentRecordId
                        if (recordId != null) {
                            withContext(Dispatchers.IO) {
                                historyStore.addExport(
                                    recordId,
                                    PatchExportRef(
                                        path = exported.path,
                                        name = exported.name,
                                        time = System.currentTimeMillis(),
                                        uri = exported.uri,
                                        size = exported.size,
                                    ),
                                )
                            }
                            historyCenter.refresh()
                        }
                        appendLog("已导出：" + exported.path)
                        showMessage("已导出 " + exported.name)
                    }.onFailure {
                        val msg = "导出失败：" + (it.message ?: "未知错误")
                        appendLog(msg)
                        showMessage(msg)
                    }
                    token++
                }
            },
            onShare = {
                val outcome = result ?: return@PatchProgressDialog
                val shared = runCatching { InstallHelper.shareApk(context, outcome.apk) }
                    .getOrDefault(false)
                if (shared) {
                    showMessage("已调起系统分享")
                } else {
                    showMessage("无可用分享应用")
                }
                patchCenter.setResult(null)
            },
            onInstall = {
                val outcome = result ?: return@PatchProgressDialog
                if (users.size > 1 && outcome.installUsers.isEmpty()) {
                    patchCenter.setPendingInstallUsers(setOf(UserDirectory.currentUserId()))
                    patchCenter.setResult(null)
                    token++
                    patchCenter.setConfirmInstall(outcome)
                } else {
                    beginInstall(outcome, outcome.installUsers)
                }
            },
            onDismiss = {
                patchCenter.setResult(null)
                patchCenter.setPageFailure(null)
                patchCenter.setFailure(null)
            },
            onCopyLog = {
                val lines = patchLog.joinToString("\n")
                val text = if (patchFailure.isNullOrBlank()) lines else patchFailure + "\n\n" + lines
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("XPatch", text)))
                    showMessage("已复制打包日志")
                }
            },
        )
    }

    pendingUserInstall?.let { app ->
        val target = homeUser
        XPatchDialog(
            onDismiss = { pendingUserInstall = null },
            title = "安装到 " + UserDirectory.labelOf(target),
            actions = listOf(
                DialogAction("取消") { pendingUserInstall = null },
                DialogAction("安装") {
                    pendingUserInstall = null
                    scope.launch {
                        patchCenter.setBusy("正在安装…")
                        val ok = withContext(Dispatchers.IO) {
                            SilentInstaller(context, gateways).installExisting(app.packageName, target)
                        }
                        patchCenter.setBusy(null)
                        services.userPackages.invalidate(target)
                        catalogCenter.bumpRefreshTick()
                        requestCatalogRefresh(true, true)
                        DiagLog.add(if (ok) 1 else 3, 20)
                        token++
                    }
                },
            ),
        ) {
            Column {
                Text(app.label, style = MiuixTheme.textStyles.body2)
                Spacer(Modifier.height(Space.xxs))
                Text(
                    app.packageName,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(Space.s))
                Text(
                    "静默覆盖安装至目标用户，应用数据保留。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    confirmInstall?.let { outcome ->
        XPatchDialog(
            onDismiss = { patchCenter.setConfirmInstall(null) },
            title = "安装到",
            actions = listOf(
                DialogAction("取消") { patchCenter.setConfirmInstall(null) },
                DialogAction("安装") {
                    val picked = pendingInstallUsers
                    patchCenter.setConfirmInstall(null)
                    beginInstall(outcome, picked)
                },
            ),
        ) {
            Column {
                Text(outcome.label, style = MiuixTheme.textStyles.body2)
                Spacer(Modifier.height(Space.xxs))
                Text(
                    outcome.packageName,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(Space.s))
                UserTargetRows(users, pendingInstallUsers) { id ->
                    patchCenter.setPendingInstallUsers(if (id in pendingInstallUsers && pendingInstallUsers.size > 1) {
                            pendingInstallUsers - id
                        } else {
                            pendingInstallUsers + id
                        },
                    )
                }
            }
        }
    }

    pendingInstall?.let { outcome ->
        if (showPendingUserDialog) {
            UserTargetDialog(
                users = users,
                selected = pendingInstallUsers,
                onConfirm = { picked ->
                    patchCenter.setShowPendingUserDialog(false)
                    patchCenter.setPendingInstallUsers(picked)
                },
                onDismiss = { patchCenter.setShowPendingUserDialog(false) },
            )
        }
        val installActions = buildList {
            add(DialogAction("返回") { patchCenter.setPendingInstall(null) })
            add(
                DialogAction("卸载原应用", destructive = true) {
                    val target = pendingInstall
                    patchCenter.setPendingInstall(null)
                    patchCenter.setPendingUninstall(target)
                },
            )
            if (!outcome.restore) {
                add(
                    DialogAction("继续安装") {
                        patchCenter.setPendingInstall(null)
                        installOutcome(outcome.copy(installUsers = pendingInstallUsers))
                    },
                )
            }
        }
        XPatchDialog(
            onDismiss = { patchCenter.setPendingInstall(null) },
            title = "签名不一致",
            actions = installActions,
        ) {
            Column {
                InstallFact(label = "数据", value = if (outcome.forceOverwrite) "保留" else "清空且不可恢复")
                InstallFact(
                    label = "方式",
                    value = when {
                        outcome.restore -> "卸载当前应用后安装内嵌原包"
                        outcome.forceOverwrite -> "保留数据卸载后重装"
                        else -> "卸载原包后安装新包"
                    },
                )
                if (outcome.forceOverwrite) {
                    InstallFact(label = "条件", value = "需要 Shizuku")
                }
                if (users.size > 1) {
                    InstallFact(label = "安装到", value = userTargetText(pendingInstallUsers))
                    Spacer(Modifier.height(Space.xs))
                    MiuixTextButton(
                        text = "更改安装用户",
                        onClick = { patchCenter.setShowPendingUserDialog(true) },
                        colors = ButtonDefaults.textButtonColors(
                            color = Color.Transparent,
                            textColor = MiuixTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    pendingUninstall?.let { outcome ->
        XPatchDialog(
            onDismiss = { patchCenter.setPendingUninstall(null) },
            title = "卸载原应用",
            actions = listOf(
                DialogAction("取消") { patchCenter.setPendingUninstall(null) },
                DialogAction("继续卸载", destructive = true) {
                    patchCenter.setUninstallingTarget(outcome)
                    patchCenter.setPendingUninstall(null)
                    val launched = runCatching {
                        uninstallLauncher.launch(
                            InstallHelper.uninstallIntent(outcome.packageName),
                        )
                    }.isSuccess
                    if (!launched) {
                        patchCenter.setUninstallingTarget(null)
                        patchCenter.setPageFailure("无可用卸载界面，请在系统设置手动卸载 " + outcome.packageName)
                    }
                },
            ),
        ) {
            Column {
                InstallFact(label = "数据", value = "清空且不可恢复")
                InstallFact(label = "方式", value = "系统卸载")
            }
        }
    }

    installBlocked?.let { pending ->
        XPatchDialog(
            onDismiss = { patchCenter.setInstallBlocked(null) },
            title = "需要安装权限",
            actions = listOf(
                DialogAction("返回") { patchCenter.setInstallBlocked(null) },
                DialogAction("去授权") {
                    InstallHelper.openInstallPermission(context)
                    patchCenter.setInstallBlocked(null)
                },
            ),
        ) {
            Text(
                "需开启「安装未知应用」权限后才能安装 " +
                    pending.packageName,
                style = MiuixTheme.textStyles.body2,
            )
        }
    }

    val restartDialog by RestartCenter.dialog.collectAsState()
    if (restartDialog.isNotEmpty()) {
        val single = restartDialog.singleOrNull()
        var restarting by remember { mutableStateOf(false) }
        XPatchDialog(
            onDismiss = { RestartCenter.dismissDialog() },
            title = if (single != null) "需要重启 " + single.label else "需要重启 " + restartDialog.size + " 个应用",
            actions = listOf(
                DialogAction("稍后") { RestartCenter.dismissDialog() },
                DialogAction(
                    label = if (single != null) "立即重启" else "全部重启",
                    enabled = !restarting,
                ) {
                    if (single != null) {
                        RestartCenter.restartNow(context, single.packageName, single.userId)
                    } else {
                        val targets = restartDialog
                        restarting = true
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                RestartCenter.restartAll(context, targets)
                            }
                            restarting = false
                        }
                    }
                },
            ),
        ) {
            if (single != null) {
                Text(single.reason, style = MiuixTheme.textStyles.footnote1)
            } else {
                RestartListRows(restartDialog, enabled = !restarting) { request ->
                    restarting = true
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            RestartCenter.restartNow(context, request.packageName, request.userId)
                        }
                        restarting = false
                    }
                }
            }
        }
    }

    failure?.let { message ->
        XpDiagnosticDialog(
            title = failureTitleOf(message),
            summary = message.lineSequence().firstOrNull { it.isNotBlank() } ?: message,
            onDismiss = { patchCenter.setPageFailure(null) },
            code = failureCodeOf(message),
            technicalDetail = message,
            onCopied = { showMessage("已复制诊断信息") },
        )
    }
}

@Composable
private fun InstallFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label + "：",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(ListMetrics.labelWidth),
        )
        Text(
            value,
            style = MiuixTheme.textStyles.footnote1,
            color = if (label == "数据") MiuixTheme.colorScheme.error
            else MiuixTheme.colorScheme.onSurface,
        )
    }
    Spacer(Modifier.height(Space.s))
}

private fun failureTitleOf(message: String): String = when {
    message.startsWith("还原失败") -> "还原失败"
    "签名" in message && ("安装" in message || "卸载" in message) -> "安装失败"
    "优化" in message || "Dexopt" in message -> "优化失败"
    "安装" in message -> "安装失败"
    "卸载" in message -> "卸载失败"
    "日志导出" in message -> "日志导出失败"
    "日志" in message -> "日志读取失败"
    "备份" in message || "恢复" in message -> "备份恢复失败"
    "导入" in message || "配置" in message -> "配置导入失败"
    else -> "操作失败"
}

private fun failureCodeOf(message: String): String = when {
    message.startsWith("还原失败") -> "ERR-RESTORE"
    "签名" in message && ("安装" in message || "卸载" in message) -> "ERR-SIGN"
    "优化" in message || "Dexopt" in message -> "ERR-DEXOPT"
    "安装" in message -> "ERR-INSTALL"
    "卸载" in message -> "ERR-UNINSTALL"
    "日志导出" in message -> "ERR-EXPORT"
    "日志" in message -> "ERR-LOG"
    "备份" in message || "恢复" in message -> "ERR-BACKUP"
    "导入" in message || "配置" in message -> "ERR-IMPORT"
    else -> "ERR-OP"
}

@Suppress("DEPRECATION")
private fun buildRepoSnapshot(
    context: Context,
    repoStore: RepoStore,
    repoModules: List<RepoStore.RepoModule>,
    patchedApps: List<AppInfo>,
): RepoInstallSnapshot {
    val cache = runCatching { repoStore.cacheSnapshot() }
        .getOrDefault(RepoStore.CacheSnapshot.Empty)

    val wanted = HashSet<String>(repoModules.size + patchedApps.size + cache.versions.size)
    repoModules.forEach { wanted.add(it.packageName) }
    patchedApps.forEach { wanted.add(it.packageName) }
    cache.versions.keys.forEach { wanted.add(it) }
    if (wanted.isEmpty()) return RepoInstallSnapshot.Empty

    val pm = context.packageManager
    val installed = HashMap<String, RepoInstalledApp>(wanted.size * 2)
    for (pkg in wanted) {
        val info = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
        installed[pkg] = RepoInstalledApp(
            versionName = info?.versionName,
            versionCode = info?.versionCode?.toLong(),
            lastUpdateTime = info?.lastUpdateTime ?: 0L,
        )
    }
    for (app in patchedApps) {
        val current = installed[app.packageName] ?: RepoInstalledApp(null, null, 0L)
        installed[app.packageName] = current.copy(versionName = app.versionName)
    }

    val badge = cache.entries.count { entry ->
        val info = runCatching { pm.getPackageInfo(entry.packageName, 0) }.getOrNull()
        ModuleUpdate.isUpdate(entry.version, 0L, info?.versionName, info?.versionCode?.toLong())
    }

    return RepoInstallSnapshot(installed = installed, cache = cache, badge = badge)
}

@Composable
private fun DownloadAction(
    progress: Int?,
    badge: Int,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        MiuixIconButton(onClick = onClick) {
            MiuixIcon(
                imageVector = Icons.Rounded.Download,
                contentDescription = "下载管理",
                modifier = Modifier.size(if (progress != null) IconSize.medium else IconSize.large),
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
        if (progress != null) {
            CircularProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.size(ControlHeight.min),
                strokeWidth = StrokeWidth.stroke,
            )
        } else if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = Space.xs, end = Space.xs)
                    .size(ListMetrics.busyDotSize)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary),
            )
        }
    }
}

private fun patchPackageName(target: PatchTarget): String = when (target) {
    is PatchTarget.Installed -> target.app.packageName
    is PatchTarget.FromFile -> target.packageName.orEmpty()
}

private data class HomeSplit(
    val visible: List<AppInfo>,
    val hidden: List<AppInfo>,
)
