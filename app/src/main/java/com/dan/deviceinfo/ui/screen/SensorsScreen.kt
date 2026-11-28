@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.Sensor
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

private data class SensorEntry(
    val name: String,
    val wakeupLabel: String,
    val vendor: String,
    val typeLabel: String,
    val specsSummary: String,
    val fullCopyText: String
)

@Composable
fun SensorsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val sensors = remember { readAllSensors(context) }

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
                onClick = { copySensorValue(context, "Total Sensor", summaryText) },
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

        item(key = "header_list") {
            Text(
                text = "Daftar Sensor (${sensors.size})",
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
            key = { index, sensor -> "sensor_${index}_${sensor.name}_${sensor.typeLabel}" }
        ) { index, sensor ->
            SegmentedListItem(
                onClick = { copySensorValue(context, sensor.name, sensor.fullCopyText) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = sensors.size),
                colors = itemColors,
                supportingContent = {
                    Text(
                        "Vendor: ${sensor.vendor}\nJenis: ${sensor.typeLabel}\n${sensor.specsSummary}"
                    )
                },
                trailingContent = {
                    Text(
                        text = sensor.wakeupLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                content = { Text(sensor.name) }
            )
        }
    }
}

private fun copySensorValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readAllSensors(context: Context): List<SensorEntry> {
    val sensorManager = context.getSystemService(SensorManager::class.java) ?: return emptyList()
    return sensorManager.getSensorList(Sensor.TYPE_ALL).map { sensor ->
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
        val fullCopyText = buildString {
            appendLine("Nama: ${sensor.name}")
            appendLine("Status: $wakeupLabel")
            appendLine("Vendor: ${sensor.vendor}")
            appendLine("Jenis: $typeLabel (${sensor.stringType})")
            append("Spesifikasi: $specsSummary")
        }

        SensorEntry(
            name = sensor.name,
            wakeupLabel = wakeupLabel,
            vendor = sensor.vendor.ifBlank { "-" },
            typeLabel = typeLabel,
            specsSummary = specsSummary,
            fullCopyText = fullCopyText
        )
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