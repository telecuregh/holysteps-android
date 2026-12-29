package com.holysteps.app.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.InAppMessageParams
import com.android.billingclient.api.InAppMessageResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.holysteps.app.data.EntStore.PlayOwned
import com.holysteps.app.data.BillingPeriod
import com.holysteps.app.data.PlanTier
import com.holysteps.app.data.SubscriptionPlan
import com.holysteps.app.data.rankOfProduct
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * Thin, coroutine-friendly wrapper around the real Google Play Billing Library.
 *
 * Owns a single long-lived [BillingClient] connection (with auto-reconnect), queries real
 * [ProductDetails] for every subscription + consumable SKU HolySteps sells, launches the
 * purchase UI, and acknowledges/consumes purchases per Play's rules. Callers (AppViewModel)
 * collect [events] to update local entitlement state — this class never touches DataStore
 * itself, it only reports what Play Billing says is true.
 *
 * Product IDs here MUST exist in Play Console with these exact strings before purchases
 * will resolve to real ProductDetails. [SubscriptionPlan.skuId] is the source of truth for
 * the two subscriptions; shields and lifetime are declared as constants below.
 */
class BillingManager(context: Context) : PurchasesUpdatedListener {

    companion object {
        private const val TAG = "BillingManager"

        // Streak-shield packs: consumable INAPP products, re-purchasable indefinitely.
        const val SKU_SHIELD_1 = "holysteps_shield_pack_1"
        const val SKU_SHIELD_3 = "holysteps_shield_pack_3"
        const val SKU_SHIELD_7 = "holysteps_shield_pack_7"

        private val SHIELD_SKUS = listOf(SKU_SHIELD_1, SKU_SHIELD_3, SKU_SHIELD_7)

        fun shieldCountFor(sku: String): Int = when (sku) {
            SKU_SHIELD_1 -> 1
            SKU_SHIELD_3 -> 3
            SKU_SHIELD_7 -> 7
            else -> 0
        }

        fun skuForShieldCount(count: Int): String = when {
            count <= 1 -> SKU_SHIELD_1
            count <= 3 -> SKU_SHIELD_3
            else -> SKU_SHIELD_7
        }
    }

    /** What AppViewModel should do in response to something Play Billing just told us. */
    sealed class PurchaseEvent {
        /** [tier] is set for the seven plans; [plan] only for the three old single-Premium products, which count as the top plan. */
        data class PremiumUnlocked(val plan: SubscriptionPlan?, val tier: PlanTier?, val productId: String, val purchaseToken: String = "") : PurchaseEvent()
        data class ShieldsGranted(val count: Int) : PurchaseEvent()
        data class Failed(val message: String) : PurchaseEvent()
        data object Cancelled : PurchaseEvent()
        data class Pending(val sku: String?) : PurchaseEvent()
        /** Play reports no active entitlement at all (used to downgrade a lapsed subscriber). */
        data object NoActiveEntitlement : PurchaseEvent()
        /** The silent startup check proved the account owns nothing: end purchased premium, show no message. */
        data object Lapsed : PurchaseEvent()
        /**
         * [fresh] requests feedback for checkout or explicit restore. Only checkout has a [purchasedSku].
         */
        data class PlayPlansOwned(val purchases: List<PlayOwned>, val fresh: Boolean, val purchasedSku: String?) : PurchaseEvent()
    }

    private val appContext = context.applicationContext
    @Volatile private var pendingPair: Set<com.holysteps.app.data.Plan> = emptySet()
    fun ownedPairToken(): String? = ownedPlans[PlayPlans.PAIR]

