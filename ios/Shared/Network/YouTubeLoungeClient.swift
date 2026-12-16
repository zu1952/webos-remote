import Darwin
import Foundation

struct DialYouTubeInfo: Equatable {
    let state: String
    let screenId: String?
    let loungeToken: String?
    var brand: String? = nil
    var model: String? = nil
    var hasObfuscatedId: Bool = false
    var dialAppUrl: String? = nil
}

struct YouTubePairedScreen: Equatable {
    let screenId: String
    var loungeToken: String? = nil
    var name: String? = nil
}

struct YouTubeNowPlaying: Equatable {
    let videoId: String?
    let title: String?
    let channelName: String?
    let isPlaying: Bool?
    var listId: String? = nil
    var queueVideoIds: [String] = []
    var upNextVideoId: String? = nil
}

enum LoungeEvent: Equatable {
    case session(sid: String? = nil, gsessionid: String? = nil, aid: Int64? = nil)
    case nowPlaying(
        videoId: String?,
        state: String?,
        aid: Int64? = nil,
        listId: String? = nil,
        videoIds: [String] = [],
        currentIndex: Int? = nil,
        currentTimeSec: Double? = nil
    )
    case playlistModified(
        videoId: String? = nil,
        listId: String? = nil,
        videoIds: [String] = [],
        currentIndex: Int? = nil,
        aid: Int64? = nil
    )
    case autoplayUpNext(videoId: String?, aid: Int64? = nil)
    case stateChange(state: String?, aid: Int64? = nil, currentTimeSec: Double? = nil)
}

struct LoungeQueueState: Equatable {
    var videoId: String? = nil
    var listId: String? = nil
    var queueVideoIds: [String] = []
    var upNextVideoId: String? = nil
    var hasActiveRemoteQueue: Bool = false
    var remoteQueueIds: [String] = []
    var lastPromotedPlaylistKey: String? = nil
}

struct PlaylistPromotionRequest: Equatable {
    let videoId: String
    let listId: String
    var currentIndex: Int? = nil
    var currentTimeSec: Int = 0
}

struct LoungeStateReduction: Equatable {
    let state: LoungeQueueState
    var promotePlaylist: PlaylistPromotionRequest? = nil
}

final class YouTubeLoungeClient {
    static let shared = YouTubeLoungeClient()

    private static let clientName = "webOS Remote"
    private static let userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private let shortSession: URLSession
    private let longPollSession: URLSession
    private let cacheLock = NSLock()
    private var metadataCache: [String: (String, String)] = [:]

    private final class ActiveLoungeSession {
        let clientUuid: String
        let token: String
        let sid: String
        let gsessionid: String
        private let lock = NSLock()
        private var _lastAid: Int64 = 0
        private var _lastKnownTimeSec: Double = 0
        private var _lastTimeUpdatedAt: Date = Date()
        private var _isPlaying: Bool = false
        private var _hasActiveRemoteQueue: Bool = false
        private var _remoteQueueIds: [String] = []
        private var _remoteQueueDirtyFromCommand: Bool = false
        private var _ridCounter: Int = 1
        private var _ofsCounter: Int = 0

        init(
            clientUuid: String,
            token: String,
            sid: String,
            gsessionid: String,
            lastAid: Int64,
            lastKnownTimeSec: Double = 0,
            lastTimeUpdatedAt: Date = Date(),
            isPlaying: Bool = false
        ) {
            self.clientUuid = clientUuid
            self.token = token
            self.sid = sid
            self.gsessionid = gsessionid
            self._lastAid = lastAid
            self._lastKnownTimeSec = lastKnownTimeSec
            self._lastTimeUpdatedAt = lastTimeUpdatedAt
            self._isPlaying = isPlaying
        }

        var lastAid: Int64 {
            get { lock.lock(); defer { lock.unlock() }; return _lastAid }
            set { lock.lock(); defer { lock.unlock() }; _lastAid = newValue }
        }

        func updatePlaybackClock(timeSec: Double, isPlaying: Bool) {
            lock.lock()
            _lastKnownTimeSec = max(timeSec, 0)
            _lastTimeUpdatedAt = Date()
            _isPlaying = isPlaying
            lock.unlock()
        }

        func markRemoteQueueState(active: Bool, queueIds: [String]? = nil, markDirty: Bool = false) {
            lock.lock()
            _hasActiveRemoteQueue = active
            if let queueIds {
                _remoteQueueIds = queueIds
            } else if !active {
                _remoteQueueIds = []
            }
            if markDirty {
                _remoteQueueDirtyFromCommand = true
            }
            lock.unlock()
        }

        func consumeRemoteQueueDirtyFlag() -> (active: Bool, queueIds: [String])? {
            lock.lock()
            defer { lock.unlock() }
            guard _remoteQueueDirtyFromCommand else { return nil }
            _remoteQueueDirtyFromCommand = false
            return (_hasActiveRemoteQueue, _remoteQueueIds)
        }

        func estimatedCurrentTimeSec(now: Date = Date()) -> Int {
            lock.lock()
            let base = max(_lastKnownTimeSec, 0)
            let elapsed = _isPlaying ? max(now.timeIntervalSince(_lastTimeUpdatedAt), 0) : 0
            lock.unlock()
            return max(Int(base + elapsed), 0)
        }

        func nextRid() -> Int {
            lock.lock(); defer { lock.unlock() }
            _ridCounter += 1
            return _ridCounter
        }

        func nextOfs() -> Int {
            lock.lock(); defer { lock.unlock() }
            let val = _ofsCounter
            _ofsCounter += 1
            return val
        }
    }

    private let sessionLock = NSLock()
    private var activeSession: ActiveLoungeSession?

    var isSessionActive: Bool {
        sessionLock.lock()
        let active = (activeSession != nil)
        sessionLock.unlock()
        return active
    }

    private init() {
        let shortConfig = URLSessionConfiguration.default
        shortConfig.timeoutIntervalForRequest = 6
        shortConfig.timeoutIntervalForResource = 10
        shortSession = URLSession(configuration: shortConfig)

        let pollConfig = URLSessionConfiguration.default
        pollConfig.timeoutIntervalForRequest = 45
        // Leave timeoutIntervalForResource at Apple's default so BrowserChannel streaming isn't killed every 60s.
        longPollSession = URLSession(configuration: pollConfig)
    }

    static func isRealPlaylistId(_ listId: String?) -> Bool {
        guard let clean = listId?.trimmingCharacters(in: .whitespacesAndNewlines), !clean.isEmpty else {
            return false
        }
        return !clean.uppercased().hasPrefix("RQ")
    }

