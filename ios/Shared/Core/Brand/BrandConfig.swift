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
            kk: "Алматы",
            ky: "Алматы",
            uz: "Almati"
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
                kk: "Сәлеметсіз бе! \(brand) теледидары бойынша қолдау қажет.",
                ky: "Саламатсызбы! \(brand) сыналгысы боюнча колдоо керек.",
                uz: "Assalomu alaykum! \(brand) televizori böyiça yordam kerak."
            )
        ]
        if let cleanCity = city?.trimmingCharacters(in: .whitespacesAndNewlines), !cleanCity.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Город: \(cleanCity)",
                    en: "City: \(cleanCity)",
                    kk: "Қала: \(cleanCity)",
                    ky: "Шаар: \(cleanCity)",
                    uz: "Şahar: \(cleanCity)"
                )
            )
        }
        if let model = modelName?.trimmingCharacters(in: .whitespacesAndNewlines), !model.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Модель: \(model)",
                    en: "Model: \(model)",
                    kk: "Модель: \(model)",
                    ky: "Модели: \(model)",
                    uz: "Model: \(model)"
                )
            )
        }
        if let serial = serialNumber?.trimmingCharacters(in: .whitespacesAndNewlines), !serial.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Серийный номер (S/N): \(serial)",
                    en: "Serial Number (S/N): \(serial)",
                    kk: "Сериялық нөмір (S/N): \(serial)",
                    ky: "Сериялык номери (S/N): \(serial)",
                    uz: "Seriya raqami (S/N): \(serial)"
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
                    kk: "БҚ нұсқасы: \(sw)",
                    ky: "ПТ версиясы: \(sw)",
                    uz: "Dastur versiyasi: \(sw)"
                )
            )
        }
        if let diag = diagnosticsSummary?.trimmingCharacters(in: .whitespacesAndNewlines), !diag.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Сеть: \(diag)",
                    en: "Network: \(diag)",
                    kk: "Желі: \(diag)",
                    ky: "Тармак: \(diag)",
                    uz: "Tarmoq: \(diag)"
                )
            )
        }
        if let activity = tvActivitySummary?.trimmingCharacters(in: .whitespacesAndNewlines), !activity.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Сейчас на ТВ: \(activity)",
                    en: "On TV now: \(activity)",
                    kk: "Қазір ТД-да: \(activity)",
                    ky: "Азыр ТВда: \(activity)",
                    uz: "Hozir TVda: \(activity)"
                )
            )
        }
        if let appSummary = appVersionSummary?.trimmingCharacters(in: .whitespacesAndNewlines), !appSummary.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Приложение: \(appSummary)",
                    en: "App: \(appSummary)",
                    kk: "Қосымша: \(appSummary)",
                    ky: "Тиркеме: \(appSummary)",
                    uz: "Ilova: \(appSummary)"
                )
            )
        }
        if let category = issueCategory?.trimmingCharacters(in: .whitespacesAndNewlines), !category.isEmpty {
            lines.append(
                AppLocaleManager.tr(
                    ru: "Тема: \(category)",
                    en: "Topic: \(category)",
                    kk: "Тақырып: \(category)",
                    ky: "Темасы: \(category)",
                    uz: "Mavzu: \(category)"
                )
            )
        }
        let problemLabel = AppLocaleManager.tr(
            ru: "Описание проблемы:",
            en: "Problem description:",
            kk: "Мәселе сипаттамасы:",
            ky: "Көйгөйдүн сүрөттөмөсү:",
            uz: "Muammo tavsifi:"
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
