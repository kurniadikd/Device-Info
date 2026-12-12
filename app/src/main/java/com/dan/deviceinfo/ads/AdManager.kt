package com.dan.deviceinfo.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.dan.deviceinfo.R
import com.dan.deviceinfo.billing.BillingManager
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.rewarded.OnUserEarnedRewardListener
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object AdUnitIds {
    const val APP_ID = "ca-app-pub-4715532100879142~3852009197"
    const val DASHBOARD = "ca-app-pub-4715532100879142/6342248616"
    const val DEVICE = "ca-app-pub-4715532100879142/8432904531"
    const val SYSTEM = "ca-app-pub-4715532100879142/2650415616"
    const val CPU = "ca-app-pub-4715532100879142/4493659521"
    const val BATTERY = "ca-app-pub-4715532100879142/8944361220"
    const val NETWORK = "ca-app-pub-4715532100879142/6398088931"
    const val CONNECTIVITY = "ca-app-pub-4715532100879142/8241332844"
    const val DISPLAY = "ca-app-pub-4715532100879142/5339837333"
    const val MEMORY = "ca-app-pub-4715532100879142/7226412884"
    const val CAMERA = "ca-app-pub-4715532100879142/6134044253"
    const val CODEC = "ca-app-pub-4715532100879142/9171271133"
    const val THERMAL = "ca-app-pub-4715532100879142/8568635909"
    const val SENSORS = "ca-app-pub-4715532100879142/2605862785"
    const val APPS = "ca-app-pub-4715532100879142/9087510651"
    const val TESTS = "ca-app-pub-4715532100879142/3858013519"
    const val SETTINGS = "ca-app-pub-4715532100879142/4186537761"
    const val THEME_REWARDED = "ca-app-pub-4715532100879142/1129450382"
}

object AdManager {
    private const val REWARDED_TEST_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    private const val NATIVE_TEST_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"

    private const val MAX_CACHED_NATIVE_ADS = 16
    private const val AD_CACHE_TTL_MS = 60L * 60L * 1000L
    private const val NATIVE_RETRY_COOLDOWN_MS = 10_000L

    var useTestAd: Boolean = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initStarted = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var isSdkInitialized: Boolean = false

    // ── REWARDED AD STATE ────────────────────────────────────────────────────
    private val currentRewardedUnitId: String
        get() = if (useTestAd) REWARDED_TEST_UNIT_ID else AdUnitIds.THEME_REWARDED

    private var rewardedAd: RewardedAd? = null
    private var rewardedAdLoadedAtMs: Long = 0L
    private var isRewardedLoading = false

    // ── NATIVE AD POOL STATE ─────────────────────────────────────────────────
    private data class CachedNativeEntry(
        val ad: NativeAd,
        val loadedAtMs: Long
    )

    private val nativePool = LinkedHashMap<String, CachedNativeEntry>(16, 0.75f, true)
    private val loadingNativeKeys = HashSet<String>()
    private val failedNativeTimestamps = HashMap<String, Long>()
    private val pendingNativeKeys = LinkedHashMap<String, String>()

    private val _nativeAds = MutableStateFlow<Map<String, NativeAd>>(emptyMap())
    val nativeAds: StateFlow<Map<String, NativeAd>> = _nativeAds.asStateFlow()

