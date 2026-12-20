package io.xpatch.data
import android.content.Context
import io.xpatch.patch.InstallHelper
import io.xpatch.patch.PatchLog
enum class HookCore(val label: String, val index: Int) {
    XPLANT("LSPlant", 0),
    NOINLINE("LSPlant NoInline", 1),
    PINE("Pine", 2),
}

enum class ThemeColor(
    val key: String,
    val label: String,
    val seed: Long,
) {
    GREEN("green", "绿色", 0xFF4CAF50),
    TEAL("teal", "青色", 0xFF009688),
    BLUE("blue", "蓝色", 0xFF2196F3),
    INDIGO("indigo", "靛蓝色", 0xFF3F51B5),
    VIOLET("violet", "紫罗兰色", 0xFF6750A4),
    PINK("pink", "粉红色", 0xFFE91E63),
    YELLOW("yellow", "黄色", 0xFFFFEB3B),
    ORANGE("orange", "橙色", 0xFFFF9800),
    DEEP_ORANGE("deep_orange", "深橙色", 0xFFFF5722),
    ;

    companion object {
        fun of(key: String): ThemeColor = entries.firstOrNull { it.key == key } ?: GREEN

        fun seedOf(key: String): Long = of(key).seed
    }
}

enum class LiquidGlassLevel(val index: Int, val label: String) {
    STANDARD(0, "标准"),
    ENHANCED(1, "增强"),
    HIGH_TRANSPARENCY(2, "高透"),
    ;

    companion object {
        fun of(index: Int): LiquidGlassLevel =
            entries.firstOrNull { it.index == index } ?: ENHANCED
    }
}

enum class SoftwareSource(val key: String, val label: String) {
    AUTO("auto", "自动"),
    WANDOUJIA("wandoujia", "豌豆荚"),
    APPCHINA("appchina", "应用汇"),
    ;

