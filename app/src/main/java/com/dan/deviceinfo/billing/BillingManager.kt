package com.dan.deviceinfo.billing

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.dan.deviceinfo.R
import com.dan.deviceinfo.ads.AdManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object BillingManager {
    // Sesuaikan dengan Product ID One-Time Product di Google Play Console
    const val PREMIUM_PRODUCT_ID = "premium"

    private const val PREFS_NAME = "device_info_billing_prefs"
    private const val KEY_IS_PREMIUM = "is_premium"

    private val mainHandler = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var billingClient: BillingClient? = null

    private val _isPremium = MutableStateFlow(false)
    val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

    private val _productDetails = MutableStateFlow<ProductDetails?>(null)
    val productDetails: StateFlow<ProductDetails?> = _productDetails.asStateFlow()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { purchase -> handlePurchase(purchase) }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                queryPurchases()
            }
        }
    }

    fun initialize(context: Context) {
        val ctx = context.applicationContext
        if (appContext == null) {
            appContext = ctx
            val cached = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_IS_PREMIUM, false)
            _isPremium.value = cached
        }

        if (billingClient != null) return

        val client = BillingClient.newBuilder(ctx)
            .setListener(purchasesUpdatedListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build()
            )
            .enableAutoServiceReconnection()
            .build()

        billingClient = client
        startConnection(client)
    }

    fun refresh() {
        val client = billingClient ?: return
        if (client.isReady) {
            if (_productDetails.value == null) queryProductDetails()
            queryPurchases()
        } else {
            startConnection(client)
        }
    }

    fun getFormattedPrice(details: ProductDetails): String? {
        val offers = details.oneTimePurchaseOfferDetailsList
        val offer = offers?.firstOrNull { it.offerId == PREMIUM_PRODUCT_ID } ?: offers?.firstOrNull()
        return offer?.formattedPrice
    }

    fun launchPurchaseFlow(activity: Activity): BillingResult? {
        val client = billingClient ?: return null
        val details = _productDetails.value
        if (!client.isReady || details == null) {
            refresh()
            return null
        }

        val offers = details.oneTimePurchaseOfferDetailsList
        val offer = offers?.firstOrNull { it.offerId == PREMIUM_PRODUCT_ID } ?: offers?.firstOrNull()
        val offerToken = offer?.offerToken
        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (!offerToken.isNullOrBlank()) {
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        return client.launchBillingFlow(activity, flowParams)
    }

    private fun startConnection(client: BillingClient) {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProductDetails()
                    queryPurchases()
                } else {
                    Log.w("BillingManager", "Billing setup failed: ${billingResult.responseCode} - ${billingResult.debugMessage}")
                }
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private fun queryProductDetails() {
        val client = billingClient ?: return
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PREMIUM_PRODUCT_ID)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        client.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val details = queryProductDetailsResult.productDetailsList
                    .firstOrNull { it.productId == PREMIUM_PRODUCT_ID }
                mainHandler.post {
                    _productDetails.value = details
                }
            } else {
                Log.w("BillingManager", "QueryProductDetails failed: ${billingResult.responseCode} - ${billingResult.debugMessage}")
            }
        }
    }

    private fun queryPurchases() {
        val client = billingClient ?: return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        client.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) return@queryPurchasesAsync

            val ownedPremium = purchases.firstOrNull { purchase ->
                PREMIUM_PRODUCT_ID in purchase.products &&
                    purchase.purchaseState == Purchase.PurchaseState.PURCHASED
            }

            if (ownedPremium != null) {
                handlePurchase(ownedPremium)
            } else {
                setPremium(false)
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (PREMIUM_PRODUCT_ID !in purchase.products) return

        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                val wasAlreadyPremium = _isPremium.value
                setPremium(true)
                if (!wasAlreadyPremium) {
                    appContext?.let { ctx ->
                        mainHandler.post {
                            Toast.makeText(
                                ctx,
                                ctx.getString(R.string.billing_premium_activated),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient?.acknowledgePurchase(ackParams) { }
                }
            }

            Purchase.PurchaseState.PENDING -> {
                appContext?.let { ctx ->
                    mainHandler.post {
                        Toast.makeText(
                            ctx,
                            ctx.getString(R.string.billing_purchase_pending),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    private fun setPremium(enabled: Boolean) {
        mainHandler.post {
            _isPremium.value = enabled
            appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.edit()
                ?.putBoolean(KEY_IS_PREMIUM, enabled)
                ?.apply()
            if (enabled) {
                AdManager.clearAllAds()
            }
        }
    }
}
