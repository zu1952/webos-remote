import Foundation

struct YouTubeVideoItem: Identifiable, Equatable, Hashable {
    let videoId: String
    let title: String
    let channelName: String
    let duration: String
    let thumbnailUrl: String

    var id: String { videoId }
}

struct YouTubeQueueResult: Equatable {
    var queueTitle: String? = nil
    var items: [YouTubeVideoItem] = []
}

enum YouTubeSearchClientError: Error, LocalizedError {
    case httpError(Int)
    case invalidResponse

    var errorDescription: String? {
        switch self {
        case .httpError(let code): return "HTTP \(code)"
        case .invalidResponse: return "Invalid response"
        }
    }
}

enum YouTubeSearchClient {
    private static let desktopUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private static let session: URLSession = {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 10
        config.timeoutIntervalForResource = 15
        return URLSession(configuration: config)
    }()

    static func search(query: String) async throws -> [YouTubeVideoItem] {
        let clean = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return [] }

        if let innerTube = try? await searchViaInnerTube(query: clean), !innerTube.isEmpty {
            return innerTube
        }
        return try await searchViaHtmlFallback(query: clean)
    }

    static func fetchUpNextQueue(videoId: String, playlistId: String? = nil) async throws -> YouTubeQueueResult {
        let cleanVideoId = videoId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanVideoId.isEmpty else { return YouTubeQueueResult() }
        let cleanPlaylist = playlistId?.trimmingCharacters(in: .whitespacesAndNewlines)
        if let list = cleanPlaylist, !list.isEmpty,
           let playlistQueue = try? await fetchWatchNextInternal(videoId: cleanVideoId, playlistId: list),
           !playlistQueue.items.isEmpty {
            return playlistQueue
        }
        return try await fetchWatchNextInternal(videoId: cleanVideoId, playlistId: nil)
    }

    private static func buildInnerTubeWebContext() -> [String: Any] {
        [
            "client": [
                "clientName": "WEB",
                "clientVersion": "2.20250101.00.00",
                "hl": AppLocaleManager.youtubeHl(),
                "gl": AppLocaleManager.youtubeGl()
            ]
        ]
    }

    private static func fetchWatchNextInternal(videoId: String, playlistId: String?) async throws -> YouTubeQueueResult {
        guard let url = URL(string: "https://www.youtube.com/youtubei/v1/next?prettyPrint=false") else {
            throw YouTubeSearchClientError.invalidResponse
        }
        var bodyObj: [String: Any] = [
            "context": buildInnerTubeWebContext(),
            "videoId": videoId
        ]
        if let playlistId, !playlistId.isEmpty {
            bodyObj["playlistId"] = playlistId
        }
        let bodyData = try JSONSerialization.data(withJSONObject: bodyObj)

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue(desktopUserAgent, forHTTPHeaderField: "User-Agent")
        req.setValue(AppLocaleManager.acceptLanguageHeader(), forHTTPHeaderField: "Accept-Language")
        req.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = bodyData

        let (data, resp) = try await session.data(for: req)
        if let http = resp as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
            throw YouTubeSearchClientError.httpError(http.statusCode)
        }
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return YouTubeQueueResult()
        }
        return parseWatchNextJson(json)
    }

    private static func searchViaInnerTube(query: String) async throws -> [YouTubeVideoItem] {
        guard let url = URL(string: "https://www.youtube.com/youtubei/v1/search?prettyPrint=false") else {
            throw YouTubeSearchClientError.invalidResponse
        }
        let bodyObj: [String: Any] = [
            "context": buildInnerTubeWebContext(),
            "query": query
        ]
        let bodyData = try JSONSerialization.data(withJSONObject: bodyObj)

        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue(desktopUserAgent, forHTTPHeaderField: "User-Agent")
        req.setValue(AppLocaleManager.acceptLanguageHeader(), forHTTPHeaderField: "Accept-Language")
        req.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
        req.httpBody = bodyData

        let (data, resp) = try await session.data(for: req)
        if let http = resp as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
            throw YouTubeSearchClientError.httpError(http.statusCode)
        }
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return []
        }
        return parseSearchJson(json)
    }

    private static func searchViaHtmlFallback(query: String) async throws -> [YouTubeVideoItem] {
        var comps = URLComponents(string: "https://www.youtube.com/results")
        comps?.queryItems = [
            URLQueryItem(name: "search_query", value: query),
            URLQueryItem(name: "hl", value: AppLocaleManager.youtubeHl())
        ]
        guard let url = comps?.url else { throw YouTubeSearchClientError.invalidResponse }

        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.setValue(desktopUserAgent, forHTTPHeaderField: "User-Agent")
        req.setValue(AppLocaleManager.acceptLanguageHeader(), forHTTPHeaderField: "Accept-Language")

        let (data, resp) = try await session.data(for: req)
        if let http = resp as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
            throw YouTubeSearchClientError.httpError(http.statusCode)
        }
        guard let html = String(data: data, encoding: .utf8),
              let jsonText = extractYtInitialData(html),
              let jsonData = jsonText.data(using: .utf8),
              let root = try JSONSerialization.jsonObject(with: jsonData) as? [String: Any] else {
            return []
        }
        return parseSearchJson(root)
    }

    static func extractYtInitialData(_ html: String) -> String? {
        let marker = "var ytInitialData = "
        guard let markerRange = html.range(of: marker) else { return nil }
        let jsonStart = markerRange.upperBound
        var depth = 0
        var inString = false
        var escaped = false
        var idx = jsonStart
        while idx < html.endIndex {
            let c = html[idx]
            if escaped {
                escaped = false
            } else if c == "\\" && inString {
                escaped = true
            } else if c == "\"" {
                inString.toggle()
            } else if !inString {
                if c == "{" {
                    depth += 1
                } else if c == "}" {
                    depth -= 1
                    if depth == 0 {
                        return String(html[jsonStart...idx])
                    }
                }
            }
            idx = html.index(after: idx)
        }
        return nil
    }

    static func parseSearchJson(_ root: [String: Any]) -> [YouTubeVideoItem] {
        var collected: [YouTubeVideoItem] = []
        var seenIds: Set<String> = []
        collectVideoRenderers(root, out: &collected, seenIds: &seenIds)
        return collected
    }

    private static func collectVideoRenderers(_ node: Any?, out: inout [YouTubeVideoItem], seenIds: inout Set<String>) {
        guard out.count < 20, let node else { return }
        if let dict = node as? [String: Any] {
            if let renderer = dict["videoRenderer"] as? [String: Any],
               let item = parseVideoRenderer(renderer),
               seenIds.insert(item.videoId).inserted {
                out.append(item)
            }
            for (key, value) in dict {
                if out.count >= 20 { break }
                if key == "videoRenderer" { continue }
                collectVideoRenderers(value, out: &out, seenIds: &seenIds)
            }
        } else if let arr = node as? [Any] {
            for elem in arr {
                if out.count >= 20 { break }
                collectVideoRenderers(elem, out: &out, seenIds: &seenIds)
            }
        }
    }

    private static func parseVideoRenderer(_ renderer: [String: Any]) -> YouTubeVideoItem? {
        parseStandardVideoItem(
            renderer,
            bylineKeys: ["ownerText", "longBylineText"],
            fallbackThumbVariant: "mqdefault"
        )
    }

    private static func parseStandardVideoItem(
        _ renderer: [String: Any],
        bylineKeys: [String] = ["shortBylineText", "longBylineText"],
        fallbackThumbVariant: String = "mqdefault"
    ) -> YouTubeVideoItem? {
        guard let rawVid = renderer["videoId"] as? String else { return nil }
        let videoId = rawVid.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !videoId.isEmpty else { return nil }

        let title = readTextField(renderer["title"] as? [String: Any]).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !title.isEmpty else { return nil }

        let channel = bylineKeys
            .map { readTextField(renderer[$0] as? [String: Any]) }
            .first { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty } ?? "YouTube"
        let duration = readTextField(renderer["lengthText"] as? [String: Any])

        let thumbObj = renderer["thumbnail"] as? [String: Any]
        let thumbArr = thumbObj?["thumbnails"] as? [[String: Any]]
        let rawThumb = (thumbArr?.last?["url"] as? String)
        let thumb = (rawThumb?.hasPrefix("http") == true)
            ? rawThumb!
            : "https://i.ytimg.com/vi/\(videoId)/\(fallbackThumbVariant).jpg"

        return YouTubeVideoItem(
            videoId: videoId,
            title: title,
            channelName: channel,
            duration: duration,
            thumbnailUrl: thumb
        )
    }

    static func parseWatchNextJson(_ root: [String: Any]) -> YouTubeQueueResult {
        guard let contents = root["contents"] as? [String: Any],
              let twoColumn = contents["twoColumnWatchNextResults"] as? [String: Any] else {
            return YouTubeQueueResult()
        }

        if let playlistWrap = twoColumn["playlist"] as? [String: Any],
           let playlistObj = playlistWrap["playlist"] as? [String: Any] {
            let objTitle = readTextField(playlistObj["title"] as? [String: Any])
            let strTitle = (playlistObj["title"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let rawTitle = objTitle.isEmpty ? strTitle : objTitle
            let playlistTitle = rawTitle.isEmpty ? nil : rawTitle

            if let listContents = playlistObj["contents"] as? [[String: Any]], !listContents.isEmpty {
                var items: [YouTubeVideoItem] = []
                var seen: Set<String> = []
                for entry in listContents {
                    if items.count >= 25 { break }
                    guard let panel = entry["playlistPanelVideoRenderer"] as? [String: Any],
                          let item = parseStandardVideoItem(panel),
                          seen.insert(item.videoId).inserted else { continue }
                    items.append(item)
                }
                if !items.isEmpty {
                    return YouTubeQueueResult(queueTitle: playlistTitle, items: items)
                }
            }
        }

        guard let secOuter = twoColumn["secondaryResults"] as? [String: Any],
              let secInner = secOuter["secondaryResults"] as? [String: Any],
              let results = secInner["results"] as? [[String: Any]] else {
            return YouTubeQueueResult()
        }

        var upNextItems: [YouTubeVideoItem] = []
        var seen: Set<String> = []
        for entry in results {
            if upNextItems.count >= 20 { break }
            let item: YouTubeVideoItem?
            if let lockup = entry["lockupViewModel"] as? [String: Any] {
                item = parseLockupVideoModel(lockup)
            } else if let compact = entry["compactVideoRenderer"] as? [String: Any] {
                item = parseStandardVideoItem(compact)
            } else {
                item = nil
            }
            if let item, seen.insert(item.videoId).inserted {
                upNextItems.append(item)
            }
        }
        return YouTubeQueueResult(queueTitle: nil, items: upNextItems)
    }

    private static func parseLockupVideoModel(_ lockup: [String: Any]) -> YouTubeVideoItem? {
        let contentType = (lockup["contentType"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !contentType.isEmpty && contentType != "LOCKUP_CONTENT_TYPE_VIDEO" {
            return nil
        }
        guard let rawId = lockup["contentId"] as? String else { return nil }
        let videoId = rawId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !videoId.isEmpty else { return nil }

        let metadataWrap = lockup["metadata"] as? [String: Any]
        let metadataVm = metadataWrap?["lockupMetadataViewModel"] as? [String: Any]
        let titleObj = metadataVm?["title"] as? [String: Any]
        let title = (titleObj?["content"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !title.isEmpty else { return nil }

        let contentMeta = (metadataVm?["metadata"] as? [String: Any])?["contentMetadataViewModel"] as? [String: Any]
        let rows = contentMeta?["metadataRows"] as? [[String: Any]]
        let parts = rows?.first?["metadataParts"] as? [[String: Any]]
        let textObj = parts?.first?["text"] as? [String: Any]
        let rawChannel = (textObj?["content"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        let channel = (rawChannel?.isEmpty == false) ? rawChannel! : "YouTube"

        let contentImage = lockup["contentImage"] as? [String: Any]
        let thumbVm = contentImage?["thumbnailViewModel"] as? [String: Any]
        let sources = (thumbVm?["image"] as? [String: Any])?["sources"] as? [[String: Any]]
        let rawThumb = sources?.last?["url"] as? String
        let thumb = (rawThumb?.hasPrefix("http") == true)
            ? rawThumb!
            : "https://i.ytimg.com/vi/\(videoId)/mqdefault.jpg"

        let duration = extractBadgeText(thumbVm?["overlays"] as? [[String: Any]])
        return YouTubeVideoItem(
            videoId: videoId,
            title: title,
            channelName: channel,
            duration: duration,
            thumbnailUrl: thumb
        )
    }

    private static func extractBadgeText(_ overlays: [[String: Any]]?) -> String {
        guard let overlays else { return "" }
        for overlay in overlays {
            guard let bottom = overlay["thumbnailBottomOverlayViewModel"] as? [String: Any],
                  let badges = bottom["badges"] as? [[String: Any]] else { continue }
            for badgeWrap in badges {
                guard let badge = badgeWrap["thumbnailBadgeViewModel"] as? [String: Any],
                      let text = (badge["text"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
                      !text.isEmpty else { continue }
                return text
            }
        }
        return ""
    }

    private static func readTextField(_ obj: [String: Any]?) -> String {
        guard let obj else { return "" }
        if let simple = obj["simpleText"] as? String, !simple.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return simple
        }
        guard let runs = obj["runs"] as? [[String: Any]] else { return "" }
        return runs.compactMap { $0["text"] as? String }.joined()
    }
}
