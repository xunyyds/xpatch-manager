package io.xpatch.data

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import io.xpatch.R
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val labelRes: Int,
    val locale: Locale,
) {
    ZH("zh", R.string.language_chinese, Locale.SIMPLIFIED_CHINESE),
    EN("en", R.string.language_english, Locale.ENGLISH),
    ;

    companion object {
        const val SYSTEM_CODE = "system"

        fun fromCodeOrNull(code: String?): AppLanguage? = entries.firstOrNull { it.code == code }

        fun normalizeCode(code: String?): String = fromCodeOrNull(code)?.code ?: SYSTEM_CODE

        fun systemLanguage(): AppLanguage {
            val language = Resources.getSystem().configuration.locales[0].language
            return entries.firstOrNull { it.locale.language == language } ?: ZH
        }

        fun resolve(code: String?): AppLanguage = fromCodeOrNull(code) ?: systemLanguage()

        fun localizedContext(base: Context): Context {
            val code = base.getSharedPreferences(SettingsStore.PREFS_NAME, Context.MODE_PRIVATE)
                .getString(SettingsStore.KEY_LANGUAGE, null)
            val language = resolve(code)
            val configuration = Configuration(base.resources.configuration)
            configuration.setLocales(LocaleList(language.locale))
            return base.createConfigurationContext(configuration)
        }
    }
}
