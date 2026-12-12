
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private enum class AudioSide { LEFT, RIGHT }

@Composable
fun HeadsetTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    val scope = rememberCoroutineScope()

    var connectedOutputs by remember { mutableStateOf<List<String>>(emptyList()) }
    var leftTested by remember { mutableStateOf(false) }
    var rightTested by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }

    fun refreshDevices() {
        val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        connectedOutputs = devices.mapNotNull { device ->
            when {
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET -> context.getString(R.string.headset_device_wired)
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> context.getString(R.string.headset_device_wired_hp)
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET -> context.getString(R.string.headset_device_usb_c)
                device.type == AudioDeviceInfo.TYPE_USB_DEVICE -> context.getString(R.string.headset_device_usb)
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> context.getString(R.string.headset_device_bt, device.productName)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    device.type == AudioDeviceInfo.TYPE_BLE_HEADSET -> context.getString(R.string.headset_device_le, device.productName)
                else -> null
            }
        }.distinct()
    }

    DisposableEffect(audioManager) {
        refreshDevices()
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refreshDevices()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refreshDevices()
        }
        audioManager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        onDispose {
            audioManager?.unregisterAudioDeviceCallback(callback)
        }
    }

    val steps = listOf(
        Triple(
            stringResource(R.string.headset_step_device),
            connectedOutputs.firstOrNull() ?: stringResource(R.string.headset_connect_prompt),
            connectedOutputs.isNotEmpty()
        ),
        Triple(stringResource(R.string.headset_step_left), if (leftTested) stringResource(R.string.headset_left_played) else stringResource(R.string.headset_tap_left), leftTested),
        Triple(stringResource(R.string.headset_step_right), if (rightTested) stringResource(R.string.headset_right_played) else stringResource(R.string.headset_tap_right), rightTested)
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_headset),
        isPassEnabled = connectedOutputs.isNotEmpty() && leftTested && rightTested,
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = if (connectedOutputs.isNotEmpty()) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier.size(112.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = "headphones",
                        size = 48.dp,
                        tint = if (connectedOutputs.isNotEmpty()) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Text(
                text = if (connectedOutputs.isNotEmpty()) {
                    stringResource(R.string.headset_connected_count, connectedOutputs.size)
                } else {
                    stringResource(R.string.headset_none)
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                steps.forEachIndexed { index, (title, subtitle, done) ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = steps.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (done) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ),
                        trailingContent = {
                            Text(
                                text = if (done) "✓" else "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (done) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        supportingContent = { Text(subtitle) },
                        content = { Text(title) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    enabled = !isPlaying,
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        scope.launch(Dispatchers.Default) {
                            isPlaying = true
                            playChannelTone(AudioSide.LEFT)
                            leftTested = true
                            isPlaying = false
                        }
                    }
                ) {
                    Text(stringResource(R.string.headset_play_left))
                }

                Button(
                    enabled = !isPlaying,
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        scope.launch(Dispatchers.Default) {
                            isPlaying = true
                            playChannelTone(AudioSide.RIGHT)
                            rightTested = true
                            isPlaying = false
                        }
                    }
                ) {
                    Text(stringResource(R.string.headset_play_right))
                }
            }
        }
    }
}

private suspend fun playChannelTone(side: AudioSide) {
    val sampleRate = 44100
    val durationSec = 0.7
    val frames = (sampleRate * durationSec).toInt()
    val pcm = ShortArray(frames * 2)
    val freqHz = if (side == AudioSide.LEFT) 440.0 else 660.0

    for (i in 0 until frames) {
        val sample = (sin(2.0 * PI * freqHz * i / sampleRate) * Short.MAX_VALUE * 0.4).toInt().toShort()
        pcm[i * 2] = if (side == AudioSide.LEFT) sample else 0
        pcm[i * 2 + 1] = if (side == AudioSide.RIGHT) sample else 0
    }

    val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()
        )
        .setBufferSizeInBytes(pcm.size * 2)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

    try {
        track.write(pcm, 0, pcm.size)
        track.play()
        delay((durationSec * 1000).toLong() + 100L)
    } finally {
        runCatching {
            track.stop()
            track.release()
        }
    }
}