import SwiftUI
import UIKit

struct MyTvSupportSheet: View {
    private struct IssueCategory: Identifiable {
        let id: String
        let labelProvider: () -> String
    }

    private static let issueCategories: [IssueCategory] = [
        IssueCategory(id: "no_sound") {
            AppLocaleManager.tr(ru: "Нет звука", en: "No sound", kk: "Дыбыс жоқ", ky: "Үн жок", uz: "Ovoz yöq")
        },
        IssueCategory(id: "no_picture") {
            AppLocaleManager.tr(ru: "Нет изображения", en: "No picture", kk: "Бейне жоқ", ky: "Сүрөт жок", uz: "Tasvir yöq")
        },
        IssueCategory(id: "network") {
            AppLocaleManager.tr(ru: "Интернет и Wi-Fi", en: "Internet & Wi-Fi", kk: "Интернет және Wi-Fi", ky: "Интернет жана Wi-Fi", uz: "Internet va Wi-Fi")
        },
        IssueCategory(id: "apps") {
            AppLocaleManager.tr(ru: "Приложения (YouTube и др.)", en: "Apps (YouTube, etc.)", kk: "Қосымшалар (YouTube және т.б.)", ky: "Тиркемелер (YouTube ж.б.)", uz: "Ilovalar (YouTube va b.)")
        },
        IssueCategory(id: "remote") {
            AppLocaleManager.tr(ru: "Пульт", en: "Remote", kk: "Пульт", ky: "Пульт", uz: "Pult")
        },
        IssueCategory(id: "warranty") {
            AppLocaleManager.tr(ru: "Гарантия", en: "Warranty", kk: "Кепілдік", ky: "Кепилдик", uz: "Kafolat")
        }
    ]

    let device: TvDevice?
    var tvState: TvState? = nil
    let isConnected: Bool
    let diagnosticsReport: NetworkDiagnosticsReport?
    let currentLanguage: AppLanguage
    let initialWhatsAppPhone: String
    var savedCity: String? = nil
    let onSelectLanguage: (AppLanguage) -> Void
    let onSaveWhatsAppPhone: (String) -> Void
    var onSaveCity: (String) -> Void = { _ in }
    let onOpenTvSettings: () -> Void
    let onDismiss: () -> Void

    private enum SupportField: Hashable {
        case phone
        case city
        case problem
    }

    @Environment(\.openURL) private var openURL
    @State private var whatsAppPhone: String = ""
    @State private var city: String = ""
    @State private var cityEditedByUser: Bool = false
    @State private var selectedCategoryId: String? = nil
    @State private var problemDescription: String = ""
    @State private var showLanguageSheet = false
    @State private var showPrivacySheet = false
    @State private var showWolGuide = false
    @State private var copiedSerial = false
    @FocusState private var focusedField: SupportField?

    private var brandLabel: String {
        if let b = device?.brand?.trimmingCharacters(in: .whitespacesAndNewlines), !b.isEmpty {
            return b
        }
        return BrandConfig.brandName.isEmpty ? "Smart TV" : BrandConfig.brandName
    }

    private var currentLanguageLabel: String {
        switch currentLanguage {
        case .system: return Strings.languageSystem
        case .ru: return Strings.languageRussian
        case .kk: return Strings.languageKazakh
        case .ky: return Strings.languageKyrgyz
        case .uz: return Strings.languageUzbek
        case .en: return Strings.languageEnglish
        }
    }

    private var headerTitle: String {
        if BrandConfig.isBrandedOem {
            return AppLocaleManager.tr(
                ru: "Мой \(BrandConfig.brandName) • Сервис",
                en: "My \(BrandConfig.brandName) • Service",
                kk: "Менің \(BrandConfig.brandName) • Сервис",
                ky: "Менин \(BrandConfig.brandName) • Сервис",
                uz: "Mening \(BrandConfig.brandName) • Servis"
            )
        }
        return AppLocaleManager.tr(
            ru: "Паспорт и сервис ТВ",
            en: "TV Passport & Service",
            kk: "ТД төлқұжаты және сервис",
            ky: "ТВ паспорту жана сервис",
            uz: "TV pasporti va servis"
        )
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    // 1. Device passport card
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 8) {
                            Image(systemName: "tv")
                                .foregroundColor(RemoteTheme.primary)
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Паспорт телевизора",
                                    en: "TV Passport",
                                    kk: "Теледидар төлқұжаты",
                                    ky: "Сыналгы паспорту",
                                    uz: "Televizor pasporti"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                        }

