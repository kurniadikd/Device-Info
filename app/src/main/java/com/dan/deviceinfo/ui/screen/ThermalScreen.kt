@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs

private enum class ThermalCategory(val title: String) {
    CPU("CPU"),
    GPU("GPU"),
    MEMORY("Memori"),
    BATTERY("Baterai"),
    CAMERA("Kamera"),
    OTHER("Lainnya")
}

private data class ThermalSensorItem(
    val name: String,
    val tempCelsius: Double,
    val category: ThermalCategory
) {
    val formattedTemp: String
        get() = String.format(Locale.US, "%.1f °C", tempCelsius)
}

private data class ThermalSnapshot(
    val statusLabel: String = "Normal",
    val headroomLabel: String = "-",
    val primaryTemp: Double? = null,
    val totalSensors: Int = 0,
    val groupedSensors: Map<ThermalCategory, List<ThermalSensorItem>> = emptyMap()
)

private const val DEFAULT_COLLAPSED_LIMIT = 5

@Composable
fun ThermalScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(ThermalSnapshot()) }
    val expandedCategories = remember { mutableStateMapOf<ThermalCategory, Boolean>() }

    LaunchedEffect(Unit) {
        while (true) {
            snapshot = withContext(Dispatchers.IO) { readThermalSnapshot(context) }
            delay(1500L)
        }
    }

    val itemColors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    )

    val summaryItems = listOf(
        "Status Termal" to snapshot.statusLabel,
        "Suhu Utama" to (snapshot.primaryTemp?.let { String.format(Locale.US, "%.1f °C", it) } ?: "-"),
        "Thermal Headroom" to snapshot.headroomLabel,
        "Total Sensor Terbaca" to "${snapshot.totalSensors} Sensor"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item(key = "header_summary") {
            Text(
                text = "Status Termal",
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
            items = summaryItems,
            key = { _, (label, _) -> "summary_$label" }
        ) { index, (label, value) ->
            SegmentedListItem(
                onClick = { copyThermalValue(context, label, value) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = summaryItems.size),
                colors = itemColors,
                trailingContent = {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                content = { Text(label) }
            )
        }

        item(key = "spacer_summary") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }

        ThermalCategory.entries.forEach { category ->
            val sensors = snapshot.groupedSensors[category].orEmpty()
            if (sensors.isNotEmpty()) {
                val isExpanded = expandedCategories[category] == true
                val hasMore = sensors.size > DEFAULT_COLLAPSED_LIMIT
                val visibleSensors = if (isExpanded || !hasMore) {
                    sensors
                } else {
                    sensors.take(DEFAULT_COLLAPSED_LIMIT)
                }
                val totalRows = visibleSensors.size + if (hasMore) 1 else 0

                item(key = "header_${category.name}") {
                    Text(
                        text = "${category.title} (${sensors.size} Sensor)",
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
                    items = visibleSensors,
                    key = { index, sensor -> "${category.name}_${index}_${sensor.name}" }
                ) { index, sensor ->
                    SegmentedListItem(
                        onClick = { copyThermalValue(context, sensor.name, sensor.formattedTemp) },
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = totalRows),
                        colors = itemColors,
                        trailingContent = {
                            Text(
                                text = sensor.formattedTemp,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        content = { Text(sensor.name) }
                    )
                }

                if (hasMore) {
                    val hiddenCount = sensors.size - DEFAULT_COLLAPSED_LIMIT
                    val toggleLabel = if (isExpanded) {
                        "Tampilkan lebih sedikit"
                    } else {
                        "Tampilkan semua • $hiddenCount lainnya"
                    }

                    item(key = "toggle_${category.name}") {
                        SegmentedListItem(
                            onClick = { expandedCategories[category] = !isExpanded },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = visibleSensors.size,
                                count = totalRows
                            ),
                            colors = ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                headlineColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            content = { Text(toggleLabel) }
                        )
                    }
                }

                item(key = "spacer_${category.name}") {
                    Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
                }
            }
        }
    }
}

private fun copyThermalValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readThermalSnapshot(context: Context): ThermalSnapshot {
    val powerManager = context.getSystemService(PowerManager::class.java)
    val statusLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
        when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Normal"
            PowerManager.THERMAL_STATUS_LIGHT -> "Ringan"
            PowerManager.THERMAL_STATUS_MODERATE -> "Sedang"
            PowerManager.THERMAL_STATUS_SEVERE -> "Parah"
            PowerManager.THERMAL_STATUS_CRITICAL -> "Kritis"
            PowerManager.THERMAL_STATUS_EMERGENCY -> "Darurat"
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
            else -> "Normal"
        }
    } else {
        "Normal"
    }

    val headroomLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && powerManager != null) {
        val headroom = runCatching { powerManager.getThermalHeadroom(0) }.getOrDefault(Float.NaN)
        if (!headroom.isNaN()) {
            String.format(Locale.US, "%.0f%%", (headroom * 100f).coerceIn(0f, 100f))
        } else {
            "-"
        }
    } else {
        "-"
    }

    val sensors = mutableListOf<ThermalSensorItem>()
    val seenNames = HashSet<String>()

    fun addUnique(item: ThermalSensorItem) {
        if (seenNames.add(item.name.lowercase(Locale.US))) {
            sensors.add(item)
        }
    }

    readThermalZones("/sys/class/thermal").forEach(::addUnique)
    if (sensors.isEmpty()) {
        readThermalZones("/sys/devices/virtual/thermal").forEach(::addUnique)
    }
    readHwmonSensors().forEach(::addUnique)
    readPowerSupplyTemps().forEach(::addUnique)

    val batteryTemp = readBatteryTempCelsius(context)
    if (batteryTemp != null) {
        addUnique(
            ThermalSensorItem(
                name = "battery",
                tempCelsius = batteryTemp,
                category = ThermalCategory.BATTERY
            )
        )
    }

    val grouped = sensors.groupBy { it.category }
    val primaryTemp = grouped[ThermalCategory.CPU]?.maxOfOrNull { it.tempCelsius }
        ?: sensors.maxOfOrNull { it.tempCelsius }

    return ThermalSnapshot(
        statusLabel = statusLabel,
        headroomLabel = headroomLabel,
        primaryTemp = primaryTemp,
        totalSensors = sensors.size,
        groupedSensors = grouped
    )
}

