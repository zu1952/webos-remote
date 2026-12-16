import Darwin
import Foundation
import Security

struct SsdpAdvertisement: Equatable {
    let sourceIp: String
    let location: String?
    let st: String
    let usn: String
    let server: String
}

final class SsdpDiscovery {
    static let ssdpMulticastIp = "239.255.255.250"
    static let ssdpPort: UInt16 = 1900
    static let lgSsdpSt = "urn:lge-com:service:webos-second-screen:1"
    static let dialSsdpSt = "urn:dial-multiscreen-org:service:dial:1"

    private let urlSession: URLSession

    init() {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 1.6
        config.timeoutIntervalForResource = 3.0
        config.waitsForConnectivity = false
        self.urlSession = URLSession(configuration: config)
    }

    static func buildMSearchPacket(st: String) -> String {
        "M-SEARCH * HTTP/1.1\r\n" +
        "HOST: \(ssdpMulticastIp):\(ssdpPort)\r\n" +
        "MAN: \"ssdp:discover\"\r\n" +
        "MX: 2\r\n" +
        "ST: \(st)\r\n\r\n"
    }

    static func parseSsdpResponse(sourceIp: String, raw: String) -> SsdpAdvertisement? {
        let upper = raw.uppercased()
        guard upper.hasPrefix("HTTP/1.1 200") || upper.hasPrefix("NOTIFY") else {
            return nil
        }
        var headers: [String: String] = [:]
        let lines = raw.components(separatedBy: .newlines).dropFirst()
        for line in lines {
            if let idx = line.firstIndex(of: ":") {
                let key = line[..<idx].trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                let val = line[line.index(after: idx)...].trimmingCharacters(in: .whitespacesAndNewlines)
                if !key.isEmpty {
                    headers[key] = val
                }
            }
        }
        return SsdpAdvertisement(
            sourceIp: sourceIp,
            location: headers["location"],
            st: headers["st"] ?? "",
            usn: headers["usn"] ?? "",
            server: headers["server"] ?? ""
        )
    }

    static func parseWebOsVersionFromServerHeader(_ server: String) -> String? {
        let pattern = #"webos(?:\s+tv)?[/\s]+([0-9]+(?:\.[0-9]+)*)"#
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else {
            return nil
        }
        let range = NSRange(server.startIndex..<server.endIndex, in: server)
        guard let match = regex.firstMatch(in: server, options: [], range: range),
              match.numberOfRanges > 1,
              let verRange = Range(match.range(at: 1), in: server) else {
            return nil
        }
        let ver = String(server[verRange]).trimmingCharacters(in: .whitespacesAndNewlines)
        return ver.isEmpty ? nil : "webOS \(ver)"
    }

    static func extractXmlTag(_ xml: String, tag: String) -> String? {
        let pattern = "<\(tag)[^>]*>([\\s\\S]*?)</\(tag)>"
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else {
            return nil
        }
        let range = NSRange(xml.startIndex..<xml.endIndex, in: xml)
        guard let match = regex.firstMatch(in: xml, options: [], range: range),
              match.numberOfRanges > 1,
              let swiftRange = Range(match.range(at: 1), in: xml) else {
            return nil
        }
        return xml[swiftRange].trimmingCharacters(in: .whitespacesAndNewlines)
    }

