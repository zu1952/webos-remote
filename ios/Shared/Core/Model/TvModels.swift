import Foundation

enum TvPlatform: String, Codable, Equatable, Hashable {
    case lgWebOS = "LG_WEBOS"
}

enum TvFormFactor: String, Codable, Equatable, Hashable {
    case smartTV = "SMART_TV"
    case streamingBox = "STREAMING_BOX"
}

struct TvDevice: Identifiable, Codable, Equatable, Hashable {
    var id: String
    var name: String
    var brand: String? = nil
    var modelName: String = ""
    var serialNumber: String? = nil
    var receiverType: String? = nil
    var ip: String
    var macAddress: String? = nil
    var platform: TvPlatform = .lgWebOS
    var formFactor: TvFormFactor = .smartTV
    var useTls: Bool = false
    var port: Int? = nil
    var swVersion: String? = nil
}

enum ConnectionStatus: String, Equatable {
    case disconnected = "DISCONNECTED"
    case connecting = "CONNECTING"
    case pairingRequired = "PAIRING_REQUIRED"
    case connected = "CONNECTED"
    case error = "ERROR"
}

struct TvApp: Identifiable, Equatable, Hashable {
    let id: String
    let title: String
    var iconUrl: String? = nil
    var isSystem: Bool = false
}

struct TvInput: Identifiable, Equatable, Hashable {
    let id: String
    let label: String
    var connected: Bool = true
    var appId: String? = nil
}

struct TvChannel: Identifiable, Equatable, Hashable {
    let id: String
    let number: String
    let name: String
}

enum RemoteKey: String, CaseIterable, Equatable {
    case power = "POWER"
    case up = "UP"
    case down = "DOWN"
    case left = "LEFT"
    case right = "RIGHT"
    case ok = "OK"
    case back = "BACK"
    case home = "HOME"
    case menu = "MENU"
    case info = "INFO"
    case exit = "EXIT"
    case volumeUp = "VOLUME_UP"
    case volumeDown = "VOLUME_DOWN"
    case mute = "MUTE"
    case channelUp = "CHANNEL_UP"
    case channelDown = "CHANNEL_DOWN"
    case channelList = "CHANNEL_LIST"
    case liveTv = "LIVE_TV"
    case guide = "GUIDE"
    case play = "PLAY"
    case pause = "PAUSE"
    case stop = "STOP"
    case rewind = "REWIND"
    case fastForward = "FAST_FORWARD"
    case nextTrack = "NEXT_TRACK"
    case subtitles = "SUBTITLES"
    case audioTrack = "AUDIO_TRACK"
    case source = "SOURCE"
    case red = "RED"
    case green = "GREEN"
    case yellow = "YELLOW"
    case blue = "BLUE"
    case num0 = "NUM_0"
    case num1 = "NUM_1"
    case num2 = "NUM_2"
    case num3 = "NUM_3"
    case num4 = "NUM_4"
    case num5 = "NUM_5"
    case num6 = "NUM_6"
    case num7 = "NUM_7"
    case num8 = "NUM_8"
    case num9 = "NUM_9"
}

enum ControlMode: String, Codable, Equatable {
    case smartHub = "SMART_HUB"
    case appContext = "APP_CONTEXT"
    case classicRemote = "CLASSIC_REMOTE"
}

enum MediaPlaybackState: String, Equatable {
    case idle = "IDLE"
    case playing = "PLAYING"
    case paused = "PAUSED"
}

enum SearchInputMode: String, Codable, Equatable {
    case voice = "VOICE"
    case keyboard = "KEYBOARD"
}

enum AudioPresetIcon: String, Codable, CaseIterable, Equatable {
    case tv = "TV"
    case headphones = "HEADPHONES"
    case soundbar = "SOUNDBAR"
    case homeTheater = "HOME_THEATER"
    case speaker = "SPEAKER"
    case custom = "CUSTOM"
}

struct AudioOutputPreset: Identifiable, Codable, Equatable {
    let id: String
    var name: String
    var icon: AudioPresetIcon
    var outputId: String
}

