
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.NfcManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol

@Composable
fun NfcTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findNfcActivity() }
    val nfcAdapter = remember(context) {
        context.getSystemService(NfcManager::class.java)?.defaultAdapter
    }

    var isNfcEnabled by remember { mutableStateOf(nfcAdapter?.isEnabled == true) }
    var detectedTagId by remember { mutableStateOf<String?>(null) }
    var detectedTechList by remember { mutableStateOf<List<String>>(emptyList()) }

    DisposableEffect(lifecycleOwner, nfcAdapter, activity) {
        val mainHandler = Handler(Looper.getMainLooper())
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NFC_BARCODE

        val callback = NfcAdapter.ReaderCallback { tag ->
            val uid = tag.id.joinToString(":") { "%02X".format(it) }
            val techs = tag.techList.map { it.substringAfterLast('.') }
            mainHandler.post {
                detectedTagId = uid
                detectedTechList = techs
            }
        }

        fun syncReaderMode() {
            val enabled = nfcAdapter?.isEnabled == true
            isNfcEnabled = enabled
            if (enabled && activity != null) {
                nfcAdapter?.enableReaderMode(activity, callback, flags, null)
            } else if (activity != null) {
                nfcAdapter?.disableReaderMode(activity)
            }
        }

        syncReaderMode()

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> syncReaderMode()
                Lifecycle.Event.ON_PAUSE -> if (activity != null) {
                    nfcAdapter?.disableReaderMode(activity)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (activity != null) {
                nfcAdapter?.disableReaderMode(activity)
            }
        }
    }

    val rows = listOf(
        Triple(stringResource(R.string.nfc_step_active), if (isNfcEnabled) stringResource(R.string.nfc_adapter_ready) else stringResource(R.string.nfc_disabled), isNfcEnabled),
        Triple(
            stringResource(R.string.nfc_step_tap),
            detectedTagId?.let { stringResource(R.string.nfc_uid, it, detectedTechList.joinToString(", ")) }
                ?: stringResource(R.string.nfc_tap_hint),
            detectedTagId != null
        )
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_nfc),
        isPassEnabled = detectedTagId != null,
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
            if (detectedTagId != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(112.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = "nfc",
                            size = 48.dp,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else if (isNfcEnabled) {
                ContainedLoadingIndicator(modifier = Modifier.size(88.dp))
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(112.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = "nfc",
                            size = 48.dp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = when {
                    !isNfcEnabled -> stringResource(R.string.nfc_status_off)
                    detectedTagId != null -> stringResource(R.string.nfc_status_detected)
                    else -> stringResource(R.string.nfc_status_waiting)
                },
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                rows.forEachIndexed { index, (title, subtitle, done) ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = rows.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (done) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        ),
                        trailingContent = {
                            Text(
                                text = if (done) "✓" else "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (done) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        supportingContent = { Text(subtitle) },
                        content = { Text(title) }
                    )
                }
            }

            if (!isNfcEnabled) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(R.string.nfc_enable_button))
                }
            }
        }
    }
}

private tailrec fun Context.findNfcActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findNfcActivity()
    else -> null
}