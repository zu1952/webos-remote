import Foundation

enum SubscriptionTier: String, Codable, Equatable {
    case trial = "TRIAL"
    case free = "FREE"
    case proMonthly = "PRO_MONTHLY"
    case proYearly = "PRO_YEARLY"
    case proLifetime = "PRO_LIFETIME"
}

enum BillingPlan: String, CaseIterable, Identifiable {
    case monthly
    case yearly
    case lifetime

    var id: String { rawValue }

    var productId: String {
        switch self {
        case .monthly: return MonetizationConfig.productProMonthly
        case .yearly: return MonetizationConfig.productProYearly
        case .lifetime: return MonetizationConfig.productProLifetime
        }
    }
}

struct PlanPriceInfo: Equatable {
    let plan: BillingPlan
    let formattedPrice: String
    var hasFreeTrial: Bool = false
    var isFromStore: Bool = false
}

struct EntitlementState: Equatable {
    var tier: SubscriptionTier = .free
    var trialEndEpochMs: Int64 = 0
    var nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    var prices: [BillingPlan: PlanPriceInfo] = MonetizationConfig.defaultPrices()
    var isStoreReady: Bool = false
    var isBusy: Bool = false
    var errorMessage: String? = nil

    var hasProAccess: Bool { tier != .free }
    var showProBadges: Bool { tier == .trial || tier == .free }
    var showAds: Bool { tier == .free }
    var isPaidSubscription: Bool { tier == .proMonthly || tier == .proYearly }
    var isLifetime: Bool { tier == .proLifetime }

    var trialDaysRemaining: Int {
        guard tier == .trial else { return 0 }
        return MonetizationLogic.computeTrialDaysRemaining(
            trialEndEpochMs: trialEndEpochMs,
            nowEpochMs: nowEpochMs
        )
    }

    func formattedPrice(_ plan: BillingPlan) -> String {
        prices[plan]?.formattedPrice ?? MonetizationConfig.fallbackPrice(plan)
    }
}

enum MonetizationConfig {
    static let productProMonthly = "webos_remote_pro_monthly"
    static let productProYearly = "webos_remote_pro_yearly"
    static let productProLifetime = "webos_remote_pro_lifetime"

    static let termsUrl = URL(string: "https://zu1952.github.io/webOSRemote/#terms")!
    static let privacyUrl = URL(string: "https://zu1952.github.io/webOSRemote/#privacy")!
    static let appStoreSubscriptionsUrl = URL(string: "https://apps.apple.com/account/subscriptions")!

    static let trialDurationDays: Int64 = 7
    static let msPerDay: Int64 = 24 * 60 * 60 * 1000

    static func fallbackPrice(_ plan: BillingPlan) -> String {
        switch plan {
        case .monthly: return "$1.99"
        case .yearly: return "$9.99"
        case .lifetime: return "$19.99"
        }
    }

    static func defaultPrices() -> [BillingPlan: PlanPriceInfo] {
        [
            .monthly: PlanPriceInfo(plan: .monthly, formattedPrice: "$1.99", hasFreeTrial: true),
            .yearly: PlanPriceInfo(plan: .yearly, formattedPrice: "$9.99", hasFreeTrial: false),
            .lifetime: PlanPriceInfo(plan: .lifetime, formattedPrice: "$19.99", hasFreeTrial: false)
        ]
    }
}

enum MonetizationLogic {
    static func computeTrialDaysRemaining(trialEndEpochMs: Int64, nowEpochMs: Int64) -> Int {
        guard trialEndEpochMs > nowEpochMs else { return 0 }
        let remainingMs = Double(trialEndEpochMs - nowEpochMs)
        let days = Int(ceil(remainingMs / Double(MonetizationConfig.msPerDay)))
        return min(max(days, 1), Int(MonetizationConfig.trialDurationDays))
    }

    static func resolveEffectiveTier(
        storedTierRaw: String?,
        trialEndEpochMs: Int64,
        nowEpochMs: Int64,
        hasActiveLifetimeFromStore: Bool = false,
        activeSubscriptionProductId: String? = nil
    ) -> SubscriptionTier {
        if hasActiveLifetimeFromStore { return .proLifetime }
        if activeSubscriptionProductId == MonetizationConfig.productProYearly { return .proYearly }
        if activeSubscriptionProductId == MonetizationConfig.productProMonthly { return .proMonthly }

        let stored = storedTierRaw.flatMap { SubscriptionTier(rawValue: $0) } ?? .free
        switch stored {
        case .proLifetime: return .proLifetime
        case .proYearly: return .proYearly
        case .proMonthly: return .proMonthly
        case .trial:
            return trialEndEpochMs > nowEpochMs ? .trial : .free
        case .free:
            return .free
        }
    }

    static func shouldShowLifetimeCancelReminder(
        previousTier: SubscriptionTier,
        newTier: SubscriptionTier
    ) -> Bool {
        guard newTier == .proLifetime else { return false }
        return previousTier == .trial || previousTier == .proMonthly || previousTier == .proYearly
    }
}