enum AudioPresetTemplate: String, CaseIterable, Identifiable {
    case bluetoothHeadphones
    case wiredHeadphones
    case soundbar
    case homeTheater
    case speaker
    case custom

    var id: String { rawValue }

    var icon: AudioPresetIcon {
        switch self {
        case .bluetoothHeadphones, .wiredHeadphones: return .headphones
        case .soundbar: return .soundbar
        case .homeTheater: return .homeTheater
        case .speaker: return .speaker
        case .custom: return .custom
        }
    }

    var defaultOutputId: String {
        switch self {
        case .bluetoothHeadphones: return "bt_soundbar"
        case .wiredHeadphones: return "headphone"
        case .soundbar: return "external_arc"
        case .homeTheater: return "external_optical"
        case .speaker: return "headphone"
        case .custom: return "lineout"
        }
    }

    var defaultName: String {
        switch self {
        case .bluetoothHeadphones:
            return AppLocaleManager.tr(
                ru: "Bluetooth-наушники",
                en: "Bluetooth Headphones",
                fr: "Casque Bluetooth",
                es: "Auriculares Bluetooth",
                de: "Bluetooth-Kopfhörer",
                ar: "سماعات بلوتوث",
                zhHant: "藍牙耳機",
                ko: "블루투스 헤드폰",
                ja: "Bluetoothヘッドホン"
            )
        case .wiredHeadphones:
            return AppLocaleManager.tr(
                ru: "Наушники (AUX 3.5 мм)",
                en: "Headphones (AUX 3.5 mm)",
                fr: "Casque (AUX 3,5 mm)",
                es: "Auriculares (AUX 3,5 mm)",
                de: "Kopfhörer (AUX 3,5 mm)",
                ar: "سماعات (AUX 3.5 مم)",
                zhHant: "耳機 (AUX 3.5 mm)",
                ko: "헤드폰 (AUX 3.5 mm)",
                ja: "ヘッドホン (AUX 3.5 mm)"
            )
        case .soundbar:
            return AppLocaleManager.tr(
                ru: "Саундбар",
                en: "Soundbar",
                fr: "Barre de son",
                es: "Barra de sonido",
                de: "Soundbar",
                ar: "ساوند بار",
                zhHant: "聲霸",
                ko: "사운드바",
                ja: "サウンドバー"
            )
        case .homeTheater:
            return AppLocaleManager.tr(
                ru: "Домашний кинотеатр",
                en: "Home Theater",
                fr: "Home cinéma",
                es: "Cine en casa",
                de: "Heimkino",
                ar: "مسرح منزلي",
                zhHant: "家庭劇院",
                ko: "홈시어터",
                ja: "ホームシアター"
            )
        case .speaker:
            return AppLocaleManager.tr(
                ru: "Колонки",
                en: "Speakers",
                fr: "Enceintes",
                es: "Altavoces",
                de: "Lautsprecher",
                ar: "مكبرات الصوت",
                zhHant: "揚聲器",
                ko: "스피커",
                ja: "スピーカー"
            )
        case .custom:
            return AppLocaleManager.tr(
                ru: "Пользовательское",
                en: "Custom",
                fr: "Personnalisé",
                es: "Personalizado",
                de: "Benutzerdefiniert",
                ar: "مخصص",
                zhHant: "自訂",
                ko: "사용자 지정",
                ja: "カスタム"
            )
        }
    }
}

enum AudioPresetLogic {
    static let minPresets = 2
    static let defaultTvId = "default_tv"
    static let defaultHeadphonesId = "default_headphones"

    static var defaultTvName: String {
        AppLocaleManager.tr(
            ru: "ТВ", en: "TV", fr: "TV", es: "TV", de: "TV",
            ar: "تلفاز", zhHant: "電視", ko: "TV", ja: "テレビ"
        )
    }

    static var defaultHeadphonesName: String {
        AppLocaleManager.tr(
            ru: "Наушники", en: "Headphones", fr: "Casque", es: "Auriculares",
            de: "Kopfhörer", ar: "سماعات", zhHant: "耳機", ko: "헤드폰", ja: "ヘッドホン"
        )
    }

