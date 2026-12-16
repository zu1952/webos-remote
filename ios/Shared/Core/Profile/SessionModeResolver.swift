import Foundation

enum SessionModeResolver {
    static func initialModeBeforeConnect(
        savedMode: ControlMode?
    ) -> ControlMode {
        return savedMode ?? .smartHub
    }

    static func resolveForLiveForegroundApp(_ liveForegroundAppId: String?) -> ControlMode {
        guard let liveId = liveForegroundAppId?.trimmingCharacters(in: .whitespacesAndNewlines),
              !liveId.isEmpty else {
            return .smartHub
        }
        let profile = AppProfileRegistry.resolve(liveId)
        switch profile.category {
        case .homeLauncher:
            return .smartHub
        case .liveTV:
            return .classicRemote
        default:
            return .appContext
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
        return savedMode ?? .smartHub
    }
}
