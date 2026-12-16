package com.remotecontrol.tv.driver.webos

import com.remotecontrol.tv.core.model.MediaPlaybackState
import com.remotecontrol.tv.core.model.RemoteKey
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebOsProtocolTest {

    @Test
    fun buildRegisterMessageIncludesClientKeyAndCustomBrandWhenProvided() {
        val raw = WebOsProtocol.buildRegisterMessage(
            id = "reg_1",
            clientKey = "abc-123",
            appId = "dev.zu1952.webosremote",
            vendorId = "dev.zu1952",
            appName = "webOS Remote",
            vendorName = "AcmeTV"
        )
        val json = JSONObject(raw)
        assertEquals("register", json.getString("type"))
        val payload = json.getJSONObject("payload")
        assertEquals("PROMPT", payload.getString("pairingType"))
        assertEquals("abc-123", payload.getString("client-key"))
        val manifest = payload.getJSONObject("manifest")
        assertEquals("dev.zu1952.webosremote", manifest.getString("appId"))
        assertEquals("dev.zu1952", manifest.getString("vendorId"))
        assertEquals("webOS Remote", manifest.getJSONObject("localizedAppNames").getString(""))
        assertEquals("AcmeTV", manifest.getJSONObject("localizedVendorNames").getString(""))
        assertTrue(manifest.getJSONArray("permissions").length() > 10)
    }

    @Test
    fun parsesSystemInfoWithSerialAndReceiverType() {
        val payload = JSONObject(
            """
            {
              "returnValue": true,
              "receiverType": "DVB",
              "modelName": "65HUB1",
              "serialNumber": "SKJY107",
              "manufacturer": "AcmeTV"
            }
            """.trimIndent()
        )
        val info = WebOsProtocol.parseSystemInfo(payload)
        assertEquals("65HUB1", info.modelName)
        assertEquals("SKJY107", info.serialNumber)
        assertEquals("DVB", info.receiverType)
        assertEquals("AcmeTV", info.brandName)

        val empty = WebOsProtocol.parseSystemInfo(JSONObject("""{"returnValue": true}"""))
        assertNull(empty.modelName)
        assertNull(empty.serialNumber)
        assertNull(empty.receiverType)
        assertNull(empty.brandName)
    }

    @Test
    fun parsesLaunchPointsAndInputsAndChannels() {
        val appsJson = JSONObject(
            """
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
            """.trimIndent()
        )
        val apps = WebOsProtocol.parseLaunchPoints(appsJson)
        assertEquals(1, apps.size)
        assertEquals("YouTube", apps.first().title)
        assertEquals("https://192.168.8.33:3001/yt_130.png", apps.first().iconUrl)

        val inputsJson = JSONObject(
            """
            {
              "devices": [
                {"id": "HDMI_1", "label": "HDMI 1", "connected": true, "appId": "com.webos.app.hdmi1"},
                {"id": "HDMI_2", "label": "PlayStation", "connected": false, "appId": "com.webos.app.hdmi2"}
              ]
            }
            """.trimIndent()
        )
        val inputs = WebOsProtocol.parseInputs(inputsJson)
        assertEquals(2, inputs.size)
        assertEquals("PlayStation", inputs[1].label)
        assertFalse(inputs[1].connected)

        val channelsJson = JSONObject(
            """
            {
              "channelList": [
                {"channelId": "ch_1", "channelNumber": "1", "channelName": "First HD"}
              ]
            }
            """.trimIndent()
        )
        val channels = WebOsProtocol.parseChannels(channelsJson)
        assertEquals(1, channels.size)
        assertEquals("1", channels[0].number)

        val currentCh = WebOsProtocol.parseCurrentChannel(
            JSONObject("""{"returnValue": true, "channelId": "ch_5", "channelNumber": "5", "channelName": "Channel Five"}""")
        )
        assertNotNull(currentCh)
        assertEquals("ch_5", currentCh!!.id)
        assertEquals("5", currentCh.number)
        assertEquals("Channel Five", currentCh.name)
        assertNull(WebOsProtocol.parseCurrentChannel(JSONObject("""{"returnValue": false, "channelId": "ch_5"}""")))
    }

    @Test
    fun parsesVolumeBothLegacyAndNestedFormats() {
        val flat = WebOsProtocol.parseVolume(
            JSONObject("""{"volume": 24, "muted": true, "soundOutput": "tv_speaker"}""")
        )
        assertNotNull(flat)
        assertEquals(24, flat!!.volume)
        assertTrue(flat.muted)
        assertEquals("tv_speaker", flat.soundOutput)

        val nested = WebOsProtocol.parseVolume(
            JSONObject("""{"volumeStatus": {"volume": 42, "muteStatus": false, "soundOutput": "headphone"}}""")
        )
        assertNotNull(nested)
        assertEquals(42, nested!!.volume)
        assertFalse(nested.muted)
        assertEquals("headphone", nested.soundOutput)
    }

    @Test
    fun parsesSoundOutputFromDirectAndNestedPayloads() {
        val direct = WebOsProtocol.parseSoundOutput(
            JSONObject("""{"returnValue": true, "soundOutput": "headphone"}""")
        )
        assertEquals("headphone", direct)

        val nested = WebOsProtocol.parseSoundOutput(
            JSONObject("""{"returnValue": true, "volumeStatus": {"volume": 15, "soundOutput": "bt_soundbar"}}""")
        )
        assertEquals("bt_soundbar", nested)

        assertNull(WebOsProtocol.parseSoundOutput(JSONObject("""{"returnValue": false, "soundOutput": "tv_speaker"}""")))
        assertNull(WebOsProtocol.parseSoundOutput(JSONObject("""{"returnValue": true, "soundOutput": ""}""")))
    }

    @Test
    fun mapsPointerKeys() {
        assertEquals("ENTER", WebOsProtocol.mapPointerButtonName(RemoteKey.OK))
        assertEquals("BACK", WebOsProtocol.mapPointerButtonName(RemoteKey.BACK))
        assertEquals("CC", WebOsProtocol.mapPointerButtonName(RemoteKey.SUBTITLES))
        assertEquals("LIST", WebOsProtocol.mapPointerButtonName(RemoteKey.CHANNEL_LIST))
        assertEquals("GUIDE", WebOsProtocol.mapPointerButtonName(RemoteKey.GUIDE))
        assertEquals("GOTONEXT", WebOsProtocol.mapPointerButtonName(RemoteKey.NEXT_TRACK))
    }

    @Test
    fun buildsYouTubeVideoPayload() {
        val payload = WebOsProtocol.buildYouTubeVideoPayload("dQw4w9WgXcQ")
        assertEquals("youtube.leanback.v4", payload.getString("id"))
        assertEquals("v=dQw4w9WgXcQ", payload.getJSONObject("params").getString("contentTarget"))

        val playlistPayload = WebOsProtocol.buildYouTubeVideoPayload("dQw4w9WgXcQ", "PL_123")
        assertEquals("youtube.leanback.v4", playlistPayload.getString("id"))
        assertEquals("v=dQw4w9WgXcQ&list=PL_123", playlistPayload.getJSONObject("params").getString("contentTarget"))
    }

    @Test
    fun buildsStoreAndBrowserPayloadsAndParsesSystemSettings() {
        val storePayload = WebOsProtocol.buildStoreLaunchPayload("com.685631.3411")
        assertEquals("com.webos.app.discovery", storePayload.getString("id"))
        assertEquals("category/GAME_APPS/com.685631.3411", storePayload.getJSONObject("params").getString("query"))

        val browserPayload = WebOsProtocol.buildBrowserUrlPayload("http://192.168.8.10:12345/?pattern=gray")
        assertEquals("com.webos.app.browser", browserPayload.getString("id"))
        assertEquals("http://192.168.8.10:12345/?pattern=gray", browserPayload.getJSONObject("params").getString("target"))

        val okSettings = JSONObject("""{"returnValue": true, "settings": {"pictureMode": "cinema", "backlight": 80}}""")
        val parsed = WebOsProtocol.parseSystemSettings(okSettings)
        assertNotNull(parsed)
        assertEquals("cinema", parsed!!["pictureMode"])
        assertEquals("80", parsed["backlight"])

        val denied = JSONObject("""{"returnValue": false, "errorText": "401 insufficient permissions"}""")
        assertNull(WebOsProtocol.parseSystemSettings(denied))
    }

    @Test
    fun parsesValidMacAddressesFromConnectionInfo() {
        val wifi = JSONObject("""{"wifiInfo": {"macAddress": "aa:bb:cc:11:22:33"}}""")
        assertEquals("AA:BB:CC:11:22:33", WebOsProtocol.parseMacAddress(wifi))

        val wired = JSONObject("""{"wiredInfo": {"macAddress": "10:20:30:40:50:60"}}""")
        assertEquals("10:20:30:40:50:60", WebOsProtocol.parseMacAddress(wired))

        val zeros = JSONObject("""{"wifiInfo": {"macAddress": "00:00:00:00:00:00"}}""")
        assertNull(WebOsProtocol.parseMacAddress(zeros))
    }

    @Test
    fun parsesMediaPlaybackStateAcrossWebOsPayloadFormats() {
        val playingForeground = JSONObject(
            """
            {
              "returnValue": true,
              "foregroundAppInfo": [
                {"appId": "youtube.leanback.v4", "type": "media", "playState": "playing"}
              ]
            }
            """.trimIndent()
        )
        assertEquals(true, WebOsProtocol.parseMediaPlayingState(playingForeground, "youtube.leanback.v4"))

        for (inactive in listOf("paused", "stopped", "unloaded")) {
            val inactivePayload = JSONObject(
                """
                {
                  "returnValue": true,
                  "foregroundAppInfo": [
                    {"appId": "youtube.leanback.v4", "type": "media", "playState": "$inactive"}
                  ]
                }
                """.trimIndent()
            )
            assertEquals(false, WebOsProtocol.parseMediaPlayingState(inactivePayload, "youtube.leanback.v4"))
        }

        val emptyForeground = JSONObject("""{"returnValue": true, "foregroundAppInfo": []}""")
        assertEquals(false, WebOsProtocol.parseMediaPlayingState(emptyForeground, "youtube.leanback.v4"))

        val multiEntries = JSONObject(
            """
            {
              "returnValue": true,
              "foregroundAppInfo": [
                {"appId": "com.other.app", "type": "media", "playState": "playing"},
                {"appId": "youtube.leanback.v4", "type": "media", "playState": "paused"}
              ]
            }
            """.trimIndent()
        )
        assertEquals(false, WebOsProtocol.parseMediaPlayingState(multiEntries, "youtube.leanback.v4"))
        assertEquals(true, WebOsProtocol.parseMediaPlayingState(multiEntries, "com.other.app"))

        val acbsPlaying = JSONObject(
            """
            {
              "returnValue": true,
              "acbs": [{"playerType": "video", "playStateNow": "playing"}]
            }
            """.trimIndent()
        )
        assertEquals(true, WebOsProtocol.parseMediaPlayingState(acbsPlaying))

        val acbsPaused = JSONObject(
            """
            {
              "returnValue": true,
              "acbs": [{"playerType": "video", "playStateNow": "paused"}]
            }
            """.trimIndent()
        )
        assertEquals(false, WebOsProtocol.parseMediaPlayingState(acbsPaused))

        assertNull(WebOsProtocol.parseMediaPlayingState(JSONObject("""{"returnValue": false}""")))
        assertNull(WebOsProtocol.parseMediaPlayingState(JSONObject("""{"appId": "youtube.leanback.v4"}""")))
    }

    @Test
    fun parsesOptionalMediaTitle() {
        val withTitle = JSONObject(
            """
            {
              "returnValue": true,
              "foregroundAppInfo": [
                {"appId": "com.webos.app.photovideo", "title": "Family Trip.mp4", "playState": "playing"}
              ]
            }
            """.trimIndent()
        )
        assertEquals("Family Trip.mp4", WebOsProtocol.parseMediaTitle(withTitle, "com.webos.app.photovideo"))

        val topLevelTitle = JSONObject("""{"returnValue": true, "programName": "Evening News"}""")
        assertEquals("Evening News", WebOsProtocol.parseMediaTitle(topLevelTitle))

        assertNull(WebOsProtocol.parseMediaTitle(JSONObject("""{"returnValue": false, "title": "Ignored"}""")))
    }

    @Test
    fun distinguishesPlayingPausedAndIdleStates() {
        val playing = JSONObject("""{"returnValue": true, "foregroundAppInfo": [{"appId": "youtube.leanback.v4", "playState": "playing"}]}""")
        val paused = JSONObject("""{"returnValue": true, "foregroundAppInfo": [{"appId": "youtube.leanback.v4", "playState": "paused"}]}""")
        val unloaded = JSONObject("""{"returnValue": true, "foregroundAppInfo": [{"appId": "youtube.leanback.v4", "playState": "unloaded"}]}""")
        val empty = JSONObject("""{"returnValue": true, "foregroundAppInfo": []}""")

        assertEquals(MediaPlaybackState.PLAYING, WebOsProtocol.parseMediaPlaybackState(playing, "youtube.leanback.v4"))
        assertEquals(MediaPlaybackState.PAUSED, WebOsProtocol.parseMediaPlaybackState(paused, "youtube.leanback.v4"))
        assertEquals(MediaPlaybackState.IDLE, WebOsProtocol.parseMediaPlaybackState(unloaded, "youtube.leanback.v4"))
        assertEquals(MediaPlaybackState.IDLE, WebOsProtocol.parseMediaPlaybackState(empty, "youtube.leanback.v4"))
    }

    @Test
    fun ignoresJsonNullValuesInsteadOfLiteralNullStrings() {
        val sysInfo = WebOsProtocol.parseSystemInfo(
            JSONObject("""{"modelName": "65HUB1", "serialNumber": null, "brandName": null, "receiverType": "null"}""")
        )
        assertEquals("65HUB1", sysInfo.modelName)
        assertNull(sysInfo.serialNumber)
        assertNull(sysInfo.brandName)
        assertNull(sysInfo.receiverType)

        val vol = WebOsProtocol.parseVolume(
            JSONObject("""{"volume": 12, "muted": false, "soundOutput": null}""")
        )
        assertNotNull(vol)
        assertNull(vol!!.soundOutput)

        assertNull(WebOsProtocol.parseForegroundAppId(JSONObject("""{"appId": null}""")))
        assertNull(WebOsProtocol.parseMediaTitle(JSONObject("""{"returnValue": true, "title": null}""")))
    }

    @Test
    fun parsesWakeOnWifiEnabledFromConnectionStatus() {
        val disabled = JSONObject(
            """
            {
              "returnValue": true,
              "wifi": {"state": "connected", "isWakeOnWifiEnabled": false},
              "wired": {"state": "disconnected"}
            }
            """.trimIndent()
        )
        assertEquals(false, WebOsProtocol.parseWakeOnWifiEnabled(disabled))

        val enabled = JSONObject(
            """
            {
              "returnValue": true,
              "wifi": {"state": "connected", "isWakeOnWifiEnabled": true}
            }
            """.trimIndent()
        )
        assertEquals(true, WebOsProtocol.parseWakeOnWifiEnabled(enabled))

        assertNull(WebOsProtocol.parseWakeOnWifiEnabled(JSONObject("""{"returnValue": true}""")))
        assertNull(WebOsProtocol.parseWakeOnWifiEnabled(JSONObject("""{"returnValue": false, "wifi": {"isWakeOnWifiEnabled": true}}""")))
    }

    @Test
    fun parsesSoftwareInfoAndTvNetworkStatus() {
        val swPayload = JSONObject(
            """{"returnValue":true,"product_name":"webOSTV 23","major_ver":"03","minor_ver":"30.15"}"""
        )
        assertEquals("webOSTV 23 (03.30.15)", WebOsProtocol.parseSoftwareInfo(swPayload))
        assertNull(WebOsProtocol.parseSoftwareInfo(JSONObject("""{"returnValue":false,"product_name":"webOSTV"}""")))

        val propsFallback = JSONObject(
            """{"returnValue":true,"sdkVersion":"7.3.1","firmwareVersion":"04.10.25","boardType":"K8HP"}"""
        )
        assertEquals("webOS 7.3.1 (04.10.25)", WebOsProtocol.parseSoftwareInfo(propsFallback))
        val boardFallback = JSONObject(
            """{"returnValue":true,"firmwareVersion":"03.20.10","boardType":"LM21A"}"""
        )
        assertEquals("03.20.10 (LM21A)", WebOsProtocol.parseSoftwareInfo(boardFallback))

        val wifiOnline = JSONObject(
            """
            {
              "returnValue": true,
              "isInternetConnectionAvailable": true,
              "wifi": {"state": "connected", "onInternet": "yes"},
              "wired": {"state": "disconnected"}
            }
            """.trimIndent()
        )
        assertEquals(
            WebOsTvNetworkStatus(connectionType = "wifi", onInternet = true),
            WebOsProtocol.parseTvNetworkStatus(wifiOnline)
        )

        val wiredOffline = JSONObject(
            """
            {
              "returnValue": true,
              "wifi": {"state": "disconnected"},
              "wired": {"state": "connected", "onInternet": "no"}
            }
            """.trimIndent()
        )
        assertEquals(
            WebOsTvNetworkStatus(connectionType = "wired", onInternet = false),
            WebOsProtocol.parseTvNetworkStatus(wiredOffline)
        )
    }
}
