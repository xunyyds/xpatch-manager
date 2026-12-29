package io.xpatch.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

class ModuleWatchStore(private val context: Context) {

    private val file: File
        get() = File(context.filesDir, FILE_NAME)

    fun favorites(): List<RepoStore.RepoModule> = read { state -> ModuleWatchEngine.favorites(state) }

    fun isFavorite(packageName: String): Boolean = read { state ->
        state.favorites.any { it.packageName == packageName }
    }

    fun addFavorite(module: RepoStore.RepoModule): Boolean = mutate { state ->
        ModuleWatchEngine.addFavorite(state, module)
    }

    fun removeFavorite(packageName: String): Boolean = mutate { state ->
        ModuleWatchEngine.removeFavorite(state, packageName)
    }

    fun subscriptions(): List<WatchSubscription> = read { state -> ModuleWatchEngine.subscriptions(state) }

    fun isModuleSubscribed(packageName: String): Boolean = read { state ->
        state.moduleSubs.any { it.packageName == packageName }
    }

    fun isScopeSubscribed(target: String): Boolean = read { state ->
        state.scopeSubs.any { it.target == target.trim() }
    }

    fun subscribeModule(module: RepoStore.RepoModule, now: Long = System.currentTimeMillis()): Boolean = mutate { state ->
        ModuleWatchEngine.subscribeModule(state, module, now)
    }

    fun subscribeScope(
        target: String,
        catalog: List<RepoStore.RepoModule> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): Boolean = mutate { state ->
        ModuleWatchEngine.subscribeScope(state, target, catalog, now)
    }

    fun unsubscribeModule(packageName: String): Boolean = mutate { state ->
        ModuleWatchEngine.unsubscribeModule(state, packageName)
    }

    fun unsubscribeScope(target: String): Boolean = mutate { state ->
        ModuleWatchEngine.unsubscribeScope(state, target)
    }

    fun changes(unreadOnly: Boolean = false): List<WatchChange> = read { state ->
        ModuleWatchEngine.changes(state, unreadOnly)
    }

    fun unreadCount(target: String? = null): Int = read { state ->
        ModuleWatchEngine.unreadCount(state, target)
    }

    fun markRead(id: Long): Boolean = mutate { state ->
        ModuleWatchEngine.markRead(state, id)
    }

    fun markAllRead(target: String? = null, unreadIds: Set<Long>? = null): Int = synchronized(LOCK) {
        val current = loadLocked()
        val before = ModuleWatchEngine.unreadCount(current, target)
        val next = ModuleWatchEngine.markAllRead(current, target, unreadIds)
        if (next !== current) saveLocked(next)
        before - ModuleWatchEngine.unreadCount(next, target)
    }

    fun recordRefresh(
        modules: List<RepoStore.RepoModule>,
        now: Long = System.currentTimeMillis(),
    ): WatchRefreshResult = synchronized(LOCK) {
        val current = pendingState ?: loadLocked()
        val (next, result) = ModuleWatchEngine.recordRefresh(current, modules, now)
        if (next !== current) pendingState = next
        flushPendingLocked()
        result
    }

    private fun flushPendingLocked() {
        val pending = pendingState ?: return
        saveLocked(pending)
        pendingState = null
    }

    fun invalidate() {
        synchronized(LOCK) { cache = null }
    }

    private fun <T> read(block: (ModuleWatchState) -> T): T = synchronized(LOCK) {
        block(loadLocked())
    }

    private fun mutate(block: (ModuleWatchState) -> ModuleWatchState): Boolean = synchronized(LOCK) {
        val current = loadLocked()
        val next = block(current)
        if (next === current) return@synchronized false
        saveLocked(next)
        true
    }

    private fun loadLocked(): ModuleWatchState {
        flushPendingLocked()
        cache?.let { return it }
        val target = file
        if (!target.isFile) {
            val fresh = ModuleWatchState()
            cache = fresh
            return fresh
        }
        val parsed = try {
            parse(target.readText())
        } catch (error: Exception) {
            throw IllegalStateException("module-watch.json is unreadable", error)
        }
        cache = parsed
        return parsed
    }

    private fun saveLocked(state: ModuleWatchState) {
        val target = file
        val tmp = File(target.parentFile, target.name + ".tmp")
        val renamed = try {
            target.parentFile?.mkdirs()
            tmp.writeText(encode(state).toString())
            tmp.renameTo(target)
        } catch (error: Exception) {
            tmp.delete()
            throw IllegalStateException("module-watch.json write failed", error)
        }
        if (!renamed) {
            tmp.delete()
            throw IllegalStateException("module-watch.json write failed")
        }
        cache = state
    }

