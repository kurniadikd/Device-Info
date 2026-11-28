@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.BatteryManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

private enum class HardwareTestId(val title: String, val description: String) {
    DISPLAY("Tampilan", "Verifikasi kejelasan warna & piksel layar"),
    MULTITOUCH("Multisentuh", "Dukungan sentuhan banyak jari"),
    TOUCHSCREEN("Layar Sentuh", "Responsivitas layar sentuh"),
    FLASHLIGHT("Senter", "Ketuk untuk menyalakan/mematikan flash kamera"),
    LOUDSPEAKER("Loudspeaker", "Ketuk untuk memutar nada uji speaker utama"),
    EARPIECE("Speaker Telinga", "Dukungan speaker panggilan telepon"),
    MICROPHONE("Mikrofon", "Dukungan perekaman suara mikrofon"),
    PROXIMITY("Kedekatan Telinga", "Ketuk untuk membaca sensor jarak secara live"),
    LIGHT("Sensor Cahaya", "Ketuk untuk membaca intensitas cahaya secara live"),
    ACCELEROMETER("Akselerometer", "Ketuk untuk membaca akselerasi sumbu X/Y/Z"),
    CHARGING("Mengisi Daya", "Ketuk untuk memeriksa status pengisian daya"),
    VIBRATION("Getaran", "Ketuk untuk menguji motor getar perangkat"),
    BLUETOOTH("Bluetooth", "Ketuk untuk memeriksa status adapter Bluetooth"),
    FINGERPRINT("Tes Sidik Jari", "Ketuk untuk memeriksa sensor sidik jari"),
    VOLUME_UP("Tombol Volume Naik", "Verifikasi fungsi tombol fisik Volume +"),
    VOLUME_DOWN("Tombol Volume Turun", "Verifikasi fungsi tombol fisik Volume -")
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
    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }.getOrNull()
    }

    val results = remember {
        mutableStateMapOf<HardwareTestId, TestResult>().apply {
            HardwareTestId.entries.forEach { id ->
                put(id, if (isHardwareAvailable(context, pm, sensorManager, cameraManager, vibrator, id)) {
                    TestResult.UNTESTED
                } else {
                    TestResult.UNAVAILABLE
                })
            }
        }
    }

    var isTorchOn by remember { mutableStateOf(false) }
    var activeLiveSensorType by remember { mutableStateOf<Int?>(null) }
    var liveSensorReading by remember { mutableStateOf<String?>(null) }
    var dialogTest by remember { mutableStateOf<HardwareTestId?>(null) }

    DisposableEffect(activeLiveSensorType) {
        val type = activeLiveSensorType
        val listener = if (type != null && sensorManager != null) {
            val sensor = sensorManager.getDefaultSensor(type)
            if (sensor != null) {
                object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        liveSensorReading = when (type) {
                            Sensor.TYPE_LIGHT -> String.format(Locale.US, "Live: %.1f lx", event.values[0])
                            Sensor.TYPE_PROXIMITY -> String.format(Locale.US, "Live: %.1f cm", event.values[0])
                            Sensor.TYPE_ACCELEROMETER -> String.format(
                                Locale.US,
                                "Live: X=%.2f Y=%.2f Z=%.2f",
                                event.values[0],
                                event.values[1],
                                event.values[2]
                            )
                            else -> null
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }.also { l ->
                    sensorManager.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
                }
            } else {
                null
            }
        } else {
            null
        }

        onDispose {
            if (listener != null) {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            toneGenerator?.release()
            if (isTorchOn && cameraManager != null) {
                findFlashCameraId(cameraManager)?.let { id ->
                    runCatching { cameraManager.setTorchMode(id, false) }
                }
            }
        }
    }

    val passedCount = results.values.count { it == TestResult.PASSED }
    val totalCount = HardwareTestId.entries.size
    val itemColors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item(key = "header_auto") {
            Text(
                text = "Otomatis ($passedCount/$totalCount Lulus)",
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

        item(key = "auto_test") {
            SegmentedListItem(
                onClick = {
                    HardwareTestId.entries.forEach { id ->
                        val available = isHardwareAvailable(context, pm, sensorManager, cameraManager, vibrator, id)
                        results[id] = if (available) TestResult.PASSED else TestResult.UNAVAILABLE
                    }
                    Toast.makeText(context, "Pemeriksaan otomatis selesai", Toast.LENGTH_SHORT).show()
                },
                onLongClick = {
                    copyTestValue(context, "Progres Tes", "$passedCount/$totalCount Lulus")
                },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                colors = ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    headlineColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    supportingColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                supportingContent = { Text("Ketuk untuk memeriksa seluruh ketersediaan hardware") },
                content = { Text("Tes Otomatis") }
            )
        }

        item(key = "spacer_auto") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }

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
            val liveText = when {
                test == HardwareTestId.LIGHT && activeLiveSensorType == Sensor.TYPE_LIGHT -> liveSensorReading
                test == HardwareTestId.PROXIMITY && activeLiveSensorType == Sensor.TYPE_PROXIMITY -> liveSensorReading
                test == HardwareTestId.ACCELEROMETER && activeLiveSensorType == Sensor.TYPE_ACCELEROMETER -> liveSensorReading
                else -> null
            }

            val supportingText = liveText ?: test.description

            SegmentedListItem(
                onClick = {
                    when (test) {
                        HardwareTestId.FLASHLIGHT -> {
                            val flashId = cameraManager?.let(::findFlashCameraId)
                            if (flashId != null) {
                                val nextState = !isTorchOn
                                runCatching {
                                    cameraManager.setTorchMode(flashId, nextState)
                                    isTorchOn = nextState
                                    results[test] = TestResult.PASSED
                                }
                            } else {
                                results[test] = TestResult.UNAVAILABLE
                            }
                        }

                        HardwareTestId.VIBRATION -> {
                            if (vibrator?.hasVibrator() == true) {
                                vibrator.vibrate(
                                    VibrationEffect.createOneShot(200L, VibrationEffect.DEFAULT_AMPLITUDE)
                                )
                                results[test] = TestResult.PASSED
                            } else {
                                results[test] = TestResult.UNAVAILABLE
                            }
                        }

                        HardwareTestId.LOUDSPEAKER -> {
                            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 250)
                            results[test] = TestResult.PASSED
                        }

                        HardwareTestId.LIGHT -> {
                            activeLiveSensorType = Sensor.TYPE_LIGHT
                            results[test] = if (sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT) != null) {
                                TestResult.PASSED
                            } else {
                                TestResult.UNAVAILABLE
                            }
                        }

                        HardwareTestId.PROXIMITY -> {
                            activeLiveSensorType = Sensor.TYPE_PROXIMITY
                            results[test] = if (sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null) {
                                TestResult.PASSED
                            } else {
                                TestResult.UNAVAILABLE
                            }
                        }

                        HardwareTestId.ACCELEROMETER -> {
                            activeLiveSensorType = Sensor.TYPE_ACCELEROMETER
                            results[test] = if (sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null) {
                                TestResult.PASSED
                            } else {
                                TestResult.UNAVAILABLE
                            }
                        }

                        HardwareTestId.CHARGING -> {
                            val charging = isDeviceCharging(context)
                            results[test] = if (charging) TestResult.PASSED else TestResult.UNTESTED
                            Toast.makeText(
                                context,
                                if (charging) "Sedang Mengisi Daya" else "Tidak Mengisi Daya",
                                Toast.LENGTH_SHORT
                            ).show()
                        }

                        HardwareTestId.BLUETOOTH -> {
                            val btAdapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                            results[test] = when {
                                btAdapter == null -> TestResult.UNAVAILABLE
                                btAdapter.isEnabled -> TestResult.PASSED
                                else -> TestResult.UNTESTED
                            }
                            Toast.makeText(
                                context,
                                when {
                                    btAdapter == null -> "Bluetooth tidak tersedia"
                                    btAdapter.isEnabled -> "Bluetooth Aktif"
                                    else -> "Bluetooth Mati"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        }

                        else -> dialogTest = test
                    }
                },
                onLongClick = {
                    copyTestValue(context, test.title, "${currentStatus.label} • $supportingText")
                },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = totalCount),
                colors = itemColors,
                supportingContent = { Text(supportingText) },
                trailingContent = {
                    Text(
                        text = currentStatus.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = when (currentStatus) {
                            TestResult.PASSED -> MaterialTheme.colorScheme.primary
                            TestResult.FAILED -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                },
                content = { Text(test.title) }
            )
        }
    }

    dialogTest?.let { activeTest ->
        AlertDialog(
            onDismissRequest = { dialogTest = null },
            title = { Text(activeTest.title) },
            text = { Text("${activeTest.description}. Tandai hasil pengujian untuk komponen ini:") },
            confirmButton = {
                TextButton(
                    onClick = {
                        results[activeTest] = TestResult.PASSED
                        dialogTest = null
                    }
                ) {
                    Text("Lulus")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        results[activeTest] = TestResult.FAILED
                        dialogTest = null
                    }
                ) {
                    Text("Gagal")
                }
            }
        )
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

private fun isDeviceCharging(context: Context): Boolean {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return false
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
}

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
    HardwareTestId.VOLUME_UP,
    HardwareTestId.VOLUME_DOWN -> true
}