package com.remotecontrol.tv.core.profile

import com.remotecontrol.tv.core.model.ControlMode

object SessionModeResolver {

    fun initialModeBeforeConnect(
        savedMode: ControlMode?
    ): ControlMode {
        return ControlMode.CLASSIC_REMOTE
    }

    fun resolveForLiveForegroundApp(liveForegroundAppId: String?): ControlMode {
        val liveId = liveForegroundAppId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return ControlMode.CLASSIC_REMOTE
        val profile = AppProfileRegistry.resolve(liveId)
        return when (profile.category) {
            AppProfileCategory.HOME_LAUNCHER -> ControlMode.SMART_HUB
            AppProfileCategory.VIDEO_STREAMING,
            AppProfileCategory.BROWSER,
            AppProfileCategory.MUSIC -> ControlMode.APP_CONTEXT
            AppProfileCategory.LIVE_TV,
            AppProfileCategory.GENERIC_APP -> ControlMode.CLASSIC_REMOTE
        }
    }

    fun resolveOnForegroundApp(
        savedMode: ControlMode?,
        savedContextAppId: String?,
        liveForegroundAppId: String?
    ): ControlMode {
        val liveId = liveForegroundAppId?.trim()?.takeIf { it.isNotEmpty() }
        if (liveId != null) {
            return resolveForLiveForegroundApp(liveId)
        }
        return ControlMode.CLASSIC_REMOTE
    }
}