                        if let device {
                            PassportRowView(
                                label: AppLocaleManager.tr(ru: "Бренд / Модель", en: "Brand / Model", kk: "Бренд / Модель", ky: "Бренд / Модель", uz: "Brend / Model"),
                                value: "\(brandLabel) \(device.modelName)".trimmingCharacters(in: .whitespacesAndNewlines)
                            )

                            let serial = device.serialNumber?.trimmingCharacters(in: .whitespacesAndNewlines)
                            let validSerial = (serial?.isEmpty == false) ? serial : nil
                            HStack {
                                PassportRowView(
                                    label: AppLocaleManager.tr(ru: "Серийный номер", en: "Serial Number", kk: "Сериялық нөмір", ky: "Сериялык номери", uz: "Seriya raqami"),
                                    value: validSerial ?? AppLocaleManager.tr(ru: "Считывается при подключении", en: "Read after TV connects", kk: "Қосылғанда оқылады", ky: "Туташканда окулат", uz: "Ulanganda öqiladi")
                                )
                                Spacer()
                                if let sn = validSerial {
                                    Button {
                                        UIPasteboard.general.string = sn
                                        copiedSerial = true
                                        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
                                            copiedSerial = false
                                        }
                                    } label: {
                                        Image(systemName: copiedSerial ? "checkmark" : "doc.on.doc")
                                            .font(.system(size: 14))
                                            .foregroundColor(copiedSerial ? RemoteTheme.success : RemoteTheme.onSurfaceVariant)
                                    }
                                    .buttonStyle(.plain)
                                    .accessibilityLabel(Strings.cdCopySn)
                                }
                            }

                            let ipMac = [
                                device.ip.isEmpty ? nil : device.ip,
                                device.macAddress
                            ].compactMap { $0 }.joined(separator: " • ")
                            PassportRowView(label: "IP / MAC", value: ipMac)

