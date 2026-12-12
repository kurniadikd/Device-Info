@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.dan.deviceinfo.ui.components

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdManager
import com.dan.deviceinfo.billing.BillingManager
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView

fun LazyListScope.nativeAdSection(
    adUnitId: String,
    addBottomSpacer: Boolean = true
) {
    item(key = "native_ad_$adUnitId") {
        NativeAdSection(
            adUnitId = adUnitId,
            bottomSpacerHeight = if (addBottomSpacer) ListItemDefaults.SegmentedGap else 0.dp
        )
    }
}

@Composable
fun NativeAdSection(
    adUnitId: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    bottomSpacerHeight: Dp = 0.dp
) {
    val isPremium by BillingManager.isPremium.collectAsStateWithLifecycle()
    if (isPremium) return

    val nativeAds by AdManager.nativeAds.collectAsStateWithLifecycle()
    val nativeAd = nativeAds[adUnitId]

    LaunchedEffect(adUnitId) {
        AdManager.ensureNativeAdLoaded(slotKey = adUnitId, prodUnitId = adUnitId)
    }

    AnimatedVisibility(
        visible = nativeAd != null,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
        modifier = modifier.fillMaxWidth()
    ) {
        if (nativeAd != null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CompactNativeAdCard(
                    nativeAd = nativeAd,
                    containerColor = containerColor,
                    modifier = Modifier.fillMaxWidth()
                )
                if (bottomSpacerHeight > 0.dp) {
                    Spacer(modifier = Modifier.height(bottomSpacerHeight))
                }
            }
        }
    }
}

@Composable
private fun CompactNativeAdCard(
    nativeAd: NativeAd,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    val cardShape = ListItemDefaults.segmentedShapes(index = 0, count = 1).shape
    val onSurfaceArgb = colorScheme.onSurface.toArgb()
    val onSurfaceVariantArgb = colorScheme.onSurfaceVariant.toArgb()
    val badgeBgArgb = colorScheme.primaryContainer.toArgb()
    val badgeTextArgb = colorScheme.onPrimaryContainer.toArgb()
    val ctaBgArgb = colorScheme.secondaryContainer.toArgb()
    val ctaTextArgb = colorScheme.onSecondaryContainer.toArgb()
    val mediaBgArgb = colorScheme.surfaceContainerHighest.toArgb()

    Surface(
        shape = cardShape,
        color = containerColor,
        modifier = modifier
    ) {
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { ctx ->
                fun dp(value: Float): Int = (value * density.density).toInt()

                val adView = NativeAdView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                val root = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(16f), dp(12f), dp(16f), dp(12f))
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                val mediaView = MediaView(ctx).apply {
                    imageScaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    layoutParams = LinearLayout.LayoutParams(dp(120f), dp(120f)).apply {
                        marginEnd = dp(12f)
                    }
                }

                val rightCol = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                }

                val headerRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.TOP
                    setPadding(0, 0, dp(24f), 0)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                val iconView = ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10f).toFloat()
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(34f), dp(34f)).apply {
                        marginEnd = dp(10f)
                    }
                }

                val titleCol = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                }

                val headlineView = TextView(ctx).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                }

                val metaRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(2f)
                    }
                }

                val adBadgeView = TextView(ctx).apply {
                    text = ctx.getString(R.string.ad_badge)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setPadding(dp(6f), dp(1.5f), dp(6f), dp(1.5f))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dp(6f)
                    }
                }

                val advertiserView = TextView(ctx).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }

                val bodyView = TextView(ctx).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(6f)
                    }
                }

                val ctaRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(8f)
                    }
                }

                val ctaView = TextView(ctx).apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }

                metaRow.addView(adBadgeView)
                metaRow.addView(advertiserView)
                titleCol.addView(headlineView)
                titleCol.addView(metaRow)
                headerRow.addView(iconView)
                headerRow.addView(titleCol)
                ctaRow.addView(ctaView)

                rightCol.addView(headerRow)
                rightCol.addView(bodyView)
                rightCol.addView(ctaRow)

                root.addView(mediaView)
                root.addView(rightCol)
                adView.addView(root)

                adView.iconView = iconView
                adView.headlineView = headlineView
                adView.advertiserView = advertiserView
                adView.bodyView = bodyView
                adView.callToActionView = ctaView

                adView.tag = CompactNativeAdHolder(
                    iconView = iconView,
                    headlineView = headlineView,
                    adBadgeView = adBadgeView,
                    advertiserView = advertiserView,
                    mediaView = mediaView,
                    bodyView = bodyView,
                    ctaView = ctaView,
                    registeredAd = null
                )
                adView
            },
            update = { adView ->
                val holder = adView.tag as CompactNativeAdHolder

                holder.headlineView.setTextColor(onSurfaceArgb)
                holder.advertiserView.setTextColor(onSurfaceVariantArgb)
                holder.bodyView.setTextColor(onSurfaceVariantArgb)

                holder.adBadgeView.setTextColor(badgeTextArgb)
                holder.adBadgeView.background = GradientDrawable().apply {
                    cornerRadius = 6f * density.density
                    color = ColorStateList.valueOf(badgeBgArgb)
                }

                holder.ctaView.setTextColor(ctaTextArgb)
                holder.ctaView.background = GradientDrawable().apply {
                    cornerRadius = 999f * density.density
                    color = ColorStateList.valueOf(ctaBgArgb)
                }

                holder.mediaView.background = GradientDrawable().apply {
                    cornerRadius = 12f * density.density
                    color = ColorStateList.valueOf(mediaBgArgb)
                }

                if (holder.registeredAd !== nativeAd) {
                    holder.registeredAd = nativeAd
                    holder.headlineView.text = nativeAd.headline.orEmpty()

                    val iconDrawable = nativeAd.icon?.drawable
                    if (iconDrawable != null) {
                        holder.iconView.setImageDrawable(iconDrawable)
                        holder.iconView.visibility = View.VISIBLE
                    } else {
                        holder.iconView.visibility = View.GONE
                    }

                    val adv = nativeAd.advertiser
                    if (!adv.isNullOrBlank()) {
                        holder.advertiserView.text = adv
                        holder.advertiserView.visibility = View.VISIBLE
                    } else {
                        holder.advertiserView.visibility = View.GONE
                    }

                    val body = nativeAd.body
                    if (!body.isNullOrBlank()) {
                        holder.bodyView.text = body
                        holder.bodyView.visibility = View.VISIBLE
                    } else {
                        holder.bodyView.visibility = View.GONE
                    }

                    val cta = nativeAd.callToAction
                    if (!cta.isNullOrBlank()) {
                        holder.ctaView.text = cta
                        holder.ctaView.visibility = View.VISIBLE
                    } else {
                        holder.ctaView.visibility = View.GONE
                    }

                    val hasMedia = nativeAd.mediaContent.hasVideoContent ||
                        nativeAd.mediaContent.aspectRatio > 0f
                    if (hasMedia) {
                        holder.mediaView.visibility = View.VISIBLE
                        adView.registerNativeAd(nativeAd, holder.mediaView)
                    } else {
                        holder.mediaView.visibility = View.GONE
                        adView.registerNativeAd(nativeAd, null)
                    }
                }
            }
        )
    }
}

private class CompactNativeAdHolder(
    val iconView: ImageView,
    val headlineView: TextView,
    val adBadgeView: TextView,
    val advertiserView: TextView,
    val mediaView: MediaView,
    val bodyView: TextView,
    val ctaView: TextView,
    var registeredAd: NativeAd?
)
