@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.coroutines.delay
import java.util.Locale

private data class ChargingTestState(
    val isPlugged: Boolean = false,
    val powerSourceLabel: String = "Belum tersambung",
    val isCharging: Boolean = false,
    val voltageMv: Int = 0,
    val tempCelsius: Double = 0.0
)

@Composable
fun ChargingTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val batteryManager = remember { context.getSystemService(BatteryManager::class.java) }

    var batteryState by remember { mutableStateOf(ChargingTestState()) }
    var currentMa by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent != null) batteryState = parseChargingIntent(intent)
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        if (sticky != null) batteryState = parseChargingIntent(sticky)
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(batteryManager) {
        while (true) {
            val microAmps = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
                ?: Int.MIN_VALUE
            currentMa = if (microAmps != Int.MIN_VALUE) microAmps / 1000 else 0
            delay(1000L)
        }
    }

    val powerWatt = (currentMa.toDouble() * batteryState.voltageMv.toDouble()) / 1_000_000.0
    val step1Plugged = batteryState.isPlugged
    val step2Charging = batteryState.isCharging
    val step3Current = batteryState.isCharging && currentMa > 0

    val completedSteps = listOf(step1Plugged, step2Charging, step3Current).count { it }
    val allReady = step1Plugged && step2Charging

    val steps = listOf(
        Triple(
            "Sambungkan pengisi daya",
            if (step1Plugged) "Pengisi daya tersambung • ${batteryState.powerSourceLabel}" else "Menunggu pengisi daya...",
            step1Plugged
        ),
        Triple(
            "Pengisian daya terdeteksi",
            if (step2Charging) "Ponsel menunjukkan daya sedang diisi" else "Belum terdeteksi",
            step2Charging
        ),
        Triple(
            "Arus listrik mengalir",
            if (step3Current) "+$currentMa mA" else "Memeriksa arus listrik",
            step3Current
        )
    )

    TestDetailScaffold(
        title = "Mengisi Daya",
        promptText = if (allReady) {
            "Pengisian daya berfungsi. Apakah ponsel mengisi daya sebagaimana mestinya?"
        } else {
            "Sambungkan pengisi daya. Jika tidak terjadi apa-apa, ketuk Gagal."
        },
        isPassEnabled = allReady,
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularWavyProgressIndicator(
                    progress = { completedSteps / 3f },
                    modifier = Modifier.size(120.dp)
                )
                Surface(
                    color = if (allReady) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = if (allReady) "check" else "bolt",
                            size = 34.dp,
                            tint = if (allReady) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Text(
                text = if (allReady) "Pengisian daya berfungsi" else "Memeriksa pengisian daya...",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                steps.forEachIndexed { index, (title, subtitle, done) ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = steps.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (done) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ),
                        trailingContent = {
                            Text(
                                text = if (done) "✓" else "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (done) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        supportingContent = { Text(subtitle) },
                        content = { Text(title) }
                    )
                }
            }

            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val currentText = if (currentMa > 0) "+$currentMa mA" else "$currentMa mA"
                val wattText = String.format(Locale.US, "%.1f W", powerWatt)
                val tempText = String.format(Locale.US, "%.1f °C", batteryState.tempCelsius)

                listOf(currentText, wattText, tempText).forEach { chipText ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = CircleShape
                    ) {
                        Text(
                            text = chipText,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun parseChargingIntent(intent: Intent): ChargingTestState {
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    val sourceLabel = when {
        plugged == BatteryManager.BATTERY_PLUGGED_AC -> "Adaptor AC"
        plugged == BatteryManager.BATTERY_PLUGGED_USB -> "Port USB"
        plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Nirkabel"
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            plugged == BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
        else -> "Belum tersambung"
    }

    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
    val tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0

    return ChargingTestState(
        isPlugged = plugged != 0,
        powerSourceLabel = sourceLabel,
        isCharging = isCharging,
        voltageMv = voltageMv,
        tempCelsius = tempC
    )
}