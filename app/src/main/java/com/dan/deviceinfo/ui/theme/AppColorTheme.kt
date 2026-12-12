package com.dan.deviceinfo.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.dan.deviceinfo.R
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.material3.dynamicColorScheme

enum class ThemeMode(val code: String, val labelRes: Int) {
    SYSTEM("SYSTEM", R.string.theme_mode_system),
    LIGHT("LIGHT", R.string.theme_mode_light),
    DARK("DARK", R.string.theme_mode_dark);

    companion object {
        fun fromCode(code: String?): ThemeMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class M3ColorStyle(val displayName: String, val paletteStyle: PaletteStyle) {
    TONAL_SPOT("Tonal Spot", PaletteStyle.TonalSpot),
    VIBRANT("Vibrant", PaletteStyle.Vibrant),
    EXPRESSIVE("Expressive", PaletteStyle.Expressive),
    FRUIT_SALAD("Fruit Salad", PaletteStyle.FruitSalad),
    RAINBOW("Rainbow", PaletteStyle.Rainbow),
    NEUTRAL("Neutral", PaletteStyle.Neutral),
    MONOCHROME("Monochrome", PaletteStyle.Monochrome);

    companion object {
        fun fromName(name: String?): M3ColorStyle =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: TONAL_SPOT
    }
}

private const val SWATCH_CHROMA = 48.0
private const val SWATCH_LIGHTNESS = 50.0

data class ColorPreset(val name: String, val hue: Float)

val COLOR_PRESETS = listOf(
    ColorPreset("Coral", 15f),
    ColorPreset("Amber", 45f),
    ColorPreset("Emerald", 145f),
    ColorPreset("Teal", 180f),
    ColorPreset("Sky", 215f),
    ColorPreset("Indigo", 265f),
    ColorPreset("Violet", 295f),
    ColorPreset("Rose", 345f)
)

fun swatchColor(hue: Float): Color =
    Color(Hct.from(hue.toDouble(), SWATCH_CHROMA, SWATCH_LIGHTNESS).toInt())

fun presetNameFor(color: Color): String? {
    val hue = Hct.fromInt(color.toArgb()).hue.toFloat()
    return COLOR_PRESETS.firstOrNull { kotlin.math.abs(hue - it.hue) < 8f }?.name
}

val LocalAppColorTheme = compositionLocalOf { AppColorTheme() }

data class AppColorTheme(
    val seedColor: Color? = null,
    val style: M3ColorStyle = M3ColorStyle.TONAL_SPOT
) {
    val isSystem: Boolean get() = seedColor == null

    fun label(context: Context): String {
        val seed = seedColor
        return when {
            seed == null -> context.getString(R.string.theme_system)
            else -> presetNameFor(seed) ?: colorToHex(seed)
        }
    }

    fun serialize(): String =
        if (isSystem) "SYSTEM" else "${colorToHex(seedColor!!)}|${style.name}"

    companion object {
        val Saver: Saver<AppColorTheme, String> = Saver(
            save = { it.serialize() },
            restore = { parse(it) }
        )

        fun parse(value: String?): AppColorTheme {
            if (value.isNullOrBlank()) return AppColorTheme()
            val parts = value.split("|")
            val hexPart = parts.getOrNull(0)?.trim().orEmpty()
            val style = M3ColorStyle.fromName(parts.getOrNull(1))
            if (hexPart.isBlank() || hexPart.equals("SYSTEM", ignoreCase = true)) {
                return AppColorTheme(seedColor = null, style = style)
            }
            val color = parseHexColor(hexPart) ?: return AppColorTheme(style = style)
            return AppColorTheme(seedColor = color, style = style)
        }
    }
}

fun colorToHex(color: Color): String {
    val argb = color.toArgb()
    return String.format(
        "#%02X%02X%02X",
        (argb shr 16) and 0xFF,
        (argb shr 8) and 0xFF,
        argb and 0xFF
    )
}

private fun parseHexColor(hex: String): Color? = try {
    val clean = hex.removePrefix("#")
    when (clean.length) {
        6, 8 -> Color(android.graphics.Color.parseColor("#$clean"))
        3 -> {
            val expanded = clean.map { "$it$it" }.joinToString("")
            Color(android.graphics.Color.parseColor("#$expanded"))
        }
        else -> null
    }
} catch (_: Exception) {
    null
}

fun buildColorScheme(
    theme: AppColorTheme,
    isDark: Boolean,
    isAmoled: Boolean = false
): ColorScheme? {
    val seed = theme.seedColor ?: return null
    return runCatching {
        dynamicColorScheme(
            seedColor = seed,
            isDark = isDark,
            isAmoled = isAmoled,
            style = theme.style.paletteStyle,
            specVersion = ColorSpec.SpecVersion.SPEC_2025
        )
    }.getOrNull()
}