    func discoverLgWebOs(timeoutMs: Int = 3000, forceSubnetSweep: Bool = false) async -> [TvDevice] {
        let (adsByIp, locationsByIp) = await withCheckedContinuation { continuation in
            DispatchQueue.global(qos: .userInitiated).async {
                continuation.resume(returning: Self.performUdpSsdpSearch(timeoutMs: timeoutMs))
            }
        }

        var devices: [TvDevice] = []
        var candidateIps = Set<String>()

        for ad in adsByIp.values {
            let locations = locationsByIp[ad.sourceIp] ?? []
            let mergedXml = await fetchMergedDeviceXml(locations: locations)
            let isLg =
                ad.st.localizedCaseInsensitiveContains("webos-second-screen") ||
                ad.usn.localizedCaseInsensitiveContains("lge-com") ||
                ad.server.localizedCaseInsensitiveContains("webos") ||
                (mergedXml?.manufacturer?.localizedCaseInsensitiveContains("LG") == true) ||
                (mergedXml?.friendlyName?.localizedCaseInsensitiveContains("LG") == true)

            if isLg {
                candidateIps.insert(ad.sourceIp)
                var detectedBrand = TvBrandFormatter.normalizeBrand(mergedXml?.manufacturer)
                var dialModel: String? = nil
                if detectedBrand == nil || detectedBrand?.caseInsensitiveCompare("LG") == .orderedSame {
                    if let dialInfo = await probeDialInfo(ip: ad.sourceIp, applicationUrl: mergedXml?.applicationUrl) {
                        detectedBrand = TvBrandFormatter.pickPreferredBrand(detectedBrand, dialInfo.brand)
                        if let m = dialInfo.model?.trimmingCharacters(in: .whitespacesAndNewlines), !m.isEmpty {
                            dialModel = m
                        }
                    }
                }
                let model = dialModel ?? (mergedXml?.modelName ?? "")
                let displayName: String
                if let brand = detectedBrand {
                    displayName = TvBrandFormatter.formatWebOsDeviceName(brand)
                } else if let friendly = mergedXml?.friendlyName, !friendly.isEmpty {
                    displayName = friendly
                } else {
                    displayName = "Smart TV"
                }
                devices.append(
                    TvDevice(
                        id: "lg_\(ad.sourceIp)",
                        name: displayName,
                        brand: detectedBrand,
                        modelName: model,
                        ip: ad.sourceIp,
                        platform: .lgWebOS
                    )
                )
            }
        }

        // Fallback LAN sweep on webOS ports (3001/3000) when iOS multicast entitlement is absent or SSDP is blocked.
        if (devices.isEmpty || forceSubnetSweep), let localIp = NetworkDiagnostics.findLocalIpv4() {
            let probed = await sweepLocalSubnetForWebOs(localIp: localIp, excluding: candidateIps)
            for candidate in probed {
                let dialInfo = await probeDialInfo(ip: candidate.ip, applicationUrl: nil)
                if dialInfo == nil {
                    let verified = await verifyWebOsCandidate(ip: candidate.ip, port: candidate.port)
                    guard verified else { continue }
                }
                let brand = TvBrandFormatter.normalizeBrand(dialInfo?.brand)
                let model = dialInfo?.model?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                let name = TvBrandFormatter.formatWebOsDeviceName(brand)
                devices.append(
                    TvDevice(
                        id: "lg_\(candidate.ip)",
                        name: name,
                        brand: brand,
                        modelName: model,
                        ip: candidate.ip,
                        platform: .lgWebOS,
                        useTls: candidate.port == 3001,
                        port: Int(candidate.port)
                    )
                )
            }
        }

        return devices
    }

