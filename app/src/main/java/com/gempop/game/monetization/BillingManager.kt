package com.gempop.game.monetization

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.gempop.game.data.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StoreOffer(
    val productId: String,
    val title: String,
    val description: String,
    val fallbackPrice: String,
    val isConsumable: Boolean
)

/**
 * Real Google Play Billing Library v7 integration.
 * Never simulates fake payments: purchases only succeed via verified Google Play Billing callbacks.
 */
class BillingManager(
    context: Context,
    private val repository: GameRepository
) : PurchasesUpdatedListener {

    companion object {
        const val SKU_COINS_SMALL = "gempop_coins_500"
        const val SKU_COINS_LARGE = "gempop_coins_2000"
        const val SKU_BOOSTER_PACK = "gempop_booster_pack"
        const val SKU_REMOVE_ADS = "gempop_remove_ads"
        const val SKU_PREMIUM_BUNDLE = "gempop_premium_bundle"

        val catalog = listOf(
            StoreOffer(SKU_COINS_SMALL, "500 Gold Coins", "Handy pouch of coins for extra boosters.", "$1.99", true),
            StoreOffer(SKU_COINS_LARGE, "2,000 Gold Coins", "Royal treasure chest of coins.", "$4.99", true),
            StoreOffer(SKU_BOOSTER_PACK, "All-Star Booster Pack", "+2 of every single booster type.", "$2.99", true),
            StoreOffer(SKU_REMOVE_ADS, "Remove Optional Ads", "Permanently disables ad prompts.", "$3.99", false),
            StoreOffer(SKU_PREMIUM_BUNDLE, "Royal Crown Bundle", "2,000 Coins + Booster Pack + Remove Ads.", "$7.99", false)
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _productDetails = MutableStateFlow<Map<String, ProductDetails>>(emptyMap())
    val productDetails: StateFlow<Map<String, ProductDetails>> = _productDetails.asStateFlow()

    private val _billingConnected = MutableStateFlow(false)
    val billingConnected: StateFlow<Boolean> = _billingConnected.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    fun startConnection() {
        if (billingClient.isReady) return
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _billingConnected.value = true
                        queryProducts()
                    } else {
                        _billingConnected.value = false
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _billingConnected.value = false
                }
            })
        }
    }

    private fun queryProducts() {
        val productList = catalog.map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _productDetails.value = detailsList.associateBy { it.productId }
            }
        }
    }

    fun launchPurchase(activity: Activity?, productId: String) {
        if (activity == null) {
            _statusMessage.value = "Unable to open Google Play Billing right now."
            return
        }
        if (!billingClient.isReady) {
            _statusMessage.value = "Google Play Billing is unavailable offline or in unlinked builds."
            startConnection()
            return
        }
        val details = _productDetails.value[productId]
        if (details == null) {
            _statusMessage.value = "Store product '$productId' is not configured in Play Console yet."
            return
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build()
                )
            )
            .build()
        billingClient.launchBillingFlow(activity, flowParams)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    handleVerifiedPurchase(purchase)
                }
            }
        } else if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            _statusMessage.value = "Purchase canceled."
        } else {
            _statusMessage.value = "Billing error (${result.responseCode}): ${result.debugMessage}"
        }
    }

    private fun handleVerifiedPurchase(purchase: Purchase) {
        scope.launch {
            for (sku in purchase.products) {
                val offer = catalog.firstOrNull { it.productId == sku }
                if (offer?.isConsumable == true) {
                    val consumeParams = ConsumeParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.consumeAsync(consumeParams) { res, _ ->
                        if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                            scope.launch { fulfillSku(sku) }
                        }
                    }
                } else {
                    if (!purchase.isAcknowledged) {
                        val ackParams = AcknowledgePurchaseParams.newBuilder()
                            .setPurchaseToken(purchase.purchaseToken)
                            .build()
                        billingClient.acknowledgePurchase(ackParams) { res ->
                            if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                                scope.launch { fulfillSku(sku) }
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun fulfillSku(sku: String) {
        when (sku) {
            SKU_COINS_SMALL -> repository.grantPurchasedCoins(500)
            SKU_COINS_LARGE -> repository.grantPurchasedCoins(2000)
            SKU_BOOSTER_PACK -> repository.grantPurchasedBoosterPack()
            SKU_REMOVE_ADS -> repository.markAdsRemoved()
            SKU_PREMIUM_BUNDLE -> {
                repository.grantPurchasedCoins(2000)
                repository.grantPurchasedBoosterPack()
                repository.markAdsRemoved()
            }
        }
        _statusMessage.value = "Purchase verified and unlocked!"
    }

    fun clearMessage() {
        _statusMessage.value = null
    }
}
