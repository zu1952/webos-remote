import Combine
import Foundation

protocol TvController: AnyObject {
    var statePublisher: AnyPublisher<TvState, Never> { get }
    var currentState: TvState { get }

    func connect(device: TvDevice) async
    func wake(device: TvDevice) async
    func disconnect() async

    func sendKey(_ key: RemoteKey) async
    func launchApp(_ appId: String) async
    func playYouTubeVideo(_ videoId: String, playlistId: String?) async
    func switchInput(_ inputId: String) async
    func openChannel(_ channelId: String) async

    func setVolume(_ volume: Int) async
    func setMute(_ mute: Bool) async
    func setSoundOutput(_ output: String) async
    func refreshSoundOutput() async
    func setSoundOutputWithFallback(primary: String, fallback: String?) async

    func sendText(_ text: String, replace: Bool) async
    func deleteCharacters(_ count: Int) async

    func movePointer(dx: Int, dy: Int) async
    func clickPointer() async
    func scrollPointer(dx: Int, dy: Int) async

    func refreshCatalog() async

    func showToast(_ message: String) async
    func openUrlInBrowser(_ url: String) async
    func openStoreApp(_ appId: String) async
    func getSystemSettings(category: String, keys: [String]) async -> [String: String]?
    func setSystemSettings(category: String, settings: [String: Any]) async -> Bool
    func turnOffAndConfirm() async -> Bool
    func setNativeSleepTimer(minutes: Int?) async -> Bool
}

extension TvController {
    func playYouTubeVideo(_ videoId: String) async { await playYouTubeVideo(videoId, playlistId: nil) }
    func wake(device: TvDevice) async {}
    func setSoundOutput(_ output: String) async {}
    func refreshSoundOutput() async {}
    func setSoundOutputWithFallback(primary: String, fallback: String? = nil) async {
        await setSoundOutput(primary)
    }
    func sendText(_ text: String) async { await sendText(text, replace: false) }
    func deleteCharacters() async { await deleteCharacters(1) }
    func showToast(_ message: String) async {}
    func openUrlInBrowser(_ url: String) async {}
    func openStoreApp(_ appId: String) async {}
    func getSystemSettings(category: String, keys: [String]) async -> [String: String]? { nil }
    func setSystemSettings(category: String, settings: [String: Any]) async -> Bool { false }
    func turnOffAndConfirm() async -> Bool { false }
    func setNativeSleepTimer(minutes: Int?) async -> Bool { false }
}