    private fun encode(state: ModuleWatchState): JSONObject = JSONObject().apply {
        put("nextChangeId", state.nextChangeId)
        put("favorites", JSONArray().apply { state.favorites.forEach { put(moduleJson(it)) } })
        put("moduleSubs", JSONArray().apply {
            state.moduleSubs.forEach { sub ->
                put(JSONObject().apply {
                    put("pkg", sub.packageName)
                    put("subscribedAt", sub.subscribedAt)
                    put("baselined", sub.baselined)
                    put("knownVersion", sub.knownVersion)
                    put("knownCode", sub.knownVersionCode)
                    put("module", sub.module?.let { moduleJson(it) } ?: JSONObject.NULL)
                })
            }
        })
        put("scopeSubs", JSONArray().apply {
            state.scopeSubs.forEach { sub ->
                put(JSONObject().apply {
                    put("target", sub.target)
                    put("subscribedAt", sub.subscribedAt)
                    put("baselined", sub.baselined)
                    put("modules", JSONArray().apply { sub.modules.values.forEach { put(moduleJson(it)) } })
                })
            }
        })
        put("changes", JSONArray().apply {
            state.changes.forEach { change ->
                put(JSONObject().apply {
                    put("id", change.id)
                    put("kind", change.kind.name)
                    put("target", change.target)
                    put("previousVersion", change.previousVersion)
                    put("time", change.time)
                    put("read", change.read)
                    put("module", moduleJson(change.module))
                })
            }
        })
    }

    private fun parse(text: String): ModuleWatchState {
        val root = JSONObject(text)
        val favorites = ModuleWatchEngine.dedupe(modulesOf(root.getJSONArray("favorites"))).values.toList()
        val moduleSubs = objectsOf(root.getJSONArray("moduleSubs")).map { item ->
            val pkg = item.getString("pkg")
            if (pkg.isBlank()) throw JSONException("blank module package")
            ModuleSubState(
                packageName = pkg,
                subscribedAt = item.getLong("subscribedAt"),
                baselined = item.getBoolean("baselined"),
                knownVersion = item.getString("knownVersion"),
                knownVersionCode = item.getLong("knownCode"),
                module = if (item.isNull("module")) null else moduleOf(item.getJSONObject("module")),
            )
        }
        val scopeSubs = objectsOf(root.getJSONArray("scopeSubs")).map { item ->
            val target = item.getString("target")
            if (target.isBlank()) throw JSONException("blank scope target")
            ScopeSubState(
                target = target,
                subscribedAt = item.getLong("subscribedAt"),
                baselined = item.getBoolean("baselined"),
                modules = ModuleWatchEngine.dedupe(modulesOf(item.getJSONArray("modules"))),
            )
        }
        val changes = objectsOf(root.getJSONArray("changes")).map { item ->
            WatchChange(
                id = item.getLong("id"),
                kind = WatchChangeKind.valueOf(item.getString("kind")),
                target = item.getString("target"),
                module = moduleOf(item.getJSONObject("module")),
                previousVersion = item.getString("previousVersion"),
                time = item.getLong("time"),
                read = item.getBoolean("read"),
            )
        }
        val nextChangeId = root.getLong("nextChangeId")
        val lastId = changes.maxOfOrNull { it.id } ?: 0L
        if (nextChangeId <= lastId) throw JSONException("nextChangeId behind stored changes")
        return ModuleWatchState(
            favorites = favorites,
            moduleSubs = moduleSubs,
            scopeSubs = scopeSubs,
            changes = changes,
            nextChangeId = nextChangeId,
        )
    }

    private fun moduleJson(module: RepoStore.RepoModule): JSONObject = JSONObject().apply {
        put("pkg", module.packageName)
        put("name", module.name)
        put("version", module.version)
        put("code", module.versionCode)
        put("summary", module.summary)
        put("author", module.author)
        put("updateTime", module.updateTime)
        put("createTime", module.createTime)
        put("supports89", module.supports89)
        put("supports100", module.supports100)
        put("legacyMax", module.legacyMax)
        put("lspMax", module.lspMax)
        put("scope89", JSONArray().apply { module.scope89.forEach { put(it) } })
        put("scope100", JSONArray().apply { module.scope100.forEach { put(it) } })
    }

    private fun moduleOf(json: JSONObject): RepoStore.RepoModule {
        val pkg = json.getString("pkg")
        if (pkg.isBlank()) throw JSONException("blank module package")
        return RepoStore.RepoModule(
            packageName = pkg,
            name = json.getString("name"),
            version = json.getString("version"),
            versionCode = json.getLong("code"),
            summary = json.getString("summary"),
            author = json.getString("author"),
            updateTime = json.getLong("updateTime"),
            createTime = json.getLong("createTime"),
            supports89 = json.getBoolean("supports89"),
            supports100 = json.getBoolean("supports100"),
            legacyMax = json.getInt("legacyMax"),
            lspMax = json.getInt("lspMax"),
            scope89 = stringsOf(json.getJSONArray("scope89")),
            scope100 = stringsOf(json.getJSONArray("scope100")),
        )
    }

    private fun modulesOf(array: JSONArray): List<RepoStore.RepoModule> = objectsOf(array).map { moduleOf(it) }

    private fun objectsOf(array: JSONArray): List<JSONObject> = buildList {
        for (index in 0 until array.length()) {
            add(array.getJSONObject(index))
        }
    }

    private fun stringsOf(array: JSONArray): List<String> = buildList {
        for (index in 0 until array.length()) {
            add(array.getString(index))
        }
    }

    companion object {
        private const val FILE_NAME = "module-watch.json"

        private val LOCK = Any()
        private var pendingState: ModuleWatchState? = null

        @Volatile
        private var cache: ModuleWatchState? = null
    }
}
