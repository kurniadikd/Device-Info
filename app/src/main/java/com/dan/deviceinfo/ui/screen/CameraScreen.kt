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
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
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
                text = context.getString(R.string.camera_header_selector, cameras.size),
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
                    content = { Text(context.getString(R.string.camera_no_camera)) }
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

        nativeAdSection(adUnitId = AdUnitIds.CAMERA)

        if (selectedCamera != null) {
            cameraSpecSection(
                context = context,
                title = context.getString(R.string.camera_section_lens, selectedCamera.id),
                items = selectedCamera.lensSensorItems
            )
            cameraSpecSection(
                context = context,
                title = context.getString(R.string.camera_section_modes),
                items = selectedCamera.capabilityItems
            )
            cameraSpecSection(
                context = context,
                title = context.getString(R.string.camera_section_resolution),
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
            onClick = {},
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
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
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
                parseCameraCharacteristics(context, id, isLogical, chars)
            }
        }.getOrNull()
    }
}

private fun parseCameraCharacteristics(
    context: Context,
    id: String,
    isLogical: Boolean,
    chars: CameraCharacteristics
): CameraDeviceInfo {
    val facing = when (chars.get(CameraCharacteristics.LENS_FACING)) {
        CameraCharacteristics.LENS_FACING_BACK -> context.getString(R.string.camera_facing_back)
        CameraCharacteristics.LENS_FACING_FRONT -> context.getString(R.string.camera_facing_front)
        CameraCharacteristics.LENS_FACING_EXTERNAL -> context.getString(R.string.camera_facing_external)
        else -> context.getString(R.string.common_other)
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
        context.getString(R.string.common_supported)
    } else {
        context.getString(R.string.common_not_supported)
    }

    val eisModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
    val eisText = if (eisModes != null && eisModes.any { it != CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF }) {
        context.getString(R.string.common_supported)
    } else {
        context.getString(R.string.common_not_supported)
    }

    val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        ?.let { "${it.lower} - ${it.upper}" }
        ?: "-"

    val exposureRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        ?.let { "${it.lower} ns - ${it.upper / 1_000_000} ms" }
        ?: "-"

    val flashAvailable = if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) context.getString(R.string.common_yes) else context.getString(R.string.common_no)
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
        CameraSpecItem(context.getString(R.string.camera_item_lens_facing), facing),
        CameraSpecItem(context.getString(R.string.camera_item_type), if (isLogical) context.getString(R.string.camera_type_logical) else context.getString(R.string.camera_type_physical)),
        CameraSpecItem(context.getString(R.string.camera_item_physical_ids), physicalChildren),
        CameraSpecItem(context.getString(R.string.camera_item_aperture), apertures),
        CameraSpecItem(context.getString(R.string.camera_item_focal_length), focalLengths),
        CameraSpecItem(context.getString(R.string.camera_item_iso), isoRange),
        CameraSpecItem(context.getString(R.string.camera_item_exposure), exposureRange),
        CameraSpecItem(context.getString(R.string.camera_item_ois), oisText),
        CameraSpecItem(context.getString(R.string.camera_item_eis), eisText),
        CameraSpecItem(context.getString(R.string.camera_item_flash), flashAvailable),
        CameraSpecItem(context.getString(R.string.camera_item_max_zoom), maxZoom),
        CameraSpecItem(context.getString(R.string.camera_item_sensor_size), sensorSizeText),
        CameraSpecItem(context.getString(R.string.camera_item_array_size), arrayResolutionText),
        CameraSpecItem(context.getString(R.string.camera_item_cfa), cfa),
        CameraSpecItem(context.getString(R.string.camera_item_orientation), orientation)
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
        ?.joinToString(", ") { mapAfMode(context, it) }
        ?: "-"
    val aeModes = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES)
        ?.joinToString(", ") { mapAeMode(context, it) }
        ?: "-"
    val awbModes = chars.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)
        ?.joinToString(", ") { mapAwbMode(context, it) }
        ?: "-"
    val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        ?.joinToString(", ") { mapCapability(context, it) }
        ?: "-"

    val capabilityItems = listOf(
        CameraSpecItem(context.getString(R.string.camera_item_hw_level), hwLevel),
        CameraSpecItem(context.getString(R.string.camera_item_af_modes), afModes),
        CameraSpecItem(context.getString(R.string.camera_item_ae_modes), aeModes),
        CameraSpecItem(context.getString(R.string.camera_item_awb_modes), awbModes),
        CameraSpecItem(context.getString(R.string.camera_item_capabilities), capabilities)
    )

    val resolutionItems = outputSizes.map { size ->
        CameraSpecItem(
            label = "${size.width} x ${size.height}",
            value = String.format(Locale.US, "%.1f MP", (size.width * size.height) / 1_000_000.0)
        )
    }

    val roleLabel = if (isLogical) context.getString(R.string.camera_role_logical) else context.getString(R.string.camera_role_physical)
    return CameraDeviceInfo(
        id = id,
        title = "$mpLabel - $facing ($roleLabel • ID $id)",
        subtitle = "$focalLengths • $apertures • $arrayResolutionText",
        lensSensorItems = lensSensorItems,
        capabilityItems = capabilityItems,
        resolutionItems = resolutionItems
    )
}

