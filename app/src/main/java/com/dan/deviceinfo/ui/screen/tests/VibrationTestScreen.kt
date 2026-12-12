@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol

private enum class VibrationMode(@androidx.annotation.StringRes val labelRes: Int) {
    PULSE(R.string.vib_mode_pulse),
    STEADY(R.string.vib_mode_steady)
}

@Composable
fun VibrationTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
    }
    val hasVibrator = remember(vibrator) { vibrator?.hasVibrator() == true }

    var isVibrating by remember { mutableStateOf(hasVibrator) }
    var mode by remember { mutableStateOf(VibrationMode.PULSE) }

    LaunchedEffect(hasVibrator, isVibrating, mode) {
        if (!hasVibrator) return@LaunchedEffect
        if (isVibrating) {
            val pattern = when (mode) {
                VibrationMode.PULSE -> longArrayOf(0L, 350L, 250L)
                VibrationMode.STEADY -> longArrayOf(0L, 1000L)
            }
            runCatching {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            }
        } else {
            runCatching { vibrator?.cancel() }
        }
    }

    DisposableEffect(vibrator) {
        onDispose {
            runCatching { vibrator?.cancel() }
        }
    }

    TestDetailScaffold(
        title = stringResource(R.string.test_title_vibration),
        promptText = if (hasVibrator) {
            "Apakah Anda merasakan telepon bergetar?"
        } else {
            "Perangkat ini tidak memiliki motor getar."
        },
        isPassEnabled = hasVibrator,
        onBack = onBack,
        onFail = onFail,
        onPass = onPass
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = if (isVibrating) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = MaterialShapes.Circle.toShape(),
                modifier = Modifier
                    .size(136.dp)
                    .clickable(enabled = hasVibrator) {
                        isVibrating = !isVibrating
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MaterialSymbol.Outlined.Rounded(
                        icon = "vibration",
                        size = 56.dp,
                        tint = if (isVibrating) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Text(
                text = when {
                    !hasVibrator -> stringResource(R.string.vib_unavailable)
                    isVibrating -> stringResource(R.string.vib_active)
                    else -> stringResource(R.string.vib_stopped)
                },
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 24.dp)
            )

            Text(
                text = stringResource(R.string.vib_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )

            Row(
                modifier = Modifier.padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                VibrationMode.entries.forEachIndexed { index, option ->
                    ToggleButton(
                        checked = mode == option,
                        onCheckedChange = {
                            mode = option
                            if (hasVibrator) isVibrating = true
                        },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            VibrationMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier.semantics { role = Role.RadioButton }
                    ) {
                        Text(context.getString(option.labelRes), maxLines = 1)
                    }
                }
            }
        }
    }
}