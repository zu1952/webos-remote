import XCTest
@testable import SmartTVRemote

final class AppProfileRegistryTests: XCTestCase {
    override func tearDown() {
        super.tearDown()
        AppLocaleManager.shared.updateCurrentSync(.system)
    }

    func testResolvesWebOsLauncherToHome() {
        let profile = AppProfileRegistry.resolve("com.webos.app.home")
        XCTAssertEqual(.homeLauncher, profile.category)
    }

    func testResolvesWebOsYouTube() {
        XCTAssertEqual(.videoStreaming, AppProfileRegistry.resolve("youtube.leanback.v4").category)
    }

    func testResolvesBrowserWithTouchpadPreference() {
        let profile = AppProfileRegistry.resolve("com.webos.app.browser")
        XCTAssertEqual(.browser, profile.category)
        XCTAssertTrue(profile.preferTouchpad)
        XCTAssertEqual(.browser, AppProfileRegistry.resolve("com.example.webbrowser").category)
        XCTAssertEqual(.genericApp, AppProfileRegistry.resolve("com.webos.app.settings").category)
        XCTAssertEqual(.genericApp, AppProfileRegistry.resolve("com.webos.app.customtool").category)
    }

    func testResolvesKeywordHeuristicsAndUnknownFallback() {
        XCTAssertEqual(.videoStreaming, AppProfileRegistry.resolve("ru.kinopoisk.tv").category)
        XCTAssertEqual(.music, AppProfileRegistry.resolve("com.spotify.tv").category)
        XCTAssertEqual(.genericApp, AppProfileRegistry.resolve("com.example.customapp").category)
    }

    func testResolvesDiscoveredWebOsHubApps() {
        let expectedVideo = [
            "com.685631.3411",
            "de.benzac.msx",
            "cdp-30",
            "yota.play",
            "tv.beetv.webos",
            "ivi",
            "megogo.hd"
        ]
        for appId in expectedVideo {
            XCTAssertEqual(.videoStreaming, AppProfileRegistry.resolve(appId).category, "Expected videoStreaming for \(appId)")
        }
    }

    func testAssignsAdaptiveTopRightActionByAppType() {
        let nextVideoApps = [
            "youtube.leanback.v4",
            "spotify-beehive",
            "com.webos.app.photovideo",
            "cdp-30",
            "com.smarttube.beta",
            "ru.yandex.music"
        ]
        for appId in nextVideoApps {
            XCTAssertEqual(.nextVideo, AppProfileRegistry.resolve(appId).topRightAction)
        }

        let fastForwardApps = ["netflix", "com.685631.3411", "ivi", "yota.play", "amazon"]
        for appId in fastForwardApps {
            XCTAssertEqual(.fastForward, AppProfileRegistry.resolve(appId).topRightAction)
        }
    }

    func testAssignsAdaptiveBottomLeftActionByAppType() {
        let subtitleApps = [
            "youtube.leanback.v4",
            "com.webos.app.photovideo",
            "com.webos.app.mediadiscovery",
            "de.benzac.msx",
            "cdp-30",
            "com.smarttube.beta"
        ]
        for appId in subtitleApps {
            XCTAssertEqual(.subtitles, AppProfileRegistry.resolve(appId).bottomLeftAction)
        }

        let rewindApps = ["netflix", "com.685631.3411", "ivi", "yota.play", "amazon"]
        for appId in rewindApps {
            XCTAssertEqual(.rewind, AppProfileRegistry.resolve(appId).bottomLeftAction)
        }
    }

    func testDetectsOnlineCinemaAppsAccurately() {
        let cinemaApps = [
            "com.685631.3411",
            "ivi",
            "tv.beetv.webos",
            "tv.24h.freedommedia",
            "megogo.hd",
            "yota.play",
            "netflix",
            "amazon"
        ]
        for appId in cinemaApps {
            XCTAssertTrue(AppProfileRegistry.isOnlineCinemaApp(appId))
        }

        let nonCinemaApps: [String?] = [
            "youtube.leanback.v4",
            "com.webos.app.livetv",
            "com.webos.app.home",
            "com.webos.app.browser",
            nil,
            ""
        ]
        for appId in nonCinemaApps {
            XCTAssertFalse(AppProfileRegistry.isOnlineCinemaApp(appId))
        }
    }

    func testDisplayTitleLocalizesKnownTvAppsAndPreservesUnknownTitles() {
        AppLocaleManager.shared.updateCurrentSync(.en)
        XCTAssertEqual("Web Browser", AppProfileRegistry.displayTitle(for: "com.webos.app.browser", tvTitle: "Веб-браузер"))
        XCTAssertEqual("Home Dashboard", AppProfileRegistry.displayTitle(for: "com.webos.app.homeconnect", tvTitle: "Панель управления домом"))
        XCTAssertEqual("IVI", AppProfileRegistry.displayTitle(for: "ivi", tvTitle: "Иви"))
        XCTAssertEqual("MEGOGO", AppProfileRegistry.displayTitle(for: "megogo.hd", tvTitle: "MEGOGO: ТВ, Кино, Аудиокниги"))
        XCTAssertEqual("Okko", AppProfileRegistry.displayTitle(for: "yota.play", tvTitle: "Okko: кино, сериалы, спорт, ТВ"))
        XCTAssertEqual("Tvigle", AppProfileRegistry.displayTitle(for: "tvigle", tvTitle: "Твигл"))
        XCTAssertEqual("Movie Releases", AppProfileRegistry.displayTitle(for: "com.27668.188461", tvTitle: "Новинки кино"))
        XCTAssertEqual("Кинопоиск", AppProfileRegistry.displayTitle(for: "com.685631.3411", tvTitle: "Кинопоиск"))
        XCTAssertEqual("My Custom App", AppProfileRegistry.displayTitle(for: "com.custom.app", tvTitle: "My Custom App"))

        AppLocaleManager.shared.updateCurrentSync(.ru)
        XCTAssertEqual("Панель управления домом", AppProfileRegistry.displayTitle(for: "com.webos.app.homeconnect", tvTitle: "Home Dashboard"))
        XCTAssertEqual("Новинки кино", AppProfileRegistry.displayTitle(for: "com.27668.188461", tvTitle: "Movie Releases"))
        XCTAssertEqual("Браузер", AppProfileRegistry.displayTitle(for: "com.webos.app.browser", tvTitle: "Web Browser"))
    }
}
