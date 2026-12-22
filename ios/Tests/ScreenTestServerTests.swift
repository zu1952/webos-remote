import XCTest
@testable import SmartTVRemote

final class ScreenTestServerTests: XCTestCase {
    override func tearDown() {
        super.tearDown()
        AppLocaleManager.shared.updateCurrentSync(.system)
    }

    func testBuildsValidHtmlPageForEveryPattern() {
        AppLocaleManager.shared.updateCurrentSync(.en)
        for pattern in ScreenTestPattern.allCases {
            let html = ScreenTestServer.buildHtmlPage(pattern: pattern)
            XCTAssertTrue(html.contains("<!DOCTYPE html>"))
            XCTAssertTrue(html.contains("<html lang=\"en\">"))
            XCTAssertTrue(html.contains("var idx = Math.max(0, order.indexOf('\(pattern.key)'))"))
            XCTAssertTrue(html.contains("Dead Pixel Test: RED"))
            XCTAssertTrue(html.contains("Uniformity / DSE Test"))
            XCTAssertTrue(html.contains("/state?ts="))
            XCTAssertTrue(html.contains("XMLHttpRequest"))
        }
    }

    func testLocalizesHtmlPageForRussianArabicAndJapanese() {
        AppLocaleManager.shared.updateCurrentSync(.ru)
        let ruHtml = ScreenTestServer.buildHtmlPage(pattern: .deadPixelsRed)
        XCTAssertTrue(ruHtml.contains("<html lang=\"ru\">"))
        XCTAssertTrue(ruHtml.contains("Тест битых пикселей: КРАСНЫЙ"))

        AppLocaleManager.shared.updateCurrentSync(.ar)
        let arHtml = ScreenTestServer.buildHtmlPage(pattern: .deadPixelsRed)
        XCTAssertTrue(arHtml.contains("<html lang=\"ar-AE\" dir=\"rtl\">"))
        XCTAssertTrue(arHtml.contains("اختبار البكسلات الميتة: أحمر"))

        AppLocaleManager.shared.updateCurrentSync(.ja)
        let jaHtml = ScreenTestServer.buildHtmlPage(pattern: .deadPixelsRed)
        XCTAssertTrue(jaHtml.contains("<html lang=\"ja\">"))
        XCTAssertTrue(jaHtml.contains("ドット抜けテスト：赤"))
    }

    func testExtractsPatternFromHttpRequestLine() {
        XCTAssertEqual(
            "gray",
            ScreenTestServer.extractPatternFromRequestLine("GET /?pattern=gray&ts=12345 HTTP/1.1")
        )
        XCTAssertEqual(
            .deadPixelsBlue,
            ScreenTestPattern.fromKey(
                ScreenTestServer.extractPatternFromRequestLine("GET /?pattern=blue HTTP/1.1")
            )
        )
        assertCalibrationFallback: do {
            XCTAssertEqual(
                .contrastCalibration,
                ScreenTestPattern.fromKey(
                    ScreenTestServer.extractPatternFromRequestLine("GET / HTTP/1.1")
                )
            )
        }
    }

    func testExtractsPathFromHttpRequestLine() {
        XCTAssertEqual(
            "/",
            ScreenTestServer.extractPathFromRequestLine("GET /?pattern=gray&ts=1 HTTP/1.1")
        )
        XCTAssertEqual(
            "/state",
            ScreenTestServer.extractPathFromRequestLine("GET /state?ts=123 HTTP/1.1")
        )
        XCTAssertEqual(
            "/favicon.ico",
            ScreenTestServer.extractPathFromRequestLine("GET /favicon.ico HTTP/1.1")
        )
    }

    func testStepsSolidFillWithWrapAround() {
        XCTAssertEqual(
            .deadPixelsGreen,
            ScreenTestPattern.stepSolidFill(current: .deadPixelsRed, delta: 1)
        )
        XCTAssertEqual(
            .uniformityGray,
            ScreenTestPattern.stepSolidFill(current: .deadPixelsRed, delta: -1)
        )
        XCTAssertEqual(
            .deadPixelsRed,
            ScreenTestPattern.stepSolidFill(current: .uniformityGray, delta: 1)
        )
        XCTAssertEqual(
            .deadPixelsRed,
            ScreenTestPattern.stepSolidFill(current: .contrastCalibration, delta: 1)
        )
    }

    func testIncrementsRevisionAndBuildsStateJsonOnSetPattern() {
        let server = ScreenTestServer()
        let rev1 = server.setPattern(.deadPixelsBlue)
        XCTAssertEqual("{\"pattern\":\"blue\",\"rev\":\(rev1)}", server.buildStateJson())

        let rev2 = server.setPattern(.contrastCalibration)
        XCTAssertEqual(rev1 + 1, rev2)
        XCTAssertEqual("{\"pattern\":\"calibration\",\"rev\":\(rev2)}", server.buildStateJson())
    }
}
