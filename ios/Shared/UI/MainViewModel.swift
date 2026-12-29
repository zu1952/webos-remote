import Combine
import Foundation
import SwiftUI
import UIKit
import UserNotifications

struct YouTubeSearchUiState: Equatable {
    var visible: Bool = false
    var query: String = ""
    var results: [YouTubeVideoItem] = []
    var isLoading: Bool = false
    var error: String? = nil
    var canQueueToTv: Bool = false
}

struct YouTubeQueueUiState: Equatable {
    var visible: Bool = false
    var queueTitle: String? = nil
    var currentVideoId: String? = nil
    var upNextVideoId: String? = nil
    var items: [YouTubeVideoItem] = []
    var isLoading: Bool = false
    var error: String? = nil
    var needsTvCode: Bool = false
    var isPairingTvCode: Bool = false
    var pairingError: String? = nil
    var canEdit: Bool = false
    var actionError: String? = nil
}

enum ActiveControlSheet: String, Identifiable {
    case keyboard
    case youtubeSearch
    case youtubeQueue
    case soundOutput
    case voice

    var id: String { rawValue }
}

enum VoiceInputOrigin {
    case general
    case keyboard
    case youtubeSearch
}

@MainActor
final class MainViewModel: ObservableObject {
    private static let youtubeAppIds: Set<String> = [
        "youtube.leanback.v4"
    ]

    let pairingStore = PairingStore()
    let storeKitManager: StoreKitManager
    private let ssdpDiscovery = SsdpDiscovery()
    private let lgWebOsController: LgWebOsController
    private let screenTestServer = ScreenTestServer()

    @Published private(set) var tvState: TvState = TvState()
    @Published private(set) var discoveredDevices: [TvDevice] = []
    @Published private(set) var savedDevices: [TvDevice] = []
    @Published private(set) var activeDevice: TvDevice? = nil
    @Published private(set) var isScanning: Bool = false
    @Published private(set) var scanMessage: String? = nil
    @Published private(set) var controlMode: ControlMode = .classicRemote
    @Published var autoSwitchMode: Bool = true
    @Published var activeSheet: ActiveControlSheet? = nil
    @Published private(set) var isReconnecting: Bool = false
    @Published var youtubeSearch: YouTubeSearchUiState = YouTubeSearchUiState()
    @Published var youtubeQueue: YouTubeQueueUiState = YouTubeQueueUiState()
    @Published private(set) var mediaPlaybackState: MediaPlaybackState = .idle
    @Published private(set) var isMediaPlaying: Bool = false
    @Published private(set) var isMediaPaused: Bool = false
    @Published private(set) var nowPlayingTitle: String? = nil
    @Published private(set) var nowPlayingSubtitle: String? = nil
    @Published private(set) var roomSoundOutput: String = PairingStore.defaultRoomSoundOutput
    @Published private(set) var personalSoundOutput: String = PairingStore.defaultPersonalSoundOutput
    @Published private(set) var audioPresets: [AudioOutputPreset] = AudioPresetLogic.defaultPresets()
    @Published private(set) var searchInputMode: SearchInputMode = .voice
    @Published private(set) var appLanguage: AppLanguage = .system
    @Published private(set) var showSplash: Bool = true
    @Published private(set) var detectedBrand: String? = nil
    @Published private(set) var detectedGoogleTvNames: [String] = []
    @Published private(set) var touchpadSensitivity: Double = PairingStore.defaultTouchpadSensitivity
    @Published private(set) var diagnosticsReport: NetworkDiagnosticsReport? = nil
    @Published private(set) var isRunningDiagnostics: Bool = false
    @Published var supportSheetVisible: Bool = false
    @Published var utilitiesSheetVisible: Bool = false
    @Published private(set) var sleepTimerRemainingSec: Int? = nil
    @Published private(set) var sleepTimerIsNative: Bool = false
    @Published private(set) var screenTestStatus: String? = nil
    @Published private(set) var activeScreenTestPattern: ScreenTestPattern? = nil
    @Published private(set) var wolGuideDismissed: Bool = false
    @Published private(set) var showDevicePicker: Bool = false
    @Published var paywallVisible: Bool = false
    @Published var paywallShowAllPlans: Bool = false
    @Published private(set) var keepScreenAwake: Bool = false
    @Published private(set) var entitlement: EntitlementState = EntitlementState()
    @Published var lifetimeCancelReminderVisible: Bool = false

    private var cancellables: Set<AnyCancellable> = []
    private var connectionTask: Task<Void, Never>?
    private var sleepTimerTask: Task<Void, Never>?
    private var youtubeLoungeTask: Task<Void, Never>?
    private var youtubeQueueLoadTask: Task<Void, Never>?
    private var youtubeSearchTask: Task<Void, Never>?
    private var scanTask: Task<Void, Never>?
    private var pendingSheet: ActiveControlSheet? = nil
    private var isSheetDismissing: Bool = false
    private var voiceOrigin: VoiceInputOrigin = .general
    private var lastTvKeyboardOpen: Bool = false
    private var lastTvNowPlayingTitle: String? = nil

    private var lastAutoSwitchedAppId: String?
    private var pendingSessionRestore: Bool = false
    private var lastPlaybackAppId: String?
    private var lastConnectedDevice: TvDevice?
    private var userDisconnected: Bool = false
    private var pendingText: String?
    private var pendingYouTubeVideoId: String?
    private var screenTestBrowserSeen: Bool = false
    private var youtubeLoungeKey: String?
    private var youtubeLoungeDeviceId: String?
    private var currentYoutubeVideoId: String?
    private var currentYoutubeListId: String?
    private var currentYoutubeQueueIds: [String] = []
    private var currentYoutubeUpNextId: String?
    private var lastLocalQueueMutationAt: Date? = nil

    init() {
        self.storeKitManager = StoreKitManager(store: pairingStore)
        self.lgWebOsController = LgWebOsController(pairingStore: pairingStore)
        self.entitlement = storeKitManager.entitlement
        self.paywallVisible = !pairingStore.isPaywallOnboardingShown() && !storeKitManager.entitlement.hasProAccess
        self.keepScreenAwake = pairingStore.getKeepScreenAwake()

        let initialSaved = pairingStore.getSavedDevices()
        let initialDevice = initialSaved.first
        let initialDeviceId = initialDevice?.id ?? "default"

        self.savedDevices = initialSaved
        self.activeDevice = initialDevice
        self.lastConnectedDevice = initialDevice
        self.controlMode = SessionModeResolver.initialModeBeforeConnect(
            savedMode: pairingStore.getLastControlMode(deviceId: initialDeviceId)
        )
        self.roomSoundOutput = pairingStore.getRoomSoundOutput(deviceId: initialDeviceId)
        self.personalSoundOutput = pairingStore.getPersonalSoundOutput(deviceId: initialDeviceId)
        self.audioPresets = pairingStore.getAudioPresets(deviceId: initialDeviceId)
        self.searchInputMode = pairingStore.getSearchInputMode()
        let lang = pairingStore.getAppLanguage()
        self.appLanguage = lang
        AppLocaleManager.shared.updateCurrentSync(lang)
        self.touchpadSensitivity = pairingStore.getTouchpadSensitivity()
        self.wolGuideDismissed = pairingStore.isWolGuideDismissed()
        self.detectedBrand = BrandConfig.brandName.isEmpty ? initialDevice?.brand : BrandConfig.brandName

        lgWebOsController.statePublisher
            .receive(on: DispatchQueue.main)
            .sink { [weak self] newTvState in
                self?.handleTvStateUpdate(newTvState)
            }
            .store(in: &cancellables)

        storeKitManager.$entitlement
            .receive(on: DispatchQueue.main)
            .sink { [weak self] ent in
                self?.entitlement = ent
                self?.syncLockScreenNowPlaying()
            }
            .store(in: &cancellables)

        storeKitManager.$lifetimeCancelReminderVisible
            .receive(on: DispatchQueue.main)
            .sink { [weak self] visible in
                self?.lifetimeCancelReminderVisible = visible
            }
            .store(in: &cancellables)

        LockScreenNowPlayingManager.shared.onPlayPause = { [weak self] in
            self?.toggleMediaPlayPause()
        }
        LockScreenNowPlayingManager.shared.onNext = { [weak self] in
            self?.nextVideo()
        }
        storeKitManager.start()

        restoreSleepTimerFromStore()
        runNetworkDiagnostics()
        scanDevices()

        if let saved = initialDevice {
            isReconnecting = true
            connect(saved)
            let isUnknownOrGenericLg = saved.brand == nil ||
                saved.brand?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty == true ||
                saved.brand?.caseInsensitiveCompare("LG") == .orderedSame
            if saved.platform == .lgWebOS && isUnknownOrGenericLg {
                Task { [weak self] in
                    guard let self else { return }
                    if let info = await YouTubeLoungeClient.shared.fetchDialDeviceInfo(tvIp: saved.ip) {
                        self.applyBrandForIp(saved.ip, rawBrand: info.brand, modelName: info.model)
                    }
                }
            }
        }

        Task { [weak self] in
            guard let self else { return }
            let hasInitialBrand = !BrandConfig.brandName.isEmpty || !(initialDevice?.brand?.isEmpty ?? true)
            if hasInitialBrand {
                try? await Task.sleep(nanoseconds: 1_450_000_000)
                self.showSplash = false
            } else {
                var elapsedMs: UInt64 = 0
                var brandAppearedAt: UInt64? = nil
                while elapsedMs < 2800 {
                    let currentBrand = self.resolvedDetectedBrand()
                    if currentBrand != nil && brandAppearedAt == nil {
                        brandAppearedAt = elapsedMs
                    }
                    if let appeared = brandAppearedAt, elapsedMs >= 1550, (elapsedMs - appeared) >= 850 {
                        break
                    }
                    if brandAppearedAt == nil && !self.isScanning && elapsedMs >= 1650 {
                        break
                    }
                    try? await Task.sleep(nanoseconds: 100_000_000)
                    elapsedMs += 100
                }
                self.showSplash = false
            }
        }
    }

    deinit {
        connectionTask?.cancel()
        scanTask?.cancel()
        sleepTimerTask?.cancel()
        youtubeLoungeTask?.cancel()
        youtubeQueueLoadTask?.cancel()
        youtubeSearchTask?.cancel()
        screenTestServer.stop()
        LockScreenNowPlayingManager.shared.clear()
        lgWebOsController.shutdown()
    }

    private func resolvedDetectedBrand() -> String? {
        if !BrandConfig.brandName.isEmpty { return BrandConfig.brandName }
        if let b = tvState.device?.brand, !b.isEmpty { return b }
        if let b = activeDevice?.brand, !b.isEmpty { return b }
        if let b = savedDevices.first(where: { !($0.brand?.isEmpty ?? true) })?.brand { return b }
        if let b = discoveredDevices.first(where: { !($0.brand?.isEmpty ?? true) })?.brand { return b }
        return nil
    }

    private func updateDerivedMediaFlags() {
        let resolved = tvState.mediaPlaybackState ?? mediaPlaybackState
        mediaPlaybackState = resolved
        isMediaPlaying = (resolved == .playing)
        isMediaPaused = (resolved == .paused)
    }

