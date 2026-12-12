@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.deviceinfo.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Tab
import androidx.annotation.StringRes
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ui.screen.InstalledAppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppDetailTab(@StringRes val labelRes: Int) {
    OVERVIEW(R.string.app_detail_tab_overview),
    PERMISSIONS(R.string.app_detail_tab_permissions),
    ACTIVITIES(R.string.app_detail_tab_activities),
    SERVICES(R.string.app_detail_tab_services),
    RECEIVERS(R.string.app_detail_tab_receivers),
    PROVIDERS(R.string.app_detail_tab_providers),
    SIGNATURES(R.string.app_detail_tab_signatures)
}

private data class AppDetailItem(
    val label: String,
    val value: String,
    val trailing: String? = null
)

private data class AppSheetAction(
    @StringRes val labelRes: Int,
    val isDestructive: Boolean = false,
    val isBlocked: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

private data class FullAppDetail(
    val versionItems: List<AppDetailItem> = emptyList(),
    val storageItems: List<AppDetailItem> = emptyList(),
    val securityItems: List<AppDetailItem> = emptyList(),
    val permissionItems: List<AppDetailItem> = emptyList(),
    val activityItems: List<AppDetailItem> = emptyList(),
    val serviceItems: List<AppDetailItem> = emptyList(),
    val receiverItems: List<AppDetailItem> = emptyList(),
    val providerItems: List<AppDetailItem> = emptyList(),
    val signatureItems: List<AppDetailItem> = emptyList(),
    val sourceDir: String = ""
)

@Composable
fun AppDetailBottomSheet(
    app: InstalledAppEntry,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    var details by remember(app.packageName) { mutableStateOf<FullAppDetail?>(null) }
    var uninstallReasonDialog by remember { mutableStateOf<String?>(null) }

    val isSelfApp = app.packageName == context.packageName
    val canUninstall = !app.isSystemApp && !isSelfApp
    val uninstallBlockedReason = when {
        isSelfApp -> "Aplikasi ini tidak dapat dicopot pemasangannya karena sedang aktif digunakan."
        app.isSystemApp -> "Aplikasi sistem terpasang di partisi sistem sehingga tidak dapat dicopot secara langsung. Anda dapat menonaktifkannya melalui menu Info Sistem."
        else -> null
    }

    LaunchedEffect(app.packageName) {
        details = withContext(Dispatchers.IO) {
            readFullAppDetails(context, app)
        }
    }

    val extractApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { targetUri ->
        val sourcePath = details?.sourceDir.orEmpty()
        if (targetUri != null && sourcePath.isNotEmpty()) {
            coroutineScope.launch(Dispatchers.IO) {
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists() || !sourceFile.canRead()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(R.string.app_detail_msg_apk_not_accessible), Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                runCatching {
                    context.contentResolver.openOutputStream(targetUri)?.use { out ->
                        sourceFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    }
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(R.string.app_detail_msg_apk_extracted), Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { e ->
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(R.string.app_detail_msg_extract_failed, e.message ?: ""), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val appIcon by produceState<ImageBitmap?>(initialValue = null, key1 = app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager
                    .getApplicationIcon(app.packageName)
                    .toBitmap(width = 112, height = 112)
                    .asImageBitmap()
            }.getOrNull()
        }
    }

    // Urutan tombol disusun berdasarkan prioritas kebutuhan pengguna
    val actions = listOf(
        AppSheetAction(
            labelRes = R.string.app_detail_action_open,
            onClick = { launchApp(context, app.packageName) }
        ),
        AppSheetAction(
            labelRes = R.string.app_detail_action_system_info,
            onClick = { openAppSystemSettings(context, app.packageName) }
        ),
        AppSheetAction(
            labelRes = R.string.app_detail_action_extract_apk,
            enabled = details != null,
            onClick = {
                val cleanName = app.name.replace("[^a-zA-Z0-9_.-]".toRegex(), "_")
                extractApkLauncher.launch("$cleanName.apk")
            }
        ),
        AppSheetAction(
            labelRes = R.string.app_detail_action_uninstall,
            isDestructive = canUninstall,
            isBlocked = !canUninstall,
            onClick = {
                if (canUninstall) {
                    launchUninstall(context, app.packageName)
                    onDismiss()
                } else {
                    uninstallReasonDialog = uninstallBlockedReason
                }
            }
        ),
        AppSheetAction(
            labelRes = R.string.app_detail_action_data_usage,
            onClick = { openAppDataUsage(context, app.packageName) }
        ),
        AppSheetAction(
            labelRes = R.string.app_detail_action_play_store,
            onClick = { openPlayStore(context, app.packageName) }
        ),
        AppSheetAction(
            labelRes = R.string.app_detail_action_share,
            onClick = { shareApp(context, app.name, app.packageName) }
        )
    )

    val tabs = AppDetailTab.entries
    val pagerState = rememberPagerState(pageCount = { tabs.size })

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
        ) {
            // 1. HEADER APLIKASI
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val icon = appIcon
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = app.name,
                        modifier = Modifier.size(52.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.size(52.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. BUTTON GROUP NATIVE 1 BARIS SCROLLABLE TANPA MENU OVERFLOW
            val buttonPadding = ButtonDefaults.ExtraSmallContentPadding
            ButtonGroup(
                overflowIndicator = {},
                horizontalArrangement = ButtonGroupDefaults.HorizontalArrangement,
                expandedRatio = ButtonGroupDefaults.ExpandedRatio,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                actions.forEach { action ->
                    val interactionSource = MutableInteractionSource()

                    customItem(
                        buttonGroupContent = {
                            val colors = when {
                                action.isDestructive -> ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                                action.isBlocked -> ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                else -> ButtonDefaults.filledTonalButtonColors()
                            }
                            FilledTonalButton(
                                onClick = action.onClick,
                                enabled = action.enabled,
                                shapes = ButtonDefaults.shapes(),
                                colors = colors,
                                contentPadding = buttonPadding,
                                interactionSource = interactionSource,
                                modifier = Modifier
                                    .heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                                    .animateWidth(
                                        interactionSource = interactionSource,
                                        compressionLimit = buttonPadding.calculateEndPadding(layoutDirection)
                                    )
                            ) {
                                Text(
                                    text = stringResource(action.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    softWrap = false,
                                    maxLines = 1,
                                    overflow = TextOverflow.Visible
                                )
                            }
                        },
                        menuContent = {}
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. TAB BAR INTERNAL DENGAN NATIVE BADGE SEJAJAR BERWARNA PRIMARY
            PrimaryScrollableTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = BottomSheetDefaults.ContainerColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                tabs.forEachIndexed { index, tab ->
                    val badgeCount = details?.let { d ->
                        when (tab) {
                            AppDetailTab.PERMISSIONS -> d.permissionItems.size
                            AppDetailTab.ACTIVITIES -> d.activityItems.size
                            AppDetailTab.SERVICES -> d.serviceItems.size
                            AppDetailTab.RECEIVERS -> d.receiverItems.size
                            AppDetailTab.PROVIDERS -> d.providerItems.size
                            AppDetailTab.SIGNATURES -> d.signatureItems.size / 2
                            else -> null
                        }
                    }

                    val isSelected = pagerState.currentPage == index

                    Tab(
                        selected = isSelected,
                        onClick = {
                            coroutineScope.launch { pagerState.animateScrollToPage(index) }
                        },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    maxLines = 1
                                )
                                if (badgeCount != null && badgeCount > 0) {
                                    Badge(
                                        containerColor = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                        contentColor = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    ) {
                                        val countText = if (badgeCount > 99) "99+" else badgeCount.toString()
                                        Text(text = countText)
                                    }
                                }
                            }
                        },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. KONTEN PER TAB
            val loaded = details
            if (loaded == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator()
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { page ->
                    val tab = tabs[page]
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
                    ) {
                        when (tab) {
                            AppDetailTab.OVERVIEW -> {
                                appDetailSection(context, context.getString(R.string.app_detail_section_version), loaded.versionItems)
                                appDetailSection(context, context.getString(R.string.app_detail_section_storage), loaded.storageItems)
                                appDetailSection(context, context.getString(R.string.app_detail_section_security), loaded.securityItems)
                            }
                            AppDetailTab.PERMISSIONS -> {
                                appDetailListTab(context, context.getString(R.string.app_detail_section_permissions), loaded.permissionItems, context.getString(R.string.app_detail_empty_permissions))
                            }
                            AppDetailTab.ACTIVITIES -> {
                                appDetailListTab(context, context.getString(R.string.app_detail_section_activities), loaded.activityItems, context.getString(R.string.app_detail_empty_activities))
                            }
                            AppDetailTab.SERVICES -> {
                                appDetailListTab(context, context.getString(R.string.app_detail_section_services), loaded.serviceItems, context.getString(R.string.app_detail_empty_services))
                            }
                            AppDetailTab.RECEIVERS -> {
                                appDetailListTab(context, context.getString(R.string.app_detail_section_receivers), loaded.receiverItems, context.getString(R.string.app_detail_empty_receivers))
                            }
                            AppDetailTab.PROVIDERS -> {
                                appDetailListTab(context, context.getString(R.string.app_detail_section_providers), loaded.providerItems, context.getString(R.string.app_detail_empty_providers))
                            }
                            AppDetailTab.SIGNATURES -> {
                                appDetailListTab(context, context.getString(R.string.app_detail_section_signatures), loaded.signatureItems, context.getString(R.string.app_detail_empty_signatures))
                            }
                        }
                    }
                }
            }
        }
    }

    uninstallReasonDialog?.let { reason ->
        AlertDialog(
            onDismissRequest = { uninstallReasonDialog = null },
            title = { Text(stringResource(R.string.app_detail_dialog_uninstall_title)) },
            text = { Text(reason) },
            confirmButton = {
                TextButton(onClick = { uninstallReasonDialog = null }) {
                    Text(stringResource(R.string.app_detail_dialog_uninstall_close))
                }
            },
            dismissButton = if (app.isSystemApp) {
                {
                    TextButton(
                        onClick = {
                            uninstallReasonDialog = null
                            openAppSystemSettings(context, app.packageName)
                        }
                    ) {
                        Text(stringResource(R.string.app_detail_dialog_uninstall_open_system))
                    }
                }
            } else {
                null
            }
        )
    }
}

private fun LazyListScope.appDetailListTab(
    context: Context,
    title: String,
    items: List<AppDetailItem>,
    emptyMessage: String
) {
    if (items.isEmpty()) {
        item(key = "empty_$title") {
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                content = { Text(emptyMessage) }
            )
        }
    } else {
        appDetailSection(context, title, items)
    }
}

private fun LazyListScope.appDetailSection(
    context: Context,
    title: String,
    items: List<AppDetailItem>
) {
    if (items.isEmpty()) return

    item(key = "header_$title") {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(
                PaddingValues(
                    top = ListItemDefaults.SegmentedGap,
                    bottom = ListItemDefaults.SegmentedGap
                )
            )
        )
    }

    itemsIndexed(
        items = items,
        key = { index, item -> "${title}_${index}_${item.label}" }
    ) { index, item ->
        SegmentedListItem(
            onClick = {},
            onLongClick = { copyToClipboard(context, item.label, item.value) },
            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            supportingContent = { Text(item.value) },
            trailingContent = item.trailing?.let {
                {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            content = { Text(item.label) }
        )
    }

    item(key = "spacer_$title") {
        Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readFullAppDetails(context: Context, app: InstalledAppEntry): FullAppDetail {
    val pm = context.packageManager
    val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

    val packageInfo = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val flags = PackageManager.GET_PERMISSIONS.toLong() or
                PackageManager.GET_ACTIVITIES.toLong() or
                PackageManager.GET_SERVICES.toLong() or
                PackageManager.GET_RECEIVERS.toLong() or
                PackageManager.GET_PROVIDERS.toLong() or
                PackageManager.GET_SIGNING_CERTIFICATES.toLong()
            pm.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(flags))
        } else {
            val baseFlags = PackageManager.GET_PERMISSIONS or
                PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                baseFlags or PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                baseFlags
            }
            pm.getPackageInfo(app.packageName, flags)
        }
    }.getOrNull()

    val appInfo = packageInfo?.applicationInfo

    val installer = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(app.packageName).installingPackageName
        } else {
            null
        }
    }.getOrNull()

    val installerLabel = when (installer) {
        "com.android.vending" -> "Google Play Store"
        "com.google.android.packageinstaller", "com.android.packageinstaller" -> "Pemasang Paket Sistem"
        null -> "Tidak Diketahui / Prapasang"
        else -> installer
    }

    val firstInstall = packageInfo?.firstInstallTime?.let {
        if (it > 0) dateFormat.format(Date(it)) else "-"
    } ?: "-"

    val lastUpdate = packageInfo?.lastUpdateTime?.let {
        if (it > 0) dateFormat.format(Date(it)) else "-"
    } ?: "-"

    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        packageInfo?.longVersionCode?.toString() ?: "-"
    } else {
        "-"
    }

    val versionItems = listOf(
        AppDetailItem(context.getString(R.string.app_detail_item_app_version), "${packageInfo?.versionName ?: "-"} ($versionCode)"),
        AppDetailItem(context.getString(R.string.app_detail_item_target_sdk), appInfo?.targetSdkVersion?.let { "API $it" } ?: "-"),
        AppDetailItem(context.getString(R.string.app_detail_item_min_sdk), appInfo?.minSdkVersion?.let { "API $it" } ?: "-"),
        AppDetailItem(context.getString(R.string.app_detail_item_first_installed), firstInstall),
        AppDetailItem(context.getString(R.string.app_detail_item_last_updated), lastUpdate),
        AppDetailItem(context.getString(R.string.app_detail_item_installer_source), installerLabel)
    )

    val sourceDir = appInfo?.sourceDir ?: "-"
    val storageItems = listOf(
        AppDetailItem(context.getString(R.string.app_detail_item_apk_size), app.sizeText),
        AppDetailItem(context.getString(R.string.app_detail_item_app_type), if (app.isSystemApp) "Aplikasi Sistem" else "Aplikasi Pengguna"),
        AppDetailItem(context.getString(R.string.app_detail_item_apk_path), sourceDir),
        AppDetailItem(context.getString(R.string.app_detail_item_data_dir), appInfo?.dataDir ?: "-")
    )

    val isDebuggable = if (appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) context.getString(R.string.app_detail_value_yes) else context.getString(R.string.app_detail_value_no)
    val isEnabled = if (appInfo?.enabled == true) context.getString(R.string.status_active) else "Nonaktif"
    val securityItems = listOf(
        AppDetailItem(context.getString(R.string.app_detail_item_debuggable), isDebuggable),
        AppDetailItem(context.getString(R.string.app_detail_item_app_status), isEnabled),
        AppDetailItem(context.getString(R.string.app_detail_item_uid), appInfo?.uid?.toString() ?: "-")
    )

    val reqPermissions = packageInfo?.requestedPermissions.orEmpty()
    val reqFlags = packageInfo?.requestedPermissionsFlags ?: IntArray(0)
    val permissionItems = reqPermissions.mapIndexed { idx, perm ->
        val granted = (reqFlags.getOrNull(idx) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
        AppDetailItem(
            label = perm.substringAfterLast("."),
            value = perm,
            trailing = if (granted) context.getString(R.string.app_detail_value_granted) else context.getString(R.string.app_detail_value_denied)
        )
    }

    val activityItems = packageInfo?.activities.orEmpty().map { info ->
        AppDetailItem(
            label = info.name.substringAfterLast("."),
            value = info.name,
            trailing = if (info.exported) context.getString(R.string.app_detail_value_exported) else context.getString(R.string.app_detail_value_private)
        )
    }

    val serviceItems = packageInfo?.services.orEmpty().map { info ->
        AppDetailItem(
            label = info.name.substringAfterLast("."),
            value = info.name,
            trailing = if (info.exported) context.getString(R.string.app_detail_value_exported) else context.getString(R.string.app_detail_value_private)
        )
    }

    val receiverItems = packageInfo?.receivers.orEmpty().map { info ->
        AppDetailItem(
            label = info.name.substringAfterLast("."),
            value = info.name,
            trailing = if (info.exported) context.getString(R.string.app_detail_value_exported) else context.getString(R.string.app_detail_value_private)
        )
    }

    val providerItems = packageInfo?.providers.orEmpty().map { info ->
        AppDetailItem(
            label = info.name.substringAfterLast("."),
            value = "${info.name}\nAuthority: ${info.authority ?: "-"}",
            trailing = if (info.exported) context.getString(R.string.app_detail_value_exported) else context.getString(R.string.app_detail_value_private)
        )
    }

    val signatureItems = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo?.signingInfo
            val signers = if (signingInfo != null) {
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                emptyArray()
            }
            signers?.forEachIndexed { idx, sig ->
                val bytes = sig.toByteArray()
                val prefix = if (signers.size > 1) context.getString(R.string.certificate_prefix, idx + 1) else ""
                add(AppDetailItem("$prefix${context.getString(R.string.certificate_sha256)}", digestHex(bytes, "SHA-256")))
                add(AppDetailItem("$prefix${context.getString(R.string.certificate_sha1)}", digestHex(bytes, "SHA-1")))
            }
        }
    }

    return FullAppDetail(
        versionItems = versionItems,
        storageItems = storageItems,
        securityItems = securityItems,
        permissionItems = permissionItems,
        activityItems = activityItems,
        serviceItems = serviceItems,
        receiverItems = receiverItems,
        providerItems = providerItems,
        signatureItems = signatureItems,
        sourceDir = sourceDir
    )
}

