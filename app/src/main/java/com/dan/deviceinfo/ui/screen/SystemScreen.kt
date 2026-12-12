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
            label = "Uptime Sistem",
            value = formatUptime(uptimeMillis)
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        systemSpecSection(context = context, title = "Sistem Operasi", items = loadedState.osItems)
        systemSpecSection(context = context, title = "Runtime & Lingkungan", items = runtimeWithUptime)
        systemSpecSection(context = context, title = "Fitur Sistem", items = loadedState.featureItems)
        systemSpecSection(context = context, title = "DRM (Widevine CDM)", items = loadedState.drmItems, addBottomSpacer = false)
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
            onClick = { copySystemValue(context, item.label, item.value) },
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
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readSystemInfo(context: Context): SystemInfoState {
    val pm = context.packageManager

    val sdkExtensions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        SdkExtensions.getAllExtensionVersions()
            .entries
            .joinToString(", ") { "API ${it.key}: v${it.value}" }
            .ifEmpty { "-" }
    } else {
        "Tidak Didukung"
    }

    val playSystemUpdate = getPackageVersion(pm, "com.google.android.modulemetadata") ?: "-"
    val playServices = getPackageVersion(pm, "com.google.android.gms", includeCode = true) ?: "-"

    val osItems = listOf(
        SystemSpecItem("Versi Android", "Android ${Build.VERSION.RELEASE}"),
        SystemSpecItem("Nama Kode", resolveAndroidCodename(Build.VERSION.SDK_INT)),
        SystemSpecItem("Level API", Build.VERSION.SDK_INT.toString()),
        SystemSpecItem("Ekstensi SDK", sdkExtensions),
        SystemSpecItem("Level Patch Keamanan", Build.VERSION.SECURITY_PATCH),
        SystemSpecItem("Pembaruan Sistem Google Play", playSystemUpdate),
        SystemSpecItem("Bootloader", Build.BOOTLOADER.ifBlank { "-" }),
        SystemSpecItem("Nomor Build", Build.DISPLAY),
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

    val rootApp = detectRootManager(pm)

    val runtimeItems = listOf(
        SystemSpecItem("Java VM", "$vmName $vmVersion".trim()),
        SystemSpecItem("Kernel", kernelVersion),
        SystemSpecItem("Arsitektur Kernel", kernelArch),
        SystemSpecItem("Bahasa", "${locale.displayLanguage} (${locale.toLanguageTag()})"),
        SystemSpecItem("Zona Waktu", "${timeZone.id} (${timeZone.displayName})"),
        SystemSpecItem("OpenGL ES", glEsVersion),
        SystemSpecItem("Aplikasi Manajemen Root", rootApp),
        SystemSpecItem("Google Play Services", playServices)
    )

    val vulkanStatus = resolveVulkanStatus(pm)
    val trebleStatus = readSystemProperty("ro.treble.enabled").toSupportLabel()
    val seamlessStatus = readSystemProperty("ro.build.ab_update").toSupportLabel()
    val dynamicPartitions = readSystemProperty("ro.boot.dynamic_partitions").toSupportLabel()

    val featureItems = listOf(
        SystemSpecItem("Vulkan", vulkanStatus),
        SystemSpecItem("Treble", trebleStatus),
        SystemSpecItem("Pembaruan yang Lancar (A/B)", seamlessStatus),
        SystemSpecItem("Partisi Dinamis", dynamicPartitions)
    )

    val drmItems = readWidevineDrmInfo()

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

private fun detectRootManager(pm: PackageManager): String {
    val rootPackages = listOf(
        "com.topjohnwu.magisk" to "Magisk",
        "me.weishu.kernelsu" to "KernelSU",
        "me.bmax.apatch" to "APatch"
    )
    val detected = rootPackages.firstOrNull { (pkg, _) ->
        getPackageVersion(pm, pkg) != null
    }
    return detected?.second ?: "Tidak Terdeteksi"
}

private fun resolveVulkanStatus(pm: PackageManager): String {
    val vulkanFeature = pm.systemAvailableFeatures.firstOrNull {
        it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION
    } ?: return "Tidak Didukung"

    val version = vulkanFeature.version
    val major = version ushr 22
    val minor = (version ushr 12) and 0x3FF
    return "Didukung ($major.$minor)"
}

private fun readSystemProperty(key: String): String = runCatching {
    val process = ProcessBuilder("getprop", key).start()
    process.inputStream.bufferedReader().use { it.readText().trim() }
}.getOrDefault("")

private fun String.toSupportLabel(): String = when (lowercase()) {
    "true", "1" -> "Didukung"
    "false", "0" -> "Tidak Didukung"
    else -> "Tidak Diketahui"
}

private fun readWidevineDrmInfo(): List<SystemSpecItem> {
    val widevineUuid = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)
    if (!MediaDrm.isCryptoSchemeSupported(widevineUuid)) {
        return listOf(SystemSpecItem("Status DRM", "Widevine Tidak Didukung"))
    }

    return runCatching {
        val mediaDrm = MediaDrm(widevineUuid)
        try {
            listOf(
                SystemSpecItem("Vendor", mediaDrm.getPropertyString(MediaDrm.PROPERTY_VENDOR)),
                SystemSpecItem("Keterangan", mediaDrm.getPropertyString(MediaDrm.PROPERTY_DESCRIPTION)),
                SystemSpecItem("Versi", mediaDrm.getPropertyString(MediaDrm.PROPERTY_VERSION)),
                SystemSpecItem("Algoritma", mediaDrm.getPropertyString(MediaDrm.PROPERTY_ALGORITHMS)),
                SystemSpecItem("Tingkat Keamanan", mediaDrm.getPropertyString("securityLevel")),
                SystemSpecItem("Tingkat HDCP Maks", mediaDrm.getPropertyString("maxHdcpLevel"))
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
        listOf(SystemSpecItem("Status DRM", "Gagal membaca info DRM"))
    }
}

private fun formatUptime(millis: Long): String {
    val totalSeconds = millis / 1000L
    val days = totalSeconds / 86400L
    val hours = (totalSeconds % 86400L) / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (days > 0L) {
        String.format(Locale.US, "%d hari, %02d:%02d:%02d", days, hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}