    private static func performUdpSsdpSearch(timeoutMs: Int) -> ([String: SsdpAdvertisement], [String: [String]]) {
        var adsByIp: [String: SsdpAdvertisement] = [:]
        var locationsByIp: [String: [String]] = [:]

        let fd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
        guard fd >= 0 else { return (adsByIp, locationsByIp) }
        defer { Darwin.close(fd) }

        var broadcast: Int32 = 1
        Darwin.setsockopt(fd, SOL_SOCKET, SO_BROADCAST, &broadcast, socklen_t(MemoryLayout<Int32>.size))
        let flags = Darwin.fcntl(fd, F_GETFL, 0)
        _ = Darwin.fcntl(fd, F_SETFL, flags | O_NONBLOCK)

        var targets: [String] = [ssdpMulticastIp]
        if let localIp = NetworkDiagnostics.findLocalIpv4(),
           let subnet = WakeOnLan.subnetBroadcast(for: localIp) {
            targets.append(subnet)
        }

        let searchTargets = [lgSsdpSt, dialSsdpSt, "ssdp:all"]
        var sentAny = false
        for host in targets {
            var addr = sockaddr_in()
            addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
            addr.sin_family = sa_family_t(AF_INET)
            addr.sin_port = ssdpPort.bigEndian
            guard inet_pton(AF_INET, host, &addr.sin_addr) == 1 else { continue }

            for st in searchTargets {
                if let data = buildMSearchPacket(st: st).data(using: .utf8) {
                    data.withUnsafeBytes { rawBuf in
                        guard let base = rawBuf.baseAddress else { return }
                        withUnsafePointer(to: &addr) { addrPtr in
                            addrPtr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                                let sent = Darwin.sendto(fd, base, data.count, 0, sockPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
                                if sent >= 0 {
                                    sentAny = true
                                }
                            }
                        }
                    }
                }
            }
        }

        guard sentAny else {
            return (adsByIp, locationsByIp)
        }

        let deadlineNs = DispatchTime.now().uptimeNanoseconds + UInt64(max(1, timeoutMs)) * 1_000_000
        var buffer = [UInt8](repeating: 0, count: 4096)

        while true {
            let now = DispatchTime.now().uptimeNanoseconds
            guard now < deadlineNs else { break }
            let remainingNs = deadlineNs - now
            let remainingMs = Int32(min(450, max(10, Int(remainingNs / 1_000_000))))
            var pfd = pollfd(fd: fd, events: Int16(POLLIN), revents: 0)
            let pollRes = Darwin.poll(&pfd, 1, remainingMs)
            guard pollRes > 0, (pfd.revents & Int16(POLLIN)) != 0 else { continue }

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
            let sourceIp = String(cString: ipBuf)
            guard let raw = String(bytes: buffer[0..<received], encoding: .utf8),
                  let parsed = parseSsdpResponse(sourceIp: sourceIp, raw: raw) else {
                continue
            }

            if let loc = parsed.location, !loc.isEmpty {
                var list = locationsByIp[sourceIp] ?? []
                if !list.contains(loc) { list.append(loc) }
                locationsByIp[sourceIp] = list
            }

            let isLgHint =
                parsed.st.localizedCaseInsensitiveContains("webos-second-screen") ||
                parsed.usn.localizedCaseInsensitiveContains("lge-com") ||
                parsed.server.localizedCaseInsensitiveContains("webos")

            if isLgHint || adsByIp[sourceIp] == nil {
                if isLgHint || parsed.location != nil {
                    adsByIp[sourceIp] = parsed
                }
            }
        }

        return (adsByIp, locationsByIp)
    }

    static func isWebOsUpgradeResponse(_ raw: String) -> Bool {
        let lines = raw.components(separatedBy: .newlines)
        let statusLine = lines.first?.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() ?? ""
        if statusLine.hasPrefix("HTTP/") && statusLine.contains(" 101 ") {
            return true
        }
        return raw.localizedCaseInsensitiveContains("webos") || raw.localizedCaseInsensitiveContains("lge")
    }

    private func verifyWebOsCandidate(ip: String, port: UInt16) async -> Bool {
        if port == 3000 {
            return await withCheckedContinuation { continuation in
                DispatchQueue.global(qos: .userInitiated).async {
                    continuation.resume(returning: Self.probePlainWebSocketUpgrade(ip: ip, port: port, timeoutMs: 1100))
                }
            }
        }
        guard let url = URL(string: "wss://\(ip):\(port)") else { return false }
        return await withCheckedContinuation { continuation in
            let delegate = WebOsProbeWebSocketDelegate(host: ip) { ok in
                continuation.resume(returning: ok)
            }
            let config = URLSessionConfiguration.ephemeral
            config.timeoutIntervalForRequest = 1.5
            config.timeoutIntervalForResource = 2.0
            config.waitsForConnectivity = false
            let session = URLSession(configuration: config, delegate: delegate, delegateQueue: nil)
            let task = session.webSocketTask(with: url)
            delegate.attach(session: session, task: task)
            task.resume()
            DispatchQueue.global(qos: .userInitiated).asyncAfter(deadline: .now() + 1.5) {
                delegate.finish(false)
            }
        }
    }

    private static func probePlainWebSocketUpgrade(ip: String, port: UInt16, timeoutMs: Int32) -> Bool {
        let fd = Darwin.socket(AF_INET, SOCK_STREAM, 0)
        guard fd >= 0 else { return false }
        defer { Darwin.close(fd) }

        var nosig: Int32 = 1
        Darwin.setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, &nosig, socklen_t(MemoryLayout<Int32>.size))
        let flags = Darwin.fcntl(fd, F_GETFL, 0)
        _ = Darwin.fcntl(fd, F_SETFL, flags | O_NONBLOCK)

