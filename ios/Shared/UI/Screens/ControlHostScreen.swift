import SwiftUI

struct ControlHostScreen: View {
    @ObservedObject var vm: MainViewModel

    private var effectiveDevice: TvDevice? {
        vm.tvState.device ?? vm.activeDevice
    }

    private var effectiveTv: TvState {
        if vm.tvState.device == nil, let dev = effectiveDevice {
            var copy = vm.tvState
            copy.device = dev
            return copy
        }
        return vm.tvState
    }

    private var profile: AppProfile {
        AppProfileRegistry.resolve(effectiveTv.foregroundAppId)
    }

    private var activeTitle: String {
        if profile.category == .liveTV {
            let matched = effectiveTv.currentChannelId.flatMap { id in
                effectiveTv.channels.first(where: { $0.id == id })
            }
            let num = (effectiveTv.currentChannelNumber?.isEmpty == false ? effectiveTv.currentChannelNumber : matched?.number)?
                .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let name = (effectiveTv.currentChannelName?.isEmpty == false ? effectiveTv.currentChannelName : matched?.name)?
                .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            if !num.isEmpty && !name.isEmpty {
                return "№\(num) \(name)"
            }
            if !num.isEmpty {
                return "№\(num)"
            }
            if !name.isEmpty {
                return name
            }
        }
        return AppProfileRegistry.displayTitle(
            for: effectiveTv.foregroundAppId,
            tvTitle: effectiveTv.apps.first(where: { $0.id == effectiveTv.foregroundAppId })?.title
        )
    }

    private var isConnected: Bool {
        effectiveTv.status == .connected
    }

    private var isAwake: Bool {
        isConnected && effectiveTv.isPowerOn
    }

    private var hasActiveApp: Bool {
        guard isConnected, let fg = effectiveTv.foregroundAppId, !fg.isEmpty else { return false }
        return profile.category != .homeLauncher && profile.category != .liveTV
    }

    private var effectiveMode: ControlMode {
        isConnected ? vm.controlMode : .classicRemote
    }

    private var statusColor: Color {
        if isAwake { return RemoteTheme.success }
        if effectiveTv.status == .connecting || vm.isReconnecting || (isConnected && !effectiveTv.isPowerOn) {
            return RemoteTheme.warning
        }
        return RemoteTheme.error
    }

    private var sleepOrPowerHint: String? {
        guard effectiveTv.isPowerOrStandbyHint,
              let msg = effectiveTv.statusMessage,
              !msg.isEmpty else { return nil }
        return msg
    }

    private var hasErrorStatus: Bool {
        effectiveTv.status == .error && !(effectiveTv.statusMessage?.isEmpty ?? true)
    }

