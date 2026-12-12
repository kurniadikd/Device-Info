@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.nfc.NfcManager
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
private data class ConnectivitySpecItem(
    val label: String,
    val value: String,
    val onClick: (() -> Unit)? = null
)

private data class ConnectivityInfoState(
    val wifiItems: List<ConnectivitySpecItem>,
    val bluetoothItems: List<ConnectivitySpecItem>,
    val nfcItems: List<ConnectivitySpecItem>,
    val uwbItems: List<ConnectivitySpecItem>,
    val usbItems: List<ConnectivitySpecItem>
)

@Composable
fun ConnectivityScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state = remember { readConnectivityInfo(context) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        connectivitySpecSection(context = context, title = "Wi-Fi", items = state.wifiItems)
        connectivitySpecSection(context = context, title = "Bluetooth", items = state.bluetoothItems)
        connectivitySpecSection(context = context, title = "NFC", items = state.nfcItems)
        connectivitySpecSection(context = context, title = "Ultra Wide Band", items = state.uwbItems)
        connectivitySpecSection(context = context, title = "USB", items = state.usbItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.connectivitySpecSection(
    context: Context,
    title: String,
    items: List<ConnectivitySpecItem>,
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
            onClick = { item.onClick?.invoke() ?: copyConnectivityValue(context, item.label, item.value) },
            onLongClick = { copyConnectivityValue(context, item.label, item.value) },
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

private fun copyConnectivityValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readConnectivityInfo(context: Context): ConnectivityInfoState {
    val pm = context.packageManager
    val wifiManager = context.getSystemService(WifiManager::class.java)
    val bluetoothAdapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    val nfcAdapter = context.getSystemService(NfcManager::class.java)?.defaultAdapter

    val wifiStandard = resolveMaxSupportedWifiStandard(wifiManager)
    val wifiDirect = pm.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT).toSupportedLabel()
    val band5Ghz = (wifiManager?.is5GHzBandSupported == true).toSupportedLabel()
    val band6Ghz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        (wifiManager?.is6GHzBandSupported == true).toSupportedLabel()
    } else {
        "Tidak Didukung"
    }

    val wifiItems = listOf(
        ConnectivitySpecItem("Standar WiFi", wifiStandard),
        ConnectivitySpecItem("WiFi Langsung", wifiDirect),
        ConnectivitySpecItem("5GHz", band5Ghz),
        ConnectivitySpecItem("6GHz", band6Ghz)
    )

    val btSupported = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH) || bluetoothAdapter != null
    val btStatus = when {
        bluetoothAdapter == null -> "Tidak Didukung"
        bluetoothAdapter.isEnabled -> "Aktif"
        else -> "Mati"
    }
    val bleSupported = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE).toSupportedLabel()

    val bluetoothItems = listOf(
        ConnectivitySpecItem("Bluetooth", btSupported.toSupportedLabel()),
        ConnectivitySpecItem("Status", btStatus),
        ConnectivitySpecItem("Bluetooth Low Energy (BLE)", bleSupported),
        ConnectivitySpecItem(
            label = "Pengaturan Bluetooth",
            value = "Ketuk untuk membuka pengaturan Bluetooth",
            onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
            }
        )
    )

    val nfcSupported = pm.hasSystemFeature(PackageManager.FEATURE_NFC) || nfcAdapter != null
    val nfcStatus = when {
        nfcAdapter == null -> "Tidak Didukung"
        nfcAdapter.isEnabled -> "Aktif"
        else -> "Mati"
    }
    val secureNfc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && nfcAdapter != null) {
        nfcAdapter.isSecureNfcSupported.toSupportedLabel()
    } else {
        pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION).toSupportedLabel()
    }

    val nfcItems = listOf(
        ConnectivitySpecItem("NFC", nfcSupported.toSupportedLabel()),
        ConnectivitySpecItem("Status", nfcStatus),
        ConnectivitySpecItem("NFC Aman", secureNfc)
    )

    val uwbSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        pm.hasSystemFeature("android.hardware.uwb").toSupportedLabel()
    } else {
        "Tidak Didukung"
    }
    val uwbItems = listOf(
        ConnectivitySpecItem("Ultra Wide Band", uwbSupported)
    )

    val usbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST).toSupportedLabel()
    val usbAccessory = pm.hasSystemFeature(PackageManager.FEATURE_USB_ACCESSORY).toSupportedLabel()
    val usbDebugging = if (
        Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
    ) {
        "Hidup"
    } else {
        "Mati"
    }

    val usbItems = listOf(
        ConnectivitySpecItem("Host USB (OTG)", usbHost),
        ConnectivitySpecItem("Aksesori USB", usbAccessory),
        ConnectivitySpecItem("USB Debugging", usbDebugging)
    )

    return ConnectivityInfoState(
        wifiItems = wifiItems,
        bluetoothItems = bluetoothItems,
        nfcItems = nfcItems,
        uwbItems = uwbItems,
        usbItems = usbItems
    )
}

private fun resolveMaxSupportedWifiStandard(wifiManager: WifiManager?): String {
    if (wifiManager == null) return "Tidak Didukung"
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "Wi-Fi 4 / 5"

    return when {
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_11BE) -> "Wi-Fi 7"
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_11AX) -> "Wi-Fi 6"
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_11AC) -> "Wi-Fi 5"
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_11N) -> "Wi-Fi 4"
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_LEGACY) -> "Wi-Fi Legacy"
        else -> "Tidak Diketahui"
    }
}

private fun Boolean.toSupportedLabel(): String = if (this) "Didukung" else "Tidak Didukung"