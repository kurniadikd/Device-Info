@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.dan.deviceinfo.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdManager
import com.dan.deviceinfo.billing.BillingManager
import com.dan.deviceinfo.ui.theme.AppColorTheme
import com.dan.deviceinfo.ui.theme.M3ColorStyle
import com.dan.deviceinfo.ui.theme.ThemeMode
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.hct.Hct
import com.materialkolor.material3.dynamicColorScheme
import dev.vicart.compose.material.symbols.MaterialSymbol
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val HUE_SPAN = 360f
private const val HUE_SPECTRUM_STEPS = 360

private fun hueSwatchColor(hue: Float): Color = Color(
    Hct.from(
        hue.toDouble().coerceIn(0.0, HUE_SPAN.toDouble()),
        48.0,
        50.0
    ).toInt()
)

private fun hueSpectrum(steps: Int = HUE_SPECTRUM_STEPS): List<Color> =
    List(steps + 1) { hueSwatchColor(it * HUE_SPAN / steps) }

private val PRESET_HUES = listOf(
    Pair("Coral", 15f),
    Pair("Amber", 45f),
    Pair("Emerald", 145f),
    Pair("Teal", 180f),
    Pair("Sky", 215f),
    Pair("Indigo", 265f),
    Pair("Violet", 295f),
    Pair("Rose", 345f)
)

private fun generateM3ColorScheme(seedColor: Color, style: M3ColorStyle, isDark: Boolean): ColorScheme {
    return dynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        style = style.paletteStyle,
        specVersion = ColorSpec.SpecVersion.SPEC_2025
    )
}

