package io.xpatch.data
import android.content.Context
import io.xpatch.R
import io.xpatch.patch.InstallHelper
import io.xpatch.patch.PatchLog
enum class HookCore(val label: String, val index: Int) {
    XPLANT("LSPlant", 0),
    NOINLINE("LSPlant NoInline", 1),
    PINE("Pine", 2),
}

enum class ThemeColor(
    val key: String,
    val labelRes: Int,
    val seed: Long,
) {
    DEFAULT("default", R.string.theme_color_default, 0xFF4A672D),
    PINK("pink", R.string.theme_color_pink, 0xFFB94073),
    RED("red", R.string.theme_color_red, 0xFFBA1A1A),
    ORANGE("orange", R.string.theme_color_orange, 0xFF944A00),
    AMBER("amber", R.string.theme_color_amber, 0xFF8C5300),
    YELLOW("yellow", R.string.theme_color_yellow, 0xFF795900),
    LIME("lime", R.string.theme_color_lime, 0xFF5E6400),
    GREEN("green", R.string.theme_color_green, 0xFF006D39),
    CYAN("cyan", R.string.theme_color_cyan, 0xFF006A64),
    TEAL("teal", R.string.theme_color_teal, 0xFF006874),
    LIGHT_BLUE("light_blue", R.string.theme_color_light_blue, 0xFF00639B),
    BLUE("blue", R.string.theme_color_blue, 0xFF335BBC),
    INDIGO("indigo", R.string.theme_color_indigo, 0xFF5355A9),
    PURPLE("purple", R.string.theme_color_purple, 0xFF6750A4),
    DEEP_PURPLE("deep_purple", R.string.theme_color_deep_purple, 0xFF7E42A4),
    BLUE_GREY("blue_grey", R.string.theme_color_blue_grey, 0xFF575D7E),
    BROWN("brown", R.string.theme_color_brown, 0xFF7D524A),
    GREY("grey", R.string.theme_color_grey, 0xFF5F6162),
    ;

    companion object {
        fun of(key: String): ThemeColor = entries.firstOrNull { it.key == key } ?: DEFAULT

        fun seedOf(key: String): Long = of(key).seed
    }
}

enum class ThemeColorSpec(val key: String, val labelRes: Int) {
    SPEC_2021("spec_2021", R.string.color_spec_2021),
    SPEC_2025("spec_2025", R.string.color_spec_2025),
    SPEC_2026("spec_2026", R.string.color_spec_2026),
    ;

    companion object {
        fun of(key: String): ThemeColorSpec = entries.firstOrNull { it.key == key } ?: SPEC_2025
    }
}

enum class LiquidGlassLevel(val index: Int, val labelRes: Int) {
    STANDARD(0, R.string.liquid_glass_standard),
    ENHANCED(1, R.string.liquid_glass_enhanced),
    HIGH_TRANSPARENCY(2, R.string.liquid_glass_high_transparency),
    ;

    companion object {
        fun of(index: Int): LiquidGlassLevel =
            entries.firstOrNull { it.index == index } ?: ENHANCED
    }
}

enum class ColorPickerStyle(val key: String, val labelRes: Int) {
    HSV("hsv", R.string.color_picker_style_hsv),
    OKHSV("okhsv", R.string.color_picker_style_okhsv),
    OKLAB("oklab", R.string.color_picker_style_oklab),
    OKLCH("oklch", R.string.color_picker_style_oklch),
    ;

    companion object {
        fun of(key: String): ColorPickerStyle = entries.firstOrNull { it.key == key } ?: HSV
    }
}

enum class PaletteStyle(val key: String, val labelRes: Int) {
    TONAL_SPOT("tonal_spot", R.string.palette_tonal_spot),
    NEUTRAL("neutral", R.string.palette_neutral),
    VIBRANT("vibrant", R.string.palette_vibrant),
    EXPRESSIVE("expressive", R.string.palette_expressive),
    RAINBOW("rainbow", R.string.palette_rainbow),
    FRUIT_SALAD("fruit_salad", R.string.palette_fruit_salad),
    MONOCHROME("monochrome", R.string.palette_monochrome),
    FIDELITY("fidelity", R.string.palette_fidelity),
    CONTENT("content", R.string.palette_content),
    CMF("cmf", R.string.palette_cmf),
    ;

