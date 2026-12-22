package com.remotecontrol.tv.core.model

import com.remotecontrol.tv.core.i18n.AppLocaleManager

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

enum class AudioPresetIcon {
    TV,
    HEADPHONES,
    SOUNDBAR,
    HOME_THEATER,
    SPEAKER,
    CUSTOM
}

data class AudioOutputPreset(
    val id: String,
    val name: String,
    val icon: AudioPresetIcon,
    val outputId: String
)

enum class AudioPresetTemplate(
    val icon: AudioPresetIcon,
    val defaultOutputId: String
) {
    SOUNDBAR(AudioPresetIcon.SOUNDBAR, "external_arc"),
    HOME_THEATER(AudioPresetIcon.HOME_THEATER, "external_optical"),
    SPEAKER(AudioPresetIcon.SPEAKER, "headphone"),
    CUSTOM(AudioPresetIcon.CUSTOM, "lineout");

    fun defaultName(): String = when (this) {
        SOUNDBAR -> AppLocaleManager.tr(
            ru = "Саундбар",
            en = "Soundbar",
            fr = "Barre de son",
            es = "Barra de sonido",
            de = "Soundbar",
            ar = "ساوند بار",
            zhHant = "聲霸",
            ko = "사운드바",
            ja = "サウンドバー"
        )
        HOME_THEATER -> AppLocaleManager.tr(
            ru = "Домашний кинотеатр",
            en = "Home Theater",
            fr = "Home cinéma",
            es = "Cine en casa",
            de = "Heimkino",
            ar = "مسرح منزلي",
            zhHant = "家庭劇院",
            ko = "홈시어터",
            ja = "ホームシアター"
        )
        SPEAKER -> AppLocaleManager.tr(
            ru = "Колонки",
            en = "Speakers",
            fr = "Enceintes",
            es = "Altavoces",
            de = "Lautsprecher",
            ar = "مكبرات الصوت",
            zhHant = "揚聲器",
            ko = "스피커",
            ja = "スピーカー"
        )
        CUSTOM -> AppLocaleManager.tr(
            ru = "Пользовательское",
            en = "Custom",
            fr = "Personnalisé",
            es = "Personalizado",
            de = "Benutzerdefiniert",
            ar = "مخصص",
            zhHant = "自訂",
            ko = "사용자 지정",
            ja = "カスタム"
        )
    }
}

object AudioPresetLogic {
    const val MIN_PRESETS = 2
    const val DEFAULT_TV_ID = "default_tv"
    const val DEFAULT_HEADPHONES_ID = "default_headphones"

    fun defaultTvName(): String = AppLocaleManager.tr(
        ru = "ТВ",
        en = "TV",
        fr = "TV",
        es = "TV",
        de = "TV",
        ar = "تلفاز",
        zhHant = "電視",
        ko = "TV",
        ja = "テレビ"
    )

    fun defaultHeadphonesName(): String = AppLocaleManager.tr(
        ru = "Наушники",
        en = "Headphones",
        fr = "Casque",
        es = "Auriculares",
        de = "Kopfhörer",
        ar = "سماعات",
        zhHant = "耳機",
        ko = "헤드폰",
        ja = "ヘッドホン"
    )

    fun defaultPresets(
        tvOutputId: String = "tv_speaker",
        headphonesOutputId: String = "headphone"
    ): List<AudioOutputPreset> = listOf(
        AudioOutputPreset(
            id = DEFAULT_TV_ID,
            name = defaultTvName(),
            icon = AudioPresetIcon.TV,
            outputId = tvOutputId
        ),
        AudioOutputPreset(
            id = DEFAULT_HEADPHONES_ID,
            name = defaultHeadphonesName(),
            icon = AudioPresetIcon.HEADPHONES,
            outputId = headphonesOutputId
        )
    )

    fun matchingPresetIndex(
        presets: List<AudioOutputPreset>,
        currentSoundOutput: String?
    ): Int {
        if (presets.isEmpty()) return -1
        val exact = presets.indexOfFirst { it.outputId == currentSoundOutput }
        if (exact >= 0) return exact
        if (currentSoundOutput == "bt_soundbar") {
            return presets.indexOfFirst { it.outputId == "headphone" }
        }
        return -1
    }

    fun fallbackOutputFor(
        presets: List<AudioOutputPreset>,
        targetPreset: AudioOutputPreset
    ): String? {
        if (targetPreset.outputId != "headphone") return null
        val hasExplicitBluetooth = presets.any { it.outputId == "bt_soundbar" }
        return if (hasExplicitBluetooth) null else "bt_soundbar"
    }

    fun shouldShowBluetoothBadge(
        preset: AudioOutputPreset,
        currentSoundOutput: String?,
        isActivePreset: Boolean
    ): Boolean {
        if (preset.icon != AudioPresetIcon.HEADPHONES) return false
        return preset.outputId == "bt_soundbar" || (isActivePreset && currentSoundOutput == "bt_soundbar")
    }

    fun cycleNextPreset(
        presets: List<AudioOutputPreset>,
        currentSoundOutput: String?
    ): AudioOutputPreset? {
        if (presets.isEmpty()) return null
        val idx = matchingPresetIndex(presets, currentSoundOutput)
        return if (idx >= 0) {
            presets[(idx + 1) % presets.size]
        } else {
            presets[0]
        }
    }

    fun activeAndNextPreset(
        presets: List<AudioOutputPreset>,
        currentSoundOutput: String?
    ): Triple<Int, AudioOutputPreset, AudioOutputPreset>? {
        if (presets.isEmpty()) return null
        val idx = matchingPresetIndex(presets, currentSoundOutput)
        val activeIdx = if (idx >= 0) idx else 0
        val nextIdx = (activeIdx + 1) % presets.size
        return Triple(activeIdx, presets[activeIdx], presets[nextIdx])
    }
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
