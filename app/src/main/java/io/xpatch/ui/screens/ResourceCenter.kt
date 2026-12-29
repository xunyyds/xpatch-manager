package io.xpatch.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.xpatch.R
import io.xpatch.data.BackupArchive
import io.xpatch.data.DiagLog
import io.xpatch.data.DownloadCenter
import io.xpatch.data.ExportStore
import io.xpatch.data.ManagerServices
import io.xpatch.data.ModuleWatchEngine
import io.xpatch.data.ModuleWatchStore
import io.xpatch.data.OnlinePackageStore
import io.xpatch.data.PatchRecord
import io.xpatch.data.RepoStore
import io.xpatch.ui.util.showMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal typealias RepoCatalog = Map<String, RepoStore.RepoModule>
internal typealias LibraryEdit = ModuleWatchStore.(RepoCatalog) -> Unit

internal data class RepoState(
    val library: RepoLibraryUi? = null,
    val libraryFailed: Boolean = false,
    val catalog: RepoCatalog = emptyMap(),
    val busy: Boolean = false,
    val checking: Boolean = false,
    val checkFailed: Boolean = false,
    val lastCheckedAt: Long = 0L,
    val downloadTaskIds: Map<String, Long> = emptyMap(),
    val error: String? = null,
)

internal class RepoCenter(
    private val services: ManagerServices,
) : ViewModel() {

    private val _state = MutableStateFlow(RepoState(lastCheckedAt = services.repoStore.lastCheckedAt()))
    val state: StateFlow<RepoState> = _state.asStateFlow()

    private val watch = ModuleWatchStore(services.context.applicationContext)
    private val libraryLock = Mutex()

    init {
        loadLibrary()
    }

    fun loadLibrary() {
        viewModelScope.launch { updateLibrary() }
    }

    private fun editLibrary(edit: LibraryEdit) {
        viewModelScope.launch { updateLibrary(edit = edit) }
    }

    private suspend fun updateLibrary(
        refreshed: RepoCatalog? = null,
        edit: LibraryEdit? = null,
    ) = libraryLock.withLock {
        if (refreshed != null) {
            val checkedAt = services.repoStore.lastCheckedAt()
            _state.update { it.copy(catalog = refreshed, lastCheckedAt = checkedAt, checkFailed = false) }
        }
        val state = _state.value
        val catalog = state.catalog
        try {
            val library = withContext(Dispatchers.IO) {
                if (refreshed != null) {
                    watch.recordRefresh(refreshed.values.toList(), state.lastCheckedAt)
                }
                edit?.invoke(watch, catalog)
                buildRepoLibrary(watch, catalog, ::editLibrary)
            }
            _state.update { it.copy(library = library, libraryFailed = false) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: IllegalStateException) {
            _state.update { it.copy(libraryFailed = true) }
            services.context.showMessage(services.context.getString(R.string.repo_library_storage_failed))
        }
    }

    private fun setBusy(busy: Boolean) {
        _state.update {
            it.copy(
                busy = busy,
                checking = busy,
                checkFailed = if (busy) false else it.checkFailed,
            )
        }
    }

    fun setError(error: String?) {
        _state.update {
            it.copy(
                error = error,
                checkFailed = when {
                    error == null -> false
                    it.checking -> true
                    else -> it.checkFailed
                },
            )
        }
    }

    fun isCheckDue(now: Long = System.currentTimeMillis()): Boolean {
        val last = _state.value.lastCheckedAt
        return last <= 0L || now - last >= CHECK_INTERVAL_MS
    }

    suspend fun checkForUpdates(): Boolean {
        if (_state.value.busy) return false
        setBusy(true)
        setError(null)
        return try {
            val catalog = withContext(Dispatchers.IO) { ModuleWatchEngine.dedupe(services.repoStore.fetch()) }
            if (catalog.isEmpty()) {
                setError(services.context.getString(R.string.msg_repo_fetch_failed))
                return false
            }
            updateLibrary(refreshed = catalog)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            setError(error.message ?: services.context.getString(R.string.msg_repo_fetch_failed))
            false
        } finally {
            setBusy(false)
        }
    }

    fun startDownload(module: RepoStore.RepoModule, version: RepoStore.RemoteVersion?): Boolean {
        val key = RepoStore.DownloadEntry.keyOf(module.packageName, version?.version ?: module.version)
        if (key in state.value.downloadTaskIds) return false
        val id = DownloadCenter.startModule(services.context, services.repoStore, module, version)
        _state.update { it.copy(downloadTaskIds = it.downloadTaskIds + (key to id), error = null) }
        viewModelScope.launch {
            DownloadCenter.tasks.first { tasks ->
                val task = tasks[id]
                task == null || task.done || task.failed != null
            }
            _state.update { current ->
                if (current.downloadTaskIds[key] != id) {
                    current
                } else {
                    current.copy(downloadTaskIds = current.downloadTaskIds - key)
                }
            }
        }
        return true
    }

    companion object {
        const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
    }
}

internal data class OnlineState(
    val app: OnlinePackageStore.OnlineApp? = null,
    val versions: List<OnlinePackageStore.OnlineVersion> = emptyList(),
    val prompt: OnlinePrompt? = null,
    val progress: OnlineProgress? = null,
    val capsule: OnlineCapsuleState = OnlineCapsuleState.HIDDEN,
    val onlyDownload: Boolean = false,
    val failedUrl: String? = null,
    val failedDetailUrl: String = "",
    val notice: Triple<String, String, String>? = null,
    val targetPending: PatchTarget? = null,
    val useOnlyDownload: Boolean = false,
    val downloadTick: Int = 0,
    val promptToken: Int = 0,
    val entries: List<OnlinePackageStore.OnlineEntry> = emptyList(),
    val entriesError: String? = null,
)

internal class OnlineCenter(
    private val services: ManagerServices,
) : ViewModel() {

    private val _state = MutableStateFlow(OnlineState())
    val state: StateFlow<OnlineState> = _state.asStateFlow()

    val onlineStore: OnlinePackageStore get() = OnlinePackageStore(services.context)

    val versionsById = java.util.concurrent.ConcurrentHashMap<Long, Pair<OnlinePackageStore.OnlineApp, OnlinePackageStore.OnlineVersion>>()

    init {
        refreshEntries()
    }

    fun bumpPromptToken() {
        _state.update { it.copy(promptToken = it.promptToken + 1) }
    }

    fun bumpDownloadTick() {
        _state.update { it.copy(downloadTick = it.downloadTick + 1) }
    }

    fun refreshEntries() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { onlineStore.downloads() }
            }
            _state.update {
                it.copy(
                    entries = result.getOrDefault(it.entries),
                    entriesError = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun setApp(app: OnlinePackageStore.OnlineApp?) {
        _state.update { it.copy(app = app) }
    }

    fun setVersions(versions: List<OnlinePackageStore.OnlineVersion>) {
        _state.update { it.copy(versions = versions) }
    }

    fun setPrompt(prompt: OnlinePrompt?) {
        _state.update { it.copy(prompt = prompt, promptToken = it.promptToken + 1) }
    }

    fun setProgress(progress: OnlineProgress?) {
        _state.update { it.copy(progress = progress) }
    }

    fun setCapsule(capsule: OnlineCapsuleState) {
        _state.update { it.copy(capsule = capsule) }
    }

    fun setFailedUrl(url: String?) {
        _state.update { it.copy(failedUrl = url) }
    }

    fun setFailedDetailUrl(url: String) {
        _state.update { it.copy(failedDetailUrl = url) }
    }

    fun setNotice(notice: Triple<String, String, String>?) {
        _state.update { it.copy(notice = notice) }
    }

    fun setTargetPending(target: PatchTarget?) {
        _state.update { it.copy(targetPending = target) }
    }

    fun setUseOnlyDownload(use: Boolean) {
        _state.update { it.copy(useOnlyDownload = use) }
    }

    fun bumpDownloadDone() {
        refreshEntries()
    }
}

internal data class HistorySnapshot(
    val records: List<PatchRecord> = emptyList(),
    val totalSize: Long = 0L,
    val error: String? = null,
)

internal class HistoryCenter(
    private val services: ManagerServices,
) : ViewModel() {

    private val _snapshot = MutableStateFlow(HistorySnapshot())
    val snapshot: StateFlow<HistorySnapshot> = _snapshot.asStateFlow()

    private val _currentRecordId = MutableStateFlow<String?>(null)
    val currentRecordId: StateFlow<String?> = _currentRecordId.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    HistorySnapshot(
                        records = services.historyStore.list(),
                        totalSize = services.historyStore.totalSize(),
                    )
                }
            }
            _snapshot.value = result.getOrDefault(HistorySnapshot())
            result.exceptionOrNull()?.let { DiagLog.add(3, 26) }
        }
    }

    fun setCurrentRecordId(id: String?) {
        _currentRecordId.value = id
    }

    fun clearCurrentRecordIfMatches(id: String) {
        _currentRecordId.update { if (it == id) null else it }
    }
}

