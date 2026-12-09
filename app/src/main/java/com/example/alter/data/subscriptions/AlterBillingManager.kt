package com.example.alter.data.subscriptions

import android.app.Activity
import android.content.Context
import android.util.Log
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

data class PlayBillingUiState(
    val serviceConnected: Boolean = false,
    val storeAvailable: Boolean = false,
    val availableProductIds: Set<String> = emptySet(),
    val storeLabelsByProductId: Map<String, String> = emptyMap(),
    val statusMessage: String = ""
)

/**
 * Google Play Billing SDK integration with server verification submission hook.
 * Client code NEVER elevates paid tiers directly; purchase tokens are acknowledged and submitted
 * to Firestore `/billingVerifications` so backend Play Developer API validation updates `/entitlements/{uid}`.
 */
class AlterBillingManager(
    context: Context,
    private val onPurchaseTokenReadyForServerVerification: (
        productId: String,
        purchaseToken: String,
        orderId: String,
        purchaseState: Int
    ) -> Unit
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val _state = MutableStateFlow(PlayBillingUiState())
    val state: StateFlow<PlayBillingUiState> = _state.asStateFlow()

    private val billingClient: BillingClient? = runCatching<BillingClient> {
        BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .enablePrepaidPlans()
                    .build()
            )
            .build()
    }.getOrNull()

    fun connectAndQuery() {
        val client = billingClient ?: run {
            _state.value = PlayBillingUiState(
                serviceConnected = false,
                storeAvailable = false,
                statusMessage = "Play Store billing service unavailable on this device."
            )
            return
        }
        if (client.isReady) {
            querySubscriptionCatalog(client)
            queryActivePurchases(client)
            return
        }
        runCatching {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.value = _state.value.copy(serviceConnected = true, statusMessage = "")
                        querySubscriptionCatalog(client)
                        queryActivePurchases(client)
                    } else {
                        _state.value = _state.value.copy(
                            serviceConnected = false,
                            storeAvailable = false,
                            statusMessage = "Google Play catalog pending store setup."
                        )
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.value = _state.value.copy(serviceConnected = false)
                }
            })
        }.onFailure { err ->
            Log.w("AlterBilling", "Billing setup skipped: ${err.message}")
            _state.value = _state.value.copy(
                serviceConnected = false,
                storeAvailable = false,
                statusMessage = "Play Store unavailable in this environment."
            )
        }
    }

    private fun querySubscriptionCatalog(client: BillingClient) {
        val productIds = SubscriptionPlan.entries.mapNotNull { it.playProductId }
        if (productIds.isEmpty()) return

        val products = productIds.map { sku ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(sku)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        client.queryProductDetailsAsync(params) { billingResult, productDetailsList ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                _state.value = _state.value.copy(
                    storeAvailable = false,
                    statusMessage = "Play subscription products awaiting Play Console configuration."
                )
                return@queryProductDetailsAsync
            }
            productDetailsMap.clear()
            val labels = mutableMapOf<String, String>()
            for (pd in productDetailsList) {
                productDetailsMap[pd.productId] = pd
                val offerTitle = pd.subscriptionOfferDetails
                    ?.firstOrNull()
                    ?.pricingPhases
                    ?.pricingPhaseList
                    ?.firstOrNull()
                    ?.formattedPrice
                    ?: pd.title
                labels[pd.productId] = offerTitle
            }
            val list = productDetailsList
            _state.value = _state.value.copy(
                storeAvailable = list.isNotEmpty(),
                availableProductIds = productDetailsMap.keys.toSet(),
                storeLabelsByProductId = labels,
                statusMessage = if (list.isEmpty()) {
                    "Subscriptions ready after Play Console SKU activation."
                } else {
                    "Google Play subscription catalog synced."
                }
            )
        }
    }

    fun restorePurchases() {
        val client = billingClient ?: run {
            _state.value = _state.value.copy(statusMessage = "Play Billing unavailable on this device.")
            return
        }
        if (!client.isReady) {
            connectAndQuery()
            return
        }
        queryActivePurchases(client)
    }

    private fun queryActivePurchases(client: BillingClient) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                if (purchases.isEmpty()) {
                    _state.value = _state.value.copy(statusMessage = "No active Play subscriptions found to restore.")
                } else {
                    purchases.forEach(::processPurchase)
                }
            }
        }
    }

    fun launchSubscriptionPurchase(activity: Activity?, plan: SubscriptionPlan): String {
        val productId = plan.playProductId ?: return "Explorer tier is complimentary."
        if (activity == null) return "Unable to open Google Play sheet right now."
        val client = billingClient ?: return "Google Play Billing unavailable on this device."
        if (!client.isReady) {
            connectAndQuery()
            return "Connecting to Google Play Store..."
        }
        val details = productDetailsMap[productId]
            ?: return "${plan.displayName} awaits Play Console SKU activation before checkout."
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            ?: return "No active subscription offer found for ${plan.displayName}."

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        val result = client.launchBillingFlow(activity, flowParams)
        return if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            "Opening Google Play checkout..."
        } else {
            "Checkout could not start right now."
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach(::processPurchase)
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.value = _state.value.copy(statusMessage = "Play checkout cancelled.")
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                billingClient?.let { queryActivePurchases(it) }
            }
            else -> {
                _state.value = _state.value.copy(statusMessage = "Google Play purchase could not be completed.")
            }
        }
    }

    private fun processPurchase(purchase: Purchase) {
        val productId = purchase.products.firstOrNull() ?: return
        val orderId = purchase.orderId ?: "pending_order"
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
            if (!purchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient?.acknowledgePurchase(ackParams) { ackRes ->
                    if (ackRes.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.value = _state.value.copy(statusMessage = "Purchase submitted for server entitlement verification.")
                    }
                }
            }
            onPurchaseTokenReadyForServerVerification(
                productId,
                purchase.purchaseToken,
                orderId,
                purchase.purchaseState
            )
        } else if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            _state.value = _state.value.copy(statusMessage = "Purchase pending payment confirmation.")
            onPurchaseTokenReadyForServerVerification(
                productId,
                purchase.purchaseToken,
                orderId,
                purchase.purchaseState
            )
        }
    }

    fun release() {
        runCatching { billingClient?.endConnection() }
    }
}
