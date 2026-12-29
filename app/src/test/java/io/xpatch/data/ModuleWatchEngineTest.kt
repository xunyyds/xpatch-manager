package io.xpatch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleWatchEngineTest {

    private fun module(
        pkg: String,
        version: String,
        code: Long,
        updateTime: Long = 0L,
        scope89: List<String> = emptyList(),
        scope100: List<String> = emptyList(),
    ): RepoStore.RepoModule = RepoStore.RepoModule(
        packageName = pkg,
        name = pkg,
        version = version,
        versionCode = code,
        summary = "",
        author = "author",
        updateTime = updateTime,
        createTime = 0L,
        supports89 = true,
        supports100 = true,
        legacyMax = -1,
        lspMax = -1,
        scope89 = scope89,
        scope100 = scope100,
    )

    private fun refresh(state: ModuleWatchState, modules: List<RepoStore.RepoModule>, now: Long): Pair<ModuleWatchState, WatchRefreshResult> =
        ModuleWatchEngine.recordRefresh(state, modules, now)

    @Test
    fun favoritesAndSubscriptionsAreIndependent() {
        val a = module("mod.a", "1.0.0", 100L)
        val state = ModuleWatchEngine.addFavorite(ModuleWatchState(), a)
        val subscribed = ModuleWatchEngine.subscribeModule(state, a, 10L)
        assertEquals(listOf("mod.a"), ModuleWatchEngine.favorites(subscribed).map { it.packageName })
        assertEquals(listOf("mod.a"), ModuleWatchEngine.subscriptions(subscribed).map { it.target })

        val favorited = ModuleWatchEngine.removeFavorite(subscribed, "mod.a")
        assertEquals(listOf("mod.a"), ModuleWatchEngine.subscriptions(favorited).map { it.target })

        val unsubscribed = ModuleWatchEngine.unsubscribeModule(subscribed, "mod.a")
        assertEquals(listOf("mod.a"), ModuleWatchEngine.favorites(unsubscribed).map { it.packageName })
        assertTrue(ModuleWatchEngine.subscriptions(unsubscribed).isEmpty())
    }

    @Test
    fun favoriteSurvivesRefreshWithoutModuleEntry() {
        val a = module("mod.a", "1.0.0", 100L, updateTime = 5L)
        var state = ModuleWatchEngine.addFavorite(ModuleWatchState(), a)
        val (next, result) = refresh(state, listOf(module("mod.b", "1.0.0", 100L)), 20L)
        assertTrue(result.accepted)
        assertTrue(result.changes.isEmpty())
        assertEquals(listOf("mod.a"), ModuleWatchEngine.favorites(next).map { it.packageName })
        assertEquals("1.0.0", ModuleWatchEngine.favorites(next).single().version)
    }

    @Test
    fun favoriteSnapshotTracksLaterRefresh() {
        val a = module("mod.a", "1.0.0", 100L, updateTime = 5L)
        val state = ModuleWatchEngine.addFavorite(ModuleWatchState(), a)
        val (next, result) = refresh(state, listOf(module("mod.a", "1.5.0", 150L, updateTime = 9L)), 20L)
        assertTrue(result.accepted)
        assertTrue(result.changes.isEmpty())
        assertEquals("1.5.0", ModuleWatchEngine.favorites(next).single().version)
        assertEquals(150L, ModuleWatchEngine.favorites(next).single().versionCode)
    }

    @Test
    fun moduleSubscriptionBaselineDoesNotReportHistoryThenReportsNewerVersion() {
        val v1 = module("mod.a", "1.0.0", 100L)
        var state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), v1, 10L)
        val (same, sameResult) = refresh(state, listOf(module("mod.a", "1.0.0", 100L)), 20L)
        assertTrue(sameResult.accepted)
        assertTrue(sameResult.changes.isEmpty())
        assertTrue(ModuleWatchEngine.changes(same, false).isEmpty())

        val v2 = module("mod.a", "2.0.0", 200L, updateTime = 30L)
        val (next, result) = refresh(same, listOf(v2), 40L)
        assertEquals(1, result.changes.size)
        val change = result.changes.single()
        assertEquals(WatchChangeKind.NEW_VERSION, change.kind)
        assertEquals("mod.a", change.target)
        assertEquals("1.0.0", change.previousVersion)
        assertEquals("2.0.0", change.module.version)
        assertEquals(40L, change.time)
        assertFalse(change.read)
        assertEquals(1, ModuleWatchEngine.unreadCount(next, null))
        assertEquals(1, ModuleWatchEngine.unreadCount(next, "mod.a"))
        state = next

        val (repeat, repeatResult) = refresh(state, listOf(v2), 50L)
        assertTrue(repeatResult.changes.isEmpty())
        assertEquals(1, ModuleWatchEngine.unreadCount(repeat, null))
    }

    @Test
    fun sameVersionAndRollbackDoNotReportAndDoNotClearUnread() {
        val v1 = module("mod.a", "1.0.0", 100L)
        var state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), v1, 10L)
        val (upgraded, upgradeResult) = refresh(state, listOf(module("mod.a", "2.0.0", 200L)), 20L)
        assertEquals(1, upgradeResult.changes.size)
        state = upgraded

        val (same, sameResult) = refresh(state, listOf(module("mod.a", "2.0.0", 200L)), 30L)
        assertTrue(sameResult.changes.isEmpty())
        assertEquals(1, ModuleWatchEngine.unreadCount(same, null))

        val (rolled, rolledResult) = refresh(same, listOf(module("mod.a", "1.8.0", 180L)), 40L)
        assertTrue(rolledResult.changes.isEmpty())
        assertEquals("1.8.0", ModuleWatchEngine.subscriptions(rolled).single().modules.single().version)
        assertEquals(1, ModuleWatchEngine.unreadCount(rolled, null))

        val (restored, restoredResult) = refresh(rolled, listOf(module("mod.a", "2.0.0", 200L)), 50L)
        assertTrue(restoredResult.changes.isEmpty())
        assertEquals(1, ModuleWatchEngine.unreadCount(restored, null))

        val (next, nextResult) = refresh(restored, listOf(module("mod.a", "2.1.0", 210L)), 60L)
        assertEquals(1, nextResult.changes.size)
        assertEquals("2.0.0", nextResult.changes.single().previousVersion)
        assertEquals(2, ModuleWatchEngine.unreadCount(next, null))
    }

    @Test
    fun emptyOrInvalidRefreshIsRejectedWithoutTouchingState() {
        val v1 = module("mod.a", "1.0.0", 100L)
        var state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), v1, 10L)
        state = ModuleWatchEngine.addFavorite(state, v1)
        val (empty, emptyResult) = refresh(state, emptyList(), 20L)
        assertFalse(emptyResult.accepted)
        assertTrue(emptyResult.changes.isEmpty())
        assertSame(state, empty)

        val (invalid, invalidResult) = refresh(state, listOf(module("  ", "2.0.0", 200L)), 30L)
        assertFalse(invalidResult.accepted)
        assertSame(state, invalid)
        assertEquals(1, ModuleWatchEngine.subscriptions(invalid).size)
        assertEquals(1, ModuleWatchEngine.favorites(invalid).size)
    }

    @Test
    fun duplicateEntriesAreDedupedIntoOneChange() {
        val v1 = module("mod.a", "1.0.0", 100L)
        var state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), v1, 10L)
        state = ModuleWatchEngine.subscribeScope(state, "com.app", listOf(v1), 10L)
        val v2 = module("mod.a", "2.0.0", 200L, scope89 = listOf("com.app"))
        val (next, result) = refresh(
            state,
            listOf(module("mod.a", "2.0.0", 200L), v2, v2),
            20L,
        )
        assertEquals(2, result.changes.size)
        assertEquals(1, result.changes.count { it.kind == WatchChangeKind.NEW_VERSION })
        assertEquals(1, result.changes.count { it.kind == WatchChangeKind.NEW_MODULE })
        assertEquals(2, ModuleWatchEngine.unreadCount(next, null))
    }

    @Test
    fun duplicateVersionsKeepNewestAndMergeOnlyItsScopesInEitherOrder() {
        val old = module("mod.a", "1.0", 100L, scope89 = listOf("old"))
        val left = module("mod.a", "2.0", 200L, scope89 = listOf("b"), scope100 = listOf("c"))
        val right = module("mod.a", "2.0", 200L, scope89 = listOf("a", "b"), scope100 = listOf("d"))
        val merged = left.copy(scope89 = listOf("a", "b"), scope100 = listOf("c", "d"))
        val catalog = listOf(old, left, right)
        for (rows in listOf(catalog, catalog.reversed())) {
            assertEquals(listOf(merged), ModuleWatchEngine.dedupe(rows).values.toList())
            var state = ModuleWatchEngine.addFavorite(ModuleWatchState(), old)
            state = ModuleWatchEngine.subscribeModule(state, old, 10L)
            state = ModuleWatchEngine.subscribeScope(state, "a", listOf(old), 10L)
            state = ModuleWatchEngine.subscribeScope(state, "c", listOf(old), 10L)
            val (next, result) = refresh(state, rows, 20L)
            assertEquals(listOf(merged), ModuleWatchEngine.favorites(next))
            assertEquals(3, result.changes.size)
            assertTrue(result.changes.all { it.module == merged })
            assertTrue(refresh(next, rows.reversed(), 30L).second.changes.isEmpty())
        }
    }

    @Test
    fun temporarilyDelistedModuleKeepsSubscriptionAndRelistsWithoutFalseReport() {
        val v1 = module("mod.a", "1.0.0", 100L)
        var state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), v1, 10L)
        val (missing, missingResult) = refresh(state, listOf(module("mod.b", "1.0.0", 100L)), 20L)
        assertTrue(missingResult.accepted)
        assertTrue(missingResult.changes.isEmpty())
        assertEquals("mod.a", ModuleWatchEngine.subscriptions(missing).single().target)
        assertEquals("1.0.0", ModuleWatchEngine.subscriptions(missing).single().modules.single().version)

        val (relisted, relistedResult) = refresh(missing, listOf(v1), 30L)
        assertTrue(relistedResult.changes.isEmpty())
        assertTrue(ModuleWatchEngine.changes(relisted, false).isEmpty())

        val (upgraded, upgradedResult) = refresh(relisted, listOf(module("mod.a", "1.1.0", 110L)), 40L)
        assertEquals(1, upgradedResult.changes.size)
        assertEquals(WatchChangeKind.NEW_VERSION, upgradedResult.changes.single().kind)
    }

    @Test
    fun scopeSubscriptionBaselinesCurrentCatalogAndReportsOnlyNewModules() {
        val existing = module("mod.existing", "1.0.0", 100L, scope89 = listOf("com.app"))
        val other = module("mod.other", "1.0.0", 100L, scope100 = listOf("com.other"))
        var state = ModuleWatchEngine.subscribeScope(ModuleWatchState(), "com.app", listOf(existing, other), 10L)
        val sub = ModuleWatchEngine.subscriptions(state).single()
        assertEquals(WatchKind.SCOPE, sub.kind)
        assertEquals("com.app", sub.target)
        assertTrue(sub.baselined)
        assertEquals(listOf("mod.existing"), sub.modules.map { it.packageName })
        assertEquals(0, sub.unread)

        val (same, sameResult) = refresh(state, listOf(existing, other), 20L)
        assertTrue(sameResult.changes.isEmpty())
        assertSame(state, same)

        val bumped = module("mod.existing", "2.0.0", 200L, scope89 = listOf("com.app"))
        val (bumpedState, bumpedResult) = refresh(same, listOf(bumped, other), 30L)
        assertTrue(bumpedResult.changes.isEmpty())
        assertEquals("2.0.0", ModuleWatchEngine.subscriptions(bumpedState).single().modules.single().version)

        val added = module("mod.new", "1.0.0", 100L, scope100 = listOf("com.app"))
        val (addedState, addedResult) = refresh(bumpedState, listOf(bumped, other, added), 40L)
        assertEquals(1, addedResult.changes.size)
        val change = addedResult.changes.single()
        assertEquals(WatchChangeKind.NEW_MODULE, change.kind)
        assertEquals("com.app", change.target)
        assertEquals("mod.new", change.module.packageName)
        assertEquals("", change.previousVersion)
        val view = ModuleWatchEngine.subscriptions(addedState).single()
        assertEquals(1, view.unread)
        assertEquals(setOf("mod.existing", "mod.new"), view.modules.map { it.packageName }.toSet())
        state = addedState

        val (delisted, delistedResult) = refresh(state, listOf(bumped, other), 50L)
        assertTrue(delistedResult.changes.isEmpty())
        assertEquals(1, ModuleWatchEngine.unreadCount(delisted, null))

        val (relisted, relistedResult) = refresh(delisted, listOf(bumped, other, added), 60L)
        assertTrue(relistedResult.changes.isEmpty())
        assertEquals(1, ModuleWatchEngine.unreadCount(relisted, null))
    }

    @Test
    fun scopeSubscriptionWithoutCatalogBaselinesOnFirstSuccessfulRefresh() {
        val existing = module("mod.existing", "1.0.0", 100L, scope89 = listOf("com.app"))
        var state = ModuleWatchEngine.subscribeScope(ModuleWatchState(), "com.app", emptyList(), 10L)
        assertFalse(ModuleWatchEngine.subscriptions(state).single().baselined)

        val (baselined, baselinedResult) = refresh(state, listOf(existing), 20L)
        assertTrue(baselinedResult.changes.isEmpty())
        assertTrue(ModuleWatchEngine.subscriptions(baselined).single().baselined)
        assertEquals(listOf("mod.existing"), ModuleWatchEngine.subscriptions(baselined).single().modules.map { it.packageName })

        val (next, nextResult) = refresh(baselined, listOf(existing, module("mod.new", "1.0.0", 100L, scope89 = listOf("com.app"))), 30L)
        assertEquals(listOf("mod.new"), nextResult.changes.map { it.module.packageName })
        assertEquals(1, ModuleWatchEngine.unreadCount(next, "com.app"))
    }

    @Test
    fun markReadAndMarkAllReadUpdateUnreadOnly() {
        var state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), module("mod.a", "1.0.0", 100L), 10L)
        state = ModuleWatchEngine.subscribeModule(state, module("mod.b", "1.0.0", 100L), 11L)
        val (changed, result) = refresh(
            state,
            listOf(module("mod.a", "2.0.0", 200L), module("mod.b", "2.0.0", 200L)),
            20L,
        )
        assertEquals(2, result.changes.size)
        assertEquals(listOf(2L, 1L), ModuleWatchEngine.changes(changed, false).map { it.id })
        val first = ModuleWatchEngine.changes(changed, false).first { it.target == "mod.b" }

        val readOne = ModuleWatchEngine.markRead(changed, first.id)
        assertEquals(1, ModuleWatchEngine.unreadCount(readOne, null))
        assertEquals(1, ModuleWatchEngine.changes(readOne, true).size)
        assertEquals(2, ModuleWatchEngine.changes(readOne, false).size)
        assertSame(readOne, ModuleWatchEngine.markRead(readOne, first.id))

        val readTarget = ModuleWatchEngine.markAllRead(readOne, "mod.a")
        assertEquals(0, ModuleWatchEngine.unreadCount(readTarget, null))
        assertEquals(0, ModuleWatchEngine.unreadCount(readTarget, "mod.a"))
        assertSame(readTarget, ModuleWatchEngine.markAllRead(readTarget, "mod.a"))
    }

    @Test
    fun markAllReadFromOldSnapshotKeepsLaterChangesUnread() {
        val v1 = module("mod.a", "1.0", 100L)
        val subscribed = ModuleWatchEngine.subscribeModule(ModuleWatchState(), v1, 10L)
        val (shown, first) = refresh(subscribed, listOf(module("mod.a", "2.0", 200L)), 20L)
        val unreadIds = ModuleWatchEngine.changes(shown, true).map { it.id }.toSet()
        assertEquals(setOf(1L), unreadIds)
        val (latest, second) = refresh(shown, listOf(module("mod.a", "3.0", 300L)), 30L)
        assertEquals(2L, second.changes.single().id)
        assertEquals(2, ModuleWatchEngine.unreadCount(latest, null))

        val read = ModuleWatchEngine.markAllRead(latest, null, unreadIds)
        assertEquals(first.changes.single().copy(read = true), read.changes.first())
        assertEquals(second.changes, ModuleWatchEngine.changes(read, true))
        assertEquals(1, ModuleWatchEngine.unreadCount(read, null))
        val repeated = ModuleWatchEngine.markAllRead(read, null, unreadIds)
        assertSame(read, repeated)
        assertEquals(listOf(2L), ModuleWatchEngine.changes(repeated, true).map { it.id })
        assertEquals(1, ModuleWatchEngine.unreadCount(repeated, null))
        val all = ModuleWatchEngine.markAllRead(repeated, null, setOf(2L))
        assertEquals(0, ModuleWatchEngine.unreadCount(all, null))
    }

    @Test
    fun unsubscribeRemovesOnlyItsOwnChangesAndKeepsFavorites() {
        val v1 = module("mod.a", "1.0.0", 100L)
        var state = ModuleWatchEngine.addFavorite(ModuleWatchState(), v1)
        state = ModuleWatchEngine.subscribeModule(state, v1, 10L)
        state = ModuleWatchEngine.subscribeScope(state, "com.app", listOf(v1), 11L)
        val (changed, result) = refresh(
            state,
            listOf(module("mod.a", "2.0.0", 200L, scope89 = listOf("com.app"))),
            20L,
        )
        assertEquals(2, result.changes.size)

        val noModule = ModuleWatchEngine.unsubscribeModule(changed, "mod.a")
        assertEquals(1, ModuleWatchEngine.unreadCount(noModule, null))
        assertEquals(WatchChangeKind.NEW_MODULE, ModuleWatchEngine.changes(noModule, false).single().kind)
        assertEquals(listOf("mod.a"), ModuleWatchEngine.favorites(noModule).map { it.packageName })

        val noScope = ModuleWatchEngine.unsubscribeScope(noModule, "com.app")
        assertEquals(0, ModuleWatchEngine.unreadCount(noScope, null))
        assertEquals(listOf("mod.a"), ModuleWatchEngine.favorites(noScope).map { it.packageName })
        assertTrue(ModuleWatchEngine.subscriptions(noScope).isEmpty())
    }

    @Test
    fun subscriptionsAreSortedBySubscribeTimeAndCarryUnreadCounts() {
        var state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), module("mod.a", "1.0.0", 100L), 10L)
        state = ModuleWatchEngine.subscribeScope(state, "com.app", listOf(module("mod.b", "1.0.0", 100L, scope100 = listOf("com.app"))), 20L)
        state = ModuleWatchEngine.subscribeModule(state, module("mod.c", "1.0.0", 100L), 30L)

        val views = ModuleWatchEngine.subscriptions(state)
        assertEquals(listOf("mod.c", "com.app", "mod.a"), views.map { it.target })
        assertEquals(listOf(WatchKind.MODULE, WatchKind.SCOPE, WatchKind.MODULE), views.map { it.kind })
        assertTrue(views.all { it.unread == 0 })
    }

    @Test
    fun blankVersionFallsBackToVersionCodeComparison() {
        var state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), module("mod.a", "", 100L), 10L)
        val (same, sameResult) = refresh(state, listOf(module("mod.a", "", 100L)), 20L)
        assertTrue(sameResult.changes.isEmpty())
        val (down, downResult) = refresh(same, listOf(module("mod.a", "", 90L)), 30L)
        assertTrue(downResult.changes.isEmpty())
        val (up, upResult) = refresh(down, listOf(module("mod.a", "", 110L)), 40L)
        assertEquals(1, upResult.changes.size)
    }

    @Test
    fun resubscribeDoesNotResetBaseline() {
        val v1 = module("mod.a", "1.0.0", 100L)
        val state = ModuleWatchEngine.subscribeModule(ModuleWatchState(), v1, 10L)
        val again = ModuleWatchEngine.subscribeModule(state, module("mod.a", "2.0.0", 200L), 15L)
        assertSame(state, again)
        val (next, result) = refresh(state, listOf(module("mod.a", "2.0.0", 200L)), 20L)
        assertEquals(1, result.changes.size)
        assertEquals(1, ModuleWatchEngine.unreadCount(next, null))
    }
}
