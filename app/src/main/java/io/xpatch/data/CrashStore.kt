package io.xpatch.data

import android.content.Context
import android.os.Build
import io.xpatch.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashStore {

    private const val CRASH_DIR = "crash"
    private const val OWN_DIR = "own"
    private const val HOST_DIR = "host"
    private const val LEGACY_EVENTS_DIR = "events"
    private const val AUTO_REMOVED_FILE = "auto-removed.txt"

    private const val KEEP_OWN = 20

    private val LOCK = Any()

    private fun crashDir(context: Context): File = File(context.noBackupFilesDir, CRASH_DIR)

    private fun ownDir(context: Context): File = File(crashDir(context), OWN_DIR)

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { record(appContext, thread, throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun migrateLegacy(context: Context) {
        synchronized(LOCK) {
            runCatching { File(context.filesDir, LEGACY_EVENTS_DIR).deleteRecursively() }
            runCatching { File(context.filesDir, CRASH_DIR).deleteRecursively() }
            runCatching { ownDir(context).mkdirs() }
            runCatching { File(crashDir(context), HOST_DIR).mkdirs() }
        }
    }

    fun lastCrashFile(context: Context): File? = synchronized(LOCK) {
        ownDir(context).listFiles { file -> file.isFile }?.sortedBy { it.name }?.firstOrNull()
    }

    fun lastCrashSummary(context: Context): String? = synchronized(LOCK) {
        val file = lastCrashFile(context) ?: return@synchronized null
        runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun snapshot(context: Context): List<File> = synchronized(LOCK) {
        val dir = crashDir(context)
        dir.listFiles { file -> file.isFile }?.sortedBy { it.name } ?: emptyList()
    }

    fun crashFiles(context: Context): List<File> = synchronized(LOCK) {
        val out = ArrayList<File>()
        listFilesRecursive(ownDir(context), out)
        listFilesRecursive(File(crashDir(context), HOST_DIR), out)
        out.filter { it.name.endsWith(".xcr") || it.name.endsWith(".txt") }
            .sortedBy { it.name }
    }

    fun restore(context: Context, entries: Map<String, ByteArray>): Int = synchronized(LOCK) {
        val dir = crashDir(context).apply {
            deleteRecursively()
            mkdirs()
        }
        var restored = 0
        entries.forEach { (name, bytes) ->
            if (name.isBlank()) return@forEach
            val parts = name.replace('\\', '/').split('/').filter { it.isNotBlank() }
            if (parts.isEmpty() || parts.any { it == ".." }) return@forEach
            val target = parts.fold(dir) { parent, part -> File(parent, part) }
            if (runCatching { target.apply { parentFile?.mkdirs() }.writeBytes(bytes) }.isSuccess) restored++
        }
        restored
    }

    fun markAutoRemoved(context: Context, recordName: String): Boolean = synchronized(LOCK) {
        val name = recordName.trim().substringAfterLast('/')
        if (name.isEmpty()) return@synchronized false
        runCatching {
            val dir = crashDir(context).apply { mkdirs() }
            val file = File(dir, AUTO_REMOVED_FILE)
            val existing = if (file.isFile) file.readLines(Charsets.UTF_8) else emptyList()
            if (existing.any { it.trim() == name }) return@synchronized true
            file.appendText(name + "\n", Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }

    fun autoRemovedNames(context: Context): Set<String> = synchronized(LOCK) {
        runCatching {
            File(crashDir(context), AUTO_REMOVED_FILE)
                .readLines(Charsets.UTF_8)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        }.getOrDefault(emptySet())
    }

    fun clear(context: Context) {
        synchronized(LOCK) {
            runCatching { crashDir(context).deleteRecursively() }
        }
    }

    private fun listFilesRecursive(dir: File, out: MutableList<File>) {
        val files = dir.listFiles() ?: return
        files.forEach { file ->
            if (file.isDirectory) listFilesRecursive(file, out)
            else if (file.isFile) out += file
        }
    }

    private fun record(context: Context, thread: Thread, throwable: Throwable) {
        synchronized(LOCK) {
            val dir = ownDir(context).apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
            val file = File(dir, stamp + "-jvm.txt")
            val trace = StringWriter()
                .also { throwable.printStackTrace(PrintWriter(it)) }
                .toString()
            file.writeText(
                buildString {
                    appendLine("时间: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date()))
                    appendLine("线程: " + thread.name)
                    appendLine("版本: " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")")
                    appendLine("设备: " + Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE)
                    appendLine()
                    append(trace)
                },
            )
            trimOwn(dir)
        }
    }

    private fun trimOwn(dir: File) {
        val files = dir.listFiles { file -> file.isFile } ?: return
        files.sortedByDescending { it.name }
            .drop(KEEP_OWN - 1)
            .forEach { it.delete() }
    }
}
