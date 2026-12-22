package com.remotecontrol.tv.core.monetization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonetizationModelsTest {

    private val dayMs = MonetizationConfig.MS_PER_DAY
    private val now = 1_700_000_000_000L

    @Test
    fun computeTrialDaysRemaining_handlesBoundaries() {
        assertEquals(0, MonetizationLogic.computeTrialDaysRemaining(now - 1000L, now))
        assertEquals(0, MonetizationLogic.computeTrialDaysRemaining(now, now))
        assertEquals(1, MonetizationLogic.computeTrialDaysRemaining(now + 1000L, now))
        assertEquals(3, MonetizationLogic.computeTrialDaysRemaining(now + 3L * dayMs, now))
        assertEquals(7, MonetizationLogic.computeTrialDaysRemaining(now + 7L * dayMs, now))
        assertEquals(7, MonetizationLogic.computeTrialDaysRemaining(now + 12L * dayMs, now))
    }

    @Test
    fun resolveEffectiveTier_trialActiveAndExpired() {
        assertEquals(
            SubscriptionTier.TRIAL,
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw = SubscriptionTier.TRIAL.name,
                trialEndEpochMs = now + 2L * dayMs,
                nowEpochMs = now
            )
        )
        assertEquals(
            SubscriptionTier.FREE,
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw = SubscriptionTier.TRIAL.name,
                trialEndEpochMs = now - 1L,
                nowEpochMs = now
            )
        )
        assertEquals(
            SubscriptionTier.FREE,
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw = null,
                trialEndEpochMs = now + 5L * dayMs,
                nowEpochMs = now
            )
        )
    }

    @Test
    fun resolveEffectiveTier_storeOverridesLocal() {
        assertEquals(
            SubscriptionTier.PRO_LIFETIME,
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw = SubscriptionTier.FREE.name,
                trialEndEpochMs = 0L,
                nowEpochMs = now,
                hasActiveLifetimeFromStore = true,
                activeSubscriptionProductId = MonetizationConfig.PRODUCT_PRO_MONTHLY
            )
        )
        assertEquals(
            SubscriptionTier.PRO_YEARLY,
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw = SubscriptionTier.FREE.name,
                trialEndEpochMs = 0L,
                nowEpochMs = now,
                activeSubscriptionProductId = MonetizationConfig.PRODUCT_PRO_YEARLY
            )
        )
        assertEquals(
            SubscriptionTier.PRO_MONTHLY,
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw = SubscriptionTier.TRIAL.name,
                trialEndEpochMs = now - 10L,
                nowEpochMs = now,
                activeSubscriptionProductId = MonetizationConfig.PRODUCT_PRO_MONTHLY
            )
        )
    }

    @Test
    fun entitlementFlags_matchTierSpecification() {
        val trial = EntitlementState(
            tier = SubscriptionTier.TRIAL,
            trialEndEpochMs = now + 4L * dayMs,
            nowEpochMs = now
        )
        assertTrue(trial.hasProAccess)
        assertTrue(trial.showProBadges)
        assertFalse(trial.showAds)
        assertFalse(trial.isPaidSubscription)
        assertFalse(trial.isLifetime)
        assertEquals(4, trial.trialDaysRemaining)

        val free = EntitlementState(tier = SubscriptionTier.FREE, nowEpochMs = now)
        assertFalse(free.hasProAccess)
        assertTrue(free.showProBadges)
        assertTrue(free.showAds)
        assertFalse(free.isPaidSubscription)
        assertFalse(free.isLifetime)
        assertEquals(0, free.trialDaysRemaining)

        val monthly = EntitlementState(tier = SubscriptionTier.PRO_MONTHLY, nowEpochMs = now)
        assertTrue(monthly.hasProAccess)
        assertFalse(monthly.showProBadges)
        assertFalse(monthly.showAds)
        assertTrue(monthly.isPaidSubscription)
        assertFalse(monthly.isLifetime)

        val yearly = EntitlementState(tier = SubscriptionTier.PRO_YEARLY, nowEpochMs = now)
        assertTrue(yearly.hasProAccess)
        assertFalse(yearly.showProBadges)
        assertFalse(yearly.showAds)
        assertTrue(yearly.isPaidSubscription)
        assertFalse(yearly.isLifetime)

        val lifetime = EntitlementState(tier = SubscriptionTier.PRO_LIFETIME, nowEpochMs = now)
        assertTrue(lifetime.hasProAccess)
        assertFalse(lifetime.showProBadges)
        assertFalse(lifetime.showAds)
        assertFalse(lifetime.isPaidSubscription)
        assertTrue(lifetime.isLifetime)
    }

    @Test
    fun shouldShowLifetimeCancelReminder_onlyFromActiveSubOrTrial() {
        assertTrue(
            MonetizationLogic.shouldShowLifetimeCancelReminder(
                SubscriptionTier.TRIAL,
                SubscriptionTier.PRO_LIFETIME
            )
        )
        assertTrue(
            MonetizationLogic.shouldShowLifetimeCancelReminder(
                SubscriptionTier.PRO_MONTHLY,
                SubscriptionTier.PRO_LIFETIME
            )
        )
        assertTrue(
            MonetizationLogic.shouldShowLifetimeCancelReminder(
                SubscriptionTier.PRO_YEARLY,
                SubscriptionTier.PRO_LIFETIME
            )
        )
        assertFalse(
            MonetizationLogic.shouldShowLifetimeCancelReminder(
                SubscriptionTier.FREE,
                SubscriptionTier.PRO_LIFETIME
            )
        )
        assertFalse(
            MonetizationLogic.shouldShowLifetimeCancelReminder(
                SubscriptionTier.PRO_LIFETIME,
                SubscriptionTier.PRO_LIFETIME
            )
        )
        assertFalse(
            MonetizationLogic.shouldShowLifetimeCancelReminder(
                SubscriptionTier.PRO_MONTHLY,
                SubscriptionTier.PRO_YEARLY
            )
        )
    }
}
