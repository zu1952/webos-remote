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
    case soundbar
    case homeTheater
    case speaker
    case custom

    var id: String { rawValue }

    var icon: AudioPresetIcon {
        switch self {
        case .soundbar: return .soundbar
        case .homeTheater: return .homeTheater
        case .speaker: return .speaker
        case .custom: return .custom
        }
    }

    var defaultOutputId: String {
        switch self {
        case .soundbar: return "external_arc"
        case .homeTheater: return "external_optical"
        case .speaker: return "headphone"
        case .custom: return "lineout"
        }
    }

    var defaultName: String {
        switch self {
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

    static func defaultPresets(
        tvOutputId: String = "tv_speaker",
        headphonesOutputId: String = "headphone"
    ) -> [AudioOutputPreset] {
        [
            AudioOutputPreset(id: defaultTvId, name: defaultTvName, icon: .tv, outputId: tvOutputId),
            AudioOutputPreset(id: defaultHeadphonesId, name: defaultHeadphonesName, icon: .headphones, outputId: headphonesOutputId)
        ]
    }

    static func matchingPresetIndex(
        presets: [AudioOutputPreset],
        currentSoundOutput: String?
    ) -> Int? {
        guard !presets.isEmpty else { return nil }
        if let exact = presets.firstIndex(where: { $0.outputId == currentSoundOutput }) {
            return exact
        }
        if currentSoundOutput == "bt_soundbar" {
            return presets.firstIndex(where: { $0.outputId == "headphone" })
        }
        return nil
    }

    static func fallbackOutputFor(
        presets: [AudioOutputPreset],
        targetPreset: AudioOutputPreset
    ) -> String? {
        guard targetPreset.outputId == "headphone" else { return nil }
        let hasExplicitBluetooth = presets.contains { $0.outputId == "bt_soundbar" }
        return hasExplicitBluetooth ? nil : "bt_soundbar"
    }

    static func shouldShowBluetoothBadge(
        preset: AudioOutputPreset,
        currentSoundOutput: String?,
        isActivePreset: Bool
    ) -> Bool {
        guard preset.icon == .headphones else { return false }
        return preset.outputId == "bt_soundbar" || (isActivePreset && currentSoundOutput == "bt_soundbar")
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