internal class ExportCenter(
    private val services: ManagerServices,
) : ViewModel() {

    private val _target = MutableStateFlow<ExportStore.Target?>(null)
    val target: StateFlow<ExportStore.Target?> = _target.asStateFlow()

    private val _checked = MutableStateFlow(false)
    val checked: StateFlow<Boolean> = _checked.asStateFlow()

    private val _pendingBackupScopeKeys = MutableStateFlow(emptyList<String>())
    val pendingBackupScopeKeys: StateFlow<List<String>> = _pendingBackupScopeKeys.asStateFlow()

    private val _pendingRestorePath = MutableStateFlow<String?>(null)
    val pendingRestorePath: StateFlow<String?> = _pendingRestorePath.asStateFlow()

    private val _pendingRestorePreview = MutableStateFlow<BackupArchive.Preview?>(null)
    val pendingRestorePreview: StateFlow<BackupArchive.Preview?> = _pendingRestorePreview.asStateFlow()

    fun refreshTarget(exportTreeUri: String) {
        viewModelScope.launch {
            val resolved = withContext(Dispatchers.IO) {
                if (exportTreeUri.isBlank()) null else services.exportStore.savedTarget()
            }
            _target.value = resolved
            _checked.value = true
        }
    }

    fun setPendingBackupScopeKeys(keys: List<String>) {
        _pendingBackupScopeKeys.value = keys
    }

    fun clearPendingBackupScopeKeys() {
        _pendingBackupScopeKeys.value = emptyList()
    }

    fun setPendingRestorePath(path: String?) {
        _pendingRestorePath.value = path
    }

    fun setPendingRestorePreview(preview: BackupArchive.Preview?) {
        _pendingRestorePreview.value = preview
    }
}

internal class CenterFactory(
    private val services: ManagerServices,
) : ViewModelProvider.Factory {

    val settings: SettingsCenter by lazy { SettingsCenter(services) }

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(CatalogCenter::class.java) ->
            CatalogCenter(services) as T

        modelClass.isAssignableFrom(PatchCenter::class.java) ->
            PatchCenter(services, settings) as T

        modelClass.isAssignableFrom(ScopeCenter::class.java) ->
            ScopeCenter(services) as T

        modelClass.isAssignableFrom(LogsCenter::class.java) ->
            LogsCenter(services) as T

        modelClass.isAssignableFrom(RepoCenter::class.java) ->
            RepoCenter(services) as T

        modelClass.isAssignableFrom(OnlineCenter::class.java) ->
            OnlineCenter(services) as T

        modelClass.isAssignableFrom(SettingsCenter::class.java) ->
            settings as T

        modelClass.isAssignableFrom(HistoryCenter::class.java) ->
            HistoryCenter(services) as T

        modelClass.isAssignableFrom(ExportCenter::class.java) ->
            ExportCenter(services) as T

        else -> error("Unknown Center: ${modelClass.name}")
    }
}

internal const val ManagerPackage = "io.xpatch"
