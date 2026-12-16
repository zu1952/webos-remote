import SwiftUI

@main
struct RemoteControlApp: App {
    @StateObject private var vm = MainViewModel()
    @ObservedObject private var localeManager = AppLocaleManager.shared
    @Environment(\.scenePhase) private var scenePhase

    private var showRemote: Bool {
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
            .preferredColorScheme(.dark)
            .animation(.easeOut(duration: 0.36), value: vm.showSplash)
            .sheet(isPresented: $vm.supportSheetVisible) {
                MyTvSupportSheet(
                    device: vm.tvState.device ?? vm.activeDevice ?? vm.savedDevices.first,
                    tvState: vm.tvState,
                    isConnected: vm.tvState.status == .connected,
                    diagnosticsReport: vm.diagnosticsReport,
                    currentLanguage: vm.appLanguage,
                    initialWhatsAppPhone: vm.getSupportWhatsAppPhone(),
                    savedCity: vm.getSavedSupportCity(),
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
