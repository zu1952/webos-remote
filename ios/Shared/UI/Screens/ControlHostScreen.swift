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
                                    kk: "Жаңа сертификатқа сену",
                                    ky: "Жаңы сертификатка ишенүү",
                                    uz: "Yangi sertifikatga işoniş"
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
                                        kk: "ТД-да Wake-on-LAN өшірулі",
                                        ky: "ТВда Wake-on-LAN өчүк",
                                        uz: "TVda Wake-on-LAN öçiq"
                                    )
                                    : AppLocaleManager.tr(
                                        ru: "Включение ТВ по Wi-Fi (Wake-on-LAN)",
                                        en: "Turn on TV via Wi-Fi (Wake-on-LAN)",
                                        kk: "ТД-ны Wi-Fi арқылы қосу (Wake-on-LAN)",
                                        ky: "ТВны Wi-Fi аркылуу күйгүзүү (Wake-on-LAN)",
                                        uz: "TVni Wi-Fi orqali yoqiş (Wake-on-LAN)"
                                    )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                        }

                        Text(
                            AppLocaleManager.tr(
                                ru: "Чтобы включать выключенный ТВ с телефона: Настройки → Все настройки → Общие → Внешние устройства → Включение ТВ с мобильного → Включить через Wi-Fi.",
                                en: "To turn on the TV from your phone: Settings → All Settings → General → External Devices → TV On With Mobile → Turn On via Wi-Fi.",
                                kk: "Өшірулі ТД-ны телефоннан қосу үшін: Баптаулар → Барлық баптаулар → Жалпы → Сыртқы құрылғылар → Мобильді құрылғыдан қосу → Wi-Fi арқылы қосу.",
                                ky: "Өчүк ТВны телефондон күйгүзүү үчүн: Жөндөөлөр → Бардык жөндөөлөр → Жалпы → Тышкы түзмөктөр → Мобилдик түзмөктөн күйгүзүү → Wi-Fi аркылуу күйгүзүү.",
                                uz: "Öçirilgan TVni telefondan yoqiş uçun: Sozlamalar → Barça sozlamalar → Umumiy → Taşqi qurilmalar → Mobil qurilmadan yoqiş → Wi-Fi orqali yoqiş."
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
                                        kk: "ТД баптаулары",
                                        ky: "ТВ жөндөөлөрү",
                                        uz: "TV sozlamalari"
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
                                        kk: "Түсінікті",
                                        ky: "Түшүнүктүү",
                                        uz: "Tuşunarli"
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
                        onVolumeDown: { vm.sendKey(.volumeDown) },
                        onVolumeUp: { vm.sendKey(.volumeUp) },
                        onToggleMute: { vm.setMute(!effectiveTv.isMuted) },
                        onToggleSoundOutput: { vm.toggleSoundOutput() },
                        onOpenSoundOutputConfig: { vm.setSoundOutputDialogVisible(true) }
                    )
                }
            }
            .background(RemoteTheme.background)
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
                    roomSoundOutput: vm.roomSoundOutput,
                    personalSoundOutput: vm.personalSoundOutput,
                    onSelectOutput: { isPersonal, outputId in
                        vm.updateSoundOutputRole(isPersonal: isPersonal, outputId: outputId)
                    },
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
                                    kk: "\(mins) мин",
                                    ky: "\(mins) мүн",
                                    uz: "\(mins) daq"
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
                let primaryIcon = isPersonalActive ? "headphones" : "hifispeaker.fill"
                let secondaryIcon = isPersonalActive ? "hifispeaker.fill" : "headphones"
                let primaryTint = isPersonalActive ? RemoteTheme.onPrimaryContainer : RemoteTheme.primary
                let secondaryTint = isPersonalActive
                    ? RemoteTheme.onPrimaryContainer.opacity(0.68)
                    : RemoteTheme.onSurfaceVariant.opacity(0.72)
                let slashColor = isPersonalActive
                    ? RemoteTheme.onPrimaryContainer.opacity(0.42)
                    : RemoteTheme.onSurfaceVariant.opacity(0.45)

                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(isPersonalActive ? RemoteTheme.primaryContainer : RemoteTheme.surface)
                    .frame(width: 54, height: 50)
                    .overlay(
                        SlashDualIconContent(
                            primarySystemName: primaryIcon,
                            secondarySystemName: secondaryIcon,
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

private struct AudioOutputConfigSheet: View {
    let currentSoundOutput: String?
    let roomSoundOutput: String
    let personalSoundOutput: String
    let onSelectOutput: (Bool, String) -> Void
    let onDismiss: () -> Void

    @State private var editingPersonal = false

    private var selectedId: String {
        editingPersonal ? personalSoundOutput : roomSoundOutput
    }

    private var otherId: String {
        editingPersonal ? roomSoundOutput : personalSoundOutput
    }

    private var otherRoleLabel: String {
        editingPersonal ? Strings.audioRoleSpeakers : Strings.audioRoleHeadphones
    }

    private var options: [AudioOutputOption] {
        WebOsAudioOutputs.optionsIncluding(currentSoundOutput)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    Text(Strings.audioCurrentOnTv(WebOsAudioOutputs.labelFor(currentSoundOutput)))
                        .font(.caption.weight(.medium))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.surfaceVariant))

                    Picker("", selection: $editingPersonal) {
                        Text(Strings.audioRoleSpeakers).tag(false)
                        Text(Strings.audioRoleHeadphones).tag(true)
                    }
                    .pickerStyle(.segmented)

                    VStack(spacing: 6) {
                        ForEach(options) { option in
                            let isSelected = (option.id == selectedId)
                            let isLive = (option.id == currentSoundOutput)
                            let isOther = (option.id == otherId)

                            Button {
                                onSelectOutput(editingPersonal, option.id)
                            } label: {
                                HStack(spacing: 10) {
                                    Image(systemName: isSelected ? "largecircle.fill.circle" : "circle")
                                        .foregroundColor(isSelected ? RemoteTheme.primary : RemoteTheme.onSurfaceVariant)

                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(option.label)
                                            .font(.subheadline.weight(isSelected ? .semibold : .regular))
                                            .foregroundColor(RemoteTheme.onSurface)
                                        if isOther {
                                            Text(Strings.audioOtherRoleHint(otherRoleLabel))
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
