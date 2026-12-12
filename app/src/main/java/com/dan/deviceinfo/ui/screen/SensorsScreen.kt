@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
import java.util.Locale

private data class SensorEntry(
    val key: String,
    val sensor: Sensor,
    val wakeupLabel: String,
    val vendor: String,
    val typeLabel: String,
    val specsSummary: String
)

@Composable
fun SensorsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val sensors = remember { readAllSensors(context, sensorManager) }
    val liveReadings = remember { mutableStateMapOf<String, String>() }

    DisposableEffect(sensorManager, sensors) {
        val lastUpdateMap = HashMap<String, Long>(sensors.size)
        val listeners = mutableListOf<SensorEventListener>()

        if (sensorManager != null) {
            for (entry in sensors) {
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val now = System.currentTimeMillis()
                        val prev = lastUpdateMap[entry.key] ?: 0L
                        if (now - prev >= 250L) {
                            lastUpdateMap[entry.key] = now
                            liveReadings[entry.key] = formatSensorValues(context, entry.sensor, event.values)
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                val registered = runCatching {
                    sensorManager.registerListener(listener, entry.sensor, SensorManager.SENSOR_DELAY_UI)
                }.getOrDefault(false)
                if (registered) {
                    listeners.add(listener)
                }
            }
        }

        onDispose {
            listeners.forEach { listener ->
                runCatching { sensorManager?.unregisterListener(listener) }
            }
        }
    }

    val itemColors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item(key = "header_summary") {
            Text(
                text = context.getString(R.string.sensors_header_summary),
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

        item(key = "summary_count") {
            val summaryText = context.getString(R.string.sensors_summary_text, sensors.size)
            SegmentedListItem(
                onClick = {},
                onLongClick = { copySensorValue(context, context.getString(R.string.sensors_total_label), summaryText) },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                colors = itemColors,
                trailingContent = {
                    Text(
                        text = sensors.size.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                supportingContent = { Text(summaryText) },
                content = { Text(context.getString(R.string.sensors_item_available)) }
            )
        }

        item(key = "spacer_summary") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }

        nativeAdSection(adUnitId = AdUnitIds.SENSORS)

        item(key = "header_list") {
            Text(
                text = context.getString(R.string.sensors_header_list, sensors.size),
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
            items = sensors,
            key = { _, item -> item.key }
        ) { index, entry ->
            val liveValue = liveReadings[entry.key]
            val supportingText = buildString {
                if (!liveValue.isNullOrEmpty()) {
                    appendLine(liveValue)
                }
                appendLine(context.getString(R.string.sensors_vendor_type, entry.vendor, entry.typeLabel))
                append(entry.specsSummary)
            }

            SegmentedListItem(
                onClick = {},
                onLongClick = {
                    copySensorValue(
                        context = context,
                        label = entry.sensor.name,
                        text = "${entry.sensor.name} (${entry.wakeupLabel})\n$supportingText"
                    )
                },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = sensors.size),
                colors = itemColors,
                supportingContent = { Text(supportingText) },
                trailingContent = {
                    Text(
                        text = entry.wakeupLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                content = { Text(entry.sensor.name) }
            )
        }
    }
}

private fun copySensorValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readAllSensors(context: Context, sensorManager: SensorManager?): List<SensorEntry> {
    if (sensorManager == null) return emptyList()
    return sensorManager.getSensorList(Sensor.TYPE_ALL).mapIndexed { index, sensor ->
        val wakeupLabel = if (sensor.isWakeUpSensor) "Wakeup" else "Non-wakeup"
        val typeLabel = resolveSensorTypeLabel(context, sensor)
        val specsSummary = context.getString(
            R.string.sensors_specs,
            sensor.power,
            sensor.maximumRange,
            sensor.resolution,
            sensor.version
        )
        SensorEntry(
            key = "sensor_${index}_${sensor.type}_${sensor.name}",
            sensor = sensor,
            wakeupLabel = wakeupLabel,
            vendor = sensor.vendor.ifBlank { "-" },
            typeLabel = typeLabel,
            specsSummary = specsSummary
        )
    }
}

private fun formatSensorValues(context: Context, sensor: Sensor, values: FloatArray): String {
    if (values.isEmpty()) return ""
    return when (sensor.type) {
        Sensor.TYPE_ACCELEROMETER,
        Sensor.TYPE_GRAVITY,
        Sensor.TYPE_LINEAR_ACCELERATION -> context.getString(
            R.string.sensors_live_xyz,
            values.getOrElse(0) { 0f },
            values.getOrElse(1) { 0f },
            values.getOrElse(2) { 0f }
        )

        Sensor.TYPE_GYROSCOPE -> context.getString(
            R.string.sensors_live_gyro,
            values.getOrElse(0) { 0f },
            values.getOrElse(1) { 0f },
            values.getOrElse(2) { 0f }
        )

        Sensor.TYPE_MAGNETIC_FIELD -> context.getString(
            R.string.sensors_live_mag,
            values.getOrElse(0) { 0f },
            values.getOrElse(1) { 0f },
            values.getOrElse(2) { 0f }
        )

        Sensor.TYPE_LIGHT -> context.getString(R.string.sensors_live_light, values[0])
        Sensor.TYPE_PROXIMITY -> context.getString(R.string.sensors_live_proximity, values[0])
        Sensor.TYPE_PRESSURE -> context.getString(R.string.sensors_live_pressure, values[0])
        Sensor.TYPE_RELATIVE_HUMIDITY -> context.getString(R.string.sensors_live_humidity, values[0])
        Sensor.TYPE_AMBIENT_TEMPERATURE -> context.getString(R.string.sensors_live_temperature, values[0])
        Sensor.TYPE_STEP_COUNTER -> context.getString(R.string.sensors_live_steps, values[0])
        Sensor.TYPE_HEART_RATE -> context.getString(R.string.sensors_live_bpm, values[0])
        else -> {
            if ("orientation" in sensor.stringType.lowercase(Locale.US) && values.size >= 3) {
                context.getString(
                    R.string.sensors_live_orientation,
                    values[0],
                    values[1],
                    values[2]
                )
            } else {
                context.getString(R.string.sensors_live_prefix) + values.take(3).joinToString("  ") {
                    String.format(Locale.US, "%.2f", it)
                }
            }
        }
    }
}

private fun resolveSensorTypeLabel(context: Context, sensor: Sensor): String {
    return when (sensor.type) {
        Sensor.TYPE_ACCELEROMETER -> context.getString(R.string.sensor_type_accelerometer)
        Sensor.TYPE_ACCELEROMETER_UNCALIBRATED -> context.getString(R.string.sensor_type_accelerometer_uncalibrated)
        Sensor.TYPE_MAGNETIC_FIELD -> context.getString(R.string.sensor_type_magnetic)
        Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> context.getString(R.string.sensor_type_magnetic_uncalibrated)
        Sensor.TYPE_GYROSCOPE -> context.getString(R.string.sensor_type_gyroscope)
        Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> context.getString(R.string.sensor_type_gyroscope_uncalibrated)
        Sensor.TYPE_LIGHT -> context.getString(R.string.sensor_type_light)
        Sensor.TYPE_PRESSURE -> context.getString(R.string.sensor_type_pressure)
        Sensor.TYPE_PROXIMITY -> context.getString(R.string.sensor_type_proximity)
        Sensor.TYPE_GRAVITY -> context.getString(R.string.sensor_type_gravity)
        Sensor.TYPE_LINEAR_ACCELERATION -> context.getString(R.string.sensor_type_linear_acceleration)
        Sensor.TYPE_ROTATION_VECTOR -> context.getString(R.string.sensor_type_rotation_vector)
        Sensor.TYPE_GAME_ROTATION_VECTOR -> context.getString(R.string.sensor_type_game_rotation_vector)
        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> context.getString(R.string.sensor_type_geomagnetic_rotation_vector)
        Sensor.TYPE_RELATIVE_HUMIDITY -> context.getString(R.string.sensor_type_humidity)
        Sensor.TYPE_AMBIENT_TEMPERATURE -> context.getString(R.string.sensor_type_ambient_temperature)
        Sensor.TYPE_SIGNIFICANT_MOTION -> context.getString(R.string.sensor_type_significant_motion)
        Sensor.TYPE_STEP_DETECTOR -> context.getString(R.string.sensor_type_step_detector)
        Sensor.TYPE_STEP_COUNTER -> context.getString(R.string.sensor_type_step_counter)
        Sensor.TYPE_HEART_RATE -> context.getString(R.string.sensor_type_heart_rate)
        Sensor.TYPE_POSE_6DOF -> context.getString(R.string.sensor_type_pose_6dof)
        Sensor.TYPE_STATIONARY_DETECT -> context.getString(R.string.sensor_type_stationary_detect)
        Sensor.TYPE_MOTION_DETECT -> context.getString(R.string.sensor_type_motion_detect)
        Sensor.TYPE_HEART_BEAT -> context.getString(R.string.sensor_type_heart_beat)
        Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT -> context.getString(R.string.sensor_type_offbody_detect)
        else -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && sensor.type == Sensor.TYPE_HINGE_ANGLE) {
                context.getString(R.string.sensor_type_hinge_angle)
            } else {
                val strType = sensor.stringType.lowercase(Locale.US)
                when {
                    "orientation" in strType -> context.getString(R.string.sensor_type_orientation)
                    "tilt" in strType -> context.getString(R.string.sensor_type_tilt)
                    "temperature" in strType -> context.getString(R.string.sensor_type_temperature)
                    else -> context.getString(R.string.sensor_type_private)
                }
            }
        }
    }
}