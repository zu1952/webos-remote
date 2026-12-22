import SwiftUI

struct TvUtilitiesSheet: View {
    let sleepTimerRemainingSec: Int?
    let screenTestStatus: String?
    var activeScreenTestPattern: ScreenTestPattern? = nil
    var showProBadges: Bool = false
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
                                    fr: "Test d'écran",
                                    es: "Prueba de pantalla",
                                    de: "Bildschirmtest",
                                    ar: "فحص الشاشة",
                                    zhHant: "螢幕檢測",
                                    ko: "화면 점검",
                                    ja: "画面チェック"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                            Spacer()
                            if showProBadges { ProBadge() }
                        }

                        Text(
                            AppLocaleManager.tr(
                                ru: "Выберите нужный тест — он откроется во весь экран телевизора.",
                                en: "Choose a test to open fullscreen on your TV.",
                                fr: "Choisissez un test à ouvrir en plein écran sur la TV.",
                                es: "Elige una prueba para abrirla en pantalla completa en el TV.",
                                de: "Wähle einen Test für die Vollbildansicht auf dem TV.",
                                ar: "اختر اختباراً لفتحه بملء الشاشة على التلفاز.",
                                zhHant: "選擇要在電視上全螢幕開啟的測試項目。",
                                ko: "TV 전체 화면으로 열 테스트를 선택하세요.",
                                ja: "テレビで全画面表示するテストを選択してください。"
                            )
                        )
                        .font(.caption)
                        .foregroundColor(RemoteTheme.onSurfaceVariant)

                        ScreenTestOptionRow(
                            systemImage: "square.grid.3x3",
                            title: AppLocaleManager.tr(
                                ru: "Таблица калибровки",
                                en: "Calibration Chart",
                                fr: "Mire de calibrage",
                                es: "Carta de calibración",
                                de: "Kalibrierungstafel",
                                ar: "مخطط المعايرة",
                                zhHant: "校準圖表",
                                ko: "보정 차트",
                                ja: "キャリブレーションチャート"
                            ),
                            subtitle: AppLocaleManager.tr(
                                ru: "Градации чёрного, градиент, шахматка и пропорции 1:1",
                                en: "Black levels, gradient, sharpness grid & 1:1 aspect",
                                fr: "Niveaux de noir, dégradé, grille de netteté et format 1:1",
                                es: "Niveles de negro, degradado, cuadrícula de nitidez y aspecto 1:1",
                                de: "Schwarzwerte, Verlauf, Schärferaster & 1:1-Format",
                                ar: "درجات الأسود والتدرج وشبكة الحدة ونسبة 1:1",
                                zhHant: "黑階、漸層、銳利度格線與 1:1 比例",
                                ko: "블랙 레벨, 그라데이션, 선명도 격자 및 1:1 비율",
                                ja: "黒レベル・グラデーション・解像度グリッド・1:1比率"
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
                                fr: "Pixels morts (aplats de couleur)",
                                es: "Píxeles muertos (colores sólidos)",
                                de: "Pixelfehlertest (Vollfarben)",
                                ar: "فحص البكسلات الميتة (ألوان كاملة)",
                                zhHant: "亮暗點檢查（純色畫面）",
                                ko: "불량 화소 확인 (단색 화면)",
                                ja: "ドット抜けチェック（単色表示）"
                            ),
                            subtitle: AppLocaleManager.tr(
                                ru: "Красный, зелёный, синий, белый, чёрный и серый — переключайте прямо с телефона",
                                en: "Red, green, blue, white, black & gray — switch directly from your phone",
                                fr: "Rouge, vert, bleu, blanc, noir et gris — changez directement depuis le téléphone",
                                es: "Rojo, verde, azul, blanco, negro y gris — cambia desde el teléfono",
                                de: "Rot, Grün, Blau, Weiß, Schwarz & Grau — direkt vom Smartphone umschalten",
                                ar: "أحمر وأخضر وأزرق وأبيض وأسود ورمادي — بدّل مباشرة من هاتفك",
                                zhHant: "紅、綠、藍、白、黑、灰 — 直接用手機切換",
                                ko: "빨강, 초록, 파랑, 흰색, 검정, 회색 — 휴대폰에서 바로 전환",
                                ja: "赤・緑・青・白・黒・グレーをスマホから直接切り替え"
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
                                    fr: "Minuterie de veille (arrêt auto)",
                                    es: "Temporizador (apagado automático)",
                                    de: "Sleep-Timer (Auto-Abschaltung)",
                                    ar: "مؤقت النوم (إيقاف تشغيل تلقائي)",
                                    zhHant: "睡眠定時器（自動關機）",
                                    ko: "취침 예약 (자동 전원 끄기)",
                                    ja: "スリープタイマー（自動電源オフ）"
                                )
                            )
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(RemoteTheme.onSurface)
                            Spacer()
                            if showProBadges { ProBadge() }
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
                                            fr: "Extinction dans \(formatted)",
                                            es: "Apagado en \(formatted)",
                                            de: "Ausschalten in \(formatted)",
                                            ar: "الإغلاق خلال \(formatted)",
                                            zhHant: "\(formatted) 後關機",
                                            ko: "\(formatted) 후 종료",
                                            ja: "\(formatted) 後にオフ"
                                        )
                                    )
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(RemoteTheme.onPrimaryContainer)
                                }
                                Spacer()
                                Button(
                                    AppLocaleManager.tr(
                                        ru: "Отменить",
                                        en: "Cancel",
                                        fr: "Бас тарту",
                                        es: "Жокко чыгаруу",
                                        de: "Bekor qiliş",
                                        ar: "Cancel",
                                        zhHant: "Cancel",
                                        ko: "Cancel",
                                        ja: "Cancel"
                                    ),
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
                                        fr: "\(minutes) min",
                                        es: "\(minutes) min",
                                        de: "\(minutes) Min.",
                                        ar: "\(minutes) د",
                                        zhHant: "\(minutes) 分",
                                        ko: "\(minutes)분",
                                        ja: "\(minutes)分"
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
                    fr: "Utilitaires TV",
                    es: "Utilidades del TV",
                    de: "TV-Dienstprogramme",
                    ar: "أدوات التلفاز",
                    zhHant: "電視工具",
                    ko: "TV 유틸리티",
                    ja: "テレビ ツール"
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
                                fr: "← Précédent",
                                es: "← Anterior",
                                de: "← Zurück",
                                ar: "السابق →",
                                zhHant: "← 上一個",
                                ko: "← 이전",
                                ja: "← 前へ"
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
                                fr: "Suivant →",
                                es: "Siguiente →",
                                de: "Weiter →",
                                ar: "← التالي",
                                zhHant: "下一個 →",
                                ko: "다음 →",
                                ja: "次へ →"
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
                        fr: "Sur l'écran TV : Mire de calibrage",
                        es: "En pantalla del TV: Carta de calibración",
                        de: "Auf TV-Bildschirm: Kalibrierungstafel",
                        ar: "على شاشة التلفاز: مخطط المعايرة",
                        zhHant: "電視螢幕顯示：校準圖表",
                        ko: "TV 화면: 보정 차트",
                        ja: "テレビ画面：キャリブレーションチャート"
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
                            fr: "Fermer le test sur la TV",
                            es: "Cerrar prueba en el TV",
                            de: "Test auf TV schließen",
                            ar: "إغلاق الاختبار على التلفاز",
                            zhHant: "關閉電視上的測試",
                            ko: "TV에서 테스트 닫기",
                            ja: "テレビでテストを閉じる"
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
            return AppLocaleManager.tr(
                ru: "Красный",
                en: "Red",
                fr: "Rouge",
                es: "Rojo",
                de: "Rot",
                ar: "أحمر",
                zhHant: "紅色",
                ko: "빨강",
                ja: "赤"
            )
        case .deadPixelsGreen:
            return AppLocaleManager.tr(
                ru: "Зелёный",
                en: "Green",
                fr: "Vert",
                es: "Verde",
                de: "Grün",
                ar: "أخضر",
                zhHant: "綠色",
                ko: "초록",
                ja: "緑"
            )
        case .deadPixelsBlue:
            return AppLocaleManager.tr(
                ru: "Синий",
                en: "Blue",
                fr: "Bleu",
                es: "Azul",
                de: "Blau",
                ar: "أزرق",
                zhHant: "藍色",
                ko: "파랑",
                ja: "青"
            )
        case .deadPixelsWhite:
            return AppLocaleManager.tr(
                ru: "Белый",
                en: "White",
                fr: "Blanc",
                es: "Blanco",
                de: "Weiß",
                ar: "أبيض",
                zhHant: "白色",
                ko: "흰색",
                ja: "白"
            )
        case .deadPixelsBlack:
            return AppLocaleManager.tr(
                ru: "Чёрный",
                en: "Black",
                fr: "Noir",
                es: "Negro",
                de: "Schwarz",
                ar: "أسود",
                zhHant: "黑色",
                ko: "검정",
                ja: "黒"
            )
        case .uniformityGray:
            return AppLocaleManager.tr(
                ru: "Серый (5% / 15% / 50%)",
                en: "Gray (5% / 15% / 50%)",
                fr: "Gris (5% / 15% / 50%)",
                es: "Gris (5% / 15% / 50%)",
                de: "Grau (5% / 15% / 50%)",
                ar: "رمادي (5% / 15% / 50%)",
                zhHant: "灰色 (5% / 15% / 50%)",
                ko: "회색 (5% / 15% / 50%)",
                ja: "グレー (5% / 15% / 50%)"
            )
        case .contrastCalibration:
            return AppLocaleManager.tr(
                ru: "Таблица калибровки",
                en: "Calibration Chart",
                fr: "Mire de calibrage",
                es: "Carta de calibración",
                de: "Kalibrierungstafel",
                ar: "مخطط المعايرة",
                zhHant: "校準圖表",
                ko: "보정 차트",
                ja: "キャリブレーションチャート"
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
