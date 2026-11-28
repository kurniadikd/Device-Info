@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class CpuSpecItem(
    val label: String,
    val value: String
)

private data class CpuStaticInfo(
    val processorItems: List<CpuSpecItem>,
    val coreCount: Int,
    val frequencyRangeItems: List<CpuSpecItem>
)

private data class GpuInfo(
    val renderer: String,
    val vendor: String,
    val version: String
)

@Composable
fun CpuScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val staticInfo = remember { readCpuStaticInfo() }

    var gpuInfo by remember {
        mutableStateOf(GpuInfo(renderer = "-", vendor = "-", version = "-"))
    }
    var liveCoreFreqs by remember {
        mutableStateOf(readLiveCoreFrequencies(staticInfo.coreCount))
    }

    LaunchedEffect(Unit) {
        gpuInfo = withContext(Dispatchers.Default) { readGpuInfo() }
    }

    LaunchedEffect(staticInfo.coreCount) {
        while (true) {
            liveCoreFreqs = withContext(Dispatchers.IO) {
                readLiveCoreFrequencies(staticInfo.coreCount)
            }
            delay(1000L)
        }
    }

    val gpuItems = remember(gpuInfo) {
        listOf(
            CpuSpecItem("GPU Renderer", gpuInfo.renderer),
            CpuSpecItem("Vendor GPU", gpuInfo.vendor),
            CpuSpecItem("Versi GPU", gpuInfo.version)
        )
    }

    val frequencyItems = remember(staticInfo.frequencyRangeItems, liveCoreFreqs) {
        staticInfo.frequencyRangeItems + liveCoreFreqs
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        cpuSpecSection(context = context, title = "Prosesor & Arsitektur", items = staticInfo.processorItems)
        cpuSpecSection(context = context, title = "Frekuensi CPU", items = frequencyItems)
        cpuSpecSection(context = context, title = "Grafis (GPU)", items = gpuItems)
    }
}

private fun LazyListScope.cpuSpecSection(
    context: Context,
    title: String,
    items: List<CpuSpecItem>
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
        val shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size)
        val colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )

        SegmentedListItem(
            onClick = { copyCpuValue(context, item.label, item.value) },
            shapes = shapes,
            colors = colors,
            supportingContent = { Text(item.value) },
            content = { Text(item.label) }
        )
    }

    item(key = "spacer_$title") {
        Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
    }
}

private fun copyCpuValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readCpuStaticInfo(): CpuStaticInfo {
    val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    val socLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
            .filter { it.isNotBlank() && it != Build.UNKNOWN }
            .joinToString(" ")
            .ifBlank { null }
    } else {
        null
    }

    val cpuInfoMap = readProcCpuInfo()
    val processorName = socLabel
        ?: cpuInfoMap["Hardware"]
        ?: cpuInfoMap["model name"]
        ?: Build.HARDWARE

    val cpuHardware = cpuInfoMap["Hardware"] ?: Build.HARDWARE
    val abis = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "-" }
    val cpuType = if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) "64 Bit" else "32 Bit"
    val governor = readSysFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor") ?: "-"

    val coreFreqRanges = (0 until coreCount).map { core ->
        val minKHz = readSysFile("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_min_freq")?.toLongOrNull()
        val maxKHz = readSysFile("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq")?.toLongOrNull()
        Triple(core, minKHz, maxKHz)
    }

    val architectureSummary = coreFreqRanges
        .mapNotNull { it.third }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedByDescending { it.key }
        .joinToString("\n") { (maxKHz, count) ->
            val ghz = maxKHz / 1_000_000.0
            String.format(Locale.US, "%d x %.2f GHz", count, ghz)
        }
        .ifBlank { "$coreCount Core" }

    val clusterRanges = coreFreqRanges
        .filter { it.second != null && it.third != null }
        .groupBy { it.second!! to it.third!! }
        .entries
        .sortedByDescending { it.key.second }
        .mapIndexed { idx, (range, cores) ->
            CpuSpecItem(
                label = "Rentang Cluster ${idx + 1} (${cores.size} Core)",
                value = "${range.first / 1000} MHz - ${range.second / 1000} MHz"
            )
        }

    val processorItems = listOf(
        CpuSpecItem("Prosesor", processorName),
        CpuSpecItem("Arsitektur CPU", architectureSummary),
        CpuSpecItem("ABI yang Didukung", abis),
        CpuSpecItem("Perangkat Keras CPU", cpuHardware),
        CpuSpecItem("Jenis CPU", cpuType),
        CpuSpecItem("CPU Governor", governor),
        CpuSpecItem("Core", coreCount.toString())
    )

    return CpuStaticInfo(
        processorItems = processorItems,
        coreCount = coreCount,
        frequencyRangeItems = clusterRanges
    )
}

private fun readLiveCoreFrequencies(coreCount: Int): List<CpuSpecItem> =
    (0 until coreCount).map { core ->
        val curKHz = readSysFile("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq")?.toLongOrNull()
        val display = if (curKHz != null) "${curKHz / 1000} MHz" else "Idle / Tidak Tersedia"
        CpuSpecItem("Frekuensi Core $core", display)
    }

private fun readSysFile(path: String): String? = runCatching {
    val file = File(path)
    if (file.exists() && file.canRead()) file.readText().trim().ifEmpty { null } else null
}.getOrNull()

private fun readProcCpuInfo(): Map<String, String> = runCatching {
    val result = mutableMapOf<String, String>()
    File("/proc/cpuinfo").forEachLine { line ->
        val parts = line.split(":", limit = 2)
        if (parts.size == 2) {
            val key = parts[0].trim()
            val value = parts[1].trim()
            if (key.isNotEmpty() && value.isNotEmpty() && !result.containsKey(key)) {
                result[key] = value
            }
        }
    }
    result
}.getOrDefault(emptyMap())

private fun readGpuInfo(): GpuInfo = runCatching {
    val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    val version = IntArray(2)
    if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
        return@runCatching GpuInfo("-", "-", "-")
    }

    val configAttribs = intArrayOf(
        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
        EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
        EGL14.EGL_NONE
    )
    val configs = arrayOfNulls<EGLConfig>(1)
    val numConfigs = IntArray(1)
    EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0)
    val config = configs[0] ?: run {
        EGL14.eglTerminate(display)
        return@runCatching GpuInfo("-", "-", "-")
    }

    val surfaceAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
    val surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttribs, 0)

    val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
    val eglContext = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)

    try {
        EGL14.eglMakeCurrent(display, surface, surface, eglContext)
        GpuInfo(
            renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "-",
            vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "-",
            version = GLES20.glGetString(GLES20.GL_VERSION) ?: "-"
        )
    } finally {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, surface)
        EGL14.eglDestroyContext(display, eglContext)
        EGL14.eglTerminate(display)
    }
}.getOrDefault(GpuInfo("-", "-", "-"))