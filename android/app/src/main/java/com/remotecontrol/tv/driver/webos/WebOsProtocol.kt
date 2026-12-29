package com.remotecontrol.tv.driver.webos

import com.remotecontrol.tv.core.brand.BrandConfig
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import com.remotecontrol.tv.core.model.AudioOutputOption
import com.remotecontrol.tv.core.model.AudioPresetLogic
import com.remotecontrol.tv.core.model.MediaPlaybackState
import com.remotecontrol.tv.core.model.RemoteKey
import com.remotecontrol.tv.core.model.TvApp
import com.remotecontrol.tv.core.model.TvChannel
import com.remotecontrol.tv.core.model.TvInput
import org.json.JSONArray
import org.json.JSONObject

data class WebOsVolumeStatus(
    val volume: Int,
    val muted: Boolean,
    val soundOutput: String? = null
)

data class WebOsSystemInfo(
    val modelName: String? = null,
    val serialNumber: String? = null,
    val receiverType: String? = null,
    val brandName: String? = null
)

data class WebOsTvNetworkStatus(
    val connectionType: String? = null,
    val onInternet: Boolean? = null
)

object WebOsAudioOutputs {
    val standardOptions: List<AudioOutputOption>
        get() = listOf(
            AudioOutputOption(
                "tv_speaker",
                AppLocaleManager.tr(
                    ru = "Динамики ТВ",
                    en = "TV Speaker",
                    fr = "Haut-parleurs TV",
                    es = "Altavoces TV",
                    de = "TV-Lautsprecher",
                    ar = "سماعات التلفاز",
                    zhHant = "電視揚聲器",
                    ko = "TV 스피커",
                    ja = "テレビスピーカー"
                )
            ),
            AudioOutputOption(
                "headphone",
                AppLocaleManager.tr(
                    ru = "AUX 3.5 мм",
                    en = "AUX 3.5 mm",
                    fr = "AUX 3,5 mm",
                    es = "AUX 3,5 mm",
                    de = "AUX 3,5 mm",
                    ar = "AUX 3.5 مم",
                    zhHant = "AUX 3.5 mm",
                    ko = "AUX 3.5 mm",
                    ja = "AUX 3.5 mm"
                )
            ),
            AudioOutputOption("bt_soundbar", "Bluetooth"),
            AudioOutputOption("external_arc", "HDMI ARC"),
            AudioOutputOption(
                "external_optical",
                AppLocaleManager.tr(
                    ru = "Оптика (Optical)",
                    en = "Optical",
                    fr = "Optique (Optical)",
                    es = "Óptico (Optical)",
                    de = "Optisch (Optical)",
                    ar = "بصري (Optical)",
                    zhHant = "光纖 (Optical)",
                    ko = "광출력 (Optical)",
                    ja = "光デジタル (Optical)"
                )
            ),
            AudioOutputOption(
                "lineout",
                AppLocaleManager.tr(
                    ru = "Линейный выход (Line Out)",
                    en = "Line Out",
                    fr = "Sortie ligne (Line Out)",
                    es = "Salida de línea (Line Out)",
                    de = "Line-Out",
                    ar = "مخرج خطي (Line Out)",
                    zhHant = "線路輸出 (Line Out)",
                    ko = "라인 출력 (Line Out)",
                    ja = "ライン出力 (Line Out)"
                )
            ),
            AudioOutputOption(
                "tv_speaker_headphone",
                AppLocaleManager.tr(
                    ru = "Динамики ТВ + AUX 3.5 мм",
                    en = "TV Speaker + AUX 3.5 mm",
                    fr = "Haut-parleurs TV + AUX 3,5 mm",
                    es = "Altavoces TV + AUX 3,5 mm",
                    de = "TV-Lautsprecher + AUX 3,5 mm",
                    ar = "سماعات التلفاز + AUX 3.5 مم",
                    zhHant = "電視揚聲器 + AUX 3.5 mm",
                    ko = "TV 스피커 + AUX 3.5 mm",
                    ja = "テレビスピーカー + AUX 3.5 mm"
                )
            ),
            AudioOutputOption(
                "tv_external_speaker",
                AppLocaleManager.tr(
                    ru = "Динамики ТВ + Оптика",
                    en = "TV Speaker + Optical",
                    fr = "Haut-parleurs TV + Optique",
                    es = "Altavoces TV + Óptico",
                    de = "TV-Lautsprecher + Optisch",
                    ar = "سماعات التلفاز + بصري",
                    zhHant = "電視揚聲器 + 光纖",
                    ko = "TV 스피커 + 광출력",
                    ja = "テレビスピーカー + 光デジタル"
                )
            )
        )