    val supportedSpecs: List<ThemeColorSpec>
        get() = when (this) {
            TONAL_SPOT, NEUTRAL, VIBRANT, EXPRESSIVE ->
                listOf(ThemeColorSpec.SPEC_2021, ThemeColorSpec.SPEC_2025)
            CMF -> listOf(ThemeColorSpec.SPEC_2026)
            else -> listOf(ThemeColorSpec.SPEC_2021)
        }

    fun effectiveSpec(preferred: ThemeColorSpec): ThemeColorSpec =
        preferred.takeIf { it in supportedSpecs } ?: supportedSpecs.last()

    companion object {
        fun of(key: String): PaletteStyle = entries.firstOrNull { it.key == key } ?: TONAL_SPOT
    }
}

enum class SoftwareSource(val key: String, val labelRes: Int) {
    AUTO("auto", R.string.software_source_auto),
    WANDOUJIA("wandoujia", R.string.software_source_wandoujia),
    APPCHINA("appchina", R.string.software_source_appchina),
    ;

    companion object {
        fun of(key: String): SoftwareSource = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class LogFilterLevel(val index: Int, val labelRes: Int) {
    ALL(0, R.string.log_filter_level_all),
    DEBUG(1, R.string.log_filter_level_debug),
    INFO(2, R.string.log_filter_level_info),
    WARN(3, R.string.log_filter_level_warn),
    ERROR(4, R.string.log_filter_level_error),
    ;

    companion object {
        fun of(index: Int): LogFilterLevel = entries.firstOrNull { it.index == index } ?: ALL
    }
}

enum class LogLimitMode(val index: Int, val labelRes: Int) {
    UNLIMITED(0, R.string.log_limit_mode_unlimited),
    TOTAL_SIZE(1, R.string.log_limit_mode_total_size),
    ENTRY_COUNT(2, R.string.log_limit_mode_entry_count),
    FILE_COUNT(3, R.string.log_limit_mode_file_count),
    ;

    companion object {
        fun of(index: Int): LogLimitMode = entries.firstOrNull { it.index == index } ?: UNLIMITED
    }
}

data class ManagerSettings(
    val themeMode: Int,
    val themeColor: ThemeColor = ThemeColor.DEFAULT,
    val customSeed: Long = 0L,
    val useDynamicColor: Boolean = true,
    val useMonet: Boolean = true,
    val paletteStyle: PaletteStyle = PaletteStyle.TONAL_SPOT,
    val colorSpec: ThemeColorSpec = ThemeColorSpec.SPEC_2025,
    val colorPickerStyle: ColorPickerStyle = ColorPickerStyle.HSV,
    val oledDark: Boolean = false,
    val useBlur: Boolean = true,
    val bottomBarStyle: Int = SettingsStore.BOTTOM_BAR_STANDARD,
    val liquidGlassLevel: LiquidGlassLevel = LiquidGlassLevel.ENHANCED,
    val signatureBypassLevel: Int,
    val hookCore: HookCore,
    val showSystemApps: Boolean,
    val injectSignature: Boolean,
    val fileProvider: Boolean = false,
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
    val logEnabled: Boolean = true,
    val logLevelFilter: LogFilterLevel = LogFilterLevel.ALL,
    val logFileSizeLimitMb: Int = SettingsStore.LOG_FILE_SIZE_DEFAULT,
    val logLimitMode: LogLimitMode = LogLimitMode.UNLIMITED,
    val logTotalSizeLimitMb: Int = SettingsStore.LOG_TOTAL_SIZE_DEFAULT,
    val logEntryLimit: Int = SettingsStore.LOG_ENTRY_LIMIT_DEFAULT,
    val logFileCountLimit: Int = SettingsStore.LOG_FILE_COUNT_DEFAULT,
    val softwareSource: SoftwareSource = SoftwareSource.AUTO,
    val installUsers: Set<Int> = emptySet(),
    val filePickerMode: String = SettingsStore.PICKER_MODE_SYSTEM,
    val installerPackage: String = "",
    val languageCode: String = AppLanguage.SYSTEM_CODE,
)

class SettingsStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        prefs.edit()
            .remove("dynamic_color")
            .remove("ui_style")
            .remove("theme_palette_style")
            .remove("theme_monet")
            .remove("theme_use_color")
            .apply()
    }