@Composable
fun ThemePickerSheet(
    currentTheme: AppColorTheme,
    onPreviewTheme: (AppColorTheme) -> Unit,
    onApplyTheme: (AppColorTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findOwnerActivity() }
    val isDark = isSystemInDarkTheme()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val motionScheme = MaterialTheme.motionScheme
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnApplyTheme by rememberUpdatedState(onApplyTheme)
    var isDismissing by remember { mutableStateOf(false) }

    var showCircularPickerModal by remember { mutableStateOf(false) }
    var isSheetVisible by remember { mutableStateOf(true) }

    val initialIsSystem = currentTheme.isSystem
    val initialStyle = currentTheme.style
    val initialHue = remember(currentTheme) {
        currentTheme.seedColor?.let { seed ->
            Hct.fromInt(seed.toArgb()).hue.toFloat()
        } ?: 265f
    }

    var hue by remember { mutableFloatStateOf(initialHue) }
    var selectedStyle by remember { mutableStateOf(initialStyle) }
    var isDefaultStyle by remember { mutableStateOf(initialIsSystem || initialStyle == M3ColorStyle.TONAL_SPOT) }
    var isDefaultColor by remember { mutableStateOf(initialIsSystem) }

    val matchedPresetHue = remember(hue) {
        PRESET_HUES.firstOrNull { (_, presetHue) -> kotlin.math.abs(hue - presetHue) < 8f }?.second
    }
    var isCustomHueSelected by remember {
        mutableStateOf(!initialIsSystem && matchedPresetHue == null)
    }

    val fallbackSeed = MaterialTheme.colorScheme.primary
    val systemSeedColor = remember(context, fallbackSeed) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                androidx.compose.material3.dynamicLightColorScheme(context).primary
            } catch (_: Exception) { fallbackSeed }
        } else { fallbackSeed }
    }

    val currentSelectedColor = remember(isDefaultColor, hue, systemSeedColor) {
        if (isDefaultColor) systemSeedColor else hueSwatchColor(hue)
    }

    val effectiveStyle = if (isDefaultStyle) M3ColorStyle.TONAL_SPOT else selectedStyle

    val currentDraftTheme = remember(isDefaultColor, isDefaultStyle, currentSelectedColor, effectiveStyle) {
        if (isDefaultColor) AppColorTheme(null, effectiveStyle)
        else AppColorTheme(currentSelectedColor, effectiveStyle)
    }

    var showRewardConfirmDialog by remember { mutableStateOf(false) }
    var isSheetDisposed by remember { mutableStateOf(false) }

    fun applyThemeAndClose() {
        if (isDismissing || isSheetDisposed) return
        isDismissing = true
        coroutineScope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                isSheetVisible = false
                latestOnApplyTheme(currentDraftTheme)
                Toast.makeText(
                    context,
                    context.getString(R.string.theme_toast_applied),
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                isDismissing = false
            }
        }
    }

    val isPremium by BillingManager.isPremium.collectAsStateWithLifecycle()

    LaunchedEffect(isPremium) {
        if (!isPremium) {
            AdManager.preloadRewarded(context)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isSheetDisposed = true
        }
    }

    LaunchedEffect(currentDraftTheme) {
        onPreviewTheme(currentDraftTheme)
    }

    val previewColorScheme = remember(isDefaultColor, currentSelectedColor, effectiveStyle, isDark) {
        if (isDefaultColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (isDark) androidx.compose.material3.dynamicDarkColorScheme(context)
                else androidx.compose.material3.dynamicLightColorScheme(context)
            } catch (_: Exception) {
                generateM3ColorScheme(currentSelectedColor, effectiveStyle, isDark)
            }
        } else {
            generateM3ColorScheme(currentSelectedColor, effectiveStyle, isDark)
        }
    }

    val animatedPrimary by animateColorAsState(
        targetValue = previewColorScheme.primary,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "animatedPrimary"
    )
    val animatedOnPrimary by animateColorAsState(
        targetValue = previewColorScheme.onPrimary,
        animationSpec = motionScheme.defaultEffectsSpec(),
        label = "animatedOnPrimary"
    )

    val rainbowSweep = remember { Brush.sweepGradient(hueSpectrum()) }

    if (showCircularPickerModal) {
        CircularHuePickerDialog(
            currentHue = hue,
            onDismiss = { showCircularPickerModal = false },
            onSelectHue = { selectedHue ->
                hue = selectedHue
                isDefaultColor = false
                isCustomHueSelected = true
                showCircularPickerModal = false
            }
        )
    }

    if (showRewardConfirmDialog) {
        AlertDialog(
            onDismissRequest = {
                showRewardConfirmDialog = false
                latestOnDismiss()
            },
            icon = {
                MaterialSymbol.Outlined.Rounded(
                    icon = "palette",
                    size = 24.dp
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.theme_reward_dialog_title),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(stringResource(R.string.theme_reward_dialog_msg))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRewardConfirmDialog = false
                        val hostActivity = activity
                        if (hostActivity == null) {
                            latestOnDismiss()
                            return@Button
                        }
                        var earned = false
                        AdManager.showRewarded(
                            activity = hostActivity,
                            onRewarded = {
                                earned = true
                                latestOnApplyTheme(currentDraftTheme)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.theme_toast_applied),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onFailedOrDismissed = {
                                if (isSheetDisposed) return@showRewarded
                                if (!earned) {
                                    latestOnDismiss()
                                }
                            }
                        )
                    },
                    shapes = ButtonDefaults.shapes()
                ) {
                    MaterialSymbol.Outlined.Rounded(icon = "play_circle", size = ButtonDefaults.IconSize)
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.btn_watch_ad))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRewardConfirmDialog = false
                    latestOnDismiss()
                }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }

    if (isSheetVisible) {
        ModalBottomSheet(
            onDismissRequest = {
                if (!isDismissing) {
                    isDismissing = true
                    latestOnDismiss()
                }
            },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_theme_color_label),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // ROW 1: Style Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val defaultStyleLabel = stringResource(R.string.theme_style_default)
                    val styleOptions = remember(defaultStyleLabel) {
                        listOf<Pair<M3ColorStyle?, String>>(null to defaultStyleLabel) +
                            M3ColorStyle.entries.map { it to it.displayName }
                    }
                    styleOptions.forEach { (styleOrNull, label) ->
                        val isSelected = if (styleOrNull == null) {
                            isDefaultStyle
                        } else {
                            !isDefaultStyle && selectedStyle == styleOrNull
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                if (styleOrNull == null) {
                                    isDefaultStyle = true
                                } else {
                                    isDefaultStyle = false
                                    selectedStyle = styleOrNull
                                }
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            leadingIcon = {
                                AnimatedVisibility(
                                    visible = isSelected,
                                    enter = fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) +
                                        scaleIn(animationSpec = motionScheme.defaultSpatialSpec()),
                                    exit = fadeOut(animationSpec = motionScheme.fastEffectsSpec()) +
                                        scaleOut(animationSpec = motionScheme.fastSpatialSpec())
                                ) {
                                    MaterialSymbol.Outlined.Rounded(
                                        icon = "check",
                                        size = FilterChipDefaults.IconSize,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            },
                            shapes = FilterChipDefaults.shapes(),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // ROW 2: Color Swatches
                val isCustomActive = !isDefaultColor && (isCustomHueSelected || matchedPresetHue == null)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Swatch: Default/Sistem
                    val defaultCornerRadius by animateDpAsState(
                        targetValue = if (isDefaultColor) 22.dp else 12.dp,
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        label = "defaultCornerRadius"
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(defaultCornerRadius))
                            .background(
                                if (isDefaultColor) MaterialTheme.colorScheme.surfaceContainerHighest
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                isDefaultColor = true
                                isCustomHueSelected = false
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(targetState = isDefaultColor, label = "defaultIconTransition") { selected ->
                            MaterialSymbol.Outlined.Rounded(
                                icon = if (selected) "check" else "format_color_reset",
                                size = 22.dp,
                                tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Swatch: Pelangi -> buka circular picker
                    val customCornerRadius by animateDpAsState(
                        targetValue = if (isCustomActive) 22.dp else 12.dp,
                        animationSpec = motionScheme.defaultSpatialSpec(),
                        label = "customCornerRadius"
                    )
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(customCornerRadius))
                            .background(rainbowSweep)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                showCircularPickerModal = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(targetState = isCustomActive, label = "customCheckTransition") { active ->
                            if (active) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        MaterialSymbol.Outlined.Rounded(
                                            icon = "check",
                                            size = 18.dp,
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Preset swatches
                    PRESET_HUES.forEach { (_, presetHue) ->
                        val isPresetActive = !isDefaultColor && !isCustomHueSelected && matchedPresetHue == presetHue
                        val circleColor = remember(presetHue) { hueSwatchColor(presetHue) }
                        val lightTint = if (isDark) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface
                        val darkTint = if (isDark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
                        val checkTint = if (circleColor.luminance() > 0.45f) darkTint else lightTint
                        val presetCornerRadius by animateDpAsState(
                            targetValue = if (isPresetActive) 22.dp else 12.dp,
                            animationSpec = motionScheme.defaultSpatialSpec(),
                            label = "presetCornerRadius_$presetHue"
                        )
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(presetCornerRadius))
                                .background(circleColor)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    isDefaultColor = false
                                    isCustomHueSelected = false
                                    hue = presetHue
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(targetState = isPresetActive, label = "presetCheckTransition_$presetHue") { active ->
                                if (active) {
                                    MaterialSymbol.Outlined.Rounded(icon = "check", size = 22.dp, tint = checkTint)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                val requiresRewardAd = !isPremium && !isDefaultColor && currentDraftTheme != currentTheme

                // Tombol Terapkan
                Button(
                    onClick = {
                        if (isDismissing) return@Button
                        isDismissing = true
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        coroutineScope.launch {
                            sheetState.hide()
                        }.invokeOnCompletion {
                            if (!sheetState.isVisible) {
                                isSheetVisible = false
                                if (!requiresRewardAd) {
                                    latestOnApplyTheme(currentDraftTheme)
                                    if (isPremium || currentDraftTheme != currentTheme) {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.theme_toast_applied),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                } else {
                                    AdManager.preloadRewarded(context)
                                    showRewardConfirmDialog = true
                                }
                            } else {
                                isDismissing = false
                            }
                        }
                    },
                    enabled = !isDismissing,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = animatedPrimary,
                        contentColor = animatedOnPrimary
                    ),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    MaterialSymbol.Outlined.Rounded(icon = "check", size = ButtonDefaults.IconSize)
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                    Text(
                        text = stringResource(R.string.btn_terapkan),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CircularHuePickerDialog(
    currentHue: Float,
    onDismiss: () -> Unit,
    onSelectHue: (Float) -> Unit
) {
    var tempHue by remember { mutableFloatStateOf(currentHue) }
    val spectrum = remember { hueSpectrum() }
    val previewColor = remember(tempHue) { hueSwatchColor(tempHue) }
    val ringOutlineColor = MaterialTheme.colorScheme.outlineVariant
    val knobBorderColor = MaterialTheme.colorScheme.outline
    val knobCenterColor = MaterialTheme.colorScheme.surface

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.theme_custom_color_picker),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val updateAngle = { pos: Offset ->
                                        val dx = pos.x - size.width / 2f
                                        val dy = pos.y - size.height / 2f
                                        val angle = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f + 360f) % 360f
                                        tempHue = angle
                                    }
                                    updateAngle(down.position)
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val drag = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!drag.pressed) break
                                        drag.consume()
                                        updateAngle(drag.position)
                                    }
                                }
                            }
                    ) {
                        val strokeWidth = 32.dp.toPx()
                        val ringRadius = (size.minDimension - strokeWidth) / 2f
                        val centerOffset = Offset(size.width / 2f, size.height / 2f)
                        rotate(-90f) {
                            drawCircle(
                                brush = Brush.sweepGradient(spectrum),
                                radius = ringRadius,
                                center = centerOffset,
                                style = Stroke(width = strokeWidth)
                            )
                        }
                        drawCircle(
                            color = ringOutlineColor,
                            radius = ringRadius * 0.48f,
                            center = centerOffset,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawCircle(
                            color = previewColor,
                            radius = ringRadius * 0.40f,
                            center = centerOffset
                        )
                        val knobAngleRad = Math.toRadians((tempHue - 90.0)).toFloat()
                        val knobX = centerOffset.x + ringRadius * cos(knobAngleRad)
                        val knobY = centerOffset.y + ringRadius * sin(knobAngleRad)
                        val knobCenter = Offset(knobX, knobY)
                        drawCircle(color = knobBorderColor, radius = 12.dp.toPx(), center = knobCenter)
                        drawCircle(color = knobCenterColor, radius = 10.dp.toPx(), center = knobCenter)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSelectHue(tempHue) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.btn_pilih))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )
}

@Composable
fun ThemeModePickerSheet(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnThemeModeChange by rememberUpdatedState(onThemeModeChange)
    var isDismissing by remember { mutableStateOf(false) }

    fun dismissWithAnimation(afterDismiss: (() -> Unit)? = null) {
        if (isDismissing) return
        isDismissing = true
        coroutineScope.launch {
            sheetState.hide()
        }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                latestOnDismiss()
                afterDismiss?.invoke()
            } else {
                isDismissing = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isDismissing) {
                isDismissing = true
                latestOnDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.theme_dark_light_mode_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 16.dp, start = 4.dp)
            )

            val modes = ThemeMode.entries
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                modes.forEachIndexed { index, mode ->
                    val isSelected = mode == themeMode
                    SegmentedListItem(
                        selected = isSelected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            dismissWithAnimation {
                                latestOnThemeModeChange(mode)
                            }
                        },
                        enabled = !isDismissing,
                        shapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = modes.size
                        ),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        trailingContent = if (isSelected) {
                            {
                                MaterialSymbol.Outlined.Rounded(
                                    icon = "check",
                                    size = 20.dp
                                )
                            }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(mode.labelRes),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findOwnerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findOwnerActivity()
    else -> null
}
