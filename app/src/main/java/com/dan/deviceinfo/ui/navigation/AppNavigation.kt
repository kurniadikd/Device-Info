@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.deviceinfo.ui.navigation

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ui.components.MenuBottomSheet
import com.dan.deviceinfo.ui.components.MenuItem
import com.dan.deviceinfo.ui.components.MenuSubSheet
import com.dan.deviceinfo.ui.components.ThemeModePickerSheet
import com.dan.deviceinfo.ui.components.ThemePickerSheet
import com.dan.deviceinfo.ui.screen.SettingsScreen
import com.dan.deviceinfo.ui.theme.AppColorTheme
import com.dan.deviceinfo.ui.theme.ThemeMode
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@Serializable
sealed interface AppRoute : NavKey

@Serializable
data object MainRoute : AppRoute

@Serializable
data object SettingsRoute : AppRoute

private val AppNavConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(MainRoute::class, MainRoute.serializer())
            subclass(SettingsRoute::class, SettingsRoute.serializer())
        }
    }
}

@Composable
fun AppNavigationScaffold(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    colorTheme: AppColorTheme = AppColorTheme(),
    onColorThemeChange: (AppColorTheme) -> Unit = {}
) {
    val context = LocalContext.current

    var isMenuOpen by rememberSaveable { mutableStateOf(false) }
    var isThemeModePickerOpen by rememberSaveable { mutableStateOf(false) }
    var isThemePickerOpen by rememberSaveable { mutableStateOf(false) }

    val rootBackStack = rememberNavBackStack(AppNavConfig, MainRoute)

    fun popRootRoute(expectedTop: AppRoute? = null) {
        if (rootBackStack.size > 1 &&
            (expectedTop == null || rootBackStack.lastOrNull() == expectedTop)
        ) {
            rootBackStack.removeLastOrNull()
        }
    }

    val decorators = listOf(rememberSaveableStateHolderNavEntryDecorator<NavKey>())

    val rootEntryProvider = entryProvider<NavKey> {
        entry<MainRoute> {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        },
                        actions = {
                            FilledTonalIconButton(
                                onClick = { isMenuOpen = true },
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors()
                            ) {
                                MaterialSymbol.Outlined.Rounded(
                                    icon = "menu",
                                    size = 24.dp
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Empty content - just blank screen
                }
            }
        }

        entry<SettingsRoute> {
            SettingsScreen(
                onNavigateBack = { popRootRoute(SettingsRoute) },
                themeMode = themeMode,
                onOpenThemePicker = { isThemeModePickerOpen = true },
                colorTheme = colorTheme,
                onOpenColorThemePicker = { isThemePickerOpen = true }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavDisplay(
            backStack = rootBackStack,
            onBack = { popRootRoute() },
            entryDecorators = decorators,
            entryProvider = rootEntryProvider,
            modifier = Modifier.fillMaxSize()
        )

        if (isMenuOpen) {
            val menuItems = listOf(
                MenuItem(
                    label = stringResource(R.string.menu_quick_action),
                    icon = "bolt",
                    supportingText = stringResource(R.string.menu_quick_action_sub),
                    subMenu = MenuSubSheet(
                        title = stringResource(R.string.menu_quick_action),
                        subtitle = stringResource(R.string.menu_quick_action_sub),
                        items = listOf(
                            MenuItem(
                                label = stringResource(R.string.menu_quick_opt_1),
                                icon = "star",
                                onClick = {
                                    Toast.makeText(context, "Dummy: Opsi 1 dipilih", Toast.LENGTH_SHORT).show()
                                }
                            ),
                            MenuItem(
                                label = stringResource(R.string.menu_quick_opt_2),
                                icon = "bookmark",
                                onClick = {
                                    Toast.makeText(context, "Dummy: Opsi 2 dipilih", Toast.LENGTH_SHORT).show()
                                }
                            )
                        )
                    )
                ),
                MenuItem(
                    label = stringResource(R.string.menu_settings),
                    icon = "settings",
                    onClick = {
                        if (rootBackStack.lastOrNull() != SettingsRoute) {
                            rootBackStack.add(SettingsRoute)
                        }
                    }
                )
            )

            MenuBottomSheet(
                title = stringResource(R.string.menu_title),
                items = menuItems,
                onDismiss = { isMenuOpen = false }
            )
        }

        if (isThemeModePickerOpen) {
            ThemeModePickerSheet(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onDismiss = { isThemeModePickerOpen = false }
            )
        }

        if (isThemePickerOpen) {
            val originalThemeString = rememberSaveable { mutableStateOf(colorTheme.serialize()) }
            val originalTheme = remember(originalThemeString.value) {
                AppColorTheme.parse(originalThemeString.value)
            }
            ThemePickerSheet(
                currentTheme = originalTheme,
                onPreviewTheme = { previewTheme ->
                    onColorThemeChange(previewTheme)
                },
                onApplyTheme = { appliedTheme ->
                    onColorThemeChange(appliedTheme)
                    isThemePickerOpen = false
                },
                onDismiss = {
                    onColorThemeChange(originalTheme)
                    isThemePickerOpen = false
                }
            )
        }
    }
}