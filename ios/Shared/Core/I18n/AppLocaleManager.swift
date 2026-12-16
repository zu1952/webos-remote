import Combine
import Foundation

enum AppLanguage: String, CaseIterable, Codable, Identifiable {
    case system = "SYSTEM"
    case ru = "RU"
    case kk = "KK"
    case ky = "KY"
    case uz = "UZ"
    case en = "EN"

    var id: String { rawValue }

    var tag: String? {
        switch self {
        case .system: return nil
        case .ru: return "ru"
        case .kk: return "kk"
        case .ky: return "ky"
        case .uz: return "uz"
        case .en: return "en"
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
        case .ru: return "ru"
        case .kk: return "kk"
        case .ky: return "ky"
        case .uz: return "uz"
        case .en: return "en"
        case .system:
            let normalized = (systemLanguageTag ?? "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
                .lowercased()
            if normalized.hasPrefix("ru") { return "ru" }
            if normalized.hasPrefix("kk") { return "kk" }
            if normalized.hasPrefix("ky") { return "ky" }
            if normalized.hasPrefix("uz") { return "uz" }
            return "en"
        }
    }

    static func systemLanguageTag() -> String {
        if let preferred = Locale.preferredLanguages.first, !preferred.isEmpty {
            return preferred
        }
        return Locale.current.language.languageCode?.identifier ?? "en"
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

    static func tr(
        ru: String,
        en: String,
        kk: String? = nil,
        ky: String? = nil,
        uz: String? = nil
    ) -> String {
        switch effectiveTag() {
        case "ru": return ru
        case "kk": return kk ?? ru
        case "ky": return ky ?? ru
        case "uz": return uz ?? en
        default: return en
        }
    }

    static func speechRecognitionLocale() -> String {
        switch effectiveTag() {
        case "ru": return "ru-RU"
        case "kk": return "kk-KZ"
        case "ky": return "ky-KG"
        case "uz": return "uz-UZ"
        default: return "en-US"
        }
    }

    static func youtubeHl() -> String {
        effectiveTag()
    }

    static func youtubeGl() -> String {
        switch effectiveTag() {
        case "ru": return "RU"
        case "kk": return "KZ"
        case "ky": return "KG"
        case "uz": return "UZ"
        default: return "US"
        }
    }

    static func acceptLanguageHeader() -> String {
        switch effectiveTag() {
        case "ru": return "ru-RU,ru;q=0.9,en;q=0.8"
        case "kk": return "kk-KZ,kk;q=0.9,ru;q=0.8,en;q=0.7"
        case "ky": return "ky-KG,ky;q=0.9,ru;q=0.8,en;q=0.7"
        case "uz": return "uz-UZ,uz;q=0.9,ru;q=0.8,en;q=0.7"
        default: return "en-US,en;q=0.9"
        }
    }
}
