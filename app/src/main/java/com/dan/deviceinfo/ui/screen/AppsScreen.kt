@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import androidx.core.graphics.drawable.toBitmap
import com.dan.deviceinfo.ads.AdUnitIds
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.dan.deviceinfo.ui.components.AppDetailBottomSheet
import com.dan.deviceinfo.ui.components.nativeAdSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private enum class AppFilter(@androidx.annotation.StringRes val labelRes: Int) {
    USER(R.string.apps_filter_user),
    SYSTEM(R.string.apps_filter_system),
    ALL(R.string.apps_filter_all)
}

// Dibuat public agar dapat diakses oleh AppDetailBottomSheet
data class InstalledAppEntry(
    val name: String,
    val packageName: String,
    val version: String,
    val sizeText: String,
    val targetSdk: Int,
    val isSystemApp: Boolean
) {
    val fullCopyText: (Context) -> String
        get() = { context ->
            context.getString(R.string.app_copy_format, name, packageName, version, sizeText, targetSdk)
        }
}

@Composable
fun AppsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var allApps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedFilter by rememberSaveable { mutableStateOf(AppFilter.USER) }
    var selectedApp by remember { mutableStateOf<InstalledAppEntry?>(null) }

    LaunchedEffect(Unit) {
        allApps = withContext(Dispatchers.IO) { readInstalledApps(context) }
        isLoading = false
    }

    val filteredApps = remember(allApps, selectedFilter) {
        when (selectedFilter) {
            AppFilter.USER -> allApps.filter { !it.isSystemApp }
            AppFilter.SYSTEM -> allApps.filter { it.isSystemApp }
            AppFilter.ALL -> allApps
        }
    }

    val itemColors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    )

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(ListItemDefaults.ContentPadding),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                AppFilter.entries.forEachIndexed { index, filter ->
                    ToggleButton(
                        checked = selectedFilter == filter,
                        onCheckedChange = { selectedFilter = filter },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            AppFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { role = Role.RadioButton }
                    ) {
                        Text(context.getString(filter.labelRes), maxLines = 1)
                    }
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularWavyProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = ListItemDefaults.ContentPadding,
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
                ) {
                    nativeAdSection(adUnitId = AdUnitIds.APPS)

                    item(key = "header_count") {
                        Text(
                            text = context.getString(R.string.apps_header_count, context.getString(selectedFilter.labelRes), filteredApps.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(
                                PaddingValues(bottom = ListItemDefaults.SegmentedGap)
                            )
                        )
                    }

                    itemsIndexed(
                        items = filteredApps,
                        key = { _, app -> app.packageName }
                    ) { index, app ->
                        val appIcon by produceState<ImageBitmap?>(
                            initialValue = null,
                            key1 = app.packageName
                        ) {
                            value = withContext(Dispatchers.IO) {
                                runCatching {
                                    context.packageManager
                                        .getApplicationIcon(app.packageName)
                                        .toBitmap(width = 96, height = 96)
                                        .asImageBitmap()
                                }.getOrNull()
                            }
                        }

                        SegmentedListItem(
                            onClick = { selectedApp = app },
                            onLongClick = { copyAppValue(context, app.name, app.fullCopyText(context)) },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = filteredApps.size
                            ),
                            colors = itemColors,
                            leadingContent = {
                                val icon = appIcon
                                if (icon != null) {
                                    Image(
                                        bitmap = icon,
                                        contentDescription = app.name,
                                        modifier = Modifier.size(40.dp)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(40.dp))
                                }
                            },
                            supportingContent = {
                                Text(context.getString(R.string.apps_version_api, app.packageName, app.version, app.targetSdk))
                            },
                            trailingContent = {
                                Text(
                                    text = app.sizeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            content = { Text(app.name) }
                        )
                    }
                }
            }
        }

        // 4. MUNCULKAN BOTTOM SHEET KETIKA SALAH SATU APLIKASI DIKETUK
        selectedApp?.let { targetApp ->
            AppDetailBottomSheet(
                app = targetApp,
                onDismiss = { selectedApp = null }
            )
        }
    }
}

private fun copyAppValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readInstalledApps(context: Context): List<InstalledAppEntry> {
    val pm = context.packageManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val packages = runCatching {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
        }.getOrDefault(emptyList())

        return packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            val label = appInfo.loadLabel(pm).toString().ifBlank { pkg.packageName }
            val versionName = pkg.versionName ?: "-"
            val versionText = "$versionName (${pkg.longVersionCode})"
            val sizeBytes = runCatching { File(appInfo.sourceDir).length() }.getOrDefault(0L)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            InstalledAppEntry(
                name = label,
                packageName = pkg.packageName,
                version = versionText,
                sizeText = Formatter.formatFileSize(context, sizeBytes),
                targetSdk = appInfo.targetSdkVersion,
                isSystemApp = isSystem
            )
        }.sortedBy { it.name.lowercase() }
    }

    val launcherApps = context.getSystemService(LauncherApps::class.java)
    val activities = launcherApps?.getActivityList(null, Process.myUserHandle()).orEmpty()
    return activities
        .distinctBy { it.applicationInfo.packageName }
        .map { activity ->
            val appInfo = activity.applicationInfo
            val sizeBytes = runCatching { File(appInfo.sourceDir).length() }.getOrDefault(0L)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            InstalledAppEntry(
                name = activity.label.toString(),
                packageName = appInfo.packageName,
                version = "-",
                sizeText = Formatter.formatFileSize(context, sizeBytes),
                targetSdk = appInfo.targetSdkVersion,
                isSystemApp = isSystem
            )
        }
        .sortedBy { it.name.lowercase() }
}