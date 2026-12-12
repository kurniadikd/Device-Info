@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaDrm
import android.os.Build
import android.os.SystemClock
import android.os.ext.SdkExtensions
import android.system.Os
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private data class SystemSpecItem(
    val label: String,
    val value: String
)

private data class SystemInfoState(
    val osItems: List<SystemSpecItem>,
    val runtimeItems: List<SystemSpecItem>,
    val featureItems: List<SystemSpecItem>,
    val drmItems: List<SystemSpecItem>
)

@Composable
fun SystemScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var staticState by remember { mutableStateOf<SystemInfoState?>(null) }

    var uptimeMillis by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            uptimeMillis = SystemClock.elapsedRealtime()
        }
    }

    LaunchedEffect(context) {
        staticState = withContext(Dispatchers.IO) { readSystemInfo(context) }
    }

    val loadedState = staticState
    if (loadedState == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator()
        }
        return
    }

    val runtimeWithUptime = remember(loadedState, uptimeMillis) {
        loadedState.runtimeItems + SystemSpecItem(
            label = context.getString(R.string.system_uptime),
            value = formatUptime(context, uptimeMillis)
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        systemSpecSection(context = context, title = context.getString(R.string.system_section_os), items = loadedState.osItems)
        nativeAdSection(adUnitId = AdUnitIds.SYSTEM)
        systemSpecSection(context = context, title = context.getString(R.string.system_section_runtime), items = runtimeWithUptime)
        systemSpecSection(context = context, title = context.getString(R.string.system_section_features), items = loadedState.featureItems)
        systemSpecSection(context = context, title = context.getString(R.string.system_section_drm), items = loadedState.drmItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.systemSpecSection(
    context: Context,
    title: String,
    items: List<SystemSpecItem>,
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
            onClick = {},
            onLongClick = { copySystemValue(context, item.label, item.value) },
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

private fun copySystemValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readSystemInfo(context: Context): SystemInfoState {
    val pm = context.packageManager

    val sdkExtensions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        SdkExtensions.getAllExtensionVersions()
            .entries
            .joinToString(", ") { "API ${it.key}: v${it.value}" }
            .ifEmpty { "-" }
    } else {
        context.getString(R.string.common_not_supported)
    }

    val playSystemUpdate = getPackageVersion(pm, "com.google.android.modulemetadata") ?: "-"
    val playServices = getPackageVersion(pm, "com.google.android.gms", includeCode = true) ?: "-"

    val osItems = listOf(
        SystemSpecItem(context.getString(R.string.system_item_android_version), "Android ${Build.VERSION.RELEASE}"),
        SystemSpecItem(context.getString(R.string.system_item_codename), resolveAndroidCodename(Build.VERSION.SDK_INT)),
        SystemSpecItem(context.getString(R.string.system_item_api_level), Build.VERSION.SDK_INT.toString()),
        SystemSpecItem(context.getString(R.string.system_item_sdk_ext), sdkExtensions),
        SystemSpecItem(context.getString(R.string.system_item_security_patch), Build.VERSION.SECURITY_PATCH),
        SystemSpecItem(context.getString(R.string.system_item_play_update), playSystemUpdate),
        SystemSpecItem("Bootloader", Build.BOOTLOADER.ifBlank { "-" }),
        SystemSpecItem(context.getString(R.string.system_item_build_number), Build.DISPLAY),
        SystemSpecItem("Baseband", Build.getRadioVersion()?.ifBlank { "-" } ?: "-")
    )

    val vmName = System.getProperty("java.vm.name") ?: "ART"
    val vmVersion = System.getProperty("java.vm.version") ?: ""
    val kernelVersion = runCatching { Os.uname().release }.getOrNull()
        ?: System.getProperty("os.version")
        ?: "-"

    val kernelArch = runCatching { Os.uname().machine }.getOrNull() ?: "-"

    val locale = Locale.getDefault()
    val timeZone = TimeZone.getDefault()
    val glEsVersion = context.getSystemService(ActivityManager::class.java)
        ?.deviceConfigurationInfo
        ?.glEsVersion
        ?: "-"

    val rootApp = detectRootManager(context, pm)

    val runtimeItems = listOf(
        SystemSpecItem("Java VM", "$vmName $vmVersion".trim()),
        SystemSpecItem("Kernel", kernelVersion),
        SystemSpecItem(context.getString(R.string.system_item_kernel_arch), kernelArch),
        SystemSpecItem(context.getString(R.string.system_item_language), "${locale.displayLanguage} (${locale.toLanguageTag()})"),
        SystemSpecItem(context.getString(R.string.system_item_timezone), "${timeZone.id} (${timeZone.displayName})"),
        SystemSpecItem("OpenGL ES", glEsVersion),
        SystemSpecItem(context.getString(R.string.system_item_root_app), rootApp),
        SystemSpecItem("Google Play Services", playServices)
    )

    val vulkanStatus = resolveVulkanStatus(context, pm)
    val trebleStatus = readSystemProperty("ro.treble.enabled").toSupportLabel(context)
    val seamlessStatus = readSystemProperty("ro.build.ab_update").toSupportLabel(context)
    val dynamicPartitions = readSystemProperty("ro.boot.dynamic_partitions").toSupportLabel(context)

    val featureItems = listOf(
        SystemSpecItem("Vulkan", vulkanStatus),
        SystemSpecItem("Treble", trebleStatus),
        SystemSpecItem(context.getString(R.string.system_item_seamless_update), seamlessStatus),
        SystemSpecItem(context.getString(R.string.system_item_dynamic_partitions), dynamicPartitions)
    )

    val drmItems = readWidevineDrmInfo(context)

    return SystemInfoState(
        osItems = osItems,
        runtimeItems = runtimeItems,
        featureItems = featureItems,
        drmItems = drmItems
    )
}

private fun resolveAndroidCodename(sdkInt: Int): String = when (sdkInt) {
    26, 27 -> "Oreo"
    28 -> "Pie"
    29 -> "Android 10"
    30 -> "Red Velvet Cake"
    31, 32 -> "Snow Cone"
    33 -> "Tiramisu"
    34 -> "Upside Down Cake"
    35 -> "Vanilla Ice Cream"
    36 -> "Baklava"
    else -> Build.VERSION.CODENAME
}

private fun getPackageVersion(
    pm: PackageManager,
    packageName: String,
    includeCode: Boolean = false
): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    return runCatching {
        val info = pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        val name = info.versionName ?: return@runCatching null
        if (includeCode) "$name (${info.longVersionCode})" else name
    }.getOrNull()
}

private fun detectRootManager(context: Context, pm: PackageManager): String {
    val rootPackages = listOf(
        "com.topjohnwu.magisk" to "Magisk",
        "me.weishu.kernelsu" to "KernelSU",
        "me.bmax.apatch" to "APatch"
    )
    val detected = rootPackages.firstOrNull { (pkg, _) ->
        getPackageVersion(pm, pkg) != null
    }
    return detected?.second ?: context.getString(R.string.common_not_detected)
}

private fun resolveVulkanStatus(context: Context, pm: PackageManager): String {
    val vulkanFeature = pm.systemAvailableFeatures.firstOrNull {
        it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION
    } ?: return context.getString(R.string.common_not_supported)

    val version = vulkanFeature.version
    val major = version ushr 22
    val minor = (version ushr 12) and 0x3FF
    return context.getString(R.string.common_supported_version, "$major.$minor")
}

private fun readSystemProperty(key: String): String = runCatching {
    val process = ProcessBuilder("getprop", key).start()
    process.inputStream.bufferedReader().use { it.readText().trim() }
}.getOrDefault("")

private fun String.toSupportLabel(context: Context): String = when (lowercase()) {
    "true", "1" -> context.getString(R.string.common_supported)
    "false", "0" -> context.getString(R.string.common_not_supported)
    else -> context.getString(R.string.common_unknown)
}

private fun readWidevineDrmInfo(context: Context): List<SystemSpecItem> {
    val widevineUuid = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)
    if (!MediaDrm.isCryptoSchemeSupported(widevineUuid)) {
        return listOf(SystemSpecItem(context.getString(R.string.system_drm_status), context.getString(R.string.system_drm_unsupported)))
    }

    return runCatching {
        val mediaDrm = MediaDrm(widevineUuid)
        try {
            listOf(
                SystemSpecItem(context.getString(R.string.system_drm_vendor), mediaDrm.getPropertyString(MediaDrm.PROPERTY_VENDOR)),
                SystemSpecItem(context.getString(R.string.system_drm_description), mediaDrm.getPropertyString(MediaDrm.PROPERTY_DESCRIPTION)),
                SystemSpecItem(context.getString(R.string.system_drm_version), mediaDrm.getPropertyString(MediaDrm.PROPERTY_VERSION)),
                SystemSpecItem(context.getString(R.string.system_drm_algorithm), mediaDrm.getPropertyString(MediaDrm.PROPERTY_ALGORITHMS)),
                SystemSpecItem(context.getString(R.string.system_drm_security_level), mediaDrm.getPropertyString("securityLevel")),
                SystemSpecItem(context.getString(R.string.system_drm_hdcp_max), mediaDrm.getPropertyString("maxHdcpLevel"))
            )
        } finally {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                mediaDrm.close()
            } else {
                @Suppress("DEPRECATION")
                mediaDrm.release()
            }
        }
    }.getOrElse {
        listOf(SystemSpecItem(context.getString(R.string.system_drm_status), context.getString(R.string.system_drm_read_error)))
    }
}

private fun formatUptime(context: Context, millis: Long): String {
    val totalSeconds = millis / 1000L
    val days = totalSeconds / 86400L
    val hours = (totalSeconds % 86400L) / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (days > 0L) {
        context.getString(R.string.system_uptime_format, days, hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}