        var addr = sockaddr_in()
        addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
        addr.sin_family = sa_family_t(AF_INET)
        addr.sin_port = port.bigEndian
        guard inet_pton(AF_INET, ip, &addr.sin_addr) == 1 else { return false }

        let connectRes = withUnsafePointer(to: &addr) { ptr in
            ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                Darwin.connect(fd, sockPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
            }
        }
        if connectRes != 0 {
            guard errno == EINPROGRESS else { return false }
            var pfd = pollfd(fd: fd, events: Int16(POLLOUT), revents: 0)
            guard Darwin.poll(&pfd, 1, timeoutMs) > 0, (pfd.revents & Int16(POLLOUT)) != 0 else { return false }
            var soError: Int32 = 0
            var len = socklen_t(MemoryLayout<Int32>.size)
            Darwin.getsockopt(fd, SOL_SOCKET, SO_ERROR, &soError, &len)
            guard soError == 0 else { return false }
        }

        let upgradeReq =
            "GET / HTTP/1.1\r\n" +
            "Host: \(ip):\(port)\r\n" +
            "Upgrade: websocket\r\n" +
            "Connection: Upgrade\r\n" +
            "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n" +
            "Sec-WebSocket-Version: 13\r\n\r\n"
        let reqData = Data(upgradeReq.utf8)
        let sent = reqData.withUnsafeBytes { rawBuf -> Int in
            guard let base = rawBuf.baseAddress else { return -1 }
            return Darwin.send(fd, base, reqData.count, 0)
        }
        guard sent > 0 else { return false }