    private func handleTvStateUpdate(_ tv: TvState) {
        tvState = tv
        savedDevices = pairingStore.getSavedDevices()
        if let dev = tv.device, !userDisconnected {
            activeDevice = dev
        }
        detectedBrand = resolvedDetectedBrand()

        switch tv.status {
        case .connected:
            isReconnecting = false
            userDisconnected = false
            if let dev = tv.device {
                if lastConnectedDevice?.id != dev.id {
                    loadSoundOutputRoles(deviceId: dev.id)
                }
                lastConnectedDevice = dev
                activeDevice = dev
            }
            if tv.wakeOnWifiEnabled == true && !wolGuideDismissed {
                dismissWolGuide()
            }
            if let queued = pendingText, !queued.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                pendingText = nil
                Task { [weak self] in
                    try? await Task.sleep(nanoseconds: 200_000_000)
                    await self?.lgWebOsController.sendText(queued)
                }
            }
            if let queuedVideo = pendingYouTubeVideoId, !queuedVideo.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                pendingYouTubeVideoId = nil
                Task { [weak self] in
                    try? await Task.sleep(nanoseconds: 200_000_000)
                    await self?.lgWebOsController.playYouTubeVideo(queuedVideo)
                }
            }
        case .error, .disconnected, .pairingRequired:
            isReconnecting = false
        case .connecting:
            break
        }

        if tv.isKeyboardOpen && !lastTvKeyboardOpen && activeSheet == nil && !isSheetDismissing {
            presentControlSheet(.keyboard)
        }
        lastTvKeyboardOpen = tv.isKeyboardOpen

        let currentApp = tv.foregroundAppId
        if currentApp != lastPlaybackAppId {
            lastPlaybackAppId = currentApp
            lastTvNowPlayingTitle = tv.nowPlayingTitle
            mediaPlaybackState = tv.mediaPlaybackState ?? .idle
            nowPlayingTitle = tv.nowPlayingTitle
            nowPlayingSubtitle = tv.nowPlayingSubtitle
            resetYouTubeQueueState()
        } else {
            if let state = tv.mediaPlaybackState {
                mediaPlaybackState = state
            }
            if let title = tv.nowPlayingTitle {
                nowPlayingTitle = title
            } else if lastTvNowPlayingTitle != nil && youtubeLoungeTask == nil {
                nowPlayingTitle = nil
                nowPlayingSubtitle = nil
            }
            lastTvNowPlayingTitle = tv.nowPlayingTitle
            if let sub = tv.nowPlayingSubtitle {
                nowPlayingSubtitle = sub
            }
            if tv.mediaPlaybackState == .idle {
                nowPlayingTitle = nil
                nowPlayingSubtitle = nil
                mediaPlaybackState = .idle
            }
        }
        updateDerivedMediaFlags()

        let targetLoungeKey: String?
        if tv.status == .connected,
           let fg = tv.foregroundAppId, Self.youtubeAppIds.contains(fg),
           tv.device?.platform == .lgWebOS,
           let ip = tv.device?.ip, !ip.isEmpty {
            targetLoungeKey = "\(ip)|\(fg)"
        } else {
            targetLoungeKey = nil
        }

        if targetLoungeKey != youtubeLoungeKey {
            youtubeLoungeTask?.cancel()
            youtubeLoungeKey = targetLoungeKey
            if targetLoungeKey != nil, let dev = tv.device {
                youtubeLoungeDeviceId = dev.id
                startYouTubeLoungeObserver(tvIp: dev.ip, deviceId: dev.id)
            } else {
                youtubeLoungeTask = nil
                youtubeLoungeDeviceId = nil
            }
        }

        if tv.status == .connected, let appId = tv.foregroundAppId, !appId.isEmpty {
            if activeScreenTestPattern != nil {
                if appId == "com.webos.app.browser" {
                    screenTestBrowserSeen = true
                    lastAutoSwitchedAppId = appId
                } else if screenTestBrowserSeen {
                    activeScreenTestPattern = nil
                    screenTestBrowserSeen = false
                    screenTestStatus = nil
                    screenTestServer.stop()
        LockScreenNowPlayingManager.shared.clear()
                }
            }

            if activeScreenTestPattern == nil {
                if pendingSessionRestore {
                    pendingSessionRestore = false
                    lastAutoSwitchedAppId = appId
                    let devId = tv.device?.id ?? activeDevice?.id ?? "default"
                    let restoredMode = SessionModeResolver.resolveOnForegroundApp(
                        savedMode: pairingStore.getLastControlMode(deviceId: devId),
                        savedContextAppId: pairingStore.getLastContextAppId(deviceId: devId),
                        liveForegroundAppId: appId
                    )
                    setControlMode(restoredMode, persist: true, contextAppId: appId)
                    if restoredMode == .appContext || restoredMode == .classicRemote {
                        lgWebOsController.refreshMediaPlaybackState()
                    }
                } else if autoSwitchMode && appId != lastAutoSwitchedAppId {
                    lastAutoSwitchedAppId = appId
                    let profile = AppProfileRegistry.resolve(appId)
                    switch profile.category {
                    case .liveTV, .genericApp:
                        setControlMode(.classicRemote, persist: true, contextAppId: nil)
                    case .homeLauncher:
                        if controlMode != .classicRemote {
                            setControlMode(.smartHub, persist: true, contextAppId: nil)
                        }
                    default:
                        if controlMode != .classicRemote {
                            setControlMode(.appContext, persist: true, contextAppId: appId)
                        }
                    }
                }
            }
        }
    }

    func onAppResumed() {
        Task { [weak self] in
            await self?.storeKitManager.refreshEntitlement()
        }
        restoreSleepTimerFromStore()
        guard !userDisconnected, let target = lastConnectedDevice else { return }
        let status = lgWebOsController.currentState.status
        if status == .disconnected || status == .error {
            isReconnecting = true
            connect(target)
        } else if status == .connected {
            lgWebOsController.refreshForegroundAndMediaState()
            refreshCatalog()
            if autoSwitchMode {
                let liveAppId = tvState.foregroundAppId?.trimmingCharacters(in: .whitespacesAndNewlines)
                let nonEmptyLiveId = (liveAppId?.isEmpty == false) ? liveAppId : nil
                if activeScreenTestPattern != nil && nonEmptyLiveId == "com.webos.app.browser" {
                    screenTestBrowserSeen = true
                    lastAutoSwitchedAppId = nonEmptyLiveId
                } else {
                    if activeScreenTestPattern != nil && screenTestBrowserSeen && nonEmptyLiveId != nil {
                        activeScreenTestPattern = nil
                        screenTestBrowserSeen = false
                        screenTestStatus = nil
                        screenTestServer.stop()
        LockScreenNowPlayingManager.shared.clear()
                    }
                    if let nonEmptyLiveId {
                        let targetMode = SessionModeResolver.resolveForLiveForegroundApp(nonEmptyLiveId)
                        lastAutoSwitchedAppId = nonEmptyLiveId
                        if controlMode != .classicRemote || targetMode == .classicRemote {
                            setControlMode(
                                targetMode,
                                persist: true,
                                contextAppId: targetMode == .appContext ? nonEmptyLiveId : nil
                            )
                        }
                    } else if controlMode != .classicRemote && activeScreenTestPattern == nil {
                        pendingSessionRestore = true
                    }
                }
            }
        }
    }

    func scanDevices() {
        runNetworkDiagnostics()
        guard !isScanning else { return }
        scanTask?.cancel()
        scanTask = Task { [weak self] in
            guard let self else { return }
            self.isScanning = true
            self.scanMessage = nil

            async let gtvTask = PassiveOtherTvDetector.detectGoogleTvDevices()
            async let ssdpTask = ssdpDiscovery.discoverLgWebOs()

            let found = await ssdpTask
            let gtvNames = await gtvTask

            self.detectedGoogleTvNames = gtvNames
            var unique: [TvDevice] = []
            var seenKeys: Set<String> = []
            for dev in found {
                let key = "\(dev.platform.rawValue)_\(dev.ip)"
                if seenKeys.insert(key).inserted {
                    unique.append(dev)
                }
            }
            self.discoveredDevices = unique
            self.reconcileSavedDeviceIps(unique)
            for dev in unique {
                if !(dev.brand?.isEmpty ?? true) || !dev.modelName.isEmpty {
                    self.applyBrandForIp(dev.ip, rawBrand: dev.brand, modelName: dev.modelName)
                }
            }
            self.detectedBrand = self.resolvedDetectedBrand()

            if !self.userDisconnected && self.activeDevice == nil {
                if self.savedDevices.isEmpty, unique.count == 1, let single = unique.first {
                    self.connect(single)
                } else if self.savedDevices.count == 1, !self.showDevicePicker, let saved = self.savedDevices.first {
                    self.connect(saved)
                }
            }

            if unique.isEmpty && self.savedDevices.isEmpty {
                self.scanMessage = AppLocaleManager.tr(
                    ru: "Телевизоры на Wi-Fi не найдены. Проверьте сеть, отключите VPN или введите IP вручную.",
                    en: "No TVs found on Wi-Fi. Check your network, turn off VPN, or enter an IP manually.",
                    fr: "Aucune TV trouvée sur le Wi-Fi. Vérifiez votre réseau, désactivez le VPN ou saisissez une IP manuellement.",
                    es: "No se encontraron TV en Wi-Fi. Revisa tu red, desactiva la VPN o ingresa una IP manualmente.",
                    de: "Keine TVs im WLAN gefunden. Prüfe dein Netzwerk, schalte VPN aus oder gib eine IP manuell ein.",
                    ar: "لم يتم العثور على تلفاز على شبكة Wi-Fi. تحقق من الشبكة أو أوقف VPN أو أدخل IP يدوياً.",
                    zhHant: "在 Wi-Fi 上找不到電視。請檢查網路、關閉 VPN 或手動輸入 IP。",
                    ko: "Wi-Fi에서 TV를 찾을 수 없습니다. 네트워크를 확인하거나 VPN을 끄거나 IP를 직접 입력하세요.",
                    ja: "Wi-Fi 上にテレビが見つかりませんでした。ネットワークを確認し、VPN をオフにするか IP を手動入力してください。"
                )
            } else {
                self.scanMessage = nil
            }
            self.isScanning = false
        }
    }

    func addAndConnectByIp(ip: String, name: String, mac: String?) {
        let cleanIp = ip.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanIp.isEmpty else { return }
        let existing = pairingStore.getSavedDevices()
        let rawMac = mac?.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanMac = (rawMac?.isEmpty == false) ? rawMac : nil
        let normMac = PairingStore.normalizeMac(cleanMac)
        let existingDevice = existing.first { $0.ip == cleanIp }
        let isNewDevice = !existing.contains {
            $0.ip == cleanIp ||
                (normMac != nil &&
                    $0.platform == .lgWebOS &&
                    PairingStore.normalizeMac($0.macAddress) == normMac)
        }
        if isNewDevice && !existing.isEmpty && !entitlement.hasProAccess {
            openPaywall(showAllPlans: false)
            return
        }
        showDevicePicker = false
        let trimmedName = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let device: TvDevice
        if var updated = existingDevice {
            if !trimmedName.isEmpty {
                updated.name = trimmedName
            }
            if let cleanMac {
                updated.macAddress = cleanMac
            }
            pairingStore.saveDevice(updated)
            savedDevices = pairingStore.getSavedDevices()
            detectedBrand = resolvedDetectedBrand()
            device = updated
        } else {
            device = TvDevice(
                id: "lg_\(cleanIp)",
                name: trimmedName.isEmpty ? "Smart TV" : trimmedName,
                ip: cleanIp,
                macAddress: cleanMac,
                platform: .lgWebOS,
                formFactor: .smartTV
            )
        }
        if cleanMac != nil {
            connectOrWakeManual(device, tryWakeOnFailure: true)
        } else if existingDevice == nil {
            connectOrWakeManual(device, tryWakeOnFailure: false)
        } else {
            connect(device)
        }
        Task { [weak self] in
            guard let self else { return }
            if let info = await YouTubeLoungeClient.shared.fetchDialDeviceInfo(tvIp: cleanIp) {
                self.applyBrandForIp(cleanIp, rawBrand: info.brand, modelName: info.model)
            }
        }
    }

    private func connectOrWakeManual(_ device: TvDevice, tryWakeOnFailure: Bool = true) {
        showDevicePicker = false
        connectionTask?.cancel()
        userDisconnected = false
        lastConnectedDevice = device
        activeDevice = device
        detectedBrand = resolvedDetectedBrand()
        loadSoundOutputRoles(deviceId: device.id)
        lastAutoSwitchedAppId = nil
        lastPlaybackAppId = nil
        mediaPlaybackState = .idle
        nowPlayingTitle = nil
        nowPlayingSubtitle = nil
        updateDerivedMediaFlags()
        youtubeLoungeTask?.cancel()
        youtubeLoungeTask = nil
        youtubeLoungeKey = nil
        resetYouTubeQueueState()
        activeScreenTestPattern = nil
        screenTestBrowserSeen = false
        screenTestStatus = nil
        pendingSessionRestore = true
        controlMode = SessionModeResolver.initialModeBeforeConnect(
            savedMode: pairingStore.getLastControlMode(deviceId: device.id)
        )
        connectionTask = Task { [weak self] in
            guard let self else { return }
            await self.lgWebOsController.connect(device: device)
            if !Task.isCancelled && !self.userDisconnected {
                let st = self.lgWebOsController.currentState
                if st.status == .error && st.isHostUnreachable {
                    if tryWakeOnFailure {
                        await self.lgWebOsController.wake(device: device)
                    } else {
                        self.lgWebOsController.setWakeErrorStatus(
                            device: device,
                            message: AppLocaleManager.tr(
                                ru: "ТВ по адресу \(device.ip) не найден и не добавлен. Проверьте IP-адрес, включите ТВ и убедитесь, что телефон в той же сети Wi-Fi. Чтобы включить выключенный ТВ, укажите его MAC-адрес.",
                                en: "No TV found at \(device.ip) (not added). Check the IP address, turn the TV on, and make sure your phone is on the same Wi-Fi network. To wake a powered-off TV, enter its MAC address.",
                                fr: "Aucune TV trouvée à l'adresse \(device.ip) (non ajoutée). Vérifiez l'IP, allumez la TV et vérifiez que vous êtes sur le même Wi-Fi. Pour allumer une TV éteinte, saisissez son adresse MAC.",
                                es: "No se encontró ningún TV en \(device.ip) (no agregado). Revisa la IP, enciende el TV y asegúrate de estar en la misma red Wi-Fi. Para encender un TV apagado, ingresa su dirección MAC.",
                                de: "Kein TV unter \(device.ip) gefunden (nicht hinzugefügt). Prüfe die IP, schalte den TV ein und stelle sicher, dass du im selben WLAN bist. Zum Einschalten per WoL gib die MAC-Adresse ein.",
                                ar: "لم يتم العثور على تلفاز على العنوان \(device.ip) (لم تتم الإضافة). تحقق من IP وشغّل التلفاز وتأكد من الاتصال بنفس شبكة Wi-Fi. لتشغيل تلفاز مغلق، أدخل عنوان MAC.",
                                zhHant: "找不到位於 \(device.ip) 的電視（未新增）。請檢查 IP 位址、開啟電視並確認位於相同 Wi-Fi 網路。若要喚醒已關機的電視，請輸入其 MAC 位址。",
                                ko: "\(device.ip)에서 TV를 찾을 수 없어 추가되지 않았습니다. IP 주소를 확인하고 TV를 켠 뒤 같은 Wi-Fi 네트워크인지 확인하세요. 꺼진 TV를 켜려면 MAC 주소를 입력하세요.",
                                ja: "\(device.ip) にテレビが見つからなかったため追加されませんでした。IP アドレスとテレビの電源、同じ Wi-Fi ネットワークか確認してください。電源オフのテレビを起動するには MAC アドレスを入力してください。"
                            )
                        )
                    }
                }
            }
        }
    }

    private func applyBrandForIp(_ ip: String, rawBrand: String?, modelName: String? = nil) {
        let normalizedBrand = TvBrandFormatter.normalizeBrand(rawBrand)
        let cleanModel = modelName?.trimmingCharacters(in: .whitespacesAndNewlines)
        let validModel = (cleanModel?.isEmpty == false) ? cleanModel : nil
        if normalizedBrand == nil && validModel == nil { return }

        if let existingSaved = pairingStore.getSavedDevices()
            .first(where: { $0.platform == .lgWebOS && $0.ip == ip }) {
            let updated = TvBrandFormatter.applyDetectedBrand(device: existingSaved, rawBrand: normalizedBrand, modelName: validModel)
            if updated != existingSaved {
                pairingStore.saveDevice(updated)
                savedDevices = pairingStore.getSavedDevices()
            }
        }

        if let current = activeDevice, current.platform == .lgWebOS && current.ip == ip {
            let updated = TvBrandFormatter.applyDetectedBrand(device: current, rawBrand: normalizedBrand, modelName: validModel)
            if updated != current {
                activeDevice = updated
            }
        }

        if let current = lastConnectedDevice, current.platform == .lgWebOS && current.ip == ip {
            let updated = TvBrandFormatter.applyDetectedBrand(device: current, rawBrand: normalizedBrand, modelName: validModel)
            if updated != current {
                lastConnectedDevice = updated
            }
        }

        discoveredDevices = discoveredDevices.map { dev in
            if dev.platform == .lgWebOS && dev.ip == ip {
                return TvBrandFormatter.applyDetectedBrand(device: dev, rawBrand: normalizedBrand, modelName: validModel)
            }
            return dev
        }

        if lgWebOsController.currentState.device?.ip == ip {
            lgWebOsController.updateDeviceBrand(rawBrand: normalizedBrand, modelName: validModel)
        }
        detectedBrand = resolvedDetectedBrand()
    }

    func removeSavedDevice(deviceId: String) {
        let wasActive = (activeDevice?.id == deviceId || tvState.device?.id == deviceId)
        if wasActive {
            disconnect()
        }
        pairingStore.removeDevice(deviceId)
        savedDevices = pairingStore.getSavedDevices()
        if lastConnectedDevice?.id == deviceId {
            lastConnectedDevice = nil
        }
        if activeDevice?.id == deviceId {
            activeDevice = nil
        }
        detectedBrand = resolvedDetectedBrand()
    }

    func hasSavedPairingKey(for device: TvDevice) -> Bool {
        let key1 = pairingStore.getClientKey(deviceKeyId: device.id)?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        let key2 = pairingStore.getClientKey(deviceKeyId: "lg_\(device.ip)")?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return (key1?.isEmpty == false) || (key2?.isEmpty == false)
    }

    func isPairingInProgress(for device: TvDevice) -> Bool {
        guard activeDevice?.id == device.id || tvState.device?.id == device.id else { return false }
        if tvState.status == .pairingRequired { return true }
        if tvState.status == .connecting && !hasSavedPairingKey(for: device) { return true }
        return false
    }

    func openDevicePicker() {
        showDevicePicker = true
        scanDevices()
    }

    func closeDevicePicker() {
        showDevicePicker = false
    }

    func connect(_ device: TvDevice) {
        if isPairingInProgress(for: device) {
            return
        }
        let existing = pairingStore.getSavedDevices()
        let normMac = PairingStore.normalizeMac(device.macAddress)
        let isNewDevice = !existing.contains {
            $0.id == device.id ||
                $0.ip == device.ip ||
                (normMac != nil &&
                    $0.platform == device.platform &&
                    PairingStore.normalizeMac($0.macAddress) == normMac)
        }
        if isNewDevice && !existing.isEmpty && !entitlement.hasProAccess {
            openPaywall(showAllPlans: false)
            return
        }
        showDevicePicker = false
        connectionTask?.cancel()
        userDisconnected = false
        lastConnectedDevice = device
        activeDevice = device
        detectedBrand = resolvedDetectedBrand()
        loadSoundOutputRoles(deviceId: device.id)
        lastAutoSwitchedAppId = nil
        lastPlaybackAppId = nil
        mediaPlaybackState = .idle
        nowPlayingTitle = nil
        nowPlayingSubtitle = nil
        updateDerivedMediaFlags()
        youtubeLoungeTask?.cancel()
        youtubeLoungeTask = nil
        youtubeLoungeKey = nil
        resetYouTubeQueueState()
        activeScreenTestPattern = nil
        screenTestBrowserSeen = false
        screenTestStatus = nil
        pendingSessionRestore = true
        controlMode = SessionModeResolver.initialModeBeforeConnect(
            savedMode: pairingStore.getLastControlMode(deviceId: device.id)
        )
        connectionTask = Task { [weak self] in
            guard let self else { return }
            await self.lgWebOsController.connect(device: device)
            if !Task.isCancelled && !self.userDisconnected {
                await self.tryRelocateAndReconnect(device)
            }
        }
    }

    func disconnect() {
        showDevicePicker = false
        connectionTask?.cancel()
        connectionTask = nil
        userDisconnected = true
        activeDevice = nil
        isReconnecting = false
        pendingSessionRestore = false
        lastPlaybackAppId = nil
        lastTvKeyboardOpen = false
        lastTvNowPlayingTitle = nil
        mediaPlaybackState = .idle
        nowPlayingTitle = nil
        nowPlayingSubtitle = nil
        updateDerivedMediaFlags()
        youtubeSearchTask?.cancel()
        youtubeSearchTask = nil
        youtubeLoungeTask?.cancel()
        youtubeLoungeTask = nil
        youtubeLoungeKey = nil
        resetYouTubeQueueState()
        activeSheet = nil
        pendingSheet = nil
        isSheetDismissing = false
        voiceOrigin = .general
        youtubeSearch.visible = false
        utilitiesSheetVisible = false
        activeScreenTestPattern = nil
        screenTestBrowserSeen = false
        screenTestStatus = nil
        screenTestServer.stop()
        LockScreenNowPlayingManager.shared.clear()
        detectedBrand = resolvedDetectedBrand()
        Task { [weak self] in
            await self?.lgWebOsController.disconnect()
        }
        scanDevices()
    }

    func wakeDevice(_ device: TvDevice) {
        showDevicePicker = false
        connectionTask?.cancel()
        userDisconnected = false
        lastConnectedDevice = device
        activeDevice = device
        loadSoundOutputRoles(deviceId: device.id)
        lastAutoSwitchedAppId = nil
        lastPlaybackAppId = nil
        mediaPlaybackState = .idle
        nowPlayingTitle = nil
        nowPlayingSubtitle = nil
        updateDerivedMediaFlags()
        youtubeLoungeTask?.cancel()
        youtubeLoungeTask = nil
        youtubeLoungeKey = nil
        resetYouTubeQueueState()
        activeScreenTestPattern = nil
        screenTestBrowserSeen = false
        screenTestStatus = nil
        pendingSessionRestore = true
        controlMode = SessionModeResolver.initialModeBeforeConnect(
            savedMode: pairingStore.getLastControlMode(deviceId: device.id)
        )
        connectionTask = Task { [weak self] in
            guard let self else { return }
            await self.lgWebOsController.wake(device: device)
            if !Task.isCancelled && !self.userDisconnected {
                let wakeError = self.lgWebOsController.currentState.statusMessage
                await self.tryRelocateAndReconnect(device, fallbackWakeError: wakeError)
            }
        }
    }

    private func tryRelocateAndReconnect(_ device: TvDevice, fallbackWakeError: String? = nil) async {
        guard device.platform == .lgWebOS else { return }
        let isSavedDevice = pairingStore.getSavedDevices().contains {
            $0.id == device.id || $0.ip == device.ip
        }
        guard isSavedDevice else { return }
        let currentState = lgWebOsController.currentState
        guard currentState.status == .error && currentState.isHostUnreachable else { return }

        lgWebOsController.setRelocatingStatus(
            device: device,
            message: AppLocaleManager.tr(
                ru: "Поиск нового IP-адреса ТВ в сети...",
                en: "Searching for TV's new IP on Wi-Fi...",
                fr: "Recherche de la nouvelle IP de la TV sur le Wi-Fi...",
                es: "Buscando la nueva IP del TV en Wi-Fi...",
                de: "Suche neue IP des TVs im WLAN...",
                ar: "جارٍ البحث عن عنوان IP الجديد للتلفاز...",
                zhHant: "正在 Wi-Fi 中搜尋電視的新 IP...",
                ko: "Wi-Fi에서 TV의 새 IP 검색 중...",
                ja: "Wi-Fi 上でテレビの新しい IP を検索中..."
            )
        )

        let ssdpFound = await ssdpDiscovery.discoverLgWebOs(timeoutMs: 2200, forceSubnetSweep: false)
        var match = PairingStore.findRelocatedMatch(
            target: device,
            discovered: ssdpFound,
            savedDevices: pairingStore.getSavedDevices(),
            allowSingleTvFallback: true
        )

        if match == nil && !Task.isCancelled && !userDisconnected {
            let sweepFound = await ssdpDiscovery.discoverLgWebOs(timeoutMs: 1000, forceSubnetSweep: true)
            match = PairingStore.findRelocatedMatch(
                target: device,
                discovered: sweepFound,
                savedDevices: pairingStore.getSavedDevices(),
                allowSingleTvFallback: true
            )
        }

        guard !Task.isCancelled && !userDisconnected else { return }

        if let match {
            let migrated = pairingStore.migrateDeviceIp(
                oldDevice: device,
                newIp: match.ip,
                discovered: match
            )
            savedDevices = pairingStore.getSavedDevices()
            activeDevice = migrated
            lastConnectedDevice = migrated
            detectedBrand = resolvedDetectedBrand()
            loadSoundOutputRoles(deviceId: migrated.id)
            await lgWebOsController.connect(device: migrated)
        } else {
            let wifiOk = diagnosticsReport?.wifiConnected ?? true
            let vpnOff = !(diagnosticsReport?.vpnActive ?? false)
            let hasMac = !(device.macAddress?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true)
            let hasSavedIdentity = hasMac || hasSavedPairingKey(for: device)
            if let fallbackWakeError {
                lgWebOsController.setWakeErrorStatus(device: device, message: fallbackWakeError)
            } else if wifiOk && vpnOff && hasSavedIdentity {
                lgWebOsController.setStandbyStatus(device: device)
            } else {
                lgWebOsController.setHostUnreachableError(device: device)
            }
        }
    }

    private func reconcileSavedDeviceIps(_ discovered: [TvDevice]) {
        guard !discovered.isEmpty else { return }
        var currentSaved = pairingStore.getSavedDevices()
        var changed = false
        for saved in currentSaved {
            if discovered.contains(where: { $0.platform == saved.platform && $0.ip == saved.ip }) {
                continue
            }
            guard let match = PairingStore.findRelocatedMatch(
                target: saved,
                discovered: discovered,
                savedDevices: currentSaved,
                allowSingleTvFallback: true
            ) else {
                continue
            }
            let migrated = pairingStore.migrateDeviceIp(
                oldDevice: saved,
                newIp: match.ip,
                discovered: match
            )
            currentSaved = pairingStore.getSavedDevices()
            if activeDevice?.id == saved.id || activeDevice?.ip == saved.ip {
                activeDevice = migrated
            }
            if lastConnectedDevice?.id == saved.id || lastConnectedDevice?.ip == saved.ip {
                lastConnectedDevice = migrated
            }
            changed = true
        }
        if changed {
            savedDevices = currentSaved
            detectedBrand = resolvedDetectedBrand()
        }
    }

    func trustNewCertificateAndReconnect() {
        let target = tvState.device ?? activeDevice ?? lastConnectedDevice
        guard let target else { return }
        let host = tvState.tlsPinMismatchHost?.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedHost = (host?.isEmpty == false) ? host! : target.ip
        pairingStore.clearTlsCertPin(host: resolvedHost)
        connect(target)
    }

    private func setControlMode(
        _ mode: ControlMode,
        persist: Bool = true,
        contextAppId: String? = nil
    ) {
        let resolvedContext = contextAppId ?? tvState.foregroundAppId
        let dev = tvState.device ?? activeDevice
        controlMode = mode
        if persist, let dev {
            pairingStore.saveLastSessionState(deviceId: dev.id, mode: mode, contextAppId: resolvedContext)
        }
    }

    func selectMode(_ mode: ControlMode) {
        pendingSessionRestore = false
        setControlMode(mode, persist: true)
        if mode == .appContext || mode == .classicRemote {
            lgWebOsController.refreshMediaPlaybackState()
        }
    }

    func openActiveAppControls() {
        pendingSessionRestore = false
        setControlMode(.appContext, persist: true)
        lgWebOsController.refreshMediaPlaybackState()
    }

    func openSmartHub() {
        pendingSessionRestore = false
        setControlMode(.smartHub, persist: true, contextAppId: nil)
        Task { [weak self] in
            await self?.lgWebOsController.launchApp("com.webos.app.home")
        }
    }

    func toggleAutoSwitchMode() {
        autoSwitchMode.toggle()
    }

    private func syncSheetVisibilityFlags(for sheet: ActiveControlSheet?) {
        youtubeSearch.visible = (sheet == .youtubeSearch)
        youtubeQueue.visible = (sheet == .youtubeQueue)
    }

    func presentControlSheet(_ target: ActiveControlSheet) {
        if activeSheet == target {
            pendingSheet = nil
            syncSheetVisibilityFlags(for: target)
            return
        }
        if activeSheet != nil {
            pendingSheet = target
            isSheetDismissing = true
            activeSheet = nil
        } else if isSheetDismissing {
            pendingSheet = target
        } else {
            syncSheetVisibilityFlags(for: target)
            activeSheet = target
        }
    }

    func dismissControlSheet(_ expected: ActiveControlSheet? = nil) {
        if let expected {
            if pendingSheet == expected {
                pendingSheet = nil
            }
            guard activeSheet == expected else { return }
        } else {
            pendingSheet = nil
        }
        if activeSheet != nil {
            isSheetDismissing = true
            activeSheet = nil
        }
    }

    func handleActiveSheetDismissed() {
        isSheetDismissing = false
        youtubeQueueLoadTask?.cancel()
        youtubeQueue.pairingError = nil
        syncSheetVisibilityFlags(for: nil)

        if let next = pendingSheet {
            pendingSheet = nil
            DispatchQueue.main.async { [weak self] in
                guard let self, self.activeSheet == nil, !self.isSheetDismissing else { return }
                self.syncSheetVisibilityFlags(for: next)
                self.activeSheet = next
            }
        } else {
            voiceOrigin = .general
        }
    }

    func setKeyboardSheetVisible(_ visible: Bool) {
        if visible {
            presentControlSheet(.keyboard)
        } else {
            dismissControlSheet(.keyboard)
        }
    }

    func setSupportSheetVisible(_ visible: Bool) {
        supportSheetVisible = visible
        if visible && !isRunningDiagnostics {
            runNetworkDiagnostics()
        }
    }

    func runNetworkDiagnostics() {
        guard !isRunningDiagnostics else { return }
        Task { [weak self] in
            guard let self else { return }
            self.isRunningDiagnostics = true
            let targetIp = self.tvState.device?.ip
                ?? self.activeDevice?.ip
                ?? self.savedDevices.first?.ip
            self.diagnosticsReport = await NetworkDiagnostics.run(targetIp: targetIp)
            self.isRunningDiagnostics = false
        }
    }

    func sendKey(_ key: RemoteKey) {
        if key == .power {
            if tvState.status != .connected || !tvState.isPowerOn {
                if let dev = tvState.device ?? activeDevice {
                    wakeDevice(dev)
                }
                return
            }
        }
        switch key {
        case .play:
            if tvState.mediaPlaybackState == nil && mediaPlaybackState == .paused {
                mediaPlaybackState = .playing
                updateDerivedMediaFlags()
            }
        case .pause:
            if tvState.mediaPlaybackState == nil && mediaPlaybackState == .playing {
                mediaPlaybackState = .paused
                updateDerivedMediaFlags()
            }
        case .stop:
            mediaPlaybackState = .idle
            nowPlayingTitle = nil
            nowPlayingSubtitle = nil
            updateDerivedMediaFlags()
        default:
            break
        }
        Task { [weak self] in
            await self?.lgWebOsController.sendKey(key)
        }
    }

    func toggleMediaPlayPause() {
        let currentState = tvState.mediaPlaybackState ?? mediaPlaybackState
        let sendPlay = (currentState != .playing)
        if tvState.mediaPlaybackState == nil {
            switch currentState {
            case .playing: mediaPlaybackState = .paused
            case .paused: mediaPlaybackState = .playing
            case .idle: mediaPlaybackState = .idle
            }
            updateDerivedMediaFlags()
        }
        Task { [weak self] in
            await self?.lgWebOsController.sendKey(sendPlay ? .play : .pause)
        }
    }

    func onAppContextOk() {
        if tvState.mediaPlaybackState == nil {
            mediaPlaybackState = .playing
            updateDerivedMediaFlags()
        }
        Task { [weak self] in
            guard let self else { return }
            await self.lgWebOsController.sendKey(.ok)
            try? await Task.sleep(nanoseconds: 700_000_000)
            self.lgWebOsController.refreshMediaPlaybackState()
        }
    }

    func nextVideo() {
        Task { [weak self] in
            guard let self else { return }
            let isYouTubeWebOs =
                self.tvState.device?.platform == .lgWebOS &&
                (self.tvState.foregroundAppId.map { Self.youtubeAppIds.contains($0) } ?? false)
            let sentViaLounge = isYouTubeWebOs ? await YouTubeLoungeClient.shared.sendNextVideo() : false
            if !sentViaLounge {
                await self.lgWebOsController.sendKey(.nextTrack)
            }
        }
    }

    func launchApp(_ appId: String) {
        if appId != tvState.foregroundAppId {
            mediaPlaybackState = .idle
            nowPlayingTitle = nil
            nowPlayingSubtitle = nil
            updateDerivedMediaFlags()
        }
        Task { [weak self] in
            guard let self else { return }
            await self.lgWebOsController.launchApp(appId)
            let profile = AppProfileRegistry.resolve(appId)
            switch profile.category {
            case .liveTV:
                self.setControlMode(.classicRemote, persist: true, contextAppId: nil)
            case .homeLauncher:
                self.setControlMode(.smartHub, persist: true, contextAppId: nil)
            default:
                if self.autoSwitchMode && self.controlMode != .classicRemote {
                    self.setControlMode(.appContext, persist: true, contextAppId: appId)
                }
            }
        }
    }

    func switchInput(_ inputId: String) {
        Task { [weak self] in
            await self?.lgWebOsController.switchInput(inputId)
        }
    }

    func openChannel(_ channelId: String) {
        Task { [weak self] in
            await self?.lgWebOsController.openChannel(channelId)
        }
    }

    func setVolume(_ volume: Int) {
        Task { [weak self] in
            await self?.lgWebOsController.setVolume(volume)
        }
    }

    func setMute(_ mute: Bool) {
        Task { [weak self] in
            await self?.lgWebOsController.setMute(mute)
        }
    }

    private func currentDeviceKeyId() -> String {
        tvState.device?.id ?? activeDevice?.id ?? "default"
    }

    private func loadSoundOutputRoles(deviceId: String) {
        roomSoundOutput = pairingStore.getRoomSoundOutput(deviceId: deviceId)
        personalSoundOutput = pairingStore.getPersonalSoundOutput(deviceId: deviceId)
        audioPresets = pairingStore.getAudioPresets(deviceId: deviceId)
    }

    func toggleSoundOutput() {
        let current = tvState.soundOutput
        let presets = audioPresets
        guard let target = AudioPresetLogic.cycleNextPreset(presets: presets, currentSoundOutput: current) else {
            return
        }
        let fallback = AudioPresetLogic.fallbackOutputFor(presets: presets, targetPreset: target)
        Task { [weak self] in
            await self?.lgWebOsController.setSoundOutputWithFallback(primary: target.outputId, fallback: fallback)
        }
    }

    func activateSoundOutput(_ outputId: String) {
        Task { [weak self] in
            await self?.lgWebOsController.setSoundOutput(outputId)
        }
    }

    @discardableResult
    func addAudioPreset(template: AudioPresetTemplate) -> String {
        let deviceId = currentDeviceKeyId()
        let newId = "preset_\(Int(Date().timeIntervalSince1970 * 1000))_\(Int.random(in: 100...999))"
        let newPreset = AudioOutputPreset(
            id: newId,
            name: template.defaultName,
            icon: template.icon,
            outputId: template.defaultOutputId
        )
        audioPresets.append(newPreset)
        pairingStore.saveAudioPresets(deviceId: deviceId, presets: audioPresets)
        return newId
    }

    @discardableResult
    func addAudioPresetForOutput(_ outputId: String) -> String {
        let clean = outputId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return "" }
        if let existing = audioPresets.first(where: { $0.outputId == clean }) {
            return existing.id
        }
        let template = AudioPresetLogic.suggestedTemplateForOutput(clean)
        let deviceId = currentDeviceKeyId()
        let newId = "preset_\(Int(Date().timeIntervalSince1970 * 1000))_\(Int.random(in: 100...999))"
        let newPreset = AudioOutputPreset(
            id: newId,
            name: template.name,
            icon: template.icon,
            outputId: clean
        )
        audioPresets.append(newPreset)
        pairingStore.saveAudioPresets(deviceId: deviceId, presets: audioPresets)
        return newId
    }

    func updateAudioPreset(
        id: String,
        name: String? = nil,
        icon: AudioPresetIcon? = nil,
        outputId: String? = nil
    ) {
        let updated = AudioPresetLogic.applyUpdate(
            presets: audioPresets,
            id: id,
            name: name,
            icon: icon,
            outputId: outputId
        )
        guard updated != audioPresets else { return }
        audioPresets = updated
        let deviceId = currentDeviceKeyId()
        pairingStore.saveAudioPresets(deviceId: deviceId, presets: audioPresets)
        if audioPresets.count >= 2 {
            roomSoundOutput = audioPresets[0].outputId
            personalSoundOutput = audioPresets[1].outputId
        }
    }

    func deleteAudioPreset(id: String) {
        guard audioPresets.count > AudioPresetLogic.minPresets else { return }
        let updated = audioPresets.filter { $0.id != id }
        guard updated.count >= AudioPresetLogic.minPresets else { return }
        audioPresets = updated
        let deviceId = currentDeviceKeyId()
        pairingStore.saveAudioPresets(deviceId: deviceId, presets: audioPresets)
    }

    func setSoundOutputDialogVisible(_ visible: Bool) {
        if visible {
            presentControlSheet(.soundOutput)
            Task { [weak self] in
                await self?.lgWebOsController.refreshSoundOutput()
            }
        } else {
            dismissControlSheet(.soundOutput)
        }
    }

    func updateSoundOutputRole(isPersonal: Bool, outputId: String) {
        let deviceId = currentDeviceKeyId()
        var room = roomSoundOutput
        var personal = personalSoundOutput
        if isPersonal {
            if outputId == room { room = personal }
            personal = outputId
        } else {
            if outputId == personal { personal = room }
            room = outputId
        }
        roomSoundOutput = room
        personalSoundOutput = personal
        pairingStore.saveSoundOutputRoles(deviceId: deviceId, roomOutput: room, personalOutput: personal)
    }

    func toggleSearchInputMode() {
        let next: SearchInputMode = (searchInputMode == .voice) ? .keyboard : .voice
        searchInputMode = next
        pairingStore.saveSearchInputMode(next)
    }

    func setAppLanguage(_ language: AppLanguage) {
        guard language != appLanguage else { return }
        pairingStore.saveAppLanguage(language)
        AppLocaleManager.shared.updateCurrent(language)
        appLanguage = language
    }

    func startVoiceInput(origin: VoiceInputOrigin = .general) {
        voiceOrigin = origin
        presentControlSheet(.voice)
    }

    func switchVoiceToKeyboardFallback() {
        voiceOrigin = .general
        presentControlSheet(.keyboard)
    }

    func onVoiceResult(_ spokenText: String) {
        let origin = voiceOrigin
        voiceOrigin = .general
        let clean = spokenText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else {
            dismissControlSheet(.voice)
            return
        }
        let useYouTubeSearch: Bool
        switch origin {
        case .keyboard:
            useYouTubeSearch = false
        case .youtubeSearch:
            useYouTubeSearch = true
        case .general:
            useYouTubeSearch = (tvState.foregroundAppId.map { Self.youtubeAppIds.contains($0) } ?? false) && !tvState.isKeyboardOpen
        }
        if useYouTubeSearch {
            searchYouTube(clean)
        } else {
            dismissControlSheet(.voice)
            sendText(clean)
        }
    }

    func openYouTubeSearch() {
        youtubeQueueLoadTask?.cancel()
        youtubeSearch.error = nil
        youtubeSearch.canQueueToTv = YouTubeLoungeClient.shared.isSessionActive
        presentControlSheet(.youtubeSearch)
    }

    func closeYouTubeSearch() {
        youtubeSearchTask?.cancel()
        youtubeSearchTask = nil
        youtubeSearch.isLoading = false
        dismissControlSheet(.youtubeSearch)
    }

    func openYouTubeQueue() {
        youtubeQueue.error = nil
        youtubeQueue.pairingError = nil
        youtubeQueue.actionError = nil
        presentControlSheet(.youtubeQueue)
        loadYouTubeQueue()
    }

    func refreshYouTubeQueue() {
        loadYouTubeQueue()
    }

    func closeYouTubeQueue() {
        youtubeQueueLoadTask?.cancel()
        youtubeQueue.pairingError = nil
        youtubeQueue.actionError = nil
        dismissControlSheet(.youtubeQueue)
    }

    func openSearchFromQueue() {
        youtubeQueueLoadTask?.cancel()
        youtubeQueue.pairingError = nil
        youtubeQueue.actionError = nil
        youtubeSearch.error = nil
        youtubeSearch.canQueueToTv = YouTubeLoungeClient.shared.isSessionActive
        presentControlSheet(.youtubeSearch)
    }

    func pairYouTubeWithTvCode(_ rawCode: String) {
        let digits = rawCode.filter(\.isNumber)
        if digits.count < 9 {
            youtubeQueue.pairingError = AppLocaleManager.tr(
                ru: "Введите 12-значный код с экрана ТВ",
                en: "Enter the 12-digit code shown on your TV",
                fr: "Saisissez le code à 12 chiffres affiché sur la TV",
                es: "Ingresa el código de 12 dígitos que aparece en el TV",
                de: "Gib den 12-stelligen Code vom TV-Bildschirm ein",
                ar: "أدخل الرمز المكون من 12 رقماً المعروض على التلفاز",
                zhHant: "請輸入電視螢幕上顯示的 12 位數字代碼",
                ko: "TV 화면에 표시된 12자리 코드를 입력하세요",
                ja: "テレビ画面に表示された 12 桁のコードを入力してください"
            )
            return
        }
        let deviceId = tvState.device?.id ?? activeDevice?.id ?? youtubeLoungeDeviceId ?? "default"
        let tvIp = tvState.device?.ip ?? activeDevice?.ip
        youtubeQueue.isPairingTvCode = true
        youtubeQueue.pairingError = nil

        Task { [weak self] in
            guard let self else { return }
            if let paired = await YouTubeLoungeClient.shared.pairWithTvCode(digits) {
                self.pairingStore.saveYouTubeScreenId(deviceId: deviceId, screenId: paired.screenId)
                self.youtubeQueue.needsTvCode = false
                self.youtubeQueue.isPairingTvCode = false
                self.youtubeQueue.pairingError = nil
                if let tvIp, !tvIp.isEmpty {
                    self.startYouTubeLoungeObserver(tvIp: tvIp, deviceId: deviceId)
                }
            } else {
                self.youtubeQueue.isPairingTvCode = false
                self.youtubeQueue.pairingError = AppLocaleManager.tr(
                    ru: "Код не подошёл или истёк. Откройте на ТВ: YouTube → Настройки → Подключить по коду ТВ.",
                    en: "Code invalid or expired. On TV open: YouTube → Settings → Link with TV code.",
                    fr: "Code invalide ou expiré. Sur la TV ouvrez : YouTube → Paramètres → Associer avec un code TV.",
                    es: "Código inválido o caducado. En el TV abre: YouTube → Ajustes → Vincular con código de TV.",
                    de: "Code ungültig oder abgelaufen. Öffne am TV: YouTube → Einstellungen → Mit TV-Code verknüpfen.",
                    ar: "الرمز غير صالح أو منتهي الصلاحية. افتح على التلفاز: YouTube ← الإعدادات ← الربط برمز التلفاز.",
                    zhHant: "代碼無效或已過期。請在電視上開啟：YouTube → 設定 → 使用電視代碼連結。",
                    ko: "코드가 잘못되었거나 만료되었습니다. TV에서 YouTube → 설정 → TV 코드로 연결을 여세요.",
                    ja: "コードが無効または期限切れです。テレビで YouTube → 設定 → テレビコードでリンク を開いてください。"
                )
            }
        }
    }

    private func startYouTubeLoungeObserver(tvIp: String, deviceId: String) {
        youtubeLoungeTask?.cancel()
        youtubeLoungeDeviceId = deviceId
        let savedScreenId = pairingStore.getYouTubeScreenId(deviceId: deviceId)
        youtubeLoungeTask = Task { [weak self] in
            await YouTubeLoungeClient.shared.observeYouTube(
                tvIp: tvIp,
                savedScreenId: savedScreenId,
                onDialInfo: { [weak self] dialInfo in
                    Task { @MainActor [weak self] in
                        if (dialInfo.brand?.isEmpty == false) || (dialInfo.model?.isEmpty == false) {
                            self?.applyBrandForIp(tvIp, rawBrand: dialInfo.brand, modelName: dialInfo.model)
                        }
                    }
                },
                onScreenIdResolved: { [weak self] resolvedId in
                    Task { @MainActor [weak self] in
                        self?.pairingStore.saveYouTubeScreenId(deviceId: deviceId, screenId: resolvedId)
                    }
                },
                onScreenIdInvalidated: { [weak self] in
                    Task { @MainActor [weak self] in
                        self?.pairingStore.clearYouTubeScreenId(deviceId: deviceId)
                    }
                },
                onPairingRequired: { [weak self] required in
                    Task { @MainActor [weak self] in
                        self?.youtubeQueue.needsTvCode = required
                    }
                },
                onUpdate: { [weak self] update in
                    Task { @MainActor [weak self] in
                        self?.handleYouTubeUpdate(update)
                    }
                }
            )
        }
    }

    private func handleYouTubeUpdate(_ update: YouTubeNowPlaying) {
        let prevVideoId = currentYoutubeVideoId
        let prevListId = currentYoutubeListId
        let currentIds = youtubeQueue.items.map(\.videoId)
        let normalizedServerQueue = YouTubeLoungeClient.sliceQueueFromCurrent(
            update.queueVideoIds,
            currentVideoId: update.videoId
        )
        let serverQueueMatchesCurrent = update.queueVideoIds.count >= 2 && normalizedServerQueue == currentIds
        if serverQueueMatchesCurrent {
            lastLocalQueueMutationAt = nil
        }
        let inMutationGrace = lastLocalQueueMutationAt.map { Date().timeIntervalSince($0) < 2.5 } ?? false
        let ignoreStaleQueueUpdate = youtubeQueue.visible &&
            inMutationGrace &&
            !serverQueueMatchesCurrent &&
            !YouTubeLoungeClient.isRealPlaylistId(update.listId)

        currentYoutubeListId = update.listId
        if !ignoreStaleQueueUpdate {
            currentYoutubeVideoId = update.videoId
            currentYoutubeQueueIds = update.queueVideoIds
            currentYoutubeUpNextId = update.upNextVideoId
        }

        if let vid = update.videoId, !vid.isEmpty {
            if let title = update.title, !title.isEmpty {
                nowPlayingTitle = title
                nowPlayingSubtitle = update.channelName
            }
            if let playing = update.isPlaying {
                mediaPlaybackState = playing ? .playing : .paused
                updateDerivedMediaFlags()
            }
            youtubeQueue.needsTvCode = false
        } else if update.isPlaying == false {
            nowPlayingTitle = nil
            nowPlayingSubtitle = nil
            mediaPlaybackState = .idle
            updateDerivedMediaFlags()
        }

        if youtubeQueue.visible && !ignoreStaleQueueUpdate {
            let videoChanged = update.videoId != prevVideoId
            let listChanged = update.listId != prevListId
            let alreadyInList = update.videoId.map { id in
                youtubeQueue.items.contains { $0.videoId == id }
            } ?? false
            let serverQueueChanged = update.queueVideoIds.count >= 2 && normalizedServerQueue != currentIds
            let meaningfulListChange = listChanged &&
                !serverQueueMatchesCurrent &&
                (YouTubeLoungeClient.isRealPlaylistId(update.listId) || YouTubeLoungeClient.isRealPlaylistId(prevListId))

            if videoChanged, let vid = update.videoId, !vid.isEmpty,
               let idx = youtubeQueue.items.firstIndex(where: { $0.videoId == vid }), idx > 0 {
                youtubeQueue.items = Array(youtubeQueue.items[idx...])
            }
            youtubeQueue.currentVideoId = update.videoId
            youtubeQueue.upNextVideoId = update.upNextVideoId
            youtubeQueue.canEdit = YouTubeLoungeClient.shared.isSessionActive && youtubeQueue.items.count > 1
            if (videoChanged && !alreadyInList) || meaningfulListChange || serverQueueChanged {
                loadYouTubeQueue()
            }
        }
        if youtubeSearch.visible {
            youtubeSearch.canQueueToTv = YouTubeLoungeClient.shared.isSessionActive
        }
    }

    private func resetYouTubeQueueState() {
        currentYoutubeVideoId = nil
        currentYoutubeListId = nil
        currentYoutubeQueueIds = []
        currentYoutubeUpNextId = nil
        lastLocalQueueMutationAt = nil
        youtubeQueueLoadTask?.cancel()
        youtubeQueueLoadTask = nil
        youtubeQueue = YouTubeQueueUiState()
    }

    private func loadYouTubeQueue() {
        let videoId = currentYoutubeVideoId
        let listId = currentYoutubeListId
        let loungeIds = currentYoutubeQueueIds
        let upNextId = currentYoutubeUpNextId
        let nowTitle = nowPlayingTitle
        let nowChannel = nowPlayingSubtitle

        if (videoId?.isEmpty ?? true) && loungeIds.isEmpty {
            youtubeQueueLoadTask?.cancel()
            youtubeQueue.queueTitle = nil
            youtubeQueue.currentVideoId = nil
            youtubeQueue.upNextVideoId = nil
            youtubeQueue.items = []
            youtubeQueue.isLoading = false
            youtubeQueue.error = nil
            return
        }

        youtubeQueueLoadTask?.cancel()
        youtubeQueue.currentVideoId = videoId
        youtubeQueue.upNextVideoId = upNextId
        youtubeQueue.isLoading = youtubeQueue.items.isEmpty
        youtubeQueue.error = nil

        youtubeQueueLoadTask = Task { [weak self] in
            guard let self else { return }
            do {
                let isPlaylist = YouTubeLoungeClient.isRealPlaylistId(listId)
                func resolveLoungeItems() async -> [YouTubeVideoItem] {
                    let uniqueIds = YouTubeLoungeClient.sliceQueueFromCurrent(
                        loungeIds,
                        currentVideoId: videoId,
                        limit: 20
                    )
                    return await withTaskGroup(of: (Int, YouTubeVideoItem?).self) { group in
                        for (idx, id) in uniqueIds.enumerated() {
                            group.addTask { [weak self] in
                                guard let self else { return (idx, nil) }
                                let item = await self.resolveQueueItem(
                                    id: id,
                                    fallbackTitle: id == videoId ? nowTitle : nil,
                                    fallbackChannel: id == videoId ? nowChannel : nil
                                )
                                return (idx, item)
                            }
                        }
                        var collected: [(Int, YouTubeVideoItem)] = []
                        for await (idx, item) in group {
                            if let item {
                                collected.append((idx, item))
                            }
                        }
                        return collected.sorted { $0.0 < $1.0 }.map(\.1)
                    }
                }

                let queueTitle: String?
                let items: [YouTubeVideoItem]
                if !isPlaylist && loungeIds.count >= 2 {
                    queueTitle = nil
                    items = await resolveLoungeItems()
                } else {
                    let targetVideoId = videoId ?? loungeIds[0]
                    let queueResult = try await YouTubeSearchClient.fetchUpNextQueue(
                        videoId: targetVideoId,
                        playlistId: listId
                    )
                    if isPlaylist &&
                        queueResult.queueTitle == nil &&
                        loungeIds.count >= 2 &&
                        (videoId == nil || loungeIds.contains(videoId!)) {
                        queueTitle = nil
                        items = await resolveLoungeItems()
                    } else {
                        var ordered: [YouTubeVideoItem] = []
                        var orderedIds: Set<String> = []

                        func appendUnique(_ item: YouTubeVideoItem) {
                            if orderedIds.insert(item.videoId).inserted {
                                ordered.append(item)
                            }
                        }

                        let hasCurrent = queueResult.items.contains { $0.videoId == targetVideoId }
                        if !hasCurrent,
                           let curr = await self.resolveQueueItem(id: targetVideoId, fallbackTitle: nowTitle, fallbackChannel: nowChannel) {
                            appendUnique(curr)
                        }

                        if hasCurrent {
                            for item in queueResult.items { appendUnique(item) }
                            if !isPlaylist,
                               let upId = upNextId, !upId.isEmpty, upId != targetVideoId, orderedIds.contains(targetVideoId) {
                                let existingUpIdx = ordered.firstIndex { $0.videoId == upId }
                                let upNextItem: YouTubeVideoItem?
                                if let idx = existingUpIdx {
                                    upNextItem = ordered.remove(at: idx)
                                    orderedIds.remove(upId)
                                } else {
                                    upNextItem = await self.resolveQueueItem(id: upId, fallbackTitle: nil, fallbackChannel: nil)
                                }
                                if let upNextItem,
                                   let currIdx = ordered.firstIndex(where: { $0.videoId == targetVideoId }) {
                                    ordered.insert(upNextItem, at: currIdx + 1)
                                    orderedIds.insert(upNextItem.videoId)
                                }
                            }
                        } else {
                            if !isPlaylist, let upId = upNextId, !upId.isEmpty, upId != targetVideoId {
                                if let existingUp = queueResult.items.first(where: { $0.videoId == upId }) {
                                    appendUnique(existingUp)
                                } else if let fetchedUp = await self.resolveQueueItem(id: upId, fallbackTitle: nil, fallbackChannel: nil) {
                                    appendUnique(fetchedUp)
                                }
                            }
                            for item in queueResult.items { appendUnique(item) }
                        }
                        queueTitle = queueResult.queueTitle
                        if let currentIdx = ordered.firstIndex(where: { $0.videoId == targetVideoId }), currentIdx > 0 {
                            items = Array(ordered[currentIdx...])
                        } else {
                            items = ordered
                        }
                    }
                }

                self.youtubeQueue.queueTitle = queueTitle
                self.youtubeQueue.currentVideoId = self.currentYoutubeVideoId ?? videoId
                self.youtubeQueue.upNextVideoId = self.currentYoutubeUpNextId ?? upNextId
                self.youtubeQueue.items = items
                self.youtubeQueue.isLoading = false
                self.youtubeQueue.error = nil
                self.youtubeQueue.canEdit = YouTubeLoungeClient.shared.isSessionActive && items.count > 1
                self.youtubeQueue.actionError = nil
            } catch {
                if error is CancellationError || Task.isCancelled { return }
                self.youtubeQueue.isLoading = false
                self.youtubeQueue.error = AppLocaleManager.tr(
                    ru: "Не удалось загрузить очередь воспроизведения. Проверьте интернет.",
                    en: "Could not load playback queue. Check your connection.",
                    fr: "Impossible de charger la file de lecture. Vérifiez votre connexion.",
                    es: "No se pudo cargar la cola de reproducción. Revisa tu conexión.",
                    de: "Wiedergabeliste konnte nicht geladen werden. Prüfe deine Verbindung.",
                    ar: "تعذر تحميل قائمة التشغيل. تحقق من اتصالك بالإنترنت.",
                    zhHant: "無法載入播放佇列。請檢查網路連線。",
                    ko: "재생 대기열을 불러오지 못했습니다. 연결을 확인하세요.",
                    ja: "再生キューを読み込めませんでした。接続を確認してください。"
                )
            }
        }
    }

    private func resolveQueueItem(id: String, fallbackTitle: String?, fallbackChannel: String?) async -> YouTubeVideoItem? {
        let cleanId = id.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanId.isEmpty else { return nil }
        let meta = await YouTubeLoungeClient.shared.fetchVideoMetadata(videoId: cleanId)
        let title = (meta?.0.isEmpty == false ? meta?.0 : nil)
            ?? (fallbackTitle?.isEmpty == false ? fallbackTitle : nil)
        guard let validTitle = title else { return nil }
        let channel = (meta?.1.isEmpty == false ? meta?.1 : nil)
            ?? (fallbackChannel?.isEmpty == false ? fallbackChannel : nil)
            ?? "YouTube"
        return YouTubeVideoItem(
            videoId: cleanId,
            title: validTitle,
            channelName: channel,
            duration: "",
            thumbnailUrl: "https://i.ytimg.com/vi/\(cleanId)/mqdefault.jpg"
        )
    }

    func moveYouTubeQueueItem(fromIndex: Int, toIndex: Int) {
        let items = youtubeQueue.items
        guard items.indices.contains(fromIndex) else { return }
        let activeId = (youtubeQueue.currentVideoId ?? currentYoutubeVideoId).flatMap { cid in
            items.contains(where: { $0.videoId == cid }) ? cid : nil
        } ?? items[0].videoId
        let pinnedCurrentAtZero = (items.first?.videoId == activeId)
        if pinnedCurrentAtZero && fromIndex == 0 { return }
        let minIndex = pinnedCurrentAtZero ? 1 : 0
        let safeToIndex = min(max(toIndex, minIndex), items.count - 1)
        guard fromIndex != safeToIndex else { return }

        var reordered = items
        let moved = reordered.remove(at: fromIndex)
        reordered.insert(moved, at: safeToIndex)

        let newIds = reordered.map(\.videoId)
        let activeIndex = newIds.firstIndex(of: activeId) ?? 0
        let nextUpNext = (activeIndex + 1 < newIds.count) ? newIds[activeIndex + 1] : nil

        currentYoutubeQueueIds = newIds
        currentYoutubeListId = nil
        currentYoutubeUpNextId = nextUpNext
        lastLocalQueueMutationAt = Date()

        youtubeQueue.items = reordered
        youtubeQueue.currentVideoId = activeId
        youtubeQueue.upNextVideoId = nextUpNext
        youtubeQueue.canEdit = YouTubeLoungeClient.shared.isSessionActive && reordered.count > 1
        youtubeQueue.actionError = nil

        Task { [weak self] in
            guard let self else { return }
            let ok = await YouTubeLoungeClient.shared.setPlaylistQueue(
                videoId: activeId,
                videoIds: newIds,
                currentIndex: activeIndex
            )
            if !ok {
                self.youtubeQueue.actionError = AppLocaleManager.tr(
                    ru: "Не удалось обновить порядок очереди на ТВ",
                    en: "Could not update queue order on TV",
                    fr: "Impossible de mettre à jour l'ordre de la file sur la TV",
                    es: "No se pudo actualizar el orden de la cola en el TV",
                    de: "Reihenfolge der Warteschlange auf dem TV konnte nicht aktualisiert werden",
                    ar: "تعذر تحديث ترتيب القائمة على التلفاز",
                    zhHant: "無法更新電視上的佇列順序",
                    ko: "TV에서 대기열 순서를 업데이트하지 못했습니다",
                    ja: "テレビ上のキュー順序を更新できませんでした"
                )
                self.loadYouTubeQueue()
            }
        }
    }

    func moveYouTubeQueueItemNext(videoId: String) {
        let items = youtubeQueue.items
        guard let fromIndex = items.firstIndex(where: { $0.videoId == videoId }) else { return }
        let currId = youtubeQueue.currentVideoId ?? currentYoutubeVideoId
        let currIdx = currId.flatMap { cid in items.firstIndex(where: { $0.videoId == cid }) } ?? -1
        if fromIndex == currIdx { return }
        let targetIndex: Int
        if currIdx >= 0 {
            targetIndex = (fromIndex < currIdx) ? currIdx : min(currIdx + 1, items.count - 1)
        } else {
            targetIndex = 0
        }
        moveYouTubeQueueItem(fromIndex: fromIndex, toIndex: targetIndex)
    }

    func removeYouTubeQueueItem(videoId: String) {
        let items = youtubeQueue.items
        guard let removedIndex = items.firstIndex(where: { $0.videoId == videoId }),
              items.count > 1 else { return }

        let hadServerQueue = currentYoutubeQueueIds.count >= 2 && currentYoutubeQueueIds.contains(videoId)
        let remaining = items.filter { $0.videoId != videoId }
        let remainingIds = remaining.map(\.videoId)
        let currId = youtubeQueue.currentVideoId ?? currentYoutubeVideoId
        let wasCurrent = (videoId == currId)
        let nextActiveItem = wasCurrent
            ? remaining[min(removedIndex, remaining.count - 1)]
            : (remaining.first(where: { $0.videoId == currId }) ?? remaining[0])
        let activeId = nextActiveItem.videoId
        let activeIndex = remainingIds.firstIndex(of: activeId) ?? 0
        let nextUpNext = (activeIndex + 1 < remainingIds.count) ? remainingIds[activeIndex + 1] : nil

        currentYoutubeQueueIds = remainingIds
        currentYoutubeListId = nil
        currentYoutubeUpNextId = nextUpNext
        lastLocalQueueMutationAt = Date()
        if wasCurrent {
            currentYoutubeVideoId = activeId
            mediaPlaybackState = .playing
            nowPlayingTitle = nextActiveItem.title
            nowPlayingSubtitle = nextActiveItem.channelName
            updateDerivedMediaFlags()
        }

        youtubeQueue.items = remaining
        youtubeQueue.currentVideoId = activeId
        youtubeQueue.upNextVideoId = nextUpNext
        youtubeQueue.canEdit = YouTubeLoungeClient.shared.isSessionActive && remaining.count > 1
        youtubeQueue.actionError = nil

        Task { [weak self] in
            guard let self else { return }
            let ok: Bool
            if wasCurrent {
                ok = await YouTubeLoungeClient.shared.setPlaylistQueue(
                    videoId: activeId,
                    videoIds: remainingIds,
                    currentIndex: activeIndex,
                    currentTimeSec: 0
                )
            } else if hadServerQueue {
                let removed = await YouTubeLoungeClient.shared.removeVideoFromQueue(videoId)
                ok = removed
                    ? true
                    : await YouTubeLoungeClient.shared.setPlaylistQueue(
                        videoId: activeId,
                        videoIds: remainingIds,
                        currentIndex: activeIndex
                    )
            } else {
                ok = await YouTubeLoungeClient.shared.setPlaylistQueue(
                    videoId: activeId,
                    videoIds: remainingIds,
                    currentIndex: activeIndex
                )
            }
            if !ok {
                self.youtubeQueue.actionError = AppLocaleManager.tr(
                    ru: "Не удалось удалить видео из очереди на ТВ",
                    en: "Could not remove video from TV queue",
                    fr: "Impossible de retirer la vidéo de la file sur la TV",
                    es: "No se pudo quitar el video de la cola del TV",
                    de: "Video konnte nicht aus der TV-Warteschlange entfernt werden",
                    ar: "تعذرت إزالة الفيديو من قائمة التلفاز",
                    zhHant: "無法從電視佇列移除影片",
                    ko: "TV 대기열에서 동영상을 삭제하지 못했습니다",
                    ja: "テレビのキューから動画を削除できませんでした"
                )
                self.loadYouTubeQueue()
            }
        }
    }

    func enqueueYouTubeVideo(_ video: YouTubeVideoItem, playNext: Bool) {
        Task { [weak self] in
            guard let self else { return }
            let ok = playNext
                ? await YouTubeLoungeClient.shared.insertVideoNext(video.videoId)
                : await YouTubeLoungeClient.shared.addVideoToQueue(video.videoId)
            if ok {
                let toastText = playNext
                    ? AppLocaleManager.tr(
                        ru: "Далее: \(video.title)",
                        en: "Playing next: \(video.title)",
                        fr: "À suivre : \(video.title)",
                        es: "Siguiente: \(video.title)",
                        de: "Als Nächstes: \(video.title)",
                        ar: "التالي: \(video.title)",
                        zhHant: "下一部：\(video.title)",
                        ko: "다음 재생: \(video.title)",
                        ja: "次に再生：\(video.title)"
                    )
                    : AppLocaleManager.tr(
                        ru: "Добавлено в очередь: \(video.title)",
                        en: "Added to queue: \(video.title)",
                        fr: "Ajouté à la file : \(video.title)",
                        es: "Agregado a la cola: \(video.title)",
                        de: "Zur Warteschlange hinzugefügt: \(video.title)",
                        ar: "تمت الإضافة إلى القائمة: \(video.title)",
                        zhHant: "已加入佇列：\(video.title)",
                        ko: "대기열에 추가됨: \(video.title)",
                        ja: "キューに追加：\(video.title)"
                    )
                await self.lgWebOsController.showToast(toastText)
            }
        }
    }

    func searchYouTube(_ query: String) {
        let clean = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        youtubeSearchTask?.cancel()
        youtubeSearch.canQueueToTv = YouTubeLoungeClient.shared.isSessionActive
        presentControlSheet(.youtubeSearch)
        youtubeSearch.query = clean
        youtubeSearch.isLoading = true
        youtubeSearch.error = nil

        youtubeSearchTask = Task { [weak self] in
            guard let self else { return }
            do {
                let items = try await YouTubeSearchClient.search(query: clean)
                guard !Task.isCancelled else { return }
                self.youtubeSearch.results = items
                self.youtubeSearch.isLoading = false
                self.youtubeSearch.error = nil
            } catch {
                if error is CancellationError || Task.isCancelled { return }
                self.youtubeSearch.isLoading = false
                self.youtubeSearch.error = AppLocaleManager.tr(
                    ru: "Ошибка поиска YouTube. Проверьте интернет и попробуйте снова.",
                    en: "YouTube search failed. Check your connection and try again.",
                    fr: "Échec de la recherche YouTube. Vérifiez votre connexion et réessayez.",
                    es: "Error en la búsqueda de YouTube. Revisa tu conexión e inténtalo de nuevo.",
                    de: "YouTube-Suche fehlgeschlagen. Prüfe deine Verbindung und versuche es erneut.",
                    ar: "فشل بحث YouTube. تحقق من اتصالك وحاول مرة أخرى.",
                    zhHant: "YouTube 搜尋失敗。請檢查連線後重試。",
                    ko: "YouTube 검색에 실패했습니다. 연결을 확인하고 다시 시도하세요.",
                    ja: "YouTube 検索に失敗しました。接続を確認して再試行してください。"
                )
            }
        }
    }

    func playYouTubeVideo(_ video: YouTubeVideoItem) {
        dismissControlSheet(.youtubeSearch)
        dismissControlSheet(.youtubeQueue)
        youtubeSearch.visible = false
        youtubeQueue.visible = false
        currentYoutubeVideoId = video.videoId
        currentYoutubeListId = nil
        currentYoutubeQueueIds = []
        currentYoutubeUpNextId = nil
        mediaPlaybackState = .playing
        nowPlayingTitle = video.title
        nowPlayingSubtitle = video.channelName
        updateDerivedMediaFlags()
        setControlMode(.appContext, persist: true, contextAppId: "youtube.leanback.v4")
        Task { [weak self] in
            guard let self else { return }
            if self.tvState.status == .connected {
                let isYouTubeActive = (self.tvState.foregroundAppId.map { Self.youtubeAppIds.contains($0) } ?? false)
                let handledViaLounge: Bool
                if isYouTubeActive && YouTubeLoungeClient.shared.isSessionActive {
                    handledViaLounge = await YouTubeLoungeClient.shared.playSingleVideo(video.videoId)
                } else {
                    handledViaLounge = false
                }
                if !handledViaLounge {
                    await self.lgWebOsController.playYouTubeVideo(video.videoId)
                }
            } else {
                self.pendingYouTubeVideoId = video.videoId
                self.onAppResumed()
            }
        }
    }

    func playYouTubeQueueItem(_ video: YouTubeVideoItem) {
        let queueItems = youtubeQueue.items
        let listId = currentYoutubeListId
        let loungeQueueIds = currentYoutubeQueueIds
        let targetIndex = queueItems.firstIndex { $0.videoId == video.videoId }
        let trimmedItems: [YouTubeVideoItem]
        if let targetIndex, targetIndex > 0 {
            trimmedItems = Array(queueItems[targetIndex...])
        } else {
            trimmedItems = queueItems
        }
        let nextUpNextId = trimmedItems.count > 1 ? trimmedItems[1].videoId : nil

        dismissControlSheet(.youtubeSearch)
        youtubeSearch.visible = false
        currentYoutubeVideoId = video.videoId
        currentYoutubeUpNextId = nextUpNextId
        if trimmedItems.count >= 2 && !YouTubeLoungeClient.isRealPlaylistId(listId) {
            currentYoutubeListId = nil
            currentYoutubeQueueIds = trimmedItems.map(\.videoId)
        } else if !loungeQueueIds.contains(video.videoId) && !YouTubeLoungeClient.isRealPlaylistId(listId) {
            currentYoutubeListId = nil
            currentYoutubeQueueIds = []
        }
        lastLocalQueueMutationAt = Date()
        youtubeQueue.items = trimmedItems
        youtubeQueue.currentVideoId = video.videoId
        youtubeQueue.upNextVideoId = nextUpNextId
        youtubeQueue.canEdit = YouTubeLoungeClient.shared.isSessionActive && trimmedItems.count > 1
        youtubeQueue.actionError = nil
        mediaPlaybackState = .playing
        nowPlayingTitle = video.title
        nowPlayingSubtitle = video.channelName
        updateDerivedMediaFlags()
        setControlMode(.appContext, persist: true, contextAppId: "youtube.leanback.v4")
        Task { [weak self] in
            guard let self else { return }
            if self.tvState.status == .connected {
                let isYouTubeActive = (self.tvState.foregroundAppId.map { Self.youtubeAppIds.contains($0) } ?? false)
                let handledViaLounge: Bool
                if isYouTubeActive && YouTubeLoungeClient.shared.isSessionActive {
                    if YouTubeLoungeClient.isRealPlaylistId(listId), let listId, loungeQueueIds.count < 2 {
                        handledViaLounge = await YouTubeLoungeClient.shared.setPlaylistByListId(
                            videoId: video.videoId,
                            listId: listId,
                            currentIndex: nil,
                            currentTimeSec: 0
                        )
                    } else if trimmedItems.count >= 2 {
                        handledViaLounge = await YouTubeLoungeClient.shared.setPlaylistQueue(
                            videoId: video.videoId,
                            videoIds: trimmedItems.map(\.videoId),
                            currentIndex: 0,
                            currentTimeSec: 0
                        )
                    } else {
                        handledViaLounge = await YouTubeLoungeClient.shared.playSingleVideo(video.videoId)
                    }
                } else {
                    handledViaLounge = false
                }
                if !handledViaLounge {
                    await self.lgWebOsController.playYouTubeVideo(video.videoId, playlistId: listId)
                }
            } else {
                self.pendingYouTubeVideoId = video.videoId
                self.onAppResumed()
            }
        }
    }

    func sendText(_ text: String) {
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        dismissControlSheet(.keyboard)
        Task { [weak self] in
            guard let self else { return }
            if self.tvState.status == .connected {
                await self.lgWebOsController.sendText(clean)
            } else {
                self.pendingText = clean
                self.onAppResumed()
            }
        }
    }

    func deleteCharacters() {
        Task { [weak self] in
            await self?.lgWebOsController.deleteCharacters(1)
        }
    }

    func movePointer(dx: Int, dy: Int) {
        Task { [weak self] in
            await self?.lgWebOsController.movePointer(dx: dx, dy: dy)
        }
    }

    func clickPointer() {
        Task { [weak self] in
            await self?.lgWebOsController.clickPointer()
        }
    }

    func scrollPointer(dx: Int, dy: Int) {
        Task { [weak self] in
            await self?.lgWebOsController.scrollPointer(dx: dx, dy: dy)
        }
    }

    func refreshCatalog() {
        Task { [weak self] in
            await self?.lgWebOsController.refreshCatalog()
        }
    }

    func setUtilitiesSheetVisible(_ visible: Bool) {
        if visible && !entitlement.hasProAccess {
            openPaywall(showAllPlans: false)
            return
        }
        utilitiesSheetVisible = visible
    }

    func openPaywall(showAllPlans: Bool = false) {
        storeKitManager.clearError()
        paywallShowAllPlans = showAllPlans
        paywallVisible = true
        if !storeKitManager.entitlement.isStoreReady {
            Task { [weak self] in
                await self?.storeKitManager.loadProducts()
            }
        }
    }

    func dismissPaywall() {
        paywallVisible = false
    }

    func continueFreeTier() {
        storeKitManager.continueFree()
        paywallVisible = false
    }

    func purchasePlan(_ plan: BillingPlan) {
        Task { [weak self] in
            guard let self else { return }
            let ok = await self.storeKitManager.purchase(plan: plan)
            if ok {
                self.paywallVisible = false
            }
        }
    }

    func restorePurchases() {
        Task { [weak self] in
            await self?.storeKitManager.restorePurchases()
        }
    }

    func dismissLifetimeCancelReminder() {
        storeKitManager.lifetimeCancelReminderVisible = false
    }

    func setKeepScreenAwake(_ enabled: Bool) {
        if enabled && !entitlement.hasProAccess {
            openPaywall(showAllPlans: false)
            return
        }
        keepScreenAwake = enabled
        pairingStore.saveKeepScreenAwake(enabled)
    }

    func renameSavedDevice(deviceId: String, newName: String) {
        guard entitlement.hasProAccess else {
            openPaywall(showAllPlans: false)
            return
        }
        guard let renamed = pairingStore.renameDevice(deviceId: deviceId, newName: newName) else { return }
        savedDevices = pairingStore.getSavedDevices()
        if activeDevice?.id == deviceId {
            activeDevice = renamed
        }
        if lastConnectedDevice?.id == deviceId {
            lastConnectedDevice = renamed
        }
    }

    private func syncLockScreenNowPlaying() {
        let enabled = entitlement.hasProAccess && tvState.status == .connected
        let artworkUrl = currentYoutubeVideoId.flatMap { id -> String? in
            id.isEmpty ? nil : "https://i.ytimg.com/vi/\(id)/hqdefault.jpg"
        }
        LockScreenNowPlayingManager.shared.update(
            enabled: enabled,
            title: nowPlayingTitle,
            subtitle: nowPlayingSubtitle ?? tvState.device?.name ?? activeDevice?.name,
            isPlaying: isMediaPlaying,
            artworkUrl: artworkUrl
        )
    }

    func getSupportWhatsAppPhone() -> String {
        let trimmed = BrandConfig.supportWhatsAppPhone.trimmingCharacters(in: .whitespacesAndNewlines)
        let defaultPhone: String
        if trimmed.isEmpty {
            defaultPhone = ""
        } else {
            defaultPhone = trimmed.hasPrefix("+") ? trimmed : "+\(trimmed)"
        }
        return pairingStore.getSupportWhatsAppPhone(defaultPhone: defaultPhone)
    }

    func saveSupportWhatsAppPhone(_ phone: String) {
        pairingStore.saveSupportWhatsAppPhone(phone)
    }

    func getSavedSupportCity() -> String? {
        pairingStore.getSupportCity()
    }

    func saveSupportCity(_ city: String) {
        pairingStore.saveSupportCity(city)
    }

    func dismissWolGuide() {
        wolGuideDismissed = true
        pairingStore.setWolGuideDismissed(true)
    }

    func openTvSettings() {
        Task { [weak self] in
            await self?.lgWebOsController.launchApp("com.palm.app.settings")
        }
    }

    private static let sleepTimerNotificationId = "tv_sleep_timer"

    nonisolated static func computeRemainingSeconds(
        endAtEpochMs: Int64,
        nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) -> Int {
        let diff = endAtEpochMs - nowEpochMs
        if diff <= 0 { return 0 }
        return Int((diff + 999) / 1000)
    }

    private func scheduleSleepTimerLocalNotification(seconds: Int) {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound]) { _, _ in }
        center.removePendingNotificationRequests(withIdentifiers: [Self.sleepTimerNotificationId])

        let content = UNMutableNotificationContent()
        content.title = AppLocaleManager.tr(
            ru: "Таймер сна ТВ",
            en: "TV Sleep Timer",
            fr: "Minuterie de veille TV",
            es: "Temporizador del TV",
            de: "TV-Sleep-Timer",
            ar: "مؤقت نوم التلفاز",
            zhHant: "電視睡眠定時器",
            ko: "TV 취침 예약",
            ja: "テレビ スリープタイマー"
        )
        content.body = AppLocaleManager.tr(
            ru: "Время истекло — откройте приложение, чтобы выключить ТВ",
            en: "Time is up — open the app to turn off the TV",
            fr: "Temps écoulé — ouvrez l'application pour éteindre la TV",
            es: "Tiempo agotado — abre la app para apagar el TV",
            de: "Zeit abgelaufen — App öffnen, um den TV auszuschalten",
            ar: "انتهى الوقت — افتح التطبيق لإيقاف تشغيل التلفاز",
            zhHant: "時間到 — 請開啟應用程式以關閉電視",
            ko: "시간이 종료되었습니다 — 앱을 열어 TV를 끄세요",
            ja: "時間になりました — アプリを開いてテレビをオフにしてください"
        )
        content.sound = .default

        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: TimeInterval(max(seconds, 1)), repeats: false)
        let request = UNNotificationRequest(identifier: Self.sleepTimerNotificationId, content: content, trigger: trigger)
        center.add(request)
    }

    private func cancelSleepTimerLocalNotification() {
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [Self.sleepTimerNotificationId])
    }

    private func restoreSleepTimerFromStore() {
        guard let persisted = pairingStore.getSleepTimer() else {
            sleepTimerTask?.cancel()
            sleepTimerTask = nil
            sleepTimerRemainingSec = nil
            sleepTimerIsNative = false
            return
        }
        let isNative = (persisted.mode == "TV_NATIVE")
        let remaining = Self.computeRemainingSeconds(endAtEpochMs: persisted.endAtEpochMs)
        if remaining <= 0 {
            pairingStore.clearSleepTimer()
            cancelSleepTimerLocalNotification()
            sleepTimerTask?.cancel()
            sleepTimerTask = nil
            sleepTimerRemainingSec = nil
            sleepTimerIsNative = false
            if !isNative {
                let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
                let overdueMs = nowMs - persisted.endAtEpochMs
                if overdueMs <= 10 * 60 * 1000 {
                    Task { [weak self] in
                        await self?.executeSleepPowerOff()
                    }
                }
            }
            return
        }
        sleepTimerIsNative = isNative
        sleepTimerRemainingSec = remaining
        runSleepTimerTicker(endAtEpochMs: persisted.endAtEpochMs, isNative: isNative)
    }

    private func executeSleepPowerOff() async {
        var bgTaskId = UIBackgroundTaskIdentifier.invalid
        bgTaskId = UIApplication.shared.beginBackgroundTask(withName: "TvSleepPowerOff") {
            if bgTaskId != .invalid {
                UIApplication.shared.endBackgroundTask(bgTaskId)
                bgTaskId = .invalid
            }
        }
        defer {
            if bgTaskId != .invalid {
                UIApplication.shared.endBackgroundTask(bgTaskId)
                bgTaskId = .invalid
            }
        }

        if lgWebOsController.currentState.status == .connected {
            _ = await lgWebOsController.turnOffAndConfirm()
        } else if let target = lastConnectedDevice ?? activeDevice ?? savedDevices.first {
            await lgWebOsController.connect(device: target)
            if lgWebOsController.currentState.status == .connected {
                _ = await lgWebOsController.turnOffAndConfirm()
            }
        }
    }

    func startSleepTimer(minutes: Int) {
        guard entitlement.hasProAccess else {
            openPaywall(showAllPlans: false)
            return
        }
        let clampedMinutes = max(minutes, 1)
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        let endAtEpochMs = nowMs + Int64(clampedMinutes) * 60_000
        let deviceId = currentDeviceKeyId()
        sleepTimerTask?.cancel()

        Task { [weak self] in
            guard let self else { return }
            let isConnected = self.tvState.status == .connected
            let nativeAccepted = isConnected
                ? await self.lgWebOsController.setNativeSleepTimer(minutes: clampedMinutes)
                : false
            let mode = nativeAccepted ? "TV_NATIVE" : "APP_BACKGROUND"
            self.pairingStore.saveSleepTimer(PersistedSleepTimer(
                endAtEpochMs: endAtEpochMs,
                deviceId: deviceId,
                mode: mode
            ))
            if nativeAccepted {
                self.cancelSleepTimerLocalNotification()
            } else {
                self.scheduleSleepTimerLocalNotification(seconds: clampedMinutes * 60)
            }
            self.sleepTimerIsNative = nativeAccepted
            self.sleepTimerRemainingSec = clampedMinutes * 60
            self.runSleepTimerTicker(endAtEpochMs: endAtEpochMs, isNative: nativeAccepted)

            if isConnected {
                await self.lgWebOsController.showToast(
                    nativeAccepted
                        ? AppLocaleManager.tr(
                            ru: "Таймер сна ТВ: выключение через \(clampedMinutes) мин",
                            en: "TV sleep timer: turns off in \(clampedMinutes)m",
                            fr: "Minuterie TV : extinction dans \(clampedMinutes) min",
                            es: "Temporizador del TV: se apaga en \(clampedMinutes) min",
                            de: "TV-Sleep-Timer: schaltet in \(clampedMinutes) Min. aus",
                            ar: "مؤقت نوم التلفاز: الإغلاق خلال \(clampedMinutes) د",
                            zhHant: "電視睡眠定時器：\(clampedMinutes) 分鐘後關機",
                            ko: "TV 취침 예약: \(clampedMinutes)분 후 꺼짐",
                            ja: "テレビ スリープタイマー：\(clampedMinutes) 分後にオフ"
                        )
                        : AppLocaleManager.tr(
                            ru: "Таймер сна: выключение через \(clampedMinutes) мин",
                            en: "Sleep timer: TV will turn off in \(clampedMinutes)m",
                            fr: "Minuterie de veille : extinction dans \(clampedMinutes) min",
                            es: "Temporizador: el TV se apagará en \(clampedMinutes) min",
                            de: "Sleep-Timer: TV schaltet in \(clampedMinutes) Min. aus",
                            ar: "مؤقت النوم: سيُغلق التلفاز خلال \(clampedMinutes) د",
                            zhHant: "睡眠定時器：電視將於 \(clampedMinutes) 分鐘後關機",
                            ko: "취침 예약: \(clampedMinutes)분 후 TV 꺼짐",
                            ja: "スリープタイマー：\(clampedMinutes) 分後にテレビがオフになります"
                        )
                )
            }
        }
    }

    private func runSleepTimerTicker(endAtEpochMs: Int64, isNative: Bool) {
        sleepTimerTask?.cancel()
        sleepTimerTask = Task { [weak self] in
            var oneMinuteWarningSent = false
            while !Task.isCancelled {
                guard let self else { return }
                let remaining = Self.computeRemainingSeconds(endAtEpochMs: endAtEpochMs)
                if remaining <= 0 {
                    self.pairingStore.clearSleepTimer()
                    self.cancelSleepTimerLocalNotification()
                    self.sleepTimerRemainingSec = nil
                    self.sleepTimerIsNative = false
                    if !isNative {
                        await self.executeSleepPowerOff()
                    }
                    break
                }
                self.sleepTimerRemainingSec = remaining
                if !isNative && remaining <= 60 && !oneMinuteWarningSent {
                    oneMinuteWarningSent = true
                    await self.lgWebOsController.showToast(
                        AppLocaleManager.tr(
                            ru: "ТВ выключится через 1 минуту",
                            en: "TV will turn off in 1 minute",
                            fr: "La TV s'éteindra dans 1 minute",
                            es: "El TV se apagará en 1 minuto",
                            de: "TV schaltet sich in 1 Minute aus",
                            ar: "سيُغلق التلفاز خلال دقيقة واحدة",
                            zhHant: "電視將於 1 分鐘後關機",
                            ko: "1분 후 TV가 꺼집니다",
                            ja: "1分後にテレビの電源が切れます"
                        )
                    )
                }
                try? await Task.sleep(nanoseconds: 1_000_000_000)
            }
        }
    }

    func cancelSleepTimer() {
        let wasNative = sleepTimerIsNative
        sleepTimerTask?.cancel()
        sleepTimerTask = nil
        sleepTimerRemainingSec = nil
        sleepTimerIsNative = false
        pairingStore.clearSleepTimer()
        cancelSleepTimerLocalNotification()
        if wasNative && tvState.status == .connected {
            Task { [weak self] in
                _ = await self?.lgWebOsController.setNativeSleepTimer(minutes: nil)
            }
        }
    }

    func launchScreenTest(pattern: ScreenTestPattern) {
        guard entitlement.hasProAccess else {
            openPaywall(showAllPlans: false)
            return
        }
        screenTestStatus = nil
        if activeScreenTestPattern != nil,
           screenTestBrowserSeen,
           tvState.foregroundAppId == "com.webos.app.browser" {
            screenTestServer.setPattern(pattern)
            activeScreenTestPattern = pattern
            return
        }
        Task { [weak self] in
            guard let self else { return }
            guard let url = await self.screenTestServer.startAndBuildUrl(pattern: pattern) else {
                self.screenTestStatus = AppLocaleManager.tr(
                    ru: "Не удалось определить локальный IP Wi-Fi для запуска теста",
                    en: "Could not resolve local Wi-Fi IP for screen test",
                    fr: "Impossible de déterminer l'IP Wi-Fi locale pour le test d'écran",
                    es: "No se pudo obtener la IP Wi-Fi local para la prueba de pantalla",
                    de: "Lokale WLAN-IP für Bildschirmtest konnte nicht ermittelt werden",
                    ar: "تعذر تحديد عنوان IP المحلي لشبكة Wi-Fi لبدء اختبار الشاشة",
                    zhHant: "無法取得本機 Wi-Fi IP 以啟動螢幕測試",
                    ko: "화면 테스트를 위한 로컬 Wi-Fi IP를 확인할 수 없습니다",
                    ja: "画面テスト用のローカル Wi-Fi IP を取得できませんでした"
                )
                return
            }
            self.activeScreenTestPattern = pattern
            self.screenTestBrowserSeen = (self.tvState.foregroundAppId == "com.webos.app.browser")
            self.lastAutoSwitchedAppId = "com.webos.app.browser"
            await self.lgWebOsController.openUrlInBrowser(url)
        }
    }

    func selectScreenTestPattern(_ pattern: ScreenTestPattern) {
        launchScreenTest(pattern: pattern)
    }

    func stepScreenTestPattern(delta: Int) {
        let current = activeScreenTestPattern ?? .deadPixelsRed
        let next = ScreenTestPattern.stepSolidFill(current: current, delta: delta)
        launchScreenTest(pattern: next)
    }

    func closeScreenTest() {
        activeScreenTestPattern = nil
        screenTestBrowserSeen = false
        screenTestStatus = nil
        screenTestServer.stop()
        LockScreenNowPlayingManager.shared.clear()
        utilitiesSheetVisible = false
        pendingSessionRestore = false
        lastAutoSwitchedAppId = "com.webos.app.home"
        setControlMode(.smartHub, persist: true, contextAppId: nil)
        Task { [weak self] in
            guard let self else { return }
            if self.tvState.pointerSupported {
                await self.lgWebOsController.sendKey(.exit)
            } else {
                await self.lgWebOsController.launchApp("com.webos.app.home")
            }
        }
    }
}
