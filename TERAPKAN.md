Berikut adalah kumpulan **patch siap pakai** (unified diff) untuk seluruh file yang perlu diperbarui sesuai permintaan Anda:
1. **`AppDetailBottomSheet.kt`**: Menghapus tombol menu overflow (`⋮`) pada `ButtonGroup` dan menampilkan semua tombol langsung menggunakan `FlowRow` dengan warna token solid M3, mengganti `rememberModalBottomSheetState` (deprecated) ke `rememberBottomSheetState`, serta `Uri.parse` ke `toUri()`.
2. **Seluruh daftar `SegmentedListItem`**: Dikembalikan ke default (**tidak collapsible**) di semua layar.
3. **Warna solid 100% token resmi**: Menghapus semua `.copy(alpha = ...)` serta warna hardcoded UI (`Color.Black`/`Color.White`/`Color.LightGray`/`Color(0x...)`) dan menggantinya ke token `MaterialTheme.colorScheme.*`.
4. **Bebas API deprecated & bug native (`targetSdk = 37`)**: Mengganti `SingleChoiceSegmentedButtonRow`/`SegmentedButton` (deprecated) ke Connected Button Group (`Row` + `ToggleButton`), `Vibrator` ke `VibratorManager` (API 31+), menambahkan `ContextCompat.RECEIVER_EXPORTED` pada `registerReceiver`, menambahkan `mediaDrm.release()`, serta `Handler(Looper.getMainLooper())` pada `ConnectivityManager`.

---

### 1. `AppDetailBottomSheet.kt`
```diff
--- a/com/dan/deviceinfo/ui/components/AppDetailBottomSheet.kt
+++ b/com/dan/deviceinfo/ui/components/AppDetailBottomSheet.kt
@@ -16,24 +16,20 @@
 import android.widget.Toast
 import androidx.activity.compose.rememberLauncherForActivityResult
 import androidx.activity.result.contract.ActivityResultContracts
 import androidx.compose.foundation.Image
-import androidx.compose.foundation.interaction.MutableInteractionSource
 import androidx.compose.foundation.layout.Arrangement
 import androidx.compose.foundation.layout.Box
 import androidx.compose.foundation.layout.Column
+import androidx.compose.foundation.layout.ExperimentalLayoutApi
+import androidx.compose.foundation.layout.FlowRow
 import androidx.compose.foundation.layout.PaddingValues
 import androidx.compose.foundation.layout.Row
 import androidx.compose.foundation.layout.Spacer
-import androidx.compose.foundation.layout.calculateEndPadding
 import androidx.compose.foundation.layout.fillMaxHeight
 import androidx.compose.foundation.layout.fillMaxSize
 import androidx.compose.foundation.layout.fillMaxWidth
 import androidx.compose.foundation.layout.height
 import androidx.compose.foundation.layout.heightIn
 import androidx.compose.foundation.layout.padding
 import androidx.compose.foundation.layout.size
 import androidx.compose.foundation.lazy.LazyColumn
 import androidx.compose.foundation.lazy.LazyListScope
 import androidx.compose.foundation.lazy.itemsIndexed
 import androidx.compose.foundation.pager.HorizontalPager
 import androidx.compose.foundation.pager.rememberPagerState
 import androidx.compose.material3.AlertDialog
 import androidx.compose.material3.Badge
 import androidx.compose.material3.BottomSheetDefaults
 import androidx.compose.material3.ButtonDefaults
-import androidx.compose.material3.ButtonGroup
-import androidx.compose.material3.ButtonGroupDefaults
 import androidx.compose.material3.CircularWavyProgressIndicator
-import androidx.compose.material3.DropdownMenuItem
 import androidx.compose.material3.FilledTonalButton
 import androidx.compose.material3.ListItemDefaults
 import androidx.compose.material3.MaterialTheme
 import androidx.compose.material3.ModalBottomSheet
 import androidx.compose.material3.PrimaryScrollableTabRow
 import androidx.compose.material3.SegmentedListItem
+import androidx.compose.material3.SheetValue
 import androidx.compose.material3.Tab
 import androidx.compose.material3.Text
 import androidx.compose.material3.TextButton
-import androidx.compose.material3.rememberModalBottomSheetState
+import androidx.compose.material3.rememberBottomSheetState
 import androidx.compose.runtime.Composable
 import androidx.compose.runtime.LaunchedEffect
 import androidx.compose.runtime.getValue
 import androidx.compose.runtime.mutableStateOf
 import androidx.compose.runtime.produceState
 import androidx.compose.runtime.remember
 import androidx.compose.runtime.rememberCoroutineScope
 import androidx.compose.runtime.setValue
 import androidx.compose.ui.Alignment
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.graphics.ImageBitmap
 import androidx.compose.ui.graphics.asImageBitmap
 import androidx.compose.ui.platform.LocalContext
-import androidx.compose.ui.platform.LocalLayoutDirection
 import androidx.compose.ui.text.font.FontWeight
-import androidx.compose.ui.text.style.TextOverflow
 import androidx.compose.ui.unit.dp
 import androidx.core.graphics.drawable.toBitmap
+import androidx.core.net.toUri
 import com.dan.deviceinfo.ui.screen.InstalledAppEntry
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 import kotlinx.coroutines.Dispatchers
@@ -94,10 +90,11 @@
 @Composable
 fun AppDetailBottomSheet(
     app: InstalledAppEntry,
     onDismiss: () -> Unit,
     modifier: Modifier = Modifier
 ) {
     val context = LocalContext.current
     val coroutineScope = rememberCoroutineScope()
-    val layoutDirection = LocalLayoutDirection.current
-    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
+    val sheetState = rememberBottomSheetState(
+        initialValue = SheetValue.Hidden,
+        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
+    )
@@ -234,47 +231,37 @@
             }
 
-            // 2. BUTTON GROUP STANDAR NATIVE M3 EXPRESSIVE
-            val buttonPadding = ButtonDefaults.ExtraSmallContentPadding
-            ButtonGroup(
-                overflowIndicator = { menuState ->
-                    ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
-                },
-                horizontalArrangement = ButtonGroupDefaults.HorizontalArrangement,
-                expandedRatio = ButtonGroupDefaults.ExpandedRatio,
-                verticalAlignment = Alignment.CenterVertically,
+            // 2. SEMUA TOMBOL AKSI DITAMPILKAN LANGSUNG TANPA MENU OVERFLOW
+            @OptIn(ExperimentalLayoutApi::class)
+            FlowRow(
                 modifier = Modifier
                     .fillMaxWidth()
-                    .padding(horizontal = 16.dp, vertical = 4.dp)
+                    .padding(horizontal = 16.dp, vertical = 4.dp),
+                horizontalArrangement = Arrangement.spacedBy(8.dp),
+                verticalArrangement = Arrangement.spacedBy(8.dp)
             ) {
                 actions.forEach { action ->
-                    val interactionSource = MutableInteractionSource()
-
-                    customItem(
-                        buttonGroupContent = {
-                            FilledTonalButton(
-                                onClick = action.onClick,
-                                enabled = action.enabled,
-                                shapes = ButtonDefaults.shapes(),
-                                contentPadding = buttonPadding,
-                                interactionSource = interactionSource,
-                                modifier = Modifier
-                                    .heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
-                                    .animateWidth(
-                                        interactionSource = interactionSource,
-                                        compressionLimit = buttonPadding.calculateEndPadding(layoutDirection)
-                                    )
-                            ) {
-                                Text(
-                                    text = action.label,
-                                    style = MaterialTheme.typography.labelMedium,
-                                    softWrap = false,
-                                    maxLines = 1,
-                                    overflow = TextOverflow.Visible
-                                )
-                            }
-                        },
-                        menuContent = { menuState ->
-                            DropdownMenuItem(
-                                text = { Text(action.label) },
-                                enabled = action.enabled,
-                                onClick = {
-                                    menuState.dismiss()
-                                    action.onClick()
-                                },
-                                interactionSource = interactionSource
-                            )
-                        }
-                    )
+                    val colors = when {
+                        action.isDestructive -> ButtonDefaults.filledTonalButtonColors(
+                            containerColor = MaterialTheme.colorScheme.errorContainer,
+                            contentColor = MaterialTheme.colorScheme.onErrorContainer
+                        )
+                        action.isBlocked -> ButtonDefaults.filledTonalButtonColors(
+                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
+                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
+                        )
+                        else -> ButtonDefaults.filledTonalButtonColors()
+                    }
+
+                    FilledTonalButton(
+                        onClick = action.onClick,
+                        enabled = action.enabled,
+                        shapes = ButtonDefaults.shapes(),
+                        colors = colors,
+                        contentPadding = ButtonDefaults.ExtraSmallContentPadding,
+                        modifier = Modifier.heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
+                    ) {
+                        Text(
+                            text = action.label,
+                            style = MaterialTheme.typography.labelMedium,
+                            softWrap = false,
+                            maxLines = 1
+                        )
+                    }
                 }
             }
@@ -409,16 +396,42 @@
 private fun LazyListScope.appDetailSection(
     context: Context,
     title: String,
     items: List<AppDetailItem>
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map {
-            SegmentedEntry(
-                title = it.label,
-                supporting = it.value,
-                trailing = it.trailing,
-                copyText = it.value
+    if (items.isEmpty()) return
+
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.SegmentedGap,
+                    bottom = ListItemDefaults.SegmentedGap
+                )
             )
-        }
-    )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { copyToClipboard(context, item.label, item.value) },
+            onLongClick = { copyToClipboard(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            trailingContent = item.trailing?.let {
+                {
+                    Text(
+                        text = it,
+                        style = MaterialTheme.typography.labelLarge,
+                        color = MaterialTheme.colorScheme.onSurfaceVariant
+                    )
+                }
+            },
+            content = { Text(item.label) }
+        )
+    }
+
+    item(key = "spacer_$title") {
+        Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+    }
 }
@@ -607,9 +620,9 @@
 private fun openPlayStore(context: Context, packageName: String) {
     try {
-        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
+        context.startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()))
     } catch (_: ActivityNotFoundException) {
         context.startActivity(
-            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
+            Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$packageName".toUri())
         )
     }
 }
```

---

