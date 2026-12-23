package io.xpatch.ui.format

import androidx.compose.ui.text.TextStyle


internal fun readableSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format("%.1f GB", bytes / 1024.0 / 1024.0 / 1024.0)
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

internal fun formatTime(millis: Long): String {
    if (millis <= 0L) return ""
    return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(millis))
}

internal fun daysAgo(millis: Long, now: Long = System.currentTimeMillis()): Int {
    if (millis <= 0L) return 0
    return ((now - millis) / 86_400_000L).coerceAtLeast(0L).toInt()
}

internal fun formatDateTime(millis: Long): String {
    if (millis <= 0L) return ""
    return java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date(millis))
}

internal fun formatVersion(version: String): String {
    val trimmed = version.trim()
    if (trimmed.isBlank()) return ""
    return "v" + trimmed.trimStart('v', 'V')
}

internal fun formatIsoDate(iso: String): String {
    val trimmed = iso.trim()
    if (trimmed.isBlank()) return ""
    val utc = java.util.TimeZone.getTimeZone("UTC")
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX" to null,
        "yyyy-MM-dd'T'HH:mm:ssXXX" to null,
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'" to utc,
        "yyyy-MM-dd'T'HH:mm:ss'Z'" to utc,
        "yyyy-MM-dd'T'HH:mm:ss.SSS" to null,
        "yyyy-MM-dd'T'HH:mm:ss" to null,
        "yyyy-MM-dd HH:mm:ss" to null,
        "yyyy-MM-dd" to null,
    )
    for ((pattern, zone) in patterns) {
        val parsed = runCatching {
            val sdf = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
            if (zone != null) sdf.timeZone = zone
            sdf.isLenient = false
            sdf.parse(trimmed)
        }.getOrNull() ?: continue
        val text = formatTime(parsed.time)
        if (text.isNotBlank()) return text
    }
    return trimmed.take(10)
}

internal fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")
