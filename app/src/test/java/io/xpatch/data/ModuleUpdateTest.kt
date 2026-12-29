package io.xpatch.data

import io.xpatch.ui.screens.RepoInstallSnapshot
import io.xpatch.ui.screens.RepoInstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleUpdateTest {

    private fun module(
        pkg: String,
        version: String,
        versionCode: Long,
        updateTime: Long = 0L,
    ): RepoStore.RepoModule = RepoStore.RepoModule(
        packageName = pkg,
        name = pkg,
        version = version,
        versionCode = versionCode,
        summary = "",
        author = "author",
        updateTime = updateTime,
        createTime = 0L,
        supports89 = true,
        supports100 = true,
        legacyMax = -1,
        lspMax = -1,
        scope89 = emptyList(),
        scope100 = emptyList(),
    )

    private fun snapshot(
        installed: Map<String, Pair<String?, Long?>>,
        cached: Map<String, String> = emptyMap(),
    ): RepoInstallSnapshot = RepoInstallSnapshot(
        installed = installed.mapValues { (_, value) ->
            RepoInstalledApp(
                versionName = value.first,
                versionCode = value.second,
                lastUpdateTime = 0L,
            )
        },
        cache = RepoStore.CacheSnapshot(versions = cached, entries = emptyList()),
    )

    private fun directCount(
        modules: List<RepoStore.RepoModule>,
        snapshot: RepoInstallSnapshot,
    ): Int = modules.count { module ->
        val installedVersion = snapshot.versionNameOf(module.packageName) ?: return@count false
        ModuleUpdate.isUpdate(
            module.version,
            module.versionCode,
            installedVersion,
            snapshot.versionCodeOf(module.packageName),
        )
    }

    @Test
    fun countsOnlyModulesWithNewerRemoteVersion() {
        val modules = listOf(
            module("a.upgrade", "2.0.0", 200L, updateTime = 300L),
            module("b.equal", "1.0.0", 100L, updateTime = 200L),
            module("c.newerInstalled", "1.0.0", 100L, updateTime = 100L),
            module("d.notInstalled", "1.2.0", 120L, updateTime = 50L),
        )
        val snapshot = snapshot(
            installed = mapOf(
                "a.upgrade" to ("1.0.0" to 100L),
                "b.equal" to ("1.0.0" to 100L),
                "c.newerInstalled" to ("2.0.0" to 200L),
            ),
        )

        val summary = ModuleUpdate.summarizeUpdates(modules, snapshot)

        assertEquals(1, summary.count)
        assertEquals(setOf("a.upgrade"), summary.updates.map { it.module.packageName }.toSet())
        assertEquals(directCount(modules, snapshot), summary.count)
        assertEquals(summary.updates.size, summary.count)
    }

    @Test
    fun equalOrHigherInstalledIsNotCounted() {
        val modules = listOf(
            module("equal", "3.1.0", 31L),
            module("higherName", "3.0.0", 300L),
            module("higherCode", "3.0.0", 280L),
        )
        val snapshot = snapshot(
            installed = mapOf(
                "equal" to ("3.1.0" to 31L),
                "higherName" to ("3.2.0" to 32L),
                "higherCode" to ("3.0.0" to 300L),
            ),
        )

        val summary = ModuleUpdate.summarizeUpdates(modules, snapshot)

        assertEquals(0, summary.count)
        assertTrue(summary.updates.isEmpty())
        assertEquals(directCount(modules, snapshot), summary.count)
    }

    @Test
    fun notInstalledModuleIsExcludedEvenWhenCached() {
        val modules = listOf(
            module("cachedOnly", "2.0.0", 200L),
            module("nullVersion", "2.0.0", 200L),
        )
        val snapshot = RepoInstallSnapshot(
            installed = mapOf(
                "nullVersion" to RepoInstalledApp(null, 100L, 0L),
            ),
            cache = RepoStore.CacheSnapshot(
                versions = mapOf("cachedOnly" to "2.0.0"),
                entries = emptyList(),
            ),
        )

        val summary = ModuleUpdate.summarizeUpdates(modules, snapshot)

        assertEquals(0, summary.count)
        assertTrue(summary.updates.isEmpty())
        assertEquals(directCount(modules, snapshot), summary.count)
    }

    @Test
    fun cachedFlagMatchesRemoteVersionOfUpdateItem() {
        val modules = listOf(
            module("ready", "2.0.0", 200L, updateTime = 3L),
            module("staleCache", "2.0.0", 200L, updateTime = 2L),
            module("notCached", "2.0.0", 200L, updateTime = 1L),
        )
        val snapshot = snapshot(
            installed = mapOf(
                "ready" to ("1.0.0" to 100L),
                "staleCache" to ("1.0.0" to 100L),
                "notCached" to ("1.0.0" to 100L),
            ),
            cached = mapOf(
                "ready" to "2.0.0",
                "staleCache" to "1.0.0",
            ),
        )

        val summary = ModuleUpdate.summarizeUpdates(modules, snapshot)
        val byPackage = summary.updates.associateBy { it.module.packageName }

        assertEquals(3, summary.count)
        assertTrue(byPackage.getValue("ready").cached)
        assertFalse(byPackage.getValue("staleCache").cached)
        assertFalse(byPackage.getValue("notCached").cached)
        assertEquals("1.0.0", byPackage.getValue("ready").installedVersion)
        assertEquals(100L, byPackage.getValue("ready").installedVersionCode)
        assertEquals(listOf("ready", "staleCache", "notCached"), summary.updates.map { it.module.packageName })
    }

    @Test
    fun blankRemoteVersionFallsBackToVersionCode() {
        val modules = listOf(
            module("byCodeUp", "", 300L),
            module("byCodeEqual", "", 100L),
            module("byCodeDown", "", 50L),
        )
        val snapshot = snapshot(
            installed = mapOf(
                "byCodeUp" to ("1.0.0" to 290L),
                "byCodeEqual" to ("1.0.0" to 100L),
                "byCodeDown" to ("1.0.0" to 100L),
            ),
        )

        val summary = ModuleUpdate.summarizeUpdates(modules, snapshot)

        assertEquals(1, summary.count)
        assertEquals("byCodeUp", summary.updates.single().module.packageName)
        assertEquals(300L, summary.updates.single().module.versionCode)
        assertEquals(directCount(modules, snapshot), summary.count)
    }

    @Test
    fun numericVersionSegmentsAreComparedWithoutChangingRules() {
        val modules = listOf(
            module("minorUp", "1.0.10", 1L),
            module("minorDown", "1.0.9", 99L),
            module("suffixStable", "2.0.0", 200L),
            module("suffixBeta", "2.0.0-beta", 200L),
        )
        val snapshot = snapshot(
            installed = mapOf(
                "minorUp" to ("1.0.9" to 99L),
                "minorDown" to ("1.0.10" to 1L),
                "suffixStable" to ("2.0.0-beta" to 200L),
                "suffixBeta" to ("2.0.0" to 200L),
            ),
        )

        val summary = ModuleUpdate.summarizeUpdates(modules, snapshot)

        assertEquals(setOf("minorUp", "suffixStable"), summary.updates.map { it.module.packageName }.toSet())
        assertEquals(directCount(modules, snapshot), summary.count)
    }

    @Test
    fun updatesAreSortedByRepoUpdateTimeDescending() {
        val modules = listOf(
            module("old", "2.0.0", 200L, updateTime = 100L),
            module("new", "2.0.0", 200L, updateTime = 300L),
            module("middle", "2.0.0", 200L, updateTime = 200L),
            module("skipped", "1.0.0", 100L, updateTime = 999L),
        )
        val snapshot = snapshot(
            installed = mapOf(
                "old" to ("1.0.0" to 100L),
                "new" to ("1.0.0" to 100L),
                "middle" to ("1.0.0" to 100L),
                "skipped" to ("1.0.0" to 100L),
            ),
        )

        val summary = ModuleUpdate.summarizeUpdates(modules, snapshot)

        assertEquals(listOf("new", "middle", "old"), summary.updates.map { it.module.packageName })
        assertEquals(3, summary.count)
    }

    @Test
    fun emptyInputYieldsEmptySummary() {
        val summary = ModuleUpdate.summarizeUpdates(emptyList(), RepoInstallSnapshot.Empty)

        assertEquals(0, summary.count)
        assertTrue(summary.updates.isEmpty())
    }

    @Test
    fun countMatchesDirectIsUpdateAcrossVersionMatrix() {
        val versionNames = listOf("", "0.9.0", "1.0.0", "1.0.1", "1.0.10", "2.0.0", "2.0.0-beta")
        val codePairs = listOf(0L to 0L, 0L to 100L, 100L to 0L, 100L to 100L, 101L to 100L, 99L to 100L)
        val modules = ArrayList<RepoStore.RepoModule>()
        val installed = HashMap<String, Pair<String?, Long?>>()
        val cached = HashMap<String, String>()
        var index = 0
        for (remoteName in versionNames) {
            for (installedName in versionNames) {
                val (remoteCode, installedCode) = codePairs[index % codePairs.size]
                val pkg = "m$index"
                val updateTime = (index * 37L) % 11L
                modules.add(module(pkg, remoteName, remoteCode, updateTime))
                installed[pkg] = installedName to installedCode
                if (index % 3 == 0) cached[pkg] = remoteName
                index++
            }
        }
        val snapshot = snapshot(installed, cached)

        val summary = ModuleUpdate.summarizeUpdates(modules, snapshot)

        assertEquals(directCount(modules, snapshot), summary.count)
        assertEquals(summary.updates.size, summary.count)
        for (item in summary.updates) {
            val pkg = item.module.packageName
            val installedVersion = snapshot.versionNameOf(pkg)
            assertTrue(installedVersion != null)
            assertTrue(
                ModuleUpdate.isUpdate(
                    item.module.version,
                    item.module.versionCode,
                    item.installedVersion,
                    item.installedVersionCode,
                ),
            )
            assertEquals(installedVersion, item.installedVersion)
            assertEquals(snapshot.versionCodeOf(pkg), item.installedVersionCode)
            assertEquals(snapshot.isCached(item.module), item.cached)
        }
    }
}
