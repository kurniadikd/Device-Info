@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.scaffold.ui.navigation

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.rememberNavigationSuiteScaffoldState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.dan.scaffold.R
import com.dan.scaffold.ui.components.MenuBottomSheet
import com.dan.scaffold.ui.components.MenuItem
import com.dan.scaffold.ui.components.MenuSubSheet
import com.dan.scaffold.ui.components.ThemeModePickerSheet
import com.dan.scaffold.ui.components.ThemePickerSheet
import com.dan.scaffold.ui.screen.DetailScreen
import com.dan.scaffold.ui.screen.ExploreScreen
import com.dan.scaffold.ui.screen.HomeScreen
import com.dan.scaffold.ui.screen.SettingsScreen
import com.dan.scaffold.ui.screen.ToolsScreen
import com.dan.scaffold.ui.theme.AppColorTheme
import com.dan.scaffold.ui.theme.ThemeMode
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

@Serializable
sealed interface AppRoute : NavKey

@Serializable
data object HomeRoute : AppRoute

@Serializable
data object ExploreRoute : AppRoute

@Serializable
data object ToolsRoute : AppRoute

@Serializable
data class DetailRoute(
    val itemId: String,
    val title: String,
    val subtitle: String
) : AppRoute

@Serializable
data object MainAppRoute : AppRoute

@Serializable
data object SettingsRoute : AppRoute

private val AppNavConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(MainAppRoute::class, MainAppRoute.serializer())
            subclass(SettingsRoute::class, SettingsRoute.serializer())
            subclass(HomeRoute::class, HomeRoute.serializer())
            subclass(ExploreRoute::class, ExploreRoute.serializer())
            subclass(ToolsRoute::class, ToolsRoute.serializer())
            subclass(DetailRoute::class, DetailRoute.serializer())
        }
    }
}

enum class AppTab(@param:StringRes val titleRes: Int, val icon: String) {
    HOME(R.string.tab_home, "home"),
    EXPLORE(R.string.tab_explore, "explore"),
    TOOLS(R.string.tab_tools, "apps")
}

