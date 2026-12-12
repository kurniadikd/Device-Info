@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R

private enum class DisplayPattern(
    @androidx.annotation.StringRes val titleRes: Int,
    @androidx.annotation.StringRes val subtitleRes: Int
) {
    SOLID_COLORS(R.string.disp_pattern_solid, R.string.disp_pattern_solid_sub),
    GRADIENT(R.string.disp_pattern_gradient, R.string.disp_pattern_gradient_sub),
    GRID(R.string.disp_pattern_grid, R.string.disp_pattern_grid_sub),
    GRAY(R.string.disp_pattern_gray, R.string.disp_pattern_gray_sub),
    CHECKERBOARD(R.string.disp_pattern_checker, R.string.disp_pattern_checker_sub),
    BURN_IN(R.string.disp_pattern_burnin, R.string.disp_pattern_burnin_sub)
}

private val SolidTestColors = listOf(
    Color.Black,
    Color.White,
    Color.Red,
    Color.Green,
    Color.Blue
)

@Composable
fun DisplayTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    var activePattern by remember { mutableStateOf<DisplayPattern?>(null) }
    var solidColorIndex by remember { mutableIntStateOf(0) }
    val checkedPatterns = remember { mutableStateMapOf<DisplayPattern, Boolean>() }

    val prompt = if (checkedPatterns.isEmpty()) {
        stringResource(R.string.disp_prompt_pick)
    } else {
        stringResource(R.string.disp_prompt_verify)
    }

    TestDetailScaffold(
        title = stringResource(R.string.test_title_display),
        promptText = prompt,
        isPassEnabled = checkedPatterns.isNotEmpty(),
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(DisplayPattern.entries, key = { it.name }) { pattern ->
                val isChecked = checkedPatterns[pattern] == true
                ElevatedCard(
                    onClick = {
                        solidColorIndex = 0
                        activePattern = pattern
                    },
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = if (isChecked) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DisplayPatternCanvas(
                            pattern = pattern,
                            solidColorIndex = 0,
                            isPreview = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Text(
                            text = if (isChecked) {
                                "${stringResource(pattern.titleRes)} ✓"
                            } else {
                                stringResource(pattern.titleRes)
                            },
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(pattern.subtitleRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    activePattern?.let { pattern ->
        BackHandler { activePattern = null }
        val interactionSource = remember { MutableInteractionSource() }
        val hintText = if (pattern == DisplayPattern.SOLID_COLORS) {
            stringResource(R.string.disp_hint_progress, solidColorIndex + 1, SolidTestColors.size)
        } else {
            stringResource(R.string.disp_hint_done)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    if (pattern == DisplayPattern.SOLID_COLORS && solidColorIndex < SolidTestColors.lastIndex) {
                        solidColorIndex++
                    } else {
                        checkedPatterns[pattern] = true
                        activePattern = null
                    }
                }
        ) {
            DisplayPatternCanvas(
                pattern = pattern,
                solidColorIndex = solidColorIndex,
                isPreview = false,
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun DisplayPatternCanvas(
    pattern: DisplayPattern,
    solidColorIndex: Int,
    isPreview: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        when (pattern) {
            DisplayPattern.SOLID_COLORS -> {
                if (isPreview) {
                    val stripeWidth = size.width / SolidTestColors.size
                    SolidTestColors.forEachIndexed { index, color ->
                        drawRect(
                            color = color,
                            topLeft = Offset(index * stripeWidth, 0f),
                            size = Size(stripeWidth + 1f, size.height)
                        )
                    }
                } else {
                    drawRect(color = SolidTestColors[solidColorIndex])
                }
            }

            DisplayPattern.GRADIENT -> {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.Black, Color.White))
                )
            }

            DisplayPattern.GRID -> {
                drawRect(color = Color.White)
                val step = if (isPreview) 24f else 64f
                var x = step
                while (x < size.width) {
                    drawLine(
                        color = Color.LightGray,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2f
                    )
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = Color.LightGray,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2f
                    )
                    y += step
                }
            }

            DisplayPattern.GRAY -> {
                drawRect(color = Color(0xFF808080))
            }

            DisplayPattern.CHECKERBOARD -> {
                drawRect(color = Color.White)
                val cell = if (isPreview) 8f else 16f
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        if ((r + c) % 2 == 0) {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                }
            }

            DisplayPattern.BURN_IN -> {
                drawRect(color = Color(0xFF3A3A3A))
            }
        }
    }
}