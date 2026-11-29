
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
import android.nfc.NfcManager
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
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
import com.dan.deviceinfo.ui.screen.tests.BarometerTestScreen
import com.dan.deviceinfo.ui.screen.tests.BluetoothTestScreen
import com.dan.deviceinfo.ui.screen.tests.BrightnessTestScreen
import com.dan.deviceinfo.ui.screen.tests.CameraTestScreen
import com.dan.deviceinfo.ui.screen.tests.CellularTestScreen
import com.dan.deviceinfo.ui.screen.tests.ChargingTestScreen
import com.dan.deviceinfo.ui.screen.tests.CompassTestScreen
import com.dan.deviceinfo.ui.screen.tests.DisplayTestScreen
import com.dan.deviceinfo.ui.screen.tests.EarpieceTestScreen
import com.dan.deviceinfo.ui.screen.tests.FingerprintTestScreen
import com.dan.deviceinfo.ui.screen.tests.FlashlightTestScreen
import com.dan.deviceinfo.ui.screen.tests.GpsTestScreen
import com.dan.deviceinfo.ui.screen.tests.GyroscopeTestScreen
import com.dan.deviceinfo.ui.screen.tests.HeadsetTestScreen
import com.dan.deviceinfo.ui.screen.tests.LightSensorTestScreen
import com.dan.deviceinfo.ui.screen.tests.LoudspeakerTestScreen
import com.dan.deviceinfo.ui.screen.tests.MicrophoneTestScreen
import com.dan.deviceinfo.ui.screen.tests.MultitouchTestScreen
import com.dan.deviceinfo.ui.screen.tests.NfcTestScreen
import com.dan.deviceinfo.ui.screen.tests.ProximityTestScreen
import com.dan.deviceinfo.ui.screen.tests.StepCounterTestScreen
import com.dan.deviceinfo.ui.screen.tests.TouchscreenTestScreen
import com.dan.deviceinfo.ui.screen.tests.UsbOtgTestScreen
import com.dan.deviceinfo.ui.screen.tests.VibrationTestScreen
import com.dan.deviceinfo.ui.screen.tests.VolumeButtonsTestScreen
import com.dan.deviceinfo.ui.screen.tests.WifiTestScreen

private enum class HardwareTestId(val title: String, val description: String) {
    DISPLAY("Tampilan", "Verifikasi kejelasan warna & piksel layar"),
    BRIGHTNESS("Kecerahan Layar", "Uji responsivitas tingkat kecerahan layar"),
    MULTITOUCH("Multisentuh", "Dukungan sentuhan banyak jari"),
    TOUCHSCREEN("Layar Sentuh", "Responsivitas layar sentuh"),
    CAMERA("Kamera", "Uji setiap lensa kamera secara individu"),
    FLASHLIGHT("Senter", "Ketuk untuk menguji lampu senter"),
    LOUDSPEAKER("Loudspeaker", "Ketuk untuk menguji speaker utama"),
    EARPIECE("Speaker Telinga", "Dukungan speaker panggilan telepon"),
    HEADSET("Headset & Audio", "Deteksi audio eksternal & uji stereo Kiri/Kanan"),
    MICROPHONE("Mikrofon", "Dukungan perekaman suara mikrofon"),
    PROXIMITY("Kedekatan Telinga", "Ketuk untuk menguji sensor jarak"),
    LIGHT("Sensor Cahaya", "Ketuk untuk menguji sensor cahaya sekitar"),
    ACCELEROMETER("Akselerometer", "Ketuk untuk menguji arah akselerasi"),
    GYROSCOPE("Giroskop", "Ketuk untuk menguji rotasi 3-sumbu"),
    COMPASS("Kompas", "Ketuk untuk menguji arah & medan magnet"),
    BAROMETER("Barometer", "Ketuk untuk menguji sensor tekanan udara"),
    STEP_COUNTER("Penghitung Langkah", "Ketuk untuk menguji detektor langkah"),
    CHARGING("Mengisi Daya", "Ketuk untuk memeriksa pengisian daya"),
    USB_OTG("USB OTG", "Deteksi perangkat eksternal via USB Host"),
    VIBRATION("Getaran", "Ketuk untuk menguji motor getar"),
    WIFI("Wi-Fi", "Uji status adapter & detail koneksi Wi-Fi"),
    BLUETOOTH("Bluetooth", "Ketuk untuk memeriksa adapter Bluetooth"),
    GPS("GPS & GNSS", "Uji penguncian satelit & koordinat lokasi"),
    NFC("NFC", "Uji pembacaan kartu/tag NFC"),
    CELLULAR("SIM & Seluler", "Periksa status kartu SIM & jaringan seluler"),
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

