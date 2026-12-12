@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol
import java.util.Locale

@Composable
fun BarometerTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val pressureSensor = remember(sensorManager) { sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE) }

    var pressureHpa by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }

    DisposableEffect(sensorManager, pressureSensor) {
        val listener = if (sensorManager != null && pressureSensor != null) {
            object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    pressureHpa = event.values[0]
                    hasReading = true
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }.also { l ->
                sensorManager.registerListener(l, pressureSensor, SensorManager.SENSOR_DELAY_UI)
            }
        } else {
            null
        }
        onDispose {
            if (listener != null) sensorManager?.unregisterListener(listener)
        }
    }

    val altitudeMeters = if (hasReading) {
        SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, pressureHpa)
    } else {
        0f
    }

    val items = listOf(
        stringResource(R.string.baro_pressure) to if (hasReading) String.format(Locale.US, "%.2f hPa", pressureHpa) else stringResource(R.string.baro_waiting),
        stringResource(R.string.baro_pressure_atm) to if (hasReading) String.format(Locale.US, "%.4f atm", pressureHpa / 1013.25f) else "-",
        stringResource(R.string.baro_altitude) to if (hasReading) String.format(Locale.US, "%.1f m dpl", altitudeMeters) else "-"
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_barometer),
        isPassEnabled = hasReading,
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
            Surface(
                color = if (hasReading) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier.size(120.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = "compress",
                        size = 52.dp,
                        tint = if (hasReading) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Text(
                text = if (hasReading) {
                    String.format(Locale.US, "%.1f hPa", pressureHpa)
                } else {
                    stringResource(R.string.baro_reading_sensor)
                },
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(top = 16.dp)
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = CircleShape,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = pressureSensor?.name ?: stringResource(R.string.baro_sensor_name),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                items.forEachIndexed { index, (label, value) ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (hasReading) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ),
                        trailingContent = {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        content = { Text(label) }
                    )
                }
            }
        }
    }
}