    static func defaultName(for icon: AudioPresetIcon) -> String {
        switch icon {
        case .tv: return defaultTvName
        case .headphones: return defaultHeadphonesName
        case .soundbar: return AudioPresetTemplate.soundbar.defaultName
        case .homeTheater:
            return AppLocaleManager.tr(
                ru: "Кинотеатр",
                en: "Home Theater",
                fr: "Home cinéma",
                es: "Cine en casa",
                de: "Heimkino",
                ar: "مسرح منزلي",
                zhHant: "家庭劇院",
                ko: "홈시어터",
                ja: "ホームシアター"
            )
        case .speaker: return AudioPresetTemplate.speaker.defaultName
        case .custom:
            return AppLocaleManager.tr(
                ru: "Другое",
                en: "Other",
                fr: "Autre",
                es: "Otro",
                de: "Andere",
                ar: "أخرى",
                zhHant: "其他",
                ko: "기타",
                ja: "その他"
            )
        }
    }

    static func resolvedNameOnIconChange(
        currentName: String,
        previousIcon: AudioPresetIcon,
        newIcon: AudioPresetIcon
    ) -> String {
        let trimmed = currentName.trimmingCharacters(in: .whitespacesAndNewlines)
        let knownDefaults = AudioPresetIcon.allCases.map { defaultName(for: $0) }
            + AudioPresetTemplate.allCases.map { $0.defaultName }
            + [defaultName(for: previousIcon)]
        if trimmed.isEmpty || knownDefaults.contains(where: { $0.caseInsensitiveCompare(trimmed) == .orderedSame }) {
            return defaultName(for: newIcon)
        }
        return currentName
    }

    static func applyUpdate(
        presets: [AudioOutputPreset],
        id: String,
        name: String? = nil,
        icon: AudioPresetIcon? = nil,
        outputId: String? = nil
    ) -> [AudioOutputPreset] {
        guard let targetIdx = presets.firstIndex(where: { $0.id == id }) else {
            return presets
        }
        var updated = presets
        let oldPreset = presets[targetIdx]
        let nextIcon = icon ?? oldPreset.icon
        let nextName: String
        if let name {
            nextName = name
        } else if let icon, icon != oldPreset.icon {
            nextName = resolvedNameOnIconChange(
                currentName: oldPreset.name,
                previousIcon: oldPreset.icon,
                newIcon: icon
            )
        } else {
            nextName = oldPreset.name
        }
        let nextOutputId = outputId ?? oldPreset.outputId
        if let outputId, outputId != oldPreset.outputId,
           let otherIdx = presets.firstIndex(where: { $0.id != id && $0.outputId == outputId }) {
            updated[otherIdx].outputId = oldPreset.outputId
        }
        updated[targetIdx].name = nextName
        updated[targetIdx].icon = nextIcon
        updated[targetIdx].outputId = nextOutputId
        return updated
    }

    static func defaultPresets(
        tvOutputId: String = "tv_speaker",
        headphonesOutputId: String = "headphone"
    ) -> [AudioOutputPreset] {
        [
            AudioOutputPreset(id: defaultTvId, name: defaultTvName, icon: .tv, outputId: tvOutputId),
            AudioOutputPreset(id: defaultHeadphonesId, name: defaultHeadphonesName, icon: .headphones, outputId: headphonesOutputId)
        ]
    }

    static func isBluetoothOutput(_ outputId: String?) -> Bool {
        guard let norm = outputId?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(),
              !norm.isEmpty else { return false }
        return norm == "bt_soundbar" || norm == "bluetooth" || norm.hasPrefix("bt_") || norm.contains("bluetooth")
    }