private fun digestHex(bytes: ByteArray, algorithm: String): String = runCatching {
    MessageDigest.getInstance(algorithm)
        .digest(bytes)
        .joinToString(":") { String.format(Locale.US, "%02X", it) }
}.getOrDefault("-")

private fun launchApp(context: Context, packageName: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launchIntent != null) {
        context.startActivity(launchIntent)
    } else {
        Toast.makeText(context, context.getString(R.string.app_detail_msg_no_launcher), Toast.LENGTH_SHORT).show()
    }
}

private fun openAppDataUsage(context: Context, packageName: String) {
    runCatching {
        val intent = Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        context.startActivity(intent)
    }.recoverCatching {
        context.startActivity(Intent(Settings.ACTION_DATA_USAGE_SETTINGS))
    }.recoverCatching {
        openAppSystemSettings(context, packageName)
    }
}

private fun launchUninstall(context: Context, packageName: String) {
    runCatching {
        val uninstallIntent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        context.startActivity(uninstallIntent)
    }.onFailure {
        Toast.makeText(context, context.getString(R.string.app_detail_msg_uninstaller_failed), Toast.LENGTH_SHORT).show()
    }
}

private fun openAppSystemSettings(context: Context, packageName: String) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", packageName, null)
    }
    context.startActivity(intent)
}

private fun openPlayStore(context: Context, packageName: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$packageName".toUri())
        )
    }
}

private fun shareApp(context: Context, appName: String, packageName: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "$appName\nhttps://play.google.com/store/apps/details?id=$packageName"
        )
    }
    context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.app_detail_share_chooser, appName)))
}