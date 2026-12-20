package io.xpatch.data

import android.content.Context
import android.os.Build
import io.xpatch.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object CrashExporter {

    private const val EXPORT_DIR = "crash-export"
    private const val MANIFEST = "manifest.json"
    private const val FORMAT = "xpatch-crash-export"
    private const val VERSION = 2

    fun exportDir(context: Context): File = File(context.cacheDir, EXPORT_DIR)

    fun build(context: Context, reports: List<CrashReport>, fileName: String): File {
        val dir = exportDir(context).apply { mkdirs() }
        dir.listFiles { file -> file.isFile }?.forEach { runCatching { it.delete() } }
        val target = File(dir, fileName.substringAfterLast('/'))
        val records = JSONArray()
        val used = HashSet<String>()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(target))).use { zip ->
            reports.forEach { report ->
                val name = uniqueName(relativeName(context, report.path), used)
                val bytes = runCatching { File(report.path).readBytes() }.getOrNull()
                putEntry(zip, name, bytes ?: ByteArray(0))
                records.put(recordJson(report, name, bytes != null))
            }
            putEntry(zip, MANIFEST, manifestJson(records).toByteArray(Charsets.UTF_8))
        }
        return target
    }

    fun relativeName(context: Context, path: String): String {
        val rootPath = CrashCatalog.root(context).path.replace('\\', '/') + "/"
        val normalized = path.replace('\\', '/')
        val relative = if (normalized.startsWith(rootPath)) {
            normalized.removePrefix(rootPath)
        } else {
            normalized.substringAfterLast('/')
        }
        return relative.split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .joinToString("/")
            .ifEmpty { "record" }
    }

    private fun uniqueName(name: String, used: MutableSet<String>): String {
        if (used.add(name)) return name
        var index = 1
        while (true) {
            val candidate = name + "-" + index
            if (used.add(candidate)) return candidate
            index++
        }
    }

    private fun putEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun recordJson(report: CrashReport, name: String, readable: Boolean): JSONObject {
        val obj = JSONObject()
        obj.put("file", name)
        obj.put("timeMillis", CrashCatalog.timeOf(report))
        obj.put("source", if (CrashCatalog.isOwn(report.path)) "manager" else "host")
        CrashCatalog.hostPackageOf(report.path)?.let { obj.put("package", it) }
        obj.put("kind", report.kind)
        obj.put("corrupt", !readable || !report.readable)
        if (!report.readable) {
            obj.put("reason", report.error)
        }
        return obj
    }

    private fun manifestJson(records: JSONArray): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("createdAtMillis", System.currentTimeMillis())
        root.put("recordCount", records.length())
        root.put("managerVersion", BuildConfig.VERSION_NAME)
        root.put("androidRelease", Build.VERSION.RELEASE)
        root.put("sdkInt", Build.VERSION.SDK_INT)
        root.put("device", Build.MANUFACTURER + " " + Build.MODEL)
        root.put("records", records)
        return root.toString(2)
    }
}