    static func suggestedTemplateForOutput(_ outputId: String) -> (icon: AudioPresetIcon, name: String) {
        if isBluetoothOutput(outputId) {
            return (.headphones, AudioPresetTemplate.bluetoothHeadphones.defaultName)
        }
        switch outputId {
        case "headphone":
            return (.headphones, defaultHeadphonesName)
        case "tv_speaker":
            return (.tv, defaultTvName)
        case "external_arc":
            return (.soundbar, AudioPresetTemplate.soundbar.defaultName)
        case "external_optical":
            return (.homeTheater, defaultName(for: .homeTheater))
        default:
            return (.custom, defaultName(for: .custom))
        }
    }

    static func matchingPresetIndex(
        presets: [AudioOutputPreset],
        currentSoundOutput: String?
    ) -> Int? {
        guard !presets.isEmpty else { return nil }
        if let exact = presets.firstIndex(where: { $0.outputId == currentSoundOutput }) {
            return exact
        }
        if isBluetoothOutput(currentSoundOutput) {
            if let btIdx = presets.firstIndex(where: { isBluetoothOutput($0.outputId) }) {
                return btIdx
            }
            return presets.firstIndex(where: { $0.outputId == "headphone" && $0.icon == .headphones })
        }
        return nil
    }

    static func fallbackOutputFor(
        presets: [AudioOutputPreset],
        targetPreset: AudioOutputPreset
    ) -> String? {
        guard targetPreset.outputId == "headphone", targetPreset.icon == .headphones else { return nil }
        let hasExplicitBluetooth = presets.contains { isBluetoothOutput($0.outputId) }
        return hasExplicitBluetooth ? nil : "bt_soundbar"
    }

    static func shouldShowBluetoothBadge(
        preset: AudioOutputPreset,
        currentSoundOutput: String?,
        isActivePreset: Bool
    ) -> Bool {
        guard preset.icon == .headphones else { return false }
        return isBluetoothOutput(preset.outputId) || (isActivePreset && isBluetoothOutput(currentSoundOutput))
    }

    static func cycleNextPreset(
        presets: [AudioOutputPreset],
        currentSoundOutput: String?
    ) -> AudioOutputPreset? {
        guard !presets.isEmpty else { return nil }
        if let idx = matchingPresetIndex(presets: presets, currentSoundOutput: currentSoundOutput) {
            return presets[(idx + 1) % presets.count]
        }
        return presets[0]
    }

    static func activeAndNextPreset(
        presets: [AudioOutputPreset],
        currentSoundOutput: String?
    ) -> (activeIndex: Int, active: AudioOutputPreset, next: AudioOutputPreset)? {
        guard !presets.isEmpty else { return nil }
        let idx = matchingPresetIndex(presets: presets, currentSoundOutput: currentSoundOutput)
        let activeIdx = idx ?? 0
        let nextIdx = (activeIdx + 1) % presets.count
        return (activeIdx, presets[activeIdx], presets[nextIdx])
    }
}

struct AudioOutputOption: Identifiable, Equatable {
    let id: String
    let label: String
    var hint: String = ""
}

struct TvState: Equatable {
    var device: TvDevice? = nil
    var status: ConnectionStatus = .disconnected
    var statusMessage: String? = nil
    var isPowerOrStandbyHint: Bool = false
    var isPowerOn: Bool = true
    var isMediaPlaying: Bool? = nil
    var mediaPlaybackState: MediaPlaybackState? = nil
    var nowPlayingTitle: String? = nil
    var nowPlayingSubtitle: String? = nil
    var volume: Int = 0
    var isMuted: Bool = false
    var soundOutput: String? = nil
    var foregroundAppId: String? = nil
    var currentChannelId: String? = nil
    var currentChannelNumber: String? = nil
    var currentChannelName: String? = nil
    var isKeyboardOpen: Bool = false
    var pointerSupported: Bool = false
    var apps: [TvApp] = []
    var inputs: [TvInput] = []
    var channels: [TvChannel] = []
    var activeEndpoint: String? = nil
    var tlsPinMismatchHost: String? = nil
    var wakeOnWifiEnabled: Bool? = nil
    var swVersion: String? = nil
    var tvConnectionType: String? = nil
    var tvOnInternet: Bool? = nil
    var isHostUnreachable: Bool = false
}
