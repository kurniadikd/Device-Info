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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.dan.deviceinfo.R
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
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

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
            when (val currentTab = tabs[page]) {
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

internal data class SegmentedEntry(
    val title: String,
    val supporting: String? = null,
    val trailing: String? = null,
    val copyText: String = listOfNotNull(supporting, trailing).joinToString(" • ").ifEmpty { title },
    val isHighlighted: Boolean = false,
    val onClick: (() -> Unit)? = null
)

internal fun LazyListScope.collapsibleSegmentedSection(
    context: Context,
    title: String,
    items: List<SegmentedEntry>,
    initiallyExpanded: Boolean = true
) {
    if (items.isEmpty()) return

    item(key = "collapsible_section_$title") {
        var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
        val totalCount = 1 + if (expanded) items.size else 0

        Column(
            modifier = Modifier
                .padding(bottom = ListItemDefaults.SegmentedGap)
                .semantics {
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                },
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            SegmentedListItem(
                onClick = { expanded = !expanded },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = totalCount),
                colors = ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    headlineColor = MaterialTheme.colorScheme.primary
                ),
                trailingContent = {
                    Text(
                        text = if (expanded) "−" else "+ ${items.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                content = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            )

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec())
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    items.forEachIndexed { index, entry ->
                        val colors = if (entry.isHighlighted) {
                            ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                headlineColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                supportingColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            )
                        }

                        SegmentedListItem(
                            onClick = entry.onClick ?: {},
                            onLongClick = { copyTextToClipboard(context, entry.title, entry.copyText) },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index + 1,
                                count = totalCount
                            ),
                            colors = colors,
                            supportingContent = entry.supporting?.let { { Text(it) } },
                            trailingContent = entry.trailing?.let {
                                {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            content = { Text(entry.title) }
                        )
                    }
                }
            }
        }
    }
}

internal fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
}