@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private data class BatterySpecItem(
    val label: String,
    val value: String
)

private data class BatteryBroadcastState(
    val health: String = "-",
    val levelPercent: Int = 0,
    val status: String = "-",
    val statusCode: Int = BatteryManager.BATTERY_STATUS_UNKNOWN,
    val powerSource: String = "-",
    val technology: String = "-",
    val temperatureCelsius: Double = 0.0,
    val voltageMv: Int = 0
)

private data class BatteryLiveState(
    val currentMa: Int = 0,
    val powerWatt: Double = 0.0,
    val chargeCounterMah: Int = 0,
    val estimatedCapacityMah: Int = 0,
    val chargeTimeRemaining: String = "-"
)

@Composable
fun BatteryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val batteryManager = remember { context.getSystemService(BatteryManager::class.java) }
    val systemCapacityMah = remember { readSystemDesignCapacity(context) }

    var broadcastState by remember { mutableStateOf(BatteryBroadcastState()) }
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent != null) {
                    broadcastState = parseBatteryIntent(intent)
                }
            }
        }
        val sticky = context.registerReceiver(
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        if (sticky != null) {
            broadcastState = parseBatteryIntent(sticky)
        }
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            refreshTick++
        }
    }

    val liveState = remember(broadcastState, refreshTick) {
        readLiveBatteryProperties(batteryManager, broadcastState)
    }

    val statusItems = listOf(
        BatterySpecItem("Kesehatan", broadcastState.health),
        BatterySpecItem("Level", "${broadcastState.levelPercent}%"),
        BatterySpecItem("Status", broadcastState.status),
        BatterySpecItem("Sumber Daya", broadcastState.powerSource),
        BatterySpecItem("Teknologi", broadcastState.technology),
        BatterySpecItem(
            label = "Suhu",
            value = String.format(Locale.US, "%.1f °C", broadcastState.temperatureCelsius)
        )
    )

    val powerItems = listOf(
        BatterySpecItem("Pengaliran", "${liveState.currentMa} mA"),
        BatterySpecItem(
            label = "Tenaga",
            value = String.format(Locale.US, "%.2f W", liveState.powerWatt)
        ),
        BatterySpecItem("Tegangan", "${broadcastState.voltageMv} mV"),
        BatterySpecItem("Waktu untuk Mengisi Daya", liveState.chargeTimeRemaining)
    )

    val capacityItems = listOf(
        BatterySpecItem(
            label = "Kapasitas (Terisi)",
            value = if (liveState.chargeCounterMah > 0) "${liveState.chargeCounterMah} mAh" else "-"
        ),
        BatterySpecItem(
            label = "Kapasitas (Perkiraan)",
            value = if (liveState.estimatedCapacityMah > 0) "${liveState.estimatedCapacityMah} mAh" else "-"
        ),
        BatterySpecItem(
            label = "Kapasitas (Sistem)",
            value = if (systemCapacityMah > 0) "$systemCapacityMah mAh" else "-"
        )
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        batterySpecSection(context = context, title = "Status Baterai", items = statusItems)
        batterySpecSection(context = context, title = "Arus & Daya (Live)", items = powerItems)
        batterySpecSection(context = context, title = "Kapasitas", items = capacityItems)
    }
}

private fun LazyListScope.batterySpecSection(
    context: Context,
    title: String,
    items: List<BatterySpecItem>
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
        val shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size)
        val colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )

        SegmentedListItem(
            onClick = { copyBatteryValue(context, item.label, item.value) },
            shapes = shapes,
            colors = colors,
            supportingContent = { Text(item.value) },
            content = { Text(item.label) }
        )
    }

    item(key = "spacer_$title") {
        Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
    }
}

private fun copyBatteryValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun parseBatteryIntent(intent: Intent): BatteryBroadcastState {
    val health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Baik"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Terlalu Panas"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Mati"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Tegangan Berlebih"
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Gagal"
        BatteryManager.BATTERY_HEALTH_COLD -> "Dingin"
        else -> "Tidak Diketahui"
    }

    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val levelPercent = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else 0

    val statusCode = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
    val status = when (statusCode) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Mengisi Daya"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Mengosongkan Daya"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Tidak Mengisi Daya"
        BatteryManager.BATTERY_STATUS_FULL -> "Penuh"
        else -> "Tidak Diketahui"
    }

    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    val powerSource = when {
        plugged == BatteryManager.BATTERY_PLUGGED_AC -> "Adaptor AC"
        plugged == BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Nirkabel (Wireless)"
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            plugged == BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
        else -> "Baterai"
    }

    val technology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
        ?.takeIf { it.isNotBlank() }
        ?: "-"

    val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
    val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)

    return BatteryBroadcastState(
        health = health,
        levelPercent = levelPercent,
        status = status,
        statusCode = statusCode,
        powerSource = powerSource,
        technology = technology,
        temperatureCelsius = tempTenths / 10.0,
        voltageMv = voltageMv
    )
}

private fun readLiveBatteryProperties(
    batteryManager: BatteryManager?,
    broadcast: BatteryBroadcastState
): BatteryLiveState {
    if (batteryManager == null) return BatteryLiveState()

    val currentMicroAmps = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    val currentMa = if (currentMicroAmps != Int.MIN_VALUE) currentMicroAmps / 1000 else 0
    val powerWatt = (currentMa.toDouble() * broadcast.voltageMv.toDouble()) / 1_000_000.0

    val chargeCounterMicroAh = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
    val chargeCounterMah = if (chargeCounterMicroAh > 0) chargeCounterMicroAh / 1000 else 0
    val estimatedCapacityMah = if (chargeCounterMah > 0 && broadcast.levelPercent > 0) {
        ((chargeCounterMah * 100.0) / broadcast.levelPercent).roundToInt()
    } else {
        0
    }

    val chargeTimeRemaining = when (broadcast.statusCode) {
        BatteryManager.BATTERY_STATUS_CHARGING -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val remainingMs = batteryManager.computeChargeTimeRemaining()
                if (remainingMs > 0) formatDurationMs(remainingMs) else "Menghitung..."
            } else {
                "Mengisi Daya"
            }
        }
        BatteryManager.BATTERY_STATUS_FULL -> "Penuh"
        else -> "Mengosongkan Daya"
    }

    return BatteryLiveState(
        currentMa = currentMa,
        powerWatt = powerWatt,
        chargeCounterMah = chargeCounterMah,
        estimatedCapacityMah = estimatedCapacityMah,
        chargeTimeRemaining = chargeTimeRemaining
    )
}

private fun readSystemDesignCapacity(context: Context): Int = runCatching {
    val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
    val constructor = powerProfileClass.getConstructor(Context::class.java)
    val instance = constructor.newInstance(context)
    val method = powerProfileClass.getMethod("getBatteryCapacity")
    (method.invoke(instance) as Double).roundToInt()
}.getOrDefault(0)

private fun formatDurationMs(millis: Long): String {
    val totalMinutes = (millis / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0) "${hours}j ${minutes}m" else "$minutes menit"
}