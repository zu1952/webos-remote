package com.remotecontrol.tv.core.profile

import com.remotecontrol.tv.core.model.ControlMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionModeResolverTest {

    @Test
    fun restoresSavedModeOrDefaultsToSmartHub() {
        assertEquals(
            ControlMode.APP_CONTEXT,
            SessionModeResolver.initialModeBeforeConnect(
                savedMode = ControlMode.APP_CONTEXT
            )
        )
        assertEquals(
            ControlMode.CLASSIC_REMOTE,
            SessionModeResolver.initialModeBeforeConnect(
                savedMode = ControlMode.CLASSIC_REMOTE
            )
        )
        assertEquals(
            ControlMode.SMART_HUB,
            SessionModeResolver.initialModeBeforeConnect(
                savedMode = null
            )
        )
    }

    @Test
    fun prioritizesLiveTvForegroundAppEvenWhenPreviousModeWasDifferent() {
        assertEquals(
            ControlMode.APP_CONTEXT,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = ControlMode.CLASSIC_REMOTE,
                savedContextAppId = null,
                liveForegroundAppId = "youtube.leanback.v4"
            )
        )
        assertEquals(
            ControlMode.APP_CONTEXT,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = ControlMode.SMART_HUB,
                savedContextAppId = null,
                liveForegroundAppId = "youtube.leanback.v4"
            )
        )
        assertEquals(
            ControlMode.APP_CONTEXT,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = ControlMode.APP_CONTEXT,
                savedContextAppId = "youtube.leanback.v4",
                liveForegroundAppId = "netflix"
            )
        )
        assertEquals(
            ControlMode.SMART_HUB,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = ControlMode.APP_CONTEXT,
                savedContextAppId = "youtube.leanback.v4",
                liveForegroundAppId = "com.webos.app.home"
            )
        )
        assertEquals(
            ControlMode.CLASSIC_REMOTE,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = ControlMode.APP_CONTEXT,
                savedContextAppId = "youtube.leanback.v4",
                liveForegroundAppId = "com.webos.app.livetv"
            )
        )
        assertEquals(
            ControlMode.APP_CONTEXT,
            SessionModeResolver.resolveForLiveForegroundApp("youtube.leanback.v4")
        )
        assertEquals(
            ControlMode.SMART_HUB,
            SessionModeResolver.resolveForLiveForegroundApp(null)
        )
    }

    @Test
    fun fallsBackToSavedModeOrSmartHubWhenLiveForegroundAppUnknown() {
        assertEquals(
            ControlMode.CLASSIC_REMOTE,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = ControlMode.CLASSIC_REMOTE,
                savedContextAppId = null,
                liveForegroundAppId = null
            )
        )
        assertEquals(
            ControlMode.SMART_HUB,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = ControlMode.SMART_HUB,
                savedContextAppId = null,
                liveForegroundAppId = ""
            )
        )
        assertEquals(
            ControlMode.SMART_HUB,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = null,
                savedContextAppId = null,
                liveForegroundAppId = null
            )
        )
    }

    @Test
    fun firstSessionWithoutSavedModeFollowsLiveTvState() {
        assertEquals(
            ControlMode.APP_CONTEXT,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = null,
                savedContextAppId = null,
                liveForegroundAppId = "youtube.leanback.v4"
            )
        )
        assertEquals(
            ControlMode.SMART_HUB,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = null,
                savedContextAppId = null,
                liveForegroundAppId = "com.webos.app.home"
            )
        )
        assertEquals(
            ControlMode.CLASSIC_REMOTE,
            SessionModeResolver.resolveOnForegroundApp(
                savedMode = null,
                savedContextAppId = null,
                liveForegroundAppId = "com.webos.app.livetv"
            )
        )
    }
}
