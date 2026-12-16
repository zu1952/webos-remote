package com.remotecontrol.tv.core.profile

import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppProfileRegistryTest {

    @After
    fun tearDown() {
        AppLocaleManager.updateCurrent(AppLanguage.SYSTEM)
    }

    @Test
    fun resolvesWebOsLauncherToHome() {
        val profile = AppProfileRegistry.resolve("com.webos.app.home")
        assertEquals(AppProfileCategory.HOME_LAUNCHER, profile.category)
    }

    @Test
    fun resolvesWebOsYouTube() {
        assertEquals(
            AppProfileCategory.VIDEO_STREAMING,
            AppProfileRegistry.resolve("youtube.leanback.v4").category
        )
    }

    @Test
    fun resolvesBrowserWithTouchpadPreference() {
        val profile = AppProfileRegistry.resolve("com.webos.app.browser")
        assertEquals(AppProfileCategory.BROWSER, profile.category)
        assertTrue(profile.preferTouchpad)
    }

    @Test
    fun resolvesKeywordHeuristicsAndUnknownFallback() {
        assertEquals(
            AppProfileCategory.VIDEO_STREAMING,
            AppProfileRegistry.resolve("ru.kinopoisk.tv").category
        )
        assertEquals(
            AppProfileCategory.MUSIC,
            AppProfileRegistry.resolve("com.spotify.tv").category
        )
        assertEquals(
            AppProfileCategory.GENERIC_APP,
            AppProfileRegistry.resolve("com.example.customapp").category
        )
        assertEquals(
            AppProfileCategory.GENERIC_APP,
            AppProfileRegistry.resolve("com.webos.app.lgchannels").category
        )
        assertEquals(
            AppProfileCategory.GENERIC_APP,
            AppProfileRegistry.resolve("com.webos.app.inputmgr").category
        )
        assertEquals(
            AppProfileCategory.BROWSER,
            AppProfileRegistry.resolve("com.example.webbrowser").category
        )
    }

    @Test
    fun resolvesDiscoveredWebOsHubApps() {
        val expectedVideo = listOf(
            "com.685631.3411",
            "de.benzac.msx",
            "cdp-30",
            "yota.play",
            "tv.beetv.webos",
            "ivi",
            "megogo.hd"
        )
        for (appId in expectedVideo) {
            assertEquals(
                "Expected VIDEO_STREAMING for $appId",
                AppProfileCategory.VIDEO_STREAMING,
                AppProfileRegistry.resolve(appId).category
            )
        }
    }

    @Test
    fun assignsAdaptiveTopRightActionByAppType() {
        val nextVideoApps = listOf(
            "youtube.leanback.v4",
            "spotify-beehive",
            "com.webos.app.photovideo",
            "cdp-30",
            "com.smarttube.beta",
            "ru.yandex.music"
        )
        for (appId in nextVideoApps) {
            assertEquals(
                "Expected NEXT_VIDEO for $appId",
                MediaSecondaryAction.NEXT_VIDEO,
                AppProfileRegistry.resolve(appId).topRightAction
            )
        }

        val fastForwardApps = listOf(
            "netflix",
            "com.685631.3411",
            "ivi",
            "yota.play",
            "amazon"
        )
        for (appId in fastForwardApps) {
            assertEquals(
                "Expected FAST_FORWARD for $appId",
                MediaSecondaryAction.FAST_FORWARD,
                AppProfileRegistry.resolve(appId).topRightAction
            )
        }
    }

    @Test
    fun assignsAdaptiveBottomLeftActionByAppType() {
        val subtitleApps = listOf(
            "youtube.leanback.v4",
            "com.webos.app.photovideo",
            "com.webos.app.mediadiscovery",
            "de.benzac.msx",
            "cdp-30",
            "com.smarttube.beta"
        )
        for (appId in subtitleApps) {
            assertEquals(
                "Expected SUBTITLES for $appId",
                MediaBottomLeftAction.SUBTITLES,
                AppProfileRegistry.resolve(appId).bottomLeftAction
            )
        }

        val rewindApps = listOf(
            "netflix",
            "com.685631.3411",
            "ivi",
            "yota.play",
            "amazon"
        )
        for (appId in rewindApps) {
            assertEquals(
                "Expected REWIND for $appId",
                MediaBottomLeftAction.REWIND,
                AppProfileRegistry.resolve(appId).bottomLeftAction
            )
        }
    }

    @Test
    fun detectsOnlineCinemaAppsAccurately() {
        val cinemaApps = listOf(
            "com.685631.3411",
            "ivi",
            "tv.beetv.webos",
            "tv.24h.freedommedia",
            "megogo.hd",
            "yota.play",
            "netflix",
            "amazon"
        )
        for (appId in cinemaApps) {
            assertTrue(
                "Expected isOnlineCinemaApp=true for $appId",
                AppProfileRegistry.isOnlineCinemaApp(appId)
            )
        }

        val nonCinemaApps = listOf(
            "youtube.leanback.v4",
            "com.webos.app.livetv",
            "com.webos.app.home",
            "com.webos.app.browser",
            null,
            ""
        )
        for (appId in nonCinemaApps) {
            org.junit.Assert.assertFalse(
                "Expected isOnlineCinemaApp=false for $appId",
                AppProfileRegistry.isOnlineCinemaApp(appId)
            )
        }
    }

    @Test
    fun displayTitleLocalizesKnownTvAppsAndPreservesUnknownTitles() {
        AppLocaleManager.updateCurrent(AppLanguage.EN)
        assertEquals("Web Browser", AppProfileRegistry.displayTitle("com.webos.app.browser", "Веб-браузер"))
        assertEquals("Home Dashboard", AppProfileRegistry.displayTitle("com.webos.app.homeconnect", "Панель управления домом"))
        assertEquals("IVI", AppProfileRegistry.displayTitle("ivi", "Иви"))
        assertEquals("MEGOGO", AppProfileRegistry.displayTitle("megogo.hd", "MEGOGO: ТВ, Кино, Аудиокниги"))
        assertEquals("Okko", AppProfileRegistry.displayTitle("yota.play", "Okko: кино, сериалы, спорт, ТВ"))
        assertEquals("Tvigle", AppProfileRegistry.displayTitle("tvigle", "Твигл"))
        assertEquals("Movie Releases", AppProfileRegistry.displayTitle("com.27668.188461", "Новинки кино"))
        assertEquals("Кинопоиск", AppProfileRegistry.displayTitle("com.685631.3411", "Кинопоиск"))
        assertEquals("My Custom App", AppProfileRegistry.displayTitle("com.custom.app", "My Custom App"))

        AppLocaleManager.updateCurrent(AppLanguage.RU)
        assertEquals("Панель управления домом", AppProfileRegistry.displayTitle("com.webos.app.homeconnect", "Home Dashboard"))
        assertEquals("Новинки кино", AppProfileRegistry.displayTitle("com.27668.188461", "Movie Releases"))
        assertEquals("Браузер", AppProfileRegistry.displayTitle("com.webos.app.browser", "Web Browser"))
    }
}
