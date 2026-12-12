@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.screen.tests

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.provider.Settings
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
import androidx.core.location.GnssStatusCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol
import java.util.Locale

@Composable
fun GpsTestScreen(
    onBack: () -> Unit,
    onFail: () -> Unit,
    onPass: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val locationManager = remember { context.getSystemService(LocationManager::class.java) }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    var isGpsEnabled by remember(locationManager) {
        mutableStateOf(locationManager != null && LocationManagerCompat.isLocationEnabled(locationManager))
    }

    DisposableEffect(context, lifecycleOwner, locationManager) {
        val providerReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                isGpsEnabled = locationManager != null &&
                    LocationManagerCompat.isLocationEnabled(locationManager)
            }
        }
        ContextCompat.registerReceiver(
            context,
            providerReceiver,
            IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isGpsEnabled = locationManager != null &&
                    LocationManagerCompat.isLocationEnabled(locationManager)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            context.unregisterReceiver(providerReceiver)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var satellitesTotal by remember { mutableIntStateOf(0) }
    var satellitesUsed by remember { mutableIntStateOf(0) }
    var lastLocation by remember { mutableStateOf<Location?>(null) }

    DisposableEffect(locationManager, hasPermission, isGpsEnabled) {
        if (locationManager == null || !hasPermission || !isGpsEnabled) {
            return@DisposableEffect onDispose {}
        }

        val executor = ContextCompat.getMainExecutor(context)
        val gnssCallback = object : GnssStatusCompat.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatusCompat) {
                satellitesTotal = status.satelliteCount
                var used = 0
                for (i in 0 until status.satelliteCount) {
                    if (status.usedInFix(i)) used++
                }
                satellitesUsed = used
            }
        }
        val locationListener = LocationListenerCompat { location ->
            lastLocation = location
        }

        val registered = if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            LocationManagerCompat.registerGnssStatusCallback(locationManager, executor, gnssCallback)
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                val request = LocationRequestCompat.Builder(1000L)
                    .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
                    .setMinUpdateDistanceMeters(0f)
                    .build()
                LocationManagerCompat.requestLocationUpdates(
                    locationManager,
                    LocationManager.GPS_PROVIDER,
                    request,
                    executor,
                    locationListener
                )
            }
            true
        } else {
            false
        }

        onDispose {
            if (registered) {
                LocationManagerCompat.unregisterGnssStatusCallback(locationManager, gnssCallback)
                LocationManagerCompat.removeUpdates(locationManager, locationListener)
            }
        }
    }

    val hasSignal = satellitesTotal > 0 || lastLocation != null
    val loc = lastLocation
    val rows = listOf(
        Triple(context.getString(R.string.gps_row_satellite), context.getString(R.string.gps_row_satellite_count, satellitesTotal), satellitesTotal > 0),
        Triple(context.getString(R.string.gps_row_fix), context.getString(R.string.gps_row_fix_count, satellitesUsed), satellitesUsed > 0),
        Triple(
            context.getString(R.string.gps_row_coords),
            loc?.let {
                String.format(Locale.US, context.getString(R.string.gps_coords_format), it.latitude, it.longitude, it.accuracy)
            } ?: context.getString(R.string.gps_searching_coords),
            loc != null
        )
    )

    TestDetailScaffold(
        title = stringResource(R.string.test_title_gps),
        isPassEnabled = hasSignal,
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
            when {
                !hasPermission -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = MaterialShapes.Circle.toShape(),
                        modifier = Modifier.size(112.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            MaterialSymbol.Outlined.Rounded(
                                icon = "satellite_alt",
                                size = 48.dp,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.gps_permission_needed),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.gps_grant_button))
                    }
                }

                !isGpsEnabled -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialShapes.Circle.toShape(),
                        modifier = Modifier.size(112.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            MaterialSymbol.Outlined.Rounded(
                                icon = "location_off",
                                size = 48.dp,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.gps_disabled),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.gps_enable_button))
                    }
                }

                else -> {
                    if (hasSignal) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialShapes.Circle.toShape(),
                            modifier = Modifier.size(112.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                MaterialSymbol.Outlined.Rounded(
                                    icon = "satellite_alt",
                                    size = 48.dp,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else {
                        ContainedLoadingIndicator(modifier = Modifier.size(88.dp))
                    }

                    Text(
                        text = if (loc != null) stringResource(R.string.gps_locked) else stringResource(R.string.gps_scanning),
                        style = MaterialTheme.typography.titleLarge,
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
                }
            }
        }
    }
}