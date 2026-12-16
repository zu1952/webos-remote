package com.remotecontrol.tv.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeLoungeClientTest {

    @Test
    fun parsesDialXmlWithAndWithoutNamespace() {
        val standardXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <service xmlns="urn:dial-multiscreen-org:schemas:dial">
              <name>YouTube</name>
              <state>running</state>
              <additionalData>
                <screenId>abc123screen</screenId>
                <loungeToken>tok987xyz</loungeToken>
              </additionalData>
            </service>
        """.trimIndent()
        val parsed = YouTubeLoungeClient.parseDialXml(standardXml)
        assertNotNull(parsed)
        assertEquals("running", parsed!!.state)
        assertEquals("abc123screen", parsed.screenId)
        assertEquals("tok987xyz", parsed.loungeToken)

        val namespacedXml = """
            <service>
              <state>running</state>
              <additionalData>
                <yt:screenId>screen-ns-1</yt:screenId>
              </additionalData>
            </service>
        """.trimIndent()
        val parsedNs = YouTubeLoungeClient.parseDialXml(namespacedXml)
        assertNotNull(parsedNs)
        assertEquals("screen-ns-1", parsedNs!!.screenId)
        assertNull(parsedNs.loungeToken)

        val stoppedXml = """
            <service>
              <name>YouTube</name>
              <state>stopped</state>
            </service>
        """.trimIndent()
        val parsedStopped = YouTubeLoungeClient.parseDialXml(stoppedXml)
        assertNotNull(parsedStopped)
        assertEquals("stopped", parsedStopped!!.state)
        assertNull(parsedStopped.screenId)
    }

    @Test
    fun parsesBrowserChannelSessionAndPlaybackChunks() {
        val raw = """
            118
            [[0,["c","SID_12345","",8]],[1,["S","GSID_9999"]],[2,["nowPlaying",{"videoId":"dQw4w9WgXcQ","state":"1"}]]]
            52
            [[3,["onStateChange",{"state":"2","currentTime":"42"}]]]
            34
            [[4,["nowPlaying",{}]]]
        """.trimIndent()

        val events = YouTubeLoungeClient.parseBrowserChannelChunks(raw)
        assertEquals(5, events.size)
        assertEquals(LoungeEvent.Session(sid = "SID_12345", aid = 0), events[0])
        assertEquals(LoungeEvent.Session(gsessionid = "GSID_9999", aid = 1), events[1])
        assertEquals(
            LoungeEvent.NowPlaying(videoId = "dQw4w9WgXcQ", state = "1", aid = 2),
            events[2]
        )
        assertEquals(LoungeEvent.StateChange(state = "2", aid = 3, currentTimeSec = 42.0), events[3])
        assertEquals(LoungeEvent.NowPlaying(videoId = null, state = null, aid = 4), events[4])
    }

    @Test
    fun parsesOEmbedAndMapsPlaybackStates() {
        val oembed = """{"title":"Rick Astley - Never Gonna Give You Up","author_name":"Rick Astley"}"""
        assertEquals(
            "Rick Astley - Never Gonna Give You Up" to "Rick Astley",
            YouTubeLoungeClient.parseOEmbedJson(oembed)
        )
        assertNull(YouTubeLoungeClient.parseOEmbedJson("""{"error":"Not found"}"""))

        assertEquals(true, YouTubeLoungeClient.mapLoungeStateToPlaying("1"))
        assertEquals(false, YouTubeLoungeClient.mapLoungeStateToPlaying("2"))
        assertEquals(false, YouTubeLoungeClient.mapLoungeStateToPlaying("0"))
        assertEquals(false, YouTubeLoungeClient.mapLoungeStateToPlaying("-1"))
        assertNull(YouTubeLoungeClient.mapLoungeStateToPlaying("3"))
    }

    @Test
    fun parsesRealLgWebOsDialAndMultilineBrowserChannelBind() {
        val realDial = """
            <?xml version="1.0" encoding="UTF-8"?><service xmlns="urn:dial-multiscreen-org:schemas:dial" dialVer="2.2"><name>YouTube</name><options allowStop="true"/><state>running</state><link rel="run" href="run"/><additionalData><brand>AcmeTV</brand><model>65HUB1</model><screenId>d3491f1729ddf5880ca6f2511ae7280ead38d68640216cc67590a6df39128b37</screenId><theme>cl</theme></additionalData></service>
        """.trimIndent()
        val parsed = YouTubeLoungeClient.parseDialXml(realDial)
        assertNotNull(parsed)
        assertEquals("running", parsed!!.state)
        assertEquals("AcmeTV", parsed.brand)
        assertEquals("65HUB1", parsed.model)
        assertEquals(
            "d3491f1729ddf5880ca6f2511ae7280ead38d68640216cc67590a6df39128b37",
            parsed.screenId
        )

        val multilineBind = """
            1482
            [[0,["c","48179D5710938427","",8]]
            ,[1,["S","1dxMa8rCqf75ZgWX9SWgxOefaV3dvA4D"]]
            ,[2,["loungeStatus",{"queueId":"RQ_98"}]]
            ,[3,["nowPlaying",{"videoId":"aqz-KE-bpKQ","state":"1"}]]
            ]
        """.trimIndent()
        val events = YouTubeLoungeClient.parseBrowserChannelChunks(multilineBind)
        assertEquals(4, events.size)
        assertEquals(LoungeEvent.Session(sid = "48179D5710938427", aid = 0), events[0])
        assertEquals(LoungeEvent.Session(gsessionid = "1dxMa8rCqf75ZgWX9SWgxOefaV3dvA4D", aid = 1), events[1])
        assertEquals(LoungeEvent.Session(aid = 2), events[2])
        assertEquals(LoungeEvent.NowPlaying(videoId = "aqz-KE-bpKQ", state = "1", aid = 3), events[3])
    }

    @Test
    fun parsesQueueMetadataPlaylistModifiedAndAutoplayUpNext() {
        val raw = """
            245
            [[10,["nowPlaying",{"videoId":"vid_1","state":"1","listId":"RDvid_1","videoIds":"vid_1, vid_2, vid_3","currentIndex":"0"}]],[11,["playlistModified",{"videoId":"vid_1","listId":"PL_99","videoIds":"vid_1,vid_2,vid_4","currentIndex":"1"}]],[12,["autoplayUpNext",{"videoId":"vid_2"}]]]
        """.trimIndent()

        val events = YouTubeLoungeClient.parseBrowserChannelChunks(raw)
        assertEquals(3, events.size)
        assertEquals(
            LoungeEvent.NowPlaying(
                videoId = "vid_1",
                state = "1",
                aid = 10,
                listId = "RDvid_1",
                videoIds = listOf("vid_1", "vid_2", "vid_3"),
                currentIndex = 0
            ),
            events[0]
        )
        assertEquals(
            LoungeEvent.PlaylistModified(
                videoId = "vid_1",
                listId = "PL_99",
                videoIds = listOf("vid_1", "vid_2", "vid_4"),
                currentIndex = 1,
                aid = 11
            ),
            events[1]
        )
        assertEquals(
            LoungeEvent.AutoplayUpNext(videoId = "vid_2", aid = 12),
            events[2]
        )
    }

    @Test
    fun parsesDialXmlWithOisiWhenScreenIdMissing() {
        val oisiDial = """
            <?xml version="1.0" encoding="UTF-8"?><service xmlns="urn:dial-multiscreen-org:schemas:dial" dialVer="2.2"><name>YouTube</name><options allowStop="true"/><state>running</state><link rel="run" href="run"/><additionalData><testYWRkaXR>c0ef1ca</testYWRkaXR><brand>AcmeTV</brand><model>65HUB1</model><yumi>AWScPw-Sl9fYmmnO_Hn-53w2UzupoXVynUssvCrmUg5Z0isKeNwBHoV3cg5KzIXtSuTLJB4uLzE8bu3mtgAFfZkzWYwI_UhS-9XJEKNTw9sLXIIS1GptIlliCE9S0rH_</yumi><oisi>AQ1S81NAcKSHUe-y1k5h9lUnRER_gDIS4CF6PzY7sO17OpCZgyvGCCgFxy4Olwvkv3-1rFhHfpeic3qdMxqTR8q36UjN</oisi><oisiTimestamp>1796192200309</oisiTimestamp></additionalData></service>
        """.trimIndent()
        val parsed = YouTubeLoungeClient.parseDialXml(oisiDial)
        assertNotNull(parsed)
        assertEquals("running", parsed!!.state)
        assertEquals("AcmeTV", parsed.brand)
        assertEquals("65HUB1", parsed.model)
        assertNull(parsed.screenId)
        org.junit.Assert.assertTrue(parsed.hasObfuscatedId)
    }

    @Test
    fun parsesPairedScreenJsonFromTvCode() {
        val validJson = """
            {"screen":{"screenId":"d3491f1729ddf588","name":"YouTube on TV","loungeToken":"tok_abc"}}
        """.trimIndent()
        val parsed = YouTubeLoungeClient.parsePairedScreenJson(validJson)
        assertNotNull(parsed)
        assertEquals("d3491f1729ddf588", parsed!!.screenId)
        assertEquals("tok_abc", parsed.loungeToken)
        assertEquals("YouTube on TV", parsed.name)

        assertNull(YouTubeLoungeClient.parsePairedScreenJson("""{"screen":{"name":"TV"}}"""))
        assertNull(YouTubeLoungeClient.parsePairedScreenJson("""not json"""))
    }

    @Test
    fun parsesSmoothPairingResponseJson() {
        val smoothJson = """
            {"screen":{"accessType":"permanent","screenId":"d3491f1729ddf5880ca6f2511ae7280ead38d68640216cc67590a6df39128b37","dialAdditionalDataSupportLevel":"full","loungeTokenRefreshIntervalMs":"1123200000","loungeToken":"AELpD4vOKXvrFdE6"}}
        """.trimIndent()
        val parsed = YouTubeLoungeClient.parsePairedScreenJson(smoothJson)
        assertNotNull(parsed)
        assertEquals(
            "d3491f1729ddf5880ca6f2511ae7280ead38d68640216cc67590a6df39128b37",
            parsed!!.screenId
        )
        assertEquals("AELpD4vOKXvrFdE6", parsed.loungeToken)
        assertNull(parsed.name)
    }

    @Test
    fun treatsJsonNullFieldsAsNullInBrowserChannelEvents() {
        val raw = """
            120
            [[5,["nowPlaying",{"videoId":null,"state":null,"listId":null}]]]
        """.trimIndent()
        val events = YouTubeLoungeClient.parseBrowserChannelChunks(raw)
        assertEquals(1, events.size)
        assertEquals(LoungeEvent.NowPlaying(videoId = null, state = null, aid = 5), events[0])
    }

    @Test
    fun buildsQueueCommandFormParamsAndParsesCurrentTime() {
        val removeParams = YouTubeLoungeClient.buildCommandFormParams(
            ofs = 3,
            command = "removeVideo",
            params = mapOf("videoId" to "vid_2")
        )
        assertEquals(
            listOf(
                "count" to "1",
                "ofs" to "3",
                "req0__sc" to "removeVideo",
                "req0_videoId" to "vid_2"
            ),
            removeParams
        )

        val setPlaylistParams = YouTubeLoungeClient.buildCommandFormParams(
            ofs = 4,
            command = "setPlaylist",
            params = linkedMapOf(
                "videoId" to "vid_1",
                "videoIds" to "vid_1,vid_3,vid_2",
                "currentIndex" to "0",
                "currentTime" to "42",
                "listId" to ""
            )
        )
        assertEquals(
            listOf(
                "count" to "1",
                "ofs" to "4",
                "req0__sc" to "setPlaylist",
                "req0_videoId" to "vid_1",
                "req0_videoIds" to "vid_1,vid_3,vid_2",
                "req0_currentIndex" to "0",
                "req0_currentTime" to "42",
                "req0_listId" to ""
            ),
            setPlaylistParams
        )

        val raw = """
            150
            [[1,["nowPlaying",{"videoId":"vid_1","state":"1","currentTime":"42.5"}]],[2,["onStateChange",{"state":"2","currentTime":55}]]]
        """.trimIndent()
        val events = YouTubeLoungeClient.parseBrowserChannelChunks(raw)
        assertEquals(2, events.size)
        assertEquals(
            LoungeEvent.NowPlaying(videoId = "vid_1", state = "1", aid = 1, currentTimeSec = 42.5),
            events[0]
        )
        assertEquals(
            LoungeEvent.StateChange(state = "2", aid = 2, currentTimeSec = 55.0),
            events[1]
        )
    }

    @Test
    fun identifiesRealPlaylistsVsRemoteQueues() {
        assertTrue(YouTubeLoungeClient.isRealPlaylistId("PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI"))
        assertTrue(YouTubeLoungeClient.isRealPlaylistId("OLAK5uy_12345"))
        assertTrue(YouTubeLoungeClient.isRealPlaylistId("UU_abc"))
        assertTrue(YouTubeLoungeClient.isRealPlaylistId("RDvid_1"))
        assertTrue(YouTubeLoungeClient.isRealPlaylistId("WL"))
        assertTrue(YouTubeLoungeClient.isRealPlaylistId("LL"))

        assertFalse(YouTubeLoungeClient.isRealPlaylistId(null))
        assertFalse(YouTubeLoungeClient.isRealPlaylistId(""))
        assertFalse(YouTubeLoungeClient.isRealPlaylistId("   "))
        assertFalse(YouTubeLoungeClient.isRealPlaylistId("RQ_98"))
        assertFalse(YouTubeLoungeClient.isRealPlaylistId("rqHOSZo8I72PfncOk8TEWlvzMbJFs"))
    }

    @Test
    fun slicesQueueFromCurrentVideoAndDropsEarlierHistory() {
        assertEquals(
            listOf("v4", "v5", "v6"),
            YouTubeLoungeClient.sliceQueueFromCurrent(
                videoIds = listOf("v1", "v2", "v3", "v4", "v5", "v6"),
                currentVideoId = "v4"
            )
        )

        // When currentVideoId also appeared earlier in watched history, start from the latest occurrence.
        assertEquals(
            listOf("v2", "v4", "v5"),
            YouTubeLoungeClient.sliceQueueFromCurrent(
                videoIds = listOf("v1", "v2", "v3", "v2", "v4", "v5"),
                currentVideoId = "v2"
            )
        )

        // When >20 watched items precede currentVideoId, current and upcoming videos are NOT dropped.
        val longHistory = (1..25).map { "old_$it" } + listOf("curr", "next_1", "next_2")
        assertEquals(
            listOf("curr", "next_1", "next_2"),
            YouTubeLoungeClient.sliceQueueFromCurrent(
                videoIds = longHistory,
                currentVideoId = "curr",
                limit = 20
            )
        )

        // If currentVideoId is missing from server videoIds, keep it pinned at index 0.
        assertEquals(
            listOf("curr", "v1", "v2"),
            YouTubeLoungeClient.sliceQueueFromCurrent(
                videoIds = listOf("v1", "v2"),
                currentVideoId = "curr",
                limit = 20
            )
        )
    }

    @Test
    fun buildsSetPlaylistByListIdParamsWithOptionalIndex() {
        assertEquals(
            linkedMapOf(
                "videoId" to "v1",
                "listId" to "PL_123",
                "currentIndex" to "2",
                "currentTime" to "0"
            ),
            YouTubeLoungeClient.buildSetPlaylistByListIdParams("v1", "PL_123", currentIndex = 2, currentTimeSec = 0)
        )

        assertEquals(
            linkedMapOf(
                "videoId" to "v1",
                "listId" to "PL_123",
                "currentTime" to "5"
            ),
            YouTubeLoungeClient.buildSetPlaylistByListIdParams("v1", "PL_123", currentIndex = null, currentTimeSec = 5)
        )
    }

    @Test
    fun reducesQueueStateAndPromotesPlaylistOverStaleRemoteQueue() {
        // 1. Active remote queue: ["q1", "q2", "q3"] with RQ_ queue ID
        val r1 = YouTubeLoungeClient.reduceQueueState(
            LoungeQueueState(),
            LoungeEvent.NowPlaying(
                videoId = "q1",
                state = "1",
                listId = "RQ_100",
                videoIds = listOf("q1", "q2", "q3"),
                currentTimeSec = 10.0
            )
        )
        assertNull(r1.promotePlaylist)
        assertTrue(r1.state.hasActiveRemoteQueue)
        assertEquals(listOf("q1", "q2", "q3"), r1.state.queueVideoIds)

        // 2. User opens a playlist "PL_ABC" (first video "p1"): TV sends nowPlaying with old videoIds or empty videoIds
        val r2 = YouTubeLoungeClient.reduceQueueState(
            r1.state,
            LoungeEvent.NowPlaying(
                videoId = "p1",
                state = "1",
                listId = "PL_ABC",
                videoIds = listOf("q1", "q2", "q3"),
                currentIndex = 0,
                currentTimeSec = 1.0
            )
        )
        assertEquals(
            PlaylistPromotionRequest(videoId = "p1", listId = "PL_ABC", currentIndex = 0, currentTimeSec = 1),
            r2.promotePlaylist
        )
        assertEquals("PL_ABC", r2.state.listId)
        assertEquals(emptyList<String>(), r2.state.queueVideoIds)
        assertFalse(r2.state.hasActiveRemoteQueue)

        // 3. Subsequent nowPlaying for same ("PL_ABC", "p1") must NOT re-trigger promotion
        val r3 = YouTubeLoungeClient.reduceQueueState(
            r2.state,
            LoungeEvent.NowPlaying(
                videoId = "p1",
                state = "1",
                listId = "PL_ABC",
                currentTimeSec = 2.0
            )
        )
        assertNull(r3.promotePlaylist)

        // 4. Initial bind already playing a playlist (no active remote queue) must NOT promote
        val initialPlaylist = YouTubeLoungeClient.reduceQueueState(
            LoungeQueueState(),
            LoungeEvent.NowPlaying(
                videoId = "p1",
                state = "1",
                listId = "PL_ABC",
                currentTimeSec = 1.0
            )
        )
        assertNull(initialPlaylist.promotePlaylist)

        // 5. Playlist midway through (currentTimeSec = 45.0) must NOT promote even if remote queue was flagged
        val midway = YouTubeLoungeClient.reduceQueueState(
            r1.state,
            LoungeEvent.NowPlaying(
                videoId = "p2",
                state = "1",
                listId = "PL_ABC",
                currentTimeSec = 45.0
            )
        )
        assertNull(midway.promotePlaylist)

        // 6. Switching from playlist to standalone video (listId=null) clears stale listId & queueVideoIds
        val r6 = YouTubeLoungeClient.reduceQueueState(
            r2.state.copy(queueVideoIds = listOf("p1", "p2")),
            LoungeEvent.NowPlaying(
                videoId = "solo_9",
                state = "1",
                listId = null,
                videoIds = emptyList(),
                currentTimeSec = 0.5
            )
        )
        assertNull(r6.state.listId)
        assertEquals(emptyList<String>(), r6.state.queueVideoIds)

        // 7. PlaylistModified switching to a new listId clears stale queueVideoIds when videoIds is empty
        val r7 = YouTubeLoungeClient.reduceQueueState(
            LoungeQueueState(videoId = "q1", listId = "RQ_100", queueVideoIds = listOf("q1", "q2")),
            LoungeEvent.PlaylistModified(
                videoId = "p1",
                listId = "PL_NEW",
                videoIds = emptyList(),
                currentIndex = 0
            )
        )
        assertEquals("PL_NEW", r7.state.listId)
        assertEquals(emptyList<String>(), r7.state.queueVideoIds)
    }
}