    fun load(): ManagerSettings = ManagerSettings(
        themeMode = prefs.getInt(KEY_THEME, THEME_SYSTEM).coerceIn(THEME_SYSTEM, THEME_DARK),
        themeColor = ThemeColor.of(prefs.getString(KEY_THEME_COLOR, "").orEmpty()),
        customSeed = prefs.getLong(KEY_CUSTOM_SEED, 0L),
        useDynamicColor = prefs.getBoolean(KEY_USE_DYNAMIC_COLOR, true),
        useMonet = prefs.getBoolean(KEY_USE_MONET, true),
        paletteStyle = PaletteStyle.of(prefs.getString(KEY_PALETTE_STYLE, "").orEmpty()),
        colorSpec = ThemeColorSpec.of(prefs.getString(KEY_COLOR_SPEC, "").orEmpty()),
        colorPickerStyle = ColorPickerStyle.of(prefs.getString(KEY_COLOR_PICKER_STYLE, "").orEmpty()),
        oledDark = prefs.getBoolean(KEY_OLED_DARK, false),
        useBlur = prefs.getBoolean(KEY_USE_BLUR, true),
        bottomBarStyle = prefs.getInt(KEY_BOTTOM_BAR, BOTTOM_BAR_STANDARD)
            .coerceIn(BOTTOM_BAR_STANDARD, BOTTOM_BAR_LIQUID),
        liquidGlassLevel = LiquidGlassLevel.of(prefs.getInt(KEY_LIQUID_GLASS, LIQUID_GLASS_ENHANCED)),
        signatureBypassLevel = prefs.getInt(KEY_BYPASS_LEVEL, 3),
        hookCore = HookCore.entries.firstOrNull { it.index == prefs.getInt(KEY_HOOK_CORE, 0) }
            ?: HookCore.XPLANT,
        showSystemApps = prefs.getBoolean(KEY_SHOW_SYSTEM, false),
        injectSignature = prefs.getBoolean(KEY_INJECT_SIGNATURE, true),
        fileProvider = prefs.getBoolean(KEY_FILE_PROVIDER, false),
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
        logEnabled = prefs.getBoolean(KEY_LOG_ENABLED, true),
        logLevelFilter = LogFilterLevel.of(prefs.getInt(KEY_LOG_FILTER_LEVEL, 0)),
        logFileSizeLimitMb = prefs.getInt(KEY_LOG_FILE_SIZE_LIMIT_MB, LOG_FILE_SIZE_DEFAULT)
            .coerceIn(LOG_FILE_SIZE_MIN, LOG_FILE_SIZE_MAX),
        logLimitMode = LogLimitMode.of(prefs.getInt(KEY_LOG_LIMIT_MODE, 0)),
        logTotalSizeLimitMb = prefs.getInt(KEY_LOG_TOTAL_SIZE_LIMIT_MB, LOG_TOTAL_SIZE_DEFAULT)
            .coerceIn(LOG_TOTAL_SIZE_MIN, LOG_TOTAL_SIZE_MAX),
        logEntryLimit = prefs.getInt(KEY_LOG_ENTRY_LIMIT, LOG_ENTRY_LIMIT_DEFAULT)
            .coerceIn(LOG_ENTRY_LIMIT_MIN, LOG_ENTRY_LIMIT_MAX),
        logFileCountLimit = prefs.getInt(KEY_LOG_FILE_COUNT_LIMIT, LOG_FILE_COUNT_DEFAULT)
            .coerceIn(LOG_FILE_COUNT_MIN, LOG_FILE_COUNT_MAX),
        softwareSource = SoftwareSource.of(prefs.getString(KEY_SOFTWARE_SOURCE, "").orEmpty()),
        installUsers = parseUsers(prefs.getString(KEY_INSTALL_USERS, "").orEmpty()),
        filePickerMode = normalizedPickerMode(prefs.getString(KEY_PICKER_MODE, "").orEmpty()),
        installerPackage = normalizedInstallerPackage(
            prefs.getString(KEY_INSTALLER_PACKAGE, "").orEmpty(),
        ),
        languageCode = AppLanguage.normalizeCode(prefs.getString(KEY_LANGUAGE, null)),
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

    fun setUseDynamicColor(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_USE_DYNAMIC_COLOR, enabled).apply()

    fun setUseMonet(enabled: Boolean) = prefs.edit().putBoolean(KEY_USE_MONET, enabled).apply()

    fun setPaletteStyle(style: PaletteStyle) =
        prefs.edit().putString(KEY_PALETTE_STYLE, style.key).apply()

    fun setColorSpec(spec: ThemeColorSpec) =
        prefs.edit().putString(KEY_COLOR_SPEC, spec.key).apply()

    fun setColorPickerStyle(style: ColorPickerStyle) =
        prefs.edit().putString(KEY_COLOR_PICKER_STYLE, style.key).apply()

    fun setOledDark(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_OLED_DARK, enabled).apply()

    fun setUseBlur(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_USE_BLUR, enabled).apply()

    fun setBottomBarStyle(style: Int) =
        prefs.edit().putInt(KEY_BOTTOM_BAR, style).apply()

    fun setLiquidGlassLevel(level: LiquidGlassLevel) =
        prefs.edit().putInt(KEY_LIQUID_GLASS, level.index).apply()

    fun setSignatureBypassLevel(level: Int) =
        prefs.edit().putInt(KEY_BYPASS_LEVEL, level).apply()

    fun setHookCore(core: HookCore) = prefs.edit().putInt(KEY_HOOK_CORE, core.index).apply()

    fun setShowSystemApps(show: Boolean) = prefs.edit().putBoolean(KEY_SHOW_SYSTEM, show).apply()

    fun setInjectSignature(inject: Boolean) =
        prefs.edit().putBoolean(KEY_INJECT_SIGNATURE, inject).apply()

    fun setFileProvider(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_FILE_PROVIDER, enabled).apply()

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

    fun setLogEnabled(enabled: Boolean) =
        prefs.edit().putBoolean(KEY_LOG_ENABLED, enabled).apply()

    fun setLogLevelFilter(level: LogFilterLevel) =
        prefs.edit().putInt(KEY_LOG_FILTER_LEVEL, level.index).apply()

    fun setLogFileSizeLimitMb(mb: Int) =
        prefs.edit().putInt(KEY_LOG_FILE_SIZE_LIMIT_MB, mb.coerceIn(LOG_FILE_SIZE_MIN, LOG_FILE_SIZE_MAX)).apply()

    fun setLogLimitMode(mode: LogLimitMode) =
        prefs.edit().putInt(KEY_LOG_LIMIT_MODE, mode.index).apply()

    fun setLogTotalSizeLimitMb(mb: Int) =
        prefs.edit().putInt(KEY_LOG_TOTAL_SIZE_LIMIT_MB, mb.coerceIn(LOG_TOTAL_SIZE_MIN, LOG_TOTAL_SIZE_MAX)).apply()

    fun setLogEntryLimit(limit: Int) =
        prefs.edit().putInt(KEY_LOG_ENTRY_LIMIT, limit.coerceIn(LOG_ENTRY_LIMIT_MIN, LOG_ENTRY_LIMIT_MAX)).apply()

    fun setLogFileCountLimit(limit: Int) =
        prefs.edit().putInt(KEY_LOG_FILE_COUNT_LIMIT, limit.coerceIn(LOG_FILE_COUNT_MIN, LOG_FILE_COUNT_MAX)).apply()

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
        prefs.edit().putString(KEY_LANGUAGE, AppLanguage.normalizeCode(code)).apply()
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
            SIG_MODE_OFF to R.string.sig_mode_off,
            SIG_MODE_JAVA to R.string.sig_mode_java,
            SIG_MODE_JAVA_FILE to R.string.sig_mode_java_file,
            SIG_MODE_DEEP to R.string.sig_mode_deep,
        )