### 2. `DeviceInfoTabs.kt`
```diff
--- a/com/dan/deviceinfo/ui/navigation/DeviceInfoTabs.kt
+++ b/com/dan/deviceinfo/ui/navigation/DeviceInfoTabs.kt
@@ -7,10 +7,8 @@
 package com.dan.deviceinfo.ui.navigation
 
 import androidx.annotation.StringRes
-import androidx.compose.foundation.layout.Box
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
-import androidx.compose.ui.Alignment
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.res.stringResource
 import com.dan.deviceinfo.R
@@ -30,22 +28,6 @@
 import com.dan.deviceinfo.ui.screen.TestsScreen
 import com.dan.deviceinfo.ui.screen.ThermalScreen
 import kotlinx.coroutines.launch
-import android.content.ClipData
-import android.content.ClipboardManager
-import android.content.Context
-import android.widget.Toast
-import androidx.compose.animation.AnimatedVisibility
-import androidx.compose.animation.expandVertically
-import androidx.compose.animation.shrinkVertically
-import androidx.compose.foundation.layout.Arrangement
-import androidx.compose.foundation.layout.padding
-import androidx.compose.foundation.lazy.LazyListScope
-import androidx.compose.material3.ListItemDefaults
-import androidx.compose.material3.SegmentedListItem
-import androidx.compose.runtime.getValue
-import androidx.compose.runtime.mutableStateOf
-import androidx.compose.runtime.saveable.rememberSaveable
-import androidx.compose.runtime.setValue
-import androidx.compose.ui.semantics.semantics
-import androidx.compose.ui.semantics.stateDescription
 
 enum class DeviceInfoTab(@StringRes val titleRes: Int) {
@@ -162,87 +144,3 @@
         }
     }
 }
-
-internal data class SegmentedEntry(
-    val title: String,
-    val supporting: String? = null,
-    val trailing: String? = null,
-    val copyText: String = listOfNotNull(supporting, trailing).joinToString(" • ").ifEmpty { title },
-    val isHighlighted: Boolean = false,
-    val onClick: (() -> Unit)? = null
-)
-
-internal fun LazyListScope.collapsibleSegmentedSection(
-    context: Context,
-    title: String,
-    items: List<SegmentedEntry>,
-    initiallyExpanded: Boolean = true
-) {
-    if (items.isEmpty()) return
-
-    item(key = "collapsible_section_$title") {
-        var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
-        val totalCount = 1 + if (expanded) items.size else 0
-
-        Column(
-            modifier = Modifier
-                .padding(bottom = ListItemDefaults.SegmentedGap)
-                .semantics {
-                    stateDescription = if (expanded) "Expanded" else "Collapsed"
-                },
-            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
-        ) {
-            SegmentedListItem(
-                onClick = { expanded = !expanded },
-                shapes = ListItemDefaults.segmentedShapes(index = 0, count = totalCount),
-                colors = ListItemDefaults.colors(
-                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
-                    headlineColor = MaterialTheme.colorScheme.primary
-                ),
-                trailingContent = {
-                    Text(
-                        text = if (expanded) "−" else "+ ${items.size}",
-                        style = MaterialTheme.typography.labelLarge,
-                        color = MaterialTheme.colorScheme.primary
-                    )
-                },
-                content = {
-                    Text(
-                        text = title,
-                        style = MaterialTheme.typography.titleSmall
-                    )
-                }
-            )
-
-            AnimatedVisibility(
-                visible = expanded,
-                enter = expandVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
-                exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec())
-            ) {
-                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
-                    items.forEachIndexed { index, entry ->
-                        val colors = if (entry.isHighlighted) {
-                            ListItemDefaults.colors(
-                                containerColor = MaterialTheme.colorScheme.primaryContainer,
-                                headlineColor = MaterialTheme.colorScheme.onPrimaryContainer,
-                                supportingColor = MaterialTheme.colorScheme.onPrimaryContainer
-                            )
-                        } else {
-                            ListItemDefaults.colors(
-                                containerColor = MaterialTheme.colorScheme.surfaceContainer
-                            )
-                        }
-
-                        SegmentedListItem(
-                            onClick = entry.onClick ?: {},
-                            onLongClick = { copyTextToClipboard(context, entry.title, entry.copyText) },
-                            shapes = ListItemDefaults.segmentedShapes(
-                                index = index + 1,
-                                count = totalCount
-                            ),
-                            colors = colors,
-                            supportingContent = entry.supporting?.let { { Text(it) } },
-                            trailingContent = entry.trailing?.let {
-                                {
-                                    Text(
-                                        text = it,
-                                        style = MaterialTheme.typography.labelLarge,
-                                        color = MaterialTheme.colorScheme.onSurfaceVariant
-                                    )
-                                }
-                            },
-                            content = { Text(entry.title) }
-                        )
-                    }
-                }
-            }
-        }
-    }
-}
-
-internal fun copyTextToClipboard(context: Context, label: String, text: String) {
-    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
-    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
-    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
-}
```

---

### 3. `LanguagePickerSheet.kt` & `ThemePickerSheet.kt` (Hilangkan Alpha & Non-Token Colors)
```diff
--- a/com/dan/deviceinfo/ui/components/LanguagePickerSheet.kt
+++ b/com/dan/deviceinfo/ui/components/LanguagePickerSheet.kt
@@ -78,12 +78,8 @@
                     shapes = ListItemDefaults.segmentedShapes(index = 0, count = totalOptions),
                     colors = ListItemDefaults.segmentedColors(
-                        containerColor = if (isSystemSelected) {
-                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
-                        } else {
-                            MaterialTheme.colorScheme.surfaceContainer
-                        }
+                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                     ),
                     trailingContent = {
                         if (isSystemSelected) {
@@ -112,12 +108,8 @@
                         shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = totalOptions),
                         colors = ListItemDefaults.segmentedColors(
-                            containerColor = if (isSelected) {
-                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
-                            } else {
-                                MaterialTheme.colorScheme.surfaceContainer
-                            }
+                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                         ),
                         trailingContent = {
                             if (isSelected) {
```

```diff
--- a/com/dan/deviceinfo/ui/components/ThemePickerSheet.kt
+++ b/com/dan/deviceinfo/ui/components/ThemePickerSheet.kt
@@ -43,6 +43,7 @@
 import androidx.compose.foundation.layout.wrapContentHeight
 import androidx.compose.foundation.rememberScrollState
+import androidx.compose.foundation.shape.CircleShape
 import androidx.compose.foundation.shape.RoundedCornerShape
 import androidx.compose.material3.AlertDialog
 import androidx.compose.material3.BottomSheetDefaults
@@ -57,6 +58,7 @@
 import androidx.compose.material3.ModalBottomSheet
 import androidx.compose.material3.SegmentedListItem
 import androidx.compose.material3.SheetValue
+import androidx.compose.material3.Surface
 import androidx.compose.material3.Text
 import androidx.compose.material3.TextButton
 import androidx.compose.material3.rememberBottomSheetState
@@ -162,12 +164,13 @@
         mutableStateOf(!initialIsSystem && matchedPresetHue == null)
     }
 
-    val systemSeedColor = remember(context) {
+    val fallbackSeed = MaterialTheme.colorScheme.primary
+    val systemSeedColor = remember(context, fallbackSeed) {
         if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
             try {
                 androidx.compose.material3.dynamicLightColorScheme(context).primary
-            } catch (_: Exception) { Color(0xFF6750A4) }
-        } else { Color(0xFF6750A4) }
+            } catch (_: Exception) { fallbackSeed }
+        } else { fallbackSeed }
     }
@@ -340,12 +343,14 @@
                     ) {
                         AnimatedContent(targetState = isCustomActive, label = "customCheckTransition") { active ->
                             if (active) {
-                                Box(
-                                    modifier = Modifier
-                                        .fillMaxSize()
-                                        .background(Color.Black.copy(alpha = 0.35f)),
-                                    contentAlignment = Alignment.Center
+                                Surface(
+                                    shape = CircleShape,
+                                    color = MaterialTheme.colorScheme.surface,
+                                    modifier = Modifier.size(28.dp)
                                 ) {
-                                    MaterialSymbol.Outlined.Rounded(icon = "check", size = 22.dp, tint = Color.White)
+                                    Box(contentAlignment = Alignment.Center) {
+                                        MaterialSymbol.Outlined.Rounded(
+                                            icon = "check",
+                                            size = 18.dp,
+                                            tint = MaterialTheme.colorScheme.onSurface
+                                        )
+                                    }
                                 }
                             }
                         }
@@ -355,7 +360,12 @@
                     PRESET_HUES.forEach { (_, presetHue) ->
                         val isPresetActive = !isDefaultColor && !isCustomHueSelected && matchedPresetHue == presetHue
                         val circleColor = remember(presetHue) { hueSwatchColor(presetHue) }
-                        val checkTint = if (circleColor.luminance() > 0.45f) Color.Black else Color.White
+                        val lightTint = if (isDark) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface
+                        val darkTint = if (isDark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
+                        val checkTint = if (circleColor.luminance() > 0.45f) darkTint else lightTint
                         val presetCornerRadius by animateDpAsState(
                             targetValue = if (isPresetActive) 22.dp else 12.dp,
                             animationSpec = motionScheme.defaultSpatialSpec(),
@@ -430,6 +440,9 @@
 ) {
     var tempHue by remember { mutableFloatStateOf(currentHue) }
     val spectrum = remember { hueSpectrum() }
     val previewColor = remember(tempHue) { hueSwatchColor(tempHue) }
+    val ringOutlineColor = MaterialTheme.colorScheme.outlineVariant
+    val knobBorderColor = MaterialTheme.colorScheme.outline
+    val knobCenterColor = MaterialTheme.colorScheme.surface
 
     AlertDialog(
         onDismissRequest = onDismiss,
@@ -478,7 +491,7 @@
                         }
                         drawCircle(
-                            color = Color.LightGray.copy(alpha = 0.5f),
+                            color = ringOutlineColor,
                             radius = ringRadius * 0.48f,
                             center = centerOffset,
                             style = Stroke(width = 1.5.dp.toPx())
@@ -492,8 +505,8 @@
                         val knobX = centerOffset.x + ringRadius * cos(knobAngleRad)
                         val knobY = centerOffset.y + ringRadius * sin(knobAngleRad)
                         val knobCenter = Offset(knobX, knobY)
-                        drawCircle(color = Color.Black.copy(alpha = 0.15f), radius = 12.dp.toPx(), center = knobCenter)
-                        drawCircle(color = Color.White, radius = 10.5.dp.toPx(), center = knobCenter)
+                        drawCircle(color = knobBorderColor, radius = 12.dp.toPx(), center = knobCenter)
+                        drawCircle(color = knobCenterColor, radius = 10.dp.toPx(), center = knobCenter)
                     }
                 }
             }
```

