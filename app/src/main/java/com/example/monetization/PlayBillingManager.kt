package com.example.monetization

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
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ShopProductUi(
    val productId: String,
    val title: String,
    val description: String,
    val fallbackPrice: String,
    val isConsumable: Boolean,
    val badge: String,
    val liveProductDetails: ProductDetails? = null,
)

class PlayBillingManager(
    context: Context,
    private val onVerifiedEntitlement: (productId: String, purchaseToken: String) -> Unit,
    private val onBillingStatusMessage: (String) -> Unit,
) : PurchasesUpdatedListener {

    private val _billingConnected = MutableStateFlow(false)
    val billingConnected: StateFlow<Boolean> = _billingConnected.asStateFlow()

    private val _products = MutableStateFlow(defaultCatalog())
    val products: StateFlow<List<ShopProductUi>> = _products.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryProducts()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _billingConnected.value = true
                    queryProducts()
                    restorePurchases()
                } else {
                    _billingConnected.value = false
                }
            }

            override fun onBillingServiceDisconnected() {
                _billingConnected.value = false
            }
        })
    }

    private fun queryProducts() {
        val productList = defaultCatalog().map { item ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(item.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, detailsList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val map = detailsList.associateBy { it.productId }
                _products.value = defaultCatalog().map { base ->
                    base.copy(liveProductDetails = map[base.productId])
                }
            }
        }
    }

    fun launchPurchase(activity: Activity?, productId: String) {
        if (activity == null) return
        val product = _products.value.firstOrNull { it.productId == productId }
        val details = product?.liveProductDetails
        if (!_billingConnected.value || details == null) {
            onBillingStatusMessage(
                "Google Play Billing product '$productId' is configured in code. Upload to Play Console Internal Testing track and register SKU '$productId' to complete real transactions."
            )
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

    fun restorePurchases() {
        if (!billingClient.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.forEach { handlePurchase(it) }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { handlePurchase(it) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onBillingStatusMessage("Purchase cancelled.")
            }
            else -> {
                onBillingStatusMessage("Play Billing error: ${result.debugMessage}")
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val catalogMap = defaultCatalog().associateBy { it.productId }
        purchase.products.forEach { sku ->
            val isConsumable = catalogMap[sku]?.isConsumable == true
            if (isConsumable) {
                val consumeParams = ConsumeParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.consumeAsync(consumeParams) { res, _ ->
                    if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                        onVerifiedEntitlement(sku, purchase.purchaseToken)
                    }
                }
            } else if (!purchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { res ->
                    if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                        onVerifiedEntitlement(sku, purchase.purchaseToken)
                    }
                }
            } else {
                onVerifiedEntitlement(sku, purchase.purchaseToken)
            }
        }
    }

    fun destroy() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    companion object {
        fun defaultCatalog(): List<ShopProductUi> = listOf(
            ShopProductUi(
                productId = "vip_membership",
                title = "VIP Championship Pass",
                description = "Unlocks Titan Nitro X hypercar + removes all interstitial ads forever.",
                fallbackPrice = "$4.99",
                isConsumable = false,
                badge = "BEST VALUE",
            ),
            ShopProductUi(
                productId = "coins_pack_25k",
                title = "25,000 Racing Coins",
                description = "Instant bankroll boost to unlock supercars & max out upgrades.",
                fallbackPrice = "$2.99",
                isConsumable = true,
                badge = "POPULAR",
            ),
            ShopProductUi(
                productId = "phantom_r_unlock",
                title = "Phantom R Supercar",
                description = "Direct permanent unlock of the 325 KM/H Phantom R Hypercar.",
                fallbackPrice = "$3.99",
                isConsumable = false,
                badge = "HYPERCAR",
            ),
            ShopProductUi(
                productId = "neon_skin_bundle",
                title = "Neon Ad-Free + 5K Coins",
                description = "Removes interstitial ads and grants 5,000 bonus coins.",
                fallbackPrice = "$1.99",
                isConsumable = false,
                badge = "STARTER",
            ),
        )
    }
}