    fun initialize(context: Context) {
        if (!initStarted.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        scope.launch {
            MobileAds.initialize(
                appContext,
                InitializationConfig.Builder(AdUnitIds.APP_ID).build()
            ) {
                onSdkInitialized(appContext)
            }
        }
    }

    private fun onSdkInitialized(appContext: Context) {
        mainHandler.post {
            isSdkInitialized = true
            preloadRewarded(appContext)
            if (pendingNativeKeys.isNotEmpty()) {
                val queued = pendingNativeKeys.entries.map { it.key to it.value }
                pendingNativeKeys.clear()
                queued.forEach { (key, unitId) -> ensureNativeAdLoaded(key, unitId) }
            }
        }
    }

    // ── API REWARDED AD ──────────────────────────────────────────────────────

    fun preloadRewarded(context: Context) {
        mainHandler.post {
            if (!isSdkInitialized || BillingManager.isPremium.value) return@post
            val now = System.currentTimeMillis()
            if (rewardedAd != null && now - rewardedAdLoadedAtMs > AD_CACHE_TTL_MS) {
                rewardedAd = null
                rewardedAdLoadedAtMs = 0L
            }
            if (rewardedAd != null || isRewardedLoading) return@post
            isRewardedLoading = true

            val adRequest = AdRequest.Builder(currentRewardedUnitId).build()
            RewardedAd.load(
                adRequest,
                object : AdLoadCallback<RewardedAd> {
                    override fun onAdLoaded(ad: RewardedAd) {
                        mainHandler.post {
                            rewardedAd = ad
                            rewardedAdLoadedAtMs = System.currentTimeMillis()
                            isRewardedLoading = false
                        }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        mainHandler.post {
                            rewardedAd = null
                            rewardedAdLoadedAtMs = 0L
                            isRewardedLoading = false
                        }
                    }
                }
            )
        }
    }

    fun showRewarded(
        activity: Activity,
        onRewarded: () -> Unit,
        onFailedOrDismissed: () -> Unit = {}
    ) {
        val currentAd = rewardedAd
        if (currentAd == null) {
            Toast.makeText(
                activity,
                activity.getString(R.string.ad_not_ready),
                Toast.LENGTH_SHORT
            ).show()
            preloadRewarded(activity)
            onFailedOrDismissed()
            return
        }

        currentAd.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdDismissedFullScreenContent() {
                mainHandler.post {
                    rewardedAd = null
                    rewardedAdLoadedAtMs = 0L
                    preloadRewarded(activity)
                    onFailedOrDismissed()
                }
            }

            override fun onAdFailedToShowFullScreenContent(
                fullScreenContentError: FullScreenContentError
            ) {
                mainHandler.post {
                    rewardedAd = null
                    rewardedAdLoadedAtMs = 0L
                    preloadRewarded(activity)
                    onFailedOrDismissed()
                }
            }
        }

        currentAd.show(
            activity,
            object : OnUserEarnedRewardListener {
                override fun onUserEarnedReward(reward: RewardItem) {
                    mainHandler.post { onRewarded() }
                }
            }
        )
    }

    // ── API NATIVE ADVANCED AD ───────────────────────────────────────────────

    fun ensureNativeAdLoaded(
        slotKey: String,
        prodUnitId: String
    ) {
        mainHandler.post {
            if (BillingManager.isPremium.value) return@post
            val now = System.currentTimeMillis()
            val existing = nativePool[slotKey]
            if (existing != null) {
                if (now - existing.loadedAtMs < AD_CACHE_TTL_MS) {
                    return@post
                }
                nativePool.remove(slotKey)
                existing.ad.destroy()
                publishNativePoolSnapshot()
            }

            if (slotKey in loadingNativeKeys) return@post

            val lastFailed = failedNativeTimestamps[slotKey]
            if (lastFailed != null && (now - lastFailed) < NATIVE_RETRY_COOLDOWN_MS) {
                return@post
            }

            if (!isSdkInitialized) {
                pendingNativeKeys[slotKey] = prodUnitId
                return@post
            }

            loadingNativeKeys.add(slotKey)
            val resolvedUnitId = if (useTestAd) NATIVE_TEST_UNIT_ID else prodUnitId
            val adRequest = NativeAdRequest.Builder(
                resolvedUnitId,
                listOf(NativeAd.NativeAdType.NATIVE)
            ).build()

            NativeAdLoader.load(
                adRequest,
                object : NativeAdLoaderCallback {
                    override fun onNativeAdLoaded(nativeAd: NativeAd) {
                        mainHandler.post {
                            loadingNativeKeys.remove(slotKey)
                            failedNativeTimestamps.remove(slotKey)

                            nativeAd.adEventCallback = object : NativeAdEventCallback {
                                override fun onAdImpression() = Unit
                                override fun onAdClicked() = Unit
                            }

                            nativePool.remove(slotKey)?.ad?.destroy()
                            nativePool[slotKey] = CachedNativeEntry(
                                ad = nativeAd,
                                loadedAtMs = System.currentTimeMillis()
                            )

                            while (nativePool.size > MAX_CACHED_NATIVE_ADS) {
                                val eldestKey = nativePool.keys.firstOrNull { it != slotKey } ?: break
                                nativePool.remove(eldestKey)?.ad?.destroy()
                            }

                            publishNativePoolSnapshot()
                        }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        mainHandler.post {
                            Log.w("AdManager", "Native ad failed ($resolvedUnitId): ${adError.code} - ${adError.message}")
                            loadingNativeKeys.remove(slotKey)
                            failedNativeTimestamps[slotKey] = System.currentTimeMillis()
                        }
                    }
                }
            )
        }
    }

    private fun publishNativePoolSnapshot() {
        _nativeAds.value = nativePool.mapValues { it.value.ad }
    }

    fun clearAllAds() {
        mainHandler.post {
            rewardedAd = null
            rewardedAdLoadedAtMs = 0L
            pendingNativeKeys.clear()
            loadingNativeKeys.clear()
            failedNativeTimestamps.clear()
            nativePool.values.forEach { runCatching { it.ad.destroy() } }
            nativePool.clear()
            publishNativePoolSnapshot()
        }
    }
}
