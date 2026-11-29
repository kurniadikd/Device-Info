
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.Manifest
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.telephony.TelephonyManager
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
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.vicart.compose.material.symbols.MaterialSymbol

@Composable
fun CellularTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val telephonyManager = remember { context.getSystemService(TelephonyManager::class.java) }
    val connectivityManager = remember { context.getSystemService(ConnectivityManager::class.java) }

    var hasPhonePermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPhonePermission = granted
    }

    var isCellularConnected by remember { mutableStateOf(false) }

    DisposableEffect(connectivityManager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isCellularConnected = true
            }

            override fun onLost(network: Network) {
                isCellularConnected = false
            }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .build()
        connectivityManager?.registerNetworkCallback(request, callback)
        onDispose {
            connectivityManager?.unregisterNetworkCallback(callback)
        }
    }

    val simState = telephonyManager?.simState ?: TelephonyManager.SIM_STATE_UNKNOWN
    val simReady = simState == TelephonyManager.SIM_STATE_READY
    val operatorName = telephonyManager?.networkOperatorName?.ifBlank { "-" } ?: "-"
    val networkTypeLabel = if (
        hasPhonePermission &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    ) {
        formatCellNetworkType(telephonyManager?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN)
    } else {
        "Butuh izin telepon"
    }

    val items = listOf(
        "Status SIM" to formatCellSimState(simState),
        "Operator Jaringan" to operatorName,
        "Data Seluler" to if (isCellularConnected) "Terhubung" else "Tidak aktif",
        "Tipe Jaringan" to networkTypeLabel
    )

    TestDetailScaffold(
        title = "SIM & Seluler",
        isPassEnabled = simReady,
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
                color = if (simReady) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier.size(112.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = "sim_card",
                        size = 48.dp,
                        tint = if (simReady) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Text(
                text = formatCellSimState(simState),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                items.forEachIndexed { index, (label, value) ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (simReady && index == 0) {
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

            if (!hasPhonePermission) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE) },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text("Tampilkan Tipe Jaringan (5G/4G)")
                }
            }
        }
    }
}

private fun formatCellSimState(state: Int): String = when (state) {
    TelephonyManager.SIM_STATE_READY -> "Kartu SIM Siap"
    TelephonyManager.SIM_STATE_ABSENT -> "SIM Tidak Terpasang"
    TelephonyManager.SIM_STATE_PIN_REQUIRED -> "SIM Terkunci PIN"
    TelephonyManager.SIM_STATE_PUK_REQUIRED -> "SIM Terkunci PUK"
    else -> "Status Tidak Diketahui"
}

private fun formatCellNetworkType(type: Int): String = when (type) {
    TelephonyManager.NETWORK_TYPE_NR -> "5G (NR)"
    TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
    TelephonyManager.NETWORK_TYPE_HSPAP,
    TelephonyManager.NETWORK_TYPE_HSPA,
    TelephonyManager.NETWORK_TYPE_HSDPA,
    TelephonyManager.NETWORK_TYPE_HSUPA,
    TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
    TelephonyManager.NETWORK_TYPE_EDGE,
    TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
    else -> "Tidak Diketahui"
}