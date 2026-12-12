
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol

@Composable
fun BrightnessTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findOwnerActivity() }
    val initialBrightness = remember(activity) {
        activity?.window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }

    var brightness by remember { mutableFloatStateOf(0.5f) }
    var lowTested by remember { mutableStateOf(false) }
    var highTested by remember { mutableStateOf(false) }

    fun applyBrightness(value: Float) {
        val clamped = value.coerceIn(0.05f, 1.0f)
        brightness = clamped
        if (clamped <= 0.25f) lowTested = true
        if (clamped >= 0.80f) highTested = true
        val window = activity?.window ?: return
        val params = window.attributes
        params.screenBrightness = clamped
        window.attributes = params
    }

    DisposableEffect(activity) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            val params = window.attributes
            params.screenBrightness = initialBrightness
            window.attributes = params
        }
    }

    val bothDone = lowTested && highTested
    val steps = listOf(
        Triple(stringResource(R.string.bright_step_low), stringResource(R.string.bright_step_low_desc), lowTested),
        Triple(stringResource(R.string.bright_step_high), stringResource(R.string.bright_step_high_desc), highTested)
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_brightness),
        isPassEnabled = bothDone,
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
            Box(contentAlignment = Alignment.Center) {
                CircularWavyProgressIndicator(
                    progress = { brightness },
                    modifier = Modifier.size(120.dp)
                )
                Surface(
                    color = if (bothDone) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = "brightness_6",
                            size = 34.dp,
                            tint = if (bothDone) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Text(
                text = "${(brightness * 100).toInt()}%",
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            Slider(
                value = brightness,
                onValueChange = ::applyBrightness,
                valueRange = 0.05f..1.0f,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(
                    onClick = { applyBrightness(0.05f) },
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(R.string.light_dim)) }
                FilledTonalButton(
                    onClick = { applyBrightness(0.5f) },
                    shapes = ButtonDefaults.shapes()
                ) { Text("50%") }
                FilledTonalButton(
                    onClick = { applyBrightness(1.0f) },
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(R.string.bright_max)) }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                steps.forEachIndexed { index, (title, subtitle, done) ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = steps.size),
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
        }
    }
}

private tailrec fun Context.findOwnerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findOwnerActivity()
    else -> null
}