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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class CodecDirection(val label: String) {
    DECODER("Dekoder"),
    ENCODER("Enkoder")
}

private enum class CodecMediaFilter(val label: String) {
    ALL("Semua"),
    VIDEO("Video"),
    AUDIO("Audio")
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
        allCodecs = withContext(Dispatchers.Default) { readDeviceCodecs() }
    }

    val hardwareSupport = remember(allCodecs, direction) {
        computeHardwareSupport(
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

    var isHwExpanded by remember { mutableStateOf(true) }
    var isListExpanded by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = ListItemDefaults.ContentPadding,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
    ) {
        item(key = "controls") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CodecDirection.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = direction == option,
                        onClick = { direction = option },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = CodecDirection.entries.size
                        ),
                        label = { Text(option.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CodecMediaFilter.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mediaFilter == option,
                        onClick = { mediaFilter = option },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = CodecMediaFilter.entries.size
                        ),
                        label = { Text(option.label) }
                    )
                }
            }
        }

        val hwTotal = 1 + if (isHwExpanded) hardwareSupport.size else 0

        item(key = "header_hw") {
            SegmentedListItem(
                onClick = { isHwExpanded = !isHwExpanded },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = hwTotal),
                colors = ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    headlineColor = MaterialTheme.colorScheme.primary
                ),
                trailingContent = {
                    Text(
                        text = if (isHwExpanded) "−" else "+ ${hardwareSupport.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                content = {
                    Text(
                        text = "Dukungan Perangkat Keras (${direction.label})",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            )
        }

        if (isHwExpanded) {
            itemsIndexed(
                items = hardwareSupport,
                key = { _, item -> "hw_${item.name}" }
            ) { index, item ->
                SegmentedListItem(
                    onClick = {},
                    onLongClick = { copyCodecValue(context, item.name, item.status) },
                    shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = hwTotal),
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
        }

        val listTotal = 1 + if (isListExpanded) filteredCodecs.size else 0

        item(key = "header_list") {
            SegmentedListItem(
                onClick = { isListExpanded = !isListExpanded },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = listTotal),
                colors = ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    headlineColor = MaterialTheme.colorScheme.primary
                ),
                trailingContent = {
                    Text(
                        text = if (isListExpanded) "−" else "+ ${filteredCodecs.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                content = {
                    Text(
                        text = "Daftar ${direction.label} (${filteredCodecs.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            )
        }

        if (isListExpanded) {
            itemsIndexed(
                items = filteredCodecs,
                key = { index, item -> "codec_${index}_${item.componentName}" }
            ) { index, codec ->
                val badge = if (codec.isHardware) "HW" else "SW"
                val subtitle = "${codec.componentName}\n${codec.mimeTypes.joinToString(", ")}"

                SegmentedListItem(
                    onClick = {},
                    onLongClick = { copyCodecValue(context, codec.title, subtitle) },
                    shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = listTotal),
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
}

private fun copyCodecValue(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}

private fun readDeviceCodecs(): List<CodecEntry> {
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
            val role = if (info.isEncoder) "Enkoder" else "Dekoder"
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
            else -> "Tidak Didukung"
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