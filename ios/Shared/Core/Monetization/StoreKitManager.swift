import Combine
import Foundation
import StoreKit

@MainActor
final class StoreKitManager: ObservableObject {
    @Published private(set) var entitlement: EntitlementState
    @Published var lifetimeCancelReminderVisible: Bool = false

    private let store: PairingStore
    private var productsById: [String: Product] = [:]
    private var updatesTask: Task<Void, Never>?

    init(store: PairingStore) {
        self.store = store
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let trialEnd = store.getTrialEndEpochMs()
        let tier = MonetizationLogic.resolveEffectiveTier(
            storedTierRaw: store.getSubscriptionTier(),
            trialEndEpochMs: trialEnd,
            nowEpochMs: now
        )
        self.entitlement = EntitlementState(
            tier: tier,
            trialEndEpochMs: trialEnd,
            nowEpochMs: now
        )
    }

    deinit {
        updatesTask?.cancel()
    }

    func start() {
        guard updatesTask == nil else { return }
        updatesTask = Task { [weak self] in
            for await result in Transaction.updates {
                if case .verified(let transaction) = result {
                    await self?.applyVerifiedTransaction(transaction)
                    await transaction.finish()
                }
            }
        }
        Task { [weak self] in
            await self?.loadProducts()
            await self?.refreshEntitlement()
        }
    }

    func loadProducts() async {
        let ids = [
            MonetizationConfig.productProMonthly,
            MonetizationConfig.productProYearly,
            MonetizationConfig.productProLifetime
        ]
        do {
            let products = try await Product.products(for: ids)
            var updatedPrices = entitlement.prices
            for product in products {
                productsById[product.id] = product
                switch product.id {
                case MonetizationConfig.productProMonthly:
                    let hasTrial = product.subscription?.introductoryOffer?.paymentMode == .freeTrial
                    updatedPrices[.monthly] = PlanPriceInfo(
                        plan: .monthly,
                        formattedPrice: product.displayPrice,
                        hasFreeTrial: hasTrial,
                        isFromStore: true
                    )
                case MonetizationConfig.productProYearly:
                    updatedPrices[.yearly] = PlanPriceInfo(
                        plan: .yearly,
                        formattedPrice: product.displayPrice,
                        hasFreeTrial: false,
                        isFromStore: true
                    )
                case MonetizationConfig.productProLifetime:
                    updatedPrices[.lifetime] = PlanPriceInfo(
                        plan: .lifetime,
                        formattedPrice: product.displayPrice,
                        hasFreeTrial: false,
                        isFromStore: true
                    )
                default:
                    break
                }
            }
            entitlement.prices = updatedPrices
            entitlement.isStoreReady = !products.isEmpty
        } catch {
            entitlement.isStoreReady = false
        }
    }

    func refreshEntitlement() async {
        var foundLifetime = false
        var activeSubId: String? = nil

        for await result in Transaction.currentEntitlements {
            guard case .verified(let transaction) = result else { continue }
            if transaction.revocationDate != nil { continue }
            switch transaction.productID {
            case MonetizationConfig.productProLifetime:
                foundLifetime = true
            case MonetizationConfig.productProYearly:
                activeSubId = MonetizationConfig.productProYearly
            case MonetizationConfig.productProMonthly:
                if activeSubId == nil {
                    activeSubId = MonetizationConfig.productProMonthly
                }
            default:
                break
            }
        }

        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let trialEnd = store.getTrialEndEpochMs()
        let resolved = MonetizationLogic.resolveEffectiveTier(
            storedTierRaw: store.getSubscriptionTier(),
            trialEndEpochMs: trialEnd,
            nowEpochMs: now,
            hasActiveLifetimeFromStore: foundLifetime,
            activeSubscriptionProductId: activeSubId
        )
        if foundLifetime || activeSubId != nil || resolved == .free {
            store.saveSubscriptionTier(resolved.rawValue)
        }
        entitlement.tier = resolved
        entitlement.trialEndEpochMs = trialEnd
        entitlement.nowEpochMs = now
        entitlement.isBusy = false
    }

