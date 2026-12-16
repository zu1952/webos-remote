import Foundation
import Network

enum PassiveOtherTvDetector {
    private static let androidTvRemoteService = "_androidtvremote2._tcp"

    static func detectGoogleTvDevices(durationMs: UInt64 = 2800) async -> [String] {
        let collector = NameCollector()
        let params = NWParameters()
        params.includePeerToPeer = true
        let browser = NWBrowser(for: .bonjour(type: androidTvRemoteService, domain: nil), using: params)
        let queue = DispatchQueue(label: "net.passive.gtv.browser")

        browser.browseResultsChangedHandler = { results, _ in
            for result in results {
                if case let .service(name, _, _, _) = result.endpoint {
                    let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
                    if !trimmed.isEmpty {
                        collector.add(trimmed)
                    }
                }
            }
        }

        browser.start(queue: queue)
        try? await Task.sleep(nanoseconds: durationMs * 1_000_000)
        browser.cancel()

        return collector.snapshot()
    }

    private final class NameCollector: @unchecked Sendable {
        private var names: [String] = []
        private var seen: Set<String> = []
        private let lock = NSLock()

        func add(_ name: String) {
            lock.lock(); defer { lock.unlock() }
            if seen.insert(name).inserted {
                names.append(name)
            }
        }

        func snapshot() -> [String] {
            lock.lock(); defer { lock.unlock() }
            return names
        }
    }
}
