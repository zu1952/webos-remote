import CryptoKit
import Foundation
import Security

protocol LocalCertPinStore: Sendable {
    func getTlsCertPin(host: String) -> String?
    func saveTlsCertPin(host: String, sha256Hex: String)
    func clearTlsCertPin(host: String)
}

final class InMemoryCertPinStore: LocalCertPinStore, @unchecked Sendable {
    private var pins: [String: String] = [:]
    private let lock = NSLock()

    func getTlsCertPin(host: String) -> String? {
        lock.lock(); defer { lock.unlock() }
        return pins[host]
    }

    func saveTlsCertPin(host: String, sha256Hex: String) {
        lock.lock(); defer { lock.unlock() }
        pins[host] = sha256Hex
    }

    func clearTlsCertPin(host: String) {
        lock.lock(); defer { lock.unlock() }
        pins.removeValue(forKey: host)
    }
}

enum LocalTlsPinResult: Equatable {
    case trustedWithPin(String)
    case delegateToSystem
    case rejected(String)
}

enum LocalTlsClient {
    static func isPrivateLanIp(_ host: String) -> Bool {
        let parts = host.split(separator: ".", omittingEmptySubsequences: false)
        guard parts.count == 4 else { return false }
        var octets: [Int] = []
        octets.reserveCapacity(4)
        for p in parts {
            guard let num = Int(p), (0...255).contains(num) else { return false }
            octets.append(num)
        }
        let a = octets[0]
        let b = octets[1]
        return a == 10 ||
            (a == 172 && (16...31).contains(b)) ||
            (a == 192 && b == 168) ||
            a == 127
    }

    static func computeSha256Hex(certData: Data) -> String {
        let digest = SHA256.hash(data: certData)
        return digest.map { String(format: "%02x", $0) }.joined()
    }

    static func verifyLeafCertificate(
        host: String,
        leafCertificateData: Data?,
        pinStore: LocalCertPinStore
    ) -> LocalTlsPinResult {
        guard !host.isEmpty, isPrivateLanIp(host) else {
            return .delegateToSystem
        }
        guard let certData = leafCertificateData, !certData.isEmpty else {
            return .rejected("Empty server certificate chain for LAN TV \(host)")
        }
        let fingerprint = computeSha256Hex(certData: certData)
        if let existing = pinStore.getTlsCertPin(host: host) {
            if existing.caseInsensitiveCompare(fingerprint) == .orderedSame {
                return .trustedWithPin(fingerprint)
            } else {
                return .rejected("LAN TV certificate pin mismatch for \(host) (expected \(existing), got \(fingerprint))")
            }
        } else {
            pinStore.saveTlsCertPin(host: host, sha256Hex: fingerprint)
            return .trustedWithPin(fingerprint)
        }
    }

    static func createSession(
        pinStore: LocalCertPinStore = InMemoryCertPinStore(),
        onPinMismatch: (@Sendable (String) -> Void)? = nil
    ) -> URLSession {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 6
        config.timeoutIntervalForResource = 30
        config.waitsForConnectivity = false
        let delegate = LocalLanURLSessionDelegate(pinStore: pinStore, onPinMismatch: onPinMismatch)
        return URLSession(configuration: config, delegate: delegate, delegateQueue: nil)
    }

    static func createWebSocketSession(
        pinStore: LocalCertPinStore = InMemoryCertPinStore(),
        onPinMismatch: (@Sendable (String) -> Void)? = nil
    ) -> URLSession {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 60
        // Keep Apple's default timeoutIntervalForResource (7 days) so long-lived WebSockets are not closed after 30s.
        config.waitsForConnectivity = false
        let delegate = LocalLanURLSessionDelegate(pinStore: pinStore, onPinMismatch: onPinMismatch)
        return URLSession(configuration: config, delegate: delegate, delegateQueue: nil)
    }
}

final class LocalLanURLSessionDelegate: NSObject, URLSessionDelegate, @unchecked Sendable {
    private let pinStore: LocalCertPinStore
    private let onPinMismatch: (@Sendable (String) -> Void)?

    init(pinStore: LocalCertPinStore, onPinMismatch: (@Sendable (String) -> Void)? = nil) {
        self.pinStore = pinStore
        self.onPinMismatch = onPinMismatch
    }

    func urlSession(
        _ session: URLSession,
        didReceive challenge: URLAuthenticationChallenge,
        completionHandler: @escaping (URLSession.AuthChallengeDisposition, URLCredential?) -> Void
    ) {
        guard challenge.protectionSpace.authenticationMethod == NSURLAuthenticationMethodServerTrust,
              let serverTrust = challenge.protectionSpace.serverTrust else {
            completionHandler(.performDefaultHandling, nil)
            return
        }

        let host = challenge.protectionSpace.host
        guard LocalTlsClient.isPrivateLanIp(host) else {
            completionHandler(.performDefaultHandling, nil)
            return
        }

        let chain = SecTrustCopyCertificateChain(serverTrust) as? [SecCertificate]
        let leafData = chain?.first.map { SecCertificateCopyData($0) as Data }

        switch LocalTlsClient.verifyLeafCertificate(host: host, leafCertificateData: leafData, pinStore: pinStore) {
        case .trustedWithPin:
            completionHandler(.useCredential, URLCredential(trust: serverTrust))
        case .delegateToSystem:
            completionHandler(.performDefaultHandling, nil)
        case .rejected(let reason):
            if reason.contains("pin mismatch") {
                onPinMismatch?(host)
            }
            completionHandler(.cancelAuthenticationChallenge, nil)
        }
    }
}
