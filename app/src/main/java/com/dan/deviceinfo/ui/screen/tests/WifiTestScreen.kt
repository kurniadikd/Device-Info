@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.OutlinedButton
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

@Composable
fun WifiTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val wifiManager = remember { context.getSystemService(WifiManager::class.java) }
    val connectivityManager = remember { context.getSystemService(ConnectivityManager::class.java) }

    var isWifiEnabled by remember { mutableStateOf(wifiManager?.isWifiEnabled == true) }
    var isConnected by remember { mutableStateOf(false) }
    var ssid by remember { mutableStateOf<String?>(null) }
    var rssiDbm by remember { mutableStateOf<Int?>(null) }
    var frequencyMhz by remember { mutableStateOf<Int?>(null) }
    var linkSpeedMbps by remember { mutableStateOf<Int?>(null) }
    var ipAddress by remember { mutableStateOf<String?>(null) }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
    }

    DisposableEffect(context, connectivityManager, hasLocationPermission) {
        val stateReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == WifiManager.WIFI_STATE_CHANGED_ACTION) {
                    val state = intent.getIntExtra(
                        WifiManager.EXTRA_WIFI_STATE,
                        WifiManager.WIFI_STATE_UNKNOWN
                    )
                    isWifiEnabled = state == WifiManager.WIFI_STATE_ENABLED
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            stateReceiver,
            IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )

        fun applyCapabilities(capabilities: NetworkCapabilities) {
            isConnected = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val info = capabilities.transportInfo as? WifiInfo
                if (info != null) {
                    ssid = info.ssid?.removeSurrounding("\"")
                    rssiDbm = info.rssi
                    frequencyMhz = info.frequency
                    linkSpeedMbps = info.linkSpeed
                }
            }
        }

        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) {
                    isConnected = true
                }

                override fun onLost(network: Network) {
                    isConnected = false
                    ssid = null
                    rssiDbm = null
                    frequencyMhz = null
                    linkSpeedMbps = null
                    ipAddress = null
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) = applyCapabilities(networkCapabilities)

                override fun onLinkPropertiesChanged(
                    network: Network,
                    linkProperties: LinkProperties
                ) {
                    ipAddress = linkProperties.linkAddresses.firstOrNull()?.address?.hostAddress
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isConnected = true
                }

                override fun onLost(network: Network) {
                    isConnected = false
                    ssid = null
                    rssiDbm = null
                    frequencyMhz = null
                    linkSpeedMbps = null
                    ipAddress = null
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) = applyCapabilities(networkCapabilities)

                override fun onLinkPropertiesChanged(
                    network: Network,
                    linkProperties: LinkProperties
                ) {
                    ipAddress = linkProperties.linkAddresses.firstOrNull()?.address?.hostAddress
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        connectivityManager?.registerNetworkCallback(request, callback)

        onDispose {
            context.unregisterReceiver(stateReceiver)
            connectivityManager?.unregisterNetworkCallback(callback)
        }
    }

    val items = listOf(
        stringResource(R.string.wifi_adapter) to if (isWifiEnabled) stringResource(R.string.status_active) else stringResource(R.string.status_inactive),
        stringResource(R.string.wifi_ssid_label) to (ssid ?: if (isConnected) stringResource(R.string.wifi_connected) else stringResource(R.string.wifi_not_connected)),
        stringResource(R.string.wifi_signal_label) to listOfNotNull(
            rssiDbm?.let { "$it dBm" },
            linkSpeedMbps?.let { "$it Mbps" },
            frequencyMhz?.let { "$it MHz" }
        ).joinToString(" • ").ifEmpty { "-" },
        stringResource(R.string.wifi_ip_label) to (ipAddress ?: "-")
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_wifi),
        isPassEnabled = isWifiEnabled,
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
                color = if (isWifiEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier.size(112.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = if (isWifiEnabled) "wifi" else "wifi_off",
                        size = 48.dp,
                        tint = if (isWifiEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Text(
                text = when {
                    !isWifiEnabled -> stringResource(R.string.wifi_status_off)
                    isConnected -> stringResource(R.string.wifi_status_connected)
                    else -> stringResource(R.string.wifi_status_on)
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                items.forEachIndexed { index, (label, value) ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (isConnected && index <= 1) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ),
                        trailingContent = {
                            Text(
                                text = value,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        content = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            Intent(Settings.Panel.ACTION_WIFI)
                        } else {
                            Intent(Settings.ACTION_WIFI_SETTINGS)
                        }
                        context.startActivity(intent)
                    },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(R.string.wifi_settings_button))
                }

                if (!hasLocationPermission) {
                    OutlinedButton(
                        onClick = {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.wifi_ssid_permission))
                    }
                }
            }
        }
    }
}