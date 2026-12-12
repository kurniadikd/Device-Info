@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol

@Composable
fun FlashlightTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val cameraManager = remember { context.getSystemService(CameraManager::class.java) }
    val flashCameraId = remember(cameraManager) {
        runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    var isTorchOn by remember { mutableStateOf(false) }

    fun setTorch(enabled: Boolean) {
        val id = flashCameraId ?: return
        runCatching {
            cameraManager?.setTorchMode(id, enabled)
            isTorchOn = enabled
        }
    }

    LaunchedEffect(flashCameraId) {
        if (flashCameraId != null) {
            setTorch(true)
        }
    }

    DisposableEffect(flashCameraId) {
        onDispose {
            if (flashCameraId != null && isTorchOn) {
                runCatching { cameraManager?.setTorchMode(flashCameraId, false) }
            }
        }
    }

    TestDetailScaffold(
        title = stringResource(R.string.test_title_flashlight),
        promptText = if (flashCameraId != null) {
            "Apakah senternya berfungsi?"
        } else {
            "Perangkat ini tidak memiliki lampu flash."
        },
        isPassEnabled = flashCameraId != null,
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = if (isTorchOn) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier
                    .size(136.dp)
                    .clickable(enabled = flashCameraId != null) {
                        setTorch(!isTorchOn)
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = if (isTorchOn) "flashlight_on" else "flashlight_off",
                        size = 56.dp,
                        tint = if (isTorchOn) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Text(
                text = when {
                    flashCameraId == null -> stringResource(R.string.flash_unavailable)
                    isTorchOn -> stringResource(R.string.flash_on)
                    else -> stringResource(R.string.flash_off)
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 24.dp)
            )

            Text(
                text = stringResource(R.string.flash_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}