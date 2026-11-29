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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.dan.deviceinfo.ui.screen.InstalledAppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class AppDetailItem(
    val label: String,
    val value: String
)

private data class FullAppDetail(
    val versionName: String,
    val versionCode: String,
    val targetSdk: String,
    val minSdk: String,
    val firstInstallTime: String,
    val lastUpdateTime: String,
    val installerSource: String,
    val sourceDir: String,
    val dataDir: String,
    val isDebuggable: String,
    val isEnabled: String,
    val activitiesCount: Int,
    val servicesCount: Int,
    val receiversCount: Int,
    val permissionsCount: Int,
    val permissionsList: List<String>
)

@Composable
fun AppDetailBottomSheet(
    app: InstalledAppEntry,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val details = remember(app.packageName) { readFullAppDetails(context, app.packageName) }

    // Launcher SAF: Memungkinkan pengguna memilih folder & menyimpan file APK
    val extractApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { targetUri ->
        if (targetUri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                val sourcePath = details.sourceDir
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            // 1. HEADER APLIKASI
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (appIcon != null) {
                    Image(
                        bitmap = appIcon!!,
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

            // 2. ACTION BUTTONS: UKURAN TERKECIL NATIVE (ExtraSmall) + SHAPE MORPH + FULL SCROLLABLE (NO OVERFLOW BUTTON)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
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
                        val fileName = "${cleanName}_${details.versionName}.apk"
                        extractApkLauncher.launch(fileName)
                    },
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

                FilledTonalButton(
                    onClick = { uninstallApp(context, app.packageName, app.isSystemApp) },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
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

            Spacer(modifier = Modifier.height(12.dp))

            // 3. DAFTAR DETAIL LENGKAP (SEGMENTED LIST ITEM)
            val versionItems = listOf(
                AppDetailItem("Versi Aplikasi", "${details.versionName} (${details.versionCode})"),
                AppDetailItem("Target SDK", details.targetSdk),
                AppDetailItem("Min SDK", details.minSdk),
                AppDetailItem("Pertama Dipasang", details.firstInstallTime),
                AppDetailItem("Terakhir Diperbarui", details.lastUpdateTime),
                AppDetailItem("Sumber Pemasang", details.installerSource)
            )

            val storageItems = listOf(
                AppDetailItem("Ukuran APK", app.sizeText),
                AppDetailItem("Tipe Aplikasi", if (app.isSystemApp) "Aplikasi Sistem" else "Aplikasi Pengguna"),
                AppDetailItem("Jalur APK", details.sourceDir),
                AppDetailItem("Direktori Data", details.dataDir)
            )

            val componentItems = listOf(
                AppDetailItem("Status Debuggable", details.isDebuggable),
                AppDetailItem("Status Aplikasi", details.isEnabled),
                AppDetailItem("Jumlah Aktivitas", "${details.activitiesCount} Activity"),
                AppDetailItem("Jumlah Layanan", "${details.servicesCount} Service"),
                AppDetailItem("Jumlah Broadcast Receiver", "${details.receiversCount} Receiver"),
                AppDetailItem("Total Izin Diminta", "${details.permissionsCount} Izin")
            )

            val permissionItems = details.permissionsList.map { perm ->
                AppDetailItem(
                    label = perm.substringAfterLast("."),
                    value = perm
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                appDetailSection(context, "Versi & Kompatibilitas", versionItems)
                appDetailSection(context, "File & Penyimpanan", storageItems)
                appDetailSection(context, "Komponen & Keamanan", componentItems)
                if (permissionItems.isNotEmpty()) {
                    appDetailSection(context, "Izin yang Diminta (${permissionItems.size})", permissionItems)
                }
            }
        }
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
            modifier = Modifier.padding(top = 8.dp, bottom = ListItemDefaults.SegmentedGap)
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
            onClick = { copyToClipboard(context, item.label, item.value) },
            shapes = shapes,
            colors = colors,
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

private fun readFullAppDetails(context: Context, packageName: String): FullAppDetail {
    val pm = context.packageManager
    val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

    val packageInfo = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(
                    (PackageManager.GET_PERMISSIONS or
                        PackageManager.GET_ACTIVITIES or
                        PackageManager.GET_SERVICES or
                        PackageManager.GET_RECEIVERS).toLong()
                )
            )
        } else {
            pm.getPackageInfo(
                packageName,
                PackageManager.GET_PERMISSIONS or
                    PackageManager.GET_ACTIVITIES or
                    PackageManager.GET_SERVICES or
                    PackageManager.GET_RECEIVERS
            )
        }
    }.getOrNull()

    val appInfo = packageInfo?.applicationInfo

    val installer = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            pm.getInstallerPackageName(packageName)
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

    val isDebuggable = if (appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) "Ya" else "Tidak"
    val isEnabled = if (appInfo?.enabled == true) "Aktif" else "Nonaktif"

    val permissions = packageInfo?.requestedPermissions?.toList().orEmpty()

    return FullAppDetail(
        versionName = packageInfo?.versionName ?: "-",
        versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo?.longVersionCode?.toString() ?: "-"
        } else {
            "-"
        },
        targetSdk = appInfo?.targetSdkVersion?.let { "API $it" } ?: "-",
        minSdk = appInfo?.minSdkVersion?.let { "API $it" } ?: "-",
        firstInstallTime = firstInstall,
        lastUpdateTime = lastUpdate,
        installerSource = installerLabel,
        sourceDir = appInfo?.sourceDir ?: "-",
        dataDir = appInfo?.dataDir ?: "-",
        isDebuggable = isDebuggable,
        isEnabled = isEnabled,
        activitiesCount = packageInfo?.activities?.size ?: 0,
        servicesCount = packageInfo?.services?.size ?: 0,
        receiversCount = packageInfo?.receivers?.size ?: 0,
        permissionsCount = permissions.size,
        permissionsList = permissions
    )
}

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
            data = Uri.parse("package:$packageName")
        }
        context.startActivity(intent)
    }.recoverCatching {
        val intent = Intent(Settings.ACTION_DATA_USAGE_SETTINGS)
        context.startActivity(intent)
    }.recoverCatching {
        openAppSystemSettings(context, packageName)
    }
}

private fun uninstallApp(context: Context, packageName: String, isSystemApp: Boolean) {
    if (isSystemApp) {
        Toast.makeText(
            context,
            "Aplikasi sistem tidak dapat dicopot. Anda dapat menonaktifkannya di Info Sistem.",
            Toast.LENGTH_LONG
        ).show()
        openAppSystemSettings(context, packageName)
        return
    }
    runCatching {
        val uninstallIntent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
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