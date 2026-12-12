@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.deviceinfo.ui.screen

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.net.toUri
import com.dan.deviceinfo.BuildConfig
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.billing.BillingManager
import com.dan.deviceinfo.ui.components.LanguagePickerSheet
import com.dan.deviceinfo.ui.components.NativeAdSection
import com.dan.deviceinfo.ui.theme.AppColorTheme
import com.dan.deviceinfo.ui.theme.ThemeMode
import com.dan.deviceinfo.util.AppLanguageManager
import dev.vicart.compose.material.symbols.MaterialSymbol

/**
 * Model data untuk item pengaturan dinamis pada [SettingsScreen].
 */
data class SettingItem(
    val label: String,
    val subtitle: String? = null,
    val value: String? = null,
    val section: String? = null,
    val onClick: () -> Unit = {}
)

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onOpenThemePicker: () -> Unit = {},
    colorTheme: AppColorTheme = AppColorTheme(),
    onOpenColorThemePicker: () -> Unit = {},
    items: List<SettingItem>? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    var showLanguageSheet by remember { mutableStateOf(false) }
    var currentLanguageTag by remember { mutableStateOf(AppLanguageManager.getCurrentLanguageTag(context)) }

    LaunchedEffect(configuration) {
        currentLanguageTag = AppLanguageManager.getCurrentLanguageTag(context)
    }

    val followSystemLabel = stringResource(R.string.theme_system)
    val currentLanguageDisplayName = remember(configuration, currentLanguageTag, followSystemLabel) {
        AppLanguageManager.getCurrentDisplayName(context, followSystemLabel)
    }

    val appVersionName = BuildConfig.VERSION_NAME
    val sectionAbout = stringResource(R.string.settings_section_about)

    val defaultItems = remember(configuration, sectionAbout, appVersionName) {
        listOf(
            SettingItem(
                label = context.getString(R.string.settings_terms_label),
                subtitle = context.getString(R.string.settings_terms_sub),
                section = sectionAbout,
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, "https://wistful-room-b03.notion.site/DEVICE-INFO-TERM-OF-SERVICE-426196a7a9ed80b88210eb68ff3dccf6?pvs=73".toUri())
                    context.startActivity(intent)
                }
            ),
            SettingItem(
                label = context.getString(R.string.settings_privacy_label),
                subtitle = context.getString(R.string.settings_privacy_sub),
                section = sectionAbout,
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, "https://wistful-room-b03.notion.site/DEVICE-INFO-PRIVACY-POLICY-426196a7a9ed80998dbfcc28abad54f1?pvs=73".toUri())
                    context.startActivity(intent)
                }
            ),
            SettingItem(
                label = context.getString(R.string.settings_version_label),
                subtitle = context.getString(R.string.settings_version_sub),
                value = "v$appVersionName",
                section = sectionAbout
            )
        )
    }

    val settingItems = items ?: defaultItems
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                LargeTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            MaterialSymbol.Outlined.Rounded(
                                icon = "arrow_back",
                                size = 24.dp
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    scrollBehavior = scrollBehavior
                )
            }
        ) { innerPadding ->
            val sections = remember(settingItems) {
                settingItems.groupBy { it.section }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // GRUP 1: TEMA & BAHASA (Lengkap & Persis dari Gallery)
                SettingsSection(title = stringResource(R.string.settings_section_general)) {
                    SettingsGroup {
                        SettingsValueListItem(
                            title = stringResource(R.string.settings_theme_mode_label),
                            subtitle = stringResource(R.string.settings_theme_mode_sub),
                            value = stringResource(themeMode.labelRes),
                            index = 0,
                            count = 3,
                            onClick = onOpenThemePicker
                        )
                        SettingsValueListItem(
                            title = stringResource(R.string.settings_theme_color_label),
                            subtitle = stringResource(R.string.settings_theme_color_sub),
                            value = colorTheme.label(context),
                            index = 1,
                            count = 3,
                            onClick = onOpenColorThemePicker
                        )
                        SettingsValueListItem(
                            title = stringResource(R.string.settings_item_language_label),
                            subtitle = stringResource(R.string.settings_item_language_sub),
                            value = currentLanguageDisplayName,
                            index = 2,
                            count = 3,
                            onClick = { showLanguageSheet = true }
                        )
                    }
                }

                // GRUP 2: PREMIUM (HAPUS IKLAN)
                val isPremium by BillingManager.isPremium.collectAsStateWithLifecycle()
                val productDetails by BillingManager.productDetails.collectAsStateWithLifecycle()
                val formattedPrice = remember(productDetails) {
                    productDetails?.let { BillingManager.getFormattedPrice(it) }
                }
                SettingsSection(title = stringResource(R.string.settings_section_premium)) {
                    SettingsGroup {
                        if (isPremium) {
                            SettingsValueListItem(
                                title = stringResource(R.string.settings_premium_active_title),
                                subtitle = stringResource(R.string.settings_premium_active_sub),
                                value = stringResource(R.string.status_active),
                                index = 0,
                                count = 1,
                                onClick = {}
                            )
                        } else {
                            SettingsValueListItem(
                                title = stringResource(R.string.settings_premium_title),
                                subtitle = stringResource(R.string.settings_premium_sub),
                                value = formattedPrice ?: stringResource(R.string.btn_buy),
                                index = 0,
                                count = 1,
                                onClick = {
                                    val activity = context.findSettingsActivity()
                                    if (activity == null || BillingManager.launchPurchaseFlow(activity) == null) {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.billing_product_unavailable),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }
                    }
                }

                NativeAdSection(
                    adUnitId = AdUnitIds.SETTINGS,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )

                // GRUP 3: TENTANG & LAINNYA
                sections.forEach { (section, itemsInSection) ->
                    if (section != null) {
                        SettingsSection(title = section) {
                            SettingsGroup {
                                itemsInSection.forEachIndexed { index, item ->
                                    if (item.value != null) {
                                        SettingsValueListItem(
                                            title = item.label,
                                            subtitle = item.subtitle,
                                            value = item.value,
                                            index = index,
                                            count = itemsInSection.size,
                                            onClick = item.onClick
                                        )
                                    } else {
                                        SettingsActionListItem(
                                            title = item.label,
                                            subtitle = item.subtitle,
                                            index = index,
                                            count = itemsInSection.size,
                                            onClick = item.onClick
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        SettingsGroup {
                            itemsInSection.forEachIndexed { index, item ->
                                if (item.value != null) {
                                    SettingsValueListItem(
                                        title = item.label,
                                        subtitle = item.subtitle,
                                        value = item.value,
                                        index = index,
                                        count = itemsInSection.size,
                                        onClick = item.onClick
                                    )
                                } else {
                                    SettingsActionListItem(
                                        title = item.label,
                                        subtitle = item.subtitle,
                                        index = index,
                                        count = itemsInSection.size,
                                        onClick = item.onClick
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        if (showLanguageSheet) {
            LanguagePickerSheet(
                onDismiss = { showLanguageSheet = false },
                onSelectLanguage = { tag ->
                    showLanguageSheet = false
                    currentLanguageTag = tag
                    AppLanguageManager.applyLanguage(context, tag)
                }
            )
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        content()
    }
}

@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        content()
    }
}

@Composable
fun SettingsActionListItem(
    title: String,
    subtitle: String?,
    index: Int,
    count: Int,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    SegmentedListItem(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        trailingContent = {
            MaterialSymbol.Outlined.Rounded(
                icon = "chevron_right",
                size = 20.dp
            )
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun SettingsValueListItem(
    title: String,
    subtitle: String?,
    value: String,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    leadingIcon: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val motionScheme = MaterialTheme.motionScheme

    SegmentedListItem(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        leadingContent = leadingIcon?.let { iconName ->
            {
                MaterialSymbol.Outlined.Rounded(
                    icon = iconName,
                    size = 24.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        trailingContent = {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                AnimatedContent(
                    targetState = value,
                    transitionSpec = {
                        (fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) +
                            slideInVertically(animationSpec = motionScheme.fastSpatialSpec()) { -it / 2 })
                            .togetherWith(
                                fadeOut(animationSpec = motionScheme.defaultEffectsSpec()) +
                                    slideOutVertically(animationSpec = motionScheme.fastSpatialSpec()) { it / 2 }
                            )
                    },
                    label = "settingValueChangeAnim"
                ) { targetVal ->
                    Text(
                        text = targetVal,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun SettingsSwitchListItem(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    leadingIcon: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow
) {
    val haptic = LocalHapticFeedback.current

    SegmentedListItem(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onCheckedChange(!checked)
        },
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.colors(
            containerColor = containerColor
        ),
        leadingContent = leadingIcon?.let { iconName ->
            {
                MaterialSymbol.Outlined.Rounded(
                    icon = iconName,
                    size = 24.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onCheckedChange(it)
                },
                thumbContent = if (checked) {
                    {
                        MaterialSymbol.Filled.Rounded(
                            icon = "check",
                            size = SwitchDefaults.IconSize
                        )
                    }
                } else {
                    {
                        MaterialSymbol.Outlined.Rounded(
                            icon = "close",
                            size = SwitchDefaults.IconSize
                        )
                    }
                }
            )
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private tailrec fun Context.findSettingsActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSettingsActivity()
    else -> null
}
 


