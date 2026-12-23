package io.xpatch.data

import android.content.Context
import io.xpatch.BuildConfig
import io.xpatch.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope

object UpdateChecker {

    const val REPO_URL = "https://github.com/xunyyds/xpatch-manager"
    private const val GITHUB_API = "https://api.github.com/repos/xunyyds/xpatch-manager/releases/latest"
    private const val GITHUB_API_LIST = "https://api.github.com/repos/xunyyds/xpatch-manager/releases?per_page=20"

    data class ReleaseInfo(
        val tagName: String,
        val version: String,
        val notes: String,
        val apkName: String,
        val apkUrl: String,
        val apkSize: Long,
        val htmlUrl: String,
        val prerelease: Boolean = false,
        val publishedAt: String = "",
        val versionCode: Long = 0L,
    )

    sealed interface CheckResult {
        data object UpToDate : CheckResult

        data class Available(val release: ReleaseInfo) : CheckResult

        data class Failed(val message: String) : CheckResult
    }

    private val MIRROR_PREFIXES = listOf(
        "https://gh-proxy.com/",
        "https://ghfast.top/",
        "https://gh.sevencdn.com/",
    )

    private const val CONNECT_TIMEOUT = 1800
    private const val READ_TIMEOUT = 4500
    private const val RACE_TIMEOUT_MS = 6500L
    private const val FAN_OUT_DELAY_MS = 1000L
    private const val CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
    private const val HISTORY_CACHE_MS = 5 * 60 * 1000L
    private const val USER_AGENT = "XPatch/" + BuildConfig.VERSION_NAME
    private val VERSION_CODE_PATTERN = Regex("<!--\\s*xp-version-code:\\s*(\\d+)\\s*-->")

    @Volatile
    private var historyCache: List<ReleaseInfo> = emptyList()

    @Volatile
    private var historyCachedAt: Long = 0L

    suspend fun check(context: Context, force: Boolean = false): CheckResult = withContext(Dispatchers.IO) {
        val store = SettingsStore(context)
        val settings = store.load()
        val now = System.currentTimeMillis()
        val beta = settings.receiveBeta
        if (!force && settings.updateCheckCache.isNotBlank() &&
            now - settings.lastUpdateCheckAt < CHECK_INTERVAL_MS
        ) {
            parseBest(settings.updateCheckCache, beta)?.let { return@withContext judge(it) }
        }

        val body = fetchLatest(store, beta)
        if (body == null) {
            if (settings.updateCheckCache.isNotBlank()) {
                parseBest(settings.updateCheckCache, beta)?.let { return@withContext judge(it) }
            }
            return@withContext CheckResult.Failed(context.getString(R.string.update_error_network))
        }
        val release = parseBest(body, beta)
            ?: return@withContext CheckResult.Failed(context.getString(R.string.update_error_parse))
        store.setUpdateCheckCache(now, body)
        judge(release)
    }

