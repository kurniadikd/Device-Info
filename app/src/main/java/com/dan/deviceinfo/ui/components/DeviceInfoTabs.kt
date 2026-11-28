@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.dan.deviceinfo.R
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

@Composable
fun DeviceInfoTabs(modifier: Modifier = Modifier) {
    val tabs = DeviceInfoTab.entries
    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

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
            val currentTab = tabs[page]
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(currentTab.titleRes),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}