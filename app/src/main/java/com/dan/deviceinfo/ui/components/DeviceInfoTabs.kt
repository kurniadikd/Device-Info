@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.deviceinfo.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdManager
import com.dan.deviceinfo.ads.AdUnitIds
import com.dan.deviceinfo.ui.screen.AppsScreen
import com.dan.deviceinfo.ui.screen.BatteryScreen
import com.dan.deviceinfo.ui.screen.CameraScreen
import com.dan.deviceinfo.ui.screen.CodecScreen
import com.dan.deviceinfo.ui.screen.ConnectivityScreen
import com.dan.deviceinfo.ui.screen.CpuScreen
import com.dan.deviceinfo.ui.screen.DashboardScreen
import com.dan.deviceinfo.ui.screen.DeviceScreen
import com.dan.deviceinfo.ui.screen.DisplayScreen
import com.dan.deviceinfo.ui.screen.MemoryScreen
import com.dan.deviceinfo.ui.screen.NetworkScreen
import com.dan.deviceinfo.ui.screen.SensorsScreen
import com.dan.deviceinfo.ui.screen.SystemScreen
import com.dan.deviceinfo.ui.screen.TestsScreen
import com.dan.deviceinfo.ui.screen.ThermalScreen
import kotlinx.coroutines.launch

enum class DeviceInfoTab(@StringRes val titleRes: Int) {
    DASHBOARD(R.string.tab_dashboard),
    DEVICE(R.string.tab_device),
    SYSTEM(R.string.tab_system),
    CPU(R.string.tab_cpu),
    BATTERY(R.string.tab_battery),
    NETWORK(R.string.tab_network),
    CONNECTIVITY(R.string.tab_connectivity),
    DISPLAY(R.string.tab_display),
    MEMORY(R.string.tab_memory),
    CAMERA(R.string.tab_camera),
    CODEC(R.string.tab_codec),
    THERMAL(R.string.tab_thermal),
    SENSORS(R.string.tab_sensors),
    APPS(R.string.tab_apps),
    TESTS(R.string.tab_tests)
}

private fun DeviceInfoTab.nativeAdUnitId(): String = when (this) {
    DeviceInfoTab.DASHBOARD -> AdUnitIds.DASHBOARD
    DeviceInfoTab.DEVICE -> AdUnitIds.DEVICE
    DeviceInfoTab.SYSTEM -> AdUnitIds.SYSTEM
    DeviceInfoTab.CPU -> AdUnitIds.CPU
    DeviceInfoTab.BATTERY -> AdUnitIds.BATTERY
    DeviceInfoTab.NETWORK -> AdUnitIds.NETWORK
    DeviceInfoTab.CONNECTIVITY -> AdUnitIds.CONNECTIVITY
    DeviceInfoTab.DISPLAY -> AdUnitIds.DISPLAY
    DeviceInfoTab.MEMORY -> AdUnitIds.MEMORY
    DeviceInfoTab.CAMERA -> AdUnitIds.CAMERA
    DeviceInfoTab.CODEC -> AdUnitIds.CODEC
    DeviceInfoTab.THERMAL -> AdUnitIds.THERMAL
    DeviceInfoTab.SENSORS -> AdUnitIds.SENSORS
    DeviceInfoTab.APPS -> AdUnitIds.APPS
    DeviceInfoTab.TESTS -> AdUnitIds.TESTS
}

@Composable
fun DeviceInfoTabs(modifier: Modifier = Modifier) {
    val tabs = DeviceInfoTab.entries
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        val indicesToLoad = listOf(
            pagerState.currentPage,
            pagerState.currentPage + 1,
            pagerState.currentPage - 1
        ).filter { it in tabs.indices }
        indicesToLoad.forEach { idx ->
            val unitId = tabs[idx].nativeAdUnitId()
            AdManager.ensureNativeAdLoaded(slotKey = unitId, prodUnitId = unitId)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(
            selectedTabIndex = pagerState.currentPage,
            modifier = Modifier.fillMaxWidth()
        ) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                    text = {
                        Text(
                            text = stringResource(tab.titleRes),
                            maxLines = 1
                        )
                    },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            when (tabs[page]) {
                DeviceInfoTab.DASHBOARD -> {
                    DashboardScreen(
                        onNavigateToTab = { targetTab ->
                            scope.launch { pagerState.animateScrollToPage(targetTab.ordinal) }
                        }
                    )
                }

                DeviceInfoTab.DEVICE -> {
                    DeviceScreen()
                }

                DeviceInfoTab.SYSTEM -> {
                    SystemScreen()
                }

                DeviceInfoTab.CPU -> {
                    CpuScreen()
                }

                DeviceInfoTab.BATTERY -> {
                    BatteryScreen()
                }

                DeviceInfoTab.NETWORK -> {
                    NetworkScreen()
                }

                DeviceInfoTab.CONNECTIVITY -> {
                    ConnectivityScreen()
                }

                DeviceInfoTab.DISPLAY -> {
                    DisplayScreen()
                }

                DeviceInfoTab.MEMORY -> {
                    MemoryScreen()
                }

                DeviceInfoTab.CAMERA -> {
                    CameraScreen()
                }

                DeviceInfoTab.CODEC -> {
                    CodecScreen()
                }

                DeviceInfoTab.THERMAL -> {
                    ThermalScreen()
                }

                DeviceInfoTab.SENSORS -> {
                    SensorsScreen()
                }

                DeviceInfoTab.APPS -> {
                    AppsScreen()
                }

                DeviceInfoTab.TESTS -> {
                    TestsScreen()
                }
            }
        }
    }
}