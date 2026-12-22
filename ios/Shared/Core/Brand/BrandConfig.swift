import Foundation

enum BrandConfig {
    static let brandName = ""
    static let appDisplayName = "webOS Remote"
    static let webOsAppId = "dev.zu1952.webosremote"
    static let webOsVendorId = "dev.zu1952"
    static let supportWhatsAppPhone = ""
    static let supportWebsiteUrl = ""
    static let warrantyUrl = ""
    static let privacyPolicyUrl = ""
    static let supportedSeries = "webOS Hub"
    static let isBrandedOem = false
    static let primaryAccentHex: UInt32 = 0x38BDF8
    static let secondaryAccentHex: UInt32 = 0x818CF8

    static let versionName: String =
        (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .isEmpty == false
            ? (Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "0.2.0")
            : "0.2.0"

    static let buildNumber: String = {
        let raw = (Bundle.main.infoDictionary?["CFBundleVersion"] as? String)?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return raw.isEmpty ? "1" : raw
    }()

    static let fullVersionLabel: String = "\(versionName) (\(buildNumber))"
    static var defaultSupportCity: String {
        guard isBrandedOem else { return "" }
        return AppLocaleManager.tr(
            ru: "Алматы",
            en: "Almaty",
            fr: "Almaty",
            es: "Almaty",
            de: "Almaty",
            ar: "ألماتي",
            zhHant: "阿拉木圖",
            ko: "알마티",
            ja: "アルマトイ"
        )
    }

    static func buildSupportWhatsAppURL(
        modelName: String?,
        serialNumber: String?,
        diagnosticsSummary: String? = nil,
        problemDescription: String? = nil,
        city: String? = nil,
        macAddress: String? = nil,
        tvSwVersion: String? = nil,
        tvActivitySummary: String? = nil,
        appVersionSummary: String? = nil,
        issueCategory: String? = nil,
        phone: String = supportWhatsAppPhone,
        brand: String = brandName.isEmpty ? appDisplayName : brandName
    ) -> URL? {
        let cleanPhone = phone.filter(\.isNumber)
        guard !cleanPhone.isEmpty else { return nil }

        var lines: [String] = [
            AppLocaleManager.tr(
                ru: "Здравствуйте! Нужна поддержка по ТВ \(brand).",
                en: "Hello! I need support for my \(brand) TV.",
                fr: "Bonjour ! J'ai besoin d'assistance pour mon téléviseur \(brand).",
                es: "¡Hola! Necesito soporte para mi televisor \(brand).",
                de: "Hallo! Ich brauche Unterstützung für meinen \(brand)-Fernseher.",
                ar: "مرحباً! أحتاج إلى دعم لتلفاز \(brand) الخاص بي.",
                zhHant: "您好！我需要 \(brand) 電視的支援。",
                ko: "안녕하세요! \(brand) TV 지원이 필요합니다.",
                ja: "こんにちは！\(brand) テレビのサポートが必要です。"
            )
        ]
        if let cleanCity = city?.trimmingCharacters(in: .whitespacesAndNewlines), !cleanCity.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Город: \(cleanCity)",
                    en: "City: \(cleanCity)",
                    fr: "Ville : \(cleanCity)",
                    es: "Ciudad: \(cleanCity)",
                    de: "Stadt: \(cleanCity)",
                    ar: "المدينة: \(cleanCity)",
                    zhHant: "城市：\(cleanCity)",
                    ko: "도시: \(cleanCity)",
                    ja: "都市：\(cleanCity)"
                )
            )
        }
        if let model = modelName?.trimmingCharacters(in: .whitespacesAndNewlines), !model.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Модель: \(model)",
                    en: "Model: \(model)",
                    fr: "Modèle : \(model)",
                    es: "Modelo: \(model)",
                    de: "Modell: \(model)",
                    ar: "الطراز: \(model)",
                    zhHant: "型號：\(model)",
                    ko: "모델: \(model)",
                    ja: "モデル：\(model)"
                )
            )
        }
        if let serial = serialNumber?.trimmingCharacters(in: .whitespacesAndNewlines), !serial.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Серийный номер (S/N): \(serial)",
                    en: "Serial Number (S/N): \(serial)",
                    fr: "Numéro de série (S/N) : \(serial)",
                    es: "Número de serie (S/N): \(serial)",
                    de: "Seriennummer (S/N): \(serial)",
                    ar: "الرقم التسلسلي (S/N): \(serial)",
                    zhHant: "序號 (S/N)：\(serial)",
                    ko: "일련번호 (S/N): \(serial)",
                    ja: "シリアル番号 (S/N)：\(serial)"
                )
            )
        }
        if let mac = macAddress?.trimmingCharacters(in: .whitespacesAndNewlines), !mac.isEmpty {
            lines.append("MAC: \(mac)")
        }
        if let sw = tvSwVersion?.trimmingCharacters(in: .whitespacesAndNewlines), !sw.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Версия ПО: \(sw)",
                    en: "TV Software: \(sw)",
                    fr: "Logiciel TV : \(sw)",
                    es: "Software del TV: \(sw)",
                    de: "TV-Software: \(sw)",
                    ar: "برنامج التلفاز: \(sw)",
                    zhHant: "電視軟體：\(sw)",
                    ko: "TV 소프트웨어: \(sw)",
                    ja: "TVソフトウェア：\(sw)"
                )
            )
        }
        if let diag = diagnosticsSummary?.trimmingCharacters(in: .whitespacesAndNewlines), !diag.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Сеть: \(diag)",
                    en: "Network: \(diag)",
                    fr: "Réseau : \(diag)",
                    es: "Red: \(diag)",
                    de: "Netzwerk: \(diag)",
                    ar: "الشبكة: \(diag)",
                    zhHant: "網路：\(diag)",
                    ko: "네트워크: \(diag)",
                    ja: "ネットワーク：\(diag)"
                )
            )
        }
        if let activity = tvActivitySummary?.trimmingCharacters(in: .whitespacesAndNewlines), !activity.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Сейчас на ТВ: \(activity)",
                    en: "On TV now: \(activity)",
                    fr: "Sur la TV actuellement : \(activity)",
                    es: "Ahora en el TV: \(activity)",
                    de: "Aktuell auf dem TV: \(activity)",
                    ar: "على التلفاز الآن: \(activity)",
                    zhHant: "電視目前內容：\(activity)",
                    ko: "현재 TV 화면: \(activity)",
                    ja: "現在のテレビ画面：\(activity)"
                )
            )
        }
        if let appSummary = appVersionSummary?.trimmingCharacters(in: .whitespacesAndNewlines), !appSummary.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Приложение: \(appSummary)",
                    en: "App: \(appSummary)",
                    fr: "Application : \(appSummary)",
                    es: "Aplicación: \(appSummary)",
                    de: "App: \(appSummary)",
                    ar: "التطبيق: \(appSummary)",
                    zhHant: "應用程式：\(appSummary)",
                    ko: "앱: \(appSummary)",
                    ja: "アプリ：\(appSummary)"
                )
            )
        }
        if let category = issueCategory?.trimmingCharacters(in: .whitespacesAndNewlines), !category.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Тема: \(category)",
                    en: "Topic: \(category)",
                    fr: "Sujet : \(category)",
                    es: "Tema: \(category)",
                    de: "Thema: \(category)",
                    ar: "الموضوع: \(category)",
                    zhHant: "主題：\(category)",
                    ko: "주제: \(category)",
                    ja: "トピック：\(category)"
                )
            )
        }
        let problemLabel = AppLocaleManager.tr(
            ru: "Описание проблемы:",
            en: "Problem description:",
            fr: "Description du problème :",
            es: "Descripción del problema:",
            de: "Problembeschreibung:",
            ar: "وصف المشكلة:",
            zhHant: "問題描述：",
            ko: "문제 설명:",
            ja: "問題の説明："
        )
        lines.append("")
        let cleanProblem = problemDescription?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if !cleanProblem.isEmpty {
            lines.append(problemLabel)
            lines.append(cleanProblem)
        } else {
            lines.append("\(problemLabel) ")
        }

        let message = lines.joined(separator: "\n")
        var allowed = CharacterSet.urlQueryAllowed
        allowed.remove(charactersIn: "&+=?")
        guard let encoded = message.addingPercentEncoding(withAllowedCharacters: allowed) else {
            return nil
        }
        return URL(string: "https://wa.me/\(cleanPhone)?text=\(encoded)")
    }
}
