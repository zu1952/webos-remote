import SwiftUI
import UIKit

struct MyTvSupportSheet: View {
    private struct IssueCategory: Identifiable {
        let id: String
        let labelProvider: () -> String
    }

    private static let issueCategories: [IssueCategory] = [
        IssueCategory(id: "no_sound") {
            AppLocaleManager.tr(
                ru: "Нет звука",
                en: "No sound",
                fr: "Pas de son",
                es: "Sin sonido",
                de: "Kein Ton",
                ar: "لا يوجد صوت",
                zhHant: "無聲音",
                ko: "소리 없음",
                ja: "音が出ない"
            )
        },
        IssueCategory(id: "no_picture") {
            AppLocaleManager.tr(
                ru: "Нет изображения",
                en: "No picture",
                fr: "Pas d'image",
                es: "Sin imagen",
                de: "Kein Bild",
                ar: "لا توجد صورة",
                zhHant: "無畫面",
                ko: "화면 없음",
                ja: "映像が出ない"
            )
        },
        IssueCategory(id: "network") {
            AppLocaleManager.tr(
                ru: "Интернет и Wi-Fi",
                en: "Internet & Wi-Fi",
                fr: "Internet et Wi-Fi",
                es: "Internet y Wi-Fi",
                de: "Internet & WLAN",
                ar: "الإنترنت وWi-Fi",
                zhHant: "網際網路與 Wi-Fi",
                ko: "인터넷 및 Wi-Fi",
                ja: "インターネットと Wi-Fi"
            )
        },
        IssueCategory(id: "apps") {
            AppLocaleManager.tr(
                ru: "Приложения (YouTube и др.)",
                en: "Apps (YouTube, etc.)",
                fr: "Applications (YouTube, etc.)",
                es: "Apps (YouTube, etc.)",
                de: "Apps (YouTube usw.)",
                ar: "التطبيقات (YouTube وغيرها)",
                zhHant: "應用程式（YouTube 等）",
                ko: "앱 (YouTube 등)",
                ja: "アプリ（YouTube など）"
            )
        },
        IssueCategory(id: "remote") {
            AppLocaleManager.tr(
                ru: "Пульт",
                en: "Remote",
                fr: "Télécommande",
                es: "Control",
                de: "Fernbedienung",
                ar: "الريموت",
                zhHant: "遙控器",
                ko: "리모컨",
                ja: "リモコン"
            )
        },
        IssueCategory(id: "warranty") {
            AppLocaleManager.tr(
                ru: "Гарантия",
                en: "Warranty",
                fr: "Garantie",
                es: "Garantía",
                de: "Garantie",
                ar: "الضمان",
                zhHant: "保固",
                ko: "보증",
                ja: "保証"
            )
        }
    ]

