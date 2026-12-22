import Foundation
import MediaPlayer
import UIKit

final class LockScreenNowPlayingManager {
    static let shared = LockScreenNowPlayingManager()

    var onPlayPause: (() -> Void)?
    var onNext: (() -> Void)?

    private var commandsConfigured = false
    private var lastArtworkUrl: String?
    private var cachedArtwork: MPMediaItemArtwork?

    private init() {}

    func update(
        enabled: Bool,
        title: String?,
        subtitle: String?,
        isPlaying: Bool,
        artworkUrl: String?
    ) {
        guard enabled, let cleanTitle = title?.trimmingCharacters(in: .whitespacesAndNewlines), !cleanTitle.isEmpty else {
            clear()
            return
        }
        configureCommandsIfNeeded()

        var info: [String: Any] = [
            MPMediaItemPropertyTitle: cleanTitle,
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? 1.0 : 0.0
        ]
        if let subtitle, !subtitle.isEmpty {
            info[MPMediaItemPropertyArtist] = subtitle
        }
        if artworkUrl == lastArtworkUrl, let cachedArtwork {
            info[MPMediaItemPropertyArtwork] = cachedArtwork
        }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info

        if artworkUrl != lastArtworkUrl {
            lastArtworkUrl = artworkUrl
            cachedArtwork = nil
            if let artworkUrl, let url = URL(string: artworkUrl) {
                URLSession.shared.dataTask(with: url) { [weak self] data, _, _ in
                    guard let self, let data, let image = UIImage(data: data), self.lastArtworkUrl == artworkUrl else {
                        return
                    }
                    let artwork = MPMediaItemArtwork(boundsSize: image.size) { _ in image }
                    DispatchQueue.main.async {
                        self.cachedArtwork = artwork
                        var updated = MPNowPlayingInfoCenter.default().nowPlayingInfo ?? info
                        updated[MPMediaItemPropertyArtwork] = artwork
                        MPNowPlayingInfoCenter.default().nowPlayingInfo = updated
                    }
                }.resume()
            }
        }
    }

    func clear() {
        lastArtworkUrl = nil
        cachedArtwork = nil
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
    }

    private func configureCommandsIfNeeded() {
        guard !commandsConfigured else { return }
        commandsConfigured = true
        let center = MPRemoteCommandCenter.shared()
        center.togglePlayPauseCommand.isEnabled = true
        center.togglePlayPauseCommand.addTarget { [weak self] _ in
            self?.onPlayPause?()
            return .success
        }
        center.nextTrackCommand.isEnabled = true
        center.nextTrackCommand.addTarget { [weak self] _ in
            self?.onNext?()
            return .success
        }
    }
}
