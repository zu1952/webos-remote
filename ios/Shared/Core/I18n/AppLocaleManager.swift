import Combine
import Foundation

enum AppLanguage: String, CaseIterable, Codable, Identifiable {
    case system = "SYSTEM"
    case en = "EN"
    case ru = "RU"
    case fr = "FR"
    case es = "ES"
    case de = "DE"
    case ar = "AR"
    case zhHant = "ZH_HANT"
    case ko = "KO"
    case ja = "JA"

    var id: String { rawValue }

    var tag: String? {
        switch self {
        case .system: return nil
        case .en: return "en"
        case .ru: return "ru"
        case .fr: return "fr"
        case .es: return "es"
        case .de: return "de"
        case .ar: return "ar-AE"
        case .zhHant: return "zh-Hant"
        case .ko: return "ko"
        case .ja: return "ja"
        }
    }
}

final class AppLocaleManager: ObservableObject {
    static let shared = AppLocaleManager()

    @Published private(set) var currentLanguage: AppLanguage = .system

    private var storedLanguage: AppLanguage = .system
    private let lock = NSLock()

    func updateCurrent(_ language: AppLanguage) {
        lock.lock()
        let changed = storedLanguage != language
        storedLanguage = language
        lock.unlock()
        guard changed else { return }
        if Thread.isMainThread {
            currentLanguage = language
        } else {
            DispatchQueue.main.async { [weak self] in
                self?.currentLanguage = language
            }
        }
    }

    /// Synchronous update for unit tests and initial app launch before SwiftUI renders.
    func updateCurrentSync(_ language: AppLanguage) {
        lock.lock()
        storedLanguage = language
        if Thread.isMainThread {
            currentLanguage = language
        }
        lock.unlock()
        if !Thread.isMainThread {
            DispatchQueue.main.async { [weak self] in
                self?.currentLanguage = language
            }
        }
    }

    static func resolveEffectiveTag(language: AppLanguage, systemLanguageTag: String?) -> String {
        switch language {
        case .en: return "en"
        case .ru: return "ru"
        case .fr: return "fr"
        case .es: return "es"
        case .de: return "de"
        case .ar: return "ar-AE"
        case .zhHant: return "zh-Hant"
        case .ko: return "ko"
        case .ja: return "ja"
        case .system:
            let normalized = (systemLanguageTag ?? "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
                .lowercased()
                .replacingOccurrences(of: "_", with: "-")
            if normalized.hasPrefix("ru") { return "ru" }
            if normalized.hasPrefix("fr") { return "fr" }
            if normalized.hasPrefix("es") { return "es" }
            if normalized.hasPrefix("de") { return "de" }
            if normalized.hasPrefix("ar") { return "ar-AE" }
            if normalized.hasPrefix("zh-hant") ||
                normalized.hasPrefix("zh-tw") ||
                normalized.hasPrefix("zh-hk") ||
                normalized.hasPrefix("zh-mo") { return "zh-Hant" }
            if normalized.hasPrefix("ko") { return "ko" }
            if normalized.hasPrefix("ja") { return "ja" }
            return "en"
        }
    }

    static func systemLanguageTag() -> String {
        if let preferred = Locale.preferredLanguages.first, !preferred.isEmpty {
            return preferred
        }
        return Locale.current.identifier
    }

    static func effectiveTag(language: AppLanguage? = nil) -> String {
        let lang: AppLanguage
        if let language {
            lang = language
        } else {
            shared.lock.lock()
            lang = shared.storedLanguage
            shared.lock.unlock()
        }
        return resolveEffectiveTag(language: lang, systemLanguageTag: systemLanguageTag())
    }

    static func isRussian(language: AppLanguage? = nil) -> Bool {
        effectiveTag(language: language) == "ru"
    }

    static func isRtl(language: AppLanguage? = nil) -> Bool {
        effectiveTag(language: language).hasPrefix("ar")
    }

    static func tr(
        ru: String,
        en: String,
        fr: String? = nil,
        es: String? = nil,
        de: String? = nil,
        ar: String? = nil,
        zhHant: String? = nil,
        ko: String? = nil,
        ja: String? = nil
    ) -> String {
        switch effectiveTag() {
        case "ru": return ru
        case "fr": return fr ?? en
        case "es": return es ?? en
        case "de": return de ?? en
        case "ar-AE": return ar ?? en
        case "zh-Hant": return zhHant ?? en
        case "ko": return ko ?? en
        case "ja": return ja ?? en
        default: return en
        }
    }

    static func speechRecognitionLocale() -> String {
        switch effectiveTag() {
        case "ru": return "ru-RU"
        case "fr": return "fr-FR"
        case "es": return "es-ES"
        case "de": return "de-DE"
        case "ar-AE": return "ar-AE"
        case "zh-Hant": return "zh-TW"
        case "ko": return "ko-KR"
        case "ja": return "ja-JP"
        default: return "en-US"
        }
    }

    static func youtubeHl() -> String {
        switch effectiveTag() {
        case "ar-AE": return "ar"
        case "zh-Hant": return "zh-TW"
        default: return effectiveTag()
        }
    }

    static func youtubeGl() -> String {
        switch effectiveTag() {
        case "ru": return "RU"
        case "fr": return "FR"
        case "es": return "ES"
        case "de": return "DE"
        case "ar-AE": return "AE"
        case "zh-Hant": return "TW"
        case "ko": return "KR"
        case "ja": return "JP"
        default: return "US"
        }
    }

    static func acceptLanguageHeader() -> String {
        switch effectiveTag() {
        case "ru": return "ru-RU,ru;q=0.9,en;q=0.8"
        case "fr": return "fr-FR,fr;q=0.9,en;q=0.8"
        case "es": return "es-ES,es;q=0.9,en;q=0.8"
        case "de": return "de-DE,de;q=0.9,en;q=0.8"
        case "ar-AE": return "ar-AE,ar;q=0.9,en;q=0.8"
        case "zh-Hant": return "zh-TW,zh-Hant;q=0.9,zh;q=0.8,en;q=0.7"
        case "ko": return "ko-KR,ko;q=0.9,en;q=0.8"
        case "ja": return "ja-JP,ja;q=0.9,en;q=0.8"
        default: return "en-US,en;q=0.9"
        }
    }
}
