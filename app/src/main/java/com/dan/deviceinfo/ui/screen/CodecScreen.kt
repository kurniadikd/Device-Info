@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.annotation.StringRes
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.components.nativeAdSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class CodecDirection(@StringRes val labelRes: Int) {
    DECODER(R.string.codec_direction_decoder),
    ENCODER(R.string.codec_direction_encoder)
}

private enum class CodecMediaFilter(@StringRes val labelRes: Int) {
    ALL(R.string.codec_filter_all),
    VIDEO(R.string.codec_filter_video),
    AUDIO(R.string.codec_filter_audio)
}

private data class CodecEntry(
    val title: String,
    val componentName: String,
    val mimeTypes: List<String>,
    val isEncoder: Boolean,
    val isHardware: Boolean,
    val isVideo: Boolean,
    val isAudio: Boolean
)

private data class HardwareSupportItem(
    val name: String,
    val status: String
)

@Composable
fun CodecScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var allCodecs by remember { mutableStateOf<List<CodecEntry>>(emptyList()) }
    var direction by rememberSaveable { mutableStateOf(CodecDirection.DECODER) }
    var mediaFilter by rememberSaveable { mutableStateOf(CodecMediaFilter.ALL) }

    LaunchedEffect(Unit) {
        allCodecs = withContext(Dispatchers.Default) { readDeviceCodecs(context) }
    }

    val hardwareSupport = remember(allCodecs, direction) {
        computeHardwareSupport(
            context = context,
            codecs = allCodecs,
            isEncoder = direction == CodecDirection.ENCODER
        )
    }

    val filteredCodecs = remember(allCodecs, direction, mediaFilter) {
        allCodecs.filter { codec ->
            val matchDirection = when (direction) {
                CodecDirection.DECODER -> !codec.isEncoder
                CodecDirection.ENCODER -> codec.isEncoder
            }
            val matchMedia = when (mediaFilter) {
                CodecMediaFilter.ALL -> true
                CodecMediaFilter.VIDEO -> codec.isVideo
                CodecMediaFilter.AUDIO -> codec.isAudio
            }
            matchDirection && matchMedia
        }
    }

    val itemColors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item(key = "controls") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                CodecDirection.entries.forEachIndexed { index, option ->
                    ToggleButton(
                        checked = direction == option,
                        onCheckedChange = { direction = option },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            CodecDirection.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { role = Role.RadioButton }
                    ) {
                        Text(context.getString(option.labelRes), maxLines = 1)
                    }
                }
            }
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                CodecMediaFilter.entries.forEachIndexed { index, option ->
                    ToggleButton(
                        checked = mediaFilter == option,
                        onCheckedChange = { mediaFilter = option },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            CodecMediaFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { role = Role.RadioButton }
                    ) {
                        Text(context.getString(option.labelRes), maxLines = 1)
                    }
                }
            }
        }

        item(key = "header_hw") {
            Text(
                text = context.getString(R.string.codec_header_hw, context.getString(direction.labelRes)),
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
            items = hardwareSupport,
            key = { _, item -> "hw_${item.name}" }
        ) { index, item ->
            SegmentedListItem(
                onClick = {},
                onLongClick = { copyCodecValue(context, item.name, item.status) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = hardwareSupport.size),
                colors = itemColors,
                trailingContent = {
                    Text(
                        text = item.status,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (item.status == "HW") {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                },
                content = { Text(item.name) }
            )
        }

        nativeAdSection(adUnitId = AdUnitIds.CODEC)

        item(key = "spacer_hw") {
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        }

        item(key = "header_list") {
            Text(
                text = context.getString(R.string.codec_header_list, context.getString(direction.labelRes), filteredCodecs.size),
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
            items = filteredCodecs,
            key = { index, item -> "codec_${index}_${item.componentName}" }
        ) { index, codec ->
            val badge = if (codec.isHardware) "HW" else "SW"
            val subtitle = "${codec.componentName}\n${codec.mimeTypes.joinToString(", ")}"

            SegmentedListItem(
                onClick = {},
                onLongClick = { copyCodecValue(context, codec.title, subtitle) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = filteredCodecs.size),
                colors = itemColors,
                supportingContent = { Text(subtitle) },
                trailingContent = {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (codec.isHardware) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                },
                content = { Text(codec.title) }
            )
        }
    }
}

private fun copyCodecValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, context.getString(R.string.common_copied_toast, label), Toast.LENGTH_SHORT).show()
}

