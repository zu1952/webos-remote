import Foundation
import UIKit

actor TvIconLoader {
    static let shared = TvIconLoader()

    private let lanSession: URLSession
    private let publicSession: URLSession
    private let cache = NSCache<NSString, UIImage>()

    private init() {
        cache.countLimit = 96
        lanSession = LocalTlsClient.createSession(pinStore: InMemoryCertPinStore())
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 6
        config.timeoutIntervalForResource = 10
        publicSession = URLSession(configuration: config)
    }

    func load(urlString: String?) async -> UIImage? {
        guard let raw = urlString?.trimmingCharacters(in: .whitespacesAndNewlines),
              !raw.isEmpty,
              let url = URL(string: raw),
              let scheme = url.scheme?.lowercased(),
              scheme == "http" || scheme == "https" else {
            return nil
        }

        let key = raw as NSString
        if let cached = cache.object(forKey: key) {
            return cached
        }

        let host = url.host ?? ""
        let session = LocalTlsClient.isPrivateLanIp(host) ? lanSession : publicSession
        var req = URLRequest(url: url)
        req.httpMethod = "GET"

        guard let (data, resp) = try? await session.data(for: req),
              let http = resp as? HTTPURLResponse,
              (200...299).contains(http.statusCode),
              let image = UIImage(data: data) else {
            return nil
        }

        cache.setObject(image, forKey: key)
        return image
    }
}