    static func sliceQueueFromCurrent(
        _ videoIds: [String],
        currentVideoId: String?,
        limit: Int = 20
    ) -> [String] {
        let cleaned = videoIds
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        let cleanCurrent = currentVideoId?.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedCurrent = (cleanCurrent?.isEmpty == false) ? cleanCurrent : nil
        let fromCurrent: ArraySlice<String>
        if let resolvedCurrent, let idx = cleaned.lastIndex(of: resolvedCurrent) {
            fromCurrent = cleaned[idx...]
        } else {
            fromCurrent = cleaned[...]
        }
        var seen: Set<String> = []
        var unique: [String] = []
        for id in fromCurrent {
            if seen.insert(id).inserted {
                unique.append(id)
            }
        }
        if let resolvedCurrent, !seen.contains(resolvedCurrent) {
            return Array(([resolvedCurrent] + unique).prefix(limit))
        }
        return Array(unique.prefix(limit))
    }

    static func buildSetPlaylistByListIdParams(
        videoId: String,
        listId: String,
        currentIndex: Int? = nil,
        currentTimeSec: Int = 0
    ) -> [(String, String)] {
        var params: [(String, String)] = [
            ("videoId", videoId.trimmingCharacters(in: .whitespacesAndNewlines)),
            ("listId", listId.trimmingCharacters(in: .whitespacesAndNewlines))
        ]
        if let currentIndex, currentIndex >= 0 {
            params.append(("currentIndex", String(currentIndex)))
        }
        params.append(("currentTime", String(max(currentTimeSec, 0))))
        return params
    }

    static func reduceQueueState(
        prev: LoungeQueueState,
        event: LoungeEvent
    ) -> LoungeStateReduction {
        switch event {
        case let .nowPlaying(videoId, _, _, listId, videoIds, currentIndex, currentTimeSec):
            let rawVideoId = videoId?.trimmingCharacters(in: .whitespacesAndNewlines)
            guard let cleanVideoId = rawVideoId, !cleanVideoId.isEmpty else {
                return LoungeStateReduction(state: LoungeQueueState(), promotePlaylist: nil)
            }

            let videoChanged = (cleanVideoId != prev.videoId)
            let cleanedListId = listId?.trimmingCharacters(in: .whitespacesAndNewlines)
            let nextListId: String? = (cleanedListId?.isEmpty == false)
                ? cleanedListId
                : (videoChanged ? nil : prev.listId)
            let listChanged = (nextListId != prev.listId)
            let realPlaylist = isRealPlaylistId(nextListId)
            let staleRemoteOverlap = realPlaylist &&
                prev.hasActiveRemoteQueue &&
                videoIds.count >= 2 &&
                (videoIds == prev.remoteQueueIds ||
                    (!videoIds.contains(cleanVideoId) && videoIds.contains(where: { prev.remoteQueueIds.contains($0) })))
            let promotionKey = nextListId.map { "\($0)|\(cleanVideoId)" }
            let withinStartWindow = (currentTimeSec ?? 0.0) <= 5.0
            let shouldPromote = prev.hasActiveRemoteQueue &&
                realPlaylist &&
                (listChanged || staleRemoteOverlap) &&
                withinStartWindow &&
                promotionKey != prev.lastPromotedPlaylistKey

            let nextQueueIds: [String]
            if shouldPromote || staleRemoteOverlap {
                nextQueueIds = []
            } else if !videoIds.isEmpty {
                nextQueueIds = videoIds
            } else if listChanged {
                nextQueueIds = []
            } else if videoChanged && !prev.queueVideoIds.isEmpty && !prev.queueVideoIds.contains(cleanVideoId) {
                nextQueueIds = []
            } else {
                nextQueueIds = prev.queueVideoIds
            }

            let nextUpNext: String?
            if listChanged || prev.upNextVideoId == cleanVideoId || (videoChanged && !nextQueueIds.contains(cleanVideoId)) {
                nextUpNext = nil
            } else {
                nextUpNext = prev.upNextVideoId
            }

            let nextHasRemoteQueue: Bool
            let resolvedRemoteQueueIds: [String]
            let nextPromotedKey: String?
            if shouldPromote {
                nextHasRemoteQueue = false
                resolvedRemoteQueueIds = []
                nextPromotedKey = promotionKey
            } else if !realPlaylist && nextQueueIds.count >= 2 {
                nextHasRemoteQueue = true
                resolvedRemoteQueueIds = nextQueueIds
                nextPromotedKey = prev.lastPromotedPlaylistKey
            } else if realPlaylist {
                nextHasRemoteQueue = false
                resolvedRemoteQueueIds = []
                nextPromotedKey = prev.lastPromotedPlaylistKey
            } else {
                nextHasRemoteQueue = prev.hasActiveRemoteQueue && nextQueueIds.count >= 2
                resolvedRemoteQueueIds = nextHasRemoteQueue ? prev.remoteQueueIds : []
                nextPromotedKey = prev.lastPromotedPlaylistKey
            }

            let promoteReq: PlaylistPromotionRequest?
            if shouldPromote, let targetListId = nextListId {
                promoteReq = PlaylistPromotionRequest(
                    videoId: cleanVideoId,
                    listId: targetListId,
                    currentIndex: currentIndex,
                    currentTimeSec: max(Int(currentTimeSec ?? 0), 0)
                )
            } else {
                promoteReq = nil
            }

            return LoungeStateReduction(
                state: LoungeQueueState(
                    videoId: cleanVideoId,
                    listId: nextListId,
                    queueVideoIds: nextQueueIds,
                    upNextVideoId: nextUpNext,
                    hasActiveRemoteQueue: nextHasRemoteQueue,
                    remoteQueueIds: resolvedRemoteQueueIds,
                    lastPromotedPlaylistKey: nextPromotedKey
                ),
                promotePlaylist: promoteReq
            )

        case let .playlistModified(videoId, listId, videoIds, currentIndex, _):
            let cleanedVideoId = videoId?.trimmingCharacters(in: .whitespacesAndNewlines)
            let rawVideoId = (cleanedVideoId?.isEmpty == false) ? cleanedVideoId : prev.videoId
            let cleanedListId = listId?.trimmingCharacters(in: .whitespacesAndNewlines)
            let nextListId = (cleanedListId?.isEmpty == false) ? cleanedListId : prev.listId
            let listChanged = (listId != nil) && (nextListId != prev.listId)
            let realPlaylist = isRealPlaylistId(nextListId)
            let staleRemoteOverlap = realPlaylist &&
                prev.hasActiveRemoteQueue &&
                videoIds.count >= 2 &&
                (videoIds == prev.remoteQueueIds ||
                    (rawVideoId != nil && !videoIds.contains(rawVideoId!) && videoIds.contains(where: { prev.remoteQueueIds.contains($0) })))
            let promotionKey: String? = if let nextListId, let rawVideoId { "\(nextListId)|\(rawVideoId)" } else { nil }
            let shouldPromote = prev.hasActiveRemoteQueue &&
                realPlaylist &&
                rawVideoId != nil &&
                (listChanged || staleRemoteOverlap) &&
                promotionKey != prev.lastPromotedPlaylistKey

            let nextQueueIds: [String]
            if shouldPromote || staleRemoteOverlap {
                nextQueueIds = []
            } else if !videoIds.isEmpty {
                nextQueueIds = videoIds
            } else if listChanged {
                nextQueueIds = []
            } else {
                nextQueueIds = prev.queueVideoIds
            }

            let nextUpNext: String?
            if listChanged || (rawVideoId != nil && prev.upNextVideoId == rawVideoId) {
                nextUpNext = nil
            } else {
                nextUpNext = prev.upNextVideoId
            }

            let nextHasRemoteQueue: Bool
            let resolvedRemoteQueueIds: [String]
            let nextPromotedKey: String?
            if shouldPromote {
                nextHasRemoteQueue = false
                resolvedRemoteQueueIds = []
                nextPromotedKey = promotionKey
            } else if !realPlaylist && nextQueueIds.count >= 2 {
                nextHasRemoteQueue = true
                resolvedRemoteQueueIds = nextQueueIds
                nextPromotedKey = prev.lastPromotedPlaylistKey
            } else if realPlaylist {
                nextHasRemoteQueue = false
                resolvedRemoteQueueIds = []
                nextPromotedKey = prev.lastPromotedPlaylistKey
            } else {
                nextHasRemoteQueue = prev.hasActiveRemoteQueue && nextQueueIds.count >= 2
                resolvedRemoteQueueIds = nextHasRemoteQueue ? prev.remoteQueueIds : []
                nextPromotedKey = prev.lastPromotedPlaylistKey
            }

            let promoteReq: PlaylistPromotionRequest?
            if shouldPromote, let targetListId = nextListId, let targetVideoId = rawVideoId {
                promoteReq = PlaylistPromotionRequest(
                    videoId: targetVideoId,
                    listId: targetListId,
                    currentIndex: currentIndex,
                    currentTimeSec: 0
                )
            } else {
                promoteReq = nil
            }

            var updated = prev
            updated.videoId = rawVideoId
            updated.listId = nextListId
            updated.queueVideoIds = nextQueueIds
            updated.upNextVideoId = nextUpNext
            updated.hasActiveRemoteQueue = nextHasRemoteQueue
            updated.remoteQueueIds = resolvedRemoteQueueIds
            updated.lastPromotedPlaylistKey = nextPromotedKey
            return LoungeStateReduction(state: updated, promotePlaylist: promoteReq)

        case let .autoplayUpNext(videoId, _):
            var updated = prev
            updated.upNextVideoId = videoId
            return LoungeStateReduction(state: updated, promotePlaylist: nil)

        case .session, .stateChange:
            return LoungeStateReduction(state: prev, promotePlaylist: nil)
        }
    }

