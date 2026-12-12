@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.text.format.Formatter
import android.view.Display
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
import com.dan.deviceinfo.ui.navigation.DeviceInfoTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class DashboardItem(
    val title: String,
    val supporting: String? = null,
    val trailing: String? = null,
    val onClick: (() -> Unit)? = null
) {
    val copyableText: String
        get() = listOfNotNull(supporting, trailing).joinToString(" • ").ifEmpty { title }
}

private data class DashboardStaticInfo(
    val coreCount: Int,
    val displaySummary: String,
    val sensorCount: Int,
    val appCount: Int
)

private data class DashboardLiveInfo(
    val ramSupporting: String = "-",
    val ramPercent: String = "-",
    val storageSupporting: String = "-",
    val storagePercent: String = "-",
    val batterySupporting: String = "-",
    val batteryPercent: String = "-",
    val coreFrequencies: List<String> = emptyList()
)

@Composable
fun DashboardScreen(
    onNavigateToTab: (DeviceInfoTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val staticInfo = remember { readDashboardStaticInfo(context) }
    var liveInfo by remember { mutableStateOf(DashboardLiveInfo()) }

    LaunchedEffect(staticInfo.coreCount) {
        while (true) {
            liveInfo = withContext(Dispatchers.IO) {
                readDashboardLiveInfo(context, staticInfo.coreCount)
            }
            delay(1000L)
        }
    }

    val systemItems = listOf(
        DashboardItem(
            title = stringResource(R.string.dashboard_item_ram),
            supporting = liveInfo.ramSupporting,
            trailing = liveInfo.ramPercent
        ),
        DashboardItem(
            title = stringResource(R.string.dashboard_item_storage),
            supporting = liveInfo.storageSupporting,
            trailing = liveInfo.storagePercent,
            onClick = { onNavigateToTab(DeviceInfoTab.MEMORY) }
        ),
        DashboardItem(
            title = stringResource(R.string.dashboard_item_battery),
            supporting = liveInfo.batterySupporting,
            trailing = liveInfo.batteryPercent,
            onClick = { onNavigateToTab(DeviceInfoTab.BATTERY) }
        )
    )

    val cpuItems = (0 until staticInfo.coreCount).map { core ->
        DashboardItem(
            title = context.getString(R.string.dashboard_item_core, core),
            trailing = liveInfo.coreFrequencies.getOrElse(core) { "-" }
        )
    }

    val overviewItems = listOf(
        DashboardItem(
            title = stringResource(R.string.dashboard_item_test),
            supporting = stringResource(R.string.dashboard_item_test_desc),
            onClick = { onNavigateToTab(DeviceInfoTab.TESTS) }
        ),
        DashboardItem(
            title = stringResource(R.string.dashboard_item_display),
            supporting = staticInfo.displaySummary,
            onClick = { onNavigateToTab(DeviceInfoTab.DISPLAY) }
        ),
        DashboardItem(
            title = stringResource(R.string.dashboard_item_sensor),
            trailing = staticInfo.sensorCount.toString(),
            onClick = { onNavigateToTab(DeviceInfoTab.SENSORS) }
        ),
        DashboardItem(
            title = stringResource(R.string.dashboard_item_all_apps),
            trailing = staticInfo.appCount.toString(),
            onClick = { onNavigateToTab(DeviceInfoTab.APPS) }
        )
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        segmentedSection(context = context, title = context.getString(R.string.dashboard_section_system), items = systemItems)
        nativeAdSection(adUnitId = AdUnitIds.DASHBOARD)
        segmentedSection(context = context, title = context.getString(R.string.dashboard_section_cpu), items = cpuItems)
        segmentedSection(context = context, title = context.getString(R.string.dashboard_section_overview), items = overviewItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.segmentedSection(
    context: Context,
    title: String,
    items: List<DashboardItem>,
    addBottomSpacer: Boolean = true
) {
    item(key = "header_$title") {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(
                PaddingValues(
                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
                    bottom = ListItemDefaults.SegmentedGap
                )
            )
        )
    }

    itemsIndexed(
        items = items,
        key = { index, item -> "${title}_${index}_${item.title}" }
    ) { index, item ->
        SegmentedListItem(
            onClick = item.onClick ?: {},
            onLongClick = { copyDashboardValue(context, item.title, item.copyableText) },
            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            supportingContent = item.supporting?.let { { Text(it) } },
            trailingContent = item.trailing?.let {
                {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            content = { Text(item.title) }
        )
    }

    if (addBottomSpacer) {
        item(key = "spacer_$title") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }
    }
}

private fun copyDashboardValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readDashboardStaticInfo(context: Context): DashboardStaticInfo {
    val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    val metrics = context.resources.displayMetrics
    val windowManager = context.getSystemService(WindowManager::class.java)
    val displayManager = context.getSystemService(DisplayManager::class.java)
    val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)

    val (widthPx, heightPx) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && windowManager != null) {
        val bounds = windowManager.maximumWindowMetrics.bounds
        bounds.width() to bounds.height()
    } else {
        metrics.widthPixels to metrics.heightPixels
    }

    val maxDim = maxOf(widthPx, heightPx)
    val minDim = minOf(widthPx, heightPx)
    val wInch = if (metrics.xdpi > 0f) widthPx / metrics.xdpi else 0f
    val hInch = if (metrics.ydpi > 0f) heightPx / metrics.ydpi else 0f
    val inches = hypot(wInch.toDouble(), hInch.toDouble())
    val hz = display?.mode?.refreshRate?.roundToInt() ?: 60
    val displaySummary = String.format(Locale.US, "%d x %d • %.1f\" | %d Hz", maxDim, minDim, inches, hz)

    val sensorCount = context.getSystemService(SensorManager::class.java)
        ?.getSensorList(Sensor.TYPE_ALL)
        ?.size
        ?: 0

    val appCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching {
            context.packageManager.getInstalledPackages(PackageManager.PackageInfoFlags.of(0)).size
        }.getOrDefault(0)
    } else {
        context.getSystemService(LauncherApps::class.java)
            ?.getActivityList(null, Process.myUserHandle())
            ?.distinctBy { it.applicationInfo.packageName }
            ?.size
            ?: 0
    }

    return DashboardStaticInfo(
        coreCount = coreCount,
        displaySummary = displaySummary,
        sensorCount = sensorCount,
        appCount = appCount
    )
}

private fun readDashboardLiveInfo(context: Context, coreCount: Int): DashboardLiveInfo {
    val am = context.getSystemService(ActivityManager::class.java)
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)

    val totalRam = memInfo.totalMem
    val availRam = memInfo.availMem
    val usedRam = (totalRam - availRam).coerceAtLeast(0L)
    val ramPct = if (totalRam > 0L) ((usedRam * 100.0) / totalRam).roundToInt() else 0
    val ramSupporting = context.getString(
        R.string.dashboard_ram_supporting,
        Formatter.formatFileSize(context, usedRam),
        Formatter.formatFileSize(context, availRam),
        Formatter.formatFileSize(context, totalRam)
    )

    val statFs = StatFs(Environment.getDataDirectory().path)
    val totalStorage = statFs.totalBytes
    val availStorage = statFs.availableBytes
    val usedStorage = (totalStorage - availStorage).coerceAtLeast(0L)
    val storagePct = if (totalStorage > 0L) ((usedStorage * 100.0) / totalStorage).roundToInt() else 0
    val storageSupporting = context.getString(
        R.string.dashboard_storage_supporting,
        Formatter.formatFileSize(context, availStorage),
        Formatter.formatFileSize(context, totalStorage)
    )

    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
    val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
    val batterySupporting = context.getString(
        R.string.dashboard_battery_supporting,
        voltageMv,
        tempC
    )

    val coreFreqs = (0 until coreCount).map { core ->
        val freqKhz = runCatching {
            val file = File("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq")
            if (file.canRead()) file.readText().trim().toLongOrNull() else null
        }.getOrNull()
        if (freqKhz != null) context.getString(R.string.dashboard_core_freq, freqKhz / 1000)
        else context.getString(R.string.dashboard_idle)
    }

    return DashboardLiveInfo(
        ramSupporting = ramSupporting,
        ramPercent = "$ramPct%",
        storageSupporting = storageSupporting,
        storagePercent = "$storagePct%",
        batterySupporting = batterySupporting,
        batteryPercent = "$batteryPct%",
        coreFrequencies = coreFreqs
    )
}