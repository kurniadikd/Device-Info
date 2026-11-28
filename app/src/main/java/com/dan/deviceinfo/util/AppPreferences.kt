package com.dan.deviceinfo.util

import android.content.Context
import android.content.SharedPreferences
import com.dan.deviceinfo.ui.theme.AppColorTheme
import com.dan.deviceinfo.ui.theme.ThemeMode

/**
 * Pengelola SharedPreferences terpusat untuk tema, mode gelap, dan preferensi dasar aplikasi.
 */
object AppPreferences {
    private const val PREFS_NAME = "app_scaffold_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_COLOR_THEME = "color_theme"
    private const val KEY_NOTIFICATIONS_ENABLED = "dummy_notifications_enabled"
    private const val KEY_COMPACT_MODE = "dummy_compact_mode"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getThemeMode(context: Context): ThemeMode =
        ThemeMode.fromCode(prefs(context).getString(KEY_THEME_MODE, null))

    fun setThemeMode(context: Context, mode: ThemeMode) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode.code).apply()
    }

    fun getColorThemeRaw(context: Context): String =
        prefs(context).getString(KEY_COLOR_THEME, null).orEmpty()

    fun setColorTheme(context: Context, theme: AppColorTheme) {
        prefs(context).edit().putString(KEY_COLOR_THEME, theme.serialize()).apply()
    }

    fun isNotificationsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIFICATIONS_ENABLED, true)

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
    }

    fun isCompactMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_COMPACT_MODE, false)

    fun setCompactMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_COMPACT_MODE, enabled).apply()
    }
}
