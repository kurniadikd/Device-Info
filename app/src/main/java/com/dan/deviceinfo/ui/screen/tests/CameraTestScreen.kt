@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.camera.camera2.interop.ExperimentalCamera2Interop::class
)

package com.dan.deviceinfo.ui.screen.tests

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.takeOrElse
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private data class IndividualCameraItem(
    val cameraId: String,
    val logicalCameraId: String,
    val physicalCameraId: String?,
    val title: String,
    val subtitle: String
)

@Composable
fun CameraTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameras by remember { mutableStateOf<List<IndividualCameraItem>>(emptyList()) }
    var selectedCamera by remember { mutableStateOf<IndividualCameraItem?>(null) }
    var testedCameraIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var linearZoom by remember { mutableFloatStateOf(0f) }
    var focusRequest by remember { mutableStateOf(UUID.randomUUID() to Offset.Unspecified) }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        val provider = try {
            ProcessCameraProvider.awaitInstance(context.applicationContext)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            errorMessage = e.localizedMessage ?: "Gagal memuat penyedia kamera"
            return@LaunchedEffect
        }
        cameraProvider = provider
        val enumerated = enumerateIndividualCameras(provider)
        cameras = enumerated
        if (selectedCamera == null) {
            selectedCamera = enumerated.firstOrNull()
        }
    }

    LaunchedEffect(hasPermission, cameraProvider, selectedCamera, lifecycleOwner) {
        val provider = cameraProvider ?: return@LaunchedEffect
        val target = selectedCamera ?: return@LaunchedEffect
        if (!hasPermission) return@LaunchedEffect

        errorMessage = null
        torchEnabled = false
        linearZoom = 0f

        val preview = Preview.Builder().build().apply {
            setSurfaceProvider { request ->
                surfaceRequest = request
                testedCameraIds = testedCameraIds + target.cameraId
            }
        }

        val selector = CameraSelector.Builder()
            .addCameraFilter { infos ->
                infos.filter { info ->
                    Camera2CameraInfo.from(info).cameraId == target.logicalCameraId
                }
            }
            .apply {
                if (target.physicalCameraId != null) {
                    setPhysicalCameraId(target.physicalCameraId)
                }
            }
            .build()

        try {
            provider.unbindAll()
            val bound = provider.bindToLifecycle(lifecycleOwner, selector, preview)
            activeCamera = bound
            awaitCancellation()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            errorMessage = e.localizedMessage ?: "Lensa ${target.title} tidak dapat dibuka langsung"
        } finally {
            provider.unbindAll()
            preview.setSurfaceProvider(null)
            activeCamera = null
            surfaceRequest = null
        }
    }

    val focusRequestId = focusRequest.first
    val showFocusIndicator = focusRequest.second.isSpecified
    val focusCoords = remember(focusRequestId) { focusRequest.second }

    if (showFocusIndicator) {
        LaunchedEffect(focusRequestId) {
            delay(1400)
            focusRequest = focusRequestId to Offset.Unspecified
        }
    }

    TestDetailScaffold(
        title = "Kamera",
        isPassEnabled = testedCameraIds.isNotEmpty(),
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        if (!hasPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(112.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = "photo_camera",
                            size = 48.dp,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Izin kamera diperlukan untuk menguji setiap lensa secara individu.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text("Berikan Izin Kamera")
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    val currentRequest = surfaceRequest
                    when {
                        errorMessage != null -> {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                MaterialSymbol.Outlined.Rounded(
                                    icon = "warning",
                                    size = 40.dp,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = errorMessage.orEmpty(),
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        currentRequest != null -> {
                            val coordinateTransformer = remember { MutableCoordinateTransformer() }
                            CameraXViewfinder(
                                surfaceRequest = currentRequest,
                                coordinateTransformer = coordinateTransformer,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(activeCamera, currentRequest) {
                                        detectTapGestures { tapOffset ->
                                            val cam = activeCamera ?: return@detectTapGestures
                                            val surfacePoint = with(coordinateTransformer) {
                                                tapOffset.transform()
                                            }
                                            val factory = SurfaceOrientedMeteringPointFactory(
                                                currentRequest.resolution.width.toFloat(),
                                                currentRequest.resolution.height.toFloat()
                                            )
                                            val point = factory.createPoint(
                                                surfacePoint.x,
                                                surfacePoint.y
                                            )
                                            val action = FocusMeteringAction.Builder(
                                                point,
                                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                            ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
                                            cam.cameraControl.startFocusAndMetering(action)
                                            focusRequest = UUID.randomUUID() to tapOffset
                                        }
                                    }
                            )

                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "${selectedCamera?.title ?: "Kamera"} • ${currentRequest.resolution.width}×${currentRequest.resolution.height}",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }

                            if (activeCamera?.cameraInfo?.hasFlashUnit() == true) {
                                FilledTonalIconButton(
                                    onClick = {
                                        val next = !torchEnabled
                                        torchEnabled = next
                                        activeCamera?.cameraControl?.enableTorch(next)
                                    },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp)
                                ) {
                                    MaterialSymbol.Outlined.Rounded(
                                        icon = if (torchEnabled) "flash_on" else "flash_off",
                                        size = 22.dp
                                    )
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = showFocusIndicator,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset { focusCoords.takeOrElse { Offset.Zero }.round() }
                                    .offset((-24).dp, (-24).dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                )
                            }
                        }

                        else -> {
                            ContainedLoadingIndicator()
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Zoom",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = linearZoom,
                            onValueChange = { value ->
                                linearZoom = value
                                activeCamera?.cameraControl?.setLinearZoom(value)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${testedCameraIds.size}/${cameras.size} diuji",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
                ) {
                    itemsIndexed(
                        items = cameras,
                        key = { _, item -> "${item.logicalCameraId}_${item.cameraId}" }
                    ) { index, item ->
                        val isSelected = selectedCamera?.cameraId == item.cameraId
                        val isTested = item.cameraId in testedCameraIds

                        SegmentedListItem(
                            onClick = { selectedCamera = item },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = cameras.size
                            ),
                            colors = ListItemDefaults.colors(
                                containerColor = when {
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    isTested -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                }
                            ),
                            trailingContent = {
                                Text(
                                    text = when {
                                        isTested -> "✓"
                                        isSelected -> "Aktif"
                                        else -> "Uji"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isTested || isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            },
                            supportingContent = { Text(item.subtitle) },
                            content = { Text(item.title) }
                        )
                    }
                }
            }
        }
    }
}

private fun enumerateIndividualCameras(provider: ProcessCameraProvider): List<IndividualCameraItem> {
    val result = mutableListOf<IndividualCameraItem>()
    val seenIds = mutableSetOf<String>()

    fun buildItem(
        info: CameraInfo,
        logicalId: String,
        physicalId: String?
    ): IndividualCameraItem {
        val cam2 = Camera2CameraInfo.from(info)
        val id = cam2.cameraId
        val facing = when (info.lensFacing) {
            CameraSelector.LENS_FACING_BACK -> "Belakang"
            CameraSelector.LENS_FACING_FRONT -> "Depan"
            CameraSelector.LENS_FACING_EXTERNAL -> "Eksternal"
            else -> "Kamera"
        }

        val zoomRatio = info.intrinsicZoomRatio
        val lensRole = when {
            zoomRatio < 0.95f -> "Ultra-lebar"
            zoomRatio > 1.15f -> "Telefoto"
            else -> "Utama / Standar"
        }

        val rect = cam2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        val mpText = rect?.let {
            val mp = (it.width().toLong() * it.height().toLong()) / 1_000_000.0
            String.format(Locale.US, "%.1f MP", mp)
        }
        val focalText = cam2.getCameraCharacteristic(
            CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
        )?.firstOrNull()?.let {
            String.format(Locale.US, "%.1f mm", it)
        }
        val apertureText = cam2.getCameraCharacteristic(
            CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES
        )?.firstOrNull()?.let {
            String.format(Locale.US, "f/%.1f", it)
        }

        val specs = listOfNotNull(mpText, focalText, apertureText, "ID $id")
            .joinToString(" • ")

        return IndividualCameraItem(
            cameraId = id,
            logicalCameraId = logicalId,
            physicalCameraId = physicalId,
            title = "Kamera $facing ($lensRole)",
            subtitle = specs
        )
    }

    provider.availableCameraInfos.forEach { logicalInfo ->
        val logicalId = Camera2CameraInfo.from(logicalInfo).cameraId
        if (seenIds.add(logicalId)) {
            result += buildItem(
                info = logicalInfo,
                logicalId = logicalId,
                physicalId = null
            )
        }
        if (logicalInfo.isLogicalMultiCameraSupported) {
            logicalInfo.physicalCameraInfos.forEach { physInfo ->
                val physId = Camera2CameraInfo.from(physInfo).cameraId
                if (seenIds.add(physId)) {
                    result += buildItem(
                        info = physInfo,
                        logicalId = logicalId,
                        physicalId = physId
                    )
                }
            }
        }
    }

    return result
}