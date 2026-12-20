package io.xpatch.data

data class CrashField(
    val label: String,
    val value: String,
)

data class CrashReport(
    val path: String,
    val timeMillis: Long,
    val kind: String,
    val title: String,
    val fields: List<CrashField>,
    val body: String,
    val readable: Boolean,
    val error: String = "",
    val autoRemoved: Boolean = false,
)
