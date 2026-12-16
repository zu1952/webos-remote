package com.remotecontrol.tv.core.model

enum class TvPlatform {
    LG_WEBOS
}

enum class TvFormFactor {
    SMART_TV,
    STREAMING_BOX
}

data class TvDevice(
    val id: String,
    val name: String,
    val brand: String? = null,
    val modelName: String = "",
    val serialNumber: String? = null,
    val receiverType: String? = null,
    val ip: String,
    val macAddress: String? = null,
    val platform: TvPlatform = TvPlatform.LG_WEBOS,
    val formFactor: TvFormFactor = TvFormFactor.SMART_TV,
    val useTls: Boolean = false,
    val port: Int? = null,
    val swVersion: String? = null
)

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    PAIRING_REQUIRED,
    CONNECTED,
    ERROR
}

data class TvApp(
    val id: String,
    val title: String,
    val iconUrl: String? = null,
    val isSystem: Boolean = false
)

data class TvInput(
    val id: String,
    val label: String,
    val connected: Boolean = true,
    val appId: String? = null
)

data class TvChannel(
    val id: String,
    val number: String,
    val name: String
)

enum class RemoteKey {
    POWER,
    UP,
    DOWN,
    LEFT,
    RIGHT,
    OK,
    BACK,
    HOME,
    MENU,
    INFO,
    EXIT,
    VOLUME_UP,
    VOLUME_DOWN,
    MUTE,
    CHANNEL_UP,
    CHANNEL_DOWN,
    CHANNEL_LIST,
    LIVE_TV,
    GUIDE,
    PLAY,
    PAUSE,
    STOP,
    REWIND,
    FAST_FORWARD,
    NEXT_TRACK,
    SUBTITLES,
    AUDIO_TRACK,
    SOURCE,
    RED,
    GREEN,
    YELLOW,
    BLUE,
    NUM_0,
    NUM_1,
    NUM_2,
    NUM_3,
    NUM_4,
    NUM_5,
    NUM_6,
    NUM_7,
    NUM_8,
    NUM_9
}

enum class ControlMode {
    SMART_HUB,
    APP_CONTEXT,
    CLASSIC_REMOTE
}

enum class MediaPlaybackState {
    IDLE,
    PLAYING,
    PAUSED
}

enum class SearchInputMode {
    VOICE,
    KEYBOARD
}

data class AudioOutputOption(
    val id: String,
    val label: String,
    val hint: String = ""
)

data class TvState(
    val device: TvDevice? = null,
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val statusMessage: String? = null,
    val isPowerOrStandbyHint: Boolean = false,
    val isPowerOn: Boolean = true,
    val isMediaPlaying: Boolean? = null,
    val mediaPlaybackState: MediaPlaybackState? = null,
    val nowPlayingTitle: String? = null,
    val nowPlayingSubtitle: String? = null,
    val volume: Int = 0,
    val isMuted: Boolean = false,
    val soundOutput: String? = null,
    val foregroundAppId: String? = null,
    val currentChannelId: String? = null,
    val currentChannelNumber: String? = null,
    val currentChannelName: String? = null,
    val isKeyboardOpen: Boolean = false,
    val pointerSupported: Boolean = false,
    val apps: List<TvApp> = emptyList(),
    val inputs: List<TvInput> = emptyList(),
    val channels: List<TvChannel> = emptyList(),
    val activeEndpoint: String? = null,
    val tlsPinMismatchHost: String? = null,
    val wakeOnWifiEnabled: Boolean? = null,
    val swVersion: String? = null,
    val tvConnectionType: String? = null,
    val tvOnInternet: Boolean? = null,
    val isHostUnreachable: Boolean = false
)
