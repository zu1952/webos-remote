import XCTest
@testable import SmartTVRemote

final class WebOsProtocolTests: XCTestCase {
    private func jsonDict(_ raw: String) throws -> [String: Any] {
        let data = try XCTUnwrap(raw.data(using: .utf8))
        return try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any])
    }

    func testBuildRegisterMessageIncludesClientKeyAndCustomBrandWhenProvided() throws {
        let raw = WebOsProtocol.buildRegisterMessage(
            id: "reg_1",
            clientKey: "abc-123",
            appId: "dev.zu1952.webosremote",
            vendorId: "dev.zu1952",
            appName: "webOS Remote",
            vendorName: "AcmeTV"
        )
        let json = try jsonDict(raw)
        XCTAssertEqual("register", json["type"] as? String)
        let payload = try XCTUnwrap(json["payload"] as? [String: Any])
        XCTAssertEqual("PROMPT", payload["pairingType"] as? String)
        XCTAssertEqual("abc-123", payload["client-key"] as? String)
        let manifest = try XCTUnwrap(payload["manifest"] as? [String: Any])
        XCTAssertEqual("dev.zu1952.webosremote", manifest["appId"] as? String)
        XCTAssertEqual("dev.zu1952", manifest["vendorId"] as? String)
        XCTAssertEqual("webOS Remote", (manifest["localizedAppNames"] as? [String: String])?[""])
        XCTAssertEqual("AcmeTV", (manifest["localizedVendorNames"] as? [String: String])?[""])
        XCTAssertTrue((manifest["permissions"] as? [String])?.count ?? 0 > 10)
    }

    func testParsesSystemInfoWithSerialAndReceiverType() throws {
        let payload = try jsonDict("""
        {
          "returnValue": true,
          "receiverType": "DVB",
          "modelName": "65HUB1",
          "serialNumber": "SKJY107",
          "manufacturer": "AcmeTV"
        }
        """)
        let info = WebOsProtocol.parseSystemInfo(payload)
        XCTAssertEqual("65HUB1", info.modelName)
        XCTAssertEqual("SKJY107", info.serialNumber)
        XCTAssertEqual("DVB", info.receiverType)
        XCTAssertEqual("AcmeTV", info.brandName)

        let empty = WebOsProtocol.parseSystemInfo(["returnValue": true])
        XCTAssertNil(empty.modelName)
        XCTAssertNil(empty.serialNumber)
        XCTAssertNil(empty.receiverType)
        XCTAssertNil(empty.brandName)
    }

    func testParsesLaunchPointsAndInputsAndChannels() throws {
        let appsJson = try jsonDict("""
        {
          "launchPoints": [
            {
              "id": "youtube.leanback.v4",
              "title": "YouTube",
              "icon": "https://192.168.8.33:3001/yt_80.png",
              "largeIcon": "https://192.168.8.33:3001/yt_130.png"
            },
            {"id": "youtube.leanback.v4", "title": "YouTube Duplicate"},
            {"id": "com.webos.app.universalqcard1", "title": "Seasonal Event"},
            {"id": "", "title": "EmptyId"}
          ]
        }
        """)
        let apps = WebOsProtocol.parseLaunchPoints(appsJson)
        XCTAssertEqual(1, apps.count)
        XCTAssertEqual("YouTube", apps.first?.title)
        XCTAssertEqual("https://192.168.8.33:3001/yt_130.png", apps.first?.iconUrl)

        let inputsJson = try jsonDict("""
        {
          "devices": [
            {"id": "HDMI_1", "label": "HDMI 1", "connected": true, "appId": "com.webos.app.hdmi1"},
            {"id": "HDMI_2", "label": "PlayStation", "connected": false, "appId": "com.webos.app.hdmi2"}
          ]
        }
        """)
        let inputs = WebOsProtocol.parseInputs(inputsJson)
        XCTAssertEqual(2, inputs.count)
        XCTAssertEqual("PlayStation", inputs[1].label)
        XCTAssertFalse(inputs[1].connected)

        let channelsJson = try jsonDict("""
        {
          "channelList": [
            {"channelId": "ch_1", "channelNumber": "1", "channelName": "First HD"}
          ]
        }
        """)
        let channels = WebOsProtocol.parseChannels(channelsJson)
        XCTAssertEqual(1, channels.count)
        XCTAssertEqual("1", channels[0].number)

        let currentCh = try XCTUnwrap(
            WebOsProtocol.parseCurrentChannel([
                "returnValue": true,
                "channelId": "ch_5",
                "channelNumber": "5",
                "channelName": "Channel Five"
            ])
        )
        XCTAssertEqual("ch_5", currentCh.id)
        XCTAssertEqual("5", currentCh.number)
        XCTAssertEqual("Channel Five", currentCh.name)
        XCTAssertNil(WebOsProtocol.parseCurrentChannel(["returnValue": false, "channelId": "ch_5"]))
    }

    func testParsesVolumeBothLegacyAndNestedFormats() throws {
        let flat = try XCTUnwrap(WebOsProtocol.parseVolume(["volume": 24, "muted": true, "soundOutput": "tv_speaker"]))
        XCTAssertEqual(24, flat.volume)
        XCTAssertTrue(flat.muted)
        XCTAssertEqual("tv_speaker", flat.soundOutput)

        let nested = try XCTUnwrap(
            WebOsProtocol.parseVolume(["volumeStatus": ["volume": 42, "muteStatus": false, "soundOutput": "headphone"]])
        )
        XCTAssertEqual(42, nested.volume)
        XCTAssertFalse(nested.muted)
        XCTAssertEqual("headphone", nested.soundOutput)
    }

    func testParsesSoundOutputFromDirectAndNestedPayloads() {
        XCTAssertEqual("headphone", WebOsProtocol.parseSoundOutput(["returnValue": true, "soundOutput": "headphone"]))
        XCTAssertEqual(
            "bt_soundbar",
            WebOsProtocol.parseSoundOutput(["returnValue": true, "volumeStatus": ["volume": 15, "soundOutput": "bt_soundbar"]])
        )
        XCTAssertNil(WebOsProtocol.parseSoundOutput(["returnValue": false, "soundOutput": "tv_speaker"]))
        XCTAssertNil(WebOsProtocol.parseSoundOutput(["returnValue": true, "soundOutput": ""]))
    }

    func testMapsPointerKeys() {
        XCTAssertEqual("ENTER", WebOsProtocol.mapPointerButtonName(.ok))
        XCTAssertEqual("BACK", WebOsProtocol.mapPointerButtonName(.back))
        XCTAssertEqual("CC", WebOsProtocol.mapPointerButtonName(.subtitles))
        XCTAssertEqual("LIST", WebOsProtocol.mapPointerButtonName(.channelList))
        XCTAssertEqual("GUIDE", WebOsProtocol.mapPointerButtonName(.guide))
        XCTAssertEqual("GOTONEXT", WebOsProtocol.mapPointerButtonName(.nextTrack))
    }

    func testBuildsPayloadsAndParsesSystemSettings() throws {
        let ytPayload = WebOsProtocol.buildYouTubeVideoPayload(videoId: "dQw4w9WgXcQ")
        XCTAssertEqual("youtube.leanback.v4", ytPayload["id"] as? String)
        XCTAssertEqual("v=dQw4w9WgXcQ", (ytPayload["params"] as? [String: Any])?["contentTarget"] as? String)

        let ytPlaylistPayload = WebOsProtocol.buildYouTubeVideoPayload(videoId: "dQw4w9WgXcQ", playlistId: "PL_123")
        XCTAssertEqual("youtube.leanback.v4", ytPlaylistPayload["id"] as? String)
        XCTAssertEqual("v=dQw4w9WgXcQ&list=PL_123", (ytPlaylistPayload["params"] as? [String: Any])?["contentTarget"] as? String)

        let storePayload = WebOsProtocol.buildStoreLaunchPayload(appId: "com.685631.3411")
        XCTAssertEqual("com.webos.app.discovery", storePayload["id"] as? String)
        XCTAssertEqual("category/GAME_APPS/com.685631.3411", (storePayload["params"] as? [String: Any])?["query"] as? String)

        let browserPayload = WebOsProtocol.buildBrowserUrlPayload(url: "http://192.168.8.10:12345/?pattern=gray")
        XCTAssertEqual("com.webos.app.browser", browserPayload["id"] as? String)
        XCTAssertEqual("http://192.168.8.10:12345/?pattern=gray", (browserPayload["params"] as? [String: Any])?["target"] as? String)

        let parsed = try XCTUnwrap(
            WebOsProtocol.parseSystemSettings(["returnValue": true, "settings": ["pictureMode": "cinema", "backlight": 80, "eyeComfortMode": true, "hdr": false]])
        )
        XCTAssertEqual("cinema", parsed["pictureMode"])
        XCTAssertEqual("80", parsed["backlight"])
        XCTAssertEqual("true", parsed["eyeComfortMode"])
        XCTAssertEqual("false", parsed["hdr"])
        XCTAssertNil(WebOsProtocol.parseSystemSettings(["returnValue": false, "errorText": "401"]))
    }

    func testParsesValidMacAddresses() {
        XCTAssertEqual("AA:BB:CC:11:22:33", WebOsProtocol.parseMacAddress(["wifiInfo": ["macAddress": "aa:bb:cc:11:22:33"]]))
        XCTAssertEqual("10:20:30:40:50:60", WebOsProtocol.parseMacAddress(["wiredInfo": ["macAddress": "10:20:30:40:50:60"]]))
        XCTAssertNil(WebOsProtocol.parseMacAddress(["wifiInfo": ["macAddress": "00:00:00:00:00:00"]]))
    }

    func testParsesMediaPlaybackStateAndTitle() {
        let playing: [String: Any] = [
            "returnValue": true,
            "foregroundAppInfo": [["appId": "youtube.leanback.v4", "type": "media", "playState": "playing"]]
        ]
        XCTAssertEqual(true, WebOsProtocol.parseMediaPlayingState(playing, foregroundAppId: "youtube.leanback.v4"))
        XCTAssertEqual(.playing, WebOsProtocol.parseMediaPlaybackState(playing, foregroundAppId: "youtube.leanback.v4"))

        for state in ["paused", "stopped", "unloaded"] {
            let payload: [String: Any] = [
                "returnValue": true,
                "foregroundAppInfo": [["appId": "youtube.leanback.v4", "type": "media", "playState": state]]
            ]
            XCTAssertEqual(false, WebOsProtocol.parseMediaPlayingState(payload, foregroundAppId: "youtube.leanback.v4"))
        }

        let empty: [String: Any] = ["returnValue": true, "foregroundAppInfo": [[String: Any]]()]
        XCTAssertEqual(.idle, WebOsProtocol.parseMediaPlaybackState(empty, foregroundAppId: "youtube.leanback.v4"))

        let withTitle: [String: Any] = [
            "returnValue": true,
            "foregroundAppInfo": [["appId": "com.webos.app.photovideo", "title": "Family Trip.mp4", "playState": "playing"]]
        ]
        XCTAssertEqual("Family Trip.mp4", WebOsProtocol.parseMediaTitle(withTitle, foregroundAppId: "com.webos.app.photovideo"))
        XCTAssertNil(WebOsProtocol.parseMediaTitle(["returnValue": false, "title": "Ignored"]))
    }

    func testParsesWakeOnWifiEnabled() {
        let disabled: [String: Any] = [
            "returnValue": true,
            "wifi": ["state": "connected", "isWakeOnWifiEnabled": false],
            "wired": ["state": "disconnected"]
        ]
        XCTAssertEqual(false, WebOsProtocol.parseWakeOnWifiEnabled(disabled))

        let enabled: [String: Any] = [
            "returnValue": true,
            "wifi": ["state": "connected", "isWakeOnWifiEnabled": true]
        ]
        XCTAssertEqual(true, WebOsProtocol.parseWakeOnWifiEnabled(enabled))

        XCTAssertNil(WebOsProtocol.parseWakeOnWifiEnabled(["returnValue": true]))
        XCTAssertNil(WebOsProtocol.parseWakeOnWifiEnabled(["returnValue": false, "wifi": ["isWakeOnWifiEnabled": true]]))
    }

    func testComputeRemainingSecondsRoundsUpAndClampsAtZero() {
        XCTAssertEqual(60, MainViewModel.computeRemainingSeconds(endAtEpochMs: 60_000, nowEpochMs: 0))
        XCTAssertEqual(60, MainViewModel.computeRemainingSeconds(endAtEpochMs: 59_001, nowEpochMs: 0))
        XCTAssertEqual(1, MainViewModel.computeRemainingSeconds(endAtEpochMs: 1, nowEpochMs: 0))
        XCTAssertEqual(0, MainViewModel.computeRemainingSeconds(endAtEpochMs: 1000, nowEpochMs: 1000))
        XCTAssertEqual(0, MainViewModel.computeRemainingSeconds(endAtEpochMs: 1000, nowEpochMs: 5000))
    }
}