private fun readDeviceCodecs(context: Context): List<CodecEntry> {
    val codecInfos = runCatching {
        MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
    }.getOrDefault(emptyArray())

    return codecInfos
        .filter { info ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) !info.isAlias else true
        }
        .map { info ->
            val types = info.supportedTypes.toList()
            val isHardware = resolveIsHardware(info)
            val isVideo = types.any { it.startsWith("video/", ignoreCase = true) }
            val isAudio = types.any { it.startsWith("audio/", ignoreCase = true) }
            val role = if (info.isEncoder) context.getString(R.string.codec_direction_encoder) else context.getString(R.string.codec_direction_decoder)
            val label = "${mapCodecDisplayName(types.firstOrNull())} $role".trim()

            CodecEntry(
                title = label,
                componentName = info.name,
                mimeTypes = types,
                isEncoder = info.isEncoder,
                isHardware = isHardware,
                isVideo = isVideo,
                isAudio = isAudio
            )
        }
}

private fun resolveIsHardware(info: MediaCodecInfo): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        info.isHardwareAccelerated
    } else {
        !info.name.startsWith("OMX.google.", ignoreCase = true) &&
            !info.name.startsWith("c2.android.", ignoreCase = true)
    }

private fun computeHardwareSupport(
    context: Context,
    codecs: List<CodecEntry>,
    isEncoder: Boolean
): List<HardwareSupportItem> {
    val targets = listOf(
        "AV1" to "video/av01",
        "HEVC (H.265)" to "video/hevc",
        "VP9" to "video/x-vnd.on2.vp9",
        "H.264 (AVC)" to "video/avc",
        "Dolby Vision" to "video/dolby-vision",
        "VVC (H.266)" to "video/vvc"
    )

    val scoped = codecs.filter { it.isEncoder == isEncoder }
    return targets.map { (name, mime) ->
        val matching = scoped.filter { entry ->
            entry.mimeTypes.any { it.equals(mime, ignoreCase = true) }
        }
        val status = when {
            matching.any { it.isHardware } -> "HW"
            matching.isNotEmpty() -> "SW"
            else -> context.getString(R.string.codec_not_supported)
        }
        HardwareSupportItem(name = name, status = status)
    }
}

private fun mapCodecDisplayName(mime: String?): String = when (mime?.lowercase()) {
    "video/av01" -> "AV1"
    "video/hevc" -> "HEVC (H.265)"
    "video/x-vnd.on2.vp9" -> "VP9"
    "video/x-vnd.on2.vp8" -> "VP8"
    "video/avc" -> "H.264 (AVC)"
    "video/dolby-vision" -> "Dolby Vision"
    "video/vvc" -> "VVC (H.266)"
    "video/mp4v-es" -> "MPEG-4"
    "video/3gpp" -> "H.263"
    "audio/mp4a-latm" -> "AAC"
    "audio/opus" -> "OPUS"
    "audio/flac" -> "FLAC"
    "audio/mpeg" -> "MP3"
    "audio/vorbis" -> "Vorbis"
    "audio/ac3" -> "Dolby Digital"
    "audio/eac3" -> "Dolby Digital Plus"
    "audio/eac3-joc" -> "Dolby Atmos"
    "audio/ac4" -> "Dolby AC-4"
    "audio/3gpp" -> "AMR-NB"
    "audio/amr-wb" -> "AMR-WB"
    "audio/raw" -> "PCM"
    else -> mime?.substringAfter("/")?.uppercase() ?: "Codec"
}