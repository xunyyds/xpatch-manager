package io.xpatch.data

import android.content.Context
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream

enum class CrashSource {
    OWN,
    HOST_EXTERNAL,
    HOST_PRIVATE,
}

class HostCrashImporter(
    private val context: Context,
    private val userId: Int = UserDirectory.currentUserId(),
    private val pfdReader: ((String) -> ParcelFileDescriptor?)? = null,
) {

    fun interface ShellReader {
        fun read(command: String): String?
    }

    data class Failure(val path: String, val reason: String)

    data class ImportedCrash(
        val path: String,
        val sourcePath: String,
        val source: CrashSource,
        val packageName: String,
        val fileName: String,
        val timeMillis: Long,
    )

    data class ScanResult(
        val imported: List<ImportedCrash>,
        val existing: List<ImportedCrash>,
        val failures: List<Failure>,
    )

    data class PurgeResult(
        val deleted: Int,
        val failed: List<Failure>,
    ) {
        val ok: Boolean get() = failed.isEmpty()
    }

    fun hostRoot(): File = File(context.noBackupFilesDir, "crash/host")

    fun ownRoot(): File = File(context.noBackupFilesDir, "crash/own")

    fun importedFiles(): List<File> =
        hostRoot().listFiles { file -> file.isDirectory }
            ?.flatMap { pkg -> pkg.listFiles { user -> user.isDirectory }.orEmpty().toList() }
            ?.flatMap { user -> user.listFiles { file -> file.isFile && file.name.endsWith(CRASH_SUFFIX) }.orEmpty().toList() }
            ?.sortedBy { it.name }
            ?: emptyList()

    suspend fun scan(
        targets: Collection<String>,
        shellReader: ShellReader? = null,
    ): ScanResult = withContext(Dispatchers.IO) {
        val imported = ArrayList<ImportedCrash>()
        val existing = ArrayList<ImportedCrash>()
        val failures = ArrayList<Failure>()
        val candidates = LinkedHashSet<Candidate>()

        if (shellReader != null) {
            collectExternalShell(shellReader, targets, candidates)
            collectPrivateShell(shellReader, targets, candidates)
        } else if (userId == UserDirectory.currentUserId()) {
            collectExternalLocal(targets, candidates)
        }

        val pending = ArrayList<Pair<Candidate, File>>()
        candidates.forEach { candidate ->
            val destDir = File(hostRoot(), candidate.packageName + File.separator + userId.toString())
            if (!destDir.isDirectory && !runCatching { destDir.mkdirs() }.getOrDefault(false)) {
                addFailure(failures, candidate.path, "无法创建导入目录")
                return@forEach
            }
            val dest = File(destDir, candidate.path.substringAfterLast('/'))
            if (dest.exists()) {
                existing += recordOf(candidate, dest)
                return@forEach
            }
            pending += candidate to dest
        }

        val readResults = IoPool.map(pending) { (candidate, _) -> readBytes(candidate.path) }
        readResults.forEach { result ->
            val (candidate, dest) = result.item
            if (!result.ok || result.value == null) {
                addFailure(failures, candidate.path, "读取失败")
                return@forEach
            }
            if (runCatching { dest.writeBytes(result.value) }.isFailure) {
                addFailure(failures, candidate.path, "写入失败")
                return@forEach
            }
            imported += recordOf(candidate, dest)
        }
        ScanResult(imported.toList(), existing.toList(), failures.toList())
    }

    private fun recordOf(candidate: Candidate, dest: File): ImportedCrash {
        val fileName = dest.name
        return ImportedCrash(
            path = dest.path,
            sourcePath = candidate.path,
            source = candidate.source,
            packageName = candidate.packageName,
            fileName = fileName,
            timeMillis = fileName.substringBefore('-').toLongOrNull() ?: 0L,
        )
    }

    suspend fun purge(
        targets: Collection<String>,
        shellReader: ShellReader? = null,
    ): PurgeResult = withContext(Dispatchers.IO) {
        val failures = ArrayList<Failure>()
        runCatching { hostRoot().deleteRecursively() }
            .onFailure { addFailure(failures, hostRoot().path, "清理导入目录失败") }
        val before = LinkedHashSet<Candidate>()
        collectCandidates(shellReader, targets, before)
        before.forEach { candidate ->
            if (!deleteCandidate(candidate, shellReader)) {
                addFailure(failures, candidate.path, "删除失败")
            }
        }
        val after = LinkedHashSet<Candidate>()
        collectCandidates(shellReader, targets, after)
        after.forEach { addFailure(failures, it.path, "删除后仍存在") }
        PurgeResult((before.size - after.size).coerceAtLeast(0), failures.toList())
    }

    private fun collectCandidates(
        shellReader: ShellReader?,
        targets: Collection<String>,
        out: MutableSet<Candidate>,
    ) {
        if (shellReader != null) {
            collectExternalShell(shellReader, targets, out)
            collectPrivateShell(shellReader, targets, out)
        } else if (userId == UserDirectory.currentUserId()) {
            collectExternalLocal(targets, out)
        }
    }

    private fun deleteCandidate(candidate: Candidate, shellReader: ShellReader?): Boolean =
        if (shellReader != null) {
            shellReader.read("rm -f " + shellQuote(candidate.path) + " 2>/dev/null; echo ok") != null
        } else {
            val file = File(candidate.path)
            runCatching { !file.exists() || file.delete() }.getOrDefault(false)
        }

    private fun collectExternalLocal(targets: Collection<String>, candidates: MutableSet<Candidate>) {
        val root = File(EXTERNAL_ROOT.replace(USER_TOKEN, userId.toString()))
        if (!root.isDirectory) return
        val packages = if (targets.isEmpty()) {
            root.listFiles { it.isDirectory }.orEmpty().map { it.name }
        } else {
            targets.toList()
        }
        packages.forEach { pkg ->
            val dir = File(root, "$pkg/$EXTERNAL_DIR")
            dir.listFiles { file -> file.isFile && file.name.endsWith(CRASH_SUFFIX) }
                ?.forEach { file ->
                    candidates += Candidate(file.path, pkg, CrashSource.HOST_EXTERNAL)
                }
        }
    }

    private fun collectExternalShell(
        reader: ShellReader,
        targets: Collection<String>,
        candidates: MutableSet<Candidate>,
    ) {
        val root = EXTERNAL_ROOT.replace(USER_TOKEN, userId.toString())
        val dirs = shellLines(reader, "ls -d $root/*/$EXTERNAL_DIR 2>/dev/null")
        for (dir in dirs) {
            val parts = dir.trimEnd('/').split('/')
            if (parts.size < 8) continue
            if (parts[parts.size - 1] != EXTERNAL_DIR) continue
            val packageName = parts[parts.size - 2]
            if (packageName.isEmpty() || (targets.isNotEmpty() && packageName !in targets)) continue
            for (name in shellLines(reader, "ls ${shellQuote(dir)} 2>/dev/null")) {
                if (!name.endsWith(CRASH_SUFFIX)) continue
                candidates += Candidate("$dir/$name", packageName, CrashSource.HOST_EXTERNAL)
            }
        }
    }

    private fun collectPrivateShell(
        reader: ShellReader,
        targets: Collection<String>,
        candidates: MutableSet<Candidate>,
    ) {
        val roots = shellLines(reader, "ls -d $PRIVATE_ROOT/*/$PRIVATE_FILES_DIR/$PRIVATE_DIR 2>/dev/null")
        for (root in roots) {
            val parts = root.trimEnd('/').split('/')
            if (parts.size != 6) continue
            if (parts[1] != "data" || parts[2] != "data") continue
            if (parts[4] != PRIVATE_FILES_DIR || parts[5] != PRIVATE_DIR) continue
            val packageName = parts[3]
            if (packageName.isEmpty() || (targets.isNotEmpty() && packageName !in targets)) continue
            for (name in shellLines(reader, "ls ${shellQuote(root)} 2>/dev/null")) {
                if (!name.endsWith(CRASH_SUFFIX)) continue
                candidates += Candidate("$root/$name", packageName, CrashSource.HOST_PRIVATE)
            }
        }
    }

    private fun readBytes(path: String): ByteArray? {
        val file = File(path)
        if (file.isFile) {
            val length = runCatching { file.length() }.getOrDefault(-1L)
            if (length in 0L..MAX_RECORD.toLong()) {
                val bytes = runCatching { file.readBytes() }.getOrNull()
                if (bytes != null && bytes.size <= MAX_RECORD) return bytes
            }
        }
        val reader = pfdReader ?: return null
        val descriptor = runCatching { reader(path) }.getOrNull() ?: return null
        return try {
            FileInputStream(descriptor.fileDescriptor).use { stream ->
                val buffer = ByteArray(MAX_RECORD)
                var total = 0
                while (total < buffer.size) {
                    val read = stream.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                if (total <= 0) null else buffer.copyOf(total)
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { descriptor.close() }
        }
    }

    private fun shellLines(reader: ShellReader, command: String): List<String> =
        reader.read(command)
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toList()
            .orEmpty()

    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    private fun addFailure(failures: MutableList<Failure>, path: String, reason: String) {
        if (failures.size < MAX_FAILURES) failures += Failure(path, reason)
    }

    private data class Candidate(
        val path: String,
        val packageName: String,
        val source: CrashSource,
    )

    companion object {
        private const val CRASH_SUFFIX = ".xcr"
        private const val MAX_RECORD = 256 * 1024
        private const val USER_TOKEN = "<user>"
        private const val EXTERNAL_ROOT = "/storage/emulated/$USER_TOKEN/Android/data"
        private const val EXTERNAL_DIR = ".crash"
        private const val PRIVATE_ROOT = "/data/data"
        private const val PRIVATE_FILES_DIR = "files"
        private const val PRIVATE_DIR = "xpatch-crash"
        private const val MAX_FAILURES = 20
    }
}