    func sendNextVideo() async -> Bool {
        await sendCommand("next")
    }

    func addVideoToQueue(_ videoId: String) async -> Bool {
        let session = sessionLock.withLock { activeSession }
        guard let session else { return false }
        let clean = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return false }
        let ok = await sendCommandInternal(session: session, command: "addVideo", params: [("videoId", clean)])
        if ok {
            session.markRemoteQueueState(active: true, queueIds: nil, markDirty: true)
        }
        return ok
    }

    func insertVideoNext(_ videoId: String) async -> Bool {
        let session = sessionLock.withLock { activeSession }
        guard let session else { return false }
        let clean = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return false }
        let ok = await sendCommandInternal(session: session, command: "insertVideo", params: [("videoId", clean)])
        if ok {
            session.markRemoteQueueState(active: true, queueIds: nil, markDirty: true)
        }
        return ok
    }

    func removeVideoFromQueue(_ videoId: String) async -> Bool {
        let session = sessionLock.withLock { activeSession }
        guard let session else { return false }
        let clean = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return false }
        let ok = await sendCommandInternal(session: session, command: "removeVideo", params: [("videoId", clean)])
        if ok {
            session.markRemoteQueueState(active: true, queueIds: nil, markDirty: true)
        }
        return ok
    }

    func setPlaylistQueue(
        videoId: String,
        videoIds: [String],
        currentIndex: Int,
        currentTimeSec: Int? = nil
    ) async -> Bool {
        let session = sessionLock.withLock { activeSession }
        guard let session else { return false }

        let cleanVideoId = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanIds = videoIds.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty }
        guard !cleanVideoId.isEmpty, !cleanIds.isEmpty else { return false }

        let safeIndex = min(max(currentIndex, 0), cleanIds.count - 1)
        let timeSec = max(currentTimeSec ?? session.estimatedCurrentTimeSec(), 0)
        let ok = await sendCommandInternal(
            session: session,
            command: "setPlaylist",
            params: [
                ("videoId", cleanVideoId),
                ("videoIds", cleanIds.joined(separator: ",")),
                ("currentIndex", String(safeIndex)),
                ("currentTime", String(timeSec)),
                ("listId", "")
            ]
        )
        if ok {
            session.markRemoteQueueState(
                active: cleanIds.count >= 2,
                queueIds: cleanIds.count >= 2 ? cleanIds : [],
                markDirty: true
            )
        }
        return ok
    }

    func setPlaylistByListId(
        videoId: String,
        listId: String,
        currentIndex: Int? = nil,
        currentTimeSec: Int? = nil
    ) async -> Bool {
        let session = sessionLock.withLock { activeSession }
        guard let session else { return false }

        let cleanVideoId = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanListId = listId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanVideoId.isEmpty, !cleanListId.isEmpty else { return false }

        let timeSec = max(currentTimeSec ?? session.estimatedCurrentTimeSec(), 0)
        let ok = await sendCommandInternal(
            session: session,
            command: "setPlaylist",
            params: Self.buildSetPlaylistByListIdParams(
                videoId: cleanVideoId,
                listId: cleanListId,
                currentIndex: currentIndex,
                currentTimeSec: timeSec
            )
        )
        if ok {
            session.markRemoteQueueState(active: false, queueIds: [], markDirty: true)
        }
        return ok
    }

    func playSingleVideo(_ videoId: String) async -> Bool {
        let session = sessionLock.withLock { activeSession }
        guard let session else { return false }

        let clean = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return false }

        let ok = await sendCommandInternal(
            session: session,
            command: "setPlaylist",
            params: [
                ("videoId", clean),
                ("videoIds", clean),
                ("currentIndex", "0"),
                ("currentTime", "0"),
                ("listId", "")
            ]
        )
        if ok {
            session.markRemoteQueueState(active: false, queueIds: [], markDirty: true)
        }
        return ok
    }

    func clearPlaylist() async -> Bool {
        let session = sessionLock.withLock { activeSession }
        guard let session else { return false }
        let ok = await sendCommandInternal(session: session, command: "clearPlaylist")
        if ok {
            session.markRemoteQueueState(active: false, queueIds: [], markDirty: true)
        }
        return ok
    }

    static func buildCommandFormParams(
        ofs: Int,
        command: String,
        params: [(String, String)] = []
    ) -> [(String, String)] {
        var pairs: [(String, String)] = [
            ("count", "1"),
            ("ofs", String(ofs)),
            ("req0__sc", command)
        ]
        for (k, v) in params {
            pairs.append(("req0_\(k)", v))
        }
        return pairs
    }

    func sendCommand(_ command: String, params: [(String, String)] = []) async -> Bool {
        let session = sessionLock.withLock { activeSession }
        guard let session else { return false }
        return await sendCommandInternal(session: session, command: command, params: params)
    }

    private func sendCommandInternal(
        session: ActiveLoungeSession,
        command: String,
        params: [(String, String)] = []
    ) async -> Bool {
        guard let url = Self.buildLoungeBindURL(
            clientUuid: session.clientUuid,
            token: session.token,
            rid: String(session.nextRid()),
            sid: session.sid,
            gsessionid: session.gsessionid,
            aid: session.lastAid
        ) else { return false }

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue(session.token, forHTTPHeaderField: "X-YouTube-LoungeId-Token")
        req.setValue("https://www.youtube.com", forHTTPHeaderField: "Origin")
        req.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
        req.setValue("application/x-www-form-urlencoded; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = Self.formEncode(
            Self.buildCommandFormParams(ofs: session.nextOfs(), command: command, params: params)
        )

        guard let (_, resp) = try? await shortSession.data(for: req),
              let http = resp as? HTTPURLResponse else {
            return false
        }
        return (200...299).contains(http.statusCode)
    }

    static func parseDialXml(_ xml: String) -> DialYouTubeInfo? {
        guard !xml.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return nil }
        func extractTag(_ tag: String) -> String? {
            let pattern = "<(?:[A-Za-z0-9_-]+:)?\(tag)(?:\\s[^>]*)?>([^<]*)</(?:[A-Za-z0-9_-]+:)?\(tag)>"
            guard let regex = try? NSRegularExpression(
                pattern: pattern,
                options: [.caseInsensitive, .dotMatchesLineSeparators]
            ) else { return nil }
            let range = NSRange(xml.startIndex..<xml.endIndex, in: xml)
            guard let match = regex.firstMatch(in: xml, options: [], range: range),
                  match.numberOfRanges > 1,
                  let swiftRange = Range(match.range(at: 1), in: xml) else {
                return nil
            }
            let val = xml[swiftRange].trimmingCharacters(in: .whitespacesAndNewlines)
            return val.isEmpty ? nil : val
        }

        guard let state = extractTag("state") else { return nil }
        let screenId = extractTag("screenId")
        let loungeToken = extractTag("loungeToken")
        let brand = extractTag("brand")
        let model = extractTag("model")
        let hasObfuscatedId = extractTag("oisi") != nil || extractTag("yumi") != nil
        return DialYouTubeInfo(
            state: state,
            screenId: screenId,
            loungeToken: loungeToken,
            brand: brand,
            model: model,
            hasObfuscatedId: hasObfuscatedId
        )
    }

    static func parsePairedScreenJson(_ raw: String) -> YouTubePairedScreen? {
        guard let data = raw.data(using: .utf8),
              let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
              let screen = json["screen"] as? [String: Any],
              let rawScreenId = screen["screenId"] as? String else {
            return nil
        }
        let screenId = rawScreenId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !screenId.isEmpty else { return nil }
        let token = (screen["loungeToken"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        let name = (screen["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        return YouTubePairedScreen(
            screenId: screenId,
            loungeToken: (token?.isEmpty == false) ? token : nil,
            name: (name?.isEmpty == false) ? name : nil
        )
    }

    func pairWithTvCode(_ pairingCode: String) async -> YouTubePairedScreen? {
        let digits = pairingCode.filter(\.isNumber)
        guard digits.count >= 9 else { return nil }
        return await fetchScreenByPairingCode(digits)
    }

    private func fetchScreenByPairingCode(_ pairingCode: String) async -> YouTubePairedScreen? {
        guard let url = URL(string: "https://www.youtube.com/api/lounge/pairing/get_screen") else {
            return nil
        }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("https://www.youtube.com", forHTTPHeaderField: "Origin")
        req.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
        req.setValue("application/x-www-form-urlencoded; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = Self.formEncode([("pairing_code", pairingCode)])

        guard let (data, resp) = try? await shortSession.data(for: req),
              let http = resp as? HTTPURLResponse,
              (200...299).contains(http.statusCode),
              let raw = String(data: data, encoding: .utf8) else {
            return nil
        }
        return Self.parsePairedScreenJson(raw)
    }

    func smoothPairViaDial(dialYouTubeUrl: String) async -> YouTubePairedScreen? {
        let target = dialYouTubeUrl.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !target.isEmpty, let url = URL(string: target) else { return nil }

        let pairingUuid = UUID().uuidString
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("https://www.youtube.com", forHTTPHeaderField: "Origin")
        req.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
        req.setValue("text/plain; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = Data("pairingCode=\(pairingUuid)&theme=cl".utf8)

        guard let (_, resp) = try? await shortSession.data(for: req),
              let http = resp as? HTTPURLResponse,
              (200...299).contains(http.statusCode) else {
            return nil
        }

        let backoffsNs: [UInt64] = [700_000_000, 1_100_000_000, 1_600_000_000, 2_200_000_000]
        for waitNs in backoffsNs {
            try? await Task.sleep(nanoseconds: waitNs)
            if Task.isCancelled { break }
            if let paired = await fetchScreenByPairingCode(pairingUuid) {
                return paired
            }
        }
        return nil
    }

    static func mapLoungeStateToPlaying(_ state: String?) -> Bool? {
        switch state?.trimmingCharacters(in: .whitespacesAndNewlines) {
        case "1": return true
        case "2", "0", "-1": return false
        default: return nil
        }
    }

    static func parseOEmbedJson(_ raw: String) -> (String, String)? {
        guard let data = raw.data(using: .utf8),
              let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
              let rawTitle = json["title"] as? String else {
            return nil
        }
        let title = rawTitle.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !title.isEmpty else { return nil }
        let author = (json["author_name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return (title, author)
    }

    static func parseBrowserChannelChunks(_ raw: String) -> [LoungeEvent] {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return [] }
        var events: [LoungeEvent] = []
        var idx = trimmed.startIndex
        while idx < trimmed.endIndex {
            guard let start = trimmed[idx...].firstIndex(of: "[") else { break }
            guard let end = findMatchingJsonArrayEnd(in: trimmed, start: start) else { break }
            let slice = String(trimmed[start...end])
            if let data = slice.data(using: .utf8),
               let rootArray = (try? JSONSerialization.jsonObject(with: data)) as? [Any] {
                extractEventsFromChunkArray(rootArray, out: &events)
            }
            idx = trimmed.index(after: end)
        }
        return events
    }

    static func findMatchingJsonArrayEnd(in text: String, start: String.Index) -> String.Index? {
        var depth = 0
        var inString = false
        var escaped = false
        var idx = start
        while idx < text.endIndex {
            let ch = text[idx]
            if escaped {
                escaped = false
            } else if ch == "\\" && inString {
                escaped = true
            } else if ch == "\"" {
                inString.toggle()
            } else if !inString {
                if ch == "[" {
                    depth += 1
                } else if ch == "]" {
                    depth -= 1
                    if depth == 0 { return idx }
                }
            }
            idx = text.index(after: idx)
        }
        return nil
    }

    private static func extractEventsFromChunkArray(_ root: [Any], out: inout [LoungeEvent]) {
        guard !root.isEmpty else { return }
        let first = root[0]
        if (first is NSNumber || (first as? String).flatMap({ Int64($0) }) != nil),
           root.count == 2,
           root[1] is [Any] {
            parseEnvelope(root, out: &out)
            return
        }
        for item in root {
            if let arr = item as? [Any] {
                parseEnvelope(arr, out: &out)
            }
        }
    }

    private static func parseVideoIdList(_ raw: String?) -> [String] {
        (raw ?? "")
            .split(separator: ",")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
    }

    private static func nonEmptyString(_ raw: Any?) -> String? {
        guard let raw, !(raw is NSNull) else { return nil }
        let str: String
        if let s = raw as? String {
            str = s.trimmingCharacters(in: .whitespacesAndNewlines)
        } else if let n = raw as? NSNumber {
            if CFGetTypeID(n) == CFBooleanGetTypeID() {
                str = n.boolValue ? "true" : "false"
            } else {
                str = n.stringValue
            }
        } else {
            str = "\(raw)".trimmingCharacters(in: .whitespacesAndNewlines)
        }
        guard !str.isEmpty, str.caseInsensitiveCompare("null") != .orderedSame else { return nil }
        return str
    }

    private static func parseEnvelope(_ envelope: [Any], out: inout [LoungeEvent]) {
        guard envelope.count >= 2 else { return }
        let aid: Int64?
        if let num = envelope[0] as? NSNumber {
            aid = num.int64Value
        } else if let str = envelope[0] as? String {
            aid = Int64(str)
        } else {
            aid = nil
        }

        guard let payload = envelope[1] as? [Any], !payload.isEmpty,
              let cmd = nonEmptyString(payload[0]) else {
            return
        }

        switch cmd {
        case "c":
            let sid = payload.count > 1 ? nonEmptyString(payload[1]) : nil
            out.append(.session(sid: sid, gsessionid: nil, aid: aid))
        case "S":
            let gsid = payload.count > 1 ? nonEmptyString(payload[1]) : nil
            out.append(.session(sid: nil, gsessionid: gsid, aid: aid))
        case "nowPlaying":
            let obj = (payload.count > 1 ? payload[1] as? [String: Any] : nil) ?? [:]
            let videoId = nonEmptyString(obj["videoId"])
            let state = nonEmptyString(obj["state"])
            let listId = nonEmptyString(obj["listId"])
            let videoIds = parseVideoIdList(nonEmptyString(obj["videoIds"]))
            let currentIndex = nonEmptyString(obj["currentIndex"]).flatMap(Int.init)
            let currentTimeSec = nonEmptyString(obj["currentTime"]).flatMap(Double.init)
            out.append(.nowPlaying(
                videoId: videoId,
                state: state,
                aid: aid,
                listId: listId,
                videoIds: videoIds,
                currentIndex: currentIndex,
                currentTimeSec: currentTimeSec
            ))
        case "playlistModified":
            let obj = (payload.count > 1 ? payload[1] as? [String: Any] : nil) ?? [:]
            let videoId = nonEmptyString(obj["videoId"])
            let listId = nonEmptyString(obj["listId"])
            let videoIds = parseVideoIdList(nonEmptyString(obj["videoIds"]))
            let currentIndex = nonEmptyString(obj["currentIndex"]).flatMap(Int.init)
            out.append(.playlistModified(
                videoId: videoId,
                listId: listId,
                videoIds: videoIds,
                currentIndex: currentIndex,
                aid: aid
            ))
        case "autoplayUpNext":
            let obj = (payload.count > 1 ? payload[1] as? [String: Any] : nil) ?? [:]
            let videoId = nonEmptyString(obj["videoId"])
            out.append(.autoplayUpNext(videoId: videoId, aid: aid))
        case "onStateChange":
            let obj = (payload.count > 1 ? payload[1] as? [String: Any] : nil) ?? [:]
            let state = nonEmptyString(obj["state"])
            let currentTimeSec = nonEmptyString(obj["currentTime"]).flatMap(Double.init)
            out.append(.stateChange(state: state, aid: aid, currentTimeSec: currentTimeSec))
        default:
            if let aid {
                out.append(.session(sid: nil, gsessionid: nil, aid: aid))
            }
        }
    }

    func fetchDialDeviceInfo(tvIp: String) async -> DialYouTubeInfo? {
        await discoverDialYouTube(tvIp: tvIp, requireLoungeId: false)
    }

    func discoverDialYouTube(tvIp: String, requireLoungeId: Bool = true) async -> DialYouTubeInfo? {
        let cleanIp = tvIp.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanIp.isEmpty else { return nil }

        let locations = await Task.detached(priority: .utility) {
            Self.discoverDialLocations(tvIp: cleanIp)
        }.value

        var appBaseUrls: [String] = []
        for loc in locations {
            guard let url = URL(string: loc) else { continue }
            var req = URLRequest(url: url)
            req.httpMethod = "GET"
            req.timeoutInterval = 2.0
            if let (_, resp) = try? await shortSession.data(for: req),
               let http = resp as? HTTPURLResponse,
               let appUrl = http.value(forHTTPHeaderField: "Application-URL")?
                   .trimmingCharacters(in: .whitespacesAndNewlines)
                   .trimmingCharacters(in: CharacterSet(charactersIn: "/")),
               !appUrl.isEmpty,
               !appBaseUrls.contains(appUrl) {
                appBaseUrls.append(appUrl)
            }
        }

        var candidateYtUrls: [String] = appBaseUrls.map { "\($0)/YouTube" }
        if candidateYtUrls.isEmpty {
            candidateYtUrls = [
                "http://\(cleanIp):36866/apps/YouTube",
                "http://\(cleanIp):1504/ws/apps/YouTube",
                "http://\(cleanIp):3000/dial/apps/YouTube"
            ]
        }

        for ytUrl in candidateYtUrls {
            guard let url = URL(string: ytUrl) else { continue }
            var req = URLRequest(url: url)
            req.httpMethod = "GET"
            req.setValue("https://www.youtube.com", forHTTPHeaderField: "Origin")
            req.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
            req.timeoutInterval = 2.2
            guard let (data, resp) = try? await shortSession.data(for: req),
                  let http = resp as? HTTPURLResponse,
                  (200...299).contains(http.statusCode),
                  let body = String(data: data, encoding: .utf8),
                  var info = Self.parseDialXml(body) else {
                continue
            }
            info.dialAppUrl = ytUrl
            let hasTargetInfo: Bool
            if requireLoungeId {
                hasTargetInfo = (info.screenId?.isEmpty == false) || (info.loungeToken?.isEmpty == false)
            } else {
                hasTargetInfo =
                    (info.brand?.isEmpty == false) ||
                    (info.model?.isEmpty == false) ||
                    (info.screenId?.isEmpty == false) ||
                    info.hasObfuscatedId ||
                    info.state.caseInsensitiveCompare("running") == .orderedSame
            }
            if hasTargetInfo {
                return info
            }
        }
        return nil
    }

    private static func discoverDialLocations(tvIp: String) -> [String] {
        var locations: [String] = []
        let fd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        guard fd >= 0 else { return locations }
        defer { Darwin.close(fd) }

        var broadcast: Int32 = 1
        Darwin.setsockopt(fd, SOL_SOCKET, SO_BROADCAST, &broadcast, socklen_t(MemoryLayout<Int32>.size))
        let flags = Darwin.fcntl(fd, F_GETFL, 0)
        _ = Darwin.fcntl(fd, F_SETFL, flags | O_NONBLOCK)

        let searchTargets = ["urn:dial-multiscreen-org:service:dial:1", "ssdp:all"]
        let hosts = ["239.255.255.250", tvIp]
        for host in hosts {
            var addr = sockaddr_in()
            addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
            addr.sin_family = sa_family_t(AF_INET)
            addr.sin_port = UInt16(1900).bigEndian
            guard inet_pton(AF_INET, host, &addr.sin_addr) == 1 else { continue }
            for st in searchTargets {
                let query =
                    "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 1\r\n" +
                    "ST: \(st)\r\n\r\n"
                if let data = query.data(using: .utf8) {
                    data.withUnsafeBytes { rawBuf in
                        guard let base = rawBuf.baseAddress else { return }
                        withUnsafePointer(to: &addr) { addrPtr in
                            addrPtr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                                _ = Darwin.sendto(fd, base, data.count, 0, sockPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
                            }
                        }
                    }
                }
            }
        }

        let deadlineNs = DispatchTime.now().uptimeNanoseconds + 1_400_000_000
        var buffer = [UInt8](repeating: 0, count: 4096)
        let locRegex = try? NSRegularExpression(pattern: "(?im)^LOCATION:\\s*(.+)$", options: [])

        while DispatchTime.now().uptimeNanoseconds < deadlineNs {
            var pfd = pollfd(fd: fd, events: Int16(POLLIN), revents: 0)
            guard Darwin.poll(&pfd, 1, 350) > 0, (pfd.revents & Int16(POLLIN)) != 0 else { continue }

            var senderAddr = sockaddr_in()
            var senderLen = socklen_t(MemoryLayout<sockaddr_in>.size)
            let received = buffer.withUnsafeMutableBytes { rawBuf in
                withUnsafeMutablePointer(to: &senderAddr) { ptr in
                    ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                        Darwin.recvfrom(fd, rawBuf.baseAddress, rawBuf.count, 0, sockPtr, &senderLen)
                    }
                }
            }
            guard received > 0 else { continue }
            var ipBuf = [CChar](repeating: 0, count: Int(INET_ADDRSTRLEN))
            var sinAddr = senderAddr.sin_addr
            guard inet_ntop(AF_INET, &sinAddr, &ipBuf, socklen_t(INET_ADDRSTRLEN)) != nil else { continue }
            guard String(cString: ipBuf) == tvIp,
                  let raw = String(bytes: buffer[0..<received], encoding: .utf8),
                  let locRegex else { continue }

            let range = NSRange(raw.startIndex..<raw.endIndex, in: raw)
            if let match = locRegex.firstMatch(in: raw, options: [], range: range),
               match.numberOfRanges > 1,
               let swiftRange = Range(match.range(at: 1), in: raw) {
                let loc = raw[swiftRange].trimmingCharacters(in: .whitespacesAndNewlines)
                if !loc.isEmpty && !locations.contains(loc) {
                    locations.append(loc)
                }
            }
        }
        return locations
    }

    func fetchLoungeToken(screenId: String) async -> String? {
        let clean = screenId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty,
              let url = URL(string: "https://www.youtube.com/api/lounge/pairing/get_lounge_token_batch") else {
            return nil
        }
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("https://www.youtube.com", forHTTPHeaderField: "Origin")
        req.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
        req.setValue("application/x-www-form-urlencoded; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = Self.formEncode([("screen_ids", clean)])

        guard let (data, resp) = try? await shortSession.data(for: req),
              let http = resp as? HTTPURLResponse,
              (200...299).contains(http.statusCode),
              let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
              let screens = json["screens"] as? [[String: Any]],
              let token = (screens.first?["loungeToken"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
              !token.isEmpty else {
            return nil
        }
        return token
    }

    func fetchVideoMetadata(videoId: String) async -> (String, String)? {
        let cleanId = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanId.isEmpty else { return nil }
        if let cached = cacheLock.withLock({ metadataCache[cleanId] }) {
            return cached
        }

        var comps = URLComponents(string: "https://www.youtube.com/oembed")
        comps?.queryItems = [
            URLQueryItem(name: "url", value: "https://www.youtube.com/watch?v=\(cleanId)"),
            URLQueryItem(name: "format", value: "json")
        ]
        guard let url = comps?.url else { return nil }
        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")

        guard let (data, resp) = try? await shortSession.data(for: req),
              let http = resp as? HTTPURLResponse,
              (200...299).contains(http.statusCode),
              let raw = String(data: data, encoding: .utf8),
              let parsed = Self.parseOEmbedJson(raw) else {
            return nil
        }
        cacheLock.withLock { metadataCache[cleanId] = parsed }
        return parsed
    }

    private static func buildLoungeBindURL(
        clientUuid: String,
        token: String,
        rid: String,
        sid: String? = nil,
        gsessionid: String? = nil,
        aid: Int64? = nil,
        ci: String? = nil
    ) -> URL? {
        var comps = URLComponents(string: "https://www.youtube.com/api/lounge/bc/bind")
        var items: [URLQueryItem] = [
            URLQueryItem(name: "device", value: "REMOTE_CONTROL"),
            URLQueryItem(name: "id", value: clientUuid),
            URLQueryItem(name: "name", value: clientName),
            URLQueryItem(name: "app", value: "youtube-desktop"),
            URLQueryItem(name: "theme", value: "cl"),
            URLQueryItem(name: "mdx-version", value: "3"),
            URLQueryItem(name: "loungeIdToken", value: token),
            URLQueryItem(name: "VER", value: "8"),
            URLQueryItem(name: "v", value: "2"),
            URLQueryItem(name: "RID", value: rid),
            URLQueryItem(name: "CVER", value: "1"),
            URLQueryItem(name: "TYPE", value: "xmlhttp"),
            URLQueryItem(name: "t", value: "1")
        ]
        if let sid { items.append(URLQueryItem(name: "SID", value: sid)) }
        if let gsessionid { items.append(URLQueryItem(name: "gsessionid", value: gsessionid)) }
        if let aid { items.append(URLQueryItem(name: "AID", value: String(aid))) }
        if let ci { items.append(URLQueryItem(name: "CI", value: ci)) }
        comps?.queryItems = items
        return comps?.url
    }

    private static func formEncode(_ pairs: [(String, String)]) -> Data {
        var comps = URLComponents()
        comps.queryItems = pairs.map { URLQueryItem(name: $0.0, value: $0.1) }
        return Data((comps.percentEncodedQuery ?? "").utf8)
    }

    func observeYouTube(
        tvIp: String,
        savedScreenId: String? = nil,
        onDialInfo: (@Sendable (DialYouTubeInfo) -> Void)? = nil,
        onScreenIdResolved: (@Sendable (String) -> Void)? = nil,
        onScreenIdInvalidated: (@Sendable () -> Void)? = nil,
        onPairingRequired: (@Sendable (Bool) -> Void)? = nil,
        onUpdate: @Sendable (YouTubeNowPlaying) -> Void
    ) async {
        let clientUuid = UUID().uuidString
        var cachedScreenId = savedScreenId?.trimmingCharacters(in: .whitespacesAndNewlines)
        if cachedScreenId?.isEmpty == true { cachedScreenId = nil }
        var usingSavedScreenId = (cachedScreenId != nil)
        var savedIdFailures = 0

        func handleSavedScreenIdFailure() -> Bool {
            guard usingSavedScreenId else { return false }
            savedIdFailures += 1
            if savedIdFailures >= 2 {
                cachedScreenId = nil
                usingSavedScreenId = false
                savedIdFailures = 0
                onScreenIdInvalidated?()
                onPairingRequired?(true)
                return true
            }
            return false
        }

        while !Task.isCancelled {
            var dialToken: String? = nil
            if cachedScreenId == nil {
                usingSavedScreenId = false
                savedIdFailures = 0
                let dialInfo = await discoverDialYouTube(tvIp: tvIp, requireLoungeId: false)
                if let dialInfo {
                    onDialInfo?(dialInfo)
                }
                if let discoveredId = dialInfo?.screenId?.trimmingCharacters(in: .whitespacesAndNewlines),
                   !discoveredId.isEmpty {
                    cachedScreenId = discoveredId
                    if let tok = dialInfo?.loungeToken, !tok.isEmpty { dialToken = tok }
                    onScreenIdResolved?(discoveredId)
                    onPairingRequired?(false)
                } else {
                    let smoothPaired: YouTubePairedScreen?
                    if let dialAppUrl = dialInfo?.dialAppUrl, !dialAppUrl.isEmpty,
                       dialInfo?.state.caseInsensitiveCompare("running") == .orderedSame {
                        smoothPaired = await smoothPairViaDial(dialYouTubeUrl: dialAppUrl)
                    } else {
                        smoothPaired = nil
                    }
                    if let paired = smoothPaired {
                        cachedScreenId = paired.screenId
                        if let tok = paired.loungeToken, !tok.isEmpty { dialToken = tok }
                        onScreenIdResolved?(paired.screenId)
                        onPairingRequired?(false)
                    } else {
                        let needsPairing = (dialInfo?.hasObfuscatedId == true) ||
                            (dialInfo?.state.caseInsensitiveCompare("running") == .orderedSame)
                        onPairingRequired?(needsPairing)
                        try? await Task.sleep(nanoseconds: 6_000_000_000)
                        continue
                    }
                }
            } else {
                onPairingRequired?(false)
            }

            guard let screenId = cachedScreenId else { continue }
            let token: String?
            if let dialToken {
                token = dialToken
            } else {
                token = await fetchLoungeToken(screenId: screenId)
            }
            guard let validToken = token, !validToken.isEmpty else {
                if handleSavedScreenIdFailure() {
                    try? await Task.sleep(nanoseconds: 500_000_000)
                } else {
                    try? await Task.sleep(nanoseconds: 4_000_000_000)
                }
                continue
            }

            var sid: String? = nil
            var gsessionid: String? = nil
            var lastAid: Int64 = 0
            var currentTitle: String? = nil
            var currentChannel: String? = nil
            var currentPlaying: Bool? = nil
            var queueState = LoungeQueueState()
            var lastKnownTimeSec: Double = 0
            var lastTimeUpdatedAt = Date()
            var boundSession: ActiveLoungeSession? = nil

            func emitSnapshot() {
                onUpdate(
                    YouTubeNowPlaying(
                        videoId: queueState.videoId,
                        title: currentTitle,
                        channelName: currentChannel,
                        isPlaying: currentPlaying,
                        listId: queueState.listId,
                        queueVideoIds: queueState.queueVideoIds,
                        upNextVideoId: queueState.upNextVideoId
                    )
                )
            }

            func applyEvents(_ events: [LoungeEvent]) async {
                for ev in events {
                    if let dirty = boundSession?.consumeRemoteQueueDirtyFlag() {
                        queueState.hasActiveRemoteQueue = dirty.active
                        queueState.remoteQueueIds = dirty.queueIds
                    }
                    switch ev {
                    case let .session(newSid, newGsid, aid):
                        if let newSid { sid = newSid }
                        if let newGsid { gsessionid = newGsid }
                        if let aid, aid > lastAid { lastAid = aid }
                    case .nowPlaying(_, let state, let aid, _, _, _, let currentTimeSec):
                        if let aid, aid > lastAid { lastAid = aid }
                        let mappedPlaying = Self.mapLoungeStateToPlaying(state)
                        let prevVideoId = queueState.videoId
                        let reduction = Self.reduceQueueState(prev: queueState, event: ev)
                        queueState = reduction.state
                        let nextVideoId = queueState.videoId

                        if let timeSec = currentTimeSec {
                            lastKnownTimeSec = timeSec
                            lastTimeUpdatedAt = Date()
                        } else if nextVideoId != prevVideoId {
                            lastKnownTimeSec = 0
                            lastTimeUpdatedAt = Date()
                        }

                        if nextVideoId == nil {
                            currentTitle = nil
                            currentChannel = nil
                            currentPlaying = mappedPlaying ?? false
                            lastKnownTimeSec = 0
                            emitSnapshot()
                        } else if let vid = nextVideoId {
                            if vid != prevVideoId {
                                let meta = await fetchVideoMetadata(videoId: vid)
                                currentTitle = meta?.0
                                currentChannel = meta?.1
                            }
                            if let mappedPlaying { currentPlaying = mappedPlaying }
                            emitSnapshot()
                        }
                        if let s = boundSession {
                            s.updatePlaybackClock(timeSec: lastKnownTimeSec, isPlaying: currentPlaying == true)
                            s.markRemoteQueueState(active: queueState.hasActiveRemoteQueue, queueIds: queueState.remoteQueueIds)
                            if let promo = reduction.promotePlaylist {
                                _ = await sendCommandInternal(
                                    session: s,
                                    command: "setPlaylist",
                                    params: Self.buildSetPlaylistByListIdParams(
                                        videoId: promo.videoId,
                                        listId: promo.listId,
                                        currentIndex: promo.currentIndex,
                                        currentTimeSec: promo.currentTimeSec
                                    )
                                )
                            }
                        }
                    case .playlistModified(_, _, _, _, let aid):
                        if let aid, aid > lastAid { lastAid = aid }
                        let prevVideoId = queueState.videoId
                        let reduction = Self.reduceQueueState(prev: queueState, event: ev)
                        queueState = reduction.state
                        if let vid = queueState.videoId, vid != prevVideoId {
                            let meta = await fetchVideoMetadata(videoId: vid)
                            currentTitle = meta?.0
                            currentChannel = meta?.1
                        }
                        emitSnapshot()
                        if let s = boundSession {
                            s.markRemoteQueueState(active: queueState.hasActiveRemoteQueue, queueIds: queueState.remoteQueueIds)
                            if let promo = reduction.promotePlaylist {
                                _ = await sendCommandInternal(
                                    session: s,
                                    command: "setPlaylist",
                                    params: Self.buildSetPlaylistByListIdParams(
                                        videoId: promo.videoId,
                                        listId: promo.listId,
                                        currentIndex: promo.currentIndex,
                                        currentTimeSec: promo.currentTimeSec
                                    )
                                )
                            }
                        }
                    case let .autoplayUpNext(_, aid):
                        if let aid, aid > lastAid { lastAid = aid }
                        queueState = Self.reduceQueueState(prev: queueState, event: ev).state
                        emitSnapshot()
                    case let .stateChange(state, aid, currentTimeSec):
                        if let aid, aid > lastAid { lastAid = aid }
                        if let timeSec = currentTimeSec {
                            lastKnownTimeSec = timeSec
                            lastTimeUpdatedAt = Date()
                        }
                        if let mapped = Self.mapLoungeStateToPlaying(state) {
                            currentPlaying = mapped
                            emitSnapshot()
                        }
                        boundSession?.updatePlaybackClock(timeSec: lastKnownTimeSec, isPlaying: currentPlaying == true)
                    }
                }
            }

            guard let bindInitUrl = Self.buildLoungeBindURL(clientUuid: clientUuid, token: validToken, rid: "1") else {
                try? await Task.sleep(nanoseconds: 3_500_000_000)
                continue
            }

            var initReq = URLRequest(url: bindInitUrl)
            initReq.httpMethod = "POST"
            initReq.setValue(validToken, forHTTPHeaderField: "X-YouTube-LoungeId-Token")
            initReq.setValue("https://www.youtube.com", forHTTPHeaderField: "Origin")
            initReq.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
            initReq.setValue("application/x-www-form-urlencoded; charset=utf-8", forHTTPHeaderField: "Content-Type")
            initReq.httpBody = Self.formEncode([("count", "0")])

            var initOk = false
            if let (data, resp) = try? await shortSession.data(for: initReq),
               let http = resp as? HTTPURLResponse,
               (200...299).contains(http.statusCode),
               let raw = String(data: data, encoding: .utf8) {
                await applyEvents(Self.parseBrowserChannelChunks(raw))
                initOk = (sid != nil && gsessionid != nil)
            }

            guard initOk, let sessionSid = sid, let sessionGsid = gsessionid else {
                if handleSavedScreenIdFailure() {
                    try? await Task.sleep(nanoseconds: 500_000_000)
                } else {
                    try? await Task.sleep(nanoseconds: 3_500_000_000)
                }
                continue
            }
            usingSavedScreenId = false
            savedIdFailures = 0

            let session = ActiveLoungeSession(
                clientUuid: clientUuid,
                token: validToken,
                sid: sessionSid,
                gsessionid: sessionGsid,
                lastAid: lastAid,
                lastKnownTimeSec: lastKnownTimeSec,
                lastTimeUpdatedAt: lastTimeUpdatedAt,
                isPlaying: currentPlaying == true
            )
            boundSession = session
            sessionLock.withLock {
                activeSession = session
            }

            let getNowPlayingTask = Task {
                try? await Task.sleep(nanoseconds: 300_000_000)
                guard !Task.isCancelled else { return }
                _ = await sendCommandInternal(session: session, command: "getNowPlaying")
            }

            defer {
                getNowPlayingTask.cancel()
                sessionLock.withLock {
                    if activeSession === session {
                        activeSession = nil
                    }
                }
            }

            while !Task.isCancelled {
                guard let pollUrl = Self.buildLoungeBindURL(
                    clientUuid: clientUuid,
                    token: validToken,
                    rid: "rpc",
                    sid: sessionSid,
                    gsessionid: sessionGsid,
                    aid: lastAid,
                    ci: "0"
                ) else { break }

                var pollReq = URLRequest(url: pollUrl)
                pollReq.httpMethod = "GET"
                pollReq.setValue(validToken, forHTTPHeaderField: "X-YouTube-LoungeId-Token")
                pollReq.setValue("https://www.youtube.com", forHTTPHeaderField: "Origin")
                pollReq.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")

                var keepSession = false
                do {
                    let (bytes, resp) = try await longPollSession.bytes(for: pollReq)
                    if let http = resp as? HTTPURLResponse, (200...299).contains(http.statusCode) {
                        var blockBuilder = ""
                        for try await line in bytes.lines {
                            if Task.isCancelled { break }
                            let trimmed = line.trimmingCharacters(in: .whitespacesAndNewlines)
                            if trimmed.isEmpty { continue }
                            if blockBuilder.isEmpty && trimmed.allSatisfy(\.isNumber) {
                                continue
                            }
                            blockBuilder += line + "\n"
                            let text = blockBuilder.trimmingCharacters(in: .whitespacesAndNewlines)
                            if let start = text.firstIndex(of: "["),
                               Self.findMatchingJsonArrayEnd(in: text, start: start) != nil {
                                blockBuilder = ""
                                await applyEvents(Self.parseBrowserChannelChunks(text))
                                session.lastAid = lastAid
                            }
                        }
                        if !blockBuilder.isEmpty {
                            await applyEvents(Self.parseBrowserChannelChunks(blockBuilder))
                            session.lastAid = lastAid
                        }
                        keepSession = true
                    }
                } catch {
                    keepSession = false
                }

                if !keepSession { break }
            }

            if !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 3_000_000_000)
            }
        }
    }
}
