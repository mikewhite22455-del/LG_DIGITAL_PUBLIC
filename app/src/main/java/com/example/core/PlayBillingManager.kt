package com.example.core

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.ui.screens.BillingCycle
import com.example.ui.screens.MembershipTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Play Console Subscription Product & Base Plan IDs for LG Digital.
 * Configure these exact IDs in Google Play Console -> Monetize with Play -> Products -> Subscriptions.
 */
object LgPlayBillingCatalog {
    const val PRODUCT_PRO = "lg_digital_pro"
    const val PRODUCT_ELITE = "lg_digital_elite"
    const val PRODUCT_FOUNDER_LIFETIME = "lg_digital_founder_lifetime"

    const val BASE_PLAN_PRO_MONTHLY = "pro-monthly"
    const val BASE_PLAN_PRO_ANNUAL = "pro-annual"
    const val BASE_PLAN_ELITE_MONTHLY = "elite-monthly"
    const val BASE_PLAN_ELITE_ANNUAL = "elite-annual"

    val ALL_SUBSCRIPTION_PRODUCT_IDS: List<String> = listOf(
        PRODUCT_PRO,
        PRODUCT_ELITE
    )

    val ALL_ONE_TIME_PRODUCT_IDS: List<String> = listOf(
        PRODUCT_FOUNDER_LIFETIME
    )

    fun productIdFor(tier: MembershipTier): String? = when (tier) {
        MembershipTier.STARTER -> null
        MembershipTier.PRO -> PRODUCT_PRO
        MembershipTier.ELITE -> PRODUCT_ELITE
        MembershipTier.FOUNDER -> PRODUCT_FOUNDER_LIFETIME
    }

    fun basePlanIdFor(tier: MembershipTier, cycle: BillingCycle): String? = when (tier) {
        MembershipTier.STARTER, MembershipTier.FOUNDER -> null
        MembershipTier.PRO -> if (cycle == BillingCycle.ANNUAL) BASE_PLAN_PRO_ANNUAL else BASE_PLAN_PRO_MONTHLY
        MembershipTier.ELITE -> if (cycle == BillingCycle.ANNUAL) BASE_PLAN_ELITE_ANNUAL else BASE_PLAN_ELITE_MONTHLY
    }

    fun tierForProductId(productId: String): MembershipTier = when (productId) {
        PRODUCT_FOUNDER_LIFETIME -> MembershipTier.FOUNDER
        PRODUCT_ELITE -> MembershipTier.ELITE
        PRODUCT_PRO -> MembershipTier.PRO
        else -> MembershipTier.STARTER
    }
}

data class SubscriptionPlanKey(
    val tier: MembershipTier,
    val cycle: BillingCycle
)

data class PlaySubscriptionOffer(
    val tier: MembershipTier,
    val cycle: BillingCycle,
    val productId: String,
    val basePlanId: String,
    val offerToken: String,
    val formattedPrice: String,
    val billingPeriodLabel: String,
    val introOfferLabel: String? = null,
    val productDetails: ProductDetails
)

data class PlayOneTimeOffer(
    val tier: MembershipTier,
    val productId: String,
    val formattedPrice: String,
    val productDetails: ProductDetails
)

enum class PlayBillingConnectionState {
    DISCONNECTED,
    CONNECTING,
    READY,
    UNAVAILABLE
}