    fun labelFor(id: String?): String {
        if (id.isNullOrBlank()) {
            return AppLocaleManager.tr(
                ru = "Не определено",
                en = "Unknown",
                fr = "Inconnu",
                es = "Desconocido",
                de = "Unbekannt",
                ar = "غير معروف",
                zhHant = "未知",
                ko = "알 수 없음",
                ja = "不明"
            )
        }
        return standardOptions.firstOrNull { it.id == id }?.label
            ?: if (AudioPresetLogic.isBluetoothOutput(id)) "Bluetooth" else id
    }

    fun optionsIncluding(currentId: String?): List<AudioOutputOption> {
        val current = standardOptions
        if (currentId.isNullOrBlank() || current.any { it.id == currentId }) {
            return current
        }
        val extraLabel = if (AudioPresetLogic.isBluetoothOutput(currentId)) {
            "Bluetooth ($currentId)"
        } else {
            AppLocaleManager.tr(
                ru = "Выход ТВ ($currentId)",
                en = "TV Output ($currentId)",
                fr = "Sortie TV ($currentId)",
                es = "Salida del TV ($currentId)",
                de = "TV-Ausgang ($currentId)",
                ar = "مخرج التلفاز ($currentId)",
                zhHant = "電視輸出 ($currentId)",
                ko = "TV 출력 ($currentId)",
                ja = "テレビ出力 ($currentId)"
            )
        }
        return current + AudioOutputOption(
            id = currentId,
            label = extraLabel
        )
    }
}

object WebOsProtocol {

    private val permissions = listOf(
        "LAUNCH",
        "LAUNCH_WEBAPP",
        "APP_TO_APP",
        "CLOSE",
        "TEST_OPEN",
        "TEST_PROTECTED",
        "CONTROL_AUDIO",
        "CONTROL_DISPLAY",
        "CONTROL_INPUT_JOYSTICK",
        "CONTROL_INPUT_MEDIA_RECORDING",
        "CONTROL_INPUT_MEDIA_PLAYBACK",
        "CONTROL_INPUT_TV",
        "CONTROL_INPUT_TEXT",
        "CONTROL_MOUSE_AND_KEYBOARD",
        "CONTROL_POWER",
        "READ_APP_STATUS",
        "READ_CURRENT_CHANNEL",
        "READ_INPUT_DEVICE_LIST",
        "READ_INSTALLED_APPS",
        "READ_LGE_TV_INPUT_EVENTS",
        "READ_NETWORK_STATE",
        "READ_RUNNING_APPS",
        "READ_TV_CHANNEL_LIST",
        "READ_TV_CURRENT_TIME",
        "WRITE_NOTIFICATION_TOAST"
    )

    fun buildRegisterMessage(
        id: String,
        clientKey: String?,
        appId: String = BrandConfig.webOsAppId,
        vendorId: String = BrandConfig.webOsVendorId,
        appName: String = BrandConfig.appDisplayName,
        vendorName: String = BrandConfig.brandName.ifBlank { BrandConfig.appDisplayName }
    ): String {
        val manifest = JSONObject().apply {
            put("manifestVersion", 1)
            put("appId", appId)
            put("vendorId", vendorId)
            put("localizedAppNames", JSONObject().put("", appName))
            put("localizedVendorNames", JSONObject().put("", vendorName))
            put("permissions", JSONArray(permissions))
            put(
                "signatures",
                JSONArray().put(
                    JSONObject()
                        .put("signatureVersion", 1)
                        .put(
                            "signature",
                            "eyJhbGdvcml0aG0iOiJSU0EtU0hBMjU2Iiwia2V5SWQiOiJ0ZXN0LXNpZ25pbmctY2VydCIsInNpZ25hdHVyZVZlcnNpb24iOjF9"
                        )
                )
            )
        }

        val payload = JSONObject().apply {
            put("forcePairing", false)
            put("pairingType", "PROMPT")
            put("manifest", manifest)
            if (!clientKey.isNullOrBlank()) {
                put("client-key", clientKey)
            }
        }

        return JSONObject()
            .put("id", id)
            .put("type", "register")
            .put("payload", payload)
            .toString()
    }

