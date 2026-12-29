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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.xpatch.BuildConfig
import io.xpatch.R
import io.xpatch.data.AppLanguage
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
import io.xpatch.data.PaletteStyle
import io.xpatch.data.PatchExportRef
import io.xpatch.data.PermissionCenter
import io.xpatch.data.RepoStore
import io.xpatch.data.RestartCenter
import io.xpatch.data.RuntimeLogStore
import io.xpatch.data.SettingsStore
import io.xpatch.data.ShellStatus
import io.xpatch.data.SoftwareSource
import io.xpatch.data.ThemeColor
import io.xpatch.data.ThemeColorSpec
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
import io.xpatch.ui.components.EmptyState
import io.xpatch.ui.components.GlassBottomBar
import io.xpatch.ui.components.GlassMenuHost
import io.xpatch.ui.components.GlassMenuHostState
import io.xpatch.ui.components.LiquidBottomTabs
import io.xpatch.ui.components.LocalGlassMenuHost
import io.xpatch.ui.components.PatchProgress
import io.xpatch.ui.components.PatchProgressDialog
import io.xpatch.ui.components.RestartListRows
import io.xpatch.ui.components.SearchField
import io.xpatch.ui.components.UserTargetDialog
import io.xpatch.ui.components.UserTargetRows
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.components.XpBanner
import io.xpatch.ui.components.XpDiagnosticDialog
import io.xpatch.ui.components.glassMenuAnchor
import io.xpatch.ui.components.rememberDownloadFlight
import io.xpatch.ui.components.rememberGlassMenuController
import io.xpatch.ui.components.userTargetText
import io.xpatch.ui.format.formatDateTime
import io.xpatch.ui.format.formatVersion
import io.xpatch.ui.theme.AnimationQuality
import io.xpatch.ui.theme.ControlHeight
import io.xpatch.ui.theme.IconSize
import io.xpatch.ui.theme.ListMetrics
import io.xpatch.ui.theme.LocalAnimationQuality
import io.xpatch.ui.theme.LocalOs4Backdrop
import io.xpatch.ui.theme.LocalXpDark
import io.xpatch.ui.theme.Motion
import io.xpatch.ui.theme.PagePad
import io.xpatch.ui.theme.Space
import io.xpatch.ui.theme.StrokeWidth
import io.xpatch.ui.theme.os4Backdrop
import io.xpatch.ui.theme.rememberOs4Backdrop
import io.xpatch.ui.util.AdaptiveWidth
import io.xpatch.ui.util.LocalBottomBarPadding
import io.xpatch.ui.util.LocalPageKey
import io.xpatch.ui.util.LocalScrollStateStore
import io.xpatch.ui.util.LocalTopBarPadding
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
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TopAppBarState
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Store
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