    // SupervisorJob alone does NOT stop an uncaught exception from a launched
    // child coroutine from crashing the whole app — it only stops sibling
    // coroutines from being cancelled by each other's failure. Without this
    // handler, any unexpected exception anywhere in billing setup (a bad SKU,
    // a Play Store hiccup, a future API misuse) takes the entire process down
    // on launch, exactly like the mixed-product-type bug this scope used to
    // hit. Billing is a nice-to-have at startup, never worth a crash.
    @Volatile private var pendingMessageActivity: java.lang.ref.WeakReference<Activity>? = null

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e ->
            Log.e(TAG, "Unhandled exception in BillingManager coroutine", e)
        }
    )

    private val _events = MutableSharedFlow<PurchaseEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val catalog = kotlinx.coroutines.flow.MutableStateFlow<Map<String, ProductDetails>>(emptyMap())
    val catalogUpdates: kotlinx.coroutines.flow.StateFlow<Map<String, ProductDetails>> = catalog
    private val productDetailsCache get() = catalog.value
    @Volatile private var isReady = false

    // Every plan is a real-money subscription: the seven tier products, plus the three old single-Premium products so
    // people who already subscribed to them are still recognised on restore.
    private val subscriptionSkus: List<String>
        get() = PlanTier.entries.map { it.skuId } + SubscriptionPlan.entries.map { it.skuId }

    /** The four plans and Complete sold through Play Billing outside the US (PlayPlans). */
    private val planSkus: List<String> get() = PlayPlans.PRODUCTS.keys.toList()

    /** Play Billing plans this Play account holds now: productId → purchaseToken (from the last check or purchase). */
    @Volatile private var ownedPlans: Map<String, String> = emptyMap()

    /** Play plans held now other than Complete (launchPlanPurchase replaces at most one of them when buying Complete). */
    /** Whether each plan bought through Play on this Google account renews by itself (Play's own isAutoRenewing). */
    @Volatile var playRenews: Map<com.holysteps.app.data.Plan, Boolean> = emptyMap()
    /** Purchase tokens whose Play signature checked out on this phone (PlaySignature). */
    @Volatile var signedTokens: Set<String> = emptySet()
        private set

    fun ownedSinglePlanCount(): Int = ownedPlans.keys.count { it != "plan_complete" }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .enableAutoServiceReconnection()
        .build()

    init {
        startConnection()
    }

    private fun startConnection() {
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                isReady = billingResult.responseCode == BillingClient.BillingResponseCode.OK
                if (isReady) {
                    scope.launch {
                        refreshProductDetails()
                        restorePurchases()
                    }
                    pendingMessageActivity?.get()?.let { a ->
                        a.runOnUiThread { if (!a.isFinishing && !a.isDestroyed) showPaymentMessages(a) }
                    }
                } else {
                    Log.w(TAG, "Billing setup failed: ${billingResult.debugMessage}")
                }
            }

            override fun onBillingServiceDisconnected() {
                isReady = false
                // enableAutoServiceReconnection() retries automatically; nothing to do here.
            }
        })
    }

    private suspend fun refreshProductDetails() {
        val subsProducts = (subscriptionSkus + planSkus).map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val inAppSkus = SHIELD_SKUS
        val inAppProducts = inAppSkus.map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }

        // Play Billing Library (v6+) requires every product in a single
        // QueryProductDetailsParams to share one ProductType — passing both
        // SUBS and INAPP products in the same setProductList() throws
        // IllegalArgumentException("All products should be of the same
        // product type.") synchronously out of build(), before any try/catch
        // around the query call can see it. Query each type separately and
        // merge the results instead of combining them into one request.
        val found = mutableMapOf<String, ProductDetails>()

        if (subsProducts.isNotEmpty()) {
            try {
                val subsParams = QueryProductDetailsParams.newBuilder()
                    .setProductList(subsProducts)
                    .build()
                val result = billingClient.queryProductDetails(subsParams)
                if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    result.productDetailsList.orEmpty().forEach { found[it.productId] = it }
                } else {
                    Log.w(TAG, "queryProductDetails(SUBS) failed: ${result.billingResult.debugMessage}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "queryProductDetails(SUBS) error", e)
            }
        }

        if (inAppProducts.isNotEmpty()) {
            try {
                val inAppParams = QueryProductDetailsParams.newBuilder()
                    .setProductList(inAppProducts)
                    .build()
                val result = billingClient.queryProductDetails(inAppParams)
                if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    result.productDetailsList.orEmpty().forEach { found[it.productId] = it }
                } else {
                    Log.w(TAG, "queryProductDetails(INAPP) failed: ${result.billingResult.debugMessage}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "queryProductDetails(INAPP) error", e)
            }
        }

        catalog.value = found
    }

    /** Re-queries the store catalog; call if a purchase attempt finds the cache empty. */
    fun refreshCatalogAsync() {
        scope.launch { refreshProductDetails() }
    }

    fun isStoreReady(): Boolean = isReady

    fun productDetailsFor(sku: String): ProductDetails? = productDetailsCache[sku]

    /** Real, store-localized price string for a one-time SKU (streak shields), or null until Play has answered. */
    fun formattedPrice(sku: String): String? {
        val pd = productDetailsCache[sku] ?: return null
        return pd.subscriptionOfferDetails?.firstOrNull()
            ?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
            ?: pd.oneTimePurchaseOfferDetails?.formattedPrice
    }

    private fun offersFor(tier: PlanTier, period: BillingPeriod): List<ProductDetails.SubscriptionOfferDetails> =
        productDetailsCache[tier.skuId]?.subscriptionOfferDetails.orEmpty().filter { it.basePlanId == period.basePlanId }

    private fun recurringPrice(o: ProductDetails.SubscriptionOfferDetails): String? {
        val phases = o.pricingPhases.pricingPhaseList
        return (phases.lastOrNull { it.recurrenceMode == ProductDetails.RecurrenceMode.INFINITE_RECURRING } ?: phases.lastOrNull())?.formattedPrice
    }

    /** The price a plan renews at for [period], in the store's own currency and format, or null until Play has answered. */
    fun formattedPrice(tier: PlanTier, period: BillingPeriod): String? {
        val offers = offersFor(tier, period)
        return (offers.firstOrNull { it.offerId == null } ?: offers.firstOrNull())?.let { recurringPrice(it) }
    }

    /** True when Play is offering this account a free trial on this plan and period (Play only lists offers a person can use). */
    fun hasFreeTrial(tier: PlanTier, period: BillingPeriod): Boolean =
        offersFor(tier, period).any { o -> o.pricingPhases.pricingPhaseList.firstOrNull()?.priceAmountMicros == 0L }

    fun launchPurchase(activity: Activity, tier: PlanTier, period: BillingPeriod) {
        val productDetails = productDetailsCache[tier.skuId]
        val offers = offersFor(tier, period)
        if (productDetails == null || offers.isEmpty()) {
            emitFailed("That plan isn't available from the store yet. Try again in a moment.")
            refreshCatalogAsync()
            return
        }
        // Use the free-trial offer when Play lists one for this account, otherwise the plain monthly or yearly price.
        val offer = offers.firstOrNull { o -> o.pricingPhases.pricingPhaseList.firstOrNull()?.priceAmountMicros == 0L }
            ?: offers.firstOrNull { it.offerId == null }
            ?: offers.first()
        val paramsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
            .setOfferToken(offer.offerToken)
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(paramsBuilder.build()))
            .build()
        billingClient.launchBillingFlow(activity, flowParams).also { result ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK)
                runCatching { com.holysteps.app.data.FeatureUse.checkoutStarted(tier.skuId) }
        }
    }

    private fun planOffer(item: com.holysteps.app.data.WebStore.Item): Pair<ProductDetails, ProductDetails.SubscriptionOfferDetails>? {
        val (product, base) = PlayPlans.forItem(item) ?: return null
        val pd = productDetailsCache[product] ?: return null
        val offers = pd.subscriptionOfferDetails.orEmpty().filter { it.basePlanId == base }
        // The plain monthly or yearly price: HolySteps runs no Play free-trial or intro offers.
        val offer = offers.firstOrNull { it.offerId == null && it.offerToken.isNotBlank() } ?: return null
        val phase = offer.pricingPhases.pricingPhaseList.singleOrNull() ?: return null
        if (phase.recurrenceMode != ProductDetails.RecurrenceMode.INFINITE_RECURRING ||
            phase.priceAmountMicros <= 0L || phase.formattedPrice.isBlank()) return null
        return pd to offer
    }

    /** What Play charges for [item] in this person's currency ("€9.99"), or null until Play has answered (or if Play doesn't sell it). */
    fun formattedPlanPrice(item: com.holysteps.app.data.WebStore.Item): String? = planOffer(item)?.let { recurringPrice(it.second) }

    /**
     * Opens Play's purchase sheet for [item] (Play Billing outside the US). [accountId] is PlayPlans.obfuscatedAccountId
     * of the signed-in account. Moving from monthly to yearly on the same plan, or from one plan up to Complete, replaces
     * the old subscription (the unused time is credited), so nobody pays twice.
     */
    fun launchPlanPurchase(activity: Activity, item: com.holysteps.app.data.WebStore.Item) {
        val found = planOffer(item)
        if (found == null) {
            emitFailed("That plan isn't available from Google Play yet. Try again in a moment.")
            refreshCatalogAsync()
            return
        }
        val (pd, offer) = found
        if (item.isChoice && (item.plans.size != 2 || ownedPlans.isNotEmpty())) {
            emitFailed("Choose two areas or manage your existing subscription first.")
            return
        }
        pendingPair = if (item.isChoice) item.plans else emptySet()
        val owned = ownedPlans
        val oldToken = owned[pd.productId]
            ?: if (pd.productId == "plan_complete") owned.entries.firstOrNull { it.key != "plan_complete" }?.value else null
        val builder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(
                BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd).setOfferToken(offer.offerToken).build()
            ))
        // No account id goes to Play (local-only decision 1): the purchase is checked on this phone, not tied to an account.
        if (oldToken != null) {
            builder.setSubscriptionUpdateParams(
                BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                    .setOldPurchaseToken(oldToken)
                    .setSubscriptionReplacementMode(BillingFlowParams.SubscriptionUpdateParams.ReplacementMode.WITH_TIME_PRORATION)
                    .build()
            )
        }
        billingClient.launchBillingFlow(activity, builder.build()).also { result ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK)
                runCatching { com.holysteps.app.data.FeatureUse.checkoutStarted(pd.productId) }
        }
    }

    fun launchShieldPurchase(activity: Activity, count: Int) {
        val sku = skuForShieldCount(count)
        val productDetails = productDetailsCache[sku]
        if (productDetails == null) {
            emitFailed("Store isn't ready yet — try again in a moment.")
            refreshCatalogAsync()
            return
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(productDetails)
                        .build()
                )
            )
            .build()
        billingClient.launchBillingFlow(activity, flowParams)
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { handlePurchase(it) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                pendingPair = emptySet()
                scope.launch { _events.emit(PurchaseEvent.Cancelled) }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                pendingPair = emptySet()
                scope.launch { restorePurchases(explicit = true) }
            }
            else -> {
                emitFailed(billingResult.debugMessage.ifBlank { "Purchase failed. Please try again." })
            }
        }
    }

    private fun emitFailed(message: String) {
        scope.launch { _events.emit(PurchaseEvent.Failed(message)) }
    }

    private fun planReceipt(sku: String, p: Purchase) =
        PlayOwned(sku, p.purchaseToken, p.isAutoRenewing, sigOk = p.purchaseToken in signedTokens)

    private fun handlePurchase(purchase: Purchase, announcePremium: Boolean = true, fromRestore: Boolean = false) {
        if (PlaySignature.verify(purchase.originalJson, purchase.signature)) {
            signedTokens = signedTokens + purchase.purchaseToken
            runCatching { com.holysteps.app.data.EntStore.noteOrder(appContext, purchase.orderId) }
        } else com.holysteps.app.data.ErrorLog.record("play_signature_unverified", appContext)
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> {
                scope.launch { _events.emit(PurchaseEvent.Pending(purchase.products.firstOrNull { it in planSkus })) }
                return
            }
            Purchase.PurchaseState.PURCHASED -> { /* fall through */ }
            else -> return
        }

        scope.launch {
            val skus = purchase.products
            val subSku = skus.firstOrNull { it in subscriptionSkus }
            val shieldSku = skus.firstOrNull { it in SHIELD_SKUS }
            val planSku = skus.firstOrNull { it in planSkus }

            if (planSku != null) {
                // Acknowledged here, and again by the server if this didn't get through (Play refunds a purchase left
                // unacknowledged for 3 days). The plan itself switches on only when the server has checked it with Google.
                if (!purchase.isAcknowledged) {
                    try {
                        billingClient.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
                    } catch (e: Exception) {
                        Log.e(TAG, "acknowledgePurchase (plan) error", e)
                    }
                }
                if (!fromRestore && planSku == PlayPlans.PAIR && pendingPair.size == 2) {
                    com.holysteps.app.data.EntStore.rememberPair(appContext, purchase.purchaseToken, pendingPair)
                    pendingPair = emptySet()
                }
                if (!fromRestore) ownedPlans = ownedPlans + (planSku to purchase.purchaseToken)
                if (!fromRestore) runCatching { com.holysteps.app.data.FeatureUse.planBought(planSku) }
                if (!fromRestore) _events.emit(PurchaseEvent.PlayPlansOwned(
                    listOf(planReceipt(planSku, purchase)), fresh = true, purchasedSku = planSku))
            }

            if (subSku != null) {
                if (!purchase.isAcknowledged) {
                    try {
                        val ackResult = billingClient.acknowledgePurchase(
                            AcknowledgePurchaseParams.newBuilder()
                                .setPurchaseToken(purchase.purchaseToken)
                                .build()
                        )
                        if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                            Log.w(TAG, "acknowledgePurchase failed: ${ackResult.debugMessage}")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "acknowledgePurchase error", e)
                    }
                }
                if (!fromRestore) runCatching { com.holysteps.app.data.FeatureUse.planBought(subSku) }
                if (announcePremium) {
                    val tier = PlanTier.fromSku(subSku)
                    val plan = SubscriptionPlan.entries.firstOrNull { it.skuId == subSku }
                    if (tier != null || plan != null) _events.emit(PurchaseEvent.PremiumUnlocked(plan, tier, subSku, purchase.purchaseToken))
                }
            }

            if (shieldSku != null) {
                try {
                    val consumeResult = billingClient.consumePurchase(
                        ConsumeParams.newBuilder()
                            .setPurchaseToken(purchase.purchaseToken)
                            .build()
                    )
                    if (consumeResult.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _events.emit(PurchaseEvent.ShieldsGranted(shieldCountFor(shieldSku)))
                    } else {
                        Log.w(TAG, "consumePurchase failed: ${consumeResult.billingResult.debugMessage}")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "consumePurchase error", e)
                }
            }
        }
    }

    /**
     * Re-checks what this Play account currently owns. Called automatically on connect, and
     * exposed for an explicit "Restore Purchases" tap. Emits [PurchaseEvent.NoActiveEntitlement]
     * only when explicitly requested (not on the silent startup pass), so a lapsed subscription
     * is reflected but a brand-new user isn't shown a confusing "nothing to restore" message
     * before they've ever bought anything.
     */
    suspend fun restorePurchases(explicit: Boolean = false) {
        if (!isReady) {
            if (explicit) emitFailed("Can't reach the store right now — check your connection and try again.")
            return
        }
        try {
            val subsResult = billingClient.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
            )
            val inAppResult = billingClient.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
            )
            // A failed query returns an empty list, which must never be read as "owns nothing": that would
            // strip premium from a paying customer because of a bad connection.
            val answered = subsResult.billingResult.responseCode == BillingClient.BillingResponseCode.OK &&
                inAppResult.billingResult.responseCode == BillingClient.BillingResponseCode.OK
            if (!answered) {
                if (explicit) emitFailed("Couldn't check your purchases. Please try again.")
                return
            }
            val all = subsResult.purchasesList + inAppResult.purchasesList
            val active = all.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            val pendingPlan = pendingRestoreSku(
                subsResult.purchasesList.filter { it.purchaseState == Purchase.PurchaseState.PENDING }.flatMap { it.products },
                active.flatMap { it.products }, subscriptionSkus)
            if (pendingPlan != null && explicit) _events.emit(PurchaseEvent.Pending(pendingPlan))
            if (active.isEmpty()) {
                ownedPlans = emptyMap()
                playRenews = emptyMap()
                // Play answered: this Google account owns no plan now. The plans from Play end on this phone.
                _events.emit(PurchaseEvent.PlayPlansOwned(emptyList(), fresh = false, purchasedSku = null))
                _events.emit(if (explicit && pendingPlan == null) PurchaseEvent.NoActiveEntitlement else PurchaseEvent.Lapsed)
                return
            }
            // Everything is acknowledged or consumed, but only the plan that grants the most is announced, so a person
            // who holds two subscriptions (or has changed plan) ends up on the better one, not whichever came last.
            val best = active.filter { p -> p.products.any { it in subscriptionSkus } }
                .maxByOrNull { p -> p.products.maxOf { rankOfProduct(it) } }
            // Nothing active is an older-tier subscription (only plan_* purchases or shield packs): an older tier this
            // phone still remembers has ended, so close it. revokeLapsedSubscription keeps licenses and admin grants,
            // and keeps a Play subscription the server still vouches for (another Google account on this phone).
            if (olderTierLapsed(active.map { it.products }, subscriptionSkus)) _events.emit(PurchaseEvent.Lapsed)
            // Play Billing plans: remembered (for switching plans) and sent to the server together, quietly.
            val plans = active.mapNotNull { p -> p.products.firstOrNull { it in planSkus }?.let { it to p.purchaseToken } }
            ownedPlans = plans.toMap()
            playRenews = planRenewals(active.map { it.products to it.isAutoRenewing })
            if (explicit && (plans.isNotEmpty() || best != null))
                runCatching { com.holysteps.app.data.FeatureUse.count("purchase_restored") }
            active.forEach { handlePurchase(it, announcePremium = it === best, fromRestore = true) }
            // Unrecognized subscriptions (including legacy pairs) cannot prove that a saved plan ended.
            if (plans.isNotEmpty() || subsResult.purchasesList.isEmpty()) {
                val receipts = active.mapNotNull { p -> p.products.firstOrNull { it in planSkus }?.let { planReceipt(it, p) } }
                _events.emit(PurchaseEvent.PlayPlansOwned(receipts, fresh = explicit && plans.isNotEmpty(), purchasedSku = null))
            }
            if (explicit && pendingPlan == null && plans.isEmpty() && best == null) _events.emit(PurchaseEvent.NoActiveEntitlement)
        } catch (e: Exception) {
            Log.e(TAG, "restorePurchases error", e)
            if (explicit) emitFailed("Couldn't check your purchases. Please try again.")
        }
    }

    /**
     * Lets Google Play show its own payment messages (a declined card during the grace period or an account hold) on
     * top of [activity], so a subscriber fixes the card in Play instead of buying a second plan. Play decides whether
     * there is anything to show; nothing happens when the store isn't connected.
     */
    fun showPaymentMessages(activity: Activity) {
        if (!isReady) {
            // Shown once the store connects (see onBillingSetupFinished), if this screen is still there.
            pendingMessageActivity = java.lang.ref.WeakReference(activity)
            return
        }
        pendingMessageActivity = null
        try {
            val params = InAppMessageParams.newBuilder()
                .addInAppMessageCategoryToShow(InAppMessageParams.InAppMessageCategoryId.TRANSACTIONAL)
                .build()
            billingClient.showInAppMessages(activity, params) { result ->
                if (result.responseCode == InAppMessageResult.InAppMessageResponseCode.SUBSCRIPTION_STATUS_UPDATED) {
                    // The person fixed the payment in Play's message: check what they own again.
                    scope.launch { restorePurchases() }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "showInAppMessages error", e)
        }
    }

    fun endConnection() {
        billingClient.endConnection()
    }
}

/**
 * True when none of the active purchases is an older-tier subscription, so any older tier still remembered on the
 * phone has ended. [active] is each active purchase's product list.
 */
internal fun olderTierLapsed(active: List<List<String>>, subscriptionSkus: Collection<String>): Boolean =
    active.none { products -> products.any { it in subscriptionSkus } }

/** Each plan's renewal from the active Play purchases (product ids, auto-renewing): renews if any purchase for it does. */
internal fun planRenewals(active: List<Pair<List<String>, Boolean>>): Map<com.holysteps.app.data.Plan, Boolean> {
    val out = mutableMapOf<com.holysteps.app.data.Plan, Boolean>()
    for ((products, renewing) in active) for (id in products) for (plan in PlayPlans.PRODUCTS[id].orEmpty())
        out[plan] = (out[plan] ?: false) || renewing
    return out
}

/** Show a pending payment on explicit restore unless there is a purchased plan to restore. */
internal fun pendingRestoreSku(pending: List<String>, active: List<String>, legacy: Collection<String>): String? {
    fun recognized(id: String) = PlayPlans.isPlanProduct(id) || id in legacy
    return if (active.any(::recognized)) null else pending.firstOrNull(::recognized)
}