---

### 4. `SettingsScreen.kt`
```diff
--- a/com/dan/deviceinfo/ui/screen/SettingsScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/SettingsScreen.kt
@@ -7,7 +7,6 @@
 package com.dan.deviceinfo.ui.screen
 
 import android.content.Intent
-import android.net.Uri
 import androidx.compose.animation.AnimatedContent
 import androidx.compose.animation.fadeIn
 import androidx.compose.animation.fadeOut
@@ -47,6 +46,7 @@
 import androidx.compose.ui.res.stringResource
 import androidx.compose.ui.text.font.FontWeight
 import androidx.compose.ui.unit.dp
+import androidx.core.net.toUri
 import com.dan.deviceinfo.BuildConfig
 import com.dan.deviceinfo.R
 import com.dan.deviceinfo.ui.components.LanguagePickerSheet
@@ -106,7 +106,7 @@
             SettingItem(
                 label = context.getString(R.string.settings_terms_label),
                 subtitle = context.getString(R.string.settings_terms_sub),
                 section = sectionAbout,
                 onClick = {
-                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wistful-room-b03.notion.site/DEVICE-INFO-TERM-OF-SERVICE-426196a7a9ed80b88210eb68ff3dccf6?pvs=73"))
+                    val intent = Intent(Intent.ACTION_VIEW, "https://wistful-room-b03.notion.site/DEVICE-INFO-TERM-OF-SERVICE-426196a7a9ed80b88210eb68ff3dccf6?pvs=73".toUri())
                     context.startActivity(intent)
                 }
             ),
@@ -114,7 +114,7 @@
             SettingItem(
                 label = context.getString(R.string.settings_privacy_label),
                 subtitle = context.getString(R.string.settings_privacy_sub),
                 section = sectionAbout,
                 onClick = {
-                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wistful-room-b03.notion.site/DEVICE-INFO-PRIVACY-POLICY-426196a7a9ed80998dbfcc28abad54f1?pvs=73"))
+                    val intent = Intent(Intent.ACTION_VIEW, "https://wistful-room-b03.notion.site/DEVICE-INFO-PRIVACY-POLICY-426196a7a9ed80998dbfcc28abad54f1?pvs=73".toUri())
                     context.startActivity(intent)
                 }
             ),
```

---

### 5. `AppsScreen.kt` (Ganti `SingleChoiceSegmentedButtonRow` Deprecated ke Connected `ButtonGroup`)
```diff
--- a/com/dan/deviceinfo/ui/screen/AppsScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/AppsScreen.kt
@@ -18,6 +18,7 @@
 import androidx.compose.foundation.layout.Box
 import androidx.compose.foundation.layout.Column
 import androidx.compose.foundation.layout.PaddingValues
+import androidx.compose.foundation.layout.Row
 import androidx.compose.foundation.layout.Spacer
 import androidx.compose.foundation.layout.fillMaxSize
 import androidx.compose.foundation.layout.fillMaxWidth
@@ -26,12 +27,12 @@
 import androidx.compose.foundation.lazy.LazyColumn
 import androidx.compose.foundation.lazy.itemsIndexed
+import androidx.compose.material3.ButtonGroupDefaults
 import androidx.compose.material3.CircularWavyProgressIndicator
 import androidx.compose.material3.ListItemDefaults
 import androidx.compose.material3.MaterialTheme
-import androidx.compose.material3.SegmentedButton
-import androidx.compose.material3.SegmentedButtonDefaults
 import androidx.compose.material3.SegmentedListItem
-import androidx.compose.material3.SingleChoiceSegmentedButtonRow
 import androidx.compose.material3.Text
+import androidx.compose.material3.ToggleButton
 import androidx.compose.runtime.Composable
 import androidx.compose.runtime.LaunchedEffect
 import androidx.compose.runtime.getValue
@@ -44,6 +45,9 @@
 import androidx.compose.ui.graphics.ImageBitmap
 import androidx.compose.ui.graphics.asImageBitmap
 import androidx.compose.ui.platform.LocalContext
+import androidx.compose.ui.semantics.Role
+import androidx.compose.ui.semantics.role
+import androidx.compose.ui.semantics.semantics
 import androidx.compose.ui.unit.dp
 import androidx.core.graphics.drawable.toBitmap
 import com.dan.deviceinfo.ui.components.AppDetailBottomSheet
@@ -91,20 +95,27 @@
     Box(modifier = modifier.fillMaxSize()) {
         Column(modifier = Modifier.fillMaxSize()) {
-            SingleChoiceSegmentedButtonRow(
+            Row(
                 modifier = Modifier
                     .fillMaxWidth()
-                    .padding(ListItemDefaults.ContentPadding)
+                    .padding(ListItemDefaults.ContentPadding),
+                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
             ) {
                 AppFilter.entries.forEachIndexed { index, filter ->
-                    SegmentedButton(
-                        selected = selectedFilter == filter,
-                        onClick = { selectedFilter = filter },
-                        shape = SegmentedButtonDefaults.itemShape(
-                            index = index,
-                            count = AppFilter.entries.size
-                        ),
-                        label = { Text(filter.label) }
-                    )
+                    ToggleButton(
+                        checked = selectedFilter == filter,
+                        onCheckedChange = { selectedFilter = filter },
+                        shapes = when (index) {
+                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
+                            AppFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
+                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
+                        },
+                        modifier = Modifier
+                            .weight(1f)
+                            .semantics { role = Role.RadioButton }
+                    ) {
+                        Text(filter.label, maxLines = 1)
+                    }
                 }
             }
```

---

### 6. `DashboardScreen.kt`, `DeviceScreen.kt`, `SystemScreen.kt`, `CpuScreen.kt`, `BatteryScreen.kt` (Kembalikan `SegmentedListItem` Default Non-Collapsible & Fix Native)

```diff
--- a/com/dan/deviceinfo/ui/screen/DashboardScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/DashboardScreen.kt
@@ -38,8 +38,6 @@
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 import com.dan.deviceinfo.ui.navigation.DeviceInfoTab
 import kotlinx.coroutines.Dispatchers
 import kotlinx.coroutines.delay
@@ -134,30 +132,57 @@
     LazyColumn(
         modifier = modifier.fillMaxSize(),
         contentPadding = ListItemDefaults.ContentPadding,
         verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
     ) {
         segmentedSection(context = context, title = "Ringkasan Sistem", items = systemItems)
         segmentedSection(context = context, title = "Status CPU", items = cpuItems)
-        segmentedSection(context = context, title = "Perangkat & Diagnostik", items = overviewItems)
+        segmentedSection(context = context, title = "Perangkat & Diagnostik", items = overviewItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.segmentedSection(
     context: Context,
     title: String,
-    items: List<DashboardItem>
+    items: List<DashboardItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map { item ->
-            SegmentedEntry(
-                title = item.title,
-                supporting = item.supporting,
-                trailing = item.trailing,
-                copyText = item.copyableText,
-                onClick = item.onClick
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
             )
-        }
-    )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.title}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = {
+                item.onClick?.invoke() ?: copyDashboardValue(context, item.title, item.copyableText)
+            },
+            onLongClick = { copyDashboardValue(context, item.title, item.copyableText) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = item.supporting?.let { { Text(it) } },
+            trailingContent = item.trailing?.let {
+                {
+                    Text(
+                        text = it,
+                        style = MaterialTheme.typography.labelLarge,
+                        color = MaterialTheme.colorScheme.onSurfaceVariant
+                    )
+                }
+            },
+            content = { Text(item.title) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copyDashboardValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
```

```diff
--- a/com/dan/deviceinfo/ui/screen/DeviceScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/DeviceScreen.kt
@@ -34,8 +34,6 @@
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
 import androidx.core.content.ContextCompat
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 
 private data class DeviceSpecItem(
@@ -103,26 +101,57 @@
     LazyColumn(
         modifier = modifier.fillMaxSize(),
         contentPadding = ListItemDefaults.ContentPadding,
         verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
     ) {
         deviceSpecSection(context = context, title = "Identitas Perangkat", items = identityItems)
         deviceSpecSection(context = context, title = "Hardware & Build", items = hardwareItems)
-        deviceSpecSection(context = context, title = "Telepon & Jaringan", items = telephonyItems)
+        deviceSpecSection(context = context, title = "Telepon & Jaringan", items = telephonyItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.deviceSpecSection(
     context: Context,
     title: String,
-    items: List<DeviceSpecItem>
+    items: List<DeviceSpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map { item ->
-            SegmentedEntry(
-                title = item.label,
-                supporting = item.value,
-                copyText = item.value,
-                isHighlighted = item.isActionBanner,
-                onClick = item.onClick
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
             )
-        }
-    )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        val colors = if (item.isActionBanner) {
+            ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.primaryContainer,
+                headlineColor = MaterialTheme.colorScheme.onPrimaryContainer,
+                supportingColor = MaterialTheme.colorScheme.onPrimaryContainer
+            )
+        } else {
+            ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            )
+        }
+
+        SegmentedListItem(
+            onClick = {
+                item.onClick?.invoke() ?: copyDeviceValue(context, item.label, item.value)
+            },
+            onLongClick = { copyDeviceValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = colors,
+            supportingContent = { Text(item.value) },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copyDeviceValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
```

