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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.dan.deviceinfo.ui.screen.InstalledAppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppDetailTab(val label: String) {
    OVERVIEW("Ringkasan"),
    PERMISSIONS("Izin"),
    ACTIVITIES("Aktivitas"),
    SERVICES("Layanan"),
    RECEIVERS("Receiver"),
    PROVIDERS("Provider"),
    SIGNATURES("Tanda Tangan")
}

private data class AppDetailItem(
    val label: String,
    val value: String,
    val trailing: String? = null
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
        val sourcePath = details?.sourceDir ?: ""
        if (targetUri != null && sourcePath.isNotEmpty()) {
            coroutineScope.launch(Dispatchers.IO) {
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists() || !sourceFile.canRead()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "File APK tidak dapat diakses", Toast.LENGTH_SHORT).show()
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
                        Toast.makeText(context, "APK berhasil diekstrak!", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { e ->
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Gagal mengekstrak: ${e.message}", Toast.LENGTH_SHORT).show()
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

            // 2. ACTION BUTTONS (ExtraSmall + Shape Morph + Full Scrollable)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { launchApp(context, app.packageName) },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                ) {
                    Text("Buka", style = MaterialTheme.typography.labelMedium)
                }

                FilledTonalButton(
                    onClick = {
                        val cleanName = app.name.replace("[^a-zA-Z0-9_.-]".toRegex(), "_")
                        extractApkLauncher.launch("$cleanName.apk")
                    },
                    enabled = details != null,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                ) {
                    Text("Ekstrak APK", style = MaterialTheme.typography.labelMedium)
                }

                FilledTonalButton(
                    onClick = { openAppDataUsage(context, app.packageName) },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                ) {
                    Text("Penggunaan Data", style = MaterialTheme.typography.labelMedium)
                }

                // Tombol Uninstall: Tampil disabled jika tidak bisa, namun tetap bisa diklik untuk melihat alasan
                FilledTonalButton(
                    onClick = {
                        if (canUninstall) {
                            launchUninstall(context, app.packageName)
                            onDismiss()
                        } else {
                            uninstallReasonDialog = uninstallBlockedReason
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = if (canUninstall) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        )
                    },
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                ) {
                    Text("Copot Pemasangan", style = MaterialTheme.typography.labelMedium)
                }

                FilledTonalButton(
                    onClick = { openAppSystemSettings(context, app.packageName) },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                ) {
                    Text("Info Sistem", style = MaterialTheme.typography.labelMedium)
                }

                FilledTonalButton(
                    onClick = { openPlayStore(context, app.packageName) },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                ) {
                    Text("Play Store", style = MaterialTheme.typography.labelMedium)
                }

                FilledTonalButton(
                    onClick = { shareApp(context, app.name, app.packageName) },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                    modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                ) {
                    Text("Bagikan", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. TAB BAR INTERNAL DENGAN NATIVE BADGE SEJAJAR (INLINE) BERWARNA PRIMARY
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
                                    text = tab.label,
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

            // 4. KONTEN PER TAB (LOADING PAKAI CIRCULARWAVYPROGRESSINDICATOR)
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
                                appDetailSection(context, "Versi & Kompatibilitas", loaded.versionItems)
                                appDetailSection(context, "File & Penyimpanan", loaded.storageItems)
                                appDetailSection(context, "Status & Keamanan", loaded.securityItems)
                            }
                            AppDetailTab.PERMISSIONS -> {
                                appDetailListTab(context, "Izin yang Diminta", loaded.permissionItems, "Tidak ada izin yang diminta")
                            }
                            AppDetailTab.ACTIVITIES -> {
                                appDetailListTab(context, "Daftar Aktivitas", loaded.activityItems, "Tidak ada aktivitas terdaftar")
                            }
                            AppDetailTab.SERVICES -> {
                                appDetailListTab(context, "Daftar Layanan", loaded.serviceItems, "Tidak ada layanan terdaftar")
                            }
                            AppDetailTab.RECEIVERS -> {
                                appDetailListTab(context, "Daftar Broadcast Receiver", loaded.receiverItems, "Tidak ada receiver terdaftar")
                            }
                            AppDetailTab.PROVIDERS -> {
                                appDetailListTab(context, "Daftar Content Provider", loaded.providerItems, "Tidak ada provider terdaftar")
                            }
                            AppDetailTab.SIGNATURES -> {
                                appDetailListTab(context, "Sertifikat Penandatanganan", loaded.signatureItems, "Sertifikat tidak tersedia")
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog Alasan Tidak Bisa Uninstall
    uninstallReasonDialog?.let { reason ->
        AlertDialog(
            onDismissRequest = { uninstallReasonDialog = null },
            title = { Text("Tidak Dapat Mencopot Pemasangan") },
            text = { Text(reason) },
            confirmButton = {
                TextButton(onClick = { uninstallReasonDialog = null }) {
                    Text("Tutup")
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
                        Text("Buka Info Sistem")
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
    item(key = "header_$title") {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 4.dp, bottom = ListItemDefaults.SegmentedGap)
        )
    }

    itemsIndexed(
        items = items,
        key = { index, item -> "${title}_${index}_${item.label}" }
    ) { index, item ->
        val shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size)
        val colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )

        SegmentedListItem(
            onClick = { /* Klik biasa tidak melakukan apa-apa agar aman saat scrolling */ },
            onLongClick = { copyToClipboard(context, item.label, item.value) },
            shapes = shapes,
            colors = colors,
            trailingContent = item.trailing?.let { tag ->
                {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (tag == "Diizinkan" || tag == "Diekspor") {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            },
            supportingContent = { Text(item.value) },
            content = { Text(item.label) }
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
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
        AppDetailItem("Versi Aplikasi", "${packageInfo?.versionName ?: "-"} ($versionCode)"),
        AppDetailItem("Target SDK", appInfo?.targetSdkVersion?.let { "API $it" } ?: "-"),
        AppDetailItem("Min SDK", appInfo?.minSdkVersion?.let { "API $it" } ?: "-"),
        AppDetailItem("Pertama Dipasang", firstInstall),
        AppDetailItem("Terakhir Diperbarui", lastUpdate),
        AppDetailItem("Sumber Pemasang", installerLabel)
    )

    val sourceDir = appInfo?.sourceDir ?: "-"
    val storageItems = listOf(
        AppDetailItem("Ukuran APK", app.sizeText),
        AppDetailItem("Tipe Aplikasi", if (app.isSystemApp) "Aplikasi Sistem" else "Aplikasi Pengguna"),
        AppDetailItem("Jalur APK", sourceDir),
        AppDetailItem("Direktori Data", appInfo?.dataDir ?: "-")
    )

    val isDebuggable = if (appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) "Ya" else "Tidak"
    val isEnabled = if (appInfo?.enabled == true) "Aktif" else "Nonaktif"
    val securityItems = listOf(
        AppDetailItem("Status Debuggable", isDebuggable),
        AppDetailItem("Status Aplikasi", isEnabled),
        AppDetailItem("UID Linux", appInfo?.uid?.toString() ?: "-")
    )

    val reqPermissions = packageInfo?.requestedPermissions.orEmpty()
    val reqFlags = packageInfo?.requestedPermissionsFlags ?: IntArray(0)
    val permissionItems = reqPermissions.mapIndexed { idx, perm ->
        val granted = (reqFlags.getOrNull(idx) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
        AppDetailItem(
            label = perm.substringAfterLast("."),
            value = perm,
            trailing = if (granted) "Diizinkan" else "Ditolak"
        )
    }

    val activityItems = packageInfo?.activities.orEmpty().map { info ->
        AppDetailItem(
            label = info.name.substringAfterLast("."),
            value = info.name,
            trailing = if (info.exported) "Diekspor" else "Privat"
        )
    }

    val serviceItems = packageInfo?.services.orEmpty().map { info ->
        AppDetailItem(
            label = info.name.substringAfterLast("."),
            value = info.name,
            trailing = if (info.exported) "Diekspor" else "Privat"
        )
    }

    val receiverItems = packageInfo?.receivers.orEmpty().map { info ->
        AppDetailItem(
            label = info.name.substringAfterLast("."),
            value = info.name,
            trailing = if (info.exported) "Diekspor" else "Privat"
        )
    }

    val providerItems = packageInfo?.providers.orEmpty().map { info ->
        AppDetailItem(
            label = info.name.substringAfterLast("."),
            value = "${info.name}\nAuthority: ${info.authority ?: "-"}",
            trailing = if (info.exported) "Diekspor" else "Privat"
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
                val prefix = if (signers.size > 1) "Sertifikat #${idx + 1} • " else ""
                add(AppDetailItem("${prefix}SHA-256", digestHex(bytes, "SHA-256")))
                add(AppDetailItem("${prefix}SHA-1", digestHex(bytes, "SHA-1")))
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
        Toast.makeText(context, "Aplikasi tidak memiliki antarmuka utama", Toast.LENGTH_SHORT).show()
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
        Toast.makeText(context, "Gagal memulai uninstaller", Toast.LENGTH_SHORT).show()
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
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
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
    context.startActivity(Intent.createChooser(sendIntent, "Bagikan $appName"))
}