@Composable
fun MainScaffold(
    onlineTaskRequest: Int = -1,
    onOnlineTaskHandled: () -> Unit = {},
    onThemeModeChange: (Int) -> Unit = {},
    onThemeColorChange: (ThemeColor) -> Unit = {},
    onCustomSeedChange: (Long) -> Unit = {},
    onUseDynamicColorChange: (Boolean) -> Unit = {},
    onUseMonetChange: (Boolean) -> Unit = {},
    onPaletteStyleChange: (PaletteStyle) -> Unit = {},
    onColorSpecChange: (ThemeColorSpec) -> Unit = {},
    onOledDarkChange: (Boolean) -> Unit = {},
    onOnboardingDone: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = context as? Activity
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
    var repoSearchQuery by remember { mutableStateOf("") }
    var apkBrowserQuery by remember { mutableStateOf("") }
    var pickerQuery by remember { mutableStateOf("") }
    var scopeQuery by remember { mutableStateOf("") }
    var scopeSort by remember { mutableIntStateOf(0) }
    var scopeReversed by remember { mutableStateOf(false) }
    val includeSystem = catalogState.includeSystem
    var addMenuBounds by remember { mutableStateOf(Rect.Zero) }
    var repoMenuBounds by remember { mutableStateOf(Rect.Zero) }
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
    val catalogRevision = catalogState.catalogRevision
    val catalogRequests = remember { Channel<Unit>(Channel.CONFLATED) }
    var catalogNeedsScan by remember { mutableStateOf(false) }
    var catalogForceScan by remember { mutableStateOf(false) }
    val requestCatalogRefresh: (Boolean, Boolean) -> Unit = { scan, force ->
        catalogNeedsScan = catalogNeedsScan || scan
        catalogForceScan = catalogForceScan || force
        catalogRequests.trySend(Unit)
    }
    var pendingInstallRefresh by remember { mutableStateOf(false) }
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
    val library = repoState.library
    val repoModules = remember(repoState.catalog) { repoState.catalog.values.toList() }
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
            patchCenter.setBusy(context.getString(R.string.busy_reading_apk))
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
                patchCenter.setPageFailure(context.getString(R.string.failure_apk_info_unreadable))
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
            patchCenter.setBusy(context.getString(R.string.busy_reading_apk))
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
                patchCenter.setPageFailure(context.getString(R.string.failure_read_picked_file))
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
            patchCenter.setPageFailure(context.getString(R.string.failure_backup_unrecognized))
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
            patchCenter.setBusy(context.getString(R.string.busy_backing_up))
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        backupArchive.write(output, scopes)
                    } ?: error(context.getString(R.string.failure_backup_write_file))
                }
            }
            patchCenter.setBusy(null)
            outcome.onSuccess {
                DiagLog.add(1, 4)
            }.onFailure {
                withContext(Dispatchers.IO) { exportStore.delete(uri.toString()) }
                DiagLog.add(3, 4)
                patchCenter.setPageFailure(context.getString(R.string.failure_backup_failed, it.message ?: context.getString(R.string.error_unknown)))
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            patchCenter.setBusy(context.getString(R.string.busy_reading_backup))
            val staged = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "restore").apply {
                        deleteRecursively()
                        mkdirs()
                    }
                    val target = File(dir, "picked-backup")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: error(context.getString(R.string.failure_read_picked_file))
                    target
                }
            }
            patchCenter.setBusy(null)
            staged.onSuccess { file -> exportCenter.setPendingRestorePath(file.absolutePath) }
                .onFailure { patchCenter.setPageFailure(context.getString(R.string.failure_backup_read_failed, it.message ?: context.getString(R.string.error_unknown))) }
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
            title = stringResource(R.string.backup_restore_title),
            actions = listOf(
                DialogAction(stringResource(R.string.action_cancel), onClick = dismissRestore),
                DialogAction(stringResource(R.string.backup_restore_confirm), destructive = true) {
                    val path = pendingRestorePath
                    val scopeRestored = preview.scopes.contains(BackupArchive.Scope.SCOPE)
                    exportCenter.setPendingRestorePreview(null)
                    exportCenter.setPendingRestorePath(null)
                    if (path != null) {
                        scope.launch {
                            patchCenter.setBusy(context.getString(R.string.busy_restoring_backup))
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
                                onUseDynamicColorChange(reloaded.useDynamicColor)
                                onUseMonetChange(reloaded.useMonet)
                                onPaletteStyleChange(reloaded.paletteStyle)
                                onColorSpecChange(reloaded.colorSpec)
                                onOledDarkChange(reloaded.oledDark)
                                settingsCenter.reloadSignatures()
                                repository.invalidate()
                                repoStore.invalidate()
                                historyStore.invalidate()
                                historyCenter.refresh()
                                token++
                                if (scopeRestored) {
                                    patchCenter.setBusy(context.getString(R.string.busy_syncing_scope))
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
                                    patchCenter.setPageFailure(
                                        context.getString(
                                            R.string.failure_restore_incomplete,
                                            restored.warnings.firstOrNull() ?: restored.summary,
                                        ),
                                    )
                                }
                            }.onFailure {
                                patchCenter.setBusy(null)
                                DiagLog.add(3, 5)
                                patchCenter.setPageFailure(context.getString(R.string.failure_restore_failed, it.message ?: context.getString(R.string.error_unknown)))
                            }
                            runCatching { File(path).delete() }
                        }
                    }
                },
            ),
        ) {
            Text(
                stringResource(R.string.backup_zip_header, preview.versionName),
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
                val title = stringResource(item.titleRes)
                Text(
                    if (count > 0) stringResource(R.string.backup_scope_item_line, title, count) else "· " + title,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
            Spacer(Modifier.height(Space.s))
            Text(
                stringResource(R.string.backup_restore_warning),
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
                patchCenter.setPageFailure(context.getString(R.string.failure_export_dir_unwritable))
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
                    val appContext = AppLanguage.localizedContext(context.applicationContext)
                    val extras = buildMap {
                        put(
                            appContext.getString(R.string.env_extra_shizuku_key),
                            appContext.getString(
                                when {
                                    shellState.granted -> R.string.env_extra_shizuku_granted
                                    shellState.available -> R.string.env_extra_shizuku_available
                                    else -> R.string.env_extra_shizuku_unavailable
                                },
                            ),
                        )
                        put(
                            appContext.getString(R.string.env_extra_runtime_snapshot_count),
                            (logsRuntime.snapshot?.totalLoaded ?: 0).toString(),
                        )
                        put(
                            appContext.getString(R.string.env_extra_runtime_file_count),
                            appContext.getString(
                                R.string.env_extra_runtime_file_count_value,
                                logsRuntime.snapshot?.fileCount ?: 0,
                                logsRuntime.snapshot?.loadedFiles ?: 0,
                            ),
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
                            putEntry("environment-info.txt", EnvInfoCollector.collect(appContext, extras))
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
                patchCenter.setPageFailure(context.getString(R.string.failure_log_export_failed, it.message ?: context.getString(R.string.error_unknown)))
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
                appendLog(context.getString(R.string.log_dir_refresh_failed, error.message ?: context.getString(R.string.error_unknown)))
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
                val force = pendingInstallRefresh
                pendingInstallRefresh = false
                requestCatalogRefresh(true, force)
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
            ContextCompat.RECEIVER_EXPORTED,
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
        if (nav.tab == Tab.Modules && (repoModules.isEmpty() || repoCenter.isCheckDue())) {
            repoCenter.checkForUpdates()
        }
    }

    BackHandler(enabled = nav.canBack) { nav.back() }

    val title: String = when (val current = nav.page) {
        is Page.Home -> when (nav.tab) {
            Tab.Home -> stringResource(R.string.tab_home)
            Tab.Modules -> stringResource(R.string.tab_modules)
            Tab.Logs -> stringResource(R.string.tab_logs)
            Tab.Settings -> stringResource(R.string.tab_settings)
        }
        is Page.Picker -> stringResource(R.string.page_picker_title)
        is Page.FileBrowser -> stringResource(R.string.page_file_browser_title)
        is Page.Signatures -> stringResource(R.string.page_signatures_title)
        is Page.AppearanceSettings -> stringResource(R.string.page_appearance_title)
        is Page.LogSettings -> stringResource(R.string.logs_settings_title)
        is Page.Users -> stringResource(R.string.page_users_title)
        is Page.Releases -> stringResource(R.string.page_releases_title)
        is Page.Config -> stringResource(R.string.page_config_title)
        is Page.ModuleScope -> current.module.label
        is Page.AppScope -> current.app.label
        is Page.ModuleDetail -> current.module.label
        is Page.Repo -> stringResource(R.string.page_repo_title)
        is Page.RepoLibrary -> stringResource(R.string.repo_library_title)
        is Page.ModuleUpdates -> stringResource(R.string.module_updates_page_title)
        is Page.RepoDownloads -> stringResource(R.string.page_downloads_title)
        is Page.OnlineDownloads -> stringResource(R.string.page_downloads_title)
        is Page.RepoDetail -> repoState.catalog[current.module.packageName]?.name ?: current.module.name
        is Page.PatchHistory -> if (historyTab == 1) {
            stringResource(R.string.history_tab_original)
        } else {
            stringResource(R.string.history_tab_history)
        }
        is Page.About -> stringResource(R.string.page_about_title)
        is Page.Disclaimer -> stringResource(R.string.page_disclaimer_title)
        is Page.Acknowledgements -> stringResource(R.string.ack_title)
        is Page.LogModule -> if (current.framework) stringResource(LogLayer.Framework.labelRes)
        else labelOf(current.module)
    }

    val topBarStates = remember { mutableMapOf<String, TopAppBarState>() }
    val topBarState = topBarStates.getOrPut(navKeyOf(nav.page, nav.tab)) {
        TopAppBarState(-Float.MAX_VALUE, 0f, 0f)
    }
    val miuixBehavior = MiuixScrollBehavior(state = topBarState)
    val scrollConnection = miuixBehavior.nestedScrollConnection
    val topBarActionsFloating = remember(topBarState) {
        derivedStateOf { topBarState.contentOffset < -1f || topBarState.overscrollOffset < -1f }
    }
    val liquidBottomBar = settings.bottomBarStyle == SettingsStore.BOTTOM_BAR_LIQUID
    val contentBackdrop = if (liquidBottomBar) {
        rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    } else {
        rememberOs4Backdrop(settings.useBlur)
    }
    val glassBackdrop = contentBackdrop.takeIf { settings.useBlur }
    val glassMenuHost = remember { GlassMenuHostState() }
    LaunchedEffect(navFlowKey) { glassMenuHost.dismiss() }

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
        showMessage(context.getString(R.string.msg_online_target_switched))
    }

    val installerLabel = remember(settings.installerPackage) {
        if (settings.installerPackage.isBlank()) context.getString(R.string.system_default)
        else InstallHelper.installerLabel(context, settings.installerPackage)
    }

    val fallbackModuleInstall: (String, File, String) -> Unit = { _, file, pkg ->
        if (!InstallHelper.canInstall(context)) {
            patchCenter.setInstallBlocked(InstallBlock(pkg))
        } else {
            when (InstallHelper.installWithPreferred(context, file, settings.installerPackage)) {
                InstallLaunch.LAUNCHED -> pendingInstallRefresh = true
                InstallLaunch.LAUNCHED_FALLBACK -> {
                    pendingInstallRefresh = true
                    showMessage(context.getString(R.string.msg_installer_fallback))
                }
                InstallLaunch.NO_INSTALLER -> showMessage(context.getString(R.string.msg_no_installer))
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
            InstallLaunch.LAUNCHED -> pendingInstallRefresh = true
            InstallLaunch.LAUNCHED_FALLBACK -> {
                pendingInstallRefresh = true
                showMessage(context.getString(R.string.msg_installer_fallback))
            }
            InstallLaunch.NO_INSTALLER -> showMessage(context.getString(R.string.msg_no_installer))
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
        catalogRevision,
    ) {
        value = withContext(Dispatchers.IO) {
            buildRepoSnapshot(context, repoStore, repoModules, patchedApps)
        }
    }
    val repoUpdateSummary = remember(repoModules, repoSnapshot.value) {
        ModuleUpdate.summarizeUpdates(repoModules, repoSnapshot.value)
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
                    showMessage(context.getString(R.string.msg_module_downloaded, event.module.name))
                    token++
                }

                is DownloadCenter.Event.Failed -> {
                    DiagLog.add(3, 10)
                    showMessage(event.module?.let { context.getString(R.string.text_pair_colon, event.message, it.name) } ?: event.message)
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
                        showMessage(context.getString(R.string.msg_original_saved))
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
                    error = context.getString(R.string.online_error_not_listed),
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
                    error = listResult.exceptionOrNull()?.message ?: context.getString(R.string.online_no_version),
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
                        showOnlineNotice(context.getString(R.string.online_check_failed_title), context.getString(R.string.online_check_failed_body), error.toString())
                    } else {
                        showOnlineNotice(context.getString(R.string.online_not_found_title), context.getString(R.string.online_not_found_body, pkg), context.getString(R.string.online_error_not_listed))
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
                        showOnlineNotice(context.getString(R.string.online_history_read_failed_title), context.getString(R.string.online_history_read_failed_body, app.name), error.toString())
                    } else {
                        showOnlineNotice(context.getString(R.string.online_no_version), context.getString(R.string.online_no_version_body, app.name), context.getString(R.string.online_version_list_empty))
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
                    onFailure = { buildOnlinePrompt(app, emptyList(), target = target, error = it.message ?: context.getString(R.string.online_fetch_failed)) },
                ))
            } else {
                onlineCenter.setPrompt(null)
                showMessage(context.getString(R.string.msg_local_original_opened))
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
                showMessage(context.getString(R.string.msg_version_already_downloading))
            } else {
                val target = onlineTargetPending
                onlineCenter.setTargetPending(null)
                if (target != null) applyOnlineTarget(target, cached)
            }
            return@use
        }
        onlineCenter.setCapsule(OnlineCapsuleState.DOWNLOADING)
        onlineCenter.setProgress(OnlineProgress(app, version, -1L, onlyDownload))
        scope.launch {
            val resolved = runCatching { onlineCenter.onlineStore.detail(app, version) }.getOrDefault(version)
            val wasHidden = onlineProgress == null
            val id = DownloadCenter.startOnline(context, onlineCenter.onlineStore, app, resolved)
            onlineVersionsById[id] = Pair(app, resolved)
            if (!wasHidden) {
                onlineCenter.setProgress(OnlineProgress(app, resolved, id, onlyDownload))
            }
        }
    }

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
            val cachedFile = try {
                withContext(Dispatchers.IO) { repoStore.cachedApk(requested) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                repoCenter.setError(error.message)
                DiagLog.add(3, 10)
                showMessage(context.getString(R.string.msg_download_record_unreadable))
                return@launch
            }
            if (cachedFile != null) {
                installModuleFile(module.name, cachedFile, module.packageName)
                return@launch
            }
            val started = try {
                repoCenter.startDownload(module, version)
            } catch (error: Exception) {
                repoCenter.setError(error.message)
                DiagLog.add(3, 10)
                showMessage(context.getString(R.string.msg_download_failed, module.name))
                return@launch
            }
            if (!started) {
                showMessage(context.getString(R.string.msg_version_downloading))
                return@launch
            }
            DiagLog.add(2, 10)
            if (start == null || nav.page != source || flight?.launchFrom(start) != true) {
                val label = if (version == null) module.name else module.name + " " + formatVersion(version.version)
                showMessage(context.getString(R.string.msg_download_started, label))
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
                                state.status == ShellStatus.NOT_INSTALLED -> context.getString(R.string.shell_not_installed)
                                !services.registry.managerInstalled -> context.getString(R.string.shell_not_installed_current_user)
                                state.available -> context.getString(R.string.shell_no_permission)
                                else -> context.getString(R.string.shell_not_running)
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
            onUseDynamicColorChange = {
                settingsCenter.setUseDynamicColor(it)
                onUseDynamicColorChange(it)
            },
            onUseMonetChange = {
                settingsCenter.setUseMonet(it)
                onUseMonetChange(it)
            },
            onPaletteStyleChange = {
                settingsCenter.setPaletteStyle(it)
                onPaletteStyleChange(it)
            },
            onColorSpecChange = {
                settingsCenter.setColorSpec(it)
                onColorSpecChange(it)
            },
            onColorPickerStyleChange = {
                settingsCenter.setColorPickerStyle(it)
            },
            onOledDarkChange = {
                settingsCenter.setOledDark(it)
                onOledDarkChange(it)
            },
            onUseBlurChange = {
                settingsCenter.setUseBlur(it)
            },
            onBottomBarChange = {
                settingsCenter.setBottomBarStyle(it)
            },
            onLiquidGlassLevelChange = {
                settingsCenter.setLiquidGlassLevel(it)
            },
            onShowSystemChange = {
                settingsCenter.setShowSystemApps(it)
                token++
            },
            onLanguageChange = {
                settingsCenter.setLanguage(it)
                ManagerServices.reset()
                activity?.recreate()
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

    CompositionLocalProvider(
        LocalOs4Backdrop provides glassBackdrop,
        LocalGlassMenuHost provides glassMenuHost,
    ) {
        val glassMenu = rememberGlassMenuController()
    Box(Modifier.fillMaxSize()) {
    MiuixScaffold(
        modifier = flight?.overlay ?: Modifier,
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            GlassTopAppBar(
                title = title,
                expandable = !(nav.page is Page.Home && nav.tab == Tab.Logs),
                scrollBehavior = miuixBehavior,
                progressiveBlur = glassBackdrop != null,
                backgroundAlpha = { topBarState.overlappedFraction.coerceIn(0f, 1f) },
                backdrop = glassBackdrop,
                style = GlassDefaults.style(LocalXpDark.current),
                navigationIcon = {
                    if (nav.page !is Page.Home) {
                        GlassIconButton(onClick = { nav.back() }) {
                            MiuixIcon(
                                imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                contentDescription = context.getString(R.string.cd_back),
                                modifier = Modifier.size(IconSize.large),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
                actions = {
                    if (nav.page is Page.Home && nav.tab == Tab.Home) {
                        GlassIconButton(onClick = { nav.navigate(Page.PatchHistory) }) {
                            MiuixIcon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = context.getString(R.string.cd_patch_history),
                                modifier = Modifier.size(IconSize.large),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (nav.page is Page.Home && nav.tab == Tab.Modules) {
                        GlassIconButton(onClick = { nav.navigate(Page.Repo) }) {
                            MiuixIcon(
                                imageVector = MiuixIcons.Symbol.Store.toImageVector(),
                                contentDescription = context.getString(R.string.page_repo_title),
                                modifier = Modifier.size(IconSize.large),
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (nav.page is Page.Repo) {
                        val actionBarAlpha by animateFloatAsState(
                            targetValue = if (topBarActionsFloating.value) 1f else 0f,
                            animationSpec = GlassMotion.topBarButtonFloat(),
                            label = "topBarActionsAlpha",
                        )
                        GlassFloatingToolbar(
                            backdrop = glassBackdrop,
                            surfaceAlpha = actionBarAlpha,
                            cornerRadius = ControlHeight.min / 2,
                            outSidePadding = PaddingValues(0.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DownloadAction(
                                    progress = moduleDownloadPercent,
                                    badge = repoUpdateSummary.count,
                                    modifier = flight?.receiver ?: Modifier,
                                    onClick = { nav.navigate(Page.RepoDownloads) },
                                )
                                Box(Modifier.glassMenuAnchor { repoMenuBounds = it }) {
                                    IconButton(onClick = {
                                        glassMenu.show(repoMenuBounds) {
                                            GlassPopupItem(
                                                text = stringResource(R.string.module_updates_page_title),
                                                onClick = {
                                                    glassMenu.dismiss()
                                                    nav.navigate(Page.ModuleUpdates)
                                                },
                                            )
                                            GlassPopupItem(
                                                text = stringResource(R.string.module_updates_recheck),
                                                onClick = {
                                                    glassMenu.dismiss()
                                                    scope.launch { repoCenter.checkForUpdates() }
                                                },
                                            )
                                        }
                                    }) {
                                        MiuixIcon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = context.getString(R.string.logs_more_actions_cd),
                                            modifier = Modifier.size(IconSize.large),
                                            tint = MiuixTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (nav.page is Page.ModuleUpdates) {
                        val actionBarAlpha by animateFloatAsState(
                            targetValue = if (topBarActionsFloating.value) 1f else 0f,
                            animationSpec = GlassMotion.topBarButtonFloat(),
                            label = "topBarActionsAlpha",
                        )
                        GlassFloatingToolbar(
                            backdrop = glassBackdrop,
                            surfaceAlpha = actionBarAlpha,
                            cornerRadius = ControlHeight.min / 2,
                            outSidePadding = PaddingValues(0.dp),
                        ) {
                            Box(Modifier.glassMenuAnchor { repoMenuBounds = it }) {
                                IconButton(onClick = {
                                    glassMenu.show(repoMenuBounds) {
                                        GlassPopupItem(
                                            text = stringResource(R.string.module_updates_recheck),
                                            onClick = {
                                                glassMenu.dismiss()
                                                scope.launch { repoCenter.checkForUpdates() }
                                            },
                                        )
                                        GlassPopupItem(
                                            text = stringResource(R.string.page_repo_title),
                                            onClick = {
                                                glassMenu.dismiss()
                                                nav.navigate(Page.Repo)
                                            },
                                        )
                                    }
                                }) {
                                    MiuixIcon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = context.getString(R.string.logs_more_actions_cd),
                                        modifier = Modifier.size(IconSize.large),
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                },
                bottomContent = {
                    val searchPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    when {
                        nav.page is Page.Home && nav.tab == Tab.Modules -> SearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = stringResource(R.string.scope_search_placeholder),
                            outsidePadding = searchPadding,
                            backdrop = glassBackdrop,
                        )
                        nav.page is Page.Home && nav.tab == Tab.Logs -> SearchField(
                            value = if (logsState.tab == LogsTab.Runtime) logsState.query else logsState.crashQuery,
                            onValueChange = {
                                if (logsState.tab == LogsTab.Runtime) {
                                    logsState.query = it
                                } else {
                                    logsState.crashQuery = it
                                }
                            },
                            placeholder = stringResource(
                                if (logsState.tab == LogsTab.Runtime) {
                                    R.string.logs_search_placeholder
                                } else {
                                    R.string.logs_search_crash_placeholder
                                },
                            ),
                            outsidePadding = searchPadding,
                            backdrop = glassBackdrop,
                        )
                        nav.page is Page.Picker -> SearchField(
                            value = pickerQuery,
                            onValueChange = { pickerQuery = it },
                            placeholder = stringResource(R.string.repo_search_app_placeholder),
                            outsidePadding = searchPadding,
                            backdrop = glassBackdrop,
                        )
                        nav.page is Page.FileBrowser -> SearchField(
                            value = apkBrowserQuery,
                            onValueChange = { apkBrowserQuery = it },
                            placeholder = stringResource(R.string.apk_browser_search_placeholder),
                            outsidePadding = searchPadding,
                            backdrop = glassBackdrop,
                        )
                        nav.page is Page.LogModule -> SearchField(
                            value = logDetailState.query,
                            onValueChange = { logDetailState.query = it },
                            placeholder = stringResource(R.string.logs_search_placeholder),
                            outsidePadding = searchPadding,
                            backdrop = glassBackdrop,
                        )
                        nav.page is Page.Repo -> SearchField(
                            value = repoSearchQuery,
                            onValueChange = { repoSearchQuery = it },
                            placeholder = stringResource(R.string.repo_search_placeholder),
                            outsidePadding = searchPadding,
                            backdrop = glassBackdrop,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (showAddButton) {
                Box(Modifier.glassMenuAnchor { addMenuBounds = it }) {
                    GlassPillButton(
                        onClick = {
                            glassMenu.show(addMenuBounds) {
                                GlassPopupItem(
                                    text = context.getString(R.string.add_app_choose_installed),
                                    summary = context.getString(R.string.add_app_choose_installed_summary),
                                    onClick = {
                                        glassMenu.dismiss()
                                        nav.navigate(Page.Picker)
                                        requestCatalogRefresh(true, false)
                                    },
                                )
                                GlassPopupItem(
                                    text = context.getString(R.string.add_app_choose_apk),
                                    summary = context.getString(R.string.add_app_choose_apk_summary),
                                    onClick = {
                                        glassMenu.dismiss()
                                        if (settings.filePickerMode == SettingsStore.PICKER_MODE_BUILTIN) {
                                            nav.navigate(Page.FileBrowser)
                                        } else {
                                            apkPicker.launch(
                                                arrayOf("application/vnd.android.package-archive", "*/*"),
                                            )
                                        }
                                    },
                                )
                            }
                        },
                        backdrop = glassBackdrop,
                    ) {
                        MiuixIcon(
                            MiuixIcons.Symbol.Add.toImageVector(),
                            contentDescription = context.getString(R.string.cd_add_app),
                            modifier = Modifier.size(IconSize.large),
                            tint = MiuixTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(Space.s))
                        Text(
                            context.getString(R.string.cd_add_app),
                            style = MiuixTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (nav.page is Page.Home) {
                if (liquidBottomBar && contentBackdrop != null) {
                    LiquidBottomTabs(
                        current = nav.tab,
                        backdrop = contentBackdrop,
                        glassLevel = settings.liquidGlassLevel,
                        onSelect = { nav.select(it) },
                        scrollSignal = { miuixBehavior.state.visualContentOffset },
                    )
                } else {
                    GlassBottomBar(
                        current = nav.tab,
                        onSelect = { nav.select(it) },
                        backdrop = glassBackdrop,
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .nestedScroll(scrollConnection)
                .background(
                    MiuixTheme.colorScheme.surface,
                )
                .os4Backdrop(contentBackdrop),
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
                topBarStates.keys.retainAll(liveKeys)
                val stale = retainedKeys - liveKeys
                stale.forEach { saveableStateHolder.removeState(it) }
                retainedKeys.clear()
                retainedKeys.addAll(liveKeys)
            }
            val bottomPadding = innerPadding.calculateBottomPadding() +
                if (showAddButton) ControlHeight.primary + Space.l else 0.dp
            CompositionLocalProvider(
                LocalPageKey provides pageKey,
                LocalTopBarPadding provides innerPadding.calculateTopPadding(),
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
                                context.getString(R.string.msg_module_reenabled, event.moduleLabel),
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
                                    DiagLog.add(if (repoCenter.checkForUpdates()) 1 else 3, 22)
                                }
                            }
                        },
                    )

                    Tab.Logs -> Column(modifier = Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
                        if (diagLogUnwritable) {
                            XpBanner(
                                icon = Icons.Rounded.Warning,
                                title = context.getString(R.string.banner_diag_unwritable_title),
                                subtitle = context.getString(R.string.banner_diag_unwritable_sub),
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
                        onOpenLogSettings = { nav.navigate(Page.LogSettings) },
                        )
                    }

                    Tab.Settings -> renderSettings(false)
                }

                is Page.RepoLibrary -> RepoLibraryScreen(
                    library = library,
                    storageFailed = repoState.libraryFailed,
                    onRetryStorage = repoCenter::loadLibrary,
                    refreshing = repoState.checking,
                    refreshFailed = repoState.checkFailed,
                    onRefresh = { scope.launch { repoCenter.checkForUpdates() } },
                    onOpenDetail = { module -> nav.navigate(Page.RepoDetail(module)) },
                )

                is Page.Repo -> RepoPageScreen(
                    library = library,
                    onOpenLibrary = { nav.navigate(Page.RepoLibrary) },
                    modules = repoModules,
                    busy = repoBusy,
                    snapshot = repoSnapshot.value,
                    readmeText = { pkg -> repoStore.readmeText(pkg) },
                    downloadTaskIds = repoState.downloadTaskIds,
                    downloadTask = { id -> downloadTasks[id] },
                    query = repoSearchQuery,
                    onQueryChange = { repoSearchQuery = it },
                    onRefresh = { scope.launch { repoCenter.checkForUpdates() } },
                    onOpenDetail = { module ->
                        nav.navigate(Page.RepoDetail(module))
                    },
                    onAction = { module, start -> downloadModule(module, start = start) },
                )

                is Page.ModuleUpdates -> ModuleUpdatesScreen(
                    modules = repoModules,
                    snapshot = repoSnapshot.value,
                    checking = repoState.checking,
                    checkFailed = repoState.checkFailed,
                    lastCheckedAt = repoState.lastCheckedAt,
                    downloadTaskIds = repoState.downloadTaskIds,
                    downloadTask = { id -> downloadTasks[id] },
                    onRecheck = { scope.launch { repoCenter.checkForUpdates() } },
                    onUpdate = { item ->
                        val file = repoStore.cachedApk(item.module)
                        if (file != null) {
                            installModuleFile(item.module.name, file, item.module.packageName)
                        } else {
                            downloadModule(item.module)
                        }
                    },
                    onInstall = { item ->
                        repoStore.cachedApk(item.module)?.let { file ->
                            installModuleFile(item.module.name, file, item.module.packageName)
                        }
                    },
                    onOpenDetail = { module -> nav.navigate(Page.RepoDetail(module)) },
                    onOpenRepo = { nav.navigate(Page.Repo) },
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
                        showMessage(if (ok) context.getString(R.string.msg_deleted) else context.getString(R.string.msg_delete_failed))
                        token++
                    },
                    onClearAll = {
                        runCatching { repoStore.clearCache() }
                        DiagLog.add(1, 24)
                        showMessage(context.getString(R.string.msg_cache_cleared))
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
                        showMessage(if (ok) context.getString(R.string.msg_deleted) else context.getString(R.string.msg_delete_failed))
                        onlineCenter.bumpDownloadDone()
                    },
                    error = onlineState.entriesError,
                    modifier = Modifier.padding(top = LocalTopBarPadding.current),
                )

                is Page.RepoDetail -> {
                    val module = repoState.catalog[current.module.packageName]
                    if (module == null) {
                        Box(Modifier.fillMaxSize().padding(top = LocalTopBarPadding.current)) {
                            EmptyState(stringResource(R.string.repo_library_removed))
                        }
                    } else {
                        var detailReadme by remember(module) { mutableStateOf<String?>(null) }
                        var detailVersions by remember(module) {
                            mutableStateOf<List<RepoStore.RemoteVersion>>(emptyList())
                        }
                        var versionsLoading by remember(module) { mutableStateOf(false) }
                        LaunchedEffect(module) {
                            detailReadme = withContext(Dispatchers.IO) {
                                repoStore.readmeText(module.packageName)
                            }
                        }
                        val detailSnapshot = repoSnapshot.value
                        RepoDetailScreen(
                            library = library,
                            module = module,
                            installed = detailSnapshot.versionNameOf(module.packageName),
                            installedVersionCode = detailSnapshot.versionCodeOf(module.packageName),
                            cached = detailSnapshot.isCached(module),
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
                                        runCatching { repoStore.versions(module.packageName) }
                                            .onSuccess { detailVersions = it }
                                            .onFailure {
                                                showMessage(context.getString(R.string.msg_history_versions_failed))
                                            }
                                        versionsLoading = false
                                    }
                                }
                            },
                            onOpenVersion = { version -> downloadModule(module, version) },
                            onAction = { downloadModule(module) },
                            onOpenGitHub = {
                                val url = "https://github.com/Xposed-Modules-Repo/" + Uri.encode(module.packageName)
                                runCatching { uriHandler.openUri(url) }.onFailure { showMessage(context.getString(R.string.msg_github_link_failed)) }
                            },
                        )
                    }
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
                            showMessage(context.getString(R.string.msg_copied_entry, entry.timeText))
                        },
                    )
                }

                is Page.Picker -> PickerScreen(
                    apps = catalogState.patchableApps,
                    query = pickerQuery,
                    onPick = { nav.navigate(Page.Config(PatchTarget.Installed(it))) },
                    includeSystem = includeSystem,
                    onToggleSystem = { catalogCenter.setIncludeSystem(it) },
                    loading = catalogState.catalogLoading,
                )

                is Page.FileBrowser -> ApkFileBrowserScreen(
                    query = apkBrowserQuery,
                    onQueryChange = { apkBrowserQuery = it },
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
                        appendLog(context.getString(R.string.log_reuse_artifact, record.apkPath))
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
                        showMessage(if (shared) context.getString(R.string.msg_system_share_started) else context.getString(R.string.msg_no_share_app))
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
                                showMessage(context.getString(R.string.msg_exported, exported.name))
                            }.onFailure {
                                showMessage(context.getString(R.string.msg_export_failed, it.message ?: context.getString(R.string.error_unknown)))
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
                                    null -> context.getString(R.string.msg_export_record_missing)
                                    true -> context.getString(R.string.msg_export_file_deleted)
                                    false -> context.getString(R.string.msg_export_record_deleted_file_kept)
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
                            showMessage(if (deleteArtifact) context.getString(R.string.msg_record_and_artifact_deleted) else context.getString(R.string.msg_record_deleted))
                        }
                    },
                    onClearMissing = {
                        scope.launch {
                            val removed = withContext(Dispatchers.IO) { historyStore.clearMissing() }
                            historyCenter.refresh()
                            showMessage(if (removed > 0) context.getString(R.string.msg_missing_records_cleared, removed) else context.getString(R.string.msg_no_missing_records))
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
                                showMessage(if (ok) context.getString(R.string.msg_deleted) else context.getString(R.string.msg_delete_failed))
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
                is Page.LogSettings -> LogSettingsScreen(
                    settings = settings,
                    onSettingsChange = settingsCenter::setLogSettings,
                )
                is Page.Users -> UsersScreen(
                    users = users,
                    installedIn = usersInstalledIn,
                    channelLabel = UserDirectory.channelLabel(context, shellState),
                    onInstallManager = { userId ->
                        scope.launch {
                            patchCenter.setBusy(context.getString(R.string.busy_installing_manager))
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
                                context.getString(R.string.msg_module_scope_updated),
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
                            context.getString(R.string.msg_module_api_changed, module.label, ModuleApiStore.label(context, api)),
                            scopeUser,
                        )
                    },
                    onLaunch = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                services.commands.launch(current.app.packageName, scopeUser)
                            }
                            DiagLog.add(if (ok) 1 else 3, 14)
                            if (!ok) showMessage(context.getString(R.string.msg_app_launch_failed))
                            token++
                        }
                    },
                    onForceStop = {
                        services.registry.ensureReady { ready ->
                            if (!ready) {
                                services.commands.openAppDetails(current.app.packageName)
                                showMessage(context.getString(R.string.msg_shizuku_unavailable))
                                return@ensureReady
                            }
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    services.commands.forceStop(current.app.packageName, scopeUser)
                                }
                                DiagLog.add(if (ok) 1 else 3, 15)
                                if (!ok) showMessage(context.getString(R.string.msg_force_stop_failed))
                                token++
                            }
                        }
                    },
                    onRestart = {
                        services.registry.ensureReady { ready ->
                            if (!ready) {
                                services.commands.openAppDetails(current.app.packageName)
                                showMessage(context.getString(R.string.msg_shizuku_unavailable))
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
                                patchCenter.setPageFailure(context.getString(R.string.failure_dexopt_needs_shizuku))
                                return@ensureReady
                            }
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    services.commands.dexopt(current.app.packageName)
                                }
                                DiagLog.add(if (ok) 1 else 3, 17)
                                showMessage(if (ok) context.getString(R.string.msg_dexopt_scheduled) else context.getString(R.string.msg_dexopt_failed))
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
                            patchCenter.setBusy(context.getString(R.string.busy_extracting_embedded))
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
                                patchCenter.setPageFailure(context.getString(R.string.failure_restore_embedded_failed, error.message ?: context.getString(R.string.error_unknown)))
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
                            context.getString(R.string.msg_module_scope_updated),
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
                            context.getString(R.string.msg_module_scope_updated),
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
    }
    GlassMenuHost(glassMenuHost, glassBackdrop, LocalXpDark.current)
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
                    onlineCenter.setProgress(OnlineProgress(saved.first, saved.second, id, progress.onlyDownload))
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
                if (version != null && !progress.onlyDownload) {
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
            title = context.getString(R.string.startup_update_title, release.version),
            actions = listOf(
                DialogAction(context.getString(R.string.action_later)) { startupUpdate = null },
                DialogAction(context.getString(R.string.action_view)) {
                    startupUpdate = null
                    nav.navigate(Page.About)
                },
            ),
        ) {
            Text(
                context.getString(R.string.about_current_to_latest, BuildConfig.VERSION_NAME, release.version),
                style = MiuixTheme.textStyles.body2,
            )
        }
    }

    busyText?.let { text ->
        XPatchDialog(
            onDismiss = { },
            title = context.getString(R.string.dialog_processing_title),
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
                title = context.getString(R.string.patch_running_title),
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
                        appendLog(context.getString(R.string.log_exported_path, exported.path))
                        showMessage(context.getString(R.string.msg_exported, exported.name))
                    }.onFailure {
                        val msg = context.getString(R.string.msg_export_failed, it.message ?: context.getString(R.string.error_unknown))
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
                    showMessage(context.getString(R.string.msg_system_share_started))
                } else {
                    showMessage(context.getString(R.string.msg_no_share_app))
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
                    showMessage(context.getString(R.string.msg_patch_log_copied))
                }
            },
        )
    }

    pendingUserInstall?.let { app ->
        val target = homeUser
        XPatchDialog(
            onDismiss = { pendingUserInstall = null },
            title = context.getString(R.string.install_to_user_title, UserDirectory.labelOf(context, target)),
            actions = listOf(
                DialogAction(context.getString(R.string.action_cancel)) { pendingUserInstall = null },
                DialogAction(context.getString(R.string.action_install)) {
                    pendingUserInstall = null
                    scope.launch {
                        patchCenter.setBusy(context.getString(R.string.busy_installing))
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
                    context.getString(R.string.install_user_silent_note),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    confirmInstall?.let { outcome ->
        XPatchDialog(
            onDismiss = { patchCenter.setConfirmInstall(null) },
            title = context.getString(R.string.action_install_to),
            actions = listOf(
                DialogAction(context.getString(R.string.action_cancel)) { patchCenter.setConfirmInstall(null) },
                DialogAction(context.getString(R.string.action_install)) {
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
            add(DialogAction(context.getString(R.string.action_back)) { patchCenter.setPendingInstall(null) })
            add(
                DialogAction(context.getString(R.string.action_uninstall_original), destructive = true) {
                    val target = pendingInstall
                    patchCenter.setPendingInstall(null)
                    patchCenter.setPendingUninstall(target)
                },
            )
            if (!outcome.restore) {
                add(
                    DialogAction(context.getString(R.string.action_continue_install)) {
                        patchCenter.setPendingInstall(null)
                        installOutcome(outcome.copy(installUsers = pendingInstallUsers))
                    },
                )
            }
        }
        XPatchDialog(
            onDismiss = { patchCenter.setPendingInstall(null) },
            title = context.getString(R.string.title_signature_mismatch),
            actions = installActions,
        ) {
            Column {
                InstallFact(label = context.getString(R.string.fact_label_data), value = if (outcome.forceOverwrite) context.getString(R.string.fact_value_keep) else context.getString(R.string.fact_value_wipe))
                InstallFact(
                    label = context.getString(R.string.fact_label_method),
                    value = when {
                        outcome.restore -> context.getString(R.string.fact_method_restore)
                        outcome.forceOverwrite -> context.getString(R.string.fact_method_force_overwrite)
                        else -> context.getString(R.string.fact_method_default)
                    },
                )
                if (outcome.forceOverwrite) {
                    InstallFact(label = context.getString(R.string.fact_label_condition), value = context.getString(R.string.fact_value_needs_shizuku))
                }
                if (users.size > 1) {
                    InstallFact(label = context.getString(R.string.action_install_to), value = userTargetText(pendingInstallUsers))
                    Spacer(Modifier.height(Space.xs))
                    MiuixTextButton(
                        text = context.getString(R.string.action_change_install_user),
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
            title = context.getString(R.string.action_uninstall_original),
            actions = listOf(
                DialogAction(context.getString(R.string.action_cancel)) { patchCenter.setPendingUninstall(null) },
                DialogAction(context.getString(R.string.action_continue_uninstall), destructive = true) {
                    patchCenter.setUninstallingTarget(outcome)
                    patchCenter.setPendingUninstall(null)
                    val launched = runCatching {
                        uninstallLauncher.launch(
                            InstallHelper.uninstallIntent(outcome.packageName),
                        )
                    }.isSuccess
                    if (!launched) {
                        patchCenter.setUninstallingTarget(null)
                        patchCenter.setPageFailure(context.getString(R.string.failure_no_uninstall_ui, outcome.packageName))
                    }
                },
            ),
        ) {
            Column {
                InstallFact(label = context.getString(R.string.fact_label_data), value = context.getString(R.string.fact_value_wipe))
                InstallFact(label = context.getString(R.string.fact_label_method), value = context.getString(R.string.fact_method_system_uninstall))
            }
        }
    }

    installBlocked?.let { pending ->
        XPatchDialog(
            onDismiss = { patchCenter.setInstallBlocked(null) },
            title = context.getString(R.string.title_need_install_permission),
            actions = listOf(
                DialogAction(context.getString(R.string.action_back)) { patchCenter.setInstallBlocked(null) },
                DialogAction(context.getString(R.string.action_go_authorize)) {
                    InstallHelper.openInstallPermission(context)
                    patchCenter.setInstallBlocked(null)
                },
            ),
        ) {
            Text(
                context.getString(R.string.need_install_permission_body) + " " +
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
            title = if (single != null) context.getString(R.string.restart_needed_single, single.label) else context.getString(R.string.restart_needed_many, restartDialog.size),
            actions = listOf(
                DialogAction(context.getString(R.string.action_later)) { RestartCenter.dismissDialog() },
                DialogAction(
                    label = if (single != null) context.getString(R.string.action_restart_now) else context.getString(R.string.action_restart_all),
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
        val failureKeywords = rememberFailureKeywords()
        XpDiagnosticDialog(
            title = failureTitleOf(message),
            summary = message.lineSequence().firstOrNull { it.isNotBlank() } ?: message,
            onDismiss = { patchCenter.setPageFailure(null) },
            code = failureCodeOf(message, failureKeywords),
            technicalDetail = message,
            onCopied = { showMessage(context.getString(R.string.msg_diag_copied)) },
        )
    }
}

@Composable
private fun InstallFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.text_label_colon, label),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(ListMetrics.labelWidth),
        )
        Text(
            value,
            style = MiuixTheme.textStyles.footnote1,
            color = if (label == stringResource(R.string.fact_label_data)) MiuixTheme.colorScheme.error
            else MiuixTheme.colorScheme.onSurface,
        )
    }
    Spacer(Modifier.height(Space.s))
}

private fun failureKind(message: String, kw: FailureKeywords): FailureKind = when {
    message.startsWith(kw.restore, ignoreCase = true) -> FailureKind.RESTORE
    message.contains(kw.sign, ignoreCase = true) &&
        (message.contains(kw.install, ignoreCase = true) || message.contains(kw.uninstall, ignoreCase = true)) -> FailureKind.SIGN
    message.contains(kw.optimize, ignoreCase = true) || "Dexopt" in message -> FailureKind.OPTIMIZE
    message.contains(kw.uninstall, ignoreCase = true) -> FailureKind.UNINSTALL
    message.contains(kw.install, ignoreCase = true) -> FailureKind.INSTALL
    message.contains(kw.logExport, ignoreCase = true) -> FailureKind.LOG_EXPORT
    message.contains(kw.log, ignoreCase = true) -> FailureKind.LOG
    message.contains(kw.backup, ignoreCase = true) || message.contains(kw.recover, ignoreCase = true) -> FailureKind.BACKUP
    message.contains(kw.import_, ignoreCase = true) || message.contains(kw.config, ignoreCase = true) -> FailureKind.IMPORT
    else -> FailureKind.GENERIC
}

private enum class FailureKind(val code: String, val titleRes: Int) {
    RESTORE("ERR-RESTORE", R.string.failure_title_restore),
    SIGN("ERR-SIGN", R.string.failure_title_install),
    OPTIMIZE("ERR-DEXOPT", R.string.failure_title_optimize),
    INSTALL("ERR-INSTALL", R.string.failure_title_install),
    UNINSTALL("ERR-UNINSTALL", R.string.failure_title_uninstall),
    LOG_EXPORT("ERR-EXPORT", R.string.failure_title_log_export),
    LOG("ERR-LOG", R.string.failure_title_log_read),
    BACKUP("ERR-BACKUP", R.string.failure_title_backup),
    IMPORT("ERR-IMPORT", R.string.failure_title_config_import),
    GENERIC("ERR-OP", R.string.failure_title_generic),
}

private class FailureKeywords(
    val restore: String,
    val sign: String,
    val install: String,
    val uninstall: String,
    val optimize: String,
    val logExport: String,
    val log: String,
    val backup: String,
    val recover: String,
    val import_: String,
    val config: String,
)

@Composable
private fun rememberFailureKeywords(): FailureKeywords = FailureKeywords(
    restore = stringResource(R.string.failure_kw_restore),
    sign = stringResource(R.string.failure_kw_sign),
    install = stringResource(R.string.failure_kw_install),
    uninstall = stringResource(R.string.failure_kw_uninstall),
    optimize = stringResource(R.string.failure_kw_optimize),
    logExport = stringResource(R.string.failure_kw_log_export),
    log = stringResource(R.string.failure_kw_log),
    backup = stringResource(R.string.failure_kw_backup),
    recover = stringResource(R.string.failure_kw_recover),
    import_ = stringResource(R.string.failure_kw_import),
    config = stringResource(R.string.failure_kw_config),
)

private fun failureCodeOf(message: String, kw: FailureKeywords): String = failureKind(message, kw).code

@Composable
private fun failureTitleOf(message: String): String = stringResource(failureKind(message, rememberFailureKeywords()).titleRes)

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
        IconButton(onClick = onClick) {
            MiuixIcon(
                imageVector = Icons.Rounded.Download,
                contentDescription = stringResource(R.string.page_downloads_title),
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

@Composable
internal fun GlassPillButton(
    onClick: () -> Unit,
    backdrop: LayerBackdrop?,
    content: @Composable RowScope.() -> Unit,
) {
    val isDark = LocalXpDark.current
    val shape = remember { GlassShape(ControlHeight.primary / 2) }
    val style = remember(isDark) { GlassDefaults.style(isDark) }
    val material = GlassFloatingActionButtonDefaults.material()
    val stroke = GlassFloatingActionButtonDefaults.stroke()
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .glassPress(interaction)
            .height(ControlHeight.primary)
            .glassShadow(shape, GlassShadows.Regular, 1f)
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(MiuixTheme.colorScheme.primary),
        )
        if (backdrop != null) {
            Box(
                Modifier
                    .matchParentSize()
                    .glass(
                        backdrop = backdrop,
                        shape = shape,
                        style = style,
                        material = material,
                        stroke = stroke,
                        shading = false,
                    ),
            )
        } else {
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithContent {
                        drawContent()
                        drawEdgeStroke(shape, stroke)
                    },
            )
        }
        Row(
            Modifier
                .fillMaxHeight()
                .padding(horizontal = PagePad.content),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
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
