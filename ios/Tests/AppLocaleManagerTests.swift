import XCTest
@testable import SmartTVRemote

final class AppLocaleManagerTests: XCTestCase {
    func testResolvesEffectiveTagsAcrossSystemAndExplicitLanguages() {
        XCTAssertEqual("ru", AppLocaleManager.resolveEffectiveTag(language: .ru, systemLanguageTag: "en-US"))
        XCTAssertEqual("kk", AppLocaleManager.resolveEffectiveTag(language: .kk, systemLanguageTag: "ru-RU"))
        XCTAssertEqual("ky", AppLocaleManager.resolveEffectiveTag(language: .ky, systemLanguageTag: "en"))
        XCTAssertEqual("uz", AppLocaleManager.resolveEffectiveTag(language: .uz, systemLanguageTag: "ru"))
        XCTAssertEqual("en", AppLocaleManager.resolveEffectiveTag(language: .en, systemLanguageTag: "ru-RU"))

        XCTAssertEqual("ru", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "ru-RU"))
        XCTAssertEqual("kk", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "kk-KZ"))
        XCTAssertEqual("ky", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "ky-KG"))
        XCTAssertEqual("uz", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "uz-UZ"))
        XCTAssertEqual("en", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "fr-FR"))
    }

    func testResolvesLocalizationAndYouTubeLocaleHeaders() {
        let prev = AppLocaleManager.shared.currentLanguage
        defer { AppLocaleManager.shared.updateCurrentSync(prev) }

        AppLocaleManager.shared.updateCurrentSync(.kk)
        XCTAssertEqual("kk", AppLocaleManager.youtubeHl())
        XCTAssertEqual("KZ", AppLocaleManager.youtubeGl())
        XCTAssertEqual("kk-KZ", AppLocaleManager.speechRecognitionLocale())
        XCTAssertEqual("қазақша", AppLocaleManager.tr(ru: "рус", en: "eng", kk: "қазақша"))
    }
}
