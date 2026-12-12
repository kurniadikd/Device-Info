@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.deviceinfo.ui.screen

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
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
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt
private data class BatterySpecItem(
    val label: String,
    val value: String,
    val infoTooltip: String? = null
)

private data class BatteryBroadcastState(
    val health: String = "-",
    val levelPercent: Int = 0,
    val capacityLevel: String? = null,
    val status: String = "-",
    val statusCode: Int = BatteryManager.BATTERY_STATUS_UNKNOWN,
    val powerSource: String = "-",
    val technology: String = "-",
    val temperatureCelsius: Double = 0.0,
    val voltageMv: Int = 0,
    val cycleCount: Int = -1
)

private data class BatteryLiveState(
    val currentNowMa: Int = 0,
    val currentAvgMa: Int? = null,
    val powerWatt: Double = 0.0,
    val chargeCounterMah: Int = 0,
    val estimatedCapacityMah: Int = 0,
    val energyRemainingWh: Double? = null,
    val chargeTimeRemaining: String = "-"
)

@Composable
fun BatteryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val batteryManager = remember { context.getSystemService(BatteryManager::class.java) }
    val powerManager = remember { context.getSystemService(PowerManager::class.java) }
    val systemCapacityMah = remember { readSystemDesignCapacity(context) }

    var broadcastState by remember { mutableStateOf(BatteryBroadcastState()) }
    var isPowerSaveMode by remember { mutableStateOf(powerManager?.isPowerSaveMode == true) }
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(context, powerManager) {
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent != null) {
                    broadcastState = parseBatteryIntent(intent)
                }
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        if (sticky != null) {
            broadcastState = parseBatteryIntent(sticky)
        }

        val powerSaveReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                isPowerSaveMode = powerManager?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(
            context,
            powerSaveReceiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )

        onDispose {
            context.unregisterReceiver(batteryReceiver)
            context.unregisterReceiver(powerSaveReceiver)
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

    val healthPercentText = if (liveState.estimatedCapacityMah > 0 && systemCapacityMah > 0) {
        val estimated = ((liveState.estimatedCapacityMah * 100.0) / systemCapacityMah)
            .roundToInt()
            .coerceIn(1, 100)
        "~$estimated%"
    } else {
        "-"
    }

    val statusItems = listOf(
        BatterySpecItem("Kesehatan", broadcastState.health),
        BatterySpecItem(
            label = "Level",
            value = broadcastState.capacityLevel?.let { "${broadcastState.levelPercent}% • $it" }
                ?: "${broadcastState.levelPercent}%"
        ),
        BatterySpecItem("Status", broadcastState.status),
        BatterySpecItem("Sumber Daya", broadcastState.powerSource),
        BatterySpecItem("Teknologi", broadcastState.technology),
        BatterySpecItem(
            label = "Suhu",
            value = String.format(Locale.US, "%.1f °C", broadcastState.temperatureCelsius)
        ),
        BatterySpecItem("Penghemat Baterai", if (isPowerSaveMode) "Aktif" else "Nonaktif")
    )

    val powerItems = buildList {
        add(BatterySpecItem("Arus Sesaat", formatCurrentMa(liveState.currentNowMa)))
        liveState.currentAvgMa?.let { avg ->
            add(
                BatterySpecItem(
                    label = "Arus Rata-rata",
                    value = formatCurrentMa(avg),
                    infoTooltip = "Nilai rata-rata aliran arus listrik untuk membaca kestabilan pengisian atau konsumsi daya."
                )
            )
        }
        add(
            BatterySpecItem(
                label = "Daya",
                value = formatPowerWatt(liveState.powerWatt)
            )
        )
        add(BatterySpecItem("Tegangan", "${broadcastState.voltageMv} mV"))
        add(BatterySpecItem("Estimasi Waktu", liveState.chargeTimeRemaining))
    }

    val capacityItems = buildList {
        add(
            BatterySpecItem(
                label = "Kesehatan Baterai",
                value = healthPercentText,
                infoTooltip = "Perkiraan dari rasio perkiraan kapasitas penuh saat ini terhadap kapasitas desain pabrik. Android membatasi akses persentase kesehatan asli hanya untuk sistem."
            )
        )
        if (broadcastState.cycleCount >= 0) {
            add(BatterySpecItem("Siklus Pengisian", "${broadcastState.cycleCount} kali"))
        }
        add(
            BatterySpecItem(
                label = "Muatan Tersisa",
                value = if (liveState.chargeCounterMah > 0) "${liveState.chargeCounterMah} mAh" else "-",
                infoTooltip = "Jumlah muatan listrik yang masih tersimpan di baterai saat ini berdasarkan sensor pengukur daya."
            )
        )
        add(
            BatterySpecItem(
                label = "Perkiraan Kapasitas",
                value = if (liveState.estimatedCapacityMah > 0) "${liveState.estimatedCapacityMah} mAh" else "-",
                infoTooltip = "Estimasi kapasitas penuh baterai saat ini yang dihitung dari muatan tersisa dibagi persentase level baterai."
            )
        )
        add(
            BatterySpecItem(
                label = "Kapasitas Desain",
                value = if (systemCapacityMah > 0) "$systemCapacityMah mAh" else "-",
                infoTooltip = "Kapasitas standar baterai bawaan pabrik yang tercatat pada profil daya sistem."
            )
        )
        liveState.energyRemainingWh?.let { wh ->
            add(
                BatterySpecItem(
                    label = "Sisa Energi",
                    value = String.format(Locale.US, "%.2f Wh", wh)
                )
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        batterySpecSection(context = context, title = "Status Baterai", items = statusItems)
        batterySpecSection(context = context, title = "Arus & Daya", items = powerItems)
        batterySpecSection(context = context, title = "Kapasitas & Kesehatan", items = capacityItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.batterySpecSection(
    context: Context,
    title: String,
    items: List<BatterySpecItem>,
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
            onClick = { copyBatteryValue(context, item.label, item.value) },
            onLongClick = { copyBatteryValue(context, item.label, item.value) },
            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            supportingContent = { Text(item.value) },
            trailingContent = item.infoTooltip?.let { tooltip ->
                {
                    BatteryInfoTooltipButton(
                        title = item.label,
                        description = tooltip
                    )
                }
            },
            content = { Text(item.label) }
        )
    }

    if (addBottomSpacer) {
        item(key = "spacer_$title") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }
    }
}

@Composable
private fun BatteryInfoTooltipButton(
    title: String,
    description: String
) {
    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            TooltipAnchorPosition.Above
        ),
        tooltip = {
            RichTooltip(
                title = { Text(title) }
            ) {
                Text(description)
            }
        },
        state = tooltipState
    ) {
        IconToggleButton(
            checked = tooltipState.isVisible,
            onCheckedChange = { shouldShow ->
                scope.launch {
                    if (shouldShow) tooltipState.show() else tooltipState.dismiss()
                }
            },
            shapes = IconButtonDefaults.toggleableShapes()
        ) {
            MaterialSymbol.Outlined.Rounded(
                icon = "info",
                size = 20.dp
            )
        }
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
        BatteryManager.BATTERY_HEALTH_DEAD -> "Rusak"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Tegangan Berlebih"
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Gagal"
        BatteryManager.BATTERY_HEALTH_COLD -> "Terlalu Dingin"
        else -> "Tidak Diketahui"
    }

    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val levelPercent = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else 0

    val capacityLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
        when (intent.getIntExtra(BatteryManager.EXTRA_CAPACITY_LEVEL, BatteryManager.BATTERY_CAPACITY_LEVEL_UNKNOWN)) {
            BatteryManager.BATTERY_CAPACITY_LEVEL_CRITICAL -> "Kritis"
            BatteryManager.BATTERY_CAPACITY_LEVEL_LOW -> "Rendah"
            BatteryManager.BATTERY_CAPACITY_LEVEL_NORMAL -> "Normal"
            BatteryManager.BATTERY_CAPACITY_LEVEL_HIGH -> "Tinggi"
            BatteryManager.BATTERY_CAPACITY_LEVEL_FULL -> "Penuh"
            else -> null
        }
    } else {
        null
    }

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
        plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Nirkabel"
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            plugged == BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
        else -> "Baterai"
    }

    val technology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
        ?.takeIf { it.isNotBlank() }
        ?: "-"

    val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
    val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
    val cycleCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        intent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)
    } else {
        -1
    }

    return BatteryBroadcastState(
        health = health,
        levelPercent = levelPercent,
        capacityLevel = capacityLevel,
        status = status,
        statusCode = statusCode,
        powerSource = powerSource,
        technology = technology,
        temperatureCelsius = tempTenths / 10.0,
        voltageMv = voltageMv,
        cycleCount = cycleCount
    )
}

