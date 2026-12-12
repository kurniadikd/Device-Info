@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R

@Composable
fun VolumeButtonsTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    var upPressCount by remember { mutableIntStateOf(0) }
    var downPressCount by remember { mutableIntStateOf(0) }
    var isUpPressedNow by remember { mutableStateOf(false) }
    var isDownPressedNow by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val isUpPassed = upPressCount > 0
    val isDownPassed = downPressCount > 0
    val isBothPassed = isUpPassed && isDownPassed

    val outlineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeButtonColor = MaterialTheme.colorScheme.primary
    val inactiveButtonColor = MaterialTheme.colorScheme.outlineVariant

    val steps = listOf(
        Triple(
            stringResource(R.string.vol_up_step),
            if (isUpPassed) stringResource(R.string.vol_detected, upPressCount) else stringResource(R.string.vol_up_prompt),
            isUpPassed
        ),
        Triple(
            stringResource(R.string.vol_down_step),
            if (isDownPassed) stringResource(R.string.vol_detected, downPressCount) else stringResource(R.string.vol_down_prompt),
            isDownPassed
        )
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_volume_buttons),
        isPassEnabled = isBothPassed,
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    when (event.key) {
                        Key.VolumeUp -> {
                            when (event.type) {
                                KeyEventType.KeyDown -> {
                                    if (!isUpPressedNow) upPressCount++
                                    isUpPressedNow = true
                                }
                                KeyEventType.KeyUp -> isUpPressedNow = false
                            }
                            true
                        }
                        Key.VolumeDown -> {
                            when (event.type) {
                                KeyEventType.KeyDown -> {
                                    if (!isDownPressedNow) downPressCount++
                                    isDownPressedNow = true
                                }
                                KeyEventType.KeyUp -> isDownPressedNow = false
                            }
                            true
                        }
                        else -> false
                    }
                }
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = if (isBothPassed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier.size(136.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(68.dp)) {
                        val bodyW = size.width * 0.56f
                        val bodyH = size.height * 0.86f
                        val bodyLeft = (size.width - bodyW) / 2f - 4.dp.toPx()
                        val bodyTop = (size.height - bodyH) / 2f

                        drawRoundRect(
                            color = outlineColor,
                            topLeft = Offset(bodyLeft, bodyTop),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(width = 2.5.dp.toPx())
                        )

                        val btnLeft = bodyLeft + bodyW + 3.dp.toPx()
                        val btnW = 5.dp.toPx()
                        val btnH = 12.dp.toPx()

                        val upHighlight = isUpPressedNow || isUpPassed
                        val downHighlight = isDownPressedNow || isDownPassed

                        drawRoundRect(
                            color = if (upHighlight) activeButtonColor else inactiveButtonColor,
                            topLeft = Offset(btnLeft, bodyTop + 10.dp.toPx()),
                            size = Size(btnW, btnH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )

                        drawRoundRect(
                            color = if (downHighlight) activeButtonColor else inactiveButtonColor,
                            topLeft = Offset(btnLeft, bodyTop + 26.dp.toPx()),
                            size = Size(btnW, btnH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                steps.forEachIndexed { index, (title, subtitle, done) ->
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = steps.size),
                        colors = ListItemDefaults.colors(
                            containerColor = if (done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
                        ),
                        trailingContent = {
                            Text(
                                text = if (done) "✓" else "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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