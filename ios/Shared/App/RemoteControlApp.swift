import SwiftUI

@main
struct RemoteControlApp: App {
    @StateObject private var vm = MainViewModel()
    @ObservedObject private var localeManager = AppLocaleManager.shared
    @Environment(\.scenePhase) private var scenePhase

    private var showRemote: Bool {
        if vm.showDevicePicker { return false }
        guard let device = vm.activeDevice else { return false }
        if vm.tvState.status == .pairingRequired { return false }
        if vm.tvState.status == .connected { return true }
        return vm.hasSavedPairingKey(for: device)
    }

    var body: some Scene {
        WindowGroup {
            ZStack {
                RemoteTheme.background.ignoresSafeArea()

                if showRemote {
                    ControlHostScreen(vm: vm)
                } else {
                    DiscoveryScreen(vm: vm)
                }

                if vm.showSplash {
                    BrandSplashOverlay(
                        brandName: vm.detectedBrand,
                        isSearching: vm.isScanning
                    )
                    .transition(.opacity)
                    .zIndex(10)
                }
            }
            .environment(\.locale, Locale(identifier: AppLocaleManager.effectiveTag(language: localeManager.currentLanguage)))
            .environment(\.layoutDirection, AppLocaleManager.isRtl(language: localeManager.currentLanguage) ? .rightToLeft : .leftToRight)
            .preferredColorScheme(.dark)
            .animation(.easeOut(duration: 0.36), value: vm.showSplash)
            .onChange(of: vm.keepScreenAwake) { _ in
                UIApplication.shared.isIdleTimerDisabled = vm.keepScreenAwake && vm.entitlement.hasProAccess
            }
            .onChange(of: vm.entitlement.tier) { _ in
                UIApplication.shared.isIdleTimerDisabled = vm.keepScreenAwake && vm.entitlement.hasProAccess
            }
            .fullScreenCover(
                isPresented: Binding(
                    get: { vm.paywallVisible && !vm.showSplash },
                    set: { if !$0 { vm.dismissPaywall() } }
                )
            ) {
                PaywallSheet(
                    entitlement: vm.entitlement,
                    initialShowAllPlans: vm.paywallShowAllPlans,
                    onStartTrialMonthly: { vm.purchasePlan(.monthly) },
                    onSelectPlan: { vm.purchasePlan($0) },
                    onContinueFree: { vm.continueFreeTier() },
                    onRestorePurchases: { vm.restorePurchases() },
                    onDismiss: { vm.dismissPaywall() }
                )
            }
            .alert(
                AppLocaleManager.tr(
                    ru: "Версия Pro активирована навсегда!",
                    en: "Pro Activated Forever!",
                    fr: "Pro activé à vie !",
                    es: "¡Pro activado para siempre!",
                    de: "Pro dauerhaft aktiviert!",
                    ar: "تم تفعيل Pro مدى الحياة!",
                    zhHant: "Pro 已永久啟用！",
                    ko: "Pro 평생 이용권 활성화!",
                    ja: "Pro が永久有効になりました！"
                ),
                isPresented: $vm.lifetimeCancelReminderVisible
            ) {
                Button(
                    AppLocaleManager.tr(
                        ru: "Перейти к отмене",
                        en: "Go to Cancel",
                        fr: "Aller annuler",
                        es: "Ir a cancelar",
                        de: "Zur Kündigung",
                        ar: "الانتقال للإلغاء",
                        zhHant: "前往取消",
                        ko: "해지하러 가기",
                        ja: "解約へ進む"
                    )
                ) {
                    UIApplication.shared.open(MonetizationConfig.appStoreSubscriptionsUrl)
                    vm.dismissLifetimeCancelReminder()
                }
                Button(
                    AppLocaleManager.tr(
                        ru: "Позже",
                        en: "Later",
                        fr: "Plus tard",
                        es: "Más tarde",
                        de: "Später",
                        ar: "لاحقاً",
                        zhHant: "稍後",
                        ko: "나중에",
                        ja: "あとで"
                    ),
                    role: .cancel
                ) {
                    vm.dismissLifetimeCancelReminder()
                }
            } message: {
                Text(
                    AppLocaleManager.tr(
                        ru: "Не забудьте отменить вашу текущую подписку или пробный период, чтобы избежать повторных списаний.",
                        en: "Don't forget to cancel your current subscription or trial to avoid duplicate charges.",
                        fr: "N'oubliez pas d'annuler votre abonnement ou essai en cours pour éviter toute double facturation.",
                        es: "No olvides cancelar tu suscripción o prueba actual para evitar cargos duplicados.",
                        de: "Vergiss nicht, dein aktuelles Abo oder die Testphase zu kündigen, um doppelte Abbuchungen zu vermeiden.",
                        ar: "لا تنسَ إلغاء اشتراكك الحالي أو الفترة التجريبية لتجنب الرسوم المتكررة.",
                        zhHant: "請記得取消您目前的訂閱或試用，以避免重複扣款。",
                        ko: "중복 결제를 방지하려면 현재 구독 또는 체험을 해지하는 것을 잊지 마세요.",
                        ja: "二重課金を防ぐため、現在のサブスクリプションまたはトライアルを解約することをお忘れなく。"
                    )
                )
            }
            .sheet(isPresented: $vm.supportSheetVisible) {
                MyTvSupportSheet(
                    device: vm.tvState.device ?? vm.activeDevice ?? vm.savedDevices.first,
                    tvState: vm.tvState,
                    isConnected: vm.tvState.status == .connected,
                    diagnosticsReport: vm.diagnosticsReport,
                    currentLanguage: vm.appLanguage,
                    initialWhatsAppPhone: vm.getSupportWhatsAppPhone(),
                    savedCity: vm.getSavedSupportCity(),
                    entitlement: vm.entitlement,
                    keepScreenAwake: vm.keepScreenAwake,
                    onToggleKeepScreenAwake: { vm.setKeepScreenAwake($0) },
                    onOpenPaywall: { vm.openPaywall(showAllPlans: $0) },
                    onPurchasePlan: { vm.purchasePlan($0) },
                    onRestorePurchases: { vm.restorePurchases() },
                    onSelectLanguage: { vm.setAppLanguage($0) },
                    onSaveWhatsAppPhone: { vm.saveSupportWhatsAppPhone($0) },
                    onSaveCity: { vm.saveSupportCity($0) },
                    onOpenTvSettings: {
                        vm.setSupportSheetVisible(false)
                        vm.openTvSettings()
                    },
                    onDismiss: { vm.setSupportSheetVisible(false) }
                )
            }
            .sheet(isPresented: $vm.utilitiesSheetVisible) {
                TvUtilitiesSheet(
                    sleepTimerRemainingSec: vm.sleepTimerRemainingSec,
                    screenTestStatus: vm.screenTestStatus,
                    activeScreenTestPattern: vm.activeScreenTestPattern,
                    showProBadges: vm.entitlement.showProBadges,
                    onStartSleepTimer: { vm.startSleepTimer(minutes: $0) },
                    onCancelSleepTimer: { vm.cancelSleepTimer() },
                    onLaunchScreenTest: { vm.launchScreenTest(pattern: $0) },
                    onSelectScreenTestPattern: { vm.selectScreenTestPattern($0) },
                    onStepScreenTest: { vm.stepScreenTestPattern(delta: $0) },
                    onCloseScreenTest: { vm.closeScreenTest() },
                    onDismiss: { vm.setUtilitiesSheetVisible(false) }
                )
            }
            .onChange(of: scenePhase) { phase in
                if phase == .active {
                    vm.onAppResumed()
                }
            }
        }
    }
}
