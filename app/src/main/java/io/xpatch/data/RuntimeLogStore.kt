package io.xpatch.data

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import io.xpatch.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AccessDeniedException
import java.nio.file.DirectoryIteratorException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RuntimeLogStore(
    val userId: Int = UserDirectory.currentUserId(),
    pfdReader: ((String) -> ParcelFileDescriptor?)? = null,
    context: Context,
) {

    private val privilegedReader: ((String) -> ParcelFileDescriptor?)? = pfdReader

    private val appContext: Context = AppLanguage.localizedContext(context.applicationContext)

    private val accessChecker: () -> Boolean = { PermissionCenter.storageAccessGranted(appContext) }

    val isCurrentUser: Boolean get() = userId == UserDirectory.currentUserId()

    private val externalRoot: String
        get() = dataRoot().absolutePath

    enum class LogSourceKind {
        EXTERNAL,

        PRIVATE_FILES,
    }

    data class Entry(
        val id: String,
        val timeMillis: Long,
        val day: String,
        val timeText: String,
        val module: String,
        val target: String,
        val message: String,
        val detail: String,
        val sourcePath: String,
        val byteOffset: Int,
    ) {
        val framework: Boolean get() = module == FRAMEWORK_MODULE

        val hasDetail: Boolean get() = detail.isNotEmpty()

        val fullText: String
            get() {
                val stamp = if (timeMillis > 0L) {
                    SimpleDateFormat(STAMP_PATTERN, Locale.US).format(Date(timeMillis))
                } else {
                    day + "T" + timeText
                }
                return "[" + stamp + "] " + module + "@" + target + " " + message +
                    (if (hasDetail) "\n" + detail else "")
            }
    }

    data class Failure(val path: String, val reason: String)

    data class ClearResult(
        val deletedFiles: Int,
        val affectedApps: Int,
        val failed: List<Failure>,
    ) {
        val ok: Boolean get() = failed.isEmpty()
    }

    class FileCursor(
        val path: String,
        val target: String,
        val module: String,
        internal var cursor: Long,
        var viaShell: Boolean = false,
        val source: LogSourceKind = LogSourceKind.EXTERNAL,
        internal val totalBytes: Long = 0L,
    ) {
        internal var exhausted: Boolean = false
    }

    class LogCursor internal constructor(
        internal val files: List<FileCursor>,
        internal val failures: MutableList<Failure>,
        internal var shellReader: ShellReader? = null,
    ) {
        val fileCount: Int get() = files.size

        internal fun hasMore(): Boolean = files.any { !it.exhausted && it.cursor > 0L }

        internal fun pendingFileCount(): Int = files.count { !it.exhausted && it.cursor > 0L }
    }

    data class Page(
        val entries: List<Entry>,
        val cursor: LogCursor,
        val done: Boolean,
        val headTruncated: Boolean,
        val failures: List<Failure>,
        val readAtMillis: Long,
    )

    data class Snapshot(
        val entries: List<Entry>,
        val cursor: LogCursor,
        val done: Boolean,
        val headTruncated: Boolean,
        val failures: List<Failure>,
        val readAtMillis: Long,
        val sources: Set<LogSourceKind> = emptySet(),
    ) {
        val totalLoaded: Int get() = entries.size

        val loadedFiles: Int get() = entries.mapTo(HashSet<String>()) { it.sourcePath }.size

        val fileCount: Int get() = cursor.fileCount

        val pendingFiles: Int get() = cursor.pendingFileCount()

        val hasMore: Boolean get() = !done

        val hasPrivateDir: Boolean get() = LogSourceKind.PRIVATE_FILES in sources
    }

    fun interface FileReader {
        fun read(path: String, maxBytes: Int): String?
    }

    fun interface ShellReader {
        fun read(command: String): String?
    }

    fun hasAccess(): Boolean = accessChecker()

    fun openCursor(targets: Collection<String>): LogCursor {
        val failures = ArrayList<Failure>()
        val files = ArrayList<FileCursor>()
        collectLocalFiles(targets, files, failures)
        files.sortWith(compareByDescending<FileCursor> { it.path })
        return LogCursor(files, failures)
    }

    private fun collectLocalFiles(
        targets: Collection<String>,
        files: MutableList<FileCursor>,
        failures: MutableList<Failure>,
        fallback: MutableSet<String>? = null,
    ) {
        if (!isCurrentUser) {
            fallback?.addAll(targets)
            return
        }
        fun collect(target: String) {
            val start = files.size
            val issues = mutableListOf<Failure>()
            collectFiles(logRootFor(target), target, files, issues)
            if (issues.isNotEmpty() || (targets.isNotEmpty() && files.size == start)) {
                fallback?.add(target)
            }
            issues.forEach { addFailure(failures, it.path, it.reason) }
        }
        if (targets.isEmpty()) {
            childrenOf(dataRoot(), failures)?.forEach { appDir ->
                if (attributesOf(appDir, failures)?.isDirectory == true) collect(appDir.name)
            }
        } else {
            targets.distinct().forEach { collect(it) }
        }
    }

    suspend fun loadNextPage(
        cursor: LogCursor,
        pageBytes: Int = PAGE_BYTES,
    ): Page = withContext(Dispatchers.IO) {
        val pending = cursor.files.filter { !it.exhausted && it.cursor > 0L }
        val budget = if (pending.isEmpty()) 0 else {
            (pageBytes / pending.size).coerceAtLeast(MIN_SLICE_BYTES)
        }
        val entries = ArrayList<Entry>(budget / 128)
        var truncated = false

        val results = IoPool.map(pending) { file -> readSlice(file, budget) }
        for (result in results) {
            val file = result.item
            val slice = result.value
            if (!result.ok || slice == null || slice.bytesRead <= 0L) {
                file.exhausted = true
                val reason = result.error?.let { reasonOf(it) } ?: appContext.getString(R.string.runtime_log_read_failed)
                addFailure(cursor.failures, file.path, reason)
                continue
            }
            entries += slice.entries
            truncated = truncated || slice.headTruncated
            advance(file, slice)
        }

        Page(
            entries = entries,
            cursor = cursor,
            done = !cursor.hasMore(),
            headTruncated = truncated,
            failures = cursor.failures.toList(),
            readAtMillis = System.currentTimeMillis(),
        )
    }

    suspend fun loadFirstPage(targets: Collection<String>): Snapshot {
        val cursor = openCursor(targets)
        val page = loadNextPage(cursor)
        return Snapshot(
            entries = page.entries.sortedByDescending { it.timeMillis },
            cursor = page.cursor,
            done = page.done,
            headTruncated = page.headTruncated,
            failures = page.failures,
            readAtMillis = page.readAtMillis,
            sources = sourcesOf(cursor),
        )
    }

    suspend fun loadMore(current: Snapshot, pageBytes: Int = PAGE_BYTES): Snapshot {
        if (current.done) return current
        val shell = current.cursor.shellReader
        val page = if (shell != null) {
            withContext(Dispatchers.IO) {
                readNextShellPage(shell, current.cursor, pageBytes, fileReader = null)
            }
        } else {
            loadNextPage(current.cursor, pageBytes)
        }
        if (page.entries.isEmpty() && page.done) {
            return current.copy(
                done = true,
                headTruncated = current.headTruncated || page.headTruncated,
                failures = page.failures,
                readAtMillis = page.readAtMillis,
            )
        }
        val merged = ArrayList<Entry>(current.entries.size + page.entries.size)
        merged += current.entries
        merged += page.entries
        merged.sortWith(compareByDescending { it.timeMillis })
        return current.copy(
            entries = merged,
            done = page.done,
            headTruncated = current.headTruncated || page.headTruncated,
            failures = page.failures,
            readAtMillis = page.readAtMillis,
        )
    }

    private data class Slice(
        val entries: List<Entry>,
        val headTruncated: Boolean,
        val bytesRead: Long,
    )

    private fun advance(file: FileCursor, slice: Slice) {
        if (slice.bytesRead > 0L) file.cursor -= slice.bytesRead
        if (file.cursor <= 0L) {
            file.cursor = 0L
            file.exhausted = true
        } else if (slice.bytesRead <= 0L) {
            file.exhausted = true
        }
    }

    private fun readSlice(file: FileCursor, maxBytes: Int): Slice? {
        RandomAccessFile(file.path, "r").use { raf ->
            val end = file.cursor
            if (end <= 0L) return null
            val start = (end - maxBytes).coerceAtLeast(0L)
            val window = (end - start).toInt()
            if (window <= 0) return null
            val aligned = start == 0L || startsAtLineBoundary(raf, start)
            val bytes = readWindow(raf, start, end, window)
            if (bytes.isEmpty()) return null
            return sliceFromBytes(bytes, window, aligned, start, file)
        }
    }

    private fun readWindow(raf: RandomAccessFile, start: Long, end: Long, window: Int): ByteArray {
        val bytes = ByteArray(window)
        raf.seek(start)
        raf.readFully(bytes)
        val length = raf.length()
        if (length <= end) return bytes
        val extra = (length - end).coerceAtMost(TAIL_BYTES.toLong()).toInt()
        val tail = ByteArray(extra)
        raf.seek(end)
        val read = raf.read(tail)
        if (read <= 0) return bytes
        val next = tail.indexOf(NEWLINE)
        val cut = if (next >= 0) next + 1 else read
        return bytes + tail.copyOf(cut)
    }

    private fun sliceFromBytes(
        bytes: ByteArray,
        window: Int,
        aligned: Boolean,
        absoluteStart: Long,
        file: FileCursor,
    ): Slice {
        if (bytes.isEmpty()) return Slice(emptyList(), false, 0L)

        var base = 0
        if (!aligned) {
            val firstBreak = bytes.indexOf(NEWLINE)
            if (firstBreak < 0) return Slice(emptyList(), true, window.toLong())
            base = firstBreak + 1
        }

        var endIndex = bytes.size
        if (bytes[endIndex - 1] != NEWLINE) {
            val lastBreak = bytes.lastIndexOf(NEWLINE)
            endIndex = if (lastBreak < base) base else lastBreak + 1
        }
        if (endIndex <= base) return Slice(emptyList(), true, window.toLong())

        val parsed = parseBlock(
            bytes = bytes,
            base = base,
            end = endIndex,
            path = file.path,
            target = file.target,
            module = file.module,
            absoluteStart = absoluteStart,
            fileTag = file.totalBytes,
        )
        return Slice(parsed, false, (window - base).coerceAtLeast(0).toLong())
    }

    private fun startsAtLineBoundary(raf: RandomAccessFile, offset: Long): Boolean {
        if (offset <= 0L) return true
        raf.seek(offset - 1)
        return raf.read() == NEWLINE.toInt()
    }

    private fun startsAtLineBoundary(channel: FileChannel, offset: Long): Boolean {
        if (offset <= 0L) return true
        val probe = readFullyAt(channel, offset - 1, 1)
        return probe.isNotEmpty() && probe[0] == NEWLINE
    }

    private fun <T> withPfd(path: String, block: (FileChannel) -> T): T? {
        val opener = privilegedReader ?: return null
        val descriptor = runCatching { opener(path) }.getOrNull() ?: return null
        val stream = runCatching { FileInputStream(descriptor.fileDescriptor) }.getOrNull()
            ?: run {
                runCatching { descriptor.close() }
                return null
            }
        return try {
            block(stream.channel)
        } catch (error: Exception) {
            null
        } finally {
            runCatching { stream.close() }
            runCatching { descriptor.close() }
        }
    }

    private fun readFullyAt(channel: FileChannel, offset: Long, length: Int): ByteArray {
        if (length <= 0) return ByteArray(0)
        val buffer = ByteBuffer.allocate(length)
        var position = offset
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer, position)
            if (read <= 0) break
            position += read
        }
        val filled = buffer.position()
        if (filled <= 0) return ByteArray(0)
        val bytes = ByteArray(filled)
        buffer.flip()
        buffer.get(bytes)
        return bytes
    }

    private fun parseBlock(
        bytes: ByteArray,
        base: Int,
        end: Int,
        path: String,
        target: String,
        module: String,
        absoluteStart: Long,
        fileTag: Long,
    ): List<Entry> {
        val format = SimpleDateFormat(STAMP_PATTERN, Locale.US)
        format.isLenient = false
        val result = ArrayList<Entry>()
        val idPrefix = path + "#" + fileTag + "@"

        var lineStart = base
        var stamp: String? = null
        var offset = 0
        var message = ""
        val detail = StringBuilder()

        fun flush() {
            val header = stamp ?: return
            val parsed = runCatching { format.parse(header) }.getOrNull()
            result += Entry(
                id = idPrefix + offset,
                timeMillis = parsed?.time ?: 0L,
                day = header.take(10),
                timeText = header.substring(5, 10) + " " + header.substring(11, 19),
                module = module,
                target = target,
                message = message,
                detail = detail.toString(),
                sourcePath = path,
                byteOffset = offset,
            )
        }

        var cursor = base
        while (cursor < end) {
            if (bytes[cursor] == NEWLINE) {
                val line = String(bytes, lineStart, cursor - lineStart, Charsets.UTF_8)
                    .let { if (it.endsWith("\r")) it.dropLast(1) else it }
                val header = headerStamp(line)
                if (header != null) {
                    flush()
                    stamp = header
                    offset = (absoluteStart + lineStart).toInt()
                    message = line.substring(line.indexOf(']') + 1).trim()
                    detail.setLength(0)
                } else if (line.isNotEmpty() && stamp != null) {
                    if (detail.isNotEmpty()) detail.append('\n')
                    detail.append(line)
                }
                lineStart = cursor + 1
            }
            cursor++
        }
        flush()
        return result
    }

    suspend fun scanAll(
        targets: Collection<String>,
        chunkBytes: Int = SCAN_CHUNK_BYTES,
        onChunk: (List<Entry>) -> Unit,
    ): List<Failure> = withContext(Dispatchers.IO) {
        val failures = ArrayList<Failure>()
        val files = ArrayList<FileCursor>()
        val context = currentCoroutineContext()
        if (targets.isEmpty()) {
            childrenOf(dataRoot(), failures)?.forEach { appDir ->
                if (attributesOf(appDir, failures)?.isDirectory == true) {
                    collectFiles(File(appDir, LOG_DIR), appDir.name, files, failures)
                }
            }
        } else {
            targets.forEach { target -> collectFiles(logRootFor(target), target, files, failures) }
        }
        files.sortWith(compareByDescending<FileCursor> { it.path })
        files.forEach { file ->
            context.ensureActive()
            val cached = cachedEntriesOf(file)
            if (cached != null) {
                if (cached.isNotEmpty()) onChunk(cached)
                return@forEach
            }
            val scanned = ArrayList<Entry>()
            while (file.cursor > 0L) {
                context.ensureActive()
                val slice = runCatching { readSlice(file, chunkBytes) }.getOrElse { error ->
                    addFailure(failures, file.path, reasonOf(error))
                    null
                } ?: break
                if (slice.entries.isNotEmpty()) {
                    scanned += slice.entries
                    onChunk(slice.entries)
                }
                if (slice.bytesRead <= 0L) break
                file.cursor -= slice.bytesRead
            }
            cacheEntriesOf(file, scanned)
        }
        failures.toList()
    }

    private data class ScanCache(val size: Long, val modified: Long, val entries: List<Entry>)

    private val scanCache = LinkedHashMap<String, ScanCache>()
    private var scanCacheTotal = 0

    private fun cachedEntriesOf(file: FileCursor): List<Entry>? {
        val probe = File(file.path)
        val size = probe.length()
        val modified = probe.lastModified()
        synchronized(scanCache) {
            val cached = scanCache[file.path] ?: return null
            if (cached.size != size || cached.modified != modified) {
                scanCache.remove(file.path)
                scanCacheTotal -= cached.entries.size
                return null
            }
            file.cursor = 0L
            file.exhausted = true
            return cached.entries
        }
    }

    private fun cacheEntriesOf(file: FileCursor, entries: List<Entry>) {
        if (entries.isEmpty()) return
        val probe = File(file.path)
        synchronized(scanCache) {
            val previous = scanCache.put(file.path, ScanCache(probe.length(), probe.lastModified(), entries))
            scanCacheTotal += entries.size - (previous?.entries?.size ?: 0)
            while (scanCacheTotal > MAX_SCAN_CACHE_ENTRIES && scanCache.isNotEmpty()) {
                val oldest = scanCache.entries.iterator()
                scanCacheTotal -= oldest.next().value.entries.size
                oldest.remove()
            }
        }
    }

    private fun collectFiles(
        dir: File,
        target: String,
        files: MutableList<FileCursor>,
        failures: MutableCollection<Failure>,
    ) {
        val root = attributesOf(dir, failures) ?: return
        if (!root.isDirectory) {
            addFailure(failures, dir.absolutePath, appContext.getString(R.string.runtime_log_list_dir_failed))
            return
        }
        childrenOf(dir, failures)?.forEach { moduleDir ->
            if (attributesOf(moduleDir, failures)?.isDirectory != true) return@forEach
            val logs = childrenOf(moduleDir, failures) ?: return@forEach
            for (file in logs.sortedBy { it.name }) {
                if (!file.name.endsWith(LOG_SUFFIX)) continue
                val attributes = attributesOf(file, failures) ?: continue
                if (!attributes.isRegularFile) continue
                files += FileCursor(
                    path = file.absolutePath,
                    target = target,
                    module = moduleDir.name,
                    cursor = attributes.size(),
                    source = LogSourceKind.EXTERNAL,
                    totalBytes = attributes.size(),
                )
            }
        }
    }

    data class LogFileInfo(
        val path: String,
        val target: String,
        val module: String,
        val size: Long,
    )

    fun listLocalFiles(
        targets: Collection<String>,
    ): Pair<List<LogFileInfo>, List<Failure>> {
        val failures = ArrayList<Failure>()
        val files = ArrayList<FileCursor>()
        collectLocalFiles(targets, files, failures)
        val infos = files.mapNotNull { cursor ->
            val file = File(cursor.path)
            if (!file.isFile) null
            else LogFileInfo(
                path = cursor.path,
                target = cursor.target,
                module = cursor.module,
                size = file.length(),
            )
        }
        return infos to failures.toList()
    }

    fun listShellFiles(
        reader: ShellReader,
        targets: Collection<String>,
    ): List<LogFileInfo> {
        val files = ArrayList<FileCursor>()
        collectExternalShellFiles(reader, targets, files)
        collectPrivateShellFiles(reader, targets, files)
        return files.map {
            LogFileInfo(
                path = it.path,
                target = it.target,
                module = it.module,
                size = it.totalBytes,
            )
        }
    }

    suspend fun deleteViaShell(
        reader: ShellReader,
        paths: Collection<String>,
    ): ClearResult = withContext(Dispatchers.IO) {
        val failures = mutableListOf<Failure>()
        var deleted = 0
        val apps = HashSet<String>()
        paths.chunked(20).forEach { chunk ->
            val quoted = chunk.joinToString(" ") { "'" + it.replace("'", "'\\''") + "'" }
            val output = reader.read("rm -f $quoted && echo __ok__")
            if (output?.contains("__ok__") == true) {
                deleted += chunk.size
                chunk.forEach { path ->
                    val segments = path.split('/')
                    val pkg = segments.getOrNull(segments.indexOf("data") - 1)
                    if (pkg != null && pkg.contains('.')) apps += pkg
                }
            } else {
                chunk.forEach { addFailure(failures, it, appContext.getString(R.string.runtime_log_shell_delete_failed)) }
            }
        }
        ClearResult(deletedFiles = deleted, affectedApps = apps.size, failed = failures.toList())
    }

    suspend fun clearFiles(paths: Collection<String>): ClearResult = withContext(Dispatchers.IO) {
        val failures = mutableListOf<Failure>()
        val apps = HashSet<String>()
        var deletedFiles = 0
        val unique = paths.map { File(it).absolutePath }.toSet()
        unique.forEach { path ->
            val file = File(path)
            if (!file.isFile) return@forEach
            if (!deleteOrReport(file, failures)) return@forEach
            deletedFiles++
            val segments = file.absolutePath.split(File.separatorChar)
            val pkgIndex = segments.indexOfFirst { it.contains('.') && it != "Android" && it != "data" && it != "media" }
            if (pkgIndex >= 0) apps += segments[pkgIndex]
        }
        unique.map { File(it).parentFile }.filterNotNull().distinct().forEach { dir ->
            if (!dir.isDirectory || !dir.list().isNullOrEmpty()) return@forEach
            if (!deleteOrReport(dir, failures)) return@forEach
            val parent = dir.parentFile
            if (parent != null && parent.isDirectory && parent.list().isNullOrEmpty()) {
                deleteOrReport(parent, failures)
            }
        }
        ClearResult(
            deletedFiles = deletedFiles,
            affectedApps = apps.size,
            failed = failures.toList(),
        )
    }

    private fun deleteOrReport(file: File, failures: MutableList<Failure>): Boolean {
        val error = runCatching { Files.delete(file.toPath()) }.exceptionOrNull()
        if (error == null) return true
        addFailure(failures, file.absolutePath, reasonOf(error))
        return false
    }

    fun exportTo(entries: Iterable<Entry>, sink: (String) -> Unit) {
        entries.forEach { sink(it.fullText) }
    }

    suspend fun loadFirstPageMerged(
        reader: ShellReader,
        targets: Collection<String>,
        fileReader: FileReader? = null,
        pageBytes: Int = PAGE_BYTES,
    ): Snapshot? = withContext(Dispatchers.IO) {
        val failures = mutableListOf<Failure>()
        val files = mutableListOf<FileCursor>()
        val fallback = linkedSetOf<String>()
        collectLocalFiles(targets, files, failures, fallback)
        if (targets.isEmpty() && files.isEmpty()) {
            collectExternalShellFiles(reader, targets, files)
        } else if (fallback.isNotEmpty()) {
            collectExternalShellFiles(reader, fallback, files)
        }
        collectPrivateShellFiles(reader, targets, files)
        if (files.isEmpty() && failures.isEmpty()) return@withContext null
        val unique = files.distinctBy { it.path }.sortedByDescending { it.path }
        val cursor = LogCursor(unique, failures, shellReader = reader)
        val page = readNextShellPage(reader, cursor, pageBytes, fileReader)
        Snapshot(
            entries = page.entries.sortedByDescending { it.timeMillis },
            cursor = page.cursor,
            done = page.done,
            headTruncated = page.headTruncated,
            failures = page.failures,
            readAtMillis = page.readAtMillis,
            sources = sourcesOf(cursor),
        )
    }

    private fun collectExternalShellFiles(
        reader: ShellReader,
        targets: Collection<String>,
        files: MutableList<FileCursor>,
    ) {
        val roots = if (targets.isEmpty()) {
            shellLines(reader, "ls $externalRoot 2>/dev/null")
        } else {
            targets.toList()
        }
        for (target in roots) {
            val appLogs = "$externalRoot/$target/$LOG_DIR"
            for (module in shellLines(reader, "ls $appLogs 2>/dev/null")) {
                val moduleDir = "$appLogs/$module"
                for (name in shellLines(reader, "ls $moduleDir 2>/dev/null")) {
                    if (!name.endsWith(LOG_SUFFIX)) continue
                    val path = "$moduleDir/$name"
                    val size = shellSizeOf(reader, path) ?: continue
                    files += FileCursor(
                        path = path,
                        target = target,
                        module = module,
                        cursor = size,
                        viaShell = true,
                        source = LogSourceKind.EXTERNAL,
                        totalBytes = size,
                    )
                }
            }
        }
    }

    private fun collectPrivateShellFiles(
        reader: ShellReader,
        targets: Collection<String>,
        files: MutableList<FileCursor>,
    ) {
        for ((pkg, root) in privateRootsOf(reader, targets)) {
            for (module in shellLines(reader, "ls $root 2>/dev/null")) {
                val moduleDir = "$root/$module"
                for (name in shellLines(reader, "ls $moduleDir 2>/dev/null")) {
                    if (!name.endsWith(LOG_SUFFIX)) continue
                    val path = "$moduleDir/$name"
                    val size = shellSizeOf(reader, path) ?: continue
                    files += FileCursor(
                        path = path,
                        target = pkg,
                        module = module,
                        cursor = size,
                        viaShell = true,
                        source = LogSourceKind.PRIVATE_FILES,
                        totalBytes = size,
                    )
                }
            }
        }
    }

    private fun privateRootsOf(reader: ShellReader, targets: Collection<String>): List<Pair<String, String>> {
        val wanted = if (targets.isEmpty()) null else targets.toHashSet()
        return shellLines(reader, "ls -d $PRIVATE_DATA_ROOT/*/$PRIVATE_FILES_DIR/$PRIVATE_LOG_DIR 2>/dev/null")
            .mapNotNull { path ->
                val trimmed = path.trimEnd('/')
                val parts = trimmed.split('/')
                if (parts.size != 6) return@mapNotNull null
                if (parts[1] != "data" || parts[2] != "data") return@mapNotNull null
                if (parts[4] != PRIVATE_FILES_DIR || parts[5] != PRIVATE_LOG_DIR) return@mapNotNull null
                val pkg = parts[3]
                if (pkg.isEmpty()) return@mapNotNull null
                if (wanted != null && pkg !in wanted) return@mapNotNull null
                pkg to trimmed
            }
    }

    private fun readNextShellPage(
        reader: ShellReader,
        cursor: LogCursor,
        pageBytes: Int,
        fileReader: FileReader?,
    ): Page {
        val pending = cursor.files.filter { !it.exhausted && it.cursor > 0L }
        val budget = if (pending.isEmpty()) 0 else {
            (pageBytes / pending.size).coerceAtLeast(MIN_SLICE_BYTES)
        }
        val entries = ArrayList<Entry>(budget / 128)
        var truncated = false

        for (file in pending) {
            val result = runCatching {
                if (file.viaShell) {
                    readSliceViaShell(reader, fileReader, file, budget)
                } else {
                    try {
                        readSlice(file, budget)
                    } catch (error: IOException) {
                        val recovered = readSliceViaShell(reader, fileReader, file, budget)
                        if (recovered == null || recovered.bytesRead <= 0L) throw error
                        file.viaShell = true
                        recovered
                    }
                }
            }
            val slice = result.getOrNull()
            if (slice == null || slice.bytesRead <= 0L) {
                file.exhausted = true
                val error = result.exceptionOrNull()
                if (error is kotlinx.coroutines.CancellationException) throw error
                val reason = error?.let { reasonOf(it) } ?: appContext.getString(R.string.runtime_log_read_failed)
                addFailure(cursor.failures, file.path, reason)
                continue
            }
            if (file.viaShell && file.source == LogSourceKind.EXTERNAL) {
                val root = logRootFor(file.target).absolutePath
                val module = File(root, file.module).absolutePath
                cursor.failures.removeAll { it.path == root || it.path == module || it.path == file.path }
            }
            entries += slice.entries
            truncated = truncated || slice.headTruncated
            advance(file, slice)
        }

        return Page(
            entries = entries,
            cursor = cursor,
            done = !cursor.hasMore(),
            headTruncated = truncated,
            failures = cursor.failures.toList(),
            readAtMillis = System.currentTimeMillis(),
        )
    }

    private fun readSliceViaPfd(file: FileCursor, maxBytes: Int): Slice? {
        val end = file.cursor
        if (end <= 0L) return null
        val start = (end - maxBytes).coerceAtLeast(0L)
        val window = (end - start).toInt()
        if (window <= 0) return null
        return withPfd(file.path) { channel ->
            val extra = (channel.size() - end).coerceIn(0L, TAIL_BYTES.toLong()).toInt()
            val raw = readFullyAt(channel, start, window + extra)
            if (raw.isEmpty()) {
                Slice(entries = emptyList(), headTruncated = false, bytesRead = 0L)
            } else {
                val bytes = if (raw.size <= window || raw[window - 1] == NEWLINE) {
                    raw
                } else {
                    val next = (window until raw.size).firstOrNull { raw[it] == NEWLINE }
                    if (next == null) raw else raw.copyOf(next + 1)
                }
                sliceFromBytes(
                    bytes = bytes,
                    window = minOf(window, bytes.size),
                    aligned = startsAtLineBoundary(channel, start),
                    absoluteStart = start,
                    file = file,
                )
            }
        }
    }

    private fun readSliceViaShell(
        reader: ShellReader,
        fileReader: FileReader?,
        file: FileCursor,
        maxBytes: Int,
    ): Slice? {
        val end = file.cursor
        if (end <= 0L) return null

        readSliceViaPfd(file, maxBytes)?.let { return it }

        if (end == file.totalBytes && end <= maxBytes) {
            val content = fileReader?.read(file.path, end.toInt())
                ?: reader.read("cat ${shellQuote(file.path)} 2>/dev/null")
            if (!content.isNullOrEmpty()) {
                val bytes = content.toByteArray(Charsets.UTF_8)
                if (bytes.isNotEmpty()) {
                    return sliceFromBytes(bytes, bytes.size, true, 0L, file)
                        .copy(bytesRead = end)
                }
            }
        }

        val start = (end - maxBytes).coerceAtLeast(0L)
        val size = (end - start).toInt()
        if (size <= 0) return null

        if (start <= 0L) {
            val raw = readShellRange(reader, file.path, 0L, size) ?: return null
            val bytes = raw.toByteArray(Charsets.UTF_8)
            if (bytes.isEmpty()) return null
            return sliceFromBytes(bytes, bytes.size, true, 0L, file)
        }

        val raw = readShellRange(reader, file.path, start - 1, size + 1) ?: return null
        if (raw.isEmpty()) return null
        val aligned = raw[0] == '\n'
        val body = if (aligned) raw.substring(1) else raw
        val bytes = body.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return null
        return sliceFromBytes(
            bytes = bytes,
            window = bytes.size,
            aligned = aligned,
            absoluteStart = if (aligned) start else start - 1,
            file = file,
        )
    }

    private fun readShellRange(reader: ShellReader, path: String, offset: Long, length: Int): String? {
        if (length <= 0) return null
        val quoted = shellQuote(path)
        val first = (offset + 1L).coerceAtLeast(1L)
        return reader.read("tail -c +$first $quoted 2>/dev/null | head -c $length")
            ?.takeIf { it.isNotEmpty() }
    }

    private fun shellSizeOf(reader: ShellReader, path: String): Long? {
        val quoted = shellQuote(path)
        reader.read("wc -c $quoted 2>/dev/null")
            ?.trim()
            ?.split(WHITESPACE, limit = 2)
            ?.firstOrNull()
            ?.toLongOrNull()
            ?.takeIf { it >= 0L }
            ?.let { return it }
        return reader.read("stat -c %s $quoted 2>/dev/null")
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotEmpty() }
            ?.toLongOrNull()
            ?.takeIf { it >= 0L }
    }

    private fun shellLines(reader: ShellReader, command: String): List<String> =
        reader.read(command)
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toList()
            .orEmpty()

    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    private fun sourcesOf(cursor: LogCursor): Set<LogSourceKind> {
        if (cursor.files.isEmpty()) return emptySet()
        return cursor.files.mapTo(HashSet()) { it.source }
    }

    private fun dataRoot(): File =
        if (isCurrentUser) File(Environment.getExternalStorageDirectory(), "Android/data")
        else File("/storage/emulated/$userId/Android/data")

    private fun logRootFor(target: String): File = File(File(dataRoot(), target), LOG_DIR)

    private fun childrenOf(dir: File, failures: MutableCollection<Failure>): List<File>? =
        inspectLogPath(dir, failures, R.string.runtime_log_list_dir_failed) {
            Files.newDirectoryStream(dir.toPath()).use { paths -> paths.map { it.toFile() } }
        }

    private fun attributesOf(file: File, failures: MutableCollection<Failure>): BasicFileAttributes? =
        inspectLogPath(file, failures, R.string.runtime_log_attributes_failed) {
            Files.readAttributes(file.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        }

    private inline fun <T> inspectLogPath(
        file: File,
        failures: MutableCollection<Failure>,
        operation: Int,
        inspect: () -> T,
    ): T? {
        val error = try {
            return inspect()
        } catch (error: NoSuchFileException) {
            if (file.name == LOG_DIR || file.name.endsWith(LOG_SUFFIX)) return null
            error
        } catch (error: DirectoryIteratorException) {
            error.cause ?: error
        } catch (error: IOException) {
            error
        } catch (error: SecurityException) {
            error
        }
        val reason = when (error) {
            is AccessDeniedException, is SecurityException -> appContext.getString(R.string.runtime_log_access_denied)
            else -> appContext.getString(operation) + ": " + error.javaClass.simpleName + ": " + reasonOf(error)
        }
        addFailure(failures, file.absolutePath, reason)
        return null
    }

    private fun addFailure(failures: MutableCollection<Failure>, path: String, reason: String) {
        if (failures.size < MAX_FAILURES) failures += Failure(path, reason)
    }

    private fun reasonOf(error: Throwable): String =
        error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName

    private fun headerStamp(line: String): String? {
        if (!line.startsWith("[")) return null
        val close = line.indexOf(']')
        if (close < 2) return null
        val stamp = line.substring(1, close)
        if (stamp.length != STAMP_LENGTH) return null
        stamp.forEachIndexed { index, char ->
            val valid = when (index) {
                4, 7 -> char == '-'
                10 -> char == 'T'
                13, 16 -> char == ':'
                19 -> char == '.'
                else -> char.isDigit()
            }
            if (!valid) return null
        }
        return stamp
    }

    companion object {
        const val FRAMEWORK_MODULE = "_framework"

        const val PAGE_BYTES = 256 * 1024

        const val MIN_SLICE_BYTES = 8 * 1024

        const val SCAN_CHUNK_BYTES = 1024 * 1024

        private const val LOG_DIR = ".logs"
        private const val LOG_SUFFIX = ".log"

        private const val PRIVATE_DATA_ROOT = "/data/data"
        private const val PRIVATE_FILES_DIR = "files"

        private const val PRIVATE_LOG_DIR = "xpatch-logs"

        private val WHITESPACE = Regex("\\s+")

        private const val STAMP_PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSS"
        private const val STAMP_LENGTH = 23
        private const val MAX_FAILURES = 20
        private const val TAIL_BYTES = 8 * 1024
        private const val MAX_SCAN_CACHE_ENTRIES = 20_000
        private const val NEWLINE: Byte = 0x0A
    }
}
