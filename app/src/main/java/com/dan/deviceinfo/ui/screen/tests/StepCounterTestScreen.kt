@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol

@Composable
fun StepCounterTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }

    var hasPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasPermission) {
            permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }

    var totalBootSteps by remember { mutableIntStateOf(0) }
    var sessionSteps by remember { mutableIntStateOf(0) }

    DisposableEffect(sensorManager, hasPermission) {
        if (!hasPermission) return@DisposableEffect onDispose {}

        val stepCounter = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val stepDetector = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        var initialBoot: Int? = null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_STEP_COUNTER -> {
                        val value = event.values[0].toInt()
                        totalBootSteps = value
                        if (initialBoot == null) initialBoot = value
                        val diff = value - (initialBoot ?: value)
                        if (diff > sessionSteps) sessionSteps = diff
                    }

                    Sensor.TYPE_STEP_DETECTOR -> {
                        sessionSteps += 1
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (stepCounter != null) {
            sensorManager.registerListener(listener, stepCounter, SensorManager.SENSOR_DELAY_UI)
        }
        if (stepDetector != null) {
            sensorManager.registerListener(listener, stepDetector, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    val targetSteps = 5
    val progress = (sessionSteps / targetSteps.toFloat()).coerceIn(0f, 1f)
    val passed = hasPermission && sessionSteps > 0

    val rows = listOf(
        Triple(stringResource(R.string.step_permission_row), if (hasPermission) stringResource(R.string.step_permission_granted) else stringResource(R.string.step_permission_waiting), hasPermission),
        Triple(stringResource(R.string.step_walk_row), stringResource(R.string.step_session_count, sessionSteps), sessionSteps > 0)
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_step_counter),
        isPassEnabled = passed,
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
                    progress = { progress },
                    modifier = Modifier.size(120.dp)
                )
                Surface(
                    color = if (passed) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    shape = MaterialShapes.Circle.toShape(),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MaterialSymbol.Outlined.Rounded(
                            icon = if (passed) "check" else "directions_walk",
                            size = 34.dp,
                            tint = if (passed) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.step_count_label, sessionSteps),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(top = 14.dp)
            )

            if (totalBootSteps > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = CircleShape,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.step_total_boot, totalBootSteps),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Text(
                    text = stringResource(R.string.step_permission_needed),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(stringResource(R.string.step_grant_button))
                }
            } else {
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
            }
        }
    }
}