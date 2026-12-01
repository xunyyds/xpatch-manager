package io.xpatch.patch

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

object InstallHelper {

    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        val intent = Intent(
            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            android.net.Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun signatureMatches(context: Context, packageName: String, certDer: ByteArray? = null): Boolean? {
        val installed = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
        }.getOrNull() ?: return null

        val installedSignatures = installed.signatures ?: return null
        if (installedSignatures.isEmpty()) return null

        val ours = certDer ?: return null

        val oursDigest = MessageDigest.getInstance("SHA-256").digest(ours)
        return installedSignatures.any { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                .contentEquals(oursDigest)
        }
    }

    fun installWithPreferred(
        context: Context,
        apk: File,
        preferredPackage: String?,
    ): InstallLaunch {
        if (preferredPackage.isNullOrBlank()) {
            return if (openWith(context, apk)) InstallLaunch.LAUNCHED else InstallLaunch.NO_INSTALLER
        }
        val component = resolveInstallerActivity(context, preferredPackage)
            ?: return if (openWith(context, apk)) InstallLaunch.LAUNCHED_FALLBACK else InstallLaunch.NO_INSTALLER
        val uri = FileProvider.getUriForFile(context, "io.xpatch.files", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME)
            .setComponent(component)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK,
            )
        return runCatching { context.startActivity(intent) }.fold(
            onSuccess = { InstallLaunch.LAUNCHED },
            onFailure = {
                if (openWith(context, apk)) InstallLaunch.LAUNCHED_FALLBACK else InstallLaunch.NO_INSTALLER
            },
        )
    }

    fun resolveInstallerActivity(context: Context, packageName: String): ComponentName? {
        if (packageName.isBlank() || packageName == context.packageName) return null
        val probe = Intent(Intent.ACTION_VIEW)
            .setDataAndType(android.net.Uri.parse("file:///dummy.apk"), APK_MIME)
            .setPackage(packageName)
        return runCatching {
            context.packageManager.queryIntentActivities(probe, 0)
                .firstOrNull()
                ?.activityInfo
                ?.let { ComponentName(it.packageName, it.name) }
        }.getOrNull()
    }

    fun listInstallers(context: Context): List<InstallerOption> {
        val probe = Intent(Intent.ACTION_VIEW)
            .setDataAndType(android.net.Uri.parse("file:///dummy.apk"), APK_MIME)
        val activities = runCatching {
            context.packageManager.queryIntentActivities(probe, 0)
        }.getOrDefault(emptyList())

        val result = LinkedHashMap<String, InstallerOption>()
        activities.forEach { resolved ->
            val info = resolved.activityInfo ?: return@forEach
            val pkg = info.packageName ?: return@forEach
            if (pkg == context.packageName) return@forEach
            val system = runCatching {
                context.packageManager.getApplicationInfo(pkg, 0)
                    .flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0
            }.getOrDefault(false)
            val label = runCatching { resolved.loadLabel(context.packageManager).toString() }
                .getOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: pkg
            val previous = result[pkg]
            if (previous == null || (!previous.isSystemInstaller && system)) {
                result[pkg] = InstallerOption(pkg, label, system)
            }
        }
        return result.values.sortedWith(
            compareByDescending<InstallerOption> { it.isSystemInstaller }
                .thenBy { it.label.lowercase() },
        )
    }

    fun installerLabel(context: Context, packageName: String): String {
        if (packageName.isBlank()) return "系统默认"
        return runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName
    }

    fun openWith(context: Context, apk: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "io.xpatch.files", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK,
            )
        return runCatching {
            context.startActivity(
                Intent.createChooser(intent, "选择打开方式")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
    }

    fun shareApk(context: Context, apk: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "io.xpatch.files", apk)
        val intent = Intent(Intent.ACTION_SEND)
            .setType(APK_MIME)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK,
            )
        return runCatching {
            context.startActivity(
                Intent.createChooser(intent, "分享安装包")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
    }

    fun uninstallIntent(packageName: String): Intent =
        Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:$packageName"))
            .putExtra(Intent.EXTRA_RETURN_RESULT, true)

    fun openDocument(context: Context, uri: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(android.net.Uri.parse(uri), APK_MIME)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK,
            )
        return runCatching {
            context.startActivity(
                Intent.createChooser(intent, "打开方式").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
    }

    fun hasInstaller(context: Context): Boolean {
        val probe = Intent(Intent.ACTION_VIEW)
            .setDataAndType(android.net.Uri.parse("file:///dummy.apk"), APK_MIME)
        return resolveInstaller(context, probe) != null
    }

    private fun resolveInstaller(context: Context, intent: Intent): ComponentName? {
        val candidates = context.packageManager
            .queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val match = candidates.firstOrNull { activity ->
            activity.activityInfo.packageName.contains("packageinstaller", true) ||
                activity.activityInfo.name.contains("PackageInstaller", true) ||
                activity.activityInfo.packageName.contains("installer", true)
        } ?: candidates.firstOrNull()
        val info = match?.activityInfo ?: return null
        return ComponentName(info.packageName, info.name)
    }

    private const val APK_MIME = "application/vnd.android.package-archive"
}

data class InstallerOption(
    val packageName: String,
    val label: String,
    val isSystemInstaller: Boolean,
)

enum class InstallLaunch {
    LAUNCHED,
    LAUNCHED_FALLBACK,
    NO_INSTALLER,
}
