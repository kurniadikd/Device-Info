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
import androidx.compose.ui.res.stringResource
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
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
        nativeAdSection(adUnitId = AdUnitIds.CONNECTIVITY)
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
            onClick = item.onClick ?: {},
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
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readConnectivityInfo(context: Context): ConnectivityInfoState {
    val pm = context.packageManager
    val wifiManager = context.getSystemService(WifiManager::class.java)
    val bluetoothAdapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    val nfcAdapter = context.getSystemService(NfcManager::class.java)?.defaultAdapter

    fun Boolean.supported() = if (this) context.getString(R.string.common_supported) else context.getString(R.string.common_not_supported)

    val wifiStandard = resolveMaxSupportedWifiStandard(context, wifiManager)
    val wifiDirect = pm.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT).supported()
    val band5Ghz = (wifiManager?.is5GHzBandSupported == true).supported()
    val band6Ghz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        (wifiManager?.is6GHzBandSupported == true).supported()
    } else {
        context.getString(R.string.common_not_supported)
    }

    val wifiItems = listOf(
        ConnectivitySpecItem(context.getString(R.string.connectivity_item_wifi_standard), wifiStandard),
        ConnectivitySpecItem(context.getString(R.string.connectivity_item_wifi_direct), wifiDirect),
        ConnectivitySpecItem("5GHz", band5Ghz),
        ConnectivitySpecItem("6GHz", band6Ghz)
    )

    val btSupported = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH) || bluetoothAdapter != null
    val btStatus = when {
        bluetoothAdapter == null -> context.getString(R.string.common_not_supported)
        bluetoothAdapter.isEnabled -> context.getString(R.string.status_active)
        else -> context.getString(R.string.status_off)
    }
    val bleSupported = pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE).supported()

    val bluetoothItems = listOf(
        ConnectivitySpecItem("Bluetooth", if (btSupported) context.getString(R.string.common_supported) else context.getString(R.string.common_not_supported)),
        ConnectivitySpecItem(context.getString(R.string.connectivity_item_status), btStatus),
        ConnectivitySpecItem("Bluetooth Low Energy (BLE)", bleSupported),
        ConnectivitySpecItem(
            label = context.getString(R.string.connectivity_item_bt_settings),
            value = context.getString(R.string.connectivity_item_bt_settings_desc),
            onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
            }
        )
    )

    val nfcSupported = pm.hasSystemFeature(PackageManager.FEATURE_NFC) || nfcAdapter != null
    val nfcStatus = when {
        nfcAdapter == null -> context.getString(R.string.common_not_supported)
        nfcAdapter.isEnabled -> context.getString(R.string.status_active)
        else -> context.getString(R.string.status_off)
    }
    val secureNfc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && nfcAdapter != null) {
        nfcAdapter.isSecureNfcSupported.supported()
    } else {
        pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION).supported()
    }

    val nfcItems = listOf(
        ConnectivitySpecItem("NFC", if (nfcSupported) context.getString(R.string.common_supported) else context.getString(R.string.common_not_supported)),
        ConnectivitySpecItem(context.getString(R.string.connectivity_item_status), nfcStatus),
        ConnectivitySpecItem(context.getString(R.string.connectivity_item_nfc_secure), secureNfc)
    )

    val uwbSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        pm.hasSystemFeature("android.hardware.uwb").supported()
    } else {
        context.getString(R.string.common_not_supported)
    }
    val uwbItems = listOf(
        ConnectivitySpecItem("Ultra Wide Band", uwbSupported)
    )

    val usbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST).supported()
    val usbAccessory = pm.hasSystemFeature(PackageManager.FEATURE_USB_ACCESSORY).supported()
    val usbDebugging = if (
        Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
    ) {
        context.getString(R.string.status_on)
    } else {
        context.getString(R.string.status_off)
    }

    val usbItems = listOf(
        ConnectivitySpecItem("Host USB (OTG)", usbHost),
        ConnectivitySpecItem(context.getString(R.string.connectivity_item_usb_accessory), usbAccessory),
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

private fun resolveMaxSupportedWifiStandard(context: Context, wifiManager: WifiManager?): String {
    if (wifiManager == null) return context.getString(R.string.common_not_supported)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "Wi-Fi 4 / 5"

    return when {
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_11BE) -> "Wi-Fi 7"
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_11AX) -> "Wi-Fi 6"
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_11AC) -> "Wi-Fi 5"
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_11N) -> "Wi-Fi 4"
        wifiManager.isWifiStandardSupported(ScanResult.WIFI_STANDARD_LEGACY) -> "Wi-Fi Legacy"
        else -> context.getString(R.string.common_unknown)
    }
}

private fun Boolean.toSupportedLabel(context: Context): String =
    if (this) context.getString(R.string.common_supported) else context.getString(R.string.common_not_supported)