    let device: TvDevice?
    var tvState: TvState? = nil
    let isConnected: Bool
    let diagnosticsReport: NetworkDiagnosticsReport?
    let currentLanguage: AppLanguage
    let initialWhatsAppPhone: String
    var savedCity: String? = nil
    var entitlement: EntitlementState = EntitlementState()
    var keepScreenAwake: Bool = false
    var onToggleKeepScreenAwake: (Bool) -> Void = { _ in }
    var onOpenPaywall: (Bool) -> Void = { _ in }
    var onPurchasePlan: (BillingPlan) -> Void = { _ in }
    var onRestorePurchases: () -> Void = {}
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
        case .en: return Strings.languageEnglish
        case .ru: return Strings.languageRussian
        case .fr: return Strings.languageFrench
        case .es: return Strings.languageSpanish
        case .de: return Strings.languageGerman
        case .ar: return Strings.languageArabic
        case .zhHant: return Strings.languageChineseTraditional
        case .ko: return Strings.languageKorean
        case .ja: return Strings.languageJapanese
        }
    }

    private var headerTitle: String {
        if BrandConfig.isBrandedOem {
            return AppLocaleManager.tr(
                ru: "Мой \(BrandConfig.brandName) • Сервис",
                en: "My \(BrandConfig.brandName) • Service",
                fr: "Mon \(BrandConfig.brandName) • Service",
                es: "Mi \(BrandConfig.brandName) • Servicio",
                de: "Mein \(BrandConfig.brandName) • Service",
                ar: "\(BrandConfig.brandName) الخاص بي • الخدمة",
                zhHant: "我的 \(BrandConfig.brandName) • 服務",
                ko: "내 \(BrandConfig.brandName) • 서비스",
                ja: "マイ \(BrandConfig.brandName) • サービス"
            )
        }
        return AppLocaleManager.tr(
            ru: "Паспорт и сервис ТВ",
            en: "TV Passport & Service",
            fr: "Fiche et service TV",
            es: "Ficha y servicio del TV",
            de: "TV-Infos & Service",
            ar: "بطاقة التلفاز والخدمة",
            zhHant: "電視資訊與服務",
            ko: "TV 정보 및 서비스",
            ja: "テレビ情報とサービス"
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
                                    fr: "Fiche du téléviseur",
                                    es: "Ficha del televisor",
                                    de: "TV-Geräteinformationen",
                                    ar: "بطاقة التلفاز",
                                    zhHant: "電視資訊",
                                    ko: "TV 정보",
                                    ja: "テレビ情報"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                            Spacer()
                            if entitlement.showProBadges { ProBadge() }
                        }

                        if !entitlement.hasProAccess {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Автоматическое получение модели и серийного номера доступно в версии Pro.",
                                    en: "Automatic model and serial number lookup is available in Pro.",
                                    fr: "La lecture automatique du modèle et du numéro de série est disponible dans Pro.",
                                    es: "La lectura automática del modelo y número de serie está disponible en Pro.",
                                    de: "Das automatische Auslesen von Modell und Seriennummer ist in Pro verfügbar.",
                                    ar: "تتوفر القراءة التلقائية للطراز والرقم التسلسلي في إصدار Pro.",
                                    zhHant: "自動讀取型號與序號功能僅限 Pro 版本。",
                                    ko: "모델 및 일련번호 자동 조회는 Pro에서 사용할 수 있습니다.",
                                    ja: "モデル・シリアル番号の自動取得は Pro 版で利用できます。"
                                )
                            )
                            .font(.caption)
                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                        } else if let device {
                            PassportRowView(
                                label: AppLocaleManager.tr(
                                    ru: "Бренд / Модель",
                                    en: "Brand / Model",
                                    fr: "Marque / Modèle",
                                    es: "Marca / Modelo",
                                    de: "Marke / Modell",
                                    ar: "العلامة / الطراز",
                                    zhHant: "品牌 / 型號",
                                    ko: "브랜드 / 모델",
                                    ja: "ブランド / モデル"
                                ),
                                value: "\(brandLabel) \(device.modelName)".trimmingCharacters(in: .whitespacesAndNewlines)
                            )

                            let serial = device.serialNumber?.trimmingCharacters(in: .whitespacesAndNewlines)
                            let validSerial = (serial?.isEmpty == false) ? serial : nil
                            HStack {
                                PassportRowView(
                                    label: AppLocaleManager.tr(
                                        ru: "Серийный номер",
                                        en: "Serial Number",
                                        fr: "Numéro de série",
                                        es: "Número de serie",
                                        de: "Seriennummer",
                                        ar: "الرقم التسلسلي",
                                        zhHant: "序號",
                                        ko: "일련번호",
                                        ja: "シリアル番号"
                                    ),
                                    value: validSerial ?? AppLocaleManager.tr(
                                        ru: "Считывается при подключении",
                                        en: "Read after TV connects",
                                        fr: "Lu après connexion de la TV",
                                        es: "Se lee al conectar el TV",
                                        de: "Wird nach Verbindung gelesen",
                                        ar: "يُقرأ بعد اتصال التلفاز",
                                        zhHant: "連線至電視後讀取",
                                        ko: "TV 연결 후 읽힘",
                                        ja: "テレビ接続後に取得"
                                    )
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
                                    label: AppLocaleManager.tr(
                                        ru: "Тюнер",
                                        en: "Tuner",
                                        fr: "Tuner",
                                        es: "Sintonizador",
                                        de: "Tuner",
                                        ar: "الموالف",
                                        zhHant: "調諧器",
                                        ko: "튜너",
                                        ja: "チューナー"
                                    ),
                                    value: rec
                                )
                            }
                        } else {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Подключитесь к телевизору, чтобы автоматически считать модель и серийный номер.",
                                    en: "Connect to your TV to automatically read its model and serial number.",
                                    fr: "Connectez-vous à votre TV pour lire automatiquement son modèle et numéro de série.",
                                    es: "Conéctate a tu TV para leer automáticamente el modelo y número de serie.",
                                    de: "Verbinde dich mit dem TV, um Modell und Seriennummer automatisch auszulesen.",
                                    ar: "اتصل بالتلفاز لقراءة الطراز والرقم التسلسلي تلقائياً.",
                                    zhHant: "連線至電視以自動讀取型號與序號。",
                                    ko: "TV에 연결하면 모델과 일련번호를 자동으로 읽습니다.",
                                    ja: "テレビに接続するとモデルとシリアル番号を自動取得します。"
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
                            let audioLabel = AppLocaleManager.tr(
                                ru: "Звук",
                                en: "Audio",
                                fr: "Audio",
                                es: "Audio",
                                de: "Audio",
                                ar: "الصوت",
                                zhHant: "音訊",
                                ko: "오디오",
                                ja: "音声"
                            )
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

                    if entitlement.hasProAccess {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(
                            AppLocaleManager.tr(
                                ru: "Номер WhatsApp сервиса",
                                en: "Service WhatsApp number",
                                fr: "Numéro WhatsApp du service",
                                es: "Número de WhatsApp del servicio",
                                de: "WhatsApp-Nummer des Service",
                                ar: "رقم واتساب الخدمة",
                                zhHant: "客服 WhatsApp 號碼",
                                ko: "서비스 WhatsApp 번호",
                                ja: "サポート WhatsApp 番号"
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
                                fr: "Ville",
                                es: "Ciudad",
                                de: "Stadt",
                                ar: "المدينة",
                                zhHant: "城市",
                                ko: "도시",
                                ja: "都市"
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        TextField(
                            AppLocaleManager.tr(
                                ru: "Введите город",
                                en: "Enter city",
                                fr: "Entrez la ville",
                                es: "Ingresa la ciudad",
                                de: "Stadt eingeben",
                                ar: "أدخل المدينة",
                                zhHant: "輸入城市",
                                ko: "도시 입력",
                                ja: "都市を入力"
                            ),
                            text: $city
                        )
                        .focused($focusedField, equals: .city)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.surfaceVariant))
                        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))

                        Text(
                            AppLocaleManager.tr(
                                ru: "Тема обращения (необязательно)",
                                en: "Issue topic (optional)",
                                fr: "Sujet (facultatif)",
                                es: "Tema (opcional)",
                                de: "Thema (optional)",
                                ar: "موضوع المشكلة (اختياري)",
                                zhHant: "問題主題（選填）",
                                ko: "문의 주제 (선택 사항)",
                                ja: "お問い合わせ内容（任意）"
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
                                fr: "Description du problème",
                                es: "Descripción del problema",
                                de: "Problembeschreibung",
                                ar: "وصف المشكلة",
                                zhHant: "問題描述",
                                ko: "문제 설명",
                                ja: "問題の説明"
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        TextField(
                            AppLocaleManager.tr(
                                ru: "Опишите, что случилось (необязательно)",
                                en: "Describe the issue (optional)",
                                fr: "Décrivez le problème (facultatif)",
                                es: "Describe el problema (opcional)",
                                de: "Problem beschreiben (optional)",
                                ar: "اشرح المشكلة (اختياري)",
                                zhHant: "描述發生的問題（選填）",
                                ko: "문제를 설명해 주세요 (선택 사항)",
                                ja: "発生した問題を記入してください（任意）"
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
                                        fr: "Envoyer via WhatsApp",
                                        es: "Enviar por WhatsApp",
                                        de: "Per WhatsApp senden",
                                        ar: "إرسال عبر WhatsApp",
                                        zhHant: "透過 WhatsApp 傳送",
                                        ko: "WhatsApp으로 보내기",
                                        ja: "WhatsApp で送信"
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
                                            fr: "Garantie et site web",
                                            es: "Garantía y sitio web",
                                            de: "Garantie & Website",
                                            ar: "الضمان والموقع الإلكتروني",
                                            zhHant: "保固與網站",
                                            ko: "보증 및 웹사이트",
                                            ja: "保証と公式サイト"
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
                    }

                    // Display (Pro) — note: background keep-alive is Android-only
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Экран", en: "Display", fr: "Écran", es: "Pantalla",
                                    de: "Display", ar: "الشاشة", zhHant: "螢幕", ko: "화면", ja: "画面"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                            Spacer()
                            if entitlement.showProBadges { ProBadge() }
                        }
                        Toggle(
                            AppLocaleManager.tr(
                                ru: "Не гасить экран", en: "Keep screen awake",
                                fr: "Garder l'écran allumé", es: "Mantener pantalla encendida",
                                de: "Bildschirm wach halten", ar: "إبقاء الشاشة مضاءة",
                                zhHant: "保持螢幕常亮", ko: "화면 꺼짐 방지", ja: "画面を常にオン"
                            ),
                            isOn: Binding(
                                get: { keepScreenAwake && entitlement.hasProAccess },
                                set: { onToggleKeepScreenAwake($0) }
                            )
                        )
                        .font(.subheadline)
                        .foregroundColor(RemoteTheme.onSurface)
                    }
                    .padding(14)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(RemoteTheme.surfaceVariant))

                    if !entitlement.hasProAccess {
                        Button {
                            onOpenPaywall(false)
                        } label: {
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Перейти в PRO",
                                    en: "Upgrade to PRO",
                                    fr: "Passer à PRO",
                                    es: "Pasar a PRO",
                                    de: "Auf PRO upgraden",
                                    ar: "الترقية إلى PRO",
                                    zhHant: "升級至 PRO",
                                    ko: "PRO로 업그레이드",
                                    ja: "PRO にアップグレード"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.primary))
                            .foregroundColor(RemoteTheme.onPrimary)
                        }
                        .buttonStyle(.plain)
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
                                    fr: "Allumer la TV depuis le téléphone (WoL)",
                                    es: "Encender el TV desde el teléfono (WoL)",
                                    de: "TV vom Smartphone einschalten (WoL)",
                                    ar: "تشغيل التلفاز من الهاتف (WoL)",
                                    zhHant: "如何從手機開啟電視 (WoL)",
                                    ko: "휴대폰으로 TV 켜기 (WoL)",
                                    ja: "スマホからテレビを起動する方法 (WoL)"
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
                                    fr: "Paramètres (⚙) → Tous les paramètres → Général → Appareils externes → Allumage TV via mobile → Activer via Wi-Fi (Wake on Wi-Fi / Mobile TV On).\nSur certains modèles : Paramètres → Connexion → Gestion de la connexion mobile.",
                                    es: "Ajustes (⚙) → Todos los ajustes → General → Dispositivos externos → Encender TV con móvil → Activar mediante Wi-Fi (Wake on Wi-Fi / Mobile TV On).\nEn algunos modelos: Ajustes → Conexión → Gestión de conexión móvil.",
                                    de: "Einstellungen (⚙) → Alle Einstellungen → Allgemein → Externe Geräte → TV über Mobilgerät einschalten → Über WLAN einschalten (Wake on Wi-Fi / Mobile TV On).\nBei manchen Modellen: Einstellungen → Verbindung → Verwaltung mobiler Verbindungen.",
                                    ar: "الإعدادات (⚙) ← جميع الإعدادات ← عام ← الأجهزة الخارجية ← تشغيل التلفاز عبر الهاتف ← التشغيل عبر Wi-Fi (Wake on Wi-Fi / Mobile TV On).\nفي بعض الطرازات: الإعدادات ← الاتصال ← إدارة اتصال الهاتف.",
                                    zhHant: "設定 (⚙) → 所有設定 → 一般 → 外部裝置 → 以行動裝置開啟電視 → 透過 Wi-Fi 開啟 (Wake on Wi-Fi / Mobile TV On)。\n部分機型：設定 → 連線 → 行動連線管理。",
                                    ko: "설정 (⚙) → 전체 설정 → 일반 → 외부 기기 → 모바일로 TV 켜기 → Wi-Fi로 켜기 (Wake on Wi-Fi / Mobile TV On).\n일부 모델: 설정 → 연결 → 모바일 연결 관리.",
                                    ja: "設定 (⚙) → すべての設定 → 一般 → 外部機器 → モバイルでTVを起動 → Wi-Fi経由でオン (Wake on Wi-Fi / Mobile TV On)。\n一部モデル：設定 → 接続 → モバイル接続管理。"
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
                                            fr: "Ouvrir les paramètres TV",
                                            es: "Abrir ajustes del TV",
                                            de: "TV-Einstellungen öffnen",
                                            ar: "فتح إعدادات التلفاز",
                                            zhHant: "開啟電視設定",
                                            ko: "TV 설정 열기",
                                            ja: "テレビ設定を開く"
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

                    // Subscription Management (shown only for active Trial or recurring subscription)
                    if entitlement.tier == .trial || entitlement.isPaidSubscription {
                        VStack(alignment: .leading, spacing: 8) {
                            let tierLabel: String = {
                                switch entitlement.tier {
                                case .trial:
                                    return AppLocaleManager.tr(
                                        ru: "Pro Trial (\(entitlement.trialDaysRemaining) дн.)",
                                        en: "Pro Trial (\(entitlement.trialDaysRemaining)d left)",
                                        fr: "Essai Pro (\(entitlement.trialDaysRemaining) j)",
                                        es: "Prueba Pro (\(entitlement.trialDaysRemaining) d)",
                                        de: "Pro-Test (\(entitlement.trialDaysRemaining) T.)",
                                        ar: "تجربة Pro (\(entitlement.trialDaysRemaining) ي)",
                                        zhHant: "Pro 試用（\(entitlement.trialDaysRemaining) 天）",
                                        ko: "Pro 체험 (\(entitlement.trialDaysRemaining)일)",
                                        ja: "Pro トライアル（残り\(entitlement.trialDaysRemaining)日）"
                                    )
                                case .free: return "Free"
                                case .proMonthly: return "Pro Monthly"
                                case .proYearly: return "Pro Yearly"
                                case .proLifetime: return "Pro Lifetime"
                                }
                            }()
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Подписка: \(tierLabel)", en: "Subscription: \(tierLabel)",
                                    fr: "Abonnement : \(tierLabel)", es: "Suscripción: \(tierLabel)",
                                    de: "Abo: \(tierLabel)", ar: "الاشتراك: \(tierLabel)",
                                    zhHant: "訂閱狀態：\(tierLabel)", ko: "구독: \(tierLabel)",
                                    ja: "サブスクリプション：\(tierLabel)"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)

                            if entitlement.tier == .trial {
                                Button(
                                    AppLocaleManager.tr(
                                        ru: "Перейти на годовой тариф", en: "Switch to Yearly Plan",
                                        fr: "Passer au forfait annuel", es: "Cambiar al plan anual",
                                        de: "Zum Jahrestarif wechseln", ar: "التبديل إلى الخطة السنوية",
                                        zhHant: "改為年費方案", ko: "연간 요금제로 전환", ja: "年額プランに変更"
                                    )
                                ) { onPurchasePlan(.yearly) }
                                .buttonStyle(.bordered)
                                .frame(maxWidth: .infinity)
                            }

                            Button(
                                AppLocaleManager.tr(
                                    ru: "Купить навечно", en: "Buy Lifetime",
                                    fr: "Acheter à vie", es: "Comprar de por vida",
                                    de: "Dauerhaft kaufen", ar: "شراء مدى الحياة",
                                    zhHant: "購買終身版", ko: "평생 이용권 구매", ja: "買い切りで購入"
                                )
                            ) { onPurchasePlan(.lifetime) }
                            .buttonStyle(.bordered)
                            .frame(maxWidth: .infinity)

                            Button(
                                AppLocaleManager.tr(
                                    ru: "Управлять подпиской / Отменить", en: "Manage / Cancel Subscription",
                                    fr: "Gérer / Annuler l'abonnement", es: "Gestionar / Cancelar suscripción",
                                    de: "Abo verwalten / kündigen", ar: "إدارة / إلغاء الاشتراك",
                                    zhHant: "管理 / 取消訂閱", ko: "구독 관리 / 해지", ja: "サブスクリプション管理 / 解約"
                                )
                            ) { openURL(MonetizationConfig.appStoreSubscriptionsUrl) }
                            .font(.caption.weight(.semibold))
                            .frame(maxWidth: .infinity)
                        }
                        .padding(14)
                        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(RemoteTheme.surfaceVariant))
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
                                    fr: "Confidentialité",
                                    es: "Privacidad",
                                    de: "Datenschutz",
                                    ar: "سياسة الخصوصية",
                                    zhHant: "隱私權政策",
                                    ko: "개인정보 보호",
                                    ja: "プライバシー"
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
                        AppLocaleManager.tr(
                            ru: "Закрыть",
                            en: "Close",
                            fr: "Жабу",
                            es: "Жабуу",
                            de: "Yopiş",
                            ar: "Close",
                            zhHant: "Close",
                            ko: "Close",
                            ja: "Close"
                        ),
                        action: onDismiss
                    )
                }
                ToolbarItemGroup(placement: .keyboard) {
                    Spacer()
                    Button(
                        AppLocaleManager.tr(
                            ru: "Готово",
                            en: "Done",
                            fr: "Terminé",
                            es: "Listo",
                            de: "Fertig",
                            ar: "تم",
                            zhHant: "完成",
                            ko: "완료",
                            ja: "完了"
                        )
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
                            fr: "1. Fonctionnement sur réseau local uniquement",
                            es: "1. Solo funciona en red Wi-Fi local",
                            de: "1. Nur lokaler WLAN-Betrieb",
                            ar: "1. يعمل على الشبكة المحلية فقط",
                            zhHant: "1. 僅在區域 Wi-Fi 網路運作",
                            ko: "1. 로컬 Wi-Fi 네트워크에서만 작동",
                            ja: "1. ローカル Wi-Fi ネットワークのみで動作"
                        ),
                        bodyText: AppLocaleManager.tr(
                            ru: "\(BrandConfig.appDisplayName) управляет телевизором напрямую по вашей домашней сети Wi-Fi. У приложения нет своих серверов, и оно не собирает персональные данные.",
                            en: "\(BrandConfig.appDisplayName) controls your TV directly over your home Wi-Fi network. The app has no developer backend servers and does not collect personal data.",
                            fr: "\(BrandConfig.appDisplayName) contrôle votre TV directement via votre Wi-Fi domestique. L'application n'a aucun serveur et ne collecte aucune donnée personnelle.",
                            es: "\(BrandConfig.appDisplayName) controla tu TV directamente por tu red Wi-Fi doméstica. La app no tiene servidores propios ni recopila datos personales.",
                            de: "\(BrandConfig.appDisplayName) steuert deinen TV direkt über dein Heim-WLAN. Die App hat keine eigenen Server und erfasst keine personenbezogenen Daten.",
                            ar: "يتحكم \(BrandConfig.appDisplayName) في تلفازك مباشرة عبر شبكة Wi-Fi المنزلية. لا يملك التطبيق خوادم ولا يجمع بيانات شخصية.",
                            zhHant: "\(BrandConfig.appDisplayName) 透過您的家用 Wi-Fi 網路直接控制電視。本應用程式沒有伺服器，也不收集個人資料。",
                            ko: "\(BrandConfig.appDisplayName)은(는) 가정용 Wi-Fi를 통해 TV를 직접 제어합니다. 개발자 서버가 없으며 개인 데이터를 수집하지 않습니다.",
                            ja: "\(BrandConfig.appDisplayName) はご家庭の Wi-Fi 経由でテレビを直接操作します。独自サーバーはなく、個人データは収集しません。"
                        )
                    )
                    PrivacySectionCard(
                        title: AppLocaleManager.tr(
                            ru: "2. Хранение данных на устройстве",
                            en: "2. On-device storage only",
                            fr: "2. Stockage sur l'appareil uniquement",
                            es: "2. Almacenamiento solo en el dispositivo",
                            de: "2. Speicherung nur auf dem Gerät",
                            ar: "2. التخزين على الجهاز فقط",
                            zhHant: "2. 僅儲存於裝置上",
                            ko: "2. 기기에만 저장",
                            ja: "2. 端末内のみに保存"
                        ),
                        bodyText: AppLocaleManager.tr(
                            ru: "На телефоне сохраняются только технические настройки: IP/MAC-адрес телевизора, ключ сопряжения, локальный отпечаток сертификата (TLS), выбранный язык и указанный вами номер WhatsApp сервиса. При удалении приложения все эти данные удаляются.",
                            en: "Only technical settings are stored on your phone: TV IP/MAC address, pairing key, local TLS certificate fingerprint, selected language, and your optional service WhatsApp number. Uninstalling the app deletes all stored data.",
                            fr: "Seuls des réglages techniques sont enregistrés : IP/MAC de la TV, clé d'association, empreinte TLS locale, langue choisie et numéro WhatsApp du service. Tout est supprimé à la désinstallation.",
                            es: "Solo se guardan ajustes técnicos: IP/MAC del TV, clave de vinculación, huella TLS local, idioma y número de WhatsApp opcional. Al desinstalar la app se elimina todo.",
                            de: "Nur technische Einstellungen werden gespeichert: TV-IP/MAC, Kopplungsschlüssel, lokaler TLS-Fingerabdruck, Sprache und optionale WhatsApp-Nummer. Beim Deinstallieren wird alles gelöscht.",
                            ar: "تُحفظ الإعدادات التقنية فقط: عنوان IP/MAC للتلفاز، مفتاح الاقتران، بصمة شهادة TLS المحلية، اللغة المختارة ورقم واتساب الخدمة. تُحذف جميع البيانات عند إلغاء التثبيت.",
                            zhHant: "手機僅儲存技術設定：電視 IP/MAC 位址、配對金鑰、本機 TLS 憑證指紋、選擇的語言與客服 WhatsApp 號碼。解除安裝即可刪除所有資料。",
                            ko: "휴대폰에는 기술 설정만 저장됩니다: TV IP/MAC 주소, 페어링 키, 로컬 TLS 인증서 지문, 선택 언어 및 서비스 WhatsApp 번호. 앱을 삭제하면 모든 데이터가 지워집니다.",
                            ja: "端末には技術設定のみ保存されます：テレビの IP/MAC アドレス、ペアリングキー、ローカル TLS 証明書フィンガープリント、言語、任意の WhatsApp 番号。アプリ削除で全て消去されます。"
                        )
                    )
                    PrivacySectionCard(
                        title: AppLocaleManager.tr(
                            ru: "3. Разрешения и внешние действия",
                            en: "3. Permissions & user-initiated actions",
                            fr: "3. Autorisations et actions utilisateur",
                            es: "3. Permisos y acciones del usuario",
                            de: "3. Berechtigungen & Nutzeraktionen",
                            ar: "3. الأذونات والإجراءات الخارجية",
                            zhHant: "3. 權限與使用者主動操作",
                            ko: "3. 권한 및 사용자 요청 작업",
                            ja: "3. 権限とユーザー操作"
                        ),
                        bodyText: AppLocaleManager.tr(
                            ru: "Микрофон используется только при нажатии кнопки голосового поиска через системное распознавание речи. Поиск и очередь YouTube обращаются к сервисам YouTube только при открытии этих функций. Сообщение в WhatsApp формируется и отправляется только по вашему нажатию на указанный вами номер.",
                            en: "The microphone is used only when you tap voice search via iOS speech recognition. YouTube search/queue connects to YouTube only when using those controls. WhatsApp messages are opened only when you tap send to the phone number you entered.",
                            fr: "Le micro est utilisé uniquement lors de la recherche vocale. YouTube n'est contacté que lorsque vous utilisez la recherche ou la file. Les messages WhatsApp ne s'ouvrent que lorsque vous appuyez sur envoyer.",
                            es: "El micrófono solo se usa al tocar búsqueda por voz. YouTube solo se conecta al usar búsqueda o cola. Los mensajes de WhatsApp solo se abren al pulsar enviar.",
                            de: "Das Mikrofon wird nur bei Sprachsuche genutzt. YouTube wird nur bei Suche/Warteschlange kontaktiert. WhatsApp-Nachrichten werden nur auf deinen Tipp geöffnet.",
                            ar: "يُستخدم الميكروفون فقط عند الضغط على البحث الصوتي. يتصل بحث/قائمة YouTube فقط عند فتح تلك الميزات. لا تُفتح رسائل WhatsApp إلا عند الضغط على الإرسال.",
                            zhHant: "麥克風僅在點擊語音搜尋時使用。YouTube 搜尋與佇列僅在使用該功能時連線。WhatsApp 訊息僅在您點擊傳送時開啟。",
                            ko: "마이크는 음성 검색을 탭할 때만 사용됩니다. YouTube 검색/대기열은 해당 기능을 열 때만 연결됩니다. WhatsApp 메시지는 전송을 탭할 때만 열립니다.",
                            ja: "マイクは音声検索をタップした時のみ使用します。YouTube 検索・キューはその機能を開く時のみ接続します。WhatsApp メッセージは送信をタップした時のみ開きます。"
                        )
                    )
                    PrivacySectionCard(
                        title: AppLocaleManager.tr(
                            ru: "4. Без рекламы и трекеров",
                            en: "4. No ads or tracking",
                            fr: "4. Sans publicité ni suivi",
                            es: "4. Sin anuncios ni rastreadores",
                            de: "4. Keine Werbung oder Tracker",
                            ar: "4. بدون إعلانات أو تتبع",
                            zhHant: "4. 無廣告與追蹤器",
                            ko: "4. 광고 및 추적 없음",
                            ja: "4. 広告・トラッキングなし"
                        ),
                        bodyText: AppLocaleManager.tr(
                            ru: "В приложении отсутствуют рекламные модули, скрытая телеметрия и сторонние аналитические SDK.",
                            en: "The app contains no ad networks, background telemetry, or third-party analytics SDKs.",
                            fr: "L'application ne contient aucune publicité, télémétrie cachée ni SDK d'analyse tiers.",
                            es: "La aplicación no contiene redes publicitarias, telemetría oculta ni SDK de análisis de terceros.",
                            de: "Die App enthält keine Werbenetzwerke, Hintergrund-Telemetrie oder Analyse-SDKs von Drittanbietern.",
                            ar: "لا يحتوي التطبيق على أي إعلانات أو تتبع بالخلفية أو حزم تحليلات خارجية.",
                            zhHant: "本應用程式不含任何廣告聯播網、背景遙測或第三方分析 SDK。",
                            ko: "앱에는 광고 네트워크, 백그라운드 텔레메트리 또는 타사 분석 SDK가 없습니다.",
                            ja: "本アプリに広告ネットワーク、バックグラウンド計測、サードパーティ分析 SDK は含まれていません。"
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
                    fr: "Politique de confidentialité",
                    es: "Política de privacidad",
                    de: "Datenschutzerklärung",
                    ar: "سياسة الخصوصية",
                    zhHant: "隱私權政策",
                    ko: "개인정보 처리방침",
                    ja: "プライバシーポリシー"
                )
            )
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(
                        AppLocaleManager.tr(
                            ru: "Закрыть",
                            en: "Close",
                            fr: "Жабу",
                            es: "Жабуу",
                            de: "Yopiş",
                            ar: "Close",
                            zhHant: "Close",
                            ko: "Close",
                            ja: "Close"
                        ),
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