```diff
--- a/com/dan/deviceinfo/ui/screen/SystemScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/SystemScreen.kt
@@ -16,6 +16,7 @@
 import android.widget.Toast
 import androidx.compose.foundation.layout.Arrangement
+import androidx.compose.foundation.layout.Box
 import androidx.compose.foundation.layout.PaddingValues
 import androidx.compose.foundation.layout.Spacer
 import androidx.compose.foundation.layout.fillMaxSize
@@ -23,6 +24,7 @@
 import androidx.compose.foundation.lazy.LazyColumn
 import androidx.compose.foundation.lazy.LazyListScope
 import androidx.compose.foundation.lazy.itemsIndexed
+import androidx.compose.material3.CircularWavyProgressIndicator
 import androidx.compose.material3.ListItemDefaults
 import androidx.compose.material3.MaterialTheme
 import androidx.compose.material3.SegmentedListItem
@@ -30,15 +32,17 @@
 import androidx.compose.runtime.LaunchedEffect
 import androidx.compose.runtime.getValue
 import androidx.compose.runtime.mutableLongStateOf
+import androidx.compose.runtime.mutableStateOf
 import androidx.compose.runtime.remember
 import androidx.compose.runtime.setValue
+import androidx.compose.ui.Alignment
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
+import kotlinx.coroutines.Dispatchers
 import kotlinx.coroutines.delay
+import kotlinx.coroutines.withContext
 import java.util.Locale
 import java.util.TimeZone
 import java.util.UUID
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 
 private data class SystemSpecItem(
@@ -54,7 +58,11 @@
 @Composable
 fun SystemScreen(modifier: Modifier = Modifier) {
     val context = LocalContext.current
-    val staticState = remember { readSystemInfo(context) }
+    var staticState by remember { mutableStateOf<SystemInfoState?>(null) }
+
+    LaunchedEffect(context) {
+        staticState = withContext(Dispatchers.IO) { readSystemInfo(context) }
+    }
 
     var uptimeMillis by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
     LaunchedEffect(Unit) {
@@ -64,8 +72,14 @@
         }
     }
 
-    val runtimeWithUptime = remember(staticState, uptimeMillis) {
-        staticState.runtimeItems + SystemSpecItem(
+    val loadedState = staticState
+    if (loadedState == null) {
+        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
+            CircularWavyProgressIndicator()
+        }
+        return
+    }
+
+    val runtimeWithUptime = remember(loadedState, uptimeMillis) {
+        loadedState.runtimeItems + SystemSpecItem(
             label = "Uptime Sistem",
             value = formatUptime(uptimeMillis)
         )
@@ -75,20 +89,49 @@
         modifier = modifier.fillMaxSize(),
         contentPadding = ListItemDefaults.ContentPadding,
         verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
     ) {
-        systemSpecSection(context = context, title = "Sistem Operasi", items = staticState.osItems)
+        systemSpecSection(context = context, title = "Sistem Operasi", items = loadedState.osItems)
         systemSpecSection(context = context, title = "Runtime & Lingkungan", items = runtimeWithUptime)
-        systemSpecSection(context = context, title = "Fitur Sistem", items = staticState.featureItems)
-        systemSpecSection(context = context, title = "DRM (Widevine CDM)", items = staticState.drmItems)
+        systemSpecSection(context = context, title = "Fitur Sistem", items = loadedState.featureItems)
+        systemSpecSection(context = context, title = "DRM (Widevine CDM)", items = loadedState.drmItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.systemSpecSection(
     context: Context,
     title: String,
-    items: List<SystemSpecItem>
+    items: List<SystemSpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map { SegmentedEntry(title = it.label, supporting = it.value, copyText = it.value) }
-    )
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
+            )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { copySystemValue(context, item.label, item.value) },
+            onLongClick = { copySystemValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copySystemValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
@@ -228,6 +271,9 @@
         } finally {
             if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                 mediaDrm.close()
+            } else {
+                @Suppress("DEPRECATION")
+                mediaDrm.release()
             }
         }
```

```diff
--- a/com/dan/deviceinfo/ui/screen/CpuScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/CpuScreen.kt
@@ -13,6 +13,7 @@
 import android.widget.Toast
 import androidx.compose.foundation.layout.Arrangement
+import androidx.compose.foundation.layout.Box
 import androidx.compose.foundation.layout.PaddingValues
 import androidx.compose.foundation.layout.Spacer
 import androidx.compose.foundation.layout.fillMaxSize
@@ -20,6 +21,7 @@
 import androidx.compose.foundation.lazy.LazyColumn
 import androidx.compose.foundation.lazy.LazyListScope
 import androidx.compose.foundation.lazy.itemsIndexed
+import androidx.compose.material3.CircularWavyProgressIndicator
 import androidx.compose.material3.ListItemDefaults
 import androidx.compose.material3.MaterialTheme
 import androidx.compose.material3.SegmentedListItem
@@ -29,14 +31,13 @@
 import androidx.compose.runtime.mutableStateOf
 import androidx.compose.runtime.remember
 import androidx.compose.runtime.setValue
+import androidx.compose.ui.Alignment
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
 import kotlinx.coroutines.Dispatchers
 import kotlinx.coroutines.delay
 import kotlinx.coroutines.withContext
 import java.io.File
 import java.util.Locale
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 
 private data class CpuSpecItem(
@@ -62,23 +63,34 @@
 @Composable
 fun CpuScreen(modifier: Modifier = Modifier) {
     val context = LocalContext.current
-    val staticInfo = remember { readCpuStaticInfo() }
+    var staticInfo by remember { mutableStateOf<CpuStaticInfo?>(null) }
 
     var gpuInfo by remember {
         mutableStateOf(GpuInfo(renderer = "-", vendor = "-", version = "-"))
     }
     var liveState by remember { mutableStateOf(CpuLiveState()) }
 
     LaunchedEffect(Unit) {
+        staticInfo = withContext(Dispatchers.IO) { readCpuStaticInfo() }
         gpuInfo = withContext(Dispatchers.Default) { readGpuInfo() }
     }
 
-    LaunchedEffect(staticInfo.coreCount) {
+    val loadedStatic = staticInfo
+    LaunchedEffect(loadedStatic?.coreCount) {
+        val count = loadedStatic?.coreCount ?: return@LaunchedEffect
         while (true) {
             liveState = withContext(Dispatchers.IO) {
-                readCpuLiveState(staticInfo.coreCount)
+                readCpuLiveState(count)
             }
             delay(1000L)
         }
     }
 
+    if (loadedStatic == null) {
+        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
+            CircularWavyProgressIndicator()
+        }
+        return
+    }
+
     val gpuItems = remember(gpuInfo, liveState.gpuLoad, liveState.gpuClock) {
         listOf(
             CpuSpecItem("GPU Renderer", gpuInfo.renderer),
@@ -89,25 +101,53 @@
         )
     }
 
-    val frequencyItems = remember(staticInfo.frequencyRangeItems, liveState.coreFreqs) {
-        staticInfo.frequencyRangeItems + liveState.coreFreqs
+    val frequencyItems = remember(loadedStatic.frequencyRangeItems, liveState.coreFreqs) {
+        loadedStatic.frequencyRangeItems + liveState.coreFreqs
     }
 
     LazyColumn(
         modifier = modifier.fillMaxSize(),
         contentPadding = ListItemDefaults.ContentPadding,
         verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
     ) {
-        cpuSpecSection(context = context, title = "Prosesor & Topologi", items = staticInfo.processorItems)
+        cpuSpecSection(context = context, title = "Prosesor & Topologi", items = loadedStatic.processorItems)
         cpuSpecSection(context = context, title = "Frekuensi CPU", items = frequencyItems)
-        cpuSpecSection(context = context, title = "Grafis (GPU)", items = gpuItems)
+        cpuSpecSection(context = context, title = "Grafis (GPU)", items = gpuItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.cpuSpecSection(
     context: Context,
     title: String,
-    items: List<CpuSpecItem>
+    items: List<CpuSpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map { SegmentedEntry(title = it.label, supporting = it.value, copyText = it.value) }
-    )
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
+            )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { copyCpuValue(context, item.label, item.value) },
+            onLongClick = { copyCpuValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copyCpuValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
```

```diff
--- a/com/dan/deviceinfo/ui/screen/BatteryScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/BatteryScreen.kt
@@ -47,12 +47,11 @@
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
 import androidx.compose.ui.unit.dp
+import androidx.core.content.ContextCompat
 import dev.vicart.compose.material.symbols.MaterialSymbol
 import kotlinx.coroutines.delay
 import kotlinx.coroutines.launch
 import java.util.Locale
 import kotlin.math.roundToInt
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 
 private data class BatterySpecItem(
@@ -102,9 +101,10 @@
                 }
             }
         }
-        val sticky = context.registerReceiver(
+        val sticky = ContextCompat.registerReceiver(
+            context,
             batteryReceiver,
-            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
+            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
+            ContextCompat.RECEIVER_EXPORTED
         )
         if (sticky != null) {
             broadcastState = parseBatteryIntent(sticky)
@@ -115,9 +115,10 @@
                 isPowerSaveMode = powerManager?.isPowerSaveMode == true
             }
         }
-        context.registerReceiver(
+        ContextCompat.registerReceiver(
+            context,
             powerSaveReceiver,
-            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
+            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
+            ContextCompat.RECEIVER_EXPORTED
         )
 
         onDispose {
@@ -228,19 +229,51 @@
     ) {
         batterySpecSection(context = context, title = "Status Baterai", items = statusItems)
         batterySpecSection(context = context, title = "Arus & Daya", items = powerItems)
-        batterySpecSection(context = context, title = "Kapasitas & Kesehatan", items = capacityItems)
+        batterySpecSection(context = context, title = "Kapasitas & Kesehatan", items = capacityItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.batterySpecSection(
     context: Context,
     title: String,
-    items: List<BatterySpecItem>
+    items: List<BatterySpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map { SegmentedEntry(title = it.label, supporting = it.value, copyText = it.value) }
-    )
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
+            )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { copyBatteryValue(context, item.label, item.value) },
+            onLongClick = { copyBatteryValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            trailingContent = item.infoTooltip?.let { tooltip ->
+                {
+                    BatteryInfoTooltipButton(
+                        title = item.label,
+                        description = tooltip
+                    )
+                }
+            },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
```

---

### 7. `NetworkScreen.kt`, `ConnectivityScreen.kt`, `DisplayScreen.kt`, `MemoryScreen.kt`, `CameraScreen.kt` (Non-Collapsible `SegmentedListItem` Default)

