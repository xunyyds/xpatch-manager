package io.xpatch.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32

object CrashCatalog {

    private const val ROOT_DIR = "crash"
    private const val OWN_DIR = "own"
    private const val HOST_DIR = "host"
    private const val XCR_SUFFIX = ".xcr"
    private const val TIME_PATTERN = "MM-dd HH:mm:ss"
    private const val MAX_RECORD_BYTES = 256 * 1024
    private val VALID_KINDS = setOf("java", "native", "anr", "exit", "startup")

    private val MILLIS_PREFIX = Regex("^(\\d{13})-")
    private val STAMP_PREFIX = Regex("^(\\d{8}-\\d{6}-\\d{3})-")

    data class Usage(
        val ownCount: Int,
        val ownBytes: Long,
        val hostCount: Int,
        val hostBytes: Long,
    ) {
        val count: Int get() = ownCount + hostCount
        val bytes: Long get() = ownBytes + hostBytes
        val empty: Boolean get() = count == 0
    }

    fun root(context: Context): File = File(context.noBackupFilesDir, ROOT_DIR)

    fun ownRoot(context: Context): File = File(root(context), OWN_DIR)

    fun hostRoot(context: Context): File = File(root(context), HOST_DIR)

    fun load(context: Context): List<CrashReport> {
        val autoRemoved = CrashStore.autoRemovedNames(context)
        return CrashStore.crashFiles(context)
            .map { file -> marked(read(file), file.name, autoRemoved) }
            .sortedByDescending { timeOf(it) }
    }

    private fun marked(report: CrashReport, name: String, autoRemoved: Set<String>): CrashReport =
        if (autoRemoved.contains(name)) report.copy(autoRemoved = true) else report

    fun read(file: File): CrashReport {
        val path = file.path
        if (file.length() > MAX_RECORD_BYTES) {
            return CrashReport(path, timeOfPath(path), "unreadable", "无法解析", emptyList(), "",
                false, "record too large")
        }
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrElse { error ->
            return CrashReport(path, timeOfPath(path), "unreadable", "无法读取", emptyList(), "",
                false, "读取失败：" + (error.message ?: "未知错误"))
        }
        if (!file.name.endsWith(XCR_SUFFIX)) {
            return CrashReport(path, timeOfPath(path), "text", "文本记录", emptyList(), text, true)
        }
        return parseXcr(text, path)
    }

    private fun parseXcr(text: String, path: String): CrashReport {
        val all = text.trimEnd('\n').split("\n")
        if (all.size < 3 || all[all.size - 1] != "XCR1-END") {
            return CrashReport(path, timeOfPath(path), "unreadable", "无法解析", emptyList(), "",
                false, "missing end marker")
        }
        val lengthLine = all[all.size - 2]
        val crcLine = all[all.size - 3]
        if (!lengthLine.startsWith("bytes=") || !crcLine.startsWith("crc32=")) {
            return CrashReport(path, timeOfPath(path), "unreadable", "无法解析", emptyList(), "",
                false, "bad footer")
        }
        val lines = all.subList(0, all.size - 3)
        val prefix = lines.joinToString("\n") + "\n"
        val prefixBytes = prefix.toByteArray(Charsets.UTF_8)
        val expectedLength = lengthLine.substringAfter("=").toLongOrNull()
        if (expectedLength == null || expectedLength != prefixBytes.size.toLong()) {
            return CrashReport(path, timeOfPath(path), "unreadable", "无法解析", emptyList(), "",
                false, "length mismatch")
        }
        val checksum = CRC32()
        checksum.update(prefixBytes)
        val expectedCrc = crcLine.substringAfter("=").toLongOrNull(16)
        if (expectedCrc == null || expectedCrc != checksum.value) {
            return CrashReport(path, timeOfPath(path), "unreadable", "无法解析", emptyList(), "",
                false, "crc mismatch")
        }
        if (lines.isEmpty() || !lines[0].startsWith("XCR1 ")) {
            return CrashReport(path, timeOfPath(path), "unreadable", "无法解析", emptyList(), "",
                false, "bad magic")
        }
        val kind = lines[0].substring(5).trim()
        if (kind !in VALID_KINDS) {
            return CrashReport(path, timeOfPath(path), "unreadable", "无法解析", emptyList(), "",
                false, "unknown kind")
        }
        val values = LinkedHashMap<String, String>()
        var index = 1
        while (index < lines.size && lines[index] != "---") {
            val line = lines[index]
            val eq = line.indexOf('=')
            if (eq > 0) values[line.substring(0, eq)] = line.substring(eq + 1)
            index++
        }
        if (index >= lines.size) {
            return CrashReport(path, timeOfPath(path), "unreadable", "无法解析", emptyList(), "",
                false, "missing separator")
        }
        val body = lines.subList(index + 1, lines.size).joinToString("\n")
        val time = values["time"]?.toLongOrNull() ?: timeOfPath(path)
        return CrashReport(
            path = path,
            timeMillis = time,
            kind = kind,
            title = titleOf(kind, values),
            fields = values.map { CrashField(fieldLabel(it.key), it.value) },
            body = body,
            readable = true,
        )
    }