    companion object {
        fun of(key: String): SoftwareSource = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

data class ManagerSettings(
    val themeMode: Int,
    val themeColor: ThemeColor = ThemeColor.GREEN,
    val customSeed: Long = 0L,
    val monet: Boolean = true,
    val paletteStyle: Int = SettingsStore.PALETTE_TONAL_SPOT,
    val oledDark: Boolean = false,
    val signatureBypassLevel: Int,
    val hookCore: HookCore,
    val showSystemApps: Boolean,
    val injectSignature: Boolean,
    val fileProvider: Boolean = false,
    val bottomBarStyle: Int = SettingsStore.BOTTOM_BAR_STANDARD,
    val liquidGlassLevel: LiquidGlassLevel = LiquidGlassLevel.ENHANCED,
    val exportTreeUri: String = "",
    val exportTreeLabel: String = "",
    val patchHistoryLimit: Int = SettingsStore.HISTORY_LIMIT_DEFAULT,
    val deleteArtifactOnRemove: Boolean = true,
    val skipArtifactDeletePrompt: Boolean = false,
    val onboardingDone: Boolean = false,
    val disclaimerAcceptedAt: Long = 0,
    val storageDeniedOnce: Boolean = false,
    val lastUpdateCheckAt: Long = 0,
    val updateCheckCache: String = "",
    val updateGoodSource: String = "",
    val receiveBeta: Boolean = false,
    val diagLogUnwritable: Boolean = false,
    val forceOverwrite: Boolean = false,
    val sigMode: String = SettingsStore.SIG_MODE_DEFAULT,
    val injectObfuscate: Boolean = false,
    val injectKeepCrashPermission: Boolean = false,
    val patchLogLevel: Int = SettingsStore.LOG_LEVEL_DEFAULT,
    val softwareSource: SoftwareSource = SoftwareSource.AUTO,
    val installUsers: Set<Int> = emptySet(),
    val filePickerMode: String = SettingsStore.PICKER_MODE_SYSTEM,
    val installerPackage: String = "",
    val languageCode: String = DEFAULT_LANGUAGE,
)

class SettingsStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    init {
        prefs.edit().remove("dynamic_color").remove("ui_style").apply()
    }

    fun load(): ManagerSettings = ManagerSettings(
        themeMode = prefs.getInt(KEY_THEME, THEME_SYSTEM).coerceIn(THEME_SYSTEM, THEME_DARK),
        themeColor = ThemeColor.of(prefs.getString(KEY_THEME_COLOR, "").orEmpty()),
        customSeed = prefs.getLong(KEY_CUSTOM_SEED, 0L),
        monet = prefs.getBoolean(KEY_MONET, true),
        paletteStyle = prefs.getInt(KEY_PALETTE_STYLE, PALETTE_TONAL_SPOT)
            .takeIf { style -> PALETTE_OPTIONS.any { it.first == style } } ?: PALETTE_TONAL_SPOT,
        oledDark = prefs.getBoolean(KEY_OLED_DARK, false),
        signatureBypassLevel = prefs.getInt(KEY_BYPASS_LEVEL, 3),
        hookCore = HookCore.entries.firstOrNull { it.index == prefs.getInt(KEY_HOOK_CORE, 0) }
            ?: HookCore.XPLANT,
        showSystemApps = prefs.getBoolean(KEY_SHOW_SYSTEM, false),
        injectSignature = prefs.getBoolean(KEY_INJECT_SIGNATURE, true),
        fileProvider = prefs.getBoolean(KEY_FILE_PROVIDER, false),
        bottomBarStyle = prefs.getInt(KEY_BOTTOM_BAR, SettingsStore.BOTTOM_BAR_STANDARD)
            .coerceIn(SettingsStore.BOTTOM_BAR_STANDARD, SettingsStore.BOTTOM_BAR_LIQUID),
        liquidGlassLevel = LiquidGlassLevel.of(
            prefs.getInt(KEY_LIQUID_GLASS, SettingsStore.LIQUID_GLASS_ENHANCED),
        ),
        exportTreeUri = prefs.getString(KEY_EXPORT_TREE, "").orEmpty(),
        exportTreeLabel = prefs.getString(KEY_EXPORT_LABEL, "").orEmpty(),
        patchHistoryLimit = prefs.getInt(KEY_HISTORY_LIMIT, HISTORY_LIMIT_DEFAULT)
            .coerceIn(HISTORY_LIMIT_MIN, HISTORY_LIMIT_MAX),
        deleteArtifactOnRemove = prefs.getBoolean(KEY_DELETE_ARTIFACT, true),
        skipArtifactDeletePrompt = prefs.getBoolean(KEY_SKIP_DELETE_PROMPT, false),
        onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
        disclaimerAcceptedAt = prefs.getLong(KEY_DISCLAIMER_AT, 0),
        storageDeniedOnce = prefs.getBoolean(KEY_STORAGE_DENIED, false),
        lastUpdateCheckAt = prefs.getLong(KEY_UPDATE_CHECK_AT, 0),
        updateCheckCache = prefs.getString(KEY_UPDATE_CACHE, "").orEmpty(),
        updateGoodSource = prefs.getString(KEY_UPDATE_SOURCE, "").orEmpty(),
        receiveBeta = prefs.getBoolean(KEY_RECEIVE_BETA, false),
        diagLogUnwritable = prefs.getBoolean(KEY_DIAG_LOG_UNWRITABLE, false),
        forceOverwrite = prefs.getBoolean(KEY_FORCE_OVERWRITE, false),
        sigMode = normalizedSigMode(prefs.getString(KEY_SIG_MODE, "").orEmpty()),
        injectObfuscate = prefs.getBoolean(KEY_INJECT_OBFUSCATE, false),
        injectKeepCrashPermission = prefs.getBoolean(KEY_INJECT_KEEP_CRASH_PERMISSION, false),
        patchLogLevel = PatchLog.normalize(prefs.getInt(KEY_LOG_LEVEL, LOG_LEVEL_DEFAULT)),
        softwareSource = SoftwareSource.of(prefs.getString(KEY_SOFTWARE_SOURCE, "").orEmpty()),
        installUsers = parseUsers(prefs.getString(KEY_INSTALL_USERS, "").orEmpty()),
        filePickerMode = normalizedPickerMode(prefs.getString(KEY_PICKER_MODE, "").orEmpty()),
        installerPackage = normalizedInstallerPackage(
            prefs.getString(KEY_INSTALLER_PACKAGE, "").orEmpty(),
        ),
        languageCode = prefs.getString(KEY_LANGUAGE, DEFAULT_LANGUAGE).orEmpty()
            .takeIf { it.isNotEmpty() } ?: DEFAULT_LANGUAGE,
    )

    private fun normalizedInstallerPackage(raw: String): String {
        val value = raw.trim()
        if (value.isEmpty()) return ""
        return if (InstallHelper.resolveInstallerActivity(appContext, value) != null) value else ""
    }

    fun setThemeMode(mode: Int) = prefs.edit().putInt(KEY_THEME, mode).apply()

    fun setThemeColor(color: ThemeColor) =
        prefs.edit().putString(KEY_THEME_COLOR, color.key).apply()

    fun setCustomSeed(seed: Long) =
        prefs.edit().putLong(KEY_CUSTOM_SEED, seed and 0xFFFFFFFFL).apply()

    fun setMonet(enabled: Boolean) = prefs.edit().putBoolean(KEY_MONET, enabled).apply()

    fun setPaletteStyle(style: Int) = prefs.edit().putInt(KEY_PALETTE_STYLE, style).apply()

    fun setOledDark(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_OLED_DARK, enabled).apply()

    fun setSignatureBypassLevel(level: Int) =
        prefs.edit().putInt(KEY_BYPASS_LEVEL, level).apply()

    fun setHookCore(core: HookCore) = prefs.edit().putInt(KEY_HOOK_CORE, core.index).apply()

    fun setShowSystemApps(show: Boolean) = prefs.edit().putBoolean(KEY_SHOW_SYSTEM, show).apply()

    fun setInjectSignature(inject: Boolean) =
        prefs.edit().putBoolean(KEY_INJECT_SIGNATURE, inject).apply()

    fun setFileProvider(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_FILE_PROVIDER, enabled).apply()

    fun setBottomBarStyle(style: Int) =
        prefs.edit().putInt(KEY_BOTTOM_BAR, style).apply()

    fun setLiquidGlassLevel(level: LiquidGlassLevel) =
        prefs.edit().putInt(KEY_LIQUID_GLASS, level.index).apply()

    fun setExportTree(uri: String, label: String) =
        prefs.edit().putString(KEY_EXPORT_TREE, uri).putString(KEY_EXPORT_LABEL, label).apply()

    fun clearExportTree() =
        prefs.edit().remove(KEY_EXPORT_TREE).remove(KEY_EXPORT_LABEL).apply()

    fun setPatchHistoryLimit(limit: Int) =
        prefs.edit().putInt(KEY_HISTORY_LIMIT, limit.coerceIn(HISTORY_LIMIT_MIN, HISTORY_LIMIT_MAX)).apply()

    fun setDeleteArtifactOnRemove(delete: Boolean) =
        prefs.edit().putBoolean(KEY_DELETE_ARTIFACT, delete).apply()

    fun setSkipArtifactDeletePrompt(skip: Boolean) =
        prefs.edit().putBoolean(KEY_SKIP_DELETE_PROMPT, skip).apply()

    fun setOnboardingDone(done: Boolean) =
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()

    fun setDisclaimerAcceptedAt(at: Long) =
        prefs.edit().putLong(KEY_DISCLAIMER_AT, at).apply()

    fun setStorageDeniedOnce(denied: Boolean) =
        prefs.edit().putBoolean(KEY_STORAGE_DENIED, denied).apply()

    fun setUpdateCheckCache(at: Long, json: String) =
        prefs.edit().putLong(KEY_UPDATE_CHECK_AT, at).putString(KEY_UPDATE_CACHE, json).apply()

    fun setUpdateGoodSource(prefix: String) =
        prefs.edit().putString(KEY_UPDATE_SOURCE, prefix).apply()

    fun setReceiveBeta(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_RECEIVE_BETA, enabled).apply()

    fun setDiagLogUnwritable(unwritable: Boolean) =
        prefs.edit().putBoolean(KEY_DIAG_LOG_UNWRITABLE, unwritable).apply()

    fun setForceOverwrite(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_FORCE_OVERWRITE, enabled).apply()

    fun setSigMode(mode: String) =
        prefs.edit().putString(KEY_SIG_MODE, normalizedSigMode(mode)).apply()

    fun setInjectObfuscate(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_INJECT_OBFUSCATE, enabled).apply()

    fun setInjectKeepCrashPermission(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_INJECT_KEEP_CRASH_PERMISSION, enabled).apply()

    fun setPatchLogLevel(level: Int) =
        prefs.edit().putInt(KEY_LOG_LEVEL, PatchLog.normalize(level)).apply()

    fun setSoftwareSource(source: SoftwareSource) =
        prefs.edit().putString(KEY_SOFTWARE_SOURCE, source.key).apply()

    fun setInstallUsers(users: Set<Int>) =
        prefs.edit().putString(KEY_INSTALL_USERS, users.sorted().joinToString(",")).apply()

    fun setFilePickerMode(mode: String) =
        prefs.edit().putString(KEY_PICKER_MODE, normalizedPickerMode(mode)).apply()

    fun setInstallerPackage(packageName: String) {
        val value = packageName.trim()
        val normalized = if (value.isEmpty() ||
            InstallHelper.resolveInstallerActivity(appContext, value) != null
        ) value else ""
        prefs.edit().putString(KEY_INSTALLER_PACKAGE, normalized).apply()
    }

    fun setLanguage(code: String) {
        prefs.edit().putString(KEY_LANGUAGE, code).apply()
    }

    fun pickerSort(): String = normalizedPickerSort(prefs.getString(KEY_PICKER_SORT, "").orEmpty())

    fun setPickerSort(id: String) =
        prefs.edit().putString(KEY_PICKER_SORT, normalizedPickerSort(id)).apply()

    fun pickerSortReversed(): Boolean = prefs.getBoolean(KEY_PICKER_SORT_REVERSED, false)

    fun setPickerSortReversed(reversed: Boolean) =
        prefs.edit().putBoolean(KEY_PICKER_SORT_REVERSED, reversed).apply()

    private fun parseUsers(raw: String): Set<Int> {
        if (raw.isBlank()) return emptySet()
        return raw.split(',').mapNotNull { it.trim().toIntOrNull() }.toSortedSet()
    }

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2
        const val HISTORY_LIMIT_DEFAULT = 50
        const val HISTORY_LIMIT_MIN = 1
        const val HISTORY_LIMIT_MAX = 500

        const val SIG_MODE_OFF = "off"
        const val SIG_MODE_JAVA = "java"
        const val SIG_MODE_JAVA_FILE = "java_file"
        const val SIG_MODE_DEEP = "deep"
        const val SIG_MODE_DEFAULT = SIG_MODE_JAVA

        val SIG_MODE_OPTIONS = listOf(
            SIG_MODE_OFF to "关闭",
            SIG_MODE_JAVA to "标准",
            SIG_MODE_JAVA_FILE to "增强",
            SIG_MODE_DEEP to "极致",
        )

        val SIG_MODES: List<String> = SIG_MODE_OPTIONS.map { it.first }

        fun sigModeLabel(mode: String): String =
            SIG_MODE_OPTIONS.firstOrNull { it.first == normalizedSigMode(mode) }?.second
                ?: SIG_MODE_OPTIONS.first { it.first == SIG_MODE_DEFAULT }.second

        const val PICKER_MODE_SYSTEM = "system"
        const val PICKER_MODE_BUILTIN = "builtin"

        fun normalizedPickerMode(raw: String): String =
            if (raw.trim().lowercase() == PICKER_MODE_BUILTIN) PICKER_MODE_BUILTIN
            else PICKER_MODE_SYSTEM

        const val PICKER_SORT_RECENT = "recent"
        const val PICKER_SORT_LETTER = "letter"
        const val PICKER_SORT_SIZE = "size"
        const val PICKER_SORT_DEFAULT = PICKER_SORT_RECENT

        fun normalizedPickerSort(raw: String): String =
            when (raw.trim().lowercase()) {
                PICKER_SORT_LETTER, PICKER_SORT_SIZE -> raw.trim().lowercase()
                else -> PICKER_SORT_DEFAULT
            }

        fun normalizedSigMode(raw: String): String {
            val value = raw.trim().lowercase()
            return if (value in SIG_MODES) value else SIG_MODE_DEFAULT
        }

        private const val KEY_THEME = "theme_mode"
        private const val KEY_THEME_COLOR = "theme_color"
        private const val KEY_CUSTOM_SEED = "theme_custom_seed"
        private const val KEY_MONET = "theme_monet"
        private const val KEY_PALETTE_STYLE = "theme_palette_style"
        private const val KEY_OLED_DARK = "oled_dark"
        private const val KEY_BYPASS_LEVEL = "bypass_level"
        private const val KEY_HOOK_CORE = "hook_core"
        private const val KEY_SHOW_SYSTEM = "show_system"
        private const val KEY_INJECT_SIGNATURE = "inject_signature"
        private const val KEY_FILE_PROVIDER = "file_provider"
        private const val KEY_BOTTOM_BAR = "bottom_bar_style"
        private const val KEY_LIQUID_GLASS = "liquid_glass_level"
        private const val KEY_EXPORT_TREE = "export_tree_uri"
        private const val KEY_EXPORT_LABEL = "export_tree_label"
        private const val KEY_HISTORY_LIMIT = "patch_history_limit"
        private const val KEY_DELETE_ARTIFACT = "patch_history_delete_artifact"
        private const val KEY_SKIP_DELETE_PROMPT = "patch_history_skip_delete_prompt"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_DISCLAIMER_AT = "disclaimer_accepted_at"
        private const val KEY_STORAGE_DENIED = "storage_denied_once"
        private const val KEY_UPDATE_CHECK_AT = "update_check_at"
        private const val KEY_UPDATE_CACHE = "update_check_cache"
        private const val KEY_UPDATE_SOURCE = "update_good_source"
        private const val KEY_RECEIVE_BETA = "receive_beta"
        private const val KEY_DIAG_LOG_UNWRITABLE = "diag_log_unwritable"
        private const val KEY_FORCE_OVERWRITE = "force_overwrite"
        private const val KEY_SIG_MODE = "sig_mode"
        const val KEY_LANGUAGE = "language"

        private const val KEY_INJECT_OBFUSCATE = "inject_obfuscate"
        private const val KEY_INJECT_KEEP_CRASH_PERMISSION = "inject_keep_crash_permission"
        private const val KEY_LOG_LEVEL = "patch_log_level"
        private const val KEY_SOFTWARE_SOURCE = "software_source"
        private const val KEY_INSTALL_USERS = "install_users"
        private const val KEY_PICKER_MODE = "file_picker_mode"
        private const val KEY_INSTALLER_PACKAGE = "installer_package"
        private const val KEY_PICKER_SORT = "picker_sort_id"
        private const val KEY_PICKER_SORT_REVERSED = "picker_sort_reversed"
        const val LOG_LEVEL_DEFAULT = PatchLog.LEVEL_NORMAL
        const val DEFAULT_LANGUAGE = "zh"
        const val BOTTOM_BAR_STANDARD = 0
        const val BOTTOM_BAR_LIQUID = 1
        const val LIQUID_GLASS_STANDARD = 0
        const val LIQUID_GLASS_ENHANCED = 1
        const val LIQUID_GLASS_HIGH_TRANSPARENCY = 2

        const val PALETTE_TONAL_SPOT = 0
        const val PALETTE_VIBRANT = 1
        const val PALETTE_EXPRESSIVE = 2
        const val PALETTE_NEUTRAL = 3
        const val PALETTE_FIDELITY = 4
        const val PALETTE_RAINBOW = 5
        const val PALETTE_FRUIT_SALAD = 6
        const val PALETTE_MONOCHROME = 7
        const val PALETTE_CONTENT = 8

        val PALETTE_OPTIONS: List<Pair<Int, String>> = listOf(
            PALETTE_TONAL_SPOT to "标准",
            PALETTE_VIBRANT to "鲜明",
            PALETTE_EXPRESSIVE to "表现",
            PALETTE_NEUTRAL to "中性",
            PALETTE_FIDELITY to "原色",
            PALETTE_RAINBOW to "彩虹",
            PALETTE_FRUIT_SALAD to "果趣",
            PALETTE_MONOCHROME to "单色",
            PALETTE_CONTENT to "内容",
        )

        fun paletteLabel(index: Int): String =
            PALETTE_OPTIONS.firstOrNull { it.first == index }?.second ?: PALETTE_OPTIONS[0].second
    }
}