```diff
--- a/com/dan/deviceinfo/ui/screen/NetworkScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/NetworkScreen.kt
@@ -13,6 +13,8 @@
 import android.net.wifi.ScanResult
 import android.net.wifi.WifiInfo
 import android.os.Build
+import android.os.Handler
+import android.os.Looper
 import android.provider.Settings
 import android.widget.Toast
 import androidx.compose.foundation.layout.Arrangement
@@ -34,8 +36,6 @@
 import androidx.compose.ui.platform.LocalContext
 import java.net.Inet4Address
 import java.net.Inet6Address
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 
 private data class NetworkSpecItem(
@@ -85,7 +85,7 @@
                 networkChangeTick++
             }
         }
-        connectivityManager?.registerDefaultNetworkCallback(callback)
+        connectivityManager?.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper()))
         onDispose {
             connectivityManager?.unregisterNetworkCallback(callback)
         }
@@ -111,19 +111,48 @@
     ) {
         networkSpecSection(context = context, title = "Alamat & Rute", items = state.addressItems)
         networkSpecSection(context = context, title = "Detail Tautan & Wi-Fi", items = state.wifiItems)
-        networkSpecSection(context = context, title = "Tindakan", items = actionItems)
+        networkSpecSection(context = context, title = "Tindakan", items = actionItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.networkSpecSection(
     context: Context,
     title: String,
-    items: List<NetworkSpecItem>
+    items: List<NetworkSpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map {
-            SegmentedEntry(title = it.label, supporting = it.value, copyText = it.value, onClick = it.onClick)
-        }
-    )
+    if (items.isEmpty()) return
+
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
+            )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { item.onClick?.invoke() ?: copyNetworkValue(context, item.label, item.value) },
+            onLongClick = { copyNetworkValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copyNetworkValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
```

```diff
--- a/com/dan/deviceinfo/ui/screen/ConnectivityScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/ConnectivityScreen.kt
@@ -28,8 +28,6 @@
 import androidx.compose.runtime.remember
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 
 private data class ConnectivitySpecItem(
@@ -57,19 +55,46 @@
         connectivitySpecSection(context = context, title = "Bluetooth", items = state.bluetoothItems)
         connectivitySpecSection(context = context, title = "NFC", items = state.nfcItems)
         connectivitySpecSection(context = context, title = "Ultra Wide Band", items = state.uwbItems)
-        connectivitySpecSection(context = context, title = "USB", items = state.usbItems)
+        connectivitySpecSection(context = context, title = "USB", items = state.usbItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.connectivitySpecSection(
     context: Context,
     title: String,
-    items: List<ConnectivitySpecItem>
+    items: List<ConnectivitySpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map {
-            SegmentedEntry(title = it.label, supporting = it.value, copyText = it.value, onClick = it.onClick)
-        }
-    )
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
+            )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { item.onClick?.invoke() ?: copyConnectivityValue(context, item.label, item.value) },
+            onLongClick = { copyConnectivityValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copyConnectivityValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
```

```diff
--- a/com/dan/deviceinfo/ui/screen/DisplayScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/DisplayScreen.kt
@@ -30,8 +30,6 @@
 import java.util.Locale
 import kotlin.math.hypot
 import kotlin.math.roundToInt
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 
 private data class DisplaySpecItem(
@@ -54,17 +52,44 @@
     ) {
         displaySpecSection(context = context, title = "Dimensi & Refresh Rate", items = state.dimensionItems)
         displaySpecSection(context = context, title = "HDR & Warna", items = state.colorHdrItems)
-        displaySpecSection(context = context, title = "Pengaturan Layar", items = state.settingItems)
+        displaySpecSection(context = context, title = "Pengaturan Layar", items = state.settingItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.displaySpecSection(
     context: Context,
     title: String,
-    items: List<DisplaySpecItem>
+    items: List<DisplaySpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map { SegmentedEntry(title = it.label, supporting = it.value, copyText = it.value) }
-    )
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
+            )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { copyDisplayValue(context, item.label, item.value) },
+            onLongClick = { copyDisplayValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copyDisplayValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
```

```diff
--- a/com/dan/deviceinfo/ui/screen/MemoryScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/MemoryScreen.kt
@@ -31,8 +31,6 @@
 import kotlinx.coroutines.delay
 import java.io.File
 import java.util.Locale
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
 
 private data class MemorySpecItem(
@@ -71,19 +69,46 @@
         memorySpecSection(context = context, title = "Memori (RAM)", items = state.ramItems)
         memorySpecSection(context = context, title = "Penyimpanan Internal", items = state.internalItems)
         memorySpecSection(context = context, title = "Swap / Zram", items = state.swapItems)
-        memorySpecSection(context = context, title = "Penyimpanan Eksternal", items = state.externalItems)
+        memorySpecSection(context = context, title = "Penyimpanan Eksternal", items = state.externalItems, addBottomSpacer = false)
     }
 }
 
 private fun LazyListScope.memorySpecSection(
     context: Context,
     title: String,
-    items: List<MemorySpecItem>
+    items: List<MemorySpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map {
-            SegmentedEntry(title = it.label, supporting = it.value, copyText = it.value, onClick = it.onClick)
-        }
-    )
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
+            )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { item.onClick?.invoke() ?: copyMemoryValue(context, item.label, item.value) },
+            onLongClick = { copyMemoryValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copyMemoryValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
```

```diff
--- a/com/dan/deviceinfo/ui/screen/CameraScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/CameraScreen.kt
@@ -31,9 +31,6 @@
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
 import java.util.Locale
-import com.dan.deviceinfo.ui.navigation.SegmentedEntry
-import com.dan.deviceinfo.ui.navigation.collapsibleSegmentedSection
-import com.dan.deviceinfo.ui.navigation.copyTextToClipboard
 
 private data class CameraSpecItem(
@@ -89,7 +86,7 @@
                 SegmentedListItem(
                     selected = isSelected,
                     onClick = { selectedCameraId = camera.id },
-                    onLongClick = { copyTextToClipboard(context, camera.title, camera.subtitle) },
+                    onLongClick = { copyCameraValue(context, camera.title, camera.subtitle) },
                     shapes = ListItemDefaults.segmentedShapes(index = index, count = cameras.size),
                     colors = ListItemDefaults.colors(
                         containerColor = if (isSelected) {
@@ -117,22 +114,50 @@
             cameraSpecSection(
                 context = context,
                 title = "Resolusi Didukung (JPEG)",
-                items = selectedCamera.resolutionItems
+                items = selectedCamera.resolutionItems,
+                addBottomSpacer = false
             )
         }
     }
 }
 
 private fun LazyListScope.cameraSpecSection(
     context: Context,
     title: String,
-    items: List<CameraSpecItem>
+    items: List<CameraSpecItem>,
+    addBottomSpacer: Boolean = true
 ) {
-    collapsibleSegmentedSection(
-        context = context,
-        title = title,
-        items = items.map { SegmentedEntry(title = it.label, supporting = it.value, copyText = it.value) },
-        initiallyExpanded = !title.startsWith("Resolusi")
-    )
+    item(key = "header_$title") {
+        Text(
+            text = title,
+            style = MaterialTheme.typography.labelLarge,
+            color = MaterialTheme.colorScheme.primary,
+            modifier = Modifier.padding(
+                PaddingValues(
+                    top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                    bottom = ListItemDefaults.SegmentedGap
+                )
+            )
+        )
+    }
+
+    itemsIndexed(
+        items = items,
+        key = { index, item -> "${title}_${index}_${item.label}" }
+    ) { index, item ->
+        SegmentedListItem(
+            onClick = { copyCameraValue(context, item.label, item.value) },
+            onLongClick = { copyCameraValue(context, item.label, item.value) },
+            shapes = ListItemDefaults.segmentedShapes(index = index, count = items.size),
+            colors = ListItemDefaults.colors(
+                containerColor = MaterialTheme.colorScheme.surfaceContainer
+            ),
+            supportingContent = { Text(item.value) },
+            content = { Text(item.label) }
+        )
+    }
+
+    if (addBottomSpacer) {
+        item(key = "spacer_$title") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
+    }
 }
+
+private fun copyCameraValue(context: Context, label: String, text: String) {
+    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
+    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
+    Toast.makeText(context, "$label disalin", Toast.LENGTH_SHORT).show()
+}
```

---

### 8. `ThermalScreen.kt`, `SensorsScreen.kt`, `CodecScreen.kt` (Hilangkan Collapsible Manual + Connected `ButtonGroup` di `CodecScreen`)

```diff
--- a/com/dan/deviceinfo/ui/screen/ThermalScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/ThermalScreen.kt
@@ -26,7 +26,6 @@
 import androidx.compose.runtime.Composable
 import androidx.compose.runtime.LaunchedEffect
 import androidx.compose.runtime.getValue
-import androidx.compose.runtime.mutableStateMapOf
 import androidx.compose.runtime.mutableStateOf
 import androidx.compose.runtime.remember
 import androidx.compose.runtime.setValue
@@ -62,7 +61,6 @@
 @Composable
 fun ThermalScreen(modifier: Modifier = Modifier) {
     val context = LocalContext.current
     var snapshot by remember { mutableStateOf(ThermalSnapshot()) }
-    val expandedCategories = remember { mutableStateMapOf<ThermalCategory, Boolean>() }
 
     LaunchedEffect(Unit) {
         while (true) {
@@ -122,52 +120,39 @@
         ThermalCategory.entries.forEach { category ->
             val sensors = snapshot.groupedSensors[category].orEmpty()
             if (sensors.isNotEmpty()) {
-                val isExpanded = expandedCategories[category] ?: (category == ThermalCategory.CPU)
-                val totalRows = 1 + if (isExpanded) sensors.size else 0
-
                 item(key = "header_${category.name}") {
-                    SegmentedListItem(
-                        onClick = { expandedCategories[category] = !isExpanded },
-                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = totalRows),
-                        colors = ListItemDefaults.colors(
-                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
-                            headlineColor = MaterialTheme.colorScheme.primary
-                        ),
-                        trailingContent = {
-                            Text(
-                                text = if (isExpanded) "−" else "+ ${sensors.size}",
-                                style = MaterialTheme.typography.labelLarge,
-                                color = MaterialTheme.colorScheme.primary
-                            )
-                        },
-                        content = {
-                            Text(
-                                text = "${category.title} (${sensors.size} Sensor)",
-                                style = MaterialTheme.typography.titleSmall
-                            )
-                        }
+                    Text(
+                        text = "${category.title} (${sensors.size} Sensor)",
+                        style = MaterialTheme.typography.labelLarge,
+                        color = MaterialTheme.colorScheme.primary,
+                        modifier = Modifier.padding(
+                            PaddingValues(
+                                top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                                bottom = ListItemDefaults.SegmentedGap
+                            )
+                        )
                     )
                 }
 
-                if (isExpanded) {
-                    itemsIndexed(
-                        items = sensors,
-                        key = { index, sensor -> "${category.name}_${index}_${sensor.name}" }
-                    ) { index, sensor ->
-                        SegmentedListItem(
-                            onClick = {},
-                            onLongClick = { copyThermalValue(context, sensor.name, sensor.formattedTemp) },
-                            shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = totalRows),
-                            colors = itemColors,
-                            trailingContent = {
-                                Text(
-                                    text = sensor.formattedTemp,
-                                    style = MaterialTheme.typography.labelLarge,
-                                    color = MaterialTheme.colorScheme.onSurfaceVariant
-                                )
-                            },
-                            content = { Text(sensor.name) }
-                        )
-                    }
+                itemsIndexed(
+                    items = sensors,
+                    key = { index, sensor -> "${category.name}_${index}_${sensor.name}" }
+                ) { index, sensor ->
+                    SegmentedListItem(
+                        onClick = { copyThermalValue(context, sensor.name, sensor.formattedTemp) },
+                        onLongClick = { copyThermalValue(context, sensor.name, sensor.formattedTemp) },
+                        shapes = ListItemDefaults.segmentedShapes(index = index, count = sensors.size),
+                        colors = itemColors,
+                        trailingContent = {
+                            Text(
+                                text = sensor.formattedTemp,
+                                style = MaterialTheme.typography.labelLarge,
+                                color = MaterialTheme.colorScheme.onSurfaceVariant
+                            )
+                        },
+                        content = { Text(sensor.name) }
+                    )
                 }
 
                 item(key = "spacer_${category.name}") {
```

