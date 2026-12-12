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

private data class CpuLiveState(
    val coreFreqs: List<CpuSpecItem> = emptyList(),
    val gpuLoad: String = "-",
    val gpuClock: String = "-"
)

@Composable
fun CpuScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var staticInfo by remember { mutableStateOf<CpuStaticInfo?>(null) }

    var gpuInfo by remember {
        mutableStateOf(GpuInfo(renderer = "-", vendor = "-", version = "-"))
    }
    var liveState by remember { mutableStateOf(CpuLiveState()) }

    LaunchedEffect(Unit) {
        staticInfo = withContext(Dispatchers.IO) { readCpuStaticInfo(context) }
        gpuInfo = withContext(Dispatchers.Default) { readGpuInfo() }
    }

    val loadedStatic = staticInfo
    LaunchedEffect(loadedStatic?.coreCount) {
        val count = loadedStatic?.coreCount ?: return@LaunchedEffect
        while (true) {
            liveState = withContext(Dispatchers.IO) {
                readCpuLiveState(context, count)
            }
            delay(1000L)
        }
    }

    if (loadedStatic == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator()
        }
        return
    }

    val gpuItems = remember(gpuInfo, liveState.gpuLoad, liveState.gpuClock) {
        listOf(
            CpuSpecItem(context.getString(R.string.cpu_gpu_renderer), gpuInfo.renderer),
            CpuSpecItem(context.getString(R.string.cpu_gpu_vendor), gpuInfo.vendor),
            CpuSpecItem(context.getString(R.string.cpu_gpu_version), gpuInfo.version),
            CpuSpecItem(context.getString(R.string.cpu_gpu_load), liveState.gpuLoad),
            CpuSpecItem(context.getString(R.string.cpu_gpu_frequency), liveState.gpuClock)
        )
    }

    val frequencyItems = remember(loadedStatic.frequencyRangeItems, liveState.coreFreqs) {
        loadedStatic.frequencyRangeItems + liveState.coreFreqs
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        cpuSpecSection(context = context, title = context.getString(R.string.cpu_section_processor), items = loadedStatic.processorItems)
        nativeAdSection(adUnitId = AdUnitIds.CPU)
        cpuSpecSection(context = context, title = context.getString(R.string.cpu_section_frequency), items = frequencyItems)
        cpuSpecSection(context = context, title = context.getString(R.string.cpu_section_gpu), items = gpuItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.cpuSpecSection(
    context: Context,
    title: String,
    items: List<CpuSpecItem>,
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
            onLongClick = { copyCpuValue(context, item.label, item.value) },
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

private fun copyCpuValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readCpuStaticInfo(context: Context): CpuStaticInfo {
    val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    val socLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
            .filter { it.isNotBlank() && it != Build.UNKNOWN }
            .joinToString(" ")
            .ifBlank { null }
    } else {
        null
    }

    val (globalCpuInfo, perCoreCpuInfo) = readDetailedProcCpuInfo()
    val processorName = socLabel
        ?: globalCpuInfo["Hardware"]
        ?: globalCpuInfo["model name"]
        ?: Build.HARDWARE

    val cpuHardware = globalCpuInfo["Hardware"] ?: Build.HARDWARE
    val abis = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { "-" }
    val cpuType = if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) "64 Bit" else "32 Bit"
    val governor = readSysFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor") ?: "-"
    val features = globalCpuInfo["Features"] ?: "-"

    val coreFreqRanges = (0 until coreCount).map { core ->
        val minKHz = readSysFile("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_min_freq")?.toLongOrNull()
        val maxKHz = readSysFile("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq")?.toLongOrNull()
        Triple(core, minKHz, maxKHz)
    }

    val minGlobalKHz = coreFreqRanges.mapNotNull { it.second }.minOrNull()
    val maxGlobalKHz = coreFreqRanges.mapNotNull { it.third }.maxOrNull()
    val globalClockRange = if (minGlobalKHz != null && maxGlobalKHz != null) {
        String.format(Locale.US, "%d MHz - %.2f GHz", minGlobalKHz / 1000, maxGlobalKHz / 1_000_000.0)
    } else {
        "-"
    }

    val clusterGroups = coreFreqRanges
        .filter { it.second != null && it.third != null }
        .groupBy { it.second!! to it.third!! }
        .entries
        .sortedByDescending { it.key.second }

    val bigLittleLabel = if (clusterGroups.size > 1) {
        "HMP (${clusterGroups.size} cluster)"
    } else {
        "SMP (1 cluster)"
    }

    val topologyLines = (0 until coreCount).map { core ->
        val coreMeta = perCoreCpuInfo[core].orEmpty()
        val implementer = coreMeta["CPU implementer"] ?: ""
        val part = coreMeta["CPU part"] ?: ""
        val maxKHz = coreFreqRanges.getOrNull(core)?.third ?: 0L
        Triple(implementer, part, maxKHz)
    }.groupingBy { it }
        .eachCount()
        .entries
        .sortedBy { it.key.third }
        .joinToString("\n") { (key, count) ->
            val (imp, part, maxKHz) = key
            val vendorName = mapCpuImplementer(imp)
            val partLabel = mapCpuPartName(imp, part)
            val freqLabel = if (maxKHz > 0L) String.format(Locale.US, "@ %.2f GHz", maxKHz / 1_000_000.0) else ""
            "${count}x $vendorName $partLabel $freqLabel".trim()
        }
        .ifBlank { "$coreCount Core" }

    val firstCoreMeta = perCoreCpuInfo[0].orEmpty()
    val variant = firstCoreMeta["CPU variant"]?.removePrefix("0x")?.toIntOrNull(16)
    val revision = firstCoreMeta["CPU revision"]?.toIntOrNull()
    val revisionText = if (variant != null && revision != null) "r${variant}p${revision}" else "-"

    val clusterRanges = clusterGroups.mapIndexed { idx, (range, cores) ->
        CpuSpecItem(
            label = context.getString(R.string.cpu_cluster_range, idx + 1, cores.size),
            value = "${range.first / 1000} MHz - ${range.second / 1000} MHz"
        )
    }

    val processorItems = listOf(
        CpuSpecItem(context.getString(R.string.cpu_item_processor), processorName),
        CpuSpecItem("Core", coreCount.toString()),
        CpuSpecItem("big.LITTLE", bigLittleLabel),
        CpuSpecItem(context.getString(R.string.cpu_item_topology), topologyLines),
        CpuSpecItem(context.getString(R.string.cpu_item_revision), revisionText),
        CpuSpecItem(context.getString(R.string.cpu_item_clock_range), globalClockRange),
        CpuSpecItem(context.getString(R.string.cpu_item_abi), abis),
        CpuSpecItem(context.getString(R.string.cpu_item_cpu_hardware), cpuHardware),
        CpuSpecItem(context.getString(R.string.cpu_item_cpu_type), cpuType),
        CpuSpecItem("CPU Governor", governor),
        CpuSpecItem(context.getString(R.string.cpu_item_cpu_features), features)
    )

    return CpuStaticInfo(
        processorItems = processorItems,
        coreCount = coreCount,
        frequencyRangeItems = clusterRanges
    )
}

private fun readCpuLiveState(context: Context, coreCount: Int): CpuLiveState {
    val coreFreqs = (0 until coreCount).map { core ->
        val curKHz = readSysFile("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq")?.toLongOrNull()
        val display = if (curKHz != null) "${curKHz / 1000} MHz" else context.getString(R.string.cpu_freq_unavailable)
        CpuSpecItem(context.getString(R.string.cpu_item_core_freq, core), display)
    }

    val gpuLoadRaw = readSysFile("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")
    val gpuLoad = gpuLoadRaw?.replace("%", "")?.trim()?.let { "$it %" } ?: "-"

    val gpuFreqHz = readSysFile("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq")?.toLongOrNull()
        ?: readSysFile("/sys/class/kgsl/kgsl-3d0/clock_mhz")?.toLongOrNull()?.times(1_000_000L)
    val gpuClock = if (gpuFreqHz != null && gpuFreqHz > 0L) {
        "${gpuFreqHz / 1_000_000L} MHz"
    } else {
        "-"
    }

    return CpuLiveState(
        coreFreqs = coreFreqs,
        gpuLoad = gpuLoad,
        gpuClock = gpuClock
    )
}

private fun readSysFile(path: String): String? = runCatching {
    val file = File(path)
    if (file.exists() && file.canRead()) file.readText().trim().ifEmpty { null } else null
}.getOrNull()

private fun readDetailedProcCpuInfo(): Pair<Map<String, String>, Map<Int, Map<String, String>>> = runCatching {
    val global = mutableMapOf<String, String>()
    val perCore = mutableMapOf<Int, MutableMap<String, String>>()
    var currentCore = -1

    File("/proc/cpuinfo").forEachLine { line ->
        val parts = line.split(":", limit = 2)
        if (parts.size == 2) {
            val key = parts[0].trim()
            val value = parts[1].trim()
            if (key == "processor") {
                currentCore = value.toIntOrNull() ?: -1
                if (currentCore >= 0) perCore.putIfAbsent(currentCore, mutableMapOf())
            } else {
                if (currentCore >= 0) {
                    perCore[currentCore]?.put(key, value)
                }
                if (key.isNotEmpty() && value.isNotEmpty() && !global.containsKey(key)) {
                    global[key] = value
                }
            }
        }
    }
    global to perCore
}.getOrDefault(emptyMap<String, String>() to emptyMap())

private fun mapCpuImplementer(hex: String): String = when (hex.lowercase(Locale.US)) {
    "0x41" -> "ARM"
    "0x51" -> "Qualcomm"
    "0x53" -> "Samsung"
    "0x48" -> "HiSilicon"
    "0x61" -> "Apple"
    else -> hex.ifEmpty { "Unknown" }
}

private fun mapCpuPartName(implementer: String, part: String): String {
    val p = part.lowercase(Locale.US)
    if (implementer.equals("0x41", ignoreCase = true)) {
        return when (p) {
            "0xd03" -> "Cortex-A53"
            "0xd05" -> "Cortex-A55"
            "0xd07" -> "Cortex-A57"
            "0xd08" -> "Cortex-A72"
            "0xd09" -> "Cortex-A73"
            "0xd0a" -> "Cortex-A75"
            "0xd0b" -> "Cortex-A76"
            "0xd0d" -> "Cortex-A77"
            "0xd41" -> "Cortex-A78"
            "0xd44" -> "Cortex-X1"
            "0xd46" -> "Cortex-A510"
            "0xd47" -> "Cortex-A710"
            "0xd48" -> "Cortex-X2"
            "0xd4d" -> "Cortex-A715"
            "0xd4e" -> "Cortex-X3"
            "0xd80" -> "Cortex-A520"
            "0xd81" -> "Cortex-A720"
            "0xd82" -> "Cortex-X4"
            else -> p
        }
    }
    return p
}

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