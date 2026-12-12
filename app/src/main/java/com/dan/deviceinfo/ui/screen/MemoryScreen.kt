@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.format.Formatter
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale
private data class MemorySpecItem(
    val label: String,
    val value: String,
    val onClick: (() -> Unit)? = null
)

private data class MemoryInfoState(
    val ramItems: List<MemorySpecItem>,
    val internalItems: List<MemorySpecItem>,
    val swapItems: List<MemorySpecItem>,
    val externalItems: List<MemorySpecItem>
)

@Composable
fun MemoryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2000L)
            refreshTick++
        }
    }

    val state = remember(refreshTick) {
        readMemoryInfo(context)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        memorySpecSection(context = context, title = context.getString(R.string.memory_section_ram), items = state.ramItems)
        nativeAdSection(adUnitId = AdUnitIds.MEMORY)
        memorySpecSection(context = context, title = context.getString(R.string.memory_section_internal), items = state.internalItems)
        memorySpecSection(context = context, title = "Swap / Zram", items = state.swapItems)
        memorySpecSection(context = context, title = context.getString(R.string.memory_section_external), items = state.externalItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.memorySpecSection(
    context: Context,
    title: String,
    items: List<MemorySpecItem>,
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
        key = { index, item -> "${title}_${index}_${item.label}" }
    ) { index, item ->
        SegmentedListItem(
            onClick = item.onClick ?: {},
            onLongClick = { copyMemoryValue(context, item.label, item.value) },
            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            supportingContent = { Text(item.value) },
            content = { Text(item.label) }
        )
    }

    if (addBottomSpacer) {
        item(key = "spacer_$title") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }
    }
}

private fun copyMemoryValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readMemoryInfo(context: Context): MemoryInfoState {
    val activityManager = context.getSystemService(ActivityManager::class.java)
    val memInfo = ActivityManager.MemoryInfo()
    activityManager?.getMemoryInfo(memInfo)

    val procMem = readProcMemInfoKb()
    val totalRam = memInfo.totalMem
    val availRam = memInfo.availMem
    val usedRam = (totalRam - availRam).coerceAtLeast(0L)
    val ramPercent = formatPercent(usedRam, totalRam)
    val cachedRam = (procMem["Cached"] ?: 0L) * 1024L

    val ramItems = listOf(
        MemorySpecItem(context.getString(R.string.memory_item_ram_usage), ramPercent),
        MemorySpecItem(context.getString(R.string.memory_item_total_ram), Formatter.formatFileSize(context, totalRam)),
        MemorySpecItem(context.getString(R.string.memory_item_used), Formatter.formatFileSize(context, usedRam)),
        MemorySpecItem(context.getString(R.string.memory_item_cache), if (cachedRam > 0L) Formatter.formatFileSize(context, cachedRam) else "-"),
        MemorySpecItem(context.getString(R.string.memory_item_free), Formatter.formatFileSize(context, availRam)),
        MemorySpecItem(context.getString(R.string.memory_item_low_memory), if (memInfo.lowMemory) context.getString(R.string.battery_level_low) else context.getString(R.string.battery_level_normal))
    )

    val dataDir = Environment.getDataDirectory()
    val internalStat = StatFs(dataDir.path)
    val internalTotal = internalStat.totalBytes
    val internalAvail = internalStat.availableBytes
    val internalUsed = (internalTotal - internalAvail).coerceAtLeast(0L)

    val internalItems = listOf(
        MemorySpecItem(context.getString(R.string.memory_item_internal_usage), formatPercent(internalUsed, internalTotal)),
        MemorySpecItem(context.getString(R.string.memory_item_total_data), Formatter.formatFileSize(context, internalTotal)),
        MemorySpecItem(context.getString(R.string.memory_item_used), Formatter.formatFileSize(context, internalUsed)),
        MemorySpecItem(context.getString(R.string.memory_item_free), Formatter.formatFileSize(context, internalAvail)),
        MemorySpecItem(
            label = context.getString(R.string.memory_item_manage_storage),
            value = context.getString(R.string.memory_item_manage_storage_desc),
            onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
                }
            }
        )
    )

    val swapTotal = (procMem["SwapTotal"] ?: 0L) * 1024L
    val swapFree = (procMem["SwapFree"] ?: 0L) * 1024L
    val swapUsed = (swapTotal - swapFree).coerceAtLeast(0L)

    val swapItems = if (swapTotal > 0L) {
        listOf(
            MemorySpecItem(context.getString(R.string.memory_item_swap_usage), formatPercent(swapUsed, swapTotal)),
            MemorySpecItem(context.getString(R.string.memory_item_swap_total), Formatter.formatFileSize(context, swapTotal)),
            MemorySpecItem(context.getString(R.string.memory_item_used), Formatter.formatFileSize(context, swapUsed)),
            MemorySpecItem(context.getString(R.string.memory_item_free), Formatter.formatFileSize(context, swapFree))
        )
    } else {
        listOf(MemorySpecItem(context.getString(R.string.memory_item_swap_status), context.getString(R.string.memory_value_swap_inactive)))
    }

    val removableDir = context.getExternalFilesDirs(null)
        .filterNotNull()
        .firstOrNull { dir ->
            runCatching { Environment.isExternalStorageRemovable(dir) }.getOrDefault(false)
        }

    val externalItems = if (removableDir != null) {
        val extStat = runCatching { StatFs(removableDir.path) }.getOrNull()
        if (extStat != null && extStat.totalBytes > 0L) {
            val extTotal = extStat.totalBytes
            val extAvail = extStat.availableBytes
            val extUsed = (extTotal - extAvail).coerceAtLeast(0L)
            listOf(
                MemorySpecItem(context.getString(R.string.memory_item_external_usage), formatPercent(extUsed, extTotal)),
                MemorySpecItem(context.getString(R.string.memory_item_total_sd), Formatter.formatFileSize(context, extTotal)),
                MemorySpecItem(context.getString(R.string.memory_item_used), Formatter.formatFileSize(context, extUsed)),
                MemorySpecItem(context.getString(R.string.memory_item_free), Formatter.formatFileSize(context, extAvail))
            )
        } else {
            listOf(MemorySpecItem(context.getString(R.string.memory_item_sd_status), context.getString(R.string.memory_value_sd_unreadable)))
        }
    } else {
        listOf(MemorySpecItem(context.getString(R.string.memory_item_sd_status), context.getString(R.string.memory_value_sd_not_present)))
    }

    return MemoryInfoState(
        ramItems = ramItems,
        internalItems = internalItems,
        swapItems = swapItems,
        externalItems = externalItems
    )
}

private fun readProcMemInfoKb(): Map<String, Long> = runCatching {
    val result = mutableMapOf<String, Long>()
    File("/proc/meminfo").forEachLine { line ->
        val parts = line.split(":", limit = 2)
        if (parts.size == 2) {
            val key = parts[0].trim()
            val valueKb = parts[1].trim().split(Regex("\\s+")).firstOrNull()?.toLongOrNull()
            if (valueKb != null) {
                result[key] = valueKb
            }
        }
    }
    result
}.getOrDefault(emptyMap())

private fun formatPercent(used: Long, total: Long): String {
    if (total <= 0L) return "0.0%"
    val pct = (used.toDouble() / total.toDouble()) * 100.0
    return String.format(Locale.US, "%.1f%%", pct)
}