```diff
--- a/com/dan/deviceinfo/ui/screen/SensorsScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/SensorsScreen.kt
@@ -26,10 +26,7 @@
 import androidx.compose.runtime.Composable
 import androidx.compose.runtime.DisposableEffect
 import androidx.compose.runtime.mutableStateMapOf
-import androidx.compose.runtime.getValue
-import androidx.compose.runtime.mutableStateOf
 import androidx.compose.runtime.remember
-import androidx.compose.runtime.setValue
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
 import java.util.Locale
@@ -47,7 +44,6 @@
     val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
     val sensors = remember { readAllSensors(sensorManager) }
     val liveReadings = remember { mutableStateMapOf<String, String>() }
-    var isSensorListExpanded by remember { mutableStateOf(true) }
 
     DisposableEffect(sensorManager, sensors) {
         val lastUpdateMap = HashMap<String, Long>(sensors.size)
@@ -119,65 +115,49 @@
             Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
         }
 
-        val listTotal = 1 + if (isSensorListExpanded) sensors.size else 0
-
         item(key = "header_list") {
-            SegmentedListItem(
-                onClick = { isSensorListExpanded = !isSensorListExpanded },
-                shapes = ListItemDefaults.segmentedShapes(index = 0, count = listTotal),
-                colors = ListItemDefaults.colors(
-                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
-                    headlineColor = MaterialTheme.colorScheme.primary
-                ),
-                trailingContent = {
-                    Text(
-                        text = if (isSensorListExpanded) "−" else "+ ${sensors.size}",
-                        style = MaterialTheme.typography.labelLarge,
-                        color = MaterialTheme.colorScheme.primary
-                    )
-                },
-                content = {
-                    Text(
-                        text = "Daftar Sensor (${sensors.size})",
-                        style = MaterialTheme.typography.titleSmall
-                    )
-                }
+            Text(
+                text = "Daftar Sensor (${sensors.size})",
+                style = MaterialTheme.typography.labelLarge,
+                color = MaterialTheme.colorScheme.primary,
+                modifier = Modifier.padding(
+                    PaddingValues(
+                        top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                        bottom = ListItemDefaults.SegmentedGap
+                    )
+                )
             )
         }
 
-        if (isSensorListExpanded) {
-            itemsIndexed(
-                items = sensors,
-                key = { _, item -> item.key }
-            ) { index, entry ->
-                val liveValue = liveReadings[entry.key]
-                val supportingText = buildString {
-                    if (!liveValue.isNullOrEmpty()) {
-                        appendLine(liveValue)
-                    }
-                    appendLine("Vendor: ${entry.vendor} • Jenis: ${entry.typeLabel}")
-                    append(entry.specsSummary)
+        itemsIndexed(
+            items = sensors,
+            key = { _, item -> item.key }
+        ) { index, entry ->
+            val liveValue = liveReadings[entry.key]
+            val supportingText = buildString {
+                if (!liveValue.isNullOrEmpty()) {
+                    appendLine(liveValue)
                 }
+                appendLine("Vendor: ${entry.vendor} • Jenis: ${entry.typeLabel}")
+                append(entry.specsSummary)
+            }
 
-                SegmentedListItem(
-                    onClick = {},
-                    onLongClick = {
-                        copySensorValue(
-                            context = context,
-                            label = entry.sensor.name,
-                            text = "${entry.sensor.name} (${entry.wakeupLabel})\n$supportingText"
-                        )
-                    },
-                    shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = listTotal),
-                    colors = itemColors,
-                    supportingContent = { Text(supportingText) },
-                    trailingContent = {
-                        Text(
-                            text = entry.wakeupLabel,
-                            style = MaterialTheme.typography.labelMedium,
-                            color = MaterialTheme.colorScheme.onSurfaceVariant
-                        )
-                    },
-                    content = { Text(entry.sensor.name) }
-                )
-            }
+            SegmentedListItem(
+                onClick = {
+                    copySensorValue(
+                        context = context,
+                        label = entry.sensor.name,
+                        text = "${entry.sensor.name} (${entry.wakeupLabel})\n$supportingText"
+                    )
+                },
+                onLongClick = {
+                    copySensorValue(
+                        context = context,
+                        label = entry.sensor.name,
+                        text = "${entry.sensor.name} (${entry.wakeupLabel})\n$supportingText"
+                    )
+                },
+                shapes = ListItemDefaults.segmentedShapes(index = index, count = sensors.size),
+                colors = itemColors,
+                supportingContent = { Text(supportingText) },
+                trailingContent = {
+                    Text(
+                        text = entry.wakeupLabel,
+                        style = MaterialTheme.typography.labelMedium,
+                        color = MaterialTheme.colorScheme.onSurfaceVariant
+                    )
+                },
+                content = { Text(entry.sensor.name) }
+            )
         }
     }
 }
```

