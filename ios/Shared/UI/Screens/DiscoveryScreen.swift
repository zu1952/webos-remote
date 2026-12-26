import SwiftUI

struct DiscoveryScreen: View {
    @ObservedObject var vm: MainViewModel
    @Environment(\.openURL) private var openURL

    @State private var showAddDialog = false
    @State private var showLanguageDialog = false
    @State private var renameTargetDevice: TvDevice? = nil
    @State private var renameDraft = ""
    @State private var searchTriggeredForNewTv = false

    private var onlineKeys: Set<String> {
        Set(vm.discoveredDevices.map { "\($0.platform.rawValue)_\($0.ip)" })
    }

    private var savedKeys: Set<String> {
        Set(vm.savedDevices.map { "\($0.platform.rawValue)_\($0.ip)" })
    }

    private var newDiscovered: [TvDevice] {
        vm.discoveredDevices.filter { !savedKeys.contains("\($0.platform.rawValue)_\($0.ip)") }
    }

    private var showEmptyHint: Bool {
        vm.savedDevices.isEmpty && newDiscovered.isEmpty
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                headerBar

                if vm.entitlement.tier == .trial {
                    TrialTopBanner(daysRemaining: vm.entitlement.trialDaysRemaining) {
                        vm.openPaywall(showAllPlans: true)
                    }
                }

                ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    if vm.tvState.status == .connecting ||
                        vm.tvState.status == .pairingRequired ||
                        vm.tvState.status == .error {
                        statusBannerCard
                    }

                    if showEmptyHint {
                        emptyHintCard
                    }

                    if let scanMsg = vm.scanMessage, !scanMsg.isEmpty {
                        Text(scanMsg)
                            .font(.caption)
                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                    }

                    if !vm.detectedGoogleTvNames.isEmpty {
                        googleTvWarningCard
                    }

                    if !vm.savedDevices.isEmpty {
                        Text(Strings.discoveryMyDevices)
                            .font(.headline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)

                        ForEach(vm.savedDevices) { device in
                            DeviceCardView(
                                device: device,
                                isOnline: onlineKeys.contains("\(device.platform.rawValue)_\(device.ip)"),
                                isSaved: true,
                                isPairing: vm.isPairingInProgress(for: device),
                                showProBadges: vm.entitlement.showProBadges,
                                onConnect: { vm.connect(device) },
                                onWake: { vm.wakeDevice(device) },
                                onRename: {
                                    if vm.entitlement.hasProAccess {
                                        renameDraft = device.name
                                        renameTargetDevice = device
                                    } else {
                                        vm.openPaywall(showAllPlans: false)
                                    }
                                },
                                onDelete: { vm.removeSavedDevice(deviceId: device.id) }
                            )
                        }

                        Button {
                            searchTriggeredForNewTv = true
                            vm.scanDevices()
                        } label: {
                            HStack(spacing: 12) {
                                if vm.isScanning {
                                    ProgressView()
                                        .controlSize(.small)
                                } else {
                                    Image(systemName: "magnifyingglass")
                                        .font(.system(size: 18, weight: .semibold))
                                        .foregroundColor(RemoteTheme.primary)
                                }
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(
                                        vm.isScanning
                                            ? Strings.discoverySearching
                                            : AppLocaleManager.tr(
                                                ru: "Поиск нового ТВ",
                                                en: "Search for a new TV",
                                                fr: "Rechercher une nouvelle TV",
                                                es: "Buscar nuevo TV",
                                                de: "Neuen TV suchen",
                                                ar: "البحث عن تلفاز جديد",
                                                zhHant: "搜尋新電視",
                                                ko: "새 TV 검색",
                                                ja: "新しいテレビを検索"
                                            )
                                    )
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(RemoteTheme.onSurface)

                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "Найти ещё один телевизор в сети Wi-Fi",
                                            en: "Find another TV on your Wi-Fi network",
                                            fr: "Trouver une autre TV sur votre réseau Wi-Fi",
                                            es: "Encuentra otro TV en tu red Wi-Fi",
                                            de: "Einen weiteren TV im WLAN finden",
                                            ar: "اعثر على تلفاز آخر على شبكة Wi-Fi",
                                            zhHant: "在 Wi-Fi 網路上尋找另一台電視",
                                            ko: "Wi-Fi 네트워크에서 다른 TV 찾기",
                                            ja: "Wi-Fi 上で別のテレビを探す"
                                        )
                                    )
                                    .font(.caption)
                                    .foregroundColor(RemoteTheme.onSurfaceVariant)
                                }
                                Spacer()
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 14)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .fill(RemoteTheme.surfaceVariant)
                            )
                        }
                        .buttonStyle(.plain)
                        .disabled(vm.isScanning)

                        if searchTriggeredForNewTv && !vm.isScanning && newDiscovered.isEmpty {
                            emptyHintCard
                        }
                    }

                    if !newDiscovered.isEmpty {
                        Text(Strings.discoveryFoundNetwork)
                            .font(.headline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)

                        ForEach(newDiscovered) { device in
                            DeviceCardView(
                                device: device,
                                isOnline: true,
                                isSaved: false,
                                isPairing: vm.isPairingInProgress(for: device),
                                showProBadges: false,
                                onConnect: { vm.connect(device) },
                                onWake: nil,
                                onRename: nil,
                                onDelete: nil
                            )
                        }
                    }

                    if !vm.wolGuideDismissed {
                        wolSetupGuideCard
                    }

                    networkDiagnosticsCard

                    Spacer().frame(height: 16)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                }

                if vm.entitlement.showAds {
                    AdBannerView()
                }
            }
            .background(RemoteTheme.background)
            .toolbar(.hidden, for: .navigationBar)
        }
        .sheet(isPresented: $showAddDialog) {
            AddTvSheet(
                onDismiss: { showAddDialog = false },
                onConfirm: { ip, name, mac in
                    showAddDialog = false
                    vm.addAndConnectByIp(ip: ip, name: name, mac: mac)
                }
            )
        }
        .sheet(isPresented: $showLanguageDialog) {
            LanguagePickerSheet(
                currentLanguage: vm.appLanguage,
                onSelect: { vm.setAppLanguage($0) },
                onDismiss: { showLanguageDialog = false }
            )
        }
        .alert(
            AppLocaleManager.tr(
                ru: "Переименовать ТВ",
                en: "Rename TV",
                fr: "Renommer la TV",
                es: "Renombrar TV",
                de: "TV umbenennen",
                ar: "إعادة تسمية التلفاز",
                zhHant: "重新命名電視",
                ko: "TV 이름 변경",
                ja: "テレビの名前を変更"
            ),
            isPresented: Binding(
                get: { renameTargetDevice != nil },
                set: { if !$0 { renameTargetDevice = nil } }
            )
        ) {
            TextField(
                AppLocaleManager.tr(
                    ru: "Название",
                    en: "Name",
                    fr: "Nom",
                    es: "Nombre",
                    de: "Name",
                    ar: "الاسم",
                    zhHant: "名稱",
                    ko: "이름",
                    ja: "名前"
                ),
                text: $renameDraft
            )
            Button(Strings.actionCancel, role: .cancel) {
                renameTargetDevice = nil
            }
            Button(
                AppLocaleManager.tr(
                    ru: "Сохранить",
                    en: "Save",
                    fr: "Enregistrer",
                    es: "Guardar",
                    de: "Speichern",
                    ar: "حفظ",
                    zhHant: "儲存",
                    ko: "저장",
                    ja: "保存"
                )
            ) {
                let trimmed = renameDraft.trimmingCharacters(in: .whitespacesAndNewlines)
                if let target = renameTargetDevice, !trimmed.isEmpty {
                    vm.renameSavedDevice(deviceId: target.id, newName: trimmed)
                }
                renameTargetDevice = nil
            }
        }
    }

    private var headerBar: some View {
        HStack(spacing: 8) {
            if vm.showDevicePicker && vm.activeDevice != nil {
                Button {
                    vm.closeDevicePicker()
                } label: {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(width: 36, height: 36)
                        .background(Circle().fill(RemoteTheme.surfaceVariant))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(
                    AppLocaleManager.tr(
                        ru: "Назад к пульту",
                        en: "Back to remote",
                        fr: "Retour à la télécommande",
                        es: "Volver al mando",
                        de: "Zurück zur Fernbedienung",
                        ar: "العودة إلى الريموت",
                        zhHant: "返回遙控器",
                        ko: "리모컨으로 돌아가기",
                        ja: "リモコンに戻る"
                    )
                )
            }

            BrandHeaderTitle(detectedBrand: vm.detectedBrand)

            Spacer(minLength: 8)

            HStack(spacing: 6) {
                Button {
                    vm.setSupportSheetVisible(true)
                } label: {
                    Image(systemName: "info.circle")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(width: 36, height: 36)
                        .background(Circle().fill(RemoteTheme.surfaceVariant))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.cdServiceInfo)

                Button {
                    showLanguageDialog = true
                } label: {
                    Image(systemName: "globe")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(width: 36, height: 36)
                        .background(Circle().fill(RemoteTheme.surfaceVariant))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.languageButtonCd)

                Button {
                    vm.scanDevices()
                } label: {
                    Group {
                        if vm.isScanning {
                            ProgressView()
                                .controlSize(.small)
                        } else {
                            Image(systemName: "arrow.clockwise")
                                .font(.system(size: 15, weight: .medium))
                                .foregroundColor(RemoteTheme.onSurface)
                        }
                    }
                    .frame(width: 36, height: 36)
                    .background(Circle().fill(RemoteTheme.surfaceVariant))
                }
                .buttonStyle(.plain)
                .disabled(vm.isScanning)
                .accessibilityLabel(Strings.cdSearchTv)
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
        .padding(.bottom, 6)
    }

    private var statusBannerCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 12) {
                if vm.tvState.status != .error {
                    ProgressView()
                        .controlSize(.small)
                }
                Text(vm.tvState.statusMessage ?? "")
                    .font(.subheadline)
                    .foregroundColor(RemoteTheme.onSurface)
                    .fixedSize(horizontal: false, vertical: true)
            }
            if vm.tvState.status == .pairingRequired {
                HStack {
                    Spacer()
                    Button {
                        vm.disconnect()
                    } label: {
                        Text(Strings.actionCancel)
                            .font(.caption.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(Capsule().stroke(RemoteTheme.outline, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                }
            }
            if vm.tvState.tlsPinMismatchHost != nil {
                Button {
                    vm.trustNewCertificateAndReconnect()
                } label: {
                    Text(
                        AppLocaleManager.tr(
                            ru: "Доверять новому сертификату",
                            en: "Trust new certificate",
                            fr: "Faire confiance au nouveau certificat",
                            es: "Confiar en el nuevo certificado",
                            de: "Neuem Zertifikat vertrauen",
                            ar: "الوثوق بالشهادة الجديدة",
                            zhHant: "信任新憑證",
                            ko: "새 인증서 신뢰",
                            ja: "新しい証明書を信頼"
                        )
                    )
                    .font(.subheadline.weight(.semibold))
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(RoundedRectangle(cornerRadius: 10).stroke(RemoteTheme.primary, lineWidth: 1))
                    .foregroundColor(RemoteTheme.primary)
                }
                .buttonStyle(.plain)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(vm.tvState.status == .error ? RemoteTheme.error.opacity(0.16) : RemoteTheme.surfaceVariant)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .stroke(vm.tvState.status == .pairingRequired ? RemoteTheme.primary.opacity(0.6) : Color.clear, lineWidth: 1)
        )
    }

    private var emptyHintCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            let hintTitle: String = BrandConfig.isBrandedOem
                ? AppLocaleManager.tr(
                    ru: "Подключение к \(BrandConfig.brandName) (\(BrandConfig.supportedSeries))",
                    en: "Connect to \(BrandConfig.brandName) (\(BrandConfig.supportedSeries))",
                    fr: "Connexion à \(BrandConfig.brandName) (\(BrandConfig.supportedSeries))",
                    es: "Conectar a \(BrandConfig.brandName) (\(BrandConfig.supportedSeries))",
                    de: "Mit \(BrandConfig.brandName) (\(BrandConfig.supportedSeries)) verbinden",
                    ar: "الاتصال بـ \(BrandConfig.brandName) (\(BrandConfig.supportedSeries))",
                    zhHant: "連線至 \(BrandConfig.brandName) (\(BrandConfig.supportedSeries))",
                    ko: "\(BrandConfig.brandName) (\(BrandConfig.supportedSeries)) 연결",
                    ja: "\(BrandConfig.brandName) (\(BrandConfig.supportedSeries)) に接続"
                )
                : Strings.discoveryHintTitle

            Text(hintTitle)
                .font(.subheadline.weight(.semibold))
                .foregroundColor(RemoteTheme.onPrimaryContainer)

            Text(Strings.discoveryHintBody)
                .font(.caption)
                .foregroundColor(RemoteTheme.onPrimaryContainer)

            HStack(spacing: 10) {
                Button {
                    vm.scanDevices()
                } label: {
                    Text(vm.isScanning ? Strings.discoverySearching : Strings.discoveryFindTv)
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(Capsule().fill(RemoteTheme.primary))
                        .foregroundColor(RemoteTheme.onPrimary)
                }
                .buttonStyle(.plain)
                .disabled(vm.isScanning)

                Button {
                    showAddDialog = true
                } label: {
                    Text(Strings.discoveryEnterIp)
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(Capsule().stroke(RemoteTheme.onPrimaryContainer.opacity(0.5), lineWidth: 1))
                        .foregroundColor(RemoteTheme.onPrimaryContainer)
                }
                .buttonStyle(.plain)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(RemoteTheme.primaryContainer.opacity(0.45))
        )
    }

    private var googleTvWarningCard: some View {
        let gtvList = vm.detectedGoogleTvNames.joined(separator: ", ")
        let brand = BrandConfig.brandName.isEmpty ? "webOS Hub" : BrandConfig.brandName
        return VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                Image(systemName: "info.circle.fill")
                    .foregroundColor(RemoteTheme.warning)
                Text(
                    AppLocaleManager.tr(
                        ru: "Обнаружен ТВ на Google TV (\(gtvList))",
                        en: "Google TV detected (\(gtvList))",
                        fr: "Google TV détecté (\(gtvList))",
                        es: "Google TV detectado (\(gtvList))",
                        de: "Google TV erkannt (\(gtvList))",
                        ar: "تم اكتشاف Google TV (\(gtvList))",
                        zhHant: "偵測到 Google TV (\(gtvList))",
                        ko: "Google TV 감지됨 (\(gtvList))",
                        ja: "Google TV を検出しました (\(gtvList))"
                    )
                )
                .font(.subheadline.weight(.semibold))
                .foregroundColor(RemoteTheme.onSurface)
            }

            Text(
                AppLocaleManager.tr(
                    ru: "Это приложение предназначено для телевизоров \(brand) на базе webOS Hub (серии \(BrandConfig.supportedSeries)). Для моделей на Google TV используйте приложение Google TV.",
                    en: "This app is designed for \(brand) TVs running webOS Hub (\(BrandConfig.supportedSeries)). For Google TV models, please use the Google TV app.",
                    fr: "Cette application est conçue pour les TV \(brand) sous webOS Hub (\(BrandConfig.supportedSeries)). Pour Google TV, utilisez l'application Google TV.",
                    es: "Esta aplicación es para TV \(brand) con webOS Hub (\(BrandConfig.supportedSeries)). Para modelos Google TV, usa la app Google TV.",
                    de: "Diese App ist für \(brand)-TVs mit webOS Hub (\(BrandConfig.supportedSeries)). Nutze für Google TV die Google TV-App.",
                    ar: "هذا التطبيق مخصص لأجهزة تلفاز \(brand) بنظام webOS Hub (\(BrandConfig.supportedSeries)). لطرازات Google TV، يرجى استخدام تطبيق Google TV.",
                    zhHant: "此應用程式專為搭載 webOS Hub 的 \(brand) 電視（\(BrandConfig.supportedSeries)）設計。Google TV 機型請使用 Google TV 應用程式。",
                    ko: "이 앱은 webOS Hub 기반 \(brand) TV(\(BrandConfig.supportedSeries))용입니다. Google TV 모델은 Google TV 앱을 사용하세요.",
                    ja: "このアプリは webOS Hub 搭載の \(brand) テレビ（\(BrandConfig.supportedSeries)）向けです。Google TV モデルでは Google TV アプリをご利用ください。"
                )
            )
            .font(.caption)
            .foregroundColor(RemoteTheme.onSurfaceVariant)

            Button {
                if let url = URL(string: "https://apps.apple.com/app/google-tv/id746894884") {
                    openURL(url)
                }
            } label: {
                Text(
                    AppLocaleManager.tr(
                        ru: "Открыть Google TV",
                        en: "Open Google TV",
                        fr: "Ouvrir Google TV",
                        es: "Abrir Google TV",
                        de: "Google TV öffnen",
                        ar: "فتح Google TV",
                        zhHant: "開啟 Google TV",
                        ko: "Google TV 열기",
                        ja: "Google TV を開く"
                    )
                )
                .font(.subheadline.weight(.semibold))
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(Capsule().stroke(RemoteTheme.outline, lineWidth: 1))
                .foregroundColor(RemoteTheme.onSurface)
            }
            .buttonStyle(.plain)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(RemoteTheme.warning.opacity(0.14))
        )
    }

    private var wolSetupGuideCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                Image(systemName: "power.circle.fill")
                    .foregroundColor(RemoteTheme.primary)
                Text(
                    AppLocaleManager.tr(
                        ru: "Включение ТВ с телефона (Wake-on-LAN)",
                        en: "Turn on TV from phone (Wake-on-LAN)",
                        fr: "Allumer la TV depuis le téléphone (Wake-on-LAN)",
                        es: "Encender TV desde el teléfono (Wake-on-LAN)",
                        de: "TV vom Smartphone einschalten (Wake-on-LAN)",
                        ar: "تشغيل التلفاز من الهاتف (Wake-on-LAN)",
                        zhHant: "從手機開啟電視 (Wake-on-LAN)",
                        ko: "휴대폰으로 TV 켜기 (Wake-on-LAN)",
                        ja: "スマホからテレビを起動 (Wake-on-LAN)"
                    )
                )
                .font(.subheadline.weight(.semibold))
                .foregroundColor(RemoteTheme.onSurface)
            }

            Text(
                AppLocaleManager.tr(
                    ru: "Чтобы включать выключенный телевизор из приложения, один раз включите опцию на ТВ:",
                    en: "To power on your TV while it is off, enable this setting once on the TV:",
                    fr: "Pour allumer votre TV éteinte depuis l'application, activez ce réglage une fois sur la TV :",
                    es: "Para encender el TV apagado desde la app, activa este ajuste una vez en el TV:",
                    de: "Um den ausgeschalteten TV über die App einzuschalten, aktiviere diese Option einmalig am TV:",
                    ar: "لتشغيل التلفاز وهو مغلق من التطبيق، فعّل هذا الإعداد مرة واحدة على التلفاز:",
                    zhHant: "若要從應用程式開啟已關機的電視，請在電視上啟用此設定一次：",
                    ko: "꺼져 있는 TV를 앱에서 켜려면 TV에서 이 설정을 한 번 켜세요:",
                    ja: "電源オフのテレビをアプリから起動するには、テレビでこの設定を一度有効にしてください："
                )
            )
            .font(.caption)
            .foregroundColor(RemoteTheme.onSurfaceVariant)

            Text(
                AppLocaleManager.tr(
                    ru: "1. Настройки (⚙) → Все настройки → Общие → Внешние устройства\n2. Включение ТВ с мобильного → Включить через Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nНа некоторых моделях: Настройки → Подключение → Управление мобильным подключением.",
                    en: "1. Settings (⚙) → All Settings → General → External Devices\n2. TV On With Mobile → Turn On via Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nOn some models: Settings → Connection → Mobile Connection Management.",
                    fr: "1. Paramètres (⚙) → Tous les paramètres → Général → Appareils externes\n2. Allumage TV via mobile → Activer via Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nSur certains modèles : Paramètres → Connexion → Gestion de la connexion mobile.",
                    es: "1. Ajustes (⚙) → Todos los ajustes → General → Dispositivos externos\n2. Encender TV con móvil → Activar mediante Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nEn algunos modelos: Ajustes → Conexión → Gestión de conexión móvil.",
                    de: "1. Einstellungen (⚙) → Alle Einstellungen → Allgemein → Externe Geräte\n2. TV über Mobilgerät einschalten → Über WLAN einschalten (Wake on Wi-Fi / Mobile TV On)\nBei manchen Modellen: Einstellungen → Verbindung → Verwaltung mobiler Verbindungen.",
                    ar: "1. الإعدادات (⚙) ← جميع الإعدادات ← عام ← الأجهزة الخارجية\n2. تشغيل التلفاز عبر الهاتف ← التشغيل عبر Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nفي بعض الطرازات: الإعدادات ← الاتصال ← إدارة اتصال الهاتف.",
                    zhHant: "1. 設定 (⚙) → 所有設定 → 一般 → 外部裝置\n2. 以行動裝置開啟電視 → 透過 Wi-Fi 開啟 (Wake on Wi-Fi / Mobile TV On)\n部分機型：設定 → 連線 → 行動連線管理。",
                    ko: "1. 설정 (⚙) → 전체 설정 → 일반 → 외부 기기\n2. 모바일로 TV 켜기 → Wi-Fi로 켜기 (Wake on Wi-Fi / Mobile TV On)\n일부 모델: 설정 → 연결 → 모바일 연결 관리.",
                    ja: "1. 設定 (⚙) → すべての設定 → 一般 → 外部機器\n2. モバイルでTVを起動 → Wi-Fi経由でオン (Wake on Wi-Fi / Mobile TV On)\n一部モデル：設定 → 接続 → モバイル接続管理。"
                )
            )
            .font(.caption.weight(.medium))
            .foregroundColor(RemoteTheme.onSurface)

            HStack {
                Spacer()
                Button {
                    vm.dismissWolGuide()
                } label: {
                    Text(
                        AppLocaleManager.tr(
                            ru: "Понятно",
                            en: "Got it",
                            fr: "Compris",
                            es: "Entendido",
                            de: "Verstanden",
                            ar: "حسناً",
                            zhHant: "了解",
                            ko: "확인",
                            ja: "了解"
                        )
                    )
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(RemoteTheme.primary)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(RemoteTheme.secondaryContainer.opacity(0.55))
        )
    }

    private var networkDiagnosticsCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(
                    AppLocaleManager.tr(
                        ru: "Диагностика сети",
                        en: "Network Diagnostics",
                        fr: "Diagnostic réseau",
                        es: "Diagnóstico de red",
                        de: "Netzwerkdiagnose",
                        ar: "تشخيص الشبكة",
                        zhHant: "網路診斷",
                        ko: "네트워크 진단",
                        ja: "ネットワーク診断"
                    )
                )
                .font(.subheadline.weight(.semibold))
                .foregroundColor(RemoteTheme.onSurface)

                Spacer()

                Button {
                    vm.runNetworkDiagnostics()
                } label: {
                    if vm.isRunningDiagnostics {
                        ProgressView()
                            .controlSize(.small)
                    } else {
                        Image(systemName: "arrow.clockwise")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(RemoteTheme.onSurfaceVariant)
                    }
                }
                .disabled(vm.isRunningDiagnostics)
                .accessibilityLabel(
                    AppLocaleManager.tr(
                        ru: "Проверить",
                        en: "Check",
                        fr: "Vérifier",
                        es: "Comprobar",
                        de: "Prüfen",
                        ar: "فحص",
                        zhHant: "檢查",
                        ko: "확인",
                        ja: "確認"
                    )
                )
            }

            if let report = vm.diagnosticsReport {
                DiscoveryDiagLine(
                    ok: report.wifiConnected,
                    text: report.wifiConnected
                        ? AppLocaleManager.tr(
                            ru: "Wi-Fi подключён (\(report.localIpv4 ?? "LAN"))",
                            en: "Wi-Fi connected (\(report.localIpv4 ?? "LAN"))",
                            fr: "Wi-Fi connecté (\(report.localIpv4 ?? "LAN"))",
                            es: "Wi-Fi conectado (\(report.localIpv4 ?? "LAN"))",
                            de: "WLAN verbunden (\(report.localIpv4 ?? "LAN"))",
                            ar: "Wi-Fi متصل (\(report.localIpv4 ?? "LAN"))",
                            zhHant: "Wi-Fi 已連線 (\(report.localIpv4 ?? "LAN"))",
                            ko: "Wi-Fi 연결됨 (\(report.localIpv4 ?? "LAN"))",
                            ja: "Wi-Fi 接続済み (\(report.localIpv4 ?? "LAN"))"
                        )
                        : AppLocaleManager.tr(
                            ru: "Wi-Fi не подключён",
                            en: "Wi-Fi is not connected",
                            fr: "Wi-Fi non connecté",
                            es: "Wi-Fi no conectado",
                            de: "WLAN nicht verbunden",
                            ar: "Wi-Fi غير متصل",
                            zhHant: "Wi-Fi 未連線",
                            ko: "Wi-Fi 연결 안 됨",
                            ja: "Wi-Fi 未接続"
                        )
                )

                DiscoveryDiagLine(
                    ok: !report.vpnActive,
                    text: report.vpnActive
                        ? AppLocaleManager.tr(
                            ru: "Активен VPN — отключите его для поиска ТВ",
                            en: "Active VPN — turn it off to find TV",
                            fr: "VPN actif — désactivez-le pour trouver la TV",
                            es: "VPN activa — desactívala para encontrar el TV",
                            de: "VPN aktiv — zum Suchen ausschalten",
                            ar: "VPN نشط — أوقفه للعثور على التلفاز",
                            zhHant: "VPN 運作中 — 請關閉以尋找電視",
                            ko: "VPN 활성 — TV를 찾으려면 끄세요",
                            ja: "VPN 有効 — テレビ検出のためオフにしてください"
                        )
                        : AppLocaleManager.tr(
                            ru: "VPN отключён",
                            en: "VPN is off",
                            fr: "VPN désactivé",
                            es: "VPN desactivada",
                            de: "VPN ist aus",
                            ar: "VPN متوقف",
                            zhHant: "VPN 已關閉",
                            ko: "VPN 꺼짐",
                            ja: "VPN オフ"
                        )
                )

                if let targetIp = report.targetIp {
                    let reachable = (report.port3001Open == true || report.port3000Open == true)
                    let msUnit = AppLocaleManager.tr(
                        ru: "мс",
                        en: "ms",
                        fr: "ms",
                        es: "ms",
                        de: "ms",
                        ar: "مللي ثانية",
                        zhHant: "毫秒",
                        ko: "ms",
                        ja: "ms"
                    )
                    let pingSuffix = report.latencyMs.map { " (\($0) \(msUnit))" } ?? ""
                    let isStandby = !reachable && report.wifiConnected && !report.vpnActive
                    DiscoveryDiagLine(
                        ok: reachable,
                        isNeutral: isStandby,
                        text: reachable
                            ? AppLocaleManager.tr(
                                ru: "ТВ \(targetIp) доступен\(pingSuffix)",
                                en: "TV \(targetIp) reachable\(pingSuffix)",
                                fr: "TV \(targetIp) accessible\(pingSuffix)",
                                es: "TV \(targetIp) accesible\(pingSuffix)",
                                de: "TV \(targetIp) erreichbar\(pingSuffix)",
                                ar: "التلفاز \(targetIp) متاح\(pingSuffix)",
                                zhHant: "電視 \(targetIp) 可連線\(pingSuffix)",
                                ko: "TV \(targetIp) 연결 가능\(pingSuffix)",
                                ja: "テレビ \(targetIp) に到達可能\(pingSuffix)"
                            )
                            : (isStandby
                                ? AppLocaleManager.tr(
                                    ru: "ТВ \(targetIp) в режиме ожидания (выключен)",
                                    en: "TV \(targetIp) is in standby (off)",
                                    fr: "TV \(targetIp) en veille (éteinte)",
                                    es: "TV \(targetIp) en espera (apagado)",
                                    de: "TV \(targetIp) im Standby (aus)",
                                    ar: "التلفاز \(targetIp) في وضع الاستعداد (مغلق)",
                                    zhHant: "電視 \(targetIp) 待機中（已關機）",
                                    ko: "TV \(targetIp) 대기 모드 (꺼짐)",
                                    ja: "テレビ \(targetIp) はスタンバイ中（オフ）"
                                )
                                : AppLocaleManager.tr(
                                    ru: "ТВ \(targetIp) не отвечает (возможно выключен)",
                                    en: "TV \(targetIp) not responding (may be off)",
                                    fr: "TV \(targetIp) ne répond pas (peut-être éteinte)",
                                    es: "TV \(targetIp) no responde (puede estar apagado)",
                                    de: "TV \(targetIp) antwortet nicht (evtl. ausgeschaltet)",
                                    ar: "التلفاز \(targetIp) لا يستجيب (قد يكون مغلقاً)",
                                    zhHant: "電視 \(targetIp) 無回應（可能已關機）",
                                    ko: "TV \(targetIp) 응답 없음 (꺼져 있을 수 있음)",
                                    ja: "テレビ \(targetIp) が応答しません（電源オフの可能性）"
                                ))
                    )
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(RemoteTheme.surfaceVariant)
        )
    }
}

