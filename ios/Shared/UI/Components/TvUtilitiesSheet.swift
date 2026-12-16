import SwiftUI

struct TvUtilitiesSheet: View {
    let sleepTimerRemainingSec: Int?
    let screenTestStatus: String?
    var activeScreenTestPattern: ScreenTestPattern? = nil
    let onStartSleepTimer: (Int) -> Void
    let onCancelSleepTimer: () -> Void
    let onLaunchScreenTest: (ScreenTestPattern) -> Void
    var onSelectScreenTestPattern: ((ScreenTestPattern) -> Void)? = nil
    var onStepScreenTest: ((Int) -> Void)? = nil
    var onCloseScreenTest: (() -> Void)? = nil
    let onDismiss: () -> Void

    private let timerDurations = [15, 30, 45, 60, 90]

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    // Card 1: Screen check
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 8) {
                            Image(systemName: "tv")
                                .foregroundColor(RemoteTheme.primary)
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Проверка экрана",
                                    en: "Screen Check",
                                    kk: "Экранды тексеру",
                                    ky: "Экранды текшерүү",
                                    uz: "Ekranni tekşiriş"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                        }

                        Text(
                            AppLocaleManager.tr(
                                ru: "Выберите нужный тест — он откроется во весь экран телевизора.",
                                en: "Choose a test to open fullscreen on your TV.",
                                kk: "Қажетті тестті таңдаңыз — ол ТД экранында толық ашылады.",
                                ky: "Керектүү тестти тандаңыз — ал ТВ экранында толук ачылат.",
                                uz: "Kerakli testni tanlang — u TV ekranida töliq oçiladi."
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        ScreenTestOptionRow(
                            systemImage: "square.grid.3x3",
                            title: AppLocaleManager.tr(
                                ru: "Таблица калибровки",
                                en: "Calibration Chart",
                                kk: "Калибрлеу кестесі",
                                ky: "Калибрлөө таблицасы",
                                uz: "Kalibrlaş jadvali"
                            ),
                            subtitle: AppLocaleManager.tr(
                                ru: "Градации чёрного, градиент, шахматка и пропорции 1:1",
                                en: "Black levels, gradient, sharpness grid & 1:1 aspect",
                                kk: "Қара деңгейлері, градиент, анықтық торы және 1:1",
                                ky: "Кара деңгээлдери, градиент, тактык торчосу жана 1:1",
                                uz: "Qora darajalari, gradient, aniqlik töri va 1:1"
                            ),
                            isSelected: activeScreenTestPattern == .contrastCalibration
                        ) {
                            onLaunchScreenTest(.contrastCalibration)
                        }

                        ScreenTestOptionRow(
                            systemImage: "paintpalette",
                            title: AppLocaleManager.tr(
                                ru: "Проверка битых пикселей (заливки)",
                                en: "Dead Pixel Check (Solid Fills)",
                                kk: "Өлі пиксельдерді тексеру (түстер)",
                                ky: "Өлгөн пикселдерди текшерүү (түстөр)",
                                uz: "Ölik piksellarni tekşiriş (ranglar)"
                            ),
                            subtitle: AppLocaleManager.tr(
                                ru: "Красный, зелёный, синий, белый, чёрный и серый — переключайте прямо с телефона",
                                en: "Red, green, blue, white, black & gray — switch directly from your phone",
                                kk: "Қызыл, жасыл, көк, ақ, қара және сұр — тікелей телефоннан ауыстырыңыз",
                                ky: "Кызыл, жашыл, көк, ак, кара жана боз — түз телефондон алмаштырыңыз",
                                uz: "Qizil, yaşil, kök, oq, qora va kulrang — töğridan-töğri telefondan almaştiring"
                            ),
                            isSelected: activeScreenTestPattern != nil && activeScreenTestPattern != .contrastCalibration
                        ) {
                            let solidPattern: ScreenTestPattern = if let active = activeScreenTestPattern,
                                                                     active != .contrastCalibration {
                                active
                            } else {
                                .deadPixelsRed
                            }
                            onLaunchScreenTest(solidPattern)
                        }

                        if let activePattern = activeScreenTestPattern {
                            ActiveScreenTestControlsView(
                                activePattern: activePattern,
                                onSelectPattern: { pattern in
                                    if let handler = onSelectScreenTestPattern {
                                        handler(pattern)
                                    } else {
                                        onLaunchScreenTest(pattern)
                                    }
                                },
                                onStepPattern: { delta in
                                    onStepScreenTest?(delta)
                                },
                                onCloseTest: {
                                    onCloseScreenTest?()
                                }
                            )
                        }

                        if let status = screenTestStatus, !status.isEmpty {
                            Text(status)
                                .font(.caption2)
                                .foregroundColor(RemoteTheme.primary)
                        }
                    }
                    .padding(14)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(RemoteTheme.surfaceVariant))

                    // Card 2: Sleep timer
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(spacing: 8) {
                            Image(systemName: "bed.double.fill")
                                .foregroundColor(RemoteTheme.primary)
                            Text(
                                AppLocaleManager.tr(
                                    ru: "Таймер сна (автовыключение ТВ)",
                                    en: "Sleep Timer (Auto Power Off)",
                                    kk: "Ұйқы таймері (ТД автоматты өшіру)",
                                    ky: "Уйку таймери (ТВны автоматтык өчүрүү)",
                                    uz: "Uyqu taymeri (TVni avtomatik öçiriş)"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                        }

                        if let remaining = sleepTimerRemainingSec {
                            let mins = remaining / 60
                            let secs = remaining % 60
                            let formatted = String(format: "%02d:%02d", mins, secs)
                            HStack {
                                HStack(spacing: 6) {
                                    Image(systemName: "timer")
                                        .foregroundColor(RemoteTheme.onPrimaryContainer)
                                    Text(
                                        AppLocaleManager.tr(
                                            ru: "Выключение через \(formatted)",
                                            en: "Power off in \(formatted)",
                                            kk: "Өшіруге қалды: \(formatted)",
                                            ky: "Өчүрүүгө калды: \(formatted)",
                                            uz: "Öçişga qoldi: \(formatted)"
                                        )
                                    )
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(RemoteTheme.onPrimaryContainer)
                                }
                                Spacer()
                                Button(
                                    AppLocaleManager.tr(ru: "Отменить", en: "Cancel", kk: "Бас тарту", ky: "Жокко чыгаруу", uz: "Bekor qiliş"),
                                    action: onCancelSleepTimer
                                )
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(RemoteTheme.primary)
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 10)
                            .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(RemoteTheme.primaryContainer))
                        }

                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 84), spacing: 8)], spacing: 8) {
                            ForEach(timerDurations, id: \.self) { minutes in
                                FilterChipButton(
                                    title: AppLocaleManager.tr(
                                        ru: "\(minutes) мин",
                                        en: "\(minutes)m",
                                        kk: "\(minutes) мин",
                                        ky: "\(minutes) мүн",
                                        uz: "\(minutes) daq"
                                    ),
                                    isSelected: false
                                ) {
                                    onStartSleepTimer(minutes)
                                }
                            }
                        }
                    }
                    .padding(14)
                    .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(RemoteTheme.surfaceVariant))
                }
                .padding(16)
            }
            .background(RemoteTheme.background)
            .navigationTitle(
                AppLocaleManager.tr(
                    ru: "Утилиты ТВ",
                    en: "TV Utilities",
                    kk: "ТД утилиталары",
                    ky: "ТВ утилиталары",
                    uz: "TV utilitalari"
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

private struct ActiveScreenTestControlsView: View {
    let activePattern: ScreenTestPattern
    let onSelectPattern: (ScreenTestPattern) -> Void
    let onStepPattern: (Int) -> Void
    let onCloseTest: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if activePattern != .contrastCalibration {
                let fills = ScreenTestPattern.solidFillOrder
                let currentIdx = max(0, fills.firstIndex(of: activePattern) ?? 0)
                Text("\(currentIdx + 1) / \(fills.count) • \(Self.localizedPatternName(activePattern))")
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(RemoteTheme.primary)

                HStack {
                    ForEach(Array(fills.enumerated()), id: \.offset) { index, pattern in
                        let selected = (pattern == activePattern)
                        Button {
                            Haptics.tap()
                            onSelectPattern(pattern)
                        } label: {
                            ZStack {
                                Circle()
                                    .stroke(
                                        selected ? RemoteTheme.primary : RemoteTheme.outline.opacity(0.6),
                                        lineWidth: selected ? 2.5 : 1
                                    )
                                    .frame(width: 38, height: 38)
                                Circle()
                                    .fill(Self.swatchColor(for: pattern))
                                    .overlay(
                                        Circle().stroke(RemoteTheme.outline.opacity(0.4), lineWidth: 1)
                                    )
                                    .frame(width: 28, height: 28)
                            }
                        }
                        .buttonStyle(.plain)
                        if index < fills.count - 1 {
                            Spacer(minLength: 0)
                        }
                    }
                }
                .frame(maxWidth: .infinity)

                HStack(spacing: 8) {
                    Button {
                        Haptics.tap()
                        onStepPattern(-1)
                    } label: {
                        Text(
                            AppLocaleManager.tr(
                                ru: "← Назад",
                                en: "← Previous",
                                kk: "← Алдыңғы",
                                ky: "← Мурунку",
                                uz: "← Oldingi"
                            )
                        )
                        .font(.subheadline.weight(.medium))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(RemoteTheme.surfaceVariant))
                    }
                    .buttonStyle(.plain)

                    Button {
                        Haptics.tap()
                        onStepPattern(1)
                    } label: {
                        Text(
                            AppLocaleManager.tr(
                                ru: "Далее →",
                                en: "Next →",
                                kk: "Келесі →",
                                ky: "Кийинки →",
                                uz: "Keyingi →"
                            )
                        )
                        .font(.subheadline.weight(.medium))
                        .foregroundColor(RemoteTheme.onSurface)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(RemoteTheme.surfaceVariant))
                    }
                    .buttonStyle(.plain)
                }
            } else {
                Text(
                    AppLocaleManager.tr(
                        ru: "На экране ТВ: Таблица калибровки",
                        en: "On TV screen: Calibration Chart",
                        kk: "ТД экранында: Калибрлеу кестесі",
                        ky: "ТВ экранында: Калибрлөө таблицасы",
                        uz: "TV ekranida: Kalibrlaş jadvali"
                    )
                )
                .font(.subheadline.weight(.semibold))
                .foregroundColor(RemoteTheme.primary)
            }

            Button {
                Haptics.tap()
                onCloseTest()
            } label: {
                HStack(spacing: 6) {
                    Image(systemName: "xmark")
                        .font(.system(size: 13, weight: .semibold))
                    Text(
                        AppLocaleManager.tr(
                            ru: "Закрыть тест на ТВ",
                            en: "Close Test on TV",
                            kk: "ТД-да тестті жабу",
                            ky: "ТВда тестти жабуу",
                            uz: "TVda testni yopiş"
                        )
                    )
                    .font(.subheadline.weight(.semibold))
                }
                .foregroundColor(RemoteTheme.error)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .stroke(RemoteTheme.error.opacity(0.6), lineWidth: 1)
                )
            }
            .buttonStyle(.plain)
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(RemoteTheme.surface)
                .overlay(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .stroke(RemoteTheme.primary.opacity(0.45), lineWidth: 1)
                )
        )
    }

    private static func swatchColor(for pattern: ScreenTestPattern) -> Color {
        switch pattern {
        case .deadPixelsRed: return Color(hex: 0xEF4444)
        case .deadPixelsGreen: return Color(hex: 0x22C55E)
        case .deadPixelsBlue: return Color(hex: 0x3B82F6)
        case .deadPixelsWhite: return Color(hex: 0xFFFFFF)
        case .deadPixelsBlack: return Color(hex: 0x111111)
        case .uniformityGray: return Color(hex: 0x808080)
        case .contrastCalibration: return Color(hex: 0x38BDF8)
        }
    }

    private static func localizedPatternName(_ pattern: ScreenTestPattern) -> String {
        switch pattern {
        case .deadPixelsRed:
            return AppLocaleManager.tr(ru: "Красный", en: "Red", kk: "Қызыл", ky: "Кызыл", uz: "Qizil")
        case .deadPixelsGreen:
            return AppLocaleManager.tr(ru: "Зелёный", en: "Green", kk: "Жасыл", ky: "Жашыл", uz: "Yaşil")
        case .deadPixelsBlue:
            return AppLocaleManager.tr(ru: "Синий", en: "Blue", kk: "Көк", ky: "Көк", uz: "Kök")
        case .deadPixelsWhite:
            return AppLocaleManager.tr(ru: "Белый", en: "White", kk: "Ақ", ky: "Ак", uz: "Oq")
        case .deadPixelsBlack:
            return AppLocaleManager.tr(ru: "Чёрный", en: "Black", kk: "Қара", ky: "Кара", uz: "Qora")
        case .uniformityGray:
            return AppLocaleManager.tr(
                ru: "Серый (5% / 15% / 50%)",
                en: "Gray (5% / 15% / 50%)",
                kk: "Сұр (5% / 15% / 50%)",
                ky: "Боз (5% / 15% / 50%)",
                uz: "Kulrang (5% / 15% / 50%)"
            )
        case .contrastCalibration:
            return AppLocaleManager.tr(
                ru: "Таблица калибровки",
                en: "Calibration Chart",
                kk: "Калибрлеу кестесі",
                ky: "Калибрлөө таблицасы",
                uz: "Kalibrlaş jadvali"
            )
        }
    }
}

private struct ScreenTestOptionRow: View {
    let systemImage: String
    let title: String
    let subtitle: String
    var isSelected: Bool = false
    let action: () -> Void

    var body: some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            HStack(spacing: 12) {
                Image(systemName: systemImage)
                    .font(.system(size: 18, weight: .medium))
                    .foregroundColor(RemoteTheme.primary)
                    .frame(width: 36, height: 36)
                    .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(RemoteTheme.primary.opacity(0.14)))

                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(RemoteTheme.onSurface)
                        .multilineTextAlignment(.leading)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)
                        .multilineTextAlignment(.leading)
                }
                Spacer()
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 10)
            .background(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(isSelected ? RemoteTheme.primaryContainer.opacity(0.45) : RemoteTheme.surface)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .stroke(isSelected ? RemoteTheme.primary : Color.clear, lineWidth: 1.5)
                    )
            )
        }
        .buttonStyle(.plain)
    }
}
