import Foundation

struct WebOsVolumeStatus: Equatable {
    let volume: Int
    let muted: Bool
    var soundOutput: String? = nil
}

struct WebOsSystemInfo: Equatable {
    var modelName: String? = nil
    var serialNumber: String? = nil
    var receiverType: String? = nil
    var brandName: String? = nil
}

struct WebOsTvNetworkStatus: Equatable {
    var connectionType: String? = nil
    var onInternet: Bool? = nil
}

enum WebOsAudioOutputs {
    static var standardOptions: [AudioOutputOption] {
        [
            AudioOutputOption(
                id: "tv_speaker",
                label: AppLocaleManager.tr(
                    ru: "Динамики ТВ",
                    en: "TV Speaker",
                    fr: "Haut-parleurs TV",
                    es: "Altavoces TV",
                    de: "TV-Lautsprecher",
                    ar: "سماعات التلفاز",
                    zhHant: "電視揚聲器",
                    ko: "TV 스피커",
                    ja: "テレビスピーカー"
                )
            ),
            AudioOutputOption(
                id: "headphone",
                label: AppLocaleManager.tr(
                    ru: "AUX 3.5 мм",
                    en: "AUX 3.5 mm",
                    fr: "AUX 3,5 mm",
                    es: "AUX 3,5 mm",
                    de: "AUX 3,5 mm",
                    ar: "AUX 3.5 مم",
                    zhHant = "AUX 3.5 mm",
                    ko = "AUX 3.5 mm",
                    ja = "AUX 3.5 mm"
                )
            ),
            AudioOutputOption(id: "bt_soundbar", label: "Bluetooth"),
            AudioOutputOption(id: "external_arc", label: "HDMI ARC"),
            AudioOutputOption(
                id: "external_optical",
                label: AppLocaleManager.tr(
                    ru: "Оптика (Optical)",
                    en: "Optical",
                    fr: "Optique (Optical)",
                    es: "Óptico (Optical)",
                    de: "Optisch (Optical)",
                    ar: "بصري (Optical)",
                    zhHant = "光纖 (Optical)",
                    ko: "광출력 (Optical)",
                    ja = "光デジタル (Optical)"
                )
            ),
            AudioOutputOption(
                id: "lineout",
                label: AppLocaleManager.tr(
                    ru: "Линейный выход (Line Out)",
                    en: "Line Out",
                    fr: "Sortie ligne (Line Out)",
                    es: "Salida de línea (Line Out)",
                    de: "Line-Out",
                    ar: "مخرج خطي (Line Out)",
                    zhHant = "線路輸出 (Line Out)",
                    ko = "라인 출력 (Line Out)",
                    ja = "ライン出力 (Line Out)"
                )
            ),
            AudioOutputOption(
                id: "tv_speaker_headphone",
                label: AppLocaleManager.tr(
                    ru: "Динамики ТВ + AUX 3.5 мм",
                    en: "TV Speaker + AUX 3.5 mm",
                    fr: "Haut-parleurs TV + AUX 3,5 mm",
                    es: "Altavoces TV + AUX 3,5 mm",
                    de: "TV-Lautsprecher + AUX 3,5 mm",
                    ar: "سماعات التلفاز + AUX 3.5 مم",
                    zhHant = "電視揚聲器 + AUX 3.5 mm",
                    ko = "TV 스피커 + AUX 3.5 mm",
                    ja = "テレビスピーカー + AUX 3.5 mm"
                )
            ),
            AudioOutputOption(
                id: "tv_external_speaker",
                label: AppLocaleManager.tr(
                    ru: "Динамики ТВ + Оптика",
                    en: "TV Speaker + Optical",
                    fr: "Haut-parleurs TV + Optique",
                    es: "Altavoces TV + Óptico",
                    de: "TV-Lautsprecher + Optisch",
                    ar: "سماعات التلفاز + بصري",
                    zhHant = "電視揚聲器 + 光纖",
                    ko = "TV 스피커 + 광출력",
                    ja = "テレビスピーカー + 光デジタル"
                )
            )
        ]
    }