private struct DeviceCardView: View {
    let device: TvDevice
    let isOnline: Bool
    let isSaved: Bool
    let isPairing: Bool
    var showProBadges: Bool = false
    let onConnect: () -> Void
    let onWake: (() -> Void)?
    let onRename: (() -> Void)?
    let onDelete: (() -> Void)?

    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: "tv")
                .font(.system(size: 24))
                .foregroundColor(RemoteTheme.primary)

            VStack(alignment: .leading, spacing: 2) {
                Text(device.name)
                    .font(.headline.weight(.semibold))
                    .foregroundColor(RemoteTheme.onSurface)
                    .lineLimit(1)

                HStack(spacing: 6) {
                    if isOnline {
                        Circle()
                            .fill(RemoteTheme.success)
                            .frame(width: 7, height: 7)
                    }
                    let modelPart = device.modelName.isEmpty ? "Smart TV" : device.modelName
                    let serialPart = device.serialNumber.flatMap { $0.isEmpty ? nil : " • S/N \($0)" } ?? ""
                    Text("\(modelPart) • \(device.ip)\(serialPart)")
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                        .lineLimit(1)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            if let onWake {
                Button(action: onWake) {
                    Image(systemName: "power")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(width: 38, height: 38)
                        .background(Circle().fill(RemoteTheme.secondaryContainer))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.actionPowerOn)
            }

            if isPairing {
                HStack(spacing: 6) {
                    ProgressView()
                        .controlSize(.mini)
                    Text(Strings.actionWaiting)
                        .font(.caption.weight(.semibold))
                        .lineLimit(1)
                }
                .foregroundColor(RemoteTheme.onSurfaceVariant)
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .background(Capsule().fill(RemoteTheme.secondaryContainer))
            } else {
                Button(action: onConnect) {
                    Text(Strings.actionOpen)
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(RemoteTheme.onPrimary)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(Capsule().fill(RemoteTheme.primary))
                }
                .buttonStyle(.plain)
            }

            if isSaved && (onWake != nil || onRename != nil || onDelete != nil) {
                Menu {
                    if let onWake {
                        Button(Strings.actionPowerOn, action: onWake)
                    }
                    if let onRename {
                        Button(action: onRename) {
                            HStack {
                                Text(
                                    AppLocaleManager.tr(
                                        ru: "Переименовать",
                                        en: "Rename",
                                        fr: "Renommer",
                                        es: "Renombrar",
                                        de: "Umbenennen",
                                        ar: "إعادة تسمية",
                                        zhHant: "重新命名",
                                        ko: "이름 변경",
                                        ja: "名前を変更"
                                    )
                                )
                                if showProBadges {
                                    Image(systemName: "star.fill")
                                }
                            }
                        }
                    }
                    if let onDelete {
                        Button(Strings.actionDelete, role: .destructive, action: onDelete)
                    }
                } label: {
                    Image(systemName: "ellipsis")
                        .rotationEffect(.degrees(90))
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                        .frame(width: 28, height: 36)
                }
                .accessibilityLabel(Strings.cdActions)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 14)
        .contentShape(Rectangle())
        .onTapGesture {
            if !isPairing {
                onConnect()
            }
        }
        .background(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(RemoteTheme.surfaceVariant)
        )
    }
}

