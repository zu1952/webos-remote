import XCTest
@testable import SmartTVRemote

final class AppLocaleManagerTests: XCTestCase {
    func testResolvesEffectiveTagsAcrossSystemAndExplicitLanguages() {
        XCTAssertEqual("en", AppLocaleManager.resolveEffectiveTag(language: .en, systemLanguageTag: "ru-RU"))
        XCTAssertEqual("ru", AppLocaleManager.resolveEffectiveTag(language: .ru, systemLanguageTag: "en-US"))
        XCTAssertEqual("fr", AppLocaleManager.resolveEffectiveTag(language: .fr, systemLanguageTag: "en-US"))
        XCTAssertEqual("es", AppLocaleManager.resolveEffectiveTag(language: .es, systemLanguageTag: "en-US"))
        XCTAssertEqual("de", AppLocaleManager.resolveEffectiveTag(language: .de, systemLanguageTag: "en-US"))
        XCTAssertEqual("ar-AE", AppLocaleManager.resolveEffectiveTag(language: .ar, systemLanguageTag: "en-US"))
        XCTAssertEqual("zh-Hant", AppLocaleManager.resolveEffectiveTag(language: .zhHant, systemLanguageTag: "en-US"))
        XCTAssertEqual("ko", AppLocaleManager.resolveEffectiveTag(language: .ko, systemLanguageTag: "en-US"))
        XCTAssertEqual("ja", AppLocaleManager.resolveEffectiveTag(language: .ja, systemLanguageTag: "en-US"))

        XCTAssertEqual("ru", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "ru-RU"))
        XCTAssertEqual("fr", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "fr-FR"))
        XCTAssertEqual("es", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "es-ES"))
        XCTAssertEqual("de", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "de-DE"))
        XCTAssertEqual("ar-AE", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "ar-AE"))
        XCTAssertEqual("zh-Hant", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "zh-Hant"))
        XCTAssertEqual("zh-Hant", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "zh-TW"))
        XCTAssertEqual("zh-Hant", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "zh-HK"))
        XCTAssertEqual("ko", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "ko-KR"))
        XCTAssertEqual("ja", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "ja-JP"))
        XCTAssertEqual("en", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "kk-KZ"))
        XCTAssertEqual("en", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "ky-KG"))
        XCTAssertEqual("en", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "uz-UZ"))
        XCTAssertEqual("en", AppLocaleManager.resolveEffectiveTag(language: .system, systemLanguageTag: "zh-CN"))
    }

    func testResolvesLocalizationAndYouTubeLocaleHeaders() {
        let prev = AppLocaleManager.shared.currentLanguage
        defer { AppLocaleManager.shared.updateCurrentSync(prev) }

        AppLocaleManager.shared.updateCurrentSync(.ar)
        XCTAssertEqual("ar", AppLocaleManager.youtubeHl())
        XCTAssertEqual("AE", AppLocaleManager.youtubeGl())
        XCTAssertEqual("ar-AE", AppLocaleManager.speechRecognitionLocale())
        XCTAssertEqual("ar-AE,ar;q=0.9,en;q=0.8", AppLocaleManager.acceptLanguageHeader())
        XCTAssertTrue(AppLocaleManager.isRtl())
        XCTAssertEqual("مرحباً", AppLocaleManager.tr(ru: "Привет", en: "Hello", ar: "مرحباً"))

        AppLocaleManager.shared.updateCurrentSync(.zhHant)
        XCTAssertEqual("zh-TW", AppLocaleManager.youtubeHl())
        XCTAssertEqual("TW", AppLocaleManager.youtubeGl())
        XCTAssertEqual("zh-TW", AppLocaleManager.speechRecognitionLocale())
        XCTAssertFalse(AppLocaleManager.isRtl())
        XCTAssertEqual("你好", AppLocaleManager.tr(ru: "Привет", en: "Hello", zhHant: "你好"))
    }
}
