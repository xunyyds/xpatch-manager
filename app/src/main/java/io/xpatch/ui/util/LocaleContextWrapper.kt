package io.xpatch.ui.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Wraps a [Context] so that resources are resolved using the given [language] code.
 * Used to apply the user-selected app language before the Activity is recreated.
 */
class LocaleContextWrapper(base: Context, private val language: String) : ContextWrapper(base) {

    private var resources: Resources? = null

    override fun getResources(): Resources {
        return resources ?: apply {
            resources = Resources(
                base.resources.configuration.apply { setAppLocale(language) },
                base.resources.displayMetrics,
                base.resources.displayMetrics,
            )
        }!!
    }

    override fun getBaseContext(): Context {
        return base
    }

    companion object {
        fun wrap(context: Context, language: String): Context {
            return LocaleContextWrapper(context, language)
        }
    }

    private fun Configuration.setAppLocale(language: String) {
        val locale = when (language) {
            "zh" -> Locale.SIMPLIFIED_CHINESE
            "el" -> Locale("el", "GR")
            else -> Locale.ENGLISH
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            setLocales(LocaleList(locale))
        } else {
            setLocale(locale)
        }
    }
}