private fun mapAfMode(context: Context, mode: Int): String = when (mode) {
    CameraMetadata.CONTROL_AF_MODE_OFF -> context.getString(R.string.status_off)
    CameraMetadata.CONTROL_AF_MODE_AUTO -> context.getString(R.string.camera_value_auto)
    CameraMetadata.CONTROL_AF_MODE_MACRO -> context.getString(R.string.camera_af_macro)
    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO -> context.getString(R.string.camera_af_video)
    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE -> context.getString(R.string.camera_af_picture)
    CameraMetadata.CONTROL_AF_MODE_EDOF -> "EDOF"
    else -> context.getString(R.string.camera_mode_format, mode)
}

private fun mapAeMode(context: Context, mode: Int): String = when (mode) {
    CameraMetadata.CONTROL_AE_MODE_OFF -> context.getString(R.string.status_off)
    CameraMetadata.CONTROL_AE_MODE_ON -> context.getString(R.string.status_on)
    CameraMetadata.CONTROL_AE_MODE_ON_AUTO_FLASH -> context.getString(R.string.camera_ae_flash_auto)
    CameraMetadata.CONTROL_AE_MODE_ON_ALWAYS_FLASH -> context.getString(R.string.camera_ae_flash_always)
    CameraMetadata.CONTROL_AE_MODE_ON_AUTO_FLASH_REDEYE -> context.getString(R.string.camera_ae_flash_redeye)
    else -> context.getString(R.string.camera_mode_format, mode)
}

private fun mapAwbMode(context: Context, mode: Int): String = when (mode) {
    CameraMetadata.CONTROL_AWB_MODE_OFF -> context.getString(R.string.status_off)
    CameraMetadata.CONTROL_AWB_MODE_AUTO -> context.getString(R.string.camera_value_auto)
    CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT -> context.getString(R.string.camera_awb_incandescent)
    CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT -> context.getString(R.string.camera_awb_fluorescent)
    CameraMetadata.CONTROL_AWB_MODE_WARM_FLUORESCENT -> context.getString(R.string.camera_awb_warm_fluorescent)
    CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT -> context.getString(R.string.camera_awb_daylight)
    CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT -> context.getString(R.string.camera_awb_cloudy)
    CameraMetadata.CONTROL_AWB_MODE_TWILIGHT -> context.getString(R.string.camera_awb_twilight)
    CameraMetadata.CONTROL_AWB_MODE_SHADE -> context.getString(R.string.camera_awb_shade)
    else -> context.getString(R.string.camera_mode_format, mode)
}

private fun mapCapability(context: Context, cap: Int): String = when (cap) {
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE -> context.getString(R.string.camera_cap_backward)
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR -> context.getString(R.string.camera_cap_manual_sensor)
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING -> context.getString(R.string.camera_cap_manual_post)
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW -> "RAW"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_PRIVATE_REPROCESSING -> context.getString(R.string.camera_cap_private_reproc)
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_READ_SENSOR_SETTINGS -> context.getString(R.string.camera_cap_read_sensor)
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BURST_CAPTURE -> context.getString(R.string.camera_cap_burst)
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_YUV_REPROCESSING -> context.getString(R.string.camera_cap_yuv_reproc)
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT -> "Depth Output"
    CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA -> context.getString(R.string.camera_cap_multi_camera)
    else -> context.getString(R.string.camera_capability_format, cap)
}