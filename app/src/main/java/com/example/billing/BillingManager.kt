package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PremiumUiState(
    val isPremium: Boolean = false,
    val isAvailable: Boolean = false,
    val formattedPrice: String? = null,
    val isLoading: Boolean = false
)

/**
 * Manages the monthly ad-free Premium subscription via Google Play Billing Library 9.2.1.
 *
 * When `radar_obrenovac_premium_monthly` is not yet configured or active in Play Console,
 * [PremiumUiState.isAvailable] stays `false` so the UI never displays a broken or fake button.
 */
class BillingManager(
    context: Context
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PremiumUiState())
    val state: StateFlow<PremiumUiState> = _state.asStateFlow()

    private var productDetails: ProductDetails? = null
    private var offerToken: String? = null
    private var isConnecting = false

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            refreshState()
            return
        }
        if (isConnecting) return

        isConnecting = true
        _state.update { it.copy(isLoading = true) }

        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                isConnecting = false
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    refreshState()
                } else {
                    _state.update { it.copy(isLoading = false, isAvailable = false) }
                }
            }

            override fun onBillingServiceDisconnected() {
                isConnecting = false
                _state.update { it.copy(isLoading = false) }
            }
        })
    }

    fun refreshState() {
        if (!billingClient.isReady) {
            startConnection()
            return
        }
        queryActiveSubscriptions()
        querySubscriptionDetails()
    }

    private fun querySubscriptionDetails() {
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PREMIUM_SUBSCRIPTION_ID)
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(listOf(product))
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                _state.update { it.copy(isLoading = false, isAvailable = false) }
                return@queryProductDetailsAsync
            }

            val details = queryProductDetailsResult.productDetailsList
                .firstOrNull { it.productId == PREMIUM_SUBSCRIPTION_ID }

            val offer = details?.subscriptionOfferDetails?.firstOrNull()
            val pricePhase = offer?.pricingPhases?.pricingPhaseList
                ?.firstOrNull { it.priceAmountMicros > 0L }
                ?: offer?.pricingPhases?.pricingPhaseList?.lastOrNull()

            productDetails = details
            offerToken = offer?.offerToken

            _state.update {
                it.copy(
                    isLoading = false,
                    isAvailable = details != null && offer != null,
                    formattedPrice = pricePhase?.formattedPrice
                )
            }
        }
    }

    private fun queryActiveSubscriptions() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchasesList ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                return@queryPurchasesAsync
            }
            handlePurchases(purchasesList)
        }
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: List<Purchase>?
    ) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            handlePurchases(purchases)
        } else if (billingResult.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
            queryActiveSubscriptions()
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        var hasActivePremium = false
        for (purchase in purchases) {
            if (
                purchase.products.contains(PREMIUM_SUBSCRIPTION_ID) &&
                purchase.purchaseState == Purchase.PurchaseState.PURCHASED
            ) {
                hasActivePremium = true
                if (!purchase.isAcknowledged) {
                    acknowledge(purchase)
                }
            }
        }
        _state.update { it.copy(isPremium = hasActivePremium) }
    }

    private fun acknowledge(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { _ ->
            // Play retries/reflects state on next queryActiveSubscriptions
        }
    }

    fun launchPurchaseFlow(activity: Activity): Boolean {
        val details = productDetails ?: return false
        val token = offerToken ?: return false
        if (!billingClient.isReady) {
            startConnection()
            return false
        }

        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(token)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        return result.responseCode == BillingClient.BillingResponseCode.OK
    }

    fun destroy() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    companion object {
        const val PREMIUM_SUBSCRIPTION_ID = "radar_obrenovac_premium_monthly"

        fun openManageSubscription(context: Context) {
            val uri = Uri.parse(
                "https://play.google.com/store/account/subscriptions" +
                    "?sku=$PREMIUM_SUBSCRIPTION_ID&package=${context.packageName}"
            )
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                // No Play Store / browser handler available
            }
        }
    }
}