    static func labelFor(_ id: String?) -> String {
        guard let clean = id?.trimmingCharacters(in: .whitespacesAndNewlines), !clean.isEmpty else {
            return AppLocaleManager.tr(
                ru: "Не определено",
                en: "Unknown",
                fr: "Inconnu",
                es: "Desconocido",
                de: "Unbekannt",
                ar: "غير معروف",
                zhHant: "未知",
                ko: "알 수 없음",
                ja: "不明"
            )
        }
        return standardOptions.first(where: { $0.id == clean })?.label
            ?? (AudioPresetLogic.isBluetoothOutput(clean) ? "Bluetooth" : clean)
    }

    static func optionsIncluding(_ currentId: String?) -> [AudioOutputOption] {
        let current = standardOptions
        guard let id = currentId?.trimmingCharacters(in: .whitespacesAndNewlines),
              !id.isEmpty,
              !current.contains(where: { $0.id == id }) else {
            return current
        }
        let extraLabel = AudioPresetLogic.isBluetoothOutput(id)
            ? "Bluetooth (\(id))"
            : AppLocaleManager.tr(
                ru: "Выход ТВ (\(id))",
                en: "TV Output (\(id))",
                fr: "Sortie TV (\(id))",
                es: "Salida del TV (\(id))",
                de: "TV-Ausgang (\(id))",
                ar: "مخرج التلفاز (\(id))",
                zhHant: "電視輸出 (\(id))",
                ko: "TV 출력 (\(id))",
                ja: "テレビ出力 (\(id))"
            )
        return current + [
            AudioOutputOption(
                id: id,
                label: extraLabel
            )
        ]
    }
}

enum WebOsProtocol {
    static let permissions: [String] = [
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
    ]

    private static let activePlayStates: Set<String> = ["playing", "start", "starting"]
    private static let pausedPlayStates: Set<String> = ["paused", "pause", "loaded"]
    private static let idlePlayStates: Set<String> = ["stopped", "stop", "unloaded", "idle", "none", "end", "eos"]

    private static let macRegex = try! NSRegularExpression(
        pattern: "^[0-9A-F]{2}(:[0-9A-F]{2}){5}$",
        options: []
    )

    static func buildRegisterMessage(
        id: String,
        clientKey: String?,
        appId: String = BrandConfig.webOsAppId,
        vendorId: String = BrandConfig.webOsVendorId,
        appName: String = BrandConfig.appDisplayName,
        vendorName: String = BrandConfig.brandName.isEmpty ? BrandConfig.appDisplayName : BrandConfig.brandName
    ) -> String {
        let manifest: [String: Any] = [
            "manifestVersion": 1,
            "appId": appId,
            "vendorId": vendorId,
            "localizedAppNames": ["": appName],
            "localizedVendorNames": ["": vendorName],
            "permissions": permissions,
            "signatures": [
                [
                    "signatureVersion": 1,
                    "signature": "eyJhbGdvcml0aG0iOiJSU0EtU0hBMjU2Iiwia2V5SWQiOiJ0ZXN0LXNpZ25pbmctY2VydCIsInNpZ25hdHVyZVZlcnNpb24iOjF9"
                ]
            ]
        ]

        var payload: [String: Any] = [
            "forcePairing": false,
            "pairingType": "PROMPT",
            "manifest": manifest
        ]
        if let key = clientKey?.trimmingCharacters(in: .whitespacesAndNewlines), !key.isEmpty {
            payload["client-key"] = key
        }

        let root: [String: Any] = [
            "id": id,
            "type": "register",
            "payload": payload
        ]
        return encodeJsonString(root)
    }

    static func buildRequestMessage(
        id: String,
        uri: String,
        payload: [String: Any] = [:],
        type: String = "request"
    ) -> String {
        let root: [String: Any] = [
            "id": id,
            "type": type,
            "uri": uri,
            "payload": payload
        ]
        return encodeJsonString(root)
    }

    static func buildYouTubeVideoPayload(videoId: String, playlistId: String? = nil) -> [String: Any] {
        let cleanId = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanList = playlistId?.trimmingCharacters(in: .whitespacesAndNewlines)
        let target: String
        if let cleanList, !cleanList.isEmpty {
            target = "v=\(cleanId)&list=\(cleanList)"
        } else {
            target = "v=\(cleanId)"
        }
        return [
            "id": "youtube.leanback.v4",
            "params": [
                "contentTarget": target
            ]
        ]
    }