```diff
--- a/com/dan/deviceinfo/ui/screen/CodecScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/CodecScreen.kt
@@ -12,6 +12,7 @@
 import androidx.compose.foundation.layout.Arrangement
 import androidx.compose.foundation.layout.PaddingValues
+import androidx.compose.foundation.layout.Row
 import androidx.compose.foundation.layout.Spacer
 import androidx.compose.foundation.layout.fillMaxSize
 import androidx.compose.foundation.layout.fillMaxWidth
@@ -19,12 +20,12 @@
 import androidx.compose.foundation.lazy.LazyColumn
 import androidx.compose.foundation.lazy.itemsIndexed
+import androidx.compose.material3.ButtonGroupDefaults
 import androidx.compose.material3.ListItemDefaults
 import androidx.compose.material3.MaterialTheme
-import androidx.compose.material3.SegmentedButton
-import androidx.compose.material3.SegmentedButtonDefaults
 import androidx.compose.material3.SegmentedListItem
-import androidx.compose.material3.SingleChoiceSegmentedButtonRow
 import androidx.compose.material3.Text
+import androidx.compose.material3.ToggleButton
 import androidx.compose.runtime.Composable
 import androidx.compose.runtime.LaunchedEffect
 import androidx.compose.runtime.getValue
@@ -33,6 +34,9 @@
 import androidx.compose.runtime.saveable.rememberSaveable
 import androidx.compose.runtime.setValue
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
+import androidx.compose.ui.semantics.Role
+import androidx.compose.ui.semantics.role
+import androidx.compose.ui.semantics.semantics
 import kotlinx.coroutines.Dispatchers
 import kotlinx.coroutines.withContext
@@ -94,136 +98,108 @@
     val itemColors = ListItemDefaults.colors(
         containerColor = MaterialTheme.colorScheme.surfaceContainer
     )
 
-    var isHwExpanded by remember { mutableStateOf(true) }
-    var isListExpanded by remember { mutableStateOf(true) }
-
     LazyColumn(
         modifier = modifier.fillMaxSize(),
         contentPadding = ListItemDefaults.ContentPadding,
         verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
     ) {
         item(key = "controls") {
-            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
+            Row(
+                modifier = Modifier.fillMaxWidth(),
+                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
+            ) {
                 CodecDirection.entries.forEachIndexed { index, option ->
-                    SegmentedButton(
-                        selected = direction == option,
-                        onClick = { direction = option },
-                        shape = SegmentedButtonDefaults.itemShape(
-                            index = index,
-                            count = CodecDirection.entries.size
-                        ),
-                        label = { Text(option.label) }
-                    )
+                    ToggleButton(
+                        checked = direction == option,
+                        onCheckedChange = { direction = option },
+                        shapes = when (index) {
+                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
+                            CodecDirection.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
+                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
+                        },
+                        modifier = Modifier
+                            .weight(1f)
+                            .semantics { role = Role.RadioButton }
+                    ) {
+                        Text(option.label, maxLines = 1)
+                    }
                 }
             }
             Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
-            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
+            Row(
+                modifier = Modifier.fillMaxWidth(),
+                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
+            ) {
                 CodecMediaFilter.entries.forEachIndexed { index, option ->
-                    SegmentedButton(
-                        selected = mediaFilter == option,
-                        onClick = { mediaFilter = option },
-                        shape = SegmentedButtonDefaults.itemShape(
-                            index = index,
-                            count = CodecMediaFilter.entries.size
-                        ),
-                        label = { Text(option.label) }
-                    )
+                    ToggleButton(
+                        checked = mediaFilter == option,
+                        onCheckedChange = { mediaFilter = option },
+                        shapes = when (index) {
+                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
+                            CodecMediaFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
+                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
+                        },
+                        modifier = Modifier
+                            .weight(1f)
+                            .semantics { role = Role.RadioButton }
+                    ) {
+                        Text(option.label, maxLines = 1)
+                    }
                 }
             }
         }
 
-        val hwTotal = 1 + if (isHwExpanded) hardwareSupport.size else 0
-
         item(key = "header_hw") {
-            SegmentedListItem(
-                onClick = { isHwExpanded = !isHwExpanded },
-                shapes = ListItemDefaults.segmentedShapes(index = 0, count = hwTotal),
-                colors = ListItemDefaults.colors(
-                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
-                    headlineColor = MaterialTheme.colorScheme.primary
-                ),
-                trailingContent = {
-                    Text(
-                        text = if (isHwExpanded) "−" else "+ ${hardwareSupport.size}",
-                        style = MaterialTheme.typography.labelLarge,
-                        color = MaterialTheme.colorScheme.primary
-                    )
-                },
-                content = {
-                    Text(
-                        text = "Dukungan Perangkat Keras (${direction.label})",
-                        style = MaterialTheme.typography.titleSmall
-                    )
-                }
+            Text(
+                text = "Dukungan Perangkat Keras (${direction.label})",
+                style = MaterialTheme.typography.labelLarge,
+                color = MaterialTheme.colorScheme.primary,
+                modifier = Modifier.padding(
+                    PaddingValues(
+                        top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                        bottom = ListItemDefaults.SegmentedGap
+                    )
+                )
             )
         }
 
-        if (isHwExpanded) {
-            itemsIndexed(
-                items = hardwareSupport,
-                key = { _, item -> "hw_${item.name}" }
-            ) { index, item ->
-                SegmentedListItem(
-                    onClick = {},
-                    onLongClick = { copyCodecValue(context, item.name, item.status) },
-                    shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = hwTotal),
-                    colors = itemColors,
-                    trailingContent = {
-                        Text(
-                            text = item.status,
-                            style = MaterialTheme.typography.labelLarge,
-                            color = if (item.status == "HW") {
-                                MaterialTheme.colorScheme.primary
-                            } else {
-                                MaterialTheme.colorScheme.onSurfaceVariant
-                            }
-                        )
-                    },
-                    content = { Text(item.name) }
-                )
-            }
+        itemsIndexed(
+            items = hardwareSupport,
+            key = { _, item -> "hw_${item.name}" }
+        ) { index, item ->
+            SegmentedListItem(
+                onClick = { copyCodecValue(context, item.name, item.status) },
+                onLongClick = { copyCodecValue(context, item.name, item.status) },
+                shapes = ListItemDefaults.segmentedShapes(index = index, count = hardwareSupport.size),
+                colors = itemColors,
+                trailingContent = {
+                    Text(
+                        text = item.status,
+                        style = MaterialTheme.typography.labelLarge,
+                        color = if (item.status == "HW") {
+                            MaterialTheme.colorScheme.primary
+                        } else {
+                            MaterialTheme.colorScheme.onSurfaceVariant
+                        }
+                    )
+                },
+                content = { Text(item.name) }
+            )
         }
 
-        val listTotal = 1 + if (isListExpanded) filteredCodecs.size else 0
+        item(key = "spacer_hw") {
+            Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
+        }
 
         item(key = "header_list") {
-            SegmentedListItem(
-                onClick = { isListExpanded = !isListExpanded },
-                shapes = ListItemDefaults.segmentedShapes(index = 0, count = listTotal),
-                colors = ListItemDefaults.colors(
-                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
-                    headlineColor = MaterialTheme.colorScheme.primary
-                ),
-                trailingContent = {
-                    Text(
-                        text = if (isListExpanded) "−" else "+ ${filteredCodecs.size}",
-                        style = MaterialTheme.typography.labelLarge,
-                        color = MaterialTheme.colorScheme.primary
-                    )
-                },
-                content = {
-                    Text(
-                        text = "Daftar ${direction.label} (${filteredCodecs.size})",
-                        style = MaterialTheme.typography.titleSmall
-                    )
-                }
+            Text(
+                text = "Daftar ${direction.label} (${filteredCodecs.size})",
+                style = MaterialTheme.typography.labelLarge,
+                color = MaterialTheme.colorScheme.primary,
+                modifier = Modifier.padding(
+                    PaddingValues(
+                        top = ListItemDefaults.ContentPadding.calculateTopPadding(),
+                        bottom = ListItemDefaults.SegmentedGap
+                    )
+                )
             )
         }
 
-        if (isListExpanded) {
-            itemsIndexed(
-                items = filteredCodecs,
-                key = { index, item -> "codec_${index}_${item.componentName}" }
-            ) { index, codec ->
-                val badge = if (codec.isHardware) "HW" else "SW"
-                val subtitle = "${codec.componentName}\n${codec.mimeTypes.joinToString(", ")}"
+        itemsIndexed(
+            items = filteredCodecs,
+            key = { index, item -> "codec_${index}_${item.componentName}" }
+        ) { index, codec ->
+            val badge = if (codec.isHardware) "HW" else "SW"
+            val subtitle = "${codec.componentName}\n${codec.mimeTypes.joinToString(", ")}"
 
-                SegmentedListItem(
-                    onClick = {},
-                    onLongClick = { copyCodecValue(context, codec.title, subtitle) },
-                    shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = listTotal),
-                    colors = itemColors,
-                    supportingContent = { Text(subtitle) },
-                    trailingContent = {
-                        Text(
-                            text = badge,
-                            style = MaterialTheme.typography.labelLarge,
-                            color = if (codec.isHardware) {
-                                MaterialTheme.colorScheme.primary
-                            } else {
-                                MaterialTheme.colorScheme.onSurfaceVariant
-                            }
-                        )
-                    },
-                    content = { Text(codec.title) }
-                )
-            }
+            SegmentedListItem(
+                onClick = { copyCodecValue(context, codec.title, subtitle) },
+                onLongClick = { copyCodecValue(context, codec.title, subtitle) },
+                shapes = ListItemDefaults.segmentedShapes(index = index, count = filteredCodecs.size),
+                colors = itemColors,
+                supportingContent = { Text(subtitle) },
+                trailingContent = {
+                    Text(
+                        text = badge,
+                        style = MaterialTheme.typography.labelLarge,
+                        color = if (codec.isHardware) {
+                            MaterialTheme.colorScheme.primary
+                        } else {
+                            MaterialTheme.colorScheme.onSurfaceVariant
+                        }
+                    )
+                },
+                content = { Text(codec.title) }
+            )
         }
     }
 }
```

---

### 9. Layar Tes Hardware (Solid Token Colors Tanpa Alpha & Bebas Deprecated)

```diff
--- a/com/dan/deviceinfo/ui/screen/tests/CameraTestScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/tests/CameraTestScreen.kt
@@ -151,38 +151,42 @@
     Box(
         modifier = Modifier
             .fillMaxSize()
-            .background(Color.Black)
+            .background(MaterialTheme.colorScheme.scrim)
     ) {
         if (!hasPermission) {
-            Column(
-                modifier = Modifier
-                    .fillMaxSize()
-                    .padding(24.dp),
-                verticalArrangement = Arrangement.Center,
-                horizontalAlignment = Alignment.CenterHorizontally
+            Surface(
+                color = MaterialTheme.colorScheme.background,
+                modifier = Modifier.fillMaxSize()
             ) {
-                MaterialSymbol.Outlined.Rounded(
-                    icon = "photo_camera",
-                    size = 56.dp,
-                    tint = MaterialTheme.colorScheme.primary
-                )
-                Spacer(modifier = Modifier.height(16.dp))
-                Text(
-                    text = "Izin kamera diperlukan untuk menguji seluruh kamera dan rasio aspeknya.",
-                    style = MaterialTheme.typography.bodyLarge,
-                    color = Color.White,
-                    textAlign = TextAlign.Center
-                )
-                Spacer(modifier = Modifier.height(16.dp))
-                Button(
-                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
-                    shapes = ButtonDefaults.shapes()
+                Column(
+                    modifier = Modifier
+                        .fillMaxSize()
+                        .padding(24.dp),
+                    verticalArrangement = Arrangement.Center,
+                    horizontalAlignment = Alignment.CenterHorizontally
                 ) {
-                    Text("Berikan Izin Kamera")
+                    MaterialSymbol.Outlined.Rounded(
+                        icon = "photo_camera",
+                        size = 56.dp,
+                        tint = MaterialTheme.colorScheme.primary
+                    )
+                    Spacer(modifier = Modifier.height(16.dp))
+                    Text(
+                        text = "Izin kamera diperlukan untuk menguji seluruh kamera dan rasio aspeknya.",
+                        style = MaterialTheme.typography.bodyLarge,
+                        color = MaterialTheme.colorScheme.onBackground,
+                        textAlign = TextAlign.Center
+                    )
+                    Spacer(modifier = Modifier.height(16.dp))
+                    Button(
+                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
+                        shapes = ButtonDefaults.shapes()
+                    ) {
+                        Text("Berikan Izin Kamera")
+                    }
                 }
             }
         } else if (cameras.isEmpty()) {
             Text(
                 text = "Tidak ada kamera terdeteksi",
-                color = Color.White,
+                color = MaterialTheme.colorScheme.inverseOnSurface,
                 style = MaterialTheme.typography.titleMedium,
                 modifier = Modifier.align(Alignment.Center)
             )
@@ -234,7 +238,7 @@
             errorMessage?.let { err ->
                 Surface(
-                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
+                    color = MaterialTheme.colorScheme.errorContainer,
                     shape = MaterialTheme.shapes.large,
                     modifier = Modifier
                         .align(Alignment.Center)
@@ -262,7 +266,7 @@
 
             // HUD ATAS MENGAMBANG
             Surface(
-                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
+                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                 shape = MaterialTheme.shapes.large,
                 tonalElevation = 4.dp,
                 modifier = Modifier
@@ -403,7 +407,7 @@
             val activeCam = selectedCamera
             if (hasPermission && activeCam != null && activeCam.maxDigitalZoom > 1.05f) {
                 Surface(
-                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
+                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                     shape = CircleShape,
                     modifier = Modifier.fillMaxWidth()
                 ) {
@@ -439,8 +443,8 @@
                 FilledTonalIconButton(
                     onClick = onFail,
                     shapes = IconButtonDefaults.shapes(),
                     colors = IconButtonDefaults.filledTonalIconButtonColors(
-                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
+                        containerColor = MaterialTheme.colorScheme.errorContainer,
                         contentColor = MaterialTheme.colorScheme.onErrorContainer
                     ),
                     modifier = Modifier.size(56.dp)
@@ -455,8 +459,8 @@
                     onClick = onPass,
                     enabled = testedCameraIds.isNotEmpty(),
                     shapes = IconButtonDefaults.shapes(),
                     colors = IconButtonDefaults.filledIconButtonColors(
-                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
+                        containerColor = MaterialTheme.colorScheme.primary,
                         contentColor = MaterialTheme.colorScheme.onPrimary
                     ),
                     modifier = Modifier.size(56.dp)
```

