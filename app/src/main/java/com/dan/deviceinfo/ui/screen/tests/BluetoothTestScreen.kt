@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.deviceinfo.ui.screen.tests

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol

private data class BluetoothTestStep(
    val title: String,
    val subtitle: String,
    val isDone: Boolean
)

@Composable
fun BluetoothTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val adapter = remember {
        context.getSystemService(BluetoothManager::class.java)?.adapter
    }
    val hasHardware = adapter != null
    var isBluetoothOn by remember(adapter) { mutableStateOf(adapter?.isEnabled == true) }

    val enableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isBluetoothOn = adapter?.isEnabled == true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching {
                enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }
        }
    }

    DisposableEffect(context, adapter) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == BluetoothAdapter.ACTION_STATE_CHANGED) {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    isBluetoothOn = state == BluetoothAdapter.STATE_ON
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun requestEnableBluetooth() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                return
            }
        }
        runCatching {
            enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }
    }

    val step1Found = hasHardware
    val step2Enabled = isBluetoothOn
    val step3Active = isBluetoothOn

    val steps = listOf(
        BluetoothTestStep(
            title = stringResource(R.string.bt_step_found),
            subtitle = if (step1Found) stringResource(R.string.bt_hw_found) else stringResource(R.string.bt_hw_missing),
            isDone = step1Found
        ),
        BluetoothTestStep(
            title = stringResource(R.string.bt_step_enable),
            subtitle = if (step2Enabled) stringResource(R.string.bt_done) else stringResource(R.string.bt_enable_hint),
            isDone = step2Enabled
        ),
        BluetoothTestStep(
            title = stringResource(R.string.bt_step_active),
            subtitle = if (step3Active) stringResource(R.string.bt_working) else stringResource(R.string.bt_waiting),
            isDone = step3Active
        )
    )

    val completedCount = steps.count { it.isDone }

    TestDetailScaffold(
        title = stringResource(R.string.test_title_bluetooth),
        promptText = if (isBluetoothOn) {
            stringResource(R.string.bt_prompt_on)
        } else {
            stringResource(R.string.bt_prompt_off)
        },
        isPassEnabled = isBluetoothOn,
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
            Box(contentAlignment = Alignment.Center) {
                CircularWavyProgressIndicator(
                    progress = { completedCount.toFloat() / steps.size.toFloat() },
                    modifier = Modifier.size(120.dp)
                )
                Surface(
                    color = if (isBluetoothOn) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = if (isBluetoothOn) "check" else "bluetooth",
                            size = 34.dp,
                            tint = if (isBluetoothOn) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Text(
                text = when {
                    !hasHardware -> stringResource(R.string.bt_unavailable)
                    isBluetoothOn -> stringResource(R.string.bt_step_active)
                    else -> stringResource(R.string.bt_checking)
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                steps.forEachIndexed { index, step ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = steps.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (step.isDone) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ),
                        trailingContent = {
                            Text(
                                text = if (step.isDone) "✓" else "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (step.isDone) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        supportingContent = { Text(step.subtitle) },
                        content = { Text(step.title) }
                    )
                }
            }

            if (hasHardware && !isBluetoothOn) {
                FilledTonalButton(
                    onClick = { requestEnableBluetooth() },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Text(stringResource(R.string.bt_enable_button))
                }
            }
        }
    }
}