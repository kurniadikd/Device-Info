@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
import java.net.Inet4Address
import java.net.Inet6Address
private data class NetworkSpecItem(
    val label: String,
    val value: String,
    val onClick: (() -> Unit)? = null
)

private data class NetworkInfoState(
    val addressItems: List<NetworkSpecItem>,
    val wifiItems: List<NetworkSpecItem>
)

@Composable
fun NetworkScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val connectivityManager = remember {
        context.getSystemService(ConnectivityManager::class.java)
    }

    var networkChangeTick by remember { mutableIntStateOf(0) }

    DisposableEffect(connectivityManager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                networkChangeTick++
            }

            override fun onLost(network: Network) {
                networkChangeTick++
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                networkChangeTick++
            }

            override fun onLinkPropertiesChanged(
                network: Network,
                linkProperties: LinkProperties
            ) {
                networkChangeTick++
            }
        }
        connectivityManager?.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper()))
        onDispose {
            connectivityManager?.unregisterNetworkCallback(callback)
        }
    }

    val state = remember(networkChangeTick) {
        readNetworkInfo(context, connectivityManager)
    }

    val actionItems = listOf(
        NetworkSpecItem(
            label = stringResource(R.string.network_item_data_usage),
            value = stringResource(R.string.network_item_data_usage_desc),
            onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_DATA_USAGE_SETTINGS))
                }
            }
        )
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        networkSpecSection(context = context, title = context.getString(R.string.network_section_address), items = state.addressItems)
        nativeAdSection(adUnitId = AdUnitIds.NETWORK)
        networkSpecSection(context = context, title = context.getString(R.string.network_section_wifi), items = state.wifiItems)
        networkSpecSection(context = context, title = context.getString(R.string.network_section_actions), items = actionItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.networkSpecSection(
    context: Context,
    title: String,
    items: List<NetworkSpecItem>,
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
            onLongClick = { copyNetworkValue(context, item.label, item.value) },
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

private fun copyNetworkValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readNetworkInfo(context: Context, connectivityManager: ConnectivityManager?): NetworkInfoState {
    val activeNetwork = connectivityManager?.activeNetwork
    val capabilities = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
    val linkProps = activeNetwork?.let { connectivityManager.getLinkProperties(it) }

    if (activeNetwork == null || capabilities == null || linkProps == null) {
        val offline = listOf(NetworkSpecItem(context.getString(R.string.network_item_connection_status), context.getString(R.string.network_value_not_connected)))
        return NetworkInfoState(addressItems = offline, wifiItems = emptyList())
    }

    val transportLabel = when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> context.getString(R.string.network_transport_cellular)
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
        else -> context.getString(R.string.network_transport_other)
    }

    val ipv4Link = linkProps.linkAddresses.firstOrNull { it.address is Inet4Address }
    val ipv4 = ipv4Link?.address?.hostAddress ?: "-"
    val subnetMask = ipv4Link?.prefixLength?.let(::prefixToSubnetMask) ?: "-"
    val ipv6 = linkProps.linkAddresses.firstOrNull { it.address is Inet6Address }?.address?.hostAddress ?: "-"

    val gateway = linkProps.routes
        .firstOrNull { it.isDefaultRoute && it.gateway != null }
        ?.gateway
        ?.hostAddress
        ?: "-"

    val dnsList = linkProps.dnsServers.mapNotNull { it.hostAddress }
    val dns1 = dnsList.getOrNull(0) ?: "-"
    val dns2 = dnsList.getOrNull(1) ?: "-"

    val dhcpServer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        linkProps.dhcpServerAddress?.hostAddress ?: "-"
    } else {
        "-"
    }

    val addressItems = listOf(
        NetworkSpecItem(context.getString(R.string.network_item_connection_type), transportLabel),
        NetworkSpecItem(context.getString(R.string.network_item_ip), ipv4),
        NetworkSpecItem(context.getString(R.string.network_item_ipv6), ipv6),
        NetworkSpecItem(context.getString(R.string.network_item_gateway), gateway),
        NetworkSpecItem(context.getString(R.string.network_item_subnetmask), subnetMask),
        NetworkSpecItem("DNS 1", dns1),
        NetworkSpecItem("DNS 2", dns2),
        NetworkSpecItem(context.getString(R.string.network_item_dhcp_server), dhcpServer)
    )

    val wifiInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        capabilities.transportInfo as? WifiInfo
    } else {
        null
    }

    val interfaceName = linkProps.interfaceName ?: "-"
    val linkSpeed = if (wifiInfo != null && wifiInfo.linkSpeed > 0) {
        "${wifiInfo.linkSpeed} Mbps"
    } else {
        "${capabilities.linkDownstreamBandwidthKbps / 1000} Mbps (Down)"
    }

    val frequency = if (wifiInfo != null && wifiInfo.frequency > 0) {
        "${wifiInfo.frequency} MHz"
    } else {
        "-"
    }

    val channel = if (wifiInfo != null && wifiInfo.frequency > 0) {
        "CH ${frequencyToWifiChannel(wifiInfo.frequency)}"
    } else {
        "-"
    }

    val wifiStandard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifiInfo != null) {
        mapWifiStandard(context, wifiInfo.wifiStandard)
    } else {
        "-"
    }

    val securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wifiInfo != null) {
        mapWifiSecurityType(context, wifiInfo.currentSecurityType)
    } else {
        "-"
    }

    val wifiItems = listOf(
        NetworkSpecItem(context.getString(R.string.network_item_interface), interfaceName),
        NetworkSpecItem(context.getString(R.string.network_item_link_speed), linkSpeed),
        NetworkSpecItem(context.getString(R.string.network_item_channel), channel),
        NetworkSpecItem(context.getString(R.string.network_item_frequency), frequency),
        NetworkSpecItem(context.getString(R.string.network_item_wifi_standard), wifiStandard),
        NetworkSpecItem(context.getString(R.string.network_item_security_type), securityType)
    )

    return NetworkInfoState(
        addressItems = addressItems,
        wifiItems = wifiItems
    )
}

