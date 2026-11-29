@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.vicart.compose.material.symbols.MaterialSymbol

private const val GRID_COLS = 10
private const val GRID_ROWS = 20

@Composable
fun TouchscreenTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val totalCells = GRID_COLS * GRID_ROWS
    var touchedCells by remember { mutableStateOf(emptySet<Int>()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    // Tekan tombol back sistem langsung menandai gagal
    BackHandler { onFail() }

    val filledColor = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    fun markAt(offset: Offset) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val cellW = canvasSize.width.toFloat() / GRID_COLS
        val cellH = canvasSize.height.toFloat() / GRID_ROWS
        val col = (offset.x / cellW).toInt().coerceIn(0, GRID_COLS - 1)
        val row = (offset.y / cellH).toInt().coerceIn(0, GRID_ROWS - 1)
        val index = row * GRID_COLS + col
        if (index !in touchedCells) {
            val newSet = touchedCells + index
            touchedCells = newSet
            // Jika seluruh layar 100% tersentuh tanpa ada area mati, otomatis Lulus
            if (newSet.size >= totalCells) {
                onPass()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        canvasSize = size
                        markAt(offset)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            canvasSize = size
                            markAt(offset)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            markAt(change.position)
                        }
                    )
                }
        ) {
            canvasSize = IntSize(size.width.toInt(), size.height.toInt())
            val cellW = size.width / GRID_COLS
            val cellH = size.height / GRID_ROWS

            for (r in 0 until GRID_ROWS) {
                for (c in 0 until GRID_COLS) {
                    val idx = r * GRID_COLS + c
                    val topLeft = Offset(c * cellW, r * cellH)
                    val rectSize = Size(cellW, cellH)

                    if (idx in touchedCells) {
                        drawRect(
                            color = filledColor,
                            topLeft = topLeft,
                            size = rectSize
                        )
                    }
                    drawRect(
                        color = borderColor,
                        topLeft = topLeft,
                        size = rectSize,
                        style = Stroke(width = 1f)
                    )
                }
            }
        }

        // Tombol silang kecil transparan di pojok atas jika user ingin membatalkan/gagal
        FilledTonalIconButton(
            onClick = onFail,
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .statusBarsPadding()
                .padding(12.dp)
                .size(40.dp)
                .align(Alignment.TopEnd)
        ) {
            MaterialSymbol.Outlined.Rounded(
                icon = "close",
                size = 20.dp
            )
        }
    }
}