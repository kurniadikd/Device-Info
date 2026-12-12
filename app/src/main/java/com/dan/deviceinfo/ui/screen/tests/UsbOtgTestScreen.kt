
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol

@Composable
fun UsbOtgTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val usbManager = remember { context.getSystemService(UsbManager::class.java) }
    var devices by remember { mutableStateOf<List<UsbDevice>>(emptyList()) }

    fun refreshUsb() {
        devices = usbManager?.deviceList?.values?.toList().orEmpty()
    }

    DisposableEffect(context, usbManager) {
        refreshUsb()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) = refreshUsb()
        }
        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    TestDetailScaffold(
        title = stringResource(R.string.test_title_usb_otg),
        isPassEnabled = devices.isNotEmpty(),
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
            if (devices.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(112.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = "usb",
                            size = 48.dp,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else {
                ContainedLoadingIndicator(modifier = Modifier.size(88.dp))
            }

            Text(
                text = if (devices.isNotEmpty()) {
                    stringResource(R.string.usb_connected_count, devices.size)
                } else {
                    stringResource(R.string.usb_connect_prompt)
                },
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                if (devices.isEmpty()) {
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = ListItemDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                        supportingContent = { Text(stringResource(R.string.usb_wait_desc)) },
                        content = { Text(stringResource(R.string.usb_waiting)) }
                    )
                } else {
                    devices.forEachIndexed { index, dev ->
                        val title = dev.productName ?: dev.deviceName
                        val vid = "%04X".format(dev.vendorId)
                        val pid = "%04X".format(dev.productId)
                        SegmentedListItem(
                            shapes = ListItemDefaults.segmentedShapes(index = index, count = devices.size),
                            colors = ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            ),
                            trailingContent = {
                                Text(
                                    text = "✓",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            },
                            supportingContent = {
                                Text(context.getString(R.string.usb_device_ids, vid, pid, dev.manufacturerName ?: "USB Device"))
                            },
                            content = { Text(title) }
                        )
                    }
                }
            }
        }
    }
}