        var readPfd = pollfd(fd: fd, events: Int16(POLLIN), revents: 0)
        guard Darwin.poll(&readPfd, 1, timeoutMs) > 0, (readPfd.revents & Int16(POLLIN)) != 0 else {
            return false
        }
        var recvBuf = [UInt8](repeating: 0, count: 512)
        let received = recvBuf.withUnsafeMutableBytes { rawBuf in
            Darwin.recv(fd, rawBuf.baseAddress, rawBuf.count, 0)
        }
        guard received > 0, let raw = String(bytes: recvBuf[0..<received], encoding: .utf8) else {
            return false
        }
        return isWebOsUpgradeResponse(raw)
    }

    private func sweepLocalSubnetForWebOs(localIp: String, excluding: Set<String>) async -> [(ip: String, port: UInt16)] {
        let parts = localIp.split(separator: ".")
        guard parts.count == 4 else { return [] }
        let prefix = "\(parts[0]).\(parts[1]).\(parts[2])"
        let hosts = (1...254).map { "\(prefix).\($0)" }.filter { $0 != localIp && !excluding.contains($0) }
        guard !hosts.isEmpty else { return [] }

        return await withCheckedContinuation { continuation in
            DispatchQueue.global(qos: .userInitiated).async {
                var found: [(ip: String, port: UInt16)] = []
                let batchSize = 64
                var idx = 0
                while idx < hosts.count {
                    let end = min(idx + batchSize, hosts.count)
                    let batch = Array(hosts[idx..<end])
                    let hits3001 = Self.probeBatchOnPort(hosts: batch, port: 3001, timeoutMs: 350)
                    for ip in hits3001 {
                        found.append((ip: ip, port: 3001))
                    }
                    let hitSet = Set(hits3001)
                    let remaining = batch.filter { !hitSet.contains($0) }
                    if !remaining.isEmpty {
                        let hits3000 = Self.probeBatchOnPort(hosts: remaining, port: 3000, timeoutMs: 350)
                        for ip in hits3000 {
                            found.append((ip: ip, port: 3000))
                        }
                    }
                    idx = end
                }
                continuation.resume(returning: found.sorted { $0.ip < $1.ip })
            }
        }
    }

    private static func probeBatchOnPort(hosts: [String], port: UInt16, timeoutMs: Int32) -> [String] {
        var hits: [String] = []
        var active: [(host: String, fd: Int32)] = []
        active.reserveCapacity(hosts.count)

        defer {
            for entry in active {
                Darwin.close(entry.fd)
            }
        }

        for host in hosts {
            let fd = Darwin.socket(AF_INET, SOCK_STREAM, 0)
            guard fd >= 0 else { continue }

            var nosig: Int32 = 1
            Darwin.setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, &nosig, socklen_t(MemoryLayout<Int32>.size))
            let flags = Darwin.fcntl(fd, F_GETFL, 0)
            _ = Darwin.fcntl(fd, F_SETFL, flags | O_NONBLOCK)

            var addr = sockaddr_in()
            addr.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
            addr.sin_family = sa_family_t(AF_INET)
            addr.sin_port = port.bigEndian
            guard inet_pton(AF_INET, host, &addr.sin_addr) == 1 else {
                Darwin.close(fd)
                continue
            }

            let connectRes = withUnsafePointer(to: &addr) { ptr in
                ptr.withMemoryRebound(to: sockaddr.self, capacity: 1) { sockPtr in
                    Darwin.connect(fd, sockPtr, socklen_t(MemoryLayout<sockaddr_in>.size))
                }
            }

            if connectRes == 0 {
                hits.append(host)
                Darwin.close(fd)
            } else if errno == EINPROGRESS {
                active.append((host: host, fd: fd))
            } else {
                Darwin.close(fd)
            }
        }

        let deadlineNs = DispatchTime.now().uptimeNanoseconds + UInt64(max(1, timeoutMs)) * 1_000_000
        let errMask = Int16(POLLERR) | Int16(POLLHUP) | Int16(POLLNVAL)

        while !active.isEmpty {
            let now = DispatchTime.now().uptimeNanoseconds
            guard now < deadlineNs else { break }
            let remainingNs = deadlineNs - now
            let remainingMs = Int32(min(Int64(Int32.max), max(1, Int64(remainingNs / 1_000_000))))

            var pfds = active.map { pollfd(fd: $0.fd, events: Int16(POLLOUT), revents: 0) }
            let pollRes = Darwin.poll(&pfds, nfds_t(pfds.count), remainingMs)
            if pollRes < 0 {
                if errno == EINTR { continue }
                break
            }
            if pollRes == 0 {
                break
            }

            var nextActive: [(host: String, fd: Int32)] = []
            nextActive.reserveCapacity(active.count)

            for (index, entry) in active.enumerated() {
                let revents = pfds[index].revents
                if revents == 0 {
                    nextActive.append(entry)
                    continue
                }
                if (revents & errMask) == 0 && (revents & Int16(POLLOUT)) != 0 {
                    var soError: Int32 = 0
                    var len = socklen_t(MemoryLayout<Int32>.size)
                    Darwin.getsockopt(entry.fd, SOL_SOCKET, SO_ERROR, &soError, &len)
                    if soError == 0 {
                        hits.append(entry.host)
                    }
                }
                Darwin.close(entry.fd)
            }
            active = nextActive
        }

        return hits
    }

    private struct XmlDeviceInfo {
        let friendlyName: String?
        let modelName: String?
        let manufacturer: String?
        let applicationUrl: String?
    }

    private func fetchMergedDeviceXml(locations: [String]) async -> XmlDeviceInfo? {
        var friendlyName: String?
        var modelName: String?
        var manufacturer: String?
        var applicationUrl: String?

        for loc in locations {
            guard let info = await fetchDeviceXml(urlString: loc) else { continue }
            if friendlyName == nil || friendlyName?.isEmpty == true { friendlyName = info.friendlyName }
            if modelName == nil || modelName?.isEmpty == true { modelName = info.modelName }
            if manufacturer == nil || manufacturer?.isEmpty == true { manufacturer = info.manufacturer }
            if applicationUrl == nil || applicationUrl?.isEmpty == true { applicationUrl = info.applicationUrl }
        }
        if friendlyName == nil && modelName == nil && manufacturer == nil && applicationUrl == nil {
            return nil
        }
        return XmlDeviceInfo(
            friendlyName: friendlyName,
            modelName: modelName,
            manufacturer: manufacturer,
            applicationUrl: applicationUrl
        )
    }

    private func probeDialInfo(ip: String, applicationUrl: String?) async -> DialYouTubeInfo? {
        var candidateUrls: [String] = []
        if let base = applicationUrl?.trimmingCharacters(in: CharacterSet(charactersIn: "/")), !base.isEmpty {
            candidateUrls.append("\(base)/YouTube")
        }
        let defaultUrl = "http://\(ip):36866/apps/YouTube"
        if !candidateUrls.contains(defaultUrl) {
            candidateUrls.append(defaultUrl)
        }

        for urlString in candidateUrls {
            guard let url = URL(string: urlString) else { continue }
            var req = URLRequest(url: url)
            req.httpMethod = "GET"
            req.setValue("https://www.youtube.com", forHTTPHeaderField: "Origin")
            req.timeoutInterval = 1.6
            if let (data, resp) = try? await urlSession.data(for: req),
               let http = resp as? HTTPURLResponse,
               (200...299).contains(http.statusCode),
               let body = String(data: data, encoding: .utf8),
               let info = YouTubeLoungeClient.parseDialXml(body),
               (info.brand?.isEmpty == false || info.model?.isEmpty == false) {
                return info
            }
        }
        return nil
    }

    private func fetchDeviceXml(urlString: String) async -> XmlDeviceInfo? {
        guard let url = URL(string: urlString) else { return nil }
        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.timeoutInterval = 1.6
        guard let (data, resp) = try? await urlSession.data(for: req),
              let http = resp as? HTTPURLResponse else {
            return nil
        }
        let appUrl = http.value(forHTTPHeaderField: "Application-URL")?
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .trimmingCharacters(in: CharacterSet(charactersIn: "/"))
        let validAppUrl = (appUrl?.isEmpty == false) ? appUrl : nil

        guard (200...299).contains(http.statusCode),
              let body = String(data: data, encoding: .utf8) else {
            return validAppUrl.map {
                XmlDeviceInfo(friendlyName: nil, modelName: nil, manufacturer: nil, applicationUrl: $0)
            }
        }
        return XmlDeviceInfo(
            friendlyName: Self.extractXmlTag(body, tag: "friendlyName"),
            modelName: Self.extractXmlTag(body, tag: "modelName"),
            manufacturer: Self.extractXmlTag(body, tag: "manufacturer"),
            applicationUrl: validAppUrl
        )
    }
}