                            if let rec = device.receiverType?.trimmingCharacters(in: .whitespacesAndNewlines), !rec.isEmpty {
                                PassportRowView(
                                    label: AppLocaleManager.tr(ru: "Тюнер", en: "Tuner", kk: "Тюнер", ky: "Тюнер", uz: "Tyuner"),
                                    value: rec
                                )
                            }
                        } else {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Подключитесь к телевизору, чтобы автоматически считать модель и серийный номер.",
                                    en: "Connect to your TV to automatically read its model and serial number.",
                                    kk: "Модель мен сериялық нөмірді автоматты түрде оқу үшін теледидарға қосылыңыз.",
                                    ky: "Моделди жана сериялык номерди автоматтык түрдө окуу үчүн сыналгыга туташыңыз.",
                                    uz: "Model va seriya raqamini avtomatik öqiş uçun televizorga ulaning."
                                )
                            )
                            .font(.caption)
                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(14)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(RemoteTheme.surfaceVariant))

                    // 2. WhatsApp Support & Warranty
                    let effectiveReport: NetworkDiagnosticsReport? = diagnosticsReport ?? (isConnected
                        ? NetworkDiagnosticsReport(
                            wifiConnected: true,
                            vpnActive: false,
                            localIpv4: nil,
                            targetIp: device?.ip,
                            port3001Open: true,
                            port3000Open: nil,
                            latencyMs: nil
                        )
                        : nil)
                    let diagSummary = effectiveReport.map {
                        NetworkDiagnostics.formatSummary(
                            $0,
                            tvConnectionType: tvState?.tvConnectionType,
                            tvOnInternet: tvState?.tvOnInternet,
                            isTvConnected: isConnected
                        )
                    }
                    let tvActivitySummary: String? = {
                        guard isConnected, let tv = tvState else { return nil }
                        let fgTitle = AppProfileRegistry.displayTitle(
                            for: tv.foregroundAppId,
                            tvTitle: tv.apps.first(where: { $0.id == tv.foregroundAppId })?.title
                        )
                        var parts: [String] = []
                        if !fgTitle.isEmpty {
                            parts.append(fgTitle)
                        }
                        if let out = tv.soundOutput?.trimmingCharacters(in: .whitespacesAndNewlines), !out.isEmpty {
                            let audioLabel = AppLocaleManager.tr(ru: "Звук", en: "Audio", kk: "Дыбыс", ky: "Үн", uz: "Ovoz")
                            parts.append("\(audioLabel): \(WebOsAudioOutputs.labelFor(out))")
                        }
                        return parts.isEmpty ? nil : parts.joined(separator: " | ")
                    }()
                    let appVersionSummary = "\(BrandConfig.appDisplayName) \(BrandConfig.fullVersionLabel), iOS \(UIDevice.current.systemVersion)"
                    let selectedCategoryLabel = Self.issueCategories
                        .first(where: { $0.id == selectedCategoryId })?
                        .labelProvider()
                    let whatsAppURL = BrandConfig.buildSupportWhatsAppURL(
                        modelName: device?.modelName,
                        serialNumber: device?.serialNumber,
                        diagnosticsSummary: diagSummary,
                        problemDescription: problemDescription,
                        city: city,
                        macAddress: device?.macAddress,
                        tvActivitySummary: tvActivitySummary,
                        appVersionSummary: appVersionSummary,
                        issueCategory: selectedCategoryLabel,
                        phone: whatsAppPhone
                    )
                    let canSendWhatsApp = whatsAppPhone.filter(\.isNumber).count >= 7 && whatsAppURL != nil

                    VStack(alignment: .leading, spacing: 8) {
                        Text(
                            AppLocaleManager.tr(
                                ru: "Номер WhatsApp сервиса",
                                en: "Service WhatsApp number",
                                kk: "Сервис WhatsApp нөмірі",
                                ky: "Сервис WhatsApp номери",
                                uz: "Servis WhatsApp raqami"
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        TextField("+XX XXX XXX XX XX", text: $whatsAppPhone)
                            .keyboardType(.phonePad)
                            .focused($focusedField, equals: .phone)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.surfaceVariant))
                            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))

                        Text(
                            AppLocaleManager.tr(
                                ru: "Город",
                                en: "City",
                                kk: "Қала",
                                ky: "Шаар",
                                uz: "Şahar"
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        TextField(
                            AppLocaleManager.tr(
                                ru: "Например: Алматы",
                                en: "e.g. Almaty",
                                kk: "Мысалы: Алматы",
                                ky: "Мисалы: Бишкек",
                                uz: "Masalan: Toşkent"
                            ),
                            text: $city
                        )
                        .focused($focusedField, equals: .city)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.surfaceVariant))
                        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))
                        .onChange(of: city) { newCity in
                            if focusedField == .city {
                                cityEditedByUser = true
                            }
                            _ = newCity
                        }

                        Text(
                            AppLocaleManager.tr(
                                ru: "Тема обращения (необязательно)",
                                en: "Issue topic (optional)",
                                kk: "Мәселе тақырыбы (міндетті емес)",
                                ky: "Көйгөйдүн темасы (милдеттүү эмес)",
                                uz: "Muammo mavzusi (ixtiyoriy)"
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(Self.issueCategories) { cat in
                                    let selected = (selectedCategoryId == cat.id)
                                    Button {
                                        Haptics.tap()
                                        selectedCategoryId = selected ? nil : cat.id
                                    } label: {
                                        Text(cat.labelProvider())
                                            .font(.caption.weight(.medium))
                                            .padding(.horizontal, 12)
                                            .padding(.vertical, 7)
                                            .background(
                                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                                    .fill(selected ? RemoteTheme.primaryContainer : RemoteTheme.surfaceVariant)
                                            )
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                                    .stroke(selected ? RemoteTheme.primary : RemoteTheme.outline, lineWidth: 1)
                                            )
                                            .foregroundColor(selected ? RemoteTheme.onPrimaryContainer : RemoteTheme.onSurface)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }

                        Text(
                            AppLocaleManager.tr(
                                ru: "Описание проблемы",
                                en: "Problem description",
                                kk: "Мәселе сипаттамасы",
                                ky: "Көйгөйдүн сүрөттөмөсү",
                                uz: "Muammo tavsifi"
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        TextField(
                            AppLocaleManager.tr(
                                ru: "Опишите, что случилось (необязательно)",
                                en: "Describe the issue (optional)",
                                kk: "Не болғанын жазыңыз (міндетті емес)",
                                ky: "Эмне болгонун жазыңыз (милдеттүү эмес)",
                                uz: "Nima bölganini yozing (ixtiyoriy)"
                            ),
                            text: $problemDescription,
                            axis: .vertical
                        )
                        .lineLimit(2...5)
                        .focused($focusedField, equals: .problem)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.surfaceVariant))
                        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))

                        Button {
                            onSaveWhatsAppPhone(whatsAppPhone)
                            onSaveCity(city)
                            if let url = whatsAppURL {
                                openURL(url)
                            }
                        } label: {
                            HStack(spacing: 8) {
                                Image(systemName: "bubble.left.and.bubble.right.fill")
                                Text(
                                    AppLocaleManager.tr(
                                        ru: "Отправить в WhatsApp",
                                        en: "Send via WhatsApp",
                                        kk: "WhatsApp-қа жіберу",
                                        ky: "WhatsApp-ка жөнөтүү",
                                        uz: "WhatsApp'ga yuboriş"
                                    )
                                )
                                .fontWeight(.semibold)
                            }
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .background(
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .fill(canSendWhatsApp ? RemoteTheme.primary : RemoteTheme.surfaceVariant)
                            )
                            .foregroundColor(canSendWhatsApp ? RemoteTheme.onPrimary : RemoteTheme.onSurfaceVariant)
                        }
                        .buttonStyle(.plain)
                        .disabled(!canSendWhatsApp)

                        if !BrandConfig.warrantyUrl.isEmpty, let wUrl = URL(string: BrandConfig.warrantyUrl) {
                            Button {
                                openURL(wUrl)
                            } label: {
                                HStack(spacing: 8) {
                                    Image(systemName: "checkmark.shield.fill")
                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "Гарантия и сайт",
                                            en: "Warranty & Website",
                                            kk: "Кепілдік және сайт",
                                            ky: "Кепилдик жана сайт",
                                            uz: "Kafolat va sayt"
                                        )
                                    )
                                }
                                .frame(maxWidth: .infinity)
                                .frame(height: 44)
                                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))
                                .foregroundColor(RemoteTheme.onSurface)
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    Button {
                        showWolGuide.toggle()
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "power.circle")
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Как включить ТВ с телефона (WoL)",
                                    en: "How to turn on TV from phone (WoL)",
                                    kk: "ТД-ны телефоннан қосу (WoL)",
                                    ky: "ТВны телефондон күйгүзүү (WoL)",
                                    uz: "TVni telefondan yoqiş (WoL)"
                                )
                            )
                            .lineLimit(1)
                        }
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))
                        .foregroundColor(RemoteTheme.onSurface)
                    }
                    .buttonStyle(.plain)

                    if showWolGuide {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Настройки (⚙) → Все настройки → Общие → Внешние устройства → Включение ТВ с мобильного → Включить через Wi-Fi (Wake on Wi-Fi / Mobile TV On).\nНа некоторых моделях: Настройки → Подключение → Управление мобильным подключением.",
                                    en: "Settings (⚙) → All Settings → General → External Devices → TV On With Mobile → Turn On via Wi-Fi (Wake on Wi-Fi / Mobile TV On).\nOn some models: Settings → Connection → Mobile Connection Management.",
                                    kk: "Баптаулар (⚙) → Барлық баптаулар → Жалпы → Сыртқы құрылғылар → Мобильді құрылғыдан қосу → Wi-Fi арқылы қосу.\nКейбір үлгілерде: Баптаулар → Қосылу → Мобильді қосылымды басқару.",
                                    ky: "Жөндөөлөр (⚙) → Бардык жөндөөлөр → Жалпы → Тышкы түзмөктөр → Мобилдик түзмөктөн күйгүзүү → Wi-Fi аркылуу күйгүзүү.\nКээ бир моделдерде: Жөндөөлөр → Туташуу → Мобилдик туташууну башкаруу.",
                                    uz: "Sozlamalar (⚙) → Barça sozlamalar → Umumiy → Taşqi qurilmalar → Mobil qurilmadan yoqiş → Wi-Fi orqali yoqiş.\nAyrim modellarda: Sozlamalar → Ulaniş → Mobil ulanişni boşqariş."
                                )
                            )
                            .font(.caption)
                            .foregroundColor(RemoteTheme.onSurfaceVariant)

                            if isConnected {
                                Button {
                                    onOpenTvSettings()
                                } label: {
                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "Открыть настройки ТВ",
                                            en: "Open TV Settings",
                                            kk: "ТД баптауларын ашу",
                                            ky: "ТВ жөндөөлөрүн ачуу",
                                            uz: "TV sozlamalarini oçiş"
                                        )
                                    )
                                    .font(.subheadline.weight(.semibold))
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 9)
                                    .background(RoundedRectangle(cornerRadius: 10, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))
                                    .foregroundColor(RemoteTheme.onSurface)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(12)
                        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.surfaceVariant))
                    }

                    Button {
                        showLanguageSheet = true
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: "globe")
                            Text("\(Strings.languageTitle): \(currentLanguageLabel)")
                                .lineLimit(1)
                        }
                        .frame(maxWidth: .infinity)
                        .frame(height: 44)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))
                        .foregroundColor(RemoteTheme.onSurface)
                    }
                    .buttonStyle(.plain)

                    HStack {
                        Text("\(BrandConfig.appDisplayName) v\(BrandConfig.fullVersionLabel)")
                            .font(.caption)
                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                        Spacer()
                        Button {
                            showPrivacySheet = true
                        } label: {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Конфиденциальность",
                                    en: "Privacy Policy",
                                    kk: "Құпиялылық",
                                    ky: "Купуялуулук",
                                    uz: "Maxfiylik"
                                )
                            )
                            .font(.caption.weight(.semibold))
                            .foregroundColor(RemoteTheme.primary)
                        }
                    }
                }
                .padding(16)
            }
            .background(RemoteTheme.background)
            .navigationTitle(headerTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(
                        AppLocaleManager.tr(ru: "Закрыть", en: "Close", kk: "Жабу", ky: "Жабуу", uz: "Yopiş"),
                        action: onDismiss
                    )
                }
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button(
                        AppLocaleManager.tr(ru: "Готово", en: "Done", kk: "Дайын", ky: "Даяр", uz: "Tayyor")
                    ) {
                        focusedField = nil
                    }
                }
            }
        }
        .preferredColorScheme(.dark)
        .onAppear {
            whatsAppPhone = initialWhatsAppPhone
            if let saved = savedCity?.trimmingCharacters(in: .whitespacesAndNewlines), !saved.isEmpty {
                city = saved
            } else if city.isEmpty {
                city = BrandConfig.defaultSupportCity
            }
        }
        .task(id: currentLanguage) {
            let hasSaved = !(savedCity?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ?? true)
            guard !hasSaved else { return }
            let langTag = AppLocaleManager.effectiveTag(language: currentLanguage)
            if let detected = await NetworkDiagnostics.detectCity(languageTag: langTag),
               !cityEditedByUser {
                city = detected
            }
        }
        .sheet(isPresented: $showLanguageSheet) {
            LanguagePickerSheet(
                currentLanguage: currentLanguage,
                onSelect: onSelectLanguage,
                onDismiss: { showLanguageSheet = false }
            )
        }
        .sheet(isPresented: $showPrivacySheet) {
            PrivacyPolicySheet(onDismiss: { showPrivacySheet = false })
        }
    }
}

