@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.deviceinfo.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dan.deviceinfo.R
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.coroutines.launch

data class MenuSubSheet(
    val title: String,
    val subtitle: String? = null,
    val items: List<MenuItem>
)

/**
 * Satu item pada [MenuBottomSheet].
 * Jika [subMenu] diisi, mengklik item akan mengubah tampilan sheet menjadi submenu tersebut.
 * Jika [subMenu] null, [onClick] dipanggil setelah sheet tertutup dengan animasi mulus.
 */
data class MenuItem(
    val label: String,
    val icon: String,
    val supportingText: String? = null,
    val subMenu: MenuSubSheet? = null,
    val onClick: () -> Unit = {}
)

/**
 * Bottom sheet menu aplikasi dengan desain Material 3 Expressive (SegmentedListItem, haptic feedback).
 */
@Composable
fun MenuBottomSheet(
    title: String = stringResource(R.string.menu_title),
    items: List<MenuItem>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val motionScheme = MaterialTheme.motionScheme
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var isDismissing by remember { mutableStateOf(false) }
    var activeSubMenu by remember { mutableStateOf<MenuSubSheet?>(null) }

    fun dismissWithAnimation(afterDismiss: (() -> Unit)? = null) {
        if (isDismissing) return
        isDismissing = true
        coroutineScope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                currentOnDismiss()
                afterDismiss?.invoke()
            } else {
                isDismissing = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        BackHandler(enabled = activeSubMenu != null && !isDismissing) {
            activeSubMenu = null
        }

        AnimatedContent(
            targetState = activeSubMenu,
            transitionSpec = {
                val forward = targetState != null
                val slideIn = slideInHorizontally(motionScheme.defaultSpatialSpec()) { w ->
                    if (forward) w else -w
                }
                val slideOut = slideOutHorizontally(motionScheme.defaultSpatialSpec()) { w ->
                    if (forward) -w else w
                }
                (slideIn + fadeIn(motionScheme.defaultEffectsSpec())) togetherWith
                    (slideOut + fadeOut(motionScheme.fastEffectsSpec()))
            },
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = motionScheme.defaultSpatialSpec()),
            label = "menu_sheet_step"
        ) { currentSubMenu ->
            val displayItems = currentSubMenu?.items ?: items

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                if (currentSubMenu == null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 16.dp, start = 4.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                activeSubMenu = null
                            },
                            enabled = !isDismissing
                        ) {
                            MaterialSymbol.Outlined.Rounded(
                                icon = "arrow_back",
                                size = 22.dp
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = currentSubMenu.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            currentSubMenu.subtitle?.let { sub ->
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
                ) {
                    displayItems.forEachIndexed { index, item ->
                        SegmentedListItem(
                            selected = false,
                            onClick = {
                                if (isDismissing) return@SegmentedListItem
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val sub = item.subMenu
                                if (sub != null) {
                                    activeSubMenu = sub
                                } else {
                                    dismissWithAnimation {
                                        item.onClick()
                                    }
                                }
                            },
                            enabled = !isDismissing,
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = displayItems.size
                            ),
                            colors = ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            leadingContent = {
                                MaterialSymbol.Outlined.Rounded(
                                    icon = item.icon,
                                    size = 24.dp
                                )
                            },
                            supportingContent = item.supportingText?.let { sub ->
                                {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            trailingContent = if (item.subMenu != null || currentSubMenu != null) {
                                {
                                    MaterialSymbol.Outlined.Rounded(
                                        icon = "chevron_right",
                                        size = 20.dp,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
