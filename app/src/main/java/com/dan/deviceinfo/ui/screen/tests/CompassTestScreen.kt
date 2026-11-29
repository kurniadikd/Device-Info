@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun CompassTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }

    var continuousAzimuth by remember { mutableFloatStateOf(0f) }
    var displayDegrees by remember { mutableIntStateOf(0) }
    var magneticFieldUt by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var rotatedDetected by remember { mutableStateOf(false) }

    DisposableEffect(sensorManager) {
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnet = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val accelReading = FloatArray(3)
        val magnetReading = FloatArray(3)
        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        var hasAccel = false
        var hasMagnet = false
        var initialDegree: Int? = null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, accelReading, 0, 3)
                        hasAccel = true
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, magnetReading, 0, 3)
                        magneticFieldUt = sqrt(
                            magnetReading[0] * magnetReading[0] +
                                magnetReading[1] * magnetReading[1] +
                                magnetReading[2] * magnetReading[2]
                        )
                        hasMagnet = true
                    }
                }
                if (hasAccel && hasMagnet &&
                    SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magnetReading)
                ) {
                    SensorManager.getOrientation(rotationMatrix, orientationAngles)
                    val rawDeg = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
                    val degInt = rawDeg.roundToInt() % 360
                    displayDegrees = degInt

                    if (initialDegree == null) initialDegree = degInt
                    val start = initialDegree ?: degInt
                    val angleDiff = minOf(abs(degInt - start), 360 - abs(degInt - start))
                    if (angleDiff >= 25) rotatedDetected = true

                    val currentMod = ((continuousAzimuth % 360f) + 360f) % 360f
                    var delta = rawDeg - currentMod
                    if (delta > 180f) delta -= 360f
                    if (delta < -180f) delta += 360f
                    continuousAzimuth += delta
                    hasReading = true
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (accel != null && magnet != null) {
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magnet, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    val animatedAzimuth by animateFloatAsState(
        targetValue = -continuousAzimuth,
        label = "compass_rotation"
    )

    val steps = listOf(
        Triple(
            "Sensor magnetometer aktif",
            if (hasReading) String.format(Locale.US, "Medan magnet: %.1f µT", magneticFieldUt) else "Menunggu pembacaan...",
            hasReading
        ),
        Triple(
            "Putar perangkat minimal 25°",
            if (rotatedDetected) "Perubahan arah terdeteksi" else "Putar ponsel secara mendatar",
            rotatedDetected
        )
    )

    TestDetailScaffold(
        title = "Kompas",
        isPassEnabled = hasReading && rotatedDetected,
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        val northColor = MaterialTheme.colorScheme.error
        val southColor = MaterialTheme.colorScheme.primary

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = if (rotatedDetected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier.size(140.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(110.dp)) {
                        val radius = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        rotate(degrees = animatedAzimuth, pivot = center) {
                            val northPath = Path().apply {
                                moveTo(center.x, center.y - radius * 0.85f)
                                lineTo(center.x - 16f, center.y)
                                lineTo(center.x + 16f, center.y)
                                close()
                            }
                            val southPath = Path().apply {
                                moveTo(center.x, center.y + radius * 0.85f)
                                lineTo(center.x - 16f, center.y)
                                lineTo(center.x + 16f, center.y)
                                close()
                            }
                            drawPath(northPath, color = northColor)
                            drawPath(southPath, color = southColor)
                        }
                    }
                }
            }

            Text(
                text = "$displayDegrees° ${cardinalLabel(displayDegrees)}",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(top = 16.dp)
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = CircleShape,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "Medan magnet: %.1f µT", magneticFieldUt),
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

private fun cardinalLabel(deg: Int): String = when (deg) {
    in 23..67 -> "Timur Laut"
    in 68..112 -> "Timur"
    in 113..157 -> "Tenggara"
    in 158..202 -> "Selatan"
    in 203..247 -> "Barat Daya"
    in 248..292 -> "Barat"
    in 293..337 -> "Barat Laut"
    else -> "Utara"
}