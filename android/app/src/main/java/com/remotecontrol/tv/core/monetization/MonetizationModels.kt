package com.remotecontrol.tv.core.monetization

import kotlin.math.ceil

enum class SubscriptionTier {
    TRIAL,
    FREE,
    PRO_MONTHLY,
    PRO_YEARLY,
    PRO_LIFETIME
}

enum class BillingPlan(val productId: String) {
    MONTHLY(MonetizationConfig.PRODUCT_PRO_MONTHLY),
    YEARLY(MonetizationConfig.PRODUCT_PRO_YEARLY),
    LIFETIME(MonetizationConfig.PRODUCT_PRO_LIFETIME)
}

data class PlanPriceInfo(
    val plan: BillingPlan,
    val formattedPrice: String,
    val hasFreeTrial: Boolean = false,
    val isFromStore: Boolean = false
)

data class EntitlementState(
    val tier: SubscriptionTier = SubscriptionTier.FREE,
    val trialEndEpochMs: Long = 0L,
    val nowEpochMs: Long = System.currentTimeMillis(),
    val prices: Map<BillingPlan, PlanPriceInfo> = MonetizationConfig.defaultPrices(),
    val isStoreReady: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null
) {
    val hasProAccess: Boolean
        get() = tier != SubscriptionTier.FREE

    val showProBadges: Boolean
        get() = tier == SubscriptionTier.TRIAL || tier == SubscriptionTier.FREE

    val showAds: Boolean
        get() = tier == SubscriptionTier.FREE

    val isPaidSubscription: Boolean
        get() = tier == SubscriptionTier.PRO_MONTHLY || tier == SubscriptionTier.PRO_YEARLY

    val isLifetime: Boolean
        get() = tier == SubscriptionTier.PRO_LIFETIME

    val trialDaysRemaining: Int
        get() = if (tier == SubscriptionTier.TRIAL) {
            MonetizationLogic.computeTrialDaysRemaining(trialEndEpochMs, nowEpochMs)
        } else {
            0
        }

    fun formattedPrice(plan: BillingPlan): String =
        prices[plan]?.formattedPrice ?: MonetizationConfig.fallbackPrice(plan)
}

object MonetizationConfig {
    const val PRODUCT_PRO_MONTHLY = "webos_remote_pro_monthly"
    const val PRODUCT_PRO_YEARLY = "webos_remote_pro_yearly"
    const val PRODUCT_PRO_LIFETIME = "webos_remote_pro_lifetime"

    const val TERMS_URL = "https://zu1952.github.io/webOSRemote/#terms"
    const val PRIVACY_URL = "https://zu1952.github.io/webOSRemote/#privacy"
    const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions"

    const val TRIAL_DURATION_DAYS = 7L
    const val MS_PER_DAY = 24L * 60L * 60L * 1000L

    fun fallbackPrice(plan: BillingPlan): String = when (plan) {
        BillingPlan.MONTHLY -> "$1.99"
        BillingPlan.YEARLY -> "$9.99"
        BillingPlan.LIFETIME -> "$19.99"
    }

    fun defaultPrices(): Map<BillingPlan, PlanPriceInfo> = mapOf(
        BillingPlan.MONTHLY to PlanPriceInfo(BillingPlan.MONTHLY, "$1.99", hasFreeTrial = true),
        BillingPlan.YEARLY to PlanPriceInfo(BillingPlan.YEARLY, "$9.99", hasFreeTrial = false),
        BillingPlan.LIFETIME to PlanPriceInfo(BillingPlan.LIFETIME, "$19.99", hasFreeTrial = false)
    )
}

object MonetizationLogic {
    fun computeTrialDaysRemaining(trialEndEpochMs: Long, nowEpochMs: Long): Int {
        if (trialEndEpochMs <= nowEpochMs) return 0
        val remainingMs = (trialEndEpochMs - nowEpochMs).toDouble()
        return ceil(remainingMs / MonetizationConfig.MS_PER_DAY.toDouble())
            .toInt()
            .coerceIn(1, MonetizationConfig.TRIAL_DURATION_DAYS.toInt())
    }

    fun resolveEffectiveTier(
        storedTierRaw: String?,
        trialEndEpochMs: Long,
        nowEpochMs: Long,
        hasActiveLifetimeFromStore: Boolean = false,
        activeSubscriptionProductId: String? = null
    ): SubscriptionTier {
        if (hasActiveLifetimeFromStore) return SubscriptionTier.PRO_LIFETIME
        when (activeSubscriptionProductId) {
            MonetizationConfig.PRODUCT_PRO_YEARLY -> return SubscriptionTier.PRO_YEARLY
            MonetizationConfig.PRODUCT_PRO_MONTHLY -> return SubscriptionTier.PRO_MONTHLY
        }
        val stored = storedTierRaw?.let { raw ->
            runCatching { SubscriptionTier.valueOf(raw) }.getOrNull()
        } ?: SubscriptionTier.FREE

        return when (stored) {
            SubscriptionTier.PRO_LIFETIME -> SubscriptionTier.PRO_LIFETIME
            SubscriptionTier.PRO_YEARLY -> SubscriptionTier.PRO_YEARLY
            SubscriptionTier.PRO_MONTHLY -> SubscriptionTier.PRO_MONTHLY
            SubscriptionTier.TRIAL -> {
                if (trialEndEpochMs > nowEpochMs) SubscriptionTier.TRIAL else SubscriptionTier.FREE
            }
            SubscriptionTier.FREE -> SubscriptionTier.FREE
        }
    }

    fun shouldShowLifetimeCancelReminder(
        previousTier: SubscriptionTier,
        newTier: SubscriptionTier
    ): Boolean {
        if (newTier != SubscriptionTier.PRO_LIFETIME) return false
        return previousTier == SubscriptionTier.TRIAL ||
            previousTier == SubscriptionTier.PRO_MONTHLY ||
            previousTier == SubscriptionTier.PRO_YEARLY
    }
}