private struct AddTvSheet: View {
    let onDismiss: () -> Void
    let onConfirm: (String, String, String?) -> Void

    @State private var ip = ""
    @State private var name = ""
    @State private var mac = ""

    private static func isValidIpv4(_ raw: String) -> Bool {
        let clean = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        let parts = clean.split(separator: ".", omittingEmptySubsequences: false)
        guard parts.count == 4 else { return false }
        return parts.allSatisfy { part in
            !part.isEmpty && part.allSatisfy(\.isNumber) && (Int(part).map { (0...255).contains($0) } ?? false)
        }
    }

    private static func isValidOptionalMac(_ raw: String) -> Bool {
        let clean = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return true }
        return clean.range(of: "^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$|^[0-9A-Fa-f]{12}$", options: .regularExpression) != nil
    }

    var body: some View {
        let ipTrimmed = ip.trimmingCharacters(in: .whitespacesAndNewlines)
        let ipInvalid = !ipTrimmed.isEmpty && !Self.isValidIpv4(ipTrimmed)
        let macInvalid = !Self.isValidOptionalMac(mac)
        let canConfirm = Self.isValidIpv4(ipTrimmed) && !macInvalid

        NavigationStack {
            VStack(spacing: 14) {
                field(label: Strings.addDialogIpLabel, placeholder: "192.168.8.35", text: $ip)
                    .keyboardType(.numbersAndPunctuation)
                    .autocorrectionDisabled()
                if ipInvalid {
                    Text(
                        AppLocaleManager.tr(
                            ru: "Введите корректный IPv4, например 192.168.1.50",
                            en: "Enter a valid IPv4 address, e.g. 192.168.1.50",
                            fr: "Saisissez une adresse IPv4 valide, ex. 192.168.1.50",
                            es: "Ingresa una dirección IPv4 válida, ej. 192.168.1.50",
                            de: "Gib eine gültige IPv4-Adresse ein, z. B. 192.168.1.50",
                            ar: "أدخل عنوان IPv4 صالحاً، مثل 192.168.1.50",
                            zhHant: "請輸入有效的 IPv4 位址，例如 192.168.1.50",
                            ko: "올바른 IPv4 주소를 입력하세요 (예: 192.168.1.50)",
                            ja: "有効な IPv4 アドレスを入力してください（例：192.168.1.50）"
                        )
                    )
                    .font(.caption)
                    .foregroundColor(RemoteTheme.error)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }

                field(label: Strings.addDialogNameLabel, placeholder: "Smart TV", text: $name)

                field(label: Strings.addDialogMacLabel, placeholder: "AA:BB:CC:11:22:33", text: $mac)
                    .textInputAutocapitalization(.characters)
                    .autocorrectionDisabled()
                if macInvalid {
                    Text(
                        AppLocaleManager.tr(
                            ru: "Формат MAC: AA:BB:CC:11:22:33",
                            en: "MAC format: AA:BB:CC:11:22:33",
                            fr: "Format MAC : AA:BB:CC:11:22:33",
                            es: "Formato MAC: AA:BB:CC:11:22:33",
                            de: "MAC-Format: AA:BB:CC:11:22:33",
                            ar: "تنسيق MAC: AA:BB:CC:11:22:33",
                            zhHant: "MAC 格式：AA:BB:CC:11:22:33",
                            ko: "MAC 형식: AA:BB:CC:11:22:33",
                            ja: "MAC 形式：AA:BB:CC:11:22:33"
                        )
                    )
                    .font(.caption)
                    .foregroundColor(RemoteTheme.error)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }

                Spacer()
            }
            .padding(16)
            .background(RemoteTheme.background)
            .navigationTitle(Strings.addDialogTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(Strings.actionCancel, action: onDismiss)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(Strings.actionConnect) {
                        let cleanMac = mac.trimmingCharacters(in: .whitespacesAndNewlines)
                        onConfirm(ipTrimmed, name, cleanMac.isEmpty ? nil : cleanMac)
                    }
                    .disabled(!canConfirm)
                }
            }
        }
        .preferredColorScheme(.dark)
    }

    private func field(label: String, placeholder: String, text: Binding<String>) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label)
                .font(.caption)
                .foregroundColor(RemoteTheme.onSurfaceVariant)
            TextField(placeholder, text: text)
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.surfaceVariant))
                .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(RemoteTheme.outline, lineWidth: 1))
        }
    }
}

private struct DiscoveryDiagLine: View {
    let ok: Bool
    var isNeutral: Bool = false
    let text: String

    var body: some View {
        let iconName = ok ? "checkmark.circle.fill" : (isNeutral ? "power" : "exclamationmark.triangle.fill")
        let tint = ok ? RemoteTheme.success : (isNeutral ? RemoteTheme.onSurfaceVariant : RemoteTheme.error)
        let textColor = ok ? RemoteTheme.onSurface : (isNeutral ? RemoteTheme.onSurfaceVariant : RemoteTheme.error)
        HStack(spacing: 8) {
            Image(systemName: iconName)
                .font(.system(size: 14))
                .foregroundColor(tint)
            Text(text)
                .font(.caption)
                .foregroundColor(textColor)
        }
    }
}
