@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
private data class CameraSpecItem(
    val label: String,
    val value: String
)

private data class CameraDeviceInfo(
    val id: String,
    val title: String,
    val subtitle: String,
    val lensSensorItems: List<CameraSpecItem>,
    val capabilityItems: List<CameraSpecItem>,
    val resolutionItems: List<CameraSpecItem>
)

@Composable
fun CameraScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cameras = remember { readAllCameras(context) }
    var selectedCameraId by rememberSaveable {
        mutableStateOf(cameras.firstOrNull()?.id.orEmpty())
    }

    val selectedCamera = remember(cameras, selectedCameraId) {
        cameras.firstOrNull { it.id == selectedCameraId } ?: cameras.firstOrNull()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .selectableGroup(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item(key = "header_selector") {
            Text(
                text = "Pilih Kamera (${cameras.size} Terdeteksi)",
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

        if (cameras.isEmpty()) {
            item(key = "no_camera") {
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    content = { Text("Tidak ada kamera terdeteksi") }
                )
            }
        } else {
            itemsIndexed(
                items = cameras,
                key = { _, cam -> "cam_select_${cam.id}" }
            ) { index, camera ->
                val isSelected = camera.id == selectedCamera?.id
                SegmentedListItem(
                    selected = isSelected,
                    onClick = { selectedCameraId = camera.id },
                    onLongClick = { copyCameraValue(context, camera.title, camera.subtitle) },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = cameras.size),
                    colors = ListItemDefaults.colors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                    supportingContent = { Text(camera.subtitle) },
                    content = { Text(camera.title) }
                )
            }
        }

        item(key = "spacer_selector") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }

        if (selectedCamera != null) {
            cameraSpecSection(
                context = context,
                title = "Lensa & Sensor (ID ${selectedCamera.id})",
                items = selectedCamera.lensSensorItems
            )
            cameraSpecSection(
                context = context,
                title = "Mode & Kemampuan",
                items = selectedCamera.capabilityItems
            )
            cameraSpecSection(
                context = context,
                title = "Resolusi Didukung (JPEG)",
                items = selectedCamera.resolutionItems,
                addBottomSpacer = false
            )
        }
    }
}

private fun LazyListScope.cameraSpecSection(
    context: Context,
    title: String,
    items: List<CameraSpecItem>,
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
            onClick = { copyCameraValue(context, item.label, item.value) },
            onLongClick = { copyCameraValue(context, item.label, item.value) },
            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            supportingContent = { Text(item.value) },
            content = { Text(item.label) }
        )
    }

    if (addBottomSpacer) {
        item(key = "spacer_$title") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }
    }
}

private fun copyCameraValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readAllCameras(context: Context): List<CameraDeviceInfo> {
    val manager = context.getSystemService(CameraManager::class.java) ?: return emptyList()
    val logicalIds = runCatching { manager.cameraIdList.toList() }.getOrDefault(emptyList())

    val discoveredIds = linkedMapOf<String, Boolean>()
    for (id in logicalIds) {
        discoveredIds[id] = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val chars = manager.getCameraCharacteristics(id)
                for (physicalId in chars.physicalCameraIds) {
                    discoveredIds.putIfAbsent(physicalId, false)
                }
            }
        }
    }

    for (probeId in 0..15) {
        val id = probeId.toString()
        if (!discoveredIds.containsKey(id)) {
            val exists = runCatching { manager.getCameraCharacteristics(id) }.isSuccess
            if (exists) discoveredIds[id] = false
        }
    }

    val seenSignatures = HashSet<String>()
    return discoveredIds.entries.mapNotNull { (id, isLogical) ->
        runCatching {
            val chars = manager.getCameraCharacteristics(id)
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            val focal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
            val aperture = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.firstOrNull()
            val arraySize = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
            val signature = "$facing|$focal|$aperture|${arraySize?.width}x${arraySize?.height}"

            if (!isLogical && !seenSignatures.add(signature)) {
                null
            } else {
                seenSignatures.add(signature)
                parseCameraCharacteristics(id, isLogical, chars)
            }
        }.getOrNull()
    }
}