    val results = remember {
        mutableStateMapOf<HardwareTestId, TestResult>().apply {
            HardwareTestId.entries.forEach { id ->
                put(
                    id,
                    if (isHardwareAvailable(context, pm, sensorManager, cameraManager, id)) {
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
                onClick = {
                    if (currentStatus == TestResult.UNAVAILABLE) {
                        Toast.makeText(
                            context,
                            "${test.title} tidak tersedia di perangkat ini",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        activeTest = test
                    }
                },
                onLongClick = {
                    copyTestValue(
                        context,
                        test.title,
                        "${currentStatus.label} • ${test.description}"
                    )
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
        val onBack = { activeTest = null }
        val onFail = {
            results[currentTest] = TestResult.FAILED
            activeTest = null
        }
        val onPass = {
            results[currentTest] = TestResult.PASSED
            activeTest = null
        }

        Dialog(
            onDismissRequest = onBack,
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
                    HardwareTestId.DISPLAY -> DisplayTestScreen(onBack, onFail, onPass)
                    HardwareTestId.BRIGHTNESS -> BrightnessTestScreen(onBack, onFail, onPass)
                    HardwareTestId.MULTITOUCH -> MultitouchTestScreen(onBack, onFail, onPass)
                    HardwareTestId.TOUCHSCREEN -> TouchscreenTestScreen(onBack, onFail, onPass)
                    HardwareTestId.CAMERA -> CameraTestScreen(onBack, onFail, onPass)
                    HardwareTestId.FLASHLIGHT -> FlashlightTestScreen(onBack, onFail, onPass)
                    HardwareTestId.LOUDSPEAKER -> LoudspeakerTestScreen(onBack, onFail, onPass)
                    HardwareTestId.EARPIECE -> EarpieceTestScreen(onBack, onFail, onPass)
                    HardwareTestId.HEADSET -> HeadsetTestScreen(onBack, onFail, onPass)
                    HardwareTestId.MICROPHONE -> MicrophoneTestScreen(onBack, onFail, onPass)
                    HardwareTestId.PROXIMITY -> ProximityTestScreen(onBack, onFail, onPass)
                    HardwareTestId.LIGHT -> LightSensorTestScreen(onBack, onFail, onPass)
                    HardwareTestId.ACCELEROMETER -> AccelerometerTestScreen(onBack, onFail, onPass)
                    HardwareTestId.GYROSCOPE -> GyroscopeTestScreen(onBack, onFail, onPass)
                    HardwareTestId.COMPASS -> CompassTestScreen(onBack, onFail, onPass)
                    HardwareTestId.BAROMETER -> BarometerTestScreen(onBack, onFail, onPass)
                    HardwareTestId.STEP_COUNTER -> StepCounterTestScreen(onBack, onFail, onPass)
                    HardwareTestId.CHARGING -> ChargingTestScreen(onBack, onFail, onPass)
                    HardwareTestId.USB_OTG -> UsbOtgTestScreen(onBack, onFail, onPass)
                    HardwareTestId.VIBRATION -> VibrationTestScreen(onBack, onFail, onPass)
                    HardwareTestId.WIFI -> WifiTestScreen(onBack, onFail, onPass)
                    HardwareTestId.BLUETOOTH -> BluetoothTestScreen(onBack, onFail, onPass)
                    HardwareTestId.GPS -> GpsTestScreen(onBack, onFail, onPass)
                    HardwareTestId.NFC -> NfcTestScreen(onBack, onFail, onPass)
                    HardwareTestId.CELLULAR -> CellularTestScreen(onBack, onFail, onPass)
                    HardwareTestId.FINGERPRINT -> FingerprintTestScreen(onBack, onFail, onPass)
                    HardwareTestId.VOLUME_BUTTONS -> VolumeButtonsTestScreen(onBack, onFail, onPass)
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

private fun hasVibratorHardware(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator?.hasVibrator() == true
    } else {
        context.getSystemService(Vibrator::class.java)?.hasVibrator() == true
    }
}

private fun isHardwareAvailable(
    context: Context,
    pm: PackageManager,
    sensorManager: SensorManager?,
    cameraManager: CameraManager?,
    testId: HardwareTestId
): Boolean = when (testId) {
    HardwareTestId.DISPLAY,
    HardwareTestId.BRIGHTNESS,
    HardwareTestId.CHARGING,
    HardwareTestId.VOLUME_BUTTONS -> true

    HardwareTestId.MULTITOUCH -> pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH)
    HardwareTestId.TOUCHSCREEN -> pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    HardwareTestId.CAMERA -> cameraManager?.let {
        runCatching { it.cameraIdList.isNotEmpty() }.getOrDefault(false)
    } == true
    HardwareTestId.FLASHLIGHT -> cameraManager?.let(::findFlashCameraId) != null
    HardwareTestId.LOUDSPEAKER,
    HardwareTestId.HEADSET -> pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_OUTPUT)
    HardwareTestId.EARPIECE -> pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    HardwareTestId.MICROPHONE -> pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
    HardwareTestId.PROXIMITY -> sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
    HardwareTestId.LIGHT -> sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT) != null
    HardwareTestId.ACCELEROMETER -> sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    HardwareTestId.GYROSCOPE -> sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
    HardwareTestId.COMPASS -> sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null &&
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    HardwareTestId.BAROMETER -> sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE) != null
    HardwareTestId.STEP_COUNTER -> sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null ||
        sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
    HardwareTestId.USB_OTG -> pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    HardwareTestId.VIBRATION -> hasVibratorHardware(context)
    HardwareTestId.WIFI -> pm.hasSystemFeature(PackageManager.FEATURE_WIFI)
    HardwareTestId.BLUETOOTH -> context.getSystemService(BluetoothManager::class.java)?.adapter != null
    HardwareTestId.GPS -> pm.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)
    HardwareTestId.NFC -> pm.hasSystemFeature(PackageManager.FEATURE_NFC) &&
        context.getSystemService(NfcManager::class.java)?.defaultAdapter != null
    HardwareTestId.CELLULAR -> pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    HardwareTestId.FINGERPRINT -> pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
}