@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Vibrator
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dan.deviceinfo.ui.screen.tests.AccelerometerTestScreen
import com.dan.deviceinfo.ui.screen.tests.BluetoothTestScreen
import com.dan.deviceinfo.ui.screen.tests.ChargingTestScreen
import com.dan.deviceinfo.ui.screen.tests.DisplayTestScreen
import com.dan.deviceinfo.ui.screen.tests.EarpieceTestScreen
import com.dan.deviceinfo.ui.screen.tests.FingerprintTestScreen
import com.dan.deviceinfo.ui.screen.tests.FlashlightTestScreen
import com.dan.deviceinfo.ui.screen.tests.LightSensorTestScreen
import com.dan.deviceinfo.ui.screen.tests.LoudspeakerTestScreen
import com.dan.deviceinfo.ui.screen.tests.MicrophoneTestScreen
import com.dan.deviceinfo.ui.screen.tests.MultitouchTestScreen
import com.dan.deviceinfo.ui.screen.tests.ProximityTestScreen
import com.dan.deviceinfo.ui.screen.tests.TouchscreenTestScreen
import com.dan.deviceinfo.ui.screen.tests.VibrationTestScreen
import com.dan.deviceinfo.ui.screen.tests.VolumeButtonsTestScreen

private enum class HardwareTestId(val title: String, val description: String) {
    DISPLAY("Tampilan", "Verifikasi kejelasan warna & piksel layar"),
    MULTITOUCH("Multisentuh", "Dukungan sentuhan banyak jari"),
    TOUCHSCREEN("Layar Sentuh", "Responsivitas layar sentuh"),
    FLASHLIGHT("Senter", "Ketuk untuk menguji lampu senter"),
    LOUDSPEAKER("Loudspeaker", "Ketuk untuk menguji speaker utama"),
    EARPIECE("Speaker Telinga", "Dukungan speaker panggilan telepon"),
    MICROPHONE("Mikrofon", "Dukungan perekaman suara mikrofon"),
    PROXIMITY("Kedekatan Telinga", "Ketuk untuk menguji sensor jarak"),
    LIGHT("Sensor Cahaya", "Ketuk untuk menguji sensor cahaya sekitar"),
    ACCELEROMETER("Akselerometer", "Ketuk untuk menguji arah akselerasi"),
    CHARGING("Mengisi Daya", "Ketuk untuk memeriksa pengisian daya"),
    VIBRATION("Getaran", "Ketuk untuk menguji motor getar"),
    BLUETOOTH("Bluetooth", "Ketuk untuk memeriksa adapter Bluetooth"),
    FINGERPRINT("Tes Sidik Jari", "Ketuk untuk memeriksa autentikasi sidik jari"),
    VOLUME_BUTTONS("Tombol Volume", "Verifikasi tombol fisik Volume Naik dan Turun")
}

private enum class TestResult(val label: String) {
    UNTESTED("Belum Diuji"),
    PASSED("Lulus"),
    FAILED("Gagal"),
    UNAVAILABLE("Tidak Tersedia")
}

@Composable
fun TestsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pm = remember { context.packageManager }
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val cameraManager = remember { context.getSystemService(CameraManager::class.java) }
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }

    val results = remember {
        mutableStateMapOf<HardwareTestId, TestResult>().apply {
            HardwareTestId.entries.forEach { id ->
                put(
                    id,
                    if (isHardwareAvailable(context, pm, sensorManager, cameraManager, vibrator, id)) {
                        TestResult.UNTESTED
                    } else {
                        TestResult.UNAVAILABLE
                    }
                )
            }
        }
    }

    var activeTest by remember { mutableStateOf<HardwareTestId?>(null) }

    val totalCount = HardwareTestId.entries.size
    val itemColors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item(key = "header_interactive") {
            Text(
                text = "Interaktif",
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
            items = HardwareTestId.entries,
            key = { _, test -> test.name }
        ) { index, test ->
            val currentStatus = results[test] ?: TestResult.UNTESTED

            SegmentedListItem(
                onClick = { activeTest = test },
                onLongClick = {
                    copyTestValue(context, test.title, "${currentStatus.label} • ${test.description}")
                },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = totalCount),
                colors = itemColors,
                supportingContent = { Text(test.description) },
                trailingContent = {
                    Text(
                        text = when (currentStatus) {
                            TestResult.PASSED -> "✓"
                            TestResult.FAILED -> "✕"
                            TestResult.UNTESTED -> "?"
                            TestResult.UNAVAILABLE -> "-"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = when (currentStatus) {
                            TestResult.PASSED -> MaterialTheme.colorScheme.primary
                            TestResult.FAILED -> MaterialTheme.colorScheme.error
                            TestResult.UNTESTED -> MaterialTheme.colorScheme.tertiary
                            TestResult.UNAVAILABLE -> MaterialTheme.colorScheme.outline
                        }
                    )
                },
                content = { Text(test.title) }
            )
        }
    }

    activeTest?.let { currentTest ->
        Dialog(
            onDismissRequest = { activeTest = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                when (currentTest) {
                    HardwareTestId.DISPLAY -> DisplayTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.MULTITOUCH -> MultitouchTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.TOUCHSCREEN -> TouchscreenTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.FLASHLIGHT -> FlashlightTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.LOUDSPEAKER -> LoudspeakerTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.EARPIECE -> EarpieceTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.MICROPHONE -> MicrophoneTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.PROXIMITY -> ProximityTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.LIGHT -> LightSensorTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.ACCELEROMETER -> AccelerometerTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.CHARGING -> ChargingTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.VIBRATION -> VibrationTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.BLUETOOTH -> BluetoothTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.FINGERPRINT -> FingerprintTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )

                    HardwareTestId.VOLUME_BUTTONS -> VolumeButtonsTestScreen(
                        onBack = { activeTest = null },
                        onFail = {
                            results[currentTest] = TestResult.FAILED
                            activeTest = null
                        },
                        onPass = {
                            results[currentTest] = TestResult.PASSED
                            activeTest = null
                        }
                    )
                }
            }
        }
    }
}

private fun copyTestValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun findFlashCameraId(cameraManager: CameraManager): String? = runCatching {
    cameraManager.cameraIdList.firstOrNull { id ->
        cameraManager.getCameraCharacteristics(id)
            .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }
}.getOrNull()

private fun isHardwareAvailable(
    context: Context,
    pm: PackageManager,
    sensorManager: SensorManager?,
    cameraManager: CameraManager?,
    vibrator: Vibrator?,
    testId: HardwareTestId
): Boolean = when (testId) {
    HardwareTestId.DISPLAY -> true
    HardwareTestId.MULTITOUCH -> pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH)
    HardwareTestId.TOUCHSCREEN -> pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    HardwareTestId.FLASHLIGHT -> cameraManager?.let(::findFlashCameraId) != null
    HardwareTestId.LOUDSPEAKER -> pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_OUTPUT)
    HardwareTestId.EARPIECE -> pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    HardwareTestId.MICROPHONE -> pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
    HardwareTestId.PROXIMITY -> sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
    HardwareTestId.LIGHT -> sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT) != null
    HardwareTestId.ACCELEROMETER -> sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    HardwareTestId.CHARGING -> true
    HardwareTestId.VIBRATION -> vibrator?.hasVibrator() == true
    HardwareTestId.BLUETOOTH -> context.getSystemService(BluetoothManager::class.java)?.adapter != null
    HardwareTestId.FINGERPRINT -> pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
    HardwareTestId.VOLUME_BUTTONS -> true
}