    private fun JSONObject.optCleanString(key: String): String? {
        if (isNull(key)) return null
        val value = optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    fun parseSystemInfo(payload: JSONObject): WebOsSystemInfo {
        fun clean(key: String): String? = payload.optCleanString(key)

        val brand = listOf("brandName", "manufacturer", "maker")
            .firstNotNullOfOrNull(::clean)
        return WebOsSystemInfo(
            modelName = clean("modelName"),
            serialNumber = clean("serialNumber"),
            receiverType = clean("receiverType"),
            brandName = brand
        )
    }

    fun buildRequestMessage(
        id: String,
        uri: String,
        payload: JSONObject = JSONObject(),
        type: String = "request"
    ): String {
        return JSONObject()
            .put("id", id)
            .put("type", type)
            .put("uri", uri)
            .put("payload", payload)
            .toString()
    }

    fun buildYouTubeVideoPayload(videoId: String, playlistId: String? = null): JSONObject {
        val cleanId = videoId.trim()
        val cleanList = playlistId?.trim()?.takeIf { it.isNotEmpty() }
        val target = if (cleanList != null) "v=$cleanId&list=$cleanList" else "v=$cleanId"
        return JSONObject()
            .put("id", "youtube.leanback.v4")
            .put(
                "params",
                JSONObject().put("contentTarget", target)
            )
    }

    fun buildStoreLaunchPayload(appId: String): JSONObject {
        return JSONObject()
            .put("id", "com.webos.app.discovery")
            .put(
                "params",
                JSONObject().put("query", "category/GAME_APPS/${appId.trim()}")
            )
    }

    fun buildBrowserUrlPayload(url: String): JSONObject {
        return JSONObject()
            .put("id", "com.webos.app.browser")
            .put(
                "params",
                JSONObject().put("target", url.trim())
            )
    }

    fun parseSystemSettings(payload: JSONObject): Map<String, String>? {
        if (payload.has("returnValue") && !payload.optBoolean("returnValue", true)) {
            return null
        }
        val settingsObj = payload.optJSONObject("settings") ?: return null
        val result = linkedMapOf<String, String>()
        val keys = settingsObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = settingsObj.opt(key)?.toString()?.trim()
            if (!value.isNullOrEmpty() && !value.equals("null", ignoreCase = true)) {
                result[key] = value
            }
        }
        return result
    }

