package io.xpatch.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.xpatch.data.DiagLog
import io.xpatch.data.ManagerServices
import io.xpatch.data.ManagerRepository
import io.xpatch.data.UserDirectory
import io.xpatch.model.AppInfo
import io.xpatch.model.ModuleInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class CatalogState(
    val patchedApps: List<AppInfo> = emptyList(),
    val patchableApps: List<AppInfo> = emptyList(),
    val modules: List<ModuleInfo> = emptyList(),
    val catalogApps: List<AppInfo> = emptyList(),
    val catalogReady: Boolean = false,
    val catalogLoading: Boolean = true,
    val users: List<io.xpatch.data.XpUser> = UserDirectory.cached(),
    val usersInstalledIn: Set<Int> = emptySet(),
    val homeUser: Int = UserDirectory.currentUserId(),
    val moduleUser: Int = UserDirectory.currentUserId(),
    val logsUser: Int = UserDirectory.currentUserId(),
    val includeSystem: Boolean = false,
    val userRefreshTick: Int = 0,
    val catalogRevision: Long = 0L,
)

internal class CatalogCenter(
    private val services: ManagerServices,
) : ViewModel() {

    private val selection = services.selectionStore

    private val _state = MutableStateFlow(
        CatalogState(
            homeUser = selection.of(io.xpatch.data.UserSelectionStore.HOME),
            moduleUser = selection.of(io.xpatch.data.UserSelectionStore.MODULES),
            logsUser = selection.of(io.xpatch.data.UserSelectionStore.LOGS),
        )
    )
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    private var systemJob: Job? = null

    init {
        refreshUsers()
    }

    fun applyCatalog(loaded: ManagerRepository.RefreshResult) {
        systemJob?.cancel()
        _state.update { previous ->
            previous.copy(
                patchedApps = loaded.patchedApps,
                patchableApps = loaded.apps.filter { app -> previous.includeSystem || !app.isSystem },
                catalogApps = loaded.apps,
                modules = loaded.modules,
                catalogReady = loaded.packageScanComplete,
                catalogLoading = false,
                catalogRevision = previous.catalogRevision + 1,
            )
        }
    }

    fun setCatalogLoading(loading: Boolean) {
        _state.update { it.copy(catalogLoading = loading) }
    }

    fun bumpRefreshTick() {
        _state.update { it.copy(userRefreshTick = it.userRefreshTick + 1) }
    }

    fun setIncludeSystem(include: Boolean) {
        if (include == _state.value.includeSystem) return
        systemJob?.cancel()
        if (!include) {
            _state.update { previous ->
                previous.copy(
                    includeSystem = false,
                    patchableApps = previous.catalogApps.filter { app -> !app.isSystem },
                )
            }
            return
        }
        val previous = _state.value
        val nonSystem = previous.catalogApps.filter { app -> !app.isSystem }
        val system = previous.catalogApps.filter { app -> app.isSystem }
        _state.update { it.copy(includeSystem = true, patchableApps = nonSystem) }
        if (system.isEmpty()) return
        val batchSize = (system.size + 3) / 4
        systemJob = viewModelScope.launch {
            val shown = ArrayList<AppInfo>(previous.catalogApps.size)
            shown.addAll(nonSystem)
            for (chunk in system.chunked(batchSize)) {
                delay(80)
                if (!_state.value.includeSystem) break
                shown.addAll(chunk)
                _state.update { it.copy(patchableApps = shown.sortedBy { app -> app.label.lowercase() }) }
            }
        }
    }

    fun setHomeUser(userId: Int) {
        _state.update { it.copy(homeUser = userId) }
    }

    fun setModuleUser(userId: Int) {
        _state.update { it.copy(moduleUser = userId) }
    }

    fun setLogsUser(userId: Int) {
        _state.update { it.copy(logsUser = userId) }
    }

    fun refreshUsers() {
        viewModelScope.launch {
            val listed = withContext(Dispatchers.IO) {
                UserDirectory.refresh(services.context, services)
            }
            val current = UserDirectory.currentUserId()
            val installed = withContext(Dispatchers.IO) { probeManagerUsers(listed) }
            withContext(Dispatchers.IO) { provisionShizukuManager(installed) }
            _state.update { previous ->
                previous.copy(
                    users = listed,
                    usersInstalledIn = installed,
                    homeUser = listed.firstOrNull { it.id == previous.homeUser }?.id ?: current,
                    moduleUser = listed.firstOrNull { it.id == previous.moduleUser }?.id ?: current,
                    logsUser = listed.firstOrNull { it.id == previous.logsUser }?.id ?: current,
                )
            }
        }
    }

    private suspend fun probeManagerUsers(users: List<io.xpatch.data.XpUser>): Set<Int> {
        val current = UserDirectory.currentUserId()
        val result = LinkedHashSet<Int>()
        val packages = services.userPackages
        users.forEach { user ->
            if (user.id == current) {
                result.add(user.id)
                return@forEach
            }
            val listed = packages.packagesOf(user.id) ?: return@forEach
            if (ManagerPackage in listed) result.add(user.id)
        }
        return result
    }

    private suspend fun provisionShizukuManager(userIds: Set<Int>) {
        services.registry.refresh()
        if (!services.commands.canExec) return
        val managerPackage = services.registry.managerPackage ?: return
        val current = UserDirectory.currentUserId()
        userIds.filter { it != current }.forEach { userId ->
            val ok = services.commands.ensurePackageForUser(managerPackage, userId)
            if (!ok) {
                DiagLog.add(3, 25)
            }
        }
    }
}
