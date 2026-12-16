import SwiftUI

struct DiscoveryScreen: View {
    @ObservedObject var vm: MainViewModel
    @Environment(\.openURL) private var openURL

    @State private var showAddDialog = false
    @State private var showLanguageDialog = false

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
                                onConnect: { vm.connect(device) },
                                onWake: { vm.wakeDevice(device) },
                                onDelete: { vm.removeSavedDevice(deviceId: device.id) }
                            )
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
                                onConnect: { vm.connect(device) },
                                onWake: nil,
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
    }

    private var headerBar: some View {
        HStack(spacing: 8) {
            BrandHeaderTitle(detectedBrand: vm.detectedBrand)

            Spacer(minLength: 8)

            HStack(spacing: 6) {
                Button {
                    showAddDialog = true
                } label: {
                    Image(systemName: "plus")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(width: 36, height: 36)
                        .background(Circle().fill(RemoteTheme.surfaceVariant))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Strings.discoveryEnterIp)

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
                            kk: "Жаңа сертификатқа сену",
                            ky: "Жаңы сертификатка ишенүү",
                            uz: "Yangi sertifikatga işoniş"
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
                    kk: "\(BrandConfig.brandName) (\(BrandConfig.supportedSeries)) ТД-ға қосылу",
                    ky: "\(BrandConfig.brandName) (\(BrandConfig.supportedSeries)) ТВ-га туташуу",
                    uz: "\(BrandConfig.brandName) (\(BrandConfig.supportedSeries)) TV-ga ulaniş"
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
                        kk: "Google TV теледидары табылды (\(gtvList))",
                        ky: "Google TV сыналгысы табылды (\(gtvList))",
                        uz: "Google TV aniqlandi (\(gtvList))"
                    )
                )
                .font(.subheadline.weight(.semibold))
                .foregroundColor(RemoteTheme.onSurface)
            }

            Text(
                AppLocaleManager.tr(
                    ru: "Это приложение предназначено для телевизоров \(brand) на базе webOS Hub (серии \(BrandConfig.supportedSeries)). Для моделей на Google TV используйте приложение Google TV.",
                    en: "This app is designed for \(brand) TVs running webOS Hub (\(BrandConfig.supportedSeries)). For Google TV models, please use the Google TV app.",
                    kk: "Бұл қолданба webOS Hub негізіндегі \(brand) теледидарларына (\(BrandConfig.supportedSeries)) арналған. Google TV үлгілері үшін Google TV қолданбасын пайдаланыңыз.",
                    ky: "Бул колдонмо webOS Hub негизиндеги \(brand) сыналгыларына (\(BrandConfig.supportedSeries)) арналган. Google TV үлгүлөрү үчүн Google TV колдонмосун колдонуңуз.",
                    uz: "Uşbu ilova webOS Hub asosidagi \(brand) televizorlari (\(BrandConfig.supportedSeries)) uçun möljallangan. Google TV modellari uçun Google TV ilovasidan foydalaning."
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
                        kk: "Google TV ашу",
                        ky: "Google TV ачуу",
                        uz: "Google TVni oçiş"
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
                        kk: "ТД-ны телефоннан қосу (Wake-on-LAN)",
                        ky: "ТВны телефондон күйгүзүү (Wake-on-LAN)",
                        uz: "TVni telefondan yoqiş (Wake-on-LAN)"
                    )
                )
                .font(.subheadline.weight(.semibold))
                .foregroundColor(RemoteTheme.onSurface)
            }

            Text(
                AppLocaleManager.tr(
                    ru: "Чтобы включать выключенный телевизор из приложения, один раз включите опцию на ТВ:",
                    en: "To power on your TV while it is off, enable this setting once on the TV:",
                    kk: "Өшірулі теледидарды қосымшадан қосу үшін ТД-да осы баптауды бір рет қосыңыз:",
                    ky: "Өчүп турган сыналгыны колдонмодон күйгүзүү үчүн ТВда бул жөндөөнү бир жолу күйгүзүңүз:",
                    uz: "Öçirilgan televizorni ilovadan yoqiş uçun TVda uşbu sozlamani bir marta yoqing:"
                )
            )
            .font(.caption)
            .foregroundColor(RemoteTheme.onSurfaceVariant)

            Text(
                AppLocaleManager.tr(
                    ru: "1. Настройки (⚙) → Все настройки → Общие → Внешние устройства\n2. Включение ТВ с мобильного → Включить через Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nНа некоторых моделях: Настройки → Подключение → Управление мобильным подключением.",
                    en: "1. Settings (⚙) → All Settings → General → External Devices\n2. TV On With Mobile → Turn On via Wi-Fi (Wake on Wi-Fi / Mobile TV On)\nOn some models: Settings → Connection → Mobile Connection Management.",
                    kk: "1. Баптаулар (⚙) → Барлық баптаулар → Жалпы → Сыртқы құрылғылар\n2. ТД-ны мобильді құрылғыдан қосу → Wi-Fi арқылы қосу (Wake on Wi-Fi / Mobile TV On)\nКейбір үлгілерде: Баптаулар → Қосылу → Мобильді қосылымды басқару.",
                    ky: "1. Жөндөөлөр (⚙) → Бардык жөндөөлөр → Жалпы → Тышкы түзмөктөр\n2. Мобилдик түзмөктөн ТВ күйгүзүү → Wi-Fi аркылуу күйгүзүү (Wake on Wi-Fi / Mobile TV On)\nКээ бир моделдерде: Жөндөөлөр → Туташуу → Мобилдик туташууну башкаруу.",
                    uz: "1. Sozlamalar (⚙) → Barça sozlamalar → Umumiy → Taşqi qurilmalar\n2. Mobil qurilmadan TVni yoqiş → Wi-Fi orqali yoqiş (Wake on Wi-Fi / Mobile TV On)\nAyrim modellarda: Sozlamalar → Ulaniş → Mobil ulanişni boşqariş."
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
                            kk: "Түсінікті",
                            ky: "Түшүнүктүү",
                            uz: "Tuşunarli"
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
                        kk: "Желі диагностикасы",
                        ky: "Тармак диагностикасы",
                        uz: "Tarmoq diagnostikasi"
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
                        kk: "Тексеру",
                        ky: "Текшерүү",
                        uz: "Tekşiriş"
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
                            kk: "Wi-Fi қосылған (\(report.localIpv4 ?? "LAN"))",
                            ky: "Wi-Fi туташкан (\(report.localIpv4 ?? "LAN"))",
                            uz: "Wi-Fi ulangan (\(report.localIpv4 ?? "LAN"))"
                        )
                        : AppLocaleManager.tr(
                            ru: "Wi-Fi не подключён",
                            en: "Wi-Fi is not connected",
                            kk: "Wi-Fi қосылмаған",
                            ky: "Wi-Fi туташкан эмес",
                            uz: "Wi-Fi ulanmagan"
                        )
                )

                DiscoveryDiagLine(
                    ok: !report.vpnActive,
                    text: report.vpnActive
                        ? AppLocaleManager.tr(
                            ru: "Активен VPN — отключите его для поиска ТВ",
                            en: "Active VPN — turn it off to find TV",
                            kk: "VPN қосулы — ТД табу үшін өшіріңіз",
                            ky: "VPN күйүк — ТВ табуу үчүн өчүрүңүз",
                            uz: "VPN faol — TV topiş uçun öçiring"
                        )
                        : AppLocaleManager.tr(
                            ru: "VPN отключён",
                            en: "VPN is off",
                            kk: "VPN өшірулі",
                            ky: "VPN өчүк",
                            uz: "VPN öçiq"
                        )
                )

                if let targetIp = report.targetIp {
                    let reachable = (report.port3001Open == true || report.port3000Open == true)
                    let msUnit = AppLocaleManager.tr(
                        ru: "мс",
                        en: "ms",
                        kk: "мс",
                        ky: "мс",
                        uz: "ms"
                    )
                    let pingSuffix = report.latencyMs.map { " (\($0) \(msUnit))" } ?? ""
                    DiscoveryDiagLine(
                        ok: reachable,
                        text: reachable
                            ? AppLocaleManager.tr(
                                ru: "ТВ \(targetIp) доступен\(pingSuffix)",
                                en: "TV \(targetIp) reachable\(pingSuffix)",
                                kk: "ТД \(targetIp) қолжетімді\(pingSuffix)",
                                ky: "ТВ \(targetIp) жеткиликтүү\(pingSuffix)",
                                uz: "TV \(targetIp) mavjud\(pingSuffix)"
                            )
                            : AppLocaleManager.tr(
                                ru: "ТВ \(targetIp) не отвечает (возможно выключен)",
                                en: "TV \(targetIp) not responding (may be off)",
                                kk: "ТД \(targetIp) жауап бермейді (өшірулі болуы мүмкін)",
                                ky: "ТВ \(targetIp) жооп бербейт (өчүк болушу мүмкүн)",
                                uz: "TV \(targetIp) javob bermayapti (öçirilgan bölişi mumkin)"
                            )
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
    let onConnect: () -> Void
    let onWake: (() -> Void)?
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

            if isSaved && (onWake != nil || onDelete != nil) {
                Menu {
                    if let onWake {
                        Button(Strings.actionPowerOn, action: onWake)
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
                            kk: "Дұрыс IPv4 енгізіңіз, мысалы 192.168.1.50",
                            ky: "Туура IPv4 киргизиңиз, мисалы 192.168.1.50",
                            uz: "Töğri IPv4 kiriting, masalan 192.168.1.50"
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
                            kk: "MAC пішімі: AA:BB:CC:11:22:33",
                            ky: "MAC форматы: AA:BB:CC:11:22:33",
                            uz: "MAC formati: AA:BB:CC:11:22:33"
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
    let text: String

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: ok ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                .font(.system(size: 14))
                .foregroundColor(ok ? RemoteTheme.success : RemoteTheme.error)
            Text(text)
                .font(.caption)
                .foregroundColor(ok ? RemoteTheme.onSurface : RemoteTheme.error)
        }
    }
}
