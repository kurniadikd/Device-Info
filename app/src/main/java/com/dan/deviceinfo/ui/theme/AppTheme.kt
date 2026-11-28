@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.colorResource
import com.materialkolor.Contrast
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.ktx.animateColorScheme
import com.materialkolor.material3.rememberDynamicColorScheme

@Composable
fun AppTheme(
    customSeedColor: Color? = null,
    darkMode: Boolean = isSystemInDarkTheme(),
    followSystemScheme: Boolean = true,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current

    val systemContrastLevel = remember(context, isPreview) {
        if (!isPreview && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            uiModeManager?.contrast?.toDouble() ?: Contrast.Default.value
        } else {
            Contrast.Default.value
        }
    }

    val usePlatformDynamicScheme =
        followSystemScheme &&
            customSeedColor == null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val targetColorScheme = if (usePlatformDynamicScheme) {
        if (darkMode) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        val fallbackSeedColor = customSeedColor ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            colorResource(android.R.color.system_accent1_500)
        } else {
            Color(0xFF0061A4)
        }
        rememberDynamicColorScheme(
            seedColor = fallbackSeedColor,
            isDark = darkMode,
            style = paletteStyle,
            contrastLevel = systemContrastLevel,
            specVersion = ColorSpec.SpecVersion.SPEC_2025
        )
    }

    MaterialExpressiveTheme(
        colorScheme = animateColorScheme(targetColorScheme),
        typography = AppTypography,
        content = content
    )
}
