package io.xpatch
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.xpatch.data.CrashStore
import io.xpatch.data.DiagLog
import io.xpatch.data.ExitInfoCollector
import io.xpatch.data.PermissionCenter
import io.xpatch.data.ScopeFileWriter
import io.xpatch.data.SettingsStore
import io.xpatch.ui.components.DialogAction
import io.xpatch.ui.components.XPatchDialog
import io.xpatch.ui.screens.MainScaffold
import io.xpatch.ui.theme.XPatchTheme
import io.xpatch.ui.util.LocaleContextWrapper
import io.xpatch.ui.util.showMessage
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme
class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val language = newBase.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getString(SettingsStore.KEY_LANGUAGE, SettingsStore.DEFAULT_LANGUAGE)
            ?: SettingsStore.DEFAULT_LANGUAGE
        super.attachBaseContext(LocaleContextWrapper.wrap(newBase, language))
    }

    private var storageGranted by mutableStateOf(true)
    private var onboardingDone by mutableStateOf(false)
    private var onlineTaskRequest by mutableIntStateOf(-1)

    private var scopeSyncThread: Thread? = null

    private fun handleIntent(intent: Intent?) {
        val taskId = intent?.getLongExtra(
            io.xpatch.notify.AppNotifications.EXTRA_ONLINE_TASK,
            -1L,
        ) ?: -1L
        if (taskId > 0L) {
            onlineTaskRequest = taskId.toInt()
            intent?.removeExtra(io.xpatch.notify.AppNotifications.EXTRA_ONLINE_TASK)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashStore.migrateLegacy(this)
        CrashStore.install(this)
        ExitInfoCollector.collect(this)
        DiagLog.install(this)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        io.xpatch.notify.AppNotifications.ensureChannels(this)
        io.xpatch.data.RestartCenter.init(this)
        requestNotificationPermissionIfNeeded()
        val settingsStore = SettingsStore(this)
        val initialSettings = settingsStore.load()
        onboardingDone = initialSettings.onboardingDone
        setContent {
            var themeMode by remember { mutableIntStateOf(initialSettings.themeMode) }
            var themeColor by remember { mutableStateOf(initialSettings.themeColor) }
            var customSeed by remember { mutableLongStateOf(initialSettings.customSeed) }
            var monet by remember { mutableStateOf(initialSettings.monet) }
            var paletteStyle by remember { mutableIntStateOf(initialSettings.paletteStyle) }
            var oledDark by remember { mutableStateOf(initialSettings.oledDark) }
            XPatchTheme(
                themeMode = themeMode,
                themeColor = themeColor,
                customSeed = customSeed,
                monet = monet,
                paletteStyle = paletteStyle,
                oledDark = oledDark,
            ) {
                MainScaffold(
                    onlineTaskRequest = onlineTaskRequest,
                    onOnlineTaskHandled = { onlineTaskRequest = -1 },
                    onThemeModeChange = { mode ->
                        settingsStore.setThemeMode(mode)
                        themeMode = mode
                    },
                    onThemeColorChange = { color ->
                        themeColor = color
                    },
                    onCustomSeedChange = { seed ->
                        customSeed = seed
                    },
                    onMonetChange = { enabled ->
                        monet = enabled
                    },
                    onPaletteStyleChange = { style ->
                        paletteStyle = style
                    },
                    onOledDarkChange = { enabled ->
                        oledDark = enabled
                    },
                    onOnboardingDone = { onboardingDone = true },
                )
                if (onboardingDone) {
                    StorageAccessGate(
                        granted = { storageGranted },
                        onOpenSettings = { openAllFilesSettings() },
                        onDismiss = { storageGranted = true },
                    )
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        storageGranted = granted
        if (granted) {
            val running = scopeSyncThread
            if (running == null || !running.isAlive) {
                scopeSyncThread = Thread {
                    runCatching {
                        Thread.sleep(3000)
                        ScopeFileWriter(applicationContext).syncAll { message ->
                            DiagLog.add(1, 27)
                        }
                    }
                }.also { it.start() }
            }
        }
    }

    private fun openAllFilesSettings() {
        PermissionCenter.openSettingsPage(this, PermissionCenter.Id.ALL_FILES) { message ->
            if (message != null) showMessage(message)
        }
    }
}

@Composable
private fun StorageAccessGate(
    granted: () -> Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!granted()) {
        AllFilesAccessDialog(onOpenSettings = onOpenSettings, onDismiss = onDismiss)
    }
}

@Composable
private fun AllFilesAccessDialog(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    XPatchDialog(
        onDismiss = onDismiss,
        title = "需要所有文件访问权限",
        actions = listOf(
            DialogAction("稍后", onClick = onDismiss),
            DialogAction("前往授权", onClick = onOpenSettings),
        ),
    ) {
        MiuixText(
            "XPatch 需要该权限把模块作用域写入目标应用的 Android/media 目录，否则注入后的应用读不到作用域。请先在系统设置里授权。",
            style = MiuixTheme.textStyles.body2,
        )
    }
}