data class PlayBillingState(
    val connectionState: PlayBillingConnectionState = PlayBillingConnectionState.DISCONNECTED,
    val isLoadingProducts: Boolean = false,
    val isRefreshingPurchases: Boolean = false,
    val isPurchaseInProgress: Boolean = false,
    val availableOffers: Map<SubscriptionPlanKey, PlaySubscriptionOffer> = emptyMap(),
    val availableOneTimeOffers: Map<MembershipTier, PlayOneTimeOffer> = emptyMap(),
    val activeTier: MembershipTier = MembershipTier.STARTER,
    val activeBillingCycle: BillingCycle? = null,
    val activeProductId: String? = null,
    val activeOrderId: String? = null,
    val activePurchaseToken: String? = null,
    val isAutoRenewing: Boolean = false,
    val isLifetimeOwned: Boolean = false,
    val hasPendingPurchase: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Production Google Play Billing Library 8.x subscription manager for LG Digital.
 * Handles automatic reconnection, localized subscription offer lookup, upgrade/downgrade
 * replacement, purchase acknowledgement, pending purchase states, and restore purchases.
 */
class PlayBillingManager(context: Context) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(PlayBillingState())
    val state: StateFlow<PlayBillingState> = _state.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnectionAndSync() {
        if (billingClient.isReady) {
            querySubscriptionProducts()
            refreshPurchases(userInitiated = false)
            return
        }
        _state.update {
            it.copy(
                connectionState = PlayBillingConnectionState.CONNECTING,
                isLoadingProducts = true,
                errorMessage = null
            )
        }
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingResponseCode.OK) {
                        _state.update {
                            it.copy(
                                connectionState = PlayBillingConnectionState.READY,
                                errorMessage = null
                            )
                        }
                        querySubscriptionProducts()
                        refreshPurchases(userInitiated = false)
                    } else {
                        Log.w(
                            TAG,
                            "Play Billing setup failed: code=${billingResult.responseCode} msg=${billingResult.debugMessage}"
                        )
                        _state.update {
                            it.copy(
                                connectionState = PlayBillingConnectionState.UNAVAILABLE,
                                isLoadingProducts = false,
                                errorMessage = mapBillingError(billingResult)
                            )
                        }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    // enableAutoServiceReconnection() automatically reconnects on next API call.
                    Log.w(TAG, "Play Billing service disconnected; auto-reconnection enabled.")
                    _state.update {
                        it.copy(connectionState = PlayBillingConnectionState.DISCONNECTED)
                    }
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start Play Billing connection", e)
            _state.update {
                it.copy(
                    connectionState = PlayBillingConnectionState.UNAVAILABLE,
                    isLoadingProducts = false,
                    errorMessage = "Google Play Billing is unavailable on this device."
                )
            }
        }
    }

    fun querySubscriptionProducts() {
        _state.update { it.copy(isLoadingProducts = true) }
        val subsProductList = LgPlayBillingCatalog.ALL_SUBSCRIPTION_PRODUCT_IDS.map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(ProductType.SUBS)
                .build()
        }
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(subsProductList)
            .build()

        billingClient.queryProductDetailsAsync(subsParams) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode != BillingResponseCode.OK) {
                Log.w(
                    TAG,
                    "queryProductDetailsAsync(SUBS) failed: code=${billingResult.responseCode} msg=${billingResult.debugMessage}"
                )
                _state.update {
                    it.copy(
                        isLoadingProducts = false,
                        errorMessage = mapBillingError(billingResult)
                    )
                }
                return@queryProductDetailsAsync
            }

            val parsedOffers = buildOfferMap(queryProductDetailsResult.productDetailsList)
            _state.update {
                it.copy(
                    connectionState = PlayBillingConnectionState.READY,
                    availableOffers = parsedOffers,
                    errorMessage = null
                )
            }
            queryOneTimeProducts()
        }
    }

    private fun queryOneTimeProducts() {
        val inAppList = LgPlayBillingCatalog.ALL_ONE_TIME_PRODUCT_IDS.map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(ProductType.INAPP)
                .build()
        }
        val inAppParams = QueryProductDetailsParams.newBuilder()
            .setProductList(inAppList)
            .build()

        billingClient.queryProductDetailsAsync(inAppParams) { billingResult, result ->
            if (billingResult.responseCode == BillingResponseCode.OK) {
                val parsedOneTime = mutableMapOf<MembershipTier, PlayOneTimeOffer>()
                for (details in result.productDetailsList) {
                    val tier = LgPlayBillingCatalog.tierForProductId(details.productId)
                    val formatted = details.oneTimePurchaseOfferDetails?.formattedPrice ?: continue
                    if (tier == MembershipTier.FOUNDER) {
                        parsedOneTime[tier] = PlayOneTimeOffer(
                            tier = tier,
                            productId = details.productId,
                            formattedPrice = formatted,
                            productDetails = details
                        )
                    }
                }
                _state.update {
                    it.copy(
                        isLoadingProducts = false,
                        availableOneTimeOffers = parsedOneTime
                    )
                }
            } else {
                Log.w(
                    TAG,
                    "queryProductDetailsAsync(INAPP) failed: code=${billingResult.responseCode} msg=${billingResult.debugMessage}"
                )
                _state.update { it.copy(isLoadingProducts = false) }
            }
        }
    }

    fun refreshPurchases(userInitiated: Boolean = false) {
        _state.update {
            it.copy(
                isRefreshingPurchases = true,
                statusMessage = if (userInitiated) "Checking Google Play plans & passes..." else it.statusMessage,
                errorMessage = if (userInitiated) null else it.errorMessage
            )
        }
        val subsParams = QueryPurchasesParams.newBuilder()
            .setProductType(ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(subsParams) { subsResult, subsPurchases ->
            if (subsResult.responseCode != BillingResponseCode.OK) {
                Log.w(
                    TAG,
                    "queryPurchasesAsync(SUBS) failed: code=${subsResult.responseCode} msg=${subsResult.debugMessage}"
                )
                _state.update {
                    it.copy(
                        isRefreshingPurchases = false,
                        errorMessage = if (userInitiated) mapBillingError(subsResult) else it.errorMessage
                    )
                }
                return@queryPurchasesAsync
            }

            val inAppParams = QueryPurchasesParams.newBuilder()
                .setProductType(ProductType.INAPP)
                .build()
            billingClient.queryPurchasesAsync(inAppParams) { inAppResult, inAppPurchases ->
                val combined = if (inAppResult.responseCode == BillingResponseCode.OK) {
                    subsPurchases + inAppPurchases
                } else {
                    Log.w(
                        TAG,
                        "queryPurchasesAsync(INAPP) failed: code=${inAppResult.responseCode} msg=${inAppResult.debugMessage}"
                    )
                    subsPurchases
                }
                applyPurchasedEntitlements(combined, userInitiated = userInitiated)
            }
        }
    }

    fun launchSubscriptionPurchase(
        activity: Activity,
        tier: MembershipTier,
        cycle: BillingCycle
    ) {
        if (tier == MembershipTier.STARTER) {
            _state.update {
                it.copy(
                    statusMessage = "Starter Desk is included free — no subscription required.",
                    errorMessage = null
                )
            }
            return
        }

        if (tier == MembershipTier.FOUNDER) {
            val oneTimeOffer = _state.value.availableOneTimeOffers[MembershipTier.FOUNDER]
            if (oneTimeOffer == null) {
                _state.update {
                    it.copy(
                        errorMessage = "Lifetime Founder Pass (${LgPlayBillingCatalog.PRODUCT_FOUNDER_LIFETIME}) is not active in Google Play Console yet. Create it under Monetize with Play → Products → One-time products."
                    )
                }
                return
            }
            val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(oneTimeOffer.productDetails)
                .build()
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productDetailsParams))
                .build()

            _state.update {
                it.copy(
                    isPurchaseInProgress = true,
                    statusMessage = null,
                    errorMessage = null
                )
            }
            val launchResult = billingClient.launchBillingFlow(activity, flowParams)
            if (launchResult.responseCode != BillingResponseCode.OK) {
                Log.w(
                    TAG,
                    "launchBillingFlow(INAPP) failed: code=${launchResult.responseCode} msg=${launchResult.debugMessage}"
                )
                _state.update {
                    it.copy(
                        isPurchaseInProgress = false,
                        errorMessage = mapBillingError(launchResult)
                    )
                }
            }
            return
        }

        val offer = _state.value.availableOffers[SubscriptionPlanKey(tier, cycle)]
        if (offer == null) {
            val expectedProductId = LgPlayBillingCatalog.productIdFor(tier)
            val expectedBasePlan = LgPlayBillingCatalog.basePlanIdFor(tier, cycle)
            _state.update {
                it.copy(
                    errorMessage = "Subscription plan ($expectedProductId / $expectedBasePlan) is not active in Google Play Console yet. Publish the product in Play Console and test from a Play-installed track."
                )
            }
            return
        }

        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(offer.productDetails)
            .setOfferToken(offer.offerToken)
            .build()

        val flowBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))

        val existingToken = _state.value.activePurchaseToken
        val existingProductId = _state.value.activeProductId
        if (!existingToken.isNullOrBlank() &&
            existingProductId != null &&
            existingProductId != LgPlayBillingCatalog.PRODUCT_FOUNDER_LIFETIME
        ) {
            val updateParams = BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                .setOldPurchaseToken(existingToken)
                .setSubscriptionReplacementMode(
                    BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.WITH_TIME_PRORATION
                )
                .build()
            flowBuilder.setSubscriptionUpdateParams(updateParams)
        }

        _state.update {
            it.copy(
                isPurchaseInProgress = true,
                statusMessage = null,
                errorMessage = null
            )
        }

        val launchResult = billingClient.launchBillingFlow(activity, flowBuilder.build())
        if (launchResult.responseCode != BillingResponseCode.OK) {
            Log.w(
                TAG,
                "launchBillingFlow failed: code=${launchResult.responseCode} msg=${launchResult.debugMessage}"
            )
            _state.update {
                it.copy(
                    isPurchaseInProgress = false,
                    errorMessage = mapBillingError(launchResult)
                )
            }
        }
    }

    fun clearBannerMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun destroy() {
        runCatching {
            if (billingClient.isReady) {
                billingClient.endConnection()
            }
        }
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?
    ) {
        when (billingResult.responseCode) {
            BillingResponseCode.OK -> {
                _state.update { it.copy(isPurchaseInProgress = false) }
                if (!purchases.isNullOrEmpty()) {
                    applyPurchasedEntitlements(purchases, userInitiated = true)
                } else {
                    refreshPurchases(userInitiated = false)
                }
            }
            BillingResponseCode.USER_CANCELED -> {
                _state.update {
                    it.copy(
                        isPurchaseInProgress = false,
                        statusMessage = "Google Play checkout canceled. No charge was made.",
                        errorMessage = null
                    )
                }
            }
            BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _state.update {
                    it.copy(
                        isPurchaseInProgress = false,
                        statusMessage = "You already own this subscription — syncing entitlement from Google Play..."
                    )
                }
                refreshPurchases(userInitiated = true)
            }
            else -> {
                Log.w(
                    TAG,
                    "onPurchasesUpdated error: code=${billingResult.responseCode} msg=${billingResult.debugMessage}"
                )
                _state.update {
                    it.copy(
                        isPurchaseInProgress = false,
                        errorMessage = mapBillingError(billingResult)
                    )
                }
            }
        }
    }

    private fun applyPurchasedEntitlements(
        purchases: List<Purchase>,
        userInitiated: Boolean
    ) {
        val pendingExists = purchases.any { it.purchaseState == Purchase.PurchaseState.PENDING }

        // Only grant entitlement for confirmed PURCHASED state (never PENDING).
        val confirmedPurchases = purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }

        // Acknowledge any confirmed, unacknowledged subscription so Google Play does not auto-refund after 3 days.
        confirmedPurchases
            .filter { !it.isAcknowledged }
            .forEach { purchase ->
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { ackResult ->
                    if (ackResult.responseCode == BillingResponseCode.OK) {
                        Log.i(TAG, "Acknowledged Play subscription purchase: ${purchase.orderId}")
                    } else {
                        Log.w(
                            TAG,
                            "Acknowledge purchase failed: code=${ackResult.responseCode} msg=${ackResult.debugMessage}"
                        )
                    }
                }
            }

        // Highest tier wins: Lifetime Founder Pass > Elite > Pro > Starter.
        val bestPurchase = confirmedPurchases
            .mapNotNull { purchase ->
                val matchedProductId = purchase.products.firstOrNull { productId ->
                    LgPlayBillingCatalog.tierForProductId(productId) != MembershipTier.STARTER
                } ?: return@mapNotNull null
                val tier = LgPlayBillingCatalog.tierForProductId(matchedProductId)
                Triple(tier, matchedProductId, purchase)
            }
            .maxByOrNull { (tier, _, _) ->
                when (tier) {
                    MembershipTier.FOUNDER -> 3
                    MembershipTier.ELITE -> 2
                    MembershipTier.PRO -> 1
                    MembershipTier.STARTER -> 0
                }
            }

        if (bestPurchase != null) {
            val (tier, productId, purchase) = bestPurchase
            val isLifetime = tier == MembershipTier.FOUNDER
            val inferredCycle = if (isLifetime) BillingCycle.LIFETIME else inferBillingCycleFromOffers(productId)
            _state.update {
                it.copy(
                    isRefreshingPurchases = false,
                    isPurchaseInProgress = false,
                    activeTier = tier,
                    activeBillingCycle = inferredCycle ?: it.activeBillingCycle,
                    activeProductId = productId,
                    activeOrderId = purchase.orderId,
                    activePurchaseToken = purchase.purchaseToken,
                    isAutoRenewing = if (isLifetime) false else purchase.isAutoRenewing,
                    isLifetimeOwned = isLifetime,
                    hasPendingPurchase = pendingExists,
                    statusMessage = when {
                        pendingExists -> "${tier.title} active. Another payment is still pending in Google Play."
                        userInitiated && isLifetime -> "Lifetime Founder Pass verified with Google Play — all Elite features unlocked forever."
                        userInitiated -> "${tier.title} subscription verified with Google Play."
                        else -> it.statusMessage
                    },
                    errorMessage = null
                )
            }
        } else {
            _state.update {
                it.copy(
                    isRefreshingPurchases = false,
                    isPurchaseInProgress = false,
                    activeTier = MembershipTier.STARTER,
                    activeBillingCycle = null,
                    activeProductId = null,
                    activeOrderId = null,
                    activePurchaseToken = null,
                    isAutoRenewing = false,
                    isLifetimeOwned = false,
                    hasPendingPurchase = pendingExists,
                    statusMessage = when {
                        pendingExists -> "Your Google Play payment is pending confirmation. Access will activate automatically once payment clears."
                        userInitiated -> "No active Google Play subscriptions or passes found for this Google account."
                        else -> it.statusMessage
                    },
                    errorMessage = null
                )
            }
        }
    }

    private fun inferBillingCycleFromOffers(productId: String): BillingCycle? {
        val offersForProduct = _state.value.availableOffers.values.filter { it.productId == productId }
        return if (offersForProduct.size == 1) offersForProduct.first().cycle else null
    }

    private fun buildOfferMap(
        productDetailsList: List<ProductDetails>
    ): Map<SubscriptionPlanKey, PlaySubscriptionOffer> {
        val result = mutableMapOf<SubscriptionPlanKey, PlaySubscriptionOffer>()
        for (details in productDetailsList) {
            val tier = LgPlayBillingCatalog.tierForProductId(details.productId)
            if (tier == MembershipTier.STARTER || tier == MembershipTier.FOUNDER) continue

            val offers = details.subscriptionOfferDetails.orEmpty()
            for (cycle in listOf(BillingCycle.MONTHLY, BillingCycle.ANNUAL)) {
                val preferredBasePlanId = LgPlayBillingCatalog.basePlanIdFor(tier, cycle)
                val targetIsoPeriod = if (cycle == BillingCycle.ANNUAL) "P1Y" else "P1M"

                // 1. Match exact configured basePlanId; prefer eligible trial/intro offer (non-null offerId).
                val exactMatches = offers.filter { it.basePlanId.equals(preferredBasePlanId, ignoreCase = true) }
                // 2. Fallback: match by recurring phase ISO-8601 billing period (P1M / P1Y).
                val periodMatches = if (exactMatches.isEmpty()) {
                    offers.filter { offer ->
                        offer.pricingPhases.pricingPhaseList.lastOrNull()?.billingPeriod == targetIsoPeriod
                    }
                } else {
                    exactMatches
                }

                val chosenOffer = periodMatches.firstOrNull { !it.offerId.isNullOrBlank() }
                    ?: periodMatches.firstOrNull()
                    ?: continue

                val phases = chosenOffer.pricingPhases.pricingPhaseList
                val recurringPhase = phases.lastOrNull() ?: continue
                val introPhase = if (phases.size > 1) phases.firstOrNull() else null

                val introLabel = introPhase?.let { phase ->
                    when {
                        phase.priceAmountMicros == 0L -> "${formatIsoPeriod(phase.billingPeriod)} Free Trial"
                        else -> "Intro ${phase.formattedPrice} / ${formatIsoPeriod(phase.billingPeriod)}"
                    }
                }

                val periodSuffix = when (recurringPhase.billingPeriod) {
                    "P1Y" -> "/ year"
                    "P1M" -> "/ month"
                    "P1W" -> "/ week"
                    else -> "/ ${formatIsoPeriod(recurringPhase.billingPeriod)}"
                }

                result[SubscriptionPlanKey(tier, cycle)] = PlaySubscriptionOffer(
                    tier = tier,
                    cycle = cycle,
                    productId = details.productId,
                    basePlanId = chosenOffer.basePlanId,
                    offerToken = chosenOffer.offerToken,
                    formattedPrice = recurringPhase.formattedPrice,
                    billingPeriodLabel = periodSuffix,
                    introOfferLabel = introLabel,
                    productDetails = details
                )
            }
        }
        return result
    }

    private fun formatIsoPeriod(period: String): String = when (period) {
        "P3D" -> "3-Day"
        "P7D" -> "7-Day"
        "P14D" -> "14-Day"
        "P1W" -> "1-Week"
        "P2W" -> "2-Week"
        "P1M" -> "1-Month"
        "P3M" -> "3-Month"
        "P6M" -> "6-Month"
        "P1Y" -> "1-Year"
        else -> period.removePrefix("P")
    }

    private fun mapBillingError(result: BillingResult): String = when (result.responseCode) {
        BillingResponseCode.BILLING_UNAVAILABLE ->
            "Google Play Billing is unavailable. Make sure you are signed into Google Play Store."
        BillingResponseCode.SERVICE_UNAVAILABLE, BillingResponseCode.NETWORK_ERROR ->
            "Unable to reach Google Play right now. Check your network connection and try again."
        BillingResponseCode.DEVELOPER_ERROR ->
            "Subscription configuration mismatch in Google Play Console."
        BillingResponseCode.ITEM_UNAVAILABLE ->
            "This subscription plan is not currently available in your Google Play region."
        BillingResponseCode.FEATURE_NOT_SUPPORTED ->
            "Subscriptions are not supported by the installed Google Play Store version."
        else ->
            result.debugMessage.ifBlank { "Google Play Billing returned error code ${result.responseCode}." }
    }

    companion object {
        private const val TAG = "PlayBillingManager"
    }
}