@Composable
fun AppNavigationScaffold(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    colorTheme: AppColorTheme = AppColorTheme(),
    onColorThemeChange: (AppColorTheme) -> Unit = {}
) {
    val context = LocalContext.current
    val motionScheme = MaterialTheme.motionScheme

    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var isMenuOpen by rememberSaveable { mutableStateOf(false) }
    var isThemeModePickerOpen by rememberSaveable { mutableStateOf(false) }
    var isThemePickerOpen by rememberSaveable { mutableStateOf(false) }

    val rootBackStack = rememberNavBackStack(AppNavConfig, MainAppRoute)
    val homeBackStack = rememberNavBackStack(AppNavConfig, HomeRoute)
    val exploreBackStack = rememberNavBackStack(AppNavConfig, ExploreRoute)
    val toolsBackStack = rememberNavBackStack(AppNavConfig, ToolsRoute)

    fun popRootRoute(expectedTop: AppRoute? = null) {
        if (rootBackStack.size > 1 &&
            (expectedTop == null || rootBackStack.lastOrNull() == expectedTop)
        ) {
            rootBackStack.removeLastOrNull()
        }
    }

    val activeDetailRoute = when (currentTab) {
        AppTab.HOME -> homeBackStack.lastOrNull() as? DetailRoute
        AppTab.EXPLORE -> exploreBackStack.lastOrNull() as? DetailRoute
        AppTab.TOOLS -> toolsBackStack.lastOrNull() as? DetailRoute
    }

    val detailTopBarState = rememberTopAppBarState()
    val detailScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(detailTopBarState)

    LaunchedEffect(activeDetailRoute?.itemId) {
        detailTopBarState.heightOffset = 0f
        detailTopBarState.contentOffset = 0f
    }

    val decorators = listOf(rememberSaveableStateHolderNavEntryDecorator<NavKey>())

    val tabEntryProvider = entryProvider<NavKey> {
        entry<HomeRoute> {
            HomeScreen(
                onOpenDetail = { id, title, subtitle ->
                    if (homeBackStack.lastOrNull() !is DetailRoute) {
                        homeBackStack.add(DetailRoute(id, title, subtitle))
                    }
                },
                onOpenSettings = {
                    if (rootBackStack.lastOrNull() != SettingsRoute) {
                        rootBackStack.add(SettingsRoute)
                    }
                }
            )
        }

        entry<ExploreRoute> {
            ExploreScreen(
                onOpenDetail = { id, title, subtitle ->
                    if (exploreBackStack.lastOrNull() !is DetailRoute) {
                        exploreBackStack.add(DetailRoute(id, title, subtitle))
                    }
                }
            )
        }

        entry<ToolsRoute> {
            ToolsScreen(
                onOpenDetail = { id, title, subtitle ->
                    if (toolsBackStack.lastOrNull() !is DetailRoute) {
                        toolsBackStack.add(DetailRoute(id, title, subtitle))
                    }
                }
            )
        }

        entry<DetailRoute>(
            metadata = NavDisplay.transitionSpec {
                fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) togetherWith
                    fadeOut(animationSpec = motionScheme.fastEffectsSpec())
            } + NavDisplay.popTransitionSpec {
                fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) togetherWith
                    fadeOut(animationSpec = motionScheme.fastEffectsSpec())
            } + NavDisplay.predictivePopTransitionSpec {
                fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) togetherWith
                    fadeOut(animationSpec = motionScheme.fastEffectsSpec())
            }
        ) { route ->
            DetailScreen(
                itemId = route.itemId,
                title = route.title,
                subtitle = route.subtitle
            )
        }
    }

    val homeEntries = rememberDecoratedNavEntries(
        backStack = homeBackStack,
        entryDecorators = decorators,
        entryProvider = tabEntryProvider
    )
    val exploreEntries = rememberDecoratedNavEntries(
        backStack = exploreBackStack,
        entryDecorators = decorators,
        entryProvider = tabEntryProvider
    )
    val toolsEntries = rememberDecoratedNavEntries(
        backStack = toolsBackStack,
        entryDecorators = decorators,
        entryProvider = tabEntryProvider
    )

    val visibleEntries = when (currentTab) {
        AppTab.HOME -> homeEntries
        AppTab.EXPLORE -> homeEntries + exploreEntries
        AppTab.TOOLS -> homeEntries + toolsEntries
    }

    val rootEntryProvider = entryProvider<NavKey> {
        entry<MainAppRoute> {
            val navSuiteType = NavigationSuiteScaffoldDefaults.navigationSuiteType(
                currentWindowAdaptiveInfoV2()
            )
            val navSuiteState = rememberNavigationSuiteScaffoldState()

            NavigationSuiteScaffold(
                state = navSuiteState,
                navigationSuiteType = navSuiteType,
                navigationItems = {
                    AppTab.entries.forEach { tab ->
                        val isSelected = currentTab == tab
                        NavigationSuiteItem(
                            navigationSuiteType = navSuiteType,
                            selected = isSelected,
                            onClick = {
                                if (tab == currentTab) {
                                    // Tap tab aktif lagi untuk pop ke root tab
                                    val stack = when (tab) {
                                        AppTab.HOME -> homeBackStack
                                        AppTab.EXPLORE -> exploreBackStack
                                        AppTab.TOOLS -> toolsBackStack
                                    }
                                    while (stack.size > 1) {
                                        stack.removeLastOrNull()
                                    }
                                } else {
                                    currentTab = tab
                                }
                            },
                            icon = {
                                if (isSelected) {
                                    MaterialSymbol.Filled.Rounded(icon = tab.icon, size = 24.dp)
                                } else {
                                    MaterialSymbol.Outlined.Rounded(icon = tab.icon, size = 24.dp)
                                }
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.titleRes),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            ) {
                Scaffold(
                    modifier = if (activeDetailRoute != null) {
                        Modifier.nestedScroll(detailScrollBehavior.nestedScrollConnection)
                    } else {
                        Modifier
                    },
                    topBar = {
                        AnimatedContent(
                            targetState = activeDetailRoute,
                            transitionSpec = {
                                fadeIn(motionScheme.fastEffectsSpec()) togetherWith
                                    fadeOut(motionScheme.fastEffectsSpec())
                            },
                            label = "top_bar_transition"
                        ) { detailRoute ->
                            if (detailRoute != null) {
                                MediumFlexibleTopAppBar(
                                    title = {
                                        Text(
                                            text = detailRoute.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    subtitle = {
                                        Text(
                                            text = detailRoute.subtitle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    navigationIcon = {
                                        IconButton(
                                            onClick = {
                                                val stack = when (currentTab) {
                                                    AppTab.HOME -> homeBackStack
                                                    AppTab.EXPLORE -> exploreBackStack
                                                    AppTab.TOOLS -> toolsBackStack
                                                }
                                                if (stack.size > 1) {
                                                    stack.removeLastOrNull()
                                                }
                                            }
                                        ) {
                                            MaterialSymbol.Outlined.Rounded(
                                                icon = "arrow_back",
                                                size = 24.dp
                                            )
                                        }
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
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                                    ),
                                    scrollBehavior = detailScrollBehavior
                                )
                            } else {
                                TopAppBar(
                                    title = {
                                        Text(
                                            text = stringResource(currentTab.titleRes),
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
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavDisplay(
                            entries = visibleEntries,
                            onBack = {
                                val currentStack = when (currentTab) {
                                    AppTab.HOME -> homeBackStack
                                    AppTab.EXPLORE -> exploreBackStack
                                    AppTab.TOOLS -> toolsBackStack
                                }
                                if (currentStack.size > 1) {
                                    currentStack.removeLastOrNull()
                                } else if (currentTab != AppTab.HOME) {
                                    currentTab = AppTab.HOME
                                }
                            },
                            transitionSpec = {
                                fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) togetherWith
                                    fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                            },
                            popTransitionSpec = {
                                fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) togetherWith
                                    fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                            },
                            predictivePopTransitionSpec = {
                                fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) togetherWith
                                    fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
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
            transitionSpec = {
                (slideInHorizontally(motionScheme.defaultSpatialSpec()) { width -> width } +
                    fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
                    (slideOutHorizontally(motionScheme.defaultSpatialSpec()) { width -> -width / 3 } +
                        fadeOut(motionScheme.fastEffectsSpec()))
            },
            popTransitionSpec = {
                (slideInHorizontally(motionScheme.defaultSpatialSpec()) { width -> -width / 3 } +
                    fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
                    (slideOutHorizontally(motionScheme.defaultSpatialSpec()) { width -> width } +
                        fadeOut(motionScheme.fastEffectsSpec()))
            },
            predictivePopTransitionSpec = {
                (slideInHorizontally(motionScheme.defaultSpatialSpec()) { width -> -width / 3 } +
                    fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
                    (slideOutHorizontally(motionScheme.defaultSpatialSpec()) { width -> width } +
                        fadeOut(motionScheme.fastEffectsSpec()))
            },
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