        val SIG_MODES: List<String> = SIG_MODE_OPTIONS.map { it.first }

        fun sigModeLabelRes(mode: String): Int =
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
        private const val KEY_USE_DYNAMIC_COLOR = "theme_use_dynamic_color"
        private const val KEY_USE_MONET = "theme_use_monet"
        private const val KEY_PALETTE_STYLE = "theme_palette"
        private const val KEY_COLOR_SPEC = "theme_color_spec"
        private const val KEY_COLOR_PICKER_STYLE = "theme_color_picker_style"
        private const val KEY_OLED_DARK = "oled_dark"
        private const val KEY_USE_BLUR = "ui_use_blur"
        private const val KEY_BOTTOM_BAR = "bottom_bar_style"
        private const val KEY_LIQUID_GLASS = "liquid_glass_level"
        private const val KEY_BYPASS_LEVEL = "bypass_level"
        private const val KEY_HOOK_CORE = "hook_core"
        private const val KEY_SHOW_SYSTEM = "show_system"
        private const val KEY_INJECT_SIGNATURE = "inject_signature"
        private const val KEY_FILE_PROVIDER = "file_provider"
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
        private const val KEY_LOG_ENABLED = "log_enabled"
        private const val KEY_LOG_FILTER_LEVEL = "log_level_filter"
        private const val KEY_LOG_FILE_SIZE_LIMIT_MB = "log_file_size_limit_mb"
        private const val KEY_LOG_LIMIT_MODE = "log_limit_mode"
        private const val KEY_LOG_TOTAL_SIZE_LIMIT_MB = "log_total_size_limit_mb"
        private const val KEY_LOG_ENTRY_LIMIT = "log_entry_limit"
        private const val KEY_LOG_FILE_COUNT_LIMIT = "log_file_count_limit"
        private const val KEY_SOFTWARE_SOURCE = "software_source"
        private const val KEY_INSTALL_USERS = "install_users"
        private const val KEY_PICKER_MODE = "file_picker_mode"
        private const val KEY_INSTALLER_PACKAGE = "installer_package"
        private const val KEY_PICKER_SORT = "picker_sort_id"
        private const val KEY_PICKER_SORT_REVERSED = "picker_sort_reversed"
        const val LOG_LEVEL_DEFAULT = PatchLog.LEVEL_NORMAL
        const val LOG_FILE_SIZE_DEFAULT = 16
        const val LOG_FILE_SIZE_MIN = 1
        const val LOG_FILE_SIZE_MAX = 1024
        const val LOG_TOTAL_SIZE_DEFAULT = 256
        const val LOG_TOTAL_SIZE_MIN = 16
        const val LOG_TOTAL_SIZE_MAX = 4096
        const val LOG_ENTRY_LIMIT_DEFAULT = 50000
        const val LOG_ENTRY_LIMIT_MIN = 1000
        const val LOG_ENTRY_LIMIT_MAX = 1000000
        const val LOG_FILE_COUNT_DEFAULT = 500
        const val LOG_FILE_COUNT_MIN = 10
        const val LOG_FILE_COUNT_MAX = 10000
        const val PREFS_NAME = "settings"
        const val BOTTOM_BAR_STANDARD = 0
        const val BOTTOM_BAR_LIQUID = 1
        const val LIQUID_GLASS_STANDARD = 0
        const val LIQUID_GLASS_ENHANCED = 1
        const val LIQUID_GLASS_HIGH_TRANSPARENCY = 2
    }
}
