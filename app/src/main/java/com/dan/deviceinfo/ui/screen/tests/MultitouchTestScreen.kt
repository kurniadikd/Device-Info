@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlin.math.max

@Composable
fun MultitouchTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    var activePointers by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var maxTouches by remember { mutableIntStateOf(0) }

    // Tombol back fisik membatalkan / keluar tes
    BackHandler { onFail() }

    val textMeasurer = rememberTextMeasurer()
    val dotColor = MaterialTheme.colorScheme.outlineVariant
    val crosshairColor = MaterialTheme.colorScheme.outline
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary
    val labelStyle = MaterialTheme.typography.titleMedium.copy(
        color = MaterialTheme.colorScheme.onPrimary
    )

    val isPassEnabled = maxTouches >= 2

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. KANVAS 100% LAYAR PENUH EDGE-TO-EDGE
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes
                                .filter { it.pressed }
                                .map { it.position }
                            activePointers = pressed
                            maxTouches = max(maxTouches, pressed.size)
                        }
                    }
                }
        ) {
            val step = 36.dp.toPx()
            var x = step / 2f
            while (x < size.width) {
                var y = step / 2f
                while (y < size.height) {
                    drawCircle(
                        color = dotColor,
                        radius = 1.5.dp.toPx(),
                        center = Offset(x, y)
                    )
                    y += step
                }
                x += step
            }

            activePointers.forEachIndexed { index, pos ->
                val ringColor = if (index % 2 == 0) primaryColor else secondaryColor
                drawLine(
                    color = crosshairColor,
                    start = Offset(pos.x, 0f),
                    end = Offset(pos.x, size.height),
                    strokeWidth = 1.5.dp.toPx()
                )
                drawLine(
                    color = crosshairColor,
                    start = Offset(0f, pos.y),
                    end = Offset(size.width, pos.y),
                    strokeWidth = 1.5.dp.toPx()
                )
                drawCircle(
                    color = ringColor,
                    radius = 48.dp.toPx(),
                    center = pos,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = ringColor,
                    radius = 22.dp.toPx(),
                    center = pos
                )

                val measured = textMeasurer.measure(
                    text = (index + 1).toString(),
                    style = labelStyle
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        pos.x - measured.size.width / 2f,
                        pos.y - measured.size.height / 2f
                    )
                )
            }
        }

        // 2. HUD TELEMETRI MENGAMBANG DI ATAS (TRANSLUCENT)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.large,
            tonalElevation = 4.dp,
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.multitouch_touches, activePointers.size),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.multitouch_max, maxTouches),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (n in 1..10) {
                        val reached = n <= maxTouches
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    if (reached) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = n.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reached) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. TOMBOL AKSI GAGAL & LULUS MENGAMBANG DI BAWAH
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(
                onClick = onFail,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier.size(56.dp)
            ) {
                MaterialSymbol.Outlined.Rounded(
                    icon = "close",
                    size = 28.dp
                )
            }

            FilledIconButton(
                onClick = onPass,
                enabled = isPassEnabled,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.size(56.dp)
            ) {
                MaterialSymbol.Outlined.Rounded(
                    icon = "check",
                    size = 28.dp
                )
            }
        }
    }
}