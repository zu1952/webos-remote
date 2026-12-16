import XCTest
@testable import SmartTVRemote

final class BrandConfigTests: XCTestCase {
    override func tearDown() {
        super.tearDown()
        AppLocaleManager.shared.updateCurrentSync(.system)
    }

    func testBuildsWhatsAppSupportUriWithModelSerialAndDiagnostics() throws {
        let uri = try XCTUnwrap(
            BrandConfig.buildSupportWhatsAppURL(
                modelName: "65HUB1",
                serialNumber: "SKJY107",
                diagnosticsSummary: "Wi-Fi: OK | VPN: OFF",
                phone: "+1 (555) 010-96-66",
                brand: "AcmeTV"
            )?.absoluteString
        )
        XCTAssertTrue(uri.hasPrefix("https://wa.me/15550109666?text="))
        XCTAssertTrue(uri.contains("65HUB1"))
        XCTAssertTrue(uri.contains("SKJY107"))
        XCTAssertTrue(uri.contains("AcmeTV"))
    }

    func testLocalizesWhatsAppSupportMessageTemplateInEnglishAndRussian() throws {
        AppLocaleManager.shared.updateCurrentSync(.en)
        let enUrl = try XCTUnwrap(
            BrandConfig.buildSupportWhatsAppURL(
                modelName: "65HUB1",
                serialNumber: "SKJY107",
                diagnosticsSummary: "Wi-Fi: Connected | VPN: Off",
                problemDescription: "YouTube does not open",
                city: "Almaty",
                macAddress: "AA:BB:CC:DD:EE:FF",
                tvSwVersion: "webOS23 (03.30.15)",
                tvActivitySummary: "YouTube | Audio: TV Speakers",
                appVersionSummary: "webOS Remote 0.2.0 (18), iOS 18.0",
                issueCategory: "Apps (YouTube, etc.)",
                phone: "+1 (555) 010-96-66",
                brand: "AcmeTV"
            )
        )
        let enText = try XCTUnwrap(URLComponents(url: enUrl, resolvingAgainstBaseURL: false)?.queryItems?.first(where: { $0.name == "text" })?.value)
        XCTAssertTrue(enText.contains("Hello! I need support for my AcmeTV TV."))
        XCTAssertTrue(enText.contains("City: Almaty"))
        XCTAssertTrue(enText.contains("Model: 65HUB1"))
        XCTAssertTrue(enText.contains("Serial Number (S/N): SKJY107"))
        XCTAssertTrue(enText.contains("MAC: AA:BB:CC:DD:EE:FF"))
        XCTAssertTrue(enText.contains("TV Software: webOS23 (03.30.15)"))
        XCTAssertTrue(enText.contains("Network: Wi-Fi: Connected | VPN: Off"))
        XCTAssertTrue(enText.contains("On TV now: YouTube | Audio: TV Speakers"))
        XCTAssertTrue(enText.contains("App: webOS Remote 0.2.0 (18), iOS 18.0"))
        XCTAssertTrue(enText.contains("Topic: Apps (YouTube, etc.)"))
        XCTAssertTrue(enText.contains("Problem description:\nYouTube does not open"))

        AppLocaleManager.shared.updateCurrentSync(.ru)
        let ruUrl = try XCTUnwrap(
            BrandConfig.buildSupportWhatsAppURL(
                modelName: "65HUB1",
                serialNumber: "SKJY107",
                diagnosticsSummary: "Wi-Fi: Подключён | VPN: Выкл",
                problemDescription: "",
                city: "Алматы",
                phone: "+1 (555) 010-96-66",
                brand: "AcmeTV"
            )
        )
        let ruText = try XCTUnwrap(URLComponents(url: ruUrl, resolvingAgainstBaseURL: false)?.queryItems?.first(where: { $0.name == "text" })?.value)
        XCTAssertTrue(ruText.contains("Здравствуйте! Нужна поддержка по ТВ AcmeTV."))
        XCTAssertTrue(ruText.contains("Город: Алматы"))
        XCTAssertTrue(ruText.contains("Модель: 65HUB1"))
        XCTAssertTrue(ruText.contains("Серийный номер (S/N): SKJY107"))
        XCTAssertTrue(ruText.contains("Сеть: Wi-Fi: Подключён | VPN: Выкл"))
        XCTAssertTrue(ruText.contains("Описание проблемы: "))
    }

    func testReturnsNilWhenPhoneIsEmpty() {
        XCTAssertNil(
            BrandConfig.buildSupportWhatsAppURL(
                modelName: "65HUB1",
                serialNumber: "SKJY107",
                phone: "",
                brand: "AcmeTV"
            )
        )
    }
}
