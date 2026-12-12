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
import kotlin.math.max
import kotlin.math.min

@Composable
fun LightSensorTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val lightSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    }

    var currentLux by remember { mutableFloatStateOf(0f) }
    var minLux by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var maxLux by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }

    DisposableEffect(sensorManager, lightSensor) {
        val listener = if (sensorManager != null && lightSensor != null) {
            object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val lux = event.values.firstOrNull() ?: return
                    currentLux = lux
                    minLux = min(minLux, lux)
                    maxLux = max(maxLux, lux)
                    hasReading = true
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }.also { l ->
                sensorManager.registerListener(l, lightSensor, SensorManager.SENSOR_DELAY_UI)
            }
        } else {
            null
        }

        onDispose {
            if (listener != null) {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    val darkDetected = hasReading && minLux <= 20f
    val brightDetected = hasReading && (maxLux >= 40f || (maxLux - minLux) >= 20f)
    val bothDone = darkDetected && brightDetected

    val conditionLabel = when {
        lightSensor == null -> stringResource(R.string.test_result_unavailable)
        currentLux < 15f -> stringResource(R.string.light_dark)
        currentLux < 100f -> stringResource(R.string.light_dim)
        currentLux < 500f -> stringResource(R.string.light_bright)
        else -> stringResource(R.string.light_very_bright)
    }

    val steps = listOf(
        Triple(
            stringResource(R.string.light_step_cover),
            stringResource(R.string.light_step_cover_desc),
            darkDetected
        ),
        Triple(
            stringResource(R.string.light_step_open),
            stringResource(R.string.light_step_open_desc),
            brightDetected
        )
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_light),
        promptText = stringResource(R.string.light_prompt),
        isPassEnabled = bothDone,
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
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialShapes.Cookie9Sided.toShape(),
                modifier = Modifier.size(120.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = "light_mode",
                        size = 52.dp,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Text(
                text = String.format(Locale.US, "%.1f lx", currentLux),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(top = 16.dp)
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = conditionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (hasReading) {
                Text(
                    text = stringResource(R.string.light_minmax, minLux, maxLux),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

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
        }
    }
}