private fun parseCameraCharacteristics(
    id: String,
    isLogical: Boolean,
    chars: CameraCharacteristics
): CameraDeviceInfo {
    val facing = when (chars.get(CameraCharacteristics.LENS_FACING)) {
        CameraCharacteristics.LENS_FACING_BACK -> "Belakang"
        CameraCharacteristics.LENS_FACING_FRONT -> "Depan"
        CameraCharacteristics.LENS_FACING_EXTERNAL -> "Eksternal"
        else -> "Lainnya"
    }

    val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
    val outputSizes = streamMap?.getOutputSizes(ImageFormat.JPEG)
        ?.sortedByDescending { it.width * it.height }
        .orEmpty()

    val pixelArray = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
    val maxJpegSize = outputSizes.firstOrNull()
    val primaryWidth = maxJpegSize?.width ?: pixelArray?.width ?: 0
    val primaryHeight = maxJpegSize?.height ?: pixelArray?.height ?: 0

    val mpDouble = (primaryWidth.toLong() * primaryHeight.toLong()) / 1_000_000.0
    val mpLabel = if (mpDouble >= 10.0) {
        String.format(Locale.US, "%.0f MP", mpDouble)
    } else {
        String.format(Locale.US, "%.1f MP", mpDouble)
    }

    val arrayResolutionText = if (pixelArray != null) {
        "${pixelArray.width} x ${pixelArray.height}"
    } else {
        "-"
    }

    val physicalSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
    val sensorSizeText = if (physicalSize != null) {
        String.format(Locale.US, "%.2f x %.2f mm", physicalSize.width, physicalSize.height)
    } else {
        "-"
    }

    val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
        ?.joinToString(", ") { "f/$it" }
        ?: "-"

    val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        ?.joinToString(", ") { String.format(Locale.US, "%.2f mm", it) }
        ?: "-"

    val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
    val oisText = if (oisModes != null && oisModes.any { it != CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_OFF }) {
        "Didukung"
    } else {
        "Tidak Didukung"
    }

    val eisModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
    val eisText = if (eisModes != null && eisModes.any { it != CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF }) {
        "Didukung"
    } else {
        "Tidak Didukung"
    }

    val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        ?.let { "${it.lower} - ${it.upper}" }
        ?: "-"

    val exposureRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        ?.let { "${it.lower} ns - ${it.upper / 1_000_000} ms" }
        ?: "-"

    val flashAvailable = if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) "Ya" else "Tidak"
    val maxZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)
        ?.let { String.format(Locale.US, "%.1fx", it) }
        ?: "-"
    val orientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION)?.let { "$it°" } ?: "-"
    val cfa = when (chars.get(CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT)) {
        CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_RGGB -> "RGGB"
        CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_GRBG -> "GRBG"
        CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_GBRG -> "GBRG"
        CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_BGGR -> "BGGR"
        CameraCharacteristics.SENSOR_INFO_COLOR_FILTER_ARRANGEMENT_MONO -> "MONO"
        else -> "-"
    }

    val physicalChildren = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        chars.physicalCameraIds.joinToString(", ").ifEmpty { "-" }
    } else {
        "-"
    }

    val lensSensorItems = listOf(
        CameraSpecItem("Penempatan Lensa", facing),
        CameraSpecItem("Tipe Kamera", if (isLogical) "Logis (Utama)" else "Fisik (Tambahan)"),
        CameraSpecItem("ID Fisik Terkait", physicalChildren),
        CameraSpecItem("Bukaan (Aperture)", apertures),
        CameraSpecItem("Panjang Fokal", focalLengths),
        CameraSpecItem("Rentang ISO", isoRange),
        CameraSpecItem("Rentang Eksposur", exposureRange),
        CameraSpecItem("Stabilisasi Optik (OIS)", oisText),
        CameraSpecItem("Stabilisasi Video (EIS)", eisText),
        CameraSpecItem("Flash Tersedia", flashAvailable),
        CameraSpecItem("Zoom Digital Maksimal", maxZoom),
        CameraSpecItem("Ukuran Sensor", sensorSizeText),
        CameraSpecItem("Ukuran Array Piksel", arrayResolutionText),
        CameraSpecItem("Filter Warna (CFA)", cfa),
        CameraSpecItem("Orientasi Sensor", orientation)
    )

    val hwLevel = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "Level 3"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "Full"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "Limited"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "Legacy"
        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "External"
        else -> "-"
    }

    val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
        ?.joinToString(", ", transform = ::mapAfMode)
        ?: "-"
    val aeModes = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES)
        ?.joinToString(", ", transform = ::mapAeMode)
        ?: "-"
    val awbModes = chars.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)
        ?.joinToString(", ", transform = ::mapAwbMode)
        ?: "-"
    val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        ?.joinToString(", ", transform = ::mapCapability)
        ?: "-"

    val capabilityItems = listOf(
        CameraSpecItem("Level Perangkat Keras", hwLevel),
        CameraSpecItem("Mode Fokus Otomatis", afModes),
        CameraSpecItem("Mode Pencahayaan Otomatis", aeModes),
        CameraSpecItem("Mode Keseimbangan Putih", awbModes),
        CameraSpecItem("Kemampuan Kamera", capabilities)
    )

    val resolutionItems = outputSizes.map { size ->
        CameraSpecItem(
            label = "${size.width} x ${size.height}",
            value = String.format(Locale.US, "%.1f MP", (size.width * size.height) / 1_000_000.0)
        )
    }

    val roleLabel = if (isLogical) "Utama" else "Fisik"
    return CameraDeviceInfo(
        id = id,
        title = "$mpLabel - $facing ($roleLabel • ID $id)",
        subtitle = "$focalLengths • $apertures • $arrayResolutionText",
        lensSensorItems = lensSensorItems,
        capabilityItems = capabilityItems,
        resolutionItems = resolutionItems
    )
}

