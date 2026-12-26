import Foundation

enum SessionModeResolver {
    static func initialModeBeforeConnect(
        savedMode: ControlMode?
    ) -> ControlMode {
        return .classicRemote
    }

    static func resolveForLiveForegroundApp(_ liveForegroundAppId: String?) -> ControlMode {
        guard let liveId = liveForegroundAppId?.trimmingCharacters(in: .whitespacesAndNewlines),
              !liveId.isEmpty else {
            return .classicRemote
        }
        let profile = AppProfileRegistry.resolve(liveId)
        switch profile.category {
        case .homeLauncher:
            return .smartHub
        case .videoStreaming, .browser, .music:
            return .appContext
        case .liveTV, .genericApp:
            return .classicRemote
        }
    }

    static func resolveOnForegroundApp(
        savedMode: ControlMode?,
        savedContextAppId: String?,
        liveForegroundAppId: String?
    ) -> ControlMode {
        if let liveId = liveForegroundAppId?.trimmingCharacters(in: .whitespacesAndNewlines),
           !liveId.isEmpty {
            return resolveForLiveForegroundApp(liveId)
        }
        return .classicRemote
    }
}