private fun readLiveBatteryProperties(
    batteryManager: BatteryManager?,
    broadcast: BatteryBroadcastState
): BatteryLiveState {
    if (batteryManager == null) return BatteryLiveState()

    val currentNowMicroAmps = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    val currentNowMa = if (currentNowMicroAmps != Int.MIN_VALUE) currentNowMicroAmps / 1000 else 0

    val currentAvgMicroAmps = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
    val currentAvgMa = if (currentAvgMicroAmps != Int.MIN_VALUE && currentAvgMicroAmps != 0) {
        currentAvgMicroAmps / 1000
    } else {
        null
    }

    val powerWatt = (currentNowMa.toDouble() * broadcast.voltageMv.toDouble()) / 1_000_000.0

    val chargeCounterMicroAh = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
    val chargeCounterMah = if (chargeCounterMicroAh > 0) chargeCounterMicroAh / 1000 else 0
    val estimatedCapacityMah = if (chargeCounterMah > 0 && broadcast.levelPercent > 0) {
        ((chargeCounterMah * 100.0) / broadcast.levelPercent).roundToInt()
    } else {
        0
    }

    val energyCounterNwh = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER)
    val energyRemainingWh = if (energyCounterNwh > 0L && energyCounterNwh != Long.MIN_VALUE) {
        energyCounterNwh / 1_000_000_000.0
    } else {
        null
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
        currentNowMa = currentNowMa,
        currentAvgMa = currentAvgMa,
        powerWatt = powerWatt,
        chargeCounterMah = chargeCounterMah,
        estimatedCapacityMah = estimatedCapacityMah,
        energyRemainingWh = energyRemainingWh,
        chargeTimeRemaining = chargeTimeRemaining
    )
}

private fun formatCurrentMa(ma: Int): String = if (ma > 0) "+$ma mA" else "$ma mA"

private fun formatPowerWatt(watt: Double): String = when {
    watt > 0.005 -> String.format(Locale.US, "+%.2f W", watt)
    watt < -0.005 -> String.format(Locale.US, "%.2f W", watt)
    else -> "0.00 W"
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