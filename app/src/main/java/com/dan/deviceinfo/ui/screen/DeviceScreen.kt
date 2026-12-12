@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import android.telephony.euicc.EuiccManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection

private data class DeviceSpecItem(
    val label: String,
    val value: String,
    val actionLabel: String? = null,
    val onClick: (() -> Unit)? = null
)

private data class DeviceInfoState(
    val deviceName: String,
    val model: String,
    val manufacturer: String,
    val device: String,
    val board: String,
    val hardware: String,
    val brand: String,
    val androidId: String,
    val fingerprint: String,
    val deviceType: String,
    val esimStatus: String,
    val networkType: String,
    val hasPhonePermission: Boolean
)

@Composable
fun DeviceScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var permissionRefreshKey by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionRefreshKey++
    }

    val state = remember(permissionRefreshKey) {
        readDeviceInfo(context)
    }

    val identityItems = listOf(
        DeviceSpecItem(stringResource(R.string.device_item_device_name), state.deviceName),
        DeviceSpecItem(stringResource(R.string.device_item_model), state.model),
        DeviceSpecItem(stringResource(R.string.device_item_manufacturer), state.manufacturer),
        DeviceSpecItem(stringResource(R.string.device_item_brand), state.brand)
    )

    val hardwareItems = listOf(
        DeviceSpecItem(stringResource(R.string.device_item_device), state.device),
        DeviceSpecItem(stringResource(R.string.device_item_board), state.board),
        DeviceSpecItem(stringResource(R.string.device_item_hardware), state.hardware),
        DeviceSpecItem(stringResource(R.string.device_item_android_id), state.androidId),
        DeviceSpecItem(stringResource(R.string.device_item_fingerprint), state.fingerprint)
    )

    val telephonyItems = buildList {
        if (!state.hasPhonePermission) {
            add(
                DeviceSpecItem(
                    label = stringResource(R.string.device_item_permission_title),
                    value = stringResource(R.string.device_item_permission_value),
                    actionLabel = stringResource(R.string.btn_allow),
                    onClick = { permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE) }
                )
            )
        }
        add(DeviceSpecItem(stringResource(R.string.device_item_device_type), state.deviceType))
        add(DeviceSpecItem(stringResource(R.string.device_item_eSIM), state.esimStatus))
        add(DeviceSpecItem(stringResource(R.string.device_item_network_type), state.networkType))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        deviceSpecSection(context = context, title = context.getString(R.string.device_section_identity), items = identityItems)
        nativeAdSection(adUnitId = AdUnitIds.DEVICE)
        deviceSpecSection(context = context, title = context.getString(R.string.device_section_hardware), items = hardwareItems)
        deviceSpecSection(context = context, title = context.getString(R.string.device_section_telephony), items = telephonyItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.deviceSpecSection(
    context: Context,
    title: String,
    items: List<DeviceSpecItem>,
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
            onLongClick = { copyDeviceValue(context, item.label, item.value) },
            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            supportingContent = { Text(item.value) },
            trailingContent = item.actionLabel?.let { btnText ->
                {
                    FilledTonalButton(
                        onClick = { item.onClick?.invoke() },
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = ButtonDefaults.ExtraSmallContentPadding,
                        modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
                    ) {
                        Text(text = btnText, maxLines = 1)
                    }
                }
            },
            content = { Text(item.label) }
        )
    }

    if (addBottomSpacer) {
        item(key = "spacer_$title") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }
    }
}

private fun copyDeviceValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readDeviceInfo(context: Context): DeviceInfoState {
    val resolver = context.contentResolver

    val deviceName = Settings.Global.getString(resolver, Settings.Global.DEVICE_NAME)
        ?.takeIf { it.isNotBlank() }
        ?: Build.MODEL

    val androidId = Settings.Secure.getString(resolver, Settings.Secure.ANDROID_ID)
        ?.takeIf { it.isNotBlank() }
        ?: "-"

    val esimStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val euiccManager = context.getSystemService(EuiccManager::class.java)
        if (euiccManager?.isEnabled == true) context.getString(R.string.device_esim_supported) else context.getString(R.string.device_esim_not_supported)
    } else {
        context.getString(R.string.device_esim_not_supported)
    }

    val telephonyManager = context.getSystemService(TelephonyManager::class.java)
    val hasPhonePermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_PHONE_STATE
    ) == PackageManager.PERMISSION_GRANTED

    val deviceType = if (hasPhonePermission && telephonyManager != null) {
        when (telephonyManager.phoneType) {
            TelephonyManager.PHONE_TYPE_GSM -> context.getString(R.string.device_network_gsm)
            TelephonyManager.PHONE_TYPE_SIP -> context.getString(R.string.device_network_sip)
            TelephonyManager.PHONE_TYPE_NONE -> context.getString(R.string.device_network_none)
            else -> context.getString(R.string.device_network_other)
        }
    } else {
        context.getString(R.string.device_permission_required)
    }

    val networkType = if (
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED && telephonyManager != null
    ) {
        mapDataNetworkType(context, telephonyManager.dataNetworkType)
    } else {
        context.getString(R.string.device_permission_required)
    }

    return DeviceInfoState(
        deviceName = deviceName,
        model = Build.MODEL,
        manufacturer = Build.MANUFACTURER,
        device = Build.DEVICE,
        board = Build.BOARD,
        hardware = Build.HARDWARE,
        brand = Build.BRAND,
        androidId = androidId,
        fingerprint = Build.FINGERPRINT,
        deviceType = deviceType,
        esimStatus = esimStatus,
        networkType = networkType,
        hasPhonePermission = hasPhonePermission
    )
}

private fun mapDataNetworkType(context: Context, type: Int): String = when (type) {
    TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
    TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
    TelephonyManager.NETWORK_TYPE_IWLAN -> context.getString(R.string.device_network_iwlan)
    TelephonyManager.NETWORK_TYPE_HSPAP,
    TelephonyManager.NETWORK_TYPE_HSPA,
    TelephonyManager.NETWORK_TYPE_HSDPA,
    TelephonyManager.NETWORK_TYPE_HSUPA,
    TelephonyManager.NETWORK_TYPE_UMTS,
    TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "3G"
    TelephonyManager.NETWORK_TYPE_GPRS,
    TelephonyManager.NETWORK_TYPE_EDGE,
    TelephonyManager.NETWORK_TYPE_GSM -> "2G"
    TelephonyManager.NETWORK_TYPE_UNKNOWN -> context.getString(R.string.device_network_unknown)
    else -> context.getString(R.string.device_network_mobile)
}