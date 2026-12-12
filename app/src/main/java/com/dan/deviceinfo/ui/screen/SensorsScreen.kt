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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val sensors = remember { readAllSensors(sensorManager) }
    val liveReadings = remember { mutableStateMapOf<String, String>() }
    var isSensorListExpanded by remember { mutableStateOf(true) }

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
                            liveReadings[entry.key] = formatSensorValues(entry.sensor, event.values)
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
                text = "Ringkasan Sensor",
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
            val summaryText = "${sensors.size} Sensor tersedia pada perangkat Anda"
            SegmentedListItem(
                onClick = {},
                onLongClick = { copySensorValue(context, "Total Sensor", summaryText) },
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
                content = { Text("Sensor Tersedia") }
            )
        }

        item(key = "spacer_summary") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }

        val listTotal = 1 + if (isSensorListExpanded) sensors.size else 0

        item(key = "header_list") {
            SegmentedListItem(
                onClick = { isSensorListExpanded = !isSensorListExpanded },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = listTotal),
                colors = ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    headlineColor = MaterialTheme.colorScheme.primary
                ),
                trailingContent = {
                    Text(
                        text = if (isSensorListExpanded) "−" else "+ ${sensors.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                content = {
                    Text(
                        text = "Daftar Sensor (${sensors.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            )
        }

        if (isSensorListExpanded) {
            itemsIndexed(
                items = sensors,
                key = { _, item -> item.key }
            ) { index, entry ->
                val liveValue = liveReadings[entry.key]
                val supportingText = buildString {
                    if (!liveValue.isNullOrEmpty()) {
                        appendLine(liveValue)
                    }
                    appendLine("Vendor: ${entry.vendor} • Jenis: ${entry.typeLabel}")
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
                    shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = listTotal),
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
}

private fun copySensorValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readAllSensors(sensorManager: SensorManager?): List<SensorEntry> {
    if (sensorManager == null) return emptyList()
    return sensorManager.getSensorList(Sensor.TYPE_ALL).mapIndexed { index, sensor ->
        val wakeupLabel = if (sensor.isWakeUpSensor) "Wakeup" else "Non-wakeup"
        val typeLabel = resolveSensorTypeLabel(sensor)
        val specsSummary = String.format(
            Locale.US,
            "Daya: %.2f mA • Jangkauan: %.2f • Resolusi: %.4f • v%d",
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

private fun formatSensorValues(sensor: Sensor, values: FloatArray): String {
    if (values.isEmpty()) return ""
    return when (sensor.type) {
        Sensor.TYPE_ACCELEROMETER,
        Sensor.TYPE_GRAVITY,
        Sensor.TYPE_LINEAR_ACCELERATION -> String.format(
            Locale.US,
            "Live: X=%.2f m/s²  Y=%.2f m/s²  Z=%.2f m/s²",
            values.getOrElse(0) { 0f },
            values.getOrElse(1) { 0f },
            values.getOrElse(2) { 0f }
        )

        Sensor.TYPE_GYROSCOPE -> String.format(
            Locale.US,
            "Live: X=%.2f rad/s  Y=%.2f rad/s  Z=%.2f rad/s",
            values.getOrElse(0) { 0f },
            values.getOrElse(1) { 0f },
            values.getOrElse(2) { 0f }
        )

        Sensor.TYPE_MAGNETIC_FIELD -> String.format(
            Locale.US,
            "Live: X=%.1f µT  Y=%.1f µT  Z=%.1f µT",
            values.getOrElse(0) { 0f },
            values.getOrElse(1) { 0f },
            values.getOrElse(2) { 0f }
        )

        Sensor.TYPE_LIGHT -> String.format(Locale.US, "Live: %.1f lux", values[0])
        Sensor.TYPE_PROXIMITY -> String.format(Locale.US, "Live: %.1f cm", values[0])
        Sensor.TYPE_PRESSURE -> String.format(Locale.US, "Live: %.1f hPa", values[0])
        Sensor.TYPE_RELATIVE_HUMIDITY -> String.format(Locale.US, "Live: %.1f %%", values[0])
        Sensor.TYPE_AMBIENT_TEMPERATURE -> String.format(Locale.US, "Live: %.1f °C", values[0])
        Sensor.TYPE_STEP_COUNTER -> String.format(Locale.US, "Live: %.0f langkah", values[0])
        Sensor.TYPE_HEART_RATE -> String.format(Locale.US, "Live: %.0f bpm", values[0])
        else -> {
            if ("orientation" in sensor.stringType.lowercase(Locale.US) && values.size >= 3) {
                String.format(
                    Locale.US,
                    "Live: Azimuth=%.1f  Pitch=%.1f  Roll=%.1f",
                    values[0],
                    values[1],
                    values[2]
                )
            } else {
                "Live: " + values.take(3).joinToString("  ") {
                    String.format(Locale.US, "%.2f", it)
                }
            }
        }
    }
}

private fun resolveSensorTypeLabel(sensor: Sensor): String {
    return when (sensor.type) {
        Sensor.TYPE_ACCELEROMETER -> "AKSELEROMETER"
        Sensor.TYPE_ACCELEROMETER_UNCALIBRATED -> "AKSELEROMETER TIDAK TERKALIBRASI"
        Sensor.TYPE_MAGNETIC_FIELD -> "MEDAN MAGNET"
        Sensor.TYPE_MAGNETIC_FIELD_UNCALIBRATED -> "MEDAN MAGNET TIDAK TERKALIBRASI"
        Sensor.TYPE_GYROSCOPE -> "GIROSKOP"
        Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> "GIROSKOP TIDAK TERKALIBRASI"
        Sensor.TYPE_LIGHT -> "CAHAYA (TERANG)"
        Sensor.TYPE_PRESSURE -> "TEKANAN UDARA"
        Sensor.TYPE_PROXIMITY -> "KEDEKATAN"
        Sensor.TYPE_GRAVITY -> "GRAVITASI"
        Sensor.TYPE_LINEAR_ACCELERATION -> "AKSELERASI LINEAR"
        Sensor.TYPE_ROTATION_VECTOR -> "VEKTOR ROTASI"
        Sensor.TYPE_GAME_ROTATION_VECTOR -> "VEKTOR ROTASI GAME"
        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> "VEKTOR ROTASI GEOMAGNETIK"
        Sensor.TYPE_RELATIVE_HUMIDITY -> "KELEMBAPAN RELATIF"
        Sensor.TYPE_AMBIENT_TEMPERATURE -> "SUHU LINGKUNGAN"
        Sensor.TYPE_SIGNIFICANT_MOTION -> "GERAKAN SIGNIFIKAN"
        Sensor.TYPE_STEP_DETECTOR -> "DETEKTOR LANGKAH"
        Sensor.TYPE_STEP_COUNTER -> "JUMLAH LANGKAH"
        Sensor.TYPE_HEART_RATE -> "DETAK JANTUNG"
        Sensor.TYPE_POSE_6DOF -> "POSE 6DOF"
        Sensor.TYPE_STATIONARY_DETECT -> "DETEKSI STASIONER"
        Sensor.TYPE_MOTION_DETECT -> "DETEKSI GERAKAN"
        Sensor.TYPE_HEART_BEAT -> "DETAK JANTUNG (BEAT)"
        Sensor.TYPE_LOW_LATENCY_OFFBODY_DETECT -> "DETEKSI TUBUH"
        else -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && sensor.type == Sensor.TYPE_HINGE_ANGLE) {
                "SUDUT ENGSEL"
            } else {
                val strType = sensor.stringType.lowercase(Locale.US)
                when {
                    "orientation" in strType -> "ORIENTASI"
                    "tilt" in strType -> "DETEKTOR MIRING"
                    "temperature" in strType -> "SUHU"
                    else -> "SENSOR PRIBADI"
                }
            }
        }
    }
}