```diff
--- a/com/dan/deviceinfo/ui/screen/tests/MultitouchTestScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/tests/MultitouchTestScreen.kt
@@ -43,7 +43,8 @@
     BackHandler { onFail() }
 
     val textMeasurer = rememberTextMeasurer()
-    val dotColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
+    val dotColor = MaterialTheme.colorScheme.outlineVariant
+    val crosshairColor = MaterialTheme.colorScheme.outline
     val primaryColor = MaterialTheme.colorScheme.primary
     val secondaryColor = MaterialTheme.colorScheme.tertiary
     val labelStyle = MaterialTheme.typography.titleMedium.copy(
@@ -83,19 +84,19 @@
             activePointers.forEachIndexed { index, pos ->
                 val ringColor = if (index % 2 == 0) primaryColor else secondaryColor
                 drawLine(
-                    color = ringColor.copy(alpha = 0.4f),
+                    color = crosshairColor,
                     start = Offset(pos.x, 0f),
                     end = Offset(pos.x, size.height),
                     strokeWidth = 1.5.dp.toPx()
                 )
                 drawLine(
-                    color = ringColor.copy(alpha = 0.4f),
+                    color = crosshairColor,
                     start = Offset(0f, pos.y),
                     end = Offset(size.width, pos.y),
                     strokeWidth = 1.5.dp.toPx()
                 )
                 drawCircle(
-                    color = ringColor.copy(alpha = 0.2f),
+                    color = ringColor,
                     radius = 48.dp.toPx(),
                     center = pos,
                     style = Stroke(width = 2.dp.toPx())
@@ -122,7 +123,7 @@
 
         // 2. HUD TELEMETRI MENGAMBANG DI ATAS (SOLID TOKEN)
         Surface(
-            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
+            color = MaterialTheme.colorScheme.surfaceContainerHigh,
             shape = MaterialTheme.shapes.large,
             tonalElevation = 4.dp,
             modifier = Modifier
@@ -188,8 +189,8 @@
             FilledTonalIconButton(
                 onClick = onFail,
                 shapes = IconButtonDefaults.shapes(),
                 colors = IconButtonDefaults.filledTonalIconButtonColors(
-                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
+                    containerColor = MaterialTheme.colorScheme.errorContainer,
                     contentColor = MaterialTheme.colorScheme.onErrorContainer
                 ),
                 modifier = Modifier.size(56.dp)
@@ -204,8 +205,8 @@
                 onClick = onPass,
                 enabled = isPassEnabled,
                 shapes = IconButtonDefaults.shapes(),
                 colors = IconButtonDefaults.filledIconButtonColors(
-                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
+                    containerColor = MaterialTheme.colorScheme.primary,
                     contentColor = MaterialTheme.colorScheme.onPrimary
                 ),
                 modifier = Modifier.size(56.dp)
```

```diff
--- a/com/dan/deviceinfo/ui/screen/tests/TouchscreenTestScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/tests/TouchscreenTestScreen.kt
@@ -39,7 +39,7 @@
     BackHandler { onFail() }
 
     val filledColor = MaterialTheme.colorScheme.primary
-    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
+    val borderColor = MaterialTheme.colorScheme.outlineVariant
 
     fun markAt(offset: Offset) {
@@ -102,12 +102,12 @@
             }
         }
 
-        // Tombol silang kecil di pojok atas jika user ingin membatalkan/gagal
+        // Tombol silang di pojok atas dengan token solid resmi
         FilledTonalIconButton(
             onClick = onFail,
             shapes = IconButtonDefaults.shapes(),
             colors = IconButtonDefaults.filledTonalIconButtonColors(
-                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
-                contentColor = MaterialTheme.colorScheme.onSurface
+                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
+                contentColor = MaterialTheme.colorScheme.onSurface
             ),
             modifier = Modifier
```

```diff
--- a/com/dan/deviceinfo/ui/screen/tests/DisplayTestScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/tests/DisplayTestScreen.kt
@@ -143,7 +143,7 @@
             Surface(
-                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.75f),
+                color = MaterialTheme.colorScheme.inverseSurface,
                 shape = CircleShape,
                 modifier = Modifier
                     .align(Alignment.BottomCenter)
```

```diff
--- a/com/dan/deviceinfo/ui/screen/tests/VibrationTestScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/tests/VibrationTestScreen.kt
@@ -3,19 +3,22 @@
 package com.dan.deviceinfo.ui.screen.tests
 
+import android.os.Build
 import android.os.VibrationEffect
 import android.os.Vibrator
+import android.os.VibratorManager
 import androidx.compose.foundation.clickable
 import androidx.compose.foundation.layout.Arrangement
 import androidx.compose.foundation.layout.Box
 import androidx.compose.foundation.layout.Column
+import androidx.compose.foundation.layout.Row
 import androidx.compose.foundation.layout.fillMaxSize
 import androidx.compose.foundation.layout.padding
 import androidx.compose.foundation.layout.size
+import androidx.compose.material3.ButtonGroupDefaults
 import androidx.compose.material3.MaterialShapes
 import androidx.compose.material3.MaterialTheme
-import androidx.compose.material3.SegmentedButton
-import androidx.compose.material3.SegmentedButtonDefaults
-import androidx.compose.material3.SingleChoiceSegmentedButtonRow
 import androidx.compose.material3.Surface
 import androidx.compose.material3.Text
+import androidx.compose.material3.ToggleButton
 import androidx.compose.material3.toShape
 import androidx.compose.runtime.Composable
 import androidx.compose.runtime.DisposableEffect
@@ -26,6 +29,9 @@
 import androidx.compose.ui.Alignment
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
+import androidx.compose.ui.semantics.Role
+import androidx.compose.ui.semantics.role
+import androidx.compose.ui.semantics.semantics
 import androidx.compose.ui.text.style.TextAlign
 import androidx.compose.ui.unit.dp
 import dev.vicart.compose.material.symbols.MaterialSymbol
@@ -41,7 +47,14 @@
     onPass: () -> Unit
 ) {
     val context = LocalContext.current
-    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
+    val vibrator = remember {
+        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
+            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
+        } else {
+            @Suppress("DEPRECATION")
+            context.getSystemService(Vibrator::class.java)
+        }
+    }
     val hasVibrator = remember(vibrator) { vibrator?.hasVibrator() == true }
 
     var isVibrating by remember { mutableStateOf(hasVibrator) }
@@ -122,22 +135,29 @@
                 modifier = Modifier.padding(top = 6.dp)
             )
 
-            SingleChoiceSegmentedButtonRow(
-                modifier = Modifier.padding(top = 20.dp)
+            Row(
+                modifier = Modifier.padding(top = 20.dp),
+                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
             ) {
                 VibrationMode.entries.forEachIndexed { index, option ->
-                    SegmentedButton(
-                        selected = mode == option,
-                        onClick = {
+                    ToggleButton(
+                        checked = mode == option,
+                        onCheckedChange = {
                             mode = option
                             if (hasVibrator) isVibrating = true
                         },
-                        shape = SegmentedButtonDefaults.itemShape(
-                            index = index,
-                            count = VibrationMode.entries.size
-                        ),
-                        label = { Text(option.label) }
-                    )
+                        shapes = when (index) {
+                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
+                            VibrationMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
+                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
+                        },
+                        modifier = Modifier.semantics { role = Role.RadioButton }
+                    ) {
+                        Text(option.label, maxLines = 1)
+                    }
                 }
             }
         }
```

```diff
--- a/com/dan/deviceinfo/ui/screen/tests/ProximityTestScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/tests/ProximityTestScreen.kt
@@ -7,6 +7,7 @@
 import android.os.Build
 import android.os.VibrationEffect
 import android.os.Vibrator
+import android.os.VibratorManager
 import androidx.compose.foundation.layout.Arrangement
 import androidx.compose.foundation.layout.Box
 import androidx.compose.foundation.layout.Column
@@ -39,7 +40,14 @@
 ) {
     val context = LocalContext.current
     val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
-    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
+    val vibrator = remember {
+        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
+            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
+        } else {
+            @Suppress("DEPRECATION")
+            context.getSystemService(Vibrator::class.java)
+        }
+    }
     val proximitySensor = remember(sensorManager) {
         sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
     }
```

```diff
--- a/com/dan/deviceinfo/ui/screen/tests/BluetoothTestScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/tests/BluetoothTestScreen.kt
@@ -74,7 +74,12 @@
                 }
             }
         }
-        context.registerReceiver(receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
+        ContextCompat.registerReceiver(
+            context,
+            receiver,
+            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
+            ContextCompat.RECEIVER_EXPORTED
+        )
         onDispose {
             runCatching { context.unregisterReceiver(receiver) }
         }
```

```diff
--- a/com/dan/deviceinfo/ui/screen/tests/ChargingTestScreen.kt
+++ b/com/dan/deviceinfo/ui/screen/tests/ChargingTestScreen.kt
@@ -35,6 +35,7 @@
 import androidx.compose.ui.Modifier
 import androidx.compose.ui.platform.LocalContext
 import androidx.compose.ui.unit.dp
+import androidx.core.content.ContextCompat
 import dev.vicart.compose.material.symbols.MaterialSymbol
 import kotlinx.coroutines.delay
 import java.util.Locale
@@ -63,7 +64,12 @@
                 if (intent != null) batteryState = parseChargingIntent(intent)
             }
         }
-        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
+        val sticky = ContextCompat.registerReceiver(
+            context,
+            receiver,
+            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
+            ContextCompat.RECEIVER_EXPORTED
+        )
         if (sticky != null) batteryState = parseChargingIntent(sticky)
         onDispose { context.unregisterReceiver(receiver) }
     }
```