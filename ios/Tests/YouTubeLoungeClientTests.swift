import XCTest
@testable import SmartTVRemote

final class YouTubeLoungeClientTests: XCTestCase {
    func testParsesDialXmlWithAndWithoutNamespace() throws {
        let standardXml = """
        <?xml version="1.0" encoding="UTF-8"?>
        <service xmlns="urn:dial-multiscreen-org:schemas:dial">
          <name>YouTube</name>
          <state>running</state>
          <additionalData>
            <screenId>abc123screen</screenId>
            <loungeToken>tok987xyz</loungeToken>
          </additionalData>
        </service>
        """
        let parsed = try XCTUnwrap(YouTubeLoungeClient.parseDialXml(standardXml))
        XCTAssertEqual("running", parsed.state)
        XCTAssertEqual("abc123screen", parsed.screenId)
        XCTAssertEqual("tok987xyz", parsed.loungeToken)

        let namespacedXml = """
        <service>
          <state>running</state>
          <additionalData>
            <yt:screenId>screen-ns-1</yt:screenId>
          </additionalData>
        </service>
        """
        let parsedNs = try XCTUnwrap(YouTubeLoungeClient.parseDialXml(namespacedXml))
        XCTAssertEqual("screen-ns-1", parsedNs.screenId)
        XCTAssertNil(parsedNs.loungeToken)

        let stoppedXml = "<service><name>YouTube</name><state>stopped</state></service>"
        let parsedStopped = try XCTUnwrap(YouTubeLoungeClient.parseDialXml(stoppedXml))
        XCTAssertEqual("stopped", parsedStopped.state)
        XCTAssertNil(parsedStopped.screenId)
    }

    func testParsesBrowserChannelSessionAndPlaybackChunks() {
        let raw = """
        118
        [[0,["c","SID_12345","",8]],[1,["S","GSID_9999"]],[2,["nowPlaying",{"videoId":"dQw4w9WgXcQ","state":"1"}]]]
        52
        [[3,["onStateChange",{"state":"2","currentTime":"42"}]]]
        34
        [[4,["nowPlaying",{}]]]
        """
        let events = YouTubeLoungeClient.parseBrowserChannelChunks(raw)
        XCTAssertEqual(5, events.count)
        XCTAssertEqual(.session(sid: "SID_12345", gsessionid: nil, aid: 0), events[0])
        XCTAssertEqual(.session(sid: nil, gsessionid: "GSID_9999", aid: 1), events[1])
        XCTAssertEqual(.nowPlaying(videoId: "dQw4w9WgXcQ", state: "1", aid: 2), events[2])
        XCTAssertEqual(.stateChange(state: "2", aid: 3, currentTimeSec: 42.0), events[3])
        XCTAssertEqual(.nowPlaying(videoId: nil, state: nil, aid: 4), events[4])
    }