    func purchase(plan: BillingPlan) async -> Bool {
        if productsById[plan.productId] == nil {
            entitlement.isBusy = true
            entitlement.errorMessage = nil
            await loadProducts()
            entitlement.isBusy = false
        }
        if let product = productsById[plan.productId] {
            entitlement.isBusy = true
            entitlement.errorMessage = nil
            do {
                let result = try await product.purchase()
                entitlement.isBusy = false
                switch result {
                case .success(let verification):
                    if case .verified(let transaction) = verification {
                        await applyVerifiedTransaction(transaction)
                        await transaction.finish()
                        return true
                    }
                    entitlement.errorMessage = AppLocaleManager.tr(
                        ru: "Не удалось подтвердить покупку.",
                        en: "Could not verify purchase."
                    )
                    return false
                case .pending:
                    return false
                case .userCancelled:
                    return false
                @unknown default:
                    return false
                }
            } catch {
                entitlement.isBusy = false
                entitlement.errorMessage = error.localizedDescription
                return false
            }
        }

        #if DEBUG
        applySimulatedPurchase(plan)
        return true
        #else
        entitlement.errorMessage = AppLocaleManager.tr(
            ru: "App Store недоступен. Попробуйте позже.",
            en: "App Store is unavailable. Please try again later.",
            fr: "L'App Store est indisponible. Réessayez plus tard.",
            es: "App Store no está disponible. Inténtalo más tarde.",
            de: "App Store ist nicht verfügbar. Bitte später erneut versuchen.",
            ar: "متجر App Store غير متاح حالياً. حاول لاحقاً.",
            zhHant: "App Store 目前無法使用，請稍後再試。",
            ko: "App Store를 사용할 수 없습니다. 나중에 다시 시도하세요.",
            ja: "App Store を利用できません。しばらくしてからお試しください。"
        )
        return false
        #endif
    }

    func continueFree() {
        store.saveSubscriptionTier(SubscriptionTier.free.rawValue)
        store.setPaywallOnboardingShown(true)
        entitlement.tier = .free
        entitlement.nowEpochMs = Int64(Date().timeIntervalSince1970 * 1000)
        entitlement.isBusy = false
        entitlement.errorMessage = nil
    }

    func restorePurchases() async {
        entitlement.isBusy = true
        entitlement.errorMessage = nil
        do {
            try await AppStore.sync()
        } catch {
            entitlement.errorMessage = error.localizedDescription
        }
        await refreshEntitlement()
    }

    func clearError() {
        entitlement.errorMessage = nil
    }

    private func applyVerifiedTransaction(_ transaction: Transaction) async {
        let prevTier = entitlement.tier
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let newTier: SubscriptionTier
        switch transaction.productID {
        case MonetizationConfig.productProLifetime:
            newTier = .proLifetime
        case MonetizationConfig.productProYearly:
            newTier = .proYearly
        case MonetizationConfig.productProMonthly:
            let hasTrial = productsById[transaction.productID]?.subscription?.introductoryOffer?.paymentMode == .freeTrial
            newTier = hasTrial ? .trial : .proMonthly
        default:
            return
        }
        let trialEnd = newTier == .trial
            ? now + MonetizationConfig.trialDurationDays * MonetizationConfig.msPerDay
            : store.getTrialEndEpochMs()
        store.saveSubscriptionTier(newTier.rawValue)
        store.saveTrialEndEpochMs(trialEnd)
        store.setPaywallOnboardingShown(true)
        entitlement.tier = newTier
        entitlement.trialEndEpochMs = trialEnd
        entitlement.nowEpochMs = now
        if MonetizationLogic.shouldShowLifetimeCancelReminder(previousTier: prevTier, newTier: newTier) {
            lifetimeCancelReminderVisible = true
        }
    }

    private func applySimulatedPurchase(_ plan: BillingPlan) {
        let prevTier = entitlement.tier
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let newTier: SubscriptionTier
        switch plan {
        case .monthly: newTier = .trial
        case .yearly: newTier = .proYearly
        case .lifetime: newTier = .proLifetime
        }
        let trialEnd = newTier == .trial
            ? now + MonetizationConfig.trialDurationDays * MonetizationConfig.msPerDay
            : store.getTrialEndEpochMs()
        store.saveSubscriptionTier(newTier.rawValue)
        store.saveTrialEndEpochMs(trialEnd)
        store.setPaywallOnboardingShown(true)
        entitlement.tier = newTier
        entitlement.trialEndEpochMs = trialEnd
        entitlement.nowEpochMs = now
        entitlement.errorMessage = nil
        if MonetizationLogic.shouldShowLifetimeCancelReminder(previousTier: prevTier, newTier: newTier) {
            lifetimeCancelReminderVisible = true
        }
    }
}
