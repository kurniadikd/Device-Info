package com.dan.deviceinfo.util

import android.app.LocaleConfig
import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

data class LanguageOption(
    val tag: String,
    val nativeName: String
)

object AppLanguageManager {

    const val SYSTEM_TAG = "SYSTEM"

    private val FALLBACK_TAGS = listOf(
        "ar", "bn", "bg", "ca", "zh-CN", "hr", "cs", "da", "nl", "en",
        "et", "fi", "fr", "de", "el", "gu", "he", "hi", "hu", "is",
        "id", "it", "ja", "kn", "ko", "lv", "lt", "ml", "mr", "no",
        "fa", "pl", "pt", "pa", "ro", "ru", "sk", "sl", "es", "sw",
        "sv", "ta", "te", "th", "tr", "uk", "ur", "vi", "zu"
    )

    fun getSupportedLanguages(context: Context): List<LanguageOption> {
        val tags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                val config = LocaleConfig(context)
                val locales = config.supportedLocales
                if (locales != null && locales.size() > 0) {
                    (0 until locales.size()).map { locales.get(it).toLanguageTag() }
                } else {
                    FALLBACK_TAGS
                }
            } catch (_: Exception) {
                FALLBACK_TAGS
            }
        } else {
            FALLBACK_TAGS
        }

        return tags.map { tag ->
            val locale = Locale.forLanguageTag(tag)
            val name = locale.getDisplayName(locale).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(locale) else it.toString()
            }
            LanguageOption(tag = tag, nativeName = name)
        }
    }

    fun getCurrentLanguageTag(context: Context? = null): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && context != null) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val locales = localeManager?.applicationLocales
            if (locales != null && !locales.isEmpty()) {
                return locales[0].toLanguageTag()
            }
        }

        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (appLocales.size() > 0) {
            return appLocales.get(0)?.toLanguageTag() ?: SYSTEM_TAG
        }

        return SYSTEM_TAG
    }

    fun isMatchingTag(optionTag: String, currentTag: String): Boolean {
        if (currentTag == SYSTEM_TAG) return false
        if (optionTag.equals(currentTag, ignoreCase = true)) return true

        val optLocale = Locale.forLanguageTag(optionTag)
        val curLocale = Locale.forLanguageTag(currentTag)

        if (optLocale.language.equals(curLocale.language, ignoreCase = true)) {
            if (optLocale.script.isNotEmpty() && curLocale.script.isNotEmpty()) {
                return optLocale.script.equals(curLocale.script, ignoreCase = true)
            }
            if (optLocale.country.isNotEmpty() && curLocale.country.isNotEmpty()) {
                return optLocale.country.equals(curLocale.country, ignoreCase = true)
            }
            return true
        }
        return false
    }

    fun applyLanguage(context: Context, tag: String) {
        val isSystem = tag == SYSTEM_TAG || tag.isBlank()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val localeList = if (isSystem) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(tag)
            }
            localeManager?.applicationLocales = localeList
        }

        val locales = if (isSystem) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun getCurrentDisplayName(context: Context, followSystemLabel: String): String {
        val tag = getCurrentLanguageTag(context)
        if (tag == SYSTEM_TAG) return followSystemLabel
        val locale = Locale.forLanguageTag(tag)
        return locale.getDisplayName(locale).replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(locale) else it.toString()
        }
    }
}
