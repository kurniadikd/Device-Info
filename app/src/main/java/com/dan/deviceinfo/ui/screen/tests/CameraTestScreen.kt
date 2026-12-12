@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.MeteringRectangle
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.takeOrElse
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class CameraAspectOption(
    val label: String,
    val ratioLandscape: Float,
    val previewSize: Size
)

private data class IndividualCameraSpec(
    val id: String,
    val parentLogicalId: String?,
    val isLogical: Boolean,
    val shortLabel: String,
    val fullTitle: String,
    val detailSubtitle: String,
    val lensFacing: Int,
    val sensorOrientation: Int,
    val hasFlash: Boolean,
    val activeArraySize: Rect?,
    val maxDigitalZoom: Float,
    val zoomRange: ClosedFloatingPointRange<Float>?,
    val supportedAfModes: IntArray,
    val aspectOptions: List<CameraAspectOption>
)

@Composable
fun CameraTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current

    BackHandler { onFail() }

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

    val cameras = remember(context) { discoverAllTestCameras(context) }
    var selectedCamera by remember(cameras) { mutableStateOf(cameras.firstOrNull()) }
    var selectedAspect by remember(selectedCamera) {
        val options = selectedCamera?.aspectOptions.orEmpty()
        mutableStateOf(
            options.firstOrNull { it.label == "4:3" }
                ?: options.firstOrNull { it.label == "16:9" }
                ?: options.firstOrNull()
        )
    }

    var testedCameraIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var torchEnabled by remember(selectedCamera) { mutableStateOf(false) }
    var zoomProgress by remember(selectedCamera) { mutableFloatStateOf(0f) }
    var isStreaming by remember(selectedCamera, selectedAspect) { mutableStateOf(false) }
    var errorMessage by remember(selectedCamera, selectedAspect) { mutableStateOf<String?>(null) }
    var focusIndicator by remember { mutableStateOf(UUID.randomUUID() to Offset.Unspecified) }

    val activeFocusId = focusIndicator.first
    val showFocusIndicator = focusIndicator.second.isSpecified
    val focusOffset = remember(activeFocusId) { focusIndicator.second }

    if (showFocusIndicator) {
        LaunchedEffect(activeFocusId) {
            delay(1300)
            focusIndicator = activeFocusId to Offset.Unspecified
        }
    }

    val configuration = LocalConfiguration.current
    val view = LocalView.current
    val displayRotationDegrees = remember(configuration, view) {
        val rotation = view.display?.rotation ?: Surface.ROTATION_0
        when (rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim)
    ) {
        if (!hasPermission) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MaterialSymbol.Outlined.Rounded(
                    icon = "photo_camera",
                    size = 56.dp,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.camera_permission_needed),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(R.string.camera_grant_button))
                }
            }
        } else if (cameras.isEmpty()) {
            Text(
                text = stringResource(R.string.camera_none),
                color = MaterialTheme.colorScheme.inverseOnSurface,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            val activeCam = selectedCamera ?: cameras.first()
            val activeRatio = selectedAspect ?: activeCam.aspectOptions.firstOrNull()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && activeRatio != null) {
                Camera2FullScreenPreview(
                    cameraSpec = activeCam,
                    aspectOption = activeRatio,
                    displayRotationDegrees = displayRotationDegrees,
                    torchEnabled = torchEnabled,
                    zoomProgress = zoomProgress,
                    onStreamingStarted = {
                        isStreaming = true
                        errorMessage = null
                        testedCameraIds = testedCameraIds + activeCam.id
                    },
                    onError = { msg ->
                        isStreaming = false
                        errorMessage = msg
                    },
                    onTapFocus = { tapOffset ->
                        focusIndicator = UUID.randomUUID() to tapOffset
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LegacyCameraXFallbackPreview(
                    lensFacing = activeCam.lensFacing,
                    torchEnabled = torchEnabled,
                    zoomProgress = zoomProgress,
                    onStreamingStarted = {
                        isStreaming = true
                        errorMessage = null
                        testedCameraIds = testedCameraIds + activeCam.id
                    },
                    onError = { msg ->
                        isStreaming = false
                        errorMessage = msg
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (!isStreaming && errorMessage == null) {
                ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
            }

            errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = showFocusIndicator,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { focusOffset.takeOrElse { Offset.Zero }.round() }
                    .offset((-24).dp, (-24).dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                )
            }

            // HUD ATAS MENGAMBANG
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.large,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                val toggleSize = ButtonDefaults.ExtraSmallContainerHeight

                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = onBack,
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.size(40.dp)
                        ) {
                            MaterialSymbol.Outlined.Rounded(
                                icon = "arrow_back",
                                size = 20.dp
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeCam.fullTitle,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = buildString {
                                    append(activeCam.detailSubtitle)
                                    activeRatio?.let {
                                        append(" • ${it.previewSize.width}×${it.previewSize.height}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${testedCameraIds.size}/${cameras.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        if (activeCam.hasFlash) {
                            FilledTonalIconButton(
                                onClick = { torchEnabled = !torchEnabled },
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(40.dp)
                            ) {
                                MaterialSymbol.Outlined.Rounded(
                                    icon = if (torchEnabled) "flash_on" else "flash_off",
                                    size = 20.dp
                                )
                            }
                        }
                    }

                    // ButtonGroup standar non-connected scrollable (Kamera Individu)
                    ButtonGroup(
                        overflowIndicator = {},
                        horizontalArrangement = ButtonGroupDefaults.HorizontalArrangement,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        cameras.forEach { cam ->
                            val isSelected = cam.id == activeCam.id
                            val isTested = cam.id in testedCameraIds
                            customItem(
                                buttonGroupContent = {
                                    val interactionSource = remember { MutableInteractionSource() }
                                    ToggleButton(
                                        checked = isSelected,
                                        onCheckedChange = { selectedCamera = cam },
                                        shapes = ToggleButtonDefaults.shapesFor(toggleSize),
                                        contentPadding = ButtonDefaults.contentPaddingFor(
                                            toggleSize,
                                            hasStartIcon = isTested
                                        ),
                                        interactionSource = interactionSource,
                                        modifier = Modifier
                                            .heightIn(min = toggleSize)
                                            .animateWidth(interactionSource)
                                    ) {
                                        if (isTested) {
                                            MaterialSymbol.Outlined.Rounded(
                                                icon = "check",
                                                size = ButtonDefaults.iconSizeFor(toggleSize)
                                            )
                                            Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(toggleSize)))
                                        }
                                        Text(
                                            text = cam.shortLabel,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                },
                                menuContent = {}
                            )
                        }
                    }

                    // ButtonGroup standar non-connected scrollable (Aspect Ratio)
                    if (activeCam.aspectOptions.isNotEmpty()) {
                        ButtonGroup(
                            overflowIndicator = {},
                            horizontalArrangement = ButtonGroupDefaults.HorizontalArrangement,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            activeCam.aspectOptions.forEach { option ->
                                val isSelected = option.label == activeRatio?.label
                                customItem(
                                    buttonGroupContent = {
                                        val interactionSource = remember { MutableInteractionSource() }
                                        ToggleButton(
                                            checked = isSelected,
                                            onCheckedChange = { selectedAspect = option },
                                            shapes = ToggleButtonDefaults.shapesFor(toggleSize),
                                            contentPadding = ButtonDefaults.contentPaddingFor(
                                                toggleSize,
                                                hasStartIcon = false
                                            ),
                                            interactionSource = interactionSource,
                                            modifier = Modifier
                                                .heightIn(min = toggleSize)
                                                .animateWidth(interactionSource)
                                        ) {
                                            Text(
                                                text = option.label,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    },
                                    menuContent = {}
                                )
                            }
                        }
                    }
                }
            }
        }

        // KONTROL BAWAH MENGAMBANG (Zoom + Gagal / Lulus)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val activeCam = selectedCamera
            if (hasPermission && activeCam != null && activeCam.maxDigitalZoom > 1.05f) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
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
                            text = stringResource(R.string.camera_zoom),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = zoomProgress,
                            onValueChange = { zoomProgress = it },
                            modifier = Modifier.weight(1f)
                        )
                        val minZ = activeCam.zoomRange?.start ?: 1f
                        val maxZ = activeCam.zoomRange?.endInclusive ?: activeCam.maxDigitalZoom
                        val currentZ = minZ + (maxZ - minZ) * zoomProgress
                        Text(
                            text = String.format(Locale.US, "%.1fx", currentZ),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = onFail,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.size(56.dp)
                ) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = "close",
                        size = 28.dp
                    )
                }

                FilledIconButton(
                    onClick = onPass,
                    enabled = testedCameraIds.isNotEmpty(),
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.size(56.dp)
                ) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = "check",
                        size = 28.dp
                    )
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.P)
@Composable
private fun Camera2FullScreenPreview(
    cameraSpec: IndividualCameraSpec,
    aspectOption: CameraAspectOption,
    displayRotationDegrees: Int,
    torchEnabled: Boolean,
    zoomProgress: Float,
    onStreamingStarted: () -> Unit,
    onError: (String) -> Unit,
    onTapFocus: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cameraManager = remember { context.getSystemService(CameraManager::class.java) }

    val cameraThread = remember {
        HandlerThread("Camera2PreviewThread").apply { start() }
    }
    val cameraHandler = remember(cameraThread) { Handler(cameraThread.looper) }
    val cameraExecutor = remember(cameraHandler) {
        Executor { command -> cameraHandler.post(command) }
    }

    DisposableEffect(cameraThread) {
        onDispose {
            cameraThread.quitSafely()
        }
    }

    var previewSurface by remember(cameraSpec.id) { mutableStateOf<Surface?>(null) }
    var activeSession by remember { mutableStateOf<CameraCaptureSession?>(null) }
    var activeDevice by remember { mutableStateOf<CameraDevice?>(null) }

    fun buildPreviewRequest(
        device: CameraDevice,
        surface: Surface,
        torch: Boolean,
        zoom: Float,
        afRegion: MeteringRectangle? = null
    ): CaptureRequest.Builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
        addTarget(surface)
        if (CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE in cameraSpec.supportedAfModes) {
            set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
        } else if (CameraMetadata.CONTROL_AF_MODE_AUTO in cameraSpec.supportedAfModes) {
            set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_AUTO)
        }
        set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
        set(
            CaptureRequest.FLASH_MODE,
            if (torch && cameraSpec.hasFlash) CameraMetadata.FLASH_MODE_TORCH else CameraMetadata.FLASH_MODE_OFF
        )
        applyZoom(this, cameraSpec, zoom)
        if (afRegion != null) {
            set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_AUTO)
            set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(afRegion))
            set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(afRegion))
            set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_START)
        }
    }

    LaunchedEffect(cameraSpec.id, aspectOption.previewSize, previewSurface) {
        val surface = previewSurface ?: return@LaunchedEffect
        if (!surface.isValid || cameraManager == null) return@LaunchedEffect

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return@LaunchedEffect
        }

        var openedDevice: CameraDevice? = null
        var createdSession: CameraCaptureSession? = null
        val closedSignal = CompletableDeferred<Unit>()

        try {
            var usePhysicalFallback = false
            val directAttempt = openCameraSuspend(
                context = context,
                cameraManager = cameraManager,
                cameraId = cameraSpec.id,
                executor = cameraExecutor,
                onClosedCallback = { closedSignal.complete(Unit) }
            )

            val device = if (directAttempt.device != null) {
                directAttempt.device
            } else if (cameraSpec.parentLogicalId != null) {
                usePhysicalFallback = true
                val parentAttempt = openCameraSuspend(
                    context = context,
                    cameraManager = cameraManager,
                    cameraId = cameraSpec.parentLogicalId,
                    executor = cameraExecutor,
                    onClosedCallback = { closedSignal.complete(Unit) }
                )
                parentAttempt.device ?: throw IllegalStateException(
                    parentAttempt.errorMessage ?: context.getString(R.string.camera_open_failed, cameraSpec.id)
                )
            } else {
                throw IllegalStateException(
                    directAttempt.errorMessage ?: context.getString(R.string.camera_open_failed, cameraSpec.id)
                )
            }

            openedDevice = device
            activeDevice = device

            val outputConfig = OutputConfiguration(surface).apply {
                if (usePhysicalFallback) {
                    setPhysicalCameraId(cameraSpec.id)
                }
            }

            val session = createSessionSuspend(
                context = context,
                device = device,
                outputs = listOf(outputConfig),
                executor = cameraExecutor
            )
            createdSession = session
            activeSession = session

            val initialRequest = buildPreviewRequest(
                device = device,
                surface = surface,
                torch = torchEnabled,
                zoom = zoomProgress
            ).build()

            session.setRepeatingRequest(initialRequest, null, cameraHandler)
            onStreamingStarted()
            awaitCancellation()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            onError(e.localizedMessage ?: context.getString(R.string.camera_open_id_failed, cameraSpec.id))
        } finally {
            withContext(NonCancellable) {
                activeSession = null
                activeDevice = null
                runCatching { createdSession?.stopRepeating() }
                runCatching { createdSession?.close() }
                if (openedDevice != null) {
                    runCatching { openedDevice.close() }
                    withTimeoutOrNull(800L) { closedSignal.await() }
                }
            }
        }
    }

    LaunchedEffect(torchEnabled, zoomProgress) {
        val session = activeSession ?: return@LaunchedEffect
        val device = activeDevice ?: return@LaunchedEffect
        val surface = previewSurface ?: return@LaunchedEffect
        if (!surface.isValid) return@LaunchedEffect

        runCatching {
            val req = buildPreviewRequest(device, surface, torchEnabled, zoomProgress).build()
            session.setRepeatingRequest(req, null, cameraHandler)
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }

        val naturalSwap = cameraSpec.sensorOrientation == 90 || cameraSpec.sensorOrientation == 270
        val displayIsPortrait = displayRotationDegrees == 0 || displayRotationDegrees == 180
        val previewSwap = if (displayIsPortrait) naturalSwap else !naturalSwap

        val orientedWidth = if (previewSwap) aspectOption.previewSize.height else aspectOption.previewSize.width
        val orientedHeight = if (previewSwap) aspectOption.previewSize.width else aspectOption.previewSize.height
        val targetAspect = orientedWidth.toFloat() / orientedHeight.toFloat().coerceAtLeast(1f)

        val (fitWidthPx, fitHeightPx) = remember(maxWidthPx, maxHeightPx, targetAspect) {
            if (maxWidthPx / maxHeightPx > targetAspect) {
                val h = maxHeightPx
                val w = h * targetAspect
                w to h
            } else {
                val w = maxWidthPx
                val h = w / targetAspect
                w to h
            }
        }

        val fitWidthDp = with(density) { fitWidthPx.toDp() }
        val fitHeightDp = with(density) { fitHeightPx.toDp() }

        val correctionMatrix = remember(displayRotationDegrees, fitWidthPx, fitHeightPx) {
            if (displayRotationDegrees == 0) {
                null
            } else {
                Matrix().apply {
                    val cx = fitWidthPx / 2f
                    val cy = fitHeightPx / 2f
                    translate(cx, cy, 0f)
                    rotateZ(-displayRotationDegrees.toFloat())
                    if (displayRotationDegrees == 90 || displayRotationDegrees == 270) {
                        scale(fitHeightPx / fitWidthPx, fitWidthPx / fitHeightPx, 1f)
                    }
                    translate(-cx, -cy, 0f)
                }
            }
        }

        Box(
            modifier = Modifier
                .size(fitWidthDp, fitHeightDp)
                .pointerInput(cameraSpec.id, fitWidthPx, fitHeightPx, displayRotationDegrees) {
                    detectTapGestures { localTap ->
                        val offsetInRoot = Offset(
                            x = (maxWidthPx - fitWidthPx) / 2f + localTap.x,
                            y = (maxHeightPx - fitHeightPx) / 2f + localTap.y
                        )
                        onTapFocus(offsetInRoot)

                        val session = activeSession ?: return@detectTapGestures
                        val device = activeDevice ?: return@detectTapGestures
                        val surface = previewSurface ?: return@detectTapGestures
                        val activeArray = cameraSpec.activeArraySize ?: return@detectTapGestures
                        if (!surface.isValid) return@detectTapGestures

                        val region = computeMeteringRectangle(
                            tapX = localTap.x,
                            tapY = localTap.y,
                            viewWidth = fitWidthPx,
                            viewHeight = fitHeightPx,
                            sensorOrientation = cameraSpec.sensorOrientation,
                            displayRotationDegrees = displayRotationDegrees,
                            isFront = cameraSpec.lensFacing == CameraCharacteristics.LENS_FACING_FRONT,
                            activeArray = activeArray
                        )

                        runCatching {
                            val focusReq = buildPreviewRequest(
                                device = device,
                                surface = surface,
                                torch = torchEnabled,
                                zoom = zoomProgress,
                                afRegion = region
                            ).build()
                            session.capture(focusReq, null, cameraHandler)

                            val repeatReq = buildPreviewRequest(
                                device = device,
                                surface = surface,
                                torch = torchEnabled,
                                zoom = zoomProgress
                            ).build()
                            session.setRepeatingRequest(repeatReq, null, cameraHandler)
                        }
                    }
                }
        ) {
            key(cameraSpec.id) {
                AndroidEmbeddedExternalSurface(
                    modifier = Modifier.fillMaxSize(),
                    surfaceSize = IntSize(aspectOption.previewSize.width, aspectOption.previewSize.height),
                    transform = correctionMatrix
                ) {
                    onSurface { surface, _, _ ->
                        previewSurface = surface
                        surface.onDestroyed {
                            if (previewSurface === surface) {
                                previewSurface = null
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegacyCameraXFallbackPreview(
    lensFacing: Int,
    torchEnabled: Boolean,
    zoomProgress: Float,
    onStreamingStarted: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var camera by remember { mutableStateOf<Camera?>(null) }
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }

    LaunchedEffect(lensFacing, lifecycleOwner) {
        val provider = try {
            ProcessCameraProvider.awaitInstance(context.applicationContext)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            onError(e.localizedMessage ?: context.getString(R.string.camera_init_failed))
            return@LaunchedEffect
        }

        val preview = Preview.Builder().build().apply {
            setSurfaceProvider { req ->
                surfaceRequest = req
                onStreamingStarted()
            }
        }
        val selector = CameraSelector.Builder()
            .requireLensFacing(
                when (lensFacing) {
                    CameraCharacteristics.LENS_FACING_FRONT -> CameraSelector.LENS_FACING_FRONT
                    else -> CameraSelector.LENS_FACING_BACK
                }
            )
            .build()

        try {
            provider.unbindAll()
            camera = provider.bindToLifecycle(lifecycleOwner, selector, preview)
            awaitCancellation()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            onError(e.localizedMessage ?: context.getString(R.string.camera_cannot_open))
        } finally {
            provider.unbindAll()
            preview.setSurfaceProvider(null)
            camera = null
            surfaceRequest = null
        }
    }

    LaunchedEffect(torchEnabled, zoomProgress, camera) {
        camera?.cameraControl?.enableTorch(torchEnabled)
        camera?.cameraControl?.setLinearZoom(zoomProgress)
    }

    val req = surfaceRequest
    if (req != null) {
        CameraXViewfinder(
            surfaceRequest = req,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    }
}

private data class OpenCameraAttempt(
    val device: CameraDevice? = null,
    val errorMessage: String? = null
)

@RequiresApi(Build.VERSION_CODES.P)
private suspend fun openCameraSuspend(
    context: Context,
    cameraManager: CameraManager,
    cameraId: String,
    executor: Executor,
    onClosedCallback: () -> Unit
): OpenCameraAttempt = suspendCancellableCoroutine { cont ->
    val callback = object : CameraDevice.StateCallback() {
        override fun onOpened(device: CameraDevice) {
            if (cont.isActive) {
                cont.resume(OpenCameraAttempt(device = device))
            } else {
                device.close()
            }
        }

        override fun onDisconnected(device: CameraDevice) {
            device.close()
            if (cont.isActive) {
                cont.resume(OpenCameraAttempt(errorMessage = context.getString(R.string.camera_disconnected)))
            }
        }

        override fun onError(device: CameraDevice, error: Int) {
            device.close()
            if (cont.isActive) {
                cont.resume(OpenCameraAttempt(errorMessage = context.getString(R.string.camera_error_id, error, cameraId)))
            }
        }

        override fun onClosed(device: CameraDevice) {
            onClosedCallback()
        }
    }

    try {
        cameraManager.openCamera(cameraId, executor, callback)
    } catch (e: SecurityException) {
        if (cont.isActive) cont.resume(OpenCameraAttempt(errorMessage = e.localizedMessage))
    } catch (e: Exception) {
        if (cont.isActive) cont.resume(OpenCameraAttempt(errorMessage = e.localizedMessage))
    }
}

@RequiresApi(Build.VERSION_CODES.P)
private suspend fun createSessionSuspend(
    context: Context,
    device: CameraDevice,
    outputs: List<OutputConfiguration>,
    executor: Executor
): CameraCaptureSession = suspendCancellableCoroutine { cont ->
    val callback = object : CameraCaptureSession.StateCallback() {
        override fun onConfigured(session: CameraCaptureSession) {
            if (cont.isActive) {
                cont.resume(session)
            } else {
                session.close()
            }
        }

        override fun onConfigureFailed(session: CameraCaptureSession) {
            session.close()
            if (cont.isActive) {
                cont.resumeWith(Result.failure(IllegalStateException(context.getString(R.string.camera_session_failed))))
            }
        }
    }
    val config = SessionConfiguration(
        SessionConfiguration.SESSION_REGULAR,
        outputs,
        executor,
        callback
    )
    device.createCaptureSession(config)
}

private fun applyZoom(
    builder: CaptureRequest.Builder,
    spec: IndividualCameraSpec,
    progress: Float
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && spec.zoomRange != null) {
        val ratio = spec.zoomRange.start + (spec.zoomRange.endInclusive - spec.zoomRange.start) * progress
        builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, ratio.coerceIn(spec.zoomRange.start, spec.zoomRange.endInclusive))
        return
    }
    val activeArray = spec.activeArraySize ?: return
    val zoom = 1f + (spec.maxDigitalZoom - 1f) * progress
    if (zoom <= 1.01f) {
        builder.set(CaptureRequest.SCALER_CROP_REGION, activeArray)
        return
    }
    val centerX = activeArray.centerX()
    val centerY = activeArray.centerY()
    val halfW = (activeArray.width() / (2f * zoom)).roundToInt().coerceAtLeast(1)
    val halfH = (activeArray.height() / (2f * zoom)).roundToInt().coerceAtLeast(1)
    builder.set(
        CaptureRequest.SCALER_CROP_REGION,
        Rect(centerX - halfW, centerY - halfH, centerX + halfW, centerY + halfH)
    )
}

private fun computeMeteringRectangle(
    tapX: Float,
    tapY: Float,
    viewWidth: Float,
    viewHeight: Float,
    sensorOrientation: Int,
    displayRotationDegrees: Int,
    isFront: Boolean,
    activeArray: Rect
): MeteringRectangle {
    var nx = (tapX / viewWidth.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val ny = (tapY / viewHeight.coerceAtLeast(1f)).coerceIn(0f, 1f)
    if (isFront) {
        nx = 1f - nx
    }

    val relative = (sensorOrientation - displayRotationDegrees + 360) % 360
    val (sx, sy) = when (relative) {
        90 -> ny to (1f - nx)
        180 -> (1f - nx) to (1f - ny)
        270 -> (1f - ny) to nx
        else -> nx to ny
    }

    val cx = activeArray.left + (sx * activeArray.width()).roundToInt()
    val cy = activeArray.top + (sy * activeArray.height()).roundToInt()
    val halfBox = (min(activeArray.width(), activeArray.height()) * 0.08f).roundToInt().coerceAtLeast(32)

    val left = (cx - halfBox).coerceIn(activeArray.left, activeArray.right - 1)
    val top = (cy - halfBox).coerceIn(activeArray.top, activeArray.bottom - 1)
    val width = (halfBox * 2).coerceAtMost(activeArray.right - left)
    val height = (halfBox * 2).coerceAtMost(activeArray.bottom - top)

    return MeteringRectangle(left, top, width, height, MeteringRectangle.METERING_WEIGHT_MAX)
}

private fun discoverAllTestCameras(context: Context): List<IndividualCameraSpec> {
    val manager = context.getSystemService(CameraManager::class.java) ?: return emptyList()
    val logicalIds = runCatching { manager.cameraIdList.toList() }.getOrDefault(emptyList())

    val discovered = linkedMapOf<String, String?>()
    for (id in logicalIds) {
        discovered[id] = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val chars = manager.getCameraCharacteristics(id)
                for (physId in chars.physicalCameraIds) {
                    discovered.putIfAbsent(physId, id)
                }
            }
        }
    }

    for (probeId in 0..15) {
        val id = probeId.toString()
        if (!discovered.containsKey(id)) {
            if (runCatching { manager.getCameraCharacteristics(id) }.isSuccess) {
                discovered[id] = null
            }
        }
    }

    val seenSignatures = HashSet<String>()
    val result = mutableListOf<IndividualCameraSpec>()

    for ((id, parentLogicalId) in discovered) {
        val chars = runCatching { manager.getCameraCharacteristics(id) }.getOrNull() ?: continue
        val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
        val isBackwardCompatible =
            CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE in capabilities
        if (!isBackwardCompatible) continue

        val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSizes = streamMap?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
        if (previewSizes.isEmpty()) continue

        val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: CameraCharacteristics.LENS_FACING_BACK
        val focal = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
        val aperture = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.firstOrNull()
        val arraySize = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
        val signature = "$facing|$focal|$aperture|${arraySize?.width}x${arraySize?.height}"

        val isLogical = parentLogicalId == null && id in logicalIds
        if (!isLogical && !seenSignatures.add(signature)) continue
        seenSignatures.add(signature)

        val facingText = when (facing) {
            CameraCharacteristics.LENS_FACING_BACK -> context.getString(R.string.camera_facing_back)
            CameraCharacteristics.LENS_FACING_FRONT -> context.getString(R.string.camera_facing_front)
            CameraCharacteristics.LENS_FACING_EXTERNAL -> context.getString(R.string.camera_facing_external)
            else -> context.getString(R.string.camera_facing_generic)
        }

        val mpDouble = arraySize?.let {
            (it.width.toLong() * it.height.toLong()) / 1_000_000.0
        } ?: 0.0
        val mpLabel = if (mpDouble >= 10.0) {
            String.format(Locale.US, "%.0f MP", mpDouble)
        } else {
            String.format(Locale.US, "%.1f MP", mpDouble)
        }

        val focalText = focal?.let { String.format(Locale.US, "%.1f mm", it) }
        val apertureText = aperture?.let { String.format(Locale.US, "f/%.1f", it) }

        val shortLabel = when {
            facing == CameraCharacteristics.LENS_FACING_FRONT -> context.getString(R.string.camera_label_front, id)
            isLogical -> context.getString(R.string.camera_label_main, id)
            focal != null && focal < 2.8f -> "Wide • $id"
            focal != null && focal > 7.5f -> "Tele • $id"
            else -> context.getString(R.string.camera_label_lens, id)
        }

        val aspectOptions = buildSupportedAspectOptions(previewSizes)
        val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.let { range ->
                range.lower..range.upper
            }
        } else {
            null
        }

        result += IndividualCameraSpec(
            id = id,
            parentLogicalId = parentLogicalId,
            isLogical = isLogical,
            shortLabel = shortLabel,
            fullTitle = context.getString(R.string.camera_title, facingText, id),
            detailSubtitle = listOfNotNull(mpLabel, focalText, apertureText).joinToString(" • "),
            lensFacing = facing,
            sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90,
            hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true,
            activeArraySize = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE),
            maxDigitalZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f,
            zoomRange = zoomRange,
            supportedAfModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf(),
            aspectOptions = aspectOptions
        )
    }

    return result
}

private fun buildSupportedAspectOptions(sizes: List<Size>): List<CameraAspectOption> {
    val usable = sizes.filter { min(it.width, it.height) >= 240 }.ifEmpty { sizes }

    val grouped = linkedMapOf<String, MutableList<Size>>()
    for (size in usable) {
        val longSide = max(size.width, size.height)
        val shortSide = min(size.width, size.height)
        if (shortSide <= 0) continue

        val ratio = longSide.toFloat() / shortSide.toFloat()
        val label = mapRatioLabel(longSide, shortSide, ratio)
        grouped.getOrPut(label) { mutableListOf() }.add(size)
    }

    return grouped.entries.map { (label, groupSizes) ->
        val underFhd = groupSizes.filter { max(it.width, it.height) <= 1920 }
        val chosen = (underFhd.ifEmpty { groupSizes })
            .maxBy { it.width.toLong() * it.height.toLong() }
        val longSide = max(chosen.width, chosen.height)
        val shortSide = min(chosen.width, chosen.height)
        CameraAspectOption(
            label = label,
            ratioLandscape = longSide.toFloat() / shortSide.toFloat(),
            previewSize = chosen
        )
    }.sortedBy { it.ratioLandscape }
}

private fun mapRatioLabel(longSide: Int, shortSide: Int, ratio: Float): String {
    val standards = listOf(
        1.0f to "1:1",
        4f / 3f to "4:3",
        1.5f to "3:2",
        1.6f to "16:10",
        16f / 9f to "16:9",
        2.0f to "18:9",
        19f / 9f to "19:9",
        20f / 9f to "20:9",
        21f / 9f to "21:9"
    )
    standards.firstOrNull { (target, _) -> abs(ratio - target) <= 0.045f }?.let {
        return it.second
    }

    val divisor = gcd(longSide, shortSide)
    val rw = longSide / divisor
    val rh = shortSide / divisor
    return if (rw <= 30 && rh <= 30) {
        "$rw:$rh"
    } else {
        String.format(Locale.US, "%.1f:1", ratio)
    }
}

private fun gcd(a: Int, b: Int): Int {
    var x = a
    var y = b
    while (y != 0) {
        val temp = x % y
        x = y
        y = temp
    }
    return x.coerceAtLeast(1)
}