private fun readThermalZones(basePath: String): List<ThermalSensorItem> {
    val baseDir = File(basePath)
    val listedDirs = runCatching {
        baseDir.listFiles { file -> file.name.startsWith("thermal_zone") }
            ?.sortedBy { it.name.removePrefix("thermal_zone").toIntOrNull() ?: Int.MAX_VALUE }
    }.getOrNull()

    val candidateDirs = if (!listedDirs.isNullOrEmpty()) {
        listedDirs
    } else {
        (0..150).map { File(baseDir, "thermal_zone$it") }
    }

    return candidateDirs.mapNotNull { zoneDir ->
        val rawTemp = runCatching { File(zoneDir, "temp").readText().trim().toDoubleOrNull() }
            .getOrNull() ?: return@mapNotNull null

        val name = runCatching { File(zoneDir, "type").readText().trim() }
            .getOrNull()
            ?.ifEmpty { zoneDir.name }
            ?: zoneDir.name

        val celsius = normalizeTemperature(rawTemp)
        if (celsius < -40.0 || celsius > 150.0) return@mapNotNull null

        ThermalSensorItem(
            name = name,
            tempCelsius = celsius,
            category = categorizeSensor(name)
        )
    }
}

private fun readHwmonSensors(): List<ThermalSensorItem> {
    val hwmonBase = File("/sys/class/hwmon")
    val dirs = runCatching { hwmonBase.listFiles()?.toList() }.getOrNull()
        ?: (0..20).map { File(hwmonBase, "hwmon$it") }

    val items = mutableListOf<ThermalSensorItem>()
    for (dir in dirs) {
        val chipName = runCatching { File(dir, "name").readText().trim() }.getOrNull().orEmpty()
        for (idx in 1..12) {
            val rawTemp = runCatching {
                File(dir, "temp${idx}_input").readText().trim().toDoubleOrNull()
            }.getOrNull() ?: continue

            val label = runCatching {
                File(dir, "temp${idx}_label").readText().trim()
            }.getOrNull()?.takeIf { it.isNotEmpty() }
                ?: if (chipName.isNotEmpty()) "$chipName-$idx" else "${dir.name}-temp$idx"

            val celsius = normalizeTemperature(rawTemp)
            if (celsius in -40.0..150.0) {
                items.add(
                    ThermalSensorItem(
                        name = label,
                        tempCelsius = celsius,
                        category = categorizeSensor(label)
                    )
                )
            }
        }
    }
    return items
}

private fun readPowerSupplyTemps(): List<ThermalSensorItem> {
    val psBase = File("/sys/class/power_supply")
    val dirs = runCatching { psBase.listFiles()?.toList() }.getOrNull().orEmpty()
    return dirs.mapNotNull { dir ->
        val rawTemp = runCatching { File(dir, "temp").readText().trim().toDoubleOrNull() }
            .getOrNull() ?: return@mapNotNull null
        val celsius = normalizeTemperature(rawTemp)
        if (celsius < -40.0 || celsius > 150.0) return@mapNotNull null

        val name = dir.name
        val category = if (name.equals("battery", ignoreCase = true)) {
            ThermalCategory.BATTERY
        } else {
            ThermalCategory.OTHER
        }
        ThermalSensorItem(name = name, tempCelsius = celsius, category = category)
    }
}

private fun normalizeTemperature(raw: Double): Double = when {
    abs(raw) >= 1000.0 -> raw / 1000.0
    abs(raw) >= 200.0 -> raw / 10.0
    else -> raw
}

private fun categorizeSensor(name: String): ThermalCategory {
    val lower = name.lowercase(Locale.US)
    return when {
        "cpu" in lower || "cpuss" in lower -> ThermalCategory.CPU
        "gpu" in lower || "gpuss" in lower -> ThermalCategory.GPU
        "ddr" in lower || "mem" in lower -> ThermalCategory.MEMORY
        lower == "battery" -> ThermalCategory.BATTERY
        "cam" in lower -> ThermalCategory.CAMERA
        else -> ThermalCategory.OTHER
    }
}

private fun readBatteryTempCelsius(context: Context): Double? {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return null
    val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
    return if (tenths != Int.MIN_VALUE) tenths / 10.0 else null
}