    static func buildStoreLaunchPayload(appId: String) -> [String: Any] {
        [
            "id": "com.webos.app.discovery",
            "params": [
                "query": "category/GAME_APPS/\(appId.trimmingCharacters(in: .whitespacesAndNewlines))"
            ]
        ]
    }

    static func buildBrowserUrlPayload(url: String) -> [String: Any] {
        [
            "id": "com.webos.app.browser",
            "params": [
                "target": url.trimmingCharacters(in: .whitespacesAndNewlines)
            ]
        ]
    }

    static func parseSystemInfo(_ payload: [String: Any]) -> WebOsSystemInfo {
        func clean(_ key: String) -> String? {
            guard let val = (payload[key] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
                  !val.isEmpty else {
                return nil
            }
            return val
        }

        let brand = ["brandName", "manufacturer", "maker"].compactMap(clean).first
        return WebOsSystemInfo(
            modelName: clean("modelName"),
            serialNumber: clean("serialNumber"),
            receiverType: clean("receiverType"),
            brandName: brand
        )
    }

    static func parseSystemSettings(_ payload: [String: Any]) -> [String: String]? {
        if let ret = payload["returnValue"] as? Bool, !ret {
            return nil
        }
        guard let settingsObj = payload["settings"] as? [String: Any] else { return nil }
        var result: [String: String] = [:]
        for (key, rawVal) in settingsObj {
            if rawVal is NSNull { continue }
            let str: String
            if let num = rawVal as? NSNumber, CFGetTypeID(num) == CFBooleanGetTypeID() {
                str = num.boolValue ? "true" : "false"
            } else {
                str = "\(rawVal)".trimmingCharacters(in: .whitespacesAndNewlines)
            }
            if !str.isEmpty && str.caseInsensitiveCompare("null") != .orderedSame {
                result[key] = str
            }
        }
        return result
    }

    static func parseLaunchPoints(_ payload: [String: Any]) -> [TvApp] {
        guard let array = payload["launchPoints"] as? [[String: Any]] else { return [] }
        var result: [TvApp] = []
        var seenIds: Set<String> = []
        for obj in array {
            let id = (obj["id"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let title = (obj["title"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            if id.isEmpty || title.isEmpty { continue }
            if id.hasPrefix("com.webos.app.universalqcard") { continue }
            guard seenIds.insert(id).inserted else { continue }

            let largeIcon = (obj["largeIcon"] as? String).flatMap {
                ($0.hasPrefix("http://") || $0.hasPrefix("https://")) ? $0 : nil
            }
            let smallIcon = (obj["icon"] as? String).flatMap {
                ($0.hasPrefix("http://") || $0.hasPrefix("https://")) ? $0 : nil
            }
            let icon = largeIcon ?? smallIcon
            let isSystem = (obj["systemApp"] as? Bool) ?? false
            result.append(TvApp(id: id, title: title, iconUrl: icon, isSystem: isSystem))
        }
        return result
    }

    static func parseInputs(_ payload: [String: Any]) -> [TvInput] {
        guard let array = payload["devices"] as? [[String: Any]] else { return [] }
        var result: [TvInput] = []
        for obj in array {
            let id = (obj["id"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            if id.isEmpty { continue }
            let rawLabel = (obj["label"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let label = rawLabel.isEmpty ? id : rawLabel
            let connected = (obj["connected"] as? Bool) ?? true
            let rawAppId = (obj["appId"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
            let appId = (rawAppId?.isEmpty == false) ? rawAppId : nil
            result.append(TvInput(id: id, label: label, connected: connected, appId: appId))
        }
        return result
    }

    static func parseChannels(_ payload: [String: Any]) -> [TvChannel] {
        guard let array = payload["channelList"] as? [[String: Any]] else { return [] }
        var result: [TvChannel] = []
        for obj in array {
            let id = (obj["channelId"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            if id.isEmpty { continue }
            let rawNum = (obj["channelNumber"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let number = rawNum.isEmpty ? "?" : rawNum
            let rawName = (obj["channelName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let name = rawName.isEmpty
                ? AppLocaleManager.tr(
                    ru: "Канал \(number)",
                    en: "Channel \(number)",
                    fr: "Chaîne \(number)",
                    es: "Canal \(number)",
                    de: "Kanal \(number)",
                    ar: "القناة \(number)",
                    zhHant: "頻道 \(number)",
                    ko: "채널 \(number)",
                    ja: "チャンネル \(number)"
                )
                : rawName
            result.append(TvChannel(id: id, number: number, name: name))
        }
        return result
    }

    static func parseCurrentChannel(_ payload: [String: Any]) -> TvChannel? {
        if let ret = payload["returnValue"] as? Bool, !ret { return nil }
        let id = (payload["channelId"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let number = (payload["channelNumber"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let name = (payload["channelName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if id.isEmpty && number.isEmpty && name.isEmpty { return nil }
        return TvChannel(id: id, number: number, name: name)
    }

    static func parseVolume(_ payload: [String: Any]) -> WebOsVolumeStatus? {
        let statusObj = (payload["volumeStatus"] as? [String: Any]) ?? payload
        guard let volumeVal = statusObj["volume"] else { return nil }
        let intVol: Int
        if let v = volumeVal as? Int {
            intVol = v
        } else if let n = volumeVal as? NSNumber {
            intVol = n.intValue
        } else {
            return nil
        }
        let clamped = min(max(intVol, 0), 100)
        let muted = (statusObj["muteStatus"] as? Bool) ?? (statusObj["muted"] as? Bool) ?? false
        let rawOut1 = (statusObj["soundOutput"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        let rawOut2 = (payload["soundOutput"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        let output = (rawOut1?.isEmpty == false ? rawOut1 : nil) ?? (rawOut2?.isEmpty == false ? rawOut2 : nil)
        return WebOsVolumeStatus(volume: clamped, muted: muted, soundOutput: output)
    }

    static func parseSoundOutput(_ payload: [String: Any]) -> String? {
        if let ret = payload["returnValue"] as? Bool, !ret { return nil }
        if let direct = (payload["soundOutput"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
           !direct.isEmpty {
            return direct
        }
        if let status = payload["volumeStatus"] as? [String: Any],
           let nested = (status["soundOutput"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
           !nested.isEmpty {
            return nested
        }
        return nil
    }

    static func parseForegroundAppId(_ payload: [String: Any]) -> String? {
        guard let appId = (payload["appId"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
              !appId.isEmpty else {
            return nil
        }
        return appId
    }

    static func parseMediaPlayingState(_ payload: [String: Any], foregroundAppId: String? = nil) -> Bool? {
        parseMediaPlaybackState(payload, foregroundAppId: foregroundAppId).map { $0 == .playing }
    }

    static func parseMediaPlaybackState(_ payload: [String: Any], foregroundAppId: String? = nil) -> MediaPlaybackState? {
        if let ret = payload["returnValue"] as? Bool, !ret { return nil }

        func mapStateString(_ rawState: String?) -> MediaPlaybackState? {
            let clean = (rawState ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            if activePlayStates.contains(clean) { return .playing }
            if pausedPlayStates.contains(clean) { return .paused }
            if idlePlayStates.contains(clean) { return .idle }
            return nil
        }

        if let arr = payload["foregroundAppInfo"] as? [[String: Any]] {
            if arr.isEmpty { return .idle }
            let matching: [[String: Any]]
            if let fg = foregroundAppId?.trimmingCharacters(in: .whitespacesAndNewlines), !fg.isEmpty {
                let filtered = arr.filter { ($0["appId"] as? String) == fg }
                matching = filtered.isEmpty ? arr : filtered
            } else {
                matching = arr
            }

            var resolved: MediaPlaybackState? = nil
            for entry in matching {
                let ps1 = (entry["playState"] as? String) ?? ""
                let ps2 = (entry["playStateNow"] as? String) ?? ""
                let state = ps1.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? ps2 : ps1
                if let mapped = mapStateString(state) {
                    if mapped == .playing { return .playing }
                    if resolved == nil || mapped == .paused { resolved = mapped }
                } else if (entry["type"] as? String)?.caseInsensitiveCompare("media") == .orderedSame && resolved == nil {
                    resolved = .idle
                }
            }
            if let resolved { return resolved }
        }

        if let acbs = payload["acbs"] as? [[String: Any]] {
            if acbs.isEmpty { return .idle }
            var resolved: MediaPlaybackState? = nil
            for entry in acbs {
                let ps1 = (entry["playStateNow"] as? String) ?? ""
                let ps2 = (entry["playState"] as? String) ?? ""
                let state = ps1.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? ps2 : ps1
                if let mapped = mapStateString(state) {
                    if mapped == .playing { return .playing }
                    if resolved == nil || mapped == .paused { resolved = mapped }
                }
            }
            if let resolved { return resolved }
        }

        let top1 = (payload["playState"] as? String) ?? ""
        let top2 = (payload["playStateNow"] as? String) ?? ""
        let topState = top1.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? top2 : top1
        return mapStateString(topState)
    }

    static func parseMediaTitle(_ payload: [String: Any], foregroundAppId: String? = nil) -> String? {
        if let ret = payload["returnValue"] as? Bool, !ret { return nil }
        let titleKeys = ["title", "mediaTitle", "contentTitle", "programName"]

        func extractTitle(_ obj: [String: Any]) -> String? {
            for k in titleKeys {
                if let val = (obj[k] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
                   !val.isEmpty {
                    return val
                }
            }
            return nil
        }

        if let arr = payload["foregroundAppInfo"] as? [[String: Any]] {
            let matching: [[String: Any]]
            if let fg = foregroundAppId?.trimmingCharacters(in: .whitespacesAndNewlines), !fg.isEmpty {
                let filtered = arr.filter { ($0["appId"] as? String) == fg }
                matching = filtered.isEmpty ? arr : filtered
            } else {
                matching = arr
            }
            for entry in matching {
                if let t = extractTitle(entry) { return t }
            }
        }
        return extractTitle(payload)
    }

    static func parseKeyboardFocus(_ payload: [String: Any]) -> Bool? {
        guard let focusObj = payload["focusChanged"] as? [String: Any],
              let focus = focusObj["focus"] as? Bool else {
            return nil
        }
        return focus
    }

    static func parseMacAddress(_ payload: [String: Any]) -> String? {
        let candidates: [String?] = [
            (payload["wifiInfo"] as? [String: Any])?["macAddress"] as? String,
            (payload["wiredInfo"] as? [String: Any])?["macAddress"] as? String,
            (payload["wifi"] as? [String: Any])?["macAddress"] as? String,
            (payload["wired"] as? [String: Any])?["macAddress"] as? String,
            payload["macAddress"] as? String
        ]
        for raw in candidates {
            guard let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines).uppercased(),
                  isValidNonZeroMac(trimmed) else { continue }
            return trimmed
        }
        return nil
    }

    static func parseWakeOnWifiEnabled(_ payload: [String: Any]) -> Bool? {
        if let ret = payload["returnValue"] as? Bool, !ret { return nil }
        if let wired = payload["wired"] as? [String: Any],
           let state = wired["state"] as? String,
           state.caseInsensitiveCompare("connected") == .orderedSame,
           let val = wired["isWakeOnLanEnabled"] as? Bool {
            return val
        }
        if let wifi = payload["wifi"] as? [String: Any],
           let state = wifi["state"] as? String,
           state.caseInsensitiveCompare("connected") == .orderedSame,
           let val = wifi["isWakeOnWifiEnabled"] as? Bool {
            return val
        }
        if let wifi = payload["wifi"] as? [String: Any],
           let val = wifi["isWakeOnWifiEnabled"] as? Bool {
            return val
        }
        return nil
    }

    static func parseSoftwareInfo(_ payload: [String: Any]) -> String? {
        if let ret = payload["returnValue"] as? Bool, !ret { return nil }
        func clean(_ key: String) -> String? {
            guard let val = (payload[key] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
                  !val.isEmpty,
                  val.caseInsensitiveCompare("null") != .orderedSame else {
                return nil
            }
            return val
        }
        let product = clean("product_name") ?? clean("productName")
        let major = clean("major_ver") ?? clean("majorVer")
        let minor = clean("minor_ver") ?? clean("minorVer")
        let ver: String?
        if let major, let minor {
            ver = "\(major).\(minor)"
        } else {
            ver = major ?? minor
        }
        if let product, let ver {
            return "\(product) (\(ver))"
        }
        if let legacy = product ?? ver {
            return legacy
        }

        let firmware = clean("firmwareVersion") ?? clean("firmware_version")
        let sdk = clean("sdkVersion") ?? clean("sdk_version")
        let board = clean("boardType") ?? clean("board_type")
        if let sdk, let firmware {
            return "webOS \(sdk) (\(firmware))"
        }
        if let firmware, let board {
            return "\(firmware) (\(board))"
        }
        if let firmware { return firmware }
        if let sdk { return "webOS \(sdk)" }
        return board
    }

    static func parseTvNetworkStatus(_ payload: [String: Any]) -> WebOsTvNetworkStatus? {
        if let ret = payload["returnValue"] as? Bool, !ret { return nil }
        func parseInternetFlag(_ dict: [String: Any]?) -> Bool? {
            guard let dict, let raw = dict["onInternet"], !(raw is NSNull) else { return nil }
            if let b = raw as? Bool { return b }
            if let s = (raw as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) {
                if s.caseInsensitiveCompare("yes") == .orderedSame || s.caseInsensitiveCompare("true") == .orderedSame {
                    return true
                }
                if s.caseInsensitiveCompare("no") == .orderedSame || s.caseInsensitiveCompare("false") == .orderedSame {
                    return false
                }
            }
            return nil
        }

        let wifi = payload["wifi"] as? [String: Any]
        let wired = payload["wired"] as? [String: Any]
        let wifiConnected = (wifi?["state"] as? String)?.caseInsensitiveCompare("connected") == .orderedSame
        let wiredConnected = (wired?["state"] as? String)?.caseInsensitiveCompare("connected") == .orderedSame
        let connectionType: String? = wifiConnected ? "wifi" : (wiredConnected ? "wired" : nil)
        let ifaceInternet: Bool?
        switch connectionType {
        case "wifi": ifaceInternet = parseInternetFlag(wifi)
        case "wired": ifaceInternet = parseInternetFlag(wired)
        default: ifaceInternet = parseInternetFlag(wifi) ?? parseInternetFlag(wired)
        }
        let fallbackInternet = payload["isInternetConnectionAvailable"] as? Bool
        let onInternet = ifaceInternet ?? fallbackInternet
        guard connectionType != nil || onInternet != nil else { return nil }
        return WebOsTvNetworkStatus(connectionType: connectionType, onInternet: onInternet)
    }

    private static func isValidNonZeroMac(_ mac: String) -> Bool {
        let range = NSRange(mac.startIndex..<mac.endIndex, in: mac)
        guard macRegex.firstMatch(in: mac, options: [], range: range) != nil else { return false }
        return mac != "00:00:00:00:00:00"
    }

    static func mapPointerButtonName(_ key: RemoteKey) -> String? {
        switch key {
        case .up: return "UP"
        case .down: return "DOWN"
        case .left: return "LEFT"
        case .right: return "RIGHT"
        case .ok: return "ENTER"
        case .back: return "BACK"
        case .home: return "HOME"
        case .menu: return "MENU"
        case .info: return "INFO"
        case .exit: return "EXIT"
        case .volumeUp: return "VOLUMEUP"
        case .volumeDown: return "VOLUMEDOWN"
        case .mute: return "MUTE"
        case .channelUp: return "CHANNELUP"
        case .channelDown: return "CHANNELDOWN"
        case .channelList: return "LIST"
        case .guide: return "GUIDE"
        case .play: return "PLAY"
        case .pause: return "PAUSE"
        case .stop: return "STOP"
        case .rewind: return "REWIND"
        case .fastForward: return "FASTFORWARD"
        case .nextTrack: return "GOTONEXT"
        case .subtitles: return "CC"
        case .audioTrack: return "AD"
        case .red: return "RED"
        case .green: return "GREEN"
        case .yellow: return "YELLOW"
        case .blue: return "BLUE"
        case .num0: return "0"
        case .num1: return "1"
        case .num2: return "2"
        case .num3: return "3"
        case .num4: return "4"
        case .num5: return "5"
        case .num6: return "6"
        case .num7: return "7"
        case .num8: return "8"
        case .num9: return "9"
        case .power, .source, .liveTv: return nil
        }
    }

    private static func encodeJsonString(_ dict: [String: Any]) -> String {
        guard let data = try? JSONSerialization.data(withJSONObject: dict, options: []),
              let str = String(data: data, encoding: .utf8) else {
            return "{}"
        }
        return str
    }
}