    private var subtitleText: String {
        if effectiveTv.status == .connecting || vm.isReconnecting {
            if let msg = effectiveTv.statusMessage, !msg.isEmpty { return msg }
            return Strings.statusConnecting
        }
        if !isConnected {
            if let hint = sleepOrPowerHint { return hint }
            if hasErrorStatus, let msg = effectiveTv.statusMessage { return msg }
            return Strings.statusOffWakeHint
        }
        if !effectiveTv.isPowerOn {
            if let msg = effectiveTv.statusMessage, !msg.isEmpty { return msg }
            return Strings.statusSleepWakeHint
        }
        if hasErrorStatus, let msg = effectiveTv.statusMessage { return msg }
        if let hint = sleepOrPowerHint { return hint }
        return Strings.statusNowApp(activeTitle)
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                headerBar
                if vm.entitlement.trialDaysRemaining > 0 {
                    TrialTopBanner(daysRemaining: vm.entitlement.trialDaysRemaining) {
                        vm.openPaywall(showAllPlans: true)
                    }
                }

                if isConnected {
                    SegmentedTabSwitch(
                        leftTitle: Strings.tabSmartHub,
                        rightTitle: Strings.tabRemote,
                        isLeftSelected: effectiveMode == .smartHub,
                        isRightSelected: effectiveMode == .classicRemote,
                        onSelectLeft: { vm.selectMode(.smartHub) },
                        onSelectRight: { vm.selectMode(.classicRemote) }
                    )
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                }

                if effectiveTv.tlsPinMismatchHost != nil,
                   let msg = effectiveTv.statusMessage,
                   !msg.isEmpty {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(msg)
                            .font(.caption)
                            .foregroundColor(RemoteTheme.error)
                        Button {
                            vm.trustNewCertificateAndReconnect()
                        } label: {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Доверять новому сертификату",
                                    en: "Trust new certificate",
                                    fr: "Faire confiance au nouveau certificat",
                                    es: "Confiar en el nuevo certificado",
                                    de: "Neuem Zertifikat vertrauen",
                                    ar: "الوثوق بالشهادة الجديدة",
                                    zhHant: "信任新憑證",
                                    ko: "새 인증서 신뢰",
                                    ja: "新しい証明書を信頼"
                                )
                            )
                            .font(.caption.weight(.semibold))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(RoundedRectangle(cornerRadius: 10).stroke(RemoteTheme.primary, lineWidth: 1))
                            .foregroundColor(RemoteTheme.primary)
                        }
                        .buttonStyle(.plain)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.error.opacity(0.14)))
                    .padding(.horizontal, 16)
                    .padding(.vertical, 4)
                }

                if isConnected && !vm.wolGuideDismissed && effectiveTv.wakeOnWifiEnabled != true {
                    let isExplicitlyDisabled = (effectiveTv.wakeOnWifiEnabled == false)
                    VStack(alignment: .leading, spacing: 6) {
                        HStack(spacing: 6) {
                            Image(systemName: "power.circle.fill")
                                .foregroundColor(isExplicitlyDisabled ? RemoteTheme.warning : RemoteTheme.primary)
                            Text(
                                isExplicitlyDisabled
                                    ? AppLocaleManager.tr(
                                        ru: "На ТВ выключен Wake-on-LAN",
                                        en: "Wake-on-LAN is off on your TV",
                                        fr: "Wake-on-LAN est désactivé sur la TV",
                                        es: "Wake-on-LAN está desactivado en tu TV",
                                        de: "Wake-on-LAN ist auf dem TV deaktiviert",
                                        ar: "ميزة Wake-on-LAN متوقفة على التلفاز",
                                        zhHant: "電視上的 Wake-on-LAN 已關閉",
                                        ko: "TV에서 Wake-on-LAN이 꺼져 있습니다",
                                        ja: "テレビの Wake-on-LAN がオフになっています"
                                    )
                                    : AppLocaleManager.tr(
                                        ru: "Включение ТВ по Wi-Fi (Wake-on-LAN)",
                                        en: "Turn on TV via Wi-Fi (Wake-on-LAN)",
                                        fr: "Allumer la TV via Wi-Fi (Wake-on-LAN)",
                                        es: "Encender TV por Wi-Fi (Wake-on-LAN)",
                                        de: "TV über WLAN einschalten (Wake-on-LAN)",
                                        ar: "تشغيل التلفاز عبر Wi-Fi (Wake-on-LAN)",
                                        zhHant: "透過 Wi-Fi 開啟電視 (Wake-on-LAN)",
                                        ko: "Wi-Fi로 TV 켜기 (Wake-on-LAN)",
                                        ja: "Wi-Fi でテレビを起動 (Wake-on-LAN)"
                                    )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                        }

                        Text(
                            AppLocaleManager.tr(
                                ru: "Чтобы включать выключенный ТВ с телефона: Настройки → Все настройки → Общие → Внешние устройства → Включение ТВ с мобильного → Включить через Wi-Fi.",
                                en: "To turn on the TV from your phone: Settings → All Settings → General → External Devices → TV On With Mobile → Turn On via Wi-Fi.",
                                fr: "Pour allumer la TV depuis votre téléphone : Paramètres → Tous les paramètres → Général → Appareils externes → Allumage TV via mobile → Activer via Wi-Fi.",
                                es: "Para encender el TV desde tu teléfono: Ajustes → Todos los ajustes → General → Dispositivos externos → Encender TV con móvil → Activar mediante Wi-Fi.",
                                de: "Um den TV vom Smartphone einzuschalten: Einstellungen → Alle Einstellungen → Allgemein → Externe Geräte → TV über Mobilgerät einschalten → Über WLAN einschalten.",
                                ar: "لتشغيل التلفاز من هاتفك: الإعدادات ← جميع الإعدادات ← عام ← الأجهزة الخارجية ← تشغيل التلفاز عبر الهاتف ← التشغيل عبر Wi-Fi.",
                                zhHant: "從手機開啟電視：設定 → 所有設定 → 一般 → 外部裝置 → 以行動裝置開啟電視 → 透過 Wi-Fi 開啟。",
                                ko: "휴대폰으로 TV 켜기: 설정 → 전체 설정 → 일반 → 외부 기기 → 모바일로 TV 켜기 → Wi-Fi로 켜기.",
                                ja: "スマホからテレビを起動するには：設定 → すべての設定 → 一般 → 外部機器 → モバイルでTVを起動 → Wi-Fi経由でオン。"
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        HStack {
                            Button {
                                vm.openTvSettings()
                            } label: {
                                Text(
                                    AppLocaleManager.tr(
                                        ru: "Настройки ТВ",
                                        en: "TV Settings",
                                        fr: "Paramètres TV",
                                        es: "Ajustes del TV",
                                        de: "TV-Einstellungen",
                                        ar: "إعدادات التلفاز",
                                        zhHant: "電視設定",
                                        ko: "TV 설정",
                                        ja: "テレビ設定"
                                    )
                                )
                                .font(.caption.weight(.semibold))
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(Capsule().stroke(RemoteTheme.outline, lineWidth: 1))
                                .foregroundColor(RemoteTheme.onSurface)
                            }
                            .buttonStyle(.plain)

                            Spacer()

                            Button {
                                vm.dismissWolGuide()
                            } label: {
                                Text(
                                    AppLocaleManager.tr(
                                        ru: "Понятно",
                                        en: "Got it",
                                        fr: "Compris",
                                        es: "Entendido",
                                        de: "Verstanden",
                                        ar: "حسناً",
                                        zhHant: "了解",
                                        ko: "확인",
                                        ja: "了解"
                                    )
                                )
                                .font(.caption.weight(.semibold))
                                .foregroundColor(RemoteTheme.primary)
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(12)
                    .background(
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .fill(isExplicitlyDisabled ? RemoteTheme.warning.opacity(0.15) : RemoteTheme.secondaryContainer.opacity(0.55))
                    )
                    .padding(.horizontal, 16)
                    .padding(.vertical, 4)
                }

                Group {
                    switch effectiveMode {
                    case .smartHub:
                        SmartHubModeView(
                            tvState: effectiveTv,
                            onLaunchApp: { vm.launchApp($0) },
                            onSwitchInput: { vm.switchInput($0) },
                            onOpenChannel: { vm.openChannel($0) },
                            onOpenActiveApp: { vm.openActiveAppControls() },
                            onOpenUtilities: { vm.setUtilitiesSheetVisible(true) }
                        )
                    case .appContext:
                        AppContextModeView(
                            tvState: effectiveTv,
                            isPlaying: vm.isMediaPlaying,
                            isPaused: vm.isMediaPaused,
                            nowPlayingTitle: vm.nowPlayingTitle,
                            nowPlayingSubtitle: vm.nowPlayingSubtitle,
                            youtubeNeedsTvCode: vm.youtubeQueue.needsTvCode,
                            touchpadSensitivity: vm.touchpadSensitivity,
                            onSendKey: { vm.sendKey($0) },
                            onTogglePlayPause: { vm.toggleMediaPlayPause() },
                            onNextVideo: { vm.nextVideo() },
                            onAppContextOk: { vm.onAppContextOk() },
                            onSendText: { vm.sendText($0) },
                            onOpenYouTubeSearch: { vm.openYouTubeSearch() },
                            onOpenYouTubeQueue: { vm.openYouTubeQueue() },
                            onOpenChannel: { vm.openChannel($0) },
                            onMovePointer: { dx, dy in vm.movePointer(dx: dx, dy: dy) },
                            onClickPointer: { vm.clickPointer() },
                            onScrollPointer: { dx, dy in vm.scrollPointer(dx: dx, dy: dy) }
                        )
                    case .classicRemote:
                        ClassicRemoteModeView(
                            tvState: effectiveTv,
                            mediaPlaybackState: vm.mediaPlaybackState,
                            touchpadSensitivity: vm.touchpadSensitivity,
                            onSendKey: { vm.sendKey($0) },
                            onTogglePlayPause: { vm.toggleMediaPlayPause() },
                            onSwitchInput: { vm.switchInput($0) },
                            onLaunchApp: { vm.launchApp($0) },
                            onOpenSmartHub: { vm.openSmartHub() },
                            onVoiceInput: { vm.startVoiceInput(origin: .general) },
                            onMovePointer: { dx, dy in vm.movePointer(dx: dx, dy: dy) },
                            onClickPointer: { vm.clickPointer() },
                            onScrollPointer: { dx, dy in vm.scrollPointer(dx: dx, dy: dy) }
                        )
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                if effectiveMode != .classicRemote {
                    CompactVolumeDockView(
                        volume: effectiveTv.volume,
                        isMuted: effectiveTv.isMuted,
                        showAudioOutputSwitch: effectiveDevice?.platform == .lgWebOS && isConnected,
                        currentSoundOutput: effectiveTv.soundOutput,
                        personalSoundOutput: vm.personalSoundOutput,
                        audioPresets: vm.audioPresets,
                        onVolumeDown: { vm.sendKey(.volumeDown) },
                        onVolumeUp: { vm.sendKey(.volumeUp) },
                        onToggleMute: { vm.setMute(!effectiveTv.isMuted) },
                        onToggleSoundOutput: { vm.toggleSoundOutput() },
                        onOpenSoundOutputConfig: { vm.setSoundOutputDialogVisible(true) }
                    )
                }
            }
            .background(RemoteTheme.background)
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if vm.entitlement.showAds {
                    AdBannerView()
                }
            }
            .toolbar(.hidden, for: .navigationBar)
        }
        .sheet(
            item: $vm.activeSheet,
            onDismiss: { vm.handleActiveSheetDismissed() }
        ) { sheet in
            switch sheet {
            case .keyboard:
                KeyboardInputSheet(
                    inputMode: vm.searchInputMode,
                    onSendText: { vm.sendText($0) },
                    onDeleteChar: { vm.deleteCharacters() },
                    onVoiceInput: { vm.startVoiceInput(origin: .keyboard) },
                    onToggleInputMode: { vm.toggleSearchInputMode() },
                    onDismiss: { vm.dismissControlSheet(.keyboard) }
                )
            case .youtubeSearch:
                YouTubeSearchSheet(
                    state: vm.youtubeSearch,
                    inputMode: vm.searchInputMode,
                    onSearch: { vm.searchYouTube($0) },
                    onVoiceInput: { vm.startVoiceInput(origin: .youtubeSearch) },
                    onToggleInputMode: { vm.toggleSearchInputMode() },
                    onPlayVideo: { vm.playYouTubeVideo($0) },
                    onEnqueueVideo: { video, playNext in vm.enqueueYouTubeVideo(video, playNext: playNext) },
                    onDismiss: { vm.closeYouTubeSearch() }
                )
            case .youtubeQueue:
                YouTubeQueueSheet(
                    state: vm.youtubeQueue,
                    onPlayVideo: { vm.playYouTubeQueueItem($0) },
                    onMoveItem: { fromIdx, toIdx in vm.moveYouTubeQueueItem(fromIndex: fromIdx, toIndex: toIdx) },
                    onMoveItemNext: { videoId in vm.moveYouTubeQueueItemNext(videoId: videoId) },
                    onRemoveItem: { videoId in vm.removeYouTubeQueueItem(videoId: videoId) },
                    onRefresh: { vm.refreshYouTubeQueue() },
                    onOpenSearch: { vm.openSearchFromQueue() },
                    onPairWithTvCode: { vm.pairYouTubeWithTvCode($0) },
                    onDismiss: { vm.closeYouTubeQueue() }
                )
            case .soundOutput:
                AudioOutputConfigSheet(
                    currentSoundOutput: effectiveTv.soundOutput,
                    presets: vm.audioPresets,
                    onActivateOutput: { vm.activateSoundOutput($0) },
                    onAddPreset: { vm.addAudioPreset(template: $0) },
                    onUpdatePreset: { id, name, icon, outputId in
                        vm.updateAudioPreset(id: id, name: name, icon: icon, outputId: outputId)
                    },
                    onDeletePreset: { vm.deleteAudioPreset(id: $0) },
                    onDismiss: { vm.setSoundOutputDialogVisible(false) }
                )
            case .voice:
                VoiceInputSheet(
                    onResult: { vm.onVoiceResult($0) },
                    onFallbackKeyboard: { vm.switchVoiceToKeyboardFallback() },
                    onDismiss: { vm.dismissControlSheet(.voice) }
                )
            }
        }
    }

    private var headerBar: some View {
        HStack(alignment: .center, spacing: 10) {
            Button {
                if !isConnected && effectiveTv.status != .connecting && !vm.isReconnecting {
                    if let dev = effectiveDevice {
                        vm.connect(dev)
                    }
                } else if hasActiveApp && effectiveMode != .appContext {
                    vm.openActiveAppControls()
                }
            } label: {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(statusColor)
                            .frame(width: 8, height: 8)
                        Text(effectiveDevice?.name ?? "Smart TV")
                            .font(.headline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onBackground)
                            .lineLimit(1)
                    }
                    Text(subtitleText)
                        .font(.caption)
                        .foregroundColor((hasErrorStatus || (!isConnected && sleepOrPowerHint != nil)) ? RemoteTheme.error : RemoteTheme.onSurfaceVariant)
                        .lineLimit(2)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .buttonStyle(.plain)

            HStack(spacing: 8) {
                if let remaining = vm.sleepTimerRemainingSec {
                    let mins = max((remaining + 59) / 60, 1)
                    Button {
                        vm.setUtilitiesSheetVisible(true)
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: "timer")
                                .font(.system(size: 12))
                            Text(
                                AppLocaleManager.tr(
                                    ru: "\(mins) мин",
                                    en: "\(mins)m",
                                    fr: "\(mins) min",
                                    es: "\(mins) min",
                                    de: "\(mins) Min.",
                                    ar: "\(mins) د",
                                    zhHant: "\(mins) 分",
                                    ko: "\(mins)분",
                                    ja: "\(mins)分"
                                )
                            )
                            .font(.caption.weight(.bold))
                        }
                        .foregroundColor(RemoteTheme.onPrimaryContainer)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 6)
                        .background(Capsule().fill(RemoteTheme.primaryContainer))
                    }
                    .buttonStyle(.plain)
                }

                Button {
                    vm.setSupportSheetVisible(true)
                } label: {
                    Image(systemName: "info.circle")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(width: 36, height: 36)
                        .background(Circle().fill(RemoteTheme.surfaceVariant))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdServiceInfo)

                Button {
                    vm.disconnect()
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(width: 36, height: 36)
                        .background(Circle().fill(RemoteTheme.surfaceVariant))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdDevicesList)
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
        .padding(.bottom, 6)
    }
}

struct SegmentedTabSwitch: View {
    let leftTitle: String
    let rightTitle: String
    let isLeftSelected: Bool
    let isRightSelected: Bool
    let onSelectLeft: () -> Void
    let onSelectRight: () -> Void

    private let borderColor = Color(hex: 0x475569)

    var body: some View {
        HStack(spacing: 0) {
            ControlModeTabButton(title: leftTitle, isSelected: isLeftSelected) {
                Haptics.tap()
                onSelectLeft()
            }

            Rectangle()
                .fill(borderColor)
                .frame(width: 1)

            ControlModeTabButton(title: rightTitle, isSelected: isRightSelected) {
                Haptics.tap()
                onSelectRight()
            }
        }
        .frame(height: 40)
        .background(RemoteTheme.background)
        .clipShape(Capsule())
        .overlay(
            Capsule()
                .stroke(borderColor, lineWidth: 1)
        )
    }
}

private struct ControlModeTabButton: View {
    let title: String
    let isSelected: Bool
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            HStack(spacing: 6) {
                if isSelected {
                    Image(systemName: "checkmark")
                        .font(.system(size: 12, weight: .bold))
                }
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
            .foregroundColor(isSelected ? RemoteTheme.onSecondaryContainer : RemoteTheme.onSurface)
            .background(isSelected ? RemoteTheme.secondaryContainer : Color.clear)
        }
        .buttonStyle(.plain)
    }
}

private struct CompactVolumeDockView: View {
    let volume: Int
    let isMuted: Bool
    let showAudioOutputSwitch: Bool
    let currentSoundOutput: String?
    let personalSoundOutput: String
    var audioPresets: [AudioOutputPreset] = AudioPresetLogic.defaultPresets()
    let onVolumeDown: () -> Void
    let onVolumeUp: () -> Void
    let onToggleMute: () -> Void
    let onToggleSoundOutput: () -> Void
    let onOpenSoundOutputConfig: () -> Void

    private var isPersonalActive: Bool {
        currentSoundOutput == personalSoundOutput
    }

    var body: some View {
        HStack(spacing: showAudioOutputSwitch ? 10 : 12) {
            RepeatableTonalButton(
                containerColor: RemoteTheme.surface,
                cornerRadius: 16,
                onTrigger: onVolumeDown
            ) {
                HStack(spacing: 6) {
                    Image(systemName: "speaker.wave.1.fill")
                        .font(.system(size: 16))
                    Text("−")
                        .font(.title3.weight(.bold))
                }
            }
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .accessibilityLabel(Strings.cdVolumeDown)

            Button {
                Haptics.tap()
                onToggleMute()
            } label: {
                HStack(spacing: 6) {
                    Image(systemName: "speaker.slash.fill")
                        .font(.system(size: 16))
                        .foregroundColor(isMuted ? RemoteTheme.error : RemoteTheme.onSurfaceVariant)
                    if !isMuted {
                        Text("\(volume)")
                            .font(.subheadline.weight(.bold))
                            .foregroundColor(RemoteTheme.onSurface)
                    }
                }
                .frame(maxWidth: .infinity)
                .frame(height: 50)
                .background(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(isMuted ? RemoteTheme.error.opacity(0.22) : RemoteTheme.surface)
                )
            }
            .buttonStyle(.plain)
            .frame(maxWidth: .infinity)
            .accessibilityLabel(Strings.cdMute)

            RepeatableTonalButton(
                containerColor: RemoteTheme.surface,
                cornerRadius: 16,
                onTrigger: onVolumeUp
            ) {
                HStack(spacing: 6) {
                    Text("+")
                        .font(.title3.weight(.bold))
                    Image(systemName: "speaker.wave.3.fill")
                        .font(.system(size: 16))
                }
            }
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .accessibilityLabel(Strings.cdVolumeUp)

            if showAudioOutputSwitch {
                let pair = AudioPresetLogic.activeAndNextPreset(presets: audioPresets, currentSoundOutput: currentSoundOutput)
                let isAltActive = (pair?.activeIndex ?? 0) > 0 || (audioPresets.isEmpty && isPersonalActive)
                let primaryIcon = pair?.active.icon ?? .tv
                let secondaryIcon = pair?.next.icon ?? .headphones
                let primaryPreset = pair?.active
                let secondaryPreset = pair?.next
                let primaryShowBt = primaryPreset.map {
                    AudioPresetLogic.shouldShowBluetoothBadge(preset: $0, currentSoundOutput: currentSoundOutput, isActivePreset: true)
                } ?? false
                let secondaryShowBt = secondaryPreset.map {
                    AudioPresetLogic.shouldShowBluetoothBadge(preset: $0, currentSoundOutput: currentSoundOutput, isActivePreset: false)
                } ?? false
                let primaryTint = isAltActive ? RemoteTheme.onPrimaryContainer : RemoteTheme.primary
                let secondaryTint = isAltActive
                    ? RemoteTheme.onPrimaryContainer.opacity(0.68)
                    : RemoteTheme.onSurfaceVariant.opacity(0.72)
                let slashColor = isAltActive
                    ? RemoteTheme.onPrimaryContainer.opacity(0.42)
                    : RemoteTheme.onSurfaceVariant.opacity(0.45)

                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(isAltActive ? RemoteTheme.primaryContainer : RemoteTheme.surface)
                    .frame(width: 54, height: 50)
                    .overlay(
                        AudioPresetDualIconView(
                            primaryIcon: primaryIcon,
                            secondaryIcon: secondaryIcon,
                            primaryShowBluetooth: primaryShowBt,
                            secondaryShowBluetooth: secondaryShowBt,
                            primaryTint: primaryTint,
                            secondaryTint: secondaryTint,
                            slashColor: slashColor
                        )
                    )
                    .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    .onTapGesture {
                        Haptics.tap()
                        onToggleSoundOutput()
                    }
                    .onLongPressGesture(minimumDuration: 0.45) {
                        Haptics.longPress()
                        onOpenSoundOutputConfig()
                    }
                    .accessibilityLabel(isPersonalActive ? Strings.cdSwitchToSpeakers : Strings.cdSwitchToHeadphones)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(
            RemoteTheme.surfaceVariant
                .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                .ignoresSafeArea(edges: .bottom)
        )
    }
}

private struct AudioPresetIconView: View {
    let icon: AudioPresetIcon
    let size: CGFloat
    let color: Color
    var showBluetoothBadge: Bool = false

    var body: some View {
        switch icon {
        case .tv:
            Image(systemName: "tv")
                .font(.system(size: size, weight: .semibold))
                .foregroundColor(color)
        case .headphones:
            if showBluetoothBadge {
                ZStack(alignment: .bottomTrailing) {
                    Image(systemName: "headphones")
                        .font(.system(size: size * 0.94, weight: .semibold))
                        .foregroundColor(color)
                        .offset(x: -size * 0.08, y: -size * 0.04)
                    Path { path in
                        let w = size * 0.36
                        let h = size * 0.56
                        path.move(to: CGPoint(x: 0, y: h * 0.25))
                        path.addLine(to: CGPoint(x: w, y: h * 0.75))
                        path.addLine(to: CGPoint(x: w * 0.5, y: h))
                        path.addLine(to: CGPoint(x: w * 0.5, y: 0))
                        path.addLine(to: CGPoint(x: w, y: h * 0.25))
                        path.addLine(to: CGPoint(x: 0, y: h * 0.75))
                    }
                    .stroke(color, style: StrokeStyle(lineWidth: max(1.1, size * 0.085), lineCap: .round, lineJoin: .round))
                    .frame(width: size * 0.36, height: size * 0.56)
                    .offset(x: size * 0.14, y: size * 0.10)
                }
                .frame(width: size * 1.15, height: size)
            } else {
                Image(systemName: "headphones")
                    .font(.system(size: size, weight: .semibold))
                    .foregroundColor(color)
            }
        case .soundbar:
            // Custom vector: TV screen outline + horizontal soundbar underneath
            VStack(spacing: max(1.5, size * 0.10)) {
                RoundedRectangle(cornerRadius: max(1.5, size * 0.12), style: .continuous)
                    .stroke(color, lineWidth: max(1.3, size * 0.095))
                    .frame(width: size * 1.05, height: size * 0.62)
                Capsule()
                    .fill(color)
                    .frame(width: size * 1.05, height: max(2.0, size * 0.18))
            }
            .frame(width: size * 1.15, height: size)
        case .homeTheater:
            Image(systemName: "film.fill")
                .font(.system(size: size, weight: .semibold))
                .foregroundColor(color)
        case .speaker:
            Image(systemName: "hifispeaker.fill")
                .font(.system(size: size, weight: .semibold))
                .foregroundColor(color)
        case .custom:
            Image(systemName: "cable.connector")
                .font(.system(size: size, weight: .semibold))
                .foregroundColor(color)
        }
    }
}

private struct AudioPresetDualIconView: View {
    let primaryIcon: AudioPresetIcon
    let secondaryIcon: AudioPresetIcon
    var primaryShowBluetooth: Bool = false
    var secondaryShowBluetooth: Bool = false
    let primaryTint: Color
    let secondaryTint: Color
    let slashColor: Color

    var body: some View {
        GeometryReader { geo in
            ZStack {
                AudioPresetIconView(icon: primaryIcon, size: 15, color: primaryTint, showBluetoothBadge: primaryShowBluetooth)
                    .position(x: geo.size.width * 0.30, y: geo.size.height * 0.32)

                Path { path in
                    path.move(to: CGPoint(x: geo.size.width * 0.64, y: geo.size.height * 0.30))
                    path.addLine(to: CGPoint(x: geo.size.width * 0.36, y: geo.size.height * 0.72))
                }
                .stroke(slashColor, style: StrokeStyle(lineWidth: 1.6, lineCap: .round))

                AudioPresetIconView(icon: secondaryIcon, size: 10.5, color: secondaryTint, showBluetoothBadge: secondaryShowBluetooth)
                    .position(x: geo.size.width * 0.72, y: geo.size.height * 0.72)
            }
        }
    }
}

private struct AudioOutputConfigSheet: View {
    let currentSoundOutput: String?
    let presets: [AudioOutputPreset]
    let onActivateOutput: (String) -> Void
    let onAddPreset: (AudioPresetTemplate) -> String
    let onUpdatePreset: (String, String?, AudioPresetIcon?, String?) -> Void
    let onDeletePreset: (String) -> Void
    let onDismiss: () -> Void

    @State private var selectedPresetId: String = ""

    private var safePresets: [AudioOutputPreset] {
        presets.isEmpty ? AudioPresetLogic.defaultPresets() : presets
    }

    private var selectedPreset: AudioOutputPreset {
        safePresets.first(where: { $0.id == selectedPresetId }) ?? safePresets[0]
    }

    private var options: [AudioOutputOption] {
        WebOsAudioOutputs.optionsIncluding(currentSoundOutput)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    // Scrollable tabs + Add menu
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 6) {
                            ForEach(safePresets) { preset in
                                let isSelected = (preset.id == selectedPreset.id)
                                let isLive = (preset.outputId == currentSoundOutput)
                                Button {
                                    selectedPresetId = preset.id
                                } label: {
                                    HStack(spacing: 6) {
                                        AudioPresetIconView(
                                            icon: preset.icon,
                                            size: 15,
                                            color: isSelected ? RemoteTheme.onPrimaryContainer : RemoteTheme.onSurfaceVariant,
                                            showBluetoothBadge: AudioPresetLogic.shouldShowBluetoothBadge(
                                                preset: preset,
                                                currentSoundOutput: currentSoundOutput,
                                                isActivePreset: isLive
                                            )
                                        )
                                        Text(preset.name)
                                            .font(.subheadline.weight(.medium))
                                            .foregroundColor(isSelected ? RemoteTheme.onPrimaryContainer : RemoteTheme.onSurfaceVariant)
                                            .lineLimit(1)
                                        if isLive {
                                            Circle()
                                                .fill(RemoteTheme.success)
                                                .frame(width: 7, height: 7)
                                        }
                                    }
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 8)
                                    .background(
                                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                                            .fill(isSelected ? RemoteTheme.primaryContainer : RemoteTheme.surfaceVariant)
                                    )
                                }
                                .buttonStyle(.plain)
                            }

                            Menu {
                                ForEach(AudioPresetTemplate.allCases) { template in
                                    Button {
                                        let newId = onAddPreset(template)
                                        selectedPresetId = newId
                                    } label: {
                                        Text(template.defaultName)
                                    }
                                }
                            } label: {
                                Image(systemName: "plus")
                                    .font(.system(size: 15, weight: .semibold))
                                    .foregroundColor(RemoteTheme.onSurface)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 9)
                                    .background(
                                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                                            .fill(RemoteTheme.surfaceVariant)
                                    )
                            }
                        }
                    }

                    // Editable name + delete
                    HStack(spacing: 8) {
                        TextField(
                            AppLocaleManager.tr(
                                ru: "Название вкладки",
                                en: "Tab name",
                                fr: "Nom de l'onglet",
                                es: "Nombre de pestaña",
                                de: "Tab-Name",
                                ar: "اسم التبويب",
                                zhHant: "分頁名稱",
                                ko: "탭 이름",
                                ja: "タブ名"
                            ),
                            text: Binding(
                                get: { selectedPreset.name },
                                set: { onUpdatePreset(selectedPreset.id, $0, nil, nil) }
                            )
                        )
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.surfaceVariant))
                        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))

                        if safePresets.count > AudioPresetLogic.minPresets {
                            Button(role: .destructive) {
                                let nextId = safePresets.first(where: { $0.id != selectedPreset.id })?.id ?? ""
                                onDeletePreset(selectedPreset.id)
                                selectedPresetId = nextId
                            } label: {
                                Image(systemName: "trash")
                                    .font(.system(size: 16))
                                    .foregroundColor(RemoteTheme.error)
                                    .frame(width: 40, height: 40)
                                    .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.surfaceVariant))
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    // Icon picker
                    HStack(spacing: 8) {
                        ForEach(AudioPresetIcon.allCases, id: \.self) { iconOption in
                            let isIconSelected = (selectedPreset.icon == iconOption)
                            Button {
                                onUpdatePreset(selectedPreset.id, nil, iconOption, nil)
                            } label: {
                                AudioPresetIconView(
                                    icon: iconOption,
                                    size: 17,
                                    color: isIconSelected ? RemoteTheme.onPrimaryContainer : RemoteTheme.onSurfaceVariant
                                )
                                .frame(width: 40, height: 40)
                                .background(
                                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                                        .fill(isIconSelected ? RemoteTheme.primaryContainer : RemoteTheme.surfaceVariant)
                                )
                                .overlay(
                                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                                        .stroke(isIconSelected ? RemoteTheme.primary : Color.clear, lineWidth: 1.5)
                                )
                            }
                            .buttonStyle(.plain)
                        }
                        Spacer()
                    }

                    if selectedPreset.outputId != currentSoundOutput {
                        Button {
                            onActivateOutput(selectedPreset.outputId)
                        } label: {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Включить «\(selectedPreset.name)» на ТВ",
                                    en: "Activate \"\(selectedPreset.name)\" on TV",
                                    fr: "Activer « \(selectedPreset.name) » sur la TV",
                                    es: "Activar \"\(selectedPreset.name)\" en el TV",
                                    de: "„\(selectedPreset.name)“ auf TV aktivieren",
                                    ar: "تفعيل \"\(selectedPreset.name)\" على التلفاز",
                                    zhHant: "在電視上啟用「\(selectedPreset.name)」",
                                    ko: "TV에서 '\(selectedPreset.name)' 활성화",
                                    ja: "テレビで「\(selectedPreset.name)」を有効化"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))
                            .foregroundColor(RemoteTheme.onSurface)
                        }
                        .buttonStyle(.plain)
                    }

                    VStack(spacing: 6) {
                        ForEach(options) { option in
                            let isSelected = (option.id == selectedPreset.outputId)
                            let isLive = (option.id == currentSoundOutput)
                            let otherPreset = safePresets.first(where: {
                                $0.id != selectedPreset.id && $0.outputId == option.id
                            })

                            Button {
                                onUpdatePreset(selectedPreset.id, nil, nil, option.id)
                            } label: {
                                HStack(spacing: 10) {
                                    Image(systemName: isSelected ? "largecircle.fill.circle" : "circle")
                                        .foregroundColor(isSelected ? RemoteTheme.primary : RemoteTheme.onSurfaceVariant)

                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(option.label)
                                            .font(.subheadline.weight(isSelected ? .semibold : .regular))
                                            .foregroundColor(RemoteTheme.onSurface)
                                        if let otherPreset {
                                            Text(Strings.audioOtherRoleHint(otherPreset.name))
                                                .font(.caption2)
                                                .foregroundColor(RemoteTheme.onSurfaceVariant)
                                        }
                                    }

                                    Spacer()

                                    if isLive {
                                        Text(Strings.audioNowBadge)
                                            .font(.caption2.weight(.semibold))
                                            .foregroundColor(RemoteTheme.successText)
                                            .padding(.horizontal, 6)
                                            .padding(.vertical, 2)
                                            .background(RoundedRectangle(cornerRadius: 8).fill(RemoteTheme.success.opacity(0.2)))
                                    }
                                }
                                .padding(.horizontal, 10)
                                .padding(.vertical, 10)
                                .background(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .fill(isSelected ? RemoteTheme.secondaryContainer.opacity(0.7) : Color.clear)
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                .padding(16)
            }
            .background(RemoteTheme.background)
            .navigationTitle(Strings.audioConfigTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(Strings.actionDone, action: onDismiss)
                }
            }
            .onAppear {
                if selectedPresetId.isEmpty {
                    selectedPresetId = safePresets.first(where: { $0.outputId == currentSoundOutput })?.id
                        ?? safePresets[0].id
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

private struct KeyboardInputSheet: View {
    let inputMode: SearchInputMode
    let onSendText: (String) -> Void
    let onDeleteChar: () -> Void
    let onVoiceInput: () -> Void
    let onToggleInputMode: () -> Void
    let onDismiss: () -> Void

    @State private var text = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        NavigationStack {
            VStack(spacing: 14) {
                HStack(spacing: 8) {
                    TextField(Strings.keyboardDialogPlaceholder, text: $text)
                        .focused($isFocused)
                        .submitLabel(.send)
                        .onSubmit {
                            if !text.isEmpty { onSendText(text) }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 12).fill(RemoteTheme.surfaceVariant))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(RemoteTheme.outline, lineWidth: 1))

                    DualInputModeButton(
                        activeMode: inputMode,
                        onShortPress: {
                            if inputMode == .voice {
                                onVoiceInput()
                            } else {
                                isFocused = true
                            }
                        },
                        onLongPressSwitch: { nextMode in
                            onToggleInputMode()
                            if nextMode == .voice {
                                onVoiceInput()
                            } else {
                                isFocused = true
                            }
                        }
                    )
                }

                HStack {
                    Spacer()
                    Button(action: onDeleteChar) {
                        HStack(spacing: 6) {
                            Image(systemName: "delete.left")
                            Text(Strings.keyboardDeleteCharTv)
                        }
                        .font(.subheadline)
                        .foregroundColor(RemoteTheme.primary)
                    }
                }

                Button {
                    onSendText(text)
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "paperplane.fill")
                        Text(Strings.actionSend)
                            .fontWeight(.semibold)
                    }
                    .frame(maxWidth: .infinity)
                    .frame(height: 46)
                    .background(RoundedRectangle(cornerRadius: 12).fill(text.isEmpty ? RemoteTheme.surfaceVariant : RemoteTheme.primary))
                    .foregroundColor(text.isEmpty ? RemoteTheme.onSurfaceVariant : RemoteTheme.onPrimary)
                }
                .buttonStyle(.plain)
                .disabled(text.isEmpty)

                Spacer()
            }
            .padding(16)
            .background(RemoteTheme.background)
            .navigationTitle(Strings.keyboardDialogTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(Strings.actionClose, action: onDismiss)
                }
            }
        }
        .preferredColorScheme(.dark)
        .onAppear {
            if inputMode == .keyboard {
                isFocused = true
            }
        }
    }
}
