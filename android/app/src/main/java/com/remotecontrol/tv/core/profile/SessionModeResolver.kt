package com.remotecontrol.tv.core.profile

import com.remotecontrol.tv.core.model.ControlMode

object SessionModeResolver {

    fun initialModeBeforeConnect(
        savedMode: ControlMode?
    ): ControlMode {
        return savedMode ?: ControlMode.SMART_HUB
    }

    fun resolveForLiveForegroundApp(liveForegroundAppId: String?): ControlMode {
        val liveId = liveForegroundAppId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return ControlMode.SMART_HUB
        val profile = AppProfileRegistry.resolve(liveId)
        return when (profile.category) {
            AppProfileCategory.HOME_LAUNCHER -> ControlMode.SMART_HUB
            AppProfileCategory.LIVE_TV -> ControlMode.CLASSIC_REMOTE
            else -> ControlMode.APP_CONTEXT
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
        return savedMode ?: ControlMode.SMART_HUB
    }
}