    fun parseLaunchPoints(payload: JSONObject): List<TvApp> {
        val array = payload.optJSONArray("launchPoints") ?: return emptyList()
        val result = mutableListOf<TvApp>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optCleanString("id") ?: continue
            val title = obj.optCleanString("title") ?: continue
            if (id.startsWith("com.webos.app.universalqcard")) continue

            val largeIcon = obj.optCleanString("largeIcon")?.takeIf {
                it.startsWith("http://") || it.startsWith("https://")
            }
            val smallIcon = obj.optCleanString("icon")?.takeIf {
                it.startsWith("http://") || it.startsWith("https://")
            }
            val icon = largeIcon ?: smallIcon
            val isSystem = obj.optBoolean("systemApp", false)
            result.add(TvApp(id = id, title = title, iconUrl = icon, isSystem = isSystem))
        }
        return result.distinctBy { it.id }
    }

    fun parseInputs(payload: JSONObject): List<TvInput> {
        val array = payload.optJSONArray("devices") ?: return emptyList()
        val result = mutableListOf<TvInput>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optCleanString("id") ?: continue
            val label = obj.optCleanString("label") ?: id
            val connected = obj.optBoolean("connected", true)
            val appId = obj.optCleanString("appId")
            result.add(TvInput(id = id, label = label, connected = connected, appId = appId))
        }
        return result
    }

    fun parseChannels(payload: JSONObject): List<TvChannel> {
        val array = payload.optJSONArray("channelList") ?: return emptyList()
        val result = mutableListOf<TvChannel>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optCleanString("channelId") ?: continue
            val number = obj.optCleanString("channelNumber") ?: "?"
            val name = obj.optCleanString("channelName") ?: AppLocaleManager.tr(
                ru = "Канал $number",
                en = "Channel $number",
                fr = "Chaîne $number",
                es = "Canal $number",
                de = "Kanal $number",
                ar = "القناة $number",
                zhHant = "頻道 $number",
                ko = "채널 $number",
                ja = "チャンネル $number"
            )
            result.add(TvChannel(id = id, number = number, name = name))
        }
        return result
    }

    fun parseCurrentChannel(payload: JSONObject): TvChannel? {
        if (payload.has("returnValue") && !payload.optBoolean("returnValue", true)) return null
        val id = payload.optCleanString("channelId") ?: ""
        val number = payload.optCleanString("channelNumber") ?: ""
        val name = payload.optCleanString("channelName") ?: ""
        if (id.isEmpty() && number.isEmpty() && name.isEmpty()) return null
        return TvChannel(id = id, number = number, name = name)
    }

    fun parseVolume(payload: JSONObject): WebOsVolumeStatus? {
        // webOS returns volume under "volume" or inside "volumeStatus" depending on firmware version
        val statusObj = payload.optJSONObject("volumeStatus") ?: payload
        if (!statusObj.has("volume")) return null
        val volume = statusObj.optInt("volume", 0).coerceIn(0, 100)
        val muted = statusObj.optBoolean("muteStatus", statusObj.optBoolean("muted", false))
        val output = statusObj.optCleanString("soundOutput")
            ?: payload.optCleanString("soundOutput")
        return WebOsVolumeStatus(volume = volume, muted = muted, soundOutput = output)
    }

    fun parseSoundOutput(payload: JSONObject): String? {
        if (payload.has("returnValue") && !payload.optBoolean("returnValue", true)) return null
        return payload.optCleanString("soundOutput")
            ?: payload.optJSONObject("volumeStatus")?.optCleanString("soundOutput")
    }

    fun parseForegroundAppId(payload: JSONObject): String? {
        return payload.optCleanString("appId")
    }

    fun parseMediaPlayingState(payload: JSONObject, foregroundAppId: String? = null): Boolean? {
        return parseMediaPlaybackState(payload, foregroundAppId)?.let { it == MediaPlaybackState.PLAYING }
    }

    fun parseMediaPlaybackState(payload: JSONObject, foregroundAppId: String? = null): MediaPlaybackState? {
        if (payload.has("returnValue") && !payload.optBoolean("returnValue", true)) return null

        fun mapStateString(rawState: String): MediaPlaybackState? {
            return when (rawState.trim().lowercase()) {
                in ACTIVE_PLAY_STATES -> MediaPlaybackState.PLAYING
                in PAUSED_PLAY_STATES -> MediaPlaybackState.PAUSED
                in IDLE_PLAY_STATES -> MediaPlaybackState.IDLE
                else -> null
            }
        }

        if (payload.has("foregroundAppInfo")) {
            val arr = payload.optJSONArray("foregroundAppInfo")
            if (arr != null) {
                if (arr.length() == 0) return MediaPlaybackState.IDLE
                val allEntries = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let(::add)
                    }
                }
                val matchingEntries = if (!foregroundAppId.isNullOrBlank()) {
                    allEntries.filter { it.optString("appId") == foregroundAppId }
                        .ifEmpty { allEntries }
                } else {
                    allEntries
                }
                var resolved: MediaPlaybackState? = null
                for (entry in matchingEntries) {
                    val state = entry.optString("playState").ifBlank { entry.optString("playStateNow") }
                    val mapped = mapStateString(state)
                    if (mapped == MediaPlaybackState.PLAYING) return MediaPlaybackState.PLAYING
                    if (mapped != null) {
                        if (resolved == null || mapped == MediaPlaybackState.PAUSED) resolved = mapped
                    } else if (entry.optString("type").equals("media", ignoreCase = true) && resolved == null) {
                        resolved = MediaPlaybackState.IDLE
                    }
                }
                if (resolved != null) return resolved
            }
        }

        if (payload.has("acbs")) {
            val acbs = payload.optJSONArray("acbs")
            if (acbs != null) {
                if (acbs.length() == 0) return MediaPlaybackState.IDLE
                var resolved: MediaPlaybackState? = null
                for (i in 0 until acbs.length()) {
                    val entry = acbs.optJSONObject(i) ?: continue
                    val state = entry.optString("playStateNow").ifBlank { entry.optString("playState") }
                    val mapped = mapStateString(state)
                    if (mapped == MediaPlaybackState.PLAYING) return MediaPlaybackState.PLAYING
                    if (mapped != null && (resolved == null || mapped == MediaPlaybackState.PAUSED)) {
                        resolved = mapped
                    }
                }
                if (resolved != null) return resolved
            }
        }

        val topState = payload.optString("playState").ifBlank { payload.optString("playStateNow") }
        return mapStateString(topState)
    }

    private val ACTIVE_PLAY_STATES = setOf("playing", "start", "starting")
    private val PAUSED_PLAY_STATES = setOf("paused", "pause", "loaded")
    private val IDLE_PLAY_STATES = setOf("stopped", "stop", "unloaded", "idle", "none", "end", "eos")

    fun parseMediaTitle(payload: JSONObject, foregroundAppId: String? = null): String? {
        if (payload.has("returnValue") && !payload.optBoolean("returnValue", true)) return null
        val titleKeys = listOf("title", "mediaTitle", "contentTitle", "programName")

        fun extractTitle(obj: JSONObject): String? {
            return titleKeys.asSequence()
                .mapNotNull { obj.optCleanString(it) }
                .firstOrNull()
        }

        if (payload.has("foregroundAppInfo")) {
            val arr = payload.optJSONArray("foregroundAppInfo")
            if (arr != null) {
                val allEntries = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let(::add)
                    }
                }
                val matching = if (!foregroundAppId.isNullOrBlank()) {
                    allEntries.filter { it.optString("appId") == foregroundAppId }.ifEmpty { allEntries }
                } else {
                    allEntries
                }
                for (entry in matching) {
                    extractTitle(entry)?.let { return it }
                }
            }
        }
        return extractTitle(payload)
    }

    fun parseKeyboardFocus(payload: JSONObject): Boolean? {
        val focusObj = payload.optJSONObject("focusChanged") ?: return null
        return if (focusObj.has("focus")) focusObj.optBoolean("focus", false) else null
    }

    fun parseMacAddress(payload: JSONObject): String? {
        val candidates = listOf(
            payload.optJSONObject("wifiInfo")?.optString("macAddress"),
            payload.optJSONObject("wiredInfo")?.optString("macAddress"),
            payload.optJSONObject("wifi")?.optString("macAddress"),
            payload.optJSONObject("wired")?.optString("macAddress"),
            payload.optString("macAddress")
        )
        return candidates
            .asSequence()
            .filterNotNull()
            .map { it.trim().uppercase() }
            .firstOrNull { isValidNonZeroMac(it) }
    }

    fun parseWakeOnWifiEnabled(payload: JSONObject): Boolean? {
        if (payload.has("returnValue") && !payload.optBoolean("returnValue", true)) return null
        val wired = payload.optJSONObject("wired")
        if (wired != null &&
            wired.optString("state").equals("connected", ignoreCase = true) &&
            wired.has("isWakeOnLanEnabled") &&
            !wired.isNull("isWakeOnLanEnabled")
        ) {
            return wired.optBoolean("isWakeOnLanEnabled")
        }
        val wifi = payload.optJSONObject("wifi")
        if (wifi != null &&
            wifi.optString("state").equals("connected", ignoreCase = true) &&
            wifi.has("isWakeOnWifiEnabled") &&
            !wifi.isNull("isWakeOnWifiEnabled")
        ) {
            return wifi.optBoolean("isWakeOnWifiEnabled")
        }
        if (wifi != null && wifi.has("isWakeOnWifiEnabled") && !wifi.isNull("isWakeOnWifiEnabled")) {
            return wifi.optBoolean("isWakeOnWifiEnabled")
        }
        return null
    }

    fun parseSoftwareInfo(payload: JSONObject): String? {
        if (payload.has("returnValue") && !payload.optBoolean("returnValue", true)) return null
        val product = payload.optCleanString("product_name")
            ?: payload.optCleanString("productName")
        val major = payload.optCleanString("major_ver")
            ?: payload.optCleanString("majorVer")
        val minor = payload.optCleanString("minor_ver")
            ?: payload.optCleanString("minorVer")
        val ver = when {
            major != null && minor != null -> "$major.$minor"
            major != null -> major
            minor != null -> minor
            else -> null
        }
        val legacy = when {
            product != null && ver != null -> "$product ($ver)"
            product != null -> product
            else -> ver
        }
        if (legacy != null) return legacy

        val firmware = payload.optCleanString("firmwareVersion")
            ?: payload.optCleanString("firmware_version")
        val sdk = payload.optCleanString("sdkVersion")
            ?: payload.optCleanString("sdk_version")
        val board = payload.optCleanString("boardType")
            ?: payload.optCleanString("board_type")
        return when {
            sdk != null && firmware != null -> "webOS $sdk ($firmware)"
            firmware != null && board != null -> "$firmware ($board)"
            firmware != null -> firmware
            sdk != null -> "webOS $sdk"
            else -> board
        }
    }

    fun parseTvNetworkStatus(payload: JSONObject): WebOsTvNetworkStatus? {
        if (payload.has("returnValue") && !payload.optBoolean("returnValue", true)) return null
        fun parseInternetFlag(obj: JSONObject?): Boolean? {
            if (obj == null || !obj.has("onInternet") || obj.isNull("onInternet")) return null
            val raw = obj.opt("onInternet")
            return when (raw) {
                is Boolean -> raw
                is String -> when {
                    raw.equals("yes", ignoreCase = true) || raw.equals("true", ignoreCase = true) -> true
                    raw.equals("no", ignoreCase = true) || raw.equals("false", ignoreCase = true) -> false
                    else -> null
                }
                else -> null
            }
        }
        val wifi = payload.optJSONObject("wifi")
        val wired = payload.optJSONObject("wired")
        val wifiConnected = wifi?.optString("state")?.equals("connected", ignoreCase = true) == true
        val wiredConnected = wired?.optString("state")?.equals("connected", ignoreCase = true) == true
        val connectionType = when {
            wifiConnected -> "wifi"
            wiredConnected -> "wired"
            else -> null
        }
        val ifaceInternet = when (connectionType) {
            "wifi" -> parseInternetFlag(wifi)
            "wired" -> parseInternetFlag(wired)
            else -> parseInternetFlag(wifi) ?: parseInternetFlag(wired)
        }
        val fallbackInternet = if (payload.has("isInternetConnectionAvailable") &&
            !payload.isNull("isInternetConnectionAvailable")
        ) {
            payload.optBoolean("isInternetConnectionAvailable")
        } else {
            null
        }
        val onInternet = ifaceInternet ?: fallbackInternet
        if (connectionType == null && onInternet == null) return null
        return WebOsTvNetworkStatus(
            connectionType = connectionType,
            onInternet = onInternet
        )
    }

    private fun isValidNonZeroMac(mac: String): Boolean {
        if (!MAC_REGEX.matches(mac)) return false
        return mac != "00:00:00:00:00:00"
    }

    private val MAC_REGEX = Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$")

    fun mapPointerButtonName(key: RemoteKey): String? = when (key) {
        RemoteKey.UP -> "UP"
        RemoteKey.DOWN -> "DOWN"
        RemoteKey.LEFT -> "LEFT"
        RemoteKey.RIGHT -> "RIGHT"
        RemoteKey.OK -> "ENTER"
        RemoteKey.BACK -> "BACK"
        RemoteKey.HOME -> "HOME"
        RemoteKey.MENU -> "MENU"
        RemoteKey.INFO -> "INFO"
        RemoteKey.EXIT -> "EXIT"
        RemoteKey.VOLUME_UP -> "VOLUMEUP"
        RemoteKey.VOLUME_DOWN -> "VOLUMEDOWN"
        RemoteKey.MUTE -> "MUTE"
        RemoteKey.CHANNEL_UP -> "CHANNELUP"
        RemoteKey.CHANNEL_DOWN -> "CHANNELDOWN"
        RemoteKey.CHANNEL_LIST -> "LIST"
        RemoteKey.GUIDE -> "GUIDE"
        RemoteKey.PLAY -> "PLAY"
        RemoteKey.PAUSE -> "PAUSE"
        RemoteKey.STOP -> "STOP"
        RemoteKey.REWIND -> "REWIND"
        RemoteKey.FAST_FORWARD -> "FASTFORWARD"
        RemoteKey.NEXT_TRACK -> "GOTONEXT"
        RemoteKey.SUBTITLES -> "CC"
        RemoteKey.AUDIO_TRACK -> "AD"
        RemoteKey.RED -> "RED"
        RemoteKey.GREEN -> "GREEN"
        RemoteKey.YELLOW -> "YELLOW"
        RemoteKey.BLUE -> "BLUE"
        RemoteKey.NUM_0 -> "0"
        RemoteKey.NUM_1 -> "1"
        RemoteKey.NUM_2 -> "2"
        RemoteKey.NUM_3 -> "3"
        RemoteKey.NUM_4 -> "4"
        RemoteKey.NUM_5 -> "5"
        RemoteKey.NUM_6 -> "6"
        RemoteKey.NUM_7 -> "7"
        RemoteKey.NUM_8 -> "8"
        RemoteKey.NUM_9 -> "9"
        RemoteKey.POWER, RemoteKey.SOURCE, RemoteKey.LIVE_TV -> null
    }
}