    private fun titleOf(kind: String, values: Map<String, String>): String = when (kind) {
        "java" -> "Java 未捕获异常 · " +
            (values["exception"]?.substringAfterLast('.') ?: "Throwable")
        "native" -> "native 信号崩溃 · " + signalName(values["signal"]?.toLongOrNull() ?: 0L)
        "anr" -> "ANR · 主线程无响应"
        "exit" -> "进程退出 · " + reasonName(values["reason"]?.toIntOrNull() ?: 0)
        "startup" -> "启动期崩溃 · " + (values["lastStage"] ?: "未知阶段")
        else -> kindName(kind)
    }

    fun kindName(kind: String): String = when (kind) {
        "java" -> "Java 未捕获异常"
        "native" -> "native 信号崩溃"
        "anr" -> "ANR"
        "exit" -> "进程退出"
        "startup" -> "启动期崩溃"
        "text" -> "文本记录"
        else -> "无法解析"
    }

    private fun fieldLabel(key: String): String = when (key) {
        "time" -> "时间"
        "pid" -> "PID"
        "tid" -> "TID"
        "process" -> "进程"
        "thread" -> "线程"
        "sdk" -> "SDK"
        "abi" -> "ABI"
        "exception" -> "异常"
        "message" -> "消息"
        "signal" -> "信号"
        "sigcode" -> "信号码"
        "fault" -> "故障地址"
        "pc" -> "PC"
        "sp" -> "SP"
        "fp" -> "FP"
        "lr" -> "LR"
        "elapsedMs" -> "阻塞时长(ms)"
        "reason" -> "退出原因"
        "description" -> "描述"
        "importance" -> "重要性"
        "timestamp" -> "时间戳"
        "lastStage" -> "最后阶段"
        "sinceMs" -> "启动已持续(ms)"
        else -> key
    }

    fun timeOf(report: CrashReport): Long =
        if (report.timeMillis > 0L) report.timeMillis else timeOfPath(report.path)

    fun timeOfPath(path: String): Long {
        val name = path.replace('\\', '/').substringAfterLast('/')
        MILLIS_PREFIX.find(name)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let { return it }
        STAMP_PREFIX.find(name)?.groupValues?.getOrNull(1)?.let { stamp ->
            runCatching { SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).parse(stamp)?.time }
                .getOrNull()?.let { return it }
        }
        return runCatching { File(path).lastModified() }.getOrDefault(0L)
    }

    fun timeText(millis: Long): String = if (millis <= 0L) {
        "时间未知"
    } else {
        SimpleDateFormat(TIME_PATTERN, Locale.US).format(Date(millis))
    }

    fun hostPackageOf(path: String): String? {
        val marker = "/" + ROOT_DIR + "/" + HOST_DIR + "/"
        val normalized = path.replace('\\', '/')
        val index = normalized.indexOf(marker)
        if (index < 0) return null
        return normalized.substring(index + marker.length).substringBefore('/').takeIf { it.isNotBlank() }
    }

    fun isOwn(path: String): Boolean = hostPackageOf(path) == null

    fun usage(context: Context): Usage {
        var ownCount = 0
        var ownBytes = 0L
        var hostCount = 0
        var hostBytes = 0L
        CrashStore.crashFiles(context).forEach { file ->
            val size = runCatching { file.length() }.getOrDefault(0L)
            if (isOwn(file.path)) {
                ownCount++
                ownBytes += size
            } else {
                hostCount++
                hostBytes += size
            }
        }
        return Usage(ownCount, ownBytes, hostCount, hostBytes)
    }

    fun signalName(signal: Long): String = when (signal) {
        4L -> "SIGILL"
        5L -> "SIGTRAP"
        6L -> "SIGABRT"
        7L -> "SIGBUS"
        8L -> "SIGFPE"
        11L -> "SIGSEGV"
        16L -> "SIGSTKFLT"
        31L -> "SIGSYS"
        else -> "SIG" + signal
    }

    fun reasonName(reason: Int): String = when (reason) {
        1 -> "EXIT_SELF"
        2 -> "SIGNALED"
        3 -> "LOW_MEMORY"
        4 -> "CRASH"
        5 -> "CRASH_NATIVE"
        6 -> "ANR"
        7 -> "INITIALIZATION_FAILURE"
        8 -> "PERMISSION_CHANGE"
        9 -> "EXCESSIVE_RESOURCE_USAGE"
        10 -> "USER_REQUESTED"
        11 -> "USER_STOPPED"
        12 -> "DEPENDENT_DIED"
        13 -> "OTHER"
        14 -> "FREEZER"
        15 -> "PACKAGE_STATE_CHANGE"
        16 -> "PACKAGE_UPDATED"
        else -> "REASON_" + reason
    }

    fun hex(value: Long): String = "0x" + java.lang.Long.toHexString(value)
}
