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
    BLUETOOTH_HEADPHONES(AudioPresetIcon.HEADPHONES, "bt_soundbar"),
    WIRED_HEADPHONES(AudioPresetIcon.HEADPHONES, "headphone"),
    SOUNDBAR(AudioPresetIcon.SOUNDBAR, "external_arc"),
    HOME_THEATER(AudioPresetIcon.HOME_THEATER, "external_optical"),
    SPEAKER(AudioPresetIcon.SPEAKER, "headphone"),
    CUSTOM(AudioPresetIcon.CUSTOM, "lineout");

    fun defaultName(): String = when (this) {
        BLUETOOTH_HEADPHONES -> AppLocaleManager.tr(
            ru = "Bluetooth-наушники",
            en = "Bluetooth Headphones",
            fr = "Casque Bluetooth",
            es = "Auriculares Bluetooth",
            de = "Bluetooth-Kopfhörer",
            ar = "سماعات بلوتوث",
            zhHant = "藍牙耳機",
            ko = "블루투스 헤드폰",
            ja = "Bluetoothヘッドホン"
        )
        WIRED_HEADPHONES -> AppLocaleManager.tr(
            ru = "Наушники (AUX 3.5 мм)",
            en = "Headphones (AUX 3.5 mm)",
            fr = "Casque (AUX 3,5 mm)",
            es = "Auriculares (AUX 3,5 mm)",
            de = "Kopfhörer (AUX 3,5 mm)",
            ar = "سماعات (AUX 3.5 مم)",
            zhHant = "耳機 (AUX 3.5 mm)",
            ko = "헤드폰 (AUX 3.5 mm)",
            ja = "ヘッドホン (AUX 3.5 mm)"
        )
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

    fun defaultNameFor(icon: AudioPresetIcon): String = when (icon) {
        AudioPresetIcon.TV -> defaultTvName()
        AudioPresetIcon.HEADPHONES -> defaultHeadphonesName()
        AudioPresetIcon.SOUNDBAR -> AudioPresetTemplate.SOUNDBAR.defaultName()
        AudioPresetIcon.HOME_THEATER -> AppLocaleManager.tr(
            ru = "Кинотеатр",
            en = "Home Theater",
            fr = "Home cinéma",
            es = "Cine en casa",
            de = "Heimkino",
            ar = "مسرح منزلي",
            zhHant = "家庭劇院",
            ko = "홈시어터",
            ja = "ホームシアター"
        )
        AudioPresetIcon.SPEAKER -> AudioPresetTemplate.SPEAKER.defaultName()
        AudioPresetIcon.CUSTOM -> AppLocaleManager.tr(
            ru = "Другое",
            en = "Other",
            fr = "Autre",
            es = "Otro",
            de = "Andere",
            ar = "أخرى",
            zhHant = "其他",
            ko = "기타",
            ja = "その他"
        )
    }

    fun resolvedNameOnIconChange(
        currentName: String,
        previousIcon: AudioPresetIcon,
        newIcon: AudioPresetIcon
    ): String {
        val trimmed = currentName.trim()
        val knownDefaults = (
            AudioPresetIcon.entries.map { defaultNameFor(it) } +
                AudioPresetTemplate.entries.map { it.defaultName() } +
                listOf(defaultNameFor(previousIcon))
            )
        return if (trimmed.isEmpty() || knownDefaults.any { it.equals(trimmed, ignoreCase = true) }) {
            defaultNameFor(newIcon)
        } else {
            currentName
        }
    }

    fun applyUpdate(
        presets: List<AudioOutputPreset>,
        id: String,
        name: String? = null,
        icon: AudioPresetIcon? = null,
        outputId: String? = null
    ): List<AudioOutputPreset> {
        val targetIdx = presets.indexOfFirst { it.id == id }
        if (targetIdx < 0) return presets
        val oldPreset = presets[targetIdx]
        val nextIcon = icon ?: oldPreset.icon
        val nextName = when {
            name != null -> name
            icon != null && icon != oldPreset.icon ->
                resolvedNameOnIconChange(oldPreset.name, oldPreset.icon, icon)
            else -> oldPreset.name
        }
        val nextOutputId = outputId ?: oldPreset.outputId
        val shouldSwap = outputId != null && outputId != oldPreset.outputId
        val otherIdx = if (shouldSwap) {
            presets.indexOfFirst { it.id != id && it.outputId == outputId }
        } else {
            -1
        }
        return presets.mapIndexed { idx, preset ->
            when (idx) {
                targetIdx -> preset.copy(
                    name = nextName,
                    icon = nextIcon,
                    outputId = nextOutputId
                )
                otherIdx -> preset.copy(outputId = oldPreset.outputId)
                else -> preset
            }
        }
    }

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

    fun isBluetoothOutput(outputId: String?): Boolean {
        val norm = outputId?.trim()?.lowercase() ?: return false
        return norm == "bt_soundbar" || norm == "bluetooth" || norm.startsWith("bt_") || norm.contains("bluetooth")
    }

    fun suggestedTemplateForOutput(outputId: String): Pair<AudioPresetIcon, String> = when {
        isBluetoothOutput(outputId) -> AudioPresetIcon.HEADPHONES to AudioPresetTemplate.BLUETOOTH_HEADPHONES.defaultName()
        outputId == "headphone" -> AudioPresetIcon.HEADPHONES to defaultHeadphonesName()
        outputId == "tv_speaker" -> AudioPresetIcon.TV to defaultTvName()
        outputId == "external_arc" -> AudioPresetIcon.SOUNDBAR to AudioPresetTemplate.SOUNDBAR.defaultName()
        outputId == "external_optical" -> AudioPresetIcon.HOME_THEATER to defaultNameFor(AudioPresetIcon.HOME_THEATER)
        else -> AudioPresetIcon.CUSTOM to defaultNameFor(AudioPresetIcon.CUSTOM)
    }

    fun matchingPresetIndex(
        presets: List<AudioOutputPreset>,
        currentSoundOutput: String?
    ): Int {
        if (presets.isEmpty()) return -1
        val exact = presets.indexOfFirst { it.outputId == currentSoundOutput }
        if (exact >= 0) return exact
        if (isBluetoothOutput(currentSoundOutput)) {
            val btIdx = presets.indexOfFirst { isBluetoothOutput(it.outputId) }
            if (btIdx >= 0) return btIdx
            return presets.indexOfFirst {
                it.outputId == "headphone" && it.icon == AudioPresetIcon.HEADPHONES
            }
        }
        return -1
    }

    fun fallbackOutputFor(
        presets: List<AudioOutputPreset>,
        targetPreset: AudioOutputPreset
    ): String? {
        if (targetPreset.outputId != "headphone" || targetPreset.icon != AudioPresetIcon.HEADPHONES) return null
        val hasExplicitBluetooth = presets.any { isBluetoothOutput(it.outputId) }
        return if (hasExplicitBluetooth) null else "bt_soundbar"
    }

    fun shouldShowBluetoothBadge(
        preset: AudioOutputPreset,
        currentSoundOutput: String?,
        isActivePreset: Boolean
    ): Boolean {
        if (preset.icon != AudioPresetIcon.HEADPHONES) return false
        return isBluetoothOutput(preset.outputId) || (isActivePreset && isBluetoothOutput(currentSoundOutput))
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
