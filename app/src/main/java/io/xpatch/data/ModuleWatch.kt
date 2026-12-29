package io.xpatch.data

enum class WatchKind {
    MODULE,
    SCOPE,
}

enum class WatchChangeKind {
    NEW_VERSION,
    NEW_MODULE,
}

data class WatchChange(
    val id: Long,
    val kind: WatchChangeKind,
    val target: String,
    val module: RepoStore.RepoModule,
    val previousVersion: String,
    val time: Long,
    val read: Boolean,
)

data class WatchSubscription(
    val kind: WatchKind,
    val target: String,
    val modules: List<RepoStore.RepoModule>,
    val subscribedAt: Long,
    val baselined: Boolean,
    val unread: Int,
)

data class WatchRefreshResult(
    val accepted: Boolean,
    val changes: List<WatchChange>,
)

internal data class ModuleSubState(
    val packageName: String,
    val subscribedAt: Long,
    val baselined: Boolean,
    val knownVersion: String,
    val knownVersionCode: Long,
    val module: RepoStore.RepoModule?,
)

internal data class ScopeSubState(
    val target: String,
    val subscribedAt: Long,
    val baselined: Boolean,
    val modules: Map<String, RepoStore.RepoModule>,
)

internal data class ModuleWatchState(
    val favorites: List<RepoStore.RepoModule> = emptyList(),
    val moduleSubs: List<ModuleSubState> = emptyList(),
    val scopeSubs: List<ScopeSubState> = emptyList(),
    val changes: List<WatchChange> = emptyList(),
    val nextChangeId: Long = 1L,
)

internal object ModuleWatchEngine {

    fun dedupe(modules: List<RepoStore.RepoModule>): Map<String, RepoStore.RepoModule> {
        val out = LinkedHashMap<String, RepoStore.RepoModule>()
        for (module in modules) {
            if (module.packageName.isBlank()) continue
            val existing = out[module.packageName]
            if (existing == null) {
                out[module.packageName] = module
                continue
            }
            val order = ModuleUpdate.compare(module.version, module.versionCode, existing.version, existing.versionCode)
            if (order > 0) {
                out[module.packageName] = module
            } else if (order == 0 && module != existing) {
                val preferred = maxOf(
                    existing,
                    module,
                    compareBy<RepoStore.RepoModule>({ it.versionCode }, { it.updateTime }, { it.version }, { it.name }),
                )
                out[module.packageName] = preferred.copy(
                    supports89 = existing.supports89 || module.supports89,
                    supports100 = existing.supports100 || module.supports100,
                    scope89 = (existing.scope89 + module.scope89).distinct().sorted(),
                    scope100 = (existing.scope100 + module.scope100).distinct().sorted(),
                )
            }
        }
        return out
    }

    fun matchesScope(module: RepoStore.RepoModule, target: String): Boolean =
        module.scope89.contains(target) || module.scope100.contains(target)

    fun favorites(state: ModuleWatchState): List<RepoStore.RepoModule> = state.favorites

    fun addFavorite(state: ModuleWatchState, module: RepoStore.RepoModule): ModuleWatchState {
        if (module.packageName.isBlank()) return state
        val index = state.favorites.indexOfFirst { it.packageName == module.packageName }
        if (index < 0) return state.copy(favorites = listOf(module) + state.favorites)
        if (state.favorites[index] == module) return state
        val next = state.favorites.toMutableList()
        next[index] = module
        return state.copy(favorites = next)
    }

    fun removeFavorite(state: ModuleWatchState, packageName: String): ModuleWatchState {
        if (state.favorites.none { it.packageName == packageName }) return state
        return state.copy(favorites = state.favorites.filterNot { it.packageName == packageName })
    }

    fun subscribeModule(state: ModuleWatchState, module: RepoStore.RepoModule, now: Long): ModuleWatchState {
        if (module.packageName.isBlank()) return state
        val index = state.moduleSubs.indexOfFirst { it.packageName == module.packageName }
        if (index < 0) {
            val sub = ModuleSubState(
                packageName = module.packageName,
                subscribedAt = now,
                baselined = true,
                knownVersion = module.version,
                knownVersionCode = module.versionCode,
                module = module,
            )
            return state.copy(moduleSubs = state.moduleSubs + sub)
        }
        val existing = state.moduleSubs[index]
        if (existing.baselined) return state
        val next = state.moduleSubs.toMutableList()
        next[index] = existing.copy(
            baselined = true,
            knownVersion = module.version,
            knownVersionCode = module.versionCode,
            module = module,
        )
        return state.copy(moduleSubs = next)
    }

    fun subscribeScope(
        state: ModuleWatchState,
        target: String,
        catalog: List<RepoStore.RepoModule>,
        now: Long,
    ): ModuleWatchState {
        val key = target.trim()
        if (key.isEmpty()) return state
        if (state.scopeSubs.any { it.target == key }) return state
        val sub = if (catalog.isEmpty()) {
            ScopeSubState(target = key, subscribedAt = now, baselined = false, modules = emptyMap())
        } else {
            val matched = dedupe(catalog).values.filter { matchesScope(it, key) }
            ScopeSubState(
                target = key,
                subscribedAt = now,
                baselined = true,
                modules = matched.associateByTo(LinkedHashMap<String, RepoStore.RepoModule>()) { it.packageName },
            )
        }
        return state.copy(scopeSubs = state.scopeSubs + sub)
    }

    fun unsubscribeModule(state: ModuleWatchState, packageName: String): ModuleWatchState {
        if (state.moduleSubs.none { it.packageName == packageName }) return state
        return state.copy(
            moduleSubs = state.moduleSubs.filterNot { it.packageName == packageName },
            changes = state.changes.filterNot { it.kind == WatchChangeKind.NEW_VERSION && it.target == packageName },
        )
    }

