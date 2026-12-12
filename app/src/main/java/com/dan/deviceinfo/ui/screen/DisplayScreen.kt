@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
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
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt
private data class DisplaySpecItem(
    val label: String,
    val value: String
)

private data class DisplayInfoState(
    val dimensionItems: List<DisplaySpecItem>,
    val colorHdrItems: List<DisplaySpecItem>,
    val settingItems: List<DisplaySpecItem>
)

@Composable
fun DisplayScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state = remember { readDisplayInfo(context) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        displaySpecSection(context = context, title = context.getString(R.string.display_section_dimensions), items = state.dimensionItems)
        nativeAdSection(adUnitId = AdUnitIds.DISPLAY)
        displaySpecSection(context = context, title = context.getString(R.string.display_section_hdr), items = state.colorHdrItems)
        displaySpecSection(context = context, title = context.getString(R.string.display_section_settings), items = state.settingItems, addBottomSpacer = false)
    }
}

private fun LazyListScope.displaySpecSection(
    context: Context,
    title: String,
    items: List<DisplaySpecItem>,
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
            onLongClick = { copyDisplayValue(context, item.label, item.value) },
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

private fun copyDisplayValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readDisplayInfo(context: Context): DisplayInfoState {
    val resources = context.resources
    val config = resources.configuration
    val metrics = resources.displayMetrics
    val windowManager = context.getSystemService(WindowManager::class.java)
    val displayManager = context.getSystemService(DisplayManager::class.java)
    val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)

    val (widthPx, heightPx) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && windowManager != null) {
        val bounds = windowManager.maximumWindowMetrics.bounds
        bounds.width() to bounds.height()
    } else {
        metrics.widthPixels to metrics.heightPixels
    }

    val maxDim = maxOf(widthPx, heightPx)
    val minDim = minOf(widthPx, heightPx)
    val resolutionTag = resolveResolutionLabel(minDim)
    val resolutionText = context.getString(R.string.display_resolution_text, maxDim, minDim, resolutionTag)

    val ppi = ((metrics.xdpi + metrics.ydpi) / 2f).roundToInt()
    val densityBucket = resolveDensityBucket(metrics.densityDpi)
    val densityText = "$ppi ppi / ${metrics.densityDpi} dpi ($densityBucket)"

    val widthInches = if (metrics.xdpi > 0f) widthPx / metrics.xdpi else 0f
    val heightInches = if (metrics.ydpi > 0f) heightPx / metrics.ydpi else 0f
    val diagonalInches = hypot(widthInches.toDouble(), heightInches.toDouble())
    val physicalSizeText = context.getString(R.string.display_physical_size, diagonalInches)

    val gcdValue = gcd(maxDim, minDim).coerceAtLeast(1)
    val aspectRatioText = "${maxDim / gcdValue}:${minDim / gcdValue}"

    val activeRate = display?.mode?.refreshRate
    val supportedRates = display?.supportedModes
        ?.map { (it.refreshRate * 10f).roundToInt() / 10f }
        ?.distinct()
        ?.sorted()
        ?.joinToString(" • ") { String.format(Locale.US, "%.1f Hz", it) }
        ?: activeRate?.let { String.format(Locale.US, "%.1f Hz", it) }
        ?: "-"

    val activeRateText = activeRate?.let { String.format(Locale.US, "%.1f Hz", it) } ?: "-"

    val dimensionItems = listOf(
        DisplaySpecItem(context.getString(R.string.display_item_resolution), resolutionText),
        DisplaySpecItem(context.getString(R.string.display_item_density), densityText),
        DisplaySpecItem(context.getString(R.string.display_item_font_scale), String.format(Locale.US, "%.2f", config.fontScale)),
        DisplaySpecItem(context.getString(R.string.display_item_physical_size), physicalSizeText),
        DisplaySpecItem(context.getString(R.string.display_item_aspect_ratio), aspectRatioText),
        DisplaySpecItem(context.getString(R.string.display_item_refresh_active), activeRateText),
        DisplaySpecItem(context.getString(R.string.display_item_refresh_supported), supportedRates)
    )

    val hdrSupported = display?.isHdr == true
    val hdrCapabilitiesText = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && display != null) {
        val types = display.mode.supportedHdrTypes
        if (types.isEmpty()) {
            context.getString(R.string.common_not_supported)
        } else {
            types.joinToString(", ", transform = ::mapHdrType)
        }
    } else if (hdrSupported) {
        context.getString(R.string.display_hdr_supported)
    } else {
        context.getString(R.string.common_not_supported)
    }

    val wideColorGamut = if (config.isScreenWideColorGamut) context.getString(R.string.common_supported) else context.getString(R.string.common_not_supported)

    val colorHdrItems = listOf(
        DisplaySpecItem(context.getString(R.string.display_item_hdr), if (hdrSupported) context.getString(R.string.common_supported) else context.getString(R.string.common_not_supported)),
        DisplaySpecItem(context.getString(R.string.display_item_hdr_capabilities), hdrCapabilitiesText),
        DisplaySpecItem(context.getString(R.string.display_item_wide_color_gamut), wideColorGamut)
    )

    val resolver = context.contentResolver
    val brightnessRaw = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
    val brightnessText = if (brightnessRaw >= 0) {
        "${((brightnessRaw / 255f) * 100f).roundToInt()}%"
    } else {
        "-"
    }

    val brightnessMode = when (
        Settings.System.getInt(
            resolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        )
    ) {
        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC -> context.getString(R.string.display_brightness_auto)
        else -> context.getString(R.string.display_brightness_manual)
    }

    val screenTimeoutSec = Settings.System.getInt(resolver, Settings.System.SCREEN_OFF_TIMEOUT, 0) / 1000
    val orientationText = when (config.orientation) {
        Configuration.ORIENTATION_PORTRAIT -> context.getString(R.string.display_orientation_portrait)
        Configuration.ORIENTATION_LANDSCAPE -> context.getString(R.string.display_orientation_landscape)
        else -> context.getString(R.string.common_unknown)
    }

    val settingItems = listOf(
        DisplaySpecItem(context.getString(R.string.display_item_brightness), brightnessText),
        DisplaySpecItem(context.getString(R.string.display_item_brightness_mode), brightnessMode),
        DisplaySpecItem(context.getString(R.string.display_item_screen_timeout), context.getString(R.string.display_timeout_format, screenTimeoutSec)),
        DisplaySpecItem(context.getString(R.string.display_item_orientation), orientationText)
    )

    return DisplayInfoState(
        dimensionItems = dimensionItems,
        colorHdrItems = colorHdrItems,
        settingItems = settingItems
    )
}

private fun resolveResolutionLabel(minPx: Int): String = when {
    minPx >= 2160 -> "4K UHD"
    minPx >= 1440 -> "QHD+"
    minPx >= 1080 -> "FHD+"
    minPx >= 720 -> "HD+"
    else -> "SD"
}

private fun resolveDensityBucket(dpi: Int): String = when {
    dpi <= DisplayMetrics.DENSITY_LOW -> "LDPI"
    dpi <= DisplayMetrics.DENSITY_MEDIUM -> "MDPI"
    dpi <= DisplayMetrics.DENSITY_HIGH -> "HDPI"
    dpi <= DisplayMetrics.DENSITY_XHIGH -> "XHDPI"
    dpi <= DisplayMetrics.DENSITY_XXHIGH -> "XXHDPI"
    else -> "XXXHDPI"
}

private fun mapHdrType(type: Int): String = when (type) {
    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
    Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
    Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
    else -> "HDR"
}

private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)