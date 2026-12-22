package com.remotecontrol.tv.core.monetization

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
import com.remotecontrol.tv.BuildConfig
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.storage.PairingStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BillingManager(
    context: Context,
    private val store: PairingStore
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val _entitlement = MutableStateFlow(loadInitialEntitlement())
    val entitlement: StateFlow<EntitlementState> = _entitlement.asStateFlow()

    private val _lifetimeCancelReminder = MutableStateFlow(false)
    val lifetimeCancelReminder: StateFlow<Boolean> = _lifetimeCancelReminder.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryProductDetails()
            queryExistingPurchases()
            return
        }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _entitlement.update { it.copy(isStoreReady = true) }
                        queryProductDetails()
                        queryExistingPurchases()
                    } else {
                        Log.w(TAG, "Billing setup failed: ${billingResult.debugMessage}")
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _entitlement.update { it.copy(isStoreReady = false) }
                }
            })
        }.onFailure {
            Log.w(TAG, "Billing startConnection error: ${it.message}")
        }
    }

    fun refreshEntitlement() {
        val now = System.currentTimeMillis()
        val trialEnd = store.getTrialEndEpochMs()
        val resolved = MonetizationLogic.resolveEffectiveTier(
            storedTierRaw = store.getSubscriptionTier(),
            trialEndEpochMs = trialEnd,
            nowEpochMs = now
        )
        if (store.getSubscriptionTier() == SubscriptionTier.TRIAL.name && resolved == SubscriptionTier.FREE) {
            store.saveSubscriptionTier(SubscriptionTier.FREE.name)
        }
        _entitlement.update {
            it.copy(
                tier = resolved,
                trialEndEpochMs = trialEnd,
                nowEpochMs = now
            )
        }
        if (billingClient.isReady) {
            queryExistingPurchases()
        }
    }

    fun continueFree() {
        store.saveSubscriptionTier(SubscriptionTier.FREE.name)
        store.setPaywallOnboardingShown(true)
        _entitlement.update {
            it.copy(
                tier = SubscriptionTier.FREE,
                nowEpochMs = System.currentTimeMillis(),
                isBusy = false,
                errorMessage = null
            )
        }
    }

    fun dismissLifetimeCancelReminder() {
        _lifetimeCancelReminder.value = false
    }

    fun clearError() {
        _entitlement.update { it.copy(errorMessage = null) }
    }

    fun launchPurchase(activity: Activity?, plan: BillingPlan) {
        val details = productDetailsMap[plan.productId]
        if (activity != null && billingClient.isReady && details != null) {
            val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details)
            if (plan != BillingPlan.LIFETIME) {
                val offerToken = selectBestOfferToken(details, preferTrial = (plan == BillingPlan.MONTHLY))
                if (offerToken != null) {
                    productParamsBuilder.setOfferToken(offerToken)
                }
            }
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
                .build()
            _entitlement.update { it.copy(isBusy = true, errorMessage = null) }
            val result = billingClient.launchBillingFlow(activity, flowParams)
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _entitlement.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = AppLocaleManager.tr(
                            ru = "Не удалось открыть оплату (${result.responseCode})",
                            en = "Could not open billing (${result.responseCode})",
                            fr = "Impossible d'ouvrir le paiement (${result.responseCode})",
                            es = "No se pudo abrir el pago (${result.responseCode})",
                            de = "Zahlung konnte nicht geöffnet werden (${result.responseCode})",
                            ar = "تعذر فتح الدفع (${result.responseCode})",
                            zhHant = "無法開啟付款 (${result.responseCode})",
                            ko = "결제를 열 수 없습니다 (${result.responseCode})",
                            ja = "決済を開けませんでした (${result.responseCode})"
                        )
                    )
                }
            }
            return
        }

        if (BuildConfig.DEBUG) {
            applySimulatedPurchase(plan)
            return
        }

        _entitlement.update {
            it.copy(
                errorMessage = AppLocaleManager.tr(
                    ru = "Магазин Google Play недоступен. Попробуйте позже.",
                    en = "Google Play Store is unavailable. Please try again later.",
                    fr = "Google Play Store est indisponible. Réessayez plus tard.",
                    es = "Google Play Store no está disponible. Inténtalo más tarde.",
                    de = "Google Play Store ist nicht verfügbar. Bitte später erneut versuchen.",
                    ar = "متجر Google Play غير متاح حالياً. حاول لاحقاً.",
                    zhHant = "Google Play 商店目前無法使用，請稍後再試。",
                    ko = "Google Play 스토어를 사용할 수 없습니다. 나중에 다시 시도하세요.",
                    ja = "Google Play ストアを利用できません。しばらくしてからお試しください。"
                )
            )
        }
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            startConnection()
            _entitlement.update {
                it.copy(
                    errorMessage = AppLocaleManager.tr(
                        ru = "Подключение к Google Play… Повторите через секунду.",
                        en = "Connecting to Google Play… Please try again in a moment.",
                        fr = "Connexion à Google Play… Réessayez dans un instant.",
                        es = "Conectando con Google Play… Inténtalo de nuevo en un momento.",
                        de = "Verbindung zu Google Play… Bitte gleich erneut versuchen.",
                        ar = "جارٍ الاتصال بـ Google Play… حاول مجدداً بعد قليل.",
                        zhHant = "正在連線至 Google Play… 請稍後重試。",
                        ko = "Google Play에 연결 중… 잠시 후 다시 시도하세요.",
                        ja = "Google Play に接続中… まもなく再試行してください。"
                    )
                )
            }
            return
        }
        _entitlement.update { it.copy(isBusy = true, errorMessage = null) }
        queryExistingPurchases()
    }

    fun endConnection() {
        runCatching {
            if (billingClient.isReady) {
                billingClient.endConnection()
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach(::handlePurchase)
                _entitlement.update { it.copy(isBusy = false, errorMessage = null) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _entitlement.update { it.copy(isBusy = false) }
            }
            else -> {
                _entitlement.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = billingResult.debugMessage.takeIf { m -> m.isNotBlank() }
                    )
                }
            }
        }
    }

    private fun loadInitialEntitlement(): EntitlementState {
        val now = System.currentTimeMillis()
        val trialEnd = store.getTrialEndEpochMs()
        val tier = MonetizationLogic.resolveEffectiveTier(
            storedTierRaw = store.getSubscriptionTier(),
            trialEndEpochMs = trialEnd,
            nowEpochMs = now
        )
        return EntitlementState(
            tier = tier,
            trialEndEpochMs = trialEnd,
            nowEpochMs = now
        )
    }

    private fun applySimulatedPurchase(plan: BillingPlan) {
        val prevTier = _entitlement.value.tier
        val now = System.currentTimeMillis()
        val newTier = when (plan) {
            BillingPlan.MONTHLY -> SubscriptionTier.TRIAL
            BillingPlan.YEARLY -> SubscriptionTier.PRO_YEARLY
            BillingPlan.LIFETIME -> SubscriptionTier.PRO_LIFETIME
        }
        val trialEnd = if (newTier == SubscriptionTier.TRIAL) {
            now + MonetizationConfig.TRIAL_DURATION_DAYS * MonetizationConfig.MS_PER_DAY
        } else {
            store.getTrialEndEpochMs()
        }
        store.saveSubscriptionTier(newTier.name)
        store.saveTrialEndEpochMs(trialEnd)
        store.setPaywallOnboardingShown(true)
        _entitlement.update {
            it.copy(
                tier = newTier,
                trialEndEpochMs = trialEnd,
                nowEpochMs = now,
                isBusy = false,
                errorMessage = null
            )
        }
        if (MonetizationLogic.shouldShowLifetimeCancelReminder(prevTier, newTier)) {
            _lifetimeCancelReminder.value = true
        }
    }

    private fun queryProductDetails() {
        val subsProducts = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(MonetizationConfig.PRODUCT_PRO_MONTHLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(MonetizationConfig.PRODUCT_PRO_YEARLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )
        billingClient.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(subsProducts).build()
        ) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                updateProductDetails(detailsList)
            }
        }

        val inAppProducts = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(MonetizationConfig.PRODUCT_PRO_LIFETIME)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        billingClient.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(inAppProducts).build()
        ) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                updateProductDetails(detailsList)
            }
        }
    }

    private fun updateProductDetails(detailsList: List<ProductDetails>) {
        val updatedPrices = _entitlement.value.prices.toMutableMap()
        for (details in detailsList) {
            productDetailsMap[details.productId] = details
            when (details.productId) {
                MonetizationConfig.PRODUCT_PRO_MONTHLY -> {
                    val price = extractRecurringPrice(details)
                    val hasTrial = hasFreeTrialOffer(details)
                    if (price != null) {
                        updatedPrices[BillingPlan.MONTHLY] = PlanPriceInfo(
                            plan = BillingPlan.MONTHLY,
                            formattedPrice = price,
                            hasFreeTrial = hasTrial,
                            isFromStore = true
                        )
                    }
                }
                MonetizationConfig.PRODUCT_PRO_YEARLY -> {
                    val price = extractRecurringPrice(details)
                    if (price != null) {
                        updatedPrices[BillingPlan.YEARLY] = PlanPriceInfo(
                            plan = BillingPlan.YEARLY,
                            formattedPrice = price,
                            hasFreeTrial = false,
                            isFromStore = true
                        )
                    }
                }
                MonetizationConfig.PRODUCT_PRO_LIFETIME -> {
                    val price = details.oneTimePurchaseOfferDetails?.formattedPrice
                    if (price != null) {
                        updatedPrices[BillingPlan.LIFETIME] = PlanPriceInfo(
                            plan = BillingPlan.LIFETIME,
                            formattedPrice = price,
                            hasFreeTrial = false,
                            isFromStore = true
                        )
                    }
                }
            }
        }
        _entitlement.update { it.copy(prices = updatedPrices) }
    }

    private fun queryExistingPurchases() {
        var foundLifetime = false
        var activeSubProductId: String? = null

        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        ) { inAppResult, inAppPurchases ->
            if (inAppResult.responseCode == BillingClient.BillingResponseCode.OK) {
                for (purchase in inAppPurchases) {
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                        purchase.products.contains(MonetizationConfig.PRODUCT_PRO_LIFETIME)
                    ) {
                        foundLifetime = true
                        acknowledgeIfNeeded(purchase)
                    }
                }
            }

            billingClient.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
            ) { subsResult, subsPurchases ->
                if (subsResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    for (purchase in subsPurchases) {
                        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                            when {
                                purchase.products.contains(MonetizationConfig.PRODUCT_PRO_YEARLY) -> {
                                    activeSubProductId = MonetizationConfig.PRODUCT_PRO_YEARLY
                                }
                                purchase.products.contains(MonetizationConfig.PRODUCT_PRO_MONTHLY) -> {
                                    if (activeSubProductId == null) {
                                        activeSubProductId = MonetizationConfig.PRODUCT_PRO_MONTHLY
                                    }
                                }
                            }
                            acknowledgeIfNeeded(purchase)
                        }
                    }
                }
                val now = System.currentTimeMillis()
                val trialEnd = store.getTrialEndEpochMs()
                val resolved = MonetizationLogic.resolveEffectiveTier(
                    storedTierRaw = store.getSubscriptionTier(),
                    trialEndEpochMs = trialEnd,
                    nowEpochMs = now,
                    hasActiveLifetimeFromStore = foundLifetime,
                    activeSubscriptionProductId = activeSubProductId
                )
                if (foundLifetime || activeSubProductId != null || resolved == SubscriptionTier.FREE) {
                    store.saveSubscriptionTier(resolved.name)
                }
                _entitlement.update {
                    it.copy(
                        tier = resolved,
                        trialEndEpochMs = trialEnd,
                        nowEpochMs = now,
                        isBusy = false
                    )
                }
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        acknowledgeIfNeeded(purchase)

        val prevTier = _entitlement.value.tier
        val now = System.currentTimeMillis()
        val newTier = when {
            purchase.products.contains(MonetizationConfig.PRODUCT_PRO_LIFETIME) -> SubscriptionTier.PRO_LIFETIME
            purchase.products.contains(MonetizationConfig.PRODUCT_PRO_YEARLY) -> SubscriptionTier.PRO_YEARLY
            purchase.products.contains(MonetizationConfig.PRODUCT_PRO_MONTHLY) -> {
                val monthlyDetails = productDetailsMap[MonetizationConfig.PRODUCT_PRO_MONTHLY]
                if (monthlyDetails != null && hasFreeTrialOffer(monthlyDetails)) {
                    SubscriptionTier.TRIAL
                } else {
                    SubscriptionTier.PRO_MONTHLY
                }
            }
            else -> return
        }
        val trialEnd = if (newTier == SubscriptionTier.TRIAL) {
            now + MonetizationConfig.TRIAL_DURATION_DAYS * MonetizationConfig.MS_PER_DAY
        } else {
            store.getTrialEndEpochMs()
        }
        store.saveSubscriptionTier(newTier.name)
        store.saveTrialEndEpochMs(trialEnd)
        store.setPaywallOnboardingShown(true)
        _entitlement.update {
            it.copy(
                tier = newTier,
                trialEndEpochMs = trialEnd,
                nowEpochMs = now,
                isBusy = false,
                errorMessage = null
            )
        }
        if (MonetizationLogic.shouldShowLifetimeCancelReminder(prevTier, newTier)) {
            _lifetimeCancelReminder.value = true
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { result ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "Acknowledge failed: ${result.debugMessage}")
            }
        }
    }

    private fun selectBestOfferToken(details: ProductDetails, preferTrial: Boolean): String? {
        val offers = details.subscriptionOfferDetails ?: return null
        if (preferTrial) {
            val trialOffer = offers.firstOrNull { offer ->
                offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
            }
            if (trialOffer != null) return trialOffer.offerToken
        }
        return offers.firstOrNull()?.offerToken
    }

    private fun hasFreeTrialOffer(details: ProductDetails): Boolean =
        details.subscriptionOfferDetails?.any { offer ->
            offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
        } == true

    private fun extractRecurringPrice(details: ProductDetails): String? {
        val offers = details.subscriptionOfferDetails ?: return null
        for (offer in offers) {
            val paidPhase = offer.pricingPhases.pricingPhaseList.lastOrNull { it.priceAmountMicros > 0L }
            if (paidPhase != null && paidPhase.formattedPrice.isNotBlank()) {
                return paidPhase.formattedPrice
            }
        }
        return null
    }

    companion object {
        private const val TAG = "BillingManager"
    }
}