    fun unsubscribeScope(state: ModuleWatchState, target: String): ModuleWatchState {
        val key = target.trim()
        if (state.scopeSubs.none { it.target == key }) return state
        return state.copy(
            scopeSubs = state.scopeSubs.filterNot { it.target == key },
            changes = state.changes.filterNot { it.kind == WatchChangeKind.NEW_MODULE && it.target == key },
        )
    }

    fun recordRefresh(
        state: ModuleWatchState,
        modules: List<RepoStore.RepoModule>,
        now: Long,
    ): Pair<ModuleWatchState, WatchRefreshResult> {
        val index = dedupe(modules)
        if (index.isEmpty()) {
            return state to WatchRefreshResult(accepted = false, changes = emptyList())
        }
        var nextId = state.nextChangeId
        val recorded = ArrayList<WatchChange>()
        val favorites = state.favorites.map { favorite -> index[favorite.packageName] ?: favorite }
        val moduleSubs = state.moduleSubs.map { sub ->
            val remote = index[sub.packageName] ?: return@map sub
            if (!sub.baselined) {
                return@map sub.copy(
                    baselined = true,
                    knownVersion = remote.version,
                    knownVersionCode = remote.versionCode,
                    module = remote,
                )
            }
            if (ModuleUpdate.compare(remote.version, remote.versionCode, sub.knownVersion, sub.knownVersionCode) > 0) {
                recorded.add(
                    WatchChange(
                        id = nextId++,
                        kind = WatchChangeKind.NEW_VERSION,
                        target = sub.packageName,
                        module = remote,
                        previousVersion = sub.knownVersion,
                        time = now,
                        read = false,
                    ),
                )
                return@map sub.copy(
                    knownVersion = remote.version,
                    knownVersionCode = remote.versionCode,
                    module = remote,
                )
            }
            sub.copy(module = remote)
        }
        val scopeSubs = state.scopeSubs.map { sub ->
            val matched = index.values.filter { matchesScope(it, sub.target) }
            if (!sub.baselined) {
                return@map sub.copy(
                    baselined = true,
                    modules = matched.associateByTo(LinkedHashMap<String, RepoStore.RepoModule>()) { it.packageName },
                )
            }
            val known = LinkedHashMap(sub.modules)
            for (module in matched) {
                if (!known.containsKey(module.packageName)) {
                    recorded.add(
                        WatchChange(
                            id = nextId++,
                            kind = WatchChangeKind.NEW_MODULE,
                            target = sub.target,
                            module = module,
                            previousVersion = "",
                            time = now,
                            read = false,
                        ),
                    )
                }
                known[module.packageName] = module
            }
            sub.copy(modules = known)
        }
        val updated = state.copy(
            favorites = favorites,
            moduleSubs = moduleSubs,
            scopeSubs = scopeSubs,
            changes = state.changes + recorded,
            nextChangeId = nextId,
        )
        val next = if (updated == state) state else updated
        return next to WatchRefreshResult(accepted = true, changes = recorded)
    }

    fun markRead(state: ModuleWatchState, id: Long): ModuleWatchState {
        val index = state.changes.indexOfFirst { it.id == id }
        if (index < 0 || state.changes[index].read) return state
        val next = state.changes.toMutableList()
        next[index] = next[index].copy(read = true)
        return state.copy(changes = next)
    }

    fun markAllRead(state: ModuleWatchState, target: String?, unreadIds: Set<Long>? = null): ModuleWatchState {
        val key = target?.trim()
        var changed = false
        val next = state.changes.map { change ->
            if (!change.read && (key == null || change.target == key) && (unreadIds == null || change.id in unreadIds)) {
                changed = true
                change.copy(read = true)
            } else {
                change
            }
        }
        return if (changed) state.copy(changes = next) else state
    }

    fun changes(state: ModuleWatchState, unreadOnly: Boolean): List<WatchChange> =
        state.changes.asSequence()
            .filter { !unreadOnly || !it.read }
            .sortedByDescending { it.id }
            .toList()

    fun unreadCount(state: ModuleWatchState, target: String?): Int {
        val key = target?.trim()
        return state.changes.count { !it.read && (key == null || it.target == key) }
    }

    fun subscriptions(state: ModuleWatchState): List<WatchSubscription> {
        val unread = HashMap<Pair<WatchChangeKind, String>, Int>()
        for (change in state.changes) {
            if (change.read) continue
            val key = change.kind to change.target
            unread[key] = (unread[key] ?: 0) + 1
        }
        val modules = state.moduleSubs.map { sub ->
            WatchSubscription(
                kind = WatchKind.MODULE,
                target = sub.packageName,
                modules = listOfNotNull(sub.module),
                subscribedAt = sub.subscribedAt,
                baselined = sub.baselined,
                unread = unread[WatchChangeKind.NEW_VERSION to sub.packageName] ?: 0,
            )
        }
        val scopes = state.scopeSubs.map { sub ->
            WatchSubscription(
                kind = WatchKind.SCOPE,
                target = sub.target,
                modules = sub.modules.values.sortedWith(
                    compareByDescending<RepoStore.RepoModule> { it.updateTime }
                        .thenBy { it.name.lowercase() }
                        .thenBy { it.packageName },
                ),
                subscribedAt = sub.subscribedAt,
                baselined = sub.baselined,
                unread = unread[WatchChangeKind.NEW_MODULE to sub.target] ?: 0,
            )
        }
        return (modules + scopes).sortedWith(
            compareByDescending<WatchSubscription> { it.subscribedAt }
                .thenBy { it.kind.ordinal }
                .thenBy { it.target },
        )
    }
}
