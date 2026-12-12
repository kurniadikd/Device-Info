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
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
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
                    broadcastState = parseBatteryIntent(context, intent)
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
            broadcastState = parseBatteryIntent(context, sticky)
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
        readLiveBatteryProperties(context, batteryManager, broadcastState)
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
        BatterySpecItem(stringResource(R.string.battery_item_health), broadcastState.health),
        BatterySpecItem(
            label = stringResource(R.string.battery_item_level),
            value = broadcastState.capacityLevel?.let { "${broadcastState.levelPercent}% • $it" }
                ?: "${broadcastState.levelPercent}%"
        ),
        BatterySpecItem(stringResource(R.string.battery_item_status), broadcastState.status),
        BatterySpecItem(stringResource(R.string.battery_item_power_source), broadcastState.powerSource),
        BatterySpecItem(stringResource(R.string.battery_item_technology), broadcastState.technology),
        BatterySpecItem(
            label = stringResource(R.string.battery_item_temperature),
            value = String.format(Locale.US, "%.1f °C", broadcastState.temperatureCelsius)
        ),
        BatterySpecItem(stringResource(R.string.battery_item_power_saver), if (isPowerSaveMode) context.getString(R.string.status_active) else context.getString(R.string.status_inactive))
    )

    val powerItems = buildList {
        add(BatterySpecItem(stringResource(R.string.battery_item_current_now), formatCurrentMa(liveState.currentNowMa)))
        liveState.currentAvgMa?.let { avg ->
            add(
                BatterySpecItem(
                    label = stringResource(R.string.battery_item_current_avg),
                    value = formatCurrentMa(avg),
                    infoTooltip = context.getString(R.string.battery_tooltip_current_avg)
                )
            )
        }
        add(
            BatterySpecItem(
                label = stringResource(R.string.battery_item_power),
                value = formatPowerWatt(liveState.powerWatt)
            )
        )
        add(BatterySpecItem(stringResource(R.string.battery_item_voltage), "${broadcastState.voltageMv} mV"))
        add(BatterySpecItem(stringResource(R.string.battery_item_estimated_time), liveState.chargeTimeRemaining))
    }

    val capacityItems = buildList {
        add(
            BatterySpecItem(
                label = stringResource(R.string.battery_item_health_percent),
                value = healthPercentText,
                infoTooltip = context.getString(R.string.battery_tooltip_health)
            )
        )
        if (broadcastState.cycleCount >= 0) {
            add(BatterySpecItem(stringResource(R.string.battery_item_cycle_count), context.getString(R.string.battery_cycle_format, broadcastState.cycleCount)))
        }
        add(
            BatterySpecItem(
                label = stringResource(R.string.battery_item_charge_remaining),
                value = if (liveState.chargeCounterMah > 0) "${liveState.chargeCounterMah} mAh" else "-",
                infoTooltip = context.getString(R.string.battery_tooltip_charge_remaining)
            )
        )
        add(
            BatterySpecItem(
                label = stringResource(R.string.battery_item_estimated_capacity),
                value = if (liveState.estimatedCapacityMah > 0) "${liveState.estimatedCapacityMah} mAh" else "-",
                infoTooltip = context.getString(R.string.battery_tooltip_estimated_capacity)
            )
        )
        add(
            BatterySpecItem(
                label = stringResource(R.string.battery_item_design_capacity),
                value = if (systemCapacityMah > 0) "$systemCapacityMah mAh" else "-",
                infoTooltip = context.getString(R.string.battery_tooltip_design_capacity)
            )
        )
        liveState.energyRemainingWh?.let { wh ->
            add(
                BatterySpecItem(
                    label = stringResource(R.string.battery_item_energy_remaining),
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
        batterySpecSection(context = context, title = context.getString(R.string.battery_section_status), items = statusItems)
        nativeAdSection(adUnitId = AdUnitIds.BATTERY)
        batterySpecSection(context = context, title = context.getString(R.string.battery_section_power), items = powerItems)
        batterySpecSection(context = context, title = context.getString(R.string.battery_section_capacity), items = capacityItems, addBottomSpacer = false)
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
            onClick = {},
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
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun parseBatteryIntent(context: Context, intent: Intent): BatteryBroadcastState {
    val health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
        BatteryManager.BATTERY_HEALTH_GOOD -> context.getString(R.string.battery_health_good)
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> context.getString(R.string.battery_health_overheat)
        BatteryManager.BATTERY_HEALTH_DEAD -> context.getString(R.string.battery_health_dead)
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> context.getString(R.string.battery_health_over_voltage)
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> context.getString(R.string.battery_health_failure)
        BatteryManager.BATTERY_HEALTH_COLD -> context.getString(R.string.battery_health_cold)
        else -> context.getString(R.string.common_unknown)
    }

    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val levelPercent = if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else 0

    val capacityLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
        when (intent.getIntExtra(BatteryManager.EXTRA_CAPACITY_LEVEL, BatteryManager.BATTERY_CAPACITY_LEVEL_UNKNOWN)) {
            BatteryManager.BATTERY_CAPACITY_LEVEL_CRITICAL -> context.getString(R.string.battery_level_critical)
            BatteryManager.BATTERY_CAPACITY_LEVEL_LOW -> context.getString(R.string.battery_level_low)
            BatteryManager.BATTERY_CAPACITY_LEVEL_NORMAL -> context.getString(R.string.battery_level_normal)
            BatteryManager.BATTERY_CAPACITY_LEVEL_HIGH -> context.getString(R.string.battery_level_high)
            BatteryManager.BATTERY_CAPACITY_LEVEL_FULL -> context.getString(R.string.battery_level_full)
            else -> null
        }
    } else {
        null
    }

    val statusCode = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
    val status = when (statusCode) {
        BatteryManager.BATTERY_STATUS_CHARGING -> context.getString(R.string.battery_status_charging)
        BatteryManager.BATTERY_STATUS_DISCHARGING -> context.getString(R.string.battery_status_discharging)
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> context.getString(R.string.battery_status_not_charging)
        BatteryManager.BATTERY_STATUS_FULL -> context.getString(R.string.battery_status_full)
        else -> context.getString(R.string.common_unknown)
    }

    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    val powerSource = when {
        plugged == BatteryManager.BATTERY_PLUGGED_AC -> context.getString(R.string.battery_power_ac)
        plugged == BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> context.getString(R.string.battery_power_wireless)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            plugged == BatteryManager.BATTERY_PLUGGED_DOCK -> context.getString(R.string.battery_power_dock)
        else -> context.getString(R.string.battery_power_battery)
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
    context: Context,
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
                if (remainingMs > 0) formatDurationMs(context, remainingMs) else context.getString(R.string.battery_calculating)
            } else {
                context.getString(R.string.battery_status_charging)
            }
        }
        BatteryManager.BATTERY_STATUS_FULL -> context.getString(R.string.battery_status_full)
        else -> context.getString(R.string.battery_status_discharging)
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

private fun formatDurationMs(context: Context, millis: Long): String {
    val totalMinutes = (millis / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0) context.getString(R.string.battery_duration_hours, hours, minutes) else context.getString(R.string.battery_duration_minutes, minutes)
}