private fun mapAfMode(mode: Int): String = when (mode) {
    CameraMetadata.CONTROL_AF_MODE_OFF -> "Mati"
    CameraMetadata.CONTROL_AF_MODE_AUTO -> "Otomatis"
    CameraMetadata.CONTROL_AF_MODE_MACRO -> "Makro"
    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO -> "Video Terus-menerus"
    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE -> "Gambar Terus-menerus"
    CameraMetadata.CONTROL_AF_MODE_EDOF -> "EDOF"
    else -> "Mode $mode"
}

private fun mapAeMode(mode: Int): String = when (mode) {
    CameraMetadata.CONTROL_AE_MODE_OFF -> "Mati"
    CameraMetadata.CONTROL_AE_MODE_ON -> "Hidup"
    CameraMetadata.CONTROL_AE_MODE_ON_AUTO_FLASH -> "Flash Otomatis"
    CameraMetadata.CONTROL_AE_MODE_ON_ALWAYS_FLASH -> "Selalu Flash"
    CameraMetadata.CONTROL_AE_MODE_ON_AUTO_FLASH_REDEYE -> "Red-eye Flash"
    else -> "Mode $mode"
}

private fun mapAwbMode(mode: Int): String = when (mode) {
    CameraMetadata.CONTROL_AWB_MODE_OFF -> "Mati"
    CameraMetadata.CONTROL_AWB_MODE_AUTO -> "Otomatis"
    CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT -> "Pijar"
    CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT -> "Pendar"
    CameraMetadata.CONTROL_AWB_MODE_WARM_FLUORESCENT -> "Pendar Hangat"
    CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT -> "Siang Hari"
    CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT -> "Siang Berawan"
    CameraMetadata.CONTROL_AWB_MODE_TWILIGHT -> "Senja"
    CameraMetadata.CONTROL_AWB_MODE_SHADE -> "Tempat Teduh"
    else -> "Mode $mode"
}

private fun mapCapability(cap: Int): String = when (cap) {
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE -> "Kompatibel Mundur"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR -> "Sensor Manual"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING -> "Post Processing Manual"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW -> "RAW"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_PRIVATE_REPROCESSING -> "Pemrosesan Ulang Pribadi"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_READ_SENSOR_SETTINGS -> "Baca Pengaturan Sensor"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BURST_CAPTURE -> "Tangkapan Beruntun"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_YUV_REPROCESSING -> "Pemrosesan Ulang YUV"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT -> "Depth Output"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA -> "Multi-Kamera Logis"
    else -> "Kapabilitas $cap"
}