private fun prefixToSubnetMask(prefixLength: Int): String {
    if (prefixLength !in 0..32) return "-"
    val mask = if (prefixLength == 0) 0 else (-1 shl (32 - prefixLength))
    return "${(mask ushr 24) and 0xFF}.${(mask ushr 16) and 0xFF}.${(mask ushr 8) and 0xFF}.${mask and 0xFF}"
}

private fun frequencyToWifiChannel(freqMhz: Int): Int = when {
    freqMhz == 2484 -> 14
    freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
    freqMhz in 5170..5825 -> (freqMhz - 5000) / 5
    freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
    else -> 0
}

private fun mapWifiStandard(context: Context, standard: Int): String = when (standard) {
    ScanResult.WIFI_STANDARD_LEGACY -> "Wi-Fi 802.11a/b/g"
    ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 802.11n (Wi-Fi 4)"
    ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 802.11ac (Wi-Fi 5)"
    ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 802.11ax (Wi-Fi 6)"
    ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 802.11be (Wi-Fi 7)"
    else -> context.getString(R.string.common_unknown)
}

private fun mapWifiSecurityType(context: Context, securityType: Int): String = when (securityType) {
    WifiInfo.SECURITY_TYPE_OPEN -> "Terbuka (Open)"
    WifiInfo.SECURITY_TYPE_WEP -> "WEP"
    WifiInfo.SECURITY_TYPE_PSK -> "WPA/WPA2"
    WifiInfo.SECURITY_TYPE_EAP -> "WPA/WPA2 Enterprise (EAP)"
    WifiInfo.SECURITY_TYPE_SAE -> "WPA3 (SAE)"
    WifiInfo.SECURITY_TYPE_OWE -> "Enhanced Open (OWE)"
    WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE,
    WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT -> "WPA3 Enterprise"
    else -> context.getString(R.string.common_unknown)
}