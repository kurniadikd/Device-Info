package com.dan.deviceinfo

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import com.dan.deviceinfo.ads.AdManager
import com.dan.deviceinfo.billing.BillingManager
import com.dan.deviceinfo.ui.navigation.AppNavigationScaffold
import com.dan.deviceinfo.ui.theme.AppColorTheme
import com.dan.deviceinfo.ui.theme.AppTheme
import com.dan.deviceinfo.ui.theme.LocalAppColorTheme
import com.dan.deviceinfo.ui.theme.ThemeMode
import com.dan.deviceinfo.util.AppPreferences
import com.microsoft.clarity.Clarity
import com.microsoft.clarity.ClarityConfig
import com.microsoft.clarity.models.LogLevel

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Microsoft Clarity
        val config = ClarityConfig(
            projectId = "zl1z726u81",
            logLevel = LogLevel.None
        )
        Clarity.initialize(applicationContext, config)

        // Initialize Google Play Billing
        BillingManager.initialize(applicationContext)

        // Initialize Google Mobile Ads Next-Gen SDK on background thread
        AdManager.initialize(applicationContext)

        WindowCompat.enableEdgeToEdge(window)
        setContent {
            AppThemeWrapper()
        }
    }

    override fun onResume() {
        super.onResume()
        BillingManager.refresh()
    }

    @Composable
    private fun AppThemeWrapper() {
        val context = LocalContext.current
        var themeMode by rememberSaveable {
            mutableStateOf(AppPreferences.getThemeMode(context))
        }
        var colorThemeValue by rememberSaveable {
            mutableStateOf(AppPreferences.getColorThemeRaw(context))
        }
        val colorTheme = remember(colorThemeValue) {
            AppColorTheme.parse(colorThemeValue.ifEmpty { null })
        }

        val isDark = when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

        AppTheme(
            customSeedColor = colorTheme.seedColor,
            darkMode = isDark,
            paletteStyle = colorTheme.style.paletteStyle
        ) {
            CompositionLocalProvider(LocalAppColorTheme provides colorTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigationScaffold(
                        themeMode = themeMode,
                        onThemeModeChange = { mode ->
                            themeMode = mode
                            AppPreferences.setThemeMode(context, mode)
                        },
                        colorTheme = colorTheme,
                        onColorThemeChange = { theme ->
                            colorThemeValue = theme.serialize()
                            AppPreferences.setColorTheme(context, theme)
                        }
                    )
                }
            }
        }
    }
}