private final class WebOsProbeWebSocketDelegate: NSObject, URLSessionWebSocketDelegate, @unchecked Sendable {
    private let host: String
    private let lock = NSLock()
    private var completion: ((Bool) -> Void)?
    private var session: URLSession?
    private var task: URLSessionWebSocketTask?
    private var completed = false

    init(host: String, completion: @escaping (Bool) -> Void) {
        self.host = host
        self.completion = completion
    }

    func attach(session: URLSession, task: URLSessionWebSocketTask) {
        lock.lock()
        self.session = session
        self.task = task
        lock.unlock()
    }

    func finish(_ ok: Bool) {
        lock.lock()
        guard !completed else {
            lock.unlock()
            return
        }
        completed = true
        let cb = completion
        completion = nil
        let activeTask = task
        let activeSession = session
        task = nil
        session = nil
        lock.unlock()

        activeTask?.cancel(with: .normalClosure, reason: nil)
        activeSession?.invalidateAndCancel()
        cb?(ok)
    }

    func urlSession(
        _ session: URLSession,
        didReceive challenge: URLAuthenticationChallenge,
        completionHandler: @escaping (URLSession.AuthChallengeDisposition, URLCredential?) -> Void
    ) {
        if challenge.protectionSpace.authenticationMethod == NSURLAuthenticationMethodServerTrust,
           let trust = challenge.protectionSpace.serverTrust,
           challenge.protectionSpace.host == host,
           LocalTlsClient.isPrivateLanIp(host) {
            completionHandler(.useCredential, URLCredential(trust: trust))
            return
        }
        completionHandler(.performDefaultHandling, nil)
    }

    func urlSession(
        _ session: URLSession,
        webSocketTask: URLSessionWebSocketTask,
        didOpenWithProtocol protocol: String?
    ) {
        finish(true)
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        if error != nil {
            finish(false)
        }
    }
}
