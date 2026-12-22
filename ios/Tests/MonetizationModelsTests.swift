import XCTest
@testable import SmartTVRemote

final class MonetizationModelsTests: XCTestCase {
    private let dayMs = MonetizationConfig.msPerDay
    private let now: Int64 = 1_700_000_000_000

    func testComputeTrialDaysRemainingBoundaries() {
        XCTAssertEqual(MonetizationLogic.computeTrialDaysRemaining(trialEndEpochMs: now - 1_000, nowEpochMs: now), 0)
        XCTAssertEqual(MonetizationLogic.computeTrialDaysRemaining(trialEndEpochMs: now, nowEpochMs: now), 0)
        XCTAssertEqual(MonetizationLogic.computeTrialDaysRemaining(trialEndEpochMs: now + 1_000, nowEpochMs: now), 1)
        XCTAssertEqual(MonetizationLogic.computeTrialDaysRemaining(trialEndEpochMs: now + 3 * dayMs, nowEpochMs: now), 3)
        XCTAssertEqual(MonetizationLogic.computeTrialDaysRemaining(trialEndEpochMs: now + 7 * dayMs, nowEpochMs: now), 7)
        XCTAssertEqual(MonetizationLogic.computeTrialDaysRemaining(trialEndEpochMs: now + 12 * dayMs, nowEpochMs: now), 7)
    }

    func testResolveEffectiveTierTrialActiveAndExpired() {
        XCTAssertEqual(
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw: SubscriptionTier.trial.rawValue,
                trialEndEpochMs: now + 2 * dayMs,
                nowEpochMs: now
            ),
            .trial
        )
        XCTAssertEqual(
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw: SubscriptionTier.trial.rawValue,
                trialEndEpochMs: now - 1,
                nowEpochMs: now
            ),
            .free
        )
        XCTAssertEqual(
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw: nil,
                trialEndEpochMs: now + 5 * dayMs,
                nowEpochMs: now
            ),
            .free
        )
    }

    func testResolveEffectiveTierStoreOverridesLocal() {
        XCTAssertEqual(
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw: SubscriptionTier.free.rawValue,
                trialEndEpochMs: 0,
                nowEpochMs: now,
                hasActiveLifetimeFromStore: true,
                activeSubscriptionProductId: MonetizationConfig.productProMonthly
            ),
            .proLifetime
        )
        XCTAssertEqual(
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw: SubscriptionTier.free.rawValue,
                trialEndEpochMs: 0,
                nowEpochMs: now,
                activeSubscriptionProductId: MonetizationConfig.productProYearly
            ),
            .proYearly
        )
        XCTAssertEqual(
            MonetizationLogic.resolveEffectiveTier(
                storedTierRaw: SubscriptionTier.trial.rawValue,
                trialEndEpochMs: now - 10,
                nowEpochMs: now,
                activeSubscriptionProductId: MonetizationConfig.productProMonthly
            ),
            .proMonthly
        )
    }

    func testEntitlementFlagsMatchTierSpecification() {
        let trial = EntitlementState(
            tier: .trial,
            trialEndEpochMs: now + 4 * dayMs,
            nowEpochMs: now
        )
        XCTAssertTrue(trial.hasProAccess)
        XCTAssertTrue(trial.showProBadges)
        XCTAssertFalse(trial.showAds)
        XCTAssertFalse(trial.isPaidSubscription)
        XCTAssertFalse(trial.isLifetime)
        XCTAssertEqual(trial.trialDaysRemaining, 4)

        let free = EntitlementState(tier: .free, nowEpochMs: now)
        XCTAssertFalse(free.hasProAccess)
        XCTAssertTrue(free.showProBadges)
        XCTAssertTrue(free.showAds)
        XCTAssertFalse(free.isPaidSubscription)
        XCTAssertFalse(free.isLifetime)
        XCTAssertEqual(free.trialDaysRemaining, 0)

        let monthly = EntitlementState(tier: .proMonthly, nowEpochMs: now)
        XCTAssertTrue(monthly.hasProAccess)
        XCTAssertFalse(monthly.showProBadges)
        XCTAssertFalse(monthly.showAds)
        XCTAssertTrue(monthly.isPaidSubscription)
        XCTAssertFalse(monthly.isLifetime)

        let yearly = EntitlementState(tier: .proYearly, nowEpochMs: now)
        XCTAssertTrue(yearly.hasProAccess)
        XCTAssertFalse(yearly.showProBadges)
        XCTAssertFalse(yearly.showAds)
        XCTAssertTrue(yearly.isPaidSubscription)
        XCTAssertFalse(yearly.isLifetime)

        let lifetime = EntitlementState(tier: .proLifetime, nowEpochMs: now)
        XCTAssertTrue(lifetime.hasProAccess)
        XCTAssertFalse(lifetime.showProBadges)
        XCTAssertFalse(lifetime.showAds)
        XCTAssertFalse(lifetime.isPaidSubscription)
        XCTAssertTrue(lifetime.isLifetime)
    }

    func testShouldShowLifetimeCancelReminder() {
        XCTAssertTrue(MonetizationLogic.shouldShowLifetimeCancelReminder(previousTier: .trial, newTier: .proLifetime))
        XCTAssertTrue(MonetizationLogic.shouldShowLifetimeCancelReminder(previousTier: .proMonthly, newTier: .proLifetime))
        XCTAssertTrue(MonetizationLogic.shouldShowLifetimeCancelReminder(previousTier: .proYearly, newTier: .proLifetime))
        XCTAssertFalse(MonetizationLogic.shouldShowLifetimeCancelReminder(previousTier: .free, newTier: .proLifetime))
        XCTAssertFalse(MonetizationLogic.shouldShowLifetimeCancelReminder(previousTier: .proLifetime, newTier: .proLifetime))
        XCTAssertFalse(MonetizationLogic.shouldShowLifetimeCancelReminder(previousTier: .proMonthly, newTier: .proYearly))
    }
}
