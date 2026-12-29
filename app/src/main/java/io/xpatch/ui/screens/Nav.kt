package io.xpatch.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import io.xpatch.R
import io.xpatch.data.RepoStore
import io.xpatch.model.AppInfo
import io.xpatch.model.ModuleInfo
import java.io.File

internal sealed interface PatchTarget {
    data class Installed(val app: AppInfo) : PatchTarget

    data class FromFile(
        val file: File,
        val label: String,
        val packageName: String? = null,
        val versionName: String? = null,
        val versionCode: Long? = null,
        val icon: android.graphics.drawable.Drawable? = null,
    ) : PatchTarget
}

internal data class InstallBlock(val packageName: String)


internal sealed interface Page {
    data object Home : Page
    data object Picker : Page
    data object FileBrowser : Page
    data object Signatures : Page
    data object AppearanceSettings : Page
    data object LogSettings : Page
    data object Users : Page
    data object Releases : Page
    data class Config(val target: PatchTarget) : Page
    data class ModuleScope(val module: ModuleInfo) : Page
    data class AppScope(val app: AppInfo) : Page
    data class ModuleDetail(
        val module: ModuleInfo,
        val app: AppInfo,
    ) : Page
    data object Repo : Page
    data object RepoLibrary : Page
    data object ModuleUpdates : Page
    data object RepoDownloads : Page
    data object OnlineDownloads : Page
    data class RepoDetail(val module: RepoStore.RepoModule) : Page
    data object PatchHistory : Page
    data object About : Page
    data object Disclaimer : Page
    data object Acknowledgements : Page
    data class LogModule(
        val groupKey: String,
        val module: String,
        val framework: Boolean,
        val targets: List<String>,
    ) : Page
}

internal enum class Tab(val labelRes: Int, val icon: ImageVector) {
    Home(R.string.tab_home, Icons.Rounded.Apps),
    Modules(R.string.tab_modules, Icons.Rounded.Extension),
    Logs(R.string.tab_logs, Icons.Rounded.BugReport),
    Settings(R.string.tab_settings, Icons.Rounded.Settings),
}

internal class Navigator {
    var page by mutableStateOf<Page>(Page.Home)
        private set

    var tab by mutableStateOf(Tab.Home)
        private set

    private val stack = mutableStateListOf<Page>()

    val stackPages: List<Page> get() = stack.toList()

    val stackSize: Int get() = stack.size

    val canBack: Boolean
        get() = stack.isNotEmpty() || page !is Page.Home || tab != Tab.Home

    fun navigate(target: Page) {
        if (target == page) return
        val existing = stack.indexOf(target)
        if (existing >= 0) {
            while (stack.size > existing + 1) stack.removeAt(stack.lastIndex)
            page = stack.removeAt(stack.lastIndex)
            return
        }
        if (target is Page.Home) stack.clear() else stack.add(page)
        page = target
    }

    fun replace(target: Page) {
        if (target == page) return
        if (target is Page.Home) {
            stack.clear()
            page = target
            return
        }
        if (stack.isEmpty()) {
            stack.add(page)
            page = target
            return
        }
        page = target
    }

    fun select(target: Tab) {
        if (page !is Page.Home) {
            stack.clear()
            page = Page.Home
        }
        tab = target
    }

    fun openLogs() {
        stack.clear()
        page = Page.Home
        tab = Tab.Logs
    }

    fun back(): Boolean {
        if (stack.isNotEmpty()) {
            page = stack.removeAt(stack.lastIndex)
            return true
        }
        if (page !is Page.Home) {
            page = Page.Home
            return true
        }
        if (tab != Tab.Home) {
            tab = Tab.Home
            return true
        }
        return false
    }
}

@Composable
internal fun rememberNavigator(): Navigator = remember { Navigator() }

internal fun navKeyOf(page: Page, tab: Tab): String = when (page) {
    is Page.Home -> "home:" + tab.name
    is Page.Picker -> "picker"
    is Page.FileBrowser -> "fileBrowser"
    is Page.Signatures -> "signatures"
    is Page.AppearanceSettings -> "appearanceSettings"
    is Page.LogSettings -> "logSettings"
    is Page.Users -> "users"
    is Page.Releases -> "releases"
    is Page.PatchHistory -> "history"
    is Page.Repo -> "repo"
    is Page.RepoLibrary -> "repoLibrary"
    is Page.ModuleUpdates -> "moduleUpdates"
    is Page.RepoDownloads -> "repoDownloads"
    is Page.OnlineDownloads -> "onlineDownloads"
    is Page.RepoDetail -> "repoDetail:" + page.module.packageName
    is Page.About -> "about"
    is Page.Disclaimer -> "disclaimer"
    is Page.Acknowledgements -> "acknowledgements"
    is Page.Config -> "config:" + page.target.stableKey()
    is Page.ModuleScope -> "moduleScope:" + page.module.packageName
    is Page.AppScope -> "appScope:" + page.app.packageName
    is Page.ModuleDetail -> "moduleDetail:" + page.module.packageName + ":" + page.app.packageName
    is Page.LogModule -> "logModule:" + page.groupKey
}

private fun PatchTarget.stableKey(): String = when (this) {
    is PatchTarget.Installed -> "installed:" + app.packageName
    is PatchTarget.FromFile -> "file:" + file.absolutePath
}

internal fun navFlowKeyOf(page: Page, tab: Tab): String = when (page) {
    is Page.AppScope -> "app:" + page.app.packageName
    is Page.ModuleDetail -> "app:" + page.app.packageName
    is Page.Config -> when (val target = page.target) {
        is PatchTarget.Installed -> "app:" + target.app.packageName
        is PatchTarget.FromFile -> {
            val packageName = target.packageName.orEmpty()
            if (packageName.isNotBlank()) "app:" + packageName else navKeyOf(page, tab)
        }
    }
    else -> navKeyOf(page, tab)
}