    suspend fun history(context: Context, force: Boolean = false): List<ReleaseInfo> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && historyCache.isNotEmpty() && now - historyCachedAt < HISTORY_CACHE_MS) {
            return@withContext historyCache
        }
        val store = SettingsStore(context)
        val body = fetchBody(store, GITHUB_API_LIST) { parseReleaseList(it).isNotEmpty() }
            ?: throw IllegalStateException(context.getString(R.string.update_error_network))
        val releases = parseReleaseList(body)
            .sortedWith { a, b -> compareRelease(b, a) }
        historyCache = releases
        historyCachedAt = now
        releases
    }

    suspend fun download(
        context: Context,
        release: ReleaseInfo,
        control: DownloadControl = DownloadControl(),
        onProgress: (Int, Long) -> Unit = { _, _ -> },
    ): File? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val target = File(dir, release.apkName)
        val tmp = File(dir, release.apkName + ".tmp")
        val urls = buildList {
            MIRROR_PREFIXES.forEach { add(it + release.apkUrl) }
            add(release.apkUrl)
        }
        val ok = Downloader.download(urls, tmp, control, USER_AGENT) { progress ->
            val percent = if (progress.total > 0) {
                ((progress.read * 100) / progress.total).toInt().coerceIn(0, 100)
            } else {
                0
            }
            onProgress(percent, progress.bytesPerSecond)
        }
        if (!ok) return@withContext null
        runCatching { target.delete() }
        if (tmp.renameTo(target)) {
            target
        } else {
            tmp.delete()
            null
        }
    }

    fun compareVersion(left: String, right: String): Int {
        val a = parseVersion(left)
        val b = parseVersion(right)
        for (index in 0 until maxOf(a.core.size, b.core.size)) {
            val x = a.core.getOrNull(index) ?: 0
            val y = b.core.getOrNull(index) ?: 0
            if (x != y) return if (x > y) 1 else -1
        }
        if (!a.hasPre && !b.hasPre) return 0
        if (!a.hasPre) return 1
        if (!b.hasPre) return -1
        return comparePrerelease(a.pre, b.pre)
    }

    private data class VersionKey(
        val core: List<Int>,
        val pre: List<Pair<String, Int>>,
        val hasPre: Boolean,
    )

    private fun parseVersion(raw: String): VersionKey {
        val text = raw.trim().removePrefix("v").removePrefix("V")
        val dash = text.indexOf('-')
        val coreText = if (dash >= 0) text.substring(0, dash) else text
        val preText = if (dash >= 0) text.substring(dash + 1) else ""
        val core = coreText.split('.')
            .map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        val pre = if (preText.isEmpty()) emptyList() else preText.split('.').flatMap { tokensOf(it) }
        return VersionKey(core = core, pre = pre, hasPre = preText.isNotEmpty())
    }

    private fun tokensOf(part: String): List<Pair<String, Int>> {
        val name = part.takeWhile { it.isLetter() }
        val rest = part.dropWhile { it.isLetter() }
        if (name.isEmpty()) {
            return listOf("" to (rest.takeWhile { it.isDigit() }.toIntOrNull() ?: 0))
        }
        if (rest.isEmpty()) {
            return listOf(name.lowercase() to -1)
        }
        val number = rest.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        return listOf(name.lowercase() to -1, "" to number)
    }

    private fun comparePrerelease(left: List<Pair<String, Int>>, right: List<Pair<String, Int>>): Int {
        for (index in 0 until maxOf(left.size, right.size)) {
            val x = left.getOrNull(index)
            val y = right.getOrNull(index)
            if (x == null) return -1
            if (y == null) return 1
            val byName = compareStage(x.first, y.first)
            if (byName != 0) return byName
            if (x.second != y.second) {
                if (x.second < 0) return -1
                if (y.second < 0) return 1
                return if (x.second > y.second) 1 else -1
            }
        }
        return 0
    }

    private fun compareStage(left: String, right: String): Int {
        if (left == right) return 0
        if (left.isEmpty()) return -1
        if (right.isEmpty()) return 1
        val x = stageRank(left)
        val y = stageRank(right)
        if (x != y) return if (x > y) 1 else -1
        return left.compareTo(right).let { if (it > 0) 1 else -1 }
    }

    private fun stageRank(stage: String): Int = when (stage) {
        "dev", "snapshot" -> 0
        "alpha", "a" -> 1
        "beta", "b" -> 2
        "rc", "pre", "preview" -> 3
        else -> 2
    }

    private fun judge(release: ReleaseInfo): CheckResult {
        val newer = if (release.versionCode > 0L) {
            release.versionCode > BuildConfig.VERSION_CODE
        } else {
            compareVersion(release.version, BuildConfig.VERSION_NAME) > 0
        }
        return if (newer) CheckResult.Available(release) else CheckResult.UpToDate
    }

    private suspend fun fetchLatest(store: SettingsStore, beta: Boolean): String? {
        val api = if (beta) GITHUB_API_LIST else GITHUB_API
        return fetchBody(store, api) { parseBest(it, beta) != null }
    }

    private suspend fun fetchBody(
        store: SettingsStore,
        api: String,
        valid: (String) -> Boolean,
    ): String? {
        val preferred = store.load().updateGoodSource
        val urls = buildList {
            if (preferred.isNotBlank()) add(preferred + api)
            add(api)
            MIRROR_PREFIXES.forEach { add(it + api) }
        }.distinct()
        val jobScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val hit = Channel<String>(1)
        val stop = AtomicBoolean(false)
        urls.forEachIndexed { index, url ->
            jobScope.launch {
                if (index > 0) delay(FAN_OUT_DELAY_MS)
                if (stop.get()) return@launch
                val body = runCatching { httpGet(url) }.getOrNull() ?: return@launch
                if (stop.get()) return@launch
                if (valid(body) && stop.compareAndSet(false, true)) {
                    store.setUpdateGoodSource(url.removeSuffix(api))
                    hit.trySend(body)
                }
            }
        }
        val body = withTimeoutOrNull(RACE_TIMEOUT_MS) { hit.receive() }
        stop.set(true)
        jobScope.cancel()
        return body
    }

    private fun httpGet(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = CONNECT_TIMEOUT
            connection.readTimeout = READ_TIMEOUT
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.connect()
            require(connection.responseCode in 200..299) { "HTTP " + connection.responseCode }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun parseBest(body: String, beta: Boolean): ReleaseInfo? {
        val single = parseReleaseObject(body)
        if (single != null) {
            if (single.prerelease && !beta) return null
            return single
        }
        val list = runCatching {
            val array = org.json.JSONArray(body)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { parseReleaseObject(it) }
            }
        }.getOrNull() ?: return null
        val usable = list.filter { beta || !it.prerelease }
        return usable.maxWithOrNull { a, b -> compareRelease(a, b) }
    }

    private fun compareRelease(a: ReleaseInfo, b: ReleaseInfo): Int {
        if (a.versionCode > 0L && b.versionCode > 0L && a.versionCode != b.versionCode) {
            return if (a.versionCode > b.versionCode) 1 else -1
        }
        if (a.versionCode > 0L && b.versionCode == 0L) return 1
        if (a.versionCode == 0L && b.versionCode > 0L) return -1
        return compareVersion(a.version, b.version)
    }

    private fun parseReleaseList(body: String): List<ReleaseInfo> {
        val list = runCatching {
            val array = org.json.JSONArray(body)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { parseReleaseObject(it) }
            }
        }.getOrNull()
        if (!list.isNullOrEmpty()) return list
        return listOfNotNull(parseReleaseObject(body))
    }

    private fun parseVersionCode(body: String): Long =
        VERSION_CODE_PATTERN.find(body)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L

    private fun parseRelease(body: String): ReleaseInfo? = parseReleaseObject(body)

    private fun parseReleaseObject(body: String): ReleaseInfo? = runCatching {
        org.json.JSONObject(body).let { parseReleaseObject(it) }
    }.getOrNull()

    private fun parseReleaseObject(root: JSONObject): ReleaseInfo? = runCatching {
        val assets = root.optJSONArray("assets") ?: return@runCatching null
        var apkName = ""
        var apkUrl = ""
        var apkSize = 0L
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            val name = asset.optString("name")
            if (name.startsWith("XPatch-") && name.endsWith(".apk")) {
                apkName = name
                apkUrl = asset.optString("browser_download_url")
                apkSize = asset.optLong("size")
                break
            }
        }
        if (apkUrl.isEmpty()) return@runCatching null
        val tag = root.optString("tag_name")
        val body = root.optString("body")
        ReleaseInfo(
            tagName = tag,
            version = tag.removePrefix("v").removePrefix("V"),
            notes = body,
            apkName = apkName,
            apkUrl = apkUrl,
            apkSize = apkSize,
            htmlUrl = root.optString("html_url"),
            prerelease = root.optBoolean("prerelease", false),
            publishedAt = root.optString("published_at"),
            versionCode = parseVersionCode(body),
        )
    }.getOrNull()

}