private struct PassportRowView: View {
    let label: String
    let value: String

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(.caption2)
                .foregroundColor(RemoteTheme.onSurfaceVariant)
            Text(value)
                .font(.subheadline.weight(.medium))
                .foregroundColor(RemoteTheme.onSurface)
        }
    }
}

private struct PrivacyPolicySheet: View {
    let onDismiss: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 10) {
                    PrivacySectionCard(
                        title: AppLocaleManager.tr(
                            ru: "1. Работа только в локальной сети",
                            en: "1. Local Wi-Fi operation only",
                            kk: "1. Тек жергілікті желіде жұмыс",
                            ky: "1. Жергиликтүү тармакта гана иштөө",
                            uz: "1. Faqat mahalliy tarmoqda işlaş"
                        ),
                        bodyText: AppLocaleManager.tr(
                            ru: "\(BrandConfig.appDisplayName) управляет телевизором напрямую по вашей домашней сети Wi-Fi. У приложения нет своих серверов, и оно не собирает персональные данные.",
                            en: "\(BrandConfig.appDisplayName) controls your TV directly over your home Wi-Fi network. The app has no developer backend servers and does not collect personal data.",
                            kk: "\(BrandConfig.appDisplayName) теледидарды үйіңіздегі Wi-Fi желісі арқылы тікелей басқарады. Қосымшаның өз серверлері жоқ және жеке деректерді жинамайды.",
                            ky: "\(BrandConfig.appDisplayName) сыналгыны үйүңүздөгү Wi-Fi тармагы аркылуу түз башкарат. Колдонмонун өз серверлери жок жана жеке маалыматтарды чогултпайт.",
                            uz: "\(BrandConfig.appDisplayName) televizorni uy Wi-Fi tarmoği orqali töğridan-töğri boşqaradi. Ilovaning öz serverlari yöq va şaxsiy maʼlumotlarni yiğmaydi."
                        )
                    )
                    PrivacySectionCard(
                        title: AppLocaleManager.tr(
                            ru: "2. Хранение данных на устройстве",
                            en: "2. On-device storage only",
                            kk: "2. Құрылғыда сақталатын деректер",
                            ky: "2. Түзмөктө сакталган маалыматтар",
                            uz: "2. Qurilmada saqlanadigan maʼlumotlar"
                        ),
                        bodyText: AppLocaleManager.tr(
                            ru: "На телефоне сохраняются только технические настройки: IP/MAC-адрес телевизора, ключ сопряжения, локальный отпечаток сертификата (TLS), выбранный язык и указанный вами номер WhatsApp сервиса. При удалении приложения все эти данные удаляются.",
                            en: "Only technical settings are stored on your phone: TV IP/MAC address, pairing key, local TLS certificate fingerprint, selected language, and your optional service WhatsApp number. Uninstalling the app deletes all stored data.",
                            kk: "Телефонда тек техникалық баптаулар сақталады: ТД IP/MAC мекенжайы, жұптау кілті, жергілікті TLS сертификат ізі, таңдалған тіл және сервис WhatsApp нөмірі. Қосымшаны өшіргенде барлығы жойылады.",
                            ky: "Телефондо техникалык жөндөөлөр гана сакталат: ТВ IP/MAC дареги, жупташтыруу ачкычы, жергиликтүү TLS сертификат изи, тандалган тил жана сервис WhatsApp номери. Колдонмону өчүргөндө баары өчүрүлөт.",
                            uz: "Telefonda faqat texnik sozlamalar saqlanadi: TV IP/MAC manzili, ulaniş kaliti, mahalliy TLS sertifikat izi, tanlangan til va servis WhatsApp raqami. Ilova öçirilganda barça maʼlumotlar öçib ketadi."
                        )
                    )
                    PrivacySectionCard(
                        title: AppLocaleManager.tr(
                            ru: "3. Разрешения и внешние действия",
                            en: "3. Permissions & user-initiated actions",
                            kk: "3. Рұқсаттар мен сыртқы әрекеттер",
                            ky: "3. Уруксаттар жана тышкы аракеттер",
                            uz: "3. Ruxsatlar va taşqi harakatlar"
                        ),
                        bodyText: AppLocaleManager.tr(
                            ru: "Микрофон используется только при нажатии кнопки голосового поиска через системное распознавание речи. Поиск и очередь YouTube обращаются к сервисам YouTube только при открытии этих функций. Сообщение в WhatsApp формируется и отправляется только по вашему нажатию на указанный вами номер.",
                            en: "The microphone is used only when you tap voice search via iOS speech recognition. YouTube search/queue connects to YouTube only when using those controls. WhatsApp messages are opened only when you tap send to the phone number you entered.",
                            kk: "Микрофон тек дауыспен іздеуді басқанда жүйелік тану арқылы қолданылады. YouTube іздеуі мен кезегі тек сол бөлім ашылғанда қосылады. WhatsApp хабарламасы тек сіз батырманы басқанда енгізілген нөмірге жіберіледі.",
                            ky: "Микрофон үн издөөнү басканда гана системалык таануу аркылуу колдонулат. YouTube издөөсү жана кезеги ошол функция ачылганда гана иштейт. WhatsApp билдирүүсү сиз басканда гана көрсөтүлгөн номерге жөнөтүлөт.",
                            uz: "Mikrofon faqat ovozli qidiruv tugmasi bosilganda tizim nutq tanişi orqali işlatiladi. YouTube qidiruvi va navbati faqat şu bölim oçilganda ulanadi. WhatsApp xabari faqat siz bosganingizda kiritilgan raqamga yuboriladi."
                        )
                    )
                    PrivacySectionCard(
                        title: AppLocaleManager.tr(
                            ru: "4. Без рекламы и трекеров",
                            en: "4. No ads or tracking",
                            kk: "4. Жарнамасыз және трекерлерсіз",
                            ky: "4. Жарнамасыз жана трекерлерсиз",
                            uz: "4. Reklamasiz va trekerlarsiz"
                        ),
                        bodyText: AppLocaleManager.tr(
                            ru: "В приложении отсутствуют рекламные модули, скрытая телеметрия и сторонние аналитические SDK.",
                            en: "The app contains no ad networks, background telemetry, or third-party analytics SDKs.",
                            kk: "Қосымшада жарнама модульдері, жасырын телеметрия және бөгде аналитикалық SDK жоқ.",
                            ky: "Колдонмодо жарнама модулдары, жашыруун телеметрия жана тышкы аналитикалык SDK жок.",
                            uz: "Ilovada reklama modullari, yaşirin telemetriya va uçinçi tomon analitika SDK'lari mavjud emas."
                        )
                    )
                }
                .padding(16)
            }
            .background(RemoteTheme.background)
            .navigationTitle(
                AppLocaleManager.tr(
                    ru: "Политика конфиденциальности",
                    en: "Privacy Policy",
                    kk: "Құпиялылық саясаты",
                    ky: "Купуялуулук саясаты",
                    uz: "Maxfiylik siyosati"
                )
            )
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(
                        AppLocaleManager.tr(ru: "Закрыть", en: "Close", kk: "Жабу", ky: "Жабуу", uz: "Yopiş"),
                        action: onDismiss
                    )
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}

private struct PrivacySectionCard: View {
    let title: String
    let bodyText: String

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .foregroundColor(RemoteTheme.onSurface)
            Text(bodyText)
                .font(.caption)
                .foregroundColor(RemoteTheme.onSurfaceVariant)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(RoundedRectangle(cornerRadius: 14, style: .continuous).fill(RemoteTheme.surfaceVariant))
    }
}
