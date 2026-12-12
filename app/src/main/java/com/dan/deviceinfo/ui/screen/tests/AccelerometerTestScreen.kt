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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlin.math.sqrt

private enum class AccelGesture(
    @androidx.annotation.StringRes val titleRes: Int,
    @androidx.annotation.StringRes val instructionRes: Int
) {
    TILT_LEFT(R.string.accel_tilt_left, R.string.accel_tilt_left_desc),
    TILT_RIGHT(R.string.accel_tilt_right, R.string.accel_tilt_right_desc),
    TILT_FORWARD(R.string.accel_tilt_forward, R.string.accel_tilt_forward_desc),
    TILT_BACKWARD(R.string.accel_tilt_backward, R.string.accel_tilt_backward_desc),
    SHAKE(R.string.accel_shake, R.string.accel_shake_desc)
}

@Composable
fun AccelerometerTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val accelSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }

    val detected = remember { mutableStateMapOf<AccelGesture, Boolean>() }

    DisposableEffect(sensorManager, accelSensor) {
        val listener = if (sensorManager != null && accelSensor != null) {
            object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values.getOrElse(0) { 0f }
                    val y = event.values.getOrElse(1) { 0f }
                    val z = event.values.getOrElse(2) { 0f }

                    if (x >= 5.5f) detected[AccelGesture.TILT_LEFT] = true
                    if (x <= -5.5f) detected[AccelGesture.TILT_RIGHT] = true
                    if (y <= -5.5f) detected[AccelGesture.TILT_FORWARD] = true
                    if (y >= 5.5f) detected[AccelGesture.TILT_BACKWARD] = true

                    val magnitude = sqrt(x * x + y * y + z * z)
                    if (magnitude >= 17.0f) detected[AccelGesture.SHAKE] = true
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }.also { l ->
                sensorManager.registerListener(l, accelSensor, SensorManager.SENSOR_DELAY_UI)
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

    val gestures = AccelGesture.entries
    val completedCount = gestures.count { detected[it] == true }
    val allDone = completedCount == gestures.size
    val nextGesture = gestures.firstOrNull { detected[it] != true }

    TestDetailScaffold(
        title = stringResource(R.string.test_title_accelerometer),
        promptText = if (allDone) {
            stringResource(R.string.accel_prompt_done)
        } else {
            stringResource(R.string.accel_prompt_todo)
        },
        isPassEnabled = allDone,
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularWavyProgressIndicator(
                    progress = { completedCount / gestures.size.toFloat() },
                    modifier = Modifier.size(120.dp)
                )
                Surface(
                    color = if (allDone) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = if (allDone) "check" else "screen_rotation",
                            size = 34.dp,
                            tint = if (allDone) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Text(
                text = when {
                    accelSensor == null -> stringResource(R.string.accel_status_unavailable)
                    allDone -> stringResource(R.string.accel_status_working)
                    else -> nextGesture?.let { stringResource(it.titleRes) }.orEmpty()
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                gestures.forEachIndexed { index, gesture ->
                    val isDone = detected[gesture] == true
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = gestures.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (isDone) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ),
                        trailingContent = {
                            Text(
                                text = if (isDone) "✓" else "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isDone) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        supportingContent = {
                            Text(if (isDone) stringResource(R.string.accel_detected) else stringResource(gesture.instructionRes))
                        },
                        content = { Text(stringResource(gesture.titleRes)) }
                    )
                }
            }
        }
    }
}