    func testParsesOEmbedAndMapsPlaybackStates() throws {
        let oembed = #"{"title":"Rick Astley - Never Gonna Give You Up","author_name":"Rick Astley"}"#
        let parsed = try XCTUnwrap(YouTubeLoungeClient.parseOEmbedJson(oembed))
        XCTAssertEqual("Rick Astley - Never Gonna Give You Up", parsed.0)
        XCTAssertEqual("Rick Astley", parsed.1)
        XCTAssertNil(YouTubeLoungeClient.parseOEmbedJson(#"{"error":"Not found"}"#))

        XCTAssertEqual(true, YouTubeLoungeClient.mapLoungeStateToPlaying("1"))
        XCTAssertEqual(false, YouTubeLoungeClient.mapLoungeStateToPlaying("2"))
        XCTAssertEqual(false, YouTubeLoungeClient.mapLoungeStateToPlaying("0"))
        XCTAssertEqual(false, YouTubeLoungeClient.mapLoungeStateToPlaying("-1"))
        XCTAssertNil(YouTubeLoungeClient.mapLoungeStateToPlaying("3"))
    }

    func testParsesQueueMetadataPlaylistModifiedAndAutoplayUpNext() {
        let raw = """
        245
        [[10,["nowPlaying",{"videoId":"vid_1","state":"1","listId":"RDvid_1","videoIds":"vid_1, vid_2, vid_3","currentIndex":"0"}]],[11,["playlistModified",{"videoId":"vid_1","listId":"PL_99","videoIds":"vid_1,vid_2,vid_4","currentIndex":"1"}]],[12,["autoplayUpNext",{"videoId":"vid_2"}]]]
        """
        let events = YouTubeLoungeClient.parseBrowserChannelChunks(raw)
        XCTAssertEqual(3, events.count)
        XCTAssertEqual(
            .nowPlaying(videoId: "vid_1", state: "1", aid: 10, listId: "RDvid_1", videoIds: ["vid_1", "vid_2", "vid_3"], currentIndex: 0),
            events[0]
        )
        XCTAssertEqual(
            .playlistModified(videoId: "vid_1", listId: "PL_99", videoIds: ["vid_1", "vid_2", "vid_4"], currentIndex: 1, aid: 11),
            events[1]
        )
        XCTAssertEqual(.autoplayUpNext(videoId: "vid_2", aid: 12), events[2])
    }

    func testParsesDialXmlWithOisiAndPairedScreenJson() throws {
        let oisiDial = """
        <?xml version="1.0" encoding="UTF-8"?><service dialVer="2.2"><name>YouTube</name><state>running</state><additionalData><brand>AcmeTV</brand><model>65HUB1</model><oisi>AQ1S81</oisi></additionalData></service>
        """
        let parsed = try XCTUnwrap(YouTubeLoungeClient.parseDialXml(oisiDial))
        XCTAssertEqual("AcmeTV", parsed.brand)
        XCTAssertEqual("65HUB1", parsed.model)
        XCTAssertNil(parsed.screenId)
        XCTAssertTrue(parsed.hasObfuscatedId)

        let validJson = #"{"screen":{"screenId":"d3491f1729ddf588","name":"YouTube on TV","loungeToken":"tok_abc"}}"#
        let paired = try XCTUnwrap(YouTubeLoungeClient.parsePairedScreenJson(validJson))
        XCTAssertEqual("d3491f1729ddf588", paired.screenId)
        XCTAssertEqual("tok_abc", paired.loungeToken)
        XCTAssertEqual("YouTube on TV", paired.name)
        XCTAssertNil(YouTubeLoungeClient.parsePairedScreenJson(#"{"screen":{"name":"TV"}}"#))
    }

    func testParsesNumericLoungeStateAndIgnoresJsonNulls() {
        let raw = """
        140
        [[1,["nowPlaying",{"videoId":"abc123","state":1}]],[2,["onStateChange",{"state":2}]],[3,["nowPlaying",{"videoId":null,"state":null}]]]
        """
        let events = YouTubeLoungeClient.parseBrowserChannelChunks(raw)
        XCTAssertEqual(3, events.count)
        XCTAssertEqual(.nowPlaying(videoId: "abc123", state: "1", aid: 1), events[0])
        XCTAssertEqual(.stateChange(state: "2", aid: 2, currentTimeSec: nil), events[1])
        XCTAssertEqual(.nowPlaying(videoId: nil, state: nil, aid: 3), events[2])
    }

    func testBuildsQueueCommandFormParamsAndParsesCurrentTime() {
        let removeParams = YouTubeLoungeClient.buildCommandFormParams(
            ofs: 3,
            command: "removeVideo",
            params: [("videoId", "vid_2")]
        )
        XCTAssertEqual(4, removeParams.count)
        XCTAssertEqual("count", removeParams[0].0)
        XCTAssertEqual("1", removeParams[0].1)
        XCTAssertEqual("ofs", removeParams[1].0)
        XCTAssertEqual("3", removeParams[1].1)
        XCTAssertEqual("req0__sc", removeParams[2].0)
        XCTAssertEqual("removeVideo", removeParams[2].1)
        XCTAssertEqual("req0_videoId", removeParams[3].0)
        XCTAssertEqual("vid_2", removeParams[3].1)

        let raw = """
        150
        [[1,["nowPlaying",{"videoId":"vid_1","state":"1","currentTime":"42.5"}]],[2,["onStateChange",{"state":"2","currentTime":55}]]]
        """
        let events = YouTubeLoungeClient.parseBrowserChannelChunks(raw)
        XCTAssertEqual(2, events.count)
        XCTAssertEqual(.nowPlaying(videoId: "vid_1", state: "1", aid: 1, currentTimeSec: 42.5), events[0])
        XCTAssertEqual(.stateChange(state: "2", aid: 2, currentTimeSec: 55.0), events[1])
    }

    func testIdentifiesRealPlaylistsVsRemoteQueues() {
        XCTAssertTrue(YouTubeLoungeClient.isRealPlaylistId("PLFgquLnL59alCl_2TQvOiD5Vgm1hCaGSI"))
        XCTAssertTrue(YouTubeLoungeClient.isRealPlaylistId("OLAK5uy_12345"))
        XCTAssertTrue(YouTubeLoungeClient.isRealPlaylistId("UU_abc"))
        XCTAssertTrue(YouTubeLoungeClient.isRealPlaylistId("RDvid_1"))
        XCTAssertTrue(YouTubeLoungeClient.isRealPlaylistId("WL"))
        XCTAssertTrue(YouTubeLoungeClient.isRealPlaylistId("LL"))

        XCTAssertFalse(YouTubeLoungeClient.isRealPlaylistId(nil))
        XCTAssertFalse(YouTubeLoungeClient.isRealPlaylistId(""))
        XCTAssertFalse(YouTubeLoungeClient.isRealPlaylistId("   "))
        XCTAssertFalse(YouTubeLoungeClient.isRealPlaylistId("RQ_98"))
        XCTAssertFalse(YouTubeLoungeClient.isRealPlaylistId("rqHOSZo8I72PfncOk8TEWlvzMbJFs"))
    }

    func testBuildsSetPlaylistByListIdParamsWithOptionalIndex() {
        let withIdx = YouTubeLoungeClient.buildSetPlaylistByListIdParams(
            videoId: "v1",
            listId: "PL_123",
            currentIndex: 2,
            currentTimeSec: 0
        )
        XCTAssertEqual(4, withIdx.count)
        XCTAssertEqual("videoId", withIdx[0].0)
        XCTAssertEqual("v1", withIdx[0].1)
        XCTAssertEqual("listId", withIdx[1].0)
        XCTAssertEqual("PL_123", withIdx[1].1)
        XCTAssertEqual("currentIndex", withIdx[2].0)
        XCTAssertEqual("2", withIdx[2].1)
        XCTAssertEqual("currentTime", withIdx[3].0)
        XCTAssertEqual("0", withIdx[3].1)

        let noIdx = YouTubeLoungeClient.buildSetPlaylistByListIdParams(
            videoId: "v1",
            listId: "PL_123",
            currentIndex: nil,
            currentTimeSec: 5
        )
        XCTAssertEqual(3, noIdx.count)
        XCTAssertEqual("currentTime", noIdx[2].0)
        XCTAssertEqual("5", noIdx[2].1)
    }

    func testReducesQueueStateAndPromotesPlaylistOverStaleRemoteQueue() {
        let r1 = YouTubeLoungeClient.reduceQueueState(
            prev: LoungeQueueState(),
            event: .nowPlaying(
                videoId: "q1",
                state: "1",
                listId: "RQ_100",
                videoIds: ["q1", "q2", "q3"],
                currentTimeSec: 10.0
            )
        )
        XCTAssertNil(r1.promotePlaylist)
        XCTAssertTrue(r1.state.hasActiveRemoteQueue)
        XCTAssertEqual(["q1", "q2", "q3"], r1.state.queueVideoIds)

        let r2 = YouTubeLoungeClient.reduceQueueState(
            prev: r1.state,
            event: .nowPlaying(
                videoId: "p1",
                state: "1",
                listId: "PL_ABC",
                videoIds: ["q1", "q2", "q3"],
                currentIndex: 0,
                currentTimeSec: 1.0
            )
        )
        XCTAssertEqual(
            PlaylistPromotionRequest(videoId: "p1", listId: "PL_ABC", currentIndex: 0, currentTimeSec: 1),
            r2.promotePlaylist
        )
        XCTAssertEqual("PL_ABC", r2.state.listId)
        XCTAssertEqual([], r2.state.queueVideoIds)
        XCTAssertFalse(r2.state.hasActiveRemoteQueue)

        let r3 = YouTubeLoungeClient.reduceQueueState(
            prev: r2.state,
            event: .nowPlaying(
                videoId: "p1",
                state: "1",
                listId: "PL_ABC",
                currentTimeSec: 2.0
            )
        )
        XCTAssertNil(r3.promotePlaylist)

        let initialPlaylist = YouTubeLoungeClient.reduceQueueState(
            prev: LoungeQueueState(),
            event: .nowPlaying(
                videoId: "p1",
                state: "1",
                listId: "PL_ABC",
                currentTimeSec: 1.0
            )
        )
        XCTAssertNil(initialPlaylist.promotePlaylist)

        let midway = YouTubeLoungeClient.reduceQueueState(
            prev: r1.state,
            event: .nowPlaying(
                videoId: "p2",
                state: "1",
                listId: "PL_ABC",
                currentTimeSec: 45.0
            )
        )
        XCTAssertNil(midway.promotePlaylist)

        var playlistWithQueue = r2.state
        playlistWithQueue.queueVideoIds = ["p1", "p2"]
        let r6 = YouTubeLoungeClient.reduceQueueState(
            prev: playlistWithQueue,
            event: .nowPlaying(
                videoId: "solo_9",
                state: "1",
                listId: nil,
                videoIds: [],
                currentTimeSec: 0.5
            )
        )
        XCTAssertNil(r6.state.listId)
        XCTAssertEqual([], r6.state.queueVideoIds)

        let r7 = YouTubeLoungeClient.reduceQueueState(
            prev: LoungeQueueState(videoId: "q1", listId: "RQ_100", queueVideoIds: ["q1", "q2"]),
            event: .playlistModified(
                videoId: "p1",
                listId: "PL_NEW",
                videoIds: [],
                currentIndex: 0
            )
        )
        XCTAssertEqual("PL_NEW", r7.state.listId)
        XCTAssertEqual([], r7.state.queueVideoIds)
    }
}
