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
